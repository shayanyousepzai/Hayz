package com.projectx.pa.ui.cat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.projectx.pa.ui.theme.BrandTextStyles
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.theme.MASCOT_FRAME_PX
import com.projectx.pa.ui.theme.MASCOT_MIN_ANIMATED_DP
import com.projectx.pa.ui.theme.MascotState
import kotlinx.coroutines.delay

/** The large cat in its light halo, with its words underneath. */
@Composable
fun CatHero(mood: CatMood, moving: Boolean, size: Dp = 176.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Cat(mood.pose, size, moving, rings = true)
        CatWords(mood, BrandTextStyles.mono)
    }
}

/** The small cat for the top of a screen, with its words beside it. */
@Composable
fun CatRow(mood: CatMood, moving: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cat(mood.pose, MASCOT_MIN_ANIMATED_DP.dp, moving, rings = false)
        CatWords(mood, MaterialTheme.typography.titleMedium)
    }
}

/** The cat's words alone, for when there is no room to draw it. */
@Composable
fun CatSays(mood: CatMood) {
    CatWords(mood, MaterialTheme.typography.titleMedium)
}

@Composable
private fun CatWords(mood: CatMood, style: TextStyle) {
    Text(
        stringResource(mood.words),
        style = style,
        color = BrandTheme.colors.textMuted,
        textAlign = TextAlign.Center,
        // Screen readers announce a change of mood.
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * Draws the approved pixel cat (branding/): five tinted layers, hard edges, whole-number scale. It
 * stands still on the pose's rest frame when [moving] is false. A screen reader skips the picture
 * because the words next to it say the same thing.
 */
@Composable
private fun Cat(pose: MascotState, size: Dp, moving: Boolean, rings: Boolean) {
    val colors = BrandTheme.colors
    val art = catArt(pose)
    // Back to front, as the brand says. Light backgrounds have no rim.
    val layers: List<Pair<ImageBitmap, Color>> = listOfNotNull(
        colors.mascotRim?.let { ImageBitmap.imageResource(art.rim) to it },
        ImageBitmap.imageResource(art.cat) to colors.mascot,
        ImageBitmap.imageResource(art.detail) to colors.mascotDetail,
        ImageBitmap.imageResource(art.marks) to colors.mascotMark,
        ImageBitmap.imageResource(art.muted) to colors.mascotMuted,
    )

    // A new pose starts at its first frame: a hard cut.
    var frame by remember(pose) { mutableIntStateOf(0) }
    LaunchedEffect(pose, moving) {
        if (!moving) return@LaunchedEffect
        var next: Int? = 0
        while (next != null) {
            frame = next
            delay(pose.durationsMs[next].toLong())
            next = pose.frameAfter(next)
        }
    }
    val shown = if (moving) frame else pose.restFrame

    val density = LocalDensity.current
    val side = with(density) { catPixelSize(size.toPx(), MASCOT_MIN_ANIMATED_DP.dp.toPx()) }
    val area = with(density) { (side * if (rings) 1.7f else 1.3f).toDp() }

    Canvas(Modifier.size(area)) {
        // Signal look: a soft blue light behind the cat, never on it.
        drawCircle(
            Brush.radialGradient(
                listOf(colors.primary.copy(alpha = 0.55f), Color.Transparent),
                center = center,
                radius = side * 0.65f,
            ),
            radius = side * 0.65f,
        )
        if (rings) {
            val line = 1.dp.toPx()
            drawCircle(colors.primary.copy(alpha = 0.55f), radius = side * 0.68f, style = Stroke(line))
            drawCircle(
                colors.primary.copy(alpha = 0.22f),
                radius = side * 0.83f,
                style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))),
            )
        }
        val topLeft = Offset((this.size.width - side) / 2, (this.size.height - side) / 2)
        for ((image, tint) in layers) {
            drawImage(
                image = image,
                srcOffset = IntOffset(shown * MASCOT_FRAME_PX, 0),
                srcSize = IntSize(MASCOT_FRAME_PX, MASCOT_FRAME_PX),
                dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
                dstSize = IntSize(side, side),
                colorFilter = ColorFilter.tint(tint),
                filterQuality = FilterQuality.None,
            )
        }
    }
}
