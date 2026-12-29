package org.telegram.messenger;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A release that the workflow build-apk.yml published: its tag is v&lt;version name&gt;-&lt;version code&gt;, with one APK. */
public class GithubRelease {

    private static final Pattern TAG = Pattern.compile("v(\\d[\\w.]*)-(\\d{1,9})");

    public final String versionName;
    public final int versionCode;
    public final String apkUrl;

    private GithubRelease(String versionName, int versionCode, String apkUrl) {
        this.versionName = versionName;
        this.versionCode = versionCode;
        this.apkUrl = apkUrl;
    }

    /** @return null if the release has another tag, no APK, or its link leads out of the repository */
    public static GithubRelease parse(String json, String repository) throws JSONException {
        final JSONObject release = new JSONObject(json);
        final Matcher tag = TAG.matcher(release.getString("tag_name"));
        final String releasesUrl = "https://github.com/" + repository + "/releases/";
        if (!tag.matches()) {
            return null;
        }
        final JSONArray assets = release.getJSONArray("assets");
        for (int a = 0; a < assets.length(); a++) {
            final JSONObject asset = assets.getJSONObject(a);
            final String url = asset.getString("browser_download_url");
            if (url.startsWith(releasesUrl) && url.endsWith(".apk") && "uploaded".equals(asset.getString("state"))) {
                return new GithubRelease(tag.group(1), Integer.parseInt(tag.group(2)), url);
            }
        }
        return null;
    }
}
