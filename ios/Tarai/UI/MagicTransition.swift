import SwiftUI

/// Golden stardust that bursts from a point and drifts up, fading out in about 0.8 s.
/// Drawn with one Canvas, so it costs a single layer however many specks there are.
struct StardustBurst: View {
    /// Where the burst starts, as a fraction of the view (the bottom button by default).
    var origin = UnitPoint(x: 0.5, y: 0.82)
    var duration: TimeInterval = 0.8

    @State private var start = Date()
    @State private var specks: [Speck] = (0..<46).map { _ in Speck() }

    var body: some View {
        TimelineView(.animation) { timeline in
            let progress = min(1, timeline.date.timeIntervalSince(start) / duration)
            Canvas { context, size in
                let center = CGPoint(x: size.width * origin.x, y: size.height * origin.y)
                let eased = 1 - pow(1 - progress, 3)
                for speck in specks {
                    let distance = speck.reach * eased * min(size.width, size.height) * 0.55
                    let x = center.x + cos(speck.angle) * distance
                    let y = center.y + sin(speck.angle) * distance - eased * speck.rise
                    let alpha = (1 - progress) * speck.brightness
                    let r = speck.radius * (1 - 0.5 * progress)
                    context.opacity = alpha
                    context.fill(Path(ellipseIn: CGRect(x: x - r, y: y - r, width: r * 2, height: r * 2)),
                                 with: .color(speck.pale ? Theme.paleGold : Theme.gold))
                    if speck.twinkle {
                        // A tiny four-point sparkle.
                        var star = Path()
                        let l = r * 3
                        star.move(to: CGPoint(x: x - l, y: y)); star.addLine(to: CGPoint(x: x + l, y: y))
                        star.move(to: CGPoint(x: x, y: y - l)); star.addLine(to: CGPoint(x: x, y: y + l))
                        context.stroke(star, with: .color(Theme.paleGold), lineWidth: 0.8)
                    }
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
        .onAppear { start = Date() }
    }

    private struct Speck {
        // Mostly upwards (angles around -90°), spread wide.
        let angle = Double.random(in: (-.pi * 0.95)...(-.pi * 0.05))
        let reach = Double.random(in: 0.25...1)
        let rise = Double.random(in: 20...90)
        let radius = Double.random(in: 1.2...3)
        let brightness = Double.random(in: 0.6...1)
        let pale = Bool.random()
        let twinkle = Double.random(in: 0...1) < 0.25
    }
}

/// How a main screen arrives (Ivan, 19.12): a soft fade-in out of a light blur, a burst of
/// stardust and, if asked, a quiet chime. With Reduce Motion only the chime and a plain fade.
private struct MagicEntrance: ViewModifier {
    let chime: Bool
    @Environment(AppState.self) private var appState
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var arrived = false
    @State private var showDust = false

    func body(content: Content) -> some View {
        content
            .opacity(arrived ? 1 : 0.4)
            .blur(radius: arrived || reduceMotion ? 0 : 6)
            .overlay {
                if showDust { StardustBurst() }
            }
            .onAppear {
                guard !arrived else { return }
                if chime { SoundService.shared.playChime(enabled: appState.soundEnabled) }
                withAnimation(.easeOut(duration: reduceMotion ? 0.2 : 0.35)) { arrived = true }
                guard !reduceMotion else { return }
                showDust = true
                Task {
                    try? await Task.sleep(for: .milliseconds(900))
                    showDust = false
                }
            }
    }
}

extension View {
    func magicEntrance(chime: Bool = true) -> some View {
        modifier(MagicEntrance(chime: chime))
    }

    /// Marks the view a zoom navigation grows out of (iOS 18+; nothing on iOS 17).
    @ViewBuilder
    func zoomSource(_ id: String, in namespace: Namespace.ID) -> some View {
        if #available(iOS 18.0, *) {
            matchedTransitionSource(id: id, in: namespace)
        } else {
            self
        }
    }

    /// The pushed screen grows out of its source instead of sliding in (iOS 18+). The back
    /// swipe still works; with Reduce Motion the standard push stays.
    @ViewBuilder
    func zoomTransition(from id: String, in namespace: Namespace.ID, enabled: Bool = true) -> some View {
        if #available(iOS 18.0, *), enabled {
            navigationTransition(.zoom(sourceID: id, in: namespace))
        } else {
            self
        }
    }
}
