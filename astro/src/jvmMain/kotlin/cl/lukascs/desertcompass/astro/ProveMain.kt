package cl.lukascs.desertcompass.astro

import java.io.File
import kotlin.math.abs
import kotlin.math.max

/**
 * Compares this app's Sun position with a reference CSV (epoch_ms, azimuth_deg, altitude_deg) made by
 * tools/reference_sun.py, and prints the worst and typical differences. Run by tools/prove.py.
 *
 * Arguments: CSV path, latitude, longitude
 */
fun main(args: Array<String>) {
    val place = Place("reference", args[1].toDouble(), args[2].toDouble(), 0)
    var n = 0
    var worstAz = 0.0
    var worstAlt = 0.0
    var sumAlt = 0.0
    var worstAngle = 0.0
    File(args[0]).useLines { lines ->
        lines.drop(1).forEach { line ->
            val (ms, az, alt) = line.split(',')
            val h = SunPath.sunAt(ms.toLong(), place)
            val dAlt = abs(h.altitude - alt.toDouble())
            // Azimuth error matters less near the zenith, so also report the angle between the two directions.
            val a = Camera.unit(h.azimuth, h.altitude)
            val b = Camera.unit(az.toDouble(), alt.toDouble())
            val angle = Math.toDegrees(Math.acos((a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).coerceIn(-1.0, 1.0)))
            if (alt.toDouble() > 0) worstAz = max(worstAz, abs(signedDeg(h.azimuth - az.toDouble())))
            worstAlt = max(worstAlt, dAlt)
            worstAngle = max(worstAngle, angle)
            sumAlt += dAlt
            n++
        }
    }
    println("""{"moments": $n, "worstAngleDeg": $worstAngle, "worstAltitudeDeg": $worstAlt, "meanAltitudeDeg": ${sumAlt / n}, "worstAzimuthWhenUpDeg": $worstAz}""")
}
