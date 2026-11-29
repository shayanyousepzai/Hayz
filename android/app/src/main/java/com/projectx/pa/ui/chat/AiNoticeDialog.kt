package com.projectx.pa.ui.chat

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.projectx.pa.R

/** Shown once, before the first message: where it goes and what must not be typed (NFR-06). */
@Composable
fun AiNoticeDialog(onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_notice_title)) },
        // Scrolls, so very large text can still be read to the end.
        text = { Text(stringResource(R.string.ai_notice_text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.ai_notice_accept)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ai_notice_cancel)) } },
    )
}
