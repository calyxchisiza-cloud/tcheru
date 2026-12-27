package mw.tcheru.guards

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import expo.modules.kotlin.exception.Exceptions
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

/** The bridge between the screens written in React Native and the guards written in Kotlin. */
class TcheruGuardsModule : Module() {
  private val context: Context get() = appContext.reactContext ?: throw Exceptions.ReactContextLost()
  private val store get() = Store.get(context)

  private fun guard(id: String) = Guard.entries.first { it.id == id }

  private fun appMap(r: Phone.AppReport) = mapOf(
    "pkg" to r.facts.pkg,
    "name" to r.facts.label,
    "verdict" to r.verdict.name.lowercase(),
    "fromStore" to r.facts.fromStore,
    "installedAt" to r.installedAt.toDouble(),
    "icon" to Phone.iconFile(context, r.facts.pkg, r.installedAt),
    "isMoneyApp" to (r.facts.pkg in store.moneyApps),
    "reasons" to (if (r.listed) listOf(mapOf("text" to store.text("app_listed"), "strong" to true)) else emptyList()) +
      r.signs.sortedByDescending { it.strong }.map { mapOf("text" to store.text(it), "strong" to it.strong) },
  )

  private fun open(intent: Intent) {
    val activity = appContext.currentActivity
    if (activity != null) activity.startActivity(intent)
    else context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  private fun askRole(role: String) {
    val roles = context.getSystemService(RoleManager::class.java)
    val activity = appContext.currentActivity ?: throw Exceptions.MissingActivity()
    // Android needs to know who is asking, so this must be started "for result". The screen re-reads the state on return.
    @Suppress("DEPRECATION")
    activity.startActivityForResult(roles.createRequestRoleIntent(role), 7301)
  }

  private fun own(action: String) = Intent(action, Uri.parse("package:${context.packageName}"))

  override fun definition() = ModuleDefinition {
    Name("TcheruGuards")

    Function("getState") {
      mapOf(
        "language" to store.language,
        "setupDone" to store.setupDone,
        "contactName" to store.contactName,
        "contactNumber" to store.contactNumber,
        "guards" to Guard.entries.map {
          mapOf("id" to it.id, "enabled" to store.enabled(it), "ready" to Phone.ready(context, it))
        },
        "access" to mapOf(
          "notifications" to Phone.canNotify(context),
          "links" to Phone.hasRole(context, RoleManager.ROLE_BROWSER),
          "callerId" to Phone.hasRole(context, RoleManager.ROLE_CALL_SCREENING),
          "hangUp" to Phone.canHangUp(context),
          "usage" to Phone.hasUsageAccess(context),
          "overlay" to Phone.canDrawOver(context),
          "background" to Phone.canKeepRunning(context),
        ),
        "test" to mapOf(
          "call" to (Live.call?.takeIf { it.test }?.verdict?.name?.lowercase()),
          "risky" to Live.testRisky,
        ),
      )
    }

    Function("setLanguage") { lang: String ->
      store.language = if (lang == "ny") "ny" else "en"
      Notices.channels(context)
      if (store.setupDone) GuardService.wake(context)
    }

    Function("setContact") { name: String, number: String ->
      store.contactName = name.trim()
      store.contactNumber = number.trim()
    }

    Function("setGuard") { id: String, on: Boolean ->
      store.setEnabled(guard(id), on)
      if (store.setupDone) GuardService.wake(context)
    }

    Function("startProtection") {
      store.setupDone = true
      if (store.lastScan == 0L) store.lastScan = System.currentTimeMillis()
      GuardService.wake(context)
      kotlin.concurrent.thread { SiteList.update(context, now = true) }
    }

    Function("getSiteList") {
      mapOf("count" to SiteList.index(context).size, "updatedAt" to SiteList.updatedAt(context).toDouble())
    }

    AsyncFunction("updateSiteList") { SiteList.update(context, now = true) }

    Function("checkText") { text: String ->
      open(Intent(context, ShareActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))
    }

    Function("refresh") { if (store.setupDone) GuardService.wake(context) }

    Function("requestAccess") { kind: String ->
      when (kind) {
        "links" -> { Phone.rememberBrowser(context); askRole(RoleManager.ROLE_BROWSER) }
        "callerId" -> askRole(RoleManager.ROLE_CALL_SCREENING)
        // Android 11 and newer open the full list here, whatever package we name.
        "overlay" -> open(own(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        "usage" -> try { open(own(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
          catch (_: Exception) { open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        "background" -> try { open(own(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)) }
          catch (_: Exception) { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        "notifications" -> open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        else -> open(own(Settings.ACTION_APPLICATION_DETAILS_SETTINGS))
      }
    }

    AsyncFunction("listApps") { Phone.apps(context).sortedWith(compareByDescending<Phone.AppReport> { it.verdict.ordinal.let { v -> if (v < 2) 1 else v } }.thenBy { it.facts.label.lowercase() }).map(::appMap) }

    AsyncFunction("getApp") { pkg: String -> Phone.app(context, pkg)?.let(::appMap) }

    Function("setMoneyApp") { pkg: String, on: Boolean ->
      store.extraMoneyApps = if (on) store.extraMoneyApps + pkg else store.extraMoneyApps - pkg
    }

    Function("isBuiltInMoneyApp") { pkg: String -> pkg in ThreatData.moneyApps }

    Function("uninstall") { pkg: String -> open(Phone.uninstallIntent(pkg)) }

    Function("dial") { number: String -> open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }

    AsyncFunction("getHistory") {
      store.events().map {
        mapOf("id" to it.id.toDouble(), "at" to it.at.toDouble(), "guard" to it.guard, "verdict" to it.verdict, "subject" to it.subject, "detail" to it.detail)
      }
    }

    AsyncFunction("addReport") { type: String, value: String, kind: String -> store.addReport(type, value, kind) }

    AsyncFunction("deleteEverything") {
      context.stopService(Intent(context, GuardService::class.java))
      store.wipe()
    }

    // Safe tests

    Function("testLink") {
      open(Intent(context, LinkActivity::class.java).setAction(Intent.ACTION_VIEW).setData(Uri.parse(ThreatData.TEST_LINK)))
    }

    Function("setTest") { call: String?, risky: Boolean ->
      if (Live.call?.test == false) return@Function false
      Live.reset()
      if (call != null) {
        Live.call = Live.Call("+265000000000", Verdict.valueOf(call.uppercase()), System.currentTimeMillis(), test = true, tracker = null)
        Live.callActive = true
      }
      Live.testRisky = risky
      GuardService.wake(context)
      true
    }
  }
}
