
package com.example.kar_manual_controller

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val Background = Color(0xFF101419)
private val Panel = Color(0xFF1B222A)
private val Accent = Color(0xFF36D6B0)
private val Muted = Color(0xFF89949F)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor =
            android.graphics.Color.rgb(16, 20, 25)

        window.navigationBarColor =
            android.graphics.Color.rgb(16, 20, 25)

        setContent {
            MaterialTheme {
                ControllerScreen()
            }
        }
    }
}

@Composable
fun ControllerScreen() {

    var steering by remember { mutableFloatStateOf(0f) }
    var throttle by remember { mutableFloatStateOf(0f) }

    var connected by remember { mutableStateOf(false) }

    var connectionStatus by remember {
        mutableStateOf("Disconnected")
    }

    val carWebSocket = remember {
        CarWebSocket { message ->

            connectionStatus = message

            connected =
                message.contains("connected", ignoreCase = true) &&
                        !message.contains("disconnected", ignoreCase = true)
        }
    }

    DisposableEffect(carWebSocket) {
        onDispose {
            carWebSocket.shutdown()
        }
    }

    val servoAngle = 80f + (steering / 540f) * 30f

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
        color = Background
    ) {
        // Measure the actual space available after Android applies display scaling.
        // All adaptive dimensions below are based on this window's dp constraints.
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val horizontalPadding = (maxWidth * 0.02f).coerceIn(6.dp, 16.dp)
            val columnGap = (maxWidth * 0.018f).coerceIn(6.dp, 16.dp)
            val panelPadding = (maxWidth * 0.018f).coerceIn(8.dp, 15.dp)
            val panelSpacing = (maxHeight * 0.035f).coerceIn(6.dp, 14.dp)
            val vehicleIconSize = minOf(maxHeight * 0.29f, maxWidth * 0.13f)
                .coerceIn(64.dp, 112.dp)
            val throttleTrackWidth = (maxWidth * 0.06f).coerceIn(44.dp, 66.dp)
            val brakeButtonHeight = (maxHeight * 0.14f).coerceIn(42.dp, 56.dp)
            val connectButtonHeight = (maxHeight * 0.12f).coerceIn(38.dp, 48.dp)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(columnGap)
            ) {

            // =================================
            // LEFT: STEERING
            // =================================

            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight(),

                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {

                Text(
                    "STEERING",
                    color = Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                // Keep the wheel inside the space left after the heading and
                // readouts have been measured. This prevents it from growing
                // over the STEERING label when Android display scaling changes.
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val wheelSize = minOf(maxWidth, maxHeight)

                    SteeringWheel(
                        angle = steering,
                        onAngleChange = {
                            steering = it
                            carWebSocket.sendSteering(it)
                        },
                        modifier = Modifier.size(wheelSize)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {

                    Text(
                        "LEFT",
                        color = Muted,
                        fontSize = 11.sp
                    )

                    Text(
                        "${steering.toInt()}°",
                        color = Accent,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "RIGHT",
                        color = Muted,
                        fontSize = 11.sp
                    )
                }

                Text(
                    "Servo: ${servoAngle.toInt()}°",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }

            // =================================
            // MIDDLE: VEHICLE STATUS
            // =================================

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Panel)
                    .verticalScroll(rememberScrollState())
                    .padding(panelPadding),

                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(panelSpacing)
            ) {

                Text(
                    "K.A.R. CONTROL",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )

                // Vehicle icon and mode

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {

                    Canvas(
                        modifier = Modifier.size(vehicleIconSize)
                    ) {

                        val cx = size.width / 2
                        val cy = size.height / 2

                        drawCircle(
                            color = Color(0xFF303B45),
                            radius = size.minDimension * 0.43f
                        )

                        drawCircle(
                            color = Accent,
                            radius = size.minDimension * 0.30f,
                            style = Stroke(3.dp.toPx())
                        )

                        drawLine(
                            Accent,
                            Offset(cx, cy - size.minDimension * 0.22f),
                            Offset(cx, cy + size.minDimension * 0.22f),
                            strokeWidth = size.minDimension * 0.043f
                        )

                        drawLine(
                            Accent,
                            Offset(cx - size.minDimension * 0.22f, cy),
                            Offset(cx + size.minDimension * 0.22f, cy),
                            strokeWidth = size.minDimension * 0.043f
                        )
                    }

                    Text(
                        "MANUAL MODE",
                        color = Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Connection status and button

                Column(
                    modifier = Modifier.fillMaxWidth(),

                    horizontalAlignment = Alignment.CenterHorizontally,

                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {

                    Text(
                        "CONNECTION",
                        color = Muted,
                        fontSize = 11.sp
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {

                        Canvas(
                            modifier = Modifier.size(9.dp)
                        ) {
                            drawCircle(
                                if (connected) Accent else Color.Gray
                            )
                        }

                        Text(
                            text = if (connected) {
                                "CONNECTED"
                            } else {
                                "DISCONNECTED"
                            },

                            color = if (connected) {
                                Accent
                            } else {
                                Color.LightGray
                            },

                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Additional connection information

                    Text(
                        text = connectionStatus,
                        color = Muted,
                        fontSize = 10.sp,
                        maxLines = 1
                    )

                    // =================================
                    // CUSTOM CONNECT / DISCONNECT BUTTON
                    // =================================

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(connectButtonHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Accent)
                            .clickable {

                                if (connected) {

                                    carWebSocket.disconnect()

                                    throttle = 0f
                                    steering = 0f

                                } else {

                                    connectionStatus = "Searching..."

                                    carWebSocket.discoverAndConnect()
                                }
                            },

                        contentAlignment = Alignment.Center
                    ) {

                        Text(
                            text = if (connected) {
                                "DISCONNECT"
                            } else {
                                "CONNECT"
                            },

                            color = Color(0xFF101419),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Text(
                    "Wi-Fi controller",
                    color = Muted,
                    fontSize = 10.sp
                )
            }

            // =================================
            // RIGHT: THROTTLE AND BRAKE
            // =================================

            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),

                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {

                Text(
                    "THROTTLE",
                    color = Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        Text(
                            "${throttle.toInt()}%",
                            color = Accent,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        VerticalThrottle(
                            value = throttle,
                            onValueChange = {
                                throttle = it
                                carWebSocket.sendThrottle(it)
                            },

                            modifier = Modifier
                                .fillMaxHeight(0.75f)
                                .width(throttleTrackWidth)
                        )

                        Text(
                            "0%",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                }

                // BRAKE BUTTON

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(brakeButtonHeight)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFD94848))
                        .clickable {

                            throttle = 0f
                            carWebSocket.brake()
                        },

                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        "BRAKE",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            } // BoxWithConstraints
        }
    }
}

// =====================================
// STEERING WHEEL
// =====================================

@Composable
fun SteeringWheel(
    angle: Float,
    onAngleChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {

    val scope = rememberCoroutineScope()

    val latestAngle by rememberUpdatedState(angle)

    val latestOnAngleChange by rememberUpdatedState(onAngleChange)

    var rotation by remember {
        mutableFloatStateOf(angle)
    }

    var returnJob by remember {
        mutableStateOf<Job?>(null)
    }

    Canvas(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {

                awaitEachGesture {

                    val down = awaitFirstDown()

                    returnJob?.cancel()

                    rotation = latestAngle

                    val center = Offset(
                        size.width / 2f,
                        size.height / 2f
                    )

                    var previousAngle = atan2(
                        down.position.y - center.y,
                        down.position.x - center.x
                    )

                    val minRadius = minOf(
                        size.width,
                        size.height
                    ) * 0.15f

                    down.consume()

                    while (true) {

                        val event = awaitPointerEvent()

                        val change = event.changes.firstOrNull {
                            it.id == down.id
                        } ?: break

                        if (!change.pressed) break

                        val dx = change.position.x - center.x
                        val dy = change.position.y - center.y

                        val distance = kotlin.math.hypot(dx, dy)

                        if (distance > minRadius) {

                            val currentAngle = atan2(dy, dx)

                            var delta = Math.toDegrees(
                                (currentAngle - previousAngle).toDouble()
                            ).toFloat()

                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f

                            rotation = (
                                    rotation + delta
                                    ).coerceIn(-540f, 540f)

                            latestOnAngleChange(rotation)

                            previousAngle = currentAngle
                        }

                        change.consume()
                    }

                    // Return smoothly to centre

                    val startValue = rotation

                    returnJob = scope.launch {

                        animate(
                            initialValue = startValue,
                            targetValue = 0f,
                            animationSpec = tween(500)
                        ) { value, _ ->

                            rotation = value
                            latestOnAngleChange(value)
                        }

                        rotation = 0f
                        latestOnAngleChange(0f)
                    }
                }
            }
    ) {

        val center = Offset(
            size.width / 2f,
            size.height / 2f
        )

        val radius = size.minDimension * 0.39f

        // Outer steering wheel

        drawCircle(
            color = Color(0xFF65717C),
            radius = radius,
            center = center,
            style = Stroke(width = 15.dp.toPx())
        )

        // Inner ring

        drawCircle(
            color = Color(0xFF29333D),
            radius = radius * 0.76f,
            center = center,
            style = Stroke(width = 5.dp.toPx())
        )

        // Rotating spokes

        rotate(
            degrees = rotation,
            pivot = center
        ) {

            for (i in 0 until 3) {

                val a = Math.toRadians(
                    (i * 120.0) - 90.0
                )

                val start = Offset(
                    center.x + cos(a).toFloat() * radius * 0.22f,
                    center.y + sin(a).toFloat() * radius * 0.22f
                )

                val end = Offset(
                    center.x + cos(a).toFloat() * radius * 0.92f,
                    center.y + sin(a).toFloat() * radius * 0.92f
                )

                drawLine(
                    color = Accent,
                    start = start,
                    end = end,
                    strokeWidth = 9.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = Color(0xFF1B222A),
                radius = radius * 0.22f,
                center = center
            )

            drawCircle(
                color = Accent,
                radius = radius * 0.10f,
                center = center
            )
        }
    }
}

// =====================================
// VERTICAL THROTTLE
// =====================================


@Composable
fun VerticalThrottle(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF29333D))
    ) {
        val centerY = maxHeight / 2
        val halfHeight = maxHeight / 2

        val fillHeight =
            halfHeight * (kotlin.math.abs(value.coerceIn(-100f, 100f)) / 100f)

        val isForward = value >= 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()

                        fun updateThrottle(y: Float) {
                            val fraction =
                                (1f - y / size.height).coerceIn(0f, 1f)

                            val throttleValue = fraction * 200f - 100f
                            onValueChange(throttleValue)
                        }

                        updateThrottle(down.position.y)

                        var released = false

                        while (!released) {
                            val event = awaitPointerEvent()

                            val change = event.changes.firstOrNull {
                                it.id == down.id
                            }

                            if (change == null || !change.pressed) {
                                released = true
                            } else {
                                updateThrottle(change.position.y)
                                change.consume()
                            }
                        }

                        // SAFETY: Stop motor immediately on finger release
                        onValueChange(0f)
                    }
                }
        ) {

            // FORWARD FILL: Above centre
            if (value > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fillHeight)
                        .align(Alignment.Center)
                        .offset(y = -(fillHeight / 2))
                        .background(Color(0xFF16A085))
                )
            }

            // REVERSE FILL: Below centre
            if (value < 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fillHeight)
                        .align(Alignment.Center)
                        .offset(y = fillHeight / 2)
                        .background(Color(0xFFD94848))
                )
            }

            // ZERO POSITION INDICATOR
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.Center)
                    .background(Color.White.copy(alpha = 0.7f))
            )

            // Percentage display
            Text(
                text = "${value.toInt()}%",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
