package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.configureAppCheck
import com.example.auth.signOut
import com.example.data.JarvisRepository
import com.example.data.UserProfile
import com.example.system.AndroidSystemController
import com.example.system.JarvisVoiceManager
import com.example.ui.screens.AndroidControlScreen
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.DashboardHudScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.theme.JarvisAmberGold
import com.example.ui.theme.JarvisBlack
import com.example.ui.theme.JarvisDeepNavy
import com.example.ui.theme.JarvisEmeraldOnline
import com.example.ui.theme.JarvisGlassBorder
import com.example.ui.theme.JarvisGlassSurface
import com.example.ui.theme.JarvisNeonCyan
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.KalamJarvisTheme
import com.example.viewmodel.DataUiState
import com.example.viewmodel.JarvisViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            KalamJarvisTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = JarvisBlack
                ) {
                    JarvisRootApp()
                }
            }
        }
    }
}

enum class JarvisTab(val titleRes: Int, val icon: ImageVector, val tag: String) {
    HUD(R.string.tab_hud, Icons.Default.RadioButtonChecked, "nav_tab_hud"),
    CHAT(R.string.tab_chat, Icons.Default.Forum, "nav_tab_chat"),
    SYSTEMS(R.string.tab_systems, Icons.Default.Build, "nav_tab_systems"),
    PROTOCOLS(R.string.tab_profile, Icons.Default.Tune, "nav_tab_protocols")
}

@Composable
fun JarvisRootApp() {
    val context = LocalContext.current

    // Safely resolve FirebaseAuth so missing or uninitialized FirebaseApp on external builds never crashes startup
    val firebaseAuth: FirebaseAuth? = remember(context) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                Firebase.auth
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("JarvisRootApp", "Firebase initialization unavailable", e)
            null
        }
    }

    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
            try {
                firebaseAuth?.currentUser
            } catch (_: Exception) {
                null
            }
        )
    }

    DisposableEffect(firebaseAuth) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        try {
            firebaseAuth?.addAuthStateListener(listener)
        } catch (e: Exception) {
            Log.e("JarvisRootApp", "Failed to attach AuthStateListener", e)
        }
        onDispose {
            try {
                firebaseAuth?.removeAuthStateListener(listener)
            } catch (_: Exception) {
            }
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = try {
                    firebaseAuth?.currentUser
                } catch (_: Exception) {
                    null
                }
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            JarvisAuthenticatedApp(
                currentUserId = uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
fun JarvisAuthenticatedApp(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: JarvisViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JarvisViewModel(
                    repository = JarvisRepository(db),
                    systemController = AndroidSystemController(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val remindersState by viewModel.remindersState.collectAsStateWithLifecycle()
    val aiThinkingState by viewModel.aiThinkingState.collectAsStateWithLifecycle()
    val telemetry by viewModel.deviceTelemetry.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val pendingCall by viewModel.pendingCallConfirmation.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val capturedNotifications by viewModel.capturedNotifications.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(JarvisTab.HUD) }
    var pendingFlashlightState by remember { mutableStateOf<Boolean?>(null) }
    var voiceErrorBanner by remember { mutableStateOf<String?>(null) }

    // Camera permission launcher for flashlight
    var requestFlashlightPermissionCallback by remember { mutableStateOf<(Boolean) -> Unit>({}) }

    // Automatically initialize JarvisVoiceManager (TTS + SpeechRecognizer) when the app opens
    val voiceManager = remember(context) {
        JarvisVoiceManager(context.applicationContext)
    }

    // Bind callbacks cleanly so spoken input always triggers AI response + automatic TTS output
    SideEffect {
        voiceManager.onSpeechResultCallback = { spokenText, isWakeWordOnly ->
            if (!isWakeWordOnly) {
                viewModel.processUserCommandOrChat(
                    rawInput = spokenText,
                    onSpeakResponse = { reply, lang ->
                        voiceManager.speak(reply, lang, bypassMute = false)
                    },
                    onRequestCameraPermissionForFlashlight = { target ->
                        requestFlashlightPermissionCallback(target)
                    }
                )
            }
        }
        voiceManager.onWakeWordTriggeredCallback = {
            viewModel.triggerWakeWordGreeting { reply, lang ->
                voiceManager.speak(reply, lang, bypassMute = false)
            }
        }
        voiceManager.onVoiceErrorCallback = { err ->
            voiceErrorBanner = err
        }
    }

    DisposableEffect(voiceManager) {
        onDispose {
            voiceManager.shutdown()
        }
    }

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val isMuted by voiceManager.isMuted.collectAsStateWithLifecycle()
    val isContinuousAutoListen by voiceManager.isContinuousAutoListen.collectAsStateWithLifecycle()
    val activeVoicePreset by voiceManager.activeVoicePreset.collectAsStateWithLifecycle()
    val ttsStatusText by voiceManager.ttsStatusText.collectAsStateWithLifecycle()
    val voiceAmplitude by voiceManager.voiceAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by voiceManager.partialTranscript.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? DataUiState.Success)?.data ?: UserProfile(
        userId = currentUserId,
        ownerName = "KALAM",
        assistantName = "JARVIS"
    )

    // Sync profile voice settings (mute/unmute, speed, pitch, language) with VoiceManager
    LaunchedEffect(
        currentProfile.voiceEnabled,
        currentProfile.speechRate,
        currentProfile.speechPitch,
        currentProfile.languageCode
    ) {
        voiceManager.updateVoiceConfig(
            enabled = currentProfile.voiceEnabled,
            ratePercent = currentProfile.speechRate,
            pitchPercent = currentProfile.speechPitch,
            languageCode = currentProfile.languageCode
        )
    }

    // Runtime Permission Launchers
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingFlashlightState ?: !isFlashlightOn
        pendingFlashlightState = null
        if (granted) {
            viewModel.executeFlashlightToggle(target) { text, lang ->
                voiceManager.speak(text, lang)
            }
        } else {
            voiceErrorBanner = "Camera permission is required to control the hardware flashlight torch."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceManager.startListening()
        } else {
            voiceErrorBanner = "Microphone permission is required for JARVIS voice recognition."
        }
    }

    LaunchedEffect(Unit) {
        requestFlashlightPermissionCallback = { targetState ->
            val hasCameraPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCameraPerm) {
                viewModel.executeFlashlightToggle(targetState) { text, lang ->
                    voiceManager.speak(text, lang)
                }
            } else {
                pendingFlashlightState = targetState
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    val handleMicButtonClick: () -> Unit = {
        if (isListening || isContinuousAutoListen) {
            voiceManager.stopListening(disableContinuous = true)
        } else {
            val hasMicPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMicPerm) {
                voiceManager.startListening()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val handleSendCommand: (String) -> Unit = { commandText ->
        // Stop any previous speech when a new request starts
        voiceManager.stopSpeaking()
        viewModel.processUserCommandOrChat(
            rawInput = commandText,
            onSpeakResponse = { reply, lang ->
                voiceManager.speak(reply, lang, bypassMute = false)
            },
            onRequestCameraPermissionForFlashlight = { target ->
                requestFlashlightPermissionCallback(target)
            }
        )
    }

    val handleToggleMute: () -> Unit = {
        val nowMuted = voiceManager.toggleMute()
        viewModel.updateProfileSettings(
            ownerName = currentProfile.ownerName,
            assistantName = currentProfile.assistantName,
            languageCode = currentProfile.languageCode,
            aiMode = currentProfile.aiMode,
            voiceEnabled = !nowMuted,
            wakeWordEnabled = currentProfile.wakeWordEnabled,
            speechRate = currentProfile.speechRate,
            speechPitch = currentProfile.speechPitch
        )
    }

    // Call Confirmation Dialog ("Make calls with user confirmation")
    val callRequest = pendingCall
    if (callRequest != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCallConfirmation() },
            containerColor = JarvisGlassSurface,
            titleContentColor = JarvisNeonCyan,
            textContentColor = JarvisTextPrimary,
            icon = {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = JarvisEmeraldOnline
                )
            },
            title = {
                Text(
                    text = "CONFIRM VOICE CALL PROTOCOL",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Kalam, please confirm if you want JARVIS to dial ${callRequest.contactNameOrNumber} (${callRequest.phoneNumber}).",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.confirmAndPlaceCall { reply, lang ->
                            voiceManager.speak(reply, lang)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = JarvisEmeraldOnline,
                        contentColor = JarvisBlack
                    ),
                    modifier = Modifier.testTag("confirm_call_dialog_button")
                ) {
                    Text("CONFIRM CALL", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.dismissCallConfirmation() },
                    modifier = Modifier.testTag("cancel_call_dialog_button")
                ) {
                    Text("ABORT", color = JarvisTextSecondary)
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = JarvisBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = JarvisDeepNavy.copy(alpha = 0.96f),
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars,
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            listOf(JarvisGlassBorder, JarvisNeonCyan.copy(alpha = 0.6f), JarvisGlassBorder)
                        ),
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
            ) {
                JarvisTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = stringResource(id = tab.titleRes)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = tab.titleRes),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = JarvisBlack,
                            selectedTextColor = JarvisNeonCyan,
                            indicatorColor = JarvisNeonCyan,
                            unselectedIconColor = JarvisTextSecondary,
                            unselectedTextColor = JarvisTextSecondary
                        ),
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(JarvisDeepNavy, JarvisBlack),
                        radius = 1500f
                    )
                )
                .padding(innerPadding)
        ) {
            // Optional transient HUD notification banner
            val activeBanner = statusBanner ?: voiceErrorBanner
            if (!activeBanner.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(JarvisGlassSurface)
                        .border(1.dp, JarvisAmberGold, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = JarvisAmberGold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            viewModel.dismissStatusBanner()
                            voiceErrorBanner = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss notification",
                            tint = JarvisAmberGold
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val messagesList = (messagesState as? DataUiState.Success)?.data ?: emptyList()

                when (currentTab) {
                    JarvisTab.HUD -> {
                        DashboardHudScreen(
                            profile = currentProfile,
                            telemetry = telemetry,
                            latestMessages = messagesList,
                            aiThinkingState = aiThinkingState,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            isMuted = isMuted,
                            isContinuousAutoListen = isContinuousAutoListen,
                            activeVoicePreset = activeVoicePreset,
                            ttsStatusText = ttsStatusText,
                            voiceAmplitude = voiceAmplitude,
                            partialTranscript = partialTranscript,
                            isFlashlightOn = isFlashlightOn,
                            onMicClick = handleMicButtonClick,
                            onToggleContinuousAutoListen = { enabled ->
                                voiceManager.setContinuousAutoListen(enabled)
                            },
                            onCycleVoicePreset = {
                                val nextPreset = voiceManager.cycleNextVoicePreset()
                                val sampleLang = if (currentProfile.languageCode == "TA") "TA" else "EN"
                                val sampleText = if (sampleLang == "TA") {
                                    "கலாம் ஜார்விஸ் ${nextPreset.tamilLabel} குரல் தயாராக உள்ளது."
                                } else {
                                    "Kalam Jarvis ${nextPreset.displayName} voice active."
                                }
                                voiceManager.speak(sampleText, sampleLang, bypassMute = true)
                            },
                            onWakeWordSimulate = {
                                voiceManager.stopSpeaking()
                                viewModel.triggerWakeWordGreeting { reply, lang ->
                                    voiceManager.speak(reply, lang, bypassMute = true)
                                }
                            },
                            onReplayResponse = { text, lang ->
                                voiceManager.speak(text, lang, bypassMute = true)
                            },
                            onToggleMute = handleToggleMute,
                            onStopSpeaking = { voiceManager.stopSpeaking() },
                            onUpdateVoiceSpeedPitch = { newRate, newPitch ->
                                voiceManager.updateVoiceConfig(
                                    enabled = !isMuted,
                                    ratePercent = newRate,
                                    pitchPercent = newPitch,
                                    languageCode = currentProfile.languageCode
                                )
                                viewModel.updateProfileSettings(
                                    ownerName = currentProfile.ownerName,
                                    assistantName = currentProfile.assistantName,
                                    languageCode = currentProfile.languageCode,
                                    aiMode = currentProfile.aiMode,
                                    voiceEnabled = !isMuted,
                                    wakeWordEnabled = currentProfile.wakeWordEnabled,
                                    speechRate = newRate,
                                    speechPitch = newPitch
                                )
                            },
                            onSendCommand = handleSendCommand,
                            onToggleLanguage = { newLang ->
                                viewModel.updateProfileSettings(
                                    ownerName = currentProfile.ownerName,
                                    assistantName = currentProfile.assistantName,
                                    languageCode = newLang,
                                    aiMode = currentProfile.aiMode,
                                    voiceEnabled = currentProfile.voiceEnabled,
                                    wakeWordEnabled = currentProfile.wakeWordEnabled,
                                    speechRate = currentProfile.speechRate,
                                    speechPitch = currentProfile.speechPitch
                                )
                            },
                            onToggleAiMode = { newMode ->
                                viewModel.updateProfileSettings(
                                    ownerName = currentProfile.ownerName,
                                    assistantName = currentProfile.assistantName,
                                    languageCode = currentProfile.languageCode,
                                    aiMode = newMode,
                                    voiceEnabled = currentProfile.voiceEnabled,
                                    wakeWordEnabled = currentProfile.wakeWordEnabled,
                                    speechRate = currentProfile.speechRate,
                                    speechPitch = currentProfile.speechPitch
                                )
                            }
                        )
                    }

                    JarvisTab.CHAT -> {
                        ChatHistoryScreen(
                            messagesState = messagesState,
                            aiThinkingState = aiThinkingState,
                            isListening = isListening,
                            isMuted = isMuted,
                            onMicClick = handleMicButtonClick,
                            onToggleMute = handleToggleMute,
                            onSendMessage = handleSendCommand,
                            onSpeakMessage = { text, lang ->
                                voiceManager.speak(text, lang, bypassMute = true)
                            },
                            onDeleteMessage = { msgId ->
                                viewModel.deleteMessage(msgId)
                            },
                            onNavigateBackToHud = { currentTab = JarvisTab.HUD }
                        )
                    }

                    JarvisTab.SYSTEMS -> {
                        AndroidControlScreen(
                            telemetry = telemetry,
                            isFlashlightOn = isFlashlightOn,
                            installedApps = installedApps,
                            remindersState = remindersState,
                            capturedNotifications = capturedNotifications,
                            isNotificationAccessGranted = viewModel.isNotificationAccessGranted(),
                            onToggleFlashlight = { target ->
                                requestFlashlightPermissionCallback(target)
                            },
                            onRefreshTelemetry = { viewModel.refreshTelemetryAndApps() },
                            onAddReminder = { title, timeText, setAlarm ->
                                viewModel.addReminder(title, timeText, setAlarm)
                            },
                            onToggleReminder = { rem ->
                                viewModel.toggleReminder(rem)
                            },
                            onDeleteReminder = { remId ->
                                viewModel.deleteReminder(remId)
                            },
                            onRequestCallWithConfirmation = { name, phone ->
                                viewModel.requestCallConfirmation(name, phone)
                            },
                            onOpenWebsite = { url ->
                                viewModel.openWebsiteDirect(url)
                            },
                            onLaunchApp = { app ->
                                viewModel.launchInstalledAppDirect(app)
                            },
                            onOpenAppByQuery = { query ->
                                handleSendCommand("Open $query")
                            },
                            onOpenNotificationSettings = {
                                viewModel.openNotificationAccessSettings()
                            },
                            onNavigateBackToHud = { currentTab = JarvisTab.HUD }
                        )
                    }

                    JarvisTab.PROTOCOLS -> {
                        ProfileSettingsScreen(
                            profile = currentProfile,
                            userEmail = userEmail,
                            activeVoicePreset = activeVoicePreset,
                            onSelectVoicePreset = { preset ->
                                voiceManager.selectVoicePreset(preset)
                            },
                            initialElevenLabsKey = voiceManager.getCustomElevenLabsApiKey(),
                            initialElevenLabsVoiceId = voiceManager.getCustomElevenLabsVoiceId(),
                            isElevenLabsActive = voiceManager.isElevenLabsConfigured(),
                            onSaveElevenLabsConfig = { apiKey, voiceId ->
                                voiceManager.saveCustomElevenLabsCredentials(apiKey, voiceId)
                            },
                            onSaveProfile = { owner, assistant, lang, mode, voice, wake, rate, pitch ->
                                viewModel.updateProfileSettings(
                                    ownerName = owner,
                                    assistantName = assistant,
                                    languageCode = lang,
                                    aiMode = mode,
                                    voiceEnabled = voice,
                                    wakeWordEnabled = wake,
                                    speechRate = rate,
                                    speechPitch = pitch
                                )
                            },
                            onTestVoice = { text, lang ->
                                voiceManager.speak(text, lang, bypassMute = true)
                            },
                            onSignOut = {
                                voiceManager.stopSpeaking()
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            onNavigateBackToHud = { currentTab = JarvisTab.HUD }
                        )
                    }
                }
            }
        }
    }
}
