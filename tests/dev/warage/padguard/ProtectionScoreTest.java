// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for v0.2.4 pure-Java models:
//  • ColorOsState (saved original deepsleep_switch_state value + copy-only restore commands)
//  • ProtectionScore (per-app composite score: battery · app-op · bucket · alert)
//  • AdbDoctor v0.2.4 GMS wakelock / Sleep restore command literals
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

public final class ProtectionScoreTest {
  private static int checks = 0;

  public static void main(String[] args) {
    Lang.setActive("ko");
    colorOsState();
    protectionScore();
    adbCommands();
    v026ScoreAndActions();
    v027ReadingsAndHistory();
    v028HistoryAndSelection();
    v029ImportTrendAndReserved();
    v0210HistoryIndexAndImport();
    v030SparklinePeriod();
    v031ScoreRange();
    System.out.println("PASS: ProtectionScore + ColorOsState JVM tests (" + checks + " checks)");
  }

  private static void colorOsState() {
    check(ColorOsState.validOriginal(ColorOsState.ORIG_ONE)
            && ColorOsState.validOriginal(ColorOsState.ORIG_ZERO)
            && ColorOsState.validOriginal(ColorOsState.ORIG_UNSET)
            && !ColorOsState.validOriginal(ColorOsState.ORIG_UNKNOWN)
            && !ColorOsState.validOriginal(99),
        "three real original values only");

    ColorOsState.State empty = ColorOsState.empty();
    check(!empty.saved() && empty.original == ColorOsState.ORIG_UNKNOWN && empty.savedAtMs == 0,
        "empty state is nothing saved");
    eq("", ColorOsState.encode(empty), "encode(empty) is blank");
    eq("", ColorOsState.encode(null), "encode(null) is blank");

    long at = 1_798_469_400_000L; // 2026-12-28 23:50 KST
    for (int v : new int[] {ColorOsState.ORIG_ONE, ColorOsState.ORIG_ZERO, ColorOsState.ORIG_UNSET}) {
      ColorOsState.State s = ColorOsState.of(v, at);
      check(s.saved() && s.original == v && s.savedAtMs == at, "of(" + v + ") round-trips");
      ColorOsState.State back = ColorOsState.decode(ColorOsState.encode(s));
      eq(s, back, "encode/decode round-trip for " + v);
    }
    eq(empty, ColorOsState.of(ColorOsState.ORIG_UNKNOWN, at), "of(unknown) is empty");
    eq(empty, ColorOsState.of(42, at), "of(invalid) is empty");

    // malformed stored text never guesses
    for (String bad : new String[] {
        null, "", "v1", "v2|1|100", "v1|1", "v1|1|100|x", "v1|9|100", "v1|1|-5",
        "v1|1|" + (ColorOsState.MAX_AT_MS + 1), "v1|abc|100", "v1|1|abc", "totally|nope|!!!",
        "v1|1|100\n"}) {
      eq(empty, ColorOsState.decode(bad), "decode rejects: " + bad);
    }
    StringBuilder huge = new StringBuilder();
    for (int i = 0; i < ColorOsState.MAX_ENCODED_CHARS + 5; i++) huge.append('9');
    eq(empty, ColorOsState.decode(huge.toString()), "decode rejects oversized text");

    // clamping
    eq(ColorOsState.MAX_AT_MS, ColorOsState.of(ColorOsState.ORIG_ONE, Long.MAX_VALUE).savedAtMs,
        "far future time clamps to MAX_AT_MS");
    eq(0L, ColorOsState.of(ColorOsState.ORIG_ONE, -42L).savedAtMs, "negative time clamps to 0");
    eq(0L, ColorOsState.of(ColorOsState.ORIG_ONE, 0L).savedAtMs, "clock-unknown 0 is kept");
    check(ColorOsState.of(ColorOsState.ORIG_ONE, 0L).saved(), "a saved value with no clock still counts as saved");

    // withSaved
    ColorOsState.State cur = ColorOsState.of(ColorOsState.ORIG_ONE, at);
    eq(cur, ColorOsState.withSaved(cur, 99, at + 1), "withSaved ignores invalid value");
    eq(empty, ColorOsState.withSaved(null, 99, at), "withSaved(null, invalid) is empty");
    ColorOsState.State next = ColorOsState.withSaved(cur, ColorOsState.ORIG_UNSET, at + 500);
    check(next.original == ColorOsState.ORIG_UNSET && next.savedAtMs == at + 500,
        "withSaved replaces the original value and time");
    eq(empty, ColorOsState.decode(""), "blank decodes empty after save");

    // copy-only restore commands (exact literals)
    eq("adb shell settings put secure deepsleep_switch_state 1",
        ColorOsState.restoreCommand(ColorOsState.ORIG_ONE), "restore 1 = put 1");
    eq("adb shell settings put secure deepsleep_switch_state 0",
        ColorOsState.restoreCommand(ColorOsState.ORIG_ZERO), "restore 0 = put 0");
    eq("adb shell settings delete secure deepsleep_switch_state",
        ColorOsState.restoreCommand(ColorOsState.ORIG_UNSET), "restore null = settings delete");
    eq("", ColorOsState.restoreCommand(ColorOsState.ORIG_UNKNOWN), "nothing saved = no command");
    eq("", ColorOsState.restoreCommand((ColorOsState.State) null), "null state = no command");
    eq(ColorOsState.restoreCommand(ColorOsState.ORIG_ONE),
        ColorOsState.restoreCommand(ColorOsState.of(ColorOsState.ORIG_ONE, at)),
        "state overload delegates");

    // labels / lines (all six languages exist)
    for (String code : Lang.CODES) {
      for (int v : new int[] {ColorOsState.ORIG_ONE, ColorOsState.ORIG_ZERO, ColorOsState.ORIG_UNSET,
          ColorOsState.ORIG_UNKNOWN}) {
        String key = ColorOsState.originalLabelKey(v);
        check(Lang.hasKey(key), code + " has " + key);
        String t = Lang.t(code, key);
        check(!t.equals(key) && !t.trim().isEmpty(), code + " translates " + key);
      }
    }
    Lang.setActive("ko");
    check(ColorOsState.originalLabel(ColorOsState.ORIG_ONE).contains("1"),
        "ko original label 1");
    check(ColorOsState.originalLabel(ColorOsState.ORIG_UNSET).contains("null"),
        "ko original label null");
    TimeZone kst = TimeZone.getTimeZone("Asia/Seoul");
    String line = ColorOsState.savedLine(ColorOsState.of(ColorOsState.ORIG_ZERO, at), kst);
    check(line.contains("0 · 꺼짐") && line.contains("12-28"), "savedLine has label + MM-dd clock: " + line);
    String noClock = ColorOsState.savedLine(ColorOsState.of(ColorOsState.ORIG_ONE, 0L), kst);
    check(noClock.contains("1 · 켜짐") && noClock.contains(" -"), "savedLine shows - when clock unknown");
    eq(Lang.t("coloros_saved_none"), ColorOsState.savedLine(empty, kst), "empty savedLine is the honest none line");
    eq(Lang.t("coloros_saved_none"), ColorOsState.savedLine(null, kst), "null savedLine is none");
    eq(Lang.t("coloros_restore_none"), ColorOsState.restoreLine(empty), "empty restoreLine is none");
    check(ColorOsState.restoreLine(ColorOsState.of(ColorOsState.ORIG_ONE, at)).contains("1 · 켜짐"),
        "restoreLine names the original value");
  }

  private static void protectionScore() {
    AlertCompare.Record none = null;

    // 100: all four readings pass
    ProtectionScore.Score full =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(100, full.score, "all pass = 100");
    check(full.perfect() && full.okCount() == 4 && full.knownCount() == 4, "perfect counts");
    eq(Readiness.Level.OK, full.level, "100 is OK level");
    check(ProtectionScore.badge(full).contains("100"), "badge shows 100");
    check(ProtectionScore.factorLine(full).equals("✓ 배터리 · ✓ 백그라운드 · ✓ 대기 버킷 · ✓ 알림"),
        "factor line all pass: " + ProtectionScore.factorLine(full));

    // default app-op also allowed; exempted / working set / frequent buckets good
    for (int op : new int[] {ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.APPOP_DEFAULT}) {
      for (int b : new int[] {ServiceDoctor.BUCKET_EXEMPTED, ServiceDoctor.BUCKET_ACTIVE,
          ServiceDoctor.BUCKET_WORKING_SET, ServiceDoctor.BUCKET_FREQUENT}) {
        ProtectionScore.Score s =
            ProtectionScore.evaluate(true, op, b, TrackerApps.NOTIF_ALLOWED, none);
        eq(100, s.score, "good op " + op + " + bucket " + b + " = 100");
      }
    }

    // unknown app-op / bucket: never green, ? glyph, INFO (no known fail), score drops
    ProtectionScore.Score unknown =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_UNKNOWN, ServiceDoctor.BUCKET_UNKNOWN,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(50, unknown.score, "two unknown readings -> 50");
    eq(Readiness.Level.INFO, unknown.level, "only-unknown is INFO, not OK");
    check(!unknown.perfect() && unknown.okCount() == 2 && unknown.knownCount() == 2,
        "unknown readings counted as unknown / not ok");
    check(ProtectionScore.factorLine(unknown).contains("? 백그라운드")
            && ProtectionScore.factorLine(unknown).contains("? 대기 버킷"),
        "unknown readings show ?: " + ProtectionScore.factorLine(unknown));
    check(ProtectionScore.factorGlyph(false, false).equals("?")
            && ProtectionScore.factorGlyph(false, true).equals("✕")
            && ProtectionScore.factorGlyph(true, true).equals("✓"),
        "factor glyphs ✓ / ✕ / ?");
    // MODE_ERRORED / bogus modes stay unknown too
    for (int badOp : new int[] {ServiceDoctor.APPOP_UNKNOWN, 2, 7, -3}) {
      ProtectionScore.Score s =
          ProtectionScore.evaluate(true, badOp, ServiceDoctor.BUCKET_ACTIVE,
              TrackerApps.NOTIF_ALLOWED, none);
      check(!s.appOpKnown && !s.appOpOk && s.score == 75, "app-op " + badOp + " is unknown -> 75");
    }
    for (int badBucket : new int[] {ServiceDoctor.BUCKET_UNKNOWN, 0, 15, 60}) {
      ProtectionScore.Score s =
          ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, badBucket,
              TrackerApps.NOTIF_ALLOWED, none);
      check(!s.bucketKnown && !s.bucketOk && s.score == 75, "bucket " + badBucket + " unknown -> 75");
    }

    // only one structurally unreadable factor (another app's standby bucket): 75 and OK, with ?
    ProtectionScore.Score bucketUnknown =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_UNKNOWN,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(75, bucketUnknown.score, "unreadable bucket only -> 75");
    eq(Readiness.Level.OK, bucketUnknown.level, "all readable factors pass -> OK at 75");
    check(!bucketUnknown.perfect() && bucketUnknown.okCount() == 3 && bucketUnknown.knownCount() == 3,
        "unreadable bucket is not counted as a pass");
    check(ProtectionScore.factorLine(bucketUnknown).contains("? 대기 버킷"),
        "unreadable bucket shows ? in the factor line");
    ProtectionScore.Score appOpUnknown =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_UNKNOWN, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(75, appOpUnknown.score, "unreadable app-op only -> 75");
    eq(Readiness.Level.OK, appOpUnknown.level, "readable factors all pass with unreadable app-op -> OK");
    eq(75, ProtectionScore.OK_SCORE, "OK threshold 75");

    // battery limited only: 75 WARN
    ProtectionScore.Score batteryOnly =
        ProtectionScore.evaluate(false, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(75, batteryOnly.score, "no battery exemption -> 75");
    eq(Readiness.Level.WARN, batteryOnly.level, "battery limited -> WARN");
    check(ProtectionScore.factorLine(batteryOnly).contains("✕ 배터리"), "battery factor shows ✕");
    check(!batteryOnly.batteryKnown == false && batteryOnly.knownCount() == 4,
        "battery is always a known reading");

    // blocking app-op / bucket
    ProtectionScore.Score opIgnored =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_IGNORED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(75, opIgnored.score, "ignored app-op -> 75");
    eq(Readiness.Level.WARN, opIgnored.level, "ignored app-op -> WARN");
    ProtectionScore.Score opForeground =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_FOREGROUND, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, none);
    eq(75, opForeground.score, "foreground-only app-op -> 75");
    for (int b : new int[] {ServiceDoctor.BUCKET_RARE, ServiceDoctor.BUCKET_RESTRICTED,
        ServiceDoctor.BUCKET_NEVER}) {
      ProtectionScore.Score s =
          ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, b,
              TrackerApps.NOTIF_ALLOWED, none);
      eq(75, s.score, "demoted bucket " + b + " -> 75");
      eq(Readiness.Level.WARN, s.level, "demoted bucket " + b + " -> WARN");
    }

    // alert factor: notification blocked overrides an old arrived measurement
    AlertCompare.Record arrived = record(AlertCompare.STATE_ARRIVED);
    AlertCompare.Record delayed = record(AlertCompare.STATE_DELAYED);
    AlertCompare.Record missed = record(AlertCompare.STATE_MISSED);
    ProtectionScore.Score blocked =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_BLOCKED, arrived);
    eq(75, blocked.score, "blocked notifications -> alert 0 even with old arrived record");
    check(blocked.alertKnown && !blocked.alertOk, "blocked alert is a known fail");

    ProtectionScore.Score arrivedOnly =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_UNKNOWN, arrived);
    eq(100, arrivedOnly.score, "measured arrived + unknown notif op still gives alert points");
    check(arrivedOnly.alertKnown && arrivedOnly.alertOk, "arrived alert is ok");

    ProtectionScore.Score delayedScore =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, delayed);
    eq(100 - ProtectionScore.WEIGHT_ALERT + ProtectionScore.DELAYED_ALERT_POINTS, delayedScore.score,
        "delayed alert keeps partial credit");
    check(delayedScore.alertKnown && !delayedScore.alertOk, "delayed alert is not a full pass");
    eq(Readiness.Level.WARN, delayedScore.level, "delayed alert -> WARN");

    ProtectionScore.Score missedScore =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, missed);
    eq(75, missedScore.score, "missed alert -> 0 alert points");
    eq(Readiness.Level.WARN, missedScore.level, "missed alert -> WARN");

    ProtectionScore.Score unmeasured =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, AlertCompare.unmeasured());
    eq(100, unmeasured.score, "unmeasured record falls back to the notification permission only");

    ProtectionScore.Score notifUnknown =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_UNKNOWN, none);
    eq(75, notifUnknown.score, "unreadable notification state -> 0, not a pass");
    check(notifUnknown.alertKnown == false, "unreadable notification state is unknown");
    eq(Readiness.Level.INFO, notifUnknown.level, "only unknown alert -> INFO");

    // FAIL when score <= 25
    ProtectionScore.Score worst =
        ProtectionScore.evaluate(false, ServiceDoctor.APPOP_IGNORED, ServiceDoctor.BUCKET_RARE,
            TrackerApps.NOTIF_BLOCKED, none);
    eq(0, worst.score, "all failing -> 0");
    eq(Readiness.Level.FAIL, worst.level, "0 -> FAIL");

    // average
    eq(0, ProtectionScore.average(null), "average(null) = 0");
    eq(0, ProtectionScore.average(new ArrayList<ProtectionScore.Score>()), "average(empty) = 0");
    List<ProtectionScore.Score> list =
        Arrays.asList(full, batteryOnly, null, unknown);
    eq(75, ProtectionScore.average(list), "average skips null: (100 + 75 + 50) / 3 = 75");
    eq("", ProtectionScore.factorLine(null), "factorLine(null) blank");
    check(ProtectionScore.badge(null).contains("0"), "badge(null) is 0");
    eq(100, ProtectionScore.MAX_SCORE, "max score 100");
    eq(25, ProtectionScore.WEIGHT_ALERT, "four equal 25-point weights");
  }

  private static AlertCompare.Record record(int state) {
    AlertCompare.Record r =
        AlertCompare.measured(state, 1_800_000_000_000L, 5, "OPPO OPD2515", "Android 15 · ColorOS");
    check(r != null, "test record built: " + state);
    return r;
  }

  private static void adbCommands() {
    eq(2, AdbDoctor.GMS_RESTRICT_BASE_LINES, "GMS block has read + change lines");
    eq("adb shell settings get secure google_restric_info", AdbDoctor.gmsRestrictRead(),
        "GMS restriction read literal");
    eq("adb shell settings put secure google_restric_info 0", AdbDoctor.gmsRestrictOff(),
        "GMS restriction off literal");
    eq(AdbDoctor.gmsRestrictRead(), AdbDoctor.colorosGmsReadScript(),
        "colorosGmsReadScript is the read line only");
    eq(AdbDoctor.gmsRestrictOff(), AdbDoctor.colorosGmsFixScript(),
        "colorosGmsFixScript is the 0 line only");
    check(!AdbDoctor.colorosGmsReadScript().contains("put")
            && !AdbDoctor.colorosGmsReadScript().contains("delete"),
        "GMS read line never writes");
    check(AdbDoctor.colorosGmsFixScript().contains("google_restric_info 0"),
        "GMS change line sets 0");
    eq("adb shell settings put secure deepsleep_switch_state 1", AdbDoctor.colorosSleepOn(),
        "Sleep on literal");
    eq("adb shell settings delete secure deepsleep_switch_state", AdbDoctor.colorosSleepDelete(),
        "Sleep delete literal");
    eq(AdbDoctor.colorosSleepOff(), AdbDoctor.colorosFixScript(null),
        "existing v0.2.3 fix script is unchanged");

    // The new UI blocks never run anything and add no permission (source contract).
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("Lang.t(\"adb_gms_label\")")
            && perm.contains("final String gmsRead = AdbDoctor.colorosGmsReadScript();")
            && perm.contains("final String gmsFix = AdbDoctor.colorosGmsFixScript();")
            && perm.contains("Lang.t(\"adb_gms_fix_caption\")"),
        "ADB card wires the GMS read block and the separate 0-change block");
    check(perm.contains("ColorOsState.decode(colorOsStateRaw)")
            && perm.contains("ColorOsState.savedLine(origState, TimeZone.getDefault())")
            && perm.contains("ColorOsState.restoreCommand(origState)")
            && perm.contains("coloros_restore_copy")
            && perm.contains("saveColorOsOriginal(ov)")
            && perm.contains("Lang.t(\"heartbeat_btn\")")
            && perm.contains("AlertCompare.heartbeatLine(heartbeat, TimeZone.getDefault())")
            && perm.contains("this::recordHeartbeat"),
        "ADB card wires the saved original value, restore copy and alert heartbeat");
    check(!perm.contains("Runtime.getRuntime") && !perm.contains("exec(") && !perm.contains("startActivity"),
        "the new copy-only blocks never execute a command or open an activity");
    check(perm.indexOf("Lang.t(\"adb_gms_label\")") > perm.indexOf("Lang.t(\"adb_coloros_fix_caption\")")
            && perm.indexOf("Lang.t(\"adb_gms_fix_caption\")") < perm.indexOf("Lang.t(\"coloros_save_label\")")
            && perm.indexOf("Lang.t(\"coloros_restore_caption\")") < perm.indexOf("Lang.t(\"heartbeat_label\")"),
        "GMS, save/restore and heartbeat blocks sit in order under the ColorOS fix block");
    String manifest = readQuiet("AndroidManifest.xml");
    eq(3, count(manifest, "<uses-permission "), "still exactly three permissions (no new one)");
    check(!manifest.contains("<receiver"), "no receiver added for v0.2.4");
    eq(1, count(manifest, "<service"), "still the single tile service");
  }

  /**
   * v0.2.6: "75점 미만" filter / "점수 낮은 순" sort rules and the per-factor action plan behind
   * the tapped score badge (battery / app-op / standby bucket / alert — commands copy-only).
   */
  private static void v026ScoreAndActions() {
    Lang.setActive("ko");
    eq(75, ProtectionScore.LOW_SCORE_THRESHOLD, "low-score threshold is 75");
    check(!ProtectionScore.isLowScore(null) && !ProtectionScore.isLowScore(-1),
        "null / negative scores are never low");
    check(ProtectionScore.isLowScore(0) && ProtectionScore.isLowScore(74),
        "0 and 74 are below the threshold");
    check(!ProtectionScore.isLowScore(75) && !ProtectionScore.isLowScore(100),
        "75 and 100 are not below the threshold");

    ProtectionScore.Score ok =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_ALLOWED, null);
    ProtectionScore.Score low =
        ProtectionScore.evaluate(false, ServiceDoctor.APPOP_IGNORED, ServiceDoctor.BUCKET_UNKNOWN,
            TrackerApps.NOTIF_ALLOWED, null);
    check(!ProtectionScore.belowOk(ok) && ProtectionScore.belowOk(low) && !ProtectionScore.belowOk(null),
        "belowOk matches the 75 threshold and is null-safe");
    check(low.score < 75, "a battery-limited, restricted app scores under 75 (" + low.score + ")");

    // ---- lowScoreFirst: ascending score, unscored last, tie by name then package
    List<String> pkgs = Arrays.asList("com.a.high", "com.b.none", "com.c.low1", "com.d.mid",
        "com.e.low2", "com.f.low1");
    java.util.Map<String, Integer> scores = new java.util.HashMap<>();
    scores.put("com.a.high", 100);
    scores.put("com.c.low1", 50);
    scores.put("com.d.mid", 75);
    scores.put("com.e.low2", 50);
    scores.put("com.f.low1", 25);
    // com.b.none has no score entry (not installed) -> last
    java.util.Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.a.high", "Alpha");
    labels.put("com.d.mid", "Delta");
    labels.put("com.c.low1", "Zulu");
    labels.put("com.e.low2", "Bravo");
    labels.put("com.f.low1", "Charlie");
    eq(Arrays.asList("com.f.low1", "com.e.low2", "com.c.low1", "com.d.mid", "com.a.high", "com.b.none"),
        ProtectionScore.lowScoreFirst(pkgs, scores, labels),
        "lowScoreFirst sorts by score then name, unscored last");
    // same score, same label -> package name decides; null labels -> package name
    java.util.Map<String, Integer> tie = new java.util.HashMap<>();
    tie.put("com.z.one", 40);
    tie.put("com.a.two", 40);
    eq(Arrays.asList("com.a.two", "com.z.one"),
        ProtectionScore.lowScoreFirst(Arrays.asList("com.z.one", "com.a.two"), tie, null),
        "tie without labels falls back to package name");
    check(ProtectionScore.lowScoreFirst(null, scores, labels).isEmpty(), "null list -> empty");
    eq(Arrays.asList("com.a.high", "com.b.none"),
        ProtectionScore.lowScoreFirst(Arrays.asList("com.a.high", null, "com.b.none"), null, null),
        "null scores/labels keep order and skip null entries");
    // negative stored score is treated as unscored, never as the lowest
    java.util.Map<String, Integer> neg = new java.util.HashMap<>();
    neg.put("com.a.one", -5);
    neg.put("com.b.two", 60);
    eq(Arrays.asList("com.b.two", "com.a.one"),
        ProtectionScore.lowScoreFirst(Arrays.asList("com.a.one", "com.b.two"), neg, null),
        "negative score counts as unscored");

    // ---- filterLowScore / countBelowOk
    eq(Arrays.asList("com.c.low1", "com.e.low2", "com.f.low1"),
        ProtectionScore.filterLowScore(pkgs, scores, true),
        "75점 미만 filter keeps only real scores under 75 (unscored hidden)");
    eq(6, ProtectionScore.filterLowScore(pkgs, scores, false).size(),
        "filter off keeps every non-null row");
    eq(3, ProtectionScore.filterLowScore(pkgs, scores, true).size(), "low filter count");
    check(ProtectionScore.filterLowScore(null, scores, true).isEmpty(), "null ordered -> empty");
    check(ProtectionScore.filterLowScore(pkgs, null, true).isEmpty(), "null scores -> nothing low");
    eq(3, ProtectionScore.countBelowOk(Arrays.asList("com.c.low1", "com.e.low2", "com.f.low1", "com.c.low1", "com.a.high"), scores),
        "countBelowOk dedupes and counts only under 75");
    eq(0, ProtectionScore.countBelowOk(null, scores), "countBelowOk null -> 0");

    // ---- actionPlan: full pass -> four ✓ factors and no buttons
    List<ProtectionScore.Factor> fullPlan = ProtectionScore.actionPlan(ok, "com.kakao.talk");
    eq(4, fullPlan.size(), "four factors in order");
    eq("protect_factor_battery", fullPlan.get(0).key, "factor 1 battery");
    eq("protect_factor_appop", fullPlan.get(1).key, "factor 2 app-op");
    eq("protect_factor_bucket", fullPlan.get(2).key, "factor 3 bucket");
    eq("protect_factor_alert", fullPlan.get(3).key, "factor 4 alert");
    for (ProtectionScore.Factor f : fullPlan) {
      check(f.ok && f.known && "✓".equals(f.glyph()) && "protect_state_ok".equals(f.stateKey) && f.actions.isEmpty(),
          "full pass has no action: " + f.key);
    }

    // ---- low score: battery fail -> jump battery; app-op fail -> allow copy; bucket unknown ->
    //      read + active copy; alert allowed -> none
    List<ProtectionScore.Factor> lowPlan = ProtectionScore.actionPlan(low, "com.kakao.talk");
    ProtectionScore.Factor battery = lowPlan.get(0);
    check(!battery.ok && "protect_state_fail".equals(battery.stateKey) && battery.actions.size() == 1
            && ProtectionScore.ACTION_JUMP_BATTERY.equals(battery.actions.get(0).kind)
            && "protect_action_battery".equals(battery.actions.get(0).labelKey),
        "battery failure leads to the battery settings screen");
    ProtectionScore.Factor appOp = lowPlan.get(1);
    check(!appOp.ok && appOp.known && appOp.actions.size() == 1
            && ProtectionScore.ACTION_COPY.equals(appOp.actions.get(0).kind)
            && "adb shell cmd appops set com.kakao.talk RUN_ANY_IN_BACKGROUND allow".equals(appOp.actions.get(0).command),
        "app-op failure copies the exact allow line");
    ProtectionScore.Factor bucket = lowPlan.get(2);
    check(!bucket.ok && !bucket.known && "?".equals(bucket.glyph())
            && "protect_state_unknown".equals(bucket.stateKey) && bucket.actions.size() == 2
            && "adb shell am get-standby-bucket com.kakao.talk".equals(bucket.actions.get(0).command)
            && "adb shell am set-standby-bucket com.kakao.talk active".equals(bucket.actions.get(1).command),
        "unknown bucket offers the read and active-bucket copy lines");
    check(lowPlan.get(3).ok && lowPlan.get(3).actions.isEmpty(), "allowed alert has no action");

    // ---- unknown app-op: read line first, then allow; blocked alert -> notification settings
    ProtectionScore.Score unknownOp =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_UNKNOWN, ServiceDoctor.BUCKET_ACTIVE,
            TrackerApps.NOTIF_BLOCKED, null);
    List<ProtectionScore.Factor> unknownPlan = ProtectionScore.actionPlan(unknownOp, "com.a.b");
    ProtectionScore.Factor uOp = unknownPlan.get(1);
    check(!uOp.known && uOp.actions.size() == 2
            && "adb shell cmd appops get com.a.b RUN_ANY_IN_BACKGROUND".equals(uOp.actions.get(0).command)
            && "protect_action_read".equals(uOp.actions.get(0).labelKey)
            && uOp.actions.get(1).command.endsWith("RUN_ANY_IN_BACKGROUND allow"),
        "unknown app-op offers read then allow");
    ProtectionScore.Factor alert = unknownPlan.get(3);
    check(!alert.ok && alert.known && alert.actions.size() == 1
            && ProtectionScore.ACTION_JUMP_NOTIF.equals(alert.actions.get(0).kind),
        "blocked alert leads to the notification settings screen");

    // ---- delayed alert measurement: alert is a known fail and still offers notification settings
    AlertCompare.Record delayed = new AlertCompare.Record(AlertCompare.STATE_DELAYED, 1000L, 5, "", "");
    ProtectionScore.Score delayedScore =
        ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED, ServiceDoctor.BUCKET_UNKNOWN,
            TrackerApps.NOTIF_ALLOWED, delayed);
    ProtectionScore.Factor delayedAlert = ProtectionScore.actionPlan(delayedScore, "com.a.b").get(3);
    check(!delayedAlert.ok && delayedAlert.known
            && ProtectionScore.ACTION_JUMP_NOTIF.equals(delayedAlert.actions.get(0).kind),
        "a delayed alert is a known fail with the alert-settings step");

    // ---- invalid package: copy commands are blank (no injection), buttons are disabled in UI
    List<ProtectionScore.Factor> badPlan = ProtectionScore.actionPlan(low, "com.a.b;rm -rf /");
    for (ProtectionScore.Factor f : badPlan) {
      for (ProtectionScore.FactorAction a : f.actions) {
        if (ProtectionScore.ACTION_COPY.equals(a.kind)) {
          eq("", a.command, "invalid package yields no copy command");
        }
      }
    }
    check(ProtectionScore.actionPlan(null, "com.a.b").isEmpty(), "null score -> no plan");
    eq("", BatteryWhitelist.appOpAllowLine("bad;rm"), "appOpAllowLine rejects injection");
    eq("", BatteryWhitelist.standbyBucketActiveLine("bad;rm"), "standbyBucketActiveLine rejects injection");
    eq("adb shell cmd appops set com.a.b RUN_ANY_IN_BACKGROUND allow",
        BatteryWhitelist.appOpAllowLine("com.a.b"), "appOpAllowLine builds the allow line");
    eq("adb shell am set-standby-bucket com.a.b active",
        BatteryWhitelist.standbyBucketActiveLine("com.a.b"), "standbyBucketActiveLine builds the active line");
    eq(BatteryWhitelist.keepAliveScript(java.util.Collections.singletonList("com.a.b")),
        BatteryWhitelist.appOpAllowLine("com.a.b") + "\n" + BatteryWhitelist.standbyBucketActiveLine("com.a.b")
            + "\n" + BatteryWhitelist.ADB_ADD_PREFIX + "com.a.b",
        "keepAliveScript reuses the per-package line helpers (same text)");

    // ---- six languages: every score dialog string exists and formats
    for (String code : Lang.CODES) {
      for (String k : new String[] {"protect_badge_desc", "protect_dialog_title", "protect_dialog_caption",
          "protect_state_ok", "protect_state_fail", "protect_state_unknown", "protect_action_battery",
          "protect_action_notif", "protect_action_allow", "protect_action_read", "protect_action_bucket",
          "protect_action_copied", "protect_score_tap_caption", "notify_sort_low", "notify_sort_low_desc",
          "notify_filter_low", "notify_filter_low_desc", "notify_zero_low_cause"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k) && !Lang.t(code, k).trim().isEmpty(),
            code + " translates " + k);
      }
      String badge = Lang.format(code, "protect_badge_desc", "Kakao", 62);
      check(badge.contains("Kakao") && badge.contains("62"), code + " badge desc formats name + score");
      String title = Lang.format(code, "protect_dialog_title", "Kakao", 62);
      check(title.contains("Kakao") && title.contains("62"), code + " dialog title formats name + score");
      String lowChip = Lang.format(code, "notify_filter_low", 3);
      check(lowChip.contains("3") && lowChip.contains("75"), code + " filter chip shows 75 and count " + lowChip);
      String lowCause = Lang.format(code, "notify_zero_low_cause", 5);
      check(lowCause.contains("5"), code + " low zero cause formats the total");
    }
    Lang.setActive("ko");
    eq("보호 62점", Lang.f("protect_score_badge", 62), "existing badge wording unchanged");
  }

  /**
   * v0.2.7: honest parsing of pasted standby-bucket / app-op / GMS check readings (ScoreReading),
   * the light per-app score history (ScoreHistory) and how a pasted reading raises the real
   * ProtectionScore — unknown stays ?, never green.
   */
  private static void v027ReadingsAndHistory() {
    final long now = 1_798_500_000_000L; // 2026-12-29
    // ---- 1. labeled transcript (two lines from trackedBatteryReadScript)
    String labeled = "Buckets: com.kakao.talk: 10\r\nRUN_ANY_IN_BACKGROUND: allow\r\n";
    java.util.Map<String, ScoreReading.Reading> r1 = ScoreReading.parse(labeled, null, now);
    eq(1, r1.size(), "labeled bucket + app-op lines make one app reading");
    ScoreReading.Reading a = r1.get("com.kakao.talk");
    check(a != null && a.bucket == ServiceDoctor.BUCKET_ACTIVE && a.appOp == ServiceDoctor.APPOP_ALLOWED
            && a.atMs == now && a.bucketKnown() && a.appOpKnown(),
        "bucket 10 (active) and app-op allow are read for the labeled package");

    // ---- 2. command lines carry the package for bare values (a whole terminal transcript)
    String transcript = "adb shell am get-standby-bucket com.kakao.talk\n10\n"
        + "adb shell cmd appops get com.kakao.talk RUN_ANY_IN_BACKGROUND\nRUN_ANY_IN_BACKGROUND: ignore; time=+1h2m ago\n";
    java.util.Map<String, ScoreReading.Reading> r2 = ScoreReading.parse(transcript, null, now);
    ScoreReading.Reading b = r2.get("com.kakao.talk");
    check(b != null && b.bucket == ServiceDoctor.BUCKET_ACTIVE && b.appOp == ServiceDoctor.APPOP_IGNORED,
        "command lines attribute the bare bucket and the ignore app-op to the package");

    String bareBucket = "adb shell am get-standby-bucket com.kakao.talk\nworking set\n";
    ScoreReading.Reading c = ScoreReading.parse(bareBucket, null, now).get("com.kakao.talk");
    check(c != null && c.bucket == ServiceDoctor.BUCKET_WORKING_SET && c.appOp == ServiceDoctor.APPOP_UNKNOWN,
        "bare keyword 'working set' after the command sets only the bucket");

    // ---- 3. bare values in the single-app dialog use the context package and value domain
    ScoreReading.Reading ctxBucket = ScoreReading.parse("10", "com.kakao.talk", now).get("com.kakao.talk");
    check(ctxBucket != null && ctxBucket.bucket == ServiceDoctor.BUCKET_ACTIVE, "bare 10 -> bucket active for the dialog app");
    ScoreReading.Reading ctxOp = ScoreReading.parse("allow", "com.kakao.talk", now).get("com.kakao.talk");
    check(ctxOp != null && ctxOp.appOp == ServiceDoctor.APPOP_ALLOWED, "bare allow -> app-op allowed for the dialog app");
    check(ScoreReading.parse("10", null, now).isEmpty(), "bare value without a package is never attributed");
    check(ScoreReading.parse("10", "not a package!", now).isEmpty(), "invalid context package is refused");

    // ---- 4. GMS push-check output: whitelist dump lines are ignored, GMS bucket 40 is read
    String gms = "adb shell \"dumpsys deviceidle whitelist\" | findstr com.google\n"
        + "user,com.google.android.gms,10059,0\n"
        + "adb shell am get-standby-bucket com.google.android.gms\n40\n";
    java.util.Map<String, ScoreReading.Reading> rGms = ScoreReading.parse(gms, null, now);
    eq(1, rGms.size(), "GMS check output yields one reading (the bucket line)");
    ScoreReading.Reading g = rGms.get(AdbDoctor.GMS_PACKAGE);
    check(g != null && g.bucket == ServiceDoctor.BUCKET_RARE && !g.appOpKnown(),
        "GMS restricted bucket 40 is read; the whitelist dump line is not a reading");

    // ---- 5. google_restric_info output is never misread as an app-op of the previous app
    String gmsRestrict = "adb shell settings get secure google_restric_info\n0\n";
    check(ScoreReading.parse(gmsRestrict, "com.kakao.talk", now).isEmpty(),
        "google_restric_info 0 is not taken as app-op allow for the context app");
    check(ScoreReading.parse("settings get secure deepsleep_switch_state\n0\n", "com.kakao.talk", now).isEmpty(),
        "other settings get outputs are ignored too");

    // ---- 6. honest failures: unknown bucket / mode stay unknown and are not stored
    for (String bad : new String[] {
        "Buckets: com.kakao.talk: 99", "Buckets: com.kakao.talk: 7", "com.kakao.talk: battery",
        "RUN_ANY_IN_BACKGROUND: deny", "RUN_ANY_IN_BACKGROUND: errored", "RUN_ANY_IN_BACKGROUND: 2",
        "RUN_ANY_IN_BACKGROUND: 9", "Buckets: ../evil: 10", "Buckets: a;rm -rf /: 10",
        "Buckets: com.kakao.talk:", "RUN_ANY_IN_BACKGROUND:", "No operations."}) {
      check(ScoreReading.parse(bad, null, now).isEmpty(), "unparseable line is ignored: " + bad);
    }
    ScoreReading.Reading fg = ScoreReading.parse("RUN_ANY_IN_BACKGROUND: foreground", "com.kakao.talk", now).get("com.kakao.talk");
    check(fg != null && fg.appOp == ServiceDoctor.APPOP_FOREGROUND && !ServiceDoctor.appOpGood(fg.appOp),
        "foreground is a real known mode that does not allow the background");
    ScoreReading.Reading numeric = ScoreReading.parse("RUN_ANY_IN_BACKGROUND: 3", "com.kakao.talk", now).get("com.kakao.talk");
    check(numeric != null && numeric.appOp == ServiceDoctor.APPOP_DEFAULT, "numeric app-op 3 -> default");
    for (String[] pair : new String[][] {
        {"exempted", "5"}, {"active", "10"}, {"working_set", "20"}, {"frequent", "30"},
        {"rare", "40"}, {"restricted", "45"}, {"never", "50"}}) {
      eq(Integer.parseInt(pair[1]), ScoreReading.bucketValue(pair[0]), "bucket keyword " + pair[0]);
      eq(Integer.parseInt(pair[1]), ScoreReading.bucketValue(pair[1]), "bucket number " + pair[1]);
    }
    eq(ServiceDoctor.BUCKET_UNKNOWN, ScoreReading.bucketValue("0"), "0 is not a bucket");
    eq(ServiceDoctor.APPOP_UNKNOWN, ScoreReading.appOpMode("5"), "5 is not an app-op mode");
    eq(ServiceDoctor.APPOP_UNKNOWN, ScoreReading.appOpMode("deny"), "deny is not a readable mode");

    // ---- 7. case-insensitive markers, ANSI escapes stripped, multiple apps in one paste
    String multi = "\u001b[32mBUCKETS: com.kakao.talk: rare\u001b[0m\n"
        + "run_any_in_background: ALLOW\n"
        + "Buckets: com.android.chrome: 5\nRUN_ANY_IN_BACKGROUND: default\n";
    java.util.Map<String, ScoreReading.Reading> rMulti = ScoreReading.parse(multi, null, now);
    eq(2, rMulti.size(), "two labeled apps in one paste");
    check(rMulti.get("com.kakao.talk").bucket == ServiceDoctor.BUCKET_RARE
            && rMulti.get("com.kakao.talk").appOp == ServiceDoctor.APPOP_ALLOWED
            && rMulti.get("com.android.chrome").bucket == ServiceDoctor.BUCKET_EXEMPTED
            && rMulti.get("com.android.chrome").appOp == ServiceDoctor.APPOP_DEFAULT,
        "case-insensitive markers + ANSI escapes parse both apps");
    check(ScoreReading.parse(null, "com.kakao.talk", now).isEmpty()
            && ScoreReading.parse("", null, now).isEmpty()
            && ScoreReading.parse("   \n\n  ", null, now).isEmpty(),
        "null / blank pastes give no reading");
    StringBuilder huge = new StringBuilder();
    for (int i = 0; i < ScoreReading.MAX_TEXT_CHARS + 500; i++) huge.append('x');
    check(ScoreReading.parse(huge.toString(), null, now).isEmpty(), "oversized garbage never throws");

    // ---- 8. codec: only pkg + two readings + time, validated on read
    java.util.LinkedHashMap<String, ScoreReading.Reading> store = new java.util.LinkedHashMap<>();
    store.put("com.kakao.talk", new ScoreReading.Reading(ServiceDoctor.BUCKET_ACTIVE, ServiceDoctor.APPOP_ALLOWED, now));
    store.put("com.google.android.gms", new ScoreReading.Reading(ServiceDoctor.BUCKET_RESTRICTED, ServiceDoctor.APPOP_UNKNOWN, now - 1000L));
    String encoded = ScoreReading.encode(store);
    check(encoded.startsWith("v1\n") && encoded.contains("com.kakao.talk|10|0|" + now)
            && encoded.contains("com.google.android.gms|45|-1|" + (now - 1000L))
            && !encoded.contains("Buckets") && !encoded.contains("allow") && !encoded.contains("RUN_ANY"),
        "codec holds only package | bucket | appOp | time: " + encoded);
    java.util.LinkedHashMap<String, ScoreReading.Reading> back = ScoreReading.decode(encoded);
    eq(store, back, "reading codec round-trips");
    eq("", ScoreReading.encode(new java.util.LinkedHashMap<>()), "empty map encodes to blank");
    java.util.LinkedHashMap<String, ScoreReading.Reading> emptyOnly = new java.util.LinkedHashMap<>();
    emptyOnly.put("com.kakao.talk", new ScoreReading.Reading(ServiceDoctor.BUCKET_UNKNOWN, ServiceDoctor.APPOP_UNKNOWN, now));
    eq("", ScoreReading.encode(emptyOnly), "a reading with no known value is not stored");
    for (String bad : new String[] {
        null, "", "v2\ncom.kakao.talk|10|0|1", "v1", "v1\ncom.kakao.talk|99|0|1", "v1\ncom.kakao.talk|10|2|1",
        "v1\ncom.kakao.talk|10|0|-5", "v1\ncom.kakao.talk|10|0|" + (BackupStamp.MAX_AT_MS + 1),
        "v1\ncom.kakao.talk|10|0|abc", "v1\ncom.kakao.talk|10|0", "v1\n../evil|10|0|1",
        "v1\ncom.kakao.talk|-1|-1|1", "v1\nnot a package|10|0|1"}) {
      check(ScoreReading.decode(bad).isEmpty(), "decode rejects: " + bad);
    }
    StringBuilder many = new StringBuilder("v1");
    for (int i = 0; i < ScoreReading.MAX_APPS + 20; i++) many.append("\npkg").append(i).append(".app|10|-1|").append(now);
    eq(ScoreReading.MAX_APPS, ScoreReading.decode(many.toString()).size(), "decode caps at MAX_APPS");
    StringBuilder oversized = new StringBuilder("v1\n");
    for (int i = oversized.length(); i < ScoreReading.MAX_ENCODED_CHARS + 200; i++) oversized.append(' ');
    oversized.append("com.kakao.talk|10|-1|").append(now);
    check(ScoreReading.decode(oversized.toString()).isEmpty(), "text past MAX_ENCODED_CHARS is not read");

    // ---- 9. the pasted reading fills the ? factor of the REAL score (unknown stays ?, never green)
    ProtectionScore.Score unknown = ProtectionScore.evaluate(true, ServiceDoctor.APPOP_UNKNOWN,
        ServiceDoctor.BUCKET_UNKNOWN, TrackerApps.NOTIF_ALLOWED, null);
    eq(50, unknown.score, "battery + alert only while app-op and bucket are ?");
    eq(Readiness.Level.INFO, unknown.level, "unknown factors never turn green (INFO)");
    check(!unknown.perfect() && !unknown.appOpKnown && !unknown.bucketKnown && ProtectionScore.factorLine(unknown).contains("?"),
        "unknown app-op / bucket are shown as ?");
    ScoreReading.Reading pasted = store.get("com.google.android.gms");
    int effOp = pasted.appOpKnown() ? pasted.appOp : ServiceDoctor.APPOP_UNKNOWN;
    int effBucket = pasted.bucketKnown() ? pasted.bucket : ServiceDoctor.BUCKET_UNKNOWN;
    ProtectionScore.Score filled = ProtectionScore.evaluate(true, effOp, effBucket, TrackerApps.NOTIF_ALLOWED, null);
    eq(50, filled.score, "pasted restricted bucket (45) is a known fail: 25 battery + 25 alert, 0 bucket");
    eq(Readiness.Level.WARN, filled.level, "known fail is WARN, not green");
    check(filled.bucketKnown && !filled.bucketOk && !filled.appOpKnown, "bucket filled as fail, app-op still ?");
    ProtectionScore.Score perfect = ProtectionScore.evaluate(true, ServiceDoctor.APPOP_ALLOWED,
        ServiceDoctor.BUCKET_ACTIVE, TrackerApps.NOTIF_ALLOWED, null);
    eq(100, perfect.score, "pasted allow + active reach 100");
    ez(Readiness.Level.OK, perfect.level, "all four real passes read OK");
    check(perfect.perfect(), "perfect() true only with all four real passes");

    // ---- 10. score history: record only on change or a new day, light codec
    java.util.List<String> tracked = Arrays.asList("com.kakao.talk", "com.android.chrome");
    java.util.Map<String, Integer> scores = new java.util.LinkedHashMap<>();
    scores.put("com.kakao.talk", 62);
    scores.put("com.android.chrome", 75);
    String h1 = ScoreHistory.record("", tracked, scores, now, ScoreHistory.dayNumber(now));
    eq(1, ScoreHistory.entries(h1, "com.kakao.talk").size(), "first record adds one entry");
    eq(62, ScoreHistory.latestScore(h1, "com.kakao.talk"), "latest score is read back");
    eq("62", ScoreHistory.shortTrend(ScoreHistory.entries(h1, "com.kakao.talk")), "single entry trend is its score");
    eq(h1, ScoreHistory.record(h1, tracked, scores, now + 60_000L, ScoreHistory.dayNumber(now + 60_000L)),
        "same score on the same day adds nothing (idempotent)");
    scores.put("com.kakao.talk", 87);
    long day1 = ScoreHistory.dayNumber(now);
    String h2 = ScoreHistory.record(h1, tracked, scores, now + 120_000L, day1);
    eq(2, ScoreHistory.entries(h2, "com.kakao.talk").size(), "a changed score appends one entry");
    java.util.List<ScoreHistory.Entry> hist = ScoreHistory.entries(h2, "com.kakao.talk");
    eq("62 → 87 (+25)", ScoreHistory.shortTrend(hist), "trend reads 62 → 87 (+25)");
    eq(25, ScoreHistory.delta(hist), "delta is +25");
    eq(h2, ScoreHistory.record(h2, tracked, scores, now + 180_000L, day1), "unchanged again adds nothing");
    String h3 = ScoreHistory.record(h2, tracked, scores, now + 86_400_000L, day1 + 1);
    eq(3, ScoreHistory.entries(h3, "com.kakao.talk").size(), "same score on a new day appends a dated entry");
    eq("87 → 87 (0)", ScoreHistory.shortTrend(ScoreHistory.entries(h3, "com.kakao.talk")), "same-score new day shows 0 change");
    scores.put("com.kakao.talk", 70);
    String h4 = ScoreHistory.record(h3, tracked, scores, now + 2 * 86_400_000L, day1 + 2);
    eq("87 → 70 (-17)", ScoreHistory.shortTrend(ScoreHistory.entries(h4, "com.kakao.talk")), "negative change is signed");
    eq(3, ScoreHistory.tail(ScoreHistory.entries(h4, "com.kakao.talk"), 3).size(), "tail keeps the newest 3");
    eq(87, ScoreHistory.tail(ScoreHistory.entries(h4, "com.kakao.talk"), 3).get(0).score, "tail is oldest first among the kept");

    // ---- 11. history rules: tracked only, invalid ignored, caps
    java.util.Map<String, Integer> badScores = new java.util.LinkedHashMap<>();
    badScores.put("com.kakao.talk", 101);
    badScores.put("com.android.chrome", -5);
    badScores.put("../evil", 50);
    eq("", ScoreHistory.record("", tracked, badScores, now, day1), "out-of-range score / invalid package is ignored");
    java.util.List<String> oneTracked = Arrays.asList("com.kakao.talk");
    java.util.Map<String, Integer> oneScore = new java.util.LinkedHashMap<>();
    oneScore.put("com.kakao.talk", 90);
    String pruned = ScoreHistory.record(h4, oneTracked, oneScore, now + 3 * 86_400_000L, day1 + 3);
    check(ScoreHistory.entries(pruned, "com.android.chrome").isEmpty()
            && ScoreHistory.latestScore(pruned, "com.kakao.talk") == 90,
        "history for an app no longer tracked is dropped; tracked app gets its new score");
    String keepUninstalled = ScoreHistory.record(h2, tracked, new java.util.LinkedHashMap<>(), now + 200_000L, day1);
    eq(2, ScoreHistory.entries(keepUninstalled, "com.kakao.talk").size(),
        "a tracked app with no current score (uninstalled) keeps its history");
    // per-app cap 6: 8 changes -> newest 6 kept in ascending order
    String capped = "";
    for (int i = 1; i <= 8; i++) {
      java.util.Map<String, Integer> sc = new java.util.LinkedHashMap<>();
      sc.put("com.kakao.talk", 50 + i);
      capped = ScoreHistory.record(capped, oneTracked, sc, now + i * 1000L, day1);
    }
    java.util.List<ScoreHistory.Entry> cappedList = ScoreHistory.entries(capped, "com.kakao.talk");
    eq(ScoreHistory.MAX_PER_APP, cappedList.size(), "MAX_PER_APP entries per app");
    eq(53, cappedList.get(0).score, "oldest kept entry is the 3rd change");
    eq(58, cappedList.get(cappedList.size() - 1).score, "newest entry is the last change");
    // app cap 60
    java.util.List<String> manyTracked = new ArrayList<>();
    java.util.Map<String, Integer> manyScores = new java.util.LinkedHashMap<>();
    for (int i = 0; i < 65; i++) {
      String pkg = "com.example.app" + i;
      manyTracked.add(pkg);
      manyScores.put(pkg, 50 + (i % 40));
    }
    String manyEncoded = ScoreHistory.record("", manyTracked, manyScores, now, day1);
    eq(ScoreHistory.MAX_APPS, ScoreHistory.decode(manyEncoded).size(), "MAX_APPS apps kept");
    check(ScoreHistory.decode(manyEncoded).containsKey("com.example.app0")
            && !ScoreHistory.decode(manyEncoded).containsKey("com.example.app64"),
        "with equal times the cap keeps the first 60 by package name (deterministic)");
    check(manyEncoded.length() <= ScoreHistory.MAX_ENCODED_CHARS, "encoded history respects MAX_ENCODED_CHARS");
    // day number: KST offset
    eq(0L, ScoreHistory.dayNumber(86_399_999L, 0), "23:59 UTC is day 0");
    eq(1L, ScoreHistory.dayNumber(86_400_000L, 0), "00:00 UTC is day 1");
    eq(1L, ScoreHistory.dayNumber(15L * 3_600_000L, 9 * 3_600_000), "15:00 UTC is the next KST day");
    // malformed history never guesses
    for (String bad : new String[] {
        "v2\ncom.kakao.talk|50|1", "v1", "v1\ncom.kakao.talk|101|1", "v1\ncom.kakao.talk|-1|1",
        "v1\ncom.kakao.talk|50|-1", "v1\ncom.kakao.talk|50|" + (BackupStamp.MAX_AT_MS + 1),
        "v1\ncom.kakao.talk|abc|1", "v1\n../evil|50|1", "v1\ncom.kakao.talk|50", "garbage"}) {
      check(ScoreHistory.decode(bad).isEmpty(), "history decode rejects: " + bad);
    }
    eq("", ScoreHistory.shortTrend(null), "null history trend is blank");
    eq("", ScoreHistory.shortTrend(new ArrayList<>()), "empty history trend is blank");
    eq(0, ScoreHistory.delta(new ArrayList<>()), "delta of fewer than 2 entries is 0");
    check(ScoreHistory.encode(null).isEmpty(), "null history encodes to blank");

    // ---- 12. UI wiring contract (paste dialog, readings, history line)
    String mainSrc = readQuiet("src/dev/warage/padguard/MainActivity.java");
    check(mainSrc.contains("private void showPasteReadingsDialog(final String pkg, final String label)")
            && mainSrc.contains("ScoreReading.parse(text, pkg, System.currentTimeMillis())")
            && mainSrc.contains("scoreReadings.putAll(parsed);")
            && mainSrc.contains("Lang.t(\"protect_action_paste\")")
            && mainSrc.contains("Lang.f(\"protect_paste_bucket\"")
            && mainSrc.contains("Lang.f(\"protect_paste_appop\"")
            && mainSrc.contains("ScoreHistory.record(")
            && mainSrc.contains("ScoreHistory.shortTrend(shown)")
            && mainSrc.contains("Lang.f(\"protect_history_trend\"")
            && mainSrc.contains("P_SCORE_READINGS = \"score_readings_v1\"")
            && mainSrc.contains("P_SCORE_HISTORY = \"score_history_v1\""),
        "MainActivity wires the paste readings dialog, pasted-reading captions and score trend");
    check(mainSrc.contains("ServiceDoctor.appOpKnown(liveOp)")
            && mainSrc.contains("ServiceDoctor.knownBucket(liveBucket)")
            && mainSrc.contains("pasted.appOpKnown() ? pasted.appOp : liveOp")
            && mainSrc.contains("pasted.bucketKnown() ? pasted.bucket : liveBucket"),
        "a live reading wins over the pasted one; the paste only fills a ? reading");
    String runner = readQuiet("tests/run-tests.sh");
    check(runner.contains("ScoreReading.java") && runner.contains("ScoreHistory.java"),
        "run-tests.sh compiles the new pure-Java classes");
  }

  /**
   * v0.2.8: score history export / delete (per app, whole), tracked-only recording audit fix,
   * pasted-reading encode null guard and the per-item selection import logic.
   */
  private static void v028HistoryAndSelection() {
    final long t0 = 1_798_529_000_000L; // 2026-12-29 15:03 KST
    final long t1 = t0 + 3_600_000L;
    final long t2 = t1 + 3_600_000L;
    final long day = ScoreHistory.dayNumber(t1);

    // ---- 1. v0.2.8 audit: record() stores only TRACKED apps' scores
    Map<String, Integer> scores = new java.util.LinkedHashMap<>();
    scores.put("com.kakao.talk", 62);
    scores.put("com.stray.untracked", 99);
    String h = ScoreHistory.record("", java.util.Arrays.asList("com.kakao.talk"), scores, t0, day);
    eq(1, ScoreHistory.appCount(h), "record keeps only the tracked app (untracked score ignored)");
    eq(1, ScoreHistory.count(h), "one recorded entry");
    eq(Integer.valueOf(62), ScoreHistory.latestScore(h, "com.kakao.talk"), "tracked app recorded");
    check(ScoreHistory.entries(h, "com.stray.untracked").isEmpty(),
        "a score for a package that is not in the tracked list is not recorded (v0.2.8 audit fix)");

    // ---- 2. count / appCount over two apps and several entries
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> map = new java.util.LinkedHashMap<>();
    map.put("com.a.app", java.util.Arrays.asList(
        new ScoreHistory.Entry("com.a.app", 62, t0), new ScoreHistory.Entry("com.a.app", 87, t2)));
    map.put("com.b.app", java.util.Arrays.asList(new ScoreHistory.Entry("com.b.app", 75, t1)));
    String enc = ScoreHistory.encode(map);
    eq(2, ScoreHistory.appCount(enc), "appCount counts apps with history");
    eq(3, ScoreHistory.count(enc), "count counts all entries");
    eq(0, ScoreHistory.appCount(""), "empty history has 0 apps");
    eq(0, ScoreHistory.count(null), "null history has 0 entries");

    // ---- 3. removeApp: per-app delete, re-encoded, idempotent when the app is absent
    String noA = ScoreHistory.removeApp(enc, "com.a.app");
    eq(1, ScoreHistory.appCount(noA), "removeApp drops one app only");
    check(ScoreHistory.entries(noA, "com.a.app").isEmpty()
            && ScoreHistory.entries(noA, "com.b.app").size() == 1,
        "the remaining app's history stays intact after removeApp");
    eq("", ScoreHistory.removeApp(noA, "com.b.app"), "removing the last app leaves an empty history");
    eq(noA, ScoreHistory.removeApp(noA, "com.missing.app"), "removing an absent app changes nothing");
    eq("", ScoreHistory.removeApp("", "com.a.app"), "removeApp on empty history is empty");
    eq("", ScoreHistory.removeApp(null, "com.a.app"), "removeApp on null history is empty");
    check(!ScoreHistory.removeApp(
            "v1\ncom.x.app|62|" + t0 + "\ncom.y.app|oops|123", "com.z.app").isEmpty(),
        "invalid stored lines are ignored and the valid entry survives removeApp of another pkg");
    eq(enc, ScoreHistory.removeApp(enc, ""), "a blank package removes nothing");
    eq(enc, ScoreHistory.removeApp(enc, null), "a null package removes nothing");

    // ---- 4. exportJson: standalone document, validated values, cleaned names
    Map<String, String> labels = new java.util.HashMap<>();
    labels.put("com.a.app", "App A");
    labels.put("com.b.app", "B\u202Eevil\nApp");
    String json = ScoreHistory.exportJson(enc, labels, "2026-12-29T07:40:00Z");
    check(json.startsWith("{\"app\":\"PadGuard\",\"type\":\"score_history\",\"schema\":1")
            && json.contains("\"exportedAt\":\"2026-12-29T07:40:00Z\"")
            && json.contains("\"apps\":[")
            && json.endsWith("]}"),
        "exportJson writes the score_history document header and apps array");
    check(json.contains("{\"package\":\"com.a.app\",\"name\":\"App A\",\"entries\":[{\"score\":62,\"at\":" + t0
            + "},{\"score\":87,\"at\":" + t2 + "}]}"),
        "exportJson writes each app's entries oldest-first with score and time only: " + json);
    check(!json.contains("\u202E") && !json.contains("\n") && json.contains("\"name\":\"Bevil App\""),
        "exportJson cleans bidi and folds newline out of the display name");
    check(json.indexOf("com.a.app") < json.indexOf("com.b.app"),
        "apps are written newest-entry-first like encode (com.a.app's latest is t2 > t1)");
    String noLabels = ScoreHistory.exportJson(enc, null, "2026-12-29T07:40:00Z");
    check(noLabels.contains("\"name\":\"com.a.app\""), "a missing label falls back to the package name");
    String badAt = ScoreHistory.exportJson(enc, null, "bad\u202Etimestamp");
    check(!badAt.contains("\u202E"), "exportJson sanitizes a hostile exportedAt (no bidi)");
    eq("{\"app\":\"PadGuard\",\"type\":\"score_history\",\"schema\":1,\"exportedAt\":\"2026-12-29T07:40:00Z\",\"apps\":[]}",
        ScoreHistory.exportJson("", null, "2026-12-29T07:40:00Z"),
        "empty history exports an empty apps array");
    check(ScoreHistory.EXPORT_TYPE.equals("score_history") && ScoreHistory.EXPORT_VERSION == 1,
        "export type and schema constants");

    // ---- 5. v0.2.8 audit: ScoreReading.encode skips a null value instead of crashing
    java.util.HashMap<String, ScoreReading.Reading> withNull = new java.util.HashMap<>();
    withNull.put("com.a.app", new ScoreReading.Reading(ServiceDoctor.BUCKET_ACTIVE, ServiceDoctor.APPOP_ALLOWED, t0));
    withNull.put("com.null.value", null);
    String encoded = ScoreReading.encode(withNull);
    check(encoded != null && encoded.startsWith("v1\ncom.a.app|")
            && !encoded.contains("com.null.value"),
        "ScoreReading.encode drops a null reading instead of throwing NullPointerException: " + encoded);
    eq(1, ScoreReading.decode(encoded).size(), "the valid reading survives the null value");
    eq("", ScoreReading.encode(null), "null map encodes to blank");

    // ---- 6. pure-Java selection per-item logic (v0.2.8)
    eq(60, TrackerBackup.MAX_CHECK_ITEMS, "at most 60 per-item checkboxes");
    List<String> imported = java.util.Arrays.asList(
        "com.tracked.one", "com.new.one", "com.new.two", "com.miss.one", "com.miss.two");
    Map<String, String> selLabels = new java.util.HashMap<>();
    selLabels.put("com.new.one", "New One");
    selLabels.put("com.miss.two", "Missing Two");
    TrackerBackup.Result parsed =
        TrackerBackup.parse(TrackerBackup.exportSelectionJson(imported, selLabels, "2026-12-29T07:40:00Z"));
    check(parsed.valid && parsed.selection, "selection document parses");
    TrackerBackup.SelectionPreview preview =
        TrackerBackup.classify(
            java.util.Arrays.asList("com.tracked.one"), parsed,
            java.util.Arrays.asList("com.tracked.one", "com.new.one", "com.new.two"));
    eq(java.util.Arrays.asList("com.new.one", "com.new.two", "com.miss.one", "com.miss.two"),
        preview.checkablePackages(), "checkbox candidates: newly added first, then not-installed");
    eq("New One", preview.labelOf("com.new.one"), "labelOf returns the cleaned display name");
    eq("com.miss.one", preview.labelOf("com.miss.one"), "labelOf falls back to the package name");
    eq("", preview.labelOf(null), "labelOf(null) is blank");
    // defaults: newly added ticked, not-installed unticked
    eq(java.util.Arrays.asList("com.new.one", "com.new.two"),
        TrackerBackup.selectedPackages(preview,
            java.util.Arrays.asList("com.new.one", "com.new.two"), 4),
        "default ticks add only the newly added apps (v0.2.7 default kept)");
    // tick a not-installed app -> reserved tracking
    eq(java.util.Arrays.asList("com.new.one", "com.miss.two"),
        TrackerBackup.selectedPackages(preview,
            java.util.Arrays.asList("com.new.one", "com.miss.two"), 4),
        "ticking a not-installed app selects it for reserved tracking");
    // untick every shown item -> nothing added
    eq(java.util.Collections.<String>emptyList(),
        TrackerBackup.selectedPackages(preview, java.util.Collections.<String>emptyList(), 4),
        "unticking every item adds nothing");
    // only the first item is shown: the hidden newly added app keeps its default, hidden missing does not
    eq(java.util.Arrays.asList("com.new.two"),
        TrackerBackup.selectedPackages(preview, java.util.Collections.<String>emptyList(), 1),
        "candidates past the shown checkboxes keep the default (hidden new added, hidden missing not)");
    eq(java.util.Arrays.asList("com.new.one", "com.new.two"),
        TrackerBackup.selectedPackages(preview,
            java.util.Arrays.asList("com.new.one", "com.miss.one", "com.not.a.candidate"), 1),
        "ticks outside the candidate list are ignored and hidden new apps still add");
    eq(java.util.Collections.<String>emptyList(),
        TrackerBackup.selectedPackages(null, java.util.Arrays.asList("com.new.one"), 4),
        "null preview selects nothing");
    // applySelection(current, preview, chosen): validates against candidates, merges idempotently
    List<String> applied = TrackerBackup.applySelection(
        java.util.Arrays.asList("com.tracked.one"), preview,
        java.util.Arrays.asList("com.new.one", "com.miss.two", "com.evil.notcandidate", "com.new.one"));
    eq(java.util.Arrays.asList("com.tracked.one", "com.new.one", "com.miss.two"), applied,
        "applySelection adds only ticked candidates (reserved app included) without duplicates");
    eq(applied, TrackerBackup.applySelection(applied, preview,
            java.util.Arrays.asList("com.new.one", "com.miss.two")),
        "applying the same selection twice changes nothing");
    eq(java.util.Arrays.asList("com.tracked.one"),
        TrackerBackup.applySelection(java.util.Arrays.asList("com.tracked.one"), preview,
            java.util.Arrays.asList("com.evil.notcandidate")),
        "a package that is not an import candidate is never added");
    eq(java.util.Arrays.asList("com.tracked.one"),
        TrackerBackup.applySelection(
            java.util.Arrays.asList("com.tracked.one"), null,
            java.util.Arrays.asList("com.new.one")),
        "null preview applies nothing");
    // previewLines keep counting not-installed separately
    check(TrackerBackup.previewLines(preview).size() >= 5, "previewLines still lists the three groups");
    // v0.2.6 default API still adds only newly added apps
    eq(java.util.Arrays.asList("com.tracked.one", "com.new.one", "com.new.two"),
        TrackerBackup.applySelection(java.util.Arrays.asList("com.tracked.one"), preview),
        "the v0.2.6 two-argument applySelection keeps its default behavior");
  }

  private static void ez(Readiness.Level want, Readiness.Level got, String label) {
    check(want == got, label + " (want " + want + ", got " + got + ")");
  }

  /**
   * v0.2.9: score-history JSON re-import (strict validation, dedupe, caps), idempotent merge,
   * record clock clamp, ScoreTrend geometry + reserved-install render-compare helpers.
   */
  private static void v029ImportTrendAndReserved() {
    long t0 = 1_798_469_400_000L;
    long day = ScoreHistory.dayNumber(t0);
    List<String> tracked = Arrays.asList("com.kakao.talk", "com.android.chrome");
    Map<String, Integer> scores = new java.util.LinkedHashMap<>();
    scores.put("com.kakao.talk", 62);
    scores.put("com.android.chrome", 75);
    String h1 = ScoreHistory.record("", tracked, scores, t0, day);
    scores.put("com.kakao.talk", 87);
    long t1 = t0 + 3_600_000L;
    String h2 = ScoreHistory.record(h1, tracked, scores, t1, day);
    Map<String, String> labels = new java.util.LinkedHashMap<>();
    labels.put("com.kakao.talk", "KakaoTalk <1>");
    String json = ScoreHistory.exportJson(h2, labels, "2026-12-29T08:00:00Z");

    // ---- 1. round-trip: the name field is ignored and never stored; entry order kept
    ScoreHistory.ImportResult ok = ScoreHistory.importJson(json);
    check(ok.ok() && ok.apps == 2 && ok.entries == 3 && ok.ignored == 0,
        "exported score history JSON re-imports (2 apps, 3 entries, 0 ignored)");
    eq(2, ok.history.get("com.kakao.talk").size(), "kakao history has both entries");
    eq(62, ok.history.get("com.kakao.talk").get(0).score, "entries are oldest first");
    eq(87, ok.history.get("com.kakao.talk").get(1).score, "newest entry kept");
    check(!ScoreHistory.encode(ok.history).contains("KakaoTalk"),
        "the JSON name field is never stored in the codec");
    eq(h2, ScoreHistory.encode(ok.history), "round trip re-encodes to the same v1 history");
    check(ScoreHistory.importJson("\uFEFF \n" + json + "\n ").ok(),
        "BOM and surrounding whitespace are tolerated");
    check(ScoreHistory.importJson(
            "{\"type\":\"score_history\",\"schema\":\"1\",\"apps\":[{\"package\":\"com.kakao.talk\",\"entries\":[{\"score\":62,\"at\":" + t0 + "}]}]}")
            .ok(),
        "a quoted legacy schema \"1\" is accepted");

    // ---- 2. rejections (empty string reason = accepted)
    eq(ScoreHistory.REASON_EMPTY, ScoreHistory.importJson(null).reason, "null -> empty");
    eq(ScoreHistory.REASON_EMPTY, ScoreHistory.importJson("   ").reason, "blank -> empty");
    eq(ScoreHistory.REASON_TOO_LARGE,
        ScoreHistory.importJson("{" + rep(' ', ScoreHistory.IMPORT_MAX_CHARS) + "\"type\":\"score_history\"}").reason,
        "a document over IMPORT_MAX_CHARS is refused (whitespace inside, not trimmed)");
    eq(ScoreHistory.REASON_NOT_SCORE_HISTORY, ScoreHistory.importJson("[]").reason,
        "a bare array is not a score history document");
    eq(ScoreHistory.REASON_BAD_JSON, ScoreHistory.importJson("{\"type\":\"score_history\"").reason,
        "a truncated object is bad JSON");
    eq(ScoreHistory.REASON_BAD_JSON,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"apps\":[]\"schema\":1}").reason,
        "a missing comma between members is bad JSON");
    eq(ScoreHistory.REASON_NOT_SCORE_HISTORY,
        ScoreHistory.importJson("{\"app\":\"PadGuard\",\"type\":\"tracked_apps\",\"schema\":2,\"packages\":[\"com.kakao.talk\"]}").reason,
        "a tracked_apps backup is refused as not a score history");
    eq(ScoreHistory.REASON_NOT_SCORE_HISTORY,
        ScoreHistory.importJson("{\"app\":\"PadGuard\",\"schema\":1,\"apps\":[]}").reason,
        "a document without type is refused");
    eq(ScoreHistory.REASON_UNSUPPORTED_SCHEMA,
        ScoreHistory.importJson("{\"app\":\"Other\",\"type\":\"score_history\",\"apps\":[]}").reason,
        "another app's document is refused");
    eq(ScoreHistory.REASON_UNSUPPORTED_SCHEMA,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"schema\":2,\"apps\":[]}").reason,
        "a newer schema is refused");
    eq(ScoreHistory.REASON_FIELD_TYPE,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"schema\":true,\"apps\":[]}").reason,
        "a boolean schema is a field type error");
    eq(ScoreHistory.REASON_FIELD_TYPE,
        ScoreHistory.importJson("{\"app\":7,\"type\":\"score_history\",\"apps\":[]}").reason,
        "a numeric app field is a field type error");
    eq(ScoreHistory.REASON_FIELD_TYPE,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"exportedAt\":5,\"apps\":[]}").reason,
        "a numeric exportedAt is a field type error");
    eq(ScoreHistory.REASON_FIELD_TYPE,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"apps\":{}}").reason,
        "apps that is not an array is a field type error");
    eq(ScoreHistory.REASON_NO_APPS,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"schema\":1}").reason,
        "a document without apps is refused");
    eq(ScoreHistory.REASON_NO_ENTRIES,
        ScoreHistory.importJson("{\"type\":\"score_history\",\"apps\":[]}").reason,
        "an empty apps array has nothing to load");
    StringBuilder deep = new StringBuilder("{\"type\":\"score_history\",\"x\":");
    for (int i = 0; i < TrackerBackup.MAX_JSON_DEPTH + 4; i++) deep.append('[');
    for (int i = 0; i < TrackerBackup.MAX_JSON_DEPTH + 4; i++) deep.append(']');
    deep.append(",\"apps\":[]}");
    eq(ScoreHistory.REASON_TOO_DEEP, ScoreHistory.importJson(deep.toString()).reason,
        "nesting deeper than MAX_JSON_DEPTH is refused");

    // ---- 3. invalid entries/apps are skipped and counted; duplicates collapse; extra fields ignored
    String head = "{\"app\":\"PadGuard\",\"type\":\"score_history\",\"schema\":1,\"apps\":[";
    String mixed = head
        + "{\"package\":\"com.kakao.talk\",\"entries\":["
        + "{\"score\":62,\"at\":" + t0 + "},"
        + "{\"score\":101,\"at\":" + t0 + "},"
        + "{\"score\":-1,\"at\":" + t0 + "},"
        + "{\"score\":62.5,\"at\":" + t0 + "},"
        + "{\"score\":\"62\",\"at\":" + t0 + "},"
        + "{\"score\":62,\"at\":-5},"
        + "{\"score\":62,\"at\":" + (BackupStamp.MAX_AT_MS + 1) + "},"
        + "{\"score\":62,\"at\":1e3},"
        + "42,"
        + "{\"at\":" + t0 + "},"
        + "{\"score\":62}"
        + "]},"
        + "{\"package\":\"bad pkg\",\"entries\":[{\"score\":50,\"at\":" + t0 + "}]},"
        + "{\"package\":\"com.android.chrome\",\"entries\":{\"score\":75,\"at\":" + t0 + "}},"
        + "{\"package\":\"com.example.extra\",\"entries\":[{\"score\":75,\"at\":" + t0 + ",\"x\":1}],\"extra\":true},"
        + "{\"package\":\"com.example.dup\",\"entries\":[{\"score\":70,\"at\":" + t0 + "},{\"score\":70,\"at\":" + t0 + "}]}"
        + "]}";
    ScoreHistory.ImportResult m = ScoreHistory.importJson(mixed);
    check(m.ok() && m.apps == 3 && m.entries == 3,
        "mixed document keeps only the valid entries (3 apps, 3 entries): got apps=" + m.apps + " entries=" + m.entries);
    eq(1, m.history.get("com.kakao.talk").size(), "only the valid kakao entry survives");
    check(!m.history.containsKey("com.android.chrome"),
        "an app record whose entries field is not an array is skipped");
    eq(1, m.history.get("com.example.dup").size(), "identical (score, at) entries collapse to one");
    eq(12, m.ignored, "10 invalid entries + bad package app + non-array entries app are counted as ignored");
    eq(ScoreHistory.REASON_NO_ENTRIES,
        ScoreHistory.importJson(head + "{\"package\":\"bad pkg\",\"entries\":[{\"score\":50,\"at\":" + t0 + "}]}]}").reason,
        "only invalid apps -> nothing to load");

    // ---- 4. caps: newest 6 per app, newest 60 apps
    StringBuilder nineEntries = new StringBuilder();
    for (int i = 0; i < 9; i++) {
      if (i > 0) nineEntries.append(',');
      nineEntries.append("{\"score\":").append(50 + i).append(",\"at\":").append(t0 + i * 1000L).append('}');
    }
    ScoreHistory.ImportResult capped = ScoreHistory.importJson(
        head + "{\"package\":\"com.kakao.talk\",\"entries\":[" + nineEntries + "]}]}");
    check(capped.ok() && capped.entries == ScoreHistory.MAX_PER_APP, "import keeps at most 6 entries per app");
    eq(53, capped.history.get("com.kakao.talk").get(0).score, "the oldest imported entry is dropped first (53 first)");
    eq(58, capped.history.get("com.kakao.talk").get(5).score, "newest imported entry is last");
    StringBuilder manyApps = new StringBuilder(head);
    for (int i = 0; i < 70; i++) {
      if (i > 0) manyApps.append(',');
      manyApps.append("{\"package\":\"com.example.app").append(i)
          .append("\",\"entries\":[{\"score\":50,\"at\":").append(t0).append("}]}");
    }
    manyApps.append("]}");
    ScoreHistory.ImportResult manyImported = ScoreHistory.importJson(manyApps.toString());
    check(manyImported.ok() && manyImported.apps == ScoreHistory.MAX_APPS,
        "import keeps at most 60 apps (newest first, ties by package name)");
    check(manyImported.history.containsKey("com.example.app0")
            && !manyImported.history.containsKey("com.example.app69"),
        "with equal times the first 60 packages by name are kept");

    // ---- 5. merge: keeps existing, drops exact duplicates, idempotent, caps hold
    ScoreHistory.MergeResult mergeEmpty = ScoreHistory.merge("", ok.history);
    check(mergeEmpty.encoded.equals(h2) && mergeEmpty.added == 3 && mergeEmpty.duplicates == 0
            && mergeEmpty.apps == 2 && mergeEmpty.entries == 3 && mergeEmpty.dropped == 0,
        "merging into an empty history restores it exactly (3 added, 0 duplicates, nothing dropped)");
    ScoreHistory.MergeResult again = ScoreHistory.merge(h2, ok.history);
    check(again.added == 0 && again.duplicates == 3 && again.encoded.equals(h2),
        "merging the same document twice adds nothing the second time");
    ScoreHistory.MergeResult intoOld = ScoreHistory.merge(h1, ok.history);
    eq(1, intoOld.added, "merging into an older history adds only the missing entry (87)");
    eq(2, intoOld.duplicates, "the two entries already present are counted as duplicates");
    eq(h2, intoOld.encoded, "merged result equals the full exported history");
    eq(Integer.valueOf(87), ScoreHistory.latestScore(intoOld.encoded, "com.kakao.talk"),
        "existing history is kept and the new entry is newest");
    // merge caps: 4 existing + 5 imported = 9 -> newest 6, 3 dropped
    StringBuilder existing4 = new StringBuilder();
    for (int i = 0; i < 4; i++) {
      if (i > 0) existing4.append('\n');
      existing4.append("com.example.cap|").append(50 + i).append('|').append(t0 + i * 1000L);
    }
    String existingEnc = "v1\n" + existing4;
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> imp = new java.util.LinkedHashMap<>();
    List<ScoreHistory.Entry> list = new ArrayList<>();
    for (int i = 0; i < 5; i++) list.add(new ScoreHistory.Entry("com.example.cap", 60 + i, t0 + 10_000L + i * 1000L));
    imp.put("com.example.cap", list);
    ScoreHistory.MergeResult mergedCap = ScoreHistory.merge(existingEnc, imp);
    eq(ScoreHistory.MAX_PER_APP, mergedCap.entries, "merged history still keeps 6 entries per app");
    eq(3, mergedCap.dropped, "3 entries left out by the cap are counted as dropped");
    eq(5, mergedCap.added, "all 5 imported entries were new");
    eq(53, ScoreHistory.entries(mergedCap.encoded, "com.example.cap").get(0).score,
        "the oldest existing entry is the one dropped");
    check(mergedCap.encoded.length() <= ScoreHistory.MAX_ENCODED_CHARS,
        "merged history respects the 6,000-character cap");
    ScoreHistory.MergeResult nullImport = ScoreHistory.merge(h2, null);
    eq(h2, nullImport.encoded, "null imported map changes nothing");
    eq(0, ScoreHistory.merge("", null).added, "nothing to merge from null");
    // invalid packages / null entries inside a hand-built imported map are ignored
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> badImp = new java.util.LinkedHashMap<>();
    badImp.put("bad pkg", java.util.Arrays.asList(new ScoreHistory.Entry("bad pkg", 50, t0)));
    badImp.put("com.kakao.talk", java.util.Arrays.asList((ScoreHistory.Entry) null));
    eq(0, ScoreHistory.merge(h2, badImp).added, "invalid imported package / null entry add nothing");

    // ---- 6. record clock audit: past-9999 clock is clamped (no runaway duplicate), pre-1970 adds nothing
    List<String> oneTracked = Arrays.asList("com.kakao.talk");
    Map<String, Integer> oneScore = new java.util.LinkedHashMap<>();
    oneScore.put("com.kakao.talk", 90);
    long maxAt = BackupStamp.MAX_AT_MS;
    String base = ScoreHistory.record("", oneTracked, oneScore, maxAt - 1000L,
        ScoreHistory.dayNumber(maxAt - 1000L));
    String future1 = ScoreHistory.record(base, oneTracked, oneScore, maxAt + 5 * 86_400_000L,
        ScoreHistory.dayNumber(maxAt + 5 * 86_400_000L));
    String future2 = ScoreHistory.record(future1, oneTracked, oneScore, maxAt + 6 * 86_400_000L,
        ScoreHistory.dayNumber(maxAt + 6 * 86_400_000L));
    check(future2.equals(future1) && ScoreHistory.entries(future1, "com.kakao.talk").size() <= 2,
        "a clock past year 9999 is clamped: repeated renders never append a duplicate entry");
    String neg = ScoreHistory.record(h2, tracked, scores, -5000L, -1L);
    eq(h2, neg, "a clock before 1970 appends nothing and keeps the stored history");

    // ---- 7. ScoreTrend geometry + TalkBack description
    List<ScoreHistory.Entry> trend = new ArrayList<>();
    trend.add(new ScoreHistory.Entry("com.kakao.talk", 62, t0));
    trend.add(new ScoreHistory.Entry("com.kakao.talk", 87, t0 + 1000L));
    trend.add(new ScoreHistory.Entry("com.kakao.talk", 90, t0 + 2000L));
    float[] pl = ScoreTrend.polyline(trend, 0f, 0f, 100f, 50f);
    eq(6, pl.length, "polyline has one point per entry");
    check(Math.abs(pl[0] - 0f) < 1e-4f && Math.abs(pl[2] - 50f) < 1e-4f && Math.abs(pl[4] - 100f) < 1e-4f,
        "x is evenly spaced left to right");
    check(Math.abs(pl[1] - (50f - 50f * 62f / 100f)) < 1e-3f
            && Math.abs(pl[3] - (50f - 50f * 87f / 100f)) < 1e-3f
            && Math.abs(pl[5] - 5f) < 1e-3f,
        "y maps score 0..100 from the bottom (50) to the top (0)");
    eq(50f, ScoreTrend.yFor(0, 0f, 50f), "score 0 sits on the bottom edge (50)");
    eq(0f, ScoreTrend.yFor(100, 0f, 50f), "score 100 sits on the top edge (0)");
    eq(12.5f, ScoreTrend.yFor(75, 0f, 50f), "score 75 sits at a quarter from the top");
    eq(ScoreTrend.yFor(0, 0f, 50f), ScoreTrend.yFor(-20, 0f, 50f), "negative score clamps to 0");
    eq(ScoreTrend.yFor(100, 0f, 50f), ScoreTrend.yFor(140, 0f, 50f), "score over 100 clamps to 100");
    eq(15f, ScoreTrend.xAt(0, 1, 10f, 20f), "a single point is centred");
    check(ScoreTrend.polyline(null, 0f, 0f, 10f, 10f).length == 0
            && ScoreTrend.polyline(new ArrayList<>(), 0f, 0f, 10f, 10f).length == 0,
        "null / empty entries give an empty polyline");
    check(ScoreTrend.polyline(trend, Float.NaN, 0f, 10f, 10f).length == 0
            && ScoreTrend.polyline(trend, 0f, 0f, Float.POSITIVE_INFINITY, 10f).length == 0
            && ScoreTrend.polyline(trend, 10f, 0f, 10f, 10f).length == 0
            && ScoreTrend.polyline(trend, 0f, 20f, 10f, 10f).length == 0,
        "non-finite, zero-width and inverted boxes give an empty polyline");
    List<ScoreHistory.Entry> withNull = new ArrayList<>();
    withNull.add(new ScoreHistory.Entry("com.kakao.talk", 62, t0));
    withNull.add(null);
    float[] pn = ScoreTrend.polyline(withNull, 0f, 0f, 100f, 50f);
    eq(50f, pn[3], "a null entry is drawn at score 0 (bottom)");
    eq("62 \u2192 87 \u2192 90", ScoreTrend.describe(trend), "describe joins the scores with arrows");
    eq("", ScoreTrend.describe(null), "describe(null) is blank");
    check(ScoreTrend.GUIDE_SCORE == 75 && ScoreTrend.GUIDE_SCORE == ProtectionScore.OK_SCORE
            && ScoreTrend.MAX_SCORE == 100 && ScoreTrend.MIN_SCORE == 0,
        "the guide line sits at the 75-point OK threshold");

    // ---- 8. reserved-tracking render-compare helpers
    List<String> trk = Arrays.asList(
        "com.kakao.talk", "com.android.chrome", "com.miss.one", "com.miss.one", "bad pkg");
    eq(Arrays.asList("com.miss.one"),
        TrackerApps.missingTracked(trk, Arrays.asList("com.kakao.talk", "com.android.chrome")),
        "missingTracked lists the valid not-installed tracked apps once, in tracked order");
    eq(Arrays.asList("com.kakao.talk", "com.android.chrome", "com.miss.one"),
        TrackerApps.missingTracked(trk, new java.util.HashSet<String>()),
        "with nothing installed every valid tracked app is missing");
    eq(Arrays.asList(), TrackerApps.missingTracked(null, new java.util.HashSet<String>()),
        "missingTracked(null) is empty");
    eq(Arrays.asList("com.miss.one"),
        TrackerApps.newlyInstalledReserved(
            Arrays.asList("com.miss.one", "com.other.app", "com.miss.one"),
            Arrays.asList("com.other.app")),
        "newlyInstalledReserved reports the reserved app that is no longer missing");
    eq(Arrays.asList("com.miss.one", "com.other.app"),
        TrackerApps.newlyInstalledReserved(
            Arrays.asList("com.miss.one", "com.other.app"), new ArrayList<String>()),
        "when the missing list becomes empty every reserved app is newly installed");
    eq(Arrays.asList(),
        TrackerApps.newlyInstalledReserved(Arrays.asList("com.miss.one"), Arrays.asList("com.miss.one")),
        "an app still missing is not reported");
    eq(Arrays.asList(), TrackerApps.newlyInstalledReserved(null, Arrays.asList("com.miss.one")),
        "no previous snapshot reports nothing (first run baseline)");
  }

  /**
   * v0.2.10: one decoded history map per render (entriesOf / countDecoded / appCountDecoded),
   * pre-merge preview counts (keptNew vs caps) and the trailing-garbage import rejection.
   */
  private static void v0210HistoryIndexAndImport() {
    long t0 = 1_798_469_400_000L;
    List<String> tracked =
        Arrays.asList("com.kakao.talk", "com.android.chrome", "com.example.notes");
    Map<String, Integer> scores = new java.util.LinkedHashMap<>();
    scores.put("com.kakao.talk", 62);
    scores.put("com.android.chrome", 75);
    scores.put("com.example.notes", 88);
    long day = ScoreHistory.dayNumber(t0);
    String h1 = ScoreHistory.record("", tracked, scores, t0, day);
    scores.put("com.kakao.talk", 87);
    String h2 = ScoreHistory.record(h1, tracked, scores, t0 + 3_600_000L, day);

    // ---- 1. decoded index helpers agree with the string-based API
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> decoded = ScoreHistory.decode(h2);
    eq(3, decoded.size(), "decoded map holds the three apps");
    eq(ScoreHistory.count(h2), ScoreHistory.countDecoded(decoded), "countDecoded equals count");
    eq(ScoreHistory.appCount(h2), ScoreHistory.appCountDecoded(decoded),
        "appCountDecoded equals appCount");
    for (String pkg : tracked) {
      eq(ScoreHistory.entries(h2, pkg), ScoreHistory.entriesOf(decoded, pkg),
          "entriesOf equals entries for " + pkg);
    }
    check(ScoreHistory.entriesOf(decoded, "com.not.there").isEmpty()
            && ScoreHistory.entriesOf(null, "com.kakao.talk").isEmpty()
            && ScoreHistory.entriesOf(decoded, null).isEmpty(),
        "entriesOf returns an empty list for a missing package or null map/package");
    eq(0, ScoreHistory.countDecoded(null), "countDecoded(null) is 0");
    eq(0, ScoreHistory.appCountDecoded(null), "appCountDecoded(null) is 0");
    // a 20-app, 6-entry history (2,400+ chars) decoded once: every entry found by lookup
    StringBuilder big = new StringBuilder("v1");
    for (int a = 0; a < 20; a++) {
      for (int e = 0; e < ScoreHistory.MAX_PER_APP; e++) {
        big.append('\n')
            .append("com.ex.a")
            .append(a)
            .append('|')
            .append(50 + e)
            .append('|')
            .append(t0 + e * 1000L);
      }
    }
    check(big.length() <= ScoreHistory.MAX_ENCODED_CHARS, "the test history fits the 6,000-char cap");
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> bigMap =
        ScoreHistory.decode(big.toString());
    eq(20, ScoreHistory.appCountDecoded(bigMap), "20-app history decoded once");
    eq(20 * ScoreHistory.MAX_PER_APP, ScoreHistory.countDecoded(bigMap),
        "120 entries are indexed in one decode");
    for (int a = 0; a < 20; a++) {
      List<ScoreHistory.Entry> got = ScoreHistory.entriesOf(bigMap, "com.ex.a" + a);
      check(got.size() == ScoreHistory.MAX_PER_APP && got.get(got.size() - 1).score == 55,
          "index lookup returns the 6 entries of app " + a);
    }
    // a stored string longer than 6,000 chars is still cut at the cap (never reads past it)
    StringBuilder over = new StringBuilder(big.toString());
    while (over.length() <= ScoreHistory.MAX_ENCODED_CHARS) {
      over.append('\n').append("com.ex.b0|50|").append(t0);
    }
    int overCount = ScoreHistory.countDecoded(ScoreHistory.decode(over.toString()));
    check(overCount >= 0 && overCount <= ScoreHistory.MAX_APPS * ScoreHistory.MAX_PER_APP,
        "an over-cap stored string stays bounded by MAX_ENCODED_CHARS and the caps (never reads past it)");

    // ---- 2. pre-merge preview: keptNew counts only entries that survive the caps
    StringBuilder six = new StringBuilder();
    for (int i = 0; i < 6; i++) {
      if (i > 0) six.append('\n');
      six.append("com.example.full|").append(50 + i).append('|').append(t0 + i * 1000L);
    }
    String fullStored = "v1\n" + six;
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> older = new java.util.LinkedHashMap<>();
    older.put(
        "com.example.full", Arrays.asList(new ScoreHistory.Entry("com.example.full", 99, t0 - 5_000L)));
    ScoreHistory.MergeResult stale = ScoreHistory.merge(fullStored, older);
    check(stale.added == 1 && stale.dropped == 1 && stale.keptNew == 0
            && stale.encoded.equals(fullStored),
        "an imported entry older than the stored 6 is added+dropped but keptNew is 0 (nothing to confirm)");
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> newer = new java.util.LinkedHashMap<>();
    newer.put(
        "com.example.full", Arrays.asList(new ScoreHistory.Entry("com.example.full", 99, t0 + 9_000L)));
    ScoreHistory.MergeResult kept = ScoreHistory.merge(fullStored, newer);
    check(kept.added == 1 && kept.dropped == 1 && kept.keptNew == 1
            && kept.encoded.contains("com.example.full|99|"),
        "a newer imported entry survives the cap and is counted as keptNew 1");

    // ---- 3. preview counts for the confirmation dialog and idempotence
    String json = ScoreHistory.exportJson(h2, null, "2026-12-29T08:00:00Z");
    ScoreHistory.ImportResult imported = ScoreHistory.importJson(json);
    check(imported.ok() && imported.apps == 3 && imported.entries == 4,
        "exported h2 imports as 3 apps / 4 entries");
    ScoreHistory.MergeResult preview = ScoreHistory.merge(h1, imported.history);
    check(preview.apps == 3 && preview.entries == 4 && preview.keptNew == 1 && preview.duplicates == 3
            && preview.dropped == 0,
        "preview shows apps 3 · entries 4 · new 1 · duplicates 3 (got apps="
            + preview.apps + " entries=" + preview.entries + " new=" + preview.keptNew
            + " dup=" + preview.duplicates + ")");
    eq(h2, preview.encoded, "the previewed merge result equals the exported history");
    eq(h1, ScoreHistory.merge(h1, null).encoded, "a null import leaves the stored history untouched");
    ScoreHistory.MergeResult again = ScoreHistory.merge(preview.encoded, imported.history);
    check(again.duplicates == 4 && again.keptNew == 0 && again.encoded.equals(h2),
        "merging the same file twice counts 4 duplicates, 0 new and keeps the history");
    for (String code : Lang.CODES) {
      String line = Lang.format(code, "protect_history_import_confirm_body", 3, 4, 1, 3);
      check(line.contains("3") && line.contains("4") && line.contains("1") && !line.contains("%"),
          code + " confirm body formats apps · entries · new · duplicates: " + line);
      String droppedLine = Lang.format(code, "protect_history_import_confirm_dropped", 2);
      check(droppedLine.contains("2") && !droppedLine.contains("%"),
          code + " confirm dropped caption formats the count");
      String ignoredLine = Lang.format(code, "protect_history_import_confirm_ignored", 5);
      check(ignoredLine.contains("5") && !ignoredLine.contains("%"),
          code + " confirm ignored caption formats the count");
    }

    // ---- 4. trailing garbage after the top-level object is refused (v0.2.10 audit)
    check(ScoreHistory.importJson(json).ok(), "a clean exported JSON imports");
    eq(ScoreHistory.REASON_BAD_JSON, ScoreHistory.importJson(json + "{}").reason,
        "a second concatenated object after the score history is refused");
    eq(ScoreHistory.REASON_BAD_JSON, ScoreHistory.importJson(json + " 1").reason,
        "trailing garbage after the object is refused");
    eq(ScoreHistory.REASON_BAD_JSON, ScoreHistory.importJson(json + "\n{}").reason,
        "a newline-separated second object is refused");
    check(ScoreHistory.importJson("\n" + json + " \n\t").ok(),
        "surrounding JSON whitespace stays accepted");
    String withBrace = json.replace("\"apps\":[", "\"note\":\"} not closed {\",\"apps\":[");
    check(ScoreHistory.importJson(withBrace).ok(),
        "braces inside a JSON string do not confuse the trailing-garbage check");
    String withEscapedQuote =
        json.replace("\"apps\":[", "\"note\":\"a \\\" } \\\" b\",\"apps\":[");
    check(ScoreHistory.importJson(withEscapedQuote).ok(),
        "an escaped quote before a brace inside a string does not confuse the trailing check");
  }


  /**
   * v0.3.0: the tracked-row sparkline period filter (전체 · 7일 · 30일), the 24 dp flat sparkline
   * geometry (pure Java coordinates from ScoreTrend) and the O(1) reuse of one decoded map.
   */
  private static void v030SparklinePeriod() {
    final long day = 86_400_000L;
    final long now = 1_800_000_000_000L;
    eq(0, ScoreHistory.TREND_ALL, "TREND_ALL is 0 (전체)");
    eq(7, ScoreHistory.TREND_7, "TREND_7 is 7");
    eq(30, ScoreHistory.TREND_30, "TREND_30 is 30");
    eq(0, ScoreHistory.sanitizeTrendDays(0), "sanitizeTrendDays(0) stays 0");
    eq(7, ScoreHistory.sanitizeTrendDays(7), "sanitizeTrendDays(7) stays 7");
    eq(30, ScoreHistory.sanitizeTrendDays(30), "sanitizeTrendDays(30) stays 30");
    for (int bad : new int[] {-1, -7, 1, 8, 14, 29, 31, 365, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
      eq(0, ScoreHistory.sanitizeTrendDays(bad), "unknown period " + bad + " falls back to 전체");
    }

    List<ScoreHistory.Entry> hist = new ArrayList<>();
    hist.add(new ScoreHistory.Entry("com.ex.a", 50, now - 40 * day));
    hist.add(null); // a null entry is skipped, never drawn as score 0 or counted
    hist.add(new ScoreHistory.Entry("com.ex.a", 60, now - 8 * day));
    hist.add(new ScoreHistory.Entry("com.ex.a", 70, now - day));
    hist.add(new ScoreHistory.Entry("com.ex.a", 80, now));
    int originalSize = hist.size();

    List<ScoreHistory.Entry> all = ScoreHistory.withinDays(hist, now, ScoreHistory.TREND_ALL);
    eq(4, all.size(), "전체 keeps every non-null entry");
    eq(50, all.get(0).score, "전체 first score 50");
    eq(80, all.get(3).score, "전체 last score 80");
    check(all != hist && hist.size() == originalSize && hist.get(1) == null,
        "withinDays returns a new list and never mutates or returns the source");
    all.clear();
    eq(originalSize, hist.size(), "changing the filtered list leaves the decoded history intact");

    List<ScoreHistory.Entry> week = ScoreHistory.withinDays(hist, now, ScoreHistory.TREND_7);
    eq(2, week.size(), "7일 keeps only the entries of the last 7 days (8 days ago is outside)");
    eq(70, week.get(0).score, "7일 first entry is the 1-day-old one");
    eq(80, week.get(1).score, "7일 last entry is today's");
    List<ScoreHistory.Entry> month = ScoreHistory.withinDays(hist, now, ScoreHistory.TREND_30);
    eq(3, month.size(), "30일 drops only the 40-day-old entry");
    eq(60, month.get(0).score, "30일 starts at the 8-day-old entry");
    eq(4, ScoreHistory.withinDays(hist, now, 99).size(),
        "an unknown period falls back to 전체 inside withinDays");

    // boundary: an entry recorded exactly at now - 7 days is inside the window
    List<ScoreHistory.Entry> edge = new ArrayList<>();
    edge.add(new ScoreHistory.Entry("com.ex.a", 10, now - 7 * day - 1));
    edge.add(new ScoreHistory.Entry("com.ex.a", 20, now - 7 * day));
    edge.add(new ScoreHistory.Entry("com.ex.a", 30, now + day)); // clock moved back: future entry stays
    List<ScoreHistory.Entry> edgeWeek = ScoreHistory.withinDays(edge, now, ScoreHistory.TREND_7);
    eq(2, edgeWeek.size(), "cutoff is inclusive and a future entry is not hidden");
    eq(20, edgeWeek.get(0).score, "the exact 7-day boundary entry is kept");
    eq(30, edgeWeek.get(1).score, "the future entry is kept");

    check(ScoreHistory.withinDays(null, now, 7).isEmpty()
            && ScoreHistory.withinDays(new ArrayList<>(), now, 7).isEmpty(),
        "null / empty history yields an empty list");
    eq(4, ScoreHistory.withinDays(hist, 0L, ScoreHistory.TREND_ALL).size(),
        "전체 needs no clock");
    check(ScoreHistory.withinDays(hist, 0L, ScoreHistory.TREND_7).isEmpty()
            && ScoreHistory.withinDays(hist, -5L, ScoreHistory.TREND_30).isEmpty(),
        "a day window with a non-positive clock returns empty instead of guessing");
    List<ScoreHistory.Entry> lowClock = new ArrayList<>();
    lowClock.add(new ScoreHistory.Entry("com.ex.a", 15, 0L));
    eq(1, ScoreHistory.withinDays(lowClock, 1000L, ScoreHistory.TREND_30).size(),
        "a small positive clock inside 30 days keeps an entry at time 0");

    // ---- decoded once, filtered per row (O(1) lookup + period filter, never re-decoded)
    StringBuilder big = new StringBuilder("v1");
    for (int a = 0; a < 12; a++) {
      big.append('\n').append("com.ex.p").append(a).append("|40|").append(now - 45 * day);
      big.append('\n').append("com.ex.p").append(a).append("|60|").append(now - 3 * day);
    }
    java.util.LinkedHashMap<String, List<ScoreHistory.Entry>> index = ScoreHistory.decode(big.toString());
    eq(12, ScoreHistory.appCountDecoded(index), "12 apps decoded in one pass");
    int weekEntries = 0;
    int monthEntries = 0;
    for (int a = 0; a < 12; a++) {
      List<ScoreHistory.Entry> row = ScoreHistory.entriesOf(index, "com.ex.p" + a);
      weekEntries += ScoreHistory.withinDays(row, now, ScoreHistory.TREND_7).size();
      monthEntries += ScoreHistory.withinDays(row, now, ScoreHistory.TREND_30).size();
    }
    eq(12, weekEntries, "7일 filter picks the recent entry of every app");
    eq(12, monthEntries, "30일 filter also drops the 45-day-old entries");
    eq(24, ScoreHistory.countDecoded(index), "the decoded map itself keeps all 24 entries");

    // ---- sparkline geometry (ScoreTrend.polyline / xAt / yFor / describe) on the filtered list
    float[] pts = ScoreTrend.polyline(week, 0f, 0f, 70f, 20f);
    eq(4, pts.length, "two entries give a 2-point polyline");
    check(Math.abs(pts[0] - 0f) < 0.001f && Math.abs(pts[2] - 70f) < 0.001f,
        "polyline spans left..right evenly");
    check(Math.abs(pts[1] - 6f) < 0.001f && Math.abs(pts[3] - 4f) < 0.001f,
        "score 70 maps to y=6 and 80 to y=4 in a 20-high box (0 = bottom, 100 = top)");
    check(ScoreTrend.polyline(null, 0, 0, 10, 10).length == 0
            && ScoreTrend.polyline(new ArrayList<>(), 0, 0, 10, 10).length == 0,
        "empty input gives an empty polyline");
    check(ScoreTrend.polyline(week, 0, 0, Float.NaN, 10).length == 0
            && ScoreTrend.polyline(week, 0, 0, Float.POSITIVE_INFINITY, 10).length == 0
            && ScoreTrend.polyline(week, 10, 0, 10, 10).length == 0
            && ScoreTrend.polyline(week, 0, 10, 10, 0).length == 0,
        "NaN / infinite / inverted boxes give an empty polyline");
    eq(20f, ScoreTrend.yFor(-10, 0f, 20f), "negative score clamps to the bottom");
    eq(0f, ScoreTrend.yFor(150, 0f, 20f), "score over 100 clamps to the top");
    eq(35f, ScoreTrend.xAt(0, 1, 0f, 70f), "a single point is centred");
    eq("70 → 80", ScoreTrend.describe(week), "TalkBack summary lists the filtered scores");
    eq("50 → 60 → 70 → 80", ScoreTrend.describe(hist), "describe skips a null entry");
    eq("", ScoreTrend.describe(null), "describe(null) is empty");
    eq("70 → 80 (+10)", ScoreHistory.shortTrend(week), "trend caption uses the filtered entries");
    eq("80", ScoreHistory.shortTrend(ScoreHistory.withinDays(week, now, ScoreHistory.TREND_ALL).subList(1, 2)),
        "single filtered entry shows just its score");

    // ---- the 24 dp sparkline view is flat solid colour (0% gradient, no shader/blur)
    String spark = readQuiet("src/dev/warage/padguard/ScoreSparklineView.java");
    check(spark.contains("static final int HEIGHT_DP = 24;")
            && spark.contains("static final int WIDTH_DP = 56;")
            && spark.contains("ScoreTrend.polyline(entries, left, top, right, bottom)")
            && spark.contains("Paint.Style.STROKE") && spark.contains("Paint.Style.FILL")
            && spark.contains("setFocusable(false)") && spark.contains("setClickable(false)")
            && spark.contains("IMPORTANT_FOR_ACCESSIBILITY_YES"),
        "ScoreSparklineView is a 24 dp / 56 dp non-interactive view drawing ScoreTrend.polyline");
    for (String banned : new String[] {"Shader", "Gradient", "BlurMaskFilter", "setBlur",
        "PorterDuff", "Xfermode", "PathEffect", "setShadowLayer"}) {
      check(!spark.contains(banned), "ScoreSparklineView has no " + banned + " (flat solid, 0% gradient)");
    }
    check(spark.contains("entries.size() < 2) return;"), "fewer than two entries draws nothing");
  }

  /**
   * v0.3.1: the score badge dialog's per-period high · low helpers (ScoreHistory.maxScore /
   * minScore) and the dialog's linked 전체 · 7일 · 30일 filter (same notifyTrendDays as the rows,
   * display only — the stored history is never trimmed).
   */
  private static void v031ScoreRange() {
    final long day = 86_400_000L;
    final long now = 1_800_000_000_000L;
    List<ScoreHistory.Entry> hist = new ArrayList<>();
    hist.add(new ScoreHistory.Entry("com.ex.a", 50, now - 40 * day));
    hist.add(null); // skipped by both range helpers
    hist.add(new ScoreHistory.Entry("com.ex.a", 60, now - 8 * day));
    hist.add(new ScoreHistory.Entry("com.ex.a", 70, now - day));
    hist.add(new ScoreHistory.Entry("com.ex.a", 80, now));
    eq(80, ScoreHistory.maxScore(hist), "maxScore skips null and finds 80");
    eq(50, ScoreHistory.minScore(hist), "minScore skips null and finds 50");
    List<ScoreHistory.Entry> week = ScoreHistory.withinDays(hist, now, ScoreHistory.TREND_7);
    eq(80, ScoreHistory.maxScore(week), "7일 high is 80");
    eq(70, ScoreHistory.minScore(week), "7일 low is 70");
    List<ScoreHistory.Entry> month = ScoreHistory.withinDays(hist, now, ScoreHistory.TREND_30);
    eq(80, ScoreHistory.maxScore(month), "30일 high is 80");
    eq(60, ScoreHistory.minScore(month), "30일 low is 60");

    eq(-1, ScoreHistory.maxScore(null), "maxScore(null) is -1 (no line)");
    eq(-1, ScoreHistory.minScore(null), "minScore(null) is -1 (no line)");
    eq(-1, ScoreHistory.maxScore(new ArrayList<>()), "maxScore(empty) is -1");
    eq(-1, ScoreHistory.minScore(new ArrayList<>()), "minScore(empty) is -1");
    List<ScoreHistory.Entry> nulls = new ArrayList<>();
    nulls.add(null);
    eq(-1, ScoreHistory.maxScore(nulls), "only null entries give -1 (max)");
    eq(-1, ScoreHistory.minScore(nulls), "only null entries give -1 (min)");
    List<ScoreHistory.Entry> zero = new ArrayList<>();
    zero.add(new ScoreHistory.Entry("com.ex.a", 0, now));
    eq(0, ScoreHistory.maxScore(zero), "a real 0 score is 0, never mistaken for missing");
    eq(0, ScoreHistory.minScore(zero), "a real 0 score is 0 for minScore too");
    List<ScoreHistory.Entry> single = new ArrayList<>();
    single.add(new ScoreHistory.Entry("com.ex.a", 87, now));
    eq(87, ScoreHistory.maxScore(single), "a single entry is its own high");
    eq(87, ScoreHistory.minScore(single), "a single entry is its own low");
    List<ScoreHistory.Entry> clamped = new ArrayList<>();
    clamped.add(new ScoreHistory.Entry("com.ex.a", 150, now));
    clamped.add(new ScoreHistory.Entry("com.ex.a", -5, now));
    eq(100, ScoreHistory.maxScore(clamped), "Entry clamps 150 to 100");
    eq(0, ScoreHistory.minScore(clamped), "Entry clamps -5 to 0");
    check(ScoreHistory.maxScore(hist) >= ScoreHistory.minScore(hist),
        "high is never below low for the same filtered list");

    // ---- dialog source contract: same filter as the rows, graph/list/range follow it
    String main = readQuiet("src/dev/warage/padguard/MainActivity.java");
    String dlg = methodBody(main, "private void showProtectScoreDialog(");
    check(dlg.contains("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
            && dlg.contains("List<ScoreHistory.Entry> shown =")
            && dlg.contains("historyDetail(shown)")
            && dlg.contains("ScoreTrend.describe(shown)")
            && dlg.contains("new ScoreTrendView(")
            && dlg.contains("ScoreHistory.maxScore(shown)")
            && dlg.contains("ScoreHistory.minScore(shown)")
            && dlg.contains("Lang.f(\"protect_history_range\", hi, lo)")
            && dlg.contains("Lang.f(\"protect_history_trend\", ScoreHistory.shortTrend(shown))")
            && dlg.contains("protect_history_trend_none_recent")
            && dlg.contains("\"notify_trend_all\", \"notify_trend_7\", \"notify_trend_30\"")
            && dlg.contains("\"notify_trend_all_desc\", \"notify_trend_7_desc\", \"notify_trend_30_desc\"")
            && dlg.contains("setNotifyTrendDays(d)")
            && dlg.contains("showProtectScoreDialog(dlgPkg, dlgLabel, dlgProtect)")
            && dlg.contains("boolean changed = notifyTrendDays != ScoreHistory.sanitizeTrendDays(d);")
            && dlg.indexOf("ScoreHistory.withinDays(hist, trendNow, notifyTrendDays)")
                < dlg.indexOf("ScoreHistory.maxScore(shown)")
            && dlg.indexOf("ScoreHistory.maxScore(shown)") < dlg.indexOf("new ScoreTrendView("),
        "v0.3.1: the score dialog filters the graph, recent list and high·low by the linked period");
    check(!dlg.contains("scoreHistoryRaw =") && !dlg.contains("saveScoreHistory"),
        "the dialog filter never modifies the stored history");
    check(dlg.contains("if (!hist.isEmpty()) {")
            && dlg.contains("if (shown.isEmpty()) {")
            && dlg.contains("if (shown.size() >= 2) {")
            && dlg.contains("\"\u2713 \" + Lang.t(periodLabels[i])")
            && dlg.contains("Views.chipState(chip, Lang.t(periodDescs[i]), active)"),
        "v0.3.1: dialog chips keep the check mark + TalkBack selected state; empty period shows the honest caption");

    // ---- 360 dp dialog budgets (all six languages, 1.15x font)
    final float dlgW = UiMetrics.dialogContentWidthDp(360);
    final float dlgCell = (dlgW - 16f) / 3f;
    for (String code : Lang.CODES) {
      for (String k : new String[] {"notify_trend_all", "notify_trend_7", "notify_trend_30"}) {
        float w = UiMetrics.textWidthDp("\u2713 " + Lang.t(code, k), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(UiMetrics.wrappedLines(w, dlgCell) <= 1,
            code + " " + k + " (with check mark) fits one line in the 360dp dialog third cell");
      }
      String none = Lang.format(code, "protect_history_trend_none_recent", 7);
      check(!none.contains("%") && none.contains("7")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(none, UiMetrics.DIALOG_CAPTION_SP, 1.15f), dlgW) <= 2,
          code + " protect_history_trend_none_recent fits the dialog at 360dp");
      String range = Lang.format(code, "protect_history_range", 95, 70);
      check(!range.contains("%") && range.contains("95") && range.contains("70")
              && !range.contains("MiB") && !range.contains("KiB")
              && UiMetrics.wrappedLines(UiMetrics.textWidthDp(range, UiMetrics.DIALOG_CAPTION_SP, 1.15f), dlgW) <= 2,
          code + " protect_history_range formats high/low within 2 dialog lines");
    }
    Lang.setActive("ko");
    check(Lang.format("ko", "protect_history_range", 95, 70).equals("이 기간 최고 95점 · 최저 70점"),
        "ko protect_history_range text");
  }

  private static String rep(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static String readQuiet(String path) {
    try {
      return new String(java.nio.file.Files.readAllBytes(new java.io.File(path).toPath()),
          java.nio.charset.StandardCharsets.UTF_8);
    } catch (java.io.IOException e) {
      throw new AssertionError("cannot read " + path);
    }
  }

  private static String methodBody(String src, String signature) {
    int i = src.indexOf(signature);
    if (i < 0) throw new AssertionError("missing method: " + signature);
    int b = src.indexOf('{', i);
    if (b < 0) throw new AssertionError("missing body: " + signature);
    int depth = 0;
    for (int j = b; j < src.length(); j++) {
      char c = src.charAt(j);
      if (c == '{') depth++;
      else if (c == '}') {
        depth--;
        if (depth == 0) return src.substring(b + 1, j);
      }
    }
    throw new AssertionError("unterminated body: " + signature);
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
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
