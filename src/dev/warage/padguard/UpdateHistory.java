// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.4 — last five update-check results (success/failure, time, elapsed ms,
// classified reason), pure Java. v0.3.1 cross-patch of PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6,
// v0.3.2 whole/success/failure filter chips + per-failure next step (PadCTS v1.3.8 · NextStop v0.1.28),
// v0.3.3 five records + counted filter chips + recent success-rate line (SmoothOS v0.4.9 cross-patch),
// and v0.3.4 elapsed ms measured on the monotonic clock + diagnostics check summary (PayCal v0.5.6).
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): the last three update
 * check results shown as lines on the update card (v0.3.3: up to five) — success or failure, the check time and
 * a short classified failure reason. Pure Java (only the strict JSON reader below and the
 * pure-Java {@link Lang} table), so the desktop JVM tests pin every boundary:
 *
 * <ul>
 *   <li>{@link #append(String, boolean, long, String)} puts the newest result first and keeps at
 *       most {@link #MAX_RECORDS} (3) entries; a time of 0 or below or beyond
 *       {@link #MAX_AT_MS} (2100-01-01, the same bound as {@link BackupStamp#MAX_AT_MS}) is not
 *       stored, and a damaged previous value starts an empty history instead of throwing;</li>
 *   <li>{@link #parse(String)} ignores a non-array, an over-long (over {@link #MAX_RAW_CHARS}) or
 *       tampered value and every entry whose ok/at has the wrong shape — a fractional number or an
 *       exponent such as {@code 1e300} is refused — never throws;</li>
 *   <li>a failure reason goes through {@link #sanitizeError(String)}: the raw text is capped at
 *       {@link #MAX_RAW_ERROR_CHARS}, then {@link Diagnostic#clean(String)} drops ANSI escapes,
 *       control and FORMAT characters and folds whitespace runs; the result is clipped to
 *       {@link #MAX_ERROR_CHARS} (surrogate safe, with an ellipsis) — remote or device text never
 *       reaches the card or TalkBack raw;</li>
 *   <li>{@link #failureReasonKey(String)} classifies the reason (offline · timed out · HTTP 403 ·
 *       other HTTP code · TLS · unexpected response · blocked request) and {@link #line(Record,
 *       String)} builds one localized card line: {@code 성공 · 12-29 17:40} or
 *       {@code 실패 · 12-29 17:40 — HTTP 403 (한도 초과·접근 거부)}.</li>
 *   <li>v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29 cross-patch):
 *       at most {@link #MAX_RECORDS} (5) entries; {@link #count(List, String)} and
 *       {@link #chipLabel(String, List)} put the counts on the filter chips ({@code 전체 5} ·
 *       {@code 성공 3} · {@code 실패 2}); {@link #summaryLine(List)} is the one-line recent success
 *       rate ({@code 최근 5건 중 성공 3건 (60%)}); {@link #httpStatus(String)} reads only a
 *       word-boundary {@code HTTP 400–599} ({@code myhttp 500} refused) and HTTP is classified
 *       before offline/timeout ({@code HTTP 403 / timeout} → HTTP 403); {@link
 *       #failureReasonKey(String)} treats a bare GitHub host name (desktop UnknownHostException)
 *       as offline only when a real host is present (separator-only text is not offline).</li>
 *   <li>v0.3.4 (PayCal v0.5.6 cross-patch): each record carries the check's elapsed time
 *       ({@link Record#elapsedMs}) measured on the monotonic clock ({@link #elapsedSince} +
 *       {@link System#nanoTime()}), shown as {@code 성공 · 12-29 17:40 · 1,200 ms} by {@link
 *       #line(Record, String)} ({@link #elapsedText(long)}, key {@code update_hist_elapsed}),
 *       stored as JSON {@code "ms"} — only a JSON integer literal (1–{@link #MAX_ELAPSED_MS})
 *       is accepted, so {@code "ms":1.9} or {@code "ms":"1200"} read as 0; {@link
 *       #historySummary(List)} joins the count badges and success rate for the diagnostics
 *       {@code 확인 요약:} line.</li>
 * </ul>
 */
public final class UpdateHistory {
  private UpdateHistory() {}

  /** Entries kept for the card (v0.3.3: five lines; was three). */
  public static final int MAX_RECORDS = 5;
  /** v0.3.3: GitHub hosts whose bare host name is a desktop-JVM UnknownHostException message. */
  private static final String[] GITHUB_HOSTS = {
    "api.github.com", "github.com", "objects.githubusercontent.com",
    "release-assets.githubusercontent.com"
  };
  /** v0.3.2: filter values for the check-history chips (전체 · 성공 · 실패). */
  public static final String FILTER_ALL = "all";
  public static final String FILTER_SUCCESS = "success";
  public static final String FILTER_FAILURE = "failure";
  /** Longest failure reason on one line (surrogate-safe clip with an ellipsis). */
  public static final int MAX_ERROR_CHARS = 120;
  /**
   * v0.3.4: sane upper bound for a stored check elapsed time — the check itself is budgeted at
   * {@link UpdateCheck#TOTAL_MS} (16 s), so anything past 60 s is a damaged value and is not shown.
   */
  public static final long MAX_ELAPSED_MS = 60000L;
  /** Stored history text longer than this is treated as damaged and not read. */
  public static final int MAX_RAW_CHARS = 4096;
  /** Longest raw failure text inspected before cleaning (guards against huge exception text). */
  static final int MAX_RAW_ERROR_CHARS = 4096;
  /**
   * Sane upper bound for a stored check time — 2100-01-01T00:00:00Z, the same {@link
   * BackupStamp#MAX_AT_MS} bound every other stored timestamp uses. Anything beyond it (1e300,
   * Long.MAX_VALUE) is a damaged value and is refused.
   */
  public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;
  /** Longest diagnostics report [진단 복사]/[진단 공유] builds. */
  public static final int MAX_DIAGNOSTICS_CHARS = 4000;
  /** Longest single diagnostics line after cleaning. */
  static final int MAX_DIAG_LINE_CHARS = 300;
  /** JSON nesting cap of the small history reader. */
  private static final int MAX_JSON_DEPTH = 16;

  /** One check result. */
  public static final class Record {
    public final boolean ok;
    public final long atMs;
    public final String error;
    /** v0.3.4: how long the check took in milliseconds (0 = not recorded / damaged). */
    public final long elapsedMs;

    public Record(boolean ok, long atMs, String error) {
      this(ok, atMs, error, 0L);
    }

    /** v0.3.4: a record with the check's elapsed time in milliseconds. */
    public Record(boolean ok, long atMs, String error, long elapsedMs) {
      this.ok = ok;
      this.atMs = atMs;
      this.error = error == null ? "" : error;
      this.elapsedMs = cleanElapsed(elapsedMs);
    }

    /** True only for a failed check with a reason. */
    public boolean hasError() {
      return !ok && !error.isEmpty();
    }
  }

  /** v0.3.4: a plausible elapsed time — strictly positive and at most {@link #MAX_ELAPSED_MS}, else 0. */
  public static long cleanElapsed(long elapsedMs) {
    return elapsedMs > 0L && elapsedMs <= MAX_ELAPSED_MS ? elapsedMs : 0L;
  }

  /**
   * v0.3.4 (PayCal v0.5.6 cross-patch): elapsed milliseconds between two {@link System#nanoTime()}
   * readings — unaffected by wall-clock changes or NTP corrections. A negative difference (clock
   * going backwards) or a value over {@link #MAX_ELAPSED_MS} returns 0 (unknown).
   */
  public static long elapsedSince(long startNanos, long endNanos) {
    final long diff = endNanos - startNanos;
    if (diff <= 0L) return 0L;
    return cleanElapsed(diff / 1_000_000L);
  }

  /**
   * v0.3.4: localized elapsed-time fragment — {@code 1,234 ms} (group separators), or "" when the
   * record has no sane elapsed time (old records, damaged values).
   */
  public static String elapsedText(long elapsedMs) {
    long ms = cleanElapsed(elapsedMs);
    if (ms <= 0L) return "";
    return Lang.f("update_hist_elapsed", String.format(Locale.ROOT, "%,d", ms));
  }

  /**
   * One safe line of a failure reason: the input is capped first, then {@link
   * Diagnostic#clean(String)} drops ANSI escapes, control/FORMAT characters and lone surrogates
   * and folds whitespace runs into single spaces; the result is clipped to {@link
   * #MAX_ERROR_CHARS} (surrogate safe, with an ellipsis). Never null.
   */
  public static String sanitizeError(String raw) {
    if (raw == null) return "";
    String bounded =
        raw.length() > MAX_RAW_ERROR_CHARS ? raw.substring(0, MAX_RAW_ERROR_CHARS) : raw;
    String clean = Diagnostic.clean(bounded);
    if (clean.length() > MAX_ERROR_CHARS) {
      clean = cutWithEllipsis(clean, MAX_ERROR_CHARS);
    }
    return clean;
  }

  /** Surrogate-safe cut to at most {@code max} UTF-16 units, ending in an ellipsis when cut. */
  private static String cutWithEllipsis(String s, int max) {
    if (s == null || s.length() <= max) return s == null ? "" : s;
    if (max <= 0) return "";
    int end = max - 1;
    if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) end--;
    return s.substring(0, end).trim() + "\u2026";
  }

  /**
   * Lang key of the short failure classification, or "" when the text matches none. HTTP codes
   * other than 403 return {@code update_reason_http} (formatted with the code by {@link
   * #reasonLabel(String)}).
   */
  public static String failureReasonKey(String rawError) {
    String error = sanitizeError(rawError);
    if (error.isEmpty()) return "";
    String lower = error.toLowerCase(Locale.ROOT);
    // v0.3.3 cross-patch (SmoothOS v0.4.9 · PadCTS v1.3.10 · NextStop v0.1.29): the HTTP status
    // is checked before every other rule. checkLatestFromUrls joins the API error and the
    // web-fallback error with " / ", so "HTTP 403 / timeout" is a rate-limited API first (and
    // HTTP 503 keeps its status instead of being classified as a timeout).
    int code = httpCode(lower);
    if (code == 403) return "update_reason_http_403";
    if (code > 0) return "update_reason_http";
    if (containsAny(lower, "unable to resolve host", "unknownhost", "no address associated",
        "failed to connect", "network is unreachable", "network unreachable", "no route to host",
        "enetcunnreach", "enetunreach", "errname not resolved", "could not resolve host")
        || isHostOnlyOffline(lower)) {
      return "update_reason_offline";
    }
    if (containsAny(lower, "timed out", "timeout", "time out")) return "update_reason_timeout";
    if (containsAny(lower, "ssl", "handshake", "certificate", "trust anchor")) {
      return "update_reason_tls";
    }
    if (containsAny(lower, "invalid release json", "bad release tag", "not found in page",
        "release is a draft", "release is a prerelease", "draft release", "prerelease release",
        "no release tag", "invalid json", "json")) {
      return "update_reason_bad_response";
    }
    if (containsAny(lower, "blocked redirect", "disallowed download url", "disallowed check url",
        "bad redirect", "redirect without location", "too many redirects", "redirect rejected",
        "redirect http", "unsafe updates dir", "unsafe part file", "unsafe dest file")) {
      return "update_reason_blocked";
    }
    return "";
  }

  /**
   * Localized short reason for the card: the classified label when one matches, otherwise the
   * cleaned error text itself (already bounded and single-line). Never null.
   */
  public static String reasonLabel(String rawError) {
    String key = failureReasonKey(rawError);
    if (key.isEmpty()) return sanitizeError(rawError);
    if ("update_reason_http".equals(key)) {
      return Lang.f(key, httpStatus(rawError));
    }
    return Lang.t(key);
  }

  /**
   * v0.3.3 (NextStop v0.1.29 · PadCTS v1.3.10 cross-patch): true only when the cleaned error is
   * made of GitHub host names plus separators — {@code api.github.com} or
   * {@code github.com / api.github.com}. At least one GitHub host must really be present: a
   * separator-only string ({@code "/ , "}) used to leave {@code rest} empty and was misreported
   * as offline.
   */
  private static boolean isHostOnlyOffline(String lower) {
    boolean anyHost = false;
    String rest = lower;
    for (String host : GITHUB_HOSTS) {
      if (rest.contains(host)) {
        anyHost = true;
        rest = rest.replace(host, " ");
      }
    }
    if (!anyHost) return false;
    rest = rest.replace("/", " ").replace(",", " ").replace(" ", "");
    return rest.isEmpty();
  }

  private static boolean containsAny(String text, String... needles) {
    for (String n : needles) {
      if (n != null && !n.isEmpty() && text.contains(n)) return true;
    }
    return false;
  }

  private static boolean isWordChar(char c) {
    return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
  }

  /**
   * v0.3.3: the first word-boundary {@code HTTP <3-digit>} status code (400–599) in the cleaned
   * reason — also matches {@code redirect HTTP 404} — or 0. {@code myhttp 500} or {@code http_403}
   * (inside a longer word) is not an HTTP status.
   */
  public static int httpStatus(String rawError) {
    return httpCode(sanitizeError(rawError).toLowerCase(Locale.ROOT));
  }

  /** First "HTTP <3 digits>" status code (400–599, at a word start) in the lower-cased text, or 0. */
  private static int httpCode(String lower) {
    int from = 0;
    while (from < lower.length()) {
      int i = lower.indexOf("http ", from);
      if (i < 0) return 0;
      // v0.3.3 audit: "http " inside a longer word ("myhttp 500") is not an HTTP status.
      boolean wordStart = i == 0 || !isWordChar(lower.charAt(i - 1));
      if (!wordStart) {
        from = i + 5;
        continue;
      }
      int p = i + 5;
      if (p + 3 <= lower.length()) {
        char a = lower.charAt(p);
        char b = lower.charAt(p + 1);
        char c = lower.charAt(p + 2);
        boolean digits = a >= '0' && a <= '9' && b >= '0' && b <= '9' && c >= '0' && c <= '9';
        boolean end = p + 3 == lower.length() || lower.charAt(p + 3) < '0' || lower.charAt(p + 3) > '9';
        if (digits && end) {
          int code = (a - '0') * 100 + (b - '0') * 10 + (c - '0');
          if (code >= 400 && code <= 599) return code;
        }
      }
      from = i + 5;
    }
    return 0;
  }

  /**
   * One localized card line: {@code 성공 · 12-29 17:40 · 1,200 ms} or
   * {@code 실패 · 12-29 17:40 · 1,200 ms — 오프라인}. A reason that matches no classification is
   * shown as the cleaned text. When {@code timeText} is empty the time is omitted.
   */
  public static String line(Record rec, String timeText) {
    if (rec == null) return "";
    String t = timeText == null ? "" : timeText.trim();
    StringBuilder sb = new StringBuilder();
    sb.append(Lang.t(rec.ok ? "update_hist_ok" : "update_hist_fail"));
    if (!t.isEmpty()) sb.append(" \u00b7 ").append(t);
    // v0.3.4: the check's elapsed time (ms) sits between the time and a failure reason.
    String elapsed = elapsedText(rec.elapsedMs);
    if (!elapsed.isEmpty()) sb.append(" \u00b7 ").append(elapsed);
    if (rec.hasError()) {
      String why = reasonLabel(rec.error);
      if (!why.isEmpty()) sb.append(" \u2014 ").append(why);
    }
    return sb.toString();
  }

  /**
   * v0.3.2: normalizes a stored / restored filter value — only the exact success / failure values
   * are kept; null, blank, unknown and every other value fall back to {@link #FILTER_ALL}.
   */
  public static String normalizeFilter(String filter) {
    if (FILTER_SUCCESS.equals(filter)) return FILTER_SUCCESS;
    if (FILTER_FAILURE.equals(filter)) return FILTER_FAILURE;
    return FILTER_ALL;
  }

  /**
   * Lang key of a filter chip label (전체 · 성공 · 실패). Dedicated short chip words (Pass · Fail ·
   * Сбой · ผ่าน · พลาด) keep the active "✓ …" label on one 360 dp third-cell line at 1.15×; the
   * longer history line words (Success · Failed · Ошибка · ล้มเหลว) stay in the record lines.
   */
  public static String filterLabelKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_SUCCESS.equals(f)) return "update_hist_filter_success";
    if (FILTER_FAILURE.equals(f)) return "update_hist_filter_failure";
    return "update_hist_filter_all";
  }

  /** Localized filter chip label. Never null. */
  public static String filterLabel(String filter) {
    return Lang.t(filterLabelKey(filter));
  }

  /**
   * v0.3.2: the history rows shown under one filter, in the original newest-first order. A null
   * list or null record is skipped, the result is read-only and the source list is never trimmed
   * (display only).
   */
  public static List<Record> filter(List<Record> source, String filter) {
    List<Record> out = new ArrayList<>();
    if (source == null) return Collections.unmodifiableList(out);
    String f = normalizeFilter(filter);
    for (Record r : source) {
      if (r == null) continue;
      if (FILTER_SUCCESS.equals(f) && !r.ok) continue;
      if (FILTER_FAILURE.equals(f) && r.ok) continue;
      out.add(r);
    }
    return Collections.unmodifiableList(out);
  }

  /** Lang key of the honest empty-filter line, or "" for 전체 (which is never empty). */
  public static String emptyFilterKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_SUCCESS.equals(f)) return "update_hist_empty_success";
    if (FILTER_FAILURE.equals(f)) return "update_hist_empty_failure";
    return "";
  }

  /** Localized empty-filter line ("" for 전체). Never null. */
  public static String emptyFilterText(String filter) {
    String key = emptyFilterKey(filter);
    return key.isEmpty() ? "" : Lang.t(key);
  }

  /** v0.3.2: the newest failed record in a newest-first list, or null when every check succeeded. */
  public static Record newestFailure(List<Record> source) {
    if (source == null) return null;
    for (Record r : source) {
      if (r != null && !r.ok) return r;
    }
    return null;
  }

  /**
   * v0.3.2: Lang key of the one-line next step for a failure reason — offline, HTTP 403 and timed
   * out each get their own guidance; every other reason (and a blank one) returns "" so the card
   * never guesses.
   */
  public static String nextActionKey(String rawError) {
    String key = failureReasonKey(rawError);
    if ("update_reason_offline".equals(key)) return "update_next_offline";
    if ("update_reason_http_403".equals(key)) return "update_next_http_403";
    if ("update_reason_timeout".equals(key)) return "update_next_timeout";
    return "";
  }

  /** Localized next step for one failed record, or "" when it matches none of the three. */
  public static String nextAction(Record rec) {
    if (rec == null || rec.ok) return "";
    String key = nextActionKey(rec.error);
    return key.isEmpty() ? "" : Lang.t(key);
  }

  // ---------------------------------------------------------------- v0.3.3 chip counts + summary

  /**
   * v0.3.3: number of stored records matching the filter — null lists and null records are
   * skipped and an unknown filter counts everything (same rules as {@link #filter}).
   */
  public static int count(List<Record> source, String filter) {
    if (source == null) return 0;
    String f = normalizeFilter(filter);
    int n = 0;
    for (Record r : source) {
      if (r == null) continue;
      if (FILTER_SUCCESS.equals(f) && !r.ok) continue;
      if (FILTER_FAILURE.equals(f) && r.ok) continue;
      n++;
    }
    return n;
  }

  /** v0.3.3: filter chip label with its count — {@code 전체 5} · {@code 성공 3} · {@code 실패 2}. */
  public static String chipLabel(String filter, List<Record> history) {
    String f = normalizeFilter(filter);
    return filterLabel(f) + " " + count(history, f);
  }

  /**
   * v0.3.3: one-line recent success rate over the newest stored records (up to
   * {@link #MAX_RECORDS}) — {@code 최근 5건 중 성공 3건 (60%)}. Null records are skipped; an
   * empty history returns "". The percentage is rounded to an integer and clamped to 0..100.
   */
  public static String summaryLine(List<Record> history) {
    if (history == null) return "";
    int total = 0;
    int ok = 0;
    for (Record r : history) {
      if (r == null) continue;
      if (total >= MAX_RECORDS) break;
      total++;
      if (r.ok) ok++;
    }
    if (total == 0) return "";
    int pct = (int) Math.round(ok * 100.0 / total);
    if (pct < 0) pct = 0;
    if (pct > 100) pct = 100;
    return Lang.f("update_hist_summary", total, ok, pct);
  }

  /**
   * v0.3.4 (PayCal v0.5.6 parity): the one-line check summary for the [진단 복사]/[진단 공유]
   * body — count badges plus the recent success rate, joined by dots:
   * {@code 전체 5 · 성공 3 · 실패 2 · 최근 5건 중 성공 3건 (60%)}. Null records are skipped, only the
   * newest {@link #MAX_RECORDS} records are counted, and an empty history returns "".
   */
  public static String historySummary(List<Record> history) {
    if (history == null) return "";
    List<Record> top = new ArrayList<>();
    for (Record r : history) {
      if (r == null) continue;
      top.add(r);
      if (top.size() >= MAX_RECORDS) break;
    }
    if (top.isEmpty()) return "";
    return chipLabel(FILTER_ALL, top) + " \u00b7 " + chipLabel(FILTER_SUCCESS, top) + " \u00b7 "
        + chipLabel(FILTER_FAILURE, top) + " \u00b7 " + summaryLine(top);
  }

  /** Reads the stored history (newest first, at most MAX_RECORDS). A damaged value is an empty list. */
  public static List<Record> parse(String raw) {
    List<Record> out = new ArrayList<>();
    if (raw == null) return out;
    String text = raw.trim();
    if (text.isEmpty() || text.length() > MAX_RAW_CHARS) return out;
    Object root;
    try {
      root = new Parser(text).document();
    } catch (RuntimeException e) {
      return out;
    }
    if (!(root instanceof List)) return out;
    for (Object o : (List<?>) root) {
      if (out.size() >= MAX_RECORDS) break;
      if (!(o instanceof Map)) continue;
      Map<?, ?> m = (Map<?, ?>) o;
      Object okVal = m.get("ok");
      Object atVal = m.get("at");
      if (!(okVal instanceof Boolean)) continue;
      long at = wholeNumber(atVal);
      if (at <= 0L || at > MAX_AT_MS) continue;
      boolean ok = (Boolean) okVal;
      Object errVal = m.get("error");
      String err = !ok && errVal instanceof String ? sanitizeError((String) errVal) : "";
      // v0.3.4: the optional elapsed ms — only a JSON integer literal (1–MAX_ELAPSED_MS) is
      // accepted; fractional (1.9), exponent (1e3), string or over-cap values read as 0 (no
      // elapsed shown) and old records without "ms" stay valid.
      long elapsedMs = cleanElapsed(jsonInteger(m.get("ms")));
      out.add(new Record(ok, at, err, elapsedMs));
    }
    return out;
  }

  /** v0.3.4: the value of a JSON integer literal (Long/Integer/Short/Byte), else -1. */
  private static long jsonInteger(Object v) {
    if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
      return ((Number) v).longValue();
    }
    return -1L;
  }

  /** An integral JSON number inside the sane time range, or -1 (booleans, strings, NaN/1e300 refused). */
  private static long wholeNumber(Object v) {
    if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
      return ((Number) v).longValue();
    }
    if (v instanceof Number) {
      double d = ((Number) v).doubleValue();
      if (Double.isNaN(d) || Double.isInfinite(d) || d != Math.rint(d)) return -1L;
      if (d <= 0.0 || d > (double) MAX_AT_MS) return -1L;
      return (long) d;
    }
    return -1L;
  }

  /**
   * Puts one new result in front of the stored history and serialises the newest MAX_RECORDS
   * entries as compact JSON. A time of 0 or below (or beyond the sane clock range) is not stored;
   * a damaged old value is ignored.
   */
  public static String append(String raw, boolean ok, long atMs, String error) {
    return append(raw, ok, atMs, error, 0L);
  }

  /**
   * v0.3.4: the same append with the check's elapsed time in milliseconds (stored as JSON
   * {@code "ms"} only when sane and positive).
   */
  public static String append(String raw, boolean ok, long atMs, String error, long elapsedMs) {
    List<Record> prev = parse(raw);
    List<Record> all = new ArrayList<>(MAX_RECORDS);
    if (atMs > 0L && atMs <= MAX_AT_MS) {
      all.add(new Record(ok, atMs, ok ? "" : sanitizeError(error), elapsedMs));
    }
    for (Record r : prev) {
      if (all.size() >= MAX_RECORDS) break;
      if (r != null) all.add(r);
    }
    if (all.isEmpty()) return "";
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < all.size(); i++) {
      Record r = all.get(i);
      if (i > 0) b.append(',');
      b.append("{\"ok\":").append(r.ok)
          .append(",\"at\":").append(r.atMs)
          .append(",\"error\":").append(jsonString(r.error));
      if (r.elapsedMs > 0L) b.append(",\"ms\":").append(r.elapsedMs);
      b.append('}');
    }
    return b.append(']').toString();
  }

  /**
   * v0.3.1: [진단 복사]/[진단 공유] report — the header and each line pass through {@link
   * Diagnostic#clean(String)} (control/FORMAT characters never reach the clipboard or share
   * sheet), blank lines are dropped and the whole text is capped at {@link
   * #MAX_DIAGNOSTICS_CHARS} (surrogate safe). Never null.
   */
  public static String diagnostics(String header, List<String> lines) {
    StringBuilder sb = new StringBuilder();
    addDiagnosticsLine(sb, header);
    if (lines != null) {
      for (String l : lines) addDiagnosticsLine(sb, l);
    }
    if (sb.length() > MAX_DIAGNOSTICS_CHARS) {
      return cutWithEllipsis(sb.toString(), MAX_DIAGNOSTICS_CHARS);
    }
    return sb.toString();
  }

  private static void addDiagnosticsLine(StringBuilder sb, String raw) {
    if (raw == null) return;
    String clean = Diagnostic.clean(raw);
    if (clean.isEmpty()) return;
    if (clean.length() > MAX_DIAG_LINE_CHARS) clean = cutWithEllipsis(clean, MAX_DIAG_LINE_CHARS);
    if (sb.length() > 0) sb.append('\n');
    sb.append(clean);
  }

  /** Minimal JSON string literal (only control / quote / backslash need escaping after sanitizeError). */
  private static String jsonString(String s) {
    if (s == null) return "\"\"";
    StringBuilder b = new StringBuilder("\"");
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '"' || c == '\\') {
        b.append('\\').append(c);
      } else if (c < 0x20 || c == 0x7F) {
        b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
      } else {
        b.append(c);
      }
    }
    return b.append('"').toString();
  }

  // ---------------------------------------------------------------- small strict JSON reader

  /**
   * Strict RFC 8259 reader for the stored history only: array of objects with boolean / number /
   * string / null fields. Rejects trailing data, nesting deeper than {@link #MAX_JSON_DEPTH},
   * non-finite or malformed numbers and unescaped control characters — the same rules the release
   * JSON parser follows, so a tampered pref can only end as an empty history, never as a throw.
   */
  private static final class Parser {
    private final String s;
    private int pos;
    private int depth;

    Parser(String s) {
      this.s = s;
    }

    Object document() {
      Object v = value();
      ws();
      if (pos != s.length()) throw new IllegalArgumentException("trailing data");
      return v;
    }

    private void ws() {
      while (pos < s.length()) {
        char c = s.charAt(pos);
        if (c == ' ' || c == '\n' || c == '\r' || c == '\t') pos++;
        else break;
      }
    }

    private Object value() {
      ws();
      if (pos >= s.length()) throw new IllegalArgumentException("unexpected end");
      char c = s.charAt(pos);
      switch (c) {
        case '{':
          return object();
        case '[':
          return array();
        case '"':
          return string();
        case 't':
          expect("true");
          return Boolean.TRUE;
        case 'f':
          expect("false");
          return Boolean.FALSE;
        case 'n':
          expect("null");
          return null;
        default:
          if (c == '-' || (c >= '0' && c <= '9')) return number();
          throw new IllegalArgumentException("unexpected character");
      }
    }

    private void enter() {
      if (depth >= MAX_JSON_DEPTH) throw new IllegalArgumentException("nesting too deep");
      depth++;
    }

    private Map<String, Object> object() {
      enter();
      try {
        Map<String, Object> m = new LinkedHashMap<>();
        pos++;
        ws();
        if (pos < s.length() && s.charAt(pos) == '}') {
          pos++;
          return m;
        }
        while (true) {
          ws();
          if (pos >= s.length() || s.charAt(pos) != '"') {
            throw new IllegalArgumentException("object key expected");
          }
          String k = string();
          ws();
          if (pos >= s.length() || s.charAt(pos) != ':') {
            throw new IllegalArgumentException("colon expected");
          }
          pos++;
          m.put(k, value());
          ws();
          if (pos >= s.length()) throw new IllegalArgumentException("unterminated object");
          char c = s.charAt(pos);
          if (c == ',') {
            pos++;
            continue;
          }
          if (c == '}') {
            pos++;
            return m;
          }
          throw new IllegalArgumentException("comma or brace expected");
        }
      } finally {
        depth--;
      }
    }

    private List<Object> array() {
      enter();
      try {
        List<Object> l = new ArrayList<>();
        pos++;
        ws();
        if (pos < s.length() && s.charAt(pos) == ']') {
          pos++;
          return l;
        }
        while (true) {
          l.add(value());
          ws();
          if (pos >= s.length()) throw new IllegalArgumentException("unterminated array");
          char c = s.charAt(pos);
          if (c == ',') {
            pos++;
            continue;
          }
          if (c == ']') {
            pos++;
            return l;
          }
          throw new IllegalArgumentException("comma or bracket expected");
        }
      } finally {
        depth--;
      }
    }

    private String string() {
      pos++;
      StringBuilder sb = new StringBuilder();
      while (pos < s.length()) {
        char c = s.charAt(pos++);
        if (c == '"') return sb.toString();
        if (c == '\\') {
          if (pos >= s.length()) throw new IllegalArgumentException("unterminated escape");
          char e = s.charAt(pos++);
          switch (e) {
            case '"':
            case '\\':
            case '/':
              sb.append(e);
              break;
            case 'b':
              sb.append('\b');
              break;
            case 'f':
              sb.append('\f');
              break;
            case 'n':
              sb.append('\n');
              break;
            case 'r':
              sb.append('\r');
              break;
            case 't':
              sb.append('\t');
              break;
            case 'u':
              if (pos + 4 > s.length()) throw new IllegalArgumentException("bad unicode escape");
              String hex = s.substring(pos, pos + 4);
              for (int i = 0; i < 4; i++) {
                char h = hex.charAt(i);
                boolean ok =
                    (h >= '0' && h <= '9')
                        || (h >= 'a' && h <= 'f')
                        || (h >= 'A' && h <= 'F');
                if (!ok) throw new IllegalArgumentException("bad unicode escape");
              }
              sb.append((char) Integer.parseInt(hex, 16));
              pos += 4;
              break;
            default:
              throw new IllegalArgumentException("bad escape");
          }
        } else if (c < 0x20) {
          throw new IllegalArgumentException("control character in string");
        } else {
          sb.append(c);
        }
      }
      throw new IllegalArgumentException("unterminated string");
    }

    private Object number() {
      int start = pos;
      if (pos < s.length() && s.charAt(pos) == '-') pos++;
      if (pos >= s.length()) throw new IllegalArgumentException("bad number");
      char first = s.charAt(pos);
      if (first == '0') {
        pos++;
        if (pos < s.length() && isDigit(s.charAt(pos))) {
          throw new IllegalArgumentException("leading zero");
        }
      } else if (first >= '1' && first <= '9') {
        while (pos < s.length() && isDigit(s.charAt(pos))) pos++;
      } else {
        throw new IllegalArgumentException("bad number");
      }
      if (pos < s.length() && s.charAt(pos) == '.') {
        pos++;
        if (pos >= s.length() || !isDigit(s.charAt(pos))) {
          throw new IllegalArgumentException("bad fraction");
        }
        while (pos < s.length() && isDigit(s.charAt(pos))) pos++;
      }
      if (pos < s.length() && (s.charAt(pos) == 'e' || s.charAt(pos) == 'E')) {
        pos++;
        if (pos < s.length() && (s.charAt(pos) == '+' || s.charAt(pos) == '-')) pos++;
        if (pos >= s.length() || !isDigit(s.charAt(pos))) {
          throw new IllegalArgumentException("bad exponent");
        }
        while (pos < s.length() && isDigit(s.charAt(pos))) pos++;
      }
      String token = s.substring(start, pos);
      // v0.3.4: an integer literal without '.' or an exponent stays a Long so the elapsed-ms
      // field can require a true JSON integer ("ms":1.9 / 1e3 are refused, not rounded).
      boolean integral = token.indexOf('.') < 0 && token.indexOf('e') < 0 && token.indexOf('E') < 0;
      if (integral) {
        try {
          return Long.parseLong(token);
        } catch (NumberFormatException ignored) {
          // falls through to the double reader (out-of-long-range integer literal)
        }
      }
      double d;
      try {
        d = Double.parseDouble(token);
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("bad number");
      }
      if (Double.isNaN(d) || Double.isInfinite(d)) {
        throw new IllegalArgumentException("number out of range");
      }
      return d;
    }

    private static boolean isDigit(char c) {
      return c >= '0' && c <= '9';
    }

    private void expect(String word) {
      if (!s.startsWith(word, pos)) throw new IllegalArgumentException("expected " + word);
      pos += word.length();
    }
  }
}
