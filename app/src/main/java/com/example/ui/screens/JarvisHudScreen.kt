package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.JarvisCoreState
import com.example.data.model.JarvisPreferences
import com.example.data.model.SystemTelemetry
import com.example.ui.components.ChamferedHudPanel
import com.example.ui.components.HolographicGlobe
import com.example.ui.components.HudHeaderBanner
import com.example.ui.components.JarvisArcCore
import com.example.ui.components.LiveClockCard
import com.example.ui.components.LocationCard
import com.example.ui.components.NetworkSpeedCard
import com.example.ui.components.PerformanceChartCard
import com.example.ui.components.QuickAccessCard
import com.example.ui.components.SystemStatusCard
import com.example.ui.components.TemperatureFanCard
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudPanelBg
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.HudVoidBlack
import com.example.ui.theme.ShareTechMonoFontFamily

@Composable
fun JarvisHudScreen(
    coreState: JarvisCoreState,
    statusMessage: String,
    dialogTitle: String,
    dialogText: String,
    partialTranscript: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    errorBanner: String?,
    showVoicePopupFallback: Boolean,
    telemetry: SystemTelemetry,
    preferences: JarvisPreferences,
    onMicClick: () -> Unit,
    onVoicePopupClick: () -> Unit,
    onWakeModeClick: () -> Unit,
    onSendText: (String) -> Unit,
    onStopAudio: () -> Unit,
    onReplayAudio: () -> Unit,
    onDismissError: () -> Unit,
    onOpenMemory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenMail: () -> Unit,
    onRequestShutdown: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            // Exact 3-column holographic layout matching the supplied reference image
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT COLUMN: System Status, Globe, Location, Time, Voice Control
                Column(
                    modifier = Modifier
                        .weight(0.26f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemStatusCard(telemetry = telemetry)
                    HolographicGlobe(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                    )
                    LocationCard(locationLabel = preferences.locationLabel)
                    LiveClockCard()
                    VoiceControlCard(
                        coreState = coreState,
                        statusMessage = statusMessage,
                        partialTranscript = partialTranscript,
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        rmsLevel = rmsLevel,
                        showVoicePopupFallback = showVoicePopupFallback,
                        onMicClick = onMicClick,
                        onVoicePopupClick = onVoicePopupClick
                    )
                }

                // CENTER COLUMN: JARVIS Banner, Animated Arc Core, Dialogue Box, Command Input
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    HudHeaderBanner(
                        subtitle = if (coreState == JarvisCoreState.ERROR) "SYSTEM ALERT" else "AI ASSISTANT ONLINE",
                        accentColor = if (coreState == JarvisCoreState.ERROR) HudAlertRed else HudCyanBright
                    )

                    JarvisArcCore(
                        coreState = coreState,
                        rmsLevel = rmsLevel,
                        onCoreTap = onMicClick,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                    )

                    ErrorStrip(errorBanner = errorBanner, onDismiss = onDismissError)

                    DialogueDisplayCard(
                        title = dialogTitle,
                        body = dialogText,
                        isSpeaking = isSpeaking,
                        onReplay = onReplayAudio,
                        onStop = onStopAudio
                    )

                    Spacer(Modifier.height(6.dp))

                    CommandInputBar(
                        value = inputText,
                        onValueChange = { inputText = it },
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        onMicClick = onMicClick,
                        onStopClick = onStopAudio,
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSendText(inputText)
                                inputText = ""
                            }
                        }
                    )
                }

                // RIGHT COLUMN: Quick Access, Performance, Temperature, Network Speed
                Column(
                    modifier = Modifier
                        .weight(0.26f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickAccessCard(
                        onFilesClick = onOpenMemory,
                        onSettingsClick = onOpenSettings,
                        onBrowserClick = onOpenBrowser,
                        onMediaClick = onOpenMedia,
                        onMailClick = onOpenMail,
                        onShutdownClick = onRequestShutdown
                    )
                    PerformanceChartCard(history = telemetry.cpuHistory)
                    TemperatureFanCard(
                        temperatureCelsius = telemetry.temperatureCelsius,
                        fanPercent = telemetry.fanLoadPercent
                    )
                    NetworkSpeedCard(
                        downloadMbps = telemetry.downloadMbps,
                        uploadMbps = telemetry.uploadMbps,
                        connected = telemetry.networkConnected
                    )
                }
            }
        } else {
            // Compact portrait Stark cockpit keeping exact HUD visual identity
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Compact top telemetry pill strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CPU ${telemetry.cpuPercent}% • RAM ${telemetry.ramPercent}%",
                        fontFamily = ShareTechMonoFontFamily,
                        fontSize = 10.sp,
                        color = HudTextSecondary
                    )
                    Text(
                        text = if (telemetry.networkConnected) "● ${telemetry.networkType} ${String.format("%.1f", telemetry.downloadMbps)} Mbps" else "● OFFLINE",
                        fontFamily = ShareTechMonoFontFamily,
                        fontSize = 10.sp,
                        color = if (telemetry.networkConnected) HudCyanBright else HudAlertRed
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    JarvisArcCore(
                        coreState = coreState,
                        rmsLevel = rmsLevel,
                        onCoreTap = onMicClick,
                        modifier = Modifier
                            .fillMaxHeight(0.95f)
                            .padding(vertical = 2.dp)
                    )
                }

                ErrorStrip(errorBanner = errorBanner, onDismiss = onDismissError)

                DialogueDisplayCard(
                    title = dialogTitle,
                    body = dialogText,
                    isSpeaking = isSpeaking,
                    onReplay = onReplayAudio,
                    onStop = onStopAudio
                )

                VoiceControlCard(
                    coreState = coreState,
                    statusMessage = statusMessage,
                    partialTranscript = partialTranscript,
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    rmsLevel = rmsLevel,
                    showVoicePopupFallback = showVoicePopupFallback,
                    onMicClick = onMicClick,
                    onVoicePopupClick = onVoicePopupClick
                )

                // Quick action voice command chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickCommandChip("Wake: ${preferences.wakeWord}", onWakeModeClick)
                    QuickCommandChip("Time") { onSendText("What time is it?") }
                    QuickCommandChip("YouTube") { onSendText("Open YouTube") }
                    QuickCommandChip("Weather") { onSendText("Tell me the weather") }
                    QuickCommandChip("Google") { onSendText("Open Google") }
                }

                CommandInputBar(
                    value = inputText,
                    onValueChange = { inputText = it },
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    onMicClick = onMicClick,
                    onStopClick = onStopAudio,
                    onSend = {
                        if (inputText.isNotBlank()) {
                            onSendText(inputText)
                            inputText = ""
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun VoiceControlCard(
    coreState: JarvisCoreState,
    statusMessage: String,
    partialTranscript: String,
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    showVoicePopupFallback: Boolean,
    onMicClick: () -> Unit,
    onVoicePopupClick: () -> Unit
) {
    ChamferedHudPanel(
        borderColor = if (coreState == JarvisCoreState.ERROR) HudAlertRed else HudCyanCore,
        contentPadding = 10.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) HudCyanBright else HudBlueDeep.copy(alpha = 0.65f)
                        )
                        .border(1.5.dp, HudCyanBright, CircleShape)
                        .testTag("voice_control_mic_button")
                        .clickable(onClick = onMicClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                        contentDescription = "Toggle voice listening",
                        tint = if (isListening) HudVoidBlack else HudCyanBright,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VOICE CONTROL",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextSecondary
                    )
                    VoiceWaveformVisualizer(
                        isListening = isListening,
                        isSpeaking = isSpeaking,
                        isError = coreState == JarvisCoreState.ERROR,
                        rmsLevel = rmsLevel,
                        height = 24.dp
                    )
                    Text(
                        text = partialTranscript.ifBlank { statusMessage },
                        fontFamily = ShareTechMonoFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = if (coreState == JarvisCoreState.ERROR) HudAlertRed else HudTextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (showVoicePopupFallback) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    QuickCommandChip("Try Voice Popup", onVoicePopupClick)
                }
            }
        }
    }
}

@Composable
private fun DialogueDisplayCard(
    title: String,
    body: String,
    isSpeaking: Boolean,
    onReplay: () -> Unit,
    onStop: () -> Unit
) {
    ChamferedHudPanel(
        borderColor = HudCyanBright,
        contentPadding = 12.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = HudTextPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = HudTextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onReplay, modifier = Modifier.testTag("replay_audio_button")) {
                    Icon(Icons.Filled.Replay, "Replay response", tint = HudCyanBright, modifier = Modifier.size(20.dp))
                }
                if (isSpeaking) {
                    IconButton(onClick = onStop, modifier = Modifier.testTag("stop_audio_button")) {
                        Icon(Icons.Filled.Stop, "Stop speaking", tint = HudAlertRed, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    onMicClick: () -> Unit,
    onStopClick: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("Ask JARVIS anything...", color = HudTextMuted, fontSize = 13.sp) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = HudCyanBright,
                unfocusedBorderColor = HudBlueDeep,
                focusedTextColor = HudTextPrimary,
                unfocusedTextColor = HudTextPrimary,
                focusedContainerColor = HudPanelBg,
                unfocusedContainerColor = HudPanelBg
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .weight(1f)
                .testTag("command_text_input")
        )
        IconButton(
            onClick = onMicClick,
            modifier = Modifier
                .background(if (isListening) HudCyanBright else HudPanelBg, RoundedCornerShape(8.dp))
                .border(1.dp, HudCyanCore, RoundedCornerShape(8.dp))
                .testTag("input_bar_mic_button")
        ) {
            Icon(
                imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                contentDescription = "Microphone",
                tint = if (isListening) HudVoidBlack else HudCyanBright,
                modifier = Modifier.size(20.dp)
            )
        }
        if (isSpeaking) {
            IconButton(
                onClick = onStopClick,
                modifier = Modifier
                    .background(HudAlertRed.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                    .border(1.dp, HudAlertRed, RoundedCornerShape(8.dp))
                    .testTag("input_bar_stop_button")
            ) {
                Icon(Icons.Filled.Stop, "Stop audio", tint = HudAlertRed, modifier = Modifier.size(20.dp))
            }
        }
        IconButton(
            onClick = onSend,
            modifier = Modifier
                .background(HudCyanBright, RoundedCornerShape(8.dp))
                .testTag("send_command_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send command",
                tint = HudVoidBlack,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun QuickCommandChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(HudPanelBg)
            .border(1.dp, HudCyanCore.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = ShareTechMonoFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = HudCyanBright
        )
    }
}

@Composable
private fun ErrorStrip(errorBanner: String?, onDismiss: () -> Unit) {
    AnimatedVisibility(visible = !errorBanner.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(HudAlertRed.copy(alpha = 0.18f))
                .border(1.dp, HudAlertRed, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = errorBanner.orEmpty(),
                fontFamily = ShareTechMonoFontFamily,
                fontSize = 11.sp,
                color = HudTextPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, "Dismiss error", tint = HudAlertRed, modifier = Modifier.size(18.dp))
            }
        }
    }
}
