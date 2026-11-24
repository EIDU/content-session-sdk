package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What the test tool knows about an installed app's manifest, as plain values, so {@link
 * ManifestChecks} can be tested without a device. {@code ManifestInspector} reads them from the
 * package manager.
 */
public final class ManifestFacts {

    /** {@code ActivityInfo.LAUNCH_MULTIPLE}, the standard launch mode. */
    public static final int LAUNCH_MULTIPLE = 0;

    /** One activity that handles {@code LAUNCH_CONTENT_SESSION}. */
    public static final class SessionActivity {
        @NonNull public final String className;
        public final boolean exported;

        /** {@code ActivityInfo.launchMode}. */
        public final int launchMode;

        /** {@code ActivityInfo.taskAffinity}: the package name by default, null or "" for none. */
        @Nullable public final String taskAffinity;

        public SessionActivity(
                @NonNull String className,
                boolean exported,
                int launchMode,
                @Nullable String taskAffinity) {
            this.className = className;
            this.exported = exported;
            this.launchMode = launchMode;
            this.taskAffinity = taskAffinity;
        }
    }

    @NonNull public final String packageName;

    /** The activities that handle {@code LAUNCH_CONTENT_SESSION}. Unmodifiable. */
    @NonNull public final List<SessionActivity> sessionActivities;

    /** Every permission the app requests. Unmodifiable. */
    @NonNull public final List<String> requestedPermissions;

    /** The requested permissions whose protection level is dangerous. Unmodifiable. */
    @NonNull public final List<String> dangerousPermissions;

    public ManifestFacts(
            @NonNull String packageName,
            @NonNull List<SessionActivity> sessionActivities,
            @NonNull List<String> requestedPermissions,
            @NonNull List<String> dangerousPermissions) {
        this.packageName = packageName;
        this.sessionActivities = Collections.unmodifiableList(new ArrayList<>(sessionActivities));
        this.requestedPermissions =
                Collections.unmodifiableList(new ArrayList<>(requestedPermissions));
        this.dangerousPermissions =
                Collections.unmodifiableList(new ArrayList<>(dangerousPermissions));
    }
}
