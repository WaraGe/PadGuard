// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — Android layer of the child-process ("phantom process") limit control.
package dev.warage.padguard;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.quicksettings.TileService;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Android bridge between the UI / Quick Settings tile and {@link PhantomProcess} (pure Java).
 *
 * <p>Toggle strategy — honest and layered, never pretends (v1.0.1):
 *
 * <ol>
 *   <li><b>Global switch</b> {@code settings_enable_monitor_phantom_procs}: written directly with
 *       {@link Settings.Global#putString} ({@code "false"} = lift, {@code "true"} = limit on —
 *       v1.0.4, the string AOSP FeatureFlagUtils parses with Boolean.parseBoolean) when PadGuard
 *       holds {@code WRITE_SECURE_SETTINGS}, otherwise through a privileged shell
 *       ({@code settings put --user 0 global … false/true}).
 *   <li><b>DeviceConfig</b> {@code activity_manager max_phantom_processes} and the <b>real
 *       ActivityManager value</b> ({@code dumpsys activity settings}) are only reachable through a
 *       privileged shell: {@code su} (temporary root) or Shizuku (adb shell identity, no root).
 *       Lift writes 2147483647 and remembers the value read before (number or {@code null}) so
 *       "limit on" restores exactly that value ({@code put <previous>} or {@code delete} when the
 *       original was {@code null}).
 *   <li><b>Verification</b>: after every write the switch, the DeviceConfig value and the real
 *       ActivityManager value are read back. A lift is reported as success only when the real
 *       ActivityManager value reads unlimited — with only {@code WRITE_SECURE_SETTINGS} (no su, no
 *       Shizuku) the switch changes but the real value cannot be changed or verified, and PadGuard
 *       says so instead of claiming success. A value PadGuard itself wrote or cached is never
 *       used as a reading.
 * </ol>
 *
 * <p>Shizuku is optional: when it is not installed or its permission was not granted,
 * {@code ShizukuBridge.usable()} is false and the old {@code WRITE_SECURE_SETTINGS} / {@code su}
 * paths work exactly as before.
 *
 * <p>Every privileged call runs on a background thread at the call site; the tile uses its own
 * thread too, so the UI thread never blocks. Timeouts, denials and launch failures are classified
 * by {@link PhantomProcess#classify} and reported truthfully.
 *
 * <p>{@code device_config set_sync_disabled_for_tests} is never changed as a side effect of a
 * toggle: it is only read to show an honest status row and only changed by the explicit,
 * user-confirmed {@link #setSyncDisabled} call (or undone when PadGuard itself set it).
 */
final class PhantomGuard {
  private PhantomGuard() {}

  static final String PREFS = "ui";
  static final String KEY_ROOT_OK = "guard_root_ok";
  static final String KEY_ROOT_PROBED = "guard_root_probed";
  /** elapsedRealtime() of the probe: a stamp larger than now proves a reboot (temporary root lost). */
  static final String KEY_ROOT_ELAPSED = "guard_root_elapsed";
  /** Last DeviceConfig max_phantom_processes read through a privileged shell, trusted for the tile in the same boot. */
  static final String KEY_MAX_CACHE = "guard_max_cache";
  static final String KEY_MAX_ELAPSED = "guard_max_elapsed";
  /** v1.0.1: last real ActivityManager value ({@code dumpsys activity settings}) — a live read only. */
  static final String KEY_EFF_CACHE = "guard_eff_cache";
  /** v1.0.1: last read DeviceConfig sync mode. */
  static final String KEY_SYNC_CACHE = "guard_sync_cache";
  /** v0.0.3: Settings.Global boot_count stored next to each stamp — the authoritative boot check. */
  static final String KEY_ROOT_BOOT_COUNT = "guard_root_boot_count";
  static final String KEY_MAX_BOOT_COUNT = "guard_max_boot_count";
  /** True while PadGuard itself set DeviceConfig sync to persistent (restored on "limit on"). */
  static final String KEY_SYNC_SET_BY_APP = "guard_sync_set_by_app";
  /** v1.0.1: the DeviceConfig value read before PadGuard lifted the cap (for an exact restore). */
  static final String KEY_PREV_MAX_VALID = "guard_prev_max_valid";
  static final String KEY_PREV_MAX_VALUE = "guard_prev_max_value";
  /** v1.0.1: true once the permission guide card was shown while WRITE_SECURE_SETTINGS was missing. */
  static final String KEY_PERM_GUIDE_SHOWN = "guard_perm_guide_shown";
  /**
   * v1.0.4: cached persist.sys.fflag.override.settings_enable_monitor_phantom_procs property
   * value (read-only) + its same-boot stamp, shown honestly in the Service Doctor when set.
   */
  static final String KEY_FFLAG_OVERRIDE = "guard_fflag_override";
  static final String KEY_FFLAG_ELAPSED = "guard_fflag_elapsed";
  static final String KEY_FFLAG_BOOT_COUNT = "guard_fflag_boot_count";
  /** Longest fflag override property value kept for the Service Doctor note. */
  static final int FFLAG_VALUE_CHARS = 40;
  /** v0.0.4: last read-only ColorOS Athena (com.oplus.athena) status + its probe stamp. */
  static final String KEY_ATHENA_STATUS = "guard_athena_status";
  static final String KEY_ATHENA_ELAPSED = "guard_athena_elapsed";
  static final String KEY_ATHENA_BOOT_COUNT = "guard_athena_boot_count";
  /** The Athena status is re-probed through the shell at most this often when the tab is revisited. */
  static final long ATHENA_CACHE_MS = 10_000L;
  /** A cached privileged reading is trusted for the tile display for at most 24 h (same boot only). */
  static final long MAX_CACHE_TTL_MS = 24L * 60L * 60L * 1000L;
  /**
   * v0.0.5: bumped whenever the cached readings change (a toggle write, a negative root probe, a
   * fresh read). A read-only probe that started before the change compares its start epoch and
   * skips writing its now-stale reading, so the tile's panel-open probe cannot undo a tap's fresh
   * cache (tile concurrent probe vs. toggle).
   */
  private static final AtomicLong CACHE_EPOCH = new AtomicLong();

  /**
   * v0.0.6 audit: guards every cache mutation (epoch bump + SharedPreferences write) so the epoch
   * compare-and-set is atomic with the write. The v0.0.5 check-then-write still left a window:
   * a probe could pass the epoch check, a toggle could then write the new value, and the stale
   * probe would overwrite it on the next instruction.
   */
  private static final Object CACHE_LOCK = new Object();

  static final String METHOD_PERMISSION = "permission";
  static final String METHOD_ROOT = "root";
  /** v1.0.1: the privileged shell was a connected Shizuku service (adb shell identity, no root). */
  static final String METHOD_SHIZUKU = "shizuku";

  /** Result of one toggle attempt. */
  static final class ToggleResult {
    final boolean ok;
    final String method;
    final boolean deviceConfigOk;
    /** User-facing failure text (null on success). */
    final String detail;
    /** True when restoring the limit also undid PadGuard's own DeviceConfig sync block. */
    final boolean syncRestored;

    ToggleResult(boolean ok, String method, boolean deviceConfigOk, String detail) {
      this(ok, method, deviceConfigOk, detail, false);
    }

    ToggleResult(
        boolean ok, String method, boolean deviceConfigOk, String detail, boolean syncRestored) {
      this.ok = ok;
      this.method = method;
      this.deviceConfigOk = deviceConfigOk;
      this.detail = detail;
      this.syncRestored = syncRestored;
    }
  }

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  /**
   * The {@code Settings.Global} boot counter (no permission needed), or -1 when unreadable. The
   * elapsedRealtime stamp restarts at 0 on every boot, which is ambiguous for a probe taken right
   * after boot or early in the previous boot; the boot counter has no such ambiguity.
   */
  static int bootCount(Context c) {
    try {
      return Settings.Global.getInt(c.getContentResolver(), PhantomProcess.BOOT_COUNT_KEY, -1);
    } catch (Throwable t) {
      return -1;
    }
  }

  static boolean hasWritePermission(Context c) {
    try {
      return c.checkSelfPermission(PhantomProcess.PERMISSION) == PackageManager.PERMISSION_GRANTED;
    } catch (Throwable t) {
      return false;
    }
  }

  // ------------------------------------- v1.0.1 optional Shizuku (adb shell identity, no root)

  /** True while Shizuku is connected and PadGuard's Shizuku permission is granted. Never throws. */
  static boolean shizukuUsable(Context c) {
    try {
      return ShizukuBridge.usable();
    } catch (Throwable t) {
      return false;
    }
  }

  /** v1.0.1: true when a privileged shell (su or Shizuku) can run {@code device_config}/{@code dumpsys}. */
  static boolean shellUsable(Context c) {
    return rootCached(c) || shizukuUsable(c);
  }

  /**
   * v1.0.1: one privileged shell path — the cached {@code su} grant when it is alive, otherwise
   * Shizuku. Every command returns a {@link RootRunner.Result} (never throws).
   */
  private static final class Shell {
    final boolean shizuku;

    Shell(boolean shizuku) {
      this.shizuku = shizuku;
    }

    String method() {
      return shizuku ? METHOD_SHIZUKU : METHOD_ROOT;
    }

    RootRunner.Result run(String script) {
      if (shizuku) return ShizukuBridge.run(script, PhantomProcess.TIMEOUT_SEC);
      return new RootRunner().su(script, PhantomProcess.TIMEOUT_SEC);
    }
  }

  /** The privileged shell to use right now, or null when neither su nor Shizuku is usable. */
  private static Shell chooseShell(Context c) {
    if (rootCached(c)) return new Shell(false);
    if (shizukuUsable(c)) return new Shell(true);
    return null;
  }

  /**
   * True only while the cached su grant is still valid: temporary root is lost on a full reboot, so
   * a probe stamp from a previous boot (elapsedRealtime restarted) is not trusted.
   */
  static boolean rootCached(Context c) {
    try {
      SharedPreferences p = prefs(c);
      if (!SafePrefs.bool(p, KEY_ROOT_OK, false)) return false;
      return PhantomProcess.sameBoot(
          SafePrefs.number(p, KEY_ROOT_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_ROOT_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c));
    } catch (RuntimeException e) {
      return false;
    }
  }

  static boolean rootProbed(Context c) {
    try {
      return SafePrefs.bool(prefs(c), KEY_ROOT_PROBED, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  static void setRootState(Context c, boolean ok) {
    // v0.0.8 audit: BOTH directions take CACHE_LOCK and bump CACHE_EPOCH. A toggle's
    // setRootState(c, true) used to leave the epoch alone, so a read-only probe that started
    // before the toggle could still pass its epoch check afterwards and its negative branch
    // would wipe the root flag and DeviceConfig cache the toggle had just written. With the
    // bump, any probe started before a root-state change is stale by definition.
    synchronized (CACHE_LOCK) {
      try {
        SharedPreferences.Editor e =
            prefs(c)
                .edit()
                .putBoolean(KEY_ROOT_OK, ok)
                .putBoolean(KEY_ROOT_PROBED, true)
                .putLong(KEY_ROOT_ELAPSED, SystemClock.elapsedRealtime())
                .putInt(KEY_ROOT_BOOT_COUNT, bootCount(c));
        CACHE_EPOCH.incrementAndGet();
        if (!ok) {
          // v0.0.6: the epoch bump, the cache removal and apply() all happen under the same
          // lock, so a toggle's fresh cache written right after this block can never be erased
          // by a delayed apply() from this one.
          e.remove(KEY_MAX_CACHE).remove(KEY_EFF_CACHE).remove(KEY_SYNC_CACHE);
        }
        e.apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /**
   * v1.0.1: stores a <b>real</b> privileged reading (DeviceConfig value, real ActivityManager
   * value, sync mode) with a same-boot elapsed stamp. Only values read back from the device are
   * ever passed here — the intended value of a write is never cached as if it were a reading.
   */
  private static void setCachedReadings(Context c, long dcMax, long effMax, int sync) {
    synchronized (CACHE_LOCK) {
      try {
        CACHE_EPOCH.incrementAndGet();
        SharedPreferences.Editor e = prefs(c).edit();
        // v0.0.4: always stamp the probe time (even when a value is unknown) so the tile's
        // staleness check can tell a fresh probe from none; only known values are stored.
        e.putLong(KEY_MAX_ELAPSED, SystemClock.elapsedRealtime())
            .putInt(KEY_MAX_BOOT_COUNT, bootCount(c))
            .putInt(KEY_SYNC_CACHE, sync);
        if (dcMax >= 0) {
          e.putLong(KEY_MAX_CACHE, dcMax);
        } else {
          e.remove(KEY_MAX_CACHE);
        }
        if (effMax >= 0) {
          e.putLong(KEY_EFF_CACHE, effMax);
        } else {
          e.remove(KEY_EFF_CACHE);
        }
        e.apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /**
   * v0.0.8 audit: applies a read-only probe's successful reading (root flag + readings) only when
   * no toggle or other root-state change happened since the probe started — the epoch was captured
   * before su. The epoch check and the writes share one {@link #CACHE_LOCK} block, so a stale
   * probe can neither overwrite a toggle's fresh cache nor leave the root flag and the cached max
   * out of step. Returns true when the reading was applied.
   */
  static boolean setProbeStateIfEpoch(
      Context c, long dcMax, long effMax, int sync, long expectedEpoch) {
    synchronized (CACHE_LOCK) {
      if (CACHE_EPOCH.get() != expectedEpoch) return false;
      // Re-entrant lock: setRootState(true) and setCachedReadings each bump the epoch and write
      // while this outer CACHE_LOCK block is still held.
      setRootState(c, true);
      setCachedReadings(c, dcMax, effMax, sync);
      return true;
    }
  }

  /** v1.0.1: same stale-probe guard for a Shizuku reading (no su root flag involved). */
  static boolean setCachedReadingsIfEpoch(
      Context c, long dcMax, long effMax, int sync, long expectedEpoch) {
    synchronized (CACHE_LOCK) {
      if (CACHE_EPOCH.get() != expectedEpoch) return false;
      setCachedReadings(c, dcMax, effMax, sync);
      return true;
    }
  }

  /**
   * v0.0.7 audit: applies a read-only probe's negative root result only when no toggle changed the
   * cache since that probe started. A delayed "denied" reading from an old probe must not erase
   * the fresh root flag and cached readings a toggle just wrote. The epoch check and the
   * state/cache write share one {@link #CACHE_LOCK} block.
   */
  static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch) {
    synchronized (CACHE_LOCK) {
      if (CACHE_EPOCH.get() != expectedEpoch) return false;
      // Re-entrant lock: setRootState(false) bumps the epoch and drops the cache under this lock.
      setRootState(c, ok);
      return true;
    }
  }

  /** True when the cached privileged reading belongs to this boot and is younger than {@code maxAgeMs}. */
  private static boolean readingsFresh(Context c, long maxAgeMs) {
    try {
      SharedPreferences p = prefs(c);
      return PhantomProcess.cacheFresh(
          SafePrefs.number(p, KEY_MAX_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_MAX_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c),
          maxAgeMs);
    } catch (RuntimeException e) {
      return false;
    }
  }

  /**
   * Cached DeviceConfig max from the last real privileged probe, or -1 when absent, from a
   * previous boot, older than {@link #MAX_CACHE_TTL_MS}, or when no privileged shell is usable.
   * v1.0.1: the value is a cached <b>reading</b> (same boot, from su or Shizuku) — never the
   * intended result of a write.
   */
  static long cachedMax(Context c) {
    try {
      if (!shellUsable(c)) return -1;
      if (!readingsFresh(c, MAX_CACHE_TTL_MS)) return -1;
      return SafePrefs.number(prefs(c), KEY_MAX_CACHE, -1L);
    } catch (RuntimeException e) {
      return -1;
    }
  }

  /** v1.0.1: cached real ActivityManager value from the last probe, or -1 when none is valid. */
  static long cachedEffective(Context c) {
    try {
      if (!shellUsable(c)) return -1;
      if (!readingsFresh(c, MAX_CACHE_TTL_MS)) return -1;
      return SafePrefs.number(prefs(c), KEY_EFF_CACHE, -1L);
    } catch (RuntimeException e) {
      return -1;
    }
  }

  /** v1.0.1: cached DeviceConfig sync mode from the last probe, or {@link PhantomProcess#SYNC_UNKNOWN}. */
  static int cachedSync(Context c) {
    try {
      if (!shellUsable(c)) return PhantomProcess.SYNC_UNKNOWN;
      if (!readingsFresh(c, MAX_CACHE_TTL_MS)) return PhantomProcess.SYNC_UNKNOWN;
      return SafePrefs.integer(prefs(c), KEY_SYNC_CACHE, PhantomProcess.SYNC_UNKNOWN);
    } catch (RuntimeException e) {
      return PhantomProcess.SYNC_UNKNOWN;
    }
  }

  // ------------------------------------- v1.0.4 fflag override property (read-only)

  /**
   * v1.0.4: stores the fflag override property value read through the privileged shell, stamped
   * for the same boot. Never throws.
   */
  private static void setCachedFflag(Context c, String value) {
    try {
      prefs(c)
          .edit()
          .putString(KEY_FFLAG_OVERRIDE, value == null ? "" : value)
          .putLong(KEY_FFLAG_ELAPSED, SystemClock.elapsedRealtime())
          .putInt(KEY_FFLAG_BOOT_COUNT, bootCount(c))
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v1.0.4: the fflag override property value read in this boot and younger than
   * {@link #MAX_CACHE_TTL_MS}, or "" when it was never read, was empty, or the reading is stale.
   * Read-only: PadGuard never changes the property.
   */
  static String cachedFflagOverride(Context c) {
    try {
      SharedPreferences p = prefs(c);
      if (!PhantomProcess.cacheFresh(
          SafePrefs.number(p, KEY_FFLAG_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_FFLAG_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c),
          MAX_CACHE_TTL_MS)) {
        return "";
      }
      return SafePrefs.text(p, KEY_FFLAG_OVERRIDE, "");
    } catch (RuntimeException e) {
      return "";
    }
  }

  /**
   * v0.0.4: true when the last privileged probe (which also stamped the cache) belongs to this
   * boot and is younger than {@code maxAgeMs}. The Quick Settings tile uses this to know when to
   * re-probe after an external change (device_config put/delete done with ADB while the screen
   * was off) instead of trusting the cached value for up to 24 h.
   */
  static boolean maxCacheFresh(Context c, long maxAgeMs) {
    try {
      SharedPreferences p = prefs(c);
      return PhantomProcess.cacheFresh(
          SafePrefs.number(p, KEY_MAX_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_MAX_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c),
          maxAgeMs);
    } catch (RuntimeException e) {
      return false;
    }
  }

  // ------------------------------------- v1.0.1 DeviceConfig previous-value memory

  /** True when a DeviceConfig value was captured before PadGuard lifted the cap. */
  static boolean prevMaxValid(Context c) {
    try {
      return SafePrefs.bool(prefs(c), KEY_PREV_MAX_VALID, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  /** The captured previous DeviceConfig value ({@code -1} = it was {@code null}/unset), or -1 when none. */
  static long prevMaxValue(Context c) {
    try {
      return SafePrefs.number(prefs(c), KEY_PREV_MAX_VALUE, -1L);
    } catch (RuntimeException e) {
      return -1L;
    }
  }

  private static void savePrevMax(Context c, long value) {
    try {
      prefs(c)
          .edit()
          .putBoolean(KEY_PREV_MAX_VALID, true)
          .putLong(KEY_PREV_MAX_VALUE, value < 0 ? -1L : Math.min(value, (long) PhantomProcess.UNLIMITED_MAX))
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  private static void clearPrevMax(Context c) {
    try {
      prefs(c).edit().remove(KEY_PREV_MAX_VALID).remove(KEY_PREV_MAX_VALUE).apply();
    } catch (RuntimeException ignored) {
    }
  }

  // ------------------------------------- v1.0.1 permission guide lifecycle

  /** True when the permission guide card was shown while WRITE_SECURE_SETTINGS was missing. */
  static boolean permissionGuideShown(Context c) {
    try {
      return SafePrefs.bool(prefs(c), KEY_PERM_GUIDE_SHOWN, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  static void markPermissionGuideShown(Context c) {
    try {
      prefs(c).edit().putBoolean(KEY_PERM_GUIDE_SHOWN, true).apply();
    } catch (RuntimeException ignored) {
    }
  }

  static void clearPermissionGuideShown(Context c) {
    try {
      prefs(c).edit().remove(KEY_PERM_GUIDE_SHOWN).apply();
    } catch (RuntimeException ignored) {
    }
  }

  // ------------------------------------- ColorOS Athena fast freeze (read-only, v0.0.4)

  private static void setCachedAthena(Context c, int status) {
    try {
      prefs(c)
          .edit()
          .putInt(KEY_ATHENA_STATUS, status)
          .putLong(KEY_ATHENA_ELAPSED, SystemClock.elapsedRealtime())
          .putInt(KEY_ATHENA_BOOT_COUNT, bootCount(c))
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  /** True when the cached Athena status is from this boot and younger than {@code maxAgeMs}. */
  static boolean athenaCacheFresh(Context c, long maxAgeMs) {
    try {
      SharedPreferences p = prefs(c);
      return PhantomProcess.cacheFresh(
          SafePrefs.number(p, KEY_ATHENA_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_ATHENA_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c),
          maxAgeMs);
    } catch (RuntimeException e) {
      return false;
    }
  }

  /** Cached Athena status while it is fresh ({@link #ATHENA_CACHE_MS}), else unknown. */
  static int cachedAthena(Context c) {
    try {
      if (!athenaCacheFresh(c, ATHENA_CACHE_MS)) return PhantomProcess.ATHENA_UNKNOWN;
      int s = SafePrefs.integer(prefs(c), KEY_ATHENA_STATUS, PhantomProcess.ATHENA_UNKNOWN);
      return s == PhantomProcess.ATHENA_ENABLED || s == PhantomProcess.ATHENA_DISABLED
          ? s
          : PhantomProcess.ATHENA_UNKNOWN;
    } catch (RuntimeException e) {
      return PhantomProcess.ATHENA_UNKNOWN;
    }
  }

  /**
   * v0.0.4: read-only probe of ColorOS Athena fast freeze ({@code com.oplus.athena}) through the
   * privileged shell (su or Shizuku): {@code pm list packages -d} and {@code -e} only. PadGuard
   * NEVER enables or disables Athena — the disable/enable commands stay a manual clipboard copy.
   * Unknown when the shell refuses, times out, or the package is not listed at all (for example
   * on a non-ColorOS device). Run off the main thread.
   */
  static int probeAthena(Context c) {
    // v0.0.7: a negative result from this read-only probe is only applied when no toggle wrote
    // the cache while it was running (same epoch rule as readState).
    final long epochAtStart = CACHE_EPOCH.get();
    Shell shell = chooseShell(c);
    if (shell == null) {
      setCachedAthena(c, PhantomProcess.ATHENA_UNKNOWN);
      return PhantomProcess.ATHENA_UNKNOWN;
    }
    RootRunner.Result d = shell.run(PhantomProcess.athenaDisabledCommand());
    if (d == null || !d.ok()) {
      PhantomProcess.Outcome oc = classify(d);
      if (!shell.shizuku
          && (oc.status == PhantomProcess.OUT_DENIED
              || oc.status == PhantomProcess.OUT_LAUNCH_FAILED)) {
        setRootStateIfEpoch(c, false, epochAtStart);
      }
      setCachedAthena(c, PhantomProcess.ATHENA_UNKNOWN);
      return PhantomProcess.ATHENA_UNKNOWN;
    }
    if (PhantomProcess.athenaListContains(d.stdout, PhantomProcess.ATHENA_PKG)) {
      setCachedAthena(c, PhantomProcess.ATHENA_DISABLED);
      return PhantomProcess.ATHENA_DISABLED;
    }
    RootRunner.Result e = shell.run(PhantomProcess.athenaEnabledCommand());
    if (e == null || !e.ok()) {
      PhantomProcess.Outcome oe = classify(e);
      if (!shell.shizuku
          && (oe.status == PhantomProcess.OUT_DENIED
              || oe.status == PhantomProcess.OUT_LAUNCH_FAILED)) {
        setRootStateIfEpoch(c, false, epochAtStart);
      }
      setCachedAthena(c, PhantomProcess.ATHENA_UNKNOWN);
      return PhantomProcess.ATHENA_UNKNOWN;
    }
    int status = PhantomProcess.parseAthenaStatus(d.stdout, e.stdout);
    setCachedAthena(c, status);
    return status;
  }

  static boolean syncSetByApp(Context c) {
    try {
      return SafePrefs.bool(prefs(c), KEY_SYNC_SET_BY_APP, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  private static void setSyncSetByApp(Context c, boolean value) {
    try {
      prefs(c).edit().putBoolean(KEY_SYNC_SET_BY_APP, value).apply();
    } catch (RuntimeException ignored) {
    }
  }

  /** True when PadGuard can actually change the setting right now. */
  static boolean capable(Context c) {
    return hasWritePermission(c) || rootCached(c) || shizukuUsable(c);
  }

  /** Reads the raw Settings.Global monitor string ({@code "false"}/{@code "true"}/legacy {@code "0"}/{@code "1"}), or null. */
  static String readMonitorString(Context c) {
    try {
      return Settings.Global.getString(c.getContentResolver(), PhantomProcess.KEY_MONITOR);
    } catch (Throwable t) {
      return null;
    }
  }

  /**
   * Reads the Settings.Global value directly (reading it needs no permission). v1.0.4: string
   * first — {@code "false"} → 0, {@code "true"} → 1 and the legacy {@code "0"}/{@code "1"}
   * all parse correctly through {@link PhantomProcess#parseSettingValue(String)}.
   */
  static int readMonitorValue(Context c) {
    return PhantomProcess.parseSettingValue(readMonitorString(c));
  }

  /**
   * Fast state for the tile: the live Global switch plus the last <b>real</b> privileged reading
   * of this boot (same-boot, at most {@link #MAX_CACHE_TTL_MS} old; never a value PadGuard only
   * intended to write). Without su/Shizuku the real ActivityManager value is unknown, so a switch
   * of 0 reads as {@link PhantomProcess#VERDICT_UNKNOWN} — never as a verified lift.
   */
  static PhantomProcess.State readQuickState(Context c) {
    return PhantomProcess.evaluateFull(
        readMonitorValue(c), cachedMax(c), cachedEffective(c), cachedSync(c));
  }

  /** Outcome of one privileged reading probe. */
  private static final class Probe {
    long dc = -1;
    long eff = -1;
    int sync = PhantomProcess.SYNC_UNKNOWN;
    /** v1.0.4: persist.sys.fflag.override… property value ("" when empty or not read). */
    String fflag = "";
    boolean ok;
    RootRunner.Result failure;
  }

  /**
   * Reads the DeviceConfig override, the real ActivityManager value and the sync mode through one
   * privileged shell. Never guesses: a command that fails leaves its value at -1 / UNKNOWN.
   * v1.0.4: also reads the read-only fflag override property ({@code getprop}) and caches it for
   * the Service Doctor note.
   */
  private static Probe probe(Context c, Shell shell) {
    Probe p = new Probe();
    RootRunner.Result g = shell.run(PhantomProcess.deviceConfigReadCommand());
    RootRunner.Result d = shell.run(PhantomProcess.suDumpsysMaxCommand());
    if (g != null && g.ok()) {
      p.ok = true;
      p.dc = PhantomProcess.parseMaxPhantom(g.stdout);
    }
    if (d != null && d.ok()) {
      p.ok = true;
      long e = PhantomProcess.parseDumpsysMax(d.stdout);
      if (e >= 0) p.eff = e;
    }
    // v1.0.4: read-only reference property — FeatureFlagUtils falls back to it when
    // Settings.Global is empty. Cached honestly for the Service Doctor note.
    RootRunner.Result f = shell.run(PhantomProcess.fflagPropReadCommand());
    if (f != null && f.ok()) {
      p.fflag = PhantomProcess.oneLine(f.stdout, FFLAG_VALUE_CHARS);
      setCachedFflag(c, p.fflag);
    }
    if (!p.ok) {
      p.failure = (g != null && !g.ok()) ? g : d;
      return p;
    }
    p.sync = readSync(shell, Build.VERSION.SDK_INT);
    return p;
  }

  /**
   * Full state for the app screen. With {@code probeDeviceConfig} true it reads the DeviceConfig
   * value, the real ActivityManager value ({@code dumpsys activity settings}) and the sync mode
   * through su (when the cached su grant is alive) or Shizuku, and stores those live readings for
   * the tile. Without a privileged shell the privileged values stay unknown and the verdict comes
   * from the live Global switch only. Run this off the main thread.
   */
  static PhantomProcess.State readState(Context c, boolean probeDeviceConfig) {
    int monitor = readMonitorValue(c);
    long dc = -1;
    long eff = -1;
    int sync = PhantomProcess.SYNC_UNKNOWN;
    if (probeDeviceConfig) {
      // v0.0.5: an epoch captured before the probe lets it notice that a toggle wrote the cache
      // while it was reading; its reading is stale then and must not overwrite the fresh value.
      final long epochAtStart = CACHE_EPOCH.get();
      Shell shell = chooseShell(c);
      if (shell != null) {
        Probe p = probe(c, shell);
        if (p.ok) {
          dc = p.dc;
          eff = p.eff;
          sync = p.sync;
          if (shell.shizuku) {
            setCachedReadingsIfEpoch(c, dc, eff, sync, epochAtStart);
          } else {
            setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);
          }
        } else if (!shell.shizuku) {
          PhantomProcess.Outcome oc = classify(p.failure);
          if (oc.status == PhantomProcess.OUT_DENIED
              || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
            // v0.0.7: stale-probe guard on the negative branch too — a toggle that wrote a fresh
            // root flag/cache while this probe ran wins over this old reading.
            setRootStateIfEpoch(c, false, epochAtStart);
            // su is gone: fall back to Shizuku for this same read when it is usable.
            if (shizukuUsable(c)) {
              Probe q = probe(c, new Shell(true));
              if (q.ok) {
                dc = q.dc;
                eff = q.eff;
                sync = q.sync;
                setCachedReadingsIfEpoch(c, dc, eff, sync, epochAtStart);
              }
            }
          }
          // A timeout leaves the cached root flag untouched and the values unknown — never a guess.
        }
      }
    } else {
      dc = cachedMax(c);
      eff = cachedEffective(c);
      sync = cachedSync(c);
    }
    return PhantomProcess.evaluateFull(monitor, dc, eff, sync);
  }

  /**
   * Reads the DeviceConfig sync mode with the command this Android version supports: Android 13+
   * (API 33) asks {@code get_sync_disabled_for_tests} (persistent / until_reboot / none) and
   * falls back to the Android 12 boolean {@code is_sync_disabled_for_tests} (true / false) if it
   * does not answer; Android 12 asks only the boolean. Unknown when neither answers.
   */
  static int readSync(Shell shell, int sdkInt) {
    if (sdkInt >= 33) {
      RootRunner.Result g = shell.run(PhantomProcess.syncReadCommand());
      if (g != null && g.ok()) {
        int s = PhantomProcess.parseSyncDisabled(g.stdout);
        if (s != PhantomProcess.SYNC_UNKNOWN) return s;
      }
    }
    RootRunner.Result b = shell.run(PhantomProcess.syncReadLegacyCommand());
    if (b != null && b.ok()) {
      return PhantomProcess.parseSyncDisabled(b.stdout);
    }
    return PhantomProcess.SYNC_UNKNOWN;
  }

  /** v0.0.x su-form kept for callers/tests that pass a {@link RootRunner} explicitly. */
  static int readSync(RootRunner root, int sdkInt) {
    if (sdkInt >= 33) {
      RootRunner.Result g = root.su(PhantomProcess.syncReadCommand(), PhantomProcess.TIMEOUT_SEC);
      if (g.ok()) {
        int s = PhantomProcess.parseSyncDisabled(g.stdout);
        if (s != PhantomProcess.SYNC_UNKNOWN) return s;
      }
    }
    RootRunner.Result b =
        root.su(PhantomProcess.syncReadLegacyCommand(), PhantomProcess.TIMEOUT_SEC);
    if (b.ok()) {
      return PhantomProcess.parseSyncDisabled(b.stdout);
    }
    return PhantomProcess.SYNC_UNKNOWN;
  }

  static PhantomProcess.Outcome classify(RootRunner.Result r) {
    if (r == null) return PhantomProcess.classify(false, false, -1, "", "");
    return PhantomProcess.classify(r.launched, r.timedOut, r.exitCode, r.stdout, r.stderr);
  }

  /**
   * Changes the restriction: {@code lift} true = 0 / unlimited, false = 1 / default 32. Must be
   * called on a background thread (su/Shizuku may take seconds; an 8-second timeout per command).
   *
   * <p>v1.0.1: the Global switch is written first (directly with {@code WRITE_SECURE_SETTINGS},
   * else through the shell), then DeviceConfig through su/Shizuku — lift writes 2147483647 and
   * remembers the value read before; "limit on" puts that value back (or deletes the key when the
   * original was {@code null}). Success is reported only after reading the DeviceConfig value and
   * the real ActivityManager value back and confirming the requested direction with
   * {@link PhantomProcess#evaluateFull}. With the Global permission only (no su, no Shizuku) a
   * lift changes the switch but cannot change or verify the real value — it returns an honest
   * failure detail saying so.
   */
  static ToggleResult toggle(Context c, boolean lift) {
    final boolean writePerm = hasWritePermission(c);
    Shell shell = chooseShell(c);
    final String method =
        writePerm
            ? METHOD_PERMISSION
            : (shell == null ? METHOD_PERMISSION : shell.method());
    final String wantStr = PhantomProcess.settingsStringFor(lift);

    // 1) Global switch — v1.0.4: write the "false"/"true" string FeatureFlagUtils parses.
    if (writePerm) {
      try {
        boolean put = Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, wantStr);
        if (put) PhantomProcess.bumpStateEpoch();
      } catch (Throwable t) {
        String msg = t.getMessage() == null ? t.toString() : t.getMessage();
        msg = PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);
        return new ToggleResult(false, METHOD_PERMISSION, false, Lang.f("guard_err_failed", msg));
      }
    } else if (shell != null) {
      RootRunner.Result r = shell.run(PhantomProcess.settingsPutCommand(lift));
      PhantomProcess.Outcome oc = classify(r);
      if (!oc.ok()) {
        if (oc.status == PhantomProcess.OUT_DENIED
            || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
          if (!shell.shizuku) {
            setRootState(c, false);
            if (shizukuUsable(c)) {
              // su is gone — retry this toggle through Shizuku once.
              Shell alt = new Shell(true);
              RootRunner.Result r2 = alt.run(PhantomProcess.settingsPutCommand(lift));
              PhantomProcess.Outcome oc2 = classify(r2);
              if (oc2.ok()) {
                shell = alt;
              } else {
                return new ToggleResult(false, METHOD_SHIZUKU, false, describe(oc2, r2));
              }
            } else {
              return new ToggleResult(false, METHOD_ROOT, false, describe(oc, r));
            }
          } else {
            return new ToggleResult(false, METHOD_SHIZUKU, false, describe(oc, r));
          }
        } else {
          return new ToggleResult(false, shell.method(), false, describe(oc, r));
        }
      } else if (!shell.shizuku) {
        setRootState(c, true);
      }
      // v0.1.5: a write that exited 0 may have changed the verdict — bump the process-wide state
      // epoch so the Guard screen re-reads when it regains focus.
      PhantomProcess.bumpStateEpoch();
    } else {
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_perm"));
    }
    boolean settingOk = wantStr.equalsIgnoreCase(readMonitorString(c));

    // 2) DeviceConfig + real ActivityManager value through the privileged shell
    boolean deviceConfigOk = false;
    PhantomProcess.State after;
    if (shell != null) {
      if (lift) {
        // Remember the value that was there before the lift (only while it is not already unlimited).
        RootRunner.Result g = shell.run(PhantomProcess.deviceConfigReadCommand());
        long cur = g != null && g.ok() ? PhantomProcess.parsePreviousMax(g.stdout) : -2;
        if (cur != -2 && cur < PhantomProcess.UNLIMITED_THRESHOLD) {
          savePrevMax(c, cur);
        }
      }
      final String dcCmd =
          lift
              ? PhantomProcess.deviceConfigCommand(true)
              : PhantomProcess.deviceConfigRestoreCommand(prevMaxValue(c));
      RootRunner.Result r2 = shell.run(dcCmd);
      deviceConfigOk = r2 != null && r2.ok();
      if (deviceConfigOk && !shell.shizuku) setRootState(c, true);
      // v1.0.7: the settings and DeviceConfig writes are two commands — bump after the second one
      // so a Guard quiet re-read that started between them is recognised as stale.
      PhantomProcess.bumpStateEpoch();

      // Turning the limit back on also undoes a DeviceConfig sync block PadGuard itself applied.
      // A sync block the user set by hand (not through PadGuard) is left alone.
      boolean syncRestored = restoreOwnSyncIfNeeded(c, lift, shell);
      if (syncRestored) PhantomProcess.bumpStateEpoch();

      // 3) Read everything back from the device and judge only from those live readings.
      final long readEpoch = CACHE_EPOCH.get();
      Probe p = probe(c, shell);
      if (p.ok) {
        if (shell.shizuku) {
          setCachedReadingsIfEpoch(c, p.dc, p.eff, p.sync, readEpoch);
        } else {
          setProbeStateIfEpoch(c, p.dc, p.eff, p.sync, readEpoch);
        }
        after = PhantomProcess.evaluateFull(readMonitorValue(c), p.dc, p.eff, p.sync);
      } else {
        after = PhantomProcess.evaluateFull(readMonitorValue(c), -1, -1, PhantomProcess.SYNC_UNKNOWN);
      }
      if (settingOk && directionConfirmed(after, lift)) {
        if (!lift) clearPrevMax(c);
        return new ToggleResult(true, method, deviceConfigOk, null, syncRestored);
      }
      // Honest reason: switch changed but the real ActivityManager value did not follow.
      String why =
          after != null && after.effectiveKnown() && !PhantomProcess.reached(after, lift)
              ? Lang.f("guard_err_effective", after.effectiveMax)
              : Lang.t("guard_err_verify");
      return new ToggleResult(false, method, deviceConfigOk, why, syncRestored);
    }

    // ADB permission only: the Global switch is written, the real ActivityManager value is out of
    // reach. Restricting is verified by the switch itself (1 = monitoring on); a lift is never
    // claimed — the caller shows the honest "Shizuku or temporary root needed" explanation.
    after =
        PhantomProcess.evaluateFull(
            readMonitorValue(c), cachedMax(c), cachedEffective(c), cachedSync(c));
    if (!lift && settingOk && PhantomProcess.reached(after, false)) {
      return new ToggleResult(true, METHOD_PERMISSION, false, null);
    }
    if (lift) {
      return new ToggleResult(
          false,
          METHOD_PERMISSION,
          false,
          settingOk ? Lang.t("guard_err_lift_need_shell") : Lang.t("guard_err_verify"));
    }
    return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_verify"));
  }

  /** True only when the state is a verified lift (real ActivityManager value unlimited). */
  private static boolean liftVerified(PhantomProcess.State st) {
    return st != null && st.verdict == PhantomProcess.VERDICT_LIFTED && st.effectiveKnown();
  }

  /** The requested direction confirmed by live readings: verified lift, or restricted. */
  private static boolean directionConfirmed(PhantomProcess.State st, boolean lift) {
    if (lift) return liftVerified(st);
    return PhantomProcess.reached(st, false);
  }

  /**
   * Restores the DeviceConfig sync block to {@code none} when turning the limit back on and
   * PadGuard itself applied that block ({@code guard_sync_set_by_app}). Best effort: if the shell
   * is not available the flag stays set and the notice does not claim it was restored. Always runs
   * on a background thread.
   */
  private static boolean restoreOwnSyncIfNeeded(Context c, boolean lift, Shell shell) {
    if (lift || !syncSetByApp(c)) return false;
    if (shell == null) return false;
    RootRunner.Result res = shell.run(PhantomProcess.syncRestoreCommand());
    if (res != null && res.ok()) {
      setSyncSetByApp(c, false);
      return true;
    }
    return false;
  }

  /**
   * Applies the explicit DeviceConfig sync change the user confirmed: persistent (block GMS from
   * resetting local DeviceConfig overrides) or none (restore the device default). Verified by
   * re-reading the mode. Runs on a background thread (su or Shizuku with an 8-second timeout).
   */
  static ToggleResult setSyncDisabled(Context c, boolean persist) {
    Shell shell = chooseShell(c);
    if (shell == null) {
      return new ToggleResult(false, METHOD_ROOT, false, Lang.t("guard_err_perm"));
    }
    RootRunner.Result r = shell.run(PhantomProcess.syncCommand(persist));
    PhantomProcess.Outcome oc = classify(r);
    if (!oc.ok()) {
      if (!shell.shizuku
          && (oc.status == PhantomProcess.OUT_DENIED
              || oc.status == PhantomProcess.OUT_LAUNCH_FAILED)) {
        setRootState(c, false);
      }
      return new ToggleResult(false, shell.method(), false, describe(oc, r));
    }
    if (!shell.shizuku) setRootState(c, true);
    // v0.1.5: the sync command exited 0 — the mode may have changed; stamp the state epoch.
    PhantomProcess.bumpStateEpoch();
    // v0.0.3: remember a persist command that exited 0 even if the re-read could not prove it, so
    // a later "limit on" can still undo the block; a restore only clears the flag once verified.
    if (persist) setSyncSetByApp(c, true);
    int after = readSync(shell, Build.VERSION.SDK_INT);
    if (!PhantomProcess.syncReached(after, persist)) {
      return new ToggleResult(false, shell.method(), false, Lang.t("guard_err_verify"));
    }
    if (!persist) setSyncSetByApp(c, false);
    return new ToggleResult(true, shell.method(), false, null);
  }

  /**
   * The WRITE_SECURE_SETTINGS path only (never falls back to su/Shizuku). The Quick Settings tile
   * calls this on its main thread because a Settings.Global write is a quick binder call — a
   * failed write returns honestly and the tile opens the app guide instead of blocking on a shell.
   *
   * <p>v1.0.1: the verdict is judged from the live Global switch plus the last <b>real</b>
   * privileged reading of this boot (never from a value PadGuard intended to write). A lift with
   * only the Global permission stays unverified and returns an honest failure.
   *
   * <p>v1.0.3 (real-device feedback #17366 — the tile opened the app instead of moving the switch):
   * the write is verified by reading the value back in <b>both</b> directions — 0 (lift) and 1
   * (limit on) — so an actual match is success. The ActivityManager value stays out of reach
   * without a shell, which the app's own 3-source status card keeps showing honestly — the tile
   * itself just moves the switch ON ↔ OFF.
   *
   * <p>v1.0.4 (real-device feedback #17503 · #17508 — the Developer options switch never moved):
   * AOSP {@code FeatureFlagUtils.isEnabled()} reads this Global value as a string and parses it
   * with {@code Boolean.parseBoolean()}, where BOTH {@code "0"} and {@code "1"} are false. PadGuard
   * now writes the string {@code "false"} (lift — Developer options switch ON) or {@code "true"}
   * (limit on — switch OFF) and verifies the stored string itself by reading it back with
   * {@code Settings.Global.getString} (v1.0.4: `put && want.equalsIgnoreCase(after)`) instead of
   * trusting an int read-back that accepted a legacy "0"/"1".
   */
  static ToggleResult toggleDirect(Context c, boolean lift) {
    String want = PhantomProcess.settingsStringFor(lift);
    if (!hasWritePermission(c)) {
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_perm"));
    }
    try {
      boolean put = Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want);
      String after = readMonitorString(c);
      // v0.1.5: the ADB-direct write landed (the path the Quick Settings tile uses) — bump the
      // shared state epoch so the Guard screen re-reads its verdict when it regains focus.
      if (put) PhantomProcess.bumpStateEpoch();
      if (put && want.equalsIgnoreCase(after)) {
        return new ToggleResult(true, METHOD_PERMISSION, false, null);
      }
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_verify"));
    } catch (Throwable t) {
      String msg = t.getMessage() == null ? t.toString() : t.getMessage();
      // v0.1.4: an exception message is folded onto one bounded line like shell output, so a
      // control character or line break can never garble the problem callout.
      msg = PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.f("guard_err_failed", msg));
    }
  }

  /**
   * v1.0.3: reads the Global switch back as an int — v1.0.4: {@code Settings.Global.getString}
   * first through {@link #readMonitorValue(Context)} so {@code "false"} → 0, {@code "true"} → 1
   * and the legacy {@code "0"}/{@code "1"} all read correctly, with {@code Settings.Global.getInt}
   * only as a fallback when the string is missing or unreadable. Returns {@link
   * PhantomProcess#MONITOR_UNSET} when unset.
   */
  static int readMonitorInt(Context c) {
    int v = readMonitorValue(c);
    if (v == 0 || v == 1) return v;
    try {
      int iv =
          Settings.Global.getInt(
              c.getContentResolver(), PhantomProcess.KEY_MONITOR, PhantomProcess.MONITOR_UNSET);
      if (iv == 0 || iv == 1) return iv;
    } catch (Throwable ignored) {
    }
    return PhantomProcess.MONITOR_UNSET;
  }

  private static String describe(PhantomProcess.Outcome oc, RootRunner.Result r) {
    switch (oc.status) {
      case PhantomProcess.OUT_DENIED:
        return Lang.t("guard_err_denied");
      case PhantomProcess.OUT_TIMEOUT:
        return Lang.t("guard_err_timeout");
      case PhantomProcess.OUT_LAUNCH_FAILED:
        return Lang.t("guard_err_launch");
      default:
        String detail = r == null ? oc.detail : r.failureDetail();
        return Lang.f("guard_err_failed", detail == null || detail.isEmpty() ? ("exit " + (r == null ? -1 : r.exitCode)) : detail);
    }
  }

  // ------------------------------------- v0.1.14 state change detection + local history

  /** Last state the user confirmed/set (encoded {@link GuardHistory.Known}). */
  static final String KEY_LAST_KNOWN = "guard_last_known";
  /** Epoch ms when that state was confirmed/set (the Guard card's lastChangedAt). */
  static final String KEY_LAST_CHANGED = "guard_last_changed_at";
  /** Bounded local log of recent state changes, newest first (numbers only). */
  static final String KEY_HISTORY = "guard_history";
  /** The pending "state changed" banner (encoded {@link GuardHistory.Drift}), cleared on re-apply/dismiss. */
  static final String KEY_DRIFT = "guard_drift";
  /** PC terminal format chosen for the ADB copy commands (CMD / PowerShell / Shell). */
  static final String KEY_ADB_SHELL = "guard_adb_shell";

  /** Serializes the history read-modify-write against a tile tap and a screen read. */
  private static final Object HISTORY_LOCK = new Object();

  /** Stored last known/confirmed state, or null when none was recorded yet. */
  static GuardHistory.Known lastKnown(Context c) {
    try {
      return GuardHistory.decodeKnown(SafePrefs.text(prefs(c), KEY_LAST_KNOWN, ""));
    } catch (RuntimeException e) {
      return null;
    }
  }

  /** Epoch ms of the last known/confirmed state (0 when none). */
  static long lastChangedAt(Context c) {
    try {
      long ms = SafePrefs.number(prefs(c), KEY_LAST_CHANGED, 0L);
      return ms > 0 ? Math.min(ms, GuardHistory.MAX_AT_MS) : 0L;
    } catch (RuntimeException e) {
      return 0L;
    }
  }

  /** Decoded history, newest first (malformed lines skipped, at most MAX_ENTRIES). */
  static java.util.List<GuardHistory.Entry> history(Context c) {
    try {
      return GuardHistory.entries(SafePrefs.text(prefs(c), KEY_HISTORY, ""));
    } catch (RuntimeException e) {
      return new java.util.ArrayList<>();
    }
  }

  /** Clears only the local change log; the last known state (and detection) stays. */
  static void clearHistory(Context c) {
    synchronized (HISTORY_LOCK) {
      try {
        prefs(c).edit().remove(KEY_HISTORY).apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /** The pending state-change banner, or null. */
  static GuardHistory.Drift pendingDrift(Context c) {
    try {
      return GuardHistory.decodeDrift(SafePrefs.text(prefs(c), KEY_DRIFT, ""));
    } catch (RuntimeException e) {
      return null;
    }
  }

  /** Hides the pending state-change banner (the state itself is not changed). */
  static void dismissDrift(Context c) {
    synchronized (HISTORY_LOCK) {
      try {
        prefs(c).edit().remove(KEY_DRIFT).apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /** PC terminal format stored for the ADB copy commands (default {@link PhantomProcess#SHELL_CMD}). */
  static int adbShellKind(Context c) {
    try {
      return PhantomProcess.normalizeShell(
          SafePrefs.integer(prefs(c), KEY_ADB_SHELL, PhantomProcess.SHELL_CMD));
    } catch (RuntimeException e) {
      return PhantomProcess.SHELL_CMD;
    }
  }

  static void setAdbShellKind(Context c, int kind) {
    try {
      prefs(c).edit().putInt(KEY_ADB_SHELL, PhantomProcess.normalizeShell(kind)).apply();
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.1.14: called after every successful Guard read (app open, onResume, tab select, re-check).
   * Compares the fresh state with the stored last known/confirmed state:
   *
   * <ul>
   *   <li>first read ever → remembers it as the known state (no alert);
   *   <li>same state → nothing (a banner whose old state is back on clears itself);
   *   <li>different state → appends a {@link GuardHistory#KIND_DETECTED} entry to the bounded
   *       history, stores the alert banner (drift) and moves the known state to the fresh one, so
   *       the same difference is reported once.
   * </ul>
   *
   * Only numbers are stored. Runs under one lock so a Quick Settings tile tap and a screen read
   * cannot interleave a read-modify-write of the history.
   */
  static void onStateRead(Context c, PhantomProcess.State cur) {
    if (c == null || cur == null) return;
    synchronized (HISTORY_LOCK) {
      try {
        SharedPreferences p = prefs(c);
        GuardHistory.Known known = GuardHistory.decodeKnown(SafePrefs.text(p, KEY_LAST_KNOWN, ""));
        int boot = bootCount(c);
        long now = System.currentTimeMillis();
        GuardHistory.Obs obs = GuardHistory.observe(known, cur, boot, now);
        if (obs.first) {
          GuardHistory.Known fresh = GuardHistory.knownOf(cur, boot, now, GuardHistory.KIND_NONE);
          if (fresh != null) {
            p.edit()
                .putString(KEY_LAST_KNOWN, fresh.encode())
                .putLong(KEY_LAST_CHANGED, now)
                .apply();
          }
          return;
        }
        if (obs.changed && obs.entry != null && obs.drift != null) {
          String hist = GuardHistory.appendEntry(SafePrefs.text(p, KEY_HISTORY, ""), obs.entry);
          GuardHistory.Known fresh = GuardHistory.knownOf(cur, boot, now, GuardHistory.KIND_NONE);
          SharedPreferences.Editor e =
              p.edit()
                  .putString(KEY_HISTORY, hist)
                  .putString(KEY_DRIFT, obs.drift.encode())
                  .putLong(KEY_LAST_CHANGED, now);
          if (fresh != null) e.putString(KEY_LAST_KNOWN, fresh.encode());
          e.apply();
          return;
        }
        GuardHistory.Drift d = GuardHistory.decodeDrift(SafePrefs.text(p, KEY_DRIFT, ""));
        if (d != null && d.matchesFrom(cur)) {
          p.edit().remove(KEY_DRIFT).apply();
        }
      } catch (RuntimeException ignored) {
      }
    }
  }

  /**
   * v0.1.14: records a change PadGuard itself made (in-app toggle, DeviceConfig sync change or
   * Quick Settings tile tap) as a history entry, moves the known state to {@code after} and
   * clears any pending drift banner (a deliberate change supersedes an old alert).
   */
  static void recordManual(
      Context c, int kind, PhantomProcess.State before, PhantomProcess.State after) {
    if (c == null || after == null) return;
    synchronized (HISTORY_LOCK) {
      try {
        SharedPreferences p = prefs(c);
        long now = System.currentTimeMillis();
        int boot = bootCount(c);
        GuardHistory.Entry e = GuardHistory.entry(now, kind, before, after);
        if (e == null) return;
        String hist = GuardHistory.appendEntry(SafePrefs.text(p, KEY_HISTORY, ""), e);
        GuardHistory.Known fresh = GuardHistory.knownOf(after, boot, now, kind);
        SharedPreferences.Editor ed =
            p.edit()
                .putString(KEY_HISTORY, hist)
                .putLong(KEY_LAST_CHANGED, now)
                .remove(KEY_DRIFT);
        if (fresh != null) ed.putString(KEY_LAST_KNOWN, fresh.encode());
        ed.apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /**
   * v0.1.14: cheap check used on resume from the other tabs (no su): reads only the global
   * monitor switch and reports true when it differs from the last known state's switch — the
   * reboot / GMS sync flip PadGuard is looking for. Callers then run the full quiet read.
   */
  static boolean monitorDrifted(Context c) {
    if (c == null) return false;
    GuardHistory.Known known = lastKnown(c);
    if (known == null) return false;
    return readMonitorValue(c) != known.monitor;
  }

  /** Asks the system to call {@link PhantomTileService#onStartListening()} again. */
  static void refreshTile(Context c) {
    try {
      TileService.requestListeningState(c, new ComponentName(c, PhantomTileService.class));
    } catch (Throwable ignored) {
    }
  }
}
