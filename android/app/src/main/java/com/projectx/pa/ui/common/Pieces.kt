package com.projectx.pa.ui.common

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
import com.projectx.pa.ui.cat.Cat
import com.projectx.pa.ui.navigation.Screen
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.theme.MascotState

/** For the parts of the design that do nothing yet: says so, instead of pretending. */
@Composable
fun saySoon(@StringRes words: Int = R.string.coming_soon): () -> Unit {
    val context = LocalContext.current
    val text = stringResource(words)
    return { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
}

/** A round glass button holding one icon. */
@Composable
fun RoundButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.background(BrandTheme.colors.surface, CircleShape).border(glassEdge(), CircleShape),
    ) {
        Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(22.dp))
    }
}

/** The cat's face in a lavender circle. */
@Composable
fun CatAvatar(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFC9CCF5), Color(0xFFA9A6E0))))
            .border(glassEdge(), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Cat(MascotState.IDLE, size * 0.8f, moving = false, smallest = 0.dp)
    }
}

/** Home, History, the orb, Tools and Profile. */
@Composable
fun BottomBar(current: Screen, onOpen: (Screen) -> Unit, onOrb: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(30.dp),
        color = BrandTheme.colors.surface,
        contentColor = BrandTheme.colors.text,
        border = glassEdge(),
    ) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            val one = Modifier.weight(1f)
            Tab(R.drawable.ic_home, R.string.screen_home, current == Screen.HOME, one) { onOpen(Screen.HOME) }
            Tab(R.drawable.ic_history, R.string.screen_history, current == Screen.HISTORY, one) { onOpen(Screen.HISTORY) }
            val label = stringResource(R.string.new_orb)
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFFE9E4FF), Color(0xFFA9B8FF), Color(0xFFC7A6F5))))
                    .border(2.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                    .clickable(role = Role.Button, onClick = onOrb)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_sparkle), contentDescription = null, tint = Color.White)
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
