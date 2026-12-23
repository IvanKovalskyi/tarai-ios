package com.ivankovalskyi.tarai.service

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivankovalskyi.tarai.app.AppConfig
import com.ivankovalskyi.tarai.data.AppState
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener

/** A subscription the user can buy, as shown on the paywall. */
data class SubscriptionOption(val id: String, val period: Period, val price: String) {
    enum class Period { MONTHLY, ANNUAL, OTHER }
}

/**
 * Subscription state and purchases. Backed by RevenueCat (Google Play Billing) when a key is
 * configured, otherwise simulated so the whole flow can be tried without a store.
 */
class PurchaseService(context: Context, config: AppConfig, private val appState: AppState) {
    var isSubscribed by mutableStateOf(false)
        private set
    var options by mutableStateOf(emptyList<SubscriptionOption>())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var lastError by mutableStateOf<String?>(null)
        private set

    val isSimulated = config.revenueCatAPIKey == null

    /** The anonymous id the server uses to check the subscription and the daily limit. */
    val appUserID: String

    private val entitlementID = config.entitlementID
    private var packages = emptyMap<String, Package>()

    init {
        val key = config.revenueCatAPIKey
        if (key == null) {
            appUserID = appState.installID
            isSubscribed = appState.simulatedSubscription
        } else {
            Purchases.logLevel = LogLevel.WARN
            Purchases.configure(PurchasesConfiguration.Builder(context, key).build())
            appUserID = Purchases.sharedInstance.appUserID
            // Keeps the status current when a subscription renews, expires or is bought elsewhere.
            Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener(::apply)
        }
    }

    /** Loads the current subscription status and the products for sale. */
    suspend fun refresh() {
        if (isSimulated) {
            options = listOf(
                SubscriptionOption("monthly", SubscriptionOption.Period.MONTHLY, "$4.99"),
                SubscriptionOption("annual", SubscriptionOption.Period.ANNUAL, "$29.99"),
            )
            return
        }
        loading {
            apply(Purchases.sharedInstance.awaitCustomerInfo())
            val available = Purchases.sharedInstance.awaitOfferings().current?.availablePackages.orEmpty()
            packages = available.associateBy { it.identifier }
            options = available.map {
                SubscriptionOption(
                    id = it.identifier,
                    period = when (it.packageType) {
                        PackageType.MONTHLY -> SubscriptionOption.Period.MONTHLY
                        PackageType.ANNUAL -> SubscriptionOption.Period.ANNUAL
                        else -> SubscriptionOption.Period.OTHER
                    },
                    price = it.product.price.formatted,
                )
            }
        }
    }

    /** Returns true when the user ends up subscribed. */
    suspend fun purchase(activity: Activity, option: SubscriptionOption): Boolean {
        if (isSimulated) {
            setSimulated(true)
            return true
        }
        val selected = packages[option.id] ?: return false
        loading {
            val result = Purchases.sharedInstance.awaitPurchase(PurchaseParams.Builder(activity, selected).build())
            apply(result.customerInfo)
        }
        return isSubscribed
    }

    suspend fun restore() {
        if (isSimulated) return
        loading { apply(Purchases.sharedInstance.awaitRestore()) }
    }

    /** Debug helper for the simulated store: turns the fake subscription off again. */
    fun resetSimulatedSubscription() {
        if (isSimulated) setSimulated(false)
    }

    private fun setSimulated(subscribed: Boolean) {
        isSubscribed = subscribed
        appState.simulatedSubscription = subscribed
    }

    private suspend fun loading(work: suspend () -> Unit) {
        lastError = null
        isLoading = true
        try {
            work()
        } catch (e: PurchasesTransactionException) {
            if (!e.userCancelled) lastError = e.message
        } catch (e: PurchasesException) {
            lastError = e.message
        } finally {
            isLoading = false
        }
    }

    private fun apply(info: CustomerInfo) {
        isSubscribed = info.entitlements[entitlementID]?.isActive == true
    }
}
