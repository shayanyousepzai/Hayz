package com.projectx.pa.ui.chat

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.projectx.pa.R
import com.projectx.pa.chat.Detail

@Composable
fun words(detail: Detail): String = words(detail, LocalResources.current)

/** One line of a suggestion in words, for the card and for reading aloud. */
fun words(detail: Detail, resources: Resources): String = when (detail) {
    is Detail.Words -> detail.text
    is Detail.Duration -> listOf(
        R.plurals.wait_hours to detail.hours,
        R.plurals.wait_minutes to detail.minutes,
        R.plurals.wait_seconds to detail.seconds,
    ).filter { it.second > 0 }
        .joinToString(" ") { (plural, amount) -> resources.getQuantityString(plural, amount, amount) }
}
