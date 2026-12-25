// SPDX-License-Identifier: GPL-3.0-only
package dev.warage.padguard;

/**
 * PadGuard — pure-Java touch state machine for the custom Liquid Glass slider ({@link GlassSeekBar}).
 *
 * <p><b>v1.2.3 fix:</b> v1.2/v1.2.1 claimed every touch on ACTION_DOWN — it called
 * {@code requestDisallowInterceptTouchEvent(true)} and jumped the value to the finger's x right
 * away. Both sliders are full-width rows inside the Settings {@code ScrollView}, so
 * <ul>
 *   <li>a vertical swipe that started on a slider could not scroll the page (the parent ScrollView
 *       was blocked and the slider ate the gesture), and</li>
 *   <li>any accidental touch changed the transparency and persisted it immediately.</li>
 * </ul>
 * The platform SeekBar used by PadCTS ({@code AbsSeekBar.onTouchEvent}) does neither: inside a
 * scrolling container it only remembers the press point on ACTION_DOWN and starts dragging once
 * the horizontal travel passes the touch slop, and a finger that never passes the slop is treated
 * as a tap-seek on ACTION_UP. This state machine mirrors exactly that behaviour:
 *
 * <ul>
 *   <li>{@link #down} — remember the press point (no value change, no drag claim);</li>
 *   <li>{@link #move} — {@link Move#START_DRAG} after horizontal travel past the touch slop
 *       (the caller claims the drag and applies the first value), {@link Move#DRAG} while
 *       dragging, {@link Move#YIELD} when the movement is vertical-dominant so the ScrollView
 *       keeps the gesture, otherwise {@link Move#IGNORE};</li>
 *   <li>{@link #up} — {@link Up#TAP} when no drag ever started (tap-seek), {@link Up#END_DRAG}
 *       after a drag, otherwise {@link Up#NONE};</li>
 *   <li>{@link #cancel} — ends a drag and forgets the gesture.</li>
 * </ul>
 *
 * <p>Pure Java (no Android imports) so the desktop JVM tests cover every transition.
 */
public final class GlassSliderGesture {
  /** Result of a MOVE event. */
  public enum Move {
    /** Still inside the touch slop (or no touch): change nothing. */
    IGNORE,
    /** Horizontal travel passed the touch slop: claim the drag and apply the first value. */
    START_DRAG,
    /** A drag is running: track the finger horizontally. */
    DRAG,
    /** Vertical-dominant movement: leave the gesture to the scrolling parent. */
    YIELD
  }

  /** Result of an UP event (the gesture is always reset afterwards). */
  public enum Up {
    /** Nothing to do. */
    NONE,
    /** The press never became a drag: tap-seek to this x. */
    TAP,
    /** A drag ended: apply the final x and stop tracking. */
    END_DRAG
  }

  private enum Phase {
    IDLE,
    PRESSED,
    DRAGGING,
    YIELDED
  }

  private final float touchSlop;
  private Phase phase = Phase.IDLE;
  private float downX;
  private float downY;

  public GlassSliderGesture(float touchSlop) {
    this.touchSlop = Math.max(0f, touchSlop);
  }

  /** ACTION_DOWN: remember the press point only. */
  public void down(float x, float y) {
    phase = Phase.PRESSED;
    downX = x;
    downY = y;
  }

  /** ACTION_MOVE: decide whether this movement belongs to the slider or to the scroll parent. */
  public Move move(float x, float y) {
    switch (phase) {
      case PRESSED:
        {
          float dx = Math.abs(x - downX);
          float dy = Math.abs(y - downY);
          if (dx > touchSlop && dx >= dy) {
            phase = Phase.DRAGGING;
            return Move.START_DRAG;
          }
          if (dy > touchSlop && dy > dx) {
            phase = Phase.YIELDED;
            return Move.YIELD;
          }
          return Move.IGNORE;
        }
      case DRAGGING:
        return Move.DRAG;
      case YIELDED:
        return Move.YIELD;
      default:
        return Move.IGNORE;
    }
  }

  /** ACTION_UP: tap-seek, end a drag, or nothing. Always resets the gesture. */
  public Up up(float x, float y) {
    Up out = Up.NONE;
    if (phase == Phase.PRESSED) out = Up.TAP;
    else if (phase == Phase.DRAGGING) out = Up.END_DRAG;
    phase = Phase.IDLE;
    return out;
  }

  /** ACTION_CANCEL: true when a drag was in progress (the caller ends tracking). */
  public boolean cancel() {
    boolean wasDragging = phase == Phase.DRAGGING;
    phase = Phase.IDLE;
    return wasDragging;
  }

  /** True between a horizontal {@link Move#START_DRAG} and the UP/CANCEL that ends it. */
  public boolean dragging() {
    return phase == Phase.DRAGGING;
  }
}
