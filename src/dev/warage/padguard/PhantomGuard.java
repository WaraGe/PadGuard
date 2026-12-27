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
 * <p>Toggle strategy — honest and layered, never pretends:
 *
 * <ol>
 *   <li>If PadGuard holds {@code WRITE_SECURE_SETTINGS} (granted once via ADB) the global setting
 *       is written directly with {@link Settings.Global#putInt} — no root needed — and the value
 *       is re-read to verify it actually changed.
 *   <li>Otherwise, if {@code su} (temporary root) answers, the same setting is written through
 *       {@code settings put global …} plus the DeviceConfig {@code max_phantom_processes} value,
 *       both with a timeout; the value is re-read to verify.
 *   <li>Otherwise nothing is changed and the caller shows "permission needed (ADB or root)".
 * </ol>
 *
 * <p>Every su call runs on a background thread at the call site; the tile uses its own thread too,
 * so the UI thread never blocks. Timeouts, denials and launch failures are classified by
 * {@link PhantomProcess#classify} and reported truthfully.
 *
 * <p>v0.0.2: the su probe also reads {@code device_config get_sync_disabled_for_tests} (falling
 * back to the Android 12 boolean) and caches the DeviceConfig value with an elapsedRealtime stamp
 * so a full reboot invalidates both the cached su grant and the cached value. The sync block is
 * only changed by the explicit, user-confirmed {@link #setSyncDisabled} call.
 */
final class PhantomGuard {
  private PhantomGuard() {}

  static final String PREFS = "ui";
  static final String KEY_ROOT_OK = "guard_root_ok";
  static final String KEY_ROOT_PROBED = "guard_root_probed";
  /** elapsedRealtime() of the probe: a stamp larger than now proves a reboot (temporary root lost). */
  static final String KEY_ROOT_ELAPSED = "guard_root_elapsed";
  /** Last DeviceConfig max_phantom_processes read through su, trusted for the tile in the same boot. */
  static final String KEY_MAX_CACHE = "guard_max_cache";
  static final String KEY_MAX_ELAPSED = "guard_max_elapsed";
  /** v0.0.3: Settings.Global boot_count stored next to each stamp — the authoritative boot check. */
  static final String KEY_ROOT_BOOT_COUNT = "guard_root_boot_count";
  static final String KEY_MAX_BOOT_COUNT = "guard_max_boot_count";
  /** True while PadGuard itself set DeviceConfig sync to persistent (restored on "limit on"). */
  static final String KEY_SYNC_SET_BY_APP = "guard_sync_set_by_app";
  /** v0.0.4: last read-only ColorOS Athena (com.oplus.athena) status + its probe stamp. */
  static final String KEY_ATHENA_STATUS = "guard_athena_status";
  static final String KEY_ATHENA_ELAPSED = "guard_athena_elapsed";
  static final String KEY_ATHENA_BOOT_COUNT = "guard_athena_boot_count";
  /** The Athena status is re-probed through su at most this often when the tab is revisited. */
  static final long ATHENA_CACHE_MS = 10_000L;
  /** A cached DeviceConfig value is trusted for the tile display for at most 24 h. */
  static final long MAX_CACHE_TTL_MS = 24L * 60L * 60L * 1000L;
  /**
   * v0.0.5: bumped whenever the cached DeviceConfig value changes (a toggle write, a negative root
   * probe). A read-only probe that started before the change compares its start epoch and skips
   * writing its now-stale reading, so the tile's panel-open probe cannot undo a tap's fresh cache
   * (tile concurrent probe vs. toggle).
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
          e.remove(KEY_MAX_CACHE).remove(KEY_MAX_ELAPSED).remove(KEY_MAX_BOOT_COUNT);
        }
        e.apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /** Remembers the DeviceConfig value the full probe just read (for the tile's quick state). */
  private static void setCachedMax(Context c, long max) {
    synchronized (CACHE_LOCK) {
      try {
        CACHE_EPOCH.incrementAndGet();
        SharedPreferences.Editor e = prefs(c).edit();
        // v0.0.4: always stamp the probe time (even when the value is unknown) so the tile's
        // staleness check can tell a fresh probe from none; only the value is dropped when unknown.
        e.putLong(KEY_MAX_ELAPSED, SystemClock.elapsedRealtime())
            .putInt(KEY_MAX_BOOT_COUNT, bootCount(c));
        if (max >= 0) {
          e.putLong(KEY_MAX_CACHE, max);
        } else {
          e.remove(KEY_MAX_CACHE);
        }
        e.apply();
      } catch (RuntimeException ignored) {
      }
    }
  }

  /**
   * v0.0.8 audit: applies a read-only probe's successful reading (root flag + DeviceConfig max)
   * only when no toggle or other root-state change happened since the probe started — the epoch
   * was captured before su. The epoch check and both writes share one {@link #CACHE_LOCK} block
   * (the helpers it calls re-enter the same lock), so a stale probe can neither overwrite a
   * toggle's fresh cache nor leave the root flag and the cached max out of step. Returns true
   * when the reading was applied.
   */
  static boolean setProbeStateIfEpoch(Context c, long max, long expectedEpoch) {
    synchronized (CACHE_LOCK) {
      if (CACHE_EPOCH.get() != expectedEpoch) return false;
      // Re-entrant lock: setRootState(true) and setCachedMax each bump the epoch and write while
      // this outer CACHE_LOCK block is still held.
      setRootState(c, true);
      setCachedMax(c, max);
      return true;
    }
  }

  /**
   * v0.0.7 audit: applies a read-only probe's negative root result only when no toggle changed the
   * cache since that probe started. A delayed "denied" reading from an old probe must not erase
   * the fresh root flag and cached DeviceConfig value a toggle just wrote (the v0.0.6 fix closed
   * the same stale-probe race for a successful read; this is the negative branch). The epoch
   * check and the state/cache write share one {@link #CACHE_LOCK} block.
   */
  static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch) {
    synchronized (CACHE_LOCK) {
      if (CACHE_EPOCH.get() != expectedEpoch) return false;
      // Re-entrant lock: setRootState(false) bumps the epoch and drops the cache under this lock.
      setRootState(c, ok);
      return true;
    }
  }

  /**
   * Cached DeviceConfig max from the last full su probe, or -1 when absent, from a previous boot,
   * older than {@link #MAX_CACHE_TTL_MS}, or when the su grant itself is no longer valid.
   */
  static long cachedMax(Context c) {
    try {
      if (!rootCached(c)) return -1;
      SharedPreferences p = prefs(c);
      if (!PhantomProcess.cacheFresh(
          SafePrefs.number(p, KEY_MAX_ELAPSED, -1L),
          SafePrefs.integer(p, KEY_MAX_BOOT_COUNT, -1),
          SystemClock.elapsedRealtime(),
          bootCount(c),
          MAX_CACHE_TTL_MS)) return -1;
      return SafePrefs.number(p, KEY_MAX_CACHE, -1L);
    } catch (RuntimeException e) {
      return -1;
    }
  }

  /**
   * v0.0.4: true when the last su DeviceConfig probe (which also stamped the cache) belongs to
   * this boot and is younger than {@code maxAgeMs}. The Quick Settings tile uses this to know
   * when to re-probe su after an external change (device_config put/delete done with ADB while
   * the screen was off) instead of trusting the cached value for up to 24 h.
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
   * v0.0.4: read-only probe of ColorOS Athena fast freeze ({@code com.oplus.athena}) through su:
   * {@code pm list packages -d} and {@code -e} only. PadGuard NEVER enables or disables Athena —
   * the disable/enable commands stay a manual clipboard copy. Unknown when su refuses, times out,
   * or the package is not listed at all (for example on a non-ColorOS device). Run off the main
   * thread (su has an 8-second timeout per command).
   */
  static int probeAthena(Context c) {
    // v0.0.7: a negative result from this read-only probe is only applied when no toggle wrote
    // the cache while it was running (same epoch rule as readState).
    final long epochAtStart = CACHE_EPOCH.get();
    RootRunner root = new RootRunner();
    RootRunner.Result d = root.su(PhantomProcess.athenaDisabledCommand(), PhantomProcess.TIMEOUT_SEC);
    if (!d.ok()) {
      PhantomProcess.Outcome oc = classify(d);
      if (oc.status == PhantomProcess.OUT_DENIED
          || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
        setRootStateIfEpoch(c, false, epochAtStart);
      }
      setCachedAthena(c, PhantomProcess.ATHENA_UNKNOWN);
      return PhantomProcess.ATHENA_UNKNOWN;
    }
    if (PhantomProcess.athenaListContains(d.stdout, PhantomProcess.ATHENA_PKG)) {
      setCachedAthena(c, PhantomProcess.ATHENA_DISABLED);
      return PhantomProcess.ATHENA_DISABLED;
    }
    RootRunner.Result e = root.su(PhantomProcess.athenaEnabledCommand(), PhantomProcess.TIMEOUT_SEC);
    if (!e.ok()) {
      PhantomProcess.Outcome oe = classify(e);
      if (oe.status == PhantomProcess.OUT_DENIED || oe.status == PhantomProcess.OUT_LAUNCH_FAILED) {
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
    return hasWritePermission(c) || rootCached(c);
  }

  /** Reads the Settings.Global value directly (reading it needs no permission). */
  static int readMonitorValue(Context c) {
    try {
      String raw = Settings.Global.getString(c.getContentResolver(), PhantomProcess.KEY_MONITOR);
      return PhantomProcess.parseSettingValue(raw);
    } catch (Throwable t) {
      return PhantomProcess.MONITOR_UNSET;
    }
  }

  /**
   * Fast state for the tile: Settings.Global + the cached su probe (never launches su). The cached
   * DeviceConfig value is only used while the su grant is from this boot, so a DeviceConfig-only
   * lift on a China ROM shows the same verdict as the app instead of drifting to "unknown".
   */
  static PhantomProcess.State readQuickState(Context c) {
    return PhantomProcess.evaluate(readMonitorValue(c), cachedMax(c));
  }

  /**
   * Full state for the app screen. With {@code probeDeviceConfig} true it also asks {@code su}
   * for the DeviceConfig {@code max_phantom_processes} value (and the effective dumpsys value
   * when unset) plus the sync mode, and refreshes the cached root flag. Run this off the main
   * thread.
   */
  static PhantomProcess.State readState(Context c, boolean probeDeviceConfig) {
    int monitor = readMonitorValue(c);
    long max = -1;
    int sync = PhantomProcess.SYNC_UNKNOWN;
    if (probeDeviceConfig) {
      // v0.0.5: an epoch captured before su lets this probe notice that a toggle wrote the cache
      // while it was reading; its reading is stale then and must not overwrite the fresh value.
      final long epochAtStart = CACHE_EPOCH.get();
      RootRunner root = new RootRunner();
      RootRunner.Result r = root.su(PhantomProcess.deviceConfigReadCommand(), PhantomProcess.TIMEOUT_SEC);
      if (r.ok()) {
        max = PhantomProcess.parseMaxPhantom(r.stdout);
        if (max < 0) {
          RootRunner.Result d =
              root.su(PhantomProcess.suDumpsysMaxCommand(), PhantomProcess.TIMEOUT_SEC);
          if (d.ok()) max = PhantomProcess.parseDumpsysMax(d.stdout);
        }
        // v0.0.8: root flag + DeviceConfig cache are applied together, and only when nothing
        // changed the cache while this probe ran (epoch captured before su).
        setProbeStateIfEpoch(c, max, epochAtStart);
        sync = readSync(root, Build.VERSION.SDK_INT);
      } else {
        PhantomProcess.Outcome oc = classify(r);
        if (oc.status == PhantomProcess.OUT_DENIED
            || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
          // v0.0.7: stale-probe guard on the negative branch too — a toggle that wrote a fresh
          // root flag/cache while this probe ran wins over this old reading.
          setRootStateIfEpoch(c, false, epochAtStart);
        }
        // A timeout leaves the cached root flag untouched and max unknown — never a guess.
      }
    }
    return PhantomProcess.evaluate(monitor, max, sync);
  }

  /**
   * Reads the DeviceConfig sync mode with the command this Android version supports: Android 13+
   * (API 33) asks {@code get_sync_disabled_for_tests} (persistent / until_reboot / none) and
   * falls back to the Android 12 boolean {@code is_sync_disabled_for_tests} (true / false) if it
   * does not answer; Android 12 asks only the boolean. Unknown when neither answers.
   */
  static int readSync(RootRunner root, int sdkInt) {
    if (sdkInt >= 33) {
      RootRunner.Result g = root.su(PhantomProcess.syncReadCommand(), PhantomProcess.TIMEOUT_SEC);
      if (g.ok()) {
        int s = PhantomProcess.parseSyncDisabled(g.stdout);
        if (s != PhantomProcess.SYNC_UNKNOWN) return s;
      }
    }
    RootRunner.Result b = root.su(PhantomProcess.syncReadLegacyCommand(), PhantomProcess.TIMEOUT_SEC);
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
   * called on a background thread (su may take seconds; it has an 8-second timeout per command).
   */
  static ToggleResult toggle(Context c, boolean lift) {
    // 1) WRITE_SECURE_SETTINGS: direct, no root. Verified by re-reading the value. v0.0.3: a
    // DeviceConfig sync block PadGuard set itself is still undone on "limit on" in this path.
    if (hasWritePermission(c)) {
      ToggleResult direct = toggleDirect(c, lift);
      if (direct.ok) {
        boolean syncRestored = restoreOwnSyncIfNeeded(c, lift, null);
        // v0.1.7: undoing PadGuard's own sync block is a second state change after the direct
        // write's bump — bump again so a quiet re-read that saw the old sync mode is stale.
        if (syncRestored) PhantomProcess.bumpStateEpoch();
        return new ToggleResult(true, direct.method, direct.deviceConfigOk, null, syncRestored);
      }
    }

    // 2) su (temporary root): settings put + best-effort DeviceConfig.
    int want = PhantomProcess.settingsValueFor(lift);
    // v0.0.5: remember the last known DeviceConfig value so a failed device_config command keeps
    // it in the quick state instead of clearing it (clearing made a still-raised cap read as
    // "restricted").
    final long prevMax = cachedMax(c);
    RootRunner root = new RootRunner();
    RootRunner.Result r = root.su(PhantomProcess.settingsPutCommand(lift), PhantomProcess.TIMEOUT_SEC);
    PhantomProcess.Outcome oc = classify(r);
    if (!oc.ok()) {
      if (oc.status == PhantomProcess.OUT_DENIED
          || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
        setRootState(c, false);
      }
      return new ToggleResult(false, METHOD_ROOT, false, describe(oc, r));
    }
    setRootState(c, true);
    // v0.1.5: a write that exited 0 may have changed the verdict (even if the verify re-read below
    // fails) — bump the process-wide state epoch so the Guard screen re-reads when it regains focus.
    PhantomProcess.bumpStateEpoch();

    boolean deviceConfigOk = false;
    RootRunner.Result r2 =
        root.su(PhantomProcess.deviceConfigCommand(lift), PhantomProcess.TIMEOUT_SEC);
    if (r2 != null && r2.ok()) deviceConfigOk = true;
    // Keep the tile's cached DeviceConfig value in step with what was just written; when the
    // command failed keep the previous known value rather than pretending the default is back.
    setCachedMax(c, deviceConfigOk ? PhantomProcess.deviceConfigMaxFor(lift) : prevMax);
    // v0.1.7: the settings write bumped the epoch above, but the DeviceConfig write lands later
    // (a second su command). A Guard quiet re-read that starts between the two — panel closed
    // right after the tap — can read the pre-write max_phantom_processes while its epoch still
    // looks current and draw a stale verdict (e.g. LIFTED after a "limit on" tap); bump again now
    // that the DeviceConfig step and the cache are done so that reading is recognised as stale.
    PhantomProcess.bumpStateEpoch();

    // Turning the limit back on also undoes a DeviceConfig sync block PadGuard itself applied.
    // A sync block the user set by hand (not through PadGuard) is left alone.
    boolean syncRestored = restoreOwnSyncIfNeeded(c, lift, root);
    // v0.1.7: the sync restore is one more state change after the bumps above.
    if (syncRestored) PhantomProcess.bumpStateEpoch();

    int after = readMonitorValue(c);
    // v0.0.5: verify the full verdict (settings + DeviceConfig), not only the settings value.
    PhantomProcess.State afterState = PhantomProcess.evaluate(after, cachedMax(c));
    if (after == want && PhantomProcess.reached(afterState, lift)) {
      return new ToggleResult(true, METHOD_ROOT, deviceConfigOk, null, syncRestored);
    }
    return new ToggleResult(
        false, METHOD_ROOT, deviceConfigOk, Lang.t("guard_err_verify"), syncRestored);
  }

  /**
   * Restores the DeviceConfig sync block to {@code none} when turning the limit back on and
   * PadGuard itself applied that block ({@code guard_sync_set_by_app}). Best effort: if su is not
   * available the flag stays set and the notice does not claim it was restored. Always runs on a
   * background thread (su).
   */
  private static boolean restoreOwnSyncIfNeeded(Context c, boolean lift, RootRunner root) {
    if (lift || !syncSetByApp(c)) return false;
    RootRunner r = root == null ? new RootRunner() : root;
    RootRunner.Result res = r.su(PhantomProcess.syncRestoreCommand(), PhantomProcess.TIMEOUT_SEC);
    if (res != null && res.ok()) {
      setSyncSetByApp(c, false);
      return true;
    }
    return false;
  }

  /**
   * Applies the explicit DeviceConfig sync change the user confirmed: persistent (block GMS from
   * resetting local DeviceConfig overrides) or none (restore the device default). Verified by
   * re-reading the mode. Runs on a background thread (su with an 8-second timeout).
   */
  static ToggleResult setSyncDisabled(Context c, boolean persist) {
    RootRunner root = new RootRunner();
    RootRunner.Result r = root.su(PhantomProcess.syncCommand(persist), PhantomProcess.TIMEOUT_SEC);
    PhantomProcess.Outcome oc = classify(r);
    if (!oc.ok()) {
      if (oc.status == PhantomProcess.OUT_DENIED
          || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
        setRootState(c, false);
      }
      return new ToggleResult(false, METHOD_ROOT, false, describe(oc, r));
    }
    setRootState(c, true);
    // v0.1.5: the sync command exited 0 — the mode may have changed; stamp the state epoch.
    PhantomProcess.bumpStateEpoch();
    // v0.0.3: remember a persist command that exited 0 even if the re-read could not prove it, so
    // a later "limit on" can still undo the block; a restore only clears the flag once verified.
    if (persist) setSyncSetByApp(c, true);
    int after = readSync(root, Build.VERSION.SDK_INT);
    if (!PhantomProcess.syncReached(after, persist)) {
      return new ToggleResult(false, METHOD_ROOT, false, Lang.t("guard_err_verify"));
    }
    if (!persist) setSyncSetByApp(c, false);
    return new ToggleResult(true, METHOD_ROOT, false, null);
  }

  /**
   * The WRITE_SECURE_SETTINGS path only (never falls back to su). The Quick Settings tile calls
   * this on its main thread because a Settings.Global write is a quick binder call — a failed
   * write returns honestly and the tile opens the app guide instead of blocking on su.
   */
  static ToggleResult toggleDirect(Context c, boolean lift) {
    int want = PhantomProcess.settingsValueFor(lift);
    if (!hasWritePermission(c)) {
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_verify"));
    }
    try {
      boolean put = Settings.Global.putInt(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want);
      int after = readMonitorValue(c);
      // v0.1.5: the ADB-direct write landed (the path the Quick Settings tile uses) — bump the
      // shared state epoch so the Guard screen re-reads its verdict when it regains focus.
      if (put) PhantomProcess.bumpStateEpoch();
      if (put && after == want) {
        // v0.0.5: the global switch alone does not decide the verdict — a DeviceConfig
        // max_phantom_processes override can still carry the lifted state (China ROMs). Report
        // success only when the re-read state actually reached the requested direction; then the
        // in-app toggle falls through to the su path which can write device_config too, and the
        // tile opens the app guide instead of claiming a change that did not land.
        PhantomProcess.State quick = PhantomProcess.evaluate(after, cachedMax(c));
        if (PhantomProcess.reached(quick, lift)) {
          return new ToggleResult(true, METHOD_PERMISSION, false, null);
        }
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
