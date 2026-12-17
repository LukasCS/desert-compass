@file:OptIn(kotlin.time.ExperimentalTime::class)

package cl.lukascs.desertcompass

import cl.lukascs.desertcompass.astro.DrawOp
import cl.lukascs.desertcompass.astro.JulianDay
import cl.lukascs.desertcompass.astro.Place
import cl.lukascs.desertcompass.astro.SkyScene
import cl.lukascs.desertcompass.astro.SunDay
import cl.lukascs.desertcompass.astro.SunPath
import cl.lukascs.desertcompass.astro.View
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLButtonElement
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.HTMLSelectElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.events.MouseEvent
import org.w3c.dom.events.WheelEvent
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.time.Clock

/** Places offered in the list. Chilean places use UTC-3, Chile's summer clock (UTC-4 in winter: change the clock list). */
val PRESETS = listOf(
    Place("Iquique, Chile", -20.2141, -70.1524, -180),
    Place("San Pedro de Atacama, Chile", -22.9087, -68.1997, -180),
    Place("Paranal Observatory, Chile", -24.6272, -70.4042, -180),
    Place("Santiago, Chile", -33.4489, -70.6693, -180),
    Place("Quito, Ecuador", -0.1807, -78.4678, -300),
    Place("Reykjavik, Iceland", 64.1466, -21.9426, 0),
    Place("Sydney, Australia", -33.8688, 151.2093, 660),
)

private const val MINUTE = 60_000L
private const val DAY = 86_400_000L

class App {
    private val canvas = document.getElementById("sky") as HTMLCanvasElement
    private val ctx = canvas.getContext("2d") as CanvasRenderingContext2D
    private val placeSel = document.getElementById("place") as HTMLSelectElement
    private val latIn = document.getElementById("lat") as HTMLInputElement
    private val lonIn = document.getElementById("lon") as HTMLInputElement
    private val dateIn = document.getElementById("date") as HTMLInputElement
    private val tzSel = document.getElementById("tz") as HTMLSelectElement
    private val timeIn = document.getElementById("time") as HTMLInputElement
    private val clock = document.getElementById("clock") as HTMLElement
    private val facts = document.getElementById("facts") as HTMLElement
    private val playBtn = document.getElementById("play") as HTMLButtonElement
    private val stateOut = document.getElementById("state") as HTMLElement

    private var place = PRESETS[0]
    private var epochMs = Clock.System.now().toEpochMilliseconds()
    private var view = View(azimuth = 90.0, altitude = 25.0, fov = 100.0)
    private var playing = false
    private var dragging = false
    private var lastX = 0
    private var lastY = 0
    private var redrawQueued = false
    private var dayCache: Pair<Long, SunDay>? = null

    fun start() {
        PRESETS.forEachIndexed { i, p -> placeSel.add(option(p.name, i.toString())) }
        placeSel.add(option("Custom place", "custom"))
        for (m in -720..840 step 30) tzSel.add(option("UTC" + offsetText(m), m.toString()))
        readUrl()
        syncInputs()
        wire()
        resize()
        window.addEventListener("resize", { resize() })
        draw()
    }

    private fun option(text: String, value: String) =
        (document.createElement("option") as org.w3c.dom.HTMLOptionElement).also { it.text = text; it.value = value }

    /** Optional address parameters, used for links and for the automated check: t (ISO UTC), lat, lon, tz (minutes), az, alt, fov. */
    private fun readUrl() {
        val q = window.location.search.removePrefix("?")
        if (q.isEmpty()) return
        val params = q.split('&').mapNotNull { kv ->
            val i = kv.indexOf('=')
            if (i <= 0) null else kv.substring(0, i) to decode(kv.substring(i + 1))
        }.toMap()
        params["t"]?.let { parseIsoUtc(it) }?.let { epochMs = it }
        val lat = params["lat"]?.toDoubleOrNull()
        val lon = params["lon"]?.toDoubleOrNull()
        val tz = params["tz"]?.toIntOrNull()
        if (lat != null && lon != null) {
            val preset = PRESETS.firstOrNull { kotlin.math.abs(it.latitude - lat) < 1e-4 && kotlin.math.abs(it.longitude - lon) < 1e-4 }
            place = if (preset != null && (tz == null || tz == preset.utcOffsetMinutes)) preset
            else Place("Custom place", lat, lon, tz ?: place.utcOffsetMinutes)
        }
        else if (tz != null) place = place.copy(utcOffsetMinutes = tz)
        view = view.copy(
            azimuth = params["az"]?.toDoubleOrNull() ?: view.azimuth,
            altitude = params["alt"]?.toDoubleOrNull() ?: view.altitude,
            fov = params["fov"]?.toDoubleOrNull() ?: view.fov,
        )
    }

    private fun decode(s: String) = s.replace("%3A", ":").replace("%3a", ":").replace("%2B", "+").replace("%2b", "+")

    private fun wire() {
        placeSel.addEventListener("change", {
            val v = placeSel.value
            if (v != "custom") {
                place = PRESETS[v.toInt()]
                syncInputs()
                changed()
            }
        })
        val latLon: (Event) -> Unit = {
            val lat = latIn.value.toDoubleOrNull()
            val lon = lonIn.value.toDoubleOrNull()
            if (lat != null && lon != null && lat in -90.0..90.0 && lon in -180.0..180.0) {
                place = Place("Custom place", lat, lon, place.utcOffsetMinutes)
                placeSel.value = "custom"
                changed()
            }
        }
        latIn.addEventListener("change", latLon)
        lonIn.addEventListener("change", latLon)
        tzSel.addEventListener("change", {
            val localMinutes = localMinutesOfDay()
            val (y, m, d) = localDate()
            place = place.copy(utcOffsetMinutes = tzSel.value.toInt())
            epochMs = SunPath.localMidnight(y, m, d, place) + localMinutes * MINUTE
            changed()
        })
        dateIn.addEventListener("change", {
            val parts = dateIn.value.split('-').mapNotNull { it.toIntOrNull() }
            if (parts.size == 3) {
                epochMs = SunPath.localMidnight(parts[0], parts[1], parts[2], place) + localMinutesOfDay() * MINUTE
                changed()
            }
        })
        timeIn.addEventListener("input", {
            epochMs = SunPath.localMidnightOf(epochMs, place) + (timeIn.value.toIntOrNull() ?: 0) * MINUTE
            changed()
        })
        (document.getElementById("now") as HTMLButtonElement).addEventListener("click", {
            epochMs = Clock.System.now().toEpochMilliseconds()
            changed()
        })
        (document.getElementById("south") as HTMLButtonElement).addEventListener("click", {
            view = view.copy(azimuth = 180.0, altitude = 35.0); changed()
        })
        (document.getElementById("north") as HTMLButtonElement).addEventListener("click", {
            view = view.copy(azimuth = 0.0, altitude = 35.0); changed()
        })
        playBtn.addEventListener("click", {
            playing = !playing
            playBtn.textContent = if (playing) "Pause" else "Play"
            if (playing) tick()
        })

        canvas.addEventListener("pointerdown", { e ->
            val m = e as MouseEvent
            dragging = true
            lastX = m.clientX
            lastY = m.clientY
        })
        window.addEventListener("pointermove", { e ->
            if (!dragging) return@addEventListener
            val m = e as MouseEvent
            view = view.dragged((m.clientX - lastX).toDouble(), (m.clientY - lastY).toDouble(), canvas.clientWidth.toDouble())
            lastX = m.clientX
            lastY = m.clientY
            changed()
        })
        window.addEventListener("pointerup", { dragging = false })
        canvas.addEventListener("wheel", { e ->
            val w = e as WheelEvent
            e.preventDefault()
            view = view.zoomed(exp(w.deltaY / 600.0))
            changed()
        })
        window.addEventListener("keydown", { e ->
            val k = e as KeyboardEvent
            if (document.activeElement != null && document.activeElement != document.body && document.activeElement != canvas) return@addEventListener
            when (k.key) {
                "ArrowLeft" -> view = view.copy(azimuth = (view.azimuth + 355.0) % 360.0)
                "ArrowRight" -> view = view.copy(azimuth = (view.azimuth + 5.0) % 360.0)
                "ArrowUp" -> view = view.copy(altitude = (view.altitude + 5.0).coerceAtMost(90.0))
                "ArrowDown" -> view = view.copy(altitude = (view.altitude - 5.0).coerceAtLeast(-20.0))
                "+", "=" -> view = view.zoomed(0.85)
                "-" -> view = view.zoomed(1.0 / 0.85)
                else -> return@addEventListener
            }
            changed()
        })
    }

    private fun tick() {
        if (!playing) return
        epochMs += 4 * MINUTE
        syncInputs()
        draw()
        window.requestAnimationFrame { tick() }
    }

    private fun changed() {
        syncInputs()
        if (redrawQueued) return
        redrawQueued = true
        window.requestAnimationFrame {
            redrawQueued = false
            draw()
        }
    }

    private fun resize() {
        val dpr = window.devicePixelRatio
        canvas.width = (canvas.clientWidth * dpr).roundToInt()
        canvas.height = (canvas.clientHeight * dpr).roundToInt()
        draw()
    }

    private fun localMinutesOfDay(): Int = ((epochMs - SunPath.localMidnightOf(epochMs, place)) / MINUTE).toInt()

    private fun localDate(): Triple<Int, Int, Int> = civilFromDays((epochMs + place.utcOffsetMinutes * MINUTE).floorDiv(DAY))

    private fun syncInputs() {
        val presetIndex = PRESETS.indexOf(place)
        placeSel.value = if (presetIndex >= 0) presetIndex.toString() else "custom"
        latIn.value = place.latitude.toString()
        lonIn.value = place.longitude.toString()
        tzSel.value = place.utcOffsetMinutes.toString()
        val (y, m, d) = localDate()
        dateIn.value = "$y-${pad(m)}-${pad(d)}"
        val minutes = localMinutesOfDay()
        timeIn.value = minutes.toString()
        clock.textContent = "${pad(minutes / 60)}:${pad(minutes % 60)} (UTC${offsetText(place.utcOffsetMinutes)})"
    }

    private fun sunDay(): SunDay {
        val midnight = SunPath.localMidnightOf(epochMs, place)
        val key = midnight * 31 + (place.latitude * 1e4).toLong() * 7 + (place.longitude * 1e4).toLong()
        dayCache?.let { if (it.first == key) return it.second }
        val d = SunPath.day(midnight, place)
        dayCache = key to d
        return d
    }

    fun draw() {
        val dpr = window.devicePixelRatio
        val w = canvas.width / dpr
        val h = canvas.height / dpr
        if (w <= 0 || h <= 0) return
        val scene = SkyScene(place, epochMs, view, w, h)
        ctx.setTransform(dpr, 0.0, 0.0, dpr, 0.0, 0.0)
        Painter(ctx, w, h).paint(scene.ops)
        val day = sunDay()
        val s = scene.summary
        facts.innerHTML = listOf(
            "Sun now" to "azimuth ${fmt(s.sunAzimuth, 1)}°, altitude ${fmt(s.sunApparentAltitude, 1)}°",
            "Sunrise" to timeText(day.sunriseMs),
            "Sun highest" to "${timeText(day.noonMs)} at ${fmt(day.noonAltitude, 1)}°",
            "Sunset" to timeText(day.sunsetMs),
            "Fully dark" to if (day.darkStartMs == null && day.darkEndMs == null) "not tonight" else "after ${timeText(day.darkStartMs)}, until ${timeText(day.darkEndMs)}",
            "Stars up" to "${s.starsAboveHorizon} of 1,630 (${s.starsDrawn} in view)",
            "Looking" to "azimuth ${fmt(view.azimuth, 0)}°, altitude ${fmt(view.altitude, 0)}°, view ${fmt(view.fov, 0)}° wide",
        ).joinToString("") { (k, v) -> "<dt>$k</dt><dd>$v</dd>" }
        stateOut.textContent = buildString {
            append("{\"ready\":true")
            append(",\"epochMs\":").append(epochMs)
            append(",\"lat\":").append(place.latitude).append(",\"lon\":").append(place.longitude)
            append(",\"utcOffsetMinutes\":").append(place.utcOffsetMinutes)
            append(",\"viewAz\":").append(view.azimuth).append(",\"viewAlt\":").append(view.altitude).append(",\"fov\":").append(view.fov)
            append(",\"sunAz\":").append(s.sunAzimuth).append(",\"sunAlt\":").append(s.sunAltitude)
            append(",\"starsAbove\":").append(s.starsAboveHorizon).append(",\"starsDrawn\":").append(s.starsDrawn)
            append(",\"sunriseMs\":").append(day.sunriseMs ?: -1).append(",\"sunsetMs\":").append(day.sunsetMs ?: -1)
            append(",\"ops\":").append(scene.ops.size)
            append("}")
        }
    }

    private fun timeText(ms: Long?): String {
        if (ms == null) return "none"
        val local = (ms + place.utcOffsetMinutes * MINUTE).mod(DAY) / MINUTE
        return "${pad((local / 60).toInt())}:${pad((local % 60).toInt())}"
    }
}

/** Paints the scene's drawing steps on an HTML canvas. */
class Painter(private val ctx: CanvasRenderingContext2D, private val w: Double, private val h: Double) {
    fun paint(ops: List<DrawOp>) {
        for (op in ops) when (op) {
            is DrawOp.Fill -> {
                ctx.fillStyle = op.color.css().toJsString()
                ctx.fillRect(0.0, 0.0, w, h)
            }
            is DrawOp.Polygon -> {
                ctx.beginPath()
                ctx.moveTo(op.xs[0], op.ys[0])
                for (i in 1 until op.xs.size) ctx.lineTo(op.xs[i], op.ys[i])
                ctx.closePath()
                ctx.fillStyle = op.color.css().toJsString()
                ctx.fill()
                ctx.strokeStyle = op.color.css().toJsString()
                ctx.lineWidth = 1.0
                ctx.stroke()
            }
            is DrawOp.Polyline -> {
                ctx.beginPath()
                ctx.moveTo(op.xs[0], op.ys[0])
                for (i in 1 until op.xs.size) ctx.lineTo(op.xs[i], op.ys[i])
                ctx.strokeStyle = op.color.css().toJsString()
                ctx.lineWidth = op.width
                ctx.setLineDash(if (op.dashed) DASH else NO_DASH)
                ctx.stroke()
                ctx.setLineDash(NO_DASH)
            }
            is DrawOp.Disc -> {
                ctx.beginPath()
                ctx.arc(op.x, op.y, op.radius, 0.0, 2 * kotlin.math.PI)
                ctx.fillStyle = op.color.css().toJsString()
                ctx.fill()
            }
            is DrawOp.Label -> {
                ctx.font = "${op.size.toInt()}px system-ui, sans-serif"
                ctx.fillStyle = op.color.css().toJsString()
                ctx.fillText(op.text, op.x, op.y)
            }
        }
    }

    private companion object {
        val DASH: JsArray<JsNumber> = listOf(6.0, 6.0).map { it.toJsNumber() }.toJsArray()
        val NO_DASH: JsArray<JsNumber> = emptyList<JsNumber>().toJsArray()
    }
}

fun pad(n: Int) = n.toString().padStart(2, '0')

fun fmt(v: Double, decimals: Int): String {
    var f = 1.0
    repeat(decimals) { f *= 10 }
    val r = (v * f).roundToInt() / f
    return if (decimals == 0) r.roundToInt().toString() else r.toString()
}

fun offsetText(minutes: Int): String {
    val sign = if (minutes < 0) "\u2212" else "+"
    val a = kotlin.math.abs(minutes)
    return if (a % 60 == 0) "$sign${a / 60}" else "$sign${a / 60}:${pad(a % 60)}"
}

/** Calendar date for a count of days since 1970-01-01 (Howard Hinnant's civil_from_days). */
fun civilFromDays(days: Long): Triple<Int, Int, Int> {
    val z = days + 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    return Triple((if (m <= 2) y + 1 else y).toInt(), m.toInt(), d.toInt())
}

/** Reads "2027-01-16T02:30Z" or "2027-01-16T02:30:00Z" as UTC. */
fun parseIsoUtc(s: String): Long? {
    val m = Regex("""(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?Z?""").matchEntire(s.trim()) ?: return null
    val g = m.groupValues
    val jd = JulianDay.fromCalendar(g[1].toInt(), g[2].toInt(), g[3].toDouble())
    val sec = g[4].toInt() * 3600 + g[5].toInt() * 60 + (g[6].ifEmpty { "0" }).toInt()
    return JulianDay.toEpochMillis(jd) + sec * 1000L
}

fun main() {
    App().start()
}
