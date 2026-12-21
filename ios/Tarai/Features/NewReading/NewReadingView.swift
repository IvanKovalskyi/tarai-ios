import SwiftUI

/// Question (optional) and spread choice. Opens the paywall when the free reading is used up.
struct NewReadingView: View {
    let onStart: (ReadingRequest) -> Void

    @Environment(AppState.self) private var appState
    @Environment(PurchaseService.self) private var purchases
    @State private var question = ""
    @State private var selectedSpreadID = Deck.bundled.readingSpreads.first?.id ?? "three"
    @State private var showPaywall = false
    @FocusState private var questionFocused: Bool
    /// Bottom edge of the area this screen can use (above the home indicator or the keyboard).
    @State private var usableBottom: CGFloat = 0

    var body: some View {
        ZStack {
            StarfieldBackground()
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    questionSection
                    spreadSection
                }
                .padding(24)
            }
            .scrollDismissesKeyboard(.interactively)
            .safeAreaInset(edge: .bottom) { actionBar }
        }
        .onGeometryChange(for: CGFloat.self, of: { $0.frame(in: .global).maxY }) { usableBottom = $0 }
        .toolbar {
            // The keyboard covers the "Make a reading" button; give it a way out.
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                Button("Done") { questionFocused = false }
            }
        }
        .navigationTitle("New reading")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showPaywall) {
            PaywallView {
                showPaywall = false
                start()
            }
        }
    }

    /// The button sits exactly where the home screen's "New reading" button is, so moving between
    /// the two screens doesn't make it jump (Ivan, 19.12). The space under it holds the free-reading note.
    private var actionBar: some View {
        VStack(spacing: 0) {
            Button("Make a reading", action: start)
                .buttonStyle(GoldButtonStyle())
            VStack {
                if !purchases.isSubscribed && !appState.hasUsedFreeReading {
                    Text("Your first reading is free.")
                        .font(.footnote)
                        .foregroundStyle(Theme.secondaryText)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 10)
                }
                Spacer(minLength: 0)
            }
            .frame(height: spaceUnderButton)
        }
        .padding(.horizontal, 24)
        .padding(.top, 12)
        .background(
            LinearGradient(colors: [Theme.night.opacity(0), Theme.night.opacity(0.92)], startPoint: .top, endPoint: .bottom)
                .ignoresSafeArea(edges: .bottom)
        )
    }

    private var spaceUnderButton: CGFloat {
        // Home not measured yet (first launch straight from onboarding): a comfortable default.
        guard let home = appState.homeButtonFrame, usableBottom > 0 else { return 44 }
        return max(16, usableBottom - home.maxY)
    }

    private var questionSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Your question")
                .font(.headline)
                .foregroundStyle(Theme.paleGold)
            TextField("Type it here or just hold it in your mind", text: $question, axis: .vertical)
                .lineLimit(2...5)
                .focused($questionFocused)
                .padding(14)
                .background(RoundedRectangle(cornerRadius: 14).fill(Theme.surface))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Theme.gold.opacity(0.25)))
                .foregroundStyle(Theme.text)
            Text("A written question gets a reading about it. Without one, the cards speak about your situation in general.")
                .font(.footnote)
                .foregroundStyle(Theme.secondaryText)
        }
    }

    private var spreadSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Spread")
                .font(.headline)
                .foregroundStyle(Theme.paleGold)
            ForEach(Deck.bundled.readingSpreads) { spread in
                Button {
                    selectedSpreadID = spread.id
                    questionFocused = false
                } label: {
                    SpreadRow(spread: spread, isSelected: spread.id == selectedSpreadID)
                }
                .buttonStyle(PressableButtonStyle())
                .accessibilityAddTraits(spread.id == selectedSpreadID ? .isSelected : [])
            }
        }
    }

    private func start() {
        questionFocused = false
        guard appState.canStartReading(isSubscribed: purchases.isSubscribed) else {
            showPaywall = true
            return
        }
        onStart(ReadingRequest(spreadID: selectedSpreadID, question: question))
    }
}

private struct SpreadRow: View {
    let spread: Spread
    let isSelected: Bool

    var body: some View {
        HStack(spacing: 14) {
            Text("\(spread.cardCount)")
                .font(Theme.title(24))
                .foregroundStyle(isSelected ? Theme.night : Theme.gold)
                .frame(width: 44, height: 44)
                .background(Circle().fill(isSelected ? Theme.gold : Theme.surface))
            VStack(alignment: .leading, spacing: 2) {
                Text(spread.name.value())
                    .font(.body.weight(.semibold))
                    .foregroundStyle(Theme.text)
                Text(spread.summary.value())
                    .font(.footnote)
                    .foregroundStyle(Theme.secondaryText)
            }
            Spacer()
            if isSelected {
                Image(systemName: "checkmark.circle.fill").foregroundStyle(Theme.gold)
            }
        }
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 14).fill(Theme.surface))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(isSelected ? Theme.gold : .clear, lineWidth: 1))
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? AccessibilityTraits([.isButton, .isSelected]) : AccessibilityTraits.isButton)
    }
}
