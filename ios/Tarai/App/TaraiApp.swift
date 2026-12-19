import SwiftData
import SwiftUI

@main
struct TaraiApp: App {
    @State private var appState: AppState
    @State private var purchases: PurchaseService
    private let interpreter: InterpretationService

    init() {
        // Scroll views hold a touch back until they know it isn't a scroll, so a quick tap on a
        // button never shows its pressed state. Deliver touches at once; scrolling still wins
        // as soon as the finger moves.
        UIScrollView.appearance().delaysContentTouches = false

        let state = AppState()
        _appState = State(initialValue: state)
        _purchases = State(initialValue: PurchaseService(installID: state.installID))

        let config = AppConfig.shared
        if let url = config.readingFunctionURL, let key = config.supabaseAnonKey {
            interpreter = RemoteInterpretationService(endpoint: url, anonKey: key)
        } else {
            interpreter = DemoInterpretationService(deck: .bundled)
        }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(appState)
                .environment(purchases)
                .environment(\.interpreter, interpreter)
                .preferredColorScheme(.dark)
                .tint(Theme.gold)
                .task { await purchases.refresh() }
                .task { await purchases.observeChanges() }
        }
        .modelContainer(for: SavedReading.self)
    }
}

/// Shows onboarding on first launch, then the main app.
struct RootView: View {
    @Environment(AppState.self) private var appState

    var body: some View {
        Group {
            if appState.hasCompletedOnboarding {
                HomeView()
            } else {
                OnboardingView()
            }
        }
        .onAppear { SoundService.shared.setMusic(enabled: appState.musicEnabled) }
    }
}

private struct InterpreterKey: EnvironmentKey {
    static let defaultValue: InterpretationService = DemoInterpretationService(deck: .bundled)
}

extension EnvironmentValues {
    var interpreter: InterpretationService {
        get { self[InterpreterKey.self] }
        set { self[InterpreterKey.self] = newValue }
    }
}
