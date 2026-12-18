import Foundation

/// A tarot layout: a named list of positions, each with its own meaning.
struct Spread: Codable, Identifiable, Hashable, Sendable {
    struct Position: Codable, Hashable, Sendable {
        let title: LocalizedText
        let meaning: LocalizedText
    }

    let id: String
    let name: LocalizedText
    let summary: LocalizedText
    let positions: [Position]

    var cardCount: Int { positions.count }

    /// Spread ids used in code.
    static let dayID = "day"
}

/// A card as it landed in a reading: which card, which way up, in which position.
struct DrawnCard: Codable, Hashable, Identifiable, Sendable {
    let cardID: String
    let isReversed: Bool
    let positionIndex: Int

    var id: Int { positionIndex }
}
