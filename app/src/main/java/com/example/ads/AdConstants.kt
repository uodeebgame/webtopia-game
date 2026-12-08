package com.example.ads

import com.egyphs.webtopia.qrcmrm.BuildConfig

/**
 * Centralized AdMob Configuration & Ad Unit Identifiers for Webtopia.
 *
 * Flip [IS_PRODUCTION] to `true` only for signed release builds once live
 * AdMob inventory is verified. Defaults to `false` so development and QA
 * always use official Google Test Ad Unit IDs.
 */
object AdConstants {
    // Read from BuildConfig (set via buildConfigField per build type):
    //  debug -> false (Google test ad units), release -> true (live Webtopia ad units)
    val IS_PRODUCTION: Boolean = BuildConfig.IS_PRODUCTION
    val isReleaseMode: Boolean
        get() = IS_PRODUCTION || !BuildConfig.DEBUG

    const val PACKAGE_NAME = "com.egyphs.webtopia.qrcmrm"
    const val APP_ID = "ca-app-pub-4489770480754566~9024715956"

    // Official Google AdMob Test Ad Unit IDs
    const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    const val TEST_NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

    // Production Webtopia Ad Unit IDs (com.egyphs.webtopia)
    const val PROD_REWARDED_AD_UNIT_ID = "ca-app-pub-4489770480754566/6430342201"
    const val PROD_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-4489770480754566/5468509127"
    const val PROD_BANNER_AD_UNIT_ID = "ca-app-pub-4489770480754566/2790374892"
    const val PROD_NATIVE_AD_UNIT_ID = "ca-app-pub-4489770480754566/8681101021"

    val REWARDED_AD_UNIT_ID: String
        get() = if (isReleaseMode) PROD_REWARDED_AD_UNIT_ID else TEST_REWARDED_AD_UNIT_ID

    val INTERSTITIAL_AD_UNIT_ID: String
        get() = if (isReleaseMode) PROD_INTERSTITIAL_AD_UNIT_ID else TEST_INTERSTITIAL_AD_UNIT_ID

    val BANNER_AD_UNIT_ID: String
        get() = if (isReleaseMode) PROD_BANNER_AD_UNIT_ID else TEST_BANNER_AD_UNIT_ID

    val NATIVE_AD_UNIT_ID: String
        get() = if (isReleaseMode) PROD_NATIVE_AD_UNIT_ID else TEST_NATIVE_AD_UNIT_ID

    // Frequency capping, load timeout, & cache freshness
    const val INTERSTITIAL_COOLDOWN_MS: Long = 90_000L // 90 seconds between interstitials
    const val AD_CACHE_EXPIRATION_MS: Long = 4L * 60L * 60L * 1000L // 4-hour AdMob cache TTL
    const val AD_LOAD_TIMEOUT_MS: Long = 10_000L // Prevent stuck loading states on slow/no-fill networks
}
