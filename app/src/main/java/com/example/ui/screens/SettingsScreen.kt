package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.JarvisPreferences
import com.example.data.model.PreferredLanguage
import com.example.data.model.TtsMode
import com.example.ui.components.ChamferedHudPanel
import com.example.ui.theme.HudAlertRed
import com.example.ui.theme.HudBlueDeep
import com.example.ui.theme.HudCyanBright
import com.example.ui.theme.HudCyanCore
import com.example.ui.theme.HudOnlineGreen
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.HudVoidBlack
import com.example.ui.theme.HudWarningAmber
import com.example.ui.theme.ShareTechMonoFontFamily
import com.example.voice.ActiveTtsEngine
import java.util.Locale

@Composable
fun SettingsScreen(
    preferences: JarvisPreferences,
    isElevenLabsConfigured: Boolean,
    activeTtsEngine: ActiveTtsEngine,
    ttsLastError: String?,
    onSavePreferences: (JarvisPreferences) -> Unit,
    onReplayTestVoice: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var voiceId by remember { mutableStateOf(preferences.voiceId) }
    var speed by remember { mutableDoubleStateOf(preferences.voiceSpeed) }
    var stability by remember { mutableDoubleStateOf(preferences.voiceStability) }
    var similarity by remember { mutableDoubleStateOf(preferences.voiceSimilarityBoost) }
    var volume by remember { mutableDoubleStateOf(preferences.voiceVolume) }
    var wakeWord by remember { mutableStateOf(preferences.wakeWord) }
    var wakeWordEnabled by remember { mutableStateOf(preferences.wakeWordEnabled) }
    var autoSpeakEnabled by remember { mutableStateOf(preferences.autoSpeakEnabled) }
    var ttsMode by remember { mutableStateOf(preferences.parsedTtsMode) }
    var locationLabel by remember { mutableStateOf(preferences.locationLabel) }
    var language by remember { mutableStateOf(preferences.parsedLanguage) }

    LaunchedEffect(preferences) {
        voiceId = preferences.voiceId
        speed = preferences.voiceSpeed
        stability = preferences.voiceStability
        similarity = preferences.voiceSimilarityBoost
        volume = preferences.voiceVolume
        wakeWord = preferences.wakeWord
        wakeWordEnabled = preferences.wakeWordEnabled
        autoSpeakEnabled = preferences.autoSpeakEnabled
        ttsMode = preferences.parsedTtsMode
        locationLabel = preferences.locationLabel
        language = preferences.parsedLanguage
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SYSTEM & API STATUS", style = MaterialTheme.typography.titleSmall, color = HudCyanBright)
                StatusBadgeRow("Gemini AI Core", "ONLINE (App Check)", HudOnlineGreen)
                StatusBadgeRow("Cloud Memory", "FIRESTORE SYNCED", HudOnlineGreen)
                StatusBadgeRow(
                    "ElevenLabs Voice",
                    if (isElevenLabsConfigured) "KEY CONFIGURED" else "SET IN SECRETS PANEL",
                    if (isElevenLabsConfigured) HudOnlineGreen else HudWarningAmber
                )
                StatusBadgeRow("Active Audio Engine", activeTtsEngine.label, HudCyanCore)
                if (!ttsLastError.isNullOrBlank()) {
                    Text(ttsLastError, style = MaterialTheme.typography.labelSmall, color = HudAlertRed)
                }
                if (!isElevenLabsConfigured) {
                    Text(
                        "Add ELEVENLABS_API_KEY via the AI Studio Secrets panel to enable neural ElevenLabs speech. Device TTS operates seamlessly until then.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HudTextSecondary
                    )
                }
            }
        }

        ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ELEVENLABS VOICE CONTROLS", style = MaterialTheme.typography.titleSmall, color = HudCyanBright)

                OutlinedTextField(
                    value = voiceId,
                    onValueChange = { voiceId = it },
                    label = { Text("Voice ID (Non-Secret)", color = HudTextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudCyanBright,
                        unfocusedBorderColor = HudBlueDeep,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("voice_id_input")
                )

                Text("TTS ENGINE MODE", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TtsMode.entries.forEach { mode ->
                        FilterChip(
                            selected = ttsMode == mode,
                            onClick = { ttsMode = mode },
                            label = { Text(mode.name, fontSize = 10.sp) }
                        )
                    }
                }

                HudSlider("Voice Speed", "${String.format(Locale.US, "%.2f", speed)}x", speed.toFloat(), 0.7f..1.2f) {
                    speed = it.toDouble()
                }
                HudSlider("Stability", "${(stability * 100).toInt()}%", stability.toFloat(), 0f..1f) {
                    stability = it.toDouble()
                }
                HudSlider("Similarity Boost", "${(similarity * 100).toInt()}%", similarity.toFloat(), 0f..1f) {
                    similarity = it.toDouble()
                }
                HudSlider("Volume", "${(volume * 100).toInt()}%", volume.toFloat(), 0f..1f) {
                    volume = it.toDouble()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Speak Responses", style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
                    Switch(
                        checked = autoSpeakEnabled,
                        onCheckedChange = { autoSpeakEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = HudVoidBlack, checkedTrackColor = HudCyanBright)
                    )
                }

                OutlinedButton(
                    onClick = onReplayTestVoice,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().testTag("test_voice_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = HudCyanBright, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("REPLAY LAST RESPONSE", fontFamily = ShareTechMonoFontFamily, color = HudCyanBright)
                }
            }
        }

        ChamferedHudPanel(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("WAKE WORD & LANGUAGE", style = MaterialTheme.typography.titleSmall, color = HudCyanBright)

                OutlinedTextField(
                    value = wakeWord,
                    onValueChange = { wakeWord = it },
                    label = { Text("Wake Phrase", color = HudTextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudCyanBright,
                        unfocusedBorderColor = HudBlueDeep,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Wake Word Mode", style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
                    Switch(
                        checked = wakeWordEnabled,
                        onCheckedChange = { wakeWordEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = HudVoidBlack, checkedTrackColor = HudCyanBright)
                    )
                }

                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text("HUD Location", color = HudTextSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = HudCyanBright,
                        unfocusedBorderColor = HudBlueDeep,
                        focusedTextColor = HudTextPrimary,
                        unfocusedTextColor = HudTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("ASSISTANT LANGUAGE", style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PreferredLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = {
                                Text(
                                    when (lang) {
                                        PreferredLanguage.AUTO -> "Auto"
                                        PreferredLanguage.ENGLISH -> "EN"
                                        PreferredLanguage.URDU -> "اردو"
                                        PreferredLanguage.ROMAN_URDU -> "Roman"
                                    },
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
            }
        }

        Button(
            onClick = {
                onSavePreferences(
                    JarvisPreferences(
                        voiceId = voiceId.trim().ifEmpty { JarvisPreferences.DEFAULT_VOICE_ID },
                        voiceSpeed = speed,
                        voiceStability = stability,
                        voiceSimilarityBoost = similarity,
                        voiceVolume = volume,
                        wakeWord = wakeWord.trim().ifEmpty { "Hey JARVIS" },
                        wakeWordEnabled = wakeWordEnabled,
                        autoSpeakEnabled = autoSpeakEnabled,
                        ttsMode = ttsMode.name,
                        locationLabel = locationLabel.trim().ifEmpty { "Pakistan" },
                        preferredLanguage = language.name
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = HudCyanBright, contentColor = HudVoidBlack),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button")
        ) {
            Text("SAVE CONFIGURATION", fontFamily = ShareTechMonoFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, null, tint = HudAlertRed, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("SIGN OUT", fontFamily = ShareTechMonoFontFamily, color = HudAlertRed)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun StatusBadgeRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = if (color == HudOnlineGreen) Icons.Filled.CheckCircle else Icons.Filled.Info,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
        }
        Text(value, fontFamily = ShareTechMonoFontFamily, fontSize = 10.sp, color = color)
    }
}

@Composable
private fun HudSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = HudTextPrimary)
            Text(valueText, fontFamily = ShareTechMonoFontFamily, fontSize = 12.sp, color = HudCyanBright)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = HudCyanBright,
                activeTrackColor = HudCyanCore,
                inactiveTrackColor = HudBlueDeep
            )
        )
    }
}
