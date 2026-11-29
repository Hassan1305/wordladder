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
    /** The family's hints (any number, drafts from the AI that they checked, or their own words). */
    val hints: List<String> = emptyList(),
    /** Who wrote the hints: "family", "on_device" or "in_cloud" (AI drafts the family checked). */
    val hintSource: String = "family",
    /** Small JPEG as a data: URL. */
    val photo: String,
    val addedByName: String,
    /** uid of whoever saved it last (the rules only let that person write it as theirs). */
    val addedBy: String = "",
) {
    /** The ladder for this time: two hints, the ones shown longest ago first (see [HintPick]). */
    fun ladder(circleId: String, rnd: kotlin.random.Random = kotlin.random.Random): LadderData =
        MyWords.ladder(this, HintPick.pick(hints, HintHistory.lastShown(circleId, id, hints), rnd))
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

    private fun firstSound(name: String): String {
        val n = name.trim().lowercase()
        val two = n.take(2)
        return when {
            two in setOf("ch", "sh", "th", "ph") -> if (two == "ph") "f" else two
            else -> n.take(1)
        }
    }

    fun ladder(i: MyItem, picked: List<String>): LadderData {
        val n = i.name.trim()
        val person = i.kind == "person"
        val place = i.kind == "place"
        // Only the family's own hints, then the first sound. With none, the first sound stands alone.
        return LadderData(
            word = n,
            cues = Cues(use = picked.getOrElse(0) { "" }, category = picked.getOrElse(1) { "" }, firstSound = "It starts with '${firstSound(n)}'."),
            syllables = maxOf(1, Regex("[aeiouy]+").findAll(n.lowercase()).count()),
            sentence = when { person -> "Hello, $n."; place -> "$n is a place I know."; else -> "Where is my $n?" },
            sentenceAlt = when { person -> "I'd like to see $n."; place -> "I'd like to go to $n."; else -> "I need the $n." },
            useLabel = "Hint",
            categoryLabel = if (picked.size > 1) "Another hint" else "",
        )
    }

    /** True if the family's own hint gives the name away. */
    fun hintLeaks(name: String, hint: String) =
        hint.isNotBlank() && app.wordladder.ai.Validate.cueLeaksWord(hint, name, firstSound = false)
}
