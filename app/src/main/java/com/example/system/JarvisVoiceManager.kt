package com.example.system

import android.content.Context
import android.content.Intent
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
import android.util.Log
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
private const val DEFAULT_JARVIS_VOICE_ID = "JBFqnCBsd6RMkjVDRZzb" // ElevenLabs "George" refined British/Multilingual JARVIS voice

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

    private val _ttsStatusText = MutableStateFlow("Initializing Neural Voice...")
    val ttsStatusText: StateFlow<String> = _ttsStatusText.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _lastSpokenText = MutableStateFlow("Yes Kalam, I'm listening. How can I help you?")
    val lastSpokenText: StateFlow<String> = _lastSpokenText.asStateFlow()

    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f
    private var preferredLanguage: String = "BOTH" // "EN", "TA", "BOTH"
    private var hasAutoGreetedOnOpen: Boolean = false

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
        initializeTtsEngine()
    }

    fun saveCustomElevenLabsCredentials(apiKey: String, voiceId: String) {
        voicePrefs.edit()
            .putString("custom_elevenlabs_api_key", apiKey.trim())
            .putString("custom_elevenlabs_voice_id", voiceId.trim().ifBlank { DEFAULT_JARVIS_VOICE_ID })
            .apply()
        _ttsStatusText.value = if (isElevenLabsConfigured()) {
            "ElevenLabs Neural Voice Active (EN / தமிழ்)"
        } else {
            "Android TTS Ready (EN / தமிழ்)"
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
        val customVoice = try {
            voicePrefs.getString("custom_elevenlabs_voice_id", "")?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (customVoice.isNotBlank() && !customVoice.startsWith("YOUR_")) {
            return customVoice
        }
        val raw = try {
            BuildConfig.ELEVENLABS_VOICE_ID.trim()
        } catch (_: Exception) {
            ""
        }
        return if (raw.isNotBlank() && !raw.startsWith("YOUR_")) raw else DEFAULT_JARVIS_VOICE_ID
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
                _ttsStatusText.value = if (isElevenLabsConfigured()) {
                    "ElevenLabs AI Voice + Android TTS Standby..."
                } else {
                    "Initializing Android TTS..."
                }
                tts = TextToSpeech(appContext, this)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize TextToSpeech", e)
                _ttsStatusText.value = "TTS Init Error: ${e.localizedMessage}"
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
                    _voiceAmplitude.value = 0.65f
                }

                override fun onDone(utteranceId: String?) {
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    Log.w(TAG, "TTS utterance error code=$errorCode id=$utteranceId")
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                }
            })

            val enResult = configureBestLocale(engine, isTamil = false)
            _isTtsReady.value = true
            _ttsStatusText.value = when {
                isElevenLabsConfigured() -> "ElevenLabs Neural Voice Active (EN / தமிழ்)"
                enResult -> "Android TTS Ready (EN / தமிழ்)"
                else -> "Android TTS Ready (Fallback)"
            }
            Log.d(TAG, "JARVIS TextToSpeech initialized successfully.")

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
                "ElevenLabs Neural Voice Active"
            } else {
                "TTS Engine Unavailable (status $status)"
            }
            Log.e(TAG, "TTS initialization returned status: $status")
            if (isElevenLabsConfigured()) {
                drainPendingQueue()
            }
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
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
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

    /**
     * Speaks a completed AI response or system confirmation aloud.
     * - If `ELEVENLABS_API_KEY` is configured in AI Studio Secrets, synthesizes natural human-like
     *   multilingual speech (Tamil & English) via ElevenLabs `eleven_multilingual_v2` API.
     * - Automatically falls back to Android native `TextToSpeech` if ElevenLabs is not configured
     *   or when offline/unreachable.
     */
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
            return
        }

        // Stop any active speech recognition or ongoing TTS/MediaPlayer playback first
        stopActivePlaybackOnly()

        val cleanText = sanitizeForSpeech(trimmed)
        if (cleanText.isBlank()) return

        // Route 1: ElevenLabs Neural Voice Synthesis if API Key is configured
        if (isElevenLabsConfigured()) {
            activeElevenLabsJob = voiceScope.launch {
                val success = synthesizeAndPlayWithElevenLabs(cleanText)
                if (!success && isActive) {
                    Log.w(TAG, "ElevenLabs synthesis failed or offline; falling back to Android native TTS.")
                    speakWithAndroidNativeTts(cleanText, forceLanguage, bypassMute)
                }
            }
            return
        }

        // Route 2: Android Native Text-to-Speech
        speakWithAndroidNativeTts(cleanText, forceLanguage, bypassMute)
    }

    private suspend fun synthesizeAndPlayWithElevenLabs(cleanText: String): Boolean = withContext(Dispatchers.IO) {
        val apiKey = getConfiguredElevenLabsKey()
        if (apiKey.isBlank()) return@withContext false

        val voiceId = getConfiguredElevenLabsVoiceId()
        val url = "https://api.elevenlabs.io/v1/text-to-speech/$voiceId?output_format=mp3_44100_128"

        try {
            withContext(Dispatchers.Main) {
                _ttsStatusText.value = "ElevenLabs Synthesizing..."
                _isSpeaking.value = true
                _voiceAmplitude.value = 0.5f
            }

            // ElevenLabs speed supports 0.7 to 1.2 in voice_settings
            val elevenSpeed = speechRate.coerceIn(0.7f, 1.2f).toDouble()
            val voiceSettingsJson = JSONObject().apply {
                put("stability", 0.50)
                put("similarity_boost", 0.80)
                put("style", 0.15)
                put("use_speaker_boost", true)
                put("speed", elevenSpeed)
            }

            val payloadJson = JSONObject().apply {
                put("text", cleanText.take(2500))
                put("model_id", "eleven_multilingual_v2") // Full English + Tamil (தமிழ்) neural voice support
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
                    _ttsStatusText.value = "ElevenLabs Neural Voice Active"
                    _isSpeaking.value = true
                    _voiceAmplitude.value = 0.78f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        try {
                            val playbackParams = player.playbackParams
                            playbackParams.speed = speechRate.coerceIn(0.5f, 2.0f)
                            playbackParams.pitch = speechPitch.coerceIn(0.5f, 2.0f)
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
                }
                mp.setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "ElevenLabs MediaPlayer error what=$what extra=$extra")
                    _isSpeaking.value = false
                    _voiceAmplitude.value = 0f
                    abandonAudioFocus()
                    releaseMediaPlayer()
                    audioFile.delete()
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
                        onVoiceErrorCallback("Tamil voice data is not installed on this device; configure ELEVENLABS_API_KEY in Secrets for neural Tamil voice or install Tamil TTS pack.")
                        "Kalam, I have displayed your Tamil response on the HUD screen."
                    }
                } else {
                    cleanText
                }

                ensureAudibleVolumeAndFocus()

                engine.setSpeechRate(speechRate)
                engine.setPitch(speechPitch)

                val chunks = splitIntoTtsChunks(finalSpeechText)
                _isSpeaking.value = true
                _voiceAmplitude.value = 0.65f

                chunks.forEachIndexed { index, chunk ->
                    val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                    val utteranceId = "jarvis_tts_${UUID.randomUUID()}"
                    val params = Bundle().apply {
                        putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
                        putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
                    }
                    val speakRes = engine.speak(chunk, queueMode, params, utteranceId)
                    if (speakRes == TextToSpeech.ERROR) {
                        Log.e(TAG, "TTS engine.speak returned ERROR; re-initializing engine and playing HUD confirmation tone.")
                        playHudToneFallback()
                        _isSpeaking.value = false
                        initializeTtsEngine()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Android TTS speak failed", e)
                _isSpeaking.value = false
                _voiceAmplitude.value = 0f
            }
        }
    }

    fun replayLastResponse() {
        val last = _lastSpokenText.value
        if (last.isNotBlank()) {
            speak(text = last, forceLanguage = null, bypassMute = true)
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
                            _ttsStatusText.value = if (isElevenLabsConfigured()) {
                                "ElevenLabs + Android TTS (தமிழ்)"
                            } else {
                                "Voice: தமிழ் (${candidate.toLanguageTag()})"
                            }
                            return true
                        }
                    }
                }
                configureEnglishLocale(engine)
                _ttsStatusText.value = "Voice: EN Fallback (Tamil pack missing)"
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
        val englishCandidates = listOf(
            Locale.forLanguageTag("en-IN"),
            Locale.US,
            Locale.UK,
            Locale.ENGLISH,
            Locale.getDefault()
        )
        for (candidate in englishCandidates) {
            val avail = engine.isLanguageAvailable(candidate)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                val setRes = engine.setLanguage(candidate)
                if (setRes != TextToSpeech.LANG_MISSING_DATA && setRes != TextToSpeech.LANG_NOT_SUPPORTED) {
                    _ttsStatusText.value = if (isElevenLabsConfigured()) {
                        "ElevenLabs Neural Voice Active"
                    } else {
                        "Voice: English (${candidate.toLanguageTag()})"
                    }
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
                val targetVol = (maxVol * 0.45f).toInt().coerceAtLeast(1)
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
            .replace(Regex("```[\\s\\S]*?```"), "Code block displayed on HUD.")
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

    fun startListening(languageOverride: String? = null) {
        mainHandler.post {
            try {
                stopSpeaking()

                if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                    onVoiceErrorCallback("Speech recognition service is not available on this device/emulator. Use the \"Hey Jarvis\" button or chat input.")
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
                }

                _partialTranscript.value = ""
                _isListening.value = true
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start speech recognizer", e)
                _isListening.value = false
                onVoiceErrorCallback(e.localizedMessage ?: "Unable to start microphone listening.")
            }
        }
    }

    fun stopListening() {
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
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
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
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Tap the JARVIS Core to speak again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required for voice commands."
                    else -> "Voice sensor standby (code $error)."
                }
                if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    onVoiceErrorCallback(message)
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
