// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — the single type-safe entry point for every SharedPreferences read.
package dev.warage.padguard;

import android.content.SharedPreferences;

/**
 * v0.1.3 audit: one place for every typed SharedPreferences read in PadGuard.
 *
 * <p>Android's {@code getBoolean} / {@code getInt} / {@code getLong} / {@code getString} throw a
 * {@code ClassCastException} when the stored value has another type (a hand-edited or restored
 * preferences file, or a key that once held a different type). v0.1.1 added type-safe helpers to
 * {@code MainActivity}, and v0.1.2 left guarded try/catch blocks scattered across
 * {@code PhantomGuard}, {@code TrackingStore}, {@code ThemePreference}, {@code GlassDock},
 * {@code LiquidGlassDrawable} and {@code Views}. Every read now goes through the four methods
 * below, which fall back to the caller's default instead of crashing and accept a null
 * preferences object. The desktop source contract in {@code UiModelTest} checks that no source
 * file other than this one calls a raw getter on a {@code SharedPreferences} value.
 */
final class SafePrefs {
  private SafePrefs() {}

  static boolean bool(SharedPreferences p, String key, boolean fallback) {
    if (p == null) return fallback;
    try {
      return p.getBoolean(key, fallback);
    } catch (RuntimeException e) {
      return fallback;
    }
  }

  static int integer(SharedPreferences p, String key, int fallback) {
    if (p == null) return fallback;
    try {
      return p.getInt(key, fallback);
    } catch (RuntimeException e) {
      return fallback;
    }
  }

  static long number(SharedPreferences p, String key, long fallback) {
    if (p == null) return fallback;
    try {
      return p.getLong(key, fallback);
    } catch (RuntimeException e) {
      return fallback;
    }
  }

  static String text(SharedPreferences p, String key, String fallback) {
    if (p == null) return fallback;
    try {
      String v = p.getString(key, fallback);
      return v == null ? fallback : v;
    } catch (RuntimeException e) {
      return fallback;
    }
  }
}
