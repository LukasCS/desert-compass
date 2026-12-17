package cl.lukascs.desertcompass.android

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import cl.lukascs.desertcompass.astro.View
import cl.lukascs.desertcompass.astro.normDeg
import cl.lukascs.desertcompass.compose.DesertCompassScreen
import kotlin.math.asin
import kotlin.math.atan2

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DesertCompassScreen(sensorView = rememberPointedView())
        }
    }
}

/**
 * Where the back of the phone points, from the rotation-vector sensor (compass plus tilt). Hold the phone up and
 * the screen shows that part of the sky. Azimuth is magnetic: near Iquique magnetic north is a few degrees from true
 * north, which this first version does not correct. Returns null when the phone has no such sensor; the user
 * then drags as in the browser.
 */
@Composable
fun rememberPointedView(): View? {
    val context = LocalContext.current
    var view by remember { mutableStateOf<View?>(null) }
    DisposableEffect(context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val matrix = FloatArray(9)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                // The rotation matrix turns phone axes into world axes (x east, y north, z up). The back camera
                // looks along the phone's -z axis, so its direction in the world is minus the third column.
                val east = -matrix[2].toDouble()
                val north = -matrix[5].toDouble()
                val up = -matrix[8].toDouble()
                val azimuth = normDeg(Math.toDegrees(atan2(east, north)))
                val altitude = Math.toDegrees(asin(up.coerceIn(-1.0, 1.0)))
                view = View(azimuth = azimuth, altitude = altitude.coerceIn(-20.0, 90.0), fov = 70.0)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { manager.unregisterListener(listener) }
    }
    return view
}
