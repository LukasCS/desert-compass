package cl.lukascs.desertcompass.astro

import kotlin.math.PI
import kotlin.math.floor

/** Degrees to radians. */
internal fun Double.rad(): Double = this * PI / 180.0

/** Radians to degrees. */
internal fun Double.deg(): Double = this * 180.0 / PI

/** Brings an angle in degrees into the range 0 (inclusive) to 360 (exclusive). */
fun normDeg(a: Double): Double {
    val r = a - 360.0 * floor(a / 360.0)
    return if (r >= 360.0) 0.0 else r
}

/** Brings an angle in degrees into the range -180 to 180. */
fun signedDeg(a: Double): Double {
    val r = normDeg(a)
    return if (r > 180.0) r - 360.0 else r
}

/** Hours, minutes, seconds to degrees (15 degrees per hour). */
fun hmsToDeg(h: Int, m: Int, s: Double): Double = 15.0 * (h + m / 60.0 + s / 3600.0)

/** Degrees, minutes, seconds to degrees; the sign of the result is negative when [negative] is true. */
fun dmsToDeg(negative: Boolean, d: Int, m: Int, s: Double): Double {
    val v = d + m / 60.0 + s / 3600.0
    return if (negative) -v else v
}
