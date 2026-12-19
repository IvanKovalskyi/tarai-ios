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

    /// How readings address the person (grammatical gender in Ukrainian).
    var addressForm: AddressForm {
        didSet { defaults.set(addressForm.rawValue, forKey: Keys.addressForm) }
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

    /// Test builds only: bumped by "Reset card of the day" to deal a different card of the day.
    var cardOfDayTestReroll: Int {
        didSet { defaults.set(cardOfDayTestReroll, forKey: Keys.cardOfDayTestReroll) }
    }

    /// Test builds only: turns today's card face down again and deals a different one.
    func resetCardOfDayForTesting() {
        revealedCardOfDayDate = nil
        cardOfDayTestReroll += 1
    }

    /// Where the home screen's "New reading" button is on screen (global coordinates). The New
    /// reading screen puts its own button at the same height so it doesn't jump between screens.
    var homeButtonFrame: CGRect?

    /// Set by onboarding so the home screen opens the first (free) reading straight away.
    var shouldOpenFirstReading = false

    /// A reading whose cards are dealt but which isn't finished yet, so it survives the app
    /// being closed. Cleared when it finishes or the user leaves it.
    var pendingReading: PendingReading? {
        didSet {
            if let pendingReading, let data = try? JSONEncoder().encode(pendingReading) {
                defaults.set(data, forKey: Keys.pendingReading)
            } else {
                defaults.removeObject(forKey: Keys.pendingReading)
            }
        }
    }

    /// The pending reading if it is recent enough to resume (the server remembers it for 24 hours).
    func resumableReading(now: Date = .now) -> PendingReading? {
        guard let pendingReading, now.timeIntervalSince(pendingReading.dealtAt) < PendingReading.maxAge else { return nil }
        return pendingReading
    }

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
        addressForm = defaults.string(forKey: Keys.addressForm).flatMap(AddressForm.init(rawValue:)) ?? .neutral
        musicEnabled = defaults.object(forKey: Keys.music) as? Bool ?? false
        dailyReminderEnabled = defaults.bool(forKey: Keys.reminder)
        revealedCardOfDayDate = defaults.object(forKey: Keys.dayRevealed) as? Date
        cardOfDayTestReroll = defaults.integer(forKey: Keys.cardOfDayTestReroll)
        pendingReading = defaults.data(forKey: Keys.pendingReading)
            .flatMap { try? JSONDecoder().decode(PendingReading.self, from: $0) }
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
        static let addressForm = "addressForm"
        static let music = "musicEnabled"
        static let reminder = "dailyReminderEnabled"
        static let dayRevealed = "revealedCardOfDayDate"
        static let pendingReading = "pendingReading"
        static let cardOfDayTestReroll = "cardOfDayTestReroll"
    }
}

/// What is needed to put an unfinished reading back on screen: the same cards, which ones are face up.
struct PendingReading: Codable, Hashable, Sendable {
    /// Matches how long the server lets the same reading through again without counting it.
    static let maxAge: TimeInterval = 23 * 60 * 60

    let spreadID: String
    let question: String
    let drawn: [DrawnCard]
    var revealed: Set<Int>
    let dealtAt: Date
}
