package com.projectx.pa.commands

// Phone settings and music by voice: the torch, volume, silent mode, battery, Wi-Fi and Bluetooth
// panels, and play, pause and skip. English, like the other command words (D-015). Everything here
// stays on the phone.

/** A setting or player button the phone can work itself. */
sealed interface PhoneControl {
    data class Torch(val on: Boolean) : PhoneControl

    /** [percent] is only used for [VolumeChange.SET]. Volume means the media volume. */
    data class Volume(val change: VolumeChange, val percent: Int = 0) : PhoneControl

    data class Ringer(val mode: RingerMode) : PhoneControl
    data object Battery : PhoneControl

    /** Android lets only you switch these, so their panel opens. */
    data object WifiPanel : PhoneControl
    data object BluetoothPanel : PhoneControl

    /** A button on whatever is playing music or video. */
    data class Media(val key: MediaKey) : PhoneControl
}

enum class VolumeChange { UP, DOWN, MAX, MUTE, UNMUTE, SET }
enum class RingerMode { SILENT, VIBRATE, RING }
enum class MediaKey { PLAY, PAUSE, NEXT, PREVIOUS }

/** What came of a control. */
sealed interface ControlResult {
    data object Done : ControlResult

    /** The battery, as a percentage, and whether it is charging. */
    data class BatteryLevel(val percent: Int, val charging: Boolean) : ControlResult

    /** Its settings panel opened for you. */
    data object PanelOpened : ControlResult

    /** Android wants Do Not Disturb access for Hayz first; its page opened. */
    data object NeedsAccess : ControlResult

    data object NoTorch : ControlResult
    data object Failed : ControlResult
}

private val OPTIONS = setOf(RegexOption.IGNORE_CASE)
private fun re(pattern: String) = Regex(pattern, OPTIONS)

private const val THE = """(?:the\s+|my\s+)?"""
private const val LIGHT = """(?:torch|flash ?light|flash)"""

private val TORCH = re(
    """^(?:turn|switch|put)\s+(?<on>on|off)\s+$THE$LIGHT$|^(?:turn|switch)\s+$THE$LIGHT\s+(?<on2>on|off)$|^$LIGHT\s+(?<on3>on|off)$""",
)
private val VOLUME = re(
    """^(?:turn\s+(?:the\s+)?volume\s+(?<d1>up|down)|volume\s+(?<d2>up|down)|turn\s+it\s+(?<d3>up|down)|""" +
        """(?:make\s+it\s+)?(?<loud>louder)|(?:make\s+it\s+)?(?<quiet>quieter|softer))$""",
)
private val VOLUME_MAX = re("""^(?:max(?:imum)?\s+volume|full\s+volume|(?:turn\s+|set\s+)?(?:the\s+)?volume\s+(?:up\s+)?(?:to\s+)?(?:max|maximum|full))$""")
private val VOLUME_SET = re("""^(?:set|turn|put)\s+(?:the\s+)?volume\s+(?:to|at)\s+(?<n>\d{1,3})\s*(?:%|percent|per cent)?$""")
private val MUTE = re("""^(?<verb>mute|unmute)(?:\s+(?:the\s+)?(?:volume|sound|music|media|audio))?$""")

private const val PHONE = """(?:put|set|switch|turn)\s+$THE(?:phone\s+)?(?:on|to|into)\s+"""
private val SILENT = re(
    """^(?:(?:turn|switch)\s+on\s+)?silent(?:\s+mode)?$|^${PHONE}silent(?:\s+mode)?$|^silence\s+$THE(?:phone)$|^go\s+silent$""",
)
private val VIBRATE = re("""^(?:(?:turn|switch)\s+on\s+)?vibrat(?:e|ion)(?:\s+mode)?$|^${PHONE}vibrat(?:e|ion)(?:\s+mode)?$""")
private val RING = re(
    """^(?:turn|switch)\s+off\s+(?:silent|vibrat(?:e|ion))(?:\s+mode)?$|^(?:ring|ringer|normal|sound)\s+mode$|""" +
        """^(?:turn|switch)\s+(?:the\s+)?ringer\s+on$|^(?:put|set|switch|turn)\s+$THE(?:phone\s+)?(?:on|to|back to|back on)\s+(?:ring|normal|sound)(?:\s+mode)?$|""" +
        """^unsilence(?:\s+$THE(?:phone))?$""",
)
private val BATTERY = re(
    """^(?:battery|battery (?:level|status|percentage|left)|how much battery(?: (?:do i have(?: left)?|is left|left|have i got))?|""" +
        """what'?s my battery(?: level| at| percentage)?|what is my battery(?: level| at)?|how'?s my battery|""" +
        """is my phone charging|is the phone charging|am i charging)$""",
)
private val WIFI = re("""^(?:(?:turn|switch)\s+(?:on|off)\s+(?:the\s+)?wi-?fi|(?:turn|switch)\s+(?:the\s+)?wi-?fi\s+(?:on|off)|wi-?fi(?:\s+(?:on|off|settings))?|open\s+wi-?fi(?:\s+settings)?)$""")
private val BLUETOOTH = re(
    """^(?:(?:turn|switch)\s+(?:on|off)\s+(?:the\s+)?bluetooth|(?:turn|switch)\s+(?:the\s+)?bluetooth\s+(?:on|off)|bluetooth(?:\s+(?:on|off|settings))?|open\s+bluetooth(?:\s+settings)?)$""",
)

private const val PLAYING = """(?:music|song|songs|track|podcast|audio|video|playback)"""
private val PLAY = re("""^(?:play|resume|continue|unpause)(?:\s+(?:the\s+|my\s+)?$PLAYING)?$|^(?:start|resume)\s+(?:the\s+|my\s+)?$PLAYING$""")
private val PAUSE = re("""^pause(?:\s+(?:the\s+|my\s+|this\s+)?$PLAYING)?$|^stop\s+(?:the\s+|my\s+|this\s+)?$PLAYING$""")
private val NEXT = re("""^(?:next|skip)(?:\s+(?:the\s+|this\s+)?(?:song|track|one))?$|^(?:play\s+)?(?:the\s+)?next\s+(?:song|track)$""")
private val PREVIOUS = re(
    """^(?:previous|go back(?:\s+a)?\s+(?:song|track))$|^(?:play\s+)?(?:the\s+)?(?:previous|last)\s+(?:song|track)$""",
)

private fun MatchResult.word(vararg names: String): String? =
    names.firstNotNullOfOrNull { groups[it]?.value }?.lowercase()

/** The control in [core] (the words without "hey Hayz", "please" and the like), or null. */
fun controlIn(core: String): PhoneControl? {
    TORCH.matchEntire(core)?.let { return PhoneControl.Torch(it.word("on", "on2", "on3") == "on") }
    VOLUME.matchEntire(core)?.let { match ->
        val up = match.word("d1", "d2", "d3") == "up" || match.groups["loud"] != null
        return PhoneControl.Volume(if (up) VolumeChange.UP else VolumeChange.DOWN)
    }
    if (VOLUME_MAX.matches(core)) return PhoneControl.Volume(VolumeChange.MAX)
    VOLUME_SET.matchEntire(core)?.let { match ->
        val percent = match.word("n")?.toIntOrNull()?.takeIf { it in 0..100 } ?: return null
        return PhoneControl.Volume(VolumeChange.SET, percent)
    }
    MUTE.matchEntire(core)?.let {
        return PhoneControl.Volume(if (it.word("verb") == "mute") VolumeChange.MUTE else VolumeChange.UNMUTE)
    }
    when {
        SILENT.matches(core) -> return PhoneControl.Ringer(RingerMode.SILENT)
        VIBRATE.matches(core) -> return PhoneControl.Ringer(RingerMode.VIBRATE)
        RING.matches(core) -> return PhoneControl.Ringer(RingerMode.RING)
        BATTERY.matches(core) -> return PhoneControl.Battery
        WIFI.matches(core) -> return PhoneControl.WifiPanel
        BLUETOOTH.matches(core) -> return PhoneControl.BluetoothPanel
        PLAY.matches(core) -> return PhoneControl.Media(MediaKey.PLAY)
        PAUSE.matches(core) -> return PhoneControl.Media(MediaKey.PAUSE)
        NEXT.matches(core) -> return PhoneControl.Media(MediaKey.NEXT)
        PREVIOUS.matches(core) -> return PhoneControl.Media(MediaKey.PREVIOUS)
    }
    return null
}

/** The phone's answer once a control was tried. */
fun controlText(control: PhoneControl, result: ControlResult): String = when (result) {
    is ControlResult.BatteryLevel ->
        "The battery is at ${result.percent}%" + if (result.charging) ", and charging." else "."
    ControlResult.NoTorch -> "This phone has no torch I can use."
    ControlResult.NeedsAccess ->
        "Android asks you to allow Do Not Disturb access for Hayz first. I opened that page; switch Hayz on there and ask again."
    ControlResult.PanelOpened -> when (control) {
        PhoneControl.BluetoothPanel -> "Android only lets you switch Bluetooth yourself, so I opened its settings."
        else -> "Android only lets you switch Wi-Fi yourself, so I opened its panel."
    }
    ControlResult.Failed -> when (control) {
        is PhoneControl.Torch -> "The torch couldn’t be switched. The camera may be in use."
        is PhoneControl.Media -> "No music or video app answered."
        else -> "That didn’t work on this phone."
    }
    ControlResult.Done -> when (control) {
        is PhoneControl.Torch -> if (control.on) "Torch on." else "Torch off."
        is PhoneControl.Volume -> when (control.change) {
            VolumeChange.UP -> "Volume up."
            VolumeChange.DOWN -> "Volume down."
            VolumeChange.MAX -> "Volume at the maximum."
            VolumeChange.MUTE -> "Media sound muted."
            VolumeChange.UNMUTE -> "Media sound back on."
            VolumeChange.SET -> "Volume set to ${control.percent}%."
        }
        is PhoneControl.Ringer -> when (control.mode) {
            RingerMode.SILENT -> "Silent mode on."
            RingerMode.VIBRATE -> "Vibrate mode on."
            RingerMode.RING -> "Ringer on."
        }
        // The phone can't tell whether a music app acted on the button, so the reply doesn't claim it.
        is PhoneControl.Media -> when (control.key) {
            MediaKey.PLAY -> "Asked your music app to play."
            MediaKey.PAUSE -> "Asked your music app to pause."
            MediaKey.NEXT -> "Asked your music app for the next track."
            MediaKey.PREVIOUS -> "Asked your music app for the previous track."
        }
        PhoneControl.Battery, PhoneControl.WifiPanel, PhoneControl.BluetoothPanel -> "Done."
    }
}
