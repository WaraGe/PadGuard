// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for v0.2.4 pure-Java models:
//  • ColorOsState (saved original deepsleep_switch_state value + copy-only restore commands)
//  • ProtectionScore (per-app composite score: battery · app-op · bucket · alert)
//  • AdbDoctor v0.2.4 GMS wakelock / Sleep restore command literals
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

public final class ProtectionScoreTest {
  private static int checks = 0;

  public static void main(String[] args) {
    Lang.setActive("ko");
    colorOsState();
    protectionScore();
    adbCommands();
    v026ScoreAndActions();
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
