package mw.tcheru.guards

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout

/** Small cards shown over other apps. Only one is on screen at a time. */
object Overlay {
  private val main = Handler(Looper.getMainLooper())
  private var shown: View? = null
  private val autoClose = Runnable { removeNow() }

  fun hide() { main.post { removeNow() } }

  private fun removeNow() {
    main.removeCallbacks(autoClose)
    shown?.let { v ->
      try { v.context.getSystemService(WindowManager::class.java).removeView(v) } catch (_: Exception) {}
    }
    shown = null
  }

  private fun show(context: Context, atTop: Boolean, closeAfterMs: Long?, build: (Ui, LinearLayout) -> Unit) {
    val c = context.applicationContext
    main.post {
      removeNow()
      if (!Phone.canDrawOver(c)) return@post
      val ui = Ui(c)
      val card = ui.column().apply {
        background = ui.shape(Color.WHITE, 26)
        clipToOutline = true
        elevation = ui.dp(10).toFloat()
      }
      build(ui, card)
      val frame = ui.column(14).apply { clipToPadding = false; addView(card) }
      val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
      ).apply {
        gravity = if (atTop) Gravity.TOP else Gravity.BOTTOM
        // Low enough to leave the caller's number and the answer buttons clear on most phones.
        y = ui.dp(if (atTop) 160 else 24)
      }
      try {
        c.getSystemService(WindowManager::class.java).addView(frame, params)
        shown = frame
        if (closeAfterMs != null) main.postDelayed(autoClose, closeAfterMs)
      } catch (_: Exception) { shown = null }
    }
  }

  fun callLabel(c: Context, info: Store.NumberInfo) {
    val store = Store.get(c)
    val tone = Ui.tone(info.verdict)
    val risky = info.verdict == Verdict.AMBER || info.verdict == Verdict.RED
    show(c, atTop = true, closeAfterMs = 45_000) { ui, card ->
      card.addView(ui.banner(tone, store.text("call_${info.verdict.name.lowercase()}"), info.number.ifEmpty { store.text("call_hidden") }))
      card.addView(ui.column(18).apply {
        if (info.mine) addView(ui.reason(R.drawable.tc_user_round, store.text("call_mine"), tone, top = 0))
        addView(ui.reason(R.drawable.tc_key_round, store.text("never_share"), tone, top = if (info.mine) 10 else 0))
        if (risky && Phone.canHangUp(c)) {
          addView(ui.button(store.text("decline"), Ui.RED, Color.WHITE, R.drawable.tc_phone_off, top = 16) { Phone.hangUp(c); removeNow() })
        }
        addView(ui.secondary(store.text("close"), top = 10) { removeNow() })
      })
    }
  }

  fun reminder(c: Context) {
    val store = Store.get(c)
    show(c, atTop = false, closeAfterMs = 12_000) { ui, card ->
      card.addView(ui.column(18).apply {
        addView(ui.row(ui.disc(R.drawable.tc_phone, 54, Ui.PLUM, Color.WHITE), ui.heading(store.text("reminder"), 18f)))
        addView(ui.secondary(store.text("close"), top = 14) { removeNow() })
      })
    }
  }

  fun afterCall(c: Context, number: String) {
    val store = Store.get(c)
    show(c, atTop = false, closeAfterMs = 60_000) { ui, card ->
      card.addView(ui.banner(Ui.tone(Verdict.GREY), store.text("after_title"), number))
      val body = ui.column(18)
      card.addView(body)
      fun done(message: String?) {
        if (message == null) return removeNow()
        body.removeAllViews()
        body.addView(ui.row(ui.disc(R.drawable.tc_badge_check, 54, Ui.LILAC, Ui.PLUM), ui.heading(message, 18f)))
        main.removeCallbacks(autoClose)
        main.postDelayed(autoClose, 4_000)
      }
      // Work and family calls are the common case, so "normal" is the easiest to reach.
      body.addView(ui.primary(store.text("after_normal")) { done(null) })
      for (row in listOf(listOf("money", "pin"), listOf("job", "prize"))) {
        body.addView(LinearLayout(c).apply {
          row.forEachIndexed { i, kind ->
            addView(ui.secondary(store.text("after_$kind")) {
              store.addReport("number", number, kind)
              store.log(Guard.CALL, Verdict.AMBER, number, store.text("after_$kind"))
              done(store.text("after_saved"))
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
              topMargin = ui.dp(10); if (i == 1) marginStart = ui.dp(10)
            })
          }
        })
      }
    }
  }
}
