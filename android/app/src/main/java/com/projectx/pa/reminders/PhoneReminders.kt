package com.projectx.pa.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.projectx.pa.MainActivity
import com.projectx.pa.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// The Android side of reminders (docs/04-ANDROID-PERMISSIONS.md §2): AlarmManager wakes the app at
// the right time, a notification shows the reminder, and everything is scheduled again after the
// phone restarts. The rules themselves are in Reminders.kt.

private const val CHANNEL = "reminders"
private const val ACTION_DUE = "com.projectx.pa.REMINDER_DUE"
private const val EXTRA_ID = "id"

/** Reminders as the whole app uses them: kept in their database and woken by AlarmManager. */
fun phoneReminders(context: Context, onChange: (RemindersState) -> Unit = {}): Reminders {
    val app = context.applicationContext
    return Reminders(
        RoomReminderStore(ReminderDatabase.of(app).reminders()),
        AlarmManagerAlarms(app),
        clock = System::currentTimeMillis,
        onChange = onChange,
    )
}

/** True if Hayz may show notifications, so a reminder will be seen. */
fun notificationsAllowed(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

/** True if the phone lets reminders go off on the minute. It is off until you allow it (§4.3). */
fun exactTimingAllowed(context: Context): Boolean =
    context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

/** Wakes the app when a reminder is due. Without exact timing, Android may run it a little late. */
class AlarmManagerAlarms(private val context: Context) : ReminderAlarms {
    private val alarms = context.getSystemService(AlarmManager::class.java)

    private fun wake(id: Long, flags: Int): PendingIntent? = PendingIntent.getBroadcast(
        context,
        id.toInt(),
        Intent(context, ReminderAlarmReceiver::class.java)
            .setAction(ACTION_DUE)
            // Each reminder has its own address, so one never replaces another.
            .setData(Uri.parse("hayz-reminder://$id"))
            .putExtra(EXTRA_ID, id),
        flags or PendingIntent.FLAG_IMMUTABLE,
    )

    override fun schedule(id: Long, at: Long) {
        val pending = wake(id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (alarms.canScheduleExactAlarms()) {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            // Exact timing was taken away a moment ago: it still goes off, perhaps a little late.
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    override fun cancel(id: Long) {
        val pending = wake(id, PendingIntent.FLAG_NO_CREATE) ?: return
        alarms.cancel(pending)
        pending.cancel()
    }
}

/** Shows a reminder. Nothing is shown if notifications are not allowed; the app warned about that. */
fun showReminder(context: Context, reminder: Reminder, late: Boolean) {
    if (!notificationsAllowed(context)) return
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, context.getString(R.string.reminders_channel), NotificationManager.IMPORTANCE_HIGH),
    )
    val open = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = Notification.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_cat)
        .setContentTitle(context.getString(if (late) R.string.reminder_missed_title else R.string.reminder_title))
        .setContentText(reminder.text)
        .setStyle(Notification.BigTextStyle().bigText(reminder.text))
        .setCategory(Notification.CATEGORY_REMINDER)
        .setWhen(reminder.at)
        .setShowWhen(true)
        .setAutoCancel(true)
        .setContentIntent(open)
        .build()
    manager.notify(reminder.id.toInt(), notification)
}

// Receivers have a few seconds; the database work runs off the main thread within them.
private val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.inBackground(block: suspend () -> Unit) {
    val result = goAsync()
    work.launch {
        try {
            block()
        } catch (_: Exception) {
            // Trouble with storage must never crash the phone's broadcast.
        } finally {
            result.finish()
        }
    }
}

/** AlarmManager calls this, and only this app can (it is not exported). */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DUE) return
        val id = intent.getLongExtra(EXTRA_ID, -1)
        if (id < 0) return
        inBackground {
            // Shown once: a cancelled or already shown reminder gives nothing here.
            phoneReminders(context).due(id)?.let { showReminder(context, it, late = false) }
        }
    }
}

/**
 * Schedules every reminder again after the phone restarts, the app is updated, the clock or time
 * zone changes, or exact timing is allowed. These broadcasts come only from Android itself.
 */
class ReminderRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESTORE_ACTIONS) return
        inBackground { restoreReminders(context) }
    }
}

private val RESTORE_ACTIONS = setOf(
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_MY_PACKAGE_REPLACED,
    Intent.ACTION_TIME_CHANGED,
    Intent.ACTION_TIMEZONE_CHANGED,
    AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
)

/** Schedules again what is still to come, and shows now what was missed while the phone was off. */
suspend fun restoreReminders(context: Context) {
    for (missed in phoneReminders(context).restore()) showReminder(context, missed, late = true)
}
