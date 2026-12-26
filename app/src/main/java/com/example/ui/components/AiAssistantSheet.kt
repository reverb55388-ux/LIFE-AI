package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ai.HealthAdjustmentProposal
import com.example.data.ChatMessageEntity
import com.example.data.ContactsHelper
import com.example.data.LocalizedCopy
import com.example.data.MessageDraft
import com.example.data.MessagingApp
import com.example.data.SmartScheduleSuggestion
import com.example.memory.PendingMemoryDeletion
import com.example.memory.PendingMemorySuggestion
import com.example.memory.PendingMemoryUpdate
import com.example.ui.AiChatState
import com.example.ui.SmartPlanState
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantSheet(
    copy: LocalizedCopy,
    messages: List<ChatMessageEntity>,
    chatState: AiChatState,
    planState: SmartPlanState,
    healthProposal: HealthAdjustmentProposal?,
    messageDraft: MessageDraft?,
    isListening: Boolean,
    initialMode: Int = 0, // 0 = Chat, 1 = Smart Scheduler
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStartVoice: ((String) -> Unit) -> Unit,
    onStopVoice: () -> Unit,
    onGeneratePlan: (String) -> Unit,
    onApplyPlan: (List<SmartScheduleSuggestion>) -> Unit,
    onConfirmHealthProposal: () -> Unit,
    onDismissHealthProposal: () -> Unit,
    onUpdateMessageDraft: (MessageDraft) -> Unit,
    onLaunchMessageDraft: () -> Unit,
    onDismissMessageDraft: () -> Unit,
    onOpenVoiceScreen: () -> Unit = {},
    memorySuggestion: PendingMemorySuggestion? = null,
    memoryDeletion: PendingMemoryDeletion? = null,
    memoryUpdate: PendingMemoryUpdate? = null,
    onApproveMemorySuggestion: (replaceDuplicate: Boolean, sensitiveConsent: Boolean) -> Unit = { _, _ -> },
    onDismissMemorySuggestion: () -> Unit = {},
    onConfirmMemoryDeletion: () -> Unit = {},
    onDismissMemoryDeletion: () -> Unit = {},
    onConfirmMemoryUpdate: () -> Unit = {},
    onDismissMemoryUpdate: () -> Unit = {},
    onOpenMemoryDashboard: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeMode by remember(initialMode) { mutableIntStateOf(initialMode) }
    var inputText by remember { mutableStateOf("") }
    var planPrompt by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartVoice { recognized ->
                if (activeMode == 0) inputText = recognized else planPrompt = recognized
            }
        }
    }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && messageDraft != null) {
            val found = ContactsHelper.findContactsByName(context, messageDraft.recipientName)
            val top = found.firstOrNull()
            onUpdateMessageDraft(
                messageDraft.copy(
                    recipientName = top?.displayName ?: messageDraft.recipientName,
                    phoneNumber = top?.phoneNumber ?: messageDraft.phoneNumber,
                    candidates = found
                )
            )
        }
    }

    val orbTransition = rememberInfiniteTransition(label = "ariaOrb")
    val orbScale by orbTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || chatState is AiChatState.Loading || chatState is AiChatState.Streaming) 1.18f else 1.04f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "orbScale"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        ) {
            // Header with animated ARIA Orb
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .scale(orbScale)
                            .background(
                                Brush.linearGradient(
                                    if (isListening) listOf(LifeEmerald, LifeCyanAccent)
                                    else listOf(LifeBluePrimary, LifeCyanAccent)
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.AutoAwesome,
                            contentDescription = copy.aiAssistant,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(copy.aiAssistant, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (isListening) "Listening..." else "বাংলা • English • العربية",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isListening) LifeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenMemoryDashboard,
                        modifier = Modifier.testTag("ai_open_memory_button")
                    ) {
                        Icon(
                            Icons.Rounded.Psychology,
                            contentDescription = "Personal Memory",
                            tint = LifeCyanAccent
                        )
                    }
                    IconButton(
                        onClick = onOpenVoiceScreen,
                        modifier = Modifier.testTag("ai_open_voice_screen_button")
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = copy.voiceAssistant,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (activeMode == 0 && messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = copy.clearChat,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Mode Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeMode == 0,
                    onClick = { activeMode = 0 },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) },
                    label = { Text(copy.aiAssistant) },
                    modifier = Modifier.testTag("ai_tab_chat")
                )
                FilterChip(
                    selected = activeMode == 1,
                    onClick = { activeMode = 1 },
                    leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(16.dp)) },
                    label = { Text(copy.smartScheduler) },
                    modifier = Modifier.testTag("ai_tab_scheduler")
                )
            }

            Spacer(Modifier.height(8.dp))

            if (activeMode == 0) {
                // Quick ARIA command prompts
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        SuggestionChip(
                            onClick = { onSendMessage("What are my pending tasks today?") },
                            label = { Text("Today's tasks") }
                        )
                    }
                    item {
                        SuggestionChip(
                            onClick = { onSendMessage("I am sick and didn't sleep well") },
                            label = { Text("Health routine") }
                        )
                    }
                    item {
                        SuggestionChip(
                            onClick = { onSendMessage("Send a WhatsApp message to Rahim saying Assalamu Alaikum, I'll be 10m late") },
                            label = { Text("WhatsApp draft") }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Pending Personal Memory Approval Card (Explicit User Consent Before Save)
                if (memorySuggestion != null) {
                    var sensitiveChecked by remember(memorySuggestion) { mutableStateOf(false) }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeCyanAccent.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("memory_approval_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Psychology, null, tint = LifeCyanAccent)
                                Text(
                                    text = "Approve Personal Memory",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(memorySuggestion.promptMessage, style = MaterialTheme.typography.bodySmall)
                            if (memorySuggestion.duplicateOfId != null) {
                                Text(
                                    text = "Duplicate match: \"${memorySuggestion.duplicateTitle}\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LifeAmber
                                )
                            }
                            if (memorySuggestion.requiresSensitiveConsent) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = sensitiveChecked,
                                        onCheckedChange = { sensitiveChecked = it }
                                    )
                                    Text(
                                        text = "Authorize sensitive category (${memorySuggestion.sensitiveTags.joinToString(", ")})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onApproveMemorySuggestion(
                                            memorySuggestion.duplicateOfId != null,
                                            sensitiveChecked
                                        )
                                    },
                                    enabled = !memorySuggestion.requiresSensitiveConsent || sensitiveChecked,
                                    colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                                    modifier = Modifier.weight(1f).testTag("memory_approve_button")
                                ) {
                                    Text(if (memorySuggestion.duplicateOfId != null) "Replace" else "Save Memory", color = Color.White)
                                }
                                OutlinedButton(onClick = onDismissMemorySuggestion) {
                                    Text(copy.cancel)
                                }
                            }
                        }
                    }
                }

                if (memoryDeletion != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeCoral.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Confirm Memory Removal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LifeCoral)
                            Text(memoryDeletion.promptMessage, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onConfirmMemoryDeletion,
                                    colors = ButtonDefaults.buttonColors(containerColor = LifeCoral),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Delete", color = Color.White)
                                }
                                OutlinedButton(onClick = onDismissMemoryDeletion) { Text(copy.cancel) }
                            }
                        }
                    }
                }

                if (memoryUpdate != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeBluePrimary.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Confirm Memory Update", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(memoryUpdate.promptMessage, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onConfirmMemoryUpdate,
                                    colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Update", color = Color.White)
                                }
                                OutlinedButton(onClick = onDismissMemoryUpdate) { Text(copy.cancel) }
                            }
                        }
                    }
                }

                // Pending Health Adaptation Confirmation Card
                if (healthProposal != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeAmber.copy(alpha = 0.16f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.HealthAndSafety, null, tint = LifeAmber)
                                Text(
                                    "Schedule Adaptation Proposal",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = healthProposal.disclaimer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "• Fixed kept: ${healthProposal.fixedTasks.size}\n• Flexible +2h shift: ${healthProposal.flexibleTasks.size}\n• New block: ${healthProposal.restTitle}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onConfirmHealthProposal,
                                    colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                                    modifier = Modifier.weight(1f).testTag("confirm_health_adjust_button")
                                ) {
                                    Icon(Icons.Rounded.Check, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Confirm & Adjust")
                                }
                                OutlinedButton(
                                    onClick = onDismissHealthProposal,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(copy.cancel)
                                }
                            }
                        }
                    }
                }

                // Pending Smart Messaging Handoff Confirmation Card
                if (messageDraft != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeBluePrimary.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Smart Message Handoff (${messageDraft.app.label})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!ContactsHelper.hasContactsPermission(context)) {
                                    OutlinedButton(onClick = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    }) {
                                        Icon(Icons.Rounded.Contacts, null, Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Lookup")
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MessagingApp.entries.forEach { app ->
                                    FilterChip(
                                        selected = messageDraft.app == app,
                                        onClick = { onUpdateMessageDraft(messageDraft.copy(app = app)) },
                                        label = { Text(app.label) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = messageDraft.phoneNumber,
                                onValueChange = { onUpdateMessageDraft(messageDraft.copy(phoneNumber = it)) },
                                label = { Text("Recipient (${messageDraft.recipientName.ifBlank { "number" }})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = messageDraft.messageBody,
                                onValueChange = { onUpdateMessageDraft(messageDraft.copy(messageBody = it)) },
                                label = { Text("Message preview") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "For safety, ARIA opens ${messageDraft.app.label} with this draft — you tap Send inside the app.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onLaunchMessageDraft,
                                    modifier = Modifier.weight(1f).testTag("launch_message_handoff_button")
                                ) {
                                    Text("Open ${messageDraft.app.label}")
                                }
                                OutlinedButton(onClick = onDismissMessageDraft) {
                                    Text(copy.cancel)
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty() && chatState is AiChatState.Idle) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = copy.askAiPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (isUser) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!isUser) {
                                        IconButton(
                                            onClick = { onSpeakText(msg.content) },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.VolumeUp,
                                                contentDescription = copy.testVoice,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when (chatState) {
                        AiChatState.Loading -> item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("ARIA is thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is AiChatState.Streaming -> item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 300.dp)
                            ) {
                                Text(
                                    text = chatState.partialText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiChatState.Error -> item {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = chatState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        AiChatState.Idle -> Unit
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (isListening) {
                                onStopVoice()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    onStartVoice { recognized -> inputText = recognized }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier.testTag("ai_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Voice input",
                            tint = if (isListening) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(copy.askAiPlaceholder, maxLines = 1) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_chat_input")
                    )

                    IconButton(
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        },
                        enabled = inputText.isNotBlank() && chatState !is AiChatState.Loading,
                        modifier = Modifier.testTag("ai_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                // Smart Scheduler mode
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = planPrompt,
                        onValueChange = { planPrompt = it },
                        label = { Text(copy.smartSchedulerDesc) },
                        placeholder = { Text(copy.smartPlanPromptHint) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_plan_input")
                    )
                    Button(
                        onClick = { onGeneratePlan(planPrompt) },
                        enabled = planPrompt.isNotBlank() && planState !is SmartPlanState.Loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_smart_plan_button")
                    ) {
                        if (planState is SmartPlanState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(copy.generateSmartPlan)
                    }

                    when (planState) {
                        is SmartPlanState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = planState.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is SmartPlanState.Ready -> {
                            Text(
                                text = planState.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(planState.items) { item ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "${item.description} • ${item.durationMinutes}m",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Surface(
                                                color = LifeBluePrimary.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(
                                                    text = "%02d:%02d".format(item.hour, item.minute),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LifeCyanAccent,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = {
                                    onApplyPlan(planState.items)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("apply_smart_plan_button")
                            ) {
                                Text(copy.applyPlan)
                            }
                        }
                        else -> {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, null, tint = LifeEmerald)
                                    Text(
                                        text = copy.smartPlanPromptHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
