package com.eidu.integration.host;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import androidx.annotation.NonNull;
import com.eidu.integration.RunContentSessionRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the activities an installed app declares for {@link RunContentSessionRequest#ACTION}.
 *
 * <p>For apps that launch content sessions, such as the school app and the provider test tool.
 * Learning apps don't need it.
 */
public final class ContentSessionActivities {

    private ContentSessionActivities() {}

    /**
     * Lists a package's activities that handle {@link RunContentSessionRequest#ACTION}.
     *
     * <p>On Android 11 and later, the calling app needs package visibility for the package, for
     * example through {@code QUERY_ALL_PACKAGES} or a {@code <queries>} entry.
     *
     * @param packageManager The calling app's package manager.
     * @param packageName The package to look in.
     * @return The matching activities. A correctly integrated app has exactly one; the list is
     *     empty if the package isn't installed or declares none.
     */
    @NonNull
    @SuppressWarnings("deprecation") // The flags overload replacing it needs API 33.
    @SuppressLint("QueryPermissionsNeeded") // Package visibility is the caller's, see above.
    public static List<ActivityInfo> find(
            @NonNull PackageManager packageManager, @NonNull String packageName) {
        Intent intent = new Intent(RunContentSessionRequest.ACTION).setPackage(packageName);
        List<ResolveInfo> resolved = packageManager.queryIntentActivities(intent, 0);
        List<ActivityInfo> activities = new ArrayList<>(resolved.size());
        for (ResolveInfo info : resolved)
            if (info.activityInfo != null) activities.add(info.activityInfo);
        return activities;
    }
}
