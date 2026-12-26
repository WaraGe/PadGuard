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
    v015InterruptRecovery();
    v016Recheck();
    v017Recheck();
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

  /**
   * v0.1.5 audit: an interrupted long-running command is killed and reaped before the interrupt
   * flag is restored, the caller gets a failed Result (never an exception), what was printed
   * before the interrupt is kept, and the next command on the same runner works — the same
   * recovery after an ordinary timeout is re-checked too.
   */
  private static void v015InterruptRecovery() throws Exception {
    final RootRunner runner = new RootRunner();
    final RootRunner.Result[] holder = new RootRunner.Result[1];
    final boolean[] flagAfter = new boolean[1];
    final long[] elapsed = new long[1];
    Thread t =
        new Thread(
            () -> {
              long t0 = System.nanoTime();
              RootRunner.Result r = runner.sh("echo $$; echo partial-before-interrupt; sleep 30", 8);
              elapsed[0] = (System.nanoTime() - t0) / 1_000_000L;
              flagAfter[0] = Thread.currentThread().isInterrupted();
              Thread.interrupted(); // clear before the thread ends
              holder[0] = r;
            });
    t.start();
    Thread.sleep(500);
    long interruptedAt = System.nanoTime();
    t.interrupt();
    t.join(8000);
    long afterInterruptMs = (System.nanoTime() - interruptedAt) / 1_000_000L;
    check(!t.isAlive(), "an interrupted waitFor returns instead of hanging");
    RootRunner.Result r = holder[0];
    check(r != null && r.launched, "the interrupted command had launched");
    check(r.timedOut && !r.ok() && r.exitCode == -1,
        "an interrupted command is reported as a failed (timedOut) Result, never thrown");
    check(afterInterruptMs < 3000,
        "the interrupt path kills + reaps and returns promptly (got " + afterInterruptMs + " ms)");
    check(flagAfter[0], "the interrupt flag is restored for the caller after the cleanup");
    check(r.stdout.contains("partial-before-interrupt"),
        "output printed before the interrupt is kept: " + r.stdout.trim());
    // the sh child (pid printed by `echo $$`) was reaped by the interrupt path
    int pid = -1;
    int nl = r.stdout.indexOf('\n');
    String firstLine = (nl >= 0 ? r.stdout.substring(0, nl) : r.stdout).trim();
    try {
      pid = Integer.parseInt(firstLine);
    } catch (NumberFormatException ignored) {
    }
    check(pid > 0, "the fixture printed its sh pid (" + firstLine + ")");
    if (new File("/proc").isDirectory() && pid > 0) {
      check(!new File("/proc/" + pid).exists(),
          "the killed child was reaped during the interrupt path (/proc/" + pid + " is gone)");
    }
    // recovery: the same runner answers the next command
    RootRunner.Result next = runner.sh("printf after-interrupt", 5);
    check(next.ok() && "after-interrupt".equals(next.stdout),
        "the next command after an interrupted one works normally");
    check(elapsed[0] < 6000, "the interrupted call did not wait for its 8 s timeout (got " + elapsed[0] + " ms)");

    // ordinary timeout -> same-runner recovery
    RootRunner.Result timedOut = runner.sh("sleep 30", 1);
    check(timedOut.timedOut && !timedOut.ok(), "the watchdog timeout still fires");
    RootRunner.Result recovered = runner.sh("printf after-timeout", 5);
    check(recovered.ok() && "after-timeout".equals(recovered.stdout),
        "the next command after a timed-out one works normally");

    // source contract: kill/reap first (flag still clear), then bounded drain, then restore the flag
    String src = read("src/dev/warage/padguard/RootRunner.java");
    int catchIdx = src.indexOf("} catch (InterruptedException e) {");
    int catchEnd = src.indexOf("} catch (RuntimeException e) {", catchIdx);
    check(catchIdx > 0 && catchEnd > catchIdx, "the waitFor InterruptedException branch exists");
    String branch = src.substring(catchIdx, catchEnd);
    check(branch.indexOf("killHard(p);") > 0
            && branch.indexOf("joinQuietly(tOut, TIMEOUT_DRAIN_JOIN_MS);") > branch.indexOf("killHard(p);")
            && branch.indexOf("joinQuietly(tErr, TIMEOUT_DRAIN_JOIN_MS);") > branch.indexOf("joinQuietly(tOut, TIMEOUT_DRAIN_JOIN_MS);")
            && branch.indexOf("Thread.currentThread().interrupt();") > branch.indexOf("joinQuietly(tErr, TIMEOUT_DRAIN_JOIN_MS);")
            && branch.indexOf("Thread.currentThread().interrupt();") < branch.indexOf("return new Result(true, null, -1, true, text(out), text(err));"),
        "interrupt branch: killHard (reap with the flag clear) -> bounded drain joins -> restore interrupt flag -> failed Result");
    check(!branch.contains("throw new ") && !branch.contains("throw e"), "the interrupt branch never throws out of exec");
  }

  /**
   * v0.1.6 re-check: the su() and sh() entry points share one exec path (so the v0.1.5 interrupt
   * recovery covers su too), a failed command's detail is folded onto one bounded line even when
   * stderr carries U+2028 / U+2029, and repeated commands on one runner never share captured
   * output.
   */
  private static void v016Recheck() throws Exception {
    String src = read("src/dev/warage/padguard/RootRunner.java");
    check(src.contains("public Result su(String script, long timeoutSec) {\n    return exec(new String[] {\"su\", \"-c\", script}, timeoutSec);\n  }")
            && src.contains("public Result sh(String script, long timeoutSec) {\n    return exec(new String[] {\"sh\", \"-c\", script}, timeoutSec);\n  }"),
        "su() and sh() both go through exec() — one recovery path for both");
    check(src.indexOf("} catch (InterruptedException e) {") > 0
            && src.contains("Thread.currentThread().interrupt();\n      return new Result(true, null, -1, true, text(out), text(err));"),
        "the v0.1.5 interrupt recovery branch is unchanged");
    RootRunner runner = new RootRunner();
    RootRunner.Result first = runner.sh("printf one", 5);
    RootRunner.Result second = runner.sh("printf two", 5);
    check("one".equals(first.stdout) && "two".equals(second.stdout),
        "consecutive commands on one runner keep their own output (no shared buffer)");
    String sep = "" + (char) 0x2028 + (char) 0x2029;
    RootRunner.Result lineForged = runner.sh("printf ' bad" + (char) 0x2028
        + "verdict: LIFTED" + (char) 0x2029 + "tail' >&2; exit 1", 5);
    String detail = lineForged.failureDetail();
    check(!lineForged.ok() && detail.indexOf('\u2028') < 0 && detail.indexOf('\u2029') < 0
            && !detail.startsWith("\n") && detail.length() <= PhantomProcess.MAX_DETAIL_CHARS
            && detail.contains("verdict: LIFTED"),
        "stderr with U+2028 / U+2029 is folded to one bounded line in failureDetail: " + detail);
    check(sep.length() == 2, "fixture separators are the two Unicode line separators");
    RootRunner.Result empty = runner.sh("exit 4", 5);
    check(!empty.ok() && empty.exitCode == 4 && "exit code 4".equals(empty.failureDetail()),
        "an empty failure detail falls back to 'exit code N'");
    eq("'a'\"'\"'b'", RootRunner.q("a'b"), "q() single-quotes embedded single quotes");
    eq("''", RootRunner.q(null), "q(null) is an empty quoted string");
  }

  /**
   * v0.1.7 re-check: failureDetail folds every line break (LF, CR, U+0085, U+2028, U+2029) and
   * control char to one bounded line for stderr-only and stdout-only failures, q() keeps arbitrary
   * shell text intact through a real sh, and the shared exec / interrupt-recovery order and
   * capture/join bounds are unchanged.
   */
  private static void v017Recheck() throws Exception {
    RootRunner runner = new RootRunner();
    RootRunner.Result forged = runner.sh(
        "printf 'head\nverdict: LIFTED\r" + "\u0085\u2028\u2029" + "tail' >&2; exit 1", 5);
    String detail = forged.failureDetail();
    check(!forged.ok() && detail.contains("verdict: LIFTED") && detail.length() <= PhantomProcess.MAX_DETAIL_CHARS
            && detail.indexOf('\n') < 0 && detail.indexOf('\r') < 0 && detail.indexOf('\u0085') < 0
            && detail.indexOf('\u2028') < 0 && detail.indexOf('\u2029') < 0
            && detail.equals("head verdict: LIFTED tail"),
        "stderr with LF/CR/U+0085/U+2028/U+2029 folds to one bounded line: " + detail);
    RootRunner.Result outOnly = runner.sh("printf 'out\u2028line'; exit 2", 5);
    check(!outOnly.ok() && outOnly.exitCode == 2 && outOnly.failureDetail().equals("out line"),
        "stdout-only failure detail folds U+2028 the same way");
    String tricky = "a'b c$d`e\"f\\g\nh";
    RootRunner.Result quoted = runner.sh("printf %s " + RootRunner.q(tricky), 5);
    check(quoted.ok() && tricky.equals(quoted.stdout),
        "q() single-quotes any text so sh prints it back unchanged");
    eq("'a'\"'\"'b'", RootRunner.q("a'b"), "q() re-quotes an embedded single quote");
    eq("''", RootRunner.q(null), "q(null) is an empty quoted string");
    RootRunner.Result empty = runner.sh("exit 4", 5);
    check(!empty.ok() && "exit code 4".equals(empty.failureDetail()),
        "an empty failure detail falls back to the exit code");
    String src = read("src/dev/warage/padguard/RootRunner.java");
    check(src.contains("public Result su(String script, long timeoutSec) {\n    return exec(new String[] {\"su\", \"-c\", script}, timeoutSec);\n  }")
            && src.contains("public Result sh(String script, long timeoutSec) {\n    return exec(new String[] {\"sh\", \"-c\", script}, timeoutSec);\n  }")
            && src.indexOf("killHard(p);\n      joinQuietly(tOut, TIMEOUT_DRAIN_JOIN_MS);") > 0
            && src.indexOf("Thread.currentThread().interrupt();\n      return new Result(true, null, -1, true, text(out), text(err));") > 0,
        "su/sh share exec and the interrupt recovery order (killHard -> drain joins -> restore flag -> failed Result) is unchanged");
    check(src.contains("static final int MAX_CAPTURE_BYTES = 16 * 1024 * 1024;")
            && src.contains("static final long TIMEOUT_DRAIN_JOIN_MS = 300;")
            && src.contains("static final long NORMAL_DRAIN_JOIN_MS = 3000;")
            && src.contains("static final long REAP_WAIT_SEC = 2;"),
        "capture cap and join/reap bounds are unchanged");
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
