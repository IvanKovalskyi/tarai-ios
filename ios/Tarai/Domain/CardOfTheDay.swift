import Foundation

/// Picks one card per calendar day per install. The same day always gives the same card,
/// so reopening the app doesn't let people re-roll their free card.
struct CardOfTheDay {
    let deck: Deck
    let installID: String
    var calendar: Calendar = .current
    /// Test builds only: changed by "Reset card of the day" to deal a different card. Zero (the
    /// default for everyone else) keeps the normal rule: one fixed card per day.
    var testReroll: Int = 0

    func draw(on date: Date) -> DrawnCard {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        let dayKey = "\(parts.year ?? 0)-\(parts.month ?? 0)-\(parts.day ?? 0)"
        let key = testReroll == 0 ? "\(installID)|\(dayKey)" : "\(installID)|\(dayKey)|reroll-\(testReroll)"
        var generator = SeededGenerator(seed: stableHash(key))
        return deck.draw(count: 1, using: &generator)[0]
    }
}
