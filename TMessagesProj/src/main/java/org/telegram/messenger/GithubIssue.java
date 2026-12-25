package org.telegram.messenger;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * The text of a public bug report and the link to GitHub's form filled in with it. Has nothing from the account or the chats:
 * a crash is only the types of its exceptions and the places in the code.
 */
public class GithubIssue {

    /** GitHub refuses links longer than about 8 KB. */
    static final int MAX_URL_LENGTH = 7000;
    private static final int MAX_FRAMES = 60;
    private static final int MAX_CAUSES = 5;

    /** The system words the messages of these, with nothing but types and numbers. Others can quote a chat, a name or a file. */
    private static final Set<String> SAFE_MESSAGES = new HashSet<>(Arrays.asList(
        "java.lang.NullPointerException",
        "java.lang.ClassCastException",
        "java.lang.ArithmeticException",
        "java.lang.IndexOutOfBoundsException",
        "java.lang.ArrayIndexOutOfBoundsException",
        "java.lang.StackOverflowError",
        "java.lang.OutOfMemoryError",
        "java.lang.NoSuchMethodError",
        "java.lang.NoSuchFieldError",
        "java.lang.NoClassDefFoundError",
        "java.lang.AbstractMethodError",
        "java.util.ConcurrentModificationException"
    ));

    /** The first line of a crash: what is thrown and the first place in the app's own code. */
    public static String describe(Throwable e) {
        Throwable root = e;
        for (int a = 0; a < MAX_CAUSES && root.getCause() != null && root.getCause() != root; a++) {
            root = root.getCause();
        }
        for (StackTraceElement frame : root.getStackTrace()) {
            if (frame.getClassName().startsWith("org.telegram.")) {
                final String className = frame.getClassName();
                return root.getClass().getSimpleName() + " in " + className.substring(className.lastIndexOf('.') + 1) + "." + frame.getMethodName();
            }
        }
        return root.getClass().getSimpleName();
    }

    public static String trace(Throwable e) {
        final StringBuilder out = new StringBuilder();
        for (int a = 0; a <= MAX_CAUSES && e != null; a++) {
            out.append(a == 0 ? "" : "Caused by: ").append(e.getClass().getName());
            if (e.getMessage() != null) {
                out.append(": ").append(SAFE_MESSAGES.contains(e.getClass().getName()) ? e.getMessage().replace('\n', ' ') : "(message hidden, it can have private data)");
            }
            out.append('\n');
            final StackTraceElement[] frames = e.getStackTrace();
            for (int b = 0; b < Math.min(frames.length, MAX_FRAMES); b++) {
                out.append("  at ").append(frames[b]).append('\n');
            }
            if (frames.length > MAX_FRAMES) {
                out.append("  ...\n");
            }
            e = e.getCause() == e ? null : e.getCause();
        }
        return out.toString();
    }

    /** @param crash what {@link #trace} gave, or null for a report without a crash; its end is cut if the link gets too long */
    public static String url(String repository, String title, String version, String phone, String android, String crash) {
        final String start = "https://github.com/" + repository + "/issues/new?title=" + encode(title) + "&body=";
        final String about = "<!-- This page is public. Please do not add private messages, phone numbers or log files. -->\n\n" +
            "**What happened?**\n\n\n\n" +
            "**How to repeat it?**\n\n\n\n" +
            "**App:** " + version + "\n" +
            "**Phone:** " + phone + "\n" +
            "**Android:** " + android + "\n";
        if (crash == null) {
            return start + encode(about);
        }
        final String before = start + encode(about + "\n**Crash:**\n```\n");
        final String after = encode("```\n");
        final StringBuilder lines = new StringBuilder();
        for (String line : crash.split("\n")) {
            final String encoded = encode(line.replace("```", "'''") + "\n");
            if (before.length() + lines.length() + encoded.length() + after.length() > MAX_URL_LENGTH) {
                break;
            }
            lines.append(encoded);
        }
        return before + lines + after;
    }

    private static String encode(String text) {
        try {
            return URLEncoder.encode(text, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new RuntimeException(e);
        }
    }
}
