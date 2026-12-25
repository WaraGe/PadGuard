// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java JSON backup / restore of the tracked-app list (v0.0.4). No Android imports
// so copy/paste round-trips, format tolerance and validation are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Backup and restore for the notification guard's tracked-app list, as a tiny JSON document the
 * user copies to the clipboard and pastes back after a reset or on another device:
 *
 * <pre>{"app":"PadGuard","type":"tracked_apps","version":1,"packages":["com.kakao.talk", ...]}</pre>
 *
 * <p>Restore is deliberately tolerant: the export above, a plain JSON array of package names, a
 * newline/comma/semicolon separated list, and even {@code pm list packages} lines
 * ({@code package:com.kakao.talk}) all import. Every entry is validated with
 * {@link TrackerApps#isValidPackage(String)}; invalid or duplicate entries are skipped and counted
 * so the screen can be honest about what it will restore.
 */
public final class TrackerBackup {
  private TrackerBackup() {}

  public static final String APP = "PadGuard";
  public static final String TYPE = "tracked_apps";
  public static final int VERSION = 1;
  /** Key that starts the package array in {@link #exportJson(List)}. */
  public static final String PACKAGES_KEY = "\"packages\"";

  /** Outcome of {@link #parse(String)}. */
  public static final class Result {
    /** True when the text had a recognisable backup shape (JSON object/array or a package list). */
    public final boolean valid;
    /** Valid, de-duplicated package names in the order they appeared. */
    public final List<String> packages;
    /** Entries that looked like entries but failed package validation (or non-string JSON items). */
    public final int ignored;

    Result(boolean valid, List<String> packages, int ignored) {
      this.valid = valid;
      this.packages = packages;
      this.ignored = ignored;
    }

    static Result invalid(int ignored) {
      return new Result(false, new ArrayList<String>(), ignored);
    }
  }

  /**
   * Serializes the tracked list as one compact JSON line. Only valid package names are written
   * (validated and de-duplicated in order); an empty list exports as {@code "packages":[]}.
   */
  public static String exportJson(List<String> packages) {
    StringBuilder sb = new StringBuilder();
    sb.append("{\"app\":\"")
        .append(APP)
        .append("\",\"type\":\"")
        .append(TYPE)
        .append("\",\"version\":")
        .append(VERSION)
        .append(',')
        .append(PACKAGES_KEY)
        .append(":[");
    if (packages != null) {
      Set<String> seen = new LinkedHashSet<>();
      for (String p : packages) {
        if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
        if (sb.charAt(sb.length() - 1) != '[') sb.append(',');
        sb.append('"').append(p).append('"');
      }
    }
    sb.append("]}");
    return sb.toString();
  }

  /**
   * Parses pasted backup text. JSON objects ({@code packages} array), JSON string arrays and plain
   * package lists (newline / comma / semicolon / blank separated, optionally with the
   * {@code package:} prefix of {@code pm list packages}) are accepted. Duplicates are removed in
   * order; entries that fail package validation are skipped and counted in
   * {@link Result#ignored}. Text with no recognisable list is {@code valid == false}.
   */
  public static Result parse(String text) {
    if (text == null) return Result.invalid(0);
    String t = text.trim();
    if (t.isEmpty()) return Result.invalid(0);
    if (t.startsWith("{") || t.startsWith("[")) return parseJson(t);
    return parsePlain(t);
  }

  /** Current list followed by every restored package that is not already tracked. */
  public static List<String> merge(List<String> current, List<String> restored) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    if (current != null) {
      for (String p : current) {
        if (p != null && seen.add(p)) out.add(p);
      }
    }
    if (restored != null) {
      for (String p : restored) {
        if (TrackerApps.isValidPackage(p) && seen.add(p)) out.add(p);
      }
    }
    return out;
  }

  // ---------------------------------------------------------------- JSON

  private static Result parseJson(String t) {
    int open;
    if (t.charAt(0) == '[') {
      open = 0;
    } else {
      int key = t.indexOf(PACKAGES_KEY);
      if (key < 0) return Result.invalid(0);
      int colon = t.indexOf(':', key + PACKAGES_KEY.length());
      if (colon < 0) return Result.invalid(0);
      int i = colon + 1;
      while (i < t.length() && Character.isWhitespace(t.charAt(i))) i++;
      if (i >= t.length() || t.charAt(i) != '[') return Result.invalid(0);
      open = i;
    }
    List<String> raw = new ArrayList<>();
    int ignored = 0;
    boolean closed = false;
    int i = open + 1;
    while (i < t.length()) {
      char c = t.charAt(i);
      if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
        i++;
        continue;
      }
      if (c == ']') {
        closed = true;
        break;
      }
      if (c == ',') {
        i++;
        continue;
      }
      if (c == '"') {
        int end = stringEnd(t, i);
        if (end < 0) return Result.invalid(ignored);
        raw.add(unescape(t.substring(i + 1, end)));
        i = end + 1;
        continue;
      }
      // A non-string element (number, object, array, true/false/null): skip it to the next
      // separator at this level and count it as ignored.
      int depth = 0;
      int start = i;
      while (i < t.length()) {
        char ch = t.charAt(i);
        if (ch == '[' || ch == '{') {
          depth++;
        } else if (ch == ']' || ch == '}') {
          if (depth == 0) break;
          depth--;
        } else if (ch == ',' && depth == 0) {
          break;
        } else if (ch == '"') {
          int end = stringEnd(t, i);
          if (end < 0) return Result.invalid(ignored);
          i = end;
        }
        i++;
      }
      if (i == start) return Result.invalid(ignored); // stuck on an unexpected '}' etc.
      ignored++;
    }
    if (!closed) return Result.invalid(ignored);
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String s : raw) {
      String p = s == null ? "" : s.trim();
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) out.add(p);
    }
    return new Result(true, out, ignored);
  }

  /** Index of the closing quote of the JSON string starting at {@code quote}, or -1. */
  private static int stringEnd(String t, int quote) {
    int i = quote + 1;
    while (i < t.length()) {
      char c = t.charAt(i);
      if (c == '\\') {
        i += 2;
        continue;
      }
      if (c == '"') return i;
      if (c == '\n') return -1;
      i++;
    }
    return -1;
  }

  private static String unescape(String s) {
    if (s.indexOf('\\') < 0) return s;
    StringBuilder sb = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '\\' && i + 1 < s.length()) {
        char e = s.charAt(++i);
        switch (e) {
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
            if (i + 4 < s.length()) {
              try {
                sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                i += 4;
              } catch (NumberFormatException ex) {
                sb.append(e);
              }
            }
            break;
          default:
            sb.append(e);
        }
      } else {
        sb.append(c);
      }
    }
    return sb.toString();
  }

  // ---------------------------------------------------------------- plain text

  private static Result parsePlain(String t) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    int ignored = 0;
    for (String token : t.split("[,\\s;]+")) {
      String p = token == null ? "" : token.trim();
      if (p.isEmpty()) continue;
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) out.add(p);
    }
    if (out.isEmpty()) return Result.invalid(ignored);
    return new Result(true, out, ignored);
  }
}
