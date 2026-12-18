@file:OptIn(kotlin.time.ExperimentalTime::class)

package cl.lukascs.desertcompass.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cl.lukascs.desertcompass.astro.DrawOp
import cl.lukascs.desertcompass.astro.Place
import cl.lukascs.desertcompass.astro.Rgba
import cl.lukascs.desertcompass.astro.SkyScene
import cl.lukascs.desertcompass.astro.SunPath
import cl.lukascs.desertcompass.astro.View
import kotlin.time.Clock

val IQUIQUE = Place("Iquique, Chile", -20.2141, -70.1524, -180)

/**
 * The whole app on one screen: the sky, a time-of-day bar and the day's sun times. [sensorView], when given (on a
 * phone, from the compass and tilt sensors), decides where the screen looks; otherwise the user drags.
 */
@Composable
fun DesertCompassScreen(place: Place = IQUIQUE, sensorView: View? = null) {
    var epochMs by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    var dragView by remember { mutableStateOf(View()) }
    val view = sensorView?.copy(fov = dragView.fov) ?: dragView
    val midnight = SunPath.localMidnightOf(epochMs, place)
    val day = remember(midnight, place) { SunPath.day(midnight, place) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        SkyCanvas(place, epochMs, view, onDrag = { dx, dy, w -> dragView = dragView.dragged(dx, dy, w) })
        Column(
            Modifier.align(Alignment.BottomStart).padding(12.dp).width(320.dp)
                .background(Color(0xC8080C1C), RoundedCornerShape(10.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val white = TextStyle(color = Color(0xFFE8ECF8), fontSize = 14.sp)
            BasicText("Desert Compass, ${place.name}", style = white.copy(fontSize = 17.sp))
            BasicText("Local time ${clock(epochMs, place)}", style = white)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("-1 h" to -60, "-10 min" to -10, "+10 min" to 10, "+1 h" to 60).forEach { (label, minutes) ->
                    BasicText(
                        label,
                        style = white,
                        modifier = Modifier.background(Color(0xFF1F2850), RoundedCornerShape(6.dp))
                            .clickable { epochMs += minutes * 60_000L }.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            BasicText("Sunrise ${clock(day.sunriseMs, place)}   Sunset ${clock(day.sunsetMs, place)}", style = white)
            BasicText("Sun highest ${clock(day.noonMs, place)} at ${(day.noonAltitude * 10).toInt() / 10.0}°", style = white)
            BasicText("Fully dark ${clock(day.darkStartMs, place)} to ${clock(day.darkEndMs, place)}", style = white)
        }
    }
}

/** Paints the shared sky scene (the same drawing steps the web page paints on an HTML canvas). */
@Composable
fun SkyCanvas(place: Place, epochMs: Long, view: View, onDrag: (Double, Double, Double) -> Unit) {
    val measurer = rememberTextMeasurer()
    val drag by rememberUpdatedState(onDrag)
    Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures { change, amount ->
                change.consume()
                drag(amount.x.toDouble(), amount.y.toDouble(), size.width.toDouble())
            }
        },
    ) {
        // The scene is laid out in density-independent pixels, so stars and labels keep their size on any screen.
        val pxPerDp = density
        val scene = SkyScene(place, epochMs, view, size.width / pxPerDp.toDouble(), size.height / pxPerDp.toDouble())
        withTransform({ scale(pxPerDp, pxPerDp, pivot = Offset.Zero) }) {
            paint(scene.ops, measurer)
        }
    }
}

private fun Rgba.color() = Color(r.toFloat(), g.toFloat(), b.toFloat(), a.toFloat())

private fun DrawScope.paint(ops: List<DrawOp>, measurer: TextMeasurer) {
    for (op in ops) when (op) {
        is DrawOp.Fill -> drawRect(op.color.color(), size = size / density)
        is DrawOp.Polygon -> drawPath(pathOf(op.xs, op.ys, close = true), op.color.color())
        is DrawOp.Polyline -> drawPath(
            pathOf(op.xs, op.ys, close = false),
            op.color.color(),
            style = Stroke(width = op.width.toFloat(), pathEffect = if (op.dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null),
        )
        is DrawOp.Disc -> drawCircle(op.color.color(), op.radius.toFloat(), Offset(op.x.toFloat(), op.y.toFloat()))
        is DrawOp.Label -> drawText(
            measurer,
            op.text,
            topLeft = Offset(op.x.toFloat(), (op.y - op.size).toFloat()),
            style = TextStyle(color = op.color.color(), fontSize = op.size.sp),
        )
    }
}

private fun pathOf(xs: DoubleArray, ys: DoubleArray, close: Boolean) = Path().apply {
    moveTo(xs[0].toFloat(), ys[0].toFloat())
    for (i in 1 until xs.size) lineTo(xs[i].toFloat(), ys[i].toFloat())
    if (close) close()
}

private fun clock(ms: Long?, place: Place): String {
    if (ms == null) return "none"
    val day = 86_400_000L
    val local = (ms + place.utcOffsetMinutes * 60_000L).mod(day) / 60_000L
    return "${(local / 60).toString().padStart(2, '0')}:${(local % 60).toString().padStart(2, '0')}"
}
