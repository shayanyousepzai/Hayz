package com.projectx.pa.commands

import com.projectx.pa.brief.CityAnswer
import com.projectx.pa.heard.HeardMessage
import com.projectx.pa.heard.HeardMessages
import com.projectx.pa.lists.ListItem
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class ListPhone : PhoneSide {
    val items = mutableListOf<ListItem>()
    var controlled: PhoneControl? = null
    var result: ControlResult = ControlResult.Done
    var heard: HeardMessages = HeardMessages.Off

    override suspend fun run(action: com.projectx.pa.actions.PhoneAction) = com.projectx.pa.actions.ActionStatus.DONE
    override suspend fun addNote(text: String): Long? = null
    override suspend fun addReminder(text: String, at: Long): Long? = null
    override suspend fun addMemory(text: String): Long? = null
    override suspend fun memoriesAbout(topic: String) = emptyList<com.projectx.pa.memory.Memory>()
    override suspend fun find(words: String, kind: ItemKind?, all: Boolean) = emptyList<FoundItem>()
    override fun notificationsAllowed() = true
    override fun exactTimingAllowed() = true

    override suspend fun control(control: PhoneControl): ControlResult {
        controlled = control
        return result
    }
    override suspend fun addListItems(list: String, items: List<String>): List<Long> =
        items.map { text -> (this.items.size + 1L).also { this.items += ListItem(it, list, text, false, 0) } }
    override suspend fun listItems() = items.toList()
    override suspend fun tickListItems(ids: List<Long>): Boolean {
        items.replaceAll { if (it.id in ids) it.copy(done = true) else it }
        return true
    }
    override suspend fun setCity(city: String) = CityAnswer.Saved("New Delhi, India")
    override suspend fun takeHeardMessages() = heard
}

class MoreCommandsTest {
    private val now = ZonedDateTime.of(2026, 12, 11, 16, 0, 0, 0, ZoneId.of("Asia/Kolkata"))
    private val phone = ListPhone()

    private fun r(text: String) = route(text, now)
    private fun h(text: String) = runBlocking { handle(r(text)!!, now, phone) }

    @Test
    fun torchVolumeAndSilentMode() {
        assertEquals(LocalCommand.Control(PhoneControl.Torch(true)), r("turn on the torch"))
        assertEquals(LocalCommand.Control(PhoneControl.Torch(false)), r("hey hayz, flashlight off please"))
        assertEquals(LocalCommand.Control(PhoneControl.Torch(true)), r("turn the flashlight on"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.UP)), r("volume up"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.DOWN)), r("turn the volume down"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.UP)), r("louder"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.MAX)), r("max volume"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.SET, 40)), r("set the volume to 40%"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.MUTE)), r("mute"))
        assertEquals(LocalCommand.Control(PhoneControl.Volume(VolumeChange.UNMUTE)), r("unmute the sound"))
        assertNull(r("set the volume to 400"))
        assertEquals(LocalCommand.Control(PhoneControl.Ringer(RingerMode.SILENT)), r("put my phone on silent"))
        assertEquals(LocalCommand.Control(PhoneControl.Ringer(RingerMode.SILENT)), r("silent mode"))
        assertEquals(LocalCommand.Control(PhoneControl.Ringer(RingerMode.VIBRATE)), r("put the phone on vibrate"))
        assertEquals(LocalCommand.Control(PhoneControl.Ringer(RingerMode.RING)), r("turn off silent mode"))
        assertEquals(LocalCommand.Control(PhoneControl.Battery), r("how much battery do I have left?"))
        assertEquals(LocalCommand.Control(PhoneControl.Battery), r("is my phone charging"))
        assertEquals(LocalCommand.Control(PhoneControl.WifiPanel), r("turn on wifi"))
        assertEquals(LocalCommand.Control(PhoneControl.BluetoothPanel), r("turn bluetooth off"))
    }

    @Test
    fun musicButtons() {
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.PLAY)), r("play music"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.PLAY)), r("resume"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.PAUSE)), r("pause the song"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.PAUSE)), r("stop the music"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.NEXT)), r("next song"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.NEXT)), r("skip this track"))
        assertEquals(LocalCommand.Control(PhoneControl.Media(MediaKey.PREVIOUS)), r("previous track"))
        // A song by name is for the AI; "stop" alone is not taken as pause.
        assertNull(r("play despacito"))
        assertNull(r("stop"))
    }

    @Test
    fun controlReplies() {
        assertEquals("Torch on.", h("torch on").text)
        phone.result = ControlResult.BatteryLevel(72, charging = true)
        assertEquals("The battery is at 72%, and charging.", h("battery level").text)
        phone.result = ControlResult.NeedsAccess
        assertTrue(h("silent mode").text.startsWith("Android asks you to allow Do Not Disturb access"))
        phone.result = ControlResult.Done
        assertEquals("Asked your music app to pause.", h("pause").text)
    }

    @Test
    fun listCommands() {
        assertEquals(LocalCommand.ListAdd("shopping", listOf("milk", "eggs", "bread")), r("add milk, eggs and bread to my shopping list"))
        assertEquals(LocalCommand.ListAdd("to-do", listOf("call the bank")), r("add call the bank to my to do list"))
        assertEquals(LocalCommand.ListAdd("to-do", listOf("water plants")), r("put water plants on the list"))
        assertEquals(LocalCommand.ListRead("shopping"), r("what's on my shopping list?"))
        assertEquals(LocalCommand.ListRead("shopping"), r("read my shopping list"))
        assertEquals(LocalCommand.ListTick("shopping", "milk"), r("remove milk from my shopping list"))
        assertEquals(LocalCommand.ListTick("shopping", "milk"), r("tick off milk on the shopping list"))
        assertEquals(LocalCommand.ListClear("shopping"), r("clear my shopping list"))
        assertEquals(LocalCommand.ShowLists, r("show my lists"))
    }

    @Test
    fun listReplies() {
        val added = h("add milk and eggs to my shopping list")
        assertEquals("Added milk and eggs to your shopping list.", added.text)
        assertEquals(listOf(1L, 2L), added.undo?.ids)

        assertEquals("Your shopping list has 2 things:\n• milk\n• eggs", h("what's on my shopping list").text)

        val ticked = h("cross off milk from my shopping list")
        assertEquals("Ticked milk off your shopping list.", ticked.text)
        assertTrue(ticked.undo!!.untick)
        assertEquals("Your shopping list has 1 thing:\n• eggs", h("read my shopping list").text)
        assertEquals("“bread” isn’t on your shopping list.", h("remove bread from my shopping list").text)

        val clear = h("clear my shopping list")
        assertTrue(clear.text.startsWith("Delete all 2 items on your shopping list?"))
        assertEquals(2, clear.toDelete.size)
        assertEquals("Your to-do list is empty.", h("what's on my list").text)
    }

    @Test
    fun briefWeatherCityPhotoAndMessages() {
        assertEquals(LocalCommand.Brief, r("Good morning!"))
        assertEquals(LocalCommand.Brief, r("what does my day look like"))
        assertEquals(LocalCommand.Weather, r("what's the weather like today"))
        assertEquals(LocalCommand.Weather, r("will it rain"))
        assertEquals(LocalCommand.SetCity("New Delhi"), r("my weather city is New Delhi"))
        assertEquals(LocalCommand.SetCity("Dubai"), r("use Dubai for the weather"))
        assertNull(r("use whatsapp"))
        assertEquals(LocalCommand.AskPhoto, r("ask about a photo"))
        assertEquals(LocalCommand.ReadNotifications, r("read my messages"))
        assertEquals(LocalCommand.ReadNotifications, r("any new messages?"))

        assertTrue(h("my weather city is New Delhi").text.startsWith("Weather city set to New Delhi, India."))
        assertEquals(LocalScreen.PHOTO, h("take a photo").open)
    }

    @Test
    fun messagesAreReadOutAndCleared() {
        assertEquals(LocalScreen.MESSAGES, h("read my messages").open)
        phone.heard = HeardMessages.Found(emptyList())
        assertEquals("No new messages from the apps you picked.", h("read my messages").text)
        phone.heard = HeardMessages.Found(
            listOf(HeardMessage("a", "WhatsApp", "Ali", "running late", 1), HeardMessage("b", "Gmail", null, "Your order shipped", 2)),
        )
        assertEquals(
            "2 new messages:\n• Ali on WhatsApp: running late\n• Gmail: Your order shipped\n" +
                "They’re cleared from Hayz now. To answer, say “text” or “WhatsApp” and the name.",
            h("read my messages").text,
        )
    }

    @Test
    fun theDownloadableAppSaysItCantReadMessages() {
        phone.heard = HeardMessages.NotInThisVersion
        val reply = h("read my messages")
        assertTrue(reply.text.startsWith("This version of Hayz can’t read your messages."))
        assertNull(reply.open)
    }

    @Test
    fun olderCommandsStillWork() {
        assertEquals(LocalCommand.Delete("milk", ItemKind.NOTE), r("delete the note about milk"))
        assertEquals(LocalCommand.OpenApp("YouTube"), r("open YouTube"))
        assertEquals(LocalCommand.ShowNotes, r("show my notes"))
    }
}
