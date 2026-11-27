package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.system.JarvisVoicePreset
import com.example.ui.components.GlassmorphicHudCard
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisArcBlue
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisCrimsonAlert
import com.example.ui.theme.JarvisEmeraldOnline
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import kotlin.math.roundToLong

@Composable
fun ProfileSettingsScreen(
    profile: UserProfile,
    userEmail: String?,
    activeVoicePreset: JarvisVoicePreset = JarvisVoicePreset.JARVIS_PRIME,
    onSelectVoicePreset: (JarvisVoicePreset) -> Unit = {},
    initialElevenLabsKey: String = "",
    initialElevenLabsVoiceId: String = "JBFqnCBsd6RMkjVDRZzb",
    isElevenLabsActive: Boolean = false,
    onSaveElevenLabsConfig: (apiKey: String, voiceId: String) -> Unit = { _, _ -> },
    onSaveProfile: (
        ownerName: String,
        assistantName: String,
        languageCode: String,
        aiMode: String,
        voiceEnabled: Boolean,
        wakeWordEnabled: Boolean,
        speechRate: Long,
        speechPitch: Long
    ) -> Unit,
    onTestVoice: (text: String, lang: String) -> Unit,
    onSignOut: () -> Unit,
    onNavigateBackToHud: () -> Unit
) {
    BackHandler {
        onNavigateBackToHud()
    }

    var ownerName by remember(profile.ownerName) { mutableStateOf(profile.ownerName) }
    var assistantName by remember(profile.assistantName) { mutableStateOf(profile.assistantName) }
    var languageCode by remember(profile.languageCode) { mutableStateOf(profile.languageCode) }
    var aiMode by remember(profile.aiMode) { mutableStateOf(profile.aiMode) }
    var voiceEnabled by remember(profile.voiceEnabled) { mutableStateOf(profile.voiceEnabled) }
    var wakeWordEnabled by remember(profile.wakeWordEnabled) { mutableStateOf(profile.wakeWordEnabled) }
    var speechRate by remember(profile.speechRate) { mutableFloatStateOf(profile.speechRate.toFloat()) }
    var speechPitch by remember(profile.speechPitch) { mutableFloatStateOf(profile.speechPitch.toFloat()) }

    var elevenLabsApiKey by remember(initialElevenLabsKey) { mutableStateOf(initialElevenLabsKey) }
    var elevenLabsVoiceId by remember(initialElevenLabsVoiceId) { mutableStateOf(initialElevenLabsVoiceId) }
    var showElevenLabsKey by remember { mutableStateOf(false) }

    LaunchedEffect(profile) {
        ownerName = profile.ownerName
        assistantName = profile.assistantName
        languageCode = profile.languageCode
        aiMode = profile.aiMode
        voiceEnabled = profile.voiceEnabled
        wakeWordEnabled = profile.wakeWordEnabled
        speechRate = profile.speechRate.toFloat()
        speechPitch = profile.speechPitch.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "J.A.R.V.I.S. CORE PROTOCOLS",
            style = MaterialTheme.typography.headlineMedium,
            color = JarvisNeonCyan
        )
        Text(
            text = "Customize AI Personality, ElevenLabs Neural Voice, Language & Operating Mode",
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextSecondary
        )

        // 1. Identity & Personality Configuration
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = JarvisNeonCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "OWNER & AI IDENTITY",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisNeonCyan
                )
            }

            if (!userEmail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Authenticated Google Account: $userEmail",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisEmeraldOnline
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Owner Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisNeonCyan,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_owner_name_input")
                )

                OutlinedTextField(
                    value = assistantName,
                    onValueChange = { assistantName = it },
                    label = { Text("Assistant Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisNeonCyan,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_assistant_name_input")
                )
            }
        }

        // 2. Language Selector (English / Tamil / Bilingual) & Online/Offline AI Mode
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisArcBlue
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = JarvisArcBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "LANGUAGE & NEURAL MODE",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisArcBlue
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "ACTIVE LANGUAGE PROTOCOL",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextSecondary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "EN" to "English Only",
                    "TA" to "தமிழ் (Tamil)",
                    "BOTH" to "Bilingual (EN + தமிழ்)"
                ).forEach { (code, label) ->
                    val selected = languageCode == code
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) JarvisNeonCyan else JarvisGlassSurface)
                            .border(1.dp, JarvisNeonCyan, RoundedCornerShape(12.dp))
                            .clickable { languageCode = code }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag("settings_lang_$code")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) JarvisBlack else JarvisTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "OPERATING ENGINE MODE",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextSecondary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    "ONLINE" to "ONLINE (Kalam Jarvis AI)",
                    "OFFLINE" to "OFFLINE (Local Command Mode)"
                ).forEach { (mode, title) ->
                    val selected = aiMode == mode
                    val activeAccent = if (mode == "ONLINE") JarvisEmeraldOnline else JarvisAmberGold
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) activeAccent.copy(alpha = 0.22f) else JarvisGlassSurface)
                            .border(1.5.dp, if (selected) activeAccent else JarvisGlassBorder, RoundedCornerShape(12.dp))
                            .clickable { aiMode = mode }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                            .testTag("settings_mode_$mode")
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) activeAccent else JarvisTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 3. Premium Original Voice Selector
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = JarvisNeonCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "PREMIUM ORIGINAL VOICE • குரல் தேர்வு",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisNeonCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                JarvisVoicePreset.entries.forEach { preset ->
                    val isSelected = activeVoicePreset == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) JarvisNeonCyan.copy(alpha = 0.22f) else JarvisGlassSurface)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) JarvisNeonCyan else JarvisGlassBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                onSelectVoicePreset(preset)
                                onTestVoice(
                                    if (languageCode == "TA") "வணக்கம் கலாம்! நான் கலாம் ஜார்விஸ் பேசுகிறேன்."
                                    else "Hello Kalam, Kalam Jarvis premium voice is active.",
                                    if (languageCode == "TA") "TA" else "EN"
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("voice_preset_option_${preset.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.tamilLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) JarvisNeonCyan else JarvisTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = JarvisTextSecondary
                            )
                        }
                        Text(
                            text = if (isSelected) "ACTIVE" else "SELECT",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) JarvisEmeraldOnline else JarvisNeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 4. ElevenLabs Neural Voice API Configuration (Device Local + Secrets Panel Support)
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = if (isElevenLabsActive || elevenLabsApiKey.isNotBlank()) JarvisEmeraldOnline else JarvisAmberGold
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = JarvisNeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ELEVENLABS NEURAL VOICE API",
                        style = MaterialTheme.typography.titleLarge,
                        color = JarvisNeonCyan
                    )
                }
                Text(
                    text = if (isElevenLabsActive || elevenLabsApiKey.isNotBlank()) "ELEVENLABS ACTIVE" else "ANDROID TTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isElevenLabsActive || elevenLabsApiKey.isNotBlank()) JarvisEmeraldOnline else JarvisAmberGold,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Set ELEVENLABS_API_KEY in AI Studio Secrets or enter your ElevenLabs API key below to enable ultra-realistic multilingual (English & தமிழ்) neural speech.",
                style = MaterialTheme.typography.bodySmall,
                color = JarvisTextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = elevenLabsApiKey,
                onValueChange = {
                    elevenLabsApiKey = it
                    onSaveElevenLabsConfig(it, elevenLabsVoiceId)
                },
                label = { Text("ElevenLabs API Key (xi-api-key)") },
                placeholder = { Text("Paste sk_... key here or in AI Studio Secrets") },
                singleLine = true,
                visualTransformation = if (showElevenLabsKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showElevenLabsKey = !showElevenLabsKey }) {
                        Icon(
                            imageVector = if (showElevenLabsKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle API Key Visibility",
                            tint = JarvisNeonCyan
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisNeonCyan,
                    unfocusedBorderColor = JarvisGlassBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_elevenlabs_api_key_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = elevenLabsVoiceId,
                onValueChange = {
                    elevenLabsVoiceId = it
                    onSaveElevenLabsConfig(elevenLabsApiKey, it)
                },
                label = { Text("ElevenLabs Voice ID (Default: George JARVIS)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = JarvisNeonCyan,
                    unfocusedBorderColor = JarvisGlassBorder,
                    focusedTextColor = JarvisTextPrimary,
                    unfocusedTextColor = JarvisTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_elevenlabs_voice_id_input")
            )
        }

        // 4. Voice Settings & Wake-Word Configuration
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = JarvisNeonCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "VOICE SYNTHESIS & WAKE-WORD",
                    style = MaterialTheme.typography.titleLarge,
                    color = JarvisNeonCyan
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Natural Voice Responses (TTS)",
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "Speak JARVIS replies aloud in English and Tamil",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }
                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = { voiceEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = JarvisBlack,
                        checkedTrackColor = JarvisNeonCyan
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wake-Word Protocol: \"Hey Jarvis\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = JarvisTextPrimary
                    )
                    Text(
                        text = "Respond: \"Yes Kalam, I'm listening. How can I help you?\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisTextSecondary
                    )
                }
                Switch(
                    checked = wakeWordEnabled,
                    onCheckedChange = { wakeWordEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = JarvisBlack,
                        checkedTrackColor = JarvisEmeraldOnline
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Speech Rate: ${speechRate.roundToLong()}% (${String.format("%.2fx", speechRate / 100f)})",
                style = MaterialTheme.typography.labelLarge,
                color = JarvisNeonCyan
            )
            Slider(
                value = speechRate,
                onValueChange = { speechRate = it },
                valueRange = 50f..200f,
                colors = SliderDefaults.colors(
                    thumbColor = JarvisNeonCyan,
                    activeTrackColor = JarvisNeonCyan
                )
            )

            Text(
                text = "Voice Pitch: ${speechPitch.roundToLong()}% (${String.format("%.2fx", speechPitch / 100f)})",
                style = MaterialTheme.typography.labelLarge,
                color = JarvisArcBlue
            )
            Slider(
                value = speechPitch,
                onValueChange = { speechPitch = it },
                valueRange = 50f..200f,
                colors = SliderDefaults.colors(
                    thumbColor = JarvisArcBlue,
                    activeTrackColor = JarvisArcBlue
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onTestVoice("Yes Kalam, I'm listening. How can I help you?", "EN")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = JarvisNeonCyan)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("TEST EN VOICE", color = JarvisNeonCyan)
                }

                OutlinedButton(
                    onClick = {
                        onTestVoice("வணக்கம் கலாம், நான் ஜார்விஸ் பேசுகிறேன். உங்களுக்கு எப்படி உதவ முடியும்?", "TA")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = JarvisArcBlue)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("TEST தமிழ்", color = JarvisArcBlue)
                }
            }
        }

        // Save & Sign Out Buttons
        Button(
            onClick = {
                onSaveElevenLabsConfig(elevenLabsApiKey, elevenLabsVoiceId)
                onSaveProfile(
                    ownerName,
                    assistantName,
                    languageCode,
                    aiMode,
                    voiceEnabled,
                    wakeWordEnabled,
                    speechRate.roundToLong(),
                    speechPitch.roundToLong()
                )
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = JarvisNeonCyan,
                contentColor = JarvisBlack
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_profile_settings_button")
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SAVE JARVIS CONFIGURATION",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = "Sign Out",
                tint = JarvisCrimsonAlert
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "DISCONNECT GOOGLE SESSION",
                style = MaterialTheme.typography.titleMedium,
                color = JarvisCrimsonAlert
            )
        }
    }
}
