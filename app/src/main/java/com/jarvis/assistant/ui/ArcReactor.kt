package com.jarvis.assistant.ui

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcReactor(sizeDp: Dp, active: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "reactor")
    val pulse by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(9000, easing = androidx.compose.animation.core.LinearEasing)),
        label = "spin"
    )
    val glow = if (active) pulse else 0.9f

    Canvas(Modifier.size(sizeDp)) {
        val radius = this.size.minDimension / 2f
        val core = Color(0xFF35E0F2)
        val edge = Color(0xFF8FF6FF)

        drawCircle(color = core.copy(alpha = 0.10f * glow), radius = radius)
        drawCircle(color = core.copy(alpha = 0.22f * glow), radius = radius * 0.80f, style = Stroke(width = 2f))
        drawCircle(color = edge.copy(alpha = 0.55f), radius = radius * 0.58f, style = Stroke(width = 3f))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, edge, core, Color(0xFF063D52)),
                center = center,
                radius = radius * 0.42f
            ),
            radius = radius * 0.36f * glow
        )

        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 + spin).toDouble())
            val r = radius * 0.90f
            val dot = Offset(
                x = center.x + (cos(angle) * r).toFloat(),
                y = center.y + (sin(angle) * r).toFloat()
            )
            drawCircle(color = edge.copy(alpha = 0.65f), radius = radius * 0.035f, center = dot)
        }
    }
}
