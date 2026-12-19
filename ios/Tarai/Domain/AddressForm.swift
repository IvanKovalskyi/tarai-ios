import Foundation

/// How the cards address the person in Ukrainian, where verbs and adjectives have gender
/// (Ivan, 19.12). Neutral by default: the reading avoids gendered forms.
enum AddressForm: String, CaseIterable, Codable, Sendable {
    case neutral
    case feminine
    case masculine

    var title: LocalizedStringResource {
        switch self {
        case .neutral: "Neutral"
        case .feminine: "Feminine"
        case .masculine: "Masculine"
        }
    }
}
