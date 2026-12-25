// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — desktop JVM tests for the v1.2.3 Liquid Glass slider touch fix (GlassSliderGesture +
// GlassSeekBar). No Android imports: pure state-machine checks plus source contracts.
package dev.warage.padguard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public final class SliderTouchTest {
  private static int checks = 0;

  public static void main(String[] args) throws Exception {
    gestureStates();
    tapIsATapSeek();
    dragNeedsHorizontalSlop();
    verticalSwipeYieldsToTheScrollView();
    cancelAndReset();
    edgeCases();
    trackGeometry();
    sourceContracts();
    System.out.println("PASS: SliderTouchTest JVM tests (" + checks + " checks)");
  }

  /** v0.0.2 audit (PadCTS v1.2.3 lesson): a thin 6dp track, never a track stretched to view height. */
  private static void trackGeometry() throws IOException {
    String seek = read("src/dev/warage/padguard/GlassSeekBar.java");
    check(seek.contains("trackHalf = 3f * density;"), "track half-thickness is 3dp (6dp track)");
    check(seek.contains("thumbRadius = 11f * density;"), "thumb radius is 11dp");
    check(seek.contains("canvas.drawRoundRect(left, cy - trackHalf, right, cy + trackHalf, trackHalf, trackHalf,"),
        "inactive track is drawn at the 6dp thickness around the vertical centre");
    check(seek.contains("canvas.drawRoundRect(left, cy - trackHalf, cx, cy + trackHalf, trackHalf, trackHalf,"),
        "active fill uses the same 6dp thickness");
    check(seek.contains("int desiredH = Math.round(48f * density);"), "slider keeps a 48dp touch height");
    check(!seek.contains("bounds.top") && !seek.contains("bounds.bottom"),
        "the track is never stretched to the view bounds (no fat pill)");
    check(seek.contains("float cy = h * 0.5f;"), "track is vertically centred");
  }

  /** v1.2.3: ACTION_DOWN only remembers the press; nothing is claimed or changed yet. */
  private static void gestureStates() {
    GlassSliderGesture g = new GlassSliderGesture(8f);
    check(!g.dragging(), "a fresh gesture is not dragging");
    g.down(100f, 50f);
    check(!g.dragging(), "ACTION_DOWN does not start a drag (no claim, no value jump)");
    eq("a tiny move inside the touch slop is IGNORE", GlassSliderGesture.Move.IGNORE,
        g.move(104f, 50f));
    check(!g.dragging(), "still not dragging inside the touch slop");
  }

  /** A press that never crosses the slop is a tap-seek (AbsSeekBar ACTION_UP without drag). */
  private static void tapIsATapSeek() {
    GlassSliderGesture g = new GlassSliderGesture(8f);
    g.down(120f, 40f);
    eq("small jitter then UP is a TAP", GlassSliderGesture.Up.TAP, g.up(123f, 43f));
    eq("after TAP the next UP without DOWN is NONE", GlassSliderGesture.Up.NONE, g.up(123f, 43f));
    // A pure vertical press/release (scroll attempt that stayed under the slop) is also a TAP
    // only when the finger never moved past the slop — the ScrollView keeps the gesture when it did.
    GlassSliderGesture h = new GlassSliderGesture(8f);
    h.down(200f, 40f);
    eq("UP after moving past the slop horizontally is END_DRAG (not TAP)",
        GlassSliderGesture.Up.END_DRAG, dragThenUp(h, 200f, 40f, 230f, 40f));
  }

  private static void dragNeedsHorizontalSlop() {
    GlassSliderGesture g = new GlassSliderGesture(8f);
    g.down(100f, 50f);
    eq("exactly at the touch slop is still IGNORE (must exceed it)", GlassSliderGesture.Move.IGNORE,
        g.move(108f, 50f));
    eq("one pixel past the slop STARTs the drag", GlassSliderGesture.Move.START_DRAG,
        g.move(109f, 50f));
    check(g.dragging(), "dragging() is true after START_DRAG");
    eq("further moves are DRAG", GlassSliderGesture.Move.DRAG, g.move(150f, 52f));
    eq("a vertical drift during a drag stays DRAG (the drag owns the gesture)", GlassSliderGesture.Move.DRAG,
        g.move(151f, 90f));
    eq("UP ends the drag", GlassSliderGesture.Up.END_DRAG, g.up(160f, 52f));
    check(!g.dragging(), "no longer dragging after UP");
    // leftward drag is symmetric
    GlassSliderGesture l = new GlassSliderGesture(8f);
    l.down(300f, 50f);
    eq("leftward travel past the slop also STARTs a drag", GlassSliderGesture.Move.START_DRAG,
        l.move(291f, 50f));
  }

  private static void verticalSwipeYieldsToTheScrollView() {
    GlassSliderGesture g = new GlassSliderGesture(8f);
    g.down(100f, 50f);
    eq("vertical-dominant move past the slop YIELDs to the ScrollView", GlassSliderGesture.Move.YIELD,
        g.move(103f, 70f));
    check(!g.dragging(), "a YIELDed gesture never claims the drag");
    eq("later horizontal movement in the same swipe stays YIELD", GlassSliderGesture.Move.YIELD,
        g.move(140f, 90f));
    eq("UP after a YIELD does nothing", GlassSliderGesture.Up.NONE, g.up(140f, 90f));
    // A diagonal move that is more horizontal than vertical still drags.
    GlassSliderGesture d = new GlassSliderGesture(8f);
    d.down(100f, 50f);
    eq("diagonal move with dx > dy STARTs the drag", GlassSliderGesture.Move.START_DRAG,
        d.move(112f, 58f));
    // A vertical move inside the slop is ignored, then a horizontal past the slop drags.
    GlassSliderGesture m = new GlassSliderGesture(8f);
    m.down(100f, 50f);
    eq("vertical move inside the slop is IGNORE", GlassSliderGesture.Move.IGNORE, m.move(100f, 56f));
    eq("then a horizontal move past the slop STARTs the drag", GlassSliderGesture.Move.START_DRAG,
        m.move(91f, 56f));
  }

  private static void cancelAndReset() {
    GlassSliderGesture g = new GlassSliderGesture(8f);
    g.down(100f, 50f);
    check(!g.cancel(), "CANCEL before a drag reports no drag (nothing to end)");
    eq("after CANCEL the gesture is idle", GlassSliderGesture.Move.IGNORE, g.move(200f, 50f));
    g.down(100f, 50f);
    eq("drag starts", GlassSliderGesture.Move.START_DRAG, g.move(120f, 50f));
    check(g.cancel(), "CANCEL during a drag reports the drag so the caller ends tracking");
    check(!g.dragging(), "CANCEL clears the drag state");
    g.down(10f, 10f);
    eq("a new DOWN after CANCEL starts fresh", GlassSliderGesture.Move.START_DRAG, g.move(30f, 10f));
  }

  private static void edgeCases() {
    // zero / negative slop: any horizontal movement starts the drag
    GlassSliderGesture z = new GlassSliderGesture(0f);
    z.down(10f, 10f);
    eq("zero slop: 1 px horizontal STARTs the drag", GlassSliderGesture.Move.START_DRAG, z.move(11f, 10f));
    GlassSliderGesture n = new GlassSliderGesture(-5f);
    n.down(10f, 10f);
    eq("negative slop is clamped to 0", GlassSliderGesture.Move.START_DRAG, n.move(11f, 10f));
    // UP without DOWN never taps
    GlassSliderGesture i = new GlassSliderGesture(8f);
    eq("UP without DOWN is NONE", GlassSliderGesture.Up.NONE, i.up(5f, 5f));
    check(!i.cancel(), "CANCEL without DOWN is false");
  }

  /** The custom slider must mirror AbsSeekBar instead of claiming the touch on ACTION_DOWN. */
  private static void sourceContracts() throws IOException {
    String seek = read("src/dev/warage/padguard/GlassSeekBar.java");
    String gesture = read("src/dev/warage/padguard/GlassSliderGesture.java");

    check(!gesture.contains("import android."), "GlassSliderGesture is pure Java (no Android imports)");
    check(seek.contains("new GlassSliderGesture(ViewConfiguration.get(c).getScaledTouchSlop())"),
        "GlassSeekBar feeds the platform touch slop to GlassSliderGesture");
    check(seek.contains("private final GlassSliderGesture gesture;"),
        "GlassSeekBar keeps one Gesture instance");
    check(!seek.contains("dragging = true") && !seek.contains("boolean dragging"),
        "the old immediate-drag flag is gone");

    String down = block(seek, "case MotionEvent.ACTION_DOWN:", "case MotionEvent.ACTION_MOVE:");
    check(down.contains("gesture.down(e.getX(), e.getY());"),
        "ACTION_DOWN only records the press point in the gesture");
    check(!stripComments(down).contains("requestDisallowInterceptTouchEvent"),
        "ACTION_DOWN no longer blocks the ScrollView (a vertical swipe can still scroll)");
    check(!stripComments(down).contains("updateFromTouch")
            && !stripComments(down).contains("onStartTrackingTouch"),
        "ACTION_DOWN does not jump the value or start tracking (accidental touches change nothing)");

    String move = block(seek, "case MotionEvent.ACTION_MOVE:", "case MotionEvent.ACTION_UP:");
    check(move.contains("switch (gesture.move(e.getX(), e.getY()))"), "ACTION_MOVE asks the gesture");
    String start = block(move, "case START_DRAG:", "case DRAG:");
    check(start.contains("claimDrag();")
            && start.contains("listener.onStartTrackingTouch(this);")
            && start.contains("updateFromTouch(e.getX());"),
        "START_DRAG claims the drag, starts tracking and applies the first value");
    check(start.indexOf("claimDrag();") < start.indexOf("updateFromTouch(e.getX());"),
        "the drag is claimed before the first value update");
    String drag = block(move, "case DRAG:", "default:");
    check(drag.contains("updateFromTouch(e.getX());") && !drag.contains("claimDrag"),
        "DRAG tracks the finger without re-claiming");

    String up = block(seek, "case MotionEvent.ACTION_UP:", "case MotionEvent.ACTION_CANCEL:");
    String tap = block(up, "case TAP:", "case END_DRAG:");
    check(tap.contains("listener.onStartTrackingTouch(this);")
            && tap.contains("updateFromTouch(e.getX());")
            && tap.contains("listener.onStopTrackingTouch(this);"),
        "TAP (no drag) is a tap-seek like AbsSeekBar");
    String end = block(up, "case END_DRAG:", "default:");
    check(end.contains("updateFromTouch(e.getX());") && end.contains("endDrag();"),
        "END_DRAG applies the final value and ends tracking");

    String cancel = seek.substring(seek.indexOf("case MotionEvent.ACTION_CANCEL:"));
    check(cancel.contains("if (gesture.cancel()) endDrag();"),
        "ACTION_CANCEL ends a running drag (parent ScrollView took the gesture)");
    check(seek.contains("private void claimDrag()")
            && seek.contains("getParent().requestDisallowInterceptTouchEvent(true);")
            && seek.contains("private void endDrag()")
            && seek.contains("getParent().requestDisallowInterceptTouchEvent(false);"),
        "the parent disallow is only set in claimDrag and released in endDrag");
    int claimCalls = countOf(seek, "requestDisallowInterceptTouchEvent(true)");
    int releaseCalls = countOf(seek, "requestDisallowInterceptTouchEvent(false)");
    // The constructor does not touch the parent; the only (true) call is inside claimDrag().
    int claimDef = seek.indexOf("private void claimDrag()");
    int disallowAt = seek.indexOf("requestDisallowInterceptTouchEvent(true)");
    check(claimCalls == 1 && releaseCalls == 1 && claimDef > 0 && disallowAt > claimDef,
        "requestDisallowInterceptTouchEvent(true) appears exactly once, inside claimDrag()");
  }

  private static GlassSliderGesture.Up dragThenUp(
      GlassSliderGesture g, float x0, float y0, float x1, float y1) {
    g.down(x0, y0);
    eq("drag started", GlassSliderGesture.Move.START_DRAG, g.move(x1, y1));
    return g.up(x1 + 2f, y1);
  }

  private static String block(String src, String from, String to) {
    int a = src.indexOf(from);
    if (a < 0) return "";
    int b = src.indexOf(to, a + from.length());
    return b > a ? src.substring(a, b) : src.substring(a);
  }

  /** Drops // line comments so contract checks look at code, not at explanatory text. */
  private static String stripComments(String src) {
    StringBuilder out = new StringBuilder();
    for (String line : src.split("\n", -1)) {
      int c = line.indexOf("//");
      out.append(c >= 0 ? line.substring(0, c) : line).append('\n');
    }
    return out.toString();
  }

  private static int countOf(String s, String needle) {
    int n = 0;
    int i = 0;
    while ((i = s.indexOf(needle, i)) >= 0) {
      n++;
      i += needle.length();
    }
    return n;
  }

  private static String read(String path) throws IOException {
    return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
  }

  private static void check(boolean ok, String label) {
    checks++;
    if (!ok) throw new AssertionError("FAILED: " + label);
  }

  private static void eq(String label, Object expected, Object actual) {
    boolean ok = expected == null ? actual == null : expected.equals(actual);
    check(ok, label + (ok ? "" : " (expected " + expected + ", got " + actual + ")"));
  }
}
