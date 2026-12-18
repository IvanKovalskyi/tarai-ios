import XCTest
@testable import Tarai

/// Streams fixed chunks, or fails with a given error.
private struct StubInterpreter: InterpretationService {
    var chunks: [String] = ["The cards ", "say hello."]
    var error: InterpretationError?

    func interpret(_ request: InterpretationRequest) -> AsyncThrowingStream<String, Error> {
        AsyncThrowingStream { continuation in
            for chunk in chunks { continuation.yield(chunk) }
            if let error { continuation.finish(throwing: error) } else { continuation.finish() }
        }
    }
}

@MainActor
final class ReadingSessionTests: XCTestCase {
    private func makeSession() -> ReadingSession {
        ReadingSession(spread: Deck.bundled.spread(id: "three")!, question: "Will it work?")
    }

    private func waitForStream(_ session: ReadingSession) async {
        for _ in 0..<100 where !session.streamFinished && session.error == nil {
            try? await Task.sleep(for: .milliseconds(10))
        }
    }

    func testTextIsHiddenUntilEveryCardIsRevealed() async {
        let session = makeSession()
        session.begin(service: StubInterpreter(), appUserID: "user")
        await waitForStream(session)

        XCTAssertEqual(session.phase, .revealing)
        XCTAssertEqual(session.visibleInterpretation, "")

        session.reveal(session.drawn[0])
        session.reveal(session.drawn[1])
        XCTAssertFalse(session.allRevealed)
        XCTAssertEqual(session.visibleInterpretation, "")

        session.reveal(session.drawn[2])
        XCTAssertTrue(session.allRevealed)
        XCTAssertEqual(session.phase, .finished)
        XCTAssertEqual(session.visibleInterpretation, "The cards say hello.")
        XCTAssertTrue(session.wasAccepted)
    }

    func testErrorShowsAfterReveal() async {
        let session = makeSession()
        session.begin(service: StubInterpreter(chunks: [], error: .subscriptionRequired), appUserID: "user")
        await waitForStream(session)
        XCTAssertEqual(session.phase, .revealing)

        session.revealAll()
        XCTAssertEqual(session.phase, .failed(.subscriptionRequired))
        XCTAssertFalse(session.wasAccepted)
    }

    func testRevealingTwiceDoesNotChangeAnything() async {
        let session = makeSession()
        session.begin(service: StubInterpreter(), appUserID: "user")
        session.reveal(session.drawn[0])
        session.reveal(session.drawn[0])
        XCTAssertEqual(session.revealed.count, 1)
    }

    func testRequestDescribesEveryCard() {
        let spread = Deck.bundled.spread(id: "five")!
        let drawn = Deck.bundled.draw(count: 5)
        let request = InterpretationRequest(appUserID: "u", question: "  Love?  ", spread: spread, drawn: drawn, deck: .bundled)
        XCTAssertEqual(request.question, "Love?")
        XCTAssertEqual(request.cards.count, 5)
        XCTAssertEqual(request.cards.map(\.position), spread.positions.map { $0.title.en })
        XCTAssertEqual(request.cards.map(\.reversed), drawn.map(\.isReversed))
    }

    func testDemoServiceMentionsEveryCard() {
        let spread = Deck.bundled.spread(id: "three")!
        let drawn = Deck.bundled.draw(count: 3)
        let request = InterpretationRequest(appUserID: "u", question: "", spread: spread, drawn: drawn, deck: .bundled, language: .en)
        let text = DemoInterpretationService.compose(request)
        for card in request.cards { XCTAssertTrue(text.contains(card.card)) }
    }
}

@MainActor
final class AppStateTests: XCTestCase {
    private func makeState() -> AppState {
        let defaults = UserDefaults(suiteName: "AppStateTests-\(UUID().uuidString)")!
        return AppState(defaults: defaults)
    }

    func testFirstReadingIsFreeThenNeedsSubscription() {
        let state = makeState()
        XCTAssertTrue(state.canStartReading(isSubscribed: false))
        state.hasUsedFreeReading = true
        XCTAssertFalse(state.canStartReading(isSubscribed: false))
        XCTAssertTrue(state.canStartReading(isSubscribed: true))
    }

    func testCardOfDayRevealResetsNextDay() {
        let state = makeState()
        let today = Date()
        XCTAssertFalse(state.isCardOfDayRevealed(on: today))
        state.markCardOfDayRevealed(on: today)
        XCTAssertTrue(state.isCardOfDayRevealed(on: today))
        let tomorrow = Calendar.current.date(byAdding: .day, value: 1, to: today)!
        XCTAssertFalse(state.isCardOfDayRevealed(on: tomorrow))
    }

    func testInstallIDPersists() {
        let suite = "AppStateTests-persist-\(UUID().uuidString)"
        let first = AppState(defaults: UserDefaults(suiteName: suite)!)
        let second = AppState(defaults: UserDefaults(suiteName: suite)!)
        XCTAssertEqual(first.installID, second.installID)
    }
}
