import Foundation
import Observation

/// Small pieces of app state kept in UserDefaults: install id, onboarding, the free reading,
/// the card of the day and the user's sound and reminder settings.
@MainActor
@Observable
final class AppState {
    private let defaults: UserDefaults

    let installID: String

    var hasCompletedOnboarding: Bool {
        didSet { defaults.set(hasCompletedOnboarding, forKey: Keys.onboarding) }
    }

    /// The first AI reading after install is free. The server enforces this too.
    var hasUsedFreeReading: Bool {
        didSet { defaults.set(hasUsedFreeReading, forKey: Keys.freeReading) }
    }

    var soundEnabled: Bool {
        didSet { defaults.set(soundEnabled, forKey: Keys.sound) }
    }

    var musicEnabled: Bool {
        didSet { defaults.set(musicEnabled, forKey: Keys.music) }
    }

    var dailyReminderEnabled: Bool {
        didSet { defaults.set(dailyReminderEnabled, forKey: Keys.reminder) }
    }

    /// The day (start of day) whose card of the day has been turned over.
    var revealedCardOfDayDate: Date? {
        didSet { defaults.set(revealedCardOfDayDate, forKey: Keys.dayRevealed) }
    }

    /// Set by onboarding so the home screen opens the first (free) reading straight away.
    var shouldOpenFirstReading = false

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        // UI tests launch with this flag to start from a fresh install.
        if ProcessInfo.processInfo.arguments.contains("-resetState"),
           let domain = Bundle.main.bundleIdentifier {
            defaults.removePersistentDomain(forName: domain)
        }
        if let id = defaults.string(forKey: Keys.installID) {
            installID = id
        } else {
            installID = UUID().uuidString
            defaults.set(installID, forKey: Keys.installID)
        }
        hasCompletedOnboarding = defaults.bool(forKey: Keys.onboarding)
        hasUsedFreeReading = defaults.bool(forKey: Keys.freeReading)
        soundEnabled = defaults.object(forKey: Keys.sound) as? Bool ?? true
        musicEnabled = defaults.object(forKey: Keys.music) as? Bool ?? false
        dailyReminderEnabled = defaults.bool(forKey: Keys.reminder)
        revealedCardOfDayDate = defaults.object(forKey: Keys.dayRevealed) as? Date
    }

    func isCardOfDayRevealed(on date: Date = .now, calendar: Calendar = .current) -> Bool {
        guard let revealed = revealedCardOfDayDate else { return false }
        return calendar.isDate(revealed, inSameDayAs: date)
    }

    func markCardOfDayRevealed(on date: Date = .now, calendar: Calendar = .current) {
        revealedCardOfDayDate = calendar.startOfDay(for: date)
    }

    /// Whether the user may start an AI reading right now.
    func canStartReading(isSubscribed: Bool) -> Bool {
        isSubscribed || !hasUsedFreeReading
    }

    private enum Keys {
        static let installID = "installID"
        static let onboarding = "hasCompletedOnboarding"
        static let freeReading = "hasUsedFreeReading"
        static let sound = "soundEnabled"
        static let music = "musicEnabled"
        static let reminder = "dailyReminderEnabled"
        static let dayRevealed = "revealedCardOfDayDate"
    }
}
