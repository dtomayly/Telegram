package org.telegram.messenger;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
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
 * Looks for a newer version among the releases of the app's GitHub repository, and offers it in a notification:
 * a tap on it downloads the APK in the browser. If it is ignored or swiped away, the next check offers the version again.
 */
public class AppUpdateChecker {

    static final String REPOSITORY = "dtomayly/Telegram";
    private static final long CHECK_INTERVAL = 6 * 60 * 60 * 1000L;
    private static final long RETRY_INTERVAL = 10 * 60 * 1000L;

    private static final String CHANNEL_ID = "app_updates";
    private static final int NOTIFICATION_ID = 7421;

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
                    deleteDownloads(context);
                } else {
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
        final PendingIntent download = PendingIntent.getActivity(context, NOTIFICATION_ID,
            new Intent(Intent.ACTION_VIEW, Uri.parse(release.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        manager.notify(NOTIFICATION_ID, new NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.msg_download)
            .setContentTitle(LocaleController.getString(R.string.NewVersionAvailable))
            .setContentText(LocaleController.formatString(R.string.NewVersionTapToDownload, release.versionName))
            .setContentIntent(download)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build());
    }

    /** Earlier versions of the app kept the APKs they downloaded here. */
    private static void deleteDownloads(Context context) {
        final File[] files = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "app_updates").listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
    }
}
