package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.egyphs.webtopia.qrcmrm.R
import com.example.data.model.Currency
import com.example.data.repository.ChallengeRepository
import com.example.data.repository.ShopCatalog
import com.example.data.util.ValidationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Webtopia", appName)
  }

  @Test
  fun `load challenges and badges from repository`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = ChallengeRepository(context)
    val challenges = repo.getAllChallenges()
    val badges = repo.getAllBadges()

    assertEquals("Total challenges across all 3 temples should be exactly 93", 93, challenges.size)
    val htmlChallenges = repo.getChallengesForTemple("html")
    val cssChallenges = repo.getChallengesForTemple("css")
    val jsChallenges = repo.getChallengesForTemple("javascript")

    assertEquals("HTML Temple should have exactly 31 challenges", 31, htmlChallenges.size)
    assertEquals("CSS Temple should have exactly 31 challenges", 31, cssChallenges.size)
    assertEquals("JavaScript Temple should have exactly 31 challenges", 31, jsChallenges.size)

    assertTrue("Badges should not be empty", badges.isNotEmpty())
    assertNotNull(repo.getChallengeById("html_beg_1"))
    assertNotNull(repo.getChallengeById("css_sel_temple_sign"))
    assertNotNull(repo.getChallengeById("js_beg_1"))
    assertNotNull(repo.getChallengeById("dark-bug-siege-capstone"))
    assertNotNull(repo.getChallengeById("dark-bug-corrupted-scroll-capstone"))
    assertNotNull(repo.getChallengeById("dark-bug-logic-labyrinth"))
  }

  @Test
  fun `verify strict DB acquisition protocol compliance`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = ChallengeRepository(context)
    val challenges = repo.getAllChallenges()

    for (ch in challenges) {
      if (ch.type == "fill_blank") {
        assertTrue("Fill blank question ${ch.id} must contain ___", ch.question.contains("___"))
        assertTrue("Fill blank question ${ch.id} must have non-empty answer", ch.answer.isNotBlank())
      }
      if (ch.type == "multiple_choice") {
        val correctCount = ch.options.count { it.correct }
        assertEquals("Multiple choice question ${ch.id} must have exactly one correct option", 1, correctCount)
      }
      if (ch.isCapstone) {
        assertTrue("Capstone question ${ch.id} must have requirements", ch.requirements.isNotEmpty())
      }
    }
  }

  @Test
  fun `validate multiple choice challenges`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = ChallengeRepository(context)
    val allChallenges = repo.getAllChallenges()
    val mcChallenges = allChallenges.filter { it.isMultipleChoice }

    assertTrue("Should have multiple choice challenges", mcChallenges.isNotEmpty())

    for (challenge in mcChallenges) {
      val correctIndex = challenge.options.indexOfFirst { it.correct }.coerceAtLeast(0)
      val wrongIndex = if (correctIndex == 0) 1 else 0

      val correctResult = ValidationEngine.validateMultipleChoice(challenge, correctIndex)
      val wrongResult = ValidationEngine.validateMultipleChoice(challenge, wrongIndex)

      assertTrue("Correct option should pass for ${challenge.id}", correctResult.isSuccess)
      assertFalse("Wrong option should fail for ${challenge.id}", wrongResult.isSuccess)
    }
  }

  @Test
  fun `validate shop catalog items and currency pricing`() {
    val items = ShopCatalog.items
    assertTrue("Shop should have items", items.isNotEmpty())
    assertTrue("Shop should have skins", ShopCatalog.skins.isNotEmpty())
    assertTrue("Shop should have themes", ShopCatalog.themes.isNotEmpty())

    // Test Currency conversions
    assertEquals("$1.99", Currency.USD.formatPrice(1.99))
    assertEquals("98 EGP", Currency.EGP.formatPrice(2.00))
  }

  @Test
  fun `validate coding keyboard text insertion and backspace actions`() {
    val initial = androidx.compose.ui.text.input.TextFieldValue(
      text = "const ninja = ",
      selection = androidx.compose.ui.text.TextRange(14)
    )

    // Insert keyword
    val afterInsert = com.example.ui.components.insertTextIntoTextField(initial, "\"shadow\"", 8)
    assertEquals("const ninja = \"shadow\"", afterInsert.text)
    assertEquals(22, afterInsert.selection.start)

    // Backspace single char
    val afterBackspace = com.example.ui.components.backspaceTextField(afterInsert)
    assertEquals("const ninja = \"shadow", afterBackspace.text)
    assertEquals(21, afterBackspace.selection.start)

    // Insert bracket pair with cursor inside
    val emptyTfv = androidx.compose.ui.text.input.TextFieldValue(
      text = "",
      selection = androidx.compose.ui.text.TextRange(0)
    )
    val afterBrackets = com.example.ui.components.insertTextIntoTextField(emptyTfv, "{}", 1)
    assertEquals("{}", afterBrackets.text)
    assertEquals(1, afterBrackets.selection.start) // cursor between brackets!

    // Indent tab insertion
    val indented = com.example.ui.components.insertTextIntoTextField(afterBrackets, "  ", 2)
    assertEquals("{  }", indented.text)
    assertEquals(3, indented.selection.start)
  }

  @Test
  fun `verify AdConstants uses official Google test ad unit ids by default`() {
    assertFalse(com.example.ads.AdConstants.IS_PRODUCTION)
    assertEquals(
      "ca-app-pub-3940256099942544/5224354917",
      com.example.ads.AdConstants.REWARDED_AD_UNIT_ID
    )
    assertEquals(
      "ca-app-pub-3940256099942544/1033173712",
      com.example.ads.AdConstants.INTERSTITIAL_AD_UNIT_ID
    )
    assertEquals(
      "ca-app-pub-3940256099942544/9214589741",
      com.example.ads.AdConstants.BANNER_AD_UNIT_ID
    )
  }

  @Test
  fun `verify AdManager cooldown, level 1 skip, cache TTL, and ad-free bypass`() {
    com.example.ads.AdManager.resetForTesting()

    // Level 1 must skip interstitials
    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 1, nowMs = 200_000L))
    // Level 2+ eligible before first show
    assertTrue(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 200_000L))

    // 90s cooldown enforced after showing an interstitial
    com.example.ads.AdManager.markInterstitialShownAtForTesting(200_000L)
    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 250_000L))
    assertTrue(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 2, nowMs = 295_000L))

    // Ad-free bypass disables interstitials regardless of level or cooldown
    com.example.ads.AdManager.setAdFreeUser(true)
    assertFalse(com.example.ads.AdManager.isInterstitialEligible(challengeLevel = 3, nowMs = 500_000L))

    // 4-hour cache expiration
    assertTrue(com.example.ads.AdManager.isCacheExpired(loadedAtMs = 0L, nowMs = 1_000_000L))
    assertFalse(com.example.ads.AdManager.isCacheExpired(loadedAtMs = 1_000_000L, nowMs = 1_000_000L + 60_000L))
    assertTrue(
      com.example.ads.AdManager.isCacheExpired(
        loadedAtMs = 1_000_000L,
        nowMs = 1_000_000L + com.example.ads.AdConstants.AD_CACHE_EXPIRATION_MS
      )
    )
  }
}
