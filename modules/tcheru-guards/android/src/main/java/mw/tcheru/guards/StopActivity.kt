package mw.tcheru.guards

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.WindowManager
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * The Stop screen. A real screen rather than an overlay, because money apps are allowed to hide overlays.
 * The only way through to the money app is to wait 60 seconds.
 */
class StopActivity : Activity() {
  private var timer: CountDownTimer? = null
  private var voice: Voice? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    val ui = Ui(this)
    val store = Store.get(this)
    val pkg = intent.getStringExtra(PKG).orEmpty()
    val why = clues(this, pkg)
    val onCall = Live.callActive
    val badApp = Live.risky.firstOrNull { it.verdict == Verdict.RED }
      ?: Live.risky.filter { System.currentTimeMillis() - it.installedAt <= Rules.RISKY_INSTALL_WINDOW }.maxByOrNull { it.installedAt }

    val white = Color.WHITE
    fun quiet(label: String, icon: Int?, action: () -> Unit) = ui.button(label, 0x26FFFFFF, white, icon, 0x80FFFFFF.toInt(), 10, action)

    val body = ui.column(24).apply {
      addView(ui.icon(R.drawable.tc_octagon_alert, 88, white))
      addView(ui.heading(store.text("stop"), 84f, white, top = 4, heavy = true).apply {
        // One line whatever the language or font size.
        maxLines = 1
        setAutoSizeTextTypeUniformWithConfiguration(40, 84, 2, android.util.TypedValue.COMPLEX_UNIT_SP)
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, ui.dp(100))
      })
      addView(ui.heading(store.text("stop_sub"), 28f, white))
      if (Live.call?.test == true || Live.testRisky) addView(ui.text(store.text("stop_test"), 17f, white, top = 6))

      addView(ui.column(18).apply {
        background = ui.shape(white, 24)
        val tone = Ui.tone(Verdict.RED)
        why.forEachIndexed { i, (key, line) -> addView(ui.reason(Ui.iconFor(key), line, tone, top = if (i == 0) 0 else 14)) }
        addView(ui.reason(R.drawable.tc_key_round, store.text("never_share"), tone, top = 14))
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = ui.dp(22) }
      })

      var first = true
      fun action(label: String, icon: Int, run: () -> Unit) {
        // The first action is the safest one, so only it is solid.
        addView(if (first) ui.button(label, Ui.PLUM, white, icon, null, 22, run) else quiet(label, icon, run))
        first = false
      }
      if (onCall) action(store.text("hang_up"), R.drawable.tc_phone_off) {
        if (Phone.hangUp(this@StopActivity)) leave()
        else Toast.makeText(this@StopActivity, store.text("hang_up_self"), Toast.LENGTH_LONG).show()
      }
      if (badApp != null) action("${store.text("remove_app")}: ${badApp.label}", R.drawable.tc_trash_2) {
        startActivity(Phone.uninstallIntent(badApp.pkg))
      }
      if (store.contactNumber.isNotBlank()) {
        val name = store.contactName.ifBlank { null }
        action(store.text("call_contact") + (name?.let { ": $it" } ?: ""), R.drawable.tc_user_round) {
          Phone.hangUp(this@StopActivity)
          startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", store.contactNumber, null)))
        }
      }
      action(store.text("leave"), R.drawable.tc_log_out) { leave() }
      val wait = quiet(store.text("wait"), R.drawable.tc_clock) {}
      wait.setOnClickListener { countDown(wait, store) }
      addView(wait)
      val read = quiet(store.text("read_aloud"), R.drawable.tc_volume_2) {
        voice?.say((listOf(store.text("stop"), store.text("stop_sub")) + why.map { it.second } + store.text("never_share")).joinToString(". "))
      }
      read.visibility = View.GONE
      addView(read)
      voice = Voice(this@StopActivity, store.language) { read.visibility = View.VISIBLE }
    }
    val page = ScrollView(this).apply {
      background = Cloth(Ui.RED, 0x16FFFFFF, ui.dp(56).toFloat())
      isFillViewport = true
      addView(body, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
      setOnApplyWindowInsetsListener { v, insets ->
        @Suppress("DEPRECATION")
        v.setPadding(0, insets.systemWindowInsetTop, 0, insets.systemWindowInsetBottom)
        insets
      }
    }
    setContentView(page)
    if (android.os.Build.VERSION.SDK_INT >= 33) {
      onBackInvokedDispatcher.registerOnBackInvokedCallback(0) { leave() }
    }
    Notices.clearStop(this)
  }

  private fun countDown(button: TextView, store: Store) {
    if (timer != null) return
    timer = object : CountDownTimer(60_000, 1_000) {
      override fun onTick(left: Long) { button.text = store.text("waiting", ((left + 999) / 1000).toString()) }
      override fun onFinish() {
        button.text = store.text("stop_close")
        button.setOnClickListener {
          Live.pausedUntil = System.currentTimeMillis() + 10 * 60_000
          finish()
        }
      }
    }.start()
  }

  private fun leave() {
    startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    finish()
  }

  @Deprecated("Used by Android 12 and older")
  override fun onBackPressed() = leave()

  override fun onStart() { super.onStart(); Live.stopVisible = true }
  override fun onStop() { Live.stopVisible = false; super.onStop() }

  override fun onDestroy() {
    timer?.cancel()
    voice?.close()
    super.onDestroy()
  }

  companion object {
    private const val PKG = "pkg"

    fun intent(c: Context, pkg: String): Intent = Intent(c, StopActivity::class.java).putExtra(PKG, pkg)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

/** What gave it away: which text, and the sentence itself. */
    fun clues(c: Context, pkg: String): List<Pair<String, String>> = buildList {
      val store = Store.get(c)
      fun clue(key: String, arg: String = "") = add(key to store.text(key, arg))
      if (Live.callActive) when (Live.call?.verdict) {
        Verdict.AMBER, Verdict.RED -> clue("call_reported")
        Verdict.GREY -> clue("call_unknown")
        else -> Unit
      }
      val now = System.currentTimeMillis()
      val red = Live.risky.firstOrNull { it.verdict == Verdict.RED }
      val recent = Live.risky.filter { now - it.installedAt <= Rules.RISKY_INSTALL_WINDOW }.maxByOrNull { it.installedAt }
      when {
        red != null -> clue("stop_red", red.label)
        recent != null -> clue("stop_risky", recent.label)
        Live.testRisky -> clue("stop_risky", "Test")
      }
      if (pkg.isNotEmpty()) clue("stop_opened", Phone.label(c, pkg))
    }
  }
}
