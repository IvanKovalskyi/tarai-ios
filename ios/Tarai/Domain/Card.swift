import Foundation

/// Languages the app ships content for.
enum AppLanguage: String, Codable, CaseIterable, Sendable {
    case en
    case uk

    /// The language the UI is currently shown in, following the system setting.
    static var current: AppLanguage {
        let code = Locale.current.language.languageCode?.identifier ?? "en"
        return code == "uk" ? .uk : .en
    }
}

/// A piece of text bundled in both languages.
struct LocalizedText: Codable, Hashable, Sendable {
    let en: String
    let uk: String

    func value(for language: AppLanguage = .current) -> String {
        switch language {
        case .en: en
        case .uk: uk
        }
    }
}

enum Arcana: String, Codable, Sendable {
    case major
    case minor
}

enum Suit: String, Codable, Sendable {
    case wands, cups, swords, pentacles
}

/// One of the 78 cards of the Rider-Waite-Smith deck.
struct Card: Codable, Identifiable, Hashable, Sendable {
    let id: String
    let arcana: Arcana
    let suit: Suit?
    let rank: Int
    let name: LocalizedText
    let upright: LocalizedText
    let reversed: LocalizedText

    /// Asset catalog name of the card's scan.
    var imageName: String { id }

    func meaning(isReversed: Bool, language: AppLanguage = .current) -> String {
        (isReversed ? reversed : upright).value(for: language)
    }
}
