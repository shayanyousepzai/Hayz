package com.projectx.pa.ui.theme

import android.app.UiModeManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.projectx.pa.R

/** Light, dark, or whatever the phone is set to (D-053). Dark until another is chosen (D-059). */
enum class Appearance(val mode: Int, @param:StringRes val words: Int) {
    LIGHT(UiModeManager.MODE_NIGHT_NO, R.string.appearance_light),
    DARK(UiModeManager.MODE_NIGHT_YES, R.string.appearance_dark),

    /** For one app, "auto" means follow the phone. */
    SYSTEM(UiModeManager.MODE_NIGHT_AUTO, R.string.appearance_system),
}

private const val FILE = "look"
private const val KEY = "appearance"

fun savedAppearance(context: Context): Appearance {
    val name = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
    return Appearance.entries.find { it.name == name } ?: Appearance.DARK
}

/** Remembers the choice and hands it to Android, which redraws the app, its bars and its start screen. */
fun useAppearance(context: Context, appearance: Appearance) {
    context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit { putString(KEY, appearance.name) }
    context.getSystemService(UiModeManager::class.java).setApplicationNightMode(appearance.mode)
}
