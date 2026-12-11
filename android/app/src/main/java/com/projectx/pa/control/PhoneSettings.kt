package com.projectx.pa.control

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import com.projectx.pa.commands.ControlResult
import com.projectx.pa.commands.MediaKey
import com.projectx.pa.commands.PhoneControl
import com.projectx.pa.commands.RingerMode
import com.projectx.pa.commands.VolumeChange
import kotlin.math.roundToInt

/**
 * Works the phone's own settings and media buttons for a voice command. None of these needs a
 * permission, except silent mode on phones where it turns on Do Not Disturb: then Android's page for
 * that access opens and nothing else changes.
 */
class PhoneSettings(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)

    fun run(control: PhoneControl): ControlResult = try {
        when (control) {
            is PhoneControl.Torch -> torch(control.on)
            is PhoneControl.Volume -> volume(control)
            is PhoneControl.Ringer -> ringer(control.mode)
            PhoneControl.Battery -> battery()
            PhoneControl.WifiPanel -> open(Intent(Settings.Panel.ACTION_WIFI))
            PhoneControl.BluetoothPanel -> open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            is PhoneControl.Media -> media(control.key)
        }
    } catch (_: SecurityException) {
        ControlResult.Failed
    } catch (_: IllegalArgumentException) {
        ControlResult.Failed
    }

    private fun torch(on: Boolean): ControlResult {
        val cameras = context.getSystemService(CameraManager::class.java) ?: return ControlResult.NoTorch
        return try {
            val withFlash = cameras.cameraIdList.firstOrNull { id ->
                cameras.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ControlResult.NoTorch
            cameras.setTorchMode(withFlash, on)
            ControlResult.Done
        } catch (_: CameraAccessException) {
            // Another app has the camera.
            ControlResult.Failed
        }
    }

    private fun volume(control: PhoneControl.Volume): ControlResult {
        val stream = AudioManager.STREAM_MUSIC
        // The phone's own volume panel shows, so you see what changed.
        val show = AudioManager.FLAG_SHOW_UI
        when (control.change) {
            VolumeChange.UP -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, show)
            VolumeChange.DOWN -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, show)
            VolumeChange.MUTE -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, show)
            VolumeChange.UNMUTE -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, show)
            VolumeChange.MAX -> audio.setStreamVolume(stream, audio.getStreamMaxVolume(stream), show)
            VolumeChange.SET -> {
                val max = audio.getStreamMaxVolume(stream)
                audio.setStreamVolume(stream, (max * control.percent / 100.0).roundToInt().coerceIn(0, max), show)
            }
        }
        return ControlResult.Done
    }

    private fun ringer(mode: RingerMode): ControlResult {
        val notifications = context.getSystemService(NotificationManager::class.java)
        val wanted = when (mode) {
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.RING -> AudioManager.RINGER_MODE_NORMAL
        }
        return try {
            audio.ringerMode = wanted
            ControlResult.Done
        } catch (_: SecurityException) {
            // Android lets an app change Do Not Disturb only once you allow it.
            if (!notifications.isNotificationPolicyAccessGranted) {
                open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                ControlResult.NeedsAccess
            } else {
                ControlResult.Failed
            }
        }
    }

    private fun battery(): ControlResult {
        val battery = context.getSystemService(BatteryManager::class.java)
        val percent = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (percent !in 0..100) return ControlResult.Failed
        return ControlResult.BatteryLevel(percent, battery.isCharging)
    }

    /** Presses a button on whatever last played sound, as a headset button would. */
    private fun media(key: MediaKey): ControlResult {
        val code = when (key) {
            MediaKey.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
            MediaKey.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
            MediaKey.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaKey.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        val time = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_UP, code, 0))
        return ControlResult.Done
    }

    private fun open(intent: Intent): ControlResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ControlResult.PanelOpened
    } catch (_: ActivityNotFoundException) {
        ControlResult.Failed
    }
}
