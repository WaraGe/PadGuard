// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.5 pure-Java numeric field rules: strict parse, range state, step and the
// explicit out-of-range message. No Android imports so every edge is covered on the desktop JVM.
package dev.warage.padguard;

/**
 * Rules for a direct numeric entry (keypad edit) and the −/+ stepper used by PadGuard's numeric
 * fields (alert screen-off minutes 1..60, glass transparency 0..100%, dock animation speed
 * 50..200%). Out-of-range text is never silently clamped: {@link #state(String, int, int)}
 * reports {@link #STATE_RANGE} and the UI shows {@link #errorText(String, int, int)} until the
 * user fixes the value (v0.2.5 steering: "13월이나 32일 … 잘못됐다고 알려줘야").
 */
public final class NumberField {
  private NumberField() {}

  public static final int STATE_EMPTY = 0;
  public static final int STATE_VALID = 1;
  /** Not a whole number at all (letters, symbols, a bare minus, too many digits). */
  public static final int STATE_INVALID = 2;
  /** A whole number outside the allowed range (e.g. 60 minutes or 101%). */
  public static final int STATE_RANGE = 3;

  /** Longest text a numeric field accepts (4 digits — enough for 2000 and to detect huge input). */
  public static final int MAX_DIGITS = 4;

  /**
   * Strictly parses a whole-number string: trimmed, optional leading '-' allowed only to be
   * classified as out of range (negative numbers are never valid for these fields), ASCII digits
   * only, at most {@link #MAX_DIGITS} digits. Returns {@code Integer.MIN_VALUE} when the text is
   * not a whole number.
   */
  public static int parse(String raw) {
    if (raw == null) return Integer.MIN_VALUE;
    String s = raw.trim();
    if (s.isEmpty()) return Integer.MIN_VALUE;
    int i = 0;
    boolean neg = false;
    if (s.charAt(0) == '-') {
      neg = true;
      i = 1;
      if (s.length() == 1) return Integer.MIN_VALUE;
    }
    if (s.length() - i > MAX_DIGITS) return Integer.MIN_VALUE;
    int v = 0;
    for (; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < '0' || c > '9') return Integer.MIN_VALUE;
      v = v * 10 + (c - '0');
    }
    return neg ? -v : v;
  }

  /** Classifies the raw text against [min, max]: EMPTY / VALID / INVALID / RANGE. */
  public static int state(String raw, int min, int max) {
    if (raw == null || raw.trim().isEmpty()) return STATE_EMPTY;
    int v = parse(raw);
    if (v == Integer.MIN_VALUE) return STATE_INVALID;
    if (v < min || v > max) return STATE_RANGE;
    return STATE_VALID;
  }

  /** True only when the text is a whole number inside [min, max] — what a confirm may apply. */
  public static boolean isValid(String raw, int min, int max) {
    return state(raw, min, max) == STATE_VALID;
  }

  /** Clamps a value to [min, max] (used by the −/+ stepper, never for an out-of-range text). */
  public static int clamp(int value, int min, int max) {
    if (max < min) return min;
    return Math.max(min, Math.min(max, value));
  }

  /** One stepper click: move by {@code delta} (normally ±step) and clamp to [min, max]. */
  public static int step(int current, int delta, int min, int max) {
    return clamp(current + delta, min, max);
  }

  /**
   * v0.2.5: one stepper click from the text currently shown. A whole number in the field (even
   * when it is out of range, e.g. 101 in 0..100) is the base, so pressing − corrects 101 to 100;
   * text that is not a number at all falls back to the last valid value. The result is always
   * clamped into [min, max] because a stepper click is an explicit one-unit adjustment.
   */
  public static int stepFromText(String raw, int fallback, int delta, int min, int max) {
    int parsed = parse(raw);
    int base = parsed == Integer.MIN_VALUE ? fallback : parsed;
    return step(base, delta, min, max);
  }

  /**
   * v0.2.5: the explicit error line shown the moment a direct entry is empty, non-numeric or out
   * of range — "화면 꺼짐 시간(분) — 잘못된 값입니다 (허용 범위: 1~60)". Never a silent clamp.
   */
  public static String errorText(String label, int min, int max) {
    return Lang.f("number_invalid_range", label == null ? "" : label, min, max);
  }

  /** Error line for a blank field (asks for a value and states the range). */
  public static String requiredText(String label, int min, int max) {
    return Lang.f("number_required", label == null ? "" : label, min, max);
  }
}
