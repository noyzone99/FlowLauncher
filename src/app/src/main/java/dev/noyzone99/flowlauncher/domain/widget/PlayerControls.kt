package dev.noyzone99.flowlauncher.domain.widget

/** Places beside the transport. Each one always holds the same kind of button, from the left to the right. */
enum class PlayerSlot {
    Shuffle, Favorite, Other, Repeat;

    companion object {
        private val WORDS = Regex("""[^\p{L}]+|(?<=\p{Ll})(?=\p{Lu})""")
        private val SHUFFLE = listOf("shuffle", "casual", "random")
        private val REPEAT = listOf("repeat", "loop", "ripet")
        private val FAVORITE = listOf("favorite", "favourite", "love", "heart", "preferit", "bookmark", "collection", "library", "raccolta", "libreria")
        private val FAVORITE_WORDS = setOf("like", "liked", "unlike", "likes", "piace", "star", "starred", "thumb", "thumbs", "check")
        private val OPPOSITE = setOf("dislike", "disliked", "down", "non", "queue", "coda")

        /** Kind of a button defined by an app, from its identifier, its label and the name of its icon. */
        fun of(vararg texts: String): PlayerSlot {
            val words = texts.flatMap { it.split(WORDS) }.map { it.lowercase() }
            fun starts(prefixes: List<String>) = words.any { word -> prefixes.any(word::startsWith) }
            return when {
                starts(SHUFFLE) -> Shuffle
                starts(REPEAT) -> Repeat
                words.any { it in OPPOSITE } -> Other
                starts(FAVORITE) || words.any { it in FAVORITE_WORDS } || texts.any { it.equals("ADD_TO", ignoreCase = true) } -> Favorite
                else -> Other
            }
        }
    }
}

/**
 * Buttons that fit around play. It depends only on the width, never on what the app offers in that
 * moment: a button that is not available stays in its place, disabled.
 */
data class PlayerControls(val previous: Boolean, val next: Boolean, val before: List<PlayerSlot>, val after: List<PlayerSlot>) {
    companion object {
        fun fit(width: Float, play: Float, button: Float, extras: Boolean = true): PlayerControls {
            val room = ((width - play) / button).toInt().coerceAtLeast(0)
            // As many on each side, so that play stays in the middle.
            return when {
                extras && room >= 6 -> PlayerControls(true, true, listOf(PlayerSlot.Shuffle, PlayerSlot.Favorite), listOf(PlayerSlot.Other, PlayerSlot.Repeat))
                extras && room >= 4 -> PlayerControls(true, true, listOf(PlayerSlot.Shuffle), listOf(PlayerSlot.Repeat))
                else -> PlayerControls(room >= 2, room >= 1, emptyList(), emptyList())
            }
        }
    }
}
