package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.calling.CallCommandUtils
import com.example.calling.CallEngineState
import com.example.calling.CallHistoryEntry
import com.example.calling.CallUiState
import com.example.calling.RichContactCandidate
import com.example.calling.SimSlotOption
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import com.example.ui.theme.LifeViolet
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun AiCallingScreen(
    languageCode: String,
    callState: CallUiState,
    onBack: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onSearch: (String) -> Unit,
    onStartVoiceCallCommand: () -> Unit,
    onSelectCandidate: (RichContactCandidate) -> Unit,
    onSelectSim: (SimSlotOption) -> Unit,
    onConfirmCall: () -> Unit,
    onCancelCall: () -> Unit,
    onEmergencyConfirmed: () -> Unit,
    onRedialHistory: (CallHistoryEntry) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val locale = LocalLocale.current.platformLocale
    val cc = remember(languageCode) { aiCallingCopyForLanguage(languageCode) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dateFmt = remember(locale) { SimpleDateFormat("dd MMM, hh:mm a", locale) }

    var searchText by remember(callState.query) { mutableStateOf(callState.query) }
    var showEmergencyDialog by remember { mutableStateOf(false) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted && searchText.isNotBlank()) {
            onSearch(searchText)
        }
    }

    val callPhonePermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val stateColor = when (callState.state) {
        CallEngineState.IDLE -> LifeBluePrimary
        CallEngineState.CONTACT_SEARCHING -> LifeCyanAccent
        CallEngineState.AWAITING_CONFIRMATION -> LifeAmber
        CallEngineState.DIALING, CallEngineState.RINGING -> LifeEmerald
        CallEngineState.ACTIVE -> LifeEmerald
        CallEngineState.ENDED -> LifeViolet
        CallEngineState.FAILED -> LifeCoral
        CallEngineState.CANCELLED -> LifeAmber
    }

    val backdropBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF061229), MaterialTheme.colorScheme.background, Color(0xFF0A1B38)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEAF3FF), MaterialTheme.colorScheme.background, Color(0xFFF6FAFF)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("ai_calling_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("calling_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = cc.cancelButton
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = cc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = cc.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showEmergencyDialog = true },
                    modifier = Modifier.testTag("calling_emergency_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Emergency,
                        contentDescription = cc.emergencyTitle,
                        tint = LifeCoral
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Honest Call Engine State Badge + Calling Mode Chip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = stateColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .border(1.dp, stateColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                                .testTag("calling_state_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(modifier = Modifier.size(8.dp).background(stateColor, CircleShape))
                                Text(
                                    text = cc.stateLabel(callState.state),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = stateColor
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable(enabled = !callState.callPhonePermissionGranted) {
                                callPhonePermLauncher.launch(Manifest.permission.CALL_PHONE)
                            }
                        ) {
                            Text(
                                text = if (callState.callPhonePermissionGranted) cc.directCallBadge else cc.dialerFallbackBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (callState.callPhonePermissionGranted) LifeEmerald else LifeAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 2. Search Bar (Name, Alias, or Number) + Voice Trigger
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = { searchText = it },
                            placeholder = { Text(cc.searchPlaceholder, maxLines = 1) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calling_search_input")
                        )
                        IconButton(
                            onClick = onStartVoiceCallCommand,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(LifeBluePrimary.copy(alpha = 0.2f))
                                .testTag("calling_voice_button")
                        ) {
                            Icon(Icons.Rounded.Mic, contentDescription = cc.speakCallPrompt, tint = LifeCyanAccent)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onSearch(searchText) },
                        enabled = searchText.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calling_search_button")
                    ) {
                        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(cc.searchButton)
                    }
                }

                // 3. READ_CONTACTS Permission Card (when missing)
                if (!callState.contactsPermissionGranted) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calling_contacts_permission_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Contacts, null, tint = LifeCyanAccent)
                                    Text(cc.contactsPermTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = cc.contactsPermBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                        modifier = Modifier.weight(1f).testTag("calling_grant_contacts_button")
                                    ) {
                                        Text(cc.grantContacts)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            try {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        "package:${context.packageName}".toUri()
                                                    )
                                                )
                                            } catch (_: Exception) {
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Settings")
                                    }
                                }
                            }
                        }
                    }
                }

                // Optional CALL_PHONE Permission Prompt
                if (!callState.callPhonePermissionGranted) {
                    item {
                        OutlinedButton(
                            onClick = { callPhonePermLauncher.launch(Manifest.permission.CALL_PHONE) },
                            modifier = Modifier.fillMaxWidth().testTag("calling_grant_call_phone_button")
                        ) {
                            Icon(Icons.Rounded.Call, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(cc.grantCallPhone)
                        }
                    }
                }

                // 4. Status / Error Feedback
                if (!callState.errorMessage.isNullOrBlank() || !callState.statusNotice.isNullOrBlank()) {
                    item {
                        val isError = !callState.errorMessage.isNullOrBlank()
                        val accent = if (isError) LifeCoral else LifeCyanAccent
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = callState.errorMessage ?: callState.statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 5. Explicit Call Confirmation Card (Matches Phase 08 Mockup)
                val selected = callState.selectedCandidate
                if (selected != null &&
                    callState.state in setOf(CallEngineState.AWAITING_CONFIRMATION, CallEngineState.DIALING)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDark) Color(0xFF0E254E) else Color(0xFFFFFFFF)
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, LifeCyanAccent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                                .testTag("calling_confirmation_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = cc.confirmPrompt(selected.displayName),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    ContactAvatar(name = selected.displayName, photoUri = selected.photoUri)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selected.displayName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = selected.phoneNumber,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = LifeCyanAccent
                                        )
                                        Text(
                                            text = selected.numberTypeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // SIM Selection (when Android exposes multiple SIM / PhoneAccounts)
                                if (callState.availableSims.isNotEmpty()) {
                                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Rounded.SimCard, null, tint = LifeAmber, modifier = Modifier.size(16.dp))
                                            Text(cc.simSelectionLabel, style = MaterialTheme.typography.labelMedium)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            callState.availableSims.forEach { sim ->
                                                FilterChip(
                                                    selected = callState.selectedSim?.id == sim.id,
                                                    onClick = { onSelectSim(sim) },
                                                    label = { Text(sim.label, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onConfirmCall,
                                        colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("calling_confirm_button")
                                    ) {
                                        Icon(Icons.Rounded.Call, null, tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text(cc.confirmCallButton, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = onCancelCall,
                                        colors = ButtonDefaults.buttonColors(containerColor = LifeCoral),
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("calling_cancel_button")
                                    ) {
                                        Icon(Icons.Rounded.CallEnd, null, tint = Color.White)
                                        Spacer(Modifier.width(6.dp))
                                        Text(cc.cancelButton, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Disambiguation List (Duplicate Names / Multiple Numbers)
                if (callState.candidates.isNotEmpty() &&
                    (CallCommandUtils.needsUserDisambiguation(callState.candidates) || callState.selectedCandidate == null)
                ) {
                    item {
                        Text(
                            text = cc.disambiguationHint,
                            style = MaterialTheme.typography.labelLarge,
                            color = LifeAmber
                        )
                    }
                    items(callState.candidates, key = { "${it.contactId}_${it.phoneNumber}" }) { candidate ->
                        val isPicked = callState.selectedCandidate?.phoneNumber == candidate.phoneNumber &&
                            callState.selectedCandidate.contactId == candidate.contactId
                        Card(
                            onClick = { onSelectCandidate(candidate) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isPicked) LifeBluePrimary.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("calling_candidate_item")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ContactAvatar(name = candidate.displayName, photoUri = candidate.photoUri, sizeDp = 44)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(candidate.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${candidate.phoneNumber} • ${candidate.numberTypeLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.Call, null, tint = LifeEmerald)
                            }
                        }
                    }
                }

                // 7. Honest In-Call Controls & Role Limitation Card
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Info, null, tint = LifeCyanAccent, modifier = Modifier.size(18.dp))
                                Text(cc.controlsLimitationTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                RoleRestrictedControlPill(Icons.AutoMirrored.Rounded.VolumeUp, cc.speakerLabel)
                                RoleRestrictedControlPill(Icons.Rounded.MicOff, cc.muteLabel)
                                RoleRestrictedControlPill(Icons.Rounded.Pause, cc.holdLabel)
                                RoleRestrictedControlPill(Icons.Rounded.CallEnd, cc.endCallLabel, LifeCoral)
                            }
                            Text(
                                text = cc.controlsLimitationBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 8. Emergency Calling Shortcut Card (Never Auto-Dials)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LifeCoral.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LifeCoral.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            .testTag("calling_emergency_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Emergency, null, tint = LifeCoral)
                                Text(cc.emergencyTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = LifeCoral)
                            }
                            Text(
                                text = if (callState.regionalEmergencyNumber != null) {
                                    "${cc.emergencySubtitle} (${callState.countryIso}: ${callState.regionalEmergencyNumber})"
                                } else {
                                    "${cc.emergencySubtitle}\n${cc.emergencyUnknownRegion}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = { showEmergencyDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LifeCoral),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (callState.regionalEmergencyNumber != null) {
                                        "${cc.emergencyAction} (${callState.regionalEmergencyNumber})"
                                    } else {
                                        cc.emergencyAction
                                    }
                                )
                            }
                        }
                    }
                }

                // 9. App-Specific Call History (Zero READ_CALL_LOG)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Text(cc.historyTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        if (callState.callHistory.isNotEmpty()) {
                            TextButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("calling_clear_history_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(cc.clearHistory)
                            }
                        }
                    }
                }

                if (callState.callHistory.isEmpty()) {
                    item {
                        Text(
                            text = cc.emptyHistory,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                } else {
                    items(callState.callHistory, key = { it.id }) { entry ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.contactName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(entry.phoneNumber, style = MaterialTheme.typography.bodySmall, color = LifeCyanAccent)
                                    Text(
                                        text = "${dateFmt.format(Date(entry.timestampMs))} • ${entry.status} • ${entry.method}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onRedialHistory(entry) }) {
                                    Text(cc.callAgain)
                                }
                            }
                        }
                    }
                }

                // 10. Privacy Footer
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Security, null, tint = LifeEmerald, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = cc.privacyFooter,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }

        if (showEmergencyDialog) {
            AlertDialog(
                onDismissRequest = { showEmergencyDialog = false },
                title = { Text(cc.emergencyConfirmTitle) },
                text = {
                    val regionText = callState.regionalEmergencyNumber?.let {
                        "\n\nDetected (${callState.countryIso}): $it"
                    } ?: "\n\n${cc.emergencyUnknownRegion}"
                    Text(cc.emergencyConfirmBody + regionText)
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showEmergencyDialog = false
                            onEmergencyConfirmed()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LifeCoral),
                        modifier = Modifier.testTag("calling_emergency_confirm_button")
                    ) {
                        Text(cc.emergencyAction, color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmergencyDialog = false }) {
                        Text(cc.cancelButton)
                    }
                }
            )
        }
    }
}

@Composable
private fun RoleRestrictedControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint.copy(alpha = 0.72f), modifier = Modifier.size(22.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ContactAvatar(
    name: String,
    photoUri: String?,
    sizeDp: Int = 58
) {
    val context = LocalContext.current
    val bitmap = remember(photoUri) {
        if (photoUri.isNullOrBlank()) null
        else try {
            context.contentResolver.openInputStream(photoUri.toUri())?.use {
                BitmapFactory.decodeStream(it)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(LifeBluePrimary.copy(alpha = 0.25f))
            .border(1.5.dp, LifeCyanAccent.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initial = name.trim().firstOrNull()?.uppercaseChar()
            if (initial != null) {
                Text(
                    text = initial.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LifeCyanAccent
                )
            } else {
                Icon(Icons.Rounded.Person, contentDescription = name, tint = LifeCyanAccent)
            }
        }
    }
}
