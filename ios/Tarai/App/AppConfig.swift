import Foundation

/// Keys for the backend and purchases. They live in `Config.plist`, which is git-ignored;
/// copy `Config.example.plist` to `Config.plist` and fill it in. Without it the app runs in
/// demo mode: readings are composed from the bundled card meanings and purchases are simulated.
struct AppConfig: Sendable {
    let readingFunctionURL: URL?
    let supabaseAnonKey: String?
    let revenueCatAPIKey: String?
    /// RevenueCat entitlement that unlocks AI readings.
    let entitlementID: String

    var hasBackend: Bool { readingFunctionURL != nil && supabaseAnonKey != nil }
    var hasPurchases: Bool { revenueCatAPIKey != nil }

    static let shared = AppConfig.load()

    static func load(bundle: Bundle = .main, arguments: [String] = ProcessInfo.processInfo.arguments) -> AppConfig {
        var values: [String: String] = [:]
        // UI tests pass -demoMode so they never reach the real server, even when Config.plist exists.
        if !arguments.contains("-demoMode"), let url = bundle.url(forResource: "Config", withExtension: "plist"),
           let data = try? Data(contentsOf: url),
           let plist = try? PropertyListSerialization.propertyList(from: data, format: nil) as? [String: Any] {
            for (key, value) in plist {
                if let string = value as? String, !string.isEmpty, !string.hasPrefix("YOUR_") {
                    values[key] = string
                }
            }
        }
        return AppConfig(
            readingFunctionURL: values["READING_FUNCTION_URL"].flatMap(URL.init(string:)),
            supabaseAnonKey: values["SUPABASE_ANON_KEY"],
            revenueCatAPIKey: values["REVENUECAT_API_KEY"],
            entitlementID: values["REVENUECAT_ENTITLEMENT_ID"] ?? "premium"
        )
    }
}
