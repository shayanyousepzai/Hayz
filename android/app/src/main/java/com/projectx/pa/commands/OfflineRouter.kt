package com.projectx.pa.commands

import java.time.ZonedDateTime

// The phone's own command list (docs/02-FEATURES.md §1 and §3). It is checked before anything is
// sent: a match is handled on the phone, nothing is sent, and the turn is marked "local only".
// Commands are in English first (D-015); the "remember" phrases work in all five languages.
// Text that only partly matches is not run: it goes to the AI as usual.

/** Something a memory, note or reminder search can be narrowed to. */
enum class ItemKind { NOTE, REMINDER, MEMORY, LIST_ITEM }

/** A command the phone understood. */
sealed interface LocalCommand {
    data object TellTime : LocalCommand
    data object TellDate : LocalCommand
    data class OpenApp(val name: String) : LocalCommand
    data class Alarm(val hour: Int, val minute: Int) : LocalCommand
    data class Timer(val seconds: Int) : LocalCommand
    data class Note(val text: String) : LocalCommand
    data object ShowNotes : LocalCommand
    data class Remind(val text: String, val moment: Moment, val repeat: RepeatSaid? = null) : LocalCommand
    data object ShowReminders : LocalCommand
    data class Remember(val fact: String) : LocalCommand
    data object ShowMemories : LocalCommand
    data class Recall(val topic: String) : LocalCommand

    /** Shows what matches and asks before anything is deleted (OC-11). [all] matches every item. */
    data class Delete(val words: String, val kind: ItemKind?, val all: Boolean = false) : LocalCommand

    /** "Delete all data" always needs a tap in Profile (D-034). */
    data object DeleteEverything : LocalCommand
    data object Help : LocalCommand
    data class Call(val name: String) : LocalCommand
    data class Text(val name: String, val body: String) : LocalCommand
    data class WhatsApp(val name: String, val body: String) : LocalCommand

    /** A setting or the music player, worked on the phone. */
    data class Control(val control: PhoneControl) : LocalCommand

    data class ListAdd(val list: String, val items: List<String>) : LocalCommand
    data class ListRead(val list: String) : LocalCommand
    data object ShowLists : LocalCommand

    /** Ticks an item off a list. */
    data class ListTick(val list: String, val item: String) : LocalCommand

    /** Shows a list's items and asks before deleting them. */
    data class ListClear(val list: String) : LocalCommand

    /** The morning brief: the date, the weather, today's reminders, lists and newest note. */
    data object Brief : LocalCommand
    data object Weather : LocalCommand

    /** The city the weather is for. Only its name is sent, to the weather service. */
    data class SetCity(val city: String) : LocalCommand

    /** Opens the camera or photo picker, to ask the AI about a photo. */
    data object AskPhoto : LocalCommand

    /** Reads out the messages Hayz kept from the apps you picked. They stay on the phone. */
    data object ReadNotifications : LocalCommand

    /** A detail is missing; the reply asks for it and [pending] waits for the answer. */
    data class Ask(val pending: Pending) : LocalCommand

    /** "Never mind" while a question was waiting. */
    data object NeverMind : LocalCommand
}

/** A question the phone asked, waiting for its answer in the next message. */
sealed interface Pending {
    /** "Remind me to …" with no time: "What time?" */
    data class ReminderTime(val text: String, val day: Day, val repeat: RepeatSaid? = null) : Pending

    /** "Remind me … at 6": "6 am or 6 pm?" */
    data class ReminderAmPm(val text: String, val time: TimeWords.Ambiguous, val repeat: RepeatSaid? = null) : Pending

    /** "Set an alarm" with no time. */
    data object AlarmTime : Pending

    /** "Set an alarm for 6": "6 am or 6 pm?" */
    data class AlarmAmPm(val time: TimeWords.Ambiguous) : Pending

    /** "Set a timer" with no length: "For how long?" */
    data object TimerLength : Pending

    /** "Remember" with nothing after it: "What should I remember?" */
    data object MemoryText : Pending

    /** "Take a note" with nothing after it. */
    data object NoteText : Pending
}

private val OPTIONS = setOf(RegexOption.IGNORE_CASE)

private fun re(pattern: String) = Regex(pattern, OPTIONS)

// Calling and polite words before a command, and polite words or marks after it.
private val LEAD = re(
    """^[^\p{L}\p{N}]*(?:(?:hey|hi|ok|okay)[\s,]+)?(?:(?:hayz|haze|hays|hayes)\b\.?[\s,]*)?""" +
        """(?:(?:please|pls|plz|kindly|just|can you|could you|will you|would you)[\s,]+)*""",
)
private val TAIL = re("""[\s,]*(?:please|pls|plz|thanks|thank you)?[\s.!?,۔،।؟]*$""")

private val TIME = re("""^(?:what(?:'s| is) the time|what time is it(?: now)?|time|the time|tell me the time|current time)$""")
private val DATE = re(
    """^(?:what(?:'s| is) (?:the date|today'?s date|the day)(?: today)?|what day is (?:it|today)(?: today)?|today'?s date|the date|date)$""",
)
private val HELP = re("""^(?:help|commands|what can you do|what can i say|what do you do)$""")

private val SHOW_NOTES = re("""^(?:show|open|see|list|view)?\s*(?:me\s+)?(?:all\s+)?(?:my\s+)?notes$""")
private val SHOW_REMINDERS = re(
    """^(?:(?:show|open|see|list|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?reminders|my reminders|reminders|what are my reminders)$""",
)
private val SHOW_MEMORIES = re(
    """^(?:(?:show|open|see|list|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?(?:memory|memories)|my memories|memories|""" +
        """what do you remember(?: about me)?|what have you remembered|what do you know about me)$""",
)
private val RECALL = re("""^(?:what do you remember about|do you remember|what did i (?:ask you to )?remember about)\s+(?<topic>.+?)\??$""")

private val NOTE = re(
    """^(?:(?:take|make|add|write|save)\s+(?:a\s+)?note|note(?:\s+down)?|write\s+down|jot\s+down)""" +
        """(?:\s*(?::|,|-)\s*|\s+(?:that|saying)\s+|\s+)(?<text>.+)$""",
)
private val NOTE_EMPTY = re("""^(?:take|make|add|write)\s+(?:a\s+)?note$""")

private val REMEMBER_EN = re(
    """^(?:remember|rmbr|memori[sz]e|don'?t forget|do not forget|never forget)(?:\s+that\b|\s*:)?\s*(?<fact>.*)$""",
)
private val REMEMBER_LATER = re("""^(?<fact>.+?)[\s,;.!-]*(?:and\s+|please\s+)?(?:remember|don'?t forget)\s+(?:this|that|it)$""")
private val REMEMBER_HINGLISH = re("""^(?:ya+d\s*rakh\w*)\s+(?:ki|ke|k)?\s*(?<fact>.+)$""")
private val REMEMBER_HINGLISH_END = re("""^(?<fact>.+?)[\s,]*(?:ye|yeh|isko|is ko|ise)?\s*ya+d\s*rakh\w*$""")
private val REMEMBER_URDU = Regex("""^(?:یاد\s*رکھ\S*)\s+(?:کہ\s+|کے\s+)?(?<fact>.+)$""")
private val REMEMBER_URDU_END = Regex("""^(?<fact>.+?)[\s،,]*(?:یہ\s+|اسے\s+)?یاد\s*رکھ\S*$""")
private val REMEMBER_HINDI = Regex("""^(?:याद\s*रख\S*)\s+(?:कि\s+|की\s+)?(?<fact>.+)$""")
private val REMEMBER_HINDI_END = Regex("""^(?<fact>.+?)[\s,]*(?:यह\s+|ये\s+|इसे\s+)?याद\s*रख\S*$""")
private val REMEMBER_ARABIC = Regex(
    """^(?:(?:من فضلك|رجاء|ارجوك|أرجوك|لو سمحت)\s+)*(?:تذكر(?:ي|وا|ن)?|لا تنس(?:ى|ي|وا)?)(?!\p{L})\s*(?:أن\s+|ان\s+)?(?<fact>.*)$""",
)

private val REMIND = re("""^(?:remind me|set (?:a |me a )?reminder|add (?:a )?reminder|make (?:a )?reminder|reminder)\b[\s:,]*(?<rest>.*)$""")
private val REMIND_JOIN = re("""^(?:to|about|that|for)\s+(?<text>.+)$""")
private val REMIND_TIME_FIRST = re("""^(?<time>.+?)\s+(?:to|about|that)\s+(?<text>.+)$""")

private val ALARM = re(
    """^(?:set|make|add|create)?\s*(?:an?\s+)?alarm(?:\s+(?:for|at))?\s*(?<time>.*)$|^wake me(?:\s+up)?\s*(?<time2>.*)$""",
)
private val TIMER = re(
    """^(?:(?:set|start|make|add|create)\s+)?(?:an?\s+)?timer(?:\s+for)?\s*(?<span>.*)$|""" +
        """^(?:(?:set|start)\s+)?(?:an?\s+)?(?<span2>\d+[\s-]*(?:hours?|hrs?|minutes?|mins?|seconds?|secs?))\s+timer$""",
)

private val DELETE_ALL_DATA = re("""^(?:delete|erase|wipe|remove)\s+(?:all\s+(?:my\s+)?data|everything|all my data)$""")
private val DELETE = re(
    """^(?<verb>delete|remove|erase|cancel)\s+(?:the\s+|my\s+|a\s+)?(?:(?<all>all)\s+(?:my\s+|the\s+)?)?""" +
        """(?:(?<kind>notes?|reminders?|memory|memories)\b)?\s*(?:about|saying|called|for|to|that)?\s*(?<words>.*)$""",
)
private val FORGET = re("""^forget\s+(?:about\s+)?(?:that\s+)?(?<words>.+)$""")
private val NEVER_MIND = re("""^(?:never ?mind|nevermind|cancel|forget it|stop|no)$""")

private val OPEN = re("""^(?:open|launch)\s+(?:the\s+)?(?<app>.+?)(?:\s+app)?$""")

private val CALL = re("""^(?:call|phone|ring|dial)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*)$""")
private val TEXT = re(
    """^(?:text|sms|send (?:an? )?(?:text|sms)(?: message)? to)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*?)\s*(?::|,|\bsaying\b|\bthat\b)\s*(?<body>.+)$""",
)
private val WHATSAPP = re(
    """^(?:whatsapp|send (?:a )?whatsapp(?: message)? to|message)\s+(?<name>[\p{L}][\p{L}\p{M}'. -]*?)""" +
        """(?:\s+on whatsapp)?\s*(?::|,|\bsaying\b|\bthat\b)\s*(?<body>.+)$""",
)

private const val MAX_NAME = 80
private const val MAX_APP = 60
private const val MAX_SMS = 500
private const val MAX_WHATSAPP = 1_000

private fun MatchResult.group(name: String): String? = groups[name]?.value?.trim()?.takeIf { it.isNotEmpty() }

private fun length(text: String) = text.codePointCount(0, text.length)

/** The command in [typed], or null if the phone does not know it and it goes to the AI. */
fun route(typed: String, now: ZonedDateTime, pending: Pending? = null): LocalCommand? {
    val text = typed.trim().replace('’', '\'').replace(Regex("""\s+"""), " ")
    if (text.isEmpty()) return null
    if (pending != null) answer(text, pending, now)?.let { return it }
    val core = text.replace(LEAD, "").replace(TAIL, "").trim()
    if (core.isEmpty()) return null
    return memoryCommand(core) ?: everyOther(core, now)
}

/** The "remember" commands, in all five languages (D-015). */
private fun memoryCommand(core: String): LocalCommand? {
    if (SHOW_MEMORIES.matches(core)) return LocalCommand.ShowMemories
    RECALL.matchEntire(core)?.let { match -> return match.group("topic")?.let { LocalCommand.Recall(it) } }

    val english = REMEMBER_EN.matchEntire(core)
    if (english != null) {
        val fact = english.group("fact")?.trim(' ', '.', ',', ':')
        return if (fact.isNullOrEmpty()) LocalCommand.Ask(Pending.MemoryText) else LocalCommand.Remember(fact)
    }
    for (pattern in listOf(
        REMEMBER_LATER, REMEMBER_HINGLISH, REMEMBER_HINGLISH_END, REMEMBER_URDU, REMEMBER_URDU_END,
        REMEMBER_HINDI, REMEMBER_HINDI_END, REMEMBER_ARABIC,
    )) {
        val match = pattern.matchEntire(core) ?: continue
        val fact = match.group("fact")?.trim(' ', '.', ',', '،', ':', '۔', '।')
        return if (fact.isNullOrEmpty()) LocalCommand.Ask(Pending.MemoryText) else LocalCommand.Remember(fact)
    }
    return null
}

private fun everyOther(core: String, now: ZonedDateTime): LocalCommand? {
    when {
        TIME.matches(core) -> return LocalCommand.TellTime
        DATE.matches(core) -> return LocalCommand.TellDate
        HELP.matches(core) -> return LocalCommand.Help
        SHOW_NOTES.matches(core) -> return LocalCommand.ShowNotes
        SHOW_REMINDERS.matches(core) -> return LocalCommand.ShowReminders
        NOTE_EMPTY.matches(core) -> return LocalCommand.Ask(Pending.NoteText)
        DELETE_ALL_DATA.matches(core) -> return LocalCommand.DeleteEverything
    }
    moreCommand(core)?.let { return it }
    REMIND.matchEntire(core)?.let { return reminder(it.group("rest").orEmpty(), now) }
    TIMER.matchEntire(core)?.let { match ->
        val span = match.group("span") ?: match.group("span2")
            ?: return LocalCommand.Ask(Pending.TimerLength)
        return secondsIn(span)?.takeIf { it in 1..86_400 }?.let { LocalCommand.Timer(it.toInt()) }
    }
    ALARM.matchEntire(core)?.let { match ->
        val words = match.group("time") ?: match.group("time2") ?: return LocalCommand.Ask(Pending.AlarmTime)
        return alarm(words)
    }
    NOTE.matchEntire(core)?.let { match -> return match.group("text")?.let { LocalCommand.Note(it) } }
    DELETE.matchEntire(core)?.let { match -> deletion(match)?.let { return it } }
    FORGET.matchEntire(core)?.let { match ->
        return match.group("words")?.let { LocalCommand.Delete(it, ItemKind.MEMORY) }
    }
    // Calls and messages come before "open", and need a whole match (OC-13 to OC-15).
    WHATSAPP.matchEntire(core)?.let { match -> contactMessage(match, MAX_WHATSAPP)?.let { return LocalCommand.WhatsApp(it.first, it.second) } }
    TEXT.matchEntire(core)?.let { match -> contactMessage(match, MAX_SMS)?.let { return LocalCommand.Text(it.first, it.second) } }
    CALL.matchEntire(core)?.let { match ->
        val name = match.group("name")?.trim(' ', '.')
        return name?.takeIf { length(it) <= MAX_NAME && !it.equals("me", true) && !it.startsWith("me ", true) }?.let { LocalCommand.Call(it) }
    }
    OPEN.matchEntire(core)?.let { match ->
        val app = match.group("app") ?: return null
        return when (app.lowercase()) {
            "notes", "my notes" -> LocalCommand.ShowNotes
            "reminders", "my reminders" -> LocalCommand.ShowReminders
            "memory", "memories", "my memories" -> LocalCommand.ShowMemories
            else -> app.takeIf { length(it) <= MAX_APP }?.let { LocalCommand.OpenApp(it) }
        }
    }
    return null
}

private fun deletion(match: MatchResult): LocalCommand? {
    val kind = when (match.group("kind")?.lowercase()?.take(4)) {
        "note" -> ItemKind.NOTE
        "remi" -> ItemKind.REMINDER
        "memo" -> ItemKind.MEMORY
        else -> null
    }
    val all = match.group("all") != null
    val words = match.group("words").orEmpty()
    // "Cancel" is only about reminders here; "cancel my subscription" is for the AI.
    if (match.group("verb").equals("cancel", ignoreCase = true) && kind != ItemKind.REMINDER) return null
    return when {
        all && kind != null && words.isEmpty() -> LocalCommand.Delete("", kind, all = true)
        words.isNotEmpty() && (kind != null || !all) -> LocalCommand.Delete(words, kind)
        else -> null
    }
}

private fun contactMessage(match: MatchResult, maxBody: Int): Pair<String, String>? {
    val name = match.group("name")?.trim(' ', '.') ?: return null
    val body = match.group("body") ?: return null
    return if (length(name) <= MAX_NAME && length(body) <= maxBody) name to body else null
}

// "for 6" has lost its "at", which a bare number needs to be a time.
private fun alarm(words: String): LocalCommand? = when (val time = timeIn(words) ?: timeIn("at $words")) {
    is TimeWords.Exact -> LocalCommand.Alarm(time.hour, time.minute)
    is TimeWords.Ambiguous -> LocalCommand.Ask(Pending.AlarmAmPm(time))
    is TimeWords.NoTime -> LocalCommand.Ask(Pending.AlarmTime)
    // The clock app takes a time of day; "in 10 minutes" is a timer.
    is TimeWords.After, null -> null
}

/** "remind me to <text> at <time> [tomorrow]", "remind me at <time> to <text>", and the like. */
private fun reminder(said: String, now: ZonedDateTime): LocalCommand? {
    if (said.isEmpty()) return null
    // "every day", "every Monday": taken out first, so the rest reads like a one-off reminder.
    val (rest, repeat) = repeatIn(said) ?: (said to null)
    if (rest.isEmpty()) return null
    // The time first: "remind me tomorrow at 6 to call mum".
    REMIND_TIME_FIRST.matchEntire(rest)?.let { match ->
        val time = timeIn(match.group("time").orEmpty())
        val text = match.group("text")
        if (time != null && text != null) return reminderAt(text, time, now, repeat = repeat)
    }
    // Only a repeat came before "to": "remind me every day to stretch at 6 pm".
    val words = REMIND_JOIN.matchEntire(rest)?.group("text") ?: return null
    // The time last: the longest ending of the words that is only a time.
    val parts = words.split(' ')
    for (i in 1 until parts.size) {
        val time = timeIn(parts.drop(i).joinToString(" ")) ?: continue
        return reminderAt(parts.take(i).joinToString(" ").trimEnd(',', ' '), time, now, repeat = repeat)
    }
    return LocalCommand.Ask(Pending.ReminderTime(words.trim(' ', '.', ','), Day.ANY, repeat))
}

private fun reminderAt(
    text: String,
    time: TimeWords,
    now: ZonedDateTime,
    day: Day = Day.ANY,
    repeat: RepeatSaid? = null,
): LocalCommand {
    // "every morning at 8" says am, "every evening at 7" says pm.
    val sure = if (time is TimeWords.Ambiguous && repeat?.pm != null) time.choose(repeat.pm) else time
    return when (sure) {
        is TimeWords.Exact -> if (repeat == null) {
            LocalCommand.Remind(text, nextMoment(sure.withDay(day), now))
        } else {
            LocalCommand.Remind(text, firstRepeat(sure, repeat, now), repeat)
        }
        // "every day in 10 minutes" has no clock time to come back to.
        is TimeWords.After -> if (repeat == null) LocalCommand.Remind(text, momentAfter(sure, now)) else
            LocalCommand.Ask(Pending.ReminderTime(text, Day.ANY, repeat))
        is TimeWords.Ambiguous -> LocalCommand.Ask(
            Pending.ReminderAmPm(text, if (sure.day == Day.ANY) sure.copy(day = day) else sure, repeat),
        )
        is TimeWords.NoTime -> LocalCommand.Ask(
            Pending.ReminderTime(text, if (sure.day == Day.ANY) day else sure.day, repeat),
        )
    }
}

private fun TimeWords.Exact.withDay(day: Day) = if (this.day == Day.ANY) copy(day = day) else this

private val AM = re("""^(?:am|a\.m\.?|morning|in the morning)$""")
private val PM = re("""^(?:pm|p\.m\.?|evening|in the evening|afternoon|in the afternoon|night|at night|tonight)$""")

/** The answer to a question the phone asked, or null if [text] does not answer it. */
private fun answer(text: String, pending: Pending, now: ZonedDateTime): LocalCommand? {
    val core = text.replace(LEAD, "").replace(TAIL, "").trim()
    if (NEVER_MIND.matches(core)) return LocalCommand.NeverMind
    val pm = when {
        AM.matches(core) -> false
        PM.matches(core) -> true
        else -> null
    }
    return when (pending) {
        is Pending.ReminderAmPm -> if (pm != null) {
            reminderAt(pending.text, pending.time.choose(pm), now, repeat = pending.repeat)
        } else {
            timeIn(core)?.takeUnless { it is TimeWords.NoTime }
                ?.let { reminderAt(pending.text, it, now, pending.time.day, pending.repeat) }
        }
        is Pending.ReminderTime -> timeIn(core)?.let { reminderAt(pending.text, it, now, pending.day, pending.repeat) }
        is Pending.AlarmAmPm -> if (pm != null) {
            pending.time.choose(pm).let { LocalCommand.Alarm(it.hour, it.minute) }
        } else {
            timeIn(core)?.let { alarm(core) }
        }
        Pending.AlarmTime -> timeIn(core)?.let { alarm(core) }
        Pending.TimerLength -> secondsIn(core.removePrefix("for ").trim())
            ?.takeIf { it in 1..86_400 }
            ?.let { LocalCommand.Timer(it.toInt()) }
        // Whatever comes next is what to save; "never mind" was handled above.
        Pending.MemoryText -> LocalCommand.Remember(core)
        Pending.NoteText -> LocalCommand.Note(core)
    }
}
