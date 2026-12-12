// Setting up, disconnecting, the server address, the AI switch and the voice choices. Nothing here
// uses the network while AI is off. Mirrors android/.../connection/ConnectionRepository.kt,
// LinkStatus.kt and settings/DeleteAllData.kt.

import Foundation

/// What the phone remembers about its server. The key itself is only ever in the secret box.
struct SavedConnection: Codable, Equatable {
    var address = onlineServerAddress
    var sealedToken: String? = nil
    /// True once Setup has been offered, so it opens by itself only the first time.
    var welcomed = false
    var hasConnected = false
    /// The user's switch. While false the app sends nothing at all over the network.
    var aiOn = true
    /// True once the user has read what happens to messages sent to the AI.
    var aiNoticeSeen = false
    var voiceLanguage: String? = nil
    var readAloud = true
}

protocol ConnectionStore {
    func read() -> SavedConnection
    func write(_ saved: SavedConnection) throws
}

/// Keeps a secret so that only this phone can open it again.
protocol SecretBox {
    func seal(_ secret: String) throws -> String
    /// Nil when it cannot be opened.
    func open(_ sealed: String) -> String?
    func discard(_ sealed: String)
}

struct ConnectionInfo: Equatable {
    var address: String
    var setUp: Bool
    var welcomed: Bool
    var aiOn: Bool
    var aiNoticeSeen: Bool
    var voiceLanguage: VoiceLanguage
    var readAloud: Bool
}

/// What a request to the server needs. `token` is the secret: never log or show it.
struct Credentials: Equatable, CustomStringConvertible {
    let address: String
    let token: String
    var description: String { "Credentials(address: \(address), token: hidden)" }
}

enum SetUpResult: Equatable {
    case connected(firstTime: Bool)
    case badCode, unreachable, failed
}

enum DisconnectResult: Equatable {
    case serverTold
    /// The phone forgot its key but the server could not be told: sign it out on the computer.
    case onlyForgotten
}

enum AddressChange: Equatable {
    case invalid, unchanged
    /// `disconnected` is nil when the phone was not connected in the first place.
    case changed(disconnected: DisconnectResult?)
}

@MainActor
final class ConnectionRepository {
    private let store: ConnectionStore
    private let box: SecretBox
    private let api: ServerAPI

    init(store: ConnectionStore, box: SecretBox, api: ServerAPI) {
        self.store = store
        self.box = box
        self.api = api
        // Installs from before the online server (D-065) start on it too, unless they ever connected.
        let saved = store.read()
        if saved.address == localServerAddress && !saved.hasConnected && saved.sealedToken == nil {
            try? update { $0.address = onlineServerAddress }
        }
    }

    private func update(_ change: (inout SavedConnection) -> Void) throws {
        var saved = store.read()
        change(&saved)
        try store.write(saved)
    }

    private func openToken(_ saved: SavedConnection) -> String? {
        saved.sealedToken.flatMap { box.open($0) }
    }

    /// Removes the key from the settings and from the secret box.
    private func forgetKey() throws {
        let old = store.read().sealedToken
        try update { $0.sealedToken = nil }
        if let old { box.discard(old) }
    }

    func info() -> ConnectionInfo {
        let saved = store.read()
        return ConnectionInfo(
            address: saved.address, setUp: openToken(saved) != nil, welcomed: saved.welcomed, aiOn: saved.aiOn,
            aiNoticeSeen: saved.aiNoticeSeen, voiceLanguage: VoiceLanguage.of(saved.voiceLanguage),
            readAloud: saved.readAloud)
    }

    func aiOn() -> Bool { store.read().aiOn }
    func markWelcomed() throws { try update { $0.welcomed = true } }
    func acceptAiNotice() throws { try update { $0.aiNoticeSeen = true } }
    func setAi(_ on: Bool) throws { try update { $0.aiOn = on } }
    func setVoiceLanguage(_ language: VoiceLanguage) throws { try update { $0.voiceLanguage = language.rawValue } }
    func setReadAloud(_ on: Bool) throws { try update { $0.readAloud = on } }

    /// Whether the server answers. Nil, without asking, while AI is off.
    func checkServer() async -> Bool? {
        let saved = store.read()
        if !saved.aiOn { return nil }
        return await api.isHealthy(saved.address)
    }

    /// Nil while the phone is not set up.
    func credentials() -> Credentials? {
        let saved = store.read()
        return openToken(saved).map { Credentials(address: saved.address, token: $0) }
    }

    /// The server no longer accepts `token`. A newer key, saved in the meantime, is kept.
    func keyRejected(_ token: String) {
        if openToken(store.read()) != token { return }
        try? forgetKey()
    }

    func setUp(_ code: String) async -> SetUpResult {
        // An incomplete code would only use up one of the server's few tries.
        if code.count != pairingCodeLength || code != cleanCode(code) { return .badCode }
        let before = store.read()
        if !before.aiOn { return .failed }
        switch await api.pair(before.address, code: code) {
        case let .connected(token): return keep(token, for: before.address, firstTime: !before.hasConnected)
        case .badCode: return .badCode
        case .unreachable: return .unreachable
        case .failed: return .failed
        }
    }

    /// Swaps a sign-in with Google or email (D-066) for this phone's own key.
    func signIn(_ idToken: String) async -> SetUpResult {
        let before = store.read()
        if !before.aiOn { return .failed }
        switch await api.signIn(before.address, idToken: idToken) {
        case let .connected(token): return keep(token, for: before.address, firstTime: !before.hasConnected)
        case .badCode: return .badCode
        case .unreachable: return .unreachable
        case .failed: return .failed
        }
    }

    private func keep(_ token: String, for address: String, firstTime: Bool) -> SetUpResult {
        // The address may have been changed while the code was on its way.
        if store.read().address != address { return .failed }
        do {
            let old = store.read().sealedToken
            let sealed = try box.seal(token)
            try update {
                $0.sealedToken = sealed
                $0.hasConnected = true
                $0.welcomed = true
            }
            if let old { box.discard(old) }
            return .connected(firstTime: firstTime)
        } catch {
            return .failed
        }
    }

    /// Forgets the key whatever happens, after trying to tell the server (not while AI is off).
    @discardableResult
    func disconnect() async throws -> DisconnectResult {
        let saved = store.read()
        var told = false
        if saved.aiOn, let token = openToken(saved) { told = await api.unpair(saved.address, token: token) }
        try forgetKey()
        return told ? .serverTold : .onlyForgotten
    }

    /// A new address means a new server, so the old key is given up first and never sent to it.
    func changeAddress(_ input: String) async throws -> AddressChange {
        guard let address = parseServerAddress(input) else { return .invalid }
        let saved = store.read()
        if address == saved.address { return .unchanged }
        var disconnected: DisconnectResult? = nil
        if saved.sealedToken != nil { disconnected = try await disconnect() }
        try forgetKey()
        try update { $0.address = address }
        return .changed(disconnected: disconnected)
    }

    /// Disconnects and removes every setting. The AI switch stays as it is, because deleting must
    /// never start the app sending again. Nil if there was no key to give up.
    func forgetEverything() async throws -> DisconnectResult? {
        var disconnected: DisconnectResult? = nil
        if store.read().sealedToken != nil { disconnected = try await disconnect() }
        // Welcomed stays true, so Setup does not jump onto the screen straight afterwards.
        var fresh = SavedConnection()
        fresh.welcomed = true
        fresh.aiOn = store.read().aiOn
        try store.write(fresh)
        return disconnected
    }
}

/// Whether the server answered the last health check.
enum HealthState: Equatable { case notChecked, checking, online, offline }

/// What the corner label says.
enum LinkStatus: Equatable { case notChecked, checking, online, offline, setupNeeded, aiOff }

func linkStatus(setUp: Bool, health: HealthState, aiOn: Bool = true) -> LinkStatus {
    if !aiOn { return .aiOff }
    if !setUp { return .setupNeeded }
    switch health {
    case .notChecked: return .notChecked
    case .checking: return .checking
    case .online: return .online
    case .offline: return .offline
    }
}

/// How far the Setup screen has got.
enum SetupProgress: Equatable { case waiting, connecting, badCode, unreachable, failed, connectedFirst, connected }

/// - complete: false if something is still on the phone.
/// - connection: whether the server was told, or nil if there was no key to give up.
struct DeletedAll: Equatable {
    let complete: Bool
    let connection: DisconnectResult?
}

/// Removes the chats and notes, then everything else kept on the phone (reminders, memories, lists,
/// small settings), then the settings and the connection. One failing does not stop the others.
@MainActor
func deleteAllData(chats: () -> Bool, notes: () -> Bool, others: () -> Bool = { true },
                   connection: () async throws -> DisconnectResult?) async -> DeletedAll {
    let chatsGone = chats()
    let notesGone = notes()
    let othersGone = others()
    do {
        let result = try await connection()
        return DeletedAll(complete: chatsGone && notesGone && othersGone, connection: result)
    } catch {
        return DeletedAll(complete: false, connection: nil)
    }
}
