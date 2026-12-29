package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CoinGold
import com.example.ui.theme.OlivePlayGreenLight
import com.example.ui.theme.TacticalCyan
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Large translucent left-side virtual joystick for mobile FPS character movement.
 * Tracks its own dedicated pointerId so simultaneous multi-touch with right-side aiming,
 * FIRE, JUMP, CROUCH, and RELOAD never interferes or drops touches.
 */
@Composable
fun VirtualMoveJoystick(
    size: Dp = 112.dp,
    opacity: Float = 0.72f,
    isSprinting: Boolean = false,
    onMoveChange: (x: Float, y: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var active by remember { mutableStateOf(false) }
    val moveRef by rememberUpdatedState(onMoveChange)

    Box(
        modifier = modifier
            .size(size)
            .alpha(if (active) (opacity + 0.18f).coerceAtMost(1f) else opacity)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    active = true
                    down.consume()

                    val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                    val maxRadius = (this.size.width.coerceAtMost(this.size.height) * 0.38f).coerceAtLeast(1f)

                    fun emitFrom(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = hypot(dx, dy)
                        val clamped = dist.coerceAtMost(maxRadius)
                        val scale = if (dist > 1e-4f) clamped / dist else 0f
                        val ox = dx * scale
                        val oy = dy * scale
                        knobOffset = Offset(ox, oy)
                        val nx = ox / maxRadius
                        val ny = -oy / maxRadius // up on joystick = +forward
                        val dead = 0.08f
                        moveRef(
                            if (kotlin.math.abs(nx) < dead) 0f else nx,
                            if (kotlin.math.abs(ny) < dead) 0f else ny
                        )
                    }

                    emitFrom(down.position)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        emitFrom(change.position)
                        change.consume()
                    }
                    active = false
                    knobOffset = Offset.Zero
                    moveRef(0f, 0f)
                }
            }
            .testTag("game_move_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val c = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
            val outerR = this.size.minDimension * 0.46f
            val innerR = this.size.minDimension * 0.19f
            val accent = if (isSprinting) CoinGold else OlivePlayGreenLight

            // Outer translucent ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x33101820), Color(0x660A1016)),
                    center = c,
                    radius = outerR
                ),
                radius = outerR,
                center = c
            )
            drawCircle(
                color = if (active) accent.copy(alpha = 0.90f) else Color(0xAAFFFFFF),
                radius = outerR,
                center = c,
                style = Stroke(width = if (active) 3.2f else 2.2f)
            )
            drawCircle(
                color = Color(0x33FFFFFF),
                radius = outerR * 0.58f,
                center = c,
                style = Stroke(width = 1.4f)
            )

            // Cardinal directional tick marks
            for (i in 0 until 4) {
                val ang = Math.toRadians((i * 90).toDouble()).toFloat()
                val p0 = Offset(c.x + cos(ang) * outerR * 0.72f, c.y + sin(ang) * outerR * 0.72f)
                val p1 = Offset(c.x + cos(ang) * outerR * 0.90f, c.y + sin(ang) * outerR * 0.90f)
                drawLine(Color(0xCCFFFFFF), p0, p1, strokeWidth = 2.6f)
            }

            // Inner movable thumbstick knob
            val knobPos = Offset(c.x + knobOffset.x, c.y + knobOffset.y)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (active) accent else Color(0xFFEAECEF),
                        Color(0xCC243038)
                    ),
                    center = knobPos,
                    radius = innerR
                ),
                radius = innerR,
                center = knobPos
            )
            drawCircle(
                color = Color.White,
                radius = innerR,
                center = knobPos,
                style = Stroke(width = 2.2f)
            )
        }
    }
}

/**
 * Compact 360° tactical heading compass strip displaying live camera yaw rotation.
 */
@Composable
fun CompassHeadingBar(
    yawDeg: Float,
    gyroEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val norm = ((yawDeg % 360f) + 360f) % 360f
    val cardinal = when (((norm + 22.5f) / 45f).toInt() % 8) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SW"
        6 -> "W"
        else -> "NW"
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x880B1218))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("game_compass_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = cardinal,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
            color = TacticalCyan
        )
        Text(
            text = "${norm.roundToInt()}°",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color.White
        )
        if (gyroEnabled) {
            Text(
                text = "GYRO",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = CoinGold
            )
        }
    }
}
