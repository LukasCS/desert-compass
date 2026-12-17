package cl.lukascs.desertcompass.astro

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Checks against the worked examples printed in Jean Meeus, Astronomical Algorithms, 2nd ed. (1998).
 * The expected numbers are copied from the book.
 */
class MeeusExamplesTest {
    private fun near(expected: Double, actual: Double, tolerance: Double, what: String) =
        assertTrue(abs(expected - actual) <= tolerance, "$what: expected $expected, got $actual (tolerance $tolerance)")

    @Test
    fun julianDayExample7a() {
        // 1957 October 4.81 (launch of Sputnik 1) = JD 2436116.31
        near(2436116.31, JulianDay.fromCalendar(1957, 10, 4.81), 1e-6, "JD")
        near(2451545.0, JulianDay.fromCalendar(2000, 1, 1.5), 1e-9, "J2000")
    }

    @Test
    fun siderealTimeExample12a() {
        // 1987 April 10, 0h UT: mean sidereal time 13h10m46.3668s, apparent 13h10m46.1351s
        val jd = JulianDay.fromCalendar(1987, 4, 10.0)
        near(hmsToDeg(13, 10, 46.3668), Earth.greenwichMeanSiderealTime(jd), 1e-6, "mean sidereal time")
        // The app uses the short nutation series of Meeus chapter 22 (about 0.5 arcsecond), so allow 0.01 second of time.
        near(hmsToDeg(13, 10, 46.1351), Earth.greenwichApparentSiderealTime(jd), 15.0 * 0.01 / 3600, "apparent sidereal time")
    }

    @Test
    fun siderealTimeExample12b() {
        // 1987 April 10, 19h21m00s UT: mean sidereal time 128.7378734 degrees
        val jd = JulianDay.fromCalendar(1987, 4, 10.0 + (19 + 21 / 60.0) / 24.0)
        near(128.7378734, Earth.greenwichMeanSiderealTime(jd), 1e-6, "mean sidereal time")
    }

    @Test
    fun sunExample25a() {
        // 1992 October 13.0 TD: apparent longitude 199.90895, right ascension 198.38083, declination -7.78507 degrees
        val p = Sun.position(2448908.5)
        near(199.90895, p.apparentLongitude, 2e-5, "apparent longitude")
        near(198.38083, p.rightAscension, 2e-5, "right ascension")
        near(-7.78507, p.declination, 2e-5, "declination")
        near(0.99766, p.distanceAu, 1e-5, "distance")
    }

    @Test
    fun horizontalExample13b() {
        // Venus from the US Naval Observatory, 1987 April 10 19:21 UT:
        // azimuth 68.0337 degrees west of south, altitude 15.1249 degrees
        val h = Horizon.fromEquatorial(
            ra = hmsToDeg(23, 9, 16.641),
            dec = dmsToDeg(true, 6, 43, 11.61),
            latitude = dmsToDeg(false, 38, 55, 17.0),
            longitude = -dmsToDeg(false, 77, 3, 56.0),
            siderealGreenwich = hmsToDeg(8, 34, 56.853),
        )
        // The inputs are printed rounded in the book, so allow 2e-4 degree.
        near(68.0337 + 180.0, h.azimuth, 2e-4, "azimuth from north")
        near(15.1249, h.altitude, 2e-4, "altitude")
    }

    @Test
    fun precessionExample21b() {
        // Theta Persei to 2028 November 13.19 TD: RA 2h46m11.331s, Dec +49 20' 54.54"
        val dec0 = dmsToDeg(false, 49, 13, 42.48)
        val pmRaCosDec = 0.03425 * 15.0 * kotlin.math.cos(dec0.rad())
        val (ra, dec) = Precession.fromJ2000(hmsToDeg(2, 44, 11.986), dec0, pmRaCosDec, -0.0895, 2462088.69)
        near(hmsToDeg(2, 46, 11.331), ra, 15.0 * 0.002 / 3600, "right ascension")
        near(dmsToDeg(false, 49, 20, 54.54), dec, 0.02 / 3600, "declination")
    }

    @Test
    fun refractionNearHorizon() {
        // Saemundsson: about 29 arcminutes at the horizon, about 1 arcminute at 45 degrees
        near(29.0 / 60.0, Horizon.refraction(0.0), 0.5 / 60.0, "refraction at 0 degrees")
        near(1.0 / 60.0, Horizon.refraction(45.0), 0.05 / 60.0, "refraction at 45 degrees")
    }
}
