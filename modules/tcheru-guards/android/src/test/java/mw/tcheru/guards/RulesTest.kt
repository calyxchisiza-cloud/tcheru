package mw.tcheru.guards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import mw.tcheru.guards.CallTracker.Mode
import mw.tcheru.guards.CallTracker.State
import mw.tcheru.guards.Rules.MoneyAction

class RulesTest {
  private val now = 1_800_000_000_000L
  private fun strong(g: Guard) = Sign(g, "x", true)

  // Verdicts

  @Test fun nothingKnownIsGreyNotGreen() = assertEquals(Verdict.GREY, Rules.decide(emptyList()))
  @Test fun greenNeedsProof() = assertEquals(Verdict.GREEN, Rules.decide(emptyList(), verified = true))
  @Test fun weakSignsStayGrey() = assertEquals(Verdict.GREY, Rules.decide(listOf(Sign(Guard.LINK, "a", false), Sign(Guard.APP, "b", false))))
  @Test fun oneStrongSignIsAmber() = assertEquals(Verdict.AMBER, Rules.decide(listOf(strong(Guard.LINK))))
  @Test fun twoStrongSignsFromOneGuardStayAmber() = assertEquals(Verdict.AMBER, Rules.decide(listOf(strong(Guard.LINK), strong(Guard.LINK))))
  @Test fun twoGuardsAgreeingIsRed() = assertEquals(Verdict.RED, Rules.decide(listOf(strong(Guard.LINK), strong(Guard.CALL))))
  @Test fun threatListBeatsVerified() = assertEquals(Verdict.RED, Rules.decide(emptyList(), onThreatList = true, verified = true))
  @Test fun aWarningBeatsVerified() = assertEquals(Verdict.AMBER, Rules.decide(listOf(strong(Guard.LINK)), verified = true))

  // Number reports

  @Test fun reportThresholds() {
    assertEquals(Verdict.GREY, Rules.number(1, false, false))
    assertEquals(Verdict.AMBER, Rules.number(2, false, false))
    assertEquals(Verdict.AMBER, Rules.number(4, false, false))
    assertEquals(Verdict.RED, Rules.number(5, false, false))
    assertEquals(Verdict.AMBER, Rules.number(1, true, false))
  }

  @Test fun oldAndRepeatedReportsDoNotCount() {
    val r = listOf(
      Report("a", now - Rules.DAY), Report("a", now - 2 * Rules.DAY),
      Report("b", now - 90 * Rules.DAY), Report("c", now - 91 * Rules.DAY),
    )
    assertEquals(2, Rules.recentReporters(r, now))
  }

  // The danger moment

  private fun money(call: Verdict? = null, risky: Long? = null, red: Boolean = false) = Rules.money(Rules.Moment(call, risky, red), now)

  @Test fun quietWhenNothingIsWrong() = assertEquals(MoneyAction.NONE, money())
  @Test fun verifiedCallerIsQuiet() = assertEquals(MoneyAction.NONE, money(Verdict.GREEN, now))
  @Test fun strangerAloneGetsReminder() = assertEquals(MoneyAction.REMINDER, money(Verdict.GREY))
  @Test fun reportedCallerStops() {
    assertEquals(MoneyAction.STOP, money(Verdict.AMBER))
    assertEquals(MoneyAction.STOP, money(Verdict.RED))
  }
  @Test fun strangerPlusRecentRiskyAppStops() = assertEquals(MoneyAction.STOP, money(Verdict.GREY, now - 6 * 60_000))
  @Test fun strangerPlusOldRiskyAppIsReminder() = assertEquals(MoneyAction.REMINDER, money(Verdict.GREY, now - 25 * 60 * 60_000L))
  @Test fun riskyAppWithoutCallIsQuiet() = assertEquals(MoneyAction.NONE, money(null, now))
  @Test fun redAppStopsWithoutCall() = assertEquals(MoneyAction.STOP, money(red = true))

  // Following a call

  @Test fun answeredThenEnded() {
    val t = CallTracker(0)
    t.update(Mode.RINGING, 1_000)
    assertEquals(State.ACTIVE, t.update(Mode.IN_CALL, 6_000))
    assertEquals(State.ENDED, t.update(Mode.IDLE, 60_000))
  }
  @Test fun shortGapBetweenRingAndAnswerIsNotMissed() {
    val t = CallTracker(0)
    t.update(Mode.RINGING, 1_000)
    assertEquals(State.RINGING, t.update(Mode.IDLE, 1_700))
    assertEquals(State.ACTIVE, t.update(Mode.IN_CALL, 2_400))
  }
  @Test fun missedCall() {
    val t = CallTracker(0)
    t.update(Mode.RINGING, 1_000)
    t.update(Mode.IDLE, 2_000)
    assertEquals(State.MISSED, t.update(Mode.IDLE, 5_000))
  }
  @Test fun silentPhoneStillSeesAnswer() {
    val t = CallTracker(0)
    t.update(Mode.IDLE, 20_000)
    assertEquals(State.ACTIVE, t.update(Mode.IN_CALL, 21_000))
  }
}

class ChecksTest {
  private val list = SiteIndex.of(listOf("evil-login.com", "bad.pages.dev", "sites.google.com", "airtel.mw", "www.only-www.com"))
  private fun link(url: String) = LinkCheck.check(url, ThreatData.brands, list::contains)
  private fun verdict(url: String) = link(url).let { Rules.decide(it.signs, it.onThreatList, it.verified) }
  private fun keys(url: String) = link(url).signs.map { it.key }

  @Test fun officialSitesAreGreen() {
    for (u in listOf("https://www.airtel.mw/", "https://tnm.co.mw/x", "https://www.natbank.co.mw/retail", "HTTPS://NBS.MW")) assertEquals(u, Verdict.GREEN, verdict(u))
  }
  @Test fun ordinarySitesAreGrey() {
    for (u in listOf("https://www.nyasatimes.com/news?id=1", "https://en.wikipedia.org/wiki/Malawi", "https://fairtelecom.org", "https://tnmusic.com")) assertEquals(u, Verdict.GREY, verdict(u))
  }
  @Test fun copiesAreAmber() {
    for (u in listOf("https://airtel-money.win/login", "https://airtel.mw.verify-account.com", "http://a1rtel-malawi.top", "https://my-mpamba.xyz", "https://airtelmoneymw.com", "https://myairtel.top", ThreatData.TEST_LINK)) {
      assertEquals(u, Verdict.AMBER, verdict(u)); assertTrue(u, "link_copies" in keys(u))
    }
  }
  @Test fun listedSitesAreRed() {
    for (u in listOf("https://evil-login.com/a", "https://www.evil-login.com", "https://pay.evil-login.com", "https://bad.pages.dev", "https://www.only-www.com")) {
      assertEquals(u, Verdict.RED, verdict(u))
    }
  }
  @Test fun listMistakesDoNotBlockSharedOrOfficialSites() {
    for (u in listOf("https://sites.google.com/view/school", "https://good.pages.dev", "https://notevil-login.com")) assertEquals(u, Verdict.GREY, verdict(u))
    assertEquals(Verdict.GREEN, verdict("https://www.airtel.mw"))
  }
  @Test fun loginNameTrickDoesNotLookOfficial() {
    val u = "https://airtel.mw@evil.example/pin"
    assertEquals("evil.example", LinkCheck.host(u)); assertEquals(Verdict.AMBER, verdict(u))
  }
  @Test fun addressTricksNeverLookOfficial() {
    for (u in listOf("https://evil.example\\@airtel.mw/", "https://evil.example\\.airtel.mw", "https:\\\\evil.example/airtel.mw",
      "https://evil.example%2f.airtel.mw", "https://evil.example?.airtel.mw", "https://evil.example#@airtel.mw", "https:evil.example/airtel.mw")) {
      assertFalse(u, link(u).verified)
    }
    assertEquals("evil.example", LinkCheck.host("https://evil.example\\@airtel.mw/"))
    assertEquals("evil.example", LinkCheck.host("https://ev\til.example/"))
  }
  @Test fun directAppDownloadAndBareNumber() {
    assertTrue("link_apk" in keys("https://files.example/Support.APK?x=1")); assertTrue("link_ip" in keys("http://102.70.1.9/a"))
  }
  @Test fun brokenLinkDoesNotCrash() { for (u in listOf("https://", "https://%%%", "http://[::1]/", "https://a b c")) link(u) }

  private fun msg(s: String) = MessageCheck.signs(s).map { it.key }

  @Test fun scamMessages() {
    assertTrue("msg_secret" in msg("Please send your PIN to complete the process"))
    assertTrue("msg_reversal" in msg("I sent K50,000 to you by mistake, please send it back"))
    assertTrue("msg_prize" in msg("Congratulations! You have won K1,000,000"))
    assertTrue("msg_job" in msg("The job is yours. Pay the registration fee today"))
    assertTrue("msg_secret" in msg("Tumizani PIN yanu tsopano"))
  }
  @Test fun normalMessagesStayQuiet() {
    for (s in listOf("Never share your PIN with anyone.", "Do not give anyone your PIN or password", "Musatumize PIN yanu kwa aliyense", "Can you send me money for lunch?", "See you at 5", "Your balance is K2,300")) assertEquals(s, emptyList<String>(), msg(s))
  }
  @Test fun findsLinksAndNumbers() {
    assertEquals(listOf("https://bit.ly/abc", "https://airtel-win.com"), LinkCheck.findUrls("Go to https://bit.ly/abc. or airtel-win.com!"))
    assertEquals(listOf("+265991234567"), MessageCheck.numbers("Call 0991 234 567 or +265 991 234 567"))
  }
  @Test fun numbersNormalise() {
    for (s in listOf("0991234567", "+265 991 234 567", "265991234567", "00265991234567")) assertEquals("+265991234567", Numbers.normalise(s))
    assertEquals("", Numbers.normalise("private"))
  }

  private fun app(label: String, store: Boolean, screen: Boolean = false, pkg: String = "x.y", system: Boolean = false) =
    AppFacts(pkg, label, store, system, screen, false, false, true, false, false)
  private fun appVerdict(a: AppFacts) = Rules.decide(AppCheck.signs(a, ThreatData.brands, ThreatData.moneyApps))

  @Test fun apps() {
    assertEquals(Verdict.AMBER, appVerdict(app("Money Support", store = false, screen = true)))
    assertEquals(Verdict.GREY, appVerdict(app("Password Keeper", store = true, screen = true)))
    assertEquals(Verdict.GREY, appVerdict(app("Football Game", store = false)))
    assertEquals(Verdict.GREY, appVerdict(app("Fair Telecom", store = false)))
    assertEquals(Verdict.AMBER, appVerdict(app("Airtel Money Support", store = false)))
    assertEquals(Verdict.GREY, appVerdict(app("My Airtel", store = false, pkg = "com.airtel.africa.selfcare")))
    assertEquals(Verdict.GREY, appVerdict(app("Phone maker tool", store = false, screen = true, system = true)))
  }
  @Test fun everySignHasASentenceInBothLanguages() {
    for (k in Texts.keys) for (l in listOf("en", "ny")) assertTrue(k, Texts.get(l, k, "x").isNotBlank())
  }
}
