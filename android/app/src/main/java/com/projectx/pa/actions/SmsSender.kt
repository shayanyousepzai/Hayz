package com.projectx.pa.actions

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.telephony.SmsManager
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

private const val WAIT_MS = 30_000L

/**
 * Sends a text message and waits for the phone to say whether it went, so P.A. never claims what it
 * does not know (docs/01-PRD.md §8). Needs the SEND_SMS permission. Nothing here is ever logged.
 */
class SmsSender(private val context: Context) {

    suspend fun send(number: String, body: String): ActionStatus {
        val sms = context.getSystemService(SmsManager::class.java) ?: return ActionStatus.NO_APP
        val mine = "${context.packageName}.SMS_SENT.${UUID.randomUUID()}"
        val result = CompletableDeferred<Boolean>()
        var waiting = 0
        var allWent = true
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (resultCode != Activity.RESULT_OK) allWent = false
                if (--waiting == 0) result.complete(allWent)
            }
        }
        context.registerReceiver(receiver, IntentFilter(mine), Context.RECEIVER_NOT_EXPORTED)
        return try {
            val parts = sms.divideMessage(body)
            waiting = parts.size
            val reports = ArrayList(
                parts.indices.map { part ->
                    PendingIntent.getBroadcast(
                        context,
                        part,
                        Intent(mine).setPackage(context.packageName),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT,
                    )
                },
            )
            sms.sendMultipartTextMessage(number, null, parts, reports, null)
            when (withTimeoutOrNull(WAIT_MS) { result.await() }) {
                true -> ActionStatus.DONE
                false -> ActionStatus.FAILED
                null -> ActionStatus.UNCONFIRMED
            }
        } catch (_: RuntimeException) {
            // For example no SIM card, or a phone maker refusing the app.
            ActionStatus.FAILED
        } finally {
            context.unregisterReceiver(receiver)
        }
    }
}
