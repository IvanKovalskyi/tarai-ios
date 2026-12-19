import Foundation
import Observation

/// One reading from shuffle to finished interpretation.
///
/// The AI request starts as soon as the cards are dealt, while the user is still turning them over,
/// and the text is held back until the last card is revealed. That hides most of the wait.
@MainActor
@Observable
final class ReadingSession {
    enum Phase: Equatable {
        case shuffling
        case revealing
        case interpreting
        case finished
        case failed(InterpretationError)
    }

    let spread: Spread
    let question: String
    let drawn: [DrawnCard]
    let deck: Deck

    private(set) var phase: Phase = .shuffling
    private(set) var revealed: Set<Int> = []
    /// Text received from the AI so far, shown only once every card is face up.
    private(set) var bufferedText = ""
    private(set) var streamFinished = false
    private(set) var error: InterpretationError?
    /// Becomes true when the server accepted the request (so the free reading counts as used).
    private(set) var wasAccepted = false

    private var streamTask: Task<Void, Never>?

    init(spread: Spread, question: String, deck: Deck = .bundled, drawn: [DrawnCard]? = nil,
         revealed: Set<Int> = []) {
        self.spread = spread
        self.question = question
        self.deck = deck
        self.drawn = drawn ?? deck.draw(count: spread.cardCount)
        self.revealed = revealed.filter { index in self.drawn.contains { $0.positionIndex == index } }
    }

    var allRevealed: Bool { revealed.count == drawn.count }

    /// What the reading screen shows under the cards.
    var visibleInterpretation: String { allRevealed ? bufferedText : "" }

    func card(for drawnCard: DrawnCard) -> Card? { deck.card(id: drawnCard.cardID) }

    func position(for drawnCard: DrawnCard) -> Spread.Position? {
        spread.positions.indices.contains(drawnCard.positionIndex) ? spread.positions[drawnCard.positionIndex] : nil
    }

    func isRevealed(_ drawnCard: DrawnCard) -> Bool { revealed.contains(drawnCard.positionIndex) }

    /// Starts the AI request and ends the shuffle.
    func begin(service: InterpretationService, appUserID: String) {
        guard streamTask == nil else { return }
        phase = .revealing
        updatePhaseAfterReveal()
        let request = InterpretationRequest(appUserID: appUserID, question: question, spread: spread,
                                            drawn: drawn, deck: deck)
        streamTask = Task { [weak self] in
            do {
                for try await chunk in service.interpret(request) {
                    self?.receive(chunk)
                }
                self?.finishStream()
            } catch let error as InterpretationError {
                self?.fail(error)
            } catch {
                self?.fail(.network)
            }
        }
    }

    func reveal(_ drawnCard: DrawnCard) {
        guard phase == .revealing || phase == .interpreting else { return }
        revealed.insert(drawnCard.positionIndex)
        updatePhaseAfterReveal()
    }

    func revealAll() {
        for card in drawn { revealed.insert(card.positionIndex) }
        updatePhaseAfterReveal()
    }

    func cancel() { streamTask?.cancel() }

    private func receive(_ chunk: String) {
        wasAccepted = true
        bufferedText += chunk
    }

    private func finishStream() {
        streamFinished = true
        if allRevealed, error == nil { phase = .finished }
    }

    private func fail(_ error: InterpretationError) {
        self.error = error
        if allRevealed { phase = .failed(error) }
    }

    private func updatePhaseAfterReveal() {
        guard allRevealed else { return }
        if let error {
            phase = .failed(error)
        } else {
            phase = streamFinished ? .finished : .interpreting
        }
    }
}
