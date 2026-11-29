package app.wordladder.data

import kotlinx.serialization.Serializable

enum class CueKind(val key: String) {
    USE("use"), CATEGORY("category"), FIRST_SOUND("firstSound");

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

enum class Role(val key: String) {
    SURVIVOR("survivor"), FAMILY("family"), DEMO("demo");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: SURVIVOR
    }
}

data class Prefs(
    val cueOrder: List<CueKind> = listOf(CueKind.USE, CueKind.CATEGORY, CueKind.FIRST_SOUND),
    val leftHanded: Boolean = true,
    val cloudPhotoOptIn: Boolean = false,
    val showSourceBadge: Boolean = true,
    /** Read each hint and the found word aloud automatically. Tapped sentences always play. */
    val speakHints: Boolean = true,
    /** Show the word straight away in the camera and Describe-it ladders. Practice ignores this. */
    val skipHints: Boolean = false,
) {
    fun toMap() = mapOf(
        "cueOrder" to cueOrder.map { it.key },
        "leftHanded" to leftHanded,
        "cloudPhotoOptIn" to cloudPhotoOptIn,
        "showSourceBadge" to showSourceBadge,
        "speakHints" to speakHints,
        "skipHints" to skipHints,
    )

    companion object {
        /** Older profiles miss newer prefs; fill them from the defaults. */
        fun from(m: Map<*, *>?): Prefs {
            val d = Prefs()
            if (m == null) return d
            return Prefs(
                cueOrder = (m["cueOrder"] as? List<*>)?.mapNotNull { CueKind.of(it as? String ?: "") }
                    ?.takeIf { it.size == 3 } ?: d.cueOrder,
                leftHanded = m["leftHanded"] as? Boolean ?: d.leftHanded,
                cloudPhotoOptIn = m["cloudPhotoOptIn"] as? Boolean ?: d.cloudPhotoOptIn,
                showSourceBadge = m["showSourceBadge"] as? Boolean ?: d.showSourceBadge,
                speakHints = m["speakHints"] as? Boolean ?: d.speakHints,
                skipHints = m["skipHints"] as? Boolean ?: d.skipHints,
            )
        }
    }
}

data class Profile(
    val uid: String,
    val role: Role,
    val displayName: String, // pseudonym only, never a real name
    val circleId: String,
    val prefs: Prefs,
) {
    val actsAsSurvivor get() = role != Role.FAMILY
}

@Serializable
data class Cues(val use: String = "", val category: String = "", val firstSound: String = "") {
    operator fun get(k: CueKind) = when (k) {
        CueKind.USE -> use
        CueKind.CATEGORY -> category
        CueKind.FIRST_SOUND -> firstSound
    }
}

@Serializable
data class LadderData(
    val word: String,
    val cues: Cues,
    val syllables: Int = 1,
    val sentence: String = "",
    val sentenceAlt: String = "",
    /** Label for the first hint when it isn't "what it's for" (e.g. a family's own hint). */
    val useLabel: String = "",
    /** Label for the second hint when it isn't "what kind of thing". */
    val categoryLabel: String = "",
) {
    fun toMap() = mapOf(
        "word" to word,
        "cues" to mapOf("use" to cues.use, "category" to cues.category, "firstSound" to cues.firstSound),
        "syllables" to syllables,
        "sentence" to sentence,
        "sentenceAlt" to sentenceAlt,
        "useLabel" to useLabel,
        "categoryLabel" to categoryLabel,
    )

    companion object {
        fun from(m: Map<*, *>): LadderData {
            val c = m["cues"] as? Map<*, *> ?: emptyMap<String, String>()
            return LadderData(
                word = m["word"] as? String ?: "",
                cues = Cues(c["use"] as? String ?: "", c["category"] as? String ?: "", c["firstSound"] as? String ?: ""),
                syllables = (m["syllables"] as? Number)?.toInt() ?: 1,
                sentence = m["sentence"] as? String ?: "",
                sentenceAlt = m["sentenceAlt"] as? String ?: "",
                useLabel = m["useLabel"] as? String ?: "",
                categoryLabel = m["categoryLabel"] as? String ?: "",
            )
        }
    }
}

@Serializable
data class Candidate(val word: String, val confidence: Double = 0.0)

@Serializable
data class IdentifyResult(val candidates: List<Candidate> = emptyList(), val visual: String = "")

@Serializable
data class DescribeResult(val candidates: List<Candidate> = emptyList())

/** Where an answer came from: on the phone, in the cloud, or the built-in template. */
enum class Source { ON_DEVICE, IN_CLOUD, TEMPLATE;

    val key get() = when (this) { ON_DEVICE -> "on_device"; IN_CLOUD -> "in_cloud"; TEMPLATE -> "template" }
}

data class Sourced<T>(val data: T, val source: Source)

enum class MomentSource(val key: String) { CAMERA("camera"), DESCRIBE("describe"), PRACTICE("practice") }

data class Moment(
    val word: String,
    val category: String? = null,
    val visual: String? = null,
    /** 0..3 = found after that many hints, 4 = word revealed. */
    val cueLevelReached: Int,
    val found: Boolean,
    val source: MomentSource,
    val inferenceSource: String,
)

data class Win(
    val id: String,
    val word: String,
    val firstCueLevel: Int,
    val latestCueLevel: Int,
    val reactions: Map<String, String>,
)

data class StuckWord(val word: String, val visual: String?, val category: String?, val bestCueLevel: Int)

/** imageUrl/audioUrl: "/library/x.jpg" (bundled), "asset:<id>" (saved in Firestore) or null. */
@Serializable
data class DeckCard(val word: String, val ladder: LadderData, val imageUrl: String? = null, val audioUrl: String? = null) {
    fun toMap() = mapOf("word" to word, "ladder" to ladder.toMap(), "imageUrl" to imageUrl, "audioUrl" to audioUrl)

    companion object {
        fun from(m: Map<*, *>) = DeckCard(
            word = m["word"] as? String ?: "",
            ladder = LadderData.from(m["ladder"] as? Map<*, *> ?: emptyMap<String, Any>()),
            imageUrl = m["imageUrl"] as? String,
            audioUrl = m["audioUrl"] as? String,
        )
    }
}

data class Deck(val date: String, val cards: List<DeckCard>)
