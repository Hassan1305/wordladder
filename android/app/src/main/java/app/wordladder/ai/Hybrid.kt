package app.wordladder.ai

import app.wordladder.library.Library
import android.graphics.Bitmap
import android.util.Log
import app.wordladder.Fb
import app.wordladder.data.Candidate
import app.wordladder.data.Cues
import app.wordladder.data.DescribeResult
import app.wordladder.data.IdentifyResult
import app.wordladder.data.LadderData
import app.wordladder.data.Source
import app.wordladder.data.Sourced
import com.google.firebase.Firebase
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json

/**
 * Hybrid (on-device + cloud) inference through Firebase AI Logic.
 * On-device = Gemini Nano through ML Kit's Prompt API (AICore). Cloud = Gemini.
 * Same prompts as the web app. Answers are JSON, parsed leniently because the
 * on-device model has no schema constraint here.
 */
@OptIn(PublicPreviewAPI::class)
object Hybrid {
    private const val TAG = "Hybrid"
    private const val AI_TIMEOUT_MS = 30_000L
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    private fun model(mode: InferenceMode, maxTokens: Int = 256): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = Fb.rc.str("cloud_text_model"),
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                temperature = 0.4f
            },
            onDeviceConfig = OnDeviceConfig(mode = mode, maxOutputTokens = maxTokens, temperature = 0.2f),
        )

    private fun InferenceSource?.toSource() = if (this == InferenceSource.ON_DEVICE) Source.ON_DEVICE else Source.IN_CLOUD

    private inline fun <reified T> parse(text: String?): T? {
        if (text == null) return null
        return runCatching { json.decodeFromString<T>(text) }.getOrNull()
            ?: Regex("\\{[\\s\\S]*\\}").find(text)?.value?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }
    }

    // ---- On-device model status, shared by Onboarding, Scan, Home and Settings ------

    private const val CHECK_TIMEOUT_MS = 20_000L
    private const val WATCH_EVERY_MS = 15_000L

    /** Outlives screens and onboarding steps, so a download keeps going while the person moves on. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var watchJob: Job? = null

    private val _model = MutableStateFlow<ModelState>(ModelState.Checking)

    /** Where the on-device model stands. Collect it with collectAsState() in the UI. */
    val model: StateFlow<ModelState> = _model.asStateFlow()

    /**
     * Whether this phone can run the on-device model right now. The SDK's own check can
     * take minutes on phones without AICore, so every request picks its mode from this
     * answer instead of making the person wait on each one.
     */
    @Volatile var onDeviceReady: Boolean = false
        private set

    private fun publish(s: ModelState) {
        _model.value = s
        onDeviceReady = s == ModelState.Available
    }

    private fun downloadRunning() = synchronized(lock) { downloadJob?.isActive == true }

    /** Start-up check (20 s timeout; no answer means "can't run it" until a later check says otherwise). */
    suspend fun checkDevice() {
        val t0 = System.currentTimeMillis()
        startCheck().join()
        Log.i(TAG, "on-device model: ${_model.value} (${System.currentTimeMillis() - t0} ms)")
    }

    /** Check again, e.g. when the app comes back to the foreground. Cheap to call often. */
    fun recheck() { startCheck() }

    private fun startCheck(): Job = synchronized(lock) {
        checkJob?.takeIf { it.isActive }?.let { return it }
        downloadJob?.takeIf { it.isActive }?.let { return it }
        appScope.launch {
            val fresh = withTimeoutOrNull(CHECK_TIMEOUT_MS) { status() }
                ?: if (_model.value == ModelState.Checking) ModelState.Unavailable else null
            if (fresh != null && !downloadRunning()) {
                publish(ModelState.merge(_model.value, fresh))
                if (_model.value is ModelState.Downloading) watchSystemDownload()
            }
        }.also { checkJob = it }
    }

    private suspend fun status(): ModelState = runCatching {
        ModelState.from(model(InferenceMode.PREFER_ON_DEVICE).onDeviceExtension?.checkStatus())
    }.getOrElse { Log.w(TAG, "checkStatus", it); ModelState.Unavailable }

    /** The phone is already downloading the model on its own: look again now and then until it's done. */
    private fun watchSystemDownload() { synchronized(lock) {
        if (watchJob?.isActive == true) return
        watchJob = appScope.launch {
            while (true) {
                delay(WATCH_EVERY_MS)
                if (downloadRunning()) return@launch
                val s = withTimeoutOrNull(CHECK_TIMEOUT_MS) { status() } ?: continue
                if (downloadRunning()) return@launch
                if (s is ModelState.Downloading) continue
                if (s == ModelState.Available) runCatching { model(InferenceMode.PREFER_ON_DEVICE).onDeviceExtension?.warmUp() }
                publish(ModelState.merge(_model.value, s))
                return@launch
            }
        }
    } }

    /**
     * Download the on-device model in the background. Safe to call more than once: a
     * running download is left alone. Progress and the result arrive through [model].
     */
    fun startDownload() { synchronized(lock) {
        if (downloadJob?.isActive == true) return
        val cur = _model.value
        if (cur == ModelState.Available || cur == ModelState.Unavailable || cur == ModelState.Checking) return
        watchJob?.cancel()
        publish(ModelState.Downloading())
        downloadJob = appScope.launch { publish(runDownload()) }
    } }

    private suspend fun runDownload(): ModelState {
        try {
            val ext = model(InferenceMode.PREFER_ON_DEVICE).onDeviceExtension ?: return ModelState.Failed()
            var total = 0L
            var ok = false
            if (status() == ModelState.Available) ok = true
            else ext.download().collect { s ->
                when (s) {
                    is DownloadStatus.DownloadStarted -> { total = s.bytesToDownload; publish(ModelState.downloading(0, total)) }
                    is DownloadStatus.DownloadInProgress -> publish(ModelState.downloading(s.totalBytesDownloaded, total))
                    is DownloadStatus.DownloadCompleted -> ok = true
                    is DownloadStatus.DownloadFailed -> Log.w(TAG, "download failed", s.exception)
                    else -> {}
                }
            }
            // Look again afterwards: the flow can end without a final word.
            val after = withTimeoutOrNull(CHECK_TIMEOUT_MS) { status() }
            if (!ok && after != ModelState.Available) return ModelState.Failed()
            runCatching { ext.warmUp() }
            return ModelState.Available
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "download", e)
            return ModelState.Failed()
        }
    }

    /** Text requests: on the phone when it can, otherwise straight to the cloud. */
    fun textMode() = if (onDeviceReady) InferenceMode.PREFER_ON_DEVICE else InferenceMode.ONLY_IN_CLOUD

    // ---- Step 1: photo -> candidate words ------------------------------------------

    private const val IDENTIFY_PROMPT = """You help a person with aphasia find the name of an everyday object.
Look at the photo and name the single main object a person would want to say.
Return up to 3 candidate everyday English nouns (most likely first) with a confidence from 0 to 1,
and "visual": a short plain description of how this particular object looks (colour, material, shape), max 12 words.
Use simple common words (e.g. "kettle", not "electric water boiler").
Answer with JSON only, like: {"candidates":[{"word":"kettle","confidence":0.9}],"visual":"silver electric kettle with a black handle"}"""

    /** One Bitmap + text in a single turn: runs on the phone when the model is there. */
    suspend fun identifyObject(photo: Bitmap, mode: InferenceMode): Sourced<IdentifyResult> {
        val m = model(mode)
        repeat(2) {
            val res = withTimeout(AI_TIMEOUT_MS) { m.generateContent(content { image(photo); text(IDENTIFY_PROMPT) }) }
            val data = parse<IdentifyResult>(res.text)
            val cands = data?.candidates.orEmpty().filter { it.word.isNotBlank() }
            if (cands.isNotEmpty()) {
                return Sourced(data!!.copy(candidates = cands.sortedByDescending { it.confidence }.take(3)), res.inferenceSource.toSource())
            }
        }
        throw IllegalStateException("Could not read the photo")
    }

    // ---- Step 2: word -> cue ladder ------------------------------------------------

    private fun ladderPrompt(word: String) = """You write gentle word-finding cues for a person with aphasia.
Target word: "$word".
Rules:
- "use": one short sentence about what you do with it, max 8 words.
- "category": one short sentence naming what kind of thing it is, max 6 words.
- "firstSound": exactly "It starts with '<first sound>'." (a letter or sound, never more).
- NEVER include the target word or any part of it in "use" or "category".
- "sentence" and "sentenceAlt": short everyday sentences that use the word, max 8 words.
- Plain, warm, adult language. Full sentences. No lists, no quizzing, no praise.
Answer with JSON only. Example for "kettle":
{"word":"kettle","cues":{"use":"You boil water in it for tea.","category":"It is a kitchen thing.","firstSound":"It starts with 'k'."},"syllables":2,"sentence":"Can you put the kettle on?","sentenceAlt":"I need the kettle."}"""

    /** Small models sometimes return just "s"; make the first-sound cue a full sentence. */
    private fun tidy(l: LadderData, word: String): LadderData {
        val fs = l.cues.firstSound.trim()
        val firstSound = if (fs.length <= 3) "It starts with '${(fs.ifEmpty { word.take(1) }).replace(Regex("['\".]"), "")}'." else fs
        return l.copy(word = word, cues = l.cues.copy(firstSound = firstSound))
    }

    /** Text only, so it runs on-device whenever the model is there; falls back to a template. */
    suspend fun buildLadder(word: String, mode: InferenceMode = textMode()): Sourced<LadderData> {
        // Everyday words have hand-written hints in the app: no model, no quota, works offline.
        Library.ladder(word)?.let { return Sourced(it, Source.TEMPLATE) }
        try {
            val m = model(mode)
            repeat(2) {
                val res = withTimeout(AI_TIMEOUT_MS) { m.generateContent(ladderPrompt(word)) }
                val data = parse<LadderData>(res.text)
                if (data != null && data.cues.use.isNotBlank() && !Validate.ladderLeaks(data.copy(word = word))) {
                    return Sourced(tidy(data, word), res.inferenceSource.toSource())
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "ladder model failed, using template", e)
        }
        return Sourced(Validate.templateLadder(word), Source.TEMPLATE)
    }

    // ---- "My words": draft hints for the family to edit ---------------------------

    @kotlinx.serialization.Serializable
    data class ItemHints(val hint1: String = "", val hint2: String = "")

    private fun itemHintsPrompt(name: String, kind: String, room: String, withPhoto: Boolean) = buildString {
        append("You help a family write gentle word-finding hints for a person with aphasia.\n")
        append("The word to find is \"$name\". It is a ${if (kind == "person") "person they know" else kind}")
        if (room.isNotBlank()) append(", kept in the $room")
        append(".\n")
        if (withPhoto) append("The photo shows it. Use what you can see in the photo.\n")
        append("Write two different hints, each one short sentence, max 10 words:\n")
        if (kind == "person") {
            append("- \"hint1\": what this person looks like in the photo (hair, glasses, smile, clothes).\n")
            append("- \"hint2\": another thing you can see about them, or what they are doing.\n")
            append("Never guess their relationship, age or feelings. Do not say he or she unless the photo makes it clear.\n")
        } else if (kind == "place") {
            append("- \"hint1\": what you do there, or why you go there.\n")
            append("- \"hint2\": what it looks like${if (withPhoto) " in the photo" else ""}.\n")
        } else {
            append("- \"hint1\": what you do with it, or what it is for.\n")
            append("- \"hint2\": what it looks like${if (withPhoto) " in the photo (colour, shape, material)" else ""}.\n")
        }
        append("NEVER include the word \"$name\" or any part of it. Plain, warm, adult language. No questions.\n")
        append("Answer with JSON only, like: {\"hint1\":\"You boil water in it for tea.\",\"hint2\":\"It is silver with a black handle.\"}")
    }

    @kotlinx.serialization.Serializable
    data class MoreHints(val hints: List<String> = emptyList())

    private fun moreHintsPrompt(name: String, kind: String, room: String, withPhoto: Boolean, existing: List<String>) = buildString {
        append("You help a family write gentle word-finding hints for a person with aphasia.\n")
        append("The word to find is \"$name\". It is a ${if (kind == "person") "person they know" else kind}")
        if (room.isNotBlank()) append(", kept in the $room")
        append(".\n")
        if (withPhoto) append("The photo shows it. Use what you can see in the photo.\n")
        append("These hints already exist:\n")
        existing.forEach { append("- ").append(it).append('\n') }
        append("Write 3 NEW hints that say something different from every existing hint. Each is one short sentence, max 10 words.\n")
        if (kind == "person") append("Never guess their relationship, age or feelings. Do not say he or she unless the photo makes it clear.\n")
        append("NEVER include the word \"$name\" or any part of it. Plain, warm, adult language. No questions.\n")
        append("Answer with JSON only, like: {\"hints\":[\"One\",\"Two\",\"Three\"]}")
    }

    /**
     * Three more hints that differ from [existing], same routing and photo rules as [suggestItemHints].
     * Hints that give the name away are dropped; if none are left it tries once more.
     */
    suspend fun suggestMoreHints(name: String, kind: String, room: String, photo: Bitmap?, mode: InferenceMode,
                                 existing: List<String>): Sourced<List<String>> {
        val m = model(mode)
        repeat(2) {
            val prompt = moreHintsPrompt(name.trim(), kind, room, photo != null, existing)
            val res = withTimeout(AI_TIMEOUT_MS) {
                m.generateContent(content { if (photo != null) image(photo); text(prompt) })
            }
            val have = existing.map { it.trim().lowercase() }.toSet()
            val ok = parse<MoreHints>(res.text)?.hints.orEmpty().map { it.trim().take(120) }
                .filter { it.isNotBlank() && it.lowercase() !in have && !Validate.cueLeaksWord(it, name, false) }
                .distinctBy { it.lowercase() }.take(3)
            if (ok.isNotEmpty()) return Sourced(ok, res.inferenceSource.toSource())
        }
        throw IllegalStateException("No usable hints")
    }

    /**
     * Draft two hints for a "My words" photo. With a photo it runs on the phone when it
     * can (the photo only goes to the cloud if the person allowed that); without one,
     * only the name and kind are sent. The family edits the drafts before saving.
     */
    suspend fun suggestItemHints(name: String, kind: String, room: String, photo: Bitmap?, mode: InferenceMode): Sourced<ItemHints> {
        val m = model(mode)
        repeat(2) {
            val prompt = itemHintsPrompt(name.trim(), kind, room, photo != null)
            val res = withTimeout(AI_TIMEOUT_MS) {
                m.generateContent(content { if (photo != null) image(photo); text(prompt) })
            }
            val d = parse<ItemHints>(res.text)
            val ok = d != null && d.hint1.isNotBlank() &&
                !Validate.cueLeaksWord(d.hint1, name, false) && !Validate.cueLeaksWord(d.hint2, name, false)
            if (ok) return Sourced(d!!.copy(hint1 = d.hint1.trim(), hint2 = d.hint2.trim()), res.inferenceSource.toSource())
        }
        throw IllegalStateException("No usable hints")
    }

    // ---- "Describe it" tiles -> candidate words -----------------------------------

    suspend fun describeCandidates(room: String?, kind: String?): Sourced<DescribeResult> {
        val prompt = """A person with aphasia is trying to say the name of a thing.
They told us: room = ${room ?: "unknown"}, type = ${kind ?: "unknown"}.
Suggest the 4 most likely everyday English nouns, most likely first, with confidence 0 to 1.
Answer with JSON only, like: {"candidates":[{"word":"kettle","confidence":0.8}]}"""
        val res = withTimeout(AI_TIMEOUT_MS) { model(textMode()).generateContent(prompt) }
        val data = parse<DescribeResult>(res.text)
        val cands = data?.candidates.orEmpty().filter { it.word.isNotBlank() }.distinctBy { it.word.lowercase() }.take(4)
        if (cands.isEmpty()) throw IllegalStateException("No suggestions")
        return Sourced(DescribeResult(cands), res.inferenceSource.toSource())
    }
}

object Validate {
    private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z\\s]"), " ")

    /** A cue must not give the word away. firstSound is a deliberate partial reveal. */
    fun cueLeaksWord(cue: String, word: String, firstSound: Boolean): Boolean {
        val w = norm(word).trim()
        val text = norm(cue)
        if (w.isEmpty()) return false
        if (Regex("\\b${Regex.escape(w)}").containsMatchIn(text)) return true
        if (firstSound) return false
        // Catch obvious stems: "kettl" in "kettles", "tooth" in "toothbrush".
        val stem = if (w.length > 5) w.take(maxOf(4, w.length - 2)) else return false
        return Regex("\\b${Regex.escape(stem)}").containsMatchIn(text)
    }

    fun ladderLeaks(l: LadderData) =
        cueLeaksWord(l.cues.use, l.word, false) || cueLeaksWord(l.cues.category, l.word, false) ||
            cueLeaksWord(l.cues.firstSound, l.word, true)

    /** Deterministic fallback when the model is unavailable or keeps leaking the word. */
    fun templateLadder(word: String, category: String = "everyday thing") = LadderData(
        word = word,
        cues = Cues(
            use = "Think about what you do with it.",
            category = "It is a $category.",
            firstSound = "It starts with '${word.trim().take(1).lowercase()}'.",
        ),
        syllables = maxOf(1, Regex("[aeiouy]+").findAll(word.lowercase()).count() - if (word.lowercase().endsWith("e")) 1 else 0),
        sentence = "I need the $word.",
        sentenceAlt = "Where is the $word?",
    )
}

