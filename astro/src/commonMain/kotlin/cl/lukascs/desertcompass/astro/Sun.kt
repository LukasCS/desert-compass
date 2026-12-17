package cl.lukascs.desertcompass.astro

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Apparent geocentric position of the Sun. Angles in degrees, distance in astronomical units. */
data class SunPosition(
    val apparentLongitude: Double,
    val rightAscension: Double,
    val declination: Double,
    val distanceAu: Double,
)

/**
 * Position of the Sun from Meeus chapter 25, "low accuracy" method (error about 0.01 degree), with the
 * correction to the apparent equinox of date given in the same chapter.
 */
object Sun {
    /** [jde] = Julian Ephemeris Day (Terrestrial Time). */
    fun position(jde: Double): SunPosition {
        val t = JulianDay.centuries(jde)
        val l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t * t
        val m = 357.52911 + 35999.05029 * t - 0.0001537 * t * t
        val e = 0.016708634 - 0.000042037 * t - 0.0000001267 * t * t
        val mr = m.rad()
        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(mr) +
            (0.019993 - 0.000101 * t) * sin(2 * mr) +
            0.000289 * sin(3 * mr)
        val trueLongitude = l0 + c
        val trueAnomaly = m + c
        val r = 1.000001018 * (1 - e * e) / (1 + e * cos(trueAnomaly.rad()))
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLongitude - 0.00569 - 0.00478 * sin(omega.rad())
        val eps = Earth.meanObliquity(t) + 0.00256 * cos(omega.rad())
        val lr = lambda.rad()
        val er = eps.rad()
        val ra = normDeg(atan2(cos(er) * sin(lr), cos(lr)).deg())
        val dec = asin(sin(er) * sin(lr)).deg()
        return SunPosition(normDeg(lambda), ra, dec, r)
    }

    /** Apparent position for a moment in Universal Time. */
    fun positionUt(jdUt: Double): SunPosition = position(JulianDay.utToTt(jdUt))
}
