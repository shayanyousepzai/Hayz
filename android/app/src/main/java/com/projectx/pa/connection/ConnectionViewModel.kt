package com.projectx.pa.connection

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projectx.pa.health.HealthClient
import com.projectx.pa.health.HealthState
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the screens know about the server, kept while a screen is rebuilt (for example when the phone
 * turns). The work itself is in [ConnectionRepository].
 */
class ConnectionViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ConnectionRepository(
        DataStoreConnectionStore(application),
        KeystoreBox(),
        ServerClient(),
    )

    /** Null for the moment it takes to read the phone's settings. */
    var info by mutableStateOf<ConnectionInfo?>(null)
        private set

    var health by mutableStateOf(HealthState.NOT_CHECKED)
        private set

    var setupProgress by mutableStateOf(SetupProgress.WAITING)
        private set

    /** The result of the last disconnect, for as long as it is worth showing. */
    var notice by mutableStateOf<DisconnectResult?>(null)
        private set

    var addressRejected by mutableStateOf(false)
        private set

    /** True while disconnecting or saving an address, so a button cannot be pressed twice. */
    var working by mutableStateOf(false)
        private set

    /** Set when Setup should open by itself, until the screen has done so. */
    var setupWanted by mutableStateOf(false)
        private set

    private var checkJob: Job? = null

    val status: LinkStatus
        get() = info?.let { linkStatus(it.setUp, health) } ?: LinkStatus.NOT_CHECKED

    /** Asks the server if it is there. Does nothing while a check is already running. */
    fun check() {
        if (checkJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            val current = refresh()
            health = HealthState.CHECKING
            val ok = withContext(Dispatchers.IO) { HealthClient(current.address).isHealthy() }
            health = if (ok) HealthState.ONLINE else HealthState.OFFLINE
        }
    }

    /**
     * Drops a running check, whose answer may be out of date (an old address, or a key refused a
     * moment ago), and asks again.
     */
    fun checkAgain() {
        checkJob?.cancel()
        check()
    }

    private suspend fun refresh(): ConnectionInfo {
        val current = repository.info()
        // The first time the app is ever opened, Setup opens by itself.
        if (!current.welcomed) {
            setupWanted = true
            try {
                repository.markWelcomed()
            } catch (_: IOException) {
                // Not remembered, so Setup is offered again next time.
            }
        }
        return current.copy(welcomed = true).also { info = it }
    }

    fun setupOpened() {
        setupWanted = false
    }

    /** Called when the Setup screen is opened, so it does not show the last attempt's result. */
    fun startSetup() {
        if (setupProgress != SetupProgress.CONNECTING) setupProgress = SetupProgress.WAITING
    }

    fun setUp(code: String) {
        if (setupProgress == SetupProgress.CONNECTING) return
        setupProgress = SetupProgress.CONNECTING
        viewModelScope.launch {
            val result = repository.setUp(code)
            info = repository.info()
            setupProgress = when (result) {
                is SetUpResult.Connected ->
                    if (result.firstTime) SetupProgress.CONNECTED_FIRST else SetupProgress.CONNECTED
                SetUpResult.BadCode -> SetupProgress.BAD_CODE
                SetUpResult.Unreachable -> SetupProgress.UNREACHABLE
                SetUpResult.Failed -> SetupProgress.FAILED
            }
            if (result is SetUpResult.Connected) notice = null
            checkAgain()
        }
    }

    fun disconnect() = work {
        notice = repository.disconnect()
        info = repository.info()
    }

    fun changeAddress(input: String) = work {
        val change = repository.changeAddress(input)
        addressRejected = change == AddressChange.Invalid
        if (change is AddressChange.Changed) {
            notice = change.disconnected
            info = repository.info()
            health = HealthState.NOT_CHECKED
            setupWanted = true
            checkAgain()
        }
    }

    fun addressEdited() {
        addressRejected = false
    }

    fun clearNotice() {
        notice = null
        addressRejected = false
    }

    private fun work(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try {
                block()
            } catch (_: IOException) {
                // The phone could not save the change. Show what is really saved.
                info = repository.info()
            } finally {
                working = false
            }
        }
    }
}
