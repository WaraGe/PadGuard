// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.2.1 pure-Java local alert-arrival comparison (issue #1: before / after a
// battery-saving change). No Android imports, so the four result states, the per-app
// before/after codec, the copy-is-not-a-measurement rule and the masked share summary are
// covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/**
 * Local, device-only record of whether a tracked app's alert really arrived BEFORE and AFTER a
 * battery-saving (Doze / background) change.
 *
 * <p>Why this exists: the Service Doctor checklist only reads <b>settings</b> (permission,
 * allow-list, standby bucket, app-op). A green settings row does not prove that a push actually
 * arrived while the screen was off. This record keeps, per tracked app, two user-confirmed
 * measurements side by side — one for the state before the change and one for the state after it —
 * so the user can compare them on their own device.
 *
 * <p>Honesty / privacy rules, enforced by construction:
 *
 * <ul>
 *   <li><b>Four explicit states</b>: {@link #STATE_UNMEASURED} (미측정), {@link #STATE_ARRIVED}
 *       (도착), {@link #STATE_DELAYED} (지연), {@link #STATE_MISSED} (미도착). A missing record is
 *       always 미측정 — never a pass.
 *   <li><b>Separate from the settings verdict</b>: this class never reads {@link ServiceDoctor} or
 *       the battery allow-list. Recording an arrival is a separate user action, and a settings
 *       check being green does not change any result here.
 *   <li><b>No notification content</b>: a {@link Record} has only the result state, the measured
 *       time, the screen-off minutes, the device label and the OS line. There is no field for an
 *       alert title, text, sender, account, notification key or any device identifier (serial,
 *       IMEI, Android ID); the app never asks for notification access.
 *   <li><b>Copying a command is not a result</b>: there is no API that turns a copied command into
 *       a measurement. Only {@link #withRecord(String, String, int, Record)} with a
 *       {@link #measured} record writes a result; a command copy leaves the stored text unchanged.
 *   <li><b>Masked share summary</b>: {@link #shareSummary(String, String, List, Map, long,
 *       TimeZone)} leaves the device label out and folds every line through
 *       {@link Diagnostic#oneLine(String, int)} / {@link Diagnostic#redactSensitive(String)}, so a
 *       shared text can never carry an alert body, an account, a secret or a device identifier.
 * </ul>
 */
public final class AlertCompare {
  private AlertCompare() {}

  /** ○ not measured yet — the default for every app / phase. */
  public static final int STATE_UNMEASURED = 0;
  /** ✓ the alert arrived within the normal window the user expects. */
  public static final int STATE_ARRIVED = 1;
  /** ! the alert arrived but late. */
  public static final int STATE_DELAYED = 2;
  /** ✕ the alert never arrived. */
  public static final int STATE_MISSED = 3;

  /** Phase before the battery-saving change. */
  public static final int PHASE_BEFORE = 0;
  /** Phase after the battery-saving change. */
  public static final int PHASE_AFTER = 1;

  /** Most tracked apps kept in the local record. */
  public static final int MAX_APPS = 64;

  /** Upper bound on the prefs text read back (a hand-edited value can never do heavy work). */
  public static final int MAX_ENCODED_CHARS = 32768;

  /** Longest screen-off duration a measurement accepts (24 h). */
  public static final int MAX_SCREEN_OFF_MIN = 24 * 60;

  /** Default screen-off duration offered in the record dialog (minutes). */
  public static final int DEFAULT_SCREEN_OFF_MIN = 5;

  /** Quick duration choices offered as chips in the record dialog (minutes). */
  public static final int[] DURATION_CHOICES = {1, 5, 10, 30, 60};

  /** Longest device / OS label stored (characters). */
  public static final int MAX_META_CHARS = 64;

  /** Longest one dynamic line in the shared summary. */
  public static final int SHARE_LINE_CHARS = 160;

  /** Same upper time bound as {@link BackupStamp#MAX_AT_MS} (2100-01-01 UTC). */
  public static final long MAX_AT_MS = BackupStamp.MAX_AT_MS;

  // ---------------------------------------------------------------- Record

  /**
   * One measured (or unmeasured) result. The fields are exactly the six facts issue #1 lists:
   * state, measured time, screen-off minutes, device, OS — plus the derived {@link #measured()}.
   * There is deliberately no field for notification text, a sender, an account or an identifier.
   */
  public static final class Record {
    public final int state;
    public final long measuredAtMs;
    public final int screenOffMin;
    public final String device;
    public final String os;

    Record(int state, long measuredAtMs, int screenOffMin, String device, String os) {
      this.state = state;
      this.measuredAtMs = measuredAtMs;
      this.screenOffMin = screenOffMin;
      this.device = device == null ? "" : device;
      this.os = os == null ? "" : os;
    }

    /** True when the user recorded a real result (도착 / 지연 / 미도착). */
    public boolean measured() {
      return state != STATE_UNMEASURED;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Record)) return false;
      Record r = (Record) other;
      return state == r.state
          && measuredAtMs == r.measuredAtMs
          && screenOffMin == r.screenOffMin
          && device.equals(r.device)
          && os.equals(r.os);
    }

    @Override
    public int hashCode() {
      int h = state;
      h = 31 * h + (int) (measuredAtMs ^ (measuredAtMs >>> 32));
      h = 31 * h + screenOffMin;
      h = 31 * h + device.hashCode();
      h = 31 * h + os.hashCode();
      return h;
    }
  }

  /** Per tracked app: the before and after records side by side. Never null records. */
  public static final class Entry {
    public final String pkg;
    public final Record before;
    public final Record after;

    public Entry(String pkg, Record before, Record after) {
      this.pkg = pkg;
      // v0.2.2 audit: normalize on construction. An unmeasured slot never carries stale time /
      // duration / label fields, and an out-of-range "measured" record reads as 미측정 instead of
      // writing a line the decoder would reject (which would drop the app's other valid phase).
      this.before = normalized(before);
      this.after = normalized(after);
    }

    private static Record normalized(Record r) {
      if (r == null || !r.measured()) return unmeasured();
      Record clean = measured(r.state, r.measuredAtMs, r.screenOffMin, r.device, r.os);
      return clean == null ? unmeasured() : clean;
    }

    /** True when at least one phase has a recorded result. */
    public boolean hasAny() {
      return before.measured() || after.measured();
    }
  }

  // ---------------------------------------------------------------- validation helpers

  public static boolean validState(int state) {
    return state == STATE_UNMEASURED
        || state == STATE_ARRIVED
        || state == STATE_DELAYED
        || state == STATE_MISSED;
  }

  /** True for the three real measurement results (not 미측정). */
  public static boolean measuredState(int state) {
    return state == STATE_ARRIVED || state == STATE_DELAYED || state == STATE_MISSED;
  }

  public static boolean validPhase(int phase) {
    return phase == PHASE_BEFORE || phase == PHASE_AFTER;
  }

  /** A screen-off duration is a whole number of minutes from 1 to {@link #MAX_SCREEN_OFF_MIN}. */
  public static boolean validDuration(int min) {
    return min >= 1 && min <= MAX_SCREEN_OFF_MIN;
  }

  public static long clampAt(long ms) {
    return Math.min(MAX_AT_MS, Math.max(0L, ms));
  }

  /**
   * Folds a device / OS label into one safe, bounded token: lone surrogates are dropped, control
   * characters, whitespace runs and the codec separator {@code |} become a single space, and the
   * result is cut to {@code maxChars} without splitting a surrogate pair. A label is display text
   * only — it never reaches a command and never identifies a device uniquely.
   */
  public static String cleanMeta(String s, int maxChars) {
    // v0.2.5 audit: a non-positive budget is empty, never a 1-char guess (same rule as
    // Diagnostic.oneLine and PhantomProcess.oneLine).
    if (s == null || maxChars <= 0) return "";
    String clean = AppUpdater.stripLoneSurrogates(s);
    int max = maxChars;
    StringBuilder sb = new StringBuilder();
    boolean pendingSpace = false;
    for (int i = 0; i < clean.length(); i++) {
      char c = clean.charAt(i);
      boolean breakOrControl =
          c <= 0x20 || c == 0x7F || c == '|' || c == '\u0085' || c == '\u2028' || c == '\u2029'
              || c == '\uFEFF' || c == '\u200B' || c == '\u180E'
              || Character.isWhitespace(c) || Character.isSpaceChar(c);
      if (breakOrControl) {
        if (sb.length() > 0) pendingSpace = true;
        continue;
      }
      if (pendingSpace) {
        if (sb.length() + 1 >= max) break;
        sb.append(' ');
      }
      pendingSpace = false;
      if (sb.length() >= max) break;
      // Never end on a dangling high surrogate (the low half would be cut away).
      if (Character.isHighSurrogate(c) && sb.length() + 2 > max) break;
      sb.append(c);
    }
    return sb.toString().trim();
  }

  /** The always-present unmeasured record (미측정). */
  public static Record unmeasured() {
    return new Record(STATE_UNMEASURED, 0L, 0, "", "");
  }

  /**
   * Builds a real measurement. Returns null (never a fabricated record) when the state is not one
   * of 도착 / 지연 / 미도착, the time is outside {@code 1..MAX_AT_MS}, the screen-off duration is
   * outside {@code 1..MAX_SCREEN_OFF_MIN}, or the device / OS label is blank.
   */
  public static Record measured(
      int state, long atMs, int screenOffMin, String device, String os) {
    if (!measuredState(state)) return null;
    if (atMs <= 0 || atMs > MAX_AT_MS) return null;
    if (!validDuration(screenOffMin)) return null;
    String d = cleanMeta(device, MAX_META_CHARS);
    String o = cleanMeta(os, MAX_META_CHARS);
    if (d.isEmpty() || o.isEmpty()) return null;
    return new Record(state, atMs, screenOffMin, d, o);
  }

  /** A one-line device label from {@code Build.MANUFACTURER} / {@code Build.MODEL} (no serial). */
  public static String deviceLabel(String manufacturer, String model) {
    String m = cleanMeta(manufacturer, 24);
    String d = cleanMeta(model, 40);
    if (m.isEmpty()) return d;
    if (d.isEmpty()) return m;
    if (d.toLowerCase(java.util.Locale.ROOT).startsWith(m.toLowerCase(java.util.Locale.ROOT) + " ")) {
      return cleanMeta(d, MAX_META_CHARS);
    }
    // v0.2.3 audit: 24 + 1 + 40 could reach 65 chars and step past MAX_META_CHARS (64) that
    // measured() enforces; fold the joined label through the same bound so the dialog caption
    // and the stored record always agree.
    return cleanMeta(m + " " + d, MAX_META_CHARS);
  }

  /** A one-line OS label: {@code Android 15 (API 35) · ColorOS} (locale-free, bounded). */
  public static String osLabel(String oemId, String androidRelease, int sdkInt) {
    String release = cleanMeta(androidRelease, 12);
    StringBuilder sb = new StringBuilder("Android");
    if (!release.isEmpty()) sb.append(' ').append(release);
    if (sdkInt > 0) sb.append(" (API ").append(sdkInt).append(')');
    String oem = OemGuide.normalize(oemId);
    if (oem != null && !oem.isEmpty() && !OemGuide.GENERIC.equals(oem)) {
      sb.append(" · ").append(cleanMeta(Lang.t(OemGuide.nameKey(oem)), 24));
    }
    return cleanMeta(sb.toString(), MAX_META_CHARS);
  }

  // ---------------------------------------------------------------- labels / levels

  /** Lang key of a result state label (미측정 / 도착 / 지연 / 미도착). */
  public static String stateLabelKey(int state) {
    if (state == STATE_ARRIVED) return "alert_state_arrived";
    if (state == STATE_DELAYED) return "alert_state_delayed";
    if (state == STATE_MISSED) return "alert_state_missed";
    return "alert_state_unmeasured";
  }

  /** Localized result state label (unknown values fall back to 미측정). */
  public static String stateLabel(int state) {
    return Lang.t(stateLabelKey(validState(state) ? state : STATE_UNMEASURED));
  }

  /** Independent pill level for a result state — not a settings verdict. */
  public static Readiness.Level stateLevel(int state) {
    if (state == STATE_ARRIVED) return Readiness.Level.OK;
    if (state == STATE_DELAYED) return Readiness.Level.WARN;
    if (state == STATE_MISSED) return Readiness.Level.FAIL;
    return Readiness.Level.INFO;
  }

  /** Lang key of a phase title (변경 전 / 변경 후). */
  public static String phaseLabelKey(int phase) {
    return phase == PHASE_AFTER ? "alert_phase_after" : "alert_phase_before";
  }

  public static String phaseLabel(int phase) {
    return Lang.t(phaseLabelKey(validPhase(phase) ? phase : PHASE_BEFORE));
  }

  /** "12-28 21:30 · 화면 꺼짐 5분" for a measured record, or the honest 미측정 caption. */
  public static String recordDetail(Record r, TimeZone tz) {
    if (r == null || !r.measured()) return Lang.t("alert_record_none");
    String clock = CheckStamp.dateClock(r.measuredAtMs, tz);
    return Lang.f("alert_record_detail", clock, r.screenOffMin);
  }

  /** "OPPO OPD2515 · Android 15 (API 35) · ColorOS" for a measured record, or "". */
  public static String recordEnv(Record r) {
    if (r == null || !r.measured()) return "";
    return r.device + " · " + r.os;
  }

  /** "변경 전 도착 → 변경 후 지연" — the side-by-side pair in one caption. */
  public static String pairLine(Record before, Record after) {
    String b = stateLabel(before == null ? STATE_UNMEASURED : before.state);
    String a = stateLabel(after == null ? STATE_UNMEASURED : after.state);
    return Lang.f("alert_compare_pair", b, a);
  }

  // ---------------------------------------------------------------- local codec

  private static final int FIELDS = 11;

  static String encodeEntry(Entry e) {
    return e.pkg
        + "|" + e.before.state
        + "|" + e.before.measuredAtMs
        + "|" + e.before.screenOffMin
        + "|" + e.before.device
        + "|" + e.before.os
        + "|" + e.after.state
        + "|" + e.after.measuredAtMs
        + "|" + e.after.screenOffMin
        + "|" + e.after.device
        + "|" + e.after.os;
  }

  private static Record decodeRecord(String stateS, String atS, String minS, String dev, String os) {
    int state;
    long at;
    int min;
    try {
      state = Integer.parseInt(stateS);
      at = Long.parseLong(atS);
      min = Integer.parseInt(minS);
    } catch (NumberFormatException e) {
      return null;
    }
    if (state == STATE_UNMEASURED) {
      // An unmeasured slot carries no time, no duration and no labels.
      if (at != 0 || min != 0 || !dev.isEmpty() || !os.isEmpty()) return null;
      return unmeasured();
    }
    return measured(state, at, min, dev, os);
  }

  private static Entry decodeEntry(String line) {
    if (line == null) return null;
    String[] p = line.split("\\|", -1);
    if (p.length != FIELDS) return null;
    if (!TrackerApps.isValidPackage(p[0])) return null;
    Record before = decodeRecord(p[1], p[2], p[3], p[4], p[5]);
    Record after = decodeRecord(p[6], p[7], p[8], p[9], p[10]);
    if (before == null || after == null) return null;
    Entry e = new Entry(p[0], before, after);
    return e.hasAny() ? e : null;
  }

  /**
   * Decodes the stored record. Malformed lines are skipped (honest: a corrupt slot reads as
   * 미측정), a package that appears twice keeps its first entry, at most {@link #MAX_APPS} valid
   * entries are returned and input longer than {@link #MAX_ENCODED_CHARS} is cut back to its last
   * complete line inside the bound. Never throws; never returns null.
   */
  public static List<Entry> entries(String encoded) {
    List<Entry> out = new ArrayList<>();
    if (encoded == null || encoded.isEmpty()) return out;
    String text = encoded;
    if (text.length() > MAX_ENCODED_CHARS) {
      int nl = text.lastIndexOf('\n', MAX_ENCODED_CHARS - 1);
      if (nl < 0) return out;
      // v0.2.3 audit: with CRLF line endings the cut right after '\n' left the '\r' attached to
      // the last kept line. decodeRecord then saw a non-empty device field on an unmeasured
      // slot (or a stray '\r' on the last field) and dropped that whole app. Trim the '\r'
      // that belonged to that newline so the last complete CRLF line stays readable.
      int end = nl > 0 && text.charAt(nl - 1) == '\r' ? nl - 1 : nl;
      text = text.substring(0, end);
    }
    LinkedHashMap<String, Entry> seen = new LinkedHashMap<>();
    String[] lines = text.split("\\r?\\n", -1);
    for (String line : lines) {
      if (seen.size() >= MAX_APPS) break;
      Entry e = decodeEntry(line);
      if (e == null || seen.containsKey(e.pkg)) continue;
      seen.put(e.pkg, e);
    }
    out.addAll(seen.values());
    return out;
  }

  /**
   * Serializes entries (valid unique packages, at least one measured phase, max MAX_APPS).
   * v0.2.2 audit: the result also stays within {@link #MAX_ENCODED_CHARS} — the same bound
   * {@link #entries(String)} reads back — so a long valid package name or 64 full entries can
   * never produce a stored value whose tail is silently cut off on the next read. A line that
   * would push the text past the bound is not added (every stored line stays complete).
   */
  public static String encode(List<Entry> list) {
    StringBuilder sb = new StringBuilder();
    if (list == null) return "";
    LinkedHashMap<String, Entry> seen = new LinkedHashMap<>();
    for (Entry e : list) {
      if (e == null || seen.size() >= MAX_APPS) continue;
      if (!TrackerApps.isValidPackage(e.pkg) || !e.hasAny()) continue;
      if (!seen.containsKey(e.pkg)) seen.put(e.pkg, e);
    }
    for (Entry e : seen.values()) {
      String line = encodeEntry(e);
      int extra = line.length() + (sb.length() == 0 ? 0 : 1);
      // v0.2.3 audit: skipping only the line that does not fit (continue) lets later shorter
      // apps still use the remaining budget instead of discarding every entry after the first
      // oversized one.
      if (sb.length() + extra > MAX_ENCODED_CHARS) continue;
      if (sb.length() > 0) sb.append('\n');
      sb.append(line);
    }
    return sb.toString();
  }

  /** The stored entry for one package, or null when it has no measurement. */
  public static Entry find(List<Entry> list, String pkg) {
    if (list == null || pkg == null) return null;
    for (Entry e : list) {
      if (e != null && pkg.equals(e.pkg)) return e;
    }
    return null;
  }

  /** The stored record for one package and phase (미측정 when absent or invalid). */
  public static Record phaseRecord(String encoded, String pkg, int phase) {
    if (!TrackerApps.isValidPackage(pkg) || !validPhase(phase)) return unmeasured();
    Entry e = find(entries(encoded), pkg);
    if (e == null) return unmeasured();
    return phase == PHASE_BEFORE ? e.before : e.after;
  }

  /**
   * Writes {@code rec} into one package / phase slot and returns the new stored text. Invalid
   * package, phase, null record or a measured record outside the valid ranges leave the stored
   * text untouched (an honest no-op — this is why copying a command can never record a result:
   * copying never calls this with a measured record). An unmeasured record (even one built with
   * stale fields) clears that slot cleanly; when both phases are then unmeasured the whole entry
   * disappears (so the summary counts it as 미측정 again).
   */
  public static String withRecord(String encoded, String pkg, int phase, Record rec) {
    String base = encoded == null ? "" : encoded;
    if (rec == null || !TrackerApps.isValidPackage(pkg) || !validPhase(phase)) return base;
    Record clean;
    if (!rec.measured()) {
      clean = unmeasured();
    } else {
      clean = measured(rec.state, rec.measuredAtMs, rec.screenOffMin, rec.device, rec.os);
      if (clean == null) return base;
    }
    List<Entry> list = entries(base);
    Entry old = find(list, pkg);
    Record before = old == null ? unmeasured() : old.before;
    Record after = old == null ? unmeasured() : old.after;
    if (phase == PHASE_BEFORE) before = clean;
    else after = clean;
    Entry next = new Entry(pkg, before, after);
    // Keep the existing order: replace in place when the package was already present.
    List<Entry> out = new ArrayList<>();
    boolean placed = false;
    for (Entry e : list) {
      if (e == null) continue;
      if (pkg.equals(e.pkg)) {
        if (next.hasAny()) out.add(next);
        placed = true;
      } else {
        out.add(e);
      }
    }
    if (!placed && next.hasAny()) out.add(next);
    String nextText = encode(out);
    // v0.2.3 audit: when the record is already full (MAX_APPS = 64 apps) or the 32KB text cap
    // leaves no room, a brand-new package's record used to be dropped by encode() while the
    // caller still received a string and showed a "saved" toast. Return the original text
    // unchanged in that case so the UI can tell the user the record could not be stored.
    if (!stored(nextText, pkg, phase, clean)) return base;
    return nextText;
  }

  /**
   * v0.2.3: true when {@code encoded} really holds {@code rec} in the package / phase slot.
   * An unmeasured record counts as stored when the slot is absent or unmeasured; a measured
   * record must read back with the same six facts. MainActivity checks this after saving so a
   * capacity rejection (64 apps / 32KB) is reported honestly as a failure, never as saved.
   */
  public static boolean stored(String encoded, String pkg, int phase, Record rec) {
    if (!TrackerApps.isValidPackage(pkg) || !validPhase(phase) || rec == null) return false;
    Record want;
    if (!rec.measured()) {
      want = unmeasured();
    } else {
      want = measured(rec.state, rec.measuredAtMs, rec.screenOffMin, rec.device, rec.os);
      if (want == null) return false;
    }
    Record got = phaseRecord(encoded, pkg, phase);
    if (!want.measured()) return !got.measured();
    return want.equals(got);
  }

  /** Clears one phase slot back to 미측정. */
  public static String clearRecord(String encoded, String pkg, int phase) {
    return withRecord(encoded, pkg, phase, unmeasured());
  }

  // ---------------------------------------------------------------- summary

  /** Counts over the tracked apps (both phases each). No settings verdict is included. */
  public static final class Summary {
    public final int apps;
    public final int arrived;
    public final int delayed;
    public final int missed;
    public final int unmeasured;
    /** Apps where BOTH changes (before and after) were measured. */
    public final int compared;

    Summary(int apps, int arrived, int delayed, int missed, int unmeasured, int compared) {
      this.apps = apps;
      this.arrived = arrived;
      this.delayed = delayed;
      this.missed = missed;
      this.unmeasured = unmeasured;
      this.compared = compared;
    }

    public int measured() {
      return arrived + delayed + missed;
    }
  }

  private static Map<String, Entry> byPackage(List<Entry> list) {
    Map<String, Entry> map = new LinkedHashMap<>();
    if (list == null) return map;
    for (Entry e : list) {
      if (e != null && !map.containsKey(e.pkg)) map.put(e.pkg, e);
    }
    return map;
  }

  /**
   * Tallies the four result states over the valid, unique tracked packages: every tracked app has
   * two slots (변경 전, 변경 후), so an untouched app adds 2 to 미측정. Entries for packages that
   * are not tracked right now are ignored here (they stay stored).
   */
  public static Summary summarize(String encoded, List<String> trackedPkgs) {
    return summarize(trackedPkgs, byPackage(entries(encoded)));
  }

  /** Same tally from already-decoded entries. */
  public static Summary summarize(List<String> trackedPkgs, List<Entry> list) {
    return summarize(trackedPkgs, byPackage(list));
  }

  private static Summary summarize(List<String> trackedPkgs, Map<String, Entry> map) {
    List<String> apps = BatteryWhitelist.validPackages(trackedPkgs);
    int arrived = 0;
    int delayed = 0;
    int missed = 0;
    int unmeasured = 0;
    int compared = 0;
    for (String pkg : apps) {
      Entry e = map.get(pkg);
      Record b = e == null ? unmeasured() : e.before;
      Record a = e == null ? unmeasured() : e.after;
      for (Record r : new Record[] {b, a}) {
        if (r.state == STATE_ARRIVED) arrived++;
        else if (r.state == STATE_DELAYED) delayed++;
        else if (r.state == STATE_MISSED) missed++;
        else unmeasured++;
      }
      if (b.measured() && a.measured()) compared++;
    }
    return new Summary(apps.size(), arrived, delayed, missed, unmeasured, compared);
  }

  /** "도착 1 · 지연 0 · 미도착 0 · 미측정 3" */
  public static String summaryLine(Summary s) {
    Summary x = s == null ? new Summary(0, 0, 0, 0, 0, 0) : s;
    return Lang.f("alert_compare_counts", x.arrived, x.delayed, x.missed, x.unmeasured);
  }

  /** "두 번 모두 측정한 앱 1 / 2개" */
  public static String comparedLine(Summary s) {
    Summary x = s == null ? new Summary(0, 0, 0, 0, 0, 0) : s;
    return Lang.f("alert_compare_compared", x.compared, x.apps);
  }

  // ---------------------------------------------------------------- v0.2.4 alert heartbeat

  /**
   * v0.2.4: an alert heartbeat — the user pressed "알림 도착 확인 기록" each time an alert really
   * arrived (for example after changing deepsleep_switch_state / google_restric_info). Only the
   * last confirmed time and the count are kept: no alert text, sender, account or device id. It
   * is a separate record from the before/after entries, so it never changes a measurement.
   */
  public static final int MAX_HEARTBEATS = 99999;

  /** Upper bound on the stored heartbeat text read back. */
  public static final int MAX_HEARTBEAT_CHARS = 64;

  private static final String HEARTBEAT_PREFIX = "v1";

  /** Last confirmed alert arrival time and how many times it was confirmed. */
  public static final class Heartbeat {
    public final long lastAtMs;
    public final int count;

    Heartbeat(long lastAtMs, int count) {
      this.count = Math.min(MAX_HEARTBEATS, Math.max(0, count));
      this.lastAtMs = this.count == 0 ? 0L : clampAt(lastAtMs);
    }

    /** True when at least one heartbeat was recorded with a readable clock. */
    public boolean recorded() {
      return count > 0 && lastAtMs > 0;
    }

    @Override
    public boolean equals(Object other) {
      if (!(other instanceof Heartbeat)) return false;
      Heartbeat h = (Heartbeat) other;
      return lastAtMs == h.lastAtMs && count == h.count;
    }

    @Override
    public int hashCode() {
      int h = (int) (lastAtMs ^ (lastAtMs >>> 32));
      return 31 * h + count;
    }
  }

  /** No heartbeat recorded yet. */
  public static Heartbeat heartbeat() {
    return new Heartbeat(0L, 0);
  }

  /** Serializes a heartbeat to {@code v1|<lastAtMs>|<count>}; "" when nothing is recorded. */
  public static String encodeHeartbeat(Heartbeat hb) {
    if (hb == null || !hb.recorded()) return "";
    return HEARTBEAT_PREFIX + "|" + hb.lastAtMs + "|" + hb.count;
  }

  /**
   * Decodes the stored heartbeat. Malformed text, a wrong version, a time outside
   * {@code 1..MAX_AT_MS} or a count outside {@code 1..MAX_HEARTBEATS} read back as
   * {@link #heartbeat()} (never a guess). Never throws.
   */
  public static Heartbeat decodeHeartbeat(String encoded) {
    if (encoded == null || encoded.isEmpty() || encoded.length() > MAX_HEARTBEAT_CHARS) {
      return heartbeat();
    }
    String[] p = encoded.split("\\|", -1);
    if (p.length != 3 || !HEARTBEAT_PREFIX.equals(p[0])) return heartbeat();
    long at;
    int count;
    try {
      at = Long.parseLong(p[1]);
      count = Integer.parseInt(p[2]);
    } catch (NumberFormatException e) {
      return heartbeat();
    }
    if (at <= 0 || at > MAX_AT_MS || count <= 0 || count > MAX_HEARTBEATS) return heartbeat();
    return new Heartbeat(at, count);
  }

  /**
   * Records one heartbeat at {@code nowMs}: the count increments (saturated at
   * {@link #MAX_HEARTBEATS}) and the last time becomes {@code clampAt(nowMs)}. An unreadable
   * clock ({@code nowMs <= 0}) is an honest no-op: the stored text is returned unchanged so the
   * caller can tell that nothing was recorded.
   */
  public static String withHeartbeat(String encoded, long nowMs) {
    String base = encoded == null ? "" : encoded;
    if (nowMs <= 0) return base;
    Heartbeat cur = decodeHeartbeat(base);
    int next = cur.count >= MAX_HEARTBEATS ? MAX_HEARTBEATS : cur.count + 1;
    Heartbeat h = new Heartbeat(clampAt(nowMs), next);
    if (!h.recorded()) return base;
    return encodeHeartbeat(h);
  }

  /** "마지막 알림 도착 확인 · 12-28 23:40 · 총 3회" or the honest "no heartbeat yet" line. */
  public static String heartbeatLine(Heartbeat hb, TimeZone tz) {
    if (hb == null || !hb.recorded()) return Lang.t("heartbeat_none");
    String clock = CheckStamp.dateClock(hb.lastAtMs, tz);
    if (clock.isEmpty()) return Lang.t("heartbeat_none");
    return Lang.f("heartbeat_line", clock, hb.count);
  }

  // ---------------------------------------------------------------- v0.2.5 heartbeat auto-link

  /** v0.2.5: a heartbeat older than this is flagged so the user is asked to check again. */
  public static final long HEARTBEAT_STALE_MS = 24L * 60L * 60L * 1000L;

  /** Link states: no heartbeat / recorded before the latest after-measurement / confirmed after it / stale. */
  public static final int HEARTBEAT_LINK_NONE = 0;
  public static final int HEARTBEAT_LINK_BEFORE = 1;
  public static final int HEARTBEAT_LINK_AFTER = 2;
  public static final int HEARTBEAT_LINK_STALE = 3;

  /**
   * v0.2.5 (v0.2.4 candidate 2): how the alert heartbeat relates to the latest "after"
   * measurement. A heartbeat at or after that measurement confirms alerts still arrive after the
   * change ({@link #HEARTBEAT_LINK_AFTER}); one older than 24 hours is stale and asks for a
   * re-check ({@link #HEARTBEAT_LINK_STALE}); otherwise it was recorded before the measurement
   * ({@link #HEARTBEAT_LINK_BEFORE}). Never guesses with an unreadable clock.
   */
  public static int heartbeatLinkState(Heartbeat hb, long latestAfterMs, long nowMs) {
    if (hb == null || !hb.recorded()) return HEARTBEAT_LINK_NONE;
    if (latestAfterMs > 0 && hb.lastAtMs >= latestAfterMs) return HEARTBEAT_LINK_AFTER;
    if (nowMs > 0 && nowMs >= hb.lastAtMs && nowMs - hb.lastAtMs > HEARTBEAT_STALE_MS) {
      return HEARTBEAT_LINK_STALE;
    }
    return HEARTBEAT_LINK_BEFORE;
  }

  /**
   * v0.2.5: latest measured time of an "after" record among the tracked packages (0 when none).
   * Used by the comparison card to link the heartbeat with the latest after-measurement.
   */
  public static long latestAfterMeasuredAtMs(String encoded, List<String> trackedPkgs) {
    List<String> apps = BatteryWhitelist.validPackages(trackedPkgs);
    List<Entry> list = entries(encoded);
    long max = 0L;
    for (String pkg : apps) {
      Entry e = find(list, pkg);
      if (e == null || e.after == null || !e.after.measured()) continue;
      if (e.after.measuredAtMs > max) max = e.after.measuredAtMs;
    }
    return max;
  }

  /**
   * v0.2.5: one-line heartbeat link under the comparison counts — "confirmed after the latest
   * after-measurement", "not yet since the measurement", or "over 24 hours old — check again".
   * Only the confirmed time and count are printed (no alert content or identifier).
   */
  public static String heartbeatLinkLine(Heartbeat hb, long latestAfterMs, long nowMs, TimeZone tz) {
    if (hb == null || !hb.recorded()) return Lang.t("heartbeat_none");
    String clock = CheckStamp.dateClock(hb.lastAtMs, tz);
    if (clock.isEmpty()) return Lang.t("heartbeat_none");
    int state = heartbeatLinkState(hb, latestAfterMs, nowMs);
    if (state == HEARTBEAT_LINK_AFTER) return Lang.f("heartbeat_link_after", clock, hb.count);
    if (state == HEARTBEAT_LINK_STALE) return Lang.f("heartbeat_link_stale", clock, hb.count);
    return Lang.f("heartbeat_link_before", clock, hb.count);
  }

  // ---------------------------------------------------------------- masked share summary

  /**
   * Text for a measured record inside the shared summary. The device label is deliberately left
   * out (no device identifier reaches a share); the OS line is masked and one-lined like every
   * other dynamic value. {@code 미측정} stays the single honest word for an unmeasured slot.
   */
  public static String shareRecord(Record r, TimeZone tz) {
    if (r == null || !r.measured()) return Lang.t("alert_state_unmeasured");
    String clock = CheckStamp.dateClock(r.measuredAtMs, tz);
    String os = Diagnostic.oneLine(r.os, MAX_META_CHARS);
    return Lang.f(
        "alert_share_measured",
        Lang.t(stateLabelKey(r.state)),
        clock,
        Lang.f("alert_duration_min", r.screenOffMin),
        os);
  }

  /**
   * The shareable comparison summary: version, record time, per tracked app the before / after
   * result (state, time, screen-off duration, OS — never the device label), the four-state tally
   * and the honest note. Every dynamic value goes through {@link Diagnostic#oneLine(String, int)}
   * (which masks secrets, paths and shell commands, folds line breaks and bounds length) and the
   * whole text through {@link Diagnostic#redactSensitive(String)} once more.
   *
   * <p>No alert content, account, secret or device identifier exists in the record to begin with;
   * the summary is built only from the six record facts and the app label map. A label is masked
   * as well, so even a corrupted label map cannot leak a token.
   */
  public static String shareSummary(
      String appVersion,
      String encoded,
      List<String> trackedPkgs,
      Map<String, String> labels,
      long nowMs,
      TimeZone tz) {
    return shareSummary(appVersion, encoded, trackedPkgs, labels, nowMs, tz, "");
  }

  /**
   * v0.2.4: same shareable summary plus the optional alert heartbeat line (last confirmed time
   * and count only — no alert content or identifier). {@code heartbeatEncoded} may be null / "".
   */
  public static String shareSummary(
      String appVersion,
      String encoded,
      List<String> trackedPkgs,
      Map<String, String> labels,
      long nowMs,
      TimeZone tz,
      String heartbeatEncoded) {
    List<String> apps = BatteryWhitelist.validPackages(trackedPkgs);
    List<Entry> list = entries(encoded);
    Summary s = summarize(trackedPkgs, list);
    StringBuilder sb = new StringBuilder();
    String ver = ServiceDoctor.summaryVersion(appVersion);
    sb.append("PadGuard");
    if (!ver.isEmpty()) sb.append(" v").append(ver);
    sb.append(" · ").append(Lang.t("alert_share_title")).append('\n');
    long at = clampAt(nowMs);
    if (at > 0) {
      sb.append(Lang.f("alert_share_time", CheckStamp.dateClock(at, tz))).append('\n');
    }
    Heartbeat hb = decodeHeartbeat(heartbeatEncoded);
    if (hb.recorded()) {
      String hbClock = CheckStamp.dateClock(hb.lastAtMs, tz);
      if (!hbClock.isEmpty()) {
        sb.append(Lang.f("alert_share_heartbeat", hbClock, hb.count)).append('\n');
      }
    }
    Map<String, Entry> map = byPackage(list);
    for (String pkg : apps) {
      Entry e = map.get(pkg);
      Record b = e == null ? unmeasured() : e.before;
      Record a = e == null ? unmeasured() : e.after;
      String rawLabel = labels == null ? null : labels.get(pkg);
      String label = rawLabel == null ? "" : Diagnostic.oneLine(rawLabel, MAX_META_CHARS);
      if (label.isEmpty() || "unknown".equals(label)) label = pkg;
      sb.append(Lang.f("alert_share_app", Diagnostic.oneLine(label, MAX_META_CHARS), pkg))
          .append('\n');
      sb.append(Lang.f("alert_share_before", shareRecord(b, tz))).append('\n');
      sb.append(Lang.f("alert_share_after", shareRecord(a, tz))).append('\n');
    }
    sb.append(Lang.f("alert_share_summary", summaryLine(s))).append('\n');
    sb.append(Lang.f("alert_share_compared", s.compared, s.apps)).append('\n');
    sb.append(Lang.t("alert_share_note"));
    return Diagnostic.redactSensitive(sb.toString().trim());
  }
}
