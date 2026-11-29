package app.wordladder.data

import android.content.Context
import kotlin.random.Random

/**
 * Rotation for a family item's hints: each time its ladder is built, the hints shown
 * longest ago come first, so "each time different hints" without any server state.
 */
object HintPick {
    const val MAX_HINTS = 20
    const val MAX_LEN = 120

    /**
     * Pick up to [count] hints, least recently shown first. [lastShown] maps a hint's text to
     * the time it was last displayed (missing = never shown, so it comes first). Ties are
     * broken at random. Blank and repeated hints are ignored; the result never has duplicates.
     */
    fun pick(hints: List<String>, lastShown: Map<String, Long>, rnd: Random, count: Int = 2): List<String> =
        hints.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            .shuffled(rnd)
            .sortedBy { lastShown[it] ?: 0L } // stable: the shuffle decides ties
            .take(count)

    /** What gets saved: trimmed, single line, at most [MAX_LEN] each and [MAX_HINTS] in all, no blanks. */
    fun clean(hints: List<String>): List<String> =
        hints.map { it.replace(Regex("\\s+"), " ").trim().take(MAX_LEN).trim() }.filter { it.isNotEmpty() }.take(MAX_HINTS)

    /** Move the entry at [index] by [delta] places (up is -1); out of range leaves the list as it is. */
    fun <T> move(list: List<T>, index: Int, delta: Int): List<T> {
        val to = index + delta
        if (index !in list.indices || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(index)) }
    }

    /** Hints from a stored document: `hints` if present, else the old `hint` and `hint2`. */
    fun merge(hints: List<*>?, hint: String, hint2: String): List<String> =
        (hints?.filterIsInstance<String>() ?: listOf(hint, hint2)).map { it.trim() }.filter { it.isNotEmpty() }
}

/** What was shown on this phone, and when. Local only; any failure just means "never shown". */
object HintHistory {
    private const val FILE = "hint_history"
    private var ctx: Context? = null

    fun init(context: Context) { ctx = context.applicationContext }

    private fun key(circleId: String, itemId: String, hint: String) = "$circleId|$itemId|${hint.trim().hashCode()}"

    fun lastShown(circleId: String, itemId: String, hints: List<String>): Map<String, Long> = try {
        val sp = ctx?.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (sp == null) emptyMap() else hints.mapNotNull { h -> sp.getLong(key(circleId, itemId, h), 0L).takeIf { it > 0 }?.let { h.trim() to it } }.toMap()
    } catch (_: Exception) { emptyMap() }

    fun markShown(circleId: String, itemId: String, hint: String, now: Long = System.currentTimeMillis()) {
        try { ctx?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.edit()?.putLong(key(circleId, itemId, hint), now)?.apply() }
        catch (_: Exception) { }
    }
}
