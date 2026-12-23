package com.ivankovalskyi.tarai.app

import com.ivankovalskyi.tarai.BuildConfig

/**
 * Keys for the backend and purchases. They come from `android/config.properties`, which is
 * git-ignored; copy `config.example.properties` and fill it in. Without it the app runs in demo
 * mode: readings are composed from the bundled card meanings and purchases are simulated.
 */
class AppConfig(
    readingFunctionURL: String?,
    supabaseAnonKey: String?,
    revenueCatAPIKey: String?,
    entitlementID: String?,
) {
    val readingFunctionURL = filled(readingFunctionURL)
    val supabaseAnonKey = filled(supabaseAnonKey)
    val revenueCatAPIKey = filled(revenueCatAPIKey)

    /** RevenueCat entitlement that unlocks AI readings. */
    val entitlementID = filled(entitlementID) ?: "premium"

    val hasBackend get() = readingFunctionURL != null && supabaseAnonKey != null

    companion object {
        /** Empty values and untouched `YOUR_…` placeholders count as missing. */
        private fun filled(value: String?) = value?.trim()?.takeUnless { it.isEmpty() || it.startsWith("YOUR_") }

        fun fromBuild() = AppConfig(
            readingFunctionURL = BuildConfig.READING_FUNCTION_URL,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            revenueCatAPIKey = BuildConfig.REVENUECAT_API_KEY,
            entitlementID = BuildConfig.REVENUECAT_ENTITLEMENT_ID,
        )
    }
}
