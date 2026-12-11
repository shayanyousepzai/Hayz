package com.projectx.pa.ui.navigation

/** The screens of the app (docs/09-SCREEN-PLAN.md §4). */
enum class Screen { HOME, CHAT, HISTORY, NOTES, TOOLS, SETTINGS, SETUP, SIGN_IN, REMINDERS, MEMORY, LISTS, MESSAGES }

/** The trail of screens opened from Home. Back always returns to the one before. */
class BackStack private constructor(private val screens: List<Screen>) {
    constructor() : this(listOf(Screen.HOME))

    val current: Screen get() = screens.last()
    val canGoBack: Boolean get() = screens.size > 1

    /** Opening the screen already showing does nothing, so a double tap opens it once. */
    fun open(screen: Screen): BackStack = if (screen == current) this else BackStack(screens + screen)

    fun back(): BackStack = if (canGoBack) BackStack(screens.dropLast(1)) else this

    /** Plain text, so Android can keep it while the app is rebuilt, for example when the phone turns. */
    fun save(): List<String> = screens.map { it.name }

    companion object {
        /** Home is always at the bottom; names this version does not know are skipped. */
        fun restore(names: List<String>): BackStack =
            names.mapNotNull { name -> Screen.entries.find { it.name == name } }
                .fold(BackStack()) { stack, screen -> stack.open(screen) }
    }
}
