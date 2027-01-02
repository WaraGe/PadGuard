// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — v1.0.1 optional Shizuku bridge (adb shell identity, no root).
//
// Runs one shell script through Shizuku's `newProcess` as the shell user (uid 2000) so PadGuard can
// read and write DeviceConfig (`device_config put/delete activity_manager max_phantom_processes`)
// and read the real ActivityManager value (`dumpsys activity settings`) on an unrooted device.
// Shizuku is NOT bundled: it is the separate `moe.shizuku.privileged.api` app. Every call is
// wrapped in try/catch — when Shizuku is missing, not running, pre-v11 or its permission was not
// granted, `usable()` is false and the WRITE_SECURE_SETTINGS / su paths work exactly as before.
package dev.warage.padguard;

import android.content.Context;
import android.content.pm.PackageManager;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

final class ShizukuBridge {
  private ShizukuBridge() {}

  /** Shizuku's application id. */
  static final String PKG = "moe.shizuku.privileged.api";
  /** Request code for Shizuku.requestPermission (result comes back to the listener). */
  static final int REQUEST_CODE = 0x5A01;
  /** Per-stream capture cap, same as RootRunner. */
  private static final int MAX_CAPTURE_BYTES = 16 * 1024 * 1024;
  private static final long DRAIN_JOIN_MS = 3000L;

  /** True when the Shizuku app is installed (needs the <queries> entry in the manifest). */
  static boolean installed(Context c) {
    try {
      c.getPackageManager().getPackageInfo(PKG, 0);
      return true;
    } catch (Throwable t) {
      return false;
    }
  }

  /** True while the Shizuku binder is alive. Never throws. */
  static boolean ping() {
    try {
      return rikka.shizuku.Shizuku.pingBinder();
    } catch (Throwable t) {
      return false;
    }
  }

  /** True when the connected Shizuku server is older than v11 (unsupported). */
  static boolean preV11() {
    try {
      return rikka.shizuku.Shizuku.isPreV11();
    } catch (Throwable t) {
      return true;
    }
  }

  /** True when PadGuard's Shizuku permission is granted. Never throws. */
  static boolean granted() {
    try {
      if (preV11()) return false;
      return rikka.shizuku.Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    } catch (Throwable t) {
      return false;
    }
  }

  /** True when a shell command can actually run through Shizuku right now. */
  static boolean usable() {
    return ping() && granted();
  }

  /** Asks Shizuku for its permission (the user confirms in the Shizuku app). Never throws. */
  static void requestPermission(int requestCode) {
    try {
      rikka.shizuku.Shizuku.requestPermission(requestCode);
    } catch (Throwable ignored) {
    }
  }

  /** True when the user chose "deny and don't ask again" in Shizuku. Never throws. */
  static boolean shouldShowRationale() {
    try {
      return rikka.shizuku.Shizuku.shouldShowRequestPermissionRationale();
    } catch (Throwable t) {
      return false;
    }
  }

  /**
   * Runs {@code /system/bin/sh -c script} as the Shizuku shell user and captures exit code,
   * stdout and stderr with a timeout. Never throws: every failure becomes a
   * {@link RootRunner.Result} that is not {@code ok()}.
   */
  static RootRunner.Result run(String script, long timeoutSec) {
    final String cmd = script == null ? "" : script;
    final rikka.shizuku.ShizukuRemoteProcess p;
    try {
      p = rikka.shizuku.Shizuku.newProcess(
          new String[] {"/system/bin/sh", "-c", cmd}, null, null);
    } catch (Throwable t) {
      return new RootRunner.Result(false, detail(t), -1, false, "", "");
    }
    if (p == null) {
      return new RootRunner.Result(false, "shizuku process null", -1, false, "", "");
    }
    try {
      try {
        p.getOutputStream().close();
      } catch (Throwable ignored) {
      }
      final ByteArrayOutputStream out = new ByteArrayOutputStream();
      final ByteArrayOutputStream err = new ByteArrayOutputStream();
      Thread tOut = drain(p.getInputStream(), out);
      Thread tErr = drain(p.getErrorStream(), err);

      boolean finished;
      try {
        finished = p.waitForTimeout(timeoutSec, TimeUnit.SECONDS);
      } catch (Throwable t) {
        finished = false;
      }
      boolean timedOut = !finished;
      if (timedOut) {
        try {
          p.destroy();
        } catch (Throwable ignored) {
        }
      }
      joinQuietly(tOut, timedOut ? 300L : DRAIN_JOIN_MS);
      joinQuietly(tErr, timedOut ? 300L : DRAIN_JOIN_MS);
      int code = -1;
      if (!timedOut) {
        try {
          code = p.exitValue();
        } catch (Throwable t) {
          code = -1;
        }
      }
      return new RootRunner.Result(true, null, code, timedOut, text(out), text(err));
    } catch (Throwable t) {
      try {
        p.destroy();
      } catch (Throwable ignored) {
      }
      return new RootRunner.Result(false, detail(t), -1, false, "", "");
    }
  }

  private static String detail(Throwable t) {
    String msg = t == null || t.getMessage() == null ? "" : t.getMessage();
    return PhantomProcess.oneLine(msg, PhantomProcess.MAX_DETAIL_CHARS);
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
              } catch (IOException | RuntimeException ignored) {
              }
            });
    t.setDaemon(true);
    t.start();
    return t;
  }

  private static String text(ByteArrayOutputStream sink) {
    synchronized (sink) {
      return new String(sink.toByteArray(), StandardCharsets.UTF_8);
    }
  }

  private static void joinQuietly(Thread t, long ms) {
    if (t == null) return;
    try {
      t.join(ms);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }
}
