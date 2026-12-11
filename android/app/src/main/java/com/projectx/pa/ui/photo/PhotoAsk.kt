package com.projectx.pa.ui.photo

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.projectx.pa.R
import com.projectx.pa.ui.common.GlassButton
import com.projectx.pa.ui.theme.BrandTheme

/** Where asking about a photo has got to. */
sealed interface PhotoStep {
    /** Choosing between the camera and the photo picker. */
    data object Choose : PhotoStep

    /** The photo is being made smaller. */
    data object Reading : PhotoStep

    /** The photo is ready; a question is typed. */
    class Ready(val jpeg: ByteArray) : PhotoStep

    data object Unreadable : PhotoStep
}

/**
 * Asking the AI about a photo (D-061): take or pick one, see it, type a question, and send. It says
 * plainly that the photo goes to Google and is not kept.
 */
@Composable
fun PhotoAsk(
    step: PhotoStep,
    question: String,
    onQuestionChange: (String) -> Unit,
    onTake: () -> Unit,
    onChoose: () -> Unit,
    onAsk: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.photo_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (step) {
                    PhotoStep.Choose, PhotoStep.Unreadable -> {
                        if (step == PhotoStep.Unreadable) {
                            Text(stringResource(R.string.photo_unreadable), color = BrandTheme.colors.warning)
                        }
                        GlassButton(stringResource(R.string.photo_take), onClick = onTake, modifier = Modifier.fillMaxWidth())
                        GlassButton(stringResource(R.string.photo_choose), onClick = onChoose, modifier = Modifier.fillMaxWidth())
                    }
                    PhotoStep.Reading -> Text(stringResource(R.string.photo_reading))
                    is PhotoStep.Ready -> {
                        val picture = remember(step) {
                            BitmapFactory.decodeByteArray(step.jpeg, 0, step.jpeg.size)?.asImageBitmap()
                        }
                        if (picture != null) {
                            Image(
                                picture,
                                contentDescription = stringResource(R.string.photo_label),
                                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                                contentScale = ContentScale.Fit,
                            )
                        }
                        OutlinedTextField(
                            value = question,
                            onValueChange = { onQuestionChange(it.take(500)) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text(stringResource(R.string.photo_question_hint)) },
                            maxLines = 4,
                        )
                    }
                }
                Text(stringResource(R.string.photo_privacy), style = MaterialTheme.typography.bodySmall, color = BrandTheme.colors.textMuted)
            }
        },
        confirmButton = {
            if (step is PhotoStep.Ready) TextButton(onClick = onAsk) { Text(stringResource(R.string.button_ask)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.button_cancel)) } },
    )
}
