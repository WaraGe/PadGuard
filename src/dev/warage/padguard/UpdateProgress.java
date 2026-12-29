// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.7 → v0.3.8 — in-app update download progress formatting, the horizontal bar
// state, the cancel-outcome model, the monotonic elapsed ms and the TalkBack announcement
// bucket (pure Java, no Android imports). PadCTS v1.3.15 · PadFont v1.3.13 parity.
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

  // ---- v0.3.8: cancel outcome, monotonic download elapsed ms + TalkBack announcement bucket
  // (PadCTS v1.3.15 · PadFont v1.3.13 parity)

  /** v0.3.8: the user did not ask to cancel this download. */
  public static final int CANCEL_NONE = 0;
  /** v0.3.8: a cancel request stopped the download (interrupted before verification). */
  public static final int CANCEL_DONE = 1;
  /** v0.3.8: a cancel request arrived after the worker had already verified the APK. */
  public static final int CANCEL_TOO_LATE = 2;

  /**
   * v0.3.8: what became of a [다운로드 취소] request when the worker finished. No request →
   * {@link #CANCEL_NONE}; a request whose result is {@code ok} → {@link #CANCEL_TOO_LATE} (the
   * worker had already verified the APK — the installer must not open behind the user's back);
   * otherwise interrupted → {@link #CANCEL_DONE}. A request followed by a failure for another
   * reason (e.g. out of space) is not counted as a user cancel.
   */
  public static int cancelOutcome(boolean cancelRequested, boolean ok, boolean interrupted) {
    if (!cancelRequested) return CANCEL_NONE;
    if (ok) return CANCEL_TOO_LATE;
    return interrupted ? CANCEL_DONE : CANCEL_NONE;
  }

  /**
   * v0.3.8: download elapsed time in ms from two {@link System#nanoTime()} readings (monotonic,
   * so a wall-clock change cannot make the duration negative or huge). A zero/non-positive delta
   * returns 0, a sub-millisecond delta rounds up to 1 ms, and the result is clamped to
   * {@link DownloadHistory#MAX_ELAPSED_MS}. The subtraction stays correct across a nanoTime
   * wrap-around.
   */
  public static long elapsedMs(long startNanos, long endNanos) {
    long delta = endNanos - startNanos;
    if (delta <= 0L) return 0L;
    long ms = delta / 1_000_000L;
    if (ms <= 0L) ms = 1L;
    return Math.min(ms, DownloadHistory.MAX_ELAPSED_MS);
  }

  /**
   * v0.3.8: TalkBack announcement bucket for the streaming progress row, so the screen does not
   * read out every 64 KB step. With a known total a new bucket starts every 10% (0..10, 100% =
   * 10); without a total the bucket advances once per decimal megabyte (0..64, the APK cap). A
   * negative count counts as 0. The UI announces only when this value changes (or when a retry /
   * verify / canceling notice forces an announcement).
   */
  public static int announceBucket(long done, long total) {
    long d = Math.max(0L, done);
    if (isDeterminate(total)) {
      int p = percent(d, total);
      if (p < 0) p = 0;
      return Math.min(10, p / 10);
    }
    long mb = d / 1_000_000L;
    return (int) Math.max(0L, Math.min(64L, mb));
  }
}
