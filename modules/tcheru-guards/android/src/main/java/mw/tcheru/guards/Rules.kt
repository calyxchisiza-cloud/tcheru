package mw.tcheru.guards

/**
 * The decision rules. Plain Kotlin with no Android imports, so every rule can be unit tested.
 * Fixed rules give the verdict. Nothing here may be decided by guesses or by opinions found online.
 */

enum class Verdict { GREEN, GREY, AMBER, RED }

enum class Guard(val id: String) {
  LINK("link"), CALL("call"), APP("app"), MONEY("money"), SHARE("share")
}

/** [key] picks the sentence shown to the person. See [Texts]. */
data class Sign(val guard: Guard, val key: String, val strong: Boolean, val arg: String = "")

data class Report(val reporter: String, val at: Long)

object Rules {
  const val DAY = 24 * 60 * 60 * 1000L
  const val REPORT_WINDOW = 90 * DAY
  const val AMBER_REPORTS = 2
  const val RED_REPORTS = 5
  const val RISKY_INSTALL_WINDOW = DAY

  /**
   * Red needs a trusted threat list, or two strong signs from different guards.
   * Amber needs one strong sign. Green needs proof. Everything else is grey.
   */
  fun decide(signs: List<Sign>, onThreatList: Boolean = false, verified: Boolean = false): Verdict {
    val strong = signs.filter { it.strong }
    return when {
      onThreatList -> Verdict.RED
      strong.map { it.guard }.distinct().size >= 2 -> Verdict.RED
      strong.isNotEmpty() -> Verdict.AMBER
      verified -> Verdict.GREEN
      else -> Verdict.GREY
    }
  }

  /** Reports by the same person count once. Reports older than 90 days no longer count. */
  fun recentReporters(reports: List<Report>, now: Long): Int =
    reports.filter { it.at <= now && now - it.at <= REPORT_WINDOW }.map { it.reporter }.distinct().size

  /**
   * A number this person reported themselves is amber on their own phone at once.
   * It takes separate reporters to make it red.
   */
  fun number(reporters: Int, reportedByMe: Boolean, verified: Boolean): Verdict = when {
    reporters >= RED_REPORTS -> Verdict.RED
    reporters >= AMBER_REPORTS || reportedByMe -> Verdict.AMBER
    verified -> Verdict.GREEN
    else -> Verdict.GREY
  }

  enum class MoneyAction { NONE, REMINDER, STOP }

  data class Moment(
    /** Verdict of the unsaved number on the line, or null when there is no such call. */
    val call: Verdict?,
    /** When the newest amber or red app was installed, or null. */
    val riskyInstallAt: Long?,
    val redAppPresent: Boolean,
  )

  /** What to do when a money app comes to the front. */
  fun money(m: Moment, now: Long): MoneyAction {
    val recentRisky = m.riskyInstallAt != null && now - m.riskyInstallAt <= RISKY_INSTALL_WINDOW
    return when {
      m.redAppPresent -> MoneyAction.STOP
      m.call == Verdict.AMBER || m.call == Verdict.RED -> MoneyAction.STOP
      m.call == Verdict.GREY && recentRisky -> MoneyAction.STOP
      m.call == Verdict.GREY -> MoneyAction.REMINDER
      else -> MoneyAction.NONE
    }
  }
}

/** Follows one call using only the phone's audio mode, so no phone-state permission is needed. */
class CallTracker(private val startedAt: Long) {
  enum class Mode { IDLE, RINGING, IN_CALL }
  enum class State { WAITING, RINGING, ACTIVE, ENDED, MISSED }

  var state = State.WAITING
    private set

  fun update(mode: Mode, now: Long): State {
    state = when (state) {
      State.WAITING, State.RINGING -> when (mode) {
        Mode.IN_CALL -> State.ACTIVE
        Mode.RINGING -> State.RINGING
        // Some phones take a moment to start ringing, and silent phones may never report it.
        Mode.IDLE -> when {
          state == State.RINGING && now - lastBusy > 3_000 -> State.MISSED
          state == State.WAITING && now - startedAt > 60_000 -> State.MISSED
          else -> state
        }
      }
      State.ACTIVE -> if (mode == Mode.IDLE) State.ENDED else State.ACTIVE
      else -> state
    }
    if (mode != Mode.IDLE) lastBusy = now
    return state
  }

  private var lastBusy = startedAt
}
