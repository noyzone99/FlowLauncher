package dev.noyzone99.flowlauncher.domain

import androidx.compose.ui.geometry.Offset
import dev.noyzone99.flowlauncher.domain.gesture.Calibration
import dev.noyzone99.flowlauncher.domain.gesture.CalibrationGesture
import dev.noyzone99.flowlauncher.domain.gesture.GestureCorner
import dev.noyzone99.flowlauncher.domain.gesture.GestureProfile
import dev.noyzone99.flowlauncher.domain.gesture.HomeArbiter
import dev.noyzone99.flowlauncher.domain.gesture.HomeIntent
import dev.noyzone99.flowlauncher.domain.gesture.TracePoint
import dev.noyzone99.flowlauncher.domain.model.Hand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationTest {
    private val corner = GestureCorner.of(412f, 880f, Hand.Right)

    private fun trace(fromR: Float, fromA: Float, toR: Float, toA: Float, steps: Int = 20) =
        List(steps + 1) {
            val t = it / steps.toFloat()
            TracePoint(corner.point(fromR + (toR - fromR) * t, fromA + (toA - fromA) * t), it * 12L)
        }

    private fun sample(fromR: Float, fromA: Float, toR: Float, toA: Float, steps: Int = 20) =
        Calibration.measure(trace(fromR, fromA, toR, toA, steps), corner)!!

    private fun samples(scale: Float = 1f) = mapOf(
        CalibrationGesture.Outward to listOf(sample(60f * scale, -45f, 180f * scale, -45f)),
        CalibrationGesture.Turn to listOf(sample(200f * scale, -75f, 200f * scale, -20f)),
        CalibrationGesture.Inward to listOf(sample(190f * scale, -45f, 80f * scale, -45f)),
        CalibrationGesture.Tap to listOf(sample(120f * scale, -45f, 122f * scale, -45f)),
    )

    @Test
    fun oneSampleForEachGestureIsEnough() {
        val profile = Calibration.learn(samples(), 412f, 915f, 2.6f)!!
        assertEquals(110f * 0.72f, profile.stroke, 0.5f)
        assertTrue(profile.areaRadius > 200f)
        assertTrue(profile.isValid)
    }

    @Test
    fun missingGestureKeepsTheOldProfile() {
        assertNull(Calibration.learn(samples() - CalibrationGesture.Tap, 412f, 915f, 2.6f))
    }

    @Test
    fun onlyTheRepeatedGesturesChangeAKnownProfile() {
        val current = Calibration.learn(samples(), 412f, 915f, 2.6f)!!
        val none = Calibration.learn(emptyMap(), 412f, 915f, 2.6f, current)
        assertEquals(current, none)
        val wider = samples(1.5f).filterKeys { it == CalibrationGesture.Turn }
        val turned = Calibration.learn(wider, 412f, 915f, 2.6f, current)!!
        assertTrue(turned.turnTravel > current.turnTravel)
        assertTrue(turned.areaRadius > current.areaRadius)
        assertEquals(current.stroke, turned.stroke, 0.01f)
        assertEquals(current.tapSlop, turned.tapSlop, 0.01f)
        assertEquals(current.radialRatio, turned.radialRatio, 0.01f)
        val shorter = Calibration.learn(samples(0.6f).filterKeys { it == CalibrationGesture.Outward }, 412f, 915f, 2.6f, current)!!
        assertTrue(shorter.stroke < current.stroke)
        assertEquals(current.areaRadius, shorter.areaRadius, 0.01f)
        assertEquals(current.turnTravel, shorter.turnTravel, 0.01f)
    }

    @Test
    fun densityOfPointsDoesNotWeighOnTheMean() {
        val slow = sample(60f, -45f, 160f, -45f, steps = 200)
        val fast = sample(60f, -45f, 260f, -45f, steps = 5)
        val profile = Calibration.learn(
            samples() + (CalibrationGesture.Outward to listOf(slow, fast)) +
                (CalibrationGesture.Inward to listOf(sample(300f, -45f, 80f, -45f))),
            412f, 915f, 2.6f,
        )!!
        assertEquals(150f * 0.72f, profile.stroke, 0.5f)
    }

    @Test
    fun wrongMovementsAreRejected() {
        assertFalse(sample(200f, -75f, 200f, -20f).matches(CalibrationGesture.Outward))
        assertFalse(sample(60f, -45f, 180f, -45f).matches(CalibrationGesture.Turn))
        assertFalse(sample(60f, -45f, 180f, -45f).matches(CalibrationGesture.Tap))
    }

    @Test
    fun smallAndLargeReachAreNotClampedArtificially() {
        val small = Calibration.learn(samples(0.45f), 412f, 915f, 2.6f)
        val large = Calibration.learn(samples(3f), 412f, 915f, 2.6f)
        assertNotNull(small)
        assertTrue(small!!.areaRadius < 136f)
        assertTrue(large!!.areaRadius > 500f)
    }

    @Test
    fun profileKeepsThePhysicalReachWhenDensityChanges() {
        val profile = Calibration.learn(samples(), 412f, 915f, 3f)!!
        assertEquals(profile.stroke * 1.5f, profile.adaptedTo(600f, 1300f, 2f).stroke, 0.1f)
    }

    @Test
    fun homeSeparatesFlowAndDrawer() {
        val profile = GestureProfile.default(412f, 915f, 2.6f)
        fun classify(start: Offset, delta: Offset, flow: Boolean = true) =
            HomeArbiter.classify(profile, corner, start, start + delta, flow)

        assertEquals(HomeIntent.Flow, classify(corner.point(80f, -45f), Offset(-20f, -20f)))
        assertEquals(HomeIntent.Flow, classify(corner.point(60f, -2f), Offset(0f, -30f)))
        assertEquals(HomeIntent.Drawer, classify(Offset(206f, 840f), Offset(0f, -30f)))
        assertEquals(HomeIntent.Drawer, classify(Offset(206f, 640f), Offset(0f, -30f)))
        assertEquals(HomeIntent.Drawer, classify(corner.point(60f, -2f), Offset(0f, -30f), flow = false))
        assertEquals(HomeIntent.Shade, classify(Offset(206f, 340f), Offset(5f, 30f)))
        assertEquals(HomeIntent.Shade, classify(corner.point(200f, -45f), Offset(0f, 60f)))
        assertEquals(HomeIntent.None, classify(Offset(206f, 340f), Offset(30f, 30f)))
        assertEquals(HomeIntent.None, classify(Offset(206f, 640f), Offset(40f, 0f)))
        assertEquals(HomeIntent.Undecided, classify(Offset(206f, 640f), Offset(0f, -4f)))
    }

    @Test
    fun reachIsTheRadiusOfAWideArc() {
        val wide = sample(300f, -80f, 300f, -15f)
        assertTrue(wide.matches(CalibrationGesture.Reach))
        assertEquals(300f, Calibration.reach(mapOf(CalibrationGesture.Reach to listOf(wide)))!!, 1f)
        assertFalse(sample(300f, -50f, 300f, -35f).matches(CalibrationGesture.Reach))
        assertFalse(sample(60f, -45f, 180f, -45f).matches(CalibrationGesture.Reach))
        assertNull(Calibration.reach(emptyMap()))
    }
}
