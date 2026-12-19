import XCTest
@testable import Tarai

final class AppConfigTests: XCTestCase {
    func testDemoModeFlagIgnoresConfig() {
        let config = AppConfig.load(arguments: ["Tarai", "-demoMode"])
        XCTAssertFalse(config.hasBackend)
        XCTAssertFalse(config.hasPurchases)
        XCTAssertEqual(config.entitlementID, "premium")
    }
}

@MainActor
final class CardOfTheDayTestResetTests: XCTestCase {
    func testRerollZeroKeepsTheNormalCard() {
        let date = Date(timeIntervalSince1970: 1_800_000_000)
        let normal = CardOfTheDay(deck: .bundled, installID: "abc").draw(on: date)
        XCTAssertEqual(CardOfTheDay(deck: .bundled, installID: "abc", testReroll: 0).draw(on: date), normal)
    }

    func testResetTurnsTheCardFaceDownAndDealsAnother() {
        let name = "CardOfTheDayTestResetTests-\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: name)!
        defer { defaults.removePersistentDomain(forName: name) }
        let state = AppState(defaults: defaults)
        state.markCardOfDayRevealed()
        let date = Date()
        let before = CardOfTheDay(deck: .bundled, installID: state.installID, testReroll: state.cardOfDayTestReroll).draw(on: date)

        state.resetCardOfDayForTesting()

        XCTAssertFalse(state.isCardOfDayRevealed())
        XCTAssertEqual(AppState(defaults: defaults).cardOfDayTestReroll, 1, "survives relaunch")
        // A re-roll can land on the same card by chance; across a few re-rolls it must change.
        var cards: Set<String> = [before.cardID]
        for _ in 0..<5 {
            cards.insert(CardOfTheDay(deck: .bundled, installID: state.installID, testReroll: state.cardOfDayTestReroll).draw(on: date).cardID)
            state.resetCardOfDayForTesting()
        }
        XCTAssertGreaterThan(cards.count, 1)
    }
}
