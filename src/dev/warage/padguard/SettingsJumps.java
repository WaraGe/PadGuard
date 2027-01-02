// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java catalogue of the one-tap settings jumps (no Android imports).
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The one-tap settings shortcuts of the notification guard, with the same safe fallback pattern
 * PadCTS v1.2 uses for ColorOS:
 *
 * <ul>
 *   <li><b>App info</b> — the public {@code APPLICATION_DETAILS_SETTINGS} action for a package.
 *   <li><b>Battery</b> — the public battery-optimization list (no extra permission; the per-app
 *       {@code REQUEST_IGNORE_BATTERY_OPTIMIZATIONS} dialog would need a fourth permission and is
 *       deliberately never used).
 *   <li><b>Notifications</b> — the public {@code APP_NOTIFICATION_SETTINGS} screen for a package.
 *   <li><b>Auto-start</b> — ColorOS / OxygenOS / OPlus auto-start screens are internal activities
 *       with no public contract. Candidates are tried newest-OPlus-package first, each in a
 *       try/catch, and every failure ends on the app's App info screen (the always-available
 *       fallback at the end of every plan).
 * </ul>
 *
 * <p>Pure Java so the candidate order, well-formed components and "always ends on app info"
 * fallback are unit-tested on the desktop JVM.
 */
public final class SettingsJumps {
  private SettingsJumps() {}

  public static final String KIND_APP_INFO = "app_info";
  public static final String KIND_BATTERY = "battery";
  public static final String KIND_NOTIFICATION = "notification";
  public static final String KIND_AUTOSTART = "autostart";

  /** Android's "Battery optimisation" list (Settings → Battery → Battery optimisation). */
  public static final String ACTION_BATTERY_OPTIMIZATION =
      "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS";
  /** Per-app notification settings screen. */
  public static final String ACTION_APP_NOTIFICATION_SETTINGS =
      "android.settings.APP_NOTIFICATION_SETTINGS";
  /** This app's (or another app's) system App info screen — the always-available fallback. */
  public static final String ACTION_APP_DETAILS = "android.settings.APPLICATION_DETAILS_SETTINGS";
  /** v1.0.1: Developer options (the ROM-specific Disable permission monitoring / system
   *  optimization switch for the ADB grant lives here). */
  public static final String ACTION_DEVELOPMENT_SETTINGS =
      "android.settings.APPLICATION_DEVELOPMENT_SETTINGS";
  /** v1.0.1: main Settings screen — the fallback when Developer options is unavailable. */
  public static final String ACTION_SETTINGS = "android.settings.SETTINGS";

  /**
   * The per-app battery dialog action; listed here only so the tests can prove no plan ever uses
   * it (it would require adding {@code REQUEST_IGNORE_BATTERY_OPTIMIZATIONS}).
   */
  public static final String ACTION_REQUEST_IGNORE_BATTERY =
      "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS";

  /** Extras the notification-settings screen has used across Android versions. */
  public static final String EXTRA_APP_PACKAGE = "android.provider.extra.APP_PACKAGE";
  public static final String EXTRA_LEGACY_PACKAGE = "app_package";
  public static final String EXTRA_LEGACY_UID = "app_uid";

  /**
   * Known ColorOS / OxygenOS / OPlus auto-start ("Auto launch") activities, newest packages first.
   * Sourced from real-device reports: com.oplus.battery (ColorOS 13+ / OxygenOS 13+), then the
   * ColorOS 7–11 safecenter / oppo.safe screens. None is guaranteed on a given ROM, so the caller
   * walks the list and keeps the first one that actually starts.
   */
  private static final String[][] AUTOSTART = {
    {"com.oplus.battery", "com.oplus.startupapp.view.StartupAppListActivity"},
    {"com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"},
    {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.view.StartupAppListActivity"},
    {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"},
    {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
    {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
    {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
    {"com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"},
    {"com.oplus.battery", "com.oplus.battery.startup.StartupManagerActivity"},
    {"com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"},
  };

  /** One concrete intent the caller tries, in order. */
  public static final class JumpSpec {
    public final String action;
    /** Non-null for an explicit internal activity (auto-start candidates). */
    public final String componentPackage;
    public final String componentClass;
    /** Non-null for package-scoped screens ({@code package:<pkg>}). */
    public final String dataUri;
    /** True for the final App info fallback of a plan. */
    public final boolean fallback;

    JumpSpec(
        String action,
        String componentPackage,
        String componentClass,
        String dataUri,
        boolean fallback) {
      this.action = action;
      this.componentPackage = componentPackage;
      this.componentClass = componentClass;
      this.dataUri = dataUri;
      this.fallback = fallback;
    }

    public boolean explicitComponent() {
      return componentPackage != null && componentClass != null;
    }
  }

  /** Auto-start candidates as {package, class} pairs, in the order they should be attempted. */
  public static List<String[]> autostartCandidates() {
    List<String[]> out = new ArrayList<>();
    for (String[] pair : AUTOSTART) out.add(new String[] {pair[0], pair[1]});
    return Collections.unmodifiableList(out);
  }

  /** v0.1.3: longest explicit component name accepted (the Android package-name limit). */
  public static final int MAX_COMPONENT_CHARS = 255;

  /**
   * True when a package / class pair is a well-formed explicit component name. v0.1.3: a name
   * longer than {@link #MAX_COMPONENT_CHARS} or containing a control character is rejected too.
   */
  public static boolean validComponent(String pkg, String cls) {
    if (pkg == null || cls == null) return false;
    if (pkg.length() > MAX_COMPONENT_CHARS || cls.length() > MAX_COMPONENT_CHARS) return false;
    for (int i = 0; i < pkg.length(); i++) {
      char c = pkg.charAt(i);
      if (c < 0x20 || c == 0x7F) return false;
    }
    for (int i = 0; i < cls.length(); i++) {
      char c = cls.charAt(i);
      if (c < 0x20 || c == 0x7F) return false;
    }
    if (pkg.contains("/") || cls.contains("/") || pkg.contains(" ") || cls.contains(" ")) return false;
    if (pkg.indexOf('.') <= 0 || cls.indexOf('.') <= 0) return false;
    if (pkg.startsWith(".") || pkg.endsWith(".") || cls.startsWith(".") || cls.endsWith(".")) return false;
    return true;
  }

  /** True when an action would need the {@code REQUEST_IGNORE_BATTERY_OPTIMIZATIONS} permission. */
  public static boolean needsBatteryDialogPermission(String action) {
    return ACTION_REQUEST_IGNORE_BATTERY.equals(action);
  }

  /** The {@code package:} URI used by the App info screen. */
  public static String packageUri(String pkg) {
    return "package:" + pkg;
  }

  /**
   * Ordered intent plan for one jump. The last entry of every plan is always the App info screen,
   * so a ROM that lacks the preferred screen still lands somewhere useful.
   */
  public static List<JumpSpec> plan(String kind, String pkg) {
    List<JumpSpec> out = new ArrayList<>();
    String normalized = kind == null ? KIND_APP_INFO : kind;
    if (KIND_AUTOSTART.equals(normalized)) {
      for (String[] pair : AUTOSTART) {
        out.add(new JumpSpec(null, pair[0], pair[1], null, false));
      }
    } else if (KIND_BATTERY.equals(normalized)) {
      out.add(new JumpSpec(ACTION_BATTERY_OPTIMIZATION, null, null, null, false));
    } else if (KIND_NOTIFICATION.equals(normalized)) {
      out.add(new JumpSpec(ACTION_APP_NOTIFICATION_SETTINGS, null, null, null, false));
    }
    out.add(new JumpSpec(ACTION_APP_DETAILS, null, null, packageUri(pkg), true));
    return Collections.unmodifiableList(out);
  }

  /** True when a plan's last entry is the App info fallback (invariant used by the tests). */
  public static boolean endsWithAppInfoFallback(List<JumpSpec> plan) {
    if (plan == null || plan.isEmpty()) return false;
    JumpSpec last = plan.get(plan.size() - 1);
    return last.fallback && ACTION_APP_DETAILS.equals(last.action) && last.dataUri != null;
  }

  /** Candidates' packages without duplicates, in attempt order (test helper). */
  public static List<String> candidatePackages() {
    List<String> out = new ArrayList<>();
    for (String[] pair : AUTOSTART) {
      if (!out.contains(pair[0])) out.add(pair[0]);
    }
    return out;
  }
}
