package com.google.android.apps.youtube.tv.activity;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import com.google.android.youtube.tv.R;

public final class ShellActivity extends Activity {
    private static final Uri WATCH_NEXT_PLAYER_URI =
            Uri.parse("content://com.ytwatchnext.tv.player/selected");
    private static final String COLUMN_PACKAGE_NAME = "package_name";

    private static final String[] CANDIDATE_PACKAGES = {
            "com.teamsmart.videomanager.tv",
            "org.smarttube.stable",
            "com.liskovsoft.smarttubetv.beta",
            "com.google.android.youtube.tv",
            "org.smarttube.beacon",
            "app.tubio",
            "io.github.twoarchiver.ytark",
            "io.yash.meetube.tv",
            "app.birdytv.android.youtube.tv",
            "io.gh.reisxd.tizentube.cobalt"
    };

    private static final String YOUTUBE_SEARCH_URL = "https://www.youtube.com/results?search_query=";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        forward(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        forward(intent);
    }

    private void forward(Intent incoming) {
        ComponentName target = resolveTargetComponent();
        if (target == null) {
            Toast.makeText(this, R.string.error_not_installed, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        Intent outgoing = createForwardIntent(incoming, target);
        try {
            startActivity(outgoing);
        } catch (ActivityNotFoundException ignored) {
            Toast.makeText(this, R.string.error_cannot_open, Toast.LENGTH_LONG).show();
        } finally {
            finish();
        }
    }

    private String resolvePreferredPackageFromWatchNext() {
        try (Cursor cursor = getContentResolver().query(
                WATCH_NEXT_PLAYER_URI,
                new String[]{COLUMN_PACKAGE_NAME},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(COLUMN_PACKAGE_NAME);
                if (idx >= 0) {
                    String pkg = cursor.getString(idx);
                    if (pkg != null && !pkg.trim().isEmpty()) {
                        return pkg.trim();
                    }
                }
            }
        } catch (Exception ignored) {
            // Si YT WatchNext no está disponible o devuelve error, usamos CANDIDATE_PACKAGES
        }
        return null;
    }

    private ComponentName resolveTargetComponent() {
        String preferred = resolvePreferredPackageFromWatchNext();
        if (preferred != null && !preferred.equals(getPackageName())) {
            ComponentName comp = resolveLaunchComponentForPackage(preferred);
            if (comp != null) {
                return comp;
            }
        }

        for (String pkg : CANDIDATE_PACKAGES) {
            if (pkg.equals(getPackageName())) {
                continue;
            }
            ComponentName comp = resolveLaunchComponentForPackage(pkg);
            if (comp != null) {
                return comp;
            }
        }
        return null;
    }

    private ComponentName resolveLaunchComponentForPackage(String pkg) {
        Intent launcher = getPackageManager().getLeanbackLaunchIntentForPackage(pkg);
        if (launcher == null) {
            launcher = getPackageManager().getLaunchIntentForPackage(pkg);
        }
        return launcher != null ? launcher.getComponent() : null;
    }

    private Intent createForwardIntent(Intent incoming, ComponentName target) {
        String action = incoming != null ? incoming.getAction() : null;
        Uri data = resolveData(incoming);

        Intent outgoing = new Intent(action != null ? action : Intent.ACTION_VIEW);
        if (data != null) {
            outgoing.setData(data);
        }

        outgoing.setComponent(target);
        copyPayload(incoming, outgoing);
        return outgoing;
    }

    private Uri resolveData(Intent incoming) {
        if (incoming == null) {
            return null;
        }

        Uri data = incoming.getData();
        if (data != null) {
            Uri searchUrl = searchUrlFromCustomSchemeUri(data);
            return searchUrl != null ? searchUrl : data;
        }

        return buildSearchUrl(incoming.getStringExtra(SearchManager.QUERY));
    }

    private Uri searchUrlFromCustomSchemeUri(Uri data) {
        String scheme = data.getScheme();
        if ("http".equals(scheme) || "https".equals(scheme)) {
            return null;
        }
        if (!"youtube".equals(scheme) && !"vnd.youtube".equals(scheme)
                && !"vnd.youtube.launch".equals(scheme)) {
            return null;
        }
        return buildSearchUrl(data.getQueryParameter("query"));
    }

    private Uri buildSearchUrl(String query) {
        if (query == null) {
            return null;
        }
        query = query.replace('+', ' ').trim();
        if (query.isEmpty()) {
            return null;
        }
        return Uri.parse(YOUTUBE_SEARCH_URL + Uri.encode(query));
    }

    private void copyPayload(Intent source, Intent target) {
        if (source == null) {
            return;
        }

        if (source.getExtras() != null) {
            target.putExtras(source.getExtras());
        }
        if (source.getClipData() != null) {
            target.setClipData(source.getClipData());
        }
        if (source.getType() != null) {
            target.setDataAndType(target.getData(), source.getType());
        }

        target.addFlags(source.getFlags() & (
                Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP));
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
