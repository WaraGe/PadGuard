// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java builder for the batch PC-ADB battery-optimization exemption commands
// (v0.0.5 benchmark: DKMA / appalive / Monik / Shizuku #237 all use `dumpsys deviceidle whitelist`).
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
 * The commands are idempotent and reversible ({@code +} adds, {@code -} removes).
 */
public final class BatteryWhitelist {
  private BatteryWhitelist() {}

  /** Prefix of one add-to-Doze-allowlist command (the package name is appended). */
  public static final String ADB_ADD_PREFIX = "adb shell dumpsys deviceidle whitelist +";

  /**
   * Tracked apps that are installed and whose battery optimization exemption is not active yet:
   * valid package names, in tracked order, without duplicates. {@code installed} and
   * {@code batteryExempt} are the package names the screen read live from Android; null collections
   * count as empty.
   */
  public static List<String> needWhitelist(
      List<String> tracked, Collection<String> installed, Collection<String> batteryExempt) {
    List<String> out = new ArrayList<>();
    if (tracked == null) return out;
    Set<String> installedSet = installed == null ? new HashSet<String>() : new HashSet<>(installed);
    Set<String> exemptSet =
        batteryExempt == null ? new HashSet<String>() : new HashSet<>(batteryExempt);
    Set<String> seen = new LinkedHashSet<>();
    for (String pkg : tracked) {
      if (!TrackerApps.isValidPackage(pkg)) continue;
      if (!installedSet.contains(pkg) || exemptSet.contains(pkg)) continue;
      if (seen.add(pkg)) out.add(pkg);
    }
    return out;
  }

  /**
   * The copyable ADB block: one {@code adb shell dumpsys deviceidle whitelist +<pkg>} line per
   * package in order. Invalid or duplicate entries are ignored; an empty input gives "".
   */
  public static String adbScript(List<String> packages) {
    StringBuilder sb = new StringBuilder();
    if (packages == null) return "";
    Set<String> seen = new LinkedHashSet<>();
    for (String pkg : packages) {
      if (!TrackerApps.isValidPackage(pkg) || !seen.add(pkg)) continue;
      if (sb.length() > 0) sb.append('\n');
      sb.append(ADB_ADD_PREFIX).append(pkg);
    }
    return sb.toString();
  }
}
