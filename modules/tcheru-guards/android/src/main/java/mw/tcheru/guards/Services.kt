package mw.tcheru.guards

import android.app.KeyguardManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

private const val TAG = "Tcheru"

/** Android wakes this for calls from numbers that are not in the person's contacts. */
class CallGuardService : CallScreeningService() {
  override fun onScreenCall(details: Call.Details) {
    // Answer first. Tcheru never blocks a call, and Android stops waiting after five seconds.
    respondToCall(details, CallResponse.Builder().build())
    if (details.callDirection != Call.Details.DIRECTION_INCOMING) return
    val store = Store.get(this)
    if (!store.enabled(Guard.CALL)) return

    val now = System.currentTimeMillis()
    val info = store.number(details.handle?.schemeSpecificPart ?: "")
    // A second caller must not replace the first while that call is still going on.
    if (Live.callActive) return
    Live.call = Live.Call(info.number, info.verdict, now, test = false, tracker = CallTracker(now))
    store.log(Guard.CALL, info.verdict, info.number.ifEmpty { store.text("call_hidden") }, store.text("call_${info.verdict.name.lowercase()}"))
    Overlay.callLabel(this, info)
    val risky = info.verdict == Verdict.AMBER || info.verdict == Verdict.RED
    if (risky && getSystemService(KeyguardManager::class.java).isKeyguardLocked) Notices.riskyCall(this, info)
    GuardService.wake(this)
  }
}

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (Store.get(context).setupDone) GuardService.wake(context)
  }
}

/**
 * Keeps the guards alive. It rests until an event arrives, and watches for money apps only while
 * a call from an unsaved number is active or a dangerous app is installed.
 */
class GuardService : Service() {
  private val thread = HandlerThread("tcheru-guards")
  private lateinit var work: Handler
  private lateinit var store: Store
  private lateinit var front: Phone.FrontApp
  private var lastStatus: Boolean? = null
  private var lastStatusCheck = 0L
  private var stopTriedAt = 0L
  private var remindedCall: Live.Call? = null

  private val tick = object : Runnable {
    override fun run() {
      try { step() } catch (e: Exception) { Log.w(TAG, "Check failed", e) }
      val next = when {
        Live.call != null -> 700L
        dangerousAppHere() && screenOn() -> 1_500L
        else -> 60_000L
      }
      work.postDelayed(this, next)
    }
  }

  private val packages = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      val pkg = intent.data?.schemeSpecificPart ?: return
      if (pkg == packageName) return
      work.post {
        if (intent.action == Intent.ACTION_PACKAGE_REMOVED) {
          if (!intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
            Live.risky = Live.risky.filter { it.pkg != pkg }
            Notices.clearApp(this@GuardService, pkg)
          }
        } else {
          Phone.app(this@GuardService, pkg)?.let(::newApp)
          store.lastScan = System.currentTimeMillis()
        }
      }
    }
  }

  private val screen = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = restartTick()
  }

  override fun onCreate() {
    super.onCreate()
    store = Store.get(this)
    front = Phone.FrontApp(this)
    Notices.channels(this)
    val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
    ServiceCompat.startForeground(this, Notices.STATUS_ID, Notices.status(this, Phone.allWorking(this)), type)

    thread.start()
    work = Handler(thread.looper)
    ContextCompat.registerReceiver(this, packages, IntentFilter().apply {
      addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REMOVED); addDataScheme("package")
    }, ContextCompat.RECEIVER_EXPORTED)
    ContextCompat.registerReceiver(this, screen, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_EXPORTED)
    work.post { scan() }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    lastStatusCheck = 0
    restartTick()
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    unregisterReceiver(packages)
    unregisterReceiver(screen)
    thread.quitSafely()
    super.onDestroy()
  }

  private fun restartTick() {
    work.removeCallbacks(tick)
    work.post(tick)
  }

  private fun screenOn() = getSystemService(PowerManager::class.java).isInteractive
  private fun dangerousAppHere() = Live.risky.any { it.verdict == Verdict.RED }

  /** Look at every app once, and warn about any that arrived while we were not running. */
  private fun scan() {
    val since = store.lastScan
    val apps = Phone.apps(this)
    Live.risky = apps.filter { it.verdict >= Verdict.AMBER }.map(::toRisky)
    if (since > 0) apps.filter { it.installedAt > since }.forEach(::newApp)
    store.lastScan = System.currentTimeMillis()
  }

  private fun toRisky(r: Phone.AppReport) = Live.RiskyApp(r.facts.pkg, r.facts.label, r.verdict, r.installedAt)

  private fun newApp(r: Phone.AppReport) {
    Live.risky = Live.risky.filter { it.pkg != r.facts.pkg }
    if (r.verdict < Verdict.AMBER || !store.enabled(Guard.APP)) return
    Live.risky = Live.risky + toRisky(r)
    val why = if (r.listed) store.text("app_listed") else r.signs.first { it.strong }.let(store::text)
    store.log(Guard.APP, r.verdict, r.facts.label, why)
    Notices.riskyApp(this, r)
    restartTick()
  }

  private fun step() {
    val now = System.currentTimeMillis()
    followCall(now)
    watchMoney(now)
    if (now - lastStatusCheck >= 60_000) {
      lastStatusCheck = now
      val working = Phone.allWorking(this)
      if (working != lastStatus) Notices.updateStatus(this, working)
      lastStatus = working
      // On its own thread, so a slow network never delays a warning.
      if (screenOn()) kotlin.concurrent.thread { SiteList.update(this, now = false) }
    }
  }

  private fun followCall(now: Long) {
    val call = Live.call ?: return
    if (call.test) {
      if (now - call.startedAt > 5 * 60_000) Live.reset()
      return
    }
    when (call.tracker!!.update(Phone.callMode(this), now)) {
      CallTracker.State.ACTIVE -> if (!Live.callActive) {
        Live.callActive = true
        Overlay.hide()
      }
      CallTracker.State.ENDED -> {
        Live.reset()
        Overlay.hide()
        if (call.number.isNotEmpty() && call.verdict != Verdict.GREEN) Overlay.afterCall(this, call.number)
      }
      CallTracker.State.MISSED -> { Live.reset(); Overlay.hide() }
      else -> Unit
    }
  }

  private fun watchMoney(now: Long) {
    if (!store.enabled(Guard.MONEY) || !Phone.hasUsageAccess(this)) return
    val moment = Live.moment(now)
    val action = Rules.money(moment, now)
    if (action == Rules.MoneyAction.NONE) return
    val pkg = front.update(now) ?: return
    if (pkg !in store.moneyApps) { stopTriedAt = 0; return }

    if (action == Rules.MoneyAction.REMINDER) {
      if (remindedCall !== Live.call) {
        remindedCall = Live.call
        Overlay.reminder(this)
      }
      return
    }
    if (Live.stopVisible || now < Live.pausedUntil) return
    val screen = StopActivity.intent(this, pkg)
    when {
      stopTriedAt == 0L -> {
        stopTriedAt = now
        val test = Live.call?.test == true || Live.testRisky
        if (!test) store.log(Guard.MONEY, Verdict.RED, Phone.label(this, pkg), StopActivity.clues(this, pkg).joinToString("\n") { it.second })
        startActivity(screen)
      }
      // Android did not open it, so use the loudest thing left.
      now - stopTriedAt > 2_500 -> { stopTriedAt = now; Notices.stop(this, screen); startActivity(screen) }
    }
  }

  companion object {
    fun wake(c: Context) {
      try { ContextCompat.startForegroundService(c, Intent(c, GuardService::class.java)) }
      catch (e: Exception) { Log.w(TAG, "Android refused to start the guards", e) }
    }
  }
}
