// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — SharedPreferences persistence for the tracked-app list.
package dev.warage.padguard;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.List;

/** Persists the notification guard's tracked apps (rules live in pure-Java {@link TrackerApps}). */
final class TrackingStore {
  private TrackingStore() {}

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences(TrackerApps.PREFS, Context.MODE_PRIVATE);
  }

  /**
   * Loads the list. On first run (key missing) seeds the installed suggestions once and saves
   * them; an explicitly emptied list stays empty.
   */
  static List<String> load(Context c) {
    try {
      SharedPreferences p = prefs(c);
      if (!p.contains(TrackerApps.KEY)) {
        List<String> seed = TrackerApps.defaultsFor(AppCatalog.installedPackages(c));
        save(c, seed);
        return seed;
      }
      return TrackerApps.parse(SafePrefs.text(p, TrackerApps.KEY, ""));
    } catch (RuntimeException e) {
      return new java.util.ArrayList<>();
    }
  }

  static void save(Context c, List<String> list) {
    try {
      prefs(c).edit().putString(TrackerApps.KEY, TrackerApps.serialize(list)).apply();
    } catch (RuntimeException ignored) {
    }
  }
}
