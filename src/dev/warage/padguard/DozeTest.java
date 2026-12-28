// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.1 pure-Java Doze-test end-confirmation state (issue #1 follow-up). No Android
// imports, so the honest "종료 확인 필요" rule, the copy-is-not-done rule and the interrupted /
// re-run paths are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.TimeZone;

/**
 * Remembers whether the user has confirmed that the deep-Doze alert test ended.
 *
 * <p>PadGuard never runs {@link AdbDoctor#dozeTestScript()} — the user copies the lines and runs
 * them on a PC, so the app <b>cannot know</b> whether {@code force-idle} / {@code unforce} was ever
 * executed outside the device. The honest rule from issue #1: whenever execution is unknown, the
 * state reads {@code 종료 확인 필요} ({@link #STATUS_OPEN}).
 *
 * <ul>
 *   <li><b>Fresh state</b>: {@code 종료 확인 필요} — no end was ever confirmed.
 *   <li><b>Copy</b> of the enter line ({@link #onEnterCopied}) → {@code 종료 확인 필요}; the copy
 *       time is remembered and any earlier confirmation is cleared, because this is a start or a
 *       re-run.
 *   <li><b>Copy</b> of the exit line ({@link #onUnforceCopied}) → still {@code 종료 확인 필요}.
 *       Copying a command is not executing it, so it never counts as done.
 *   <li><b>Interrupted / restarted</b>: the state lives in prefs, so closing the app or leaving
 *       the card open never turns into "done"; on the next visit it still reads
 *       {@code 종료 확인 필요} and the same end guidance, exit command and [종료 확인] button sit in
 *       one place.
 *   <li><b>Only an explicit user confirmation</b> ({@link #onEndConfirmed}) moves the state to
 *       {@link #STATUS_CONFIRMED} ({@code 종료 확인됨}) — the user tells PadGuard they ran
 *       {@code unforce}; PadGuard still records it as a user statement, not as verification.
 * </ul>
 *
 * <p>The whole state is five numbers in one short line ({@code status|step|enter|unforce|ended}):
 * no command text, no device or account data.
 */
public final class DozeTest {
  private DozeTest() {}

  /** No Doze command was copied through PadGuard yet. */
  public static final int STEP_NONE = 0;
  /** The enter command ({@code force-idle}) was copied. */
  public static final int STEP_ENTER_COPIED = 1;
  /** The exit command ({@code unforce}) was copied. */
  public static final int STEP_UNFORCE_COPIED = 2;

  /** 종료 확인 필요 — execution is unknown or the test was not confirmed as ended. */
  public static final int STATUS_OPEN = 0;
  /** 종료 확인됨 — the user explicitly confirmed the end. */
  public static final int STATUS_CONFIRMED = 1;

  /** Same upper time bound as {@link BackupStamp#MAX_AT_MS}. */
  public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;

  /** Upper bound on the stored prefs text (a hand-edited value can never do heavy work). */
  public static final int MAX_ENCODED_CHARS = 160;

  private static final int FIELDS = 5;

  /** Immutable Doze-test state: status, last copied step and the three clamped times. */
  public static final class State {
    public final int status;
    public final int step;
    public final long enterCopiedAtMs;
    public final long unforceCopiedAtMs;
    public final long endedAtMs;

    State(
        int status,
        int step,
        long enterCopiedAtMs,
        long unforceCopiedAtMs,
        long endedAtMs) {
      this.status = status == STATUS_CONFIRMED ? STATUS_CONFIRMED : STATUS_OPEN;
      this.step = validStep(step) ? step : STEP_NONE;
      this.enterCopiedAtMs = clampAt(enterCopiedAtMs);
      this.unforceCopiedAtMs = clampAt(unforceCopiedAtMs);
      this.endedAtMs = clampAt(endedAtMs);
    }

    /** True only after the user explicitly confirmed the end. */
    public boolean confirmed() {
      return status == STATUS_CONFIRMED;
    }

    /** True while the test end still needs the user's confirmation (the honest default). */
    public boolean needsEndCheck() {
      return status != STATUS_CONFIRMED;
    }

    /** True when any command was copied or any confirmation is recorded. */
    public boolean touched() {
      return step != STEP_NONE || enterCopiedAtMs > 0 || unforceCopiedAtMs > 0 || endedAtMs > 0;
    }

    String encode() {
      return status
          + "|" + step
          + "|" + enterCopiedAtMs
          + "|" + unforceCopiedAtMs
          + "|" + endedAtMs;
    }
  }

  public static boolean validStep(int step) {
    return step == STEP_NONE || step == STEP_ENTER_COPIED || step == STEP_UNFORCE_COPIED;
  }

  public static long clampAt(long ms) {
    return Math.min(MAX_AT_MS, Math.max(0L, ms));
  }

  /** The default state: execution unknown → 종료 확인 필요. */
  public static State initial() {
    return new State(STATUS_OPEN, STEP_NONE, 0L, 0L, 0L);
  }

  /**
   * Decodes the stored state. Null, blank, oversized or malformed text reads as {@link #initial()}
   * (종료 확인 필요) — a corrupted pref can never look like a confirmed end.
   */
  public static State decode(String encoded) {
    if (encoded == null || encoded.isEmpty() || encoded.length() > MAX_ENCODED_CHARS) {
      return initial();
    }
    String[] p = encoded.trim().split("\\|", -1);
    if (p.length != FIELDS) return initial();
    try {
      int status = Integer.parseInt(p[0]);
      int step = Integer.parseInt(p[1]);
      long enter = Long.parseLong(p[2]);
      long unforce = Long.parseLong(p[3]);
      long ended = Long.parseLong(p[4]);
      if (status != STATUS_OPEN && status != STATUS_CONFIRMED) return initial();
      if (!validStep(step)) return initial();
      if (enter < 0 || enter > MAX_AT_MS) return initial();
      if (unforce < 0 || unforce > MAX_AT_MS) return initial();
      if (ended < 0 || ended > MAX_AT_MS) return initial();
      // A confirmation without a confirmation time is inconsistent: read it as still open.
      if (status == STATUS_CONFIRMED && ended == 0) return initial();
      if (status == STATUS_OPEN && ended != 0) return initial();
      // v0.2.2 audit: the copied step and its timestamps must agree, and later steps can never
      // predate earlier ones (a clock rolled back before v0.2.2 could store such a line).
      // A step timestamp of 0 means "copied but the clock was unreadable" and stays accepted.
      if (step == STEP_NONE && (enter != 0 || unforce != 0)) return initial();
      if (step == STEP_ENTER_COPIED && unforce != 0) return initial();
      if (enter > 0 && unforce > 0 && unforce < enter) return initial();
      if (ended > 0 && ((enter > 0 && ended < enter) || (unforce > 0 && ended < unforce))) {
        return initial();
      }
      return new State(status, step, enter, unforce, ended);
    } catch (NumberFormatException e) {
      return initial();
    }
  }

  /** Encodes state text; null becomes {@link #initial()}. */
  public static String encode(State s) {
    return (s == null ? initial() : s).encode();
  }

  /**
   * The enter command ({@code force-idle}) was copied. This is a start or a re-run: the state goes
   * back to {@code 종료 확인 필요}, the enter time is stamped and any earlier exit / end stamp is
   * cleared so an old confirmation can never cover the new run.
   */
  public static State onEnterCopied(State cur, long nowMs) {
    return new State(STATUS_OPEN, STEP_ENTER_COPIED, clampAt(nowMs), 0L, 0L);
  }

  /**
   * The exit command ({@code unforce}) was copied. The state <b>stays</b> {@code 종료 확인 필요}:
   * a copy is not an execution. The enter stamp is kept, the copy time is stamped and an earlier
   * confirmation is cleared (the user may be running the test again).
   *
   * <p>v0.2.2 audit: if the device clock was rolled back since the enter copy, the exit stamp is
   * kept at the enter stamp instead of landing before it; a non-positive clock stays 0 (unknown).
   */
  public static State onUnforceCopied(State cur, long nowMs) {
    State c = cur == null ? initial() : cur;
    long enter = c.enterCopiedAtMs;
    long at = clampAt(nowMs);
    long unforce = at <= 0 ? 0L : Math.max(at, enter);
    // An exit copied before any enter record (for example after an app restart) still leaves
    // the state open — 종료 확인 필요 — with the exit time remembered.
    return new State(STATUS_OPEN, STEP_UNFORCE_COPIED, enter, unforce, 0L);
  }

  /**
   * The user pressed [종료 확인]: they say the exit command was executed and the test ended. This
   * is the only transition to {@link #STATUS_CONFIRMED}. Without a positive time the confirmation
   * is not recorded (returns the still-open state) — never a fabricated "done". A clock rolled
   * back before the copies is held at the latest copy stamp (v0.2.2) so the confirmation can never
   * read as earlier than the step it confirms.
   */
  public static State onEndConfirmed(State cur, long nowMs) {
    State c = cur == null ? initial() : cur;
    long at = clampAt(nowMs);
    if (at <= 0) {
      // v0.2.3 audit: pressing [종료 확인] again on an already-confirmed state while the device
      // clock is unreadable (0 / negative) used to wipe the recorded confirmation and reset the
      // state to 종료 확인 필요. Keep the existing confirmation untouched instead.
      if (c.status == STATUS_CONFIRMED) return c;
      return new State(STATUS_OPEN, c.step, c.enterCopiedAtMs, c.unforceCopiedAtMs, 0L);
    }
    long ended = Math.max(at, Math.max(c.enterCopiedAtMs, c.unforceCopiedAtMs));
    return new State(STATUS_CONFIRMED, c.step, c.enterCopiedAtMs, c.unforceCopiedAtMs, ended);
  }

  /** Lang key of the end-confirmation pill ({@code 종료 확인 필요} / {@code 종료 확인됨}). */
  public static String statusLabelKey(State s) {
    return s != null && s.status == STATUS_CONFIRMED
        ? "doze_end_confirmed"
        : "doze_end_check_needed";
  }

  public static String statusLabel(State s) {
    return Lang.t(statusLabelKey(s));
  }

  /**
   * Pill level: confirmed → OK; an untouched state stays a neutral INFO pill that still reads
   * 종료 확인 필요; a state with a copied command is WARN because the device may still be in Doze.
   */
  public static Readiness.Level statusLevel(State s) {
    if (s != null && s.status == STATUS_CONFIRMED) return Readiness.Level.OK;
    if (s != null && s.touched()) return Readiness.Level.WARN;
    return Readiness.Level.INFO;
  }

  /** The localized end guidance caption (always shown beside the state pill). */
  public static String guidance() {
    return Lang.t("doze_end_guidance");
  }

  private static String clock(long ms, TimeZone tz) {
    String c = CheckStamp.dateClock(ms, tz);
    return c.isEmpty() ? "-" : c;
  }

  /**
   * One-line state detail: what PadGuard knows and does not know. Confirmed → the user's
   * confirmation time; exit copied → still asks for [종료 확인]; enter copied → execution unknown;
   * untouched → no copy record (still 종료 확인 필요 if a test was run by other means).
   */
  public static String statusLine(State s, TimeZone tz) {
    State x = s == null ? initial() : s;
    if (x.status == STATUS_CONFIRMED) {
      return Lang.f("doze_end_line_confirmed", clock(x.endedAtMs, tz));
    }
    if (x.step == STEP_UNFORCE_COPIED) {
      return Lang.f("doze_end_line_unforce", clock(x.unforceCopiedAtMs, tz));
    }
    if (x.step == STEP_ENTER_COPIED) {
      return Lang.f("doze_end_line_enter", clock(x.enterCopiedAtMs, tz));
    }
    return Lang.t("doze_end_line_none");
  }
}
