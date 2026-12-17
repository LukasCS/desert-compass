package cl.lukascs.desertcompass.astro

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SkySceneTest {
    private val iquique = Place("Iquique", -20.2141, -70.1524, -180)

    @Test
    fun catalogueHasTheBrightStars() {
        val stars = BrightStars.all
        assertEquals(1630, stars.size)
        val sirius = stars.first { it.name == "Sirius" }
        assertEquals(-1.46, sirius.vmag)
    }

    @Test
    fun centreOfViewProjectsToCentreOfScreen() {
        val cam = Camera(View(azimuth = 123.0, altitude = 34.0, fov = 90.0), 1280.0, 800.0)
        val p = assertNotNull(cam.project(Horizontal(123.0, 34.0)))
        assertTrue(kotlin.math.abs(p.first - 640.0) < 1e-6 && kotlin.math.abs(p.second - 400.0) < 1e-6)
        assertNull(cam.project(Horizontal(303.0, -34.0)), "the point straight behind is not drawn")
    }

    @Test
    fun eastIsToTheRightWhenLookingNorth() {
        val cam = Camera(View(azimuth = 0.0, altitude = 10.0, fov = 90.0), 1000.0, 600.0)
        val east = assertNotNull(cam.project(Horizontal(30.0, 10.0)))
        val up = assertNotNull(cam.project(Horizontal(0.0, 30.0)))
        assertTrue(east.first > 500.0)
        assertTrue(up.second < 300.0)
    }

    @Test
    fun dragAndZoomStayInRange() {
        val v = View(azimuth = 10.0, altitude = 80.0, fov = 100.0).dragged(dx = 200.0, dy = 400.0, width = 1000.0)
        assertEquals(350.0, v.azimuth, 1e-9)
        assertEquals(90.0, v.altitude)
        assertEquals(150.0, v.zoomed(10.0).fov)
        assertEquals(20.0, v.zoomed(0.01).fov)
    }

    @Test
    fun nightSceneOverIquiqueDrawsHundredsOfStars() {
        // 2027-01-15 23:30 local time (UTC-3) = 2027-01-16 02:30 UTC; looking south at 40 degrees
        val ms = SunPath.localMidnight(2027, 1, 16, iquique) + (2 * 60 + 30) * 60_000L - 0
        val scene = SkyScene(iquique, ms, View(azimuth = 180.0, altitude = 40.0, fov = 110.0), 1280.0, 800.0)
        assertTrue(scene.summary.sunAltitude < -18.0, "it is night")
        assertEquals(1.0, scene.summary.darkness)
        assertTrue(scene.summary.starsAboveHorizon > 700, "about half the catalogue is above the horizon")
        assertTrue(scene.summary.starsDrawn > 300)
        assertTrue(scene.ops.any { it is DrawOp.Label && it.text == "Canopus" })
    }

    @Test
    fun summerSolsticeNoonSunIsNearTheZenith() {
        // Iquique sits just north of the Tropic of Capricorn, so the December solstice Sun passes within about 3.3 degrees of the zenith.
        val day = SunPath.day(SunPath.localMidnight(2027, 12, 21, iquique), iquique)
        assertTrue(day.noonAltitude > 86.0 && day.noonAltitude < 87.5, "noon altitude ${day.noonAltitude}")
        assertNotNull(day.darkStartMs)
        assertNotNull(day.darkEndMs)
    }
}
