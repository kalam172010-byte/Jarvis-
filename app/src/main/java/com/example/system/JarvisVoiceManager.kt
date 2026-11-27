package com.example.system

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit

private const val TAG = "JarvisVoiceManager"

enum class JarvisVoicePreset(
    val id: String,
    val displayName: String,
    val tamilLabel: String,
    val elevenLabsVoiceId: String,
    val pitchMultiplier: Float,
    val rateMultiplier: Float
) {
    JARVIS_PRIME(
        id = "JARVIS_PRIME",
        displayName = "Jarvis Prime (Original Studio)",
        tamilLabel = "ஜார்விஸ் பிரைம் (Original)",
        elevenLabsVoiceId = "JBFqnCBsd6RMkjVDRZzb", // George - Warm British Studio
        pitchMultiplier = 0.95f,
        rateMultiplier = 0.97f
    ),
    KALAM_DEEP(
        id = "KALAM_DEEP",
        displayName = "Kalam Command (Deep Cinema)",
        tamilLabel = "கலாம் கமாண்ட் (Deep Base)",
        elevenLabsVoiceId = "pNInz6obpgDQGcFmaJgB", // Adam - Deep Cinema Baritone
        pitchMultiplier = 0.86f,
        rateMultiplier = 0.95f
    ),
    TAMIL_NATURAL(
        id = "TAMIL_NATURAL",
        displayName = "Tamil Neural HD (Smooth)",
        tamilLabel = "தமிழ் நேச்சுரல் HD (இனிய குரல்)",
        elevenLabsVoiceId = "nPczCjzI2devNBz1zQrb", // Brian - Smooth Multilingual
        pitchMultiplier = 0.98f,
        rateMultiplier = 0.93f
    ),
    EXECUTIVE_CRISP(
        id = "EXECUTIVE_CRISP",
        displayName = "Executive Clear (Fast & Crisp)",
        tamilLabel = "தெளிவான வேகமான குரல்",
        elevenLabsVoiceId = "ErXwobaYiN019PkySvjV", // Antoni - Crisp Executive
        pitchMultiplier = 1.03f,
        rateMultiplier = 1.03f
    );

    companion object {
        fun fromId(id: String?): JarvisVoicePreset {
            return entries.firstOrNull { it.id == id } ?: JARVIS_PRIME
        }
    }
}

data class QueuedSpeech(
    val text: String,
    val forceLanguage: String?,
    val bypassMute: Boolean
)

class JarvisVoiceManager(
    context: Context
) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val voiceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var activeElevenLabsJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    // Latest UI callbacks (updated cleanly across Compose recompositions)
    @Volatile
    var onSpeechResultCallback: (text: String, isWakeWordOnly: Boolean) -> Unit = { _, _ -> }

    @Volatile
    var onWakeWordTriggeredCallback: () -> Unit = {}

    @Volatile
    var onVoiceErrorCallback: (String) -> Unit = {}

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val pendingSpeechQueue = ConcurrentLinkedQueue<QueuedSpeech>()

    private val _isTtsReady = MutableStateFlow(false)
    val isTtsReady: StateFlow<Boolean> = _isTtsReady.asStateFlow()

    private val _ttsStatusText = MutableStateFlow("Kalam Jarvis Voice Ready")
    val ttsStatusText: StateFlow<String> = _ttsStatusText.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    // Continuous Hands-Free Auto-Listen mode:
    // Tap once -> user speaks -> Jarvis replies aloud -> mic automatically turns back ON after reply!
    private val _isContinuousAutoListen = MutableStateFlow(false)
    val isContinuousAutoListen: StateFlow<Boolean> = _isContinuousAutoListen.asStateFlow()

    private val _activeVoicePreset = MutableStateFlow(JarvisVoicePreset.JARVIS_PRIME)
    val activeVoicePreset: StateFlow<JarvisVoicePreset> = _activeVoicePreset.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _lastSpokenText = MutableStateFlow("Yes Kalam, I'm listening. How can I help you?")
    val lastSpokenText: StateFlow<String> = _lastSpokenText.asStateFlow()

    @Volatile
    private var lastFinalUtteranceId: String? = null

    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private var preferredLanguage: String = "BOTH" // "EN", "TA", "BOTH"
    private var hasAutoGreetedOnOpen: Boolean = false

    private val autoResumeListeningRunnable = Runnable {
        if (_isContinuousAutoListen.value && !_isSpeaking.value && !_isListening.value && hasMicPermission()) {
            startListeningInternal(keepContinuousMode = true)
        }
    }

    private val speechAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private val voicePrefs by lazy {
        appContext.getSharedPreferences("jarvis_elevenlabs_prefs", Context.MODE_PRIVATE)
    }

    init {
        val savedPresetId = voicePrefs.getString("selected_voice_preset", JarvisVoicePreset.JARVIS_PRIME.id)
        _activeVoicePreset.value = JarvisVoicePreset.fromId(savedPresetId)
        initializeTtsEngine()
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun selectVoicePreset(preset: JarvisVoicePreset) {
        _activeVoicePreset.value = preset
        voicePrefs.edit().putString("selected_voice_preset", preset.id).apply()
        _ttsStatusText.value = "Voice: ${preset.displayName}"
        applyEffectiveRateAndPitch()
    }

    fun cycleNextVoicePreset(): JarvisVoicePreset {
        val all = JarvisVoicePreset.entries
        val nextIndex = (all.indexOf(_activeVoicePreset.value) + 1) % all.size
        val next = all[nextIndex]
        selectVoicePreset(next)
        return next
    }

    private fun applyEffectiveRateAndPitch() {
        val preset = _activeVoicePreset.value
        val effectiveRate = (speechRate * preset.rateMultiplier).coerceIn(0.55f, 1.85f)
        val effectivePitch = (speechPitch * preset.pitchMultiplier).coerceIn(0.60f, 1.65f)
        tts?.setSpeechRate(effectiveRate)
        tts?.setPitch(effectivePitch)
    }

    fun saveCustomElevenLabsCredentials(apiKey: String, voiceId: String) {
        val defaultId = _activeVoicePreset.value.elevenLabsVoiceId
        voicePrefs.edit()
            .putString("custom_elevenlabs_api_key", apiKey.trim())
            .putString("custom_elevenlabs_voice_id", voiceId.trim().ifBlank { defaultId })
            .apply()
        _ttsStatusText.value = if (isElevenLabsConfigured()) {
            "Premium Neural Voice Active (${_activeVoicePreset.value.displayName})"
        } else {
            "Kalam Jarvis HD Voice (${_activeVoicePreset.value.displayName})"
        }
    }

    fun getCustomElevenLabsApiKey(): String {
        return voicePrefs.getString("custom_elevenlabs_api_key", "")?.trim().orEmpty()
    }

    fun getCustomElevenLabsVoiceId(): String {
        return voicePrefs.getString("custom_elevenlabs_voice_id", "")?.trim().orEmpty()
            .ifBlank { getConfiguredElevenLabsVoiceId() }
    }

    fun isElevenLabsConfigured(): Boolean {
        val key = getConfiguredElevenLabsKey()
        return key.isNotBlank() &&
            key != "YOUR_ELEVENLABS_API_KEY" &&
            key != "MY_ELEVENLABS_API_KEY" &&
            !key.startsWith("YOUR_")
    }

    private fun getConfiguredElevenLabsKey(): String {
        val customKey = try {
            voicePrefs.getString("custom_elevenlabs_api_key", "")?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (customKey.isNotBlank() && !customKey.startsWith("YOUR_")) {
            return customKey
        }
        return try {
            BuildConfig.ELEVENLABS_API_KEY.trim()
        } catch (_: Exception) {
            ""
        }
    }

    private fun getConfiguredElevenLabsVoiceId(): String {
        val presetVoice = _activeVoicePreset.value.elevenLabsVoiceId
        val customVoice = try {
            voicePrefs.getString("custom_elevenlabs_voice_id", "")?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (customVoice.isNotBlank() && !customVoice.startsWith("YOUR_") &&
            _activeVoicePreset.value == JarvisVoicePreset.JARVIS_PRIME
        ) {
            return customVoice
        }
        if (presetVoice.isNotBlank()) {
            return presetVoice
        }
        val raw = try {
            BuildConfig.ELEVENLABS_VOICE_ID.trim()
        } catch (_: Exception) {
            ""
        }
        return if (raw.isNotBlank() && !raw.startsWith("YOUR_")) raw else JarvisVoicePreset.JARVIS_PRIME.elevenLabsVoiceId
    }

    fun initializeTtsEngine() {
        mainHandler.post {
            try {
                if (tts != null) {
                    try {
                        tts?.stop()
                        tts?.shutdown()
                    } catch (_: Exception) {
                    }
                }
                _isTtsReady.value = false
                _ttsStatusText.value = "Initializing Kalam Jarvis Voice..."
                tts = TextToSpeech(appContext, this)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize TextToSpeech", e)
                _ttsStatusText.value = "Voice Init Error: ${e.localizedMessage}"
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            try {
                engine.setAudioAttributes(speechAudioAttributes)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to set audio attributes on TTS", e)
            }

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                    _voiceAmplitude.value = 0.68f
                }

                override fun onDone(utteranceId: String?) {
                    val isFinalChunk = utteranceId == null || lastFinalUtteranceId == null || utteranceId == lastFinalUtteranceId
                    if (isFinalChunk) {
                        _isSpeaking.value = false
                        _voiceAmplitude.value = 0f
                        abandonAudioFocus()
                        scheduleAutoListenResumeIfActive()
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                    scheduleAutoListenResumeIfActive()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    Log.w(TAG, "TTS utterance error code=$errorCode id=$utteranceId")
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                    scheduleAutoListenResumeIfActive()
                }
            })

            configureBestLocale(engine, isTamil = false)
            applyEffectiveRateAndPitch()
            _isTtsReady.value = true
            _ttsStatusText.value = "Voice: ${_activeVoicePreset.value.displayName}"
            Log.d(TAG, "KALAM JARVIS TextToSpeech initialized successfully.")

            drainPendingQueue()

            if (!hasAutoGreetedOnOpen && !_isMuted.value) {
                hasAutoGreetedOnOpen = true
                speak(
                    text = "Yes Kalam, I'm listening. How can I help you?",
                    forceLanguage = "EN",
                    bypassMute = false
                )
            }
        } else {
            _isTtsReady.value = isElevenLabsConfigured()
            _ttsStatusText.value = if (isElevenLabsConfigured()) {
                "Premium Neural Voice Active"
            } else {
                "Voice Engine Standby"
            }
            Log.e(TAG, "TTS initialization returned status: $status")
            if (isElevenLabsConfigured()) {
                drainPendingQueue()
            }
        }
    }

    private fun scheduleAutoListenResumeIfActive(delayMs: Long = 480L) {
        mainHandler.removeCallbacks(autoResumeListeningRunnable)
        if (_isContinuousAutoListen.value && hasMicPermission()) {
            mainHandler.postDelayed(autoResumeListeningRunnable, delayMs)
        }
    }

    private fun drainPendingQueue() {
        var latestItem: QueuedSpeech? = null
        while (true) {
            val next = pendingSpeechQueue.poll() ?: break
            latestItem = next
        }
        if (latestItem != null) {
            speak(
                text = latestItem.text,
                forceLanguage = latestItem.forceLanguage,
                bypassMute = latestItem.bypassMute
            )
        }
    }

    fun updateVoiceConfig(
        enabled: Boolean,
        ratePercent: Long,
        pitchPercent: Long,
        languageCode: String
    ) {
        _isMuted.value = !enabled
        speechRate = (ratePercent.coerceIn(50L, 200L) / 100f)
        speechPitch = (pitchPercent.coerceIn(50L, 200L) / 100f)
        preferredLanguage = languageCode
        applyEffectiveRateAndPitch()
        if (!enabled) {
            stopSpeaking()
        }
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        if (muted) {
            stopSpeaking()
        }
    }

    fun toggleMute(): Boolean {
        val nextMuted = !_isMuted.value
        setMuted(nextMuted)
        return nextMuted
    }

    fun setContinuousAutoListen(enabled: Boolean) {
        _isContinuousAutoListen.value = enabled
        if (!enabled) {
            mainHandler.removeCallbacks(autoResumeListeningRunnable)
            if (_isListening.value) {
                stopListening(disableContinuous = true)
            }
        } else if (!_isSpeaking.value && !_isListening.value && hasMicPermission()) {
            startListeningInternal(keepContinuousMode = true)
        }
    }

    fun speak(
        text: String,
        forceLanguage: String? = null,
        bypassMute: Boolean = false
    ) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return

        _lastSpokenText.value = trimmed

        if (_isMuted.value && !bypassMute) {
            Log.d(TAG, "Voice output is currently muted; skipping speech.")
            scheduleAutoListenResumeIfActive()
            return
        }

        mainHandler.removeCallbacks(autoResumeListeningRunnable)
        stopActivePlaybackOnly()

        val cleanText = sanitizeForSpeech(trimmed)
        if (cleanText.isBlank()) {
            scheduleAutoListenResumeIfActive()
            return
        }

        // Route 1: ElevenLabs Neural Voice Synthesis if API Key is configured
        if (isElevenLabsConfigured()) {
            activeElevenLabsJob = voiceScope.launch {
                val success = synthesizeAndPlayWithElevenLabs(cleanText)
                if (!success && isActive) {
                    Log.w(TAG, "ElevenLabs synthesis failed or offline; falling back to Android HD TTS.")
                    speakWithAndroidNativeTts(cleanText, forceLanguage, bypassMute)
                }
            }
            return
        }

        // Route 2: Android Native HD Text-to-Speech
        speakWithAndroidNativeTts(cleanText, forceLanguage, bypassMute)
    }

    private suspend fun synthesizeAndPlayWithElevenLabs(cleanText: String): Boolean = withContext(Dispatchers.IO) {
        val apiKey = getConfiguredElevenLabsKey()
        if (apiKey.isBlank()) return@withContext false

        val voiceId = getConfiguredElevenLabsVoiceId()
        val url = "https://api.elevenlabs.io/v1/text-to-speech/$voiceId?output_format=mp3_44100_128"

        try {
            withContext(Dispatchers.Main) {
                _ttsStatusText.value = "Kalam Jarvis Neural Voice..."
                _isSpeaking.value = true
                _voiceAmplitude.value = 0.55f
            }

            val preset = _activeVoicePreset.value
            val elevenSpeed = (speechRate * preset.rateMultiplier).coerceIn(0.75f, 1.20f).toDouble()
            val voiceSettingsJson = JSONObject().apply {
                put("stability", 0.58)
                put("similarity_boost", 0.86)
                put("style", 0.22)
                put("use_speaker_boost", true)
                put("speed", elevenSpeed)
            }

            val payloadJson = JSONObject().apply {
                put("text", cleanText.take(2500))
                put("model_id", "eleven_multilingual_v2")
                put("voice_settings", voiceSettingsJson)
            }

            val requestBody = payloadJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(url)
                .addHeader("xi-api-key", apiKey)
                .addHeader("Accept", "audio/mpeg")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()

            val audioFile = File(appContext.cacheDir, "jarvis_elevenlabs_${UUID.randomUUID()}.mp3")
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty().take(200)
                    Log.e(TAG, "ElevenLabs HTTP ${response.code}: $errBody")
                    return@withContext false
                }
                val bytes = response.body?.bytes() ?: return@withContext false
                if (bytes.isEmpty()) return@withContext false
                FileOutputStream(audioFile).use { fos ->
                    fos.write(bytes)
                }
            }

            withContext(Dispatchers.Main) {
                ensureAudibleVolumeAndFocus()
                releaseMediaPlayer()

                val mp = MediaPlayer()
                mediaPlayer = mp
                mp.setAudioAttributes(speechAudioAttributes)
                mp.setDataSource(audioFile.absolutePath)
                mp.setOnPreparedListener { player ->
                    _ttsStatusText.value = "Voice: ${_activeVoicePreset.value.displayName}"
                    _isSpeaking.value = true
                    _voiceAmplitude.value = 0.82f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        try {
                            val playbackParams = player.playbackParams
                            playbackParams.speed = (speechRate * preset.rateMultiplier).coerceIn(0.6f, 1.8f)
                            playbackParams.pitch = (speechPitch * preset.pitchMultiplier).coerceIn(0.65f, 1.5f)
                            player.playbackParams = playbackParams
                        } catch (_: Exception) {
                        }
                    }
                    player.start()
                }
                mp.setOnCompletionListener {
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                    releaseMediaPlayer()
                    audioFile.delete()
                    scheduleAutoListenResumeIfActive()
                }
                mp.setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "ElevenLabs MediaPlayer error what=$what extra=$extra")
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                    releaseMediaPlayer()
                    audioFile.delete()
                    scheduleAutoListenResumeIfActive()
                    true
                }
                mp.prepareAsync()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "ElevenLabs synthesis exception", e)
            false
        }
    }

    private fun speakWithAndroidNativeTts(
        cleanText: String,
        forceLanguage: String?,
        bypassMute: Boolean
    ) {
        if (!_isTtsReady.value || tts == null) {
            Log.d(TAG, "Android TTS not ready yet; queueing speech: $cleanText")
            pendingSpeechQueue.add(QueuedSpeech(cleanText, forceLanguage, bypassMute))
            if (tts == null) {
                initializeTtsEngine()
            }
            return
        }

        mainHandler.post {
            try {
                val engine = tts ?: return@post
                engine.stop()

                val hasTamilChars = cleanText.any { it in '\u0B80'..'\u0BFF' }
                val targetIsTamil = hasTamilChars || forceLanguage == "TA"
                val localeConfigured = configureBestLocale(engine, isTamil = targetIsTamil)

                val finalSpeechText = if (targetIsTamil && !localeConfigured) {
                    val asciiPortion = cleanText.filter { it.code < 0x0B80 || it.code > 0x0BFF }.trim()
                    if (asciiPortion.length >= 6) {
                        asciiPortion
                    } else {
                        "Kalam, I have displayed your Tamil response on the screen."
                    }
                } else {
                    cleanText
                }

                ensureAudibleVolumeAndFocus()
                applyEffectiveRateAndPitch()

                val chunks = splitIntoTtsChunks(finalSpeechText)
                _isSpeaking.value = true
                _voiceAmplitude.value = 0.72f

                chunks.forEachIndexed { index, chunk ->
                    val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val utteranceId = "jarvis_tts_${index}_${UUID.randomUUID()}"
                    if (index == chunks.lastIndex) {
                        lastFinalUtteranceId = utteranceId
                    }
                    val params = Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
                    }
                    val speakRes = engine.speak(chunk, queueMode, params, utteranceId)
                    if (speakRes == TextToSpeech.ERROR) {
                        Log.e(TAG, "TTS engine.speak returned ERROR; re-initializing engine.")
                        playHudToneFallback()
                        _isSpeaking.value = false
                        initializeTtsEngine()
                        scheduleAutoListenResumeIfActive()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Android TTS speak failed", e)
                _isSpeaking.value = false
                _voiceAmplitude.value = 0f
                scheduleAutoListenResumeIfActive()
            }
        }
    }

    fun replayLastResponse() {
        val last = _lastSpokenText.value
        if (last.isNotBlank()) {
            speak(text = last, forceLanguage = null, bypassMute = true)
        }
    }

    /**
     * Selects the highest-quality neural/natural voice installed on the Android device for Tamil or English.
     */
    private fun selectBestNeuralVoice(engine: TextToSpeech, targetLocale: Locale, isTamil: Boolean) {
        try {
            val availableVoices = engine.voices ?: return
            val targetLang = targetLocale.language.lowercase(Locale.ROOT)
            val matchingVoices = availableVoices.filter { voice ->
                voice != null &&
                    !voice.isNetworkConnectionRequired.not() // evaluate all matching locale voices
                    && voice.locale?.language?.lowercase(Locale.ROOT) == targetLang
                    && !voice.features.orEmpty().contains("notInstalled")
            }.ifEmpty {
                availableVoices.filter { voice ->
                    voice != null &&
                        voice.locale?.language?.lowercase(Locale.ROOT) == targetLang &&
                        !voice.features.orEmpty().contains("notInstalled")
                }
            }

            if (matchingVoices.isEmpty()) return

            val preset = _activeVoicePreset.value
            val bestVoice: Voice? = matchingVoices.maxByOrNull { voice ->
                var score = voice.quality // QUALITY_VERY_HIGH = 500, QUALITY_HIGH = 400, NORMAL = 300
                val nameLower = voice.name.lowercase(Locale.ROOT)
                if (nameLower.contains("network") || nameLower.contains("neural") || nameLower.contains("wavenet")) {
                    score += 250
                }
                if (!isTamil) {
                    when (preset) {
                        JarvisVoicePreset.JARVIS_PRIME -> {
                            if (nameLower.contains("en-gb") || nameLower.contains("rjs") || nameLower.contains("male")) score += 120
                        }
                        JarvisVoicePreset.KALAM_DEEP -> {
                            if (nameLower.contains("en-us") || nameLower.contains("iom") || nameLower.contains("tpd")) score += 120
                        }
                        JarvisVoicePreset.TAMIL_NATURAL -> {
                            if (nameLower.contains("en-in") || nameLower.contains("end") || nameLower.contains("ene")) score += 120
                        }
                        JarvisVoicePreset.EXECUTIVE_CRISP -> {
                            if (nameLower.contains("en-in") || nameLower.contains("en-gb")) score += 100
                        }
                    }
                } else {
                    if (nameLower.contains("ta-in") || nameLower.contains("tad") || nameLower.contains("taf")) {
                        score += 150
                    }
                }
                score
            }

            if (bestVoice != null) {
                engine.voice = bestVoice
            }
        } catch (e: Exception) {
            Log.w(TAG, "Best voice selection fallback", e)
        }
    }

    private fun configureBestLocale(engine: TextToSpeech, isTamil: Boolean): Boolean {
        return try {
            if (isTamil) {
                val tamilCandidates = listOf(
                    Locale.forLanguageTag("ta-IN"),
                    Locale.forLanguageTag("ta-LK"),
                    Locale.forLanguageTag("ta-SG"),
                    Locale("ta")
                )
                for (candidate in tamilCandidates) {
                    val avail = engine.isLanguageAvailable(candidate)
                    if (avail >= TextToSpeech.LANG_AVAILABLE) {
                        val setRes = engine.setLanguage(candidate)
                        if (setRes != TextToSpeech.LANG_MISSING_DATA && setRes != TextToSpeech.LANG_NOT_SUPPORTED) {
                            selectBestNeuralVoice(engine, candidate, isTamil = true)
                            _ttsStatusText.value = "Voice: ${_activeVoicePreset.value.tamilLabel}"
                            return true
                        }
                    }
                }
                configureEnglishLocale(engine)
                false
            } else {
                configureEnglishLocale(engine)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Locale configuration fallback triggered", e)
            false
        }
    }

    private fun configureEnglishLocale(engine: TextToSpeech): Boolean {
        val englishCandidates = when (_activeVoicePreset.value) {
            JarvisVoicePreset.JARVIS_PRIME -> listOf(
                Locale.UK,
                Locale.forLanguageTag("en-IN"),
                Locale.US,
                Locale.ENGLISH
            )
            JarvisVoicePreset.KALAM_DEEP -> listOf(
                Locale.US,
                Locale.UK,
                Locale.forLanguageTag("en-IN"),
                Locale.ENGLISH
            )
            else -> listOf(
                Locale.forLanguageTag("en-IN"),
                Locale.UK,
                Locale.US,
                Locale.ENGLISH
            )
        }
        for (candidate in englishCandidates) {
            val avail = engine.isLanguageAvailable(candidate)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                val setRes = engine.setLanguage(candidate)
                if (setRes != TextToSpeech.LANG_MISSING_DATA && setRes != TextToSpeech.LANG_NOT_SUPPORTED) {
                    selectBestNeuralVoice(engine, candidate, isTamil = false)
                    _ttsStatusText.value = "Voice: ${_activeVoicePreset.value.displayName}"
                    return true
                }
            }
        }
        return false
    }

    private fun ensureAudibleVolumeAndFocus() {
        try {
            val am = audioManager ?: return
            val currentVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (currentVol == 0 && maxVol > 0) {
                val targetVol = (maxVol * 0.55f).toInt().coerceAtLeast(1)
                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(speechAudioAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener { }
                    .build()
                audioFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not adjust audio focus or volume", e)
        }
    }

    private fun abandonAudioFocus() {
        try {
            val am = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        }
    }

    private fun playHudToneFallback() {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            mainHandler.postDelayed({ toneGen.release() }, 250L)
        } catch (_: Exception) {
        }
    }

    private fun sanitizeForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), "")
            .replace("**", "")
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .replace("•", ", ")
            .replace("J.A.R.V.I.S.", "Jarvis")
            .replace("JARVIS", "Jarvis")
            .replace("KALAM", "Kalam")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitIntoTtsChunks(text: String, maxChunkLen: Int = 1200): List<String> {
        if (text.length <= maxChunkLen) return listOf(text)
        val result = mutableListOf<String>()
        var remaining = text
        while (remaining.isNotEmpty()) {
            if (remaining.length <= maxChunkLen) {
                result.add(remaining)
                break
            }
            val slice = remaining.substring(0, maxChunkLen)
            val splitIndex = slice.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', ','))
                .takeIf { it >= maxChunkLen / 3 } ?: maxChunkLen
            result.add(remaining.substring(0, splitIndex + 1).trim())
            remaining = remaining.substring(splitIndex + 1).trim()
        }
        return result.filter { it.isNotBlank() }
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun stopActivePlaybackOnly() {
        activeElevenLabsJob?.cancel()
        activeElevenLabsJob = null
        mainHandler.post {
            if (_isListening.value) {
                try {
                    speechRecognizer?.stopListening()
                } catch (_: Exception) {
                }
                _isListening.value = false
            }
            releaseMediaPlayer()
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            _isSpeaking.value = false
            _voiceAmplitude.value = 0f
        }
    }

    fun stopSpeaking() {
        activeElevenLabsJob?.cancel()
        activeElevenLabsJob = null
        mainHandler.post {
            try {
                pendingSpeechQueue.clear()
                releaseMediaPlayer()
                tts?.stop()
            } catch (_: Exception) {
            } finally {
                _isSpeaking.value = false
                _voiceAmplitude.value = 0f
                abandonAudioFocus()
            }
        }
    }

    /**
     * Starts listening and activates Continuous Hands-Free Mode so that after Kalam speaks and
     * Jarvis finishes speaking the response aloud, the microphone automatically stays ON.
     */
    fun startListening(languageOverride: String? = null) {
        _isContinuousAutoListen.value = true
        startListeningInternal(languageOverride = languageOverride, keepContinuousMode = true)
    }

    private fun startListeningInternal(
        languageOverride: String? = null,
        keepContinuousMode: Boolean = true
    ) {
        mainHandler.removeCallbacks(autoResumeListeningRunnable)
        if (keepContinuousMode) {
            _isContinuousAutoListen.value = true
        }
        mainHandler.post {
            try {
                stopSpeaking()

                if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                    _isContinuousAutoListen.value = false
                    onVoiceErrorCallback("Speech recognition service is not available on this device. Use the text input below.")
                    return@post
                }

                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                        setRecognitionListener(createRecognitionListener())
                    }
                }

                val recognizerLocale = when (languageOverride ?: preferredLanguage) {
                    "TA" -> "ta-IN"
                    else -> "en-IN"
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, recognizerLocale)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                }

                _partialTranscript.value = ""
                _isListening.value = true
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start speech recognizer", e)
                _isListening.value = false
            }
        }
    }

    fun stopListening(disableContinuous: Boolean = true) {
        if (disableContinuous) {
            _isContinuousAutoListen.value = false
            mainHandler.removeCallbacks(autoResumeListeningRunnable)
        }
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            } finally {
                _isListening.value = false
                _voiceAmplitude.value = 0f
            }
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1.0f)
                _voiceAmplitude.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _voiceAmplitude.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _voiceAmplitude.value = 0f

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    _isContinuousAutoListen.value = false
                    onVoiceErrorCallback("Microphone permission is required for voice commands.")
                    return
                }

                // If Continuous Hands-Free Mode is active and silence/no-match occurred,
                // keep the microphone alive automatically after a short pause!
                if (_isContinuousAutoListen.value && !_isSpeaking.value) {
                    if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                        try {
                            speechRecognizer?.cancel()
                        } catch (_: Exception) {
                        }
                    }
                    scheduleAutoListenResumeIfActive(delayMs = 700L)
                }
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _voiceAmplitude.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val spokenText = matches?.firstOrNull()?.trim().orEmpty()
                _partialTranscript.value = ""
                if (spokenText.isNotBlank()) {
                    processSpokenInput(spokenText)
                } else if (_isContinuousAutoListen.value && !_isSpeaking.value) {
                    scheduleAutoListenResumeIfActive(delayMs = 600L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun processSpokenInput(spoken: String) {
        val lower = spoken.lowercase(Locale.ROOT).trim()
        val wakePhrases = listOf("hey jarvis", "hi jarvis", "hello jarvis", "jarvis", "ஹே ஜார்விஸ்", "ஜார்விஸ்")
        val isExactWakeWord = wakePhrases.any { lower == it || lower == "$it." || lower == "$it!" }

        if (isExactWakeWord) {
            onWakeWordTriggeredCallback()
            onSpeechResultCallback(spoken, true)
        } else {
            onSpeechResultCallback(spoken, false)
        }
    }

    fun shutdown() {
        _isContinuousAutoListen.value = false
        mainHandler.removeCallbacks(autoResumeListeningRunnable)
        activeElevenLabsJob?.cancel()
        voiceScope.cancel()
        mainHandler.post {
            try {
                pendingSpeechQueue.clear()
                releaseMediaPlayer()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {
            }
            try {
                tts?.stop()
                tts?.shutdown()
                tts = null
                _isTtsReady.value = false
            } catch (_: Exception) {
            }
            abandonAudioFocus()
        }
    }
}
