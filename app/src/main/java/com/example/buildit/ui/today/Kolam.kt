package com.example.buildit.ui.today

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun systemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f) > 0f
    }
}

@Composable
fun rememberKolamProgress(animate: Boolean, durationMs: Int = 700): Float {
    var progress by remember { mutableFloatStateOf(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (!animate) {
            progress = 1f
            return@LaunchedEffect
        }
        val animatable = Animatable(0f)
        animatable.animateTo(1f, animationSpec = tween(durationMillis = durationMs)) {
            progress = animatable.value
        }
    }
    return progress
}

/** One kolam loop: dots joined by a continuous loop; [progress] 0f..1f draws it. */
@Composable
fun KolamLoop(
    progress: Float = 1f,
    size: Dp = 32.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val sizePx = with(density) { size.toPx() }
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radius = sizePx * 0.30f
        
        val dotRadius = with(density) { 2.6.dp.toPx() } / 2f

        listOf(0f to -1f, -1f to 0f, 1f to 0f, 0f to 1f).forEach { (dx, dy) ->
            drawCircle(
                color = dotColor,
                radius = dotRadius,
                center = Offset(cx + dx * radius * 1.55f, cy + dy * radius * 1.55f)
            )
        }

        val samples = 96
        val drawn = (samples * progress.coerceIn(0f, 1f)).toInt()
        if (drawn > 1) {
            val points = (0..drawn).map { i ->
                val t = (i.toFloat() / samples) * (2f * Math.PI.toFloat())
                val r = radius * (1f + 0.28f * cos(3f * t))
                Offset(cx + r * cos(t), cy + r * sin(t))
            }
            val stroke = Stroke(width = sizePx * 0.055f)
            for (i in 1 until points.size) {
                drawLine(
                    color = color,
                    start = points[i - 1],
                    end = points[i],
                    strokeWidth = stroke.width
                )
            }
            drawCircle(color = color, radius = sizePx * 0.045f, center = Offset(cx, cy))
        }
    }
}
