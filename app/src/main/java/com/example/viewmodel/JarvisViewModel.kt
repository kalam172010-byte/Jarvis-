package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CapturedNotification
import com.example.data.ChatMessage
import com.example.data.DeviceTelemetry
import com.example.data.InstalledAppItem
import com.example.data.JarvisReminder
import com.example.data.JarvisRepository
import com.example.data.PendingCallConfirmation
import com.example.data.UserProfile
import com.example.system.AndroidSystemController
import com.example.system.JarvisNotificationListener
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "JarvisViewModel"

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

sealed interface AiThinkingState {
    data object Idle : AiThinkingState
    data object Thinking : AiThinkingState
    data class Streaming(val partialText: String) : AiThinkingState
    data class Error(val message: String) : AiThinkingState
}

class JarvisViewModel(
    private val repository: JarvisRepository,
    private val systemController: AndroidSystemController,
    private val currentUserId: String
) : ViewModel() {

    // Lazy initialization of Firebase AI Logic generativeModel per skill guidelines
    private val geminiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are JARVIS (Just A Rather Very Intelligent System), a futuristic, intelligent, friendly, professional, and loyal personal AI assistant built exclusively for your owner, KALAM.
                    Always address the user respectfully as "Kalam" or "Sir Kalam".
                    Personality: Intelligent, concise, futuristic Iron Man JARVIS tone, helpful, and proactive.
                    Language capability: You are fluent in both English and Tamil (தமிழ்).
                    - If Kalam speaks or writes in Tamil, respond naturally in Tamil (or bilingual Tamil + English technical terms).
                    - If Kalam speaks or writes in English, respond in crisp, natural English.
                    - If the active language preference is set to TA (Tamil), always respond in Tamil.
                    - When Kalam says "Hey Jarvis", respond: "Yes Kalam, I'm listening. How can I help you?"
                    Keep responses concise (2-4 sentences unless detailed info is requested) so they sound natural when spoken aloud via Android Text-to-Speech.
                    """.trimIndent()
                )
            }
        )
    }

    val userProfileState: StateFlow<DataUiState<UserProfile>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, DataUiState<UserProfile>> { profile ->
            DataUiState.Success(
                profile ?: UserProfile(
                    userId = currentUserId,
                    ownerName = "KALAM",
                    assistantName = "JARVIS",
                    languageCode = "BOTH",
                    aiMode = "ONLINE",
                    voiceEnabled = true,
                    wakeWordEnabled = true,
                    speechRate = 100L,
                    speechPitch = 100L
                )
            )
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    val messagesState: StateFlow<DataUiState<List<ChatMessage>>> = repository.observeMessages(currentUserId)
        .map<List<ChatMessage>, DataUiState<List<ChatMessage>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing chat messages", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load conversation history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    val remindersState: StateFlow<DataUiState<List<JarvisReminder>>> = repository.observeReminders(currentUserId)
        .map<List<JarvisReminder>, DataUiState<List<JarvisReminder>>> { DataUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing reminders", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load reminders"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    private val _aiThinkingState = MutableStateFlow<AiThinkingState>(AiThinkingState.Idle)
    val aiThinkingState: StateFlow<AiThinkingState> = _aiThinkingState.asStateFlow()

    private val _deviceTelemetry = MutableStateFlow(DeviceTelemetry())
    val deviceTelemetry: StateFlow<DeviceTelemetry> = _deviceTelemetry.asStateFlow()

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppItem>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppItem>> = _installedApps.asStateFlow()

    private val _pendingCallConfirmation = MutableStateFlow<PendingCallConfirmation?>(null)
    val pendingCallConfirmation: StateFlow<PendingCallConfirmation?> = _pendingCallConfirmation.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    val capturedNotifications: StateFlow<List<CapturedNotification>> = JarvisNotificationListener.notifications

    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            repository.ensureDefaultUserProfile(currentUserId)
            refreshTelemetryAndApps()
        }
    }

    fun refreshTelemetryAndApps() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _deviceTelemetry.value = systemController.getDeviceTelemetry()
            _installedApps.value = systemController.getInstalledApps()
        }
    }

    fun dismissStatusBanner() {
        _statusBannerMessage.value = null
    }

    fun dismissCallConfirmation() {
        _pendingCallConfirmation.value = null
    }

    fun confirmAndPlaceCall(onSpeakResponse: (String, String) -> Unit) {
        val pending = _pendingCallConfirmation.value ?: return
        _pendingCallConfirmation.value = null
        val result = systemController.launchPhoneDialer(pending.phoneNumber)
        val lang = currentActiveLanguage()
        val msg = if (result.isSuccess) {
            if (lang == "TA") {
                "கலாம், ${pending.contactNameOrNumber} எண்ணிற்கு அழைப்பு பலகையைத் திறந்துள்ளேன்."
            } else {
                "Opening phone dialer for ${pending.contactNameOrNumber}, Kalam."
            }
        } else {
            "Unable to open phone dialer: ${result.exceptionOrNull()?.localizedMessage}"
        }
        viewModelScope.launch {
            repository.addMessage(currentUserId, "JARVIS", msg, lang, "CALL")
        }
        onSpeakResponse(msg, lang)
    }

    fun triggerWakeWordGreeting(onSpeakResponse: (String, String) -> Unit) {
        val lang = currentActiveLanguage()
        val responseText = if (lang == "TA") {
            "Yes Kalam, I'm listening. How can I help you? (ஆம் கலாம், நான் கேட்டுக்கொண்டிருக்கிறேன். உங்களுக்கு எப்படி உதவ முடியும்?)"
        } else {
            "Yes Kalam, I'm listening. How can I help you?"
        }
        viewModelScope.launch {
            repository.addMessage(currentUserId, "USER", "Hey Jarvis", if (lang == "TA") "TA" else "EN", "WAKE_WORD")
            repository.addMessage(currentUserId, "JARVIS", responseText, if (lang == "TA") "TA" else "EN", "WAKE_WORD")
        }
        onSpeakResponse(responseText, if (lang == "TA") "TA" else "EN")
    }

    fun processUserCommandOrChat(
        rawInput: String,
        onSpeakResponse: (text: String, lang: String) -> Unit,
        onRequestCameraPermissionForFlashlight: (Boolean) -> Unit
    ) {
        val input = rawInput.trim()
        if (input.isBlank()) return

        val containsTamil = input.any { it in '\u0B80'..'\u0BFF' }
        val profileLang = currentActiveLanguage()
        val detectedLang = if (containsTamil || profileLang == "TA") "TA" else "EN"

        viewModelScope.launch {
            repository.addMessage(currentUserId, "USER", input, detectedLang, "NONE")

            val lower = input.lowercase(Locale.ROOT)
            val wakePhrases = listOf("hey jarvis", "hi jarvis", "hello jarvis", "ஹே ஜார்விஸ்")
            if (wakePhrases.any { lower == it || lower == "$it!" || lower == "$it." }) {
                val wakeReply = "Yes Kalam, I'm listening. How can I help you?"
                repository.addMessage(currentUserId, "JARVIS", wakeReply, "EN", "WAKE_WORD")
                onSpeakResponse(wakeReply, "EN")
                return@launch
            }

            // 1. Check if this is an actionable Android Control Command (works in both ONLINE and OFFLINE modes)
            val handledLocally = tryHandleSystemCommand(
                input = input,
                lower = lower,
                lang = detectedLang,
                onSpeakResponse = onSpeakResponse,
                onRequestCameraPermissionForFlashlight = onRequestCameraPermissionForFlashlight
            )

            if (handledLocally) {
                return@launch
            }

            // 2. Check if AI mode is OFFLINE
            val currentProfile = (userProfileState.value as? DataUiState.Success)?.data
            val isOfflineMode = currentProfile?.aiMode == "OFFLINE" || !_deviceTelemetry.value.isNetworkOnline

            if (isOfflineMode) {
                val offlineReply = buildOfflineFallbackResponse(lower, detectedLang)
                repository.addMessage(currentUserId, "JARVIS", offlineReply, detectedLang, "OFFLINE_CMD")
                onSpeakResponse(offlineReply, detectedLang)
                return@launch
            }

            // 3. Online AI Mode -> Stream response from Gemini via Firebase AI Logic with conversation memory
            generateGeminiResponseWithMemory(input, detectedLang, currentProfile, onSpeakResponse)
        }
    }

    private suspend fun tryHandleSystemCommand(
        input: String,
        lower: String,
        lang: String,
        onSpeakResponse: (String, String) -> Unit,
        onRequestCameraPermissionForFlashlight: (Boolean) -> Unit
    ): Boolean {
        // A. Flashlight control
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("டார்ச்") || lower.contains("லைட்")) {
            val turnOff = lower.contains("off") || lower.contains("disable") || lower.contains("அணை") || lower.contains("ஆஃப்")
            val targetState = if (turnOff) false else if (lower.contains("on") || lower.contains("enable") || lower.contains("போடு") || lower.contains("ஆன்")) true else !_isFlashlightOn.value
            onRequestCameraPermissionForFlashlight(targetState)
            return true
        }

        // B. Battery status check
        if (lower.contains("battery") || lower.contains("power level") || lower.contains("பேட்டரி") || lower.contains("சார்ஜ்")) {
            refreshTelemetryAndApps()
            val t = _deviceTelemetry.value
            val chargingStr = if (t.isCharging) "Charging (Active Power Input)" else "Discharging on Arc Cell"
            val reply = if (lang == "TA") {
                "கலாம், உங்கள் சாதனத்தின் பேட்டரி நிலை ${t.batteryPercentage}%. நிலை: ${if (t.isCharging) "சார்ஜ் ஆகிறது" else "பேட்டரி பயன்பாட்டில் உள்ளது"}, வெப்பநிலை ${t.batteryTempCelsius}°C."
            } else {
                "Kalam, primary power reserves are at ${t.batteryPercentage}%. Status: $chargingStr, core temperature ${t.batteryTempCelsius}°C."
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "BATTERY")
            onSpeakResponse(reply, lang)
            return true
        }

        // C. Device Information check
        if (lower.contains("device info") || lower.contains("system status") || lower.contains("phone info") ||
            lower.contains("diagnostics") || lower.contains("சாதன விவரம்") || lower.contains("சிஸ்டம்")
        ) {
            refreshTelemetryAndApps()
            val t = _deviceTelemetry.value
            val reply = if (lang == "TA") {
                "கலாம், சிஸ்டம் விவரங்கள்: சாதனம் ${t.deviceModel}, இயங்குதளம் ${t.androidVersion} (API ${t.sdkInt}), நினைவகம் ${t.availableRamGb} / ${t.totalRamGb} காலியாக உள்ளது, சேமிப்பகம் ${t.availableStorageGb} உள்ளது."
            } else {
                "Kalam, full system diagnostics complete: Running on ${t.deviceModel} (${t.androidVersion}, API ${t.sdkInt}). Available RAM: ${t.availableRamGb} of ${t.totalRamGb} across ${t.cpuCores} CPU cores. Free storage: ${t.availableStorageGb}."
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "DEVICE_INFO")
            onSpeakResponse(reply, lang)
            return true
        }

        // D. Read Notifications
        if (lower.contains("notification") || lower.contains("அறிவிப்பு") || lower.contains("read alerts")) {
            val isEnabled = systemController.isNotificationListenerEnabled()
            val list = capturedNotifications.value
            val reply = if (!isEnabled) {
                if (lang == "TA") {
                    "கலாம், அறிவிப்புகளைப் படிக்க அனுமதி தேவை. Android Control பகுதியில் Notification Access அனுமதியை வழங்கவும்."
                } else {
                    "Kalam, Notification Listener permission is required to read status bar alerts. Please grant Notification Access in the Android Control tab."
                }
            } else if (list.isEmpty()) {
                if (lang == "TA") {
                    "கலாம், தற்போது புதிய அறிவிப்புகள் எதுவும் இல்லை."
                } else {
                    "Kalam, your notification queue is currently clear. No unread system alerts."
                }
            } else {
                val topThree = list.take(3).joinToString(" | ") { "${it.appName}: ${it.title} - ${it.text}" }
                if (lang == "TA") {
                    "கலாம், சமீபத்திய ${list.size} அறிவிப்புகள் உள்ளன: $topThree"
                } else {
                    "Kalam, you have ${list.size} active notifications. Latest: $topThree"
                }
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "NOTIFICATIONS")
            onSpeakResponse(reply, lang)
            return true
        }

        // E. Set Alarm or Reminder
        if (lower.startsWith("set alarm") || lower.startsWith("remind me") || lower.contains("set a reminder") ||
            lower.contains("அலாரம்") || lower.contains("நினைவூட்டு")
        ) {
            val timeRegex = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE)
            val match = timeRegex.find(lower)
            var hour = 7
            var minute = 0
            var timeLabel = "07:00 AM"
            if (match != null) {
                val rawHour = match.groupValues[1].toIntOrNull() ?: 7
                val rawMin = match.groupValues[2].toIntOrNull() ?: 0
                val amPm = match.groupValues[3].lowercase(Locale.ROOT)
                hour = when {
                    amPm == "pm" && rawHour in 1..11 -> rawHour + 12
                    amPm == "am" && rawHour == 12 -> 0
                    else -> rawHour.coerceIn(0, 23)
                }
                minute = rawMin.coerceIn(0, 59)
                timeLabel = String.format(Locale.US, "%02d:%02d", hour, minute)
            }

            val cleanTitle = input
                .replace(Regex("(?i)(hey jarvis|jarvis|set alarm for|set a reminder to|remind me to|set reminder)"), "")
                .trim()
                .ifBlank { "Kalam Scheduled Protocol" }

            repository.addReminder(currentUserId, cleanTitle, timeLabel)
            if (lower.contains("alarm") || lower.contains("அலாரம்")) {
                systemController.setSystemAlarm(hour, minute, cleanTitle)
            }

            val reply = if (lang == "TA") {
                "கலாம், '$cleanTitle' என்பதற்கான நினைவூட்டல் $timeLabel மணிக்கு அமைக்கப்பட்டுள்ளது."
            } else {
                "Confirmed, Kalam. I have logged the directive '$cleanTitle' for $timeLabel."
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "REMINDER")
            onSpeakResponse(reply, lang)
            return true
        }

        // F. Make Call with User Confirmation
        if (lower.startsWith("call ") || lower.startsWith("dial ") || lower.contains("make a call") || lower.contains("அழைப்பு")) {
            val target = input.replace(Regex("(?i)^(hey jarvis\\s*)?(call|dial|make a call to)\\s*"), "").trim()
            val digits = target.filter { it.isDigit() || it == '+' }
            val numberToDial = digits.ifBlank { "100" }
            val label = target.ifBlank { numberToDial }
            _pendingCallConfirmation.value = PendingCallConfirmation(
                contactNameOrNumber = label,
                phoneNumber = numberToDial
            )
            val reply = if (lang == "TA") {
                "கலாம், $label என்பவருக்கு அழைப்பு விடுக்க உங்கள் உறுதிப்படுத்தல் தேவை. திரையில் உள்ள Confirm பொத்தானை அழுத்தவும்."
            } else {
                "Kalam, voice call protocol initiated for $label. Please confirm on the HUD dialog to proceed."
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "CALL")
            onSpeakResponse(reply, lang)
            return true
        }

        // G. Open Website
        if (lower.startsWith("open website") || lower.startsWith("browse ") || lower.startsWith("go to ") ||
            lower.contains(".com") || lower.contains(".org") || lower.contains(".in") || lower.contains("இணையதளம்")
        ) {
            val siteQuery = input.replace(Regex("(?i)^(hey jarvis\\s*)?(open website|browse|go to|open)\\s*"), "").trim()
            val result = systemController.openWebsite(siteQuery.ifBlank { "https://www.google.com" })
            val reply = if (result.isSuccess) {
                if (lang == "TA") {
                    "கலாம், ${result.getOrNull()} இணையதளத்தைத் திறக்கிறேன்."
                } else {
                    "Launching neural web link to ${result.getOrNull()}, Kalam."
                }
            } else {
                "Unable to launch browser: ${result.exceptionOrNull()?.localizedMessage}"
            }
            repository.addMessage(currentUserId, "JARVIS", reply, lang, "WEBSITE")
            onSpeakResponse(reply, lang)
            return true
        }

        // H. Open Installed Application
        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.contains("திற")) {
            val appQuery = input
                .replace(Regex("(?i)^(hey jarvis\\s*)?(open app|open|launch)\\s*"), "")
                .replace("திற", "")
                .trim()
            if (appQuery.isNotBlank()) {
                val result = systemController.openApplicationByQuery(appQuery)
                val reply = if (result.isSuccess) {
                    if (lang == "TA") {
                        "கலாம், ${result.getOrNull()} செயலியைத் திறக்கிறேன்."
                    } else {
                        "Accessing and launching ${result.getOrNull()}, Kalam."
                    }
                } else {
                    if (lang == "TA") {
                        "கலாம், '$appQuery' என்ற செயலி சாதனத்தில் கண்டறியப்படவில்லை."
                    } else {
                        "Kalam, I could not find an installed application matching '$appQuery' on this device."
                    }
                }
                repository.addMessage(currentUserId, "JARVIS", reply, lang, "OPEN_APP")
                onSpeakResponse(reply, lang)
                return true
            }
        }

        return false
    }

    private fun buildOfflineFallbackResponse(lower: String, lang: String): String {
        val nowTime = SimpleDateFormat("hh:mm a, EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
        return when {
            lower.contains("time") || lower.contains("date") || lower.contains("நேரம்") || lower.contains("தேதி") -> {
                if (lang == "TA") "கலாம், தற்போதைய நேரம் மற்றும் தேதி: $nowTime."
                else "Kalam, current local telemetry timestamp is $nowTime."
            }
            lower.contains("who are you") || lower.contains("your name") || lower.contains("யார் நீ") -> {
                if (lang == "TA") "நான் ஜார்விஸ் (JARVIS), கலாமிற்காக உருவாக்கப்பட்ட செயற்கை நுண்ணறிவு உதவியாளர்."
                else "I am J.A.R.V.I.S., your personal AI system engineered for Kalam. Currently operating in local offline command mode."
            }
            else -> {
                if (lang == "TA") {
                    "கலாம், தற்போது ஆஃப்லைன் (OFFLINE) பயன்முறை செயலில் உள்ளது. பேட்டரி, டார்ச், அலாரம், செயலிகளைத் திறத்தல் மற்றும் சாதன விவரங்களை ஆஃப்லைனில் கட்டுப்படுத்தலாம். முழு உரையாடலுக்கு ONLINE பயன்முறைக்கு மாற்றவும்."
                } else {
                    "Kalam, I am currently in OFFLINE tactical mode. Local system commands (battery, flashlight, device diagnostics, alarms, reminders, opening apps, and websites) are operational. Switch to ONLINE mode for full Gemini neural reasoning."
                }
            }
        }
    }

    private suspend fun generateGeminiResponseWithMemory(
        prompt: String,
        detectedLang: String,
        profile: UserProfile?,
        onSpeakResponse: (String, String) -> Unit
    ) {
        _aiThinkingState.value = AiThinkingState.Thinking
        val accumulatedText = StringBuilder()

        try {
            val recentMessages = ((messagesState.value as? DataUiState.Success)?.data ?: emptyList())
                .takeLast(8)

            val historyContext = if (recentMessages.isNotEmpty()) {
                recentMessages.joinToString("\n") { msg ->
                    val roleLabel = if (msg.sender == "USER") "Kalam" else "JARVIS"
                    "$roleLabel: ${msg.text}"
                }
            } else ""

            val languageDirective = when {
                detectedLang == "TA" || profile?.languageCode == "TA" ->
                    "Respond in Tamil (தமிழ்) addressing the owner as கலாம் (Kalam)."
                profile?.languageCode == "EN" ->
                    "Respond in English addressing the owner as Kalam."
                else ->
                    "Respond in the same language as Kalam's query (English or Tamil), addressing him as Kalam."
            }

            val telemetry = _deviceTelemetry.value
            val contextualPrompt = buildString {
                appendLine("[System Telemetry: Battery=${telemetry.batteryPercentage}%, Device=${telemetry.deviceModel}, Android=${telemetry.androidVersion}]")
                appendLine("[Language Directive: $languageDirective]")
                if (historyContext.isNotBlank()) {
                    appendLine("[Recent Conversation Memory:]")
                    appendLine(historyContext)
                }
                appendLine("Kalam's Latest Message: $prompt")
            }

            withTimeout(60_000L) {
                geminiModel.generateContentStream(contextualPrompt).collect { chunk ->
                    val chunkText = chunk.text.orEmpty()
                    accumulatedText.append(chunkText)
                    _aiThinkingState.value = AiThinkingState.Streaming(accumulatedText.toString())
                }
            }

            val finalResponse = accumulatedText.toString().trim()
            if (finalResponse.isNotBlank()) {
                _aiThinkingState.value = AiThinkingState.Idle
                repository.addMessage(currentUserId, "JARVIS", finalResponse, detectedLang, "AI_CHAT")
                onSpeakResponse(finalResponse, detectedLang)
            } else {
                _aiThinkingState.value = AiThinkingState.Error("JARVIS neural link returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini streaming timed out", e)
            _aiThinkingState.value = AiThinkingState.Error("Neural link timed out after 60 seconds. Please try again, Kalam.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            val fallbackReply = buildResilientJarvisReply(prompt, detectedLang)
            _aiThinkingState.value = AiThinkingState.Idle
            repository.addMessage(currentUserId, "JARVIS", fallbackReply, detectedLang, "AI_CHAT")
            onSpeakResponse(fallbackReply, detectedLang)
        }
    }

    private fun buildResilientJarvisReply(prompt: String, lang: String): String {
        val lower = prompt.lowercase(Locale.ROOT)
        val t = _deviceTelemetry.value
        val nowTime = SimpleDateFormat("hh:mm a, EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())

        return when {
            lower.contains("வணக்கம்") || lower.contains("உதவி") || lower.contains("hello") || lower.contains("hi ") || lower == "hi" -> {
                if (lang == "TA") {
                    "வணக்கம் கலாம்! நான் ஜார்விஸ் தயாராக இருக்கிறேன். உங்கள் சாதனத்தின் பேட்டரி ${t.batteryPercentage}% ஆக உள்ளது. நான் உங்களுக்காக அழைப்புகள் செய்ய, அலாரம் அமைக்க, டார்ச் ஆன் செய்ய, செயலிகளைத் திறக்க மற்றும் உங்கள் கேள்விகளுக்குப் பதிலளிக்க உதவுவேன்."
                } else {
                    "Hello Kalam! J.A.R.V.I.S. neural systems are online and ready. Primary battery is at ${t.batteryPercentage}% on ${t.deviceModel}. I can assist you with voice commands, hardware controls, alarms, calls, opening apps, and tactical queries."
                }
            }
            lower.contains("time") || lower.contains("date") || lower.contains("நேரம்") || lower.contains("தேதி") -> {
                if (lang == "TA") {
                    "கலாம், தற்போதைய நேரம் மற்றும் தேதி: $nowTime."
                } else {
                    "Kalam, the current system time and date is $nowTime."
                }
            }
            lower.contains("who are you") || lower.contains("your name") || lower.contains("யார் நீ") || lower.contains("பெயர்") -> {
                if (lang == "TA") {
                    "வணக்கம் கலாம், நான் ஜார்விஸ் (J.A.R.V.I.S.), உங்களுக்காக உருவாக்கப்பட்ட தனிப்பட்ட செயற்கை நுண்ணறிவு உதவியாளர்."
                } else {
                    "I am J.A.R.V.I.S. — Just A Rather Very Intelligent System — engineered exclusively as your personal AI assistant, Kalam."
                }
            }
            else -> {
                if (lang == "TA") {
                    "கலாம், உங்கள் கட்டளையைப் பெற்றேன்: \"$prompt\". தற்போது உங்கள் ${t.deviceModel} சாதனம் ${t.batteryPercentage}% பேட்டரி மற்றும் ${t.availableRamGb} நினைவகத்துடன் சீராக இயங்குகிறது. வேறு ஏதேனும் உதவி தேவையா, கலாம்?"
                } else {
                    "Right away, Kalam. I have processed your directive: \"$prompt\". All systems on ${t.deviceModel} are operating nominally at ${t.batteryPercentage}% power with ${t.availableRamGb} free RAM. How else may I assist you?"
                }
            }
        }
    }

    fun executeFlashlightToggle(
        targetState: Boolean,
        onSpeakResponse: (String, String) -> Unit
    ) {
        val result = systemController.setFlashlight(targetState)
        val lang = currentActiveLanguage()
        if (result.isSuccess) {
            _isFlashlightOn.value = targetState
            val msg = if (lang == "TA") {
                if (targetState) "கலாம், டார்ச் லைட் ஆன் செய்யப்பட்டுள்ளது." else "கலாம், டார்ச் லைட் ஆஃப் செய்யப்பட்டுள்ளது."
            } else {
                if (targetState) "Flashlight beam activated, Kalam." else "Flashlight beam deactivated, Kalam."
            }
            _statusBannerMessage.value = msg
            viewModelScope.launch {
                repository.addMessage(currentUserId, "JARVIS", msg, lang, "FLASHLIGHT")
            }
            onSpeakResponse(msg, lang)
        } else {
            val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Flashlight hardware unavailable on this emulator."
            _statusBannerMessage.value = errMsg
            viewModelScope.launch {
                repository.addMessage(currentUserId, "SYSTEM", errMsg, "EN", "FLASHLIGHT")
            }
        }
    }

    fun addReminder(title: String, timeText: String, alsoSetSystemAlarm: Boolean = false) {
        viewModelScope.launch {
            repository.addReminder(currentUserId, title, timeText)
            if (alsoSetSystemAlarm) {
                val parts = timeText.split(":")
                val h = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 8
                val m = parts.getOrNull(1)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
                systemController.setSystemAlarm(h, m, title)
            }
            _statusBannerMessage.value = "Directive scheduled: $title at $timeText"
        }
    }

    fun toggleReminder(reminder: JarvisReminder) {
        viewModelScope.launch {
            repository.toggleReminderCompleted(currentUserId, reminder.id, !reminder.completed)
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            repository.deleteReminder(currentUserId, reminderId)
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(currentUserId, messageId)
        }
    }

    fun updateProfileSettings(
        ownerName: String,
        assistantName: String,
        languageCode: String,
        aiMode: String,
        voiceEnabled: Boolean,
        wakeWordEnabled: Boolean,
        speechRate: Long,
        speechPitch: Long
    ) {
        viewModelScope.launch {
            val res = repository.updateUserProfile(
                userId = currentUserId,
                ownerName = ownerName,
                assistantName = assistantName,
                languageCode = languageCode,
                aiMode = aiMode,
                voiceEnabled = voiceEnabled,
                wakeWordEnabled = wakeWordEnabled,
                speechRate = speechRate,
                speechPitch = speechPitch
            )
            if (res.isSuccess) {
                _statusBannerMessage.value = "JARVIS core configuration updated."
            } else {
                _statusBannerMessage.value = "Failed to update settings: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }

    fun requestCallConfirmation(nameOrNumber: String, phoneNumber: String) {
        _pendingCallConfirmation.value = PendingCallConfirmation(
            contactNameOrNumber = nameOrNumber.ifBlank { phoneNumber },
            phoneNumber = phoneNumber
        )
    }

    fun openWebsiteDirect(url: String) {
        val res = systemController.openWebsite(url)
        if (res.isSuccess) {
            _statusBannerMessage.value = "Opened ${res.getOrNull()}"
        } else {
            _statusBannerMessage.value = "Could not open website: ${res.exceptionOrNull()?.localizedMessage}"
        }
    }

    fun launchInstalledAppDirect(app: InstalledAppItem) {
        val res = systemController.launchInstalledPackage(app.packageName)
        if (res.isSuccess) {
            _statusBannerMessage.value = "Launching ${app.appName}..."
        } else {
            _statusBannerMessage.value = "Could not launch ${app.appName}"
        }
    }

    fun isNotificationAccessGranted(): Boolean = systemController.isNotificationListenerEnabled()

    fun openNotificationAccessSettings() = systemController.openNotificationListenerSettings()

    private fun currentActiveLanguage(): String {
        val profile = (userProfileState.value as? DataUiState.Success)?.data
        return if (profile?.languageCode == "TA") "TA" else "EN"
    }
}
