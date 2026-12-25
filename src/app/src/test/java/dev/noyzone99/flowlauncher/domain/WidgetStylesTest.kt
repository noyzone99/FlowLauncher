package dev.noyzone99.flowlauncher.domain

import dev.noyzone99.flowlauncher.domain.widget.BuiltInWidget
import dev.noyzone99.flowlauncher.domain.widget.ClockStyle
import dev.noyzone99.flowlauncher.domain.widget.PlayerControls
import dev.noyzone99.flowlauncher.domain.widget.TimeLeft
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.builtIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun controlsGiveWayInOrderOfImportance() {
        fun fit(width: Float, extras: Int, secondRow: Boolean = false) =
            PlayerControls.fit(width, 56f, 44f, previous = true, next = true, extras = extras, secondRow = secondRow)
        assertEquals(PlayerControls(false, false, 0, 0, 0), fit(60f, 3))
        assertEquals(PlayerControls(false, true, 0, 0, 0), fit(100f, 3))
        assertEquals(PlayerControls(true, true, 0, 0, 0), fit(150f, 3))
        assertEquals(PlayerControls(true, true, 1, 1, 0), fit(232f, 3))
        assertEquals(PlayerControls(true, true, 2, 1, 0), fit(300f, 3))
        assertEquals(PlayerControls(true, true, 0, 0, 5), fit(240f, 5, secondRow = true))
        assertTrue(PlayerControls.fit(400f, 56f, 44f, previous = false, next = false, extras = 1, secondRow = false).before == 1)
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
        assertEquals(ClockStyle(weight = 900, width = 25, spacing = 0f, size = 0.4f), style)
    }
}
