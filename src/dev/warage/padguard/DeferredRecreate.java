// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — pure-Java gate that defers an auto-theme recreate() while background work runs
// (PadFont v1.2.4 lesson). No Android imports so the desktop JVM tests cover every transition.
package dev.warage.padguard;

/**
 * In Auto theme a system light/dark flip recreates the activity so colors, glass and the status
 * bar re-resolve together. Recreating while a toggle / su action / update download is in flight
 * destroys the instance that owns the worker result: its completion is posted to a destroyed
 * activity (dropped), and the recreated screen can read the pre-toggle state — a stale screen
 * with no notice. This gate records the flip instead and lets the caller recreate once the work
 * has finished. If the system flips back before that, the pending recreate is cleared.
 */
public final class DeferredRecreate {
  private boolean pending;

  /**
   * A system dark/light flip arrived. Returns true when the caller may recreate right now (no work
   * in flight); otherwise remembers the flip and returns false.
   */
  public boolean onSystemThemeFlip(boolean working) {
    if (working) {
      pending = true;
      return false;
    }
    pending = false;
    return true;
  }

  /** Background work finished: true once when a deferred recreate should run now. */
  public boolean onWorkFinished() {
    if (!pending) return false;
    pending = false;
    return true;
  }

  /** True while a flip is waiting for the running work to finish. */
  public boolean pending() {
    return pending;
  }

  /** The device flipped back (or the screen is going away): nothing left to recreate for. */
  public void clear() {
    pending = false;
  }
}
