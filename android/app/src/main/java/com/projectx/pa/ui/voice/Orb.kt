package com.projectx.pa.ui.voice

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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private val Blue = Color(0xFF3D7BFF)
private val Violet = Color(0xFF7C5CFF)
private val Pink = Color(0xFFD764D6)
private val Cyan = Color(0xFF35C6F0)

/** Goes from 0 to 1 over and over. Stays at 0 while [on] is false, so nothing is redrawn. */
@Composable
private fun turning(on: Boolean, millis: Int): State<Float> = if (on) {
    rememberInfiniteTransition(label = "orb")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "turn")
} else {
    remember { mutableFloatStateOf(0f) }
}

/** The glowing voice orb. It turns and breathes while [active]; its halo stays inside [size]. */
@Composable
fun Orb(size: Dp, active: Boolean, modifier: Modifier = Modifier) {
    val turn by turning(active, 2600)
    Canvas(modifier.size(size)) {
        val full = this.size.minDimension / 2
        val breath = sin(turn * 2 * PI).toFloat()
        val core = full * if (active) 0.72f + 0.04f * breath else 0.84f
        drawCircle(Brush.radialGradient(listOf(Violet.copy(alpha = 0.55f), Color.Transparent), center, full), full)
        rotate(turn * 360f) {
            drawCircle(Brush.sweepGradient(listOf(Blue, Violet, Pink, Cyan, Blue), center), core)
        }
        // A soft shine, as on glass.
        val shine = Offset(center.x - core * 0.35f, center.y - core * 0.45f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), shine, core), core)
        drawCircle(Color.White.copy(alpha = 0.5f), core, style = Stroke(1.dp.toPx()))
    }
}

/** Flowing lines under the orb. Decoration only: it does not measure how loud you are. */
@Composable
fun VoiceWave(modifier: Modifier = Modifier) {
    val turn by turning(true, 1800)
    Canvas(modifier.fillMaxWidth().height(72.dp)) {
        listOf(Cyan, Violet, Pink).forEachIndexed { line, color ->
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
