package com.projectx.pa.lists

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** The lists for the Lists screen. The work itself is in [Lists]. */
class ListsViewModel(application: Application) : AndroidViewModel(application) {
    var state by mutableStateOf(ListsState())
        private set

    private val lists = phoneLists(application) { state = it }

    fun refresh() {
        viewModelScope.launch { lists.refresh() }
    }

    fun add(list: String, text: String) {
        viewModelScope.launch { lists.add(list, listOf(text)) }
    }

    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { lists.setDone(id, done) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { lists.delete(id) }
    }

    fun clearDone(list: String) {
        viewModelScope.launch { lists.clearDone(list) }
    }

    fun deleteList(list: String) {
        viewModelScope.launch { lists.deleteList(list) }
    }

    /** Removes every list, for Delete all data. False if the phone could not. */
    suspend fun eraseLists(): Boolean = lists.deleteAll()
}
