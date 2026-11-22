package app.wordladder.data

import app.wordladder.Fb
import app.wordladder.library.Library
import com.google.firebase.Timestamp
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Demo account for judges: a made-up user ("Dad") with two weeks of stuck words,
 * wins with family hearts, and last night's practice deck. Every visitor gets a
 * PRIVATE copy. Deck pictures and voice ship as files, so no cloud generation is needed.
 * Same data as the web demo (web/src/data/demo.ts).
 */
object Demo {
    private class SeedWord(val word: String, val category: String, val visual: String, val history: List<Int>)

    private val WORDS = listOf(
        SeedWord("kettle", "kitchen thing", "silver electric kettle with a black handle", listOf(3, 3, 2, 1)),
        SeedWord("remote", "living room thing", "black TV remote control with grey buttons", listOf(4, 2, 2, 1)),
        SeedWord("glasses", "everyday thing", "reading glasses with round brown frames", listOf(4, 4, 3, 2)),
        SeedWord("keys", "everyday thing", "bunch of brass house keys on a red key ring", listOf(3, 2, 1)),
        SeedWord("toothbrush", "bathroom thing", "blue toothbrush with white bristles", listOf(2, 1)),
        SeedWord("umbrella", "outdoor thing", "navy blue folding umbrella", listOf(4, 3)),
        SeedWord("scissors", "tool", "pair of scissors with orange handles", listOf(4, 4)),
        SeedWord("mug", "kitchen thing", "white mug with a green stripe", listOf(2, 1, 1)),
        SeedWord("wallet", "everyday thing", "brown leather wallet", listOf(3, 3)),
        SeedWord("slippers", "clothing", "pair of grey wool slippers", listOf(3, 2)),
        SeedWord("comb", "bathroom thing", "black plastic comb", listOf(4)),
        SeedWord("spoon", "kitchen thing", "silver teaspoon", listOf(1)),
    )
    private val HEARTED = setOf("kettle", "remote", "keys", "mug")
    private const val DAYS = 14

    /** Spread a word's history across the last two weeks, ending in the last few days. */
    private fun timesFor(n: Int, salt: Int): List<Timestamp> = (0 until n).map { i ->
        val daysAgo = Math.round(((n - i).toDouble() / (n + 1)) * DAYS).toInt() - (salt % 2)
        val t = LocalDateTime.now().minusDays(maxOf(1, daysAgo).toLong())
            .withHour(9 + ((salt * 3 + i * 5) % 11)).withMinute((salt * 7 + i * 13) % 60).withSecond(0)
        val inst = t.atZone(ZoneId.systemDefault()).toInstant()
        Timestamp(inst.epochSecond, 0)
    }

    private suspend fun writeHistory(cid: String) {
        val db = Fb.db
        val circle = db.collection("circles").document(cid)
        val batch = db.batch()
        WORDS.forEachIndexed { salt, w ->
            val times = timesFor(w.history.size, salt)
            w.history.forEachIndexed { i, level ->
                batch.set(circle.collection("moments").document(), mapOf(
                    "word" to w.word, "category" to w.category, "visual" to w.visual,
                    "cueLevelReached" to level, "found" to (level < 4),
                    "source" to if (i % 3 == 0) "describe" else "camera",
                    "inferenceSource" to if (i % 4 == 3) "in_cloud" else "on_device",
                    "platform" to "android", "createdAt" to times[i],
                ))
            }
            val first = w.history.first()
            val last = w.history.last()
            batch.set(circle.collection("words").document(Store.wordId(w.word)), mapOf(
                "word" to w.word, "category" to w.category, "visual" to w.visual,
                "firstCueLevel" to first, "bestCueLevel" to w.history.min(), "timesSeen" to w.history.size,
                "lastAt" to times.last(), "lastStuckAt" to times.last(),
            ))
            if (last < first && last < 4) {
                batch.set(circle.collection("wins").document(Store.wordId(w.word)), mapOf(
                    "word" to w.word, "firstCueLevel" to first, "latestCueLevel" to last, "foundAgainAt" to times.last(),
                    "reactions" to if (w.word in HEARTED) mapOf("sam-demo" to "heart", "priya-demo" to "heart") else emptyMap(),
                ))
            }
        }
        batch.commit().await()
    }

    @Serializable private class DeckFile(val cards: List<DeckCard>)

    suspend fun createAccount(uid: String): Profile {
        val profile = Store.createCircle(uid, "Dad", Role.DEMO)
        writeHistory(profile.circleId)
        val deck = Json { ignoreUnknownKeys = true }.decodeFromString<DeckFile>(Library.readAssetText("demo/deck.json"))
        // Last night's deck, so today's stuck words can still become a new deck.
        Store.saveDeck(profile.circleId, deck.cards, Store.yesterdayKey())
        return profile
    }
}
