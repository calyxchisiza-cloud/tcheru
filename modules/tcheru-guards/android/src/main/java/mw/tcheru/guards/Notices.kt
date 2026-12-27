package mw.tcheru.guards

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat

object Notices {
  const val STATUS_ID = 1
  private const val STOP_ID = 2
  private const val CALL_ID = 3
  private const val STATUS = "status"
  private const val ALERTS = "alerts"

  private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)

  fun channels(c: Context) {
    val s = Store.get(c)
    manager(c).createNotificationChannels(listOf(
      NotificationChannel(STATUS, s.text("chan_status"), NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
      NotificationChannel(ALERTS, s.text("chan_alerts"), NotificationManager.IMPORTANCE_HIGH),
    ))
  }

  private fun open(c: Context, path: String, code: Int) = PendingIntent.getActivity(
    c, code, Intent(Intent.ACTION_VIEW, Uri.parse("tcheru:///$path")).setPackage(c.packageName),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )

  fun status(c: Context, working: Boolean): Notification {
    val s = Store.get(c)
    return NotificationCompat.Builder(c, STATUS)
      .setSmallIcon(R.drawable.tcheru_notice).setColor(Ui.PLUM)
      .setContentTitle(s.text(if (working) "protected" else "off"))
      .setContentText(if (working) s.text("protected_sub") else null)
      .setOngoing(true).setSilent(true).setShowWhen(false)
      .setContentIntent(open(c, if (working) "" else "settings", 10))
      .build()
  }

  fun updateStatus(c: Context, working: Boolean) = manager(c).notify(STATUS_ID, status(c, working))

  private fun alert(c: Context, title: String, body: String) = NotificationCompat.Builder(c, ALERTS)
    .setSmallIcon(R.drawable.tcheru_notice).setColor(Ui.PLUM).setContentTitle(title).setContentText(body)
    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
    .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true)

  fun riskyApp(c: Context, r: Phone.AppReport) {
    val s = Store.get(c)
    val pkg = r.facts.pkg
    val remove = PendingIntent.getActivity(c, pkg.hashCode(), Phone.uninstallIntent(pkg), PendingIntent.FLAG_IMMUTABLE)
    val title = s.text(if (r.verdict == Verdict.RED) "risky_red" else "risky_title", r.facts.label)
    val why = if (r.listed) s.text("app_listed") else r.signs.first { it.strong }.let(s::text)
    manager(c).notify(pkg, 0, alert(c, title, why)
      .setContentIntent(open(c, "apps/$pkg", pkg.hashCode()))
      .addAction(0, s.text("remove_app"), remove).build())
  }

  fun clearApp(c: Context, pkg: String) = manager(c).cancel(pkg, 0)

  /** Used when Android refuses to open the Stop screen. */
  fun stop(c: Context, intent: Intent) {
    val s = Store.get(c)
    val tap = PendingIntent.getActivity(c, 20, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    manager(c).notify(STOP_ID, alert(c, "${s.text("stop")}: ${s.text("stop_sub")}", s.text("never_share"))
      .setCategory(NotificationCompat.CATEGORY_ALARM).setOnlyAlertOnce(true).setContentIntent(tap).build())
  }

  fun clearStop(c: Context) = manager(c).cancel(STOP_ID)

  /** Cards cannot show on a locked screen, so risky calls also get a notification. */
  fun riskyCall(c: Context, info: Store.NumberInfo) {
    val s = Store.get(c)
    manager(c).notify(CALL_ID, alert(c, s.text("call_${info.verdict.name.lowercase()}"), "${info.number}\n${s.text("never_share")}")
      .setCategory(NotificationCompat.CATEGORY_CALL).setTimeoutAfter(60_000).build())
  }
}
