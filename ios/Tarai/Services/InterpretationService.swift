import Foundation

/// Everything the AI needs to interpret one reading.
struct InterpretationRequest: Encodable, Sendable {
    struct CardInfo: Encodable, Sendable {
        let position: String
        let positionMeaning: String
        let card: String
        let reversed: Bool
        let meaning: String
        /// The same position, card and meaning in the UI language. Used by demo mode only;
        /// not sent to the server, which gets English and answers in the question's language.
        var local: Local? = nil

        struct Local: Sendable {
            let position: String
            let card: String
            let meaning: String
        }

        private enum CodingKeys: String, CodingKey {
            case position, positionMeaning, card, reversed, meaning
        }
    }

    let appUserID: String
    /// Language of the UI; the AI answers in the question's language when there is one.
    let language: String
    let question: String
    let spread: String
    let cards: [CardInfo]
    /// "neutral", "feminine" or "masculine": the grammatical gender the reading uses.
    let addressForm: String

    init(appUserID: String, question: String, spread: Spread, drawn: [DrawnCard], deck: Deck,
         language: AppLanguage = .current, addressForm: AddressForm = .neutral) {
        self.appUserID = appUserID
        self.addressForm = addressForm.rawValue
        self.language = language.rawValue
        self.question = question.trimmingCharacters(in: .whitespacesAndNewlines)
        self.spread = spread.name.value(for: .en)
        self.cards = drawn.compactMap { drawnCard in
            guard let card = deck.card(id: drawnCard.cardID),
                  spread.positions.indices.contains(drawnCard.positionIndex) else { return nil }
            let position = spread.positions[drawnCard.positionIndex]
            return CardInfo(
                position: position.title.value(for: .en),
                positionMeaning: position.meaning.value(for: .en),
                card: card.name.value(for: .en),
                reversed: drawnCard.isReversed,
                meaning: card.meaning(isReversed: drawnCard.isReversed, language: .en),
                local: CardInfo.Local(
                    position: position.title.value(for: language),
                    card: card.name.value(for: language),
                    meaning: card.meaning(isReversed: drawnCard.isReversed, language: language)
                )
            )
        }
    }
}

enum InterpretationError: Error, Equatable {
    /// No active subscription and the free reading is used up.
    case subscriptionRequired
    /// The subscriber hit the daily fair-use limit.
    case dailyLimitReached
    /// The AI declined to answer this question.
    case declined
    case server(status: Int)
    case network
}

protocol InterpretationService: Sendable {
    /// Streams the interpretation text in chunks as the AI writes it.
    func interpret(_ request: InterpretationRequest) -> AsyncThrowingStream<String, Error>
}

/// Talks to the Supabase edge function, which checks the subscription and calls Claude.
/// The function streams server-sent events: `data: {"type":"text","text":"..."}` then `data: {"type":"done"}`.
struct RemoteInterpretationService: InterpretationService {
    let endpoint: URL
    let anonKey: String
    var session: URLSession = .shared

    private struct Event: Decodable {
        let type: String
        let text: String?
        let code: String?
    }

    func interpret(_ request: InterpretationRequest) -> AsyncThrowingStream<String, Error> {
        AsyncThrowingStream { continuation in
            let task = Task {
                do {
                    var urlRequest = URLRequest(url: endpoint)
                    urlRequest.httpMethod = "POST"
                    urlRequest.timeoutInterval = 90
                    urlRequest.setValue("application/json", forHTTPHeaderField: "Content-Type")
                    urlRequest.setValue("Bearer \(anonKey)", forHTTPHeaderField: "Authorization")
                    urlRequest.setValue(anonKey, forHTTPHeaderField: "apikey")
                    urlRequest.httpBody = try JSONEncoder().encode(request)

                    let (bytes, response) = try await session.bytes(for: urlRequest)
                    let status = (response as? HTTPURLResponse)?.statusCode ?? 0
                    switch status {
                    case 200: break
                    case 402: throw InterpretationError.subscriptionRequired
                    case 429: throw InterpretationError.dailyLimitReached
                    default: throw InterpretationError.server(status: status)
                    }

                    let decoder = JSONDecoder()
                    for try await line in bytes.lines {
                        guard line.hasPrefix("data:") else { continue }
                        let payload = line.dropFirst(5).trimmingCharacters(in: .whitespaces)
                        guard let data = payload.data(using: .utf8),
                              let event = try? decoder.decode(Event.self, from: data) else { continue }
                        switch event.type {
                        case "text":
                            if let text = event.text { continuation.yield(text) }
                        case "done":
                            continuation.finish()
                            return
                        case "error":
                            throw event.code == "declined" ? InterpretationError.declined : InterpretationError.server(status: 500)
                        default:
                            continue
                        }
                    }
                    continuation.finish()
                } catch let error as InterpretationError {
                    continuation.finish(throwing: error)
                } catch is CancellationError {
                    continuation.finish()
                } catch {
                    continuation.finish(throwing: InterpretationError.network)
                }
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }
}

/// Used when no backend is configured (fresh clone, previews, tests): writes a reading
/// from the bundled meanings, streamed word by word so the UI behaves like the real thing.
struct DemoInterpretationService: InterpretationService {
    let deck: Deck
    var wordDelay: Duration = .milliseconds(25)

    func interpret(_ request: InterpretationRequest) -> AsyncThrowingStream<String, Error> {
        let text = Self.compose(request)
        let delay = wordDelay
        return AsyncThrowingStream { continuation in
            let task = Task {
                for word in text.split(separator: " ", omittingEmptySubsequences: false) {
                    if Task.isCancelled { break }
                    continuation.yield(String(word) + " ")
                    try? await Task.sleep(for: delay)
                }
                continuation.finish()
            }
            continuation.onTermination = { _ in task.cancel() }
        }
    }

    static func compose(_ request: InterpretationRequest) -> String {
        let isUkrainian = request.language == AppLanguage.uk.rawValue
        var parts: [String] = []
        parts.append(isUkrainian
            ? "Демо-режим: сервер ще не підключений, тому це тлумачення складене з базових значень карт."
            : "Demo mode: the server isn't connected yet, so this reading is put together from the basic card meanings.")
        for card in request.cards {
            let reversedNote = card.reversed ? (isUkrainian ? " (перевернута)" : " (reversed)") : ""
            let position = card.local?.position ?? card.position
            let name = card.local?.card ?? card.card
            let meaning = card.local?.meaning ?? card.meaning
            parts.append("\(position): \(name)\(reversedNote). \(meaning)")
        }
        return parts.joined(separator: "\n\n")
    }
}
