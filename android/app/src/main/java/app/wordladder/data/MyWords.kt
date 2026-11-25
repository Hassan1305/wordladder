package app.wordladder.data

/**
 * "My words": a photo and name the family adds themselves (their own kettle, "Sarah").
 * Hints are made from what they typed, with no AI: their own hint first, then the kind
 * of thing, then the first sound of the name.
 */
data class MyItem(
    val id: String,
    val name: String,
    val kind: String,
    val room: String,
    val hint: String,
    /** Second hint, usually drafted by the AI from the photo and edited by the family. */
    val hint2: String = "",
    /** Who wrote the hints: "family", "on_device" or "in_cloud" (AI drafts the family checked). */
    val hintSource: String = "family",
    /** Small JPEG as a data: URL. */
    val photo: String,
    val addedByName: String,
) {
    val ladder: LadderData get() = MyWords.ladder(this)
    val source: Source get() = when (hintSource) { "on_device" -> Source.ON_DEVICE; "in_cloud" -> Source.IN_CLOUD; else -> Source.TEMPLATE }
}

object MyWords {
    val KINDS = listOf("person", "thing", "food", "tool", "clothing", "place")
    val ROOMS = listOf("kitchen", "bathroom", "bedroom", "living room", "outside")
    val KIND_LABEL = mapOf(
        "person" to "Person", "thing" to "Thing at home", "food" to "Food or drink",
        "tool" to "Tool", "clothing" to "Clothes", "place" to "Place",
    )

    /** People and places are not in a room. */
    fun hasRoom(kind: String) = kind !in setOf("person", "place")

    private val CATEGORY = mapOf(
        "person" to "It is someone you know.", "thing" to "It is a thing at home.", "food" to "It is food or drink.",
        "tool" to "It is a tool.", "clothing" to "It is something to wear.", "place" to "It is a place you go.",
    )

    private fun firstSound(name: String): String {
        val n = name.trim().lowercase()
        val two = n.take(2)
        return when {
            two in setOf("ch", "sh", "th", "ph") -> if (two == "ph") "f" else two
            else -> n.take(1)
        }
    }

    fun ladder(i: MyItem): LadderData {
        val n = i.name.trim()
        val person = i.kind == "person"
        val place = i.kind == "place"
        val use = i.hint.trim().ifBlank {
            when {
                person -> "Think about who this is."
                place -> "Think about where this is."
                i.room.isNotBlank() -> "You keep it in the ${i.room}."
                else -> "Think about what you do with it."
            }
        }
        return LadderData(
            word = n,
            cues = Cues(
                use = use,
                category = i.hint2.trim().ifBlank { CATEGORY[i.kind] ?: "It is an everyday thing." },
                firstSound = "It starts with '${firstSound(n)}'.",
            ),
            syllables = maxOf(1, Regex("[aeiouy]+").findAll(n.lowercase()).count()),
            sentence = when { person -> "Hello, $n."; place -> "$n is a place I know."; else -> "Where is my $n?" },
            sentenceAlt = when { person -> "I'd like to see $n."; place -> "I'd like to go to $n."; else -> "I need the $n." },
            useLabel = "Hint",
            categoryLabel = if (i.hint2.isNotBlank()) "Another hint" else "",
        )
    }

    /** True if the family's own hint gives the name away. */
    fun hintLeaks(name: String, hint: String) =
        hint.isNotBlank() && app.wordladder.ai.Validate.cueLeaksWord(hint, name, firstSound = false)
}
