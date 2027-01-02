// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the phantom-process core: state parsing, verdict evaluation,
// command generation (WRITE_SECURE_SETTINGS / su / ADB paths), timeout & denial classification,
// Quick Settings tile mapping and source/manifest contracts.
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public final class PhantomProcessTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    constants();
    parseSettingValue();
    parseMaxPhantom();
    parseDumpsys();
    evaluateVerdicts();
    commands();
    classifyOutcomes();
    verifyReached();
    tileMapping();
    syncMode();
    sameBootStamp();
    syncRisk();
    tileGate();
    sourceContracts();
    v003Audit();
    v004Audit();
    v005Audit();
    v006Audit();
    v007Audit();
    v008Audit();
    v009Audit();
    v010Audit();
    v011Audit();
    v012Audit();
    v013Audit();
    v014Audit();
    v015Audit();
    v016Audit();
    v017Audit();
    v018Recheck();
    v019Audit();
    v0111Audit();
    v0112Audit();
    v0113Audit();
    v0114Audit();
    v0115Audit();
    v0116Audit();
    v0117Audit();
    v0118Audit();
    v0119Audit();
    v020Audit();
    v101Audit();
    v102TileClickable();
    v103TileDirectToggle();
    v104GlobalStringFlag();
    diagnosticReport();
    System.out.println("PASS: PhantomProcess JVM tests (" + checks + " checks)");
  }

  private static void constants() {
    eq("settings_enable_monitor_phantom_procs", PhantomProcess.KEY_MONITOR, "AOSP global key");
    eq("activity_manager", PhantomProcess.NAMESPACE, "DeviceConfig namespace");
    eq("max_phantom_processes", PhantomProcess.KEY_MAX, "DeviceConfig key");
    eq(32, PhantomProcess.DEFAULT_MAX, "AOSP default max is 32");
    eq(Integer.MAX_VALUE, PhantomProcess.UNLIMITED_MAX, "unlimited value is Integer.MAX_VALUE");
    eq("dev.warage.padguard", PhantomProcess.PKG, "package name");
    eq("android.permission.WRITE_SECURE_SETTINGS", PhantomProcess.PERMISSION, "permission");
    eq(8L, PhantomProcess.TIMEOUT_SEC, "su timeout 8s");
    check(PhantomProcess.UNLIMITED_THRESHOLD > PhantomProcess.DEFAULT_MAX, "threshold > default");
    check(PhantomProcess.MONITOR_UNSET == -1, "unset sentinel -1");
  }

  private static void parseSettingValue() {
    eq(0, PhantomProcess.parseSettingValue("0"), "0 -> 0");
    eq(0, PhantomProcess.parseSettingValue(" 0 "), "spaces 0 -> 0");
    eq(0, PhantomProcess.parseSettingValue("false"), "false -> 0");
    eq(0, PhantomProcess.parseSettingValue("FALSE"), "case-insensitive false");
    eq(0, PhantomProcess.parseSettingValue("off"), "off -> 0");
    eq(1, PhantomProcess.parseSettingValue("1"), "1 -> 1");
    eq(1, PhantomProcess.parseSettingValue("true"), "true -> 1");
    eq(1, PhantomProcess.parseSettingValue("on"), "on -> 1");
    eq(1, PhantomProcess.parseSettingValue("2"), "nonzero int -> 1");
    eq(-1, PhantomProcess.parseSettingValue("null"), "null -> unset");
    eq(-1, PhantomProcess.parseSettingValue("NULL"), "NULL -> unset");
    eq(-1, PhantomProcess.parseSettingValue(""), "empty -> unset");
    eq(-1, PhantomProcess.parseSettingValue("   "), "blank -> unset");
    eq(-1, PhantomProcess.parseSettingValue(null), "null string -> unset");
    eq(-1, PhantomProcess.parseSettingValue("garbage"), "garbage -> unset");
  }

  private static void parseMaxPhantom() {
    eq(-1L, PhantomProcess.parseMaxPhantom("null"), "null -> unknown");
    eq(-1L, PhantomProcess.parseMaxPhantom("NULL"), "NULL -> unknown");
    eq(-1L, PhantomProcess.parseMaxPhantom(""), "empty -> unknown");
    eq(-1L, PhantomProcess.parseMaxPhantom(null), "null -> unknown");
    eq(32L, PhantomProcess.parseMaxPhantom("32"), "32");
    eq(32L, PhantomProcess.parseMaxPhantom(" 32\n"), "trimmed 32");
    eq(2147483647L, PhantomProcess.parseMaxPhantom("2147483647"), "Integer.MAX_VALUE");
    eq(64L, PhantomProcess.parseMaxPhantom("64"), "custom 64");
    eq(-1L, PhantomProcess.parseMaxPhantom("-5"), "negative -> unknown");
    eq(-1L, PhantomProcess.parseMaxPhantom("abc"), "garbage -> unknown");
    eq(-1L, PhantomProcess.parseMaxPhantom("12.5"), "decimal -> unknown");
  }

  private static void parseDumpsys() {
    eq(32L, PhantomProcess.parseDumpsysMax("  max_phantom_processes=32\n  other=1"),
        "dumpsys effective 32");
    eq(2147483647L,
        PhantomProcess.parseDumpsysMax("max_phantom_processes=2147483647"),
        "dumpsys unlimited");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes=null"), "dumpsys null");
    eq(-1L, PhantomProcess.parseDumpsysMax("something else"), "absent");
    eq(-1L, PhantomProcess.parseDumpsysMax(null), "null input");
  }

  private static void evaluateVerdicts() {
    PhantomProcess.State s = PhantomProcess.evaluate(0, -1);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict, "monitor 0 -> lifted");
    eq(PhantomProcess.SOURCE_SETTINGS, s.source, "lifted via settings");
    check(s.lifted(), "lifted()");
    check(!s.deviceConfigKnown(), "max unknown");

    s = PhantomProcess.evaluate(0, 32);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict, "monitor 0 + max 32 -> lifted");
    eq(PhantomProcess.SOURCE_SETTINGS, s.source, "settings source");

    s = PhantomProcess.evaluate(0, 2147483647L);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict, "both lifted");
    eq(PhantomProcess.SOURCE_BOTH, s.source, "both settings and device_config");

    s = PhantomProcess.evaluate(1, -1);
    eq(PhantomProcess.VERDICT_RESTRICTED, s.verdict, "monitor 1 -> restricted");
    eq(PhantomProcess.SOURCE_SETTINGS, s.source, "restricted via settings");
    check(!s.lifted(), "not lifted");

    s = PhantomProcess.evaluate(1, 32);
    eq(PhantomProcess.VERDICT_RESTRICTED, s.verdict, "monitor 1 + default max -> restricted");

    s = PhantomProcess.evaluate(1, 2147483647L);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict,
        "monitor 1 but DeviceConfig unlimited -> effectively lifted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, s.source, "device_config source carries the verdict");

    s = PhantomProcess.evaluate(-1, 2147483647L);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict, "unset setting + device_config unlimited -> lifted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, s.source, "device_config source");

    s = PhantomProcess.evaluate(-1, 64);
    eq(PhantomProcess.VERDICT_LIFTED, s.verdict, "unset setting + raised cap -> lifted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, s.source, "raised cap is device_config");

    s = PhantomProcess.evaluate(-1, 32);
    eq(PhantomProcess.VERDICT_RESTRICTED, s.verdict, "unset setting + default cap -> restricted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, s.source, "known cap from device_config");

    s = PhantomProcess.evaluate(-1, 16);
    eq(PhantomProcess.VERDICT_RESTRICTED, s.verdict, "lower cap is still restricted");

    s = PhantomProcess.evaluate(-1, -1);
    eq(PhantomProcess.VERDICT_UNKNOWN, s.verdict, "nothing readable -> honest unknown");
    eq(PhantomProcess.SOURCE_NONE, s.source, "no source");
    eq(PhantomProcess.MONITOR_UNSET, s.monitor, "monitor unset");

    s = PhantomProcess.evaluate(7, -1);
    eq(PhantomProcess.VERDICT_UNKNOWN, s.verdict, "invalid monitor value is treated as unset");
  }

  private static void commands() {
    eq(0, PhantomProcess.settingsValueFor(true), "lift writes 0");
    eq(1, PhantomProcess.settingsValueFor(false), "restrict writes 1");
    check(PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_RESTRICTED), "restricted -> lift next");
    check(PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_UNKNOWN), "unknown -> lift next");
    check(!PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_LIFTED), "lifted -> restrict next");
    eq(2147483647, PhantomProcess.deviceConfigMaxFor(true), "lift max unlimited");
    eq(32, PhantomProcess.deviceConfigMaxFor(false), "restrict max default");

    eq("settings put --user 0 global settings_enable_monitor_phantom_procs false",
        PhantomProcess.settingsPutCommand(true), "v1.0.4 settings put lift command writes false");
    eq("settings put --user 0 global settings_enable_monitor_phantom_procs true",
        PhantomProcess.settingsPutCommand(false), "v1.0.4 settings put restrict command writes true");
    eq("device_config put activity_manager max_phantom_processes 2147483647",
        PhantomProcess.deviceConfigCommand(true), "device_config lift command");
    eq("device_config delete activity_manager max_phantom_processes",
        PhantomProcess.deviceConfigCommand(false), "device_config restrict deletes the override");
    eq("settings get global settings_enable_monitor_phantom_procs",
        PhantomProcess.settingsReadCommand(), "settings read command");
    eq("device_config get activity_manager max_phantom_processes",
        PhantomProcess.deviceConfigReadCommand(), "device_config read command");

    String[] su = PhantomProcess.suCommands(true);
    eq(2, su.length, "two su commands");
    eq(PhantomProcess.settingsPutCommand(true), su[0], "su first writes settings");
    eq(PhantomProcess.deviceConfigCommand(true), su[1], "su second writes device_config");
    eq(PhantomProcess.deviceConfigCommand(false), PhantomProcess.suCommands(false)[1],
        "restrict su second deletes device_config override");

    eq("adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS",
        PhantomProcess.adbGrantCommand(), "ADB grant command (v1.0.1 --user 0)");
    eq("adb shell dumpsys package dev.warage.padguard | findstr /i \"WRITE_SECURE_SETTINGS\"",
        PhantomProcess.adbGrantVerifyCommand(), "ADB grant verify command (v1.0.1)");
    eq("adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS",
        PhantomProcess.adbGrantCommand("../bad pkg"), "invalid package falls back to PKG");
    eq("adb shell dumpsys package dev.warage.padguard | findstr /i \"WRITE_SECURE_SETTINGS\"",
        PhantomProcess.adbGrantVerifyCommand(""), "invalid verify package falls back to PKG");
    eq("device_config delete activity_manager max_phantom_processes",
        PhantomProcess.deviceConfigRestoreCommand(-1), "restore of a null original deletes the key");
    eq("device_config put activity_manager max_phantom_processes 64",
        PhantomProcess.deviceConfigRestoreCommand(64), "restore of a numeric original puts it back");
    eq(-1L, PhantomProcess.parsePreviousMax("null"), "previous null -> -1");
    eq(-2L, PhantomProcess.parsePreviousMax(""), "previous blank -> unknown -2");
    eq(-2L, PhantomProcess.parsePreviousMax("abc"), "previous garbage -> unknown -2");
    eq(64L, PhantomProcess.parsePreviousMax(" 64\n"), "previous numeric trimmed");
    eq("getprop persist.sys.fflag.override.settings_enable_monitor_phantom_procs",
        PhantomProcess.fflagPropReadCommand(), "fflag override reference property read");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false",
        PhantomProcess.adbToggleCommand(true), "v1.0.4 ADB lift command writes false");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true",
        PhantomProcess.adbToggleCommand(false), "v1.0.4 ADB restrict command writes true");
    check(PhantomProcess.adbDeviceConfigCommand(true).startsWith("adb shell device_config put "),
        "ADB device_config command");
    check(PhantomProcess.adbGrantCommand().contains(PhantomProcess.PKG), "grant names the package");
  }

  private static void classifyOutcomes() {
    PhantomProcess.Outcome o = PhantomProcess.classify(true, false, 0, "", "");
    check(o.ok(), "exit 0 -> OK");
    eq(PhantomProcess.OUT_OK, o.status, "OK status");

    o = PhantomProcess.classify(true, true, -1, "", "");
    eq(PhantomProcess.OUT_TIMEOUT, o.status, "timeout -> OUT_TIMEOUT (never success)");
    check(!o.ok(), "timeout is not ok");

    o = PhantomProcess.classify(false, false, -1, "", "su not found");
    eq(PhantomProcess.OUT_LAUNCH_FAILED, o.status, "launch failure");

    o = PhantomProcess.classify(
        true, false, 1, "",
        "java.lang.SecurityException: Permission denial: writing to settings requires:"
            + "android.permission.WRITE_SECURE_SETTINGS");
    eq(PhantomProcess.OUT_DENIED, o.status, "SecurityException/permission denial -> DENIED");
    check(o.detail.contains("SecurityException") || o.detail.contains("Permission denial"),
        "denial detail kept");

    o = PhantomProcess.classify(true, false, 1, "", "su: permission denied");
    eq(PhantomProcess.OUT_DENIED, o.status, "su permission denied -> DENIED");

    o = PhantomProcess.classify(true, false, 1, "", "Operation not permitted");
    eq(PhantomProcess.OUT_DENIED, o.status, "operation not permitted -> DENIED");

    o = PhantomProcess.classify(true, false, 2, "cmd: Can't find service: settings", "");
    eq(PhantomProcess.OUT_ERROR, o.status, "other nonzero exit -> ERROR");
    check(o.detail.contains("Can't find service"), "error detail kept");

    StringBuilder longErr = new StringBuilder();
    for (int i = 0; i < 500; i++) longErr.append('x');
    o = PhantomProcess.classify(true, false, 3, "", longErr.toString());
    eq(PhantomProcess.OUT_ERROR, o.status, "long error -> ERROR");
    check(o.detail.length() <= 240, "detail is bounded to 240 chars");
  }

  private static void verifyReached() {
    check(PhantomProcess.reached(PhantomProcess.evaluate(0, -1), true), "lifted verified");
    check(!PhantomProcess.reached(PhantomProcess.evaluate(1, -1), true), "still restricted -> not verified");
    check(PhantomProcess.reached(PhantomProcess.evaluate(1, -1), false), "restricted verified");
    check(!PhantomProcess.reached(PhantomProcess.evaluate(-1, -1), true), "unknown -> not verified");
    check(!PhantomProcess.reached(null, true), "null -> not verified");
  }

  private static void tileMapping() {
    // capable + lifted -> active "제한 해제됨"
    eq(PhantomProcess.TILE_ACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_LIFTED, true), "tile active");
    eq("tile_sub_lifted", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_LIFTED, true), "tile lifted text");
    // capable + restricted -> inactive "제한 켜짐"
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_RESTRICTED, true), "tile inactive");
    eq("tile_sub_restricted", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_RESTRICTED, true), "tile restricted text");
    // v1.0.2: not capable -> still INACTIVE (never UNAVAILABLE — the tile must stay tappable)
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_LIFTED, false), "tile inactive without capability");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_RESTRICTED, false), "tile inactive without capability 2");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_UNKNOWN, true), "unknown + capable stays inactive");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_UNKNOWN, false), "unknown + incapable stays inactive");
    eq("tile_sub_lifted_need_perm", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_LIFTED, false),
        "lifted but needs permission");
    eq("tile_sub_restricted_need_perm", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_RESTRICTED, false),
        "restricted but needs permission");
    eq("tile_sub_need_perm", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_UNKNOWN, false),
        "unknown -> permission needed");
    eq("tile_sub_unknown", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_UNKNOWN, true),
        "unknown + capable");
    eq("guard_state_lifted", PhantomProcess.stateLabelKey(PhantomProcess.VERDICT_LIFTED), "state label lifted");
    eq("guard_state_restricted", PhantomProcess.stateLabelKey(PhantomProcess.VERDICT_RESTRICTED), "state label restricted");
    eq("guard_state_unknown", PhantomProcess.stateLabelKey(PhantomProcess.VERDICT_UNKNOWN), "state label unknown");
    for (String key : new String[] {"tile_sub_lifted", "tile_sub_restricted",
        "tile_sub_lifted_need_perm", "tile_sub_restricted_need_perm", "tile_sub_need_perm",
        "tile_sub_unknown", "guard_state_lifted", "guard_state_restricted", "guard_state_unknown"}) {
      check(Lang.hasKey(key), "tile/state Lang key exists: " + key);
    }
  }

  private static void sourceContracts() throws IOException {
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    for (String needle : new String[] {
      "WRITE_SECURE_SETTINGS", "Settings.Global.putString", "Settings.Global.getString",
      "PhantomProcess.settingsPutCommand(lift)", "PhantomProcess.deviceConfigCommand(true)",
      "PhantomProcess.deviceConfigRestoreCommand(prevMaxValue(c))",
      "PhantomProcess.TIMEOUT_SEC", "PhantomProcess.classify", "requestListeningState",
      "readMonitorValue", "guard_err_denied", "guard_err_timeout", "guard_err_launch",
      "guard_err_verify", "guard_err_failed", "guard_err_lift_need_shell", "guard_err_effective",
      // v0.0.2: sync mode read, same-boot cache validity, explicit sync change, restore on restrict
      "SystemClock.elapsedRealtime()", "PhantomProcess.sameBoot", "KEY_MAX_CACHE",
      "KEY_MAX_ELAPSED", "setCachedReadings(c, dcMax, effMax, sync)", "cachedMax(c)",
      "PhantomProcess.syncReadCommand()", "PhantomProcess.syncReadLegacyCommand()",
      "PhantomProcess.syncCommand(persist)", "PhantomProcess.syncReached(after, persist)",
      "PhantomProcess.syncRestoreCommand()", "KEY_SYNC_SET_BY_APP", "syncRestored",
      "static ToggleResult setSyncDisabled(Context c, boolean persist)", "MAX_CACHE_TTL_MS",
      // v1.0.1: Shizuku + real ActivityManager value verified from live readings only
      "ShizukuBridge.usable()", "ShizukuBridge.run(script, PhantomProcess.TIMEOUT_SEC)",
      "PhantomProcess.deviceConfigReadCommand()", "PhantomProcess.suDumpsysMaxCommand()",
      "PhantomProcess.evaluateFull(", "prevMaxValid", "KEY_EFF_CACHE",
      "PhantomProcess.parsePreviousMax(g.stdout)", "PhantomProcess.parseDumpsysMax(d.stdout)",
      "static boolean shizukuUsable(Context c)", "static boolean shellUsable(Context c)",
      "setCachedReadingsIfEpoch(c, dc, eff, sync, epochAtStart)",
      "METHOD_SHIZUKU", "PhantomProcess.reached(st, false)"
    }) {
      check(guard.contains(needle), "PhantomGuard source has: " + needle);
    }
    check(guard.indexOf("RootRunner.Result r2 = shell.run(dcCmd);")
            < guard.indexOf("Probe p = probe(c, shell);", guard.indexOf("RootRunner.Result r2 = shell.run(dcCmd);")),
        "v1.0.1: the DeviceConfig write is followed by a live probe that verifies the real value");
    check(!guard.contains("deviceConfigOk ? PhantomProcess.deviceConfigMaxFor(lift) : prevMax"),
        "v1.0.1: the intended write value is never cached as if it were a reading");
    check(guard.contains("readQuickState(Context c)")
            && guard.contains("PhantomProcess.evaluateFull(\n        readMonitorValue(c), cachedMax(c), cachedEffective(c), cachedSync(c))"),
        "tile quick state uses the live switch plus the last real privileged reading of this boot");
    check(guard.indexOf("hasWritePermission(c)") < guard.indexOf("PhantomProcess.settingsPutCommand(lift)"),
        "WRITE_SECURE_SETTINGS path is tried before the shell (su/Shizuku)");
    check(guard.contains("static ToggleResult toggleDirect(Context c, boolean lift)"),
        "direct permission-only toggle exists for the tile");
    check(guard.contains("String after = readMonitorString(c);")
            && guard.contains("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want)"),
        "v1.0.4: direct path writes the false/true string and re-reads it with Settings.Global.getString");
    check(guard.indexOf("settingsPutCommand(lift)") < guard.indexOf("deviceConfigCommand(true)"),
        "settings put runs before the optional device_config write");

    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    for (String needle : new String[] {
      "extends TileService", "onStartListening()", "onClick()", "getQsTile()",
      "tile.setLabel(Lang.t(\"tile_label\"))", "tile.setSubtitle(Lang.t(PhantomProcess.tileSubtitleKey",
      "tile.setState(state)", "tile.updateTile()", "PhantomProcess.tileState",
      "PhantomGuard.hasWritePermission(this)", "PhantomGuard.toggleDirect(this, lift)", "new Thread(", "startActivityAndCollapse",
      "EXTRA_SHOW_PERMISSION_DIALOG", "Tile.STATE_ACTIVE", "Tile.STATE_INACTIVE",
      // v0.0.2: single-flight gate against rapid double taps + tile-added refresh
      "onTileAdded()", "SingleFlight<Object> TOGGLE", "if (!TOGGLE.begin(SENTINEL))",
      "TOGGLE.take()", "TOGGLE.reset()", "SENTINEL"
    }) {
      check(tile.contains(needle), "PhantomTileService source has: " + needle);
    }
    check(!stripCommentsAndStrings(tile).contains("Tile.STATE_UNAVAILABLE"),
        "v1.0.2: the tile never reports STATE_UNAVAILABLE in code (ColorOS / Android ignore taps on it)");
    String onClickBody = methodBody(tile, "public void onClick()");
    check(onClickBody.indexOf("if (!TOGGLE.begin(SENTINEL))") < onClickBody.indexOf("new Thread("),
        "the in-flight gate is checked before a su worker thread is started");
    int takeAt = onClickBody.indexOf("TOGGLE.take()");
    check(takeAt > 0 && onClickBody.indexOf("redrawAfterChange(app);", takeAt) > takeAt,
        "the gate is released before the tile redraw after a su toggle (v0.1.2: redrawAfterChange)");
    check(onClickBody.contains("new Thread(") && onClickBody.indexOf("new Thread(") < onClickBody.lastIndexOf("openApp()"),
        "su toggle runs on a worker thread before the openApp fallback");

    String runner = read("src/dev/warage/padguard/RootRunner.java");
    check(runner.contains("p.waitFor(timeoutSec, TimeUnit.SECONDS)"),
        "RootRunner waits with a timeout");
    check(runner.contains("p.destroyForcibly()"), "RootRunner kills a hung su process");
    check(runner.contains("timedOut"), "RootRunner reports timeouts");
    for (String needle : new String[] {
      "private static void killHard(Process p)", "p.waitFor(REAP_WAIT_SEC, TimeUnit.SECONDS)",
      "TIMEOUT_DRAIN_JOIN_MS", "NORMAL_DRAIN_JOIN_MS", "joinQuietly(tOut, joinMs)",
      "synchronized (sink)", "private static String text(ByteArrayOutputStream sink)",
      "closeQuietly(p.getOutputStream())", "t.setDaemon(true)"
    }) {
      check(runner.contains(needle), "RootRunner v0.0.2 source has: " + needle);
    }
    check(runner.indexOf("boolean timedOut = !finished;") < runner.indexOf("killHard(p);",
            runner.indexOf("boolean timedOut = !finished;"))
        && runner.indexOf("killHard(p);", runner.indexOf("boolean timedOut = !finished;"))
            < runner.indexOf("joinQuietly(tOut, joinMs)"),
        "timeout -> SIGKILL + reap -> short bounded drain join");

    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:name=\".PhantomTileService\""), "tile service declared");
    check(manifest.contains("android:name=\"android.service.quicksettings.action.QS_TILE\""),
        "QS_TILE intent filter");
    check(manifest.contains("android:permission=\"android.permission.BIND_QUICK_SETTINGS_TILE\""),
        "BIND_QUICK_SETTINGS_TILE permission on the service");
    check(manifest.contains("android:icon=\"@drawable/ic_tile_guard\""), "tile icon declared");
    check(manifest.contains("android:label=\"@string/tile_label\""), "tile label declared");
    check(new File("res/drawable/ic_tile_guard.xml").isFile(), "tile icon vector exists");

    String main = read("src/dev/warage/padguard/MainActivity.java");
    for (String needle : new String[] {
      "buildGuardStatusCard(page)", "buildGuardToggleCard(page)", "buildGuardPermissionCard(page)",
      "buildGuardTileCard(page)", "PhantomGuard.toggle(MainActivity.this, lift)",
      "PhantomGuard.refreshTile(this)", "showPermissionDialog()", "PhantomProcess.adbGrantCommand()",
      "PhantomProcess.adbToggleCommand(true)", "PhantomProcess.adbToggleCommand(false)",
      "PhantomProcess.targetLiftedForNextTap(guardState.verdict)", "worker.submit(",
      // v0.0.2: sync row + confirm dialog + action, deferred auto-theme recreate, diagnostic report
      "guard_sync_btn_persist", "guard_sync_btn_restore", "PhantomProcess.syncAtRisk(st)",
      "showSyncConfirmDialog(persist)", "runSyncToggle(persist)",
      "PhantomGuard.setSyncDisabled(MainActivity.this, persist)",
      "guard_notice_sync_restored", "PhantomProcess.adbSyncCommand(true)",
      "PhantomProcess.adbSyncCommand(false)",
      "DeferredRecreate themeRecreate", "themeRecreate.onSystemThemeFlip(working())",
      "themeRecreate.clear()", "private boolean applyDeferredThemeRecreate()",
      "guard_notice_sync_persisted", "guard_notice_sync_restored_now",
      "private Diagnostic.Report diagnosticReport()", "private void copyDiagnostic()",
      "private void shareDiagnostic()", "Diagnostic.build(diagnosticReport())",
      "TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName)",
      "notify_summary_attention_label", "notify_summary_ok_label", "notify_sort_caption",
      "notify_sort_attention", "notify_sort_name", "setNotifySort"
    }) {
      check(main.contains(needle), "MainActivity source has: " + needle);
    }
    check(main.indexOf("themeRecreate.onSystemThemeFlip(working())") < main.indexOf("if (applyDeferredThemeRecreate()) return;"),
        "onConfigurationChanged defers the recreate before finishToggle can run it");
    check(main.indexOf("private void copyDiagnostic()") < main.indexOf("Diagnostic.build(diagnosticReport()), Lang.t(\"diag_copied\")"),
        "copyDiagnostic copies the built report");
    check(main.indexOf("public void onConfigurationChanged") < main.indexOf("themeRecreate.onSystemThemeFlip(working())"),
        "the deferred recreate lives in onConfigurationChanged");
    check(count(main, "if (applyDeferredThemeRecreate()) return;") >= 2,
        "finishToggle and finishSyncToggle both run the deferred recreate");
    String deferred = read("src/dev/warage/padguard/DeferredRecreate.java");
    check(!deferred.contains("import android."), "DeferredRecreate is pure Java");
    String diag = read("src/dev/warage/padguard/Diagnostic.java");
    check(!diag.contains("import android."), "Diagnostic is pure Java");
  }

  private static int count(String haystack, String needle) {
    int n = 0, i = 0;
    while ((i = haystack.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
  }

  /** v0.0.3: boot-stamp edge cases, dumpsys hardening, SDK-aware ADB verify script, partial lift,
   * and the fixed sync-restore / boot-count contracts in PhantomGuard. */
  private static void v003Audit() throws IOException {
    // --- sameBoot: a 0 stamp (right after boot) or an early stamp must not look "same boot" ---
    check(PhantomProcess.sameBoot(0L, 0L), "stamp 0 at clock 0 is the same boot");
    check(!PhantomProcess.sameBoot(0L, 1L), "stamp 0 is ambiguous: later clock is not trusted");
    check(!PhantomProcess.sameBoot(0L, 600000L), "stamp 0 after a reboot is never trusted (v0.0.3)");
    check(PhantomProcess.sameBoot(3000L, 4000L), "elapsed-only fallback: 3s stamp at 4s is same boot");
    check(!PhantomProcess.sameBoot(3000L, 2000L), "elapsed-only fallback: clock restarted -> reboot");

    // Boot counter: authoritative even when the new boot's elapsed value is larger than the stamp.
    check(PhantomProcess.sameBoot(3000L, 7, 600000L, 8) == false,
        "early stamp + next boot counter -> rebooted (elapsed alone would wrongly say same boot)");
    check(PhantomProcess.sameBoot(3000L, 7, 600000L, 7), "same boot counter -> same boot despite long uptime");
    check(PhantomProcess.sameBoot(0L, 7, 0L, 7), "stamp 0 with equal boot counter -> same boot");
    check(PhantomProcess.sameBoot(0L, 7, 600000L, 7), "stamp 0 with equal boot counter -> trusted");
    check(!PhantomProcess.sameBoot(0L, 7, 600000L, 8), "stamp 0 with a new boot counter -> rebooted");
    check(!PhantomProcess.sameBoot(0L, -1, 600000L, -1), "unknown boot counters fall back to the 0-stamp rule");
    check(!PhantomProcess.sameBoot(5000L, -1, 1000L, -1), "unknown boot counters fall back to elapsed");
    check(PhantomProcess.sameBoot(5000L, -1, 7000L, -1), "unknown boot counters: later elapsed is trusted");
    check(PhantomProcess.sameBoot(5000L, 3, 7000L, -1), "one unknown boot counter -> elapsed fallback");
    check(!PhantomProcess.sameBoot(-1L, 7, 600000L, 7), "missing elapsed stamp is never trusted even if a boot counter exists");
    check(!PhantomProcess.sameBoot(100L, -1, -1L, 7), "missing now stamp is never trusted");
    eq("boot_count", PhantomProcess.BOOT_COUNT_KEY, "Settings.Global boot counter key");

    // --- dumpsys activity settings parser hardening ---
    eq(32L, PhantomProcess.parseDumpsysMax("  max_phantom_processes = 32\n"), "blanks around = tolerated");
    eq(64L, PhantomProcess.parseDumpsysMax("max_phantom_processes:\t64\r\n"), "colon + tab + CRLF tolerated");
    eq(32L, PhantomProcess.parseDumpsysMax("  max_phantom_processes=32 (default)\r\n"), "trailing text ignored");
    eq(32L, PhantomProcess.parseDumpsysMax("mymax_phantom_processes=4\n  max_phantom_processes=32"),
        "substring of a longer identifier is skipped (whole-token match)");
    eq(2147483647L, PhantomProcess.parseDumpsysMax("MAX_KEY=1\n max_phantom_processes=2147483647"),
        "second occurrence with a valid value");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes=null"), "null -> unknown");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes="), "missing value -> unknown");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes 32"), "no separator -> unknown");

    // --- Android-version-aware ADB verify script ---
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(33),
        "API 33+ uses get_sync_disabled_for_tests");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(36),
        "API 36 (Android 16) uses get_sync_disabled_for_tests");
    eq(PhantomProcess.syncReadLegacyCommand(), PhantomProcess.syncReadCommandForSdk(32),
        "API 32 (Android 12L) falls back to is_sync_disabled_for_tests");
    eq(PhantomProcess.syncReadLegacyCommand(), PhantomProcess.syncReadCommandForSdk(28),
        "API 28 falls back to is_sync_disabled_for_tests");
    eq("adb shell device_config get_sync_disabled_for_tests", PhantomProcess.adbSyncReadCommand(35),
        "ADB sync read (13+)");
    eq("adb shell device_config is_sync_disabled_for_tests", PhantomProcess.adbSyncReadCommand(32),
        "ADB sync read (12)");
    eq("adb shell settings get global settings_enable_monitor_phantom_procs",
        PhantomProcess.adbSettingsReadCommand(), "ADB settings read");
    eq("adb shell device_config get activity_manager max_phantom_processes",
        PhantomProcess.adbDeviceConfigReadCommand(), "ADB device_config read");
    eq("adb shell \"dumpsys activity settings | grep max_phantom_processes\"",
        PhantomProcess.adbDumpsysMaxCommand(), "ADB effective dumpsys read");
    String v36 = PhantomProcess.adbVerifyScript(36);
    String[] lines36 = v36.split("\n");
    eq(4, lines36.length, "verify script has 4 lines (Android 13+)");
    eq(PhantomProcess.adbSettingsReadCommand(), lines36[0], "line 1 reads the global setting");
    eq(PhantomProcess.adbDeviceConfigReadCommand(), lines36[1], "line 2 reads DeviceConfig");
    eq("adb shell device_config get_sync_disabled_for_tests", lines36[2], "line 3 reads the sync mode (13+)");
    eq(PhantomProcess.adbDumpsysMaxCommand(), lines36[3], "line 4 reads the effective max via dumpsys");
    String v32 = PhantomProcess.adbVerifyScript(32);
    check(v32.contains("adb shell device_config is_sync_disabled_for_tests"), "Android 12 script uses the legacy sync read");
    check(!v32.contains("get_sync_disabled_for_tests"), "Android 12 script never asks for the 13+ sync command");
    check(v36.contains("get_sync_disabled_for_tests") && !v36.contains("is_sync_disabled_for_tests"),
        "Android 13+ script never asks for the legacy sync command");
    for (int sdk : new int[] {28, 31, 32, 33, 34, 35, 36}) {
      String s = PhantomProcess.adbVerifyScript(sdk);
      check(s.startsWith("adb shell "), "script starts with adb shell (API " + sdk + ")");
      check(s.contains("dumpsys activity settings") && s.contains("max_phantom_processes"),
          "script includes the effective dumpsys line (API " + sdk + ")");
    }

    // --- partial lift: only the DeviceConfig cap is raised while monitoring stays on ---
    check(PhantomProcess.partialLiftOnly(PhantomProcess.evaluate(1, 2147483647L)),
        "monitor 1 + unlimited DeviceConfig = partial lift (excessive-CPU check still on)");
    check(!PhantomProcess.partialLiftOnly(PhantomProcess.evaluate(0, 2147483647L)),
        "both off -> not partial");
    check(!PhantomProcess.partialLiftOnly(PhantomProcess.evaluate(0, -1)),
        "settings-only lift -> not partial");
    check(!PhantomProcess.partialLiftOnly(PhantomProcess.evaluate(-1, 2147483647L)),
        "monitor unset (China ROM without the switch) -> no claim either way");
    check(!PhantomProcess.partialLiftOnly(PhantomProcess.evaluate(1, 32)), "restricted -> not partial");
    check(!PhantomProcess.partialLiftOnly(null), "null -> not partial");
    check(Lang.hasKey("guard_note_partial"), "partial-lift caption key exists");

    // --- PhantomGuard source contracts for v0.0.3 fixes (v1.0.1: su/Shizuku Shell form) ---
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    for (String needle : new String[] {
      "KEY_ROOT_BOOT_COUNT", "KEY_MAX_BOOT_COUNT", "static int bootCount(Context c)",
      "PhantomProcess.BOOT_COUNT_KEY", "SafePrefs.integer(p, KEY_ROOT_BOOT_COUNT, -1)",
      "SafePrefs.integer(p, KEY_MAX_BOOT_COUNT, -1)", "bootCount(c)",
      "private static boolean restoreOwnSyncIfNeeded(Context c, boolean lift, Shell shell)",
      "if (lift || !syncSetByApp(c)) return false;",
      "static int readSync(Shell shell, int sdkInt)",
      "readSync(shell, Build.VERSION.SDK_INT)",
      "if (persist) setSyncSetByApp(c, true);",
      "if (!persist) setSyncSetByApp(c, false);"
    }) {
      check(guard.contains(needle), "PhantomGuard v0.0.3 source has: " + needle);
    }
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int shellBranch = toggle.indexOf("if (shell != null) {");
    int restoreShell = toggle.indexOf("restoreOwnSyncIfNeeded(c, lift, shell)");
    check(shellBranch > 0 && restoreShell > shellBranch,
        "the privileged shell path restores PadGuard's own sync block before returning");
    check(count(toggle, "restoreOwnSyncIfNeeded(") == 1,
        "v1.0.1: the unified toggle goes through restoreOwnSyncIfNeeded once (su and Shizuku share the shell path)");
    String helper = methodBody(guard, "private static boolean restoreOwnSyncIfNeeded(Context c, boolean lift, Shell shell)");
    for (String needle : new String[] {"if (lift || !syncSetByApp(c)) return false;", "syncSetByApp(c)", "syncRestoreCommand()", "setSyncSetByApp(c, false)"}) {
      check(helper.contains(needle), "restoreOwnSyncIfNeeded has: " + needle);
    }
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(!direct.contains(".su(") && !direct.contains("RootRunner") && !direct.contains("ShizukuBridge.run"),
        "toggleDirect (tile main thread) still never launches su or a Shizuku process");
    String syncToggle = methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)");
    int remember = syncToggle.indexOf("if (persist) setSyncSetByApp(c, true);");
    int verify = syncToggle.indexOf("int after = readSync(shell, Build.VERSION.SDK_INT);");
    int cleared = syncToggle.indexOf("if (!persist) setSyncSetByApp(c, false);");
    check(remember > 0 && verify > remember && cleared > verify,
        "persist is remembered as soon as the command exits 0; restore clears the flag only after verification");
    String readSync = methodBody(guard, "static int readSync(Shell shell, int sdkInt)");
    check(readSync.indexOf("if (sdkInt >= 33)") > 0 && readSync.indexOf("syncReadLegacyCommand()") > 0,
        "readSync asks the 13+ command only on API 33+ and keeps the Android 12 fallback");
    String rootCached = methodBody(guard, "static boolean rootCached(Context c)");
    check(rootCached.contains("PhantomProcess.sameBoot(") && rootCached.contains("bootCount(c)"),
        "rootCached compares the boot counter with the stored stamp");

    // --- MainActivity source contracts for v0.0.3 ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    for (String needle : new String[] {
      "PhantomProcess.partialLiftOnly(st)", "guard_note_partial",
      "PhantomProcess.adbVerifyScript(Build.VERSION.SDK_INT, adbShellKind)", "guard_cmd_verify_label",
      "guard_cmd_copy_verify", "guard_cmd_verify_caption",
      "Diagnostic.tally(", "new Diagnostic.AppCheck()",
      "send.resolveActivity(getPackageManager()) == null",
      "private void onNotifyRefreshClick()", "notifyLoading", "notify_recheck", "notify_rechecking",
      "notifyLoading ? \"notify_rechecking\" : \"notify_recheck\"",
      "if (notifyLoading) busyRow(card, Lang.t(\"notify_rechecking\"));",
      "private boolean guardQuietRunning;", "if (guardLoading || guardBusy || syncBusy || guardQuietRunning) return;"
    }) {
      check(main.contains(needle), "MainActivity v0.0.3 source has: " + needle);
    }
    check(main.indexOf("send.resolveActivity(getPackageManager()) == null")
            < main.indexOf("startActivity(Intent.createChooser(send"),
        "shareDiagnostic checks for a handler before opening the chooser (v0.0.3)");
    check(main.contains("new SimpleDateFormat(\"yyyy-MM-dd HH:mm\", Locale.US)"),
        "diagnostic time has no timezone offset (v0.0.3)");
    check(!main.contains("yyyy-MM-dd HH:mm Z"), "old timezone-bearing time format is gone");
    String notifyRefresh = methodBody(main, "private void onNotifyRefreshClick()");
    check(notifyRefresh.indexOf("notifyLoading = true;") > 0
            && notifyRefresh.contains("AppCatalog.invalidate();")
            && notifyRefresh.contains("worker.submit(")
            && notifyRefresh.indexOf("notifyLoading = false;") > notifyRefresh.indexOf("worker.submit("),
        "onNotifyRefreshClick invalidates the catalogue on the worker and clears the spinner on the UI thread");
    String onResume = methodBody(main, "protected void onResume()");
    int notifyBranch = onResume.indexOf("if (Tabs.NOTIFY.equals(tab))");
    int guardCall = onResume.indexOf("refreshGuardQuiet();");
    check(notifyBranch > 0 && guardCall > notifyBranch,
        "onResume refreshes the Notify tab directly and only probes su on the Guard tab (v0.0.3)");
    check(!onResume.contains("AppCatalog.invalidate();\n    refreshGuardQuiet();"),
        "onResume no longer fires su on every resume from the Notify tab");
    check(onResume.indexOf("Tabs.GUARD.equals(tab) || guardState == null") > 0,
        "the quiet su probe is limited to the Guard tab or a missing state");
    String guardQuiet = methodBody(main, "private void refreshGuardQuiet()");
    check(guardQuiet.indexOf("guardQuietRunning = true;") > 0
            && guardQuiet.contains("postUi(() -> guardQuietRunning = false);")
            && guardQuiet.contains("guardQuietRunning = false;\n                guardState = fs;"),
        "refreshGuardQuiet is single-flight and resets its gate on both the success and failure paths");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("<action android:name=\"android.intent.action.SEND\"/>"),
        "manifest <queries> declares ACTION_SEND for the share-handler check");
    check(manifest.contains("<data android:mimeType=\"text/plain\"/>")
            && manifest.indexOf("android.intent.action.SEND") < manifest.indexOf("</queries>"),
        "ACTION_SEND text/plain query sits inside <queries>");
    String status = read("src/dev/warage/padguard/AppStatus.java");
    check(Diagnostic.NOTIF_UNKNOWN == -1 && Diagnostic.NOTIF_BLOCKED == 0 && Diagnostic.NOTIF_ALLOWED == 1,
        "Diagnostic notification constants match the AppStatus contract");
    check(status.contains("NOTIF_UNKNOWN = -1") && status.contains("NOTIF_BLOCKED = 0")
            && status.contains("NOTIF_ALLOWED = 1"),
        "AppStatus declares the same -1/0/1 notification states");
  }

  /**
   * v0.0.4: read-only ColorOS Athena probe (com.oplus.athena), cache freshness, and the tile's
   * stale-cache su re-probe when device_config was changed externally with ADB.
   */
  private static void v004Audit() throws IOException {
    // --- Athena read-only status: commands, list parsing, verdict ---
    eq("com.oplus.athena", PhantomProcess.ATHENA_PKG, "Athena package name");
    eq(0, PhantomProcess.ATHENA_UNKNOWN, "Athena unknown sentinel");
    eq(1, PhantomProcess.ATHENA_ENABLED, "Athena enabled sentinel");
    eq(2, PhantomProcess.ATHENA_DISABLED, "Athena disabled sentinel");
    eq("pm list packages -d com.oplus.athena", PhantomProcess.athenaDisabledCommand(),
        "read-only disabled list command");
    eq("pm list packages -e com.oplus.athena", PhantomProcess.athenaEnabledCommand(),
        "read-only enabled list command");
    check(PhantomProcess.athenaListContains("package:com.oplus.athena\n", "com.oplus.athena"),
        "package: line matches");
    check(PhantomProcess.athenaListContains("package:other.pkg\r\npackage:com.oplus.athena\r\n", "com.oplus.athena"),
        "CRLF multi-line output matches");
    check(!PhantomProcess.athenaListContains("package:com.oplus.athena.extra\n", "com.oplus.athena"),
        "a longer package name never matches");
    check(!PhantomProcess.athenaListContains("package:com.oplus.athenax\n", "com.oplus.athena"),
        "a suffix-extended name never matches");
    check(!PhantomProcess.athenaListContains("com.oplus.athena\n", "com.oplus.athena"),
        "missing package: prefix does not match");
    check(!PhantomProcess.athenaListContains(null, "com.oplus.athena")
            && !PhantomProcess.athenaListContains("", "com.oplus.athena"),
        "null/empty output -> no match");
    eq(PhantomProcess.ATHENA_DISABLED,
        PhantomProcess.parseAthenaStatus("package:com.oplus.athena\n", "package:com.oplus.athena\n"),
        "disabled wins when both lists mention it");
    eq(PhantomProcess.ATHENA_DISABLED,
        PhantomProcess.parseAthenaStatus("package:com.oplus.athena\n", ""), "disabled only");
    eq(PhantomProcess.ATHENA_ENABLED,
        PhantomProcess.parseAthenaStatus("", "package:com.oplus.athena\n"), "enabled only");
    eq(PhantomProcess.ATHENA_UNKNOWN, PhantomProcess.parseAthenaStatus("", ""),
        "neither list (non-ColorOS / not installed) -> unknown");
    eq(PhantomProcess.ATHENA_UNKNOWN, PhantomProcess.parseAthenaStatus(null, null),
        "null outputs -> unknown");
    eq("tip_athena_status_enabled", PhantomProcess.athenaLabelKey(PhantomProcess.ATHENA_ENABLED),
        "enabled label key");
    eq("tip_athena_status_disabled", PhantomProcess.athenaLabelKey(PhantomProcess.ATHENA_DISABLED),
        "disabled label key");
    eq("tip_athena_status_unknown", PhantomProcess.athenaLabelKey(PhantomProcess.ATHENA_UNKNOWN),
        "unknown label key");
    eq("tip_athena_status_unknown", PhantomProcess.athenaLabelKey(99), "bogus status -> unknown");
    eq("활성", Lang.t("ko", "tip_athena_status_enabled"), "ko Athena enabled pill");
    eq("비활성화됨", Lang.t("ko", "tip_athena_status_disabled"), "ko Athena disabled pill");
    eq("미확인", Lang.t("ko", "tip_athena_status_unknown"), "ko Athena unknown pill");
    for (String key : new String[] {"tip_athena_status_label", "tip_athena_status_enabled",
        "tip_athena_status_disabled", "tip_athena_status_unknown", "tip_athena_status_checking",
        "tip_athena_status_caption", "tip_athena_need_root"}) {
      check(Lang.hasKey(key), "Athena Lang key exists: " + key);
    }

    // --- Read-only guarantee: the probe only ever lists packages ---
    String proc = read("src/dev/warage/padguard/PhantomProcess.java");
    check(!proc.contains("disable-user") && !proc.contains("pm enable")
            && !proc.contains("pm disable"),
        "PhantomProcess has no Athena write command (read-only)");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(guard.contains("static int probeAthena(Context c)")
            && guard.contains("PhantomProcess.athenaDisabledCommand()")
            && guard.contains("PhantomProcess.athenaEnabledCommand()")
            && guard.contains("PhantomProcess.parseAthenaStatus("),
        "PhantomGuard.probeAthena reads both package lists through su");
    String probe = methodBody(guard, "static int probeAthena(Context c)");
    check(!probe.contains("disable-user") && !probe.contains("pm enable") && !probe.contains("pm disable"),
        "probeAthena never enables or disables Athena");
    check(probe.indexOf("athenaDisabledCommand()") < probe.indexOf("athenaEnabledCommand()"),
        "probeAthena asks the disabled list first and skips the enabled list when disabled");
    check(guard.contains("KEY_ATHENA_STATUS") && guard.contains("athenaCacheFresh(Context c, long maxAgeMs)")
            && guard.contains("cachedAthena(Context c)") && guard.contains("ATHENA_CACHE_MS"),
        "Athena cache + freshness helpers exist");
    String aGuard = read("src/dev/warage/padguard/MainActivity.java");
    String tips = methodBody(aGuard, "private void buildColorOsTipsCard(LinearLayout page)");
    check(tips.contains("PhantomProcess.athenaLabelKey(athenaStatus)")
            && tips.contains("pillRow(card, Lang.t(\"tip_athena_status_label\")")
            && tips.contains("tip_athena_status_caption") && tips.contains("tip_athena_need_root"),
        "COLOROS TIPS shows the honest Athena status pill + read-only caption");
    check(tips.contains("ATHENA_DISABLE_CMD") && tips.contains("ATHENA_ENABLE_CMD")
            && tips.contains("tip_athena_copy"),
        "copyable Athena commands stay manual in COLOROS TIPS");
    check(tips.contains("Readiness.Level.WARN") && tips.contains("Readiness.Level.OK")
            && tips.contains("Readiness.Level.INFO"),
        "Athena pill maps 활성/비활성화됨/미확인 to WARN/OK/INFO");
    for (String cmd : new String[] {"ATHENA_DISABLE_CMD = \"adb shell pm disable-user --user 0 com.oplus.athena\"",
        "ATHENA_ENABLE_CMD = \"adb shell pm enable com.oplus.athena\""}) {
      check(aGuard.contains(cmd), "MainActivity keeps the manual command constant: " + cmd);
    }
    String refreshAthena = methodBody(aGuard, "private void refreshAthena(boolean force)");
    check(refreshAthena.contains("if (!PhantomGuard.shellUsable(this))") && refreshAthena.contains("PhantomGuard.probeAthena(MainActivity.this)")
            && refreshAthena.indexOf("PhantomGuard.probeAthena(MainActivity.this)") > refreshAthena.indexOf("worker.submit("),
        "Athena probe only runs with a usable shell (su or Shizuku), on the worker thread");
    check(aGuard.contains("onNotifyRefreshClick()") && methodBody(aGuard, "private void onNotifyRefreshClick()")
            .contains("PhantomGuard.probeAthena(MainActivity.this)"),
        "[전부 재점검] also refreshes the Athena pill");

    // --- cacheFresh: fresh only in the same boot and inside the age window ---
    check(PhantomProcess.cacheFresh(1000L, 7, 2000L, 7, 5000L), "same boot inside the window -> fresh");
    check(!PhantomProcess.cacheFresh(1000L, 7, 2000L, 8, 5000L), "boot counter changed -> stale");
    check(!PhantomProcess.cacheFresh(1000L, 7, 6000L, 7, 5000L), "age == window -> stale");
    check(PhantomProcess.cacheFresh(1000L, 7, 5999L, 7, 5000L), "age just under the window -> fresh");
    check(!PhantomProcess.cacheFresh(-1L, 7, 2000L, 7, 5000L), "missing stamp -> stale");
    check(!PhantomProcess.cacheFresh(1000L, 7, 2000L, 7, 0L), "zero maxAge -> stale");
    check(!PhantomProcess.cacheFresh(3000L, -1, 2000L, -1, 5000L), "elapsed fallback after reboot -> stale");
    check(PhantomProcess.cacheFresh(3000L, -1, 4000L, -1, 5000L), "elapsed fallback same boot -> fresh");

    // --- PhantomGuard: probe stamp always recorded; tile can tell stale from fresh ---
    check(guard.contains("static boolean maxCacheFresh(Context c, long maxAgeMs)")
            && guard.contains("PhantomProcess.cacheFresh("),
        "PhantomGuard exposes maxCacheFresh backed by PhantomProcess.cacheFresh");
    String setMax = methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)");
    int stamp = setMax.indexOf("e.putLong(KEY_MAX_ELAPSED");
    int branch = setMax.indexOf("if (dcMax >= 0)");
    check(stamp > 0 && branch > stamp,
        "setCachedReadings stamps the probe time even when a value is unknown (before the value branch)");
    check(setMax.contains("e.remove(KEY_MAX_CACHE)") && !setMax.contains("remove(KEY_MAX_ELAPSED)"),
        "an unknown max drops only the value, keeping the probe stamp");
    String cachedMaxM = methodBody(guard, "static long cachedMax(Context c)");
    String readingsFreshM = methodBody(guard, "private static boolean readingsFresh(Context c, long maxAgeMs)");
    check(cachedMaxM.contains("readingsFresh(c, MAX_CACHE_TTL_MS)")
            && readingsFreshM.contains("PhantomProcess.cacheFresh(")
            && cachedMaxM.contains("shellUsable(c)"),
        "cachedMax uses the shared cacheFresh rule (24 h TTL within the same boot) and needs a usable shell");

    // --- PhantomTileService: stale cache re-probed through su when the panel opens ---
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    check(tile.contains("onStopListening()") && tile.contains("private volatile boolean listening;"),
        "tile tracks whether it is still listening");
    check(tile.contains("SingleFlight<Object> PROBE") && tile.contains("PROBE_SENTINEL")
            && tile.contains("PROBE.begin(PROBE_SENTINEL)") && tile.contains("PROBE.take()")
            && tile.contains("PROBE.reset()"),
        "tile probe is single-flight and always releases its gate");
    check(tile.contains("static final long PROBE_MIN_INTERVAL_MS = 10_000L;"),
        "tile probe is rate-limited to 10 s");
    String start = methodBody(tile, "public void onStartListening()");
    check(start.indexOf("updateTile();") > 0 && start.indexOf("refreshFromSuIfStale();") > start.indexOf("updateTile();"),
        "onStartListening shows the cached state first and then refreshes from su if stale");
    String refreshTile = methodBody(tile, "private void refreshFromSuIfStale()");
    check(refreshTile.contains("if (!PhantomGuard.shellUsable(this)) return;")
            && refreshTile.indexOf("PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)") > 0
            && refreshTile.indexOf("if (!PROBE.begin(PROBE_SENTINEL)) return;") > 0,
        "the tile only probes with a usable shell (su or Shizuku), when the cache is stale, and one at a time");
    check(refreshTile.contains("new Thread(") && refreshTile.contains("PhantomGuard.readState(app, true)")
            && refreshTile.contains("if (listening) updateTile();"),
        "the tile probe runs readState(true) off the main thread and redraws only while listening");
    check(!refreshTile.contains("toggle(") && !refreshTile.contains("putInt(") && !refreshTile.contains("deviceConfigCommand("),
        "the tile's stale-cache refresh is read-only");
  }

  /**
   * v0.0.5 audit: dumpsys parser skips non-numeric occurrences, the ADB-only toggle verifies the
   * full verdict (DeviceConfig override), the su toggle keeps the last known DeviceConfig value
   * and verifies the verdict, and an epoch stops a concurrent tile probe from overwriting a
   * toggle's fresh cache.
   */
  private static void v005Audit() throws Exception {
    // --- tile concurrency: a racing begin() admits exactly one flight (double-tap / probe races) ---
    {
      final SingleFlight<Object> gate = new SingleFlight<>();
      final Object a = new Object();
      final java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
      final java.util.concurrent.atomic.AtomicInteger won = new java.util.concurrent.atomic.AtomicInteger();
      Thread[] threads = new Thread[8];
      for (int t = 0; t < threads.length; t++) {
        threads[t] = new Thread(() -> {
          try {
            start.await();
          } catch (InterruptedException ignored) {
          }
          if (gate.begin(a)) won.incrementAndGet();
        });
      }
      for (Thread t : threads) t.start();
      start.countDown();
      for (Thread t : threads) t.join(3000);
      eq(1, won.get(), "8 racing tile threads: exactly one su flight is admitted (v0.0.5)");
      check(gate.isBusy() && gate.peek() == a, "the admitted flight stays active until delivery");
      eq(a, gate.take(), "completion takes the admitted callback");
      check(!gate.isBusy(), "gate is idle again after take");
      // adopt works in RUNNING and in DELIVERING (recreated screen takes over the result).
      Object b = new Object();
      Object c = new Object();
      check(gate.begin(a) && gate.adopt(b) && gate.peek() == b, "adopt during RUNNING hands over the callback");
      check(gate.complete() && gate.isDelivering() && gate.adopt(c) && gate.peek() == c,
          "adopt during DELIVERING still hands over the callback");
      eq(c, gate.take(), "the delivered result reaches the last adopted callback");
      check(!gate.complete(), "complete on an idle gate is false");
      check(!gate.adopt(b), "adopt on an idle gate is false");
    }

    // --- dumpsys parser: a null/non-numeric occurrence must not end the scan ---
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes=null\n  max_phantom_processes=32"),
        "a null occurrence does not hide a later numeric value (v0.0.5)");
    eq(64L, PhantomProcess.parseDumpsysMax("max_phantom_processes=abc\nmax_phantom_processes=64"),
        "a non-numeric occurrence is skipped (v0.0.5)");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes=null\nmax_phantom_processes=null"),
        "all occurrences null -> unknown");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes=\nmax_phantom_processes="),
        "all occurrences empty -> unknown");

    // --- ADB-only toggle: global switch alone does not decide the verdict ---
    check(!PhantomProcess.reached(PhantomProcess.evaluate(1, 2147483647L), false),
        "monitor=1 with an unlimited DeviceConfig cap is NOT restricted (DeviceConfig carries it)");
    check(!PhantomProcess.reached(PhantomProcess.evaluate(-1, 2147483647L), false),
        "unset monitor with unlimited DeviceConfig is not restricted either");
    check(PhantomProcess.reached(PhantomProcess.evaluate(1, 32), false),
        "monitor=1 + default cap is restricted");
    check(PhantomProcess.reached(PhantomProcess.evaluate(0, 2147483647L), true),
        "monitor=0 + unlimited DeviceConfig is lifted");
    check(PhantomProcess.reached(PhantomProcess.evaluate(0, 32), true),
        "monitor=0 lifts even when the DeviceConfig cap is the default 32");
    check(!PhantomProcess.reached(PhantomProcess.evaluate(1, 32), true),
        "monitor=1 + default cap is not lifted");

    // --- PhantomGuard source contracts for the v0.0.5 fixes ---
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(guard.contains("import java.util.concurrent.atomic.AtomicLong;"),
        "PhantomGuard imports AtomicLong for the cache epoch");
    check(guard.contains("private static final AtomicLong CACHE_EPOCH = new AtomicLong();"),
        "PhantomGuard declares the cache epoch");
    String setMax = methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)");
    int bump = setMax.indexOf("CACHE_EPOCH.incrementAndGet();");
    int editor = setMax.indexOf("SharedPreferences.Editor e");
    check(bump > 0 && editor > bump,
        "setCachedReadings bumps the epoch before writing the cache");
    String setRoot = methodBody(guard, "static void setRootState(Context c, boolean ok)");
    check(setRoot.contains("CACHE_EPOCH.incrementAndGet();")
            && setRoot.indexOf("CACHE_EPOCH.incrementAndGet();") < setRoot.indexOf("e.remove(KEY_MAX_CACHE)"),
        "a negative root probe also bumps the epoch before dropping the cache");
    String readState = methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    int epochGet = readState.indexOf("final long epochAtStart = CACHE_EPOCH.get();");
    int probeCall = readState.indexOf("Probe p = probe(c, shell);");
    int guardedWrite = readState.indexOf("setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);");
    check(epochGet > 0 && probeCall > epochGet && guardedWrite > probeCall,
        "readState captures the epoch before the privileged probe and writes the root flag + readings only when no toggle changed it (v0.0.5; atomic v0.0.6; root+readings together v0.0.8)");
    check(!readState.contains("if (CACHE_EPOCH.get() == epochAtStart)"),
        "the non-atomic check-then-write is gone from readState");

    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(!direct.contains(".su(") && !direct.contains("RootRunner") && !direct.contains("ShizukuBridge.run"),
        "toggleDirect (tile main thread) still never launches su or a Shizuku process");
    int directRead = direct.indexOf("String after = readMonitorString(c);");
    int okGuard = direct.indexOf("if (put && want.equalsIgnoreCase(after))");
    int okReturn = direct.indexOf("return new ToggleResult(true, METHOD_PERMISSION, false, null);", okGuard);
    check(directRead > 0 && okGuard > directRead && okReturn > okGuard,
        "v1.0.4: toggleDirect reads the stored string back (Settings.Global.getString) and accepts the write only when it equals false/true");
    check(!direct.contains("effectiveKnown()") && !direct.contains("reached(quick"),
        "v1.0.3: the ActivityManager verdict no longer blocks a WRITE_SECURE_SETTINGS-only tile toggle");

    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int prevRead = toggle.indexOf("PhantomProcess.parsePreviousMax(g.stdout)");
    int dcWrite = toggle.indexOf("RootRunner.Result r2 = shell.run(dcCmd);");
    check(prevRead > 0 && dcWrite > prevRead,
        "the shell path reads and remembers the previous DeviceConfig value before writing");
    check(toggle.contains("savePrevMax(c, cur);") && toggle.contains("PhantomProcess.deviceConfigRestoreCommand(prevMaxValue(c))"),
        "lift saves the previous value and restrict restores it (delete when it was null)");
    check(!toggle.contains("setCachedMax(c, deviceConfigOk ?") && !toggle.contains("deviceConfigMaxFor(lift) : prevMax"),
        "the intended write value is never cached as a reading (v1.0.1)");
    int afterProbe = toggle.indexOf("Probe p = probe(c, shell);");
    int fullEval = toggle.indexOf("PhantomProcess.evaluateFull(readMonitorValue(c), p.dc, p.eff, p.sync)");
    int finalReached = toggle.indexOf("if (settingOk && directionConfirmed(after, lift))");
    check(afterProbe > dcWrite && fullEval > afterProbe && finalReached > fullEval,
        "the shell path verifies the full verdict from a live probe (switch + DeviceConfig + real ActivityManager value)");
    check(toggle.contains("if (!lift && settingOk && PhantomProcess.reached(after, false))"),
        "ADB-only restricts are verified by the switch; ADB-only lifts return the honest need-shell result");
    check(toggle.contains("Lang.t(\"guard_err_lift_need_shell\")"),
        "an ADB-only lift reports honestly that the real value was not changed or verified");
  }

  /**
   * v0.0.6 audit: atomic cache epoch, tile direct->su fallback contract, dumpsys parser formats,
   * Android 12/13/14+ device_config commands, and the enriched diagnostic report.
   */
  private static void v006Audit() throws Exception {
    // --- dumpsys activity settings: varied formats ---
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes=32"), "plain =");
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes = 32"), "blanks around =");
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes : 32"), "blanks around :");
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes:\t32\r\n"), "tab + CRLF");
    eq(32L, PhantomProcess.parseDumpsysMax("\"max_phantom_processes\": 32"), "JSON-quoted key (v0.0.6)");
    eq(64L, PhantomProcess.parseDumpsysMax("'max_phantom_processes': 64"), "single-quoted key (v0.0.6)");
    eq(32L, PhantomProcess.parseDumpsysMax("DeviceConfig.max_phantom_processes=32"), "dotted prefix tolerated");
    eq(32L, PhantomProcess.parseDumpsysMax("max_phantom_processes=032"), "leading zeros");
    eq(2147483647L, PhantomProcess.parseDumpsysMax("max_phantom_processes=2147483648"),
        "above Integer.MAX clamped");
    eq(64L, PhantomProcess.parseDumpsysMax("max_phantom_processes=-1\nmax_phantom_processes=64"),
        "negative skipped, later value used");
    eq(64L, PhantomProcess.parseDumpsysMax("max_phantom_processes=null max_phantom_processes=64"),
        "null skipped on one line");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes"), "key alone at end -> unknown");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processes=+64"), "plus sign not accepted");
    eq(-1L, PhantomProcess.parseDumpsysMax("max_phantom_processesx=64"), "longer key never matches");
    eq(32L, PhantomProcess.parseDumpsysMax("settings: max_phantom_processes=32 (default)\n"),
        "prefixed line");

    // --- cache epoch: the compare-and-set and the write share one lock (v0.0.6 fix) ---
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(guard.contains("private static final Object CACHE_LOCK = new Object();"),
        "PhantomGuard declares CACHE_LOCK");
    String setMax = methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)");
    check(setMax.contains("synchronized (CACHE_LOCK)") && setMax.contains("CACHE_EPOCH.incrementAndGet();"),
        "setCachedReadings bumps the epoch and writes inside CACHE_LOCK");
    String setRoot = methodBody(guard, "static void setRootState(Context c, boolean ok)");
    check(setRoot.contains("synchronized (CACHE_LOCK)")
            && setRoot.indexOf("synchronized (CACHE_LOCK)") < setRoot.indexOf(".putBoolean(KEY_ROOT_OK, ok)")
            && setRoot.indexOf(".putBoolean(KEY_ROOT_OK, ok)") < setRoot.indexOf("CACHE_EPOCH.incrementAndGet();")
            && setRoot.indexOf("CACHE_EPOCH.incrementAndGet();") < setRoot.indexOf("e.remove(KEY_MAX_CACHE)"),
        "setRootState takes CACHE_LOCK for both directions and bumps the epoch before any cache removal (v0.0.8)");
    String cas = methodBody(guard, "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)");
    int lock = cas.indexOf("synchronized (CACHE_LOCK)");
    int compare = cas.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;");
    int write = cas.indexOf("setRootState(c, true);");
    int writeMax = cas.indexOf("setCachedReadings(c, dcMax, effMax, sync);");
    int ret = cas.indexOf("return true;");
    check(lock >= 0 && compare > lock && write > compare && writeMax > write && ret > writeMax,
        "setProbeStateIfEpoch checks the epoch and applies root flag + readings atomically in one lock block (v0.0.8 / v1.0.1)");
    check(!guard.contains("setCachedMaxIfEpoch") && !guard.contains("setCachedMax("),
        "the old cache-only CAS helper is gone (replaced by the root+readings probe CAS)");
    check(!guard.contains("if (CACHE_EPOCH.get() == epochAtStart)"),
        "the non-atomic check-then-write is gone");
    String readState = methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    check(readState.contains("final long epochAtStart = CACHE_EPOCH.get();")
            && readState.indexOf("final long epochAtStart = CACHE_EPOCH.get();")
                < readState.indexOf("Probe p = probe(c, shell);")
            && readState.indexOf("Probe p = probe(c, shell);")
                < readState.indexOf("setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);"),
        "readState still captures the epoch before the probe and hands it to the atomic root+readings write");

    // --- unified toggle (direct write + shell fallback) and tile contracts (v1.0.1) ---
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int hasPerm = toggle.indexOf("if (writePerm) {");
    int directPut = toggle.indexOf("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, wantStr);");
    int shellBranch = toggle.indexOf("} else if (shell != null) {");
    check(hasPerm >= 0 && directPut > hasPerm && shellBranch > directPut,
        "a toggle with WRITE_SECURE_SETTINGS writes the Global switch directly, otherwise through the shell");
    check(toggle.contains("RootRunner.Result r = shell.run(PhantomProcess.settingsPutCommand(lift));"),
        "the shell path writes the Global switch through su or Shizuku");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    int tileDirect = onClick.indexOf("PhantomGuard.toggleDirect(this, lift)");
    int tileOpen = onClick.indexOf("if (!r.ok) openApp();", tileDirect);
    int tileReturn = onClick.indexOf("return;", tileDirect);
    int tileSuThread = onClick.indexOf("new Thread(");
    String tileDirectBlock = tileDirect > 0 && tileReturn > tileDirect ? onClick.substring(tileDirect, tileReturn) : "";
    check(tileDirect > 0 && tileOpen > tileDirect && tileReturn > tileOpen
            && !tileDirectBlock.contains("new Thread(") && !tileDirectBlock.contains("PhantomGuard.toggle("),
        "the tile's direct path never blocks on a shell: a failed direct write opens the app instead");
    check(onClick.indexOf("PhantomProcess.tileTapAction(")
            < tileDirect
            && onClick.indexOf("if (action == PhantomProcess.TILE_TAP_TOGGLE) {") < tileSuThread,
        "v1.0.2: the tile picks direct write / shell worker / open-app from one pure decision, the worker running behind the gate");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(!direct.contains(".su(") && !direct.contains("Thread"), "toggleDirect stays main-thread safe");

    // --- Android 12 / 13 / 14+ device_config ---
    eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(31),
        "API 31 (Android 12) uses the legacy boolean");
    eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(32),
        "API 32 (12L) uses the legacy boolean");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(33),
        "API 33 (Android 13) uses the mode string");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(34),
        "API 34 (Android 14) uses the mode string");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(35),
        "API 35 uses the mode string");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(36),
        "API 36 uses the mode string");
    check(PhantomProcess.adbVerifyScript(34).contains("device_config get_sync_disabled_for_tests")
            && !PhantomProcess.adbVerifyScript(34).contains("is_sync_disabled_for_tests"),
        "Android 14 ADB verify block uses the 13+ mode command");
    check(PhantomProcess.adbVerifyScript(32).contains("device_config is_sync_disabled_for_tests")
            && !PhantomProcess.adbVerifyScript(32).contains("get_sync_disabled_for_tests"),
        "Android 12 ADB verify block uses only the legacy command");
    String readSync = methodBody(guard, "static int readSync(Shell shell, int sdkInt)");
    check(readSync.indexOf("if (sdkInt >= 33)") > 0
            && readSync.indexOf("PhantomProcess.parseSyncDisabled(g.stdout)") > 0
            && readSync.indexOf("syncReadLegacyCommand()") > readSync.indexOf("if (sdkInt >= 33)"),
        "readSync asks Android 13+ for the mode and falls back to the Android 12 boolean on any non-answer");
    check(guard.contains("readSync(shell, Build.VERSION.SDK_INT)"),
        "readSync is driven by the device SDK level");
    eq(PhantomProcess.SYNC_NONE, PhantomProcess.parseSyncDisabled("none"), "Android 13+ none");
    eq(PhantomProcess.SYNC_UNTIL_REBOOT, PhantomProcess.parseSyncDisabled("until_reboot"),
        "Android 13+ until_reboot");
    eq(PhantomProcess.SYNC_PERSISTENT, PhantomProcess.parseSyncDisabled("persistent"),
        "Android 13+ persistent");
    eq(PhantomProcess.SYNC_NONE, PhantomProcess.parseSyncDisabled("false"), "Android 12 false");
    eq(PhantomProcess.SYNC_LEGACY_ON, PhantomProcess.parseSyncDisabled("true"), "Android 12 true");
    check(PhantomProcess.syncReached(PhantomProcess.SYNC_PERSISTENT, true)
            && !PhantomProcess.syncReached(PhantomProcess.SYNC_UNTIL_REBOOT, true)
            && PhantomProcess.syncReached(PhantomProcess.SYNC_NONE, false),
        "sync verification rules for all versions");

    // --- diagnostic report enrichment ---
    eq("enabled", Diagnostic.athenaName(PhantomProcess.ATHENA_ENABLED), "athenaName enabled");
    eq("disabled", Diagnostic.athenaName(PhantomProcess.ATHENA_DISABLED), "athenaName disabled");
    eq("unknown", Diagnostic.athenaName(PhantomProcess.ATHENA_UNKNOWN), "athenaName unknown");
    eq("unknown", Diagnostic.athenaName(99), "athenaName bogus -> unknown");
    eq("12", Diagnostic.bootCountName(12), "bootCountName value");
    eq("unknown", Diagnostic.bootCountName(-1), "bootCountName -1 -> unknown");
    Diagnostic.Report d = new Diagnostic.Report();
    d.athena = PhantomProcess.ATHENA_DISABLED;
    d.bootCount = 7;
    d.backupSchema = 2;
    d.trackedTotal = 5;
    d.trackedBatteryExempt = 2;
    d.trackedNotifAllowed = 3;
    d.trackedNeedsAttention = 2;
    String rep = Diagnostic.build(d);
    check(rep.contains("athena fast freeze: disabled\n"), "report has the Athena status line");
    check(rep.contains("boot_count: 7\n"), "report has the boot_count line");
    check(rep.contains("backup schema: 2\n"), "report has the backup schema line");
    check(rep.contains("tracked apps: total=5 battery_exempt=2 battery_exempt_needed=3"
            + " notifications_allowed=3 needs_attention=2\n"),
        "report states how many installed tracked apps still need a battery exemption");
    Diagnostic.Report defaults = new Diagnostic.Report();
    String def = Diagnostic.build(defaults);
    check(def.contains("athena fast freeze: unknown\n") && def.contains("boot_count: unknown\n")
            && def.contains("backup schema: 2\n") && def.contains("battery_exempt_needed=0"),
        "default report prints unknown for unread Athena/boot_count and schema 2");
    check(!def.toLowerCase(java.util.Locale.ROOT).contains("com."),
        "the report never prints package names");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String dr = methodBody(main, "private Diagnostic.Report diagnosticReport()");
    check(dr.contains("r.athena = athenaStatus;")
            && dr.contains("r.bootCount = PhantomGuard.bootCount(this);")
            && dr.contains("r.backupSchema = TrackerBackup.VERSION;"),
        "MainActivity feeds the Athena status, boot counter and backup schema into the report");
  }

  /**
   * v0.0.7 audit: the negative root-probe branch now obeys the cache epoch (a delayed denied
   * reading cannot erase a toggle's fresh cache), CACHE_LOCK only ever nests into same-lock
   * helpers and never wraps su, and the tile's su worker uses the application context.
   */
  private static void v007Audit() throws Exception {
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(guard.contains("static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)"),
        "PhantomGuard declares the epoch-guarded negative root state helper (v0.0.7)");
    String casRoot = methodBody(guard,
        "static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)");
    int lock = casRoot.indexOf("synchronized (CACHE_LOCK)");
    int cmp = casRoot.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;");
    int write = casRoot.indexOf("setRootState(c, ok);");
    check(lock >= 0 && cmp > lock && write > cmp,
        "setRootStateIfEpoch compares the epoch and writes under one CACHE_LOCK block");
    String readState = methodBody(guard,
        "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    check(readState.contains("setRootStateIfEpoch(c, false, epochAtStart);")
            && !readState.contains("setRootState(c, false);"),
        "readState's denied/failed su reading no longer wipes the cache unconditionally");
    check(readState.indexOf("final long epochAtStart = CACHE_EPOCH.get();")
            < readState.indexOf("setRootStateIfEpoch(c, false, epochAtStart);"),
        "the negative branch uses the same epoch captured before the su probe");
    String probe = methodBody(guard, "static int probeAthena(Context c)");
    check(probe.contains("final long epochAtStart = CACHE_EPOCH.get();")
            && probe.contains("setRootStateIfEpoch(c, false, epochAtStart);")
            && !probe.contains("setRootState(c, false);"),
        "probeAthena's denied reading also respects the epoch");

    // CACHE_LOCK deadlock audit: the two guarded writers only nest into the same-lock helpers
    // (Java intrinsic locks are re-entrant) and never launch su or take a second monitor.
    for (String sig : new String[] {
      "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)",
      "static void setRootState(Context c, boolean ok)",
      "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)",
      "static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)"
    }) {
      String body = methodBody(guard, sig);
      check(count(body, "synchronized (") == 1
              && body.contains("synchronized (CACHE_LOCK)")
              && !body.contains("RootRunner")
              && !body.contains(".su(")
              && !body.contains("root.su("),
          "CACHE_LOCK block in " + sig + " takes no other monitor and runs no su command");
    }
    String casMax = methodBody(guard,
        "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)");
    check(count(casMax, "synchronized (") == 1
            && casMax.indexOf("synchronized (CACHE_LOCK)") < casMax.indexOf("setRootState(c, true);")
            && count(casMax, "RootRunner") == 0 && !casMax.contains(".su("),
        "setProbeStateIfEpoch only nests into the re-entrant root/cache helpers (same lock, no su)");

    // Tile: the su worker holds the application context, not the service instance.
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.contains("final Context app = getApplicationContext();")
            && onClick.contains("PhantomGuard.toggle(app, lift)")
            && !onClick.contains("PhantomGuard.toggle(this, lift)"),
        "the tile su worker uses the application context so it cannot pin the tile service");
    check(onClick.indexOf("if (!TOGGLE.begin(SENTINEL))") < onClick.indexOf("new Thread("),
        "the rapid-double-tap gate still precedes the su worker thread");
    String update = methodBody(tile, "private void updateTile()");
    check(update.indexOf("try {") > 0 && update.indexOf("try {") < update.indexOf("getQsTile()"),
        "updateTile wraps getQsTile() in the try guard so a stale post after unbind is a no-op");
    check(count(update, "catch (Throwable ignored)") >= 1,
        "updateTile still swallows tile-binder failures");
  }

  /**
   * v0.0.8 audit: cache-epoch race closed on the success path too (root flag + DeviceConfig cache
   * applied atomically only when the epoch is unchanged; every setRootState direction bumps the
   * epoch), the tile's stale probe redraws a reopened service instance, toggleDirect→su fallback
   * contract stays, Android 12/13/14+/16 device_config command selection is re-checked, and the
   * diagnostic report's facts line up with one another.
   */
  private static void v008Audit() throws Exception {
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");

    // --- setRootState: one lock for both directions, epoch bump in both directions ---
    String setRoot = methodBody(guard, "static void setRootState(Context c, boolean ok)");
    check(count(setRoot, "synchronized (") == 1
            && setRoot.indexOf("synchronized (CACHE_LOCK)") < setRoot.indexOf(".putBoolean(KEY_ROOT_OK, ok)")
            && setRoot.indexOf("CACHE_EPOCH.incrementAndGet();") < setRoot.indexOf("if (!ok)")
            && setRoot.indexOf("if (!ok)") < setRoot.indexOf("e.remove(KEY_MAX_CACHE)")
            && setRoot.indexOf("e.apply();") > setRoot.indexOf("e.remove(KEY_MAX_CACHE)"),
        "setRootState locks the whole body and bumps the epoch before branching (v0.0.8)");
    check(setRoot.contains(".putBoolean(KEY_ROOT_OK, ok)")
            && setRoot.contains(".putBoolean(KEY_ROOT_PROBED, true)")
            && setRoot.contains(".putLong(KEY_ROOT_ELAPSED, SystemClock.elapsedRealtime())")
            && setRoot.contains(".putInt(KEY_ROOT_BOOT_COUNT, bootCount(c))"),
        "both directions write the root flag, probed flag, elapsed stamp and boot counter");
    check(!setRoot.contains("RootRunner") && !setRoot.contains(".su("),
        "setRootState never launches su under CACHE_LOCK");
    check(!setRoot.contains("return;") && !setRoot.contains("\n      prefs(c)"),
        "the unlocked success-only early-return branch is gone (single locked write)");

    // --- readState: success path applies root+cache through the epoch CAS, not a bare write ---
    String readState = methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    check(!readState.contains("setRootState(c, true);") && !readState.contains("setRootStateIfEpoch(c, true"),
        "readState no longer writes the root flag outside the probe epoch guard");
    check(readState.indexOf("setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);") > 0,
        "the successful probe applies root flag + readings through the epoch CAS");
    String probeHelper = methodBody(guard, "private static Probe probe(Context c, Shell shell)");
    check(probeHelper.indexOf("parseDumpsysMax(d.stdout)") > 0
            && probeHelper.indexOf("readSync(shell, Build.VERSION.SDK_INT)") > 0
            && readState.indexOf("Probe p = probe(c, shell);") > 0,
        "the probe helper parses device_config + dumpsys and reads the sync mode before readState stores them");
    check(readState.contains("setRootStateIfEpoch(c, false, epochAtStart);"),
        "the denied/launch-failed branch still uses the negative epoch guard");

    // --- setProbeStateIfEpoch: ordering of the steps under one lock ---
    String probeCas = methodBody(guard, "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)");
    int l1 = probeCas.indexOf("synchronized (CACHE_LOCK)");
    int c1 = probeCas.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;");
    int w1 = probeCas.indexOf("setRootState(c, true);");
    int w2 = probeCas.indexOf("setCachedReadings(c, dcMax, effMax, sync);");
    int r1 = probeCas.indexOf("return true;");
    check(l1 >= 0 && l1 < c1 && c1 < w1 && w1 < w2 && r1 > w2,
        "epoch check -> root flag -> readings cache -> true, all inside the lock block");
    check(count(probeCas, "synchronized (") == 1 && count(probeCas, "CACHE_EPOCH.get()") == 1,
        "one lock and one epoch read in the probe CAS");

    // --- toggle / sync paths bump the epoch when they write the root state ---
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int putOk = toggle.indexOf("setRootState(c, true);");
    int probeAfter = toggle.indexOf("Probe p = probe(c, shell);");
    check(putOk > 0 && probeAfter > putOk,
        "the shell toggle marks root ok (epoch bump) before probing the live result");
    check(!toggle.contains("setRootStateIfEpoch"),
        "toggle writes root state unconditionally (the bump protects stale probes)");
    String syncToggle = methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)");
    check(syncToggle.contains("setRootState(c, true);"),
        "a verified sync change also records root ok (and bumps the epoch)");

    // --- unified toggle and tile contracts re-checked (v1.0.1) ---
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(!direct.contains(".su(") && !direct.contains("RootRunner") && !direct.contains("new Thread(")
            && !direct.contains("ShizukuBridge.run"),
        "toggleDirect remains a main-thread binder write with no shell fallback of its own");
    check(toggle.contains("if (writePerm) {")
            && toggle.indexOf("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, wantStr);") > 0
            && toggle.indexOf("} else if (shell != null) {") > 0,
        "PhantomGuard.toggle writes the switch directly with the permission, otherwise through the su/Shizuku shell");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.indexOf("PhantomProcess.tileTapAction(") < onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")
            && onClick.indexOf("if (!r.ok) openApp();", onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")) > onClick.indexOf("PhantomGuard.toggleDirect(this, lift)"),
        "tile direct path never waits on a shell and opens the app when the direct write did not land");
    check(onClick.contains("if (action == PhantomProcess.TILE_TAP_TOGGLE) {")
            && onClick.contains("PhantomGuard.toggle(app, lift)"),
        "tile shell path runs through the pure tap decision (shell usable: su/Shizuku), on the worker with the application context");

    // --- stale tile probe redraws a reopened service instance ---
    String refreshTile = methodBody(tile, "private void refreshFromSuIfStale()");
    int listeningUpdate = refreshTile.indexOf("if (listening) updateTile();");
    int elseRefresh = refreshTile.indexOf("else PhantomGuard.refreshTile(app);");
    check(listeningUpdate > 0 && elseRefresh > listeningUpdate,
        "a probe finishing on an unbound instance asks the system to redraw the listening tile (v0.0.8)");
    check(refreshTile.indexOf("final Context app = getApplicationContext();") < refreshTile.indexOf("PhantomGuard.readState(app, true)")
            && !refreshTile.contains("PhantomGuard.readState(this"),
        "the stale-cache probe still runs with the application context");
    check(!refreshTile.contains("toggle(") && !refreshTile.contains("putInt("),
        "the tile probe stays read-only");

    // --- Android 12 / 13 / 14+ / 16 device_config selection ---
    eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(28), "API 28 legacy sync read");
    eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(32), "API 32 legacy sync read");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(33), "API 33 mode sync read");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(34), "API 34 mode sync read");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(35), "API 35 mode sync read");
    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(36), "API 36 mode sync read");
    String readSync = methodBody(guard, "static int readSync(Shell shell, int sdkInt)");
    check(readSync.indexOf("if (sdkInt >= 33)") > 0
            && readSync.indexOf("syncReadCommand()") < readSync.indexOf("syncReadLegacyCommand()"),
        "13+ asks get_sync_disabled_for_tests first and only then the legacy boolean");
    check(readSync.indexOf("syncReadLegacyCommand()") > readSync.indexOf("if (sdkInt >= 33)"),
        "the legacy boolean is the fallback path, never the first query on Android 13+");
    check(guard.contains("readSync(shell, Build.VERSION.SDK_INT)"),
        "readSync gets the device SDK level (ColorOS 17 / Android 16 -> mode read)");
    check(PhantomProcess.deviceConfigCommand(true).equals("device_config put activity_manager max_phantom_processes 2147483647")
            && PhantomProcess.deviceConfigCommand(false).equals("device_config delete activity_manager max_phantom_processes"),
        "device_config write commands stay put/delete as designed");
    check(PhantomProcess.deviceConfigReadCommand().equals("device_config get activity_manager max_phantom_processes"),
        "device_config read command stays get");

    // --- Diagnostic report consistency (SDK/manufacturer lines + the four audit facts) ---
    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = "v0.0.8";
    r.device = "OPPO OPD2515";
    r.android = "Android 16 (SDK 36)";
    r.monitor = 1;
    r.maxPhantom = PhantomProcess.UNLIMITED_MAX;
    r.verdict = PhantomProcess.VERDICT_LIFTED;
    r.source = PhantomProcess.SOURCE_DEVICE_CONFIG;
    r.sync = PhantomProcess.SYNC_UNTIL_REBOOT;
    r.athena = PhantomProcess.ATHENA_DISABLED;
    r.bootCount = 42;
    String report = Diagnostic.build(r);
    check(report.contains("device: OPPO OPD2515\n") && report.contains("android: Android 16 (SDK 36)\n"),
        "report carries manufacturer+model and Android version+SDK");
    check(report.contains("settings_enable_monitor_phantom_procs: 1 (on)\n")
            && report.contains("device_config max_phantom_processes: 2147483647\n")
            && report.contains("device_config sync_disabled_for_tests: until_reboot\n")
            && report.contains("athena fast freeze: disabled\n")
            && report.contains("boot_count: 42\n"),
        "report prints monitor/max/sync/athena/boot_count once each with the supplied values");
    check(count(report, "\nathena fast freeze: ") == 1 && count(report, "\nboot_count: ") == 1
            && count(report, "\ndevice_config sync_disabled_for_tests: ") == 1,
        "no duplicated report lines");
    PhantomProcess.State st = PhantomProcess.evaluate(r.monitor, r.maxPhantom, r.sync);
    check(st.verdict == r.verdict && st.source == r.source && st.sync == PhantomProcess.SYNC_UNTIL_REBOOT,
        "evaluate() reproduces the same verdict/source the report names for the same three inputs");
    check(PhantomProcess.syncAtRisk(st), "partial DeviceConfig lift + until_reboot is flagged as at risk");
    check(PhantomProcess.partialLiftOnly(st), "monitor=1 + unlimited DeviceConfig is the partial-lift state");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String dr = methodBody(main, "private Diagnostic.Report diagnosticReport()");
    check(dr.contains("String maker = Build.MANUFACTURER == null ? \"\" : Build.MANUFACTURER.trim();")
            && dr.contains("String model = Build.MODEL == null ? \"\" : Build.MODEL.trim();")
            && dr.contains("r.device = (maker + \" \" + model).trim();")
            && dr.contains("r.android = \"Android \" + Build.VERSION.RELEASE + \" (SDK \" + Build.VERSION.SDK_INT + \")\";"),
        "MainActivity feeds manufacturer+model and Android version+SDK into the report");
    check(dr.contains("r.monitor = st.monitor;") && dr.contains("r.maxPhantom = st.maxPhantom;")
            && dr.contains("r.sync = st.sync;") && dr.contains("r.verdict = st.verdict;")
            && dr.contains("r.source = st.source;") && dr.contains("r.athena = athenaStatus;")
            && dr.contains("r.bootCount = PhantomGuard.bootCount(this);"),
        "report fields come from the probed state, the Athena probe and the boot counter");
  }

  /**
   * v0.0.9 audit: the Athena write prohibition (read-only probe + manual copy commands only),
   * Android 12–16 device_config command selection, the verdict/sync-risk table, tile lifecycle
   * contracts and MainActivity's toggleDirect→su fallback / deferred recreate / onDestroy order.
   */
  private static void v009Audit() throws Exception {
    // --- 1. Athena (com.oplus.athena) is never written by PadGuard (read-only probe only) ---
    eq("pm list packages -d com.oplus.athena", PhantomProcess.athenaDisabledCommand(),
        "Athena probe command #1 is a read-only list (disabled packages)");
    eq("pm list packages -e com.oplus.athena", PhantomProcess.athenaEnabledCommand(),
        "Athena probe command #2 is a read-only list (enabled packages)");
    for (String cmd : new String[] {PhantomProcess.athenaDisabledCommand(), PhantomProcess.athenaEnabledCommand()}) {
      for (String banned : new String[] {"disable-user", "pm disable", "pm enable", "pm uninstall", "pm clear",
          "pm suspend", "force-stop", "device_config put", "settings put"}) {
        check(!cmd.contains(banned), "Athena probe command has no write token '" + banned + "': " + cmd);
      }
    }
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String process = read("src/dev/warage/padguard/PhantomProcess.java");
    String probe = methodBody(guard, "static int probeAthena(Context c)");
    check(probe.contains("PhantomProcess.athenaDisabledCommand()")
            && probe.contains("PhantomProcess.athenaEnabledCommand()")
            && !probe.contains("pm disable") && !probe.contains("pm enable")
            && !probe.contains("disable-user") && !probe.contains("pm uninstall"),
        "probeAthena only runs the two read-only list commands");
    check(!guard.contains("pm disable") && !guard.contains("pm enable") && !guard.contains("disable-user")
            && !guard.contains("pm uninstall") && !guard.contains("pm clear"),
        "PhantomGuard contains no Athena write command anywhere");
    check(!tile.contains("athena") && !tile.contains("ATHENA"),
        "the Quick Settings tile never touches Athena");
    check(!process.contains("disable-user") && !process.contains("\"pm disable") && !process.contains("\"pm enable"),
        "PhantomProcess builds no Athena write command");
    int athenaDisableUses = count(main, "ATHENA_DISABLE_CMD");
    check(athenaDisableUses == 3 && main.contains("static final String ATHENA_DISABLE_CMD = \"adb shell pm disable-user --user 0 com.oplus.athena\";")
            && main.contains("static final String ATHENA_ENABLE_CMD = \"adb shell pm enable com.oplus.athena\";"),
        "the Athena disable/enable commands exist only as the manual clipboard strings (declaration + 2 copy/output uses)");
    check(!main.contains("PhantomGuard.toggleAthena") && !main.contains("setAthena") && !main.contains("disableAthena"),
        "MainActivity has no code path that applies an Athena change");
    check(!main.contains("Runtime.getRuntime") && !main.contains(".exec(") && main.contains("copyText(") ,
        "MainActivity never executes a shell command itself (Athena commands are copy-only)");
    check(main.contains("PhantomGuard.probeAthena(MainActivity.this)")
            && main.contains("PhantomProcess.athenaLabelKey(athenaStatus)")
            && main.contains("Lang.f(\"tip_athena_output\", ATHENA_DISABLE_CMD, ATHENA_ENABLE_CMD)"),
        "MainActivity shows the probed read-only Athena pill and copies the manual commands");

    // --- 2. Android 12/13/14+/16 command selection ---
    for (int sdk : new int[] {28, 29, 30, 31, 32}) {
      eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(sdk),
          "SDK " + sdk + " uses the Android 12 boolean sync read");
      eq("adb shell device_config is_sync_disabled_for_tests", PhantomProcess.adbSyncReadCommand(sdk),
          "SDK " + sdk + " adb sync read");
    }
    for (int sdk : new int[] {33, 34, 35, 36, 37}) {
      eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommandForSdk(sdk),
          "SDK " + sdk + " uses the mode sync read");
    }
    String verify32 = PhantomProcess.adbVerifyScript(32);
    String verify33 = PhantomProcess.adbVerifyScript(33);
    check(verify32.contains("device_config is_sync_disabled_for_tests")
            && !verify32.contains("get_sync_disabled_for_tests"),
        "adbVerifyScript on Android 12 asks the boolean sync read only");
    check(verify33.contains("device_config get_sync_disabled_for_tests")
            && !verify33.contains("is_sync_disabled_for_tests\n"),
        "adbVerifyScript on Android 13+ asks the mode sync read");
    for (String script : new String[] {verify32, verify33}) {
      check(script.contains("adb shell settings get global " + PhantomProcess.KEY_MONITOR)
              && script.contains("adb shell device_config get activity_manager max_phantom_processes")
              && script.contains("dumpsys activity settings | grep max_phantom_processes")
              && script.split("\n", -1).length == 4,
          "verify script has the four read-only lines (settings, device_config, sync, dumpsys)");
    }
    check(PhantomProcess.adbDeviceConfigCommand(true).equals("adb shell device_config put activity_manager max_phantom_processes 2147483647")
            && PhantomProcess.adbDeviceConfigCommand(false).equals("adb shell device_config delete activity_manager max_phantom_processes"),
        "device_config lift = put Integer.MAX_VALUE, restrict = delete");
    check(PhantomProcess.adbToggleCommand(true).equals("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false")
            && PhantomProcess.adbToggleCommand(false).equals("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true"),
        "v1.0.4 global setting lift = false, restrict = true (Boolean.parseBoolean strings)");
    check(PhantomProcess.adbGrantCommand().equals("adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS"),
        "ADB grant command is the one-time --user 0 WRITE_SECURE_SETTINGS grant (v1.0.1)");
    // The sync write is only ever reached from the confirmed sync action, never a toggle.
    String suCmdsLift = String.join(";", PhantomProcess.suCommands(true));
    String suCmdsRestrict = String.join(";", PhantomProcess.suCommands(false));
    check(!suCmdsLift.contains("sync_disabled") && !suCmdsRestrict.contains("sync_disabled"),
        "suCommands (the toggle) never writes device_config sync_disabled_for_tests");
    check(PhantomProcess.suCommands(true).length == 2 && PhantomProcess.suCommands(false).length == 2,
        "toggle su commands are settings put + device_config put/delete only");

    // --- 3. verdict / sync-risk / partial-lift table ---
    PhantomProcess.State s0 = PhantomProcess.evaluate(0, -1);
    check(s0.verdict == PhantomProcess.VERDICT_LIFTED && s0.source == PhantomProcess.SOURCE_SETTINGS
            && !PhantomProcess.partialLiftOnly(s0) && !PhantomProcess.syncAtRisk(s0),
        "setting 0 + max unset -> lifted by Settings only, no DeviceConfig risk");
    PhantomProcess.State s1 = PhantomProcess.evaluate(0, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_NONE);
    check(s1.verdict == PhantomProcess.VERDICT_LIFTED && s1.source == PhantomProcess.SOURCE_BOTH
            && !PhantomProcess.partialLiftOnly(s1) && PhantomProcess.syncAtRisk(s1),
        "setting 0 + unlimited DeviceConfig -> lifted by both, DeviceConfig sync at risk");
    PhantomProcess.State s2 = PhantomProcess.evaluate(1, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_PERSISTENT);
    check(s2.verdict == PhantomProcess.VERDICT_LIFTED && s2.source == PhantomProcess.SOURCE_DEVICE_CONFIG
            && PhantomProcess.partialLiftOnly(s2) && !PhantomProcess.syncAtRisk(s2)
            && PhantomProcess.syncBlocksReset(s2.sync),
        "setting 1 + unlimited DeviceConfig + persistent sync -> partial lift, persistent sync blocks reset");
    PhantomProcess.State s3 = PhantomProcess.evaluate(1, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_UNTIL_REBOOT);
    check(s3.verdict == PhantomProcess.VERDICT_LIFTED && PhantomProcess.partialLiftOnly(s3) && PhantomProcess.syncAtRisk(s3),
        "until_reboot sync does not block a reset after reboot (at risk)");
    PhantomProcess.State s4 = PhantomProcess.evaluate(1, PhantomProcess.DEFAULT_MAX);
    check(s4.verdict == PhantomProcess.VERDICT_RESTRICTED && s4.source == PhantomProcess.SOURCE_SETTINGS,
        "setting 1 + default 32 -> restricted by Settings");
    PhantomProcess.State s5 = PhantomProcess.evaluate(PhantomProcess.MONITOR_UNSET, 64, PhantomProcess.SYNC_NONE);
    check(s5.verdict == PhantomProcess.VERDICT_LIFTED && s5.source == PhantomProcess.SOURCE_DEVICE_CONFIG
            && !PhantomProcess.partialLiftOnly(s5) && PhantomProcess.syncAtRisk(s5),
        "setting null + max 64 (China ROM) -> lifted by DeviceConfig, at risk while sync is on");
    PhantomProcess.State s6 = PhantomProcess.evaluate(PhantomProcess.MONITOR_UNSET, PhantomProcess.DEFAULT_MAX);
    check(s6.verdict == PhantomProcess.VERDICT_RESTRICTED && s6.source == PhantomProcess.SOURCE_DEVICE_CONFIG,
        "setting null + max 32 -> restricted by DeviceConfig");
    PhantomProcess.State s7 = PhantomProcess.evaluate(PhantomProcess.MONITOR_UNSET, -1);
    check(s7.verdict == PhantomProcess.VERDICT_UNKNOWN && s7.source == PhantomProcess.SOURCE_NONE && !s7.lifted()
            && !s7.deviceConfigKnown(),
        "both unreadable -> honest unknown, never a guess");
    PhantomProcess.State s8 = PhantomProcess.evaluate(0, PhantomProcess.DEFAULT_MAX);
    check(s8.verdict == PhantomProcess.VERDICT_LIFTED && s8.source == PhantomProcess.SOURCE_SETTINGS,
        "setting 0 wins even when DeviceConfig still reports 32");
    check(PhantomProcess.evaluate(1, PhantomProcess.UNLIMITED_THRESHOLD).verdict == PhantomProcess.VERDICT_LIFTED
            && PhantomProcess.evaluate(1, PhantomProcess.UNLIMITED_THRESHOLD - 1).verdict == PhantomProcess.VERDICT_RESTRICTED,
        "the unlimited threshold boundary is exact (100000 lifted, 99999 restricted)");
    check(PhantomProcess.syncActive(PhantomProcess.SYNC_UNTIL_REBOOT) && PhantomProcess.syncActive(PhantomProcess.SYNC_LEGACY_ON)
            && PhantomProcess.syncActive(PhantomProcess.SYNC_PERSISTENT) && !PhantomProcess.syncActive(PhantomProcess.SYNC_NONE)
            && !PhantomProcess.syncActive(PhantomProcess.SYNC_UNKNOWN),
        "syncActive only for the three disabled modes");
    check(PhantomProcess.syncReached(PhantomProcess.SYNC_PERSISTENT, true)
            && PhantomProcess.syncReached(PhantomProcess.SYNC_LEGACY_ON, true)
            && !PhantomProcess.syncReached(PhantomProcess.SYNC_NONE, true)
            && PhantomProcess.syncReached(PhantomProcess.SYNC_NONE, false)
            && !PhantomProcess.syncReached(PhantomProcess.SYNC_UNTIL_REBOOT, false),
        "syncReached verifies the requested direction");
    check(PhantomProcess.parseSyncDisabled("persistent") == PhantomProcess.SYNC_PERSISTENT
            && PhantomProcess.parseSyncDisabled("until_reboot") == PhantomProcess.SYNC_UNTIL_REBOOT
            && PhantomProcess.parseSyncDisabled("none") == PhantomProcess.SYNC_NONE
            && PhantomProcess.parseSyncDisabled("true") == PhantomProcess.SYNC_LEGACY_ON
            && PhantomProcess.parseSyncDisabled("false") == PhantomProcess.SYNC_NONE
            && PhantomProcess.parseSyncDisabled("bogus") == PhantomProcess.SYNC_UNKNOWN
            && PhantomProcess.parseSyncDisabled(null) == PhantomProcess.SYNC_UNKNOWN,
        "parseSyncDisabled covers Android 13+ modes and the Android 12 boolean");
    eq("64", String.valueOf(PhantomProcess.parseDumpsysMax("foo=1\n  max_phantom_processes = 64\nmax_phantom_processes=128")),
        "dumpsys first numeric max_phantom_processes value wins");
    eq("64", String.valueOf(PhantomProcess.parseDumpsysMax("\"max_phantom_processes\": 64")),
        "quoted key with colon");
    eq("-1", String.valueOf(PhantomProcess.parseDumpsysMax("other_max_phantom_processes=64\nfoo_max_phantom_processes:64")),
        "a longer identifier ending in the key is never matched");
    eq("64", String.valueOf(PhantomProcess.parseDumpsysMax("ActivityManagerService.max_phantom_processes: 64")),
        "a dotted path ending in the key (whole final token) is accepted");
    eq("32", String.valueOf(PhantomProcess.parseDumpsysMax("max_phantom_processes=null\nmax_phantom_processes=32")),
        "null value then real value");
    eq(String.valueOf(PhantomProcess.UNLIMITED_MAX),
        String.valueOf(PhantomProcess.parseDumpsysMax("max_phantom_processes=9999999999")),
        "an oversized dumpsys value is clamped to Integer.MAX_VALUE");

    // --- 4. CACHE_LOCK / epoch invariants re-checked (single lock, no su inside) ---
    String setRoot = methodBody(guard, "static void setRootState(Context c, boolean ok)");
    String setMax = methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)");
    String casMax = methodBody(guard, "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)");
    String casRoot = methodBody(guard, "static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)");
    for (String body : new String[] {setRoot, setMax, casMax, casRoot}) {
      check(count(body, "synchronized (CACHE_LOCK)") == 1 && count(body, "synchronized (") == 1,
          "cache helper locks CACHE_LOCK exactly once (no nested second monitor)");
      check(!body.contains("RootRunner") && !body.contains(".su(") && !body.contains("root.su"),
          "cache helper runs no su command while holding CACHE_LOCK");
    }
    check(casMax.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") > 0
            && casMax.indexOf("setRootState(c, true);") > casMax.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;")
            && casMax.indexOf("setCachedReadings(c, dcMax, effMax, sync);") > casMax.indexOf("setRootState(c, true);"),
        "setProbeStateIfEpoch checks the epoch then writes root + readings atomically");
    check(casRoot.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") > 0
            && casRoot.indexOf("setRootState(c, ok);") > casRoot.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;"),
        "setRootStateIfEpoch checks the epoch then writes the root flag");
    String rs = methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    check(rs.indexOf("final long epochAtStart = CACHE_EPOCH.get();") > 0
            && rs.indexOf("final long epochAtStart = CACHE_EPOCH.get();") < rs.indexOf("Probe p = probe(c, shell);")
            && rs.indexOf("setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);") > 0
            && rs.contains("setRootStateIfEpoch(c, false, epochAtStart);"),
        "readState captures the epoch before the probe and applies both branches through the epoch guard");
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    check(toggle.indexOf("if (shell != null) {") > 0
            && toggle.indexOf("RootRunner.Result r2 = shell.run(dcCmd);") < toggle.indexOf("Probe p = probe(c, shell);")
            && toggle.indexOf("setRootState(c, true);") > 0
            && toggle.indexOf("setRootState(c, true);") < toggle.indexOf("Probe p = probe(c, shell);"),
        "toggle writes the shell changes, marks root ok, then probes and stores the live readings");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(direct.contains("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want)")
            && direct.indexOf("String after = readMonitorString(c);")
                > direct.indexOf("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want)")
            && direct.contains("if (put && want.equalsIgnoreCase(after))")
            && !direct.contains(".su(") && !direct.contains("RootRunner"),
        "v1.0.4: toggleDirect only does the binder write with the false/true string, reads the stored string back and never blocks on a shell");

    // --- 5. PhantomTileService lifecycle contracts ---
    String added = methodBody(tile, "public void onTileAdded()");
    check(added.contains("updateTile();") && added.contains("PhantomGuard.refreshTile(this);"),
        "onTileAdded draws the tile immediately and asks for a listening refresh");
    String start = methodBody(tile, "public void onStartListening()");
    check(start.indexOf("listening = true;") > 0
            && start.indexOf("updateTile();") > start.indexOf("listening = true;")
            && start.indexOf("refreshFromSuIfStale();") > start.indexOf("updateTile();"),
        "onStartListening marks listening, draws the quick state, then refreshes stale su data");
    String stop = methodBody(tile, "public void onStopListening()");
    check(stop.contains("listening = false;"), "onStopListening clears the listening flag");
    String stale = methodBody(tile, "private void refreshFromSuIfStale()");
    check(stale.indexOf("if (!PhantomGuard.shellUsable(this)) return;") > 0
            && stale.indexOf("if (PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)) return;") > 0
            && stale.indexOf("if (!PROBE.begin(PROBE_SENTINEL)) return;") > 0
            && stale.indexOf("PhantomGuard.readState(app, true)") > 0
            && stale.indexOf("PROBE.take();") > stale.indexOf("PhantomGuard.readState(app, true)")
            && stale.indexOf("if (listening) updateTile();") > 0
            && stale.indexOf("else PhantomGuard.refreshTile(app);") > stale.indexOf("if (listening) updateTile();"),
        "the stale-cache su probe is single-flight, rate-limited, read-only and redraws either instance");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.indexOf("PhantomGuard.readQuickState(this)") > 0
            && onClick.indexOf("PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor)") > 0
            && onClick.indexOf("PhantomProcess.tileTapAction(") > 0
            && onClick.indexOf("PhantomGuard.toggleDirect(this, lift)") > 0
            && onClick.indexOf("PhantomProcess.tileTapAction(")
                < onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")
            && onClick.indexOf("if (!TOGGLE.begin(SENTINEL))") > 0
            && onClick.contains("PhantomGuard.toggle(app, lift)"),
        "v1.0.2 tile tap: quick verdict -> pure tap decision -> shell worker behind the single-flight gate / verified direct write / app guide");
    String updateTile = methodBody(tile, "private void updateTile()");
    check(updateTile.indexOf("getQsTile()") > updateTile.indexOf("try {")
            && updateTile.contains("if (tile == null) return;")
            && updateTile.contains("if (Build.VERSION.SDK_INT >= 29)")
            && updateTile.contains("PhantomProcess.tileSubtitleKey(st.verdict, capable, shellUsable, st.monitor)")
            && updateTile.contains("PhantomProcess.tileState(st.verdict, capable, shellUsable, st.monitor)")
            && updateTile.contains("tile.updateTile();"),
        "v1.0.3 updateTile guards a null/unbound tile, sets the subtitle on API 29+ and maps verdict + shell + monitor");
    String openApp = methodBody(tile, "private void openApp()");
    check(openApp.contains("i.putExtra(MainActivity.EXTRA_TAB, Tabs.GUARD)")
            && openApp.contains("i.putExtra(MainActivity.EXTRA_SHOW_PERMISSION_DIALOG, true)")
            && openApp.contains("Build.VERSION.SDK_INT >= 34")
            && openApp.contains("PendingIntent.FLAG_IMMUTABLE"),
        "tile opens the Guard tab with the permission-dialog extra (immutable PendingIntent on API 34+)");

    // --- 6. MainActivity contracts re-checked ---
    String finishToggle = methodBody(main, "private void finishToggle(");
    check(finishToggle.indexOf("PhantomGuard.refreshTile(this);") > 0
            && finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;") > finishToggle.indexOf("PhantomGuard.refreshTile(this);")
            && finishToggle.indexOf("render();") > finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;"),
        "finishToggle refreshes the tile, runs a deferred auto-theme recreate and renders");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    check(finishSync.contains("PhantomGuard.refreshTile(this);") && finishSync.contains("if (applyDeferredThemeRecreate()) return;"),
        "finishSyncToggle refreshes the tile and honours the deferred recreate too");
    String runToggle = methodBody(main, "private void runToggle(");
    check(runToggle.contains("PhantomGuard.toggle(MainActivity.this, lift)")
            && runToggle.contains("postUi(() -> finishToggle(failed, null, lift, -1L));")
            && runToggle.contains("PhantomGuard.readState(MainActivity.this, true)"),
        "runToggle runs toggle + re-read on the worker and posts every outcome through postUi");
    String onDestroy = methodBody(main, "protected void onDestroy()");
    check(onDestroy.indexOf("main.removeCallbacksAndMessages(null);") > 0
            && onDestroy.indexOf("main.removeCallbacksAndMessages(null);") < onDestroy.indexOf("activeDialog.dismiss();")
            && onDestroy.indexOf("activeDialog.dismiss();") < onDestroy.indexOf("worker.shutdown();")
            && onDestroy.contains("activeDialog = null;"),
        "onDestroy drops callbacks, dismisses the dialog and shuts the worker down in that order");
    check(count(main, "if (!presentDialog(dialog)) return;") == 25
            && count(main, "AlertDialog dialog = buildDialog(box, buttons);") == 25
            && count(main, "new AlertDialog.Builder(this).setView(frame).create()") == 1,
        "the sixteen custom dialogs (v0.2.8 adds the score-history clear confirm) all build through buildDialog and go through presentDialog (single window, no duplicates)");
    check(main.contains("out.putString(\"notifyListQuery\", notifyListQuery);")
            && main.contains("out.putBoolean(\"notifySortByName\", notifySortByName);")
            && main.contains("out.putString(\"backupInput\", backupInput);")
            && main.contains("out.putBoolean(\"whitelistRestore\", whitelistRestore);")
            && main.contains("out.putBoolean(\"notifyOnlyAttention\", notifyOnlyAttention);")
            && main.contains("out.putString(\"notifyQuery\", notifyQuery);"),
        "every notify-tab input (search, sort, filter, backup text, whitelist toggle) survives a recreate");
    check(main.contains("private boolean working() {\n    return guardBusy || syncBusy || updateDownloading;"),
        "working() still covers toggle, sync change and update download for the deferred recreate");
    String refreshAthena = methodBody(main, "private void refreshAthena(boolean force)");
    check(refreshAthena.indexOf("if (!PhantomGuard.shellUsable(this)) {") > 0
            && refreshAthena.indexOf("athenaStatus = PhantomProcess.ATHENA_UNKNOWN;") > 0
            && refreshAthena.contains("if (athenaLoading) return;"),
        "refreshAthena only probes with a usable shell (su or Shizuku) and otherwise shows honest unknown");
  }

  /**
   * v0.1.0 audit: Athena write-ban re-check after the new info card, CACHE_LOCK atomicity and epoch
   * capture order, SDK 28–37 command selection, BatteryWhitelist validation, the tile's main-thread
   * rules and the MainActivity dialog palette / onDestroy leak contracts.
   */
  private static void v010Audit() throws Exception {
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String process = read("src/dev/warage/padguard/PhantomProcess.java");
    String views = read("src/dev/warage/padguard/Views.java");
    String whitelist = read("src/dev/warage/padguard/BatteryWhitelist.java");

    // --- 1. com.oplus.athena is still read-only everywhere (new info card only displays it) ---
    eq("pm list packages -d com.oplus.athena", PhantomProcess.athenaDisabledCommand(),
        "Athena probe #1 is the read-only disabled-list command");
    eq("pm list packages -e com.oplus.athena", PhantomProcess.athenaEnabledCommand(),
        "Athena probe #2 is the read-only enabled-list command");
    String probe = methodBody(guard, "static int probeAthena(Context c)");
    check(!probe.contains("disable-user") && !probe.contains("pm disable")
            && !probe.contains("\"pm enable") && !probe.contains("pm uninstall") && !probe.contains("pm clear"),
        "probeAthena contains no package-state write command");
    check(probe.indexOf("shell.run(PhantomProcess.athenaDisabledCommand()") > 0
            && probe.indexOf("shell.run(PhantomProcess.athenaEnabledCommand()") > 0,
        "probeAthena runs exactly the two list commands through the privileged shell (su or Shizuku)");
    int athenaDisableUses = count(main, "ATHENA_DISABLE_CMD");
    check(athenaDisableUses == 3,
        "the Athena disable command stays a manual clipboard constant (declaration + 2 copy/output uses, got " + athenaDisableUses + ")");
    check(main.contains("static final String ATHENA_DISABLE_CMD = \"adb shell pm disable-user --user 0 com.oplus.athena\";")
            && main.contains("static final String ATHENA_ENABLE_CMD = \"adb shell pm enable com.oplus.athena\";"),
        "the two copy-only Athena commands are unchanged");
    String info = methodBody(main, "private void buildAppInfoCard(LinearLayout page)");
    check(info.contains("PhantomProcess.ATHENA_ENABLED") && info.contains("PhantomProcess.ATHENA_DISABLED")
            && !info.contains("ATHENA_DISABLE_CMD") && !info.contains("ATHENA_ENABLE_CMD")
            && !info.contains("copyText("),
        "the info card shows the read-only Athena status pill only (no command or copy path)");
    check(!tile.contains("athena") && !tile.contains("ATHENA"), "the tile never touches Athena");

    // --- 2. CACHE_LOCK atomicity + epoch capture order ---
    eq(5, count(guard, "synchronized (CACHE_LOCK)"),
        "all five cache helpers hold CACHE_LOCK (setRootState, setCachedReadings, setProbeStateIfEpoch, setCachedReadingsIfEpoch, setRootStateIfEpoch)");
    for (String sig : new String[] {"static void setRootState(Context c, boolean ok)",
        "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)",
        "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)",
        "static boolean setCachedReadingsIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)",
        "static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)"}) {
      String body = methodBody(guard, sig);
      int lock = body.indexOf("synchronized (CACHE_LOCK)");
      check(lock >= 0 && body.indexOf("{", lock) > lock,
          "cache helper holds CACHE_LOCK: " + sig);
      check(!body.contains("new RootRunner") && !body.contains(".su("),
          "cache helper runs no su inside the lock: " + sig);
    }
    String setRoot = methodBody(guard, "static void setRootState(Context c, boolean ok)");
    check(setRoot.indexOf("synchronized (CACHE_LOCK)") < setRoot.indexOf("CACHE_EPOCH.incrementAndGet();")
            && setRoot.indexOf("CACHE_EPOCH.incrementAndGet();") < setRoot.indexOf("e.apply();")
            && setRoot.indexOf(".remove(KEY_MAX_CACHE)") < setRoot.indexOf("e.apply();"),
        "setRootState bumps the epoch and drops the max cache under the same lock before apply()");
    String setMax = methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)");
    check(setMax.indexOf("synchronized (CACHE_LOCK)") < setMax.indexOf("CACHE_EPOCH.incrementAndGet();")
            && setMax.indexOf("CACHE_EPOCH.incrementAndGet();") < setMax.indexOf("e.apply();"),
        "setCachedReadings bumps the epoch and writes the values under the same lock");
    String probeIf = methodBody(guard, "static boolean setProbeStateIfEpoch(\n      Context c, long dcMax, long effMax, int sync, long expectedEpoch)");
    check(probeIf.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") > 0
            && probeIf.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") < probeIf.indexOf("setRootState(c, true);")
            && probeIf.indexOf("setRootState(c, true);") < probeIf.indexOf("setCachedReadings(c, dcMax, effMax, sync);"),
        "setProbeStateIfEpoch checks the epoch once, then applies root flag and readings together");
    String rootIf = methodBody(guard, "static boolean setRootStateIfEpoch(Context c, boolean ok, long expectedEpoch)");
    check(rootIf.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") > 0
            && rootIf.indexOf("if (CACHE_EPOCH.get() != expectedEpoch) return false;") < rootIf.indexOf("setRootState(c, ok);"),
        "setRootStateIfEpoch checks the epoch before applying a negative root reading");
    String readState = methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)");
    check(readState.indexOf("final long epochAtStart = CACHE_EPOCH.get();") > 0
            && readState.indexOf("final long epochAtStart = CACHE_EPOCH.get();") < readState.indexOf("Probe p = probe(c, shell);")
            && readState.indexOf("setProbeStateIfEpoch(c, dc, eff, sync, epochAtStart);") > readState.indexOf("Probe p = probe(c, shell);")
            && readState.indexOf("setRootStateIfEpoch(c, false, epochAtStart);") > readState.indexOf("Probe p = probe(c, shell);"),
        "readState captures the epoch before the probe and applies both outcomes with the epoch guard");
    check(probe.indexOf("final long epochAtStart = CACHE_EPOCH.get();") > 0
            && probe.indexOf("final long epochAtStart = CACHE_EPOCH.get();") < probe.indexOf("Shell shell = chooseShell(c);")
            && probe.indexOf("setRootStateIfEpoch(c, false, epochAtStart);") > probe.indexOf("shell.run(PhantomProcess.athenaDisabledCommand())"),
        "probeAthena captures the epoch before the shell probe for its negative branch");
    check(guard.contains("private static final AtomicLong CACHE_EPOCH = new AtomicLong();")
            && guard.contains("private static final Object CACHE_LOCK = new Object();"),
        "CACHE_EPOCH is atomic and CACHE_LOCK is the single monitor");

    // --- 3. SDK 28–37 command selection ---
    for (int sdk = 28; sdk <= 37; sdk++) {
      boolean modern = sdk >= 33;
      eq(modern ? "device_config get_sync_disabled_for_tests" : "device_config is_sync_disabled_for_tests",
          PhantomProcess.syncReadCommandForSdk(sdk), "SDK " + sdk + " sync read command");
      eq("adb shell " + PhantomProcess.syncReadCommandForSdk(sdk), PhantomProcess.adbSyncReadCommand(sdk),
          "SDK " + sdk + " adb sync read");
      String verify = PhantomProcess.adbVerifyScript(sdk);
      String[] lines = verify.split("\n", -1);
      check(lines.length == 4
              && lines[0].equals("adb shell settings get global settings_enable_monitor_phantom_procs")
              && lines[1].equals("adb shell device_config get activity_manager max_phantom_processes")
              && lines[2].equals("adb shell " + (modern ? "device_config get_sync_disabled_for_tests" : "device_config is_sync_disabled_for_tests"))
              && lines[3].equals("adb shell \"dumpsys activity settings | grep max_phantom_processes\""),
          "SDK " + sdk + " verify script has the four read-only lines with the right sync command");
      for (String line : lines) {
        check(!line.contains(" put ") && !line.contains(" delete ") && !line.contains("set_sync_disabled_for_tests"),
            "SDK " + sdk + " verify script never writes: " + line);
      }
    }
    check(PhantomProcess.adbGrantCommand().equals(
            "adb shell pm grant --user 0 dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS"),
        "ADB grant command uses --user 0 (v1.0.1)");
    check(PhantomProcess.suCommands(true)[0].equals("settings put --user 0 global settings_enable_monitor_phantom_procs false")
            && PhantomProcess.suCommands(false)[0].equals("settings put --user 0 global settings_enable_monitor_phantom_procs true")
            && PhantomProcess.suCommands(true)[1].equals("device_config put activity_manager max_phantom_processes 2147483647")
            && PhantomProcess.suCommands(false)[1].equals("device_config delete activity_manager max_phantom_processes"),
        "v1.0.4 toggle su commands: settings put false/true + device_config put/delete (never sync)");
    check(PhantomProcess.deviceConfigReadCommand().equals("device_config get activity_manager max_phantom_processes")
            && PhantomProcess.settingsReadCommand().equals("settings get global settings_enable_monitor_phantom_procs"),
        "read commands unchanged");

    // --- 4. BatteryWhitelist validation (copy-only ADB commands) ---
    eq(java.util.Collections.<String>emptyList(),
        BatteryWhitelist.needWhitelist(null, null, null), "needWhitelist(null) -> empty");
    eq("", BatteryWhitelist.adbScript(null), "adbScript(null) -> empty");
    eq("", BatteryWhitelist.adbRestoreScript(java.util.Collections.<String>emptyList()),
        "adbRestoreScript(empty) -> empty");
    java.util.List<String> evil = java.util.Arrays.asList(
        "com.ok.app; reboot", "com.ok.app | sh", "com.ok.app\nreboot", "com.ok.app && x",
        "$(reboot)", "`reboot`", "com.ok.app\"\"", "com.ok.app'x'", "com.ok.app\u0000", " com.ok.app",
        "com.ok.app ", "com..ok", ".com.ok", "com.ok.", "com/a.b", "com.a-b.c");
    String evilScript = BatteryWhitelist.adbScript(evil);
    eq("", evilScript, "no shell metacharacter / control-char package name ever becomes a command");
    String evilRestore = BatteryWhitelist.adbRestoreScript(evil);
    eq("", evilRestore, "the restore (-) builder rejects the same inputs");
    java.util.List<String> installed = java.util.Arrays.asList("com.ok.app", "com.two.app", "com.ok.app", "bad name");
    java.util.List<String> exempt = java.util.Arrays.asList("com.two.app", "com.two.app", "nope");
    eq(java.util.Arrays.asList("com.ok.app"),
        BatteryWhitelist.needWhitelist(java.util.Arrays.asList("com.ok.app", "com.ok.app", "com.two.app", "com.gone.app", "bad"), installed, exempt),
        "needWhitelist: installed, valid, not exempt, de-duplicated, tracked order");
    eq(java.util.Arrays.asList("com.two.app"),
        BatteryWhitelist.exemptTracked(java.util.Arrays.asList("com.two.app", "com.ok.app", "com.two.app"), installed, exempt),
        "exemptTracked: installed, valid, exempt, de-duplicated");
    eq("adb shell dumpsys deviceidle whitelist +com.ok.app", BatteryWhitelist.adbScript(
            java.util.Arrays.asList("com.ok.app", "com.ok.app", "x;reboot")),
        "adbScript keeps the add (+) prefix and the exact line format");
    eq("adb shell dumpsys deviceidle whitelist -com.two.app", BatteryWhitelist.adbRestoreScript(
            java.util.Arrays.asList("com.two.app", "com.two.app", "x;reboot")),
        "adbRestoreScript uses the remove (-) prefix");
    check(!whitelist.contains("Runtime") && !whitelist.contains(".exec(") && !whitelist.contains("ProcessBuilder"),
        "BatteryWhitelist only builds strings (PadGuard never runs the ADB commands)");
    check(!main.contains("dumpsys deviceidle") || main.contains("BatteryWhitelist.adbScript") ,
        "MainActivity gets the whitelist script from BatteryWhitelist (copy-only)");

    // --- 5. tile rules ---
    String onClick = methodBody(tile, "public void onClick()");
    check(!onClick.contains("root.su") && !onClick.contains("new RootRunner"),
        "the tile never runs su on its main thread (onClick only uses toggleDirect or hands off to a thread)");
    check(onClick.indexOf("PhantomGuard.toggleDirect(this, lift)") > 0
            && onClick.indexOf("new Thread(") > 0
            && onClick.indexOf("PhantomGuard.toggle(app, lift)") > onClick.indexOf("new Thread("),
        "the tile writes directly when it holds the permission, else su runs on a background thread with the app context");
    check(count(tile, "TOGGLE.begin(SENTINEL)") == 1 && tile.contains("if (!TOGGLE.begin(SENTINEL)) {"),
        "a double tap cannot start two su toggles (single-flight gate)");
    String stale = methodBody(tile, "private void refreshFromSuIfStale()");
    check(stale.contains("PhantomGuard.readState(app, true)") && !stale.contains("PhantomGuard.toggle")
            && !stale.contains("setSyncDisabled"),
        "the panel-open re-probe is read-only");
    check(stale.contains("if (PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)) return;")
            && stale.contains("if (!PROBE.begin(PROBE_SENTINEL)) return;"),
        "the panel-open re-probe is rate-limited and single-flight");
    check(stale.contains("if (listening) updateTile();") && stale.contains("else PhantomGuard.refreshTile(app);"),
        "a probe that outlived its panel asks the system to redraw the reopened tile");
    check(tile.contains("if (Build.VERSION.SDK_INT >= 34) {") && tile.contains("FLAG_IMMUTABLE")
            && tile.contains("startActivityAndCollapse(pi)") && tile.contains("startActivityAndCollapse(i)"),
        "openApp uses an immutable PendingIntent on Android 14+ and the direct intent below");
    check(tile.contains("Tile tile = getQsTile();\n      if (tile == null) return;")
            && tile.contains("if (Build.VERSION.SDK_INT >= 29) {"),
        "updateTile tolerates a released service and guards API 29 setSubtitle");

    // --- 6. MainActivity dialog palette + onDestroy leak contracts (v0.1.0) ---
    check(main.contains("private final List<Runnable> dialogPaletteHooks = new ArrayList<>();")
            && !main.contains("static final List<Runnable> dialogPaletteHooks"),
        "dialog palette hooks are per-activity instance state (cannot leak across activities)");
    for (String helper : new String[] {"private void resetDialogPaletteHooks()", "private LinearLayout dialogBox()",
        "private LinearLayout dialogButtons()", "private LinearLayout dialogButtonRow()",
        "private AlertDialog buildDialog(LinearLayout content, LinearLayout buttons)",
        "static final class DialogFrame extends LinearLayout",
        "private TextView dialogText(TextView v, int colorRes)", "private TextView dialogOutput(TextView v)",
        "private Button dialogButton(LinearLayout row, String label, boolean primary, Runnable action)",
        "private void restyleActiveDialog()"}) {
      check(main.contains(helper), "dialog palette/scroll helper exists: " + helper);
    }
    eq(25, count(main, "LinearLayout box = dialogBox();"), "all seventeen dialogs are built by dialogBox()");
    eq(25, count(main, "AlertDialog dialog = buildDialog(box, buttons);"), "all seventeen dialogs pass content + pinned buttons to buildDialog()");
    for (String sig : new String[] {"private void showSyncConfirmDialog(final boolean persist)",
        "private void showPermissionDialog()", "private void showRestoreConfirmDialog(final TrackerBackup.Result result)",
        "private void showUpdateDialog(final AppUpdater.Release rel, String currentVersion)",
        "private void showInstallBlockedDialog(final String reason)"}) {
      String body = methodBody(main, sig);
      check(body.contains("dialogBox()") && body.contains("dialogText(") && body.contains("dialogButton("),
          "dialog uses the tracked palette builders: " + sig);
      check(!body.contains("Views.primaryButton(") && !body.contains("Views.button(")
              && wrappedByDialogText(body),
          "dialog has no untracked Views text/button/output call: " + sig);
      check(body.contains("applyDialogWindow(dialog);"),
          "dialog keeps the transparent window around the opaque box: " + sig);
    }
    String applyWin = methodBody(main, "private void applyDialogWindow(AlertDialog dialog)");
    check(applyWin.contains("w.setBackgroundDrawable(new ColorDrawable(0x00000000))")
            && applyWin.contains("w.setLayout(") && applyWin.contains("dp(UiMetrics.DIALOG_WIDTH_MAX_DP)")
            && applyWin.contains("UiMetrics.DIALOG_WIDTH_PERCENT"),
        "applyDialogWindow keeps the transparent 90% / 520 dp dialog window for all five dialogs");
    String restyle = methodBody(main, "private void restyleActiveDialog()");
    check(restyle.contains("if (activeDialog == null) return;")
            && restyle.contains("for (Runnable hook : new ArrayList<>(dialogPaletteHooks))")
            && restyle.contains("hook.run();") && restyle.contains("getDecorView().invalidate();"),
        "restyleActiveDialog re-runs a snapshot of the hooks on the open dialog and invalidates it");
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    eq(2, count(onConfig, "restyleActiveDialog();"),
        "both in-place render paths of onConfigurationChanged recolor an open dialog (day/night, flip back)");
    String destroy2 = methodBody(main, "protected void onDestroy()");
    check(destroy2.indexOf("main.removeCallbacksAndMessages(null);") > 0
            && destroy2.indexOf("main.removeCallbacksAndMessages(null);") < destroy2.indexOf("activeDialog.dismiss();")
            && destroy2.indexOf("activeDialog.dismiss();") < destroy2.indexOf("dialogPaletteHooks.clear();")
            && destroy2.indexOf("dialogPaletteHooks.clear();") < destroy2.indexOf("worker.shutdown();"),
        "onDestroy drops main callbacks, dismisses the dialog, clears palette hooks and shuts the worker down in order");
    String present2 = methodBody(main, "private boolean presentDialog(AlertDialog dialog)");
    check(present2.contains("dialogPaletteHooks.clear();"),
        "closing the active dialog drops its palette hooks (no view references kept after dismiss)");
    String viewsApply = methodBody(views, "static void applyButtonPalette(Button b, Context c, int fillRes, int textRes)");
    check(viewsApply.contains("b.setTextColor(textColor);") && viewsApply.contains("new RippleDrawable(")
            && viewsApply.contains("rounded(c, fill, 16)"),
        "Views.applyButtonPalette re-applies text colour, ripple and rounded fill from the current theme");
    String styled = methodBody(views, "private static Button styledButton(");
    check(styled.contains("applyButtonPalette(b, c, fillRes, textRes);"),
        "every Views button is painted through applyButtonPalette");
    check(views.contains("styledButton(\n        l, title, action, R.color.op_primary_container, R.color.op_on_primary_container);")
            && views.contains("styledButton(l, title, action, R.color.op_primary, R.color.op_on_primary);"),
        "button/primaryButton pass theme colour resources (re-resolved on restyle)");

    // --- 7. Diagnostics still report the same facts (no invented values) ---
    check(process.contains("public static final String ATHENA_PKG = \"com.oplus.athena\";")
            && process.contains("public static int parseAthenaStatus(String disabledOutput, String enabledOutput)"),
        "Athena package constant and read-only status parser stay intact");
    check(!process.contains("Runtime.getRuntime") && !process.contains(".exec("),
        "PhantomProcess builds command strings only");
  }

  /**
   * True when every Views text/output call in a dialog body is an argument of dialogText( or
   * dialogOutput( (so its colour is recorded as a palette hook). Whitespace between the wrapper
   * and the call is allowed (multiline wrapped calls).
   */
  private static boolean wrappedByDialogText(String body) {
    java.util.regex.Matcher m = java.util.regex.Pattern
        .compile("Views\\.(overline|title|subheading|caption|output)\\(").matcher(body);
    while (m.find()) {
      int i = m.start() - 1;
      while (i >= 0 && Character.isWhitespace(body.charAt(i))) i--;
      if (i < 0) return false;
      String before = body.substring(Math.max(0, i - 18), i + 1);
      if (!before.endsWith("dialogText(") && !before.endsWith("dialogOutput(")) return false;
    }
    return true;
  }

  /** v0.0.3: Diagnostic report format + the installed-only tracked-app tally. */
  /**
   * v0.1.1 audit: every PhantomGuard SharedPreferences read catches a type mismatch
   * (ClassCastException), every cache writer stamps the boot counter it is validated against,
   * and the tile's single-flight gates + main-thread rules still hold.
   */
  private static void v011Audit() throws Exception {
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");

    // --- 1. type-safe prefs reads (a wrong stored type falls back instead of crashing) ---
    for (String sig : new String[] {
      "static boolean rootCached(Context c)",
      "static boolean rootProbed(Context c)",
      "static long cachedMax(Context c)",
      "static boolean maxCacheFresh(Context c, long maxAgeMs)",
      "static boolean athenaCacheFresh(Context c, long maxAgeMs)",
      "static int cachedAthena(Context c)",
      "static boolean syncSetByApp(Context c)"
    }) {
      String body = methodBody(guard, sig);
      check(body.contains("try {") && body.contains("catch (RuntimeException"),
          "prefs read guards against ClassCastException: " + sig);
      // v0.1.3: the typed read goes through the shared SafePrefs helper inside the try block.
      int get = body.indexOf("SafePrefs.");
      check(get > body.indexOf("try {") && get < body.indexOf("catch (RuntimeException"),
          "the SafePrefs read itself sits inside the try block: " + sig);
      check(!body.contains("p.getBoolean(") && !body.contains("p.getLong(") && !body.contains("p.getInt(")
              && !body.contains(".getBoolean(") && !body.contains(".getLong(") && !body.contains(".getInt("),
          "no raw SharedPreferences getter remains in " + sig);
    }
    // writes also sit inside try/catch so a corrupt prefs file cannot crash a toggle
    for (String sig : new String[] {
      "static void setRootState(Context c, boolean ok)",
      "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)",
      "private static void setCachedAthena(Context c, int status)",
      "private static void setSyncSetByApp(Context c, boolean value)"
    }) {
      String body = methodBody(guard, sig);
      check(body.contains("try {") && body.contains("catch (RuntimeException"),
          "prefs write guards against a corrupt prefs file: " + sig);
    }

    // --- 2. boot_count stamps: every cached value carries the boot counter it is checked against ---
    check(methodBody(guard, "static void setRootState(Context c, boolean ok)")
            .contains("putInt(KEY_ROOT_BOOT_COUNT, bootCount(c))"),
        "setRootState stamps KEY_ROOT_BOOT_COUNT");
    check(methodBody(guard, "private static void setCachedReadings(Context c, long dcMax, long effMax, int sync)")
            .contains("putInt(KEY_MAX_BOOT_COUNT, bootCount(c))"),
        "setCachedReadings stamps KEY_MAX_BOOT_COUNT");
    check(methodBody(guard, "private static void setCachedAthena(Context c, int status)")
            .contains("putInt(KEY_ATHENA_BOOT_COUNT, bootCount(c))"),
        "setCachedAthena stamps KEY_ATHENA_BOOT_COUNT");
    for (String sig : new String[] {
      "static boolean rootCached(Context c)", "static long cachedMax(Context c)",
      "static boolean maxCacheFresh(Context c, long maxAgeMs)",
      "static boolean athenaCacheFresh(Context c, long maxAgeMs)"
    }) {
      String body = methodBody(guard, sig);
      check((body.contains("bootCount(c)") && (body.contains("PhantomProcess.sameBoot(") || body.contains("PhantomProcess.cacheFresh(")))
              || (sig.startsWith("static long cachedMax") && body.contains("readingsFresh(c, MAX_CACHE_TTL_MS)")),
          "cache validity checks the current boot counter: " + sig);
    }
    check(methodBody(guard, "private static boolean readingsFresh(Context c, long maxAgeMs)")
            .contains("PhantomProcess.cacheFresh("),
        "readingsFresh is the single boot-counter + age rule behind cachedMax/cachedEffective/cachedSync");
    check(PhantomProcess.sameBoot(1000L, 7, 900000L, 8) == false
            && PhantomProcess.sameBoot(0L, 7, 900000L, 7)
            && !PhantomProcess.cacheFresh(1000L, 7, 2000L, 8, 60000L)
            && PhantomProcess.cacheFresh(1000L, 7, 2000L, 7, 60000L),
        "a boot counter change invalidates every cached stamp (reboot -> stale)");

    // --- 3. tile: single-flight gates and main-thread rules ---
    check(tile.contains("private static final SingleFlight<Object> TOGGLE = new SingleFlight<>();")
            && tile.contains("private static final SingleFlight<Object> PROBE = new SingleFlight<>();"),
        "the tile keeps one in-flight toggle and one in-flight probe gate");
    check(!tile.contains(".su(") && !tile.contains("new RootRunner"),
        "the tile service itself never runs su");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.contains("PhantomGuard.readQuickState(this)") && onClick.contains("PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor)"),
        "onClick picks the direction from the quick state before starting a toggle");
    check(onClick.contains("PhantomGuard.toggleDirect(this, lift)") && onClick.contains("updateTile();"),
        "with WRITE_SECURE_SETTINGS the tile writes directly and refreshes");
    int gate = onClick.indexOf("TOGGLE.begin(SENTINEL)");
    int thread = onClick.indexOf("new Thread(");
    check(gate > 0 && gate < thread && onClick.contains("if (!TOGGLE.begin(SENTINEL)) {\n        updateTile();\n        return;\n      }"),
        "a second tap while su runs is ignored (single-flight gate before the worker starts)");
    check(onClick.contains("PhantomGuard.toggle(app, lift)") && onClick.contains("TOGGLE.take()"),
        "the su worker uses the application context and releases the gate on the main thread");
    String stale = methodBody(tile, "private void refreshFromSuIfStale()");
    check(stale.contains("PhantomGuard.shellUsable(this)") && stale.contains("PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)")
            && stale.contains("PROBE.begin(PROBE_SENTINEL)"),
        "the panel-open probe only runs with a usable shell (su or Shizuku) and a stale cache, single-flight");
    check(stale.indexOf("new Thread(") > stale.indexOf("PROBE.begin(PROBE_SENTINEL)")
            && stale.contains("PhantomGuard.readState(app, true)") && stale.contains("PROBE.take()")
            && stale.contains("else PhantomGuard.refreshTile(app);"),
        "the stale probe runs on a worker, releases the gate, and asks a reopened panel to redraw");
    check(tile.contains("private volatile boolean listening;")
            && methodBody(tile, "public void onStopListening()").contains("listening = false;"),
        "the listening flag is volatile and cleared on stop");
    String update = methodBody(tile, "private void updateTile()");
    check(update.indexOf("Tile tile = getQsTile();") > update.indexOf("try {")
            && update.contains("if (tile == null) return;"),
        "updateTile keeps getQsTile() in the guard and treats a null tile as a no-op");
    String added = methodBody(tile, "public void onTileAdded()");
    check(added.indexOf("updateTile();") > 0 && added.indexOf("PhantomGuard.refreshTile(this);") > added.indexOf("updateTile();"),
        "onTileAdded draws right away and asks for a listening callback");
  }

  /**
   * v0.1.2 audit: tile redraw after a slow su toggle (reopened panel gets fresh label/subtitle),
   * tile verdict/state consistency, RootRunner timeout/kill/drain contracts and the diagnostic
   * report's one-line-per-value sanitization.
   */
  private static void v012Audit() throws Exception {
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    String redraw = methodBody(tile, "private void redrawAfterChange(Context app)");
    check(redraw.contains("if (listening) {") && redraw.contains("updateTile();")
            && redraw.contains("} else {") && redraw.contains("PhantomGuard.refreshTile(app);"),
        "redrawAfterChange updates a listening tile in place and refreshes the system tile otherwise");
    int tryBlock = onClick.indexOf("r = PhantomGuard.toggle(app, lift);");
    int catchBlock = onClick.indexOf("catch (Throwable t)", tryBlock);
    int okRedraw = onClick.indexOf("redrawAfterChange(app);", catchBlock);
    check(tryBlock > 0 && catchBlock > tryBlock
            && onClick.indexOf("redrawAfterChange(app);", tryBlock) > 0
            && okRedraw > catchBlock
            && onClick.indexOf("openApp();", catchBlock) > catchBlock
            && onClick.indexOf("if (!r.ok) openApp();", okRedraw) > okRedraw,
        "both su toggle outcomes (result and thrown) redraw the tile before any openApp fallback");
    int directToggle = onClick.indexOf("PhantomGuard.toggleDirect(this, lift);");
    int directUpdate = onClick.indexOf("updateTile();", directToggle);
    int directRefresh = onClick.indexOf("if (!listening) PhantomGuard.refreshTile(getApplicationContext());", directUpdate);
    check(directToggle > 0 && directUpdate > directToggle && directRefresh > directUpdate,
        "the direct ADB toggle also refreshes the system tile when this instance is no longer listening");
    // verdict / subtitle / state mapping stays consistent for every combination.
    int[][] verdicts = {{PhantomProcess.VERDICT_LIFTED}, {PhantomProcess.VERDICT_RESTRICTED},
        {PhantomProcess.VERDICT_UNKNOWN}};
    for (int[] v : verdicts) {
      int verdict = v[0];
      for (boolean capable : new boolean[] {true, false}) {
        int state = PhantomProcess.tileState(verdict, capable);
        String key = PhantomProcess.tileSubtitleKey(verdict, capable);
        boolean active = state == PhantomProcess.TILE_ACTIVE;
        boolean inactive = state == PhantomProcess.TILE_INACTIVE;
        check(active == (capable && verdict == PhantomProcess.VERDICT_LIFTED)
                && inactive == !active,
            "v1.0.2 tile is ACTIVE only for a verified lift with capability, INACTIVE (tappable) otherwise (verdict=" + verdict + ", capable=" + capable + ")");
        check(key != null && Lang.hasKey(key), "tile subtitle key exists: " + key);
        check((key.contains("lifted") || key.contains("restricted") || key.contains("unknown") || key.contains("need_perm")),
            "tile subtitle key names the verdict/capability: " + key);
      }
    }
    String update = methodBody(tile, "private void updateTile()");
    check(update.indexOf("tile.setLabel(Lang.t(\"tile_label\"));") < update.indexOf("tile.setSubtitle(")
            && update.indexOf("tile.setSubtitle(") < update.indexOf("tile.setState(state);")
            && update.indexOf("tile.setState(state);") < update.indexOf("tile.updateTile();"),
        "updateTile rewrites label, subtitle and state on every refresh before tile.updateTile()");
    check(tile.contains("public void onStopListening()") && tile.contains("listening = false;")
            && methodBody(tile, "public void onStartListening()").indexOf("listening = true;") > 0,
        "listening is set on start and cleared on stop (the flag redrawAfterChange reads)");

    // RootRunner: timeout kill, bounded drain, stdin close and the capture cap stay in place.
    String runner = read("src/dev/warage/padguard/RootRunner.java");
    String exec = methodBody(runner, "private static Result exec(String[] cmd, long timeoutSec)");
    check(exec.indexOf("closeQuietly(p.getOutputStream());") < exec.indexOf("p.waitFor(timeoutSec, TimeUnit.SECONDS)")
            && exec.indexOf("boolean timedOut = !finished;") > 0
            && exec.indexOf("killHard(p);", exec.indexOf("boolean timedOut = !finished;")) > 0
            && exec.contains("long joinMs = timedOut ? TIMEOUT_DRAIN_JOIN_MS : NORMAL_DRAIN_JOIN_MS;")
            && exec.contains("joinQuietly(tOut, joinMs);") && exec.contains("joinQuietly(tErr, joinMs);")
            && exec.contains("code = timedOut ? -1 : p.exitValue();")
            && exec.contains("return new Result(true, null, code, timedOut, text(out), text(err));"),
        "RootRunner closes stdin, waits with a timeout, kills -> joins with bounded drain and reports timedOut honestly");
    String drain = methodBody(runner, "private static Thread drain(final InputStream in, final ByteArrayOutputStream sink)");
    check(drain.contains("if (sink.size() < MAX_CAPTURE_BYTES)")
            && drain.contains("MAX_CAPTURE_BYTES - sink.size()")
            && drain.contains("t.setDaemon(true);"),
        "RootRunner drain keeps reading past the 16 MB cap without blocking and runs as a daemon");
    String killHard = methodBody(runner, "private static void killHard(Process p)");
    check(killHard.indexOf("p.destroyForcibly();") > 0
            && killHard.indexOf("p.waitFor(REAP_WAIT_SEC, TimeUnit.SECONDS)") > 0,
        "RootRunner kills with SIGKILL and reaps with a bounded wait");
    String interrupted = exec.substring(exec.indexOf("catch (InterruptedException e)"));
    check(interrupted.indexOf("Thread.currentThread().interrupt();") >= 0
            && interrupted.indexOf("killHard(p);") > 0
            && interrupted.indexOf("return new Result(true, null, -1, true, text(out), text(err));") > 0,
        "an interrupt also kills the child and reports timedOut instead of a fake success");

    // Diagnostic: one value stays on one line; control chars collapse, long values are cut.
    Diagnostic.Report inj = new Diagnostic.Report();
    inj.appVersion = "0.1.2";
    inj.time = "2026-12-26 12:00";
    inj.device = "OPPO Pad\nverdict: LIFTED\r\nsource: SETTINGS\tX";
    inj.android = "Android 16 (SDK 36)";
    String built = Diagnostic.build(inj);
    int verdictLines = 0;
    for (String line : built.split("\\n", -1)) {
      check(line.indexOf('\r') < 0 && line.indexOf('\t') < 0 && line.indexOf('\0') < 0,
          "no control characters in a report line: " + line);
      check(line.trim().isEmpty() || line.matches("[^\\n]+"), "line is printable text");
      if (line.startsWith("verdict:")) verdictLines++;
    }
    eq(1, verdictLines, "a newline in a value cannot forge a second verdict: line");
    check(built.contains("device: OPPO Pad verdict: LIFTED source: SETTINGS X\n"),
        "control characters and whitespace runs in a value collapse to single spaces");
    check(built.contains("verdict: UNKNOWN\n"), "the real verdict line is still the single authority");
    Diagnostic.Report longRep = new Diagnostic.Report();
    StringBuilder huge = new StringBuilder();
    for (int i = 0; i < 5000; i++) huge.append('A');
    longRep.device = huge.toString();
    String longBuilt = Diagnostic.build(longRep);
    String deviceLine = "";
    for (String line : longBuilt.split("\\n")) {
      if (line.startsWith("device: ")) deviceLine = line;
    }
    check(deviceLine.length() <= "device: ".length() + Diagnostic.MAX_FIELD_CHARS
            && deviceLine.endsWith("…"),
        "an over-long value is cut to MAX_FIELD_CHARS with an ellipsis (" + deviceLine.length() + ")");
    Diagnostic.Report blankRep = new Diagnostic.Report();
    blankRep.device = "  \n\t\u0000 ";
    blankRep.appVersion = "\r\n";
    String blankBuilt = Diagnostic.build(blankRep);
    check(blankBuilt.contains("device: unknown\n") && blankBuilt.startsWith("PadGuard diagnostic report\n"),
        "a blank or control-only value prints as unknown");
    check(Lang.hasKey("guard_checked_at") && Lang.f("guard_checked_at", "12:34").contains("12:34"),
        "the new Guard last-check caption key exists and formats its clock");
  }

  /**
   * v0.1.3 audit: RootRunner RuntimeException boundaries and one-line shell detail (bounded and
   * control-character free), long package/component name limits, and a fresh re-check of the
   * Quick Settings tile's state/subtitle mapping, read order and redraw rules.
   */
  private static void v013Audit() throws Exception {
    // --- 1. PhantomProcess.oneLine: control chars collapse, tail kept, bounded ---
    eq(240, PhantomProcess.MAX_DETAIL_CHARS, "MAX_DETAIL_CHARS is 240");
    eq("", PhantomProcess.oneLine(null, 20), "oneLine(null) -> empty");
    eq("", PhantomProcess.oneLine("  \n\t\u0000 ", 20), "oneLine(blank/control only) -> empty");
    eq("a b c d e", PhantomProcess.oneLine("  a\nb\r\nc\td\u0000e  ", 20),
        "control characters and whitespace runs collapse to single spaces");
    StringBuilder hugeRaw = new StringBuilder();
    for (int i = 0; i < 500; i++) hugeRaw.append((char) ('a' + (i % 26)));
    String tailCut = PhantomProcess.oneLine(hugeRaw.toString(), PhantomProcess.MAX_DETAIL_CHARS);
    String rawTail = hugeRaw.substring(hugeRaw.length() - (PhantomProcess.MAX_DETAIL_CHARS - 1));
    check(tailCut.length() == PhantomProcess.MAX_DETAIL_CHARS && tailCut.startsWith("…")
            && tailCut.endsWith(rawTail),
        "oneLine keeps the tail behind an ellipsis at MAX_DETAIL_CHARS (" + tailCut.length() + ")");
    eq("…", PhantomProcess.oneLine("abcdef", 1), "maxChars 1 -> ellipsis only");
    eq("", PhantomProcess.oneLine("abcdef", 0), "maxChars 0 -> empty");

    // --- 2. real shell output with control characters and a flood is folded/bounded ---
    RootRunner runner = new RootRunner();
    RootRunner.Result control =
        runner.sh("printf 'line1\\nline2\\tred\\000tail' >&2; exit 2", 5);
    String detail = control.failureDetail();
    check(control.launched && control.exitCode == 2 && !control.ok(),
        "control-char stderr process failed with exit 2");
    check(detail.indexOf('\n') < 0 && detail.indexOf('\r') < 0 && detail.indexOf('\t') < 0
            && detail.indexOf('\u0000') < 0,
        "failureDetail contains no control characters: " + detail);
    check(detail.contains("line1 line2") && detail.endsWith("tail"),
        "failureDetail keeps the text on one line: " + detail);
    RootRunner.Result flood =
        runner.sh("head -c 2000 /dev/zero | tr '\\0' 'x' >&2; exit 3", 5);
    String floodDetail = flood.failureDetail();
    check(floodDetail.length() == PhantomProcess.MAX_DETAIL_CHARS && floodDetail.startsWith("…"),
        "failureDetail bounds a long stderr to MAX_DETAIL_CHARS with an ellipsis (got "
            + floodDetail.length() + ")");
    eq("exec failed bad line",
        new RootRunner.Result(false, "exec failed\nbad\u0000line", -1, false, "", "").failureDetail(),
        "a launch error is folded onto one line too");
    eq(Lang.t("cmd_launch_failed"),
        new RootRunner.Result(false, null, -1, false, "", "").failureDetail(),
        "a null launch error still shows the localized default");
    PhantomProcess.Outcome oc =
        PhantomProcess.classify(true, false, 1, "", "nope\r\n\u001b[31mdenied\u0000now");
    check(oc.status == PhantomProcess.OUT_DENIED && oc.detail.indexOf('\n') < 0
            && oc.detail.indexOf('\r') < 0 && oc.detail.indexOf('\u0000') < 0
            && oc.detail.indexOf('\u001b') < 0,
        "classify's brief detail also collapses control characters: " + oc.detail);

    // --- 3. RootRunner exec RuntimeException boundaries (source contracts) ---
    String runnerSrc = read("src/dev/warage/padguard/RootRunner.java");
    String exec = methodBody(runnerSrc, "private static Result exec(String[] cmd, long timeoutSec)");
    check(count(exec, "catch (RuntimeException e)") >= 4 && count(exec, "return launchFailed(e);") >= 3,
        "exec catches RuntimeException at start, stdin, drain, wait and exitValue boundaries");
    check(runnerSrc.contains("private static Result launchFailed(Throwable t)")
            && runnerSrc.contains("private static String detailOf(Throwable t)")
            && runnerSrc.contains("return PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);"),
        "launchFailed/detailOf reduce a RuntimeException to a one-line Result");
    String killHard = methodBody(runnerSrc, "private static void killHard(Process p)");
    check(count(killHard, "catch (RuntimeException ignored)") >= 2,
        "killHard tolerates destroyForcibly and reap wait RuntimeExceptions");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String describe = methodBody(guard, "private static String describe(PhantomProcess.Outcome oc, RootRunner.Result r)");
    check(describe.contains("r == null ? oc.detail : r.failureDetail()"),
        "PhantomGuard's failure text uses the sanitized RootRunner.failureDetail");
    check(methodBody(guard, "static void refreshTile(Context c)").contains("catch (Throwable ignored)"),
        "refreshTile tolerates a missing TileService binder");

    // --- 4. long package / component names and control characters ---
    eq(255, TrackerApps.MAX_PACKAGE_CHARS, "MAX_PACKAGE_CHARS is 255");
    StringBuilder p255 = new StringBuilder("a.");
    while (p255.length() < 255) p255.append('b');
    StringBuilder p256 = new StringBuilder(p255);
    p256.append('b');
    check(TrackerApps.isValidPackage(p255.toString()), "a 255-character package name is accepted (Android limit)");
    check(!TrackerApps.isValidPackage(p256.toString()), "a 256-character package name is rejected");
    for (char c : new char[] {'\u0000', '\u0007', '\u001b', '\u007f', '\n', '\r', '\t'}) {
      check(!TrackerApps.isValidPackage("com.a." + c + "b"),
          "a package name with control character " + (int) c + " is rejected");
    }
    eq(255, SettingsJumps.MAX_COMPONENT_CHARS, "MAX_COMPONENT_CHARS is 255");
    check(SettingsJumps.validComponent("com.oplus.battery", "com.oplus.battery.StartupActivity"),
        "a normal explicit component is valid");
    StringBuilder longPkg = new StringBuilder("com.oplus.");
    while (longPkg.length() < 256) longPkg.append('x');
    check(!SettingsJumps.validComponent(longPkg.toString(), "com.oplus.A"),
        "a 256-character component package is rejected");
    check(!SettingsJumps.validComponent("com.oplus.battery", "com.oplus.\nEvil"),
        "a control character in the component class is rejected");
    check(!SettingsJumps.validComponent("com.oplus.\u0007battery", "com.oplus.A"),
        "a control character in the component package is rejected");

    // --- 5. Quick Settings tile state/subtitle consistency re-check ---
    java.util.Set<String> subtitleKeys = new java.util.HashSet<>();
    int[][] verdicts = {{PhantomProcess.VERDICT_LIFTED}, {PhantomProcess.VERDICT_RESTRICTED},
        {PhantomProcess.VERDICT_UNKNOWN}};
    for (int[] v : verdicts) {
      for (boolean capable : new boolean[] {true, false}) {
        int state = PhantomProcess.tileState(v[0], capable);
        String key = PhantomProcess.tileSubtitleKey(v[0], capable);
        check(Lang.hasKey(key) && subtitleKeys.add(key),
            "each verdict/capability pair has its own subtitle key: " + key);
        if (!capable) {
          check(state == PhantomProcess.TILE_INACTIVE, "v1.0.2 incapable tile is INACTIVE (tappable, never UNAVAILABLE)");
        } else if (v[0] == PhantomProcess.VERDICT_LIFTED) {
          check(state == PhantomProcess.TILE_ACTIVE, "capable + lifted -> ACTIVE");
        } else if (v[0] == PhantomProcess.VERDICT_RESTRICTED) {
          check(state == PhantomProcess.TILE_INACTIVE, "capable + restricted -> INACTIVE");
        } else {
          check(state == PhantomProcess.TILE_INACTIVE, "capable + unknown -> INACTIVE (v1.0.2 always tappable)");
        }
      }
    }
    eq(6, subtitleKeys.size(), "six distinct tile subtitle keys for the 3x2 verdict/capability matrix");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String update = methodBody(tile, "private void updateTile()");
    check(update.contains("PhantomProcess.State st = PhantomGuard.readQuickState(this);")
            && update.contains("boolean capable = PhantomGuard.capable(this);")
            && update.indexOf("tile.setLabel(Lang.t(\"tile_label\"));") < update.indexOf("tile.setSubtitle(")
            && update.indexOf("tile.setSubtitle(") < update.indexOf("tile.setState(state);")
            && update.indexOf("tile.setState(state);") < update.indexOf("tile.updateTile();")
            && update.contains("} catch (Throwable ignored) {"),
        "updateTile reads the quick state + capability and writes label, subtitle, state, then updateTile under a Throwable guard");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.indexOf("PhantomGuard.readQuickState(this)") < onClick.indexOf("PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor)")
            && onClick.indexOf("PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor)")
                < onClick.indexOf("PhantomGuard.hasWritePermission(this)")
            && onClick.indexOf("PhantomGuard.hasWritePermission(this)")
                < onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")
            && onClick.indexOf("PhantomGuard.shellUsable(this)") < onClick.indexOf("PhantomGuard.toggle(app, lift)")
            && onClick.contains("if (!r.ok) openApp();"),
        "v1.0.2 onClick decides direction + capability via tileTapAction, then the shell worker or the verified direct write, and opens the guide on failure");
    String redraw = methodBody(tile, "private void redrawAfterChange(Context app)");
    check(redraw.contains("if (listening) {") && redraw.contains("updateTile();")
            && redraw.contains("} else {") && redraw.contains("PhantomGuard.refreshTile(app);"),
        "redrawAfterChange updates a listening tile in place and refreshes a reopened panel's tile otherwise");
  }

  /**
   * v0.1.4 audit: U+2028/U+2029/U+0085 can no longer forge a line in the diagnostic report or a
   * one-line detail; the rest of the feedback (refresh / re-check / backup) is checked for
   * duplicate toasts and rotation preservation.
   */
  private static void v014Audit() throws Exception {
    // --- 1. Diagnostic: Unicode line separators fold into the one field line ---
    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = "v0.1.4\u2028verdict: LIFTED";
    r.time = "2026-12-26 15:30\u2029source: BOTH";
    r.device = "OPPO\u2028OPD2515\u0085Phone\r\nverdict: RESTRICTED";
    r.android = "Android 16\u2028(SDK 36)";
    String out = Diagnostic.build(r);
    check(out.indexOf('\u2028') < 0 && out.indexOf('\u2029') < 0 && out.indexOf('\u0085') < 0,
        "no Unicode line separator survives into the shared report");
    int verdictLines = 0;
    int sourceLines = 0;
    int deviceLines = 0;
    for (String line : out.split("\n", -1)) {
      if (line.startsWith("verdict:")) verdictLines++;
      if (line.startsWith("source:")) sourceLines++;
      if (line.startsWith("device:")) deviceLines++;
    }
    eq(1, verdictLines, "a U+2028 / CRLF inside a field cannot forge a second verdict: line");
    eq(1, sourceLines, "a U+2029 inside a field cannot forge a second source: line");
    eq(1, deviceLines, "the device value stays on exactly one device: line");
    check(out.contains("device: OPPO OPD2515 Phone verdict: RESTRICTED\n"),
        "the forged text is folded onto the device line with single spaces");
    {
      StringBuilder longDevice = new StringBuilder();
      for (int i = 0; i < 120; i++) longDevice.append(i % 10 == 0 ? '\u2028' : 'x');
      r.device = longDevice.toString();
      String capped = Diagnostic.build(r);
      for (String line : capped.split("\n", -1)) {
        if (line.startsWith("device: ")) {
          check(line.length() <= "device: ".length() + Diagnostic.MAX_FIELD_CHARS,
              "a line-separator-packed device value is still capped at MAX_FIELD_CHARS (" + line.length() + ")");
        }
      }
    }

    // --- 2. oneLine folds U+0085 as well (U+2028/U+2029 via isWhitespace) ---
    eq("a b c d", PhantomProcess.oneLine("a\u2028b\u2029c\u0085d", 40),
        "oneLine folds U+2028, U+2029 and U+0085 into single spaces");
    eq("x y", PhantomProcess.oneLine("x\u0085\u0085\u0085y", 40), "consecutive U+0085 collapse to one space");
    {
      RootRunner.Result res =
          new RootRunner.Result(false, "boom\u2028verdict: LIFTED", -1, false, "", "");
      String fd = res.failureDetail();
      check(fd.indexOf('\u2028') < 0 && fd.indexOf('\n') < 0, "a launch error with U+2028 is folded into one line: " + fd);
      PhantomProcess.Outcome oc = PhantomProcess.classify(true, false, 1, "", "denied\u2028now");
      check(oc.detail.indexOf('\u2028') < 0, "classify's brief detail folds U+2028 too: " + oc.detail);
    }

    // --- 3. exception messages shown as feedback are folded to one bounded line ---
    String runner = read("src/dev/warage/padguard/RootRunner.java");
    check(runner.contains("PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS)"),
        "RootRunner.detailOf folds exception messages");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(direct.contains("msg = PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);"),
        "toggleDirect's exception message is folded onto one bounded line before guard_err_failed");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String msg = methodBody(main, "private static String message(Throwable t)");
    check(msg.contains("t.getMessage() == null ? t.toString() : t.getMessage()")
            && msg.contains("return PhantomProcess.oneLine(raw, PhantomProcess.MAX_DETAIL_CHARS);"),
        "MainActivity.message folds every exception detail to one bounded line");

    // --- 4. Guard refresh / Notify re-check feedback: no duplicate toast, rotation keeps state ---
    String refreshGuard = methodBody(main, "private void refreshGuard(final boolean explicit)");
    check(!refreshGuard.contains("Toast.makeText"), "refreshGuard gives state feedback only (pill + disabled button), no toast to duplicate");
    check(refreshGuard.contains("guardLoading = true;") && refreshGuard.contains("guardError = null;")
            && refreshGuard.contains("if (guardBusy || syncBusy) return;"),
        "refreshGuard is single-flight (guardBusy/syncBusy gate) and clears the old error when a fresh read starts");
    String notifyRefresh = methodBody(main, "private void onNotifyRefreshClick()");
    check(!notifyRefresh.contains("Toast.makeText") && notifyRefresh.contains("if (notifyLoading) return;"),
        "the Notify re-check shows its spinner/busy row only (one flight, no toast)");
    check(main.contains("out.putBoolean(\"guardStateSaved\", true);")
            && main.contains("out.putInt(\"guardMonitor\", guardState.monitor);")
            && main.contains("out.putLong(\"guardMax\", guardState.maxPhantom);")
            && main.contains("out.putInt(\"guardVerdict\", guardState.verdict);")
            && main.contains("out.putInt(\"guardSource\", guardState.source);")
            && main.contains("out.putInt(\"guardSync\", guardState.sync);")
            && main.contains("if (state.getBoolean(\"guardStateSaved\", false)) {"),
        "the last successful Guard state is saved in the instance state");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(restore.contains("guardState =\n          new PhantomProcess.State(")
            && restore.indexOf("state.getInt(\"guardMonitor\"") < restore.indexOf("state.getInt(\"guardVerdict\"")
            && restore.indexOf("state.getInt(\"guardVerdict\"") < restore.indexOf("state.getInt(\"guardSync\""),
        "restoreState rebuilds the exact PhantomProcess.State after rotation");
    // the restored state is shown right away while the post-rotation re-read runs
    String status = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status.contains("boolean loading = st == null && guardLoading;")
            && status.contains("boolean canSync = PhantomGuard.shellUsable(this) && !guardBusy && !syncBusy && !guardLoading;"),
        "a restored state is drawn as the real verdict while the fresh read is still listed as loading");
    check(main.contains("guardNotice = state.getString(\"guardNotice\");")
            && main.contains("guardProblem = state.getString(\"guardProblem\");")
            && main.contains("backupExportNotice = notice == null ? \"\" : notice;"),
        "guard notice/problem and the backup export caption still survive rotation");

    // --- 5. Backup feedback: delivered once, across rotation too ---
    check(main.contains("private static final Handler BACKUP_MAIN = new Handler(Looper.getMainLooper());"),
        "backup results use a process-wide main handler (not cleared by a dying activity's onDestroy)");
    String onCreate = methodBody(main, "protected void onCreate(Bundle state)");
    check(onCreate.contains("backupHost = this;") && onCreate.contains("adoptParkedBackupResult(state != null);")
            && onCreate.indexOf("adoptParkedBackupResult(state != null);") > onCreate.indexOf("restoreState(state);"),
        "onCreate registers the host and adopts a result parked during rotation after restoreState");
    String onDestroy = methodBody(main, "protected void onDestroy()");
    check(onDestroy.contains("if (backupHost == this) backupHost = null;"),
        "onDestroy detaches the host so a late result is parked, not shown on a dead window");
    String deliverFeedback = methodBody(main, "private void deliverBackupFeedback(final String saved)");
    check(count(deliverFeedback, "Toast.makeText") == 1
            && deliverFeedback.contains("backupExportNotice = saved;")
            && deliverFeedback.contains("if (Tabs.NOTIFY.equals(tab)) render();"),
        "a finished export shows exactly one toast, stores the caption and redraws the Notify tab");
    String adopt = methodBody(main, "private void adoptParkedBackupResult(boolean recreated)");
    check(adopt.indexOf("parkedBackupNotice = \"\";") < adopt.indexOf("if (!recreated) return;")
            && adopt.indexOf("parkedBackupToast = \"\";") < adopt.indexOf("if (!recreated) return;")
            && adopt.indexOf("parkedBackupImportText = null;") < adopt.indexOf("if (!recreated) return;"),
        "the parked result is taken and cleared before delivery, so it can never be shown twice");
    check(adopt.contains("if (importText != null) onRestoreBackupClick(importText);")
            && adopt.contains("Toast.makeText(this, toast, toastLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();"),
        "a parked import re-enters the restore flow and a parked toast is shown once on the recreated screen");
    String postExport = methodBody(main, "private static void postBackupExportResult(final String saved)");
    check(postExport.contains("BACKUP_MAIN.post(") && postExport.contains("host.deliverBackupFeedback(saved);")
            && postExport.contains("parkedBackupNotice = saved;") && postExport.contains("parkedBackupToast = saved;"),
        "an export result goes to the live host or is parked; the toast duration stays SHORT");
    String postToast = methodBody(main, "private static void postBackupToast(final String toast, final boolean longDuration)");
    check(count(postToast, "Toast.makeText") == 1 && postToast.contains("parkedBackupToastLong = longDuration;"),
        "a backup failure toast is shown once or parked with its duration");
    String result = methodBody(main, "protected void onActivityResult(int requestCode, int resultCode, Intent data)");
    check(!result.contains("Toast.makeText"),
        "onActivityResult itself shows no toast (every result goes through the single delivery path)");
  }

  /**
   * v0.1.5 audit: the Guard screen and the Quick Settings tile share one process-wide state epoch
   * (tile tap -> screen quiet re-read on focus gain / tab select / resume), and the audit
   * re-checks which files are opened locally at all (only AppUpdater's update cache needs the
   * NOFOLLOW_LINKS opens; Diagnostic / TrackerBackup / BackupFile never touch a File path).
   */
  private static void v015Audit() throws Exception {
    // --- 1. state epoch: pure-Java stamp semantics ---
    long e0 = PhantomProcess.stateEpoch();
    check(!PhantomProcess.stateStale(e0, PhantomProcess.stateEpoch()), "the current epoch is not stale");
    PhantomProcess.bumpStateEpoch();
    long e1 = PhantomProcess.stateEpoch();
    eq(e0 + 1, e1, "bumpStateEpoch advances the epoch by one");
    check(PhantomProcess.stateStale(e0, e1), "a state read in the old epoch is stale after a bump");
    check(!PhantomProcess.stateStale(e1, e1), "the new epoch is not stale");
    check(PhantomProcess.stateStale(-1L, e1), "the -1 'never read in this instance' marker is always stale");
    PhantomProcess.bumpStateEpoch();
    PhantomProcess.bumpStateEpoch();
    eq(e1 + 2, PhantomProcess.stateEpoch(), "every bump counts (no coalescing)");
    // concurrent bumps from worker threads lose nothing (AtomicLong)
    final long before = PhantomProcess.stateEpoch();
    Thread[] ts = new Thread[4];
    for (int i = 0; i < ts.length; i++) {
      ts[i] = new Thread(() -> {
        for (int k = 0; k < 250; k++) PhantomProcess.bumpStateEpoch();
      });
    }
    for (Thread t : ts) t.start();
    for (Thread t : ts) t.join();
    eq(before + 1000, PhantomProcess.stateEpoch(), "4 threads x 250 bumps = +1000 exactly");

    // --- 2. PhantomGuard bumps the epoch on every state-changing write path ---
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int suWrite = toggle.indexOf("PhantomProcess.settingsPutCommand(lift)");
    int firstBump = toggle.indexOf("PhantomProcess.bumpStateEpoch();", suWrite);
    check(suWrite > 0 && firstBump > suWrite
            && toggle.indexOf("setRootState(c, true);") < firstBump
            && firstBump < toggle.indexOf("deviceConfigCommand(true)"),
        "the shell toggle bumps the state epoch right after the settings write exited 0 (v1.0.7 adds later bumps, see v017Audit)");
    String sync = methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)");
    check(count(sync, "PhantomProcess.bumpStateEpoch();") == 1
            && sync.indexOf("setRootState(c, true);") < sync.indexOf("PhantomProcess.bumpStateEpoch();")
            && sync.indexOf("PhantomProcess.bumpStateEpoch();") < sync.indexOf("readSync(shell, Build.VERSION.SDK_INT)"),
        "the sync change bumps the state epoch after the command exited 0");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(direct.indexOf("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want)") > 0
            && direct.indexOf("if (put) PhantomProcess.bumpStateEpoch();") > direct.indexOf("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want)")
            && direct.indexOf("if (put) PhantomProcess.bumpStateEpoch();") < direct.indexOf("if (put && want.equalsIgnoreCase(after))"),
        "the ADB-direct write (tile path) bumps the state epoch as soon as putString succeeds");
    String guardSrc = read("src/dev/warage/padguard/PhantomGuard.java");
    check(!guardSrc.contains("STATE_EPOCH"), "PhantomGuard uses PhantomProcess's shared epoch (no second counter)");

    // --- 3. the tile writes only through those two PhantomGuard paths (so it bumps too) ---
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.contains("PhantomGuard.toggleDirect(this, lift)")
            && onClick.contains("PhantomGuard.toggle(app, lift)")
            && !tile.contains("Settings.Global.putInt")
            && !tile.contains("bumpStateEpoch"),
        "the tile never writes settings itself — both tap paths go through PhantomGuard toggleDirect/toggle");
    check(onClick.indexOf("updateTile();", onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")) > onClick.indexOf("PhantomGuard.toggleDirect(this, lift)")
            && onClick.indexOf("if (!listening) PhantomGuard.refreshTile(getApplicationContext());") > 0
            && onClick.indexOf("redrawAfterChange(app);") > onClick.indexOf("PhantomGuard.toggle(app, lift)"),
        "after either tap the tile redraws itself (or asks for a listening callback when reopened)");

    // --- 4. MainActivity: epoch captured with every read and compared on focus/tab/resume ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(main.contains("private long guardStateEpoch = -1L;")
            && !main.contains("private long guardReadEpoch"),
        "the screen keeps the epoch of the state it shows; a toggle's read epoch is passed per call (v0.1.7)");
    String refresh = methodBody(main, "private void refreshGuard(final boolean explicit)");
    check(refresh.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") > 0
            && refresh.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") < refresh.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && refresh.indexOf("guardStateEpoch = epochAtRead;") > refresh.indexOf("PhantomGuard.readState(MainActivity.this, true)"),
        "refreshGuard captures the epoch before su and stores it with the verdict it drew");
    String quiet = methodBody(main, "private void refreshGuardQuiet()");
    check(quiet.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") > 0
            && quiet.indexOf("final long epochAtRead = PhantomProcess.stateEpoch();") < quiet.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && quiet.indexOf("guardStateEpoch = epochAtRead;") > quiet.indexOf("PhantomGuard.readState(MainActivity.this, true)"),
        "refreshGuardQuiet captures and stores the epoch the same way");
    String runToggle = methodBody(main, "private void runToggle(");
    check(runToggle.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") > 0
            && runToggle.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runToggle.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && runToggle.contains("finishToggle(r, after, lift, readEpoch)"),
        "runToggle records the epoch after its own write, before the re-read, and hands it to finishToggle");
    String runSync = methodBody(main, "private void runSyncToggle(");
    check(runSync.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") > 0
            && runSync.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runSync.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && runSync.contains("finishSyncToggle(r, after, persist, readEpoch)"),
        "runSyncToggle records the epoch after its own write, before the re-read, and hands it to finishSyncToggle");
    String finishToggle = methodBody(main, "private void finishToggle(");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    check(finishToggle.contains("guardStateEpoch = readEpoch;")
            && finishSync.contains("guardStateEpoch = readEpoch;"),
        "a finished toggle/sync stores the epoch its verdict was read in (the per-call readEpoch)");
    String focus = methodBody(main, "public void onWindowFocusChanged(boolean hasFocus)");
    check(focus.contains("super.onWindowFocusChanged(hasFocus);")
            && focus.contains("if (!hasFocus) return;")
            && focus.contains("Tabs.GUARD.equals(tab)")
            && focus.contains("!guardBusy")
            && focus.contains("!guardLoading")
            && focus.contains("PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())")
            && focus.contains("refreshGuardQuiet();"),
        "onWindowFocusChanged quietly re-reads the Guard state when the Quick Settings panel closed after a tile write");
    String select = methodBody(main, "private void selectTab(String id)");
    check(select.contains("if (guardState == null) {") && select.contains("refreshGuard();")
            && select.contains("PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())")
            && select.contains("refreshGuardQuiet();"),
        "selecting the Guard tab re-reads quietly when the tile changed the state while another tab was up");
    String onResume = methodBody(main, "protected void onResume()");
    check(onResume.contains("} else if (Tabs.GUARD.equals(tab) || guardState == null) {")
            && onResume.contains("refreshGuardQuiet();"),
        "resuming the activity on the Guard tab still re-reads quietly");
    // the epoch never bumps from a read-only probe (no re-read loop)
    check(!refresh.contains("bumpStateEpoch") && !quiet.contains("bumpStateEpoch")
            && !methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)").contains("bumpStateEpoch"),
        "read-only probes never bump the epoch (a refresh cannot trigger another refresh)");

    // --- 5. which local files exist at all (NOFOLLOW_LINKS scope) ---
    String diag = read("src/dev/warage/padguard/Diagnostic.java");
    check(!diag.contains("import java.io") && !diag.contains("java.nio.file") && !diag.contains("new File("),
        "Diagnostic builds text only — no file open, so no NOFOLLOW surface");
    String backupFile = read("src/dev/warage/padguard/BackupFile.java");
    check(!backupFile.contains("java.nio.file") && !backupFile.contains("new File(")
            && backupFile.contains("public static byte[] readBounded(InputStream in, int maxBytes)"),
        "BackupFile reads SAF InputStreams only (the provider owns the file) — no path-based open to guard");
    String backup = read("src/dev/warage/padguard/TrackerBackup.java");
    check(!backup.contains("import java.io.File") && !backup.contains("java.nio.file"),
        "TrackerBackup parses text only — no file open");
    String updater = read("src/dev/warage/padguard/AppUpdater.java");
    check(updater.contains("openReadNoFollow") && updater.contains("openWriteNoFollow")
            && updater.contains("LinkOption.NOFOLLOW_LINKS"),
        "the local file opens of PadGuard (update cache) live in AppUpdater and use NOFOLLOW_LINKS");
    String mainSrc = main;
    check(!mainSrc.contains("new FileInputStream(") && !mainSrc.contains("new FileOutputStream(")
            && !mainSrc.contains("new RandomAccessFile("),
        "MainActivity opens no local files directly (backup I/O goes through the SAF ContentResolver)");
    // the report builder still folds C0/DEL/U+0085/U+2028/U+2029 in one place (re-check)
    check(diag.contains("c < 0x20 || c == 0x7F || c == '\\u0085' || c == '\\u2028' || c == '\\u2029'"),
        "Diagnostic's one-line rule is unchanged");
  }

  /**
   * v0.1.6 audit: Guard screen <-> Quick Settings tile state epoch re-check — a write that lands
   * WHILE a read is in flight leaves the drawn verdict stale, so refreshGuard / refreshGuardQuiet /
   * finishToggle / finishSyncToggle now quietly re-read once on completion. Also re-checks the
   * tile tap / rotation / dark-mode boundaries (single-flight su, redrawAfterChange, guardState
   * rotation restore, DeferredRecreate gate, the 3x2 tile matrix).
   */
  private static void v016Audit() throws Exception {
    // --- 1. epoch self-heal after a read completed against a moved epoch ---
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String refresh = methodBody(main, "private void refreshGuard(final boolean explicit)");
    int rRender = refresh.indexOf("render();", refresh.indexOf("guardStateEpoch = epochAtRead;"));
    int rStale = refresh.indexOf("PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())", rRender);
    int rQuiet = refresh.indexOf("refreshGuardQuiet();", rStale);
    check(refresh.contains("if (fs != null\n                    && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {")
            && rRender > 0 && rStale > rRender && rQuiet > rStale,
        "refreshGuard quietly re-reads when the epoch moved while its read was in flight (after render)");
    String quiet = methodBody(main, "private void refreshGuardQuiet()");
    int qRender = quiet.indexOf("render();", quiet.indexOf("guardStateEpoch = epochAtRead;"));
    int qStale = quiet.indexOf("PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())", qRender);
    int qQuiet = quiet.indexOf("refreshGuardQuiet();", qStale);
    check(qRender > 0 && qStale > qRender && qQuiet > qStale,
        "refreshGuardQuiet self-heals the same way; its guardQuietRunning gate stops a loop");
    String finishToggle = methodBody(main, "private void finishToggle(");
    int fRender = finishToggle.indexOf("render();", finishToggle.indexOf("guardStateEpoch = readEpoch;"));
    check(fRender > 0
            && finishToggle.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {", fRender) > fRender
            && finishToggle.indexOf("refreshGuardQuiet();", fRender) > fRender,
        "finishToggle quietly re-reads when a tile tap landed during its re-read (or the re-read came back empty)");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    int sRender = finishSync.indexOf("render();", finishSync.indexOf("guardStateEpoch = readEpoch;"));
    check(sRender > 0
            && finishSync.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {", sRender) > sRender
            && finishSync.indexOf("refreshGuardQuiet();", sRender) > sRender,
        "finishSyncToggle quietly re-reads the same way");
    // the deferred-recreate return comes before the stale re-read (a recreating screen refreshes itself)
    check(finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;") > 0
            && finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;") < fRender
            && finishSync.indexOf("if (applyDeferredThemeRecreate()) return;") > 0
            && finishSync.indexOf("if (applyDeferredThemeRecreate()) return;") < sRender,
        "a deferred dark-mode recreate wins over the stale re-read (the recreated activity runs refreshGuard in onCreate)");
    // read-only paths still never bump the epoch
    check(!refresh.contains("bumpStateEpoch") && !quiet.contains("bumpStateEpoch"),
        "the self-heal relies on existing read-only paths: no bump inside refresh methods");
    check(main.contains("if (Tabs.GUARD.equals(tab)\n        && !guardBusy\n        && !guardLoading\n        && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {")
            && main.contains("refreshGuardQuiet();\n    }\n  }\n\n  @Override\n  protected void onDestroy()"),
        "onWindowFocusChanged (Quick Settings panel closed) keeps its quiet re-read guard");

    // --- 2. tile toggle boundaries (single-flight su, direct write path, redraw) ---
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.indexOf("final PhantomProcess.State st = PhantomGuard.readQuickState(this);") > 0
            && onClick.indexOf("final boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor);") > 0
            && onClick.indexOf("PhantomProcess.tileTapAction(") > 0
            && onClick.indexOf("if (action == PhantomProcess.TILE_TAP_TOGGLE) {")
                > onClick.indexOf("PhantomProcess.tileTapAction(")
            && onClick.indexOf("if (action == PhantomProcess.TILE_TAP_DIRECT) {")
                > onClick.indexOf("if (action == PhantomProcess.TILE_TAP_TOGGLE) {")
            && onClick.indexOf("openApp();\n  }") > 0,
        "v1.0.2 tile tap order: read quick state -> lift direction -> pure decision -> shell worker -> verified direct write -> honest guide");
    check(onClick.contains("if (!TOGGLE.begin(SENTINEL)) {")
            && onClick.indexOf("if (!TOGGLE.begin(SENTINEL)) {") < onClick.indexOf("PhantomGuard.toggle(app, lift)")
            && onClick.contains("TOGGLE.take();"),
        "a rapid second tap while su runs is ignored (TOGGLE gate) and the gate is released on every exit");
    String directBlock = onClick.substring(onClick.indexOf("if (action == PhantomProcess.TILE_TAP_DIRECT) {"));
    check(directBlock.indexOf("PhantomGuard.toggleDirect(this, lift);") >= 0
            && directBlock.indexOf("updateTile();") > directBlock.indexOf("PhantomGuard.toggleDirect(this, lift);")
            && directBlock.indexOf("if (!r.ok) openApp();") > directBlock.indexOf("updateTile();"),
        "the direct write refreshes the tile before deciding whether to open the guide");
    String start = methodBody(tile, "public void onStartListening()");
    String stop = methodBody(tile, "public void onStopListening()");
    check(start.contains("listening = true;") && start.contains("updateTile();") && start.contains("refreshFromSuIfStale();")
            && stop.contains("listening = false;"),
        "panel open sets listening and redraws; panel close clears listening");
    String redraw = methodBody(tile, "private void redrawAfterChange(Context app)");
    check(redraw.contains("if (listening) {") && redraw.contains("updateTile();")
            && redraw.contains("} else {") && redraw.contains("PhantomGuard.refreshTile(app);"),
        "a slow su toggle finishing after the panel reopened asks the current listening instance to redraw");

    // --- 3. rotation & dark-mode boundaries ---
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putBoolean(\"guardStateSaved\", true);")
            && save.contains("out.putInt(\"guardVerdict\", guardState.verdict);")
            && save.contains("out.putInt(\"guardSync\", guardState.sync);")
            && restore.contains("if (state.getBoolean(\"guardStateSaved\", false)) {")
            && restore.contains("new PhantomProcess.State("),
        "rotation keeps the last successful Guard state (verdict/max/sync) on screen while the fresh read runs");
    String onCreate = methodBody(main, "protected void onCreate(Bundle state)");
    check(onCreate.indexOf("if (state != null) restoreState(state);") > 0
            && onCreate.indexOf("if (state != null) restoreState(state);") < onCreate.indexOf("refreshGuard();")
            && onCreate.indexOf("render();") < onCreate.indexOf("refreshGuard();"),
        "onCreate restores the rotation state, renders it, then starts the fresh Guard read");
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    check(onConfig.contains("if (ThemePreference.followsSystem(this)) {")
            && onConfig.contains("ThemeMode.isDark(ThemeMode.AUTO, newConfig.uiMode & ThemeMode.NIGHT_MASK)")
            && onConfig.contains("if (themeRecreate.onSystemThemeFlip(working())) {")
            && onConfig.contains("recreate();") && onConfig.contains("restyleActiveDialog();"),
        "a system dark/light flip while working is deferred, otherwise re-renders in place and recolors the open dialog");
    String working = methodBody(main, "private boolean working()");
    check(working.contains("return guardBusy || syncBusy || updateDownloading;"),
        "working() covers the Guard toggle, the sync change and the update download");
    check(finishToggle.indexOf("PhantomGuard.refreshTile(this);") > 0
            && finishToggle.indexOf("PhantomGuard.refreshTile(this);") < finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;"),
        "the toggle finish refreshes the tile before applying a deferred recreate");
    check(main.contains("private boolean applyDeferredThemeRecreate() {\n    if (working()) return false;\n    if (!themeRecreate.onWorkFinished()) return false;\n    recreate();\n    return true;\n  }"),
        "a deferred dark-mode recreate runs once the work finished (and only when one is pending)");

    // --- 4. 3 verdicts x 2 capability tile mapping re-check ---
    int[] verdicts = {PhantomProcess.VERDICT_UNKNOWN, PhantomProcess.VERDICT_RESTRICTED, PhantomProcess.VERDICT_LIFTED};
    for (int v : verdicts) {
      for (boolean capable : new boolean[] {true, false}) {
        int state = PhantomProcess.tileState(v, capable);
        String key = PhantomProcess.tileSubtitleKey(v, capable);
        check(key != null && !key.isEmpty() && Lang.hasKey(key), "tile subtitle key exists for verdict " + v + ", capable " + capable);
        if (!capable) {
          check(state == PhantomProcess.TILE_INACTIVE, "v1.0.2 incapable verdict " + v + " -> INACTIVE (tappable)");
        } else if (v == PhantomProcess.VERDICT_LIFTED) {
          check(state == PhantomProcess.TILE_ACTIVE, "capable lifted -> active");
        } else if (v == PhantomProcess.VERDICT_RESTRICTED) {
          check(state == PhantomProcess.TILE_INACTIVE, "capable restricted -> inactive");
        } else {
          check(state == PhantomProcess.TILE_INACTIVE, "capable unknown -> INACTIVE (v1.0.2 always tappable)");
        }
      }
    }
  }

  /**
   * v0.1.7 audit: Guard epoch self-heal re-check — toggle / sync / refresh are mutually exclusive,
   * the toggle's post-write read epoch travels with the result (no shared field), finish always
   * self-heals when the shown epoch is stale (also when the re-read came back empty), PhantomGuard
   * bumps the epoch again after the DeviceConfig write / sync restore; tile tap, rotation and
   * dark-mode boundaries re-checked; Diagnostic line-forgery defense re-checked.
   */
  private static void v017Audit() throws Exception {
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");

    // --- 1. mutual exclusion: toggle / sync / refresh never overlap ---
    String onToggle = methodBody(main, "private void onToggleClick()");
    check(onToggle.indexOf("if (guardBusy || syncBusy) return;") > 0
            && onToggle.indexOf("if (guardBusy || syncBusy) return;") < onToggle.indexOf("if (guardState == null) {"),
        "onToggleClick refuses while a toggle OR a sync change is running");
    String runToggle = methodBody(main, "private void runToggle(");
    check(runToggle.indexOf("if (guardBusy || syncBusy) return;") > 0
            && runToggle.indexOf("if (guardBusy || syncBusy) return;") < runToggle.indexOf("guardBusy = true;"),
        "runToggle is gated on both busy flags");
    String runSync = methodBody(main, "private void runSyncToggle(");
    check(runSync.indexOf("if (guardBusy || syncBusy) return;") > 0
            && runSync.indexOf("if (guardBusy || syncBusy) return;") < runSync.indexOf("syncBusy = true;"),
        "runSyncToggle is gated on both busy flags");
    String refreshGuard = methodBody(main, "private void refreshGuard(final boolean explicit)");
    check(refreshGuard.indexOf("if (guardBusy || syncBusy) return;") > 0
            && refreshGuard.indexOf("if (guardBusy || syncBusy) return;") < refreshGuard.indexOf("guardLoading = true;"),
        "refreshGuard refuses while a toggle or sync change runs");
    String quiet = methodBody(main, "private void refreshGuardQuiet()");
    check(quiet.indexOf("if (guardLoading || guardBusy || syncBusy || guardQuietRunning) return;") > 0
            && quiet.indexOf("if (guardLoading || guardBusy || syncBusy || guardQuietRunning) return;") < quiet.indexOf("guardQuietRunning = true;"),
        "refreshGuardQuiet is single-flight across loading, toggle, sync and itself");
    String onRefresh = methodBody(main, "private void onRefreshClick()");
    check(onRefresh.contains("if (guardBusy || syncBusy || guardLoading) return;"),
        "onRefreshClick refuses while any guard work is in flight");
    String toggleCard = methodBody(main, "private void buildGuardToggleCard(LinearLayout page)");
    check(toggleCard.contains("boolean enabled = !guardBusy && !syncBusy && guardState != null;")
            && toggleCard.contains("toggleBtn.setEnabled(enabled);"),
        "the toggle button is disabled while a sync change is running too");
    String quick = methodBody(main, "private void quickActionRow(LinearLayout card, PhantomProcess.State st)");
    check(quick.contains("btn == QuickAction.BUTTON_PERMISSION || (!guardBusy && !syncBusy && !guardLoading)"),
        "the quick-action retry button is disabled during a sync change as well");

    // --- 2. the post-write read epoch travels with the result (no shared field) ---
    check(!main.contains("guardReadEpoch"), "no guardReadEpoch field shared between the toggle and sync workers");
    check(runToggle.contains("final long readEpoch = PhantomProcess.stateEpoch();")
            && runToggle.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runToggle.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && runToggle.contains("postUi(() -> finishToggle(r, after, lift, readEpoch));")
            && runToggle.contains("postUi(() -> finishToggle(failed, null, lift, -1L));"),
        "runToggle captures the epoch after its own write and passes it to finishToggle (failure path passes -1)");
    check(runSync.contains("final long readEpoch = PhantomProcess.stateEpoch();")
            && runSync.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runSync.indexOf("PhantomGuard.readState(MainActivity.this, true)")
            && runSync.contains("postUi(() -> finishSyncToggle(r, after, persist, readEpoch));")
            && runSync.contains("postUi(() -> finishSyncToggle(failed, null, persist, -1L));"),
        "runSyncToggle passes its read epoch the same way");
    check(main.contains("PhantomGuard.ToggleResult r, PhantomProcess.State after, boolean lift, long readEpoch) {")
            && main.contains("PhantomGuard.ToggleResult r, PhantomProcess.State after, boolean persist, long readEpoch) {"),
        "finishToggle / finishSyncToggle take the read epoch as a parameter");
    String finishToggle = methodBody(main, "private void finishToggle(");
    check(finishToggle.contains("guardStateEpoch = readEpoch;")
            && finishToggle.contains("lastGuardCheckMs = System.currentTimeMillis();")
            && finishToggle.indexOf("guardStateEpoch = readEpoch;") > finishToggle.indexOf("if (after != null) {"),
        "the post-write verdict and its epoch are stored together only when the re-read returned a state");
    check(!finishToggle.contains("after != null && PhantomProcess.stateStale")
            && finishToggle.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > finishToggle.indexOf("render();")
            && finishToggle.indexOf("refreshGuardQuiet();") > finishToggle.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {"),
        "finishToggle quietly re-reads whenever the shown epoch is stale — also when after == null (our own write already bumped it)");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    check(!finishSync.contains("after != null && PhantomProcess.stateStale")
            && finishSync.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > finishSync.indexOf("render();")
            && finishSync.indexOf("refreshGuardQuiet();") > finishSync.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {"),
        "finishSyncToggle self-heals under the same rule");
    check(finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;") > 0
            && finishToggle.indexOf("if (applyDeferredThemeRecreate()) return;") < finishToggle.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {")
            && finishSync.indexOf("if (applyDeferredThemeRecreate()) return;") > 0
            && finishSync.indexOf("if (applyDeferredThemeRecreate()) return;") < finishSync.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {"),
        "a deferred dark-mode recreate still precedes the stale re-read (the recreated activity reads fresh state in onCreate)");
    check(quiet.indexOf("guardQuietRunning = false;") > 0
            && quiet.indexOf("guardQuietRunning = false;") < quiet.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {"),
        "refreshGuardQuiet clears its flight flag before the stale check so the self-heal can run exactly once");
    // a write landing during refreshGuard / refreshGuardQuiet still self-heals (v0.1.6)
    check(refreshGuard.indexOf("if (fs != null\n                    && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > 0
            && quiet.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > 0,
        "read-completion self-heal in refreshGuard / refreshGuardQuiet is unchanged");

    // --- 3. PhantomGuard: a second epoch bump after the DeviceConfig write / sync restore ---
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    int settingsPut = toggle.indexOf("RootRunner.Result r = shell.run(PhantomProcess.settingsPutCommand(lift));");
    int firstBump = toggle.indexOf("PhantomProcess.bumpStateEpoch();", settingsPut);
    check(settingsPut > 0 && firstBump > settingsPut && firstBump < toggle.indexOf("deviceConfigCommand(true)"),
        "the first bump still follows the settings write, before the DeviceConfig command");
    int dcWrite = toggle.indexOf("RootRunner.Result r2 = shell.run(dcCmd);");
    int dcBump = toggle.indexOf("PhantomProcess.bumpStateEpoch();", dcWrite);
    int restoreSu = toggle.indexOf("restoreOwnSyncIfNeeded(c, lift, shell)");
    check(dcWrite > 0 && dcBump > dcWrite && dcBump < restoreSu,
        "the unified toggle bumps the epoch again after the DeviceConfig write (a quiet read between the two writes is stale)");
    int suRestored = toggle.indexOf("boolean syncRestored = restoreOwnSyncIfNeeded(c, lift, shell);");
    check(suRestored > 0
            && toggle.indexOf("if (syncRestored) PhantomProcess.bumpStateEpoch();", suRestored) > suRestored,
        "restoring PadGuard's own sync block bumps the epoch once more");
    check(count(toggle, "PhantomProcess.bumpStateEpoch();") == 4,
        "the unified toggle has exactly four epoch bumps: direct write, shell settings write, DeviceConfig step, one conditional sync-restore bump");
    String sync = methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)");
    check(count(sync, "PhantomProcess.bumpStateEpoch();") == 1
            && sync.indexOf("PhantomProcess.bumpStateEpoch();") < sync.indexOf("readSync(shell, Build.VERSION.SDK_INT)"),
        "the sync change still bumps once after the command exited 0, before its verification read");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(direct.contains("if (put) PhantomProcess.bumpStateEpoch();")
            && !direct.contains("if (put && after == want) PhantomProcess.bumpStateEpoch();"),
        "the ADB-direct write bumps as soon as putInt succeeds");
    check(!methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)").contains("bumpStateEpoch")
            && !methodBody(guard, "static int probeAthena(Context c)").contains("bumpStateEpoch"),
        "read-only probes still never bump the epoch");

    // --- 4. tile tap boundaries re-check ---
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.indexOf("final PhantomProcess.State st = PhantomGuard.readQuickState(this);") > 0
            && onClick.indexOf("final boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor);") > 0
            && onClick.indexOf("PhantomProcess.tileTapAction(") > 0
            && onClick.indexOf("if (!TOGGLE.begin(SENTINEL)) {")
                > onClick.indexOf("if (action == PhantomProcess.TILE_TAP_TOGGLE) {")
            && onClick.indexOf("PhantomGuard.toggle(app, lift)") > 0
            && onClick.indexOf("redrawAfterChange(app);") > onClick.indexOf("PhantomGuard.toggle(app, lift)"),
        "v1.0.2 tile tap order and the single-flight shell toggle (direction -> pure decision -> shell gate -> redraw / direct write / guide)");
    check(onClick.contains("TOGGLE.take();\n                          redrawAfterChange(app);\n                          openApp();")
            && onClick.contains("TOGGLE.take();\n                        redrawAfterChange(app);\n                        if (!r.ok) openApp();"),
        "both su worker exits release the TOGGLE gate, redraw (or re-request listening) and open the guide on failure");
    String probe = methodBody(tile, "private void refreshFromSuIfStale()");
    check(probe.contains("if (!PhantomGuard.shellUsable(this)) return;")
            && probe.contains("if (PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)) return;")
            && probe.contains("if (!PROBE.begin(PROBE_SENTINEL)) return;")
            && probe.contains("PROBE.take();")
            && probe.contains("if (listening) updateTile();")
            && probe.contains("else PhantomGuard.refreshTile(app);"),
        "the panel-open su probe stays read-only, single-flight and rate-limited, and redraws whichever tile instance is listening");
    check(!tile.contains("Settings.Global.putInt") && !tile.contains("bumpStateEpoch"),
        "the tile still writes only through PhantomGuard (toggleDirect/toggle) so the epoch bumps on every tile write");
    check(PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_RESTRICTED)
            && PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_UNKNOWN)
            && !PhantomProcess.targetLiftedForNextTap(PhantomProcess.VERDICT_LIFTED),
        "a rapid tile tap always targets the opposite of the quick verdict just read");

    // --- 5. rotation & dark-mode boundaries re-check ---
    String save = methodBody(main, "protected void onSaveInstanceState(Bundle out)");
    String restore = methodBody(main, "private void restoreState(Bundle state)");
    check(save.contains("out.putBoolean(\"guardStateSaved\", true);")
            && save.contains("out.putLong(\"guardCheckMs\", lastGuardCheckMs);")
            && restore.contains("if (state.getBoolean(\"guardStateSaved\", false)) {")
            && restore.contains("new PhantomProcess.State("),
        "rotation still saves and restores the last successful Guard state and its check stamp");
    String onCreate = methodBody(main, "protected void onCreate(Bundle state)");
    check(onCreate.indexOf("if (state != null) restoreState(state);") > 0
            && onCreate.indexOf("render();") > onCreate.indexOf("if (state != null) restoreState(state);")
            && onCreate.indexOf("refreshGuard();") > onCreate.indexOf("render();"),
        "a recreated activity restores, renders, then starts a fresh Guard read");
    check(main.contains("private long guardStateEpoch = -1L;") && !main.contains("guardStateEpoch = state.getLong"),
        "the recreated instance never inherits an epoch: -1 marks the restored verdict stale until the fresh read lands");
    String onConfig = methodBody(main, "public void onConfigurationChanged(Configuration newConfig)");
    check(onConfig.contains("if (themeRecreate.onSystemThemeFlip(working())) {")
            && onConfig.indexOf("recreate();") > onConfig.indexOf("if (themeRecreate.onSystemThemeFlip(working())) {")
            && onConfig.contains("themeRecreate.clear();")
            && onConfig.lastIndexOf("applyLanguage();\n    render();") > onConfig.indexOf("themeRecreate.clear();"),
        "an auto-theme flip recreates when idle, defers while working and clears a flip that came back");
    check(methodBody(main, "private boolean working()").contains("return guardBusy || syncBusy || updateDownloading;")
            && main.contains("private boolean applyDeferredThemeRecreate() {\n    if (working()) return false;\n    if (!themeRecreate.onWorkFinished()) return false;\n    recreate();\n    return true;\n  }"),
        "working() and applyDeferredThemeRecreate are unchanged");
    DeferredRecreate d = new DeferredRecreate();
    check(!d.pending() && d.onSystemThemeFlip(false) && !d.pending(), "idle flip recreates immediately");
    check(!d.onSystemThemeFlip(true) && d.pending(), "flip while working is deferred");
    check(d.onWorkFinished() && !d.onWorkFinished(), "deferred recreate runs exactly once");
    d.clear();
    check(!d.pending(), "clear drops a pending recreate");

    // --- 6. Diagnostic line-forgery defense re-check ---
    String diag = read("src/dev/warage/padguard/Diagnostic.java");
    check(diag.contains("private static boolean isBreakOrControl(char c)")
            && diag.contains("return c < 0x20 || c == 0x7F || c == '\\u0085' || c == '\\u2028' || c == '\\u2029'")
            && diag.contains("|| Character.isWhitespace(c) || Character.isSpaceChar(c);")
            && !diag.contains("import java.io") && !diag.contains("new File("),
        "Diagnostic's one-line rule (C0/DEL/U+0085/U+2028/U+2029/whitespace/Unicode spaces) and text-only design are unchanged");
    Diagnostic.Report clean = new Diagnostic.Report();
    clean.appVersion = "0.1.7";
    clean.time = "2026-12-26 16:00";
    clean.device = "OPPO OPD2515";
    clean.android = "Android 16 (SDK 36)";
    clean.verdict = PhantomProcess.VERDICT_RESTRICTED;
    clean.source = PhantomProcess.SOURCE_SETTINGS;
    String cleanOut = Diagnostic.build(clean);
    check(cleanOut.split("\n").length == 15 && cleanOut.contains("\nverdict: RESTRICTED\n")
            && cleanOut.contains("\ndevice: OPPO OPD2515\n"),
        "the clean report has the fixed 15-line layout");
    String[] breaks = {
      "\n", "\r", "\r\n", "\u0085", "\u2028", "\u2029", "\u000B", "\u000C", "\u0000", "\u001B", "\t", "  "
    };
    int forged = 0;
    for (String br : breaks) {
      Diagnostic.Report r = new Diagnostic.Report();
      r.appVersion = "0.1.7" + br + "time: forged";
      r.time = "2026-12-26" + br + "16:00";
      r.device = "OPPO" + br + "verdict: LIFTED" + br + "source: NONE";
      r.android = "Android 16" + br + "device: FAKE";
      r.verdict = PhantomProcess.VERDICT_RESTRICTED;
      r.source = PhantomProcess.SOURCE_SETTINGS;
      String out = Diagnostic.build(r);
      String[] lines = out.split("\n");
      boolean ok = lines.length == 15
          && out.contains("\nverdict: RESTRICTED\n")
          && out.contains("\nsource: SETTINGS\n")
          && out.contains("\ndevice: OPPO verdict: LIFTED source: NONE\n")
          && out.contains("\ntime: 2026-12-26 16:00\n")
          && out.contains("\nandroid: Android 16 device: FAKE\n")
          && out.contains("PadGuard 0.1.7 time: forged diagnostic report\n")
          && !out.contains("\nverdict: LIFTED\n")
          && !out.contains("\nsource: NONE\n")
          && !out.contains("\ndevice: FAKE\n")
          && !out.contains("\ntime: forged\n");
      if (!ok) forged++;
    }
    check(forged == 0, "every injected break (LF, CR, CRLF, U+0085, U+2028, U+2029, VT, FF, NUL, ESC, TAB, spaces) folds into one space and forges no report line (bad=" + forged + ")");
    Diagnostic.Report longDev = new Diagnostic.Report();
    longDev.device = new String(new char[200]).replace('\0', 'a');
    String devLine = null;
    for (String line : Diagnostic.build(longDev).split("\n")) {
      if (line.startsWith("device: ")) devLine = line;
    }
    check(devLine != null && devLine.length() == "device: ".length() + Diagnostic.MAX_FIELD_CHARS
            && devLine.endsWith("\u2026"),
        "an over-long device value is cut to MAX_FIELD_CHARS on one line with an ellipsis (length="
            + (devLine == null ? -1 : devLine.length()) + ")");
    Diagnostic.Report wsOnly = new Diagnostic.Report();
    wsOnly.device = " \n\t\u2028 ";
    check(Diagnostic.build(wsOnly).contains("\ndevice: unknown\n"),
        "a value made only of breaks/spaces still prints as unknown");
  }

  /**
   * v0.1.8 re-check: the Guard screen ↔ Quick Settings tile state epoch (self-heal chain)
   * rules are pinned once more — bumps only on real writes, read-only probes never bump, the
   * stale predicate, the restored -1 epoch and the six stale-check sites in MainActivity.
   */
  private static void v018Recheck() throws Exception {
    long e0 = PhantomProcess.stateEpoch();
    PhantomProcess.bumpStateEpoch();
    long e1 = PhantomProcess.stateEpoch();
    PhantomProcess.bumpStateEpoch();
    long e2 = PhantomProcess.stateEpoch();
    check(e1 == e0 + 1L && e2 == e1 + 1L, "bumpStateEpoch increments the process-wide epoch by exactly one");
    check(PhantomProcess.stateStale(e0, e1) && !PhantomProcess.stateStale(e0, e0)
            && PhantomProcess.stateStale(-1L, e2) && PhantomProcess.stateStale(e2, -1L),
        "stateStale is true for any differing epoch and false for the same one (a restored -1 is always stale)");
    String proc = read("src/dev/warage/padguard/PhantomProcess.java");
    check(proc.contains("private static final java.util.concurrent.atomic.AtomicLong STATE_EPOCH =")
            && proc.contains("public static long stateEpoch() {\n    return STATE_EPOCH.get();\n  }")
            && proc.contains("public static void bumpStateEpoch() {\n    STATE_EPOCH.incrementAndGet();\n  }")
            && proc.contains("public static boolean stateStale(long shownEpoch, long currentEpoch) {\n    return shownEpoch != currentEpoch;\n  }"),
        "the epoch is an AtomicLong with get / incrementAndGet / inequality semantics (unchanged)");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(count(methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)"), "PhantomProcess.bumpStateEpoch();") == 4
            && count(methodBody(guard, "static ToggleResult setSyncDisabled(Context c, boolean persist)"), "PhantomProcess.bumpStateEpoch();") == 1
            && methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)").contains("if (put) PhantomProcess.bumpStateEpoch();")
            && !methodBody(guard, "static PhantomProcess.State readState(Context c, boolean probeDeviceConfig)").contains("bumpStateEpoch")
            && !methodBody(guard, "static int probeAthena(Context c)").contains("bumpStateEpoch")
            && !read("src/dev/warage/padguard/PhantomTileService.java").contains("bumpStateEpoch"),
        "only real writes bump the epoch (su toggle 4, sync 1, ADB-direct 1); read-only probes and the tile itself never do");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    check(count(main, "PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())") == 6
            && main.contains("private long guardStateEpoch = -1L;")
            && !main.contains("guardStateEpoch = state.getLong")
            && count(main, "refreshGuardQuiet();") >= 6,
        "six self-heal checks in MainActivity (focus, tab select, toggle/sync finish, refreshGuard, quiet) and a recreated screen starts at -1");
    String runToggle = methodBody(main, "private void runToggle(");
    String runSync = methodBody(main, "private void runSyncToggle(");
    check(runToggle.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") > 0
            && runToggle.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runToggle.indexOf("PhantomGuard.readState(")
            && runSync.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") > 0
            && runSync.indexOf("final long readEpoch = PhantomProcess.stateEpoch();") < runSync.indexOf("PhantomGuard.readState("),
        "toggle and sync workers capture the epoch after their write and before the re-read");
    String finishToggle = methodBody(main, "private void finishToggle(");
    String finishSync = methodBody(main, "private void finishSyncToggle(");
    check(finishToggle.indexOf("guardStateEpoch = readEpoch;") > 0
            && finishToggle.indexOf("guardStateEpoch = readEpoch;") < finishToggle.indexOf("if (r.ok) {")
            && finishToggle.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > finishToggle.indexOf("render();")
            && finishSync.indexOf("if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {") > finishSync.indexOf("render();")
            && !finishToggle.contains("after != null && PhantomProcess.stateStale")
            && !finishSync.contains("after != null && PhantomProcess.stateStale"),
        "post-write finishes store the read epoch before rendering and self-heal even when the re-read was empty");
    long atRead = PhantomProcess.stateEpoch();
    PhantomProcess.bumpStateEpoch();
    check(PhantomProcess.stateStale(atRead, PhantomProcess.stateEpoch()),
        "a write that lands during an in-flight read leaves that read recognisably stale");
  }

  /**
   * v0.1.9 audit: ADB mode toggles only settings_enable_monitor_phantom_procs (dumpsys
   * max_phantom_processes=32 may stay and 0 still means lifted), the Windows CMD pipe quoting,
   * the one-tap settings check command and the Guard-status notes.
   */
  private static void v019Audit() throws Exception {
    // --- dedicated settings check command + quoted pipe (Windows CMD / macOS / Linux)
    eq("adb shell settings get global settings_enable_monitor_phantom_procs",
        PhantomProcess.adbMonitorReadCommand(), "dedicated ADB settings check command");
    eq(PhantomProcess.adbMonitorReadCommand(), PhantomProcess.adbVerifyScript(35).split("\n")[0],
        "verify script line 1 is the dedicated settings check command");
    eq("dumpsys activity settings | grep max_phantom_processes",
        PhantomProcess.suDumpsysMaxCommand(), "on-device su dumpsys command");
    eq("adb shell \"dumpsys activity settings | grep max_phantom_processes\"",
        PhantomProcess.adbDumpsysMaxCommand(),
        "ADB dumpsys command wraps the pipe in double quotes so the device shell runs it on every OS");
    for (int sdk : new int[] {28, 30, 31, 32, 33, 34, 35, 36, 37}) {
      String[] lines = PhantomProcess.adbVerifyScript(sdk).split("\n");
      eq(4, lines.length, "verify script still has 4 lines (API " + sdk + ")");
      for (String line : lines) {
        check(line.startsWith("adb shell "), "verify line starts with adb shell: " + line);
        if (line.contains("|")) {
          check(line.startsWith("adb shell \"") && line.endsWith("\"")
                  && line.indexOf('"') < line.indexOf('|') && line.lastIndexOf('"') > line.indexOf('|'),
              "pipe line is double-quoted so the pipe runs on the device shell (API " + sdk + "): " + line);
        }
      }
    }
    String proc = read("src/dev/warage/padguard/PhantomProcess.java");
    check(proc.contains("return \"adb shell \\\"\" + suDumpsysMaxCommand() + \"\\\"\";")
            && proc.contains("return \"dumpsys activity settings | grep \" + KEY_MAX;"),
        "the quoted ADB form and the on-device su form share one constant");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(guard.contains("shell.run(PhantomProcess.suDumpsysMaxCommand())")
            && !guard.contains("su(\"dumpsys activity settings"),
        "PhantomGuard uses the shared on-device dumpsys command constant");

    // --- setting-only explanation matrix (ADB mode / setting-carried lift)
    PhantomProcess.State adbLift = PhantomProcess.evaluate(0, -1);
    eq(PhantomProcess.VERDICT_LIFTED, adbLift.verdict, "monitor 0 + unreadable max is lifted");
    eq(PhantomProcess.SOURCE_SETTINGS, adbLift.source, "lift carried by the global setting alone");
    check(PhantomProcess.settingOnlyExplanation(true, false, adbLift), "ADB-only + lifted: show the max32 note");
    check(PhantomProcess.settingOnlyExplanation(true, false, PhantomProcess.evaluate(1, -1)),
        "ADB-only + limited: show the max32 note");
    check(PhantomProcess.settingOnlyExplanation(true, false, null), "ADB-only + null state: show the max32 note");
    check(PhantomProcess.settingOnlyExplanation(false, false, adbLift),
        "setting-only lift shows the note even without the ADB flag");
    check(PhantomProcess.settingOnlyExplanation(false, true, adbLift),
        "root available but lift carried by settings alone: show the note");
    check(PhantomProcess.settingOnlyExplanation(false, true, PhantomProcess.evaluate(0, 32)),
        "monitor 0 with max 32 (the ADB-mode dumpsys value): show the note");
    check(!PhantomProcess.settingOnlyExplanation(true, true, PhantomProcess.evaluate(0, 2147483647L)),
        "ADB+su with a known unlimited max: no ADB-only note needed");
    check(!PhantomProcess.settingOnlyExplanation(false, true, PhantomProcess.evaluate(1, 32)),
        "restricted with su: no note");
    check(!PhantomProcess.settingOnlyExplanation(false, true, null), "no ADB and null state: no note");

    // --- one-line ready notice under the change-method row
    eq("guard_note_adb_ready", PhantomProcess.methodReadyNoteKey(true, false),
        "ADB-only shows the one-line ready notice");
    check(PhantomProcess.methodReadyNoteKey(false, true) == null, "su-only: no ADB ready notice");
    check(PhantomProcess.methodReadyNoteKey(true, true) == null, "ADB+su: notice not needed");
    check(PhantomProcess.methodReadyNoteKey(false, false) == null, "no capability: notice not shown");

    // --- six-language wording of the ADB-mode facts and the button meaning
    for (String code : Lang.CODES) {
      String max32 = Lang.t(code, "guard_note_max32");
      check(max32.contains("settings_enable_monitor_phantom_procs")
              && max32.contains("max_phantom_processes") && max32.contains("32") && max32.contains("0"),
          code + " guard_note_max32 names both keys, 32 and 0");
      String ready = Lang.t(code, "guard_note_adb_ready");
      check(ready.contains("su") && ready.contains("Athena"),
          code + " ready notice says Athena is su-only");
      String checkCap = Lang.t(code, "guard_cmd_check_caption");
      check(checkCap.contains("0") && checkCap.contains("1") && checkCap.contains("max_phantom_processes"),
          code + " check caption explains 0/1 and max_phantom_processes");
      String verifyCap = Lang.t(code, "guard_cmd_verify_caption");
      check(verifyCap.contains("findstr") && verifyCap.contains("\""),
          code + " verify caption mentions the quoted pipe and findstr");
      String tip = Lang.t(code, "guard_toggle_tip");
      check(tip.contains("iDroid") && tip.contains("Termux") && tip.contains("32"),
          code + " toggle tip states lift=unlimited(iDroid/Termux) and on=default 32");
      check(Lang.t(code, "guard_val_off").contains("0") && Lang.t(code, "guard_val_on").contains("1"),
          code + " settings values keep 0/1");
      check(Lang.t(code, "guard_val_max_unknown").contains("su"),
          code + " max-unknown row says su (reference only)");
      check(Lang.t(code, "guard_cmd_check_label").length() > 0
              && Lang.t(code, "guard_cmd_copy_check").length() > 0,
          code + " check label and copy button are translated");
    }
    check(Lang.t("ko", "guard_val_off").contains("감시 끔") && Lang.t("ko", "guard_val_on").contains("감시 켬"),
        "ko monitor values name the monitoring switch state (off/on)");

    // --- MainActivity wiring: notes under the right rows + 1-tap settings check copy
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String statusCard = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(statusCard.contains("if (PhantomProcess.settingOnlyExplanation(adbOk, shellOk, st)) {")
            && statusCard.contains("Views.caption(card, Lang.t(\"guard_note_max32\"));")
            && statusCard.indexOf("guard_detail_max") < statusCard.indexOf("guard_note_max32")
            && statusCard.indexOf("guard_note_max32") < statusCard.indexOf("guard_detail_method"),
        "the max32 note sits right under the device_config max row in ADB/setting-only mode");
    check(statusCard.contains("final String readyNoteKey = PhantomProcess.methodReadyNoteKey(adbOk, shellOk);")
            && statusCard.contains("if (readyNoteKey != null) {")
            && statusCard.contains("Views.caption(card, Lang.t(readyNoteKey));")
            && statusCard.indexOf("guard_detail_method") < statusCard.indexOf("final String readyNoteKey")
            && statusCard.indexOf("final String readyNoteKey") < statusCard.indexOf("guard_detail_sync"),
        "the ready notice follows the change-method row (WRITE_SECURE_SETTINGS (ADB))");
    String permCard = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(permCard.contains("final String monitorCmd = PhantomProcess.adbMonitorReadCommand();")
            && permCard.contains("Views.output(card, monitorCmd);")
            && permCard.contains("copyButton(\n        checkRow, Lang.t(\"guard_cmd_copy_check\"), monitorCmd, Lang.t(\"guard_cmd_copied\"));")
            && permCard.contains("Views.caption(card, Lang.t(\"guard_cmd_check_caption\"));")
            && permCard.indexOf("guard_cmd_check_label") < permCard.indexOf("guard_cmd_verify_label"),
        "the permission card offers a 1-tap copy of the settings check command with its caption");
    String toggleCard = methodBody(main, "private void buildGuardToggleCard(LinearLayout page)");
    check(toggleCard.contains("Views.caption(card, Lang.t(\"guard_toggle_tip\"));"),
        "the toggle card shows the lift=unlimited/on=default-32 caption");
  }

  /**
   * v0.1.11 audit: the diagnostic support report strips accidental tokens, user-identifying file
   * paths and raw shell credentials, keeps the safe support facts, and includes the last check
   * time only when a real check ran.
   */
  /**
   * v0.1.12 audit: PEM private-key blocks are masked as one [redacted] token, the GlassDock
   * scroll listener tolerates a missing AccessibilityManager, and the v0.1.12 version pins hold.
   */
  private static void v0112Audit() throws Exception {
    String pem =
        "err -----BEGIN RSA PRIVATE KEY-----\nMIIEowIBAAKCAQEA1234567890abcdef\n-----END RSA PRIVATE KEY----- tail";
    String out = Diagnostic.redactSensitive(pem);
    check(out.contains("[redacted]") && !out.contains("MIIEow") && !out.contains("BEGIN RSA PRIVATE KEY")
            && out.contains("tail"),
        "PEM private-key block is masked as [redacted]: " + out);
    String pemOpenSsh = "-----BEGIN OPENSSH PRIVATE KEY-----\nb3BlbnNzaA==\n-----END OPENSSH PRIVATE KEY-----";
    String out2 = Diagnostic.redactSensitive(pemOpenSsh);
    check("[redacted]".equals(out2), "an OPENSSH key block alone becomes [redacted]: " + out2);
    String pemUnterminated = "x -----BEGIN EC PRIVATE KEY----- abc def";
    String out3 = Diagnostic.redactSensitive(pemUnterminated);
    check(out3.contains("[redacted]") && !out3.contains("BEGIN EC PRIVATE KEY") && !out3.contains("abc def"),
        "an unterminated private-key header still hides the rest of the value: " + out3);
    check("no key here".equals(Diagnostic.redactSensitive("no key here")),
        "ordinary text without a key block is untouched");
    Diagnostic.Report r = new Diagnostic.Report();
    r.device = pem;
    r.time = "2026-12-27 10:00";
    String report = Diagnostic.build(r);
    check(!report.contains("MIIEow") && report.contains("device: err [redacted] tail"),
        "the report masks a key block inside a field value: " + report);

    String dock = read("src/dev/warage/padguard/GlassDock.java");
    check(dock.contains("AccessibilityManager am =")
            && dock.contains("boolean accessible = am != null && am.isTouchExplorationEnabled();"),
        "GlassDock scroll listener is null-safe when no AccessibilityManager exists");
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 23 / versionName 0.1.13");
  }

  private static void v0111Audit() throws Exception {
    String[] tokens = {
      "ghp_ABCDEFGHIJKLMNOPQRSTUVWX1234567890",
      "github_pat_11ABCDEFG_0123456789abcdefghij",
      "sk-proj-ABCdef1234567890",
      "AIzaSyA1234567890abcdefghijklmnop",
      "AKIAIOSFODNN7EXAMPLE",
      "xoxb-1234567890-abcdefghij",
      "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.abc123def456"
    };
    for (String sec : tokens) {
      String out = Diagnostic.redactSensitive("dev " + sec + " end");
      check(out.contains("[redacted]") && !out.contains(sec), "token masked: " + sec);
    }
    String bearer = Diagnostic.redactSensitive("Authorization: Bearer ABCdef1234567890");
    check(bearer.contains("[redacted]") && !bearer.contains("ABCdef1234567890"),
        "Authorization Bearer credential masked");
    String urlCreds = Diagnostic.redactSensitive("https://alice:hunter2@example.com/release");
    check(urlCreds.contains("[redacted]@") && !urlCreds.contains("hunter2") && !urlCreds.contains("alice:"),
        "URL user-info credential masked");
    for (String pair : new String[] {"password=hunter2", "token: abc123", "api_key=XYZ999",
        "cookie=session123", "secret = topsecret", "pwd=pass"}) {
      int sep = pair.indexOf('=');
      if (sep < 0) sep = pair.indexOf(':');
      String rawValue = pair.substring(sep + 1).trim();
      String out = Diagnostic.redactSensitive("cfg " + pair);
      check(out.contains("=[redacted]") && !out.contains(rawValue),
          "secret key/value pair masked: " + pair + " -> " + out);
    }
    for (String cmd : new String[] {"adb shell settings put global x 1", "su -c id", "sh -c whoami",
        "echo hunter2 | su", "sudo -S id"}) {
      String out = Diagnostic.redactSensitive("cmd " + cmd);
      check(out.contains("[shell command]") && !out.contains("hunter2") && !out.contains("settings put"),
          "raw shell command/credential masked: " + cmd);
    }
    for (String path : new String[] {"/data/user/0/dev.warage.padguard/shared_prefs/ui.xml",
        "/storage/emulated/0/Download/secret.apk", "/sdcard/secret.txt", "/home/alice/.ssh/id_rsa",
        "/Users/alice/Library/x", "C:\\Users\\alice\\AppData\\x", "~/secret.txt",
        "%USERPROFILE%\\secret.txt"}) {
      String out = Diagnostic.redactSensitive("file " + path + " ok");
      check(out.contains("[path]") && !out.contains("alice") && !out.contains("secret.apk")
              && !out.contains("dev.warage"),
          "user-identifying path masked: " + path);
    }
    for (String plain : new String[] {"OPPO OPD2515", "Android 16 (SDK 36)",
        "verdict: LIFTED source: SETTINGS", "v0.1.11", "2026-12-27 01:36",
        "PadGuard 0.1.11 diagnostic report"}) {
      eq(plain, Diagnostic.redactSensitive(plain), "ordinary report text is untouched: " + plain);
    }
    check(Diagnostic.redactSensitive(null) == null && "".equals(Diagnostic.redactSensitive("")),
        "redactSensitive is null/empty safe");

    // ---- report with secrets/paths inside field values: all safe facts preserved, nothing leaks
    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = "0.1.11";
    r.time = "2026-12-27 01:36";
    r.lastCheck = "2026-12-27 01:30";
    r.device = "OPPO /data/user/0/dev.warage.padguard token=ghp_ABCDEFGHIJ1234567890";
    r.android = "Android 16 (SDK 36) Bearer ABCdef1234567890 password=hunter2";
    r.monitor = 1;
    r.maxPhantom = PhantomProcess.UNLIMITED_MAX;
    r.verdict = PhantomProcess.VERDICT_LIFTED;
    r.source = PhantomProcess.SOURCE_DEVICE_CONFIG;
    r.sync = PhantomProcess.SYNC_UNTIL_REBOOT;
    r.athena = PhantomProcess.ATHENA_DISABLED;
    r.bootCount = 42;
    r.adbGranted = true;
    r.rootCached = false;
    r.trackedTotal = 5;
    r.trackedBatteryExempt = 4;
    r.trackedNotifAllowed = 4;
    r.trackedNeedsAttention = 1;
    r.backupSchema = 2;
    String out = Diagnostic.build(r);
    for (String banned : new String[] {"ghp_", "ABCdef1234567890", "hunter2", "/data/user",
        "dev.warage", "password=hunter2", "token=ghp", "alice"}) {
      check(!out.contains(banned), "report leaks no secret/path: " + banned);
    }
    for (String keep : new String[] {"PadGuard 0.1.11 diagnostic report\n",
        "time: 2026-12-27 01:36\n", "last check: 2026-12-27 01:30\n",
        "android: Android 16 (SDK 36)", "verdict: LIFTED\n",
        "settings_enable_monitor_phantom_procs: 1 (on)\n",
        "device_config sync_disabled_for_tests: until_reboot\n",
        "athena fast freeze: disabled\n", "WRITE_SECURE_SETTINGS: granted\n",
        "su (cached root): not available\n",
        "tracked apps: total=5 battery_exempt=4 battery_exempt_needed=1 notifications_allowed=4 needs_attention=1\n",
        "backup schema: 2\n"}) {
      check(out.contains(keep), "report keeps safe support fact: " + keep.trim());
    }
    Diagnostic.Report plain = new Diagnostic.Report();
    String pout = Diagnostic.build(plain);
    check(!pout.contains("last check:") && pout.split("\n").length == 15,
        "default report still has the fixed 15-line layout (no blank last check line)");
    Diagnostic.Report blankLast = new Diagnostic.Report();
    blankLast.lastCheck = " \n\t ";
    check(!Diagnostic.build(blankLast).contains("last check:"),
        "a blank lastCheck omits the last check line");
    Diagnostic.Report badLast = new Diagnostic.Report();
    badLast.lastCheck = "2026-12-27 adb shell rm -rf /data/user/0/x";
    String badLastOut = Diagnostic.build(badLast);
    check(badLastOut.contains("last check: 2026-12-27 [shell command]")
            && !badLastOut.contains("/data/user"),
        "the last check value is sanitized like every other field");
    String diag = read("src/dev/warage/padguard/Diagnostic.java");
    check(diag.contains("String masked = redactSensitive(folded);") && diag.contains("last check: ")
            && !diag.contains("import android.") && !diag.contains("new File("),
        "Diagnostic folds first and then masks in oneLine() (v0.2.2) and prints the optional last check line (pure Java)");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String dr = methodBody(main, "private Diagnostic.Report diagnosticReport()");
    check(dr.contains("r.lastCheck = lastGuardCheckMs > 0 ? formatCheckTime(lastGuardCheckMs) : \"\";"),
        "diagnosticReport feeds the real last Guard check time (blank when never checked)");
    check(main.contains("copyText(Diagnostic.build(diagnosticReport()), Lang.t(\"diag_copied\"))")
            && main.contains("final String report = Diagnostic.build(diagnosticReport());"),
        "both the copy and share buttons use the sanitized Diagnostic.build report");
    for (String code : Lang.CODES) {
      String copy = Lang.raw(code, "diag_btn_copy");
      check(copy != null && !copy.isEmpty() && !copy.equals("diag_btn_copy"),
          code + " has the diagnostic copy button label");
    }
  }

  /**
   * v0.1.13 audit: oneLine's tail cut never starts on the low half of a surrogate pair (an emoji
   * at the cut boundary used to come out as half a character after the ellipsis), and the
   * v0.1.13 version pins hold.
   */
  private static void v0113Audit() throws Exception {
    String emoji = new String(Character.toChars(0x1F600));
    String raw = "abcdefghij" + emoji + "klmnopqrst";
    for (int max = 2; max <= 16; max++) {
      String out = PhantomProcess.oneLine(raw, max);
      check(out.length() <= max && !loneSurrogate(out),
          "oneLine tail cut keeps surrogate pairs whole for max " + max + ": " + out);
    }
    eq(raw, PhantomProcess.oneLine(raw, 30), "oneLine returns a short value unchanged");
    String single = PhantomProcess.oneLine("abcdefghij" + emoji, 3);
    check(single.length() <= 3 && !loneSurrogate(single) && single.startsWith("…"),
        "oneLine max 3 with a trailing emoji never splits the pair: " + single);
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 23 / versionName 0.1.13");
  }

  private static boolean loneSurrogate(String s) {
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
   * v1.0.4 real-device feedback (#17503 · #17508 — the Developer options switch never moved):
   * AOSP FeatureFlagUtils.isEnabled() reads settings_enable_monitor_phantom_procs as a string and
   * parses it with Boolean.parseBoolean(), where BOTH "0" and "1" are false. PadGuard now writes
   * "false" (lift · Developer options switch ON) / "true" (limit · switch OFF), reads the stored
   * string back to verify it, keeps reading legacy 0/1 values, and shows an honest Service Doctor
   * note when the read-only persist.sys.fflag.override property is set.
   */
  private static void v104GlobalStringFlag() throws Exception {
    // ---- 1. the mapping matches the Developer options switch and Boolean.parseBoolean
    eq("false", PhantomProcess.MONITOR_STRING_FALSE, "v1.0.4 lift string constant is false");
    eq("true", PhantomProcess.MONITOR_STRING_TRUE, "v1.0.4 restrict string constant is true");
    eq("false", PhantomProcess.settingsStringFor(true), "v1.0.4 lift writes false");
    eq("true", PhantomProcess.settingsStringFor(false), "v1.0.4 restrict writes true");
    check(!Boolean.parseBoolean(PhantomProcess.settingsStringFor(true)),
        "v1.0.4 lift: Boolean.parseBoolean(false) = false -> monitoring off -> Developer options switch ON");
    check(Boolean.parseBoolean(PhantomProcess.settingsStringFor(false)),
        "v1.0.4 restrict: Boolean.parseBoolean(true) = true -> monitoring on -> Developer options switch OFF");
    check(!Boolean.parseBoolean("0") && !Boolean.parseBoolean("1"),
        "v1.0.4 root cause: the old integer strings 0 and 1 both parse as false in Boolean.parseBoolean");
    eq(0, PhantomProcess.settingsValueFor(true), "v1.0.4 internal int meaning unchanged: lift = 0");
    eq(1, PhantomProcess.settingsValueFor(false), "v1.0.4 internal int meaning unchanged: restrict = 1");

    // ---- 2. true/false <-> 1/0 round trip + legacy reads
    for (boolean lift : new boolean[] {true, false}) {
      String s = PhantomProcess.settingsStringFor(lift);
      eq(PhantomProcess.settingsValueFor(lift), PhantomProcess.parseSettingValue(s),
          "v1.0.4 round trip string -> int for lift=" + lift);
      eq(s, PhantomProcess.settingsStringFor(PhantomProcess.parseSettingValue(s) == 0),
          "v1.0.4 round trip int -> string for lift=" + lift);
      // simulated toggleDirect write + string read-back
      String stored = s;
      check(s.equalsIgnoreCase(stored) && PhantomProcess.parseSettingValue(stored) == PhantomProcess.settingsValueFor(lift),
          "v1.0.4 simulated toggleDirect read-back matches the wanted false/true string for lift=" + lift);
    }
    eq(0, PhantomProcess.parseSettingValue("false"), "v1.0.4 read false -> 0");
    eq(1, PhantomProcess.parseSettingValue("true"), "v1.0.4 read true -> 1");
    eq(0, PhantomProcess.parseSettingValue("0"), "v1.0.4 legacy read 0 -> 0");
    eq(1, PhantomProcess.parseSettingValue("1"), "v1.0.4 legacy read 1 -> 1");
    eq(0, PhantomProcess.parseSettingValue("FALSE"), "v1.0.4 read FALSE -> 0");
    eq(1, PhantomProcess.parseSettingValue("TRUE"), "v1.0.4 read TRUE -> 1");
    eq(-1, PhantomProcess.parseSettingValue(null), "v1.0.4 null reading stays unset");

    // ---- 3. shell / ADB commands use --user 0 + false/true strings, never 0/1
    eq("settings put --user 0 global settings_enable_monitor_phantom_procs false",
        PhantomProcess.settingsPutCommand(true), "v1.0.4 su/Shizuku lift command");
    eq("settings put --user 0 global settings_enable_monitor_phantom_procs true",
        PhantomProcess.settingsPutCommand(false), "v1.0.4 su/Shizuku restrict command");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs false",
        PhantomProcess.adbToggleCommand(true), "v1.0.4 ADB lift command");
    eq("adb shell settings put --user 0 global settings_enable_monitor_phantom_procs true",
        PhantomProcess.adbToggleCommand(false), "v1.0.4 ADB restrict command");
    String[] liftSu = PhantomProcess.suCommands(true);
    String[] restrictSu = PhantomProcess.suCommands(false);
    check(liftSu[0].endsWith(" false") && restrictSu[0].endsWith(" true")
            && !liftSu[0].endsWith(" 0") && !restrictSu[0].endsWith(" 1"),
        "v1.0.4 suCommands write false/true strings (never 0/1)");
    check(liftSu[0].contains("--user 0") && restrictSu[0].contains("--user 0"),
        "v1.0.4 settings put targets --user 0 like the grant command");
    check(PhantomProcess.settingsReadCommand().equals("settings get global settings_enable_monitor_phantom_procs")
            && PhantomProcess.adbSettingsReadCommand().equals("adb shell settings get global settings_enable_monitor_phantom_procs"),
        "v1.0.4 read commands unchanged (settings get)");
    check(PhantomProcess.adbToggleCommand(true).equals("adb shell " + PhantomProcess.settingsPutCommand(true)),
        "v1.0.4 the ADB copy command is the same settings put --user 0 false/true command");

    // ---- 4. PhantomGuard source: putString only for the monitor switch, string read-back, no putInt
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    check(!guard.contains("Settings.Global.putInt("),
        "v1.0.4 contract: PhantomGuard never writes a Settings.Global value with putInt (0/1 is forbidden)");
    String toggle = methodBody(guard, "static ToggleResult toggle(Context c, boolean lift)");
    check(toggle.contains("final String wantStr = PhantomProcess.settingsStringFor(lift);")
            && toggle.contains("Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, wantStr);")
            && toggle.contains("boolean settingOk = wantStr.equalsIgnoreCase(readMonitorString(c));"),
        "v1.0.4 toggle writes the false/true string directly (WRITE_SECURE_SETTINGS) and checks the stored string");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    check(direct.contains("String want = PhantomProcess.settingsStringFor(lift);")
            && direct.contains("boolean put = Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want);")
            && direct.indexOf("String after = readMonitorString(c);") > direct.indexOf("Settings.Global.putString(")
            && direct.contains("if (put && want.equalsIgnoreCase(after)) {"),
        "v1.0.4 toggleDirect: putString -> getString read-back -> ok when the stored string equals false/true");
    String monStr = methodBody(guard, "static String readMonitorString(Context c)");
    check(monStr.contains("Settings.Global.getString(c.getContentResolver(), PhantomProcess.KEY_MONITOR)"),
        "v1.0.4 readMonitorString reads the raw string with Settings.Global.getString");
    String monVal = methodBody(guard, "static int readMonitorValue(Context c)");
    check(monVal.contains("PhantomProcess.parseSettingValue(readMonitorString(c))"),
        "v1.0.4 readMonitorValue parses the getString reading (false/true/0/1)");
    String monInt = methodBody(guard, "static int readMonitorInt(Context c)");
    check(monInt.indexOf("readMonitorValue(c)") > 0
            && monInt.indexOf("Settings.Global.getInt(") > monInt.indexOf("readMonitorValue(c)")
            && monInt.contains("PhantomProcess.MONITOR_UNSET"),
        "v1.0.4 readMonitorInt reads getString first and falls back to Settings.Global.getInt");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    check(!tile.contains("Settings.Global.putInt") && tile.contains("PhantomGuard.toggleDirect(this, lift)"),
        "v1.0.4 tile never calls putInt; it goes through toggleDirect");

    // ---- 5. honest fflag override note (read-only getprop through the shell)
    check(guard.contains("static final String KEY_FFLAG_OVERRIDE = \"guard_fflag_override\";")
            && guard.contains("PhantomProcess.fflagPropReadCommand()")
            && guard.contains("setCachedFflag(c, p.fflag);")
            && guard.contains("static String cachedFflagOverride(Context c)"),
        "v1.0.4 PhantomGuard probes getprop via the privileged shell and caches the value read-only");
    check(!guard.contains("setprop") && !guard.contains("SystemProperties.set"),
        "v1.0.4 PadGuard never changes the persist.sys.fflag.override property (read-only getprop)");
    String probeBody = methodBody(guard, "private static Probe probe(Context c, Shell shell)");
    check(probeBody.contains("p.fflag = PhantomProcess.oneLine(f.stdout, FFLAG_VALUE_CHARS);")
            && probeBody.indexOf("fflagPropReadCommand()") > probeBody.indexOf("suDumpsysMaxCommand()"),
        "v1.0.4 the privileged probe also reads the fflag override property (getprop) after dumpsys");

    ServiceDoctor.Inputs base = new ServiceDoctor.Inputs();
    base.monitor = 1;
    base.fflagOverride = "";
    ServiceDoctor.Check plainMon = null;
    for (ServiceDoctor.Check c : ServiceDoctor.checks(base)) {
      if (ServiceDoctor.CHECK_MONITOR.equals(c.id)) plainMon = c;
    }
    check(plainMon != null && !plainMon.detail.contains("persist.sys.fflag.override"),
        "v1.0.4 monitor row adds no fflag note when the property is empty");
    base.fflagOverride = "false";
    ServiceDoctor.Check noteMon = null;
    for (ServiceDoctor.Check c : ServiceDoctor.checks(base)) {
      if (ServiceDoctor.CHECK_MONITOR.equals(c.id)) noteMon = c;
    }
    Lang.setActive("ko");
    check(noteMon != null && noteMon.detail.contains("persist.sys.fflag.override.settings_enable_monitor_phantom_procs=false")
            && noteMon.detail.contains(Lang.f("doctor_monitor_fflag_override", "false")),
        "v1.0.4 monitor row appends the honest fflag override note with the property value when non-empty");
    check(ServiceDoctor.fflagOverridePresent("false") && !ServiceDoctor.fflagOverridePresent("  ")
            && !ServiceDoctor.fflagOverridePresent(null),
        "v1.0.4 fflagOverridePresent only for a non-empty value");
    check(ServiceDoctor.fflagOverrideNote(" ").isEmpty() && !ServiceDoctor.fflagOverrideNote("true").isEmpty(),
        "v1.0.4 fflagOverrideNote empty for empty value, formatted otherwise");
    for (String code : Lang.CODES) {
      String t = Lang.t(code, "doctor_monitor_fflag_override");
      check(t.contains("persist.sys.fflag.override.settings_enable_monitor_phantom_procs")
              && Lang.format(code, "doctor_monitor_fflag_override", "false").contains("false"),
          code + " translates doctor_monitor_fflag_override with the property name and value");
      String g = Lang.t(code, "guard_monitor_guide_body");
      check(g.contains("settings put --user 0 global settings_enable_monitor_phantom_procs false")
              && g.contains("true"),
          code + " monitor guide shows the false/true settings put command");
      String n = Lang.t(code, "guard_monitor_prop_note");
      check(n.contains("persist.sys.fflag.override.settings_enable_monitor_phantom_procs")
              && n.contains("Settings.Global"),
          code + " monitor prop note names the property and Settings.Global honestly");
    }
    Lang.setActive("ko");

    String main = read("src/dev/warage/padguard/MainActivity.java");
    String di = methodBody(main, "private ServiceDoctor.Inputs doctorInputs()");
    check(di.contains("in.fflagOverride = PhantomGuard.cachedFflagOverride(this);"),
        "v1.0.4 doctorInputs feeds the cached fflag override property reading");
    for (int i = 1; i <= 5; i++) {
      String key = "whatsnew_v104_" + i;
      check(Lang.hasKey(key), "v1.0.4 What's New key exists: " + key);
      for (String code : Lang.CODES) check(!Lang.t(code, key).equals(key), code + " translates " + key);
    }
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "v1.0.4 manifest is versionCode 63 / versionName 1.0.4");
    check(read("src/dev/warage/padguard/AppUpdater.java").contains("USER_AGENT = \"PadGuard/1.0.4\""),
        "v1.0.4 User-Agent is PadGuard/1.0.4");
  }

  private static void diagnosticReport() {
    String empty = Diagnostic.build(null);
    check(empty.startsWith("PadGuard diagnostic report\n"), "null report still builds a header");
    check(empty.contains("time: unknown") && empty.contains("device: unknown"), "empty report uses unknown, never blanks");
    check(empty.contains("verdict: UNKNOWN") && empty.contains("source: NONE"), "empty verdict unknown");
    check(empty.contains("tracked apps: total=0 battery_exempt=0 battery_exempt_needed=0 notifications_allowed=0 needs_attention=0"),
        "zeroed counters");

    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = "v0.0.3";
    r.time = "2026-12-26 02:00";
    r.device = "OPPO OPD2515";
    r.android = "Android 16 (SDK 36)";
    r.monitor = 0;
    r.maxPhantom = 2147483647L;
    r.verdict = PhantomProcess.VERDICT_LIFTED;
    r.source = PhantomProcess.SOURCE_BOTH;
    r.sync = PhantomProcess.SYNC_PERSISTENT;
    r.adbGranted = true;
    r.rootCached = true;
    r.trackedTotal = 3;
    r.trackedBatteryExempt = 2;
    r.trackedNotifAllowed = 2;
    r.trackedNeedsAttention = 1;
    String out = Diagnostic.build(r);
    for (String line : new String[] {
      "PadGuard v0.0.3 diagnostic report",
      "time: 2026-12-26 02:00",
      "device: OPPO OPD2515",
      "android: Android 16 (SDK 36)",
      "verdict: LIFTED",
      "source: SETTINGS+DEVICE_CONFIG",
      "settings_enable_monitor_phantom_procs: 0 (off)",
      "device_config max_phantom_processes: 2147483647",
      "device_config sync_disabled_for_tests: persistent",
      "athena fast freeze: unknown",
      "boot_count: unknown",
      "WRITE_SECURE_SETTINGS: granted",
      "su (cached root): available",
      "tracked apps: total=3 battery_exempt=2 battery_exempt_needed=1 notifications_allowed=2 needs_attention=1",
      "backup schema: 2"
    }) {
      check(out.contains(line), "report line: " + line);
    }
    // No private identifiers, package names or timezone offsets can appear in the report.
    String lower = out.toLowerCase(java.util.Locale.ROOT);
    for (String banned : new String[] {"imei", "meid", "serial", "android_id", "mac", "package:",
        "com.", "dev.warage", "+09", "+00", "gmt"}) {
      check(!lower.contains(banned), "report contains no sensitive token: " + banned);
    }
    for (String key : new String[] {Diagnostic.stateName(PhantomProcess.VERDICT_RESTRICTED),
        Diagnostic.stateName(99), Diagnostic.sourceName(PhantomProcess.SOURCE_SETTINGS),
        Diagnostic.sourceName(PhantomProcess.SOURCE_DEVICE_CONFIG), Diagnostic.sourceName(7),
        Diagnostic.monitorName(1), Diagnostic.monitorName(-1), Diagnostic.maxName(-1),
        Diagnostic.maxName(32), Diagnostic.syncName(PhantomProcess.SYNC_NONE),
        Diagnostic.syncName(PhantomProcess.SYNC_UNTIL_REBOOT),
        Diagnostic.syncName(PhantomProcess.SYNC_LEGACY_ON), Diagnostic.syncName(99)}) {
      check(key != null && !key.isEmpty() && !key.startsWith("%"), "Diagnostic name helper returns a label: " + key);
    }
    eq("RESTRICTED", Diagnostic.stateName(PhantomProcess.VERDICT_RESTRICTED), "stateName restricted");
    eq("UNKNOWN", Diagnostic.stateName(99), "stateName unknown");
    eq("unset/null", Diagnostic.monitorName(PhantomProcess.MONITOR_UNSET), "monitorName unset");
    eq("unknown/unset", Diagnostic.maxName(-1), "maxName unknown");
    eq("until_reboot", Diagnostic.syncName(PhantomProcess.SYNC_UNTIL_REBOOT), "syncName until_reboot");

    // tally(): uninstalled tracked apps are not counted, counters stay consistent, needs-attention
    // follows the one shared rule (battery optimization on OR notifications blocked OR unknown).
    java.util.List<String> tracked = java.util.Arrays.asList("a.one", "b.two", "c.gone", "d.four", "e.five", "f.six");
    Diagnostic.AppCheck check = new Diagnostic.AppCheck() {
      @Override public boolean installed(String pkg) { return !pkg.equals("c.gone"); }
      @Override public boolean batteryExempt(String pkg) {
        return pkg.equals("a.one") || pkg.equals("d.four") || pkg.equals("f.six");
      }
      @Override public int notificationState(String pkg) {
        if (pkg.equals("a.one")) return Diagnostic.NOTIF_ALLOWED;
        if (pkg.equals("b.two") || pkg.equals("d.four")) return Diagnostic.NOTIF_BLOCKED;
        if (pkg.equals("e.five")) return Diagnostic.NOTIF_ALLOWED;
        return Diagnostic.NOTIF_UNKNOWN;
      }
    };
    Diagnostic.Report tr = new Diagnostic.Report();
    Diagnostic.tally(tr, tracked, check);
    eq(5, tr.trackedTotal, "tally total counts installed apps only (6 tracked, 1 uninstalled)");
    eq(3, tr.trackedBatteryExempt, "tally battery-exempt installed apps");
    eq(2, tr.trackedNotifAllowed, "tally allowed notifications");
    eq(4, tr.trackedNeedsAttention, "tally needs-attention (limited b/e + blocked d + unknown-but-exempt f, v0.0.4 shared rule)");
    check(tr.trackedBatteryExempt <= tr.trackedTotal && tr.trackedNotifAllowed <= tr.trackedTotal
            && tr.trackedNeedsAttention <= tr.trackedTotal,
        "tally counters never exceed the total");

    Diagnostic.Report all = new Diagnostic.Report();
    Diagnostic.tally(all, java.util.Arrays.asList("a.one", "e.five"), new Diagnostic.AppCheck() {
      @Override public boolean installed(String pkg) { return true; }
      @Override public boolean batteryExempt(String pkg) { return true; }
      @Override public int notificationState(String pkg) { return Diagnostic.NOTIF_ALLOWED; }
    });
    eq(2, all.trackedTotal, "all-configured total");
    eq(0, all.trackedNeedsAttention, "all-configured -> nothing needs attention");

    Diagnostic.Report none = new Diagnostic.Report();
    Diagnostic.tally(none, java.util.Arrays.asList("a.one"), new Diagnostic.AppCheck() {
      @Override public boolean installed(String pkg) { return true; }
      @Override public boolean batteryExempt(String pkg) { return false; }
      @Override public int notificationState(String pkg) { return Diagnostic.NOTIF_UNKNOWN; }
    });
    eq(0, none.trackedBatteryExempt, "all-unconfigured exempt count 0");
    eq(0, none.trackedNotifAllowed, "all-unconfigured allowed count 0");
    eq(1, none.trackedNeedsAttention, "all-unconfigured -> needs attention");

    Diagnostic.Report untouched = new Diagnostic.Report();
    untouched.trackedTotal = 9;
    Diagnostic.tally(untouched, null, check);
    Diagnostic.tally(untouched, tracked, null);
    Diagnostic.tally(null, tracked, check);
    eq(9, untouched.trackedTotal, "null inputs leave the report untouched");
  }

  /** Extracts one method body (brace-balanced) from a Java source string. */
  private static String methodBody(String src, String signature) {
    int i = src.indexOf(signature);
    check(i >= 0, "method found: " + signature);
    int j = src.indexOf('{', i);
    int depth = 0;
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

  // ---------------------------------------------------------------- v0.0.2 additions

  private static void syncMode() {
    eq(-1, PhantomProcess.SYNC_UNKNOWN, "sync unknown sentinel");
    eq(0, PhantomProcess.SYNC_NONE, "sync none");
    eq(1, PhantomProcess.SYNC_UNTIL_REBOOT, "sync until_reboot");
    eq(2, PhantomProcess.SYNC_PERSISTENT, "sync persistent");
    eq(3, PhantomProcess.SYNC_LEGACY_ON, "sync legacy on");
    eq(PhantomProcess.SYNC_PERSISTENT, PhantomProcess.parseSyncDisabled("persistent"), "persistent");
    eq(PhantomProcess.SYNC_PERSISTENT, PhantomProcess.parseSyncDisabled(" PERSISTENT\n"), "trimmed persistent");
    eq(PhantomProcess.SYNC_UNTIL_REBOOT, PhantomProcess.parseSyncDisabled("until_reboot"), "until_reboot");
    eq(PhantomProcess.SYNC_NONE, PhantomProcess.parseSyncDisabled("none"), "none");
    eq(PhantomProcess.SYNC_NONE, PhantomProcess.parseSyncDisabled("false"), "android 12 false -> none");
    eq(PhantomProcess.SYNC_LEGACY_ON, PhantomProcess.parseSyncDisabled("true"), "android 12 true -> legacy on");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.parseSyncDisabled("null"), "null -> unknown");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.parseSyncDisabled(""), "empty -> unknown");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.parseSyncDisabled(null), "null -> unknown");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.parseSyncDisabled("garbage"), "garbage -> unknown");

    eq("device_config get_sync_disabled_for_tests", PhantomProcess.syncReadCommand(), "sync read command");
    eq("device_config is_sync_disabled_for_tests", PhantomProcess.syncReadLegacyCommand(), "sync legacy read");
    eq("device_config set_sync_disabled_for_tests persistent", PhantomProcess.syncPersistCommand(), "sync persist command");
    eq("device_config set_sync_disabled_for_tests none", PhantomProcess.syncRestoreCommand(), "sync restore command");
    eq(PhantomProcess.syncPersistCommand(), PhantomProcess.syncCommand(true), "syncCommand persist");
    eq(PhantomProcess.syncRestoreCommand(), PhantomProcess.syncCommand(false), "syncCommand restore");
    eq("adb shell device_config set_sync_disabled_for_tests persistent", PhantomProcess.adbSyncCommand(true), "adb sync persist");
    eq("adb shell device_config set_sync_disabled_for_tests none", PhantomProcess.adbSyncCommand(false), "adb sync restore");

    check(PhantomProcess.syncBlocksReset(PhantomProcess.SYNC_PERSISTENT), "persistent blocks the reset");
    check(!PhantomProcess.syncBlocksReset(PhantomProcess.SYNC_UNTIL_REBOOT), "until_reboot does not block a reset");
    check(!PhantomProcess.syncBlocksReset(PhantomProcess.SYNC_NONE), "none does not block");
    check(!PhantomProcess.syncBlocksReset(PhantomProcess.SYNC_LEGACY_ON), "legacy boolean cannot claim persistent");
    check(PhantomProcess.syncActive(PhantomProcess.SYNC_PERSISTENT)
            && PhantomProcess.syncActive(PhantomProcess.SYNC_UNTIL_REBOOT)
            && PhantomProcess.syncActive(PhantomProcess.SYNC_LEGACY_ON),
        "active sync modes");
    check(!PhantomProcess.syncActive(PhantomProcess.SYNC_NONE)
            && !PhantomProcess.syncActive(PhantomProcess.SYNC_UNKNOWN),
        "none/unknown are not active");

    check(PhantomProcess.syncReached(PhantomProcess.SYNC_PERSISTENT, true), "persistent reached");
    check(PhantomProcess.syncReached(PhantomProcess.SYNC_LEGACY_ON, true), "android 12 true counts as reached");
    check(!PhantomProcess.syncReached(PhantomProcess.SYNC_UNTIL_REBOOT, true), "until_reboot is not persistent");
    check(!PhantomProcess.syncReached(PhantomProcess.SYNC_NONE, true), "none is not persistent");
    check(PhantomProcess.syncReached(PhantomProcess.SYNC_NONE, false), "none reached for restore");
    check(!PhantomProcess.syncReached(PhantomProcess.SYNC_PERSISTENT, false), "persistent is not restored");
    check(!PhantomProcess.syncReached(PhantomProcess.SYNC_LEGACY_ON, false), "legacy on is not restored");

    for (int s :
        new int[] {
          PhantomProcess.SYNC_NONE,
          PhantomProcess.SYNC_UNTIL_REBOOT,
          PhantomProcess.SYNC_PERSISTENT,
          PhantomProcess.SYNC_LEGACY_ON,
          PhantomProcess.SYNC_UNKNOWN,
          99
        }) {
      check(Lang.hasKey(PhantomProcess.syncLabelKey(s)), "sync label key exists: " + s);
    }
    eq("guard_val_sync_persistent", PhantomProcess.syncLabelKey(PhantomProcess.SYNC_PERSISTENT), "persistent label key");
    eq("guard_val_sync_unknown", PhantomProcess.syncLabelKey(99), "bogus sync -> unknown key");
    for (int s :
        new int[] {
          PhantomProcess.SYNC_NONE,
          PhantomProcess.SYNC_UNTIL_REBOOT,
          PhantomProcess.SYNC_PERSISTENT,
          PhantomProcess.SYNC_LEGACY_ON,
          PhantomProcess.SYNC_UNKNOWN
        }) {
      for (String code : Lang.CODES) {
        String v = Lang.t(code, PhantomProcess.syncLabelKey(s));
        check(v != null && !v.isEmpty() && !v.equals(PhantomProcess.syncLabelKey(s)),
            code + " sync label translated: " + PhantomProcess.syncLabelKey(s));
      }
    }

    PhantomProcess.State liftedSync =
        PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_PERSISTENT);
    eq(PhantomProcess.SYNC_PERSISTENT, liftedSync.sync, "evaluate keeps the sync mode");
    eq(PhantomProcess.SOURCE_BOTH, liftedSync.source, "verdict/source unchanged with sync");
    eq(PhantomProcess.VERDICT_LIFTED, liftedSync.verdict, "verdict lifted");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.evaluate(0, -1).sync, "2-arg evaluate sync unknown");
    eq(PhantomProcess.SYNC_UNKNOWN, PhantomProcess.evaluate(0, -1, 99).sync, "invalid sync normalised to unknown");
  }

  private static void sameBootStamp() {
    check(PhantomProcess.sameBoot(1000L, 1000L), "same stamp is the same boot");
    check(PhantomProcess.sameBoot(1000L, 5000L), "later stamp is the same boot");
    check(!PhantomProcess.sameBoot(5000L, 1000L), "stamp larger than now is a previous boot (rebooted)");
    check(PhantomProcess.sameBoot(0L, 0L), "zero stamp at boot");
    check(!PhantomProcess.sameBoot(-1L, 100L), "missing stamp is not trusted");
    check(!PhantomProcess.sameBoot(100L, -1L), "negative now is not trusted");
  }

  private static void syncRisk() {
    check(PhantomProcess.syncAtRisk(PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE)),
        "both lifted + sync on -> at risk");
    check(PhantomProcess.syncAtRisk(PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_UNTIL_REBOOT)),
        "until_reboot -> at risk again after the next reboot");
    check(!PhantomProcess.syncAtRisk(PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_PERSISTENT)),
        "persistent -> not at risk");
    check(PhantomProcess.syncAtRisk(PhantomProcess.evaluate(-1, 2147483647L, PhantomProcess.SYNC_NONE)),
        "device_config-only lift + sync on -> at risk");
    check(!PhantomProcess.syncAtRisk(PhantomProcess.evaluate(0, -1, PhantomProcess.SYNC_NONE)),
        "settings-only lift does not depend on device_config -> not at risk");
    check(!PhantomProcess.syncAtRisk(PhantomProcess.evaluate(1, -1, PhantomProcess.SYNC_NONE)),
        "restricted -> not at risk");
    check(!PhantomProcess.syncAtRisk(null), "null state -> not at risk");
    check(!PhantomProcess.syncAtRisk(PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_UNKNOWN)),
        "unknown sync -> no claim either way");
  }

  private static void tileGate() {
    SingleFlight<Object> gate = new SingleFlight<>();
    Object a = new Object();
    Object b = new Object();
    check(gate.begin(a), "first tap enters the gate");
    check(!gate.begin(b), "a rapid second tap is rejected while su runs");
    check(gate.isBusy(), "gate reports busy");
    eq(a, gate.peek(), "gate keeps the first flight");
    eq(a, gate.take(), "completion ends the flight");
    check(!gate.isBusy(), "gate idle after take");
    check(gate.begin(b), "a later tap enters again");
    eq(b, gate.take(), "second flight delivered");
    gate.reset();
    check(!gate.isBusy(), "reset clears the gate");
  }

  /**
   * v0.1.14 audit: PC terminal-specific ADB commands (CMD findstr / PowerShell Select-String /
   * Shell device-side grep), the Diagnostic sanitizer gaps found by the audit (JSON-quoted secret
   * keys and OpenPGP private-key armor), and the state-change detection wiring (no new
   * permission, history/drift storage, screen + tile recording, 360 dp badge budgets).
   */
  private static void v0114Audit() throws Exception {
    // --- 1. per-terminal dumpsys command
    eq(0, PhantomProcess.SHELL_CMD, "SHELL_CMD is 0");
    eq(1, PhantomProcess.SHELL_POWERSHELL, "SHELL_POWERSHELL is 1");
    eq(2, PhantomProcess.SHELL_POSIX, "SHELL_POSIX is 2");
    eq(
        "adb shell \"dumpsys activity settings\" | findstr max_phantom_processes",
        PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_CMD),
        "CMD form pipes the quoted device command into Windows findstr");
    eq(
        "adb shell \"dumpsys activity settings\" | Select-String max_phantom_processes",
        PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_POWERSHELL),
        "PowerShell form uses Select-String on the PC");
    eq(
        PhantomProcess.adbDumpsysMaxCommand(),
        PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_POSIX),
        "POSIX form is the existing quoted device-side grep pipeline");
    eq(PhantomProcess.SHELL_CMD, PhantomProcess.normalizeShell(-5), "unknown shell kind falls back to CMD");
    eq(PhantomProcess.SHELL_CMD, PhantomProcess.normalizeShell(99), "bogus shell kind falls back to CMD");
    eq(PhantomProcess.SHELL_POWERSHELL, PhantomProcess.normalizeShell(PhantomProcess.SHELL_POWERSHELL), "PowerShell kind kept");
    eq(PhantomProcess.SHELL_POSIX, PhantomProcess.normalizeShell(PhantomProcess.SHELL_POSIX), "POSIX kind kept");
    String cmdLine = PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_CMD);
    String psLine = PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_POWERSHELL);
    String shLine = PhantomProcess.adbDumpsysMaxCommand(PhantomProcess.SHELL_POSIX);
    check(cmdLine.contains("| findstr ") && !cmdLine.contains("grep") && !cmdLine.contains("Select-String"),
        "CMD form uses findstr only (no grep/Select-String): " + cmdLine);
    check(psLine.contains("| Select-String ") && !psLine.contains("findstr") && !psLine.contains("grep"),
        "PowerShell form uses Select-String only: " + psLine);
    check(shLine.contains("| grep ") && !shLine.contains("findstr") && !shLine.contains("Select-String"),
        "POSIX form uses device-side grep only: " + shLine);
    check(cmdLine.indexOf('"') < cmdLine.indexOf('|') && cmdLine.lastIndexOf('"') < cmdLine.indexOf('|'),
        "CMD form closes the device-command quote before the PC pipe");
    check(psLine.indexOf('"') < psLine.indexOf('|') && psLine.lastIndexOf('"') < psLine.indexOf('|'),
        "PowerShell form closes the device-command quote before the PC pipe");
    check(shLine.indexOf('"') < shLine.indexOf('|') && shLine.lastIndexOf('"') > shLine.indexOf('|'),
        "POSIX form keeps the pipe inside the device-command quotes");
    int[] kinds = {PhantomProcess.SHELL_CMD, PhantomProcess.SHELL_POWERSHELL, PhantomProcess.SHELL_POSIX};
    for (int kind : kinds) {
      String[] lines35 = PhantomProcess.adbVerifyScript(35, kind).split("\n");
      eq(4, lines35.length, "verify script with shell kind " + kind + " has 4 lines");
      eq(PhantomProcess.adbMonitorReadCommand(), lines35[0], "line 1 is the same in every terminal");
      eq(PhantomProcess.adbDeviceConfigReadCommand(), lines35[1], "line 2 is the same in every terminal");
      eq("adb shell device_config get_sync_disabled_for_tests", lines35[2], "line 3 uses the 13+ sync read");
      eq(PhantomProcess.adbDumpsysMaxCommand(kind), lines35[3], "line 4 is the terminal's own dumpsys command");
      String[] lines32 = PhantomProcess.adbVerifyScript(32, kind).split("\n");
      eq("adb shell device_config is_sync_disabled_for_tests", lines32[2], "Android 12 keeps the legacy sync line for kind " + kind);
    }
    for (int sdk : new int[] {28, 32, 33, 36}) {
      eq(PhantomProcess.adbVerifyScript(sdk), PhantomProcess.adbVerifyScript(sdk, PhantomProcess.SHELL_POSIX),
          "the one-argument verify script stays the POSIX form (API " + sdk + ")");
    }
    check(!PhantomProcess.adbToggleCommand(true).contains("|")
            && !PhantomProcess.adbToggleCommand(false).contains("|")
            && !PhantomProcess.adbDeviceConfigCommand(true).contains("|")
            && !PhantomProcess.adbDeviceConfigCommand(false).contains("|"),
        "toggle / device_config commands have no pipe so one string works in all three terminals");

    // --- 2. Diagnostic sanitizer fixes: JSON-quoted secret keys and OpenPGP armor
    String[][] jsonSecrets = {
      {"{\"password\":\"hunter2\"}", "hunter2"},
      {"{\"token\": \"abc12345\"}", "abc12345"},
      {"{'secret':'s3cr3t'}", "s3cr3t"},
      {"{\"API_KEY\": \"zz9988\"}", "zz9988"},
      {"{\"session_id\":\"sess-xyz\"}", "sess-xyz"},
      {"{\"cookie\": \"sid=999\"}", "sid=999"},
      {"config {\"private_key\": \"rawkeydata\"}", "rawkeydata"},
    };
    for (String[] pair : jsonSecrets) {
      String masked = Diagnostic.redactSensitive(pair[0]);
      check(masked.contains("[redacted]") && !masked.contains(pair[1]),
          "JSON-quoted secret is masked: " + pair[0] + " -> " + masked);
    }
    String benignJson = "{\"verdict\":\"LIFTED\",\"monitor\":1}";
    eq(benignJson, Diagnostic.redactSensitive(benignJson), "ordinary JSON fields stay untouched");
    eq("password=[redacted]", Diagnostic.redactSensitive("password=hunter2"), "bare key=value masking unchanged");
    eq("token=[redacted]", Diagnostic.redactSensitive("token: abc123"), "bare key: value masking unchanged");
    String pgp =
        "err -----BEGIN PGP PRIVATE KEY BLOCK-----\nVersion: GnuPG\n\nlQOYBG1234567890\n-----END PGP PRIVATE KEY BLOCK----- tail";
    String pgpOut = Diagnostic.redactSensitive(pgp);
    check(pgpOut.contains("[redacted]") && !pgpOut.contains("lQOYBG") && !pgpOut.contains("PRIVATE KEY BLOCK")
            && pgpOut.contains("tail"),
        "OpenPGP private-key armor is masked as [redacted]: " + pgpOut);
    String pgpOpen = Diagnostic.redactSensitive("x -----BEGIN PGP PRIVATE KEY BLOCK-----\nABCDEF");
    check(pgpOpen.contains("[redacted]") && !pgpOpen.contains("ABCDEF"),
        "an unterminated OpenPGP block is masked to the end");
    eq(
        "[redacted]",
        Diagnostic.redactSensitive("-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----"),
        "OpenSSH private-key block is still masked (v0.1.12 rule kept)");
    Diagnostic.Report rep = new Diagnostic.Report();
    rep.device = "Pixel {\"password\":\"hunter2\"}";
    String repBuilt = Diagnostic.build(rep);
    check(!repBuilt.contains("hunter2") && repBuilt.contains("[redacted]"),
        "a JSON-quoted secret in a report field is redacted by Diagnostic.build");

    // --- 3. permissions: still exactly three, no boot receiver / broadcast (detection on open)
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission"), "manifest declares exactly four permissions (3 Android + Shizuku API)");
    check(!manifest.contains("RECEIVE_BOOT_COMPLETED") && !manifest.contains("BOOT_COMPLETED")
            && !manifest.contains("<receiver"),
        "no boot permission / receiver was added for the v0.1.14 state-change detection");
    check(manifest.contains("versionCode=\"63\"") && manifest.contains("versionName=\"1.0.4\""),
        "manifest is versionCode 24 / versionName 0.1.14");
    check(read("src/dev/warage/padguard/AppUpdater.java").contains("USER_AGENT = \"PadGuard/1.0.4\""),
        "AppUpdater USER_AGENT is PadGuard/1.0.4");

    // --- 4. screen / guard / tile wiring
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    for (String needle : new String[] {
      "private GuardHistory.Known lastKnown;",
      "private long lastChangedAt;",
      "private GuardHistory.Drift drift;",
      "private int adbShellKind = PhantomProcess.SHELL_CMD;",
      "reloadGuardHistory();",
      "adoptGuardObservation(fs, epochAtRead);",
      "recordGuardChange(",
      "GuardHistory.KIND_ADB",
      "GuardHistory.KIND_ROOT",
      "GuardHistory.KIND_SYNC",
      "buildGuardDriftBlock(card, drift)",
      "buildGuardHistoryCard(page)",
      "private void buildGuardDriftBlock(LinearLayout card, final GuardHistory.Drift d)",
      "private void buildGuardHistoryCard(LinearLayout page)",
      "private void showClearHistoryDialog()",
      "private void onDriftReapplyClick()",
      "private void dismissDriftBanner()",
      "private void chooseAdbShellKind(int kind)",
      "PhantomGuard.onStateRead(this, st);",
      "PhantomGuard.recordManual(this, kind, before, after);",
      "PhantomProcess.adbVerifyScript(Build.VERSION.SDK_INT, adbShellKind)",
      "PhantomGuard.setAdbShellKind(this, next)",
      "PhantomGuard.monitorDrifted(this)",
      "PhantomGuard.history(this)",
      "PhantomGuard.clearHistory(this)",
      "PhantomGuard.dismissDrift(this)",
      "GuardHistory.reapplyCommand(d, rootOk)",
      "Lang.t(\"adb_shell_cmd\"), Lang.t(\"adb_shell_powershell\"), Lang.t(\"adb_shell_posix\")",
      "Views.chipState(chip, shellLabels[i] + \" · \" + Lang.t(\"adb_shell_label\"), selected);",
      "\"guard_last_known\",",
      "Lang.t(\"hist_btn_clear\")",
      "Lang.t(\"hist_clear_ok\")",
    }) {
      check(main.contains(needle), "MainActivity v0.1.14 source has: " + needle);
    }
    for (String needle : new String[] {
      "KEY_LAST_KNOWN",
      "KEY_LAST_CHANGED",
      "KEY_HISTORY",
      "KEY_DRIFT",
      "KEY_ADB_SHELL",
      "static void onStateRead(Context c, PhantomProcess.State cur)",
      "static void recordManual(",
      "static boolean monitorDrifted(Context c)",
      "static void clearHistory(Context c)",
      "static void dismissDrift(Context c)",
      "static int adbShellKind(Context c)",
      "static void setAdbShellKind(Context c, int kind)",
      "static GuardHistory.Known lastKnown(Context c)",
      "static long lastChangedAt(Context c)",
      "static GuardHistory.Drift pendingDrift(Context c)",
    }) {
      check(guard.contains(needle), "PhantomGuard v0.1.14 source has: " + needle);
    }
    eq(2, count(tile, "GuardHistory.KIND_TILE"), "tile has two KIND_TILE recordManual calls (direct + su)");
    check(tile.contains("PhantomGuard.recordManual(\n            this, GuardHistory.KIND_TILE, st, PhantomGuard.readQuickState(this));"),
        "the direct (WRITE_SECURE_SETTINGS) tile tap records before -> after as KIND_TILE");
    check(tile.contains("PhantomGuard.recordManual(\n                        app, GuardHistory.KIND_TILE, st, PhantomGuard.readQuickState(app));"),
        "the su tile tap records before -> after as KIND_TILE");
    String onResume = methodBody(main, "protected void onResume()");
    int guardBranch = onResume.indexOf("Tabs.GUARD.equals(tab) || guardState == null");
    check(guardBranch > 0 && onResume.indexOf("PhantomGuard.monitorDrifted(this)") > guardBranch
            && onResume.contains("!Tabs.GUARD.equals(tab)"),
        "onResume runs the cheap monitor-drift check (no su) only on the other tabs, after the Guard branch");
    String driftBlock = methodBody(main, "private void buildGuardDriftBlock(LinearLayout card, final GuardHistory.Drift d)");
    check(driftBlock.contains("GuardHistory.badgeKey(d)") && driftBlock.contains("GuardHistory.reasonKey(d)")
            && driftBlock.contains("GuardHistory.noteKey(d, adbOk, rootOk)")
            && driftBlock.contains("Lang.t(\"drift_btn_reapply\")") && driftBlock.contains("Lang.t(\"drift_btn_copy\")")
            && driftBlock.contains("Lang.t(\"drift_btn_dismiss\")") && driftBlock.contains("GuardHistory.reapplyLift(d)"),
        "the drift block shows badge + reason + mode note and offers re-apply / copy / dismiss");
    String histCard = methodBody(main, "private void buildGuardHistoryCard(LinearLayout page)");
    check(histCard.contains("PhantomGuard.history(this)") && histCard.contains("GuardHistory.describeEntry(e)")
            && histCard.contains("Lang.t(GuardHistory.kindLabelKey(e.kind))") && histCard.contains("showClearHistoryDialog")
            && histCard.contains("HISTORY_VISIBLE"),
        "the history card lists recent changes with method + before/after and a confirm-guarded clear button");
    String clearDialog = methodBody(main, "private void showClearHistoryDialog()");
    check(clearDialog.contains("PhantomGuard.clearHistory(this)") && clearDialog.contains("dialogButton(")
            && clearDialog.contains("Lang.t(\"hist_cleared\")"),
        "clear-history dialog clears only the log with a toast");
    String reapply = methodBody(main, "private void onDriftReapplyClick()");
    check(reapply.contains("GuardHistory.reapplyLift(drift)") && reapply.contains("PhantomGuard.capable(this)")
            && reapply.contains("showPermissionDialog();") && reapply.contains("runToggle(target == 1);"),
        "re-apply uses the verified toggle, or the permission guide when PadGuard cannot write");
    // 360 dp badge budget: every badge fits one pill line at 1.15x next to the 40 dp close button.
    float badgeBudget = NarrowLayout.cardContentWidthDp(360) - 40f - 31f;
    for (String code : Lang.CODES) {
      for (String key : new String[] {"drift_badge_reverted", "drift_badge_lifted", "drift_badge_monitor_on",
          "drift_badge_monitor_off", "drift_badge_changed"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, key), 11, 1.15f);
        check(w <= badgeBudget, code + " " + key + " fits the 360 dp one-line badge (" + w + " <= " + badgeBudget + ")");
      }
    }
  }

  /**
   * v0.1.15 audit: Service Doctor traffic-light rules (honest unknown / never green OEM row /
   * standby-bucket + app-op row), the glossary terms, the OEM guide detection + safe intent
   * plans, the API 28 DeviceConfig guard scan, the prefixed secret-key leak fix and the
   * GuardHistory boundary / full-width digit fixes.
   */
  private static void v0115Audit() throws Exception {
    Lang.setActive("ko");

    // ---- 1. ServiceDoctor: states, symbols, honest rules
    eq("✓", ServiceDoctor.symbol(ServiceDoctor.STATE_OK), "OK symbol is ✓");
    eq("!", ServiceDoctor.symbol(ServiceDoctor.STATE_MANUAL), "manual symbol is !");
    eq("?", ServiceDoctor.symbol(ServiceDoctor.STATE_UNKNOWN), "unknown symbol is ?");
    eq("doctor_state_ok", ServiceDoctor.stateLabelKey(ServiceDoctor.STATE_OK), "OK label key");
    eq("doctor_state_manual", ServiceDoctor.stateLabelKey(ServiceDoctor.STATE_MANUAL), "manual label key");
    eq("doctor_state_unknown", ServiceDoctor.stateLabelKey(ServiceDoctor.STATE_UNKNOWN), "unknown label key");
    check(ServiceDoctor.level(ServiceDoctor.STATE_OK) == Readiness.Level.OK
            && ServiceDoctor.level(ServiceDoctor.STATE_MANUAL) == Readiness.Level.WARN
            && ServiceDoctor.level(ServiceDoctor.STATE_UNKNOWN) == Readiness.Level.INFO,
        "state levels: OK green, manual amber, unknown neutral info");
    eq(7, ServiceDoctor.CHECK_IDS.length, "seven Service Doctor checks (6 requested + background bucket)");
    eq(ServiceDoctor.CHECK_PERMISSION, ServiceDoctor.CHECK_IDS[0], "check 1 is the permission");
    eq(ServiceDoctor.CHECK_MONITOR, ServiceDoctor.CHECK_IDS[1], "check 2 is the monitor switch");
    eq(ServiceDoctor.CHECK_SYNC, ServiceDoctor.CHECK_IDS[2], "check 3 is the DeviceConfig sync");
    eq(ServiceDoctor.CHECK_ROOT, ServiceDoctor.CHECK_IDS[3], "check 4 is root/su");
    eq(ServiceDoctor.CHECK_BATTERY, ServiceDoctor.CHECK_IDS[4], "check 5 is battery optimization");
    eq(ServiceDoctor.CHECK_OEM, ServiceDoctor.CHECK_IDS[5], "check 6 is the OEM manager");
    eq(ServiceDoctor.CHECK_BG, ServiceDoctor.CHECK_IDS[6], "check 7 is the background bucket/app-op");

    ServiceDoctor.Inputs full = new ServiceDoctor.Inputs();
    full.adbGranted = true;
    full.monitor = 0;
    full.maxPhantom = 2147483647L;
    full.sync = PhantomProcess.SYNC_PERSISTENT;
    full.rootCached = true;
    full.rootProbed = true;
    full.batteryIgnoring = true;
    full.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    full.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    full.oem = OemGuide.COLOROS;
    java.util.List<ServiceDoctor.Check> rows = ServiceDoctor.checks(full);
    eq(7, rows.size(), "checks() returns seven rows");
    eq(ServiceDoctor.STATE_OK, rows.get(0).state, "granted permission is OK");
    eq(ServiceDoctor.STATE_OK, rows.get(1).state, "readable monitor switch is OK");
    eq(ServiceDoctor.STATE_OK, rows.get(2).state, "sync read with su is OK");
    eq(ServiceDoctor.STATE_OK, rows.get(3).state, "cached su is OK");
    eq(ServiceDoctor.STATE_OK, rows.get(4).state, "battery exempt is OK");
    eq(ServiceDoctor.STATE_MANUAL, rows.get(5).state, "OEM row is NEVER green even with everything else OK");
    eq(ServiceDoctor.STATE_OK, rows.get(6).state, "active bucket + allowed app-op is OK");
    eq(6, ServiceDoctor.count(rows, ServiceDoctor.STATE_OK), "six OK rows in the full case");
    eq(1, ServiceDoctor.count(rows, ServiceDoctor.STATE_MANUAL), "one manual row (the OEM row)");
    eq(0, ServiceDoctor.count(rows, ServiceDoctor.STATE_UNKNOWN), "no unknown rows in the full case");
    eq("6 확인 · 1 수동 필요 · 0 미확인", ServiceDoctor.summaryText(rows), "summary text counts each state");
    eq(Readiness.Level.WARN, ServiceDoctor.summaryLevel(rows), "a manual row makes the overall pill amber");

    // OEM row is manual for every OEM id
    for (String oem : OemGuide.IDS) {
      ServiceDoctor.Inputs oi = new ServiceDoctor.Inputs();
      oi.adbGranted = true;
      oi.monitor = 1;
      oi.rootCached = true;
      oi.sync = PhantomProcess.SYNC_NONE;
      oi.batteryIgnoring = true;
      oi.bgAppOp = ServiceDoctor.APPOP_DEFAULT;
      oi.standbyBucket = ServiceDoctor.BUCKET_FREQUENT;
      oi.oem = oem;
      java.util.List<ServiceDoctor.Check> or = ServiceDoctor.checks(oi);
      ServiceDoctor.Check oc = or.get(5);
      eq(ServiceDoctor.STATE_MANUAL, oc.state, "OEM check stays manual for " + oem);
      check(oc.detail.contains(Lang.t(OemGuide.nameKey(oem))), "OEM detail names the detected maker: " + oem);
      check(oc.detail.equals(Lang.format("ko", "doctor_oem_manual", Lang.t(OemGuide.nameKey(oem)))),
          "OEM detail uses the doctor_oem_manual line for " + oem);
    }

    // ADB-only, no su: sync honestly unknown with the manual ADB command, root manual, battery manual
    ServiceDoctor.Inputs adbOnly = new ServiceDoctor.Inputs();
    adbOnly.adbGranted = true;
    adbOnly.monitor = 0;
    adbOnly.rootCached = false;
    adbOnly.rootProbed = true;
    adbOnly.batteryIgnoring = false;
    adbOnly.oem = OemGuide.GENERIC;
    java.util.List<ServiceDoctor.Check> ar = ServiceDoctor.checks(adbOnly);
    eq(ServiceDoctor.STATE_UNKNOWN, ar.get(2).state, "sync without su is honest unknown");
    check(ar.get(2).detail.contains("device_config get_sync_disabled_for_tests"),
        "the unknown sync row carries the manual ADB command");
    eq(ServiceDoctor.STATE_MANUAL, ar.get(3).state, "probed-negative su is manual");
    eq(ServiceDoctor.STATE_MANUAL, ar.get(4).state, "battery optimization still on is manual");
    eq(ServiceDoctor.STATE_UNKNOWN, ar.get(6).state, "unreadable app-op + bucket is unknown (never OK)");
    check(ar.get(6).detail.equals(Lang.t("doctor_bg_unknown")), "unknown background row uses doctor_bg_unknown");
    check(ar.get(1).detail.contains(Lang.t("guard_val_off")), "monitor row shows the 0 value");

    // su not probed yet → unknown; su with unreadable sync → unknown
    ServiceDoctor.Inputs unprobed = new ServiceDoctor.Inputs();
    unprobed.rootCached = false;
    unprobed.rootProbed = false;
    unprobed.monitor = -1;
    java.util.List<ServiceDoctor.Check> ur = ServiceDoctor.checks(unprobed);
    eq(ServiceDoctor.STATE_MANUAL, ur.get(0).state, "permission missing without ADB is manual");
    eq(ServiceDoctor.STATE_UNKNOWN, ur.get(1).state, "unset monitor switch is unknown");
    check(ur.get(1).detail.equals(Lang.t("doctor_monitor_unknown")), "unset monitor detail uses doctor_monitor_unknown");
    eq(ServiceDoctor.STATE_UNKNOWN, ur.get(3).state, "never-probed su is unknown");
    ServiceDoctor.Inputs syncUnknown = new ServiceDoctor.Inputs();
    syncUnknown.rootCached = true;
    syncUnknown.rootProbed = true;
    syncUnknown.sync = PhantomProcess.SYNC_UNKNOWN;
    syncUnknown.monitor = 1;
    java.util.List<ServiceDoctor.Check> sr = ServiceDoctor.checks(syncUnknown);
    eq(ServiceDoctor.STATE_UNKNOWN, sr.get(2).state, "su available but sync unreadable is unknown");
    check(sr.get(2).detail.equals(Lang.t("doctor_sync_unknown")), "unreadable sync uses doctor_sync_unknown");

    // background row: ignored app-op or a restricting bucket is manual; good bucket + default OK
    ServiceDoctor.Inputs bg = new ServiceDoctor.Inputs();
    bg.adbGranted = true;
    bg.monitor = 0;
    bg.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    bg.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    bg.oem = OemGuide.COLOROS;
    eq(ServiceDoctor.STATE_MANUAL, ServiceDoctor.checks(bg).get(6).state, "ignored background app-op is manual");
    bg.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    bg.standbyBucket = ServiceDoctor.BUCKET_RARE;
    ServiceDoctor.Check rare = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_MANUAL, rare.state, "RARE bucket is manual");
    check(rare.detail.contains(Lang.t("doctor_bucket_rare")), "manual row names the RARE bucket");
    for (int restricted : new int[] {ServiceDoctor.BUCKET_RESTRICTED, ServiceDoctor.BUCKET_NEVER}) {
      bg.standbyBucket = restricted;
      eq(ServiceDoctor.STATE_MANUAL, ServiceDoctor.checks(bg).get(6).state, "bucket " + restricted + " is manual");
    }
    bg.standbyBucket = ServiceDoctor.BUCKET_WORKING_SET;
    bg.bgAppOp = ServiceDoctor.APPOP_DEFAULT;
    eq(ServiceDoctor.STATE_OK, ServiceDoctor.checks(bg).get(6).state, "working-set bucket + default app-op is OK");
    bg.bgAppOp = ServiceDoctor.APPOP_UNKNOWN;
    bg.standbyBucket = ServiceDoctor.BUCKET_EXEMPTED;
    // v0.2.0 audit: one readable value is not enough for a green check — the unreadable app-op
    // keeps the row honestly unknown (doctor_bg_partial) instead of fake-confirmed.
    ServiceDoctor.Check partial = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_UNKNOWN, partial.state, "exempted bucket with an unreadable app-op is unknown in v0.2.0 (no fake green)");
    check(partial.detail.contains(Lang.t("doctor_bucket_exempted")), "the partial row still names the read bucket");
    eq(Lang.f("doctor_bg_partial", Lang.t("doctor_bucket_exempted")), partial.detail, "partial detail uses doctor_bg_partial");
    bg.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    bg.standbyBucket = ServiceDoctor.BUCKET_UNKNOWN;
    ServiceDoctor.Check partial2 = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_UNKNOWN, partial2.state, "allowed app-op with an unreadable bucket is unknown too");
    check(partial2.detail.contains(Lang.t("doctor_bucket_unknown")), "partial detail with unknown bucket names the unknown bucket");
    bg.bgAppOp = ServiceDoctor.APPOP_FOREGROUND;
    bg.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    eq(ServiceDoctor.STATE_MANUAL, ServiceDoctor.checks(bg).get(6).state,
        "MODE_FOREGROUND app-op is a real reading that does not allow background execution -> manual");
    check(ServiceDoctor.appOpKnown(ServiceDoctor.APPOP_FOREGROUND) && !ServiceDoctor.appOpGood(ServiceDoctor.APPOP_FOREGROUND)
            && !ServiceDoctor.appOpKnown(ServiceDoctor.APPOP_UNKNOWN), "appOpKnown / appOpGood split");
    check(ServiceDoctor.bucketGood(ServiceDoctor.BUCKET_FREQUENT) && !ServiceDoctor.bucketGood(ServiceDoctor.BUCKET_RARE)
            && !ServiceDoctor.bucketGood(ServiceDoctor.BUCKET_RESTRICTED) && !ServiceDoctor.bucketGood(ServiceDoctor.BUCKET_NEVER),
        "bucketGood breaks between FREQUENT and RARE");
    eq("doctor_bucket_unknown", ServiceDoctor.bucketKey(999), "unknown bucket value maps to doctor_bucket_unknown");
    eq(Lang.t("doctor_bucket_unknown"), ServiceDoctor.bucketName(-1), "bucketName(-1) is localized unknown");

    // help terms
    eq(Glossary.WSS, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_PERMISSION, OemGuide.COLOROS), "permission ? is WRITE_SECURE_SETTINGS");
    eq(Glossary.MONITOR, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_MONITOR, OemGuide.COLOROS), "monitor ? is the global key");
    eq(Glossary.DEVICE_CONFIG, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_SYNC, OemGuide.COLOROS), "sync ? is device_config");
    eq(Glossary.ATHENA, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_OEM, OemGuide.COLOROS), "ColorOS OEM ? is Athena");
    eq(Glossary.ATHENA, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_OEM, OemGuide.OXYGENOS), "OxygenOS OEM ? is Athena");
    check(ServiceDoctor.helpTerm(ServiceDoctor.CHECK_OEM, OemGuide.ONEUI) == null, "non-ColorOS OEM has no Athena help");
    eq(Glossary.BUCKET, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_BG, OemGuide.COLOROS), "background row ? is the App Standby Bucket explanation");
    check(ServiceDoctor.helpTerm(ServiceDoctor.CHECK_ROOT, OemGuide.COLOROS) == null
            && ServiceDoctor.helpTerm(ServiceDoctor.CHECK_BATTERY, OemGuide.COLOROS) == null,
        "root / battery rows carry no ? help");
    for (String code : Lang.CODES) {
      for (String id : ServiceDoctor.CHECK_IDS) {
        check(Lang.hasKey(ServiceDoctor.titleKey(id)), "check title key exists: " + id);
        check(!Lang.t(code, ServiceDoctor.titleKey(id)).isEmpty(), code + " title exists: " + id);
      }
      for (int st : new int[] {ServiceDoctor.STATE_OK, ServiceDoctor.STATE_MANUAL, ServiceDoctor.STATE_UNKNOWN}) {
        check(Lang.hasKey(ServiceDoctor.stateLabelKey(st)), "state label key exists: " + st);
      }
      for (int b : new int[] {ServiceDoctor.BUCKET_UNKNOWN, ServiceDoctor.BUCKET_EXEMPTED, ServiceDoctor.BUCKET_ACTIVE,
          ServiceDoctor.BUCKET_WORKING_SET, ServiceDoctor.BUCKET_FREQUENT, ServiceDoctor.BUCKET_RARE,
          ServiceDoctor.BUCKET_RESTRICTED, ServiceDoctor.BUCKET_NEVER}) {
        check(!Lang.t(code, ServiceDoctor.bucketKey(b)).equals(ServiceDoctor.bucketKey(b)), code + " bucket label " + b);
      }
    }
    // summaryLevel with synthetic lists (constructor is package-private for tests)
    ServiceDoctor.Check okRow = new ServiceDoctor.Check("x", ServiceDoctor.STATE_OK, "doctor_check_root", "d", null);
    ServiceDoctor.Check unknownRow = new ServiceDoctor.Check("x", ServiceDoctor.STATE_UNKNOWN, "doctor_check_root", "d", null);
    ServiceDoctor.Check manualRow = new ServiceDoctor.Check("x", ServiceDoctor.STATE_MANUAL, "doctor_check_root", "d", null);
    eq(Readiness.Level.OK, ServiceDoctor.summaryLevel(java.util.Arrays.asList(okRow)), "all OK summary is green");
    eq(Readiness.Level.INFO, ServiceDoctor.summaryLevel(java.util.Arrays.asList(okRow, unknownRow)), "unknown only summary is neutral");
    eq(Readiness.Level.WARN, ServiceDoctor.summaryLevel(java.util.Arrays.asList(okRow, unknownRow, manualRow)), "manual summary is amber");

    // ---- 2. Glossary
    eq(6, Glossary.IDS.length, "six glossary terms (v0.2.0 adds the App Standby Bucket entry)");
    eq("settings_enable_monitor_phantom_procs", Glossary.term(Glossary.MONITOR), "monitor term literal");
    eq("max_phantom_processes=32", Glossary.term(Glossary.MAX32), "max32 term literal");
    eq("device_config", Glossary.term(Glossary.DEVICE_CONFIG), "device_config term literal");
    eq("Athena", Glossary.term(Glossary.ATHENA), "Athena term literal");
    eq("WRITE_SECURE_SETTINGS", Glossary.term(Glossary.WSS), "WSS term literal");
    eq("App Standby Bucket", Glossary.term(Glossary.BUCKET), "bucket term literal");
    check(Glossary.valid(Glossary.MONITOR) && !Glossary.valid("bogus") && !Glossary.valid(null), "Glossary.valid");
    eq("", Glossary.term("bogus"), "unknown term has no literal");
    check(Glossary.descKey("bogus") == null && Glossary.descKey(null) == null, "unknown term has no desc key");
    for (String id : Glossary.IDS) {
      eq("gloss_" + id + "_desc", Glossary.descKey(id), "desc key for " + id);
      for (String code : Lang.CODES) {
        String desc = Lang.t(code, Glossary.descKey(id));
        check(!desc.isEmpty() && !desc.equals(Glossary.descKey(id)), code + " has a glossary line for " + id);
      }
    }
    for (String code : Lang.CODES) {
      check(!Lang.t(code, "gloss_btn_desc").isEmpty() && !Lang.t(code, "gloss_overline").isEmpty(),
          code + " has glossary overline + ? button description");
    }
    check(Glossary.helpDescription(Glossary.WSS).contains("WRITE_SECURE_SETTINGS")
            && Glossary.helpDescription(Glossary.WSS).contains(Lang.t("gloss_btn_desc")),
        "the ? description names the term next to its active-language label");
    check(Glossary.descKey(Glossary.ATHENA) != null && !Lang.t("ko", "gloss_athena_desc").contains("com.oplus"),
        "Athena explanation stays a one-line plain description");

    // ---- 3. OemGuide detection + plans
    eq(OemGuide.COLOROS, OemGuide.detect("OPPO", "OPPO", ""), "OPPO -> ColorOS");
    eq(OemGuide.COLOROS, OemGuide.detect("realme", "realme", ""), "realme -> ColorOS family");
    eq(OemGuide.OXYGENOS, OemGuide.detect("OnePlus", "OnePlus", "ro.build.version.oplusrom=v15"), "OnePlus wins over OPlus props");
    eq(OemGuide.ONEUI, OemGuide.detect("samsung", "samsung", ""), "Samsung -> One UI");
    eq(OemGuide.HYPEROS, OemGuide.detect("Xiaomi", "Redmi", ""), "Xiaomi / Redmi -> HyperOS");
    eq(OemGuide.FUNTOUCH, OemGuide.detect("vivo", "vivo", ""), "vivo -> Funtouch");
    eq(OemGuide.FUNTOUCH, OemGuide.detect("iQOO", "vivo", ""), "iQOO -> Funtouch");
    eq(OemGuide.GENERIC, OemGuide.detect("Google", "google", ""), "Pixel -> generic");
    eq(OemGuide.GENERIC, OemGuide.detect(null, null, null), "null inputs -> generic");
    eq(OemGuide.COLOROS, OemGuide.detect("unknown", "unknown", "ro.build.version.coloros=15"), "ColorOS prop detects OPPO");
    eq(OemGuide.OXYGENOS, OemGuide.detect("unknown", "unknown", "ro.build.version.oxygenos=14"), "OxygenOS prop detects OnePlus");
    eq(OemGuide.HYPEROS, OemGuide.detect("unknown", "unknown", "ro.mi.os.version.name=OS3"), "HyperOS prop detects Xiaomi");
    eq(OemGuide.FUNTOUCH, OemGuide.detect("unknown", "unknown", "ro.vivo.os.version=5"), "Funtouch prop detects vivo");
    eq(OemGuide.GENERIC, OemGuide.normalize("bogus"), "normalize maps unknown OEM to generic");
    eq(OemGuide.GENERIC, OemGuide.normalize(null), "normalize maps null OEM to generic");
    eq(OemGuide.STEP_AUTOSTART, OemGuide.normalizeStep("bogus"), "unknown step falls back to autostart");
    eq(3, OemGuide.STEPS.length, "three core settings");
    eq("autostart", OemGuide.STEPS[0], "step 1 autostart");
    eq("battery", OemGuide.STEPS[1], "step 2 battery");
    eq("lock", OemGuide.STEPS[2], "step 3 recents lock / permission monitoring");
    eq(OemGuide.AGGR_HIGH, OemGuide.aggression(OemGuide.HYPEROS), "Xiaomi is ranked very aggressive");
    eq(OemGuide.AGGR_HIGH, OemGuide.aggression(OemGuide.OXYGENOS), "OnePlus is ranked very aggressive");
    eq(OemGuide.AGGR_HIGH, OemGuide.aggression(OemGuide.ONEUI), "Samsung is ranked very aggressive");
    eq(OemGuide.AGGR_MEDIUM, OemGuide.aggression(OemGuide.COLOROS), "OPPO is ranked aggressive");
    eq(OemGuide.AGGR_MEDIUM, OemGuide.aggression(OemGuide.FUNTOUCH), "vivo is ranked aggressive");
    eq(OemGuide.AGGR_LOW, OemGuide.aggression(OemGuide.GENERIC), "generic Android is mild");
    for (String oem : OemGuide.IDS) {
      check(Lang.hasKey(OemGuide.nameKey(oem)) && Lang.hasKey(OemGuide.aggressionKey(oem)),
          "OEM name + aggression keys exist: " + oem);
      for (String step : OemGuide.STEPS) {
        check(Lang.hasKey(OemGuide.bodyKey(oem, step)) && Lang.hasKey(OemGuide.stepTitleKey(step))
                && Lang.hasKey(OemGuide.stepButtonKey(step)),
            "OEM body/step keys exist: " + oem + " / " + step);
        for (String code : Lang.CODES) {
          String body = Lang.t(code, OemGuide.bodyKey(oem, step));
          check(!body.isEmpty() && !body.equals(OemGuide.bodyKey(oem, step)), code + " body " + oem + " " + step);
        }
        java.util.List<OemGuide.Jump> plan = OemGuide.plan(oem, step);
        check(!plan.isEmpty() && plan.size() <= OemGuide.MAX_JUMPS, "plan sizes stay bounded: " + oem + " " + step);
        check(OemGuide.endsWithAppInfoFallback(plan), "every plan ends on the App info fallback: " + oem + " " + step);
        for (OemGuide.Jump j : plan) {
          check(!SettingsJumps.ACTION_REQUEST_IGNORE_BATTERY.equals(j.action), "no plan uses the permission-needing battery dialog");
          if (j.explicitComponent()) {
            check(SettingsJumps.validComponent(j.pkg, j.cls), "explicit component is well formed: " + j.pkg + "/" + j.cls);
            check(j.action == null, "explicit jumps carry no action string");
          } else {
            check(j.action != null && !j.action.isEmpty(), "public jumps carry an action");
          }
        }
        OemGuide.Jump last = plan.get(plan.size() - 1);
        check(SettingsJumps.ACTION_APP_DETAILS.equals(last.action)
                && ("package:" + PhantomProcess.PKG).equals(last.dataUri),
            "fallback is PadGuard's own App info screen: " + oem + " " + step);
      }
    }
    java.util.List<OemGuide.Jump> colorosAuto = OemGuide.plan(OemGuide.COLOROS, OemGuide.STEP_AUTOSTART);
    check(colorosAuto.get(0).explicitComponent() && "com.oplus.battery".equals(colorosAuto.get(0).pkg),
        "ColorOS autostart plan starts with the OPlus battery startup screen");
    check(colorosAuto.size() >= 11, "ColorOS autostart keeps the full SettingsJumps candidate list + fallback");
    java.util.List<OemGuide.Jump> hyperAuto = OemGuide.plan(OemGuide.HYPEROS, OemGuide.STEP_AUTOSTART);
    check(hyperAuto.size() == 2 && "com.miui.securitycenter".equals(hyperAuto.get(0).pkg), "HyperOS autostart candidate + fallback");
    java.util.List<OemGuide.Jump> vivoAuto = OemGuide.plan(OemGuide.FUNTOUCH, OemGuide.STEP_AUTOSTART);
    check(vivoAuto.size() == 2 && "com.vivo.permissionmanager".equals(vivoAuto.get(0).pkg), "vivo autostart candidate + fallback");
    java.util.List<OemGuide.Jump> oneuiBat = OemGuide.plan(OemGuide.ONEUI, OemGuide.STEP_BATTERY);
    check(oneuiBat.size() == 3 && "com.samsung.android.lool".equals(oneuiBat.get(0).pkg)
            && SettingsJumps.ACTION_BATTERY_OPTIMIZATION.equals(oneuiBat.get(1).action),
        "Samsung battery plan: vendor screen, public battery list, App info fallback");
    java.util.List<OemGuide.Jump> genBat = OemGuide.plan(OemGuide.GENERIC, OemGuide.STEP_BATTERY);
    check(genBat.size() == 2 && SettingsJumps.ACTION_BATTERY_OPTIMIZATION.equals(genBat.get(0).action),
        "generic battery plan: public battery list + App info fallback");
    for (String oem : OemGuide.IDS) {
      java.util.List<OemGuide.Jump> lock = OemGuide.plan(oem, OemGuide.STEP_LOCK);
      eq(1, lock.size(), "lock step has no vendor screen contract — App info only: " + oem);
    }
    java.util.List<OemGuide.Jump> bogus = OemGuide.plan("bogus", "bogus");
    check(bogus.size() == 1 && OemGuide.endsWithAppInfoFallback(bogus),
        "unknown OEM/step still yields a safe generic plan ending on App info");

    // ---- 4. MainActivity wiring + API 28 DeviceConfig guard scan
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String[] sources = {
      "MainActivity", "PhantomGuard", "PhantomProcess", "PhantomTileService", "AppUpdater", "Diagnostic",
      "TrackerBackup", "GuardHistory", "ServiceDoctor", "OemGuide", "Glossary", "GlassDock",
      "LiquidGlassDrawable", "AppStatus", "AppCatalog", "Views", "GlassSeekBar"
    };
    java.util.regex.Pattern deviceConfigClass = java.util.regex.Pattern.compile("(?<![A-Za-z0-9_])DeviceConfig\\b");
    for (String name : sources) {
      String src = stripCommentsAndStrings(read("src/dev/warage/padguard/" + name + ".java"));
      check(!deviceConfigClass.matcher(src).find() && !src.contains("android.provider.DeviceConfig"),
          "no static android.provider.DeviceConfig class reference in " + name + " (API 29 NoClassDefFoundError guard)");
    }
    check(!stripCommentsAndStrings(main).contains("android.provider.DeviceConfig"),
        "MainActivity never statically references DeviceConfig");
    String appOp = methodBody(main, "private int backgroundAppOp()");
    check(appOp.indexOf("Build.VERSION.SDK_INT >= 29") > 0
            && appOp.indexOf("Build.VERSION.SDK_INT >= 29") < appOp.indexOf("unsafeCheckOpNoThrow(")
            && appOp.contains("checkOpNoThrow(op, uid, getPackageName())"),
        "unsafeCheckOpNoThrow (API 29+) is guarded; API 28 uses checkOpNoThrow");
    String bucket = methodBody(main, "private int appStandbyBucket()");
    check(bucket.contains("getAppStandbyBucket()"), "Standby bucket read is API 28+ (minSdk 28)");
    String battery = methodBody(main, "private boolean batteryIgnoring()");
    check(battery.contains("isIgnoringBatteryOptimizations(getPackageName())"), "battery check uses PowerManager.isIgnoringBatteryOptimizations");
    check(main.contains("UsageStatsManager") && main.contains("AppOpsManager"), "background row reads app-op + standby bucket");
    String versionLabel = methodBody(main, "private String versionLabel()");
    check(versionLabel.indexOf("Build.VERSION.SDK_INT >= 33") > 0
            && versionLabel.indexOf("Build.VERSION.SDK_INT >= 33") < versionLabel.indexOf("PackageInfoFlags.of(0)"),
        "PackageInfoFlags (API 33) stays behind an SDK guard");
    check(count(main, "Build.VERSION.SDK_INT >= 30") >= 2 && main.contains("WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()"),
        "WindowInsets.Type / WindowInsetsController stay behind SDK >= 30 guards");
    String dock = read("src/dev/warage/padguard/GlassDock.java");
    // v0.2.3 real-device feedback: the frosted RenderEffect blur was removed from the bottom bar
    // entirely, so GlassDock no longer touches API 31 RenderEffect at all.
    check(!stripCommentsAndStrings(dock).contains("RenderEffect")
            && !stripCommentsAndStrings(dock).contains("Backdrop")
            && dock.contains("LiquidGlassTabBar"),
        "v0.2.3: GlassDock has no RenderEffect blur backdrop and hands transparency to LiquidGlassTabBar");
    String guardPage = methodBody(main, "private void buildGuardPage(LinearLayout page)");
    int iNew = guardPage.indexOf("buildWhatsNewBadge(page)");
    int iDoc = guardPage.indexOf("buildServiceDoctorCard(page)");
    int iOem = guardPage.indexOf("buildOemGuideCard(page)");
    int iStatus = guardPage.indexOf("buildGuardStatusCard(page)");
    int iToggle = guardPage.indexOf("buildGuardToggleCard(page)");
    check(iNew >= 0 && iNew < iDoc && iDoc < iOem && iOem < iStatus && iStatus < iToggle,
        "Guard tab order: What's New badge, Service Doctor, OEM guide, then the status / toggle cards");
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("ServiceDoctor.checks(doctorInputs())") && docCard.contains("ServiceDoctor.summaryLevel(rows)")
            && docCard.contains("ServiceDoctor.summaryText(rows)") && docCard.contains("Lang.t(\"doctor_legend\")")
            && docCard.contains("ServiceDoctor.filterRows(rows, doctorOnlyAttention)") && docCard.contains("doctorRow(card, doctorVisible.get(i))"),
        "Service Doctor card builds every row from ServiceDoctor.checks() with a summary pill + legend");
    String docInputs = methodBody(main, "private ServiceDoctor.Inputs doctorInputs()");
    for (String needle : new String[] {"PhantomGuard.hasWritePermission(this)", "PhantomGuard.rootCached(this)",
        "PhantomGuard.rootProbed(this)", "batteryIgnoring()", "backgroundAppOp()", "appStandbyBucket()", "detectedOem()"}) {
      check(docInputs.contains(needle), "doctorInputs supplies: " + needle);
    }
    String rowM = methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)");
    check(rowM.contains("ServiceDoctor.symbol(c.state)") && rowM.contains("ServiceDoctor.level(c.state)")
            && rowM.contains("Lang.t(ServiceDoctor.stateLabelKey(c.state))") && rowM.contains("R.drawable.op_ic_help")
            && rowM.contains("Glossary.helpDescription(c.helpTerm)") && rowM.contains("showGlossaryDialog(c.helpTerm)"),
        "each doctor row shows the ✓/!/? symbol, title, detail, state pill and a ? glossary button");
    String oemCard = methodBody(main, "private void buildOemGuideCard(LinearLayout page)");
    check(oemCard.contains("detectedOem()") && oemCard.contains("Lang.f(\"oem_summary\"")
            && oemCard.contains("OemGuide.STEPS") && oemCard.contains("openOemStep(oem, step)")
            && oemCard.contains("OemGuide.bodyKey(oem, step)") && oemCard.contains("Lang.t(\"oem_note\")"),
        "OEM guide card detects the maker and renders the three steps with action buttons");
    String openStep = methodBody(main, "private void openOemStep(String oem, String step)");
    check(openStep.contains("OemGuide.plan(oem, step)") && openStep.contains("startActivity(intent);")
            && openStep.contains("catch (RuntimeException e)") && openStep.contains("Lang.t(\"oem_open_failed\")"),
        "OEM step opens the first working intent safely and toasts when nothing opens");
    check(main.contains("Class.forName(\"android.os.SystemProperties\")") && main.contains("OemGuide.detect(Build.MANUFACTURER, Build.BRAND, props.toString())"),
        "OEM detection falls back to manufacturer/brand when the property reflection fails");
    String glossDlg = methodBody(main, "private void showGlossaryDialog(final String termId)");
    check(glossDlg.contains("Glossary.valid(termId)") && glossDlg.contains("Glossary.term(termId)")
            && glossDlg.contains("Lang.t(Glossary.descKey(termId))") && glossDlg.contains("dialogBox()")
            && glossDlg.contains("dialogButton(") && glossDlg.contains("applyDialogWindow(dialog);"),
        "the glossary dialog shows the literal term + localized one-line explanation through the tracked dialog builders");
    String status2 = methodBody(main, "private void buildGuardStatusCard(LinearLayout page)");
    check(status2.contains("Glossary.MONITOR") && status2.contains("Glossary.MAX32")
            && status2.contains("Glossary.WSS") && status2.contains("Glossary.DEVICE_CONFIG"),
        "status card rows carry ? buttons for monitor / max32 / WRITE_SECURE_SETTINGS / device_config");
    String detail = methodBody(main, "private void guardDetailBlock(\n      LinearLayout card,\n      String label,\n      String value,\n      int valueColorRes,\n      boolean monoKey,\n      final String helpTerm)");
    check(detail.contains("if (helpTerm == null)") && detail.contains("R.drawable.op_ic_help")
            && detail.contains("Glossary.helpDescription(helpTerm)") && detail.contains("showGlossaryDialog(helpTerm)"),
        "guardDetailBlock adds the compact ? button beside the label when a glossary term is given");
    check(main.contains("subheadingWithHelp(card, Lang.t(\"tip_athena_title\"), Glossary.ATHENA);"),
        "the ColorOS tips Athena heading carries the Athena ? explanation");
    String create = methodBody(main, "protected void onCreate(Bundle state)");
    check(create.indexOf("uiPrefs.getAll().isEmpty()") > 0 && create.indexOf("initWhatsNew(uiPrefs, firstRun)") > create.indexOf("loadUpdateState()"),
        "onCreate records first-run before any pref write and initialises What's New after loading state");
    String initWn = methodBody(main, "private void initWhatsNew(SharedPreferences p, boolean firstRun)");
    check(initWn.contains("P_LAST_SEEN_VERSION") && initWn.contains("AppUpdater.isNewer(seen, cur)")
            && initWn.contains("if (firstRun)") && initWn.contains("whatsNewVisible = true;"),
        "What's New shows once for an upgrade, stays silent for a fresh install, and never for a same/newer stored version");
    String badge = methodBody(main, "private void buildWhatsNewBadge(LinearLayout page)");
    check(badge.contains("if (!whatsNewVisible) return;") && badge.contains("Lang.f(\"whatsnew_badge\", versionLabel())")
            && badge.contains("this::dismissWhatsNew") && badge.contains("showWhatsNewDialog()")
            && badge.contains("R.drawable.op_ic_close"),
        "the What's New badge is one dismissible line that opens the highlights dialog");
    String wnDlg = methodBody(main, "private void showWhatsNewDialog()");
    check(wnDlg.contains("WHATS_NEW_KEYS") && wnDlg.contains("markWhatsNewSeen();") && wnDlg.contains("dialogBox()")
            && wnDlg.contains("applyDialogWindow(dialog);") && main.contains("private static final String P_LAST_SEEN_VERSION = \"last_seen_version\";"),
        "the What's New dialog lists the version highlights and marks the version seen on close");
    for (String key : new String[] {"whatsnew_v104_1", "whatsnew_v104_2", "whatsnew_v104_3", "whatsnew_v104_4", "whatsnew_v104_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
      for (String code : Lang.CODES) check(!Lang.t(code, key).isEmpty(), code + " has " + key);
    }
    // manifest still exactly three permissions, no new receiver/service for v0.1.15
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission "), "manifest still declares exactly three permissions");
    check(manifest.contains("android.permission.INTERNET") && manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES")
            && manifest.contains("android.permission.WRITE_SECURE_SETTINGS"), "the same three permissions are kept");
    check(!manifest.contains("<receiver"), "no receiver was added for v0.1.15");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 25 / versionName 0.1.15");
    check(read("src/dev/warage/padguard/AppUpdater.java").contains("USER_AGENT = \"PadGuard/1.0.4\""),
        "AppUpdater USER_AGENT is PadGuard/1.0.4");

    // ---- 5. audit fixes: prefixed secret keys, GuardHistory boundary, full-width digits
    eq("access_token=[redacted]", Diagnostic.redactSensitive("access_token=abc123"), "access_token is masked (prefixed key leak fixed)");
    eq("refresh_token=[redacted]", Diagnostic.redactSensitive("refresh_token=xyz"), "refresh_token is masked");
    eq("id_token=[redacted]", Diagnostic.redactSensitive("id_token=qqq"), "id_token is masked");
    eq("client_secret=[redacted]", Diagnostic.redactSensitive("client_secret=s3cr3t"), "client_secret is masked");
    eq("my_password=[redacted]", Diagnostic.redactSensitive("my_password=hunter2"), "prefixed password key is masked");
    eq("{\"access_token=[redacted]}", Diagnostic.redactSensitive("{\"access_token\":\"abc\"}"), "JSON-quoted access_token is masked");
    eq("https://x/y?access_token=[redacted]", Diagnostic.redactSensitive("https://x/y?access_token=abc&x=1"),
        "URL query access_token is masked (the rest of the token run is swallowed too — safe over-masking)");
    eq("x-api-key=[redacted]", Diagnostic.redactSensitive("x-api-key: abcdef"), "prefixed api-key still masked");
    eq("password=[redacted]", Diagnostic.redactSensitive("password=hunter2"), "bare password masking unchanged");
    eq("mytoken=5", Diagnostic.redactSensitive("mytoken=5"), "a word merely ending in token is not a secret key");
    eq("tokenize this input", Diagnostic.redactSensitive("tokenize this input"), "ordinary text with tokenize is untouched");
    eq("access control list", Diagnostic.redactSensitive("access control list"), "ordinary access text is untouched");
    // GuardHistory boundary: a blind 8192-char cut used to fabricate an entry from leading zeros
    String goodEntry = GuardHistory.entry(1000L, GuardHistory.KIND_ADB,
        PhantomProcess.evaluate(0, 2147483647L, PhantomProcess.SYNC_NONE),
        PhantomProcess.evaluate(1, 32, PhantomProcess.SYNC_NONE)).encode();
    StringBuilder hugeDigits = new StringBuilder("1|1|1|2|0|1|2147483647|32|0|");
    for (int i = 0; i < GuardHistory.MAX_ENCODED_CHARS + 50; i++) hugeDigits.append('0');
    java.util.List<GuardHistory.Entry> cut = GuardHistory.entries(goodEntry + "\n" + hugeDigits);
    eq(1, cut.size(), "an oversized second line is dropped whole instead of fabricating an entry at the 8192-char cut");
    eq(1000L, cut.get(0).atMs, "the complete entry before the oversized line still decodes");
    StringBuilder noNl = new StringBuilder();
    for (int i = 0; i < GuardHistory.MAX_ENCODED_CHARS + 10; i++) noNl.append('0');
    noNl.append('|');
    eq(0, GuardHistory.entries("1|1|1|2|0|1|2147483647|32|0|" + noNl).size(), "one giant line with no newline inside the bound decodes to nothing");
    String sixteen = "";
    for (int i = 0; i < 16; i++) {
      sixteen = GuardHistory.appendEntry(sixteen, GuardHistory.entry(2000L + i, GuardHistory.KIND_TILE,
          PhantomProcess.evaluate(0, -1, PhantomProcess.SYNC_UNKNOWN), PhantomProcess.evaluate(1, -1, PhantomProcess.SYNC_UNKNOWN)));
    }
    eq(16, GuardHistory.entries(sixteen).size(), "a normal 16-entry history still round-trips");
    check(GuardHistory.encodeEntries(GuardHistory.entries(sixteen)).length() <= GuardHistory.MAX_ENCODED_CHARS,
        "a 16-entry history fits the 8192-char bound");
    // full-width digits in versions
    check(AppUpdater.compareVersions("0.1.１５", "0.1.15") < 0, "full-width digit version part is not read as the ASCII number");
    check(AppUpdater.compareVersions("0.1.15", "0.1.15") == 0 && AppUpdater.isNewer("0.1.14", "v0.1.15")
            && !AppUpdater.isNewer("0.1.15", "v0.1.15"), "ASCII version comparison unchanged");
    check(!AppUpdater.isVersionLike("１.0"), "isVersionLike still rejects non-ASCII leading digits");
  }

  /**
   * v0.2.0 audit: Service Doctor never shows a fake green when one of the two background
   * readings is missing (doctor_bg_partial / MODE_FOREGROUND), the copyable summary and the
   * shared Diagnostic report carry the seven verdicts + OEM name only (secret masking and
   * one-line folding still applied), and the ADB helper emits strictly read-only check commands
   * in each PC terminal's syntax plus a separate copy-only recovery block.
   */
  private static void v0116Audit() throws Exception {
    Lang.setActive("ko");

    // ---- 1. Service Doctor: no fake green for a half-read background row
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.appVersion = "0.2.0";
    in.adbGranted = true;
    in.monitor = 0;
    in.sync = PhantomProcess.SYNC_PERSISTENT;
    in.rootCached = true;
    in.rootProbed = true;
    in.batteryIgnoring = true;
    in.bgAppOp = ServiceDoctor.APPOP_UNKNOWN;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    in.oem = OemGuide.COLOROS;
    ServiceDoctor.Check half1 = ServiceDoctor.checks(in).get(6);
    eq(ServiceDoctor.STATE_UNKNOWN, half1.state, "active bucket + unreadable app-op is UNKNOWN (no fake green)");
    eq(Lang.f("doctor_bg_partial", Lang.t("doctor_bucket_active")), half1.detail, "partial detail uses doctor_bg_partial with the read bucket");
    in.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    in.standbyBucket = ServiceDoctor.BUCKET_UNKNOWN;
    ServiceDoctor.Check half2 = ServiceDoctor.checks(in).get(6);
    eq(ServiceDoctor.STATE_UNKNOWN, half2.state, "allowed app-op + unreadable bucket is UNKNOWN too");
    check(half2.detail.contains(Lang.t("doctor_bucket_unknown")), "partial detail names the unknown bucket");
    in.bgAppOp = ServiceDoctor.APPOP_FOREGROUND;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    eq(ServiceDoctor.STATE_MANUAL, ServiceDoctor.checks(in).get(6).state,
        "MODE_FOREGROUND is a real reading but does not allow background execution -> MANUAL");
    check(ServiceDoctor.appOpKnown(ServiceDoctor.APPOP_FOREGROUND)
            && !ServiceDoctor.appOpGood(ServiceDoctor.APPOP_FOREGROUND)
            && !ServiceDoctor.appOpKnown(ServiceDoctor.APPOP_UNKNOWN)
            && !ServiceDoctor.appOpKnown(2),
        "appOpKnown covers ALLOWED/IGNORED/DEFAULT/FOREGROUND; MODE_ERRORED stays unknown");
    in.bgAppOp = ServiceDoctor.APPOP_DEFAULT;
    in.standbyBucket = ServiceDoctor.BUCKET_FREQUENT;
    eq(ServiceDoctor.STATE_OK, ServiceDoctor.checks(in).get(6).state, "both readings present and good is the only green");
    eq(Glossary.BUCKET, ServiceDoctor.helpTerm(ServiceDoctor.CHECK_BG, OemGuide.COLOROS), "background row ? is the bucket term");
    eq("App Standby Bucket", Glossary.term(Glossary.BUCKET), "bucket glossary literal");
    eq(6, Glossary.IDS.length, "six glossary terms");
    for (String code : Lang.CODES) {
      String d = Lang.t(code, Glossary.descKey(Glossary.BUCKET));
      check(!d.isEmpty() && !d.equals(Glossary.descKey(Glossary.BUCKET)) && d.contains("RUN_ANY_IN_BACKGROUND"),
          code + " bucket glossary names the app-op");
    }

    // ---- 2. Copyable summary: 13 lines (title, counts, OEM, device, recheck notice, next step + 7 rows), no personal data
    in.bgAppOp = ServiceDoctor.APPOP_UNKNOWN;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    String sum = ServiceDoctor.summaryReport(in);
    String[] lines = sum.split("\n");
    eq(13, lines.length, "summary is the header (title+version, counts, OEM, device line, recheck notice, next step) + seven rows");
    eq(Lang.t("doctor_summary_report_title") + " · v0.2.0", lines[0], "summary title names the version");
    eq(ServiceDoctor.summaryText(ServiceDoctor.checks(in)), lines[1], "summary keeps the counts line");
    eq(Lang.f("doctor_summary_oem", Lang.t(OemGuide.nameKey(OemGuide.COLOROS))), lines[2], "summary names the detected OEM");
    eq(Lang.f("doctor_summary_device", Diagnostic.oneLine(ServiceDoctor.deviceLine(in), Diagnostic.MAX_DOCTOR_LINE_CHARS)), lines[3],
        "summary carries the one-line device environment");
    eq(Lang.t("doctor_stale_never"), lines[4], "summary carries the light recheck caption (never checked)");
    eq(ServiceDoctor.nextStepLine(ServiceDoctor.checks(in)), lines[5], "summary carries the 먼저 할 일 next-step line");
    check(lines[6].startsWith("✓ ") && lines[6].contains(Lang.t("doctor_check_permission")), "row 1 has its symbol + title");
    check(lines[12].startsWith("? ") && lines[12].contains(Lang.t("doctor_check_bg")), "row 7 reflects the honest UNKNOWN state");
    check(!sum.contains("device:") && !sum.contains("android:") && !sum.contains("diagnostic report"),
        "the copy summary carries no device model / Android version lines");
    eq(Lang.t("doctor_summary_report_title"), ServiceDoctor.summaryReport(new ServiceDoctor.Inputs()).split("\n")[0],
        "blank app version leaves the title clean");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      String s = ServiceDoctor.summaryReport(in);
      eq(13, s.split("\n").length, code + " summary has 13 lines");
      check(s.contains(Lang.t(code, OemGuide.nameKey(OemGuide.COLOROS))), code + " summary names the OEM");
      check(s.contains(Lang.t(ServiceDoctor.stateLabelKey(ServiceDoctor.STATE_UNKNOWN))), code + " summary uses the localized state label");
    }
    Lang.setActive("ko");
    // every symbol in the summary matches the row's state
    String[] wantSym = {"✓", "✓", "✓", "✓", "✓", "!", "?"};
    for (int i = 0; i < 7; i++) {
      check(lines[6 + i].startsWith(wantSym[i] + " "), "summary row " + (i + 1) + " starts with its state symbol");
    }

    // ---- 3. Diagnostic shared report includes the doctor section and stays sanitized
    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = "0.2.0";
    r.device = "OPPO OPD2515";
    r.android = "Android 17 (SDK 37)";
    r.doctorChecks = ServiceDoctor.checks(in);
    r.doctorOem = OemGuide.COLOROS;
    String rep = Diagnostic.build(r);
    check(rep.contains("service doctor: 5 ok, 1 manual, 1 unknown"), "report prints the doctor counts");
    check(rep.contains("service doctor oem: OPPO · ColorOS"), "report prints the detected OEM name");
    check(rep.contains("service doctor [OK] permission: ") && rep.contains("service doctor [MANUAL] oem: ")
            && rep.contains("service doctor [UNKNOWN] bg: "),
        "report prints one [STATE] id: title — detail line per check");
    check(!Diagnostic.build(new Diagnostic.Report()).contains("service doctor"),
        "no doctor section when no checks were collected (older callers unchanged)");
    java.util.List<ServiceDoctor.Check> evil = new java.util.ArrayList<>();
    evil.add(new ServiceDoctor.Check("bg", ServiceDoctor.STATE_MANUAL, "doctor_check_bg",
        "access_token=abc123\r\nverdict: LIFTED https://x/y?refresh_token=q", null));
    StringBuilder longDetail = new StringBuilder();
    for (int i = 0; i < 400; i++) longDetail.append('가');
    evil.add(new ServiceDoctor.Check("sync", ServiceDoctor.STATE_UNKNOWN, "doctor_check_sync", longDetail.toString(), null));
    evil.add(new ServiceDoctor.Check("monitor", ServiceDoctor.STATE_OK, "doctor_check_monitor",
        "x" + (char) 0xD83D + "y", null));
    Diagnostic.Report er = new Diagnostic.Report();
    er.doctorChecks = evil;
    er.doctorOem = OemGuide.GENERIC;
    String erep = Diagnostic.build(er);
    check(erep.contains("access_token=[redacted]") && !erep.contains("abc123") && !erep.contains("refresh_token=q"),
        "a secret inside a doctor detail is masked before it enters the report");
    check(!erep.contains("\nverdict: LIFTED"), "a newline inside a detail cannot forge another report line");
    int maxLine = 0;
    for (String l : erep.split("\n")) maxLine = Math.max(maxLine, l.length());
    check(maxLine <= 320, "doctor report lines stay bounded (" + maxLine + ")");
    check(!erep.contains(String.valueOf((char) 0xD83D)), "a lone surrogate in a detail is dropped");
    boolean cutFound = false;
    for (String l : erep.split("\n")) {
      if (l.contains("service doctor [UNKNOWN] sync:")) {
        cutFound = l.endsWith("…") && l.length() <= 320;
      }
    }
    check(cutFound, "an over-long doctor detail is cut with an ellipsis inside the 240-char bound");
    eq(80, Diagnostic.MAX_FIELD_CHARS, "plain field value bound stays 80");
    eq(240, Diagnostic.MAX_DOCTOR_LINE_CHARS, "doctor line bound is 240");

    // ---- 4. AdbDoctor: read-only checks in each terminal's syntax + recovery block
    eq("dev.warage.padguard", AdbDoctor.PKG, "ADB helper targets PadGuard itself");
    eq(4, AdbDoctor.READ_CHECKS, "four read-only checks");
    eq(4, AdbDoctor.RECOVERY_COMMANDS, "four recovery commands");
    for (int kind : new int[] {PhantomProcess.SHELL_CMD, PhantomProcess.SHELL_POWERSHELL, PhantomProcess.SHELL_POSIX}) {
      String script = AdbDoctor.checkScript(33, kind);
      String[] sl = script.split("\n");
      eq(4, sl.length, "four-line read block for shell kind " + kind);
      check(sl[0].contains("dumpsys deviceidle whitelist") && sl[0].contains(AdbDoctor.PKG),
          "line 1 filters the battery allow-list: " + sl[0]);
      eq("adb shell am get-standby-bucket dev.warage.padguard", sl[1], "line 2 reads the standby bucket");
      eq("adb shell cmd appops get dev.warage.padguard RUN_ANY_IN_BACKGROUND", sl[2], "line 3 reads the background app-op");
      eq("adb shell device_config get_sync_disabled_for_tests", sl[3], "line 4 reads the sync mode on Android 13+");
      check(!script.contains("+dev.warage.padguard") && !script.contains(" set ") && !script.contains(" put ")
              && !script.contains(" delete ") && !script.contains("whitelist -"),
          "the check block only reads (kind " + kind + ")");
    }
    eq("adb shell \"dumpsys deviceidle whitelist\" | findstr dev.warage.padguard",
        AdbDoctor.batteryWhitelistRead(PhantomProcess.SHELL_CMD), "CMD pipes the quoted dump into findstr");
    eq("adb shell \"dumpsys deviceidle whitelist\" | Select-String dev.warage.padguard",
        AdbDoctor.batteryWhitelistRead(PhantomProcess.SHELL_POWERSHELL), "PowerShell uses Select-String");
    eq("adb shell \"dumpsys deviceidle whitelist | grep dev.warage.padguard\"",
        AdbDoctor.batteryWhitelistRead(PhantomProcess.SHELL_POSIX), "POSIX runs grep on the device shell");
    eq(AdbDoctor.batteryWhitelistRead(PhantomProcess.SHELL_CMD), AdbDoctor.batteryWhitelistRead(99),
        "unknown shell kind falls back to CMD");
    eq("adb shell device_config is_sync_disabled_for_tests", AdbDoctor.syncRead(30),
        "Android 12 uses the legacy sync boolean");
    check(AdbDoctor.checkScript(30, PhantomProcess.SHELL_POSIX).endsWith("is_sync_disabled_for_tests"),
        "sdk 30 check uses the legacy sync command");
    eq(AdbDoctor.checkScript(33, PhantomProcess.SHELL_CMD), AdbDoctor.checkScript(33, PhantomProcess.SHELL_CMD).trim(),
        "no stray trailing newline in the check block");
    String rec = AdbDoctor.recoveryScript();
    String[] rl = rec.split("\n");
    eq(4, rl.length, "four recovery commands");
    eq("adb shell dumpsys deviceidle whitelist +dev.warage.padguard", rl[0], "recovery adds the battery allow-list entry");
    eq("adb shell cmd appops set dev.warage.padguard RUN_ANY_IN_BACKGROUND allow", rl[1], "recovery allows the background app-op");
    eq("adb shell am set-standby-bucket dev.warage.padguard active", rl[2], "recovery resets the standby bucket to active");
    eq("adb shell device_config set_sync_disabled_for_tests none", rl[3], "recovery restores the sync mode");
    check(!rec.contains("|") && !rec.contains(">") && !rec.contains("rm ") && !rec.contains("uninstall"),
        "recovery block has no pipe / redirect / destructive command");

    // ---- 5. MainActivity wiring + manifest invariants
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("ServiceDoctor.summaryReport(doctorInputs())") && docCard.contains("Lang.t(\"doctor_grid_summary\")")
            && docCard.contains("Lang.t(\"doctor_copied\")") && docCard.contains("gridCopyButton(\n        doctorGrid2,"),
        "the Service Doctor card has the [진단 요약 복사] copy button wired to summaryReport (v1.0.1 2x2 grid)");
    check(docCard.contains("card.addView(pillWrap, new LinearLayout.LayoutParams(-1, -2));"),
        "summary pill wrapper is match_parent so a long label ellipsizes instead of clipping");
    String docInputs = methodBody(main, "private ServiceDoctor.Inputs doctorInputs()");
    check(docInputs.contains("in.appVersion = versionLabel();"), "doctorInputs passes the running version for the summary header");
    String diag = methodBody(main, "private Diagnostic.Report diagnosticReport()");
    check(diag.contains("r.doctorChecks = ServiceDoctor.checks(doctorInputs());")
            && diag.contains("r.doctorOem = detectedOem();"),
        "diagnosticReport() fills the Service Doctor rows + OEM so the shared report includes them");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("AdbDoctor.checkScript(Build.VERSION.SDK_INT, adbShellKind)")
            && perm.contains("AdbDoctor.recoveryScript()")
            && perm.contains("Lang.t(\"adb_read_label\")") && perm.contains("Lang.t(\"adb_recover_label\")")
            && perm.indexOf("AdbDoctor.checkScript") > perm.indexOf("final String verifyScript"),
        "the permission card adds the read-only ADB check block (same terminal chip) + recovery block after the verify script");
    int readCopy = perm.indexOf("Lang.t(\"adb_read_copy\")");
    int recCopy = perm.indexOf("Lang.t(\"adb_recover_copy\")");
    check(readCopy > 0 && recCopy > readCopy && perm.indexOf("AdbDoctor.recoveryScript()") < recCopy,
        "each new script has its own copy button");
    check(!main.contains("Runtime.getRuntime().exec") && !main.contains("ProcessBuilder("),
        "MainActivity never executes shell commands");
    String badge = methodBody(main, "private void buildWhatsNewBadge(LinearLayout page)");
    check(!badge.contains("row.setContentDescription(label)") && badge.contains("this::dismissWhatsNew")
            && badge.contains("row.setOnClickListener(v -> showWhatsNewDialog())"),
        "the What's New badge no longer hides the X close button from TalkBack behind a row content description");
    for (String key : new String[] {"whatsnew_v104_1", "whatsnew_v104_2", "whatsnew_v104_3", "whatsnew_v104_4", "whatsnew_v104_5"}) {
      check(main.contains("\"" + key + "\""), "WHATS_NEW_KEYS lists " + key);
    }
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission "), "still exactly three permissions in v0.2.0");
    eq(1, count(manifest, "<service"), "still the single Quick Settings tile service");
    eq(0, count(manifest, "<receiver"), "no receiver added in v0.2.0");
    eq(2, count(manifest, "<provider"), "two providers: UpdateFileProvider + the ShizukuProvider (v1.0.1)");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 28 / versionName 0.2.0");
    check(read("src/dev/warage/padguard/AppUpdater.java").contains("USER_AGENT = \"PadGuard/1.0.4\""),
        "AppUpdater USER_AGENT is PadGuard/1.0.4");
  }

  /**
   * v0.2.0 audit: Service Doctor summary version (no vv, one bounded line), the background row
   * that names the blocking app-op value, the self-found ADB "good output" legend, and the
   * manifest / User-Agent pins.
   */
  private static void v0117Audit() throws Exception {
    Lang.setActive("ko");

    // ---- 1. summaryReport version: MainActivity passes versionLabel() ("v0.2.0") -> no "vv"
    eq("0.2.0", ServiceDoctor.summaryVersion("v0.2.0"), "one leading v is stripped");
    eq("0.2.0", ServiceDoctor.summaryVersion("V0.2.0"), "upper-case V is stripped too");
    eq("0.2.0", ServiceDoctor.summaryVersion("0.2.0"), "a plain version stays");
    eq("0.2.0", ServiceDoctor.summaryVersion("  v0.2.0  "), "surrounding blanks are trimmed");
    eq("", ServiceDoctor.summaryVersion(""), "blank version -> empty");
    eq("", ServiceDoctor.summaryVersion(null), "null version -> empty");
    eq("", ServiceDoctor.summaryVersion("\u0001\u0002"), "nothing printable -> empty");
    eq("v0.2.0", AppFacts.versionLabel("0.2.0"), "versionLabel() is still the v-prefixed label the card passes");
    ServiceDoctor.Inputs in = summaryInputs();
    in.appVersion = "v0.2.0";
    String sum = ServiceDoctor.summaryReport(in);
    String[] lines = sum.split("\n");
    eq(13, lines.length, "summary stays 13 lines with a v-prefixed version");
    eq(Lang.t("doctor_summary_report_title") + " · v0.2.0", lines[0],
        "title has exactly one v (no vv0.2.0)");
    check(!lines[0].contains("vv"), "no doubled v in the copied summary title");
    in.appVersion = AppFacts.versionLabel("0.2.0");
    eq(Lang.t("doctor_summary_report_title") + " · v0.2.0", ServiceDoctor.summaryReport(in).split("\n")[0],
        "the live versionLabel() value yields a single v in the copied summary");
    // one-line sanitizer: a version carrying a newline can never forge an extra summary line
    in.appVersion = "v0.2.0\nverdict: LIFTED\r\n\u2028extra";
    String inj = ServiceDoctor.summaryReport(in);
    String[] injLines = inj.split("\n");
    eq(13, injLines.length, "a newline in the version cannot forge an extra summary line");
    check(!inj.contains("\nverdict: LIFTED") && !inj.contains("\u2028") && !inj.contains("\r"),
        "no line break survives in the summary");
    in.appVersion = "v" + rep('9', 60);
    String longTitle = ServiceDoctor.summaryReport(in).split("\n")[0];
    check(longTitle.endsWith("…"), "an over-long version is cut with an ellipsis: " + longTitle);
    check(longTitle.length() <= Lang.t("doctor_summary_report_title").length() + 4 + ServiceDoctor.SUMMARY_VERSION_CHARS,
        "the version part stays inside SUMMARY_VERSION_CHARS (" + longTitle.length() + ")");
    eq(24, ServiceDoctor.SUMMARY_VERSION_CHARS, "summary version bound is 24 chars");
    // the shared sanitizer used for the version and the detail lines
    eq("a b", Diagnostic.oneLine(" a\nb ", 40), "oneLine folds a newline into a space (package seam for summaryReport)");
    check(!Diagnostic.oneLine("x	y\u2028z", 40).contains("\n") && Diagnostic.oneLine(null, 40).equals("unknown"),
        "oneLine never returns a line break and prints unknown for null");
    String docSrc = read("src/dev/warage/padguard/ServiceDoctor.java");
    check(docSrc.contains("Diagnostic.oneLine(c.detail, Diagnostic.MAX_DOCTOR_LINE_CHARS)"),
        "summaryReport folds every detail through the one-line sanitizer");
    in.appVersion = "v0.2.0";
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      String s = ServiceDoctor.summaryReport(in);
      String first = s.split("\n")[0];
      check(s.split("\n").length == 13 && first.endsWith(" · v0.2.0") && !first.contains("vv"),
          code + " summary title has a single v and 13 lines: " + first);
    }
    Lang.setActive("ko");

    // ---- 2. Service Doctor background row names the blocking app-op value
    ServiceDoctor.Inputs bg = summaryInputs();
    bg.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    bg.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    ServiceDoctor.Check ignored = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_MANUAL, ignored.state, "ignored app-op with an active bucket is MANUAL");
    eq(Lang.f("doctor_bg_manual_op", Lang.t("doctor_appop_ignored"), Lang.t("doctor_bucket_active")), ignored.detail,
        "the blocking app-op value (ignored) is named, not only the good bucket");
    check(!ignored.detail.equals(Lang.f("doctor_bg_manual", Lang.t("doctor_bucket_active"))),
        "the bucket-only detail is no longer used when the app-op blocks");
    bg.bgAppOp = ServiceDoctor.APPOP_FOREGROUND;
    bg.standbyBucket = ServiceDoctor.BUCKET_EXEMPTED;
    ServiceDoctor.Check fg = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_MANUAL, fg.state, "foreground-only app-op is MANUAL");
    check(fg.detail.contains(Lang.t("doctor_appop_foreground")) && fg.detail.contains(Lang.t("doctor_bucket_exempted")),
        "foreground-only detail names the op label and the bucket");
    bg.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    bg.standbyBucket = ServiceDoctor.BUCKET_RARE;
    ServiceDoctor.Check rare = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_MANUAL, rare.state, "rare bucket with an allowed app-op is MANUAL");
    eq(Lang.f("doctor_bg_manual", Lang.t("doctor_bucket_rare")), rare.detail,
        "when the bucket blocks, the bucket-only detail is kept");
    bg.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    bg.standbyBucket = ServiceDoctor.BUCKET_RESTRICTED;
    ServiceDoctor.Check both = ServiceDoctor.checks(bg).get(6);
    check(both.detail.contains(Lang.t("doctor_appop_ignored")) && both.detail.contains(Lang.t("doctor_bucket_restricted")),
        "when both block, the op detail still names the bucket");
    bg.standbyBucket = ServiceDoctor.BUCKET_UNKNOWN;
    ServiceDoctor.Check unknownBucket = ServiceDoctor.checks(bg).get(6);
    eq(ServiceDoctor.STATE_MANUAL, unknownBucket.state, "ignored op with an unreadable bucket is MANUAL");
    check(unknownBucket.detail.contains(Lang.t("doctor_bucket_unknown")), "unknown bucket name is printed");
    // app-op names
    eq("doctor_appop_allowed", ServiceDoctor.appOpKey(ServiceDoctor.APPOP_ALLOWED), "allowed key");
    eq("doctor_appop_ignored", ServiceDoctor.appOpKey(ServiceDoctor.APPOP_IGNORED), "ignored key");
    eq("doctor_appop_default", ServiceDoctor.appOpKey(ServiceDoctor.APPOP_DEFAULT), "default key");
    eq("doctor_appop_foreground", ServiceDoctor.appOpKey(ServiceDoctor.APPOP_FOREGROUND), "foreground key");
    eq("doctor_appop_unknown", ServiceDoctor.appOpKey(ServiceDoctor.APPOP_UNKNOWN), "unknown mode -> unknown key");
    eq("doctor_appop_unknown", ServiceDoctor.appOpKey(2), "MODE_ERRORED -> unknown key");
    eq(Lang.t("doctor_appop_foreground"), ServiceDoctor.appOpName(ServiceDoctor.APPOP_FOREGROUND), "appOpName is localized");
    eq(Lang.t("doctor_appop_unknown"), ServiceDoctor.appOpName(99), "out-of-range mode -> unknown label");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String k : new String[] {"doctor_appop_allowed", "doctor_appop_ignored", "doctor_appop_default",
          "doctor_appop_foreground", "doctor_appop_unknown", "doctor_bg_manual_op"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      String d = Lang.format(code, "doctor_bg_manual_op", Lang.t(code, "doctor_appop_foreground"),
          Lang.t(code, "doctor_bucket_working_set"));
      check(d.contains(Lang.t(code, "doctor_appop_foreground")) && d.contains(Lang.t(code, "doctor_bucket_working_set")),
          code + " doctor_bg_manual_op keeps both values");
    }
    Lang.setActive("ko");

    // ---- 3. Self-found ADB "good output" legend (DKMA Monster per-step verification)
    eq(4, AdbDoctor.EXPECTED_RULES, "four good-output rules");
    String[] rules = AdbDoctor.expectedLines();
    eq(4, rules.length, "expectedLines() returns one rule per read-only check");
    String legend = AdbDoctor.expectedLegend();
    eq(4, legend.split("\n").length, "legend is four lines");
    check(rules[0].contains("user,dev.warage.padguard"), "rule 1 names the whitelist line");
    check(rules[1].contains("5·10·20·30") && rules[1].contains("40·45·50"), "rule 2 names the good and limited bucket values");
    check(rules[2].contains("allow") && rules[2].contains("default") && rules[2].contains("ignore"), "rule 3 names good and bad app-op values");
    check(rules[3].contains("none") && rules[3].contains("false") && rules[3].contains("persistent"), "rule 4 names good and blocked sync values");
    check(!legend.contains("+dev.warage.padguard") && !legend.contains(" set ") && !legend.contains(" put ")
            && !legend.contains("whitelist -") && !legend.contains("|") && !legend.contains(">"),
        "the legend is reference text only (no command, pipe or redirect)");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      String[] r = AdbDoctor.expectedLines();
      check(r.length == 4 && !r[0].equals("adb_expect_1") && !r[3].equals("adb_expect_4"),
          code + " translates all four rules");
      check(r[0].contains("user,dev.warage.padguard") && r[1].contains("5") && r[1].contains("30")
              && r[1].contains("40") && r[1].contains("50") && r[2].contains("allow") && r[2].contains("default")
              && r[2].contains("ignore") && r[3].contains("none") && r[3].contains("persistent"),
          code + " rules keep the literal values");
      check(!Lang.t(code, "adb_expect_label").equals("adb_expect_label")
              && !Lang.t(code, "adb_expect_caption").equals("adb_expect_caption"),
          code + " has the legend label and honest caption");
    }
    Lang.setActive("ko");
    String main = read("src/dev/warage/padguard/MainActivity.java");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("Views.caption(card, Lang.t(\"adb_expect_label\"));")
            && perm.contains("Views.caption(card, AdbDoctor.expectedLegend());")
            && perm.contains("Views.caption(card, Lang.t(\"adb_expect_caption\"));")
            && perm.indexOf("AdbDoctor.expectedLegend()") > perm.indexOf("Lang.t(\"adb_read_caption\")"),
        "the Guard permission card shows the good-output legend under the read-only check block");

    // ---- 4. manifest / User-Agent pins for v0.2.0
    String manifest = read("AndroidManifest.xml");
    eq(4, count(manifest, "<uses-permission "), "still exactly three permissions in v0.2.0");
    eq(1, count(manifest, "<service"), "still the single Quick Settings tile service");
    eq(0, count(manifest, "<receiver"), "no receiver added in v0.2.0");
    eq(2, count(manifest, "<provider"), "two providers: UpdateFileProvider + the ShizukuProvider (v1.0.1)");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 28 / versionName 0.2.0");
    check(read("src/dev/warage/padguard/AppUpdater.java").contains("USER_AGENT = \"PadGuard/1.0.4\""),
        "AppUpdater USER_AGENT is PadGuard/1.0.4");
  }

  /**
   * v0.2.0 audit: the one-line device environment (OemGuide.deviceLine / ServiceDoctor.deviceLine,
   * no serial / IMEI / account / Android ID), the persisted [다시 확인] time with its 24-hour
   * "다시 확인 권장" caption and MAX_AT_MS clamp (ServiceDoctor.lastCheckLine / recheckNotice),
   * the self-found "먼저 할 일" next-step line (ServiceDoctor.nextStep), and the GuardHistory
   * boot_count encode/decode round-trip fix.
   */
  private static void v0118Audit() throws Exception {
    Lang.setActive("ko");

    // ---- 1. device environment line
    eq("OPPO · ColorOS · Android 15 (API 35)", OemGuide.deviceLine(OemGuide.COLOROS, "15", 35),
        "the ColorOS line is maker · OS family · Android version (API level)");
    eq("OPPO · ColorOS · Android 15 (API 35)", OemGuide.deviceLine(OemGuide.COLOROS, "Android 15", 35),
        "a leading Android prefix in the release is stripped (no double Android)");
    eq("OPPO · ColorOS · Android (API 35)", OemGuide.deviceLine(OemGuide.COLOROS, "", 35),
        "a blank release drops that piece");
    eq("OPPO · ColorOS · Android 15", OemGuide.deviceLine(OemGuide.COLOROS, "15", 0),
        "an unknown API level drops the API piece");
    eq("OPPO · ColorOS · Android 15", OemGuide.deviceLine(OemGuide.COLOROS, "15", 1000),
        "an impossible API level (> 999) drops the API piece");
    eq("OPPO · ColorOS · Android", OemGuide.deviceLine(OemGuide.COLOROS, null, -1),
        "no release and no API level still says Android");
    check(OemGuide.deviceLine(OemGuide.COLOROS, "15\nverdict: LIFTED", 35).equals("OPPO · ColorOS · Android (API 35)")
            && !OemGuide.deviceLine(OemGuide.COLOROS, "15\u2028evil", 35).contains("evil")
            && OemGuide.deviceLine(OemGuide.COLOROS, "15\u0000", 35).equals("OPPO · ColorOS · Android 15 (API 35)")
            && OemGuide.deviceLine(OemGuide.COLOROS, "15\r\n\t", 35).equals("OPPO · ColorOS · Android 15 (API 35)"),
        "untrusted release text is folded to one line; text with spaces / control break is dropped");
    check(OemGuide.deviceLine(OemGuide.COLOROS, "ColorOS", 35).equals("OPPO · ColorOS · Android (API 35)"),
        "a release token without a digit is not printed as a version");
    String longRel = OemGuide.deviceLine(OemGuide.COLOROS, "15.0.0.123456789", 35);
    check(longRel.contains("Android 15.0.0.12345 (API 35)") && !longRel.contains("…"),
        "an over-long release is cut to DEVICE_RELEASE_CHARS: " + longRel);
    String oemSrc = read("src/dev/warage/padguard/OemGuide.java");
    String cleaned = stripCommentsAndStrings(oemSrc);
    for (String forbidden : new String[] {"getSerial", "ANDROID_ID", "getImei", "getDeviceId", "Settings.Secure",
        "Build.MODEL", "getSubscriberId", "getMacAddress", "getAccounts"}) {
      check(!cleaned.contains(forbidden), "OemGuide never touches sensitive device identity: " + forbidden);
    }
    ServiceDoctor.Inputs di = summaryInputs();
    di.androidRelease = "15";
    di.sdkInt = 35;
    eq("OPPO · ColorOS · Android 15 (API 35)", ServiceDoctor.deviceLine(di),
        "ServiceDoctor.deviceLine delegates to OemGuide.deviceLine with the Inputs fields");
    check(ServiceDoctor.summaryReport(di).contains(
            Lang.f("doctor_summary_device", "OPPO · ColorOS · Android 15 (API 35)")),
        "summaryReport carries the device environment line");
    String main8 = read("src/dev/warage/padguard/MainActivity.java");
    String docCard8 = methodBody(main8, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard8.contains("Views.caption(card, ServiceDoctor.deviceLine(doctorInputs()));"),
        "the Service Doctor card shows the device environment line");
    String oemCard8 = methodBody(main8, "private void buildOemGuideCard(LinearLayout page)");
    check(oemCard8.contains("OemGuide.deviceLine(oem, Build.VERSION.RELEASE, Build.VERSION.SDK_INT)"),
        "the OEM guide card shows the same device environment line");
    check(methodBody(main8, "private ServiceDoctor.Inputs doctorInputs()").contains("in.androidRelease = Build.VERSION.RELEASE;")
            && methodBody(main8, "private ServiceDoctor.Inputs doctorInputs()").contains("in.sdkInt = Build.VERSION.SDK_INT;"),
        "doctorInputs feeds Build.VERSION.RELEASE / SDK_INT (no serial / IMEI / Android ID)");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      String line = OemGuide.deviceLine(OemGuide.COLOROS, "15", 35);
      check(line.contains(Lang.t(code, "oem_name_coloros")) && line.contains("15") && line.contains("35")
              && line.split("\n").length == 1,
          code + " device line keeps the OEM name, release and API on one line: " + line);
      for (String k : new String[] {"device_env_android", "device_env_android_release", "device_env_android_api",
          "device_env_android_only", "doctor_summary_device"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
    }
    Lang.setActive("ko");

    // ---- 2. last [다시 확인] time, MAX_AT_MS clamp and the 24-hour "다시 확인 권장" caption
    eq(24L * 60L * 60L * 1000L, ServiceDoctor.STALE_AFTER_MS, "stale threshold is 24 hours");
    eq(0L, ServiceDoctor.clampCheckedAt(-5L), "a negative stored time clamps to 0 (never checked)");
    eq(BackupStamp.MAX_AT_MS, ServiceDoctor.clampCheckedAt(BackupStamp.MAX_AT_MS + 1L),
        "a future stored time clamps to BackupStamp.MAX_AT_MS");
    eq(BackupStamp.MAX_AT_MS, ServiceDoctor.clampCheckedAt(Long.MAX_VALUE), "Long.MAX_VALUE clamps too");
    eq(123L, ServiceDoctor.clampCheckedAt(123L), "a normal time stays");
    long now = 1_800_000_000_000L;
    check(ServiceDoctor.recheckRecommended(0L, now), "never checked -> recheck recommended");
    check(ServiceDoctor.recheckRecommended(-5L, now), "corrupt negative time -> recheck recommended");
    check(!ServiceDoctor.recheckRecommended(now - 1000L, now), "a moment ago -> fresh");
    check(!ServiceDoctor.recheckRecommended(now - ServiceDoctor.STALE_AFTER_MS + 1L, now), "23:59:59.999 -> fresh");
    check(ServiceDoctor.recheckRecommended(now - ServiceDoctor.STALE_AFTER_MS, now), "exactly 24 h -> recheck recommended");
    check(ServiceDoctor.recheckRecommended(now - ServiceDoctor.STALE_AFTER_MS - 1L, now), "over 24 h -> recheck recommended");
    check(!ServiceDoctor.recheckRecommended(BackupStamp.MAX_AT_MS, now), "a corrupt future time (clamped) is never stale");
    check(!ServiceDoctor.recheckRecommended(now + 5000L, now), "a clock set back (last > now) is never stale");
    eq("", ServiceDoctor.lastCheckLine(0L), "no stamp -> no caption");
    eq("", ServiceDoctor.lastCheckLine(-9L), "negative stamp -> no caption");
    java.util.TimeZone utc = java.util.TimeZone.getTimeZone("UTC");
    long t0 = 1_798_391_200_000L; // 2026-12-27 17:06:40 UTC
    String utcText = CheckStamp.dateClock(t0, utc);
    eq(Lang.f("doctor_last_check", utcText), ServiceDoctor.lastCheckLine(t0, utc),
        "the last-check line prints date + clock of the stamp");
    check(ServiceDoctor.lastCheckLine(t0, utc).contains("12-27"), "the last-check line carries the date");
    eq(Lang.f("doctor_last_check", "01-01 00:00"),
        ServiceDoctor.lastCheckLine(BackupStamp.MAX_AT_MS + 12345L, utc),
        "a corrupted future stamp prints the clamped 2100-01-01 date, never year 292278994");
    eq(Lang.t("doctor_stale_never"), ServiceDoctor.recheckNotice(0L, now),
        "never checked -> the light 'check again recommended' caption");
    eq(Lang.t("doctor_stale_never"), ServiceDoctor.recheckNotice(-3L, now), "corrupt negative -> same caption");
    eq("", ServiceDoctor.recheckNotice(now - 1000L, now), "fresh -> no caption");
    eq(Lang.t("doctor_stale_after"), ServiceDoctor.recheckNotice(now - ServiceDoctor.STALE_AFTER_MS, now),
        "24 h passed -> the stale caption");
    eq("", ServiceDoctor.recheckNotice(BackupStamp.MAX_AT_MS, now),
        "a clamped future stamp stays recent (no stale caption)");
    check(Lang.t("doctor_stale_never").contains("다시 확인 권장") && Lang.t("doctor_stale_after").contains("다시 확인 권장"),
        "both captions say 다시 확인 권장");
    for (String code : Lang.CODES) {
      for (String k : new String[] {"doctor_last_check", "doctor_stale_never", "doctor_stale_after"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      check(Lang.format(code, "doctor_last_check", "12-27 17:05").contains("12-27 17:05"),
          code + " doctor_last_check keeps the clock text");
    }
    Lang.setActive("ko");
    // source wiring: persisted ui pref, clamped on load/save, explicit refresh only
    check(main8.contains("private static final String P_DOCTOR_LAST_MS = \"doctor_last_check_ms\";")
            && main8.contains("doctorLastCheckMs = ServiceDoctor.clampCheckedAt(prefLong(uiPrefs, P_DOCTOR_LAST_MS, 0L));")
            && main8.contains("out.putLong(\"doctorCheckMs\", doctorLastCheckMs);")
            && main8.contains("doctorLastCheckMs = ServiceDoctor.clampCheckedAt(state.getLong(\"doctorCheckMs\", doctorLastCheckMs));"),
        "doctorLastCheckMs is persisted in ui prefs and clamped on load and restore");
    check(methodBody(main8, "private void setDoctorCheckMs(long ms)").contains("doctorLastCheckMs = ServiceDoctor.clampCheckedAt(ms);")
            && methodBody(main8, "private void setDoctorCheckMs(long ms)").contains("putLong(P_DOCTOR_LAST_MS, doctorLastCheckMs)"),
        "setDoctorCheckMs clamps before saving");
    check(docCard8.contains("String doctorLastCheck = ServiceDoctor.lastCheckLine(doctorLastCheckMs);")
            && docCard8.contains("if (!doctorLastCheck.isEmpty()) Views.caption(card, doctorLastCheck);")
            && docCard8.contains("ServiceDoctor.recheckNotice(doctorLastCheckMs, System.currentTimeMillis())")
            && docCard8.contains("if (!doctorRecheckNotice.isEmpty()) Views.caption(card, doctorRecheckNotice);"),
        "the Service Doctor card shows the last-check line and the light recheck caption");
    String onRefresh8 = methodBody(main8, "private void onRefreshClick()");
    check(onRefresh8.contains("refreshGuard(true);"), "an explicit [다시 확인] calls refreshGuard(true)");
    String refresh8 = methodBody(main8, "private void refreshGuard(final boolean explicit)");
    check(refresh8.contains("if (explicit) setDoctorCheckMs(readAt);")
            && refresh8.indexOf("if (fs != null) {") < refresh8.indexOf("if (explicit) setDoctorCheckMs(readAt);")
            && refresh8.indexOf("if (explicit) setDoctorCheckMs(readAt);") < refresh8.indexOf("adoptGuardObservation(fs, epochAtRead);"),
        "only a successful explicit read records the check time (never a failed read)");
    check(!methodBody(main8, "private void refreshGuardQuiet()").contains("setDoctorCheckMs"),
        "quiet background reads do not overwrite the [다시 확인] time");
    check(!docCard8.contains("Toast.makeText") && !docCard8.contains("AlertDialog"),
        "the stale caption is plain text (no red popup / warning dialog)");

    // ---- 3. self-found "먼저 할 일" next step (Shizuku+ / DKMA Monster guided wizard)
    ServiceDoctor.Inputs allOk = summaryInputs();
    List<ServiceDoctor.Check> rowsOk = ServiceDoctor.checks(allOk);
    eq(ServiceDoctor.CHECK_OEM, ServiceDoctor.nextStep(rowsOk).id,
        "only the always-manual OEM row is left -> next step is the OEM guide");
    eq(Lang.f("doctor_next_step", Lang.t("doctor_check_oem")), ServiceDoctor.nextStepLine(rowsOk),
        "nextStepLine formats the localized line with the row title");
    ServiceDoctor.Inputs twoManual = summaryInputs();
    twoManual.adbGranted = false;
    twoManual.batteryIgnoring = false;
    eq(ServiceDoctor.CHECK_PERMISSION, ServiceDoctor.nextStep(ServiceDoctor.checks(twoManual)).id,
        "manual rows win over the always-manual OEM row in checklist order");
    ServiceDoctor.Inputs unknownOnly = summaryInputs();
    unknownOnly.bgAppOp = ServiceDoctor.APPOP_UNKNOWN;
    eq(ServiceDoctor.CHECK_OEM, ServiceDoctor.nextStep(ServiceDoctor.checks(unknownOnly)).id,
        "the always-manual OEM row still comes before an UNKNOWN background row");
    // direct list checks with hand-built rows (package-private Check constructor)
    List<ServiceDoctor.Check> mixed = new ArrayList<>();
    mixed.add(new ServiceDoctor.Check("a", ServiceDoctor.STATE_OK, "doctor_check_monitor", "d", null));
    mixed.add(new ServiceDoctor.Check("b", ServiceDoctor.STATE_UNKNOWN, "doctor_check_sync", "d", null));
    mixed.add(new ServiceDoctor.Check("c", ServiceDoctor.STATE_MANUAL, "doctor_check_root", "d", null));
    mixed.add(new ServiceDoctor.Check("d", ServiceDoctor.STATE_MANUAL, "doctor_check_bg", "d", null));
    eq("c", ServiceDoctor.nextStep(mixed).id, "the first MANUAL row is chosen over UNKNOWN");
    eq("b", ServiceDoctor.nextStep(mixed.subList(0, 2)).id, "with no MANUAL row the first UNKNOWN row is chosen");
    check(ServiceDoctor.nextStep(mixed.subList(0, 1)) == null, "all confirmed -> null (no line)");
    check(ServiceDoctor.nextStep(null) == null && ServiceDoctor.nextStep(new ArrayList<>()) == null,
        "null / empty list -> null");
    eq("", ServiceDoctor.nextStepLine(null), "null -> empty line");
    eq("", ServiceDoctor.nextStepLine(mixed.subList(0, 1)), "all confirmed -> empty line");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      check(Lang.hasKey("doctor_next_step") && !Lang.t(code, "doctor_next_step").equals("doctor_next_step"),
          code + " translates doctor_next_step");
      check(Lang.format(code, "doctor_next_step", "X").contains("X"), code + " doctor_next_step keeps the row title");
    }
    Lang.setActive("ko");
    check(docCard8.contains("String doctorNextStep = ServiceDoctor.nextStepLine(rows);")
            && docCard8.contains("if (doctorNext != null && !doctorNextStep.isEmpty())")
            && docCard8.contains("Views.caption(nextRow, doctorNextStep)")
            && docCard8.contains("showDoctorHintDialog(doctorNext)")
            && docCard8.indexOf("doctorNextStep") > docCard8.indexOf("doctorRecheckNotice")
            && docCard8.indexOf("doctorNextStep") < docCard8.indexOf("doctor_legend"),
        "the Service Doctor card shows the one-line next step above the rows (v0.2.0: tappable hint row)");

    // ---- 4. GuardHistory boot_count round-trip fix (encode now only writes what decode accepts)
    PhantomProcess.State restricted = new PhantomProcess.State(1, 32, PhantomProcess.VERDICT_RESTRICTED,
        PhantomProcess.SOURCE_BOTH, PhantomProcess.SYNC_PERSISTENT);
    PhantomProcess.State lifted = new PhantomProcess.State(0, 2147483647L, PhantomProcess.VERDICT_LIFTED,
        PhantomProcess.SOURCE_SETTINGS, PhantomProcess.SYNC_NONE);
    GuardHistory.Known corruptBoot = GuardHistory.knownOf(restricted, -5, now, GuardHistory.KIND_ADB);
    GuardHistory.Known backBoot = GuardHistory.decodeKnown(corruptBoot.encode());
    check(backBoot != null, "knownOf clamps a corrupt boot_count (< -1) so its own encoder output decodes");
    eq(-1, backBoot.boot, "a boot_count below -1 is stored as -1 (unreadable)");
    check(GuardHistory.decodeKnown(GuardHistory.knownOf(restricted, -1, now, GuardHistory.KIND_ADB).encode()) != null
            && GuardHistory.decodeKnown(GuardHistory.knownOf(restricted, 7, now, GuardHistory.KIND_ADB).encode()) != null,
        "-1 and a normal boot_count still round-trip");
    GuardHistory.Obs obs = GuardHistory.observe(backBoot, lifted, 8, now + 1000L);
    check(!obs.first && obs.changed && obs.entry != null && obs.drift != null,
        "a corrupt-boot known state still detects drift after reload (not reset to first read)");
    check(GuardHistory.decodeKnown("1|32|2|3|2|1700000000000|-5|1") == null,
        "decodeKnown still rejects a hand-edited boot_count below -1");
  }

  /**
   * v0.2.0: Service Doctor "먼저 할 일" one-tap action hint + per-row quick copy
   * (ServiceDoctor.actionHint / hintActionable, AdbDoctor per-command helpers), summary report
   * carrying 마지막 점검 · 먼저 할 일, the history clear dialog naming the entry count, the
   * cross-app Diagnostic masking audit (underscore/hyphen/camelCase secret keys, no line
   * break-swallowing masks) and the v0.1.18 cleanRelease validation-order fix.
   */
  private static void v0119Audit() throws Exception {
    Lang.setActive("ko");
    String main = read("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. AdbDoctor per-command helpers (the recovery script is the same four lines joined)
    eq("adb shell dumpsys deviceidle whitelist +dev.warage.padguard", AdbDoctor.batteryWhitelistAdd(),
        "battery whitelist add helper");
    eq("adb shell cmd appops set dev.warage.padguard RUN_ANY_IN_BACKGROUND allow", AdbDoctor.bgAppOpAllow(),
        "background app-op allow helper");
    eq("adb shell am set-standby-bucket dev.warage.padguard active", AdbDoctor.standbyBucketActive(),
        "standby bucket active helper");
    eq("adb shell device_config set_sync_disabled_for_tests none", AdbDoctor.syncRestore(),
        "sync restore helper");
    eq("adb shell device_config set_sync_disabled_for_tests persistent", AdbDoctor.syncPersist(),
        "sync persist helper");
    eq(AdbDoctor.batteryWhitelistAdd() + "\n" + AdbDoctor.bgAppOpAllow() + "\n"
            + AdbDoctor.standbyBucketActive() + "\n" + AdbDoctor.syncRestore(),
        AdbDoctor.recoveryScript(), "recoveryScript is the four helpers joined with newlines");
    for (String line : AdbDoctor.recoveryScript().split("\n")) {
      check(line.startsWith("adb shell ") && !line.contains("|"), "recovery line is a ready-to-paste adb command: " + line);
    }

    // ---- 2. ServiceDoctor.actionHint: the exact command / OS hint for every check state
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.oem = OemGuide.COLOROS;
    in.androidRelease = "15";
    in.sdkInt = 35;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_PERMISSION, in).contains(PhantomProcess.adbGrantCommand()),
        "permission hint carries the exact pm grant command");
    eq(Lang.f("doctor_hint_permission", PhantomProcess.adbGrantCommand()),
        ServiceDoctor.actionHint(ServiceDoctor.CHECK_PERMISSION, in), "permission hint text is the localized template");
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_MONITOR, in).contains(PhantomProcess.adbSettingsReadCommand()),
        "unknown monitor value shows the settings read command");
    in.monitor = 1;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_MONITOR, in).contains(PhantomProcess.adbToggleCommand(true)),
        "monitor on shows the exact lift command (settings put … 0)");
    in.monitor = 0;
    eq(Lang.t("doctor_hint_monitor_off"), ServiceDoctor.actionHint(ServiceDoctor.CHECK_MONITOR, in),
        "monitor off explains there is nothing to change");
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in).contains("adb shell device_config get_sync_disabled_for_tests")
            && ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in).contains(AdbDoctor.syncPersist()),
        "sync hint shows the read and the persistent command for API 35");
    in.sdkInt = 30;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in).contains("device_config is_sync_disabled_for_tests"),
        "sync hint follows the device API level (Android 12 legacy read)");
    in.sdkInt = 0;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in).contains("device_config get_sync_disabled_for_tests"),
        "an unknown API level falls back to the Android 13+ sync read");
    in.sdkInt = 35;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_ROOT, in).contains("adb shell device_config get_sync_disabled_for_tests"),
        "without su the root hint shows the PC ADB DeviceConfig read");
    // v0.2.0 audit: a persistent sync reading is only "confirmed" when su can actually read it
    in.sync = PhantomProcess.SYNC_PERSISTENT;
    check(!ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in).equals(Lang.t("doctor_hint_ok")),
        "without su a carried persistent sync reading is NOT reported as already confirmed");
    check(ServiceDoctor.hintActionable(ServiceDoctor.CHECK_SYNC, in),
        "without su the sync row stays actionable (copy link shown)");
    in.rootCached = true;
    eq(Lang.t("doctor_hint_ok"), ServiceDoctor.actionHint(ServiceDoctor.CHECK_SYNC, in),
        "persistent sync with su -> nothing to change");
    eq(Lang.t("doctor_hint_root_ok"), ServiceDoctor.actionHint(ServiceDoctor.CHECK_ROOT, in),
        "su available -> the honest read-only note");
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_BATTERY, in).contains(AdbDoctor.batteryWhitelistAdd()),
        "battery hint shows the exact whitelist add command");
    in.batteryIgnoring = true;
    eq(Lang.t("doctor_hint_ok"), ServiceDoctor.actionHint(ServiceDoctor.CHECK_BATTERY, in),
        "battery already exempt -> nothing to change");
    String oemHint = ServiceDoctor.actionHint(ServiceDoctor.CHECK_OEM, in);
    for (String step : OemGuide.STEPS) {
      check(oemHint.contains(Lang.t(OemGuide.stepTitleKey(step))) && oemHint.contains(Lang.t(OemGuide.bodyKey(OemGuide.COLOROS, step))),
          "OEM hint carries step " + step + " title + ColorOS body");
    }
    in.oem = OemGuide.GENERIC;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_OEM, in).contains(Lang.t(OemGuide.bodyKey(OemGuide.GENERIC, OemGuide.STEP_BATTERY))),
        "OEM hint follows the detected maker (generic body)");
    in.oem = OemGuide.COLOROS;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_BG, in).contains(AdbDoctor.bgAppOpRead())
            && ServiceDoctor.actionHint(ServiceDoctor.CHECK_BG, in).contains(AdbDoctor.standbyBucketRead()),
        "unknown background readings show both read commands");
    in.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_BG, in).contains(AdbDoctor.bgAppOpAllow())
            && ServiceDoctor.actionHint(ServiceDoctor.CHECK_BG, in).contains(AdbDoctor.standbyBucketActive()),
        "a blocking app-op shows the app-op allow + bucket active commands");
    in.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    eq(Lang.t("doctor_hint_ok"), ServiceDoctor.actionHint(ServiceDoctor.CHECK_BG, in), "good app-op + bucket -> nothing to change");
    eq("", ServiceDoctor.actionHint((ServiceDoctor.Check) null, in), "null check -> empty hint");
    check(!ServiceDoctor.actionHint(ServiceDoctor.CHECK_MONITOR, null).isEmpty(), "null inputs never throw");
    // hintActionable: only rows with something to run show the quick-copy link
    ServiceDoctor.Inputs full = summaryInputs();
    for (ServiceDoctor.Check c : ServiceDoctor.checks(full)) {
      check(!ServiceDoctor.hintActionable(c, full),
          "v1.0.1: the all-confirmed state shows no quick-copy link (the OEM row copies no command): " + c.id);
      check(!ServiceDoctor.actionHint(c, full).isEmpty(), "full-state hint is non-empty: " + c.id);
    }
    ServiceDoctor.Inputs bare = new ServiceDoctor.Inputs();
    for (String id : ServiceDoctor.CHECK_IDS) {
      if (ServiceDoctor.CHECK_OEM.equals(id)) {
        check(!ServiceDoctor.hintActionable(id, bare) && ServiceDoctor.actionCommands(id, bare).isEmpty(),
            "v1.0.1: the OEM guidance row has no command, so its copy link is hidden");
      } else {
        check(ServiceDoctor.hintActionable(id, bare), "nothing confirmed -> every command row is actionable: " + id);
        check(!ServiceDoctor.actionCommands(id, bare).isEmpty(), "nothing confirmed -> pure commands exist: " + id);
      }
      check(!ServiceDoctor.actionHint(id, bare).isEmpty(), "nothing confirmed -> hint exists: " + id);
    }
    check(ServiceDoctor.hintActionable(ServiceDoctor.CHECK_MONITOR, in) == (in.monitor != 0),
        "monitor row is actionable unless it is already off (0)");
    // v1.0.1: the copied text is the pure commands only, never the Korean guidance prose
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String id : ServiceDoctor.CHECK_IDS) {
        String cmd = ServiceDoctor.actionCommands(id, bare);
        if (cmd.isEmpty()) continue;
        check(cmd.contains("adb shell ") && !cmd.contains(Lang.t(code, "doctor_hint_permission_body").isEmpty() ? "\u0000" : "\u0001"),
            code + " actionCommands is made of adb shell commands only: " + id);
        for (String line : cmd.split("\n")) {
          check(line.startsWith("adb shell "), code + " actionCommands line is a runnable adb command: " + line);
        }
      }
    }
    Lang.setActive("ko");
    // 6 languages: no placeholder is left and the exact command is kept
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      for (String id : ServiceDoctor.CHECK_IDS) {
        for (ServiceDoctor.Check c : ServiceDoctor.checks(bare)) {
          if (!c.id.equals(id)) continue;
          String h = ServiceDoctor.actionHint(c, bare);
          check(!h.isEmpty() && !h.contains("%1$s") && !h.contains("%2$s") && !h.contains("%1$d"),
              code + " hint has no leftover placeholder: " + id);
          check(h.split("\n").length <= 4, code + " hint is at most 4 lines: " + id);
        }
      }
      for (String k : new String[] {"doctor_hint_title", "doctor_hint_open_desc", "doctor_hint_ok",
          "doctor_hint_copy_btn", "doctor_hint_copied", "doctor_hint_caption", "doctor_row_copy_btn",
          "doctor_row_copy_desc", "doctor_row_copied"}) {
        check(Lang.hasKey(k) && !Lang.t(code, k).equals(k), code + " translates " + k);
      }
      check(ServiceDoctor.actionHint(ServiceDoctor.CHECK_PERMISSION, bare).contains(PhantomProcess.adbGrantCommand()),
          code + " permission hint keeps the exact command");
      check(Lang.format(code, "doctor_row_copied", "X").contains("X") && Lang.format(code, "doctor_row_copy_desc", "X").contains("X")
              && Lang.format(code, "doctor_hint_open_desc", "X").contains("X"),
          code + " row copy / open descriptions keep the row title");
    }
    Lang.setActive("ko");

    // ---- 3. summaryReport v0.2.0: last check line, light recheck caption and 먼저 할 일
    ServiceDoctor.Inputs sr = summaryInputs();
    sr.androidRelease = "15";
    sr.sdkInt = 35;
    long now = 1_800_000_000_000L;
    sr.nowMs = now;
    sr.lastCheckMs = now - 1000L;
    String fresh = ServiceDoctor.summaryReport(sr);
    String[] freshLines = fresh.split("\n");
    eq(13, freshLines.length, "fresh summary = 4 header + last check + next step + 7 rows");
    eq(ServiceDoctor.lastCheckLine(sr.lastCheckMs), freshLines[4], "summary prints the same 마지막 점검 line as the card");
    eq(ServiceDoctor.nextStepLine(ServiceDoctor.checks(sr)), freshLines[5], "summary prints the same 먼저 할 일 line as the card");
    check(!fresh.contains(Lang.t("doctor_stale_never")) && !fresh.contains(Lang.t("doctor_stale_after")),
        "a fresh last check adds no recheck caption");
    sr.lastCheckMs = now - ServiceDoctor.STALE_AFTER_MS;
    String stale = ServiceDoctor.summaryReport(sr);
    eq(14, stale.split("\n").length, "stale summary adds the recheck caption line (4 + last + stale + next + 7)");
    check(stale.contains(Lang.t("doctor_stale_after")) && stale.contains(ServiceDoctor.lastCheckLine(sr.lastCheckMs)),
        "stale summary carries the last check line and the 24h caption");
    sr.lastCheckMs = 0L;
    String never = ServiceDoctor.summaryReport(sr);
    check(never.contains(Lang.t("doctor_stale_never")) && !never.contains("마지막 점검 · "),
        "never checked summary carries the light 'never checked' caption and no last-check line");
    eq(13, never.split("\n").length, "never-checked summary = 4 header + notice + next step + 7 rows");
    check(!fresh.contains("adb shell") && !stale.contains("adb shell") && !never.contains("adb shell"),
        "the copied summary never carries raw shell commands (fix hints stay in the dialog)");
    sr.lastCheckMs = BackupStamp.MAX_AT_MS + 999L;
    check(ServiceDoctor.summaryReport(sr).contains("마지막 점검 · ")
            && !ServiceDoctor.summaryReport(sr).contains("292278994"),
        "a corrupt future check time still prints the clamped last-check line");
    ServiceDoctor.Inputs inj = summaryInputs();
    inj.appVersion = "v0.2.0 access_token=abc123";
    check(!ServiceDoctor.summaryReport(inj).contains("abc123")
            && ServiceDoctor.summaryReport(inj).contains("access_token=[redacted]"),
        "secrets in the version are masked in the summary");
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      ServiceDoctor.Inputs s = summaryInputs();
      s.nowMs = now;
      s.lastCheckMs = now - 1000L;
      String t = ServiceDoctor.summaryReport(s);
      check(t.split("\n").length == 13 && t.contains(Lang.t(code, "doctor_next_step").split("%1\\$s")[0]),
          code + " summary keeps 13 lines and the next-step line");
      check(t.contains(Lang.t(code, OemGuide.nameKey(OemGuide.COLOROS))) && t.split("\n")[4].equals(ServiceDoctor.lastCheckLine(s.lastCheckMs)),
          code + " summary keeps OEM + last check lines");
    }
    Lang.setActive("ko");

    // ---- 4. MainActivity wiring: tappable next step, row tap, per-row quick copy, hint dialog, clear count
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("final ServiceDoctor.Check doctorNext = ServiceDoctor.nextStep(rows);")
            && docCard.contains("nextRow.setOnClickListener(v -> showDoctorHintDialog(doctorNext));")
            && docCard.contains("R.drawable.op_ic_expand_more")
            && docCard.contains("Lang.f(\"doctor_hint_open_desc\", doctorNextStep)")
            && docCard.contains("nextRow.setContentDescription("),
        "the 먼저 할 일 line is a tappable row (expand icon + TalkBack description) that opens the hint dialog");
    String rowM = methodBody(main, "private void doctorRow(LinearLayout card, final ServiceDoctor.Check c)");
    check(rowM.contains("row.setOnClickListener(v -> showDoctorHintDialog(c));")
            && rowM.contains("if (ServiceDoctor.hintActionable(c, doctorInputs()) && !rowCommands.isEmpty()) {")
            && rowM.contains("final String rowCommands = ServiceDoctor.actionCommands(c, doctorInputs());")
            && rowM.contains("Lang.f(\"doctor_row_copy_desc\", Lang.t(c.titleKey))")
            && rowM.contains("copyText(rowCommands, Lang.f(\"doctor_row_copied\", Lang.t(c.titleKey)))")
            && !rowM.contains("copyText(rowHint"),
        "each row opens the hint dialog and actionable rows copy only the pure commands (v1.0.1)");
    String dlg = methodBody(main, "private void showDoctorHintDialog(final ServiceDoctor.Check c)");
    check(dlg.contains("final String hint = ServiceDoctor.actionHint(c, in);")
            && dlg.contains("final String commands = ServiceDoctor.actionCommands(c, in);")
            && dlg.contains("dialogBox()") && dlg.contains("Lang.t(\"doctor_hint_title\")")
            && dlg.contains("Views.output(box, hint)") && dlg.contains("dialogOutput(out)")
            && dlg.contains("Lang.t(\"doctor_hint_caption\")")
            && dlg.contains("Lang.t(\"doctor_hint_copy_only\")")
            && dlg.contains("copyText(commands, Lang.t(\"doctor_hint_copied\"))")
            && dlg.contains("if (!commands.isEmpty()) {")
            && dlg.contains("Lang.t(\"doctor_hint_copy_btn\")") && dlg.contains("Lang.t(\"update_close\")")
            && dlg.contains("dialogButtons()") && dlg.contains("buildDialog(box, buttons)")
            && dlg.contains("presentDialog(dialog)") && dlg.contains("applyDialogWindow(dialog);")
            && dlg.contains("isDestroyed() || isFinishing()"),
        "showDoctorHintDialog shows the guidance but its [복사] button copies only the pure commands (v1.0.1)");
    check(!dlg.contains("Toast.makeText") && !dlg.contains("exec(" ) && !dlg.contains("Runtime.getRuntime"),
        "the hint dialog never runs a command");
    String di = methodBody(main, "private ServiceDoctor.Inputs doctorInputs()");
    check(di.contains("in.lastCheckMs = doctorLastCheckMs;") && di.contains("in.adbShellKind = adbShellKind;"),
        "doctorInputs feeds the persisted last check time and the chosen PC terminal kind");
    String clr = methodBody(main, "private void showClearHistoryDialog()");
    check(clr.contains("int histCount = PhantomGuard.history(this).size();")
            && clr.contains("Lang.f(\"hist_clear_body_count\", histCount)")
            && clr.contains("Lang.t(\"hist_clear_body\")") && clr.contains("PhantomGuard.clearHistory(this)")
            && clr.contains("Lang.t(\"hist_cleared\")"),
        "the clear-history confirmation names how many entries it removes and keeps the cancel flow");
    for (String code : Lang.CODES) {
      check(Lang.format(code, "hist_clear_body_count", 3).contains("3")
              && !Lang.format(code, "hist_clear_body_count", 3).equals("hist_clear_body_count"),
          code + " hist_clear_body_count formats the count");
    }
    check(main.contains("buildKeepAliveSection(notifyTools);")
            && methodBody(main, "private void buildKeepAliveSection(LinearLayout card)").contains("BatteryWhitelist.keepAliveScript(valid)"),
        "the tracked list card hosts the v0.2.0 keep-alive command block (v1.0.2: inside the notifyTools disclosure)");

    // ---- 5. cross-app audit: Diagnostic secret masking (underscore/hyphen/camelCase, no newline swallow)
    for (String k : new String[] {"access_token", "refresh_token", "client_secret", "id_token", "my_password"}) {
      eq(k + "=[redacted]", Diagnostic.redactSensitive(k + "=abc123"), "listed prefixed key stays masked: " + k);
    }
    eq("x-api-key=[redacted]", Diagnostic.redactSensitive("x-api-key: abcdef"), "x-api-key stays masked");
    eq("x-session-id=[redacted]", Diagnostic.redactSensitive("x-session-id=abcdef"), "x-session-id stays masked");
    for (String k : new String[] {"access_token_v2", "refresh_token-1", "client_secret_key", "id_token_hint",
        "my_password_2", "x-api-key-v2", "x-session-id-2", "x-api-key_id"}) {
      eq(k + "=[redacted]", Diagnostic.redactSensitive(k + "=abc123"),
          "underscore/hyphen suffix segment after the secret word is masked: " + k);
    }
    eq("token=[redacted]", Diagnostic.redactSensitive("token[]=abc123"), "a bracketed array key is masked");
    eq("access_token=[redacted]", Diagnostic.redactSensitive("access_token[0]=abc123"), "an indexed array key is masked");
    for (String k : new String[] {"accessToken", "refreshToken", "clientSecret", "idToken", "myPassword",
        "sessionId", "mySessionId", "xApiKey", "privateKey", "my_accessToken"}) {
      eq(k + "=[redacted]", Diagnostic.redactSensitive(k + "=abc123"), "camelCase secret key is masked: " + k);
    }
    eq("mytoken=5", Diagnostic.redactSensitive("mytoken=5"), "a lowercase word ending in token is untouched");
    eq("tokenize this input", Diagnostic.redactSensitive("tokenize this input"), "ordinary text stays untouched");
    eq("access control list", Diagnostic.redactSensitive("access control list"), "access prose stays untouched");
    // the separator blanks are [ \\t] only: no mask may cross a line break and swallow the next line
    eq("secret=\nnextline value", Diagnostic.redactSensitive("secret=\nnextline value"),
        "an empty value before a newline does not swallow the next line");
    eq("token:\n  abcdef", Diagnostic.redactSensitive("token:\n  abcdef"), "a key: with the value on the next line stays as-is");
    eq("password\n= hunter2", Diagnostic.redactSensitive("password\n= hunter2"), "a key and '=' on different lines do not merge");
    String nlAuth = Diagnostic.redactSensitive("auth =\n bearer xyz");
    check(nlAuth.contains("\n") && nlAuth.contains("bearer xyz"), "auth = before a newline keeps the next line intact");
    String bearerNl = Diagnostic.redactSensitive("Authorization: Bearer\nABCdef1234567890");
    check(bearerNl.equals("Authorization=[redacted]\nABCdef1234567890"),
        "Bearer followed by a newline masks only the Bearer word on its own line");
    String pipeNl = Diagnostic.redactSensitive("x |\nsu -c id");
    check(pipeNl.startsWith("x |\n") && pipeNl.contains("[shell command]"),
        "a pipe at line end does not swallow the next line (su -c on the next line is masked on its own)");
    eq("adb\nshell id", Diagnostic.redactSensitive("adb\nshell id"), "adb and shell on different lines are not one command");
    check(Diagnostic.redactSensitive("secret = topsecret").equals("secret=[redacted]"),
        "same-line blanks around = are still masked");
    check(Diagnostic.redactSensitive("api_key\t=\tXYZ999").equals("api_key=[redacted]"),
        "tabs around = are still masked");

    // ---- 6. v0.1.18 new-code bug: OemGuide.cleanRelease validated only the 12-char prefix
    eq("OPPO · ColorOS · Android (API 35)", OemGuide.deviceLine(OemGuide.COLOROS, "15.0.0.12345@evil", 35),
        "an invalid character just past the 12-char bound rejects the whole release token");
    check(OemGuide.deviceLine(OemGuide.COLOROS, "15.0.0.12345 (beta)", 35).equals("OPPO · ColorOS · Android (API 35)"),
        "a space + suffix release token is rejected too");
    check(OemGuide.deviceLine(OemGuide.COLOROS, "15.0.0.123456789", 35).contains("Android 15.0.0.12345 (API 35)"),
        "a long valid token is still trimmed to DEVICE_RELEASE_CHARS");
    String longValid = "15.0.0." + rep('1', 90);
    check(OemGuide.deviceLine(OemGuide.COLOROS, longValid, 35).contains("Android 15.0.0.11111 (API 35)"),
        "a valid token longer than the fold cap is still accepted and trimmed");
    String longBad = "15.0.0.12345" + rep('1', 80) + "@";
    check(OemGuide.deviceLine(OemGuide.COLOROS, longBad, 35).length() > 0, "a very long token never throws");
  }

  /**
   * v0.2.0: unified full ADB script (AdbDoctor.fullScript · FullScript), the self-found Doze test
   * helpers, the Service Doctor 전체 / 조치 필요 filter helpers, the sync-hint consistency fix
   * (no "already confirmed" without su) and the PascalCase secret-key masking fix.
   */
  private static void v020Audit() throws Exception {
    Lang.setActive("ko");
    String main = read("src/dev/warage/padguard/MainActivity.java");

    // ---- 1. Doze test helpers (self-found): three copy-only lines
    eq(3, AdbDoctor.DOZE_TEST_LINES, "the Doze test block has three lines");
    eq("adb shell dumpsys deviceidle force-idle", AdbDoctor.dozeForceIdle(), "force-idle line");
    eq("adb shell dumpsys deviceidle get deep", AdbDoctor.dozeDeepState(), "get deep line");
    eq("adb shell dumpsys deviceidle unforce", AdbDoctor.dozeUnforce(), "unforce line");
    eq(AdbDoctor.dozeForceIdle() + "\n" + AdbDoctor.dozeDeepState() + "\n" + AdbDoctor.dozeUnforce(),
        AdbDoctor.dozeTestScript(), "dozeTestScript joins the three helpers");
    eq(3, AdbDoctor.dozeTestScript().split("\n").length, "Doze test script is 3 lines");
    for (String line : AdbDoctor.dozeTestScript().split("\n")) {
      check(line.startsWith("adb shell ") && !line.contains("|") && !line.contains(";") && !line.contains("&"),
          "Doze test line is a plain ready-to-paste adb command: " + line);
    }

    // ---- 2. AdbDoctor.fullScript: manual fixes + tracker keep-alive + read-only checks
    ServiceDoctor.Inputs clear = summaryInputs();
    clear.sdkInt = 35;
    AdbDoctor.FullScript checksOnly =
        AdbDoctor.fullScript(clear, java.util.Collections.emptyList(), PhantomProcess.SHELL_CMD);
    check(checksOnly.onlyChecks() && checksOnly.fixLines == 0 && checksOnly.checkLines == AdbDoctor.READ_CHECKS
            && checksOnly.manualAdbItems == 0 && checksOnly.manualOtherItems == 1 && checksOnly.trackedApps == 0
            && checksOnly.shellKind == PhantomProcess.SHELL_CMD && checksOnly.lines() == AdbDoctor.READ_CHECKS,
        "a fully confirmed device with no tracked apps yields only the four read-only checks (OEM row counted as manual-other)");
    eq(AdbDoctor.checkScript(35, PhantomProcess.SHELL_CMD), checksOnly.text,
        "the check-only full script is exactly AdbDoctor.checkScript in the chosen terminal");

    // three manual rows with ADB fixes (permission, battery, background) + the always-manual OEM row.
    // monitor = 1 (restriction on, a confirmed reading) must NOT add a lift toggle.
    ServiceDoctor.Inputs problems = summaryInputs();
    problems.sdkInt = 35;
    problems.adbGranted = false;
    problems.monitor = 1;
    problems.batteryIgnoring = false;
    problems.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    problems.standbyBucket = ServiceDoctor.BUCKET_RARE;
    AdbDoctor.FullScript fixed = AdbDoctor.fullScript(problems, null, PhantomProcess.SHELL_CMD);
    eq(3, fixed.manualAdbItems, "permission + battery + background are the three manual ADB items");
    eq(1, fixed.manualOtherItems, "the OEM row is the one manual item without a PC ADB command");
    eq(0, fixed.trackedApps, "null tracked list -> no tracked apps");
    eq(4, fixed.fixLines, "four fix lines: grant, battery allow-list, app-op allow, bucket active");
    eq(AdbDoctor.READ_CHECKS, fixed.checkLines, "four read-only check lines follow the fixes");
    String[] fl = fixed.text.split("\n");
    eq(8, fl.length, "full script = 4 fixes + 4 checks");
    eq(PhantomProcess.adbGrantCommand(), fl[0], "line 1 grants WRITE_SECURE_SETTINGS");
    eq(AdbDoctor.batteryWhitelistAdd(), fl[1], "line 2 adds PadGuard to the Doze allow-list");
    eq(AdbDoctor.bgAppOpAllow(), fl[2], "line 3 allows RUN_ANY_IN_BACKGROUND");
    eq(AdbDoctor.standbyBucketActive(), fl[3], "line 4 sets the standby bucket active");
    for (int i = 4; i < 8; i++) {
      eq(AdbDoctor.checkScript(35, PhantomProcess.SHELL_CMD).split("\n")[i - 4], fl[i], "check line " + (i - 4) + " matches checkScript");
    }
    check(!fixed.text.contains("settings put global") && !fixed.text.contains(PhantomProcess.KEY_MONITOR),
        "a confirmed monitor=1 row never adds a restriction-lifting toggle to the script");

    // tracked apps: valid, de-duplicated, three lines each, placed between fixes and checks
    List<String> tracked =
        java.util.Arrays.asList("com.kakao.talk", "com.kakao.talk", "bad;pkg", "com.ok.app", null, "com.x\ny");
    AdbDoctor.FullScript withApps = AdbDoctor.fullScript(clear, tracked, PhantomProcess.SHELL_CMD);
    eq(2, withApps.trackedApps, "two valid unique tracked apps (dupe, metachar and null skipped)");
    eq(6, withApps.fixLines, "three keep-alive lines per tracked app");
    eq(AdbDoctor.READ_CHECKS, withApps.checkLines, "checks stay at the end");
    eq(10, withApps.lines(), "6 keep-alive lines + 4 check lines");
    String[] wa = withApps.text.split("\n");
    eq("adb shell cmd appops set com.kakao.talk RUN_ANY_IN_BACKGROUND allow", wa[0], "first app app-op line");
    eq("adb shell am set-standby-bucket com.kakao.talk active", wa[1], "first app bucket line");
    eq("adb shell dumpsys deviceidle whitelist +com.kakao.talk", wa[2], "first app whitelist line");
    eq("adb shell cmd appops set com.ok.app RUN_ANY_IN_BACKGROUND allow", wa[3], "second app app-op line");
    eq("adb shell am set-standby-bucket com.ok.app active", wa[4], "second app bucket line");
    eq("adb shell dumpsys deviceidle whitelist +com.ok.app", wa[5], "second app whitelist line");
    eq(AdbDoctor.batteryWhitelistRead(PhantomProcess.SHELL_CMD), wa[6], "CMD check line uses findstr");

    // the terminal chip changes only the piped battery check line; fixes stay identical
    AdbDoctor.FullScript ps = AdbDoctor.fullScript(clear, tracked, PhantomProcess.SHELL_POWERSHELL);
    AdbDoctor.FullScript sh = AdbDoctor.fullScript(clear, tracked, PhantomProcess.SHELL_POSIX);
    eq(PhantomProcess.SHELL_POWERSHELL, ps.shellKind, "PowerShell kind is kept");
    eq(PhantomProcess.SHELL_POSIX, sh.shellKind, "POSIX kind is kept");
    check(ps.text.split("\n")[6].contains("| Select-String dev.warage.padguard"), "PowerShell check line uses Select-String");
    check(sh.text.split("\n")[6].equals("adb shell \"dumpsys deviceidle whitelist | grep dev.warage.padguard\""),
        "POSIX check line pipes into device grep inside the quotes");
    for (int i = 0; i < 6; i++) {
      eq(wa[i], ps.text.split("\n")[i], "PowerShell keeps fix line " + i + " unchanged");
      eq(wa[i], sh.text.split("\n")[i], "POSIX keeps fix line " + i + " unchanged");
    }
    eq(AdbDoctor.fullScript(clear, tracked, 99).shellKind, PhantomProcess.SHELL_CMD,
        "an unknown terminal kind falls back to CMD");

    // duplicates between the PadGuard fixes and a tracked PadGuard package collapse to one line
    AdbDoctor.FullScript dedup =
        AdbDoctor.fullScript(problems, java.util.Arrays.asList("dev.warage.padguard", "dev.warage.padguard"), PhantomProcess.SHELL_CMD);
    eq(1, dedup.trackedApps, "PadGuard itself as a tracked app counts once");
    eq(4, dedup.fixLines, "keep-alive lines already in the fixes are not repeated");
    eq(1, count(dedup.text, "RUN_ANY_IN_BACKGROUND allow"), "the app-op allow line appears only once");
    eq(1, count(dedup.text, "whitelist +dev.warage.padguard"), "the allow-list line appears only once");
    eq(0, count(dedup.text, "\n\n") + (dedup.text.startsWith("\n") ? 1 : 0), "no blank lines in the script");

    // shell-metacharacter payloads in the tracked list are dropped whole
    List<String> payload =
        java.util.Arrays.asList(
            "com.a;reboot", "com.b && rm", "com.c`id`", "com.d$(id)", "com.e|cat", "com.f'quote'",
            "com.g\"quote\"", "com.h\nnext", "com.i\r\nx", " com.j", "com..k", "1com.l", "com.m\\x");
    AdbDoctor.FullScript safe = AdbDoctor.fullScript(clear, payload, PhantomProcess.SHELL_CMD);
    eq(0, safe.trackedApps, "every metacharacter payload is rejected as a package name");
    eq(checksOnly.text, safe.text, "no payload reaches the copied script");
    for (String bad : new String[] {";reboot", "&&", "`id`", "$(id)", "|cat", "'quote'", "\"quote\"", "\r"}) {
      check(!safe.text.contains(bad), "the script never carries the payload fragment: " + bad);
    }

    // null inputs / null list / unknown terminal never throw
    AdbDoctor.FullScript nothing = AdbDoctor.fullScript(null, null, 123);
    eq(2, nothing.manualAdbItems, "default inputs: permission + battery are the manual ADB items");
    eq(1, nothing.manualOtherItems, "default inputs: the OEM row is manual-other");
    eq(2, nothing.fixLines, "default inputs: grant + battery allow-list only (monitor/root/bg are unknown, not manual)");
    eq(AdbDoctor.READ_CHECKS, nothing.checkLines, "default inputs: the four read checks close the script");
    eq(6, nothing.lines(), "default inputs: 2 fixes + 4 checks");
    eq(PhantomProcess.SHELL_CMD, nothing.shellKind, "an unknown terminal kind falls back to CMD (normalizeShell)");

    // ---- 3. Service Doctor 전체 / 조치 필요 filter (v0.2.0)
    eq(7, ServiceDoctor.FILTER_MIN_ROWS, "the filter chips start at seven rows");
    eq(ServiceDoctor.CHECK_IDS.length, ServiceDoctor.FILTER_MIN_ROWS, "the seven core checks reach the threshold");
    List<ServiceDoctor.Check> clearRows = ServiceDoctor.checks(summaryInputs());
    eq(7, clearRows.size(), "seven checklist rows");
    eq(1, ServiceDoctor.attentionCount(clearRows), "all confirmed -> only the always-manual OEM row needs attention");
    List<ServiceDoctor.Check> clearAttention = ServiceDoctor.filterRows(clearRows, true);
    eq(1, clearAttention.size(), "조치 필요 shows the single non-OK row");
    eq(ServiceDoctor.CHECK_OEM, clearAttention.get(0).id, "the 조치 필요 row is the OEM row");
    eq(7, ServiceDoctor.filterRows(clearRows, false).size(), "전체 keeps all seven rows");
    ServiceDoctor.Inputs bareIn = new ServiceDoctor.Inputs();
    List<ServiceDoctor.Check> bareRows = ServiceDoctor.checks(bareIn);
    eq(7, ServiceDoctor.attentionCount(bareRows), "nothing confirmed -> all seven rows need attention");
    List<ServiceDoctor.Check> bareAttention = ServiceDoctor.filterRows(bareRows, true);
    eq(7, bareAttention.size(), "조치 필요 keeps every non-OK row");
    for (int i = 0; i < bareRows.size(); i++) {
      eq(bareRows.get(i).id, bareAttention.get(i).id, "filter keeps checklist order at item " + i);
      eq(bareRows.get(i).id, ServiceDoctor.filterRows(bareRows, false).get(i).id, "전체 keeps checklist order at item " + i);
      check(ServiceDoctor.needsAttention(bareAttention.get(i)) && bareAttention.get(i).state != ServiceDoctor.STATE_OK,
          "only non-OK rows are in the 조치 필요 list: " + bareRows.get(i).id);
    }
    ServiceDoctor.Inputs oneFixed = summaryInputs();
    oneFixed.batteryIgnoring = false;
    oneFixed.adbGranted = false;
    eq(3, ServiceDoctor.attentionCount(ServiceDoctor.checks(oneFixed)), "two manual readings + OEM -> three attention rows");
    List<ServiceDoctor.Check> two = ServiceDoctor.filterRows(ServiceDoctor.checks(oneFixed), true);
    eq(3, two.size(), "조치 필요 count matches attentionCount");
    eq(ServiceDoctor.CHECK_PERMISSION, two.get(0).id, "the permission row stays first");
    eq(ServiceDoctor.CHECK_BATTERY, two.get(1).id, "the battery row follows in checklist order");
    eq(ServiceDoctor.CHECK_OEM, two.get(2).id, "the OEM row closes the filtered list");
    eq(0, ServiceDoctor.filterRows(null, true).size(), "null rows -> empty filtered list");
    eq(0, ServiceDoctor.attentionCount(null), "null rows -> zero attention");
    check(!ServiceDoctor.needsAttention(null), "null check is never attention");
    check(!ServiceDoctor.needsAttention(clearRows.get(0)), "a confirmed row is not attention");
    check(ServiceDoctor.needsAttention(clearAttention.get(0)), "a manual row is attention");

    // ---- 4. sync hint consistency fix: no "already confirmed" without su
    ServiceDoctor.Inputs stale = summaryInputs();
    stale.rootCached = false;
    stale.sync = PhantomProcess.SYNC_PERSISTENT;
    ServiceDoctor.Check staleSync = null;
    for (ServiceDoctor.Check c : ServiceDoctor.checks(stale)) {
      if (ServiceDoctor.CHECK_SYNC.equals(c.id)) staleSync = c;
    }
    eq(ServiceDoctor.STATE_UNKNOWN, staleSync.state, "without su the sync row is honestly unknown even if a persistent reading was carried");
    check(!ServiceDoctor.actionHint(staleSync, stale).equals(Lang.t("doctor_hint_ok")),
        "without su the sync hint is not 'already confirmed'");
    check(ServiceDoctor.actionHint(staleSync, stale).contains("device_config get_sync_disabled_for_tests")
            && ServiceDoctor.actionHint(staleSync, stale).contains(AdbDoctor.syncPersist()),
        "without su the sync hint shows the read + persist commands");
    check(ServiceDoctor.hintActionable(staleSync, stale), "without su the sync row keeps its copy link");
    ServiceDoctor.Inputs okSync = summaryInputs();
    ServiceDoctor.Check goodSync = null;
    for (ServiceDoctor.Check c : ServiceDoctor.checks(okSync)) {
      if (ServiceDoctor.CHECK_SYNC.equals(c.id)) goodSync = c;
    }
    eq(ServiceDoctor.STATE_OK, goodSync.state, "with su + persistent the sync row is confirmed");
    eq(Lang.t("doctor_hint_ok"), ServiceDoctor.actionHint(goodSync, okSync), "with su + persistent the hint is 'already confirmed'");
    check(!ServiceDoctor.hintActionable(goodSync, okSync), "with su + persistent the sync row has no copy link");
    // every row's hinted 'already confirmed' agrees with its traffic-light state rule
    for (ServiceDoctor.Check c : ServiceDoctor.checks(stale)) {
      if (ServiceDoctor.actionHint(c, stale).equals(Lang.t("doctor_hint_ok"))) {
        eq(ServiceDoctor.STATE_OK, c.state, "a row that says 'already confirmed' is confirmed: " + c.id);
      }
    }
    for (ServiceDoctor.Check c : ServiceDoctor.checks(okSync)) {
      if (ServiceDoctor.actionHint(c, okSync).equals(Lang.t("doctor_hint_ok"))) {
        eq(ServiceDoctor.STATE_OK, c.state, "a row that says 'already confirmed' is confirmed: " + c.id);
      }
    }

    // ---- 5. Diagnostic PascalCase prefix fix (v0.2.0 audit)
    for (String k : new String[] {"AccessToken", "RefreshToken", "ClientSecret", "NewPassword",
        "MySessionId", "XApiKey", "AppSecret", "IdToken", "AuthToken", "MyAccessToken",
        "MySessionID", "MyapiKey", "mySessionID"}) {
      eq(k + "=[redacted]", Diagnostic.redactSensitive(k + "=abc123"), "PascalCase / camel secret key is masked: " + k);
    }
    eq("\"AccessToken=[redacted]", Diagnostic.redactSensitive("\"AccessToken\":\"abc123\""),
        "a JSON-quoted PascalCase key is masked");
    eq("ClientSecret: [redacted]".replace(": ", "="), Diagnostic.redactSensitive("ClientSecret: abc123"),
        "a PascalCase key with a colon is masked too");
    for (String plain : new String[] {"Secretary=5", "PasswordManager=5", "SessionIdle=5", "tokenize this input",
        "mytoken=5", "access control list", "SignatureAlgorithm=sha"}) {
      eq(plain, Diagnostic.redactSensitive(plain), "ordinary text stays untouched: " + plain);
    }

    // ---- 6. MainActivity wiring: filter chips, full ADB script block + dialog, Doze test block
    String docCard = methodBody(main, "private void buildServiceDoctorCard(LinearLayout page)");
    check(docCard.contains("ServiceDoctor.attentionCount(rows)") && docCard.contains("ServiceDoctor.FILTER_MIN_ROWS")
            && docCard.contains("ServiceDoctor.filterRows(rows, doctorOnlyAttention)")
            && docCard.contains("ServiceDoctor.filterAllLabel(rows.size())")
            && docCard.contains("ServiceDoctor.filterAttentionLabel(doctorAttention)")
            && docCard.contains("setDoctorFilter(false)") && docCard.contains("setDoctorFilter(true)")
            && docCard.contains("Views.chipState(allChip, Lang.t(\"doctor_filter_all_desc\"), !doctorOnlyAttention)")
            && docCard.contains("Views.chipState(attnChip, Lang.t(\"doctor_filter_attention_desc\"), doctorOnlyAttention)"),
        "the Service Doctor card wires the compact 전체 / 조치 필요 chips through the shared filter helpers");
    check(docCard.indexOf("Lang.t(\"doctor_legend\")") < docCard.indexOf("doctor_filter_all_desc")
            && docCard.indexOf("doctor_filter_attention_desc") < docCard.indexOf("doctorRow(card, doctorVisible.get(i))")
            && docCard.indexOf("doctorRow(card, doctorVisible.get(i))") < docCard.indexOf("showFullAdbScriptDialog()"),
        "the card order is legend -> filter chips -> filtered rows -> full ADB script block");
    check(docCard.contains("AdbDoctor.fullScript(doctorInputs(), trackedInstalledPackages(), adbShellKind)")
            && docCard.contains("Lang.t(\"adb_full_title\")") && docCard.contains("Lang.t(\"doctor_grid_script\")")
            && docCard.contains("Lang.t(\"doctor_grid_script_copy\")") && docCard.contains("doctorFull.text")
            && docCard.contains("() -> showFullAdbScriptDialog()") && docCard.contains("doctorFull.onlyChecks()")
            && docCard.contains("Lang.t(\"adb_full_empty\")") && docCard.contains("Lang.f(\"adb_full_caption\", doctorFull.manualAdbItems, doctorFull.trackedApps)"),
        "the full ADB script block summarises the counts and the 2x2 grid opens the dialog / copies the script (v1.0.1)");
    String setFilter = methodBody(main, "private void setDoctorFilter(boolean onlyAttention)");
    check(setFilter.contains("doctorOnlyAttention = onlyAttention;") && setFilter.contains("render();"),
        "setDoctorFilter updates the state and re-renders");
    check(main.contains("out.putBoolean(\"doctorOnlyAttention\", doctorOnlyAttention);")
            && main.contains("doctorOnlyAttention = state.getBoolean(\"doctorOnlyAttention\", false);"),
        "the checklist filter survives rotation via the saved state");
    String fullDlg = methodBody(main, "private void showFullAdbScriptDialog()");
    check(fullDlg.contains("AdbDoctor.fullScript(in, trackedInstalledPackages(), adbShellKind)")
            && fullDlg.contains("Lang.t(\"adb_full_overline\")") && fullDlg.contains("Lang.t(\"adb_full_title\")")
            && fullDlg.contains("PhantomProcess.SHELL_CMD") && fullDlg.contains("PhantomProcess.SHELL_POWERSHELL") && fullDlg.contains("PhantomProcess.SHELL_POSIX")
            && fullDlg.contains("chooseAdbShellKind(kind);") && fullDlg.contains("showFullAdbScriptDialog();")
            && fullDlg.contains("Views.output(box, full.text)") && fullDlg.contains("dialogOutput(out)")
            && fullDlg.contains("Lang.t(\"adb_full_note\")") && fullDlg.contains("adb_full_manual_note")
            && fullDlg.contains("copyText(full.text, Lang.t(\"adb_full_copied\"))") && fullDlg.contains("Lang.t(\"adb_full_copy_btn\")")
            && fullDlg.contains("Lang.t(\"update_close\")") && fullDlg.contains("dialogBox()") && fullDlg.contains("dialogButtons()")
            && fullDlg.contains("buildDialog(box, buttons)") && fullDlg.contains("presentDialog(dialog)") && fullDlg.contains("applyDialogWindow(dialog);")
            && fullDlg.contains("isDestroyed() || isFinishing()"),
        "showFullAdbScriptDialog: opaque capped dialog, CMD/PowerShell/Shell chips, selectable script, [전체 복사] + [닫기]");
    check(!fullDlg.contains("Toast.makeText") && !fullDlg.contains("exec(") && !fullDlg.contains("ProcessBuilder") && !fullDlg.contains("Runtime"),
        "the full ADB script dialog never runs a command");
    String ti = methodBody(main, "private List<String> trackedInstalledPackages()");
    check(ti.contains("BatteryWhitelist.validPackages(installed)") && ti.contains("AppCatalog.isInstalled(this, pkg)")
            && ti.contains("trackedRows"),
        "trackedInstalledPackages reuses the Notify snapshot, falls back to PackageManager and validates via validPackages");
    String perm = methodBody(main, "private void buildGuardPermissionCard(LinearLayout page)");
    check(perm.contains("AdbDoctor.dozeTestScript()") && perm.contains("AdbDoctor.dozeForceIdle()") && perm.contains("AdbDoctor.dozeUnforce()")
            && perm.contains("Lang.t(\"adb_doze_label\")") && perm.contains("Lang.t(\"adb_doze_enter_copy\")") && perm.contains("Lang.t(\"adb_doze_exit_copy\")")
            && perm.contains("Lang.t(\"adb_doze_caption\")"),
        "the ADB / ROOT card shows the three-line Doze test and the enter / exit copy buttons");
    check(perm.indexOf("adb_recover_caption") < perm.indexOf("adb_doze_label") && !perm.contains("exec(") && !perm.contains("ProcessBuilder"),
        "the Doze test block sits after the recovery block and never executes a command");
    check(!main.contains("Runtime.getRuntime().exec") && !main.contains("ProcessBuilder("),
        "MainActivity still never executes a shell command");
    for (String k : new String[] {"doctor_filter_all", "doctor_filter_attention", "doctor_filter_all_desc",
        "doctor_filter_attention_desc", "doctor_filter_empty", "adb_full_overline", "adb_full_title", "adb_full_btn",
        "adb_full_caption", "adb_full_empty", "adb_full_note", "adb_full_manual_note", "adb_full_copy_btn", "adb_full_copied",
        "adb_doze_label", "adb_doze_enter_copy", "adb_doze_exit_copy", "adb_doze_caption"}) {
      check(Lang.hasKey(k), "v0.2.0 key exists: " + k);
      for (String code : Lang.CODES) {
        check(!Lang.t(code, k).equals(k), code + " translates " + k);
      }
    }
    for (String code : Lang.CODES) {
      Lang.setActive(code);
      check(ServiceDoctor.filterAllLabel(7).contains("7") && ServiceDoctor.filterAttentionLabel(3).contains("3")
              && !ServiceDoctor.filterAllLabel(7).contains("%") && !ServiceDoctor.filterAttentionLabel(3).contains("%"),
          code + " filter chip labels format the count with no leftover placeholder");
      check(Lang.format(code, "adb_full_caption", 1, 2).contains("1") && Lang.format(code, "adb_full_caption", 1, 2).contains("2")
              && !Lang.format(code, "adb_full_caption", 1, 2).contains("%"),
          code + " adb_full_caption formats both counts");
      check(Lang.format(code, "adb_full_manual_note", 2).contains("2") && !Lang.format(code, "adb_full_manual_note", 2).contains("%"),
          code + " adb_full_manual_note formats the manual-other count");
    }
    Lang.setActive("ko");
  }


  /**
   * v1.0.1 audit: RomGuide (domestic OPD2515 vs global OPD2516 menu names), the honest 3-source
   * evaluateFull verdict (Global switch + DeviceConfig + real ActivityManager value), previous
   * DeviceConfig restore, the pure-command copies (ServiceDoctor.actionCommands), the Shizuku
   * bridge source contract, the 2x2 Service Doctor grid labels at 360 dp in six languages, and
   * the permission-guide UI wiring / manifest / string-table pins.
   */
  private static void v101Audit() throws Exception {
    Lang.setActive("ko");

    // ---- 1. RomGuide detection + menu names
    eq(RomGuide.ROM_CHINA, RomGuide.detect("OPD2515", "", ""), "model OPD2515 is the China ROM");
    eq(RomGuide.ROM_GLOBAL, RomGuide.detect("OPD2516", "", ""), "model OPD2516 is the Global ROM");
    eq(RomGuide.ROM_GLOBAL, RomGuide.detect("", "OPD2516_17.0.1.200(EX01)", ""), "EX01 build tag is Global");
    eq(RomGuide.ROM_CHINA, RomGuide.detect("", "OPD2515_11.0.0(CN01)", ""), "CN01 build tag is China");
    eq(RomGuide.ROM_CHINA, RomGuide.detect("", "", "oplus_rom_cn01"), "oplus rom CN01 is China");
    eq(RomGuide.ROM_GLOBAL, RomGuide.detect("", "", "oplus_rom_ex01"), "oplus rom EX01 is Global");
    eq(RomGuide.ROM_GLOBAL, RomGuide.detect("opd2516", "generic", ""), "detection is case-insensitive");
    eq(RomGuide.ROM_UNKNOWN, RomGuide.detect("", "", ""), "nothing recognised -> unknown");
    eq(RomGuide.ROM_UNKNOWN, RomGuide.detect(null, null, null), "null inputs -> unknown");
    eq(RomGuide.ROM_CHINA, RomGuide.detect("OPD2515", "OPD2516(EX01)", ""), "model wins over a build tag");
    eq("Disable permission monitoring", RomGuide.MENU_CHINA, "China ROM menu name");
    eq("Disable system optimization", RomGuide.MENU_GLOBAL, "Global ROM menu name");
    eq("persist.sys.permission.enable", RomGuide.PROP_PERMISSION_ENABLE, "Global ROM system property");
    eq(1, RomGuide.menuNames(RomGuide.ROM_CHINA).length, "China ROM shows one menu");
    eq(RomGuide.MENU_CHINA, RomGuide.menuNames(RomGuide.ROM_CHINA)[0], "China ROM menu = Disable permission monitoring");
    eq(RomGuide.MENU_GLOBAL, RomGuide.menuNames(RomGuide.ROM_GLOBAL)[0], "Global ROM menu = Disable system optimization");
    eq(2, RomGuide.menuNames(RomGuide.ROM_UNKNOWN).length, "uncertain device shows both menu names (never one guess)");
    check(RomGuide.showsBothMenus(RomGuide.ROM_UNKNOWN) && !RomGuide.showsBothMenus(RomGuide.ROM_CHINA)
            && !RomGuide.showsBothMenus(RomGuide.ROM_GLOBAL), "showsBothMenus only for an unknown ROM");
    for (int rom : new int[] {RomGuide.ROM_UNKNOWN, RomGuide.ROM_CHINA, RomGuide.ROM_GLOBAL}) {
      for (String code : Lang.CODES) {
        check(Lang.hasKey(RomGuide.guideKey(rom)) && !Lang.t(code, RomGuide.guideKey(rom)).equals(RomGuide.guideKey(rom)),
            code + " translates " + RomGuide.guideKey(rom));
        check(Lang.hasKey(RomGuide.romLabelKey(rom)) && !Lang.t(code, RomGuide.romLabelKey(rom)).equals(RomGuide.romLabelKey(rom)),
            code + " translates " + RomGuide.romLabelKey(rom));
      }
    }
    for (String code : Lang.CODES) {
      check(Lang.t(code, RomGuide.guideKey(RomGuide.ROM_CHINA)).contains(RomGuide.MENU_CHINA),
          code + " China guidance names the menu in English");
      check(Lang.t(code, RomGuide.guideKey(RomGuide.ROM_GLOBAL)).contains(RomGuide.MENU_GLOBAL),
          code + " Global guidance names the menu in English");
      check(Lang.t(code, RomGuide.guideKey(RomGuide.ROM_GLOBAL)).contains(RomGuide.PROP_PERMISSION_ENABLE),
          code + " Global guidance names the persist.sys.permission.enable property");
    }

    // ---- 2. evaluateFull: the honest 3-source verdict
    PhantomProcess.State f0 = PhantomProcess.evaluateFull(0, -1, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_UNKNOWN);
    eq(PhantomProcess.VERDICT_LIFTED, f0.verdict, "switch 0 + real value unlimited -> lifted");
    eq(PhantomProcess.SOURCE_BOTH, f0.source, "switch 0 + real unlimited -> both sources");
    check(f0.effectiveKnown() && f0.effectiveMax == PhantomProcess.UNLIMITED_MAX, "effectiveMax is stored");
    PhantomProcess.State f1 = PhantomProcess.evaluateFull(1, PhantomProcess.UNLIMITED_MAX, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_NONE);
    eq(PhantomProcess.VERDICT_LIFTED, f1.verdict, "switch 1 + real unlimited (DeviceConfig override) -> lifted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, f1.source, "switch 1 + real unlimited -> device_config source");
    PhantomProcess.State f2 = PhantomProcess.evaluateFull(0, -1, 32, PhantomProcess.SYNC_UNKNOWN);
    eq(PhantomProcess.VERDICT_RESTRICTED, f2.verdict, "switch 0 but real value 32 -> restricted (switch alone is not proof)");
    check(f2.effectiveKnown() && f2.effectiveMax == 32, "real 32 is kept as effectiveMax");
    PhantomProcess.State f3 = PhantomProcess.evaluateFull(0, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    eq(PhantomProcess.VERDICT_UNKNOWN, f3.verdict, "ADB-only switch 0 with unreadable real value -> honest UNKNOWN");
    eq(PhantomProcess.SOURCE_NONE, f3.source, "unreadable real value has no source");
    check(!f3.effectiveKnown() && f3.effectiveMax == PhantomProcess.EFFECTIVE_UNKNOWN, "effectiveMax stays unknown (-1)");
    PhantomProcess.State f4 = PhantomProcess.evaluateFull(1, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    eq(PhantomProcess.VERDICT_RESTRICTED, f4.verdict, "switch 1 with unreadable real value -> restricted by the switch");
    eq(PhantomProcess.SOURCE_SETTINGS, f4.source, "restricted by settings");
    PhantomProcess.State f5 = PhantomProcess.evaluateFull(PhantomProcess.MONITOR_UNSET, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    eq(PhantomProcess.VERDICT_UNKNOWN, f5.verdict, "nothing readable -> unknown");
    PhantomProcess.State f6 = PhantomProcess.evaluateFull(PhantomProcess.MONITOR_UNSET, 64, 64, PhantomProcess.SYNC_NONE);
    eq(PhantomProcess.VERDICT_RESTRICTED, f6.verdict, "real value 64 -> restricted");
    eq(PhantomProcess.SOURCE_DEVICE_CONFIG, f6.source, "real value verdict comes from the device reading");
    PhantomProcess.State f7 = PhantomProcess.evaluateFull(1, 2147483647L, 2147483647L, PhantomProcess.SYNC_UNKNOWN);
    check(f7.lifted() && f7.deviceConfigKnown() && f7.effectiveKnown(), "all three readings present -> fully verified lift");
    eq(2147483647L, PhantomProcess.evaluateFull(0, -1, 9999999999L, 0).effectiveMax, "effective value clamped to Integer.MAX_VALUE");
    check(!PhantomProcess.evaluateFull(0, -1, -1, 0).lifted(), "an unverified ADB-only lift is never lifted()");
    check(PhantomProcess.settingOnlyUnverified(0, -1) && !PhantomProcess.settingOnlyUnverified(0, 32)
            && !PhantomProcess.settingOnlyUnverified(0, 2147483647L) && !PhantomProcess.settingOnlyUnverified(1, -1),
        "settingOnlyUnverified only for switch 0 with an unreadable real value");
    check(PhantomProcess.overrideNotApplied(2147483647L, 32) && !PhantomProcess.overrideNotApplied(2147483647L, -1)
            && !PhantomProcess.overrideNotApplied(32, 32) && !PhantomProcess.overrideNotApplied(2147483647L, 2147483647L),
        "overrideNotApplied: DeviceConfig unlimited but the real value is still capped");

    // ---- 3. previous DeviceConfig restore + reference property
    eq("device_config delete activity_manager max_phantom_processes", PhantomProcess.deviceConfigRestoreCommand(-1),
        "a null original is restored by delete");
    eq("device_config put activity_manager max_phantom_processes 32", PhantomProcess.deviceConfigRestoreCommand(32),
        "a numeric original is put back");
    eq("device_config put activity_manager max_phantom_processes 2147483647", PhantomProcess.deviceConfigRestoreCommand(9999999999L),
        "restore clamps an oversized original");
    eq("getprop persist.sys.fflag.override.settings_enable_monitor_phantom_procs", PhantomProcess.fflagPropReadCommand(),
        "reference property read command");
    eq("adb shell getprop persist.sys.fflag.override.settings_enable_monitor_phantom_procs", PhantomProcess.adbFflagPropReadCommand(),
        "ADB reference property read command");

    // ---- 4. pure-command copies: ServiceDoctor.actionCommands (v1.0.1 copy bug fix)
    ServiceDoctor.Inputs bare = new ServiceDoctor.Inputs();
    eq(PhantomProcess.adbGrantCommand(), ServiceDoctor.actionCommands(ServiceDoctor.CHECK_PERMISSION, bare),
        "permission row copies the exact --user 0 grant command");
    check(ServiceDoctor.actionCommands(ServiceDoctor.CHECK_SYNC, bare).contains("device_config get_sync_disabled_for_tests")
            && ServiceDoctor.actionCommands(ServiceDoctor.CHECK_SYNC, bare).contains("device_config set_sync_disabled_for_tests persistent"),
        "sync row copies read + persist commands only");
    check(ServiceDoctor.actionCommands(ServiceDoctor.CHECK_BATTERY, bare).equals(AdbDoctor.batteryWhitelistAdd()),
        "battery row copies only the whitelist add command");
    eq("", ServiceDoctor.actionCommands(ServiceDoctor.CHECK_OEM, bare), "OEM row has no command (its copy link is hidden)");
    check(!ServiceDoctor.hintActionable(ServiceDoctor.CHECK_OEM, bare), "OEM row is not actionable");
    ServiceDoctor.Inputs mon = new ServiceDoctor.Inputs();
    mon.monitor = 1;
    eq(PhantomProcess.adbToggleCommand(true), ServiceDoctor.actionCommands(ServiceDoctor.CHECK_MONITOR, mon),
        "monitor row copies the lift command when the switch is on");
    eq(PhantomProcess.adbSettingsReadCommand(), ServiceDoctor.actionCommands(ServiceDoctor.CHECK_MONITOR, new ServiceDoctor.Inputs()), "no monitor reading -> read-only settings get command");
    ServiceDoctor.Inputs bg = new ServiceDoctor.Inputs();
    bg.bgAppOp = ServiceDoctor.APPOP_IGNORED;
    bg.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    check(ServiceDoctor.actionCommands(ServiceDoctor.CHECK_BG, bg).equals(AdbDoctor.bgAppOpAllow() + "\n" + AdbDoctor.standbyBucketActive()),
        "blocking background row copies the allow + bucket active commands");
    for (String id : ServiceDoctor.CHECK_IDS) {
      String cmd = ServiceDoctor.actionCommands(id, bare);
      if (cmd.isEmpty()) continue;
      for (String line : cmd.split("\n")) {
        check(line.startsWith("adb shell "), "actionCommands line is a pure runnable command: " + line);
      }
      check(!cmd.equals(ServiceDoctor.actionHint(id, bare)), "copied text is never the guidance sentence: " + id);
      check(!cmd.contains("합니다") && !cmd.contains("하세요") && !cmd.contains("필요"), "no Korean prose in the copied commands: " + id);
    }
    for (ServiceDoctor.Check c : ServiceDoctor.checks(bare)) {
      eq(ServiceDoctor.actionCommands(c.id, bare), ServiceDoctor.actionCommands(c, bare), "Check overload matches the id overload: " + c.id);
    }
    ServiceDoctor.Inputs full = new ServiceDoctor.Inputs();
    full.adbGranted = true;
    full.monitor = 0;
    full.sync = PhantomProcess.SYNC_PERSISTENT;
    full.rootCached = true;
    full.batteryIgnoring = true;
    full.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    full.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    for (String id : ServiceDoctor.CHECK_IDS) {
      eq("", ServiceDoctor.actionCommands(id, full), "all-confirmed row copies nothing: " + id);
    }

    // ---- 5. Shizuku bridge + PhantomGuard source contracts
    String bridge = read("src/dev/warage/padguard/ShizukuBridge.java");
    for (String needle : new String[] {"moe.shizuku.privileged.api", "Shizuku.newProcess", "REQUEST_CODE",
        "catch (Throwable", "waitForTimeout", "/system/bin/sh", "Shizuku.isPreV11", "rikka.shizuku.Shizuku"}) {
      check(bridge.contains(needle), "ShizukuBridge has: " + needle);
    }
    check(bridge.contains("Shizuku.pingBinder()") && bridge.contains("Shizuku.checkSelfPermission()")
            && bridge.contains("Shizuku.requestPermission(requestCode)") && bridge.contains("REQUEST_CODE = 0x5A01"),
        "ShizukuBridge checks the binder and the API permission before use");
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    for (String needle : new String[] {"static boolean shizukuUsable(Context c)", "static boolean shellUsable(Context c)",
        "ShizukuBridge.usable()", "ShizukuBridge.run(script, PhantomProcess.TIMEOUT_SEC)", "KEY_EFF_CACHE", "KEY_SYNC_CACHE",
        "KEY_PERM_GUIDE_SHOWN", "permissionGuideShown(Context c)", "markPermissionGuideShown(Context c)",
        "clearPermissionGuideShown(Context c)", "prevMaxValid", "savePrevMax", "prevMaxValue",
        "static long cachedEffective(Context c)", "static int cachedSync(Context c)"}) {
      check(guard.contains(needle), "PhantomGuard v1.0.1 has: " + needle);
    }
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    check(tile.contains("PhantomGuard.shellUsable(this)") && tile.contains("PhantomGuard.capable(this)"),
        "the tile uses the shared shell/capable checks (su or Shizuku)");
    String quick = read("src/dev/warage/padguard/QuickAction.java");
    check(quick.contains("STATE_READY_SHIZUKU") && quick.contains("STATE_READY_ADB_SHIZUKU")
            && quick.contains("quick_badge_ready_shizuku") && quick.contains("quick_badge_ready_adb_shizuku"),
        "QuickAction has the Shizuku-ready states");

    // ---- 6. MainActivity permission guide + onResume re-check + state save
    String main = read("src/dev/warage/padguard/MainActivity.java");
    for (String needle : new String[] {"buildPermissionGuideCard(page)", "RomGuide.detect(Build.MODEL, Build.DISPLAY, \"\")",
        "SettingsJumps.ACTION_DEVELOPMENT_SETTINGS", "SettingsJumps.ACTION_SETTINGS", "PhantomProcess.adbGrantCommand()",
        "PhantomProcess.adbGrantVerifyCommand()", "guard_monitor_prop_note", "guard_note_setting_only",
        "guard_note_override_not_applied", "guard_detail_effective", "guard_val_effective_unknown",
        "guard_monitor_guide_title", "guard_monitor_guide_body", "guard_monitor_prop_note",
        "out.putLong(\"guardEff\", guardState.effectiveMax);", "PhantomGuard.permissionGuideShown(this)",
        "PhantomGuard.markPermissionGuideShown(this)", "PhantomGuard.clearPermissionGuideShown(this)",
        "ShizukuBridge", "watchShizuku()", "unwatchShizuku()", "Shizuku.addRequestPermissionResultListener"}) {
      check(main.contains(needle), "MainActivity v1.0.1 has: " + needle);
    }
    String onResume = methodBody(main, "protected void onResume()");
    check(onResume.indexOf("PhantomGuard.hasWritePermission(this)") > 0
            && onResume.indexOf("boolean permChanged = adbNow != lastPermissionGranted;") > 0
            && onResume.indexOf("if (permChanged && Tabs.GUARD.equals(tab) && !guardBusy && !guardLoading) {\n      render();") > 0,
        "onResume re-checks WRITE_SECURE_SETTINGS and re-renders when the grant changed");
    String guide = methodBody(main, "private void buildPermissionGuideCard(LinearLayout page)");
    check(guide.contains("if (adbOk) {") && guide.contains("perm_restore_notice_title")
            && guide.contains("perm_restore_notice_ok") && guide.indexOf("PhantomGuard.markPermissionGuideShown(this);")
                < guide.indexOf("View.cardUnused") || guide.contains("PhantomGuard.markPermissionGuideShown(this);"),
        "the permission guide card hides once granted and shows the restore-optimization notice after a grant");
    // monitor guide: settings put is the real write; getprop is a separate reference value
    for (String code : Lang.CODES) {
      check(Lang.t(code, "guard_monitor_guide_body").contains("settings put"),
          code + " monitor guide names the settings put write");
      check(Lang.t(code, "guard_monitor_prop_note").contains("persist.sys.fflag.override.settings_enable_monitor_phantom_procs"),
          code + " monitor guide marks the getprop value as a separate reference");
      check(!Lang.t(code, "perm_guide_step_grant").equals("perm_guide_step_grant")
              && Lang.t(code, "perm_guide_step_grant").length() > 0
              && !Lang.t(code, "perm_guide_step_verify").equals("perm_guide_step_verify"),
          code + " permission guide steps are translated (the command itself is the --user 0 pm grant output)");
    }

    // ---- 7. manifest v1.0.1 pins
    String manifest = read("AndroidManifest.xml");
    check(manifest.contains("android:versionCode=\"63\"") && manifest.contains("android:versionName=\"1.0.4\""),
        "manifest is versionCode 60 / versionName 1.0.1");
    check(manifest.contains("moe.shizuku.manager.permission.API_V23"), "manifest declares the Shizuku API permission");
    check(manifest.contains("rikka.shizuku.ShizukuProvider") && manifest.contains("dev.warage.padguard.shizuku")
            && manifest.contains("moe.shizuku.privileged.api"),
        "manifest declares the ShizukuProvider and a <queries> entry for the Shizuku app");
    check(manifest.contains("moe.shizuku.client.V3_SUPPORT"), "manifest opts into the Shizuku v3 API");

    // ---- 8. v1.0.1 string table (6 What's New bullets + guide/grid keys in all six languages)
    for (int i = 1; i <= 6; i++) {
      String key = "whatsnew_v101_" + i;
      check(Lang.hasKey(key), "v1.0.1 What's New key exists: " + key);
      for (String code : Lang.CODES) check(!Lang.t(code, key).equals(key), code + " translates " + key);
    }
    for (String key : new String[] {"guard_detail_effective", "guard_val_effective_unlimited", "guard_val_effective_limit",
        "guard_val_effective_unknown", "guard_val_max_unknown_shizuku", "guard_note_setting_only",
        "guard_note_override_not_applied", "guard_note_setting_ineffective", "guard_method_shizuku", "guard_perm_shizuku",
        "guard_sync_need_shell", "guard_err_lift_need_shell", "guard_err_effective", "guard_err_perm",
        "perm_guide_overline", "perm_guide_title", "perm_guide_dev_btn", "perm_guide_step_dev", "perm_guide_step_grant",
        "perm_guide_step_verify", "perm_restore_notice_title", "perm_restore_notice_body", "perm_restore_notice_ok",
        "perm_rom_label", "perm_rom_china", "perm_rom_global", "perm_rom_unknown",
        "perm_rom_label_china", "perm_rom_label_global", "perm_rom_label_unknown",
        "guard_monitor_guide_title", "guard_monitor_guide_body", "guard_monitor_prop_note",
        "doctor_hint_copy_only", "doctor_grid_script", "doctor_grid_script_copy", "doctor_grid_recheck",
        "doctor_grid_summary", "tip_athena_reference_only",
        "quick_badge_ready_shizuku", "quick_badge_ready_adb_shizuku"}) {
      check(Lang.hasKey(key), "v1.0.1 key exists: " + key);
      for (String code : Lang.CODES) {
        String v = Lang.t(code, key);
        check(v != null && !v.isEmpty() && !v.equals(key), code + " translates " + key);
      }
    }
    // 2x2 grid labels stay within one half-row cell (pairButtonTextBudgetDp at 360 dp)
    final float pairBudget = UiMetrics.pairButtonTextBudgetDp(360);
    for (String code : Lang.CODES) {
      for (String key : new String[] {"doctor_grid_script", "doctor_grid_script_copy", "doctor_grid_recheck", "doctor_grid_summary"}) {
        float w = UiMetrics.textWidthDp(Lang.t(code, key), UiMetrics.BUTTON_TEXT_SP, 1.15f);
        check(w <= pairBudget, code + " grid label fits the 360 dp half-row cell: " + key + " (" + f1(w) + " <= " + f1(pairBudget) + ")");
        check(!Lang.t(code, key).contains("\n"), code + " grid label stays one line: " + key);
      }
      for (String key : new String[] {"quick_badge_ready_shizuku", "quick_badge_ready_adb_shizuku"}) {
        check(Lang.t(code, key).length() <= 40 && !Lang.t(code, key).contains("\n"),
            code + " " + key + " fits the badge pill");
      }
    }
    Lang.setActive("ko");
  }

  /**
   * v1.0.2: the Quick Settings tile is always tappable. Android / ColorOS ignores every tap on a
   * tile in {@code Tile.STATE_UNAVAILABLE} (onClick is never called — real-device report #17282),
   * so the service only sends ACTIVE (verified lift + capability) or INACTIVE, and every tap runs
   * one pure decision: shell worker / verified direct write / open the app guide.
   */
  private static void v102TileClickable() throws Exception {
    // ---- 1. the 3×2 verdict/capability matrix never yields UNAVAILABLE
    int[] verdicts = {PhantomProcess.VERDICT_UNKNOWN, PhantomProcess.VERDICT_RESTRICTED, PhantomProcess.VERDICT_LIFTED};
    for (int v : verdicts) {
      for (boolean capable : new boolean[] {true, false}) {
        int state = PhantomProcess.tileState(v, capable);
        check(state != PhantomProcess.TILE_UNAVAILABLE, "v1.0.2 tileState never returns UNAVAILABLE (v=" + v + ", capable=" + capable + ")");
        check(state == PhantomProcess.TILE_ACTIVE || state == PhantomProcess.TILE_INACTIVE,
            "tileState is ACTIVE or INACTIVE only (v=" + v + ", capable=" + capable + ")");
        boolean active = state == PhantomProcess.TILE_ACTIVE;
        check(active == (capable && v == PhantomProcess.VERDICT_LIFTED),
            "ACTIVE only for a verified lift with a usable capability (v=" + v + ", capable=" + capable + ")");
        String key = PhantomProcess.tileSubtitleKey(v, capable);
        check(key != null && Lang.hasKey(key) && !key.isEmpty(), "subtitle key stays honest: " + key);
      }
    }

    // ---- 2. pure tap decision matrix
    // shell usable (su / Shizuku; with or without WRITE_SECURE_SETTINGS) -> worker toggle, both directions
    eq(PhantomProcess.TILE_TAP_TOGGLE, PhantomProcess.tileTapAction(true, false, true), "shell + lift -> toggle worker");
    eq(PhantomProcess.TILE_TAP_TOGGLE, PhantomProcess.tileTapAction(false, false, true), "shell + limit on -> toggle worker");
    eq(PhantomProcess.TILE_TAP_TOGGLE, PhantomProcess.tileTapAction(true, true, true), "shell + write perm + lift -> toggle worker");
    eq(PhantomProcess.TILE_TAP_TOGGLE, PhantomProcess.tileTapAction(false, true, true), "shell + write perm + limit on -> toggle worker");
    // write permission only: BOTH directions write the Global switch directly (v1.0.3 — never opens the app on success)
    eq(PhantomProcess.TILE_TAP_DIRECT, PhantomProcess.tileTapAction(false, true, false), "write perm only + limit on -> direct write");
    eq(PhantomProcess.TILE_TAP_DIRECT, PhantomProcess.tileTapAction(true, true, false), "v1.0.3: write perm only + lift -> direct write too (no app open)");
    // no capability: the guide opens at once, nothing is written
    eq(PhantomProcess.TILE_TAP_OPEN, PhantomProcess.tileTapAction(true, false, false), "no capability + lift -> open guide");
    eq(PhantomProcess.TILE_TAP_OPEN, PhantomProcess.tileTapAction(false, false, false), "no capability + limit on -> open guide");
    check(PhantomProcess.TILE_TAP_TOGGLE != PhantomProcess.TILE_TAP_DIRECT
            && PhantomProcess.TILE_TAP_DIRECT != PhantomProcess.TILE_TAP_OPEN, "the three tap actions are distinct");

    // ---- 3. service source: never STATE_UNAVAILABLE, ACTIVE/INACTIVE only, fallback openApp
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String tileCode = stripCommentsAndStrings(tile);
    check(!tileCode.contains("Tile.STATE_UNAVAILABLE"), "v1.0.2 PhantomTileService never sets Tile.STATE_UNAVAILABLE (code)");
    String update = methodBody(tile, "private void updateTile()");
    check(update.contains("mapped == PhantomProcess.TILE_ACTIVE ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE")
            && update.contains("tile.setState(state);"),
        "updateTile maps ACTIVE -> STATE_ACTIVE and everything else -> STATE_INACTIVE (always tappable)");
    check(update.contains("PhantomProcess.tileSubtitleKey(st.verdict, capable, shellUsable, st.monitor)"),
        "v1.0.3 the subtitle follows the live Global switch with WRITE_SECURE_SETTINGS only and the honest verdict with a shell");
    String onClick = methodBody(tile, "public void onClick()");
    int actionAt = onClick.indexOf("PhantomProcess.tileTapAction(");
    int toggleAt = onClick.indexOf("if (action == PhantomProcess.TILE_TAP_TOGGLE) {");
    int directAt = onClick.indexOf("if (action == PhantomProcess.TILE_TAP_DIRECT) {");
    int openAt = onClick.indexOf("openApp();\n  }");
    check(actionAt > 0 && toggleAt > actionAt && directAt > toggleAt && openAt > directAt,
        "onClick: tileTapAction -> shell worker -> verified direct write -> open the app guide");
    check(onClick.contains("PhantomGuard.hasWritePermission(this)") && onClick.contains("PhantomGuard.shellUsable(this)"),
        "the tap decision reads both capabilities (write permission, su/Shizuku shell)");
    String directBlock = onClick.substring(directAt, openAt);
    check(directBlock.contains("PhantomGuard.toggleDirect(this, lift);")
            && !directBlock.contains("PhantomGuard.toggle(app, lift)"),
        "the direct block only runs the permission-only write (never blocks on a shell)");
    check(directBlock.contains("PhantomGuard.recordManual("), "a successful direct write is recorded in the change history");
    // openApp: API 34+ PendingIntent (immutable + update current) and a plain-start fallback
    String openApp = methodBody(tile, "private void openApp()");
    check(openApp.contains("PendingIntent.FLAG_UPDATE_CURRENT")
            && openApp.contains("PendingIntent.FLAG_IMMUTABLE") && openApp.contains("startActivityAndCollapse(pi)"),
        "openApp uses the API 34+ PendingIntent overload with FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT");
    check(openApp.indexOf("catch (Throwable ignored)") > 0
            && openApp.indexOf("startActivity(i);") > openApp.indexOf("startActivityAndCollapse(pi)")
            && count(openApp, "catch (Throwable ignored)") >= 2,
        "openApp falls back to a plain activity start when the collapse overload throws (ColorOS safety)");
  }

  /**
   * v1.0.3 real-device feedback (#17366 — "제어센터에서 눌리면 앱이 실행이 되는데? 그냥 온오프 됐을때 개발자옵션의 그
   * 값인 스위치가 왔다갔다 해야지"): with WRITE_SECURE_SETTINGS only the tile flips the Global switch in
   * both directions (ADB-only 0 → 1 → 0 → 1 round trip), never opens the app on success, and the
   * tile state/subtitle walk ACTIVE ↔ INACTIVE with the switch. With a shell the honest 3-source
   * verdict stays unchanged.
   */
  private static void v103TileDirectToggle() throws Exception {
    // ---- 1. ADB-only (WRITE_SECURE_SETTINGS only): 0 → 1 → 0 → 1 round trip, app never opens
    PhantomProcess.State s0 = PhantomProcess.evaluateFull(0, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    PhantomProcess.State s1 = PhantomProcess.evaluateFull(1, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    PhantomProcess.State su = PhantomProcess.evaluateFull(-1, -1, -1, PhantomProcess.SYNC_UNKNOWN);
    check(s0.verdict == PhantomProcess.VERDICT_UNKNOWN,
        "v1.0.3 ADB-only monitor 0 stays honestly UNKNOWN in the app's 3-source verdict");
    check(s1.verdict == PhantomProcess.VERDICT_RESTRICTED, "v1.0.3 ADB-only monitor 1 is RESTRICTED");

    eq(false, PhantomProcess.targetLiftedForNextTap(s0.verdict, false, 0), "v1.0.3 ADB-only monitor 0 -> next tap writes 1");
    eq(true, PhantomProcess.targetLiftedForNextTap(s1.verdict, false, 1), "v1.0.3 ADB-only monitor 1 -> next tap writes 0");
    eq(true, PhantomProcess.targetLiftedForNextTap(su.verdict, false, -1), "v1.0.3 ADB-only unset -> next tap writes 0");
    eq(1, PhantomProcess.settingsValueFor(PhantomProcess.targetLiftedForNextTap(s0.verdict, false, 0)), "v1.0.3 switch 0 -> 1");
    eq(0, PhantomProcess.settingsValueFor(PhantomProcess.targetLiftedForNextTap(s1.verdict, false, 1)), "v1.0.3 switch 1 -> 0");

    int m = 0;
    int[] expected = {1, 0, 1};
    for (int i = 0; i < expected.length; i++) {
      PhantomProcess.State st = PhantomProcess.evaluateFull(m, -1, -1, PhantomProcess.SYNC_UNKNOWN);
      boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict, false, st.monitor);
      eq(PhantomProcess.TILE_TAP_DIRECT, PhantomProcess.tileTapAction(lift, true, false),
          "v1.0.3 round-trip tap " + i + " is a direct write (never openApp)");
      m = PhantomProcess.settingsValueFor(lift);
      eq(expected[i], m, "v1.0.3 round-trip switch value after tap " + i);
    }
    eq(1, m, "v1.0.3 after 3 taps from 0 the switch sits at 1 (0 -> 1 -> 0 -> 1)");

    // ---- 2. ADB-only tile state + subtitle follow the live Global switch ACTIVE ↔ INACTIVE
    eq(PhantomProcess.TILE_ACTIVE, PhantomProcess.tileState(s0.verdict, true, false, 0),
        "v1.0.3 ADB-only monitor 0 -> TILE_ACTIVE");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(s1.verdict, true, false, 1),
        "v1.0.3 ADB-only monitor 1 -> TILE_INACTIVE");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(su.verdict, true, false, -1),
        "v1.0.3 ADB-only unset -> TILE_INACTIVE (확인 필요)");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(s0.verdict, false, false, 0),
        "v1.0.3 no permission stays INACTIVE even when the switch reads 0");
    eq("tile_sub_global_off", PhantomProcess.tileSubtitleKey(s0.verdict, true, false, 0),
        "v1.0.3 ADB-only monitor 0 subtitle is the honest Global switch label");
    eq("tile_sub_restricted", PhantomProcess.tileSubtitleKey(s1.verdict, true, false, 1),
        "v1.0.3 ADB-only monitor 1 subtitle is 제한 켜짐");
    eq("tile_sub_unknown", PhantomProcess.tileSubtitleKey(su.verdict, true, false, -1),
        "v1.0.3 ADB-only unset subtitle is 확인 필요");
    eq("tile_sub_need_perm", PhantomProcess.tileSubtitleKey(su.verdict, false, false, -1),
        "v1.0.3 no permission subtitle is 권한 필요");
    for (String code : Lang.CODES) {
      String txt = Lang.t(code, "tile_sub_global_off");
      check(txt != null && !txt.isEmpty() && !txt.equals("tile_sub_global_off"),
          code + " translates tile_sub_global_off");
    }
    Lang.setActive("ko");
    eq("감시 끔 · Global", Lang.t("tile_sub_global_off"), "v1.0.3 Korean Global-off subtitle");

    // ---- 3. with a shell (su / Shizuku) the honest 3-source rule is unchanged
    PhantomProcess.State lifted =
        PhantomProcess.evaluateFull(
            0, PhantomProcess.UNLIMITED_MAX, PhantomProcess.UNLIMITED_MAX, PhantomProcess.SYNC_PERSISTENT);
    check(lifted.verdict == PhantomProcess.VERDICT_LIFTED,
        "v1.0.3 shell lift is LIFTED only from a real unlimited effectiveMax");
    eq(PhantomProcess.TILE_ACTIVE, PhantomProcess.tileState(lifted.verdict, true, true, 0), "v1.0.3 shell lifted -> ACTIVE");
    eq("tile_sub_lifted", PhantomProcess.tileSubtitleKey(lifted.verdict, true, true, 0), "v1.0.3 shell lifted subtitle unchanged");
    eq(false, PhantomProcess.targetLiftedForNextTap(lifted.verdict, true, 0), "v1.0.3 shell LIFTED -> next tap restricts");
    eq(true, PhantomProcess.targetLiftedForNextTap(s1.verdict, true, 1), "v1.0.3 shell RESTRICTED -> next tap lifts");
    eq(true, PhantomProcess.targetLiftedForNextTap(s0.verdict, true, 0), "v1.0.3 shell UNKNOWN verdict still follows the verdict rule");
    eq(PhantomProcess.TILE_INACTIVE, PhantomProcess.tileState(PhantomProcess.VERDICT_UNKNOWN, true, true, 0),
        "v1.0.3 shell verdict UNKNOWN stays INACTIVE even with monitor 0 (honest)");
    eq("tile_sub_unknown", PhantomProcess.tileSubtitleKey(PhantomProcess.VERDICT_UNKNOWN, true, true, 0),
        "v1.0.3 shell verdict UNKNOWN keeps the 확인 필요 subtitle");

    // ---- 4. toggleDirect source: putInt -> getInt read-back -> ok(true) for both directions
    String guard = read("src/dev/warage/padguard/PhantomGuard.java");
    String direct = methodBody(guard, "static ToggleResult toggleDirect(Context c, boolean lift)");
    int putAt = direct.indexOf("boolean put = Settings.Global.putString(c.getContentResolver(), PhantomProcess.KEY_MONITOR, want);");
    int readAt = direct.indexOf("String after = readMonitorString(c);");
    int okAt = direct.indexOf("if (put && want.equalsIgnoreCase(after)) {");
    int retAt = direct.indexOf("return new ToggleResult(true, METHOD_PERMISSION, false, null);", okAt);
    check(putAt >= 0 && readAt > putAt && okAt > readAt && retAt > okAt,
        "v1.0.4 toggleDirect: putString(false/true) -> getString read-back -> success when the stored string equals the wanted one");
    check(!direct.contains("effectiveKnown()") && !direct.contains("guard_err_lift_need_shell"),
        "v1.0.3 toggleDirect success no longer requires the ActivityManager verdict or a shell");
    String readInt = methodBody(guard, "static int readMonitorInt(Context c)");
    check(readInt.indexOf("readMonitorValue(c)") > 0
            && readInt.contains("Settings.Global.getInt(")
            && readInt.indexOf("Settings.Global.getInt(") > readInt.indexOf("readMonitorValue(c)")
            && readInt.contains("PhantomProcess.MONITOR_UNSET"),
        "v1.0.4 readMonitorInt reads the string first (getString: false/true/0/1) and falls back to Settings.Global.getInt");
    eq(0, PhantomProcess.parseSettingValue("false"), "v1.0.3 parseSettingValue false -> 0");
    eq(1, PhantomProcess.parseSettingValue("true"), "v1.0.3 parseSettingValue true -> 1");

    // ---- 5. tile service source: both directions direct, openApp only on failure
    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    String onClick = methodBody(tile, "public void onClick()");
    check(onClick.contains("final boolean shellUsable = PhantomGuard.shellUsable(this);")
            && onClick.contains("final boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor);")
            && onClick.contains("PhantomProcess.tileTapAction(\n            lift, PhantomGuard.hasWritePermission(this), shellUsable);"),
        "v1.0.3 onClick reads the shell capability once and feeds direction + tap decision with the live monitor");
    int directAt = onClick.indexOf("if (action == PhantomProcess.TILE_TAP_DIRECT) {");
    int openAt = onClick.indexOf("openApp();\n  }");
    String directBlock = onClick.substring(directAt, openAt);
    check(directAt > 0 && directBlock.contains("PhantomGuard.toggleDirect(this, lift);")
            && directBlock.indexOf("if (!r.ok) openApp();") > directBlock.indexOf("PhantomGuard.toggleDirect(this, lift);")
            && !directBlock.contains("PhantomGuard.toggle(app, lift)"),
        "v1.0.3 the direct block calls toggleDirect and opens the app only when r.ok is false");
    check(!onClick.contains("TILE_TAP_OPEN") && !onClick.contains("lift ? TILE_TAP_OPEN"),
        "v1.0.3 no lift-specific openApp branch remains in onClick");
    String update = methodBody(tile, "private void updateTile()");
    check(update.contains("boolean shellUsable = PhantomGuard.shellUsable(this);")
            && update.contains("PhantomProcess.tileSubtitleKey(st.verdict, capable, shellUsable, st.monitor)")
            && update.contains("PhantomProcess.tileState(st.verdict, capable, shellUsable, st.monitor)"),
        "v1.0.3 updateTile passes the shell capability + live monitor to the state and subtitle decision");
    check(!stripCommentsAndStrings(tile).contains("Tile.STATE_UNAVAILABLE"),
        "v1.0.3 the tile stays always tappable (never STATE_UNAVAILABLE)");
  }

  private static String f1(float v) {
    return String.format(java.util.Locale.ROOT, "%.1f", v);
  }

  private static String rep(char c, int n) {
    StringBuilder sb = new StringBuilder(n);
    for (int i = 0; i < n; i++) sb.append(c);
    return sb.toString();
  }

  private static ServiceDoctor.Inputs summaryInputs() {
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.appVersion = "0.2.0";
    in.adbGranted = true;
    in.monitor = 0;
    in.sync = PhantomProcess.SYNC_PERSISTENT;
    in.rootCached = true;
    in.rootProbed = true;
    in.batteryIgnoring = true;
    in.bgAppOp = ServiceDoctor.APPOP_ALLOWED;
    in.standbyBucket = ServiceDoctor.BUCKET_ACTIVE;
    in.oem = OemGuide.COLOROS;
    return in;
  }

  /** Removes comments and string/char literals so source contracts only see real code. */
  private static String stripCommentsAndStrings(String src) {
    StringBuilder sb = new StringBuilder(src.length());
    int i = 0;
    int n = src.length();
    while (i < n) {
      char c = src.charAt(i);
      if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
        while (i < n && src.charAt(i) != '\n') i++;
        continue;
      }
      if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
        i += 2;
        while (i + 1 < n && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) i++;
        i += 2;
        continue;
      }
      if (c == '"' || c == '\'') {
        char q = c;
        i++;
        while (i < n) {
          char d = src.charAt(i++);
          if (d == '\\') {
            if (i < n) i++;
            continue;
          }
          if (d == q) break;
        }
        sb.append(' ');
        continue;
      }
      sb.append(c);
      i++;
    }
    return sb.toString();
  }

  private static String read(String path) throws IOException {
    return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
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
