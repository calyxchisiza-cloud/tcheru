package mw.tcheru.guards

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Event(val id: Long, val at: Long, val guard: String, val verdict: String, val subject: String, val detail: String)

/** Everything here stays on this phone. Nothing in the app uploads it. */
class Store private constructor(context: Context) : SQLiteOpenHelper(context, "tcheru.db", null, 1) {
  private val prefs: SharedPreferences = context.getSharedPreferences("tcheru", Context.MODE_PRIVATE)

  override fun onCreate(db: SQLiteDatabase) {
    db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY, at INTEGER NOT NULL, guard TEXT NOT NULL, verdict TEXT NOT NULL, subject TEXT NOT NULL, detail TEXT NOT NULL)")
    db.execSQL("CREATE TABLE reports (id INTEGER PRIMARY KEY, at INTEGER NOT NULL, type TEXT NOT NULL, value TEXT NOT NULL, kind TEXT NOT NULL)")
  }

  override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

  var language: String
    get() = prefs.getString("lang", "en")!!
    set(v) = prefs.edit().putString("lang", v).apply()

  var setupDone: Boolean
    get() = prefs.getBoolean("setup", false)
    set(v) = prefs.edit().putBoolean("setup", v).apply()

  var browser: String?
    get() = prefs.getString("browser", null)
    set(v) = prefs.edit().putString("browser", v).apply()

  var contactName: String
    get() = prefs.getString("contactName", "")!!
    set(v) = prefs.edit().putString("contactName", v).apply()

  var contactNumber: String
    get() = prefs.getString("contactNumber", "")!!
    set(v) = prefs.edit().putString("contactNumber", v).apply()

  /** Link, call and money guards need a permission, so they stay off until the person sets them up. */
  fun enabled(g: Guard) = prefs.getBoolean("guard_${g.id}", g == Guard.APP || g == Guard.SHARE)
  fun setEnabled(g: Guard, on: Boolean) = prefs.edit().putBoolean("guard_${g.id}", on).apply()

  var extraMoneyApps: Set<String>
    get() = prefs.getStringSet("moneyApps", emptySet())!!.toSet()
    set(v) = prefs.edit().putStringSet("moneyApps", v).apply()

  val moneyApps get() = ThreatData.moneyApps + extraMoneyApps

  /** When the app list was last checked, so installs made while we were stopped are still caught. */
  var lastScan: Long
    get() = prefs.getLong("lastScan", 0)
    set(v) = prefs.edit().putLong("lastScan", v).apply()

  fun text(key: String, arg: String = "") = Texts.get(language, key, arg)
  fun text(s: Sign) = text(s.key, s.arg)

  fun log(guard: Guard, verdict: Verdict, subject: String, detail: String) {
    writableDatabase.insert("events", null, ContentValues().apply {
      put("at", System.currentTimeMillis()); put("guard", guard.id); put("verdict", verdict.name.lowercase())
      put("subject", subject); put("detail", detail)
    })
    writableDatabase.execSQL("DELETE FROM events WHERE id <= (SELECT MAX(id) FROM events) - 500")
  }

  fun events(): List<Event> = readableDatabase
    .rawQuery("SELECT id, at, guard, verdict, subject, detail FROM events ORDER BY id DESC", null).use { c ->
      buildList {
        while (c.moveToNext()) add(Event(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5)))
      }
    }

  fun addReport(type: String, value: String, kind: String) {
    val clean = when (type) {
      "number" -> Numbers.normalise(value)
      "link" -> LinkCheck.findUrls(value).firstOrNull()?.let(LinkCheck::host) ?: value.trim().lowercase()
      else -> value.trim()
    }
    writableDatabase.insert("reports", null, ContentValues().apply {
      put("at", System.currentTimeMillis()); put("type", type); put("value", clean); put("kind", kind)
    })
  }

  private fun reported(type: String, value: String): Boolean = readableDatabase.rawQuery(
    "SELECT 1 FROM reports WHERE type = ? AND value = ? AND at > ? LIMIT 1",
    arrayOf(type, value, (System.currentTimeMillis() - Rules.REPORT_WINDOW).toString()),
  ).use { it.moveToFirst() }

  fun reportedSite(host: String) = reported("link", host)

  data class NumberInfo(val number: String, val verdict: Verdict, val mine: Boolean)

  fun number(raw: String): NumberInfo {
    val n = Numbers.normalise(raw)
    val mine = n.isNotEmpty() && reported("number", n)
    return NumberInfo(n, Rules.number(if (mine) 1 else 0, mine, verified = false), mine)
  }

  fun wipe() {
    writableDatabase.delete("events", null, null)
    writableDatabase.delete("reports", null, null)
    prefs.edit().clear().commit()
    Live.reset()
  }

  companion object {
    @Volatile private var instance: Store? = null
    fun get(context: Context): Store = instance ?: synchronized(this) {
      instance ?: Store(context.applicationContext).also { instance = it }
    }
  }
}

/** What is happening right now. Kept in memory only. */
object Live {
  data class Call(val number: String, val verdict: Verdict, val startedAt: Long, val test: Boolean, val tracker: CallTracker?)
  data class RiskyApp(val pkg: String, val label: String, val verdict: Verdict, val installedAt: Long)

  @Volatile var call: Call? = null
  @Volatile var callActive = false
  @Volatile var risky: List<RiskyApp> = emptyList()
  @Volatile var testRisky = false
  @Volatile var stopVisible = false
  @Volatile var pausedUntil = 0L

  fun reset() {
    call = null; callActive = false; testRisky = false; pausedUntil = 0L
  }

  fun moment(now: Long): Rules.Moment = Rules.Moment(
    call = if (callActive) call?.verdict else null,
    riskyInstallAt = if (testRisky) now else risky.maxOfOrNull { it.installedAt },
    redAppPresent = risky.any { it.verdict == Verdict.RED },
  )

  /** The call as a sign for another guard to join with its own. */
  fun callSign(): Sign? = call?.takeIf { callActive && (it.verdict == Verdict.AMBER || it.verdict == Verdict.RED) }
    ?.let { Sign(Guard.CALL, "call_reported", true) }
}
