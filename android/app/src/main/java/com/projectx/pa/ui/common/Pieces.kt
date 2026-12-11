package com.projectx.pa.ui.common

import androidx.compose.foundation.layout.fillMaxSize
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

/** Home, History, the orb, Tools and Profile. */
@Composable
fun BottomBar(current: Screen, onOpen: (Screen) -> Unit, onOrb: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).glass(RoundedCornerShape(30.dp)),
        shape = RoundedCornerShape(30.dp),
        color = Color.Transparent,
        contentColor = BrandTheme.colors.text,
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val one = Modifier.weight(1f)
            Tab(R.drawable.ic_home, R.string.screen_home, current == Screen.HOME, one) { onOpen(Screen.HOME) }
            Tab(R.drawable.ic_history, R.string.screen_history, current == Screen.HISTORY, one) { onOpen(Screen.HISTORY) }
            val label = stringResource(R.string.new_orb)
            // Softer on the dark screen, where full white glares.
            val strength = if (BrandTheme.colors.mascotRim != null) 0.72f else 1f
            Box(
                modifier = Modifier
                    .size(60.dp)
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
            Tab(R.drawable.ic_tools, R.string.screen_tools, current == Screen.TOOLS, one) { onOpen(Screen.TOOLS) }
            Tab(R.drawable.ic_person, R.string.screen_settings, current == Screen.SETTINGS, one) { onOpen(Screen.SETTINGS) }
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
            .background(if (chosen) colors.surfaceAlt else Color.Transparent)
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
