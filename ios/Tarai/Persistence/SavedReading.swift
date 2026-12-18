import Foundation
import SwiftData

/// A finished reading kept in the on-device history. Nothing here ever leaves the phone.
@Model
final class SavedReading {
    var id: UUID
    var createdAt: Date
    var question: String
    var spreadID: String
    var cardsData: Data
    var interpretation: String
    var languageCode: String

    init(
        id: UUID = UUID(),
        createdAt: Date = .now,
        question: String,
        spreadID: String,
        cards: [DrawnCard],
        interpretation: String,
        language: AppLanguage
    ) {
        self.id = id
        self.createdAt = createdAt
        self.question = question
        self.spreadID = spreadID
        self.cardsData = (try? JSONEncoder().encode(cards)) ?? Data()
        self.interpretation = interpretation
        self.languageCode = language.rawValue
    }

    var cards: [DrawnCard] {
        (try? JSONDecoder().decode([DrawnCard].self, from: cardsData)) ?? []
    }
}
