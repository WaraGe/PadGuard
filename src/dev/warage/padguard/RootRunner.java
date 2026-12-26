// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * Runs shell commands through {@code su} (temporary root from Shark-en + KernelSU) and captures
 * exit code, stdout and stderr with a timeout.
 *
 * <p>v0.0.2 hardening (PadCTS v1.2.4 lesson — a stopped process ignores SIGTERM, only SIGKILL
 * reaches it):
 *
 * <ul>
 *   <li>on timeout the child is killed with {@link Process#destroyForcibly()} (SIGKILL) and reaped
 *       with a short {@code waitFor} so no zombie {@code su} is left behind;
 *   <li>the drain threads are joined with a short bound after a timeout (300 ms instead of 3 s
 *       each): a surviving grandchild can keep the stdout pipe open, and a timeout must never
 *       hold the caller much past the timeout itself;
 *   <li>the captured bytes are copied under the same lock the drain thread writes with, so a
 *       daemon drain thread that is still alive after the bound cannot race the copy;
 *   <li>stdin of the child is closed right after start (none of our commands reads stdin).
 * </ul>
 */
public class RootRunner {
  /** Per-stream capture cap (16 MB); once reached, the drain keeps reading and discarding so the
   *  child can never block on a full stderr/stdout pipe (v0.0.5: covered by a stderr-flood test). */
  static final int MAX_CAPTURE_BYTES = 16 * 1024 * 1024;

  /** How long the drain threads may keep the caller waiting after a timeout kill. */
  static final long TIMEOUT_DRAIN_JOIN_MS = 300;

  /** How long the drain threads may take to flush after a normal exit. */
  static final long NORMAL_DRAIN_JOIN_MS = 3000;

  /** How long the killed child gets to be reaped after SIGKILL. */
  static final long REAP_WAIT_SEC = 2;

  public static final class Result {
    public final boolean launched;
    public final String launchError;
    public final int exitCode;
    public final boolean timedOut;
    public final String stdout;
    public final String stderr;

    Result(
        boolean launched,
        String launchError,
        int exitCode,
        boolean timedOut,
        String stdout,
        String stderr) {
      this.launched = launched;
      this.launchError = launchError;
      this.exitCode = exitCode;
      this.timedOut = timedOut;
      this.stdout = stdout;
      this.stderr = stderr;
    }

    public boolean ok() {
      return launched && !timedOut && exitCode == 0;
    }

    /** Short, user-presentable reason the command failed. */
    public String failureDetail() {
      if (!launched) {
        // v0.1.3: the launch error is folded onto one bounded line like every other shell detail.
        String err = PhantomProcess.oneLine(launchError, PhantomProcess.MAX_DETAIL_CHARS);
        return err.isEmpty() ? Lang.t("cmd_launch_failed") : err;
      }
      if (timedOut) return Lang.t("cmd_timeout");
      String e = stderr == null ? "" : stderr.trim();
      String o = stdout == null ? "" : stdout.trim();
      // v0.1.3 audit: shell output goes through PhantomProcess.oneLine — control characters
      // (newlines, tabs, ESC/NUL …) collapse to single spaces and the tail is bounded to 240
      // characters, so unlike output (or a hostile package name) cannot break the toast/callout
      // line or flood it.
      String detail = PhantomProcess.oneLine(!e.isEmpty() ? e : o, PhantomProcess.MAX_DETAIL_CHARS);
      return detail.isEmpty() ? ("exit code " + exitCode) : detail;
    }
  }

  public Result su(String script, long timeoutSec) {
    return exec(new String[] {"su", "-c", script}, timeoutSec);
  }

  public Result sh(String script, long timeoutSec) {
    return exec(new String[] {"sh", "-c", script}, timeoutSec);
  }

  private static Result exec(String[] cmd, long timeoutSec) {
    Process p;
    try {
      p = new ProcessBuilder(cmd).redirectErrorStream(false).start();
    } catch (IOException e) {
      return launchFailed(e);
    } catch (RuntimeException e) {
      // v0.1.3 audit: SecurityException (a denied exec) and other runtime failures of the
      // process API come back as an honest launch failure instead of escaping the worker thread.
      return launchFailed(e);
    }
    // None of our commands reads stdin: close the pipe so the child never waits on it.
    try {
      closeQuietly(p.getOutputStream());
    } catch (RuntimeException e) {
      killHard(p);
      return launchFailed(e);
    }
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    final ByteArrayOutputStream err = new ByteArrayOutputStream();
    Thread tOut;
    Thread tErr;
    try {
      tOut = drain(p.getInputStream(), out);
      tErr = drain(p.getErrorStream(), err);
    } catch (RuntimeException e) {
      killHard(p);
      return launchFailed(e);
    }

    boolean finished;
    try {
      finished = p.waitFor(timeoutSec, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      // v0.1.5 audit: the caller thread was interrupted (shutdown/cancel). waitFor has already
      // cleared the interrupt flag, so kill+reap the child first while the flag is clear (the
      // old order re-interrupted before killHard, which made its reap wait throw at once and
      // left the child unreaped), give the drain threads the same short bound a timeout uses so
      // output printed before the interrupt is captured, and only then restore the interrupt
      // flag for the caller. Nothing is thrown: the interrupted command is a failed Result.
      killHard(p);
      joinQuietly(tOut, TIMEOUT_DRAIN_JOIN_MS);
      joinQuietly(tErr, TIMEOUT_DRAIN_JOIN_MS);
      Thread.currentThread().interrupt();
      return new Result(true, null, -1, true, text(out), text(err));
    } catch (RuntimeException e) {
      // v0.1.3 audit: a refused/illegal wait is reported as a failure, never thrown out of exec.
      killHard(p);
      return new Result(false, detailOf(e), -1, false, text(out), text(err));
    }
    boolean timedOut = !finished;
    if (timedOut) {
      killHard(p);
    }
    long joinMs = timedOut ? TIMEOUT_DRAIN_JOIN_MS : NORMAL_DRAIN_JOIN_MS;
    joinQuietly(tOut, joinMs);
    joinQuietly(tErr, joinMs);
    int code;
    try {
      code = timedOut ? -1 : p.exitValue();
    } catch (RuntimeException e) {
      code = -1;
    }
    return new Result(true, null, code, timedOut, text(out), text(err));
  }

  /** v0.1.3: a launch/process API failure reduced to a Result, never thrown to the caller. */
  private static Result launchFailed(Throwable t) {
    return new Result(false, detailOf(t), -1, false, "", "");
  }

  private static String detailOf(Throwable t) {
    String msg = t == null || t.getMessage() == null ? "" : t.getMessage();
    return PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);
  }

  /**
   * SIGKILL (destroyForcibly) the child — SIGTERM can never reach a SIGSTOP'd su/sh — and wait
   * briefly so the process is reaped instead of lingering as a zombie. The stdout/stderr drain
   * threads are never joined for long after this: a grandchild that inherited the pipe may keep
   * it open, and the caller must not be held past its timeout.
   */
  private static void killHard(Process p) {
    try {
      p.destroyForcibly();
    } catch (RuntimeException ignored) {
    }
    try {
      p.waitFor(REAP_WAIT_SEC, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (RuntimeException ignored) {
      // v0.1.3: an illegal/refused reap wait must not escape the timeout path.
    }
  }

  private static Thread drain(final InputStream in, final ByteArrayOutputStream sink) {
    Thread t =
        new Thread(
            () -> {
              byte[] buf = new byte[8192];
              try (InputStream s = in) {
                int n;
                while ((n = s.read(buf)) != -1) {
                  synchronized (sink) {
                    if (sink.size() < MAX_CAPTURE_BYTES) {
                      sink.write(buf, 0, Math.min(n, MAX_CAPTURE_BYTES - sink.size()));
                    }
                  }
                }
              } catch (IOException ignored) {
              }
            });
    t.setDaemon(true);
    t.start();
    return t;
  }

  /** Copies what arrived so far under the drain thread's lock (no race with a live drain). */
  private static String text(ByteArrayOutputStream sink) {
    synchronized (sink) {
      return new String(sink.toByteArray(), StandardCharsets.UTF_8);
    }
  }

  private static void closeQuietly(Closeable c) {
    if (c == null) return;
    try {
      c.close();
    } catch (IOException ignored) {
    }
  }

  private static void joinQuietly(Thread t, long ms) {
    try {
      t.join(ms);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /** Single-quotes a string for POSIX sh. */
  public static String q(String s) {
    if (s == null) return "''";
    return "'" + s.replace("'", "'\"'\"'") + "'";
  }
}
