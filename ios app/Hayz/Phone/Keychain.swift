// The server key is kept in the iPhone's Keychain: only this phone can read it, only while it is
// unlocked, and it is not carried into backups.

import Foundation
import Security

struct KeychainBox: SecretBox {
    private let service = "com.projectx.pa.ios.token"

    private func query(_ account: String) -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword,
         kSecAttrService as String: service,
         kSecAttrAccount as String: account]
    }

    func seal(_ secret: String) throws -> String {
        let account = UUID().uuidString
        var item = query(account)
        item[kSecValueData as String] = Data(secret.utf8)
        item[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
        let status = SecItemAdd(item as CFDictionary, nil)
        guard status == errSecSuccess else { throw NSError(domain: NSOSStatusErrorDomain, code: Int(status)) }
        return account
    }

    func open(_ sealed: String) -> String? {
        var wanted = query(sealed)
        wanted[kSecReturnData as String] = true
        wanted[kSecMatchLimit as String] = kSecMatchLimitOne
        var found: CFTypeRef?
        guard SecItemCopyMatching(wanted as CFDictionary, &found) == errSecSuccess, let data = found as? Data
        else { return nil }
        return String(data: data, encoding: .utf8)
    }

    func discard(_ sealed: String) { SecItemDelete(query(sealed) as CFDictionary) }
}
