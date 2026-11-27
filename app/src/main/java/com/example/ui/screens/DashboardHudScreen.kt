package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.DeviceTelemetry
import com.example.data.UserProfile
import com.example.system.JarvisVoicePreset
import com.example.ui.components.GlassmorphicHudCard
import com.example.ui.components.JarvisOrbVisualizer
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisArcBlue
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisCrimsonAlert
import com.example.ui.theme.JarvisEmeraldOnline
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.AiThinkingState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun DashboardHudScreen(
    profile: UserProfile,
    telemetry: DeviceTelemetry,
    latestMessages: List<ChatMessage>,
    aiThinkingState: AiThinkingState,
    isListening: Boolean,
    isSpeaking: Boolean,
    isMuted: Boolean,
    isContinuousAutoListen: Boolean = false,
    activeVoicePreset: JarvisVoicePreset = JarvisVoicePreset.JARVIS_PRIME,
    ttsStatusText: String,
    voiceAmplitude: Float,
    partialTranscript: String,
    isFlashlightOn: Boolean,
    onMicClick: () -> Unit,
    onToggleContinuousAutoListen: (Boolean) -> Unit = {},
    onCycleVoicePreset: () -> Unit = {},
    onWakeWordSimulate: () -> Unit,
    onReplayResponse: (String, String) -> Unit,
    onToggleMute: () -> Unit,
    onStopSpeaking: () -> Unit,
    onUpdateVoiceSpeedPitch: (rate: Long, pitch: Long) -> Unit,
    onSendCommand: (String) -> Unit,
    onToggleLanguage: (String) -> Unit,
    onToggleAiMode: (String) -> Unit
) {
    var currentClock by remember { mutableStateOf("") }
    var currentDate by remember { mutableStateOf("") }
    var chatInput by remember { mutableStateOf("") }
    var showVoiceTuner by remember { mutableStateOf(false) }

    var rateSlider by remember(profile.speechRate) { mutableFloatStateOf(profile.speechRate.toFloat()) }
    var pitchSlider by remember(profile.speechPitch) { mutableFloatStateOf(profile.speechPitch.toFloat()) }

    LaunchedEffect(Unit) {
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
        while (true) {
            val now = Date()
            currentClock = timeFormat.format(now)
            currentDate = dateFormat.format(now)
            delay(1000L)
        }
    }

    val isOnlineMode = profile.aiMode == "ONLINE" && telemetry.isNetworkOnline

    val latestJarvisMessage = latestMessages.lastOrNull { it.sender == "JARVIS" }
    val latestJarvisReply = when (aiThinkingState) {
        is AiThinkingState.Streaming -> aiThinkingState.partialText
        is AiThinkingState.Thinking -> if (profile.languageCode == "TA") {
            "கலாம் ஜார்விஸ் சிந்திக்கிறது..."
        } else {
            "Kalam Jarvis is thinking..."
        }
        is AiThinkingState.Error -> aiThinkingState.message
        AiThinkingState.Idle -> latestJarvisMessage?.text
            ?: if (profile.languageCode == "TA") {
                "வணக்கம் கலாம்! நான் கலாம் ஜார்விஸ் தயாராக இருக்கிறேன். மைக்கை ஒரு முறை தட்டி தொடர்ந்து பேசலாம்."
            } else {
                "Yes Kalam, I'm listening. Tap the core once for hands-free voice conversation."
            }
    }
    val latestReplyLang = latestJarvisMessage?.language
        ?: if (profile.languageCode == "TA") "TA" else "EN"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean, Bold Top Header Card: KALAM JARVIS Title, Status, Clock & Language Buttons
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(JarvisNeonCyan, JarvisArcBlue)),
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hud_banner_1795619045726),
                contentDescription = "Kalam Jarvis HUD",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                JarvisBlack.copy(alpha = 0.72f),
                                JarvisBlack.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "KALAM JARVIS",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = JarvisNeonCyan,
                            modifier = Modifier.testTag("welcome_kalam_text")
                        )
                        Text(
                            text = "$currentClock  •  $currentDate",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = JarvisTextPrimary,
                            modifier = Modifier.testTag("hud_clock_text")
                        )
                    }

                    // Bold ONLINE / OFFLINE Badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isOnlineMode) JarvisEmeraldOnline.copy(alpha = 0.22f)
                                else JarvisAmberGold.copy(alpha = 0.22f)
                            )
                            .border(
                                1.5.dp,
                                if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold,
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                val nextMode = if (profile.aiMode == "ONLINE") "OFFLINE" else "ONLINE"
                                onToggleAiMode(nextMode)
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("ai_status_badge")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold)
                        )
                        Text(
                            text = if (isOnlineMode) "ONLINE" else "OFFLINE",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold
                        )
                    }
                }

                // Clean Language Bar + Battery/RAM Info in One Bold Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = null,
                            tint = JarvisEmeraldOnline,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${telemetry.batteryPercentage}%  •  RAM ${telemetry.availableRamGb}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisTextPrimary
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("TA" to "தமிழ்", "EN" to "EN", "BOTH" to "தமிழ்+EN").forEach { (code, label) ->
                            val selected = profile.languageCode == code
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (selected) JarvisBlack else JarvisNeonCyan,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) JarvisNeonCyan else JarvisGlassSurface)
                                    .border(1.5.dp, JarvisNeonCyan, RoundedCornerShape(10.dp))
                                    .clickable { onToggleLanguage(code) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("lang_chip_$code")
                            )
                        }
                    }
                }
            }
        }

        // 2. Main Interactive KALAM JARVIS Voice Core Card (One-Tap Hands-Free Continuous Listening)
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = when {
                isListening -> JarvisEmeraldOnline
                isSpeaking -> JarvisNeonCyan
                else -> JarvisArcBlue
            }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Bar inside Core Card: Voice Preset Pill & "HEY JARVIS" Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tap to cycle Premium Original Voice Style
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JarvisArcBlue.copy(alpha = 0.18f))
                            .border(1.5.dp, JarvisArcBlue, RoundedCornerShape(50))
                            .clickable { onCycleVoicePreset() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("voice_preset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Change Premium Voice",
                            tint = JarvisNeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = activeVoicePreset.tamilLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisTextPrimary,
                            maxLines = 1
                        )
                    }

                    // Instant Wake-Word Greeting Button
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JarvisNeonCyan.copy(alpha = 0.20f))
                            .border(1.5.dp, JarvisNeonCyan, RoundedCornerShape(50))
                            .clickable { onWakeWordSimulate() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("hey_jarvis_wake_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "Hey Jarvis",
                            tint = JarvisNeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "HEY JARVIS",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisNeonCyan
                        )
                    }
                }

                // Glowing Center Visualizer Orb — Tap Once for Continuous Hands-Free Conversation!
                JarvisOrbVisualizer(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isThinking = aiThinkingState is AiThinkingState.Thinking || aiThinkingState is AiThinkingState.Streaming,
                    voiceAmplitude = voiceAmplitude,
                    orbSize = 195.dp,
                    onClick = onMicClick
                )

                // Bold Hands-Free Auto-Mic Status Pill
                val autoMicActive = isListening || isContinuousAutoListen
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (autoMicActive) JarvisEmeraldOnline.copy(alpha = 0.22f)
                            else JarvisGlassSurface
                        )
                        .border(
                            width = 1.5.dp,
                            color = if (autoMicActive) JarvisEmeraldOnline else JarvisNeonCyan,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable { onMicClick() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("auto_mic_status_pill")
                ) {
                    Icon(
                        imageVector = if (autoMicActive) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = null,
                        tint = if (autoMicActive) JarvisEmeraldOnline else JarvisNeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isListening -> "கேட்டுக்கொண்டிருக்கிறேன்... (AUTO-MIC ON)"
                            isSpeaking && isContinuousAutoListen -> "ஜார்விஸ் பேசுகிறது • அடுத்து மைக் ஆன் ஆகும்"
                            isContinuousAutoListen -> "AUTO-MIC ON • தொடர்ந்து பேசலாம்"
                            else -> "ஒரு முறை தட்டி தொடர்ந்து பேசுங்கள் (TAP MIC)"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (autoMicActive) JarvisEmeraldOnline else JarvisNeonCyan,
                        textAlign = TextAlign.Center
                    )
                }

                // Live Spoken Transcript Box
                if (partialTranscript.isNotBlank()) {
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = JarvisNeonCyan,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(JarvisNeonCyan.copy(alpha = 0.12f))
                            .padding(10.dp)
                    )
                }

                // Bold, Clean JARVIS Reply Display Card + Large Voice Action Buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(JarvisBlack.copy(alpha = 0.82f))
                        .border(
                            width = 1.5.dp,
                            color = if (isSpeaking) JarvisNeonCyan else JarvisGlassBorder,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isSpeaking -> JarvisNeonCyan
                                            isMuted -> JarvisCrimsonAlert
                                            else -> JarvisEmeraldOnline
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    isSpeaking -> "KALAM JARVIS SPEAKING..."
                                    isMuted -> "VOICE MUTED (ஒலி ஆஃப்)"
                                    else -> "KALAM JARVIS RESPONSE"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isSpeaking) JarvisNeonCyan else JarvisArcBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { showVoiceTuner = !showVoiceTuner },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (showVoiceTuner) JarvisNeonCyan.copy(alpha = 0.25f)
                                    else JarvisGlassSurface
                                )
                                .testTag("toggle_voice_tuner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Voice Speed and Pitch",
                                tint = JarvisNeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Bold, high-contrast response text
                    Text(
                        text = latestJarvisReply,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 19.sp,
                            lineHeight = 26.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = JarvisTextPrimary,
                        maxLines = 7,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("jarvis_latest_response_text")
                    )

                    // Clean, Bold Voice Controls Row: SPEAK (Replay), MUTE/UNMUTE, STOP
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Replay Response Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(JarvisNeonCyan)
                                .clickable {
                                    onReplayResponse(latestJarvisReply, latestReplyLang)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("replay_speech_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = "Replay voice response",
                                tint = JarvisBlack,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "மீண்டும் கேள் (SPEAK)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = JarvisBlack,
                                maxLines = 1
                            )
                        }

                        // 2. Mute / Unmute Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isMuted) JarvisCrimsonAlert.copy(alpha = 0.25f)
                                    else JarvisEmeraldOnline.copy(alpha = 0.20f)
                                )
                                .border(
                                    1.5.dp,
                                    if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onToggleMute() }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("mute_unmute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute voice" else "Mute voice",
                                tint = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isMuted) "UNMUTE" else "MUTE",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                maxLines = 1
                            )
                        }

                        // 3. Stop Button when actively speaking
                        if (isSpeaking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(JarvisCrimsonAlert)
                                    .clickable { onStopSpeaking() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("stop_speaking_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop speaking",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "STOP",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Collapsible Voice Speed, Pitch & Premium Voice Selector
                    AnimatedVisibility(visible = showVoiceTuner) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(JarvisGlassSurface)
                                .border(1.dp, JarvisNeonCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "PREMIUM VOICE STYLE: ${activeVoicePreset.displayName}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = JarvisNeonCyan
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "SPEED: ${String.format(Locale.US, "%.2fx", rateSlider / 100f)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = JarvisTextPrimary
                                )
                                Text(
                                    text = "PITCH: ${String.format(Locale.US, "%.2fx", pitchSlider / 100f)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = JarvisArcBlue
                                )
                            }

                            Slider(
                                value = rateSlider,
                                onValueChange = {
                                    rateSlider = it
                                    onUpdateVoiceSpeedPitch(rateSlider.roundToLong(), pitchSlider.roundToLong())
                                },
                                valueRange = 50f..200f,
                                colors = SliderDefaults.colors(
                                    thumbColor = JarvisNeonCyan,
                                    activeTrackColor = JarvisNeonCyan
                                ),
                                modifier = Modifier.testTag("hud_speech_rate_slider")
                            )

                            Slider(
                                value = pitchSlider,
                                onValueChange = {
                                    pitchSlider = it
                                    onUpdateVoiceSpeedPitch(rateSlider.roundToLong(), pitchSlider.roundToLong())
                                },
                                valueRange = 50f..200f,
                                colors = SliderDefaults.colors(
                                    thumbColor = JarvisArcBlue,
                                    activeTrackColor = JarvisArcBlue
                                ),
                                modifier = Modifier.testTag("hud_speech_pitch_slider")
                            )
                        }
                    }
                }
            }
        }

        // 3. Bold, Clean Quick Action Buttons
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK COMMANDS • உடனடி கட்டளைகள்",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = JarvisNeonCyan
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickCommandButton(
                    icon = Icons.Default.Language,
                    label = "வணக்கம் ஜார்விஸ்",
                    accent = JarvisNeonCyan,
                    tag = "quick_cmd_tamil",
                    onClick = { onSendCommand("வணக்கம் ஜார்விஸ், இன்று எனக்கு என்ன உதவி செய்வாய்?") }
                )
                QuickCommandButton(
                    icon = if (isFlashlightOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                    label = if (isFlashlightOn) "டார்ச் ஆஃப் (Torch OFF)" else "டார்ச் ஆன் (Torch ON)",
                    accent = if (isFlashlightOn) JarvisAmberGold else JarvisNeonCyan,
                    tag = "quick_cmd_flashlight",
                    onClick = {
                        onSendCommand(if (isFlashlightOn) "Turn off flashlight" else "Turn on flashlight")
                    }
                )
                QuickCommandButton(
                    icon = Icons.Default.BatteryChargingFull,
                    label = "பேட்டரி நிலை (Battery)",
                    accent = JarvisEmeraldOnline,
                    tag = "quick_cmd_battery",
                    onClick = { onSendCommand("Check battery percentage") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Alarm,
                    label = "7 AM அலாரம் (Alarm)",
                    accent = JarvisAmberGold,
                    tag = "quick_cmd_alarm",
                    onClick = { onSendCommand("Set alarm for 7:00 am Morning Briefing") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Memory,
                    label = "போன் விவரம் (Phone Info)",
                    accent = JarvisArcBlue,
                    tag = "quick_cmd_device_info",
                    onClick = { onSendCommand("Check device information") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Call,
                    label = "அழைப்பு (Make Call)",
                    accent = JarvisEmeraldOnline,
                    tag = "quick_cmd_call",
                    onClick = { onSendCommand("Call Kalam Office +18005550199") }
                )
            }
        }

        // 4. Clean Bold Voice & Message Input Box
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledIconButton(
                    onClick = onMicClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening || isContinuousAutoListen) JarvisEmeraldOnline else JarvisNeonCyan,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("dashboard_mic_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice Command Microphone",
                        modifier = Modifier.size(26.dp)
                    )
                }

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = {
                        Text(
                            text = "கலாம் ஜார்விஸிடம் கேளுங்கள்...",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = JarvisTextMuted
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisNeonCyan,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        cursorColor = JarvisNeonCyan
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_chat_input")
                )

                FilledIconButton(
                    onClick = {
                        if (chatInput.isNotBlank()) {
                            onSendCommand(chatInput)
                            chatInput = ""
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = JarvisNeonCyan,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("dashboard_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send to Kalam Jarvis",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickCommandButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(JarvisGlassSurface)
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = JarvisTextPrimary
        )
    }
}
