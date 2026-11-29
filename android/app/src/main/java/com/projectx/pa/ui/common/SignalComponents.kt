package com.projectx.pa.ui.common

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.chat.counterFor
import com.projectx.pa.chat.fitsInOneMessage
import com.projectx.pa.connection.DisconnectResult
import com.projectx.pa.connection.LinkStatus
import com.projectx.pa.ui.theme.BrandTextStyles
import com.projectx.pa.ui.theme.BrandTheme

// Pieces of the Signal look shared by the screens (branding/screen-designs/DESIGN-LOOK.md).

private val GlassFill = Color.White.copy(alpha = 0.05f)
private val GlassEdge = Color.White.copy(alpha = 0.12f)

/** The base of every screen: deep ink with a faint blue glow at the top, clear of bars and keyboard. */
@Composable
fun SignalScreen(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = BrandTheme.colors
    Surface(modifier = modifier.fillMaxSize(), color = colors.background, contentColor = colors.text) {
        Column(
            modifier = Modifier
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(colors.primary.copy(alpha = 0.22f), Color.Transparent),
                            center = center.copy(y = 0f),
                            radius = size.width,
                        ),
                    )
                }
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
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
        IconButton(onClick = onBack) {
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

/** A small capital label in a glass pill, for example PRACTICE AI. */
@Composable
fun Tag(text: String) {
    Surface(
        shape = CircleShape,
        color = GlassFill,
        contentColor = BrandTheme.colors.accentGlow,
        border = BorderStroke(1.dp, GlassEdge),
    ) {
        Text(text, style = BrandTextStyles.mono, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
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
        LinkStatus.ONLINE -> R.string.chip_online to colors.accentGlow
        LinkStatus.OFFLINE -> R.string.chip_offline to colors.error
        LinkStatus.SETUP_NEEDED -> R.string.chip_setup_needed to colors.warning
        LinkStatus.AI_OFF -> R.string.chip_ai_off to colors.textMuted
    }
    Surface(
        // Screen readers announce a change.
        modifier = if (announce) {
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
        } else {
            Modifier
        },
        shape = CircleShape,
        color = GlassFill,
        contentColor = colors.text,
        border = BorderStroke(1.dp, GlassEdge),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(stringResource(label), style = BrandTextStyles.mono)
        }
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = GlassFill,
        contentColor = BrandTheme.colors.text,
        border = BorderStroke(1.dp, GlassEdge),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** A glass card laid out sideways, for a line in a list. It has no padding of its own. */
@Composable
fun GlassRow(content: @Composable RowScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = GlassFill,
        contentColor = BrandTheme.colors.text,
        border = BorderStroke(1.dp, GlassEdge),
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
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = GlassFill, contentColor = BrandTheme.colors.text),
        border = BorderStroke(1.dp, GlassEdge),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** The main button of a screen: a diagonal gradient from glow to accent. */
@Composable
fun GradientButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    val colors = BrandTheme.colors
    val gradient = Brush.linearGradient(listOf(colors.accentGlow, colors.primary))
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = colors.onPrimary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = colors.textMuted,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(
                brush = if (enabled) gradient else Brush.linearGradient(listOf(colors.surface, colors.surface)),
                shape = CircleShape,
            ),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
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
) {
    val colors = BrandTheme.colors
    val counter = counterFor(text)
    val fits = fitsInOneMessage(text)
    OutlinedTextField(
        value = text,
        onValueChange = { onTextChange(it.take(MAX_TYPED)) },
        modifier = modifier.fillMaxWidth(),
        // What is typed reads in its own direction, for example right to left for Urdu.
        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
        placeholder = { Text(stringResource(R.string.message_hint)) },
        maxLines = 4,
        isError = !fits,
        supportingText = counter?.let { { Text(it) } },
        shape = RoundedCornerShape(28.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GlassFill,
            unfocusedContainerColor = GlassFill,
            unfocusedBorderColor = GlassEdge,
            focusedPlaceholderColor = colors.textMuted,
            unfocusedPlaceholderColor = colors.textMuted,
        ),
        trailingIcon = {
            IconButton(
                onClick = onSend,
                enabled = canSend && fits && text.isNotBlank(),
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = colors.accentGlow,
                    disabledContentColor = colors.textMuted.copy(alpha = 0.5f),
                ),
            ) {
                Icon(painterResource(R.drawable.ic_send), contentDescription = stringResource(R.string.send))
            }
        },
    )
}
