// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.7 light per-app protection score history (date + score per change).
// Pure Java (no Android imports) so the trend rules and the cap are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    String text = encoded.length() > MAX_ENCODED_CHARS ? encoded.substring(0, MAX_ENCODED_CHARS) : encoded;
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
    if (scores != null) {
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
          append = last.score != sc || lastDay != dayNumber;
        }
        if (append) list.add(new Entry(pkg, sc, nowMs));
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
}
