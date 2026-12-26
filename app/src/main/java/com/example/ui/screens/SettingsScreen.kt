package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppLanguage
import com.example.data.ContactsHelper
import com.example.data.LocalizedCopy
import com.example.data.PreferencesEntity
import com.example.data.ThemeMode
import com.example.data.VoiceGender
import com.example.data.launchInteractiveGoogleSignIn
import com.example.data.signOutGoogle
import com.example.reminder.AlarmScheduler
import com.example.reminder.WakeWordUiState
import com.example.ui.SyncBannerState
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeEmerald
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    copy: LocalizedCopy,
    prefs: PreferencesEntity,
    currentUser: FirebaseUser?,
    pendingSyncCount: Int,
    syncState: SyncBannerState,
    onLanguageChange: (String) -> Unit,
    onThemeChange: (String) -> Unit,
    onVoiceGenderChange: (String) -> Unit,
    onVoiceEnabledChange: (Boolean) -> Unit,
    onVoiceSpeedChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onAlwaysListeningChange: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onSyncNow: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onRequestNotificationPerm: () -> Unit,
    onPreviewCallReminder: () -> Unit,
    onAuthMessage: (String) -> Unit,
    wakeState: WakeWordUiState = WakeWordUiState(),
    onWakeWordToggle: (Boolean) -> Unit = {},
    onWakeWordSensitivityChange: (Float) -> Unit = {},
    onStartWakeService: () -> Unit = { onAlwaysListeningChange(true) },
    onStopWakeService: () -> Unit = { onAlwaysListeningChange(false) },
    onRefreshWakeStatus: () -> Unit = {},
    onOpenMemoryDashboard: () -> Unit = {},
    onMemoryEnabledChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var oemExpanded by remember { mutableStateOf(false) }

    val hasNotifPerm = remember(prefs) { AlarmScheduler.hasNotificationPermission(context) }
    val canExact = remember(prefs) { AlarmScheduler.canScheduleExactAlarms(context) }
    val canFullScreen = remember(prefs) { AlarmScheduler.canUseFullScreenIntent(context) }
    var hasMicPerm by remember(prefs) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasContactsPerm by remember(prefs) {
        mutableStateOf(ContactsHelper.hasContactsPermission(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMicPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                onRefreshWakeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPerm = granted
        onRefreshWakeStatus()
        if (granted) {
            onAuthMessage("Microphone permission granted.")
        } else {
            onAuthMessage("Microphone permission denied.")
        }
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasContactsPerm = granted
        onAuthMessage(if (granted) "Contacts permission granted for message prep." else "Contacts permission denied.")
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(copy.preferences, style = MaterialTheme.typography.headlineMedium)
        }

        // 1. Optional Cloud Sync & Google Account Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (currentUser != null) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = copy.cloudSync,
                            tint = if (currentUser != null) LifeEmerald else LifeAmber
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(copy.cloudSync, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = currentUser?.email ?: copy.offlineFirstBadge,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (pendingSyncCount > 0) {
                        Text(
                            text = copy.pendingChanges(pendingSyncCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = LifeAmber
                        )
                    }

                    when (syncState) {
                        is SyncBannerState.Syncing -> Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Syncing...", style = MaterialTheme.typography.bodySmall)
                        }
                        is SyncBannerState.Success -> Text(
                            syncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = LifeEmerald
                        )
                        is SyncBannerState.Error -> Text(
                            syncState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        SyncBannerState.Idle -> Unit
                    }

                    if (currentUser == null) {
                        Button(
                            onClick = {
                                isSigningIn = true
                                launchInteractiveGoogleSignIn(
                                    context = context,
                                    scope = scope,
                                    onSuccess = {
                                        isSigningIn = false
                                        onAuthMessage("Signed in! Syncing data...")
                                        onSyncNow()
                                    },
                                    onCancelled = {
                                        isSigningIn = false
                                        onAuthMessage("Google Sign-In cancelled.")
                                    },
                                    onError = { err ->
                                        isSigningIn = false
                                        onAuthMessage(err)
                                    }
                                )
                            },
                            enabled = !isSigningIn,
                            modifier = Modifier.fillMaxWidth().testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(copy.signInWithGoogle)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                modifier = Modifier.weight(1f).testTag("sync_now_button")
                            ) {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(copy.syncNow)
                            }
                            OutlinedButton(
                                onClick = {
                                    signOutGoogle(context, scope) {
                                        onAuthMessage("Signed out. Offline mode remains active.")
                                    }
                                },
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // 2. Language Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Translate, null, tint = MaterialTheme.colorScheme.secondary)
                        Text(copy.language, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = prefs.languageCode == lang.code,
                                onClick = { onLanguageChange(lang.code) },
                                label = { Text(lang.nativeLabel) },
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }
        }

        // 3. Appearance
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(copy.appearance, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.DARK to copy.darkMode,
                            ThemeMode.LIGHT to copy.lightMode,
                            ThemeMode.SYSTEM to copy.systemMode
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.themeMode == mode.name,
                                onClick = { onThemeChange(mode.name) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // 4. ARIA Voice System (Gender, Speed, Pitch, Always-Listening Wake Word)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.RecordVoiceOver, null, tint = MaterialTheme.colorScheme.secondary)
                            Text(copy.voiceAssistant, style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(checked = prefs.voiceEnabled, onCheckedChange = onVoiceEnabledChange)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.voiceGender == VoiceGender.FEMALE.name,
                            onClick = { onVoiceGenderChange(VoiceGender.FEMALE.name) },
                            label = { Text(copy.femaleVoice) },
                            modifier = Modifier.testTag("voice_female_chip")
                        )
                        FilterChip(
                            selected = prefs.voiceGender == VoiceGender.MALE.name,
                            onClick = { onVoiceGenderChange(VoiceGender.MALE.name) },
                            label = { Text(copy.maleVoice) },
                            modifier = Modifier.testTag("voice_male_chip")
                        )
                    }

                    Column {
                        Text("${copy.voiceSpeed}: ${"%.2f".format(prefs.ttsSpeed)}x", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = prefs.ttsSpeed,
                            onValueChange = onVoiceSpeedChange,
                            valueRange = 0.65f..1.45f
                        )
                        Text("${copy.voicePitch}: ${"%.2f".format(prefs.ttsPitch)}", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = prefs.ttsPitch,
                            onValueChange = onVoicePitchChange,
                            valueRange = 0.75f..1.35f
                        )
                    }

                    OutlinedButton(onClick = onTestVoice, modifier = Modifier.fillMaxWidth()) {
                        Text(copy.testVoice)
                    }
                }
            }
        }

        // 4B. Phase 07 Wake Word ("আরিয়া!") & Background Listening Control Card
        item {
            WakeWordControlCard(
                languageCode = prefs.languageCode,
                wakeState = wakeState,
                hasMicPermission = hasMicPerm,
                onRequestMicPermission = {
                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                onWakeWordToggle = onWakeWordToggle,
                onBackgroundListeningToggle = onAlwaysListeningChange,
                onSensitivityChange = onWakeWordSensitivityChange,
                onStartService = onStartWakeService,
                onStopService = onStopWakeService
            )
        }

        // 4C. Phase 09 Personal Memory Quick Control Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Psychology, null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Personal Memory", style = MaterialTheme.typography.titleMedium)
                        }
                        Switch(
                            checked = prefs.memoryEnabled,
                            onCheckedChange = onMemoryEnabledChange,
                            modifier = Modifier.testTag("settings_memory_switch")
                        )
                    }
                    Text(
                        text = if (prefs.memoryEnabled) {
                            "Enabled: ARIA uses only relevant user-approved facts in chat & voice."
                        } else {
                            "Disabled: Personal memories are excluded from AI context."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onOpenMemoryDashboard,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_memory_button")
                    ) {
                        Text("Open Memory Dashboard")
                    }
                }
            }
        }

        // 5. User-Controlled Backup & Restore
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudUpload, null, tint = MaterialTheme.colorScheme.secondary)
                        Text(copy.backupAndRestore, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onExportBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(copy.exportBackup)
                        }
                        OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(copy.importBackup)
                        }
                    }
                }
            }
        }

        // 6. Native Android Permissions & Full-Screen Call Reminder Preview
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, null, tint = LifeEmerald)
                        Text(copy.permissions, style = MaterialTheme.typography.titleMedium)
                    }

                    PermissionRow(copy.notificationsPerm, hasNotifPerm, copy.granted, copy.grant, onRequestNotificationPerm)
                    PermissionRow(copy.exactAlarmPerm, canExact, copy.granted, copy.grant) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            context.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    }
                    PermissionRow(copy.fullScreenPerm, canFullScreen, copy.granted, copy.grant) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
                            )
                        }
                    }
                    PermissionRow(copy.micPerm, hasMicPerm, copy.granted, copy.grant) {
                        micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    PermissionRow(copy.contactsPerm, hasContactsPerm, copy.granted, copy.grant) {
                        contactsPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onPreviewCallReminder,
                        modifier = Modifier.fillMaxWidth().testTag("settings_call_preview_button")
                    ) {
                        Icon(Icons.Rounded.Call, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(copy.testCallReminder)
                    }
                }
            }
        }

        // 7. OEM Device Reliability Guide (Samsung Galaxy A54, Xiaomi, Oppo, Vivo, Infinix)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().clickable { oemExpanded = !oemExpanded }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.BatteryChargingFull, null, tint = LifeAmber)
                            Text(copy.oemGuideTitle, style = MaterialTheme.typography.titleMedium)
                        }
                        Icon(
                            imageVector = if (oemExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }
                    if (oemExpanded) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "• Samsung (Galaxy A54 / One UI): Settings > Apps > LIFE AI — ARIA > Battery > Unrestricted; remove from Sleeping/Deep Sleeping Apps.\n" +
                                "• Xiaomi (MIUI / HyperOS): Enable Autostart + Battery Saver: No restrictions + Lock app in Recents.\n" +
                                "• Oppo / Realme / Vivo / Infinix: Allow Background Running / Autostart and Full-screen Notifications in App Info.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open App Battery & Info Settings")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    grantedText: String,
    grantText: String,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (granted) {
            Text(
                text = grantedText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = LifeEmerald
            )
        } else {
            OutlinedButton(onClick = onGrant) {
                Text(grantText)
            }
        }
    }
}
