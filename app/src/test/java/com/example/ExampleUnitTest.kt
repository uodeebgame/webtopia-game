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
    org.junit.Assert.assertEquals("com.egyphs.webtopia", com.example.ads.AdConstants.PACKAGE_NAME)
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
    assertTrue(previewFallback.text.contains("Preview"))

    val offlineFallback = com.example.billing.BillingCatalog.formatDisplayPrice(
      item = paidItem,
      storePrices = emptyMap(),
      fallbackCurrency = com.example.data.model.Currency.USD,
      isInspectionMode = false,
      isOfflineOrUnavailable = true
    )
    assertFalse(offlineFallback.isStorePrice)
    assertTrue(offlineFallback.isFallback)
    assertTrue(offlineFallback.text.contains("Offline Est."))

    val adFreeProfile = com.example.data.model.PlayerProfile(purchasedItemIds = setOf("skin_default", "theme_cyber", "remove_ads"))
    assertTrue(adFreeProfile.effectiveAdFree)
    assertFalse(adFreeProfile.hasUnlimitedHints)

    val masterProfile = com.example.data.model.PlayerProfile(isMasterTrainer = true)
    assertTrue(masterProfile.effectiveAdFree)
    assertTrue(masterProfile.hasUnlimitedHints)
  }
}
