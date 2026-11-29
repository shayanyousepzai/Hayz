package com.projectx.pa.ui.cat

import com.projectx.pa.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.projectx.pa.ui.theme.BrandTheme
import com.projectx.pa.ui.theme.MASCOT_MIN_ANIMATED_DP

/** The large cat on its own, with its words underneath. No halo or rings: the cat is enough. */
@Composable
fun CatHero(mood: CatMood, moving: Boolean, size: Dp = 176.dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Cat(size * 1.3f)
        CatWords(mood, MaterialTheme.typography.bodyMedium)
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
        Cat(MASCOT_MIN_ANIMATED_DP.dp)
        CatWords(mood, MaterialTheme.typography.bodyLarge)
    }
}

/** The cat's words alone, for when there is no room to draw it. */
@Composable
fun CatSays(mood: CatMood) {
    CatWords(mood, MaterialTheme.typography.bodyLarge)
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
 * The cat from the owner's reference picture (D-052). It is one still picture: the words beside it
 * say what is going on. A screen reader skips it for that reason.
 */
@Composable
fun Cat(width: Dp, modifier: Modifier = Modifier) {
    Box(modifier.width(width).aspectRatio(CAT_SHAPE)) {
        // Dark backgrounds get the pale outline, so the black cat can be seen.
        if (BrandTheme.colors.mascotRim != null) {
            Image(
                painterResource(R.drawable.cat_ref_rim),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alpha = 0.3f,
            )
        }
        Image(painterResource(R.drawable.cat_ref), contentDescription = null, Modifier.fillMaxSize())
    }
}

private const val CAT_SHAPE = 835f / 455f
