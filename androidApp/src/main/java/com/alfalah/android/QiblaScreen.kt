package com.alfalah.android

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface.ROTATION_90
import android.view.Surface.ROTATION_180
import android.view.Surface.ROTATION_270
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.alfalah.core.AppText
import com.alfalah.core.PrayerCalendar
import com.alfalah.core.PrayerLocation
import com.alfalah.core.headingDifference
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun QiblaScreen(
    calendar: PrayerCalendar?,
    heading: Double?,
    text: AppText,
    chooseLocation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (calendar == null) {
        LocationRequired(text, chooseLocation, modifier)
        return
    }
    val bearing = remember(calendar) { calendar.qibla() }
    val aligned = heading != null && abs(headingDifference(bearing, heading)) <= 5
    BoxWithConstraints(modifier.fillMaxSize()) {
        Layout(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight).padding(horizontal = 20.dp, vertical = 16.dp),
            content = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrayerLocationButton(locationLabel(calendar.location, text), onClick = chooseLocation)
                    Icon(painterResource(R.drawable.ic_kaaba), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                }
                CompassFace(bearing, heading ?: 0.0, text, Modifier.widthIn(max = 350.dp).fillMaxWidth().aspectRatio(1f))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("${bearing.roundToInt() % 360}°", style = MaterialTheme.typography.displaySmall)
                    Text(text.get("trueNorth"), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    Text(
                        text.get(if (aligned) "aligned" else if (heading == null) "compassUnavailable" else "compassGuide"),
                        textAlign = TextAlign.Center,
                        color = if (aligned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    QiblaAlignmentCheck(aligned)
                }
            },
        ) { children, constraints ->
            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val (location, compass, status) = children.map { it.measure(childConstraints) }
            val gap = 10.dp.roundToPx()
            val sideHeight = maxOf(location.height, status.height) + gap
            val height = constraints.constrainHeight(compass.height + sideHeight * 2)
            val width = constraints.maxWidth
            val compassY = (height - compass.height) / 2
            layout(width, height) {
                location.placeRelative((width - location.width) / 2, compassY - gap - location.height)
                compass.placeRelative((width - compass.width) / 2, compassY)
                status.placeRelative((width - status.width) / 2, compassY + compass.height + gap)
            }
        }
    }
}

@Composable
private fun QiblaAlignmentCheck(aligned: Boolean) {
    Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = aligned,
            enter = fadeIn() + scaleIn(initialScale = 0.55f),
            exit = fadeOut(),
        ) {
            Icon(
                painterResource(R.drawable.ic_qibla_aligned),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun CompassFace(bearing: Double, heading: Double, text: AppText, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val measure = rememberTextMeasurer()
    val directionStyle = TextStyle(color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    val cardinals = listOf("north", "east", "south", "west").map { measure.measure(text.get(it), directionStyle) }
    Canvas(modifier) {
        val radius = size.minDimension * .47f
        drawCircle(colors.surfaceContainer, radius)
        drawCircle(colors.outlineVariant, radius, style = Stroke(1.dp.toPx()))
        fun point(degrees: Double, distance: Float): Offset {
            val radians = degrees * Math.PI / 180
            return center + Offset((sin(radians) * distance).toFloat(), (-cos(radians) * distance).toFloat())
        }
        for (tick in 0 until 72) {
            val angle = tick * 5.0 - heading
            val quarter = tick % 18 == 0
            drawLine(
                if (quarter) colors.primary else colors.outline,
                start = point(angle, radius * if (quarter) .84f else .91f),
                end = point(angle, radius * .97f),
                strokeWidth = if (quarter) 2.dp.toPx() else 1.dp.toPx(),
            )
        }
        cardinals.forEachIndexed { index, label ->
            val anchor = point(index * 90.0 - heading, radius * .71f)
            drawText(label, topLeft = anchor - Offset(label.size.width / 2f, label.size.height / 2f))
        }
        rotate(headingDifference(bearing, heading).toFloat()) {
            val pointer = Path().apply {
                moveTo(center.x, center.y - radius * .61f)
                lineTo(center.x + radius * .16f, center.y + radius * .35f)
                lineTo(center.x, center.y + radius * .14f)
                lineTo(center.x - radius * .16f, center.y + radius * .35f)
                close()
            }
            drawPath(pointer, colors.primary)
            drawCircle(colors.secondary, 4.dp.toPx())
        }
    }
}

@Composable
internal fun rememberCompass(activity: MainActivity, location: PrayerLocation?): Double? {
    val display = LocalView.current.display
    var heading by remember(location) { mutableStateOf<Double?>(null) }
    DisposableEffect(activity, display, location) {
        val sensors = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotation = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val declination = location?.let {
            GeomagneticField(it.latitude.toFloat(), it.longitude.toFloat(), 0f, System.currentTimeMillis()).declination
        } ?: 0f
        val matrix = FloatArray(9)
        val adjustedMatrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE) {
                    heading = null
                    return
                }
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                val (x, y) = when (display?.rotation) {
                    ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(matrix, x, y, adjustedMatrix)
                SensorManager.getOrientation(adjustedMatrix, orientation)
                heading = (Math.toDegrees(orientation[0].toDouble()) + declination + 360) % 360
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && location != null && rotation != null) {
                sensors.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
            }
            if (event == Lifecycle.Event.ON_PAUSE) sensors.unregisterListener(listener)
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            sensors.unregisterListener(listener)
        }
    }
    return heading
}
