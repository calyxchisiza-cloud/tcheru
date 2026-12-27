package mw.tcheru.guards

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** A card at the bottom of the screen, over whatever the person was doing. */
abstract class CardActivity : Activity() {
  protected lateinit var ui: Ui
  protected lateinit var store: Store
  private lateinit var card: LinearLayout
  private var voice: Voice? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    ui = Ui(this)
    store = Store.get(this)
    card = ui.column()
    val scroll = ScrollView(this).apply {
      background = ui.shape(Color.WHITE, 28)
      clipToOutline = true
      addView(card)
    }
    val root = FrameLayout(this).apply {
      setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12))
      addView(scroll, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
      setOnApplyWindowInsetsListener { v, insets ->
        @Suppress("DEPRECATION")
        v.setPadding(ui.dp(12), ui.dp(12) + insets.systemWindowInsetTop, ui.dp(12), ui.dp(12) + insets.systemWindowInsetBottom)
        insets
      }
    }
    setContentView(root)
  }

  override fun onDestroy() {
    voice?.close()
    super.onDestroy()
  }

  protected fun fill(build: LinearLayout.() -> Unit) {
    card.removeAllViews()
    card.build()
  }

  /** The parts of a card under its coloured top. */
  protected fun LinearLayout.body(build: LinearLayout.() -> Unit) = addView(ui.column(20).apply(build))

  protected data class Why(val key: String, val line: String)

  protected fun reasons(onList: Boolean, signs: List<Sign>): List<Why> =
    ((if (onList) listOf(Why("link_listed", store.text("link_listed"))) else emptyList()) +
      signs.sortedByDescending { it.strong }.map { Why(it.key, store.text(it)) }).distinctBy { it.line }

  protected fun LinearLayout.readAloud(words: List<String>) {
    val button = ui.secondary(store.text("read_aloud"), R.drawable.tc_volume_2, top = 10) { voice?.say(words.joinToString(". ")) }
    button.visibility = android.view.View.GONE
    addView(button)
    voice?.close()
    voice = Voice(this@CardActivity, store.language) { button.visibility = android.view.View.VISIBLE }
  }
}

/** Link guard. Safe and unknown links go straight to the person's own browser. */
class LinkActivity : CardActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handle(intent)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handle(intent)
  }

  private fun handle(intent: Intent) {
    val url = intent.dataString ?: return finish()
    val isTest = url == ThreatData.TEST_LINK
    if (!store.enabled(Guard.LINK) && !isTest) return open(url)
    val facts = check(url)
    if (!LinkCheck.isShortener(facts.host)) return decide(url, facts)

    fill { addView(ui.banner(Ui.tone(Verdict.GREY), store.text("checking"), facts.host)) }
    thread {
      val end = Shortener.follow(url)
      runOnUiThread {
        if (isFinishing || isDestroyed) return@runOnUiThread
        // Open the address we checked, not the short one, which could change.
        if (end == null) decide(url, facts) else decide(end, check(end))
      }
    }
  }

  private fun check(url: String) = LinkCheck.check(url, ThreatData.brands, SiteList.index(this)::contains)

  private fun decide(url: String, f: LinkFacts) {
    val signs = f.signs + listOfNotNull(
      Live.callSign(),
      Sign(Guard.LINK, "link_listed", true).takeIf { store.reportedSite(f.host) },
    )
    val verdict = Rules.decide(signs, f.onThreatList, f.verified)
    val why = reasons(f.onThreatList, signs)
    if (url != ThreatData.TEST_LINK) store.log(Guard.LINK, verdict, f.host, why.joinToString("\n") { it.line })

    if (verdict == Verdict.GREEN) return open(url)
    if (verdict == Verdict.GREY) {
      Toast.makeText(this, store.text("never_share"), Toast.LENGTH_SHORT).show()
      return open(url)
    }
    val title = store.text(if (verdict == Verdict.RED) "link_red" else "link_amber")
    val tone = Ui.tone(verdict)
    fill {
      addView(ui.banner(tone, title, f.host))
      body {
        why.forEachIndexed { i, w -> addView(ui.reason(Ui.iconFor(w.key), w.line, tone, top = if (i == 0) 0 else 12)) }
        addView(ui.heading(store.text("never_share"), 17f, top = 18))
        addView(ui.primary(store.text("go_back"), top = 18) { finish() })
        // The test address does not exist, so there is nothing to open.
        if (url != ThreatData.TEST_LINK) addView(ui.secondary(store.text("open_anyway"), top = 10) { open(url) })
        readAloud(listOf(title) + why.map { it.line } + store.text("never_share"))
      }
    }
  }

  private fun open(url: String) {
    if (!Phone.openInBrowser(this, url)) Toast.makeText(this, store.text("no_browser"), Toast.LENGTH_LONG).show()
    finish()
  }
}

/** Finds where a shortened link ends without loading the page. */
object Shortener {
  fun follow(start: String): String? {
    var url = start.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
    try {
      repeat(5) {
        val host = LinkCheck.host(url) ?: return null
        // Only ever contact the shortener itself, never the site it points to.
        if (!LinkCheck.isShortener(host)) return url
        val c = URL(url).openConnection() as HttpURLConnection
        try {
          c.instanceFollowRedirects = false
          c.requestMethod = "HEAD"
          c.connectTimeout = 3_000
          c.readTimeout = 3_000
          val next = c.getHeaderField("Location") ?: return null
          url = URL(URL(url), next).toString()
        } finally { c.disconnect() }
      }
    } catch (_: Exception) {}
    return null
  }
}

/** Share check. Everything happens on the phone, and the shared text is not kept. */
class ShareActivity : CardActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    check(intent)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    check(intent)
  }

  private fun check(intent: Intent) {
    val text = (intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT))
      ?.toString()?.trim()?.take(20_000).orEmpty()
    if (text.isEmpty()) {
      fill {
        body {
          addView(ui.heading(store.text("share_empty"), 20f))
          addView(ui.primary(store.text("close"), top = 20) { finish() })
        }
      }
      return
    }
    val links = LinkCheck.findUrls(text).map { LinkCheck.check(it, ThreatData.brands, SiteList.index(this)::contains) }
    val numbers = MessageCheck.numbers(text).map(store::number)
    val badNumbers = numbers.filter { it.verdict >= Verdict.AMBER }
    val listed = links.any { it.onThreatList } || numbers.any { it.verdict == Verdict.RED }
    val signs = MessageCheck.signs(text) + links.flatMap { it.signs } +
      badNumbers.map { Sign(Guard.CALL, "share_number", true, it.number) } +
      links.filter { store.reportedSite(it.host) }.map { Sign(Guard.LINK, "link_listed", true) }
    // A message can quote a real website, so green needs the shared text to be nothing but that link.
    val onlyOfficialLink = links.size == 1 && links[0].verified && !text.contains(Regex("""\s"""))
    val verdict = Rules.decide(signs, listed, onlyOfficialLink)

    val title = store.text("share_${verdict.name.lowercase()}")
    val why = reasons(links.any { it.onThreatList }, signs)
    val next = when (verdict) {
      Verdict.RED, Verdict.AMBER -> store.text("share_next")
      Verdict.GREY -> store.text("share_grey_sub") + " " + store.text("never_share")
      Verdict.GREEN -> store.text("never_share")
    }
    store.log(Guard.SHARE, verdict, title, why.joinToString("\n") { it.line })
    val tone = Ui.tone(verdict)
    fill {
      addView(ui.banner(tone, title, null))
      body {
        why.forEachIndexed { i, w -> addView(ui.reason(Ui.iconFor(w.key), w.line, tone, top = if (i == 0) 0 else 12)) }
        addView(ui.heading(next, 17f, top = if (why.isEmpty()) 0 else 18))
        addView(ui.primary(store.text("close"), top = 20) { finish() })
        readAloud(listOf(title) + why.map { it.line } + next)
      }
    }
  }
}
