// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java builder for the batch PC-ADB battery-optimization exemption commands
// (v0.0.5 benchmark: DKMA / appalive / Monik / Shizuku #237 all use `dumpsys deviceidle whitelist`).
// v0.0.6 audit: the reverse (`-`) commands for tracked apps that are already exempt, so an
// exemption PadGuard suggested can be undone with one copyable block as well.
package dev.warage.padguard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Batch command generator for the tracked apps whose battery optimization is still on.
 *
 * <p>Android has no public API a normal app can call to exempt <em>another</em> package from Doze
 * (only the shell/ADB user may run {@code dumpsys deviceidle whitelist +<pkg>}); the same holds
 * for ColorOS, where the "Unrestricted" battery setting is backed by that allowlist. PadGuard
 * therefore never runs it itself — it only builds the copyable ADB lines for the tracked apps that
 * are installed and not yet exempt, exactly like the other manual ADB blocks in the Guard tab.
 * The commands are idempotent and reversible ({@code +} adds, {@code -} removes): v0.0.6 adds
 * {@link #exemptTracked} and {@link #adbRestoreScript} for the removal direction.
 *
 * <p>v0.0.6 audit: every line is built from a package name that passed
 * {@link TrackerApps#isValidPackage(String)} (letters, digits, underscore and dots only), so a
 * shell metacharacter — {@code ; | & $ ` ( ) > < ' "}, whitespace or a newline — can never reach
 * the copied command. Both builders validate and de-duplicate again on their own, so they stay
 * safe even when called with an arbitrary list.
 */
public final class BatteryWhitelist {
  private BatteryWhitelist() {}

  /** Prefix of one add-to-Doze-allowlist command (the package name is appended). */
  public static final String ADB_ADD_PREFIX = "adb shell dumpsys deviceidle whitelist +";

  /** v0.0.6: prefix of one removal command that undoes a Doze allowlist entry. */
  public static final String ADB_REMOVE_PREFIX = "adb shell dumpsys deviceidle whitelist -";

  /**
   * Tracked apps that are installed and whose battery optimization exemption is not active yet:
   * valid package names, in tracked order, without duplicates. {@code installed} and
   * {@code batteryExempt} are the package names the screen read live from Android; null collections
   * count as empty.
   */
  public static List<String> needWhitelist(
      List<String> tracked, Collection<String> installed, Collection<String> batteryExempt) {
    return filterTracked(tracked, installed, batteryExempt, false);
  }

  /**
   * v0.0.6: tracked apps that are installed and already battery-optimized-exempt — the ones a
   * {@link #adbRestoreScript} removal command can undo. Same order, validation and de-duplication
   * rules as {@link #needWhitelist(List, Collection, Collection)}.
   */
  public static List<String> exemptTracked(
      List<String> tracked, Collection<String> installed, Collection<String> batteryExempt) {
    return filterTracked(tracked, installed, batteryExempt, true);
  }

  private static List<String> filterTracked(
      List<String> tracked,
      Collection<String> installed,
      Collection<String> batteryExempt,
      boolean wantExempt) {
    List<String> out = new ArrayList<>();
    if (tracked == null) return out;
    Set<String> installedSet = installed == null ? new HashSet<String>() : new HashSet<>(installed);
    Set<String> exemptSet =
        batteryExempt == null ? new HashSet<String>() : new HashSet<>(batteryExempt);
    Set<String> seen = new LinkedHashSet<>();
    for (String pkg : tracked) {
      if (!TrackerApps.isValidPackage(pkg)) continue;
      if (!installedSet.contains(pkg)) continue;
      if (exemptSet.contains(pkg) != wantExempt) continue;
      if (seen.add(pkg)) out.add(pkg);
    }
    return out;
  }

  /**
   * The copyable ADB block: one {@code adb shell dumpsys deviceidle whitelist +<pkg>} line per
   * package in order. Invalid or duplicate entries are ignored; an empty input gives "".
   */
  public static String adbScript(List<String> packages) {
    return script(packages, ADB_ADD_PREFIX);
  }

  /**
   * v0.0.6: the reverse copyable block — one {@code adb shell dumpsys deviceidle whitelist -<pkg>}
   * line per package in order, removing the package from the Doze allowlist again. Same validation
   * and de-duplication as {@link #adbScript(List)}; an empty input gives "".
   */
  public static String adbRestoreScript(List<String> packages) {
    return script(packages, ADB_REMOVE_PREFIX);
  }

  // ------------------------------------- v0.1.19 keep-alive command builder (Monik benchmark)

  /**
   * v0.1.19 self-found (Monik · DKMA Monster "Allow" procedure): prefix of the background app-op
   * line — {@code adb shell cmd appops set <pkg> RUN_ANY_IN_BACKGROUND allow}.
   */
  public static final String ADB_APPOP_PREFIX = "adb shell cmd appops set ";

  /** App-op suffix: allow running in the background. */
  public static final String ADB_APPOP_SUFFIX = " RUN_ANY_IN_BACKGROUND allow";

  /** Prefix of the App Standby bucket line — {@code adb shell am set-standby-bucket <pkg> active}. */
  public static final String ADB_BUCKET_PREFIX = "adb shell am set-standby-bucket ";

  /** Standby bucket suffix: the active bucket (10). */
  public static final String ADB_BUCKET_SUFFIX = " active";

  /** Lines built for one package by {@link #keepAliveScript(List)}. */
  public static final int KEEPALIVE_LINES_PER_APP = 3;

  /**
   * v0.2.6: one package's background app-op allow line; "" for an invalid package name. Shared
   * by {@link #keepAliveScript(List)} and the protection-score action dialog (root fix: one
   * validated place builds the command).
   */
  public static String appOpAllowLine(String pkg) {
    if (!TrackerApps.isValidPackage(pkg)) return "";
    return ADB_APPOP_PREFIX + pkg + ADB_APPOP_SUFFIX;
  }

  /** v0.2.6: one package's active App Standby bucket line; "" for an invalid package name. */
  public static String standbyBucketActiveLine(String pkg) {
    if (!TrackerApps.isValidPackage(pkg)) return "";
    return ADB_BUCKET_PREFIX + pkg + ADB_BUCKET_SUFFIX;
  }

  /**
   * v0.2.0: the package names that can safely go into a copied command — valid per
   * {@link TrackerApps#isValidPackage(String)} (letters, digits, underscore, dots only) and
   * without duplicates, in input order. Null entries and invalid names are dropped. Every script
   * builder and the UI's counts go through this one rule, so a shell metacharacter (`;`, `|`,
   * `&`, backtick, `$()`, newline, quotes) can never reach a copied line even from an arbitrary
   * list.
   */
  public static List<String> validPackages(List<String> packages) {
    List<String> out = new ArrayList<>();
    if (packages == null) return out;
    Set<String> seen = new LinkedHashSet<>();
    for (String pkg : packages) {
      if (!TrackerApps.isValidPackage(pkg) || !seen.add(pkg)) continue;
      out.add(pkg);
    }
    return out;
  }

  /**
   * v0.1.19: one copyable PC-ADB block that allows the tracked apps to keep running in the
   * background on an aggressive ROM — three lines per package: the {@code RUN_ANY_IN_BACKGROUND}
   * app-op ({@code allow}), the {@code active} App Standby bucket and the Doze allow-list
   * ({@code dumpsys deviceidle whitelist +<pkg>}, the same line {@link #adbScript} builds).
   * Packages go through the same {@link TrackerApps#isValidPackage(String)} check and
   * de-duplication as the whitelist scripts, so no shell metacharacter can reach a copied line;
   * an empty input gives "". PadGuard only builds the text and never runs it.
   */
  public static String keepAliveScript(List<String> packages) {
    StringBuilder sb = new StringBuilder();
    for (String pkg : validPackages(packages)) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(appOpAllowLine(pkg));
      sb.append('\n').append(standbyBucketActiveLine(pkg));
      sb.append('\n').append(ADB_ADD_PREFIX).append(pkg);
    }
    return sb.toString();
  }

  private static String script(List<String> packages, String prefix) {
    StringBuilder sb = new StringBuilder();
    for (String pkg : validPackages(packages)) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(prefix).append(pkg);
    }
    return sb.toString();
  }
}
