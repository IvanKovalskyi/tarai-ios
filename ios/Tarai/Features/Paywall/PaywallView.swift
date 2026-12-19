import SwiftUI

/// Subscription offer: monthly or annual, restore, and the required legal links.
struct PaywallView: View {
    let onSubscribed: () -> Void

    @Environment(PurchaseService.self) private var purchases
    @Environment(\.dismiss) private var dismiss
    @State private var selectedID: String?
    @State private var legalDocument: LegalDocument?

    var body: some View {
        ZStack {
            StarfieldBackground()
            ScrollView {
                VStack(spacing: 24) {
                    HStack {
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark")
                                .font(.headline)
                                .foregroundStyle(Theme.secondaryText)
                                .padding(8)
                        }
                        .accessibilityLabel("Close")
                    }

                    CardFace(imageName: "CardBack")
                        .frame(height: 160)

                    Text("Unlock full readings")
                        .font(Theme.title(28))
                        .foregroundStyle(Theme.paleGold)
                        .multilineTextAlignment(.center)

                    VStack(alignment: .leading, spacing: 12) {
                        Benefit(text: "An AI reading for your question")
                        Benefit(text: "All spreads, from three cards to the Celtic Cross")
                        Benefit(text: "Up to 10 readings a day")
                        Benefit(text: "Your history stays private on your phone")
                    }
                    .panel()

                    VStack(spacing: 10) {
                        ForEach(purchases.options) { option in
                            Button { selectedID = option.id } label: {
                                OptionRow(option: option, isSelected: option.id == currentSelection)
                            }
                            .buttonStyle(PressableButtonStyle())
                            .accessibilityAddTraits(option.id == currentSelection ? .isSelected : [])
                        }
                    }

                    Button(action: subscribe) {
                        if purchases.isLoading {
                            ProgressView().tint(Theme.night)
                        } else {
                            Text("Subscribe")
                        }
                    }
                    .buttonStyle(GoldButtonStyle())
                    .disabled(currentSelection == nil || purchases.isLoading)

                    if let error = purchases.lastError {
                        Text(error)
                            .font(.footnote)
                            .foregroundStyle(.red.opacity(0.8))
                    }

                    if purchases.isSimulated {
                        Text("Test mode: no real payment is made.")
                            .font(.footnote)
                            .foregroundStyle(Theme.gold)
                    }

                    HStack(spacing: 16) {
                        Button("Restore purchases") {
                            Task {
                                await purchases.restore()
                                if purchases.isSubscribed { onSubscribed() }
                            }
                        }
                        Button("Terms") { legalDocument = .terms }
                        Button("Privacy") { legalDocument = .privacy }
                    }
                    .font(.footnote)
                    .foregroundStyle(Theme.secondaryText)

                    Text("Subscriptions renew automatically until cancelled in your App Store settings.")
                        .font(.caption2)
                        .foregroundStyle(Theme.secondaryText)
                        .multilineTextAlignment(.center)
                }
                .padding(24)
            }
        }
        .task { if purchases.options.isEmpty { await purchases.refresh() } }
        .sheet(item: $legalDocument) { document in
            NavigationStack {
                LegalDocumentView(document: document)
                    .toolbar {
                        ToolbarItem(placement: .confirmationAction) {
                            Button("Done") { legalDocument = nil }
                        }
                    }
            }
        }
    }

    /// Annual is pre-selected: it is the better deal and the usual default.
    private var currentSelection: String? {
        selectedID ?? purchases.options.first { $0.period == .annual }?.id ?? purchases.options.first?.id
    }

    private func subscribe() {
        guard let id = currentSelection, let option = purchases.options.first(where: { $0.id == id }) else { return }
        Task {
            if await purchases.purchase(option) { onSubscribed() }
        }
    }
}

private struct Benefit: View {
    let text: LocalizedStringKey

    var body: some View {
        Label {
            Text(text).foregroundStyle(Theme.text)
        } icon: {
            Image(systemName: "star.fill").foregroundStyle(Theme.gold)
        }
    }
}

private struct OptionRow: View {
    let option: SubscriptionOption
    let isSelected: Bool

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.body.weight(.semibold)).foregroundStyle(Theme.text)
                if option.period == .annual {
                    Text("Best value").font(.caption).foregroundStyle(Theme.gold)
                }
            }
            Spacer()
            Text(option.price).font(.body.weight(.semibold)).foregroundStyle(Theme.paleGold)
        }
        .padding(16)
        .background(RoundedRectangle(cornerRadius: 14).fill(Theme.surface))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(isSelected ? Theme.gold : Theme.gold.opacity(0.2), lineWidth: isSelected ? 2 : 1))
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? AccessibilityTraits([.isButton, .isSelected]) : AccessibilityTraits.isButton)
    }

    private var title: LocalizedStringKey {
        switch option.period {
        case .monthly: "Monthly"
        case .annual: "Yearly"
        case .other: "Subscription"
        }
    }
}

/// Public web addresses for the App Store listing (GitHub Pages from `docs/`, not published yet).
/// The app itself shows the bundled copies, see `LegalDocumentView`.
enum LegalLinks {
    static let privacy = URL(string: "https://ivankovalskyi.github.io/tarai-ios/privacy")!
    static let terms = URL(string: "https://ivankovalskyi.github.io/tarai-ios/terms")!
}
