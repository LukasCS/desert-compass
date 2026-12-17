package cl.lukascs.desertcompass.astro

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A colour with each channel from 0 to 1. */
data class Rgba(val r: Double, val g: Double, val b: Double, val a: Double = 1.0) {
    fun css(): String =
        "rgba(${(r * 255).toInt()},${(g * 255).toInt()},${(b * 255).toInt()},${((a * 1000).toInt()) / 1000.0})"
}

/** What to draw, in screen pixels with the origin at the top left. Painters for HTML canvas and Compose read these. */
sealed class DrawOp {
    data class Fill(val color: Rgba) : DrawOp()
    data class Polygon(val xs: DoubleArray, val ys: DoubleArray, val color: Rgba) : DrawOp()
    data class Polyline(val xs: DoubleArray, val ys: DoubleArray, val color: Rgba, val width: Double, val dashed: Boolean) : DrawOp()
    data class Disc(val x: Double, val y: Double, val radius: Double, val color: Rgba) : DrawOp()
    data class Label(val x: Double, val y: Double, val text: String, val color: Rgba, val size: Double) : DrawOp()
}

/** Where the viewer looks: azimuth and altitude of the centre of the screen, and the horizontal field of view, in degrees. */
data class View(val azimuth: Double = 90.0, val altitude: Double = 25.0, val fov: Double = 100.0) {
    /** Turn the view by a drag of [dx], [dy] pixels on a screen [width] pixels wide (drag right = look left, like grabbing the sky). */
    fun dragged(dx: Double, dy: Double, width: Double): View {
        val degPerPx = fov / width
        return copy(
            azimuth = normDeg(azimuth - dx * degPerPx),
            altitude = (altitude + dy * degPerPx).coerceIn(-20.0, 90.0),
        )
    }

    /** Zoom: factor above 1 widens the view. */
    fun zoomed(factor: Double): View = copy(fov = (fov * factor).coerceIn(20.0, 150.0))
}

/** Stereographic projection of the local sky onto a screen centred on the view direction. */
class Camera(private val view: View, val width: Double, val height: Double) {
    private val f = unit(view.azimuth, view.altitude)
    private val r: DoubleArray
    private val u: DoubleArray
    private val scale = (width / 2) / (2 * tan((view.fov / 4).rad()))

    init {
        // Right = forward x up; near the zenith use the azimuth direction to stay well defined.
        val az = view.azimuth.rad()
        r = doubleArrayOf(cos(az), -sin(az), 0.0)
        u = cross(r, f)
    }

    /** Screen position of a sky direction, or null when it is behind the viewer. */
    fun project(h: Horizontal): Pair<Double, Double>? {
        val p = unit(h.azimuth, h.altitude)
        val c = dot(p, f)
        if (c < -0.3) return null
        val k = 2.0 / (1.0 + c)
        val x = k * dot(p, r) * scale
        val y = k * dot(p, u) * scale
        return (width / 2 + x) to (height / 2 - y)
    }

    /** Pixels per degree at the centre of the screen. */
    val pixelsPerDegree: Double get() = scale * (1.0).rad()

    companion object {
        /** Unit vector in local east, north, up axes for an azimuth and altitude in degrees. */
        fun unit(azimuth: Double, altitude: Double): DoubleArray {
            val a = azimuth.rad()
            val h = altitude.rad()
            return doubleArrayOf(cos(h) * sin(a), cos(h) * cos(a), sin(h))
        }

        private fun dot(a: DoubleArray, b: DoubleArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
        private fun cross(a: DoubleArray, b: DoubleArray): DoubleArray {
            val c = doubleArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
            val n = sqrt(dot(c, c))
            return doubleArrayOf(c[0] / n, c[1] / n, c[2] / n)
        }
    }
}

/** Numbers the page reports about what it drew (read by tests and by tools/see_it_run.py). */
data class SkySummary(
    val sunAzimuth: Double,
    val sunAltitude: Double,
    val sunApparentAltitude: Double,
    val starsAboveHorizon: Int,
    val starsDrawn: Int,
    val darkness: Double,
)

/** Builds the list of drawing steps for one moment, place and view. */
class SkyScene(
    val place: Place,
    val epochMs: Long,
    val view: View,
    width: Double,
    height: Double,
    private val stars: List<Star> = BrightStars.all,
) {
    val camera = Camera(view, width, height)
    val ops = mutableListOf<DrawOp>()
    lateinit var summary: SkySummary
        private set

    init {
        build()
    }

    private fun build() {
        val jd = JulianDay.fromEpochMillis(epochMs)
        val jde = JulianDay.utToTt(jd)
        val gast = Earth.greenwichApparentSiderealTime(jd)
        val sun = SunPath.sunAt(epochMs, place)
        val sunApparentAlt = sun.altitude + Horizon.refraction(sun.altitude)
        val dark = darkness(sun.altitude)

        ops += DrawOp.Fill(skyColor(sun.altitude))
        drawGround(dark)
        drawGrid()
        drawSunPath()

        var above = 0
        var drawn = 0
        val ppd = camera.pixelsPerDegree
        val labelLimit = if (view.fov < 60) 2.6 else 1.6
        for (s in stars) {
            val (ra, dec) = Precession.fromJ2000(s.ra, s.dec, s.pmRa, s.pmDec, jde)
            val h = Horizon.fromEquatorial(ra, dec, place.latitude, place.longitude, gast)
            if (h.altitude < -0.6) continue
            above++
            val apparent = Horizontal(h.azimuth, h.altitude + Horizon.refraction(h.altitude))
            val p = camera.project(apparent) ?: continue
            if (p.first < -10 || p.second < -10 || p.first > camera.width + 10 || p.second > camera.height + 10) continue
            drawn++
            val radius = max(0.7, (3.4 - 0.62 * s.vmag) * min(1.6, max(0.8, ppd / 6.0)))
            val alpha = (0.22 + 0.78 * dark) * (if (s.vmag > 4.0) 0.75 else 1.0)
            ops += DrawOp.Disc(p.first, p.second, radius, starColor(s.bv).copy(a = alpha))
            if (s.name.isNotEmpty() && s.vmag <= labelLimit) {
                ops += DrawOp.Label(p.first + radius + 3, p.second - radius - 2, s.name, Rgba(0.85, 0.88, 1.0, 0.55 + 0.4 * dark), 12.0)
            }
        }

        // The Sun's disc last, so it sits on top. True diameter about 0.53 degree; never smaller than 7 px.
        camera.project(Horizontal(sun.azimuth, sunApparentAlt))?.let { (x, y) ->
            val r = max(7.0, 0.265 * ppd)
            ops += DrawOp.Disc(x, y, r * 2.6, Rgba(1.0, 0.85, 0.35, 0.18))
            ops += DrawOp.Disc(x, y, r, Rgba(1.0, 0.93, 0.55, 1.0))
        }

        summary = SkySummary(sun.azimuth, sun.altitude, sunApparentAlt, above, drawn, dark)
    }

    private fun drawGround(dark: Double) {
        val ground = Rgba(0.36 - 0.26 * dark, 0.24 - 0.17 * dark, 0.15 - 0.11 * dark, 1.0)
        val bands = listOf(0.0, -15.0, -35.0, -60.0, -89.0)
        var az = 0.0
        while (az < 360.0) {
            for (b in 0 until bands.size - 1) {
                val corners = listOf(
                    Horizontal(az, bands[b]), Horizontal(az + 6.0, bands[b]),
                    Horizontal(az + 6.0, bands[b + 1]), Horizontal(az, bands[b + 1]),
                ).map { camera.project(it) }
                if (corners.any { it == null }) continue
                ops += DrawOp.Polygon(
                    corners.map { it!!.first }.toDoubleArray(),
                    corners.map { it!!.second }.toDoubleArray(),
                    ground,
                )
            }
            az += 6.0
        }
    }

    private fun drawGrid() {
        val gridColor = Rgba(0.75, 0.82, 1.0, 0.16)
        for (alt in listOf(15.0, 30.0, 45.0, 60.0, 75.0)) {
            polyline((0..120).map { Horizontal(it * 3.0, alt) }, gridColor, 1.0, dashed = false)
        }
        for (az in 0 until 360 step 30) {
            polyline((0..30).map { Horizontal(az.toDouble(), it * 3.0) }, gridColor, 1.0, dashed = false)
        }
        polyline((0..180).map { Horizontal(it * 2.0, 0.0) }, Rgba(0.95, 0.8, 0.6, 0.7), 1.6, dashed = false)
        val names = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        names.forEachIndexed { i, n ->
            camera.project(Horizontal(i * 45.0, -3.0))?.let { (x, y) ->
                ops += DrawOp.Label(x - 5, y + 10, n, Rgba(1.0, 0.9, 0.75, if (n.length == 1) 0.95 else 0.6), if (n.length == 1) 18.0 else 13.0)
            }
        }
    }

    private fun drawSunPath() {
        val midnight = SunPath.localMidnightOf(epochMs, place)
        val pts = SunPath.path(midnight, place, stepMinutes = 10).map {
            PathPoint(it.epochMs, Horizontal(it.position.azimuth, it.position.altitude + Horizon.refraction(it.position.altitude)))
        }
        // Split into runs above and below the horizon; the part below is drawn dashed.
        var run = mutableListOf<Horizontal>()
        var runAbove: Boolean? = null
        for (p in pts) {
            val above = p.position.altitude >= SunPath.RISE_SET_ALTITUDE
            if (runAbove != null && above != runAbove) {
                run += p.position
                polyline(run, if (runAbove) SUN_PATH else SUN_PATH_BELOW, 2.4, dashed = !runAbove)
                run = mutableListOf(p.position)
            } else {
                run += p.position
            }
            runAbove = above
        }
        if (run.size > 1) polyline(run, if (runAbove == true) SUN_PATH else SUN_PATH_BELOW, 2.4, dashed = runAbove != true)

        // Hour marks along the path, with the local hour.
        for (p in pts) {
            val minutesLocal = ((p.epochMs - midnight) / 60_000L).toInt()
            if (minutesLocal % 60 != 0 || p.position.altitude < -12) continue
            camera.project(p.position)?.let { (x, y) ->
                ops += DrawOp.Disc(x, y, 3.0, SUN_PATH)
                val hour = (minutesLocal / 60) % 24
                ops += DrawOp.Label(x + 5, y + 14, hour.toString().padStart(2, '0') + "h", Rgba(1.0, 0.86, 0.5, 0.85), 11.0)
            }
        }
    }

    private fun polyline(points: List<Horizontal>, color: Rgba, width: Double, dashed: Boolean) {
        var xs = mutableListOf<Double>()
        var ys = mutableListOf<Double>()
        fun flush() {
            if (xs.size > 1) ops += DrawOp.Polyline(xs.toDoubleArray(), ys.toDoubleArray(), color, width, dashed)
            xs = mutableListOf()
            ys = mutableListOf()
        }
        for (h in points) {
            val p = camera.project(h)
            if (p == null || abs(p.first) > 20 * camera.width || abs(p.second) > 20 * camera.height) {
                flush()
                continue
            }
            xs += p.first
            ys += p.second
        }
        flush()
    }

    companion object {
        private val SUN_PATH = Rgba(1.0, 0.78, 0.3, 0.9)
        private val SUN_PATH_BELOW = Rgba(1.0, 0.78, 0.3, 0.35)

        /** 0 in daylight, 1 once the Sun is 18 degrees below the horizon (astronomical night). */
        fun darkness(sunAltitude: Double): Double = ((0.0 - sunAltitude) / 18.0).coerceIn(0.0, 1.0)

        /** Sky colour: blue by day, through twilight purple, to near black at night. */
        fun skyColor(sunAltitude: Double): Rgba {
            val day = Rgba(0.30, 0.53, 0.80)
            val twilight = Rgba(0.20, 0.17, 0.36)
            val night = Rgba(0.02, 0.035, 0.08)
            return when {
                sunAltitude >= 4 -> day
                sunAltitude >= -8 -> mix(twilight, day, (sunAltitude + 8) / 12)
                else -> mix(night, twilight, ((sunAltitude + 18) / 10).coerceIn(0.0, 1.0))
            }
        }

        /** Rough star colour from the B-V colour index (blue-white for hot stars, orange for cool ones). */
        fun starColor(bv: Double): Rgba {
            val t = ((bv + 0.3) / 2.1).coerceIn(0.0, 1.0)
            return mix(Rgba(0.68, 0.78, 1.0), Rgba(1.0, 0.72, 0.45), t)
        }

        private fun mix(a: Rgba, b: Rgba, t: Double) = Rgba(
            a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, a.a + (b.a - a.a) * t,
        )
    }
}
