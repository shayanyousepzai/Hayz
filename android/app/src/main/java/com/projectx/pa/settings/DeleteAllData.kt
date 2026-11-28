package com.projectx.pa.settings

import com.projectx.pa.connection.DisconnectResult
import java.io.IOException

/**
 * What Delete all data managed to do.
 *
 * @param complete false if something is still on the phone.
 * @param connection whether the server was told, or null if there was no key to give up.
 */
data class DeletedAll(val complete: Boolean, val connection: DisconnectResult?)

/** Removes the chats, then the settings and the connection. One failing does not stop the other. */
suspend fun deleteAllData(
    deleteChats: suspend () -> Boolean,
    forgetConnection: suspend () -> DisconnectResult?,
): DeletedAll {
    val chatsGone = deleteChats()
    return try {
        DeletedAll(complete = chatsGone, forgetConnection())
    } catch (_: IOException) {
        DeletedAll(complete = false, null)
    }
}
