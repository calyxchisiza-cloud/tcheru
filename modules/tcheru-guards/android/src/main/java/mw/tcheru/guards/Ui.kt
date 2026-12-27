package mw.tcheru.guards

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import java.util.Locale

/** Warnings are plain Android views, so they appear at once without starting React Native. */
class Ui(private val c: Context) {
  /** [field] is the solid colour of the warning, [on] is what is written on it, [wash] sits behind reasons. */
  data class Tone(val field: Int, val on: Int, val wash: Int, val ink: Int, val icon: Int)

  private val bold = ResourcesCompat.getFont(c, R.font.gabarito_bold)
  private val black = ResourcesCompat.getFont(c, R.font.gabarito_black)

  fun dp(v: Int) = (v * c.resources.displayMetrics.density).toInt()

  fun column(pad: Int = 0) = LinearLayout(c).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
  }

  private fun full(top: Int) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(top) }

  fun text(s: String, size: Float = 17f, color: Int = INK, top: Int = 0) = TextView(c).apply {
    text = s
    textSize = size
    setTextColor(color)
    setLineSpacing(0f, 1.15f)
    layoutParams = full(top)
  }

  fun heading(s: String, size: Float, color: Int = INK, top: Int = 0, heavy: Boolean = false) = text(s, size, color, top).apply {
    typeface = if (heavy) black else bold
    setLineSpacing(0f, 1f)
    if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
  }

  fun shape(fill: Int, radius: Int, edge: Int? = null) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = dp(radius).toFloat()
    if (edge != null) setStroke(dp(2), edge)
  }

  fun icon(res: Int, size: Int, color: Int) = ImageView(c).apply {
    setImageResource(res)
    imageTintList = ColorStateList.valueOf(color)
    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
  }

  fun disc(res: Int, size: Int, fill: Int, color: Int) = icon(res, size, color).apply {
    background = shape(fill, size / 2)
    val inset = dp(size / 4)
    setPadding(inset, inset, inset, inset)
  }

  /** Icon on the left, anything on the right. */
  fun row(left: View, right: View, top: Int = 0, gap: Int = 14) = LinearLayout(c).apply {
    gravity = Gravity.CENTER_VERTICAL
    addView(left)
    addView(right, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(gap) })
    layoutParams = full(top)
  }

  fun button(label: String, fill: Int, ink: Int, iconRes: Int? = null, edge: Int? = null, top: Int = 0, onClick: () -> Unit) =
    TextView(c).apply {
      text = label
      textSize = 18f
      typeface = bold
      gravity = Gravity.CENTER
      minHeight = dp(58)
      setPadding(dp(18), dp(12), dp(18), dp(12))
      setTextColor(ink)
      if (iconRes != null) {
        c.getDrawable(iconRes)?.mutate()?.let {
          it.setTint(ink)
          it.setBounds(0, 0, dp(22), dp(22))
          setCompoundDrawablesRelative(it, null, null, null)
          compoundDrawablePadding = dp(10)
        }
      }
      background = RippleDrawable(ColorStateList.valueOf(ink and 0x00FFFFFF or 0x33000000), shape(fill, 18, edge), null)
      isClickable = true
      isFocusable = true
      accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
          super.onInitializeAccessibilityNodeInfo(host, info)
          info.className = "android.widget.Button"
        }
      }
      setOnClickListener { onClick() }
      layoutParams = full(top)
    }

  fun primary(label: String, iconRes: Int? = null, top: Int = 0, onClick: () -> Unit) = button(label, PLUM, Color.WHITE, iconRes, null, top, onClick)
  fun secondary(label: String, iconRes: Int? = null, top: Int = 0, onClick: () -> Unit) = button(label, LILAC, PLUM, iconRes, null, top, onClick)

  /** The solid top of a warning card: what it is, and about what. */
  fun banner(tone: Tone, title: String, subject: String?) = LinearLayout(c).apply {
    orientation = LinearLayout.VERTICAL
    background = Cloth(tone.field, tone.on and 0x00FFFFFF or 0x1C000000, dp(34).toFloat())
    setPadding(dp(20), dp(22), dp(20), dp(22))
    val words = column().apply {
      addView(heading(title, 25f, tone.on))
      if (!subject.isNullOrEmpty()) addView(text(subject, 16f, tone.on, top = 2))
    }
    addView(row(disc(tone.icon, 54, tone.on, tone.field), words))
    layoutParams = full(0)
  }

  fun reason(res: Int, line: String, tone: Tone, top: Int = 12) =
    row(disc(res, 40, tone.wash, tone.ink), text(line, 17f), top)

  companion object {
    const val INK = 0xFF24102B.toInt()
    const val SOFT = 0xFF66526E.toInt()
    const val PLUM = 0xFF2E0F38.toInt()
    const val LILAC = 0xFFEBDDF0.toInt()
    const val RED = 0xFFB8112B.toInt()

    fun tone(v: Verdict) = when (v) {
      Verdict.RED -> Tone(RED, Color.WHITE, 0xFFFBE3E6.toInt(), 0xFF9A0D23.toInt(), R.drawable.tc_octagon_alert)
      Verdict.AMBER -> Tone(0xFFFFC533.toInt(), 0xFF2B1B00.toInt(), 0xFFFFF0C9.toInt(), 0xFF6B4700.toInt(), R.drawable.tc_triangle_alert)
      Verdict.GREY -> Tone(PLUM, Color.WHITE, LILAC, PLUM, R.drawable.tc_circle_help)
      Verdict.GREEN -> Tone(0xFF12704A.toInt(), Color.WHITE, 0xFFDDF3E8.toInt(), 0xFF0D5638.toInt(), R.drawable.tc_badge_check)
    }

    /** The picture beside each reason, for people who would rather not read. */
    fun iconFor(key: String) = when {
      key == "app_sms" || key == "app_notifications" || key == "msg_reversal" -> R.drawable.tc_message_square_text
      key == "msg_secret" -> R.drawable.tc_key_round
      key == "msg_prize" || key == "msg_job" || key == "stop_opened" -> R.drawable.tc_wallet
      key.startsWith("app_") || key == "stop_risky" || key == "stop_red" -> R.drawable.tc_layout_grid
      key.startsWith("call_") || key == "share_number" -> R.drawable.tc_phone
      key == "link_http" -> R.drawable.tc_lock
      key.startsWith("link_") -> R.drawable.tc_link
      else -> R.drawable.tc_triangle_alert
    }
  }
}

/** Tcheru's cloth pattern: leaves that meet to make flowers, like printed chitenge. */
class Cloth(private val ground: Int, private val leaf: Int, private val size: Float) : Drawable() {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val tile = Path().apply {
    val s = size
    moveTo(0f, 0f); cubicTo(.52f * s, .06f * s, .94f * s, .48f * s, s, s); cubicTo(.48f * s, .94f * s, .06f * s, .52f * s, 0f, 0f); close()
    moveTo(s, 0f); cubicTo(.94f * s, .52f * s, .52f * s, .94f * s, 0f, s); cubicTo(.06f * s, .48f * s, .48f * s, .06f * s, s, 0f); close()
    fillType = Path.FillType.EVEN_ODD
  }

  override fun draw(canvas: Canvas) {
    canvas.drawColor(ground)
    paint.color = leaf
    var y = 0f
    while (y < bounds.height()) {
      var x = 0f
      while (x < bounds.width()) {
        canvas.save()
        canvas.translate(bounds.left + x, bounds.top + y)
        canvas.drawPath(tile, paint)
        canvas.restore()
        x += size
      }
      y += size
    }
  }

  override fun setAlpha(alpha: Int) = Unit
  override fun setColorFilter(filter: ColorFilter?) = Unit
  @Deprecated("Required by Drawable") override fun getOpacity() = PixelFormat.OPAQUE
}

/** Reads a warning aloud. Stays unavailable when the phone has no voice for the chosen language. */
class Voice(c: Context, private val lang: String, private val onReady: () -> Unit) {
  private var ok = false
  private var closed = false
  private val tts: TextToSpeech = TextToSpeech(c.applicationContext) { status -> if (status == TextToSpeech.SUCCESS && !closed) setUp() }

  private fun setUp() {
    val locale = Locale.forLanguageTag(if (lang == "ny") "ny-MW" else "en-GB")
    ok = tts.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
    if (ok) onReady()
  }

  fun say(text: String) { if (ok) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "warning") }
  fun close() { closed = true; tts.shutdown() }
}
