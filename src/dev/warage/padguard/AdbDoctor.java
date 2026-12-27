// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v0.1.16 pure-Java ADB keep-alive / state check helper (DKMA Monster per-step
// verification + Shizuku+ read-only checks). No Android imports, so the terminal-specific
// commands, the read-only rule and the recovery block are covered by the desktop JVM tests.
package dev.warage.padguard;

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
}
