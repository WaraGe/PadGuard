// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java core of the Android child-process ("phantom process") limit control.
// No Android imports so the state parser, classifier, command builder, timeout/denial handling
// and Quick Settings tile mapping are all covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.Locale;

/**
 * Android child-process ("phantom process") restriction facts for Android 12–17 (ColorOS 17).
 *
 * <p>Two independent mechanisms exist and either can lift the restriction:
 *
 * <ul>
 *   <li><b>Global setting</b> {@code settings_enable_monitor_phantom_procs} (Android 12L+): the
 *       same key the Developer options "Disable child process restrictions" switch writes.
 *       {@code 0} lifts both the 32-process cap and the excessive-CPU kill; {@code 1} (or unset,
 *       since the AOSP default is {@code true}) keeps monitoring on. Writable with
 *       {@code WRITE_SECURE_SETTINGS} (ADB grant) or {@code su}.
 *   <li><b>DeviceConfig</b> {@code activity_manager max_phantom_processes} (Android 12+): AOSP
 *       default 32; {@code device_config put activity_manager max_phantom_processes 2147483647}
 *       raises the cap so the trim loop never triggers. Some China ROMs ignore the global setting
 *       entirely (it stays {@code null}) and use only this value. Reading/writing it needs shell
 *       (ADB) or {@code su}.
 * </ul>
 *
 * <p>{@code device_config set_sync_disabled_for_tests} is deliberately never touched: it disables
 * config sync for testing and is not needed for a local override. The state is therefore honest:
 * whenever a value could not be read the verdict is {@link #VERDICT_UNKNOWN} instead of a guess.
 */
public final class PhantomProcess {
  private PhantomProcess() {}

  public static final String PKG = "dev.warage.padguard";
  public static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";

  /** Settings.Global key written by Developer options → "Disable child process restrictions". */
  public static final String KEY_MONITOR = "settings_enable_monitor_phantom_procs";

  /** DeviceConfig namespace + key holding the maximum phantom processes per device. */
  public static final String NAMESPACE = "activity_manager";

  public static final String KEY_MAX = "max_phantom_processes";
  public static final int DEFAULT_MAX = 32;
  public static final int UNLIMITED_MAX = Integer.MAX_VALUE;
  /** Any value at or above this is treated as "effectively unlimited". */
  public static final int UNLIMITED_THRESHOLD = 100000;

  /** {@link #State#monitor} when the global setting is missing/null/unreadable. */
  public static final int MONITOR_UNSET = -1;

  /** Verdict: what the restriction is doing right now. */
  public static final int VERDICT_UNKNOWN = 0;
  public static final int VERDICT_LIFTED = 1;
  public static final int VERDICT_RESTRICTED = 2;

  /** Which mechanism is carrying the current verdict. */
  public static final int SOURCE_NONE = 0;
  public static final int SOURCE_SETTINGS = 1;
  public static final int SOURCE_DEVICE_CONFIG = 2;
  public static final int SOURCE_BOTH = 3;

  /** Tile state mapping (0 = unavailable, 1 = inactive = limit on, 2 = active = limit lifted). */
  public static final int TILE_UNAVAILABLE = 0;
  public static final int TILE_INACTIVE = 1;
  public static final int TILE_ACTIVE = 2;

  /** Command outcome classes. */
  public static final int OUT_OK = 0;
  public static final int OUT_DENIED = 1;
  public static final int OUT_TIMEOUT = 2;
  public static final int OUT_ERROR = 3;
  public static final int OUT_LAUNCH_FAILED = 4;

  /** Timeout for one su command (read or write), in seconds. */
  public static final long TIMEOUT_SEC = 8;

  /** Snapshot of the restriction state. */
  public static final class State {
    /** 0 = monitoring off, 1 = monitoring on, -1 = unset/unreadable ({@link #MONITOR_UNSET}). */
    public final int monitor;
    /** DeviceConfig max_phantom_processes value, or -1 when unset/unreadable. */
    public final long maxPhantom;
    public final int verdict;
    public final int source;

    State(int monitor, long maxPhantom, int verdict, int source) {
      this.monitor = monitor;
      this.maxPhantom = maxPhantom;
      this.verdict = verdict;
      this.source = source;
    }

    public boolean lifted() {
      return verdict == VERDICT_LIFTED;
    }

    public boolean deviceConfigKnown() {
      return maxPhantom >= 0;
    }
  }

  /** Result of one su command, reduced to an honest outcome class. */
  public static final class Outcome {
    public final int status;
    public final String detail;

    Outcome(int status, String detail) {
      this.status = status;
      this.detail = detail == null ? "" : detail;
    }

    public boolean ok() {
      return status == OUT_OK;
    }
  }

  // ---------------------------------------------------------------- parsing

  /**
   * Parses {@code settings get global settings_enable_monitor_phantom_procs} output or a stored
   * string: "0"/"false" → 0, "1"/"true" → 1, anything else ("null", empty, garbage) → -1.
   */
  public static int parseSettingValue(String raw) {
    if (raw == null) return MONITOR_UNSET;
    String s = raw.trim().toLowerCase(Locale.ROOT);
    if (s.isEmpty() || "null".equals(s)) return MONITOR_UNSET;
    if ("0".equals(s) || "false".equals(s) || "off".equals(s)) return 0;
    if ("1".equals(s) || "true".equals(s) || "on".equals(s)) return 1;
    try {
      int n = Integer.parseInt(s);
      return n == 0 ? 0 : 1;
    } catch (NumberFormatException e) {
      return MONITOR_UNSET;
    }
  }

  /**
   * Parses {@code device_config get activity_manager max_phantom_processes} output: "null",
   * blank or garbage → -1 (unknown); a number is clamped to 0..{@link #UNLIMITED_MAX}.
   */
  public static long parseMaxPhantom(String raw) {
    if (raw == null) return -1;
    String s = raw.trim();
    if (s.isEmpty() || "null".equalsIgnoreCase(s)) return -1;
    try {
      long v = Long.parseLong(s);
      if (v < 0) return -1;
      return Math.min(v, (long) UNLIMITED_MAX);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  /**
   * Parses the effective value from {@code dumpsys activity settings | grep max_phantom_processes}
   * — the line looks like {@code max_phantom_processes=32}. Returns -1 when absent.
   */
  public static long parseDumpsysMax(String dumpsys) {
    if (dumpsys == null) return -1;
    String marker = "max_phantom_processes=";
    int i = dumpsys.indexOf(marker);
    if (i < 0) return -1;
    int start = i + marker.length();
    int end = start;
    while (end < dumpsys.length()) {
      char ch = dumpsys.charAt(end);
      if (ch < '0' || ch > '9') break;
      end++;
    }
    if (end == start) return -1;
    try {
      return Math.min(Long.parseLong(dumpsys.substring(start, end)), (long) UNLIMITED_MAX);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  /**
   * Classifies the two readable values into a verdict:
   *
   * <ul>
   *   <li>global setting {@code 0} → lifted (settings); if DeviceConfig is also unlimited, both.
   *   <li>global setting {@code 1} → lifted only when DeviceConfig is unlimited, else restricted.
   *   <li>global setting unset/unreadable → rely on DeviceConfig when known (a raised cap lifts the
   *       32-process trim; an unset/default cap means the stock restriction is active); when both
   *       are unknown the verdict is honest {@link #VERDICT_UNKNOWN}.
   * </ul>
   */
  public static State evaluate(int monitor, long maxPhantom) {
    int m = monitor == 0 ? 0 : monitor == 1 ? 1 : MONITOR_UNSET;
    long max = maxPhantom >= 0 ? Math.min(maxPhantom, (long) UNLIMITED_MAX) : -1;
    boolean unlimited = max >= UNLIMITED_THRESHOLD;
    if (m == 0) {
      int src = unlimited ? SOURCE_BOTH : SOURCE_SETTINGS;
      return new State(0, max, VERDICT_LIFTED, src);
    }
    if (m == 1) {
      if (unlimited) return new State(1, max, VERDICT_LIFTED, SOURCE_DEVICE_CONFIG);
      return new State(1, max, VERDICT_RESTRICTED, SOURCE_SETTINGS);
    }
    if (max >= 0) {
      if (unlimited || max > DEFAULT_MAX) {
        return new State(MONITOR_UNSET, max, VERDICT_LIFTED, SOURCE_DEVICE_CONFIG);
      }
      return new State(MONITOR_UNSET, max, VERDICT_RESTRICTED, SOURCE_DEVICE_CONFIG);
    }
    return new State(MONITOR_UNSET, -1, VERDICT_UNKNOWN, SOURCE_NONE);
  }

  // ---------------------------------------------------------------- toggling

  /** The value written to {@link #KEY_MONITOR}: 0 lifts the restriction, 1 turns it on. */
  public static int settingsValueFor(boolean lift) {
    return lift ? 0 : 1;
  }

  /** What the next tap should do: a lifted (or unknown) state is switched to restricted, etc. */
  public static boolean targetLiftedForNextTap(int verdict) {
    return verdict != VERDICT_LIFTED;
  }

  /** The DeviceConfig max written when lifting: Integer.MAX_VALUE disables the 32-process trim. */
  public static int deviceConfigMaxFor(boolean lift) {
    return lift ? UNLIMITED_MAX : DEFAULT_MAX;
  }

  /** Shell command that writes the global setting (works with WRITE_SECURE_SETTINGS or su). */
  public static String settingsPutCommand(boolean lift) {
    return "settings put global " + KEY_MONITOR + " " + settingsValueFor(lift);
  }

  /** DeviceConfig command: put 2147483647 when lifting, delete the override when restricting. */
  public static String deviceConfigCommand(boolean lift) {
    if (lift) {
      return "device_config put " + NAMESPACE + " " + KEY_MAX + " " + UNLIMITED_MAX;
    }
    return "device_config delete " + NAMESPACE + " " + KEY_MAX;
  }

  /** Read commands used to read both values through su (the app cannot call device_config). */
  public static String settingsReadCommand() {
    return "settings get global " + KEY_MONITOR;
  }

  public static String deviceConfigReadCommand() {
    return "device_config get " + NAMESPACE + " " + KEY_MAX;
  }

  /** The ordered su commands for a toggle: global setting first, then the DeviceConfig value. */
  public static String[] suCommands(boolean lift) {
    return new String[] {settingsPutCommand(lift), deviceConfigCommand(lift)};
  }

  /** ADB command that grants {@code WRITE_SECURE_SETTINGS} to PadGuard (run once on a PC). */
  public static String adbGrantCommand() {
    return "adb shell pm grant " + PKG + " " + PERMISSION;
  }

  /** ADB command that toggles the global setting directly (no app permission needed). */
  public static String adbToggleCommand(boolean lift) {
    return "adb shell " + settingsPutCommand(lift);
  }

  /** ADB command for the DeviceConfig value (for China ROMs that ignore the global setting). */
  public static String adbDeviceConfigCommand(boolean lift) {
    return "adb shell " + deviceConfigCommand(lift);
  }

  // ---------------------------------------------------------------- outcome handling

  /**
   * Classifies a finished su process honestly. A timeout is never reported as success; a denial
   * (KernelSU refused, SELinux, missing permission) is separated from other errors so the UI can
   * tell the user what to fix.
   */
  public static Outcome classify(
      boolean launched, boolean timedOut, int exitCode, String stdout, String stderr) {
    if (!launched) return new Outcome(OUT_LAUNCH_FAILED, "");
    if (timedOut) return new Outcome(OUT_TIMEOUT, "");
    if (exitCode == 0) return new Outcome(OUT_OK, "");
    String err = stderr == null ? "" : stderr.trim();
    String out = stdout == null ? "" : stdout.trim();
    String combined = err.isEmpty() ? out : (out.isEmpty() ? err : err + "\n" + out);
    String lower = combined.toLowerCase(Locale.ROOT);
    if (lower.contains("permission denial")
        || lower.contains("permission denied")
        || lower.contains("securityexception")
        || lower.contains("not allowed")
        || lower.contains("operation not permitted")
        || lower.contains("denied")) {
      return new Outcome(OUT_DENIED, brief(combined));
    }
    return new Outcome(OUT_ERROR, brief(combined));
  }

  /** True only when the re-read state actually reached the requested direction. */
  public static boolean reached(State after, boolean lift) {
    if (after == null) return false;
    return after.verdict == (lift ? VERDICT_LIFTED : VERDICT_RESTRICTED);
  }

  private static String brief(String text) {
    String t = text.replace('\n', ' ').trim();
    return t.length() > 240 ? t.substring(t.length() - 240) : t;
  }

  // ---------------------------------------------------------------- Quick Settings tile

  /** Lang key of the tile subtitle for the live verdict and whether toggling is possible now. */
  public static String tileSubtitleKey(int verdict, boolean capable) {
    if (verdict == VERDICT_LIFTED) {
      return capable ? "tile_sub_lifted" : "tile_sub_lifted_need_perm";
    }
    if (verdict == VERDICT_RESTRICTED) {
      return capable ? "tile_sub_restricted" : "tile_sub_restricted_need_perm";
    }
    return capable ? "tile_sub_unknown" : "tile_sub_need_perm";
  }

  /** Tile state (mapped to {@code Tile.STATE_*} by the service) for the verdict and capability. */
  public static int tileState(int verdict, boolean capable) {
    if (!capable) return TILE_UNAVAILABLE;
    if (verdict == VERDICT_LIFTED) return TILE_ACTIVE;
    if (verdict == VERDICT_RESTRICTED) return TILE_INACTIVE;
    return TILE_UNAVAILABLE;
  }

  /** Lang key of the big status label on the Guard tab. */
  public static String stateLabelKey(int verdict) {
    if (verdict == VERDICT_LIFTED) return "guard_state_lifted";
    if (verdict == VERDICT_RESTRICTED) return "guard_state_restricted";
    return "guard_state_unknown";
  }
}
