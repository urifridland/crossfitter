import CrossfitterCore
import Foundation
import Security

/// Stores the Arbox session. The password itself is never kept.
enum Keychain {
    private static let query: [CFString: Any] = [
        kSecClass: kSecClassGenericPassword,
        kSecAttrService: "com.urifridland.crossfitter.arbox",
        kSecAttrAccount: "tokens",
    ]

    static var tokens: ArboxClient.Tokens? {
        var result: CFTypeRef?
        let status = SecItemCopyMatching(query.merging([kSecReturnData: true]) { $1 } as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = result as? Data else {
            appLog.error("Reading the Arbox session from the keychain failed with OSStatus \(status)")
            return nil
        }
        return try? JSONDecoder().decode(ArboxClient.Tokens.self, from: data)
    }

    static func store(_ tokens: ArboxClient.Tokens) throws {
        clear()
        let item = query.merging([
            kSecValueData: try JSONEncoder().encode(tokens),
            // Background refresh runs while the phone is locked.
            kSecAttrAccessible: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ]) { $1 }
        let status = SecItemAdd(item as CFDictionary, nil)
        guard status == errSecSuccess else {
            appLog.error("Storing the Arbox session in the keychain failed with OSStatus \(status)")
            throw NSError(domain: NSOSStatusErrorDomain, code: Int(status))
        }
    }

    static func clear() { SecItemDelete(query as CFDictionary) }
}
