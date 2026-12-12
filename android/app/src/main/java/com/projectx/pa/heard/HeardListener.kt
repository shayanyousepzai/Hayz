package com.projectx.pa.heard

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.projectx.pa.BuildConfig

// The Android side of reading messages aloud. Android lets an app see notifications only after you
// allow "notification access" for it in the phone's settings; Hayz then keeps only messages from the
// apps you picked, and only while "Read my messages" is switched on.

private const val FILE = "heard"
private const val KEY_ON = "on"
private const val KEY_APPS = "apps"

/** The messages waiting to be read out. One for the whole app. */
object HeardStore {
    val inbox = HeardInbox()
}

/** Your choices for reading messages: switched on, and which apps. Kept in the app's own settings file. */
class HeardSettings(context: Context) {
    private val app = context.applicationContext
    private val saved = app.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var on: Boolean
        get() = saved.getBoolean(KEY_ON, false)
        set(value) {
            saved.edit().putBoolean(KEY_ON, value).apply()
            if (!value) HeardStore.inbox.clear()
        }

    /** The package names of the apps whose messages are kept. None until you pick some. */
    var apps: Set<String>
        get() = saved.getStringSet(KEY_APPS, emptySet()).orEmpty().toSet()
        set(value) {
            saved.edit().putStringSet(KEY_APPS, value.toSet()).apply()
        }

    /** True if the phone allows Hayz to see notifications. */
    fun accessAllowed(): Boolean {
        val allowed = Settings.Secure.getString(app.contentResolver, "enabled_notification_listeners").orEmpty()
        val me = ComponentName(app, HeardListener::class.java).flattenToString()
        return allowed.split(':').any { it == me }
    }

    /** Switches everything off and forgets the choices, for Delete all data. */
    fun forget() {
        saved.edit().clear().apply()
        HeardStore.inbox.clear()
    }

    /** What "read my messages" gets: Off unless switched on, allowed and at least one app picked. */
    fun take(): HeardMessages =
        if (!BuildConfig.READS_NOTIFICATIONS) HeardMessages.NotInThisVersion
        else if (!on || !accessAllowed() || apps.isEmpty()) HeardMessages.Off else HeardMessages.Found(HeardStore.inbox.takeAll())
}

/** Android calls this with each notification once you allow notification access for Hayz. */
class HeardListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val settings = HeardSettings(this)
        if (!settings.on || sbn.packageName !in settings.apps) return
        val notification = sbn.notification ?: return
        // Group summaries repeat the chats' own notifications; ongoing ones (music, calls) are not messages.
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 || sbn.isOngoing) return
        val extras = notification.extras ?: return
        val text = newestLine(extras) ?: return
        if (isSummary(text)) return
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()?.take(80)?.ifEmpty { null }
        HeardStore.inbox.keep(HeardMessage(sbn.key, appName(sbn.packageName), sender, text, sbn.postTime))
    }

    /** The newest message of a chat notification, or its plain text. */
    private fun newestLine(extras: Bundle): String? {
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        val newest = messages?.lastOrNull() as? Bundle
        val line = newest?.getCharSequence("text") ?: extras.getCharSequence(Notification.EXTRA_TEXT)
        return line?.toString()?.trim()?.ifEmpty { null }
    }

    private fun appName(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        pkg
    }
}
