package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.List;

/** Checks an app's manifest entry for the session launch, as the README asks for it. */
public final class ManifestChecks {

    public static final String INTERNET = "android.permission.INTERNET";
    public static final String POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS";

    private ManifestChecks() {}

    @NonNull
    public static Evaluation check(@NonNull ManifestFacts facts) {
        Evaluation.Builder evaluation = new Evaluation.Builder();
        List<ManifestFacts.SessionActivity> activities = facts.sessionActivities;

        evaluation.ran(Check.SESSION_ACTIVITY_COUNT);
        if (activities.isEmpty()) {
            evaluation.add(
                    Finding.of(
                            Check.SESSION_ACTIVITY_COUNT,
                            "No activity handles com.eidu.integration.LAUNCH_CONTENT_SESSION, so"
                                    + " the school app can't launch this app."));
        } else if (activities.size() > 1) {
            List<String> names = new ArrayList<>();
            for (ManifestFacts.SessionActivity activity : activities)
                names.add(shortName(facts.packageName, activity.className));
            evaluation.add(
                    Finding.of(
                            Check.SESSION_ACTIVITY_COUNT,
                            activities.size()
                                    + " activities handle LAUNCH_CONTENT_SESSION ("
                                    + join(names)
                                    + "). The school app needs exactly one, so it won't launch"
                                    + " this app."));
        }

        if (!activities.isEmpty()) {
            evaluation.ran(Check.SESSION_ACTIVITY_EXPORTED).ran(Check.STANDARD_LAUNCH_MODE);
            for (ManifestFacts.SessionActivity activity : activities) {
                String name = shortName(facts.packageName, activity.className);
                if (!activity.exported)
                    evaluation.add(
                            Finding.of(
                                    Check.SESSION_ACTIVITY_EXPORTED,
                                    name
                                            + " isn't exported, so other apps can't start it. Add"
                                            + " android:exported=\"true\"."));
                if (activity.launchMode != ManifestFacts.LAUNCH_MULTIPLE)
                    evaluation.add(
                            Finding.of(
                                    Check.STANDARD_LAUNCH_MODE,
                                    name
                                            + " has launchMode "
                                            + launchModeName(activity.launchMode)
                                            + ". Remove it, so the result reaches the school app"
                                            + " and the learner returns to it."));
                if (!facts.packageName.equals(activity.taskAffinity))
                    evaluation.add(
                            Finding.of(
                                    Check.STANDARD_LAUNCH_MODE,
                                    name
                                            + " has its own taskAffinity ("
                                            + (activity.taskAffinity == null
                                                            || activity.taskAffinity.isEmpty()
                                                    ? "empty"
                                                    : "\"" + activity.taskAffinity + "\"")
                                            + "). Remove it, so the learner returns to the school"
                                            + " app."));
            }
        }

        evaluation.ran(Check.NO_RUNTIME_PERMISSIONS);
        if (!facts.dangerousPermissions.isEmpty())
            evaluation.add(
                    Finding.of(
                            Check.NO_RUNTIME_PERMISSIONS,
                            "The app requests "
                                    + join(shortPermissions(facts.dangerousPermissions))
                                    + ", which Android asks the learner about. KET apps show no"
                                    + " permission prompts."));

        evaluation.ran(Check.NO_NETWORK_OR_NOTIFICATION_PERMISSIONS);
        List<String> networkOrNotifications = new ArrayList<>();
        for (String permission : facts.requestedPermissions)
            if (INTERNET.equals(permission) || POST_NOTIFICATIONS.equals(permission))
                networkOrNotifications.add(permission);
        if (!networkOrNotifications.isEmpty())
            evaluation.add(
                    Finding.of(
                            Check.NO_NETWORK_OR_NOTIFICATION_PERMISSIONS,
                            "The app declares "
                                    + join(shortPermissions(networkOrNotifications))
                                    + ". That's fine only if it works fully offline and never"
                                    + " shows notifications."));

        return evaluation.build();
    }

    @NonNull
    static String launchModeName(int launchMode) {
        switch (launchMode) {
            case 0:
                return "standard";
            case 1:
                return "singleTop";
            case 2:
                return "singleTask";
            case 3:
                return "singleInstance";
            case 4:
                return "singleInstancePerTask";
            default:
                return String.valueOf(launchMode);
        }
    }

    @NonNull
    private static String shortName(@NonNull String packageName, @NonNull String className) {
        return className.startsWith(packageName + ".")
                ? className.substring(packageName.length())
                : className;
    }

    @NonNull
    private static List<String> shortPermissions(@NonNull List<String> permissions) {
        List<String> names = new ArrayList<>();
        for (String permission : permissions)
            names.add(
                    permission.startsWith("android.permission.")
                            ? permission.substring("android.permission.".length())
                            : permission);
        return names;
    }

    @NonNull
    private static String join(@NonNull List<String> values) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) text.append(i == values.size() - 1 ? " and " : ", ");
            text.append(values.get(i));
        }
        return text.toString();
    }
}
