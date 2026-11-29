package com.projectx.pa.notes

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** The notes for the Notes screen. The work itself is in [Notes]. */
class NotesViewModel(application: Application) : AndroidViewModel(application) {
    var state by mutableStateOf(NotesState())
        private set

    private val notes = Notes(
        RoomNoteStore(NoteDatabase.of(application).notes()),
        clock = System::currentTimeMillis,
        onChange = { state = it },
    )

    fun refresh() {
        viewModelScope.launch { notes.refresh() }
    }

    /** [id] null writes a new note. */
    fun save(id: Long?, text: String) {
        viewModelScope.launch { if (id == null) notes.add(text) else notes.edit(id, text) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { notes.delete(id) }
    }

    fun deleteAll() {
        viewModelScope.launch { notes.deleteAll() }
    }

    /** Removes every note, for Delete all data. False if the phone could not. */
    suspend fun eraseNotes(): Boolean = notes.deleteAll()
}
