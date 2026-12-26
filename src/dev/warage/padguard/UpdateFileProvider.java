// SPDX-License-Identifier: GPL-3.0-only
// PadGuard — minimal, dependency-free ContentProvider that exposes only the downloaded update APK
// under cache/updates/*.apk to the system package installer through a temporary read grant.
package dev.warage.padguard;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * Replaces a FileProvider library: the installer receives
 * {@code content://dev.warage.padguard.updates/<name>.apk} with
 * {@code FLAG_GRANT_READ_URI_PERMISSION} and this provider opens only regular {@code .apk} files
 * inside {@code cache/updates}. The provider is not exported and supports read-only access.
 *
 * <p>v1.1.5: {@link #query} now answers {@link OpenableColumns#DISPLAY_NAME} and {@link
 * OpenableColumns#SIZE} (and null for any other requested column, e.g. {@code _data}) like the
 * AndroidX FileProvider, instead of returning a null cursor. Installers that read the display name
 * or size of the APK through ContentResolver no longer get nothing back. PadCTS's UpdateProvider
 * has behaved this way since v1.0.0.
 */
public final class UpdateFileProvider extends ContentProvider {
  public static final String AUTHORITY = "dev.warage.padguard.updates";
  public static final String MIME_APK = "application/vnd.android.package-archive";
  private static final String DIR = "updates";

  /** Content URI for a downloaded APK file name inside cache/updates. */
  public static Uri uriFor(String apkName) {
    return Uri.parse("content://" + AUTHORITY + "/" + apkName);
  }

  /**
   * Resolves the requested Uri to a real .apk file directly inside {@code cache/updates/}, or
   * null. The canonical-path check guarantees nothing outside that single directory is served,
   * and v0.1.2 also refuses a symbolic link outright (a link inside the folder pointing at another
   * file would pass the canonical check yet hand the installer a file PadGuard never verified).
   * v0.1.3: a symbolic link at {@code cache/updates} itself is refused too — the canonical check
   * alone would compare two paths inside the linked target and pass.
   */
  static File resolveApk(Context c, Uri uri) {
    if (c == null || uri == null) return null;
    String path = uri.getPath();
    if (path == null) return null;
    while (path.startsWith("/")) path = path.substring(1);
    String name = uri.getLastPathSegment();
    // Exactly one path segment: the plain file name (no sub-paths, no empty segments).
    if (path.isEmpty() || path.indexOf('/') >= 0 || name == null || !path.equals(name)) return null;
    if (!safeApkName(name)) return null;
    File dir = new File(c.getCacheDir(), DIR);
    if (AppUpdater.isSymlink(dir)) return null;
    File file = new File(dir, name);
    try {
      String dirPath = dir.getCanonicalPath() + File.separator;
      String canonical = file.getCanonicalPath();
      if (!canonical.startsWith(dirPath)) return null;
    } catch (java.io.IOException e) {
      return null;
    }
    if (AppUpdater.isSymlink(file)) return null;
    return file.isFile() ? file : null;
  }

  @Override
  public boolean onCreate() {
    return true;
  }

  @Override
  public Cursor query(
      Uri uri,
      String[] projection,
      String selection,
      String[] selectionArgs,
      String sortOrder) {
    File file = resolveApk(getContext(), uri);
    if (file == null) return null;
    String[] cols = AppUpdater.sanitizeProjection(projection);
    MatrixCursor cursor = new MatrixCursor(cols, 1);
    Object[] row = new Object[cols.length];
    for (int i = 0; i < cols.length; i++) {
      String col = cols[i];
      if (OpenableColumns.DISPLAY_NAME.equals(col)) row[i] = file.getName();
      else if (OpenableColumns.SIZE.equals(col)) row[i] = file.length();
      else row[i] = null;
    }
    cursor.addRow(row);
    return cursor;
  }

  @Override
  public String getType(Uri uri) {
    return resolveApk(getContext(), uri) == null ? null : MIME_APK;
  }

  @Override
  public Uri insert(Uri uri, ContentValues values) {
    throw new UnsupportedOperationException("read-only provider");
  }

  @Override
  public int delete(Uri uri, String selection, String[] selectionArgs) {
    throw new UnsupportedOperationException("read-only provider");
  }

  @Override
  public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
    throw new UnsupportedOperationException("read-only provider");
  }

  @Override
  public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
    if (uri == null || mode == null || !"r".equals(mode.trim())) {
      throw new FileNotFoundException("read-only provider");
    }
    String name = uri.getLastPathSegment();
    if (!safeApkName(name)) throw new FileNotFoundException("invalid update file name");
    Context c = getContext();
    if (c == null) throw new FileNotFoundException("no context");
    File file = resolveApk(c, uri);
    if (file == null) throw new FileNotFoundException("outside updates folder or missing");
    // v0.1.8: the installer must get the regular file that resolveApk() just approved — not a
    // link or special file swapped in during the check-then-open window. ParcelFileDescriptor.open
    // follows a symbolic link planted after resolveApk()'s isSymlink/canonical checks. Open with
    // O_RDONLY | O_NOFOLLOW | O_CLOEXEC (the kernel refuses a symbolic link at open(2) time),
    // confirm the opened descriptor with fstat that S_ISREG (not a link, FIFO, device or
    // directory — opening a FIFO would block), and hand the framework a dup of that descriptor.
    FileDescriptor fd = null;
    try {
      fd =
          Os.open(
              file.getAbsolutePath(),
              OsConstants.O_RDONLY | OsConstants.O_NOFOLLOW | OsConstants.O_CLOEXEC,
              0);
      StructStat st = Os.fstat(fd);
      if (!OsConstants.S_ISREG(st.st_mode)) {
        throw new FileNotFoundException("not a regular file");
      }
      return ParcelFileDescriptor.dup(fd);
    } catch (ErrnoException | IOException e) {
      FileNotFoundException f = new FileNotFoundException("cannot open update file");
      f.initCause(e);
      throw f;
    } finally {
      if (fd != null) {
        try {
          Os.close(fd);
        } catch (ErrnoException ignored) {
        }
      }
    }
  }

  /** Only plain {@code *.apk} names: letters, digits, dot, underscore, hyphen, no path parts. */
  static boolean safeApkName(String name) {
    if (name == null || name.isEmpty() || name.length() > 96) return false;
    if (name.contains("/") || name.contains("\\") || name.contains("..")) return false;
    if (!name.endsWith(".apk")) return false;
    for (int i = 0; i < name.length(); i++) {
      char ch = name.charAt(i);
      boolean ok =
          (ch >= 'a' && ch <= 'z')
              || (ch >= 'A' && ch <= 'Z')
              || (ch >= '0' && ch <= '9')
              || ch == '.'
              || ch == '_'
              || ch == '-';
      if (!ok) return false;
    }
    return true;
  }
}
