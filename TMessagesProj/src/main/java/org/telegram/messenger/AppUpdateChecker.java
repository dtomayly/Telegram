package org.telegram.messenger;

import android.app.Activity;
import android.app.DownloadManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import androidx.core.app.NotificationCompat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Looks for a newer version among the releases of the app's GitHub repository, and offers it in a notification with two buttons:
 * Download, which gives the APK to Android's download manager (a tap on the finished download installs it), and Dismiss, which
 * silences that version. As a receiver it handles the two buttons.
 */
public class AppUpdateChecker extends BroadcastReceiver {

    private static final String REPOSITORY = "dtomayly/Telegram";
    private static final long CHECK_INTERVAL = 6 * 60 * 60 * 1000L;
    private static final long RETRY_INTERVAL = 10 * 60 * 1000L;

    private static final String CHANNEL_ID = "app_updates";
    private static final int NOTIFICATION_ID = 7421;

    private static final String ACTION_DOWNLOAD = "org.telegram.messenger.UPDATE_DOWNLOAD";
    private static final String ACTION_DISMISS = "org.telegram.messenger.UPDATE_DISMISS";

    private static long nextCheckTime;

    /** Checks at most once in {@link #CHECK_INTERVAL}; call it whenever the app is opened. */
    public static void check() {
        if (!BuildVars.CHECK_UPDATES) {
            return;
        }
        final long now = System.currentTimeMillis();
        final long sinceLastCheck = now - preferences().getLong("lastCheck", 0);
        if (now < nextCheckTime || sinceLastCheck >= 0 && sinceLastCheck < CHECK_INTERVAL) {
            return;
        }
        nextCheckTime = now + RETRY_INTERVAL; // if this one fails
        new Thread(() -> {
            try {
                final GithubRelease release = loadLatestRelease();
                preferences().edit().putLong("lastCheck", now).apply();
                final Context context = ApplicationLoader.applicationContext;
                final int installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode;
                if (release == null || release.versionCode <= installed) {
                    deleteDownloads(context); // what they had is installed
                } else if (release.versionCode != preferences().getInt("dismissedVersion", 0)) {
                    showNotification(context, release);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }, "AppUpdateChecker").start();
    }

    private static SharedPreferences preferences() {
        return ApplicationLoader.applicationContext.getSharedPreferences("app_updates", Activity.MODE_PRIVATE);
    }

    /** @return null if the repository has no release to offer */
    private static GithubRelease loadLatestRelease() throws Exception {
        final HttpURLConnection connection = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPOSITORY + "/releases/latest").openConnection();
        try {
            connection.setConnectTimeout(15_000);
            connection.setReadTimeout(15_000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Android"); // GitHub refuses requests without one
            final int code = connection.getResponseCode();
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return null;
            } else if (code != HttpURLConnection.HTTP_OK) {
                throw new Exception("update check: http " + code);
            }
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                final byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
            }
            return GithubRelease.parse(out.toString("UTF-8"), REPOSITORY);
        } finally {
            connection.disconnect();
        }
    }

    private static void showNotification(Context context, GithubRelease release) {
        final NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID, LocaleController.getString(R.string.NewVersionChannel), NotificationManager.IMPORTANCE_DEFAULT));
        }
        final PendingIntent openPage = PendingIntent.getActivity(context, NOTIFICATION_ID,
            new Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(NOTIFICATION_ID, new NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle(LocaleController.getString(R.string.NewVersionAvailable))
            .setContentText(LocaleController.formatString(R.string.NewVersionInfo, release.versionName, AndroidUtilities.formatFileSize(release.apkSize)))
            .setContentIntent(openPage)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(0, LocaleController.getString(R.string.NewVersionDownload), buttonIntent(context, ACTION_DOWNLOAD, release))
            .addAction(0, LocaleController.getString(R.string.Dismiss), buttonIntent(context, ACTION_DISMISS, release))
            .build());
    }

    private static PendingIntent buttonIntent(Context context, String action, GithubRelease release) {
        final Intent intent = new Intent(context, AppUpdateChecker.class)
            .setAction(action)
            .putExtra("versionName", release.versionName)
            .putExtra("versionCode", release.versionCode)
            .putExtra("apkUrl", release.apkUrl);
        return PendingIntent.getBroadcast(context, NOTIFICATION_ID, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent == null ? null : intent.getAction();
        if (ACTION_DISMISS.equals(action)) {
            preferences().edit().putInt("dismissedVersion", intent.getIntExtra("versionCode", 0)).apply();
        } else if (ACTION_DOWNLOAD.equals(action)) {
            try {
                download(context, intent.getStringExtra("versionName"), intent.getStringExtra("apkUrl"));
            } catch (Exception e) {
                FileLog.e(e);
                return; // the notification stays: a tap on it opens the release in the browser
            }
        } else {
            return;
        }
        ((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(NOTIFICATION_ID);
    }

    private static void download(Context context, String versionName, String apkUrl) {
        deleteDownloads(context);
        final File file = new File(downloadsDir(context), Uri.parse(apkUrl).getLastPathSegment());
        final DownloadManager.Request request = new DownloadManager.Request(Uri.parse(apkUrl))
            .setTitle(LocaleController.getString(R.string.AppName) + " " + versionName)
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationUri(Uri.fromFile(file))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        ((DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(request);
    }

    private static File downloadsDir(Context context) {
        final File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "app_updates");
        dir.mkdirs();
        return dir;
    }

    private static void deleteDownloads(Context context) {
        final File[] files = downloadsDir(context).listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
    }
}
