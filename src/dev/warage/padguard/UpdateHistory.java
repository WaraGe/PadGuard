// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.5 — last five update-check results (success/failure, time, elapsed ms,
// classified reason), pure Java. v0.3.1 cross-patch of PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6,
// v0.3.2 whole/success/failure filter chips + per-failure next step (PadCTS v1.3.8 · NextStop v0.1.28),
// v0.3.3 five records + counted filter chips + recent success-rate line (SmoothOS v0.4.9 cross-patch),
// v0.3.4 elapsed ms measured on the monotonic clock + diagnostics check summary (PayCal v0.5.6),
// and v0.3.5 token masking + full failure detail + failure-detail dialog helpers + timeout budget
// label + diagnostics share template (PadCTS v1.3.11/v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29).
// v0.3.12 — ten check records (drop-oldest guard at 16,384 JSON chars), check filter remembered
// in the "ui" prefs (update_history_filter), success-rate trend line, [진단 공유] header with the
// download failure-class counts + trend (PadCTS v1.3.20 · PayCal v0.6.5 parity).
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
 *   <li>v0.3.5 (PadCTS v1.3.11/v1.3.12 · NextStop v0.1.31 · PadRemote v0.1.29 cross-patch):
 *       {@link Record#detail} keeps the full failure reason (JSON {@code "detail"}, up to
 *       {@link #MAX_DETAIL_CHARS} 400 chars) and every failure reason passes through {@link
 *       #maskTokens(String)} (GitHub tokens, Authorization / X-Api-Key headers, Bearer tokens,
 *       URL user:pass, secret query parameters; idempotent) in the order clean → mask → clip;
 *       {@link #detailTitle(Record)} · {@link #detailMessage(Record, String)} · {@link
 *       #detailA11y(Record, String)} drive the failure-detail dialog; a timeout record's reason
 *       names the check budget ({@code 시간 초과 (16초 예산)}); {@link #diagShareSubject(String)}
 *       and {@link #diagShareBody(String, String, String, List)} build the share subject and
 *       header; {@link #MAX_RAW_CHARS} is 8,192 so five worst-case records still round-trip.</li>
 * </ul>
 */
public final class UpdateHistory {
  private UpdateHistory() {}

  /** Entries kept for the card (v0.3.3: five lines; v0.3.12: ten lines). */
  public static final int MAX_RECORDS = 10;
  /** v0.3.3: GitHub hosts whose bare host name is a desktop-JVM UnknownHostException message. */
  private static final String[] GITHUB_HOSTS = {
    "api.github.com", "github.com", "objects.githubusercontent.com",
    "release-assets.githubusercontent.com"
  };
  /** v0.3.2: filter values for the check-history chips (전체 · 성공 · 실패). */
  public static final String FILTER_ALL = "all";
  public static final String FILTER_SUCCESS = "success";
  public static final String FILTER_FAILURE = "failure";
  /**
   * v0.3.13 (PayCal v0.6.6 · PadCTS v1.3.21 parity): check-history failure-class filter keys —
   * HTTP 403 · HTTP 5xx · 시간 초과 · 오프라인 · 그 밖의 실패. Every failed check lands in exactly one
   * class; a successful check belongs to none.
   */
  public static final String FILTER_HTTP_403 = "http403";
  public static final String FILTER_HTTP_5XX = "http5xx";
  public static final String FILTER_TIMEOUT = "timeout";
  public static final String FILTER_OFFLINE = "offline";
  /**
   * v0.3.15 (PayCal v0.6.9 · PadCTS v1.3.24 parity): check-history failure-class key for a
   * secure connection (TLS) failure — its own chip and count, separate from 그 밖의 실패.
   */
  public static final String FILTER_TLS = "tls";
  public static final String FILTER_OTHER = "other";
  private static final String[] CATEGORY_FILTER_KEYS = {
    FILTER_HTTP_403, FILTER_HTTP_5XX, FILTER_TIMEOUT, FILTER_OFFLINE, FILTER_TLS, FILTER_OTHER
  };
  /**
   * v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): the shared "ui" preference that remembers
   * the selected check-history filter across app restarts — the same key PadCTS and PayCal use
   * ({@code update_history_filter}). Accepts only one of the three filter keys and at most
   * {@link #MAX_FILTER_CHARS} characters ({@link #sanitizeStoredFilter(String)}); a damaged or
   * unknown value is cleaned away at start-up, and [기록 비우기] resets it to 전체.
   */
  public static final String PREF_FILTER = "update_history_filter";
  /** v0.3.12: longest stored filter value accepted (the longest real key is "failure" = 7). */
  public static final int MAX_FILTER_CHARS = 16;
  /** Longest failure reason on one line (surrogate-safe clip with an ellipsis). */
  public static final int MAX_ERROR_CHARS = 120;
  /** v0.3.5: longest failure reason shown in the detail dialog (stored as JSON "detail"). */
  public static final int MAX_DETAIL_CHARS = 400;
  /**
   * v0.3.4: sane upper bound for a stored check elapsed time — the check itself is budgeted at
   * {@link UpdateCheck#TOTAL_MS} (16 s), so anything past 60 s is a damaged value and is not shown.
   */
  public static final long MAX_ELAPSED_MS = 60000L;
  /**
   * Stored history text longer than this is treated as damaged and not read.
   *
   * <p>v0.3.5: raised from 4,096 to 8,192 so five worst-case records (120-char error + 400-char
   * detail, each quote/backslash JSON-escaped to two characters) still round-trip; at 4,096 a
   * hostile failure text could push the stored JSON over the limit and the next check would
   * silently drop the four older records. v0.3.12: raised to 16,384 for ten records, and
   * {@link #append} now drops the oldest records whenever the serialized value would exceed it.
   */
  public static final int MAX_RAW_CHARS = 16384;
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
    /**
     * v0.3.5: the full, token-masked failure reason for the detail dialog (up to {@link
     * #MAX_DETAIL_CHARS}); equals {@link #error} for old records and direct constructions and ""
     * for a successful check.
     */
    public final String detail;

    public Record(boolean ok, long atMs, String error) {
      this(ok, atMs, error, 0L);
    }

    /** v0.3.4: a record with the check's elapsed time in milliseconds. */
    public Record(boolean ok, long atMs, String error, long elapsedMs) {
      this(ok, atMs, error, elapsedMs, null);
    }

    /** v0.3.5: a record with the check's elapsed time and the full failure detail. */
    public Record(boolean ok, long atMs, String error, long elapsedMs, String detail) {
      this.ok = ok;
      this.atMs = atMs;
      this.error = error == null ? "" : error;
      this.elapsedMs = cleanElapsed(elapsedMs);
      String d = detail == null ? "" : detail;
      this.detail = ok ? "" : (d.isEmpty() ? this.error : d);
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
   * and folds whitespace runs into single spaces, {@link #maskTokens(String)} masks credentials,
   * and the result is clipped to {@link #MAX_ERROR_CHARS} (surrogate safe, with an ellipsis).
   * Never null. The order is always clean → mask → clip (v0.3.5), so a credential cut in half by
   * the clip can never escape the mask.
   */
  public static String sanitizeError(String raw) {
    String base = sanitizeDetailBase(raw);
    return base.length() > MAX_ERROR_CHARS ? cutWithEllipsis(base, MAX_ERROR_CHARS) : base;
  }

  /**
   * v0.3.5: the full failure reason for the detail dialog — the same cleaning and token masking
   * as {@link #sanitizeError(String)}, capped at {@link #MAX_DETAIL_CHARS} (400, surrogate
   * safe). Never null.
   */
  public static String sanitizeDetail(String raw) {
    String base = sanitizeDetailBase(raw);
    return base.length() > MAX_DETAIL_CHARS ? cutWithEllipsis(base, MAX_DETAIL_CHARS) : base;
  }

  /** Cleaned + token-masked text capped at the raw-inspection limit; not yet clipped to a field. */
  private static String sanitizeDetailBase(String raw) {
    if (raw == null) return "";
    String bounded =
        raw.length() > MAX_RAW_ERROR_CHARS ? raw.substring(0, MAX_RAW_ERROR_CHARS) : raw;
    return maskTokens(Diagnostic.clean(bounded));
  }

  // ---- v0.3.5: token masking for failure details (PadCTS v1.3.11 parity)

  /** GitHub tokens (ghp_/gho_/ghu_/ghs_/ghr_/github_pat_) — the whole token after the prefix is masked. */
  private static final Pattern GITHUB_TOKEN =
      Pattern.compile("(?i)\\b(gh[pousr]_|github_pat_)[A-Za-z0-9_]{8,}");
  /**
   * "Authorization: Bearer x" / "authorization=token x" / "X-Api-Key: x" header values.
   * v0.3.6 (PadCTS v1.3.13 · PadFont v1.3.10 · NextStop v0.1.32 cross-patch): the value may be a
   * single character ({1,}) — a short {@code X-Api-Key: ab} or {@code X-Auth-Token: z} used to
   * slip past the old {4,} minimum and stay readable. An already-masked "***" stays "***".
   * v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): a value that already
   * ends in a masked token ({@code ghp_***}, produced by the GitHub-token rule above) or a longer
   * run of stars ({@code ******}, stored by v0.3.6) is consumed as ONE value, so the header reads
   * {@code Bearer ***} instead of the double-masked {@code Bearer ******}.
   */
  private static final Pattern AUTH_HEADER =
      Pattern.compile(
          "(?i)\\b((?:proxy-)?authorization\\s*[:=]\\s*|(?:x-api-key|x-auth-token)\\s*[:=]\\s*)"
              + "(?:(bearer|token|basic)\\s+)?"
              + "(?:[A-Za-z0-9._~+/=-]+\\*{3,}|[A-Za-z0-9._~+/=-]{1,}|\\*{3,})");
  /**
   * A bare "Bearer <token>" anywhere in the text (an already-masked "Bearer ***" is left as is).
   * v0.3.7: a masked token tail ({@code ghp_***}) and a legacy run of stars ({@code ******}) also
   * normalise to the single {@code Bearer ***}.
   */
  private static final Pattern BEARER =
      Pattern.compile(
          "(?i)\\b(bearer)\\s+"
              + "(?:[A-Za-z0-9._~+/=-]{8,}\\*{3,}|[A-Za-z0-9._~+/=-]{8,}"
              + "|[A-Za-z0-9._~+/=-]+\\*{3,}|\\*{3,})");
  /** Credentials inside a URL: https://user:pass@host → https://***@host. */
  private static final Pattern URL_USERINFO =
      Pattern.compile("(?i)\\b(https?://)[^/\\s:@]+:[^/\\s@]+@");
  /** Query / form parameter name=value pairs (the value is masked only for a secret-looking name). */
  private static final Pattern QUERY_PARAM =
      Pattern.compile("(?i)([?&;,\\s]|^)([A-Za-z0-9_.-]+)=([^&#\\s\"'<>]+)");

  /** v0.3.5: true for parameter names that carry a secret (token, signature, key, credential…). */
  static boolean sensitiveParamName(String name) {
    if (name == null) return false;
    String n = name.toLowerCase(Locale.ROOT);
    if (n.equals("key") || n.equals("sig") || n.equals("pwd") || n.equals("sas") || n.equals("sid")) {
      return true;
    }
    return n.contains("token")
        || n.contains("secret")
        || n.contains("signature")
        || n.contains("credential")
        || n.contains("password")
        || n.contains("passwd")
        || n.contains("auth")
        || n.contains("apikey")
        || n.contains("api_key")
        || n.endsWith("_key")
        || n.endsWith("_sig");
  }

  /**
   * v0.3.5: masks tokens and signatures in a (already cleaned) failure reason so the detail
   * dialog never shows a credential: GitHub tokens, Authorization / X-Api-Key header values, a
   * bare Bearer token, URL user:pass credentials and secret-looking query/form parameter values
   * (token, access_token, sig, signature, X-Amz-Signature, X-Amz-Credential, key, api_key,
   * password…). Non-secret parameters (sp, sv, se, sr…) stay readable. Idempotent, never null.
   */
  public static String maskTokens(String raw) {
    if (raw == null || raw.isEmpty()) return "";
    String s = raw;
    s = GITHUB_TOKEN.matcher(s).replaceAll("$1***");
    s = replaceAuthHeader(s);
    s = BEARER.matcher(s).replaceAll("$1 ***");
    s = URL_USERINFO.matcher(s).replaceAll("$1***@");
    s = maskQueryParams(s);
    return s;
  }

  private static String replaceAuthHeader(String s) {
    Matcher m = AUTH_HEADER.matcher(s);
    StringBuffer sb = new StringBuffer();
    while (m.find()) {
      String scheme = m.group(2);
      String masked = m.group(1) + (scheme == null ? "" : scheme + " ") + "***";
      m.appendReplacement(sb, Matcher.quoteReplacement(masked));
    }
    m.appendTail(sb);
    return sb.toString();
  }

  private static String maskQueryParams(String s) {
    Matcher m = QUERY_PARAM.matcher(s);
    StringBuffer sb = new StringBuffer();
    boolean changed = false;
    while (m.find()) {
      String name = m.group(2);
      if (sensitiveParamName(name)) {
        m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + name + "=***"));
        changed = true;
      }
    }
    if (!changed) return s;
    m.appendTail(sb);
    return sb.toString();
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
    // v0.3.13 audit: classification inspects the full detail cap (400 chars, sanitizeDetail)
    // instead of the 120-char card error cap, so a status cue or timeout wording that sits past
    // 120 characters in the stored detail is still classified and counted in the right chip.
    String error = sanitizeDetail(rawError);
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
    // v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): a fetched .sha256 asset whose own content
    // is damaged (sha-asset:len65 · name · two · empty · format) is its own failure — checksum
    // file damaged. The API digest disagreeing with the checksum asset and a downloaded file
    // whose actual SHA-256 did not match get their own labels too, separate from each other.
    if (lower.contains("sha-asset:") || lower.contains("checksum file damaged")) {
      return "update_reason_sha_asset";
    }
    if (containsAny(lower, "digest-disagree", "api digest mismatch",
        "sha-256 asset and api digest disagree")) {
      return "update_reason_digest_mismatch";
    }
    if (containsAny(lower, "sha-256 mismatch", "sha256 mismatch", "checksum mismatch")) {
      return "update_reason_checksum_mismatch";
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
    // v0.3.5 (PadCTS v1.3.11 cross-patch): a timeout record names the whole-check time budget.
    if ("update_reason_timeout".equals(key)) return timeoutBudgetLabel();
    return Lang.t(key);
  }

  /** v0.3.5: localized timeout reason with the check's time budget — 시간 초과 (16초 예산). */
  public static String timeoutBudgetLabel() {
    return Lang.f("update_reason_timeout_budget", UpdateCheck.TOTAL_MS / 1000);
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
    return httpCode(sanitizeDetail(rawError).toLowerCase(Locale.ROOT));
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
    if (!rec.ok) {
      // v0.3.14 audit: the stored detail (up to 400 chars) is classified first, the same source
      // failureCategory uses, so a cue past the 120-char card error still names the right reason.
      String why = reasonLabel(classifySource(rec));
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
    if (isCategoryFilter(filter)) return filter;
    return FILTER_ALL;
  }

  /** v0.3.12: true when {@code raw} is exactly one of the check-filter keys within the length cap. */
  public static boolean isValidFilter(String raw) {
    if (raw == null || raw.isEmpty() || raw.length() > MAX_FILTER_CHARS) return false;
    if (FILTER_ALL.equals(raw) || FILTER_SUCCESS.equals(raw) || FILTER_FAILURE.equals(raw)) return true;
    return isCategoryFilter(raw);
  }

  /** v0.3.13: number of check failure-class filter chips (5). */
  public static int categoryFilterCount() {
    return CATEGORY_FILTER_KEYS.length;
  }

  /** v0.3.13: failure-class filter key at {@code index} (403 · 5xx · timeout · offline · other), or "". */
  public static String categoryFilterKeyAt(int index) {
    return index < 0 || index >= CATEGORY_FILTER_KEYS.length ? "" : CATEGORY_FILTER_KEYS[index];
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the check filter after one chip tap — tapping the already
   * selected failure-class chip clears back to 전체, any other tap selects the tapped filter
   * (normalized). Base chips (전체 · 성공 · 실패) never toggle off.
   */
  public static String toggleClassFilter(String current, String tapped) {
    String f = normalizeFilter(tapped);
    if (!isCategoryFilter(f)) return f;
    return f.equals(normalizeFilter(current)) ? FILTER_ALL : f;
  }

  /** v0.3.13: true when {@code filter} is one of the five check failure-class keys. */
  public static boolean isCategoryFilter(String filter) {
    if (filter == null) return false;
    for (String k : CATEGORY_FILTER_KEYS) {
      if (k.equals(filter)) return true;
    }
    return false;
  }

  /**
   * v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): true when a failure reason names an HTTP
   * 5xx status (500–599) — {@code HTTP 500 / timed out} is 5xx because HTTP is checked first.
   */
  public static boolean isHttp5xx(String rawError) {
    int code = httpStatus(rawError);
    return code >= 500 && code <= 599;
  }

  /**
   * v0.3.13: the failure-class filter key of one failed check reason — HTTP 403 · HTTP 5xx ·
   * 시간 초과 · 오프라인 · 그 밖의 실패. Every failure lands in exactly one class (an empty or
   * unclassified reason is 그 밖의 실패).
   */
  public static String failureCategory(String rawError) {
    String key = failureReasonKey(rawError);
    if ("update_reason_http_403".equals(key)) return FILTER_HTTP_403;
    if ("update_reason_http".equals(key)) {
      return isHttp5xx(rawError) ? FILTER_HTTP_5XX : FILTER_OTHER;
    }
    if ("update_reason_timeout".equals(key)) return FILTER_TIMEOUT;
    if ("update_reason_offline".equals(key)) return FILTER_OFFLINE;
    // v0.3.15 (PayCal v0.6.9 · PadCTS v1.3.24 parity): TLS (secure connection) failures get their
    // own class instead of hiding inside 그 밖의 실패. HTTP status and timeout were decided above.
    if ("update_reason_tls".equals(key)) return FILTER_TLS;
    return FILTER_OTHER;
  }

  /**
   * v0.3.13: the failure class of one check record — "" for a successful check or null. The
   * full stored detail is inspected first (it keeps up to 400 chars while the card error is
   * capped at 120), so a failure whose classifying status sits past the 120-char error clip is
   * still placed in the right class; the error is the fallback for old records without detail.
   * v0.3.14: one shared {@link #classifySource(Record)} feeds the class, the next step, the title
   * and the card label so every surface reads the same text.
   */
  public static String failureCategory(Record rec) {
    if (rec == null || rec.ok) return "";
    return failureCategory(classifySource(rec));
  }

  /**
   * v0.3.14: the text a check failure is classified from — the stored detail (up to 400 chars,
   * the authoritative full reason) when it has content, otherwise the 120-char card error.
   */
  private static String classifySource(Record rec) {
    if (rec == null) return "";
    String raw = rec.detail == null ? "" : rec.detail.trim();
    if (raw.isEmpty()) raw = rec.error == null ? "" : rec.error;
    return raw;
  }

  /** v0.3.13: localized chip name of a failure-class key (HTTP 403 · HTTP 5xx · 시간 초과 · 오프라인 · 그 밖의 실패), or "". */
  public static String categoryLabel(String category) {
    if (category == null) return "";
    for (String k : CATEGORY_FILTER_KEYS) {
      if (k.equals(category)) {
        if (FILTER_HTTP_403.equals(k)) return Lang.t("update_dl_class_http_403");
        if (FILTER_HTTP_5XX.equals(k)) return Lang.t("update_dl_class_http_5xx");
        if (FILTER_TIMEOUT.equals(k)) return Lang.t("update_dl_class_timeout");
        if (FILTER_OFFLINE.equals(k)) return Lang.t("update_reason_offline");
        if (FILTER_TLS.equals(k)) return Lang.t("update_dl_class_tls");
        return Lang.t("update_dl_class_other");
      }
    }
    return "";
  }

  /**
   * v0.3.12: a filter value read back from prefs — the key itself when valid, or "" for a
   * damaged / unknown / over-long value so the caller removes it instead of keeping garbage.
   */
  public static String sanitizeStoredFilter(String raw) {
    return isValidFilter(raw) ? raw : "";
  }

  /**
   * v0.3.14 (PadCTS v1.3.23 · PadFont v1.3.20 parity): the start-up hygiene decision for one
   * stored filter value — an exact valid key stays as it is, a padded value whose trimmed text is
   * a valid key ({@code " http5xx "}) migrates to the trimmed key once, and anything else
   * (non-String, unknown, over-long) returns "" so the caller removes the pref.
   */
  public static String migrateStoredFilter(Object raw) {
    if (!(raw instanceof String)) return "";
    String text = (String) raw;
    if (isValidFilter(text)) return text;
    String trimmed = text.trim();
    return isValidFilter(trimmed) ? trimmed : "";
  }

  /**
   * v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): the filter actually shown for the check
   * history. All three chips (전체 · 성공 · 실패) are always drawn, so the restored selection is
   * kept as it is even with 0 successes or an empty history; only an unknown value falls back
   * to 전체 ({@link #normalizeFilter(String)}).
   */
  public static String effectiveFilter(String saved, List<Record> records) {
    String f = normalizeFilter(saved);
    if (FILTER_ALL.equals(f) || FILTER_SUCCESS.equals(f) || FILTER_FAILURE.equals(f)) return f;
    if (validCount(records) == 0) return f;
    if (count(records, f) > 0) return f;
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
    if (FILTER_HTTP_403.equals(f)) return "update_dl_class_http_403";
    if (FILTER_HTTP_5XX.equals(f)) return "update_dl_class_http_5xx";
    if (FILTER_TIMEOUT.equals(f)) return "update_dl_class_timeout";
    if (FILTER_OFFLINE.equals(f)) return "update_reason_offline";
    if (FILTER_TLS.equals(f)) return "update_dl_class_tls";
    if (FILTER_OTHER.equals(f)) return "update_dl_class_other";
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
    int seen = 0;
    for (Record r : source) {
      if (r == null) continue;
      // v0.3.12: the filter never looks past the newest MAX_RECORDS (10) stored records.
      if (seen >= MAX_RECORDS) break;
      seen++;
      if (FILTER_SUCCESS.equals(f) && !r.ok) continue;
      if (FILTER_FAILURE.equals(f) && r.ok) continue;
      if (isCategoryFilter(f) && (r.ok || !f.equals(failureCategory(r)))) continue;
      out.add(r);
    }
    return Collections.unmodifiableList(out);
  }

  /** Lang key of the honest empty-filter line, or "" for 전체 (which is never empty). */
  public static String emptyFilterKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_SUCCESS.equals(f)) return "update_hist_empty_success";
    if (FILTER_FAILURE.equals(f)) return "update_hist_empty_failure";
    if (isCategoryFilter(f)) return "update_dl_filter_empty";
    return "";
  }

  /** Localized empty-filter line ("" for 전체). Never null. */
  public static String emptyFilterText(String filter) {
    String key = emptyFilterKey(filter);
    if (key.isEmpty()) return "";
    if ("update_dl_filter_empty".equals(key)) return Lang.f(key, categoryLabel(normalizeFilter(filter)));
    return Lang.t(key);
  }

  /**
   * v0.3.13: the check failure-class chips the card draws — only classes with at least one match
   * in the newest {@link #MAX_RECORDS} window, in chip order; empty when nothing failed. A chosen
   * class that rotated out is already returned to 전체 by {@link #effectiveFilter}, so no orphan
   * zero-count chip is drawn.
   */
  public static List<String> visibleCategoryFilters(List<Record> records, String selected) {
    List<String> out = new ArrayList<>();
    if (failureCount(records) == 0) return out;
    for (String k : CATEGORY_FILTER_KEYS) {
      if (count(records, k) > 0) out.add(k);
    }
    return out;
  }

  /** v0.3.13: failed checks inside the newest {@link #MAX_RECORDS} window. */
  public static int failureCount(List<Record> records) {
    if (records == null) return 0;
    int seen = 0;
    int failures = 0;
    for (Record r : records) {
      if (r == null) continue;
      if (seen >= MAX_RECORDS) break;
      seen++;
      if (!r.ok) failures++;
    }
    return failures;
  }

  /** v0.3.13: localized TalkBack description of a check failure-class chip. */
  public static String filterDesc(String filter, List<Record> records) {
    String f = normalizeFilter(filter);
    int n = count(records, f);
    if (FILTER_ALL.equals(f)) return Lang.f("update_hist_filter_all_desc", n);
    if (FILTER_SUCCESS.equals(f)) return Lang.f("update_hist_filter_success_desc", n);
    if (FILTER_FAILURE.equals(f)) return Lang.f("update_hist_filter_failure_desc", n);
    return Lang.f("update_hist_filter_class_desc", categoryLabel(f), n);
  }

  /**
   * v0.3.13: per-class counts of the check failures — {@code HTTP 403 1 · HTTP 5xx 1 · 시간 초과 1 ·
   * 오프라인 1 · 그 밖의 실패 1} in chip order. "" for no record; the no-failure sentence when
   * nothing failed ({@link #langNoFailures()}).
   */
  public static String categoryCountsLine(List<Record> records) {
    if (validCount(records) == 0) return "";
    if (failureCount(records) == 0) return Lang.t("update_dl_no_failures");
    StringBuilder sb = new StringBuilder();
    for (String k : CATEGORY_FILTER_KEYS) {
      if (sb.length() > 0) sb.append(" \u00b7 ");
      sb.append(categoryLabel(k)).append(' ').append(count(records, k));
    }
    return sb.toString();
  }

  /**
   * v0.3.15 (PadCTS v1.3.24 · PadFont v1.3.21 parity): the compact [기록 요약] check failure-class
   * line — only the classes that actually have records, in chip order (e.g. {@code HTTP 5xx 1}).
   * "" when nothing failed. The zero-padded list stays in {@link #categoryCountsLine} for the
   * [진단 공유] header.
   */
  public static String summaryCategoryLine(List<Record> records) {
    if (failureCount(records) == 0) return "";
    StringBuilder sb = new StringBuilder();
    for (String k : CATEGORY_FILTER_KEYS) {
      int n = count(records, k);
      if (n <= 0) continue;
      if (sb.length() > 0) sb.append(" \u00b7 ");
      sb.append(categoryLabel(k)).append(' ').append(n);
    }
    return sb.toString();
  }

  /** v0.3.13: [진단 공유] header line for the check failure classes — {@code 확인 실패 분류: …}; "" for no record. */
  public static String diagShareCheckLine(List<Record> records) {
    String counts = categoryCountsLine(records);
    if (counts.isEmpty()) return "";
    return Lang.f("update_diag_check_classes", counts);
  }

  /** v0.3.13: [되돌리기] confirmation title after the check records were cleared. */
  public static String clearUndoTitle() {
    return Lang.t("update_history_clear_undo_title");
  }

  /** v0.3.13: one-time undo explanation for {@code count} cleared check records, or "" for 0. */
  public static String clearUndoBody(int count) {
    if (count <= 0) return "";
    return Lang.f("update_history_clear_undo_body", count);
  }

  /** v0.3.13: toast after [되돌리기] restored the cleared check records (or none were left). */
  public static String undoDoneToast(int count) {
    return count > 0 ? Lang.f("update_history_undo_done", count) : Lang.t("update_history_undo_none");
  }

  /** v0.3.2: the newest failed record in a newest-first list, or null when every check succeeded. */
  public static Record newestFailure(List<Record> source) {
    if (source == null) return null;
    int seen = 0;
    for (Record r : source) {
      if (r == null) continue;
      // v0.3.12: only the newest MAX_RECORDS (10) records are considered.
      if (seen >= MAX_RECORDS) break;
      seen++;
      if (!r.ok) return r;
    }
    return null;
  }

  /**
   * v0.3.2: Lang key of the one-line next step for a failure reason — offline, HTTP 403 and timed
   * out each get their own guidance. v0.3.13: HTTP 5xx names the server error. v0.3.14 (PayCal
   * v0.6.7 parity): every remaining non-blank failure ({@code 그 밖의 실패} — TLS, unexpected
   * response, blocked address, other HTTP 4xx, unknown) gets the dedicated other-class guidance;
   * only a blank reason returns "" so the card never guesses without a reason.
   */
  public static String nextActionKey(String rawError) {
    String key = failureReasonKey(rawError);
    if ("update_reason_offline".equals(key)) return "update_next_offline";
    if ("update_reason_http_403".equals(key)) return "update_next_http_403";
    if ("update_reason_timeout".equals(key)) return "update_next_timeout";
    // v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): an HTTP 5xx check failure names the
    // server error and points at [업데이트 확인] again shortly.
    if (isHttp5xx(rawError)) return "update_next_http_5xx";
    // v0.3.15 (PayCal v0.6.9 · PadCTS v1.3.24 parity): a TLS (secure connection) failure has its
    // own sentence now that TLS is a separate class.
    if ("update_reason_tls".equals(key)) return "update_next_tls";
    if (sanitizeDetail(rawError).isEmpty()) return "";
    return "update_next_other";
  }

  /**
   * v0.3.14 (PayCal v0.6.7 parity): Lang key of the next step for one check failure-class filter
   * (HTTP 403 · HTTP 5xx · 시간 초과 · 오프라인 · 그 밖의 실패), or "" for any other value.
   */
  public static String categoryNextActionKey(String category) {
    if (FILTER_HTTP_403.equals(category)) return "update_next_http_403";
    if (FILTER_HTTP_5XX.equals(category)) return "update_next_http_5xx";
    if (FILTER_TIMEOUT.equals(category)) return "update_next_timeout";
    if (FILTER_OFFLINE.equals(category)) return "update_next_offline";
    if (FILTER_TLS.equals(category)) return "update_next_tls";
    if (FILTER_OTHER.equals(category)) return "update_next_other";
    return "";
  }

  /** v0.3.14: localized next step of one check failure class, or "" for a non-class value. */
  public static String categoryNextAction(String category) {
    String key = categoryNextActionKey(category);
    return key.isEmpty() ? "" : Lang.t(key);
  }

  /**
   * Localized next step for one failed record. v0.3.14: the stored detail (400 chars) is read
   * before the 120-char error, and a failed record with no reason at all still gets the
   * other-class guidance (PayCal inlineAction(Record) parity). "" only for null / success.
   */
  public static String nextAction(Record rec) {
    if (rec == null || rec.ok) return "";
    String key = nextActionKey(classifySource(rec));
    if (key.isEmpty()) key = "update_next_other";
    return Lang.t(key);
  }

  // ---------------------------------------------------------------- v0.3.6 collapsible history

  /**
   * v0.3.6 (PadCTS v1.3.11 · NextStop v0.1.32 parity): the shown history collapses to its newest
   * row once it has at least this many valid records (3 or more).
   */
  public static final int MIN_COLLAPSE_RECORDS = 3;

  /**
   * v0.3.6: true when the shown history has at least {@link #MIN_COLLAPSE_RECORDS} (3) valid
   * records and can be collapsed to the newest one. Null lists and null records are skipped.
   */
  public static boolean collapsible(List<Record> shown) {
    if (shown == null) return false;
    int n = 0;
    for (Record r : shown) {
      if (r != null && ++n >= MIN_COLLAPSE_RECORDS) return true;
    }
    return false;
  }

  /**
   * v0.3.6: the rows to draw — collapsed ({@code expanded=false}) keeps only the newest valid
   * record, expanded returns every valid record (at most {@link #MAX_RECORDS}). Null lists and
   * null records are skipped; the result is read-only and the source list is never trimmed.
   */
  public static List<Record> visibleRecords(List<Record> shown, boolean expanded) {
    List<Record> out = new ArrayList<>();
    if (shown == null) return Collections.unmodifiableList(out);
    for (Record r : shown) {
      if (r == null) continue;
      out.add(r);
      if (!expanded || out.size() >= MAX_RECORDS) break;
    }
    return Collections.unmodifiableList(out);
  }

  /** v0.3.6: the collapse toggle label — 자세히 보기 when collapsed, 접기 when expanded. */
  public static String toggleLabel(boolean expanded) {
    return Lang.t(expanded ? "update_history_less" : "update_history_more");
  }

  /** v0.3.6: TalkBack description of the collapse toggle — 확인 기록 5건 자세히 보기. */
  public static String toggleA11y(List<Record> shown, boolean expanded) {
    int n = validCount(shown);
    int hidden = hiddenCount(shown, expanded);
    // v0.3.7: while collapsed the TalkBack label carries the hidden row count too
    // ("확인 기록 5건, 아래 4건 더 있음, 자세히 보기").
    if (hidden > 0) {
      return Lang.f("update_history_toggle_a11y_hidden", n, hidden, toggleLabel(false));
    }
    return Lang.f("update_history_toggle_a11y", n, toggleLabel(expanded));
  }

  /**
   * v0.3.7 (v0.3.6 next candidate 3): how many valid rows the collapsed history hides — the valid
   * record count minus the single visible newest row when the list is collapsible and not
   * expanded. 0 when expanded, when fewer than {@link #MIN_COLLAPSE_RECORDS} rows exist, or for
   * a null list; null slots are skipped.
   */
  public static int hiddenCount(List<Record> shown, boolean expanded) {
    int n = validCount(shown);
    if (expanded || n < MIN_COLLAPSE_RECORDS) return 0;
    return Math.max(0, n - visibleRecords(shown, false).size());
  }

  /**
   * v0.3.7: the caption under the collapsed history — {@code 아래 4건 더 있음} (6 languages)
   * while rows are hidden, otherwise "" so the card draws nothing.
   */
  public static String hiddenCaption(List<Record> shown, boolean expanded) {
    int hidden = hiddenCount(shown, expanded);
    return hidden > 0 ? Lang.f("update_history_hidden_more", hidden) : "";
  }

  /** Number of non-null records in the list (bounded by {@link #MAX_RECORDS}). */
  private static int validCount(List<Record> shown) {
    int n = 0;
    if (shown != null) {
      for (Record r : shown) {
        if (r == null) continue;
        if (++n >= MAX_RECORDS) break;
      }
    }
    return n;
  }

  // ------------------------------------------------- v0.3.9 record-area compression

  /**
   * v0.3.9 (v0.3.8 next candidate 2): the update card's two record blocks (check history and
   * download history) compress into one summary line + [기록 펼치기]/[기록 접기] toggle once BOTH
   * hold at least this many valid records. Below the threshold either side keeps its normal
   * block (the check history still has its own row collapse).
   */
  public static final int MIN_COMPRESS_RECORDS = 3;

  /**
   * v0.3.9: true when the check history and the download history BOTH have at least
   * {@link #MIN_COMPRESS_RECORDS} valid records, so the record area can collapse to one line.
   * Null lists / null entries are skipped.
   */
  public static boolean recordsCompressible(
      List<Record> checks, List<DownloadHistory.Record> downloads) {
    return validCount(checks) >= MIN_COMPRESS_RECORDS
        && DownloadHistory.validCount(downloads) >= MIN_COMPRESS_RECORDS;
  }

  /**
   * v0.3.9: the one-line summary of the compressed record area —
   * {@code 확인 5건(성공률 60%) · 다운로드 3건(성공률 33%)} (six languages). Success means an ok
   * check / an {@code ok} download result; canceled and failed downloads count in the total
   * only. Both sides are counted over the newest stored records only and null entries are
   * skipped; an empty result is "" so the card draws nothing.
   */
  public static String recordsSummary(
      List<Record> checks, List<DownloadHistory.Record> downloads) {
    int checkTotal = 0;
    int checkOk = 0;
    if (checks != null) {
      for (Record r : checks) {
        if (r == null) continue;
        if (checkTotal >= MAX_RECORDS) break;
        checkTotal++;
        if (r.ok) checkOk++;
      }
    }
    int dlTotal = 0;
    int dlOk = 0;
    if (downloads != null) {
      for (DownloadHistory.Record r : downloads) {
        if (r == null) continue;
        // v0.3.14 audit (PayCal v0.6.7 parity): an unknown result code is not a valid outcome —
        // the same rule filter / statsLine / validCount use — so it never inflates this summary.
        if (DownloadHistory.normalizeResult(r.result).isEmpty()) continue;
        if (dlTotal >= DownloadHistory.MAX_RECORDS) break;
        dlTotal++;
        if (DownloadHistory.RESULT_OK.equals(r.result)) dlOk++;
      }
    }
    if (checkTotal == 0 && dlTotal == 0) return "";
    return Lang.f(
        "update_records_summary",
        checkTotal,
        percent(checkOk, checkTotal),
        dlTotal,
        percent(dlOk, dlTotal));
  }

  /** Rounded 0..100 percentage; 0 for an empty side. */
  private static int percent(int part, int total) {
    if (total <= 0) return 0;
    int pct = (int) Math.round(part * 100.0 / total);
    if (pct < 0) pct = 0;
    if (pct > 100) pct = 100;
    return pct;
  }

  /** v0.3.9: the compressed record area's toggle label — 기록 펼치기 when collapsed, 기록 접기 when open. */
  public static String recordsToggleLabel(boolean expanded) {
    return Lang.t(expanded ? "update_records_less" : "update_records_more");
  }

  /**
   * v0.3.9: TalkBack description of the record-area toggle —
   * {@code 기록 요약, 확인 5건 · 다운로드 3건, 기록 펼치기} (six languages), carrying both counts.
   */
  public static String recordsToggleA11y(
      List<Record> checks, List<DownloadHistory.Record> downloads, boolean expanded) {
    return Lang.f(
        "update_records_toggle_a11y",
        validCount(checks),
        DownloadHistory.validCount(downloads),
        recordsToggleLabel(expanded));
  }

  /**
   * v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): one localized line of a
   * download outcome for the card and the diagnostics report — {@code 성공 · 12-29 21:40 ·
   * PadGuard-0.3.7.apk}, {@code 취소 · 12-29 21:40}, {@code 실패 · 12-29 21:40 · 저장 공간 부족} or
   * {@code 실패 · 12-29 21:40 · HTTP 503}. An unknown result code or an empty time returns "".
   * Every value is cleaned before it is formatted; a failure reason goes through {@link
   * #reasonLabel(String)}.
   */
  public static String lastDownloadLine(
      String result, String fileName, String detail, String timeText) {
    String r = result == null ? "" : result.trim().toLowerCase(Locale.ROOT);
    String time = cleanLine(timeText);
    if (r.isEmpty() || time.isEmpty()) return "";
    if ("ok".equals(r)) {
      String file = sanitizeError(fileName);
      return Lang.f("update_last_dl_ok", time, file.isEmpty() ? "?" : file);
    }
    if ("canceled".equals(r)) return Lang.f("update_last_dl_canceled", time);
    if ("space".equals(r)) return Lang.f("update_last_dl_space", time);
    if (!"sha".equals(r) && !"failed".equals(r)) return "";
    String why = reasonLabel(sanitizeDetail(detail));
    if (why.isEmpty()) why = Lang.t("update_error_unknown");
    return Lang.f("update_last_dl_failed", time, why);
  }

  // ---------------------------------------------------------------- v0.3.5 failure-detail dialog

  /**
   * v0.3.5 (PadCTS v1.3.11 parity): failure-detail dialog title —
   * {@code 확인 실패 상세 · HTTP 403 (한도 초과·접근 거부)} when the reason is classified, otherwise
   * the plain {@code 확인 실패 상세}. Never null.
   */
  public static String detailTitle(Record rec) {
    if (rec == null || rec.ok) return Lang.t("update_detail_title_plain");
    // v0.3.14 audit: classify from the stored detail first (same text as the class and next step).
    String raw = classifySource(rec);
    String key = failureReasonKey(raw);
    if (key.isEmpty()) return Lang.t("update_detail_title_plain");
    return Lang.f("update_detail_title_fail", reasonLabel(raw));
  }

  /**
   * v0.3.5: the failure-detail dialog body — time (+ elapsed ms), result, the token-masked full
   * failure reason ({@link Record#detail}, fallback {@link Record#error}, up to 400 chars) and the
   * classified next step (offline · HTTP 403 · timeout only). Never null.
   */
  public static String detailMessage(Record rec, String timeText) {
    if (rec == null) return "";
    String t = cleanLine(timeText);
    StringBuilder sb = new StringBuilder();
    sb.append(Lang.t("update_detail_time"))
        .append(" \u00b7 ")
        .append(t.isEmpty() ? Lang.t("update_detail_unknown_time") : t);
    String elapsed = elapsedText(rec.elapsedMs);
    if (!elapsed.isEmpty()) sb.append(" \u00b7 ").append(elapsed);
    sb.append('\n')
        .append(Lang.t("update_detail_result"))
        .append(" \u00b7 ")
        .append(Lang.t(rec.ok ? "update_hist_ok" : "update_hist_fail"));
    if (!rec.ok) {
      String reason = sanitizeDetail(rec.detail);
      if (reason.isEmpty()) reason = sanitizeDetail(rec.error);
      sb.append("\n\n")
          .append(Lang.t("update_detail_reason"))
          .append('\n')
          .append(reason.isEmpty() ? Lang.t("update_detail_no_reason") : reason);
      String next = nextAction(rec);
      if (!next.isEmpty()) {
        sb.append("\n\n").append(Lang.t("update_next_title")).append('\n').append(next);
      }
    }
    return sb.toString();
  }

  /**
   * v0.3.5: TalkBack description of a history row — the visible line plus "tap to see the full
   * error reason (and next step)". Empty for null; successful rows keep their plain line.
   */
  public static String detailA11y(Record rec, String timeText) {
    if (rec == null) return "";
    String line = line(rec, timeText);
    if (rec.ok) return line;
    String tail =
        nextAction(rec).isEmpty()
            ? Lang.t("update_detail_open_a11y")
            : Lang.t("update_detail_open_a11y_next");
    return line + ". " + tail;
  }

  /** v0.3.5: the detail dialog's close button label. */
  public static String detailCloseLabel() {
    return Lang.t("update_detail_close");
  }

  /** v0.3.5: the detail dialog's copy button label. */
  public static String detailCopyLabel() {
    return Lang.t("update_detail_copy_btn");
  }

  /** One safe value line for the diagnostics/share header (cleaned, clipped to 300). */
  public static String cleanLine(String raw) {
    if (raw == null) return "";
    String bounded =
        raw.length() > MAX_RAW_ERROR_CHARS ? raw.substring(0, MAX_RAW_ERROR_CHARS) : raw;
    String clean = Diagnostic.clean(bounded);
    if (clean.length() > MAX_DIAG_LINE_CHARS) clean = cutWithEllipsis(clean, MAX_DIAG_LINE_CHARS);
    return clean;
  }

  // ---------------------------------------------------------------- v0.3.5 share template

  /**
   * v0.3.5 (PadCTS v1.3.12 cross-patch): one report line of the filter chip currently selected,
   * with its count — {@code 필터 선택: 전체 5} — or "" when there is no valid record. Every record
   * is still listed in the report whatever chip is chosen; the line only states which chip is
   * selected.
   */
  public static String filterStateLine(String filter, List<Record> records) {
    if (records == null) return "";
    int valid = 0;
    for (Record r : records) {
      if (r == null) continue;
      // v0.3.12 audit: the same newest-MAX_RECORDS window count() and filter() use.
      if (++valid >= MAX_RECORDS) break;
    }
    if (valid == 0) return "";
    // v0.3.14 audit (PadCTS v1.3.23 parity): the line states the filter that is actually shown —
    // a class filter whose records rotated out reads 전체 (effectiveFilter), never a ghost 0.
    String f = effectiveFilter(filter, records);
    return Lang.f("update_filter_state", chipLabel(f, records));
  }

  /** v0.3.5: the share subject of the update-card diagnostic report — {@code PadGuard v0.3.5 진단}. */
  public static String diagShareSubject(String version) {
    String v = safeShareVersion(version);
    return Lang.f("update_diag_subject", v.isEmpty() ? "?" : v);
  }

  /**
   * v0.3.5: the share body of the update-card diagnostic report — a header line (app version ·
   * 필터 선택: … · summary) above the masked report. "" when the report itself is empty (no empty
   * share). Never null.
   */
  public static String diagShareBody(
      String version, String report, String filter, List<Record> records) {
    return diagShareBody(version, report, filter, records, null);
  }

  /**
   * v0.3.12 (PayCal v0.6.5 parity): the same share body with a second header line for the
   * download history — {@code 다운로드 실패 분류: HTTP 403 1 · HTTP 5xx 0 · 시간 초과 1 · 체크섬 0 ·
   * 체크섬 파일 손상 0 · 저장 공간 부족 0 · 그 밖의 실패 0 · 성공률 추세 · 이전 9건 89% → 최신 1건 0% (하락)}
   * ({@link #diagShareDownloadLine}). Without download records this is exactly the 4-argument body.
   */
  public static String diagShareBody(
      String version,
      String report,
      String filter,
      List<Record> records,
      List<DownloadHistory.Record> downloads) {
    String rep = report == null ? "" : report.trim();
    if (rep.isEmpty()) return "";
    String v = safeShareVersion(version);
    StringBuilder header =
        new StringBuilder(cleanLine(Lang.f("update_diag_header", v.isEmpty() ? "?" : v)));
    if (records != null) {
      boolean any = false;
      for (Record r : records) {
        if (r != null) {
          any = true;
          break;
        }
      }
      if (any) {
        // v0.3.14 audit (PadCTS v1.3.23 · PayCal v0.6.7 parity): the share header states the
        // effective filter the card shows, so a vanished class selection can never leak a
        // ghost "HTTP 5xx 0" selection.
        String fs = filterStateLine(effectiveFilter(filter, records), records);
        if (!fs.isEmpty()) header.append(" \u00b7 ").append(cleanLine(fs));
        String sum = summaryLine(records);
        if (!sum.isEmpty()) header.append(" \u00b7 ").append(cleanLine(sum));
      }
    }
    // v0.3.13 (PayCal v0.6.6 parity): the check failure classes go on their own header line
    // right under the first line, then the download summary line.
    String checkLine = diagShareCheckLine(records);
    if (!checkLine.isEmpty()) header.append('\n').append(cleanLine(checkLine));
    String dlLine = diagShareDownloadLine(downloads);
    if (!dlLine.isEmpty()) header.append('\n').append(cleanLine(dlLine));
    return header + "\n\n" + rep;
  }

  /**
   * v0.3.12 (PayCal v0.6.5 parity): the download summary line of the [진단 공유] header — the
   * failure-class counts of the stored download records ({@link DownloadHistory#categoryCountsLine})
   * followed by the success-rate trend when two or more records exist. Empty when there is no
   * download record.
   */
  public static String diagShareDownloadLine(List<DownloadHistory.Record> downloads) {
    String counts = DownloadHistory.categoryCountsLine(downloads);
    if (counts.isEmpty()) return "";
    String line = Lang.f("update_diag_dl_classes", counts);
    String trend = DownloadHistory.trendLine(downloads);
    if (!trend.isEmpty()) line += " \u00b7 " + trend;
    return line;
  }

  /** A clean, short version string for the share subject/header (never raw stored text). */
  private static String safeShareVersion(String version) {
    if (version == null) return "";
    String v = cleanLine(version.trim());
    // v0.3.5 audit: the templates already say "v<version>" — a leading v/V is dropped so both
    // "0.3.5" and "v0.3.5" give "PadGuard v0.3.5 진단" instead of "vv0.3.5".
    if ((v.startsWith("v") || v.startsWith("V")) && v.length() > 1) v = v.substring(1).trim();
    if (v.length() > 24) {
      int end = 23;
      if (end > 0 && Character.isHighSurrogate(v.charAt(end - 1))) end--;
      v = v.substring(0, end).trim();
    }
    return v;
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
    int seen = 0;
    for (Record r : source) {
      if (r == null) continue;
      // v0.3.12: counted over the newest MAX_RECORDS (10) records only, the same window as filter().
      if (seen >= MAX_RECORDS) break;
      seen++;
      if (FILTER_SUCCESS.equals(f) && !r.ok) continue;
      if (FILTER_FAILURE.equals(f) && r.ok) continue;
      if (isCategoryFilter(f) && (r.ok || !f.equals(failureCategory(r)))) continue;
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

  // ---------------------------------------------------------------- v0.3.11 [기록 요약] dialog

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): one line of check statistics for the summary dialog —
   * {@code 최근 5건 중 성공 3건 (60%) · 평균 1,200 ms} over the newest {@link #MAX_RECORDS}
   * records, or the rate-only sentence when no record carries a sane elapsed time. "" for no record.
   */
  public static String checkStatsLine(List<Record> records) {
    if (records == null) return "";
    int total = 0;
    int ok = 0;
    long sum = 0L;
    int timed = 0;
    for (Record r : records) {
      if (r == null) continue;
      if (total >= MAX_RECORDS) break;
      total++;
      if (r.ok) ok++;
      long e = cleanElapsed(r.elapsedMs);
      if (e > 0L) {
        sum += e;
        timed++;
      }
    }
    if (total == 0) return "";
    int pct = percent(ok, total);
    if (timed == 0) return Lang.f("update_hist_summary", total, ok, pct);
    long avg = Math.round((double) sum / timed);
    if (avg < 0L) avg = 0L;
    return Lang.f(
        "update_summary_check_stats", total, ok, pct, String.format(Locale.ROOT, "%,d", avg));
  }

  /** v0.3.11: the newest (at most {@link #MAX_RECORDS}) valid records of a check history. */
  private static List<Record> topChecks(List<Record> records) {
    List<Record> top = new ArrayList<>();
    if (records == null) return top;
    for (Record r : records) {
      if (r == null) continue;
      top.add(r);
      if (top.size() >= MAX_RECORDS) break;
    }
    return top;
  }

  /**
   * v0.3.11: the check outcome counts for the summary dialog — {@code 전체 3 · 성공 2 · 실패 1}
   * (the same counted chip labels the card uses). "" for no record.
   */
  public static String checkCountsLine(List<Record> records) {
    List<Record> top = topChecks(records);
    if (top.isEmpty()) return "";
    return chipLabel(FILTER_ALL, top) + " \u00b7 " + chipLabel(FILTER_SUCCESS, top) + " \u00b7 "
        + chipLabel(FILTER_FAILURE, top);
  }

  /**
   * v0.3.11: the short label of the newest failed check (its classified reason, or the cleaned
   * error text), or "" when every stored check succeeded / the list is empty.
   */
  public static String newestFailureLabel(List<Record> records) {
    Record fail = newestFailure(records);
    if (fail == null) return "";
    String raw = sanitizeDetail(fail.detail);
    if (raw.isEmpty()) raw = sanitizeDetail(fail.error);
    String why = reasonLabel(raw);
    return why.isEmpty() ? Lang.t("update_error_unknown") : why;
  }

  /**
   * v0.3.12 (PayCal v0.6.5 · PadCTS v1.3.20 parity): the success-rate trend within the stored
   * check window (at most {@link #MAX_RECORDS}) — how the newest check compares with the older
   * ones, e.g. {@code 확인 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)} (six languages).
   * Empty when fewer than two valid records exist.
   */
  public static String checkTrendLine(List<Record> records) {
    List<Record> valid = topChecks(records);
    if (valid.size() < 2) return "";
    int newestPct = valid.get(0).ok ? 100 : 0;
    int olderOk = 0;
    for (int i = 1; i < valid.size(); i++) {
      if (valid.get(i).ok) olderOk++;
    }
    int olderTotal = valid.size() - 1;
    int olderPct = percent(olderOk, olderTotal);
    String dir =
        newestPct > olderPct
            ? Lang.t("update_trend_up")
            : (newestPct < olderPct ? Lang.t("update_trend_down") : Lang.t("update_trend_same"));
    return Lang.f("update_check_trend", olderTotal, olderPct, newestPct, dir);
  }

  /**
   * v0.3.11 ([기록 요약] dialog, PadCTS v1.3.19 · PayCal v0.6.3 parity): both record blocks in
   * one screen — recent success rate · average ms, outcome counts and the newest failure of the
   * check history and of the download history, each side shown as 없음 when it has no record.
   * v0.3.12: each side with two or more records also carries its success-rate trend line right
   * under the stats line ({@link #checkTrendLine} · {@link DownloadHistory#trendLine}). Pure
   * Java; every value is cleaned to one line. Always returns a non-empty body.
   */
  public static String summaryDialogBody(
      List<Record> checks, List<DownloadHistory.Record> downloads) {
    return summaryDialogBody(checks, downloads, null, null);
  }

  /**
   * v0.3.14 (PayCal v0.6.7 · PadFont v1.3.20 parity): the same summary body with the selected
   * filters stated — each block adds {@code 필터 선택: …} under its success-rate trend. A null
   * filter omits that side's line, so the 2-argument result keeps its original lines.
   */
  public static String summaryDialogBody(
      List<Record> checks,
      List<DownloadHistory.Record> downloads,
      String checkFilter,
      String downloadFilter) {
    String none = Lang.t("update_summary_none");
    StringBuilder sb = new StringBuilder();
    String checkStats = checkStatsLine(checks);
    sb.append(Lang.f("update_summary_check_head", checkStats.isEmpty() ? none : checkStats));
    if (!checkStats.isEmpty()) {
      List<Record> top = topChecks(checks);
      String checkTrend = cleanLine(checkTrendLine(top));
      if (!checkTrend.isEmpty()) sb.append('\n').append(checkTrend);
      if (checkFilter != null) {
        String fs = cleanLine(filterStateLine(checkFilter, top));
        if (!fs.isEmpty()) sb.append('\n').append(fs);
      }
      String counts = cleanLine(checkCountsLine(top));
      if (!counts.isEmpty()) {
        sb.append('\n').append(Lang.f("update_summary_counts", counts));
      }
      String fail = cleanLine(newestFailureLabel(top));
      sb.append('\n')
          .append(Lang.f("update_summary_newest_check_fail", fail.isEmpty() ? none : fail));
      // v0.3.13 (PayCal v0.6.6 parity): the check failure classes are summarised under the
      // newest-failure line whenever at least one check failed. v0.3.15: compact — only the
      // classes that actually have records (PadCTS v1.3.24 · PadFont v1.3.21 parity).
      if (failureCount(top) > 0) {
        sb.append('\n')
            .append(
                Lang.f(
                    "update_summary_check_classes",
                    cleanLine(summaryCategoryLine(top))));
      }
    }
    sb.append("\n\n");
    String dlStats = DownloadHistory.statsLine(downloads);
    sb.append(Lang.f("update_summary_dl_head", dlStats.isEmpty() ? none : dlStats));
    if (!dlStats.isEmpty()) {
      String dlTrend = cleanLine(DownloadHistory.trendLine(downloads));
      if (!dlTrend.isEmpty()) sb.append('\n').append(dlTrend);
      if (downloadFilter != null) {
        String dfs = cleanLine(DownloadHistory.filterStateLine(downloadFilter, downloads));
        if (!dfs.isEmpty()) sb.append('\n').append(dfs);
      }
      String counts = cleanLine(DownloadHistory.summaryCountsLine(downloads));
      if (!counts.isEmpty()) {
        sb.append('\n').append(Lang.f("update_summary_counts", counts));
      }
      String fail = cleanLine(DownloadHistory.newestFailureLabel(downloads));
      sb.append('\n')
          .append(Lang.f("update_summary_newest_dl_fail", fail.isEmpty() ? none : fail));
      // v0.3.15 (PadCTS v1.3.24 · PadFont v1.3.21 parity): the download failure classes are
      // summarised under the newest-failure line too, compact and only when something failed.
      if (DownloadHistory.failureCount(downloads) > 0) {
        sb.append('\n')
            .append(
                Lang.f(
                    "update_summary_dl_classes",
                    cleanLine(DownloadHistory.summaryCategoryLine(downloads))));
      }
    }
    return sb.toString();
  }

  /**
   * v0.3.15: one [기록 요약] failure-class shortcut — a check class (downloads=false) or a
   * download class (downloads=true).
   */
  public static final class SummaryShortcut {
    public final boolean downloads;
    public final String filter;

    public SummaryShortcut(boolean downloads, String filter) {
      this.downloads = downloads;
      this.filter = filter;
    }
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the [기록 요약] failure-class shortcut buttons within the
   * remaining button budget ({@code max}). Only classes with at least one matching record are
   * offered (chip order). When the budget leaves one slot and both sides have a failure class,
   * the side whose newest failure is more recent goes first (a tie gives the slot to check); with
   * two or more slots both sides get one first, alternating check → download → check …, so a
   * download shortcut is reachable whenever the download history has a failure class. Null/empty
   * histories and max <= 0 give an empty list.
   */
  public static List<SummaryShortcut> summaryFilterShortcuts(
      List<Record> checks,
      List<DownloadHistory.Record> downloads,
      String checkFilter,
      String downloadFilter,
      int max) {
    List<SummaryShortcut> out = new ArrayList<>();
    if (max <= 0) return out;
    List<String> c = new ArrayList<>();
    for (String k : visibleCategoryFilters(checks, effectiveFilter(checkFilter, checks))) {
      if (isCategoryFilter(k) && count(checks, k) > 0) c.add(k);
    }
    List<String> d = new ArrayList<>();
    for (String k : DownloadHistory.visibleClassFilters(downloads)) {
      if (DownloadHistory.count(downloads, k) > 0) d.add(k);
    }
    boolean dlFirst =
        !c.isEmpty()
            && !d.isEmpty()
            && max == 1
            && newestDownloadFailureAt(downloads) > newestCheckFailureAt(checks);
    int ci = 0;
    int di = 0;
    while (out.size() < max && (ci < c.size() || di < d.size())) {
      if (dlFirst) {
        if (di < d.size()) out.add(new SummaryShortcut(true, d.get(di++)));
        else if (ci < c.size()) out.add(new SummaryShortcut(false, c.get(ci++)));
      } else {
        if (ci < c.size()) out.add(new SummaryShortcut(false, c.get(ci++)));
        else if (di < d.size()) out.add(new SummaryShortcut(true, d.get(di++)));
      }
      dlFirst = !dlFirst;
    }
    return out;
  }

  /** v0.3.15: newest failed check record's time, or 0 when there is none. */
  private static long newestCheckFailureAt(List<Record> checks) {
    Record r = newestFailure(checks);
    return r == null ? 0L : r.atMs;
  }

  /** v0.3.15: newest failed (not canceled) download record's time, or 0 when there is none. */
  private static long newestDownloadFailureAt(List<DownloadHistory.Record> downloads) {
    DownloadHistory.Record r = DownloadHistory.newestFailure(downloads);
    return r == null ? 0L : r.atMs;
  }

  /**
   * v0.3.14 (PayCal v0.6.7 · SmoothOS v0.6.2 parity): the summary-dialog shortcut label of one
   * check failure-class filter — {@code 확인 · HTTP 5xx 1}. "" for a non-class key.
   */
  public static String filterShortcutLabel(String filter, List<Record> records) {
    if (!isCategoryFilter(filter)) return "";
    return Lang.f("update_summary_check_shortcut", categoryLabel(filter), count(records, filter));
  }

  /**
   * v0.3.14: true when a rotation-recreated screen may re-show the [되돌리기] confirmation for
   * the remembered stash — the stash still holds records, its count is positive, and no new
   * record has filled the history in between (the same conditions undoClear* enforces).
   * v0.3.16 audit (SmoothOS v0.6.4 parity): a stored value that parses to no valid record
   * ({@code "[]"}, {@code "[{}]"} or damaged JSON) does not block the undo.
   */
  public static boolean canUndo(String stashRaw, int count, String storedRaw) {
    if (stashRaw == null || stashRaw.isEmpty() || count <= 0) return false;
    return parse(storedRaw).isEmpty();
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
      // v0.3.5: the optional full failure detail (string only, cleaned + token-masked); an old
      // record without "detail" or with a wrong-typed value falls back to the card error.
      Object detailVal = m.get("detail");
      String detail = !ok && detailVal instanceof String ? sanitizeDetail((String) detailVal) : "";
      out.add(new Record(ok, at, err, elapsedMs, ok ? "" : detail));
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

  /**
   * v0.3.4, v0.3.12 audit: the stored check time must be a true JSON integer literal
   * (Long/Integer/Short/Byte) inside the sane range — an exponent ({@code 1.7e12}) or a
   * fractional literal the parser read as a Double is refused, the same rule
   * {@link DownloadHistory} applies to its own {@code at} field.
   */
  static long wholeNumber(Object v) {
    if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
      long n = ((Number) v).longValue();
      return n <= 0L || n > MAX_AT_MS ? -1L : n;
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
      all.add(new Record(ok, atMs, ok ? "" : sanitizeError(error), elapsedMs,
          ok ? "" : sanitizeDetail(error)));
    }
    for (Record r : prev) {
      if (all.size() >= MAX_RECORDS) break;
      if (r != null) all.add(r);
    }
    if (all.isEmpty()) return "";
    String json = serialize(all);
    // v0.3.12 audit (PayCal v0.6.5 parity): ten sanitized records fit in MAX_RAW_CHARS (16,384),
    // but if a hostile value ever overflows it, drop the oldest records instead of writing a
    // value parse() would reject whole on the next read.
    while (json.length() > MAX_RAW_CHARS && all.size() > 1) {
      all.remove(all.size() - 1);
      json = serialize(all);
    }
    return json.length() <= MAX_RAW_CHARS ? json : "";
  }

  /** v0.3.12: one place that serialises the check records as compact JSON. */
  private static String serialize(List<Record> all) {
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < all.size(); i++) {
      Record r = all.get(i);
      if (i > 0) b.append(',');
      b.append("{\"ok\":").append(r.ok)
          .append(",\"at\":").append(r.atMs)
          .append(",\"error\":").append(jsonString(r.error));
      if (r.elapsedMs > 0L) b.append(",\"ms\":").append(r.elapsedMs);
      // v0.3.5: the full detail is stored only when it adds something over the card error.
      if (!r.detail.isEmpty() && !r.detail.equals(r.error)) {
        b.append(",\"detail\":").append(jsonString(r.detail));
      }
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

  /**
   * v1.0.0 final audit: the update diagnostics report that never loses the newest check record
   * (v0.3.17 next candidate 3). The report keeps the same line order as before — the fixed state
   * lines, the download block (heading built from the bullets that survive), its statistics line,
   * the check summary lines and the newest-first check rows — but when the whole text would pass
   * {@link #MAX_DIAGNOSTICS_CHARS} (4,000) it first drops the OLDEST record of whichever history
   * holds more records (ties drop the download block's oldest row, so the two histories alternate
   * and both stay represented). A history's newest row is only dropped once it is the last one
   * left: the download block loses its newest row before the newest check row does. Only when the
   * fixed lines alone overflow does the plain {@link #diagnostics(String, List)} ellipsis cut
   * apply. Lines are sanitized exactly like {@link #diagnostics(String, List)}.
   */
  public static String diagnosticsWithRecords(
      String header,
      List<String> fixedLines,
      List<String> downloadBullets,
      String downloadStats,
      List<String> checkSummaryLines,
      List<String> checkBullets) {
    List<String> dl = copyLines(downloadBullets);
    List<String> ck = copyLines(checkBullets);
    while (true) {
      List<String> lines = new ArrayList<>();
      lines.addAll(copyLines(fixedLines));
      if (!dl.isEmpty()) {
        lines.add(DownloadHistory.reportHeading(dl.size()));
        lines.addAll(dl);
        if (downloadStats != null && !Diagnostic.clean(downloadStats).isEmpty()) {
          lines.add(downloadStats);
        }
      }
      lines.addAll(copyLines(checkSummaryLines));
      lines.addAll(ck);
      if (diagnosticsLength(header, lines) <= MAX_DIAGNOSTICS_CHARS) {
        return diagnostics(header, lines);
      }
      if (dl.isEmpty() && ck.isEmpty()) {
        // The fixed part alone is over the cap: fall back to the plain 4,000-char cut.
        return diagnostics(header, lines);
      }
      if (dl.size() > 1 || ck.size() > 1) {
        // Drop the oldest row of the longer history; a tie drops the download block's oldest row
        // (the next pass then drops a check row, so the two blocks alternate).
        if (ck.size() > dl.size() && ck.size() > 1) {
          ck.remove(ck.size() - 1);
        } else if (dl.size() > 1) {
          dl.remove(dl.size() - 1);
        } else {
          ck.remove(ck.size() - 1);
        }
      } else if (!dl.isEmpty()) {
        dl.remove(dl.size() - 1);
      } else {
        ck.remove(ck.size() - 1);
      }
    }
  }

  /** Clean copy of a line list, null-safe (null entries dropped). */
  private static List<String> copyLines(List<String> src) {
    List<String> out = new ArrayList<>();
    if (src == null) return out;
    for (String s : src) {
      if (s != null) out.add(s);
    }
    return out;
  }

  /**
   * Length of the text {@link #diagnostics(String, List)} would build for the same header and
   * lines without its 4,000-char cut — the same cleaning and 300-char line cap applied.
   */
  private static int diagnosticsLength(String header, List<String> lines) {
    StringBuilder sb = new StringBuilder();
    addDiagnosticsLine(sb, header);
    if (lines != null) {
      for (String l : lines) addDiagnosticsLine(sb, l);
    }
    return sb.length();
  }

  /** Minimal JSON string literal (only control / quote / backslash need escaping after sanitizeError). */
  static String jsonString(String s) {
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
  static final class Parser {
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
