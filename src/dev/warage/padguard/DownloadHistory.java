// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.7 → v0.3.9 — last three update-download outcomes (result · time · elapsed ms ·
// file · reason · masked SHA prefixes) with a failed-row detail dialog, [다시 다운로드]
// shortcut, [복사] / long-press copy, one-line statistics and a masked expected/actual SHA-256
// summary, pure Java. PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1 parity.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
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

  /** Records kept for the card and the diagnostics report (최근 3건). */
  public static final int MAX_RECORDS = 3;
  /** Result code of a verified download (the newest pending APK is on disk). */
  public static final String RESULT_OK = "ok";
  /** v0.3.10: download-history filter values (전체 · 성공 · 실패), same chip words as the check history. */
  public static final String FILTER_ALL = "all";
  /** v0.3.10: only successful ({@code ok}) download records. */
  public static final String FILTER_OK = "ok";
  /** v0.3.10: only failed download records (space · sha · failed) — canceled shows under 전체 only. */
  public static final String FILTER_FAIL = "fail";
  /** Longest stored JSON text read back ({@code 3} worst-case records round-trip comfortably). */
  public static final int MAX_RAW_CHARS = 4096;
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

  /** v0.3.10: normalizes a stored / restored download filter — unknown values fall back to 전체. */
  public static String normalizeFilter(String filter) {
    if (FILTER_OK.equals(filter)) return FILTER_OK;
    if (FILTER_FAIL.equals(filter)) return FILTER_FAIL;
    return FILTER_ALL;
  }

  /** Lang key of a download filter chip label (전체 · 성공 · 실패 — the same short words as the check filters). */
  public static String filterLabelKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_OK.equals(f)) return "update_hist_filter_success";
    if (FILTER_FAIL.equals(f)) return "update_hist_filter_failure";
    return "update_hist_filter_all";
  }

  /** Localized download filter chip label. Never null. */
  public static String filterLabel(String filter) {
    return Lang.t(filterLabelKey(filter));
  }

  /**
   * v0.3.10: the download records shown under one filter, in the original newest-first order.
   * 성공 keeps only {@code ok} records, 실패 keeps only the failure codes (space · sha · failed — a
   * canceled download is neither and shows under 전체 only), 전체 keeps everything. Null entries
   * are skipped; the source list is never modified.
   */
  public static List<Record> filter(List<Record> source, String filter) {
    List<Record> out = new ArrayList<>();
    if (source == null) return Collections.unmodifiableList(out);
    String f = normalizeFilter(filter);
    for (Record r : source) {
      if (r == null) continue;
      if (FILTER_OK.equals(f) && !RESULT_OK.equals(r.result)) continue;
      if (FILTER_FAIL.equals(f) && !isFailure(r)) continue;
      out.add(r);
    }
    return Collections.unmodifiableList(out);
  }

  /** v0.3.10: number of stored records matching a filter. */
  public static int count(List<Record> source, String filter) {
    return filter(source, filter).size();
  }

  /** v0.3.10: count badge of one filter chip — {@code 전체 3} · {@code 성공 1} · {@code 실패 1}. */
  public static String chipLabel(String filter, List<Record> records) {
    String f = normalizeFilter(filter);
    return filterLabel(f) + " " + count(records, f);
  }

  /** v0.3.10: Lang key of a filter chip's TalkBack description (with its count slot). */
  public static String filterDescKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_OK.equals(f)) return "update_dl_filter_success_desc";
    if (FILTER_FAIL.equals(f)) return "update_dl_filter_failure_desc";
    return "update_dl_filter_all_desc";
  }

  /** v0.3.10: Lang key of the honest empty-filter line, or "" for 전체. */
  public static String emptyFilterKey(String filter) {
    String f = normalizeFilter(filter);
    if (FILTER_OK.equals(f)) return "update_dl_empty_success";
    if (FILTER_FAIL.equals(f)) return "update_dl_empty_failure";
    return "";
  }

  /** v0.3.10: localized empty-filter line ("" for 전체). Never null. */
  public static String emptyFilterText(String filter) {
    String key = emptyFilterKey(filter);
    return key.isEmpty() ? "" : Lang.t(key);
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
    if ("update_reason_http_403".equals(key) || "update_reason_http".equals(key)) {
      return Lang.t("update_dl_next_http");
    }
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
    sb.append('\n')
        .append(Lang.t("update_detail_result"))
        .append(" \u00b7 ")
        .append(Lang.t("update_hist_fail"));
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
      if (total >= MAX_RECORDS) break;
      total++;
      if (RESULT_OK.equals(r.result)) ok++;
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

  /** v0.3.9: number of valid (non-null) records, bounded by {@link #MAX_RECORDS}. */
  public static int validCount(List<Record> records) {
    int n = 0;
    if (records != null) {
      for (Record r : records) {
        if (r == null) continue;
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
    if (records == null) return out;
    List<String> bullets = new ArrayList<>();
    for (Record r : records) {
      if (r == null) continue;
      if (bullets.size() >= MAX_RECORDS) break;
      // v0.3.7 audit: the bullet prefix is included in the 300-char diagnostics line cap (the
      // report cleaned each bullet again, so a 300-char reason lost its tail to the "• " prefix).
      String bullet = UpdateHistory.cleanLine("\u2022 " + line(r, formatTime(r.atMs)));
      if (bullet.isEmpty() || "\u2022".equals(bullet)) continue;
      bullets.add(bullet);
    }
    if (bullets.isEmpty()) return out;
    out.add(UpdateHistory.cleanLine(Lang.f("update_dl_history_title", bullets.size())) + ":");
    out.addAll(bullets);
    return out;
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
