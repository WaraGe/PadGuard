// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.7 pasted read-out parser for the protection score's ? factors.
// Pure Java (no Android imports) so every parsing edge is covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * v0.2.7: parses the read-out the user copies from PC ADB — an App Standby bucket
 * ({@code adb shell am get-standby-bucket <pkg>}) and the background app-op
 * ({@code adb shell cmd appops get <pkg> RUN_ANY_IN_BACKGROUND}) — so the protection score's
 * {@code ?} factors can be filled with real values. Android's public API cannot return another
 * app's bucket or app-op, so these two readings stayed {@code ?} (0 points, never green).
 *
 * <p><b>Honest parsing</b>: a value that is not a real bucket / app-op mode (an unknown number,
 * {@code errored}/{@code deny}, text that is not a reading, a line for an invalid package name)
 * is ignored — its factor stays {@code ?}. Only the validated package name, the two numeric
 * readings and the time they were pasted are kept; the pasted text itself, terminal prompts,
 * serials, UIDs or any other identifier are never stored.
 *
 * <p>Line forms understood (case-insensitive keywords):
 *
 * <ul>
 *   <li>{@code Buckets: <pkg>: 10} / {@code <pkg>: active} — App Standby bucket (5 exempted, 10
 *       active, 20 working set, 30 frequent, 40 rare, 45 restricted, 50 never, or the name).
 *   <li>{@code RUN_ANY_IN_BACKGROUND: allow} (optionally {@code Uid mode: …} or with
 *       {@code ; time=…}) — background app-op (allow 0 / ignore 1 / default 3 / foreground 4;
 *       deny/errored is not a readable mode and is ignored).
 *   <li>Command lines ({@code am get-standby-bucket <pkg>}, {@code cmd appops get <pkg> …}) set the
 *       package (and which reading the following bare value is), so a whole terminal transcript
 *       can be pasted. Bare values without a command line are only used when the caller passes
 *       the one app the score dialog is for ({@code contextPkg}).
 *   <li>A {@code settings get …} line (for example {@code google_restric_info}) resets the
 *       package/kind so its bare output ({@code 0}, {@code null}) is never misread as a bucket or
 *       app-op of the previous app.
 * </ul>
 */
public final class ScoreReading {
  private ScoreReading() {}

  /** Longest pasted text inspected (anything past this is ignored). */
  public static final int MAX_TEXT_CHARS = 64 * 1024;

  /** Most package readings kept from one paste / in the stored preference. */
  public static final int MAX_APPS = 200;

  /** Longest encoded preference string read. */
  public static final int MAX_ENCODED_CHARS = 8192;

  /** Version tag of the stored codec. */
  public static final String CODEC_VERSION = "v1";

  /** One app's pasted readings; each field is UNKNOWN (-1) when that line was not pasted. */
  public static final class Reading {
    public final int bucket;
    public final int appOp;
    public final long atMs;

    public Reading(int bucket, int appOp, long atMs) {
      this.bucket = ServiceDoctor.knownBucket(bucket) ? bucket : ServiceDoctor.BUCKET_UNKNOWN;
      this.appOp = ServiceDoctor.appOpKnown(appOp) ? appOp : ServiceDoctor.APPOP_UNKNOWN;
      this.atMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, atMs));
    }

    public boolean bucketKnown() {
      return ServiceDoctor.knownBucket(bucket);
    }

    public boolean appOpKnown() {
      return ServiceDoctor.appOpKnown(appOp);
    }

    public boolean hasAny() {
      return bucketKnown() || appOpKnown();
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Reading)) return false;
      Reading r = (Reading) other;
      return bucket == r.bucket && appOp == r.appOp && atMs == r.atMs;
    }

    @Override
    public int hashCode() {
      int h = bucket;
      h = 31 * h + appOp;
      h = 31 * h + (int) (atMs ^ (atMs >>> 32));
      return h;
    }
  }

  /** Mutable accumulator while one paste is parsed. */
  private static final class Acc {
    int bucket = ServiceDoctor.BUCKET_UNKNOWN;
    int appOp = ServiceDoctor.APPOP_UNKNOWN;
  }

  private static final int KIND_NONE = 0;
  private static final int KIND_BUCKET = 1;
  private static final int KIND_APPOP = 2;

  /**
   * Parses pasted ADB output into per-package readings. {@code contextPkg} is the app whose score
   * dialog is open (or null for a multi-app paste); it is used only for bare values that have no
   * command line or {@code Buckets: <pkg>:} prefix of their own. Unparseable lines and values
   * outside the real buckets / modes are ignored. Returns an insertion-ordered map (never null),
   * at most {@link #MAX_APPS} entries, empty when nothing was understood.
   */
  public static Map<String, Reading> parse(String text, String contextPkg, long nowMs) {
    LinkedHashMap<String, Reading> out = new LinkedHashMap<>();
    if (text == null || text.isEmpty()) return out;
    String input = text.length() > MAX_TEXT_CHARS ? text.substring(0, MAX_TEXT_CHARS) : text;
    String[] rawLines = input.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    String ctx = TrackerApps.isValidPackage(contextPkg) ? contextPkg : null;
    Map<String, Acc> acc = new LinkedHashMap<>();
    String currentPkg = null;
    int currentKind = KIND_NONE;
    // true after a `settings get …` line: its bare output (0 / null) must not fall back to the
    // dialog's context package until a real reading line sets a package again.
    boolean contextMuted = false;
    for (String rawLine : rawLines) {
      String line = stripAnsi(rawLine).trim();
      if (line.isEmpty()) continue;
      // 1. A command line in the pasted transcript names the package (and reading kind).
      String cmdStandby = commandArg(line, "am get-standby-bucket ");
      if (cmdStandby != null) {
        if (TrackerApps.isValidPackage(cmdStandby)) {
          currentPkg = cmdStandby;
          currentKind = KIND_BUCKET;
          contextMuted = false;
        } else {
          currentPkg = null;
          currentKind = KIND_NONE;
        }
        continue;
      }
      String cmdAppOp = commandArg(line, "cmd appops get ");
      if (cmdAppOp != null) {
        if (TrackerApps.isValidPackage(cmdAppOp)) {
          currentPkg = cmdAppOp;
          currentKind = KIND_APPOP;
          contextMuted = false;
        } else {
          currentPkg = null;
          currentKind = KIND_NONE;
        }
        continue;
      }
      if (line.contains("settings get ")) {
        // Output of `settings get …` (google_restric_info 0 / null) is not a score reading.
        currentPkg = null;
        currentKind = KIND_NONE;
        contextMuted = true;
        continue;
      }
      // 2. app-op line: RUN_ANY_IN_BACKGROUND: <mode> (optionally "Uid mode:" and "; time=…").
      int opIdx = indexOfIgnoreCase(line, "RUN_ANY_IN_BACKGROUND");
      if (opIdx >= 0) {
        String prefix = line.substring(0, opIdx).trim();
        String target = null;
        int colon = prefix.lastIndexOf(':');
        if (colon > 0) {
          String p = prefix.substring(0, colon).trim();
          if (TrackerApps.isValidPackage(p)) target = p;
        }
        if (target == null) target = currentPkg != null ? currentPkg : ctx;
        String rest = line.substring(opIdx + "RUN_ANY_IN_BACKGROUND".length()).trim();
        if (rest.startsWith(":")) rest = rest.substring(1).trim();
        int semi = rest.indexOf(';');
        if (semi >= 0) rest = rest.substring(0, semi).trim();
        String tok = firstToken(rest);
        int mode = appOpMode(tok);
        if (target != null && mode != ServiceDoctor.APPOP_UNKNOWN) {
          record(acc, target).appOp = mode;
          currentPkg = target;
          contextMuted = false;
        }
        continue;
      }
      // 3. bucket line: "Buckets: <pkg>: <value>" or "<pkg>: <value>".
      String low = line.toLowerCase(java.util.Locale.ROOT);
      if (low.startsWith("buckets:") || low.startsWith("bucket:")) {
        String rest = line.substring(line.indexOf(':') + 1).trim();
        int colon = rest.lastIndexOf(':');
        if (colon > 0) {
          String p = rest.substring(0, colon).trim();
          String v = rest.substring(colon + 1).trim();
          int b = bucketValue(bucketToken(v));
          if (TrackerApps.isValidPackage(p) && b != ServiceDoctor.BUCKET_UNKNOWN) {
            record(acc, p).bucket = b;
            currentPkg = p;
            currentKind = KIND_BUCKET;
            contextMuted = false;
          }
        }
        continue;
      }
      int pkgColon = line.indexOf(':');
      if (pkgColon > 0) {
        String p = line.substring(0, pkgColon).trim();
        if (TrackerApps.isValidPackage(p)) {
          String v = bucketToken(line.substring(pkgColon + 1).trim());
          int b = bucketValue(v);
          if (b != ServiceDoctor.BUCKET_UNKNOWN) {
            record(acc, p).bucket = b;
            currentPkg = p;
            currentKind = KIND_BUCKET;
            continue;
          }
          int m = appOpMode(v);
          if (m != ServiceDoctor.APPOP_UNKNOWN) {
            record(acc, p).appOp = m;
            currentPkg = p;
            currentKind = KIND_APPOP;
            continue;
          }
        }
      }
      // 4. bare output value: attributed only to the package a command line / label set, or to
      // the dialog's own app by the unambiguous value domain (5 → bucket, 0..4 → app-op mode).
      String target;
      if (currentPkg != null) target = currentPkg;
      else if (ctx != null && currentKind == KIND_NONE && !contextMuted) target = ctx;
      else continue;
      String tok = firstToken(line);
      String bTok = bucketToken(line);
      if (currentKind == KIND_BUCKET || (currentKind == KIND_NONE && bucketValue(bTok) != ServiceDoctor.BUCKET_UNKNOWN)) {
        int b = bucketValue(bTok);
        if (b != ServiceDoctor.BUCKET_UNKNOWN) {
          record(acc, target).bucket = b;
          continue;
        }
      }
      if (currentKind == KIND_APPOP || currentKind == KIND_NONE) {
        int m = appOpMode(tok);
        if (m != ServiceDoctor.APPOP_UNKNOWN) record(acc, target).appOp = m;
      }
    }
    for (Map.Entry<String, Acc> e : acc.entrySet()) {
      Acc a = e.getValue();
      if (a.bucket == ServiceDoctor.BUCKET_UNKNOWN && a.appOp == ServiceDoctor.APPOP_UNKNOWN) continue;
      out.put(e.getKey(), new Reading(a.bucket, a.appOp, nowMs));
      if (out.size() >= MAX_APPS) break;
    }
    return out;
  }

  private static Acc record(Map<String, Acc> acc, String pkg) {
    Acc a = acc.get(pkg);
    if (a == null) {
      a = new Acc();
      acc.put(pkg, a);
    }
    return a;
  }

  /** The bucket token of a value text — "working set" keeps its space, otherwise the first word. */
  private static String bucketToken(String s) {
    if (s == null) return "";
    String t = s.trim().toLowerCase(java.util.Locale.ROOT);
    if (t.startsWith("working set")) return "working set";
    return firstToken(s);
  }

  /** First whitespace-delimited token (':' and ',' trailing punctuation removed). */
  private static String firstToken(String s) {
    if (s == null) return "";
    String t = s.trim();
    int i = 0;
    while (i < t.length() && !Character.isWhitespace(t.charAt(i))) i++;
    String tok = t.substring(0, i);
    while (!tok.isEmpty()) {
      char c = tok.charAt(tok.length() - 1);
      if (c == ';' || c == ',' || c == ')' || c == ':') tok = tok.substring(0, tok.length() - 1);
      else break;
    }
    return tok;
  }

  /**
   * The argument after {@code marker} when the line is a shell command (optionally prefixed with
   * {@code adb shell} / a prompt), or null when the marker is not on the line. The returned token
   * is the next whitespace-separated word.
   */
  private static String commandArg(String line, String marker) {
    int i = indexOfIgnoreCase(line, marker);
    if (i < 0) return null;
    String after = line.substring(i + marker.length()).trim();
    if (after.isEmpty()) return "";
    String tok = firstToken(after);
    return tok;
  }

  private static int indexOfIgnoreCase(String s, String needle) {
    return s.toLowerCase(java.util.Locale.ROOT).indexOf(needle.toLowerCase(java.util.Locale.ROOT));
  }

  /** Removes ANSI/VT escape sequences and C0 controls before parsing. */
  private static String stripAnsi(String s) {
    if (s == null) return "";
    StringBuilder b = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == 0x1b) {
        // skip CSI/OSC escape sequence
        int j = i + 1;
        if (j < s.length() && s.charAt(j) == '[') {
          j++;
          while (j < s.length()) {
            char d = s.charAt(j);
            if (d >= 0x40 && d <= 0x7e) break;
            j++;
          }
          i = j;
        } else if (j < s.length() && s.charAt(j) == ']') {
          j++;
          while (j < s.length() && s.charAt(j) != 7 && s.charAt(j) != 0x1b) j++;
          i = j;
        } else {
          i = j;
        }
        continue;
      }
      if (c == '\t') {
        b.append(' ');
        continue;
      }
      if (c < 0x20) continue;
      b.append(c);
    }
    return b.toString();
  }

  /**
   * Maps one bucket token to {@code ServiceDoctor.BUCKET_*}; {@link ServiceDoctor#BUCKET_UNKNOWN}
   * for anything that is not a real bucket (5, 10, 20, 30, 40, 45, 50 or its Android name).
   */
  public static int bucketValue(String token) {
    if (token == null) return ServiceDoctor.BUCKET_UNKNOWN;
    String t = token.trim().toLowerCase(java.util.Locale.ROOT);
    switch (t) {
      case "exempted":
      case "5":
        return ServiceDoctor.BUCKET_EXEMPTED;
      case "active":
      case "10":
        return ServiceDoctor.BUCKET_ACTIVE;
      case "working_set":
      case "working-set":
      case "working set":
      case "workingset":
      case "20":
        return ServiceDoctor.BUCKET_WORKING_SET;
      case "frequent":
      case "30":
        return ServiceDoctor.BUCKET_FREQUENT;
      case "rare":
      case "40":
        return ServiceDoctor.BUCKET_RARE;
      case "restricted":
      case "45":
        return ServiceDoctor.BUCKET_RESTRICTED;
      case "never":
      case "50":
        return ServiceDoctor.BUCKET_NEVER;
      default:
        return ServiceDoctor.BUCKET_UNKNOWN;
    }
  }

  /**
   * Maps one app-op token to {@code ServiceDoctor.APPOP_*}; {@link
   * ServiceDoctor#APPOP_UNKNOWN} for anything that is not a readable mode (deny/errored and
   * numbers outside 0..4 stay unknown, never a pass or a guess).
   */
  public static int appOpMode(String token) {
    if (token == null) return ServiceDoctor.APPOP_UNKNOWN;
    String t = token.trim().toLowerCase(java.util.Locale.ROOT);
    switch (t) {
      case "allow":
      case "allowed":
      case "0":
        return ServiceDoctor.APPOP_ALLOWED;
      case "ignore":
      case "ignored":
      case "1":
        return ServiceDoctor.APPOP_IGNORED;
      case "default":
      case "3":
        return ServiceDoctor.APPOP_DEFAULT;
      case "foreground":
      case "4":
        return ServiceDoctor.APPOP_FOREGROUND;
      default:
        return ServiceDoctor.APPOP_UNKNOWN;
    }
  }

  // ------------------------------------- v0.2.7 codec (only pkg + two readings + time)

  /**
   * Encodes readings as {@code "v1"} followed by one {@code pkg|bucket|appOp|atMs} line each.
   * Only valid package names, real bucket / app-op values (-1 when unknown) and the timestamp are
   * written — never the pasted text or any other identifier. Exceeding {@link #MAX_ENCODED_CHARS}
   * drops the oldest entries (by timestamp) until it fits.
   */
  public static String encode(Map<String, Reading> readings) {
    if (readings == null || readings.isEmpty()) return "";
    // v0.2.8 audit: drop a null entry / null value BEFORE the newest-first sort — the comparator
    // dereferenced b.getValue().atMs, so a map with a null value crashed with a NullPointerException
    // instead of being skipped like every other invalid entry.
    java.util.List<Map.Entry<String, Reading>> list = new java.util.ArrayList<>();
    for (Map.Entry<String, Reading> e : readings.entrySet()) {
      if (e == null || e.getKey() == null || e.getValue() == null) continue;
      if (!TrackerApps.isValidPackage(e.getKey())) continue;
      if (!e.getValue().hasAny()) continue;
      list.add(e);
    }
    // newest first so the cap drops the oldest readings
    java.util.Collections.sort(
        list,
        (a, b) -> {
          long c = Long.compare(b.getValue().atMs, a.getValue().atMs);
          return c != 0 ? (c < 0 ? -1 : 1) : a.getKey().compareTo(b.getKey());
        });
    StringBuilder body = new StringBuilder();
    int n = 0;
    for (Map.Entry<String, Reading> e : list) {
      String pkg = e.getKey();
      Reading r = e.getValue();
      String line = pkg + "|" + r.bucket + "|" + r.appOp + "|" + r.atMs;
      int extra = 1 + line.length();
      if (body.length() + extra > MAX_ENCODED_CHARS - CODEC_VERSION.length()) break;
      if (body.length() > 0) body.append('\n');
      body.append(line);
      if (++n >= MAX_APPS) break;
    }
    if (body.length() == 0) return "";
    return CODEC_VERSION + "\n" + body;
  }

  /**
   * Decodes what {@link #encode(Map)} wrote. Never throws: a wrong header, a line with a bad
   * package name, a bucket/app-op value that is not a real one, a non-numeric or out-of-range
   * timestamp is skipped; at most {@link #MAX_APPS} entries are read from the complete lines
   * inside the first {@link #MAX_ENCODED_CHARS} characters (v1.0.0: an over-long text is cut back to
   * its last complete line instead of a blind substring that could fabricate a timestamp).
   */
  public static LinkedHashMap<String, Reading> decode(String encoded) {
    LinkedHashMap<String, Reading> out = new LinkedHashMap<>();
    if (encoded == null || encoded.isEmpty()) return out;
    String text = encoded;
    if (text.length() > MAX_ENCODED_CHARS) {
      // v1.0.0 final audit: a blind substring(0, MAX_ENCODED_CHARS) cut a line in the middle of
      // its timestamp field — "com.kakao.talk|10|0|1798600000000" cut to "…|17" decoded as a
      // real reading with a 1970 time (the same hazard GuardHistory v0.1.15 fixed). Keep only
      // complete lines inside the bound; a single oversized line with no newline inside it holds
      // nothing trustworthy. The '\r' of a CRLF that ends the kept text goes with its newline.
      int nl = text.lastIndexOf('\n', MAX_ENCODED_CHARS - 1);
      if (nl < 0) return out;
      int end = nl > 0 && text.charAt(nl - 1) == '\r' ? nl - 1 : nl;
      text = text.substring(0, end);
    }
    String[] lines = text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
    if (lines.length == 0 || !CODEC_VERSION.equals(lines[0].trim())) return out;
    for (int i = 1; i < lines.length && out.size() < MAX_APPS; i++) {
      String line = lines[i];
      if (line.isEmpty()) continue;
      String[] parts = line.split("\\|", -1);
      if (parts.length != 4) continue;
      String pkg = parts[0];
      if (!TrackerApps.isValidPackage(pkg)) continue;
      int bucket;
      int appOp;
      long at;
      try {
        bucket = Integer.parseInt(parts[1]);
        appOp = Integer.parseInt(parts[2]);
        at = Long.parseLong(parts[3]);
      } catch (NumberFormatException e) {
        continue;
      }
      if (bucket != ServiceDoctor.BUCKET_UNKNOWN && !ServiceDoctor.knownBucket(bucket)) continue;
      if (appOp != ServiceDoctor.APPOP_UNKNOWN && !ServiceDoctor.appOpKnown(appOp)) continue;
      if (at < 0L || at > BackupStamp.MAX_AT_MS) continue;
      Reading r = new Reading(bucket, appOp, at);
      if (!r.hasAny()) continue;
      out.put(pkg, r);
    }
    return out;
  }
}
