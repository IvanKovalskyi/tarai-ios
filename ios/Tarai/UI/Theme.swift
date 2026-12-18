import SwiftUI

/// Dark, starry, gold-on-navy look shared by every screen. Matches the card back.
enum Theme {
    static let night = Color(red: 0.06, green: 0.07, blue: 0.14)
    static let midnight = Color(red: 0.10, green: 0.11, blue: 0.22)
    static let gold = Color(red: 0.85, green: 0.73, blue: 0.43)
    static let paleGold = Color(red: 0.95, green: 0.88, blue: 0.70)
    static let text = Color(red: 0.94, green: 0.93, blue: 0.97)
    static let secondaryText = Color(red: 0.70, green: 0.70, blue: 0.80)
    static let surface = Color.white.opacity(0.06)

    static let cardAspectRatio: CGFloat = 7.0 / 12.0
    static let cardCornerRadius: CGFloat = 10

    static func title(_ size: CGFloat = 30) -> Font { .system(size: size, weight: .semibold, design: .serif) }
}

/// Deep gradient with a still field of stars. Drawn once per size with a fixed seed,
/// so it doesn't flicker between redraws.
struct StarfieldBackground: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: [Theme.midnight, Theme.night], startPoint: .top, endPoint: .bottom)
            Canvas { context, size in
                var generator = SeededGenerator(seed: 42)
                for _ in 0..<140 {
                    let x = Double.random(in: 0...1, using: &generator) * size.width
                    let y = Double.random(in: 0...1, using: &generator) * size.height
                    let radius = Double.random(in: 0.4...1.4, using: &generator)
                    let opacity = Double.random(in: 0.25...0.9, using: &generator)
                    let rect = CGRect(x: x, y: y, width: radius * 2, height: radius * 2)
                    context.fill(Path(ellipseIn: rect), with: .color(Theme.paleGold.opacity(opacity)))
                }
            }
        }
        .ignoresSafeArea()
    }
}

/// The main gold call-to-action button.
struct GoldButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.headline)
            .foregroundStyle(Theme.night)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 16)
            .background(
                Capsule().fill(LinearGradient(colors: [Theme.paleGold, Theme.gold], startPoint: .top, endPoint: .bottom))
            )
            .opacity(isEnabled ? (configuration.isPressed ? 0.8 : 1) : 0.4)
            .scaleEffect(configuration.isPressed ? 0.98 : 1)
            .animation(.easeOut(duration: 0.15), value: configuration.isPressed)
    }
}

/// A quiet outlined secondary button.
struct OutlineButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.medium))
            .foregroundStyle(Theme.gold)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)
            .overlay(Capsule().stroke(Theme.gold.opacity(0.6), lineWidth: 1))
            .opacity(configuration.isPressed ? 0.7 : 1)
    }
}

extension View {
    /// Rounded translucent panel used for text blocks.
    func panel() -> some View {
        padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 16).fill(Theme.surface))
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Theme.gold.opacity(0.15), lineWidth: 1))
    }
}
