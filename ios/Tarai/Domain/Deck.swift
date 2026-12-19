import Foundation

/// The bundled deck and spreads, loaded once from JSON in the app bundle.
struct Deck: Sendable {
    let cards: [Card]
    let spreads: [Spread]
    private let cardsByID: [String: Card]

    init(cards: [Card], spreads: [Spread]) {
        self.cards = cards
        self.spreads = spreads
        self.cardsByID = Dictionary(uniqueKeysWithValues: cards.map { ($0.id, $0) })
    }

    func card(id: String) -> Card? { cardsByID[id] }

    func spread(id: String) -> Spread? { spreads.first { $0.id == id } }

    /// Spreads the user can pick for a new reading (the card of the day has its own screen).
    var readingSpreads: [Spread] { spreads.filter { $0.id != Spread.dayID } }

    /// Chance that a drawn card lands reversed (Ivan's decision, 19.12: 15%).
    static let reversedProbability = 0.15

    /// Draws `count` different cards. Each card lands reversed with `reversedProbability`.
    func draw<G: RandomNumberGenerator>(count: Int, using generator: inout G) -> [DrawnCard] {
        precondition(count <= cards.count, "Cannot draw more cards than the deck has")
        let picked = cards.shuffled(using: &generator).prefix(count)
        return picked.enumerated().map { index, card in
            DrawnCard(cardID: card.id, isReversed: Double.random(in: 0..<1, using: &generator) < Self.reversedProbability, positionIndex: index)
        }
    }

    func draw(count: Int) -> [DrawnCard] {
        var generator = SystemRandomNumberGenerator()
        return draw(count: count, using: &generator)
    }
}

extension Deck {
    private struct CardsFile: Decodable { let cards: [Card] }
    private struct SpreadsFile: Decodable { let spreads: [Spread] }

    enum LoadError: Error { case missingResource(String) }

    static func load(from bundle: Bundle = .main) throws -> Deck {
        func data(_ name: String) throws -> Data {
            guard let url = bundle.url(forResource: name, withExtension: "json") else {
                throw LoadError.missingResource(name)
            }
            return try Data(contentsOf: url)
        }
        let decoder = JSONDecoder()
        let cards = try decoder.decode(CardsFile.self, from: data("deck")).cards
        let spreads = try decoder.decode(SpreadsFile.self, from: data("spreads")).spreads
        return Deck(cards: cards, spreads: spreads)
    }

    /// The deck bundled with the app. Missing content is a build error, so crashing loudly is right.
    static let bundled: Deck = {
        do { return try Deck.load() } catch { fatalError("Bundled deck is missing or invalid: \(error)") }
    }()
}
