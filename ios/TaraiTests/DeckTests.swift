import UIKit
import XCTest
@testable import Tarai

final class DeckTests: XCTestCase {
    private let deck = Deck.bundled

    func testDeckHas78UniqueCards() {
        XCTAssertEqual(deck.cards.count, 78)
        XCTAssertEqual(Set(deck.cards.map(\.id)).count, 78)
        XCTAssertEqual(deck.cards.filter { $0.arcana == .major }.count, 22)
        for suit in [Suit.wands, .cups, .swords, .pentacles] {
            XCTAssertEqual(deck.cards.filter { $0.suit == suit }.count, 14, "\(suit)")
        }
    }

    func testEveryCardHasTextInBothLanguages() {
        for card in deck.cards {
            for text in [card.name, card.upright, card.reversed] {
                XCTAssertFalse(text.en.isEmpty, card.id)
                XCTAssertFalse(text.uk.isEmpty, card.id)
            }
        }
    }

    func testEveryCardHasAnImage() {
        for card in deck.cards {
            XCTAssertNotNil(UIImage(named: card.imageName), "Missing image for \(card.id)")
        }
        XCTAssertNotNil(UIImage(named: "CardBack"))
    }

    func testSpreadsHaveExpectedSizes() {
        XCTAssertEqual(deck.spread(id: "day")?.cardCount, 1)
        XCTAssertEqual(deck.spread(id: "three")?.cardCount, 3)
        XCTAssertEqual(deck.spread(id: "five")?.cardCount, 5)
        XCTAssertEqual(deck.spread(id: "celtic")?.cardCount, 10)
        XCTAssertFalse(deck.readingSpreads.contains { $0.id == Spread.dayID })
    }

    func testDrawGivesDistinctCardsInPositionOrder() {
        for _ in 0..<200 {
            let drawn = deck.draw(count: 10)
            XCTAssertEqual(drawn.count, 10)
            XCTAssertEqual(Set(drawn.map(\.cardID)).count, 10)
            XCTAssertEqual(drawn.map(\.positionIndex), Array(0..<10))
        }
    }

    func testReversedIsAbout15Percent() {
        var generator = SeededGenerator(seed: 7)
        var reversed = 0
        let total = 20_000
        for _ in 0..<(total / 10) {
            reversed += deck.draw(count: 10, using: &generator).filter(\.isReversed).count
        }
        let ratio = Double(reversed) / Double(total)
        XCTAssertEqual(ratio, Deck.reversedProbability, accuracy: 0.02)
    }

    func testSeededDrawIsReproducible() {
        var first = SeededGenerator(seed: 99)
        var second = SeededGenerator(seed: 99)
        XCTAssertEqual(deck.draw(count: 5, using: &first), deck.draw(count: 5, using: &second))
    }
}
