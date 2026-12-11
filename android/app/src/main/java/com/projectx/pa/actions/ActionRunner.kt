package com.projectx.pa.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import com.projectx.pa.contacts.Contact
import java.util.Locale

private val WHATSAPPS = listOf("com.whatsapp", "com.whatsapp.w4b")

/**
 * Carries out a checked action: P.A. saves notes itself, sends texts itself when allowed, and hands
 * the rest to the phone's own apps. For those, [ActionStatus.DONE] means the other app took it over
 * and now shows it; [ActionStatus.HANDED] means you still have to press the last button there.
 *
 * @param saveNote false if the note could not be saved.
 * @param saveReminder false if the reminder could not be saved and scheduled.
 */
class ActionRunner(
    private val context: Context,
    private val saveNote: suspend (String) -> Boolean,
    private val saveReminder: suspend (String, Long) -> Boolean,
) {

    private val sms = SmsSender(context)

    /** @param contact who a call or message is for. Without one, it is not done. */
    suspend fun run(action: PhoneAction, contact: Contact? = null): ActionStatus = when (action) {
        is PhoneAction.Note -> if (saveNote(action.text)) ActionStatus.DONE else ActionStatus.FAILED
        is PhoneAction.Reminder -> if (saveReminder(action.text, action.atMs)) ActionStatus.DONE else ActionStatus.FAILED
        is PhoneAction.ToContact -> if (contact == null) ActionStatus.FAILED else reach(action, contact)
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

    private suspend fun reach(action: PhoneAction.ToContact, contact: Contact): ActionStatus {
        // A "#" in a number must not be read as the end of the address.
        val number = Uri.encode(contact.number)
        return when (action) {
            is PhoneAction.Call -> if (allowed(Manifest.permission.CALL_PHONE)) {
                start(Intent(Intent.ACTION_CALL, Uri.parse("tel:$number")))
            } else {
                // Without the permission the dialler opens and you tap Call.
                handOver(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
            }
            is PhoneAction.TextMessage -> if (allowed(Manifest.permission.SEND_SMS)) {
                sms.send(contact.number, action.body)
            } else {
                handOver(
                    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).putExtra("sms_body", action.body),
                )
            }
            is PhoneAction.WhatsApp -> whatsApp(contact.number, action.body)
        }
    }

    /** Opens the chat with the message ready. You tap Send there (D-018). */
    private fun whatsApp(number: String, body: String): ActionStatus {
        // WhatsApp needs the country code; the SIM card's country fills it in if it is missing.
        val digits = internationalDigits(number) { local ->
            val country = context.getSystemService(TelephonyManager::class.java)?.simCountryIso
                .orEmpty().ifEmpty { Locale.getDefault().country }
            PhoneNumberUtils.formatNumberToE164(local, country.uppercase(Locale.ROOT))
        } ?: return ActionStatus.NO_NUMBER
        val link = Uri.parse("https://wa.me/$digits?text=${Uri.encode(body)}")
        for (app in WHATSAPPS) {
            val status = handOver(Intent(Intent.ACTION_VIEW, link).setPackage(app))
            if (status != ActionStatus.NO_APP) return status
        }
        return ActionStatus.NO_APP
    }

    private fun allowed(permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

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

    private fun handOver(intent: Intent): ActionStatus =
        start(intent).let { if (it == ActionStatus.DONE) ActionStatus.HANDED else it }

    private fun start(intent: Intent): ActionStatus = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionStatus.DONE
    } catch (_: ActivityNotFoundException) {
        ActionStatus.NO_APP
    } catch (_: SecurityException) {
        ActionStatus.FAILED
    }
}

/**
 * [number] with its country code, as digits only. One already written with "+" is used as it is;
 * otherwise [complete] adds the code, or returns null if it cannot.
 */
fun internationalDigits(number: String, complete: (String) -> String?): String? {
    val full = if (number.trim().startsWith("+")) number else complete(number)
    return full?.filter { it.isDigit() }?.ifEmpty { null }
}
