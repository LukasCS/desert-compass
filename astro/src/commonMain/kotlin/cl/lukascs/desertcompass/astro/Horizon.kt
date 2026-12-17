package cl.lukascs.desertcompass.astro

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** A place on Earth. Latitude north positive, longitude east positive, both in degrees. */
data class Place(val name: String, val latitude: Double, val longitude: Double, val utcOffsetMinutes: Int)

/** Direction in the local sky. Azimuth in degrees from north through east; altitude above the horizon in degrees. */
data class Horizontal(val azimuth: Double, val altitude: Double)

object Horizon {
    /**
     * Equatorial to horizontal coordinates, Meeus formulas 13.5 and 13.6. Meeus counts azimuth from the south;
     * here it is turned to count from the north, as a compass does.
     *
     * @param siderealGreenwich apparent sidereal time at Greenwich in degrees
     */
    fun fromEquatorial(ra: Double, dec: Double, latitude: Double, longitude: Double, siderealGreenwich: Double): Horizontal {
        val h = (siderealGreenwich + longitude - ra).rad()
        val phi = latitude.rad()
        val d = dec.rad()
        val aFromSouth = atan2(sin(h), cos(h) * sin(phi) - tan(d) * cos(phi)).deg()
        val alt = asin(sin(phi) * sin(d) + cos(phi) * cos(d) * cos(h)).deg()
        return Horizontal(normDeg(aFromSouth + 180.0), alt)
    }

    /**
     * Atmospheric refraction in degrees for a true (airless) altitude in degrees, Saemundsson's formula
     * (Meeus formula 16.4) for 10 degrees Celsius and 1010 millibar. Below -1 degree it returns 0.
     */
    fun refraction(trueAltitude: Double): Double {
        if (trueAltitude < -1.0) return 0.0
        val arcmin = 1.02 / tan((trueAltitude + 10.3 / (trueAltitude + 5.11)).rad())
        return arcmin / 60.0
    }
}
