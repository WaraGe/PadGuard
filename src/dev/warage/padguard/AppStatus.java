// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — live per-app checks the notification guard can honestly perform.
package dev.warage.padguard;

import android.app.AppOpsManager;
import android.content.Context;
import android.os.PowerManager;

/**
 * The two per-app checks Android really allows a normal app to read for another package:
 *
 * <ul>
 *   <li><b>Battery-optimization exemption</b> — {@link PowerManager#isIgnoringBatteryOptimizations}
 *       (public API, real live answer).
 *   <li><b>Notification op</b> — {@code AppOpsManager.checkOpNoThrow("android:post_notification")}.
 *       {@code MODE_ALLOWED} → allowed, {@code MODE_IGNORED}/{@code MODE_ERRORED} → blocked; any
 *       other mode (including {@code MODE_DEFAULT}, which another app's runtime grant shows as) is
 *       honestly reported as "확인 필요" instead of being guessed.
 * </ul>
 *
 * <p>ColorOS-private flags (auto-start, recents lock, fast freeze) are never queried here because
 * apps cannot read them — the UI labels them as shortcuts / manual checks only.
 */
final class AppStatus {
  private AppStatus() {}

  static final int NOTIF_UNKNOWN = -1;
  static final int NOTIF_BLOCKED = 0;
  static final int NOTIF_ALLOWED = 1;

  static boolean batteryExempt(Context c, String pkg) {
    if (pkg == null) return false;
    try {
      PowerManager pm = c.getSystemService(PowerManager.class);
      return pm != null && pm.isIgnoringBatteryOptimizations(pkg);
    } catch (Throwable t) {
      return false;
    }
  }

  static int notificationState(Context c, String pkg) {
    if (pkg == null) return NOTIF_UNKNOWN;
    try {
      AppOpsManager ops = c.getSystemService(AppOpsManager.class);
      int uid = AppCatalog.uidOf(c, pkg);
      if (ops == null || uid < 0) return NOTIF_UNKNOWN;
      int mode = ops.checkOpNoThrow("android:post_notification", uid, pkg);
      if (mode == AppOpsManager.MODE_ALLOWED) return NOTIF_ALLOWED;
      if (mode == AppOpsManager.MODE_IGNORED || mode == AppOpsManager.MODE_ERRORED) {
        return NOTIF_BLOCKED;
      }
      return NOTIF_UNKNOWN;
    } catch (Throwable t) {
      return NOTIF_UNKNOWN;
    }
  }
}
