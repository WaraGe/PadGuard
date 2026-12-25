// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — Quick Settings tile that toggles the Android child-process ("phantom process") limit.
package dev.warage.padguard;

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
 */
public final class PhantomTileService extends TileService {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());
  /** One in-flight su toggle per process: a second tap while su runs is ignored. */
  private static final SingleFlight<Object> TOGGLE = new SingleFlight<>();
  private static final Object SENTINEL = new Object();

  @Override
  public void onTileAdded() {
    super.onTileAdded();
    updateTile();
    PhantomGuard.refreshTile(this);
  }

  @Override
  public void onStartListening() {
    super.onStartListening();
    updateTile();
  }

  @Override
  public void onClick() {
    super.onClick();
    final PhantomProcess.State st = PhantomGuard.readQuickState(this);
    final boolean lift = PhantomProcess.targetLiftedForNextTap(st.verdict);

    if (PhantomGuard.hasWritePermission(this)) {
      // Direct Settings.Global write (a quick binder call); never falls back to su on the main
      // thread. A failed write opens the app guide instead.
      PhantomGuard.ToggleResult r = PhantomGuard.toggleDirect(this, lift);
      updateTile();
      if (!r.ok) openApp();
      return;
    }
    if (PhantomGuard.rootCached(this)) {
      // su may take seconds: run on a worker thread and post the tile refresh. A rapid double
      // tap must not start a second su toggle with the same stale direction: the gate admits one.
      if (!TOGGLE.begin(SENTINEL)) {
        updateTile();
        return;
      }
      try {
        new Thread(
                () -> {
                  final PhantomGuard.ToggleResult r;
                  try {
                    r = PhantomGuard.toggle(this, lift);
                  } catch (Throwable t) {
                    MAIN.post(
                        () -> {
                          TOGGLE.take();
                          updateTile();
                          openApp();
                        });
                    return;
                  }
                  MAIN.post(
                      () -> {
                        TOGGLE.take();
                        updateTile();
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
    // Neither permission nor a known root: open the app's guide (honest — nothing was changed).
    openApp();
  }

  private void updateTile() {
    Tile tile = getQsTile();
    if (tile == null) return;
    PhantomProcess.State st = PhantomGuard.readQuickState(this);
    boolean capable = PhantomGuard.capable(this);
    try {
      tile.setLabel(Lang.t("tile_label"));
      if (Build.VERSION.SDK_INT >= 29) {
        tile.setSubtitle(Lang.t(PhantomProcess.tileSubtitleKey(st.verdict, capable)));
      }
      int mapped = PhantomProcess.tileState(st.verdict, capable);
      int state =
          mapped == PhantomProcess.TILE_ACTIVE
              ? Tile.STATE_ACTIVE
              : mapped == PhantomProcess.TILE_INACTIVE
                  ? Tile.STATE_INACTIVE
                  : Tile.STATE_UNAVAILABLE;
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
    } catch (Throwable ignored) {
    }
  }
}
