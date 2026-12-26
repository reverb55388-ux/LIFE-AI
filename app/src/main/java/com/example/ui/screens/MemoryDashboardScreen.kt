package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.memory.MemoryBackupStatus
import com.example.memory.MemoryCategory
import com.example.memory.MemoryImportance
import com.example.memory.MemoryImportPreview
import com.example.memory.MemoryRecord
import com.example.memory.MemoryRetriever
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun MemoryDashboardScreen(
    languageCode: String,
    memoryEnabled: Boolean,
    memories: List<MemoryRecord>,
    categories: List<MemoryCategory>,
    backupStatus: MemoryBackupStatus,
    importPreview: MemoryImportPreview?,
    initialCategoryFilter: String? = null,
    onBack: () -> Unit,
    onToggleMemoryEnabled: (Boolean) -> Unit,
    onSaveMemory: (
        existingId: String?,
        title: String,
        content: String,
        categoryId: String,
        importance: MemoryImportance,
        sensitiveConsent: Boolean
    ) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onDeleteMemoriesBulk: (Set<String>) -> Unit,
    onCreateCategory: (String) -> Unit,
    onExportMemories: () -> Unit,
    onImportMemories: () -> Unit,
    onConfirmImport: (replaceDuplicates: Boolean) -> Unit,
    onDismissImportPreview: () -> Unit
) {
    val locale = LocalLocale.current.platformLocale
    val copy = remember(languageCode) { memoryCopyForLanguage(languageCode) }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dateFmt = remember(locale) { SimpleDateFormat("dd MMM, hh:mm a", locale) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember(initialCategoryFilter) { mutableStateOf(initialCategoryFilter) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }

    var showEditorDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<MemoryRecord?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var pendingSingleDelete by remember { mutableStateOf<MemoryRecord?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val filtered = remember(memories, searchQuery, selectedCategoryId) {
        MemoryRetriever.search(memories, searchQuery, selectedCategoryId)
    }
    val categoryNameMap = remember(categories) { categories.associate { it.id to it.name } }

    val backdropBrush = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF061229), MaterialTheme.colorScheme.background, Color(0xFF0A1B38)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEAF3FF), MaterialTheme.colorScheme.background, Color(0xFFF6FAFF)))
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButton(
                    onClick = {
                        editingMemory = null
                        showEditorDialog = true
                    },
                    containerColor = LifeBluePrimary,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.testTag("memory_add_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = copy.addMemory)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdropBrush)
                .padding(innerPadding)
                .imePadding()
                .testTag("memory_dashboard_screen")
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
                        onClick = {
                            if (selectionMode) {
                                selectionMode = false
                                selectedIds = emptySet()
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("memory_back_button")
                    ) {
                        Icon(
                            imageVector = if (selectionMode) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = copy.cancel
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectionMode) copy.selectedCount(selectedIds.size) else copy.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = copy.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectionMode) {
                        IconButton(
                            onClick = { if (selectedIds.isNotEmpty()) showBulkDeleteConfirm = true },
                            enabled = selectedIds.isNotEmpty(),
                            modifier = Modifier.testTag("memory_bulk_delete_icon")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = copy.deleteSelected,
                                tint = if (selectedIds.isNotEmpty()) LifeCoral else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                selectionMode = true
                                selectedIds = emptySet()
                            },
                            enabled = filtered.isNotEmpty(),
                            modifier = Modifier.testTag("memory_select_mode_button")
                        ) {
                            Icon(Icons.Rounded.CheckBox, contentDescription = copy.selectMode)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Master ON/OFF Switch + Cloud Disclosure
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (memoryEnabled) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    LifeAmber.copy(alpha = 0.14f)
                                }
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (memoryEnabled) LifeCyanAccent.copy(alpha = 0.35f) else LifeAmber.copy(alpha = 0.5f),
                                    RoundedCornerShape(20.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Psychology,
                                            null,
                                            tint = if (memoryEnabled) LifeEmerald else LifeAmber
                                        )
                                        Text(
                                            copy.memoryEnabledTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Switch(
                                        checked = memoryEnabled,
                                        onCheckedChange = onToggleMemoryEnabled,
                                        modifier = Modifier.testTag("memory_master_switch")
                                    )
                                }
                                Text(
                                    text = if (memoryEnabled) copy.memoryEnabledDesc else copy.memoryDisabledBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (memoryEnabled) MaterialTheme.colorScheme.onSurfaceVariant else LifeAmber
                                )
                                Text(
                                    text = copy.cloudDisclosure,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // 2. Stats + Backup Status & Export/Import
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.CloudUpload, null, tint = LifeCyanAccent, modifier = Modifier.size(18.dp))
                                        Text(copy.backupStatusTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (backupStatus.keystoreActive) LifeEmerald.copy(alpha = 0.16f) else LifeAmber.copy(alpha = 0.16f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                null,
                                                modifier = Modifier.size(12.dp),
                                                tint = if (backupStatus.keystoreActive) LifeEmerald else LifeAmber
                                            )
                                            Text(
                                                text = if (backupStatus.keystoreActive) "AES-256-GCM" else "Local",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (backupStatus.keystoreActive) LifeEmerald else LifeAmber
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    MemoryStatPill(copy.totalLabel, "${backupStatus.totalMemories}", LifeCyanAccent, Modifier.weight(1f))
                                    MemoryStatPill(copy.encryptedLabel, "${backupStatus.encryptedCount}", LifeEmerald, Modifier.weight(1f))
                                }

                                Text(
                                    text = if (backupStatus.lastBackupAtMs > 0L) {
                                        copy.lastBackupLabel(dateFmt.format(Date(backupStatus.lastBackupAtMs)), backupStatus.lastBackupCount)
                                    } else {
                                        copy.neverBackedUp
                                    } + " • ${backupStatus.encryptionScheme}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onExportMemories,
                                        enabled = memories.isNotEmpty(),
                                        modifier = Modifier.weight(1f).testTag("memory_export_button")
                                    ) {
                                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(copy.exportBtn)
                                    }
                                    OutlinedButton(
                                        onClick = onImportMemories,
                                        modifier = Modifier.weight(1f).testTag("memory_import_button")
                                    ) {
                                        Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(copy.importBtn)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Search Bar
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(copy.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = copy.cancel)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("memory_search_input")
                        )
                    }

                    // 4. Category Filter Chips + Add Custom Category
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategoryId == null,
                                    onClick = { selectedCategoryId = null },
                                    label = { Text(copy.allCategories) },
                                    modifier = Modifier.testTag("memory_cat_all")
                                )
                            }
                            items(categories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = selectedCategoryId == cat.id,
                                    onClick = {
                                        selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                    },
                                    label = { Text(cat.name, maxLines = 1) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { showCategoryDialog = true },
                                    label = { Text(copy.addCategory) },
                                    modifier = Modifier.testTag("memory_add_category_chip")
                                )
                            }
                        }
                    }

                    // 5. Memory Records List
                    if (filtered.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = copy.emptyState,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { rec ->
                            val isSelected = rec.id in selectedIds
                            val catName = categoryNameMap[rec.categoryId] ?: rec.categoryId
                            val impColor = when (rec.importance) {
                                MemoryImportance.CRITICAL -> LifeCoral
                                MemoryImportance.HIGH -> LifeAmber
                                MemoryImportance.NORMAL -> LifeCyanAccent
                                MemoryImportance.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) LifeBluePrimary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - rec.id else selectedIds + rec.id
                                        } else {
                                            editingMemory = rec
                                            showEditorDialog = true
                                        }
                                    }
                                    .testTag("memory_item_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            if (selectionMode) {
                                                Checkbox(
                                                    checked = isSelected,
                                                    onCheckedChange = { checked ->
                                                        selectedIds = if (checked) selectedIds + rec.id else selectedIds - rec.id
                                                    }
                                                )
                                            }
                                            Surface(
                                                color = LifeBluePrimary.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = catName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = LifeCyanAccent,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                            Text(
                                                text = copy.importanceLabel(rec.importance),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = impColor,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (rec.isEncrypted) {
                                                Icon(Icons.Rounded.Lock, contentDescription = "Encrypted", tint = LifeEmerald, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                        if (!selectionMode) {
                                            Row {
                                                IconButton(
                                                    onClick = {
                                                        editingMemory = rec
                                                        showEditorDialog = true
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = copy.editMemory, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = { pendingSingleDelete = rec }
                                                ) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = copy.deleteMemory, tint = LifeCoral, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = rec.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rec.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${copy.updatedLabel}: ${dateFmt.format(Date(rec.updatedAtMs))} • ${rec.source.key.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 6. Privacy Footer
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
                                text = copy.privacyFooter,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        MemoryEditorDialog(
            copy = copy,
            existing = editingMemory,
            categories = categories,
            onDismiss = { showEditorDialog = false },
            onSave = { title, content, catId, imp, consent ->
                onSaveMemory(editingMemory?.id, title, content, catId, imp, consent)
                showEditorDialog = false
                editingMemory = null
            }
        )
    }

    if (showCategoryDialog) {
        CustomCategoryDialog(
            copy = copy,
            onDismiss = { showCategoryDialog = false },
            onCreate = { name ->
                onCreateCategory(name)
                showCategoryDialog = false
            }
        )
    }

    pendingSingleDelete?.let { rec ->
        ConfirmMemoryDeleteDialog(
            title = copy.singleDeleteTitle,
            body = "${copy.singleDeleteBody}\n\n\"${rec.title}\"",
            confirmText = copy.confirmDelete,
            cancelText = copy.cancel,
            onDismiss = { pendingSingleDelete = null },
            onConfirm = {
                onDeleteMemory(rec.id)
                pendingSingleDelete = null
            }
        )
    }

    if (showBulkDeleteConfirm) {
        ConfirmMemoryDeleteDialog(
            title = copy.bulkDeleteTitle(selectedIds.size),
            body = copy.bulkDeleteBody,
            confirmText = copy.confirmDelete,
            cancelText = copy.cancel,
            onDismiss = { showBulkDeleteConfirm = false },
            onConfirm = {
                onDeleteMemoriesBulk(selectedIds)
                selectedIds = emptySet()
                selectionMode = false
                showBulkDeleteConfirm = false
            }
        )
    }

    if (importPreview != null) {
        MemoryImportPreviewDialog(
            copy = copy,
            preview = importPreview,
            onDismiss = onDismissImportPreview,
            onConfirmImport = onConfirmImport
        )
    }
}

@Composable
private fun MemoryStatPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
