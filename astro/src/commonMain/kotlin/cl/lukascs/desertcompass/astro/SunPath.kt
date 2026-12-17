package cl.lukascs.desertcompass.astro

import kotlin.math.abs

/** One point of the Sun's path across the local sky. Altitude here is the true (airless) altitude. */
data class PathPoint(val epochMs: Long, val position: Horizontal)

/**
 * The day's events for the Sun at one place, as milliseconds since 1970-01-01 UTC.
 * A null rise or set means the Sun stays up (or down) all day; a null dark time means the sky never gets
 * fully dark (Sun never 18 degrees below the horizon) on that day.
 */
data class SunDay(
    val sunriseMs: Long?,
    val sunsetMs: Long?,
    val noonMs: Long,
    val noonAltitude: Double,
    val darkEndMs: Long?,
    val darkStartMs: Long?,
)

object SunPath {
    /** Standard altitude of the Sun's centre at rise and set: -0 deg 50 min (refraction plus half the disc), Meeus chapter 15. */
    const val RISE_SET_ALTITUDE = -0.8333

    /** Altitude of the Sun at which astronomical twilight ends and the sky is fully dark. */
    const val ASTRONOMICAL_DARK = -18.0

    private const val MINUTE = 60_000L

    /**
     * Where the Sun is (true altitude, seen from the place) for a moment in milliseconds since 1970-01-01 UTC.
     * Includes the Sun's parallax (at most 8.8 arcseconds, Meeus chapter 40), which lowers it slightly.
     */
    fun sunAt(epochMs: Long, place: Place): Horizontal {
        val jd = JulianDay.fromEpochMillis(epochMs)
        val sun = Sun.positionUt(jd)
        val gast = Earth.greenwichApparentSiderealTime(jd)
        val h = Horizon.fromEquatorial(sun.rightAscension, sun.declination, place.latitude, place.longitude, gast)
        val parallax = 8.794 / 3600.0 / sun.distanceAu * kotlin.math.cos(h.altitude.rad())
        return Horizontal(h.azimuth, h.altitude - parallax)
    }

    /** Milliseconds since 1970-01-01 UTC of local midnight that starts the given calendar date at [place]. */
    fun localMidnight(year: Int, month: Int, day: Int, place: Place): Long {
        val jd = JulianDay.fromCalendar(year, month, day.toDouble())
        return JulianDay.toEpochMillis(jd) - place.utcOffsetMinutes * MINUTE
    }

    /** Local midnight (at the place's UTC offset) that starts the local day containing [epochMs]. */
    fun localMidnightOf(epochMs: Long, place: Place): Long {
        val dayMs = 86_400_000L
        val local = epochMs + place.utcOffsetMinutes * MINUTE
        val startLocal = floorDiv(local, dayMs) * dayMs
        return startLocal - place.utcOffsetMinutes * MINUTE
    }

    /** The Sun's path over the local day that starts at [midnightMs], one point every [stepMinutes]. */
    fun path(midnightMs: Long, place: Place, stepMinutes: Int = 10): List<PathPoint> {
        val n = 24 * 60 / stepMinutes
        return (0..n).map { i ->
            val t = midnightMs + i * stepMinutes * MINUTE
            PathPoint(t, sunAt(t, place))
        }
    }

    /** Rise, set, noon and full-darkness times for the local day that starts at [midnightMs]. */
    fun day(midnightMs: Long, place: Place): SunDay {
        val step = 5 * MINUTE
        val times = (0..288).map { midnightMs + it * step }
        val alts = times.map { sunAt(it, place).altitude }

        fun crossing(level: Double, rising: Boolean): Long? {
            for (i in 0 until times.size - 1) {
                val a = alts[i] - level
                val b = alts[i + 1] - level
                val hit = if (rising) a < 0 && b >= 0 else a >= 0 && b < 0
                if (hit) return refine(times[i], times[i + 1], level, place)
            }
            return null
        }

        var best = 0
        for (i in alts.indices) if (alts[i] > alts[best]) best = i
        var lo = times[maxOf(best - 1, 0)].toDouble()
        var hi = times[minOf(best + 1, times.size - 1)].toDouble()
        repeat(60) {
            val m1 = lo + (hi - lo) / 3
            val m2 = hi - (hi - lo) / 3
            if (sunAt(m1.toLong(), place).altitude < sunAt(m2.toLong(), place).altitude) lo = m1 else hi = m2
        }
        val noon = ((lo + hi) / 2).toLong()
        return SunDay(
            sunriseMs = crossing(RISE_SET_ALTITUDE, rising = true),
            sunsetMs = crossing(RISE_SET_ALTITUDE, rising = false),
            noonMs = noon,
            noonAltitude = sunAt(noon, place).altitude,
            darkEndMs = crossing(ASTRONOMICAL_DARK, rising = true),
            darkStartMs = crossing(ASTRONOMICAL_DARK, rising = false),
        )
    }

    /** Bisection to one second between two moments that bracket a crossing of [level]. */
    private fun refine(t0: Long, t1: Long, level: Double, place: Place): Long {
        var a = t0
        var b = t1
        val fa0 = sunAt(a, place).altitude - level
        while (b - a > 1000L) {
            val m = (a + b) / 2
            val fm = sunAt(m, place).altitude - level
            if ((fm < 0) == (fa0 < 0)) a = m else b = m
        }
        return if (abs(sunAt(a, place).altitude - level) < abs(sunAt(b, place).altitude - level)) a else b
    }
}

private fun floorDiv(a: Long, b: Long): Long {
    val q = a / b
    return if ((a % b != 0L) && ((a < 0) != (b < 0))) q - 1 else q
}
