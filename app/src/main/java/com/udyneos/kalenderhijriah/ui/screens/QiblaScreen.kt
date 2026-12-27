package com.udyneos.kalenderhijriah.ui.screens

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.cityNamed
import com.udyneos.kalenderhijriah.domain.qiblaBearing
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import kotlin.math.roundToInt

/** Asumsi HP dipegang datar dalam posisi potret. */
@Composable
fun QiblaCard(ui: UiState) {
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
    val needle = remember { Animatable(0f) }
    // Ambil putaran terpendek supaya jarum tidak berputar balik di 359° ke 0°.
    val target = qibla - (azimuth ?: 0f)
    LaunchedEffect(target) {
        val delta = ((target - needle.value) % 360f + 540f) % 360f - 180f
        needle.animateTo(needle.value + delta, Motion.main())
    }
    val primary = MaterialTheme.colorScheme.primary
    val ring = MaterialTheme.colorScheme.outline

    Section("Arah Kiblat") {
        Text("${qibla.roundToInt()}° dari utara, dihitung dari ${city.name}", style = MaterialTheme.typography.labelLarge, color = primary)
        Box(Modifier.fillMaxWidth(), Alignment.Center) {
            Box(Modifier.size(176.dp), Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2 - 4.dp.toPx()
                    drawCircle(ring, r, style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx()))))
                }
                Icon(
                    AppIcons.Kiblat, "Arah kiblat",
                    Modifier.size(80.dp).graphicsLayer { rotationZ = needle.value },
                    tint = primary,
                )
            }
        }
        Text(
            when {
                sensor == null -> "HP ini tidak punya sensor kompas. Pakai derajat di atas; bagian atas lingkaran dianggap utara."
                accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "Akurasi rendah. Gerakkan HP membentuk angka 8 untuk kalibrasi."
                else -> "Letakkan HP mendatar, jauh dari logam. Putar badan sampai panah menunjuk ke atas."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun QiblaScreen(ui: UiState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { QiblaCard(ui) }
}
