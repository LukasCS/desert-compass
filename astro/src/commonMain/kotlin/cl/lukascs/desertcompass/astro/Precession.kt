package cl.lukascs.desertcompass.astro

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Star positions moved from the J2000.0 catalogue to a date: proper motion, then rigorous precession
 * (Meeus formulas 21.2 to 21.4). Nutation and aberration (both under 0.01 degree) are left out.
 */
object Precession {
    /**
     * @param ra right ascension at J2000.0, degrees
     * @param dec declination at J2000.0, degrees
     * @param pmRaCosDec proper motion in right ascension times cos(declination), arcseconds per year (as in the
     *        Bright Star Catalogue)
     * @param pmDec proper motion in declination, arcseconds per year
     * @param jde target date as a Julian Ephemeris Day
     * @return right ascension and declination of date in degrees
     */
    fun fromJ2000(ra: Double, dec: Double, pmRaCosDec: Double, pmDec: Double, jde: Double): Pair<Double, Double> {
        val years = (jde - JulianDay.J2000) / 365.25
        val cosDec = cos(dec.rad())
        val ra0 = ra + if (cosDec > 1e-9) pmRaCosDec * years / cosDec / 3600.0 else 0.0
        val dec0 = dec + pmDec * years / 3600.0
        val t = (jde - JulianDay.J2000) / 36525.0
        val zeta = ((2306.2181 * t + 0.30188 * t * t + 0.017998 * t * t * t) / 3600.0).rad()
        val z = ((2306.2181 * t + 1.09468 * t * t + 0.018203 * t * t * t) / 3600.0).rad()
        val theta = ((2004.3109 * t - 0.42665 * t * t - 0.041833 * t * t * t) / 3600.0).rad()
        val a0 = ra0.rad()
        val d0 = dec0.rad()
        val a = cos(d0) * sin(a0 + zeta)
        val b = cos(theta) * cos(d0) * cos(a0 + zeta) - sin(theta) * sin(d0)
        val c = sin(theta) * cos(d0) * cos(a0 + zeta) + cos(theta) * sin(d0)
        val raOut = normDeg((atan2(a, b) + z).deg())
        val decOut = asin(c.coerceIn(-1.0, 1.0)).deg()
        return raOut to decOut
    }
}
