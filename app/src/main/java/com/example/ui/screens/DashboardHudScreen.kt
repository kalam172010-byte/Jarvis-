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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessage
import com.example.data.DeviceTelemetry
import com.example.data.UserProfile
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
    ttsStatusText: String,
    voiceAmplitude: Float,
    partialTranscript: String,
    isFlashlightOn: Boolean,
    onMicClick: () -> Unit,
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
        val timeFormat = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val dateFormat = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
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
        is AiThinkingState.Thinking -> "Analyzing neural pathways, Kalam..."
        is AiThinkingState.Error -> "Alert: ${aiThinkingState.message}"
        AiThinkingState.Idle -> latestJarvisMessage?.text
            ?: "Yes Kalam, I'm listening. How can I help you?"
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
        // 1. Top Futuristic HUD Header Banner: Welcome message ("Hello Kalam"), AI status ("ONLINE"), Current Date & Time
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(listOf(JarvisNeonCyan, JarvisGlassBorder)),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hud_banner_1795619045726),
                contentDescription = "JARVIS Command Center HUD",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                JarvisBlack.copy(alpha = 0.65f),
                                JarvisBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = "HELLO ${profile.ownerName.uppercase(Locale.ROOT)}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = JarvisNeonCyan,
                            modifier = Modifier.testTag("welcome_kalam_text")
                        )
                        Text(
                            text = "${profile.assistantName} NEURAL SYSTEM • $ttsStatusText",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // AI Status Pill: ONLINE / OFFLINE toggleable
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isOnlineMode) JarvisEmeraldOnline.copy(alpha = 0.16f)
                                else JarvisAmberGold.copy(alpha = 0.16f)
                            )
                            .border(
                                1.dp,
                                if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold,
                                RoundedCornerShape(50)
                            )
                            .clickable {
                                val nextMode = if (profile.aiMode == "ONLINE") "OFFLINE" else "ONLINE"
                                onToggleAiMode(nextMode)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("ai_status_badge")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold)
                        )
                        Text(
                            text = if (isOnlineMode) "AI: ONLINE" else "AI: OFFLINE",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isOnlineMode) JarvisEmeraldOnline else JarvisAmberGold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Current Date & Time + Language Selector Chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = currentClock,
                            style = MaterialTheme.typography.titleLarge,
                            color = JarvisTextPrimary,
                            modifier = Modifier.testTag("hud_clock_text")
                        )
                        Text(
                            text = currentDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisArcBlue
                        )
                    }

                    // Quick Language Toggle (EN / தமிழ் / BOTH)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("EN" to "EN", "TA" to "தமிழ்", "BOTH" to "EN+த").forEach { (code, label) ->
                            val selected = profile.languageCode == code
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) JarvisBlack else JarvisNeonCyan,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) JarvisNeonCyan else JarvisGlassSurface)
                                    .border(1.dp, JarvisNeonCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable { onToggleLanguage(code) }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("lang_chip_$code")
                            )
                        }
                    }
                }
            }
        }

        // 2. Telemetry Mini Strip (Battery, RAM, Core Temp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryMiniChip(
                modifier = Modifier.weight(1f),
                label = "ARC BATTERY",
                value = "${telemetry.batteryPercentage}%${if (telemetry.isCharging) " ⚡" else ""}",
                accent = JarvisNeonCyan
            )
            TelemetryMiniChip(
                modifier = Modifier.weight(1f),
                label = "FREE RAM",
                value = telemetry.availableRamGb,
                accent = JarvisArcBlue
            )
            TelemetryMiniChip(
                modifier = Modifier.weight(1f),
                label = "CORE TEMP",
                value = "${telemetry.batteryTempCelsius}°C",
                accent = JarvisEmeraldOnline
            )
        }

        // 3. Center Animated Circular AI Voice Visualizer, Voice Output Controls & Wake-Word Button
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = if (isListening || isSpeaking) JarvisNeonCyan else JarvisGlassBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.jarvis_system_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = JarvisNeonCyan
                    )

                    // Instant Wake-Word Trigger Button ("Hey Jarvis")
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(JarvisNeonCyan.copy(alpha = 0.15f))
                            .border(1.dp, JarvisNeonCyan, RoundedCornerShape(50))
                            .clickable { onWakeWordSimulate() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("hey_jarvis_wake_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = "Hey Jarvis Wake Word",
                            tint = JarvisNeonCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "\"HEY JARVIS\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = JarvisNeonCyan
                        )
                    }
                }

                JarvisOrbVisualizer(
                    isListening = isListening,
                    isSpeaking = isSpeaking,
                    isThinking = aiThinkingState is AiThinkingState.Thinking || aiThinkingState is AiThinkingState.Streaming,
                    voiceAmplitude = voiceAmplitude,
                    orbSize = 190.dp,
                    onClick = onMicClick
                )

                if (partialTranscript.isNotBlank()) {
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.bodyLarge,
                        color = JarvisNeonCyan
                    )
                }

                // Latest JARVIS Response Box with Speaker Replay Button, Mute/Unmute Toggle, Stop & Voice Speed/Pitch Tuner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(JarvisBlack.copy(alpha = 0.72f))
                        .border(
                            width = 1.dp,
                            color = if (isSpeaking) JarvisNeonCyan else JarvisGlassBorder.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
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
                                    isSpeaking -> "J.A.R.V.I.S. SPEAKING ALOUD..."
                                    isMuted -> "J.A.R.V.I.S. VOICE (MUTED)"
                                    else -> "J.A.R.V.I.S. VOICE READY"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSpeaking) JarvisNeonCyan else JarvisArcBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Voice Speed & Pitch Quick Tuner Toggle
                        IconButton(
                            onClick = { showVoiceTuner = !showVoiceTuner },
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (showVoiceTuner) JarvisArcBlue.copy(alpha = 0.3f)
                                    else JarvisGlassSurface
                                )
                                .testTag("toggle_voice_tuner_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Voice Speed and Pitch Settings",
                                tint = JarvisArcBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Text(
                        text = latestJarvisReply,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (aiThinkingState is AiThinkingState.Error) JarvisCrimsonAlert else JarvisTextPrimary,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("jarvis_latest_response_text")
                    )

                    // Voice Controls Bar: Speaker Replay, Mute/Unmute, Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Speaker Button to Replay Responses
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisNeonCyan.copy(alpha = 0.18f))
                                .border(1.dp, JarvisNeonCyan, RoundedCornerShape(10.dp))
                                .clickable {
                                    onReplayResponse(latestJarvisReply, latestReplyLang)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("replay_speech_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = "Replay voice response",
                                tint = JarvisNeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SPEAK",
                                style = MaterialTheme.typography.labelSmall,
                                color = JarvisNeonCyan,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        // 2. Mute / Unmute Toggle Control
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isMuted) JarvisCrimsonAlert.copy(alpha = 0.22f)
                                    else JarvisEmeraldOnline.copy(alpha = 0.16f)
                                )
                                .border(
                                    1.dp,
                                    if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onToggleMute() }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("mute_unmute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute JARVIS voice" else "Mute JARVIS voice",
                                tint = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isMuted) "UNMUTE" else "MUTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        // 3. Stop active speech button when speaking
                        if (isSpeaking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(JarvisCrimsonAlert.copy(alpha = 0.25f))
                                    .border(1.dp, JarvisCrimsonAlert, RoundedCornerShape(10.dp))
                                    .clickable { onStopSpeaking() }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("stop_speaking_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = "Stop speaking",
                                    tint = JarvisCrimsonAlert,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "STOP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisCrimsonAlert,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Collapsible inline Voice Speed & Pitch Tuner right on the HUD
                    AnimatedVisibility(visible = showVoiceTuner) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(JarvisGlassSurface.copy(alpha = 0.85f))
                                .border(1.dp, JarvisArcBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "VOICE SPEED: ${String.format(Locale.US, "%.2fx", rateSlider / 100f)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = JarvisNeonCyan
                                )
                                Text(
                                    text = "PITCH: ${String.format(Locale.US, "%.2fx", pitchSlider / 100f)}",
                                    style = MaterialTheme.typography.labelSmall,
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

        // 4. Quick Command Buttons (Horizontal Scrollable Tactical Bar)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "QUICK TACTICAL COMMANDS",
                style = MaterialTheme.typography.labelLarge,
                color = JarvisTextSecondary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickCommandButton(
                    icon = Icons.Default.RecordVoiceOver,
                    label = "Hey Jarvis",
                    accent = JarvisNeonCyan,
                    tag = "quick_cmd_hey_jarvis",
                    onClick = onWakeWordSimulate
                )
                QuickCommandButton(
                    icon = if (isFlashlightOn) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                    label = if (isFlashlightOn) "Torch OFF" else "Torch ON",
                    accent = if (isFlashlightOn) JarvisAmberGold else JarvisNeonCyan,
                    tag = "quick_cmd_flashlight",
                    onClick = {
                        onSendCommand(if (isFlashlightOn) "Turn off flashlight" else "Turn on flashlight")
                    }
                )
                QuickCommandButton(
                    icon = Icons.Default.BatteryChargingFull,
                    label = "Battery Status",
                    accent = JarvisEmeraldOnline,
                    tag = "quick_cmd_battery",
                    onClick = { onSendCommand("Check battery percentage") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Memory,
                    label = "Device Info",
                    accent = JarvisArcBlue,
                    tag = "quick_cmd_device_info",
                    onClick = { onSendCommand("Check device information") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Language,
                    label = "தமிழில் பேசு",
                    accent = JarvisNeonCyan,
                    tag = "quick_cmd_tamil",
                    onClick = { onSendCommand("வணக்கம் ஜார்விஸ், இன்று எனக்கு என்ன உதவி செய்வாய்?") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Alarm,
                    label = "Set 7 AM Alarm",
                    accent = JarvisAmberGold,
                    tag = "quick_cmd_alarm",
                    onClick = { onSendCommand("Set alarm for 7:00 am Morning Briefing") }
                )
                QuickCommandButton(
                    icon = Icons.Default.NotificationsActive,
                    label = "Read Alerts",
                    accent = JarvisArcBlue,
                    tag = "quick_cmd_notifications",
                    onClick = { onSendCommand("Read my notifications") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Call,
                    label = "Call Protocol",
                    accent = JarvisEmeraldOnline,
                    tag = "quick_cmd_call",
                    onClick = { onSendCommand("Call Stark Command +18005550199") }
                )
                QuickCommandButton(
                    icon = Icons.Default.Apps,
                    label = "Open Settings",
                    accent = JarvisNeonCyan,
                    tag = "quick_cmd_open_settings",
                    onClick = { onSendCommand("Open Settings") }
                )
            }
        }

        // 5. Chat & Voice Input Field
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan.copy(alpha = 0.6f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledIconButton(
                    onClick = onMicClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isListening) JarvisCrimsonAlert else JarvisNeonCyan.copy(alpha = 0.2f),
                        contentColor = if (isListening) Color.White else JarvisNeonCyan
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dashboard_mic_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice Command Microphone"
                    )
                }

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = { chatInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.chat_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextMuted
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisNeonCyan,
                        unfocusedBorderColor = JarvisGlassBorder,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        cursorColor = JarvisNeonCyan
                    ),
                    shape = RoundedCornerShape(14.dp),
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
                        .size(48.dp)
                        .testTag("dashboard_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Command to JARVIS"
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniChip(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(JarvisGlassSurface.copy(alpha = 0.75f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = JarvisTextSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold
        )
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
            .clip(RoundedCornerShape(14.dp))
            .background(JarvisGlassSurface.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = JarvisTextPrimary
        )
    }
}
