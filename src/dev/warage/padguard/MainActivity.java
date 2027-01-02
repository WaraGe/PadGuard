// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — UI built on the Ember-inspired design system (Views.java) with a Liquid Glass bottom
// capsule navigation bar and three clearly separated tabs:
//   보호 · 타일  — child-process ("phantom process") limit state + one-tap toggle + ADB/root
//                 commands + Quick Settings tile guide
//   알림 점검   — ColorOS notification guard: tracked apps with live battery/notification checks,
//                 one-tap settings jumps, app search and ColorOS tips
//   설정 · 가이드 — theme, Liquid Glass transparency (dock / card), language, five app icons,
//                 in-app updates and the guide
package dev.warage.padguard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

public final class MainActivity extends Activity {
  /** Tab to open when the activity is started from the Quick Settings tile. */
  public static final String EXTRA_TAB = "padguard_tab";
  /** Show the permission guide dialog once after opening from a tile without permission. */
  public static final String EXTRA_SHOW_PERMISSION_DIALOG = "padguard_show_permission";

  /**
   * v0.0.9: Storage Access Framework request codes for the backup file export / import. The
   * system document picker grants access to the one picked file, so no storage permission is
   * needed (the manifest keeps exactly three permissions).
   */
  private static final int REQ_BACKUP_EXPORT = 4101;
  private static final int REQ_BACKUP_IMPORT = 4102;
  /** v0.2.6: SAF save of the selected-app list (package + name only). */
  private static final int REQ_SELECTION_EXPORT = 4103;
  /** v0.2.8: SAF save of the protection-score history export (standalone JSON). */
  private static final int REQ_HISTORY_EXPORT = 4104;
  /** v0.2.9: SAF open of a score-history JSON for re-import (validated, merged, de-duplicated). */
  private static final int REQ_HISTORY_IMPORT = 4105;

  // Update SharedPreferences (file "ui", alongside Lang / Theme / Icon / Glass keys).
  private static final String P_UPDATE_AUTO = "update_auto";
  private static final String P_UPDATE_POPUP = "update_popup";
  private static final String P_UPDATE_LAST_MS = "update_last_ms";
  /** v0.2.9: outcome of the most recent update check (also for silent / exception failures). */
  private static final String P_UPDATE_LAST_OK = "update_last_ok";
  private static final String P_UPDATE_LAST_ERROR = "update_last_error";
  /** v0.3.1: last three update-check results (UpdateHistory JSON) — success/failure, time, reason. */
  private static final String P_UPDATE_HISTORY = "update_check_history";
  /**
   * v0.3.7: last three update-download outcomes (DownloadHistory JSON) — result, time, file,
   * masked reason. Its own [기록 비우기] clears only this key.
   */
  private static final String P_DOWNLOAD_HISTORY = "update_download_history";
  /**
   * v0.3.6: check-history collapse state ("ui" prefs). Opens with the "open." prefix and is
   * whitelisted in {@link AccordionPrefs} as {@code update_history}, so orphan cleanup keeps it.
   */
  private static final String KEY_UPDATE_HISTORY_OPEN = "open.update_history";
  /**
   * v0.3.9: record-area compression state ("ui" prefs). Opens with the "open." prefix and is
   * whitelisted in {@link AccordionPrefs} as {@code update_records}, so orphan cleanup keeps it.
   */
  private static final String KEY_UPDATE_RECORDS_OPEN = "open.update_records";
  /**
   * v0.3.14 (PadCTS v1.3.22 · PadFont v1.3.20 · PayCal v0.6.7 parity): download-history fold
   * state ("ui" prefs) — whitelisted in {@link AccordionPrefs} as {@code update_dl_history}.
   */
  private static final String KEY_DOWNLOAD_HISTORY_OPEN = "open.update_dl_history";
  private static final String P_UPDATE_MSG = "update_msg";
  private static final String P_UPDATE_TAG = "update_tag";
  private static final String P_UPDATE_NEWER = "update_newer";
  private static final String P_UPDATE_PROMPTED = "update_prompted";
  private static final String P_UPDATE_PENDING = "update_pending_apk";
  /** v0.3.10: SHA-256 of the verified pending APK (stored once when a download verifies). */
  private static final String P_UPDATE_PENDING_SHA = "update_pending_sha";
  /** v0.3.10: the NOFOLLOW file key (name:size:lastModified) the stored SHA-256 belongs to. */
  private static final String P_UPDATE_PENDING_SHA_KEY = "update_pending_sha_key";
  private static final String P_UPDATE_ACTIVE = "update_active";
  /** v0.1.11: last check/download failed — shows the one-tap retry button. */
  private static final String P_UPDATE_FAILED = "update_failed";
  /**
   * v0.1.5: last successful JSON backup (clipboard copy or file export) — when and how many
   * tracked apps were written. Stored in "ui" prefs so the backup section's one-line caption
   * survives a rotation and an app restart. v0.1.7 adds the package-list fingerprint
   * ({@code backup_last_sig}, SHA-256) so a same-count swap is detected too.
   */
  private static final String P_BACKUP_LAST_MS = "backup_last_ms";
  private static final String P_BACKUP_LAST_COUNT = "backup_last_count";
  private static final String P_BACKUP_LAST_SIG = "backup_last_sig";
  private static final long UPDATE_INTERVAL_MS = 24L * 60L * 60L * 1000L;
  /** v0.1.3: how long a copy button shows "✓ 복사됨" after a successful copy. */
  private static final long COPY_FEEDBACK_MS = 1800L;

  /** ColorOS Athena fast-freeze commands (only copied to the clipboard, never run by PadGuard). */
  static final String ATHENA_DISABLE_CMD = "adb shell pm disable-user --user 0 com.oplus.athena";
  static final String ATHENA_ENABLE_CMD = "adb shell pm enable com.oplus.athena";

  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());

  // Process-wide update flights so a recreated screen adopts an in-flight check/download.
  private static final SingleFlight<UpdateDelivery> UPDATE_DOWNLOAD = new SingleFlight<>();
  private static final ExecutorService UPDATE_DOWNLOAD_WORKER = Executors.newSingleThreadExecutor();
  private static final Handler UPDATE_MAIN = new Handler(Looper.getMainLooper());
  /** v0.3.5: the worker thread running the in-flight update download; [다운로드 취소] interrupts it. */
  private static volatile Thread UPDATE_DOWNLOAD_THREAD;
  /** v0.3.5: set by cancelUpdateDownload() before the worker starts so an early cancel is never lost. */
  private static volatile boolean updateDownloadCancelRequested;
  /**
   * v0.3.6 audit: true from [다운로드 취소] until the worker finishes. The progress line shows
   * the "다운로드를 취소하는 중…" sentence instead of the last percentage, even after a re-render.
   */
  private static volatile boolean updateDownloadCanceling;
  /**
   * v0.3.6: immutable download-progress snapshot (the worker replaces it, the UI reads it). One
   * volatile reference means the screen never sees a mixed state like retry=1 with the previous
   * try's byte count — retry, bytes and total always change together.
   */
  private static final class DownloadProgress {
    final long done;
    final long total;
    final int retry;
    final int retryMax;

    DownloadProgress(long done, long total, int retry, int retryMax) {
      this.done = done;
      this.total = total;
      this.retry = retry;
      this.retryMax = retryMax;
    }
  }

  private static volatile DownloadProgress updateProgressSnapshot =
      new DownloadProgress(0L, -1L, 0, 0);
  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): monotonic start of the current download
   * attempt (System.nanoTime) for the average-speed remaining-time estimate. Reset when a
   * download starts, at the first 0-byte progress and when a retry attempt begins, so a retry
   * pause is never counted as transfer time.
   */
  private static volatile long updateDownloadStartNanos = 0L;
  /**
   * v0.3.11: recent-window (last 4 s) samples for the download remaining-time estimate — the
   * worker adds each progress event and the main thread reads the estimate. Reset when a
   * download starts and when a retry attempt begins.
   */
  private static final UpdateProgress.EtaWindow UPDATE_ETA_WINDOW = new UpdateProgress.EtaWindow();
  /**
   * v0.3.11 (PayCal v0.6.4 · PadCTS v1.3.19 parity): one-entry cache of the pending APK's
   * signer fingerprint + match state (key = absolute path · NOFOLLOW size · NOFOLLOW mtime), so a
   * re-render does not query PackageManager for the archive again. Cleared whenever the pending
   * file changes (new download, [파일 지우기], cleared slot).
   */
  private static final AppUpdater.SignerCache PENDING_SIGNER_CACHE =
      new AppUpdater.SignerCache();
  /**
   * v0.3.13 (PayCal v0.6.6 · PadFont v1.3.19 · PadCTS v1.3.21 parity): one-entry cache of the
   * pending APK's manifest metadata, filled from the same single archive read as the signer cache
   * (readPendingArchive) so a card re-render never calls getPackageArchiveInfo again for the same
   * file. Cleared with the signer cache whenever the pending file changes.
   */
  private static final AppUpdater.PendingMetaCache PENDING_META_CACHE =
      new AppUpdater.PendingMetaCache();
  /**
   * v0.3.13 (PadFont v1.3.19 parity): cache of the pending APK's install-compatibility fields
   * (package name · signer fingerprints · version code) shared with the card summary's archive
   * read, so the pre-install check never reads the archive a second time.
   */
  private static final AppUpdater.InstallArchiveCache PENDING_INSTALL_CACHE =
      new AppUpdater.InstallArchiveCache();
  /**
   * v0.3.7 audit: the download history pref is a read-modify-write (worker appends an outcome,
   * the main thread clears it) — both sides hold this lock so a clear can never be undone by a
   * concurrent append or lose a record.
   */
  private static final Object DOWNLOAD_HISTORY_LOCK = new Object();
  /**
   * v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): the history text removed by [기록 비우기]
   * is kept in memory once so the [되돌리기] confirmation can restore it — one use only, never
   * written to prefs while stored. Static like PayCal's UpdateCenter stash so a rotation does not
   * lose the one-time undo; always read and written inside the matching history lock.
   */
  private static volatile String lastClearedCheckRaw = "";
  private static volatile int lastClearedCheckCount = 0;
  private static volatile String lastClearedDownloadRaw = "";
  private static volatile int lastClearedDownloadCount = 0;
  /**
   * v0.3.14: which [되돌리기] confirmation is on screen ("check" · "download" · ""). Saved in the
   * instance state so a recreated screen (theme/language recreate(), system recreation) shows the
   * confirmation again while the static stash is still valid.
   */
  private String undoDialogKind = "";
  /**
   * v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): tag of the rebuilt filter chip that should
   * receive TalkBack focus after the next render() — "check-chip:<filter>" or "dl-chip:<filter>".
   */
  private String pendingChipFocusTag = "";
  /**
   * v0.3.12 audit (PayCal v0.6.5 parity): the check history pref is also a read-modify-write —
   * the check worker appends its outcome on its own thread while the main thread can clear the
   * history ([기록 비우기] on the card or the [기록 요약] shortcut). Both sides hold this lock so a
   * clear can never be undone by a concurrent append that read the older list before it.
   */
  private static final Object CHECK_HISTORY_LOCK = new Object();
  /**
   * v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1 cross-patch): serialises
   * [다운로드 취소] against the start of a new download and the worker's completion, so a cancel
   * that loses the race to a finished download never leaves updateDownloadCanceling stuck true,
   * and a cancel landing right after a new download began can never be wiped by its flag reset.
   */
  private static final Object UPDATE_CANCEL_LOCK = new Object();
  private static final SingleFlight<CheckDelivery> UPDATE_CHECK = new SingleFlight<>();
  private static final ExecutorService UPDATE_CHECK_WORKER = Executors.newSingleThreadExecutor();
  private static final Handler UPDATE_CHECK_MAIN = new Handler(Looper.getMainLooper());
  private static volatile boolean checkManual;
  private static volatile boolean checkInstallAfter;

  private interface CheckDelivery {
    void onChecked(AppUpdater.Result res, String current);
  }

  private interface UpdateDelivery {
    void onProgress(long done, long total);

    void onVerifying();

    void onDownloaded(boolean ok, File apk, String message, boolean toast);

    /**
     * v0.3.5: the completion callback with the user-cancel flag — a cancelled download is not a
     * failure. The default keeps the plain 4-argument delivery.
     */
    default void onDownloaded(
        boolean ok, File apk, String message, boolean toast, boolean canceled) {
      onDownloaded(ok, apk, message, toast);
    }

    /**
     * v0.3.5: called on the main thread before a retry pause — retry 1..totalRetries
     * ("다시 시도 1/2"). Screens that show no retry progress keep the empty default.
     */
    default void onDownloadRetry(int retry, int totalRetries) {}
  }

  /** v0.0.7: one tracked app's live checks, read once per render and reused by rows/search. */
  private static final class TrackedRow {
    final String label;
    final boolean installed;
    final boolean exempt;
    final int notifState;
    final Drawable icon;
    /** v0.2.4: composite protection score (battery · app-op · bucket · alert); null if not installed. */
    final ProtectionScore.Score protect;

    TrackedRow(
        String label,
        boolean installed,
        boolean exempt,
        int notifState,
        Drawable icon,
        ProtectionScore.Score protect) {
      this.label = label;
      this.installed = installed;
      this.exempt = exempt;
      this.notifState = notifState;
      this.icon = icon;
      this.protect = protect;
    }
  }

  private FrameLayout frame;
  private ScrollView scroll;
  private int pendingScrollY;

  // ---- Guard tab state ----
  private PhantomProcess.State guardState;
  private boolean guardLoading;
  private boolean guardQuietRunning;
  private boolean guardBusy;
  private boolean syncBusy;
  private String guardNotice;
  private String guardProblem;
  private String guardError;
  /**
   * v0.1.5: {@link PhantomProcess#stateEpoch()} captured when the shown guardState was read.
   * A different current epoch means PadGuard (typically the Quick Settings tile) changed the
   * state after this read — the screen compares it on focus gain, tab select and resume and
   * re-reads quietly instead of showing a stale verdict. -1 = never read in this instance.
   *
   * <p>v0.1.7: a toggle/sync worker no longer keeps its post-write epoch in a field shared by both
   * workers — it is passed to {@code finishToggle}/{@code finishSyncToggle} with the result, and
   * toggle, sync change and refresh are mutually exclusive, so two in-flight workers can never
   * overwrite each other's epoch, loading flag or verdict.
   */
  private long guardStateEpoch = -1L;

  /**
   * v0.1.14: last state the user confirmed or set ("last known mode") and when (lastChangedAt),
   * mirrored from the "ui" prefs ({@code guard_last_known} / {@code guard_last_changed_at}).
   * The Guard status card shows it as a caption and every fresh read is compared against it
   * ({@link PhantomGuard#onStateRead}) to catch a reboot / Play services sync flip.
   */
  private GuardHistory.Known lastKnown;
  private long lastChangedAt;
  /** v0.1.14: pending "state changed" banner ({@code guard_drift}), or null. */
  private GuardHistory.Drift drift;
  /** v0.1.14: PC terminal format for the ADB copy commands (CMD / PowerShell / Shell). */
  private int adbShellKind = PhantomProcess.SHELL_CMD;
  /** v0.1.14: most history entries the Guard history card lists (the log itself keeps 16). */
  private static final int HISTORY_VISIBLE = 6;
  /** v0.1.15: last app version whose What's New notice was shown/dismissed ("ui" prefs). */
  private static final String P_LAST_SEEN_VERSION = "last_seen_version";
  /** v0.1.15: true while the one-line "vX.Y.Z 새 기능 보기" badge should show on the Guard tab. */
  private boolean whatsNewVisible;
  /** v0.1.15: What's New dialog highlight keys, one bullet per line. */
  private static final String[] WHATS_NEW_KEYS = {
    "whatsnew_v104_1", "whatsnew_v104_2", "whatsnew_v104_3", "whatsnew_v104_4", "whatsnew_v104_5"
  };

  /** v1.0.1: WRITE_SECURE_SETTINGS state last seen on resume (a flip re-renders the guide card). */
  private boolean lastPermissionGranted;
  /** v1.0.1: Shizuku binder / permission listeners are registered once per activity instance. */
  private boolean shizukuWatched;
  private final rikka.shizuku.Shizuku.OnRequestPermissionResultListener shizukuPermListener =
      (requestCode, grantResult) -> postUi(this::onShizukuPermissionResult);
  private final rikka.shizuku.Shizuku.OnBinderReceivedListener shizukuBinderListener =
      () -> postUi(this::onShizukuBinderChanged);
  private final rikka.shizuku.Shizuku.OnBinderDeadListener shizukuDeadListener =
      () -> postUi(this::onShizukuBinderChanged);

  /** v0.0.2: defers an Auto-theme recreate while a toggle / sync change / download runs. */
  private final DeferredRecreate themeRecreate = new DeferredRecreate();

  // ---- Notify tab state ----
  private List<String> tracked = new ArrayList<>();
  private String notifyQuery = "";
  /** v0.0.3: "전부 재점검" in flight — the header button and a spinner row show it. */
  private boolean notifyLoading;
  /** v0.0.4: tracked-list quick filter — false = 전체, true = 점검 필요만. */
  private boolean notifyOnlyAttention;
  /** v0.2.6: tracked-list score filter — true = 75점 미만만. */
  private boolean notifyOnlyLowScore;
  /** v0.0.6: battery-whitelist block shows the restore (-) commands instead of the add (+) ones. */
  private boolean whitelistRestore;
  /** v0.0.7: tracked-list quick search text (matches app name or package name). */
  private String notifyListQuery = "";
  /** v0.0.8: tracked-list sort toggle — false = 점검 필요 우선, true = 이름순. */
  private boolean notifySortByName;
  /** v0.2.6: tracked-list score sort — true = 점수 낮은 순 (takes over from the two chips above). */
  private boolean notifySortLowScore;
  /** v0.3.0: tracked-row sparkline / trend period filter — 0 전체 · 7 · 30 (display only). */
  private int notifyTrendDays = ScoreHistory.TREND_ALL;
  /** v0.3.0: one "now" for every row's period filter in this render (never re-read per row). */
  private long notifyTrendNowMs;
  /** v0.2.6: SAF save payload of the selected-app list captured when the picker opens. */
  private String pendingSelectionJson = "";
  private int pendingSelectionCount = 0;
  /**
   * v0.0.9: when the tracked apps' live battery/notification states were last read for the card
   * ("방금 점검 · 06:30"). Every render of the NOTIFY tab re-reads them, so the caption is the
   * time of the checks on screen, never a stale promise.
   */
  private long lastNotifyCheckMs;
  /**
   * v0.1.2: when the Guard state on screen was last read successfully ("최근 점검 · 12:34"). Set
   * only when a state read actually returned a verdict (initial read, re-check, toggle, sync), so
   * the caption never claims a check that failed; kept across rotation via the saved state.
   */
  private long lastGuardCheckMs;
  /**
   * v0.1.18: when the user last pressed [다시 확인] on the Guard tab ("ui" prefs,
   * {@code doctor_last_check_ms}), shown on the Service Doctor card ("마지막 점검 · 12-27 17:05")
   * with a light "다시 확인 권장" caption when it has never been recorded or is 24 h old. Clamped
   * to {@code BackupStamp.MAX_AT_MS} on load and save so a corrupt pref can never render an
   * absurd date. Kept across rotation via the saved state.
   */
  private long doctorLastCheckMs;
  private static final String P_DOCTOR_LAST_MS = "doctor_last_check_ms";
  /**
   * v0.2.0: Service Doctor checklist filter — false = 전체 (all seven rows), true = 조치 필요
   * (only rows that are not confirmed). Kept across rotation via the saved state.
   */
  private boolean doctorOnlyAttention;
  /**
   * v0.2.1 (issue #1): the local before/after alert-arrival record ({@link AlertCompare} codec),
   * stored in "ui" prefs. Only the user's [저장] in the record dialog changes it — copying a
   * command never does.
   */
  private String alertCompareRaw = "";
  /** v0.2.7: pasted protection-score readings by package (only pkg + bucket/app-op + time). */
  private final Map<String, ScoreReading.Reading> scoreReadings = new LinkedHashMap<>();
  /** v0.2.7: encoded per-app protection score history (ScoreHistory codec). */
  private String scoreHistoryRaw = "";
  /** v0.2.10: one decoded history map per render (rows look up by package, never re-decode). */
  private Map<String, List<ScoreHistory.Entry>> scoreHistoryIndex = new LinkedHashMap<>();
  /** v0.2.8: one render right after a history clear does not immediately re-record a baseline. */
  private boolean scoreHistorySkipNextRecord;
  /** v0.2.9: tracked packages missing at the previous render (reserved tracking snapshot). */
  private String reservedMissing = "";
  /** v0.2.9: just-installed reserved packages shown on the Notify card until dismissed. */
  private String reservedInstalledNotice = "";
  /** v0.2.7: in-progress numeric field drafts by slot id (NumberField codec), never applied by themselves. */
  private final Map<String, String> numDrafts = new LinkedHashMap<>();
  /** v0.2.7: numeric controls of the current render / open alert dialog, by draft slot id. */
  private final Map<String, Views.NumberControl> numBindings = new LinkedHashMap<>();
  private String numDraftsSavedRaw = "";
  /** v0.2.7: newest update details shown on the update card. */
  private String updateNotesSummary = "";
  /** v0.2.8: cleaned full release notes of the newer release (collapsed/expanded on the card). */
  private String updateNotesFull = "";
  /** v0.2.8: validated html_url of the newer release ("" -> the fixed latest-releases page). */
  private String lastUpdateHtmlUrl = "";
  private long updateApkSize = 0L;
  /** v0.2.8: SAF save payload of the score-history export captured when the picker opens. */
  private String pendingHistoryJson = "";
  private int pendingHistoryApps = 0;
  private int pendingHistoryEntries = 0;
  private static final String P_ALERT_COMPARE = "alert_compare_v1";
  /** v0.2.4: saved original deepsleep_switch_state value ({@link ColorOsState} codec) in "ui" prefs. */
  private String colorOsStateRaw = "";
  private static final String P_COLOROS_STATE = "coloros_state_v1";
  /** v0.2.4: alert heartbeat record ({@link AlertCompare.Heartbeat} codec) in "ui" prefs. */
  private String alertHeartbeatRaw = "";
  private static final String P_ALERT_HEARTBEAT = "alert_heartbeat_v1";
  /**
   * v0.2.1 (issue #1 follow-up): Doze test end-confirmation state ({@link DozeTest} codec) in
   * "ui" prefs. Survives an app restart so an interrupted test still reads 종료 확인 필요.
   */
  private String dozeTestRaw = "";
  private static final String P_DOZE_TEST = "doze_test_v1";
  /** v0.2.7: pasted score readings (pkg + two numeric readings + time only), score history, numeric drafts. */
  private static final String P_SCORE_READINGS = "score_readings_v1";
  private static final String P_SCORE_HISTORY = "score_history_v1";
  private static final String P_NUM_DRAFTS = "num_drafts_v1";
  /**
   * v0.2.9: reserved-tracking install detection (render compare, no receiver) — the tracked apps
   * that were not installed at the previous render (newline list) and the just-installed reserved
   * apps still shown on the Notify card until dismissed (newline list).
   */
  private static final String P_RESERVED_MISSING = "reserved_missing_v1";
  private static final String P_RESERVED_NOTICE = "reserved_installed_notice_v1";
  /** v0.2.7: displayed update-card details of the latest known release (cleaned one-line summary, APK bytes). */
  private static final String P_UPDATE_NOTES = "update_notes_summary";
  private static final String P_UPDATE_SIZE = "update_apk_size";
  /** v0.2.8: expanded release notes (cleaned, up to NOTES_FULL_MAX_CHARS) and the checked html_url. */
  private static final String P_UPDATE_NOTES_FULL = "update_notes_full_v1";
  private static final String P_UPDATE_HTML = "update_html_url";
  /** v0.2.8: whether the long release notes are expanded on the update card ("ui" prefs). */
  private static final String P_UPDATE_NOTES_OPEN = "update_notes_open";
  /** v0.2.10: remembered pending-SHA toggle state ("ui" prefs) — pruned when no pending APK. */
  private static final String P_UPDATE_SHA_OPEN = "update_sha_open";
  /** v0.3.0 (PayCal v0.5.1 · PadCTS v1.3.6 cross-patch): which release the notes toggle belongs to. */
  private static final String P_UPDATE_NOTES_VERSION = "update_notes_version";
  /** v0.3.0 (PayCal v0.5.1 · PadCTS v1.3.6 cross-patch): which pending APK file the SHA toggle belongs to. */
  private static final String P_UPDATE_SHA_APK = "update_sha_apk";
  /** v0.2.7: longest one-line release-notes summary shown on the update card. */
  private static final int UPDATE_NOTES_MAX_CHARS = 220;
  /** v0.2.7: most recent score-history entries listed in the score dialog. */
  private static final int SCORE_HISTORY_DETAIL_MAX = 3;
  /** v0.2.9: how many just-installed reserved app names the Notify notice line lists. */
  private static final int RESERVED_NOTICE_NAMES_MAX = 3;
  /** v0.2.7: draft slot of the alert-record dialog's screen-off minutes field. */
  private static final String DRAFT_ALERT_MIN = "alert_min";
  /** v0.0.7: one live snapshot of the tracked apps per render (search/filters reuse it). */
  private Map<String, TrackedRow> trackedRows;
  /** v0.0.7: the one custom dialog on screen — duplicates are replaced, dismissed in onDestroy. */
  private AlertDialog activeDialog;
  /** v0.2.7: runs once after the next presented dialog closes (draft capture hook). */
  private Runnable dialogDismissHook;
  /**
   * v0.1.0: palette stylers of the dialog being built (same idea as PadRemote v0.0.8).
   * {@link #restyleActiveDialog()} re-applies them when the system light/dark mode flips while a
   * dialog is open — the activity is not recreated for that flip, so the dialog window would
   * otherwise keep the old theme's colours. Cleared when the dialog is dismissed or replaced.
   */
  private final List<Runnable> dialogPaletteHooks = new ArrayList<>();
  /** v0.0.4: pasted JSON backup text (kept across re-renders until restored). */
  private String backupInput = "";
  /** v0.1.0: result caption of the last backup-file export ("백업 파일 저장됨 · 추적 앱 N개"). */
  private String backupExportNotice = "";
  /**
   * v0.1.5: last successful JSON backup (epoch ms, tracked-app count) shown as one caption line
   * at the top of the backup section ("마지막 JSON 백업 · 12-26 15:40 · 추적 앱 5개"). Loaded from
   * "ui" prefs in onCreate and after a delivered export result; whenMs 0 = no backup yet (hidden).
   * v0.1.7: a {@link BackupStamp} that also carries the SHA-256 fingerprint of the backed-up
   * package list, so the change hint catches a same-count swap ("바꿔치기") as well.
   */
  private BackupStamp lastBackup = BackupStamp.none();
  /**
   * v0.1.4: rotation-safe delivery of a finished backup export/import result. The worker posts
   * to a process-wide main handler and the result goes to the activity that is on screen right
   * now ({@link #backupHost}); when the screen was being recreated at that moment the result is
   * parked here in process memory and taken once by the recreated activity in onCreate. On a
   * fresh launch (no saved instance state) parked values are dropped — an old export outcome is
   * never replayed on the next app start.
   */
  private static final Handler BACKUP_MAIN = new Handler(Looper.getMainLooper());
  private static final Object BACKUP_FEEDBACK_LOCK = new Object();
  private static MainActivity backupHost;
  private static String parkedBackupNotice = "";
  private static String parkedBackupToast = "";
  private static boolean parkedBackupToastLong = false;
  private static String parkedBackupImportText;
  /** v0.2.10 audit: a score-history file read finishing across a rotation is parked like a backup. */
  private static String parkedHistoryImportText;
  /** v0.0.4: read-only ColorOS Athena fast-freeze status (활성 / 비활성화됨 / 미확인). */
  private int athenaStatus = PhantomProcess.ATHENA_UNKNOWN;
  private boolean athenaLoading;

  // ---- UI state ----
  private String iconId = IconChoice.DEFAULT_ID;
  private String iconError;
  private String tab = Tabs.DEFAULT_ID;
  /** v0.1.11: which SETTINGS accordion group is open ("" = all collapsed, the default). */
  private String settingsExpanded = "";
  /** v0.1.11: live right-subtitle views of the SETTINGS group headers (keyed by group id). */
  private final Map<String, TextView> settingsStatusViews = new HashMap<>();
  /** v0.2.3: native Liquid Glass floating tab bar (drag · 1.07× grab · spring snap · crystal). */
  private LiquidGlassTabBar navBar;

  // ---- In-app update ----
  private boolean autoUpdate = true;
  private boolean launchPopup = true;
  private boolean updateChecking;
  /** v0.2.9: did the most recent update check succeed, and why not (persisted; "" when ok). */
  private boolean lastUpdateOk = true;

  private String lastUpdateError = "";
  /** v0.3.1: encoded last three update-check results ({@link UpdateHistory} JSON, "ui" prefs). */
  private String updateCheckHistoryRaw = "";
  /**
   * v0.3.2: filter chip on the check history (전체 · 성공 · 실패). v0.3.12 (PadCTS v1.3.20
   * parity): saved in the shared "ui" prefs ({@link UpdateHistory#PREF_FILTER}) so the choice
   * survives an app restart; the render re-reads it into this field and [기록 비우기] resets it.
   */
  private String historyFilter = UpdateHistory.FILTER_ALL;
  /**
   * v0.3.11: filter chip on the download history (전체 · 성공 · HTTP 403 · 시간 초과 · 체크섬 ·
   * 체크섬 파일 손상 · 저장 공간 부족). Saved in the shared "ui" prefs
   * ({@link DownloadHistory#PREF_FILTER}) so the choice survives an app restart; the render
   * re-reads it into this field and resets it on [기록 비우기].
   */
  private String downloadFilter = DownloadHistory.FILTER_ALL;
  private boolean updateDownloading;
  /** v0.1.11: last update check/download failed; the card shows [다시 시도]. */
  private boolean updateFailed;
  /** v0.3.6: remembered collapsed/expanded per-app preview state of the import dialog. */
  private final Set<String> importExcludedPkgs = new java.util.LinkedHashSet<>();
  private boolean importPreviewOpen;
  private ProgressBar updateProgressBar;
  private TextView updateStatusView;
  /**
   * v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): last TalkBack announcement bucket of the
   * streaming progress row (10% steps with a known total, 1 MB steps without one). The polite
   * live region's contentDescription is updated only when the bucket changes (or when a retry /
   * verify / canceling notice resets it to -1), so TalkBack reads at most ~11 times per download
   * instead of every 64 KB step. Reset on every render.
   */
  private int updateAnnounceBucket = -1;
  private String updateMessage = "";
  private long lastUpdateCheckMs;
  private String lastUpdateTag = "";
  private boolean lastUpdateHadNewer;
  private String promptedVersion = "";
  private AppUpdater.Release pendingRelease;
  private File pendingInstall;
  /** v0.3.0: memoized SHA-256 of the verified pending APK (key = name:length:lastModified). */
  private String pendingShaKey = "";
  private String pendingShaCache = "";
  private boolean lastRenderedDark = true;

  // ---------------------------------------------------------------- lifecycle

  @Override
  protected void attachBaseContext(Context base) {
    super.attachBaseContext(base);
    // v0.1.12: always apply the override — the explicit dark/light night bits (auto theme keeps the
    // base uiMode). v0.1.13: the system font-scale clamp is no longer frozen into this override
    // configuration (configChanges includes fontScale, so attachBaseContext is not called again
    // when the user changes the font size); Views.textSize applies UiMetrics.clampFontScale
    // (0.85x..1.15x) per TextView from the live configuration instead.
    applyOverrideConfiguration(ThemePreference.override(base));
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    synchronized (BACKUP_FEEDBACK_LOCK) {
      backupHost = this;
    }
    // v0.1.15: remember whether this is a fresh install before anything writes a preference —
    // the What's New notice shows once after an update and never on a fresh install.
    SharedPreferences uiPrefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    boolean firstRun = uiPrefs.getAll().isEmpty();
    applyLanguage();
    GlassLevel.migrate(langStore());
    iconId = enabledIconFromPackage();
    loadUpdateState();
    // v0.3.6 (PadCTS v1.3.9 parity): remove orphaned / wrong-typed open.*·help.* accordion keys
    // (including a non-Boolean open.update_history); every other preference stays untouched.
    cleanOrphanAccordionPrefs();
    // v0.3.11: a damaged / unknown / over-long download_history_filter value is removed here and
    // the stored download filter is restored into the field (전체 when missing).
    cleanDownloadFilterPref(uiPrefs);
    // v0.3.12: the same start-up hygiene for the remembered check filter (update_history_filter).
    cleanCheckFilterPref(uiPrefs);
    initWhatsNew(uiPrefs, firstRun);
    loadLastBackup();
    // v0.1.18: the persisted [다시 확인] time for the Service Doctor card (clamped on load).
    doctorLastCheckMs = ServiceDoctor.clampCheckedAt(prefLong(uiPrefs, P_DOCTOR_LAST_MS, 0L));
    // v0.2.1: the local alert-arrival comparison record and the Doze end-confirmation state.
    alertCompareRaw = prefStr(uiPrefs, P_ALERT_COMPARE, "");
    dozeTestRaw = prefStr(uiPrefs, P_DOZE_TEST, "");
    // v0.2.4: saved ColorOS original value and alert heartbeat record.
    colorOsStateRaw = prefStr(uiPrefs, P_COLOROS_STATE, "");
    alertHeartbeatRaw = prefStr(uiPrefs, P_ALERT_HEARTBEAT, "");
    // v0.2.7: pasted readings, score history and numeric input drafts.
    scoreReadings.clear();
    scoreReadings.putAll(ScoreReading.decode(prefStr(uiPrefs, P_SCORE_READINGS, "")));
    scoreHistoryRaw = prefStr(uiPrefs, P_SCORE_HISTORY, "");
    reservedMissing = TrackerApps.serialize(TrackerApps.parse(prefStr(uiPrefs, P_RESERVED_MISSING, "")));
    reservedInstalledNotice =
        TrackerApps.serialize(TrackerApps.parse(prefStr(uiPrefs, P_RESERVED_NOTICE, "")));
    numDrafts.clear();
    numDrafts.putAll(NumberField.decodeDrafts(prefStr(uiPrefs, P_NUM_DRAFTS, "")));
    numDraftsSavedRaw = NumberField.encodeDrafts(numDrafts);
    reloadGuardHistory();
    lastPermissionGranted = PhantomGuard.hasWritePermission(this);
    watchShizuku();
    adoptUpdateDownload();
    adoptUpdateCheck();
    tracked = TrackingStore.load(this);
    if (Build.VERSION.SDK_INT >= 30) {
      getWindow().setDecorFitsSystemWindows(false);
    }
    frame = new FrameLayout(this);
    frame.setBackgroundColor(ink(R.color.op_background));
    if (Build.VERSION.SDK_INT >= 30) {
      frame.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            android.graphics.Insets b =
                insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return insets;
          });
    }
    setContentView(frame);

    if (state != null) restoreState(state);
    render();
    // v0.3.14: a [되돌리기] confirmation lost to a screen recreation (theme/language recreate(),
    // system recreation) is offered again while the one-time stash is still valid.
    if (state != null) restoreUndoDialogAfterRecreate();
    refreshGuard();
    // v0.1.4: a backup result parked while the screen was rotating is shown now (once).
    adoptParkedBackupResult(state != null);
    maybeAutoCheckUpdate();
    if (handleIntentExtras(getIntent())) render();
    // v0.1.0: the SETTINGS tab's PadGuard info card also shows the read-only Athena pill.
    if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) refreshAthena(false);
  }

  @Override
  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    setIntent(intent);
    if (handleIntentExtras(intent)) render();
    refreshGuardQuiet();
    if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) refreshAthena(false);
  }

  /** Applies tile-launch extras; returns true when the visible tab changed. */
  private boolean handleIntentExtras(Intent intent) {
    if (intent == null) return false;
    boolean changed = false;
    String wantTab = intent.getStringExtra(EXTRA_TAB);
    if (Tabs.valid(wantTab) && !Tabs.normalize(wantTab).equals(tab)) {
      tab = Tabs.normalize(wantTab);
      changed = true;
    }
    if (intent.getBooleanExtra(EXTRA_SHOW_PERMISSION_DIALOG, false)) {
      intent.removeExtra(EXTRA_SHOW_PERMISSION_DIALOG);
      if (!PhantomGuard.capable(this)) {
        // v0.0.7: posted through the activity handler so onDestroy can drop a pending callback.
        postUi(this::showPermissionDialog);
      }
    }
    return changed;
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    captureAllNumDrafts();
    out.putString("numDrafts", NumberField.encodeDrafts(numDrafts));
    out.putString("tab", tab);
    out.putInt("scrollY", currentScrollY());
    out.putString("iconError", iconError);
    out.putString("guardNotice", guardNotice);
    out.putString("guardProblem", guardProblem);
    out.putString("notifyQuery", notifyQuery);
    out.putBoolean("notifyOnlyAttention", notifyOnlyAttention);
    out.putBoolean("notifyOnlyLowScore", notifyOnlyLowScore);
    out.putBoolean("whitelistRestore", whitelistRestore);
    out.putString("backupInput", backupInput);
    out.putString("notifyListQuery", notifyListQuery);
    out.putBoolean("notifySortByName", notifySortByName);
    out.putBoolean("notifySortLowScore", notifySortLowScore);
    out.putInt("notifyTrendDays", notifyTrendDays);
    out.putString("historyFilter", historyFilter);
    out.putString("downloadFilter", downloadFilter);
    // v0.3.14: remember which [되돌리기] confirmation is showing so a recreated screen shows it again.
    out.putString("undoDialog", undoDialogKind);
    out.putBoolean("importPreviewOpen", importPreviewOpen);
    out.putString("importExcluded", TextUtils.join("\n", importExcludedPkgs));
    out.putString("backupExportNotice", backupExportNotice);
    out.putString("settingsExpanded", settingsExpanded);
    out.putLong("guardCheckMs", lastGuardCheckMs);
    out.putLong("doctorCheckMs", doctorLastCheckMs);
    out.putBoolean("doctorOnlyAttention", doctorOnlyAttention);
    // v0.2.10 audit: the SAF save payloads are captured before the picker opens; saving them
    // here keeps a screen rotation while the system file picker is up from losing the export
    // (pendingHistoryJson was silently empty on the recreated activity).
    out.putString("pendingHistoryJson", pendingHistoryJson);
    out.putInt("pendingHistoryApps", pendingHistoryApps);
    out.putInt("pendingHistoryEntries", pendingHistoryEntries);
    out.putString("pendingSelectionJson", pendingSelectionJson);
    out.putInt("pendingSelectionCount", pendingSelectionCount);
    // v0.1.4: keep the last successful Guard state across rotation, so the status card does not
    // fall back to "확인 필요" while the fresh post-rotation read (su, up to 8 s) is still running.
    if (guardState != null) {
      out.putBoolean("guardStateSaved", true);
      out.putInt("guardMonitor", guardState.monitor);
      out.putLong("guardMax", guardState.maxPhantom);
      out.putLong("guardEff", guardState.effectiveMax);
      out.putInt("guardVerdict", guardState.verdict);
      out.putInt("guardSource", guardState.source);
      out.putInt("guardSync", guardState.sync);
    }
  }

  private void restoreState(Bundle state) {
    String nd = state.getString("numDrafts");
    if (nd != null) {
      numDrafts.clear();
      numDrafts.putAll(NumberField.decodeDrafts(nd));
    }
    tab = Tabs.normalize(state.getString("tab"));
    pendingScrollY = state.getInt("scrollY", 0);
    iconError = state.getString("iconError");
    guardNotice = state.getString("guardNotice");
    guardProblem = state.getString("guardProblem");
    String q = state.getString("notifyQuery");
    notifyQuery = q == null ? "" : q;
    notifyOnlyAttention = state.getBoolean("notifyOnlyAttention", false);
    notifyOnlyLowScore = state.getBoolean("notifyOnlyLowScore", false);
    whitelistRestore = state.getBoolean("whitelistRestore", false);
    String b = state.getString("backupInput");
    backupInput = b == null ? "" : b;
    String lq = state.getString("notifyListQuery");
    notifyListQuery = lq == null ? "" : lq;
    notifySortByName = state.getBoolean("notifySortByName", false);
    notifySortLowScore = state.getBoolean("notifySortLowScore", false);
    notifyTrendDays =
        ScoreHistory.sanitizeTrendDays(
            state.getInt("notifyTrendDays", ScoreHistory.TREND_ALL));
    historyFilter =
        UpdateHistory.normalizeFilter(
            state.getString("historyFilter", UpdateHistory.FILTER_ALL));
    downloadFilter =
        DownloadHistory.normalizeFilter(
            state.getString("downloadFilter", DownloadHistory.FILTER_ALL));
    String undoKind = state.getString("undoDialog", "");
    undoDialogKind =
        "check".equals(undoKind) || "download".equals(undoKind) ? undoKind : "";
    importPreviewOpen = state.getBoolean("importPreviewOpen", false);
    importExcludedPkgs.clear();
    String excludedRaw = state.getString("importExcluded", "");
    if (excludedRaw != null) {
      for (String p : excludedRaw.split("\n", -1)) {
        if (TrackerApps.isValidPackage(p)) importExcludedPkgs.add(p);
      }
    }
    String notice = state.getString("backupExportNotice");
    backupExportNotice = notice == null ? "" : notice;
    settingsExpanded = SettingsGroups.normalize(state.getString("settingsExpanded"));
    lastGuardCheckMs = state.getLong("guardCheckMs", 0L);
    doctorLastCheckMs = ServiceDoctor.clampCheckedAt(state.getLong("doctorCheckMs", doctorLastCheckMs));
    doctorOnlyAttention = state.getBoolean("doctorOnlyAttention", false);
    String phj = state.getString("pendingHistoryJson");
    pendingHistoryJson = phj == null ? "" : phj;
    pendingHistoryApps = state.getInt("pendingHistoryApps", 0);
    pendingHistoryEntries = state.getInt("pendingHistoryEntries", 0);
    String psj = state.getString("pendingSelectionJson");
    pendingSelectionJson = psj == null ? "" : psj;
    pendingSelectionCount = state.getInt("pendingSelectionCount", 0);
    if (state.getBoolean("guardStateSaved", false)) {
      guardState =
          new PhantomProcess.State(
              state.getInt("guardMonitor", PhantomProcess.MONITOR_UNSET),
              state.getLong("guardMax", -1L),
              state.getLong("guardEff", PhantomProcess.EFFECTIVE_UNKNOWN),
              state.getInt("guardVerdict", PhantomProcess.VERDICT_UNKNOWN),
              state.getInt("guardSource", PhantomProcess.SOURCE_NONE),
              state.getInt("guardSync", PhantomProcess.SYNC_UNKNOWN));
    }
  }

  /**
   * v0.3.14: re-shows the [되돌리기] confirmation after the activity was recreated (theme / language
   * recreate(), system recreation). Only shown when the one-time stash is still valid — the
   * recreated state remembered the dialog and no new record has filled the history in between.
   */
  private void restoreUndoDialogAfterRecreate() {
    String kind = undoDialogKind;
    undoDialogKind = "";
    if ("check".equals(kind)) {
      final int count;
      synchronized (CHECK_HISTORY_LOCK) {
        SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        if (!UpdateHistory.canUndo(
            lastClearedCheckRaw, lastClearedCheckCount, SafePrefs.text(sp, P_UPDATE_HISTORY, ""))) {
          return;
        }
        count = lastClearedCheckCount;
      }
      showUndoClearCheckDialog(count);
    } else if ("download".equals(kind)) {
      final int count;
      synchronized (DOWNLOAD_HISTORY_LOCK) {
        SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        if (!DownloadHistory.canUndo(
            lastClearedDownloadRaw,
            lastClearedDownloadCount,
            SafePrefs.text(sp, P_DOWNLOAD_HISTORY, ""))) {
          return;
        }
        count = lastClearedDownloadCount;
      }
      showUndoClearDownloadDialog(count);
    }
  }

  /**
   * v0.0.7: shows one custom dialog at a time. A new dialog replaces any older one instead of
   * stacking a duplicate window (for example two tile launches both asking for permission), and
   * the active dialog is dismissed in onDestroy so its window never leaks with the activity.
   */
  private boolean presentDialog(AlertDialog dialog) {
    if (isDestroyed() || isFinishing()) return false;
    AlertDialog previous = activeDialog;
    activeDialog = dialog;
    if (previous != null && previous != dialog) {
      try {
        if (previous.isShowing()) previous.dismiss();
      } catch (RuntimeException ignored) {
      }
    }
    // v0.2.7: one-shot hook that runs after this dialog closes for any reason (close button,
    // back key, outside tap, replacement) — the alert record dialog keeps the typed minutes draft.
    final Runnable onDismissed = dialogDismissHook;
    dialogDismissHook = null;
    dialog.setOnDismissListener(
        d -> {
          if (activeDialog == dialog) {
            activeDialog = null;
            dialogPaletteHooks.clear();
          }
          if (onDismissed != null) onDismissed.run();
        });
    dialog.show();
    return true;
  }

  private void postUi(Runnable r) {
    main.post(
        () -> {
          if (isDestroyed() || isFinishing()) return;
          r.run();
        });
  }

  // ------------------------------------------------ v0.1.0 dialog palette refresh helpers

  /** Clears the palette stylers of the dialog being built (called before its views are made). */
  private void resetDialogPaletteHooks() {
    dialogPaletteHooks.clear();
  }

  /**
   * Builds the scrollable content column of a dialog (v0.1.9). The fixed opaque dialog surface
   * and the outer padding live on the {@link DialogFrame} that {@link #buildDialog} creates, so
   * the bottom buttons can stay pinned outside the scroll area.
   */
  private LinearLayout dialogBox() {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    resetDialogPaletteHooks();
    int pad = dp(UiMetrics.DIALOG_PAD_DP);
    box.setPadding(pad, pad, pad, dp(4));
    return box;
  }

  /** v0.1.9: pinned bottom action column of a dialog (vertical button stack). */
  private LinearLayout dialogButtons() {
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(
        dp(UiMetrics.DIALOG_PAD_DP),
        dp(UiMetrics.DIALOG_FOOTER_PAD_TOP_DP),
        dp(UiMetrics.DIALOG_PAD_DP),
        dp(UiMetrics.DIALOG_FOOTER_PAD_BOTTOM_DP));
    return col;
  }

  /** v0.1.9: pinned bottom button row of the update dialog (later / update now). */
  private LinearLayout dialogButtonRow() {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setPadding(
        dp(UiMetrics.DIALOG_PAD_DP),
        dp(UiMetrics.DIALOG_FOOTER_PAD_TOP_DP),
        dp(UiMetrics.DIALOG_PAD_DP),
        dp(UiMetrics.DIALOG_FOOTER_PAD_BOTTOM_DP));
    return row;
  }

  /**
   * v0.1.12: one place for the dialog window geometry — transparent window background (the
   * DialogFrame draws the opaque Liquid Glass surface itself) and a width of 90% of the screen,
   * capped at 520 dp ({@link UiMetrics#DIALOG_WIDTH_PERCENT} / {@link UiMetrics#DIALOG_WIDTH_MAX_DP}).
   * Every show*Dialog calls this after {@link #presentDialog}; the constants live in UiMetrics so
   * the desktop tests can check them against the 360 dp phone and tablet landscape budgets.
   */
  private void applyDialogWindow(AlertDialog dialog) {
    if (dialog == null) return;
    Window w = dialog.getWindow();
    if (w == null) return;
    w.setBackgroundDrawable(new ColorDrawable(0x00000000));
    int width =
        (int)
            (getResources().getDisplayMetrics().widthPixels
                * (UiMetrics.DIALOG_WIDTH_PERCENT / 100f));
    w.setLayout(
        Math.min(width, dp(UiMetrics.DIALOG_WIDTH_MAX_DP)), ViewGroup.LayoutParams.WRAP_CONTENT);
  }

  /**
   * v0.1.9: builds a dialog whose content scrolls inside an 85% screen-height cap and whose
   * buttons sit in a pinned footer outside the ScrollView — bottom buttons stay on screen on a
   * 360 dp phone, in landscape rotation and on a tablet. The opaque dialog surface and its live
   * theme-flip hook stay on the outer frame (dialogs are never transparent).
   *
   * <p>v0.1.10: the scroll area is a {@link CappedScrollView} with fixed
   * MATCH_PARENT × WRAP_CONTENT (weight 0) LayoutParams. {@link DialogFrame#onMeasure} caps its
   * height with {@link CappedScrollView#setMaxHeight} instead of mutating LayoutParams inside
   * measure (v0.1.9's weight=1 / height=0 ScrollView could collapse to 0 px on a short
   * landscape tablet window and leave the update popup text invisible).
   */
  private AlertDialog buildDialog(LinearLayout content, LinearLayout buttons) {
    DialogFrame frame = new DialogFrame(this, dialogMaxHeightPx());
    frame.setOrientation(LinearLayout.VERTICAL);
    frame.setBackground(LiquidGlassDrawable.dialog(this));
    dialogPaletteHooks.add(() -> frame.setBackground(LiquidGlassDrawable.dialog(this)));
    CappedScrollView sv = new CappedScrollView(this);
    sv.setFillViewport(false);
    sv.setClipToPadding(false);
    sv.setVerticalScrollBarEnabled(true);
    sv.addView(content, new FrameLayout.LayoutParams(-1, -2));
    // v0.1.10: fixed MATCH_PARENT x WRAP_CONTENT, weight 0 — the height cap is applied by
    // CappedScrollView.onMeasure, never by mutating these LayoutParams.
    LinearLayout.LayoutParams scrollLp =
        new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            0f);
    frame.addView(sv, scrollLp);
    if (buttons != null) frame.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
    return new AlertDialog.Builder(this).setView(frame).create();
  }

  /** v0.1.9: dialog height cap in px — 85% of screen height, never below 240 dp. */
  private int dialogMaxHeightPx() {
    return Math.max(
        dp(240), NarrowLayout.dialogMaxHeightPx(getResources().getDisplayMetrics().heightPixels));
  }

  /**
   * v0.1.9 / v0.1.10: dialog container that caps the scrollable content against the live screen
   * height (85%, at least 240 dp) while the pinned footer buttons keep their natural height.
   *
   * <p>v0.1.10: the v0.1.9 frame re-measured a weight=1 / height=0 ScrollView by temporarily
   * switching its LayoutParams to WRAP_CONTENT / weight 0 and restoring them to height=0 /
   * weight=1 afterwards. On a tablet in landscape (short window height) the system could come
   * back with the ScrollView measured at 0 px, so the update popup showed only its buttons and
   * no text. The frame now measures the chrome (frame padding + pinned footer) first and hands
   * the scroll budget to {@link CappedScrollView#setMaxHeight}, then lays out both children
   * with one deterministic super.onMeasure — it never mutates LayoutParams during measure:
   *
   * <pre>
   * budget    = max(240 dp, min(85% of the live display height, window height))
   * chrome    = frame padding + pinned footer height (+ margins)
   * scrollMax = max(72 dp, budget − chrome)
   * </pre>
   *
   * <p>The ScrollView stays with wrapping LayoutParams (weight 0), so short content still wraps
   * to its natural height and longer content scrolls inside scrollMax.
   */
  static final class DialogFrame extends LinearLayout {
    /** Floor (dp) of the dialog box, same as v0.1.9. */
    static final int MIN_DIALOG_DP = 240;
    /** Floor (dp) kept for the scrolling text even when the footer is unusually tall. */
    static final int MIN_SCROLL_DP = 72;

    private final int maxHeightPx;

    DialogFrame(Context c, int maxHeightPx) {
      super(c);
      this.maxHeightPx = maxHeightPx;
      setOrientation(VERTICAL);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
      Context c = getContext();
      int minHeight = Views.dp(c, MIN_DIALOG_DP);
      int minScroll = Views.dp(c, MIN_SCROLL_DP);
      // Re-read the screen height on every measure so a dialog left open across a rotation
      // caps against the current (landscape) height instead of the height it opened at.
      int screenHeight = 0;
      try {
        screenHeight = getResources().getDisplayMetrics().heightPixels;
      } catch (RuntimeException ignored) {
        screenHeight = 0;
      }
      int screenCap = NarrowLayout.dialogMaxHeightPx(screenHeight);
      if (screenCap <= 0) screenCap = maxHeightPx;
      int mode = MeasureSpec.getMode(heightMeasureSpec);
      int size = MeasureSpec.getSize(heightMeasureSpec);
      int budget =
          NarrowLayout.dialogBudgetHeightPx(
              screenCap, minHeight, size, mode != MeasureSpec.UNSPECIFIED);
      // Measure the pinned footer (any non-scroll child) first: its natural height is the chrome
      // the scrolling text must leave room for.
      int chrome = getPaddingTop() + getPaddingBottom();
      int footerSpec = MeasureSpec.makeMeasureSpec(Math.max(0, budget), MeasureSpec.AT_MOST);
      for (int i = 0; i < getChildCount(); i++) {
        View child = getChildAt(i);
        if (child instanceof CappedScrollView || child.getVisibility() == GONE) continue;
        measureChildWithMargins(child, widthMeasureSpec, 0, footerSpec, 0);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
        chrome += child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
      }
      CappedScrollView scroll = scrollChild();
      if (scroll != null) {
        int scrollMax = NarrowLayout.dialogScrollMaxHeightPx(budget, chrome, minScroll);
        scroll.setMaxHeight(scrollMax);
        // v0.3.14 (PadCTS v1.3.23 · PadFont v1.3.20 parity): when the fixed chrome plus the 72 dp
        // scroll floor is taller than the 85 % budget (a short window with a long button column),
        // grow the box to chrome + scroll so the bottom buttons stay on screen.
        budget = NarrowLayout.dialogBoxCapPx(budget, chrome, scrollMax);
      }
      super.onMeasure(
          widthMeasureSpec,
          MeasureSpec.makeMeasureSpec(Math.max(0, budget), MeasureSpec.AT_MOST));
    }

    private CappedScrollView scrollChild() {
      for (int i = 0; i < getChildCount(); i++) {
        View c = getChildAt(i);
        if (c instanceof CappedScrollView) return (CappedScrollView) c;
      }
      return null;
    }
  }

  /**
   * v0.1.10: dialog ScrollView with a deterministic height ceiling enforced inside onMeasure
   * (the height spec is capped to AT_MOST maxHeightPx). Fill-viewport stays off, so short content
   * still wraps to its natural height and long content scrolls inside the ceiling. The cap is
   * applied to the measure spec only — LayoutParams are never rewritten between measure passes,
   * so the text area cannot vanish on a short landscape window.
   */
  static final class CappedScrollView extends ScrollView {
    private int maxHeightPx = Integer.MAX_VALUE;

    CappedScrollView(Context c) {
      super(c);
    }

    void setMaxHeight(int px) {
      maxHeightPx = Math.max(0, px);
    }

    int maxHeight() {
      return maxHeightPx;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
      int cap = maxHeightPx;
      if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.UNSPECIFIED) {
        cap = Math.min(cap, MeasureSpec.getSize(heightMeasureSpec));
      }
      super.onMeasure(
          widthMeasureSpec,
          MeasureSpec.makeMeasureSpec(Math.max(0, cap), MeasureSpec.AT_MOST));
    }
  }

  /** Sets a dialog text colour from the current theme and records how to re-apply it. */
  private TextView dialogText(TextView v, int colorRes) {
    if (v == null) return null;
    v.setTextColor(ink(colorRes));
    dialogPaletteHooks.add(() -> v.setTextColor(ink(colorRes)));
    return v;
  }

  /** Dialog monospace output box whose text and surface follow a live theme flip. */
  private TextView dialogOutput(TextView v) {
    dialogText(v, R.color.op_text_secondary);
    if (v != null) {
      dialogPaletteHooks.add(
          () -> v.setBackground(Views.rounded(this, ink(R.color.op_surface_high), 12)));
    }
    return v;
  }

  /** Dialog button (same Views style) whose colours follow a live theme flip. */
  private Button dialogButton(LinearLayout row, String label, boolean primary, Runnable action) {
    final int fillRes = primary ? R.color.op_primary : R.color.op_primary_container;
    final int textRes = primary ? R.color.op_on_primary : R.color.op_on_primary_container;
    Button b = primary ? Views.primaryButton(row, label, action) : Views.button(row, label, action);
    dialogPaletteHooks.add(() -> Views.applyButtonPalette(b, this, fillRes, textRes));
    return b;
  }

  /**
   * v0.1.0: re-applies the light/dark palette to the dialog that is still showing after the
   * system theme flipped (onConfigurationChanged re-renders the page in place without recreating
   * the activity, so an open dialog's own window and views would keep their old colours).
   * Opaque dialog background, title/body/caption/output text and buttons are refreshed in place.
   */
  private void restyleActiveDialog() {
    if (activeDialog == null) return;
    for (Runnable hook : new ArrayList<>(dialogPaletteHooks)) {
      try {
        hook.run();
      } catch (RuntimeException ignored) {
      }
    }
    try {
      Window w = activeDialog.getWindow();
      if (w != null) {
        // v0.1.13: a font-scale / density change while the dialog is open only calls
        // onConfigurationChanged (configChanges includes fontScale|density). Re-apply every
        // clamped text size recorded by Views.textSize before re-measuring, so the popup title,
        // body and buttons follow the new system font size instead of keeping the old pixels.
        Views.refitTextSizes(w.getDecorView());
        // v0.1.9: rotation/config change while a dialog is open — re-apply the 90% / 520 dp
        // width against the current screen width and invalidate (the DialogFrame re-caps its
        // height against the live screen height on the next measure).
        // v0.1.10: also requestLayout so the live height budget and the CappedScrollView cap are
        // re-measured for the new orientation instead of only repainting the old boxes.
        int width =
            (int)
                (getResources().getDisplayMetrics().widthPixels
                    * (UiMetrics.DIALOG_WIDTH_PERCENT / 100f));
        w.setLayout(
            Math.min(width, dp(UiMetrics.DIALOG_WIDTH_MAX_DP)), ViewGroup.LayoutParams.WRAP_CONTENT);
        w.getDecorView().requestLayout();
        w.getDecorView().invalidate();
      }
    } catch (RuntimeException ignored) {
    }
  }

  @Override
  protected void onPause() {
    super.onPause();
    // v0.2.7: keep what the user was typing (digits + inline error) across onPause / process death.
    captureAllNumDrafts();
    persistNumDrafts();
  }

  @Override
  protected void onResume() {
    super.onResume();
    // v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity — 설치 상태 캐시 수명주기): one
    // PackageManager read per resume drops every installed-state cache when the package's
    // versionCode or lastUpdateTime changed (package updated while the process lived). The
    // once-a-second card refresh still never calls PackageManager for the installed app.
    refreshInstalledState();
    boolean first = firstResume;
    firstResume = false;
    // v0.0.4: reconcile first. If the app has already been updated past the pending release
    // (for example a manual install while the REQUEST_INSTALL_PACKAGES flow was waiting), the
    // stale pending APK is dropped before the pending-install check could reopen the installer.
    reconcileUpdateState();
    if (pendingInstall != null
        && Build.VERSION.SDK_INT >= 26
        && getPackageManager().canRequestPackageInstalls()
        && !InstallCheck.isBlocked(installCompatibility(pendingInstall))) {
      File apk = pendingInstall;
      pendingInstall = null;
      savePendingInstall(null);
      if (apk.isFile()) {
        beginInstall(apk);
      } else {
        updateMessage = Lang.t("update_cache_missing");
        saveUpdateState();
        if (Tabs.SETTINGS.equals(tab)) render();
      }
    }
    if (first) return;
    // Returning from an ADB grant, a ColorOS settings shortcut or another app: re-read the live
    // state so the permission pills and battery/notification checks reflect what changed.
    AppCatalog.invalidate();
    // v1.0.1: automatic permission re-check on resume — a grant that just landed hides the guide
    // card and shows the "restore system optimization" notice without any user action.
    boolean adbNow = PhantomGuard.hasWritePermission(this);
    boolean permChanged = adbNow != lastPermissionGranted;
    lastPermissionGranted = adbNow;
    if (permChanged && Tabs.GUARD.equals(tab) && !guardBusy && !guardLoading) {
      render();
    }
    if (Tabs.NOTIFY.equals(tab)) {
      // v0.0.3: battery/notification states are quick binder calls; re-read them here without
      // launching su (the guard probe only runs on the Guard tab or before the first state).
      if (!guardBusy && !notifyLoading) {
        refreshAthena(false);
        render();
      }
    } else if (Tabs.SETTINGS.equals(tab)) {
      refreshAthena(false);
    } else if (Tabs.GUARD.equals(tab) || guardState == null) {
      refreshGuardQuiet();
    }
    // v0.1.14: on the other tabs a cheap Settings.Global read (no su) compares the monitor
    // switch with the last known state; only when it differs does the full quiet read run, so a
    // reboot / Play services flip is detected even when PadGuard reopens on another tab.
    if (!Tabs.GUARD.equals(tab)
        && guardState != null
        && !guardBusy
        && !syncBusy
        && !guardLoading
        && PhantomGuard.monitorDrifted(this)) {
      refreshGuardQuiet();
    }
  }

  private boolean firstResume = true;

  // ---------------------------------------------------------------- v1.0.1 Shizuku listeners

  /** Registers the Shizuku binder / permission callbacks once; harmless when Shizuku is absent. */
  private void watchShizuku() {
    if (shizukuWatched) return;
    try {
      rikka.shizuku.Shizuku.addRequestPermissionResultListener(shizukuPermListener);
      rikka.shizuku.Shizuku.addBinderReceivedListener(shizukuBinderListener);
      rikka.shizuku.Shizuku.addBinderDeadListener(shizukuDeadListener);
      shizukuWatched = true;
    } catch (Throwable ignored) {
    }
  }

  private void unwatchShizuku() {
    if (!shizukuWatched) return;
    shizukuWatched = false;
    try {
      rikka.shizuku.Shizuku.removeRequestPermissionResultListener(shizukuPermListener);
      rikka.shizuku.Shizuku.removeBinderReceivedListener(shizukuBinderListener);
      rikka.shizuku.Shizuku.removeBinderDeadListener(shizukuDeadListener);
    } catch (Throwable ignored) {
    }
  }

  /** Shizuku permission result: re-read the Guard state so the Shizuku pill and rows refresh. */
  private void onShizukuPermissionResult() {
    if (isDestroyed() || isFinishing()) return;
    if (Tabs.GUARD.equals(tab) && !guardBusy && !guardLoading) refreshGuardQuiet();
    else render();
  }

  /** Shizuku binder connected or died: refresh the Guard tab if it is showing. */
  private void onShizukuBinderChanged() {
    if (isDestroyed() || isFinishing()) return;
    if (Tabs.GUARD.equals(tab) && !guardBusy && !guardLoading) refreshGuardQuiet();
    else render();
  }

  /**
   * v0.1.5: the Quick Settings panel closing returns window focus to PadGuard without a resume
   * when the activity stayed visible behind the shade. If the tile changed the restriction in a
   * newer state epoch than the verdict on screen, re-read quietly so the Guard tab never keeps
   * the pre-tap verdict.
   */
  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (!hasFocus) return;
    if (Tabs.GUARD.equals(tab)
        && !guardBusy
        && !guardLoading
        && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
      refreshGuardQuiet();
    }
  }

  @Override
  protected void onDestroy() {
    super.onDestroy();
    // v1.0.1: drop the Shizuku listeners with the activity so a late callback never touches a
    // destroyed screen.
    unwatchShizuku();
    synchronized (BACKUP_FEEDBACK_LOCK) {
      if (backupHost == this) backupHost = null;
    }
    // v0.0.7 audit: drop queued UI callbacks (they capture this activity) and dismiss the active
    // dialog window before the instance goes away; then let in-flight su work finish cleanly.
    main.removeCallbacksAndMessages(null);
    if (activeDialog != null) {
      try {
        activeDialog.dismiss();
      } catch (RuntimeException ignored) {
      }
      activeDialog = null;
    }
    dialogPaletteHooks.clear();
    dialogDismissHook = null;
    worker.shutdown();
  }

  @Override
  public void onConfigurationChanged(Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    if (ThemePreference.followsSystem(this)) {
      boolean darkNow =
          ThemeMode.isDark(ThemeMode.AUTO, newConfig.uiMode & ThemeMode.NIGHT_MASK);
      if (darkNow != lastRenderedDark) {
        // v0.0.2 (PadFont v1.2.4 lesson): never recreate() mid-action. Recreating while a toggle,
        // sync change or update download is in flight would destroy the instance that owns the
        // worker result — the finished notice is posted to a dead activity and the recreated
        // screen could read the pre-toggle value. Remember the flip and recreate when work ends.
        if (themeRecreate.onSystemThemeFlip(working())) {
          recreate();
          return;
        }
        applyLanguage();
        render();
        // v0.1.0: re-rendering in place does not rebuild an open dialog, so recolour it here.
        restyleActiveDialog();
        return;
      }
      // The device flipped back before a deferred recreate ran: nothing left to apply.
      themeRecreate.clear();
    }
    applyLanguage();
    render();
    restyleActiveDialog();
  }

  /**
   * Runs a deferred auto-theme recreate now that no background action is in flight. Returns true
   * when recreate() was requested (the caller stops touching this instance's views).
   */
  private boolean applyDeferredThemeRecreate() {
    if (working()) return false;
    if (!themeRecreate.onWorkFinished()) return false;
    recreate();
    return true;
  }

  // ---------------------------------------------------------------- language

  private Lang.Store langStore() {
    final SharedPreferences prefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    return new Lang.Store() {
      @Override
      public String read(String key, String fallback) {
        // v0.1.3: every typed prefs read goes through the shared SafePrefs helper.
        return SafePrefs.text(prefs, key, fallback);
      }

      @Override
      public void write(String key, String value) {
        prefs.edit().putString(key, value).apply();
      }
    };
  }

  private String deviceLocaleTag() {
    try {
      Locale l = getResources().getConfiguration().getLocales().get(0);
      if (l != null) return l.toLanguageTag();
    } catch (RuntimeException ignored) {
    }
    Locale def = Locale.getDefault();
    return def == null ? "" : def.toLanguageTag();
  }

  private void applyLanguage() {
    Lang.setActive(Lang.resolveFrom(langStore(), deviceLocaleTag()));
  }

  private void chooseLanguage(String value) {
    if (working()) return;
    Lang.Store store = langStore();
    if (Lang.selectedValue(store).equals(value)) return;
    Lang.saveSelection(store, value);
    applyLanguage();
    recreate();
  }

  // ---------------------------------------------------------------- rendering

  private int ink(int res) {
    return getColor(res);
  }

  private int dp(int n) {
    return Views.dp(this, n);
  }

  private void styleSystemBars() {
    boolean dark = ThemePreference.dark(this);
    Window w = getWindow();
    if (Build.VERSION.SDK_INT >= 30) {
      WindowInsetsController c = w.getInsetsController();
      if (c != null) {
        int mask =
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        c.setSystemBarsAppearance(dark ? 0 : mask, mask);
      }
    } else {
      w.setStatusBarColor(ink(R.color.op_background));
      w.setNavigationBarColor(ink(R.color.op_background));
      View d = w.getDecorView();
      int flags =
          View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
      int cur = d.getSystemUiVisibility();
      d.setSystemUiVisibility(dark ? (cur & ~flags) : (cur | flags));
    }
  }

  private int currentScrollY() {
    if (scroll != null && scroll.getHeight() > 0) return scroll.getScrollY();
    return pendingScrollY;
  }

  private void render() {
    // v0.2.7: capture any numeric text being typed (and its inline error) before the page is
    // rebuilt, so a re-render (language / theme / resume) restores the draft instead of snapping
    // back to the saved value.
    captureNumDraftsForRender();
    int oldY = currentScrollY();
    pendingScrollY = oldY;
    lastRenderedDark = ThemePreference.dark(this);
    styleSystemBars();
    frame.setBackgroundColor(ink(R.color.op_background));
    frame.removeAllViews();
    settingsStatusViews.clear();

    // Pure neutral single-colour backdrop: #F5F6F8 (light) / #0E1014 (dark). No gradient, no orbs.
    frame.addView(
        new AmbientBackground(this, lastRenderedDark), new FrameLayout.LayoutParams(-1, -1));

    LinearLayout shell = new LinearLayout(this);
    shell.setOrientation(LinearLayout.VERTICAL);
    shell.addView(topBar());

    LinearLayout page = Views.page(this, 104);
    buildPage(page);

    scroll = (ScrollView) Views.scroll(page);
    scroll.setBackgroundColor(0x00000000);
    shell.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
    frame.addView(shell, new FrameLayout.LayoutParams(-1, -1));

    // v1.0.2 (real-device report #17310): the floating bar's elevation shadow and 1.07× grabbed
    // pill draw outside its own bounds — the FrameLayout must not clip them (same rule as PayCal).
    frame.setClipChildren(false);
    frame.setClipToPadding(false);
    frame.addView(GlassDock.wrap(scroll, buildNavBar(), 3), navLayoutParams());
    // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): move TalkBack focus to the rebuilt filter
    // chip the user just chose (or back to 전체 when a class chip was cleared) and bring it on screen.
    final String chipFocusTag = pendingChipFocusTag;
    pendingChipFocusTag = "";
    if (!chipFocusTag.isEmpty()) {
      final ScrollView chipHost = scroll;
      chipHost.post(
          () -> {
            if (chipHost != scroll) return;
            View chip = chipHost.findViewWithTag(chipFocusTag);
            if (chip != null) focusChipView(chip);
          });
    }
    final ScrollView target = scroll;
    if (oldY > 0) {
      target.addOnLayoutChangeListener(
          new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(
                View v,
                int left,
                int top,
                int right,
                int bottom,
                int oldLeft,
                int oldTop,
                int oldRight,
                int oldBottom) {
              target.removeOnLayoutChangeListener(this);
              if (target == scroll) target.scrollTo(0, oldY);
            }
          });
    }
  }

  private void renderPageContent() {
    if (scroll == null) {
      render();
      return;
    }
    LinearLayout page = Views.page(this, 104);
    settingsStatusViews.clear();
    buildPage(page);
    scroll.removeAllViews();
    scroll.addView(page, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));
    scroll.scrollTo(0, 0);
  }

  private FrameLayout.LayoutParams navLayoutParams() {
    // v0.2.3 reels: floating capsule 18dp side margin, 56dp tall, 14dp bottom margin.
    int width = getResources().getDisplayMetrics().widthPixels - dp(UiTokens.TAB_MARGIN_H_DP * 2);
    width = Math.min(width, dp(440));
    FrameLayout.LayoutParams lp =
        new FrameLayout.LayoutParams(
            Math.max(width, dp(240)),
            dp(UiTokens.TAB_HEIGHT_DP),
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.setMargins(0, 0, 0, dp(UiTokens.TAB_MARGIN_BOTTOM_DP));
    return lp;
  }

  private View buildNavBar() {
    String[] ids = new String[Tabs.TABS.length];
    String[] labels = new String[Tabs.TABS.length];
    int[] icons = new int[Tabs.TABS.length];
    for (int i = 0; i < Tabs.TABS.length; i++) {
      ids[i] = Tabs.TABS[i].id;
      labels[i] = Lang.t(Tabs.TABS[i].labelKey);
      icons[i] = tabIconRes(Tabs.TABS[i].id);
    }
    int dockPercent = GlassLevel.dockFromStore(langStore());
    LiquidGlassTabBar bar =
        new LiquidGlassTabBar(
            this,
            ids,
            labels,
            icons,
            Tabs.indexOf(tab),
            dockPercent,
            index -> selectTab(Tabs.TABS[Math.max(0, Math.min(Tabs.TABS.length - 1, index))].id));
    navBar = bar;
    return bar;
  }

  private void selectTab(String id) {
    String next = Tabs.normalize(id);
    if (next.equals(tab)) return;
    tab = next;
    if (navBar != null) navBar.setSelectedIndex(Tabs.indexOf(tab), true);
    renderPageContent();
    if (Tabs.GUARD.equals(tab) && !guardBusy && !guardLoading) {
      if (guardState == null) {
        refreshGuard();
      } else if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
        // v0.1.5: the Quick Settings tile (or another PadGuard write) changed the state while
        // another tab was showing — quietly re-read instead of keeping a stale verdict.
        refreshGuardQuiet();
      }
    }
    if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) refreshAthena(false);
  }

  private static int tabIconRes(String id) {
    switch (Tabs.normalize(id)) {
      case Tabs.NOTIFY:
        return R.drawable.op_ic_tab_notify;
      case Tabs.SETTINGS:
        return R.drawable.op_ic_tab_settings;
      default:
        return R.drawable.op_ic_tab_guard;
    }
  }

  private View topBar() {
    // v0.2.5 landscape/wide audit: the page is width-capped (960 dp) and centred, so the top bar
    // uses the same clamped, centred container and the same 16/24 dp start line as the page.
    FrameLayout wrap = new FrameLayout(this);
    LinearLayout bar = Views.clamped(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    int side = Views.wide(this) ? UiTokens.SPACE_LARGE_DP : UiTokens.SPACE_MEDIUM_DP;
    bar.setPadding(dp(side), dp(6), dp(4), dp(2));
    ImageView logo = new ImageView(this);
    logo.setImageResource(previewIconRes(iconId));
    logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
    logo.setBackground(Views.rounded(this, 0x00000000, 8));
    logo.setClipToOutline(true);
    logo.setContentDescription("PadGuard");
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(26), dp(26));
    lp.setMargins(0, 0, dp(10), 0);
    bar.addView(logo, lp);
    TextView brand = new TextView(this);
    brand.setText("PadGuard");
    Views.textSize(brand, Views.TITLE);
    brand.setTypeface(Views.medium());
    brand.setTextColor(ink(R.color.op_text));
    bar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
    // v0.1.11 audit: the top-bar buttons visually dim while their action is locked instead of
    // accepting a tap and silently doing nothing.
    boolean topBusy = guardBusy || syncBusy || guardLoading || updateDownloading || updateChecking
        || (Tabs.NOTIFY.equals(tab) && notifyLoading);
    ImageButton refreshTop =
        Views.iconButton(
            this, R.drawable.op_ic_refresh, Lang.t("refresh_desc"), this::onRefreshClick);
    refreshTop.setEnabled(!topBusy);
    refreshTop.setAlpha(topBusy ? 0.45f : 1f);
    bar.addView(refreshTop);
    final boolean dark = ThemePreference.dark(this);
    ImageButton themeTop =
        Views.iconButton(
            this,
            dark ? R.drawable.op_ic_light_mode : R.drawable.op_ic_dark_mode,
            dark ? Lang.t("theme_to_light") : Lang.t("theme_to_dark"),
            () -> {
              if (working()) return;
              ThemePreference.setDark(this, !dark);
              recreate();
            });
    themeTop.setEnabled(!working());
    themeTop.setAlpha(working() ? 0.45f : 1f);
    bar.addView(themeTop);
    wrap.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL));
    return wrap;
  }

  private void buildPage(LinearLayout page) {
    if (Tabs.NOTIFY.equals(tab)) {
      buildNotifyPage(page);
      return;
    }
    if (Tabs.SETTINGS.equals(tab)) {
      buildSettingsPage(page);
      return;
    }
    buildGuardPage(page);
  }

  private void footer(LinearLayout page) {
    String ver = versionLabel();
    Views.caption(
        page, "PadGuard" + (ver.isEmpty() ? "" : " " + ver) + " · " + Lang.t("footer_credit"));
  }

  // ---------------------------------------------------------------- shared bits

  private void busyRow(LinearLayout parent, String text) {
    LinearLayout busyRow = new LinearLayout(this);
    busyRow.setGravity(Gravity.CENTER_VERTICAL);
    busyRow.setPadding(0, dp(6), 0, dp(2));
    ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
    pb.setIndeterminateTintList(ColorStateList.valueOf(ink(R.color.op_primary)));
    busyRow.addView(pb, new LinearLayout.LayoutParams(dp(20), dp(20)));
    TextView bt = new TextView(this);
    bt.setText(text);
    Views.textSize(bt, Views.BODY);
    bt.setTypeface(Views.medium());
    bt.setTextColor(ink(R.color.op_primary));
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
    bp.setMargins(dp(8), 0, 0, 0);
    busyRow.addView(bt, bp);
    parent.addView(busyRow);
  }

  /** Label on the left, coloured text pill on the right (status labels use levelPill directly). */
  private LinearLayout pillRow(LinearLayout parent, String label, String pill, Readiness.Level level) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(40));
    row.setPadding(0, dp(3), 0, dp(3));
    TextView l = new TextView(this);
    l.setText(label);
    Views.textSize(l, Views.BODY);
    l.setTextColor(ink(R.color.op_text));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
    lp.setMargins(0, 0, dp(10), 0);
    row.addView(l, lp);
    row.addView(Views.levelPill(this, level, pill));
    parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    return row;
  }

  /**
   * v0.1.3: copies {@code text} to the clipboard and reports honestly what happened. The success
   * message is shown only when the clipboard write actually succeeded; when the clipboard is
   * unavailable or the write throws, {@code copy_failed_toast} tells the user to long-press the
   * command box and copy it by hand (every ADB command is a selectable {@link Views#output} block)
   * instead of claiming a copy that never happened. Returns true when the text reached the
   * clipboard.
   */
  private boolean copyText(String text, String toastMessage) {
    boolean copied = copyToClipboard(text);
    if (copied) {
      if (toastMessage != null) Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show();
    } else {
      Toast.makeText(this, Lang.t("copy_failed_toast"), Toast.LENGTH_LONG).show();
    }
    return copied;
  }

  /**
   * v0.2.10 (PadCTS v1.3.5 · PayCal v0.4.9 cross-patch): copies plain text to the system clipboard
   * and returns whether it really reached it. A null or empty text is refused before touching the
   * clipboard (the old code wrote an empty clip and returned true, so callers showed a "copied"
   * toast for nothing); a missing ClipboardManager, a null ClipData or any RuntimeException returns
   * false. Shows no toast — callers pick the message from the return value.
   */
  private boolean copyToClipboard(String text) {
    if (text == null || text.isEmpty()) return false;
    try {
      ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
      if (cm == null) return false;
      ClipData clip = ClipData.newPlainText("PadGuard", text);
      if (clip == null) return false;
      cm.setPrimaryClip(clip);
      return true;
    } catch (RuntimeException e) {
      return false;
    }
  }

  /** v0.2.10: copies text and shows the success or failure toast the copy result actually earned. */
  private void copyWithToast(String text, String successKey, String failedKey) {
    boolean copied = copyToClipboard(text);
    Toast.makeText(this, Lang.t(copied ? successKey : failedKey), Toast.LENGTH_LONG).show();
  }

  /**
   * v0.1.3: the copy buttons' success feedback. On a successful copy the button itself turns into
   * "✓ 복사됨" for {@link #COPY_FEEDBACK_MS} (in addition to the toast and the system clipboard
   * overlay), then returns to its label; a failed copy keeps the button and shows the failure
   * toast from {@link #copyText}. Buttons are rebuilt on every render, so the delayed restore only
   * ever touches this instance's button and the activity handler is cleared in onDestroy.
   */
  private void copyFromButton(final Button b, final String text, final String toastMessage) {
    if (b == null) return;
    final String original = String.valueOf(b.getText());
    if (!copyText(text, toastMessage)) return;
    b.setText(Lang.t("copy_done_label"));
    b.setEnabled(false);
    main.postDelayed(
        () -> {
          if (isDestroyed() || isFinishing()) return;
          b.setEnabled(true);
          b.setText(original);
        },
        COPY_FEEDBACK_MS);
  }

  /** v0.1.3: a button that copies {@code text} and flips to "✓ 복사됨" on success. */
  private Button copyButton(LinearLayout row, String label, String text, String toastMessage) {
    final Button[] holder = new Button[1];
    Button b = Views.button(row, label, () -> copyFromButton(holder[0], text, toastMessage));
    holder[0] = b;
    return b;
  }

  /**
   * v0.2.1: same copy button plus a hook that runs only after the copy really succeeded. The Doze
   * enter / exit buttons use it to stamp the copied time (the state stays 종료 확인 필요 — a copy
   * is never a measurement or an execution).
   */
  private Button copyButtonThen(
      LinearLayout row,
      String label,
      String text,
      String toastMessage,
      final Runnable afterCopied) {
    final Button[] holder = new Button[1];
    Button b =
        Views.button(
            row,
            label,
            () -> {
              copyFromButton(holder[0], text, toastMessage);
              if (afterCopied != null
                  && Lang.t("copy_done_label").equals(String.valueOf(holder[0].getText()))) {
                afterCopied.run();
              }
            });
    holder[0] = b;
    return b;
  }

  /**
   * v0.1.4: a Throwable message folded onto one bounded line with the same rule shell output uses
   * ({@code PhantomProcess.oneLine}, 240 chars), so an exception message with CR/LF/U+2028/NUL
   * can never garble a callout or toast or forge a second line.
   */
  private static String message(Throwable t) {
    String raw = t == null ? "" : (t.getMessage() == null ? t.toString() : t.getMessage());
    return PhantomProcess.oneLine(raw, PhantomProcess.MAX_DETAIL_CHARS);
  }

  /**
   * v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): focuses one filter chip in the freshly
   * rebuilt card and asks its scrolling ancestors to bring it on screen, so TalkBack follows the
   * chip the user tapped (or 전체 after a class chip was cleared).
   */
  private static void focusChipView(View chip) {
    chip.setFocusableInTouchMode(true);
    chip.requestFocus();
    android.graphics.Rect r = new android.graphics.Rect();
    chip.getDrawingRect(r);
    chip.requestRectangleOnScreen(r, false);
  }

  // ---------------------------------------------------------------- GUARD tab

  private void buildGuardPage(LinearLayout page) {
    boolean running = guardLoading || guardBusy;
    View refresh =
        Views.tonalTextButton(
            this, Lang.t("refresh"), R.drawable.op_ic_refresh, Lang.t("refresh_desc"), this::onRefreshClick);
    refresh.setEnabled(!running);
    refresh.setAlpha(running ? 0.5f : 1f);
    // v0.2.3 minimalist redesign: big status hero (34 sp bold) + one-line summary + one action.
    int heroVerdict = guardState == null ? PhantomProcess.VERDICT_UNKNOWN : guardState.verdict;
    String heroTitle =
        guardLoading && guardState == null
            ? Lang.t("status_loading")
            : Lang.t(PhantomProcess.stateLabelKey(heroVerdict));
    // v0.2.4: the hero carries a three-tile live strip (ADB grant · battery exemption · tracked
    // apps) so the first screen has real numbers instead of an empty area under the headline.
    boolean heroAdbOk = PhantomGuard.hasWritePermission(this);
    String[][] guardStats = {
      {Lang.t("hero_stat_adb"), Lang.t(heroAdbOk ? "hero_stat_adb_ok" : "hero_stat_adb_need")},
      {Lang.t("hero_stat_battery"), Lang.t(batteryIgnoring() ? "hero_stat_yes" : "hero_stat_no")},
      {Lang.t("hero_stat_tracked"), Lang.f("hero_stat_count", tracked.size())}
    };
    Views.hero(
        page, Lang.t("page_guard_title"), heroTitle, Lang.t("page_guard_summary"), refresh, guardStats);

    buildWhatsNewBadge(page);
    buildPermissionGuideCard(page);
    buildServiceDoctorCard(page);
    buildOemGuideCard(page);
    buildGuardStatusCard(page);
    buildGuardToggleCard(page);
    buildGuardHistoryCard(page);
    buildGuardPermissionCard(page);
    buildGuardTileCard(page);
    footer(page);
  }

  // ---------------------------------------------------------------- v1.0.1 permission guide

  /** v1.0.1: detected ROM kind from the model / build display id ({@link RomGuide}, pure Java). */
  private int romKind() {
    return RomGuide.detect(Build.MODEL, Build.DISPLAY, "");
  }

  /**
   * v1.0.1 permission guide card (ChatGPT link #1 / #2): shown on the Guard tab while
   * WRITE_SECURE_SETTINGS is not granted and hidden automatically when the grant lands (onResume
   * re-checks and re-renders). Explains the domestic (OPD2515 · Disable permission monitoring) /
   * global (OPD2516 · Disable system optimization) Developer-options menu, the {@code --user 0}
   * grant command, the verify command, the Developer-options shortcut and the "restore system
   * optimization" reminder after a grant.
   */
  private void buildPermissionGuideCard(LinearLayout page) {
    boolean adbOk = PhantomGuard.hasWritePermission(this);
    if (adbOk) {
      if (!PhantomGuard.permissionGuideShown(this)) return;
      LinearLayout done = Views.card(page);
      Views.callout(
          done,
          Views.Tone.SUCCESS,
          Lang.t("perm_restore_notice_title"),
          Lang.t("perm_restore_notice_body"));
      LinearLayout row = Views.actions(done);
      Views.button(
          row,
          Lang.t("perm_restore_notice_ok"),
          () -> {
            PhantomGuard.clearPermissionGuideShown(this);
            render();
          });
      return;
    }
    PhantomGuard.markPermissionGuideShown(this);
    final int rom = romKind();
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("perm_guide_overline"), Lang.t("perm_guide_title"), Lang.t("perm_guide_summary"));
    pillRow(
        card,
        Lang.t("perm_rom_label"),
        Lang.t(RomGuide.romLabelKey(rom)),
        RomGuide.showsBothMenus(rom) ? Readiness.Level.WARN : Readiness.Level.OK);
    Views.body(card, Lang.t(RomGuide.guideKey(rom)));
    if (RomGuide.showsBothMenus(rom)) {
      Views.output(card, RomGuide.MENU_CHINA + "\n" + RomGuide.MENU_GLOBAL);
    }
    Views.body(card, Lang.t("perm_guide_step_dev"));
    LinearLayout devRow = Views.actions(card);
    Views.button(devRow, Lang.t("perm_guide_dev_btn"), this::openDeveloperOptions);
    Views.body(card, Lang.t("perm_guide_step_grant"));
    Views.output(card, PhantomProcess.adbGrantCommand());
    LinearLayout grantRow = Views.actions(card);
    copyButton(
        grantRow,
        Lang.t("guard_cmd_copy"),
        PhantomProcess.adbGrantCommand(),
        Lang.t("guard_cmd_grant_copied"));
    Views.body(card, Lang.t("perm_guide_step_verify"));
    Views.output(card, PhantomProcess.adbGrantVerifyCommand());
    LinearLayout verifyRow = Views.actions(card);
    copyButton(
        verifyRow,
        Lang.t("guard_cmd_copy"),
        PhantomProcess.adbGrantVerifyCommand(),
        Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("perm_guide_restore"));
    if (PhantomGuard.shellUsable(this)) {
      Views.caption(card, Lang.t("perm_guide_su_note"));
    }
  }

  /** v1.0.1: opens Developer options (Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) → Settings. */
  private void openDeveloperOptions() {
    try {
      startActivity(new Intent(SettingsJumps.ACTION_DEVELOPMENT_SETTINGS));
      return;
    } catch (Throwable ignored) {
    }
    try {
      startActivity(new Intent(SettingsJumps.ACTION_SETTINGS));
    } catch (Throwable t) {
      Toast.makeText(this, Lang.t("notify_jump_failed"), Toast.LENGTH_LONG).show();
    }
  }

  /** v1.0.1: optional Shizuku block in the permission card (pill + permission request). */
  private void buildShizukuBlock(LinearLayout card) {
    Views.subheading(card, Lang.t("perm_guide_shizuku_title"));
    Views.body(card, Lang.t("perm_guide_shizuku_body"));
    if (!ShizukuBridge.installed(this)) {
      Views.caption(card, Lang.t("perm_guide_shizuku_not_installed"));
      return;
    }
    boolean ping = ShizukuBridge.ping();
    boolean granted = ShizukuBridge.granted();
    pillRow(
        card,
        Lang.t("guard_perm_shizuku"),
        Lang.t(granted ? "pill_shizuku_ok" : "pill_shizuku_no"),
        granted ? Readiness.Level.OK : Readiness.Level.INFO);
    if (!ping) {
      Views.caption(card, Lang.t("perm_guide_shizuku_need_start"));
      return;
    }
    if (!granted) {
      LinearLayout row = Views.actions(card);
      Views.button(
          row,
          Lang.t("perm_guide_shizuku_btn"),
          () -> ShizukuBridge.requestPermission(ShizukuBridge.REQUEST_CODE));
    }
  }

  // ---------------------------------------------------------------- v0.1.15 Service Doctor / OEM guide

  /**
   * v0.1.15: "Service Doctor" traffic-light checklist card (Shizuku+ · DKMA Monster benchmark).
   * Seven rows of live readings: ✓ confirmed, ! needs you, ? unsupported/unknown. A value
   * Android cannot read is never shown green (the OEM row is always "manual action needed").
   */
  private void buildServiceDoctorCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("doctor_overline"), Lang.t("doctor_title"), Lang.t("doctor_summary"));
    List<ServiceDoctor.Check> rows = ServiceDoctor.checks(doctorInputs());
    LinearLayout pillWrap = new LinearLayout(this);
    pillWrap.setOrientation(LinearLayout.HORIZONTAL);
    pillWrap.addView(
        Views.levelPill(this, ServiceDoctor.summaryLevel(rows), ServiceDoctor.summaryText(rows)));
    // v0.1.16: match_parent so a long 6-language summary pill ellipsizes at the card edge instead
    // of measuring past it (a wrap_content wrapper gave the single-line pill no width limit).
    card.addView(pillWrap, new LinearLayout.LayoutParams(-1, -2));
    // v0.1.18: one-line device environment (maker · OS family · Android version/API) right under
    // the summary — no serial number, IMEI, account or Android ID.
    Views.caption(card, ServiceDoctor.deviceLine(doctorInputs()));
    // v0.1.18: when [다시 확인] was last pressed (persisted, clamped) and a light "다시 확인 권장"
    // caption when it has never been recorded or 24 h have passed — secondary text only.
    String doctorLastCheck = ServiceDoctor.lastCheckLine(doctorLastCheckMs);
    if (!doctorLastCheck.isEmpty()) Views.caption(card, doctorLastCheck);
    String doctorRecheckNotice =
        ServiceDoctor.recheckNotice(doctorLastCheckMs, System.currentTimeMillis());
    if (!doctorRecheckNotice.isEmpty()) Views.caption(card, doctorRecheckNotice);
    // v0.1.18 self-found (Shizuku+ / DKMA Monster guided wizard): the first row that still needs you.
    // v0.1.19: tapping the line opens the exact ADB / OS action hint for that row.
    final ServiceDoctor.Check doctorNext = ServiceDoctor.nextStep(rows);
    String doctorNextStep = ServiceDoctor.nextStepLine(rows);
    if (doctorNext != null && !doctorNextStep.isEmpty()) {
      LinearLayout nextRow = new LinearLayout(this);
      nextRow.setOrientation(LinearLayout.HORIZONTAL);
      nextRow.setGravity(Gravity.CENTER_VERTICAL);
      nextRow.setClickable(true);
      nextRow.setFocusable(true);
      nextRow.setContentDescription(Lang.f("doctor_hint_open_desc", doctorNextStep));
      TextView nextText = Views.caption(nextRow, doctorNextStep);
      nextText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
      nextRow.addView(
          Views.iconButton(
              this,
              R.drawable.op_ic_expand_more,
              Lang.f("doctor_hint_open_desc", doctorNextStep),
              () -> showDoctorHintDialog(doctorNext)));
      nextRow.setOnClickListener(v -> showDoctorHintDialog(doctorNext));
      card.addView(nextRow, new LinearLayout.LayoutParams(-1, -2));
    }
    Views.caption(card, Lang.t("doctor_legend"));
    // v0.2.0: compact 전체 / 조치 필요 chips so a long seven-row checklist can be narrowed to the
    // rows that still need the user. Shown once the list reaches ServiceDoctor.FILTER_MIN_ROWS.
    final int doctorAttention = ServiceDoctor.attentionCount(rows);
    if (rows.size() >= ServiceDoctor.FILTER_MIN_ROWS) {
      LinearLayout filterRow = pairRow(card);
      Button allChip =
          doctorOnlyAttention
              ? Views.button(
                  filterRow, ServiceDoctor.filterAllLabel(rows.size()), () -> setDoctorFilter(false))
              : Views.primaryButton(
                  filterRow,
                  "✓ " + ServiceDoctor.filterAllLabel(rows.size()),
                  () -> setDoctorFilter(false));
      Views.chipState(allChip, Lang.t("doctor_filter_all_desc"), !doctorOnlyAttention);
      Button attnChip =
          doctorOnlyAttention
              ? Views.primaryButton(
                  filterRow,
                  "✓ " + ServiceDoctor.filterAttentionLabel(doctorAttention),
                  () -> setDoctorFilter(true))
              : Views.button(
                  filterRow,
                  ServiceDoctor.filterAttentionLabel(doctorAttention),
                  () -> setDoctorFilter(true));
      Views.chipState(attnChip, Lang.t("doctor_filter_attention_desc"), doctorOnlyAttention);
    }
    List<ServiceDoctor.Check> doctorVisible = ServiceDoctor.filterRows(rows, doctorOnlyAttention);
    if (doctorVisible.isEmpty()) {
      Views.callout(
          card, Views.Tone.SUCCESS, Lang.t("doctor_state_ok"), Lang.t("doctor_filter_empty"));
    }
    for (int i = 0; i < doctorVisible.size(); i++) {
      if (i > 0) Views.divider(card);
      doctorRow(card, doctorVisible.get(i));
    }
    // v0.2.0: one-sheet ADB script — detected manual items + tracked-app keep-alive + read
    // checks, in the chosen CMD / PowerShell / Shell syntax. Copy only; never runs a command.
    Views.divider(card);
    final AdbDoctor.FullScript doctorFull =
        AdbDoctor.fullScript(doctorInputs(), trackedInstalledPackages(), adbShellKind);
    Views.subheading(card, Lang.t("adb_full_title"));
    Views.caption(
        card,
        doctorFull.onlyChecks()
            ? Lang.t("adb_full_empty")
            : Lang.f("adb_full_caption", doctorFull.manualAdbItems, doctorFull.trackedApps));
    // v1.0.1 (성욱님 피드백 #17126): the bottom actions are one balanced 2 × 2 grid — equal-width
    // buttons in two pairRows (ADB 스크립트 · 스크립트 복사 / 다시 확인 · 진단 요약 복사). Every
    // label is short enough to stay on one line at 360 dp / 1.15× in all six languages (the
    // labels were measured with UiMetrics.textWidthDp ≤ pairButtonTextBudgetDp(360)).
    LinearLayout doctorGrid1 = pairRow(card);
    Button scriptBtn = gridButton(doctorGrid1, Lang.t("doctor_grid_script"), () -> showFullAdbScriptDialog());
    scriptBtn.setContentDescription(Lang.t("adb_full_title"));
    gridCopyButton(
        doctorGrid1,
        Lang.t("doctor_grid_script_copy"),
        doctorFull.text,
        Lang.t("adb_full_copied"));
    LinearLayout doctorGrid2 = pairRow(card);
    Button recheck =
        gridButton(doctorGrid2, Lang.t("doctor_grid_recheck"), this::onRefreshClick);
    recheck.setContentDescription(Lang.t("refresh_desc"));
    boolean enabled = !guardBusy && !syncBusy && !guardLoading;
    recheck.setEnabled(enabled);
    recheck.setAlpha(enabled ? 1f : 0.45f);
    // v0.1.16: one-tap copy of the 7-row verdict + detected OEM name (no personal data).
    gridCopyButton(
        doctorGrid2,
        Lang.t("doctor_grid_summary"),
        ServiceDoctor.summaryReport(doctorInputs()),
        Lang.t("doctor_copied"));
  }

  /**
   * v1.0.1: one cell of the Service Doctor 2 × 2 action grid — same tonal style, same weight in
   * every cell, single line, 48 dp touch height. v1.0.2: {@link Views#actions} and the shared
   * button helpers now give every button in a horizontal row this equal-weight cell on every
   * screen width, so the grid no longer needs its own LayoutParams override.
   */
  private Button gridButton(LinearLayout row, String label, Runnable action) {
    Button b = Views.button(row, label, action);
    b.setSingleLine(true);
    b.setEllipsize(TextUtils.TruncateAt.END);
    return b;
  }

  /** v1.0.1: the copy-button twin of {@link #gridButton} (flips to "✓ 복사됨" on success). */
  private Button gridCopyButton(LinearLayout row, String label, String text, String toastMessage) {
    final Button[] holder = new Button[1];
    Button b =
        Views.button(
            row, label, () -> copyFromButton(holder[0], text, toastMessage));
    holder[0] = b;
    b.setSingleLine(true);
    b.setEllipsize(TextUtils.TruncateAt.END);
    return b;
  }

  /**
   * v0.1.15: one Service Doctor row — symbol + title + detail + state pill + optional ? help.
   * v0.1.19: tapping the row opens the same exact ADB / OS hint dialog as the "먼저 할 일" line,
   * and a row that has something to run shows a compact "조치 명령 복사" text link for one-tap copy.
   */
  private void doctorRow(LinearLayout card, final ServiceDoctor.Check c) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(8), 0, dp(8));
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(v -> showDoctorHintDialog(c));
    TextView sym = new TextView(this);
    sym.setText(ServiceDoctor.symbol(c.state));
    Views.textSize(sym, Views.TITLE);
    sym.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    sym.setTextColor(Views.levelColor(this, ServiceDoctor.level(c.state)));
    sym.setGravity(Gravity.CENTER);
    row.addView(sym, new LinearLayout.LayoutParams(dp(26), -2));

    LinearLayout words = new LinearLayout(this);
    words.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
    wp.setMargins(0, 0, dp(c.helpTerm != null ? 4 : 0), 0);
    row.addView(words, wp);

    TextView name = new TextView(this);
    name.setText(Lang.t(c.titleKey));
    Views.textSize(name, Views.BODY);
    name.setTypeface(Views.medium());
    name.setTextColor(ink(R.color.op_text));
    name.setSingleLine(false);
    name.setMaxLines(2);
    words.addView(name);

    TextView detail = new TextView(this);
    detail.setText(c.detail);
    Views.textSize(detail, Views.CAPTION);
    detail.setTextColor(ink(R.color.op_text_secondary));
    detail.setLineSpacing(0, 1.14f);
    detail.setPadding(0, dp(2), 0, 0);
    words.addView(detail);

    TextView pill =
        Views.levelPill(
            this, ServiceDoctor.level(c.state), Lang.t(ServiceDoctor.stateLabelKey(c.state)));
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
    plp.setMargins(0, dp(4), 0, 0);
    words.addView(pill, plp);

    // v1.0.19: one-tap copy of this row's exact fix — v1.0.1 copies the pure commands only
    // (ServiceDoctor.actionCommands), never the guidance sentence, and hides the link on a row
    // with no command (OEM row).
    final String rowCommands = ServiceDoctor.actionCommands(c, doctorInputs());
    if (ServiceDoctor.hintActionable(c, doctorInputs()) && !rowCommands.isEmpty()) {
      TextView quick = new TextView(this);
      quick.setText(Lang.t("doctor_row_copy_btn"));
      Views.textSize(quick, Views.CAPTION);
      quick.setTypeface(Views.medium());
      quick.setTextColor(ink(R.color.op_primary));
      quick.setPadding(0, dp(6), 0, dp(2));
      quick.setClickable(true);
      quick.setFocusable(true);
      quick.setContentDescription(Lang.f("doctor_row_copy_desc", Lang.t(c.titleKey)));
      quick.setOnClickListener(
          v -> copyText(rowCommands, Lang.f("doctor_row_copied", Lang.t(c.titleKey))));
      words.addView(quick);
    }

    if (c.helpTerm != null) {
      row.addView(
          Views.iconButton(
              this,
              R.drawable.op_ic_help,
              Glossary.helpDescription(c.helpTerm),
              () -> showGlossaryDialog(c.helpTerm)));
    }
    card.addView(row, new LinearLayout.LayoutParams(-1, -2));
  }

  /** v0.1.15: live readings for the Service Doctor card (never guesses: unknown stays unknown). */
  private ServiceDoctor.Inputs doctorInputs() {
    ServiceDoctor.Inputs in = new ServiceDoctor.Inputs();
    in.appVersion = versionLabel();
    in.adbGranted = PhantomGuard.hasWritePermission(this);
    PhantomProcess.State st = guardState;
    in.monitor = st != null ? st.monitor : PhantomGuard.readMonitorValue(this);
    in.maxPhantom = st != null ? st.maxPhantom : -1;
    in.sync = st != null ? st.sync : PhantomProcess.SYNC_UNKNOWN;
    in.rootCached = PhantomGuard.rootCached(this);
    in.rootProbed = PhantomGuard.rootProbed(this);
    in.batteryIgnoring = batteryIgnoring();
    in.bgAppOp = backgroundAppOp();
    in.standbyBucket = appStandbyBucket();
    in.oem = detectedOem();
    in.androidRelease = Build.VERSION.RELEASE;
    in.sdkInt = Build.VERSION.SDK_INT;
    // v0.1.19: the persisted [다시 확인] time and the chosen PC terminal for the hint commands.
    in.lastCheckMs = doctorLastCheckMs;
    in.adbShellKind = adbShellKind;
    // v1.0.4: the read-only fflag override property (getprop via shell) for the honest note.
    in.fflagOverride = PhantomGuard.cachedFflagOverride(this);
    return in;
  }

  /** v0.2.0: switches the Service Doctor checklist between 전체 and 조치 필요. */
  private void setDoctorFilter(boolean onlyAttention) {
    if (doctorOnlyAttention == onlyAttention) return;
    doctorOnlyAttention = onlyAttention;
    render();
  }

  /**
   * v0.2.0: tracked apps that are installed on this device right now, validated and de-duplicated
   * ({@link BatteryWhitelist#validPackages(List)}). Reuses the Notify tab's live snapshot when it
   * exists and falls back to a PackageManager check, so the Guard tab's full ADB script lists the
   * same apps as the Notify keep-alive block.
   */
  private List<String> trackedInstalledPackages() {
    List<String> installed = new ArrayList<>();
    for (String pkg : tracked) {
      TrackedRow snap = trackedRows == null ? null : trackedRows.get(pkg);
      if (snap != null) {
        if (snap.installed) installed.add(pkg);
        continue;
      }
      if (AppCatalog.isInstalled(this, pkg)) installed.add(pkg);
    }
    return BatteryWhitelist.validPackages(installed);
  }

  /**
   * v0.2.0: the one-sheet full ADB script — the Service Doctor {@code ! 수동 필요} fixes, the
   * installed tracked apps' keep-alive lines and the read-only check lines, in the chosen
   * CMD / PowerShell / Shell chip syntax. Opaque, capped at 85% height, with pinned [전체 복사]
   * and [닫기] buttons; choosing another terminal chip re-renders the page and reopens this
   * dialog with the new syntax. PadGuard only shows and copies the text — it never runs it.
   */
  private void showFullAdbScriptDialog() {
    if (isDestroyed() || isFinishing()) return;
    final ServiceDoctor.Inputs in = doctorInputs();
    final AdbDoctor.FullScript full =
        AdbDoctor.fullScript(in, trackedInstalledPackages(), adbShellKind);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("adb_full_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("adb_full_title")), R.color.op_text);
    Views.caption(box, Lang.t("adb_shell_label"));
    final AlertDialog[] holder = new AlertDialog[1];
    final int[] shellKinds = {
      PhantomProcess.SHELL_CMD, PhantomProcess.SHELL_POWERSHELL, PhantomProcess.SHELL_POSIX
    };
    final String[] shellLabels = {
      Lang.t("adb_shell_cmd"), Lang.t("adb_shell_powershell"), Lang.t("adb_shell_posix")
    };
    LinearLayout chipRow = Views.actions(box);
    for (int i = 0; i < shellKinds.length; i++) {
      final int kind = shellKinds[i];
      boolean selected = adbShellKind == kind;
      Runnable pick =
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            chooseAdbShellKind(kind);
            showFullAdbScriptDialog();
          };
      Button chip =
          selected
              ? Views.primaryButton(chipRow, shellLabels[i], pick)
              : Views.button(chipRow, shellLabels[i], pick);
      Views.chipState(chip, shellLabels[i] + " · " + Lang.t("adb_shell_label"), selected);
    }
    Views.caption(
        box,
        full.onlyChecks()
            ? Lang.t("adb_full_empty")
            : Lang.f("adb_full_caption", full.manualAdbItems, full.trackedApps));
    TextView out = Views.output(box, full.text);
    dialogOutput(out);
    dialogText(Views.caption(box, Lang.t("adb_full_note")), R.color.op_text_muted);
    if (full.manualOtherItems > 0) {
      dialogText(
          Views.caption(box, Lang.f("adb_full_manual_note", full.manualOtherItems)),
          R.color.op_text_muted);
    }
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("adb_full_copy_btn"),
        true,
        () -> copyText(full.text, Lang.t("adb_full_copied")));
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  // ---------------------------------------------------------------- v0.1.19 Service Doctor hint dialog

  /**
   * v0.1.19: opens the exact ADB / OS action hint for one checklist row — the same text the row's
   * "조치 명령 복사" link and the "먼저 할 일" line copy. The hint is plain selectable monospace
   * text; PadGuard never runs it. The dialog is opaque, capped at 85% height and keeps its [복사]
   * and [닫기] buttons pinned in the footer.
   */
  private void showDoctorHintDialog(final ServiceDoctor.Check c) {
    if (isDestroyed() || isFinishing() || c == null) return;
    final ServiceDoctor.Inputs in = doctorInputs();
    final String hint = ServiceDoctor.actionHint(c, in);
    // v1.0.1 (성욱님 피드백 #16976 · #16993 · #17011): the screen shows the full guidance text, but
    // the copy button copies the pure commands only (ServiceDoctor.actionCommands) — no prose.
    final String commands = ServiceDoctor.actionCommands(c, in);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("doctor_overline")), R.color.op_primary);
    dialogText(Views.title(box, c.titleKey == null ? "" : Lang.t(c.titleKey)), R.color.op_text);
    LinearLayout stateRow = new LinearLayout(this);
    stateRow.setOrientation(LinearLayout.HORIZONTAL);
    stateRow.setGravity(Gravity.CENTER_VERTICAL);
    stateRow.addView(
        Views.levelPill(
            this, ServiceDoctor.level(c.state), Lang.t(ServiceDoctor.stateLabelKey(c.state))));
    box.addView(stateRow, new LinearLayout.LayoutParams(-1, -2));
    if (c.detail != null && !c.detail.isEmpty()) {
      TextView detail = Views.caption(box, c.detail);
      detail.setLineSpacing(0, 1.2f);
      detail.setPadding(0, dp(6), 0, dp(2));
      dialogText(detail, R.color.op_text_secondary);
    }
    dialogText(Views.subheading(box, Lang.t("doctor_hint_title")), R.color.op_text);
    TextView out = Views.output(box, hint);
    dialogOutput(out);
    TextView cap = Views.caption(box, Lang.t("doctor_hint_caption"));
    cap.setLineSpacing(0, 1.2f);
    dialogText(cap, R.color.op_text_muted);
    dialogText(Views.caption(box, Lang.t("doctor_hint_copy_only")), R.color.op_text_muted);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    if (!commands.isEmpty()) {
      dialogButton(
          buttons,
          Lang.t("doctor_hint_copy_btn"),
          true,
          () -> copyText(commands, Lang.t("doctor_hint_copied")));
    }
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** PowerManager.isIgnoringBatteryOptimizations(PadGuard) — no extra permission needed. */
  private boolean batteryIgnoring() {
    try {
      android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
      return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    } catch (Throwable t) {
      return false;
    }
  }

  /** AppOpsManager mode of RUN_ANY_IN_BACKGROUND for PadGuard (API 29+ uses the safe getter). */
  private int backgroundAppOp() {
    try {
      android.app.AppOpsManager ops = getSystemService(android.app.AppOpsManager.class);
      if (ops == null) return ServiceDoctor.APPOP_UNKNOWN;
      String op = ServiceDoctor.OP_RUN_ANY_IN_BACKGROUND;
      int uid = android.os.Process.myUid();
      if (Build.VERSION.SDK_INT >= 29) {
        return ops.unsafeCheckOpNoThrow(op, uid, getPackageName());
      }
      @SuppressWarnings("deprecation")
      int mode = ops.checkOpNoThrow(op, uid, getPackageName());
      return mode;
    } catch (Throwable t) {
      return ServiceDoctor.APPOP_UNKNOWN;
    }
  }

  /** UsageStatsManager.getAppStandbyBucket() (API 28+) for PadGuard itself. */
  private int appStandbyBucket() {
    try {
      android.app.usage.UsageStatsManager usm =
          getSystemService(android.app.usage.UsageStatsManager.class);
      if (usm == null) return ServiceDoctor.BUCKET_UNKNOWN;
      return usm.getAppStandbyBucket();
    } catch (Throwable t) {
      return ServiceDoctor.BUCKET_UNKNOWN;
    }
  }

  /**
   * v0.2.4: RUN_ANY_IN_BACKGROUND app-op of another package for the protection score. Any
   * refusal (no uid, SecurityException, unsupported mode) returns {@link
   * ServiceDoctor#APPOP_UNKNOWN} — the score treats it as unreadable, never as a pass.
   */
  private int appOpFor(String pkg) {
    try {
      android.app.AppOpsManager ops = getSystemService(android.app.AppOpsManager.class);
      if (ops == null) return ServiceDoctor.APPOP_UNKNOWN;
      int uid = AppCatalog.uidOf(this, pkg);
      if (uid <= 0) return ServiceDoctor.APPOP_UNKNOWN;
      String op = ServiceDoctor.OP_RUN_ANY_IN_BACKGROUND;
      int mode;
      if (Build.VERSION.SDK_INT >= 29) {
        mode = ops.unsafeCheckOpNoThrow(op, uid, pkg);
      } else {
        @SuppressWarnings("deprecation")
        int legacy = ops.checkOpNoThrow(op, uid, pkg);
        mode = legacy;
      }
      if (mode == android.app.AppOpsManager.MODE_ERRORED) return ServiceDoctor.APPOP_UNKNOWN;
      return mode;
    } catch (Throwable t) {
      return ServiceDoctor.APPOP_UNKNOWN;
    }
  }

  /**
   * v0.2.4: App Standby buckets for the protection score. Android's public
   * UsageStatsManager exposes only the calling app's own bucket ({@code getAppStandbyBucket}) —
   * there is no permission-free multi-app list (and no new permission is added), so every other
   * package stays honestly {@link ServiceDoctor#BUCKET_UNKNOWN} and shows as {@code ?} in the
   * factor line, never as a pass. PadGuard's own bucket (if someone tracks PadGuard) is included.
   */
  private Map<String, Integer> readStandbyBuckets() {
    Map<String, Integer> out = new HashMap<>();
    try {
      int own = appStandbyBucket();
      if (ServiceDoctor.knownBucket(own)) out.put(getPackageName(), own);
    } catch (Throwable ignored) {
    }
    return out;
  }

  /**
   * v0.1.15: detects the OEM from Build.MANUFACTURER / BRAND plus the ColorOS / OxygenOS /
   * HyperOS / Funtouch build properties (read through reflection inside a try/catch — a
   * hidden-API refusal simply falls back to the manufacturer / brand check).
   */
  private String detectedOem() {
    StringBuilder props = new StringBuilder();
    try {
      Class<?> sp = Class.forName("android.os.SystemProperties");
      java.lang.reflect.Method get = sp.getMethod("get", String.class, String.class);
      String[] keys = {
        "ro.build.version.oplusrom",
        "ro.build.version.opporom",
        "ro.build.version.oxygenos",
        "ro.build.version.coloros",
        "ro.mi.os.version.name",
        "ro.miui.ui.version.name",
        "ro.vivo.os.version"
      };
      for (String k : keys) {
        Object v = get.invoke(null, k, "");
        if (v != null && !String.valueOf(v).isEmpty()) {
          props.append(k).append('=').append(v).append('\n');
        }
      }
    } catch (Throwable ignored) {
    }
    return OemGuide.detect(Build.MANUFACTURER, Build.BRAND, props.toString());
  }

  /**
   * v0.1.15: OEM auto-detect → three core settings guide (DKMA Monster / DontKillMyApp). The
   * three steps open the vendor screen (or the public battery-optimization list) and always end
   * on the App info fallback; PadGuard never changes these vendor toggles itself.
   */
  private void buildOemGuideCard(LinearLayout page) {
    final String oem = detectedOem();
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card,
        Lang.t("oem_overline"),
        Lang.t("oem_title"),
        Lang.f("oem_summary", Lang.t(OemGuide.nameKey(oem))));
    Views.caption(card, Lang.f("oem_rank", Lang.t(OemGuide.aggressionKey(oem))));
    // v0.1.18: the same one-line device environment as the Service Doctor card.
    Views.caption(card, OemGuide.deviceLine(oem, Build.VERSION.RELEASE, Build.VERSION.SDK_INT));
    // v0.2.3: the three OEM steps fold under "Show details".
    card = Views.disclosure(card, Lang.t("more_details"), "oem_guide_details", false);
    for (String step : OemGuide.STEPS) {
      Views.subheading(card, Lang.t(OemGuide.stepTitleKey(step)));
      Views.body(card, Lang.t(OemGuide.bodyKey(oem, step)));
      LinearLayout row = Views.actions(card);
      Views.button(row, Lang.t(OemGuide.stepButtonKey(step)), () -> openOemStep(oem, step));
    }
    Views.caption(card, Lang.t("oem_note"));
  }

  /** v0.1.15: tries one OEM guide step's safe intent chain; toasts when nothing opens. */
  private void openOemStep(String oem, String step) {
    List<OemGuide.Jump> plan = OemGuide.plan(oem, step);
    for (OemGuide.Jump jump : plan) {
      Intent intent;
      if (jump.explicitComponent()) {
        intent = new Intent();
        intent.setComponent(new ComponentName(jump.pkg, jump.cls));
      } else {
        intent = new Intent(jump.action);
        if (jump.dataUri != null) intent.setData(Uri.parse(jump.dataUri));
      }
      if (jump.fallback || jump.explicitComponent()) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      try {
        startActivity(intent);
        return;
      } catch (RuntimeException e) {
        // ActivityNotFoundException / SecurityException (non-exported vendor screen): try next.
      }
    }
    Toast.makeText(this, Lang.t("oem_open_failed"), Toast.LENGTH_LONG).show();
  }

  // ---------------------------------------------------------------- v0.1.15 glossary / What's New

  /** v0.1.15: compact in-app explanation dialog for one hard term (6 languages). */
  private void showGlossaryDialog(final String termId) {
    if (isDestroyed() || isFinishing()) return;
    if (!Glossary.valid(termId)) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("gloss_overline")), R.color.op_primary);
    TextView term = new TextView(this);
    term.setText(Glossary.term(termId));
    Views.textSize(term, UiMetrics.DIALOG_TITLE_SP);
    term.setTypeface(Typeface.MONOSPACE);
    dialogText(term, R.color.op_text);
    term.setLineSpacing(0, 1.15f);
    term.setPadding(0, 0, 0, dp(4));
    box.addView(term);
    TextView body = new TextView(this);
    body.setText(Lang.t(Glossary.descKey(termId)));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.2f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_close"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** v0.1.15: subheading with a compact ⓘ glossary button on the right (e.g. Athena). */
  private void subheadingWithHelp(LinearLayout card, String text, final String termId) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, dp(2));
    TextView t = new TextView(this);
    t.setText(text);
    Views.textSize(t, Views.HEADING - 2);
    t.setTypeface(Views.medium());
    t.setTextColor(ink(R.color.op_text));
    row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    row.addView(
        Views.iconButton(
            this,
            R.drawable.op_ic_help,
            Glossary.helpDescription(termId),
            () -> showGlossaryDialog(termId)));
    card.addView(row, new LinearLayout.LayoutParams(-1, -2));
  }

  /**
   * v0.1.15: stores the running version as last_seen_version. A fresh install records it
   * silently (no notice); an upgrade from an older version shows the one-line badge once until
   * it is dismissed or opened.
   */
  private void initWhatsNew(SharedPreferences p, boolean firstRun) {
    String cur = AppUpdater.normalizeVersion(versionLabel());
    if (cur.isEmpty()) {
      whatsNewVisible = false;
      return;
    }
    String seen = AppUpdater.normalizeVersion(prefStr(p, P_LAST_SEEN_VERSION, ""));
    if (firstRun) {
      p.edit().putString(P_LAST_SEEN_VERSION, cur).apply();
      whatsNewVisible = false;
      return;
    }
    if (seen.equals(cur)) {
      whatsNewVisible = false;
      return;
    }
    // Upgrade from an older build (or a build that did not store the key yet): show once.
    if (seen.isEmpty() || AppUpdater.isNewer(seen, cur)) {
      whatsNewVisible = true;
      return;
    }
    // A newer version was stored before (downgrade): remember this one silently.
    p.edit().putString(P_LAST_SEEN_VERSION, cur).apply();
    whatsNewVisible = false;
  }

  /** v0.1.15: marks the current version as seen (the notice never shows again for it). */
  private void markWhatsNewSeen() {
    String cur = AppUpdater.normalizeVersion(versionLabel());
    if (!cur.isEmpty()) {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_LAST_SEEN_VERSION, cur)
          .apply();
    }
    whatsNewVisible = false;
  }

  private void dismissWhatsNew() {
    markWhatsNewSeen();
    render();
  }

  /**
   * v0.1.15: one-line dismissible "vX.Y.Z 새 기능 보기" notice at the top of the Guard tab
   * (Shizuku+ What's New). Tapping opens the highlights dialog; X dismisses.
   */
  private void buildWhatsNewBadge(LinearLayout page) {
    if (!whatsNewVisible) return;
    final String label = Lang.f("whatsnew_badge", versionLabel());
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setClickable(true);
    row.setFocusable(true);
    // v0.1.16 audit: no contentDescription on the clickable row — a ViewGroup description makes
    // TalkBack treat the row as one leaf and skip the X (dismiss) button inside it. The label
    // TextView already supplies the row's text, so both the row and the X stay separate nodes.
    int fg = ink(R.color.op_on_primary_container);
    row.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf((fg & 0x00ffffff) | 0x33000000),
            Views.rounded(this, ink(R.color.op_primary_container), 14),
            null));
    row.setPadding(dp(14), dp(6), dp(2), dp(6));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.setMargins(0, 0, 0, dp(12));
    page.addView(row, lp);
    TextView text = new TextView(this);
    text.setText(label);
    Views.textSize(text, UiMetrics.BUTTON_TEXT_SP);
    text.setTypeface(Views.medium());
    text.setTextColor(fg);
    text.setSingleLine(true);
    text.setEllipsize(TextUtils.TruncateAt.END);
    row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
    row.addView(
        Views.iconButton(
            this, R.drawable.op_ic_close, Lang.t("whatsnew_dismiss"), this::dismissWhatsNew));
    row.setOnClickListener(v -> showWhatsNewDialog());
  }

  /** v0.1.15: the one-time What's New highlights dialog. Closing it marks the version seen. */
  private void showWhatsNewDialog() {
    if (isDestroyed() || isFinishing()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("whatsnew_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.f("whatsnew_title", versionLabel())), R.color.op_text);
    for (String key : WHATS_NEW_KEYS) {
      TextView line = new TextView(this);
      line.setText("• " + Lang.t(key));
      Views.textSize(line, UiMetrics.DIALOG_BODY_SP);
      dialogText(line, R.color.op_text_secondary);
      line.setLineSpacing(0, 1.2f);
      line.setPadding(0, dp(3), 0, dp(3));
      box.addView(line);
    }
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_close"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          markWhatsNewSeen();
          render();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.1.14: state-change alert banner inside the status card. One-line warning badge + a close
   * (X) button, the last-confirmed → now line with its reason, the mode note that is accurate for
   * what PadGuard can do right now (ADB-only vs su vs no permission), and two one-tap actions:
   * [다시 적용] (the normal verified toggle back to the old verdict) and [명령 복사] (the PC ADB
   * command for the same direction, in the right shape for the change method).
   */
  private void buildGuardDriftBlock(LinearLayout card, final GuardHistory.Drift d) {
    boolean adbOk = PhantomGuard.hasWritePermission(this);
    boolean rootOk = PhantomGuard.rootCached(this) || PhantomGuard.shizukuUsable(this);
    LinearLayout block = new LinearLayout(this);
    block.setOrientation(LinearLayout.VERTICAL);
    block.setPadding(0, dp(10), 0, dp(2));
    LinearLayout head = new LinearLayout(this);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(Gravity.CENTER_VERTICAL);
    TextView badge = Views.levelPill(this, Readiness.Level.WARN, Lang.t(GuardHistory.badgeKey(d)));
    // Weight 1 so a long badge in Russian / Thai ellipsizes instead of pushing the X out.
    head.addView(badge, new LinearLayout.LayoutParams(0, -2, 1f));
    ImageButton dismiss =
        Views.iconButton(
            this, R.drawable.op_ic_close, Lang.t("drift_btn_dismiss"), this::dismissDriftBanner);
    head.addView(dismiss);
    block.addView(head, new LinearLayout.LayoutParams(-1, -2));

    TextView body = new TextView(this);
    body.setText(
        Lang.f(
                "drift_body_changed",
                CheckStamp.dateClock(d.knownAtMs),
                Lang.t(PhantomProcess.stateLabelKey(d.fromVerdict)),
                Lang.t(PhantomProcess.stateLabelKey(d.toVerdict)))
            + "\n"
            + Lang.t(GuardHistory.reasonKey(d)));
    Views.textSize(body, Views.BODY);
    body.setTextColor(ink(R.color.op_text_secondary));
    body.setLineSpacing(0, 1.22f);
    body.setPadding(0, dp(8), 0, 0);
    block.addView(body);
    Views.caption(block, Lang.t(GuardHistory.noteKey(d, adbOk, rootOk)));

    final int target = GuardHistory.reapplyLift(d);
    if (target != 0) {
      LinearLayout row = Views.actions(block);
      Button reapply =
          Views.primaryButton(row, Lang.t("drift_btn_reapply"), this::onDriftReapplyClick);
      boolean enabled = !guardBusy && !syncBusy && !guardLoading;
      reapply.setEnabled(enabled);
      reapply.setAlpha(enabled ? 1f : 0.45f);
      copyButton(
          row,
          Lang.t("drift_btn_copy"),
          GuardHistory.reapplyCommand(d, rootOk),
          Lang.t("drift_copied"));
    }
    card.addView(block);
  }

  /** v0.1.14: re-applies the last known verdict with the normal verified toggle. */
  private void onDriftReapplyClick() {
    if (drift == null || guardBusy || syncBusy || guardLoading) return;
    int target = GuardHistory.reapplyLift(drift);
    if (target == 0) return;
    if (!PhantomGuard.capable(this)) {
      showPermissionDialog();
      return;
    }
    runToggle(target == 1);
  }

  /** v0.1.14: hides the state-change banner without changing the setting. */
  private void dismissDriftBanner() {
    PhantomGuard.dismissDrift(this);
    reloadGuardHistory();
    render();
  }

  /**
   * v0.1.14: local change history card (numbers only, this device only): the latest user toggles
   * (app / Quick Settings tile), DeviceConfig sync changes and changes PadGuard detected. Lists
   * the newest {@link #HISTORY_VISIBLE} entries and offers a confirm-guarded clear button.
   */
  private void buildGuardHistoryCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(card, Lang.t("hist_overline"), Lang.t("hist_title"), Lang.t("hist_summary"));
    card = Views.disclosure(card, Lang.t("more_details"), "guard_hist_details", false);
    List<GuardHistory.Entry> log = PhantomGuard.history(this);
    if (log.isEmpty()) {
      Views.caption(card, Lang.t("hist_empty"));
      return;
    }
    final int shown = Math.min(log.size(), HISTORY_VISIBLE);
    for (int i = 0; i < shown; i++) {
      GuardHistory.Entry e = log.get(i);
      TextView row = new TextView(this);
      row.setText(
          CheckStamp.dateClock(e.atMs)
              + " · "
              + Lang.t(GuardHistory.kindLabelKey(e.kind))
              + "\n"
              + GuardHistory.describeEntry(e));
      Views.textSize(row, Views.CAPTION + 1);
      row.setTextColor(ink(R.color.op_text_secondary));
      row.setLineSpacing(0, 1.16f);
      row.setPadding(0, dp(6), 0, dp(2));
      card.addView(row);
    }
    if (log.size() > shown) {
      Views.caption(card, Lang.f("hist_more", shown, GuardHistory.MAX_ENTRIES));
    }
    Views.divider(card);
    LinearLayout clearRow = Views.actions(card);
    Views.button(clearRow, Lang.t("hist_btn_clear"), this::showClearHistoryDialog);
  }

  /** v0.1.14: confirm before clearing the local change log (the known state stays). */
  private void showClearHistoryDialog() {
    if (isDestroyed() || isFinishing()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("hist_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("hist_clear_title")), R.color.op_text);
    // v0.1.19: say exactly how many stored entries this confirmation removes.
    int histCount = PhantomGuard.history(this).size();
    TextView body = new TextView(this);
    body.setText(
        histCount > 0
            ? Lang.f("hist_clear_body_count", histCount)
            : Lang.t("hist_clear_body"));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("hist_clear_ok"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          PhantomGuard.clearHistory(this);
          Toast.makeText(this, Lang.t("hist_cleared"), Toast.LENGTH_SHORT).show();
          render();
        });
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** v0.1.14: switches the ADB verify command format between CMD / PowerShell / Shell. */
  private void chooseAdbShellKind(int kind) {
    int next = PhantomProcess.normalizeShell(kind);
    if (next == adbShellKind) return;
    adbShellKind = next;
    PhantomGuard.setAdbShellKind(this, next);
    render();
  }

  /** One label/value detail block (label above the value so long keys never clip on narrow screens). */
  private void guardDetailBlock(
      LinearLayout card, String label, String value, int valueColorRes, boolean monoKey) {
    guardDetailBlock(card, label, value, valueColorRes, monoKey, null);
  }

  /**
   * v0.1.15: same block with a compact ⓘ glossary button beside the label for the hard terms
   * (settings_enable_monitor_phantom_procs, max_phantom_processes=32, device_config,
   * WRITE_SECURE_SETTINGS).
   */
  private void guardDetailBlock(
      LinearLayout card,
      String label,
      String value,
      int valueColorRes,
      boolean monoKey,
      final String helpTerm) {
    LinearLayout block = new LinearLayout(this);
    block.setOrientation(LinearLayout.VERTICAL);
    block.setPadding(0, dp(7), 0, dp(7));
    TextView l = new TextView(this);
    l.setText(label);
    Views.textSize(l, monoKey ? Views.LABEL : Views.CAPTION);
    l.setTypeface(monoKey ? Typeface.MONOSPACE : Typeface.create("sans-serif", Typeface.NORMAL));
    l.setTextColor(ink(R.color.op_text_muted));
    l.setLineSpacing(0, 1.12f);
    if (helpTerm == null) {
      block.addView(l);
    } else {
      LinearLayout head = new LinearLayout(this);
      head.setOrientation(LinearLayout.HORIZONTAL);
      head.setGravity(Gravity.CENTER_VERTICAL);
      head.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
      head.addView(
          Views.iconButton(
              this,
              R.drawable.op_ic_help,
              Glossary.helpDescription(helpTerm),
              () -> showGlossaryDialog(helpTerm)));
      block.addView(head, new LinearLayout.LayoutParams(-1, -2));
    }
    TextView v = new TextView(this);
    v.setText(value);
    Views.textSize(v, Views.BODY);
    v.setTypeface(Views.medium());
    v.setTextColor(ink(valueColorRes));
    v.setPadding(0, dp(3), 0, 0);
    block.addView(v);
    card.addView(block, new LinearLayout.LayoutParams(-1, -2));
  }

  private void buildGuardStatusCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("guard_overline"), Lang.t("guard_status_title"), Lang.t("guard_status_summary"));

    PhantomProcess.State st = guardState;
    boolean loading = st == null && guardLoading;
    int verdict = st == null ? PhantomProcess.VERDICT_UNKNOWN : st.verdict;
    Readiness.Level level =
        verdict == PhantomProcess.VERDICT_LIFTED
            ? Readiness.Level.OK
            : verdict == PhantomProcess.VERDICT_RESTRICTED
                ? Readiness.Level.INFO
                : Readiness.Level.WARN;
    LinearLayout pillWrap = new LinearLayout(this);
    pillWrap.setOrientation(LinearLayout.HORIZONTAL);
    pillWrap.addView(
        Views.levelPill(
            this,
            level,
            loading ? Lang.t("pill_unknown") : Lang.t(PhantomProcess.stateLabelKey(verdict))));
    card.addView(pillWrap);

    String desc;
    if (loading) desc = Lang.t("status_loading");
    else if (verdict == PhantomProcess.VERDICT_LIFTED) desc = Lang.t("guard_state_lifted_desc");
    else if (verdict == PhantomProcess.VERDICT_RESTRICTED) desc = Lang.t("guard_state_restricted_desc");
    else desc = Lang.t("guard_state_unknown_desc");
    TextView d = new TextView(this);
    d.setText(desc);
    Views.textSize(d, Views.BODY);
    d.setTextColor(ink(R.color.op_text_secondary));
    d.setLineSpacing(0, 1.22f);
    d.setPadding(0, dp(12), 0, dp(2));
    card.addView(d);
    // v0.1.2: when the verdict above was last read (kept across rotation; hidden until a read succeeds).
    if (lastGuardCheckMs > 0) {
      Views.caption(card, Lang.f("guard_checked_at", CheckStamp.clock(lastGuardCheckMs)));
    }
    // v0.1.14: the last state the user confirmed/set — the baseline every fresh read is compared
    // against for change detection after a reboot or a Play services sync.
    if (lastKnown != null && lastChangedAt > 0) {
      Views.caption(
          card,
          Lang.f(
              "guard_last_known",
              CheckStamp.dateClock(lastChangedAt),
              Lang.t(PhantomProcess.stateLabelKey(lastKnown.verdict))));
    }
    // v0.1.14: the state differs from the last known one — one-line warning badge with a
    // one-tap re-apply and the exact ADB command for the current change method.
    if (drift != null && st != null) {
      buildGuardDriftBlock(card, drift);
    }

    if (st != null) {
      // v0.1.1: one-line quick-action badge (can PadGuard act now? what is the one tap to fix it?)
      quickActionRow(card, st);
      Views.divider(card);
      String monVal;
      int monColor;
      if (st.monitor == 0) {
        monVal = Lang.t("guard_val_off");
        monColor = R.color.op_success;
      } else if (st.monitor == 1) {
        monVal = Lang.t("guard_val_on");
        monColor = R.color.op_warning;
      } else {
        monVal = Lang.t("guard_val_unset");
        monColor = R.color.op_text_secondary;
      }
      guardDetailBlock(
          card, Lang.t("guard_detail_settings"), monVal, monColor, true, Glossary.MONITOR);
      // v1.0.1: the Global switch (0) alone does not prove a lift — without su / Shizuku the real
      // ActivityManager value cannot be read, so say so right under the switch.
      if (PhantomProcess.settingOnlyUnverified(st.monitor, st.effectiveMax)) {
        Views.caption(card, Lang.t("guard_note_setting_only"));
      }

      String maxVal;
      int maxColor;
      if (st.maxPhantom < 0) {
        maxVal = Lang.t("guard_val_max_unknown_shizuku");
        maxColor = R.color.op_text_secondary;
      } else if (st.maxPhantom >= PhantomProcess.UNLIMITED_THRESHOLD) {
        maxVal = Lang.f("guard_val_unlimited", st.maxPhantom);
        maxColor = R.color.op_success;
      } else if (st.maxPhantom == PhantomProcess.DEFAULT_MAX) {
        maxVal = Lang.f("guard_val_limit", st.maxPhantom);
        maxColor = R.color.op_warning;
      } else if (st.maxPhantom > PhantomProcess.DEFAULT_MAX) {
        maxVal = Lang.f("guard_val_max_custom", st.maxPhantom);
        maxColor = R.color.op_primary;
      } else {
        maxVal = Lang.f("guard_val_limit", st.maxPhantom);
        maxColor = R.color.op_warning;
      }
      guardDetailBlock(card, Lang.t("guard_detail_max"), maxVal, maxColor, true, Glossary.MAX32);

      // v1.0.1: third, separate row — what ActivityManager is really enforcing
      // (dumpsys activity settings → max_phantom_processes=…). Unknown stays unknown.
      String effVal;
      int effColor;
      if (st.effectiveMax < 0) {
        effVal = Lang.t("guard_val_effective_unknown");
        effColor = R.color.op_text_secondary;
      } else if (st.effectiveMax >= PhantomProcess.UNLIMITED_THRESHOLD) {
        effVal = Lang.f("guard_val_effective_unlimited", String.valueOf(st.effectiveMax));
        effColor = R.color.op_success;
      } else {
        effVal = Lang.f("guard_val_effective_limit", String.valueOf(st.effectiveMax));
        effColor = R.color.op_warning;
      }
      guardDetailBlock(
          card, Lang.t("guard_detail_effective"), effVal, effColor, true, Glossary.MAX32);
      if (PhantomProcess.overrideNotApplied(st.maxPhantom, st.effectiveMax)) {
        Views.caption(
            card,
            Lang.f(
                "guard_note_override_not_applied",
                String.valueOf(st.maxPhantom),
                String.valueOf(st.effectiveMax)));
      } else if (st.monitor == 0
          && st.effectiveKnown()
          && st.effectiveMax < PhantomProcess.UNLIMITED_THRESHOLD) {
        Views.caption(
            card, Lang.f("guard_note_setting_ineffective", String.valueOf(st.effectiveMax)));
      }

      boolean adbOk = PhantomGuard.hasWritePermission(this);
      boolean rootOk = PhantomGuard.rootCached(this);
      boolean shizukuOk = PhantomGuard.shizukuUsable(this);
      boolean shellOk = rootOk || shizukuOk;
      // v0.1.9: in ADB mode PadGuard only toggles settings_enable_monitor_phantom_procs, so the
      // dumpsys max_phantom_processes value may stay 32 — say so right under the value.
      if (PhantomProcess.settingOnlyExplanation(adbOk, shellOk, st)) {
        Views.caption(card, Lang.t("guard_note_max32"));
      }
      String methodVal;
      int methodColor;
      if (adbOk || rootOk || shizukuOk) {
        StringBuilder methods = new StringBuilder();
        if (adbOk) methods.append(Lang.t("guard_method_adb"));
        if (rootOk) {
          if (methods.length() > 0) methods.append(" + ");
          methods.append(Lang.t("guard_method_root"));
        }
        if (shizukuOk) {
          if (methods.length() > 0) methods.append(" + ");
          methods.append(Lang.t("guard_method_shizuku"));
        }
        methodVal = methods.toString();
        methodColor = R.color.op_success;
      } else {
        methodVal = Lang.t("guard_method_none");
        methodColor = R.color.op_text_secondary;
      }
      guardDetailBlock(card, Lang.t("guard_detail_method"), methodVal, methodColor, false, Glossary.WSS);
      Views.caption(card, Lang.t("guard_note_both"));
      // v1.1.9: one line under "WRITE_SECURE_SETTINGS (ADB)" — setup is complete; the
      // unconfirmed Athena/DeviceConfig rows are shell-only reference values, nothing left to type.
      final String readyNoteKey = PhantomProcess.methodReadyNoteKey(adbOk, shellOk);
      if (readyNoteKey != null) {
        Views.caption(card, Lang.t(readyNoteKey));
      }

      // v0.0.2: DeviceConfig sync mode (device_config get_sync_disabled_for_tests)
      String syncVal = Lang.t(PhantomProcess.syncLabelKey(st.sync));
      int syncColor;
      if (st.sync == PhantomProcess.SYNC_PERSISTENT || st.sync == PhantomProcess.SYNC_LEGACY_ON) {
        syncColor = R.color.op_success;
      } else if (st.sync == PhantomProcess.SYNC_UNTIL_REBOOT) {
        syncColor = R.color.op_primary;
      } else if (st.sync == PhantomProcess.SYNC_NONE) {
        syncColor = R.color.op_warning;
      } else {
        syncColor = R.color.op_text_secondary;
      }
      guardDetailBlock(card, Lang.t("guard_detail_sync"), syncVal, syncColor, true, Glossary.DEVICE_CONFIG);
      Views.caption(card, Lang.t("guard_sync_note"));
      if (PhantomProcess.partialLiftOnly(st)) {
        Views.caption(card, Lang.t("guard_note_partial"));
      }
      if (PhantomProcess.syncAtRisk(st)) {
        Views.callout(
            card,
            Views.Tone.WARNING,
            Lang.t("guard_sync_reset_title"),
            Lang.t("guard_sync_reset_body"));
      }
      if (syncBusy) busyRow(card, Lang.t("guard_btn_working"));
      boolean canSync = PhantomGuard.shellUsable(this) && !guardBusy && !syncBusy && !guardLoading;
      LinearLayout syncRow = Views.actions(card);
      Button syncBtn =
          Views.button(
              syncRow,
              Lang.t(
                  PhantomProcess.syncActive(st.sync)
                      ? "guard_sync_btn_restore"
                      : "guard_sync_btn_persist"),
              this::onSyncButtonClick);
      syncBtn.setEnabled(canSync);
      syncBtn.setAlpha(canSync ? 1f : 0.45f);
      if (!PhantomGuard.shellUsable(this) && !guardLoading) {
        Views.caption(card, Lang.t("guard_sync_need_shell"));
      }

      // v0.0.2: 1-tap diagnostic copy / share
      LinearLayout diagRow = pairRow(card);
      Views.button(diagRow, Lang.t("diag_btn_copy"), this::copyDiagnostic);
      Views.button(diagRow, Lang.t("diag_btn_share"), this::shareDiagnostic);
      Views.caption(card, Lang.t("diag_caption"));
    }
    if (guardError != null) {
      Views.callout(card, Views.Tone.DANGER, Lang.t("status_read_failed"), guardError);
    }
  }

  /**
   * v0.1.1: the Guard status card's quick-action badge. One line answers "can PadGuard act right
   * now, and what do I do if not?" from the live permission/root flags and the verdict: a full
   * width level pill naming the capability (ADB + su / ADB / su / permission needed) or an
   * unreadable state, plus — only when something needs doing — one tap that goes straight to the
   * fix (the permission dialog with the copyable ADB grant command, or a re-check). When
   * everything is ready the toggle card below is already the next step, so no extra button.
   */
  private void quickActionRow(LinearLayout card, PhantomProcess.State st) {
    boolean adbOk = PhantomGuard.hasWritePermission(this);
    boolean rootOk = PhantomGuard.rootCached(this);
    boolean shizukuOk = PhantomGuard.shizukuUsable(this);
    final int qa = QuickAction.state(adbOk, rootOk, shizukuOk, st.verdict);
    LinearLayout block = new LinearLayout(this);
    block.setOrientation(LinearLayout.VERTICAL);
    block.setPadding(0, dp(12), 0, 0);
    block.addView(
        Views.levelPill(this, QuickAction.level(qa), Lang.t(QuickAction.badgeKey(qa))),
        new LinearLayout.LayoutParams(-1, -2));
    final String btnKey = QuickAction.buttonKey(qa);
    if (btnKey != null) {
      int btn = QuickAction.button(qa);
      LinearLayout row = Views.actions(block);
      View b =
          Views.tonalTextButton(
              this,
              Lang.t(btnKey),
              btn == QuickAction.BUTTON_PERMISSION
                  ? R.drawable.op_ic_info
                  : R.drawable.op_ic_refresh,
              Lang.t(btnKey),
              btn == QuickAction.BUTTON_PERMISSION ? this::showPermissionDialog : this::onRefreshClick);
      boolean enabled =
          btn == QuickAction.BUTTON_PERMISSION || (!guardBusy && !syncBusy && !guardLoading);
      b.setEnabled(enabled);
      b.setAlpha(enabled ? 1f : 0.45f);
      row.addView(b);
    }
    card.addView(block);
  }

  private void buildGuardToggleCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("guard_toggle_overline"), Lang.t("guard_toggle_title"), Lang.t("guard_toggle_summary"));

    int verdict = guardState == null ? PhantomProcess.VERDICT_UNKNOWN : guardState.verdict;
    boolean lifted = verdict == PhantomProcess.VERDICT_LIFTED;
    if (guardBusy) busyRow(card, Lang.t("guard_btn_working"));
    if (guardNotice != null) {
      Views.callout(card, Views.Tone.SUCCESS, Lang.t("done_title"), guardNotice);
    }
    if (guardProblem != null) {
      Views.callout(card, Views.Tone.DANGER, Lang.t("problem_title"), guardProblem);
    }

    LinearLayout row = Views.actions(card);
    Button toggleBtn =
        Views.primaryButton(
            row,
            Lang.t(guardBusy ? "guard_btn_working" : (lifted ? "guard_btn_restrict" : "guard_btn_lift")),
            this::onToggleClick);
    boolean enabled = !guardBusy && !syncBusy && guardState != null;
    toggleBtn.setEnabled(enabled);
    toggleBtn.setAlpha(enabled ? 1f : 0.45f);

    if (!PhantomGuard.capable(this) && guardState != null && !guardLoading) {
      Views.callout(
          card,
          Views.Tone.WARNING,
          Lang.t("guard_dialog_perm_title"),
          Lang.t("guard_perm_needed_short"));
    }
    Views.caption(card, Lang.t("guard_toggle_tip"));
  }

  private void buildGuardPermissionCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("guard_perm_overline"), Lang.t("guard_perm_title"), Lang.t("guard_perm_summary"));

    boolean adbOk = PhantomGuard.hasWritePermission(this);
    boolean rootOk = PhantomGuard.rootCached(this);
    pillRow(
        card,
        Lang.t("guard_perm_adb"),
        Lang.t(adbOk ? "pill_granted" : "pill_needed"),
        adbOk ? Readiness.Level.OK : Readiness.Level.WARN);
    pillRow(
        card,
        Lang.t("guard_perm_root"),
        Lang.t(guardLoading ? "pill_unknown" : rootOk ? "pill_root_ok" : "pill_root_no"),
        guardLoading ? Readiness.Level.INFO : rootOk ? Readiness.Level.OK : Readiness.Level.INFO);
    // v1.0.1: optional Shizuku (adb shell identity, no root) — its own pill, status and button.
    buildShizukuBlock(card);
    // v1.0.1 (ChatGPT link #2): settings get only reads; settings put changes the switch; the
    // getprop fflag override is a separate reference value.
    Views.subheading(card, Lang.t("guard_monitor_guide_title"));
    Views.caption(card, Lang.t("guard_monitor_guide_body"));
    Views.caption(card, Lang.t("guard_monitor_prop_note"));
    // v0.2.3: developer-style ADB commands live under one collapsible "Show details" accordion so
    // the screen stays a clean status list; every command/button below is unchanged inside it.
    card = Views.disclosure(card, Lang.t("more_details"), "guard_perm_details", false);

    Views.subheading(card, Lang.t("guard_cmd_grant_label"));
    Views.output(card, PhantomProcess.adbGrantCommand());
    LinearLayout copyGrantRow = Views.actions(card);
    copyButton(
        copyGrantRow,
        Lang.t("guard_cmd_copy"),
        PhantomProcess.adbGrantCommand(),
        Lang.t("guard_cmd_grant_copied"));

    Views.subheading(card, Lang.t("guard_cmd_direct_title"));
    Views.output(
        card,
        Lang.f(
            "guard_cmd_direct_output",
            PhantomProcess.adbToggleCommand(true),
            PhantomProcess.adbToggleCommand(false)));
    LinearLayout directRow = pairRow(card);
    copyButton(
        directRow,
        Lang.t("guard_cmd_copy_lift"),
        PhantomProcess.adbToggleCommand(true),
        Lang.t("guard_cmd_copied"));
    copyButton(
        directRow,
        Lang.t("guard_cmd_copy_restrict"),
        PhantomProcess.adbToggleCommand(false),
        Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("guard_cmd_caption"));

    Views.subheading(card, Lang.t("guard_cmd_sync_label"));
    Views.output(
        card,
        Lang.f(
            "guard_cmd_sync_output",
            PhantomProcess.adbSyncCommand(true),
            PhantomProcess.adbSyncCommand(false)));
    LinearLayout syncCopyRow = pairRow(card);
    copyButton(
        syncCopyRow,
        Lang.t("guard_cmd_copy_sync_persist"),
        PhantomProcess.adbSyncCommand(true),
        Lang.t("guard_cmd_sync_copied"));
    copyButton(
        syncCopyRow,
        Lang.t("guard_cmd_copy_sync_restore"),
        PhantomProcess.adbSyncCommand(false),
        Lang.t("guard_cmd_sync_copied"));

    // v0.1.9: one-tap copy of the exact ADB-mode setting check — 0 = lifted, 1 = limited.
    // dumpsys max_phantom_processes may stay 32 in ADB mode; this value is what decides.
    Views.subheading(card, Lang.t("guard_cmd_check_label"));
    final String monitorCmd = PhantomProcess.adbMonitorReadCommand();
    Views.output(card, monitorCmd);
    LinearLayout checkRow = Views.actions(card);
    copyButton(
        checkRow, Lang.t("guard_cmd_copy_check"), monitorCmd, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("guard_cmd_check_caption"));

    // v0.0.3: Android-version-aware read/verify block (Android 12 legacy vs 13+ sync command,
    // and the dumpsys effective value for ROMs where device_config get answers null).
    // v0.1.14: PC terminal chips (CMD / PowerShell / Shell) — the dumpsys line of the verify
    // block is written in the chosen terminal's own pipe syntax (Windows findstr / PowerShell
    // Select-String / device-side grep), so nobody has to guess where the pipe runs.
    Views.subheading(card, Lang.t("guard_cmd_verify_label"));
    Views.caption(card, Lang.t("adb_shell_label"));
    LinearLayout shellRow = Views.actions(card);
    final String[] shellLabels = {
      Lang.t("adb_shell_cmd"), Lang.t("adb_shell_powershell"), Lang.t("adb_shell_posix")
    };
    final int[] shellKinds = {
      PhantomProcess.SHELL_CMD, PhantomProcess.SHELL_POWERSHELL, PhantomProcess.SHELL_POSIX
    };
    for (int i = 0; i < shellKinds.length; i++) {
      final int kind = shellKinds[i];
      boolean selected = adbShellKind == kind;
      Button chip =
          selected
              ? Views.primaryButton(shellRow, shellLabels[i], () -> chooseAdbShellKind(kind))
              : Views.button(shellRow, shellLabels[i], () -> chooseAdbShellKind(kind));
      Views.chipState(chip, shellLabels[i] + " · " + Lang.t("adb_shell_label"), selected);
    }
    Views.caption(card, Lang.t("adb_shell_caption"));
    final String verifyScript = PhantomProcess.adbVerifyScript(Build.VERSION.SDK_INT, adbShellKind);
    Views.output(card, verifyScript);
    LinearLayout verifyRow = Views.actions(card);
    copyButton(
        verifyRow, Lang.t("guard_cmd_copy_verify"), verifyScript, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("guard_cmd_verify_caption"));

    // v0.1.16: ADB keep-alive / state check helper — four read-only commands in the SAME PC
    // terminal chip's syntax (battery allow-list, standby bucket, RUN_ANY_IN_BACKGROUND,
    // sync_disabled_for_tests) plus the safe recovery block a user copies and runs by hand.
    // PadGuard never runs these commands and never forces a change.
    Views.subheading(card, Lang.t("adb_read_label"));
    final String readScript = AdbDoctor.checkScript(Build.VERSION.SDK_INT, adbShellKind);
    Views.output(card, readScript);
    LinearLayout readRow = Views.actions(card);
    copyButton(readRow, Lang.t("adb_read_copy"), readScript, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_read_caption"));
    // v0.1.17 self-found (DKMA Monster per-step verification): what a good output looks like for
    // each of the four read-only checks, so a copied value can be judged without guessing.
    Views.caption(card, Lang.t("adb_expect_label"));
    Views.caption(card, AdbDoctor.expectedLegend());
    Views.caption(card, Lang.t("adb_expect_caption"));

    Views.subheading(card, Lang.t("adb_recover_label"));
    final String recoverScript = AdbDoctor.recoveryScript();
    Views.output(card, recoverScript);
    LinearLayout recoverRow = Views.actions(card);
    copyButton(recoverRow, Lang.t("adb_recover_copy"), recoverScript, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_recover_caption"));

    // v0.2.0 self-found (Brevent · App Ops · DKMA Monster deep-Doze test): enter deep Doze, read
    // the state, leave again — three lines shown and copied only. PadGuard never runs them.
    // v0.2.1 (issue #1 follow-up): the end-confirmation guidance sits right under the script, in
    // the same place after a stop, an app restart or a re-run. PadGuard cannot know whether a
    // command was executed outside the device, so the pill reads 종료 확인 필요 until the user
    // explicitly presses [종료 확인] — copying the enter or exit command never counts as done.
    Views.subheading(card, Lang.t("adb_doze_label"));
    Views.output(card, AdbDoctor.dozeTestScript());
    Views.caption(card, Lang.t("adb_doze_caption"));
    LinearLayout dozeRow = Views.actions(card);
    copyButtonThen(
        dozeRow,
        Lang.t("adb_doze_enter_copy"),
        AdbDoctor.dozeForceIdle(),
        Lang.t("doze_enter_copied"),
        this::onDozeEnterCopied);
    Views.divider(card);
    Views.subheading(card, Lang.t("doze_end_title"));
    final DozeTest.State dozeState = DozeTest.decode(dozeTestRaw);
    LinearLayout dozePillRow = new LinearLayout(this);
    dozePillRow.setOrientation(LinearLayout.HORIZONTAL);
    dozePillRow.addView(
        Views.levelPill(this, DozeTest.statusLevel(dozeState), DozeTest.statusLabel(dozeState)));
    card.addView(dozePillRow, new LinearLayout.LayoutParams(-1, -2));
    Views.caption(card, DozeTest.statusLine(dozeState, TimeZone.getDefault()));
    Views.caption(card, DozeTest.guidance());
    LinearLayout dozeEndRow = Views.actions(card);
    copyButtonThen(
        dozeEndRow,
        Lang.t("adb_doze_exit_copy"),
        AdbDoctor.dozeUnforce(),
        Lang.t("doze_unforce_copied"),
        this::onDozeUnforceCopied);
    LinearLayout dozeConfirmRow = Views.actions(card);
    if (dozeState.needsEndCheck()) {
      Views.primaryButton(dozeConfirmRow, Lang.t("doze_end_confirm_btn"), this::confirmDozeEnded);
    } else {
      Views.button(dozeConfirmRow, Lang.t("doze_end_confirm_btn"), this::confirmDozeEnded);
    }

    // v0.2.2 self-found (kabukabu-a11y/coloros-fcm · Sleep standby optimization · stopped state).
    // v0.2.3 audit fix: the v0.2.2 "점검 명령 복사" block bundled the state-changing
    // `settings put secure deepsleep_switch_state 0` line together with the read line, so a user
    // who only wanted to check the value already changed it — and when the original value was
    // null/0, the "restore to 1" caption was wrong. Now the inspection block is strictly
    // READ-ONLY (the `settings get` line), and the writing lines (Sleep standby off + per-app
    // cmd package unstop) sit in their own clearly labelled block the user copies only on purpose.
    Views.subheading(card, Lang.t("adb_coloros_label"));
    final String colorosRead = AdbDoctor.colorosReadScript();
    Views.output(card, colorosRead);
    LinearLayout colorosRow = Views.actions(card);
    copyButton(colorosRow, Lang.t("adb_coloros_copy"), colorosRead, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_coloros_caption"));
    Views.subheading(card, Lang.t("adb_coloros_fix_label"));
    final String colorosFix = AdbDoctor.colorosFixScript(trackedInstalledPackages());
    Views.output(card, colorosFix);
    LinearLayout colorosFixRow = Views.actions(card);
    copyButton(
        colorosFixRow, Lang.t("adb_coloros_fix_copy"), colorosFix, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_coloros_fix_caption"));

    // v0.2.4 self-found (coloros-fcm · fcmfix-coloros): GMS wakelock restriction
    // (google_restric_info) — a read-only check line plus a separate copy-only change line (set 0).
    Views.subheading(card, Lang.t("adb_gms_label"));
    final String gmsRead = AdbDoctor.colorosGmsReadScript();
    Views.output(card, gmsRead);
    LinearLayout gmsRow = Views.actions(card);
    copyButton(gmsRow, Lang.t("adb_gms_copy"), gmsRead, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_gms_read_caption"));
    Views.subheading(card, Lang.t("adb_gms_fix_label"));
    final String gmsFix = AdbDoctor.colorosGmsFixScript();
    Views.output(card, gmsFix);
    LinearLayout gmsFixRow = Views.actions(card);
    copyButton(gmsFixRow, Lang.t("adb_gms_fix_copy"), gmsFix, Lang.t("guard_cmd_copied"));
    Views.caption(card, Lang.t("adb_gms_fix_caption"));

    // v0.2.4: remember the ORIGINAL deepsleep_switch_state value (1 / 0 / null) the user read
    // above and show the copy-only restore command for exactly that value. Saving only stores
    // the choice — the device setting changes only when the user copies and runs the command.
    Views.subheading(card, Lang.t("coloros_save_label"));
    final ColorOsState.State origState = ColorOsState.decode(colorOsStateRaw);
    TextView savedLineView =
        Views.body(card, ColorOsState.savedLine(origState, TimeZone.getDefault()));
    savedLineView.setTypeface(Views.medium());
    savedLineView.setTextColor(ink(R.color.op_text));
    Views.caption(card, Lang.t("coloros_save_caption"));
    LinearLayout origRow = Views.actions(card);
    final int[] origValues = {
      ColorOsState.ORIG_ONE, ColorOsState.ORIG_ZERO, ColorOsState.ORIG_UNSET
    };
    final String[] origLabels = {"1", "0", "null"};
    for (int i = 0; i < origValues.length; i++) {
      final int ov = origValues[i];
      final String ol = origLabels[i];
      boolean selected = origState.original == ov;
      Button origBtn =
          selected
              ? Views.primaryButton(origRow, "✓ " + ol, () -> saveColorOsOriginal(ov))
              : Views.button(origRow, ol, () -> saveColorOsOriginal(ov));
      Views.chipState(origBtn, ol + " · " + ColorOsState.originalLabel(ov), selected);
    }
    Views.subheading(card, Lang.t("coloros_restore_label"));
    TextView restoreLineView = Views.body(card, ColorOsState.restoreLine(origState));
    restoreLineView.setTypeface(Views.medium());
    final String restoreCmd = ColorOsState.restoreCommand(origState);
    if (!restoreCmd.isEmpty()) {
      Views.output(card, restoreCmd);
      LinearLayout restoreRow = Views.actions(card);
      copyButton(restoreRow, Lang.t("coloros_restore_copy"), restoreCmd, Lang.t("guard_cmd_copied"));
    }
    Views.caption(card, Lang.t("coloros_restore_caption"));

    // v0.2.4: alert heartbeat — one tap when an alert really arrived stamps the last confirmed
    // time and count (AlertCompare heartbeat codec), separate from the before/after measurements.
    Views.subheading(card, Lang.t("heartbeat_label"));
    final AlertCompare.Heartbeat heartbeat = AlertCompare.decodeHeartbeat(alertHeartbeatRaw);
    TextView heartbeatView =
        Views.body(card, AlertCompare.heartbeatLine(heartbeat, TimeZone.getDefault()));
    heartbeatView.setTypeface(Views.medium());
    heartbeatView.setTextColor(ink(R.color.op_text));
    Views.caption(card, Lang.t("heartbeat_caption"));
    LinearLayout heartbeatRow = Views.actions(card);
    Views.button(heartbeatRow, Lang.t("heartbeat_btn"), this::recordHeartbeat);
  }

  /** v0.2.4: saves the original deepsleep_switch_state value the user read (1 / 0 / null). */
  private void saveColorOsOriginal(int original) {
    ColorOsState.State next =
        ColorOsState.withSaved(
            ColorOsState.decode(colorOsStateRaw), original, System.currentTimeMillis());
    if (next.original != original) {
      Toast.makeText(this, Lang.t("coloros_saved_failed"), Toast.LENGTH_LONG).show();
      return;
    }
    String encoded = ColorOsState.encode(next);
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_COLOROS_STATE, encoded)
          .apply();
    } catch (RuntimeException e) {
      Toast.makeText(this, Lang.t("coloros_saved_failed"), Toast.LENGTH_LONG).show();
      return;
    }
    colorOsStateRaw = encoded;
    Toast.makeText(
            this,
            Lang.f("coloros_saved_toast", ColorOsState.originalLabel(original)),
            Toast.LENGTH_SHORT)
        .show();
    render();
  }

  /** v0.2.4: records one alert heartbeat at the current time (an unreadable clock is a no-op). */
  private void recordHeartbeat() {
    String next = AlertCompare.withHeartbeat(alertHeartbeatRaw, System.currentTimeMillis());
    if (next.isEmpty() || next.equals(alertHeartbeatRaw)) {
      Toast.makeText(this, Lang.t("heartbeat_failed"), Toast.LENGTH_LONG).show();
      return;
    }
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_ALERT_HEARTBEAT, next)
          .apply();
    } catch (RuntimeException e) {
      Toast.makeText(this, Lang.t("heartbeat_failed"), Toast.LENGTH_LONG).show();
      return;
    }
    alertHeartbeatRaw = next;
    Toast.makeText(this, Lang.t("heartbeat_toast"), Toast.LENGTH_SHORT).show();
    render();
  }

  // ---------------------------------------------------------------- v0.2.1 Doze end confirmation

  /** v0.2.1: enter command copied → state goes back to 종료 확인 필요 (start / re-run). */
  private void onDozeEnterCopied() {
    if (saveDozeTest(DozeTest.onEnterCopied(DozeTest.decode(dozeTestRaw), System.currentTimeMillis()))) {
      render();
    }
  }

  /** v0.2.1: exit command copied → still 종료 확인 필요; copying is not an execution. */
  private void onDozeUnforceCopied() {
    if (saveDozeTest(DozeTest.onUnforceCopied(DozeTest.decode(dozeTestRaw), System.currentTimeMillis()))) {
      render();
    }
  }

  /** v0.2.1: [종료 확인] — the only way the state becomes 종료 확인됨 (a user statement). */
  private void confirmDozeEnded() {
    DozeTest.State next =
        DozeTest.onEndConfirmed(DozeTest.decode(dozeTestRaw), System.currentTimeMillis());
    if (!next.confirmed()) return;
    if (saveDozeTest(next)) {
      Toast.makeText(this, Lang.t("doze_end_confirmed_toast"), Toast.LENGTH_SHORT).show();
      render();
    }
  }

  /** v0.2.1: persists the Doze end-confirmation state ({@link DozeTest} codec) in "ui" prefs. */
  private boolean saveDozeTest(DozeTest.State state) {
    String next = DozeTest.encode(state);
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_DOZE_TEST, next)
          .apply();
    } catch (RuntimeException e) {
      return false;
    }
    dozeTestRaw = next;
    return true;
  }

  private void buildGuardTileCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("tile_overline"), Lang.t("tile_guide_title"), Lang.t("tile_guide_summary"));
    for (String key : new String[] {"tile_step1", "tile_step2", "tile_step3", "tile_step4"}) {
      Views.body(card, Lang.t(key));
    }
    Views.caption(card, Lang.t("tile_note"));
  }

  private void onToggleClick() {
    if (guardBusy || syncBusy) return;
    if (guardState == null) {
      refreshGuard();
      return;
    }
    final boolean lift = PhantomProcess.targetLiftedForNextTap(guardState.verdict);
    if (!PhantomGuard.capable(this)) {
      showPermissionDialog();
      return;
    }
    runToggle(lift);
  }

  private void runToggle(final boolean lift) {
    if (guardBusy || syncBusy) return;
    guardBusy = true;
    guardNotice = null;
    guardProblem = null;
    render();
    worker.submit(
        () -> {
          final PhantomGuard.ToggleResult r;
          try {
            r = PhantomGuard.toggle(MainActivity.this, lift);
          } catch (Throwable t) {
            final PhantomGuard.ToggleResult failed =
                new PhantomGuard.ToggleResult(
                    false, PhantomGuard.METHOD_ROOT, false, Lang.f("guard_err_failed", message(t)));
            postUi(() -> finishToggle(failed, null, lift, -1L));
            return;
          }
          // v0.1.5: the epoch after our own write — if the tile changes the state during or after
          // this read, the epoch moves on and the screen re-reads quietly on the next focus gain.
          // v0.1.7: carried to finishToggle as a local (no field shared with the sync worker).
          final long readEpoch = PhantomProcess.stateEpoch();
          PhantomProcess.State st = null;
          try {
            st = PhantomGuard.readState(MainActivity.this, true);
          } catch (Throwable ignored) {
          }
          final PhantomProcess.State after = st;
          postUi(() -> finishToggle(r, after, lift, readEpoch));
        });
  }

  private void finishToggle(
      PhantomGuard.ToggleResult r, PhantomProcess.State after, boolean lift, long readEpoch) {
    guardBusy = false;
    guardLoading = false;
    PhantomProcess.State before = guardState;
    if (after != null) {
      guardState = after;
      guardStateEpoch = readEpoch;
      lastGuardCheckMs = System.currentTimeMillis();
    }
    if (r.ok) {
      guardNotice = Lang.t(lift ? "guard_notice_lifted" : "guard_notice_restricted");
      if (!lift && r.syncRestored) {
        guardNotice = guardNotice + " " + Lang.t("guard_notice_sync_restored");
      }
      guardProblem = null;
    } else {
      guardProblem = r.detail;
      guardNotice = null;
    }
    recordGuardChange(
        r,
        before,
        after,
        readEpoch,
        PhantomGuard.METHOD_PERMISSION.equals(r.method)
            ? GuardHistory.KIND_ADB
            : GuardHistory.KIND_ROOT);
    PhantomGuard.refreshTile(this);
    if (applyDeferredThemeRecreate()) return;
    render();
    // v0.1.6: a tile tap that landed during this toggle's re-read leaves guardStateEpoch behind
    // the live epoch — re-read quietly now instead of showing a stale verdict until focus moves.
    // v0.1.7: also when the post-write re-read came back empty (after == null) — our own write
    // already bumped the epoch, so the verdict still on screen is stale and retried quietly.
    if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
      refreshGuardQuiet();
    }
  }

  // ---------------------------------------------------------------- DeviceConfig sync (v0.0.2)

  /** Sync button in the status card: block (persistent) or restore (none), after a confirm. */
  private void onSyncButtonClick() {
    if (working() || guardLoading || guardState == null) return;
    if (!PhantomGuard.shellUsable(this)) {
      Toast.makeText(this, Lang.t("guard_sync_need_shell"), Toast.LENGTH_SHORT).show();
      return;
    }
    final boolean persist = !PhantomProcess.syncActive(guardState.sync);
    showSyncConfirmDialog(persist);
  }

  /** Honest confirm before changing the device-wide DeviceConfig sync switch. */
  private void showSyncConfirmDialog(final boolean persist) {
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("sync_dialog_overline")), R.color.op_primary);
    dialogText(
        Views.title(box, Lang.t(persist ? "sync_dialog_persist_title" : "sync_dialog_restore_title")),
        R.color.op_text);
    TextView body = new TextView(this);
    body.setText(Lang.t(persist ? "sync_dialog_persist_body" : "sync_dialog_restore_body"));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    dialogOutput(Views.output(box, PhantomProcess.syncCommand(persist)));
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t(persist ? "sync_dialog_persist_ok" : "sync_dialog_restore_ok"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          runSyncToggle(persist);
        });
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  private void runSyncToggle(final boolean persist) {
    if (guardBusy || syncBusy) return;
    syncBusy = true;
    guardNotice = null;
    guardProblem = null;
    render();
    worker.submit(
        () -> {
          final PhantomGuard.ToggleResult r;
          try {
            r = PhantomGuard.setSyncDisabled(MainActivity.this, persist);
          } catch (Throwable t) {
            final PhantomGuard.ToggleResult failed =
                new PhantomGuard.ToggleResult(
                    false, PhantomGuard.METHOD_ROOT, false, Lang.f("guard_err_failed", message(t)));
            postUi(() -> finishSyncToggle(failed, null, persist, -1L));
            return;
          }
          final long readEpoch = PhantomProcess.stateEpoch();
          PhantomProcess.State st = null;
          try {
            st = PhantomGuard.readState(MainActivity.this, true);
          } catch (Throwable ignored) {
          }
          final PhantomProcess.State after = st;
          postUi(() -> finishSyncToggle(r, after, persist, readEpoch));
        });
  }

  private void finishSyncToggle(
      PhantomGuard.ToggleResult r, PhantomProcess.State after, boolean persist, long readEpoch) {
    syncBusy = false;
    guardLoading = false;
    PhantomProcess.State before = guardState;
    if (after != null) {
      guardState = after;
      guardStateEpoch = readEpoch;
      lastGuardCheckMs = System.currentTimeMillis();
    }
    if (r.ok) {
      guardNotice = Lang.t(persist ? "guard_notice_sync_persisted" : "guard_notice_sync_restored_now");
      guardProblem = null;
    } else {
      guardProblem = r.detail;
      guardNotice = null;
    }
    recordGuardChange(r, before, after, readEpoch, GuardHistory.KIND_SYNC);
    PhantomGuard.refreshTile(this);
    if (applyDeferredThemeRecreate()) return;
    render();
    // v0.1.7: same self-heal as finishToggle, also when the re-read came back empty.
    if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
      refreshGuardQuiet();
    }
  }

  // ---------------------------------------------------------------- diagnostic report (v0.0.2)

  private Diagnostic.Report diagnosticReport() {
    Diagnostic.Report r = new Diagnostic.Report();
    r.appVersion = versionLabel();
    try {
      // v0.0.3: local time without the UTC offset — a shared report should not carry the timezone.
      r.time = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
    } catch (RuntimeException e) {
      r.time = "";
    }
    // v0.1.11: the sanitized support report includes when the Guard state was last checked.
    r.lastCheck = lastGuardCheckMs > 0 ? formatCheckTime(lastGuardCheckMs) : "";
    String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
    String model = Build.MODEL == null ? "" : Build.MODEL.trim();
    r.device = (maker + " " + model).trim();
    r.android = "Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")";
    PhantomProcess.State st = guardState;
    if (st != null) {
      r.monitor = st.monitor;
      r.maxPhantom = st.maxPhantom;
      r.verdict = st.verdict;
      r.source = st.source;
      r.sync = st.sync;
    }
    r.adbGranted = PhantomGuard.hasWritePermission(this);
    r.rootCached = PhantomGuard.rootCached(this);
    // v0.0.6: support facts that decide how the cached state and a restore would behave.
    r.athena = athenaStatus;
    r.bootCount = PhantomGuard.bootCount(this);
    r.backupSchema = TrackerBackup.VERSION;
    // v0.0.3: installed-only tally via the pure-Java helper (see Diagnostic.tally).
    Diagnostic.tally(
        r,
        tracked,
        new Diagnostic.AppCheck() {
          @Override
          public boolean installed(String pkg) {
            return AppCatalog.isInstalled(MainActivity.this, pkg);
          }

          @Override
          public boolean batteryExempt(String pkg) {
            return AppStatus.batteryExempt(MainActivity.this, pkg);
          }

          @Override
          public int notificationState(String pkg) {
            return AppStatus.notificationState(MainActivity.this, pkg);
          }
        });
    // v0.1.16: the shared diagnostic report also carries the Service Doctor 7-row verdicts and
    // the detected OEM name (same data the card's [진단 요약 복사] button copies).
    r.doctorChecks = ServiceDoctor.checks(doctorInputs());
    r.doctorOem = detectedOem();
    return r;
  }

  private void copyDiagnostic() {
    copyText(Diagnostic.build(diagnosticReport()), Lang.t("diag_copied"));
  }

  private void shareDiagnostic() {
    final String report = Diagnostic.build(diagnosticReport());
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, Lang.t("diag_share_title"));
      send.putExtra(Intent.EXTRA_TEXT, report);
      // v0.0.3: with no handler, copy the report instead of opening an empty chooser. The
      // manifest <queries> declares ACTION_SEND text/plain so this check is accurate on 11+.
      if (send.resolveActivity(getPackageManager()) == null) {
        copyText(report, Lang.t("diag_copied"));
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("diag_share_title")));
    } catch (RuntimeException e) {
      copyText(report, Lang.t("diag_copied"));
    }
  }

  private void refreshGuard() {
    refreshGuard(false);
  }

  /**
   * v0.1.18: {@code explicit} is true only when the user pressed [다시 확인] (onRefreshClick on the
   * Guard tab) — a successful explicit read records {@link #doctorLastCheckMs} for the Service
   * Doctor card (persisted, clamped); the automatic open / quiet reads keep it untouched.
   */
  private void refreshGuard(final boolean explicit) {
    if (guardBusy || syncBusy) return;
    guardLoading = true;
    guardError = null;
    render();
    worker.submit(
        () -> {
          // v0.1.5: remember the state epoch this read belongs to, so a later PadGuard write
          // (tile tap) leaves the read recognisably stale.
          final long epochAtRead = PhantomProcess.stateEpoch();
          PhantomProcess.State st;
          String err = null;
          try {
            st = PhantomGuard.readState(MainActivity.this, true);
          } catch (Throwable t) {
            st = null;
            err = message(t);
          }
          final PhantomProcess.State fs = st;
          final String fe = err;
          final long readAt = System.currentTimeMillis();
          postUi(
              () -> {
                guardLoading = false;
                if (fs != null) {
                  guardState = fs;
                  guardStateEpoch = epochAtRead;
                  lastGuardCheckMs = readAt;
                  if (explicit) setDoctorCheckMs(readAt);
                  adoptGuardObservation(fs, epochAtRead);
                }
                guardError = fe;
                PhantomGuard.refreshTile(MainActivity.this);
                render();
                // v0.1.6: a tile tap (or another PadGuard write) that landed while this read was
                // in flight moved the epoch on, so the verdict just drawn may be the pre-write
                // one — quietly re-read now instead of keeping it until the next focus gain
                // (for example a rotation mid-toggle whose worker result was posted to the old
                // instance and dropped).
                if (fs != null
                    && PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
                  refreshGuardQuiet();
                }
              });
        });
  }

  /**
   * v0.1.18: records the last explicit [다시 확인] time (clamped to BackupStamp.MAX_AT_MS) in the
   * "ui" prefs so the Service Doctor card keeps it after the app is closed.
   */
  private void setDoctorCheckMs(long ms) {
    doctorLastCheckMs = ServiceDoctor.clampCheckedAt(ms);
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putLong(P_DOCTOR_LAST_MS, doctorLastCheckMs)
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  private void refreshGuardQuiet() {
    if (guardLoading || guardBusy || syncBusy || guardQuietRunning) return;
    guardQuietRunning = true;
    worker.submit(
        () -> {
          final long epochAtRead = PhantomProcess.stateEpoch();
          PhantomProcess.State st;
          try {
            st = PhantomGuard.readState(MainActivity.this, true);
          } catch (Throwable t) {
            postUi(() -> guardQuietRunning = false);
            return;
          }
          final PhantomProcess.State fs = st;
          final long readAt = System.currentTimeMillis();
          postUi(
              () -> {
                guardQuietRunning = false;
                guardState = fs;
                guardStateEpoch = epochAtRead;
                lastGuardCheckMs = readAt;
                guardError = null;
                adoptGuardObservation(fs, epochAtRead);
                PhantomGuard.refreshTile(MainActivity.this);
                render();
                // v0.1.6: same self-heal as refreshGuard — a write during this read leaves the
                // drawn verdict stale, so re-read once more quietly.
                if (PhantomProcess.stateStale(guardStateEpoch, PhantomProcess.stateEpoch())) {
                  refreshGuardQuiet();
                }
              });
        });
  }

  /**
   * v0.1.14: mirrors the stored last known state, the pending change banner and the chosen PC
   * terminal format from the "ui" prefs (called on create and after every change/observation).
   */
  private void reloadGuardHistory() {
    lastKnown = PhantomGuard.lastKnown(this);
    lastChangedAt = PhantomGuard.lastChangedAt(this);
    drift = PhantomGuard.pendingDrift(this);
    adbShellKind = PhantomGuard.adbShellKind(this);
  }

  /**
   * v0.1.14: compares a fresh Guard read with the last known/confirmed state (state-change
   * detection after a reboot or a Play services sync). Skipped when PadGuard itself wrote the
   * state during this read (stale epoch): the follow-up quiet read observes the final state
   * instead, so a tile tap is never reported back as an external change.
   */
  private void adoptGuardObservation(PhantomProcess.State st, long readEpoch) {
    if (st == null) return;
    if (PhantomProcess.stateStale(readEpoch, PhantomProcess.stateEpoch())) return;
    PhantomGuard.onStateRead(this, st);
    reloadGuardHistory();
  }

  /** v0.1.14: records a change PadGuard itself made (toggle / sync) and refreshes the banner state. */
  private void recordGuardChange(
      PhantomGuard.ToggleResult r,
      PhantomProcess.State before,
      PhantomProcess.State after,
      long readEpoch,
      int kind) {
    if (r == null || !r.ok || after == null) return;
    if (PhantomProcess.stateStale(readEpoch, PhantomProcess.stateEpoch())) return;
    PhantomGuard.recordManual(this, kind, before, after);
    reloadGuardHistory();
  }

  private void showPermissionDialog() {
    if (isDestroyed() || isFinishing()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("guard_perm_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("guard_dialog_perm_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(Lang.t("guard_dialog_perm_intro"));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    dialogOutput(Views.output(box, PhantomProcess.adbGrantCommand()));
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    final Button[] copyGrantBtn = new Button[1];
    copyGrantBtn[0] =
        dialogButton(
            buttons,
            Lang.t("guard_dialog_copy_grant"),
            true,
            () ->
                copyFromButton(
                    copyGrantBtn[0],
                    PhantomProcess.adbGrantCommand(),
                    Lang.t("guard_cmd_grant_copied")));
    dialogButton(
        buttons,
        Lang.t("guard_dialog_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  // ---------------------------------------------------------------- NOTIFY tab

  private void buildNotifyPage(LinearLayout page) {
    // v0.0.3: "전부 재점검" header button + spinner: re-queries the app catalogue on the worker
    // thread, then redraws with fresh battery/notification values.
    View refresh =
        Views.tonalTextButton(
            this,
            Lang.t(notifyLoading ? "notify_rechecking" : "notify_recheck"),
            R.drawable.op_ic_refresh,
            Lang.t("notify_recheck"),
            this::onNotifyRefreshClick);
    refresh.setEnabled(!notifyLoading);
    refresh.setAlpha(notifyLoading ? 0.5f : 1f);
    // v0.2.3 hero: the live attention count from the last tracked snapshot (34 sp bold).
    // v0.2.4: plus a three-tile strip — average protection score, all set, needs attention —
    // built from the same snapshot (dashes until the first snapshot is read).
    int heroAttention = 0;
    int heroOk = 0;
    List<ProtectionScore.Score> heroScores = new ArrayList<>();
    if (trackedRows != null) {
      for (String pkg : tracked) {
        TrackedRow snap = trackedRows.get(pkg);
        if (snap == null || !snap.installed) continue;
        if (snap.protect != null) heroScores.add(snap.protect);
        if (TrackerApps.needsAttention(snap.exempt, snap.notifState)) {
          heroAttention++;
        } else {
          heroOk++;
        }
      }
    }
    String heroTitle;
    if (tracked.isEmpty()) {
      heroTitle = Lang.t("notify_empty_title");
    } else if (notifyLoading) {
      heroTitle = Lang.t("notify_rechecking");
    } else if (trackedRows == null) {
      heroTitle = Lang.t("page_notify_title");
    } else {
      heroTitle = Lang.t(heroAttention > 0 ? "notify_summary_attention_label" : "notify_summary_ok_label");
    }
    String heroChecking = Lang.t("hero_stat_checking");
    String[][] notifyStats = {
      {
        Lang.t("hero_stat_avg_score"),
        trackedRows == null
            ? heroChecking
            : Lang.f("hero_stat_score_value", ProtectionScore.average(heroScores))
      },
      {
        Lang.t("hero_stat_ok"),
        trackedRows == null ? heroChecking : Lang.f("hero_stat_count", heroOk)
      },
      {
        Lang.t("hero_stat_attention"),
        trackedRows == null ? heroChecking : Lang.f("hero_stat_count", heroAttention)
      }
    };
    Views.hero(
        page, Lang.t("page_notify_title"), heroTitle, Lang.t("page_notify_summary"), refresh, notifyStats);
    buildTrackedListCard(page);
    // v0.2.1 (issue #1): before/after alert-arrival comparison per tracked app, apart from the
    // Service Doctor settings verdict.
    buildAlertCompareCard(page);
    buildAddAppCard(page);
    buildColorOsTipsCard(page);
    footer(page);
  }

  /** v0.0.3: re-check every tracked app's battery/notification state with visible spinner feedback. */
  private void onNotifyRefreshClick() {
    if (notifyLoading) return;
    notifyLoading = true;
    render();
    worker.submit(
        () -> {
          try {
            AppCatalog.invalidate();
            AppCatalog.installed(MainActivity.this); // warm the catalogue off the UI thread
            AppCatalog.installedPackages(MainActivity.this);
          } catch (Throwable ignored) {
          }
          // v0.0.4: also re-read the read-only ColorOS Athena status through su when root exists.
          int athena = PhantomProcess.ATHENA_UNKNOWN;
          boolean root = PhantomGuard.rootCached(MainActivity.this);
          if (root) {
            try {
              athena = PhantomGuard.probeAthena(MainActivity.this);
            } catch (Throwable ignored) {
            }
          }
          final int fa = athena;
          final boolean froot = root;
          postUi(
              () -> {
                notifyLoading = false;
                if (froot) athenaStatus = fa;
                render();
              });
        });
  }

  private void buildTrackedListCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("notify_overline"), Lang.t("notify_list_title"), Lang.t("notify_list_summary"));

    if (notifyLoading) busyRow(card, Lang.t("notify_rechecking"));

    if (tracked.isEmpty()) {
      LinearLayout empty = new LinearLayout(this);
      empty.setOrientation(LinearLayout.VERTICAL);
      empty.setGravity(Gravity.CENTER_HORIZONTAL);
      empty.setPadding(dp(12), dp(20), dp(12), dp(20));
      ImageView icon = new ImageView(this);
      icon.setImageResource(R.drawable.op_ic_tab_notify);
      icon.setImageTintList(ColorStateList.valueOf(ink(R.color.op_text_muted)));
      empty.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
      TextView t = new TextView(this);
      t.setText(Lang.t("notify_empty_title"));
      Views.textSize(t, Views.HEADING - 1);
      t.setTypeface(Views.medium());
      t.setTextColor(ink(R.color.op_text));
      t.setGravity(Gravity.CENTER);
      t.setPadding(0, dp(12), 0, 0);
      empty.addView(t);
      TextView d = new TextView(this);
      d.setText(Lang.t("notify_empty_text"));
      Views.textSize(d, Views.CAPTION + 1);
      d.setTextColor(ink(R.color.op_text_secondary));
      d.setGravity(Gravity.CENTER);
      d.setLineSpacing(0, 1.2f);
      d.setPadding(0, dp(6), 0, 0);
      empty.addView(d);
      card.addView(empty, new LinearLayout.LayoutParams(-1, -2));
    } else {
      // v0.0.2: at-a-glance summary + attention-first order (battery limited / notifications
      // blocked on top). The saved list keeps the user's order; only the drawing is re-ordered.
      // v0.0.4: the summary total counts installed apps only (the same set the needs count looks
      // at), "needs attention" is the exact negation of "all checks passed" (limited, blocked, or
      // unreadable), and the 전체 / 점검 필요만 filter narrows the drawn rows.
      // v0.0.7: read each tracked app's live state once into a snapshot. The summary, the
      // 전체/점검 필요만 filter, the quick-search rows and the battery-whitelist block all reuse it
      // — with a 200-app list that is one round of binder checks per app per render instead of
      // repeating battery/notification/icon lookups for every row and on every keystroke.
      Map<String, TrackedRow> rows = new LinkedHashMap<>();
      Map<String, String> labels = new HashMap<>();
      Set<String> attention = new HashSet<>();
      TrackerApps.AttentionBreakdown breakdown = new TrackerApps.AttentionBreakdown();
      // v0.2.4: per-app protection score inputs, read once per render. App Standby buckets are a
      // single map call; the app-op query is guarded and unknown on any failure (never a guess).
      Map<String, Integer> bucketMap = readStandbyBuckets();
      List<AlertCompare.Entry> alertRecords = AlertCompare.entries(alertCompareRaw);
      int installedCount = 0;
      for (String pkg : tracked) {
        if (pkg == null || rows.containsKey(pkg)) continue;
        boolean isInstalled = AppCatalog.isInstalled(this, pkg);
        boolean exempt = isInstalled && AppStatus.batteryExempt(this, pkg);
        int ns = isInstalled ? AppStatus.notificationState(this, pkg) : AppStatus.NOTIF_UNKNOWN;
        String label = isInstalled ? AppCatalog.labelOf(this, pkg) : pkg;
        Drawable icon = isInstalled ? AppCatalog.iconOf(this, pkg) : null;
        ProtectionScore.Score protect = null;
        if (isInstalled) {
          AlertCompare.Entry ae = AlertCompare.find(alertRecords, pkg);
          AlertCompare.Record latestAlert =
              ae == null
                  ? null
                  : (ae.after.measured() ? ae.after : (ae.before.measured() ? ae.before : null));
          // v0.2.7: a ? reading (another app's app-op / standby bucket) is filled by the value
          // the user pasted from PC ADB; a live reading always wins over the pasted one.
          int liveOp = appOpFor(pkg);
          int liveBucket = bucketMap.getOrDefault(pkg, ServiceDoctor.BUCKET_UNKNOWN);
          ScoreReading.Reading pasted = scoreReadings.get(pkg);
          int effOp =
              ServiceDoctor.appOpKnown(liveOp)
                  ? liveOp
                  : (pasted != null && pasted.appOpKnown() ? pasted.appOp : liveOp);
          int effBucket =
              ServiceDoctor.knownBucket(liveBucket)
                  ? liveBucket
                  : (pasted != null && pasted.bucketKnown() ? pasted.bucket : liveBucket);
          protect = ProtectionScore.evaluate(exempt, effOp, effBucket, ns, latestAlert);
        }
        rows.put(pkg, new TrackedRow(label, isInstalled, exempt, ns, icon, protect));
        labels.put(pkg, label);
        if (!isInstalled) continue;
        installedCount++;
        if (TrackerApps.needsAttention(exempt, ns)) attention.add(pkg);
        // v0.1.4: tally the causes from the same snapshot (no extra binder call).
        breakdown.add(exempt, ns);
      }
      trackedRows = rows;
      lastNotifyCheckMs = System.currentTimeMillis();
      int needs = attention.size();
      // v0.2.6: per-app scores read from the same snapshot — the "75점 미만" filter,
      // "점수 낮은 순" sort and the score-badge dialog all reuse them (no extra binder call).
      Map<String, Integer> scoreMap = new HashMap<>();
      for (String pkg : tracked) {
        TrackedRow r = rows.get(pkg);
        if (r != null && r.installed && r.protect != null) scoreMap.put(pkg, r.protect.score);
      }
      int lowScoreCount = ProtectionScore.countBelowOk(tracked, scoreMap);
      // v0.2.7: light score history — one entry per app when its score changed or a new day began
      // (62 → 87 trend). Only package + score + time are stored. v0.2.8: a render right after the
      // user cleared the history does not immediately re-record a baseline (the next check does).
      long historyNow = System.currentTimeMillis();
      String nextHistory;
      if (scoreHistorySkipNextRecord) {
        scoreHistorySkipNextRecord = false;
        nextHistory = scoreHistoryRaw;
      } else {
        nextHistory =
            ScoreHistory.record(
                scoreHistoryRaw, tracked, scoreMap, historyNow, ScoreHistory.dayNumber(historyNow));
      }
      if (!nextHistory.equals(scoreHistoryRaw)) {
        scoreHistoryRaw = nextHistory;
        saveScoreHistory();
      }
      // v0.2.9: reserved-tracking install detection — no receiver: compare this render's missing
      // (tracked, not installed) list with the snapshot saved at the previous render. A package
      // that was missing and is now installed gets a one-line notice on this card (its live check
      // and score-history recording above already ran automatically on this render).
      Set<String> installedNow = new HashSet<>();
      for (String pkg : tracked) {
        TrackedRow r = rows.get(pkg);
        if (pkg != null && r != null && r.installed) installedNow.add(pkg);
      }
      List<String> missingNow = TrackerApps.missingTracked(tracked, installedNow);
      List<String> justInstalled =
          TrackerApps.newlyInstalledReserved(TrackerApps.parse(reservedMissing), missingNow);
      if (!justInstalled.isEmpty()) {
        List<String> notice = TrackerApps.parse(reservedInstalledNotice);
        for (String p : justInstalled) {
          if (tracked.contains(p) && !notice.contains(p)) notice.add(p);
        }
        reservedInstalledNotice = TrackerApps.serialize(notice);
        saveReservedTracking();
      }
      String missingEncoded = TrackerApps.serialize(missingNow);
      if (!missingEncoded.equals(reservedMissing)) {
        reservedMissing = missingEncoded;
        saveReservedTracking();
      }
      pillRow(
          card,
          Lang.t(needs > 0 ? "notify_summary_attention_label" : "notify_summary_ok_label"),
          needs > 0
              ? Lang.f("notify_summary_attention_pill", needs, installedCount)
              : Lang.f("notify_summary_ok_pill", installedCount),
          needs > 0 ? Readiness.Level.WARN : Readiness.Level.OK);
      // v0.0.9: the live checks above were read just now — say when (HH:mm).
      Views.caption(card, Lang.f("notify_checked_at", CheckStamp.clock(lastNotifyCheckMs)));
      // v0.2.9: reserved tracked apps that just became installed — one line + a dismiss button.
      // Stale notice entries for apps no longer tracked are pruned (they must not reappear if the
      // package is added back later).
      List<String> noticePkgs = TrackerApps.parse(reservedInstalledNotice);
      List<String> activeNotice = new ArrayList<>();
      for (String p : noticePkgs) {
        if (tracked.contains(p)) activeNotice.add(p);
      }
      if (activeNotice.size() != noticePkgs.size()) {
        reservedInstalledNotice = TrackerApps.serialize(activeNotice);
        saveReservedTracking();
      }
      if (!activeNotice.isEmpty()) {
        StringBuilder noticeNames = new StringBuilder();
        int shownNames = 0;
        for (String p : activeNotice) {
          if (shownNames >= RESERVED_NOTICE_NAMES_MAX) {
            noticeNames.append(" +").append(activeNotice.size() - shownNames);
            break;
          }
          if (noticeNames.length() > 0) noticeNames.append(", ");
          noticeNames.append(PhantomProcess.oneLine(AppCatalog.labelOf(this, p), 24));
          shownNames++;
        }
        Views.callout(
            card,
            Views.Tone.SUCCESS,
            null,
            Lang.f("notify_reserved_installed_line", noticeNames.toString()));
        LinearLayout reservedRow = Views.actions(card);
        Views.button(
            reservedRow,
            Lang.t("notify_reserved_installed_dismiss"),
            this::dismissReservedNotice);
      }
      // v0.1.4: at-a-glance cause breakdown under the summary — how many installed tracked apps
      // still need a battery exemption, have alerts blocked, or have unreadable alerts.
      if (needs > 0) {
        Views.caption(
            card,
            Lang.f(
                "notify_attention_breakdown",
                breakdown.batteryLimited,
                breakdown.notifBlocked,
                breakdown.notifUnknown));
      }
      // v0.2.4: explain the per-app composite protection score shown on every row.
      if (installedCount > 0) {
        Views.caption(card, Lang.t("protect_score_caption"));
        Views.caption(card, Lang.t("protect_score_tap_caption"));
      }
      // v0.2.8: score history manage — export as a standalone JSON or clear (all / per app).
      // v0.2.9: the section is always drawn so a cleared history can be restored from an exported
      // JSON file again (the import button stays available with zero entries).
      // v0.2.10: decode the history ONCE per render — the tracked rows below look each package up
      // in this map (O(1)) instead of re-decoding the whole string for every row on every render
      // and search keystroke (previously O(apps × encoded characters)).
      final LinkedHashMap<String, List<ScoreHistory.Entry>> historyByPkg =
          ScoreHistory.decode(scoreHistoryRaw);
      // one decoded map per render shared by every tracked row and search keystroke
      scoreHistoryIndex = historyByPkg;
      // v0.3.0: one "now" for the row sparkline period filter in this render
      notifyTrendNowMs = System.currentTimeMillis();
      int historyEntries = ScoreHistory.countDecoded(historyByPkg);
      Views.divider(card);
      if (historyEntries > 0) {
        Views.caption(
            card,
            Lang.f(
                "protect_history_manage_caption",
                ScoreHistory.appCountDecoded(historyByPkg),
                historyEntries));
        LinearLayout historyRow = pairRow(card);
        Views.button(historyRow, Lang.t("protect_history_export_btn"), this::exportScoreHistoryFile);
        Views.button(
            historyRow, Lang.t("protect_history_clear_all"), this::showClearScoreHistoryDialog);
      } else {
        Views.caption(card, Lang.t("protect_history_empty_caption"));
      }
      LinearLayout historyImportRow = Views.actions(card);
      Views.button(
          historyImportRow, Lang.t("protect_history_import_btn"), this::importScoreHistoryFile);
      // v0.3.0: sparkline / trend period filter (전체 · 7일 · 30일) — display only; the stored
      // history is never trimmed, and each row filters its O(1) scoreHistoryIndex lookup.
      if (historyEntries > 0) {
        Views.caption(card, Lang.t("notify_trend_caption"));
        LinearLayout trendRow = pairRow(card);
        int[] trendDays = {ScoreHistory.TREND_ALL, ScoreHistory.TREND_7, ScoreHistory.TREND_30};
        String[] trendLabels = {"notify_trend_all", "notify_trend_7", "notify_trend_30"};
        String[] trendDescs =
            {"notify_trend_all_desc", "notify_trend_7_desc", "notify_trend_30_desc"};
        for (int i = 0; i < trendDays.length; i++) {
          final int d = trendDays[i];
          boolean active = notifyTrendDays == d;
          Button chip =
              active
                  ? Views.primaryButton(
                      trendRow, "✓ " + Lang.t(trendLabels[i]), () -> setNotifyTrendDays(d))
                  : Views.button(trendRow, Lang.t(trendLabels[i]), () -> setNotifyTrendDays(d));
          Views.chipState(chip, Lang.t(trendDescs[i]), active);
        }
      }
      LinearLayout filterRow = pairRow(card);
      Button allBtn =
          notifyOnlyAttention
              ? Views.button(
                  filterRow, Lang.f("notify_filter_all", tracked.size()), () -> setNotifyFilter(false))
              : Views.primaryButton(
                  filterRow,
                  "✓ " + Lang.f("notify_filter_all", tracked.size()),
                  () -> setNotifyFilter(false));
      // v0.1.8: TalkBack announces which filter / sort chip is active (", 선택됨").
      Views.chipState(allBtn, Lang.t("notify_filter_all_desc"), !notifyOnlyAttention);
      Button attnBtn =
          notifyOnlyAttention
              ? Views.primaryButton(
                  filterRow,
                  "✓ " + Lang.f("notify_filter_attention", needs),
                  () -> setNotifyFilter(true))
              : Views.button(
                  filterRow, Lang.f("notify_filter_attention", needs), () -> setNotifyFilter(true));
      Views.chipState(attnBtn, Lang.t("notify_filter_attention_desc"), notifyOnlyAttention);
      if (installedCount > 0) {
        // v0.2.6: score chips — "75점 미만만" filter left, "점수 낮은 순" sort right.
        LinearLayout scoreRow = pairRow(card);
        Button lowFilter =
            notifyOnlyLowScore
                ? Views.primaryButton(
                    scoreRow,
                    "✓ " + Lang.f("notify_filter_low", lowScoreCount),
                    () -> setNotifyLowFilter(false))
                : Views.button(
                    scoreRow,
                    Lang.f("notify_filter_low", lowScoreCount),
                    () -> setNotifyLowFilter(true));
        Views.chipState(lowFilter, Lang.t("notify_filter_low_desc"), notifyOnlyLowScore);
        if (tracked.size() > 1) {
          Button lowSort =
              notifySortLowScore
                  ? Views.primaryButton(
                      scoreRow, "✓ " + Lang.t("notify_sort_low"), () -> setNotifySortLowScore(false))
                  : Views.button(
                      scoreRow, Lang.t("notify_sort_low"), () -> setNotifySortLowScore(true));
          Views.chipState(lowSort, Lang.t("notify_sort_low_desc"), notifySortLowScore);
        }
      }
      if (tracked.size() > 1) {
        // v0.0.8: one-line sort toggle — 점검 필요 우선 (attention first, the v0.0.2 order) or
        // 이름순 (by app name). Display only: the saved list order never changes.
        LinearLayout sortRow = pairRow(card);
        Button attnSort =
            notifySortByName || notifySortLowScore
                ? Views.button(
                    sortRow, Lang.t("notify_sort_attention"), () -> setNotifySort(false))
                : Views.primaryButton(
                    sortRow, "✓ " + Lang.t("notify_sort_attention"), () -> setNotifySort(false));
        Views.chipState(attnSort, Lang.t("notify_sort_attention_desc"), !notifySortByName && !notifySortLowScore);
        Button nameSort =
            notifySortByName
                ? Views.primaryButton(
                    sortRow, "✓ " + Lang.t("notify_sort_name"), () -> setNotifySort(true))
                : Views.button(sortRow, Lang.t("notify_sort_name"), () -> setNotifySort(true));
        Views.chipState(nameSort, Lang.t("notify_sort_name_desc"), notifySortByName);
      }
      List<String> ordered =
          TrackerApps.sortedForDisplay(tracked, attention, labels, notifySortByName);
      if (notifySortLowScore) {
        // v0.2.6: "점수 낮은 순" — ascending score, unscored apps last (display only).
        ordered = ProtectionScore.lowScoreFirst(ordered, scoreMap, labels);
      }
      final List<String> allOrdered = ordered;
      ordered = TrackerApps.filterAttention(ordered, attention, notifyOnlyAttention);
      if (notifyOnlyLowScore) {
        ordered = ProtectionScore.filterLowScore(ordered, scoreMap, true);
      }
      if (ordered.isEmpty()) {
        Views.callout(
            card,
            Views.Tone.SUCCESS,
            Lang.t("notify_summary_ok_label"),
            notifyOnlyLowScore && !notifyOnlyAttention
                ? Lang.f("notify_zero_low_cause", tracked.size())
                : Lang.t("notify_filter_empty"));
        // v0.1.17: a 0-row screen says why (per-cause counts + one cause line) and clears the
        // filter/search in one tap instead of leaving the user stuck on an empty list.
        addZeroResultBlock(
            card,
            TrackerApps.summarize(
                allOrdered,
                attention,
                notifyOnlyAttention,
                notifyOnlyLowScore,
                scoreMap,
                labels,
                ""));
      } else {
        // v0.0.7: quick search of the tracked list (app name or package substring), combined
        // with 전체 / 점검 필요만. Typing filters the rows in place — no full re-render, so the
        // keyboard and cursor stay put and no live check is repeated.
        final EditText listSearch = new EditText(this);
        listSearch.setHint(Lang.t("notify_list_search_hint"));
        Views.textSize(listSearch, Views.BODY);
        listSearch.setTextColor(ink(R.color.op_text));
        listSearch.setHintTextColor(ink(R.color.op_text_muted));
        listSearch.setSingleLine(true);
        listSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        listSearch.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        GradientDrawable listSearchBg = Views.rounded(this, ink(R.color.op_surface_high), 14);
        listSearchBg.setStroke(dp(1), ink(R.color.op_choice_stroke));
        listSearch.setBackground(listSearchBg);
        listSearch.setPadding(dp(14), dp(10), dp(14), dp(10));
        listSearch.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP));
        listSearch.setText(notifyListQuery);
        if (!notifyListQuery.isEmpty()) listSearch.setSelection(notifyListQuery.length());
        LinearLayout.LayoutParams lslp = new LinearLayout.LayoutParams(-1, -2);
        lslp.setMargins(0, dp(8), 0, dp(4));
        card.addView(listSearch, lslp);
        final TextView listSearchInfo = searchCaption("");
        listSearchInfo.setVisibility(View.GONE);
        card.addView(listSearchInfo, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(listBox, new LinearLayout.LayoutParams(-1, -2));
        final List<String> baseOrdered = allOrdered;
        final Map<String, String> searchLabels = labels;
        final Map<String, Integer> searchScores = scoreMap;
        populateTrackedList(
            listBox,
            listSearchInfo,
            baseOrdered,
            attention,
            searchScores,
            searchLabels,
            notifyListQuery);
        listSearch.addTextChangedListener(
            new TextWatcher() {
              @Override
              public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

              @Override
              public void onTextChanged(CharSequence s, int start, int before, int count) {}

              @Override
              public void afterTextChanged(Editable s) {
                notifyListQuery = s == null ? "" : s.toString();
                populateTrackedList(
                    listBox,
                    listSearchInfo,
                    baseOrdered,
                    attention,
                    searchScores,
                    searchLabels,
                    notifyListQuery);
              }
            });
      }
      if (tracked.size() > 1) Views.caption(card, Lang.t("notify_sort_caption"));
      Views.divider(card);
      Views.caption(card, Lang.t("notify_tracked_caption"));
      // v0.2.3: the batch PC-ADB / backup developer tools fold under one "Show details" accordion.
      // v1.0.2 (real-device report #17321): keep `card` pointing at the VISIBLE card — the old
      // `card = Views.disclosure(...)` reassigned it to the GONE content, so everything added
      // after this block (the [기본 앱 추가] button and the honesty callout) ended up hidden
      // inside the collapsed section.
      LinearLayout notifyTools =
          Views.disclosure(card, Lang.t("more_details"), "notify_tools_details", false);
      // v0.0.5: batch PC-ADB battery-exemption commands for the tracked apps still optimized.
      buildWhitelistSection(notifyTools);
      // v0.1.19 self-found (Monik / DKMA Monster "Allow" procedure): app-op allow + standby
      // bucket active + Doze whitelist lines for every installed tracked app, copy only.
      buildKeepAliveSection(notifyTools);
      // v0.0.4: JSON backup / restore of the tracked list (copy & paste).
      buildBackupSection(notifyTools);
    }

    List<String> defaults = TrackerApps.defaultsFor(AppCatalog.installedPackages(this));
    boolean hasNewDefaults = false;
    for (String s : defaults) {
      if (!tracked.contains(s)) {
        hasNewDefaults = true;
        break;
      }
    }
    if (hasNewDefaults || tracked.isEmpty()) {
      LinearLayout row = Views.actions(card);
      Views.button(row, Lang.t("notify_btn_defaults"), this::addDefaultApps);
    }
    Views.callout(card, Views.Tone.INFO, Lang.t("notify_honest_title"), Lang.t("notify_footer_honest"));
  }

  /**
   * v0.0.7: draws the tracked rows that match {@code query} (app name or package substring) out
   * of the attention-filtered {@code base} list. Runs on each search keystroke and reuses the
   * per-render snapshot — no live check is repeated.
   * v0.1.17: the same TrackerApps.summarize() snapshot drives the 0-row block — per-cause counts,
   * a one-line cause and the one-tap [필터·검색 초기화] button — without a full re-render, so the
   * search field keeps focus and the caret stays put.
   */
  private void populateTrackedList(
      LinearLayout card,
      TextView info,
      List<String> base,
      Set<String> attention,
      Map<String, Integer> scores,
      Map<String, String> labels,
      String query) {
    TrackerApps.FilterSummary s =
        TrackerApps.summarize(
            base, attention, notifyOnlyAttention, notifyOnlyLowScore, scores, labels, query);
    card.removeAllViews();
    if (s.queryOn && !s.zero()) {
      info.setVisibility(View.VISIBLE);
      info.setText(Lang.f("notify_list_search_count", s.rows.size()));
    } else {
      info.setVisibility(View.GONE);
    }
    if (s.zero()) {
      addZeroResultBlock(card, s);
      return;
    }
    for (int i = 0; i < s.rows.size(); i++) {
      if (i > 0) Views.divider(card);
      addTrackedAppRow(card, s.rows.get(i), i == 0);
    }
  }

  /**
   * v0.1.17: the 0-row block shared by the filter-empty screen and an empty search result — the
   * per-cause count summary, one cause sentence and a one-line [필터·검색 초기화] button that
   * clears the 점검 필요만 filter and the search text in one tap (TalkBack gets the label plus
   * what the tap does).
   */
  private void addZeroResultBlock(LinearLayout parent, TrackerApps.FilterSummary s) {
    Views.caption(parent, TrackerApps.zeroCountsText(s));
    Views.caption(parent, TrackerApps.zeroCauseText(s));
    LinearLayout row = Views.actions(parent);
    Button reset = Views.button(row, Lang.t("notify_zero_reset_btn"), this::resetNotifyFilters);
    reset.setContentDescription(
        Lang.t("notify_zero_reset_btn") + " · " + Lang.t("notify_zero_reset_desc"));
  }

  private void addTrackedAppRow(LinearLayout parent, final String pkg, boolean first) {
    TrackedRow snap = trackedRows == null ? null : trackedRows.get(pkg);
    boolean installed = snap != null ? snap.installed : AppCatalog.isInstalled(this, pkg);
    final String label =
        snap != null ? snap.label : (installed ? AppCatalog.labelOf(this, pkg) : pkg);

    LinearLayout block = new LinearLayout(this);
    block.setOrientation(LinearLayout.VERTICAL);
    block.setPadding(0, first ? dp(2) : dp(14), 0, dp(12));

    LinearLayout top = new LinearLayout(this);
    top.setOrientation(LinearLayout.HORIZONTAL);
    top.setGravity(Gravity.CENTER_VERTICAL);

    int iconSize = dp(38);
    FrameLayout iconWrap = new FrameLayout(this);
    GradientDrawable iconBg = Views.rounded(this, ink(R.color.op_surface_high), 12);
    iconBg.setStroke(dp(1), ink(R.color.op_outline));
    ImageView icon = new ImageView(this);
    Drawable drawable = snap != null ? snap.icon : (installed ? AppCatalog.iconOf(this, pkg) : null);
    if (drawable != null) {
      icon.setImageDrawable(drawable);
      icon.setPadding(dp(5), dp(5), dp(5), dp(5));
    } else {
      icon.setImageResource(R.drawable.op_ic_tab_notify);
      icon.setImageTintList(ColorStateList.valueOf(ink(R.color.op_text_muted)));
      icon.setPadding(dp(10), dp(10), dp(10), dp(10));
    }
    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
    icon.setBackground(iconBg);
    icon.setClipToOutline(true);
    iconWrap.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize));
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSize, iconSize);
    ilp.setMargins(0, 0, dp(12), 0);
    top.addView(iconWrap, ilp);

    LinearLayout words = new LinearLayout(this);
    words.setOrientation(LinearLayout.VERTICAL);
    TextView name = new TextView(this);
    name.setText(label);
    Views.textSize(name, Views.HEADING - 1);
    name.setTypeface(Views.medium());
    name.setTextColor(ink(R.color.op_text));
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.END);
    words.addView(name);
    TextView pk = new TextView(this);
    pk.setText(pkg);
    Views.textSize(pk, Views.LABEL);
    pk.setTypeface(Typeface.MONOSPACE);
    pk.setTextColor(ink(R.color.op_text_muted));
    pk.setSingleLine(true);
    pk.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    pk.setPadding(0, dp(1), 0, 0);
    words.addView(pk);
    LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, -2, 1f);
    wlp.setMargins(0, 0, dp(4), 0);
    top.addView(words, wlp);

    ImageButton remove =
        Views.iconButton(
            this,
            R.drawable.op_ic_close,
            Lang.f("notify_remove_desc", label),
            () -> removeTracked(pkg, label));
    top.addView(remove);
    block.addView(top);

    ViewGroup chips = Views.chipFlow(this);
    chips.setPadding(0, dp(8), 0, 0);
    if (!installed) {
      chips.addView(
          Views.chip(
              this,
              Lang.t("notify_not_installed"),
              R.color.op_text_secondary,
              R.color.op_surface_high));
      // v0.2.8: a tracked app that is not on this device is a reserved entry (selection import):
      // it is checked automatically as soon as it is installed.
      chips.addView(
          Views.chip(
              this,
              Lang.t("notify_reserved_chip"),
              R.color.op_primary,
              R.color.op_primary_container));
    } else {
      boolean exempt = snap != null ? snap.exempt : AppStatus.batteryExempt(this, pkg);
      int ns = snap != null ? snap.notifState : AppStatus.notificationState(this, pkg);
      // v0.0.4: per-app "all checks passed" badge when both readable checks pass.
      if (TrackerApps.allChecksPassed(exempt, ns)) {
        chips.addView(
            Views.chip(
                this,
                "✓ " + Lang.t("notify_all_checks_done"),
                R.color.op_success,
                R.color.op_success_container));
      }
      chips.addView(
          Views.chip(
              this,
              Lang.t(exempt ? "notify_battery_exempt" : "notify_battery_limited"),
              exempt ? R.color.op_success : R.color.op_warning,
              exempt ? R.color.op_success_container : R.color.op_warning_container));
      if (ns == AppStatus.NOTIF_ALLOWED) {
        chips.addView(
            Views.chip(
                this, Lang.t("notify_notif_allowed"), R.color.op_success, R.color.op_success_container));
      } else if (ns == AppStatus.NOTIF_BLOCKED) {
        chips.addView(
            Views.chip(
                this, Lang.t("notify_notif_blocked"), R.color.op_danger, R.color.op_danger_container));
      } else {
        chips.addView(
            Views.chip(
                this, Lang.t("notify_notif_unknown"), R.color.op_warning, R.color.op_warning_container));
      }
      // v0.2.4: one-line composite protection score badge (DontKillMyApp / Shizuku+ style).
      // v0.2.6: tapping the badge opens the per-factor action dialog (48dp touch wrapper).
      ProtectionScore.Score protect = snap == null ? null : snap.protect;
      if (protect != null) {
        final String badgePkg = pkg;
        final String badgeLabel = label;
        final ProtectionScore.Score badgeScore = protect;
        TextView badge =
            Views.chip(
                this,
                ProtectionScore.badge(protect),
                levelFgRes(protect.level),
                levelBgRes(protect.level));
        badge.setLayoutParams(new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        // TalkBack reads the wrapper's full description; the inner chip text stays visual only.
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout badgeTouch = new FrameLayout(this);
        badgeTouch.setMinimumHeight(dp(48));
        badgeTouch.setMinimumWidth(dp(48));
        badgeTouch.setClickable(true);
        badgeTouch.setFocusable(true);
        badgeTouch.setContentDescription(Lang.f("protect_badge_desc", label, protect.score));
        badgeTouch.addView(badge);
        badgeTouch.setOnClickListener(
            v -> showProtectScoreDialog(badgePkg, badgeLabel, badgeScore));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
        blp.setMargins(0, 0, dp(6), 0);
        chips.addView(badgeTouch, blp);
      }
    }
    block.addView(chips);
    // v0.2.4: dense one-line factor breakdown (✓ pass / ✕ fail / ? unreadable).
    if (installed && snap != null && snap.protect != null) {
      Views.caption(block, ProtectionScore.factorLine(snap.protect));
      // v0.2.7: score trend from the light history (only when at least one entry exists) —
      // with two or more entries it reads like "62 → 87 (+25)". v0.2.10: the render's single
      // decoded history map is looked up, never re-decoded per row. v0.3.0: the row's selected
      // period filter (전체 · 7일 · 30일) narrows the caption and the 24 dp flat sparkline beside it
      // from that same map lookup (no extra decode, no mutation of the stored history).
      List<ScoreHistory.Entry> hist = ScoreHistory.entriesOf(scoreHistoryIndex, pkg);
      if (!hist.isEmpty()) {
        long trendNow = notifyTrendNowMs > 0L ? notifyTrendNowMs : System.currentTimeMillis();
        List<ScoreHistory.Entry> shown = ScoreHistory.withinDays(hist, trendNow, notifyTrendDays);
        if (shown.isEmpty()) {
          Views.caption(block, Lang.f("protect_history_trend_none_recent", notifyTrendDays));
        } else {
          LinearLayout trendLine = new LinearLayout(this);
          trendLine.setOrientation(LinearLayout.HORIZONTAL);
          trendLine.setGravity(Gravity.CENTER_VERTICAL);
          TextView trendText =
              Views.caption(
                  trendLine, Lang.f("protect_history_trend", ScoreHistory.shortTrend(shown)));
          trendText.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
          if (shown.size() >= 2) {
            ScoreSparklineView spark =
                new ScoreSparklineView(this, shown, ink(R.color.op_primary));
            String sparkDesc = ScoreTrend.describe(shown);
            if (!sparkDesc.isEmpty()) {
              spark.setContentDescription(
                  Lang.f("protect_history_graph_desc", sparkDesc, shown.size()));
            }
            LinearLayout.LayoutParams slp =
                new LinearLayout.LayoutParams(
                    dp(ScoreSparklineView.WIDTH_DP), dp(ScoreSparklineView.HEIGHT_DP));
            slp.setMargins(dp(8), 0, 0, 0);
            trendLine.addView(spark, slp);
          }
          block.addView(trendLine, new LinearLayout.LayoutParams(-1, -2));
        }
      }
    }

    if (installed) {
      LinearLayout row1 = pairRow(block);
      Views.button(row1, Lang.t("btn_battery"), () -> runJump(SettingsJumps.KIND_BATTERY, pkg, label));
      Views.button(row1, Lang.t("btn_autostart"), () -> runJump(SettingsJumps.KIND_AUTOSTART, pkg, label));
      LinearLayout row2 = pairRow(block);
      Views.button(row2, Lang.t("btn_notif"), () -> runJump(SettingsJumps.KIND_NOTIFICATION, pkg, label));
      Views.button(row2, Lang.t("btn_appinfo"), () -> runJump(SettingsJumps.KIND_APP_INFO, pkg, label));
    }
    parent.addView(block, new LinearLayout.LayoutParams(-1, -2));
  }

  private void removeTracked(String pkg, String label) {
    tracked = TrackerApps.remove(tracked, pkg);
    TrackingStore.save(this, tracked);
    // v0.2.8 audit: drop the removed app's score history right away. Before, the history was
    // only pruned by the next non-empty NOTIFY render, so removing the last tracked app left the
    // old app's entries inside the saved score_history_v1 value (still exported/kept).
    String pruned = ScoreHistory.removeApp(scoreHistoryRaw, pkg);
    if (!pruned.equals(scoreHistoryRaw)) {
      scoreHistoryRaw = pruned;
      saveScoreHistory();
    }
    Toast.makeText(this, Lang.f("notify_remove_toast", label), Toast.LENGTH_SHORT).show();
    render();
  }

  private void addTracked(String pkg, String label) {
    if (tracked.contains(pkg)) return;
    tracked = TrackerApps.add(tracked, pkg);
    TrackingStore.save(this, tracked);
    Toast.makeText(this, Lang.f("notify_added_toast", label), Toast.LENGTH_SHORT).show();
    render();
  }

  private void addDefaultApps() {
    List<String> merged = TrackerApps.mergeDefaults(tracked, AppCatalog.installedPackages(this));
    if (merged.size() != tracked.size()) {
      tracked = merged;
      TrackingStore.save(this, tracked);
    }
    render();
  }

  private void runJump(String kind, String pkg, String label) {
    List<SettingsJumps.JumpSpec> plan = SettingsJumps.plan(kind, pkg);
    int uid = AppCatalog.uidOf(this, pkg);
    boolean opened = false;
    boolean fellBack = false;
    for (int i = 0; i < plan.size(); i++) {
      SettingsJumps.JumpSpec spec = plan.get(i);
      Intent intent;
      if (spec.explicitComponent()) {
        intent = new Intent();
        intent.setComponent(new ComponentName(spec.componentPackage, spec.componentClass));
      } else {
        intent = new Intent(spec.action);
        if (spec.dataUri != null) intent.setData(Uri.parse(spec.dataUri));
        if (SettingsJumps.ACTION_APP_NOTIFICATION_SETTINGS.equals(spec.action)) {
          intent.putExtra(SettingsJumps.EXTRA_APP_PACKAGE, pkg);
          intent.putExtra(SettingsJumps.EXTRA_LEGACY_PACKAGE, pkg);
          if (uid > 0) intent.putExtra(SettingsJumps.EXTRA_LEGACY_UID, uid);
          intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        if (spec.fallback) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      }
      try {
        startActivity(intent);
        opened = true;
        fellBack = spec.fallback && i > 0;
        break;
      } catch (RuntimeException e) {
        // ActivityNotFoundException, SecurityException (non-exported OEM screen): try the next.
      }
    }
    if (!opened) {
      Toast.makeText(this, Lang.t("notify_jump_failed"), Toast.LENGTH_LONG).show();
    } else if (fellBack && SettingsJumps.KIND_AUTOSTART.equals(kind)) {
      Toast.makeText(this, Lang.t("notify_jump_fallback"), Toast.LENGTH_LONG).show();
    }
  }

  // ---------------------------------------------------------------- v0.2.7 score readings · history · numeric drafts

  /** v0.2.7: stores the pasted readings codec (package + two numeric readings + time only). */
  private void saveScoreReadings() {
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(P_SCORE_READINGS, ScoreReading.encode(scoreReadings))
        .apply();
  }

  /** v0.2.8: stores the score history codec (empty string removes nothing but clears the value). */
  private void saveScoreHistory() {
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(P_SCORE_HISTORY, scoreHistoryRaw == null ? "" : scoreHistoryRaw)
        .apply();
  }

  /**
   * v0.2.8: SAF save of the whole score history as a standalone JSON document (package + score +
   * time only, separate from the tracked-apps backup). The export never carries settings or
   * diagnostic records.
   */
  private void exportScoreHistoryFile() {
    if (isDestroyed() || isFinishing()) return;
    int entries = ScoreHistory.count(scoreHistoryRaw);
    if (entries <= 0) return;
    pendingHistoryJson = ScoreHistory.exportJson(scoreHistoryRaw);
    pendingHistoryApps = ScoreHistory.appCount(scoreHistoryRaw);
    pendingHistoryEntries = entries;
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(BackupFile.MIME_JSON);
    intent.putExtra(
        Intent.EXTRA_TITLE, BackupFile.suggestedHistoryName(System.currentTimeMillis()));
    try {
      startActivityForResult(intent, REQ_HISTORY_EXPORT);
    } catch (RuntimeException e) {
      pendingHistoryJson = "";
      pendingHistoryApps = 0;
      pendingHistoryEntries = 0;
      Toast.makeText(this, Lang.t("backup_file_unavailable"), Toast.LENGTH_LONG).show();
    }
  }

  /** v0.2.8: confirm before clearing the whole score history (counts shown; not undoable). */
  private void showClearScoreHistoryDialog() {
    if (isDestroyed() || isFinishing()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("protect_history_clear_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(
        Lang.f(
            "protect_history_clear_body",
            ScoreHistory.appCount(scoreHistoryRaw),
            ScoreHistory.count(scoreHistoryRaw)));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("hist_clear_ok"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          scoreHistoryRaw = "";
          saveScoreHistory();
          scoreHistorySkipNextRecord = true;
          Toast.makeText(this, Lang.t("protect_history_cleared_all"), Toast.LENGTH_SHORT).show();
          render();
        });
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** v0.2.8: clears one app's score history (from the score badge dialog); saved immediately. */
  private void clearAppScoreHistory(String pkg) {
    if (pkg == null || pkg.isEmpty()) return;
    scoreHistoryRaw = ScoreHistory.removeApp(scoreHistoryRaw, pkg);
    saveScoreHistory();
    scoreHistorySkipNextRecord = true;
    Toast.makeText(this, Lang.t("protect_history_cleared_app"), Toast.LENGTH_SHORT).show();
    render();
  }

  /** v0.2.9: persists the reserved-tracking snapshot and the just-installed notice (ui prefs). */
  private void saveReservedTracking() {
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(P_RESERVED_MISSING, reservedMissing == null ? "" : reservedMissing)
        .putString(
            P_RESERVED_NOTICE, reservedInstalledNotice == null ? "" : reservedInstalledNotice)
        .apply();
  }

  /** v0.2.9: dismisses the "reserved app installed" notice line on the Notify card. */
  private void dismissReservedNotice() {
    if (isDestroyed() || isFinishing()) return;
    reservedInstalledNotice = "";
    saveReservedTracking();
    render();
  }

  /**
   * v0.2.9: SAF open of a score-history JSON exported earlier (ACTION_OPEN_DOCUMENT). The picked
   * file is read on the worker thread, bounded to {@link BackupFile#MAX_BYTES}, then validated
   * and merged on the UI thread ({@link #applyImportedScoreHistory(String)}).
   */
  private void importScoreHistoryFile() {
    if (isDestroyed() || isFinishing()) return;
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("*/*");
    intent.putExtra(Intent.EXTRA_MIME_TYPES, BackupFile.MIME_TYPES);
    try {
      startActivityForResult(intent, REQ_HISTORY_IMPORT);
    } catch (RuntimeException e) {
      Toast.makeText(this, Lang.t("backup_file_unavailable"), Toast.LENGTH_LONG).show();
    }
  }

  /**
   * v0.2.9: validates the picked score-history JSON ({@link ScoreHistory#importJson}).
   * v0.2.10: instead of merging right away and showing a toast, the merge is previewed first
   * ({@link ScoreHistory#merge} has no side effects) and a confirmation dialog shows
   * "앱 N개 · 기록 M개 · 새로 K개 · 중복 D개"; only [병합] saves it. Cancel changes nothing.
   * Runs on the UI thread.
   */
  private void applyImportedScoreHistory(String text) {
    if (isDestroyed() || isFinishing()) return;
    ScoreHistory.ImportResult imported = ScoreHistory.importJson(text);
    if (!imported.ok()) {
      String key = "protect_history_import_" + imported.reason;
      String msg = Lang.hasKey(key) ? Lang.t(key) : Lang.t("protect_history_import_bad_json");
      Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
      return;
    }
    ScoreHistory.MergeResult preview = ScoreHistory.merge(scoreHistoryRaw, imported.history);
    // v0.2.10 audit: keptNew counts the imported entries that actually survive the caps — an
    // entry older than the stored 6 is "added" and dropped at once, so the old added>0 check
    // opened a confirm that changed nothing.
    if (preview.keptNew <= 0) {
      Toast.makeText(
              this,
              Lang.f("protect_history_import_none", imported.apps, imported.entries, preview.duplicates),
              Toast.LENGTH_LONG)
          .show();
      return;
    }
    // v0.3.6: a fresh import starts with every app included and the per-app list collapsed.
    importExcludedPkgs.clear();
    importPreviewOpen = false;
    showImportScoreHistoryConfirmDialog(imported, preview);
  }

  /**
   * v0.2.10: the pre-merge confirmation dialog — "앱 N개 · 기록 M개 · 새로 K개 · 중복 D개" (the
   * totals after merging, the new entries and the exact duplicates already saved). Only [병합]
   * applies the merge; [취소] leaves the stored history untouched. On confirm the merge is
   * recomputed against the current stored history, so a render that changed it while the dialog
   * was open can never be overwritten with a stale preview.
   */
  private void showImportScoreHistoryConfirmDialog(
      final ScoreHistory.ImportResult imported, final ScoreHistory.MergeResult preview) {
    if (isDestroyed() || isFinishing() || imported == null || preview == null) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("protect_history_import_confirm_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(
        Lang.f(
            "protect_history_import_confirm_body",
            preview.apps,
            preview.entries,
            preview.keptNew,
            preview.duplicates));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    if (preview.dropped > 0) {
      Views.caption(box, Lang.f("protect_history_import_confirm_dropped", preview.dropped));
    }
    if (imported.ignored > 0) {
      Views.caption(box, Lang.f("protect_history_import_confirm_ignored", imported.ignored));
    }
    // v0.3.6 (v0.3.5 next candidate 1): per-app merge preview — a collapsible list of
    // "기존 N개 + 새 K개 → M개" rows. Apps not in the tracked list get a check box so they can be
    // left out of this merge; unticking recomputes the summary and the final merge without them.
    final java.util.Set<String> trackedSet = new java.util.HashSet<>(tracked);
    final List<ScoreHistory.AppMergePreview> appRows =
        ScoreHistory.previewMerge(scoreHistoryRaw, imported.history, importExcludedPkgs, trackedSet);
    if (!appRows.isEmpty()) {
      Views.detailRow(
          box,
          Lang.t(
              importPreviewOpen
                  ? "protect_history_import_apps_less"
                  : "protect_history_import_apps_more"),
          Lang.f(
                  "protect_history_import_apps_toggle_a11y",
                  appRows.size(),
                  Lang.t(
                      importPreviewOpen
                          ? "protect_history_import_apps_less"
                          : "protect_history_import_apps_more"))
              + (importPreviewOpen ? Lang.t("a11y_expanded") : Lang.t("a11y_collapsed")),
          () -> {
            importPreviewOpen = !importPreviewOpen;
            showImportScoreHistoryConfirmDialog(imported, preview);
          });
      if (importPreviewOpen) {
        Views.caption(box, Lang.f("protect_history_import_apps_title", appRows.size()));
        for (ScoreHistory.AppMergePreview row : appRows) {
          final String pkg = row.pkg;
          final String appLabel = AppCatalog.labelOf(this, pkg);
          final String nameText =
              appLabel == null || appLabel.isEmpty() || appLabel.equals(pkg)
                  ? pkg
                  : appLabel + " (" + pkg + ")";
          final String lineText = nameText + " \u00b7 " + row.summaryLine();
          // v0.3.7 (v0.3.6 next candidate 2): the score change the merge brings — "기존 62 → 새
          // 87 (+25)" or "새 87 (첫 기록)" — as one more line on the app's preview row.
          final String scoreLine = row.scoreChangeLine();
          final String rowText = scoreLine.isEmpty() ? lineText : lineText + "\n" + scoreLine;
          if (row.tracked) {
            Views.caption(box, rowText);
          } else {
            final CheckBox cb = new CheckBox(this);
            cb.setText(rowText);
            cb.setTextColor(ink(R.color.op_text));
            Views.textSize(cb, Views.CAPTION + 1);
            cb.setPadding(0, dp(2), 0, dp(2));
            cb.setChecked(!importExcludedPkgs.contains(pkg));
            cb.setContentDescription(Lang.f("protect_history_import_app_untracked_desc", rowText));
            cb.setOnCheckedChangeListener(
                (btn, checked) -> {
                  if (checked) importExcludedPkgs.remove(pkg);
                  else importExcludedPkgs.add(pkg);
                  ScoreHistory.MergeResult next =
                      ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs);
                  showImportScoreHistoryConfirmDialog(imported, next);
                });
            box.addView(cb);
          }
        }
        if (!importExcludedPkgs.isEmpty()) {
          Views.caption(box, Lang.f("protect_history_import_excluded", importExcludedPkgs.size()));
        }
      }
    }
    if (preview.keptNew <= 0) {
      Views.caption(box, Lang.t("protect_history_import_all_excluded"));
    }
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    final Button mergeBtn =
        dialogButton(
            buttons,
            Lang.t("protect_history_import_confirm_ok"),
            true,
            () -> {
              if (holder[0] != null) holder[0].dismiss();
              ScoreHistory.MergeResult merged =
                  ScoreHistory.mergeExcluding(scoreHistoryRaw, imported.history, importExcludedPkgs);
              if (merged.keptNew <= 0) {
                Toast.makeText(
                        this,
                        Lang.f("protect_history_import_none", imported.apps, imported.entries, merged.duplicates),
                        Toast.LENGTH_LONG)
                    .show();
                return;
              }
              applyMergedScoreHistory(merged);
            });
    if (preview.keptNew <= 0) {
      mergeBtn.setEnabled(false);
      mergeBtn.setAlpha(0.5f);
    }
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.2.10: saves a confirmed merge — the merged history is already capped (6 per app / 60 apps /
   * 6,000 chars), and one render right after does not append a fresh baseline.
   */
  private void applyMergedScoreHistory(ScoreHistory.MergeResult merged) {
    if (merged == null || merged.keptNew <= 0) return;
    scoreHistoryRaw = merged.encoded;
    saveScoreHistory();
    // do not immediately append a fresh baseline on the render this import triggers
    scoreHistorySkipNextRecord = true;
    Toast.makeText(
            this,
            Lang.f("protect_history_imported", merged.apps, merged.entries, merged.keptNew),
            Toast.LENGTH_LONG)
        .show();
    render();
  }

  /** v0.2.7: "MM-dd HH:mm" for score history / pasted-reading captions (clamped to 2100). */
  private static String formatShortDate(long ms) {
    long t = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, ms));
    try {
      return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date(t));
    } catch (RuntimeException e) {
      return String.valueOf(t);
    }
  }

  /** v0.2.7: "MM-dd HH:mm · 62점 → …" for the newest few score-history entries. */
  private static String historyDetail(List<ScoreHistory.Entry> hist) {
    StringBuilder sb = new StringBuilder();
    for (ScoreHistory.Entry e : ScoreHistory.tail(hist, SCORE_HISTORY_DETAIL_MAX)) {
      if (sb.length() > 0) sb.append(" → ");
      sb.append(Lang.f("protect_history_entry", formatShortDate(e.atMs), e.score));
    }
    return sb.toString();
  }

  /** v0.2.7: captures the text of every bound numeric field into the draft map. */
  private void captureAllNumDrafts() {
    for (Map.Entry<String, Views.NumberControl> e : numBindings.entrySet()) {
      captureNumDraft(e.getKey(), e.getValue(), null);
    }
  }

  /**
   * v0.2.7: keeps one numeric field's typed text as a draft ("" stays — a blank box with its
   * error is a draft too); a field showing its applied value removes the draft. {@code persisted}
   * is the value already saved for a confirm-only dialog field (the alert minutes), otherwise
   * the control's own last valid value is used.
   */
  private void captureNumDraft(String id, Views.NumberControl ctl, Integer persisted) {
    if (id == null || ctl == null) return;
    String d = persisted == null ? ctl.draftForStorage() : ctl.draftForStorageAgainst(persisted);
    if (d == null) numDrafts.remove(id);
    else numDrafts.put(id, d);
  }

  /** v0.2.7: captures drafts before a re-render drops the views; the dialog draft binding stays. */
  private void captureNumDraftsForRender() {
    captureAllNumDrafts();
    java.util.Iterator<String> it = numBindings.keySet().iterator();
    while (it.hasNext()) {
      if (!DRAFT_ALERT_MIN.equals(it.next())) it.remove();
    }
  }

  /** v0.2.7: binds a numeric control to its draft slot and restores a saved draft (never applies it). */
  private void bindNumDraft(Views.NumberControl ctl, String id) {
    if (ctl == null || id == null) return;
    ctl.setDraftId(id);
    numBindings.put(id, ctl);
    String d = numDrafts.get(id);
    if (d != null) ctl.restoreDraft(d);
  }

  /** v0.2.7: writes the draft codec to prefs only when it changed. */
  private void persistNumDrafts() {
    String enc = NumberField.encodeDrafts(numDrafts);
    if (enc.equals(numDraftsSavedRaw)) return;
    numDraftsSavedRaw = enc;
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(P_NUM_DRAFTS, enc)
        .apply();
  }

  /**
   * v0.2.7: the paste dialog for the protection score's ? factors. The user pastes the PC ADB
   * output of am get-standby-bucket / cmd appops get RUN_ANY_IN_BACKGROUND; only what parses to a
   * real bucket / app-op mode is kept (package + value + time), the pasted text is not stored.
   */
  private void showPasteReadingsDialog(final String pkg, final String label) {
    if (!TrackerApps.isValidPackage(pkg)) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.f("protect_paste_dialog_title", label)), R.color.op_text);
    TextView caption = Views.caption(box, Lang.t("protect_paste_dialog_caption"));
    caption.setLineSpacing(0, 1.2f);
    dialogText(caption, R.color.op_text_secondary);
    final EditText input = new EditText(this);
    input.setHint(Lang.t("protect_paste_hint"));
    Views.textSize(input, Views.CAPTION + 1);
    input.setTextColor(ink(R.color.op_text));
    input.setHintTextColor(ink(R.color.op_text_muted));
    input.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setSingleLine(false);
    input.setMinLines(3);
    input.setMaxLines(6);
    input.setGravity(Gravity.TOP | Gravity.START);
    GradientDrawable bg = Views.rounded(this, ink(R.color.op_surface_high), 14);
    bg.setStroke(dp(1), ink(R.color.op_choice_stroke));
    input.setBackground(bg);
    input.setPadding(dp(12), dp(9), dp(12), dp(9));
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
    ilp.setMargins(0, dp(8), 0, dp(4));
    box.addView(input, ilp);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("protect_paste_apply"),
        true,
        () -> {
          String text = input.getText() == null ? "" : input.getText().toString();
          Map<String, ScoreReading.Reading> parsed =
              ScoreReading.parse(text, pkg, System.currentTimeMillis());
          if (parsed.isEmpty()) {
            Toast.makeText(MainActivity.this, Lang.t("protect_paste_none"), Toast.LENGTH_LONG)
                .show();
            return;
          }
          scoreReadings.putAll(parsed);
          saveScoreReadings();
          if (holder[0] != null) holder[0].dismiss();
          Toast.makeText(
                  MainActivity.this,
                  Lang.f("protect_paste_applied", parsed.size()),
                  Toast.LENGTH_SHORT)
              .show();
          render();
        });
    if (scoreReadings.containsKey(pkg)) {
      dialogButton(
          buttons,
          Lang.t("protect_paste_clear"),
          false,
          () -> {
            scoreReadings.remove(pkg);
            saveScoreReadings();
            if (holder[0] != null) holder[0].dismiss();
            Toast.makeText(MainActivity.this, Lang.t("protect_paste_cleared"), Toast.LENGTH_SHORT)
                .show();
            render();
          });
    }
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  // ---------------------------------------------------------------- v0.2.6 protection score actions + selected-app list

  /**
   * v0.2.6: the per-factor action dialog behind a tapped score badge. Each factor shows its
   * honest glyph + state (✓ 통과 / ✕ 조치 필요 / ? 확인 필요) and the next step: open the battery /
   * alert settings screen, or copy the read-only / allow ADB line for app-op and standby bucket.
   * Copy-only — PadGuard never runs a command.
   */
  private void showProtectScoreDialog(
      final String pkg, final String label, final ProtectionScore.Score protect) {
    if (protect == null) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.f("protect_dialog_title", label, protect.score)), R.color.op_text);
    Views.caption(box, Lang.t("protect_dialog_caption"));
    // v0.2.7: pasted readings that filled a ? factor (with when they were pasted) and the score trend.
    ScoreReading.Reading pasted = scoreReadings.get(pkg);
    if (pasted != null && pasted.hasAny()) {
      String when = formatShortDate(pasted.atMs);
      if (pasted.bucketKnown()) {
        Views.caption(
            box, Lang.f("protect_paste_bucket", ServiceDoctor.bucketName(pasted.bucket), when));
      }
      if (pasted.appOpKnown()) {
        Views.caption(
            box, Lang.f("protect_paste_appop", ServiceDoctor.appOpName(pasted.appOp), when));
      }
    }
    final AlertDialog[] holder = new AlertDialog[1];
    // v0.3.0 audit: the dialog reuses the render's decoded history map (O(1)) instead of
    // re-decoding the whole 6,000-character string every time the badge dialog opens.
    List<ScoreHistory.Entry> hist = ScoreHistory.entriesOf(scoreHistoryIndex, pkg);
    if (!hist.isEmpty()) {
      // v0.3.1: the same 전체 · 7일 · 30일 period filter as the tracked rows — the 56 dp graph
      // and the recent-entry list follow it. Display only: the stored history is never trimmed.
      final String dlgPkg = pkg;
      final String dlgLabel = label;
      final ProtectionScore.Score dlgProtect = protect;
      final long trendNow = System.currentTimeMillis();
      final List<ScoreHistory.Entry> shown =
          ScoreHistory.withinDays(hist, trendNow, notifyTrendDays);
      LinearLayout periodRow = Views.actions(box);
      final int[] periodDays = {
        ScoreHistory.TREND_ALL, ScoreHistory.TREND_7, ScoreHistory.TREND_30
      };
      final String[] periodLabels = {"notify_trend_all", "notify_trend_7", "notify_trend_30"};
      final String[] periodDescs =
          {"notify_trend_all_desc", "notify_trend_7_desc", "notify_trend_30_desc"};
      for (int i = 0; i < periodDays.length; i++) {
        final int d = periodDays[i];
        boolean active = notifyTrendDays == d;
        Button chip =
            active
                ? Views.primaryButton(
                    periodRow,
                    "✓ " + Lang.t(periodLabels[i]),
                    () -> {
                      boolean changed = notifyTrendDays != ScoreHistory.sanitizeTrendDays(d);
                      if (holder[0] != null) holder[0].dismiss();
                      if (changed) setNotifyTrendDays(d);
                      showProtectScoreDialog(dlgPkg, dlgLabel, dlgProtect);
                    })
                : Views.button(
                    periodRow,
                    Lang.t(periodLabels[i]),
                    () -> {
                      boolean changed = notifyTrendDays != ScoreHistory.sanitizeTrendDays(d);
                      if (holder[0] != null) holder[0].dismiss();
                      if (changed) setNotifyTrendDays(d);
                      showProtectScoreDialog(dlgPkg, dlgLabel, dlgProtect);
                    });
        Views.chipState(chip, Lang.t(periodDescs[i]), active);
      }
      if (shown.isEmpty()) {
        Views.caption(box, Lang.f("protect_history_trend_none_recent", notifyTrendDays));
      } else {
        Views.caption(box, Lang.f("protect_history_trend", ScoreHistory.shortTrend(shown)));
        String detail = historyDetail(shown);
        if (!detail.isEmpty()) Views.caption(box, Lang.f("protect_history_detail", detail));
        // v0.3.1: the period's highest and lowest recorded score in one compact caption.
        int hi = ScoreHistory.maxScore(shown);
        int lo = ScoreHistory.minScore(shown);
        if (hi >= 0 && lo >= 0) {
          Views.caption(box, Lang.f("protect_history_range", hi, lo));
        }
        // v0.2.9: mini line graph of the recent trend (flat solid single colour, 0% gradient).
        if (shown.size() >= 2) {
          ScoreTrendView trend =
              new ScoreTrendView(
                  this, shown, ink(R.color.op_primary), ink(R.color.op_text_muted));
          String trendDesc = ScoreTrend.describe(shown);
          if (!trendDesc.isEmpty()) {
            trend.setContentDescription(
                Lang.f("protect_history_graph_desc", trendDesc, shown.size()));
          }
          LinearLayout.LayoutParams glp =
              new LinearLayout.LayoutParams(-1, dp(ScoreTrendView.HEIGHT_DP));
          glp.setMargins(0, dp(4), 0, dp(4));
          box.addView(trend, glp);
        }
      }
    }
    for (final ProtectionScore.Factor f : ProtectionScore.actionPlan(protect, pkg)) {
      Views.divider(box);
      TextView head = new TextView(this);
      head.setText(f.glyph() + " " + Lang.t(f.key) + " · " + Lang.t(f.stateKey));
      Views.textSize(head, UiMetrics.DIALOG_BODY_SP);
      head.setTypeface(Views.medium());
      dialogText(
          head, f.ok ? R.color.op_success : (f.known ? R.color.op_danger : R.color.op_warning));
      if (!f.actions.isEmpty()) {
        // factor action buttons live with their factor row (Views.actions: stacked on phones)
        LinearLayout row = Views.actions(box);
        for (final ProtectionScore.FactorAction a : f.actions) {
          if (ProtectionScore.ACTION_COPY.equals(a.kind)) {
            final Button[] self = new Button[1];
            Button b =
                Views.button(
                    row,
                    Lang.t(a.labelKey),
                    () -> copyFromButton(self[0], a.command, Lang.t("protect_action_copied")));
            b.setEnabled(!a.command.isEmpty());
            self[0] = b;
          } else {
            Views.button(
                row,
                Lang.t(a.labelKey),
                () -> {
                  if (holder[0] != null) holder[0].dismiss();
                  runJump(
                      ProtectionScore.ACTION_JUMP_BATTERY.equals(a.kind)
                          ? SettingsJumps.KIND_BATTERY
                          : SettingsJumps.KIND_NOTIFICATION,
                      pkg,
                      label);
                });
          }
        }
      }
    }
    // v0.2.7: fill the ? factors with a reading pasted from PC ADB (dialog on top of this one).
    Views.divider(box);
    LinearLayout pasteRow = Views.actions(box);
    Views.button(
        pasteRow,
        Lang.t("protect_action_paste"),
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          showPasteReadingsDialog(pkg, label);
        });
    // v0.2.8: clear only this app's score history (per-app delete next to the global one).
    if (!hist.isEmpty()) {
      Views.button(
          pasteRow,
          Lang.t("protect_history_clear_app"),
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            clearAppScoreHistory(pkg);
          });
    }
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** v0.2.6: checked packages of the selection export dialog, in list order. */
  private static List<String> checkedSelectionPackages(boolean[] checked, String[] pkgs) {
    List<String> out = new ArrayList<>();
    if (checked == null || pkgs == null) return out;
    for (int i = 0; i < pkgs.length && i < checked.length; i++) {
      if (checked[i] && pkgs[i] != null) out.add(pkgs[i]);
    }
    return out;
  }

  /**
   * v0.2.6 (issue #1 round 3): pick apps and export a selected list of package + name only —
   * the included app names are visible before exporting, and the list holds nothing else.
   */
  private void showSelectionExportDialog() {
    if (isDestroyed() || isFinishing()) return;
    List<AppCatalog.App> candidates = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (AppCatalog.App a : AppCatalog.installed(this)) {
      if (a != null && a.pkg != null && seen.add(a.pkg)) candidates.add(a);
    }
    for (String pkg : tracked) {
      if (pkg == null || !seen.add(pkg)) continue;
      if (AppCatalog.isInstalled(this, pkg)) {
        candidates.add(new AppCatalog.App(pkg, AppCatalog.labelOf(this, pkg)));
      }
    }
    java.util.Collections.sort(
        candidates,
        (a, b) -> {
          int c = a.label.compareToIgnoreCase(b.label);
          return c != 0 ? c : a.pkg.compareTo(b.pkg);
        });
    final int n = candidates.size();
    final String[] pkgs = new String[n];
    final String[] labels = new String[n];
    final boolean[] checked = new boolean[n];
    final Map<String, String> labelMap = new HashMap<>();
    for (int i = 0; i < n; i++) {
      pkgs[i] = candidates.get(i).pkg;
      labels[i] = candidates.get(i).label;
      labelMap.put(pkgs[i], labels[i]);
      checked[i] = tracked.contains(pkgs[i]);
    }
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("selected_dialog_title")), R.color.op_text);
    Views.caption(box, Lang.t("selected_dialog_caption"));
    final TextView preview = Views.caption(box, "");
    final AlertDialog[] holder = new AlertDialog[1];
    final Button[] actionButtons = new Button[2];
    final Runnable refresh =
        () -> {
          List<String> chosen = checkedSelectionPackages(checked, pkgs);
          if (chosen.isEmpty()) {
            preview.setText(Lang.t("selected_preview_empty"));
          } else {
            preview.setText(
                Lang.f(
                    "selected_preview_label",
                    chosen.size(),
                    TrackerBackup.examples(
                        TrackerBackup.selectionNames(chosen, labelMap), 5)));
          }
          if (actionButtons[0] != null) actionButtons[0].setEnabled(!chosen.isEmpty());
          if (actionButtons[1] != null) actionButtons[1].setEnabled(!chosen.isEmpty());
        };
    if (n == 0) {
      Views.caption(box, Lang.t("selected_preview_empty"));
    }
    for (int i = 0; i < n; i++) {
      final int idx = i;
      CheckBox cb = new CheckBox(this);
      cb.setText(labels[i] + " — " + pkgs[i]);
      Views.textSize(cb, Views.BODY - 1);
      cb.setTextColor(ink(R.color.op_text));
      cb.setMinHeight(dp(48));
      cb.setPadding(0, dp(4), 0, dp(4));
      cb.setChecked(checked[i]);
      cb.setOnCheckedChangeListener(
          (buttonView, isChecked) -> {
            checked[idx] = isChecked;
            refresh.run();
          });
      box.addView(cb, new LinearLayout.LayoutParams(-1, -2));
    }
    LinearLayout buttons = dialogButtons();
    Button copyBtn =
        Views.primaryButton(
            buttons,
            Lang.t("selected_copy_btn"),
            () -> {
              List<String> chosen = checkedSelectionPackages(checked, pkgs);
              if (chosen.isEmpty()) return;
              copyFromButton(
                  actionButtons[0],
                  TrackerBackup.exportSelectionJson(chosen, labelMap),
                  Lang.f("selected_copied", chosen.size()));
            });
    actionButtons[0] = copyBtn;
    Button fileBtn =
        Views.button(
            buttons,
            Lang.t("selected_file_btn"),
            () -> {
              List<String> chosen = checkedSelectionPackages(checked, pkgs);
              if (chosen.isEmpty()) return;
              pendingSelectionJson = TrackerBackup.exportSelectionJson(chosen, labelMap);
              pendingSelectionCount = chosen.size();
              Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
              intent.addCategory(Intent.CATEGORY_OPENABLE);
              intent.setType(BackupFile.MIME_JSON);
              intent.putExtra(
                  Intent.EXTRA_TITLE,
                  BackupFile.suggestedSelectionName(System.currentTimeMillis()));
              try {
                startActivityForResult(intent, REQ_SELECTION_EXPORT);
              } catch (RuntimeException e) {
                pendingSelectionJson = "";
                pendingSelectionCount = 0;
                Toast.makeText(this, Lang.t("backup_file_unavailable"), Toast.LENGTH_LONG).show();
              }
            });
    actionButtons[1] = fileBtn;
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    refresh.run();
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.2.6 (issue #1 round 3), v0.2.8: import preview of a selected list — 새로 추가 / 이미 추적
   * 중 / 이 기기에 없음. v0.2.8 adds per-item checkboxes: newly added (installed, not tracked)
   * apps start ticked, and a not-installed app can be ticked to reserve it in the tracked list
   * (checked automatically once installed). Cancelling changes nothing and applying the same
   * list twice adds no duplicate. No settings or results move over.
   */
  private void showSelectionImportDialog(final TrackerBackup.Result result) {
    final List<String> installed = AppCatalog.installedPackages(this);
    final TrackerBackup.SelectionPreview preview =
        TrackerBackup.classify(tracked, result, installed);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("selected_import_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(
        Lang.f("selected_import_body", result.packages.size(), result.ignored, tracked.size()));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    if (result.exportedAt != null && !result.exportedAt.isEmpty()) {
      dialogText(
          Views.caption(box, Lang.f("backup_dialog_exported", result.exportedAt)),
          R.color.op_text_muted);
    }
    for (String line : TrackerBackup.previewLines(preview)) {
      dialogText(Views.caption(box, line), R.color.op_text_secondary);
    }
    final List<String> candidates = preview.checkablePackages();
    final int shown = Math.min(candidates.size(), TrackerBackup.MAX_CHECK_ITEMS);
    final AlertDialog[] holder = new AlertDialog[1];
    final Button[] addButton = new Button[1];
    final TextView selectionPreview = Views.caption(box, "");
    final boolean[] checked = new boolean[shown];
    final Runnable refresh =
        () -> {
          List<String> ticked = new ArrayList<>();
          for (int i = 0; i < shown; i++) {
            if (checked[i]) ticked.add(candidates.get(i));
          }
          List<String> selected = TrackerBackup.selectedPackages(preview, ticked, shown);
          if (selected.isEmpty()) {
            selectionPreview.setText(Lang.t("selected_preview_empty"));
          } else {
            selectionPreview.setText(
                Lang.f(
                    "selected_preview_label",
                    selected.size(),
                    TrackerBackup.examples(
                        TrackerBackup.selectionNames(selected, preview.labels), 4)));
          }
          if (addButton[0] != null) {
            addButton[0].setText(Lang.f("selected_add_checked_btn", selected.size()));
            addButton[0].setEnabled(!selected.isEmpty());
            addButton[0].setAlpha(selected.isEmpty() ? 0.5f : 1f);
          }
        };
    if (shown > 0) {
      TextView checkCaption = Views.caption(box, Lang.t("selected_import_check_caption"));
      checkCaption.setLineSpacing(0, 1.18f);
      dialogText(checkCaption, R.color.op_text_secondary);
      for (int i = 0; i < shown; i++) {
        final int idx = i;
        final String pkg = candidates.get(i);
        final boolean isNew = preview.newlyAdded.contains(pkg);
        CheckBox cb = new CheckBox(this);
        String text = preview.labelOf(pkg) + " — " + pkg;
        if (!isNew) text += " · " + Lang.t("selected_reserved_tag");
        cb.setText(text);
        Views.textSize(cb, Views.BODY - 1);
        cb.setTextColor(ink(R.color.op_text));
        cb.setMinHeight(dp(48));
        cb.setPadding(0, dp(4), 0, dp(4));
        checked[i] = isNew;
        cb.setChecked(isNew);
        cb.setOnCheckedChangeListener(
            (buttonView, isChecked) -> {
              checked[idx] = isChecked;
              refresh.run();
            });
        box.addView(cb, new LinearLayout.LayoutParams(-1, -2));
      }
      if (candidates.size() > shown) {
        int shownNew = 0;
        for (int i = 0; i < shown; i++) if (preview.newlyAdded.contains(candidates.get(i))) shownNew++;
        Views.caption(
            box,
            Lang.f(
                "selected_import_overflow",
                shown,
                Math.max(0, preview.newlyAdded.size() - shownNew)));
      }
      box.addView(selectionPreview, new LinearLayout.LayoutParams(-1, -2));
    } else {
      dialogText(Views.caption(box, Lang.t("selected_nothing_to_add")), R.color.op_text_muted);
    }
    LinearLayout buttons = dialogButtons();
    if (shown > 0) {
      Button addBtn =
          Views.primaryButton(
              buttons,
              Lang.f("selected_add_checked_btn", preview.newlyAdded.size()),
              () -> {
                List<String> ticked = new ArrayList<>();
                for (int i = 0; i < shown; i++) {
                  if (checked[i]) ticked.add(candidates.get(i));
                }
                List<String> selected = TrackerBackup.selectedPackages(preview, ticked, shown);
                if (selected.isEmpty()) return;
                if (holder[0] != null) holder[0].dismiss();
                applySelectionPreview(preview, selected);
              });
      addButton[0] = addBtn;
      refresh.run();
    }
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.2.8: applies the per-item selection of a selection preview — newly added apps and any
   * ticked not-installed app (reserved tracking) are merged into the tracked list, idempotently.
   */
  private void applySelectionPreview(
      TrackerBackup.SelectionPreview preview, List<String> selected) {
    List<String> merged = TrackerBackup.applySelection(tracked, preview, selected);
    int added = merged.size() - tracked.size();
    tracked = merged;
    TrackingStore.save(this, tracked);
    backupInput = "";
    backupExportNotice = "";
    Toast.makeText(this, Lang.f("selected_added_toast", added), Toast.LENGTH_SHORT).show();
    render();
  }

  // ---------------------------------------------------------------- v0.2.1 alert arrival comparison (issue #1)

  /**
   * v0.2.1 (issue #1 priority): "절전 설정 전후 알림 도착 비교" card on the NOTIFY tab. For every
   * installed tracked app it shows 변경 전 and 변경 후 side by side with one of the four result
   * states (미측정 · 도착 · 지연 · 미도착), the measured time, the screen-off minutes, the device
   * and the OS. Completely separate from the Service Doctor settings verdict: this card reads no
   * settings check, and a green settings row never changes a result. No notification content is
   * read or stored, and copying a command never records anything — only the user's [저장] in the
   * record dialog does.
   */
  private void buildAlertCompareCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card,
        Lang.t("alert_compare_overline"),
        Lang.t("alert_compare_title"),
        Lang.t("alert_compare_summary"));
    final List<String> apps = trackedInstalledPackages();
    AlertCompare.Summary sum = AlertCompare.summarize(alertCompareRaw, apps);
    // The four-state tally is plain wrapping text (not a single-line settings pill): it is a
    // neutral record, never a pass/fail verdict, and long translations must not be ellipsized.
    TextView counts = Views.body(card, AlertCompare.summaryLine(sum));
    counts.setTypeface(Views.medium());
    counts.setTextColor(ink(R.color.op_text));
    Views.caption(card, AlertCompare.comparedLine(sum));
    // v0.2.4: alert heartbeat linked into the comparison card (same codec as the ADB card block).
    AlertCompare.Heartbeat hb = AlertCompare.decodeHeartbeat(alertHeartbeatRaw);
    Views.caption(card, AlertCompare.heartbeatLine(hb, TimeZone.getDefault()));
    // v0.2.5 (v0.2.4 candidate 2): link the heartbeat to the latest after-measurement and flag a
    // heartbeat older than 24 hours with a re-check hint.
    if (hb.recorded()) {
      long hbNow = System.currentTimeMillis();
      long latestAfter = AlertCompare.latestAfterMeasuredAtMs(alertCompareRaw, apps);
      Views.caption(
          card, AlertCompare.heartbeatLinkLine(hb, latestAfter, hbNow, TimeZone.getDefault()));
    }
    Views.callout(
        card,
        Views.Tone.INFO,
        Lang.t("alert_compare_honest_title"),
        Lang.t("alert_compare_honest_body"));
    if (apps.isEmpty()) {
      Views.caption(card, Lang.t("alert_compare_empty"));
    } else {
      List<AlertCompare.Entry> records = AlertCompare.entries(alertCompareRaw);
      for (int i = 0; i < apps.size(); i++) {
        final String pkg = apps.get(i);
        if (i > 0) Views.divider(card);
        AlertCompare.Entry e = AlertCompare.find(records, pkg);
        AlertCompare.Record before = e == null ? AlertCompare.unmeasured() : e.before;
        AlertCompare.Record after = e == null ? AlertCompare.unmeasured() : e.after;
        addAlertCompareApp(card, pkg, alertCompareLabel(pkg), before, after);
      }
    }
    Views.caption(card, Lang.t("alert_compare_separate"));
    LinearLayout row = Views.actions(card);
    copyButton(row, Lang.t("alert_copy_btn"), alertCompareShareText(), Lang.t("alert_copied"));
    Views.button(row, Lang.t("alert_share_btn"), this::shareAlertCompare);
  }

  /** Live app label for the comparison card (snapshot from the tracked list first). */
  private String alertCompareLabel(String pkg) {
    TrackedRow snap = trackedRows == null ? null : trackedRows.get(pkg);
    if (snap != null && snap.label != null && !snap.label.isEmpty()) return snap.label;
    String label = AppCatalog.labelOf(this, pkg);
    return label == null || label.isEmpty() ? pkg : label;
  }

  /** One app in the comparison card: name, two phase rows side by side, pair line and buttons. */
  private void addAlertCompareApp(
      LinearLayout card,
      final String pkg,
      final String label,
      final AlertCompare.Record before,
      final AlertCompare.Record after) {
    TextView name = new TextView(this);
    name.setText(label);
    Views.textSize(name, Views.BODY);
    name.setTypeface(Views.medium());
    name.setTextColor(ink(R.color.op_text));
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.END);
    card.addView(name, new LinearLayout.LayoutParams(-1, -2));
    Views.caption(card, pkg);
    addAlertComparePhase(card, AlertCompare.PHASE_BEFORE, before);
    addAlertComparePhase(card, AlertCompare.PHASE_AFTER, after);
    Views.caption(card, AlertCompare.pairLine(before, after));
    LinearLayout btns = pairRow(card);
    Views.button(
        btns,
        Lang.t("alert_btn_before"),
        () ->
            showAlertRecordDialog(
                pkg,
                label,
                AlertCompare.PHASE_BEFORE,
                before.state,
                before.measured() ? before.screenOffMin : AlertCompare.DEFAULT_SCREEN_OFF_MIN));
    Views.button(
        btns,
        Lang.t("alert_btn_after"),
        () ->
            showAlertRecordDialog(
                pkg,
                label,
                AlertCompare.PHASE_AFTER,
                after.state,
                after.measured() ? after.screenOffMin : AlertCompare.DEFAULT_SCREEN_OFF_MIN));
  }

  /** One phase row: phase name · colored result pill · measured time / screen-off minutes. */
  private void addAlertComparePhase(
      LinearLayout parent, int phase, AlertCompare.Record rec) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(8), 0, dp(2));
    TextView phaseView = new TextView(this);
    phaseView.setText(AlertCompare.phaseLabel(phase));
    Views.textSize(phaseView, Views.CAPTION + 1);
    phaseView.setTypeface(Views.medium());
    phaseView.setTextColor(ink(R.color.op_text_secondary));
    row.addView(phaseView, new LinearLayout.LayoutParams(dp(62), -2));
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
    plp.setMargins(0, 0, dp(8), 0);
    row.addView(
        Views.levelPill(
            this, AlertCompare.stateLevel(rec.state), AlertCompare.stateLabel(rec.state)),
        plp);
    TextView detail = new TextView(this);
    detail.setText(AlertCompare.recordDetail(rec, TimeZone.getDefault()));
    Views.textSize(detail, Views.CAPTION);
    detail.setTextColor(ink(R.color.op_text_secondary));
    detail.setLineSpacing(0, 1.14f);
    row.addView(detail, new LinearLayout.LayoutParams(0, -2, 1f));
    parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    if (rec.measured()) Views.caption(parent, AlertCompare.recordEnv(rec));
  }

  /**
   * v0.2.1: the record dialog for one app / phase. Only chips exist — the four result states and
   * five screen-off durations — with no text field at all, so no alert content can ever be typed,
   * read or stored. Picking another chip reopens the dialog with the new draft (same pattern as
   * the terminal chips in the full ADB script dialog); nothing changes until [저장]. [닫기]
   * leaves the stored record untouched.
   */
  private void showAlertRecordDialog(
      final String pkg,
      final String label,
      final int phase,
      final int draftState,
      final int draftMin) {
    if (isDestroyed() || isFinishing()) return;
    if (!TrackerApps.isValidPackage(pkg) || !AlertCompare.validPhase(phase)) return;
    final int selState =
        AlertCompare.validState(draftState) ? draftState : AlertCompare.STATE_UNMEASURED;
    final int selMin =
        AlertCompare.validDuration(draftMin) ? draftMin : AlertCompare.DEFAULT_SCREEN_OFF_MIN;
    // v0.2.5: the number itself can be tapped and typed on the numeric keypad; out-of-range text
    // shows an inline error and blocks [저장] until it is corrected.
    final int[] chosenMin = {selMin};
    final String device = AlertCompare.deviceLabel(Build.MANUFACTURER, Build.MODEL);
    final String os =
        AlertCompare.osLabel(detectedOem(), Build.VERSION.RELEASE, Build.VERSION.SDK_INT);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("alert_dialog_overline")), R.color.op_primary);
    dialogText(
        Views.title(box, Lang.f("alert_dialog_title", AlertCompare.phaseLabel(phase), label)),
        R.color.op_text);
    TextView body = Views.caption(box, Lang.t("alert_dialog_body"));
    body.setLineSpacing(0, 1.2f);
    dialogText(body, R.color.op_text_secondary);
    dialogText(Views.caption(box, Lang.f("alert_dialog_env", device, os)), R.color.op_text_muted);
    final AlertDialog[] holder = new AlertDialog[1];
    dialogText(Views.subheading(box, Lang.t("alert_dialog_state_title")), R.color.op_text);
    final int[] states = {
      AlertCompare.STATE_UNMEASURED,
      AlertCompare.STATE_ARRIVED,
      AlertCompare.STATE_DELAYED,
      AlertCompare.STATE_MISSED
    };
    LinearLayout stateRow1 = dialogChoiceRow(box);
    LinearLayout stateRow2 = dialogChoiceRow(box);
    for (int i = 0; i < states.length; i++) {
      final int st = states[i];
      boolean selected = selState == st;
      LinearLayout target = i < 2 ? stateRow1 : stateRow2;
      Runnable pick =
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            showAlertRecordDialog(pkg, label, phase, st, chosenMin[0]);
          };
      Button chip =
          selected
              ? Views.primaryButton(target, AlertCompare.stateLabel(st), pick)
              : Views.button(target, AlertCompare.stateLabel(st), pick);
      Views.chipState(chip, AlertCompare.stateLabel(st), selected);
    }
    dialogText(Views.subheading(box, Lang.t("alert_dialog_duration_title")), R.color.op_text);
    LinearLayout durRow1 = dialogChoiceRow(box);
    LinearLayout durRow2 = dialogChoiceRow(box);
    for (int i = 0; i < AlertCompare.DURATION_CHOICES.length; i++) {
      final int min = AlertCompare.DURATION_CHOICES[i];
      boolean selected = selMin == min;
      LinearLayout target = i < 3 ? durRow1 : durRow2;
      Runnable pick =
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            showAlertRecordDialog(pkg, label, phase, selState, min);
          };
      String durLabel = Lang.f("alert_duration_min", min);
      Button chip =
          selected
              ? Views.primaryButton(target, durLabel, pick)
              : Views.button(target, durLabel, pick);
      Views.chipState(chip, durLabel, selected);
    }
    // v0.2.5 steering: numeric field with −/+ 1-minute steps, tap-to-type on the numeric keypad,
    // and an explicit inline error with the allowed range for an out-of-range entry.
    final Views.NumberControl minControl =
        Views.numberControl(
            box,
            selMin,
            1,
            AlertCompare.MAX_SCREEN_OFF_MIN,
            1,
            Lang.t("alert_min_label"),
            value -> {
              chosenMin[0] = value;
            });
    // v0.2.7: restore typed-but-unconfirmed minutes as a draft and keep it when the dialog closes
    // without saving (rotation, language switch, back key). Never applied by itself.
    bindNumDraft(minControl, DRAFT_ALERT_MIN);
    if (numDrafts.containsKey(DRAFT_ALERT_MIN)) chosenMin[0] = minControl.value();
    final boolean[] minSaved = {false};
    TextView note = Views.caption(box, Lang.t("alert_dialog_copy_note"));
    note.setLineSpacing(0, 1.2f);
    dialogText(note, R.color.op_text_muted);
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("alert_dialog_save"),
        true,
        () -> {
          if (selState != AlertCompare.STATE_UNMEASURED && !minControl.checkForConfirm()) {
            Toast.makeText(
                    MainActivity.this,
                    NumberField.errorText(
                        Lang.t("alert_min_label"), 1, AlertCompare.MAX_SCREEN_OFF_MIN),
                    Toast.LENGTH_LONG)
                .show();
            return;
          }
          AlertCompare.Record rec;
          if (selState == AlertCompare.STATE_UNMEASURED) {
            rec = AlertCompare.unmeasured();
          } else {
            rec =
                AlertCompare.measured(
                    selState,
                    System.currentTimeMillis(),
                    minControl.value(),
                    AlertCompare.deviceLabel(Build.MANUFACTURER, Build.MODEL),
                    AlertCompare.osLabel(
                        detectedOem(), Build.VERSION.RELEASE, Build.VERSION.SDK_INT));
          }
          if (rec == null) {
            Toast.makeText(MainActivity.this, Lang.t("alert_record_failed"), Toast.LENGTH_LONG)
                .show();
            return;
          }
          // v0.2.3 audit: verify the record really reads back from the stored text before
          // claiming it was saved (the 64-app / 32KB capacity limit used to drop a new app's
          // record silently while the toast still said saved).
          String nextEncoded = AlertCompare.withRecord(alertCompareRaw, pkg, phase, rec);
          if (!AlertCompare.stored(nextEncoded, pkg, phase, rec)
              || !saveAlertCompare(nextEncoded)) {
            Toast.makeText(MainActivity.this, Lang.t("alert_record_failed"), Toast.LENGTH_LONG)
                .show();
            return;
          }
          minSaved[0] = true;
          numDrafts.remove(DRAFT_ALERT_MIN);
          numBindings.remove(DRAFT_ALERT_MIN);
          persistNumDrafts();
          if (holder[0] != null) holder[0].dismiss();
          Toast.makeText(
                  MainActivity.this,
                  Lang.t(rec.measured() ? "alert_record_saved" : "alert_record_cleared"),
                  Toast.LENGTH_SHORT)
              .show();
          render();
        });
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    dialogDismissHook =
        () -> {
          if (!minSaved[0]) {
            captureNumDraft(DRAFT_ALERT_MIN, minControl, selMin);
            persistNumDrafts();
          }
        };
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** One equal-weight chip row inside a dialog box (not the pinned footer). */
  /** v1.0.2: a choice-chip row inside a dialog — the same equal-weight Views.actions row. */
  private LinearLayout dialogChoiceRow(LinearLayout box) {
    return Views.actions(box);
  }

  /** v0.2.1: persists the alert-arrival record ({@link AlertCompare} codec) in "ui" prefs. */
  private boolean saveAlertCompare(String encoded) {
    String next = encoded == null ? "" : encoded;
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_ALERT_COMPARE, next)
          .apply();
    } catch (RuntimeException e) {
      return false;
    }
    alertCompareRaw = next;
    return true;
  }

  /** v0.2.1: the masked comparison summary for this device's tracked apps. */
  private String alertCompareShareText() {
    List<String> apps = trackedInstalledPackages();
    Map<String, String> labels = new HashMap<>();
    for (String pkg : apps) labels.put(pkg, alertCompareLabel(pkg));
    return AlertCompare.shareSummary(
        versionLabel(),
        alertCompareRaw,
        apps,
        labels,
        System.currentTimeMillis(),
        TimeZone.getDefault(),
        alertHeartbeatRaw);
  }

  /** v0.2.1: shares the masked comparison summary (falls back to copying when no handler). */
  private void shareAlertCompare() {
    final String report = alertCompareShareText();
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, Lang.t("alert_share_chooser"));
      send.putExtra(Intent.EXTRA_TEXT, report);
      if (send.resolveActivity(getPackageManager()) == null) {
        copyText(report, Lang.t("alert_copied"));
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("alert_share_chooser")));
    } catch (RuntimeException e) {
      copyText(report, Lang.t("alert_copied"));
    }
  }

  private void buildAddAppCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("notify_add_overline"), Lang.t("notify_add_title"), Lang.t("notify_add_summary"));

    final EditText search = new EditText(this);
    search.setHint(Lang.t("notify_search_hint"));
    Views.textSize(search, Views.BODY);
    search.setTextColor(ink(R.color.op_text));
    search.setHintTextColor(ink(R.color.op_text_muted));
    search.setSingleLine(true);
    search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
    GradientDrawable bg = Views.rounded(this, ink(R.color.op_surface_high), 14);
    bg.setStroke(dp(1), ink(R.color.op_choice_stroke));
    search.setBackground(bg);
    search.setPadding(dp(14), dp(10), dp(14), dp(10));
    search.setMinHeight(dp(UiMetrics.SEARCH_FIELD_HEIGHT_DP));
    search.setText(notifyQuery);
    if (notifyQuery != null && !notifyQuery.isEmpty()) {
      search.setSelection(notifyQuery.length());
    }
    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
    slp.setMargins(0, dp(6), 0, dp(6));
    card.addView(search, slp);

    final LinearLayout results = new LinearLayout(this);
    results.setOrientation(LinearLayout.VERTICAL);
    card.addView(results, new LinearLayout.LayoutParams(-1, -2));

    populateSearchResults(results, notifyQuery);
    search.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            notifyQuery = s == null ? "" : s.toString();
            populateSearchResults(results, notifyQuery);
          }
        });
  }

  private void populateSearchResults(LinearLayout results, String query) {
    results.removeAllViews();
    String q = query == null ? "" : query.trim();
    if (q.isEmpty()) {
      results.addView(searchCaption(Lang.t("notify_search_empty")));
      return;
    }
    List<AppCatalog.App> apps = AppCatalog.installed(this);
    List<AppCatalog.App> matches = new ArrayList<>();
    for (AppCatalog.App a : apps) {
      if (AppCatalog.matches(a, q)) matches.add(a);
    }
    if (matches.isEmpty()) {
      results.addView(searchCaption(Lang.t("notify_search_none")));
      return;
    }
    final int limit = 20;
    int shown = Math.min(limit, matches.size());
    for (int i = 0; i < shown; i++) {
      AppCatalog.App a = matches.get(i);
      if (i > 0) {
        View line = new View(this);
        line.setBackgroundColor(ink(R.color.op_outline));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)));
        lp.setMargins(0, dp(2), 0, dp(2));
        results.addView(line, lp);
      }
      results.addView(searchResultRow(a, tracked.contains(a.pkg)));
    }
    if (matches.size() > shown) {
      results.addView(searchCaption(Lang.f("notify_search_all_caption", apps.size())));
    }
  }

  private TextView searchCaption(String text) {
    TextView t = new TextView(this);
    t.setText(text);
    Views.textSize(t, Views.CAPTION + 1);
    t.setTextColor(ink(R.color.op_text_muted));
    t.setLineSpacing(0, 1.16f);
    t.setPadding(0, dp(8), 0, dp(6));
    return t;
  }

  private View searchResultRow(final AppCatalog.App app, boolean added) {
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(UiMetrics.SEARCH_ROW_HEIGHT_DP));
    row.setPadding(0, dp(6), 0, dp(6));

    int iconSize = dp(32);
    ImageView icon = new ImageView(this);
    GradientDrawable iconBg = Views.rounded(this, ink(R.color.op_surface_high), 10);
    iconBg.setStroke(dp(1), ink(R.color.op_outline));
    Drawable d = AppCatalog.iconOf(this, app.pkg);
    if (d != null) {
      icon.setImageDrawable(d);
      icon.setPadding(dp(4), dp(4), dp(4), dp(4));
    } else {
      icon.setImageResource(R.drawable.op_ic_tab_notify);
      icon.setImageTintList(ColorStateList.valueOf(ink(R.color.op_text_muted)));
      icon.setPadding(dp(8), dp(8), dp(8), dp(8));
    }
    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
    icon.setBackground(iconBg);
    icon.setClipToOutline(true);
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(iconSize, iconSize);
    ilp.setMargins(0, 0, dp(12), 0);
    row.addView(icon, ilp);

    LinearLayout words = new LinearLayout(this);
    words.setOrientation(LinearLayout.VERTICAL);
    TextView name = new TextView(this);
    name.setText(app.label);
    Views.textSize(name, Views.BODY);
    name.setTypeface(Views.medium());
    name.setTextColor(ink(R.color.op_text));
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.END);
    words.addView(name);
    TextView pk = new TextView(this);
    pk.setText(app.pkg);
    Views.textSize(pk, Views.LABEL);
    pk.setTypeface(Typeface.MONOSPACE);
    pk.setTextColor(ink(R.color.op_text_muted));
    pk.setSingleLine(true);
    pk.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    pk.setPadding(0, dp(2), 0, 0);
    words.addView(pk);
    LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, -2, 1f);
    wlp.setMargins(0, 0, dp(10), 0);
    row.addView(words, wlp);

    if (added) {
      row.addView(
          Views.chip(
              this, Lang.t("notify_already_added"), R.color.op_text_secondary, R.color.op_surface_high));
    } else {
      View addBtn =
          Views.tonalTextButton(
              this,
              Lang.t("notify_add_btn"),
              R.drawable.op_ic_add,
              Lang.f("notify_added_toast", app.label),
              () -> addTracked(app.pkg, app.label));
      row.addView(addBtn);
    }
    return row;
  }

  private void buildColorOsTipsCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("notify_tips_overline"), Lang.t("notify_tips_title"), Lang.t("notify_tips_summary"));
    card = Views.disclosure(card, Lang.t("more_details"), "coloros_tips_details", false);

    Views.subheading(card, Lang.t("tip_lock_title"));
    Views.body(card, Lang.t("tip_lock_body"));
    Views.subheading(card, Lang.t("tip_autostart_title"));
    Views.body(card, Lang.t("tip_autostart_body"));
    subheadingWithHelp(card, Lang.t("tip_athena_title"), Glossary.ATHENA);
    Views.body(card, Lang.t("tip_athena_body"));
    // v0.0.4: read-only Athena status pill (su probe). 활성 / 비활성화됨 / 미확인 — never auto-changed.
    String athenaPill =
        athenaLoading && athenaStatus == PhantomProcess.ATHENA_UNKNOWN
            ? "tip_athena_status_checking"
            : PhantomProcess.athenaLabelKey(athenaStatus);
    Readiness.Level athenaLevel =
        athenaStatus == PhantomProcess.ATHENA_ENABLED
            ? Readiness.Level.WARN
            : athenaStatus == PhantomProcess.ATHENA_DISABLED
                ? Readiness.Level.OK
                : Readiness.Level.INFO;
    pillRow(card, Lang.t("tip_athena_status_label"), Lang.t(athenaPill), athenaLevel);
    Views.caption(card, Lang.t("tip_athena_status_caption"));
    if (!PhantomGuard.rootCached(this) && !guardLoading) {
      Views.caption(card, Lang.t("tip_athena_need_root"));
    }
    Views.output(
        card, Lang.f("tip_athena_output", ATHENA_DISABLE_CMD, ATHENA_ENABLE_CMD));
    Views.caption(card, Lang.t("tip_athena_su_note"));
    // v1.0.1: su/Shizuku-only items are marked reference-only (honest separation, no error).
    if (!PhantomGuard.shellUsable(this) && !guardLoading) {
      Views.caption(card, Lang.t("tip_athena_reference_only"));
    }
    LinearLayout copyRow = Views.actions(card);
    // v1.0.1 (copy bug #3): copy only the two pure commands, without the 끄기:/되돌리기: labels.
    copyButton(
        copyRow,
        Lang.t("tip_athena_copy"),
        ATHENA_DISABLE_CMD + "\n" + ATHENA_ENABLE_CMD,
        Lang.t("tip_athena_copied"));
    Views.callout(card, Views.Tone.WARNING, Lang.t("notify_honest_title"), Lang.t("tip_athena_warn"));
    // v0.2.5 trend finding (ByteJuno/fcmfix-coloros firmware notes): ColorOS 17 China ROM can
    // keep GMS off the Doze whitelist / in restricted bucket 40 even with google_restric_info 0.
    // Read-only checks plus one clearly separated copy-only allow-list line; never run.
    Views.divider(card);
    Views.subheading(card, Lang.t("tip_gms_push_title"));
    Views.caption(card, Lang.t("tip_gms_push_caption"));
    final int gmsShell = PhantomProcess.normalizeShell(adbShellKind);
    final String gmsRead = AdbDoctor.colorosGmsPushReadScript(gmsShell);
    Views.output(card, gmsRead);
    LinearLayout gmsReadRow = Views.actions(card);
    copyButton(
        gmsReadRow,
        Lang.t("tip_gms_read_copy"),
        gmsRead,
        Lang.t("tip_gms_read_copied"));
    Views.caption(card, Lang.t("tip_gms_whitelist_caption"));
    final String gmsAdd = AdbDoctor.gmsWhitelistAdd();
    Views.output(card, gmsAdd);
    LinearLayout gmsAddRow = Views.actions(card);
    copyButton(
        gmsAddRow,
        Lang.t("tip_gms_whitelist_copy"),
        gmsAdd,
        Lang.t("tip_gms_whitelist_copied"));
  }

  // ---------------------------------------------------------------- tracked list backup (v0.0.4)

  private void setNotifyFilter(boolean onlyAttention) {
    if (notifyOnlyAttention == onlyAttention) return;
    notifyOnlyAttention = onlyAttention;
    render();
  }

  /** v0.2.6: tracked-list "75점 미만만" filter toggle (display only). */
  private void setNotifyLowFilter(boolean onlyLowScore) {
    if (notifyOnlyLowScore == onlyLowScore) return;
    notifyOnlyLowScore = onlyLowScore;
    render();
  }

  /**
   * v0.0.8: tracked-list sort toggle (attention first ↔ by name); display-only order.
   * v0.2.6: either choice also leaves the "점수 낮은 순" mode.
   */
  private void setNotifySort(boolean byName) {
    if (notifySortByName == byName && !notifySortLowScore) return;
    notifySortByName = byName;
    notifySortLowScore = false;
    render();
  }

  /** v0.2.6: tracked-list "점수 낮은 순" sort toggle; takes over from the other two chips. */
  private void setNotifySortLowScore(boolean lowScore) {
    if (notifySortLowScore == lowScore) return;
    notifySortLowScore = lowScore;
    if (lowScore) notifySortByName = false;
    render();
  }

  /** v0.3.0: tracked-row sparkline / trend period filter (전체 · 7일 · 30일; display only). */
  private void setNotifyTrendDays(int days) {
    int d = ScoreHistory.sanitizeTrendDays(days);
    if (notifyTrendDays == d) return;
    notifyTrendDays = d;
    render();
  }

  /**
   * v0.1.17: one-tap reset of the tracked-list filter (전체) and the list search text, used by
   * the 0-row [필터·검색 초기화] button on the Notify tab. v0.2.6: also clears "75점 미만만".
   */
  private void resetNotifyFilters() {
    notifyOnlyAttention = false;
    notifyOnlyLowScore = false;
    notifyListQuery = "";
    render();
  }

  /**
   * v0.0.4: read-only ColorOS Athena (com.oplus.athena) status pill. Probing only happens while
   * the cached su grant is valid; the probe only reads `pm list packages` and never changes it.
   */
  private void refreshAthena(boolean force) {
    if (athenaLoading) return;
    if (!PhantomGuard.shellUsable(this)) {
      athenaStatus = PhantomProcess.ATHENA_UNKNOWN;
      return;
    }
    if (!force && PhantomGuard.athenaCacheFresh(this, PhantomGuard.ATHENA_CACHE_MS)) {
      athenaStatus = PhantomGuard.cachedAthena(this);
      return;
    }
    athenaLoading = true;
    worker.submit(
        () -> {
          int st;
          try {
            st = PhantomGuard.probeAthena(MainActivity.this);
          } catch (Throwable t) {
            st = PhantomProcess.ATHENA_UNKNOWN;
          }
          final int fs = st;
          postUi(
              () -> {
                athenaLoading = false;
                athenaStatus = fs;
                if (Tabs.NOTIFY.equals(tab) || Tabs.SETTINGS.equals(tab)) render();
              });
        });
  }

  /** JSON copy & paste backup/restore of the tracked list (v0.0.4). */
  private void buildBackupSection(LinearLayout card) {
    Views.divider(card);
    Views.subheading(card, Lang.t("backup_sub_title"));
    // v0.1.5: one caption line with the last successful JSON backup — when and how many tracked
    // apps were in it (clipboard copy or file export, kept in "ui" prefs across restarts).
    // v0.1.6: a change hint at the end — `지금과 같음` / `이후 변경됨 — 다시 백업하세요` — compares
    // the backup stamp with the tracked list right now. v0.1.7: the stamp carries the SHA-256
    // fingerprint of the backed-up package list, so adding/removing an app AND swapping one app
    // for another with the same count both read "changed"; a legacy count-only stamp keeps the
    // v0.1.6 count rule. The hint is derived on every render, never stored as a state flag.
    if (lastBackup.whenMs > 0) {
      String backupState =
          Lang.t(
              lastBackup.stateKey(
                  TrackerBackup.exportedCount(tracked), TrackerBackup.backupSignature(tracked)));
      Views.caption(
          card,
          Lang.f(
              "backup_last_caption",
              CheckStamp.dateClock(lastBackup.whenMs),
              lastBackup.count,
              backupState));
    }
    Views.caption(card, Lang.t("backup_caption"));
    LinearLayout copyRow = Views.actions(card);
    Views.button(copyRow, Lang.t("backup_copy_btn"), this::copyTrackerBackup);
    final EditText input = new EditText(this);
    input.setHint(Lang.t("backup_hint"));
    Views.textSize(input, Views.CAPTION + 1);
    input.setTextColor(ink(R.color.op_text));
    input.setHintTextColor(ink(R.color.op_text_muted));
    input.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setSingleLine(false);
    input.setMinLines(2);
    input.setMaxLines(5);
    input.setGravity(Gravity.TOP | Gravity.START);
    GradientDrawable bg = Views.rounded(this, ink(R.color.op_surface_high), 14);
    bg.setStroke(dp(1), ink(R.color.op_choice_stroke));
    input.setBackground(bg);
    input.setPadding(dp(12), dp(9), dp(12), dp(9));
    input.setText(backupInput);
    if (backupInput != null && !backupInput.isEmpty()) {
      input.setSelection(backupInput.length());
    }
    input.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            backupInput = s == null ? "" : s.toString();
          }
        });
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
    ilp.setMargins(0, dp(8), 0, dp(4));
    card.addView(input, ilp);
    LinearLayout restoreRow = Views.actions(card);
    Views.button(restoreRow, Lang.t("backup_restore_btn"), () -> onRestoreBackupClick(backupInput));
    // v0.0.9: save to / load from a .json file through the system document picker (SAF). No
    // storage permission is added: the picker grants only the one file the user chose.
    Views.caption(card, Lang.t("backup_file_caption"));
    LinearLayout fileRow = Views.actions(card);
    Views.button(fileRow, Lang.t("backup_export_file_btn"), this::exportBackupFile);
    Views.button(fileRow, Lang.t("backup_import_file_btn"), this::importBackupFile);
    // v0.1.0: result caption of the last export ("백업 파일 저장됨 · 추적 앱 N개").
    if (backupExportNotice != null && !backupExportNotice.isEmpty()) {
      Views.caption(card, backupExportNotice);
    }
    // v0.2.6 (issue #1 round 3): selected-app list — package + name only, separate from the full
    // backup. Import works through the same paste / file paths (parse tells the two formats apart).
    Views.divider(card);
    Views.subheading(card, Lang.t("selected_sub_title"));
    Views.caption(card, Lang.t("selected_caption"));
    LinearLayout selectionRow = Views.actions(card);
    Views.button(selectionRow, Lang.t("selected_export_btn"), this::showSelectionExportDialog);
  }

  /**
   * v0.0.9: SAF export (ACTION_CREATE_DOCUMENT). The picker returns a document Uri for the one
   * file the user chose; the JSON is written to it on the worker thread in {@link #onActivityResult}.
   */
  private void exportBackupFile() {
    if (isDestroyed() || isFinishing()) return;
    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType(BackupFile.MIME_JSON);
    intent.putExtra(Intent.EXTRA_TITLE, BackupFile.suggestedName(System.currentTimeMillis()));
    try {
      startActivityForResult(intent, REQ_BACKUP_EXPORT);
    } catch (RuntimeException e) {
      Toast.makeText(this, Lang.t("backup_file_unavailable"), Toast.LENGTH_LONG).show();
    }
  }

  /**
   * v0.0.9: SAF import (ACTION_OPEN_DOCUMENT). The picked file is read on the worker thread,
   * bounded to {@link BackupFile#MAX_BYTES}, and then goes through the same parse + confirm dialog
   * as a pasted backup ({@link #onRestoreBackupClick(String)}).
   */
  private void importBackupFile() {
    if (isDestroyed() || isFinishing()) return;
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("*/*");
    intent.putExtra(Intent.EXTRA_MIME_TYPES, BackupFile.MIME_TYPES);
    try {
      startActivityForResult(intent, REQ_BACKUP_IMPORT);
    } catch (RuntimeException e) {
      Toast.makeText(this, Lang.t("backup_file_unavailable"), Toast.LENGTH_LONG).show();
    }
  }

  /** v0.0.9: result of the backup file pickers (a cancel is a quiet no-op). */
  @Override
  protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode != REQ_BACKUP_EXPORT
        && requestCode != REQ_BACKUP_IMPORT
        && requestCode != REQ_SELECTION_EXPORT
        && requestCode != REQ_HISTORY_EXPORT
        && requestCode != REQ_HISTORY_IMPORT) return;
    if (resultCode != RESULT_OK || data == null || data.getData() == null) {
      if (requestCode == REQ_SELECTION_EXPORT) {
        pendingSelectionJson = "";
        pendingSelectionCount = 0;
      }
      if (requestCode == REQ_HISTORY_EXPORT) {
        pendingHistoryJson = "";
        pendingHistoryApps = 0;
        pendingHistoryEntries = 0;
      }
      return;
    }
    final Uri uri = data.getData();
    if (requestCode == REQ_HISTORY_IMPORT) {
      // v0.2.9: read the picked score-history JSON off the UI thread (same size/stall guards as
      // the backup file import), then validate + merge it on the UI thread.
      try {
        worker.submit(
            () -> {
              try {
                final String text;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                  if (in == null) throw new IOException("no input stream");
                  text = BackupFile.readText(in, BackupFile.MAX_BYTES);
                }
                postHistoryImportText(text);
              } catch (Throwable t) {
                final String toastText =
                    BackupFile.isTooLarge(t)
                        ? Lang.t("backup_invalid_too_large")
                        : BackupFile.isStalled(t)
                            ? Lang.t("backup_file_stalled")
                            : Lang.f("backup_file_read_failed", message(t));
                postBackupToast(toastText, true);
              }
            });
      } catch (RejectedExecutionException ignored) {
      }
      return;
    }
    if (requestCode == REQ_HISTORY_EXPORT) {
      final String historyJson = pendingHistoryJson;
      final int historyApps = pendingHistoryApps;
      final int historyEntries = pendingHistoryEntries;
      pendingHistoryJson = "";
      pendingHistoryApps = 0;
      pendingHistoryEntries = 0;
      if (historyJson == null || historyJson.isEmpty()) return;
      try {
        worker.submit(
            () -> {
              try {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                  if (out == null) throw new IOException("no output stream");
                  out.write(BackupFile.encodeUtf8(historyJson));
                  out.flush();
                }
                postBackupToast(
                    Lang.f("protect_history_export_saved", historyApps, historyEntries), false);
              } catch (Throwable t) {
                postBackupToast(Lang.f("backup_file_export_failed", message(t)), true);
              }
            });
      } catch (RejectedExecutionException ignored) {
      }
      return;
    }
    if (requestCode == REQ_SELECTION_EXPORT) {
      final String selectionJson = pendingSelectionJson;
      final int selectionCount = pendingSelectionCount;
      pendingSelectionJson = "";
      pendingSelectionCount = 0;
      if (selectionJson == null || selectionJson.isEmpty()) return;
      try {
        worker.submit(
            () -> {
              try {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                  if (out == null) throw new IOException("no output stream");
                  out.write(BackupFile.encodeUtf8(selectionJson));
                  out.flush();
                }
                postBackupExportResult(Lang.f("selected_file_saved", selectionCount));
              } catch (Throwable t) {
                postBackupToast(Lang.f("backup_file_export_failed", message(t)), true);
              }
            });
      } catch (RejectedExecutionException ignored) {
      }
      return;
    }
    if (requestCode == REQ_BACKUP_EXPORT) {
      final String json = TrackerBackup.exportJson(tracked);
      // v0.1.0: the saved-file snack and the card caption name how many tracked apps were written.
      final int exported = TrackerBackup.exportedCount(tracked);
      // v0.1.7: the fingerprint of the list that is being written, captured with the JSON on the
      // UI thread so a rotation mid-write still records what this file holds.
      final String signature = TrackerBackup.backupSignature(tracked);
      // v0.1.5: the app context writes the "last JSON backup" stamp even if the screen rotates
      // while the worker runs (the stamp is what the recreated screen reads back).
      final Context app = getApplicationContext();
      try {
        worker.submit(
            () -> {
              try {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                  if (out == null) throw new IOException("no output stream");
                  out.write(BackupFile.encodeUtf8(json));
                  out.flush();
                }
                saveLastBackup(app, new BackupStamp(System.currentTimeMillis(), exported, signature));
                // v0.1.4: delivered through the process-wide handler so a rotation during the
                // write still shows the caption and toast once, on the recreated screen.
                final String saved = Lang.f("backup_file_exported_count", exported);
                postBackupExportResult(saved);
              } catch (Throwable t) {
                final String detail = message(t);
                postBackupToast(Lang.f("backup_file_export_failed", detail), true);
              }
            });
      } catch (RejectedExecutionException ignored) {
        // The activity is going away; nothing left to write for.
      }
      return;
    }
    try {
      worker.submit(
          () -> {
            try {
              final String text;
              try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("no input stream");
                text = BackupFile.readText(in, BackupFile.MAX_BYTES);
              }
              postBackupImportText(text);
            } catch (Throwable t) {
              // v0.1.4: the same localized reasons as a pasted backup — too large, a stalled
              // storage stream (its own reason, no English exception text), or a read error.
              final String toastText =
                  BackupFile.isTooLarge(t)
                      ? Lang.t("backup_invalid_too_large")
                      : BackupFile.isStalled(t)
                          ? Lang.t("backup_file_stalled")
                          : Lang.f("backup_file_read_failed", message(t));
              postBackupToast(toastText, true);
            }
          });
    } catch (RejectedExecutionException ignored) {
    }
  }

  private void copyTrackerBackup() {
    // v0.1.5: only a copy that really reached the clipboard counts as the last JSON backup.
    if (!copyText(TrackerBackup.exportJson(tracked), Lang.t("backup_copied"))) return;
    // v0.1.7: the stamp snapshots the same list just copied (count + SHA-256 fingerprint).
    lastBackup = BackupStamp.of(System.currentTimeMillis(), tracked);
    saveLastBackup(this, lastBackup);
    render();
  }

  /**
   * v0.1.5: reads the persisted last-backup stamp into the field the caption renders from.
   * v0.1.7: the fingerprint is read through SafePrefs too; a missing (pre-v0.1.7) or malformed
   * value normalizes to "" and the stamp falls back to the v0.1.6 count rule.
   */
  private void loadLastBackup() {
    try {
      SharedPreferences p = getSharedPreferences(TrackerApps.PREFS, MODE_PRIVATE);
      lastBackup =
          new BackupStamp(
              SafePrefs.number(p, P_BACKUP_LAST_MS, 0L),
              SafePrefs.integer(p, P_BACKUP_LAST_COUNT, 0),
              SafePrefs.text(p, P_BACKUP_LAST_SIG, ""));
    } catch (RuntimeException e) {
      lastBackup = BackupStamp.none();
    }
  }

  /**
   * v0.1.5: persists the last successful JSON backup (when, tracked-app count) in "ui" prefs.
   * v0.1.7: stores the already-normalized signature next to them as {@code backup_last_sig}.
   */
  private static void saveLastBackup(Context ctx, BackupStamp stamp) {
    if (ctx == null || stamp == null) return;
    try {
      ctx.getSharedPreferences(TrackerApps.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putLong(P_BACKUP_LAST_MS, stamp.whenMs)
          .putInt(P_BACKUP_LAST_COUNT, stamp.count)
          .putString(P_BACKUP_LAST_SIG, stamp.signature)
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  // ---------------------------------------------------------------- v0.1.4 backup feedback delivery

  /**
   * Posts the export result to the process-wide main handler: the activity on screen shows it
   * once (caption + one toast), and when the screen is being recreated the same result is parked
   * for the recreated activity instead of being lost with the destroyed instance's callbacks.
   */
  private static void postBackupExportResult(final String saved) {
    BACKUP_MAIN.post(
        () -> {
          MainActivity host;
          synchronized (BACKUP_FEEDBACK_LOCK) {
            host = backupHost;
            if (host == null || host.isDestroyed() || host.isFinishing()) {
              parkedBackupNotice = saved;
              parkedBackupToast = saved;
              parkedBackupToastLong = false;
              return;
            }
          }
          host.deliverBackupFeedback(saved);
        });
  }

  /** Posts imported backup text to the current activity (parks it across a rotation). */
  private static void postBackupImportText(final String text) {
    BACKUP_MAIN.post(
        () -> {
          MainActivity host;
          synchronized (BACKUP_FEEDBACK_LOCK) {
            host = backupHost;
            if (host == null || host.isDestroyed() || host.isFinishing()) {
              parkedBackupImportText = text;
              return;
            }
          }
          host.onRestoreBackupClick(text);
        });
  }

  /**
   * v0.2.10 audit: posts a picked score-history JSON to the current activity and parks it when
   * the screen is being recreated while the file is read — the old postUi lambda dropped the
   * import on the destroyed instance.
   */
  private static void postHistoryImportText(final String text) {
    BACKUP_MAIN.post(
        () -> {
          MainActivity host;
          synchronized (BACKUP_FEEDBACK_LOCK) {
            host = backupHost;
            if (host == null || host.isDestroyed() || host.isFinishing()) {
              parkedHistoryImportText = text;
              return;
            }
          }
          host.applyImportedScoreHistory(text);
        });
  }

  /** Posts a backup failure message to the current activity (parks it across a rotation). */
  private static void postBackupToast(final String toast, final boolean longDuration) {
    BACKUP_MAIN.post(
        () -> {
          MainActivity host;
          synchronized (BACKUP_FEEDBACK_LOCK) {
            host = backupHost;
            if (host == null || host.isDestroyed() || host.isFinishing()) {
              parkedBackupToast = toast;
              parkedBackupToastLong = longDuration;
              return;
            }
          }
          Toast.makeText(host, toast, longDuration ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
        });
  }

  /** One delivery of a finished export: the saved-file caption plus exactly one toast. */
  private void deliverBackupFeedback(final String saved) {
    backupExportNotice = saved;
    // v0.1.5: the worker wrote the new last-backup stamp to prefs — pick it up for the caption.
    loadLastBackup();
    Toast.makeText(this, saved, Toast.LENGTH_SHORT).show();
    if (Tabs.NOTIFY.equals(tab)) render();
  }

  /**
   * v0.1.4: shows a backup result parked while the screen rotated, exactly once, right after
   * onCreate's restore + first render. A fresh launch (not recreated) discards whatever was
   * parked so an old outcome can never pop up on the next app start.
   */
  private void adoptParkedBackupResult(boolean recreated) {
    String notice;
    String toast;
    boolean toastLong;
    String importText;
    String historyImportText;
    synchronized (BACKUP_FEEDBACK_LOCK) {
      notice = parkedBackupNotice;
      toast = parkedBackupToast;
      toastLong = parkedBackupToastLong;
      importText = parkedBackupImportText;
      historyImportText = parkedHistoryImportText;
      parkedBackupNotice = "";
      parkedBackupToast = "";
      parkedBackupToastLong = false;
      parkedBackupImportText = null;
      parkedHistoryImportText = null;
    }
    if (!recreated) return;
    if (importText != null) onRestoreBackupClick(importText);
    if (historyImportText != null) applyImportedScoreHistory(historyImportText);
    if (notice != null && !notice.isEmpty()) {
      backupExportNotice = notice;
      loadLastBackup();
      if (Tabs.NOTIFY.equals(tab)) render();
    }
    if (toast != null && !toast.isEmpty()) {
      Toast.makeText(this, toast, toastLong ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show();
    }
  }

  /**
   * v0.0.5: batch PC-ADB battery-optimization exemption commands for the tracked apps that are
   * installed and still optimized. Only copied to the clipboard (Android lets neither a normal app
   * nor this one change another package's Doze allowlist) — PadGuard never runs these itself.
   * v0.0.6: a toggle switches the same block to the reverse (-) commands for the tracked apps that
   * are already exempt, so an exemption can be undone with one copy as well.
   */
  private void buildWhitelistSection(LinearLayout card) {
    List<String> installedPkgs = new ArrayList<>();
    List<String> exemptPkgs = new ArrayList<>();
    for (String pkg : tracked) {
      // v0.0.7: reuse the per-render snapshot (one battery check per app, not a second round).
      TrackedRow snap = trackedRows == null ? null : trackedRows.get(pkg);
      if (snap != null) {
        if (snap.installed) {
          installedPkgs.add(pkg);
          if (snap.exempt) exemptPkgs.add(pkg);
        }
        continue;
      }
      if (!AppCatalog.isInstalled(this, pkg)) continue;
      installedPkgs.add(pkg);
      if (AppStatus.batteryExempt(this, pkg)) exemptPkgs.add(pkg);
    }
    List<String> need = BatteryWhitelist.needWhitelist(tracked, installedPkgs, exemptPkgs);
    List<String> exemptTracked = BatteryWhitelist.exemptTracked(tracked, installedPkgs, exemptPkgs);
    Views.divider(card);
    Views.subheading(card, Lang.t("notify_whitelist_title"));
    // v0.0.7: count badge — installed tracked apps still needing an exemption vs already exempt.
    pillRow(
        card,
        Lang.t("notify_whitelist_badge_label"),
        Lang.f("notify_whitelist_badge_pill", need.size(), exemptTracked.size()),
        need.isEmpty() ? Readiness.Level.OK : Readiness.Level.WARN);
    if (need.isEmpty() && exemptTracked.isEmpty()) {
      Views.caption(card, Lang.t("notify_whitelist_none"));
      return;
    }
    boolean showRestore = !exemptTracked.isEmpty() && (whitelistRestore || need.isEmpty());
    if (!need.isEmpty() && !exemptTracked.isEmpty()) {
      // v0.0.6: full-width single button (stacked at 360 dp) rather than a side-by-side pair, so
      // the 6-language labels always fit their budget.
      LinearLayout toggleRow = Views.actions(card);
      Views.button(
          toggleRow,
          Lang.t(showRestore ? "notify_whitelist_show_add" : "notify_whitelist_show_restore"),
          () -> setWhitelistRestore(!showRestore));
    }
    final String script =
        showRestore
            ? BatteryWhitelist.adbRestoreScript(exemptTracked)
            : BatteryWhitelist.adbScript(need);
    int count = showRestore ? exemptTracked.size() : need.size();
    Views.caption(
        card,
        Lang.f(showRestore ? "notify_whitelist_restore_caption" : "notify_whitelist_caption", count));
    Views.output(card, script);
    LinearLayout row = Views.actions(card);
    final String copiedToast =
        Lang.f(showRestore ? "notify_whitelist_restore_copied" : "notify_whitelist_copied", count);
    copyButton(
        row,
        Lang.f(showRestore ? "notify_whitelist_restore_copy" : "notify_whitelist_copy", count),
        script,
        copiedToast);
    Views.caption(
        card, Lang.t(showRestore ? "notify_whitelist_restore_hint" : "notify_whitelist_hint"));
  }

  /** v0.0.6: flips the battery-whitelist block between the add (+) and restore (-) commands. */
  private void setWhitelistRestore(boolean restore) {
    if (whitelistRestore == restore) return;
    whitelistRestore = restore;
    render();
  }

  /**
   * v0.1.19 self-found (Monik · DKMA Monster "Allow" procedure): for every installed tracked app,
   * a copyable three-line PC-ADB block — {@code RUN_ANY_IN_BACKGROUND} allow, App Standby bucket
   * active and the Doze allow-list entry — built by {@link BatteryWhitelist#keepAliveScript}.
   * PadGuard only shows and copies the text; it never runs it.
   */
  private void buildKeepAliveSection(LinearLayout card) {
    List<String> valid = trackedInstalledPackages();
    Views.divider(card);
    Views.subheading(card, Lang.t("notify_keepalive_title"));
    if (valid.isEmpty()) {
      Views.caption(card, Lang.t("notify_keepalive_none"));
      return;
    }
    final String script = BatteryWhitelist.keepAliveScript(valid);
    Views.caption(card, Lang.f("notify_keepalive_caption", valid.size()));
    Views.output(card, script);
    LinearLayout row = Views.actions(card);
    copyButton(
        row,
        Lang.f("notify_keepalive_copy", valid.size()),
        script,
        Lang.f("notify_keepalive_copied", valid.size()));
    Views.caption(card, Lang.t("notify_keepalive_hint"));
    // v0.2.5 (v0.2.4 candidate 1): a strictly read-only 2-line bundle per app so the score's ?
    // standby-bucket / app-op factors can be checked by hand. Copy only — never run.
    final String readScript = AdbDoctor.trackedBatteryReadScript(valid);
    if (!readScript.isEmpty()) {
      Views.divider(card);
      Views.subheading(card, Lang.t("notify_app_read_title"));
      Views.caption(card, Lang.f("notify_app_read_caption", valid.size()));
      Views.output(card, readScript);
      LinearLayout readRow = Views.actions(card);
      copyButton(
          readRow,
          Lang.f("notify_app_read_copy", valid.size()),
          readScript,
          Lang.f("notify_app_read_copied", valid.size()));
    }
  }

  private void onRestoreBackupClick(String text) {
    TrackerBackup.Result result = TrackerBackup.parse(text);
    if (!result.valid || result.packages.isEmpty()) {
      // v0.0.5: say exactly why the paste was rejected (empty, broken JSON, unsupported schema,
      // too large, no valid packages) instead of one generic message.
      // v0.1.11: the rejection names the failing field/entry (packages[3], schema, app …) or
      // the entry limit, not just a generic reason code.
      Toast.makeText(this, TrackerBackup.rejectionMessage(result), Toast.LENGTH_LONG).show();
      return;
    }
    showRestoreConfirmDialog(result);
  }

  private void showRestoreConfirmDialog(final TrackerBackup.Result result) {
    // v0.2.6 (issue #1 round 3): a selected_apps list has its own preview (새로 추가 / 이미 추적 중 /
    // 이 기기에 없음) and only adds newly added installed apps; the full backup flow stays below.
    if (result.selection) {
      showSelectionImportDialog(result);
      return;
    }
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("notify_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("backup_dialog_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(
        Lang.f("backup_dialog_body", result.packages.size(), result.ignored, tracked.size()));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    if (result.exportedAt != null && !result.exportedAt.isEmpty()) {
      dialogText(
          Views.caption(box, Lang.f("backup_dialog_exported", result.exportedAt)),
          R.color.op_text_muted);
    }
    // v0.1.17: a plain "what changes" diff before the user picks merge / replace — new, already
    // tracked and excluded counts with up to three package examples each (names cut with …), plus
    // what Replace would drop, so an accidental overwrite is no longer a blind choice.
    TrackerBackup.Diff diff = TrackerBackup.diff(tracked, result);
    dialogText(Views.caption(box, Lang.t("backup_diff_title")), R.color.op_text);
    for (String line : TrackerBackup.diffLines(diff)) {
      dialogText(Views.caption(box, line), R.color.op_text_secondary);
    }
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("backup_merge_btn"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          restoreBackup(result.packages, false);
        });
    dialogButton(
        buttons,
        Lang.t("backup_replace_btn"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          restoreBackup(result.packages, true);
        });
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  private void restoreBackup(List<String> packages, boolean replace) {
    if (replace) {
      tracked = TrackerBackup.merge(null, packages);
      Toast.makeText(this, Lang.f("backup_restored_replace", tracked.size()), Toast.LENGTH_SHORT)
          .show();
    } else {
      List<String> merged = TrackerBackup.merge(tracked, packages);
      int added = merged.size() - tracked.size();
      tracked = merged;
      Toast.makeText(this, Lang.f("backup_restored_merge", added), Toast.LENGTH_SHORT).show();
    }
    TrackingStore.save(this, tracked);
    backupInput = "";
    backupExportNotice = "";
    render();
  }

  // ---------------------------------------------------------------- SETTINGS tab

  private void buildSettingsPage(LinearLayout page) {
    // v0.2.3 minimalist hero: 34 sp bold title on the pure canvas, no box.
    Views.hero(page, "PadGuard", Lang.t("page_settings_title"), Lang.t("page_settings_summary"), null);

    // v0.1.11: compact collapsible groups — every group starts collapsed with a live status on
    // the right, tapping expands exactly one group at a time, and every original card builder
    // still renders inside its expanded group (zero feature loss).
    buildSettingsGroupHeader(page, SettingsGroups.APPEARANCE);
    if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups.APPEARANCE)) {
      buildThemeCard(page);
      buildGlassSliderCard(page, true);
      buildGlassSliderCard(page, false);
    }

    buildSettingsGroupHeader(page, SettingsGroups.DOCK);
    if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups.DOCK)) {
      buildDockBehaviorCard(page);
    }

    buildSettingsGroupHeader(page, SettingsGroups.LANG_ICON);
    if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups.LANG_ICON)) {
      buildLanguageCard(page);
      buildIconCard(page);
    }

    buildSettingsGroupHeader(page, SettingsGroups.UPDATE);
    if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups.UPDATE)) {
      buildUpdateCard(page);
    }

    buildSettingsGroupHeader(page, SettingsGroups.ABOUT);
    if (SettingsGroups.isExpanded(settingsExpanded, SettingsGroups.ABOUT)) {
      buildAppInfoCard(page);
      buildGuideCard(page);
    }

    footer(page);
  }

  /** v0.1.11: one SETTINGS accordion header card — title, live right-side status, expand arrow. */
  private void buildSettingsGroupHeader(LinearLayout page, final String id) {
    final boolean expanded = SettingsGroups.isExpanded(settingsExpanded, id);
    final String title = Lang.t(SettingsGroups.titleKey(id));
    final String status = settingsGroupStatus(id);
    final boolean stacked =
        NarrowLayout.stackSettingsStatus(getResources().getConfiguration().screenWidthDp);
    LinearLayout card = Views.card(page);
    // v0.2.3 reels 2: 16 dp side / 8 dp vertical padding (8·16·24 only) and a 48 dp touch row.
    card.setPadding(
        dp(UiTokens.CARD_PAD_DP),
        dp(UiTokens.ITEM_GAP_DP),
        dp(UiTokens.CARD_PAD_DP),
        dp(UiTokens.ITEM_GAP_DP));
    LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(dp(UiTokens.MIN_TOUCH_DP));
    row.setClickable(true);
    row.setFocusable(true);
    row.setContentDescription(
        title + ", " + status + ", " + Lang.t(expanded ? "settings_collapse" : "settings_expand"));
    row.setBackground(
        new RippleDrawable(
            ColorStateList.valueOf(ink(R.color.op_outline)),
            null,
            Views.rounded(this, 0xFFFFFFFF, 12)));
    row.setOnClickListener(v -> toggleSettingsGroup(id));
    TextView titleView = new TextView(this);
    titleView.setText(title);
    Views.textSize(titleView, Views.TITLE);
    titleView.setTypeface(Views.medium());
    titleView.setTextColor(ink(R.color.op_text));
    // v0.1.13: wrap onto up to two lines instead of a single ellipsized line — at 360 dp the
    // Russian "О приложении · руководство" title is wider than the whole text slot and used to
    // push the live status to zero width (and the chevron out of the card).
    titleView.setSingleLine(false);
    titleView.setMaxLines(UiMetrics.ACCORDION_MAX_LINES);
    titleView.setEllipsize(TextUtils.TruncateAt.END);
    titleView.setLineSpacing(0, 1.1f);
    TextView statusView = new TextView(this);
    statusView.setText(status);
    Views.textSize(statusView, Views.CAPTION + 1);
    statusView.setTextColor(ink(R.color.op_text_secondary));
    statusView.setGravity(stacked ? Gravity.START : Gravity.END);
    statusView.setSingleLine(false);
    statusView.setMaxLines(UiMetrics.ACCORDION_MAX_LINES);
    statusView.setEllipsize(TextUtils.TruncateAt.END);
    statusView.setLineSpacing(0, 1.1f);
    if (stacked) {
      // Narrow 360–719 dp: title on top, live status under it — both get the full 264 dp text
      // width of a 360 dp phone card instead of splitting one row between them.
      LinearLayout words = new LinearLayout(this);
      words.setOrientation(LinearLayout.VERTICAL);
      words.addView(titleView, new LinearLayout.LayoutParams(-1, -2));
      LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
      slp.setMargins(0, dp(2), 0, 0);
      words.addView(statusView, slp);
      LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0, -2, 1f);
      wlp.setMargins(0, 0, dp(UiMetrics.ACCORDION_CHEVRON_GAP_DP), 0);
      row.addView(words, wlp);
    } else {
      // Wide tablet: title left (up to two lines), live status right-aligned.
      LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
      tlp.setMargins(0, 0, dp(UiMetrics.ACCORDION_GAP_DP), 0);
      row.addView(titleView, tlp);
      row.addView(statusView, new LinearLayout.LayoutParams(-2, -2));
    }
    ImageView arrow = new ImageView(this);
    arrow.setImageResource(R.drawable.op_ic_expand_more);
    arrow.setImageTintList(ColorStateList.valueOf(ink(R.color.op_primary)));
    arrow.setRotation(expanded ? 180f : 0f);
    // v0.3.6 steering: the arrow fills the row's full 48 dp height, is not clickable/focusable
    // and has no listener of its own — the whole header row (text, empty space, arrow top or
    // bottom) toggles the group through row's single OnClickListener.
    arrow.setScaleType(ImageView.ScaleType.CENTER);
    arrow.setClickable(false);
    arrow.setFocusable(false);
    arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    LinearLayout.LayoutParams alp =
        new LinearLayout.LayoutParams(
            dp(UiMetrics.ACCORDION_CHEVRON_DP), dp(UiTokens.MIN_TOUCH_DP));
    if (stacked) alp.setMargins(dp(UiMetrics.ACCORDION_CHEVRON_GAP_DP), 0, 0, 0);
    row.addView(arrow, alp);
    card.addView(row, new LinearLayout.LayoutParams(-1, -2));
    settingsStatusViews.put(id, statusView);
  }

  /** v0.1.11: repaints one group header's live status without rebuilding the screen. */
  private void refreshSettingsGroupStatus(String id) {
    TextView v = settingsStatusViews.get(id);
    if (v != null && v.isAttachedToWindow()) v.setText(settingsGroupStatus(id));
  }

  /** v0.1.11: opens one group (closing any other) or closes the open group, then redraws. */
  private void toggleSettingsGroup(String id) {
    String next = SettingsGroups.toggle(settingsExpanded, id);
    if (next.equals(settingsExpanded)) return;
    settingsExpanded = next;
    render();
  }

  /** v0.1.11: crisp live right-side status for each collapsed SETTINGS group. */
  private String settingsGroupStatus(String id) {
    if (SettingsGroups.APPEARANCE.equals(id)) {
      String theme = Lang.t(ThemeMode.labelKey(ThemePreference.mode(this)));
      Lang.Store store = langStore();
      return Lang.f(
          "settings_status_appearance",
          theme,
          Lang.f("glass_value", GlassLevel.dockFromStore(store)),
          Lang.f("glass_value", GlassLevel.cardFromStore(store)));
    }
    if (SettingsGroups.DOCK.equals(id)) {
      Lang.Store store = langStore();
      boolean autoHide = DockMotion.autoHideFromStore(store);
      int speed = DockMotion.speedFromStore(store);
      return Lang.t(autoHide ? "settings_dock_autohide_on" : "settings_dock_autohide_off")
          + " · "
          + Lang.f("dock_speed_value", DockMotion.speedLabel(speed));
    }
    if (SettingsGroups.LANG_ICON.equals(id)) {
      String selected = Lang.selectedValue(langStore());
      String lang = Lang.AUTO.equals(selected) ? Lang.t("lang_auto") : Lang.nativeName(selected);
      if (lang == null || lang.isEmpty()) lang = Lang.t("lang_auto");
      return lang + " · " + IconChoice.labelFor(iconId);
    }
    String ver = AppFacts.versionLabel(versionLabel());
    if (ver.isEmpty()) ver = Lang.t("app_info_version_unknown");
    if (SettingsGroups.UPDATE.equals(id)) {
      if (updateDownloading) {
        return updateProgressLine();
      }
      String status = ver;
      // v0.1.13: compare the installed version against the tag with AppUpdater.isNewer (semver)
      // instead of trusting the persisted boolean flag alone — a stale flag or a tag that is not
      // actually newer (already installed by hand) must never show "v0.1.13 → v0.1.13".
      if (!lastUpdateTag.isEmpty() && AppUpdater.isNewer(versionLabel(), lastUpdateTag)) {
        status += " → " + lastUpdateTag;
      }
      if (updateFailed) status += " · " + Lang.t("settings_update_failed");
      return status;
    }
    return ver + " · " + Lang.t(AppFacts.athenaPillKey(athenaStatus));
  }

  /** v0.1.11: theme buttons card (moved out of buildSettingsPage for the APPEARANCE group). */
  private void buildThemeCard(LinearLayout page) {
    LinearLayout themeCard = Views.card(page);
    Views.cardHeader(
        themeCard, Lang.t("theme_overline"), Lang.t("theme_title"), Lang.t("theme_summary"));
    final String themeMode = ThemePreference.mode(this);
    boolean locked = working();
    LinearLayout themeAutoRow = pairRow(themeCard);
    Button autoBtn =
        ThemeMode.AUTO.equals(themeMode)
            ? Views.primaryButton(
                themeAutoRow, "✓ " + Lang.t("theme_auto"), () -> chooseTheme(ThemeMode.AUTO))
            : Views.button(themeAutoRow, Lang.t("theme_auto"), () -> chooseTheme(ThemeMode.AUTO));
    LinearLayout themeRow = pairRow(themeCard);
    Button darkBtn =
        ThemeMode.DARK.equals(themeMode)
            ? Views.primaryButton(
                themeRow, "✓ " + Lang.t("theme_dark"), () -> chooseTheme(ThemeMode.DARK))
            : Views.button(themeRow, Lang.t("theme_dark"), () -> chooseTheme(ThemeMode.DARK));
    Button lightBtn =
        ThemeMode.LIGHT.equals(themeMode)
            ? Views.primaryButton(
                themeRow, "✓ " + Lang.t("theme_light"), () -> chooseTheme(ThemeMode.LIGHT))
            : Views.button(themeRow, Lang.t("theme_light"), () -> chooseTheme(ThemeMode.LIGHT));
    autoBtn.setEnabled(!locked);
    darkBtn.setEnabled(!locked);
    lightBtn.setEnabled(!locked);
    autoBtn.setAlpha(locked ? 0.5f : 1f);
    darkBtn.setAlpha(locked ? 0.5f : 1f);
    lightBtn.setAlpha(locked ? 0.5f : 1f);
    Views.caption(themeCard, Lang.t("theme_auto_hint"));
  }

  private void buildGlassSliderCard(LinearLayout page, final boolean dock) {
    final Lang.Store store = langStore();
    final int startPercent =
        dock ? GlassLevel.dockFromStore(store) : GlassLevel.cardFromStore(store);
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card,
        Lang.t(dock ? "glass_dock_overline" : "glass_card_overline"),
        Lang.t(dock ? "glass_dock_title" : "glass_card_title"),
        Lang.t(dock ? "glass_dock_summary" : "glass_card_summary"));

    LinearLayout valueRow = new LinearLayout(this);
    valueRow.setOrientation(LinearLayout.HORIZONTAL);
    valueRow.setGravity(Gravity.CENTER_VERTICAL);
    TextView scope = new TextView(this);
    scope.setText(Lang.t(dock ? "glass_dock_scope" : "glass_card_scope"));
    Views.textSize(scope, Views.CAPTION + 1);
    scope.setTextColor(ink(R.color.op_text_secondary));
    scope.setMaxLines(2);
    LinearLayout.LayoutParams scopeLp = new LinearLayout.LayoutParams(0, -2, 1f);
    scopeLp.setMargins(0, 0, dp(10), 0);
    valueRow.addView(scope, scopeLp);
    card.addView(valueRow, new LinearLayout.LayoutParams(-1, -2));

    // v0.2.5 steering: the transparency number is itself editable — tap the number for the
    // numeric keypad or use −/+ for 1% steps. Out-of-range text (e.g. 101) shows an inline error
    // with the allowed range and is not applied until it is fixed.
    final GlassSeekBar seek = new GlassSeekBar(this);
    final Views.NumberControl percentCtl =
        Views.numberControl(
            card,
            startPercent,
            GlassLevel.MIN_PERCENT,
            GlassLevel.MAX_PERCENT,
            1,
            Lang.t("glass_percent_label"),
            value -> {
              seek.setProgress(value);
              if (dock) {
                GlassLevel.saveDock(store, value);
                applyDockPercentLive(value);
              } else {
                GlassLevel.saveCard(store, value);
                applyCardPercentLive(value);
              }
              refreshSettingsGroupStatus(SettingsGroups.APPEARANCE);
            });
    // v0.2.7: keep a blank / out-of-range entry (and its inline error) across onPause,
    // recreation and language / theme switches; a draft is never applied by itself.
    bindNumDraft(percentCtl, dock ? "glass_dock" : "glass_card");
    seek.setMax(GlassLevel.MAX_PERCENT);
    seek.setProgress(startPercent);
    seek.setContentDescription(Lang.t(dock ? "glass_dock_slider_desc" : "glass_card_slider_desc"));
    seek.setColors(
        ink(R.color.op_slider_track),
        ink(R.color.op_primary),
        ink(R.color.op_surface),
        ink(R.color.op_primary));
    boolean locked = working();
    seek.setEnabled(!locked);
    seek.setAlpha(locked ? 0.5f : 1f);
    LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(-1, -2);
    seekLp.setMargins(0, dp(2), 0, 0);
    card.addView(seek, seekLp);

    LinearLayout ends = new LinearLayout(this);
    ends.setOrientation(LinearLayout.HORIZONTAL);
    ends.setGravity(Gravity.CENTER_VERTICAL);
    TextView endMin = new TextView(this);
    endMin.setText(Lang.t("glass_end_min"));
    Views.textSize(endMin, Views.CAPTION);
    endMin.setTextColor(ink(R.color.op_text_muted));
    ends.addView(endMin, new LinearLayout.LayoutParams(0, -2, 1f));
    TextView endMax = new TextView(this);
    endMax.setText(Lang.t("glass_end_max"));
    Views.textSize(endMax, Views.CAPTION);
    endMax.setTextColor(ink(R.color.op_text_muted));
    endMax.setGravity(Gravity.END);
    ends.addView(endMax, new LinearLayout.LayoutParams(-2, -2));
    card.addView(ends, new LinearLayout.LayoutParams(-1, -2));

    seek.setOnChangeListener(
        new GlassSeekBar.OnChangeListener() {
          @Override
          public void onProgressChanged(GlassSeekBar bar, int progress, boolean fromUser) {
            int p = GlassLevel.clamp(progress);
            percentCtl.syncFromOutside(p);
            if (dock) {
              if (GlassLevel.dockFromStore(store) != p) GlassLevel.saveDock(store, p);
              applyDockPercentLive(p);
            } else {
              if (GlassLevel.cardFromStore(store) != p) GlassLevel.saveCard(store, p);
              applyCardPercentLive(p);
            }
            refreshSettingsGroupStatus(SettingsGroups.APPEARANCE);
          }

          @Override
          public void onStartTrackingTouch(GlassSeekBar bar) {}

          @Override
          public void onStopTrackingTouch(GlassSeekBar bar) {
            int p = GlassLevel.clamp(bar.getProgress());
            percentCtl.syncFromOutside(p);
            if (dock) {
              GlassLevel.saveDock(store, p);
              applyDockPercentLive(p);
            } else {
              GlassLevel.saveCard(store, p);
              applyCardPercentLive(p);
            }
            refreshSettingsGroupStatus(SettingsGroups.APPEARANCE);
          }
        });
    Views.caption(card, Lang.t(dock ? "glass_dock_hint" : "glass_card_hint"));
  }

  /**
   * v0.1.11: bottom navigation bar auto-hide switch and animation speed slider, stored in the
   * shared "ui" preferences through {@link DockMotion} (default auto-hide ON, speed 1.0×).
   */
  private void buildDockBehaviorCard(LinearLayout page) {
    final Lang.Store store = langStore();
    final boolean autoHide = DockMotion.autoHideFromStore(store);
    final int speed = DockMotion.speedFromStore(store);
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card,
        Lang.t("dock_motion_overline"),
        Lang.t("dock_motion_title"),
        Lang.t("dock_motion_summary"));

    Switch autoSwitch = new Switch(this);
    autoSwitch.setText(Lang.t("dock_autohide_label"));
    Views.textSize(autoSwitch, Views.BODY);
    autoSwitch.setTextColor(ink(R.color.op_text));
    autoSwitch.setChecked(autoHide);
    autoSwitch.setPadding(0, dp(8), 0, dp(2));
    autoSwitch.setOnCheckedChangeListener(
        (btn, checked) -> {
          DockMotion.saveAutoHide(store, checked);
          // Turning auto-hide off rebuilds the dock so it is shown again immediately; turning it
          // back on updates the group's live status subtitle in place.
          if (!checked) render();
          else refreshSettingsGroupStatus(SettingsGroups.DOCK);
        });
    card.addView(autoSwitch);
    Views.caption(card, Lang.t("dock_autohide_desc"));

    LinearLayout valueRow = new LinearLayout(this);
    valueRow.setOrientation(LinearLayout.HORIZONTAL);
    valueRow.setGravity(Gravity.CENTER_VERTICAL);
    valueRow.setPadding(0, dp(10), 0, 0);
    TextView label = new TextView(this);
    label.setText(Lang.t("dock_speed_label"));
    Views.textSize(label, Views.CAPTION + 1);
    label.setTextColor(ink(R.color.op_text_secondary));
    label.setMaxLines(2);
    LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(0, -2, 1f);
    labelLp.setMargins(0, 0, dp(10), 0);
    valueRow.addView(label, labelLp);
    card.addView(valueRow, new LinearLayout.LayoutParams(-1, -2));

    // v0.2.5 steering: the speed percentage is editable too — tap to type or step by 10% with
    // −/+; an out-of-range entry (e.g. 250) shows an inline error with 50–200 and is not applied.
    final GlassSeekBar seek = new GlassSeekBar(this);
    final Views.NumberControl[] speedCtl = new Views.NumberControl[1];
    final TextView[] speedCaption = new TextView[1];
    speedCtl[0] =
        Views.numberControl(
            card,
            speed,
            DockMotion.MIN_SPEED,
            DockMotion.MAX_SPEED,
            DockMotion.SPEED_STEP,
            Lang.t("dock_speed_percent_label"),
            value -> {
              int s = DockMotion.clampSpeed(value);
              speedCtl[0].syncFromOutside(s);
              seek.setProgress(DockMotion.speedToSlider(s));
              if (speedCaption[0] != null) {
                speedCaption[0].setText(Lang.f("dock_speed_value", DockMotion.speedLabel(s)));
              }
              DockMotion.saveSpeed(store, s);
              refreshSettingsGroupStatus(SettingsGroups.DOCK);
            });
    bindNumDraft(speedCtl[0], "dock_speed");
    speedCaption[0] = Views.caption(card, Lang.f("dock_speed_value", DockMotion.speedLabel(speed)));
    seek.setMax(DockMotion.SLIDER_MAX);
    seek.setProgress(DockMotion.speedToSlider(speed));
    seek.setContentDescription(Lang.t("dock_speed_slider_desc"));
    seek.setColors(
        ink(R.color.op_slider_track),
        ink(R.color.op_primary),
        ink(R.color.op_surface),
        ink(R.color.op_primary));
    boolean locked = working();
    seek.setEnabled(!locked);
    seek.setAlpha(locked ? 0.5f : 1f);
    LinearLayout.LayoutParams seekLp = new LinearLayout.LayoutParams(-1, -2);
    seekLp.setMargins(0, dp(2), 0, 0);
    card.addView(seek, seekLp);

    LinearLayout ends = new LinearLayout(this);
    ends.setOrientation(LinearLayout.HORIZONTAL);
    ends.setGravity(Gravity.CENTER_VERTICAL);
    TextView endMin = new TextView(this);
    endMin.setText(Lang.t("dock_speed_min"));
    Views.textSize(endMin, Views.CAPTION);
    endMin.setTextColor(ink(R.color.op_text_muted));
    ends.addView(endMin, new LinearLayout.LayoutParams(0, -2, 1f));
    TextView endMax = new TextView(this);
    endMax.setText(Lang.t("dock_speed_max"));
    Views.textSize(endMax, Views.CAPTION);
    endMax.setTextColor(ink(R.color.op_text_muted));
    endMax.setGravity(Gravity.END);
    ends.addView(endMax, new LinearLayout.LayoutParams(-2, -2));
    card.addView(ends, new LinearLayout.LayoutParams(-1, -2));

    seek.setOnChangeListener(
        new GlassSeekBar.OnChangeListener() {
          @Override
          public void onProgressChanged(GlassSeekBar bar, int progress, boolean fromUser) {
            int s = DockMotion.sliderToSpeed(progress);
            speedCtl[0].syncFromOutside(s);
            if (speedCaption[0] != null) {
              speedCaption[0].setText(Lang.f("dock_speed_value", DockMotion.speedLabel(s)));
            }
            if (DockMotion.speedFromStore(store) != s) DockMotion.saveSpeed(store, s);
            refreshSettingsGroupStatus(SettingsGroups.DOCK);
          }

          @Override
          public void onStartTrackingTouch(GlassSeekBar bar) {}

          @Override
          public void onStopTrackingTouch(GlassSeekBar bar) {
            int s = DockMotion.sliderToSpeed(bar.getProgress());
            speedCtl[0].syncFromOutside(s);
            if (speedCaption[0] != null) {
              speedCaption[0].setText(Lang.f("dock_speed_value", DockMotion.speedLabel(s)));
            }
            DockMotion.saveSpeed(store, s);
            refreshSettingsGroupStatus(SettingsGroups.DOCK);
          }
        });
    Views.caption(card, Lang.t("dock_speed_hint"));
  }

  private void chooseTheme(String mode) {
    if (working()) return;
    String next = ThemeMode.normalize(mode);
    if (ThemePreference.mode(this).equals(next)) return;
    ThemePreference.setMode(this, next);
    recreate();
  }

  private void applyDockPercentLive(int percent) {
    applyGlassPercent(frame, percent, true);
    GlassDock.setDockPercent(frame, percent);
  }

  private void applyCardPercentLive(int percent) {
    applyGlassPercent(frame, percent, false);
  }

  private static void applyGlassPercent(View v, int percent, boolean dockScope) {
    if (v == null) return;
    Drawable bg = v.getBackground();
    if (bg instanceof LiquidGlassDrawable) {
      LiquidGlassDrawable g = (LiquidGlassDrawable) bg;
      if (g.followsTransparencySlider() && g.isDockSurface() == dockScope) {
        g.setTransparencyPercent(percent);
      }
    }
    if (v instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) v;
      for (int i = 0; i < group.getChildCount(); i++) {
        applyGlassPercent(group.getChildAt(i), percent, dockScope);
      }
    }
  }

  private void buildUpdateCard(LinearLayout page) {
    LinearLayout upCard = Views.card(page);
    // v0.3.0 (PayCal v0.5.1 · PadCTS v1.3.6 · SmoothOS v0.4.5 cross-patch): the remembered
    // expand states belong to one release version and one pending APK file. No newer release ->
    // drop update_notes_open/update_notes_version; a different version -> drop update_notes_open
    // and record the new version. No verified pending APK (or no digest) -> drop
    // update_sha_open/update_sha_apk; a different pending file -> drop update_sha_open and
    // record the new file. contains()-based cleanup also removes a wrong-typed stale value.
    final SharedPreferences updatePrefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    final boolean hasNewerRelease = lastUpdateHadNewer && !lastUpdateTag.isEmpty();
    final String pendingName = pendingInstall == null ? "" : pendingInstall.getName();
    final String pendingSha = pendingInstall == null ? "" : pendingApkSha(pendingInstall);
    syncUpdateTogglePrefs(
        updatePrefs,
        hasNewerRelease ? lastUpdateTag : "",
        pendingName,
        !pendingSha.isEmpty());
    Views.cardHeader(
        upCard, Lang.t("update_overline"), Lang.t("update_title"), Lang.t("update_summary"));
    Views.caption(upCard, Lang.f("update_current", versionLabel()));

    Switch popupSwitch = new Switch(this);
    popupSwitch.setText(Lang.t("update_launch_popup"));
    Views.textSize(popupSwitch, Views.BODY);
    popupSwitch.setTextColor(ink(R.color.op_text));
    popupSwitch.setChecked(launchPopup);
    popupSwitch.setPadding(0, dp(8), 0, dp(2));
    popupSwitch.setOnCheckedChangeListener(
        (btn, checked) -> {
          launchPopup = checked;
          getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
              .edit()
              .putBoolean(P_UPDATE_POPUP, checked)
              .apply();
        });
    upCard.addView(popupSwitch);
    Views.caption(upCard, Lang.t("update_launch_popup_desc"));

    Switch autoSwitch = new Switch(this);
    autoSwitch.setText(Lang.t("update_auto"));
    Views.textSize(autoSwitch, Views.BODY);
    autoSwitch.setTextColor(ink(R.color.op_text));
    autoSwitch.setChecked(autoUpdate);
    autoSwitch.setPadding(0, dp(8), 0, dp(4));
    autoSwitch.setOnCheckedChangeListener(
        (btn, checked) -> {
          autoUpdate = checked;
          getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
              .edit()
              .putBoolean(P_UPDATE_AUTO, checked)
              .apply();
        });
    upCard.addView(autoSwitch);

    LinearLayout upRow = Views.actions(upCard);
    Button checkBtn = Views.button(upRow, Lang.t("update_check_now"), this::onCheckUpdateClick);
    boolean running = updateChecking || updateDownloading;
    checkBtn.setEnabled(!running);
    checkBtn.setAlpha(running ? 0.5f : 1f);
    if (!lastUpdateTag.isEmpty() && AppUpdater.isNewer(versionLabel(), lastUpdateTag)) {
      LinearLayout upInstallRow = Views.actions(upCard);
      Button installBtn =
          Views.primaryButton(
              upInstallRow,
              Lang.f("update_install_button", lastUpdateTag),
              this::onInstallUpdateClick);
      installBtn.setEnabled(!running);
      installBtn.setAlpha(running ? 0.5f : 1f);
    }

    updateProgressBar = null;
    updateStatusView = null;
    updateAnnounceBucket = -1;
    // v0.1.11: progress bar — determinate XX% when the size is known, indeterminate otherwise.
    if (updateDownloading) {
      // v0.3.8: the initial progress text is already on the polite live region (contentDescription
      // pinned below), so the first announcement waits for the next 10% / 1 MB bucket.
      updateAnnounceBucket = downloadAnnounceBucket();
      ProgressBar progress =
          new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
      progress.setMax(100);
      int accent = ink(R.color.op_primary);
      progress.setProgressTintList(ColorStateList.valueOf(accent));
      progress.setIndeterminateTintList(ColorStateList.valueOf(accent));
      // v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): solid horizontal
      // progress bar drawn by Views.SolidBar (single-colour track + fill, 0% gradient) and driven by
      // UpdateProgress.barState — hidden while canceling, indeterminate while the total is unknown.
      final DownloadProgress dlp = updateProgressSnapshot;
      final int barState =
          UpdateProgress.barState(true, updateDownloadCanceling, dlp.done, dlp.total);
      progress.setProgressDrawable(new Views.SolidBar(this));
      progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
      if (barState == UpdateProgress.BAR_HIDDEN) {
        progress.setVisibility(View.GONE);
      } else if (barState == UpdateProgress.BAR_INDETERMINATE) {
        progress.setIndeterminate(true);
      } else {
        progress.setIndeterminate(false);
        progress.setProgress(barState);
      }
      LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, dp(Views.UPDATE_BAR_DP));
      plp.setMargins(0, dp(10), 0, 0);
      upCard.addView(progress, plp);
      updateProgressBar = progress;
      // v0.3.5: while a download (or its retry pause) runs, [다운로드 취소] interrupts the worker.
      // The download stops at once, removes only its .part and leaves any earlier APK untouched.
      // v0.3.6: after the cancel tap the button reads 취소하는 중… and is disabled until the worker stops.
      LinearLayout cancelRow = Views.actions(upCard);
      final boolean cancelingNow = updateDownloadCanceling;
      Button cancelBtn =
          Views.button(
              cancelRow,
              Lang.t(cancelingNow ? "update_download_canceling" : "update_download_cancel_btn"),
              this::cancelUpdateDownload);
      cancelBtn.setContentDescription(
          Lang.t(cancelingNow ? "update_download_canceling" : "update_download_cancel_btn"));
      cancelBtn.setEnabled(!cancelingNow);
      cancelBtn.setAlpha(cancelingNow ? 0.5f : 1f);
    }
    // v0.1.11: one-tap retry after a failed check / download / SHA-256 verification.
    if (updateFailed && !running) {
      LinearLayout retryRow = Views.actions(upCard);
      Views.primaryButton(retryRow, Lang.t("update_retry"), this::onRetryUpdateClick);
    }

    TextView stateView = new TextView(this);
    stateView.setText(updateStatusText());
    Views.textSize(stateView, Views.CAPTION + 1);
    stateView.setTextColor(ink(R.color.op_text_secondary));
    stateView.setLineSpacing(0, 1.15f);
    stateView.setPadding(0, dp(10), 0, 0);
    // v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): the status line changes asynchronously
    // (checking → downloading → result) and is a polite live region; pin its contentDescription
    // to the initial text so the in-place progress text swaps stay silent until a new 10% / 1 MB
    // bucket (or a retry / verify / canceling notice) updates it.
    stateView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    stateView.setContentDescription(stateView.getText());
    upCard.addView(stateView);
    updateStatusView = stateView;
    // v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): the last three
    // update-check results — success/failure · time · classified reason (HTTP 403 · offline ·
    // timed out …), the newest first — with a counted [기록 비우기] confirmation and
    // [진단 복사] · [진단 공유] (no new permission, ACTION_SEND only).
    final List<UpdateHistory.Record> checkHistory = UpdateHistory.parse(updateCheckHistoryRaw);
    final List<DownloadHistory.Record> downloadHistory =
        DownloadHistory.parse(SafePrefs.text(updatePrefs, P_DOWNLOAD_HISTORY, ""));
    // v0.3.9 (v0.3.8 next candidate 2): record-area compression — when BOTH histories hold 3+
    // records the two blocks fold into one summary line + [기록 펼치기] toggle so the update card
    // stays short on 360 dp / 600 dp. The open state lives in "ui" prefs open.update_records
    // (whitelisted in AccordionPrefs) and is dropped once a side falls below the threshold.
    final boolean recordsCompressible =
        UpdateHistory.recordsCompressible(checkHistory, downloadHistory);
    if (!recordsCompressible && updatePrefs.contains(KEY_UPDATE_RECORDS_OPEN)) {
      updatePrefs.edit().remove(KEY_UPDATE_RECORDS_OPEN).apply();
    }
    final boolean recordsExpanded =
        recordsCompressible && SafePrefs.bool(updatePrefs, KEY_UPDATE_RECORDS_OPEN, false);
    final boolean recordsCompressed = recordsCompressible && !recordsExpanded;
    if (recordsCompressed) {
      String recordsSummary = UpdateHistory.recordsSummary(checkHistory, downloadHistory);
      if (!recordsSummary.isEmpty()) Views.caption(upCard, recordsSummary);
      Button recordsToggle =
          Views.button(
              Views.actions(upCard),
              UpdateHistory.recordsToggleLabel(false),
              () -> {
                updatePrefs.edit().putBoolean(KEY_UPDATE_RECORDS_OPEN, true).apply();
                render();
              });
      recordsToggle.setContentDescription(
          UpdateHistory.recordsToggleA11y(checkHistory, downloadHistory, false));
    }
    // v0.3.6 audit (PadCTS v1.3.13 · PadFont v1.3.10 cross-patch): an empty-history render no
    // longer deletes the remembered filter — the restored selection survives until the next
    // check fills the history. Only the explicit [기록 비우기] clears the filter and the collapse
    // state. No chips are drawn while the history is empty (the block below is skipped).
    if (!recordsCompressed && !checkHistory.isEmpty()) {
      Views.caption(upCard, Lang.f("update_history_title", checkHistory.size()));
      // v0.3.3: one-line recent success rate over the stored history (up to 5 records) —
      // "최근 5건 중 성공 3건 (60%)". An empty history yields "" and draws nothing.
      String historySummary = UpdateHistory.summaryLine(checkHistory);
      if (!historySummary.isEmpty()) Views.caption(upCard, historySummary);
      // v0.3.2 (NextStop v0.1.28 cross-patch): 전체 · 성공 · 실패 filter chips — drawn only
      // while there is at least one record; the selection survives rotation and resets to 전체
      // when the history is cleared. Display only: the stored history is never trimmed.
      // v0.3.3: each chip carries its count (전체 10 · 성공 6 · 실패 4) and TalkBack reads the
      // count with the selected state. v0.3.12 (PadCTS v1.3.20 parity): the selected filter is
      // remembered in the "ui" prefs (update_history_filter) across app restarts; only 전체 ·
      // 성공 · 실패 within 16 chars are accepted, and all three chips are always drawn so the
      // restored filter is kept even with 0 successes or an empty history (effectiveFilter).
      final String savedCheckFilter =
          UpdateHistory.sanitizeStoredFilter(
              SafePrefs.text(updatePrefs, UpdateHistory.PREF_FILTER, UpdateHistory.FILTER_ALL));
      final String currentFilter = UpdateHistory.effectiveFilter(savedCheckFilter, checkHistory);
      if (!currentFilter.equals(savedCheckFilter)) {
        updatePrefs.edit().putString(UpdateHistory.PREF_FILTER, currentFilter).apply();
      }
      historyFilter = currentFilter;
      // v1.0.2: same full-width, left-aligned, equal-weight button row as every other action row
      // (was a raw horizontal row whose chips stretched across the whole tablet card).
      LinearLayout histFilterRow = Views.actions(upCard);
      final String[] histFilters = {
        UpdateHistory.FILTER_ALL, UpdateHistory.FILTER_SUCCESS, UpdateHistory.FILTER_FAILURE
      };
      final String[] histFilterDescs = {
        "update_hist_filter_all_desc",
        "update_hist_filter_success_desc",
        "update_hist_filter_failure_desc"
      };
      for (int i = 0; i < histFilters.length; i++) {
        final String hf = histFilters[i];
        boolean active = hf.equals(currentFilter);
        Button chip =
            active
                ? Views.primaryButton(
                    histFilterRow, "\u2713 " + UpdateHistory.chipLabel(hf, checkHistory), () -> setHistoryFilter(hf))
                : Views.button(histFilterRow, UpdateHistory.chipLabel(hf, checkHistory), () -> setHistoryFilter(hf));
        Views.chipState(
            chip,
            Lang.f(histFilterDescs[i], UpdateHistory.count(checkHistory, hf)),
            active);
        chip.setTag("check-chip:" + hf);
      }
      // v0.3.13 (PayCal v0.6.6 parity): check failure-class chips (HTTP 403 · HTTP 5xx · 시간 초과 ·
      // 오프라인 · 그 밖의 실패) wrap under the three base chips with their count badges — only
      // classes with records in the newest window are drawn, display only.
      List<String> checkCatFilters =
          UpdateHistory.visibleCategoryFilters(checkHistory, currentFilter);
      if (!checkCatFilters.isEmpty()) {
        ViewGroup histCatRow = Views.chipFlow(this);
        for (String cf : checkCatFilters) {
          final String chipFilter = cf;
          boolean active = cf.equals(currentFilter);
          TextView catChip =
              Views.filterChip(
                  this,
                  (active ? "\u2713 " : "") + UpdateHistory.chipLabel(cf, checkHistory),
                  UpdateHistory.filterDesc(cf, checkHistory),
                  active,
                  () -> toggleHistoryCategoryFilter(chipFilter));
          // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): tagged so the rebuilt chip can take
          // TalkBack focus back after render().
          catChip.setTag("check-chip:" + cf);
          histCatRow.addView(catChip);
        }
        LinearLayout.LayoutParams hclp = new LinearLayout.LayoutParams(-1, -2);
        hclp.setMargins(0, dp(4), 0, 0);
        upCard.addView(histCatRow, hclp);
      }
      final List<UpdateHistory.Record> shownHistory =
          UpdateHistory.filter(checkHistory, currentFilter);
      if (shownHistory.isEmpty()) {
        Views.caption(upCard, UpdateHistory.emptyFilterText(currentFilter));
      }
      // v0.3.6 (PadCTS v1.3.11 · NextStop v0.1.32 parity): collapsible history — three or more
      // shown rows collapse to the newest one and expand on request. The open state lives in
      // "ui" prefs open.update_history (whitelisted in AccordionPrefs) and is dropped as soon as
      // the full history can no longer collapse, so the next history starts collapsed again.
      if (!UpdateHistory.collapsible(checkHistory) && updatePrefs.contains(KEY_UPDATE_HISTORY_OPEN)) {
        updatePrefs.edit().remove(KEY_UPDATE_HISTORY_OPEN).apply();
      }
      final boolean historyCollapsible = UpdateHistory.collapsible(shownHistory);
      final boolean historyExpanded =
          historyCollapsible && SafePrefs.bool(updatePrefs, KEY_UPDATE_HISTORY_OPEN, false);
      // A list shorter than the collapse threshold (e.g. a filter with 2 hits) is always shown
      // in full — passing the collapsed flag there would hide the second row with no toggle.
      final List<UpdateHistory.Record> visibleHistory =
          UpdateHistory.visibleRecords(shownHistory, !historyCollapsible || historyExpanded);
      for (UpdateHistory.Record rec : visibleHistory) {
        // v0.3.5 (PadCTS v1.3.11 parity): tapping a failed line opens the token-masked
        // failure-detail dialog (48 dp touch, TalkBack); successful lines stay plain captions.
        final String recLine = "\u2022 " + UpdateHistory.line(rec, formatShortDate(rec.atMs));
        if (rec != null && !rec.ok) {
          final String recTime = formatShortDate(rec.atMs);
          Views.detailRow(
              upCard,
              recLine,
              UpdateHistory.detailA11y(rec, recTime),
              () -> showUpdateHistoryDetail(rec, recTime));
        } else {
          Views.caption(upCard, recLine);
        }
      }
      if (historyCollapsible) {
        // v0.3.7 (v0.3.6 next candidate 3): while collapsed, tell how many rows are hidden below
        // ("아래 4건 더 있음") — the same count is in the toggle's TalkBack description.
        final String hiddenCaption = UpdateHistory.hiddenCaption(shownHistory, historyExpanded);
        if (!hiddenCaption.isEmpty()) Views.caption(upCard, hiddenCaption);
        Button historyToggleBtn =
            Views.button(
                Views.actions(upCard),
                UpdateHistory.toggleLabel(historyExpanded),
                () -> {
                  updatePrefs
                      .edit()
                      .putBoolean(KEY_UPDATE_HISTORY_OPEN, !historyExpanded)
                      .apply();
                  render();
                });
        historyToggleBtn.setContentDescription(
            UpdateHistory.toggleA11y(shownHistory, historyExpanded));
      }
      // v0.3.2 (PadCTS v1.3.8 cross-patch): when a failed record is in view, a one-line next
      // step for offline · HTTP 403 · timed out and a one-tap retry of the manual check.
      final UpdateHistory.Record newestFailure = UpdateHistory.newestFailure(shownHistory);
      if (newestFailure != null) {
        String nextAction = UpdateHistory.nextAction(newestFailure);
        if (!nextAction.isEmpty()) {
          Views.callout(upCard, Views.Tone.WARNING, Lang.t("update_next_title"), nextAction);
        }
        Button retryHistoryBtn =
            Views.button(
                Views.actions(upCard), Lang.t("update_hist_retry_btn"), this::onCheckUpdateClick);
        retryHistoryBtn.setContentDescription(Lang.t("update_hist_retry_a11y"));
        retryHistoryBtn.setEnabled(!running);
        retryHistoryBtn.setAlpha(running ? 0.5f : 1f);
      }
      Button clearHistoryBtn =
          Views.button(
              Views.actions(upCard), Lang.t("update_history_clear_btn"), this::showClearUpdateHistoryDialog);
      clearHistoryBtn.setContentDescription(
          Lang.f("update_history_clear_a11y", checkHistory.size()));
    }
    // v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): the last three
    // download outcomes (result · time · file · reason) with their own [기록 비우기]. The same
    // lines go into the diagnostics report ([진단 복사]/[진단 공유]).
    if (!recordsCompressed && !downloadHistory.isEmpty()) {
      // v0.3.11 (v0.3.10 next candidate 2 · PadCTS v1.3.19 · PayCal v0.6.4 parity): the selected
      // filter is remembered in the "ui" prefs (download_history_filter) across app restarts.
      // Only a valid key of at most 16 characters is accepted (sanitizeStoredFilter); a class
      // filter whose records have all rotated out of the newest-3 window falls back to 전체 and
      // the pref is rewritten, so new records are never hidden behind a chip that is gone.
      final String savedDlFilter =
          DownloadHistory.sanitizeStoredFilter(
              SafePrefs.text(updatePrefs, DownloadHistory.PREF_FILTER, DownloadHistory.FILTER_ALL));
      final String currentDlFilter = DownloadHistory.effectiveFilter(savedDlFilter, downloadHistory);
      if (!currentDlFilter.equals(savedDlFilter)) {
        updatePrefs.edit().putString(DownloadHistory.PREF_FILTER, currentDlFilter).apply();
      }
      downloadFilter = currentDlFilter;
      Views.caption(upCard, DownloadHistory.filteredTitle(currentDlFilter, downloadHistory));
      final List<DownloadHistory.Record> shownDownloads =
          DownloadHistory.filter(downloadHistory, currentDlFilter);
      // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 · PayCal v0.6.1 parity): one line of recent
      // download statistics right under the title — 최근 3건 중 성공 1건 (33%) · 평균 189 ms.
      // v0.3.11: over the records the selected filter shows.
      String dlStats = DownloadHistory.statsLine(shownDownloads);
      if (!dlStats.isEmpty()) Views.caption(upCard, dlStats);
      // v0.3.11 (PadCTS v1.3.19 parity): per-outcome counts — 성공 1 · 취소 1 · 실패 1 ·
      // 체크섬 파일 손상 ×1.
      String dlCounts = DownloadHistory.countsLine(shownDownloads);
      if (!dlCounts.isEmpty()) Views.caption(upCard, dlCounts);
      // v0.3.11 (PadCTS v1.3.19 · PayCal v0.6.4 parity): failure-class filter chips with count
      // badges — 전체 · 성공 plus every class that has records (HTTP 403 · 시간 초과 · 체크섬 ·
      // 체크섬 파일 손상 · 저장 공간 부족). The row flows onto extra lines in a narrow window
      // (Views.chipFlow · Views.filterChip) instead of squeezing six chips into one row.
      // Display only — the stored records are never trimmed.
      ViewGroup dlFilterRow = Views.chipFlow(this);
      for (String df : DownloadHistory.visibleFilters(downloadHistory, currentDlFilter)) {
        final String chipFilter = df;
        boolean active = df.equals(currentDlFilter);
        TextView dlChip =
            Views.filterChip(
                this,
                (active ? "\u2713 " : "") + DownloadHistory.chipLabel(df, downloadHistory),
                DownloadHistory.filterDesc(df, downloadHistory),
                active,
                DownloadHistory.isClassFilter(df)
                    ? () -> toggleDownloadCategoryFilter(chipFilter)
                    : () -> setDownloadFilter(chipFilter));
        // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): tagged for TalkBack focus restore.
        dlChip.setTag("dl-chip:" + df);
        dlFilterRow.addView(dlChip);
      }
      LinearLayout.LayoutParams dflp = new LinearLayout.LayoutParams(-1, -2);
      dflp.setMargins(0, dp(4), 0, 0);
      upCard.addView(dlFilterRow, dflp);
      if (shownDownloads.isEmpty()) {
        Views.caption(upCard, DownloadHistory.emptyFilterText(currentDlFilter));
      }
      // v0.3.14 (PadCTS v1.3.22 · PadFont v1.3.20 · PayCal v0.6.7 parity): six or more filtered
      // download rows fold to the newest five; [자세히 보기] / [접기] toggles up to ten. The open
      // state lives in "ui" prefs open.update_dl_history (whitelisted in AccordionPrefs) and is
      // dropped once the list can no longer fold.
      if (!DownloadHistory.collapsible(shownDownloads)
          && updatePrefs.contains(KEY_DOWNLOAD_HISTORY_OPEN)) {
        updatePrefs.edit().remove(KEY_DOWNLOAD_HISTORY_OPEN).apply();
      }
      final boolean downloadCollapsible = DownloadHistory.collapsible(shownDownloads);
      final boolean downloadExpanded =
          downloadCollapsible && SafePrefs.bool(updatePrefs, KEY_DOWNLOAD_HISTORY_OPEN, false);
      final List<DownloadHistory.Record> visibleDownloads =
          DownloadHistory.visibleRecords(
              shownDownloads, !downloadCollapsible || downloadExpanded);
      for (DownloadHistory.Record dlRec : visibleDownloads) {
        final String dlLine =
            "\u2022 " + DownloadHistory.line(dlRec, formatShortDate(dlRec.atMs));
        final String dlTime = formatShortDate(dlRec.atMs);
        // v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): a failed row opens the failure detail;
        // a successful row opens the waiting-file detail while its verified APK is on disk.
        // Both rows long-press copy the same masked body the dialog shows.
        final boolean hasPendingNow = pendingInstall != null;
        if (DownloadHistory.detailOpenable(dlRec, hasPendingNow)) {
          Views.detailRow(
              upCard,
              dlLine,
              DownloadHistory.rowA11y(dlRec, dlTime, hasPendingNow),
              () -> showDownloadHistoryDetail(dlRec, dlTime),
              () -> copyDownloadDetail(downloadDetailText(dlRec, dlTime, hasPendingNow)));
        } else {
          Views.caption(upCard, dlLine);
        }
      }
      // v0.3.14 (PadCTS v1.3.22 · PadFont v1.3.20 · PayCal v0.6.7 parity): the fold toggle sits
      // under the download rows — 자세히 보기 / 접기 with the record count in its TalkBack label.
      if (downloadCollapsible) {
        Button downloadToggleBtn =
            Views.button(
                Views.actions(upCard),
                DownloadHistory.toggleLabel(downloadExpanded),
                () -> {
                  updatePrefs
                      .edit()
                      .putBoolean(KEY_DOWNLOAD_HISTORY_OPEN, !downloadExpanded)
                      .apply();
                  render();
                });
        downloadToggleBtn.setContentDescription(
            DownloadHistory.toggleA11y(shownDownloads, downloadExpanded));
      }
      // v0.3.10 (v0.3.9 next candidate 3): [공유] sends only the recent download records and their
      // statistics; [기록 비우기] keeps its counted confirmation. Both sit on one pair row.
      LinearLayout dlTools = pairRow(upCard);
      Button shareDownloads =
          Views.button(dlTools, Lang.t("update_dl_share_btn"), this::shareDownloadHistory);
      shareDownloads.setContentDescription(
          Lang.f("update_dl_share_a11y", downloadHistory.size()));
      Button clearDownloads =
          Views.button(
              dlTools,
              Lang.t("update_history_clear_btn"),
              this::showClearDownloadHistoryDialog);
      clearDownloads.setContentDescription(
          Lang.f("update_dl_history_clear_a11y", downloadHistory.size()));
    }
    if (recordsCompressible && recordsExpanded) {
      // v0.3.9: the expanded record area folds back into the one-line summary.
      Button recordsCollapse =
          Views.button(
              Views.actions(upCard),
              UpdateHistory.recordsToggleLabel(true),
              () -> {
                updatePrefs.edit().putBoolean(KEY_UPDATE_RECORDS_OPEN, false).apply();
                render();
              });
      recordsCollapse.setContentDescription(
          UpdateHistory.recordsToggleA11y(checkHistory, downloadHistory, true));
    }
    // v0.3.11 (PadCTS v1.3.19 · PayCal v0.6.3 parity): [기록 요약] — one dialog with the check
    // and download record summaries (success rate · average ms · counts · newest failure) and
    // [복사] · [공유] · [닫기]. Shown whenever either history holds a record, outside the record
    // blocks so it stays reachable while they are compressed.
    if (!checkHistory.isEmpty() || !downloadHistory.isEmpty()) {
      LinearLayout summaryRow = Views.actions(upCard);
      Button summaryBtn =
          Views.button(summaryRow, Lang.t("update_summary_btn"), this::showUpdateSummaryDialog);
      summaryBtn.setContentDescription(Lang.t("update_summary_btn_a11y"));
    }
    LinearLayout diagTools = pairRow(upCard);
    Views.button(diagTools, Lang.t("update_diag_copy_btn"), this::copyUpdateDiagnostics);
    Views.button(diagTools, Lang.t("update_diag_share_btn"), this::shareUpdateDiagnostics);
    // v0.2.7, v0.2.8: release-notes summary that expands to the full cleaned notes, APK size,
    // signing-key fingerprints, the release page button, and the verified pending APK's own
    // metadata (version, version code, minSdk, size) in decimal KB/MB/GB.
    if (lastUpdateHadNewer && !lastUpdateTag.isEmpty()) {
      if (!updateNotesSummary.isEmpty()) {
        final SharedPreferences notesPrefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        final boolean collapsible = AppUpdater.notesCollapsible(updateNotesFull);
        final boolean expanded = collapsible && prefBool(notesPrefs, P_UPDATE_NOTES_OPEN, false);
        String notesText =
            expanded ? AppUpdater.notesFull(updateNotesFull) : updateNotesSummary;
        Views.caption(upCard, Lang.f("update_notes_summary", notesText));
        if (collapsible) {
          Views.button(
              Views.actions(upCard),
              Lang.t(expanded ? "update_notes_less" : "update_notes_more"),
              () -> {
                notesPrefs.edit().putBoolean(P_UPDATE_NOTES_OPEN, !expanded).apply();
                render();
              });
        } else {
          // v0.3.0 pref hygiene: short notes have no toggle, so a remembered open state is dropped
          notesPrefs.edit().remove(P_UPDATE_NOTES_OPEN).apply();
        }
      }
      if (updateApkSize > 0L) {
        Views.caption(upCard, Lang.f("update_apk_size", AppUpdater.formatBytes(updateApkSize)));
      }
      String signerFp = installedSignerShort();
      if (!signerFp.isEmpty()) {
        Views.caption(upCard, Lang.f("update_signer_fingerprint", signerFp));
      }
      final String releasePage = AppUpdater.releasePageUrl(lastUpdateHtmlUrl);
      // v0.2.10 (PadCTS v1.3.4 · PayCal v0.4.9 cross-patch): [릴리스 페이지 열기] stays alone on
      // its own row and [주소 복사] · [공유] share the next row. Three buttons in one 600 dp row
      // (or stacking the two tools) cuts long Russian labels; the two-up pair row keeps each
      // label inside its own cell at 360 dp / 1.15× font without pushing a neighbour off-screen.
      Views.button(
          Views.actions(upCard),
          Lang.t("update_open_release_page"),
          () -> openUrl(releasePage));
      LinearLayout releaseTools = pairRow(upCard);
      Views.button(
          releaseTools,
          Lang.t("update_copy_url_btn"),
          () -> {
            if (!AppUpdater.isAllowedReleasePageUrl(releasePage)) return;
            copyWithToast(releasePage, "update_url_copied_toast", "copy_failed_toast");
          });
      Views.button(
          releaseTools,
          Lang.t("update_share_btn"),
          () -> shareReleasePage(releasePage));
    }
    if (pendingInstall != null) {
      AppUpdater.PendingMeta meta = readPendingMeta(pendingInstall);
      // v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 · PadFont v1.3.15 parity): one-line waiting-file
      // summary — 받아 둔 업데이트 파일 · PadGuard-0.3.10.apk · 0.75 MB · SHA-256 08a17368523b… —
      // with the decimal size and the 12-hex digest (omitted when unknown).
      String pendingFileSummary =
          DownloadHistory.pendingSummary(
              pendingName, AppUpdater.regularFileSize(pendingInstall), pendingSha);
      if (!pendingFileSummary.isEmpty()) Views.caption(upCard, pendingFileSummary);
      // v0.3.0: one-line install summary — signer match (installed vs pending certificate),
      // version code and decimal size (KB/MB/GB) in a single caption.
      // v1.0.0 final audit: signerCompatState — a v3 key-rotation lineage counts as 일치 (the
      // same rule installCompatibility accepts the file with), not 불일치.
      int signerState =
          InstallCheck.signerCompatState(installedSignerFull(), pendingSignerFull(pendingInstall));
      Views.caption(
          upCard,
          Lang.f(
              "update_install_summary",
              Lang.t(InstallCheck.signerSummaryKey(signerState)),
              meta == null ? "?" : meta.versionCodeLabel(),
              meta == null ? "?" : AppUpdater.formatBytes(meta.sizeBytes)));
      if (meta != null) {
        Views.caption(
            upCard,
            Lang.f(
                "update_pending_meta",
                meta.versionLabel(),
                meta.versionCodeLabel(),
                meta.minSdkLabel(),
                AppUpdater.formatBytes(meta.sizeBytes)));
      }
      // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 · PayCal v0.6.10 parity): one block decision for
      // the card's install button — the install check (signer · downgrade · package), a minSdk
      // newer than this device, or a versionCode equal to the installed app. A blocked file keeps
      // [설치할 수 없어요] disabled and tells the user to delete it with [파일 지우기].
      final String pendingBlock = installCompatibility(pendingInstall);
      final boolean pendingBlocked = InstallCheck.isBlocked(pendingBlock);
      if (meta != null) {
        // v0.3.15 (SmoothOS v0.6.3 parity): advance notice when the waiting APK's minSdk is above
        // this device or its versionCode equals the installed app (installing changes nothing).
        // v0.3.17 audit (PadRemote v0.1.43 parity): a blocked waiting APK is explained once by
        // the warning callout below with the shared pendingBlockReasonText — no duplicate notice.
        String compatNotice =
            pendingBlocked
                ? ""
                : DownloadHistory.pendingCompatNotice(
                    meta.minSdk, meta.versionCode, Build.VERSION.SDK_INT, installedVersionCode());
        if (!compatNotice.isEmpty()) Views.caption(upCard, compatNotice);
      }
      if (pendingBlocked) {
        // v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): card · popup · dialog share
        // the same reason sentence through pendingBlockReasonText.
        String blockWhy = pendingBlockReasonText(pendingBlock);
        Views.callout(
            upCard,
            Views.Tone.WARNING,
            Lang.t("update_blocked_title"),
            blockWhy + "\n" + Lang.t("update_pending_delete_hint"));
        LinearLayout pendingInstallRow = Views.actions(upCard);
        Button blockedBtn =
            Views.primaryButton(
                pendingInstallRow,
                Lang.t("update_install_blocked_btn"),
                this::onBlockedInstallClick);
        blockedBtn.setEnabled(false);
        blockedBtn.setAlpha(0.45f);
      } else {
        LinearLayout pendingInstallRow = Views.actions(upCard);
        Button pendingInstallBtn =
            Views.primaryButton(
                pendingInstallRow,
                Lang.t("update_pending_install_btn"),
                this::onPendingInstallClick);
        pendingInstallBtn.setEnabled(!running);
        pendingInstallBtn.setAlpha(running ? 0.5f : 1f);
      }
      String pendingFp = pendingSignerShort(pendingInstall);
      if (!pendingFp.isEmpty()) {
        Views.caption(upCard, Lang.f("update_pending_signer_fingerprint", pendingFp));
      }
      // v0.3.0: the pending APK's own SHA-256 — short by default, the full 64-hex digest behind
      // [SHA-256 전문 보기]. The open state is bound to this file (update_sha_apk) so a different
      // pending APK starts collapsed.
      if (!pendingSha.isEmpty()) {
        final boolean shaOpen = prefBool(updatePrefs, P_UPDATE_SHA_OPEN, false);
        TextView shaView =
            Views.caption(
                upCard,
                Lang.f(
                    "update_sha_ok_caption",
                    shaOpen ? pendingSha : AppUpdater.shortSha(pendingSha)));
        shaView.setTypeface(Typeface.MONOSPACE);
        Views.button(
            Views.actions(upCard),
            Lang.t(shaOpen ? "update_sha_less" : "update_sha_more"),
            () -> {
              updatePrefs.edit().putBoolean(P_UPDATE_SHA_OPEN, !shaOpen).apply();
              render();
            });
      }
      // v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): [파일 지우기] removes the waiting update
      // file right from the card — refused while a download runs, confirmed first with the file
      // summary, only the link for a symbolic entry and the pending prefs cleared.
      LinearLayout deletePendingRow = Views.actions(upCard);
      Button deletePendingBtn =
          Views.button(
              deletePendingRow, Lang.t("update_dl_delete_btn"), this::confirmDeletePendingApk);
      deletePendingBtn.setContentDescription(Lang.t("update_dl_delete_a11y"));
    }
    // v0.3.16 (NextStop v0.1.42 parity): storage cleanup line — the waiting update file and old
    // .idsig/.part leftovers in decimal KB/MB, with a one-tap [오래된 파일 정리] (NOFOLLOW, directory
    // safe) only while leftovers exist. Disabled while a check/download is in flight.
    final File updatesDirNow = new File(getCacheDir(), "updates");
    final String pendingKeep =
        pendingInstall == null || !UpdateFileProvider.safeApkName(pendingInstall.getName())
            ? ""
            : pendingInstall.getName();
    final List<UpdateStorage.Leftover> staleLeftovers =
        UpdateStorage.scan(updatesDirNow, pendingKeep, System.currentTimeMillis());
    final long staleBytes = UpdateStorage.totalBytes(staleLeftovers);
    final String storageLine =
        UpdateStorage.spaceLine(
            pendingInstall != null,
            pendingInstall == null ? 0L : AppUpdater.regularFileSize(pendingInstall),
            staleLeftovers.size(),
            staleBytes);
    if (!storageLine.isEmpty()) {
      Views.caption(upCard, storageLine);
      if (!staleLeftovers.isEmpty()) {
        LinearLayout cleanRow = Views.actions(upCard);
        Button cleanBtn =
            Views.button(
                cleanRow, Lang.t("update_storage_clean_btn"), this::cleanStaleUpdateFiles);
        cleanBtn.setContentDescription(
            UpdateStorage.cleanButtonA11y(staleLeftovers.size(), staleBytes));
        boolean cleanEnabled = !updateChecking && !updateDownloading && !UPDATE_DOWNLOAD.isBusy();
        cleanBtn.setEnabled(cleanEnabled);
        cleanBtn.setAlpha(cleanEnabled ? 1f : 0.45f);
      }
    }
  }

  /**
   * v0.1.0: "PadGuard info" card — the app version, the exactly three permissions the manifest
   * declares (with whether the optional ADB write grant is present) and the read-only Athena
   * fast-freeze summary, gathered in one place on the SETTINGS tab.
   */
  private void buildAppInfoCard(LinearLayout page) {
    LinearLayout card = Views.card(page);
    Views.cardHeader(
        card, Lang.t("app_overline"), Lang.t("app_info_title"), Lang.t("app_info_summary"));

    String ver = versionLabel();
    pillRow(
        card,
        Lang.t("app_info_version_label"),
        ver.isEmpty() ? Lang.t("app_info_version_unknown") : ver,
        ver.isEmpty() ? Readiness.Level.INFO : Readiness.Level.OK);

    boolean adbOk = PhantomGuard.hasWritePermission(this);
    pillRow(
        card,
        Lang.f("app_info_perms_label", AppFacts.permissionCount()),
        Lang.t(AppFacts.adbStateKey(adbOk)),
        adbOk ? Readiness.Level.OK : Readiness.Level.INFO);
    ViewGroup chips = Views.chipFlow(this);
    chips.setPadding(0, dp(4), 0, 0);
    card.addView(chips, new LinearLayout.LayoutParams(-1, -2));
    for (String permission : AppFacts.PERMISSIONS) {
      chips.addView(
          Views.chip(
              this,
              AppFacts.shortPermission(permission),
              R.color.op_text_secondary,
              R.color.op_surface_high));
    }
    Views.caption(card, Lang.t("app_info_perms_note"));

    Readiness.Level athenaLevel =
        athenaStatus == PhantomProcess.ATHENA_ENABLED
            ? Readiness.Level.WARN
            : athenaStatus == PhantomProcess.ATHENA_DISABLED
                ? Readiness.Level.OK
                : Readiness.Level.INFO;
    String athenaLabel =
        athenaLoading && athenaStatus == PhantomProcess.ATHENA_UNKNOWN
            ? Lang.t("tip_athena_status_checking")
            : Lang.t(AppFacts.athenaPillKey(athenaStatus));
    pillRow(
        card,
        Lang.t("app_info_athena_label"),
        Lang.f("app_info_athena_pill", athenaLabel),
        athenaLevel);
    Views.caption(card, Lang.t("app_info_athena_caption"));
  }

  private void buildLanguageCard(LinearLayout page) {
    LinearLayout langCard = Views.card(page);
    Views.cardHeader(
        langCard, Lang.t("lang_overline"), Lang.t("lang_title"), Lang.t("lang_summary"));
    final String stored = Lang.selectedValue(langStore());
    final boolean locked = working();
    LinearLayout autoRow = pairRow(langCard);
    Button autoBtn =
        Lang.AUTO.equals(stored)
            ? Views.primaryButton(
                autoRow, "✓ " + Lang.t("lang_auto"), () -> chooseLanguage(Lang.AUTO))
            : Views.button(autoRow, Lang.t("lang_auto"), () -> chooseLanguage(Lang.AUTO));
    autoBtn.setEnabled(!locked);
    autoBtn.setAlpha(locked ? 0.5f : 1f);
    for (int r = 0; r < 3; r++) {
      LinearLayout row = pairRow(langCard);
      for (int c = 0; c < 2; c++) {
        int idx = r * 2 + c;
        final String code = Lang.CODES[idx];
        String name = Lang.NATIVE_NAMES[idx];
        boolean selected = code.equals(stored);
        Button b =
            selected
                ? Views.primaryButton(row, "✓ " + name, () -> chooseLanguage(code))
                : Views.button(row, name, () -> chooseLanguage(code));
        b.setEnabled(!locked);
        b.setAlpha(locked ? 0.5f : 1f);
      }
    }
  }

  /**
   * v1.0.2: a two-up action row. Delegates to {@link Views#actions} so every pair (theme,
   * language, update history, download tools, release tools, filters, doctor grid) is the SAME
   * full-width left-aligned equal-weight row as a single-button row — on a wide tablet the pair
   * used to be two wrap-content pills hugging the left with unequal widths.
   */
  private LinearLayout pairRow(LinearLayout parent) {
    return Views.actions(parent);
  }

  /** v0.2.4: chip foreground colour resource for a protection-score level. */
  private int levelFgRes(Readiness.Level level) {
    if (level == Readiness.Level.OK) return R.color.op_success;
    if (level == Readiness.Level.WARN) return R.color.op_warning;
    if (level == Readiness.Level.FAIL) return R.color.op_danger;
    return R.color.op_text_secondary;
  }

  /** v0.2.4: chip background colour resource for a protection-score level. */
  private int levelBgRes(Readiness.Level level) {
    if (level == Readiness.Level.OK) return R.color.op_success_container;
    if (level == Readiness.Level.WARN) return R.color.op_warning_container;
    if (level == Readiness.Level.FAIL) return R.color.op_danger_container;
    return R.color.op_surface_high;
  }

  // ---------------------------------------------------------------- launcher icon

  private void buildIconCard(LinearLayout page) {
    LinearLayout iconCard = Views.card(page);
    Views.cardHeader(
        iconCard, Lang.t("icon_overline"), Lang.t("icon_title"), Lang.t("icon_summary"));
    boolean locked = working();
    final int columns = NarrowLayout.iconColumns(getResources().getConfiguration().screenWidthDp);
    for (int start = 0; start < IconChoice.OPTIONS.length; start += columns) {
      LinearLayout row = new LinearLayout(this);
      row.setOrientation(LinearLayout.HORIZONTAL);
      row.setPadding(0, dp(start == 0 ? 8 : 10), 0, 0);
      int end = Math.min(start + columns, IconChoice.OPTIONS.length);
      for (int i = start; i < end; i++) {
        IconChoice.Option opt = IconChoice.OPTIONS[i];
        boolean selected = opt.id.equals(iconId);
        row.addView(iconOptionCell(opt, selected, locked), new LinearLayout.LayoutParams(0, -2, 1f));
      }
      for (int i = end - start; i < columns; i++) {
        row.addView(new View(this), new LinearLayout.LayoutParams(0, -2, 1f));
      }
      iconCard.addView(row);
    }
    if (iconError != null) {
      Views.callout(iconCard, Views.Tone.DANGER, Lang.t("icon_failed_title"), iconError);
    }
    Views.caption(iconCard, Lang.t("icon_launcher_delay"));
  }

  private View iconOptionCell(final IconChoice.Option opt, boolean selected, boolean locked) {
    LinearLayout cell = new LinearLayout(this);
    cell.setOrientation(LinearLayout.VERTICAL);
    cell.setGravity(Gravity.CENTER_HORIZONTAL);
    cell.setPadding(dp(4), dp(6), dp(4), dp(6));
    cell.setMinimumHeight(dp(88));
    cell.setClickable(true);
    cell.setFocusable(true);
    cell.setEnabled(!locked);
    cell.setAlpha(locked ? 0.5f : 1f);
    final String optLabel = IconChoice.labelFor(opt.id);
    cell.setContentDescription(
        optLabel + (selected ? Lang.t("icon_selected_suffix") : Lang.t("icon_choose_suffix")));
    GradientDrawable cellBg = Views.rounded(this, selected ? ink(R.color.op_primary_container) : 0x00000000, 16);
    cellBg.setStroke(dp(1), ink(selected ? R.color.op_primary : R.color.op_choice_stroke));
    cell.setBackground(
        new RippleDrawable(ColorStateList.valueOf(ink(R.color.op_outline)), cellBg, null));
    cell.setOnClickListener(v -> selectIcon(opt.id));

    int thumbSize = dp(46);
    FrameLayout wrap = new FrameLayout(this);
    GradientDrawable thumbBg = Views.rounded(this, 0x00000000, 14);
    thumbBg.setStroke(
        dp(selected ? 2 : 1), ink(selected ? R.color.op_primary : R.color.op_choice_stroke));
    ImageView thumb = new ImageView(this);
    thumb.setImageResource(previewIconRes(opt.id));
    thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
    thumb.setBackground(thumbBg);
    thumb.setClipToOutline(true);
    thumb.setContentDescription(Lang.f("icon_label_suffix", optLabel));
    wrap.addView(thumb, new FrameLayout.LayoutParams(thumbSize, thumbSize));
    if (selected) {
      ImageView badge = new ImageView(this);
      badge.setImageResource(R.drawable.op_ic_check_circle);
      badge.setImageTintList(ColorStateList.valueOf(ink(R.color.op_primary)));
      badge.setBackground(Views.rounded(this, ink(R.color.op_surface), 999));
      badge.setContentDescription(Lang.t("icon_selected_desc"));
      FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(18), dp(18));
      bp.gravity = Gravity.TOP | Gravity.END;
      wrap.addView(badge, bp);
    }
    cell.addView(wrap, new LinearLayout.LayoutParams(thumbSize, thumbSize));

    TextView label = new TextView(this);
    label.setText(optLabel);
    Views.textSize(label, Views.LABEL);
    label.setTypeface(selected ? Views.medium() : Typeface.create("sans-serif", Typeface.NORMAL));
    label.setTextColor(ink(selected ? R.color.op_primary : R.color.op_text_secondary));
    label.setGravity(Gravity.CENTER);
    // v0.0.4: in the narrow 3-column grid the label may wrap to a second line instead of being
    // cut off (Russian / Thai labels are wider than one ~89 dp cell at 360 dp).
    boolean wrapLabel = NarrowLayout.iconLabelWraps(getResources().getConfiguration().screenWidthDp);
    label.setSingleLine(!wrapLabel);
    label.setMaxLines(wrapLabel ? 2 : 1);
    label.setEllipsize(TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
    lp.setMargins(0, dp(5), 0, 0);
    cell.addView(label, lp);
    return cell;
  }

  private static int inAppIconRes(String id) {
    String name = IconChoice.inAppDrawableName(id);
    switch (name) {
      case "ic_padguard_icon_classic":
        return R.drawable.ic_padguard_icon_classic;
      case "ic_padguard_icon_mono":
        return R.drawable.ic_padguard_icon_mono;
      case "ic_padguard_icon_white":
        return R.drawable.ic_padguard_icon_white;
      case "ic_padguard_icon_tile":
        return R.drawable.ic_padguard_icon_tile;
      case "ic_padguard_icon_bell":
        return R.drawable.ic_padguard_icon_bell;
      default:
        return R.drawable.ic_padguard_icon_classic;
    }
  }

  private static int previewIconRes(String id) {
    return inAppIconRes(id);
  }

  private String enabledIconFromPackage() {
    PackageManager pm = getPackageManager();
    String pkg = getPackageName();
    for (IconChoice.Option o : IconChoice.OPTIONS) {
      int state;
      try {
        state = pm.getComponentEnabledSetting(new ComponentName(pkg, pkg + "." + o.alias));
      } catch (RuntimeException e) {
        state = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
      }
      boolean enabled =
          state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
              || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                  && IconChoice.DEFAULT_ID.equals(o.id));
      if (enabled) return o.id;
    }
    // v0.1.1: a stored value of the wrong type (ClassCastException) falls back to the default
    // icon instead of crashing the launch.
    String stored =
        prefStr(
            getSharedPreferences(IconChoice.PREFS, Context.MODE_PRIVATE),
            IconChoice.KEY,
            IconChoice.DEFAULT_ID);
    return IconChoice.normalize(stored);
  }

  private void selectIcon(final String id) {
    if (working()) return;
    final String target = IconChoice.normalize(id);
    if (!IconChoice.needsSwitch(iconId, target)) return;
    PackageManager pm = getPackageManager();
    final String pkg = getPackageName();
    try {
      for (String alias : IconChoice.componentsToEnable(target)) {
        pm.setComponentEnabledSetting(
            new ComponentName(pkg, pkg + "." + alias),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP);
      }
      for (String alias : IconChoice.componentsToDisable(target)) {
        pm.setComponentEnabledSetting(
            new ComponentName(pkg, pkg + "." + alias),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP);
      }
    } catch (RuntimeException e) {
      iconError = message(e);
      render();
      return;
    }
    iconId = target;
    iconError = null;
    getSharedPreferences(IconChoice.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(IconChoice.KEY, target)
        .apply();
    Toast.makeText(this, Lang.f("icon_switched_toast", IconChoice.labelFor(target)), Toast.LENGTH_SHORT)
        .show();
    render();
  }

  private String versionLabel() {
    try {
      String v =
          Build.VERSION.SDK_INT >= 33
              ? getPackageManager()
                  .getPackageInfo(getPackageName(), PackageManager.PackageInfoFlags.of(0))
                  .versionName
              : getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
      return AppFacts.versionLabel(v);
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      return "";
    }
  }

  // ---------------------------------------------------------------- GUIDE card

  private void buildGuideCard(LinearLayout page) {
    LinearLayout guideCard = Views.card(page);
    Views.cardHeader(
        guideCard, Lang.t("guide_overline"), Lang.t("guide_title"), Lang.t("guide_summary"));

    Views.subheading(guideCard, Lang.t("guide_steps_title"));
    for (int i = 1; i <= 4; i++) {
      Views.subheading(guideCard, Lang.t("guide_step" + i + "_title"));
      Views.body(guideCard, Lang.t("guide_step" + i + "_body"));
    }
    Views.divider(guideCard);
    Views.subheading(guideCard, Lang.t("guide_perm_title"));
    Views.caption(guideCard, Lang.t("guide_perm_1"));
    Views.caption(guideCard, Lang.t("guide_perm_2"));
    Views.caption(guideCard, Lang.t("guide_perm_3"));
    // v1.0.1: fourth (optional) permission — the Shizuku API permission.
    Views.caption(guideCard, Lang.t("guide_perm_4"));
    Views.caption(guideCard, Lang.t("guide_perm_queries"));
    Views.callout(guideCard, Views.Tone.WARNING, Lang.t("guide_limit_title"), Lang.t("guide_limit_body"));

    List<GuideLinks.Link> links = GuideLinks.links();
    for (int i = 0; i < links.size(); i += 2) {
      LinearLayout row = Views.actions(guideCard);
      for (int j = i; j < Math.min(i + 2, links.size()); j++) {
        final GuideLinks.Link link = links.get(j);
        Button b = Views.button(row, Lang.t(link.labelKey) + " ↗", () -> openUrl(link.url));
        b.setContentDescription(Lang.t(link.labelKey));
      }
    }
  }

  // ---------------------------------------------------------------- refresh / working

  private boolean working() {
    return guardBusy || syncBusy || updateDownloading;
  }

  private void onRefreshClick() {
    if (guardBusy || syncBusy || guardLoading) return;
    // v0.1.11 audit: the top-bar refresh follows the visible tab instead of quietly refreshing
    // only the Guard tab while Notify/Settings is on screen.
    if (Tabs.NOTIFY.equals(tab)) {
      onNotifyRefreshClick();
      return;
    }
    if (Tabs.SETTINGS.equals(tab)) {
      render();
      refreshAthena(true);
      return;
    }
    AppCatalog.invalidate();
    // v0.1.18: an explicit Guard [다시 확인] also records the Service Doctor last-check time.
    refreshGuard(true);
  }

  // ---------------------------------------------------------------- in-app update

  /**
   * v0.1.1: type-safe SharedPreferences reads. Android's getBoolean/getLong/getString throw
   * ClassCastException when a stored value has another type (a hand-edited or restored prefs
   * file, or a key that once held a different type). Read from onCreate on the launch path, that
   * exception crashed the app before its first frame — every read now falls back to the caller's
   * default and the next save rewrites the key with the right type. v0.1.3: all four typed reads
   * live in one shared {@link SafePrefs} helper; these three delegate to it.
   */
  private static boolean prefBool(SharedPreferences p, String key, boolean fallback) {
    return SafePrefs.bool(p, key, fallback);
  }

  private static long prefLong(SharedPreferences p, String key, long fallback) {
    return SafePrefs.number(p, key, fallback);
  }

  private static String prefStr(SharedPreferences p, String key, String fallback) {
    return SafePrefs.text(p, key, fallback);
  }

  private void loadUpdateState() {
    SharedPreferences p = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    autoUpdate = prefBool(p, P_UPDATE_AUTO, true);
    launchPopup = prefBool(p, P_UPDATE_POPUP, true);
    // v0.3.1 audit: a hand-edited update_last_ms pref (Long.MAX_VALUE / negative) is clamped like
    // every other stored timestamp, so the retry interval and the last-checked checks stay sane.
    lastUpdateCheckMs = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, prefLong(p, P_UPDATE_LAST_MS, 0L)));
    lastUpdateOk = prefBool(p, P_UPDATE_LAST_OK, true);
    lastUpdateError = UpdateHistory.sanitizeError(prefStr(p, P_UPDATE_LAST_ERROR, ""));
    updateCheckHistoryRaw = prefStr(p, P_UPDATE_HISTORY, "");
    // v0.3.2 audit: a damaged / hand-edited over-long history value (over MAX_RAW_CHARS) is
    // dropped at load instead of being kept in memory and written back on every save.
    if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = "";
    // v0.3.7: a damaged / over-long download history pref (over MAX_RAW_CHARS) is dropped at load
    // instead of being parsed on every render.
    String dlHistory = prefStr(p, P_DOWNLOAD_HISTORY, "");
    if (dlHistory.length() > DownloadHistory.MAX_RAW_CHARS) {
      p.edit().remove(P_DOWNLOAD_HISTORY).apply();
    }
    updateMessage = prefStr(p, P_UPDATE_MSG, "");
    lastUpdateTag = prefStr(p, P_UPDATE_TAG, "");
    // v0.3.2 audit: the stored tag is shown on the card / install button and fed to isNewer();
    // anything that is not a canonical v<version> tag (control characters, junk, huge text) is
    // ignored instead of being rendered as-is.
    if (!lastUpdateTag.isEmpty() && !AppUpdater.canonicalReleaseTag(lastUpdateTag)) {
      lastUpdateTag = "";
    }
    lastUpdateHadNewer = prefBool(p, P_UPDATE_NEWER, false);
    promptedVersion = prefStr(p, P_UPDATE_PROMPTED, "");
    updateFailed = prefBool(p, P_UPDATE_FAILED, false);
    updateNotesSummary = prefStr(p, P_UPDATE_NOTES, "");
    updateNotesFull = prefStr(p, P_UPDATE_NOTES_FULL, "");
    if (updateNotesFull.length() > AppUpdater.NOTES_FULL_MAX_CHARS) {
      updateNotesFull =
          AppUpdater.stripLoneSurrogates(
              updateNotesFull.substring(0, AppUpdater.NOTES_FULL_MAX_CHARS));
    }
    lastUpdateHtmlUrl = prefStr(p, P_UPDATE_HTML, "");
    if (!AppUpdater.isAllowedReleasePageUrl(lastUpdateHtmlUrl)) lastUpdateHtmlUrl = "";
    // v0.3.0 audit: a hand-edited / restored update_apk_size pref could be negative, overflowing
    // or bigger than any real APK (Long.MAX_VALUE showed "9223.37 TB"); cleanAssetSize keeps
    // only 1..MAX_APK_BYTES and turns anything else into 0 (unknown, hidden).
    updateApkSize = AppUpdater.cleanAssetSize(prefLong(p, P_UPDATE_SIZE, 0L));
    pendingInstall = null;
    // v0.1.3: a symbolic link at cache/updates itself is never trusted — pending files are
    // neither read nor deleted through it, and orphaned partial downloads older than six hours
    // are cleared on launch (a killed download never reaches the post-download prune).
    File updatesDir = new File(getCacheDir(), "updates");
    boolean updatesDirSafe = !AppUpdater.isSymlink(updatesDir);
    if (updatesDirSafe) {
      AppUpdater.pruneOrphanParts(
          updatesDir, System.currentTimeMillis(), AppUpdater.ORPHAN_PART_MAX_AGE_MS);
    }
    String pendingName = prefStr(p, P_UPDATE_PENDING, "");
    if (pendingName != null && !pendingName.isEmpty()) {
      // v0.0.8 audit: the stored pending name is untrusted input from an earlier session. Only a
      // plain PadGuard-<version>.apk name that exists in cache/updates and is still newer than
      // the installed app is offered again; a name with path parts, a missing file, or an APK
      // that is already installed clears the slot (and deletes the stale cached file).
      boolean safeName = UpdateFileProvider.safeApkName(pendingName);
      File pendingFile =
          safeName && updatesDirSafe ? new File(updatesDir, pendingName) : null;
      boolean exists = pendingFile != null && pendingFile.isFile();
      // v0.1.2: a link or a truncated/corrupt archive is not a verified pending APK either.
      boolean intact = pendingFile != null && AppUpdater.apkFileIntact(pendingFile);
      int pending = AppUpdater.pendingState(pendingName, safeName, exists, intact, versionLabel());
      if (pending == AppUpdater.PENDING_USE) {
        pendingInstall = pendingFile;
      } else if (pending == AppUpdater.PENDING_CLEAR) {
        if (pendingFile != null) {
          //noinspection ResultOfMethodCallIgnored
          pendingFile.delete();
        }
        savePendingInstall(null); // v0.0.8: unsafe name, vanished file or already-installed APK
      }
    }
    if (prefBool(p, P_UPDATE_ACTIVE, false)) {
      updateDownloading = false;
      if (Lang.t("update_downloading").equals(updateMessage)
          || Lang.t("update_verifying").equals(updateMessage)) {
        updateMessage = "";
      }
      // v0.1.11: an interrupted download kept the previous verified APK, so offer a retry.
      updateFailed = true;
      p.edit().putBoolean(P_UPDATE_ACTIVE, false).putBoolean(P_UPDATE_FAILED, true).apply();
    }
  }

  private void saveUpdateState() {
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putLong(P_UPDATE_LAST_MS, lastUpdateCheckMs)
        .putBoolean(P_UPDATE_LAST_OK, lastUpdateOk)
        .putString(P_UPDATE_LAST_ERROR, lastUpdateError == null ? "" : lastUpdateError)
        .putString(
            P_UPDATE_HISTORY, updateCheckHistoryRaw == null ? "" : updateCheckHistoryRaw)
        .putString(P_UPDATE_MSG, updateMessage == null ? "" : updateMessage)
        .putString(P_UPDATE_TAG, lastUpdateTag == null ? "" : lastUpdateTag)
        .putBoolean(P_UPDATE_NEWER, lastUpdateHadNewer)
        .putString(P_UPDATE_PROMPTED, promptedVersion == null ? "" : promptedVersion)
        .putBoolean(P_UPDATE_ACTIVE, updateDownloading)
        .putBoolean(P_UPDATE_FAILED, updateFailed)
        .putString(P_UPDATE_NOTES, updateNotesSummary == null ? "" : updateNotesSummary)
        .putString(P_UPDATE_NOTES_FULL, updateNotesFull == null ? "" : updateNotesFull)
        .putString(P_UPDATE_HTML, lastUpdateHtmlUrl == null ? "" : lastUpdateHtmlUrl)
        .putLong(P_UPDATE_SIZE, updateApkSize)
        .apply();
  }

  private void savePendingInstall(File apk) {
    // v0.3.0: the pending file changed (or cleared) — forget the memoized SHA-256 / signer.
    pendingShaKey = "";
    pendingShaCache = "";
    // v0.3.11: the signer cache is keyed on the file itself; a new / cleared pending slot drops it.
    PENDING_SIGNER_CACHE.clear();
    // v0.3.13: the metadata and install-compatibility caches share the same single archive read.
    PENDING_META_CACHE.clear();
    PENDING_INSTALL_CACHE.clear();
    SharedPreferences.Editor ed =
        getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(P_UPDATE_PENDING, apk == null ? "" : apk.getName());
    // v0.3.10: a cleared pending slot also drops the stored verified digest.
    if (apk == null) {
      ed.remove(P_UPDATE_PENDING_SHA).remove(P_UPDATE_PENDING_SHA_KEY);
    }
    ed.apply();
  }

  private void reconcileUpdateState() {
    if (!lastUpdateHadNewer || lastUpdateTag.isEmpty()) return;
    if (AppUpdater.isNewer(versionLabel(), lastUpdateTag)) return;
    lastUpdateHadNewer = false;
    pendingInstall = null;
    pendingRelease = null;
    clearUpdateDetails();
    // v0.0.4: name the newer of installed and latest release (never call an older tag "the latest
    // version you use" when the installed build is already past it).
    updateMessage = Lang.f("update_up_to_date", AppUpdater.upToDateVersion(versionLabel(), lastUpdateTag));
    saveUpdateState();
    savePendingInstall(null);
    AppUpdater.pruneUpdateDownloads(new File(getCacheDir(), "updates"), null);
    if (Tabs.SETTINGS.equals(tab)) render();
  }

  /** v0.0.4: drops a pending downloaded update and its cache file once it is no longer needed. */
  private void clearPendingInstall() {
    boolean had = pendingInstall != null;
    pendingInstall = null;
    savePendingInstall(null);
    if (had) AppUpdater.pruneUpdateDownloads(new File(getCacheDir(), "updates"), null);
  }

  private void maybeAutoCheckUpdate() {
    long now = System.currentTimeMillis();
    if (!AppUpdater.shouldCheckOnLaunch(
        launchPopup, autoUpdate, lastUpdateCheckMs, now, UPDATE_INTERVAL_MS)) return;
    checkForUpdate(false);
  }

  private void onCheckUpdateClick() {
    if (updateChecking || updateDownloading) return;
    checkForUpdate(true);
  }

  private void checkForUpdate(final boolean manual) {
    startCheck(manual, false);
  }

  private void onInstallUpdateClick() {
    if (updateChecking || updateDownloading) return;
    // v0.3.16 audit: a verified waiting APK for the newer release is installed straight away —
    // before, the top [업데이트 설치] button always re-downloaded the same file (wasting ~0.8 MB
    // and needing the network) even though the checksum-verified APK was already on disk.
    if (pendingInstall != null
        && pendingInstall.isFile()
        && !lastUpdateTag.isEmpty()
        && AppUpdater.isNewer(versionLabel(), lastUpdateTag)) {
      String block = installCompatibility(pendingInstall);
      if (InstallCheck.isBlocked(block)) {
        showPendingBlockedDialog(block);
        return;
      }
      beginInstall(pendingInstall);
      return;
    }
    AppUpdater.Release rel = pendingRelease;
    if (rel != null && AppUpdater.isNewer(versionLabel(), rel.tagName)) {
      startUpdate(rel);
      return;
    }
    checkThenInstall();
  }

  /**
   * v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): [업데이트 설치] in the waiting-file block —
   * opens the installer for the already verified pending APK (the same checks and permission
   * round-trip as an automatic install).
   */
  private void onPendingInstallClick() {
    if (updateChecking || updateDownloading) return;
    if (pendingInstall == null) return;
    beginInstall(pendingInstall);
  }

  /**
   * v0.3.16: the disabled [설치할 수 없어요] button keeps a real listener (no no-op control) — if it
   * is ever reached it re-explains the block and the [파일 지우기] hint.
   */
  private void onBlockedInstallClick() {
    if (pendingInstall == null) return;
    String block = installCompatibility(pendingInstall);
    if (InstallCheck.isBlocked(block)) showPendingBlockedDialog(block);
  }

  /**
   * v0.1.11: one-tap retry from the failure state. When the release of the failed download is
   * still known it restarts that download (its previous APK was preserved); otherwise it runs
   * check-then-install again. Manual so the busy state and any error stay visible.
   */
  private void onRetryUpdateClick() {
    if (updateChecking || updateDownloading) return;
    AppUpdater.Release rel = pendingRelease;
    if (rel != null
        && rel.apkUrl != null
        && rel.apkName != null
        && AppUpdater.isNewer(versionLabel(), rel.tagName)) {
      startUpdate(rel);
      return;
    }
    checkThenInstall();
  }

  private void checkThenInstall() {
    startCheck(true, true);
  }

  private void startCheck(final boolean manual, final boolean installAfter) {
    if (updateChecking || updateDownloading) return;
    if (AppUpdater.checkShowsBusy(manual, installAfter)) {
      updateChecking = true;
      updateMessage = "";
      updateFailed = false;
      if (Tabs.SETTINGS.equals(tab)) render();
    }
    checkManual = manual;
    checkInstallAfter = installAfter;
    final CheckDelivery delivery = checkDelivery(manual, installAfter);
    if (!UPDATE_CHECK.begin(delivery)) {
      UPDATE_CHECK.adopt(delivery);
      return;
    }
    final String current = versionLabel();
    final Context app = getApplicationContext();
    try {
      UPDATE_CHECK_WORKER.execute(
          () -> {
            AppUpdater.Result res = null;
            // v0.3.4 (PayCal v0.5.6 cross-patch): measure the check on the monotonic clock
            // (System.nanoTime) so wall-clock changes never distort the elapsed ms.
            final long startedNanos = System.nanoTime();
            try {
              try {
                res = AppUpdater.checkLatest(current);
              } catch (Throwable t) {
                res = AppUpdater.Result.failure(message(t));
              }
              final long elapsedMs = UpdateHistory.elapsedSince(startedNanos, System.nanoTime());
              // v0.3.1: record the outcome + the UpdateHistory (v0.3.3: up to five lines, v0.3.4:
              // each with its elapsed ms) straight from the worker, so a screen recreated or
              // closed between completion and delivery (silent launch checks were never adopted)
              // can no longer lose what the check found.
              // v0.3.2 (PadCTS v1.3.8 · NextStop v0.1.28 cross-patch): a prefs write that throws
              // RuntimeException is swallowed here — before, it could escape the worker and skip
              // UPDATE_CHECK.complete(), leaving the check slot locked for the rest of the process.
              try {
                recordUpdateCheckOutcome(app, res, elapsedMs);
              } catch (RuntimeException ignored) {
              }
            } catch (Throwable t) {
              res = AppUpdater.Result.failure(message(t));
            } finally {
              // Always releases the slot (RUNNING -> DELIVERING), whatever happened above.
              UPDATE_CHECK.complete();
            }
            final AppUpdater.Result result = res;
            try {
              UPDATE_CHECK_MAIN.post(
                  () -> {
                    CheckDelivery target = UPDATE_CHECK.take();
                    if (target != null) target.onChecked(result, current);
                  });
            } catch (RuntimeException ignored) {
              // Main looper gone (process shutting down): drop the flight instead of locking it.
              UPDATE_CHECK.reset();
            }
          });
    } catch (RuntimeException e) {
      // v0.3.2: the worker executor rejected the task — release the slot and report the failure
      // instead of leaving the check permanently busy.
      UPDATE_CHECK.complete();
      UPDATE_CHECK.reset();
      updateChecking = false;
      updateFailed = true;
      lastUpdateCheckMs = System.currentTimeMillis();
      lastUpdateOk = false;
      lastUpdateError = UpdateHistory.sanitizeError(message(e));
      updateMessage = Lang.f("update_failed", lastUpdateError);
      // v0.3.3 audit: an executor rejection is a failed check too — it joins the check history
      // like every other result (the worker never ran, so nothing recorded it), and the
      // appended history is picked up before saveUpdateState() so it is not overwritten.
      recordUpdateCheckOutcome(this, AppUpdater.Result.failure(lastUpdateError));
      updateCheckHistoryRaw =
          SafePrefs.text(getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_UPDATE_HISTORY, "");
      if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = "";
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
    }
  }

  /**
   * v0.3.1: writes one finished check to "ui" prefs on the worker thread — when it ran, whether
   * it succeeded, the cleaned failure reason and the newest five results ({@link
   * UpdateHistory#append}). A failure to write is ignored (the in-memory delivery still updates
   * the screen); types are read through {@link SafePrefs} so a damaged old pref cannot throw.
   */
  private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res) {
    recordUpdateCheckOutcome(app, res, 0L);
  }

  /** v0.3.4: same as above with the check's elapsed ms stored in the history JSON ("ms"). */
  private static void recordUpdateCheckOutcome(Context app, AppUpdater.Result res, long elapsedMs) {
    if (app == null || res == null) return;
    long checkedAt = System.currentTimeMillis();
    boolean ok = res.ok;
    String err = ok ? "" : UpdateHistory.sanitizeError(res.error);
    try {
      synchronized (CHECK_HISTORY_LOCK) {
        SharedPreferences sp = app.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        sp.edit()
            .putLong(P_UPDATE_LAST_MS, checkedAt)
            .putBoolean(P_UPDATE_LAST_OK, ok)
            .putString(P_UPDATE_LAST_ERROR, err)
            .putString(
                P_UPDATE_HISTORY,
                UpdateHistory.append(SafePrefs.text(sp, P_UPDATE_HISTORY, ""), ok, checkedAt, err, elapsedMs))
            .apply();
      }
    } catch (RuntimeException ignored) {
    }
  }

  private void adoptUpdateCheck() {
    if (!UPDATE_CHECK.isBusy()) return;
    // v0.3.1 audit: a silent launch / daily check that finishes while the screen is recreated
    // used to be skipped here (never adopted), so its callback stayed on the dead activity and
    // the result was lost. Every in-flight check now adopts its delivery; only a user-visible
    // check (manual / check-then-install) turns on the busy state.
    if (AppUpdater.checkShowsBusy(checkManual, checkInstallAfter)) {
      updateChecking = true;
      updateMessage = "";
    }
    UPDATE_CHECK.adopt(checkDelivery(checkManual, checkInstallAfter));
  }

  private CheckDelivery checkDelivery(final boolean manual, final boolean installAfter) {
    return new CheckDelivery() {
      @Override
      public void onChecked(AppUpdater.Result res, String current) {
        if (isDestroyed() || isFinishing()) return;
        // v0.3.2: a null result can never reach the card (defensive: the worker always builds one).
        if (res == null) res = AppUpdater.Result.failure("");
        updateChecking = false;
        // v0.2.9 (PadCTS v1.3.3 cross-patch): every finished check records when it ran, whether it
        // succeeded and the failure reason — a silent automatic failure and a runtime exception
        // (startCheck turns a Throwable into Result.failure) included — so the retry interval
        // starts and the outcome survives a process restart. The visible updateFailed state stays
        // untouched for silent checks.
        // v0.3.1 (PadCTS v1.3.7 · PayCal v0.5.2 · SmoothOS v0.4.6 cross-patch): the reason is
        // cleaned (ANSI/control/FORMAT dropped, 120-char cap) before it is stored or shown, and
        // the history the worker already appended is picked up (never overwritten with a stale
        // value by the saveUpdateState() calls below).
        SharedPreferences p = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        updateCheckHistoryRaw = SafePrefs.text(p, P_UPDATE_HISTORY, "");
        // v0.3.3 audit: the same MAX_RAW_CHARS bound loadUpdateState applies — a damaged
        // over-long history value must not be re-read into memory and written back by
        // saveUpdateState() below.
        if (updateCheckHistoryRaw.length() > UpdateHistory.MAX_RAW_CHARS) updateCheckHistoryRaw = "";
        lastUpdateCheckMs = System.currentTimeMillis();
        lastUpdateOk = res.ok;
        lastUpdateError = res.ok ? "" : UpdateHistory.sanitizeError(res.error);
        if (!res.ok && AppUpdater.silentCheckFailure(manual, installAfter)) {
          saveUpdateState();
          return;
        }
        if (installAfter) {
          if (res.ok && res.updateAvailable) {
            pendingRelease = res.release;
            lastUpdateTag = res.release.displayTag();
            lastUpdateHadNewer = true;
            updateFailed = false;
            setUpdateDetails(res.release);
            updateMessage = Lang.f("update_available_status", res.release.version);
            saveUpdateState();
            if (Tabs.SETTINGS.equals(tab)) render();
            startUpdate(res.release);
            return;
          }
          if (res.ok) {
            pendingRelease = null;
            lastUpdateTag = res.release.displayTag();
            lastUpdateHadNewer = false;
            updateFailed = false;
            clearUpdateDetails();
            clearPendingInstall();
            updateMessage =
                Lang.f(
                    "update_up_to_date",
                    AppUpdater.upToDateVersion(current, res.release.displayTag()));
          } else {
            updateFailed = true;
            updateMessage = Lang.f("update_failed", lastUpdateError);
          }
          saveUpdateState();
          if (Tabs.SETTINGS.equals(tab)) render();
          return;
        }
        if (res.ok) {
          lastUpdateTag = res.release.displayTag();
          lastUpdateHadNewer = res.updateAvailable;
          pendingRelease = res.updateAvailable ? res.release : null;
          updateFailed = false;
          if (res.updateAvailable) setUpdateDetails(res.release);
          else clearUpdateDetails();
          if (!res.updateAvailable) clearPendingInstall();
          updateMessage =
              res.updateAvailable
                  ? Lang.f("update_available_status", res.release.version)
                  : Lang.f(
                      "update_up_to_date",
                      AppUpdater.upToDateVersion(current, res.release.displayTag()));
        } else {
          updateFailed = true;
          updateMessage = Lang.f("update_failed", lastUpdateError);
        }
        saveUpdateState();
        if (Tabs.SETTINGS.equals(tab)) render();
        if (res.ok
            && AppUpdater.shouldShowUpdateDialog(
                res.updateAvailable,
                res.release.version,
                promptedVersion,
                launchPopup,
                manual)) {
          if (!res.release.version.equals(promptedVersion)) {
            promptedVersion = res.release.version;
            saveUpdateState();
          }
          showUpdateDialog(res.release, current);
        }
      }
    };
  }

  /**
   * v0.2.7, v0.2.8: keeps the cleaned one-line release-notes summary, the cleaned full notes (for
   * the collapse/expand toggle), APK size and the validated release page URL of the newer release.
   */
  private void setUpdateDetails(AppUpdater.Release rel) {
    if (rel == null) {
      clearUpdateDetails();
      return;
    }
    updateNotesSummary = AppUpdater.summarizeLine(rel.body, UPDATE_NOTES_MAX_CHARS);
    updateNotesFull = AppUpdater.notesFull(rel.body);
    updateApkSize = Math.max(0L, rel.apkSize);
    lastUpdateHtmlUrl = AppUpdater.isAllowedReleasePageUrl(rel.htmlUrl) ? rel.htmlUrl : "";
  }

  private void clearUpdateDetails() {
    updateNotesSummary = "";
    updateNotesFull = "";
    lastUpdateHtmlUrl = "";
    updateApkSize = 0L;
  }

  /**
   * v0.2.7: reads the verified pending APK's manifest metadata (version, version code, minSdk)
   * and its byte size — no network, no install. Fields the platform cannot parse stay 0 / "" and
   * are shown as "?" instead of being guessed.
   */
  private AppUpdater.PendingMeta readPendingMeta(File apk) {
    String key = AppUpdater.regularFileKey(apk);
    if (key.isEmpty()) return null;
    // v0.3.13 (PayCal v0.6.6 · PadFont v1.3.19 parity): the metadata comes from its own cache on
    // a re-render and from the one shared archive read (readPendingArchive) on a miss.
    if (PENDING_META_CACHE.matches(apk) && PENDING_META_CACHE.meta() != null) {
      return PENDING_META_CACHE.meta();
    }
    PendingArchive archive = readPendingArchive(apk);
    if (archive == null) return null;
    PENDING_META_CACHE.store(apk, archive.meta);
    if (!archive.fingerprint.isEmpty() && PENDING_SIGNER_CACHE.get(apk) == null) {
      PENDING_SIGNER_CACHE.put(apk, archive.fingerprint, archive.signerState);
    }
    if (archive.parsed && !PENDING_INSTALL_CACHE.matches(apk)) {
      PENDING_INSTALL_CACHE.store(apk, archive.install);
    }
    return archive.meta;
  }

  private void showUpdateDialog(final AppUpdater.Release rel, String currentVersion) {
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.f("update_dialog_title", rel.version)), R.color.op_text);
    TextView versions = new TextView(this);
    versions.setText(
        Lang.f("update_dialog_versions", AppUpdater.normalizeVersion(currentVersion), rel.version));
    Views.textSize(versions, Views.BODY);
    dialogText(versions, R.color.op_text_secondary);
    versions.setPadding(0, dp(2), 0, dp(4));
    box.addView(versions);
    // v0.2.7: the update's APK size in decimal KB/MB/GB (only when the API supplied it).
    if (rel.apkSize > 0L) {
      dialogText(
          Views.caption(box, Lang.f("update_apk_size", AppUpdater.formatBytes(rel.apkSize))),
          R.color.op_text_muted);
    }
    // v0.3.15 (SmoothOS v0.6.3 parity): when the verified waiting APK is exactly this release,
    // the popup also shows its manifest info (versionCode · minSdk).
    // v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): the block decision is made from the
    // waiting APK itself (its own manifest · signer), never from the latest tag, so a blocked
    // waiting file is explained in the popup even when it is not this release.
    final String popupBlock =
        pendingInstall == null ? InstallCheck.OK : installCompatibility(pendingInstall);
    final boolean popupBlocked = InstallCheck.isBlocked(popupBlock);
    if (pendingInstall != null) {
      AppUpdater.PendingMeta pmeta = readPendingMeta(pendingInstall);
      if (pmeta != null
          && !pmeta.versionName.isEmpty()
          && AppUpdater.normalizeVersion(pmeta.versionName)
              .equals(AppUpdater.normalizeVersion(rel.version))) {
        String metaInfo = DownloadHistory.pendingMetaInfoLine(pmeta.versionCode, pmeta.minSdk);
        if (!metaInfo.isEmpty()) {
          dialogText(Views.caption(box, metaInfo), R.color.op_text_muted);
        }
      }
    }
    if (popupBlocked) {
      // v0.3.17: blocked waiting APK — title · shared reason sentence (pendingBlockReasonText,
      // same wording as the card and the blocked dialog) · [파일 지우기] hint.
      dialogText(
          Views.caption(
              box,
              Lang.t("update_blocked_title")
                  + "\n"
                  + pendingBlockReasonText(popupBlock)
                  + "\n"
                  + Lang.t("update_pending_delete_hint")),
          R.color.op_warning);
    }
    dialogText(Views.subheading(box, Lang.t("update_dialog_notes_title")), R.color.op_text);
    // v0.1.13: size the release-notes summary to the viewport and font scale (phone ≤ 320,
    // tablet ≤ 480 chars, minimum 160) instead of a fixed 6 × 140-char wall of text.
    android.content.res.Configuration ucfg = getResources().getConfiguration();
    int notesLimit =
        UiMetrics.popupNotesLimit(ucfg.screenWidthDp, ucfg.screenHeightDp, ucfg.fontScale);
    String notes = rel.notes(notesLimit);
    TextView notesView = new TextView(this);
    notesView.setText(notes.isEmpty() ? Lang.t("update_dialog_notes_empty") : notes);
    Views.textSize(notesView, UiMetrics.DIALOG_BODY_SP);
    dialogText(notesView, R.color.op_text_secondary);
    notesView.setLineSpacing(0, 1.2f);
    box.addView(notesView);
    final AlertDialog[] holder = new AlertDialog[1];
    // v0.3.17: a blocked waiting APK adds a third action ([파일 지우기]); the horizontal row is
    // kept for the two-button popup and the three buttons stack in the pinned vertical column.
    LinearLayout buttons = popupBlocked ? dialogButtons() : dialogButtonRow();
    if (popupBlocked) {
      // v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): [파일 지우기] shortcut — closes
      // this popup and opens the same confirmation dialog the card uses (name · decimal size ·
      // SHA-256 prefix), so the verified file is only removed after that second confirmation.
      Button deleteShortcut =
          dialogButton(
              buttons,
              Lang.t("update_dl_delete_btn"),
              false,
              () -> {
                if (holder[0] != null) holder[0].dismiss();
                confirmDeletePendingApk();
              });
      deleteShortcut.setContentDescription(Lang.t("update_dl_delete_a11y"));
    }
    dialogButton(
        buttons,
        Lang.t("update_later"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    dialogButton(
        buttons,
        Lang.t("update_now"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          startUpdate(rel);
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  private void startUpdate(final AppUpdater.Release rel) {
    if (updateChecking || updateDownloading) return;
    if (rel == null || rel.apkUrl == null || rel.apkName == null
        || !UpdateFileProvider.safeApkName(rel.apkName)) {
      updateFailed = true;
      updateMessage = Lang.t("update_no_asset");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    // v0.2.3 audit: both asset URLs must stay on this repo's own HTTPS release origin — the
    // API JSON supplies them verbatim and nothing used to reject a plain http:// or other host.
    if (!AppUpdater.trustedReleaseAssetUrl(rel.apkUrl)
        || (rel.shaUrl != null && !AppUpdater.trustedReleaseAssetUrl(rel.shaUrl))) {
      updateFailed = true;
      updateMessage = Lang.t("update_no_asset");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    if (!UPDATE_DOWNLOAD.begin(updateDelivery())) {
      updateDownloading = true;
      updateMessage = "";
      saveUpdateState();
      UPDATE_DOWNLOAD.adopt(updateDelivery());
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    pendingRelease = rel;
    final String digest = rel.digestSha256;
    final String apkName = rel.apkName;
    // v0.3.5: clear a stale cancel request before anything can observe this download (the
    // [다운로드 취소] button becomes visible with the render below).
    // v0.3.6: a new download starts from zero bytes and is not canceling; the progress line
    // reads the immutable snapshot instead of a stale message.
    // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): begin() and the flag reset share
    // UPDATE_CANCEL_LOCK with cancelUpdateDownload(), so a cancel landing right after this reset
    // can never be wiped by it.
    synchronized (UPDATE_CANCEL_LOCK) {
      updateDownloadCancelRequested = false;
      updateDownloadCanceling = false;
    }
    resetUpdateProgress();
    updateDownloading = true;
    updateFailed = false;
    updateMessage = "";
    saveUpdateState();
    if (Tabs.SETTINGS.equals(tab)) render();
    final Context app = getApplicationContext();
    UPDATE_DOWNLOAD_WORKER.execute(
        () -> {
          final Thread self = Thread.currentThread();
          // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): the thread reference and the
          // early-cancel check share UPDATE_CANCEL_LOCK with cancelUpdateDownload(), so
          // [다운로드 취소] can never miss this worker between the two steps.
          synchronized (UPDATE_CANCEL_LOCK) {
            UPDATE_DOWNLOAD_THREAD = self;
            if (updateDownloadCancelRequested) {
              updateDownloadCancelRequested = false;
              self.interrupt();
            }
          }
          final File dir = new File(app.getCacheDir(), "updates");
          File apk = new File(dir, apkName);
          boolean ok = false;
          boolean canceled = false;
          String msg;
          boolean toast = false;
          // v0.3.7: the download outcome stored in the three-record DownloadHistory
          // (ok · canceled · space · sha · failed) with its masked reason.
          String resultCode = "failed";
          String failDetail = "";
          // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): masked expected / actual SHA-256
          // prefixes of a checksum failure (SHA 기대 01234567… · 실제 fedcba98…).
          String shaWant = "";
          String shaGot = "";
          // v0.3.8: monotonic download duration in ms (System.nanoTime around the retry core).
          long elapsedMs = 0L;
          long dlStartNanos = 0L;
          try {
            // v0.1.3: never download into a symbolic link at cache/updates itself, and clear
            // orphaned .part files older than six hours before writing a new one.
            if (AppUpdater.isSymlink(dir)) {
              throw new IOException("unsafe updates dir");
            }
            if (!dir.isDirectory() && !dir.mkdirs()) {
              throw new IOException("cache/updates mkdirs failed");
            }
            if (AppUpdater.isSymlink(dir)) {
              throw new IOException("unsafe updates dir");
            }
            AppUpdater.pruneOrphanParts(
                dir, System.currentTimeMillis(), AppUpdater.ORPHAN_PART_MAX_AGE_MS);
            // v0.3.3 (SmoothOS v0.4.9 · PadCTS v1.3.10 cross-patch): both SHA-256 sources go
            // through AppUpdater.reconcileSha — when the API digest and the release's .sha256
            // asset are both present and disagree, the download is refused before any byte
            // is fetched.
            String shaText = null;
            if (rel.shaUrl != null) {
              try {
                shaText =
                    AppUpdater.httpGetAllowedString(rel.shaUrl, AppUpdater.TIMEOUT_MS, AppUpdater.TIMEOUT_MS);
              } catch (IOException ignored) {
              }
            }
            String expected = AppUpdater.reconcileSha(digest, shaText);
            if (expected == null) {
              // v0.3.10 (SmoothOS v0.5.7 · PadCTS v1.3.18 parity): the API digest and the published
              // .sha256 asset disagreeing is its own failure (digest-disagree) with both masked
              // prefixes; a fetched .sha256 asset whose own content is damaged keeps its cause
              // (len65 · name · two · empty · format) in the token "sha-asset:<cause>".
              String fromApi = AppUpdater.sha256Digest(digest);
              AppUpdater.ShaAsset parsedSha = AppUpdater.parseSha256Asset(shaText);
              String fromFile = parsedSha.digest;
              if (fromApi != null && fromFile != null && !fromApi.equals(fromFile)) {
                shaWant = fromApi;
                shaGot = fromFile;
                throw new IOException("digest-disagree");
              }
              if (fromApi == null
                  && shaText != null
                  && !parsedSha.ok()
                  && !parsedSha.cause.isEmpty()) {
                throw new IOException(AppUpdater.SHA_ASSET + ":" + parsedSha.cause);
              }
              throw new IOException(Lang.t("update_no_asset"));
            }

            // v0.3.6 (PadCTS v1.3.13 parity): AppUpdater itself throttles the progress callback
            // (first 0 bytes, whole percent changes of >= 64 KB, and the final byte), so every
            // callback updates the immutable snapshot and is handed to whichever screen owns the
            // download. The .part file is size- and SHA-256-verified before it atomically
            // replaces any old APK.
            AppUpdater.ProgressListener progress =
                new AppUpdater.ProgressListener() {
                  @Override
                  public void onProgress(long done, long total) {
                    noteUpdateProgress(done, total);
                    UPDATE_MAIN.post(
                        () -> {
                          UpdateDelivery t = UPDATE_DOWNLOAD.peek();
                          if (t != null) t.onProgress(done, total);
                        });
                  }

                  @Override
                  public void onVerifying() {
                    UPDATE_MAIN.post(
                        () -> {
                          UpdateDelivery t = UPDATE_DOWNLOAD.peek();
                          if (t != null) t.onVerifying();
                        });
                  }
                };
            // v0.3.5 (PadCTS v1.3.12 cross-patch): retry progress ("다시 시도 1/2") and a user
            // cancel — the retry listener posts to whichever screen owns the download callback,
            // and [다운로드 취소] interrupts this worker thread.
            AppUpdater.RetryListener retryListener =
                new AppUpdater.RetryListener() {
                  @Override
                  public void onRetry(final int retry, final int totalRetries) {
                    // v0.3.6: the retry number and the zeroed byte progress change in one
                    // snapshot before the UI hears about it.
                    noteUpdateRetry(retry, totalRetries);
                    UPDATE_MAIN.post(
                        () -> {
                          UpdateDelivery t = UPDATE_DOWNLOAD.peek();
                          if (t != null) t.onDownloadRetry(retry, totalRetries);
                        });
                  }
                };
            // v0.3.8: measure the download with the monotonic clock — includes retries and
            // their pauses, unaffected by a wall-clock change.
            dlStartNanos = System.nanoTime();
            AppUpdater.downloadVerified(rel.apkUrl, apk, expected, rel.apkSize, progress, retryListener);
            if (!AppUpdater.verifySha256(apk, expected)) {
              // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): on a checksum mismatch read the
              // received file's digest once more so the failure detail can show the masked
              // prefixes of the expected and the actual SHA-256 (this second hash only runs on
              // a mismatch).
              shaWant = expected;
              try {
                shaGot = AppUpdater.sha256Hex(apk);
              } catch (IOException ignored) {
              }
              //noinspection ResultOfMethodCallIgnored
              apk.delete();
              apk = null;
              msg = Lang.t("update_verify_failed");
              toast = true;
              resultCode = "sha";
              failDetail = "SHA-256 mismatch";
            } else {
              AppUpdater.pruneUpdateDownloads(dir, apk.getName());
              // v0.3.10 audit: remember the verified SHA-256 with its NOFOLLOW file key so the
              // card never re-hashes the APK on every render or activity recreation.
              storePendingSha(app, apk, expected);
              msg = Lang.t("update_install_ready");
              ok = true;
              resultCode = "ok";
            }
          } catch (Throwable t) {
            String detail = message(t);
            failDetail = detail == null ? "" : detail;
            // v0.3.5: a user cancel is not an error, and a full cache volume gets its own
            // storage sentence instead of the raw OS text.
            if (AppUpdater.isInterruptError(detail)) {
              canceled = true;
              msg = Lang.t("update_download_canceled");
              resultCode = "canceled";
              failDetail = "";
            } else if (AppUpdater.isSpaceFailure(detail)) {
              msg = Lang.t("update_download_space");
              resultCode = "space";
            } else if ("SHA-256 mismatch".equals(detail)) {
              msg = Lang.t("update_verify_failed");
              resultCode = "sha";
            } else if (detail != null
                && detail.toLowerCase(Locale.ROOT).startsWith(AppUpdater.SHA_ASSET + ":")) {
              // v0.3.10: the published .sha256 asset itself is damaged — checksum file damaged.
              msg = Lang.f("update_download_failed", UpdateHistory.reasonLabel(detail));
              resultCode = "sha";
            } else if ("digest-disagree".equals(detail)) {
              // v0.3.10: the API digest and the published checksum asset disagree.
              msg = Lang.f("update_download_failed", UpdateHistory.reasonLabel(detail));
              resultCode = "sha";
            } else {
              msg = Lang.f("update_download_failed", UpdateHistory.sanitizeError(detail));
              resultCode = "failed";
            }
            apk = null;
            ok = false;
          } finally {
            // v0.3.5: clear the interrupt flag so the pooled worker thread stays reusable.
            Thread.interrupted();
            // v0.3.8: record the monotonic duration on every exit (success, failure, cancel).
            if (dlStartNanos != 0L) {
              elapsedMs = UpdateProgress.elapsedMs(dlStartNanos, System.nanoTime());
            }
            // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): only this worker clears
            // its own thread reference; the cancel flags are cleared by the main-thread delivery
            // (onDownloaded) under UPDATE_CANCEL_LOCK so an old worker can never wipe a newer
            // download's cancel request, and a cancel racing the completion is still seen as
            // CANCEL_TOO_LATE by the delivery.
            if (UPDATE_DOWNLOAD_THREAD == self) UPDATE_DOWNLOAD_THREAD = null;
          }
          // v0.3.8 audit: one finish timestamp for the history record (no second clock read).
          final long finishedAt = System.currentTimeMillis();
          // v0.3.7: remember the outcome (result · time · elapsed ms · file · masked reason) in the
          // three-record download history shown on the card and in the diagnostics report. The
          // helper is guarded, so a damaged prefs file never turns the decided result into an error.
          // v0.3.9: a sha failure also keeps the masked expected / actual SHA-256 prefixes.
          recordDownloadOutcome(
              resultCode,
              ok && apk != null ? apk.getName() : "",
              failDetail,
              finishedAt,
              elapsedMs,
              shaWant,
              shaGot);
          // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): complete() shares
          // UPDATE_CANCEL_LOCK with cancelUpdateDownload(), so a [다운로드 취소] racing the
          // completion either wins (handled as CANCEL_TOO_LATE by the delivery) or is refused —
          // the canceling flag can never stay stuck true after the result is delivered.
          synchronized (UPDATE_CANCEL_LOCK) {
            UPDATE_DOWNLOAD.complete();
          }
          resetUpdateProgress();
          final boolean fOk = ok;
          final boolean fCanceled = canceled;
          final File fApk = apk;
          final String fMessage = msg;
          final boolean fToast = toast;
          UPDATE_MAIN.post(
              () -> {
                UpdateDelivery target = UPDATE_DOWNLOAD.take();
                if (target != null) target.onDownloaded(fOk, fApk, fMessage, fToast, fCanceled);
              });
        });
  }

  /**
   * v0.3.5 (PadCTS v1.3.12 cross-patch): [다운로드 취소] — interrupts the download worker. The
   * retry pause wakes up with InterruptedException and the body loop notices the flag at the
   * next read, so the download ends as cancelled with its .part removed (regular file only) and
   * any earlier verified APK untouched. A cancel before the worker thread starts is remembered
   * and applied at its start.
   */
  private void cancelUpdateDownload() {
    // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): the busy check, the delivering
    // check and the flag set happen under UPDATE_CANCEL_LOCK — shared with the worker's
    // complete(), the startUpdate flag reset and the delivery's capture/clear — so a cancel
    // racing a finished download never leaves updateDownloadCanceling stuck true. A cancel that
    // lands while the finished result waits for delivery still marks the request (the delivery
    // then reports CANCEL_TOO_LATE instead of opening the installer).
    final Thread t;
    synchronized (UPDATE_CANCEL_LOCK) {
      if (!UPDATE_DOWNLOAD.isBusy()) return;
      updateDownloadCancelRequested = true;
      updateDownloadCanceling = true;
      t = UPDATE_DOWNLOAD_THREAD;
    }
    if (Tabs.SETTINGS.equals(tab)) {
      if (updateStatusView != null) {
        // v0.3.8: the canceling sentence is announced in place of the last percentage.
        updateAnnounceBucket = -1;
        applyUpdateProgressUi();
      } else {
        render();
      }
    }
    if (t != null) t.interrupt();
  }

  private void adoptUpdateDownload() {
    if (!UPDATE_DOWNLOAD.isBusy()) return;
    updateDownloading = true;
    updateMessage = "";
    saveUpdateState();
    UPDATE_DOWNLOAD.adopt(updateDelivery());
  }

  /** v0.3.6: clears the immutable download-progress snapshot (a new download starts at 0 of unknown size). */
  private static void resetUpdateProgress() {
    updateProgressSnapshot = new DownloadProgress(0L, -1L, 0, 0);
    // v0.3.10: a new download starts its own monotonic clock for the remaining-time estimate.
    updateDownloadStartNanos = 0L;
    // v0.3.11: a new download starts with an empty recent-window (last 4 s) sample set.
    UPDATE_ETA_WINDOW.reset();
  }

  /**
   * v0.3.6: records the bytes received so far in one snapshot (keeps the current retry counters).
   * v0.3.10: the first event of a download (or a re-started attempt after a retry pause) sets
   * the monotonic start time used by the remaining-time estimate.
   * v0.3.11: each event also feeds the recent-window estimate ({@link UpdateProgress.EtaWindow})
   * with (done, elapsed since the attempt started); a new attempt resets the window.
   */
  private static void noteUpdateProgress(long done, long total) {
    DownloadProgress p = updateProgressSnapshot;
    if (done <= 0L || updateDownloadStartNanos == 0L) {
      updateDownloadStartNanos = System.nanoTime();
      UPDATE_ETA_WINDOW.reset();
    }
    long elapsed = UpdateProgress.elapsedMs(updateDownloadStartNanos, System.nanoTime());
    UPDATE_ETA_WINDOW.add(Math.max(0L, done), elapsed);
    updateProgressSnapshot =
        new DownloadProgress(Math.max(0L, done), total > 0L ? total : -1L, p.retry, p.retryMax);
  }

  /** v0.3.8: starts a retry attempt — zeroes the byte progress and remembers retry/max. */
  private static void noteUpdateRetry(int retry, int retryMax) {
    updateProgressSnapshot = new DownloadProgress(0L, -1L, retry, retryMax);
    // v0.3.10: the retry pause is not transfer time — restart the estimate clock.
    updateDownloadStartNanos = System.nanoTime();
    // v0.3.11: the retry attempt gets a fresh recent window (no ETA until 1 s of its own).
    UPDATE_ETA_WINDOW.reset();
  }

  /**
   * v0.3.6: the UPDATE card's progress line: {@code 내려받는 중 45% · 621 KB / 1.39 MB} when the
   * Content-Length was declared, {@code 내려받는 중 621 KB} (bytes only) without one, the retry
   * sentence while a retry is about to start, and {@code 다운로드를 취소하는 중…} first once the
   * user asked to cancel — a re-render after [다운로드 취소] never brings the percentage back.
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): a known total adds the average-speed
   * estimate {@code · 남은 시간 약 N초} once the download has run for at least 1 s (never while a
   * retry attempt is running — elapsed 0), and a chunked response shows the received decimal
   * size instead of a made-up percentage.
   * v0.3.11: the estimate comes from the recent 4-second window ({@link UpdateProgress.EtaWindow})
   * — the window is reset when a retry attempt begins, so a retry shows its ETA only after a
   * full second of its own transfer.
   */
  private static String updateProgressLine() {
    if (updateDownloadCanceling) return Lang.t("update_download_canceling");
    DownloadProgress p = updateProgressSnapshot;
    // v0.3.11: the attempt's elapsed time up to now — passed to the recent-window estimate so a
    // stalled transfer grows its remaining time instead of keeping the last sample's value.
    long start = updateDownloadStartNanos;
    long elapsedNow = start == 0L ? 0L : UpdateProgress.elapsedMs(start, System.nanoTime());
    String body;
    if (UpdateProgress.isDeterminate(p.total)) {
      body =
          Lang.f(
              "update_download_progress",
              UpdateProgress.progressBody(p.done, p.total, UPDATE_ETA_WINDOW, elapsedNow));
    } else if (p.done > 0L) {
      body = Lang.f("update_download_progress", UpdateProgress.progressBody(p.done, -1L, 0L));
    } else {
      return p.retry > 0
          ? Lang.f("update_download_retry", p.retry, p.retryMax)
          : Lang.t("update_downloading");
    }
    if (p.retry > 0) {
      body = Lang.f("update_download_retry_prefix", p.retry, p.retryMax, body);
    }
    return body;
  }

  private UpdateDelivery updateDelivery() {
    return new UpdateDelivery() {
      @Override
      public void onProgress(long done, long total) {
        if (isDestroyed() || isFinishing()) return;
        if (!updateDownloading) return;
        // v0.3.5: once a cancel is requested the status keeps saying so until the worker stops.
        // v0.3.6: the progress snapshot is already updated by the worker — the row only reads it.
        if (updateDownloadCancelRequested) return;
        updateMessage = "";
        if (Tabs.SETTINGS.equals(tab)) applyUpdateProgressUi();
      }

      @Override
      public void onDownloadRetry(int retry, int totalRetries) {
        if (isDestroyed() || isFinishing()) return;
        if (!updateDownloading) return;
        if (updateDownloadCancelRequested) return;
        // v0.3.5: "다시 시도 1/2 — 연결이 끊겨 다시 내려받는 중…" while the retry pause runs.
        // v0.3.6: the snapshot already carries the retry label and zeroed bytes.
        updateMessage = "";
        // v0.3.8: the retry notice is always announced, and the next percentage announces again.
        updateAnnounceBucket = -1;
        if (Tabs.SETTINGS.equals(tab)) applyUpdateProgressUi();
      }

      @Override
      public void onVerifying() {
        if (isDestroyed() || isFinishing()) return;
        if (updateDownloadCancelRequested) return;
        updateMessage = Lang.t("update_verifying");
        // v0.3.8: the verifying sentence replaces the last percentage, so it is announced too.
        updateAnnounceBucket = -1;
        if (Tabs.SETTINGS.equals(tab)) applyUpdateProgressUi();
      }

      @Override
      public void onDownloaded(boolean ok, File apk, String message, boolean toast) {
        if (isDestroyed() || isFinishing()) return;
        updateDownloading = false;
        updateFailed = !ok;
        updateMessage = message == null ? "" : message;
        saveUpdateState();
        if (Tabs.SETTINGS.equals(tab)) render();
        if (ok && apk != null) {
          beginInstall(apk, true);
        } else if (toast && !updateMessage.isEmpty()) {
          Toast.makeText(MainActivity.this, updateMessage, Toast.LENGTH_LONG).show();
        }
        applyDeferredThemeRecreate();
      }

      @Override
      public void onDownloaded(
          boolean ok, File apk, String message, boolean toast, boolean canceled) {
        // v0.3.9 audit (PadCTS v1.3.16 · PadFont v1.3.14 parity): the cancel-request capture and
        // the flag clear share UPDATE_CANCEL_LOCK with cancelUpdateDownload() and the worker's
        // complete(), so neither the flag nor the cancel request can slip between them.
        final boolean cancelRequested;
        synchronized (UPDATE_CANCEL_LOCK) {
          cancelRequested = updateDownloadCancelRequested || updateDownloadCanceling;
          updateDownloadCancelRequested = false;
          updateDownloadCanceling = false;
        }
        // v0.3.9: the flags are cleared even when this screen is already gone, so a late cancel
        // can never leave updateDownloadCanceling stuck true for the next screen.
        if (isDestroyed() || isFinishing()) return;
        if (canceled) {
          // v0.3.5: a user cancel is not a failure — no [다시 시도] button, just the notice.
          updateDownloading = false;
          updateFailed = false;
          updateMessage = message == null ? "" : message;
          saveUpdateState();
          if (Tabs.SETTINGS.equals(tab)) render();
          return;
        }
        // v0.3.8: a cancel request that arrived after verification is too late — the message
        // says so and the verified APK becomes a pending install without opening the installer
        // behind the user's back (CANCEL_TOO_LATE). v0.3.9: the outcome is computed from the
        // lock-protected cancel request captured above.
        final boolean lateCancel =
            UpdateProgress.cancelOutcome(cancelRequested, ok, canceled)
                    == UpdateProgress.CANCEL_TOO_LATE
                || (ok
                    && message != null
                    && message.equals(Lang.t("update_download_cancel_late")));
        if (lateCancel) {
          updateDownloading = false;
          updateFailed = false;
          updateMessage = Lang.t("update_download_cancel_late");
          saveUpdateState();
          if (Tabs.SETTINGS.equals(tab)) render();
          if (apk != null) beginInstall(apk, false);
          return;
        }
        onDownloaded(ok, apk, message, toast);
      }
    };
  }

  /** v0.1.11: updates the progress bar and status text in place during a download. */
  private void applyUpdateProgressUi() {
    final DownloadProgress p = updateProgressSnapshot;
    if (updateProgressBar != null && updateProgressBar.isAttachedToWindow()) {
      // v0.3.7: UpdateProgress.barState — a determinate 0..100 bar, indeterminate while the total
      // is unknown, and GONE once there is no active download or a cancel is in flight.
      int bar = UpdateProgress.barState(updateDownloading, updateDownloadCanceling, p.done, p.total);
      if (bar == UpdateProgress.BAR_HIDDEN) {
        updateProgressBar.setVisibility(View.GONE);
      } else if (bar == UpdateProgress.BAR_INDETERMINATE) {
        updateProgressBar.setVisibility(View.VISIBLE);
        if (!updateProgressBar.isIndeterminate()) updateProgressBar.setIndeterminate(true);
        // v0.3.8: a retry starts from zero — drop the failed attempt's percentage so the next
        // determinate progress never briefly shows the old value (0% / indeterminate reset).
        if (updateProgressBar.getProgress() != 0) updateProgressBar.setProgress(0);
      } else {
        updateProgressBar.setVisibility(View.VISIBLE);
        if (updateProgressBar.isIndeterminate()) updateProgressBar.setIndeterminate(false);
        if (updateProgressBar.getProgress() != bar) updateProgressBar.setProgress(bar);
      }
    }
    if (updateStatusView != null && updateStatusView.isAttachedToWindow()) {
      updateStatusView.setText(updateStatusText());
      // v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): TalkBack reads the progress only at 10%
      // / 1 MB bucket boundaries (downloadAnnounceBucket), or when a retry / verify / canceling
      // notice resets the bucket to -1 (force). The visible text still updates on every event.
      String text = updateStatusView.getText().toString();
      boolean announce = updateAnnounceBucket < 0;
      int bucket = downloadAnnounceBucket();
      if (bucket != updateAnnounceBucket) {
        updateAnnounceBucket = bucket;
        announce = true;
      }
      if (announce) updateStatusView.setContentDescription(text);
    }
    refreshSettingsGroupStatus(SettingsGroups.UPDATE);
  }

  /**
   * v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): TalkBack announcement bucket of the
   * current progress snapshot — 10% steps with a known total, 1 MB steps without one
   * ({@link UpdateProgress#announceBucket}). The progress row updates its contentDescription
   * only when this number changes, so TalkBack does not read out every 64 KB step while the
   * visible line keeps updating.
   */
  static int downloadAnnounceBucket() {
    DownloadProgress p = updateProgressSnapshot;
    return UpdateProgress.announceBucket(p.done, p.total);
  }

  private String installCompatibility(File apk) {
    // v0.3.16 audit: the waiting-file card now calls this on every render, so the installed
    // signer set and versionCode come from their process-lifetime caches instead of querying
    // PackageManager again each time.
    String mineSigners = installedSignerFull();
    long mineCode = installedVersionCode();
    // v0.3.13 (PadFont v1.3.19 · PayCal v0.6.6 parity): the archive fields come from the cache or
    // the one shared read (readPendingArchive · SignerCache · PendingMetaCache ·
    // InstallArchiveCache) instead of a second getPackageArchiveInfo call right before install.
    AppUpdater.InstallArchive install = null;
    boolean parsed = false;
    if (PENDING_INSTALL_CACHE.matches(apk)) {
      install = PENDING_INSTALL_CACHE.value();
      parsed = install != null;
    }
    if (!parsed) {
      PendingArchive archive = readPendingArchive(apk);
      if (archive != null) {
        parsed = archive.parsed;
        install = archive.install;
        if (parsed) {
          PENDING_INSTALL_CACHE.store(apk, install);
          if (!archive.fingerprint.isEmpty() && PENDING_SIGNER_CACHE.get(apk) == null) {
            PENDING_SIGNER_CACHE.put(apk, archive.fingerprint, archive.signerState);
          }
          if (!PENDING_META_CACHE.matches(apk)) PENDING_META_CACHE.store(apk, archive.meta);
        }
      }
    }
    String archivePkg = parsed && install != null ? install.packageName : null;
    String archiveSigners = parsed && install != null ? install.signers : "";
    long archiveCode = parsed && install != null ? install.versionCode : 0L;
    // v0.0.4: an APK Android cannot parse at all (truncated / corrupt download) is reported as
    // CORRUPT instead of passing as "unknown archive info".
    // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 · PayCal v0.6.10 parity): the same decision also
    // blocks an APK whose minSdk is newer than this device or whose versionCode equals the
    // installed app's (installing changes nothing). Unknown archive values never block.
    String base =
        InstallCheck.checkParsed(
            parsed, getPackageName(), archivePkg, mineSigners, archiveSigners, mineCode, archiveCode);
    if (!InstallCheck.OK.equals(base)) return base;
    AppUpdater.PendingMeta meta = readPendingMeta(apk);
    int minSdk = meta == null ? 0 : meta.minSdk;
    long code = archiveCode > 0L ? archiveCode : (meta == null ? 0L : meta.versionCode);
    return InstallCheck.pendingBlock(base, minSdk, code, Build.VERSION.SDK_INT, installedVersionCode());
  }

  private static String shortFirstSigner(String signers) {
    if (signers == null || signers.isEmpty()) return "";
    int comma = signers.indexOf(',');
    String first = comma >= 0 ? signers.substring(0, comma) : signers;
    return AppUpdater.shortFingerprint(first.trim());
  }

  /**
   * v0.2.9 (SmoothOS v0.4.3 cross-patch), v0.3.0: the installed app's signer cannot change while
   * this process lives (reinstalling kills the process), so a successful non-empty fingerprint is
   * cached for the process lifetime instead of querying PackageManager on every re-render.
   * Failures and empty reads are NOT cached, so a transient failure is retried next time.
   * v0.3.0 keeps the FULL canonical signer set in the cache (the one-line install summary
   * compares it with the pending APK's signer) and derives the short fingerprint from it.
   */
  private static volatile String installedFingerprintCache = "";

  private String installedSignerFull() {
    String cached = installedFingerprintCache;
    if (!cached.isEmpty()) return cached;
    try {
      android.content.pm.PackageInfo mine =
          getPackageManager()
              .getPackageInfo(getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
      String fp = signerFingerprints(mine);
      if (!fp.isEmpty()) installedFingerprintCache = fp;
      return fp;
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      return "";
    }
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): the installed app's versionCode, cached for the process
   * lifetime (an update restarts the process). 0 when unknown; failures are not cached.
   */
  private static volatile long installedVersionCodeCache = 0L;

  private long installedVersionCode() {
    long cached = installedVersionCodeCache;
    if (cached > 0L) return cached;
    try {
      android.content.pm.PackageInfo mine =
          getPackageManager().getPackageInfo(getPackageName(), 0);
      long code = Build.VERSION.SDK_INT >= 28 ? mine.getLongVersionCode() : mine.versionCode;
      if (code > 0L) installedVersionCodeCache = code;
      return code;
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      return 0L;
    }
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity — 설치 상태 캐시 수명주기): stamp of the
   * installed package state the in-memory caches were filled from (versionCode · lastUpdateTime,
   * see {@link InstallCheck#installedStamp}) — empty until the first resume read.
   */
  private static volatile String installedStateStamp = "";
  private static final Object INSTALLED_STATE_LOCK = new Object();

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): drops the installed-state caches
   * (installed signer · versionCode · waiting-APK signer / metadata / install-compatibility
   * caches) when the package's lastUpdateTime or versionCode changed since they were filled.
   * The pure comparison rule is {@link InstallCheck#installedStateStale}; a cold stamp only
   * records the stamp, an unreadable stamp (empty) never drops anything.
   */
  static void noteInstalledState(long versionCode, long lastUpdateTime) {
    String stamp = InstallCheck.installedStamp(versionCode, lastUpdateTime);
    if (stamp.isEmpty()) return;
    synchronized (INSTALLED_STATE_LOCK) {
      if (installedStateStamp.isEmpty()) {
        installedStateStamp = stamp;
        return;
      }
      if (!InstallCheck.installedStateStale(installedStateStamp, stamp)) return;
      installedFingerprintCache = "";
      installedVersionCodeCache = 0L;
      PENDING_SIGNER_CACHE.clear();
      PENDING_META_CACHE.clear();
      PENDING_INSTALL_CACHE.clear();
      installedStateStamp = stamp;
    }
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity): reads the installed package's
   * versionCode · lastUpdateTime once and invalidates the installed-state caches if the package
   * changed (called from onResume, so the once-a-second card refresh still never calls
   * PackageManager for the installed app).
   */
  private void refreshInstalledState() {
    try {
      android.content.pm.PackageInfo info =
          getPackageManager().getPackageInfo(getPackageName(), 0);
      long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
      noteInstalledState(code, info.lastUpdateTime);
    } catch (PackageManager.NameNotFoundException | RuntimeException e) {
      // unreadable package info leaves the caches and the last stamp as they are
    }
  }

  /** v0.2.8: short fingerprint of the installed app's signing certificate ("612dfbf9…32948c"), or "". */
  private String installedSignerShort() {
    return shortFirstSigner(installedSignerFull());
  }

  /**
   * v0.3.11 (PayCal v0.6.4 · PadCTS v1.3.19 parity): the waiting APK's signing key — the full
   * canonical signer set and its match state against the installed app — through the one-entry
   * {@link AppUpdater.SignerCache} keyed on path · NOFOLLOW size · NOFOLLOW mtime. A symbolic
   * link or non-regular entry is never read; an unreadable archive (empty fingerprint) is not
   * cached so a transient failure is retried on the next render.
   */
  private AppUpdater.SignerCache.Entry pendingSignerInfo(File apk) {
    AppUpdater.SignerCache.Entry none =
        new AppUpdater.SignerCache.Entry("", InstallCheck.SIGNER_STATE_UNKNOWN);
    if (apk == null || AppUpdater.isSymlink(apk) || !AppUpdater.isRegularNoFollow(apk)) return none;
    AppUpdater.SignerCache.Entry hit = PENDING_SIGNER_CACHE.get(apk);
    if (hit != null) return hit;
    // v0.3.13 (PadFont v1.3.19 · PayCal v0.6.6 parity): one archive read also yields the manifest
    // metadata and install-compatibility fields for their own caches.
    PendingArchive archive = readPendingArchive(apk);
    String fp = archive == null ? "" : archive.fingerprint;
    if (fp.isEmpty()) return none;
    int state = archive.signerState;
    PENDING_SIGNER_CACHE.put(apk, fp, state);
    if (!PENDING_META_CACHE.matches(apk)) PENDING_META_CACHE.store(apk, archive.meta);
    if (!PENDING_INSTALL_CACHE.matches(apk)) PENDING_INSTALL_CACHE.store(apk, archive.install);
    return new AppUpdater.SignerCache.Entry(fp, state);
  }

  /**
   * v0.3.13 (PadFont v1.3.19 · PayCal v0.6.6 parity): the single getPackageArchiveInfo read of
   * the waiting APK shared by the signing-key fingerprint, the signer match state, the manifest
   * metadata and the install-compatibility fields. A symbolic link, directory or special file is
   * never handed to PackageManager (null).
   */
  private static final class PendingArchive {
    final String fingerprint;
    final int signerState;
    final AppUpdater.PendingMeta meta;
    final AppUpdater.InstallArchive install;
    final boolean parsed;

    PendingArchive(
        String fingerprint,
        int signerState,
        AppUpdater.PendingMeta meta,
        AppUpdater.InstallArchive install,
        boolean parsed) {
      this.fingerprint = fingerprint == null ? "" : fingerprint;
      this.signerState = signerState;
      this.meta = meta;
      this.install = install;
      this.parsed = parsed;
    }
  }

  /**
   * v0.3.13: reads the waiting APK archive once — PackageManager.getPackageArchiveInfo with
   * GET_SIGNING_CERTIFICATES — and derives the signing certificate fingerprints, the signer match
   * state against the installed app, the manifest metadata (minSdk · version code · version name
   * · NOFOLLOW size) and the install-compatibility fields from that one result. This is the only
   * getPackageArchiveInfo call in the app.
   */
  private PendingArchive readPendingArchive(File apk) {
    if (apk == null || AppUpdater.isSymlink(apk) || !AppUpdater.isRegularNoFollow(apk)) return null;
    long size = AppUpdater.regularFileSize(apk);
    android.content.pm.PackageInfo archive = null;
    try {
      PackageManager pm = getPackageManager();
      archive =
          Build.VERSION.SDK_INT >= 33
              ? pm.getPackageArchiveInfo(
                  apk.getAbsolutePath(),
                  PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES))
              : pm.getPackageArchiveInfo(
                  apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
    } catch (RuntimeException ignored) {
    }
    int minSdk = 0;
    long code = 0L;
    String versionName = "";
    String pkg = "";
    String fp = "";
    boolean parsed = archive != null;
    if (archive != null) {
      try {
        if (archive.applicationInfo != null) minSdk = archive.applicationInfo.minSdkVersion;
        if (Build.VERSION.SDK_INT >= 28) code = archive.getLongVersionCode();
        else code = archive.versionCode;
        versionName = archive.versionName == null ? "" : archive.versionName.trim();
        pkg = archive.packageName == null ? "" : archive.packageName;
        fp = signerFingerprints(archive);
      } catch (RuntimeException ignored) {
      }
    }
    // v1.0.0 final audit: the summary caption / detail signer line use the compatibility state,
    // so a v3 key-rotation lineage that installCompatibility accepts is shown as 일치, not 불일치.
    int state =
        fp.isEmpty()
            ? InstallCheck.SIGNER_STATE_UNKNOWN
            : InstallCheck.signerCompatState(installedSignerFull(), fp);
    AppUpdater.PendingMeta meta = new AppUpdater.PendingMeta(minSdk, code, versionName, size);
    AppUpdater.InstallArchive install = new AppUpdater.InstallArchive(pkg, fp, code);
    return new PendingArchive(fp, state, meta, install, parsed);
  }

  /**
   * v0.3.0, v0.3.11: full canonical signer set of the verified pending APK through the
   * {@link AppUpdater.SignerCache}. Empty when the archive cannot be read (unknown, never guessed).
   */
  private String pendingSignerFull(File apk) {
    return pendingSignerInfo(apk).fingerprint;
  }

  /** v0.2.8: short fingerprint of the verified pending APK's signing certificate, or "". */
  private String pendingSignerShort(File apk) {
    return shortFirstSigner(pendingSignerFull(apk));
  }

  /**
   * v0.3.0: SHA-256 of the verified pending APK, memoized by file key (name:length:lastModified)
   * so the card does not re-hash the file on every render. Any failure or non-digest becomes ""
   * (the SHA caption and toggle are simply not shown).
   * v0.3.10 audit (PayCal v0.6.2 parity): the key and the size come from NOFOLLOW attributes
   * ({@link AppUpdater#regularFileKey}) so a planted symbolic link is never hashed or measured,
   * and the digest the download already verified is stored in prefs with that key — a render or
   * activity recreation reads the stored digest instead of re-hashing the whole APK every time.
   */
  private String pendingApkSha(File apk) {
    String key = AppUpdater.regularFileKey(apk);
    if (key.isEmpty()) return "";
    if (key.equals(pendingShaKey)) return pendingShaCache;
    SharedPreferences prefs = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
    String saved = SafePrefs.text(prefs, P_UPDATE_PENDING_SHA, "");
    String savedKey = SafePrefs.text(prefs, P_UPDATE_PENDING_SHA_KEY, "");
    String sha;
    if (key.equals(savedKey) && AppUpdater.isSha256Hex(saved)) {
      sha = saved.toLowerCase(Locale.ROOT);
    } else {
      try {
        sha = AppUpdater.sha256Hex(apk);
      } catch (IOException | RuntimeException e) {
        sha = "";
      }
      if (!AppUpdater.isSha256Hex(sha)) sha = "";
      if (!sha.isEmpty()) {
        try {
          prefs
              .edit()
              .putString(P_UPDATE_PENDING_SHA, sha)
              .putString(P_UPDATE_PENDING_SHA_KEY, key)
              .apply();
        } catch (RuntimeException ignored) {
        }
      }
    }
    pendingShaKey = key;
    pendingShaCache = sha;
    return sha;
  }

  /**
   * v0.3.10: stores the SHA-256 the download just verified together with the pending file's
   * NOFOLLOW key, so the update card and the success detail never re-hash the APK.
   */
  private static void storePendingSha(Context app, File apk, String sha) {
    if (app == null || apk == null || !AppUpdater.isSha256Hex(sha)) return;
    String key = AppUpdater.regularFileKey(apk);
    if (key.isEmpty()) return;
    try {
      app.getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(P_UPDATE_PENDING_SHA, sha.toLowerCase(Locale.ROOT))
          .putString(P_UPDATE_PENDING_SHA_KEY, key)
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  private static String signerFingerprints(android.content.pm.PackageInfo info) {
    android.content.pm.SigningInfo si = info == null ? null : info.signingInfo;
    if (si == null) return "";
    android.content.pm.Signature[] sigs =
        si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
    if (sigs == null) return "";
    String[] hex = new String[sigs.length];
    for (int i = 0; i < sigs.length; i++) {
      hex[i] = AppUpdater.sha256Hex(sigs[i].toByteArray());
    }
    return InstallCheck.normalizeFingerprints(hex);
  }

  private void beginInstall(File apk) {
    beginInstall(apk, true);
  }

  /**
   * v0.3.8: same checks as {@link #beginInstall(File)}; {@code openInstaller=false} keeps a
   * verified APK as a pending install (saved for the card's [업데이트 설치] button) without
   * opening the system installer — used when a cancel request arrived after verification
   * (CANCEL_TOO_LATE).
   */
  private void beginInstall(File apk, boolean openInstaller) {
    if (apk == null || !apk.isFile()) {
      updateMessage = Lang.t("update_cache_missing");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    if (AppUpdater.isSymlink(apk.getParentFile())) {
      // v0.1.3: a symbolic link at cache/updates itself is refused like a damaged archive — and
      // nothing is deleted through the link (that would remove a file in the target directory).
      pendingInstall = null;
      savePendingInstall(null);
      updateMessage = Lang.t(InstallCheck.statusKey(InstallCheck.CORRUPT));
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      showInstallBlockedDialog(InstallCheck.CORRUPT);
      return;
    }
    if (!AppUpdater.apkFileIntact(apk)) {
      // v0.1.2: a symbolic link (the installer would follow it outside cache/updates) or a
      // truncated / corrupt archive is never offered to the installer.
      //noinspection ResultOfMethodCallIgnored
      apk.delete();
      pendingInstall = null;
      savePendingInstall(null);
      updateMessage = Lang.t(InstallCheck.statusKey(InstallCheck.CORRUPT));
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      showInstallBlockedDialog(InstallCheck.CORRUPT);
      return;
    }
    final String reason = installCompatibility(apk);
    if (!InstallCheck.OK.equals(reason)) {
      if (InstallCheck.MIN_SDK.equals(reason) || InstallCheck.SAME_VERSION.equals(reason)) {
        // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): a valid file that this device cannot
        // install (minSdk newer) or that would change nothing (same versionCode) is kept in the
        // pending slot — the card shows the blocked [설치할 수 없어요] button and the [파일 지우기]
        // hint instead of deleting a verified download behind the user's back.
        pendingInstall = apk;
        savePendingInstall(apk);
        AppUpdater.PendingMeta pmeta = readPendingMeta(apk);
        String compat =
            pmeta == null
                ? ""
                : DownloadHistory.pendingCompatNotice(
                    pmeta.minSdk, pmeta.versionCode, Build.VERSION.SDK_INT, installedVersionCode());
        updateMessage = compat.isEmpty() ? Lang.t("update_blocked_title") : compat;
        saveUpdateState();
        if (Tabs.SETTINGS.equals(tab)) render();
        showPendingBlockedDialog(reason);
        return;
      }
      // v0.0.4: a corrupt/unreadable archive (or an APK that cannot be installed over this app)
      // is deleted instead of being retried from the cache or the pending slot.
      //noinspection ResultOfMethodCallIgnored
      apk.delete();
      pendingInstall = null;
      savePendingInstall(null);
      updateMessage = Lang.t(InstallCheck.statusKey(reason));
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      showInstallBlockedDialog(reason);
      return;
    }
    if (!openInstaller) {
      pendingInstall = apk;
      savePendingInstall(apk);
      updateMessage = Lang.t("update_download_cancel_late");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
      pendingInstall = apk;
      savePendingInstall(apk);
      Toast.makeText(this, Lang.t("update_need_install_permission"), Toast.LENGTH_LONG).show();
      try {
        Intent i =
            new Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName()));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
      } catch (RuntimeException e) {
        updateMessage = Lang.f("update_install_open_failed", UpdateHistory.sanitizeError(message(e)));
        saveUpdateState();
        if (Tabs.SETTINGS.equals(tab)) render();
      }
      return;
    }
    launchInstaller(apk);
  }

  /**
   * v0.3.17 (SmoothOS v0.6.5 · PadRemote v0.1.43 parity — 차단 사유 문장 통합): one human-readable
   * sentence for a blocked waiting APK, shared by the card callout · update popup · blocked dialog
   * · diagnostics report. The pure rule lives in
   * {@link DownloadHistory#pendingBlockReason(String, int, long, int, long)}; this reads the
   * waiting APK's own manifest metadata for it. A minSdk / same-versionCode block uses the
   * waiting APK's own compatibility notice ({@link DownloadHistory#pendingCompatNotice}), an
   * install-check block (signer · downgrade · package · corrupt) uses its
   * {@link InstallCheck#messageKey} sentence, and an unknown reason falls back to the blocked
   * title.
   */
  private String pendingBlockReasonText(String block) {
    AppUpdater.PendingMeta meta = pendingInstall == null ? null : readPendingMeta(pendingInstall);
    return DownloadHistory.pendingBlockReason(
        block,
        meta == null ? 0 : meta.minSdk,
        meta == null ? 0L : meta.versionCode,
        Build.VERSION.SDK_INT,
        installedVersionCode());
  }

  /**
   * v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): body of the install-blocked dialog — the
   * install-check explanation, the waiting APK's own compat notice for minSdk / same-versionCode
   * blocks (falling back to the blocked title), and the [파일 지우기] hint in every case.
   * v0.3.17: the reason sentence comes from the shared {@link #pendingBlockReasonText}.
   */
  private String installBlockedBody(final String reason) {
    String body = pendingBlockReasonText(reason);
    String hint = Lang.t("update_pending_delete_hint");
    if (!hint.isEmpty()) body = body + "\n\n" + hint;
    return body;
  }

  /** v0.3.16: a minSdk / same-versionCode block keeps the verified file pending and explains it. */
  private void showPendingBlockedDialog(final String reason) {
    showInstallBlockedDialog(reason);
  }

  private void showInstallBlockedDialog(final String reason) {
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("update_blocked_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(installBlockedBody(reason));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(6), 0, dp(6));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    final AppUpdater.Release rel = pendingRelease;
    if (rel != null && rel.htmlUrl != null && !rel.htmlUrl.isEmpty()) {
      // v0.3.0 audit: use the same repo-scoped release page rule as the update card (the raw
      // html_url is never opened directly).
      final String pageUrl = AppUpdater.releasePageUrl(rel.htmlUrl);
      dialogButton(
          buttons,
          Lang.t("update_open_release_page"),
          true,
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            openUrl(pageUrl);
          });
    }
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  private void openUrl(String url) {
    // v0.2.5 audit, v0.2.7: only an https GitHub URL of this repository (or one of the exact
    // official guide links listed in GuideLinks) ever reaches the system browser. The strict
    // check URL policy no longer accepts other repositories' paths, so the official cross-link
    // (PadCTS release page) is allowed through the explicit GuideLinks allowlist only.
    if (!GuideLinks.isWebUrl(url)) return;
    if (!GuideLinks.isOfficialLink(url) && !AppUpdater.isAllowedCheckUrl(url)) return;
    try {
      Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
      view.addCategory(Intent.CATEGORY_BROWSABLE);
      startActivity(view);
    } catch (RuntimeException e) {
      // v0.2.10 audit: show the copied-link toast only when the copy really succeeded; before,
      // a failed copy still claimed "링크를 복사했어요".
      copyWithToast(url, "guide_link_copied", "copy_failed_toast");
    }
  }

  /**
   * v0.2.10 (PadCTS v1.3.4 · PayCal v0.4.9 cross-patch): shares the verified release page address
   * through the system share sheet (ACTION_SEND chooser). Only this repository's https release
   * page passes (the same rule [릴리스 페이지 열기] obeys); when no share target can be opened,
   * the address falls back to the clipboard and the copy result picks the toast.
   */
  private void shareReleasePage(final String url) {
    if (!GuideLinks.isWebUrl(url) || !AppUpdater.isAllowedReleasePageUrl(url)) return;
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, Lang.t("update_share_chooser"));
      send.putExtra(Intent.EXTRA_TEXT, url);
      // With no share target, copy the address instead of opening an empty chooser (the
      // manifest <queries> declares ACTION_SEND text/plain so this check is accurate on 11+).
      if (send.resolveActivity(getPackageManager()) == null) {
        copyWithToast(url, "update_url_copied_toast", "copy_failed_toast");
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("update_share_chooser")));
    } catch (RuntimeException e) {
      copyWithToast(url, "update_url_copied_toast", "copy_failed_toast");
    }
  }

  /**
   * v0.2.10, v0.3.0 (PayCal v0.5.1 · PadCTS v1.3.6 · SmoothOS v0.4.5 cross-patch): keeps the
   * remembered expand states tied to what they control.
   *
   * <p>— No newer release: remove {@code update_notes_open} and {@code update_notes_version}.
   * — A different release version: remove {@code update_notes_open} and record the new version
   * ({@code update_notes_version}), so new notes always start collapsed.
   * — No verified pending APK (or no SHA-256 digest): remove {@code update_sha_open} and
   * {@code update_sha_apk}.
   * — A different pending APK file: remove {@code update_sha_open} and record the new file
   * ({@code update_sha_apk}).
   *
   * <p>The removals use {@link SharedPreferences#contains(String)} / {@code remove}, so a stale
   * value of the wrong type left by an older version or a hand-edited file is cleaned too (the
   * old SafePrefs.bool check treated it as false and left the key behind). The last version / file
   * that a toggle belongs to is remembered with {@link AppUpdater#toggleStale}.
   */
  static void syncUpdateTogglePrefs(
      SharedPreferences prefs, String newerVersion, String pendingApk, boolean hasPendingSha) {
    if (prefs == null) return;
    SharedPreferences.Editor ed = null;
    boolean hasNewer = newerVersion != null && !newerVersion.isEmpty();
    if (!hasNewer) {
      if (prefs.contains(P_UPDATE_NOTES_OPEN) || prefs.contains(P_UPDATE_NOTES_VERSION)) {
        ed = prefs.edit().remove(P_UPDATE_NOTES_OPEN).remove(P_UPDATE_NOTES_VERSION);
      }
    } else if (AppUpdater.toggleStale(
        SafePrefs.text(prefs, P_UPDATE_NOTES_VERSION, ""), newerVersion)) {
      ed =
          (ed == null ? prefs.edit() : ed)
              .remove(P_UPDATE_NOTES_OPEN)
              .putString(P_UPDATE_NOTES_VERSION, newerVersion);
    }
    boolean hasPending =
        pendingApk != null && !pendingApk.isEmpty() && hasPendingSha;
    if (!hasPending) {
      if (prefs.contains(P_UPDATE_SHA_OPEN) || prefs.contains(P_UPDATE_SHA_APK)) {
        ed = (ed == null ? prefs.edit() : ed).remove(P_UPDATE_SHA_OPEN).remove(P_UPDATE_SHA_APK);
      }
    } else if (AppUpdater.toggleStale(SafePrefs.text(prefs, P_UPDATE_SHA_APK, ""), pendingApk)) {
      ed =
          (ed == null ? prefs.edit() : ed)
              .remove(P_UPDATE_SHA_OPEN)
              .putString(P_UPDATE_SHA_APK, pendingApk);
    }
    if (ed != null) ed.apply();
  }

  private void launchInstaller(File apk) {
    if (apk == null || !apk.isFile()) {
      updateMessage = Lang.t("update_cache_missing");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
      return;
    }
    try {
      Uri uri = UpdateFileProvider.uriFor(apk.getName());
      Intent i = new Intent(Intent.ACTION_VIEW);
      i.setDataAndType(uri, UpdateFileProvider.MIME_APK);
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      i.setClipData(ClipData.newRawUri("apk", uri));
      startActivity(i);
    } catch (ActivityNotFoundException e) {
      updateMessage = Lang.t("update_no_installer");
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
    } catch (RuntimeException e) {
      updateMessage = Lang.f("update_install_open_failed", UpdateHistory.sanitizeError(message(e)));
      saveUpdateState();
      if (Tabs.SETTINGS.equals(tab)) render();
    }
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): a check failure-class chip tap — selects that class, or
   * clears back to 전체 when the already selected class chip is tapped again.
   */
  private void toggleHistoryCategoryFilter(String filter) {
    setHistoryFilter(UpdateHistory.toggleClassFilter(historyFilter, filter));
  }

  /** v0.3.2: selects a check-history filter chip (전체 · 성공 · 실패) and re-renders the card. */
  private void setHistoryFilter(String filter) {
    String f = UpdateHistory.normalizeFilter(filter);
    if (f.equals(UpdateHistory.normalizeFilter(historyFilter))) return;
    historyFilter = f;
    // v0.3.12 (PadCTS v1.3.20 parity): remember the choice in the "ui" prefs before re-rendering.
    persistCheckFilter(f);
    // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): the rebuilt chip takes TalkBack focus.
    pendingChipFocusTag = "check-chip:" + f;
    render();
  }

  /** v0.3.12: stores the selected check filter (a valid key of at most 16 chars) in "ui" prefs. */
  private void persistCheckFilter(String filter) {
    String f = UpdateHistory.normalizeFilter(filter);
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(UpdateHistory.PREF_FILTER, f)
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.3.12 (PadCTS v1.3.20 parity): start-up hygiene for the remembered check filter — a value
   * that is not a String, is not one of 전체 · 성공 · 실패, or is longer than
   * {@link UpdateHistory#MAX_FILTER_CHARS} is removed; a valid key is restored into
   * {@link #historyFilter} so the first render after a restart already shows the remembered
   * selection.
   */
  private void cleanCheckFilterPref(SharedPreferences prefs) {
    historyFilter = UpdateHistory.FILTER_ALL;
    if (prefs == null) return;
    try {
      if (!prefs.contains(UpdateHistory.PREF_FILTER)) return;
      java.util.Map<String, ?> all = prefs.getAll();
      Object raw = all == null ? null : all.get(UpdateHistory.PREF_FILTER);
      String valid = UpdateHistory.migrateStoredFilter(raw);
      if (valid.isEmpty()) {
        prefs.edit().remove(UpdateHistory.PREF_FILTER).apply();
        return;
      }
      // v0.3.14 (PadCTS v1.3.23 · PadFont v1.3.20 parity): a padded valid key (" http5xx ") is
      // migrated to the exact key once; an already valid selection stays untouched.
      if (!valid.equals(raw)) {
        prefs.edit().putString(UpdateHistory.PREF_FILTER, valid).apply();
      }
      historyFilter = valid;
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.3.1: [기록 비우기] — clears only the stored update check history after a counted
   * confirmation; the last check result, the pending release and a downloaded APK stay as they
   * are. A failed confirmation returns without touching anything.
   */
  private void showClearUpdateHistoryDialog() {
    if (isDestroyed() || isFinishing()) return;
    final List<UpdateHistory.Record> checkHistory = UpdateHistory.parse(updateCheckHistoryRaw);
    final int count = checkHistory.size();
    if (count <= 0) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("update_history_clear_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(Lang.f("update_history_clear_body", count));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_history_clear_positive"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          clearUpdateHistory();
        });
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.6 (PadCTS v1.3.9 parity): removes orphaned accordion keys ({@code open.*}/{@code help.*}
   * not in {@link AccordionPrefs#KEYS}) and known accordion keys whose stored value is not a
   * Boolean. A damaged prefs snapshot is ignored, never thrown.
   */
  private void cleanOrphanAccordionPrefs() {
    try {
      SharedPreferences p = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
      java.util.Map<String, ?> all = p.getAll();
      java.util.List<String> stale = AccordionPrefs.staleKeys(all);
      if (stale.isEmpty()) return;
      SharedPreferences.Editor ed = p.edit();
      for (String k : stale) ed.remove(k);
      ed.apply();
    } catch (RuntimeException ignored) {
    }
  }

  /** v0.3.1: removes only the update check history (last result / pending update untouched). */
  private void clearUpdateHistory() {
    final int cleared;
    // v0.3.2: after clearing the history the filter chips are gone — start at 전체 again.
    // v0.3.12: the remembered ui pref resets to 전체 too, so the next check record is never hidden.
    historyFilter = UpdateHistory.FILTER_ALL;
    // v0.3.6: the collapse state (open.update_history) is dropped with the history too.
    // v0.3.12 audit: the same CHECK_HISTORY_LOCK the check worker holds — a check finishing at
    // the moment of the clear can no longer write its pre-clear list back over the clear.
    // v0.3.13 (PayCal v0.6.6 parity): the removed history is kept in memory once for [되돌리기].
    synchronized (CHECK_HISTORY_LOCK) {
      SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
      // v0.3.13 audit: the stored pref is the authoritative copy (a check worker may have
      // appended since the last render) — stash exactly what is removed.
      String before = SafePrefs.text(sp, P_UPDATE_HISTORY, "");
      lastClearedCheckRaw = before;
      cleared = UpdateHistory.parse(before).size();
      lastClearedCheckCount = cleared;
      updateCheckHistoryRaw = "";
      sp.edit()
          .remove(P_UPDATE_HISTORY)
          .remove(KEY_UPDATE_HISTORY_OPEN)
          .remove(KEY_UPDATE_RECORDS_OPEN)
          .putString(UpdateHistory.PREF_FILTER, UpdateHistory.FILTER_ALL)
          .apply();
    }
    Toast.makeText(this, Lang.t("update_history_cleared_toast"), Toast.LENGTH_SHORT).show();
    render();
    showUndoClearCheckDialog(cleared);
  }

  /**
   * v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): right after [기록 비우기] a confirmation
   * offers a one-time [되돌리기] that restores the removed check history when no new check record
   * has arrived in between.
   */
  private void showUndoClearCheckDialog(final int count) {
    if (isDestroyed() || isFinishing() || count <= 0) return;
    String bodyText = UpdateHistory.clearUndoBody(count);
    if (bodyText.isEmpty()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, UpdateHistory.clearUndoTitle()), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(bodyText);
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_undo_btn"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          int restored = undoClearUpdateHistory();
          Toast.makeText(this, UpdateHistory.undoDoneToast(restored), Toast.LENGTH_SHORT).show();
          render();
        });
    dialogButton(
        buttons,
        Lang.t("update_detail_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    // v0.3.14: a recreated screen re-shows this confirmation; any dismissal (button, back,
    // outside tap, replacement) clears the remembered kind through the dismiss hook.
    dialogDismissHook = () -> undoDialogKind = "";
    if (!presentDialog(dialog)) return;
    undoDialogKind = "check";
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.13: restores the check history kept by the last [기록 비우기] once — refuses (0) when the
   * stash is empty or a new check record already filled the history.
   */
  private int undoClearUpdateHistory() {
    synchronized (CHECK_HISTORY_LOCK) {
      String stash = lastClearedCheckRaw;
      int count = lastClearedCheckCount;
      lastClearedCheckRaw = "";
      lastClearedCheckCount = 0;
      if (stash == null || stash.isEmpty() || count <= 0) return 0;
      try {
        SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        // v0.3.16 audit (SmoothOS v0.6.4 parity): the same rule as canUndo — only a real new
        // record blocks the restore; "[]", "[{}]" or damaged JSON hold no record.
        if (!UpdateHistory.canUndo(stash, count, SafePrefs.text(sp, P_UPDATE_HISTORY, ""))) return 0;
        sp.edit().putString(P_UPDATE_HISTORY, stash).apply();
        updateCheckHistoryRaw = stash;
        return count;
      } catch (RuntimeException e) {
        return 0;
      }
    }
  }

  /**
   * v0.3.7 (PadCTS v1.3.14 · PayCal v0.5.9 · PadFont v1.3.11 cross-patch): appends one download
   * outcome to the stored three-record history (result · time · file · masked reason). Guarded so
   * a damaged or unwritable prefs file never hides the already-decided download result.
   */
  private void recordDownloadOutcome(
      String result,
      String file,
      String detail,
      long finishedAt,
      long elapsedMs,
      String shaExpected,
      String shaActual) {
    try {
      synchronized (DOWNLOAD_HISTORY_LOCK) {
        SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        String cur = SafePrefs.text(sp, P_DOWNLOAD_HISTORY, "");
        String next =
            DownloadHistory.append(
                cur, result, finishedAt, elapsedMs, file, detail, shaExpected, shaActual);
        sp.edit().putString(P_DOWNLOAD_HISTORY, next).apply();
      }
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): failure-detail dialog for one failed
   * download-history row — time · elapsed ms, result, the token-masked full reason (up to 200
   * chars) and the next step. v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): every failure
   * dialog also offers [복사] (copies the same masked body with an honest toast) and scrolls its
   * body inside a height-capped ScrollView. A retryable failure with a known newer release also
   * offers [다시 다운로드] (stacked column so the labels never wrap at 360 dp / 1.15×); otherwise
   * a single [닫기] button.
   */
  private void showDownloadHistoryDetail(
      final DownloadHistory.Record rec, final String timeText) {
    if (isDestroyed() || isFinishing() || rec == null) return;
    final boolean hasPending = pendingInstall != null;
    if (!DownloadHistory.detailOpenable(rec, hasPending)) return;
    String msg = downloadDetailText(rec, timeText, hasPending);
    if (msg.isEmpty()) return;
    final Runnable copyDetail = () -> copyDownloadDetail(msg);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, DownloadHistory.detailTitle(rec)), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(msg);
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    // v0.3.9: the long reason (200 chars at 1.15×) scrolls inside a height-capped ScrollView so
    // the [복사] / [닫기] / [다시 다운로드] buttons stay reachable on a 360 dp screen.
    box.addView(
        Views.cappedScroll(
            this,
            body,
            Math.min(
                dp(420),
                (int) (getResources().getDisplayMetrics().heightPixels * 0.5f))));
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): [복사] sits on top of the stacked column
    // and copies the same masked body the dialog shows (failure and success details).
    dialogButton(
        buttons,
        Lang.t("update_dl_detail_copy_btn"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          copyDetail.run();
        });
    final boolean failure = DownloadHistory.isFailure(rec);
    // v0.3.11 (PadCTS v1.3.19 parity): [다시 다운로드] is offered only on the NEWEST failed
    // record — an older failure stays read-only ([복사] · [닫기] · [파일 지우기]).
    final List<DownloadHistory.Record> dlHistoryNow =
        DownloadHistory.parse(
            SafePrefs.text(
                getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""));
    boolean canRetry =
        failure
            && DownloadHistory.retryable(rec)
            && DownloadHistory.isNewestFailure(rec, dlHistoryNow)
            && lastUpdateHadNewer
            && !lastUpdateTag.isEmpty();
    if (canRetry) {
      dialogButton(
          buttons,
          Lang.t("update_dl_retry_btn"),
          true,
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            startRedownload();
          });
    }
    // v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): [파일 지우기] appears on the failure and
    // success details while a waiting APK exists and asks for confirmation first.
    if (hasPending) {
      dialogButton(
          buttons,
          Lang.t("update_dl_delete_btn"),
          !failure,
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            confirmDeletePendingApk();
          });
    }
    dialogButton(
        buttons,
        Lang.t("update_detail_close"),
        !canRetry && failure,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.10: the detail body of one download record with the waiting APK summary block when the
   * verified file is still on disk (name · NOFOLLOW decimal size · stored SHA-256 prefix).
   */
  private String downloadDetailText(
      DownloadHistory.Record rec, String timeText, boolean hasPending) {
    String name = "";
    long size = 0L;
    String sha = "";
    String fpShort = "";
    int signerState = InstallCheck.SIGNER_STATE_UNKNOWN;
    String metaInfo = "";
    String compatNotice = "";
    if (hasPending && pendingInstall != null) {
      name = pendingInstall.getName();
      size = AppUpdater.regularFileSize(pendingInstall);
      sha = pendingApkSha(pendingInstall);
      // v0.3.11 (PayCal v0.6.3 · PadCTS v1.3.19 parity): the success detail also names the
      // waiting APK's signing key and whether it matches the installed app.
      AppUpdater.SignerCache.Entry signer = pendingSignerInfo(pendingInstall);
      fpShort = shortFirstSigner(signer.fingerprint);
      signerState = signer.state;
      // v0.3.15 (SmoothOS v0.6.3 parity): the waiting APK's manifest info line (versionCode ·
      // minSdk) and an advance notice when installing cannot run or changes nothing.
      AppUpdater.PendingMeta meta = readPendingMeta(pendingInstall);
      if (meta != null) {
        metaInfo = DownloadHistory.pendingMetaInfoLine(meta.versionCode, meta.minSdk);
        compatNotice =
            DownloadHistory.pendingCompatNotice(
                meta.minSdk, meta.versionCode, Build.VERSION.SDK_INT, installedVersionCode());
      }
    }
    return DownloadHistory.detailMessage(
        rec, timeText, name, size, sha, fpShort, signerState, metaInfo, compatNotice);
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 parity): [파일 지우기] asks first — the confirmation
   * repeats the waiting file's summary (name · decimal size · SHA-256 prefix) so a wrong tap can
   * never delete the verified update file. A running download is refused before any dialog.
   */
  private void confirmDeletePendingApk() {
    if (isDestroyed() || isFinishing()) return;
    if (updateDownloading || UPDATE_DOWNLOAD.isBusy()) {
      Toast.makeText(this, Lang.t("update_dl_delete_busy_toast"), Toast.LENGTH_SHORT).show();
      return;
    }
    // v0.3.17 audit: with no waiting APK there is nothing to confirm or delete — before, this
    // fell through to deletePendingApkNow() with an empty name, where deletePendingFile reports
    // "already gone" and the [파일 지우기] toast falsely said a file was deleted.
    if (pendingInstall == null) return;
    String summary =
        DownloadHistory.pendingSummary(
            pendingInstall.getName(),
            AppUpdater.regularFileSize(pendingInstall),
            pendingApkSha(pendingInstall));
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("update_dl_delete_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(Lang.f("update_dl_delete_body", summary));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_dl_delete_btn"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          deletePendingApkNow();
        });
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.10 (PayCal v0.6.2 · PadCTS v1.3.18 · PadFont v1.3.15 parity): [파일 지우기] after the
   * confirmation — refuses while a download runs, deletes the verified file (a symbolic link as
   * the link only, a directory preserved) through {@link AppUpdater#deletePendingFile}, clears
   * the pending prefs and the memoized SHA-256/signer caches, then re-renders with an honest
   * toast.
   */
  private void deletePendingApkNow() {
    if (isDestroyed() || isFinishing()) return;
    if (updateDownloading || UPDATE_DOWNLOAD.isBusy()) {
      Toast.makeText(this, Lang.t("update_dl_delete_busy_toast"), Toast.LENGTH_SHORT).show();
      return;
    }
    // v0.3.17 audit: an empty pending slot has nothing to delete — deletePendingFile(dir, "") would
    // answer "already gone" and show a false [파일 지우기] success toast.
    if (pendingInstall == null) return;
    File dir = new File(getCacheDir(), "updates");
    String name = pendingInstall.getName();
    boolean deleted = AppUpdater.deletePendingFile(dir, name);
    pendingInstall = null;
    savePendingInstall(null);
    Toast.makeText(
            this,
            Lang.t(deleted ? "update_dl_deleted_toast" : "update_dl_delete_failed_toast"),
            Toast.LENGTH_SHORT)
        .show();
    render();
  }

  /**
   * v0.3.16 (NextStop v0.1.42 parity): one-tap cleanup of old .idsig/.part leftovers in
   * cache/updates. Refused while a download is in flight (the button is disabled too); follows
   * the NOFOLLOW / directory-safe rules of {@link UpdateStorage#clean} and toasts the honest
   * result before redrawing.
   */
  private void cleanStaleUpdateFiles() {
    if (isDestroyed() || isFinishing()) return;
    if (updateDownloading || UPDATE_DOWNLOAD.isBusy()) {
      Toast.makeText(this, Lang.t("update_storage_busy_toast"), Toast.LENGTH_SHORT).show();
      return;
    }
    File dir = new File(getCacheDir(), "updates");
    String keep =
        pendingInstall == null || !UpdateFileProvider.safeApkName(pendingInstall.getName())
            ? ""
            : pendingInstall.getName();
    UpdateStorage.CleanResult res =
        UpdateStorage.clean(dir, keep, System.currentTimeMillis());
    Toast.makeText(
            this,
            UpdateStorage.cleanToast(res.removedCount, res.freedBytes, res.failedCount),
            Toast.LENGTH_SHORT)
        .show();
    render();
  }

  /**
   * v0.3.10 (v0.3.9 next candidate 3): [공유] for the download records only — the heading, the
   * masked record lines and the statistics line go through the system share sheet (ACTION_SEND
   * text/plain, no new permission). No share target or a runtime failure falls back to the
   * clipboard with "공유 앱이 없어 복사했습니다".
   */
  private void shareDownloadHistory() {
    List<DownloadHistory.Record> records =
        DownloadHistory.parse(
            SafePrefs.text(
                getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""));
    String body = DownloadHistory.shareBody(records);
    if (body.isEmpty()) return;
    String subject = DownloadHistory.shareSubject(versionLabel());
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, subject);
      send.putExtra(Intent.EXTRA_TEXT, body);
      if (send.resolveActivity(getPackageManager()) == null) {
        copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("update_dl_share_chooser")));
    } catch (RuntimeException e) {
      copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
    }
  }

  /**
   * v0.3.11 (PadCTS v1.3.19 · PayCal v0.6.3 parity): [기록 요약] — the check history and the
   * download history in one dialog: recent success rate · average ms, outcome counts and the
   * newest failure of both, with [복사] · [공유] · [닫기] in one stacked column. The body is the
   * same text [복사] copies and [공유] sends.
   */
  private void showUpdateSummaryDialog() {
    if (isDestroyed() || isFinishing()) return;
    List<UpdateHistory.Record> checks = UpdateHistory.parse(updateCheckHistoryRaw);
    List<DownloadHistory.Record> downloads =
        DownloadHistory.parse(
            SafePrefs.text(
                getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""));
    // v0.3.14 (PayCal v0.6.7 · PadFont v1.3.20 parity): the summary states the filters the card
    // actually shows (effectiveFilter — a vanished class selection reads 전체, never a ghost 0).
    final String checkFilterNow = UpdateHistory.effectiveFilter(historyFilter, checks);
    final String dlFilterNow = DownloadHistory.effectiveFilter(downloadFilter, downloads);
    final String msg =
        UpdateHistory.summaryDialogBody(checks, downloads, checkFilterNow, dlFilterNow);
    if (msg.isEmpty()) return;
    final String cur = AppUpdater.normalizeVersion(versionLabel());
    final String version = cur.isEmpty() ? "?" : cur;
    final String subject = Lang.f("update_summary_share_subject", version);
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("update_summary_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(msg);
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(
        Views.cappedScroll(
            this,
            body,
            Math.min(
                dp(420),
                (int) (getResources().getDisplayMetrics().heightPixels * 0.5f))));
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_summary_copy_btn"),
        false,
        () -> {
          boolean copied = copyToClipboard(msg);
          Toast.makeText(
                  this,
                  Lang.t(copied ? "update_summary_copied_toast" : "copy_failed_toast"),
                  Toast.LENGTH_SHORT)
              .show();
        });
    // v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): shortcuts that clear the check records or
    // the download records right from the summary — each opens its own counted confirmation
    // dialog first (the summary dialog closes so the confirmation is the only dialog on screen).
    if (!checks.isEmpty()) {
      dialogButton(
          buttons,
          Lang.t("update_summary_clear_checks"),
          false,
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            showClearUpdateHistoryDialog();
          });
    }
    if (!downloads.isEmpty()) {
      dialogButton(
          buttons,
          Lang.t("update_summary_clear_downloads"),
          false,
          () -> {
            if (holder[0] != null) holder[0].dismiss();
            showClearDownloadHistoryDialog();
          });
    }
    // v0.3.14 (PayCal v0.6.7 · SmoothOS v0.6.2 parity): shortcut buttons jump from the failure
    // classes to the card filter — at most two, keeping the whole button column at six or fewer
    // so a short landscape window never pushes the last button off screen.
    // v0.3.15 (SmoothOS v0.6.3 parity): check AND download failure-class shortcuts share that
    // budget — one free slot goes to the side with the newer failure, two alternate check →
    // download (UpdateHistory.summaryFilterShortcuts).
    final int baseButtons = 3 + (checks.isEmpty() ? 0 : 1) + (downloads.isEmpty() ? 0 : 1);
    final int maxShortcuts = Math.min(2, Math.max(0, 6 - baseButtons));
    for (UpdateHistory.SummaryShortcut sc :
        UpdateHistory.summaryFilterShortcuts(
            checks, downloads, checkFilterNow, dlFilterNow, maxShortcuts)) {
      final String shortcutKey = sc.filter;
      if (sc.downloads) {
        String shortcutLabel = DownloadHistory.filterShortcutLabel(shortcutKey, downloads);
        Button shortcutBtn =
            dialogButton(
                buttons,
                shortcutLabel,
                false,
                () -> {
                  if (holder[0] != null) holder[0].dismiss();
                  applyDownloadFilterShortcut(shortcutKey);
                });
        // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): TalkBack says what the shortcut does.
        shortcutBtn.setContentDescription(
            Lang.f("update_summary_shortcut_a11y", shortcutLabel));
      } else {
        String shortcutLabel = UpdateHistory.filterShortcutLabel(shortcutKey, checks);
        Button shortcutBtn =
            dialogButton(
                buttons,
                shortcutLabel,
                false,
                () -> {
                  if (holder[0] != null) holder[0].dismiss();
                  applyCheckFilterShortcut(shortcutKey);
                });
        shortcutBtn.setContentDescription(
            Lang.f("update_summary_shortcut_a11y", shortcutLabel));
      }
    }
    dialogButton(
        buttons, Lang.t("update_dl_share_btn"), false, () -> shareSummaryText(subject, msg));
    dialogButton(
        buttons,
        Lang.t("update_detail_close"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.11: [공유] of the records summary — ACTION_SEND text/plain (no new permission). When no
   * share target is found or the share fails, the same body is copied to the clipboard with an
   * honest toast (share_no_app_copied / copy_failed_toast).
   */
  private void shareSummaryText(String subject, String body) {
    if (body == null || body.isEmpty()) return;
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, subject);
      send.putExtra(Intent.EXTRA_TEXT, body);
      if (send.resolveActivity(getPackageManager()) == null) {
        copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("update_summary_share_chooser")));
    } catch (RuntimeException e) {
      copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
    }
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): a download failure-class chip tap — selects that class, or
   * clears back to 전체 when the already selected class chip is tapped again.
   */
  private void toggleDownloadCategoryFilter(String filter) {
    setDownloadFilter(DownloadHistory.toggleClassFilter(downloadFilter, filter));
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): a [기록 요약] shortcut [다운로드 · HTTP 5xx 1] turns that
   * download failure-class filter on, expands the record area and the download history fold if
   * needed, and redraws the card so the filtered download rows show at once.
   */
  private void applyDownloadFilterShortcut(String filter) {
    String f = DownloadHistory.normalizeFilter(filter);
    // v0.3.16 audit: only a failure-class filter may be applied from a shortcut.
    if (!DownloadHistory.isClassFilter(f)) return;
    downloadFilter = f;
    persistDownloadFilter(f);
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_UPDATE_RECORDS_OPEN, true)
        .putBoolean(KEY_DOWNLOAD_HISTORY_OPEN, true)
        .apply();
    pendingChipFocusTag = "dl-chip:" + f;
    render();
  }

  /**
   * v0.3.15 (SmoothOS v0.6.3 parity): a [기록 요약] shortcut [확인 · HTTP 5xx 1] turns that check
   * failure-class filter on, expands the record area and the check history fold, and redraws.
   */
  private void applyCheckFilterShortcut(String filter) {
    String f = UpdateHistory.normalizeFilter(filter);
    // v0.3.16 audit: only a failure-class filter may be applied from a shortcut.
    if (!UpdateHistory.isCategoryFilter(f)) return;
    historyFilter = f;
    persistCheckFilter(f);
    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_UPDATE_RECORDS_OPEN, true)
        .putBoolean(KEY_UPDATE_HISTORY_OPEN, true)
        .apply();
    pendingChipFocusTag = "check-chip:" + f;
    render();
  }

  /** v0.3.11: selects a download-history filter chip and remembers it in the "ui" prefs. */
  private void setDownloadFilter(String filter) {
    String f = DownloadHistory.normalizeFilter(filter);
    if (f.equals(DownloadHistory.normalizeFilter(downloadFilter))) return;
    downloadFilter = f;
    persistDownloadFilter(f);
    // v0.3.16 (SmoothOS v0.6.4 · PadCTS v1.3.25 parity): the rebuilt chip takes TalkBack focus.
    pendingChipFocusTag = "dl-chip:" + f;
    render();
  }

  /** v0.3.11: stores the selected download filter (a valid key of at most 16 chars) in "ui" prefs. */
  private void persistDownloadFilter(String filter) {
    String f = DownloadHistory.normalizeFilter(filter);
    try {
      getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE)
          .edit()
          .putString(DownloadHistory.PREF_FILTER, f)
          .apply();
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.3.11: start-up hygiene for the remembered download filter — a value that is not a String,
   * is not one of the seven keys, or is longer than {@link DownloadHistory#MAX_FILTER_CHARS} is
   * removed; a valid key is restored into {@link #downloadFilter} so the first render after a
   * restart already shows the remembered selection.
   */
  private void cleanDownloadFilterPref(SharedPreferences prefs) {
    downloadFilter = DownloadHistory.FILTER_ALL;
    if (prefs == null) return;
    try {
      if (!prefs.contains(DownloadHistory.PREF_FILTER)) return;
      java.util.Map<String, ?> all = prefs.getAll();
      Object raw = all == null ? null : all.get(DownloadHistory.PREF_FILTER);
      String valid = DownloadHistory.migrateStoredFilter(raw);
      if (valid.isEmpty()) {
        prefs.edit().remove(DownloadHistory.PREF_FILTER).apply();
        return;
      }
      // v0.3.14: a padded valid key (" http5xx ") is migrated to the exact key once.
      if (!valid.equals(raw)) {
        prefs.edit().putString(DownloadHistory.PREF_FILTER, valid).apply();
      }
      downloadFilter = valid;
    } catch (RuntimeException ignored) {
    }
  }

  /**
   * v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): copies the masked failure-detail body of
   * a failed download (from the dialog's [복사] or a long press on the failed row). Empty text
   * says there is nothing to copy instead of reporting a fake success; a missing or refusing
   * clipboard says the copy failed.
   */
  private void copyDownloadDetail(String text) {
    if (text == null || text.trim().isEmpty()) {
      Toast.makeText(this, Lang.t("update_dl_copy_empty"), Toast.LENGTH_SHORT).show();
      return;
    }
    boolean copied = copyToClipboard(text);
    Toast.makeText(
            this,
            Lang.t(copied ? "update_dl_detail_copied_toast" : "copy_failed_toast"),
            Toast.LENGTH_SHORT)
        .show();
  }

  /**
   * v0.3.8 (PadCTS v1.3.15 · PadFont v1.3.13 parity): [다시 다운로드] from a failed download
   * detail dialog — always re-checks the latest release (the cached state has no asset URLs) and
   * downloads it again when it is still newer than the installed app — the same path as
   * [업데이트 설치].
   */
  private void startRedownload() {
    if (isDestroyed() || isFinishing() || updateChecking || updateDownloading) return;
    checkThenInstall();
  }

  /**
   * v0.3.7: [기록 비우기] for the download history — clears only the stored download records
   * after a counted confirmation; the pending APK and the check history stay untouched.
   */
  private void showClearDownloadHistoryDialog() {
    if (isDestroyed() || isFinishing()) return;
    final int count =
        DownloadHistory.parse(
                SafePrefs.text(
                    getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""))
            .size();
    if (count <= 0) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, Lang.t("update_dl_history_clear_title")), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(Lang.f("update_dl_history_clear_body", count));
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_history_clear_positive"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          clearDownloadHistory();
        });
    dialogButton(
        buttons,
        Lang.t("btn_cancel"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /** v0.3.7: removes only the stored download history (pending APK / check history untouched). */
  private void clearDownloadHistory() {
    final int cleared;
    synchronized (DOWNLOAD_HISTORY_LOCK) {
      SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
      // v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): keep the removed history in memory
      // once so the [되돌리기] confirmation can restore it.
      String before = SafePrefs.text(sp, P_DOWNLOAD_HISTORY, "");
      lastClearedDownloadRaw = before;
      cleared = DownloadHistory.parse(before).size();
      lastClearedDownloadCount = cleared;
      sp.edit()
          .remove(P_DOWNLOAD_HISTORY)
          .remove(KEY_UPDATE_RECORDS_OPEN)
          // v0.3.14: the download fold state goes with the cleared rows too.
          .remove(KEY_DOWNLOAD_HISTORY_OPEN)
          // v0.3.11: [기록 비우기] also resets the remembered download filter to 전체.
          .putString(DownloadHistory.PREF_FILTER, DownloadHistory.FILTER_ALL)
          .apply();
    }
    // v0.3.10: the download filter chips disappear with the history — start at 전체 again.
    downloadFilter = DownloadHistory.FILTER_ALL;
    Toast.makeText(this, Lang.t("update_dl_history_cleared_toast"), Toast.LENGTH_SHORT).show();
    render();
    showUndoClearDownloadDialog(cleared);
  }

  /**
   * v0.3.13 (PayCal v0.6.6 · SmoothOS v0.6.1 parity): right after [기록 비우기] a confirmation
   * offers a one-time [되돌리기] that restores the removed download history when no new download
   * outcome has arrived in between.
   */
  private void showUndoClearDownloadDialog(final int count) {
    if (isDestroyed() || isFinishing() || count <= 0) return;
    String bodyText = DownloadHistory.clearUndoBody(count);
    if (bodyText.isEmpty()) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, DownloadHistory.clearUndoTitle()), R.color.op_text);
    TextView body = new TextView(this);
    body.setText(bodyText);
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        Lang.t("update_undo_btn"),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
          int restored = undoClearDownloadHistory();
          Toast.makeText(this, DownloadHistory.undoDoneToast(restored), Toast.LENGTH_SHORT).show();
          render();
        });
    dialogButton(
        buttons,
        Lang.t("update_detail_close"),
        false,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    // v0.3.14: a recreated screen re-shows this confirmation; any dismissal clears the kind.
    dialogDismissHook = () -> undoDialogKind = "";
    if (!presentDialog(dialog)) return;
    undoDialogKind = "download";
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.13: restores the download history kept by the last [기록 비우기] once — refuses (0) when
   * the stash is empty or a new download outcome already filled the history.
   */
  private int undoClearDownloadHistory() {
    synchronized (DOWNLOAD_HISTORY_LOCK) {
      String stash = lastClearedDownloadRaw;
      int count = lastClearedDownloadCount;
      lastClearedDownloadRaw = "";
      lastClearedDownloadCount = 0;
      if (stash == null || stash.isEmpty() || count <= 0) return 0;
      try {
        SharedPreferences sp = getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE);
        // v0.3.16 audit (SmoothOS v0.6.4 parity): the same rule as canUndo — only a real new
        // outcome blocks the restore; "[]", "[{}]" or damaged JSON hold no record.
        if (!DownloadHistory.canUndo(stash, count, SafePrefs.text(sp, P_DOWNLOAD_HISTORY, ""))) return 0;
        sp.edit().putString(P_DOWNLOAD_HISTORY, stash).apply();
        return count;
      } catch (RuntimeException e) {
        return 0;
      }
    }
  }

  /**
   * v0.3.5 (PadCTS v1.3.11 parity): failure-detail dialog for one failed check-history row — the
   * time, elapsed ms, result, the token-masked full failure reason (up to 400 chars) and the
   * classified next step (offline · HTTP 403 · timeout) on one screen, with [복사] copying the
   * same body to the clipboard and [닫기] closing. Successful rows never open a dialog.
   */
  private void showUpdateHistoryDetail(final UpdateHistory.Record rec, final String timeText) {
    if (isDestroyed() || isFinishing() || rec == null || rec.ok) return;
    LinearLayout box = dialogBox();
    dialogText(Views.overline(box, Lang.t("update_overline")), R.color.op_primary);
    dialogText(Views.title(box, UpdateHistory.detailTitle(rec)), R.color.op_text);
    final String message = UpdateHistory.detailMessage(rec, timeText);
    TextView body = new TextView(this);
    body.setText(message);
    Views.textSize(body, UiMetrics.DIALOG_BODY_SP);
    dialogText(body, R.color.op_text_secondary);
    body.setLineSpacing(0, 1.18f);
    body.setPadding(0, dp(4), 0, dp(4));
    box.addView(body);
    final AlertDialog[] holder = new AlertDialog[1];
    LinearLayout buttons = dialogButtons();
    dialogButton(
        buttons,
        UpdateHistory.detailCopyLabel(),
        false,
        () -> copyWithToast(message, "update_detail_copied_toast", "copy_failed_toast"));
    dialogButton(
        buttons,
        UpdateHistory.detailCloseLabel(),
        true,
        () -> {
          if (holder[0] != null) holder[0].dismiss();
        });
    AlertDialog dialog = buildDialog(box, buttons);
    holder[0] = dialog;
    if (!presentDialog(dialog)) return;
    applyDialogWindow(dialog);
  }

  /**
   * v0.3.1: [진단 복사] · [진단 공유] 공통 본문 — 앱 버전, 마지막 확인 결과(성공/실패 · 정제한 사유),
   * 최신 태그, 십진 APK 크기, 대기 APK 요약, 서명 지문, 확인 기록 5줄(최대). 모든 줄은
   * {@link UpdateHistory#diagnostics}를 거쳐 ANSI/제어/FORMAT 문자가 빠지고 4,000자로 제한된다.
   */
  private String buildUpdateDiagnostics() {
    List<String> lines = new ArrayList<>();
    lines.add(Lang.f("update_diag_current", versionLabel()));
    if (lastUpdateCheckMs <= 0L) {
      lines.add(Lang.t("update_never_checked"));
    } else {
      StringBuilder last = new StringBuilder(formatCheckTime(lastUpdateCheckMs));
      last.append(" \u00b7 ").append(Lang.t(lastUpdateOk ? "update_hist_ok" : "update_hist_fail"));
      if (!lastUpdateOk && !lastUpdateError.isEmpty()) {
        String why = UpdateHistory.reasonLabel(lastUpdateError);
        if (!why.isEmpty()) last.append(" \u2014 ").append(why);
      }
      lines.add(Lang.f("update_last_checked", last));
    }
    if (!lastUpdateTag.isEmpty()) {
      lines.add(Lang.f("update_diag_latest", lastUpdateTag));
    }
    if (updateApkSize > 0L) {
      lines.add(Lang.f("update_apk_size", AppUpdater.formatBytes(updateApkSize)));
    }
    if (pendingInstall != null) {
      String pendingSha = pendingApkSha(pendingInstall);
      String pendingMeta =
          pendingInstall.getName()
              + " \u00b7 "
              + AppUpdater.formatBytes(AppUpdater.regularFileSize(pendingInstall))
              + (pendingSha.isEmpty() ? "" : " \u00b7 " + AppUpdater.shortSha(pendingSha));
      lines.add(Lang.f("update_diag_pending", pendingMeta));
      // v0.3.15: the waiting APK's manifest info goes into the report too.
      AppUpdater.PendingMeta pmeta = readPendingMeta(pendingInstall);
      if (pmeta != null) {
        String metaInfo = DownloadHistory.pendingMetaInfoLine(pmeta.versionCode, pmeta.minSdk);
        if (!metaInfo.isEmpty()) lines.add(metaInfo);
      }
      // v0.3.17 (v0.3.16 next candidate 3): one line naming why the waiting APK cannot be
      // installed — the same pendingBlockReasonText sentence the card, popup and dialog show.
      String pendingBlock = installCompatibility(pendingInstall);
      if (InstallCheck.isBlocked(pendingBlock)) {
        lines.add(Lang.f("update_diag_pending_block", pendingBlockReasonText(pendingBlock)));
      }
    }
    // v0.3.17: storage leftover summary — what cache/updates still holds in decimal KB/MB.
    File diagUpdatesDir = new File(getCacheDir(), "updates");
    String diagKeep =
        pendingInstall == null || !UpdateFileProvider.safeApkName(pendingInstall.getName())
            ? ""
            : pendingInstall.getName();
    List<UpdateStorage.Leftover> diagLeftovers =
        UpdateStorage.scan(diagUpdatesDir, diagKeep, System.currentTimeMillis());
    String diagStorage =
        UpdateStorage.spaceLine(
            pendingInstall != null,
            pendingInstall == null ? 0L : AppUpdater.regularFileSize(pendingInstall),
            diagLeftovers.size(),
            UpdateStorage.totalBytes(diagLeftovers));
    if (!diagStorage.isEmpty()) lines.add(Lang.f("update_diag_storage", diagStorage));
    String signerFp = installedSignerShort();
    if (!signerFp.isEmpty()) {
      lines.add(Lang.f("update_signer_fingerprint", signerFp));
    }
    // v0.3.7: the recent structured download records (at most 3 lines) under their own heading —
    // 다운로드 기록 (최근 N건): • 성공 · 12-29 21:40 · PadGuard-0.3.7.apk …
    List<DownloadHistory.Record> dlRecords =
        DownloadHistory.parse(
            SafePrefs.text(
                getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""));
    // v1.0.0 final audit (v0.3.17 next candidate 3): the download block, its statistics line and
    // the check rows are handed to UpdateHistory.diagnosticsWithRecords separately, so when the
    // whole report passes 4,000 chars the OLDEST rows of the longer history are dropped first
    // instead of the blind end cut that used to lose the newest check rows written last.
    List<String> dlBullets = DownloadHistory.reportBullets(dlRecords);
    String dlStatsLine = "";
    if (!dlBullets.isEmpty()) {
      // v0.3.9 (PadCTS v1.3.16 · PadFont v1.3.14 parity): the one-line download statistics go
      // into the report right after the download-record block — 최근 3건 중 성공 1건 (33%) · 평균 189 ms.
      String dlStats = DownloadHistory.statsLine(dlRecords);
      if (!dlStats.isEmpty()) dlStatsLine = Lang.f("update_diag_dl_stats", dlStats);
    }
    List<UpdateHistory.Record> records = UpdateHistory.parse(updateCheckHistoryRaw);
    // v0.3.4: one "확인 요약:" line (count badges + recent success rate) before the per-record
    // lines; each record line carries its elapsed ms (UpdateHistory.line).
    List<String> checkSummary = new ArrayList<>();
    String historySummary = UpdateHistory.historySummary(records);
    if (!historySummary.isEmpty()) {
      checkSummary.add(Lang.f("update_diag_summary", historySummary));
    }
    List<String> checkBullets = new ArrayList<>();
    if (records.isEmpty()) {
      checkSummary.add(Lang.t("update_diag_none"));
    } else {
      for (UpdateHistory.Record rec : records) {
        checkBullets.add("\u2022 " + UpdateHistory.line(rec, formatShortDate(rec.atMs)));
      }
    }
    return UpdateHistory.diagnosticsWithRecords(
        Lang.t("update_diag_title"), lines, dlBullets, dlStatsLine, checkSummary, checkBullets);
  }

  /** v0.3.1: [진단 복사] — copies the update diagnostics; the toast follows the real copy result. */
  private void copyUpdateDiagnostics() {
    String report = buildUpdateDiagnostics();
    boolean copied = copyToClipboard(report);
    Toast.makeText(
            this,
            Lang.t(copied ? "update_diag_copied_toast" : "copy_failed_toast"),
            Toast.LENGTH_LONG)
        .show();
  }

  /**
   * v0.3.1: [진단 공유] — sends the same diagnostics through the system share sheet
   * (ACTION_SEND text/plain, no new permission and no <queries> change).
   * v0.3.5 (PadCTS v1.3.12 · NextStop v0.1.31 cross-patch): the share carries a subject
   * (EXTRA_SUBJECT: "PadGuard v0.3.5 진단") and a body header (version · 필터 선택: … · summary)
   * above the same report; the [진단 복사] clipboard copy stays the plain report. No share target
   * or a runtime failure falls back to the clipboard with "공유 앱이 없어 복사했습니다".
   */
  private void shareUpdateDiagnostics() {
    String report = buildUpdateDiagnostics();
    if (report == null || report.isEmpty()) return;
    String cur = AppUpdater.normalizeVersion(versionLabel());
    String version = cur.isEmpty() ? "?" : cur;
    List<UpdateHistory.Record> hist = UpdateHistory.parse(updateCheckHistoryRaw);
    List<DownloadHistory.Record> dlHist =
        DownloadHistory.parse(
            SafePrefs.text(
                getSharedPreferences(Lang.PREFS, Context.MODE_PRIVATE), P_DOWNLOAD_HISTORY, ""));
    // v0.3.12 (PadCTS v1.3.20 · PayCal v0.6.5 parity): the second header line summarises the
    // download failure-class counts and the success-rate trend (diagShareBody 5-arg).
    // v0.3.14 audit (PadCTS v1.3.23 · PayCal v0.6.7 parity): pass the filter the card actually
    // shows (effectiveFilter) so a vanished class selection never leaks "필터 선택: HTTP 5xx 0".
    String body =
        UpdateHistory.diagShareBody(
            version,
            report,
            UpdateHistory.effectiveFilter(historyFilter, hist),
            hist,
            dlHist);
    if (body.isEmpty()) return;
    String subject = UpdateHistory.diagShareSubject(version);
    try {
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("text/plain");
      send.putExtra(Intent.EXTRA_SUBJECT, subject);
      send.putExtra(Intent.EXTRA_TEXT, body);
      if (send.resolveActivity(getPackageManager()) == null) {
        copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
        return;
      }
      startActivity(Intent.createChooser(send, Lang.t("update_diag_title")));
    } catch (RuntimeException e) {
      copyWithToast(body, "share_no_app_copied", "copy_failed_toast");
    }
  }

  private String updateStatusText() {
    if (updateChecking) return Lang.t("update_checking");
    if (updateDownloading) {
      // v0.3.6: canceling wins over everything while the worker stops; then the verifying
      // sentence; then the live snapshot line (내려받는 중 45% · 324 KB / 0.72 MB).
      if (updateDownloadCanceling) return Lang.t("update_download_canceling");
      if (!updateMessage.isEmpty()) return updateMessage;
      return updateProgressLine();
    }
    StringBuilder sb = new StringBuilder();
    if (!lastUpdateOk && lastUpdateCheckMs > 0) {
      // v0.3.2 audit (PadCTS v1.3.8 cross-patch): a failed last check must never show a stale
      // "최신 버전입니다" / older message left from an earlier success — the cleaned failure
      // reason is shown instead (a pending download message has lastUpdateOk still true).
      String why = lastUpdateError.isEmpty() ? Lang.t("update_error_unknown") : lastUpdateError;
      sb.append(Lang.f("update_failed", why));
    } else if (!updateMessage.isEmpty()) {
      sb.append(updateMessage);
    } else if (lastUpdateCheckMs > 0) {
      sb.append(Lang.f("update_up_to_date", AppUpdater.normalizeVersion(versionLabel())));
    } else {
      sb.append(Lang.t("update_never_checked"));
    }
    if (lastUpdateCheckMs > 0) {
      if (sb.length() > 0) sb.append('\n');
      sb.append(Lang.f("update_last_checked", formatCheckTime(lastUpdateCheckMs)));
      if (!lastUpdateTag.isEmpty()) sb.append(" · ").append(lastUpdateTag);
    }
    return sb.toString();
  }

  private static String formatCheckTime(long ms) {
    // v0.1.14: same 2100-01-01 bound BackupStamp applies to backup_last_ms. A hand-edited /
    // corrupted update_last_ms pref (Long.MAX_VALUE) used to render an absurd far-future date
    // such as year 292278994 in "마지막 확인: …". Anything outside 0..MAX_AT_MS is clamped.
    long t = Math.min(BackupStamp.MAX_AT_MS, Math.max(0L, ms));
    try {
      return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(t));
    } catch (RuntimeException e) {
      return String.valueOf(t);
    }
  }
}
