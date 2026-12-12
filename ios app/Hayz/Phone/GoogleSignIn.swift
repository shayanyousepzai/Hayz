// "Continue with Google": Google's own sign-in page in the iPhone's secure browser sheet. Hayz never
// sees the password. Google sends back a one-time code, which is swapped for Google's proof and then
// for a Firebase sign-in (Core/SignIn.swift). Nothing here is kept.

import AuthenticationServices
import UIKit

@MainActor
final class GoogleSignIn: NSObject, ASWebAuthenticationPresentationContextProviding {
    private var running: ASWebAuthenticationSession?

    /// Google's proof of who signed in, or why there is none.
    func signIn(_ config: FirebaseConfig) async -> Result<String, GoogleProblem> {
        guard config.hasGoogle else { return .failure(.notSetUp) }
        let verifier = randomWords(48)
        let state = randomWords(16)
        guard let page = googleSignInURL(config, verifier: verifier, state: state) else { return .failure(.failed) }
        let back: URL? = await withCheckedContinuation { answer in
            let session = ASWebAuthenticationSession(url: page, callbackURLScheme: config.reversedClientId) { url, _ in
                answer.resume(returning: url)
            }
            session.presentationContextProvider = self
            // Each sign-in starts afresh, so another person's Google session on this phone is not reused.
            session.prefersEphemeralWebBrowserSession = true
            running = session
            if !session.start() { answer.resume(returning: nil) }
        }
        running = nil
        guard let back else { return .failure(.cancelled) }
        switch googleAnswer(back, state: state) {
        case .cancelled: return .failure(.cancelled)
        case .failed: return .failure(.failed)
        case let .code(code):
            let token = await googleIdToken(config, code: code, verifier: verifier) { url, body, type in
                await FirebaseAuth.send(url, body, type, bundle: config.bundleId)
            }
            return token.map { .success($0) } ?? .failure(.offline)
        }
    }

    nonisolated func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        MainActor.assumeIsolated {
            UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
                .flatMap(\.windows).first { $0.isKeyWindow } ?? ASPresentationAnchor()
        }
    }
}

enum GoogleProblem: Error { case notSetUp, cancelled, offline, failed }
