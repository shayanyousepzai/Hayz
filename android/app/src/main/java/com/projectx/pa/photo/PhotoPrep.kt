package com.projectx.pa.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Photos to ask the AI about (D-061). A photo is made smaller on the phone, then sent once with the
// question and never saved. A photo taken with the camera is written to the app's cache only for that
// moment and deleted straight away.

/** The longest side, in pixels, a photo is sent at: enough to read a sign or a page. */
const val PHOTO_LONGEST_SIDE = 1280

/** The most a prepared photo may weigh; the server takes up to 1 MB. */
const val MAX_PHOTO_BYTES = 900 * 1024

private const val FOLDER = "photos"

/** A fresh file for the camera to write into, and the address the camera app may write to. */
fun cameraTarget(context: Context): Pair<File, Uri> {
    val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
    // Anything left from before (the app was closed mid-photo) goes first.
    folder.listFiles()?.forEach { it.delete() }
    val file = File(folder, "camera.jpg")
    return file to FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
}

/** Deletes every photo the camera wrote for Hayz. */
fun forgetCameraPhotos(context: Context) {
    File(context.cacheDir, FOLDER).listFiles()?.forEach { it.delete() }
}

/**
 * The photo at [uri] as a JPEG no larger than [PHOTO_LONGEST_SIDE] on its longest side, turned the
 * right way up, or null if it could not be read.
 */
suspend fun preparePhoto(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val longest = max(info.size.width, info.size.height)
            if (longest > PHOTO_LONGEST_SIDE) {
                val scale = PHOTO_LONGEST_SIDE.toDouble() / longest
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
            // Software memory, so it can be compressed.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        var quality = 82
        var bytes: ByteArray
        do {
            bytes = ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                out.toByteArray()
            }
            quality -= 12
        } while (bytes.size > MAX_PHOTO_BYTES && quality >= 40)
        bitmap.recycle()
        bytes.takeIf { it.size <= MAX_PHOTO_BYTES }
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}
