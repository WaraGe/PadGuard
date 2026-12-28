// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.4 pure-Java saved original value of ColorOS Sleep standby optimization
// (settings secure deepsleep_switch_state: 1 / 0 / null). No Android imports, so the codec,
// validation, bounded time and restore-command selection are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.TimeZone;

/**
 * Remembers the ORIGINAL {@code deepsleep_switch_state} value the user read on the device
 * ({@code 1} = on, {@code 0} = off, {@code null} = never set) so PadGuard can later show the
 * exact command that puts that value back.
 *
 * <p>Honesty / privacy rules:
 *
 * <ul>
 *   <li><b>Saving is not changing</b>: saving the value only stores which of the three values the
 *       user read. Nothing on the device changes until the user copies the restore command and
 *       runs it by hand — PadGuard never executes any ADB command.
 *   <li><b>Three real values only</b>: {@link #ORIG_ONE}, {@link #ORIG_ZERO}, {@link #ORIG_UNSET}
 *       (null). A corrupt / unknown stored value reads back as {@link #ORIG_UNKNOWN} (nothing
 *       saved) and produces no restore command at all.
 *   <li><b>Fixed commands only</b>: {@link #restoreCommand(int)} maps the enum to one of three
 *       constant command strings; no user text and no package name ever reaches the text.
 * </ul>
 */
public final class ColorOsState {
  private ColorOsState() {}

  /** Nothing saved / unreadable. */
  public static final int ORIG_UNKNOWN = 0;
  /** The key read {@code 1} — Sleep standby optimization was on. */
  public static final int ORIG_ONE = 1;
  /** The key read {@code 0} — Sleep standby optimization was off. */
  public static final int ORIG_ZERO = 2;
  /** The key read {@code null} / empty — never set. */
  public static final int ORIG_UNSET = 3;

  /** Upper bound on the stored text read back (a hand-edited value can never do heavy work). */
  public static final int MAX_ENCODED_CHARS = 96;

  /** Same upper time bound as {@link BackupStamp#MAX_AT_MS} (2100-01-01 UTC). */
  public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;

  private static final String PREFIX = "v1";
  private static final int FIELDS = 3;

  /** Saved state: one of the three original values (or unknown) and when it was saved. */
  public static final class State {
    public final int original;
    public final long savedAtMs;

    State(int original, long savedAtMs) {
      this.original = validOriginal(original) ? original : ORIG_UNKNOWN;
      this.savedAtMs = this.original == ORIG_UNKNOWN ? 0L : clampAt(savedAtMs);
    }

    /** True when an original value is stored. */
    public boolean saved() {
      return original != ORIG_UNKNOWN;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof State)) return false;
      State s = (State) other;
      return original == s.original && savedAtMs == s.savedAtMs;
    }

    @Override
    public int hashCode() {
      int h = original;
      h = 31 * h + (int) (savedAtMs ^ (savedAtMs >>> 32));
      return h;
    }
  }

  /** True for the three real original values (not "nothing saved"). */
  public static boolean validOriginal(int original) {
    return original == ORIG_ONE || original == ORIG_ZERO || original == ORIG_UNSET;
  }

  /** Clamps a stored time into {@code 0..MAX_AT_MS}; 0 means the clock could not be read. */
  public static long clampAt(long ms) {
    return Math.min(MAX_AT_MS, Math.max(0L, ms));
  }

  /** Nothing saved. */
  public static State empty() {
    return new State(ORIG_UNKNOWN, 0L);
  }

  /** A saved state for one original value, or {@link #empty()} for an invalid value. */
  public static State of(int original, long atMs) {
    return validOriginal(original) ? new State(original, atMs) : empty();
  }

  /** Serializes a saved state to {@code v1|<original>|<savedAtMs>}; "" when nothing is saved. */
  public static String encode(State s) {
    if (s == null || !s.saved()) return "";
    return PREFIX + "|" + s.original + "|" + s.savedAtMs;
  }

  /**
   * Decodes the stored text. Any malformed value, wrong version, out-of-range original or a time
   * outside {@code 0..MAX_AT_MS} reads back as {@link #empty()} (never a guess). Never throws.
   */
  public static State decode(String encoded) {
    if (encoded == null || encoded.isEmpty() || encoded.length() > MAX_ENCODED_CHARS) {
      return empty();
    }
    String[] p = encoded.split("\\|", -1);
    if (p.length != FIELDS || !PREFIX.equals(p[0])) return empty();
    int original;
    long at;
    try {
      original = Integer.parseInt(p[1]);
      at = Long.parseLong(p[2]);
    } catch (NumberFormatException e) {
      return empty();
    }
    if (!validOriginal(original) || at < 0 || at > MAX_AT_MS) return empty();
    return new State(original, at);
  }

  /** Saves a new original value with the given time; an invalid value leaves {@code cur}. */
  public static State withSaved(State cur, int original, long atMs) {
    if (!validOriginal(original)) return cur == null ? empty() : cur;
    return new State(original, atMs);
  }

  /**
   * The restore command for one original value, or "" when nothing is saved. Copy-only: PadGuard
   * never runs it.
   */
  public static String restoreCommand(int original) {
    if (original == ORIG_ONE) return AdbDoctor.colorosSleepOn();
    if (original == ORIG_ZERO) return AdbDoctor.colorosSleepOff();
    if (original == ORIG_UNSET) return AdbDoctor.colorosSleepDelete();
    return "";
  }

  /** Restore command for a saved state ("" when nothing is saved). */
  public static String restoreCommand(State s) {
    return s == null ? "" : restoreCommand(s.original);
  }

  /** Lang key for an original value label. */
  public static String originalLabelKey(int original) {
    if (original == ORIG_ONE) return "coloros_orig_one";
    if (original == ORIG_ZERO) return "coloros_orig_zero";
    if (original == ORIG_UNSET) return "coloros_orig_unset";
    return "coloros_orig_unknown";
  }

  /** Localized label for an original value. */
  public static String originalLabel(int original) {
    return Lang.t(originalLabelKey(validOriginal(original) ? original : ORIG_UNKNOWN));
  }

  /** "저장된 원래 값 · 1 · 켜짐 · 12-28 23:50" or the honest "not saved yet" line. */
  public static String savedLine(State s, TimeZone tz) {
    if (s == null || !s.saved()) return Lang.t("coloros_saved_none");
    String clock = CheckStamp.dateClock(s.savedAtMs, tz);
    if (clock.isEmpty()) clock = "-";
    return Lang.f("coloros_saved_line", originalLabel(s.original), clock);
  }

  /** One-line readiness caption for the restore block. */
  public static String restoreLine(State s) {
    if (s == null || !s.saved()) return Lang.t("coloros_restore_none");
    return Lang.f("coloros_restore_ready", originalLabel(s.original));
  }
}
