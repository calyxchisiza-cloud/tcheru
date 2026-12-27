package mw.tcheru.guards

/** Pure checks on links, messages and app facts. No Android imports. */

data class Brand(val name: String, val words: List<String>, val domains: List<String>) {
  /**
   * [parts] are the separate words of a name. Short brand words must stand alone or come first,
   * because "airtel" also sits inside "fairtelecom".
   */
  fun namedIn(parts: List<String>, joined: List<String>) = words.any { w ->
    w in parts || joined.any { it.startsWith("my$w") || (w.length >= 6 && it.startsWith(w)) || (w.length >= 8 && w in it) }
  }
}

data class LinkFacts(
  val url: String,
  val host: String,
  val signs: List<Sign>,
  val onThreatList: Boolean,
  val verified: Boolean,
)

object LinkCheck {
  private val urlInText = Regex("""(?i)\b((?:https?://|www\.)[^\s<>"']+|[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|net|org|info|xyz|top|online|site|shop|club|app|link|live|mw|co|ly|me)(?:/[^\s<>"']*)?)""")
  private val shorteners = setOf(
    "bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "cutt.ly", "rb.gy", "ow.ly", "shorturl.at", "t.ly", "rebrand.ly", "s.id",
  )
  private val ipv4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

  fun findUrls(text: String): List<String> =
    urlInText.findAll(text).map { it.value.trimEnd('.', ',', ')', '!', '?', ';', ':') }
      .map { if (it.startsWith("http", ignoreCase = true)) it else "https://$it" }.distinct().toList()

  /** Read the address the way browsers do: "\\" means "/", and line breaks and tabs are dropped. */
  private fun clean(url: String) = url.trim().replace(Regex("[\\t\\r\\n]"), "").replace('\\', '/')

  /** The part between "https://" and the first "/". It can hold a login name before the website. */
  private fun authority(url: String) =
    Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://([^/?#]*)""").find(clean(url))?.groupValues?.get(1).orEmpty()

  fun host(url: String): String? {
    val host = authority(url).substringAfterLast('@').substringBefore(':').lowercase().trimEnd('.')
    // A real website name never has these. Browsers decode them, so we cannot be sure where they lead.
    return host.takeIf { it.isNotEmpty() && it.none { c -> c == '%' || c == ' ' || c == '[' } }
  }

  fun isShortener(host: String) = under(host, shorteners)

  /** True when [host] is one of [domains] or a subdomain of one. */
  fun under(host: String, domains: Collection<String>) = domains.any { host == it || host.endsWith(".$it") }

  fun check(url: String, brands: List<Brand>, listed: (String) -> Boolean): LinkFacts {
    val host = host(url) ?: return LinkFacts(url, "", listOf(Sign(Guard.LINK, "link_unreadable", true)), false, false)
    val brandOwner = brands.firstOrNull { under(host, it.domains) }
    val signs = mutableListOf<Sign>()

    if (brandOwner == null) {
      copiedBrand(host, brands)?.let { signs += Sign(Guard.LINK, "link_copies", true, it.name) }
    }
    if ('@' in authority(url)) signs += Sign(Guard.LINK, "link_disguised", true)
    if (ipv4.matches(host)) signs += Sign(Guard.LINK, "link_ip", true)
    if (host.split('.').any { it.startsWith("xn--") } || host.any { it.code > 127 }) {
      signs += Sign(Guard.LINK, "link_letters", true)
    }
    val path = clean(url).substringAfter("://", "").substringAfter('/', "").substringBefore('?').substringBefore('#')
    if (path.endsWith(".apk", ignoreCase = true)) signs += Sign(Guard.LINK, "link_apk", true)
    if (isShortener(host)) signs += Sign(Guard.LINK, "link_short", false)
    if (url.startsWith("http://", ignoreCase = true)) signs += Sign(Guard.LINK, "link_http", false)

    return LinkFacts(url, host, signs, brandOwner == null && listed(host), brandOwner != null)
  }

  private fun copiedBrand(host: String, brands: List<Brand>): Brand? {
    val parts = host.split('.', '-').map(::unswap)
    val joined = host.split('.').map { unswap(it.replace("-", "")) }
    return brands.firstOrNull { it.namedIn(parts, joined) }
  }

  /** Undo common look-alike swaps such as a1rtel or mpamb4. */
  private fun unswap(s: String): String {
    if (s.none { it.isLetter() }) return s
    return s.replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's')
  }
}

object MessageCheck {
  private val phone = Regex("""(?<![\d+])(?:\+?265[\s-]?|0)(?:\d[\s-]?){8}\d(?!\d)""")

  // Whole phrases rather than single words, so ordinary messages about money stay quiet.
  private val asksSecret = Regex(
    """(?i)\b(send|share|give|tell|confirm|enter|reply|provide|tumizani|tipatseni|ndipatseni|nditumizireni|tiuzeni)\b[^.!?\n]{0,40}\b(pin|otp|password|passcode|code|khodi|nambala yachinsinsi)\b""",
  )
  private val warnsSecret = Regex("""(?i)\b(never|do not|don['’]?t|musa\w*|osa\w*)\b[^.!?\n]{0,30}\b(send|share|give|tell|enter|tumiz\w*|uz\w*|patsa\w*)\b""")
  private val reversal = Regex(
    """(?i)(sent|transferred|deposited|tumiz\w*)[^.!?\n]{0,40}(by mistake|by accident|in error|wrong number|mwangozi|molakwika)|(send|return|refund|bwezani|bwezerani)[^.!?\n]{0,25}(it back|money back|back the money|ndalama)""",
  )
  private val prize = Regex("""(?i)\b(you (have |['’]ve )?won|winner|congratulations|mwapambana|mwawina)\b""")
  private val jobFee = Regex("""(?i)\b(job|recruit\w*|vacancy|ntchito)\b[^!?\n]{0,120}\b(registration|processing|medical|application) fee\b""")

  fun signs(text: String): List<Sign> = buildList {
    val asks = asksSecret.findAll(text).any { m ->
      // Skip advice such as "never share your PIN", which banks really do send.
      val before = text.substring(maxOf(0, m.range.first - 30), m.range.last + 1)
      !warnsSecret.containsMatchIn(before)
    }
    if (asks) add(Sign(Guard.SHARE, "msg_secret", true))
    if (reversal.containsMatchIn(text)) add(Sign(Guard.SHARE, "msg_reversal", true))
    if (jobFee.containsMatchIn(text)) add(Sign(Guard.SHARE, "msg_job", true))
    if (prize.containsMatchIn(text)) add(Sign(Guard.SHARE, "msg_prize", true))
  }

  fun numbers(text: String): List<String> = phone.findAll(text).map { Numbers.normalise(it.value) }.distinct().toList()
}

object Numbers {
  /** Malawian numbers become +265XXXXXXXXX. Other numbers keep their digits. */
  fun normalise(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
      digits.isEmpty() -> ""
      digits.startsWith("00") -> "+" + digits.drop(2)
      raw.trim().startsWith("+") -> "+$digits"
      digits.length == 10 && digits.startsWith("0") -> "+265" + digits.drop(1)
      digits.length == 12 && digits.startsWith("265") -> "+$digits"
      else -> digits
    }
  }
}

data class AppFacts(
  val pkg: String,
  val label: String,
  val fromStore: Boolean,
  val system: Boolean,
  val readsScreen: Boolean,
  val readsNotifications: Boolean,
  val readsSms: Boolean,
  val drawsOver: Boolean,
  val installsApps: Boolean,
  val controlsDevice: Boolean,
)

object AppCheck {
  /**
   * Being able to do something is not a warning sign for an app from a store: password managers
   * and screen readers need the same access. It becomes strong only for apps from elsewhere.
   */
  fun signs(a: AppFacts, brands: List<Brand>, officialApps: Set<String>): List<Sign> {
    if (a.system) return emptyList()
    val outside = !a.fromStore
    return buildList {
      if (outside) {
        copies(a, brands, officialApps)?.let { add(Sign(Guard.APP, "app_copies", true, it.name)) }
        add(Sign(Guard.APP, "app_outside", false))
      }
      if (a.readsScreen) add(Sign(Guard.APP, "app_screen", outside))
      if (a.readsNotifications) add(Sign(Guard.APP, "app_notifications", outside))
      if (a.readsSms) add(Sign(Guard.APP, "app_sms", outside))
      if (a.controlsDevice) add(Sign(Guard.APP, "app_admin", outside))
      if (a.drawsOver) add(Sign(Guard.APP, "app_over", false))
      if (a.installsApps) add(Sign(Guard.APP, "app_installs", false))
    }
  }

  private fun copies(a: AppFacts, brands: List<Brand>, official: Set<String>): Brand? {
    if (a.pkg in official) return null
    val words = a.label.lowercase().split(Regex("""[^\p{L}\p{N}]+"""))
    return brands.firstOrNull { it.namedIn(words, listOf(words.joinToString(""))) }
  }
}
