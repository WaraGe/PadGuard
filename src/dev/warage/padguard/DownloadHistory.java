// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.7 → v0.3.9 — last three update-download outcomes (result · time · elapsed ms ·
// file · reason · masked SHA prefixes) with a failed-row detail dialog, [다시 다운로드]
// shortcut, [복사] / long-press copy, one-line statistics and a masked expected/actual SHA-256
// summary, pure Java. PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1 parity.
// v0.3.12 — ten download records (drop-oldest guard at 16,384 JSON chars), HTTP 5xx · 그 밖의
// 실패 classes (every failure in exactly one chip), success-rate trend line and failure-class
// counts line, effectiveFilter keeps a restored filter on an empty history.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * PadGuard v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): the last
 * {@link #MAX_RECORDS} (3) update-download outcomes, shown on the UPDATE card as {@code 다운로드
 * 기록 (최근 3건)} with their own [기록 비우기] and in the diagnostics report. Each record is
 * structured:
 *
 * <ul>
 *   <li>{@link Record#result} — one of {@link #RESULT_OK} ({@code ok}), {@code canceled}, {@code
 *       space}, {@code sha} or {@code failed};
 *   <li>{@link Record#atMs} — when the download ended (sane range only, same bound as {@link
 *       UpdateHistory#MAX_AT_MS});
 *   <li>{@link Record#elapsedMs} — v0.3.8: how long the download took in ms, measured with the
 *       monotonic {@link System#nanoTime()} clock (0 when not recorded / an old v0.3.7 record);
 *   <li>{@link Record#file} — the verified APK file name for a success (cleaned, token-masked,
 *       clipped to {@link #MAX_FILE_CHARS});
 *   <li>{@link Record#detail} — the cleaned, token-masked failure/cancel reason (clipped to
 *       {@link #MAX_DETAIL_CHARS}).
 * </ul>
 *
 * <p>{@link #append(String, String, long, String, String)} puts the newest record in front and
 * keeps at most three as compact JSON; an unknown result code, a zero/out-of-range time or a
 * damaged previous value never throws (the bad record is ignored / the old list is rewritten).
 * {@link #parse(String)} refuses a non-array, an over-long (over {@link #MAX_RAW_CHARS}) or
 * tampered value and every entry with a wrong-typed field. {@link #line(Record, String)} reuses
 * {@link UpdateHistory#lastDownloadLine(String, String, String, String)} so a record reads exactly
 * like {@code 성공 · 12-29 21:40 · PadGuard-0.3.7.apk}, {@code 취소 · 12-29 21:40} or
 * {@code 실패 · 12-29 21:40 · 저장 공간 부족}; v0.3.8 adds the elapsed fragment right after the
 * time — {@code 성공 · 12-29 21:40 · 275 ms · PadGuard-0.3.8.apk} — omitted for old records.
 *
 * <p>v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): a failed record ({@code space} / {@code
 * sha} / {@code failed}) opens a detail dialog — {@link #detailTitle(Record)}, {@link
 * #detailMessage(Record, String)}, {@link #detailA11y(Record, String)} — with the token-masked
 * full reason (up to {@link #MAX_DETAIL_CHARS} = 200 chars), the elapsed time, the time, a next
 * step ({@link #nextAction(Record)}) and a {@code [다시 다운로드]} shortcut when {@link
 * #retryable(Record)} says trying the same release again can succeed.
 *
 * <p>v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1 parity): {@link #statsLine}
 * summarises the stored records ({@code 최근 3건 중 성공 1건 (33%) · 평균 189 ms}),
 * {@link #detailRowA11y} adds the long-press copy hint, a checksum failure keeps only 16 hex
 * digits ({@code shaWant} / {@code shaGot}) and shows {@link #shaSummaryLine} in the detail
 * ({@code SHA 기대 01234567… · 실제 fedcba98…}), and a {@code space} failure is named in the
 * title from its result code.
 */
public final class DownloadHistory {
  private DownloadHistory() {}

  /** Records kept for the card and the diagnostics report (v0.3.12: 최근 10건 — was 3). */
  public static final int MAX_RECORDS = 10;
  /** Result code of a verified download (the newest pending APK is on disk). */
  public static final String RESULT_OK = "ok";
  /** v0.3.11: every stored record (newest first, at most {@link #MAX_RECORDS}). */
  public static final String FILTER_ALL = "all";
  /** v0.3.11: only successful ({@code ok}) download records. */
  public static final String FILTER_OK = "ok";
  /** v0.3.11: only failures classified as HTTP 403. */
  public static final String FILTER_HTTP_403 = "http403";
  /** v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): only failures classified as HTTP 5xx (500–599). */
  public static final String FILTER_HTTP_5XX = "http5xx";
  /** v0.3.11: only failures classified as a timeout. */
  public static final String FILTER_TIMEOUT = "timeout";
  /** v0.3.11: only checksum / API digest verification mismatches. */
  public static final String FILTER_CHECKSUM = "checksum";
  /** v0.3.11: only damaged published checksum files ({@code sha-asset:*}). */
  public static final String FILTER_SHA_ASSET = "shaasset";
  /** v0.3.11: only storage-space failures. */
  public static final String FILTER_SPACE = "space";
  /**
   * v0.3.15 (PayCal v0.6.9 · PadCTS v1.3.24 parity): only failures classified as a secure
   * connection (TLS) failure — its own chip and count, separate from {@link #FILTER_OTHER}.
   */
  public static final String FILTER_TLS = "tls";
  /** v0.3.12: every remaining failure (offline · 4xx other than 403 · blocked · bad response). */
  public static final String FILTER_OTHER = "other";
  private static final String[] FILTER_KEYS = {
    FILTER_ALL, FILTER_OK, FILTER_HTTP_403, FILTER_HTTP_5XX, FILTER_TIMEOUT, FILTER_CHECKSUM,
    FILTER_SHA_ASSET, FILTER_SPACE, FILTER_TLS, FILTER_OTHER
  };
  /**
   * v0.3.11 (v0.3.10 next candidate 2 · PadCTS v1.3.19 parity): the shared "ui" preference that
   * remembers the selected download filter across app restarts — the same key PadCTS and PayCal
   * use ({@code download_history_filter}). Accepts only one of the filter keys and at most
   * {@link #MAX_FILTER_CHARS} characters ({@link #sanitizeStoredFilter(String)}); a damaged or
   * unknown value is cleaned away at start-up, and [기록 비우기] / a class filter whose records
   * have rotated out reset it to 전체 ({@link #effectiveFilter(String, List)}).
   */
  public static final String PREF_FILTER = "download_history_filter";
  /** v0.3.11: longest stored filter value accepted (the longest real key is "shaasset" = 8). */
  public static final int MAX_FILTER_CHARS = 16;
  /**
   * v0.3.14 (PadCTS v1.3.22 · PadFont v1.3.20 · PayCal v0.6.7 parity): the card shows the newest
   * five download rows by default once the filtered list has at least {@link
   * #MIN_COLLAPSE_RECORDS} (6) valid records; [자세히 보기] expands to all up to {@link
   * #MAX_RECORDS} (10).
   */
  public static final int COLLAPSED_VISIBLE_RECORDS = 5;
  /** v0.3.14: from this many filtered download rows the list folds to five. */
  public static final int MIN_COLLAPSE_RECORDS = 6;
  /** Longest stored JSON text read back (v0.3.12: 10 worst-case records round-trip comfortably). */
  public static final int MAX_RAW_CHARS = 16384;
  /** Longest file name kept in one record. */
  public static final int MAX_FILE_CHARS = 80;
  /** Longest failure/cancel reason kept in one record. */
  public static final int MAX_DETAIL_CHARS = 200;
  /** Sane upper bound for a stored time — the same bound every other stored timestamp uses. */
  public static final long MAX_TIME_MS = UpdateHistory.MAX_AT_MS;
  /** v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): hex digits kept from each SHA-256 (8 per side). */
  public static final int MAX_SHA_STORE_CHARS = 16;
  /** v0.3.9: leading hex digits shown of a SHA-256 in the failure detail (8 followed by …). */
  public static final int SHA_PREFIX_CHARS = 8;
  /**
   * v0.3.8: sane upper bound for a stored download duration (10 minutes). The download core's
   * own budget is {@link AppUpdater#DOWNLOAD_TOTAL_MS} (3 minutes); a value above this is
   * treated as damaged and shown as no elapsed time.
   */
  public static final long MAX_ELAPSED_MS = 600_000L;
  /** Raw failure text inspected before cleaning (guards against huge exception text). */
  static final int MAX_RAW_DETAIL_CHARS = 2048;

  /** One download outcome. */
  public static final class Record {
    public final String result;
    public final long atMs;
    /** v0.3.8: download duration in ms from the monotonic clock, 0 when not recorded. */
    public final long elapsedMs;
    public final String file;
    public final String detail;
    /**
     * v0.3.9: cleaned hex prefixes (up to {@link #MAX_SHA_STORE_CHARS}) of the expected and the
     * received SHA-256 of a checksum failure — "" for every other outcome and for older records.
     */
    public final String shaExpected;
    public final String shaActual;

    /** v0.3.7 compatible constructor (no elapsed time). */
    public Record(String result, long atMs, String file, String detail) {
      this(result, atMs, 0L, file, detail, "", "");
    }

    /** v0.3.8: a record with the monotonic download duration in ms. */
    public Record(String result, long atMs, long elapsedMs, String file, String detail) {
      this(result, atMs, elapsedMs, file, detail, "", "");
    }

    /** v0.3.9: the full record, with the masked expected / actual SHA-256 of a sha failure. */
    public Record(
        String result,
        long atMs,
        long elapsedMs,
        String file,
        String detail,
        String shaExpected,
        String shaActual) {
      this.result = normalizeResult(result);
      this.atMs = atMs;
      this.elapsedMs = cleanElapsed(elapsedMs);
      this.file = cleanFile(file);
      this.detail = cleanDetail(detail);
      // v0.3.9 audit: only a failed outcome may carry SHA-256 prefixes — a success or cancel
      // record can never keep a stale expected / actual digest.
      boolean fail = isFailureCode(this.result);
      this.shaExpected = fail ? cleanSha(shaExpected) : "";
      this.shaActual = fail ? cleanSha(shaActual) : "";
    }
  }

  /** v0.3.9: true for one of the three failure result codes (space · sha · failed). */
  private static boolean isFailureCode(String code) {
    return "space".equals(code) || "sha".equals(code) || "failed".equals(code);
  }

  /** Lower-case result code when it is one of the five known codes, else "". */
  public static String normalizeResult(String raw) {
    if (raw == null) return "";
    String r = raw.trim().toLowerCase(Locale.ROOT);
    if (RESULT_OK.equals(r)
        || "canceled".equals(r)
        || "space".equals(r)
        || "sha".equals(r)
        || "failed".equals(r)) {
      return r;
    }
    return "";
  }

  /** v0.3.8: true for a failed download record (space · sha · failed) — not ok or canceled. */
  public static boolean isFailure(Record rec) {
    if (rec == null) return false;
    return isFailureCode(rec.result);
  }

  // ---- v0.3.10: success / failure filter chips + pending-APK summary + delete + share

  /**
   * v0.3.11 (PadCTS v1.3.19 · PayCal v0.6.4 parity): the failure class of one failed record —
   * {@link #FILTER_HTTP_403} · {@link #FILTER_HTTP_5XX} · {@link #FILTER_TIMEOUT} ·
   * {@link #FILTER_CHECKSUM} · {@link #FILTER_SHA_ASSET} · {@link #FILTER_SPACE} ·
   * {@link #FILTER_OTHER}, or "" for a success or a cancel. v0.3.12: HTTP 5xx and the catch-all
   * 그 밖의 실패 were added so EVERY failure lands in exactly one class (offline · TLS · HTTP 4xx
   * other than 403 · blocked · bad response · unknown all read as {@link #FILTER_OTHER}). The
   * result code wins for a full volume; a damaged checksum asset is its own class before the
   * generic checksum rule; a {@code sha} failure whose reason names no class still counts as a
   * checksum mismatch.
   */
  public static String failureClassOf(Record rec) {
    if (rec == null) return "";
    String res = normalizeResult(rec.result);
    if (res.isEmpty() || RESULT_OK.equals(res) || "canceled".equals(res)) return "";
    if ("space".equals(res) || AppUpdater.isSpaceFailure(rec.detail)) return FILTER_SPACE;
    String key = UpdateHistory.failureReasonKey(rec.detail);
    if ("update_reason_sha_asset".equals(key)) return FILTER_SHA_ASSET;
    if ("update_reason_checksum_mismatch".equals(key)
        || "update_reason_digest_mismatch".equals(key)) {
      return FILTER_CHECKSUM;
    }
    if ("sha".equals(res)) return FILTER_CHECKSUM;
    if ("update_reason_http_403".equals(key)) return FILTER_HTTP_403;
    int status = UpdateHistory.httpStatus(rec.detail);
    if ("update_reason_http".equals(key) || status > 0) {
      if (status == 403) return FILTER_HTTP_403;
      if (status >= 500 && status <= 599) return FILTER_HTTP_5XX;
    }
    if ("update_reason_timeout".equals(key)) return FILTER_TIMEOUT;
    // v0.3.15 (PayCal v0.6.9 parity): a secure-connection (TLS) failure is its own class next to
    // 그 밖의 실패 — HTTP status and timeout were already decided above, so HTTP 503 / SSL is 5xx.
    if ("update_reason_tls".equals(key)) return FILTER_TLS;
    return FILTER_OTHER;
  }

  /**
   * v0.3.15: true when {@code filter} is one of the download failure-class keys (everything
   * except 전체 and 성공). Used for the tap-again-to-clear chips and the summary shortcuts.
   */
  public static boolean isClassFilter(String filter) {
    if (!isValidFilter(filter)) return false;
    return !FILTER_ALL.equals(filter) && !FILTER_OK.equals(filter);
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the download filter after one chip tap — tapping the
   * already selected failure-class chip clears back to 전체, any other tap selects the tapped
   * filter (normalized). The base chips 전체 · 성공 never toggle off.
   */
  public static String toggleClassFilter(String current, String tapped) {
    String f = normalizeFilter(tapped);
    if (!isClassFilter(f)) return f;
    return f.equals(normalizeFilter(current)) ? FILTER_ALL : f;
  }

  /** v0.3.12: number of filter chip keys (전체·성공·HTTP 403·HTTP 5xx·시간 초과·체크섬·체크섬 파일 손상·저장 공간 부족·TLS·그 밖의 실패 = 10). */
  public static int filterCount() {
    return FILTER_KEYS.length;
  }

  /** v0.3.11: the filter key at {@code index}, or "" out of range. */
  public static String filterKeyAt(int index) {
    return index < 0 || index >= FILTER_KEYS.length ? "" : FILTER_KEYS[index];
  }

  /** v0.3.12: true when {@code raw} is exactly one of the nine filter keys within the length cap. */
  public static boolean isValidFilter(String raw) {
    if (raw == null || raw.isEmpty() || raw.length() > MAX_FILTER_CHARS) return false;
    for (String k : FILTER_KEYS) {
      if (k.equals(raw)) return true;
    }
    return false;
  }

  /**
   * v0.3.11: a filter value read back from prefs — the key itself when it is valid, or "" for a
   * damaged / unknown / over-long value so the caller removes it instead of keeping garbage.
   */
  public static String sanitizeStoredFilter(String raw) {
    return isValidFilter(raw) ? raw : "";
  }

  /**
   * v0.3.14 (PadCTS v1.3.23 · PadFont v1.3.20 parity): the start-up hygiene decision for one
   * stored download-filter value — an exact valid key stays, a padded value whose trimmed text is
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
   * v0.3.14 (PayCal v0.6.7 · PadFont v1.3.20 parity): the {@code 필터 선택: …} line of the
   * records summary — {@code 필터 선택: 전체 3} · {@code 필터 선택: HTTP 5xx 1} over the
   * effective filter; "" when there is no valid record.
   */
  public static String filterStateLine(String filter, List<Record> records) {
    if (validCount(records) == 0) return "";
    String f = effectiveFilter(filter, records);
    return Lang.f("update_filter_state", chipLabel(f, records));
  }

  /**
   * v0.3.14: true when the filtered download list folds to its newest five rows (at least
   * {@link #MIN_COLLAPSE_RECORDS} valid records). Null entries and unknown results are skipped.
   */
  public static boolean collapsible(List<Record> shown) {
    return validCount(shown) >= MIN_COLLAPSE_RECORDS;
  }

  /**
   * v0.3.14: the rows to draw — collapsed keeps the newest {@link #COLLAPSED_VISIBLE_RECORDS}
   * (5) valid records, expanded returns every valid record (at most {@link #MAX_RECORDS}). Null
   * entries and unknown results are skipped; the result is read-only and the source list is
   * never trimmed.
   */
  public static List<Record> visibleRecords(List<Record> shown, boolean expanded) {
    List<Record> out = new ArrayList<>();
    if (shown == null) return Collections.unmodifiableList(out);
    int keep = expanded ? MAX_RECORDS : COLLAPSED_VISIBLE_RECORDS;
    for (Record r : shown) {
      if (r == null) continue;
      if (normalizeResult(r.result).isEmpty()) continue;
      out.add(r);
      if (out.size() >= keep) break;
    }
    return Collections.unmodifiableList(out);
  }

  /** v0.3.14: the fold toggle label — 자세히 보기 when collapsed, 접기 when expanded. */
  public static String toggleLabel(boolean expanded) {
    return Lang.t(expanded ? "update_history_less" : "update_history_more");
  }

  /** v0.3.14: TalkBack description of the download fold toggle — 다운로드 기록 10건 자세히 보기. */
  public static String toggleA11y(List<Record> shown, boolean expanded) {
    return Lang.f("update_dl_history_toggle_a11y", validCount(shown), toggleLabel(expanded));
  }

  /**
   * v0.3.14: true when a rotation-recreated screen may re-show the [되돌리기] confirmation for
   * the remembered download stash — the stash still holds records, its count is positive, and
   * no new download outcome filled the history in between.
   * v0.3.16 audit (SmoothOS v0.6.4 parity): a stored value that parses to no valid record
   * ({@code "[]"}, {@code "[{}]"} or damaged JSON) does not block the undo — only a real new
   * record does.
   */
  public static boolean canUndo(String stashRaw, int count, String storedRaw) {
    if (stashRaw == null || stashRaw.isEmpty() || count <= 0) return false;
    return parse(storedRaw).isEmpty();
  }

  /** v0.3.11: normalizes a stored / restored download filter — unknown values fall back to 전체. */
  public static String normalizeFilter(String filter) {
    return isValidFilter(filter) ? filter : FILTER_ALL;
  }

  /** Lang key of a download filter chip label — 전체 · 성공 · the failure class names. */
  public static String filterLabelKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_OK.equals(f)) return "update_hist_filter_success";
    if (FILTER_HTTP_403.equals(f)) return "update_dl_class_http_403";
    if (FILTER_HTTP_5XX.equals(f)) return "update_dl_class_http_5xx";
    if (FILTER_TIMEOUT.equals(f)) return "update_dl_class_timeout";
    if (FILTER_CHECKSUM.equals(f)) return "update_dl_class_checksum";
    if (FILTER_SHA_ASSET.equals(f)) return "update_dl_class_sha_asset";
    if (FILTER_SPACE.equals(f)) return "update_dl_class_space";
    if (FILTER_TLS.equals(f)) return "update_dl_class_tls";
    if (FILTER_OTHER.equals(f)) return "update_dl_class_other";
    return "update_hist_filter_all";
  }

  /** Localized download filter chip label. Never null. */
  public static String filterLabel(String filter) {
    return Lang.t(filterLabelKey(filter));
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): the records matching the selected filter in their
   * newest-first order (at most {@link #MAX_RECORDS}). 성공 keeps only {@code ok} records, a class
   * filter keeps only failures of that class ({@link #failureClassOf(Record)}), 전체 keeps
   * everything. Null entries, unknown results and records past the cap are skipped; the source
   * list is never modified.
   */
  public static List<Record> filter(List<Record> source, String filter) {
    List<Record> out = new ArrayList<>();
    if (source == null) return Collections.unmodifiableList(out);
    String f = normalizeFilter(filter);
    int n = 0;
    for (Record r : source) {
      if (r == null) continue;
      String res = normalizeResult(r.result);
      if (res.isEmpty()) continue;
      if (n >= MAX_RECORDS) break;
      n++;
      if (FILTER_OK.equals(f)) {
        if (!RESULT_OK.equals(res)) continue;
      } else if (!FILTER_ALL.equals(f)) {
        if (!f.equals(failureClassOf(r))) continue;
      }
      out.add(r);
    }
    return Collections.unmodifiableList(out);
  }

  /** v0.3.11: how many stored records match a filter (chip badge). */
  public static int count(List<Record> source, String filter) {
    return filter(source, filter).size();
  }

  /** v0.3.11: count badge of one filter chip — {@code 전체 3} · {@code 성공 1} · {@code HTTP 403 1}. */
  public static String chipLabel(String filter, List<Record> records) {
    String f = normalizeFilter(filter);
    return filterLabel(f) + " " + count(records, f);
  }

  /**
   * v0.3.15: the download failure-class keys that hold one or more records in the newest
   * window, in chip order (전체 · 성공 · zero-count classes excluded) — the classes the [기록 요약]
   * shortcut list may offer.
   */
  public static List<String> visibleClassFilters(List<Record> records) {
    List<String> out = new ArrayList<>();
    if (validCount(records) == 0) return out;
    for (int i = 2; i < FILTER_KEYS.length; i++) {
      String k = FILTER_KEYS[i];
      if (count(records, k) > 0) out.add(k);
    }
    return Collections.unmodifiableList(out);
  }

  /**
   * v0.3.15 (PadCTS v1.3.24 · PadFont v1.3.21 parity): the compact [기록 요약] download
   * failure-class line — only the classes that actually have records, in chip order (e.g.
   * {@code HTTP 5xx 1 · TLS 1}). "" when nothing failed.
   */
  public static String summaryCategoryLine(List<Record> records) {
    if (failureCount(records) == 0) return "";
    StringBuilder sb = new StringBuilder();
    for (int i = 2; i < FILTER_KEYS.length; i++) {
      String k = FILTER_KEYS[i];
      int n = count(records, k);
      if (n <= 0) continue;
      if (sb.length() > 0) sb.append(" \u00b7 ");
      sb.append(filterLabel(k)).append(' ').append(n);
    }
    return sb.toString();
  }

  /**
   * v0.3.15 (PadCTS v1.3.24 · PadFont v1.3.21 parity): the [기록 요약] shortcut button label of
   * one download failure class — {@code 다운로드 · HTTP 5xx 1}. "" for 전체 · 성공 · unknown.
   */
  public static String filterShortcutLabel(String filter, List<Record> records) {
    if (!isClassFilter(filter)) return "";
    String f = normalizeFilter(filter);
    return Lang.f("update_summary_dl_shortcut", filterLabel(f), count(records, f));
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): the chips the card draws — 전체 and 성공 always, then each
   * failure class that has at least one matching record (a zero-count class badge never clutters
   * the card). The currently selected filter stays in the list even when its count drops to 0 so
   * the selected chip is always visible and the user can switch away.
   */
  public static List<String> visibleFilters(List<Record> records, String selected) {
    List<String> out = new ArrayList<>();
    String current = normalizeFilter(selected);
    out.add(FILTER_ALL);
    out.add(FILTER_OK);
    for (int i = 2; i < FILTER_KEYS.length; i++) {
      String k = FILTER_KEYS[i];
      if (k.equals(current) || count(records, k) > 0) out.add(k);
    }
    return out;
  }

  /**
   * v0.3.11 audit, v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): the filter that is actually
   * shown — 전체 and 성공 are always drawn, so those selections are kept as they are, and a
   * restored filter on an empty history (no valid records yet) is kept too so the first new
   * record is not silently unhidden. Only a failure-class filter whose records have all rotated
   * out of the newest window falls back to 전체.
   */
  public static String effectiveFilter(String saved, List<Record> records) {
    String f = normalizeFilter(saved);
    if (FILTER_ALL.equals(f) || FILTER_OK.equals(f)) return f;
    if (validCount(records) == 0) return f;
    if (count(records, f) > 0) return f;
    return FILTER_ALL;
  }

  /** v0.3.10: Lang key of a base filter chip's TalkBack description (with its count slot). */
  public static String filterDescKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_OK.equals(f)) return "update_dl_filter_success_desc";
    return "update_dl_filter_all_desc";
  }

  /**
   * v0.3.11: localized TalkBack description of any download filter chip — the base chips reuse
   * their counted sentences and a failure class reads {@code HTTP 403 다운로드 기록 1건 보기}.
   */
  public static String filterDesc(String filter, List<Record> records) {
    String f = normalizeFilter(filter);
    int n = count(records, f);
    if (FILTER_ALL.equals(f) || FILTER_OK.equals(f)) return Lang.f(filterDescKey(f), n);
    return Lang.f("update_dl_filter_class_desc", filterLabel(f), n);
  }

  /** v0.3.11: localized empty-filter line ("" for 전체). Never null. */
  public static String emptyFilterText(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_ALL.equals(f)) return "";
    if (FILTER_OK.equals(f)) return Lang.t("update_dl_empty_success");
    return Lang.f("update_dl_filter_empty", filterLabel(f));
  }

  /**
   * v0.3.11: the download-history caption — {@code 다운로드 기록 · HTTP 403 1건 / 전체 3건} while a
   * filter is selected (six languages), or the plain {@code 다운로드 기록 (최근 3건)} for 전체.
   */
  public static String filteredTitle(String filter, List<Record> records) {
    String f = normalizeFilter(filter);
    if (FILTER_ALL.equals(f)) return Lang.f("update_dl_history_title", validCount(records));
    return Lang.f(
        "update_dl_history_filtered", filterLabel(f), count(records, f), validCount(records));
  }

  /** v0.3.11 (PadCTS v1.3.19 parity): the newest failed record (first failure in newest-first order), or null. */
  public static Record newestFailure(List<Record> records) {
    if (records == null) return null;
    int n = 0;
    for (Record r : records) {
      if (r == null) continue;
      if (normalizeResult(r.result).isEmpty()) continue;
      if (n >= MAX_RECORDS) break;
      n++;
      if (isFailure(r)) return r;
    }
    return null;
  }

  /**
   * v0.3.11: the localized short label of the newest failure, or "" when every record is ok /
   * canceled. v0.3.13: the failure class name is shown alongside the reason when the two differ
   * — {@code HTTP 5xx · HTTP 503} · {@code 그 밖의 실패 · HTTP 404} — while a timeout keeps its
   * budget wording ({@code 시간 초과 (16초 예산)}) and same-name classes are not repeated.
   */
  public static String newestFailureLabel(List<Record> records) {
    Record fail = newestFailure(records);
    if (fail == null) return "";
    return failureLabelWithClass(fail);
  }

  /** v0.3.13: one failed record's label with its class name — {@code HTTP 5xx · HTTP 503}. */
  public static String failureLabelWithClass(Record rec) {
    if (rec == null || !isFailure(rec)) return "";
    String reason = failureReasonLabel(rec);
    String cls = failureClassOf(rec);
    if (cls.isEmpty()) return reason;
    String label = filterLabel(cls);
    if (reason.isEmpty()) return label;
    if (reason.equals(label) || reason.startsWith(label)) return reason;
    return label + " \u00b7 " + reason;
  }

  /** v0.3.13: number of failed records inside the newest {@link #MAX_RECORDS} valid window. */
  public static int failureCount(List<Record> records) {
    if (records == null) return 0;
    int seen = 0;
    int failures = 0;
    for (Record r : records) {
      if (r == null) continue;
      // v0.3.14 audit: unknown result codes are not valid outcomes and do not take a window slot
      // (the same rule filter / statsLine / validCount / newestFailure already use).
      if (normalizeResult(r.result).isEmpty()) continue;
      if (seen >= MAX_RECORDS) break;
      seen++;
      if (isFailure(r)) failures++;
    }
    return failures;
  }

  /** v0.3.13: the [되돌리기] confirmation title after the download records were cleared. */
  public static String clearUndoTitle() {
    return Lang.t("update_dl_clear_undo_title");
  }

  /** v0.3.13: one-time undo explanation for {@code count} cleared download records, or "" for 0. */
  public static String clearUndoBody(int count) {
    if (count <= 0) return "";
    return Lang.f("update_dl_clear_undo_body", count);
  }

  /** v0.3.13: toast after [되돌리기] restored the cleared download records (or none were left). */
  public static String undoDoneToast(int count) {
    return count > 0 ? Lang.f("update_dl_undo_done", count) : Lang.t("update_dl_undo_none");
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): true when {@code rec} is the newest failed record among the
   * stored download records — only that one is offered the [다시 다운로드] shortcut, older
   * failures stay read-only. Compared by value because the dialog parses the records afresh.
   */
  public static boolean isNewestFailure(Record rec, List<Record> records) {
    if (rec == null) return false;
    Record newest = newestFailure(records);
    return newest != null
        && newest.result.equals(rec.result)
        && newest.atMs == rec.atMs
        && newest.elapsedMs == rec.elapsedMs
        && newest.file.equals(rec.file)
        && newest.detail.equals(rec.detail)
        && newest.shaExpected.equals(rec.shaExpected)
        && newest.shaActual.equals(rec.shaActual);
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): the localized short label of one failed record's reason —
   * full volume · damaged checksum file · API digest mismatch · checksum mismatch · classified
   * text (HTTP 403 · 시간 초과 (16초 예산) · HTTP 5xx …) · the cleaned reason itself. "" for non-failures.
   */
  private static String failureReasonLabel(Record rec) {
    if (rec == null || !isFailure(rec)) return "";
    if ("space".equals(rec.result)) return Lang.t("update_dl_reason_space");
    String key = UpdateHistory.failureReasonKey(rec.detail);
    if (!key.isEmpty()) {
      if ("update_reason_timeout".equals(key)) return UpdateHistory.timeoutBudgetLabel();
      if ("update_reason_http".equals(key)) {
        return Lang.f("update_reason_http", UpdateHistory.httpStatus(rec.detail));
      }
      return Lang.t(key);
    }
    if ("sha".equals(rec.result)) return Lang.t("update_reason_checksum_mismatch");
    String d = cleanDetail(rec.detail);
    if (d.isEmpty()) return Lang.t("update_error_unknown");
    return d.length() > 40 ? d.substring(0, 39).trim() + "\u2026" : d;
  }

  /**
   * v0.3.11: compact label of one failed record for the counts line — the filter chip's class
   * name when the failure is classified (HTTP 403 · HTTP 5xx · 시간 초과 · 체크섬 · 체크섬 파일 손상 ·
   * 저장 공간 부족 · 그 밖의 실패), otherwise the full failure label. v0.3.12: every failure has
   * a class now, so the compact class name is always used.
   */
  private static String countsReasonLabel(Record rec) {
    String cls = failureClassOf(rec);
    if (!cls.isEmpty()) return filterLabel(cls);
    return failureReasonLabel(rec);
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 parity): per-outcome counts of the stored records —
   * {@code 성공 1 · 취소 1 · 실패 1 · 체크섬 파일 손상 ×1}. Reasons are listed in first-seen order.
   * "" for an empty list.
   */
  public static String countsLine(List<Record> records) {
    if (records == null) return "";
    int total = 0;
    int ok = 0;
    int canceled = 0;
    int failed = 0;
    Map<String, Integer> reasons = new LinkedHashMap<>();
    for (Record r : records) {
      if (r == null) continue;
      // v0.3.12 audit: a record whose result code is unknown (normalized to "") is not a valid
      // outcome — filter(), trendLine() and parse() already skip it, so the counts skip it too.
      String res = normalizeResult(r.result);
      if (res.isEmpty()) continue;
      if (total >= MAX_RECORDS) break;
      total++;
      if (RESULT_OK.equals(res)) {
        ok++;
      } else if ("canceled".equals(res)) {
        canceled++;
      } else {
        failed++;
        String why = countsReasonLabel(r);
        if (!why.isEmpty()) {
          Integer prev = reasons.get(why);
          reasons.put(why, prev == null ? 1 : prev + 1);
        }
      }
    }
    if (total == 0) return "";
    StringBuilder sb = new StringBuilder(Lang.f("update_dl_counts", ok, canceled, failed));
    if (!reasons.isEmpty()) {
      sb.append(" \u00b7 ");
      boolean first = true;
      for (Map.Entry<String, Integer> e : reasons.entrySet()) {
        if (!first) sb.append(", ");
        first = false;
        sb.append(UpdateHistory.cleanLine(e.getKey())).append(" \u00d7").append(e.getValue());
      }
    }
    return sb.toString();
  }

  /**
   * v0.3.16 ([기록 요약] 줄 나눔 최적화): the compact download counts line for the summary dialog —
   * {@code 성공 1 · 취소 1 · 실패 8} without the per-reason breakdown. The failure-class line
   * right under it already names every class, so repeating long reason labels (checksum file
   * damaged · 65-char hash …) only pushed the ten-record summary to 26 lines. The card and the
   * share text keep {@link #countsLine(List)}. "" for no valid record.
   */
  public static String summaryCountsLine(List<Record> records) {
    if (records == null) return "";
    int total = 0;
    int ok = 0;
    int canceled = 0;
    int failed = 0;
    for (Record r : records) {
      if (r == null) continue;
      String res = normalizeResult(r.result);
      if (res.isEmpty()) continue;
      if (total >= MAX_RECORDS) break;
      total++;
      if (RESULT_OK.equals(res)) {
        ok++;
      } else if ("canceled".equals(res)) {
        canceled++;
      } else {
        failed++;
      }
    }
    if (total == 0) return "";
    return Lang.f("update_dl_counts", ok, canceled, failed);
  }

  /**
   * v0.3.11 (PayCal v0.6.3 · PadCTS v1.3.19 parity): the signing-key line of the waiting APK —
   * {@code 대기 APK 서명 키 · 612dfbf9…32948c · 일치}. The fingerprint must have the short shape
   * (8 hex + … + 6 hex = 15 chars, as {@link AppUpdater#shortFingerprint(String)} produces); the
   * state word comes from {@link InstallCheck#signerSummaryKey(int)}. "" for any other shape.
   */
  public static String signerLine(String fingerprint, int signerState) {
    if (fingerprint == null) return "";
    String fp = fingerprint.trim().toLowerCase(Locale.ROOT);
    if (fp.length() != 15 || fp.charAt(8) != '\u2026') return "";
    for (int i = 0; i < fp.length(); i++) {
      if (i == 8) continue;
      char c = fp.charAt(i);
      if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) return "";
    }
    return Lang.f("update_dl_signer_line", fp, Lang.t(InstallCheck.signerSummaryKey(signerState)));
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the waiting APK's manifest metadata as one short value —
   * {@code versionCode 56 · minSdk 28}. Unknown (0) fields are left out; "" when both are 0.
   */
  public static String pendingMetaLine(long versionCode, int minSdk) {
    StringBuilder b = new StringBuilder();
    if (versionCode > 0L) b.append("versionCode ").append(Math.min(versionCode, 9_999_999_999L));
    if (minSdk > 0) {
      if (b.length() > 0) b.append(" \u00b7 ");
      b.append("minSdk ").append(Math.min(minSdk, 999));
    }
    return b.toString();
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the localized waiting-APK info line used by the download
   * detail and the update popup — {@code 대기 APK 정보 · versionCode 56 · minSdk 28}; "" when the
   * metadata is unknown.
   */
  public static String pendingMetaInfoLine(long versionCode, int minSdk) {
    String meta = pendingMetaLine(versionCode, minSdk);
    return meta.isEmpty() ? "" : Lang.f("update_pending_meta_line", meta);
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 · PadCTS v1.3.23 parity): the advance notice for the waiting APK
   * when its manifest metadata says the install cannot help or cannot run on this device — the
   * APK's minSdk is higher than the device SDK, or its versionCode equals the installed app's
   * (installing changes nothing). "" when both are fine or unknown (0), so a missing value never
   * raises a false alarm. The minSdk notice wins when both apply.
   */
  public static String pendingCompatNotice(
      int minSdk, long versionCode, int deviceSdk, long installedVersionCode) {
    if (minSdk > 0 && deviceSdk > 0 && minSdk > deviceSdk) {
      return Lang.f(
          "update_pending_warn_minsdk", Math.min(minSdk, 999), Math.min(deviceSdk, 999));
    }
    if (versionCode > 0L
        && installedVersionCode > 0L
        && versionCode == installedVersionCode) {
      return Lang.f(
          "update_pending_warn_same", Math.min(versionCode, 9_999_999_999L));
    }
    return "";
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity — 차단 사유 문장 통합): one human-readable
   * sentence for a blocked waiting APK, shared by the card callout · update popup · blocked dialog
   * · diagnostics report. A minSdk / same-versionCode block ({@link InstallCheck#MIN_SDK} ·
   * {@link InstallCheck#SAME_VERSION}) is explained by the waiting APK's own compatibility notice
   * ({@link #pendingCompatNotice}); an install-check block (signer · downgrade · package ·
   * corrupt) uses its {@link InstallCheck#messageKey} sentence; anything else (unknown reason,
   * missing translation) falls back to the blocked title.
   */
  public static String pendingBlockReason(
      String block,
      int minSdk,
      long archiveVersionCode,
      int deviceSdk,
      long installedVersionCode) {
    String b = block == null ? "" : block.trim();
    if (InstallCheck.MIN_SDK.equals(b) || InstallCheck.SAME_VERSION.equals(b)) {
      String compat =
          pendingCompatNotice(minSdk, archiveVersionCode, deviceSdk, installedVersionCode);
      if (!compat.isEmpty()) return compat;
    } else if (!b.isEmpty()) {
      String key = InstallCheck.messageKey(b);
      if (!key.isEmpty()) {
        String text = Lang.t(key);
        // Lang.t returns the key itself for a missing translation — never show a raw key.
        if (!text.isEmpty() && !key.equals(text)) return text;
      }
    }
    return Lang.t("update_blocked_title");
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): one line of the waiting update file —
   * {@code 받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 0.75 MB · SHA-256 08a17368523b…}. The
   * decimal size (KB/MB/GB/TB) and the first-12-hex digest are omitted when unknown; "" when the
   * file name is empty.
   */
  public static String pendingSummary(String name, long sizeBytes, String sha256) {
    String file = cleanFile(name);
    if (file.isEmpty()) return "";
    StringBuilder sb = new StringBuilder(Lang.t("update_dl_pending_file"));
    sb.append(" \u00b7 ").append(file);
    if (sizeBytes > 0L) sb.append(" \u00b7 ").append(AppUpdater.formatBytes(sizeBytes));
    String sha =
        AppUpdater.isSha256Hex(sha256)
            ? AppUpdater.shortSha(sha256.trim().toLowerCase(Locale.ROOT))
            : "";
    if (!sha.isEmpty()) sb.append(" \u00b7 SHA-256 ").append(sha);
    return sb.toString();
  }

  /**
   * v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): the localized cause of a damaged .sha256
   * asset whose detail token is {@code sha-asset:<cause>} (len65 · name · two · empty · format),
   * or "" for any other detail. An unknown cause reads as the format error.
   */
  public static String shaAssetCause(String detail) {
    String d = cleanDetail(detail).toLowerCase(Locale.ROOT);
    if (!d.startsWith(AppUpdater.SHA_ASSET + ":")) return "";
    String cause = d.substring(AppUpdater.SHA_ASSET.length() + 1).trim();
    if (AppUpdater.ASSET_LEN65.equals(cause)) return Lang.t("update_dl_sha_asset_len65");
    if (AppUpdater.ASSET_TWO.equals(cause)) return Lang.t("update_dl_sha_asset_two");
    if (AppUpdater.ASSET_NAME.equals(cause)) return Lang.t("update_dl_sha_asset_name");
    if (AppUpdater.ASSET_EMPTY.equals(cause)) return Lang.t("update_dl_sha_asset_empty");
    return Lang.t("update_dl_sha_asset_format");
  }

  /**
   * v0.3.10: {@code 체크섬 파일 손상 · 원인: 65자 해시} — the summary line of a damaged checksum
   * file in the failure detail, separate from shaSummaryLine / shaApiSummaryLine. "" when the
   * detail is not a sha-asset token.
   */
  public static String shaAssetSummaryLine(String detail) {
    String cause = shaAssetCause(detail);
    if (cause.isEmpty()) return "";
    return Lang.f("update_dl_detail_sha_asset", cause);
  }

  /**
   * v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): {@code API 다이제스트 01234567… · 체크섬
   * fedcba98…} — the separate wording when the API digest and the published checksum asset
   * disagree (two published values, not a downloaded file's hash). "" when one side is missing.
   */
  public static String shaApiSummaryLine(String apiDigest, String checksumAsset) {
    String e = shaPrefix(apiDigest);
    String a = shaPrefix(checksumAsset);
    if (e.isEmpty() || a.isEmpty()) return "";
    return Lang.f("update_dl_detail_sha_api", e, a);
  }

  /**
   * v0.3.10 (v0.3.9 next candidate 3): the share body of the recent download records only —
   * the heading line, the masked record lines and the one-line statistics, e.g.
   * {@code 다운로드 기록 (최근 3건):\n• 성공 · …\n최근 3건 중 성공 1건 (33%) · 평균 447 ms}. No
   * check history or device details are included. "" when there is no valid record.
   */
  public static String shareBody(List<Record> records) {
    List<String> lines = reportLines(records);
    if (lines.isEmpty()) return "";
    StringBuilder sb = new StringBuilder();
    for (String l : lines) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(l);
    }
    String stats = statsLine(records);
    if (!stats.isEmpty()) sb.append('\n').append(stats);
    return sb.toString();
  }

  /** v0.3.10: the share subject of the download-records-only share — {@code PadGuard v0.3.10 다운로드 기록}. */
  public static String shareSubject(String version) {
    String v = UpdateHistory.cleanLine(version == null ? "" : version).trim();
    if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
    if (v.isEmpty() || v.length() > 24) v = "?";
    return Lang.f("update_dl_share_subject", v);
  }

  /** v0.3.8: a plausible elapsed time — strictly positive and at most {@link #MAX_ELAPSED_MS}. */
  public static long cleanElapsed(long elapsedMs) {
    return elapsedMs > 0L && elapsedMs <= MAX_ELAPSED_MS ? elapsedMs : 0L;
  }

  /**
   * v0.3.8: localized elapsed-time fragment — {@code 275 ms} (group separators, six languages),
   * or "" when the record has no sane elapsed time (old v0.3.7 records, damaged values).
   */
  public static String elapsedText(long elapsedMs) {
    long ms = cleanElapsed(elapsedMs);
    if (ms <= 0L) return "";
    return Lang.f("update_hist_elapsed", String.format(Locale.ROOT, "%,d", ms));
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): cleans one expected or received SHA-256 —
   * only hex digits are kept (lower-cased) and at most {@link #MAX_SHA_STORE_CHARS} of them, so a
   * tampered or foreign string can never smuggle anything else into the failure detail or the
   * stored history. "" when there is no hex digit at all.
   */
  public static String cleanSha(String raw) {
    if (raw == null) return "";
    StringBuilder b = new StringBuilder(MAX_SHA_STORE_CHARS);
    for (int i = 0; i < raw.length() && b.length() < MAX_SHA_STORE_CHARS; i++) {
      char c = Character.toLowerCase(raw.charAt(i));
      if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) b.append(c);
    }
    return b.toString();
  }

  /**
   * v0.3.9: the short front summary of one SHA-256 — its first {@link #SHA_PREFIX_CHARS} hex
   * digits plus one ellipsis (the rest is masked) — or "" when there is no hex digit. Always at
   * most {@link #SHA_PREFIX_CHARS} + 1 characters.
   */
  public static String shaPrefix(String raw) {
    String hex = cleanSha(raw);
    if (hex.isEmpty()) return "";
    return hex.substring(0, Math.min(SHA_PREFIX_CHARS, hex.length())) + "\u2026";
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): one summary line comparing the expected
   * and the received SHA-256 prefixes ({@code SHA 기대 01234567… · 실제 fedcba98…}, six
   * languages), or "" when either side is missing so no partial line is ever shown.
   */
  public static String shaSummaryLine(String expected, String actual) {
    String e = shaPrefix(expected);
    String a = shaPrefix(actual);
    if (e.isEmpty() || a.isEmpty()) return "";
    return Lang.f("update_dl_detail_sha", e, a);
  }

  /** v0.3.7: a safe single-line file name — cleaned, token-masked, clipped to 80 chars. */
  public static String cleanFile(String raw) {
    if (raw == null) return "";
    return clip(UpdateHistory.sanitizeError(raw), MAX_FILE_CHARS);
  }

  /** v0.3.7: a safe single-line reason — cleaned, token-masked, clipped to 200 chars. */
  public static String cleanDetail(String raw) {
    if (raw == null) return "";
    String bounded =
        raw.length() > MAX_RAW_DETAIL_CHARS ? raw.substring(0, MAX_RAW_DETAIL_CHARS) : raw;
    return clip(UpdateHistory.sanitizeDetail(bounded), MAX_DETAIL_CHARS);
  }

  /** Surrogate-safe cut to at most {@code max} UTF-16 units, ending in an ellipsis when cut. */
  private static String clip(String s, int max) {
    if (s == null) return "";
    if (s.length() <= max) return s;
    if (max <= 0) return "";
    int end = max - 1;
    if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) end--;
    return s.substring(0, end).trim() + "\u2026";
  }

  /**
   * v0.3.7, v0.3.8: one localized download-record line — {@code 성공 · 12-29 21:40 ·
   * PadGuard-0.3.7.apk}, {@code 취소 · 12-29 21:40}, {@code 실패 · 12-29 21:40 · 저장 공간 부족}.
   * v0.3.8: when the record carries an elapsed time it sits right after the time —
   * {@code 성공 · 12-29 21:40 · 275 ms · PadGuard-0.3.8.apk}. Never null; "" for null or an
   * unusable record/time.
   */
  public static String line(Record rec, String timeText) {
    if (rec == null) return "";
    String time = UpdateHistory.cleanLine(timeText);
    if (time.isEmpty()) return "";
    String elapsed = elapsedText(rec.elapsedMs);
    String timePart = elapsed.isEmpty() ? time : time + " \u00b7 " + elapsed;
    return UpdateHistory.lastDownloadLine(rec.result, rec.file, rec.detail, timePart);
  }

  /**
   * v0.3.8: the detail dialog title of a failed download — {@code 다운로드 실패 상세 · HTTP 503}
   * when the reason is classified (offline · HTTP · timeout …), otherwise the plain {@code
   * 다운로드 실패 상세}. Never null.
   */
  public static String detailTitle(Record rec) {
    // v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): a successful record with a waiting APK has
    // its own detail dialog title.
    if (rec != null && RESULT_OK.equals(normalizeResult(rec.result))) {
      return Lang.t("update_dl_detail_title_ok");
    }
    if (!isFailure(rec)) return Lang.t("update_dl_detail_title_plain");
    // v0.3.9 audit (PadCTS v1.3.16 parity): a space failure is known from its result code even
    // when the raw OS text ("No space left on device") is not classified by failureReasonKey —
    // name it in the title.
    if ("space".equals(rec.result)) {
      return Lang.f("update_dl_detail_title_fail", Lang.t("update_dl_reason_space"));
    }
    // v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): an HTTP 5xx failure is titled with its
    // class name (HTTP 5xx) instead of the single status code.
    if (FILTER_HTTP_5XX.equals(failureClassOf(rec))) {
      return Lang.f("update_dl_detail_title_fail", filterLabel(FILTER_HTTP_5XX));
    }
    String key = UpdateHistory.failureReasonKey(rec.detail);
    if (key.isEmpty()) return Lang.t("update_dl_detail_title_plain");
    return Lang.f("update_dl_detail_title_fail", UpdateHistory.reasonLabel(rec.detail));
  }

  /**
   * v0.3.8: the concrete next step of one failed download (six languages), or "" for a null or
   * non-failure record. Space and hash failures get their own sentence; an offline / timeout /
   * HTTP failure reuses the download-specific hint; any other failure points at [다시 다운로드].
   */
  public static String nextAction(Record rec) {
    if (!isFailure(rec)) return "";
    // v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): a damaged published checksum file gets
    // its own next step (before the generic sha check — its result code is also sha).
    if ("update_reason_sha_asset".equals(UpdateHistory.failureReasonKey(rec.detail))) {
      return Lang.t("update_dl_next_sha_asset");
    }
    if ("space".equals(rec.result)) return Lang.t("update_dl_next_space");
    if ("sha".equals(rec.result)) return Lang.t("update_dl_next_verify");
    String key = UpdateHistory.failureReasonKey(rec.detail);
    if ("update_reason_offline".equals(key)) return Lang.t("update_dl_next_offline");
    if ("update_reason_timeout".equals(key)) return Lang.t("update_dl_next_timeout");
    if ("update_reason_http_403".equals(key)) return Lang.t("update_dl_next_http");
    // v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): a server error (HTTP 5xx) gets its own
    // "try again shortly" sentence, separate from 4xx refusals, offline and blocked addresses.
    if ("update_reason_http".equals(key)) {
      int code = UpdateHistory.httpStatus(rec.detail);
      if (code >= 500 && code <= 599) return Lang.t("update_dl_next_5xx");
      return Lang.t("update_dl_next_4xx");
    }
    // v0.3.15 (PayCal v0.6.9 · PadCTS v1.3.24 parity): a TLS (secure connection) failure has its
    // own next step instead of the generic [다시 다운로드] sentence.
    if ("update_reason_tls".equals(key)) return Lang.t("update_dl_next_tls");
    if ("update_reason_blocked".equals(key)) return Lang.t("update_dl_next_blocked");
    return Lang.t("update_dl_next_failed");
  }

  /**
   * v0.3.8: the token-masked detail dialog body of one failed download — time · elapsed ms, the
   * result, the full masked reason (up to 200 chars from the stored detail) and the next step.
   * Empty for null or non-failure records (successful and canceled rows never open a dialog).
   */
  public static String detailMessage(Record rec, String timeText) {
    if (!isFailure(rec)) return "";
    String t = UpdateHistory.cleanLine(timeText);
    StringBuilder sb = new StringBuilder();
    sb.append(Lang.t("update_detail_time"))
        .append(" \u00b7 ")
        .append(t.isEmpty() ? Lang.t("update_detail_unknown_time") : t);
    String elapsed = elapsedText(rec.elapsedMs);
    if (!elapsed.isEmpty()) sb.append(" \u00b7 ").append(elapsed);
    // v0.3.13: the result line names the failure class alongside the outcome — 실패 · HTTP 5xx.
    String clsLabel = failureClassOf(rec);
    StringBuilder resultPart = new StringBuilder(Lang.t("update_hist_fail"));
    if (!clsLabel.isEmpty()) resultPart.append(" \u00b7 ").append(filterLabel(clsLabel));
    sb.append('\n')
        .append(Lang.t("update_detail_result"))
        .append(" \u00b7 ")
        .append(resultPart);
    String reason = cleanDetail(rec.detail);
    // v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): the hash-failure tokens read as their
    // localized labels instead of the raw technical token; a damaged .sha256 asset token reads
    // as its own sentence as well.
    if ("digest-disagree".equals(reason)) {
      reason = Lang.t("update_reason_digest_mismatch");
    } else if ("SHA-256 mismatch".equalsIgnoreCase(reason)) {
      reason = Lang.t("update_reason_checksum_mismatch");
    } else if (reason.toLowerCase(Locale.ROOT).startsWith(AppUpdater.SHA_ASSET + ":")) {
      reason = Lang.t("update_sha_asset_failed");
    }
    sb.append("\n\n")
        .append(Lang.t("update_detail_reason"))
        .append('\n')
        .append(reason.isEmpty() ? Lang.t("update_detail_no_reason") : reason);
    // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): a checksum mismatch adds one short line
    // with the masked expected / actual SHA-256 prefixes (SHA 기대 01234567… · 실제 fedcba98…).
    // v0.3.10: an API-digest vs checksum disagreement uses its own wording (API 다이제스트 … ·
    // 체크섬 …), and a damaged checksum file names its cause instead.
    String shaLine =
        "update_reason_digest_mismatch".equals(UpdateHistory.failureReasonKey(rec.detail))
            ? shaApiSummaryLine(rec.shaExpected, rec.shaActual)
            : shaSummaryLine(rec.shaExpected, rec.shaActual);
    if (!shaLine.isEmpty()) sb.append("\n\n").append(shaLine);
    String assetLine = shaAssetSummaryLine(rec.detail);
    if (!assetLine.isEmpty()) sb.append("\n\n").append(assetLine);
    String next = nextAction(rec);
    if (!next.isEmpty()) {
      sb.append("\n\n").append(Lang.t("update_next_title")).append('\n').append(next);
    }
    return sb.toString();
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): true when a record's detail dialog can be
   * opened — a failed record, or a successful record while its verified APK is still waiting.
   */
  public static boolean detailOpenable(Record rec, boolean hasPendingApk) {
    if (rec == null) return false;
    if (isFailure(rec)) return true;
    return hasPendingApk && RESULT_OK.equals(normalizeResult(rec.result));
  }

  /** v0.3.10: detail body of a successful download record (time · elapsed, result, file, note). */
  private static String successDetailMessage(Record rec, String timeText) {
    String t = UpdateHistory.cleanLine(timeText);
    StringBuilder sb = new StringBuilder();
    sb.append(Lang.t("update_detail_time"))
        .append(" \u00b7 ")
        .append(t.isEmpty() ? Lang.t("update_detail_unknown_time") : t);
    String elapsed = elapsedText(rec.elapsedMs);
    if (!elapsed.isEmpty()) sb.append(" \u00b7 ").append(elapsed);
    sb.append('\n')
        .append(Lang.t("update_detail_result"))
        .append(" \u00b7 ")
        .append(Lang.t("update_hist_ok"));
    if (!rec.file.isEmpty()) {
      sb.append('\n')
          .append(Lang.t("update_dl_detail_file_label"))
          .append(" \u00b7 ")
          .append(rec.file);
    }
    sb.append("\n\n").append(Lang.t("update_dl_detail_ok_body"));
    return sb.toString();
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): the detail body with the waiting APK summary
   * (name · decimal size · SHA-256 first 12 hex) appended as its own block. Works for a failed
   * record and for a successful record while its verified file is still waiting; the 2-argument
   * {@link #detailMessage(Record, String)} stays failure-only.
   */
  public static String detailMessage(
      Record rec, String timeText, String pendingName, long pendingSizeBytes, String pendingSha256) {
    if (rec == null) return "";
    String base = detailMessage(rec, timeText);
    if (base.isEmpty()) {
      if (!RESULT_OK.equals(normalizeResult(rec.result))) return "";
      base = successDetailMessage(rec, timeText);
    }
    String pending = pendingSummary(pendingName, pendingSizeBytes, pendingSha256);
    if (pending.isEmpty()) return base;
    return base + "\n\n" + pending;
  }

  /**
   * v0.3.11 (PayCal v0.6.3 · PadCTS v1.3.19 parity): the same detail body with the waiting APK's
   * signing-key line ({@link #signerLine(String, int)}) under the pending summary, so a success
   * detail shows whether the downloaded APK carries the installed app's signing key before it is
   * installed. When the fingerprint is missing or malformed this is exactly the 5-argument body.
   */
  public static String detailMessage(
      Record rec,
      String timeText,
      String pendingName,
      long pendingSizeBytes,
      String pendingSha256,
      String pendingFingerprint,
      int signerState) {
    return detailMessage(
        rec, timeText, pendingName, pendingSizeBytes, pendingSha256, pendingFingerprint,
        signerState, "", "");
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the same detail body with the waiting APK's info line
   * ({@link #pendingMetaInfoLine}) and, when the install cannot run or changes nothing, the
   * advance notice ({@link #pendingCompatNotice}) appended under the signer line. Empty extras
   * give exactly the 7-argument body.
   */
  public static String detailMessage(
      Record rec,
      String timeText,
      String pendingName,
      long pendingSizeBytes,
      String pendingSha256,
      String pendingFingerprint,
      int signerState,
      String pendingMetaInfo,
      String compatNotice) {
    String base = detailMessage(rec, timeText, pendingName, pendingSizeBytes, pendingSha256);
    if (base.isEmpty()) return "";
    StringBuilder sb = new StringBuilder(base);
    String signer = signerLine(pendingFingerprint, signerState);
    if (!signer.isEmpty()) sb.append('\n').append(signer);
    String meta = UpdateHistory.cleanLine(pendingMetaInfo == null ? "" : pendingMetaInfo);
    if (!meta.isEmpty()) sb.append('\n').append(meta);
    String notice = UpdateHistory.cleanLine(compatNotice == null ? "" : compatNotice);
    if (!notice.isEmpty()) sb.append('\n').append(notice);
    return sb.toString();
  }

  /**
   * v0.3.8: TalkBack description of a failed download row — the visible line plus "tap to see
   * the full error reason (and next step)". Non-failure rows keep their plain line.
   */
  public static String detailA11y(Record rec, String timeText) {
    String line = line(rec, timeText);
    if (!isFailure(rec)) return line;
    String tail =
        nextAction(rec).isEmpty()
            ? Lang.t("update_detail_open_a11y")
            : Lang.t("update_detail_open_a11y_next");
    // v0.3.10 audit: an empty time leaves no visible line — never start the TalkBack text with ". ".
    return line.isEmpty() ? tail : line + ". " + tail;
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): TalkBack text of a failed download row —
   * the detail hint above plus the long-press copy hint. Non-failure rows keep their plain line.
   * v0.3.10 audit: the same empty-line guard for the long-press hint.
   */
  public static String detailRowA11y(Record rec, String timeText) {
    String base = detailA11y(rec, timeText);
    if (!isFailure(rec)) return base;
    String press = Lang.t("update_dl_longpress_a11y");
    return base.isEmpty() ? press : base + ". " + press;
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): TalkBack description of a download row that
   * can be opened — a failed row keeps its tap-to-open-reason hint, a successful row with a
   * waiting APK says it opens the downloaded file's details, and both add the long-press copy
   * hint. Rows that cannot be opened keep their plain line (empty when the time is blank).
   */
  public static String rowA11y(Record rec, String timeText, boolean hasPendingApk) {
    if (rec == null) return "";
    if (!detailOpenable(rec, hasPendingApk)) return line(rec, timeText);
    String press = Lang.t("update_dl_longpress_a11y");
    if (isFailure(rec)) {
      String base = detailA11y(rec, timeText);
      return base.isEmpty() ? press : base + ". " + press;
    }
    String line = line(rec, timeText);
    String open = Lang.t("update_dl_open_pending_a11y");
    // v0.3.10 audit: an empty line never turns into ". 탭하여 …".
    String base = line.isEmpty() ? open : line + ". " + open;
    return base + ". " + press;
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): one line of recent download statistics
   * over the stored records (at most {@link #MAX_RECORDS}): {@code 최근 3건 중 성공 1건 (33%) ·
   * 평균 189 ms} (six languages). A success is the {@code ok} result; canceled and failed
   * outcomes count in the total but not as successes. The average covers only records with a
   * sane elapsed time and is omitted when none has one (the rate-only sentence is shown). An
   * empty or all-null list returns "".
   */
  public static String statsLine(List<Record> records) {
    if (records == null) return "";
    int total = 0;
    int ok = 0;
    int timed = 0;
    long sum = 0L;
    for (Record r : records) {
      if (r == null) continue;
      // v0.3.12 audit: unknown result codes are skipped, the same window filter() / trendLine() use.
      String res = normalizeResult(r.result);
      if (res.isEmpty()) continue;
      if (total >= MAX_RECORDS) break;
      total++;
      if (RESULT_OK.equals(res)) ok++;
      long e = cleanElapsed(r.elapsedMs);
      if (e > 0L) {
        sum += e;
        timed++;
      }
    }
    if (total == 0) return "";
    int pct = (int) Math.round(ok * 100.0 / total);
    if (pct < 0) pct = 0;
    if (pct > 100) pct = 100;
    if (timed == 0) return Lang.f("update_dl_stats_rate", total, ok, pct);
    long avg = Math.round((double) sum / timed);
    if (avg < 0L) avg = 0L;
    return Lang.f("update_dl_stats", total, ok, pct, String.format(Locale.ROOT, "%,d", avg));
  }

  /**
   * v0.3.12 (PayCal v0.6.5 · PadCTS v1.3.20 parity): failure-class counts for the [진단 공유]
   * header — {@code HTTP 403 1 · HTTP 5xx 0 · 시간 초과 1 · 체크섬 0 · 체크섬 파일 손상 0 · 저장 공간 부족 0 · 그 밖의 실패 0}
   * in chip order with the same localized names. "" when there is no valid record; the
   * no-failure sentence when no record failed.
   */
  public static String categoryCountsLine(List<Record> records) {
    if (validCount(records) == 0) return "";
    int failures = 0;
    int seen = 0;
    if (records != null) {
      for (Record r : records) {
        if (r == null) continue;
        // v0.3.14 audit: skip unknown result codes before taking a window slot, the same valid
        // newest-MAX_RECORDS window count() / filter() / validCount() use. Otherwise ten damaged
        // codes ahead of a real failure read as "실패 없음" while the chips still count 1.
        String res = normalizeResult(r.result);
        if (res.isEmpty()) continue;
        if (seen >= MAX_RECORDS) break;
        seen++;
        if (RESULT_OK.equals(res) || "canceled".equals(res)) continue;
        failures++;
      }
    }
    if (failures == 0) return Lang.t("update_dl_no_failures");
    StringBuilder sb = new StringBuilder();
    for (int i = 2; i < FILTER_KEYS.length; i++) {
      String k = FILTER_KEYS[i];
      if (sb.length() > 0) sb.append(" \u00b7 ");
      sb.append(filterLabel(k)).append(' ').append(count(records, k));
    }
    return sb.toString();
  }

  /**
   * v0.3.12 (PayCal v0.6.4 · PadCTS v1.3.20 parity): the success-rate trend within the stored
   * window (at most {@link #MAX_RECORDS}) — how the newest record compares with the older ones,
   * e.g. {@code 성공률 추세 · 이전 2건 50% → 최신 1건 100% (상승)} (six languages). A success is the
   * {@code ok} result; canceled and failed records count as non-success. Empty when fewer than
   * two valid records exist.
   */
  public static String trendLine(List<Record> records) {
    List<Record> valid = new ArrayList<>();
    if (records != null) {
      for (Record r : records) {
        if (r == null) continue;
        if (normalizeResult(r.result).isEmpty()) continue;
        valid.add(r);
        if (valid.size() >= MAX_RECORDS) break;
      }
    }
    if (valid.size() < 2) return "";
    int newestPct = RESULT_OK.equals(normalizeResult(valid.get(0).result)) ? 100 : 0;
    int olderOk = 0;
    for (int i = 1; i < valid.size(); i++) {
      if (RESULT_OK.equals(normalizeResult(valid.get(i).result))) olderOk++;
    }
    int olderTotal = valid.size() - 1;
    int olderPct = (int) Math.round(olderOk * 100.0 / olderTotal);
    if (olderPct < 0) olderPct = 0;
    if (olderPct > 100) olderPct = 100;
    String dir =
        newestPct > olderPct
            ? Lang.t("update_trend_up")
            : (newestPct < olderPct ? Lang.t("update_trend_down") : Lang.t("update_trend_same"));
    return Lang.f("update_dl_trend", olderTotal, olderPct, newestPct, dir);
  }

  /** v0.3.9: number of valid (non-null) records, bounded by {@link #MAX_RECORDS}. */
  public static int validCount(List<Record> records) {
    int n = 0;
    if (records != null) {
      for (Record r : records) {
        if (r == null) continue;
        // v0.3.12 audit: an unknown result code ("") is not a valid outcome.
        if (normalizeResult(r.result).isEmpty()) continue;
        if (++n >= MAX_RECORDS) break;
      }
    }
    return n;
  }

  /**
   * v0.3.8: true when the detail dialog may offer the {@code [다시 다운로드]} shortcut — a hash
   * (sha) failure, or a failed record where downloading the same release again can succeed
   * (offline · timeout · HTTP 5xx · 408/429 · generic). A full volume (free space first), a 4xx
   * refusal (e.g. 403 rate limit handing out a new request immediately would only fail again 403),
   * a blocked address or a bad release response returns false. Canceled/ok rows are not failures.
   */
  public static boolean retryable(Record rec) {
    if (!isFailure(rec)) return false;
    if ("sha".equals(rec.result)) return true;
    if ("space".equals(rec.result)) return false;
    String key = UpdateHistory.failureReasonKey(rec.detail);
    if ("update_reason_blocked".equals(key)
        || "update_reason_bad_response".equals(key)
        || "update_reason_http_403".equals(key)) {
      return false;
    }
    if ("update_reason_http".equals(key)) {
      int code = UpdateHistory.httpStatus(rec.detail);
      return code >= 500 || code == 408 || code == 429;
    }
    return true;
  }

  /** Reads the stored download records (newest first, at most 3). A damaged value is an empty list. */
  public static List<Record> parse(String raw) {
    List<Record> out = new ArrayList<>();
    if (raw == null) return out;
    String text = raw.trim();
    if (text.isEmpty() || text.length() > MAX_RAW_CHARS) return out;
    Object root;
    try {
      root = new UpdateHistory.Parser(text).document();
    } catch (RuntimeException e) {
      return out;
    }
    if (!(root instanceof List)) return out;
    for (Object o : (List<?>) root) {
      if (out.size() >= MAX_RECORDS) break;
      if (!(o instanceof Map)) continue;
      Map<?, ?> m = (Map<?, ?>) o;
      Object resultVal = m.get("result");
      if (!(resultVal instanceof String)) continue;
      String result = normalizeResult((String) resultVal);
      if (result.isEmpty()) continue;
      long at = wholeTime(m.get("at"));
      if (at <= 0L || at > MAX_TIME_MS) continue;
      long elapsed = wholeElapsed(m.get("ms"));
      Object fileVal = m.get("file");
      Object detailVal = m.get("detail");
      Object shaWantVal = m.get("shaWant");
      Object shaGotVal = m.get("shaGot");
      out.add(
          new Record(
              result,
              at,
              elapsed,
              fileVal instanceof String ? (String) fileVal : "",
              detailVal instanceof String ? (String) detailVal : "",
              shaWantVal instanceof String ? (String) shaWantVal : "",
              shaGotVal instanceof String ? (String) shaGotVal : ""));
    }
    return Collections.unmodifiableList(out);
  }

  /**
   * v0.3.10 audit: the stored {@code at} must be a true JSON integer literal (Long/Integer/Short/
   * Byte) inside the sane time range — an exponent ({@code 1.7e12}) or fractional literal
   * ({@code 1.9}) the parser read as a Double is refused instead of being rounded into a time.
   */
  private static long wholeTime(Object v) {
    if (!(v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte)) {
      return -1L;
    }
    long n = ((Number) v).longValue();
    return n <= 0L || n > MAX_TIME_MS ? -1L : n;
  }

  /**
   * v0.3.8 audit: the stored {@code ms} must be a true JSON integer literal (Long/Integer/Short/
   * Byte) in 1..{@link #MAX_ELAPSED_MS} — a fractional ({@code 1.9}), exponent ({@code 1e3} /
   * {@code 1e300}), NaN/Infinity, string or boolean reads as 0 (no elapsed time).
   */
  private static long wholeElapsed(Object v) {
    if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
      return cleanElapsed(((Number) v).longValue());
    }
    return 0L;
  }

  /**
   * Puts one new download outcome in front of the stored records and serialises the newest
   * {@link #MAX_RECORDS} as compact JSON. An unknown result code or an out-of-range time is not
   * stored (the older records are kept); a damaged previous value is ignored.
   */
  public static String append(String raw, String result, long atMs, String file, String detail) {
    return append(raw, result, atMs, 0L, file, detail);
  }

  /**
   * v0.3.8: the same append with the download's monotonic elapsed time in ms (stored as
   * {@code "ms"} only when sane and positive; an invalid value is stored as 0 / omitted).
   */
  public static String append(
      String raw, String result, long atMs, long elapsedMs, String file, String detail) {
    return append(raw, result, atMs, elapsedMs, file, detail, "", "");
  }

  /**
   * v0.3.9: the same append with the masked expected / actual SHA-256 of a checksum failure
   * (stored as {@code shaWant} / {@code shaGot} only when hex digits remain; empty otherwise).
   */
  public static String append(
      String raw,
      String result,
      long atMs,
      long elapsedMs,
      String file,
      String detail,
      String shaExpected,
      String shaActual) {
    List<Record> prev = parse(raw);
    List<Record> all = new ArrayList<>(MAX_RECORDS);
    String res = normalizeResult(result);
    if (!res.isEmpty() && atMs > 0L && atMs <= MAX_TIME_MS) {
      all.add(new Record(res, atMs, elapsedMs, file, detail, shaExpected, shaActual));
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

  /** v0.3.12: one place that serialises the download records as compact JSON. */
  private static String serialize(List<Record> all) {
    StringBuilder b = new StringBuilder("[");
    for (int i = 0; i < all.size(); i++) {
      Record r = all.get(i);
      if (i > 0) b.append(',');
      b.append("{\"result\":").append(UpdateHistory.jsonString(r.result))
          .append(",\"at\":").append(r.atMs);
      if (r.elapsedMs > 0L) {
        b.append(",\"ms\":").append(r.elapsedMs);
      }
      b.append(",\"file\":").append(UpdateHistory.jsonString(r.file));
      if (!r.detail.isEmpty()) {
        b.append(",\"detail\":").append(UpdateHistory.jsonString(r.detail));
      }
      if (!r.shaExpected.isEmpty()) {
        b.append(",\"shaWant\":").append(UpdateHistory.jsonString(r.shaExpected));
      }
      if (!r.shaActual.isEmpty()) {
        b.append(",\"shaGot\":").append(UpdateHistory.jsonString(r.shaActual));
      }
      b.append('}');
    }
    return b.append(']').toString();
  }

  /**
   * v0.3.7: the diagnostics report block for the download history — the heading line
   * ({@code 다운로드 기록 (최근 3건):}) followed by one bullet line per record (at most
   * {@link #MAX_RECORDS}), joined by newlines. An empty or null list returns {} so the caller
   * appends nothing. Every line is cleaned and clipped by {@link UpdateHistory#cleanLine(String)}.
   */
  public static List<String> reportLines(List<Record> records) {
    List<String> out = new ArrayList<>();
    List<String> bullets = reportBullets(records);
    if (bullets.isEmpty()) return out;
    out.add(reportHeading(bullets.size()));
    out.addAll(bullets);
    return out;
  }

  /**
   * v1.0.0 final audit: heading line of the download-record block for {@code count} kept bullet
   * lines — split out of {@link #reportLines(List)} so the diagnostics report can rebuild the
   * heading with the number of rows that actually fit under the 4,000-char cap.
   */
  public static String reportHeading(int count) {
    return UpdateHistory.cleanLine(Lang.f("update_dl_history_title", count)) + ":";
  }

  /**
   * v1.0.0 final audit: the cleaned newest-first bullet lines of the download records, at most
   * {@link #MAX_RECORDS}, without the heading — used by {@link #reportLines(List)} and the
   * budgeted diagnostics assembly ({@link UpdateHistory#diagnosticsWithRecords}).
   */
  public static List<String> reportBullets(List<Record> records) {
    List<String> bullets = new ArrayList<>();
    if (records == null) return bullets;
    for (Record r : records) {
      if (r == null) continue;
      if (bullets.size() >= MAX_RECORDS) break;
      // v0.3.7 audit: the bullet prefix is included in the 300-char diagnostics line cap (the
      // report cleaned each bullet again, so a 300-char reason lost its tail to the "• " prefix).
      String bullet = UpdateHistory.cleanLine("\u2022 " + line(r, formatTime(r.atMs)));
      if (bullet.isEmpty() || "\u2022".equals(bullet)) continue;
      bullets.add(bullet);
    }
    return bullets;
  }

  /** "MM-dd HH:mm" of a stored download record time (clamped to the sane range). */
  private static String formatTime(long ms) {
    long t = Math.min(MAX_TIME_MS, Math.max(0L, ms));
    try {
      return new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new java.util.Date(t));
    } catch (RuntimeException e) {
      return String.valueOf(t);
    }
  }
}
