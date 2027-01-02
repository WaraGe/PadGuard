// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — Quick Settings tile that toggles the Android child-process ("phantom process") limit.
package dev.warage.padguard;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * The Quick Settings tile ("자식 프로세스 제한"). It shows the live state every time the panel is
 * opened:
 *
 * <ul>
 *   <li>{@code 제한 해제됨} — active (green), the restriction is lifted.
 *   <li>{@code 제한 켜짐} — inactive, the 32-process restriction is on.
 *   <li>{@code 권한 필요} — PadGuard can neither write the setting nor use su; tapping opens the
 *       app's permission guide instead of pretending to toggle.
 * </ul>
 *
 * <p>Tap behaviour: with {@code WRITE_SECURE_SETTINGS} it writes the global setting directly and
 * updates immediately; otherwise it runs the su toggle on a worker thread (never the main
 * thread — su has an 8-second timeout); without either it opens PadGuard on the Guard tab.
 *
 * <p>v0.0.2 lifecycle fixes:
 *
 * <ul>
 *   <li>a rapid double-tap while the su toggle is still running used to start a second worker with
 *       the same stale direction (two concurrent {@code su} toggles). The process-wide
 *       {@link SingleFlight} gate lets only one su toggle run; extra taps just refresh the tile;
 *   <li>{@link #onTileAdded()} refreshes the tile right away when it is dropped into Quick
 *       Settings (the platform would otherwise show the default subtitle until the panel opens);
 *   <li>{@code rootCached} is only trusted in the boot that probed it (PhantomGuard), so after a
 *       full reboot — where the temporary root is gone — the tile honestly shows "권한 필요" and
 *       opens the guide instead of launching a doomed {@code su}.
 * </ul>
 *
 * <p>v0.0.4: when the panel opens and the cached reading is stale (older than
 * {@link #PROBE_MIN_INTERVAL_MS} or from a previous boot), a single read-only shell probe (su or
 * Shizuku, v1.0.1) refreshes it in the background and the tile redraws. A
 * {@code device_config put/delete} done with ADB while the screen was off no longer leaves the
 * tile on a stale cached verdict; the probe never writes anything and is single-flight and
 * rate-limited.
 *
 * <p>v1.0.1: the tile shows a verified lift ({@code 제한 해제됨}) only from a real ActivityManager
 * reading — with only {@code WRITE_SECURE_SETTINGS} (no su, no Shizuku) a lift changes the Global
 * switch but stays "확인 필요", and a tap opens the app guide honestly. Shizuku (adb shell
 * identity, no root) is accepted next to su for the toggle worker.
 *
 * <p>v1.0.2 (real-device report #17282 — the tile did not react to taps at all): Android / ColorOS
 * ignores every tap on a tile whose state is {@code Tile.STATE_UNAVAILABLE} (onClick is never
 * called). {@link #updateTile()} now only ever sets {@code Tile.STATE_ACTIVE} (verified lift with
 * a usable capability) or {@code Tile.STATE_INACTIVE} (everything else — the subtitle still says
 * 제한 켜짐 / 확인 필요 / 권한 필요 honestly). The tap runs
 * {@link PhantomProcess#tileTapAction(boolean, boolean, boolean)}: a usable shell (su or Shizuku)
 * runs the verified background toggle; WRITE_SECURE_SETTINGS alone writes "restriction on"
 * directly and opens the guide for a lift that needs a shell; no capability opens the guide at
 * once. {@link #openApp()} also falls back to a plain activity start if the collapse overload
 * throws on the device.
 *
 * <p>v0.1.2 audit: after a slow su toggle finishes, the label/subtitle are refreshed even when the
 * panel was closed and reopened while su ran ({@link #redrawAfterChange}: the old instance is no
 * longer listening, so the system is asked to redraw the current one — the same rule the probe
 * path already followed).
 *
 * <p>v1.0.3 (real-device feedback #17366 — "제어센터에서 눌리면 앱이 실행이 되는데? 그냥 온오프 됐을때
 * 개발자옵션의 저 값인 스위치가 왔다갔다 해야지"): with only {@code WRITE_SECURE_SETTINGS} (no su, no
 * Shizuku) a tap now flips the Global switch {@code settings_enable_monitor_phantom_procs} 0 ↔ 1 in
 * place — both directions use {@link PhantomProcess#TILE_TAP_DIRECT} and the app opens only when the
 * direct write fails. The tile state and subtitle follow the live Global switch when only the
 * permission is held ({@link PhantomProcess#tileState(int, boolean, boolean, int)} ·
 * {@link PhantomProcess#tileSubtitleKey(int, boolean, boolean, int)}): monitor 0 → ACTIVE
 * "감시 끔 · Global", 1 → INACTIVE "제한 켜짐", unset → INACTIVE "확인 필요", and the next-tap
 * direction walks 0 → 1 → 0 → 1 ({@link PhantomProcess#targetLiftedForNextTap(int, boolean, int)}).
 * With a privileged shell the honest 3-source verdict (effective ActivityManager value included)
 * stays exactly as before.
 */
public final class PhantomTileService extends TileService {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  /** One in-flight su toggle per process: a second tap while su runs is ignored. */
  private static final SingleFlight<Object> TOGGLE = new SingleFlight<>();
  private static final Object SENTINEL = new Object();
  /** v0.0.4: one in-flight read-only su probe that refreshes the cached DeviceConfig value. */
  private static final SingleFlight<Object> PROBE = new SingleFlight<>();
  private static final Object PROBE_SENTINEL = new Object();
  /** The cached DeviceConfig value is re-probed through su when the panel opens and it is older. */
  static final long PROBE_MIN_INTERVAL_MS = 10_000L;
  private volatile boolean listening;

  @Override
  public void onTileAdded() {
    super.onTileAdded();
    updateTile();
    PhantomGuard.refreshTile(this);
  }

  @Override
  public void onStartListening() {
    super.onStartListening();
    listening = true;
    updateTile();
    refreshFromSuIfStale();
  }

  @Override
  public void onStopListening() {
    super.onStopListening();
    listening = false;
  }

  /**
   * v0.0.4: re-reads the DeviceConfig value through su on a background thread when the cached one
   * is stale, so a change made externally with ADB while the screen was off (for example
   * {@code device_config put/delete activity_manager max_phantom_processes}) shows up in the tile.
   * The cached state stays visible until the probe returns, then the tile refreshes once. Never
   * runs on the main thread, never writes anything, single-flight and rate-limited.
   */
  private void refreshFromSuIfStale() {
    if (!PhantomGuard.shellUsable(this)) return;
    if (PhantomGuard.maxCacheFresh(this, PROBE_MIN_INTERVAL_MS)) return;
    if (!PROBE.begin(PROBE_SENTINEL)) return;
    final Context app = getApplicationContext();
    try {
      new Thread(
              () -> {
                try {
                  PhantomGuard.readState(app, true);
                } catch (Throwable ignored) {
                }
                MAIN.post(
                    () -> {
                      PROBE.take();
                      if (listening) updateTile();
                      // v0.0.8 audit: the panel may have been reopened on a new service instance
                      // while this probe ran (this instance is no longer listening). Ask the
                      // system to redraw the listening tile so that instance picks up the fresh
                      // cache instead of keeping the stale state until the panel is reopened.
                      else PhantomGuard.refreshTile(app);
                    });
              },
              "padguard-tile-probe")
          .start();
    } catch (Throwable t) {
      PROBE.reset();
    }
  }

  @Override
  public void onClick() {
    super.onClick();
    final PhantomProcess.State st = PhantomGuard.readQuickState(this);
    final boolean shellUsable = PhantomGuard.shellUsable(this);
    // v1.0.3: with WRITE_SECURE_SETTINGS only, the live Global switch decides the direction
    // (0 → write 1, 1/unset → write 0) so repeated taps walk 0 → 1 → 0 → 1; with a shell the
    // honest verdict decides exactly as before.
    final boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict, shellUsable, st.monitor);
    // The tile is always tappable (never STATE_UNAVAILABLE), so every tap does something honest:
    //   • a privileged shell (su or Shizuku — also when the write permission exists too) → the
    //     worker toggle changes and verifies the switch, DeviceConfig and the real value;
    //   • WRITE_SECURE_SETTINGS only → the Global switch is flipped in place in BOTH directions
    //     (0 ↔ 1, verified by reading it back); the app opens only when that write fails;
    //   • no capability → open the app's permission guide at once (nothing was changed).
    final int action =
        PhantomProcess.tileTapAction(
            lift, PhantomGuard.hasWritePermission(this), shellUsable);
    if (action == PhantomProcess.TILE_TAP_TOGGLE) {
      // su / Shizuku may take seconds: run on a worker thread and post the tile refresh. A rapid
      // double tap must not start a second toggle with the same stale direction: the gate admits one.
      if (!TOGGLE.begin(SENTINEL)) {
        updateTile();
        return;
      }
      // v0.0.7 audit: the su worker only needs the application context, so a toggle that outlives
      // the tile service (it can take seconds) no longer keeps the service instance alive.
      final Context app = getApplicationContext();
      try {
        new Thread(
                () -> {
                  final PhantomGuard.ToggleResult r;
                  try {
                    r = PhantomGuard.toggle(app, lift);
                  } catch (Throwable t) {
                    MAIN.post(
                        () -> {
                          TOGGLE.take();
                          redrawAfterChange(app);
                          openApp();
                        });
                    return;
                  }
                  // v0.1.14: record the su tile toggle as a user action too (before → after).
                  if (r.ok) {
                    PhantomGuard.recordManual(
                        app, GuardHistory.KIND_TILE, st, PhantomGuard.readQuickState(app));
                  }
                  MAIN.post(
                      () -> {
                        TOGGLE.take();
                        redrawAfterChange(app);
                        if (!r.ok) openApp();
                      });
                },
                "padguard-tile-toggle")
            .start();
      } catch (Throwable t) {
        TOGGLE.reset();
        openApp();
      }
      return;
    }
    if (action == PhantomProcess.TILE_TAP_DIRECT) {
      PhantomGuard.ToggleResult r = PhantomGuard.toggleDirect(this, lift);
      if (r.ok) {
        // v0.1.14: a tile tap is a user action — record it in the local history and move the
        // known state so the screen does not report PadGuard's own tap as an external change.
        PhantomGuard.recordManual(
            this, GuardHistory.KIND_TILE, st, PhantomGuard.readQuickState(this));
      }
      updateTile();
      if (!listening) PhantomGuard.refreshTile(getApplicationContext());
      if (!r.ok) openApp();
      return;
    }
    // No capability (no write permission and no usable shell): open the app's guide right away.
    openApp();
  }

  /**
   * v0.1.2 audit: redraws the tile after a state change. A listening instance updates its label,
   * subtitle and state in place; an instance that is no longer listening (the panel was closed
   * and reopened while a slow su toggle ran, so a new service instance owns the visible tile) asks
   * the system for a listening callback instead, so the visible tile never keeps the old
   * label/subtitle until the panel is reopened again.
   */
  private void redrawAfterChange(Context app) {
    if (listening) {
      updateTile();
    } else {
      PhantomGuard.refreshTile(app);
    }
  }

  private void updateTile() {
    try {
      // v0.0.7 audit: a posted refresh can arrive after the service was unbound — keep
      // getQsTile() inside the guard so a stale callback is a quiet no-op instead of a crash.
      Tile tile = getQsTile();
      if (tile == null) return;
      PhantomProcess.State st = PhantomGuard.readQuickState(this);
      boolean capable = PhantomGuard.capable(this);
      boolean shellUsable = PhantomGuard.shellUsable(this);
      tile.setLabel(Lang.t("tile_label"));
      if (Build.VERSION.SDK_INT >= 29) {
        tile.setSubtitle(Lang.t(PhantomProcess.tileSubtitleKey(st.verdict, capable, shellUsable, st.monitor)));
      }
      int mapped = PhantomProcess.tileState(st.verdict, capable, shellUsable, st.monitor);
      // v1.0.2: NEVER Tile.STATE_UNAVAILABLE — Android / ColorOS ignores taps on an unavailable
      // tile (onClick is not even called). Only a verified lift with a shell, or the Global switch
      // at 0 with WRITE_SECURE_SETTINGS only (v1.0.3), is ACTIVE; everything else is INACTIVE
      // (still tappable, honest subtitle).
      int state =
          mapped == PhantomProcess.TILE_ACTIVE ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
      tile.setState(state);
      try {
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_tile_guard));
      } catch (Throwable ignored) {
      }
      tile.updateTile();
    } catch (Throwable ignored) {
    }
  }

  private void openApp() {
    Intent i = new Intent(this, MainActivity.class);
    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    i.putExtra(MainActivity.EXTRA_TAB, Tabs.GUARD);
    i.putExtra(MainActivity.EXTRA_SHOW_PERMISSION_DIALOG, true);
    try {
      if (Build.VERSION.SDK_INT >= 34) {
        android.app.PendingIntent pi =
            android.app.PendingIntent.getActivity(
                this,
                0,
                i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
                    | android.app.PendingIntent.FLAG_IMMUTABLE);
        startActivityAndCollapse(pi);
      } else {
        //noinspection deprecation
        startActivityAndCollapse(i);
      }
      return;
    } catch (Throwable ignored) {
      // v1.0.2: some ColorOS builds can refuse the collapse overload — fall through below.
    }
    // Fallback: a tile tap is a user interaction, so a plain activity start still opens PadGuard
    // even when the collapse call threw (the Quick Settings panel closes with the new activity).
    try {
      startActivity(i);
    } catch (Throwable ignored) {
    }
  }
}
