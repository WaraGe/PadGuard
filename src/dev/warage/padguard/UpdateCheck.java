// SPDX-License-Identifier: GPL-3.0-only
// PadGuard v0.3.4 — 업데이트 확인 총 시간 예산(16초)·홉별 남은 예산의 순수 Java 규칙.
package dev.warage.padguard;

/**
 * v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 · PadFont v1.3.8 · NextStop v0.1.29 cross-patch):
 * {@code AppUpdater.checkLatest()} 한 번의 확인 전체를 하나의 시간 예산으로 묶는다. Android 의존이
 * 없어 JVM 테스트가 모든 경계를 고정한다.
 *
 * <ul>
 *   <li><b>총 시간 예산:</b> 첫 시도 {@link #FIRST_WAIT_MS}(5초) · 쉼 {@link #RETRY_PAUSE_MS}(1초) ·
 *       폴백 시도 {@link #RETRY_WAIT_MS}(10초)를 합친 {@link #TOTAL_MS}(16초)가 확인 한 번의
 *       하드 상한이다. v0.3.2까지는 홉마다 {@code TIMEOUT_MS}(8초)가 따로 들어 최대 5홉 API 요청과
 *       HTML 폴백이 각각 최대 40초 + 8초까지 늘어날 수 있었다. 이제 {@link #deadline(long)}이
 *       만든 단조 시계 마감을 {@code AppUpdater}의 리다이렉트 루프·본문 읽기·HTML 태그 스캔에
 *       넘겨 홉마다 남은 예산({@link #hopTimeout})만큼만 기다리고, 예산이 다하면 다음 연결을
 *       열지 않는다.</li>
 *   <li><b>0 타임아웃 금지:</b> {@link #hopTimeout}은 예산이 다했으면 0을 돌려주고, 호출자는 그
 *       값으로 연결을 열지 않는다. {@code HttpURLConnection.setConnectTimeout(0)}은 무한 대기라
 *       예산을 다 쓴 확인이 영원히 멈출 수 있다.</li>
 * </ul>
 */
public final class UpdateCheck {
  private UpdateCheck() {}

  /** 첫 번째 확인 시도(GitHub API)의 기다림(ms). */
  public static final int FIRST_WAIT_MS = 5000;
  /** 폴백 시도 전의 쉼(ms). */
  public static final int RETRY_PAUSE_MS = 1000;
  /** 폴백 시도(웹 /releases/latest 태그)의 기다림(ms). */
  public static final int RETRY_WAIT_MS = 10000;
  /** v0.3.3: 확인 한 번의 총 시간 상한(ms) — 5초 + 1초 쉼 + 10초 폴백. */
  public static final int TOTAL_MS = FIRST_WAIT_MS + RETRY_PAUSE_MS + RETRY_WAIT_MS;
  /** v0.3.3: 마감 없음(테스트·단발 호출에서 예전 홉 타임아웃을 그대로 쓸 때). */
  public static final long NO_DEADLINE = Long.MAX_VALUE;

  /** v0.3.3: {@code startNanos}에서 시작한 확인의 단조 시계 마감 — 덧셈이 넘치지 않게 클램프. */
  public static long deadline(long startNanos) {
    final long add = TOTAL_MS * 1_000_000L;
    return startNanos > Long.MAX_VALUE - add ? Long.MAX_VALUE : startNanos + add;
  }

  /**
   * v0.3.3: {@code deadlineNanos}까지 남은 밀리초(0 이하로 내려가지 않음).
   * v0.3.4 교차 패치(PayCal v0.5.6·NextStop v0.1.30): 단조 시계는 0 아래에서 시작할 수 있으므로
   * {@code deadline - now} 뺄셈이 넘쳐 음수가 될 수 있다 — {@code deadline > now}이면 예산이 남은 것으로 본다.
   */
  public static long remainingMs(long deadlineNanos, long nowNanos) {
    if (deadlineNanos == NO_DEADLINE) return TOTAL_MS;
    final long left = deadlineNanos - nowNanos;
    if (left <= 0L) {
      // deadline > now 인데 뺄셈이 음수로 넘쳤다면 예산이 남은 것으로 본다.
      if (deadlineNanos > nowNanos) return Long.MAX_VALUE / 4;
      return 0L;
    }
    return left / 1_000_000L;
  }

  /**
   * v0.3.3: 마감이 지났는지(마감 없음은 항상 false) — 읽기 루프 사이에서 확인한다.
   * v0.3.4 교차 패치: 나노초 단위로 정확히 판정하고(마감 1나노초 전은 아직 지나지 않음), 뺄셈
   * 넘침(deadline > now인데 left가 음수)은 예산이 남은 것으로 본다.
   */
  public static boolean expired(long deadlineNanos, long nowNanos) {
    if (deadlineNanos == NO_DEADLINE) return false;
    final long left = deadlineNanos - nowNanos;
    if (left > 0L) return false;
    if (left == 0L) return true;
    // left < 0: genuinely past, or subtraction overflow (deadline > now = budget still left).
    return !(deadlineNanos > nowNanos);
  }

  /** v0.3.3: 쉼(1초)을 지나고도 예산이 남아야 폴백 시도를 시작한다. */
  public static boolean canRetry(long remainingMs) {
    return remainingMs > RETRY_PAUSE_MS;
  }

  /**
   * v0.3.3: 한 홉의 타임아웃 — {@code wait}를 남은 예산으로 축소한다. 예산이 다했으면 0,
   * 남은 시간이 1ms 미만이어도 1ms(0 타임아웃으로 잘못 해석되지 않게)로 올림한다.
   * v0.3.4 교차 패치(PayCal v0.5.6·NextStop v0.1.30): {@code deadline - now} 뺄셈이 넘쳐 음수가 되면
   * ({@code deadline > now}) 예산이 충분한 것으로 본다.
   */
  public static int hopTimeout(int wait, long deadlineNanos, long nowNanos) {
    if (wait <= 0) return 0;
    if (deadlineNanos == NO_DEADLINE) return wait;
    final long leftNanos = deadlineNanos - nowNanos;
    long leftMs;
    if (leftNanos <= 0L) {
      // v0.3.4: deadline > now 인데 뺄셈이 넘쳤다면 예산이 충분하다.
      if (deadlineNanos > nowNanos) {
        leftMs = Long.MAX_VALUE / 1_000_000L;
      } else {
        return 0;
      }
    } else {
      // v0.3.3 audit: 올림 나눗셈을 몫과 나머지로 계산해 leftNanos + 999999 오버플로를 막는다
      // (마감이 Long.MAX_VALUE에 가까우면 예전 식은 음수로 넘쳐 1ms로 잘못 축소했다).
      leftMs = leftNanos / 1_000_000L + (leftNanos % 1_000_000L == 0L ? 0L : 1L);
    }
    if (leftMs <= 0L) return 1;
    final long capped = Math.min(wait, leftMs);
    return (int) Math.max(1L, Math.min(capped, Integer.MAX_VALUE));
  }
}
