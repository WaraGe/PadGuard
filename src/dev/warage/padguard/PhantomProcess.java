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
 * <p>{@code device_config set_sync_disabled_for_tests} is the device-wide switch that stops
 * Google Play services (GMS) from overwriting DeviceConfig values a few minutes after boot or on
 * a config update. PadGuard never changes it as a side effect of a toggle: it only reads the mode
 * ({@code persistent} / {@code until_reboot} / {@code none}) to show an honest status row, and
 * changes it only when the user confirms the explicit sync button. A DeviceConfig override without
 * a sync block may be reset after a reboot, which the state reports via {@link #syncAtRisk}.
 *
 * <p>The state is honest: whenever a value could not be read the verdict is
 * {@link #VERDICT_UNKNOWN} instead of a guess.
 */
public final class PhantomProcess {
  private PhantomProcess() {}

  public static final String PKG = "dev.warage.padguard";
  public static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";

  /** Settings.Global key written by Developer options → "Disable child process restrictions". */
  public static final String KEY_MONITOR = "settings_enable_monitor_phantom_procs";

  /**
   * v1.0.4: the two strings AOSP {@code FeatureFlagUtils.isEnabled()} parses with
   * {@code Boolean.parseBoolean()} — {@code "false"} = monitoring off = Developer options
   * "Disable child process restrictions" ON (lift); {@code "true"} = monitoring on = the switch
   * OFF (restrict). Up to v1.0.3 PadGuard wrote the integers {@code "0"}/{@code "1"};
   * {@code Boolean.parseBoolean("0")} and {@code Boolean.parseBoolean("1")} are BOTH false, so
   * the Developer options switch never moved.
   */
  public static final String MONITOR_STRING_FALSE = "false";
  public static final String MONITOR_STRING_TRUE = "true";

  /** DeviceConfig namespace + key holding the maximum phantom processes per device. */
  public static final String NAMESPACE = "activity_manager";

  /**
   * {@code Settings.Global} key holding the boot counter (readable without any permission). It
   * increments on every boot, so a stored stamp is only trusted when the counter still matches.
   */
  public static final String BOOT_COUNT_KEY = "boot_count";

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

  /** v1.0.1: the real ActivityManager {@code max_phantom_processes} could not be read. */
  public static final long EFFECTIVE_UNKNOWN = -1L;

  /** v1.0.1: {@code persist.sys.fflag.override.settings_enable_monitor_phantom_procs} — a separate
   *  reference property (read-only here), not the switch PadGuard writes. */
  public static final String FFLAG_OVERRIDE_PROP =
      "persist.sys.fflag.override.settings_enable_monitor_phantom_procs";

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

  /**
   * DeviceConfig sync modes ({@code device_config get_sync_disabled_for_tests}, Android 13+;
   * Android 12 only answers {@code is_sync_disabled_for_tests true/false}).
   */
  public static final int SYNC_UNKNOWN = -1;
  /** Sync is on (the default): GMS may reset a local DeviceConfig override after a reboot. */
  public static final int SYNC_NONE = 0;
  /** Sync is disabled until the next reboot; the override is lost after a reboot. */
  public static final int SYNC_UNTIL_REBOOT = 1;
  /** Sync is disabled persistently; the override survives a reboot. */
  public static final int SYNC_PERSISTENT = 2;
  /** Android 12 answered {@code is_sync_disabled_for_tests true}: off, mode cannot be told. */
  public static final int SYNC_LEGACY_ON = 3;

  /** Timeout for one su command (read or write), in seconds. */
  public static final long TIMEOUT_SEC = 8;
  /**
   * v0.1.3 audit: longest shell detail (stderr/stdout reason) shown in a toast, callout or
   * message. Longer output keeps its tail behind an ellipsis and is folded onto one line by
   * {@link #oneLine(String, int)} so control characters cannot garble or forge the message.
   */
  public static final int MAX_DETAIL_CHARS = 240;

  /** Snapshot of the restriction state. */
  public static final class State {
    /** 0 = monitoring off, 1 = monitoring on, -1 = unset/unreadable ({@link #MONITOR_UNSET}). */
    public final int monitor;
    /** DeviceConfig max_phantom_processes value, or -1 when unset/unreadable. */
    public final long maxPhantom;
    /**
     * v1.0.1: the value ActivityManager is really enforcing ({@code dumpsys activity settings} →
     * {@code max_phantom_processes=…}), or {@link #EFFECTIVE_UNKNOWN} when it could not be read
     * (no su / Shizuku). A lift is only ever called verified when this value is known and
     * unlimited — an app-internal stored value or cache never counts as a reading.
     */
    public final long effectiveMax;
    public final int verdict;
    public final int source;
    /** DeviceConfig sync mode ({@link #SYNC_UNKNOWN} when it could not be read). */
    public final int sync;

    State(int monitor, long maxPhantom, int verdict, int source, int sync) {
      this(monitor, maxPhantom, EFFECTIVE_UNKNOWN, verdict, source, sync);
    }

    State(int monitor, long maxPhantom, long effectiveMax, int verdict, int source, int sync) {
      this.monitor = monitor;
      this.maxPhantom = maxPhantom;
      this.effectiveMax = effectiveMax;
      this.verdict = verdict;
      this.source = source;
      this.sync = sync;
    }

    public boolean lifted() {
      return verdict == VERDICT_LIFTED;
    }

    public boolean deviceConfigKnown() {
      return maxPhantom >= 0;
    }

    /** v1.0.1: true when the real ActivityManager value was actually read. */
    public boolean effectiveKnown() {
      return effectiveMax >= 0;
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
   * — the line looks like {@code max_phantom_processes=32} (v0.0.3: tolerates blanks around
   * {@code =}, {@code key: value} output and CRLF, and only accepts the key as a whole token so a
   * longer name ending in {@code max_phantom_processes} never matches; v0.0.6: also accepts a
   * quoted key such as {@code "max_phantom_processes": 64}). Returns -1 when absent.
   */
  public static long parseDumpsysMax(String dumpsys) {
    if (dumpsys == null) return -1;
    String marker = KEY_MAX;
    int from = 0;
    while (true) {
      int i = dumpsys.indexOf(marker, from);
      if (i < 0) return -1;
      from = i + marker.length();
      // The key must be a whole token: the character before it cannot be part of an identifier.
      if (i > 0) {
        char before = dumpsys.charAt(i - 1);
        if ((before >= 'a' && before <= 'z')
            || (before >= 'A' && before <= 'Z')
            || (before >= '0' && before <= '9')
            || before == '_') {
          continue;
        }
      }
      int p = from;
      // v0.0.6: tolerate the closing quote of a quoted key ("max_phantom_processes": 64).
      if (p < dumpsys.length()
          && (dumpsys.charAt(p) == '"' || dumpsys.charAt(p) == '\'')) {
        p++;
      }
      while (p < dumpsys.length() && (dumpsys.charAt(p) == ' ' || dumpsys.charAt(p) == '\t')) p++;
      if (p >= dumpsys.length()) return -1;
      char sep = dumpsys.charAt(p);
      if (sep != '=' && sep != ':') continue;
      p++;
      while (p < dumpsys.length() && (dumpsys.charAt(p) == ' ' || dumpsys.charAt(p) == '\t')) p++;
      int start = p;
      while (p < dumpsys.length()) {
        char ch = dumpsys.charAt(p);
        if (ch < '0' || ch > '9') break;
        p++;
      }
      // v0.0.5: a non-numeric occurrence ("null", a word) is skipped instead of ending the
      // scan — a later line may still print the numeric effective value.
      if (p == start) continue;
      try {
        return Math.min(Long.parseLong(dumpsys.substring(start, p)), (long) UNLIMITED_MAX);
      } catch (NumberFormatException e) {
        continue;
      }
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
    return evaluate(monitor, maxPhantom, SYNC_UNKNOWN);
  }

  /** Same as {@link #evaluate(int, long)} with the DeviceConfig sync mode attached. */
  public static State evaluate(int monitor, long maxPhantom, int sync) {
    int m = monitor == 0 ? 0 : monitor == 1 ? 1 : MONITOR_UNSET;
    long max = maxPhantom >= 0 ? Math.min(maxPhantom, (long) UNLIMITED_MAX) : -1;
    boolean unlimited = max >= UNLIMITED_THRESHOLD;
    int s = normalizeSync(sync);
    if (m == 0) {
      int src = unlimited ? SOURCE_BOTH : SOURCE_SETTINGS;
      return new State(0, max, VERDICT_LIFTED, src, s);
    }
    if (m == 1) {
      if (unlimited) return new State(1, max, VERDICT_LIFTED, SOURCE_DEVICE_CONFIG, s);
      return new State(1, max, VERDICT_RESTRICTED, SOURCE_SETTINGS, s);
    }
    if (max >= 0) {
      if (unlimited || max > DEFAULT_MAX) {
        return new State(MONITOR_UNSET, max, VERDICT_LIFTED, SOURCE_DEVICE_CONFIG, s);
      }
      return new State(MONITOR_UNSET, max, VERDICT_RESTRICTED, SOURCE_DEVICE_CONFIG, s);
    }
    return new State(MONITOR_UNSET, -1, VERDICT_UNKNOWN, SOURCE_NONE, s);
  }

  /**
   * v1.0.1 3-source evaluation — the honest verdict PadGuard v1.0.1 uses:
   *
   * <ul>
   *   <li><b>Global switch</b> {@code settings_enable_monitor_phantom_procs} (always readable);
   *   <li><b>DeviceConfig</b> {@code activity_manager max_phantom_processes} (null / number, read
   *       through su or Shizuku only);
   *   <li><b>ActivityManager effective value</b> {@code dumpsys activity settings} →
   *       {@code max_phantom_processes=…} (read through su or Shizuku only).
   * </ul>
   *
   * <p>Honesty rules: {@link #VERDICT_LIFTED} is returned only when the real ActivityManager value
   * was read and is unlimited (≥ {@link #UNLIMITED_THRESHOLD}). A Global switch of 0 alone — an
   * ADB-only lift where the real value cannot be read — is {@link #VERDICT_UNKNOWN}, never success;
   * a switch of 1 with an unknown effective value is {@link #VERDICT_RESTRICTED} (the monitoring
   * switch itself is a real reading saying the limit is on). A value stored or cached in the app is
   * never an input here: every argument must come from a live read of the device.
   */
  public static State evaluateFull(int monitor, long deviceConfigMax, long effectiveMax, int sync) {
    int m = monitor == 0 ? 0 : monitor == 1 ? 1 : MONITOR_UNSET;
    long dc = deviceConfigMax >= 0 ? Math.min(deviceConfigMax, (long) UNLIMITED_MAX) : -1;
    long eff = effectiveMax >= 0 ? Math.min(effectiveMax, (long) UNLIMITED_MAX) : EFFECTIVE_UNKNOWN;
    int s = normalizeSync(sync);
    if (eff >= 0) {
      if (eff >= UNLIMITED_THRESHOLD) {
        int src = m == 0 ? SOURCE_BOTH : SOURCE_DEVICE_CONFIG;
        return new State(m, dc, eff, VERDICT_LIFTED, src, s);
      }
      return new State(m, dc, eff, VERDICT_RESTRICTED, SOURCE_DEVICE_CONFIG, s);
    }
    if (m == 1) return new State(1, dc, EFFECTIVE_UNKNOWN, VERDICT_RESTRICTED, SOURCE_SETTINGS, s);
    return new State(m, dc, EFFECTIVE_UNKNOWN, VERDICT_UNKNOWN, SOURCE_NONE, s);
  }

  /**
   * v1.0.1: true when the Global switch says lifted (0) but the real ActivityManager value could
   * not be read — the ADB-only case where PadGuard must say "switch changed, actual value
   * unconfirmed" instead of "lifted".
   */
  public static boolean settingOnlyUnverified(int monitor, long effectiveMax) {
    return monitor == 0 && effectiveMax < 0;
  }

  /**
   * v1.0.1: true when the DeviceConfig override asks for unlimited but the real ActivityManager
   * value still reads at or below the default cap — the override did not take effect.
   */
  public static boolean overrideNotApplied(long deviceConfigMax, long effectiveMax) {
    return deviceConfigMax >= UNLIMITED_THRESHOLD && effectiveMax >= 0 && effectiveMax < UNLIMITED_THRESHOLD;
  }

  private static int normalizeSync(int sync) {
    switch (sync) {
      case SYNC_NONE:
      case SYNC_UNTIL_REBOOT:
      case SYNC_PERSISTENT:
      case SYNC_LEGACY_ON:
        return sync;
      default:
        return SYNC_UNKNOWN;
    }
  }

  // ---------------------------------------------------------------- DeviceConfig sync

  /**
   * Parses {@code device_config get_sync_disabled_for_tests} (Android 13+: persistent /
   * until_reboot / none) or {@code device_config is_sync_disabled_for_tests} (Android 12: true /
   * false; true cannot tell persistent from until_reboot). Anything else is unknown.
   */
  public static int parseSyncDisabled(String raw) {
    if (raw == null) return SYNC_UNKNOWN;
    String s = raw.trim().toLowerCase(Locale.ROOT);
    if (s.isEmpty() || "null".equals(s)) return SYNC_UNKNOWN;
    if ("persistent".equals(s)) return SYNC_PERSISTENT;
    if ("until_reboot".equals(s)) return SYNC_UNTIL_REBOOT;
    if ("none".equals(s) || "false".equals(s)) return SYNC_NONE;
    if ("true".equals(s)) return SYNC_LEGACY_ON;
    return SYNC_UNKNOWN;
  }

  /** True only for the persistent mode: the one that keeps a local override across reboots. */
  public static boolean syncBlocksReset(int sync) {
    return sync == SYNC_PERSISTENT;
  }

  /** True when sync is disabled in any form (the mode is not "none"). */
  public static boolean syncActive(int sync) {
    return sync == SYNC_PERSISTENT || sync == SYNC_UNTIL_REBOOT || sync == SYNC_LEGACY_ON;
  }

  /**
   * True when a lifted state depends on a DeviceConfig override that sync is not blocking, so GMS
   * can reset it after a reboot. The UI shows an honest warning and offers the sync button then.
   */
  public static boolean syncAtRisk(State st) {
    if (st == null || st.verdict != VERDICT_LIFTED) return false;
    boolean deviceConfigCarries = st.source == SOURCE_BOTH || st.source == SOURCE_DEVICE_CONFIG;
    return deviceConfigCarries && (st.sync == SYNC_NONE || st.sync == SYNC_UNTIL_REBOOT);
  }

  /** {@code device_config get_sync_disabled_for_tests} (Android 13+). */
  public static String syncReadCommand() {
    return "device_config get_sync_disabled_for_tests";
  }

  /** Android 12 fallback that only answers true/false. */
  public static String syncReadLegacyCommand() {
    return "device_config is_sync_disabled_for_tests";
  }

  public static String syncPersistCommand() {
    return "device_config set_sync_disabled_for_tests persistent";
  }

  public static String syncRestoreCommand() {
    return "device_config set_sync_disabled_for_tests none";
  }

  /** The su command for one sync change: persist=true blocks sync, false restores the default. */
  public static String syncCommand(boolean persist) {
    return persist ? syncPersistCommand() : syncRestoreCommand();
  }

  /** The same command for a PC ADB shell. */
  public static String adbSyncCommand(boolean persist) {
    return "adb shell " + syncCommand(persist);
  }

  /** True when the re-read sync mode proves the requested change landed. */
  public static boolean syncReached(int after, boolean persist) {
    if (persist) return after == SYNC_PERSISTENT || after == SYNC_LEGACY_ON;
    return after == SYNC_NONE;
  }

  /** Lang key of the sync status row for a mode. */
  public static String syncLabelKey(int sync) {
    switch (sync) {
      case SYNC_NONE:
        return "guard_val_sync_none";
      case SYNC_UNTIL_REBOOT:
        return "guard_val_sync_until_reboot";
      case SYNC_PERSISTENT:
        return "guard_val_sync_persistent";
      case SYNC_LEGACY_ON:
        return "guard_val_sync_legacy";
      default:
        return "guard_val_sync_unknown";
    }
  }

  /**
   * True when an elapsed-realtime stamp taken at {@code probedElapsedMs} belongs to the same boot as
   * {@code nowElapsedMs}. {@code SystemClock.elapsedRealtime()} restarts at 0 on every reboot, so a
   * stamp larger than the current value proves the device rebooted since the probe (temporary root
   * is gone after a full reboot; a cached DeviceConfig value may have been reset).
   *
   * <p>v0.0.3 edge cases: a stamp recorded at exactly {@code 0} (right after boot) proves nothing
   * — after a reboot the counter starts at 0 again and any later value is {@code >= 0} — so it is
   * only trusted while the clock is still 0. A stamp taken early in one boot (say 3 s after boot)
   * would also look "current" once the next boot is past 3 s, which is why the app stores
   * {@link #BOOT_COUNT_KEY} next to the stamp and uses {@link #sameBoot(long, int, long, int)}.
   * A cleared app (prefs wiped) has no stamp at all ({@code -1}) and is never trusted.
   */
  public static boolean sameBoot(long probedElapsedMs, long nowElapsedMs) {
    if (probedElapsedMs < 0 || nowElapsedMs < 0) return false;
    if (probedElapsedMs == 0) return nowElapsedMs == 0;
    return nowElapsedMs >= probedElapsedMs;
  }

  /**
   * v0.0.3: same-boot check with the {@code Settings.Global} boot counter. When both counters are
   * known (>= 0) they decide alone — the boot counter increments on every boot, so equal counters
   * mean the same boot even for a stamp taken at elapsed 0, and different counters always mean a
   * reboot even when the new elapsed value is already larger than the old stamp. When either
   * counter is unknown (-1) it falls back to the elapsed-only rule above.
   */
  public static boolean sameBoot(
      long probedElapsedMs, int probedBootCount, long nowElapsedMs, int nowBootCount) {
    if (probedElapsedMs < 0 || nowElapsedMs < 0) return false;
    if (probedBootCount >= 0 && nowBootCount >= 0) return probedBootCount == nowBootCount;
    return sameBoot(probedElapsedMs, nowElapsedMs);
  }

  // ---------------------------------------------------------------- toggling

  /**
   * The internal int meaning of {@link #KEY_MONITOR}: 0 lifts the restriction (monitoring off),
   * 1 turns it on. v1.0.4: this int is for PadGuard's own state model only — what gets written to
   * Settings.Global / the shell is {@link #settingsStringFor(boolean)} ({@code "false"}/
   * {@code "true"}) because {@code FeatureFlagUtils} parses the string with
   * {@code Boolean.parseBoolean()}.
   */
  public static int settingsValueFor(boolean lift) {
    return lift ? 0 : 1;
  }

  /**
   * v1.0.4: the string written to {@link #KEY_MONITOR} — {@code "false"} lifts the restriction
   * (Developer options "Disable child process restrictions" ON), {@code "true"} turns monitoring
   * on (switch OFF). Matches what the Developer options switch and AOSP FeatureFlagUtils expect.
   */
  public static String settingsStringFor(boolean lift) {
    return lift ? MONITOR_STRING_FALSE : MONITOR_STRING_TRUE;
  }

  /** What the next tap should do: a lifted (or unknown) state is switched to restricted, etc. */
  public static boolean targetLiftedForNextTap(int verdict) {
    return verdict != VERDICT_LIFTED;
  }

  /**
   * v1.0.3: next-tap direction with the capability split the tile actually has.
   *
   * <ul>
   *   <li>a privileged shell (su or Shizuku) keeps the honest 3-source verdict rule
   *       ({@link #targetLiftedForNextTap(int)});
   *   <li>with {@code WRITE_SECURE_SETTINGS} only ({@code shellUsable == false}) the live Global
   *       switch decides: {@code 0} → {@code false} (next tap writes 1), {@code 1}/unset →
   *       {@code true} (next tap writes 0), so repeated taps walk 0 → 1 → 0 → 1 exactly.
   * </ul>
   */
  public static boolean targetLiftedForNextTap(int verdict, boolean shellUsable, int monitor) {
    if (!shellUsable) return monitor != 0;
    return targetLiftedForNextTap(verdict);
  }

  /** The DeviceConfig max written when lifting: Integer.MAX_VALUE disables the 32-process trim. */
  public static int deviceConfigMaxFor(boolean lift) {
    return lift ? UNLIMITED_MAX : DEFAULT_MAX;
  }

  /**
   * v1.0.4: shell command that writes the global setting as the {@code "false"}/
   * {@code "true"} string FeatureFlagUtils reads (same as WRITE_SECURE_SETTINGS or su), on the
   * main user ({@code --user 0}) like the grant command.
   */
  public static String settingsPutCommand(boolean lift) {
    return "settings put --user 0 global " + KEY_MONITOR + " " + settingsStringFor(lift);
  }

  /** DeviceConfig command: put 2147483647 when lifting, delete the override when restricting. */
  public static String deviceConfigCommand(boolean lift) {
    if (lift) {
      return "device_config put " + NAMESPACE + " " + KEY_MAX + " " + UNLIMITED_MAX;
    }
    return "device_config delete " + NAMESPACE + " " + KEY_MAX;
  }

  /**
   * v1.0.1: the DeviceConfig command that restores the value read before PadGuard lifted the cap:
   * a number is put back ({@code device_config put … <previous>}), and a {@code null} original
   * ({@code previousMax < 0}) is deleted ({@code device_config delete …}).
   */
  public static String deviceConfigRestoreCommand(long previousMax) {
    if (previousMax >= 0) {
      long v = Math.min(previousMax, (long) UNLIMITED_MAX);
      return "device_config put " + NAMESPACE + " " + KEY_MAX + " " + v;
    }
    return deviceConfigCommand(false);
  }

  /** v1.0.1: decodes the raw {@code device_config get} output saved before a lift: a number, or -1
   *  for {@code null}/blank (the key was not set), or -2 when the output is not a readable value. */
  public static long parsePreviousMax(String raw) {
    if (raw == null) return -2;
    String s = raw.trim();
    if (s.isEmpty()) return -2;
    if ("null".equalsIgnoreCase(s)) return -1;
    try {
      long v = Long.parseLong(s);
      if (v < 0) return -2;
      return Math.min(v, (long) UNLIMITED_MAX);
    } catch (NumberFormatException e) {
      return -2;
    }
  }

  /** v1.0.1: device-side read of the separate reference property (through su / Shizuku). */
  public static String fflagPropReadCommand() {
    return "getprop " + FFLAG_OVERRIDE_PROP;
  }

  /** v1.0.1: PC ADB read of the same reference property. */
  public static String adbFflagPropReadCommand() {
    return "adb shell " + fflagPropReadCommand();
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
    return adbGrantCommand(PKG);
  }

  /**
   * v1.0.1: grant command for an explicit package, always with {@code --user 0} so the grant lands
   * on the device's main user (global ROM / ColorOS 17 needs `Disable system optimization` on for
   * this to pass without root). An invalid package falls back to {@link #PKG}.
   */
  public static String adbGrantCommand(String pkg) {
    String p = pkg == null || !TrackerApps.isValidPackage(pkg) ? PKG : pkg;
    return "adb shell pm grant --user 0 " + p + " " + PERMISSION;
  }

  /** v1.0.1: PC command that shows whether the ADB grant really landed ({@code granted=true}). */
  public static String adbGrantVerifyCommand() {
    return adbGrantVerifyCommand(PKG);
  }

  /** v1.0.1: verify command for an explicit package (Windows findstr filter, {@code granted=true}). */
  public static String adbGrantVerifyCommand(String pkg) {
    String p = pkg == null || !TrackerApps.isValidPackage(pkg) ? PKG : pkg;
    return "adb shell dumpsys package " + p + " | findstr /i \"WRITE_SECURE_SETTINGS\"";
  }

  /** ADB command that toggles the global setting directly (no app permission needed). */
  public static String adbToggleCommand(boolean lift) {
    return "adb shell " + settingsPutCommand(lift);
  }

  /** ADB command for the DeviceConfig value (for China ROMs that ignore the global setting). */
  public static String adbDeviceConfigCommand(boolean lift) {
    return "adb shell " + deviceConfigCommand(lift);
  }

  // ------------------------------------------------- Android-version-aware read/verify

  /** The sync read command for a device SDK: Android 13+ (API 33) answers the mode string. */
  public static String syncReadCommandForSdk(int sdkInt) {
    return sdkInt >= 33 ? syncReadCommand() : syncReadLegacyCommand();
  }

  /** ADB form of the Android-version-appropriate sync read command. */
  public static String adbSyncReadCommand(int sdkInt) {
    return "adb shell " + syncReadCommandForSdk(sdkInt);
  }

  /** ADB command that reads the global setting value. */
  public static String adbSettingsReadCommand() {
    return "adb shell " + settingsReadCommand();
  }

  /** ADB command that reads the stored DeviceConfig override (prints {@code null} when unset). */
  public static String adbDeviceConfigReadCommand() {
    return "adb shell " + deviceConfigReadCommand();
  }

  /**
   * v0.1.9: on-device command (run through su) that prints the max_phantom_processes value
   * ActivityManager is actually enforcing. Kept as one constant so the PC ADB form always wraps
   * it in quotes: {@code adb shell "dumpsys activity settings | grep max_phantom_processes"}
   * hands the pipe to the device shell. Without the quotes Windows CMD looks for a local grep and
   * fails with "'grep' is not recognized as an internal or external command".
   */
  public static String suDumpsysMaxCommand() {
    return "dumpsys activity settings | grep " + KEY_MAX;
  }

  /**
   * ADB command that prints the value ActivityManager is actually enforcing — the fallback for
   * ROMs where {@code device_config get} answers {@code null}; needs no root.
   *
   * <p>v0.1.9: the pipe command is wrapped in double quotes so the whole pipeline runs on the
   * device shell — Windows CMD, PowerShell, macOS and Linux all accept the same quoted line
   * (Windows users who prefer a local filter can pipe the output to {@code findstr
   * max_phantom_processes} instead).
   *
   * <p>v0.1.14: this zero-argument form stays the device-side {@code grep} pipeline (macOS /
   * Linux and Git Bash). The Terminal-specific forms are {@link #adbDumpsysMaxCommand(int)}.
   */
  public static String adbDumpsysMaxCommand() {
    return "adb shell \"" + suDumpsysMaxCommand() + "\"";
  }

  // ------------------------------------------------- v0.1.14 PC terminal formats

  /** Windows {@code cmd.exe}: the pipe runs on the PC and filters with the built-in {@code findstr}. */
  public static final int SHELL_CMD = 0;
  /** Windows PowerShell: the pipe runs on the PC and filters with {@code Select-String}. */
  public static final int SHELL_POWERSHELL = 1;
  /** macOS / Linux / Git Bash (POSIX sh, zsh, bash): {@code grep} runs on the device shell. */
  public static final int SHELL_POSIX = 2;

  /** Any unknown value falls back to {@link #SHELL_CMD} (the Windows default of this app). */
  public static int normalizeShell(int kind) {
    return kind == SHELL_POWERSHELL ? SHELL_POWERSHELL : kind == SHELL_POSIX ? SHELL_POSIX : SHELL_CMD;
  }

  /**
   * v0.1.14: the dumpsys effective-value read in the PC terminal's own syntax, so the user no
   * longer has to know where the pipe should run.
   *
   * <ul>
   *   <li>CMD: {@code adb shell "dumpsys activity settings" | findstr max_phantom_processes} — the
   *       quoted device command is the only adb argument; Windows pipes its output into findstr.
   *   <li>PowerShell: {@code adb shell "dumpsys activity settings" | Select-String
   *       max_phantom_processes} — PowerShell's own filter, no findstr/grep on the PC.
   *   <li>Shell (POSIX): {@code adb shell "dumpsys activity settings | grep
   *       max_phantom_processes"} — the quoted pipeline is handed to the device shell (toybox
   *       grep ships with Android).
   * </ul>
   */
  public static String adbDumpsysMaxCommand(int shellKind) {
    switch (normalizeShell(shellKind)) {
      case SHELL_POWERSHELL:
        return "adb shell \"dumpsys activity settings\" | Select-String " + KEY_MAX;
      case SHELL_POSIX:
        return adbDumpsysMaxCommand();
      default:
        return "adb shell \"dumpsys activity settings\" | findstr " + KEY_MAX;
    }
  }

  /**
   * v0.1.9: ADB command that reads the global monitoring switch PadGuard toggles in ADB mode
   * ({@code settings_enable_monitor_phantom_procs}: 0 = lifted, 1 = limited). Offered with its
   * own one-tap copy button so the user can confirm the change took effect without dumpsys
   * (dumpsys max_phantom_processes can still read 32 in ADB mode).
   */
  public static String adbMonitorReadCommand() {
    return "adb shell " + settingsReadCommand();
  }

  /**
   * One copyable ADB block that reads every value PadGuard's diagnostic report shows, using the
   * sync command the device's Android version actually supports (Android 12: legacy
   * {@code is_sync_disabled_for_tests}; Android 13+: {@code get_sync_disabled_for_tests}).
   * v0.1.9: line 1 is {@link #adbMonitorReadCommand()} and the dumpsys line is the quoted form.
   */
  public static String adbVerifyScript(int sdkInt) {
    return adbVerifyScript(sdkInt, SHELL_POSIX);
  }

  /**
   * v0.1.14: the same four-line verify block with the dumpsys line written for the chosen PC
   * terminal ({@link #SHELL_CMD} / {@link #SHELL_POWERSHELL} / {@link #SHELL_POSIX}). Lines 1–3
   * have no pipe and are identical in every terminal; only line 4 changes.
   */
  public static String adbVerifyScript(int sdkInt, int shellKind) {
    return adbMonitorReadCommand()
        + "\n"
        + adbDeviceConfigReadCommand()
        + "\n"
        + adbSyncReadCommand(sdkInt)
        + "\n"
        + adbDumpsysMaxCommand(shellKind);
  }

  /**
   * v0.1.9: true when the Guard status card must explain that ADB mode changes only the global
   * setting and the dumpsys {@code max_phantom_processes} value may stay 32: either PadGuard can
   * only use the ADB permission right now (no su, so DeviceConfig is unreadable), or the lifted
   * verdict is carried by the global setting alone.
   */
  public static boolean settingOnlyExplanation(
      boolean adbGranted, boolean rootAvailable, State st) {
    if (adbGranted && !rootAvailable) return true;
    return st != null && st.verdict == VERDICT_LIFTED && st.source == SOURCE_SETTINGS;
  }

  /**
   * v0.1.9: Lang key of the one-line "basic setup is ready" note under the change-method row when
   * only {@code WRITE_SECURE_SETTINGS} (ADB) is available — Athena and DeviceConfig stay
   * "unconfirmed" because reading them needs su, not because anything else is left to type.
   * Null when the note does not apply.
   */
  public static String methodReadyNoteKey(boolean adbGranted, boolean rootAvailable) {
    return adbGranted && !rootAvailable ? "guard_note_adb_ready" : null;
  }

  /**
   * True when only the DeviceConfig cap was raised while the global monitoring switch is still on:
   * the 32-process trim is gone, but Android's excessive-CPU kill for backgrounded apps still runs
   * (it is switched off only by {@code settings_enable_monitor_phantom_procs = 0}). The UI shows an
   * honest note in that state instead of calling the restriction fully off.
   */
  public static boolean partialLiftOnly(State st) {
    return st != null
        && st.verdict == VERDICT_LIFTED
        && st.source == SOURCE_DEVICE_CONFIG
        && st.monitor == 1;
  }

  // ------------------------------------- ColorOS Athena fast freeze (read-only, v0.0.4)

  /**
   * ColorOS Athena fast-freeze package. PadGuard only READS whether it is disabled (through su)
   * to show an honest status pill — it never enables or disables it (the ADB commands stay a
   * manual clipboard copy).
   */
  public static final String ATHENA_PKG = "com.oplus.athena";

  /** Athena fast-freeze state: could not read / active (enabled) / disabled for the user. */
  public static final int ATHENA_UNKNOWN = 0;
  public static final int ATHENA_ENABLED = 1;
  public static final int ATHENA_DISABLED = 2;

  /** Read-only list command: prints {@code package:com.oplus.athena} when the package is disabled. */
  public static String athenaDisabledCommand() {
    return "pm list packages -d " + ATHENA_PKG;
  }

  /** Read-only list command: prints {@code package:com.oplus.athena} when the package is enabled. */
  public static String athenaEnabledCommand() {
    return "pm list packages -e " + ATHENA_PKG;
  }

  /**
   * True when a {@code pm list packages} output lists exactly {@code pkg} on a {@code package:}
   * line (CRLF and surrounding blanks tolerated). A longer package name that merely starts with
   * {@code pkg} never matches.
   */
  public static boolean athenaListContains(String output, String pkg) {
    if (output == null || pkg == null || pkg.isEmpty()) return false;
    String want = "package:" + pkg;
    for (String line : output.split("\\r?\\n")) {
      if (line.trim().equals(want)) return true;
    }
    return false;
  }

  /**
   * Classifies the two read-only outputs of {@link #athenaDisabledCommand()} and
   * {@link #athenaEnabledCommand()}: listed as disabled → {@link #ATHENA_DISABLED}; listed as
   * enabled → {@link #ATHENA_ENABLED}; neither lists it (not installed, non-ColorOS, unreadable)
   * → honest {@link #ATHENA_UNKNOWN}.
   */
  public static int parseAthenaStatus(String disabledOutput, String enabledOutput) {
    if (athenaListContains(disabledOutput, ATHENA_PKG)) return ATHENA_DISABLED;
    if (athenaListContains(enabledOutput, ATHENA_PKG)) return ATHENA_ENABLED;
    return ATHENA_UNKNOWN;
  }

  /** Lang key of the Athena status pill (활성 / 비활성화됨 / 미확인). */
  public static String athenaLabelKey(int status) {
    if (status == ATHENA_ENABLED) return "tip_athena_status_enabled";
    if (status == ATHENA_DISABLED) return "tip_athena_status_disabled";
    return "tip_athena_status_unknown";
  }

  /**
   * v0.0.4: true when a cached value stamped at {@code atElapsedMs} / {@code atBootCount} belongs
   * to the current boot and is younger than {@code maxAgeMs}. Used for the tile's DeviceConfig
   * cache (fresh check before re-probing su) and the Athena status cache. A missing stamp (-1) is
   * never fresh.
   */
  public static boolean cacheFresh(
      long atElapsedMs, int atBootCount, long nowElapsedMs, int nowBootCount, long maxAgeMs) {
    if (atElapsedMs < 0 || nowElapsedMs < 0 || maxAgeMs < 0) return false;
    if (!sameBoot(atElapsedMs, atBootCount, nowElapsedMs, nowBootCount)) return false;
    return nowElapsedMs - atElapsedMs < maxAgeMs;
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

  /**
   * v0.1.3 audit: collapses a shell output value onto one bounded line. Control characters
   * (newline, CR, tab, NUL, ESC …) and whitespace runs become a single space, surrounding blanks
   * are dropped, and a value longer than {@code maxChars} keeps its last {@code maxChars - 1}
   * characters behind an ellipsis (the end of an error message is where the reason usually is).
   * Returns "" for null or blank input.
   */
  public static String oneLine(String raw, int maxChars) {
    if (raw == null || maxChars <= 0) return "";
    StringBuilder sb = new StringBuilder();
    boolean pendingSpace = false;
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      // v0.1.4: U+0085 (NEXT LINE) is a line break too; CR/LF and U+2028/U+2029 are covered
      // by Character.isWhitespace.
      if (c < 0x20 || c == 0x7F || c == '\u0085' || Character.isWhitespace(c)) {
        if (sb.length() > 0) pendingSpace = true;
        continue;
      }
      if (pendingSpace) {
        sb.append(' ');
        pendingSpace = false;
      }
      sb.append(c);
    }
    String t = sb.toString();
    if (t.length() <= maxChars) return t;
    // v0.1.13: the tail cut could start on the low half of a surrogate pair (an emoji at the
    // boundary), leaving half a character after the ellipsis. Skip the low half so the pair is
    // either kept whole or not at all.
    int start = t.length() - (maxChars - 1);
    if (start > 0 && start < t.length()
        && Character.isLowSurrogate(t.charAt(start))
        && Character.isHighSurrogate(t.charAt(start - 1))) {
      start++;
    }
    return "…" + t.substring(start);
  }

  private static String brief(String text) {
    return oneLine(text, MAX_DETAIL_CHARS);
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

  /**
   * Tile state (mapped to {@code Tile.STATE_*} by the service) for the verdict and capability.
   *
   * <p>v1.0.2 (real-device report #17282): Android / ColorOS ignores every tap on a Quick Settings
   * tile that reports {@code Tile.STATE_UNAVAILABLE} — {@code onClick()} is never called. The tile
   * is therefore <b>always tappable</b>: only a verified lift with a usable capability
   * ({@code capable && verdict == VERDICT_LIFTED}) is {@link #TILE_ACTIVE}; restricted, unknown
   * and not-capable all stay {@link #TILE_INACTIVE} (the subtitle still tells the honest state:
   * 제한 켜짐 / 확인 필요 / 권한 필요). {@link #TILE_UNAVAILABLE} is kept as a legacy constant and
   * is never returned.
   */
  public static int tileState(int verdict, boolean capable) {
    if (capable && verdict == VERDICT_LIFTED) return TILE_ACTIVE;
    return TILE_INACTIVE;
  }

  /**
   * v1.0.3: tile state for the capability split the service actually has. A privileged shell (su
   * or Shizuku) keeps the honest 3-source verdict ({@link #tileState(int, boolean)}). With
   * {@code WRITE_SECURE_SETTINGS} only ({@code shellUsable == false}, {@code capable == true}) the
   * tile follows the live Global switch itself so ON ↔ OFF moves exactly as the Developer options
   * switch does: {@code monitor == 0} → {@link #TILE_ACTIVE}, {@code 1} → {@link #TILE_INACTIVE},
   * unset → {@link #TILE_INACTIVE}. No capability stays {@link #TILE_INACTIVE}.
   */
  public static int tileState(int verdict, boolean capable, boolean shellUsable, int monitor) {
    if (shellUsable) return tileState(verdict, capable);
    if (!capable) return TILE_INACTIVE;
    if (monitor == 0) return TILE_ACTIVE;
    return TILE_INACTIVE;
  }

  /**
   * v1.0.3: subtitle matching {@link #tileState(int, boolean, boolean, int)}. With a shell it is
   * the honest verdict subtitle ({@link #tileSubtitleKey(int, boolean)}). With
   * {@code WRITE_SECURE_SETTINGS} only it says honestly which switch moved: {@code 0} →
   * {@code tile_sub_global_off} ("감시 끔 · Global" — the Global switch, not a verified
   * ActivityManager lift), {@code 1} → {@code tile_sub_restricted}, unset →
   * {@code tile_sub_unknown}. Without any capability the permission-needed subtitle stays.
   */
  public static String tileSubtitleKey(
      int verdict, boolean capable, boolean shellUsable, int monitor) {
    if (shellUsable) return tileSubtitleKey(verdict, capable);
    if (!capable) return tileSubtitleKey(verdict, false);
    if (monitor == 1) return "tile_sub_restricted";
    if (monitor == 0) return "tile_sub_global_off";
    return "tile_sub_unknown";
  }

  /** v1.0.2: tap action constants for {@link #tileTapAction(boolean, boolean, boolean)}. */
  public static final int TILE_TAP_TOGGLE = 1;
  public static final int TILE_TAP_DIRECT = 2;
  public static final int TILE_TAP_OPEN = 3;

  /**
   * v1.0.2: what a Quick Settings tile tap should do for the next direction ({@code lift}) and the
   * capabilities PadGuard has right now. Pure Java so the whole matrix is pinned by the JVM tests:
   *
   * <ul>
   *   <li>{@code shellUsable} (su or Shizuku; with or without the write permission) →
   *       {@link #TILE_TAP_TOGGLE}: the background worker changes the switch, DeviceConfig and the
   *       real ActivityManager value, then verifies them;
   *   <li>{@code writePerm} only → {@link #TILE_TAP_DIRECT} in <b>both</b> directions: the tile
   *       flips the Global switch (0 ↔ 1) right where it is, verified by reading the value back,
   *       and never opens the app on success (v1.0.3, real-device feedback #17366 — the tile used
   *       to open the app for a lift request instead of moving the Developer options switch);
   *   <li>no capability → {@link #TILE_TAP_OPEN} (open the permission guide; nothing was changed).
   * </ul>
   */
  public static int tileTapAction(boolean lift, boolean writePerm, boolean shellUsable) {
    if (shellUsable) return TILE_TAP_TOGGLE;
    if (writePerm) return TILE_TAP_DIRECT;
    return TILE_TAP_OPEN;
  }

  /** Lang key of the big status label on the Guard tab. */
  public static String stateLabelKey(int verdict) {
    if (verdict == VERDICT_LIFTED) return "guard_state_lifted";
    if (verdict == VERDICT_RESTRICTED) return "guard_state_restricted";
    return "guard_state_unknown";
  }

  // ------------------------------------- v0.1.5 Guard screen <-> Quick Settings tile epoch

  /**
   * v0.1.5: process-wide stamp bumped every time PadGuard — the Guard screen or the Quick
   * Settings tile, which run in the same app process — writes the restriction or the
   * DeviceConfig sync mode. The screen remembers the epoch its shown state was read in
   * ({@code guardStateEpoch}) and compares it when the window regains focus (the Quick Settings
   * panel closed), when the Guard tab is selected and when the activity resumes: a tile tap that
   * happened while the screen was visible triggers one quiet re-read instead of leaving a stale
   * verdict on screen. Read-only probes never bump it, so a probe can never cause a re-read loop.
   */
  private static final java.util.concurrent.atomic.AtomicLong STATE_EPOCH =
      new java.util.concurrent.atomic.AtomicLong();

  /** Current state-change stamp (see {@link #bumpStateEpoch()}). */
  public static long stateEpoch() {
    return STATE_EPOCH.get();
  }

  /** Records that PadGuard changed the restriction / sync state (bumps {@link #stateEpoch()}). */
  public static void bumpStateEpoch() {
    STATE_EPOCH.incrementAndGet();
  }

  /**
   * True when a state read in {@code shownEpoch} is stale against {@code currentEpoch} — PadGuard
   * changed the state after that read, so the screen should quietly re-read it.
   */
  public static boolean stateStale(long shownEpoch, long currentEpoch) {
    return shownEpoch != currentEpoch;
  }
}
