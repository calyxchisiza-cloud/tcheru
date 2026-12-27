package mw.tcheru.guards

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.LongBuffer
import java.nio.channels.FileChannel
import java.security.MessageDigest

/** Website names stored as sorted 64-bit hashes, so 400,000 of them take 3 MB and a lookup is instant. */
class SiteIndex(private val sorted: LongBuffer) {
  val size get() = sorted.limit()

  private fun has(name: String): Boolean {
    val want = hash(name)
    var lo = 0
    var hi = sorted.limit() - 1
    while (lo <= hi) {
      val mid = (lo + hi) ushr 1
      val v = sorted.get(mid)
      if (v == want) return true
      if (v < want) lo = mid + 1 else hi = mid - 1
    }
    return false
  }

  /** Listed itself, or part of a listed site. */
  fun contains(host: String): Boolean {
    var name = host.removePrefix("www.")
    if (host !in shared && has(host)) return true
    while (name.count { it == '.' } >= 1) {
      if (name !in shared && has(name)) return true
      name = name.substringAfter('.')
    }
    return false
  }

  companion object {
    /** Anyone can publish on these, so one bad page must not block the whole service. */
    private val shared = setOf(
      "google.com", "sites.google.com", "docs.google.com", "drive.google.com", "forms.gle", "github.io", "github.com",
      "pages.dev", "workers.dev", "web.app", "firebaseapp.com", "vercel.app", "netlify.app", "blogspot.com", "wordpress.com",
      "weebly.com", "wixsite.com", "000webhostapp.com", "weeblysite.com", "facebook.com", "whatsapp.com", "wa.me", "t.me",
      "youtube.com", "instagram.com", "microsoft.com", "sharepoint.com", "dropbox.com", "amazonaws.com", "windows.net",
      "co.mw", "com.mw", "org.mw", "ac.mw", "gov.mw", "net.mw", "co.za", "co.uk", "com.br", "co.tz", "co.zm",
    )

    fun hash(s: String): Long {
      var h = -0x340d631b7bdddcdbL
      for (b in s.toByteArray()) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }
      return h
    }

    fun of(names: Collection<String>) = SiteIndex(LongBuffer.wrap(names.map(::hash).toLongArray().apply { sort() }))
  }
}

/**
 * The Phishing.Database list of active scam websites (MIT License, github.com/Phishing-Database).
 * The whole list comes to the phone, so nobody learns which links the person taps.
 */
object SiteList {
  private const val LIST = "https://phish.co.za/latest/phishing-domains-ACTIVE.txt"
  // Published on a different server from the list, so both would have to be changed to fool us.
  private const val CHECK = "https://raw.githubusercontent.com/Phishing-Database/checksums/refs/heads/master/phishing-domains-ACTIVE.txt.md5"
  private const val FILE = "sites.bin"
  private const val SMALLEST = 50_000
  private val none = SiteIndex(LongBuffer.allocate(0))

  @Volatile private var loaded: SiteIndex? = null

  private fun prefs(c: Context) = c.getSharedPreferences("sites", Context.MODE_PRIVATE)
  fun updatedAt(c: Context) = prefs(c).getLong("at", 0)

  fun index(c: Context): SiteIndex = loaded ?: synchronized(this) {
    loaded ?: load(File(c.filesDir, FILE)).also { loaded = it }
  }

  private fun load(f: File): SiteIndex = try {
    if (!f.exists()) none else RandomAccessFile(f, "r").use {
      SiteIndex(it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).asLongBuffer())
    }
  } catch (_: Exception) { none }

  /** About 4 MB. On its own it waits for Wi-Fi and runs at most once a day; [now] is the person asking. */
  @Synchronized
  fun update(c: Context, now: Boolean): Boolean {
    val p = prefs(c)
    val time = System.currentTimeMillis()
    if (!now) {
      if (time - updatedAt(c) < Rules.DAY || time - p.getLong("tried", 0) < Rules.DAY / 6) return false
      val net = c.getSystemService(ConnectivityManager::class.java)
      if (net.activeNetwork == null || net.isActiveNetworkMetered) return false
    }
    p.edit().putLong("tried", time).apply()
    return try {
      val expected = open(CHECK).inputStream.bufferedReader().use { it.readText() }.trim().substringBefore(' ').lowercase()
      if (expected == p.getString("md5", null) && index(c).size > 0) {
        p.edit().putLong("at", time).apply()
        return true
      }
      val md5 = MessageDigest.getInstance("MD5")
      var hashes = LongArray(450_000)
      var n = 0
      val line = StringBuilder()
      fun endLine() {
        val name = line.toString().trim().lowercase()
        line.setLength(0)
        if (name.isEmpty() || name.startsWith("#")) return
        if (n == hashes.size) hashes = hashes.copyOf(n * 3 / 2)
        hashes[n++] = SiteIndex.hash(name)
      }
      open(LIST).inputStream.use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) {
          val read = input.read(buf)
          if (read < 0) break
          md5.update(buf, 0, read)
          for (i in 0 until read) { val ch = buf[i].toInt().toChar(); if (ch == '\n') endLine() else line.append(ch) }
        }
        endLine()
      }
      val got = md5.digest().joinToString("") { "%02x".format(it) }
      if (got != expected || n < SMALLEST) {
        Log.w("Tcheru", "Scam site list did not match its checksum; keeping the old one")
        return false
      }
      hashes.sort(0, n)
      val bytes = ByteBuffer.allocate(n * 8).apply { asLongBuffer().put(hashes, 0, n) }
      val temp = File(c.filesDir, "$FILE.new")
      temp.writeBytes(bytes.array())
      if (!temp.renameTo(File(c.filesDir, FILE))) return false
      loaded = null
      p.edit().putString("md5", got).putLong("at", time).apply()
      true
    } catch (e: Exception) {
      Log.w("Tcheru", "Could not update the scam site list", e)
      false
    }
  }

  private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 15_000
    readTimeout = 30_000
    if (responseCode != 200) throw java.io.IOException("HTTP $responseCode")
  }
}
