package com.projectx.pa.connection

import com.projectx.pa.voice.VoiceLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the phone remembers about its server. The key is only ever kept locked. */
data class SavedConnection(
    val address: String = DEFAULT_SERVER_ADDRESS,
    val sealedToken: String? = null,
    /** True once Setup has been offered, so it opens by itself only the first time. */
    val welcomed: Boolean = false,
    val hasConnected: Boolean = false,
    /** The user's switch. While false the app sends nothing at all over the network. */
    val aiOn: Boolean = true,
    /** True once the user has read what happens to messages sent to the AI (NFR-06). */
    val aiNoticeSeen: Boolean = false,
    /** The language to speak in, by its name. Null until one is chosen. */
    val voiceLanguage: String? = null,
    /** Whether answers to spoken messages are read aloud. */
    val readAloud: Boolean = true,
)

interface ConnectionStore {
    suspend fun read(): SavedConnection
    suspend fun update(change: (SavedConnection) -> SavedConnection)
}

/** Locks a secret so that only this phone can open it again. */
interface SecretBox {
    fun seal(secret: String): String

    /** Null when it cannot be opened, for example on another phone. */
    fun open(sealed: String): String?
}

data class ConnectionInfo(
    val address: String,
    val setUp: Boolean,
    val welcomed: Boolean,
    val aiOn: Boolean = true,
    val aiNoticeSeen: Boolean = false,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    val readAloud: Boolean = true,
)

/** What a request to the server needs. [token] is the secret: never log or show it. */
data class Credentials(val address: String, val token: String) {
    override fun toString() = "Credentials(address=$address, token=hidden)"
}

sealed interface SetUpResult {
    data class Connected(val firstTime: Boolean) : SetUpResult
    data object BadCode : SetUpResult
    data object Unreachable : SetUpResult
    data object Failed : SetUpResult
}

enum class DisconnectResult {
    SERVER_TOLD,

    /** The phone forgot its key but the server could not be told: sign it out on the computer. */
    ONLY_FORGOTTEN,
}

sealed interface AddressChange {
    data object Invalid : AddressChange
    data object Unchanged : AddressChange

    /** [disconnected] is null when the phone was not connected in the first place. */
    data class Changed(val disconnected: DisconnectResult?) : AddressChange
}

/**
 * Setting up, disconnecting, the server address, the AI switch and the voice choices. Plain Kotlin so
 * it is tested on the computer. Nothing here uses the network while AI is off.
 */
class ConnectionRepository(
    private val store: ConnectionStore,
    private val box: SecretBox,
    private val api: ServerApi,
) {
    suspend fun info(): ConnectionInfo {
        val saved = store.read()
        return ConnectionInfo(
            saved.address,
            setUp = openToken(saved) != null,
            welcomed = saved.welcomed,
            aiOn = saved.aiOn,
            aiNoticeSeen = saved.aiNoticeSeen,
            voiceLanguage = VoiceLanguage.of(saved.voiceLanguage),
            readAloud = saved.readAloud,
        )
    }

    suspend fun aiOn(): Boolean = store.read().aiOn

    suspend fun acceptAiNotice() = store.update { it.copy(aiNoticeSeen = true) }

    suspend fun setAi(on: Boolean) = store.update { it.copy(aiOn = on) }

    suspend fun setVoiceLanguage(language: VoiceLanguage) =
        store.update { it.copy(voiceLanguage = language.name) }

    suspend fun setReadAloud(on: Boolean) = store.update { it.copy(readAloud = on) }

    /** Whether the server answers [isHealthy]. Null, without asking, while AI is off. */
    suspend fun checkServer(isHealthy: (String) -> Boolean): Boolean? {
        val saved = store.read()
        if (!saved.aiOn) return null
        return withContext(Dispatchers.IO) { isHealthy(saved.address) }
    }

    suspend fun markWelcomed() = store.update { it.copy(welcomed = true) }

    /** Null while the phone is not set up. */
    suspend fun credentials(): Credentials? {
        val saved = store.read()
        return openToken(saved)?.let { Credentials(saved.address, it) }
    }

    /** The server no longer accepts [token]. A newer key, saved in the meantime, is kept. */
    suspend fun keyRejected(token: String) {
        val saved = store.read()
        if (openToken(saved) != token) return
        store.update { if (it.sealedToken == saved.sealedToken) it.copy(sealedToken = null) else it }
    }

    suspend fun setUp(code: String): SetUpResult {
        // An incomplete code would only use up one of the server's few tries, and nothing but capital
        // letters and digits may reach the request.
        if (code.length != PAIRING_CODE_LENGTH || code != cleanCode(code)) return SetUpResult.BadCode
        val before = store.read()
        if (!before.aiOn) return SetUpResult.Failed
        return when (val answer = withContext(Dispatchers.IO) { api.pair(before.address, code) }) {
            is PairResult.Connected -> keep(answer.token, firstTime = !before.hasConnected)
            PairResult.BadCode -> SetUpResult.BadCode
            PairResult.Unreachable -> SetUpResult.Unreachable
            PairResult.Failed -> SetUpResult.Failed
        }
    }

    /**
     * Swaps a sign-in proof from Google or email (D-066) for this phone's key.
     * [SetUpResult.BadCode] here means the server refused the sign-in.
     */
    suspend fun signIn(idToken: String): SetUpResult {
        val before = store.read()
        if (!before.aiOn) return SetUpResult.Failed
        return when (val answer = withContext(Dispatchers.IO) { api.signIn(before.address, idToken) }) {
            is PairResult.Connected -> keep(answer.token, firstTime = !before.hasConnected)
            PairResult.BadCode -> SetUpResult.BadCode
            PairResult.Unreachable -> SetUpResult.Unreachable
            PairResult.Failed -> SetUpResult.Failed
        }
    }

    private suspend fun keep(token: String, firstTime: Boolean): SetUpResult = try {
        val sealed = withContext(Dispatchers.IO) { box.seal(token) }
        store.update { it.copy(sealedToken = sealed, hasConnected = true, welcomed = true) }
        SetUpResult.Connected(firstTime)
    } catch (_: Exception) {
        // The phone's key store and storage can fail in several ways; none of them may crash the app.
        SetUpResult.Failed
    }

    /** Forgets the key whatever happens, after trying to tell the server (not while AI is off). */
    suspend fun disconnect(): DisconnectResult {
        val saved = store.read()
        val token = openToken(saved)
        val told = saved.aiOn && token != null &&
            withContext(Dispatchers.IO) { api.unpair(saved.address, token) }
        store.update { it.copy(sealedToken = null) }
        return if (told) DisconnectResult.SERVER_TOLD else DisconnectResult.ONLY_FORGOTTEN
    }

    /** A new address means a new server, so the old key is given up first and never sent to it. */
    suspend fun changeAddress(input: String): AddressChange {
        val address = parseServerAddress(input) ?: return AddressChange.Invalid
        val saved = store.read()
        if (address == saved.address) return AddressChange.Unchanged
        val disconnected = if (saved.sealedToken != null) disconnect() else null
        store.update { it.copy(address = address, sealedToken = null) }
        return AddressChange.Changed(disconnected)
    }

    /**
     * Disconnects and removes every setting. The AI switch stays as it is, because deleting must
     * never start the app sending again. Null if there was no key to give up.
     */
    suspend fun forgetEverything(): DisconnectResult? {
        val disconnected = if (store.read().sealedToken != null) disconnect() else null
        // Welcomed stays true, so Setup does not jump onto the screen straight afterwards.
        store.update { SavedConnection(welcomed = true, aiOn = it.aiOn) }
        return disconnected
    }

    private suspend fun openToken(saved: SavedConnection): String? =
        saved.sealedToken?.let { withContext(Dispatchers.IO) { box.open(it) } }
}
