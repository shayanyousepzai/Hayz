// Sign-in with Google or with an email address, through Firebase Authentication (D-066). Firebase
// keeps the passwords; this app never stores one. The result is a short-lived proof that the server
// swaps for this phone's own key. The iPhone talks to Firebase's public web addresses directly, so no
// Firebase library is needed. Google's own page is opened by the phone (Phone/GoogleSignIn.swift).
// Mirrors android/.../auth/FirebaseSignIn.kt and SignInState.kt.

import CryptoKit
import Foundation

/// What a sign-in attempt came to. `proof` carries the Firebase ID token for the server: never log it.
enum AuthOutcome: Equatable, CustomStringConvertible {
    case proof(idToken: String)
    /// An email account that still has to open the link Firebase sent to this address.
    case verifyEmail(String)
    case resetSent, cancelled, wrongDetails, noAccount, emailTaken, weakPassword, noGoogleAccount
    case tooManyTries, offline, notSetUp, failed

    var description: String {
        if case .proof = self { return "proof(hidden)" }
        return String(describing: progress)
    }

    /// What it means for the screen. A proof is handled before this.
    var progress: SignInProgress {
        switch self {
        case .proof: return .waiting
        case .verifyEmail: return .verifyEmail
        case .resetSent: return .resetSent
        case .cancelled: return .cancelled
        case .wrongDetails: return .wrongDetails
        case .noAccount: return .noAccount
        case .emailTaken: return .emailTaken
        case .weakPassword: return .weakPassword
        case .noGoogleAccount: return .noGoogleAccount
        case .tooManyTries: return .tooManyTries
        case .offline: return .offline
        case .notSetUp: return .notSetUp
        case .failed: return .failed
        }
    }
}

/// Where signing in has got to.
enum SignInProgress: Equatable {
    case waiting, verifyEmail, resetSent, cancelled, wrongDetails, noAccount, emailTaken, weakPassword
    case noGoogleAccount, tooManyTries, offline, notSetUp
    /// The server refused the sign-in, for example a blocked account.
    case refused
    case unreachable, failed, doneFirst, done
}

/// `email` is the address waiting to be verified, shown so the person knows where to look.
struct SignInState: Equatable {
    var progress = SignInProgress.waiting
    var email = ""
    var working = false

    var done: Bool { progress == .done || progress == .doneFirst }
}

/// A rough check before asking Firebase, so a typo is caught on the phone.
func looksLikeEmail(_ text: String) -> Bool {
    tidied(text).range(of: #"^[^\s@]+@[^\s@]+\.[^\s@]+$"#, options: .regularExpression) != nil
}

/// Firebase's own minimum.
let minPasswordLength = 6

/// The Firebase project, read from the GoogleService-Info.plist Firebase gives for an iPhone app.
/// None of it is secret: it ships inside every copy of the app, as on Android (hayz.properties).
struct FirebaseConfig: Equatable {
    let apiKey: String
    let projectId: String
    let bundleId: String
    /// The iPhone's own Google client, for "Continue with Google". Empty if Google was not set up.
    let googleClientId: String
    let reversedClientId: String

    /// Nil when a value Firebase needs is missing.
    init?(_ plist: [String: Any]) {
        func value(_ key: String) -> String { tidied(plist[key] as? String ?? "") }
        apiKey = value("API_KEY")
        projectId = value("PROJECT_ID")
        bundleId = value("BUNDLE_ID")
        googleClientId = value("CLIENT_ID")
        reversedClientId = value("REVERSED_CLIENT_ID")
        // Only plain characters, so nothing in the file can change an address it goes into.
        let plain = #"^[A-Za-z0-9._:-]*$"#
        for part in [apiKey, projectId, bundleId, googleClientId, reversedClientId]
        where part.range(of: plain, options: .regularExpression) == nil { return nil }
        if apiKey.isEmpty || projectId.isEmpty { return nil }
    }

    var hasGoogle: Bool { !googleClientId.isEmpty && !reversedClientId.isEmpty }

    /// Where Google sends the browser back to: the app's own scheme, which Firebase made for it.
    var googleRedirect: String { "\(reversedClientId):/oauth2redirect" }
}

/// What a Firebase refusal means. Its message is a fixed code, sometimes followed by " : " and words.
func authFailure(status: Int, body: Data) -> AuthOutcome {
    let root = (try? JSONSerialization.jsonObject(with: body)) as? [String: Any]
    let message = ((root?["error"] as? [String: Any])?["message"] as? String ?? "").uppercased()
    let code = message.components(separatedBy: " ").first ?? ""
    switch code {
    case "EMAIL_EXISTS": return .emailTaken
    case "WEAK_PASSWORD": return .weakPassword
    case "EMAIL_NOT_FOUND", "USER_DISABLED", "USER_NOT_FOUND": return .noAccount
    case "INVALID_PASSWORD", "INVALID_LOGIN_CREDENTIALS", "INVALID_EMAIL", "MISSING_PASSWORD", "MISSING_EMAIL":
        return .wrongDetails
    case "TOO_MANY_ATTEMPTS_TRY_LATER": return .tooManyTries
    case "OPERATION_NOT_ALLOWED", "CONFIGURATION_NOT_FOUND", "PROJECT_NOT_FOUND": return .notSetUp
    default:
        // A key that is wrong or kept for another kind of app means the setup is not finished.
        if message.contains("API KEY") || message.contains("API_KEY") || message.contains("BLOCKED") { return .notSetUp }
        return status == 429 ? .tooManyTries : .failed
    }
}

// MARK: - Google's sign-in page (OAuth with PKCE)

/// A fresh random string of URL-safe characters.
func randomWords(_ bytes: Int = 32) -> String {
    var generator = SystemRandomNumberGenerator()
    return Data((0..<bytes).map { _ in UInt8.random(in: .min ... .max, using: &generator) }).base64URL
}

extension Data {
    var base64URL: String {
        base64EncodedString().replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}

/// The PKCE challenge for a verifier (RFC 7636, S256).
func codeChallenge(_ verifier: String) -> String { Data(SHA256.hash(data: Data(verifier.utf8))).base64URL }

/// The address of Google's own sign-in page.
func googleSignInURL(_ config: FirebaseConfig, verifier: String, state: String) -> URL? {
    var parts = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")
    parts?.queryItems = [
        URLQueryItem(name: "client_id", value: config.googleClientId),
        URLQueryItem(name: "redirect_uri", value: config.googleRedirect),
        URLQueryItem(name: "response_type", value: "code"),
        URLQueryItem(name: "scope", value: "openid email profile"),
        URLQueryItem(name: "code_challenge", value: codeChallenge(verifier)),
        URLQueryItem(name: "code_challenge_method", value: "S256"),
        URLQueryItem(name: "state", value: state),
        URLQueryItem(name: "prompt", value: "select_account"),
    ]
    return parts?.url
}

/// What came back from Google's page.
enum GoogleAnswer: Equatable {
    case code(String)
    case cancelled
    case failed
}

/// Reads the address Google sent the browser back to. Anything with the wrong state is not ours.
func googleAnswer(_ url: URL, state: String) -> GoogleAnswer {
    let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
    func item(_ name: String) -> String? { items.first { $0.name == name }?.value }
    if item("error") == "access_denied" { return .cancelled }
    guard item("state") == state, let code = item("code"), !code.isEmpty else { return .failed }
    return .code(code)
}

/// Form-encodes fields for Google's token address.
func formBody(_ fields: [(String, String)]) -> Data {
    var allowed = CharacterSet.alphanumerics
    allowed.insert(charactersIn: "-._~")
    return Data(fields.map { name, value in
        "\(name)=\(value.addingPercentEncoding(withAllowedCharacters: allowed) ?? "")"
    }.joined(separator: "&").utf8)
}

// MARK: - Talking to Firebase

/// Firebase's sign-in, over its web addresses. The session lives in memory only, for as long as the
/// Sign in screen needs it (to check a verified address); the app keeps only the server's own key.
@MainActor
final class FirebaseAuth {
    let config: FirebaseConfig
    private let post: (URL, Data, String) async -> (status: Int, body: Data)?

    private struct Session {
        var idToken: String
        var refreshToken: String
        var email: String
    }

    private var session: Session?

    /// `post` sends a body with a content type and returns the answer; nil if the network failed.
    init(config: FirebaseConfig, post: ((URL, Data, String) async -> (status: Int, body: Data)?)? = nil) {
        self.config = config
        let bundle = config.bundleId
        self.post = post ?? { url, body, type in await FirebaseAuth.send(url, body, type, bundle: bundle) }
    }

    private func address(_ method: String) -> URL {
        URL(string: "https://identitytoolkit.googleapis.com/v1/accounts:\(method)?key=\(config.apiKey)")!
    }

    private enum Answer {
        case success([String: Any])
        case failure(AuthOutcome)
    }

    private func call(_ method: String, _ fields: [String: Any]) async -> Answer {
        guard let body = try? JSONSerialization.data(withJSONObject: fields) else { return .failure(.failed) }
        guard let answer = await post(address(method), body, "application/json") else { return .failure(.offline) }
        guard answer.status == 200 else { return .failure(authFailure(status: answer.status, body: answer.body)) }
        guard let root = (try? JSONSerialization.jsonObject(with: answer.body)) as? [String: Any] else { return .failure(.failed) }
        return .success(root)
    }

    private func keep(_ root: [String: Any]) -> Bool {
        guard let idToken = root["idToken"] as? String, let refresh = root["refreshToken"] as? String else { return false }
        session = Session(idToken: idToken, refreshToken: refresh, email: root["email"] as? String ?? "")
        return true
    }

    func withEmail(_ email: String, _ password: String) async -> AuthOutcome {
        switch await call("signInWithPassword", ["email": tidied(email), "password": password, "returnSecureToken": true]) {
        case let .failure(outcome): return outcome
        case let .success(root): return keep(root) ? await proof() : .failed
        }
    }

    /// Makes an account and sends the link that proves the address is theirs.
    func createAccount(_ email: String, _ password: String) async -> AuthOutcome {
        switch await call("signUp", ["email": tidied(email), "password": password, "returnSecureToken": true]) {
        case let .failure(outcome): return outcome
        case let .success(root): return keep(root) ? await proof() : .failed
        }
    }

    /// After Google's page: swaps Google's proof for a Firebase session.
    func withGoogle(idToken: String) async -> AuthOutcome {
        var allowed = CharacterSet.alphanumerics
        allowed.insert(charactersIn: "-._~")
        let token = idToken.addingPercentEncoding(withAllowedCharacters: allowed) ?? ""
        switch await call("signInWithIdp", ["postBody": "id_token=\(token)&providerId=google.com",
                                            "requestUri": "http://localhost", "returnSecureToken": true]) {
        case let .failure(outcome): return outcome
        case let .success(root): return keep(root) ? await proof(google: true) : .failed
        }
    }

    /// After the person opened the link: checks with Firebase again.
    func checkVerified() async -> AuthOutcome { session == nil ? .failed : await proof() }

    func sendVerificationAgain() async -> AuthOutcome {
        guard let session else { return .failed }
        switch await call("sendOobCode", ["requestType": "VERIFY_EMAIL", "idToken": session.idToken]) {
        case let .failure(outcome): return outcome
        case .success: return .verifyEmail(session.email)
        }
    }

    func resetPassword(_ email: String) async -> AuthOutcome {
        switch await call("sendOobCode", ["requestType": "PASSWORD_RESET", "email": tidied(email)]) {
        case let .failure(outcome): return outcome
        case .success: return .resetSent
        }
    }

    func signOut() { session = nil }

    /// A fresh ID token, or a request to verify the email first (only Google accounts skip that).
    private func proof(google: Bool = false) async -> AuthOutcome {
        guard var current = session else { return .failed }
        if !google {
            switch await call("lookup", ["idToken": current.idToken]) {
            case let .failure(outcome): return outcome
            case let .success(root):
                let user = (root["users"] as? [[String: Any]])?.first
                if user?["emailVerified"] as? Bool != true {
                    if case let .failure(outcome) = await call("sendOobCode", ["requestType": "VERIFY_EMAIL", "idToken": current.idToken]) {
                        return outcome
                    }
                    return .verifyEmail(current.email)
                }
            }
        }
        // Refreshed, so a just-verified address shows up in the token the server checks.
        let refresh = URL(string: "https://securetoken.googleapis.com/v1/token?key=\(config.apiKey)")!
        let body = formBody([("grant_type", "refresh_token"), ("refresh_token", current.refreshToken)])
        guard let answer = await post(refresh, body, "application/x-www-form-urlencoded") else { return .offline }
        guard answer.status == 200 else { return authFailure(status: answer.status, body: answer.body) }
        guard let root = (try? JSONSerialization.jsonObject(with: answer.body)) as? [String: Any],
              let idToken = root["id_token"] as? String, looksLikeIdToken(idToken) else { return .failed }
        current.idToken = idToken
        if let next = root["refresh_token"] as? String { current.refreshToken = next }
        session = current
        return .proof(idToken: idToken)
    }

    /// One request. The bundle header lets an API key kept for this iPhone app be used.
    nonisolated static func send(_ url: URL, _ body: Data, _ type: String, bundle: String) async -> (status: Int, body: Data)? {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 15
        configuration.urlCache = nil
        configuration.httpCookieStorage = nil
        let web = URLSession(configuration: configuration)
        defer { web.finishTasksAndInvalidate() }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.httpBody = body
        request.setValue(type, forHTTPHeaderField: "Content-Type")
        if !bundle.isEmpty { request.setValue(bundle, forHTTPHeaderField: "X-Ios-Bundle-Identifier") }
        guard let (data, response) = try? await web.data(for: request), let http = response as? HTTPURLResponse else { return nil }
        return (http.statusCode, Data(data.prefix(64 * 1024)))
    }
}

/// Swaps Google's code for Google's own proof of who signed in.
func googleIdToken(_ config: FirebaseConfig, code: String, verifier: String,
                   post: (URL, Data, String) async -> (status: Int, body: Data)?) async -> String? {
    let body = formBody([("code", code), ("client_id", config.googleClientId), ("redirect_uri", config.googleRedirect),
                         ("code_verifier", verifier), ("grant_type", "authorization_code")])
    guard let answer = await post(URL(string: "https://oauth2.googleapis.com/token")!, body, "application/x-www-form-urlencoded"),
          answer.status == 200,
          let root = (try? JSONSerialization.jsonObject(with: answer.body)) as? [String: Any],
          let token = root["id_token"] as? String, looksLikeIdToken(token) else { return nil }
    return token
}
