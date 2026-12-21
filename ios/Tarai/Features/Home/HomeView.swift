import SwiftUI

/// Where the app's screens can navigate to.
enum Route: Hashable {
    case newReading
    case reading(ReadingRequest)
    case history
    case savedReading(UUID)
    case settings
}

/// What the user chose before the cards are dealt.
struct ReadingRequest: Hashable {
    let id = UUID()
    let spreadID: String
    let question: String
    /// Set when an unfinished reading is put back after the app was closed.
    var resume: PendingReading? = nil
}

/// Home: the free card of the day and the button for a new reading.
struct HomeView: View {
    @Environment(AppState.self) private var appState
    @State private var path: [Route] = []
    @Namespace private var transitions
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private func homeContent(cardFills: Bool) -> some View {
        VStack(spacing: 20) {
            header
            CardOfTheDayView()
                .frame(maxHeight: cardFills ? .infinity : nil)
            Button("New reading") { path.append(.newReading) }
                .buttonStyle(GoldButtonStyle())
                .zoomSource("newReading", in: transitions)
                .padding(.horizontal, 24)
                .onGeometryChange(for: CGRect.self, of: { $0.frame(in: .global) }) { frame in
                    appState.homeButtonFrame = frame
                }
        }
        .padding(.top, 8)
        .padding(.bottom, 24)
    }

    var body: some View {
        NavigationStack(path: $path) {
            ZStack {
                StarfieldBackground()
                // No scrolling (Ivan, 19.12): everything fits one screen. The card shrinks to make
                // room for its meaning once it is turned over, and the button stays at the bottom.
                // If it can't fit without cutting the meaning (small phones, large text), it scrolls instead.
                ViewThatFits(in: .vertical) {
                    homeContent(cardFills: true)
                    ScrollView { homeContent(cardFills: false) }
                }
            }
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button { path.append(.history) } label: {
                        Image(systemName: "clock.arrow.circlepath")
                    }
                    .accessibilityLabel("History")
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { path.append(.settings) } label: {
                        Image(systemName: "gearshape")
                    }
                    .accessibilityLabel("Settings")
                }
            }
            .navigationDestination(for: Route.self) { route in
                destination(for: route)
            }
        }
        .onAppear {
            if appState.shouldOpenFirstReading {
                appState.shouldOpenFirstReading = false
                path.append(.newReading)
            } else if path.isEmpty, let pending = appState.resumableReading() {
                // The app was closed in the middle of a reading: open it where it was.
                path.append(.reading(ReadingRequest(spreadID: pending.spreadID, question: pending.question,
                                                    resume: pending)))
            } else if appState.pendingReading != nil {
                appState.pendingReading = nil
            }
        }
    }

    private var header: some View {
        VStack(spacing: 6) {
            Text("TAROSHI")
                .font(Theme.title(40))
                .foregroundStyle(Theme.paleGold)
            Text("Ask, and turn the cards")
                .font(.subheadline)
                .foregroundStyle(Theme.secondaryText)
        }
    }

    @ViewBuilder
    private func destination(for route: Route) -> some View {
        switch route {
        case .newReading:
            NewReadingView { request in
                path.append(.reading(request))
            }
            .magicEntrance()
            .zoomTransition(from: "newReading", in: transitions, enabled: !reduceMotion)
        case .reading(let request):
            ReadingView(request: request) {
                path.removeAll()
            }
            .magicEntrance()  // Ivan, 19.12: the chime here too, with the shuffle
        case .history:
            HistoryView { id in path.append(.savedReading(id)) }
        case .savedReading(let id):
            SavedReadingView(id: id)
                .magicEntrance()
        case .settings:
            SettingsView()
        }
    }
}

/// The free daily card: face down until tapped, then shows its meaning for the rest of the day.
struct CardOfTheDayView: View {
    @Environment(AppState.self) private var appState
    @State private var isFaceUp = false
    @State private var flips = 0

    private var drawn: DrawnCard {
        CardOfTheDay(deck: .bundled, installID: appState.installID, testReroll: appState.cardOfDayTestReroll)
            .draw(on: .now)
    }

    var body: some View {
        let drawn = drawn
        if let card = Deck.bundled.card(id: drawn.cardID) {
            VStack(spacing: 16) {
                Text("Card of the day")
                    .font(.caption.weight(.semibold))
                    .textCase(.uppercase)
                    .tracking(2)
                    .foregroundStyle(Theme.gold)

                Button { reveal() } label: {
                    CardView(card: card, isReversed: drawn.isReversed, isFaceUp: isFaceUp)
                        .frame(minHeight: 120, maxHeight: 300)
                }
                .buttonStyle(PressableButtonStyle(haptic: false))
                .sensoryFeedback(.impact(weight: .medium), trigger: flips)
                    .accessibilityHint(isFaceUp ? Text("") : Text("Double-tap to turn the card over"))

                if isFaceUp {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(card.name.value())
                            .font(Theme.title(22))
                            .foregroundStyle(Theme.paleGold)
                        if drawn.isReversed {
                            Text("Reversed")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(Theme.gold)
                        }
                        Text(card.meaning(isReversed: drawn.isReversed))
                            .foregroundStyle(Theme.text)
                    }
                    .panel()
                    .padding(.horizontal, 24)
                    .layoutPriority(1)  // the card gives way, not the text
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
                } else {
                    Text("Tap the card to turn it over")
                        .font(.footnote)
                        .foregroundStyle(Theme.secondaryText)
                }
            }
            .onAppear { isFaceUp = appState.isCardOfDayRevealed() }
            .onChange(of: appState.cardOfDayTestReroll) { _, _ in isFaceUp = appState.isCardOfDayRevealed() }
        }
    }

    private func reveal() {
        guard !isFaceUp else { return }
        flips += 1
        SoundService.shared.playFlip(enabled: appState.soundEnabled)
        withAnimation(.easeInOut(duration: 0.4)) { isFaceUp = true }
        appState.markCardOfDayRevealed()
    }
}
