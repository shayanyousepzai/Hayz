package com.projectx.pa.wake

import android.content.Context
import android.content.Intent
import androidx.core.content.edit

private const val FILE = "hands_free"
private const val KEY = "on"

/** Whether you switched hands-free on. Off until you switch it on (D-040). */
fun handsFreeOn(context: Context): Boolean =
    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)

/** Switches hands-free on or off, and starts or stops the listener to match. */
fun setHandsFree(context: Context, on: Boolean) {
    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putBoolean(KEY, on) }
    if (on) startWakeListener(context) else stopWakeListener(context)
}

/**
 * Starts the listener if hands-free is on. Android lets the microphone be used in the background
 * only when this is called while a Hayz screen is open, so the screens call it on opening.
 */
fun startWakeListener(context: Context) {
    if (!handsFreeOn(context)) return
    try {
        context.startForegroundService(Intent(context, WakeService::class.java))
    } catch (_: RuntimeException) {
        // Android refused (for example the app is not in view); it is tried again on the next opening.
    }
}

fun stopWakeListener(context: Context) {
    context.stopService(Intent(context, WakeService::class.java))
}
