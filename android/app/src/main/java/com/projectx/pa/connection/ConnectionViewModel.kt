package com.projectx.pa.connection

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.projectx.pa.auth.AuthOutcome
import com.projectx.pa.auth.FirebaseSignIn
import com.projectx.pa.auth.SignInProgress
import com.projectx.pa.auth.SignInState
import com.projectx.pa.auth.toProgress
import com.projectx.pa.health.HealthClient
import com.projectx.pa.health.HealthState
import com.projectx.pa.settings.DeletedAll
import com.projectx.pa.settings.deleteAllData
import com.projectx.pa.voice.VoiceLanguage
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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

    private val app: Application get() = getApplication()

    /** Signing in with Google or email (D-066). */
    var signIn by mutableStateOf(SignInState())
        private set

    /** The result of the last disconnect, for as long as it is worth showing. */
    var notice by mutableStateOf<DisconnectResult?>(null)
        private set

    var addressRejected by mutableStateOf(false)
        private set

    /** The result of the last Delete all data, for as long as it is worth showing. */
    var deleted by mutableStateOf<DeletedAll?>(null)
        private set

    /** True while a setting is being changed or deleted, so a button cannot be pressed twice. */
    var working by mutableStateOf(false)
        private set

    /** Set when Setup should open by itself, until the screen has done so. */
    var setupWanted by mutableStateOf(false)
        private set

    private var checkJob: Job? = null

    val status: LinkStatus
        get() = info?.let { linkStatus(it.setUp, health, it.aiOn) } ?: LinkStatus.NOT_CHECKED

    /** Asks the server if it is there, unless AI is off or a check is already running. */
    fun check() {
        if (checkJob?.isActive == true) return
        checkJob = viewModelScope.launch {
            if (!refresh().aiOn) {
                health = HealthState.NOT_CHECKED
                return@launch
            }
            health = HealthState.CHECKING
            health = when (repository.checkServer { HealthClient(it).isHealthy() }) {
                true -> HealthState.ONLINE
                false -> HealthState.OFFLINE
                null -> HealthState.NOT_CHECKED
            }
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
        deleted = null
        notice = repository.disconnect()
        FirebaseSignIn.signOut(app)
        signIn = SignInState()
        info = repository.info()
    }

    /** Called when the sign-in screen is opened, so it does not show the last attempt's result. */
    fun startSignIn() {
        if (!signIn.working && signIn.progress != SignInProgress.VERIFY_EMAIL) signIn = SignInState()
    }

    fun signInWithGoogle(activity: Activity) = signInStep { FirebaseSignIn.withGoogle(activity) }

    fun signInWithEmail(email: String, password: String) =
        signInStep { FirebaseSignIn.withEmail(app, email, password) }

    fun createAccount(email: String, password: String) =
        signInStep { FirebaseSignIn.createAccount(app, email, password) }

    fun checkVerified() = signInStep { FirebaseSignIn.checkVerified(app) }

    fun sendVerificationAgain() = signInStep { FirebaseSignIn.sendVerificationAgain(app) }

    fun resetPassword(email: String) = signInStep { FirebaseSignIn.resetPassword(app, email) }

    private fun signInStep(step: suspend () -> AuthOutcome) {
        if (signIn.working) return
        signIn = signIn.copy(working = true)
        viewModelScope.launch {
            signIn = try {
                when (val outcome = step()) {
                    is AuthOutcome.Proof -> finishSignIn(outcome.idToken)
                    is AuthOutcome.VerifyEmail -> SignInState(SignInProgress.VERIFY_EMAIL, email = outcome.email)
                    else -> SignInState(outcome.toProgress(), email = signIn.email)
                }
            } catch (_: IOException) {
                SignInState(SignInProgress.FAILED)
            }
        }
    }

    private suspend fun finishSignIn(idToken: String): SignInState {
        val result = repository.signIn(idToken)
        info = repository.info()
        if (result is SetUpResult.Connected) notice = null
        checkAgain()
        return SignInState(
            when (result) {
                is SetUpResult.Connected -> if (result.firstTime) SignInProgress.DONE_FIRST else SignInProgress.DONE
                SetUpResult.BadCode -> SignInProgress.REFUSED
                SetUpResult.Unreachable -> SignInProgress.UNREACHABLE
                SetUpResult.Failed -> SignInProgress.FAILED
            },
        )
    }

    fun acceptAiNotice() {
        viewModelScope.launch {
            try {
                repository.acceptAiNotice()
                info = repository.info()
            } catch (_: IOException) {
                // Not remembered, so it is asked again next time.
            }
        }
    }

    fun setVoiceLanguage(language: VoiceLanguage) = work {
        repository.setVoiceLanguage(language)
        info = repository.info()
    }

    fun setReadAloud(on: Boolean) = work {
        repository.setReadAloud(on)
        info = repository.info()
    }

    fun setAi(on: Boolean) = work {
        // An answer still on its way is no longer wanted.
        checkJob?.cancel()
        health = HealthState.NOT_CHECKED
        repository.setAi(on)
        info = repository.info()
        checkAgain()
    }

    /**
     * Removes the chats, with [deleteChats], and the notes, with [deleteNotes], then the settings
     * and the connection. Calls [onComplete] if everything went.
     */
    fun deleteEverything(
        deleteChats: suspend () -> Boolean,
        deleteNotes: suspend () -> Boolean,
        deleteReminders: suspend () -> Boolean,
        deleteMemories: suspend () -> Boolean,
        onComplete: () -> Unit,
    ) = work {
        checkJob?.cancel()
        health = HealthState.NOT_CHECKED
        val result = deleteAllData(deleteChats, deleteNotes, deleteReminders, deleteMemories, repository::forgetEverything)
        FirebaseSignIn.signOut(app)
        signIn = SignInState()
        notice = null
        addressRejected = false
        setupProgress = SetupProgress.WAITING
        info = repository.info()
        deleted = result
        if (result.complete) onComplete()
        checkAgain()
    }

    fun changeAddress(input: String) = work {
        val change = repository.changeAddress(input)
        addressRejected = change == AddressChange.Invalid
        if (change is AddressChange.Changed) {
            notice = change.disconnected
            info = repository.info()
            health = HealthState.NOT_CHECKED
            deleted = null
            // Setup needs the network, so it does not open by itself while AI is off.
            setupWanted = info?.aiOn == true
            checkAgain()
        }
    }

    fun addressEdited() {
        addressRejected = false
    }

    fun clearNotice() {
        deleted = null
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
