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
   *
   * <p>v0.1.13: when {@code done} is larger than {@code Long.MAX_VALUE / 100} the integer
   * multiplication {@code done * 100} overflowed to a negative number and percent returned 0
   * (NextStop v0.1.13 catch). Large values now use a floating-point ratio and stay in 0..99
   * until the total is actually reached.
   */
  public static int percent(long done, long total) {
    if (total <= 0) return -1;
    long d = Math.max(0L, done);
    if (d >= total) return 100;
    long p =
        d <= Long.MAX_VALUE / 100L
            ? (d * 100L) / total
            : (long) ((double) d * 100.0 / (double) total);
    return (int) Math.max(0L, Math.min(99L, p));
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
    // v0.1.13: clamp the shown byte count to the total — a stream that reports one byte past
    // the total used to render "100% · 2.2 / 2.1 MB" (received larger than the whole file).
    long shown = Math.max(0L, Math.min(done, total));
    return percent(done, total)
        + "% · "
        + megabytes(shown)
        + " / "
        + megabytes(total)
        + " MB";
  }

  /** Whole total is already received (and a 100% update must always reach the screen). */
  public static boolean isFinal(long done, long total) {
    return total > 0L && done >= total;
  }
}
