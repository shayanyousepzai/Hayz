// Talking to the PROJECTX backend: health, pairing and chat. Nothing here is ever logged.
// Mirrors android/.../health/HealthClient.kt, connection/ServerClient.kt and chat/ChatClient.kt:
// no redirects, no proxy, no cache, a fresh connection for every request.

import Foundation

/// The laptop server, for testing on a Mac. On an iPhone this is the phone itself.
let localServerAddress = "http://127.0.0.1:8000"

/// The address a new install starts with: the online server on Cloudflare (D-065).
let onlineServerAddress = "https://hayz.shayanyousufzaiwork.workers.dev"

/// Tidies a typed server address, or returns nil if the app must not use it. Only `https` is
/// allowed, except plain `http` to exactly 127.0.0.1 for testing.
func parseServerAddress(_ input: String) -> String? {
    let text = tidied(input)
    if text.unicodeScalars.contains(where: { $0.value <= 0x20 || $0.value == 0x7F || "\\\"<>^`{|}".unicodeScalars.contains($0) }) {
        return nil
    }
    guard let parts = URLComponents(string: text),
          let scheme = parts.scheme?.lowercased(),
          let host = parts.percentEncodedHost, !host.isEmpty, !host.contains("%") else { return nil }
    let secureEnough = scheme == "https" || (scheme == "http" && host == "127.0.0.1")
    if !secureEnough || parts.percentEncodedUser != nil || parts.percentEncodedPassword != nil
        || parts.percentEncodedQuery != nil || parts.percentEncodedFragment != nil { return nil }
    // Only plain letters, digits, dots and hyphens, or a bracketed IPv6 address.
    guard host.range(of: #"^([A-Za-z0-9.-]+|\[[0-9A-Fa-f:.]+\])$"#, options: .regularExpression) != nil else { return nil }
    var port = ""
    if let number = parts.port {
        if !(1...65535).contains(number) { return nil }
        port = ":\(number)"
    }
    var path = parts.percentEncodedPath
    while path.hasSuffix("/") { path.removeLast() }
    return "\(scheme)://\(host)\(port)\(path)"
}

let pairingCodeLength = 8

/// Keeps only what a code can contain: capital letters and digits, eight at most.
func cleanCode(_ input: String) -> String {
    String(input.uppercased().unicodeScalars
        .filter { ("A"..."Z").contains($0) || ("0"..."9").contains($0) }
        .prefix(pairingCodeLength).map(Character.init))
}

// MARK: - One web request

struct WebReply {
    let status: Int
    let body: Data
}

enum WebFailure: Error {
    /// The server could not be reached.
    case unreachable
    /// The server was reached but no answer came in time.
    case noAnswer
}

private final class RequestWatcher: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
    private let lock = NSLock()
    private var sent = false

    private var task: URLSessionTask?

    var reachedServer: Bool {
        lock.lock(); defer { lock.unlock() }
        return sent || (task?.countOfBytesSent ?? 0) > 0
    }

    func urlSession(_ session: URLSession, didCreateTask task: URLSessionTask) {
        lock.lock(); self.task = task; lock.unlock()
    }

    private func markSent() { lock.lock(); sent = true; lock.unlock() }

    func urlSession(_ session: URLSession, task: URLSessionTask, didSendBodyData bytesSent: Int64,
                    totalBytesSent: Int64, totalBytesExpectedToSend: Int64) {
        markSent()
    }

    // A redirect could carry the code, the key or the messages somewhere else.
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}

/// Sends one request on its own connection. Replies longer than `maxReply` bytes are cut.
/// With `connectTimeout`, a server that has taken nothing by then counts as not there.
func webRequest(_ address: String, method: String, body: Data?, token: String?,
                timeout: TimeInterval, maxReply: Int, connectTimeout: TimeInterval? = nil) async throws -> WebReply {
    guard let url = URL(string: address) else { throw WebFailure.unreachable }
    let configuration = URLSessionConfiguration.ephemeral
    configuration.connectionProxyDictionary = [:]
    configuration.requestCachePolicy = .reloadIgnoringLocalAndRemoteCacheData
    configuration.urlCache = nil
    configuration.httpCookieStorage = nil
    configuration.httpShouldSetCookies = false
    configuration.timeoutIntervalForRequest = timeout
    configuration.timeoutIntervalForResource = timeout
    configuration.waitsForConnectivity = false
    let watcher = RequestWatcher()
    let session = URLSession(configuration: configuration, delegate: watcher, delegateQueue: nil)
    defer { session.finishTasksAndInvalidate() }

    var request = URLRequest(url: url)
    request.httpMethod = method
    if let body {
        request.httpBody = body
        request.setValue("application/json; charset=utf-8", forHTTPHeaderField: "Content-Type")
    }
    if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
    let watchdog = connectTimeout.map { limit in
        Task {
            try await Task.sleep(nanoseconds: UInt64(limit * 1_000_000_000))
            if !watcher.reachedServer { session.invalidateAndCancel() }
        }
    }
    defer { watchdog?.cancel() }
    do {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else { throw WebFailure.unreachable }
        return WebReply(status: http.statusCode, body: Data(data.prefix(maxReply)))
    } catch let error as URLError {
        if error.code == .timedOut && watcher.reachedServer { throw WebFailure.noAnswer }
        throw WebFailure.unreachable
    }
}

private func wholly(_ pattern: String, _ text: String) -> [String]? {
    let expression = try! NSRegularExpression(pattern: "\\A(?:\(pattern))\\z")
    guard let match = expression.firstMatch(in: text, range: NSRange(text.startIndex..., in: text)) else { return nil }
    return (0..<match.numberOfRanges).map { index in
        Range(match.range(at: index), in: text).map { String(text[$0]) } ?? ""
    }
}

// MARK: - The three routes

enum PairResult: Equatable, CustomStringConvertible {
    /// The secret that identifies this phone. Never log or show it.
    case connected(token: String)
    case badCode, unreachable, failed

    var description: String {
        switch self {
        case .connected: return "connected(token: hidden)"
        case .badCode: return "badCode"
        case .unreachable: return "unreachable"
        case .failed: return "failed"
        }
    }
}

protocol ServerAPI: Sendable {
    func isHealthy(_ address: String) async -> Bool
    /// Swaps a one-time code for this phone's key.
    func pair(_ address: String, code: String) async -> PairResult
    /// True when the server no longer accepts the key.
    func unpair(_ address: String, token: String) async -> Bool
    /// Swaps a sign-in proof from Google or email (a Firebase ID token, D-066) for this phone's key.
    /// `.badCode` means the server refused the sign-in.
    func signIn(_ address: String, idToken: String) async -> PairResult
}

extension ServerAPI {
    func signIn(_ address: String, idToken: String) async -> PairResult { .failed }
}

/// A Firebase ID token is three base64url parts joined by dots, so it needs no escaping in JSON.
func looksLikeIdToken(_ text: String) -> Bool {
    text.count <= 4096 && text.range(of: #"^[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+$"#, options: .regularExpression) != nil
}

protocol ChatAPI: Sendable {
    func send(_ address: String, token: String, turns: [Turn], clientTime: String, requestId: String) async -> ChatResult
}

struct ServerClient: ServerAPI {
    var timeout: TimeInterval = 10
    var healthTimeout: TimeInterval = 5

    func isHealthy(_ address: String) async -> Bool {
        guard let reply = try? await webRequest("\(address)/v1/health", method: "GET", body: nil, token: nil,
                                                timeout: healthTimeout, maxReply: 256),
              reply.status == 200, let text = String(data: reply.body, encoding: .utf8) else { return false }
        return wholly(#"\s*\{\s*"status"\s*:\s*"ok"\s*\}\s*"#, text) != nil
    }

    func pair(_ address: String, code: String) async -> PairResult {
        // `code` has been through cleanCode, so it needs no escaping.
        do {
            let reply = try await webRequest("\(address)/v1/pair", method: "POST",
                                             body: Data(#"{"code":"\#(code)"}"#.utf8), token: nil,
                                             timeout: timeout, maxReply: 512)
            switch reply.status {
            case 200:
                // The only shape a good answer can have. Anything else is not a key.
                guard let text = String(data: reply.body, encoding: .utf8),
                      let found = wholly(#"\s*\{\s*"token"\s*:\s*"([A-Za-z0-9_-]{20,200})"\s*\}\s*"#, text)
                else { return .failed }
                return .connected(token: found[1])
            case 401: return .badCode
            default: return .failed
            }
        } catch {
            return .unreachable
        }
    }

    func signIn(_ address: String, idToken: String) async -> PairResult {
        if !looksLikeIdToken(idToken) { return .failed }
        do {
            let reply = try await webRequest("\(address)/v1/auth/firebase", method: "POST",
                                             body: Data(#"{"id_token":"\#(idToken)","device_name":"iPhone"}"#.utf8),
                                             token: nil, timeout: timeout, maxReply: 512)
            switch reply.status {
            case 200:
                guard let text = String(data: reply.body, encoding: .utf8),
                      let found = wholly(#"\s*\{\s*"token"\s*:\s*"([A-Za-z0-9_-]{20,200})"\s*\}\s*"#, text)
                else { return .failed }
                return .connected(token: found[1])
            case 401: return .badCode
            default: return .failed
            }
        } catch {
            return .unreachable
        }
    }

    func unpair(_ address: String, token: String) async -> Bool {
        let reply = try? await webRequest("\(address)/v1/unpair", method: "POST", body: Data(), token: token,
                                          timeout: timeout, maxReply: 512)
        // 401: the server already refuses this key, which is what disconnecting is for.
        return reply?.status == 200 || reply?.status == 401
    }
}

struct ChatClient: ChatAPI {
    var timeout: TimeInterval = 30
    var connectTimeout: TimeInterval = 5

    func send(_ address: String, token: String, turns: [Turn], clientTime: String, requestId: String) async -> ChatResult {
        do {
            let reply = try await webRequest(
                "\(address)/v1/chat", method: "POST",
                body: chatRequestBody(turns, clientTime: clientTime, requestId: requestId), token: token,
                timeout: timeout, maxReply: 800_000, connectTimeout: connectTimeout)
            if reply.status == 200 { return parseReply(reply.body) ?? .failed(.other) }
            return .failed(parseRefusal(status: reply.status, body: reply.body))
        } catch WebFailure.noAnswer {
            return .failed(.aiNotAnswering)
        } catch {
            return .failed(.unreachable)
        }
    }
}
