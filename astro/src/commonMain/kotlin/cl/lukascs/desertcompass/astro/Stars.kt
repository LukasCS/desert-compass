package cl.lukascs.desertcompass.astro

/**
 * A star from the Yale Bright Star Catalogue, 5th revised edition (Hoffleit and Warren, 1991; NASA Astronomical
 * Data Center catalogue V/50), which is in the public domain. Positions are J2000.0, proper motions in arcseconds
 * per year (right ascension component already multiplied by cos(declination)).
 */
data class Star(
    val hr: Int,
    val ra: Double,
    val dec: Double,
    val pmRa: Double,
    val pmDec: Double,
    val vmag: Double,
    val bv: Double,
    val name: String,
)

object BrightStars {
    /** Every star in the bundled extract (all catalogue stars of magnitude 5.0 or brighter). */
    val all: List<Star> by lazy { parse(StarData.chunks.joinToString("")) }

    internal fun parse(text: String): List<Star> = text.lineSequence()
        .filter { it.isNotBlank() }
        .map { line ->
            val f = line.split('|')
            Star(
                hr = f[0].toInt(),
                ra = f[1].toDouble(),
                dec = f[2].toDouble(),
                pmRa = f[3].toDouble(),
                pmDec = f[4].toDouble(),
                vmag = f[5].toDouble(),
                bv = f[6].toDouble(),
                name = f[7],
            )
        }
        .toList()
}
