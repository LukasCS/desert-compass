package cl.lukascs.desertcompass.astro

import kotlin.math.floor

/**
 * Julian Day numbers. Formulas from Jean Meeus, Astronomical Algorithms, 2nd ed. (1998), chapter 7.
 * Only the Gregorian calendar is handled (dates after 1582 October 15).
 */
object JulianDay {
    const val J2000 = 2451545.0
    private const val UNIX_EPOCH_JD = 2440587.5

    /** Meeus formula 7.1. [day] may carry a fraction of a day (0.5 = noon). */
    fun fromCalendar(year: Int, month: Int, day: Double): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    /** Julian Day (UT) of a moment given as milliseconds since 1970-01-01 00:00 UTC. */
    fun fromEpochMillis(ms: Long): Double = ms / 86_400_000.0 + UNIX_EPOCH_JD

    /** Milliseconds since 1970-01-01 00:00 UTC of a Julian Day (UT). */
    fun toEpochMillis(jd: Double): Long = ((jd - UNIX_EPOCH_JD) * 86_400_000.0).toLong()

    /** Julian centuries since J2000.0. */
    fun centuries(jd: Double): Double = (jd - J2000) / 36525.0

    /**
     * Difference between Terrestrial Time and Universal Time in seconds, from the polynomial expressions of
     * Espenak and Meeus (NASA Five Millennium Canon of Solar Eclipses, 2006). Good to a few seconds from 1986 to 2050,
     * which is far below what this app can show.
     */
    fun deltaTSeconds(jdUt: Double): Double {
        val y = 2000.0 + (jdUt - J2000) / 365.25
        return when {
            y in 1986.0..2005.0 -> {
                val t = y - 2000.0
                63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t * t * t +
                    0.000651814 * t * t * t * t + 0.00002373599 * t * t * t * t * t
            }
            y in 2005.0..2050.0 -> {
                val t = y - 2000.0
                62.92 + 0.32217 * t + 0.005589 * t * t
            }
            y in 2050.0..2150.0 -> {
                val u = (y - 1820.0) / 100.0
                -20.0 + 32.0 * u * u - 0.5628 * (2150.0 - y)
            }
            else -> {
                val u = (y - 1820.0) / 100.0
                -20.0 + 32.0 * u * u
            }
        }
    }

    /** Julian Ephemeris Day (Terrestrial Time) for a Julian Day in Universal Time. */
    fun utToTt(jdUt: Double): Double = jdUt + deltaTSeconds(jdUt) / 86400.0
}
