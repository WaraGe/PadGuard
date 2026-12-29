// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.16 pure-Java ADB keep-alive / state check helper (DKMA Monster per-step
// verification + Shizuku+ read-only checks). No Android imports, so the terminal-specific
// commands, the read-only rule and the recovery block are covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * The read-only PC ADB commands for the four "keep-alive" readings the Service Doctor uses, plus
 * the safe recovery commands a user may copy and run by hand.
 *
 * <p>Every command here is only <b>shown and copied</b> — PadGuard never executes any of them and
 * never changes a value on its own. The read block follows the same PC terminal chip as the
 * existing verify block ({@link PhantomProcess#adbDumpsysMaxCommand(int)}):
 *
 * <ul>
 *   <li><b>CMD</b> (Windows {@code cmd.exe}): the device dump is quoted, the pipe runs on the PC
 *       with the built-in {@code findstr};
 *   <li><b>PowerShell</b>: quoted dump piped into {@code Select-String};
 *   <li><b>Shell</b> (macOS / Linux / Git Bash): the quoted pipeline runs on the device shell
 *       ({@code toybox grep}).
 * </ul>
 *
 * <p>Read checks (in order):
 *
 * <ol>
 *   <li>battery optimization exemption — {@code dumpsys deviceidle whitelist} filtered for
 *       PadGuard (doze / battery allow-list);
 *   <li>app standby bucket — {@code am get-standby-bucket dev.warage.padguard} (5 exempted,
 *       10 active, 20 working set, 30 frequent, 40 rare, 45 restricted, 50 never);
 *   <li>background app-op — {@code cmd appops get dev.warage.padguard RUN_ANY_IN_BACKGROUND}
 *       ({@code allow} / {@code ignore} / {@code default});
 *   <li>DeviceConfig sync mode — {@code device_config get_sync_disabled_for_tests} (Android 13+)
 *       or the Android 12 {@code is_sync_disabled_for_tests} boolean.
 * </ol>
 */
public final class AdbDoctor {
  private AdbDoctor() {}

  public static final String PKG = PhantomProcess.PKG;

  /** Number of read-only check lines in {@link #checkScript(int, int)}. */
  public static final int READ_CHECKS = 4;

  /** Number of recovery command lines in {@link #recoveryScript()}. */
  public static final int RECOVERY_COMMANDS = 4;

  /**
   * v0.1.17 self-found (DKMA Monster per-step verification): number of "what a good output
   * looks like" rule lines that sit beside the read-only checks so a copypasted value (bucket
   * 30? app-op default? sync false?) can be judged without guessing. Read-only reference text
   * only — PadGuard still never runs a command or changes a value.
   */
  public static final int EXPECTED_RULES = 4;

  /** v0.1.17: the four localized "good output" rules, one per {@link #checkScript} line. */
  public static String[] expectedLines() {
    return new String[] {
      Lang.t("adb_expect_1"), Lang.t("adb_expect_2"), Lang.t("adb_expect_3"), Lang.t("adb_expect_4")
    };
  }

  /** v0.1.17: the four rules as one wrapped caption block (label caption is {@code adb_expect_label}). */
  public static String expectedLegend() {
    String[] lines = expectedLines();
    return lines[0] + "\n" + lines[1] + "\n" + lines[2] + "\n" + lines[3];
  }

  /** Device-side battery allow-list dump (no argument: read-only). */
  public static String deviceIdleWhitelistDump() {
    return "dumpsys deviceidle whitelist";
  }

  /**
   * Battery optimization exemption check: whether {@code dev.warage.padguard} appears in the
   * {@code dumpsys deviceidle whitelist} list (a {@code user,...} line), in the chosen PC
   * terminal's own pipe syntax.
   */
  public static String batteryWhitelistRead(int shellKind) {
    switch (PhantomProcess.normalizeShell(shellKind)) {
      case PhantomProcess.SHELL_POWERSHELL:
        return "adb shell \"" + deviceIdleWhitelistDump() + "\" | Select-String " + PKG;
      case PhantomProcess.SHELL_POSIX:
        return "adb shell \"" + deviceIdleWhitelistDump() + " | grep " + PKG + "\"";
      default:
        return "adb shell \"" + deviceIdleWhitelistDump() + "\" | findstr " + PKG;
    }
  }

  /** App standby bucket of PadGuard (prints the numeric bucket). */
  public static String standbyBucketRead() {
    return "adb shell am get-standby-bucket " + PKG;
  }

  /** RUN_ANY_IN_BACKGROUND app-op of PadGuard (prints allow / ignore / default). */
  public static String bgAppOpRead() {
    return "adb shell cmd appops get " + PKG + " " + "RUN_ANY_IN_BACKGROUND";
  }

  /** DeviceConfig sync mode with the command the device's Android version supports. */
  public static String syncRead(int sdkInt) {
    return PhantomProcess.adbSyncReadCommand(sdkInt);
  }

  /**
   * The four-line read-only check block for the chosen terminal. Only the battery allow-list
   * line has a pipe, so it is the only line that changes between CMD / PowerShell / Shell.
   */
  public static String checkScript(int sdkInt, int shellKind) {
    return batteryWhitelistRead(shellKind)
        + "\n"
        + standbyBucketRead()
        + "\n"
        + bgAppOpRead()
        + "\n"
        + syncRead(sdkInt);
  }

  /**
   * v0.1.19: one safe recovery command by name, so the Service Doctor per-row quick copy can
   * offer the exact line a single check needs without repeating the literals.
   */
  public static String batteryWhitelistAdd() {
    return "adb shell " + deviceIdleWhitelistDump() + " +" + PKG;
  }

  /** v0.1.19: allow PadGuard's background app-op ({@code RUN_ANY_IN_BACKGROUND}). */
  public static String bgAppOpAllow() {
    return "adb shell cmd appops set " + PKG + " RUN_ANY_IN_BACKGROUND allow";
  }

  /** v0.1.19: put PadGuard's App Standby bucket back to active. */
  public static String standbyBucketActive() {
    return "adb shell am set-standby-bucket " + PKG + " active";
  }

  /** v0.1.19: restore the default (synced) DeviceConfig mode. */
  public static String syncRestore() {
    return "adb shell " + PhantomProcess.syncRestoreCommand();
  }

  /** v0.1.19: block GMS from overwriting DeviceConfig persistently. */
  public static String syncPersist() {
    return "adb shell " + PhantomProcess.syncPersistCommand();
  }

  /**
   * Safe recovery commands — the reverse of the four readings, for a user who copied them and
   * chooses to run them by hand: add PadGuard to the battery allow-list, allow the background
   * app-op, put the standby bucket back to active and restore the DeviceConfig sync mode. No line
   * has a pipe, so the block is identical for CMD, PowerShell and POSIX shells. PadGuard never
   * runs these; the card only offers a copy button with the honest caption.
   */
  public static String recoveryScript() {
    return batteryWhitelistAdd()
        + "\n"
        + bgAppOpAllow()
        + "\n"
        + standbyBucketActive()
        + "\n"
        + syncRestore();
  }

  // ------------------------------------- v0.2.0 unified full script (keep-alive / recovery)

  /**
   * v0.2.0: result of {@link #fullScript(ServiceDoctor.Inputs, java.util.List, int)} — the
   * copyable text plus the counts the card and dialog captions show.
   */
  public static final class FullScript {
    /** The copyable text: fix lines, tracked keep-alive lines, then the read-only check lines. */
    public final String text;
    /** Service Doctor {@code ! 수동 필요} rows that add at least one PC ADB fix line. */
    public final int manualAdbItems;
    /** {@code ! 수동 필요} rows with no PC ADB fix (OEM guide, su row) — set on the device by hand. */
    public final int manualOtherItems;
    /** Valid, de-duplicated tracked apps whose three keep-alive lines are included. */
    public final int trackedApps;
    /** Lines that change something: Service Doctor fixes + tracked keep-alive lines. */
    public final int fixLines;
    /** Read-only check lines at the end ({@link #READ_CHECKS}), in the chosen terminal's syntax. */
    public final int checkLines;
    /** Terminal kind used for the check lines ({@code PhantomProcess.SHELL_*}). */
    public final int shellKind;

    FullScript(
        String text,
        int manualAdbItems,
        int manualOtherItems,
        int trackedApps,
        int fixLines,
        int checkLines,
        int shellKind) {
      this.text = text == null ? "" : text;
      this.manualAdbItems = manualAdbItems;
      this.manualOtherItems = manualOtherItems;
      this.trackedApps = trackedApps;
      this.fixLines = fixLines;
      this.checkLines = checkLines;
      this.shellKind = shellKind;
    }

    /** True when nothing needs a PC ADB fix — only the read-only check lines are in the script. */
    public boolean onlyChecks() {
      return fixLines == 0;
    }

    /** Total number of command lines in {@link #text} (0 when the text is empty). */
    public int lines() {
      return text.isEmpty() ? 0 : text.split("\n").length;
    }
  }

  /**
   * v0.2.0: one copyable "full ADB script" that joins the problems the Service Doctor currently
   * reports ({@code ! 수동 필요} rows that a PC ADB command can fix: the permission grant, the
   * battery allow-list entry and the background app-op / standby bucket), the three keep-alive
   * lines of every installed tracked app ({@link BatteryWhitelist#keepAliveScript}) and finally
   * the four read-only check lines ({@link #checkScript}) in the chosen PC terminal's syntax.
   *
   * <p>Editorial limits, kept on purpose:
   *
   * <ul>
   *   <li>Only {@code ! 수동 필요} rows add a command. A confirmed value (including the monitoring
   *       switch at 1, which only means the restriction is on) never adds a toggle here, so
   *       pasting the script can never lift the restriction by accident;
   *   <li>a manual row without an ADB fix (the OEM guide steps, the su read) is counted in
   *       {@link FullScript#manualOtherItems} and adds no line — PadGuard never invents a command
   *       for something ADB cannot change;
   *   <li>every package name goes through {@link BatteryWhitelist#validPackages(java.util.List)}'
   *       rule ({@link TrackerApps#isValidPackage(String)}), so shell metacharacters cannot reach
   *       the text; lines are de-duplicated in order;
   *   <li>PadGuard only builds, shows and copies the text — it never runs a command, and the read
   *       lines at the end only print values.
   * </ul>
   */
  public static FullScript fullScript(
      ServiceDoctor.Inputs in, List<String> trackedPackages, int shellKind) {
    ServiceDoctor.Inputs x = in == null ? new ServiceDoctor.Inputs() : in;
    int kind = PhantomProcess.normalizeShell(shellKind);
    LinkedHashSet<String> lines = new LinkedHashSet<>();
    int manualAdb = 0;
    int manualOther = 0;
    for (ServiceDoctor.Check c : ServiceDoctor.checks(x)) {
      if (c == null || c.state != ServiceDoctor.STATE_MANUAL) continue;
      int before = lines.size();
      if (ServiceDoctor.CHECK_PERMISSION.equals(c.id)) {
        lines.add(PhantomProcess.adbGrantCommand());
      } else if (ServiceDoctor.CHECK_BATTERY.equals(c.id)) {
        lines.add(batteryWhitelistAdd());
      } else if (ServiceDoctor.CHECK_BG.equals(c.id)) {
        lines.add(bgAppOpAllow());
        lines.add(standbyBucketActive());
      }
      if (lines.size() > before) manualAdb++;
      else manualOther++;
    }
    String keep = BatteryWhitelist.keepAliveScript(trackedPackages);
    if (!keep.isEmpty()) {
      for (String line : keep.split("\n")) lines.add(line);
    }
    int fixLines = lines.size();
    for (String line : checkScript(x.sdkInt, kind).split("\n")) lines.add(line);
    int checkLines = lines.size() - fixLines;
    StringBuilder sb = new StringBuilder();
    for (String line : lines) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(line);
    }
    int trackedApps = BatteryWhitelist.validPackages(trackedPackages).size();
    return new FullScript(sb.toString(), manualAdb, manualOther, trackedApps, fixLines, checkLines, kind);
  }

  // ------------------------------------- v0.2.0 self-found Deep Doze test (Brevent · App Ops)

  /** v0.2.0: number of lines in {@link #dozeTestScript()}. */
  public static final int DOZE_TEST_LINES = 3;

  /**
   * v0.2.0 self-found (Brevent · App Ops · DKMA Monster deep-Doze test): puts the device into
   * deep Doze right now, so the user can see whether a tracked app's alert still arrives. The
   * line is only shown and copied — PadGuard never runs it.
   */
  public static String dozeForceIdle() {
    return "adb shell dumpsys deviceidle force-idle";
  }

  /** v0.2.0: reads the deep Doze state ({@code IDLE} / {@code ACTIVE} / {@code INACTIVE}). */
  public static String dozeDeepState() {
    return "adb shell dumpsys deviceidle get deep";
  }

  /** v0.2.0: leaves the forced Doze state again. */
  public static String dozeUnforce() {
    return "adb shell dumpsys deviceidle unforce";
  }

  /** v0.2.0: the three-line copyable Doze test block — enter, read the state, release. */
  public static String dozeTestScript() {
    return dozeForceIdle() + "\n" + dozeDeepState() + "\n" + dozeUnforce();
  }

  // ------------------------------------- v0.2.2 self-found ColorOS hidden push blockers

  /**
   * v0.2.2 self-found (source: kabukabu-a11y/coloros-fcm README, Chinese ColorOS 16/17 FCM push
   * guardian, MIT): two push blockers that the keep-alive lines above do not read.
   *
   * <ul>
   *   <li><b>ColorOS Sleep standby optimization</b> — {@code Settings.Secure deepsleep_switch_state}
   *       is kept at 1 by ColorOS and cuts the network overnight, so overnight alerts can be
   *       delayed until the morning. 0 turns it off (the original 1 can be put back by hand).
   *   <li><b>Stopped state</b> — an app marked "stopped" receives no broadcasts (and if GMS is
   *       stopped the whole push chain dies). On Android 13+ {@code cmd package unstop <pkg>}
   *       clears that state; ColorOS 16/17 qualify.
   * </ul>
   *
   * PadGuard never runs these lines: the block is shown and copied only, like every other ADB
   * helper. Package names go through {@link TrackerApps#isValidPackage(String)} and
   * {@link BatteryWhitelist#validPackages(java.util.List)} so shell metacharacters cannot reach
   * the text.
   */
  public static final int COLOROS_PUSH_BASE_LINES = 2;

  /** Read-only: ColorOS Sleep standby optimization ({@code 0} = off, {@code 1} = on). */
  public static String colorosSleepRead() {
    return "adb shell settings get secure deepsleep_switch_state";
  }

  /** Turns ColorOS Sleep standby optimization off (no pipe, same in CMD / PowerShell / Shell). */
  public static String colorosSleepOff() {
    return "adb shell settings put secure deepsleep_switch_state 0";
  }

  /** Clears the stopped state of one validated package (Android 13+); "" for an invalid package. */
  public static String colorosUnstop(String pkg) {
    if (!TrackerApps.isValidPackage(pkg)) return "";
    return "adb shell cmd package unstop " + pkg;
  }

  /**
   * v0.2.3 audit fix: the strictly READ-ONLY inspection line (just
   * {@code settings get secure deepsleep_switch_state}). "점검 명령 복사" must not change the
   * setting — the v0.2.2 block bundled the {@code put … 0} write with the read.
   */
  public static String colorosReadScript() {
    return colorosSleepRead();
  }

  /**
   * v0.2.3 audit fix: the separate CHANGE block — the line that turns ColorOS Sleep standby
   * optimization off, then one {@code cmd package unstop <pkg>} line per valid tracked app
   * (validated, de-duplicated, in order). Never empty (at least the Sleep standby line) and
   * never executed by PadGuard — a user copies it only on purpose after reading the value.
   */
  public static String colorosFixScript(List<String> trackedPackages) {
    List<String> pkgs = BatteryWhitelist.validPackages(trackedPackages);
    StringBuilder sb = new StringBuilder();
    sb.append(colorosSleepOff());
    for (String pkg : pkgs) {
      String line = colorosUnstop(pkg);
      if (!line.isEmpty()) sb.append('\n').append(line);
    }
    return sb.toString();
  }

  /**
   * v0.2.2: the aggregate copy-only ColorOS hidden blocker block — the Sleep standby read line,
   * the line that turns it off, and one {@code cmd package unstop <pkg>} line for every valid
   * tracked app. Kept as {@code colorosReadScript() + "\n" + colorosFixScript(pkgs)}; the
   * v0.2.3 UI shows the read-only and change blocks separately.
   */
  public static String colorosScript(List<String> trackedPackages) {
    return colorosReadScript() + "\n" + colorosFixScript(trackedPackages);
  }

  // ------------------------------------- v0.2.4 GMS wakelock restriction + Sleep restore

  /**
   * v0.2.4 self-found (kabukabu-a11y/coloros-fcm · ByteJuno/fcmfix-coloros): Chinese ColorOS also
   * blocks GMS from holding wakelocks through the secure setting {@code google_restric_info}. A
   * value of {@code 0} means the restriction is off; any other value is the restricted state.
   *
   * <p>Like every ADB helper here, the read line and the {@code 0} line are only <b>shown and
   * copied</b> — PadGuard never runs them, and the {@code 0} line sits in its own block so the
   * read-only check can never change a value by accident.
   */
  public static final int GMS_RESTRICT_BASE_LINES = 2;

  /** v0.2.4: read-only GMS wakelock restriction value ({@code 0} = off, anything else = on). */
  public static String gmsRestrictRead() {
    return "adb shell settings get secure google_restric_info";
  }

  /** v0.2.4: sets the GMS wakelock restriction to {@code 0} (off). Copy-only, never run. */
  public static String gmsRestrictOff() {
    return "adb shell settings put secure google_restric_info 0";
  }

  /** v0.2.4: the read-only GMS wakelock restriction check line. */
  public static String colorosGmsReadScript() {
    return gmsRestrictRead();
  }

  /** v0.2.4: the separate GMS wakelock restriction change line (never executed by PadGuard). */
  public static String colorosGmsFixScript() {
    return gmsRestrictOff();
  }

  /** v0.2.4: restores ColorOS Sleep standby optimization to {@code 1} (on). Copy-only. */
  public static String colorosSleepOn() {
    return "adb shell settings put secure deepsleep_switch_state 1";
  }

  /**
   * v0.2.4: removes the key again — the original state when the read returned {@code null}. A
   * {@code settings delete} line (not a guessed {@code put 0}), so restoring a never-set key
   * cannot turn the optimization on or off. Copy-only.
   */
  public static String colorosSleepDelete() {
    return "adb shell settings delete secure deepsleep_switch_state";
  }

  // ------------------------------------- v0.2.5 per-app standby/app-op read + ColorOS 17 GMS push

  /** v0.2.5: read-only lines emitted per validated tracked app. */
  public static final int APP_READ_LINES_PER_APP = 2;

  /** Read-only: App Standby bucket of one validated package; "" for an invalid package. */
  public static String appStandbyRead(String pkg) {
    if (!TrackerApps.isValidPackage(pkg)) return "";
    return "adb shell am get-standby-bucket " + pkg;
  }

  /** Read-only: background app-op of one validated package; "" for an invalid package. */
  public static String appOpRead(String pkg) {
    if (!TrackerApps.isValidPackage(pkg)) return "";
    return "adb shell cmd appops get " + pkg + " RUN_ANY_IN_BACKGROUND";
  }

  /**
   * v0.2.5 (v0.2.4 candidate 1): a copy-only, strictly read-only bundle for every installed
   * tracked app — two lines each, its App Standby bucket and its {@code RUN_ANY_IN_BACKGROUND}
   * app-op, so the {@code ?} factors of {@code ProtectionScore} can be checked by hand. Packages
   * go through {@link TrackerApps#isValidPackage(String)} / {@link BatteryWhitelist#validPackages}
   * (valid, de-duplicated, in order); an empty input gives "". PadGuard never runs it.
   */
  public static String trackedBatteryReadScript(List<String> packages) {
    StringBuilder sb = new StringBuilder();
    for (String pkg : BatteryWhitelist.validPackages(packages)) {
      String bucket = appStandbyRead(pkg);
      String op = appOpRead(pkg);
      if (bucket.isEmpty() || op.isEmpty()) continue;
      if (sb.length() > 0) sb.append('\n');
      sb.append(bucket).append('\n').append(op);
    }
    return sb.toString();
  }

  /** The GMS package whose push path ColorOS 17 / China ROMs restrict (read-only checks). */
  public static final String GMS_PACKAGE = "com.google.android.gms";

  /**
   * v0.2.5 self-found (ByteJuno/fcmfix-coloros firmware notes, ColorOS 17 PLK110_17.0.0.102):
   * on Chinese ColorOS 17 the GMS package is missing from the Doze whitelist and can sit in the
   * restricted standby bucket 40 even when {@code google_restric_info} is 0. These checks only
   * read; PadGuard never runs them.
   */
  public static String gmsWhitelistRead(int shellKind) {
    String want = "com.google";
    switch (PhantomProcess.normalizeShell(shellKind)) {
      case PhantomProcess.SHELL_POWERSHELL:
        return "adb shell \"" + deviceIdleWhitelistDump() + "\" | Select-String " + want;
      case PhantomProcess.SHELL_POSIX:
        return "adb shell \"" + deviceIdleWhitelistDump() + " | grep " + want + "\"";
      default:
        return "adb shell \"" + deviceIdleWhitelistDump() + "\" | findstr " + want;
    }
  }

  /** Read-only: App Standby bucket of GMS (40 = restricted on ColorOS 17). */
  public static String gmsStandbyRead() {
    return "adb shell am get-standby-bucket " + GMS_PACKAGE;
  }

  /** v0.2.5: the two-line read-only ColorOS 17 GMS push check (whitelist + bucket). */
  public static String colorosGmsPushReadScript(int shellKind) {
    return gmsWhitelistRead(shellKind) + "\n" + gmsStandbyRead();
  }

  /** v0.2.5: copy-only line adding GMS to the Doze allow-list (undo with whitelist -…). */
  public static String gmsWhitelistAdd() {
    return "adb shell " + deviceIdleWhitelistDump() + " +" + GMS_PACKAGE;
  }
}
