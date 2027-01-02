// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — one-line "what do I do now?" model for the Guard tab's quick-action badge (v0.1.1).
// Pure Java (no Android imports) so the state -> badge/level/button mapping is covered by the
// desktop JVM tests.
package dev.warage.padguard;

/**
 * The Guard tab's quick-action badge (v0.1.1): one line at the top of the status card that says
 * at a glance whether PadGuard can change the setting right now ({@code ADB + su} / {@code ADB} /
 * {@code su} / permission missing) and, when something is missing or the state could not be
 * read, which single tap takes the user straight to the fix — the permission dialog with the
 * copyable ADB grant command, or a re-check. When everything is ready the toggle card below is
 * already the next step, so no extra button is shown.
 */
public final class QuickAction {
  private QuickAction() {}

  /** Neither the ADB permission nor the cached su grant is available: show the permission guide. */
  public static final int STATE_NEED_PERMISSION = 0;
  /** Both the ADB permission and a cached su grant are available. */
  public static final int STATE_READY_BOTH = 1;
  /** Only the ADB ({@code WRITE_SECURE_SETTINGS}) permission is granted. */
  public static final int STATE_READY_ADB = 2;
  /** Only the cached su grant is available (temporary root in this boot). */
  public static final int STATE_READY_ROOT = 3;
  /** PadGuard can act but the current verdict could not be read: show a re-check button. */
  public static final int STATE_UNKNOWN = 4;
  /** v1.0.1: only Shizuku (adb shell identity, no root) is connected. */
  public static final int STATE_READY_SHIZUKU = 5;
  /** v1.0.1: the ADB permission and Shizuku are both available. */
  public static final int STATE_READY_ADB_SHIZUKU = 6;

  public static final int BUTTON_NONE = 0;
  public static final int BUTTON_PERMISSION = 1;
  public static final int BUTTON_REFRESH = 2;

  /**
   * Picks the quick-action state from the two capability flags and the current verdict
   * ({@link PhantomProcess#VERDICT_LIFTED}, {@link PhantomProcess#VERDICT_RESTRICTED} or
   * {@link PhantomProcess#VERDICT_UNKNOWN}).
   */
  public static int state(boolean adbGranted, boolean rootAvailable, int verdict) {
    return state(adbGranted, rootAvailable, false, verdict);
  }

  /**
   * v1.0.1: same decision with the optional Shizuku flag. Shizuku alone (no ADB grant, no su)
   * makes PadGuard ready (it can change and verify DeviceConfig through the shell identity);
   * ADB + Shizuku shows its own badge; su still wins as the "both/root" label.
   */
  public static int state(
      boolean adbGranted, boolean rootAvailable, boolean shizukuAvailable, int verdict) {
    if (!adbGranted && !rootAvailable && !shizukuAvailable) return STATE_NEED_PERMISSION;
    if (verdict != PhantomProcess.VERDICT_LIFTED && verdict != PhantomProcess.VERDICT_RESTRICTED) {
      return STATE_UNKNOWN;
    }
    if (adbGranted && rootAvailable) return STATE_READY_BOTH;
    if (rootAvailable) return STATE_READY_ROOT;
    if (adbGranted && shizukuAvailable) return STATE_READY_ADB_SHIZUKU;
    if (adbGranted) return STATE_READY_ADB;
    return STATE_READY_SHIZUKU;
  }

  /** Lang key of the one-line badge text for a {@link #state}. */
  public static String badgeKey(int state) {
    switch (state) {
      case STATE_NEED_PERMISSION:
        return "quick_badge_need_perm";
      case STATE_READY_BOTH:
        return "quick_badge_ready_both";
      case STATE_READY_ADB:
        return "quick_badge_ready_adb";
      case STATE_READY_ROOT:
        return "quick_badge_ready_root";
      case STATE_READY_SHIZUKU:
        return "quick_badge_ready_shizuku";
      case STATE_READY_ADB_SHIZUKU:
        return "quick_badge_ready_adb_shizuku";
      default:
        return "quick_badge_unknown";
    }
  }

  /** Badge level: a warning while something is missing/unknown, OK when PadGuard can act. */
  public static Readiness.Level level(int state) {
    if (state == STATE_NEED_PERMISSION || state == STATE_UNKNOWN) return Readiness.Level.WARN;
    return Readiness.Level.OK;
  }

  /** Which one-tap follow-up button the badge row shows (only when something needs doing). */
  public static int button(int state) {
    if (state == STATE_NEED_PERMISSION) return BUTTON_PERMISSION;
    if (state == STATE_UNKNOWN) return BUTTON_REFRESH;
    return BUTTON_NONE;
  }

  /** Lang key of the follow-up button label, or null when {@link #button} says none. */
  public static String buttonKey(int state) {
    int b = button(state);
    if (b == BUTTON_PERMISSION) return "quick_badge_perm_btn";
    if (b == BUTTON_REFRESH) return "refresh";
    return null;
  }
}
