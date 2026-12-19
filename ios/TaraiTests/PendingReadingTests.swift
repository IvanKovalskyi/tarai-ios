import XCTest
@testable import Tarai

@MainActor
final class PendingReadingTests: XCTestCase {
    private func freshDefaults() -> UserDefaults {
        let name = "PendingReadingTests-\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: name)!
        defaults.removePersistentDomain(forName: name)
        return defaults
    }

    private let drawn = [
        DrawnCard(cardID: "major-13", isReversed: false, positionIndex: 0),
        DrawnCard(cardID: "cups-14", isReversed: true, positionIndex: 1),
        DrawnCard(cardID: "major-14", isReversed: false, positionIndex: 2),
    ]

    func testPendingReadingSurvivesRelaunch() {
        let defaults = freshDefaults()
        let dealt = Date(timeIntervalSince1970: 1_800_000_000)
        AppState(defaults: defaults).pendingReading = PendingReading(
            spreadID: "three", question: "Q", drawn: drawn, revealed: [1], dealtAt: dealt)

        let relaunched = AppState(defaults: defaults)
        XCTAssertEqual(relaunched.pendingReading?.drawn, drawn)
        XCTAssertEqual(relaunched.pendingReading?.revealed, [1])
        XCTAssertEqual(relaunched.resumableReading(now: dealt.addingTimeInterval(3600))?.question, "Q")
    }

    func testOldPendingReadingIsNotResumed() {
        let state = AppState(defaults: freshDefaults())
        let dealt = Date(timeIntervalSince1970: 1_800_000_000)
        state.pendingReading = PendingReading(spreadID: "three", question: "", drawn: drawn, revealed: [], dealtAt: dealt)
        XCTAssertNil(state.resumableReading(now: dealt.addingTimeInterval(24 * 3600)))
    }

    func testClearingRemovesItFromStorage() {
        let defaults = freshDefaults()
        let state = AppState(defaults: defaults)
        state.pendingReading = PendingReading(spreadID: "three", question: "", drawn: drawn, revealed: [], dealtAt: .now)
        state.pendingReading = nil
        XCTAssertNil(AppState(defaults: defaults).pendingReading)
    }

    func testResumedSessionKeepsRevealedCards() {
        let spread = Deck.bundled.readingSpreads.first { $0.cardCount == 3 }!
        let session = ReadingSession(spread: spread, question: "", drawn: drawn, revealed: [1, 7])
        XCTAssertEqual(session.revealed, [1], "unknown positions are dropped")
        XCTAssertTrue(session.isRevealed(drawn[1]))
        XCTAssertFalse(session.allRevealed)
    }

    func testResumedSessionWithAllCardsUpGoesStraightToTheReading() {
        let spread = Deck.bundled.readingSpreads.first { $0.cardCount == 3 }!
        let session = ReadingSession(spread: spread, question: "", drawn: drawn, revealed: [0, 1, 2])
        session.begin(service: DemoInterpretationService(deck: .bundled), appUserID: "test")
        XCTAssertEqual(session.phase, .interpreting)
    }
}
