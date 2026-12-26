// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java formatting for the in-app update download progress (v0.1.11).
// No Android imports so the known/unknown Content-Length formatting is covered by the JVM tests.
package dev.warage.padguard;

import java.util.Locale;

/**
 * Formats the update download progress the SETTINGS tab shows while an APK is downloading.
 *
 * <ul>
 *   <li>{@link #format(long, long)} — {@code "XX% · X.X / Y.Y MB"} when the total size is known
 *       (HTTP {@code Content-Length} or the release asset size);
 *   <li>{@link #isDeterminate(long)} — false when the total is unknown, so the screen shows an
 *       indeterminate progress bar and the byte counter through {@code update_progress_unknown}
 *       instead of inventing a percentage.
 * </ul>
 */
public final class UpdateProgress {
  private UpdateProgress() {}

  private static final long BYTES_PER_MB = 1024L * 1024L;

  /** True when the total size is known and the progress can show a real percentage. */
  public static boolean isDeterminate(long total) {
    return total > 0;
  }

  /**
   * Percentage 0..100 for {@code done} out of {@code total}; -1 when the total is unknown (0 or
   * negative). Values past the total clamp to 100, negative byte counts clamp to 0.
   */
  public static int percent(long done, long total) {
    if (total <= 0) return -1;
    long d = Math.max(0L, done);
    long p = d >= total ? 100L : (d * 100L) / total;
    return (int) Math.max(0L, Math.min(100L, p));
  }

  /** Size in MB with one decimal place (1024*1024 bytes per MB), e.g. {@code "1.2"}. */
  public static String megabytes(long bytes) {
    double mb = Math.max(0L, bytes) / (double) BYTES_PER_MB;
    return String.format(Locale.ROOT, "%.1f", mb);
  }

  /**
   * Known-length progress text: {@code "42% · 0.9 / 2.1 MB"}. Returns {@code ""} when the total is
   * unknown (use {@link #isDeterminate(long)} and the localized unknown-length caption instead).
   */
  public static String format(long done, long total) {
    if (!isDeterminate(total)) return "";
    return percent(done, total)
        + "% · "
        + megabytes(done)
        + " / "
        + megabytes(total)
        + " MB";
  }
}
