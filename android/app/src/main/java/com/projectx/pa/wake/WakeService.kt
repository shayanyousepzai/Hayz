package com.projectx.pa.wake

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.projectx.pa.MainActivity
import com.projectx.pa.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private const val LISTENING_CHANNEL = "hands_free"
private const val HEARD_CHANNEL = "hey_z_heard"
private const val LISTENING_ID = 4_001
private const val HEARD_ID = 4_002
private const val ACTION_STOP = "com.projectx.pa.wake.STOP"

/** Set on the intent that opens Hayz after "Hey Z": the screens open the microphone at once. */
const val EXTRA_WAKE = "com.projectx.pa.wake.HEARD"

/**
 * Hands-free (D-040, D-057). While it runs, a notification always says Hayz is listening for
 * "Hey Z", with a button to stop. The spotter pauses while Hayz itself uses the microphone.
 */
class WakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var spotter: WakeSpotter
    private var watching: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        spotter = WakeSpotter(this) { scope.launch { heard() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            setHandsFree(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(LISTENING_ID, listening(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (_: RuntimeException) {
            // Android refused the microphone in the background; Hayz tries again when opened.
            stopSelf()
            return START_NOT_STICKY
        }
        watching?.cancel()
        watching = scope.launch {
            WakeGate.hayzUsingMic.collectLatest { busy ->
                val micAllowed = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (shouldSpot(handsFreeOn(this@WakeService), micAllowed, busy)) {
                    if (!spotter.start()) stopSelf()
                } else {
                    spotter.stop()
                }
            }
        }
        // Not restarted by Android on its own: it may not use the microphone from the background.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        spotter.close()
        super.onDestroy()
    }

    private fun heard() {
        WakeGate.wake()
        if (!WakeGate.appVisible) {
            // Android does not let an app open itself from the background; this notification opens
            // it straight away where the phone allows, and otherwise with one tap.
            getSystemService(NotificationManager::class.java).notify(HEARD_ID, heardNotice())
        }
    }

    private fun channels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(LISTENING_CHANNEL, getString(R.string.hands_free_channel), NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(HEARD_CHANNEL, getString(R.string.hands_free_heard_channel), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun open(wake: Boolean, code: Int): PendingIntent = PendingIntent.getActivity(
        this,
        code,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_WAKE, wake),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun listening(): Notification {
        channels()
        val stop = PendingIntent.getService(
            this,
            0,
            Intent(this, WakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, LISTENING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cat)
            .setContentTitle(getString(R.string.hands_free_listening))
            .setContentText(getString(R.string.hands_free_listening_hint))
            .setOngoing(true)
            .setContentIntent(open(wake = false, code = 1))
            .addAction(Notification.Action.Builder(null, getString(R.string.hands_free_stop), stop).build())
            .build()
    }

    private fun heardNotice(): Notification {
        channels()
        val talk = open(wake = true, code = 2)
        return Notification.Builder(this, HEARD_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cat)
            .setContentTitle(getString(R.string.hands_free_heard))
            .setContentText(getString(R.string.hands_free_heard_hint))
            .setCategory(Notification.CATEGORY_CALL)
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .setContentIntent(talk)
            .setFullScreenIntent(talk, true)
            .build()
    }

    companion object {
        /** Clears the "Hey Z heard" notification once Hayz is open and listening. */
        fun clearHeard(context: Context) {
            context.getSystemService(NotificationManager::class.java).cancel(HEARD_ID)
        }
    }
}
