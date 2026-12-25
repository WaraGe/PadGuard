// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the phantom-process core: state parsing, verdict evaluation,
// command generation (WRITE_SECURE_SETTINGS / su / ADB paths), timeout & denial classification,
// Quick Settings tile mapping and source/manifest contracts.
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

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

    eq("settings put global settings_enable_monitor_phantom_procs 0",
        PhantomProcess.settingsPutCommand(true), "settings put lift command");
    eq("settings put global settings_enable_monitor_phantom_procs 1",
        PhantomProcess.settingsPutCommand(false), "settings put restrict command");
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

    eq("adb shell pm grant dev.warage.padguard android.permission.WRITE_SECURE_SETTINGS",
        PhantomProcess.adbGrantCommand(), "ADB grant command");
    eq("adb shell settings put global settings_enable_monitor_phantom_procs 0",
        PhantomProcess.adbToggleCommand(true), "ADB lift command");
    eq("adb shell settings put global settings_enable_monitor_phantom_procs 1",
        PhantomProcess.adbToggleCommand(false), "ADB restrict command");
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
    // not capable -> unavailable + permission wording
    eq(PhantomProcess.TILE_UNAVAILABLE, PhantomProcess.tileState(PhantomProcess.VERDICT_LIFTED, false), "tile unavailable");
    eq(PhantomProcess.TILE_UNAVAILABLE, PhantomProcess.tileState(PhantomProcess.VERDICT_RESTRICTED, false), "tile unavailable 2");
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
      "WRITE_SECURE_SETTINGS", "Settings.Global.putInt", "Settings.Global.getString",
      "PhantomProcess.settingsPutCommand(lift)", "PhantomProcess.deviceConfigCommand(lift)",
      "PhantomProcess.TIMEOUT_SEC", "PhantomProcess.classify", "requestListeningState",
      "readMonitorValue", "guard_err_denied", "guard_err_timeout", "guard_err_launch",
      "guard_err_verify", "guard_err_failed",
      // v0.0.2: sync mode read, same-boot cache validity, explicit sync change, restore on restrict
      "SystemClock.elapsedRealtime()", "PhantomProcess.sameBoot", "KEY_MAX_CACHE",
      "KEY_MAX_ELAPSED", "setCachedMax(c, max)", "cachedMax(c)",
      "PhantomProcess.syncReadCommand()", "PhantomProcess.syncReadLegacyCommand()",
      "PhantomProcess.syncCommand(persist)", "PhantomProcess.syncReached(after, persist)",
      "PhantomProcess.syncRestoreCommand()", "KEY_SYNC_SET_BY_APP", "syncRestored",
      "static ToggleResult setSyncDisabled(Context c, boolean persist)",
      "PhantomProcess.deviceConfigMaxFor(lift) : -1", "MAX_CACHE_TTL_MS"
    }) {
      check(guard.contains(needle), "PhantomGuard source has: " + needle);
    }
    check(guard.indexOf("PhantomProcess.deviceConfigMaxFor(lift) : -1")
            < guard.indexOf("PhantomProcess.syncRestoreCommand()"),
        "the DeviceConfig cache is updated right after the device_config write");
    check(guard.contains("readQuickState(Context c)") && guard.contains("PhantomProcess.evaluate(readMonitorValue(c), cachedMax(c))"),
        "tile quick state uses the same-boot cached DeviceConfig value");
    check(guard.indexOf("hasWritePermission(c)") < guard.indexOf("root.su(PhantomProcess.settingsPutCommand"),
        "WRITE_SECURE_SETTINGS path is tried before su");
    check(guard.contains("static ToggleResult toggleDirect(Context c, boolean lift)"),
        "direct permission-only toggle exists for the tile");
    check(guard.contains("int after = readMonitorValue(c);"), "direct path re-reads to verify");
    check(guard.indexOf("settingsPutCommand(lift)") < guard.indexOf("deviceConfigCommand(lift)"),
        "settings put runs before the optional device_config write");

    String tile = read("src/dev/warage/padguard/PhantomTileService.java");
    for (String needle : new String[] {
      "extends TileService", "onStartListening()", "onClick()", "getQsTile()",
      "tile.setLabel(Lang.t(\"tile_label\"))", "tile.setSubtitle(Lang.t(PhantomProcess.tileSubtitleKey",
      "tile.setState(state)", "tile.updateTile()", "PhantomProcess.tileState",
      "PhantomGuard.hasWritePermission(this)", "PhantomGuard.toggleDirect(this, lift)", "new Thread(", "startActivityAndCollapse",
      "EXTRA_SHOW_PERMISSION_DIALOG", "Tile.STATE_ACTIVE", "Tile.STATE_INACTIVE", "Tile.STATE_UNAVAILABLE",
      // v0.0.2: single-flight gate against rapid double taps + tile-added refresh
      "onTileAdded()", "SingleFlight<Object> TOGGLE", "if (!TOGGLE.begin(SENTINEL))",
      "TOGGLE.take()", "TOGGLE.reset()", "SENTINEL"
    }) {
      check(tile.contains(needle), "PhantomTileService source has: " + needle);
    }
    check(tile.indexOf("if (!TOGGLE.begin(SENTINEL))") < tile.indexOf("new Thread("),
        "the in-flight gate is checked before a su worker thread is started");
    check(tile.indexOf("TOGGLE.take()") < tile.indexOf("updateTile();", tile.indexOf("TOGGLE.take()")),
        "the gate is released before the tile refresh");
    check(tile.indexOf("new Thread(") > 0 && tile.indexOf("new Thread(") < tile.lastIndexOf("openApp()"),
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
      "TrackerApps.attentionFirst(tracked, attention)",
      "notify_summary_attention_label", "notify_summary_ok_label", "notify_sort_caption"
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
