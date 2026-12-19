import XCTest
@testable import Tarai

/// A service the test feeds by hand, like a server sending SSE chunks.
private final class ManualService: InterpretationService, @unchecked Sendable {
    let stream: AsyncThrowingStream<String, Error>
    let continuation: AsyncThrowingStream<String, Error>.Continuation

    init() {
        (stream, continuation) = AsyncThrowingStream.makeStream(of: String.self, throwing: Error.self)
    }

    func interpret(_ request: InterpretationRequest) -> AsyncThrowingStream<String, Error> { stream }
}

@MainActor
final class StreamingThrottleTests: XCTestCase {
    private func session() -> ReadingSession {
        let spread = Deck.bundled.readingSpreads.first { $0.cardCount == 3 }!
        let s = ReadingSession(spread: spread, question: "")
        s.revealAll()
        return s
    }

    func testChunksArePublishedTogetherNotOneByOne() async throws {
        let service = ManualService()
        let s = session()
        s.begin(service: service, appUserID: "t")
        for i in 0..<40 { service.continuation.yield("w\(i) ") }
        try await Task.sleep(for: .milliseconds(30))
        XCTAssertEqual(s.bufferedText, "", "tiny chunks wait for the next screen update")

        try await Task.sleep(for: .milliseconds(250))
        XCTAssertTrue(s.bufferedText.hasPrefix("w0 w1 "), "then appear in one update")
        XCTAssertTrue(s.bufferedText.contains("w39 "))
        service.continuation.finish()
    }

    func testNothingIsLostWhenTheStreamEnds() async throws {
        let service = ManualService()
        let s = session()
        s.begin(service: service, appUserID: "t")
        let words = (0..<200).map { "word\($0) " }
        for w in words { service.continuation.yield(w) }
        service.continuation.finish()
        try await Task.sleep(for: .milliseconds(100))
        XCTAssertEqual(s.bufferedText, words.joined())
        XCTAssertEqual(s.phase, .finished)
    }

    func testParagraphSplit() {
        XCTAssertEqual(InterpretationBody.paragraphs(of: "One.\n\nTwo\nlines.\n\n\n"), ["One.", "Two\nlines."])
    }
}
