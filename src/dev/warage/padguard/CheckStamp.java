// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java clock label for the NOTIFICATION GUARD card's "방금 점검 · 06:30" line
// (v0.0.9). No Android imports so the HH:mm formatting is covered by the desktop JVM tests.
package dev.warage.padguard;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Small clock formatter for the tracked-list fresh-check stamp (v0.0.9). */
public final class CheckStamp {
  private CheckStamp() {}

  /**
   * Local 24-hour clock "HH:mm" of {@code epochMs} in {@code tz}, or "" when no check has run yet
   * (0 or negative). The caption is {@code Lang.f("notify_checked_at", clock)}.
   */
  public static String clock(long epochMs, TimeZone tz) {
    if (epochMs <= 0) return "";
    TimeZone zone = tz == null ? TimeZone.getTimeZone("UTC") : tz;
    SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.ROOT);
    fmt.setTimeZone(zone);
    return fmt.format(new Date(epochMs));
  }

  /** Same as {@link #clock(long, TimeZone)} in the device time zone. */
  public static String clock(long epochMs) {
    return clock(epochMs, TimeZone.getDefault());
  }
}
