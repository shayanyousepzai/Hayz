package com.projectx.pa.reminders

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** The reminders for the Reminders screen. The work itself is in [Reminders]. */
class RemindersViewModel(application: Application) : AndroidViewModel(application) {
    var state by mutableStateOf(RemindersState())
        private set

    /** Whether reminders can be seen, and on time. Read again when the screen opens. */
    var canNotify by mutableStateOf(true)
        private set
    var onTime by mutableStateOf(true)
        private set

    private val reminders = phoneReminders(application) { state = it }

    init {
        // Opening the app also catches up on reminders, in case the phone stopped its restart message.
        viewModelScope.launch { restoreReminders(application) }
    }

    fun refresh() {
        checkPermissions()
        viewModelScope.launch { reminders.refresh() }
    }

    fun checkPermissions() {
        canNotify = notificationsAllowed(getApplication<Application>())
        onTime = exactTimingAllowed(getApplication<Application>())
    }

    fun delete(id: Long) {
        viewModelScope.launch { reminders.delete(id) }
    }

    /** Removes the reminders already shown, keeping the ones still to come. */
    fun deletePast() {
        viewModelScope.launch { for (past in state.past) reminders.delete(past.id) }
    }

    fun deleteAll() {
        viewModelScope.launch { reminders.deleteAll() }
    }

    /** Removes every reminder, for Delete all data. False if the phone could not. */
    suspend fun eraseReminders(): Boolean = reminders.deleteAll()
}
