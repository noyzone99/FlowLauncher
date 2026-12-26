package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerControls
import dev.noyzone99.flowlauncher.domain.widget.PlayerSlot
import dev.noyzone99.flowlauncher.domain.widget.TimeLeft
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.builtIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetStylesTest {
    private val minute = 60_000L

    @Test
    fun timeLeftUsesTheUnitsWorthReading() {
        assertEquals(TimeLeft(0, 0, 1), TimeLeft.of(5_000))
        assertEquals(TimeLeft(0, 0, 45), TimeLeft.of(45 * minute))
        assertEquals(TimeLeft(0, 8, 3), TimeLeft.of((8 * 60 + 3) * minute))
        assertEquals(TimeLeft(0, 1, 0), TimeLeft.of(59 * minute + 1))
        assertEquals(TimeLeft(2, 3, 0), TimeLeft.of((51 * 60 + 20) * minute))
        assertEquals(TimeLeft(0, 0, 0), TimeLeft.of(-minute))
    }

    @Test
    fun digitsGrowWithTheHours() {
        assertEquals("0:00", TimeLeft.digits(-5))
        assertEquals("4:05", TimeLeft.digits(245_900))
        assertEquals("1:02:09", TimeLeft.digits(3_729_000))
    }

    @Test
    fun playerButtonsHaveFixedPlaces() {
        fun fit(width: Float, extras: Boolean = true) = PlayerControls.fit(width, 56f, 44f, extras)
        assertEquals(PlayerControls(false, false, emptyList(), emptyList()), fit(60f))
        assertEquals(PlayerControls(false, true, emptyList(), emptyList()), fit(100f))
        assertEquals(PlayerControls(true, true, emptyList(), emptyList()), fit(190f))
        assertEquals(PlayerControls(true, true, listOf(PlayerSlot.Shuffle), listOf(PlayerSlot.Repeat)), fit(240f))
        assertEquals(listOf(PlayerSlot.Shuffle, PlayerSlot.Favorite), fit(330f).before)
        assertEquals(listOf(PlayerSlot.Other, PlayerSlot.Repeat), fit(330f).after)
        assertEquals(emptyList<PlayerSlot>(), fit(330f, extras = false).before)
    }

    @Test
    fun actionsOfTheAppsFindTheirPlace() {
        for (id in listOf("TURN_SHUFFLE_ON", "TURN_SHUFFLE_OFF", "toggleShuffle")) assertEquals(PlayerSlot.Shuffle, PlayerSlot.of(id))
        for (id in listOf("TURN_REPEAT_ONE_ON", "TURN_REPEAT_ALL_ON", "TURN_REPEAT_OFF")) assertEquals(PlayerSlot.Repeat, PlayerSlot.of(id))
        for (id in listOf("ADD_TO", "CHECK_FILL", "TOGGLE_LIKE", "thumbs_up", "remove_from_library")) assertEquals(id, PlayerSlot.Favorite, PlayerSlot.of(id))
        for (id in listOf("START_RADIO", "thumbs_down", "dislike", "speed", "EXIT", "add_to_queue")) assertEquals(id, PlayerSlot.Other, PlayerSlot.of(id))
        // The label or the icon are enough when the identifier says nothing.
        assertEquals(PlayerSlot.Repeat, PlayerSlot.of("c1", "Cambia modalità ripetizione", "ic_24"))
        assertEquals(PlayerSlot.Shuffle, PlayerSlot.of("c2", "", "ic_shuffle_off_24"))
        assertEquals(PlayerSlot.Favorite, PlayerSlot.of("c3", "Mi piace", ""))
        assertEquals(PlayerSlot.Other, PlayerSlot.of("c4", "Non mi piace", ""))
    }

    @Test
    fun bothBuiltInWidgetsShareTheGrid() {
        val both = WidgetGrid.add(WidgetGrid.default, WidgetGrid.player)
        assertNotNull(both)
        assertEquals(listOf(BuiltInWidget.Clock, BuiltInWidget.Player), both!!.map { it.builtIn })
        assertNull(WidgetGrid.add(both, WidgetGrid.player))
        assertNull(WidgetGrid.clock.copy(appWidgetId = 4).builtIn)
    }

    @Test
    fun clockStyleRejectsValuesOutOfRange() {
        val style = ClockStyle(weight = 5000, width = 1, spacing = Float.NaN, size = 0f).sanitized()
        assertEquals(ClockStyle(weight = 800, width = 25, spacing = 0f, size = 0.4f), style)
    }
}
