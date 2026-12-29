// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — the single type-safe entry point for every SharedPreferences read.
package dev.warage.padguard;

import android.content.SharedPreferences;
import java.util.Map;

/**
 * v0.1.3 audit: one place for every typed SharedPreferences read in PadGuard.
 *
 * <p>Android's {@code getBoolean} / {@code getInt} / {@code getLong} / {@code getString} throw a
 * {@code ClassCastException} when the stored value has another type (a hand-edited or restored
 * preferences file, or a key that once held a different type). v0.3.1 (PadCTS v1.3.7 · PayCal
 * v0.5.2 · SmoothOS v0.4.6 cross-patch): every read now takes one {@link
 * SharedPreferences#getAll()} snapshot and checks the stored value with {@code instanceof}
 * instead of calling the typed getters inside a try/catch — the type check is explicit at the
 * source, and a value of the wrong type never even reaches the typed getter:
 *
 * <ul>
 *   <li>a string / boolean is accepted only when it is exactly that type;</li>
 *   <li>{@code integer} accepts an {@code Integer} or an in-range {@code Long} (a value an older
 *       build saved with {@code putLong} stays readable);</li>
 *   <li>{@code number} accepts a {@code Long} or an {@code Integer};</li>
 *   <li>null preferences, a null key, a missing key or a failing snapshot fall back.</li>
 * </ul>
 *
 * <p>Every other source file still goes through these four methods — the desktop source contract
 * in {@code UiModelTest} checks that no source file other than this one calls a raw getter on a
 * {@code SharedPreferences} value.
 */
final class SafePrefs {
  private SafePrefs() {}

  /** One snapshot lookup: the stored value as-is, or null when absent / unreadable. */
  private static Object value(SharedPreferences p, String key) {
    if (p == null || key == null) return null;
    try {
      Map<String, ?> all = p.getAll();
      return all == null ? null : all.get(key);
    } catch (RuntimeException e) {
      return null;
    }
  }

  static boolean bool(SharedPreferences p, String key, boolean fallback) {
    Object v = value(p, key);
    return v instanceof Boolean ? ((Boolean) v).booleanValue() : fallback;
  }

  static int integer(SharedPreferences p, String key, int fallback) {
    Object v = value(p, key);
    if (v instanceof Integer) return ((Integer) v).intValue();
    if (v instanceof Long) {
      long l = ((Long) v).longValue();
      if (l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE) return (int) l;
    }
    return fallback;
  }

  static long number(SharedPreferences p, String key, long fallback) {
    Object v = value(p, key);
    if (v instanceof Long) return ((Long) v).longValue();
    if (v instanceof Integer) return ((Integer) v).longValue();
    return fallback;
  }

  static String text(SharedPreferences p, String key, String fallback) {
    Object v = value(p, key);
    return v instanceof String ? (String) v : fallback;
  }
}
