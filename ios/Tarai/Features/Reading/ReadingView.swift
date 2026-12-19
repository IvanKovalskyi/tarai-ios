import SwiftData
import SwiftUI

/// The ritual and the result on one screen: shuffle, deal face down, tap each card to turn it,
/// then the meaning of every card and the AI reading of the whole spread, streamed in.
struct ReadingView: View {
    let request: ReadingRequest
    let onDone: () -> Void

    @Environment(AppState.self) private var appState
    @Environment(PurchaseService.self) private var purchases
    @Environment(\.interpreter) private var interpreter
    @Environment(\.modelContext) private var modelContext
    @State private var session: ReadingSession?
    @State private var didSave = false
    @State private var showPaywall = false
    @State private var flipCount = 0

    var body: some View {
        ZStack {
            StarfieldBackground()
            if let session {
                content(session)
            }
        }
        .navigationTitle(session?.spread.name.value() ?? "")
        .navigationBarTitleDisplayMode(.inline)
        .task { await startIfNeeded() }
        .onDisappear {
            session?.cancel()
            // Going back ends the reading on purpose. A closed or killed app never gets here,
            // so that reading stays pending and is resumed on the next launch.
            appState.pendingReading = nil
        }
        .sheet(isPresented: $showPaywall) {
            PaywallView { showPaywall = false }
        }
    }

    @ViewBuilder
    private func content(_ session: ReadingSession) -> some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 24) {
                    if !session.question.isEmpty {
                        Text("“\(session.question)”")
                            .font(Theme.title(20))
                            .italic()
                            .foregroundStyle(Theme.paleGold)
                            .multilineTextAlignment(.center)
                            .padding(.horizontal, 24)
                    }

                    if session.phase == .shuffling {
                        ShuffleAnimationView()
                            .frame(height: 260)
                    } else {
                        SpreadLayoutView(session: session) { drawn in
                            guard !session.isRevealed(drawn) else { return }
                            flipCount += 1
                            SoundService.shared.playFlip(enabled: appState.soundEnabled)
                            withAnimation { session.reveal(drawn) }
                        }
                        .sensoryFeedback(.impact(weight: .medium), trigger: flipCount)
                        .padding(.horizontal, 16)

                        if !session.allRevealed {
                            VStack(spacing: 12) {
                                Text("Tap each card to turn it over")
                                    .font(.footnote)
                                    .foregroundStyle(Theme.secondaryText)
                                if session.drawn.count > 3 {
                                    Button("Reveal all") {
                                        flipCount += 1
                                        withAnimation { session.revealAll() }
                                    }
                                    .font(.footnote.weight(.semibold))
                                }
                            }
                        }
                    }

                    // Each card's bundled meaning shows as soon as that card is turned over
                    // (Ivan, 19.12). The AI reading still waits for the last card.
                    if session.phase != .shuffling, !session.revealed.isEmpty {
                        meaningRows(session)
                    }

                    if session.allRevealed {
                        resultSection(session)
                            .id("result")
                            .transition(.opacity)
                    }
                }
                .padding(.vertical, 24)
            }
            .onChange(of: session.allRevealed) { _, revealed in
                guard revealed else { return }
                withAnimation(.easeInOut.delay(0.6)) { proxy.scrollTo("result", anchor: .top) }
            }
            .onChange(of: session.revealed) { _, _ in rememberRevealed(session) }
            .onChange(of: session.phase) { _, phase in
                handle(phase, session: session)
            }
        }
    }

    /// Rows of the cards turned over so far, in the spread's position order.
    private func meaningRows(_ session: ReadingSession) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            ForEach(session.drawn.filter { session.isRevealed($0) }) { drawn in
                if let card = session.card(for: drawn), let position = session.position(for: drawn) {
                    CardMeaningRow(card: card, drawn: drawn, position: position)
                        .transition(.opacity.combined(with: .move(edge: .top)))
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
    }

    @ViewBuilder
    private func resultSection(_ session: ReadingSession) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            VStack(alignment: .leading, spacing: 12) {
                Label("Reading", systemImage: "sparkles")
                    .font(.headline)
                    .foregroundStyle(Theme.paleGold)
                InterpretationBody(session: session) { showPaywall = true }
            }
            .panel()

            if session.phase == .finished {
                Button("Done", action: onDone)
                    .buttonStyle(OutlineButtonStyle())
            }

            Text("For entertainment and reflection. Not medical, legal or financial advice.")
                .font(.caption2)
                .foregroundStyle(Theme.secondaryText)
                .frame(maxWidth: .infinity)
        }
        .padding(.horizontal, 16)
    }

    private func startIfNeeded() async {
        guard session == nil, let spread = Deck.bundled.spread(id: request.spreadID) else { return }
        if let pending = request.resume {
            // Back after the app was closed: same cards, no shuffle. The server recognises the
            // same request and doesn't count it again.
            let resumed = ReadingSession(spread: spread, question: pending.question, drawn: pending.drawn,
                                         revealed: pending.revealed)
            session = resumed
            resumed.begin(service: interpreter, appUserID: purchases.appUserID, addressForm: appState.addressForm)
            return
        }
        let newSession = ReadingSession(spread: spread, question: request.question)
        session = newSession
        SoundService.shared.playShuffle(enabled: appState.soundEnabled)
        try? await Task.sleep(for: .seconds(1.6))
        withAnimation(.spring(response: 0.6, dampingFraction: 0.85)) {
            newSession.begin(service: interpreter, appUserID: purchases.appUserID, addressForm: appState.addressForm)
        }
        // The cards are dealt and the request is sent: the free reading counts from here, as on
        // the server, and the reading is kept until it finishes.
        if !purchases.isSubscribed { appState.hasUsedFreeReading = true }
        appState.pendingReading = PendingReading(spreadID: spread.id, question: newSession.question,
                                                 drawn: newSession.drawn, revealed: [], dealtAt: .now)
    }

    private func rememberRevealed(_ session: ReadingSession) {
        guard var pending = appState.pendingReading, pending.drawn == session.drawn else { return }
        pending.revealed = session.revealed
        appState.pendingReading = pending
    }

    private func handle(_ phase: ReadingSession.Phase, session: ReadingSession) {
        switch phase {
        case .finished:
            if !purchases.isSubscribed { appState.hasUsedFreeReading = true }
            appState.pendingReading = nil
            save(session)
        case .failed(.subscriptionRequired):
            // The server is the source of truth: the free reading is gone.
            appState.hasUsedFreeReading = true
            appState.pendingReading = nil
        default:
            break
        }
    }

    private func save(_ session: ReadingSession) {
        guard !didSave else { return }
        didSave = true
        modelContext.insert(SavedReading(
            question: session.question,
            spreadID: session.spread.id,
            cards: session.drawn,
            interpretation: session.bufferedText.trimmingCharacters(in: .whitespacesAndNewlines),
            language: .current
        ))
        try? modelContext.save()
    }
}

/// A card's thumbnail, position and short bundled meaning, shown under the spread.
struct CardMeaningRow: View {
    let card: Card
    let drawn: DrawnCard
    let position: Spread.Position

    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            CardFace(imageName: card.imageName)
                .rotationEffect(.degrees(drawn.isReversed ? 180 : 0))
                .frame(width: 56)
            VStack(alignment: .leading, spacing: 4) {
                Text(position.title.value())
                    .font(.caption.weight(.semibold))
                    .textCase(.uppercase)
                    .foregroundStyle(Theme.gold)
                (drawn.isReversed ? Text("\(card.name.value()), reversed") : Text(card.name.value()))
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Theme.text)
                Text(card.meaning(isReversed: drawn.isReversed))
                    .font(.subheadline)
                    .foregroundStyle(Theme.secondaryText)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

/// Lays the cards out by spread size: a row for up to three, rows of three, or two rows of five.
struct SpreadLayoutView: View {
    let session: ReadingSession
    let onTap: (DrawnCard) -> Void
    @State private var gridHeight: CGFloat = 0

    var body: some View {
        let count = session.drawn.count
        let columns = count == 10 ? 5 : min(count, 3)
        // Rows of equal-width cells; a short last row (the 5-card spread's 2 cards) is centered
        // under the row above it instead of sitting at the left (Ivan, 19.12).
        let perRow = max(columns, 1)
        let rows = stride(from: 0, to: count, by: perRow).map { Array(session.drawn[$0..<min($0 + perRow, count)]) }
        GeometryReader { geo in
            let spacing: CGFloat = 10
            let cellWidth = max(0, (geo.size.width - spacing * CGFloat(perRow - 1)) / CGFloat(perRow))
            VStack(spacing: 14) {
                ForEach(rows.indices, id: \.self) { index in
                    HStack(alignment: .top, spacing: spacing) {
                        ForEach(rows[index]) { drawn in
                            cell(drawn).frame(width: cellWidth)
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
            }
            .fixedSize(horizontal: false, vertical: true)
            .onGeometryChange(for: CGFloat.self, of: { $0.size.height }) { gridHeight = $0 }
        }
        .frame(height: gridHeight)
        .frame(maxWidth: count == 1 ? 180 : .infinity)
    }

    @ViewBuilder
    private func cell(_ drawn: DrawnCard) -> some View {
        if let card = session.card(for: drawn) {
            VStack(spacing: 6) {
                Button { onTap(drawn) } label: {
                    CardView(card: card, isReversed: drawn.isReversed, isFaceUp: session.isRevealed(drawn),
                             positionTitle: session.position(for: drawn)?.title.value())
                }
                .buttonStyle(PressableButtonStyle(haptic: false))
                if let position = session.position(for: drawn) {
                    Text(position.title.value())
                        .font(.caption2)
                        .foregroundStyle(Theme.secondaryText)
                        .multilineTextAlignment(.center)
                        // Long Ukrainian titles ("Недавнє минуле") don't fit one line in a
                        // five-column row; wrap instead of truncating.
                        .lineLimit(2)
                        .minimumScaleFactor(0.9)
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityHidden(true)
                }
            }
            .transition(.asymmetric(insertion: .scale(scale: 0.6).combined(with: .opacity), removal: .opacity))
        }
    }
}

/// A small stack of card backs that riffles while the deck is shuffled.
struct ShuffleAnimationView: View {
    @State private var phase = false

    var body: some View {
        ZStack {
            ForEach(0..<5, id: \.self) { index in
                CardFace(imageName: "CardBack")
                    .frame(height: 200)
                    .rotationEffect(.degrees(phase ? Double(index - 2) * 8 : 0))
                    .offset(x: phase ? CGFloat(index - 2) * 22 : 0, y: phase ? CGFloat(abs(index - 2)) * 6 : 0)
                    .animation(
                        .easeInOut(duration: 0.35).repeatForever(autoreverses: true).delay(Double(index) * 0.05),
                        value: phase
                    )
            }
        }
        // The fanned cards move well outside one card's frame; give the animation the whole
        // width and some height so nothing is cut off at the card's edges.
        .frame(maxWidth: .infinity, minHeight: 280)
        .contentShape(Rectangle())
        .onAppear { phase = true }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Shuffling the deck")
    }
}

/// Explains why the AI reading didn't arrive and what to do next.
struct ErrorMessageView: View {
    let error: InterpretationError
    let onSubscribe: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(message)
                .foregroundStyle(Theme.text)
            if error == .subscriptionRequired {
                Button("See subscription", action: onSubscribe)
                    .buttonStyle(GoldButtonStyle())
            }
        }
    }

    private var message: LocalizedStringKey {
        switch error {
        case .subscriptionRequired:
            "Your free reading is used. Subscribe to get full AI readings."
        case .dailyLimitReached:
            "You've reached today's limit of readings. The cards will be ready again tomorrow."
        case .declined:
            "The cards can't answer this question. Try asking it in a different way."
        case .server, .network:
            "The reading couldn't be loaded. Check your connection; the card meanings above are still yours."
        }
    }
}

/// The AI text and its states. A separate view so that, while text streams in, only this view
/// re-renders and not the whole screen with the card images.
struct InterpretationBody: View {
    let session: ReadingSession
    let onSubscribe: () -> Void

    var body: some View {
        switch session.phase {
        case .failed(let error):
            ErrorMessageView(error: error, onSubscribe: onSubscribe)
        default:
            let text = session.visibleInterpretation
            if text.isEmpty {
                HStack(spacing: 10) {
                    ProgressView()
                    Text("The cards are speaking…")
                        .foregroundStyle(Theme.secondaryText)
                }
            } else if session.phase == .finished {
                Text(text)
                    .foregroundStyle(Theme.text)
                    .lineSpacing(4)
                    .textSelection(.enabled)
            } else {
                // No selection and no animation while the text is still growing: both make every
                // update expensive.
                // One Text per paragraph, so a new chunk only re-lays out the last one.
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(Array(Self.paragraphs(of: text).enumerated()), id: \.offset) { _, paragraph in
                        Text(paragraph)
                            .foregroundStyle(Theme.text)
                            .lineSpacing(4)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
        }
    }

    static func paragraphs(of text: String) -> [String] {
        text.components(separatedBy: "\n\n")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
    }
}
