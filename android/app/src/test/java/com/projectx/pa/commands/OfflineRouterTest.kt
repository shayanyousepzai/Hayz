package com.projectx.pa.commands

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineRouterTest {
    // Friday 4 December 2026, 14:00 in India.
    private val now = ZonedDateTime.of(2026, 12, 4, 14, 0, 0, 0, ZoneId.of("Asia/Kolkata"))

    private fun r(text: String, pending: Pending? = null) = route(text, now, pending)

    private fun at(day: Int, hour: Int, minute: Int = 0) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, now.zone)

    @Test
    fun timeAndDate() {
        assertEquals(LocalCommand.TellTime, r("what time is it"))
        assertEquals(LocalCommand.TellTime, r("Hey Hayz, what's the time?"))
        assertEquals(LocalCommand.TellDate, r("what's the date"))
        assertEquals(LocalCommand.TellDate, r("what day is it today"))
    }

    @Test
    fun openingApps() {
        assertEquals(LocalCommand.OpenApp("YouTube"), r("open YouTube"))
        assertEquals(LocalCommand.OpenApp("Spotify"), r("please launch the Spotify app"))
        assertEquals(LocalCommand.ShowNotes, r("open my notes"))
        assertEquals(LocalCommand.ShowReminders, r("open reminders"))
        assertEquals(LocalCommand.ShowMemories, r("open memory"))
    }

    @Test
    fun alarms() {
        assertEquals(LocalCommand.Alarm(6, 30), r("set an alarm for 6:30 am"))
        assertEquals(LocalCommand.Alarm(18, 0), r("alarm at 18:00"))
        assertEquals(LocalCommand.Alarm(7, 0), r("wake me up at 7 in the morning"))
        assertEquals(LocalCommand.Ask(Pending.AlarmAmPm(TimeWords.Ambiguous(6, 0, Day.ANY))), r("set an alarm for 6"))
        assertEquals(LocalCommand.Ask(Pending.AlarmTime), r("set an alarm"))
    }

    @Test
    fun anAlarmAskedAboutIsFinishedByTheAnswer() {
        val asked = Pending.AlarmAmPm(TimeWords.Ambiguous(6, 0, Day.ANY))
        assertEquals(LocalCommand.Alarm(18, 0), r("pm", asked))
        assertEquals(LocalCommand.Alarm(6, 0), r("in the morning", asked))
        assertEquals(LocalCommand.Alarm(7, 15), r("7:15 am", Pending.AlarmTime))
    }

    @Test
    fun timers() {
        assertEquals(LocalCommand.Timer(600), r("set a timer for 10 minutes"))
        assertEquals(LocalCommand.Timer(5_400), r("timer 1 hour 30 minutes"))
        assertEquals(LocalCommand.Timer(300), r("start a 5 minute timer"))
        assertEquals(LocalCommand.Ask(Pending.TimerLength), r("set a timer"))
        assertEquals(LocalCommand.Timer(90), r("90 seconds", Pending.TimerLength))
        assertNull(r("set a timer for 2 days"))
    }

    @Test
    fun notes() {
        assertEquals(LocalCommand.Note("buy milk"), r("note buy milk"))
        assertEquals(LocalCommand.Note("Ali's flight lands at 9"), r("take a note: Ali's flight lands at 9"))
        assertEquals(LocalCommand.Note("the gate code changed"), r("make a note that the gate code changed"))
        assertEquals(LocalCommand.Ask(Pending.NoteText), r("take a note"))
        assertEquals(LocalCommand.Note("call the bank"), r("call the bank", Pending.NoteText))
        assertEquals(LocalCommand.ShowNotes, r("show my notes"))
    }

    @Test
    fun remindersWithTheTimeLast() {
        assertEquals(LocalCommand.Remind("call mum", momentOf(at(4, 18))), r("remind me to call mum at 6 pm"))
        assertEquals(
            LocalCommand.Remind("take 2 pills", momentOf(at(5, 9), tomorrow = true)),
            r("remind me to take 2 pills at 9am tomorrow"),
        )
        assertEquals(LocalCommand.Remind("check the oven", momentOf(at(4, 14, 10))), r("remind me to check the oven in 10 minutes"))
    }

    @Test
    fun remindersWithTheTimeFirst() {
        assertEquals(
            LocalCommand.Remind("call mum", momentOf(at(5, 18), tomorrow = true)),
            r("remind me tomorrow at 6pm to call mum"),
        )
        assertEquals(LocalCommand.Remind("stretch", momentOf(at(4, 15))), r("remind me in an hour to stretch"))
    }

    @Test
    fun aTimePastTodayIsTomorrow() {
        val command = r("remind me to water the plants at 9 am") as LocalCommand.Remind
        assertTrue(command.moment.tomorrow)
        assertEquals(at(5, 9), command.moment.at)
    }

    @Test
    fun aMissingTimeIsAskedForAndTheAnswerFinishesIt() {
        val asked = r("remind me to call mum")
        assertEquals(LocalCommand.Ask(Pending.ReminderTime("call mum", Day.ANY)), asked)
        val pending = (asked as LocalCommand.Ask).pending
        assertEquals(LocalCommand.Remind("call mum", momentOf(at(4, 18))), r("at 6 pm", pending))
    }

    @Test
    fun aDayWithoutATimeIsKeptForTheAnswer() {
        val asked = r("remind me to call mum tomorrow") as LocalCommand.Ask
        assertEquals(Pending.ReminderTime("call mum", Day.TOMORROW), asked.pending)
        assertEquals(LocalCommand.Remind("call mum", momentOf(at(5, 18), tomorrow = true)), r("6pm", asked.pending))
    }

    @Test
    fun anAmbiguousTimeIsAskedAbout() {
        val asked = r("remind me to call mum at 6") as LocalCommand.Ask
        assertEquals(Pending.ReminderAmPm("call mum", TimeWords.Ambiguous(6, 0, Day.ANY)), asked.pending)
        assertEquals(LocalCommand.Remind("call mum", momentOf(at(4, 18))), r("pm", asked.pending))
        assertEquals(LocalCommand.Remind("call mum", momentOf(at(5, 6), tomorrow = true)), r("am", asked.pending))
    }

    @Test
    fun neverMindDropsTheQuestion() {
        assertEquals(LocalCommand.NeverMind, r("never mind", Pending.TimerLength))
    }

    @Test
    fun somethingElseInsteadOfTheAnswerIsRoutedAsUsual() {
        assertEquals(LocalCommand.TellTime, r("what time is it", Pending.ReminderTime("call mum", Day.ANY)))
        assertNull(r("tell me a joke", Pending.AlarmTime))
    }

    @Test
    fun showReminders() {
        assertEquals(LocalCommand.ShowReminders, r("show my reminders"))
        assertEquals(LocalCommand.ShowReminders, r("what are my reminders?"))
    }

    @Test
    fun rememberingInEnglish() {
        assertEquals(LocalCommand.Remember("I parked on level 3"), r("remember that I parked on level 3"))
        assertEquals(LocalCommand.Remember("the wifi box is in the hall"), r("Please remember: the wifi box is in the hall."))
        assertEquals(LocalCommand.Remember("my car is on level 3"), r("my car is on level 3, remember this"))
        assertEquals(LocalCommand.Remember("Ali's birthday is 3 May"), r("don't forget Ali's birthday is 3 May"))
        assertEquals(LocalCommand.Ask(Pending.MemoryText), r("remember"))
        assertEquals(LocalCommand.Remember("passport is in the drawer"), r("passport is in the drawer", Pending.MemoryText))
    }

    @Test
    fun rememberingInTheOtherFourLanguages() {
        assertEquals(LocalCommand.Remember("meri car level 3 pe hai"), r("yaad rakhna ki meri car level 3 pe hai"))
        assertEquals(LocalCommand.Remember("meri car level 3 pe hai"), r("meri car level 3 pe hai, yaad rakhna"))
        assertEquals(LocalCommand.Remember("میری گاڑی لیول 3 پر ہے"), r("یاد رکھنا کہ میری گاڑی لیول 3 پر ہے"))
        assertEquals(LocalCommand.Remember("मेरी कार लेवल 3 पर है"), r("मेरी कार लेवल 3 पर है, याद रखना"))
        assertEquals(LocalCommand.Remember("سيارتي في الطابق الثالث"), r("تذكر أن سيارتي في الطابق الثالث"))
    }

    @Test
    fun askingWhatIsRemembered() {
        assertEquals(LocalCommand.ShowMemories, r("what do you remember"))
        assertEquals(LocalCommand.ShowMemories, r("show my memories"))
        assertEquals(LocalCommand.Recall("parking"), r("what do you remember about parking?"))
        assertEquals(LocalCommand.Recall("Ali's birthday"), r("do you remember Ali's birthday"))
    }

    @Test
    fun deletingShowsMatchesFirst() {
        assertEquals(LocalCommand.Delete("milk", ItemKind.NOTE), r("delete the note about milk"))
        assertEquals(LocalCommand.Delete("call mum", ItemKind.REMINDER), r("cancel my reminder to call mum"))
        assertEquals(LocalCommand.Delete("parking", ItemKind.MEMORY), r("forget parking"))
        assertEquals(LocalCommand.Delete("milk", null), r("delete milk"))
        assertEquals(LocalCommand.Delete("", ItemKind.NOTE, all = true), r("delete all notes"))
    }

    @Test
    fun deleteAllDataIsNotDoneByCommand() {
        assertEquals(LocalCommand.DeleteEverything, r("delete all data"))
        assertEquals(LocalCommand.DeleteEverything, r("delete everything"))
    }

    @Test
    fun cancellingSomethingElseGoesToTheAi() {
        assertNull(r("cancel my subscription"))
        assertNull(r("delete"))
    }

    @Test
    fun help() {
        assertEquals(LocalCommand.Help, r("help"))
        assertEquals(LocalCommand.Help, r("what can you do?"))
    }

    @Test
    fun callsAndMessages() {
        assertEquals(LocalCommand.Call("Ali Khan"), r("call Ali Khan"))
        assertEquals(LocalCommand.Text("Ali", "I'm running late"), r("text Ali saying I'm running late"))
        assertEquals(LocalCommand.Text("Mum", "home by 8"), r("send a text to Mum: home by 8"))
        assertEquals(LocalCommand.WhatsApp("Sara", "see you at 5"), r("whatsapp Sara that see you at 5"))
        assertEquals(LocalCommand.WhatsApp("Sara", "on my way"), r("message Sara on whatsapp saying on my way"))
    }

    @Test
    fun partMatchesAreNotRun() {
        // Who the message is for and what it says cannot be told apart.
        assertNull(r("text Ali I'm late"))
        assertNull(r("call me later"))
        assertNull(r("set an alarm for in 10 minutes"))
        assertNull(r("remind me"))
    }

    @Test
    fun ordinaryChatGoesToTheAi() {
        assertNull(r("tell me a joke"))
        assertNull(r("what's the capital of France?"))
        assertNull(r("write me a poem about notes"))
        assertNull(r("the alarming rise of prices"))
        assertNull(r(""))
    }

    private fun momentOf(at: ZonedDateTime, tomorrow: Boolean = false) = Moment(at, tomorrow)
}
