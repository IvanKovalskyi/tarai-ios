import SwiftUI

struct SettingsView: View {
    @Environment(AppState.self) private var appState
    @Environment(PurchaseService.self) private var purchases
    @State private var showPaywall = false

    var body: some View {
        @Bindable var appState = appState
        ZStack {
            StarfieldBackground()
            Form {
                Section("Subscription") {
                    if purchases.isSubscribed {
                        Label("Subscription active", systemImage: "checkmark.seal.fill")
                            .foregroundStyle(Theme.gold)
                    } else {
                        Button("Get full readings") { showPaywall = true }
                    }
                    Button("Restore purchases") { Task { await purchases.restore() } }
                    if purchases.isSimulated && purchases.isSubscribed {
                        Button("Reset test subscription", role: .destructive) {
                            purchases.resetSimulatedSubscription()
                        }
                    }
                }
                .listRowBackground(Theme.surface)

                Section {
                    // The label sits on its own line above a segmented control, so the row keeps one
                    // height whichever option is picked (Ivan, 19.12: it jumped between 1 and 2 lines).
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Address me")
                        Picker("Address me", selection: $appState.addressForm) {
                            ForEach(AddressForm.allCases, id: \.self) { form in
                                Text(form.title).tag(form)
                            }
                        }
                        .pickerStyle(.segmented)
                        .labelsHidden()
                    }
                    .padding(.vertical, 4)
                } header: {
                    Text("Readings")
                } footer: {
                    Text("How the cards speak to you in Ukrainian, where words change with gender.")
                }
                .listRowBackground(Theme.surface)

                Section("Atmosphere") {
                    Toggle("Card sounds", isOn: $appState.soundEnabled)
                    Toggle("Background music", isOn: $appState.musicEnabled)
                        .onChange(of: appState.musicEnabled) { _, enabled in
                            SoundService.shared.setMusic(enabled: enabled)
                        }
                }
                .listRowBackground(Theme.surface)

                Section {
                    Toggle("Morning reminder", isOn: $appState.dailyReminderEnabled)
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
                } header: {
                    Text("Card of the day")
                } footer: {
                    Text("A gentle reminder at 9:00 that your card is waiting.")
                }
                .listRowBackground(Theme.surface)

                if purchases.isSimulated && AppConfig.shared.hasBackend {
                    // Until RevenueCat is set up, the server only knows a subscriber by this id
                    // being listed in DEV_PREMIUM_USER_IDS.
                    Section {
                        Text(purchases.appUserID)
                            .font(.footnote.monospaced())
                            .foregroundStyle(Theme.text)
                            .textSelection(.enabled)
                            .accessibilityLabel(Text("App user ID"))
                            .accessibilityValue(Text(verbatim: purchases.appUserID))
                        Button("Copy ID") { UIPasteboard.general.string = purchases.appUserID }
                        Button("Reset card of the day") { appState.resetCardOfDayForTesting() }
                    } header: {
                        Text("Testing")
                    } footer: {
                        Text("Test builds only. Add this ID to DEV_PREMIUM_USER_IDS on the server to get subscriber readings before RevenueCat is set up.")
                    }
                    .listRowBackground(Theme.surface)
                }

                Section("About") {
                    NavigationLink("Privacy policy") { LegalDocumentView(document: .privacy) }
                        .foregroundStyle(Theme.gold)
                    NavigationLink("Terms of use") { LegalDocumentView(document: .terms) }
                        .foregroundStyle(Theme.gold)
                    Text("Readings are for entertainment and self-reflection. They are not medical, legal or financial advice.")
                        .font(.footnote)
                        .foregroundStyle(Theme.secondaryText)
                    Text("Card images: Rider-Waite-Smith deck (1909), public domain.")
                        .font(.footnote)
                        .foregroundStyle(Theme.secondaryText)
                }
                .listRowBackground(Theme.surface)
            }
            .scrollContentBackground(.hidden)
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showPaywall) {
            PaywallView { showPaywall = false }
        }
    }
}
