// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — installed-app catalogue for the notification guard's app picker.
package dev.warage.padguard;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lists the launchable apps on this device (visible through the manifest's {@code <queries>}
 * MAIN/LAUNCHER intent, no {@code QUERY_ALL_PACKAGES} permission) plus the suggested packages
 * declared in {@code <queries>}. Labels and icons are read through PackageManager; anything not
 * installed falls back to the package name.
 */
final class AppCatalog {
  private AppCatalog() {}

  static final class App {
    final String pkg;
    final String label;

    App(String pkg, String label) {
      this.pkg = pkg;
      this.label = label;
    }
  }

  private static List<App> cache;
  private static long cacheAt;
  private static final long CACHE_MS = 60_000L;

  /**
   * v0.0.7 audit: the catalogue cache is read and invalidated from both the UI thread (search
   * results, default suggestions) and the worker thread ([Re-check all]). Both methods are
   * synchronized on the class so a rebuild can never publish a list that a concurrent
   * invalidate() already discarded, and every caller sees the same immutable snapshot.
   */
  static synchronized void invalidate() {
    cache = null;
    cacheAt = 0;
  }

  /** Installed launchable apps (excluding PadGuard itself), sorted by localized name. */
  static synchronized List<App> installed(Context c) {
    long now = System.currentTimeMillis();
    if (cache != null && now - cacheAt < CACHE_MS) return cache;
    PackageManager pm = c.getPackageManager();
    Map<String, App> byPkg = new LinkedHashMap<>();
    try {
      Intent main = new Intent(Intent.ACTION_MAIN);
      main.addCategory(Intent.CATEGORY_LAUNCHER);
      List<ResolveInfo> list =
          BuildCompat.queryIntentActivities(pm, main);
      String self = c.getPackageName();
      for (ResolveInfo ri : list) {
        if (ri == null || ri.activityInfo == null) continue;
        String pkg = ri.activityInfo.packageName;
        if (pkg == null || pkg.equals(self) || byPkg.containsKey(pkg)) continue;
        CharSequence label = null;
        try {
          label = ri.loadLabel(pm);
        } catch (Throwable ignored) {
        }
        String text = label == null ? "" : label.toString().trim();
        if (text.isEmpty() || text.equals(pkg)) text = labelOf(c, pkg);
        byPkg.put(pkg, new App(pkg, text));
      }
    } catch (Throwable ignored) {
    }
    List<App> out = new ArrayList<>(byPkg.values());
    final Collator collator = Collator.getInstance();
    Collections.sort(
        out,
        new Comparator<App>() {
          @Override
          public int compare(App a, App b) {
            int byName = collator.compare(a.label, b.label);
            return byName != 0 ? byName : a.pkg.compareTo(b.pkg);
          }
        });
    cache = Collections.unmodifiableList(out);
    cacheAt = now;
    return cache;
  }

  /** Package names of all launchable apps plus every visible suggested package installed. */
  static List<String> installedPackages(Context c) {
    List<String> pkgs = new ArrayList<>();
    for (App a : installed(c)) pkgs.add(a.pkg);
    for (String s : TrackerApps.SUGGESTIONS) {
      if (!pkgs.contains(s) && isInstalled(c, s)) pkgs.add(s);
    }
    return pkgs;
  }

  static boolean isInstalled(Context c, String pkg) {
    if (pkg == null) return false;
    try {
      PackageManager pm = c.getPackageManager();
      if (android.os.Build.VERSION.SDK_INT >= 33) {
        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0));
      } else {
        pm.getPackageInfo(pkg, 0);
      }
      return true;
    } catch (Throwable t) {
      return false;
    }
  }

  /** Display label of any visible installed package; the package name when unavailable. */
  static String labelOf(Context c, String pkg) {
    if (pkg == null) return "";
    try {
      PackageManager pm = c.getPackageManager();
      ApplicationInfo ai =
          android.os.Build.VERSION.SDK_INT >= 33
              ? pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
              : pm.getApplicationInfo(pkg, 0);
      CharSequence label = pm.getApplicationLabel(ai);
      if (label != null && !TextUtils.isEmpty(label.toString().trim())) {
        return label.toString().trim();
      }
    } catch (Throwable ignored) {
    }
    return pkg;
  }

  static Drawable iconOf(Context c, String pkg) {
    if (pkg == null) return null;
    try {
      return c.getPackageManager().getApplicationIcon(pkg);
    } catch (Throwable t) {
      return null;
    }
  }

  static int uidOf(Context c, String pkg) {
    if (pkg == null) return -1;
    try {
      PackageManager pm = c.getPackageManager();
      ApplicationInfo ai =
          android.os.Build.VERSION.SDK_INT >= 33
              ? pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
              : pm.getApplicationInfo(pkg, 0);
      return ai == null ? -1 : ai.uid;
    } catch (Throwable t) {
      return -1;
    }
  }

  /** Small static wrapper so the API 33 flag types do not leak into the call sites above. */
  private static final class BuildCompat {
    static List<ResolveInfo> queryIntentActivities(PackageManager pm, Intent intent) {
      if (android.os.Build.VERSION.SDK_INT >= 33) {
        return pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0));
      }
      return pm.queryIntentActivities(intent, 0);
    }
  }

  /** Case-insensitive match of the query against label or package name. */
  static boolean matches(App app, String query) {
    if (app == null) return false;
    if (query == null) return true;
    String q = query.trim().toLowerCase(java.util.Locale.ROOT);
    if (q.isEmpty()) return true;
    return app.label.toLowerCase(java.util.Locale.ROOT).contains(q)
        || app.pkg.toLowerCase(java.util.Locale.ROOT).contains(q);
  }
}
