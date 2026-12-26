// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java record of the last successful tracked-list JSON backup (v0.1.7).
// No Android imports, so the change-detection rule is covered by the desktop JVM tests.
package dev.warage.padguard;

import java.util.List;

/**
 * The last successful JSON backup of the tracked-app list: when it was made ({@code whenMs}), how
 * many tracked apps it held ({@code count}) and — new in v0.1.7 — the SHA-256 content fingerprint
 * of the package list it wrote ({@code signature}, see {@link TrackerBackup#backupSignature}).
 *
 * <p>v0.1.6 compared only the backup-time count with the current tracked-app count, so swapping
 * one tracked app for another (same count, different packages) still read "지금과 같음". v0.1.7
 * stores the fingerprint next to the time and count in the {@code ui} SharedPreferences
 * ({@code backup_last_ms}, {@code backup_last_count}, {@code backup_last_sig}) and compares the
 * live list's fingerprint with it: a same-count swap now reads "이후 변경됨 — 다시 백업하세요".
 *
 * <p>A stamp saved by v0.1.5/v0.1.6 has no fingerprint ({@code signature} is {@code ""}). Such a
 * legacy stamp keeps the v0.1.6 count rule ({@link #sameAsNow}) — the old backup's content was
 * never recorded, so claiming "changed" would be a guess. Any stamp written by v0.1.7 or later
 * always carries a well-formed signature; a corrupted/absent pref value is normalized to
 * {@code ""} and treated the same honest way.
 */
public final class BackupStamp {
  /** SHA-256 hex digest length ({@link TrackerBackup#backupSignature}). */
  public static final int SIGNATURE_CHARS = 64;

  /**
   * v0.1.8: upper bound of the backup time — 2100-01-01T00:00:00Z in epoch ms. A hand-edited or
   * corrupted {@code backup_last_ms} pref (for example {@code Long.MAX_VALUE}) used to flow
   * straight into {@link CheckStamp#dateClock(long)}, which would render an absurd far-future
   * date such as year 292278994. Every realistic clock is far below this bound, so anything
   * above it is clamped to {@link #MAX_AT_MS} and can never reach the caption.
   */
  public static final long MAX_AT_MS = 4_102_444_800_000L;

  /** Backup time in epoch ms (0 = no backup yet; the caption is hidden). */
  public final long whenMs;
  /** Tracked-app count written into the backup (valid, de-duplicated). */
  public final int count;
  /** Lower-case SHA-256 hex fingerprint of the backed-up package list, or {@code ""} (legacy). */
  public final String signature;

  public BackupStamp(long whenMs, int count, String signature) {
    this.whenMs = Math.min(MAX_AT_MS, Math.max(0L, whenMs));
    this.count = Math.max(0, count);
    this.signature = normalizeSignature(signature);
  }

  /** The "no backup yet" stamp: time 0 (caption hidden), count 0, no signature. */
  public static BackupStamp none() {
    return new BackupStamp(0L, 0, "");
  }

  /** Snapshot of the current tracked list as a stamp taken at {@code whenMs}. */
  public static BackupStamp of(long whenMs, List<String> tracked) {
    return new BackupStamp(
        whenMs, TrackerBackup.exportedCount(tracked), TrackerBackup.backupSignature(tracked));
  }

  /** True when {@code s} is exactly 64 lower-case hex characters (a SHA-256 digest). */
  public static boolean isWellFormedSignature(String s) {
    if (s == null || s.length() != SIGNATURE_CHARS) return false;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
      if (!hex) return false;
    }
    return true;
  }

  /**
   * Accepts ASCII hex in either case around surrounding spaces and returns the lower-case 64-char
   * digest; anything else (wrong length, non-hex, full-width letters/digits, null) becomes
   * {@code ""} so a hand-edited pref can never take part in the comparison as a bogus value.
   */
  public static String normalizeSignature(String s) {
    if (s == null) return "";
    String t = s.trim();
    if (t.length() != SIGNATURE_CHARS) return "";
    StringBuilder sb = new StringBuilder(SIGNATURE_CHARS);
    for (int i = 0; i < t.length(); i++) {
      char c = t.charAt(i);
      if (c >= '0' && c <= '9') {
        sb.append(c);
      } else if (c >= 'a' && c <= 'f') {
        sb.append(c);
      } else if (c >= 'A' && c <= 'F') {
        sb.append((char) (c + 32));
      } else {
        return "";
      }
    }
    return sb.toString();
  }

  /** True when this stamp carries a content fingerprint (any backup made by v0.1.7+). */
  public boolean hasSignature() {
    return isWellFormedSignature(signature);
  }

  /** True when the stamp was actually recorded (the caption is shown only then). */
  public boolean present() {
    return whenMs > 0;
  }

  /**
   * True when the tracked list right now still matches this backup.
   *
   * <p>With a signature: the live list's fingerprint ({@code currentSignature}, computed with
   * {@link TrackerBackup#backupSignature}) must be a well-formed digest equal to this stamp's —
   * so adding, removing OR swapping a package all read "changed", while reordering the same set
   * of packages (the fingerprint is order-independent) still reads "same".
   *
   * <p>Legacy stamp (no signature, saved by v0.1.5/v0.1.6): the v0.1.6 count rule.
   */
  public boolean sameAsNow(int currentCount, String currentSignature) {
    if (hasSignature()) {
      String cur = normalizeSignature(currentSignature);
      return !cur.isEmpty() && signature.equals(cur);
    }
    return count >= 0 && count == currentCount;
  }

  /** Lang key of the last-backup change hint ({@code backup_state_same} / {@code _changed}). */
  public String stateKey(int currentCount, String currentSignature) {
    return sameAsNow(currentCount, currentSignature)
        ? TrackerBackup.BACKUP_STATE_SAME
        : TrackerBackup.BACKUP_STATE_CHANGED;
  }
}
