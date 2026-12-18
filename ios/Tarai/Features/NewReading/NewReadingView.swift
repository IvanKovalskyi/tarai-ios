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

    var body: some View {
        ZStack {
            StarfieldBackground()
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    questionSection
                    spreadSection
                    Button("Make a reading", action: start)
                        .buttonStyle(GoldButtonStyle())
                    if !purchases.isSubscribed && !appState.hasUsedFreeReading {
                        Text("Your first reading is free.")
                            .font(.footnote)
                            .foregroundStyle(Theme.secondaryText)
                            .frame(maxWidth: .infinity)
                    }
                }
                .padding(24)
            }
            .scrollDismissesKeyboard(.interactively)
        }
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
                SpreadRow(spread: spread, isSelected: spread.id == selectedSpreadID)
                    .onTapGesture {
                        selectedSpreadID = spread.id
                        questionFocused = false
                    }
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
