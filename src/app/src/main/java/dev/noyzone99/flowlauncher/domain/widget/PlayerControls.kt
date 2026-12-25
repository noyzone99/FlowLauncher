package dev.noyzone99.flowlauncher.domain.widget

/**
 * Buttons that fit in a row around play. The transport comes first, then the ones of the app: half
 * on each side, so that play stays in the middle.
 */
data class PlayerControls(val previous: Boolean, val next: Boolean, val before: Int, val after: Int) {
    companion object {
        fun fit(width: Float, play: Float, button: Float, previous: Boolean, next: Boolean, extras: Int): PlayerControls {
            var room = ((width - play) / button).toInt().coerceAtLeast(0)
            val showNext = next && room > 0
            if (showNext) room--
            val showPrevious = previous && room > 0
            if (showPrevious) room--
            val shown = minOf(extras, room)
            return PlayerControls(showPrevious, showNext, before = (shown + 1) / 2, after = shown / 2)
        }
    }
}
