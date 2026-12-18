import Foundation
import Observation
#if canImport(RevenueCat)
import RevenueCat
#endif

/// A subscription the user can buy, as shown on the paywall.
struct SubscriptionOption: Identifiable, Hashable, Sendable {
    enum Period: Sendable { case monthly, annual, other }

    let id: String
    let period: Period
    let price: String
}

/// Subscription state and purchases. Backed by RevenueCat when a key is configured,
/// otherwise simulated so the whole flow can be tried in the simulator.
@MainActor
@Observable
final class PurchaseService {
    private(set) var isSubscribed = false
    private(set) var options: [SubscriptionOption] = []
    private(set) var isLoading = false
    var lastError: String?

    /// The anonymous id the server uses to check the subscription and the daily limit.
    private(set) var appUserID: String

    let isSimulated: Bool
    private let entitlementID: String

    #if canImport(RevenueCat)
    private var packages: [String: Package] = [:]
    #endif

    init(config: AppConfig = .shared, installID: String) {
        entitlementID = config.entitlementID
        appUserID = installID
        #if canImport(RevenueCat)
        if let key = config.revenueCatAPIKey {
            Purchases.logLevel = .warn
            Purchases.configure(withAPIKey: key)
            appUserID = Purchases.shared.appUserID
            isSimulated = false
            return
        }
        #endif
        isSimulated = true
        isSubscribed = UserDefaults.standard.bool(forKey: Self.simulatedKey)
    }

    private static let simulatedKey = "simulatedSubscription"

    /// Loads the current subscription status and the products for sale.
    func refresh() async {
        if isSimulated {
            options = [
                SubscriptionOption(id: "monthly", period: .monthly, price: "$4.99"),
                SubscriptionOption(id: "annual", period: .annual, price: "$29.99"),
            ]
            return
        }
        #if canImport(RevenueCat)
        isLoading = true
        defer { isLoading = false }
        do {
            let info = try await Purchases.shared.customerInfo()
            apply(info)
            let offerings = try await Purchases.shared.offerings()
            let available = offerings.current?.availablePackages ?? []
            packages = Dictionary(uniqueKeysWithValues: available.map { ($0.identifier, $0) })
            options = available.map { package in
                let period: SubscriptionOption.Period = switch package.packageType {
                case .monthly: .monthly
                case .annual: .annual
                default: .other
                }
                return SubscriptionOption(id: package.identifier, period: period,
                                          price: package.storeProduct.localizedPriceString)
            }
        } catch {
            lastError = error.localizedDescription
        }
        #endif
    }

    /// Keeps the status current when a subscription renews, expires or is bought elsewhere.
    func observeChanges() async {
        #if canImport(RevenueCat)
        guard !isSimulated else { return }
        for await info in Purchases.shared.customerInfoStream {
            apply(info)
        }
        #endif
    }

    /// Returns true when the user ends up subscribed.
    @discardableResult
    func purchase(_ option: SubscriptionOption) async -> Bool {
        lastError = nil
        if isSimulated {
            isSubscribed = true
            UserDefaults.standard.set(true, forKey: Self.simulatedKey)
            return true
        }
        #if canImport(RevenueCat)
        guard let package = packages[option.id] else { return false }
        isLoading = true
        defer { isLoading = false }
        do {
            let result = try await Purchases.shared.purchase(package: package)
            apply(result.customerInfo)
        } catch {
            lastError = error.localizedDescription
        }
        #endif
        return isSubscribed
    }

    func restore() async {
        lastError = nil
        if isSimulated { return }
        #if canImport(RevenueCat)
        isLoading = true
        defer { isLoading = false }
        do {
            apply(try await Purchases.shared.restorePurchases())
        } catch {
            lastError = error.localizedDescription
        }
        #endif
    }

    /// Debug helper for the simulated store: turns the fake subscription off again.
    func resetSimulatedSubscription() {
        guard isSimulated else { return }
        isSubscribed = false
        UserDefaults.standard.set(false, forKey: Self.simulatedKey)
    }

    #if canImport(RevenueCat)
    private func apply(_ info: CustomerInfo) {
        isSubscribed = info.entitlements[entitlementID]?.isActive == true
    }
    #endif
}
