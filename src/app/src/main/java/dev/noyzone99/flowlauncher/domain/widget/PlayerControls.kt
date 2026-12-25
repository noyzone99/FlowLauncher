package dev.noyzone99.flowlauncher.domain.widget

/**
 * Buttons that fit beside play. The transport comes first, then the ones of the app: half on each
 * side, so that play stays in the middle. [below] are the ones left for a second row.
 */
data class PlayerControls(val previous: Boolean, val next: Boolean, val before: Int, val after: Int, val below: Int) {
    companion object {
        fun fit(width: Float, play: Float, button: Float, previous: Boolean, next: Boolean, extras: Int, secondRow: Boolean): PlayerControls {
            var room = ((width - play) / button).toInt().coerceAtLeast(0)
            val showNext = next && room > 0
            if (showNext) room--
            val showPrevious = previous && room > 0
            if (showPrevious) room--
            val inline = if (extras <= room || !secondRow) minOf(extras, room) else 0
            return PlayerControls(
                previous = showPrevious,
                next = showNext,
                before = (inline + 1) / 2,
                after = inline / 2,
                below = if (inline == 0 && secondRow) minOf(extras, (width / button).toInt()) else 0,
            )
        }
    }
}
