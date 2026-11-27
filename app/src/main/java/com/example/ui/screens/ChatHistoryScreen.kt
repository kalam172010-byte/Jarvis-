package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatMessage
import com.example.ui.components.GlassmorphicHudCard
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisArcBlue
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisCrimsonAlert
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisEmeraldOnline
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import com.example.ui.theme.JarvisTextMuted
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.viewmodel.AiThinkingState
import com.example.viewmodel.DataUiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ChatHistoryScreen(
    messagesState: DataUiState<List<ChatMessage>>,
    aiThinkingState: AiThinkingState,
    isListening: Boolean,
    isMuted: Boolean,
    onMicClick: () -> Unit,
    onToggleMute: () -> Unit,
    onSendMessage: (String) -> Unit,
    onSpeakMessage: (String, String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onNavigateBackToHud: () -> Unit
) {
    BackHandler {
        onNavigateBackToHud()
    }

    var inputMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages = (messagesState as? DataUiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size, aiThinkingState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with Mute/Unmute & Tamil Sample Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "NEURAL COMMS LOG",
                    style = MaterialTheme.typography.headlineMedium,
                    color = JarvisNeonCyan
                )
                Text(
                    text = "Tap Speak on any message to replay aloud",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mute / Unmute button in Chat header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isMuted) JarvisCrimsonAlert.copy(alpha = 0.2f)
                            else JarvisEmeraldOnline.copy(alpha = 0.16f)
                        )
                        .border(
                            1.dp,
                            if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onToggleMute() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("chat_mute_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute voice" else "Mute voice",
                        tint = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isMuted) "MUTED" else "VOICE ON",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMuted) JarvisCrimsonAlert else JarvisEmeraldOnline
                    )
                }

                Text(
                    text = "தமிழ் கேள்வி",
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisNeonCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisGlassSurface)
                        .border(1.dp, JarvisNeonCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .clickable {
                            onSendMessage("ஜார்விஸ், அப்துல் கலாம் அவர்களின் சிறந்த பொன்மொழி ஒன்றை கூறு.")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("sample_tamil_prompt_button")
                )
            }
        }

        // Message List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (messagesState) {
                is DataUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = JarvisNeonCyan)
                    }
                }
                is DataUiState.Error -> {
                    GlassmorphicHudCard(
                        modifier = Modifier.align(Alignment.Center),
                        accentBorderColor = JarvisCrimsonAlert
                    ) {
                        Text(
                            text = "Memory Link Alert: ${messagesState.message}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = JarvisCrimsonAlert
                        )
                    }
                }
                is DataUiState.Success -> {
                    if (messages.isEmpty()) {
                        GlassmorphicHudCard(
                            modifier = Modifier.align(Alignment.Center),
                            accentBorderColor = JarvisNeonCyan
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = JarvisNeonCyan,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "NO TRANSMISSIONS LOGGED YET",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = JarvisNeonCyan
                                )
                                Text(
                                    text = "Say \"Hey Jarvis\" or type a message below in English or Tamil to start your encrypted conversation history.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = JarvisTextSecondary
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_messages_list")
                        ) {
                            items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                                ChatMessageBubble(
                                    message = msg,
                                    onSpeak = { onSpeakMessage(msg.text, msg.language) },
                                    onDelete = {
                                        if (msg.id.isNotBlank()) {
                                            onDeleteMessage(msg.id)
                                        }
                                    }
                                )
                            }

                            // Streaming or thinking indicator bubble (waits until complete before speaking)
                            if (aiThinkingState is AiThinkingState.Thinking || aiThinkingState is AiThinkingState.Streaming) {
                                item(key = "streaming_preview") {
                                    val streamText = when (aiThinkingState) {
                                        is AiThinkingState.Streaming -> aiThinkingState.partialText
                                        else -> "J.A.R.V.I.S. is synthesizing response..."
                                    }
                                    GlassmorphicHudCard(
                                        modifier = Modifier.fillMaxWidth(0.88f),
                                        accentBorderColor = JarvisAmberGold
                                    ) {
                                        Text(
                                            text = "J.A.R.V.I.S. [GENERATING — WILL SPEAK ON COMPLETION]",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = JarvisAmberGold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = streamText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = JarvisTextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Chat Input Bar
        GlassmorphicHudCard(
            modifier = Modifier.fillMaxWidth(),
            accentBorderColor = JarvisNeonCyan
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
                        .testTag("chat_mic_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Voice Input"
                    )
                }

                OutlinedTextField(
                    value = inputMessage,
                    onValueChange = { inputMessage = it },
                    placeholder = {
                        Text(
                            text = stringResource(id = R.string.chat_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextMuted
                        )
                    },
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
                        .testTag("chat_screen_input")
                )

                FilledIconButton(
                    onClick = {
                        if (inputMessage.isNotBlank()) {
                            onSendMessage(inputMessage)
                            inputMessage = ""
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = JarvisNeonCyan,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_screen_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send Message"
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    onSpeak: () -> Unit,
    onDelete: () -> Unit
) {
    val isUser = message.sender == "USER"
    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val displayTime = remember(message.createdAt) {
        val ts = message.createdAt ?: Timestamp.now()
        timeFormat.format(ts.toDate())
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 330.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (isUser) JarvisElectricBlue.copy(alpha = 0.25f)
                    else JarvisGlassSurface.copy(alpha = 0.9f)
                )
                .border(
                    width = 1.dp,
                    color = if (isUser) JarvisArcBlue else JarvisNeonCyan.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUser) "KALAM [${message.language}]" else "J.A.R.V.I.S. [${message.commandType}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) JarvisArcBlue else JarvisNeonCyan,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = JarvisTextMuted
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = JarvisTextPrimary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Prominent Speaker Replay Button on every message bubble
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(JarvisNeonCyan.copy(alpha = 0.16f))
                        .border(1.dp, JarvisNeonCyan.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .clickable { onSpeak() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "Speak message aloud",
                        tint = JarvisNeonCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SPEAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = JarvisNeonCyan,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete message",
                        tint = JarvisTextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
