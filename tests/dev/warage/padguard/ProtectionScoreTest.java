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
