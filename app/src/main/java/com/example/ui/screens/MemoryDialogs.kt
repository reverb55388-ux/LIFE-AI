package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.memory.BuiltInMemoryCategory
import com.example.memory.MemoryCategory
import com.example.memory.MemoryImportance
import com.example.memory.MemoryImportPreview
import com.example.memory.MemoryPrivacyGuard
import com.example.memory.MemoryRecord
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeEmerald

@Composable
fun MemoryEditorDialog(
    copy: MemoryCopy,
    existing: MemoryRecord?,
    categories: List<MemoryCategory>,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String, categoryId: String, importance: MemoryImportance, sensitiveConsent: Boolean) -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing) { mutableStateOf(existing?.content.orEmpty()) }
    var categoryId by remember(existing) {
        mutableStateOf(existing?.categoryId ?: BuiltInMemoryCategory.PREFERENCES.id)
    }
    var importance by remember(existing) {
        mutableStateOf(existing?.importance ?: MemoryImportance.NORMAL)
    }
    var sensitiveConsent by remember { mutableStateOf(false) }

    val privacyCheck = remember(title, content) {
        if (content.isBlank()) null else MemoryPrivacyGuard.inspect(title, content)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) copy.addMemory else copy.editMemory) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text(copy.titleField) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_editor_title")
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(2_000) },
                    label = { Text(copy.contentField) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_editor_content")
                )

                Text(copy.categoryField, style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text(cat.name, maxLines = 1) }
                        )
                    }
                }

                Text(copy.importanceField, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MemoryImportance.entries.forEach { imp ->
                        FilterChip(
                            selected = importance == imp,
                            onClick = { importance = imp },
                            label = { Text(copy.importanceLabel(imp), maxLines = 1) }
                        )
                    }
                }

                if (privacyCheck != null && !privacyCheck.allowed) {
                    Surface(
                        color = LifeCoral.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = privacyCheck.blockedReason.orEmpty(),
                            color = LifeCoral,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (privacyCheck != null && privacyCheck.isSensitive) {
                    Surface(
                        color = LifeAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Sensitive category: ${privacyCheck.sensitiveTags.joinToString(", ")}",
                                color = LifeAmber,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = sensitiveConsent,
                                    onCheckedChange = { sensitiveConsent = it }
                                )
                                Text(
                                    text = copy.sensitiveConsentLabel,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canSave = content.isNotBlank() &&
                privacyCheck?.allowed == true &&
                (!privacyCheck.isSensitive || sensitiveConsent)
            Button(
                onClick = { onSave(title, content, categoryId, importance, sensitiveConsent) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = LifeEmerald),
                modifier = Modifier.testTag("memory_editor_save_button")
            ) {
                Text(copy.save, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancel)
            }
        }
    )
}

@Composable
fun CustomCategoryDialog(
    copy: MemoryCopy,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.customCategoryTitle) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(48) },
                label = { Text(copy.customCategoryHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_custom_category_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim()) },
                enabled = name.trim().length >= 2,
                modifier = Modifier.testTag("memory_custom_category_save")
            ) {
                Text(copy.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.cancel) }
        }
    )
}

@Composable
fun ConfirmMemoryDeleteDialog(
    title: String,
    body: String,
    confirmText: String,
    cancelText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = LifeCoral),
                modifier = Modifier.testTag("memory_confirm_delete_button")
            ) {
                Text(confirmText, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelText) }
        }
    )
}

@Composable
fun MemoryImportPreviewDialog(
    copy: MemoryCopy,
    preview: MemoryImportPreview,
    onDismiss: () -> Unit,
    onConfirmImport: (replaceDuplicates: Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.importPreviewTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Total items in file: ${preview.totalInFile}", style = MaterialTheme.typography.bodyMedium)
                Text("New valid memories: ${preview.newRecords.size}", color = LifeEmerald, fontWeight = FontWeight.SemiBold)
                Text("Matching duplicates: ${preview.duplicateRecords.size}", color = LifeAmber)
                if (preview.blockedSensitiveCount > 0) {
                    Text(
                        "Blocked secrets/cards: ${preview.blockedSensitiveCount}",
                        color = LifeCoral,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (preview.invalidCount > 0) {
                    Text(
                        "Invalid skipped: ${preview.invalidCount}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (preview.duplicateRecords.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onConfirmImport(true) },
                        modifier = Modifier.fillMaxWidth().testTag("memory_import_replace_button")
                    ) {
                        Text(copy.importReplaceDup)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmImport(false) },
                enabled = preview.newRecords.isNotEmpty(),
                modifier = Modifier.testTag("memory_import_skip_button")
            ) {
                Text(copy.importSkipDup)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.cancel) }
        }
    )
}
