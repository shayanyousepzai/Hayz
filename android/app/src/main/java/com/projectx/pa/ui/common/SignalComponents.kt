package com.projectx.pa.ui.common

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.draw.drawWithCache
import android.graphics.Paint
import android.graphics.BlurMaskFilter
import androidx.annotation.StringRes
import com.projectx.pa.ui.theme.BrandColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.chat.counterFor
import com.projectx.pa.chat.fitsInOneMessage
import com.projectx.pa.connection.DisconnectResult
import com.projectx.pa.connection.LinkStatus
import com.projectx.pa.ui.theme.BrandTheme

// Pieces of the Mist look shared by the screens (branding/screen-designs/DESIGN-LOOK.md).

/**
 * The Mist backdrop (D-059): a grey-green haze that pours down from the top of the screen, a faint
 * glow low down, and a thin, soft beam of light falling on the middle.
 */
private fun Modifier.backdrop(colors: BrandColors) = drawBehind {
    drawRect(colors.background)
    val (top, middle, fade) = Triple(colors.glows[0], colors.glows[1], colors.glows[2])
    val haze = Brush.radialGradient(
        0f to top, 0.38f to middle, 0.78f to fade, 1f to fade.copy(alpha = 0f),
        center = Offset(size.width / 2, -size.height * 0.06f),
        radius = size.maxDimension * 0.78f,
    )
    drawRect(haze)
    val low = colors.glows[3]
    drawCircle(
        Brush.radialGradient(
            0f to low, 1f to low.copy(alpha = 0f),
            center = Offset(size.width * 0.1f, size.height * 0.95f), radius = size.width * 0.8f,
        ),
        size.width * 0.8f,
        Offset(size.width * 0.1f, size.height * 0.95f),
    )
    // The beam: warm at the top, cool lower down, drawn a few times wider and fainter so its edges are soft.
    val (warm, cool) = colors.glows[4] to colors.glows[5]
    val beamHeight = size.height * 0.2f
    for ((widthShare, strength) in listOf(0.14f to 0.25f, 0.08f to 0.5f, 0.035f to 1f)) {
        val width = size.width * widthShare
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                0.3f to warm.copy(alpha = warm.alpha * strength),
                0.75f to cool.copy(alpha = cool.alpha * strength),
                1f to Color.Transparent,
                startY = 0f, endY = beamHeight,
            ),
            topLeft = Offset((size.width - width) / 2, 0f),
            size = androidx.compose.ui.geometry.Size(width, beamHeight),
        )
    }
}

/**
 * A frosted pane in [shape]: a faint light around it, a misty sheen that is brightest at the top, a
 * soft shine just inside and a thin bright rim. [tint] colours it a little.
 */
@Composable
fun Modifier.glass(shape: Shape, tint: Color = Color.Transparent): Modifier {
    val colors = BrandTheme.colors
    return drawWithCache {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        fun blurred(colour: Color, width: Float) = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.STROKE
            strokeWidth = width
            color = colour.toArgb()
            maskFilter = BlurMaskFilter(width * 0.7f, BlurMaskFilter.Blur.NORMAL)
        }
        val around = blurred(colors.glow, 12.dp.toPx())
        val inside = blurred(colors.glow.copy(alpha = colors.glow.alpha * 0.7f), 9.dp.toPx())
        val sheen = Brush.linearGradient(
            0f to colors.glassTop, 0.5f to colors.glassLow, 1f to colors.surface,
            start = Offset.Zero, end = Offset(size.width * 0.3f, size.height),
        )
        val rim = Brush.linearGradient(listOf(colors.edge, colors.edgeFaint, colors.edge))
        onDrawBehind {
            // The light stays outside the pane, so it does not cloud what shows through.
            clipPath(path, ClipOp.Difference) {
                drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), around) }
            }
            drawPath(path, sheen)
            drawPath(path, tint)
            clipPath(path) { drawIntoCanvas { it.nativeCanvas.drawPath(path.asAndroidPath(), inside) } }
            drawPath(path, rim, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/** The base of every screen: the soft light, clear of bars and keyboard. */
@Composable
fun SignalScreen(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = BrandTheme.colors
    Surface(
        modifier = modifier.fillMaxSize().backdrop(colors),
        color = Color.Transparent,
        contentColor = colors.text,
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/** The middle of a screen: takes the spare height, centres what is in it and scrolls if it is too tall. */
@Composable
fun ColumnScope.ScrollingBody(
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(scroll)
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        content = content,
    )
}

/**
 * Back arrow and screen name, with room for labels and buttons at the other end. With very large
 * text they move to a line of their own instead of squeezing the name.
 */
@Composable
fun BackBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.glass(CircleShape),
        ) {
            Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back))
        }
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(end = 8.dp).semantics { heading() },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                trailing()
            }
        }
    }
}

/** A small quiet label, for example "Practice AI". */
@Composable
fun Tag(text: String) {
    Surface(
        modifier = Modifier.glass(CircleShape),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = BrandTheme.colors.textMuted,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** A small centred message for a screen that has nothing to list yet. */
@Composable
fun EmptyNote(title: String, hint: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        hint,
        style = MaterialTheme.typography.bodyLarge,
        color = BrandTheme.colors.textMuted,
        textAlign = TextAlign.Center,
    )
}

/**
 * ONLINE, OFFLINE and so on. The words carry the meaning; the dot only supports them. Set [announce]
 * to false where other text on the screen already tells a screen reader about the change.
 */
@Composable
fun StatusChip(status: LinkStatus, announce: Boolean = true) {
    val colors = BrandTheme.colors
    val (label, dot) = when (status) {
        LinkStatus.NOT_CHECKED -> R.string.chip_not_checked to colors.textMuted
        LinkStatus.CHECKING -> R.string.chip_checking to colors.warning
        LinkStatus.ONLINE -> R.string.chip_online to colors.success
        LinkStatus.OFFLINE -> R.string.chip_offline to colors.error
        LinkStatus.SETUP_NEEDED -> R.string.chip_setup_needed to colors.warning
        LinkStatus.AI_OFF -> R.string.chip_ai_off to colors.textMuted
    }
    Surface(
        // Screen readers announce a change.
        modifier = Modifier.glass(CircleShape) then if (announce) {
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        } else {
            Modifier
        },
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = colors.textMuted,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).background(dot, CircleShape))
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A pane of glass holding a few things. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    gap: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        contentColor = BrandTheme.colors.text,
    ) {
        Column(
            modifier = Modifier.padding(padding),
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
    }
}

/** A pane of glass laid out sideways, for a line in a list. It has no padding of its own. */
@Composable
fun GlassRow(content: @Composable RowScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        contentColor = BrandTheme.colors.text,
    ) {
        Row(content = content)
    }
}

/** Stands where the message box would be while AI is off, because nothing can be sent. */
@Composable
fun AiOffNote(onSettings: () -> Unit) {
    GlassCard {
        Text(stringResource(R.string.ai_off_note), style = MaterialTheme.typography.bodyLarge)
        GlassButton(stringResource(R.string.button_open_settings), onSettings, Modifier.fillMaxWidth())
    }
}

/** What the last disconnect managed to do. */
@Composable
fun DisconnectNotice(result: DisconnectResult) {
    val onlyForgotten = result == DisconnectResult.ONLY_FORGOTTEN
    Text(
        stringResource(if (onlyForgotten) R.string.notice_only_forgotten else R.string.notice_disconnected),
        style = MaterialTheme.typography.bodyLarge,
        color = if (onlyForgotten) BrandTheme.colors.warning else BrandTheme.colors.text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** A quiet button, for moving between screens and for second choices. */
@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = BrandTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp).glass(CircleShape),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = colors.text,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.textMuted,
        ),
        elevation = null,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** The main button of a screen: a white pill with a soft glow (near-black in light mode). One per screen. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val colors = BrandTheme.colors
    val glowing = enabled && colors.mascotRim != null
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceAlt,
            disabledContentColor = colors.textMuted,
        ),
        elevation = null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (glowing) Modifier.pillGlow(colors.primary) else Modifier),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** A soft light around a pill, for the main button on the dark screen. */
private fun Modifier.pillGlow(colour: Color) = drawBehind {
    val paint = Paint().apply {
        isAntiAlias = true
        color = colour.copy(alpha = 0.22f).toArgb()
        maskFilter = BlurMaskFilter(18.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
    }
    val radius = size.height / 2
    drawIntoCanvas { it.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, radius, radius, paint) }
}

// Far above what can be sent, so a huge paste cannot overload the app when it saves its state.
private const val MAX_TYPED = 20_000

/**
 * Where a message is typed, with its send button. A counter appears as the message nears the
 * server's limit; sending stops past it.
 *
 * @param canSend false while something else prevents sending; blank and over-long text is handled here.
 */
@Composable
fun MessageBox(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    canSend: Boolean,
    modifier: Modifier = Modifier,
    @StringRes hint: Int = R.string.message_hint,
    leading: (@Composable () -> Unit)? = null,
    // With nothing typed, this stands where the send button would be.
    whenBlank: (@Composable () -> Unit)? = null,
) {
    val colors = BrandTheme.colors
    val counter = counterFor(text)
    val fits = fitsInOneMessage(text)
    OutlinedTextField(
        value = text,
        onValueChange = { onTextChange(it.take(MAX_TYPED)) },
        modifier = modifier.fillMaxWidth().glass(RoundedCornerShape(28.dp)),
        // What is typed reads in its own direction, for example right to left for Urdu.
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        placeholder = { Text(stringResource(hint)) },
        leadingIcon = leading,
        maxLines = 4,
        isError = !fits,
        supportingText = counter?.let { { Text(it) } },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            cursorColor = colors.text,
            focusedPlaceholderColor = colors.textMuted,
            unfocusedPlaceholderColor = colors.textMuted,
        ),
        trailingIcon = {
            Row(Modifier.padding(end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (whenBlank != null && text.isBlank()) {
                    whenBlank()
                } else {
                    val ready = canSend && fits && text.isNotBlank()
                    IconButton(
                        onClick = onSend,
                        enabled = ready,
                        modifier = Modifier
                            .size(44.dp)
                            .glass(CircleShape),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_up),
                            contentDescription = stringResource(R.string.send),
                            tint = colors.text.copy(alpha = if (ready) 1f else 0.4f),
                        )
                    }
                }
            }
        },
    )
}
