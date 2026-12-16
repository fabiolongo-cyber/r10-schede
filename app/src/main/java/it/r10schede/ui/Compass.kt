package it.r10schede.ui

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import it.r10schede.calc.SunMoon
import kotlin.math.abs

/** Direzione del telefono in gradi dal nord geografico; [unreliable] se la bussola va calibrata. */
data class CompassReading(val heading: Double, val unreliable: Boolean)

/**
 * Bussola dai sensori del telefono (vettore di rotazione), corretta con la declinazione magnetica del luogo.
 * Con il telefono in piano indica dove punta la parte alta; tenuto in verticale, dove guarda la fotocamera.
 * Restituisce null se il telefono non ha i sensori necessari (o prima della prima lettura).
 */
@Composable
fun rememberCompass(lat: Double, lon: Double): State<CompassReading?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<CompassReading?>(null) }
    DisposableEffect(lat, lon) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || sensor == null) return@DisposableEffect onDispose { }

        val declination = GeomagneticField(lat.toFloat(), lon.toFloat(), 0f, System.currentTimeMillis()).declination
        val r = FloatArray(9)
        val remapped = FloatArray(9)
        val orientation = FloatArray(3)
        var unreliable = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(r, e.values)
                // r[8] è la componente verticale dell'asse Z del telefono: vicino a 0 = telefono in verticale
                val m = if (abs(r[8]) < 0.6f) {
                    SensorManager.remapCoordinateSystem(r, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped)
                    remapped
                } else r
                SensorManager.getOrientation(m, orientation)
                val az = ((Math.toDegrees(orientation[0].toDouble()) + declination) % 360 + 360) % 360
                val prev = state.value
                val smooth = if (prev == null) az else SunMoon.smoothAngle(prev.heading, az, 0.15)
                state.value = CompassReading(smooth, unreliable)
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
                unreliable = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
            }
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }
    return state
}
