package com.nyyrox.aniverse.data.novel

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

/**
 * Pure JVM-testable helpers for preparing light novel / web novel paragraphs
 * for Android/Google built-in Text-to-Speech synthesis.
 */
object NovelTtsTextUtils {

    private val INLINE_IMAGE_TAG_REGEX = Regex("""\[img].*?\[/img]""", RegexOption.IGNORE_CASE)
    private val ORNAMENT_LINE_REGEX = Regex("""^[\s*\-_~=.•·◇◆◈✦✧★☆#+|/\\]{2,}$""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun isImageParagraph(paragraph: String): Boolean {
        val trimmed = paragraph.trim()
        return trimmed.startsWith("[img]", ignoreCase = true) &&
            trimmed.endsWith("[/img]", ignoreCase = true)
    }

    fun sanitizeSpeakableText(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || isImageParagraph(trimmed)) return ""
        val withoutImages = INLINE_IMAGE_TAG_REGEX.replace(trimmed, " ").trim()
        if (withoutImages.isEmpty() || ORNAMENT_LINE_REGEX.matches(withoutImages)) return ""
        if (!withoutImages.any { it.isLetterOrDigit() }) return ""
        return MULTI_SPACE_REGEX.replace(withoutImages, " ").trim()
    }

    fun isSpeakableParagraph(paragraph: String): Boolean =
        sanitizeSpeakableText(paragraph).isNotEmpty()

    fun firstSpeakableIndex(paragraphs: List<String>, startIndex: Int = 0): Int? {
        if (paragraphs.isEmpty()) return null
        val safeStart = startIndex.coerceIn(0, paragraphs.lastIndex)
        for (i in safeStart until paragraphs.size) {
            if (isSpeakableParagraph(paragraphs[i])) return i
        }
        return null
    }

    fun nextSpeakableIndex(paragraphs: List<String>, afterIndex: Int): Int? {
        if (paragraphs.isEmpty()) return null
        val start = (afterIndex + 1).coerceAtLeast(0)
        for (i in start until paragraphs.size) {
            if (isSpeakableParagraph(paragraphs[i])) return i
        }
        return null
    }

    fun prevSpeakableIndex(paragraphs: List<String>, beforeIndex: Int): Int? {
        if (paragraphs.isEmpty()) return null
        val start = (beforeIndex - 1).coerceAtMost(paragraphs.lastIndex)
        for (i in start downTo 0) {
            if (isSpeakableParagraph(paragraphs[i])) return i
        }
        return null
    }

    /**
     * Splits long novel paragraphs on sentence/clause/word boundaries so we stay
     * safely below Android TextToSpeech.getMaxSpeechInputLength() (~4000 chars).
     */
    fun splitForTtsUtterance(text: String, maxChars: Int = 3000): List<String> {
        val clean = sanitizeSpeakableText(text)
        if (clean.isEmpty()) return emptyList()
        val limit = maxChars.coerceAtLeast(100)
        if (clean.length <= limit) return listOf(clean)

        val chunks = mutableListOf<String>()
        var cursor = 0
        while (cursor < clean.length) {
            val remaining = clean.length - cursor
            if (remaining <= limit) {
                chunks.add(clean.substring(cursor).trim())
                break
            }

            val windowEnd = (cursor + limit).coerceAtMost(clean.length)
            val slice = clean.substring(cursor, windowEnd)

            // Prefer splitting cleanly after sentence terminators, then clauses, then spaces.
            val splitOffset = findBestSplitOffset(slice)
            val end = if (splitOffset > limit / 4) cursor + splitOffset else windowEnd
            val part = clean.substring(cursor, end).trim()
            if (part.isNotEmpty()) chunks.add(part)
            cursor = end
            while (cursor < clean.length && clean[cursor].isWhitespace()) cursor++
        }
        return chunks
    }

    private fun findBestSplitOffset(slice: String): Int {
        val sentenceMarks = listOf(". ", "! ", "? ", ".\"", ".”", "!\"", "?\"", "; ", " — ")
        var best = -1
        for (mark in sentenceMarks) {
            val idx = slice.lastIndexOf(mark)
            if (idx > best) best = idx + mark.length
        }
        if (best > 0) return best

        val commaIdx = slice.lastIndexOf(", ")
        if (commaIdx > slice.length / 3) return commaIdx + 2

        val spaceIdx = slice.lastIndexOf(' ')
        if (spaceIdx > 0) return spaceIdx

        return slice.length
    }

    /**
     * Light novel readers commonly open English translations even when device locale is non-English.
     * Detects whether a sample of chapter text is predominantly Latin characters.
     */
    fun isPredominantlyLatin(sample: String): Boolean {
        var letters = 0
        var latinLetters = 0
        for (ch in sample) {
            if (ch.isLetter()) {
                letters++
                if (ch.code in 0x0041..0x024F) latinLetters++
            }
        }
        if (letters == 0) return true
        return latinLetters * 100 / letters >= 70
    }
}

data class NovelTtsVoiceOption(
    val name: String,
    val displayName: String,
    val localeTag: String,
    val isOffline: Boolean
)

data class NovelTtsUiState(
    val isInitializing: Boolean = false,
    val isReady: Boolean = false,
    val isActive: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val activeParagraphIndex: Int? = null,
    val totalParagraphs: Int = 0,
    val enginePackage: String = "",
    val engineLabel: String = "Google Speech Services",
    val selectedVoiceName: String? = null,
    val availableVoices: List<NovelTtsVoiceOption> = emptyList(),
    val errorMessage: String? = null
)

/**
 * Controls Android's built-in TextToSpeech (preferring Google TTS: com.google.android.tts)
 * for hands-free light novel narration with paragraph highlighting and chapter auto-advance.
 */
class NovelTtsController(
    context: Context,
    private val onAutoAdvanceChapter: (nextChapterSlug: String) -> Unit
) {
    companion object {
        const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
        private const val UTTERANCE_PREFIX = "zenkai_tts_"
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _state = MutableStateFlow(NovelTtsUiState())
    val state: StateFlow<NovelTtsUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var triedFallbackDefault = false
    private var isDisposed = false
    private var speakGeneration = 0L

    private var currentParagraphs: List<String> = emptyList()
    private var currentChapterTitle: String = ""
    private var currentChapterSlug: String = ""
    private var currentNextChapterSlug: String? = null
    private var currentChunks: List<String> = emptyList()
    private var currentChunkIndex: Int = 0

    private var speed: Float = 1.0f
    private var pitch: Float = 1.0f
    private var preferredVoiceName: String? = null
    private var autoNextChapter: Boolean = true
    private var speakChapterTitle: Boolean = true

    private var pendingStartParagraphIndex: Int? = null
    private var pendingSpeakTitleFirst: Boolean = false
    private var pausedByAudioFocus = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private val speechAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainHandler.post {
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    if (_state.value.isSpeaking) {
                        pausedByAudioFocus = true
                        pauseInternal(releaseAudioFocus = false)
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    pausedByAudioFocus = false
                    if (_state.value.isSpeaking) {
                        pauseInternal(releaseAudioFocus = true)
                    }
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    if (pausedByAudioFocus) {
                        pausedByAudioFocus = false
                        resume()
                    }
                }
            }
        }
    }

    fun updateSettings(
        speed: Float,
        pitch: Float,
        voiceName: String?,
        autoNextChapter: Boolean,
        speakChapterTitle: Boolean
    ) {
        val speedChanged = kotlin.math.abs(this.speed - speed) > 0.01f
        val pitchChanged = kotlin.math.abs(this.pitch - pitch) > 0.01f
        val voiceChanged = this.preferredVoiceName != voiceName

        this.speed = speed.coerceIn(0.5f, 2.5f)
        this.pitch = pitch.coerceIn(0.6f, 1.6f)
        this.preferredVoiceName = voiceName
        this.autoNextChapter = autoNextChapter
        this.speakChapterTitle = speakChapterTitle

        val engine = tts ?: return
        if (!_state.value.isReady) return

        engine.setSpeechRate(this.speed)
        engine.setPitch(this.pitch)

        if (voiceChanged && voiceName != null) {
            applyVoiceByName(engine, voiceName)
        }

        if (_state.value.isSpeaking && (speedChanged || pitchChanged || voiceChanged)) {
            val activeIdx = _state.value.activeParagraphIndex ?: return
            speakParagraphInternal(
                paragraphIndex = activeIdx,
                chunkIndex = currentChunkIndex.coerceAtLeast(0),
                includeTitle = false
            )
        }
    }

    fun bindChapter(
        chapterSlug: String,
        title: String,
        paragraphs: List<String>,
        nextChapterSlug: String?
    ) {
        val isNewChapter = currentChapterSlug.isNotEmpty() && currentChapterSlug != chapterSlug
        currentChapterSlug = chapterSlug
        currentChapterTitle = title
        currentParagraphs = paragraphs
        currentNextChapterSlug = nextChapterSlug
        _state.update { it.copy(totalParagraphs = paragraphs.size) }

        if (isNewChapter && _state.value.isActive) {
            if (!_state.value.isPaused) {
                // Seamlessly continue reading from start of newly loaded chapter
                val firstIdx = NovelTtsTextUtils.firstSpeakableIndex(paragraphs, 0)
                if (firstIdx != null) {
                    startFromParagraph(firstIdx, speakTitlePrefix = speakChapterTitle)
                } else {
                    stop()
                }
            } else {
                // Manual chapter switch while paused: reset cursor cleanly without auto-playing
                speakGeneration++
                currentChunks = emptyList()
                currentChunkIndex = 0
                val firstIdx = NovelTtsTextUtils.firstSpeakableIndex(paragraphs, 0)
                _state.update { it.copy(activeParagraphIndex = firstIdx) }
            }
        }
    }

    fun togglePlayPause(fallbackStartIndex: Int = 0) {
        val current = _state.value
        when {
            current.isSpeaking -> pause()
            current.isActive && current.isPaused -> resume()
            else -> startFromParagraph(fallbackStartIndex, speakTitlePrefix = fallbackStartIndex <= 0 && speakChapterTitle)
        }
    }

    fun startFromParagraph(requestedIndex: Int, speakTitlePrefix: Boolean = false) {
        if (isDisposed || currentParagraphs.isEmpty()) return
        val targetIndex = NovelTtsTextUtils.firstSpeakableIndex(currentParagraphs, requestedIndex)
            ?: NovelTtsTextUtils.firstSpeakableIndex(currentParagraphs, 0)
            ?: run {
                _state.update { it.copy(errorMessage = "No readable text found in this chapter.") }
                return
            }

        pendingStartParagraphIndex = targetIndex
        pendingSpeakTitleFirst = speakTitlePrefix

        _state.update {
            it.copy(
                isActive = true,
                isPaused = false,
                activeParagraphIndex = targetIndex,
                errorMessage = null
            )
        }

        if (tts == null) {
            if (!_state.value.isInitializing) {
                triedFallbackDefault = false
                initializeEngine()
            }
            return
        }

        if (_state.value.isReady) {
            pendingStartParagraphIndex = null
            val titlePrefix = pendingSpeakTitleFirst
            pendingSpeakTitleFirst = false
            speakParagraphInternal(targetIndex, chunkIndex = 0, includeTitle = titlePrefix)
        }
    }

    fun pause() {
        pausedByAudioFocus = false
        pauseInternal(releaseAudioFocus = true)
    }

    private fun pauseInternal(releaseAudioFocus: Boolean) {
        speakGeneration++
        tts?.stop()
        if (releaseAudioFocus) abandonAudioFocus()
        if (_state.value.isActive) {
            _state.update { it.copy(isSpeaking = false, isPaused = true) }
        }
    }

    fun resume() {
        val current = _state.value
        if (!current.isActive) return
        val idx = current.activeParagraphIndex
            ?: NovelTtsTextUtils.firstSpeakableIndex(currentParagraphs, 0)
            ?: return
        if (!_state.value.isReady) {
            pendingStartParagraphIndex = idx
            if (tts == null) initializeEngine()
            return
        }
        speakParagraphInternal(
            paragraphIndex = idx,
            chunkIndex = currentChunkIndex.coerceIn(0, (currentChunks.size - 1).coerceAtLeast(0)),
            includeTitle = false
        )
    }

    fun nextParagraph() {
        val cur = _state.value.activeParagraphIndex ?: return
        val next = NovelTtsTextUtils.nextSpeakableIndex(currentParagraphs, cur)
        if (next != null) {
            startFromParagraph(next, speakTitlePrefix = false)
        }
    }

    fun prevParagraph() {
        val cur = _state.value.activeParagraphIndex ?: return
        val prev = NovelTtsTextUtils.prevSpeakableIndex(currentParagraphs, cur)
        if (prev != null) {
            startFromParagraph(prev, speakTitlePrefix = false)
        } else {
            startFromParagraph(cur, speakTitlePrefix = false)
        }
    }

    fun stop() {
        speakGeneration++
        pendingStartParagraphIndex = null
        pendingSpeakTitleFirst = false
        pausedByAudioFocus = false
        currentChunks = emptyList()
        currentChunkIndex = 0
        tts?.stop()
        abandonAudioFocus()
        _state.update {
            it.copy(
                isActive = false,
                isSpeaking = false,
                isPaused = false,
                activeParagraphIndex = null,
                errorMessage = null
            )
        }
    }

    fun ensureInitialized() {
        if (isDisposed || tts != null || _state.value.isInitializing) return
        triedFallbackDefault = false
        initializeEngine()
    }

    fun openSystemTtsSettings() {
        val candidates = listOf(
            Intent("com.android.settings.TTS_SETTINGS"),
            Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { intent.resolveActivity(appContext.packageManager) }.getOrNull()
            if (resolved != null) {
                runCatching { appContext.startActivity(intent) }
                return
            }
        }
    }

    fun release() {
        isDisposed = true
        speakGeneration++
        abandonAudioFocus()
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun initializeEngine(forceDefaultEngine: Boolean = false) {
        if (isDisposed) return
        _state.update { it.copy(isInitializing = true, errorMessage = null) }

        val targetPackage = if (forceDefaultEngine) null else resolvePreferredTtsPackage()
        var creatingEngine: TextToSpeech? = null
        val listener = TextToSpeech.OnInitListener { status ->
            mainHandler.post {
                if (isDisposed) {
                    runCatching { creatingEngine?.shutdown() }
                    return@post
                }
                if (status != TextToSpeech.SUCCESS) {
                    runCatching { creatingEngine?.shutdown() }
                    if (tts === creatingEngine) tts = null
                    if (targetPackage != null && !triedFallbackDefault) {
                        triedFallbackDefault = true
                        initializeEngine(forceDefaultEngine = true)
                    } else {
                        _state.update {
                            it.copy(
                                isInitializing = false,
                                isReady = false,
                                isActive = false,
                                isSpeaking = false,
                                errorMessage = "Google / device Text-to-Speech engine unavailable. Check TTS settings."
                            )
                        }
                    }
                    return@post
                }

                val engine = creatingEngine ?: tts ?: return@post
                tts = engine
                configureInitializedEngine(engine, targetPackage)
            }
        }

        creatingEngine = try {
            if (targetPackage != null) {
                TextToSpeech(appContext, listener, targetPackage)
            } else {
                TextToSpeech(appContext, listener)
            }
        } catch (_: Exception) {
            if (targetPackage != null && !triedFallbackDefault) {
                triedFallbackDefault = true
                TextToSpeech(appContext, listener)
            } else {
                null
            }
        }

        if (creatingEngine == null) {
            _state.update {
                it.copy(
                    isInitializing = false,
                    isReady = false,
                    isActive = false,
                    errorMessage = "Unable to start built-in speech engine."
                )
            }
            return
        }
        tts = creatingEngine
    }

    private fun configureInitializedEngine(engine: TextToSpeech, requestedPackage: String?) {
        runCatching { engine.setAudioAttributes(speechAudioAttributes) }
        engine.setSpeechRate(speed)
        engine.setPitch(pitch)

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                val id = utteranceId ?: return
                mainHandler.post { handleUtteranceDone(id) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                val id = utteranceId ?: return
                mainHandler.post { handleUtteranceError(id) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                val id = utteranceId ?: return
                mainHandler.post { handleUtteranceError(id) }
            }
        })

        val voices = collectVoices(engine)
        val activeEnginePkg = requestedPackage
            ?: runCatching { engine.defaultEngine }.getOrNull().orEmpty()
        val friendlyEngineLabel = when {
            activeEnginePkg == GOOGLE_TTS_PACKAGE -> "Google Speech Services"
            else -> runCatching {
                engine.engines.firstOrNull { it.name == activeEnginePkg }?.label
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "System Text-to-Speech"
        }

        // Apply saved voice or smart language match (English fallback for mostly-Latin chapters)
        val appliedVoice = preferredVoiceName?.let { applyVoiceByName(engine, it) }
        if (appliedVoice == null) {
            val sample = currentParagraphs.take(5).joinToString(" ")
            val targetLocale = if (NovelTtsTextUtils.isPredominantlyLatin(sample)) {
                pickSupportedLocale(engine, listOf(Locale.getDefault(), Locale.US, Locale.UK, Locale.ENGLISH))
            } else {
                pickSupportedLocale(engine, listOf(Locale.getDefault(), Locale.US, Locale.ENGLISH))
            }
            targetLocale?.let { runCatching { engine.setLanguage(it) } }
        }

        val currentVoiceName = runCatching { engine.voice?.name }.getOrNull() ?: appliedVoice?.name
        _state.update {
            it.copy(
                isInitializing = false,
                isReady = true,
                enginePackage = activeEnginePkg,
                engineLabel = friendlyEngineLabel,
                selectedVoiceName = currentVoiceName,
                availableVoices = voices,
                errorMessage = null
            )
        }

        val pendingIdx = pendingStartParagraphIndex
        val titlePrefix = pendingSpeakTitleFirst
        pendingStartParagraphIndex = null
        pendingSpeakTitleFirst = false
        if (pendingIdx != null && _state.value.isActive) {
            speakParagraphInternal(pendingIdx, chunkIndex = 0, includeTitle = titlePrefix)
        }
    }

    private fun resolvePreferredTtsPackage(): String? {
        val intent = Intent("android.intent.action.TTS_SERVICE")
        val services = runCatching {
            appContext.packageManager.queryIntentServices(intent, 0)
        }.getOrNull().orEmpty()
        val hasGoogle = services.any { it.serviceInfo?.packageName == GOOGLE_TTS_PACKAGE }
        return if (hasGoogle) GOOGLE_TTS_PACKAGE else null
    }

    private fun pickSupportedLocale(engine: TextToSpeech, candidates: List<Locale>): Locale? {
        for (loc in candidates) {
            if (loc.language.equals("en", ignoreCase = true) ||
                !NovelTtsTextUtils.isPredominantlyLatin(currentParagraphs.take(3).joinToString(" "))
            ) {
                val res = runCatching { engine.isLanguageAvailable(loc) }.getOrNull() ?: continue
                if (res >= TextToSpeech.LANG_AVAILABLE) return loc
            }
        }
        for (loc in candidates) {
            val res = runCatching { engine.isLanguageAvailable(loc) }.getOrNull() ?: continue
            if (res >= TextToSpeech.LANG_AVAILABLE) return loc
        }
        return null
    }

    private fun applyVoiceByName(engine: TextToSpeech, voiceName: String): Voice? {
        val target = runCatching {
            engine.voices?.firstOrNull { it.name == voiceName }
        }.getOrNull() ?: return null
        val code = runCatching { engine.setVoice(target) }.getOrDefault(TextToSpeech.ERROR)
        if (code == TextToSpeech.SUCCESS) {
            _state.update { it.copy(selectedVoiceName = target.name) }
            return target
        }
        return null
    }

    private fun collectVoices(engine: TextToSpeech): List<NovelTtsVoiceOption> {
        val raw = runCatching { engine.voices?.toList().orEmpty() }.getOrNull().orEmpty()
        val usable = raw.filter { voice ->
            val missingData = runCatching {
                voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true
            }.getOrDefault(false)
            !missingData
        }
        val sorted = usable.sortedWith(
            compareBy<Voice>(
                { !it.locale.language.equals("en", ignoreCase = true) },
                { it.isNetworkConnectionRequired },
                { it.locale.displayName },
                { it.name }
            )
        )
        return sorted.take(40).mapIndexed { _, v ->
            val shortTag = v.name.substringAfterLast('-').take(10)
            val locality = if (v.isNetworkConnectionRequired) "Online" else "Offline"
            val langDisplay = v.locale.getDisplayName(Locale.getDefault())
                .ifBlank { v.locale.toLanguageTag() }
            NovelTtsVoiceOption(
                name = v.name,
                displayName = "$langDisplay • $shortTag ($locality)",
                localeTag = v.locale.toLanguageTag(),
                isOffline = !v.isNetworkConnectionRequired
            )
        }
    }

    private fun speakParagraphInternal(
        paragraphIndex: Int,
        chunkIndex: Int,
        includeTitle: Boolean
    ) {
        val engine = tts ?: return
        val rawParagraph = currentParagraphs.getOrNull(paragraphIndex) ?: return
        val speakText = NovelTtsTextUtils.sanitizeSpeakableText(rawParagraph)
        if (speakText.isEmpty()) {
            val nextIdx = NovelTtsTextUtils.nextSpeakableIndex(currentParagraphs, paragraphIndex)
            if (nextIdx != null) {
                speakParagraphInternal(nextIdx, chunkIndex = 0, includeTitle = includeTitle)
            } else {
                handleChapterComplete()
            }
            return
        }

        val combinedText = if (includeTitle && chunkIndex == 0 && currentChapterTitle.isNotBlank()) {
            val cleanTitle = NovelTtsTextUtils.sanitizeSpeakableText(currentChapterTitle)
            if (cleanTitle.isNotEmpty() && !speakText.startsWith(cleanTitle, ignoreCase = true)) {
                "$cleanTitle. $speakText"
            } else {
                speakText
            }
        } else {
            speakText
        }

        val maxLen = runCatching {
            (TextToSpeech.getMaxSpeechInputLength() - 250).coerceIn(500, 3400)
        }.getOrDefault(3000)
        val chunks = NovelTtsTextUtils.splitForTtsUtterance(combinedText, maxLen)
        if (chunks.isEmpty()) {
            val nextIdx = NovelTtsTextUtils.nextSpeakableIndex(currentParagraphs, paragraphIndex)
            if (nextIdx != null) speakParagraphInternal(nextIdx, 0, false) else handleChapterComplete()
            return
        }

        val safeChunkIdx = chunkIndex.coerceIn(0, chunks.lastIndex)
        currentChunks = chunks
        currentChunkIndex = safeChunkIdx

        requestAudioFocus()
        val gen = ++speakGeneration
        enqueueChunk(engine, gen, paragraphIndex, safeChunkIdx, chunks)
    }

    private fun enqueueChunk(
        engine: TextToSpeech,
        generation: Long,
        paragraphIndex: Int,
        chunkIndex: Int,
        chunks: List<String>
    ) {
        val utteranceId = "${UTTERANCE_PREFIX}${generation}_${paragraphIndex}_${chunkIndex}_${chunks.size}"
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val result = engine.speak(chunks[chunkIndex], TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result == TextToSpeech.SUCCESS) {
            _state.update {
                it.copy(
                    isActive = true,
                    isSpeaking = true,
                    isPaused = false,
                    activeParagraphIndex = paragraphIndex,
                    errorMessage = null
                )
            }
        } else {
            _state.update {
                it.copy(
                    isSpeaking = false,
                    isPaused = true,
                    errorMessage = "Speech synthesis failed to start. Try selecting another voice."
                )
            }
        }
    }

    private fun handleUtteranceDone(utteranceId: String) {
        if (!utteranceId.startsWith(UTTERANCE_PREFIX)) return
        val parts = utteranceId.removePrefix(UTTERANCE_PREFIX).split('_')
        if (parts.size != 4) return
        val gen = parts[0].toLongOrNull() ?: return
        if (gen != speakGeneration || !_state.value.isActive || _state.value.isPaused) return

        val paraIdx = parts[1].toIntOrNull() ?: return
        val chunkIdx = parts[2].toIntOrNull() ?: return
        val totalChunks = parts[3].toIntOrNull() ?: return

        val engine = tts ?: return
        if (chunkIdx + 1 < totalChunks && chunkIdx + 1 < currentChunks.size) {
            currentChunkIndex = chunkIdx + 1
            enqueueChunk(engine, gen, paraIdx, currentChunkIndex, currentChunks)
            return
        }

        val nextIdx = NovelTtsTextUtils.nextSpeakableIndex(currentParagraphs, paraIdx)
        if (nextIdx != null) {
            speakParagraphInternal(nextIdx, chunkIndex = 0, includeTitle = false)
        } else {
            handleChapterComplete()
        }
    }

    private fun handleUtteranceError(utteranceId: String) {
        if (!utteranceId.startsWith(UTTERANCE_PREFIX)) return
        val parts = utteranceId.removePrefix(UTTERANCE_PREFIX).split('_')
        val gen = parts.firstOrNull()?.toLongOrNull() ?: return
        if (gen != speakGeneration) return
        _state.update {
            it.copy(
                isSpeaking = false,
                isPaused = true,
                errorMessage = "TTS playback error. Voice data may be missing or offline."
            )
        }
    }

    private fun handleChapterComplete() {
        currentChunks = emptyList()
        currentChunkIndex = 0
        val nextSlug = currentNextChapterSlug
        if (autoNextChapter && !nextSlug.isNullOrBlank()) {
            // Keep isActive = true so bindChapter automatically starts reading the newly loaded chapter
            _state.update {
                it.copy(
                    isSpeaking = false,
                    isPaused = false,
                    activeParagraphIndex = null
                )
            }
            onAutoAdvanceChapter(nextSlug)
        } else {
            abandonAudioFocus()
            _state.update {
                it.copy(
                    isActive = false,
                    isSpeaking = false,
                    isPaused = false,
                    activeParagraphIndex = null
                )
            }
        }
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        if (audioFocusRequest == null) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(speechAudioAttributes)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener(audioFocusListener)
                .build()
        }
        audioFocusRequest?.let { runCatching { am.requestAudioFocus(it) } }
    }

    private fun abandonAudioFocus() {
        val am = audioManager ?: return
        audioFocusRequest?.let { runCatching { am.abandonAudioFocusRequest(it) } }
    }
}
