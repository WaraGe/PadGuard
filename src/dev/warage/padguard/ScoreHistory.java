// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.7 light per-app protection score history (date + score per change).
// Pure Java (no Android imports) so the trend rules and the cap are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * v0.2.7: a light per-app protection-score history so the effect of a fix is visible as a trend
 * (for example {@code 62 → 87 (+25)}). One entry (score + time) is kept per app when its score
 * changes, or on a new day when the score stayed the same, so the list stays small.
 *
 * <p><b>Light and private</b>: only the validated package name, an integer score 0..100 and the
 * time it was recorded are stored — never readings, pasted text, app labels or device
 * identifiers. At most {@link #MAX_PER_APP} entries per app, {@link #MAX_APPS} apps and
 * {@link #MAX_ENCODED_CHARS} characters; older entries are dropped first.
 */
public final class ScoreHistory {
  private ScoreHistory() {}

  public static final String CODEC_VERSION = "v1";
  public static final int MAX_PER_APP = 6;
  public static final int MAX_APPS = 60;
  public static final int MAX_ENCODED_CHARS = 6000;
  /** Longest package name accepted in stored history (same bound as TrackerApps). */
  public static final int MAX_PKG_CHARS = 255;

  /** One recorded score: the app, the 0..100 score and when it was recorded. */
  public static final class Entry {
    public final String pkg;
    public final int score;
    public final long atMs;

    public Entry(String pkg, int score, long atMs) {
      this.pkg = pkg;
      this.score = Math.max(0, Math.min(ProtectionScore.MAX_SCORE, score));
      this.atMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, atMs));
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Entry)) return false;
      Entry e = (Entry) other;
      return score == e.score && atMs == e.atMs && (pkg == null ? e.pkg == null : pkg.equals(e.pkg));
    }

    @Override
    public int hashCode() {
      int h = pkg == null ? 0 : pkg.hashCode();
      h = 31 * h + score;
      h = 31 * h + (int) (atMs ^ (atMs >>> 32));
      return h;
    }
  }

  /** Local calendar day number of {@code nowMs} using the device time zone (for the new-day rule). */
  public static long dayNumber(long nowMs) {
    int offset;
    try {
      offset = TimeZone.getDefault().getOffset(nowMs);
    } catch (RuntimeException e) {
      offset = 0;
    }
    return dayNumber(nowMs, offset);
  }

  /** Day number for an explicit UTC offset in milliseconds (test seam). */
  public static long dayNumber(long nowMs, int offsetMs) {
    return Math.floorDiv(nowMs + offsetMs, 86_400_000L);
  }

  /**
   * Decodes the stored history. Never throws: a wrong header, invalid package name, score outside
   * 0..100, non-numeric or out-of-range time is skipped; only the newest {@link #MAX_PER_APP}
   * entries per app and at most {@link #MAX_APPS} apps (most recently recorded first) are kept.
   * Entries per app are in ascending time order.
   */
  public static LinkedHashMap<String, List<Entry>> decode(String encoded) {
    LinkedHashMap<String, List<Entry>> out = new LinkedHashMap<>();
    if (encoded == null || encoded.isEmpty()) return out;
    String text = encoded;
    if (text.length() > MAX_ENCODED_CHARS) {
      // v1.0.0 final audit: a blind substring(0, MAX_ENCODED_CHARS) cut a line in the middle of
      // its next field — "com.ex.a0|80|1798600000000" truncated to "com.ex.a0|80|17" decoded as a
      // real entry with a 1970 timestamp (the same hazard GuardHistory v0.1.15 fixed). Keep only
      // complete lines inside the bound; a single oversized line with no newline inside it holds
      // nothing trustworthy. The '\r' of a CRLF that ends the kept text goes with its newline.
      int nl = text.lastIndexOf('\n', MAX_ENCODED_CHARS - 1);
      if (nl < 0) return out;
      int end = nl > 0 && text.charAt(nl - 1) == '\r' ? nl - 1 : nl;
      text = text.substring(0, end);
    }
    String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    if (lines.length == 0 || !CODEC_VERSION.equals(lines[0].trim())) return out;
    for (int i = 1; i < lines.length; i++) {
      String line = lines[i];
      if (line.isEmpty()) continue;
      String[] parts = line.split("\\|", -1);
      if (parts.length != 3) continue;
      String pkg = parts[0];
      if (!TrackerApps.isValidPackage(pkg)) continue;
      int score;
      long at;
      try {
        score = Integer.parseInt(parts[1]);
        at = Long.parseLong(parts[2]);
      } catch (NumberFormatException e) {
        continue;
      }
      if (score < 0 || score > ProtectionScore.MAX_SCORE) continue;
      if (at < 0L || at > BackupStamp.MAX_AT_MS) continue;
      List<Entry> list = out.get(pkg);
      if (list == null) {
        list = new ArrayList<>();
        out.put(pkg, list);
      }
      list.add(new Entry(pkg, score, at));
    }
    LinkedHashMap<String, List<Entry>> trimmed = new LinkedHashMap<>();
    List<Map.Entry<String, List<Entry>>> apps = new ArrayList<>(out.entrySet());
    // most recently recorded apps first, so the MAX_APPS cap keeps the freshest history
    Collections.sort(
        apps,
        (a, b) -> {
          long la = latestAt(a.getValue());
          long lb = latestAt(b.getValue());
          return la == lb ? a.getKey().compareTo(b.getKey()) : (la > lb ? -1 : 1);
        });
    for (Map.Entry<String, List<Entry>> e : apps) {
      if (trimmed.size() >= MAX_APPS) break;
      List<Entry> list = new ArrayList<>(e.getValue());
      Collections.sort(list, (x, y) -> Long.compare(x.atMs, y.atMs));
      while (list.size() > MAX_PER_APP) list.remove(0);
      trimmed.put(e.getKey(), list);
    }
    return trimmed;
  }

  private static long latestAt(List<Entry> list) {
    long max = 0L;
    if (list != null) {
      for (Entry e : list) if (e != null && e.atMs > max) max = e.atMs;
    }
    return max;
  }

  /**
   * Encodes the history as {@code "v1"} plus one {@code pkg|score|atMs} line per entry (apps by
   * newest entry first, entries per app oldest first). Invalid entries are dropped; when the
   * whole string would exceed {@link #MAX_ENCODED_CHARS} the oldest entry is dropped repeatedly
   * until it fits. Empty history encodes to "".
   */
  public static String encode(Map<String, List<Entry>> history) {
    if (history == null || history.isEmpty()) return "";
    LinkedHashMap<String, List<Entry>> clean = new LinkedHashMap<>();
    for (Map.Entry<String, List<Entry>> e : history.entrySet()) {
      if (e == null || e.getKey() == null || e.getValue() == null) continue;
      String pkg = e.getKey();
      if (!TrackerApps.isValidPackage(pkg)) continue;
      List<Entry> list = new ArrayList<>();
      for (Entry en : e.getValue()) {
        if (en == null || en.score < 0 || en.score > ProtectionScore.MAX_SCORE) continue;
        if (en.atMs < 0L || en.atMs > BackupStamp.MAX_AT_MS) continue;
        list.add(en);
      }
      if (list.isEmpty()) continue;
      Collections.sort(list, (x, y) -> Long.compare(x.atMs, y.atMs));
      while (list.size() > MAX_PER_APP) list.remove(0);
      clean.put(pkg, list);
    }
    // keep at most MAX_APPS apps, the most recent first
    List<String> pkgs = new ArrayList<>(clean.keySet());
    Collections.sort(
        pkgs,
        (a, b) -> {
          long la = latestAt(clean.get(a));
          long lb = latestAt(clean.get(b));
          return la == lb ? a.compareTo(b) : (la > lb ? -1 : 1);
        });
    while (pkgs.size() > MAX_APPS) pkgs.remove(pkgs.size() - 1);
    String out = build(pkgs, clean);
    // drop the oldest entry until the encoded string fits the cap
    while (out.length() > MAX_ENCODED_CHARS) {
      String oldestPkg = null;
      int oldestIdx = -1;
      long oldestAt = Long.MAX_VALUE;
      for (String p : pkgs) {
        List<Entry> list = clean.get(p);
        if (list == null || list.isEmpty()) continue;
        Entry first = list.get(0);
        if (first.atMs < oldestAt) {
          oldestAt = first.atMs;
          oldestPkg = p;
          oldestIdx = 0;
        }
      }
      if (oldestPkg == null) break;
      List<Entry> list = clean.get(oldestPkg);
      list.remove(oldestIdx);
      if (list.isEmpty()) clean.remove(oldestPkg);
      pkgs = new ArrayList<>(clean.keySet());
      Collections.sort(
          pkgs,
          (a, b) -> {
            long la = latestAt(clean.get(a));
            long lb = latestAt(clean.get(b));
            return la == lb ? a.compareTo(b) : (la > lb ? -1 : 1);
          });
      out = build(pkgs, clean);
    }
    return out;
  }

  private static String build(List<String> pkgsNewestFirst, Map<String, List<Entry>> clean) {
    StringBuilder body = new StringBuilder();
    for (String p : pkgsNewestFirst) {
      List<Entry> list = clean.get(p);
      if (list == null) continue;
      for (Entry e : list) {
        if (body.length() > 0) body.append('\n');
        body.append(p).append('|').append(e.score).append('|').append(e.atMs);
      }
    }
    if (body.length() == 0) return "";
    return CODEC_VERSION + "\n" + body;
  }

  /**
   * v0.2.7: records this render's scores into the history and returns the next encoded string
   * (identical to {@code encoded} when nothing new was recorded). One entry is appended for an
   * app only when its score changed since the last recorded entry, or when the calendar day
   * ({@code dayNumber}) of the last entry is a different day. Only apps in {@code tracked} are
   * kept; entries for apps with no score this time (uninstalled) stay as history.
   */
  public static String record(
      String encoded,
      List<String> tracked,
      Map<String, Integer> scores,
      long nowMs,
      long dayNumber) {
    LinkedHashMap<String, List<Entry>> map = decode(encoded);
    java.util.HashSet<String> keep = new java.util.HashSet<>();
    if (tracked != null) {
      for (String p : tracked) if (p != null && TrackerApps.isValidPackage(p)) keep.add(p);
    }
    java.util.Iterator<String> it = map.keySet().iterator();
    while (it.hasNext()) {
      if (!keep.contains(it.next())) it.remove();
    }
    if (scores != null && nowMs >= 0L) {
      // v0.2.9 audit: clamp the stored time to BackupStamp.MAX_AT_MS and compare the day number
      // of the SAME clamped timestamp — before, a clock past year 9999 (or before 1970) made
      // dayNumber(last.atMs) disagree with the caller's day forever, appending a duplicate entry
      // on every render and pushing the real history past the 6-entry cap. A clock before 1970 is
      // not trusted at all: nothing is appended.
      long stamp = Math.min(BackupStamp.MAX_AT_MS, nowMs);
      long dayForStamp = stamp == nowMs ? dayNumber : dayNumber(stamp);
      for (Map.Entry<String, Integer> e : scores.entrySet()) {
        String pkg = e.getKey();
        Integer sc = e.getValue();
        if (pkg == null || sc == null || !TrackerApps.isValidPackage(pkg)) continue;
        // v0.2.8 audit: record only apps that are in the tracked list — the old loop filtered
        // old history by `keep` but then appended a score for any package passed in `scores`,
        // so a stale/foreign score entry survived the "tracked apps only" contract.
        if (!keep.contains(pkg)) continue;
        if (sc < 0 || sc > ProtectionScore.MAX_SCORE) continue;
        List<Entry> list = map.get(pkg);
        if (list == null) {
          list = new ArrayList<>();
          map.put(pkg, list);
        }
        boolean append = list.isEmpty();
        if (!append) {
          Entry last = list.get(list.size() - 1);
          long lastDay = dayNumber(last.atMs);
          append = last.score != sc || lastDay != dayForStamp;
        }
        if (append) list.add(new Entry(pkg, sc, stamp));
      }
    }
    if (map.isEmpty()) return "";
    return encode(map);
  }

  /** Entries of one app in ascending time order (never null). */
  public static List<Entry> entries(String encoded, String pkg) {
    if (pkg == null) return new ArrayList<>();
    List<Entry> list = decode(encoded).get(pkg);
    return list == null ? new ArrayList<>() : list;
  }

  /**
   * v0.2.10: entries of one app from an already decoded history ({@link #decode(String)}), never
   * null. Looking a row up in the map is O(1) instead of decoding the whole string again for
   * every tracked-app row on every render and search keystroke.
   */
  public static List<Entry> entriesOf(Map<String, List<Entry>> decoded, String pkg) {
    if (decoded == null || pkg == null) return Collections.emptyList();
    List<Entry> list = decoded.get(pkg);
    return list == null ? Collections.emptyList() : list;
  }

  /** v0.2.10: number of apps with history in an already decoded history (no re-decode). */
  public static int appCountDecoded(Map<String, List<Entry>> decoded) {
    return decoded == null ? 0 : decoded.size();
  }

  /** v0.2.10: total entries of an already decoded history (no re-decode). */
  public static int countDecoded(Map<String, List<Entry>> decoded) {
    int n = 0;
    if (decoded != null) {
      for (List<Entry> list : decoded.values()) {
        if (list != null) n += list.size();
      }
    }
    return n;
  }

  /** Latest recorded score of an app, or null when it has no history. */
  public static Integer latestScore(String encoded, String pkg) {
    List<Entry> list = entries(encoded, pkg);
    return list.isEmpty() ? null : list.get(list.size() - 1).score;
  }

  /** Signed score change between the last two entries (0 when fewer than two). */
  public static int delta(List<Entry> history) {
    if (history == null || history.size() < 2) return 0;
    return history.get(history.size() - 1).score - history.get(history.size() - 2).score;
  }

  /**
   * v0.2.7: compact trend text for the score badge dialog and row caption — a single recorded
   * score is just its number ("87"); two or more read as the previous → latest score with the
   * signed change ("62 → 87 (+25)"). Empty history gives "".
   */
  public static String shortTrend(List<Entry> history) {
    if (history == null || history.isEmpty()) return "";
    Entry last = history.get(history.size() - 1);
    if (history.size() == 1) return String.valueOf(last.score);
    Entry prev = history.get(history.size() - 2);
    int d = last.score - prev.score;
    String signed = d > 0 ? "+" + d : String.valueOf(d);
    return prev.score + " → " + last.score + " (" + signed + ")";
  }

  /** The newest {@code max} entries (oldest first among those kept); [] when none. */
  public static List<Entry> tail(List<Entry> history, int max) {
    List<Entry> out = new ArrayList<>();
    if (history == null || max <= 0) return out;
    int from = Math.max(0, history.size() - max);
    for (int i = from; i < history.size(); i++) {
      if (history.get(i) != null) out.add(history.get(i));
    }
    return out;
  }

  // ------------------------------------- v0.3.0 sparkline period filter (전체 · 7일 · 30일)

  /** v0.3.0: period filter values for the row sparkline / trend caption — all recorded entries. */
  public static final int TREND_ALL = 0;
  /** v0.3.0: period filter value — entries of the last 7 days. */
  public static final int TREND_7 = 7;
  /** v0.3.0: period filter value — entries of the last 30 days. */
  public static final int TREND_30 = 30;
  /** Milliseconds in one day (the same 86,400,000 used by the day-number rule). */
  private static final long DAY_MS = 86_400_000L;

  /** v0.3.0: only the three supported period values pass; anything else means 전체 (0). */
  public static int sanitizeTrendDays(int days) {
    return days == TREND_7 || days == TREND_30 ? days : TREND_ALL;
  }

  /**
   * v0.3.0: entries inside the period filter — {@code days} 0 (전체) returns a copy of every non-null
   * entry, 7 / 30 keep entries recorded at or after {@code nowMs - days} days. Never mutates or
   * returns the caller's list (the decoded history stays intact), null entries are skipped, and an
   * unknown period value falls back to 전체. A non-positive {@code nowMs} with a day window has no
   * trustworthy "now", so it returns an empty list instead of guessing. The window is at most
   * 30 days, so {@code nowMs - span} can never underflow for a positive clock.
   */
  public static List<Entry> withinDays(List<Entry> history, long nowMs, int days) {
    List<Entry> out = new ArrayList<>();
    if (history == null || history.isEmpty()) return out;
    int d = sanitizeTrendDays(days);
    if (d == TREND_ALL) {
      for (Entry e : history) {
        if (e != null) out.add(e);
      }
      return out;
    }
    if (nowMs <= 0L) return out;
    long cutoff = nowMs - (long) d * DAY_MS;
    for (Entry e : history) {
      if (e != null && e.atMs >= cutoff) out.add(e);
    }
    return out;
  }

  /**
   * v0.3.1: highest recorded score in the list, or -1 when the list is null / empty / only null
   * entries. Used by the score-badge dialog's per-period high · low line.
   */
  public static int maxScore(List<Entry> history) {
    int max = -1;
    if (history != null) {
      for (Entry e : history) {
        if (e != null && e.score > max) max = e.score;
      }
    }
    return max;
  }

  /**
   * v0.3.1: lowest recorded score in the list, or -1 when the list is null / empty / only null
   * entries. A real 0 score is returned as 0 (never mistaken for "no entry").
   */
  public static int minScore(List<Entry> history) {
    int min = -1;
    if (history != null) {
      for (Entry e : history) {
        if (e != null && (min < 0 || e.score < min)) min = e.score;
      }
    }
    return min;
  }

  // ------------------------------------- v0.2.8 export · delete (per app / whole)

  /** v0.2.8: JSON document type written by {@link #exportJson}. */
  public static final String EXPORT_TYPE = "score_history";
  /** v0.2.8: schema written into the exported score history document. */
  public static final int EXPORT_VERSION = 1;
  /** v0.2.8: key that starts the exported apps array. */
  public static final String EXPORT_APPS_KEY = "\"apps\"";

  /** v0.2.8: number of apps that have at least one history entry. */
  public static int appCount(String encoded) {
    return decode(encoded).size();
  }

  /** v0.2.8: total number of history entries across all apps. */
  public static int count(String encoded) {
    int n = 0;
    for (List<Entry> list : decode(encoded).values()) {
      if (list != null) n += list.size();
    }
    return n;
  }

  /**
   * v0.2.8: removes one app's history and returns the re-encoded history ("" when nothing is
   * left, or when {@code pkg} is not a valid package name — the input is returned re-encoded, so
   * invalid stored lines are cleaned out too).
   */
  public static String removeApp(String encoded, String pkg) {
    LinkedHashMap<String, List<Entry>> map = decode(encoded);
    if (pkg == null || pkg.isEmpty()) return encode(map);
    map.remove(pkg);
    return encode(map);
  }

  /**
   * v0.2.8: serializes the whole score history as a standalone JSON document (separate from the
   * tracked-apps backup):
   * {@code {"app":"PadGuard","type":"score_history","schema":1,"exportedAt":"…","apps":[{"package":"…","name":"…","entries":[{"score":62,"at":1798529000000}]}]}}
   * Apps are newest-first (same order as {@link #encode}), entries oldest-first. Only validated
   * package names, integer scores 0..100 and times are written; names are cleaned to one bounded
   * line and fall back to the package name. Invalid entries are dropped.
   */
  public static String exportJson(String encoded) {
    return exportJson(encoded, null, TrackerBackup.isoNow());
  }

  /** Same as {@link #exportJson(String)} with explicit labels and an {@code exportedAt} value. */
  public static String exportJson(
      String encoded, Map<String, String> labels, String exportedAt) {
    LinkedHashMap<String, List<Entry>> map = decode(encoded);
    StringBuilder sb = new StringBuilder();
    sb.append("{\"app\":\"")
        .append(TrackerBackup.APP)
        .append("\",\"type\":\"")
        .append(EXPORT_TYPE)
        .append("\",\"schema\":")
        .append(EXPORT_VERSION);
    String at = TrackerBackup.sanitizeTimestamp(exportedAt);
    if (!at.isEmpty()) {
      sb.append(",\"exportedAt\":\"").append(at).append('"');
    }
    sb.append(',').append(EXPORT_APPS_KEY).append(":[");
    boolean firstApp = true;
    for (Map.Entry<String, List<Entry>> e : map.entrySet()) {
      String pkg = e.getKey();
      if (!TrackerApps.isValidPackage(pkg)) continue;
      List<Entry> list = e.getValue();
      if (list == null || list.isEmpty()) continue;
      if (!firstApp) sb.append(',');
      firstApp = false;
      String name = TrackerBackup.cleanSelectionName(labels == null ? null : labels.get(pkg));
      if (name.isEmpty()) name = pkg;
      sb.append("{\"package\":\"").append(pkg).append("\",\"name\":\"");
      TrackerBackup.appendJsonString(sb, name);
      sb.append("\",\"entries\":[");
      boolean firstEntry = true;
      for (Entry en : list) {
        if (en == null) continue;
        if (en.score < 0 || en.score > ProtectionScore.MAX_SCORE) continue;
        if (en.atMs < 0L || en.atMs > BackupStamp.MAX_AT_MS) continue;
        if (!firstEntry) sb.append(',');
        firstEntry = false;
        sb.append("{\"score\":").append(en.score).append(",\"at\":").append(en.atMs).append('}');
      }
      sb.append("]}");
    }
    sb.append("]}");
    return sb.toString();
  }

  // ------------------------------------- v0.2.9 JSON import · merge

  /** v0.2.9: largest score-history JSON document accepted for import (200,000 chars). */
  public static final int IMPORT_MAX_CHARS = 200_000;

  /** v0.2.9: import rejection reasons (empty string = accepted). */
  public static final String REASON_EMPTY = "empty";
  public static final String REASON_TOO_LARGE = "too_large";
  public static final String REASON_BAD_JSON = "bad_json";
  public static final String REASON_TOO_DEEP = "too_deep";
  public static final String REASON_FIELD_TYPE = "field_type";
  public static final String REASON_UNSUPPORTED_SCHEMA = "unsupported_schema";
  public static final String REASON_NOT_SCORE_HISTORY = "not_score_history";
  public static final String REASON_NO_APPS = "no_apps";
  public static final String REASON_NO_ENTRIES = "no_entries";

  /**
   * v0.2.9: outcome of {@link #importJson(String)} — the validated, de-duplicated and capped
   * history (newest app first, entries oldest first) plus counts. On rejection {@link #history}
   * is empty and {@link #reason} names why.
   */
  public static final class ImportResult {
    public final String reason;
    public final LinkedHashMap<String, List<Entry>> history;
    public final int apps;
    public final int entries;
    /** Invalid app records / entries that were skipped while parsing. */
    public final int ignored;

    ImportResult(
        String reason,
        LinkedHashMap<String, List<Entry>> history,
        int apps,
        int entries,
        int ignored) {
      this.reason = reason == null ? "" : reason;
      this.history = history == null ? new LinkedHashMap<>() : history;
      this.apps = apps;
      this.entries = entries;
      this.ignored = ignored;
    }

    public boolean ok() {
      return reason.isEmpty();
    }

    static ImportResult invalid(String reason, int ignored) {
      return new ImportResult(reason, new LinkedHashMap<>(), 0, 0, ignored);
    }
  }

  /**
   * v0.2.9: parses a score-history JSON document written by {@link #exportJson(String)}
   * ({@code {"app":"PadGuard","type":"score_history","schema":1,"apps":[{"package","name","entries":[{"score","at"}]}]}}).
   * Never throws.
   *
   * <p>Only the validated package name, an integer score 0..100 and a time 0..{@link
   * BackupStamp#MAX_AT_MS} are kept — the {@code name} field and every other field are ignored
   * (never stored). The document must be one strict JSON object whose {@code type} is
   * {@value #EXPORT_TYPE}; a {@code schema} other than {@value #EXPORT_VERSION}, a wrong {@code
   * app}, malformed JSON, nesting deeper than {@link TrackerBackup#MAX_JSON_DEPTH} or more than
   * {@link #IMPORT_MAX_CHARS} characters rejects the whole document. Invalid entries (wrong
   * type, non-integer score/time, out of range, bad package) are skipped and counted in {@link
   * ImportResult#ignored}; exact duplicates collapse. Result keeps at most {@link #MAX_PER_APP}
   * newest entries per app and {@link #MAX_APPS} apps (newest first).
   */
  public static ImportResult importJson(String text) {
    if (text == null) return ImportResult.invalid(REASON_EMPTY, 0);
    String t = TrackerBackup.stripBomAndSpace(text);
    if (t.isEmpty()) return ImportResult.invalid(REASON_EMPTY, 0);
    if (t.length() > IMPORT_MAX_CHARS) return ImportResult.invalid(REASON_TOO_LARGE, 0);
    if (t.charAt(0) != '{') return ImportResult.invalid(REASON_NOT_SCORE_HISTORY, 0);
    if (!TrackerBackup.objectClosed(t)) return ImportResult.invalid(REASON_BAD_JSON, 0);
    // v0.2.10 audit: the shared object scanners ignore anything after the closing brace, so a
    // file holding two concatenated objects (or a truncated object plus junk) used to import
    // silently. Only JSON whitespace may follow the top-level object.
    int topEnd = objectEnd(t);
    if (topEnd < 0) return ImportResult.invalid(REASON_BAD_JSON, 0);
    for (int k = topEnd; k < t.length(); k++) {
      if (!TrackerBackup.isJsonWs(t.charAt(k))) {
        return ImportResult.invalid(REASON_BAD_JSON, 0);
      }
    }
    int struct = TrackerBackup.strictObjectStructure(t);
    if (struct == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (struct != 0) return ImportResult.invalid(REASON_BAD_JSON, 0);

    int vApp = TrackerBackup.topLevelValueStart(t, "app");
    if (vApp == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (vApp == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, 0);
    if (vApp != TrackerBackup.FIELD_ABSENT) {
      if (t.charAt(vApp) != '"') return ImportResult.invalid(REASON_FIELD_TYPE, 0);
      if (!TrackerBackup.APP.equals(TrackerBackup.stringFieldAt(t, vApp))) {
        return ImportResult.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
      }
    }
    int vType = TrackerBackup.topLevelValueStart(t, "type");
    if (vType == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (vType == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, 0);
    if (vType == TrackerBackup.FIELD_ABSENT) {
      return ImportResult.invalid(REASON_NOT_SCORE_HISTORY, 0);
    }
    if (t.charAt(vType) != '"') return ImportResult.invalid(REASON_FIELD_TYPE, 0);
    if (!EXPORT_TYPE.equals(TrackerBackup.stringFieldAt(t, vType))) {
      return ImportResult.invalid(REASON_NOT_SCORE_HISTORY, 0);
    }
    String[] schemaOut = new String[1];
    String scan = TrackerBackup.scanVersionField(t, "schema", schemaOut);
    if (TrackerBackup.REASON_FIELD_TYPE.equals(scan)) {
      return ImportResult.invalid(REASON_FIELD_TYPE, 0);
    }
    if (TrackerBackup.REASON_TOO_DEEP.equals(scan)) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (!TrackerBackup.REASON_OK.equals(scan)) return ImportResult.invalid(REASON_BAD_JSON, 0);
    if (schemaOut[0] != null
        && TrackerBackup.parseSchemaVersion(schemaOut[0]) != EXPORT_VERSION) {
      return ImportResult.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
    }
    int vAt = TrackerBackup.topLevelValueStart(t, "exportedAt");
    if (vAt == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (vAt == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, 0);
    if (vAt != TrackerBackup.FIELD_ABSENT && t.charAt(vAt) != '"') {
      return ImportResult.invalid(REASON_FIELD_TYPE, 0);
    }
    int appsStart = TrackerBackup.topLevelValueStart(t, "apps");
    if (appsStart == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, 0);
    if (appsStart == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, 0);
    if (appsStart == TrackerBackup.FIELD_ABSENT) return ImportResult.invalid(REASON_NO_APPS, 0);
    if (t.charAt(appsStart) != '[') return ImportResult.invalid(REASON_FIELD_TYPE, 0);

    LinkedHashMap<String, List<Entry>> collected = new LinkedHashMap<>();
    int ignored = 0;
    int itemIndex = 0;
    boolean needValue = true;
    boolean closed = false;
    int i = appsStart + 1;
    int n = t.length();
    while (i < n) {
      char c = t.charAt(i);
      if (TrackerBackup.isJsonWs(c)) {
        i++;
        continue;
      }
      if (c == ']') {
        if (needValue && itemIndex > 0) return ImportResult.invalid(REASON_BAD_JSON, ignored);
        closed = true;
        break;
      }
      if (c == ',') {
        if (needValue) return ImportResult.invalid(REASON_BAD_JSON, ignored);
        i++;
        needValue = true;
        continue;
      }
      if (!needValue) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      int end = TrackerBackup.skipValue(t, i, TrackerBackup.MAX_JSON_DEPTH);
      if (end == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, ignored);
      if (end < 0) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      if (c != '{') {
        ignored++;
        itemIndex++;
        needValue = false;
        i = end;
        continue;
      }
      String obj = t.substring(i, end);
      int objStruct = TrackerBackup.strictObjectStructure(obj);
      if (objStruct == TrackerBackup.FIELD_TOO_DEEP) {
        return ImportResult.invalid(REASON_TOO_DEEP, ignored);
      }
      if (objStruct != 0) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      itemIndex++;
      needValue = false;
      i = end;
      int vp = TrackerBackup.topLevelValueStart(obj, "package");
      if (vp == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, ignored);
      if (vp == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      if (vp == TrackerBackup.FIELD_ABSENT || obj.charAt(vp) != '"') {
        ignored++;
        continue;
      }
      String pkg = TrackerBackup.stringFieldAt(obj, vp);
      if (TrackerBackup.hasControlChar(pkg) || !TrackerApps.isValidPackage(pkg)) {
        ignored++;
        continue;
      }
      int ve = TrackerBackup.topLevelValueStart(obj, "entries");
      if (ve == TrackerBackup.FIELD_TOO_DEEP) return ImportResult.invalid(REASON_TOO_DEEP, ignored);
      if (ve == TrackerBackup.FIELD_MALFORMED) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      if (ve == TrackerBackup.FIELD_ABSENT || obj.charAt(ve) != '[') {
        ignored++;
        continue;
      }
      List<Entry> got = parseEntryArray(obj, ve, pkg);
      if (got == null) return ImportResult.invalid(REASON_BAD_JSON, ignored);
      int validInRecord = 0;
      for (Entry en : got) {
        if (en == null) {
          ignored++;
        } else {
          validInRecord++;
          List<Entry> list = collected.get(pkg);
          if (list == null) {
            list = new ArrayList<>();
            collected.put(pkg, list);
          }
          if (!list.contains(en)) list.add(en);
        }
      }
      if (validInRecord == 0) ignored++;
    }
    if (!closed) return ImportResult.invalid(REASON_BAD_JSON, ignored);
    if (collected.isEmpty()) return ImportResult.invalid(REASON_NO_ENTRIES, ignored);

    // newest apps first (same order as encode), each app capped to its newest MAX_PER_APP entries
    List<String> pkgs = new ArrayList<>(collected.keySet());
    java.util.Collections.sort(
        pkgs,
        (a, b) -> {
          long la = latestAt(collected.get(a));
          long lb = latestAt(collected.get(b));
          return la == lb ? a.compareTo(b) : (la > lb ? -1 : 1);
        });
    LinkedHashMap<String, List<Entry>> out = new LinkedHashMap<>();
    int total = 0;
    for (String p : pkgs) {
      if (out.size() >= MAX_APPS) break;
      List<Entry> list = new ArrayList<>(collected.get(p));
      java.util.Collections.sort(list, (x, y) -> Long.compare(x.atMs, y.atMs));
      while (list.size() > MAX_PER_APP) list.remove(0);
      if (list.isEmpty()) continue;
      out.put(p, list);
      total += list.size();
    }
    if (out.isEmpty()) return ImportResult.invalid(REASON_NO_ENTRIES, ignored);
    return new ImportResult("", out, out.size(), total, ignored);
  }

  /**
   * v0.2.10: index just after the top-level object's closing brace, or -1 when it is never closed
   * or dips below depth 0. Braces inside strings and escaped characters are skipped.
   */
  private static int objectEnd(String t) {
    int depth = 0;
    boolean inString = false;
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (inString) {
        if (c == '\\') {
          i++;
          continue;
        }
        if (c == '"') inString = false;
        continue;
      }
      if (c == '"') {
        inString = true;
      } else if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) return i + 1;
        if (depth < 0) return -1;
      }
    }
    return -1;
  }

  /**
   * v0.2.9: parses the entries array at {@code open} inside one app object. Returns one slot per
   * element (null = invalid entry), or null when the array structure itself is malformed.
   */
  private static List<Entry> parseEntryArray(String obj, int open, String pkg) {
    List<Entry> out = new ArrayList<>();
    int j = open + 1;
    int n = obj.length();
    boolean needValue = true;
    int itemIndex = 0;
    boolean closed = false;
    while (j < n) {
      char c = obj.charAt(j);
      if (TrackerBackup.isJsonWs(c)) {
        j++;
        continue;
      }
      if (c == ']') {
        if (needValue && itemIndex > 0) return null;
        closed = true;
        break;
      }
      if (c == ',') {
        if (needValue) return null;
        j++;
        needValue = true;
        continue;
      }
      if (!needValue) return null;
      int end = TrackerBackup.skipValue(obj, j, TrackerBackup.MAX_JSON_DEPTH);
      if (end < 0) return null;
      itemIndex++;
      needValue = false;
      Entry en = c == '{' ? parseEntryObject(obj.substring(j, end), pkg) : null;
      out.add(en);
      j = end;
    }
    if (!closed) return null;
    return out;
  }

  /** One {@code {"score":62,"at":1798529000000}} entry object, or null when invalid. */
  private static Entry parseEntryObject(String eo, String pkg) {
    if (eo == null || eo.isEmpty() || eo.charAt(0) != '{') return null;
    if (TrackerBackup.strictObjectStructure(eo) != 0) return null;
    int vs = TrackerBackup.topLevelValueStart(eo, "score");
    int va = TrackerBackup.topLevelValueStart(eo, "at");
    if (vs < 0 || va < 0) return null;
    Long score = jsonInteger(eo, vs);
    Long at = jsonInteger(eo, va);
    if (score == null || at == null) return null;
    if (score < 0 || score > ProtectionScore.MAX_SCORE) return null;
    if (at < 0L || at > BackupStamp.MAX_AT_MS) return null;
    return new Entry(pkg, score.intValue(), at);
  }

  /** Strict JSON integer token starting at {@code v} (no fraction / exponent), or null. */
  private static Long jsonInteger(String t, int v) {
    int p = v;
    int n = t.length();
    while (p < n) {
      char ch = t.charAt(p);
      if (ch == ',' || ch == '}' || ch == ']' || TrackerBackup.isJsonWs(ch)) break;
      p++;
    }
    if (p <= v || !TrackerBackup.isJsonNumber(t, v, p)) return null;
    String tok = t.substring(v, p);
    if (tok.indexOf('.') >= 0 || tok.indexOf('e') >= 0 || tok.indexOf('E') >= 0) return null;
    if (tok.length() > 19) return null;
    try {
      return Long.parseLong(tok);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  /**
   * v0.2.9: outcome of {@link #merge(String, Map)}. {@link #encoded} is the re-encoded history
   * (already capped by {@link #encode}); {@link #added} new entries were kept and {@link
   * #duplicates} imported entries already existed; {@link #dropped} entries were left out by the
   * caps (per app / apps / 6,000 chars).
   */
  public static final class MergeResult {
    public final String encoded;
    public final int added;
    public final int duplicates;
    public final int apps;
    public final int entries;
    public final int dropped;
    /**
     * v0.2.10: imported new entries that actually survive the caps in {@link #encoded} — the
     * number the pre-merge confirmation shows as "새로". {@link #added} counts every new imported
     * entry before the caps, so an entry older than the stored 6 could be counted as added and
     * dropped at once (nothing would change but the old toast still said "새로 1개").
     */
    public final int keptNew;

    MergeResult(String encoded, int added, int duplicates, int apps, int entries, int dropped) {
      this(encoded, added, duplicates, apps, entries, dropped, 0);
    }

    MergeResult(
        String encoded,
        int added,
        int duplicates,
        int apps,
        int entries,
        int dropped,
        int keptNew) {
      this.encoded = encoded == null ? "" : encoded;
      this.added = added;
      this.duplicates = duplicates;
      this.apps = apps;
      this.entries = entries;
      this.dropped = dropped;
      this.keptNew = Math.max(0, keptNew);
    }
  }

  /**
   * v0.2.9: merges an imported history (from {@link #importJson(String)} or any validated map)
   * into the stored history. Existing entries are kept; an imported entry equal (package, score,
   * time) to one already present is counted as a duplicate and not added. Exact duplicates are
   * collapsed everywhere and the result goes through {@link #encode(Map)}, so the caps — 6
   * entries per app (newest), 60 apps (most recently recorded first) and 6,000 chars — always
   * hold. Idempotent: merging the same document twice adds nothing the second time.
   */
  public static MergeResult merge(String encoded, Map<String, List<Entry>> imported) {
    LinkedHashMap<String, List<Entry>> map = decode(encoded);
    int before = 0;
    for (Map.Entry<String, List<Entry>> e : map.entrySet()) {
      List<Entry> cleaned = dedupeSorted(e.getValue());
      e.setValue(cleaned);
      before += cleaned.size();
    }
    // v0.2.10: snapshot of the deduped history before importing, so keptNew can count only
    // entries that were not already stored and survived the caps.
    LinkedHashMap<String, List<Entry>> original = new LinkedHashMap<>();
    for (Map.Entry<String, List<Entry>> e : map.entrySet()) {
      original.put(e.getKey(), new ArrayList<>(e.getValue()));
    }
    int added = 0;
    int duplicates = 0;
    if (imported != null) {
      for (Map.Entry<String, List<Entry>> e : imported.entrySet()) {
        String pkg = e.getKey();
        List<Entry> list = e.getValue();
        if (pkg == null || list == null || !TrackerApps.isValidPackage(pkg)) continue;
        List<Entry> target = map.get(pkg);
        if (target == null) {
          target = new ArrayList<>();
          map.put(pkg, target);
        }
        for (Entry en : list) {
          if (en == null) continue;
          if (en.score < 0 || en.score > ProtectionScore.MAX_SCORE) continue;
          if (en.atMs < 0L || en.atMs > BackupStamp.MAX_AT_MS) continue;
          if (target.contains(en)) {
            duplicates++;
            continue;
          }
          target.add(en);
          added++;
        }
      }
    }
    String out = encode(map);
    LinkedHashMap<String, List<Entry>> after = decode(out);
    int finalEntries = 0;
    int keptNew = 0;
    for (Map.Entry<String, List<Entry>> e : after.entrySet()) {
      List<Entry> list = e.getValue();
      if (list == null) continue;
      finalEntries += list.size();
      List<Entry> old = original.get(e.getKey());
      for (Entry en : list) {
        if (old == null || !old.contains(en)) keptNew++;
      }
    }
    int finalApps = after.size();
    int dropped = Math.max(0, before + added - finalEntries);
    return new MergeResult(out, added, duplicates, finalApps, finalEntries, dropped, keptNew);
  }

  // ------------------------------------- v0.3.6 per-app merge preview · opt-out

  /**
   * v0.3.6: one app's row in the pre-merge preview — how many entries are stored now
   * ({@link #existing}), how many imported entries survive the caps as new ({@link #newKept}),
   * how many imported entries were already stored ({@link #duplicates}) and the resulting count
   * ({@link #total} = existing + newKept). {@link #tracked} says whether the app is in the
   * tracked list (false = shown with an opt-out check box).
   *
   * <p>v0.3.7 (v0.3.6 next candidate 2): the row also carries the score change the merge brings —
   * {@link #lastScore} (newest stored score, -1 when none) and {@link #mergedScore} (newest score
   * after the merge), summarised by {@link #scoreChangeLine()} as {@code 기존 62 → 새 87 (+25)}.
   */
  public static final class AppMergePreview {
    public final String pkg;
    public final int existing;
    public final int newKept;
    public final int duplicates;
    public final int total;
    public final boolean tracked;
    /** v0.3.7: newest stored score before the merge, or -1 when the app has no stored history. */
    public final int lastScore;
    /** v0.3.7: newest score after the merge (the union's latest entry), or -1 when none. */
    public final int mergedScore;

    AppMergePreview(
        String pkg, int existing, int newKept, int duplicates, int total, boolean tracked,
        int lastScore, int mergedScore) {
      this.pkg = pkg == null ? "" : pkg;
      this.existing = Math.max(0, existing);
      this.newKept = Math.max(0, newKept);
      this.duplicates = Math.max(0, duplicates);
      this.total = Math.max(0, total);
      this.tracked = tracked;
      this.lastScore = lastScore < 0 ? -1 : Math.min(ProtectionScore.MAX_SCORE, lastScore);
      this.mergedScore = mergedScore < 0 ? -1 : Math.min(ProtectionScore.MAX_SCORE, mergedScore);
    }

    /** Localized one-line preview: {@code 기존 2개 + 새 3개 → 5개}. */
    public String summaryLine() {
      return Lang.f("protect_history_import_app_row", existing, newKept, total);
    }

    /** True when this app would gain at least one entry. */
    public boolean hasNew() {
      return newKept > 0;
    }

    /** v0.3.7: true when the app already has a stored score to compare with. */
    public boolean hasLastScore() {
      return lastScore >= 0;
    }

    /** v0.3.7: mergedScore − lastScore (0 when either side is unknown). */
    public int delta() {
      if (lastScore < 0 || mergedScore < 0) return 0;
      return mergedScore - lastScore;
    }

    /** v0.3.7: signed change text — {@code +25}, {@code -3} or {@code 0}. */
    public String deltaText() {
      int d = delta();
      return d > 0 ? "+" + d : String.valueOf(d);
    }

    /**
     * v0.3.7: the score-change line added to this app's preview row — {@code 기존 62 → 새 87
     * (+25)} when a stored score exists, {@code 새 87 (첫 기록)} for an app with no stored history,
     * and "" when the row carries no score at all.
     */
    public String scoreChangeLine() {
      if (mergedScore < 0) return "";
      if (lastScore < 0) return Lang.f("protect_history_import_app_score_new", mergedScore);
      return Lang.f("protect_history_import_app_score", lastScore, mergedScore, deltaText());
    }
  }

  /**
   * v0.3.6: the imported history without the excluded packages — the same order, a null import
   * or null excluded set returns an equal copy. The input map is never modified.
   */
  public static LinkedHashMap<String, List<Entry>> excluding(
      Map<String, List<Entry>> imported, Set<String> excluded) {
    LinkedHashMap<String, List<Entry>> out = new LinkedHashMap<>();
    if (imported == null) return out;
    for (Map.Entry<String, List<Entry>> e : imported.entrySet()) {
      String pkg = e.getKey();
      if (pkg == null || e.getValue() == null) continue;
      if (excluded != null && excluded.contains(pkg)) continue;
      out.put(pkg, e.getValue());
    }
    return out;
  }

  /**
   * v0.3.6: merges only the imported apps that are not in {@code excluded} (same rules and caps
   * as {@link #merge(String, Map)}). The dialog's opt-out check boxes pass the unchecked
   * packages here so an untracked app the user unticked is never written.
   */
  public static MergeResult mergeExcluding(
      String encoded, Map<String, List<Entry>> imported, Set<String> excluded) {
    return merge(encoded, excluding(imported, excluded));
  }

  /**
   * v0.3.6: per-app preview for the import confirmation dialog, in the imported history's order
   * (newest app first). For each app that is not excluded (and is a valid package): existing =
   * stored entries now, newKept = imported entries that survive the 6-per-app cap as new,
   * duplicates = imported entries already stored, total = existing + newKept. Null lists,
   * excluded packages and invalid packages are skipped; never mutates the stored history.
   */
  public static List<AppMergePreview> previewMerge(
      String encoded,
      Map<String, List<Entry>> imported,
      Set<String> excluded,
      Set<String> tracked) {
    List<AppMergePreview> out = new ArrayList<>();
    if (imported == null) return out;
    LinkedHashMap<String, List<Entry>> stored = decode(encoded);
    for (Map.Entry<String, List<Entry>> e : stored.entrySet()) {
      e.setValue(dedupeSorted(e.getValue()));
    }
    for (Map.Entry<String, List<Entry>> e : imported.entrySet()) {
      String pkg = e.getKey();
      List<Entry> imp = e.getValue();
      if (pkg == null || imp == null || !TrackerApps.isValidPackage(pkg)) continue;
      if (excluded != null && excluded.contains(pkg)) continue;
      List<Entry> old = stored.get(pkg);
      int existing = old == null ? 0 : old.size();
      // Union the stored entries and the valid imported entries, then apply the same cap as
      // merge/encode so the row's total is what the stored history will actually hold.
      List<Entry> union = new ArrayList<>();
      if (old != null) union.addAll(old);
      int duplicates = 0;
      for (Entry en : dedupeSorted(imp)) {
        if (union.contains(en)) {
          duplicates++;
        } else {
          union.add(en);
        }
      }
      java.util.Collections.sort(union, (x, y) -> Long.compare(x.atMs, y.atMs));
      while (union.size() > MAX_PER_APP) union.remove(0);
      int newKept = 0;
      for (Entry en : union) {
        if (old == null || !old.contains(en)) newKept++;
      }
      boolean inTracked = tracked != null && tracked.contains(pkg);
      // v0.3.7: score change — newest stored score before the merge and the newest score of the
      // capped union (both lists are sorted oldest → newest; -1 when the side has no entries).
      int lastScore = old == null || old.isEmpty() ? -1 : old.get(old.size() - 1).score;
      int mergedScore = union.isEmpty() ? -1 : union.get(union.size() - 1).score;
      out.add(
          new AppMergePreview(
              pkg, existing, newKept, duplicates, union.size(), inTracked, lastScore, mergedScore));
    }
    return out;
  }

  /** Exact-duplicate-free, time-ordered copy with the newest {@link #MAX_PER_APP} entries kept. */
  private static List<Entry> dedupeSorted(List<Entry> raw) {
    List<Entry> sorted = new ArrayList<>();
    if (raw != null) {
      for (Entry en : raw) {
        if (en == null) continue;
        if (en.score < 0 || en.score > ProtectionScore.MAX_SCORE) continue;
        if (en.atMs < 0L || en.atMs > BackupStamp.MAX_AT_MS) continue;
        sorted.add(en);
      }
    }
    java.util.Collections.sort(sorted, (x, y) -> Long.compare(x.atMs, y.atMs));
    List<Entry> out = new ArrayList<>();
    for (Entry en : sorted) {
      if (!out.contains(en)) out.add(en);
    }
    while (out.size() > MAX_PER_APP) out.remove(0);
    return out;
  }
}
