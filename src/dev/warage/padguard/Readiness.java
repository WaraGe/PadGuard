// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — tiny status-level model shared by Views (pills/dots) so the view layer compiles
// without the PadFont font-readiness logic (no Android imports).
package dev.warage.padguard;

/** Pure-Java status levels used by {@link Views#levelPill} and {@link Views#levelColor}. */
public final class Readiness {
  private Readiness() {}

  public enum Level {
    OK,
    WARN,
    FAIL,
    INFO
  }

  /** A simple labelled status used by {@link Views#checkRow}. */
  public static final class Check {
    public final String label;
    public final String detail;
    public final String pill;
    public final Level level;

    public Check(String label, String detail, String pill, Level level) {
      this.label = label;
      this.detail = detail;
      this.pill = pill;
      this.level = level;
    }
  }
}
