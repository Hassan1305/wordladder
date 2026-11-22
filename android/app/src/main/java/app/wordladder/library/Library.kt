package app.wordladder.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Picture and voice library shared with the web app (web/public/library), bundled as
 * assets. Pictures were made once with Nano Banana and voices with Gemini TTS through
 * Firebase AI Logic, so they work offline and without any cloud quota.
 */
object Library {
    private lateinit var app: Context
    private var available: Set<String> = emptySet()
    private val cache = LruCache<String, Bitmap>(40)

    fun init(context: Context) {
        app = context.applicationContext
        available = runCatching {
            Json.decodeFromString<List<String>>(app.assets.open("library/index.json").bufferedReader().readText()).toSet()
        }.getOrDefault(emptySet())
    }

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
    fun imagePath(word: String): String? {
        val raw = slug(word)
        val s = ALIASES[raw] ?: raw
        if (s in available) return "library/$s.jpg"
        // Simple plural/singular match: "spoons" -> "spoon", "key" -> "keys".
        for (alt in listOf(s.removeSuffix("s"), "${s}s")) if (alt in available) return "library/$alt.jpg"
        return null
    }

    fun voicePath(word: String): String? = "library/${slug(word)}.wav".takeIf { exists(it) }

    fun tilePath(label: String) = "library/tile-${slug(label)}.jpg"

    fun exists(path: String) = runCatching { app.assets.open(path).close() }.isSuccess

    /** Load a bundled picture ("library/x.jpg", "/demo/x.jpg") or a data: URL, downscaled. */
    suspend fun bitmap(path: String, maxSide: Int = 720): Bitmap? = withContext(Dispatchers.IO) {
        cache.get(path)?.let { return@withContext it }
        val bytes = runCatching {
            if (path.startsWith("data:")) Base64.decode(path.substringAfter(","), Base64.DEFAULT)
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
