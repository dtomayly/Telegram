package org.telegram.messenger;

import android.content.Context;
import android.os.Build;
import android.widget.Toast;

import org.telegram.messenger.browser.Browser;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * Bug reports as issues of the app's GitHub repository. Nothing is sent from here: the browser opens with the form filled in, and
 * the person posts it. A crash is kept in a file, for the next start to offer a report about it.
 */
public class BugReporter {

    /** A crash of an earlier run. */
    public static class Crash {
        final String version;
        final String title;
        final String trace;

        private Crash(String version, String title, String trace) {
            this.version = version;
            this.title = title;
            this.trace = trace;
        }
    }

    /** Keeps the crashes of this process from now on, and leaves them to the handler that was there. */
    public static void install() {
        // BuildVars sets its own handler when it loads: with that done first, the crash is on disk before anything ends the process
        final boolean logs = BuildVars.LOGS_ENABLED;
        final Thread.UncaughtExceptionHandler next = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
            try {
                save(exception);
            } catch (Throwable ignore) {
                // the crash itself matters more
            }
            if (next != null) {
                next.uncaughtException(thread, exception);
            }
        });
    }

    private static File crashFile() {
        return new File(ApplicationLoader.applicationContext.getFilesDir(), "last_crash");
    }

    private static synchronized void save(Throwable exception) throws Exception {
        try (DataOutputStream out = new DataOutputStream(new FileOutputStream(crashFile()))) {
            out.writeUTF(appVersion()); // an update can come before the report
            out.writeUTF(GithubIssue.describe(exception));
            final byte[] trace = GithubIssue.trace(exception).getBytes("UTF-8");
            out.writeInt(trace.length);
            out.write(trace);
        }
    }

    public static boolean hasCrash() {
        return crashFile().exists();
    }

    /** @return the last crash, only once, or null */
    public static Crash takeCrash() {
        final File file = crashFile();
        if (!file.exists()) {
            return null;
        }
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            final String version = in.readUTF();
            final String title = in.readUTF();
            final byte[] trace = new byte[Math.min(in.readInt(), (int) file.length())];
            in.readFully(trace);
            return new Crash(version, title, new String(trace, "UTF-8"));
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        } finally {
            file.delete();
        }
    }

    /** @param crash null for a report about anything else */
    public static void report(Context context, Crash crash) {
        final String url = GithubIssue.url(
            AppUpdateChecker.REPOSITORY,
            crash == null ? "" : "Crash: " + crash.title,
            crash == null ? appVersion() : crash.version,
            Build.MANUFACTURER + " " + Build.MODEL,
            Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")",
            crash == null ? null : crash.trace
        );
        // not the app's own browser: people are logged in to GitHub in theirs
        if (!Browser.openInExternalBrowser(context, url, false)) {
            Toast.makeText(context, LocaleController.getString(R.string.ErrorOccurred), Toast.LENGTH_SHORT).show();
        }
    }

    private static String appVersion() {
        try {
            final Context context = ApplicationLoader.applicationContext;
            return BuildVars.BUILD_VERSION_STRING + " (" + context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionCode + ")";
        } catch (Exception e) {
            return BuildVars.BUILD_VERSION_STRING;
        }
    }
}
