// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java model of the tracked-app list for the ColorOS notification guard.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The apps the user wants to keep alive on a China ColorOS ROM. The list is stored as one
 * newline-separated string in {@code SharedPreferences("ui")} under {@link #KEY}; every rule
 * (package validation, de-duplication, order-preserving add/remove, first-run suggestions) lives
 * here in pure Java so the desktop JVM tests cover the same code the screen runs.
 */
public final class TrackerApps {
  private TrackerApps() {}

  public static final String PREFS = "ui";
  public static final String KEY = "tracked_apps";
  public static final String SEPARATOR = "\n";

  /**
   * Smart default suggestions (only the ones actually installed are seeded on first run):
   * KakaoTalk, Baemin ({@code com.sampleapp}), Gmail, PadCTS, NextStop, PadLink and the iDroid
   * panel package.
   */
  public static final String[] SUGGESTIONS = {
    "com.kakao.talk",
    "com.sampleapp",
    "com.google.android.gm",
    "dev.warage.padcts",
    "dev.warage.nextstop",
    "dev.warage.padlink",
    "dev.idroid.panel"
  };

  public static List<String> suggestions() {
    return Collections.unmodifiableList(java.util.Arrays.asList(SUGGESTIONS));
  }

  /** v0.1.3: longest package name accepted — the Android package-name limit (255 characters). */
  public static final int MAX_PACKAGE_CHARS = 255;

  /** Android package name: at least two dot-separated segments, letters/digits/underscore. */
  public static boolean isValidPackage(String pkg) {
    if (pkg == null) return false;
    String s = pkg.trim();
    if (s.isEmpty() || s.length() > MAX_PACKAGE_CHARS || !s.equals(pkg)) return false;
    if (s.startsWith(".") || s.endsWith(".") || s.contains("..")) return false;
    String[] parts = s.split("\\.");
    if (parts.length < 2) return false;
    for (String p : parts) {
      if (p.isEmpty()) return false;
      char first = p.charAt(0);
      if (!((first >= 'A' && first <= 'Z') || (first >= 'a' && first <= 'z') || first == '_')) {
        return false;
      }
      for (int i = 1; i < p.length(); i++) {
        char ch = p.charAt(i);
        boolean ok =
            (ch >= 'A' && ch <= 'Z')
                || (ch >= 'a' && ch <= 'z')
                || (ch >= '0' && ch <= '9')
                || ch == '_';
        if (!ok) return false;
      }
    }
    return true;
  }

  /**
   * Parses the stored newline list: trims, drops invalid/blank entries and removes duplicates.
   * v0.0.7: LF, CRLF and a lone CR all count as line breaks.
   */
  public static List<String> parse(String raw) {
    List<String> out = new ArrayList<>();
    if (raw == null || raw.isEmpty()) return out;
    Set<String> seen = new LinkedHashSet<>();
    for (String line : raw.split("\\r\\n|\\r|\\n")) {
      String pkg = line.trim();
      if (!isValidPackage(pkg)) continue;
      if (seen.add(pkg)) out.add(pkg);
    }
    return out;
  }

  /** Serializes in order: valid, de-duplicated, newline-joined (no trailing newline). */
  public static String serialize(List<String> pkgs) {
    if (pkgs == null || pkgs.isEmpty()) return "";
    Set<String> seen = new LinkedHashSet<>();
    for (String p : pkgs) {
      if (isValidPackage(p)) seen.add(p);
    }
    return join(new ArrayList<>(seen));
  }

  private static String join(List<String> pkgs) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < pkgs.size(); i++) {
      if (i > 0) sb.append(SEPARATOR);
      sb.append(pkgs.get(i));
    }
    return sb.toString();
  }

  public static boolean contains(List<String> list, String pkg) {
    return list != null && pkg != null && list.contains(pkg);
  }

  /** Returns a new list with {@code pkg} appended (no-op for invalid or already present). */
  public static List<String> add(List<String> list, String pkg) {
    List<String> out = list == null ? new ArrayList<>() : new ArrayList<>(list);
    if (!isValidPackage(pkg) || out.contains(pkg)) return out;
    out.add(pkg);
    return out;
  }

  /** Returns a new list without {@code pkg}. */
  public static List<String> remove(List<String> list, String pkg) {
    List<String> out = list == null ? new ArrayList<>() : new ArrayList<>(list);
    if (pkg != null) out.remove(pkg);
    return out;
  }

  /** Suggestions that are actually installed, in suggestion order. */
  public static List<String> defaultsFor(Collection<String> installedPackages) {
    List<String> out = new ArrayList<>();
    if (installedPackages == null) return out;
    for (String s : SUGGESTIONS) {
      if (installedPackages.contains(s)) out.add(s);
    }
    return out;
  }

  /** Adds every installed suggestion that is not tracked yet (order: existing, then suggestions). */
  public static List<String> mergeDefaults(List<String> current, Collection<String> installed) {
    List<String> out = current == null ? new ArrayList<>() : new ArrayList<>(current);
    for (String s : defaultsFor(installed)) {
      if (!out.contains(s)) out.add(s);
    }
    return out;
  }

  /** True when {@code pkg} is one of the built-in suggestions. */
  public static boolean isSuggestion(String pkg) {
    if (pkg == null) return false;
    for (String s : SUGGESTIONS) {
      if (s.equals(pkg)) return true;
    }
    return false;
  }

  // ------------------------------------- notification check rules (v0.0.4)

  /** Notification states — the same numeric contract as {@code AppStatus} and {@code Diagnostic}. */
  public static final int NOTIF_UNKNOWN = -1;
  public static final int NOTIF_BLOCKED = 0;
  public static final int NOTIF_ALLOWED = 1;

  /**
   * v0.0.4: an app passes every readable notification check when battery optimization is off for
   * it AND its notification op is allowed. Auto-start (ColorOS-internal) is never included
   * because Android does not expose it.
   */
  public static boolean allChecksPassed(boolean batteryExempt, int notifState) {
    return batteryExempt && notifState == NOTIF_ALLOWED;
  }

  /**
   * v0.0.4: "needs attention" is the exact negation of {@link #allChecksPassed}: battery
   * optimization still on, notifications blocked, or notifications unreadable (확인 필요). The
   * summary pill, the 점검 필요만 filter, the per-app 완료 badge and the diagnostic tally all use
   * this one rule, so they can never disagree — previously an app whose notification state could
   * not be read showed a warning chip yet counted as "all set".
   */
  public static boolean needsAttention(boolean batteryExempt, int notifState) {
    return !allChecksPassed(batteryExempt, notifState);
  }

  /**
   * v0.0.4: display list for the tracked-app filter. {@code onlyAttention == false} returns the
   * ordered list unchanged (전체); true keeps only entries in {@code needsAttention} (점검 필요만),
   * in the same order.
   */
  public static List<String> filterAttention(
      List<String> ordered, Collection<String> needsAttention, boolean onlyAttention) {
    List<String> out = new ArrayList<>();
    if (ordered == null) return out;
    Set<String> attention = new HashSet<>();
    if (needsAttention != null) attention.addAll(needsAttention);
    for (String p : ordered) {
      if (p == null) continue;
      if (!onlyAttention || attention.contains(p)) out.add(p);
    }
    return out;
  }

  /**
   * v0.0.7: case-insensitive substring match of a search query against a package name or its
   * display label. A null/blank query matches everything (the list is not filtered).
   */
  public static boolean matchesQuery(String pkg, String label, String query) {
    // v0.2.0 audit: the same folded query rule as filterQuery / summarize (searchQuery), so a
    // direct call with "kakao\u3000" matches what the list shows instead of nothing.
    String q = searchQuery(query).toLowerCase(Locale.ROOT);
    if (q.isEmpty()) return true;
    if (pkg != null && pkg.toLowerCase(Locale.ROOT).contains(q)) return true;
    return label != null && label.toLowerCase(Locale.ROOT).contains(q);
  }

  /**
   * v0.0.7: quick-search filter for the tracked list. Keeps entries (in order, null skipped)
   * whose package name or label contains {@code query}, case-insensitively. A null/blank query
   * returns {@code ordered} unchanged. {@code labels} may be null or partial — then only the
   * package name is searched.
   */
  public static List<String> filterQuery(
      List<String> ordered, Map<String, String> labels, String query) {
    List<String> out = new ArrayList<>();
    if (ordered == null) return out;
    // v0.1.19 audit: the same blank rule as the 0-row sentence (quoteQuery) — a query made only
    // of Unicode whitespace (U+3000, U+2028, U+0085 …) is blank, not a search that matched none.
    String q = searchQuery(query);
    for (String p : ordered) {
      if (p == null) continue;
      if (q.isEmpty() || matchesQuery(p, labels == null ? null : labels.get(p), q)) {
        out.add(p);
      }
    }
    return out;
  }

  /**
   * v0.0.8: "이름순" display order — a copy of {@code pkgs} (null entries skipped) sorted by the
   * app's display label from {@code labels} (the package name when the label is missing/blank),
   * case-insensitively, with the label's exact case and then the package name as tie-breakers.
   * Stable and deterministic (pure Java, no locale collator) so the desktop tests always agree
   * with the screen. The saved list order is never changed — this is only how rows are drawn.
   */
  public static List<String> nameOrder(List<String> pkgs, Map<String, String> labels) {
    List<String> out = new ArrayList<>();
    if (pkgs == null) return out;
    for (String p : pkgs) {
      if (p != null) out.add(p);
    }
    java.util.Collections.sort(
        out,
        (a, b) -> {
          String la = sortLabel(a, labels);
          String lb = sortLabel(b, labels);
          int c = String.CASE_INSENSITIVE_ORDER.compare(la, lb);
          if (c != 0) return c;
          c = la.compareTo(lb);
          if (c != 0) return c;
          return a.compareTo(b);
        });
    return out;
  }

  private static String sortLabel(String pkg, Map<String, String> labels) {
    String l = labels == null ? null : labels.get(pkg);
    if (l == null) return pkg;
    String t = l.trim();
    return t.isEmpty() ? pkg : t;
  }

  /**
   * v0.0.8: the tracked-list sort toggle — 점검 필요 우선 ({@code byName == false}, the v0.0.2
   * attention-first display order) or 이름순 ({@code byName == true}, {@link #nameOrder}). The saved
   * list order is untouched either way; only the drawn rows are ordered.
   */
  public static List<String> sortedForDisplay(
      List<String> pkgs, Collection<String> needsAttention, Map<String, String> labels, boolean byName) {
    List<String> ordered = attentionFirst(pkgs, needsAttention);
    return byName ? nameOrder(ordered, labels) : ordered;
  }

  /**
   * v0.0.2 display order: apps that need attention (battery optimized or notifications blocked)
   * first, then the rest. Stable inside each group — the saved order is the original one, this is
   * only how the list is drawn — and never drops, reorders or duplicates an entry (v0.0.3: a
   * duplicate entry is kept as often as it appears; only null entries are skipped). Rows carry
   * the package name itself, so removing a row after this sort always removes that exact app.
   */
  public static List<String> attentionFirst(List<String> pkgs, Collection<String> needsAttention) {
    List<String> out = new ArrayList<>();
    if (pkgs == null) return out;
    Set<String> attention = new HashSet<>();
    if (needsAttention != null) attention.addAll(needsAttention);
    for (String p : pkgs) {
      if (p != null && attention.contains(p)) out.add(p);
    }
    for (String p : pkgs) {
      if (p != null && !attention.contains(p)) out.add(p);
    }
    return out;
  }

  // ------------------------------------- v0.1.17 filter + search zero-result summary

  /**
   * v0.1.17: one snapshot of the tracked-list filter + search state, so the 0-row screen can
   * say WHY nothing is shown and offer a one-tap reset. Every number comes from the same
   * ordered list the list card draws from:
   *
   * <ul>
   *   <li>{@link #total} — valid tracked entries before any filter;
   *   <li>{@link #attention} — entries in the attention set (installed apps that need a check);
   *   <li>{@link #afterFilter} — entries left after the 전체 / 점검 필요만 filter;
   *   <li>{@link #rows} — entries left after the search query (empty in the zero block).
   * </ul>
   */
  public static final class FilterSummary {
    /** Rows that match the filter and the query, in display order. */
    public final List<String> rows;
    public final int total;
    public final int attention;
    public final int afterFilter;
    public final boolean filterOn;
    /** v0.2.6: the "75점 미만만" filter was on for this summary. */
    public final boolean lowScoreOn;
    /** v0.2.6: the 점검 필요만 filter was on for this summary. */
    public final boolean attentionOn;
    public final boolean queryOn;
    /** Trimmed search text ("" when the query is blank). */
    public final String query;

    FilterSummary(
        List<String> rows,
        int total,
        int attention,
        int afterFilter,
        boolean filterOn,
        boolean lowScoreOn,
        boolean attentionOn,
        boolean queryOn,
        String query) {
      this.rows = Collections.unmodifiableList(rows);
      this.total = total;
      this.attention = attention;
      this.afterFilter = afterFilter;
      this.filterOn = filterOn;
      this.lowScoreOn = lowScoreOn;
      this.attentionOn = attentionOn;
      this.queryOn = queryOn;
      this.query = query;
    }

    public int matched() {
      return rows.size();
    }

    /** True when the filter and/or the search leaves no row to draw. */
    public boolean zero() {
      return rows.isEmpty();
    }

    /** Entries the 점검 필요만 filter hides (0 when the filter is off). */
    public int hiddenByFilter() {
      return Math.max(0, total - afterFilter);
    }

    /** Entries left after the filter that the search text hides. */
    public int hiddenByQuery() {
      return Math.max(0, afterFilter - rows.size());
    }

    /** The filter alone emptied the list. */
    public boolean filterCause() {
      return zero() && filterOn && afterFilter == 0;
    }

    /** The search text emptied the list (with or without the filter). */
    public boolean queryCause() {
      return zero() && queryOn;
    }

    /** True when a one-tap reset has something to clear. */
    public boolean resetAvailable() {
      return filterOn || queryOn;
    }
  }

  /**
   * v0.1.17: runs the same filter (전체 / 점검 필요만) and query the list card uses and returns
   * the per-cause numbers — never filters differently from {@link #filterAttention} / {@link #filterQuery}.
   */
  public static FilterSummary summarize(
      List<String> ordered,
      Collection<String> needsAttention,
      boolean onlyAttention,
      Map<String, String> labels,
      String query) {
    return summarize(ordered, needsAttention, onlyAttention, false, null, labels, query);
  }

  /**
   * v0.2.6: same summary with the optional "75점 미만만" filter ({@code onlyLowScore} + per-app
   * score map). Both filters are ANDed; the 0-row block's numbers and reset stay consistent with
   * what the list card actually drew.
   */
  public static FilterSummary summarize(
      List<String> ordered,
      Collection<String> needsAttention,
      boolean onlyAttention,
      boolean onlyLowScore,
      Map<String, Integer> scores,
      Map<String, String> labels,
      String query) {
    List<String> all = new ArrayList<>();
    if (ordered != null) {
      for (String p : ordered) {
        if (p != null) all.add(p);
      }
    }
    Set<String> attention = new HashSet<>();
    if (needsAttention != null) attention.addAll(needsAttention);
    int attentionCount = 0;
    for (String p : all) {
      if (attention.contains(p)) attentionCount++;
    }
    List<String> filtered = filterAttention(all, attention, onlyAttention);
    if (onlyLowScore) filtered = ProtectionScore.filterLowScore(filtered, scores, true);
    List<String> matched = filterQuery(filtered, labels, query);
    String q = searchQuery(query);
    return new FilterSummary(
        matched,
        all.size(),
        attentionCount,
        filtered.size(),
        onlyAttention || onlyLowScore,
        onlyLowScore,
        onlyAttention,
        !q.isEmpty(),
        q);
  }

  /** v0.1.17: longest search text quoted in the 0-row cause sentence (cut with an ellipsis). */
  public static final int ZERO_QUERY_CHARS = 24;

  /**
   * v0.1.17: the per-cause count summary of the 0-row block —
   * {@code 전체 N개 · 점검 필요 M개 · 검색 일치 K개} (total / attention / search matches), so the
   * numbers behind the filter cause and the search cause are both on screen.
   */
  public static String zeroCountsText(FilterSummary s) {
    if (s == null) return "";
    return Lang.f("notify_zero_counts", s.total, s.attention, s.matched());
  }

  /**
   * v0.1.18 audit: folds the search text to one line before it is quoted in the 0-row cause
   * sentence. A pasted newline / tab / U+2028 (or a lone surrogate) used to survive the trim and
   * the cut, so the big caption broke into several lines and a query could forge a second line.
   * Whitespace and control characters collapse to one space, then the text is cut with an
   * ellipsis at {@link #ZERO_QUERY_CHARS}.
   */
  static String searchQuery(String query) {
    if (query == null) return "";
    String q = query.trim();
    if (q.isEmpty()) return "";
    // v0.1.19 audit: a query made only of Unicode whitespace / control characters (U+3000,
    // U+2028, U+0085, a piped NUL) folds away in quoteQuery() and used to quote an empty search
    // ("검색어 ‘’와 일치하는 앱이 없어요") and hide every row. It counts as blank now, the same
    // blank rule String.trim() applies to ASCII whitespace. A lone surrogate still counts as a
    // real (non-matching) search text, and zeroCauseText falls back instead of quoting "".
    //
    // v0.2.0 audit: a MIXED query kept its fold characters ("kakao\u3000" pasted with a
    // full-width space stayed "kakao\u3000"), so filterQuery matched no row while the 0-row
    // sentence quoted 'kakao' — a word that does match. The whole query is now folded exactly
    // like quoteQuery folds it for the sentence (runs of whitespace / control characters become
    // one space, both ends trimmed), so the match and the quoted cause always use the same text.
    // A lone surrogate is not a fold character and stays (a real, non-matching search).
    StringBuilder sb = new StringBuilder(q.length());
    boolean pendingSpace = false;
    for (int i = 0; i < q.length(); i++) {
      char c = q.charAt(i);
      if (isQueryFoldChar(c)) {
        if (sb.length() > 0) pendingSpace = true;
        continue;
      }
      if (pendingSpace) {
        sb.append(' ');
        pendingSpace = false;
      }
      sb.append(c);
    }
    return sb.toString();
  }

  /** v0.1.19: characters quoteQuery() folds to a space (or drops) — controls and Unicode breaks. */
  private static boolean isQueryFoldChar(char c) {
    return c < 0x20 || c == 0x7F || c == '\u0085' || c == '\u2028' || c == '\u2029'
        || Character.isWhitespace(c);
  }

  static String quoteQuery(String query) {
    if (query == null) return "";
    String q = AppUpdater.stripLoneSurrogates(query);
    StringBuilder sb = new StringBuilder();
    boolean pendingSpace = false;
    for (int i = 0; i < q.length(); i++) {
      char c = q.charAt(i);
      if (isQueryFoldChar(c)) {
        if (sb.length() > 0) pendingSpace = true;
        continue;
      }
      if (pendingSpace) {
        sb.append(' ');
        pendingSpace = false;
      }
      sb.append(c);
    }
    return AppUpdater.cutWithEllipsis(sb.toString().trim(), ZERO_QUERY_CHARS);
  }

  /**
   * v0.1.17: one cause sentence for the 0-row block: the 점검 필요만 filter when it hid every
   * entry, the (cut) search text when the query matched nothing, or a plain fallback. A blank
   * string when the list is not empty.
   */
  public static String zeroCauseText(FilterSummary s) {
    if (s == null || !s.zero()) return "";
    if (s.filterCause()) {
      if (s.lowScoreOn && !s.attentionOn) return Lang.f("notify_zero_low_cause", s.total);
      return Lang.f("notify_zero_filter_cause", s.total);
    }
    if (s.queryCause()) {
      String q = quoteQuery(s.query);
      if (q.isEmpty()) return Lang.t("notify_zero_cause_other");
      if (s.filterOn) return Lang.f("notify_zero_query_cause_filtered", s.afterFilter, q);
      return Lang.f("notify_zero_query_cause", q);
    }
    return Lang.t("notify_zero_cause_other");
  }

  /**
   * v0.1.4: at-a-glance tally of why the installed tracked apps need attention. The Notify tab
   * feeds it the per-render snapshot it already read (one battery + notification check per app,
   * no extra binder call) and shows the counters as one caption under the summary pill, so the
   * number of apps still needing a battery-optimization exemption (and how many have alerts
   * blocked or unreadable) is visible without scrolling down to the whitelist block. The
   * counters follow the one shared rule {@link #needsAttention(boolean, int)}: every installed
   * app counted in {@link #attention} is counted by at least one cause, and an app can appear
   * in more than one cause column on purpose (battery limited AND alerts blocked).
   */
  public static final class AttentionBreakdown {
    /** Installed tracked apps looked at. */
    public int installed;
    /** Installed apps failing at least one readable check ({@link #needsAttention}). */
    public int attention;
    /** Installed apps whose battery optimization is still on (exemption needed). */
    public int batteryLimited;
    /** Installed apps whose notifications are blocked. */
    public int notifBlocked;
    /** Installed apps whose notification state could not be read (확인 필요). */
    public int notifUnknown;

    /** Adds one installed tracked app's live checks (uninstalled apps are never added). */
    public void add(boolean batteryExempt, int notifState) {
      installed++;
      if (!batteryExempt) batteryLimited++;
      if (notifState == NOTIF_BLOCKED) notifBlocked++;
      else if (notifState == NOTIF_UNKNOWN) notifUnknown++;
      if (needsAttention(batteryExempt, notifState)) attention++;
    }
  }

  // ------------------------------------- v0.2.9 reserved-tracking install detection (render compare)

  /**
   * v0.2.9: tracked packages that are not installed right now (reserved tracking) — valid,
   * de-duplicated, in tracked order. No receiver or background check: the Notify card compares
   * this snapshot with the one saved at the previous render.
   */
  public static List<String> missingTracked(
      List<String> tracked, Collection<String> installedPackages) {
    List<String> out = new ArrayList<>();
    if (tracked == null) return out;
    Set<String> seen = new LinkedHashSet<>();
    for (String p : tracked) {
      if (!isValidPackage(p) || !seen.add(p)) continue;
      if (installedPackages == null || !installedPackages.contains(p)) out.add(p);
    }
    return out;
  }

  /**
   * v0.2.9: reserved apps that were missing at the previous render and are no longer missing (just
   * installed). Order follows {@code previousMissing}; invalid/duplicate entries are ignored.
   */
  public static List<String> newlyInstalledReserved(
      List<String> previousMissing, List<String> currentMissing) {
    List<String> out = new ArrayList<>();
    if (previousMissing == null) return out;
    Set<String> still = new HashSet<>();
    if (currentMissing != null) {
      for (String p : currentMissing) {
        if (p != null) still.add(p);
      }
    }
    Set<String> seen = new LinkedHashSet<>();
    for (String p : previousMissing) {
      if (!isValidPackage(p) || !seen.add(p)) continue;
      if (!still.contains(p)) out.add(p);
    }
    return out;
  }
}
