// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — Android layer of the child-process ("phantom process") limit control.
package dev.warage.padguard;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.service.quicksettings.TileService;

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
 */
final class PhantomGuard {
  private PhantomGuard() {}

  static final String PREFS = "ui";
  static final String KEY_ROOT_OK = "guard_root_ok";
  static final String KEY_ROOT_PROBED = "guard_root_probed";

  static final String METHOD_PERMISSION = "permission";
  static final String METHOD_ROOT = "root";

  /** Result of one toggle attempt. */
  static final class ToggleResult {
    final boolean ok;
    final String method;
    final boolean deviceConfigOk;
    /** User-facing failure text (null on success). */
    final String detail;

    ToggleResult(boolean ok, String method, boolean deviceConfigOk, String detail) {
      this.ok = ok;
      this.method = method;
      this.deviceConfigOk = deviceConfigOk;
      this.detail = detail;
    }
  }

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  static boolean hasWritePermission(Context c) {
    try {
      return c.checkSelfPermission(PhantomProcess.PERMISSION) == PackageManager.PERMISSION_GRANTED;
    } catch (Throwable t) {
      return false;
    }
  }

  static boolean rootCached(Context c) {
    try {
      return prefs(c).getBoolean(KEY_ROOT_OK, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  static boolean rootProbed(Context c) {
    try {
      return prefs(c).getBoolean(KEY_ROOT_PROBED, false);
    } catch (RuntimeException e) {
      return false;
    }
  }

  static void setRootState(Context c, boolean ok) {
    try {
      prefs(c)
          .edit()
          .putBoolean(KEY_ROOT_OK, ok)
          .putBoolean(KEY_ROOT_PROBED, true)
          .apply();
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

  /** Fast state for the tile: Settings.Global + cached root flag only (never launches su). */
  static PhantomProcess.State readQuickState(Context c) {
    return PhantomProcess.evaluate(readMonitorValue(c), -1);
  }

  /**
   * Full state for the app screen. With {@code probeDeviceConfig} true it also asks {@code su}
   * for the DeviceConfig {@code max_phantom_processes} value (and the effective dumpsys value
   * when unset) and refreshes the cached root flag. Run this off the main thread.
   */
  static PhantomProcess.State readState(Context c, boolean probeDeviceConfig) {
    int monitor = readMonitorValue(c);
    long max = -1;
    if (probeDeviceConfig) {
      RootRunner root = new RootRunner();
      RootRunner.Result r = root.su(PhantomProcess.deviceConfigReadCommand(), PhantomProcess.TIMEOUT_SEC);
      if (r.ok()) {
        setRootState(c, true);
        max = PhantomProcess.parseMaxPhantom(r.stdout);
        if (max < 0) {
          RootRunner.Result d =
              root.su("dumpsys activity settings | grep max_phantom_processes",
                  PhantomProcess.TIMEOUT_SEC);
          if (d.ok()) max = PhantomProcess.parseDumpsysMax(d.stdout);
        }
      } else {
        PhantomProcess.Outcome oc = classify(r);
        if (oc.status == PhantomProcess.OUT_DENIED
            || oc.status == PhantomProcess.OUT_LAUNCH_FAILED) {
          setRootState(c, false);
        }
        // A timeout leaves the cached root flag untouched and max unknown — never a guess.
      }
    }
    return PhantomProcess.evaluate(monitor, max);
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
    // 1) WRITE_SECURE_SETTINGS: direct, no root. Verified by re-reading the value.
    if (hasWritePermission(c)) {
      ToggleResult direct = toggleDirect(c, lift);
      if (direct.ok) return direct;
    }

    // 2) su (temporary root): settings put + best-effort DeviceConfig.
    int want = PhantomProcess.settingsValueFor(lift);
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

    boolean deviceConfigOk = false;
    RootRunner.Result r2 =
        root.su(PhantomProcess.deviceConfigCommand(lift), PhantomProcess.TIMEOUT_SEC);
    if (r2 != null && r2.ok()) deviceConfigOk = true;

    int after = readMonitorValue(c);
    if (after == want) {
      return new ToggleResult(true, METHOD_ROOT, deviceConfigOk, null);
    }
    return new ToggleResult(false, METHOD_ROOT, deviceConfigOk, Lang.t("guard_err_verify"));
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
      if (put && after == want) return new ToggleResult(true, METHOD_PERMISSION, false, null);
      return new ToggleResult(false, METHOD_PERMISSION, false, Lang.t("guard_err_verify"));
    } catch (Throwable t) {
      String msg = t.getMessage() == null ? t.toString() : t.getMessage();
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

  /** Asks the system to call {@link PhantomTileService#onStartListening()} again. */
  static void refreshTile(Context c) {
    try {
      TileService.requestListeningState(c, new ComponentName(c, PhantomTileService.class));
    } catch (Throwable ignored) {
    }
  }
}
