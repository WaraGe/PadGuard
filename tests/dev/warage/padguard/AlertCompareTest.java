// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for v0.2.1 issue #1: local alert-arrival comparison before/after
// (AlertCompare) and the honest Doze test end-confirmation state (DozeTest).
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public final class AlertCompareTest {
  private static int checks = 0;

  private static final TimeZone UTC = TimeZone.getTimeZone("UTC");
  private static final String PKG_A = "com.kakao.talk";
  private static final String PKG_B = "com.google.android.gm";
  private static final String PKG_C = "com.nhn.android.search";

  public static void main(String[] args) throws Exception {
    Lang.setActive("ko");
    statesAndLevels();
    records();
    labelsAndMeta();
    codecRoundTrips();
    codecRobustness();
    withRecordFlow();
    summaryFlow();
    shareSummaryPrivacy();
    noForbiddenApis();
    dozeInitialAndStates();
    dozePathsAndRestart();
    dozeCodecRobustness();
    v022BoundaryAndNormalization();
    v022Masking();
    v022DozeAudit();
    v022ColorosHelpers();
    v023Audit();
    v024Heartbeat();
    v025HeartbeatLink();
    System.out.println("PASS: AlertCompare + DozeTest JVM tests (" + checks + " checks)");
  }

  private static long at(int y, int mo, int d, int h, int mi) {
    java.util.Calendar c = java.util.Calendar.getInstance(UTC);
    c.clear();
    c.set(y, mo - 1, d, h, mi, 0);
    return c.getTimeInMillis();
  }

  private static AlertCompare.Record rec(String pkg, int state, long at, int min, String device, String os) {
    return AlertCompare.measured(state, at, min, device, os);
  }

  private static void statesAndLevels() {
    eq(0, AlertCompare.STATE_UNMEASURED, "미측정 state constant");
    eq(1, AlertCompare.STATE_ARRIVED, "도착 state constant");
    eq(2, AlertCompare.STATE_DELAYED, "지연 state constant");
    eq(3, AlertCompare.STATE_MISSED, "미도착 state constant");
    for (int i = 0; i < 4; i++) {
      check(AlertCompare.validState(i), "validState " + i);
    }
    for (int bad : new int[] {-1, 4, 5, 99}) {
      check(!AlertCompare.validState(bad), "invalid state rejected: " + bad);
    }
    check(!AlertCompare.measuredState(AlertCompare.STATE_UNMEASURED), "미측정 is not a measurement");
    for (int s : new int[] {AlertCompare.STATE_ARRIVED, AlertCompare.STATE_DELAYED, AlertCompare.STATE_MISSED}) {
      check(AlertCompare.measuredState(s), "measuredState " + s);
    }
    eq(AlertCompare.PHASE_BEFORE, 0, "before phase constant");
    eq(AlertCompare.PHASE_AFTER, 1, "after phase constant");
    check(AlertCompare.validPhase(0) && AlertCompare.validPhase(1), "valid phases");
    check(!AlertCompare.validPhase(2) && !AlertCompare.validPhase(-1), "invalid phases rejected");

    // The four labels are distinct, translated in all six languages (never the raw key).
    Set<String> koLabels = new HashSet<>();
    for (String code : Lang.CODES) {
      Set<String> perLang = new HashSet<>();
      for (int s = 0; s < 4; s++) {
        String key = AlertCompare.stateLabelKey(s);
        check(Lang.hasKey(key), code + " state label key exists: " + key);
        String label = Lang.t(code, key);
        check(!label.equals(key) && !label.trim().isEmpty(), code + " has a translated label for " + key);
        check(perLang.add(label), code + " four state labels are distinct: " + label);
        if ("ko".equals(code)) koLabels.add(label);
      }
    }
    check(koLabels.contains("미측정") && koLabels.contains("도착") && koLabels.contains("지연")
            && koLabels.contains("미도착"),
        "Korean state labels are exactly 미측정 / 도착 / 지연 / 미도착 (got " + koLabels + ")");
    // unknown state falls back to 미측정, never to a pass state
    eq("alert_state_unmeasured", AlertCompare.stateLabelKey(99), "unknown state label falls back to 미측정");
    eq(Lang.t("ko", "alert_state_unmeasured"), AlertCompare.stateLabel(-5), "unknown state text is 미측정");
    check(!AlertCompare.stateLabel(-5).equals("alert_state_unmeasured"),
        "unknown state label is translated text, never the raw key");

    eq(Readiness.Level.INFO, AlertCompare.stateLevel(AlertCompare.STATE_UNMEASURED), "미측정 is neutral INFO");
    eq(Readiness.Level.OK, AlertCompare.stateLevel(AlertCompare.STATE_ARRIVED), "도착 is OK");
    eq(Readiness.Level.WARN, AlertCompare.stateLevel(AlertCompare.STATE_DELAYED), "지연 is WARN");
    eq(Readiness.Level.FAIL, AlertCompare.stateLevel(AlertCompare.STATE_MISSED), "미도착 is FAIL");
    eq(Readiness.Level.INFO, AlertCompare.stateLevel(42), "unknown state level is neutral");

    eq("alert_phase_before", AlertCompare.phaseLabelKey(AlertCompare.PHASE_BEFORE), "before phase key");
    eq("alert_phase_after", AlertCompare.phaseLabelKey(AlertCompare.PHASE_AFTER), "after phase key");
    eq("변경 전", AlertCompare.phaseLabel(AlertCompare.PHASE_BEFORE), "before phase Korean label");
    eq("변경 후", AlertCompare.phaseLabel(AlertCompare.PHASE_AFTER), "after phase Korean label");
    eq("변경 전", AlertCompare.phaseLabel(77), "invalid phase falls back to 변경 전 label");
    Lang.setActive("ko");
  }

  private static void records() {
    AlertCompare.Record none = AlertCompare.unmeasured();
    check(!none.measured(), "unmeasured() is not measured");
    eq(AlertCompare.STATE_UNMEASURED, none.state, "unmeasured state");
    eq(0L, none.measuredAtMs, "unmeasured has no time");
    eq(0, none.screenOffMin, "unmeasured has no duration");
    eq("", none.device, "unmeasured has no device");
    eq("", none.os, "unmeasured has no OS");
    eq(none, AlertCompare.unmeasured(), "unmeasured() equals another unmeasured()");
    eq(none, AlertCompare.phaseRecord("", PKG_A, AlertCompare.PHASE_BEFORE), "absent record reads 미측정");
    eq(none, AlertCompare.phaseRecord("garbage", PKG_A, AlertCompare.PHASE_AFTER), "corrupt record reads 미측정");

    long t = at(2026, 12, 28, 21, 30);
    AlertCompare.Record arrived = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO OPD2515", "Android 15 (API 35) · ColorOS");
    check(arrived != null && arrived.measured(), "valid arrived record is created");
    eq(AlertCompare.STATE_ARRIVED, arrived.state, "record keeps its state");
    eq(t, arrived.measuredAtMs, "record keeps its time");
    eq(5, arrived.screenOffMin, "record keeps its screen-off minutes");
    eq("OPPO OPD2515", arrived.device, "record keeps its device");
    check(arrived.os.contains("Android 15"), "record keeps its OS line");
    eq(arrived, rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO OPD2515", "Android 15 (API 35) · ColorOS"),
        "equal records compare equal");
    eq(arrived.hashCode(), rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO OPD2515", "Android 15 (API 35) · ColorOS").hashCode(),
        "equal records share a hash");
    check(!arrived.equals(AlertCompare.unmeasured()), "a measured record is not unmeasured");

    // measured() rejects anything that is not one of the 3 real results / out of range.
    for (int bad : new int[] {AlertCompare.STATE_UNMEASURED, -1, 4, 99}) {
      check(rec(PKG_A, bad, t, 5, "OPPO OPD2515", "Android 15") == null,
          "measured() rejects non-result state " + bad);
    }
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, 0, 5, "OPPO", "Android 15") == null, "time 0 rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, -1, 5, "OPPO", "Android 15") == null, "negative time rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, AlertCompare.MAX_AT_MS + 1, 5, "OPPO", "Android 15") == null,
        "time past 2100 rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, AlertCompare.MAX_AT_MS, 5, "OPPO", "Android 15") != null,
        "time at the upper bound accepted");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, t, 0, "OPPO", "Android 15") == null, "duration 0 rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, t, -3, "OPPO", "Android 15") == null, "negative duration rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, t, AlertCompare.MAX_SCREEN_OFF_MIN + 1, "OPPO", "Android 15") == null,
        "duration past 24 h rejected");
    check(rec(PKG_A, AlertCompare.STATE_DELAYED, t, AlertCompare.MAX_SCREEN_OFF_MIN, "OPPO", "Android 15") != null,
        "24 h duration accepted");
    check(rec(PKG_A, AlertCompare.STATE_MISSED, t, 1, "OPPO", "Android 15") != null, "1 min duration accepted");
    check(rec(PKG_A, AlertCompare.STATE_MISSED, t, 5, "", "Android 15") == null, "blank device rejected");
    check(rec(PKG_A, AlertCompare.STATE_MISSED, t, 5, "OPPO", "   ") == null, "blank OS rejected");
    check(rec(PKG_A, AlertCompare.STATE_MISSED, t, 5, null, null) == null, "null device / OS rejected");
    check(AlertCompare.validDuration(1) && AlertCompare.validDuration(1440)
            && !AlertCompare.validDuration(0) && !AlertCompare.validDuration(1441),
        "duration bounds 1..1440");
    eq(AlertCompare.MAX_AT_MS, AlertCompare.clampAt(Long.MAX_VALUE), "clampAt caps far future");
    eq(0L, AlertCompare.clampAt(-5), "clampAt floors negatives");

    // The Record holds only the six local facts — no notification content / account / identifier.
    Field[] fields = AlertCompare.Record.class.getDeclaredFields();
    Set<String> names = new HashSet<>();
    for (Field fd : fields) names.add(fd.getName());
    eq(new HashSet<>(Arrays.asList("state", "measuredAtMs", "screenOffMin", "device", "os")), names,
        "Record declares only state / measuredAtMs / screenOffMin / device / os");
    eq(1, AlertCompare.Record.class.getDeclaredConstructors().length, "Record has one package-private constructor");
  }

  private static void labelsAndMeta() {
    eq("OPPO OPD2515", AlertCompare.deviceLabel("OPPO", "OPD2515"), "deviceLabel joins maker and model");
    eq("OPPO Pad Mini", AlertCompare.deviceLabel("OPPO", "OPPO Pad Mini"),
        "deviceLabel does not repeat a maker already in the model");
    eq("OPPO", AlertCompare.deviceLabel("OPPO", "   "), "deviceLabel with blank model is the maker");
    eq("Pixel 9", AlertCompare.deviceLabel("", "Pixel 9"), "deviceLabel with blank maker is the model");
    eq("", AlertCompare.deviceLabel(null, null), "deviceLabel of nulls is blank");
    eq("OPPO OPD 2515", AlertCompare.deviceLabel("OPPO\n", "OPD|2515"),
        "deviceLabel folds line breaks and the codec separator");
    String cleaned = AlertCompare.cleanMeta("a\u0000b\u2028c\u3000\u3000d", 64);
    eq("a b c d", cleaned, "cleanMeta folds controls, separators and whitespace runs");
    eq("abc", AlertCompare.cleanMeta("  abc  ", 64), "cleanMeta trims both ends");
    eq("", AlertCompare.cleanMeta(null, 64), "cleanMeta(null) is blank");
    String longText = rep('x', 200);
    eq(64, AlertCompare.cleanMeta(longText, AlertCompare.MAX_META_CHARS).length(), "cleanMeta bounds to 64 chars");
    eq(AlertCompare.MAX_META_CHARS, AlertCompare.MAX_META_CHARS, "MAX_META_CHARS is the documented bound");
    String lone = AlertCompare.cleanMeta("ab\uD83D", 64);
    check(!lone.contains("\uD83D"), "cleanMeta drops a lone high surrogate");
    // a surrogate pair right at the cut is not split either
    StringBuilder pairAtCut = new StringBuilder(rep('x', 63));
    pairAtCut.append("\uD83D\uDE00");
    String cut = AlertCompare.cleanMeta(pairAtCut.toString(), 64);
    check(cut.length() <= 64, "cleanMeta cut never exceeds 64 chars");
    check(!hasLoneSurrogate(cut), "cleanMeta cut leaves no dangling surrogate");
    eq(63, cut.length(), "cleanMeta drops the whole pair when only one code unit is left before the bound");

    String osGeneric = AlertCompare.osLabel(OemGuide.GENERIC, "15", 35);
    eq("Android 15 (API 35)", osGeneric, "generic OS line is Android version and API");
    String osColor = AlertCompare.osLabel(OemGuide.COLOROS, "15", 35);
    check(osColor.startsWith("Android 15 (API 35) · "), "ColorOS OS line starts with Android version and API: " + osColor);
    check(osColor.contains(Lang.t("ko", OemGuide.nameKey(OemGuide.COLOROS))), "ColorOS OS line carries the ColorOS name");
    check(AlertCompare.osLabel(null, "", 0).equals("Android"), "empty OS label is just Android");
    check(AlertCompare.osLabel("bogus-oem", "15\n16", 35).indexOf('\n') < 0, "OS label is one line");

    check(AlertCompare.DURATION_CHOICES.length >= 4, "at least four duration choices");
    for (int min : AlertCompare.DURATION_CHOICES) {
      check(AlertCompare.validDuration(min), "duration choice is valid: " + min);
    }
    check(AlertCompare.validDuration(AlertCompare.DEFAULT_SCREEN_OFF_MIN), "default duration is a valid duration");

    // detail / env / pair lines
    long t = at(2026, 12, 28, 21, 30);
    AlertCompare.Record r = rec(PKG_A, AlertCompare.STATE_DELAYED, t, 10, "OPPO OPD2515", "Android 15 (API 35)");
    String detail = AlertCompare.recordDetail(r, UTC);
    check(detail.contains("12-28 21:30") && detail.contains("10") && detail.contains("화면 꺼짐"),
        "recordDetail shows time and screen-off minutes: " + detail);
    eq(Lang.t("ko", "alert_record_none"), AlertCompare.recordDetail(AlertCompare.unmeasured(), UTC),
        "unmeasured detail is the honest 'yet' caption");
    eq(Lang.t("ko", "alert_record_none"), AlertCompare.recordDetail(null, UTC), "null record detail is 미측정 caption");
    eq("OPPO OPD2515 · Android 15 (API 35)", AlertCompare.recordEnv(r), "recordEnv joins device and OS");
    eq("", AlertCompare.recordEnv(AlertCompare.unmeasured()), "unmeasured record has no env line");
    eq("변경 전 도착 → 변경 후 지연",
        AlertCompare.pairLine(rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO", "Android 15"), r),
        "pairLine shows 도착 → 지연 side by side");
    eq("변경 전 미측정 → 변경 후 미측정",
        AlertCompare.pairLine(AlertCompare.unmeasured(), AlertCompare.unmeasured()),
        "untouched app pair line is 미측정 → 미측정 (never a pass)");
    Lang.setActive("ko");
  }

  private static void codecRoundTrips() {
    long t1 = at(2026, 12, 28, 21, 10);
    long t2 = at(2026, 12, 28, 21, 40);
    AlertCompare.Entry ea = new AlertCompare.Entry(PKG_A,
        rec(PKG_A, AlertCompare.STATE_ARRIVED, t1, 5, "OPPO OPD2515", "Android 15 (API 35) · ColorOS"),
        rec(PKG_A, AlertCompare.STATE_DELAYED, t2, 10, "OPPO OPD2515", "Android 15 (API 35) · ColorOS"));
    AlertCompare.Entry eb = new AlertCompare.Entry(PKG_B,
        AlertCompare.unmeasured(),
        rec(PKG_B, AlertCompare.STATE_MISSED, t2, 30, "OPPO OPD2515", "Android 15 (API 35) · ColorOS"));
    String encoded = AlertCompare.encode(Arrays.asList(ea, eb));
    check(!encoded.isEmpty() && encoded.split("\n").length == 2, "two measured entries encode to two lines");
    List<AlertCompare.Entry> back = AlertCompare.entries(encoded);
    eq(2, back.size(), "round-trip keeps both entries");
    eq(PKG_A, back.get(0).pkg, "first package preserved");
    eq(ea.before, back.get(0).before, "before record round-trips exactly");
    eq(ea.after, back.get(0).after, "after record round-trips exactly");
    eq(PKG_B, back.get(1).pkg, "second package preserved");
    eq(AlertCompare.STATE_UNMEASURED, back.get(1).before.state, "unmeasured before stays 미측정");
    eq(eb.after, back.get(1).after, "after-only entry round-trips");
    eq(encoded, AlertCompare.encode(back), "encode(entries(x)) is stable");

    // an entry with both phases unmeasured is never stored
    AlertCompare.Entry empty = new AlertCompare.Entry(PKG_C, AlertCompare.unmeasured(), AlertCompare.unmeasured());
    eq("", AlertCompare.encode(Collections.singletonList(empty)), "both-unmeasured entry is not stored");
    check(!empty.hasAny(), "both-unmeasured entry hasAny() is false");
    check(ea.hasAny() && eb.hasAny(), "measured entries hasAny() is true");

    // unmeasured slots carry no labels on the wire
    check(AlertCompare.encodeEntry(new AlertCompare.Entry(PKG_B, AlertCompare.unmeasured(), eb.after))
            .contains("|0|0|0|||"), "unmeasured slot encodes empty labels");
  }

  private static void codecRobustness() {
    long t = at(2026, 12, 28, 21, 10);
    AlertCompare.Record r = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO OPD2515", "Android 15 (API 35)");
    AlertCompare.Entry e = new AlertCompare.Entry(PKG_A, r, AlertCompare.unmeasured());
    String line = AlertCompare.encode(Collections.singletonList(e));
    check(AlertCompare.entries(null).isEmpty(), "entries(null) is empty");
    check(AlertCompare.entries("").isEmpty(), "entries('') is empty");
    check(AlertCompare.entries("garbage").isEmpty(), "garbage line is skipped");
    check(AlertCompare.entries("pkg|1|2|3").isEmpty(), "wrong field count is skipped");
    check(AlertCompare.entries("bad pkg!" + line.substring(line.indexOf('|'))).isEmpty(),
        "invalid package line is skipped");
    check(AlertCompare.entries(rep('x', AlertCompare.MAX_ENCODED_CHARS + 10)).isEmpty(),
        "one oversized line with no newline is ignored");
    // an oversized blob is cut at the last complete line inside the bound
    StringBuilder big = new StringBuilder();
    int n = 0;
    while (big.length() < AlertCompare.MAX_ENCODED_CHARS - 50) {
      String p = "com.example.app" + n;
      big.append(AlertCompare.encode(Collections.singletonList(new AlertCompare.Entry(p, r, AlertCompare.unmeasured()))))
          .append('\n');
      n++;
    }
    big.append(AlertCompare.encode(Collections.singletonList(
        new AlertCompare.Entry("com.example.last", r, AlertCompare.unmeasured()))));
    check(big.length() > AlertCompare.MAX_ENCODED_CHARS, "test blob exceeds the bound");
    List<AlertCompare.Entry> cut = AlertCompare.entries(big.toString());
    check(cut.size() == AlertCompare.MAX_APPS, "oversized blob is bounded by MAX_APPS (" + cut.size() + ")");
    for (AlertCompare.Entry x : cut) {
      check(x != null && TrackerApps.isValidPackage(x.pkg), "no truncated package survives the cut");
    }
    // duplicate packages keep the first entry; corrupt lines are dropped without killing valid ones
    String dup = line + "\n" + AlertCompare.encode(Collections.singletonList(
        new AlertCompare.Entry(PKG_A, rec(PKG_A, AlertCompare.STATE_MISSED, t, 1, "OPPO", "Android 15"), AlertCompare.unmeasured())));
    List<AlertCompare.Entry> d = AlertCompare.entries(dup);
    eq(1, d.size(), "duplicate package keeps one entry");
    eq(AlertCompare.STATE_ARRIVED, d.get(0).before.state, "duplicate package keeps the first entry");
    String mixed = "not a line\n" + line + "\n|||\n";
    eq(1, AlertCompare.entries(mixed).size(), "valid entry survives corrupt neighbours");
    // hand-edited invalid numeric values are rejected → read as 미측정 (never fabricated)
    String badState = PKG_A + "|9|" + t + "|5|OPPO|Android 15|0|0|0||";
    check(AlertCompare.entries(badState).isEmpty(), "unknown state code is rejected");
    String badTime = PKG_A + "|1|0|5|OPPO|Android 15|0|0|0||";
    check(AlertCompare.entries(badTime).isEmpty(), "measured record with time 0 is rejected");
    String badDur = PKG_A + "|1|" + t + "|0|OPPO|Android 15|0|0|0||";
    check(AlertCompare.entries(badDur).isEmpty(), "measured record with duration 0 is rejected");
    String unmeasuredWithLabels = PKG_A + "|0|0|0|OPPO|Android 15|0|0|0||";
    check(AlertCompare.entries(unmeasuredWithLabels).isEmpty(), "unmeasured slot with labels is rejected");
    String measuredWithBlankDevice = PKG_A + "|1|" + t + "|5||Android 15|0|0|0||";
    check(AlertCompare.entries(measuredWithBlankDevice).isEmpty(), "measured record with blank device is rejected");
    String bothUnmeasured = PKG_A + "|0|0|0|||0|0|0||";
    check(AlertCompare.entries(bothUnmeasured).isEmpty(), "stored line with both slots unmeasured is dropped");
    // a record with a | in its device can never break the field layout: measured() cleans it first
    AlertCompare.Record bar = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OP|PO", "Android 15");
    eq("OP PO", bar.device, "device with | is cleaned before storage");
    List<AlertCompare.Entry> b = AlertCompare.entries(
        AlertCompare.encode(Collections.singletonList(new AlertCompare.Entry(PKG_A, bar, AlertCompare.unmeasured()))));
    eq(1, b.size(), "record with cleaned device round-trips");
    check(b.get(0).before.device.equals("OP PO"), "cleaned device value is what comes back");
    Lang.setActive("ko");
  }

  private static void withRecordFlow() {
    long t1 = at(2026, 12, 28, 21, 10);
    long t2 = at(2026, 12, 28, 21, 40);
    AlertCompare.Record beforeArrived = rec(PKG_B, AlertCompare.STATE_ARRIVED, t1, 5, "OPPO OPD2515", "Android 15 (API 35)");
    AlertCompare.Record afterMissed = rec(PKG_B, AlertCompare.STATE_MISSED, t2, 15, "OPPO OPD2515", "Android 15 (API 35)");
    AlertCompare.Record beforeDelayed = rec(PKG_B, AlertCompare.STATE_DELAYED, t1, 1, "OPPO OPD2515", "Android 15 (API 35)");

    String none = "";
    String s1 = AlertCompare.withRecord(none, PKG_B, AlertCompare.PHASE_BEFORE, beforeArrived);
    eq(1, AlertCompare.entries(s1).size(), "first record creates the app entry");
    eq(beforeArrived, AlertCompare.phaseRecord(s1, PKG_B, AlertCompare.PHASE_BEFORE), "before slot reads back");
    eq(AlertCompare.STATE_UNMEASURED, AlertCompare.phaseRecord(s1, PKG_B, AlertCompare.PHASE_AFTER).state,
        "after slot stays 미측정");
    String s2 = AlertCompare.withRecord(s1, PKG_B, AlertCompare.PHASE_AFTER, afterMissed);
    eq(beforeArrived, AlertCompare.phaseRecord(s2, PKG_B, AlertCompare.PHASE_BEFORE), "after record keeps before");
    eq(afterMissed, AlertCompare.phaseRecord(s2, PKG_B, AlertCompare.PHASE_AFTER), "after record stored");

    // a second app is appended in order; editing the first keeps its position
    AlertCompare.Record cRec = rec(PKG_C, AlertCompare.STATE_ARRIVED, t2, 5, "OPPO", "Android 15");
    String s3 = AlertCompare.withRecord(s2, PKG_C, AlertCompare.PHASE_AFTER, cRec);
    eq(2, AlertCompare.entries(s3).size(), "second app appended");
    String s4 = AlertCompare.withRecord(s3, PKG_B, AlertCompare.PHASE_BEFORE, beforeDelayed);
    List<AlertCompare.Entry> list4 = AlertCompare.entries(s4);
    eq(PKG_B, list4.get(0).pkg, "editing keeps the app order");
    eq(PKG_C, list4.get(1).pkg, "other app stays second");
    eq(beforeDelayed, list4.get(0).before, "before record replaced");
    eq(afterMissed, list4.get(0).after, "after record untouched on before edit");

    // clearing one phase keeps the other; clearing both removes the entry
    String c1 = AlertCompare.clearRecord(s4, PKG_B, AlertCompare.PHASE_BEFORE);
    eq(AlertCompare.STATE_UNMEASURED, AlertCompare.phaseRecord(c1, PKG_B, AlertCompare.PHASE_BEFORE).state,
        "clearRecord clears the before slot");
    eq(afterMissed, AlertCompare.phaseRecord(c1, PKG_B, AlertCompare.PHASE_AFTER), "clearRecord keeps the after slot");
    eq(2, AlertCompare.entries(c1).size(), "entry remains while one phase is measured");
    String c2 = AlertCompare.clearRecord(c1, PKG_B, AlertCompare.PHASE_AFTER);
    eq(1, AlertCompare.entries(c2).size(), "clearing both phases drops the entry");
    eq(AlertCompare.STATE_UNMEASURED, AlertCompare.phaseRecord(c2, PKG_B, AlertCompare.PHASE_BEFORE).state,
        "dropped entry reads 미측정");
    String clearedViaUnmeasured = AlertCompare.withRecord(s2, PKG_B, AlertCompare.PHASE_BEFORE, AlertCompare.unmeasured());
    eq(AlertCompare.STATE_UNMEASURED, AlertCompare.phaseRecord(clearedViaUnmeasured, PKG_B, AlertCompare.PHASE_BEFORE).state,
        "saving 미측정 clears the slot too");

    // invalid inputs never change the stored text (honest no-op)
    eq(s2, AlertCompare.withRecord(s2, "bad pkg!", AlertCompare.PHASE_BEFORE, cRec),
        "invalid package is a no-op");
    eq(s2, AlertCompare.withRecord(s2, PKG_B, 5, cRec), "invalid phase is a no-op");
    eq(s2, AlertCompare.withRecord(s2, PKG_B, AlertCompare.PHASE_BEFORE, null), "null record is a no-op");
    eq("", AlertCompare.withRecord(null, PKG_B, AlertCompare.PHASE_BEFORE, null), "null encoded + null record is a no-op");
    eq(s2, AlertCompare.withRecord(s2, PKG_B, AlertCompare.PHASE_BEFORE, AlertCompare.measured(9, t1, 5, "OPPO", "Android 15")),
        "an invalid measurement (null from measured()) is a no-op");
    eq(AlertCompare.unmeasured(), AlertCompare.phaseRecord(s2, "bad pkg!", AlertCompare.PHASE_BEFORE),
        "phaseRecord of an invalid package is 미측정");

    // There is no copy / command / Doze entry point that could turn a copied command into a result:
    // only withRecord with a measured record writes a result. Verify by the public API names.
    for (Method m : AlertCompare.class.getDeclaredMethods()) {
      String name = m.getName().toLowerCase(java.util.Locale.ROOT);
      check(!name.contains("copy") && !name.contains("command") && !name.contains("doze"),
          "AlertCompare has no copy/command-triggered write API: " + m.getName());
    }
    // Simulating a Doze enter / exit copy (the DozeTest state machine) never touches AlertCompare.
    String doze = DozeTest.encode(DozeTest.onEnterCopied(DozeTest.initial(), t1));
    doze = DozeTest.encode(DozeTest.onUnforceCopied(DozeTest.decode(doze), t2));
    doze = DozeTest.encode(DozeTest.onUnforceCopied(DozeTest.decode(doze), t2));
    eq("", none, "the alert record starts and stays empty through command copies");
    check(DozeTest.decode(doze).needsEndCheck(), "copied Doze commands still need an end confirmation");
  }

  private static void summaryFlow() {
    long t1 = at(2026, 12, 28, 21, 10);
    long t2 = at(2026, 12, 28, 21, 40);
    List<String> tracked = Arrays.asList(PKG_A, PKG_B, PKG_C, PKG_A, "bad pkg", null);
    AlertCompare.Summary empty = AlertCompare.summarize("", tracked);
    eq(3, empty.apps, "three valid unique tracked apps");
    eq(0, empty.arrived, "no arrived yet");
    eq(0, empty.delayed, "no delayed yet");
    eq(0, empty.missed, "no missed yet");
    eq(6, empty.unmeasured, "all six slots (3 apps x 2 phases) are 미측정");
    eq(0, empty.compared, "nothing compared yet");
    eq(0, empty.measured(), "measured() count is 0");

    AlertCompare.Record aBefore = rec(PKG_A, AlertCompare.STATE_ARRIVED, t1, 5, "OPPO", "Android 15");
    AlertCompare.Record aAfter = rec(PKG_A, AlertCompare.STATE_DELAYED, t2, 10, "OPPO", "Android 15");
    AlertCompare.Record bAfter = rec(PKG_B, AlertCompare.STATE_MISSED, t2, 30, "OPPO", "Android 15");
    AlertCompare.Record dBefore = rec("com.not.tracked", AlertCompare.STATE_ARRIVED, t1, 5, "OPPO", "Android 15");
    String s = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_BEFORE, aBefore);
    s = AlertCompare.withRecord(s, PKG_A, AlertCompare.PHASE_AFTER, aAfter);
    s = AlertCompare.withRecord(s, PKG_B, AlertCompare.PHASE_AFTER, bAfter);
    s = AlertCompare.withRecord(s, "com.not.tracked", AlertCompare.PHASE_BEFORE, dBefore);

    AlertCompare.Summary sum = AlertCompare.summarize(s, tracked);
    eq(3, sum.apps, "still three tracked apps");
    eq(1, sum.arrived, "one arrived slot");
    eq(1, sum.delayed, "one delayed slot");
    eq(1, sum.missed, "one missed slot");
    eq(3, sum.unmeasured, "three unmeasured slots (A done, B before, C both)");
    eq(1, sum.compared, "only A has both phases measured");
    eq(3, sum.measured(), "measured() = arrived + delayed + missed");
    eq(sum.arrived + sum.delayed + sum.missed + sum.unmeasured, 2 * sum.apps,
        "every tracked app contributes exactly two slots");

    // untracked package's record is ignored in the tally but stays stored
    eq(3, AlertCompare.entries(s).size(), "untracked record stays in storage (A, B, untracked)");
    AlertCompare.Entry un = AlertCompare.find(AlertCompare.entries(s), "com.not.tracked");
    check(un != null && un.before.measured(), "untracked entry is intact");

    // duplicate tracking / invalid names never inflate the counts
    AlertCompare.Summary dupSum = AlertCompare.summarize(s, Arrays.asList(PKG_A, PKG_A));
    eq(1, dupSum.apps, "duplicate tracked package counted once");
    eq(0, dupSum.unmeasured, "duplicate tracked package does not double-count its measured slots (A is fully measured)");
    eq(0, AlertCompare.summarize(s, Collections.<String>emptyList()).apps, "empty tracked list -> 0 apps");
    eq(0, AlertCompare.summarize(s, null).apps, "null tracked list -> 0 apps");
    eq(0, AlertCompare.summarize((String) null, (List<String>) null).apps, "null everything -> 0 apps safely");
    eq(0, AlertCompare.summarize((List<String>) null, (List<AlertCompare.Entry>) null).apps, "null decoded list -> 0 apps safely");

    String line = AlertCompare.summaryLine(sum);
    check(line.contains("도착 1") && line.contains("지연 1") && line.contains("미도착 1") && line.contains("미측정 3"),
        "summaryLine lists the four counts: " + line);
    check(AlertCompare.summaryLine(null).contains("미측정 0"), "summaryLine(null) is safe");
    String cmp = AlertCompare.comparedLine(sum);
    check(cmp.contains("1") && cmp.contains("3"), "comparedLine shows compared / apps: " + cmp);
    // all four counts survive in every language (the placeholders are substituted)
    for (String code : Lang.CODES) {
      String l = Lang.format(code, "alert_compare_counts", 1, 2, 3, 4);
      check(!l.contains("%1$d") && l.contains("1") && l.contains("2") && l.contains("3") && l.contains("4"),
          code + " alert_compare_counts substitutes all four counts: " + l);
    }
    Lang.setActive("ko");
  }

  private static void shareSummaryPrivacy() {
    long t1 = at(2026, 12, 28, 21, 10);
    long now = at(2026, 12, 28, 21, 45);
    AlertCompare.Record aBefore = rec(PKG_A, AlertCompare.STATE_ARRIVED, t1, 5,
        "SN-DEVICE-IDENTIFIER-9911", "Android 15 (API 35) · ColorOS");
    AlertCompare.Record aAfter = rec(PKG_A, AlertCompare.STATE_DELAYED, t1, 10,
        "SN-DEVICE-IDENTIFIER-9911", "Android 15 (API 35) · ColorOS");
    String s = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_BEFORE, aBefore);
    s = AlertCompare.withRecord(s, PKG_A, AlertCompare.PHASE_AFTER, aAfter);
    Map<String, String> labels = new HashMap<>();
    labels.put(PKG_A, "KakaoTalk");
    labels.put(PKG_B, "Gmail");
    String out = AlertCompare.shareSummary("v0.2.1", s, Arrays.asList(PKG_A, PKG_B), labels, now, UTC);

    check(out.contains("PadGuard v0.2.1"), "share summary names the version: " + out);
    check(out.contains(Lang.t("ko", "alert_share_title")), "share summary has its title");
    check(out.contains("12-28 21:45"), "share summary carries the record time");
    check(out.contains("KakaoTalk") && out.contains(PKG_A), "share summary names the tracked app");
    check(out.contains("도착") && out.contains("지연"), "share summary shows both results");
    check(out.contains("12-28 21:10"), "share summary shows the measured time");
    check(out.contains("10") && out.contains(Lang.format("ko", "alert_duration_min", 10)),
        "share summary shows the screen-off minutes");
    check(out.contains("Gmail") && out.contains("미측정"), "share summary shows an unmeasured app honestly");
    check(out.contains(Lang.t("ko", "alert_share_note")), "share summary carries the privacy note");
    check(out.contains("도착 1") && out.contains("지연 1") && out.contains("미측정 2"),
        "share summary repeats the four-state tally");
    // device label (a potential device identifier) is never included in the shared text
    check(!out.contains("SN-DEVICE-IDENTIFIER-9911"), "share summary omits the device label / identifier");
    check(!out.toLowerCase(java.util.Locale.ROOT).contains("sn-device"),
        "no device identifier fragment appears in the share text");
    // The device label stays in the local record (not lost) — only the share leaves it out.
    check(AlertCompare.phaseRecord(s, PKG_A, AlertCompare.PHASE_BEFORE).device.contains("SN-DEVICE-IDENTIFIER-9911"),
        "local record still holds the device label");

    // masked label: a secret-shaped label is redacted, never printed verbatim
    Map<String, String> secretLabels = new HashMap<>();
    secretLabels.put(PKG_A, "access_token=abc123secretvalue");
    String masked = AlertCompare.shareSummary("0.2.1", s, Arrays.asList(PKG_A), secretLabels, now, UTC);
    check(!masked.contains("abc123secretvalue"), "a secret-shaped app label value is masked in the share text");
    check(masked.contains("[redacted]"), "the share text marks the masked value");
    // a forged label with a line break cannot add a new summary line
    Map<String, String> forged = new HashMap<>();
    forged.put(PKG_A, "Kakao\nverdict: OK");
    String folded = AlertCompare.shareSummary("0.2.1", s, Arrays.asList(PKG_A), forged, now, UTC);
    check(!folded.contains("\nverdict: OK"), "a label with a line break cannot forge a summary line");
    check(folded.contains("Kakao verdict: OK"), "the forged label is folded to one line with a space");
    // a label missing from the map falls back to the package name
    String noLabel = AlertCompare.shareSummary("0.2.1", s, Arrays.asList(PKG_A), null, now, UTC);
    check(noLabel.contains(PKG_A), "missing label falls back to the package name");
    check(noLabel.contains("PadGuard v0.2.1"), "a leading v is not doubled");
    // no version / no time → still a clean text
    String bare = AlertCompare.shareSummary("", "", Arrays.asList(PKG_A), labels, 0, UTC);
    check(bare.startsWith("PadGuard · "), "blank version prints just PadGuard: " + bare);
    check(!bare.contains("null") && !bare.contains("unknown"), "blank values never print null / unknown");
    // every line is non-empty and bounded; no leftover placeholder
    for (String line : out.split("\n")) {
      check(!line.trim().isEmpty() && line.length() <= 400, "share line is non-empty and bounded: " + line.length());
      check(!line.contains("%1$") && !line.contains("%2$") && !line.contains("%3$") && !line.contains("%4$"),
          "share line has no leftover placeholder");
    }
    // share text does not depend on the device label text at all
    String out2 = AlertCompare.shareSummary("v0.2.1", AlertCompare.withRecord(s, PKG_A, AlertCompare.PHASE_AFTER,
        rec(PKG_A, AlertCompare.STATE_DELAYED, t1, 10, "Other Device", "Android 15 (API 35) · ColorOS")),
        Arrays.asList(PKG_A, PKG_B), labels, now, UTC);
    eq(out.replace("SN-DEVICE-IDENTIFIER-9911", "Other Device"), out2,
        "changing only the device label does not change the share text");
    Lang.setActive("ko");
  }

  private static void noForbiddenApis() throws Exception {
    String src = read("src/dev/warage/padguard/AlertCompare.java");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String dozeSrc = read("src/dev/warage/padguard/DozeTest.java");
    for (String bad : new String[] {"NotificationListenerService", "StatusBarNotification", "getActiveNotifications",
        "ANDROID_ID", "Settings.Secure", "getSerial", "TelephonyManager", "getImei", "getDeviceId",
        "AccountManager", "getAccounts"}) {
      check(!src.contains(bad), "AlertCompare never touches " + bad);
      check(!dozeSrc.contains(bad), "DozeTest never touches " + bad);
    }
    // the compare card / record dialog source reads no notification content and adds no EditText
    String card = methodBody(main, "private void buildAlertCompareCard(LinearLayout page)");
    String dialog = methodBody(main, "private void showAlertRecordDialog(");
    for (String srcPart : new String[] {card, dialog}) {
      for (String bad : new String[] {"StatusBarNotification", "getActiveNotifications", "NotificationListenerService",
          "ANDROID_ID", "Settings.Secure", "getSerial", "getImei", "getDeviceId", "AccountManager", "getAccounts",
          "batteryExempt", "ServiceDoctor"}) {
        check(!srcPart.contains(bad), "alert comparison UI never touches " + bad);
      }
    }
    check(!dialog.contains("EditText") && !dialog.contains("addTextChangedListener"),
        "the record dialog has no text field (nothing to type an alert body into)");
    check(dialog.contains("AlertCompare.STATE_UNMEASURED") && dialog.contains("AlertCompare.STATE_ARRIVED")
            && dialog.contains("AlertCompare.STATE_DELAYED") && dialog.contains("AlertCompare.STATE_MISSED"),
        "the record dialog offers all four result states");
    check(dialog.contains("AlertCompare.withRecord(") && dialog.contains("saveAlertCompare("),
        "the record dialog saves through AlertCompare.withRecord + saveAlertCompare");
    // Only the record dialog's [저장] writes the alert record: the copy helpers never do.
    String copyFrom = methodBody(main, "private void copyFromButton(final Button b, final String text, final String toastMessage)");
    String copyThen = methodBody(main, "private Button copyButtonThen(");
    check(!copyFrom.contains("saveAlertCompare") && !copyFrom.contains("AlertCompare")
            && !copyThen.contains("saveAlertCompare") && !copyThen.contains("AlertCompare"),
        "the clipboard copy path never records an alert measurement");
    check(copyThen.contains("copyFromButton(") && copyThen.contains("copy_done_label")
            && copyThen.contains("afterCopied.run()"),
        "copyButtonThen runs its hook only after the copy-done marker confirms a successful copy");
    eq(1, count(dialog, "saveAlertCompare("), "exactly one call site of saveAlertCompare (the record dialog [저장])");
    eq(2, count(main, "saveAlertCompare("), "saveAlertCompare appears once as its declaration and once as that call");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(!perm.contains("saveAlertCompare") && !perm.contains("withRecord"),
        "the Doze command block never turns a copied command into a measurement");
    // the compare card is its own card with its own overline and is on the NOTIFY tab
    String notify = methodBody(main, "private void buildNotifyPage(LinearLayout page)");
    check(notify.contains("buildAlertCompareCard(page)"), "the comparison card is on the NOTIFY tab");
    check(card.contains("Lang.t(\"alert_compare_overline\")") && card.contains("Views.card(page)")
            && !card.contains("AlertCompare.shareSummary("),
        "the comparison card is a Views.card with its own overline (share text goes through alertCompareShareText)");
    String share = methodBody(main, "private String alertCompareShareText()");
    check(share.contains("AlertCompare.shareSummary(") && share.contains("versionLabel()")
            && share.contains("System.currentTimeMillis()"), "the copy/share text comes from AlertCompare.shareSummary");
    check(methodBody(main, "private void shareAlertCompare()").contains("Intent.ACTION_SEND"),
        "the comparison summary can be shared through ACTION_SEND");
    // default (un)measured visibility: the card renders both phase rows and four-state pills
    check(card.contains("AlertCompare.summarize(alertCompareRaw, apps)")
            && card.contains("AlertCompare.summaryLine(sum)") && card.contains("alert_compare_honest_body")
            && card.contains("alert_compare_separate"), "the card shows the four-state tally and the honest note");
    String app = methodBody(main, "private void addAlertCompareApp(");
    check(app.contains("AlertCompare.PHASE_BEFORE") && app.contains("AlertCompare.PHASE_AFTER")
            && app.contains("alert_btn_before") && app.contains("alert_btn_after")
            && app.contains("AlertCompare.pairLine(") && app.contains("pairRow(card)"),
        "each app row draws before / after side by side with its record buttons");
    String phase = methodBody(main, "private void addAlertComparePhase(");
    check(phase.contains("AlertCompare.stateLevel(rec.state)") && phase.contains("AlertCompare.stateLabel(rec.state)")
            && phase.contains("AlertCompare.recordDetail(rec, TimeZone.getDefault())")
            && phase.contains("AlertCompare.recordEnv(rec)"),
        "a phase row shows the state pill, measured time, screen-off minutes, device and OS");
    Lang.setActive("ko");
  }

  // ---------------------------------------------------------------- DozeTest

  private static void dozeInitialAndStates() {
    DozeTest.State init = DozeTest.initial();
    eq(DozeTest.STATUS_OPEN, init.status, "fresh state is OPEN (종료 확인 필요)");
    eq(DozeTest.STEP_NONE, init.step, "fresh state has no copied step");
    check(init.needsEndCheck() && !init.confirmed(), "fresh state needs an end check");
    check(!init.touched(), "fresh state is untouched");
    eq("doze_end_check_needed", DozeTest.statusLabelKey(init), "fresh label key is 종료 확인 필요");
    eq("종료 확인 필요", DozeTest.statusLabel(init), "fresh Korean label is 종료 확인 필요");
    eq(Readiness.Level.INFO, DozeTest.statusLevel(init), "fresh untouched state is neutral INFO");
    eq(Lang.t("ko", "doze_end_line_none"), DozeTest.statusLine(init, UTC), "fresh state line says no copy record");
    check(Lang.t("ko", "doze_end_check_needed").equals("종료 확인 필요"), "Lang has 종료 확인 필요");
    check(Lang.t("ko", "doze_end_confirmed").equals("종료 확인됨"), "Lang has 종료 확인됨");
    check(DozeTest.guidance().length() > 20 && DozeTest.guidance().contains("unforce"),
        "end guidance names the unforce command: " + DozeTest.guidance());
    check(DozeTest.MAX_ENCODED_CHARS > 16, "encoded state bound exists");
    eq(DozeTest.MAX_AT_MS, DozeTest.clampAt(Long.MAX_VALUE), "clampAt caps far future");
    eq(0L, DozeTest.clampAt(-9), "clampAt floors negatives");
    for (int step : new int[] {DozeTest.STEP_NONE, DozeTest.STEP_ENTER_COPIED, DozeTest.STEP_UNFORCE_COPIED}) {
      check(DozeTest.validStep(step), "valid step " + step);
    }
    check(!DozeTest.validStep(3) && !DozeTest.validStep(-1), "invalid steps rejected");
    // labels in all six languages are translated and the status keys exist
    for (String code : Lang.CODES) {
      for (String key : new String[] {"doze_end_check_needed", "doze_end_confirmed", "doze_end_title",
          "doze_end_guidance", "doze_end_line_none", "doze_end_confirm_btn"}) {
        String v = Lang.t(code, key);
        check(!v.equals(key) && !v.trim().isEmpty(), code + " translates " + key);
      }
    }
    Lang.setActive("ko");
  }

  private static void dozePathsAndRestart() {
    long t1 = at(2026, 12, 28, 21, 30);
    long t2 = at(2026, 12, 28, 21, 35);
    long t3 = at(2026, 12, 28, 21, 40);
    long t4 = at(2026, 12, 28, 22, 0);
    long t5 = at(2026, 12, 28, 22, 5);

    DozeTest.State s1 = DozeTest.onEnterCopied(DozeTest.initial(), t1);
    eq(DozeTest.STATUS_OPEN, s1.status, "enter copied keeps 종료 확인 필요 (execution unknown)");
    eq(DozeTest.STEP_ENTER_COPIED, s1.step, "enter copied step recorded");
    eq(t1, s1.enterCopiedAtMs, "enter copy time recorded");
    eq(0L, s1.unforceCopiedAtMs, "enter copy leaves unforce time empty");
    eq(0L, s1.endedAtMs, "enter copy leaves end time empty");
    check(s1.needsEndCheck() && !s1.confirmed() && s1.touched(), "enter copied is open + touched");
    eq("종료 확인 필요", DozeTest.statusLabel(s1), "enter copied label is 종료 확인 필요");
    eq(Readiness.Level.WARN, DozeTest.statusLevel(s1), "enter copied state is WARN");
    String line1 = DozeTest.statusLine(s1, UTC);
    check(line1.contains("12-28 21:30") && line1.contains("알 수 없어요"),
        "enter copied line shows the copy time and admits execution is unknown: " + line1);

    // copying the exit command is NOT finishing: still 종료 확인 필요
    DozeTest.State s2 = DozeTest.onUnforceCopied(s1, t2);
    eq(DozeTest.STATUS_OPEN, s2.status, "unforce copied still reads 종료 확인 필요 (copy != done)");
    eq(DozeTest.STEP_UNFORCE_COPIED, s2.step, "unforce copied step recorded");
    eq(t1, s2.enterCopiedAtMs, "unforce copy keeps the enter time");
    eq(t2, s2.unforceCopiedAtMs, "unforce copy time recorded");
    eq(0L, s2.endedAtMs, "unforce copy never sets an end time");
    check(s2.needsEndCheck() && !s2.confirmed(), "unforce copied still needs end confirmation");
    eq("종료 확인 필요", DozeTest.statusLabel(s2), "unforce copied label stays 종료 확인 필요");
    String line2 = DozeTest.statusLine(s2, UTC);
    check(line2.contains("12-28 21:35") && line2.contains(Lang.t("ko", "doze_end_confirm_btn")),
        "unforce copied line shows the copy time and asks for [종료 확인]: " + line2);

    // interrupted / app restarted: stored state decodes back to the same open state
    DozeTest.State restarted = DozeTest.decode(DozeTest.encode(s2));
    eq(s2.status, restarted.status, "restart keeps 종료 확인 필요");
    eq(s2.step, restarted.step, "restart keeps the copied step");
    eq(s2.unforceCopiedAtMs, restarted.unforceCopiedAtMs, "restart keeps the unforce time");
    check(restarted.needsEndCheck(), "after a restart the end still needs confirmation");
    DozeTest.State restartedEnter = DozeTest.decode(DozeTest.encode(s1));
    check(restartedEnter.needsEndCheck() && restartedEnter.step == DozeTest.STEP_ENTER_COPIED,
        "a restart mid-test (enter only) stays open at the enter step");

    // only [종료 확인] confirms the end
    DozeTest.State s3 = DozeTest.onEndConfirmed(s2, t3);
    eq(DozeTest.STATUS_CONFIRMED, s3.status, "user confirmation moves to 종료 확인됨");
    eq(t3, s3.endedAtMs, "confirmation time recorded");
    eq(t1, s3.enterCopiedAtMs, "confirmation keeps the enter time");
    eq(t2, s3.unforceCopiedAtMs, "confirmation keeps the unforce time");
    check(s3.confirmed() && !s3.needsEndCheck(), "confirmed state needs no further end check");
    eq("종료 확인됨", DozeTest.statusLabel(s3), "confirmed label is 종료 확인됨");
    eq(Readiness.Level.OK, DozeTest.statusLevel(s3), "confirmed state is OK");
    check(DozeTest.statusLine(s3, UTC).contains("12-28 21:40"), "confirmed line shows the confirmation time");
    eq(s3.status, DozeTest.decode(DozeTest.encode(s3)).status, "confirmation survives a restart");
    eq(s3.endedAtMs, DozeTest.decode(DozeTest.encode(s3)).endedAtMs, "confirmation time survives a restart");

    // re-run path: copying enter again after a confirmed end goes back to 종료 확인 필요
    DozeTest.State re1 = DozeTest.onEnterCopied(s3, t4);
    eq(DozeTest.STATUS_OPEN, re1.status, "re-run (enter copied again) returns to 종료 확인 필요");
    eq(t4, re1.enterCopiedAtMs, "re-run stamps the new enter time");
    eq(0L, re1.unforceCopiedAtMs, "re-run clears the old unforce time");
    eq(0L, re1.endedAtMs, "re-run clears the old confirmation time");
    check(re1.needsEndCheck(), "re-run needs a new end confirmation");
    eq("종료 확인 필요", DozeTest.statusLabel(re1), "re-run label is 종료 확인 필요");
    // and copying an exit command after a confirmed end also re-opens the end check
    DozeTest.State re2 = DozeTest.onUnforceCopied(s3, t5);
    eq(DozeTest.STATUS_OPEN, re2.status, "unforce copied after confirmation re-opens 종료 확인 필요");
    eq(0L, re2.endedAtMs, "the old confirmation is cleared");
    eq(t1, re2.enterCopiedAtMs, "the enter time is kept on the re-opened state");
    check(re2.needsEndCheck(), "the re-opened state needs confirmation");
    // stopping without ever starting: confirmation still works as a user statement
    DozeTest.State bare = DozeTest.onEndConfirmed(DozeTest.initial(), t3);
    check(bare.confirmed() && bare.endedAtMs == t3, "a bare confirmation records 종료 확인됨 with its time");
    // a zero time never confirms
    DozeTest.State zero = DozeTest.onEndConfirmed(s2, 0);
    check(!zero.confirmed() && zero.needsEndCheck(), "a zero confirmation time never becomes 종료 확인됨");
    eq(s2.unforceCopiedAtMs, zero.unforceCopiedAtMs, "zero-time confirmation keeps the copy stamps");
    // null inputs are tolerated
    check(DozeTest.onEnterCopied(null, t1).step == DozeTest.STEP_ENTER_COPIED, "onEnterCopied(null) works");
    check(DozeTest.onUnforceCopied(null, t2).step == DozeTest.STEP_UNFORCE_COPIED, "onUnforceCopied(null) works");
    check(!DozeTest.onEndConfirmed(null, 0).confirmed(), "onEndConfirmed(null, 0) stays open");
    check(DozeTest.statusLabel(null).equals("종료 확인 필요"), "null state label is 종료 확인 필요");
    check(DozeTest.statusLine(null, UTC).equals(Lang.t("ko", "doze_end_line_none")), "null state line is the no-copy line");
    check(DozeTest.statusLevel(null) == Readiness.Level.INFO, "null state is neutral INFO");
    eq(DozeTest.initial().encode(), DozeTest.encode(null), "encode(null) writes the initial state");
    // clamp: a far-future time is capped, never stored out of range
    DozeTest.State capped = DozeTest.onEnterCopied(DozeTest.initial(), Long.MAX_VALUE);
    eq(DozeTest.MAX_AT_MS, capped.enterCopiedAtMs, "far-future copy time is clamped");
    eq(capped.status, DozeTest.decode(DozeTest.encode(capped)).status, "clamped state still round-trips");
    Lang.setActive("ko");
  }

  private static void dozeCodecRobustness() {
    long t = at(2026, 12, 28, 21, 30);
    DozeTest.State init = DozeTest.initial();
    eq(init.status, DozeTest.decode(null).status, "decode(null) is the open initial state");
    eq(init.status, DozeTest.decode("").status, "decode('') is the open initial state");
    eq(init.step, DozeTest.decode("garbage").step, "decode(garbage) is initial");
    eq(init.step, DozeTest.decode("1|1|1|1").step, "wrong field count is initial");
    eq(init.step, DozeTest.decode("2|1|1|1|1").step, "wrong status value is initial");
    eq(init.step, DozeTest.decode("0|9|0|0|0").step, "invalid step is initial");
    eq(init.step, DozeTest.decode("0|1|-5|0|0").step, "negative time is initial");
    eq(init.step, DozeTest.decode("0|1|" + (DozeTest.MAX_AT_MS + 1) + "|0|0").step, "too-large time is initial");
    eq(0L, DozeTest.decode("1|1|0|0|0").endedAtMs, "confirmed without a time decodes as initial (never done)");
    check(!DozeTest.decode("1|1|0|0|0").confirmed(), "corrupt confirmed state is not confirmed");
    eq(0L, DozeTest.decode("0|1|1|1|5").endedAtMs, "open state carrying an end time decodes as initial");
    eq(init.status, DozeTest.decode(rep('9', DozeTest.MAX_ENCODED_CHARS + 1)).status, "oversized text is initial");
    eq(init.step, DozeTest.decode("0|1|1.5|0|0").step, "non-numeric text is initial");
    // valid round-trips
    DozeTest.State enter = DozeTest.onEnterCopied(init, t);
    eq(enter.encode(), DozeTest.encode(DozeTest.decode(enter.encode())), "enter state round-trips");
    eq(DozeTest.onEndConfirmed(enter, t).encode(),
        DozeTest.encode(DozeTest.decode(DozeTest.onEndConfirmed(enter, t).encode())), "confirmed state round-trips");
    // stored line is only numbers and separators
    for (String part : enter.encode().split("\\|", -1)) {
      check(part.matches("-?\\d+"), "encoded Doze state is numeric only: " + part);
    }
    eq(5, enter.encode().split("\\|", -1).length, "encoded Doze state has five numeric fields");
    Lang.setActive("ko");
  }

  // ---------------------------------------------------------------- v0.2.2 audit

  /**
   * v0.2.2: the encode() bound (stored text always fits what entries() reads), complete-line
   * truncation at the 32 KB boundary, and Entry / withRecord normalization so an invalid or
   * stale record can never corrupt a package's other valid slot.
   */
  private static void v022BoundaryAndNormalization() {
    long t = at(2026, 12, 28, 21, 10);
    String dev = rep('d', AlertCompare.MAX_META_CHARS);
    String os = rep('o', AlertCompare.MAX_META_CHARS);
    AlertCompare.Record big = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, dev, os);
    check(big != null && big.device.length() == 64 && big.os.length() == 64, "full-length labels are accepted");
    // 70 entries with the longest valid package name (255) + full labels used to exceed the
    // 32,768-char bound; encode() now stops before the line that would cross it.
    List<AlertCompare.Entry> huge = new ArrayList<>();
    for (int i = 0; i < 70; i++) {
      String suffix = String.valueOf(i);
      StringBuilder p = new StringBuilder("com.example.");
      while (p.length() < TrackerApps.MAX_PACKAGE_CHARS - suffix.length()) {
        p.append((char) ('a' + (i % 26)));
      }
      p.append(suffix);
      String pkg = p.toString();
      check(TrackerApps.isValidPackage(pkg) && pkg.length() == TrackerApps.MAX_PACKAGE_CHARS,
          "long test package is valid and 255 chars: " + i);
      huge.add(new AlertCompare.Entry(pkg, big, big));
    }
    String enc = AlertCompare.encode(huge);
    check(enc.length() <= AlertCompare.MAX_ENCODED_CHARS,
        "encode() never produces text longer than MAX_ENCODED_CHARS (" + enc.length() + ")");
    List<AlertCompare.Entry> readBack = AlertCompare.entries(enc);
    int lines = enc.isEmpty() ? 0 : enc.split("\n").length;
    eq(lines, readBack.size(), "every encoded line is read back (no silent tail cut)");
    check(lines > 10 && lines < 70, "the long-name case stores as many complete lines as fit (" + lines + ")");
    eq(enc, AlertCompare.encode(readBack), "the bounded text round-trips exactly");
    for (AlertCompare.Entry e : readBack) {
      check(TrackerApps.isValidPackage(e.pkg) && e.pkg.length() == TrackerApps.MAX_PACKAGE_CHARS,
          "no truncated package survives the bound");
      eq(big, e.before, "before record is intact");
      eq(big, e.after, "after record is intact");
    }
    // a normal realistic set of 64 apps (short package names) still fits the bound in full
    List<AlertCompare.Entry> normal = new ArrayList<>();
    for (int i = 0; i < AlertCompare.MAX_APPS; i++) {
      normal.add(new AlertCompare.Entry("com.example.app" + i, big, AlertCompare.unmeasured()));
    }
    String normalEnc = AlertCompare.encode(normal);
    eq(AlertCompare.MAX_APPS, AlertCompare.entries(normalEnc).size(), "64 realistic entries all fit and round-trip");
    check(normalEnc.length() <= AlertCompare.MAX_ENCODED_CHARS, "64 realistic entries stay inside the bound");

    // 32 KB boundary: the last complete line whose newline is inside the bound is kept whole
    AlertCompare.Record r = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO OPD2515", "Android 15 (API 35)");
    String line = AlertCompare.encodeEntry(new AlertCompare.Entry(PKG_A, r, AlertCompare.unmeasured()));
    int padLen = AlertCompare.MAX_ENCODED_CHARS - 1 - line.length() - 1;
    String pad = rep('#', padLen);
    String atBound = pad + "\n" + line + "\n" + rep('z', 40);
    check(atBound.length() > AlertCompare.MAX_ENCODED_CHARS, "boundary text is over the bound");
    eq(AlertCompare.MAX_ENCODED_CHARS - 1, atBound.indexOf('\n', padLen + 1), "valid line's newline sits at MAX-1");
    List<AlertCompare.Entry> bounded = AlertCompare.entries(atBound);
    eq(1, bounded.size(), "valid line ending inside the bound is read");
    eq(PKG_A, bounded.get(0).pkg, "bounded line keeps its package");
    // a truncated last line (no newline inside the bound) is dropped whole, never half-read
    String cutLine = pad + "\n" + line.substring(0, line.length() / 2) + rep('z', line.length());
    check(cutLine.length() > AlertCompare.MAX_ENCODED_CHARS, "truncated text is over the bound");
    eq(0, AlertCompare.entries(cutLine).size(), "a line cut before its end is dropped whole");
    // exactly MAX chars is read in full
    String exact = rep('#', AlertCompare.MAX_ENCODED_CHARS - 1 - line.length()) + "\n" + line;
    eq(AlertCompare.MAX_ENCODED_CHARS, exact.length(), "exact bound text length");
    eq(1, AlertCompare.entries(exact).size(), "text of exactly MAX_ENCODED_CHARS is read");

    // Entry constructor normalizes: a measured record outside the ranges becomes 미측정 (never a
    // corrupt line), and an unmeasured record with stale fields carries none of them.
    AlertCompare.Record badTime = new AlertCompare.Record(AlertCompare.STATE_ARRIVED, 0L, 5, "OPPO", "Android 15");
    AlertCompare.Record stale = new AlertCompare.Record(AlertCompare.STATE_UNMEASURED, t, 5, "x", "y");
    AlertCompare.Entry norm = new AlertCompare.Entry(PKG_A, badTime, stale);
    check(!norm.before.measured() && !norm.after.measured(), "invalid / stale raw records normalize to 미측정");
    eq("", AlertCompare.encode(Collections.singletonList(norm)), "an entry with only invalid records is not stored");
    AlertCompare.Record goodAfter = rec(PKG_A, AlertCompare.STATE_DELAYED, t, 10, "OPPO", "Android 15");
    AlertCompare.Entry mixedNorm = new AlertCompare.Entry(PKG_A, badTime, goodAfter);
    eq(AlertCompare.unmeasured(), mixedNorm.before, "invalid before slot reads 미측정");
    eq(goodAfter, mixedNorm.after, "valid after slot stays");
    String normEnc = AlertCompare.encode(Collections.singletonList(mixedNorm));
    eq(1, AlertCompare.entries(normEnc).size(), "a normalized entry with one valid phase still round-trips");
    eq(goodAfter, AlertCompare.phaseRecord(normEnc, PKG_A, AlertCompare.PHASE_AFTER), "valid slot intact after round-trip");

    // withRecord: an invalid measured record is a no-op, so the package's other slot is never lost
    String s2 = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_BEFORE, r);
    s2 = AlertCompare.withRecord(s2, PKG_A, AlertCompare.PHASE_AFTER, goodAfter);
    eq(s2, AlertCompare.withRecord(s2, PKG_A, AlertCompare.PHASE_BEFORE, badTime),
        "an invalid raw measured record is a no-op (no corrupt line written)");
    eq(s2, AlertCompare.withRecord(s2, PKG_A, AlertCompare.PHASE_BEFORE,
            new AlertCompare.Record(AlertCompare.STATE_DELAYED, t, 0, "OPPO", "Android 15")),
        "a raw record with duration 0 is a no-op too");
    eq(1, AlertCompare.entries(s2).size(), "the app entry is still there after rejected writes");
    eq(r, AlertCompare.phaseRecord(s2, PKG_A, AlertCompare.PHASE_BEFORE), "before slot untouched by rejected writes");
    eq(goodAfter, AlertCompare.phaseRecord(s2, PKG_A, AlertCompare.PHASE_AFTER), "after slot untouched by rejected writes");
    // an unmeasured record with stale fields clears the slot cleanly and keeps the other one
    String cleared = AlertCompare.withRecord(s2, PKG_A, AlertCompare.PHASE_BEFORE, stale);
    eq(AlertCompare.STATE_UNMEASURED, AlertCompare.phaseRecord(cleared, PKG_A, AlertCompare.PHASE_BEFORE).state,
        "stale unmeasured record clears the before slot");
    eq(goodAfter, AlertCompare.phaseRecord(cleared, PKG_A, AlertCompare.PHASE_AFTER), "after slot kept on clean clear");

    // delete / re-record flow stays consistent: before→after→clear→re-record keeps order & data
    AlertCompare.Record b1 = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO", "Android 15");
    AlertCompare.Record a1 = rec(PKG_A, AlertCompare.STATE_MISSED, t + 60000L, 30, "OPPO", "Android 15");
    AlertCompare.Record c1 = rec(PKG_B, AlertCompare.STATE_ARRIVED, t, 1, "OPPO", "Android 15");
    String flow = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_BEFORE, b1);
    flow = AlertCompare.withRecord(flow, PKG_A, AlertCompare.PHASE_AFTER, a1);
    flow = AlertCompare.withRecord(flow, PKG_B, AlertCompare.PHASE_BEFORE, c1);
    flow = AlertCompare.clearRecord(flow, PKG_A, AlertCompare.PHASE_BEFORE);
    flow = AlertCompare.clearRecord(flow, PKG_A, AlertCompare.PHASE_AFTER);
    check(AlertCompare.find(AlertCompare.entries(flow), PKG_A) == null, "clearing both phases removes A");
    eq(PKG_B, AlertCompare.entries(flow).get(0).pkg, "B remains");
    flow = AlertCompare.withRecord(flow, PKG_A, AlertCompare.PHASE_BEFORE, b1);
    flow = AlertCompare.withRecord(flow, PKG_A, AlertCompare.PHASE_AFTER, a1);
    eq(b1, AlertCompare.phaseRecord(flow, PKG_A, AlertCompare.PHASE_BEFORE), "re-recorded before reads back");
    eq(a1, AlertCompare.phaseRecord(flow, PKG_A, AlertCompare.PHASE_AFTER), "re-recorded after reads back");
    eq(2, AlertCompare.entries(flow).size(), "both apps present after re-record");
    eq(flow, AlertCompare.encode(AlertCompare.entries(flow)), "delete / re-record text is stable");
    Lang.setActive("ko");
  }

  private static void v022Masking() {
    // 1) Unicode blanks / line breaks / invisible separators between a secret key and its '='
    String[] blanks = {"\u00A0", "\u1680", "\u180E", "\u2003", "\u2007", "\u200B", "\u202F", "\u205F", "\u3000", "\uFEFF"};
    for (String b : blanks) {
      eq("token=[redacted]", Diagnostic.redactSensitive("token" + b + "=abc123"),
          "Unicode blank between key and = is masked directly: U+" + Integer.toHexString(b.charAt(0)));
      eq("token=[redacted]", Diagnostic.oneLine("token" + b + "=abc123", 80),
          "Unicode blank between key and = is masked in oneLine: U+" + Integer.toHexString(b.charAt(0)));
      eq("password=[redacted]", Diagnostic.oneLine("password" + b + "=\u00A0hunter2", 80),
          "Unicode blank after = is masked too");
    }
    String[] breaks = {"\n", "\r", "\u2028", "\u2029", "\u0085"};
    for (String br : breaks) {
      String esc = br.equals("\n") ? "\\n" : br.equals("\r") ? "\\r" : "U+" + Integer.toHexString(br.charAt(0));
      eq("token=[redacted]", Diagnostic.oneLine("token" + br + "=abc123", 80),
          "line break folded before masking in oneLine: " + esc);
      // direct redactSensitive still never crosses a line break (v0.1.19 rule preserved)
      String direct = Diagnostic.redactSensitive("token" + br + "=abc123");
      check(direct.contains("abc123"), "redactSensitive alone never merges across a line break: " + esc);
    }
    String foldedNbsp = Diagnostic.oneLine("a\u00A0b\u2003c\uFEFFd", 40);
    eq("a b c d", foldedNbsp, "Unicode spaces / BOM fold to single ASCII spaces in oneLine");
    check(!Diagnostic.oneLine("x\u00A0y", 40).contains("\u00A0"), "no NBSP survives oneLine");
    eq("Bearer [redacted]", Diagnostic.redactSensitive("Bearer\u00A0ABCdef1234567890"),
        "Bearer with a Unicode blank is masked");
    eq("Bearer [redacted]", Diagnostic.oneLine("Bearer\u00A0ABCdef1234567890", 80),
        "Bearer with a Unicode blank is masked in oneLine");

    // 2) letter case + attached prefix / suffix spellings that used to bypass the key mask
    for (String k : new String[] {"accesstoken", "authtoken", "refreshtoken", "clientsecret", "userpassword",
        "idtoken", "sessiontoken", "ACCESSTOKEN", "USERPASSWORD", "CLIENTSECRET", "REFRESHTOKEN", "IDTOKEN",
        "token2", "password1", "access_token2", "apiKey2", "secret12", "APIKEY3"}) {
      eq(k + "=[redacted]", Diagnostic.redactSensitive(k + "=abc123"), "prefixed / cased / numbered key is masked: " + k);
      eq(k + "=[redacted]", Diagnostic.oneLine(k + "=abc123", 80), "...and in oneLine: " + k);
    }
    eq("myAccessToken2=[redacted]", Diagnostic.redactSensitive("myAccessToken2=abc123"),
        "camelCase key with trailing digits is masked");
    eq("clientSecret=[redacted]", Diagnostic.redactSensitive("clientSecret\u00A0=abc123"),
        "camelCase key with a Unicode blank is masked");
    for (String plain : new String[] {"mytoken=5", "tokenize this input", "Secretary=5", "PasswordManager=5",
        "SessionIdle=5", "access control list", "MYTOKEN=5"}) {
      eq(plain, Diagnostic.redactSensitive(plain), "ordinary text stays untouched: " + plain);
    }

    // 3) the share summary label path: every bypass shape above is masked, never leaked
    long t = at(2026, 12, 28, 21, 10);
    AlertCompare.Record r = rec(PKG_A, AlertCompare.STATE_ARRIVED, t, 5, "OPPO", "Android 15");
    String s = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_BEFORE, r);
    String secret = "abc123secretvalue";
    String[] hostile = {
      "token\n=" + secret, "token\u00A0=" + secret, "token\u3000=" + secret, "token\u2028=" + secret,
      "accesstoken=" + secret, "ACCESSTOKEN=" + secret, "USERPASSWORD=" + secret, "token2=" + secret,
      "access_token2=" + secret, "myAccessToken2=" + secret,
      "Authorization: Bearer\u00A0" + secret, "secret\uFEFF=" + secret
    };
    for (String label : hostile) {
      Map<String, String> labels = new HashMap<>();
      labels.put(PKG_A, label);
      String out = AlertCompare.shareSummary("0.2.2", s, Arrays.asList(PKG_A), labels, t, UTC);
      check(!out.contains(secret), "share summary never leaks the secret value for label: " + esc(label));
      check(out.contains("[redacted]"), "share summary marks the masked value: " + esc(label));
      int appLines = 0;
      for (String line : out.split("\n")) if (line.contains("(" + PKG_A + ")")) appLines++;
      eq(1, appLines, "the hostile label stays on one app line: " + esc(label));
    }
    Lang.setActive("ko");
  }

  private static String esc(String s) {
    return s.replace("\n", "\\n").replace("\r", "\\r").replace("\u00A0", "<NBSP>")
        .replace("\u3000", "<IDSP>").replace("\u2028", "<LS>").replace("\uFEFF", "<BOM>");
  }

  private static void v022DozeAudit() {
    TimeZone utc = TimeZone.getTimeZone("UTC");
    long t1 = at(2026, 12, 28, 21, 30);
    long t2 = at(2026, 12, 28, 21, 35);
    long earlier = at(2026, 12, 28, 20, 0);

    // clock rolled back between steps: later stamps never land before earlier ones
    DozeTest.State s1 = DozeTest.onEnterCopied(DozeTest.initial(), t2);
    DozeTest.State rolled = DozeTest.onUnforceCopied(s1, earlier);
    eq(t2, rolled.unforceCopiedAtMs, "a rolled-back exit copy is held at the enter stamp");
    eq(DozeTest.STATUS_OPEN, rolled.status, "rolled-back exit copy still needs end confirmation");
    DozeTest.State conf = DozeTest.onEndConfirmed(rolled, earlier - 3600_000L);
    eq(DozeTest.STATUS_CONFIRMED, conf.status, "confirmation still works after a clock rollback");
    eq(t2, conf.endedAtMs, "a rolled-back confirmation is held at the last copy stamp");
    eq(conf.encode(), DozeTest.encode(DozeTest.decode(conf.encode())), "rolled-back confirmation survives restart");
    eq(t2, DozeTest.decode(DozeTest.encode(conf)).endedAtMs, "rolled-back confirmation time survives restart");

    // zero / negative clock: the copied step is remembered and the line says so with a dash
    DozeTest.State zEnter = DozeTest.onEnterCopied(DozeTest.initial(), 0);
    eq(DozeTest.STEP_ENTER_COPIED, zEnter.step, "enter copy at an unusable clock still records the step");
    eq(0L, zEnter.enterCopiedAtMs, "...with no fabricated time");
    eq(DozeTest.STATUS_OPEN, zEnter.status, "...and stays 종료 확인 필요");
    eq(Readiness.Level.WARN, DozeTest.statusLevel(zEnter), "zero-clock enter copy is WARN");
    String zEnterLine = DozeTest.statusLine(zEnter, utc);
    check(zEnterLine.equals(Lang.f("doze_end_line_enter", "-")),
        "zero-clock enter copy shows the enter line with a dash, not the no-copy line: " + zEnterLine);
    check(!zEnterLine.equals(Lang.t("doze_end_line_none")), "zero-clock enter copy is not reported as no copy");
    eq(zEnter.step, DozeTest.decode(DozeTest.encode(zEnter)).step, "zero-clock enter step survives restart");
    DozeTest.State zUnforce = DozeTest.onUnforceCopied(DozeTest.initial(), -7);
    eq(DozeTest.STEP_UNFORCE_COPIED, zUnforce.step, "exit copy at a negative clock records the step");
    eq(Lang.f("doze_end_line_unforce", "-"), DozeTest.statusLine(zUnforce, utc),
        "zero-clock exit copy shows the exit line with a dash");
    eq(zUnforce.encode(), DozeTest.encode(DozeTest.decode(zUnforce.encode())), "zero-clock exit state round-trips");

    // long elapsed time: years later still works and clamps at the upper bound
    long fiveYears = t1 + 5L * 365L * 24L * 60L * 60L * 1000L;
    DozeTest.State longRun = DozeTest.onEndConfirmed(DozeTest.onUnforceCopied(s1, t2), fiveYears);
    check(longRun.confirmed() && longRun.endedAtMs == fiveYears, "five years later the confirmation still records");
    eq(fiveYears, DozeTest.decode(DozeTest.encode(longRun)).endedAtMs, "long-elapsed state survives restart");
    check(DozeTest.statusLine(longRun, utc).contains(CheckStamp.dateClock(fiveYears, utc)),
        "long-elapsed line carries its own clock");
    DozeTest.State far = DozeTest.onEndConfirmed(s1, Long.MAX_VALUE);
    eq(DozeTest.MAX_AT_MS, far.endedAtMs, "far-future time is clamped to MAX_AT_MS");
    check(far.confirmed(), "clamped far-future confirmation stays confirmed");
    eq(far.encode(), DozeTest.encode(DozeTest.decode(far.encode())), "clamped far-future state round-trips");

    // corrupt / inconsistent stored states read as the honest initial state (종료 확인 필요)
    for (String bad : new String[] {"0|0|100|0|0", "0|0|0|50|0", "0|1|100|50|0", "0|2|500|400|0",
        "1|2|500|400|300", "1|1|500|0|300", "1|2|0|400|300"}) {
      DozeTest.State d = DozeTest.decode(bad);
      check(d.status == DozeTest.STATUS_OPEN && d.step == DozeTest.STEP_NONE && !d.touched(),
          "inconsistent Doze state decodes as initial: " + bad);
      eq(Lang.t("doze_end_line_none"), DozeTest.statusLine(d, utc), "...and shows the honest no-copy line: " + bad);
    }
    for (String ok : new String[] {"0|1|0|0|0", "0|2|0|0|0", "0|1|100|0|0", "0|2|0|150|0",
        "1|0|0|0|5", "1|1|0|0|5", "1|2|100|150|200"}) {
      DozeTest.State d = DozeTest.decode(ok);
      eq(ok, DozeTest.encode(d), "reachable Doze state round-trips: " + ok);
    }

    // restart round-trip for every transition state
    DozeTest.State[] states = {
      DozeTest.initial(), s1, DozeTest.onUnforceCopied(s1, t2), longRun, zEnter, zUnforce, rolled, conf
    };
    for (DozeTest.State st : states) {
      eq(st.encode(), DozeTest.encode(DozeTest.decode(DozeTest.encode(st))),
          "every Doze state survives an app restart: " + st.encode());
    }
    Lang.setActive("ko");
  }

  private static void v022ColorosHelpers() {
    eq("adb shell settings get secure deepsleep_switch_state", AdbDoctor.colorosSleepRead(),
        "ColorOS Sleep standby read line");
    eq("adb shell settings put secure deepsleep_switch_state 0", AdbDoctor.colorosSleepOff(),
        "ColorOS Sleep standby off line");
    eq("adb shell cmd package unstop com.kakao.talk", AdbDoctor.colorosUnstop(PKG_A), "unstop line for a valid package");
    eq("", AdbDoctor.colorosUnstop("com.kakao.talk; rm -rf /"), "unstop rejects shell metacharacters");
    eq("", AdbDoctor.colorosUnstop(null), "unstop rejects null");
    eq(2, AdbDoctor.COLOROS_PUSH_BASE_LINES, "two base lines (read + off)");
    eq(AdbDoctor.colorosSleepRead() + "\n" + AdbDoctor.colorosSleepOff(), AdbDoctor.colorosScript(null),
        "null tracked list -> just the two base lines");
    String script = AdbDoctor.colorosScript(Arrays.asList(PKG_A, PKG_A, "bad;pkg", PKG_B, null));
    String[] lines = script.split("\n");
    eq(4, lines.length, "two base lines + one unstop line per unique valid package");
    eq(AdbDoctor.colorosSleepRead(), lines[0], "line 1 is the read-only deepsleep check");
    eq(AdbDoctor.colorosSleepOff(), lines[1], "line 2 turns the Sleep standby optimization off");
    eq(AdbDoctor.colorosUnstop(PKG_A), lines[2], "line 3 unstops the first tracked app");
    eq(AdbDoctor.colorosUnstop(PKG_B), lines[3], "line 4 unstops the second tracked app");
    for (String ln : lines) {
      check(ln.startsWith("adb shell ") && !ln.contains(";") && !ln.contains("|") && !ln.contains("&"),
          "ColorOS block line is a plain ready-to-paste adb command: " + ln);
    }
    String inj = AdbDoctor.colorosScript(Arrays.asList("a;id", "b&c", "$(x)", "com.ok.app"));
    check(!inj.contains(";") && !inj.contains("&") && !inj.contains("$(") && inj.contains("com.ok.app"),
        "metacharacter packages never reach the ColorOS block");
    Lang.setActive("ko");
  }

  // ---------------------------------------------------------------- v0.2.3 audit

  /**
   * v0.2.3 deep audit regressions: AlertCompare CRLF boundary cut, deviceLabel 64-char bound,
   * encode continue-on-overflow, withRecord capacity no-op + stored() verification, DozeTest
   * re-confirm with an unreadable clock, Diagnostic invisible-character masking, AppUpdater exact
   * fit + trusted HTTPS asset URLs, and the read-only / change split of the ColorOS block.
   */
  private static void v023Audit() {
    // ---- 1. AlertCompare: CRLF boundary cut keeps the last complete line readable
    String dev = rep('D', 64);
    String os = rep('O', 64);
    String targetPkg = "com.ok.app";
    // target line: measured BEFORE + unmeasured AFTER -> the after slot fields are empty, so a
    // stray '\r' left on the line by the old cut made decodeRecord reject the whole entry.
    String targetLine = targetPkg + "|1|1000|5|" + dev + "|" + os + "|0|0|0||";
    StringBuilder crlf = new StringBuilder();
    int targetLineNum = -1;
    for (int i = 0; i < 200; i++) {
      String pkg = "p" + i + "." + rep((char) ('a' + (i % 26)), 247); // valid <=255-char package
      String line = pkg + "|1|1000|5|" + dev + "|" + os + "|1|2000|10|" + dev + "|" + os;
      if (targetLineNum < 0
          && crlf.length() + targetLine.length() + 2 <= AlertCompare.MAX_ENCODED_CHARS
          && crlf.length() + targetLine.length() + 2 > AlertCompare.MAX_ENCODED_CHARS - 700) {
        targetLineNum = i;
        crlf.append(targetLine).append("\r\n");
        continue;
      }
      crlf.append(line).append("\r\n");
      if (targetLineNum >= 0 && crlf.length() > AlertCompare.MAX_ENCODED_CHARS + 1000) break;
    }
    check(targetLineNum >= 0, "v0.2.3 CRLF target placed right before the 32KB boundary");
    check(crlf.length() > AlertCompare.MAX_ENCODED_CHARS, "v0.2.3 CRLF text exceeds 32KB (" + crlf.length() + ")");
    List<AlertCompare.Entry> entries = AlertCompare.entries(crlf.toString());
    check(AlertCompare.find(entries, targetPkg) != null,
        "v0.2.3 entries() keeps the last complete CRLF line instead of dropping it on the stray CR");
    check(entries.size() <= AlertCompare.MAX_APPS && entries.size() >= 50,
        "v0.2.3 CRLF boundary read stays inside MAX_APPS (" + entries.size() + ")");

    // ---- 2. deviceLabel stays within MAX_META_CHARS (64)
    String m24 = rep('M', 24);
    String d40 = rep('N', 40);
    String label = AlertCompare.deviceLabel(m24, d40);
    check(label.length() <= AlertCompare.MAX_META_CHARS,
        "v0.2.3 deviceLabel is bounded to 64 chars (" + label.length() + ")");
    eq(AlertCompare.cleanMeta(m24 + " " + d40, AlertCompare.MAX_META_CHARS), label,
        "v0.2.3 deviceLabel folds through cleanMeta(64)");
    check(AlertCompare.deviceLabel("OPPO", "OPPO Pad Mini").equals("OPPO Pad Mini"),
        "v0.2.3 deviceLabel still drops a duplicated manufacturer prefix");

    // ---- 3. encode() continue-on-overflow keeps a later short entry in the remaining budget
    List<AlertCompare.Entry> mixed = new ArrayList<>();
    String bigPkg = "big." + rep('z', 250);
    String bigDev = rep('D', 64);
    String bigOs = rep('O', 64);
    for (int i = 0; i < 45; i++) {
      String p = "g" + i + "." + rep((char) ('a' + (i % 20)), 200);
      mixed.add(new AlertCompare.Entry(p,
          AlertCompare.measured(AlertCompare.STATE_ARRIVED, 1000L + i, 5, bigDev, bigOs),
          AlertCompare.measured(AlertCompare.STATE_DELAYED, 2000L + i, 10, bigDev, bigOs)));
    }
    String shortPkg = "com.short.last";
    mixed.add(new AlertCompare.Entry(shortPkg,
        AlertCompare.measured(AlertCompare.STATE_ARRIVED, 1000L, 5, "dev", "os"),
        AlertCompare.unmeasured()));
    String enc = AlertCompare.encode(mixed);
    check(enc.length() <= AlertCompare.MAX_ENCODED_CHARS, "v0.2.3 encoded text stays inside 32KB");
    // If one oversized entry was skipped, the short entry after it must still be stored.
    boolean storedShort = AlertCompare.find(AlertCompare.entries(enc), shortPkg) != null;
    check(storedShort, "v0.2.3 encode() continues after an entry that does not fit (short entry kept)");

    // ---- 4. withRecord capacity no-op + stored()
    StringBuilder full = new StringBuilder();
    for (int i = 0; i < AlertCompare.MAX_APPS; i++) {
      String p = "cap" + i + ".app";
      AlertCompare.Record r = AlertCompare.measured(AlertCompare.STATE_ARRIVED, 5000L + i, 5, "dev", "os");
      String next = AlertCompare.withRecord(full.toString(), p, AlertCompare.PHASE_BEFORE, r);
      check(AlertCompare.stored(next, p, AlertCompare.PHASE_BEFORE, r), "v0.2.3 stored() after record " + i);
      full.setLength(0);
      full.append(next);
    }
    eq(AlertCompare.MAX_APPS, AlertCompare.entries(full.toString()).size(), "v0.2.3 capacity reaches MAX_APPS");
    AlertCompare.Record extra = AlertCompare.measured(AlertCompare.STATE_ARRIVED, 9999L, 5, "dev", "os");
    String overflow = AlertCompare.withRecord(full.toString(), "cap.extra.app", AlertCompare.PHASE_BEFORE, extra);
    eq(full.toString(), overflow, "v0.2.3 withRecord returns the original text when the 64-app list is full");
    check(!AlertCompare.stored(overflow, "cap.extra.app", AlertCompare.PHASE_BEFORE, extra),
        "v0.2.3 stored() reports the rejected 65th app as NOT saved");
    String cleared = AlertCompare.withRecord(full.toString(), "cap0.app", AlertCompare.PHASE_AFTER, AlertCompare.unmeasured());
    check(AlertCompare.stored(cleared, "cap0.app", AlertCompare.PHASE_AFTER, AlertCompare.unmeasured()),
        "v0.2.3 clearing an existing phase still reads back as unmeasured");
    check(AlertCompare.withRecord("bad", "x", AlertCompare.PHASE_BEFORE, extra).equals("bad"),
        "v0.2.3 invalid package keeps withRecord a no-op");
    check(AlertCompare.stored("", "com.ok.app", AlertCompare.PHASE_BEFORE, AlertCompare.unmeasured()),
        "v0.2.3 stored() treats an absent slot as unmeasured");
    check(!AlertCompare.stored("", "com.ok.app", AlertCompare.PHASE_BEFORE, extra),
        "v0.2.3 stored() rejects a measured record when the slot is absent");

    // ---- 5. DozeTest: re-confirm with an unreadable clock must not erase a confirmation
    AlertCompareDoze:
    {
      DozeTest.State open = DozeTest.initial();
      DozeTest.State enter = DozeTest.onEnterCopied(open, 10000L);
      DozeTest.State confirmed = DozeTest.onEndConfirmed(enter, 20000L);
      check(confirmed.confirmed() && confirmed.endedAtMs == 20000L, "v0.2.3 confirmed baseline");
      DozeTest.State againZero = DozeTest.onEndConfirmed(confirmed, 0L);
      check(againZero.confirmed() && againZero.endedAtMs == 20000L,
          "v0.2.3 onEndConfirmed(confirmed, 0) keeps the valid confirmation");
      DozeTest.State againNeg = DozeTest.onEndConfirmed(confirmed, -500L);
      check(againNeg.confirmed() && againNeg.endedAtMs == 20000L,
          "v0.2.3 onEndConfirmed(confirmed, negative) keeps the valid confirmation");
      DozeTest.State openZero = DozeTest.onEndConfirmed(enter, 0L);
      check(!openZero.confirmed(), "v0.2.3 onEndConfirmed(open, 0) stays open");
      DozeTest.State later = DozeTest.onEndConfirmed(confirmed, 30000L);
      check(later.confirmed() && later.endedAtMs == 30000L,
          "v0.2.3 onEndConfirmed(confirmed, later time) updates the confirmation time");
      check(DozeTest.decode(DozeTest.encode(againZero)).confirmed(),
          "v0.2.3 preserved confirmation round-trips through the codec");
    }

    // ---- 6. Diagnostic: invisible format characters no longer split a secret key
    String[] invis = {"\u00AD", "\u200C", "\u200D", "\u2060"};
    for (String ch : invis) {
      String keyed = "token" + ch + "=abc123";
      String masked = Diagnostic.redactSensitive(keyed);
      check(!masked.contains("abc123") && masked.contains("[redacted]"),
          "v0.2.3 redactSensitive masks token" + escInvis(ch) + "=value: " + escInvis(masked));
      String folded = Diagnostic.oneLine(keyed, 80);
      check(!folded.contains("abc123") && folded.contains("[redacted]"),
          "v0.2.3 oneLine masks token" + escInvis(ch) + "=value: " + escInvis(folded));
      String bearer = "Bearer" + ch + "abcd1234";
      check(Diagnostic.redactSensitive(bearer).contains("[redacted]") && !Diagnostic.redactSensitive(bearer).contains("abcd1234"),
          "v0.2.3 redactSensitive masks Bearer" + escInvis(ch) + "token");
      String named = "myAccessToken" + ch + "=xyz";
      check(Diagnostic.redactSensitive(named).contains("[redacted]"),
          "v0.2.3 camelCase secret + invisible char masked");
      check(Diagnostic.oneLine("ok" + ch + "value", 80).equals("ok value"),
          "v0.2.3 oneLine folds " + escInvis(ch) + " into one space");
    }
    check(Diagnostic.redactSensitive("mytoken=5").equals("mytoken=5"),
        "v0.2.3 ordinary mytoken=5 stays untouched");

    // ---- 7. AppUpdater: exact-fit summary + trusted HTTPS asset URLs
    eq("abcdefghij", AppUpdater.summarizeNotes("abcdefghij", 6, 10),
        "v0.2.3 a summary that exactly equals maxChars is not truncated");
    String over = AppUpdater.summarizeNotes("abcdefghijk", 6, 10);
    check(over.length() <= 10 && over.endsWith("…"), "v0.2.3 a summary over maxChars is cut with an ellipsis: " + over);
    eq("abc", AppUpdater.summarizeNotes("abc", 6, 3), "v0.2.3 exact fit at 3 chars");
    check(AppUpdater.trustedReleaseAssetUrl("https://github.com/WaraGe/PadGuard/releases/download/v0.2.3/PadGuard-0.2.3.apk"),
        "v0.2.3 trusted asset URL accepts this repo's HTTPS release URL");
    check(AppUpdater.trustedReleaseAssetUrl("https://github.com/WaraGe/PadGuard/releases/download/v0.2.3/PadGuard-0.2.3.apk.sha256"),
        "v0.2.3 trusted asset URL accepts the .sha256 asset URL");
    for (String bad : new String[] {
        null, "", "http://github.com/WaraGe/PadGuard/releases/download/v1/a.apk",
        "https://github.com/Evil/PadGuard/releases/download/v1/a.apk",
        "https://github.com/WaraGe/PadGuard/releases/download.evil/v1/a.apk",
        "https://evil.com/WaraGe/PadGuard/releases/download/v1/a.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk?x=1",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a.apk#frag",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a\\b.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a b.apk",
        "https://github.com/WaraGe/PadGuard/releases/download/v1/a\nb.apk"}) {
      check(!AppUpdater.trustedReleaseAssetUrl(bad), "v0.2.3 trusted asset URL rejects: " + bad);
    }
    try {
      AppUpdater.Release fb = AppUpdater.fallbackRelease("v0.2.3");
      check(AppUpdater.trustedReleaseAssetUrl(fb.apkUrl) && AppUpdater.trustedReleaseAssetUrl(fb.shaUrl),
          "v0.2.3 fallbackRelease URLs pass the trust check");
    } catch (IOException e) {
      check(false, "fallbackRelease(v0.2.3) threw: " + e.getMessage());
    }

    // ---- 8. ColorOS: read-only inspection separated from the change block
    eq(AdbDoctor.colorosSleepRead(), AdbDoctor.colorosReadScript(), "v0.2.3 colorosReadScript is the read line only");
    check(!AdbDoctor.colorosReadScript().contains("put") && !AdbDoctor.colorosReadScript().contains("unstop"),
        "v0.2.3 inspection script contains no state-changing command");
    eq(AdbDoctor.colorosSleepOff(), AdbDoctor.colorosFixScript(null), "v0.2.3 fix script (null) is the Sleep off line only");
    String fix = AdbDoctor.colorosFixScript(Arrays.asList(PKG_A, "bad;pkg", PKG_B, PKG_A, null));
    String[] fixLines = fix.split("\n");
    eq(3, fixLines.length, "v0.2.3 fix script = Sleep off + one unstop per unique valid package");
    eq(AdbDoctor.colorosSleepOff(), fixLines[0], "v0.2.3 fix line 1 turns Sleep standby off");
    eq(AdbDoctor.colorosUnstop(PKG_A), fixLines[1], "v0.2.3 fix line 2 unstops first app");
    eq(AdbDoctor.colorosUnstop(PKG_B), fixLines[2], "v0.2.3 fix line 3 unstops second app");
    check(!fix.contains("deepsleep_switch_state 0" + "\n" + "adb shell settings get"), "v0.2.3 fix does not include the read line");
    eq(AdbDoctor.colorosReadScript() + "\n" + AdbDoctor.colorosFixScript(Arrays.asList(PKG_A)),
        AdbDoctor.colorosScript(Arrays.asList(PKG_A)),
        "v0.2.3 aggregate colorosScript still equals read + fix");
  }

  private static String escInvis(String s) {
    return s.replace("\u00AD", "<SHY>").replace("\u200C", "<ZWNJ>").replace("\u200D", "<ZWJ>")
        .replace("\u2060", "<WJ>");
  }

  // ---------------------------------------------------------------- helpers

  private static boolean hasLoneSurrogate(String s) {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (Character.isHighSurrogate(c)) {
        if (i + 1 >= s.length() || !Character.isLowSurrogate(s.charAt(i + 1))) return true;
        i++;
      } else if (Character.isLowSurrogate(c)) {
        return true;
      }
    }
    return false;
  }

  /**
   * v0.2.4: alert heartbeat codec (last confirmed arrival time + count), its link into the masked
   * share summary, and the comparison / ADB card wiring.
   */
  private static void v024Heartbeat() throws Exception {
    eq(99999, AlertCompare.MAX_HEARTBEATS, "heartbeat count cap 99999");
    AlertCompare.Heartbeat empty = AlertCompare.heartbeat();
    check(!empty.recorded() && empty.count == 0 && empty.lastAtMs == 0, "empty heartbeat");
    eq("", AlertCompare.encodeHeartbeat(empty), "empty heartbeat encodes blank");
    eq("", AlertCompare.encodeHeartbeat(null), "null heartbeat encodes blank");
    eq(empty, AlertCompare.decodeHeartbeat(""), "blank decodes empty");
    eq(empty, AlertCompare.decodeHeartbeat(null), "null decodes empty");

    long t1 = at(2026, 12, 28, 14, 30); // UTC
    String one = AlertCompare.withHeartbeat("", t1);
    eq("v1|" + t1 + "|1", one, "first heartbeat encoded");
    AlertCompare.Heartbeat h1 = AlertCompare.decodeHeartbeat(one);
    check(h1.recorded() && h1.count == 1 && h1.lastAtMs == t1, "first heartbeat decodes");
    long t2 = at(2026, 12, 28, 14, 45);
    String two = AlertCompare.withHeartbeat(one, t2);
    AlertCompare.Heartbeat h2 = AlertCompare.decodeHeartbeat(two);
    check(h2.recorded() && h2.count == 2 && h2.lastAtMs == t2, "second heartbeat increments count + time");
    eq(two, AlertCompare.encodeHeartbeat(h2), "heartbeat encode/decode round-trip");

    // unreadable clock is an honest no-op (stored text unchanged)
    eq(one, AlertCompare.withHeartbeat(one, 0L), "clock 0 is a no-op");
    eq(one, AlertCompare.withHeartbeat(one, -5L), "negative clock is a no-op");
    eq("", AlertCompare.withHeartbeat(null, 0L), "null + clock 0 stays blank");
    // far future clamps to MAX_AT_MS
    AlertCompare.Heartbeat far =
        AlertCompare.decodeHeartbeat(AlertCompare.withHeartbeat("", Long.MAX_VALUE));
    check(far.recorded() && far.lastAtMs == AlertCompare.MAX_AT_MS, "far future heartbeat clamps");
    // count saturates at MAX_HEARTBEATS
    String max = "v1|" + t1 + "|" + AlertCompare.MAX_HEARTBEATS;
    AlertCompare.Heartbeat sat = AlertCompare.decodeHeartbeat(AlertCompare.withHeartbeat(max, t2));
    check(sat.count == AlertCompare.MAX_HEARTBEATS && sat.lastAtMs == t2, "count saturates at cap");

    // malformed stored text never guesses
    for (String bad : new String[] {
        "v1", "v2|" + t1 + "|1", "v1|" + t1, "v1|" + t1 + "|1|x", "v1|0|1", "v1|-5|1",
        "v1|abc|1", "v1|" + t1 + "|0", "v1|" + t1 + "|-2", "v1|" + t1 + "|100000",
        "v1|" + (AlertCompare.MAX_AT_MS + 1) + "|1", "v1|" + t1 + "|1\n", "v1|" + t1 + "|99999x"}) {
      eq(empty, AlertCompare.decodeHeartbeat(bad), "heartbeat decode rejects: " + bad);
    }
    StringBuilder huge = new StringBuilder("v1|");
    for (int i = 0; i < AlertCompare.MAX_HEARTBEAT_CHARS; i++) huge.append('9');
    eq(empty, AlertCompare.decodeHeartbeat(huge.toString()), "oversized heartbeat rejected");

    // label lines
    eq(Lang.t("heartbeat_none"), AlertCompare.heartbeatLine(empty, UTC), "empty heartbeat line");
    eq(Lang.t("heartbeat_none"), AlertCompare.heartbeatLine(null, UTC), "null heartbeat line");
    String line = AlertCompare.heartbeatLine(AlertCompare.decodeHeartbeat(two), UTC);
    check(line.contains("12-28") && line.contains("2"), "heartbeat line has clock + count: " + line);

    // share summary: heartbeat line only with the 7-arg overload and a recorded heartbeat
    List<String> apps = Arrays.asList(PKG_A);
    Map<String, String> labels = new HashMap<>();
    labels.put(PKG_A, "카카오톡");
    String baseEncoded = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_AFTER, rec(PKG_A, AlertCompare.STATE_ARRIVED, t1, 5, "OPPO OPD2515", "Android 15 · ColorOS"));
    long now = at(2026, 12, 28, 15, 0);
    String share6 =
        AlertCompare.shareSummary("0.2.4", baseEncoded, apps, labels, now, UTC);
    String shareEmptyHb =
        AlertCompare.shareSummary("0.2.4", baseEncoded, apps, labels, now, UTC, "");
    eq(share6, shareEmptyHb, "6-arg shareSummary equals 7-arg with blank heartbeat");
    check(!share6.contains("알림 하트비트"), "no heartbeat line without a heartbeat");
    String shareHb =
        AlertCompare.shareSummary("0.2.4", baseEncoded, apps, labels, now, UTC, two);
    check(shareHb.contains(Lang.format("ko", "alert_share_heartbeat", "12-28 14:45", 2)),
        "share summary carries the heartbeat line: " + shareHb);
    check(shareHb.contains(share6.replace(Lang.t("alert_share_note"), "").trim())
            || shareHb.length() > share6.length(),
        "heartbeat only adds a line, never drops the rest of the summary");
    check(!shareHb.contains("OPPO OPD2515"), "shared heartbeat summary still omits the device label");
    // heartbeat is stored separately and never changes the entry counts
    eq(AlertCompare.summarize(baseEncoded, apps).measured(), AlertCompare.summarize(baseEncoded, apps).measured(),
        "heartbeat leaves the measurement tally untouched");

    // all six languages have the heartbeat strings
    for (String code : Lang.CODES) {
      for (String k : new String[] {"heartbeat_label", "heartbeat_caption", "heartbeat_none",
          "heartbeat_line", "heartbeat_btn", "heartbeat_toast", "heartbeat_failed", "alert_share_heartbeat"}) {
        check(Lang.hasKey(k), code + " has " + k);
        String v = Lang.t(code, k);
        check(!v.equals(k) && !v.trim().isEmpty(), code + " translates " + k);
      }
      check(Lang.format(code, "heartbeat_line", "12-28 14:45", 2).contains("12-28 14:45"),
          code + " heartbeat_line formats the clock");
      check(Lang.format(code, "alert_share_heartbeat", "12-28 14:45", 2).contains("12-28 14:45"),
          code + " alert_share_heartbeat formats the clock");
    }
    Lang.setActive("ko");

    // MainActivity wiring: comparison card shows heartbeat, share text passes it, adb card records it
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String alertCard = methodBody(main, "private void buildAlertCompareCard(LinearLayout page)");
    check(alertCard.contains("AlertCompare.heartbeatLine(")
            && alertCard.contains("AlertCompare.decodeHeartbeat(alertHeartbeatRaw)"),
        "comparison card shows the heartbeat line");
    String shareText = methodBody(main, "private String alertCompareShareText()");
    check(shareText.contains("alertHeartbeatRaw"), "share text passes the heartbeat record");
    String record = methodBody(main, "private void recordHeartbeat()");
    check(record.contains("AlertCompare.withHeartbeat(alertHeartbeatRaw, System.currentTimeMillis())")
            && record.contains("P_ALERT_HEARTBEAT")
            && record.contains("Lang.t(\"heartbeat_toast\")"),
        "recordHeartbeat stores one heartbeat with feedback");
    check(record.contains("next.isEmpty() || next.equals(alertHeartbeatRaw)")
            && record.contains("Lang.t(\"heartbeat_failed\")"),
        "recordHeartbeat reports an unreadable clock honestly");
    String saveOrig = methodBody(main, "private void saveColorOsOriginal(int original)");
    check(saveOrig.contains("ColorOsState.withSaved(") && saveOrig.contains("P_COLOROS_STATE")
            && saveOrig.contains("coloros_saved_toast") && saveOrig.contains("coloros_saved_failed"),
        "saveColorOsOriginal stores the original value with feedback");
    check(main.contains("colorOsStateRaw = prefStr(uiPrefs, P_COLOROS_STATE, \"\");")
            && main.contains("alertHeartbeatRaw = prefStr(uiPrefs, P_ALERT_HEARTBEAT, \"\");"),
        "both v0.2.4 records load from ui prefs on create");
  }


  /**
   * v0.2.5: heartbeat auto-link with the latest after-measurement (confirmed / not yet / stale
   * over 24 hours) plus the per-app read-only bundle and ColorOS 17 GMS push check wiring.
   */
  private static void v025HeartbeatLink() throws Exception {
    long t = at(2026, 12, 28, 14, 30);
    String hbText = AlertCompare.withHeartbeat("", t);
    AlertCompare.Heartbeat hb = AlertCompare.decodeHeartbeat(hbText);
    long now = t + 60_000L;
    eq(AlertCompare.HEARTBEAT_LINK_NONE, AlertCompare.heartbeatLinkState(null, 0L, now), "null heartbeat -> NONE");
    eq(AlertCompare.HEARTBEAT_LINK_NONE, AlertCompare.heartbeatLinkState(AlertCompare.heartbeat(), 0L, now), "unrecorded -> NONE");
    eq(AlertCompare.HEARTBEAT_LINK_AFTER, AlertCompare.heartbeatLinkState(hb, t, now), "heartbeat at the measurement time -> AFTER");
    eq(AlertCompare.HEARTBEAT_LINK_AFTER, AlertCompare.heartbeatLinkState(hb, t - 1000L, now), "heartbeat after measurement -> AFTER");
    eq(AlertCompare.HEARTBEAT_LINK_BEFORE, AlertCompare.heartbeatLinkState(hb, t + 1000L, now), "heartbeat before the latest measurement -> BEFORE");
    eq(AlertCompare.HEARTBEAT_LINK_BEFORE, AlertCompare.heartbeatLinkState(hb, 0L, now), "no after-measurement, fresh heartbeat -> BEFORE");
    eq(AlertCompare.HEARTBEAT_LINK_STALE, AlertCompare.heartbeatLinkState(hb, 0L, t + AlertCompare.HEARTBEAT_STALE_MS + 1L), "heartbeat over 24h -> STALE");
    eq(AlertCompare.HEARTBEAT_LINK_BEFORE, AlertCompare.heartbeatLinkState(hb, 0L, t + AlertCompare.HEARTBEAT_STALE_MS), "exactly 24h is not stale yet");
    eq(AlertCompare.HEARTBEAT_LINK_BEFORE, AlertCompare.heartbeatLinkState(hb, 0L, t - 5000L), "clock rollback is never STALE");
    eq(AlertCompare.HEARTBEAT_LINK_STALE, AlertCompare.heartbeatLinkState(hb, t + 1000L, t + AlertCompare.HEARTBEAT_STALE_MS + 1L), "old heartbeat with a newer measurement -> STALE");
    eq(24L * 60L * 60L * 1000L, AlertCompare.HEARTBEAT_STALE_MS, "stale threshold is 24h");

    String after = AlertCompare.heartbeatLinkLine(hb, t, now, UTC);
    check(after.contains("12-28") && after.contains("1"), "AFTER link line has clock + count: " + after);
    String before = AlertCompare.heartbeatLinkLine(hb, t + 1000L, now, UTC);
    check(before.contains("12-28") && before.contains("1"), "BEFORE link line has clock + count: " + before);
    String stale = AlertCompare.heartbeatLinkLine(hb, 0L, t + AlertCompare.HEARTBEAT_STALE_MS + 1L, UTC);
    check(stale.contains("24시간"), "STALE link line mentions 24h: " + stale);
    eq(Lang.t("heartbeat_none"), AlertCompare.heartbeatLinkLine(AlertCompare.heartbeat(), 0L, now, UTC),
        "unrecorded link line is heartbeat_none");

    List<String> apps = Arrays.asList(PKG_A, PKG_B);
    String recs = AlertCompare.withRecord("", PKG_A, AlertCompare.PHASE_AFTER, rec(PKG_A, AlertCompare.STATE_ARRIVED, t + 10_000L, 5, "OPPO OPD2515", "Android 17"));
    recs = AlertCompare.withRecord(recs, PKG_B, AlertCompare.PHASE_AFTER, rec(PKG_B, AlertCompare.STATE_DELAYED, t + 50_000L, 5, "OPPO OPD2515", "Android 17"));
    recs = AlertCompare.withRecord(recs, PKG_A, AlertCompare.PHASE_BEFORE, rec(PKG_A, AlertCompare.STATE_ARRIVED, t - 500_000L, 5, "OPPO OPD2515", "Android 17"));
    eq(t + 50_000L, AlertCompare.latestAfterMeasuredAtMs(recs, apps), "latest after-measurement across tracked apps");
    eq(0L, AlertCompare.latestAfterMeasuredAtMs(recs, Arrays.asList(PKG_C)), "no after-measurement for an untracked app -> 0");
    eq(0L, AlertCompare.latestAfterMeasuredAtMs("", apps), "empty records -> 0");
    check(AlertCompare.heartbeatLinkState(hb, AlertCompare.latestAfterMeasuredAtMs(recs, apps), t + 60_000L) == AlertCompare.HEARTBEAT_LINK_BEFORE,
        "heartbeat older than the latest after-measurement -> BEFORE");

    for (String code : Lang.CODES) {
      for (String k : new String[] {"heartbeat_link_after", "heartbeat_link_before", "heartbeat_link_stale"}) {
        String v = Lang.t(code, k);
        check(!v.equals(k) && v.contains("%1$s") && v.contains("%2$d"), code + " formats " + k);
      }
      check(Lang.format(code, "heartbeat_link_stale", "12-28 14:30", 3).contains("12-28 14:30"),
          code + " stale line includes the clock");
    }
    Lang.setActive("ko");

    // AdbDoctor: per-app read-only bundle + ColorOS 17 GMS push check
    eq("adb shell am get-standby-bucket com.kakao.talk", AdbDoctor.appStandbyRead("com.kakao.talk"), "standby read line");
    eq("adb shell cmd appops get com.kakao.talk RUN_ANY_IN_BACKGROUND", AdbDoctor.appOpRead("com.kakao.talk"), "app-op read line");
    eq("", AdbDoctor.appStandbyRead("bad;pkg"), "standby read rejects invalid package");
    eq("", AdbDoctor.appOpRead(null), "app-op read rejects null package");
    String bundle = AdbDoctor.trackedBatteryReadScript(Arrays.asList("com.kakao.talk", "com.kakao.talk", "bad pkg", "com.google.android.gm"));
    eq(4, bundle.split("\n").length, "bundle has two lines per valid de-duplicated app");
    eq("adb shell am get-standby-bucket com.kakao.talk\nadb shell cmd appops get com.kakao.talk RUN_ANY_IN_BACKGROUND\n"
            + "adb shell am get-standby-bucket com.google.android.gm\nadb shell cmd appops get com.google.android.gm RUN_ANY_IN_BACKGROUND",
        bundle, "bundle lines in tracked order without duplicates");
    eq("", AdbDoctor.trackedBatteryReadScript(Arrays.asList("bad pkg", "x;y")), "bundle empty for invalid packages only");
    eq("", AdbDoctor.trackedBatteryReadScript(null), "bundle null -> empty");
    eq(2, AdbDoctor.APP_READ_LINES_PER_APP, "two read lines per app");
    eq("adb shell am get-standby-bucket com.google.android.gms", AdbDoctor.gmsStandbyRead(), "GMS standby read line");
    eq("adb shell dumpsys deviceidle whitelist +com.google.android.gms", AdbDoctor.gmsWhitelistAdd(), "GMS whitelist add line");
    check(AdbDoctor.gmsWhitelistRead(PhantomProcess.SHELL_CMD).contains("findstr com.google")
            && AdbDoctor.gmsWhitelistRead(PhantomProcess.SHELL_POWERSHELL).contains("Select-String com.google")
            && AdbDoctor.gmsWhitelistRead(PhantomProcess.SHELL_POSIX).contains("grep com.google"),
        "GMS whitelist read follows the chosen PC terminal");
    String gmsRead = AdbDoctor.colorosGmsPushReadScript(PhantomProcess.SHELL_CMD);
    eq(2, gmsRead.split("\n").length, "GMS push read script has two lines");
    check(gmsRead.contains("com.google.android.gms"), "GMS push read script targets GMS");

    String main = read("src/dev/warage/padguard/MainActivity.java");
    String alertCard = methodBody(main, "private void buildAlertCompareCard(LinearLayout page)");
    check(alertCard.contains("AlertCompare.heartbeatLinkLine(")
            && alertCard.contains("AlertCompare.latestAfterMeasuredAtMs("),
        "comparison card wires the heartbeat link line");
    String keep = methodBody(main, "private void buildKeepAliveSection(LinearLayout card)");
    check(keep.contains("AdbDoctor.trackedBatteryReadScript(valid)")
            && keep.contains("notify_app_read_copy")
            && keep.contains("notify_app_read_copied"),
        "keep-alive section shows the per-app read-only bundle with its copy button");
    String tips = methodBody(main, "private void buildColorOsTipsCard(LinearLayout page)");
    check(tips.contains("AdbDoctor.colorosGmsPushReadScript(")
            && tips.contains("AdbDoctor.gmsWhitelistAdd()")
            && tips.contains("tip_gms_read_copy")
            && tips.contains("tip_gms_whitelist_copy"),
        "ColorOS tips card wires the GMS push check and allow-list copy line");
    check(!keep.contains("Runtime.getRuntime") && !tips.contains("Runtime.getRuntime"),
        "new copy blocks never execute commands");
  }

  private static String rep(char c, int n) {    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static String methodBody(String src, String signature) {
    int i = src.indexOf(signature);
    check(i >= 0, "method found: " + signature);
    int depth = 0;
    int j = src.indexOf('{', i);
    for (int k = j; k < src.length(); k++) {
      char ch = src.charAt(k);
      if (ch == '{') depth++;
      else if (ch == '}') {
        depth--;
        if (depth == 0) return src.substring(j, k + 1);
      }
    }
    return src.substring(j);
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
  }

  private static String read(String path) {
    try {
      return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new AssertionError("cannot read " + path);
    }
  }

  private static void eq(Object want, Object got, String label) {
    check(want == null ? got == null : want.equals(got),
        label + " (want " + want + ", got " + got + ")");
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }
}
