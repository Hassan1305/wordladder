package app.wordladder.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import app.wordladder.data.Cues
import app.wordladder.data.LadderData
import java.io.File

/**
 * Picture and voice library shared with the web app (web/public/library), bundled as
 * assets. Pictures were made once with Nano Banana and voices with Gemini TTS through
 * Firebase AI Logic, so they work offline and without any cloud quota.
 */
object Library {
    private lateinit var app: Context
    private var available: Set<String> = emptySet()
    private val cache = LruCache<String, Bitmap>(40)

    /** Hand-written hints for every library word (library/ladders.json): no AI call needed. */
    private class Entry(val rooms: Set<String>, val kinds: Set<String>, val ladder: LadderData)
    private var entries: Map<String, Entry> = emptyMap()

    fun init(context: Context) {
        app = context.applicationContext
        available = runCatching {
            Json.decodeFromString<List<String>>(app.assets.open("library/index.json").bufferedReader().readText()).toSet()
        }.getOrDefault(emptySet())
        entries = runCatching {
            (Json.parseToJsonElement(readAssetText("library/ladders.json")) as JsonObject)
                .filterKeys { !it.startsWith("_") }
                .mapValues { (slug, v) ->
                    val a = (v as JsonArray).map { it.jsonPrimitive.content }
                    val word = slug.replace('-', ' ')
                    Entry(
                        a[0].split('|').toSet(), a[1].split('|').toSet(),
                        LadderData(
                            word = word,
                            cues = Cues(use = a[2], category = a[3], firstSound = "It starts with '${a[4]}'."),
                            syllables = maxOf(1, Regex("[aeiouy]+").findAll(word).count() - if (word.endsWith("e")) 1 else 0),
                            sentence = a[5], sentenceAlt = a[6],
                        ),
                    )
                }
        }.getOrDefault(emptyMap())
    }

    private fun resolve(word: String): String? {
        val raw = slug(word)
        val s = ALIASES[raw] ?: raw
        return listOf(s, s.removeSuffix("s"), "${s}s").firstOrNull { it in available }
    }

    /** Built-in hints for a word, if it is in the library. */
    fun ladder(word: String): LadderData? = resolve(word)?.let { entries[it]?.ladder }

    /**
     * Library words for a "Describe it" room and kind. People and places fit any room.
     * If nothing matches that room, every word of that kind.
     */
    fun wordsFor(room: String, kind: String): List<String> {
        val ofKind = entries.filterValues { kind in it.kinds }
        val inRoom = ofKind.filterValues { "*" in it.rooms || room in it.rooms }
        return (inRoom.ifEmpty { ofKind }).keys.toList()
    }

    /** The person's own photo of a word, kept on this phone only (used for practice pictures). */
    private fun photoFile(word: String) = File(app.filesDir, "photos/${slug(word)}.jpg")

    suspend fun savePhoto(word: String, bmp: Bitmap) = withContext(Dispatchers.IO) {
        runCatching {
            val f = photoFile(word).apply { parentFile?.mkdirs() }
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            cache.remove("file:${f.absolutePath}")
        }
    }

    /** "file:" path of the person's own photo, if they took one. */
    fun ownPhotoPath(word: String): String? = photoFile(word).takeIf { it.exists() }?.let { "file:${it.absolutePath}" }

    fun slug(w: String) = w.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    /** Other common names (often US English) that should show an existing picture. */
    private val ALIASES = mapOf(
        "pants" to "trousers", "jacket" to "coat", "sweater" to "jumper", "pullover" to "jumper",
        "flashlight" to "torch", "trash-can" to "bin", "garbage" to "bin", "can-opener" to "tin-opener", "cookie" to "biscuit",
        "couch" to "sofa", "tv" to "television", "cellphone" to "phone", "mobile" to "phone", "spectacles" to "glasses",
        "purse" to "wallet", "refrigerator" to "fridge", "bathtub" to "bath", "sneakers" to "shoes", "trainers" to "shoes",
        "mailman" to "postman", "drugstore" to "pharmacy", "chemist" to "pharmacy", "store" to "shop", "bike" to "bicycle",
        "pot" to "saucepan", "pills" to "medicine", "grandson" to "grandchild", "granddaughter" to "grandchild",
        "caregiver" to "carer", "mail" to "letter",
    )

    /** Asset path of the library picture for a word, if one exists. */
    fun imagePath(word: String): String? = resolve(word)?.let { "library/$it.jpg" }

    fun voicePath(word: String): String? = "library/${slug(word)}.wav".takeIf { exists(it) }

    fun tilePath(label: String) = "library/tile-${slug(label)}.jpg"

    fun exists(path: String) = runCatching { app.assets.open(path).close() }.isSuccess

    /** Load a bundled picture ("library/x.jpg", "/demo/x.jpg") or a data: URL, downscaled. */
    suspend fun bitmap(path: String, maxSide: Int = 720): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(path)?.let { return@withContext it }
        val bytes = runCatching {
            if (path.startsWith("data:")) Base64.decode(path.substringAfter(","), Base64.DEFAULT)
            else if (path.startsWith("file:")) File(path.removePrefix("file:")).readBytes()
            else app.assets.open(path.removePrefix("/")).use { it.readBytes() }
        }.getOrNull() ?: return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.also { if (!path.startsWith("data:")) cache.put(path, it) }
    }

    fun readAssetText(path: String) = app.assets.open(path).bufferedReader().use { it.readText() }
}
