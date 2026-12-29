// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.7 — in-app update download progress formatting and the horizontal bar state
// (pure Java, no Android imports).
package dev.warage.padguard;

/**
 * Formats the update download progress the SETTINGS UPDATE card shows while the APK streams in.
 *
 * <ul>
 *   <li>{@link #format(long, long)} — when the response declared a {@code Content-Length}:
 *       {@code "45% · 621 KB / 1.39 MB"} (decimal KB/MB/GB/TB only — no binary units);</li>
 *   <li>{@link #size(long)} — the compact decimal size used for a response without
 *       {@code Content-Length}: bytes only, never an invented percentage;</li>
 *   <li>{@link #isDeterminate(long)} — false when the total is unknown (0 or negative).</li>
 * </ul>
 *
 * <p>v0.3.6 (PadCTS v1.3.13 · NextStop v0.1.31 · PayCal cross-patch parity): the percentage is
 * computed from the bytes already written to the {@code .part} and the declared Content-Length,
 * clamped to 0..100 and overflow-safe for very large byte counts. The screen never shows a
 * fraction larger than the whole (the received amount is clamped to the total) and every size
 * is decimal ({@code 1 KB = 1,000 B}, {@code 1 MB = 1,000,000 B}).
 */
public final class UpdateProgress {
  private UpdateProgress() {}

  /** Decimal unit thresholds — 1 KB = 1,000 B, 1 MB = 1,000,000 B (never 1,024-based units). */
  private static final long KB = 1_000L;
  private static final long MB = 1_000_000L;

  /** True when the total size is known (a positive Content-Length) and a real percentage exists. */
  public static boolean isDeterminate(long total) {
    return total > 0L;
  }

  /**
   * Percentage 0..100 of {@code done} out of {@code total}; -1 when the total is unknown (0 or
   * negative). A received amount past the total clamps to 100, a negative one to 0. Large values
   * use a floating-point ratio so {@code done * 100} can never overflow into a negative result.
   */
  public static int percent(long done, long total) {
    if (total <= 0L) return -1;
    long d = Math.max(0L, done);
    if (d >= total) return 100;
    long p =
        d <= Long.MAX_VALUE / 100L
            ? (d * 100L) / total
            : (long) ((double) d * 100.0 / (double) total);
    return (int) Math.max(0L, Math.min(99L, p));
  }

  /**
   * Compact decimal size: {@code 999 B}, {@code 621 KB}, {@code 1.39 MB}, {@code 1.50 GB},
   * {@code 2.00 TB}. KB is a whole number; MB and above keep two decimals through {@link
   * AppUpdater#formatBytes(long)}. A negative count (unknown) returns "".
   */
  public static String size(long bytes) {
    if (bytes < 0L) return "";
    if (bytes < KB) return bytes + " B";
    if (bytes < MB) {
      long kb = Math.round(bytes / 1000.0);
      // 999,500..999,999 B would print "1000 KB" — hand it to formatBytes, which promotes to
      // "1.00 MB" instead of a four-digit KB value.
      if (kb < 1000L) return kb + " KB";
    }
    return AppUpdater.formatBytes(bytes);
  }

  /**
   * Progress text with a known total: {@code "45% · 621 KB / 1.39 MB"}. Returns "" when the total
   * is unknown — callers show {@link #size(long)} (bytes only) instead. The received amount is
   * clamped to the total so the text never shows more than the whole file.
   */
  public static String format(long done, long total) {
    if (!isDeterminate(total)) return "";
    long shown = Math.max(0L, Math.min(done, total));
    return percent(done, total) + "% \u00b7 " + size(shown) + " / " + size(total);
  }

  /** Whole total is already received (and a 100% update must always reach the screen). */
  public static boolean isFinal(long done, long total) {
    return total > 0L && done >= total;
  }

  // ---- v0.3.7: horizontal progress bar state (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11)

  /** v0.3.7: bar state while the total is unknown — the bar flows indeterminately (no fake %). */
  public static final int BAR_INDETERMINATE = -1;
  /** v0.3.7: bar state when there is no active download or it is being cancelled (bar hidden). */
  public static final int BAR_HIDDEN = -2;

  /**
   * v0.3.7: state of the solid horizontal bar under the UPDATE card's progress row — {@code
   * 0..100} ({@link #percent(long, long)}) when a download is active and the response declared a
   * {@code Content-Length}, {@link #BAR_INDETERMINATE} (-1) while the total is unknown, and
   * {@link #BAR_HIDDEN} (-2) once there is no active download or the user asked to cancel — so the
   * bar disappears on cancel, completion and failure instead of staying at a stale percentage.
   */
  public static int barState(boolean active, boolean canceling, long done, long total) {
    if (!active || canceling) return BAR_HIDDEN;
    if (!isDeterminate(total)) return BAR_INDETERMINATE;
    return percent(done, total);
  }
}
