package cl.lukascs.desertcompass.astro

import kotlin.math.cos
import kotlin.math.sin

/** Nutation and obliquity, low-accuracy forms from Meeus chapter 22 (good to about 0.5 arcsecond). */
object Earth {
    /** Mean obliquity of the ecliptic in degrees, Meeus formula 22.2. [t] = Julian centuries (TT) since J2000. */
    fun meanObliquity(t: Double): Double {
        val seconds = 21.448 - 46.8150 * t - 0.00059 * t * t + 0.001813 * t * t * t
        return 23.0 + 26.0 / 60.0 + seconds / 3600.0
    }

    /** Nutation in longitude and in obliquity, both in arcseconds (Meeus chapter 22, short series). */
    fun nutation(t: Double): Pair<Double, Double> {
        val omega = (125.04452 - 1934.136261 * t).rad()
        val l = (280.4665 + 36000.7698 * t).rad()
        val lMoon = (218.3165 + 481267.8813 * t).rad()
        val dPsi = -17.20 * sin(omega) - 1.32 * sin(2 * l) - 0.23 * sin(2 * lMoon) + 0.21 * sin(2 * omega)
        val dEps = 9.20 * cos(omega) + 0.57 * cos(2 * l) + 0.10 * cos(2 * lMoon) - 0.09 * cos(2 * omega)
        return dPsi to dEps
    }

    /** Mean sidereal time at Greenwich in degrees, Meeus formula 12.4. [jdUt] = Julian Day in Universal Time. */
    fun greenwichMeanSiderealTime(jdUt: Double): Double {
        val t = JulianDay.centuries(jdUt)
        return normDeg(
            280.46061837 + 360.98564736629 * (jdUt - JulianDay.J2000) + 0.000387933 * t * t - t * t * t / 38710000.0,
        )
    }

    /** Apparent sidereal time at Greenwich in degrees: mean sidereal time plus the equation of the equinoxes. */
    fun greenwichApparentSiderealTime(jdUt: Double): Double {
        val t = JulianDay.centuries(JulianDay.utToTt(jdUt))
        val (dPsi, dEps) = nutation(t)
        val eps = meanObliquity(t) + dEps / 3600.0
        return normDeg(greenwichMeanSiderealTime(jdUt) + dPsi / 3600.0 * cos(eps.rad()))
    }
}
