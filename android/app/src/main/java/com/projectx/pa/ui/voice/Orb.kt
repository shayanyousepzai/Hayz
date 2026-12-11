package com.projectx.pa.ui.voice

import com.projectx.pa.ui.theme.BrandTheme
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

// The Mist orb (D-058): a turning metal ring with a dark heart, under a warm-to-cool beam.
private val Warm = Color(0xFFFFD678)
private val Lime = Color(0xFFE3F0A0)
private val Cool = Color(0xFF8CDCF0)
private val Steel = Color(0xFF8D9A93)
private val DeepSteel = Color(0xFF5F6B65)

/** Goes from 0 to 1 over and over. Stays at 0 while [on] is false, so nothing is redrawn. */
@Composable
private fun turning(on: Boolean, millis: Int): State<Float> = if (on) {
    rememberInfiniteTransition(label = "orb")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "turn")
} else {
    remember { mutableFloatStateOf(0f) }
}

/** The voice orb: a soft halo, a polished metal ring that turns while listening, a dark heart with sound bars. */
@Composable
fun Orb(size: Dp, active: Boolean, modifier: Modifier = Modifier) {
    val turn by turning(active, 2600)
    // The halo is fainter on the dark screen.
    val halo = if (BrandTheme.colors.mascotRim != null) 0.28f else 0.7f
    Canvas(modifier.size(size)) {
        val full = this.size.minDimension / 2
        val breath = sin(turn * 2 * PI).toFloat()
        val ring = full * (0.72f + 0.02f * breath)
        val heart = ring * 0.8f
        drawCircle(
            Brush.radialGradient(
                0.5f to Color(0xFFE6F5EB).copy(alpha = halo), 1f to Color.White.copy(alpha = 0f),
                center = center, radius = full,
            ),
            full,
        )
        rotate(turn * 360f) {
            drawCircle(
                Brush.sweepGradient(listOf(Color.White, Steel, Color(0xFFF4F7F5), DeepSteel, Color.White), center),
                ring,
            )
        }
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFF3A403D), 0.7f to Color(0xFF121413), 1f to Color(0xFF0B0C0C),
                center = Offset(center.x - heart * 0.2f, center.y - heart * 0.3f), radius = heart * 1.3f,
            ),
            heart,
        )
        // Five sound bars in the heart, taller in the middle, gently moving while listening.
        val bar = heart * 0.11f
        listOf(0.25f, 0.55f, 0.9f, 0.55f, 0.25f).forEachIndexed { index, share ->
            val wobble = if (active) 0.85f + 0.15f * sin((turn * 2 + index / 5f) * 2 * PI).toFloat() else 1f
            val half = heart * 0.42f * share * wobble
            val x = center.x + (index - 2) * bar * 2.1f
            drawLine(
                Color(0xFFF4FCFF), Offset(x, center.y - half), Offset(x, center.y + half),
                strokeWidth = bar, cap = StrokeCap.Round,
            )
        }
    }
}

/** Flowing lines under the orb. Decoration only: it does not measure how loud you are. */
@Composable
fun VoiceWave(modifier: Modifier = Modifier) {
    val turn by turning(true, 1800)
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        listOf(Warm, Lime, Cool).forEachIndexed { line, color ->
            val path = Path()
            for (step in 0..60) {
                val x = step / 60f
                // Flat at both ends, widest in the middle.
                val reach = sin(x * PI).toFloat() * size.height * (0.45f - line * 0.09f)
                val y = center.y + reach * sin((x * (2f + line * 0.7f) + turn + line / 3f) * 2 * PI).toFloat()
                if (step == 0) path.moveTo(0f, y) else path.lineTo(x * size.width, y)
            }
            drawPath(path, color.copy(alpha = 0.8f), style = Stroke(2.dp.toPx()))
        }
    }
}
