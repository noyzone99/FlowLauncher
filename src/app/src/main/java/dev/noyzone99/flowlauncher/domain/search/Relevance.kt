package dev.noyzone99.flowlauncher.domain.search

/** How well a name answers a search, from the best to the weakest. */
enum class Relevance {
    Exact, Start, WordStart, Inside;

    companion object {
        /** Null without a match. Both texts are already normalized and [query] is not empty. */
        fun of(text: String, query: String): Relevance? {
            val first = text.indexOf(query)
            return when {
                first < 0 -> null
                text == query -> Exact
                first == 0 -> Start
                generateSequence(first) { text.indexOf(query, it + 1) }
                    .takeWhile { it >= 0 }
                    .any { !text[it - 1].isLetterOrDigit() } -> WordStart
                else -> Inside
            }
        }
    }
}
