package com.projectx.pa.settings

import com.projectx.pa.connection.DisconnectResult
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DeleteAllDataTest {

    private val done = mutableListOf<String>()

    private fun delete(
        chatsGo: Boolean = true,
        connection: () -> DisconnectResult? = { DisconnectResult.SERVER_TOLD },
    ) = runBlocking {
        deleteAllData(
            deleteChats = {
                done += "chats"
                chatsGo
            },
            forgetConnection = {
                done += "connection"
                connection()
            },
        )
    }

    @Test
    fun itRemovesTheChatsAndTheConnection() {
        assertEquals(DeletedAll(complete = true, DisconnectResult.SERVER_TOLD), delete())
        assertEquals(listOf("chats", "connection"), done)
    }

    @Test
    fun itPassesOnThatTheServerCouldNotBeTold() {
        val result = delete(connection = { DisconnectResult.ONLY_FORGOTTEN })

        assertEquals(DeletedAll(complete = true, DisconnectResult.ONLY_FORGOTTEN), result)
    }

    @Test
    fun chatsThatWillNotGoStillLeaveTheConnectionForgottenAndAreReported() {
        assertEquals(DeletedAll(complete = false, DisconnectResult.SERVER_TOLD), delete(chatsGo = false))
        assertEquals(listOf("chats", "connection"), done)
    }

    @Test
    fun settingsThatCannotBeRemovedAreReported() {
        val result = delete(connection = { throw IOException("disk") })

        assertEquals(DeletedAll(complete = false, null), result)
    }
}
