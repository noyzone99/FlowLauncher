package dev.noyzone99.flowlauncher.domain.widget

/** Time to an event in the units worth reading: days and hours, hours and minutes, or minutes. */
data class TimeLeft(val days: Int, val hours: Int, val minutes: Int) {
    companion object {
        private const val MINUTE = 60_000L

        /** Rounded up to the minute, so an event a few seconds away is not shown as past. */
        fun of(millis: Long): TimeLeft {
            val minutes = ((millis.coerceAtLeast(0) + MINUTE - 1) / MINUTE).toInt()
            val days = minutes / (24 * 60)
            val hours = minutes / 60 % 24
            return TimeLeft(days, hours, if (days > 0) 0 else minutes % 60)
        }

        /** Clock of a timer or of a track: 4:05, 1:02:09. */
        fun digits(millis: Long): String {
            val seconds = millis.coerceAtLeast(0) / 1000
            val tail = "%02d".format(seconds % 60)
            val hours = seconds / 3600
            return if (hours > 0) "$hours:${"%02d".format(seconds / 60 % 60)}:$tail" else "${seconds / 60}:$tail"
        }
    }
}
