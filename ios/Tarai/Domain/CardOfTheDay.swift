import Foundation

/// Picks one card per calendar day per install. The same day always gives the same card,
/// so reopening the app doesn't let people re-roll their free card.
struct CardOfTheDay {
    let deck: Deck
    let installID: String
    var calendar: Calendar = .current

    func draw(on date: Date) -> DrawnCard {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        let dayKey = "\(parts.year ?? 0)-\(parts.month ?? 0)-\(parts.day ?? 0)"
        var generator = SeededGenerator(seed: stableHash("\(installID)|\(dayKey)"))
        return deck.draw(count: 1, using: &generator)[0]
    }
}
