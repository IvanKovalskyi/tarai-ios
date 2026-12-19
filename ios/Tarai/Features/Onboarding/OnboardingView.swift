import SwiftUI

/// Three short screens: what the app is, the disclaimer, and the optional morning reminder.
/// Ends by going straight into the free first reading.
struct OnboardingView: View {
    @Environment(AppState.self) private var appState
    @State private var page = 0

    var body: some View {
        ZStack {
            StarfieldBackground()
            VStack(spacing: 24) {
                TabView(selection: $page) {
                    welcome.tag(0)
                    disclaimer.tag(1)
                    reminder.tag(2)
                }
                .tabViewStyle(.page(indexDisplayMode: .always))

                Button(page < 2 ? LocalizedStringKey("Continue") : LocalizedStringKey("Make my first reading")) {
                    if page < 2 {
                        withAnimation { page += 1 }
                    } else {
                        appState.shouldOpenFirstReading = true
                        appState.hasCompletedOnboarding = true
                    }
                }
                .buttonStyle(GoldButtonStyle())
                .padding(.horizontal, 32)
                .padding(.bottom, 24)
            }
        }
    }

    private var welcome: some View {
        OnboardingPage(
            imageName: "CardBack",
            title: "Ask the cards",
            text: "Think of a question or type it in, choose a spread and turn the cards over one by one. Then read what they say about your question."
        )
    }

    private var disclaimer: some View {
        OnboardingPage(
            systemImage: "sparkles",
            title: "For reflection, not prediction",
            text: "Readings are for entertainment and self-reflection. They are written by AI and are not medical, legal or financial advice. Your questions and readings stay on your phone."
        )
    }

    private var reminder: some View {
        @Bindable var appState = appState
        return VStack(spacing: 20) {
            OnboardingPage(
                systemImage: "sun.and.horizon",
                title: "A free card every day",
                text: "Each day one card waits for you on the home screen. Want a gentle reminder in the morning?"
            )
            Toggle("Morning reminder", isOn: $appState.dailyReminderEnabled)
                .padding(.horizontal, 40)
                .foregroundStyle(Theme.text)
                .onChange(of: appState.dailyReminderEnabled) { _, enabled in
                    Task {
                        if enabled {
                            let granted = await NotificationService.enableDailyReminder()
                            if !granted { appState.dailyReminderEnabled = false }
                        } else {
                            NotificationService.disableDailyReminder()
                        }
                    }
                }
        }
        // Keep the toggle clear of the page indicator dots.
        .padding(.bottom, 56)
    }
}

private struct OnboardingPage: View {
    var imageName: String?
    var systemImage: String?
    let title: LocalizedStringKey
    let text: LocalizedStringKey

    var body: some View {
        VStack(spacing: 24) {
            Spacer()
            if let imageName {
                CardFace(imageName: imageName)
                    .frame(height: 220)
            } else if let systemImage {
                Image(systemName: systemImage)
                    .font(.system(size: 64, weight: .light))
                    .foregroundStyle(Theme.gold)
                    .frame(height: 120)
                    .accessibilityHidden(true)
            }
            Text(title)
                .font(Theme.title())
                .foregroundStyle(Theme.paleGold)
                .multilineTextAlignment(.center)
                .minimumScaleFactor(0.8)
                .padding(.horizontal, 24)
            Text(text)
                .font(.body)
                .foregroundStyle(Theme.secondaryText)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            Spacer()
        }
    }
}

#Preview {
    OnboardingView()
        .environment(AppState(defaults: UserDefaults(suiteName: "preview")!))
}
