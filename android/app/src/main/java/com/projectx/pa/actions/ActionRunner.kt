package com.projectx.pa.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract

/**
 * Carries out a checked action: P.A. saves notes itself, and hands the rest to the phone's own
 * apps. For those, [ActionStatus.DONE] means the other app took it over and now shows it.
 *
 * @param saveNote false if the note could not be saved.
 */
class ActionRunner(private val context: Context, private val saveNote: suspend (String) -> Boolean) {

    suspend fun run(action: PhoneAction): ActionStatus = when (action) {
        is PhoneAction.Note -> if (saveNote(action.text)) ActionStatus.DONE else ActionStatus.FAILED
        is PhoneAction.Timer -> start(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                .putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                // The clock app is shown, so you see that it really happened.
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
        )
        is PhoneAction.Alarm -> start(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, action.label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, false),
        )
        is PhoneAction.OpenApp -> open(action.name)
        is PhoneAction.Directions -> start(
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(action.destination))),
        )
        is PhoneAction.CalendarEvent -> start(
            // A draft: nothing is saved until you press Save in the calendar app.
            Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, action.title)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, action.startMs)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, action.endMs)
                .putExtra(CalendarContract.Events.EVENT_LOCATION, action.location),
        )
    }

    private fun open(name: String): ActionStatus {
        val packages = context.packageManager
        val launchable = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        // The list of apps is looked at on the phone only and goes nowhere.
        val apps = packages.queryIntentActivities(launchable, 0)
            .map { it.loadLabel(packages).toString() to it.activityInfo }
        return when (val match = matchApp(name, apps.map { it.first })) {
            AppMatch.None -> ActionStatus.NOT_FOUND
            AppMatch.Several -> ActionStatus.SEVERAL
            is AppMatch.One -> {
                val app = apps.first { it.first == match.label }.second
                start(Intent(launchable).setClassName(app.packageName, app.name))
            }
        }
    }

    private fun start(intent: Intent): ActionStatus = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionStatus.DONE
    } catch (_: ActivityNotFoundException) {
        ActionStatus.NO_APP
    } catch (_: SecurityException) {
        ActionStatus.FAILED
    }
}
