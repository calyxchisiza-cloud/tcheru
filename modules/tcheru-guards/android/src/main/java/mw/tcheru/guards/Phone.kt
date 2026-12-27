package mw.tcheru.guards

import android.Manifest
import android.app.AppOpsManager
import android.app.role.RoleManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.app.NotificationManagerCompat

/** Questions we ask Android. */
object Phone {
  fun hasRole(c: Context, role: String) =
    c.getSystemService(RoleManager::class.java).run { isRoleAvailable(role) && isRoleHeld(role) }

  fun hasUsageAccess(c: Context): Boolean {
    val ops = c.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION")
    val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun canDrawOver(c: Context) = Settings.canDrawOverlays(c)
  fun canNotify(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled()
  fun canKeepRunning(c: Context) = c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName)
  fun canHangUp(c: Context) =
    c.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED

  fun ready(c: Context, g: Guard): Boolean = when (g) {
    Guard.LINK -> hasRole(c, RoleManager.ROLE_BROWSER)
    Guard.CALL -> hasRole(c, RoleManager.ROLE_CALL_SCREENING) && canDrawOver(c)
    Guard.MONEY -> hasUsageAccess(c) && canDrawOver(c)
    Guard.APP -> canNotify(c)
    Guard.SHARE -> true
  }

  fun allWorking(c: Context): Boolean {
    val store = Store.get(c)
    return Guard.entries.none { store.enabled(it) && !ready(c, it) }
  }

  fun callMode(c: Context): CallTracker.Mode = when (c.getSystemService(AudioManager::class.java).mode) {
    AudioManager.MODE_IN_CALL -> CallTracker.Mode.IN_CALL
    AudioManager.MODE_RINGTONE -> CallTracker.Mode.RINGING
    else -> CallTracker.Mode.IDLE
  }

  /** Returns false when the person has to hang up themselves. */
  @Suppress("DEPRECATION", "MissingPermission")
  fun hangUp(c: Context): Boolean {
    if (Live.call?.test == true) {
      Live.reset()
      return true
    }
    if (!canHangUp(c)) return false
    return try { c.getSystemService(TelecomManager::class.java).endCall() } catch (_: Exception) { false }
  }

  // Browsers

  private fun browsers(c: Context): List<String> {
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    val pm = c.packageManager
    return pm.queryIntentActivities(probe, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }
      .filter { it != c.packageName }.distinct()
  }

  /** Call before taking over links, so safe links can go back to the browser the person already uses. */
  fun rememberBrowser(c: Context) {
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)
    val current = c.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    if (current != null && current != c.packageName && current in browsers(c)) Store.get(c).browser = current
  }

  fun openInBrowser(c: Context, url: String): Boolean {
    val all = browsers(c)
    val pick = Store.get(c).browser?.takeIf { it in all } ?: "com.android.chrome".takeIf { it in all } ?: all.firstOrNull()
      ?: return false
    return try {
      c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        .setPackage(pick).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true
    } catch (_: Exception) { false }
  }

  // Apps

  private const val DETAILS = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS

  private fun installer(c: Context, pkg: String): String? = try {
    if (Build.VERSION.SDK_INT >= 30) c.packageManager.getInstallSourceInfo(pkg).installingPackageName
    else @Suppress("DEPRECATION") c.packageManager.getInstallerPackageName(pkg)
  } catch (_: Exception) { null }

  data class AppReport(val facts: AppFacts, val signs: List<Sign>, val verdict: Verdict, val installedAt: Long, val listed: Boolean)

  private fun report(c: Context, info: PackageInfo): AppReport? {
    val app = info.applicationInfo ?: return null
    val asks = info.requestedPermissions?.toSet() ?: emptySet()
    val services = info.services?.mapNotNull { it.permission }?.toSet() ?: emptySet()
    val facts = AppFacts(
      pkg = info.packageName,
      label = app.loadLabel(c.packageManager).toString(),
      fromStore = installer(c, info.packageName) in ThreatData.stores,
      system = app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0,
      readsScreen = Manifest.permission.BIND_ACCESSIBILITY_SERVICE in services,
      readsNotifications = Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE in services,
      readsSms = Manifest.permission.READ_SMS in asks || Manifest.permission.RECEIVE_SMS in asks,
      drawsOver = Manifest.permission.SYSTEM_ALERT_WINDOW in asks,
      installsApps = Manifest.permission.REQUEST_INSTALL_PACKAGES in asks,
      controlsDevice = info.receivers?.any { it.permission == Manifest.permission.BIND_DEVICE_ADMIN } == true,
    )
    val listed = facts.pkg in ThreatData.badApps
    val signs = AppCheck.signs(facts, ThreatData.brands, ThreatData.moneyApps)
    // A store or a phone maker is a source we can name, but only money apps we checked are verified.
    val verified = facts.fromStore && facts.pkg in ThreatData.moneyApps
    return AppReport(facts, signs, Rules.decide(signs, listed, verified), info.lastUpdateTime, listed)
  }

  fun app(c: Context, pkg: String): AppReport? = try {
    report(c, c.packageManager.getPackageInfo(pkg, DETAILS))
  } catch (_: Exception) { null }

  /** Apps the person added. Apps that came with the phone are left out. */
  fun apps(c: Context): List<AppReport> = c.packageManager.getInstalledPackages(0)
    .filter { it.packageName != c.packageName }
    .filter { (it.applicationInfo?.flags ?: 0) and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0 }
    // One at a time: asking for every app's details at once can exceed Android's message limit.
    .mapNotNull { app(c, it.packageName) }

  fun label(c: Context, pkg: String): String = try {
    c.packageManager.getApplicationInfo(pkg, 0).loadLabel(c.packageManager).toString()
  } catch (_: Exception) { pkg }

  /** The app's own icon as an image file React Native can show. */
  fun iconFile(c: Context, pkg: String, version: Long): String? = try {
    val dir = java.io.File(c.cacheDir, "app-icons").apply { mkdirs() }
    val file = java.io.File(dir, "$pkg-$version.png")
    if (!file.exists()) {
      val icon = c.packageManager.getApplicationIcon(pkg)
      val bitmap = android.graphics.Bitmap.createBitmap(144, 144, android.graphics.Bitmap.Config.ARGB_8888)
      icon.setBounds(0, 0, 144, 144)
      icon.draw(android.graphics.Canvas(bitmap))
      file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
      bitmap.recycle()
    }
    Uri.fromFile(file).toString()
  } catch (_: Exception) { null }

  fun uninstallIntent(pkg: String): Intent =
    Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  /** Knows which app is on screen. It never sees what is inside that app. */
  class FrontApp(private val c: Context) {
    private var readUntil = 0L
    var pkg: String? = null
      private set

    fun update(now: Long): String? {
      val usage = c.getSystemService(UsageStatsManager::class.java) ?: return null
      // Overlap a little, because Android can write events late.
      val from = maxOf(readUntil - 2_000, now - 2 * 60 * 60 * 1000L)
      val events = usage.queryEvents(from, now) ?: return pkg
      val e = UsageEvents.Event()
      var newest = lastSeen
      while (events.hasNextEvent()) {
        events.getNextEvent(e)
        if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED && e.timeStamp >= newest) {
          newest = e.timeStamp
          pkg = e.packageName
        }
      }
      lastSeen = newest
      readUntil = now
      return pkg
    }

    private var lastSeen = 0L
  }
}
