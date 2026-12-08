package com.example

import com.example.data.model.Challenge
import com.example.data.util.ValidationEngine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun testHtmlValidationSuccess() {
    val sampleCode = """
      <body>
        <header><h1>Bridge Entrance</h1></header>
        <p>Path through the temple</p>
        <ul>
          <li>Step 1</li>
          <li>Step 2</li>
        </ul>
      </body>
    """.trimIndent()

    val rules = listOf(
      "Contains <header>",
      "Contains <p>",
      "Contains <ul>",
      "Contains <li>"
    )

    val challenge = Challenge(
      id = "html_test_1",
      temple = "html",
      title = "HTML Test",
      description = "Test challenge",
      validationRules = rules,
      xpReward = 50
    )

    val result = ValidationEngine.validateCode(sampleCode, challenge)
    assertTrue(result.isSuccess)
  }

  @Test
  fun testHtmlValidationFailure() {
    val sampleCode = """
      <body>
        <p>Only a paragraph</p>
      </body>
    """.trimIndent()

    val rules = listOf(
      "Contains <header>",
      "Contains <p>",
      "Contains <ul>"
    )

    val challenge = Challenge(
      id = "html_test_2",
      temple = "html",
      title = "HTML Test 2",
      description = "Test challenge",
      validationRules = rules,
      xpReward = 50
    )

    val result = ValidationEngine.validateCode(sampleCode, challenge)
    assertFalse(result.isSuccess)
  }

  @Test
  fun testCssValidationSuccess() {
    val cssCode = """
      .container {
        display: flex;
        gap: 20px;
      }
      .item {
        flex: 1;
      }
    """.trimIndent()

    val rules = listOf(
      "Contains display: flex",
      "OR Contains display: grid",
      "Contains gap",
      "Contains flex"
    )

    val challenge = Challenge(
      id = "css_test_1",
      temple = "css",
      title = "CSS Test",
      description = "Test challenge",
      validationRules = rules,
      xpReward = 50
    )

    val result = ValidationEngine.validateCode(cssCode, challenge)
    assertTrue(result.isSuccess)
  }

  @Test
  fun testAdConstantsTestIdsByDefault() {
    assertFalse(com.example.ads.AdConstants.IS_PRODUCTION)
    assertFalse(com.example.ads.AdConstants.isReleaseMode)
    org.junit.Assert.assertEquals("com.egyphs.webtopia.qrcmrm", com.example.ads.AdConstants.PACKAGE_NAME)
    org.junit.Assert.assertEquals("ca-app-pub-4489770480754566~9024715956", com.example.ads.AdConstants.APP_ID)
    org.junit.Assert.assertEquals(
      "ca-app-pub-3940256099942544/5224354917",
      com.example.ads.AdConstants.REWARDED_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-3940256099942544/1033173712",
      com.example.ads.AdConstants.INTERSTITIAL_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-3940256099942544/9214589741",
      com.example.ads.AdConstants.BANNER_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-3940256099942544/2247696110",
      com.example.ads.AdConstants.NATIVE_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-4489770480754566/6430342201",
      com.example.ads.AdConstants.PROD_REWARDED_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-4489770480754566/5468509127",
      com.example.ads.AdConstants.PROD_INTERSTITIAL_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-4489770480754566/2790374892",
      com.example.ads.AdConstants.PROD_BANNER_AD_UNIT_ID
    )
    org.junit.Assert.assertEquals(
      "ca-app-pub-4489770480754566/8681101021",
      com.example.ads.AdConstants.PROD_NATIVE_AD_UNIT_ID
    )
    assertTrue(com.example.ads.AdConstants.AD_LOAD_TIMEOUT_MS > 0L)
  }

  @Test
  fun testAdManagerCooldownLevel1SkipCacheTtlAndAdFreeBypass() {
    com.example.ads.AdManager.resetForTesting()
    assertFalse(com.example.ads.AdManager.canRequestAds.value)

    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 1, nowMs = 200_000L))
    assertTrue(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 200_000L))

    com.example.ads.AdManager.markInterstitialShownAtForTesting(200_000L)
    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 250_000L))
    assertTrue(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 295_000L))

    com.example.ads.AdManager.setAdFreeUser(true)
    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 3, nowMs = 500_000L))

    assertTrue(com.example.ads.AdManager.isCacheExpired(loadedAtMs = 0L, nowMs = 1_000_000L))
    assertFalse(com.example.ads.AdManager.isCacheExpired(loadedAtMs = 1_000_000L, nowMs = 1_060_000L))
    assertTrue(
      com.example.ads.AdManager.isCacheExpired(
        loadedAtMs = 1_000_000L,
        nowMs = 1_000_000L + com.example.ads.AdConstants.AD_CACHE_EXPIRATION_MS
      )
    )
  }

  @Test
  fun testValidationEngineLineErrorDetectionAndLiveSummary() {
    val nestingChallenge = Challenge(
      id = "html_nesting_line_test",
      temple = "html",
      title = "Nesting Line Test",
      description = "Fix mismatched tag",
      validationRules = listOf("Contains <section>", "Proper nesting", "Does not contain <font>"),
      xpReward = 50
    )

    val emptySummary = ValidationEngine.getLiveCheckSummary("   ", nestingChallenge)
    assertTrue(emptySummary.isEmpty)
    assertFalse(emptySummary.isReady)
    org.junit.Assert.assertEquals(0, emptySummary.passedCount)
    org.junit.Assert.assertEquals(3, emptySummary.totalCount)

    val brokenCode = """
      <section>
        <p>Hello</p>
        <font>Old tag</font>
      </div>
    """.trimIndent()

    val brokenResult = ValidationEngine.validateCode(brokenCode, nestingChallenge)
    assertFalse(brokenResult.isSuccess)
    // Line 4 has mismatched </div> while <section> is on stack
    org.junit.Assert.assertEquals(4, brokenResult.primaryErrorLine)
    val forbiddenRule = brokenResult.ruleStatuses.first { it.ruleDescription == "Does not contain <font>" }
    assertFalse(forbiddenRule.isPassed)
    org.junit.Assert.assertEquals(3, forbiddenRule.errorLine)

    val partialSummary = ValidationEngine.getLiveCheckSummary(brokenCode, nestingChallenge)
    assertFalse(partialSummary.isEmpty)
    assertFalse(partialSummary.isReady)
    org.junit.Assert.assertEquals(1, partialSummary.passedCount)
    org.junit.Assert.assertEquals(3, partialSummary.totalCount)

    val fixedCode = """
      <section>
        <p>Hello</p>
      </section>
    """.trimIndent()
    val fixedResult = ValidationEngine.validateCode(fixedCode, nestingChallenge)
    assertTrue(fixedResult.isSuccess)
    org.junit.Assert.assertNull(fixedResult.primaryErrorLine)

    val readySummary = ValidationEngine.getLiveCheckSummary(fixedCode, nestingChallenge)
    assertTrue(readySummary.isReady)
    org.junit.Assert.assertEquals(3, readySummary.passedCount)
  }

  @Test
  fun testBillingCatalogAndDisplayPriceFallbacks() {
    com.example.billing.BillingManager.resetForTesting()

    assertTrue(com.example.billing.BillingCatalog.isConsumable("bundle_hints_10"))
    assertFalse(com.example.billing.BillingCatalog.isNonConsumable("bundle_hints_10"))
    assertTrue(com.example.billing.BillingCatalog.isNonConsumable("remove_ads"))
    assertTrue(com.example.billing.BillingCatalog.isNonConsumable("bundle_master_trainer"))
    assertTrue(com.example.billing.BillingCatalog.grantsAdFree("remove_ads"))
    assertTrue(com.example.billing.BillingCatalog.grantsAdFree("bundle_master_trainer"))
    assertFalse(com.example.billing.BillingCatalog.grantsAdFree("skin_golden"))
    org.junit.Assert.assertEquals(10, com.example.billing.BillingCatalog.hintScrollsPerUnit("bundle_hints_10"))

    val paidItem = com.example.data.repository.ShopCatalog.items.first { it.id == "remove_ads" }
    val storePrice = com.example.billing.BillingCatalog.formatDisplayPrice(
      item = paidItem,
      storePrices = mapOf("remove_ads" to "EGP 149.99"),
      fallbackCurrency = com.example.data.model.Currency.USD,
      isInspectionMode = false,
      isOfflineOrUnavailable = false
    )
    assertTrue(storePrice.isStorePrice)
    assertFalse(storePrice.isFallback)
    org.junit.Assert.assertEquals("EGP 149.99", storePrice.text)

    val previewFallback = com.example.billing.BillingCatalog.formatDisplayPrice(
      item = paidItem,
      storePrices = emptyMap(),
      fallbackCurrency = com.example.data.model.Currency.USD,
      isInspectionMode = true,
      isOfflineOrUnavailable = false
    )
    assertFalse(previewFallback.isStorePrice)
    assertTrue(previewFallback.isFallback)
    assertFalse(previewFallback.text.contains("Est."))
    org.junit.Assert.assertEquals("$2.99", previewFallback.text)

    val offlineFallback = com.example.billing.BillingCatalog.formatDisplayPrice(
      item = paidItem,
      storePrices = emptyMap(),
      fallbackCurrency = com.example.data.model.Currency.USD,
      isInspectionMode = false,
      isOfflineOrUnavailable = true
    )
    assertFalse(offlineFallback.isStorePrice)
    assertTrue(offlineFallback.isFallback)
    assertFalse(offlineFallback.text.contains("Est."))
    org.junit.Assert.assertEquals("$2.99", offlineFallback.text)

    val adFreeProfile = com.example.data.model.PlayerProfile(purchasedItemIds = setOf("skin_default", "theme_cyber", "remove_ads"))
    assertTrue(adFreeProfile.effectiveAdFree)
    assertFalse(adFreeProfile.hasUnlimitedHints)

    val masterProfile = com.example.data.model.PlayerProfile(isMasterTrainer = true)
    assertTrue(masterProfile.effectiveAdFree)
    assertTrue(masterProfile.hasUnlimitedHints)
  }

  @Test
  fun testSmartQuoteNormalizationInValidationEngine() {
    val anchorChallenge = Challenge(
      id = "html_anchor_quote_test",
      temple = "html",
      title = "Anchor Destination Link",
      description = "Create a link",
      validationRules = listOf("Contains <a href=\"https://www.example.com\">", "Contains </a>"),
      xpReward = 50
    )

    val curlyQuoteCode = "<a href=“https://www.example.com”>Click Here</a>"
    val curlyResult = ValidationEngine.validateCode(curlyQuoteCode, anchorChallenge)
    assertTrue(curlyResult.isSuccess)

    val straightQuoteCode = "<a href=\"https://www.example.com\">Click Here</a>"
    val straightResult = ValidationEngine.validateCode(straightQuoteCode, anchorChallenge)
    assertTrue(straightResult.isSuccess)
  }

  @Test
  fun testTempleBgmMappingsAndLifecycleMuteSafety() {
    com.example.ui.util.SoundManager.resetForTesting()

    val htmlBgm = com.example.ui.util.SoundManager.resolveBgmResForTemple(com.example.data.model.TempleType.HTML)
    val cssBgm = com.example.ui.util.SoundManager.resolveBgmResForTemple(com.example.data.model.TempleType.CSS)
    val jsBgm = com.example.ui.util.SoundManager.resolveBgmResForTemple(com.example.data.model.TempleType.JAVASCRIPT)

    org.junit.Assert.assertEquals(com.egyphs.webtopia.qrcmrm.R.raw.bgm_temple_structure, htmlBgm)
    org.junit.Assert.assertEquals(com.egyphs.webtopia.qrcmrm.R.raw.bgm_temple_style, cssBgm)
    org.junit.Assert.assertEquals(com.egyphs.webtopia.qrcmrm.R.raw.bgm_temple_logic, jsBgm)
    assertTrue(setOf(htmlBgm, cssBgm, jsBgm).size == 3)

    // No BGM should be allocated or playable outside temples at launch
    org.junit.Assert.assertNull(com.example.ui.util.SoundManager.getActiveTempleForTesting())
    assertFalse(com.example.ui.util.SoundManager.isPlayerAllocatedForTesting())
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())

    // Entering a temple enables playback when foreground, unmuted, and unobstructed
    com.example.ui.util.SoundManager.setTempleForTesting(com.example.data.model.TempleType.HTML)
    assertTrue(com.example.ui.util.SoundManager.canPlayTempleBgm())

    // Muting stops playback immediately; unmuting restores eligibility
    com.example.ui.util.SoundManager.setMusicEnabled(null, false)
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())
    com.example.ui.util.SoundManager.setMusicEnabled(null, true)
    assertTrue(com.example.ui.util.SoundManager.canPlayTempleBgm())

    // Full-screen ads & modal dialogs pause temple BGM and resume on dismissal
    com.example.ui.util.SoundManager.setFullScreenAdShowing(null, true)
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())
    com.example.ui.util.SoundManager.setFullScreenAdShowing(null, false)
    assertTrue(com.example.ui.util.SoundManager.canPlayTempleBgm())

    com.example.ui.util.SoundManager.setModalDialogVisible(null, true)
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())
    com.example.ui.util.SoundManager.setModalDialogVisible(null, false)
    assertTrue(com.example.ui.util.SoundManager.canPlayTempleBgm())

    // Activity lifecycle pause/stop blocks playback
    com.example.ui.util.SoundManager.onActivityPaused()
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())
    com.example.ui.util.SoundManager.onActivityStopped()
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())

    // Leaving temple clears active temple & player
    com.example.ui.util.SoundManager.leaveTemple()
    org.junit.Assert.assertNull(com.example.ui.util.SoundManager.getActiveTempleForTesting())
    assertFalse(com.example.ui.util.SoundManager.isPlayerAllocatedForTesting())
    assertFalse(com.example.ui.util.SoundManager.canPlayTempleBgm())
  }

  @Test
  fun testCloudSyncProfileMergePreservesProgressAndUnlocks() {
    val local = com.example.data.model.PlayerProfile(
      xp = 1350,
      level = 2,
      completedLevels = setOf("html_1", "html_2"),
      unlockedBadges = setOf("first_challenge"),
      hintsUsed = 1,
      totalAttempts = 4,
      flawlessCompletions = 1,
      purchasedItemIds = setOf("skin_default", "theme_cyber", "skin_golden"),
      equippedSkinId = "skin_golden",
      equippedThemeId = "theme_cyber",
      hintScrollsRemaining = 7,
      isMasterTrainer = false,
      isAdFree = false
    )
    val remote = com.example.data.cloud.CloudUserProgress(
      userId = "uid-test-123",
      xp = 2400L,
      level = 3L,
      completedLevels = listOf("html_1", "css_1"),
      unlockedBadges = listOf("first_challenge", "hint_free"),
      hintsUsed = 2L,
      totalAttempts = 9L,
      flawlessCompletions = 3L,
      hintScrollsRemaining = 4L,
      equippedSkinId = "skin_default",
      equippedThemeId = "theme_sakura",
      purchasedItemIds = listOf("skin_default", "theme_cyber", "theme_sakura", "remove_ads")
    )

    val merged = com.example.data.repository.UserPreferencesRepository.mergeLocalAndRemote(local, remote)

    org.junit.Assert.assertEquals(2400, merged.xp)
    org.junit.Assert.assertEquals(3, merged.level)
    org.junit.Assert.assertEquals(setOf("html_1", "html_2", "css_1"), merged.completedLevels)
    org.junit.Assert.assertEquals(setOf("first_challenge", "hint_free"), merged.unlockedBadges)
    org.junit.Assert.assertEquals(2, merged.hintsUsed)
    org.junit.Assert.assertEquals(9, merged.totalAttempts)
    org.junit.Assert.assertEquals(3, merged.flawlessCompletions)
    org.junit.Assert.assertEquals(7, merged.hintScrollsRemaining)
    org.junit.Assert.assertEquals("skin_golden", merged.equippedSkinId)
    org.junit.Assert.assertEquals("theme_sakura", merged.equippedThemeId)
    assertTrue(merged.purchasedItemIds.containsAll(listOf("skin_golden", "theme_sakura", "remove_ads")))
    assertTrue(merged.effectiveAdFree)
    assertFalse(merged.isMasterTrainer)
  }

  @Test
  fun testShopCatalogParityUnifiedOwnershipAndBillingDiagnostics() {
    val shopIds = com.example.data.repository.ShopCatalog.items.map { it.id }.toSet()
    val catalogIds = com.example.billing.BillingCatalog.FREE_DEFAULT_ITEMS +
      com.example.billing.BillingCatalog.ALL_INAPP_PRODUCT_IDS
    org.junit.Assert.assertEquals(14, shopIds.size)
    org.junit.Assert.assertEquals(12, com.example.billing.BillingCatalog.ALL_INAPP_PRODUCT_IDS.size)
    org.junit.Assert.assertEquals(catalogIds, shopIds)

    // Free defaults and Master Trainer bundle grant remove_ads ownership immediately
    assertTrue(
      com.example.billing.BillingCatalog.isItemOwned(
        itemId = "skin_default",
        profilePurchasedIds = emptySet()
      )
    )
    assertTrue(
      com.example.billing.BillingCatalog.isItemOwned(
        itemId = com.example.billing.BillingCatalog.PRODUCT_REMOVE_ADS,
        profilePurchasedIds = emptySet(),
        livePlayOwnedIds = setOf(com.example.billing.BillingCatalog.PRODUCT_MASTER_TRAINER)
      )
    )
    assertFalse(
      com.example.billing.BillingCatalog.isItemOwned(
        itemId = com.example.billing.BillingCatalog.PRODUCT_HINTS_10,
        profilePurchasedIds = setOf(com.example.billing.BillingCatalog.PRODUCT_MASTER_TRAINER)
      )
    )
    assertFalse(
      com.example.billing.BillingCatalog.isItemOwned(
        itemId = com.example.billing.BillingCatalog.PRODUCT_SKIN_GOLDEN,
        profilePurchasedIds = setOf("skin_default", "theme_cyber")
      )
    )

    // Preview/non-Play should surface setup notice without retry loop
    val previewDiag = com.example.billing.BillingManager.classifyBillingFailure(
      responseCode = com.android.billingclient.api.BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
      debugMessage = "Billing service unavailable on device",
      contextLabel = "Checkout",
      isOnline = true,
      hasPlayStore = false
    )
    org.junit.Assert.assertEquals(com.example.billing.BillingIssueType.PREVIEW_OR_UNSUPPORTED, previewDiag.type)
    assertFalse(previewDiag.canRetry)

    // Real Play device offline / disconnected / missing SKU should surface specific cause + Retry
    val offlineDiag = com.example.billing.BillingManager.classifyBillingFailure(
      responseCode = com.android.billingclient.api.BillingClient.BillingResponseCode.NETWORK_ERROR,
      debugMessage = null,
      contextLabel = "Checkout",
      isOnline = false,
      hasPlayStore = true
    )
    org.junit.Assert.assertEquals(com.example.billing.BillingIssueType.OFFLINE, offlineDiag.type)
    assertTrue(offlineDiag.canRetry)

    val disconnectedDiag = com.example.billing.BillingManager.classifyBillingFailure(
      responseCode = com.android.billingclient.api.BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
      debugMessage = null,
      contextLabel = "Checkout",
      isOnline = true,
      hasPlayStore = true
    )
    org.junit.Assert.assertEquals(com.example.billing.BillingIssueType.SERVICE_DISCONNECTED, disconnectedDiag.type)
    assertTrue(disconnectedDiag.canRetry)
    assertFalse(disconnectedDiag.message.contains("temporarily unavailable", ignoreCase = true))

    val skuMissingDiag = com.example.billing.BillingManager.classifyBillingFailure(
      responseCode = com.android.billingclient.api.BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
      debugMessage = null,
      contextLabel = "Checkout",
      skuId = "skin_golden",
      isOnline = true,
      hasPlayStore = true
    )
    org.junit.Assert.assertEquals(com.example.billing.BillingIssueType.SKU_NOT_CONFIGURED, skuMissingDiag.type)
    assertTrue(skuMissingDiag.canRetry)
    assertTrue(skuMissingDiag.message.contains("skin_golden"))
  }
}
