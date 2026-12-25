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
 */
public final class PhantomTileService extends TileService {
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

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
      // su may take seconds: run on a worker thread and post the tile refresh.
      new Thread(
              () -> {
                final PhantomGuard.ToggleResult r = PhantomGuard.toggle(this, lift);
                MAIN.post(
                    () -> {
                      updateTile();
                      if (!r.ok) openApp();
                    });
              },
              "padguard-tile-toggle")
          .start();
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
