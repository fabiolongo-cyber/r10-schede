package it.r10schede.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Matrice di rotazione del telefono (dispositivo → est/nord/alto magnetici), già smussata. */
class OrientationReading(val matrix: FloatArray, val unreliable: Boolean)

/**
 * Orientamento completo del telefono dal sensore "vettore di rotazione", per il mirino del cielo.
 * Lo stato cambia molte volte al secondo: va letto solo dove serve (nel disegno), per non ricomporre tutta la schermata.
 * Resta null se il telefono non ha il sensore.
 */
@Composable
fun rememberOrientation(): State<OrientationReading?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<OrientationReading?>(null) }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sm == null || sensor == null) return@DisposableEffect onDispose { }
        val raw = FloatArray(9)
        val smooth = FloatArray(9)
        var started = false
        var unreliable = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = if (e.values.size > 4) e.values.copyOf(4) else e.values
                SensorManager.getRotationMatrixFromVector(raw, v)
                if (!started) {
                    raw.copyInto(smooth); started = true
                } else {
                    for (i in 0 until 9) smooth[i] += 0.18f * (raw[i] - smooth[i])
                }
                state.value = OrientationReading(smooth.copyOf(), unreliable)
            }

            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
                unreliable = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE || accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
            }
        }
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }
    return state
}

/** Ottica della fotocamera posteriore principale: focale (mm) e lati del sensore (mm, lungo e corto). */
data class CameraOptics(val focalMm: Double, val sensorLongMm: Double, val sensorShortMm: Double)

fun backCameraOptics(context: Context): CameraOptics? = runCatching {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    for (id in cm.cameraIdList) {
        val ch = cm.getCameraCharacteristics(id)
        if (ch.get(CameraCharacteristics.LENS_FACING) != CameraCharacteristics.LENS_FACING_BACK) continue
        val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.minOrNull() ?: continue
        val size = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: continue
        return@runCatching CameraOptics(
            focal.toDouble(),
            maxOf(size.width, size.height).toDouble(),
            minOf(size.width, size.height).toDouble(),
        )
    }
    null
}.getOrNull()

fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
