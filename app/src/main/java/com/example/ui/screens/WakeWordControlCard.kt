package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.reminder.WakeWordState
import com.example.reminder.WakeWordUiState
import com.example.ui.theme.LifeAmber
import com.example.ui.theme.LifeBluePrimary
import com.example.ui.theme.LifeCoral
import com.example.ui.theme.LifeCyanAccent
import com.example.ui.theme.LifeEmerald
import com.example.ui.theme.LifeViolet

/**
 * Compact live status banner shown inside VoiceAssistantScreen.
 * Strictly driven by honest WakeWordController runtime state.
 */
@Composable
fun WakeWordStatusBanner(
    languageCode: String,
    wakeState: WakeWordUiState,
    onStopListening: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!wakeState.wakeWordEnabled &&
        !wakeState.backgroundListeningEnabled &&
        wakeState.state == WakeWordState.DISABLED
    ) {
        return
    }
    val wc = remember(languageCode) { wakeWordCopyForLanguage(languageCode) }
    val accent = wakeWordStateColor(wakeState.state)
    val label = wc.stateLabel(wakeState.state)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = 0.14f),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(18.dp))
            .testTag("voice_wake_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (wakeState.state) {
                    WakeWordState.LISTENING, WakeWordState.WAKE_WORD_DETECTED -> Icons.Rounded.CheckCircle
                    WakeWordState.PERMISSION_REQUIRED, WakeWordState.ERROR -> Icons.Rounded.MicOff
                    else -> Icons.Rounded.GraphicEq
                },
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (wakeState.state == WakeWordState.LISTENING && wakeState.serviceRunning) {
                        wc.activeBannerTitle
                    } else {
                        label
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = wakeState.lastError ?: if (wakeState.state == WakeWordState.LISTENING && wakeState.serviceRunning) {
                        wc.activeBannerSub
                    } else {
                        wc.cardSubtitle
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (wakeState.serviceRunning) {
                OutlinedButton(
                    onClick = onStopListening,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LifeCoral),
                    modifier = Modifier.testTag("voice_wake_banner_stop")
                ) {
                    Text(wc.stopListening, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Full Phase 07 Wake Word & Background Listening control card for SettingsScreen.
 */
@Composable
fun WakeWordControlCard(
    languageCode: String,
    wakeState: WakeWordUiState,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onWakeWordToggle: (Boolean) -> Unit,
    onBackgroundListeningToggle: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onStartService: () -> Unit,
    onStopService: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val wc = remember(languageCode) { wakeWordCopyForLanguage(languageCode) }
    val stateColor = wakeWordStateColor(wakeState.state)
    val sensitivityLabel = when {
        wakeState.sensitivity < 0.38f -> wc.sensitivityLow
        wakeState.sensitivity > 0.72f -> wc.sensitivityHigh
        else -> wc.sensitivityBalanced
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("wake_word_control_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Live Honest State Badge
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
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = LifeCyanAccent
                    )
                    Column {
                        Text(
                            text = wc.cardTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = wc.cardSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // State Pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = stateColor.copy(alpha = 0.16f),
                modifier = Modifier
                    .border(1.dp, stateColor.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .testTag("wake_word_state_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(stateColor, CircleShape)
                    )
                    Text(
                        text = wc.stateLabel(wakeState.state),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = stateColor
                    )
                }
            }

            // Wake Word Toggle ("আরিয়া!")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(wc.wakeWordToggleTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = wc.wakeWordToggleDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = wakeState.wakeWordEnabled,
                    onCheckedChange = onWakeWordToggle,
                    modifier = Modifier.testTag("wake_word_switch")
                )
            }

            // Background Listening Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(wc.backgroundToggleTitle, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = wc.backgroundToggleDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = wakeState.backgroundListeningEnabled,
                    onCheckedChange = { enable ->
                        if (enable && !hasMicPermission) {
                            onRequestMicPermission()
                        } else {
                            onBackgroundListeningToggle(enable)
                        }
                    },
                    modifier = Modifier.testTag("background_listening_switch")
                )
            }

            // Sensitivity Slider
            Column {
                Text(
                    text = "${wc.sensitivityLabel}: ${(wakeState.sensitivity * 100).toInt()}% ($sensitivityLabel)",
                    style = MaterialTheme.typography.labelMedium
                )
                Slider(
                    value = wakeState.sensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.1f..1.0f,
                    modifier = Modifier.testTag("wake_sensitivity_slider")
                )
            }

            // Honest Status Rows
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(wc.micStatusLabel, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = if (hasMicPermission) wc.grantedText else wc.missingText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (hasMicPermission) LifeEmerald else LifeCoral
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(wc.serviceStatusLabel, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = if (wakeState.serviceRunning) wc.runningText else wc.stoppedText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (wakeState.serviceRunning) LifeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (wakeState.lastDetectedPhrase.isNotBlank()) {
                Text(
                    text = "${wc.lastDetectedPrefix} \"${wakeState.lastDetectedPhrase}\" (${wakeState.detectionCount})",
                    style = MaterialTheme.typography.labelSmall,
                    color = LifeCyanAccent
                )
            }

            if (!wakeState.lastError.isNullOrBlank()) {
                Surface(
                    color = LifeCoral.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = wakeState.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!hasMicPermission) {
                    Button(
                        onClick = onRequestMicPermission,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_grant_mic_button")
                    ) {
                        Icon(Icons.Rounded.Mic, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(wc.grantMicButton, maxLines = 1)
                    }
                } else if (wakeState.serviceRunning) {
                    Button(
                        onClick = onStopService,
                        colors = ButtonDefaults.buttonColors(containerColor = LifeCoral),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_stop_button")
                    ) {
                        Icon(Icons.Rounded.Stop, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(wc.stopListening, maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onStartService,
                        colors = ButtonDefaults.buttonColors(containerColor = LifeBluePrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_start_button")
                    ) {
                        Icon(Icons.Rounded.Mic, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(wc.startListening, maxLines = 1)
                    }
                }
            }

            // Privacy + Honest Engine Disclosure + Samsung A54 Note
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = null,
                            tint = LifeEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = wc.privacyNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = wc.engineDisclosure,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = LifeAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = wc.samsungBatteryTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                )
                            } catch (_: Exception) {
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(wc.openBatterySettings)
                    }
                }
            }
        }
    }
}

private fun wakeWordStateColor(state: WakeWordState) = when (state) {
    WakeWordState.DISABLED -> LifeBluePrimary
    WakeWordState.STARTING -> LifeAmber
    WakeWordState.LISTENING -> LifeEmerald
    WakeWordState.WAKE_WORD_DETECTED -> LifeCyanAccent
    WakeWordState.PROCESSING -> LifeViolet
    WakeWordState.SPEAKING -> LifeCyanAccent
    WakeWordState.ERROR -> LifeCoral
    WakeWordState.PERMISSION_REQUIRED -> LifeAmber
}
