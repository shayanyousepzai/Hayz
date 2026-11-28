package com.projectx.pa.health

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HealthState { NOT_CHECKED, CHECKING, ONLINE, OFFLINE }

/** Keeps the result while the screen is rebuilt, for example when the phone is turned. */
class HealthViewModel : ViewModel() {
    private val client = HealthClient()

    var state by mutableStateOf(HealthState.NOT_CHECKED)
        private set

    /** Asks the server if it is there. Does nothing while a check is already running. */
    fun check() {
        if (state == HealthState.CHECKING) return
        state = HealthState.CHECKING
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { client.isHealthy() }
            state = if (ok) HealthState.ONLINE else HealthState.OFFLINE
        }
    }
}
