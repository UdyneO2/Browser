package com.udyneos.kalenderhijriah.ui.screens

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.cityNamed
import com.udyneos.kalenderhijriah.domain.qiblaBearing
import com.udyneos.kalenderhijriah.ui.UiState
import kotlin.math.roundToInt

/** Asumsi HP dipegang datar dalam posisi potret. */
@Composable
fun QiblaScreen(ui: UiState) {
    val context = LocalContext.current
    val city = cityNamed(ui.settings.city)
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }
    var azimuth by remember { mutableStateOf<Float?>(null) }
    var accuracy by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_HIGH) }

    DisposableEffect(city) {
        val declination = GeomagneticField(
            city.latitude.toFloat(), city.longitude.toFloat(), 0f, System.currentTimeMillis(),
        ).declination
        val listener = object : SensorEventListener {
            private val matrix = FloatArray(9)
            private val orientation = FloatArray(3)

            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, orientation)
                azimuth = (Math.toDegrees(orientation[0].toDouble()).toFloat() + declination + 360f) % 360f
            }

            override fun onAccuracyChanged(changed: Sensor?, value: Int) {
                accuracy = value
            }
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }

    val qibla = qiblaBearing(city.latitude, city.longitude).toFloat()
    val primary = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        Text("Arah kiblat", style = MaterialTheme.typography.headlineMedium)
        Text("${qibla.roundToInt()}° dari utara, dihitung dari ${city.name}")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val r = size.minDimension / 2 - 8.dp.toPx()
            drawCircle(ring, r, style = Stroke(4.dp.toPx()))
            drawLine(ring, Offset(center.x, center.y - r), Offset(center.x, center.y - r + 24.dp.toPx()), 8.dp.toPx())
            rotate(qibla - (azimuth ?: 0f)) {
                drawLine(primary, center, Offset(center.x, center.y - r * 0.8f), 10.dp.toPx(), StrokeCap.Round)
                drawCircle(primary, 16.dp.toPx(), Offset(center.x, center.y - r * 0.8f))
            }
        }
        Text(
            when {
                sensor == null -> "HP ini tidak punya sensor kompas. Arahkan manual memakai derajat di atas; garis atas lingkaran dianggap utara."
                accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW ->
                    "Akurasi rendah. Gerakkan HP membentuk angka 8 beberapa kali."
                else -> "Letakkan HP mendatar, jauh dari benda logam. Putar badan sampai jarum menunjuk ke atas."
            },
        )
    }
}
