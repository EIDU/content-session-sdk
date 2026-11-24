package com.eidu.contentsession.testtool;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.ResolveInfo;
import android.os.Build;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Evaluation;
import com.eidu.contentsession.testtool.check.ManifestChecks;
import com.eidu.contentsession.testtool.check.ManifestFacts;
import com.eidu.integration.RunContentSessionRequest;
import com.eidu.integration.host.ContentSessionActivities;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Finds the installed apps that declare the session launch, and reads their manifest facts. */
public final class SessionApps {

    /** An installed app that declares the session launch. */
    public static final class App {
        @NonNull public final String packageName;
        @NonNull public final String label;
        @NonNull public final ManifestFacts facts;
        @NonNull public final Evaluation manifest;

        App(
                @NonNull String packageName,
                @NonNull String label,
                @NonNull ManifestFacts facts,
                @NonNull Evaluation manifest) {
            this.packageName = packageName;
            this.label = label;
            this.facts = facts;
            this.manifest = manifest;
        }

        /** The activity to launch: the first session activity, or null if there is none. */
        @Nullable
        public String activityName() {
            return facts.sessionActivities.isEmpty()
                    ? null
                    : facts.sessionActivities.get(0).className;
        }
    }

    private SessionApps() {}

    /** Every installed app with an activity for the session launch, sorted by name. */
    @NonNull
    @SuppressWarnings("deprecation") // The flags overload replacing it needs API 33.
    public static List<App> find(@NonNull Context context) {
        PackageManager packageManager = context.getPackageManager();
        Set<String> packages = new LinkedHashSet<>();
        for (ResolveInfo info :
                packageManager.queryIntentActivities(
                        new Intent(RunContentSessionRequest.ACTION), 0))
            if (info.activityInfo != null) packages.add(info.activityInfo.packageName);
        packages.remove(context.getPackageName()); // The test tool's own test activity.
        List<App> apps = new ArrayList<>();
        for (String packageName : packages) {
            App app = inspect(context, packageName);
            if (app != null) apps.add(app);
        }
        Collections.sort(apps, (a, b) -> a.label.compareToIgnoreCase(b.label));
        return apps;
    }

    /** Reads one app's manifest facts and checks them, or returns null if it isn't installed. */
    @Nullable
    public static App inspect(@NonNull Context context, @NonNull String packageName) {
        ManifestFacts facts = facts(context.getPackageManager(), packageName);
        if (facts == null) return null;
        return new App(
                packageName, label(context, packageName), facts, ManifestChecks.check(facts));
    }

    /** The manifest facts of an installed app, or null if it isn't installed. */
    @Nullable
    @SuppressWarnings("deprecation") // The flags overload replacing it needs API 33.
    public static ManifestFacts facts(
            @NonNull PackageManager packageManager, @NonNull String packageName) {
        PackageInfo info;
        try {
            info = packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS);
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
        List<ManifestFacts.SessionActivity> activities = new ArrayList<>();
        for (ActivityInfo activity : ContentSessionActivities.find(packageManager, packageName))
            activities.add(
                    new ManifestFacts.SessionActivity(
                            activity.name,
                            activity.exported,
                            activity.launchMode,
                            activity.taskAffinity));
        List<String> requested = new ArrayList<>();
        List<String> dangerous = new ArrayList<>();
        if (info.requestedPermissions != null)
            for (String permission : info.requestedPermissions) {
                requested.add(permission);
                if (isDangerous(packageManager, permission)) dangerous.add(permission);
            }
        return new ManifestFacts(packageName, activities, requested, dangerous);
    }

    @NonNull
    private static String label(@NonNull Context context, @NonNull String packageName) {
        try {
            ApplicationInfo info = context.getPackageManager().getApplicationInfo(packageName, 0);
            return String.valueOf(context.getPackageManager().getApplicationLabel(info));
        } catch (PackageManager.NameNotFoundException e) {
            return packageName;
        }
    }

    @SuppressWarnings("deprecation") // getProtection() replacing it needs API 28.
    private static boolean isDangerous(
            @NonNull PackageManager packageManager, @NonNull String permission) {
        try {
            PermissionInfo info = packageManager.getPermissionInfo(permission, 0);
            int base =
                    Build.VERSION.SDK_INT >= 28
                            ? info.getProtection()
                            : info.protectionLevel & PermissionInfo.PROTECTION_MASK_BASE;
            return base == PermissionInfo.PROTECTION_DANGEROUS;
        } catch (PackageManager.NameNotFoundException e) {
            return false; // A permission no installed app defines.
        }
    }
}
