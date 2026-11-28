package com.projectx.pa.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.health.HealthState
import com.projectx.pa.ui.theme.BrandTextStyles
import com.projectx.pa.ui.theme.BrandTheme

private data class HomeText(
    @StringRes val chip: Int,
    @StringRes val title: Int,
    @StringRes val hint: Int,
)

private fun textFor(state: HealthState) = when (state) {
    HealthState.NOT_CHECKED ->
        HomeText(R.string.chip_not_checked, R.string.title_not_checked, R.string.hint_not_checked)
    HealthState.CHECKING ->
        HomeText(R.string.chip_checking, R.string.title_checking, R.string.hint_checking)
    HealthState.ONLINE ->
        HomeText(R.string.chip_online, R.string.title_online, R.string.hint_online)
    HealthState.OFFLINE ->
        HomeText(R.string.chip_offline, R.string.title_offline, R.string.hint_offline)
}

/** The one screen of this first version: a button that asks the backend if it is there. */
@Composable
fun HomeScreen(state: HealthState, onSayHello: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BrandTheme.colors
    val text = textFor(state)
    Surface(modifier = modifier.fillMaxSize(), color = colors.background, contentColor = colors.text) {
        Column(
            modifier = Modifier
                // Signal look: a faint blue glow at the top of the screen.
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
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                StatusChip(state, stringResource(text.chip))
            }

            Spacer(Modifier.size(96.dp))

            Column(
                // Screen readers announce the new result.
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    stringResource(text.title),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(text.hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textMuted,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.size(48.dp))

            HelloButton(enabled = state != HealthState.CHECKING, onClick = onSayHello)
        }
    }
}

@Composable
private fun StatusChip(state: HealthState, label: String) {
    val colors = BrandTheme.colors
    val dot = when (state) {
        HealthState.NOT_CHECKED -> colors.textMuted
        HealthState.CHECKING -> colors.warning
        HealthState.ONLINE -> colors.accentGlow
        HealthState.OFFLINE -> colors.error
    }
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.05f),
        contentColor = colors.text,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(label, style = BrandTextStyles.mono)
        }
    }
}

@Composable
private fun HelloButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = BrandTheme.colors
    // Signal look: buttons use a diagonal gradient from glow to accent.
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
        Text(stringResource(R.string.button_hello), style = MaterialTheme.typography.titleMedium)
    }
}
