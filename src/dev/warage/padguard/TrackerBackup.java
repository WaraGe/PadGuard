// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java JSON backup / restore of the tracked-app list (v0.0.4, extended v0.0.5).
// No Android imports so copy/paste round-trips, format tolerance, schema metadata and validation
// are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/**
 * Backup and restore for the notification guard's tracked-app list, as a tiny JSON document the
 * user copies to the clipboard and pastes back after a reset or on another device:
 *
 * <pre>{"app":"PadGuard","type":"tracked_apps","schema":2,"exportedAt":"2026-12-26T04:30:00+09:00","packages":["com.kakao.talk", ...]}</pre>
 *
 * <p>v0.0.5: the document carries {@code schema} (format version 2) and {@code exportedAt} (local
 * ISO-8601 time) meta fields, a UTF-8 BOM in front of a pasted file is accepted, oversized pastes
 * are rejected before parsing, and a rejected input reports a concrete reason code
 * ({@link Result#reason}) so the screen can say what is wrong instead of one generic message.
 * Backups from v0.0.4 ({@code "version":1}, no {@code schema}/{@code exportedAt}) still restore.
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
  /** v0.0.5: schema version written into the {@code "schema"} meta field (was {@code "version":1}). */
  public static final int VERSION = 2;
  /** Largest pasted text accepted, in chars (about 1 MB); bigger pastes are rejected up front. */
  public static final int MAX_INPUT_CHARS = 1_000_000;
  /** Key that starts the package array in {@link #exportJson(List)}. */
  public static final String PACKAGES_KEY = "\"packages\"";
  /** v0.0.5 meta fields of the JSON document. */
  public static final String SCHEMA_KEY = "\"schema\"";
  public static final String EXPORTED_AT_KEY = "\"exportedAt\"";

  // v0.0.5: concrete rejection reasons ({@link Result#reason}; "" when valid).
  public static final String REASON_OK = "";
  public static final String REASON_EMPTY = "empty";
  public static final String REASON_TOO_LARGE = "too_large";
  public static final String REASON_BAD_JSON = "bad_json";
  public static final String REASON_NO_PACKAGES = "no_packages";
  public static final String REASON_UNSUPPORTED_SCHEMA = "unsupported_schema";
  public static final String REASON_EMPTY_LIST = "empty_list";
  public static final String REASON_NO_VALID_PACKAGES = "no_valid_packages";

  /** Outcome of {@link #parse(String)}. */
  public static final class Result {
    /** True when the text had a recognisable backup shape with at least one valid package. */
    public final boolean valid;
    /** Valid, de-duplicated package names in the order they appeared. */
    public final List<String> packages;
    /** Entries that looked like entries but failed package validation (or non-string JSON items). */
    public final int ignored;
    /** {@code ""} when valid, otherwise one of the {@code REASON_*} codes. */
    public final String reason;
    /** Value of the {@code exportedAt} meta field ("" when absent, legacy or invalid). */
    public final String exportedAt;

    Result(
        boolean valid,
        List<String> packages,
        int ignored,
        String reason,
        String exportedAt) {
      this.valid = valid;
      this.packages = packages;
      this.ignored = ignored;
      this.reason = reason == null ? REASON_OK : reason;
      this.exportedAt = exportedAt == null ? "" : exportedAt;
    }

    static Result ok(List<String> packages, int ignored, String exportedAt) {
      return new Result(true, packages, ignored, REASON_OK, exportedAt);
    }

    static Result invalid(String reason, int ignored) {
      return new Result(false, new ArrayList<String>(), ignored, reason, "");
    }
  }

  /** Lang key of the detailed "why was the backup rejected" message for a reason code. */
  public static String reasonKey(String reason) {
    if (REASON_EMPTY.equals(reason)) return "backup_invalid_empty";
    if (REASON_TOO_LARGE.equals(reason)) return "backup_invalid_too_large";
    if (REASON_BAD_JSON.equals(reason)) return "backup_invalid_bad_json";
    if (REASON_NO_PACKAGES.equals(reason)) return "backup_invalid_no_packages";
    if (REASON_UNSUPPORTED_SCHEMA.equals(reason)) return "backup_invalid_schema";
    if (REASON_EMPTY_LIST.equals(reason)) return "backup_invalid_empty_list";
    if (REASON_NO_VALID_PACKAGES.equals(reason)) return "backup_invalid_no_valid";
    return "backup_invalid";
  }

  /**
   * Serializes the tracked list as one compact JSON line with an {@code exportedAt} timestamp of
   * now. Only valid package names are written (validated and de-duplicated in order); an empty
   * list exports as {@code "packages":[]}.
   */
  public static String exportJson(List<String> packages) {
    return exportJson(packages, isoNow());
  }

  /**
   * Same as {@link #exportJson(List)} with an explicit {@code exportedAt} value (ISO-8601 local
   * time, e.g. {@code 2026-12-26T04:30:00+09:00}); blank or unsafe values omit the field.
   */
  public static String exportJson(List<String> packages, String exportedAt) {
    StringBuilder sb = new StringBuilder();
    sb.append("{\"app\":\"")
        .append(APP)
        .append("\",\"type\":\"")
        .append(TYPE)
        .append("\",")
        .append(SCHEMA_KEY)
        .append(':')
        .append(VERSION);
    String at = sanitizeTimestamp(exportedAt);
    if (!at.isEmpty()) {
      sb.append(',').append(EXPORTED_AT_KEY).append(":\"").append(at).append('"');
    }
    sb.append(',').append(PACKAGES_KEY).append(":[");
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

  /** Current local time as ISO-8601 with its UTC offset, e.g. {@code 2026-12-26T04:30:00+09:00}. */
  public static String isoNow() {
    return isoTime(System.currentTimeMillis(), TimeZone.getDefault());
  }

  /** Formats {@code epochMs} in {@code tz} as ISO-8601 (UTC offset {@code Z} when zero). */
  public static String isoTime(long epochMs, TimeZone tz) {
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
    fmt.setTimeZone(zone);
    int offsetMin = zone.getOffset(epochMs) / 60000;
    String suffix;
    if (offsetMin == 0) {
      suffix = "Z";
    } else {
      char sign = offsetMin > 0 ? '+' : '-';
      int abs = Math.abs(offsetMin);
      suffix = String.format(Locale.ROOT, "%c%02d:%02d", sign, abs / 60, abs % 60);
    }
    return fmt.format(new Date(epochMs)) + suffix;
  }

  /**
   * Parses pasted backup text. JSON objects ({@code packages} array), JSON string arrays and plain
   * package lists (newline / comma / semicolon / blank separated, optionally with the
   * {@code package:} prefix of {@code pm list packages}) are accepted; a leading UTF-8 BOM is
   * ignored. Duplicates are removed in order; entries that fail package validation are skipped and
   * counted in {@link Result#ignored}. Rejected text keeps a concrete {@link Result#reason}.
   */
  public static Result parse(String text) {
    if (text == null) return Result.invalid(REASON_EMPTY, 0);
    if (text.length() > MAX_INPUT_CHARS) return Result.invalid(REASON_TOO_LARGE, 0);
    String t = stripBomAndSpace(text);
    if (t.isEmpty()) return Result.invalid(REASON_EMPTY, 0);
    if (t.startsWith("{") || t.startsWith("[")) return parseJson(t);
    return parsePlain(t);
  }

  /** Trims surrounding whitespace and any UTF-8 BOM (U+FEFF) some editors put in front. */
  private static String stripBomAndSpace(String text) {
    int start = 0;
    int end = text.length();
    while (start < end
        && (text.charAt(start) == '\uFEFF' || Character.isWhitespace(text.charAt(start)))) {
      start++;
    }
    while (end > start
        && (text.charAt(end - 1) == '\uFEFF' || Character.isWhitespace(text.charAt(end - 1)))) {
      end--;
    }
    return text.substring(start, end);
  }

  /**
   * Current list followed by every restored package that is not already tracked. v0.0.6: every
   * entry of both lists goes through {@link TrackerApps#isValidPackage(String)} and duplicates are
   * removed in order, so a corrupt/stale entry in the saved list can never ride along into the
   * merged result.
   */
  public static List<String> merge(List<String> current, List<String> restored) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    if (current != null) {
      for (String p : current) {
        if (!TrackerApps.isValidPackage(p) || !seen.add(p)) continue;
        out.add(p);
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
    boolean isArray = t.charAt(0) == '[';
    int open;
    String exportedAt = "";
    if (isArray) {
      open = 0;
    } else {
      // v0.0.6 audit: a cut-off or unbalanced JSON object (for example "{" or a truncated paste
      // before the packages key) is malformed JSON, not a backup that merely lacks packages —
      // report bad_json instead of the misleading no_packages reason.
      if (!objectClosed(t)) return Result.invalid(REASON_BAD_JSON, 0);
      // v0.0.5: check the meta fields when present (legacy v0.0.4 backups have none of schema or
      // version, only "version":1; both are accepted when they describe a compatible format).
      String app = jsonStringField(t, "app");
      if (app != null && !APP.equals(app)) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
      String type = jsonStringField(t, "type");
      if (type != null && !TYPE.equals(type)) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
      String schemaTok = jsonScalarField(t, "schema");
      if (schemaTok != null) {
        int ver = parseSchemaVersion(schemaTok);
        if (ver < 1 || ver > VERSION) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
      } else {
        String legacyTok = jsonScalarField(t, "version");
        if (legacyTok != null) {
          int ver = parseSchemaVersion(legacyTok);
          if (ver != 1) return Result.invalid(REASON_UNSUPPORTED_SCHEMA, 0);
        }
      }
      String at = jsonStringField(t, "exportedAt");
      exportedAt = at == null ? "" : sanitizeTimestamp(at);
      int key = t.indexOf(PACKAGES_KEY);
      if (key < 0) return Result.invalid(REASON_NO_PACKAGES, 0);
      int colon = t.indexOf(':', key + PACKAGES_KEY.length());
      if (colon < 0) return Result.invalid(REASON_BAD_JSON, 0);
      int i = colon + 1;
      while (i < t.length() && Character.isWhitespace(t.charAt(i))) i++;
      if (i >= t.length()) return Result.invalid(REASON_BAD_JSON, 0);
      if (t.charAt(i) != '[') return Result.invalid(REASON_NO_PACKAGES, 0);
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
        if (end < 0) return Result.invalid(REASON_BAD_JSON, ignored);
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
          if (end < 0) return Result.invalid(REASON_BAD_JSON, ignored);
          i = end;
        }
        i++;
      }
      if (i == start) return Result.invalid(REASON_BAD_JSON, ignored); // stuck on an unexpected '}' etc.
      ignored++;
    }
    if (!closed) return Result.invalid(REASON_BAD_JSON, ignored);
    if (raw.isEmpty() && ignored == 0) return Result.invalid(REASON_EMPTY_LIST, 0);
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (String s : raw) {
      // v0.0.6 audit: a control character inside an entry (for example "com.a.b\u0000") is a
      // corrupt paste — reject it instead of letting trim() silently repair it into a valid name.
      if (hasControlChar(s)) {
        ignored++;
        continue;
      }
      String p = s == null ? "" : s.trim();
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) out.add(p);
    }
    if (out.isEmpty()) {
      return Result.invalid(ignored > 0 ? REASON_NO_VALID_PACKAGES : REASON_EMPTY_LIST, ignored);
    }
    return Result.ok(out, ignored, exportedAt);
  }

  /** Parses a schema/legacy version scalar: plain digits only (quoted or bare), else -1. */
  private static int parseSchemaVersion(String token) {
    if (token == null) return -1;
    String s = token.trim();
    if (s.isEmpty() || s.length() > 6) return -1;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < '0' || c > '9') return -1;
    }
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      return -1;
    }
  }

  /** Index of the first value character of a {@code "name": ...} field, or -1 when absent. */
  private static int jsonValueStart(String t, String name) {
    String key = "\"" + name + "\"";
    int k = t.indexOf(key);
    if (k < 0) return -1;
    int colon = t.indexOf(':', k + key.length());
    if (colon < 0) return -1;
    int v = colon + 1;
    while (v < t.length() && Character.isWhitespace(t.charAt(v))) v++;
    return v >= t.length() ? -1 : v;
  }

  /** String value of a JSON field; null when absent, "" when present but not a closed string. */
  private static String jsonStringField(String t, String name) {
    int v = jsonValueStart(t, name);
    if (v < 0) return null;
    if (t.charAt(v) != '"') return "";
    int end = stringEnd(t, v);
    if (end < 0) return "";
    return unescape(t.substring(v + 1, end));
  }

  /** Bare or quoted scalar value of a JSON field; null when absent. */
  private static String jsonScalarField(String t, String name) {
    int v = jsonValueStart(t, name);
    if (v < 0) return null;
    if (t.charAt(v) == '"') {
      int end = stringEnd(t, v);
      if (end < 0) return "";
      return unescape(t.substring(v + 1, end));
    }
    int p = v;
    while (p < t.length()) {
      char ch = t.charAt(p);
      if (ch == ',' || ch == '}' || ch == ']' || Character.isWhitespace(ch)) break;
      p++;
    }
    return t.substring(v, p);
  }

  /**
   * Keeps the exportedAt meta value to safe timestamp characters, bounded to 40 chars. v0.0.6: a
   * control character (even a trailing newline) rejects the whole value instead of being trimmed
   * away into something that looks clean.
   */
  private static String sanitizeTimestamp(String value) {
    if (value == null) return "";
    if (hasControlChar(value)) return "";
    String t = value.trim();
    if (t.isEmpty() || t.length() > 40) return "";
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      boolean ok =
          (c >= '0' && c <= '9')
              || (c >= 'a' && c <= 'z')
              || (c >= 'A' && c <= 'Z')
              || c == ':' || c == '.' || c == '+' || c == '-';
      if (!ok) return "";
    }
    return t;
  }

  /**
   * True when the JSON object starting at {@code t.charAt(0) == '{'} has its matching closing
   * brace (braces inside strings and escaped characters are ignored). v0.0.6.
   */
  private static boolean objectClosed(String t) {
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
        if (depth == 0) return true;
        if (depth < 0) return false;
      }
    }
    return false;
  }

  /** Index of the closing quote of the JSON string starting at {@code quote}, or -1. */
  private static int stringEnd(String t, int quote) {
    int i = quote + 1;
    while (i < t.length()) {
      char c = t.charAt(i);
      if (c == '\\') {
        // v0.0.6 audit: JSON has no raw line continuation — a backslash immediately before a
        // newline makes the string (and the document) malformed instead of swallowing the line.
        if (i + 1 >= t.length()) return -1;
        char e = t.charAt(i + 1);
        if (e == '\n' || e == '\r') return -1;
        i += 2;
        continue;
      }
      if (c == '"') return i;
      if (c == '\n' || c == '\r') return -1;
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

  /** True when the text contains an ASCII control character (U+0000–U+001F or U+007F). v0.0.6. */
  private static boolean hasControlChar(String s) {
    if (s == null) return false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c < 0x20 || c == 0x7F) return true;
    }
    return false;
  }

  // ---------------------------------------------------------------- plain text

  private static Result parsePlain(String t) {
    List<String> out = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    int ignored = 0;
    StringBuilder token = new StringBuilder();
    int n = t.length();
    for (int i = 0; i <= n; i++) {
      char c = i < n ? t.charAt(i) : '\0';
      if (i < n && !isPlainSeparator(c)) {
        token.append(c);
        continue;
      }
      if (token.length() == 0) continue;
      String raw = token.toString();
      token.setLength(0);
      String p = raw.trim();
      // v0.0.6 audit: "package: com.foo" (a space after the prefix) splits into a bare
      // "package:" token plus the name — the bare prefix is not a bad entry and must not be
      // counted as ignored.
      if (p.isEmpty() || "package:".equals(p)) continue;
      if (hasControlChar(raw)) {
        ignored++;
        continue;
      }
      if (p.startsWith("package:")) p = p.substring("package:".length()).trim();
      if (!TrackerApps.isValidPackage(p)) {
        ignored++;
        continue;
      }
      if (seen.add(p)) out.add(p);
    }
    if (out.isEmpty()) {
      return Result.invalid(ignored > 0 ? REASON_NO_VALID_PACKAGES : REASON_EMPTY, ignored);
    }
    return Result.ok(out, ignored, "");
  }

  /**
   * v0.0.7 audit (Unicode): plain package lists pasted from Korean/Chinese/Japanese pages or
   * chat apps can be separated by Unicode whitespace (ideographic space U+3000, NBSP) or CJK
   * list separators (、 U+3001, ， U+FF0C, ； U+FF1B) and carry zero-width spaces (U+200B).
   * All of them count as separators instead of gluing two package names into one invalid token.
   */
  private static boolean isPlainSeparator(char c) {
    return Character.isWhitespace(c)
        || c == ','
        || c == ';'
        || c == '\u00A0'
        || c == '\uFEFF'
        || c == '\u200B'
        || c == '\uFF0C'
        || c == '\uFF1B'
        || c == '\u3001';
  }
}
