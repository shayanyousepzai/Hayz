package com.projectx.pa.ui.common

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.theme.BrandTheme

/** A short message that passes by itself. */
@Composable
fun sayBriefly(@StringRes words: Int): () -> Unit {
    val context = LocalContext.current
    val text = stringResource(words)
    return { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
}

/** A round glass button holding one icon. */
@Composable
fun RoundButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.glass(CircleShape),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(22.dp))
    }
}

/** The cat's face in a pale grey-green circle (Mist, D-059). */
@Composable
fun CatAvatar(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .glass(CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    // Greyer on the dark screen, still pale enough to show a black cat.
                    if (BrandTheme.colors.mascotRim != null) {
                        listOf(Color(0xFF7E9186), Color(0xFF4E5A53))
                    } else {
                        listOf(Color(0xFFE3E9E5), Color(0xFFC3CEC7))
                    },
                ),
            )
            .border(1.5.dp, Color.White.copy(alpha = if (BrandTheme.colors.mascotRim != null) 0.25f else 1f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.cat_ref_head), contentDescription = null, Modifier.fillMaxSize())
    }
}

/** The four pages the bottom bar moves between, with the orb's place in the middle as null. */
private val BAR_SLOTS = listOf(Screen.HOME, Screen.HISTORY, null, Screen.TOOLS, Screen.SETTINGS)

/** The height a page keeps free at its foot for the bottom bar, which floats over it (D-064). */
val BAR_SPACE = 76.dp

/** Keeps the bottom of a page clear of the floating bottom bar. */
@Composable
fun BottomBarSpace() {
    Spacer(Modifier.height(BAR_SPACE))
}

/**
 * Home, History, the orb, Tools and Profile, low on the screen where the thumb rests (D-064). Tap a
 * tab, or slide a thumb along the bar: the light pill follows the thumb and the page changes as it
 * passes each tab, with a small tick. Passing over the orb does nothing; tapping it talks.
 */
@Composable
fun BottomBar(current: Screen, onOpen: (Screen) -> Unit, onOrb: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BrandTheme.colors
    val haptics = LocalHapticFeedback.current
    val shownNow by rememberUpdatedState(current)
    val open by rememberUpdatedState(onOpen)
    var width by remember { mutableIntStateOf(0) }
    var thumbX by remember { mutableStateOf<Float?>(null) }
    val slot = if (width > 0) width / BAR_SLOTS.size.toFloat() else 0f
    val chosen = BAR_SLOTS.indexOf(current)
    // Where the pill's middle should be: under the thumb while sliding, else under the current tab.
    val target = thumbX ?: if (chosen >= 0) slot * (chosen + 0.5f) else null
    val middle by animateFloatAsState(
        targetValue = target ?: 0f,
        animationSpec = if (thumbX != null) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "pill",
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(32.dp))
            .onSizeChanged { width = it.width }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { start -> thumbX = start.x },
                    onDragEnd = { thumbX = null },
                    onDragCancel = { thumbX = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val x = change.position.x.coerceIn(0f, size.width.toFloat())
                        thumbX = x
                        val under = BAR_SLOTS[(x / (size.width / BAR_SLOTS.size.toFloat())).toInt().coerceIn(0, BAR_SLOTS.lastIndex)]
                        if (under != null && under != shownNow) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            open(under)
                        }
                    },
                )
            },
        shape = RoundedCornerShape(32.dp),
        color = Color.Transparent,
        contentColor = colors.text,
    ) {
        Box {
            if (target != null && slot > 0f) {
                val pill = with(LocalDensity.current) { (slot * 0.86f).toDp() }
                Box(
                    Modifier
                        .padding(vertical = 4.dp)
                        .offset { IntOffset((middle - slot * 0.43f).roundToInt(), 0) }
                        .width(pill)
                        .height(56.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceAlt),
                )
            }
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val one = Modifier.weight(1f)
                Tab(R.drawable.ic_home, R.string.screen_home, current == Screen.HOME, one) { onOpen(Screen.HOME) }
                Tab(R.drawable.ic_history, R.string.screen_history, current == Screen.HISTORY, one) { onOpen(Screen.HISTORY) }
                val label = stringResource(R.string.new_orb)
                // Softer on the dark screen, where full white glares.
                val strength = if (colors.mascotRim != null) 0.72f else 1f
                Box(one, contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .glass(CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(listOf(Color.White, Color(0xFFF4F7F5), Color(0xFFC9D3CD))),
                                alpha = strength,
                            )
                            .border(1.dp, Color.White.copy(alpha = strength * 0.6f), CircleShape)
                            .clickable(role = Role.Button, onClick = onOrb)
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_mic), contentDescription = null, tint = Color(0xFF0D0F0E))
                    }
                }
                Tab(R.drawable.ic_tools, R.string.screen_tools, current == Screen.TOOLS, one) { onOpen(Screen.TOOLS) }
                Tab(R.drawable.ic_person, R.string.screen_settings, current == Screen.SETTINGS, one) { onOpen(Screen.SETTINGS) }
            }
        }
    }
}

@Composable
private fun Tab(@DrawableRes icon: Int, @StringRes label: Int, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = BrandTheme.colors
    val tint = if (chosen) colors.accent else colors.textMuted
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = chosen }
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = tint, textAlign = TextAlign.Center, maxLines = 1)
    }
}
