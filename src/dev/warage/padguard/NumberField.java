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
    // v0.2.7 audit (SmoothOS v0.4.0 cross-patch): "-0" / "-00" is not a whole-number value —
    // before, it parsed as 0 and was accepted as a valid 0 in the 0..100 transparency field.
    if (neg && v == 0) return Integer.MIN_VALUE;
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

  // ------------------------------------- v0.2.7 input draft (SmoothOS v0.4.0 / PadCTS v1.3.0 cross-patch)

  /** Longest draft text kept per field (sign + 4 digits + spaces). */
  public static final int DRAFT_MAX_TEXT = 8;

  /** Most drafts kept in the single encoded preference string (one per numeric field). */
  public static final int DRAFTS_MAX = 8;

  /** Longest encoded draft preference string read; anything past this is ignored. */
  public static final int DRAFTS_RAW_MAX = 512;

  /**
   * v0.2.7: one numeric field's in-progress text as typed (a blank mid-edit, a rejected
   * out-of-range entry, or a valid number not yet confirmed). Restoring a draft puts the typed
   * characters and the inline range error back on screen after onPause, recreation or a language
   * switch; it never fires the change callback, so a draft can never be applied by itself.
   */
  public static final class Draft {
    /** Characters as typed (digits, '-' and spaces only), trimmed, at most DRAFT_MAX_TEXT. */
    public final String text;
    /** Classification for the field's own domain: EMPTY / VALID / INVALID / RANGE. */
    public final int state;

    private Draft(String text, int state) {
      this.text = text;
      this.state = state;
    }

    /** True when the text is a valid whole number of the field's domain. */
    public boolean valid() {
      return state == STATE_VALID;
    }

    /** True when the field must show its inline error line for this draft. */
    public boolean showsError() {
      return state != STATE_VALID;
    }
  }

  /**
   * Keeps only what an integer entry can carry: digits, a minus sign and spaces, at most
   * DRAFT_MAX_TEXT characters, trimmed. Any other character (letters, ANSI escapes, bidi
   * controls) is dropped, so a stored draft is always plain numeric text.
   */
  public static String draftText(String raw) {
    if (raw == null) return "";
    StringBuilder b = new StringBuilder();
    // v0.2.7 audit: collect first and trim before the length cap, so leading spaces can never
    // push the digits past DRAFT_MAX_TEXT (a padded "        42" is still "42").
    for (int i = 0; i < raw.length() && b.length() < DRAFT_MAX_TEXT * 2; ++i) {
      char c = raw.charAt(i);
      if ((c >= '0' && c <= '9') || c == '-' || c == ' ') b.append(c);
    }
    String t = b.toString().trim();
    return t.length() > DRAFT_MAX_TEXT ? t.substring(0, DRAFT_MAX_TEXT) : t;
  }

  /** One field's draft: cleaned text plus its classification in [min, max]. */
  public static Draft draft(String raw, int min, int max) {
    String t = draftText(raw);
    return new Draft(t, state(t, min, max));
  }

  /**
   * v0.2.7: stores pending drafts as "id + U+001F + text" lines. Ids are [a-z_]{1,16} (alert_min,
   * glass_card, glass_dock, dock_speed), at most DRAFTS_MAX entries. A blank text stays because a
   * blank box with its "enter a value" error is a draft too. "" when there is nothing to keep.
   */
  public static String encodeDrafts(java.util.Map<String, String> drafts) {
    if (drafts == null || drafts.isEmpty()) return "";
    StringBuilder b = new StringBuilder();
    int n = 0;
    for (java.util.Map.Entry<String, String> e : drafts.entrySet()) {
      if (e == null || e.getKey() == null || !e.getKey().matches("[a-z_]{1,16}")) continue;
      String t = draftText(e.getValue());
      if (b.length() > 0) b.append('\n');
      b.append(e.getKey()).append('\u001f').append(t);
      if (++n >= DRAFTS_MAX) break;
    }
    return b.toString();
  }

  /**
   * Reads what encodeDrafts wrote. Never throws: a line whose id is not [a-z_]{1,16}, whose text
   * is longer than DRAFT_MAX_TEXT or carries anything but digits, '-', or space is dropped; at
   * most DRAFTS_MAX entries, at most DRAFTS_RAW_MAX characters read.
   */
  public static java.util.LinkedHashMap<String, String> decodeDrafts(String s) {
    java.util.LinkedHashMap<String, String> out = new java.util.LinkedHashMap<>();
    if (s == null || s.isEmpty()) return out;
    String text = s.length() > DRAFTS_RAW_MAX ? s.substring(0, DRAFTS_RAW_MAX) : s;
    for (String line : text.split("\n", -1)) {
      if (out.size() >= DRAFTS_MAX) break;
      int k = line.indexOf('\u001f');
      if (k <= 0 || k > 16) continue;
      String id = line.substring(0, k);
      if (!id.matches("[a-z_]{1,16}")) continue;
      String raw = line.substring(k + 1);
      if (raw.length() > DRAFT_MAX_TEXT) continue;
      boolean ok = true;
      for (int i = 0; i < raw.length(); ++i) {
        char c = raw.charAt(i);
        if (!((c >= '0' && c <= '9') || c == '-' || c == ' ')) {
          ok = false;
          break;
        }
      }
      if (!ok) continue;
      out.put(id, raw.trim());
    }
    return out;
  }
}
