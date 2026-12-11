package com.projectx.pa.commands

import com.projectx.pa.actions.ActionStatus
import com.projectx.pa.actions.PhoneAction
import com.projectx.pa.brief.BriefFacts
import com.projectx.pa.brief.CityAnswer
import com.projectx.pa.brief.WeatherAnswer
import com.projectx.pa.heard.HeardMessages
import com.projectx.pa.lists.ListItem
import com.projectx.pa.chat.Suggestion
import com.projectx.pa.memory.MAX_MEMORY_CHARS
import com.projectx.pa.memory.Memory
import com.projectx.pa.memory.looksSecret
import com.projectx.pa.memory.usableMemory
import com.projectx.pa.notes.MAX_NOTE_CHARS
import com.projectx.pa.notes.fitsInANote
import com.projectx.pa.reminders.MAX_REMINDER_CHARS
import com.projectx.pa.reminders.Repeat
import com.projectx.pa.reminders.repeatWords
import com.projectx.pa.brief.briefText
import com.projectx.pa.brief.cityText
import com.projectx.pa.brief.weatherText
import com.projectx.pa.reminders.usableReminder
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Carrying out a command the phone understood, and the words of its reply. Replies are in English,
// like the other offline command words (D-015), and short and calm (D-030). Nothing here is sent.

/** A screen a command opens. */
enum class LocalScreen { NOTES, REMINDERS, MEMORY, SETTINGS, LISTS, PHOTO, MESSAGES }

/** One note, reminder or memory found for "delete …". */
data class FoundItem(val kind: ItemKind, val id: Long, val text: String, val at: Long? = null)

/**
 * What can be undone straight after it was made (Undo, docs/04-ANDROID-PERMISSIONS.md §3 level 1).
 *
 * @param more other items made by the same command, such as several list items.
 * @param untick true when list items were ticked off: Undo puts them back instead of deleting them.
 */
data class Undo(val kind: ItemKind, val id: Long, val more: List<Long> = emptyList(), val untick: Boolean = false) {
    val ids: List<Long> get() = listOf(id) + more
}

/**
 * The phone's answer to a command.
 *
 * @param suggestion a call or message card, which still needs your yes (D-016).
 * @param toDelete items to delete if you tap Delete (D-029).
 * @param pending a question waiting for its answer.
 */
data class LocalReply(
    val text: String,
    val suggestion: Suggestion? = null,
    val undo: Undo? = null,
    val open: LocalScreen? = null,
    val toDelete: List<FoundItem> = emptyList(),
    val pending: Pending? = null,
)

/** What the phone can do for a command. Each returns null if it could not. */
interface PhoneSide {
    /** Hands an alarm, timer or app to the phone. */
    suspend fun run(action: PhoneAction): ActionStatus

    suspend fun addNote(text: String): Long?
    suspend fun addReminder(text: String, at: Long): Long?

    /** A reminder that comes back ("every Monday"). Null if it could not be saved. */
    suspend fun addRepeatingReminder(text: String, at: Long, repeat: Repeat): Long? = null
    suspend fun addMemory(text: String): Long?
    suspend fun memoriesAbout(topic: String): List<Memory>?

    /** The notes, upcoming reminders and memories that match, or every one of a kind for [all]. */
    suspend fun find(words: String, kind: ItemKind?, all: Boolean): List<FoundItem>?

    /** False if Hayz may not show notifications, so a reminder would go unseen. */
    fun notificationsAllowed(): Boolean

    /** False if the phone may run reminders a little late. */
    fun exactTimingAllowed(): Boolean

    /** Works a setting or the music player. */
    suspend fun control(control: PhoneControl): ControlResult = ControlResult.Failed

    /** Adds items to a list; their numbers, or null if they could not be saved. */
    suspend fun addListItems(list: String, items: List<String>): List<Long>? = null

    /** Every list item, or null if they could not be read. */
    suspend fun listItems(): List<ListItem>? = null

    /** Ticks list items off. False if that failed. */
    suspend fun tickListItems(ids: List<Long>): Boolean = false

    /** Reminders due today, the newest note and open list items, for the brief. Null if unreadable. */
    suspend fun briefFacts(now: ZonedDateTime): BriefFacts? = null

    suspend fun weather(): WeatherAnswer = WeatherAnswer.NoCity

    suspend fun setCity(city: String): CityAnswer = CityAnswer.Unreachable

    /** The messages kept from the apps you picked; they are cleared once read out. */
    suspend fun takeHeardMessages(): HeardMessages = HeardMessages.Off
}

private const val MAX_LISTED = 5

private val CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH)
private val SHORT_DATE = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** "6:00 PM today", "9:00 AM tomorrow", or "8:00 AM on Sat 6 Dec". */
fun whenWords(at: ZonedDateTime, now: ZonedDateTime): String = at.format(CLOCK) + " " + dayWords(at, now)

/** "today", "tomorrow" or "on Sat 6 Dec". */
fun dayWords(at: ZonedDateTime, now: ZonedDateTime): String = when (at.toLocalDate()) {
    now.toLocalDate() -> "today"
    now.toLocalDate().plusDays(1) -> "tomorrow"
    else -> "on " + at.format(SHORT_DATE)
}

private fun durationWords(seconds: Int): String {
    val parts = listOf(seconds / 3600 to "hour", seconds % 3600 / 60 to "minute", seconds % 60 to "second")
        .filter { it.first > 0 }
        .map { (amount, unit) -> "$amount $unit" + if (amount == 1) "" else "s" }
    return parts.joinToString(" ")
}

private fun clockWords(hour: Int, minute: Int): String =
    java.time.LocalTime.of(hour, minute).format(CLOCK)

/** Carries out [command] and says what happened. */
suspend fun handle(command: LocalCommand, now: ZonedDateTime, phone: PhoneSide): LocalReply = when (command) {
    LocalCommand.TellTime -> LocalReply("It’s ${now.format(CLOCK)}.")
    LocalCommand.TellDate -> LocalReply("It’s ${now.format(LONG_DATE)}.")
    LocalCommand.Help -> LocalReply(HELP)
    LocalCommand.NeverMind -> LocalReply("Okay, dropped it.")
    LocalCommand.DeleteEverything -> LocalReply(
        "Delete all data is in Profile, under Your data. It always needs a tap there.",
        open = LocalScreen.SETTINGS,
    )
    LocalCommand.ShowNotes -> LocalReply("Here are your notes.", open = LocalScreen.NOTES)
    LocalCommand.ShowReminders -> LocalReply("Here are your reminders.", open = LocalScreen.REMINDERS)
    LocalCommand.ShowMemories -> LocalReply(
        "Here’s what you asked me to remember. It stays on this phone.",
        open = LocalScreen.MEMORY,
    )
    is LocalCommand.Ask -> LocalReply(question(command.pending), pending = command.pending)
    is LocalCommand.OpenApp -> LocalReply(
        when (phone.run(PhoneAction.OpenApp(command.name))) {
            ActionStatus.DONE -> "Opening ${command.name}."
            ActionStatus.NOT_FOUND -> "No app called ${command.name} was found."
            ActionStatus.SEVERAL -> "More than one app matches ${command.name}. Try its full name."
            else -> "That didn’t work. ${command.name} didn’t open."
        },
    )
    is LocalCommand.Alarm -> {
        val time = clockWords(command.hour, command.minute)
        LocalReply(handedText(phone.run(PhoneAction.Alarm(command.hour, command.minute, null)), "Alarm for $time"))
    }
    is LocalCommand.Timer -> {
        val length = durationWords(command.seconds)
        LocalReply(handedText(phone.run(PhoneAction.Timer(command.seconds, null)), "Timer for $length"))
    }
    is LocalCommand.Note -> note(command.text, phone)
    is LocalCommand.Remind -> remind(command, now, phone)
    is LocalCommand.Remember -> remember(command.fact, phone)
    is LocalCommand.Recall -> recall(command.topic, phone)
    is LocalCommand.Delete -> deletion(command, phone, now)
    is LocalCommand.Call -> LocalReply(
        "Check who it’s for, then say or tap yes.",
        suggestion = Suggestion("call_contact", mapOf("name" to command.name)),
    )
    is LocalCommand.Text -> LocalReply(
        "Check the message, then say or tap yes.",
        suggestion = Suggestion("send_sms", mapOf("name" to command.name, "body" to command.body)),
    )
    is LocalCommand.WhatsApp -> LocalReply(
        "Check the message. WhatsApp opens with it ready, and you tap Send there.",
        suggestion = Suggestion("whatsapp_message", mapOf("name" to command.name, "body" to command.body)),
    )
    is LocalCommand.Control -> LocalReply(controlText(command.control, phone.control(command.control)))
    is LocalCommand.ListAdd -> listAdd(command, phone)
    is LocalCommand.ListRead -> listRead(command.list, phone)
    is LocalCommand.ListTick -> listTick(command, phone)
    is LocalCommand.ListClear -> listClear(command.list, phone)
    LocalCommand.ShowLists -> LocalReply("Here are your lists. They stay on this phone.", open = LocalScreen.LISTS)
    LocalCommand.Brief -> LocalReply(briefText(now, phone.briefFacts(now), phone.weather()))
    LocalCommand.Weather -> LocalReply(weatherText(phone.weather()))
    is LocalCommand.SetCity -> LocalReply(cityText(phone.setCity(command.city), command.city))
    LocalCommand.AskPhoto -> LocalReply(
        "Take or pick a photo, then ask about it. The photo and your question go to Google, like chat, and the photo isn’t kept.",
        open = LocalScreen.PHOTO,
    )
    LocalCommand.ReadNotifications -> heardText(phone.takeHeardMessages())
}

private fun handedText(status: ActionStatus, what: String): String = when (status) {
    ActionStatus.DONE -> "$what. Check the clock app that opened."
    ActionStatus.NO_APP -> "No clock app on this phone could take it."
    else -> "That didn’t work. The clock app didn’t answer."
}

private fun question(pending: Pending): String = when (pending) {
    is Pending.ReminderTime -> "What time should I remind you?"
    is Pending.ReminderAmPm -> "Is that ${pending.time.hour} am or ${pending.time.hour} pm?"
    Pending.AlarmTime -> "What time should the alarm go off?"
    is Pending.AlarmAmPm -> "Is that ${pending.time.hour} am or ${pending.time.hour} pm?"
    Pending.TimerLength -> "For how long?"
    Pending.MemoryText -> "What should I remember? It stays on this phone."
    Pending.NoteText -> "What should the note say?"
}

private suspend fun note(text: String, phone: PhoneSide): LocalReply {
    if (!fitsInANote(text)) return LocalReply("That’s too long for one note ($MAX_NOTE_CHARS characters at most).")
    val id = phone.addNote(text) ?: return LocalReply("That note couldn’t be saved. Try again.")
    return LocalReply("Saved in your notes.", undo = Undo(ItemKind.NOTE, id))
}

private suspend fun remind(command: LocalCommand.Remind, now: ZonedDateTime, phone: PhoneSide): LocalReply {
    val text = usableReminder(command.text)
        ?: return LocalReply("That’s too long for a reminder ($MAX_REMINDER_CHARS characters at most).")
    val at = command.moment.at
    val millis = at.toInstant().toEpochMilli()
    val repeat = command.repeat?.repeat
    val id = (if (repeat == null) phone.addReminder(text, millis) else phone.addRepeatingReminder(text, millis, repeat))
        ?: return LocalReply("That reminder couldn’t be set. Try again.")
    val warnings = buildList {
        if (!phone.notificationsAllowed()) add("Notifications are off for Hayz, so you won’t be alerted. Allow them on the Reminders screen.")
        if (!phone.exactTimingAllowed()) add("It may come a few minutes late. Exact timing can be allowed on the Reminders screen.")
    }
    val main = if (repeat == null) {
        "Reminder set for ${whenWords(at, now)}: $text."
    } else {
        "Reminder set ${repeatWords(repeat, millis, now.zone)} at ${at.format(CLOCK)}, starting ${dayWords(at, now)}: $text."
    }
    return LocalReply((listOf(main) + warnings).joinToString(" "), undo = Undo(ItemKind.REMINDER, id))
}

private suspend fun remember(fact: String, phone: PhoneSide): LocalReply {
    val words = usableMemory(fact)
        ?: return LocalReply(
            if (fact.isBlank()) "Nothing to remember." else "That’s too long to remember ($MAX_MEMORY_CHARS characters at most).",
        )
    // §5: a password or card number is better not saved, so a spoken or typed one is not.
    if (looksSecret(words)) {
        return LocalReply(
            "That looks like a password or card number, so I didn’t save it. If you’re sure, add it on the Memory screen.",
        )
    }
    val id = phone.addMemory(words) ?: return LocalReply("That couldn’t be saved. Try again.")
    return LocalReply(
        "Saved to memory: $words\nIt stays on this phone and is never sent to the AI.",
        undo = Undo(ItemKind.MEMORY, id),
    )
}

private suspend fun recall(topic: String, phone: PhoneSide): LocalReply {
    val found = phone.memoriesAbout(topic) ?: return LocalReply("Your memories couldn’t be read.")
    if (found.isEmpty()) return LocalReply("Nothing saved about $topic.", open = null)
    val lines = found.take(MAX_LISTED).joinToString("\n") { "• ${it.text}" }
    val more = if (found.size > MAX_LISTED) "\nAnd ${found.size - MAX_LISTED} more on the Memory screen." else ""
    return LocalReply("You asked me to remember:\n$lines$more")
}

private fun kindWord(kind: ItemKind) = when (kind) {
    ItemKind.NOTE -> "Note"
    ItemKind.REMINDER -> "Reminder"
    ItemKind.MEMORY -> "Memory"
    ItemKind.LIST_ITEM -> "Item"
}

private fun itemLine(item: FoundItem, now: ZonedDateTime): String {
    val time = item.at?.let { " (" + whenWords(Instant.ofEpochMilli(it).atZone(now.zone), now) + ")" }.orEmpty()
    val text = item.text.lineSequence().first().let { if (it.length > 80) it.take(79) + "…" else it }
    return "• ${kindWord(item.kind)}: $text$time"
}

private suspend fun deletion(command: LocalCommand.Delete, phone: PhoneSide, now: ZonedDateTime): LocalReply {
    val found = phone.find(command.words, command.kind, command.all)
        ?: return LocalReply("Your saved items couldn’t be read.")
    if (found.isEmpty()) {
        val what = when (command.kind) {
            ItemKind.NOTE -> "notes"
            ItemKind.REMINDER -> "upcoming reminders"
            ItemKind.MEMORY -> "memories"
            ItemKind.LIST_ITEM -> "list items"
            null -> "notes, reminders or memories"
        }
        return LocalReply(if (command.all) "There are no $what." else "No $what match “${command.words}”.")
    }
    val lines = found.take(MAX_LISTED).joinToString("\n") { itemLine(it, now) }
    val more = if (found.size > MAX_LISTED) "\nAnd ${found.size - MAX_LISTED} more." else ""
    val question = if (found.size == 1) "Delete this? It can’t be undone." else "Delete these ${found.size}? It can’t be undone."
    return LocalReply("$question\n$lines$more", toDelete = found)
}

/** The reply after Undo. */
fun undoneText(kind: ItemKind, done: Boolean, untick: Boolean = false): String = if (!done) {
    "That couldn’t be undone. You can change it on its screen."
} else {
    when (kind) {
        ItemKind.NOTE -> "Undone. The note is gone."
        ItemKind.REMINDER -> "Undone. The reminder is cancelled."
        ItemKind.MEMORY -> "Undone. That memory is gone."
        ItemKind.LIST_ITEM -> if (untick) "Undone. It’s back on the list." else "Undone. Taken off the list."
    }
}

/** The reply after "delete …" was answered. */
fun deletedText(count: Int, failed: Int): String = when {
    count == 0 && failed == 0 -> "Kept. Nothing was deleted."
    failed > 0 -> "$failed couldn’t be deleted. Try again on its screen."
    count == 1 -> "Deleted."
    else -> "Deleted all $count."
}

private val HELP = """
    Things I can do on this phone, even offline:
    • “What time is it” or “what’s the date”
    • “Open YouTube”
    • “Set an alarm for 6:30 am” or “set a timer for 10 minutes”
    • “Note buy milk” or “show my notes”
    • “Remind me to call Mum at 6 pm tomorrow” or “show my reminders”
    • “Remind me every Monday at 9 am to pay rent”
    • “Remember I parked on level 3” or “what do you remember about parking”
    • “Delete the note about milk” or “forget parking”
    • “Call Ali”, “text Ali saying I’m late”, “WhatsApp Sara saying hi”
    Anything else goes to the AI when it’s on.
""".trimIndent()
