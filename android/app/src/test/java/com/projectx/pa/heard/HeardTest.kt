package com.projectx.pa.heard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeardTest {
    @Test
    fun anUpdatedNotificationReplacesTheOldOne() {
        val inbox = HeardInbox()
        inbox.keep(HeardMessage("chat-ali", "WhatsApp", "Ali", "hi", 1))
        inbox.keep(HeardMessage("chat-ali", "WhatsApp", "Ali", "running   late", 2))
        assertEquals(listOf("running late"), inbox.takeAll().map { it.text })
        assertEquals(0, inbox.count())
    }

    @Test
    fun onlyTheNewestAreKept() {
        val inbox = HeardInbox(limit = 2)
        for (i in 1..3) inbox.keep(HeardMessage("k$i", "Gmail", null, "m$i", i.toLong()))
        assertEquals(listOf("m2", "m3"), inbox.takeAll().map { it.text })
    }

    @Test
    fun summariesAreNotMessages() {
        assertTrue(isSummary("3 new messages"))
        assertTrue(isSummary("5 messages from 2 chats"))
        assertFalse(isSummary("see you at 3"))
    }
}
