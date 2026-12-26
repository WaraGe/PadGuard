// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the v0.0.2 RootRunner hardening: real sh processes with a
// timeout (SIGKILL + reap), a grandchild that keeps the stdout pipe open, stdin closed right
// after start, and the source contracts of the timeout path. No Android imports.
package dev.warage.padguard;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class RootRunnerTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    normalCommands();
    stderrAndFailureDetail();
    timeoutIsReportedAndKilled();
    grandchildHoldingThePipeDoesNotStallTheCaller();
    stdinIsClosed();
    stderrFlood();
    sourceContracts();
    System.out.println("PASS: RootRunner JVM tests (" + checks + " checks)");
  }

  private static void normalCommands() {
    RootRunner runner = new RootRunner();
    RootRunner.Result r = runner.sh("printf hello", 5);
    check(r.launched, "sh launched");
    check(r.ok(), "exit 0 is ok");
    check(!r.timedOut, "not timed out");
    eq(0, r.exitCode, "exit code 0");
    eq("hello", r.stdout, "stdout captured");
    eq("", r.stderr, "stderr empty");
    check(r.launchError == null, "no launch error");

    // A large output is captured completely (drain threads joined after normal exit).
    RootRunner.Result big = runner.sh("i=0; while [ $i -lt 2000 ]; do echo line$i; i=$((i+1)); done", 10);
    check(big.ok(), "loop command ok");
    check(big.stdout.contains("line0") && big.stdout.contains("line1999"), "large stdout fully captured");
    check(big.stdout.length() > 15000, "large stdout length kept");

    // UTF-8 survives the capture.
    RootRunner.Result utf = runner.sh("printf '한글 ✓'", 5);
    check(utf.ok() && utf.stdout.equals("한글 ✓"), "UTF-8 stdout kept");
  }

  private static void stderrAndFailureDetail() {
    RootRunner runner = new RootRunner();
    RootRunner.Result r = runner.sh("echo oops >&2; exit 3", 5);
    check(r.launched, "launched");
    check(!r.ok(), "exit 3 is not ok");
    eq(3, r.exitCode, "exit code 3");
    eq("", r.stdout, "stdout empty");
    check(r.stderr.contains("oops"), "stderr captured");
    check(r.failureDetail().contains("oops"), "failureDetail prefers stderr");
    check(!r.timedOut, "not a timeout");

    RootRunner.Result empty = runner.sh("exit 7", 5);
    eq(7, empty.exitCode, "exit 7");
    check(empty.failureDetail().contains("7"), "failureDetail falls back to exit code");
  }

  private static void timeoutIsReportedAndKilled() {
    RootRunner runner = new RootRunner();
    long t0 = System.nanoTime();
    RootRunner.Result r = runner.sh("sleep 30", 1);
    long ms = (System.nanoTime() - t0) / 1_000_000L;
    check(r.launched, "launched before timeout");
    check(r.timedOut, "sleep 30 with 1s timeout is a timeout");
    check(!r.ok(), "timeout is never ok");
    eq(-1, r.exitCode, "timeout exit code -1");
    check(ms >= 900, "waited for the timeout (got " + ms + " ms)");
    check(ms < 5000, "returned promptly after the timeout kill (got " + ms + " ms)");
    PhantomProcess.Outcome oc =
        PhantomProcess.classify(r.launched, r.timedOut, r.exitCode, r.stdout, r.stderr);
    eq(PhantomProcess.OUT_TIMEOUT, oc.status, "classified as OUT_TIMEOUT");
    check(r.failureDetail().equals(Lang.t("cmd_timeout")), "failureDetail names the timeout");

    // Output produced before the timeout is kept.
    long t1 = System.nanoTime();
    RootRunner.Result partial = runner.sh("echo partial; sleep 30", 1);
    long ms1 = (System.nanoTime() - t1) / 1_000_000L;
    check(partial.timedOut, "partial command timed out");
    check(partial.stdout.contains("partial"), "output before the timeout is kept");
    check(ms1 < 5000, "partial timeout returns promptly (got " + ms1 + " ms)");
  }

  /**
   * `sleep 20 & wait`: sh forks a grandchild that inherits the stdout pipe. Killing sh with
   * SIGKILL cannot kill that grandchild, so before v0.0.2 the two 3-second drain joins held the
   * caller ~6 s past the timeout. The bounded join must return quickly and still keep what arrived.
   */
  private static void grandchildHoldingThePipeDoesNotStallTheCaller() {
    RootRunner runner = new RootRunner();
    long t0 = System.nanoTime();
    RootRunner.Result r = runner.sh("sleep 20 & echo started; wait", 1);
    long ms = (System.nanoTime() - t0) / 1_000_000L;
    check(r.timedOut, "grandchild command timed out");
    check(r.stdout.contains("started"), "output printed before the timeout is kept");
    check(ms >= 900, "waited for the timeout (got " + ms + " ms)");
    check(ms < 4500, "a grandchild holding the pipe does not stall past the timeout (got " + ms + " ms)");
  }

  private static void stdinIsClosed() {
    RootRunner runner = new RootRunner();
    long t0 = System.nanoTime();
    RootRunner.Result r = runner.sh("cat", 5);
    long ms = (System.nanoTime() - t0) / 1_000_000L;
    check(r.launched, "cat launched");
    check(r.ok(), "cat sees EOF on the closed stdin and exits 0 (no hang)");
    eq("", r.stdout, "cat printed nothing");
    check(ms < 3000, "cat returned right away (got " + ms + " ms)");
  }

  /**
   * v0.0.5 audit: a child flooding stderr (20 MB > the 16 MB cap, without newlines in the payload)
   * must not deadlock on a full pipe, must be drained to completion, and the captured stderr is
   * capped at MAX_CAPTURE_BYTES while the command still exits normally.
   */
  private static void stderrFlood() {
    RootRunner runner = new RootRunner();
    long t0 = System.nanoTime();
    RootRunner.Result flood =
        runner.sh("head -c 20000000 /dev/zero | tr '\\0' 'x' >&2", 20);
    long ms = (System.nanoTime() - t0) / 1_000_000L;
    check(flood.launched && flood.ok() && !flood.timedOut,
        "20 MB stderr flood exits 0 without a timeout (got " + ms + " ms)");
    check(flood.stderr.length() == RootRunner.MAX_CAPTURE_BYTES,
        "captured stderr is capped at MAX_CAPTURE_BYTES (got " + flood.stderr.length() + ")");
    check(flood.stdout.isEmpty(), "the stderr flood leaves stdout empty");
    check(ms < 15000, "stderr flood completes promptly (got " + ms + " ms)");

    // Continuous stderr output that runs into the timeout is still killed and reported honestly.
    long t1 = System.nanoTime();
    RootRunner.Result endless = runner.sh("yes flood >&2", 1);
    long ms1 = (System.nanoTime() - t1) / 1_000_000L;
    check(endless.timedOut && !endless.ok(), "endless stderr output hits the timeout");
    check(ms1 >= 900 && ms1 < 5000, "endless stderr output is killed promptly after the timeout (got " + ms1 + " ms)");
    check(endless.stderr.length() <= RootRunner.MAX_CAPTURE_BYTES,
        "endless stderr capture never exceeds the cap (" + endless.stderr.length() + ")");
    check(endless.stderr.length() > 0 && endless.stderr.charAt(0) == 'f',
        "stderr produced before the timeout is kept");

    // A stopped (SIGSTOP) child ignores SIGTERM; only SIGKILL (destroyForcibly) reaches it
    // (PadCTS v1.2.4 lesson). The timeout must still kill and reap it promptly.
    long t2 = System.nanoTime();
    RootRunner.Result stopped = runner.sh("kill -STOP $$; sleep 30", 1);
    long ms2 = (System.nanoTime() - t2) / 1_000_000L;
    check(stopped.timedOut && !stopped.ok(), "a SIGSTOPped child is reported as a timeout");
    check(ms2 >= 900 && ms2 < 5000,
        "a SIGSTOPped child is killed with SIGKILL and reaped promptly (got " + ms2 + " ms)");
  }

  private static void sourceContracts() throws IOException {
    String src = read("src/dev/warage/padguard/RootRunner.java");
    for (String needle : new String[] {
      "p.destroyForcibly();",
      "private static void killHard(Process p)",
      "p.waitFor(REAP_WAIT_SEC, TimeUnit.SECONDS)",
      "TIMEOUT_DRAIN_JOIN_MS = 300",
      "NORMAL_DRAIN_JOIN_MS = 3000",
      "REAP_WAIT_SEC = 2",
      "joinQuietly(tOut, joinMs)",
      "joinQuietly(tErr, joinMs)",
      "private static String text(ByteArrayOutputStream sink)",
      "synchronized (sink)",
      "closeQuietly(p.getOutputStream());",
      "t.setDaemon(true)",
      "static final int MAX_CAPTURE_BYTES = 16 * 1024 * 1024;",
      "if (sink.size() < MAX_CAPTURE_BYTES)",
      "Math.min(n, MAX_CAPTURE_BYTES - sink.size())"
    }) {
      check(src.contains(needle), "RootRunner v0.0.2 source has: " + needle);
    }
    int timeoutBranch = src.indexOf("boolean timedOut = !finished;");
    int kill = src.indexOf("killHard(p);", timeoutBranch);
    int join = src.indexOf("joinQuietly(tOut, joinMs);");
    check(timeoutBranch > 0 && kill > timeoutBranch && join > kill,
        "timeout -> SIGKILL + reap (killHard) -> bounded drain join");
    check(src.indexOf("closeQuietly(p.getOutputStream());") < src.indexOf("tOut = drain(p.getInputStream(), out);"),
        "stdin is closed before the drain threads start");
    check(!src.contains("join(3000)") && !src.contains("join(3 "),
        "the old unbounded-style 3 s join override is gone");
    check(src.indexOf("synchronized (sink)") < src.indexOf("sink.toByteArray()"),
        "the copy happens under the drain thread's lock");
  }

  private static String read(String path) throws IOException {
    return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
  }

  private static void eq(Object want, Object got, String label) {
    check(want == null ? got == null : want.equals(got),
        label + " (want " + want + ", got " + got + ")");
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }
}
