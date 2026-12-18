import SwiftData
import SwiftUI

/// Past readings, newest first. Swipe to delete. Stored only on this device.
struct HistoryView: View {
    let onOpen: (UUID) -> Void

    @Environment(\.modelContext) private var modelContext
    @Query(sort: \SavedReading.createdAt, order: .reverse) private var readings: [SavedReading]

    var body: some View {
        ZStack {
            StarfieldBackground()
            if readings.isEmpty {
                ContentUnavailableView(
                    "No readings yet",
                    systemImage: "moon.stars",
                    description: Text("Your readings will appear here. They are stored only on this phone.")
                )
                .foregroundStyle(Theme.secondaryText)
            } else {
                List {
                    ForEach(readings) { reading in
                        Button { onOpen(reading.id) } label: {
                            HistoryRow(reading: reading)
                        }
                        .listRowBackground(Theme.surface)
                    }
                    .onDelete(perform: delete)
                }
                .scrollContentBackground(.hidden)
            }
        }
        .navigationTitle("History")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func delete(at offsets: IndexSet) {
        for index in offsets { modelContext.delete(readings[index]) }
        try? modelContext.save()
    }
}

private struct HistoryRow: View {
    let reading: SavedReading

    var body: some View {
        HStack(spacing: 12) {
            HStack(spacing: -18) {
                ForEach(reading.cards.prefix(3)) { drawn in
                    CardFace(imageName: drawn.cardID)
                        .rotationEffect(.degrees(drawn.isReversed ? 180 : 0))
                        .frame(width: 34)
                }
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(reading.question.isEmpty ? String(localized: "No question") : reading.question)
                    .font(.body.weight(.medium))
                    .foregroundStyle(Theme.text)
                    .lineLimit(2)
                HStack(spacing: 6) {
                    Text(Deck.bundled.spread(id: reading.spreadID)?.name.value() ?? reading.spreadID)
                    Text("·")
                    Text(reading.createdAt, format: .dateTime.day().month().year())
                }
                .font(.caption)
                .foregroundStyle(Theme.secondaryText)
            }
        }
        .padding(.vertical, 4)
    }
}

/// A saved reading, opened from history.
struct SavedReadingView: View {
    let id: UUID

    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @Query private var matches: [SavedReading]

    init(id: UUID) {
        self.id = id
        _matches = Query(filter: #Predicate<SavedReading> { $0.id == id })
    }

    var body: some View {
        ZStack {
            StarfieldBackground()
            if let reading = matches.first, let spread = Deck.bundled.spread(id: reading.spreadID) {
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text(reading.createdAt, format: .dateTime.day().month().year().hour().minute())
                            .font(.caption)
                            .foregroundStyle(Theme.secondaryText)
                        if !reading.question.isEmpty {
                            Text("“\(reading.question)”")
                                .font(Theme.title(20))
                                .italic()
                                .foregroundStyle(Theme.paleGold)
                        }
                        ForEach(reading.cards) { drawn in
                            if let card = Deck.bundled.card(id: drawn.cardID),
                               spread.positions.indices.contains(drawn.positionIndex) {
                                CardMeaningRow(card: card, drawn: drawn, position: spread.positions[drawn.positionIndex])
                            }
                        }
                        if !reading.interpretation.isEmpty {
                            VStack(alignment: .leading, spacing: 12) {
                                Label("Reading", systemImage: "sparkles")
                                    .font(.headline)
                                    .foregroundStyle(Theme.paleGold)
                                Text(reading.interpretation)
                                    .foregroundStyle(Theme.text)
                                    .lineSpacing(4)
                                    .textSelection(.enabled)
                            }
                            .panel()
                        }
                    }
                    .padding(16)
                }
                .navigationTitle(spread.name.value())
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button(role: .destructive) {
                            modelContext.delete(reading)
                            try? modelContext.save()
                            dismiss()
                        } label: {
                            Image(systemName: "trash")
                        }
                        .accessibilityLabel("Delete reading")
                    }
                }
            } else {
                ContentUnavailableView("Reading not found", systemImage: "questionmark.circle")
            }
        }
        .navigationBarTitleDisplayMode(.inline)
    }
}
