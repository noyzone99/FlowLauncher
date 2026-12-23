package dev.noyzone99.flowlauncher.domain

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.gesture.FlowEffect
import dev.noyzone99.flowlauncher.domain.gesture.FlowEngine
import dev.noyzone99.flowlauncher.domain.gesture.FlowTarget
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.model.AppKey
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.Hand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowEngineTest {
    private fun app(name: String) = AppShortcut(AppKey("$name/Main#0"))
    private val docs = Folder("docs", "Docs", listOf(app("drive"), app("word"), app("sheets")))
    private val work = Folder("work", "Work", listOf(app("teams"), app("mail"), docs, app("slack")))
    private val people = Folder("people", "People", listOf(app("chat"), app("phone")))
    private val roots = listOf(work, people, app("maps"), app("music"), app("notes"), app("camera"))

    private inner class Thumb(val hand: Hand = Hand.Right) {
        val corner = GestureCorner.of(412f, 880f, hand)
        val profile = GestureProfile.default(412f, 915f, 2.6f)
        val engine = FlowEngine(roots).apply { configure(profile, corner) }
        val effects = mutableListOf<FlowEffect>()
        var radius = 60f
        var angle = corner.minAngle + 45f
        var time = 0L

        fun down(target: FlowTarget = FlowTarget.Surface) =
            engine.down(corner.point(radius, angle), time, target)

        /** Moves in small steps, like a real finger. */
        fun slide(delta: Float) = repeat(40) {
            radius += delta / 40
            effects += engine.move(corner.point(radius, angle))
        }

        fun turn(length: Float) = repeat(40) {
            angle += Math.toDegrees(length / 40.0 / radius).toFloat()
            effects += engine.move(corner.point(radius, angle))
        }

        fun up() {
            time += 100
            effects += engine.up(corner.point(radius, angle), time)
        }

        fun select(index: Int) {
            val step = profile.turnTravel / (engine.nodes.size - 1)
            val delta = index - engine.state.highlight!!.index
            // An arc is always needed between two outward strokes, even on the element already selected.
            if (delta != 0) turn(delta * step) else { turn(15f); turn(-15f) }
        }

        val launches get() = effects.filterIsInstance<FlowEffect.Launch>().map { it.app.packageName }
    }

    @Test
    fun openingFollowsTheFingerAndReverses() = with(Thumb()) {
        down()
        slide(35f)
        val opening = engine.state.fold
        assertTrue(opening in 0.3f..0.9f)
        assertFalse(engine.state.open)
        slide(-15f)
        assertTrue(engine.state.fold < opening)
        up()
        assertEquals(0f, engine.state.settle!!.fold)
        engine.finishSettle()
        assertFalse(engine.state.visible)
    }

    @Test
    fun turningReachesBothEndsWithoutOpeningBranches() = with(Thumb()) {
        engine.open()
        engine.finishSettle()
        radius = 250f
        down()
        turn(-profile.turnTravel * 1.3f)
        assertEquals(0, engine.state.highlight!!.index)
        turn(profile.turnTravel * 1.6f)
        assertEquals(5, engine.state.highlight!!.index)
        assertEquals(emptyList<String>(), engine.state.path)
    }

    @Test
    fun branchOpensBeforeReleaseAndAppOnlyAfter() = with(Thumb()) {
        down()
        slide(80f)
        assertTrue(engine.state.open)
        select(0)
        slide(80f)
        assertEquals(listOf("work"), engine.state.path)
        select(1)
        slide(80f)
        assertTrue(engine.state.armed)
        assertTrue(launches.isEmpty())
        up()
        assertEquals(listOf("mail"), launches)
    }

    @Test
    fun oneStrokeNeverOpensTwoLevels() = with(Thumb()) {
        engine.open()
        engine.finishSettle()
        radius = 130f
        down()
        select(0)
        slide(260f)
        assertEquals(listOf("work"), engine.state.path)
        assertTrue(launches.isEmpty())
        up()
        assertTrue(launches.isEmpty())
    }

    @Test
    fun reversingDisarmsTheLaunch() = with(Thumb()) {
        engine.open()
        engine.finishSettle()
        down()
        select(3)
        slide(90f)
        assertTrue(engine.state.armed)
        slide(-60f)
        assertFalse(engine.state.armed)
        up()
        assertTrue(launches.isEmpty())
        assertTrue(engine.state.open)
    }

    @Test
    fun cancellationNeverLaunches() = with(Thumb()) {
        engine.open()
        engine.finishSettle()
        down()
        select(3)
        slide(90f)
        engine.cancel()
        up()
        assertTrue(launches.isEmpty())
        assertFalse(engine.state.armed)
    }

    @Test
    fun wholePathWithoutLiftingLaunchesOnce() = with(Thumb()) {
        down()
        slide(75f)
        select(0)
        slide(75f)
        select(2)
        slide(75f)
        assertEquals(listOf("work", "docs"), engine.state.path)
        select(1)
        slide(75f)
        assertTrue(engine.state.armed)
        up()
        assertEquals(listOf("word"), launches)
    }

    @Test
    fun pathCanBeSplitInDistinctGestures() = with(Thumb()) {
        down(); slide(80f); up(); engine.finishSettle()
        radius = 220f
        down(); select(0); up()
        assertEquals(0, engine.state.highlight!!.index)
        radius = 90f
        down(); slide(80f); up(); engine.finishSettle()
        assertEquals(listOf("work"), engine.state.path)
        down(); up()
        assertEquals(1, launches.size + engine.state.path.size - 1)
    }

    @Test
    fun goingBackKeepsTheBranchSelected() = with(Thumb()) {
        engine.open()
        engine.activateNode(1)
        engine.finishSettle()
        radius = 200f
        down()
        slide(-90f)
        up()
        engine.finishSettle()
        assertEquals(emptyList<String>(), engine.state.path)
        assertEquals(1, engine.state.highlight!!.index)
        assertTrue(engine.state.open)
    }

    @Test
    fun leftHandIsEquivalent() = with(Thumb(Hand.Left)) {
        down()
        slide(75f)
        select(0)
        slide(75f)
        select(1)
        slide(75f)
        up()
        assertEquals(listOf("mail"), launches)
    }

    @Test
    fun removedBranchClosesToTheExistingLevel() = with(Thumb()) {
        engine.open()
        engine.activateNode(0)
        engine.activateNode(2)
        engine.setRoots(listOf(work.copy(children = listOf(app("teams"))), people))
        assertEquals(listOf("work"), engine.state.path)
        assertEquals(0, engine.state.highlight!!.index)
    }

    @Test
    fun tapsOpenBranchesAndApps() = with(Thumb()) {
        down(FlowTarget.Origin); up()
        assertTrue(engine.state.open)
        engine.finishSettle()
        down(FlowTarget.Node(0)); up()
        assertEquals(listOf("work"), engine.state.path)
        down(FlowTarget.Node(3)); up()
        assertEquals(listOf("slack"), launches)
    }
}
