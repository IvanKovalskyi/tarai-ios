import SwiftUI

/// A tarot card that can lie face down and flip over in 3D. A reversed card shows its face upside down.
struct CardView: View {
    let card: Card
    let isReversed: Bool
    let isFaceUp: Bool

    var body: some View {
        ZStack {
            CardFace(imageName: "CardBack")
                .opacity(isFaceUp ? 0 : 1)
            CardFace(imageName: card.imageName)
                .rotationEffect(.degrees(isReversed ? 180 : 0))
                // Pre-rotated so the face reads correctly once the whole card has turned 180°.
                .rotation3DEffect(.degrees(180), axis: (x: 0, y: 1, z: 0))
                .opacity(isFaceUp ? 1 : 0)
        }
        .rotation3DEffect(.degrees(isFaceUp ? 180 : 0), axis: (x: 0, y: 1, z: 0), perspective: 0.5)
        .animation(.spring(response: 0.6, dampingFraction: 0.8), value: isFaceUp)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
    }

    private var accessibilityText: Text {
        guard isFaceUp else { return Text("Face-down card") }
        let name = card.name.value()
        return isReversed ? Text("\(name), reversed") : Text(name)
    }
}

/// One side of a card: an image clipped to the card shape with a thin gold edge.
struct CardFace: View {
    let imageName: String

    var body: some View {
        Image(imageName)
            .resizable()
            .aspectRatio(Theme.cardAspectRatio, contentMode: .fit)
            .clipShape(RoundedRectangle(cornerRadius: Theme.cardCornerRadius))
            .overlay(
                RoundedRectangle(cornerRadius: Theme.cardCornerRadius)
                    .stroke(Theme.gold.opacity(0.5), lineWidth: 1)
            )
            .shadow(color: .black.opacity(0.5), radius: 8, y: 4)
    }
}

#Preview {
    HStack {
        CardView(card: Deck.bundled.cards[16], isReversed: false, isFaceUp: false)
        CardView(card: Deck.bundled.cards[16], isReversed: true, isFaceUp: true)
    }
    .frame(height: 260)
    .padding()
    .background(StarfieldBackground())
}
