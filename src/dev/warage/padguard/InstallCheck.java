// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java pre-install compatibility check for the in-app update.
// Android's package installer only says "App not installed" when the downloaded APK was signed
// with a different key (for example the mis-signed v1.0 from 2026-12-25 01:05 KST, key
// 1fe61230…18ae81, against the original key 408e290b…fd239d), when its versionCode is lower than
// the installed one, or when the package name differs. This class decides that up front so the
// app can show a clear explanation instead of letting the installer fail silently.
package dev.warage.padguard;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Pure-Java install compatibility rules (no Android imports, JVM-testable). */
public final class InstallCheck {
  /** The downloaded APK may be installed over the running app. */
  public static final String OK = "ok";
  /** Installed app and downloaded APK are signed by different keys. */
  public static final String SIGNER_MISMATCH = "signer_mismatch";
  /** Downloaded APK has a lower versionCode than the installed app. */
  public static final String DOWNGRADE = "downgrade";
  /** Downloaded APK is a different package. */
  public static final String PACKAGE_MISMATCH = "package_mismatch";
  /**
   * v0.0.4: the downloaded file cannot be parsed as a package archive at all — a truncated or
   * corrupt APK (for example a file damaged in cache, or a stale pending install whose bytes were
   * corrupted). Android would only say "App not installed", so PadGuard names it as corrupt,
   * deletes the file and asks for a fresh download.
   */
  public static final String CORRUPT = "corrupt";

  private InstallCheck() {}

  /**
   * Turns a set of certificate fingerprints (lower/upper-case SHA-256 hex) into one canonical
   * comma-joined value: trimmed, lower-cased, de-duplicated and sorted so signer order does not
   * matter. Returns "" when nothing usable was supplied.
   */
  public static String normalizeFingerprints(String[] sha256Hexes) {
    if (sha256Hexes == null) return "";
    TreeSet<String> set = new TreeSet<>();
    for (String h : sha256Hexes) {
      if (h == null) continue;
      String t = h.trim().toLowerCase(Locale.ROOT);
      if (!t.isEmpty()) set.add(t);
    }
    StringBuilder sb = new StringBuilder();
    for (String h : set) {
      if (sb.length() > 0) sb.append(',');
      sb.append(h);
    }
    return sb.toString();
  }

  /** True when both canonical signer sets are known and identical. */
  public static boolean sameSigners(String installedSigners, String archiveSigners) {
    if (installedSigners == null || archiveSigners == null) return false;
    String a = installedSigners.trim().toLowerCase(Locale.ROOT);
    String b = archiveSigners.trim().toLowerCase(Locale.ROOT);
    if (a.isEmpty() || b.isEmpty()) return false;
    return a.equals(b);
  }

  /** v0.3.0: the pending APK's signer cannot be read or the installed signer is unknown. */
  public static final int SIGNER_STATE_UNKNOWN = 0;
  /** v0.3.0: the pending APK and the installed app share the same signer set. */
  public static final int SIGNER_STATE_MATCH = 1;
  /** v0.3.0: the pending APK is signed by a different key. */
  public static final int SIGNER_STATE_MISMATCH = 2;

  /**
   * v0.3.0: one-line install summary state — match / mismatch / unknown from the two canonical
   * signer sets. Empty or null on either side is unknown (never guessed as a match).
   */
  public static int signerState(String installedSigners, String archiveSigners) {
    if (installedSigners == null || archiveSigners == null) return SIGNER_STATE_UNKNOWN;
    String a = installedSigners.trim().toLowerCase(Locale.ROOT);
    String b = archiveSigners.trim().toLowerCase(Locale.ROOT);
    if (a.isEmpty() || b.isEmpty()) return SIGNER_STATE_UNKNOWN;
    return a.equals(b) ? SIGNER_STATE_MATCH : SIGNER_STATE_MISMATCH;
  }

  /**
   * v1.0.0 final audit: the signer state the waiting-APK card and its detail dialog show — like
   * {@link #signerState(String, String)} but a valid v3 key rotation counts as a match. Before,
   * the summary caption and the success-detail signer line used exact set equality, so an APK
   * signed with the next key of a rotation lineage read "불일치" while the install check
   * ({@link #check(String, String, String, String, long, long)} → {@link #signersCoverInstalled})
   * accepted the very same file. Known and equal, or the archive's signer list covering every
   * installed signer → {@link #SIGNER_STATE_MATCH}; both known but not covering →
   * {@link #SIGNER_STATE_MISMATCH}; anything unreadable stays {@link #SIGNER_STATE_UNKNOWN}.
   */
  public static int signerCompatState(String installedSigners, String archiveSigners) {
    if (installedSigners == null || archiveSigners == null) return SIGNER_STATE_UNKNOWN;
    String a = installedSigners.trim().toLowerCase(Locale.ROOT);
    String b = archiveSigners.trim().toLowerCase(Locale.ROOT);
    if (a.isEmpty() || b.isEmpty()) return SIGNER_STATE_UNKNOWN;
    if (a.equals(b) || signersCoverInstalled(a, b)) return SIGNER_STATE_MATCH;
    return SIGNER_STATE_MISMATCH;
  }

  /** v0.3.0: Lang key for {@link #signerState(String, String)} — 일치 / 불일치 / 확인 불가. */
  public static String signerSummaryKey(int state) {
    if (state == SIGNER_STATE_MATCH) return "update_signer_match";
    if (state == SIGNER_STATE_MISMATCH) return "update_signer_mismatch";
    return "update_signer_unknown";
  }

  /**
   * True when every signer fingerprint of the installed app also appears in the archive's signer
   * list (v1.1.3). An ordinary re-sign gives two equal sets, which {@link #sameSigners} already
   * accepts. With Android's APK Signature Scheme v3 key rotation the new APK's signing history
   * ({@code getSigningCertificateHistory()}) lists its new key first and the previous key that
   * signed the installed app after it, so the installed set is a strict subset while Android
   * still accepts the update through the lineage proof. Requiring equality raised a false
   * "different signing key" block — PadGuard would tell the user to uninstall before updating a
   * perfectly valid rotated release. Parity with PadCTS's AppUpdater.signerSetCoveredBy.
   */
  public static boolean signersCoverInstalled(String installedSigners, String archiveSigners) {
    if (installedSigners == null || archiveSigners == null) return false;
    String a = installedSigners.trim().toLowerCase(Locale.ROOT);
    String b = archiveSigners.trim().toLowerCase(Locale.ROOT);
    if (a.isEmpty() || b.isEmpty()) return false;
    Set<String> archive = new TreeSet<>();
    for (String s : b.split(",")) {
      String t = s.trim();
      if (!t.isEmpty()) archive.add(t);
    }
    if (archive.isEmpty()) return false;
    int count = 0;
    for (String s : a.split(",")) {
      String t = s.trim();
      if (t.isEmpty()) continue;
      count++;
      if (!archive.contains(t)) return false;
    }
    return count > 0;
  }

  /** True when the archive would be refused with INSTALL_FAILED_VERSION_DOWNGRADE. */
  public static boolean isDowngrade(long installedVersionCode, long archiveVersionCode) {
    return installedVersionCode > 0
        && archiveVersionCode > 0
        && archiveVersionCode < installedVersionCode;
  }

  /**
   * Returns one of {@link #OK}, {@link #PACKAGE_MISMATCH}, {@link #SIGNER_MISMATCH} or
   * {@link #DOWNGRADE}. Unknown archive values (null/blank signers, versionCode 0) never block
   * the install: the system installer stays the final authority.
   */
  public static String check(
      String installedPackage,
      String archivePackage,
      String installedSigners,
      String archiveSigners,
      long installedVersionCode,
      long archiveVersionCode) {
    if (installedPackage != null
        && archivePackage != null
        && !archivePackage.trim().isEmpty()
        && !installedPackage.equals(archivePackage.trim())) {
      return PACKAGE_MISMATCH;
    }
    if (archiveSigners != null
        && !archiveSigners.trim().isEmpty()
        && installedSigners != null
        && !installedSigners.trim().isEmpty()
        && !sameSigners(installedSigners, archiveSigners)
        && !signersCoverInstalled(installedSigners, archiveSigners)) {
      return SIGNER_MISMATCH;
    }
    if (isDowngrade(installedVersionCode, archiveVersionCode)) return DOWNGRADE;
    return OK;
  }

  /**
   * v0.0.4: same rules as {@link #check} once the file has been parsed by Android. When even the
   * package archive is unreadable ({@code archiveParsed == false}) the reason is {@link #CORRUPT}.
   */
  public static String checkParsed(
      boolean archiveParsed,
      String installedPackage,
      String archivePackage,
      String installedSigners,
      String archiveSigners,
      long installedVersionCode,
      long archiveVersionCode) {
    if (!archiveParsed) return CORRUPT;
    return check(
        installedPackage,
        archivePackage,
        installedSigners,
        archiveSigners,
        installedVersionCode,
        archiveVersionCode);
  }

  /** Lang key of the dialog body explaining {@code reason} (the blocking reasons only). */
  public static String messageKey(String reason) {
    if (SIGNER_MISMATCH.equals(reason)) return "update_sig_mismatch_text";
    if (DOWNGRADE.equals(reason)) return "update_downgrade_text";
    if (PACKAGE_MISMATCH.equals(reason)) return "update_package_mismatch_text";
    if (CORRUPT.equals(reason)) return "update_corrupt_text";
    return "";
  }

  /** Lang key of the short one-line status shown in the update card for {@code reason}. */
  public static String statusKey(String reason) {
    if (SIGNER_MISMATCH.equals(reason)) return "update_sig_mismatch_status";
    if (DOWNGRADE.equals(reason)) return "update_downgrade_status";
    if (PACKAGE_MISMATCH.equals(reason)) return "update_package_mismatch_status";
    if (CORRUPT.equals(reason)) return "update_corrupt_status";
    return "";
  }

  /** v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 · PayCal v0.6.10 parity): the waiting APK's minSdk is newer than this device. */
  public static final String MIN_SDK = "minsdk";
  /** v0.3.16: the waiting APK's versionCode equals the installed app's, so installing changes nothing. */
  public static final String SAME_VERSION = "same";

  /**
   * v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 · PayCal v0.6.10 parity): one decision for whether
   * the waiting APK can be installed at all. An install-check block ({@link #SIGNER_MISMATCH} ·
   * {@link #DOWNGRADE} · {@link #PACKAGE_MISMATCH} · {@link #CORRUPT}) comes first, then a minSdk
   * newer than the device SDK ({@link #MIN_SDK}) and finally a versionCode equal to the installed
   * app's ({@link #SAME_VERSION}); unknown values (0) never raise a false block and minSdk is
   * checked before the same versionCode. Returns {@link #OK} when the install may proceed.
   */
  public static String pendingBlock(
      String blockReason,
      int minSdk,
      long archiveVersionCode,
      int deviceSdk,
      long installedVersionCode) {
    if (blockReason != null
        && !blockReason.trim().isEmpty()
        && !OK.equals(blockReason.trim())) {
      return blockReason.trim();
    }
    if (minSdk > 0 && deviceSdk > 0 && minSdk > deviceSdk) return MIN_SDK;
    if (archiveVersionCode > 0L
        && installedVersionCode > 0L
        && archiveVersionCode == installedVersionCode) {
      return SAME_VERSION;
    }
    return OK;
  }

  /** v0.3.16: true when {@code block} is any blocking reason (not null, not blank, not OK). */
  public static boolean isBlocked(String block) {
    return block != null && !block.trim().isEmpty() && !OK.equals(block.trim());
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity — 설치 상태 캐시 수명주기): stamp of
   * the installed package state the in-memory caches were filled from —
   * {@code "versionCode|lastUpdateTime"} (negative or unknown parts clamp to 0). "" when both
   * are unknown (0), so a failed read never looks like a new package.
   */
  public static String installedStamp(long versionCode, long lastUpdateTime) {
    if (versionCode <= 0L && lastUpdateTime <= 0L) return "";
    return Math.max(0L, versionCode) + "|" + Math.max(0L, lastUpdateTime);
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): true when the installed-state caches
   * filled under {@code cachedStamp} must be dropped because the installed package changed. A
   * cold cache (no stamp yet) or an unreadable current stamp ("") never drops anything — only
   * a known, different stamp does.
   */
  public static boolean installedStateStale(String cachedStamp, String currentStamp) {
    String c = cachedStamp == null ? "" : cachedStamp;
    String n = currentStamp == null ? "" : currentStamp;
    if (c.isEmpty() || n.isEmpty()) return false;
    return !c.equals(n);
  }
}
