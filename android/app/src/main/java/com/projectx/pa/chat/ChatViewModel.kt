package com.projectx.pa.chat

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projectx.pa.connection.ConnectionRepository
import com.projectx.pa.connection.DataStoreConnectionStore
import com.projectx.pa.connection.KeystoreBox
import com.projectx.pa.connection.ServerClient
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * The current chat. It lives as long as the app does, so a reply still arrives after leaving the
 * screen or turning the phone.
 */
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val connection = ConnectionRepository(
        DataStoreConnectionStore(application),
        KeystoreBox(),
        ServerClient(),
    )
    private val sender = ChatSender(
        ChatClient(),
        credentials = connection::credentials,
        keyRejected = connection::keyRejected,
        // The phone's own time with its offset, so "at 6" means the user's 6.
        now = { OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) },
        newId = { UUID.randomUUID().toString() },
    )

    var state by mutableStateOf(ChatState())
        private set

    /** Goes up after each message that gets no reply, so the connection can be checked again. */
    var failures by mutableIntStateOf(0)
        private set

    /** False if nothing was sent, so the caller keeps what was typed. */
    fun send(typed: String): Boolean = start(state.withNewMessage(typed))

    fun retry(id: Long) {
        start(state.retrying(id))
    }

    private fun start(next: ChatState): Boolean {
        val id = next.waitingFor
        if (next === state || id == null) return false
        state = next
        viewModelScope.launch {
            val result = sender.send(next.messages)
            state = state.answered(id, result)
            if (result is ChatResult.Failed) failures++
        }
        return true
    }
}
