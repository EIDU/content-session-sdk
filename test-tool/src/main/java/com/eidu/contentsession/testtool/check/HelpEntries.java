package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The help screen's text: one entry per {@link Check}, and the rules to check by hand. */
public final class HelpEntries {

    /** One help entry. */
    public static final class Entry {
        @NonNull public final Check check;
        @NonNull public final String meaning;
        @NonNull public final String why;
        @NonNull public final String fix;
        @NonNull public final String wrong;
        @NonNull public final String right;

        Entry(
                @NonNull Check check,
                @NonNull String meaning,
                @NonNull String why,
                @NonNull String fix,
                @NonNull String wrong,
                @NonNull String right) {
            this.check = check;
            this.meaning = meaning;
            this.why = why;
            this.fix = fix;
            this.wrong = wrong;
            this.right = right;
        }
    }

    /**
     * The rules from the README's "Rules for your app" that a result can't show. Trellis checks
     * them on every build, on a KET device.
     */
    public static final List<String> MANUAL_CHECKS =
            Collections.unmodifiableList(
                    Arrays.asList(
                            "Opens for the learner and grade it was launched with, and continues"
                                    + " from the progress records it was sent.",
                            "Works with no internet connection at all: turn on airplane mode and"
                                    + " play a whole session.",
                            "Shows no sign-in, account creation or learner selection.",
                            "Shows no permission prompts and no notifications.",
                            "Has one exit control, top left, which ends the session with Abort."
                                    + " The system back button does the same.",
                            "Ends with TimeoutInactivity when nobody touches the screen for the"
                                    + " inactivity timeout. Try it with the 30-second timeout.",
                            "After returning the result, the app is gone and the learner is back"
                                    + " in the school app (here: the test tool).",
                            "Stores no learner data on the device; progress goes into progress"
                                    + " records."));

    private static final Map<Check, Entry> ENTRIES = new EnumMap<>(Check.class);

    static {
        add(
                Check.SESSION_ACTIVITY_COUNT,
                "The school app looks for the one activity in your app with an intent filter for"
                        + " com.eidu.integration.LAUNCH_CONTENT_SESSION.",
                "With none, or with more than one, the school app can't tell which activity to"
                        + " start, so the learner never gets to your app.",
                "Declare the intent filter on exactly one activity: your session activity.",
                "<activity android:name=\".MainActivity\">\n"
                        + "  <intent-filter>\n"
                        + "    <action android:name=\"android.intent.action.MAIN\" />\n"
                        + "  </intent-filter>\n"
                        + "</activity>",
                "<activity\n"
                        + "    android:name=\".SessionActivity\"\n"
                        + "    android:exported=\"true\">\n"
                        + "  <intent-filter>\n"
                        + "    <action android:name=\"com.eidu.integration.LAUNCH_CONTENT_SESSION\""
                        + " />\n"
                        + "    <category android:name=\"android.intent.category.DEFAULT\" />\n"
                        + "  </intent-filter>\n"
                        + "</activity>");
        add(
                Check.SESSION_ACTIVITY_EXPORTED,
                "Another app, the school app, starts your session activity, so Android has to"
                        + " allow that.",
                "If the activity isn't exported, Android refuses to start it and the learner"
                        + " stays in the school app.",
                "Set android:exported=\"true\" on the session activity.",
                "android:exported=\"false\"",
                "android:exported=\"true\"");
        add(
                Check.STANDARD_LAUNCH_MODE,
                "The session activity keeps Android's standard launch mode and the app's default"
                        + " task affinity.",
                "With singleTask, singleInstance or its own taskAffinity, the activity opens in a"
                        + " separate task. The school app may get a cancelled result straight"
                        + " away, and the learner may not come back to it at the end.",
                "Remove android:launchMode and android:taskAffinity from the session activity.",
                "android:launchMode=\"singleTask\"\nandroid:taskAffinity=\"\"",
                "(no launchMode, no taskAffinity)");
        add(
                Check.NO_RUNTIME_PERMISSIONS,
                "The app requests a permission that Android asks the user about, such as the"
                        + " camera, the microphone or storage.",
                "KET apps show no permission prompts. A child can't answer them, and a teacher"
                        + " shouldn't have to.",
                "Remove the permission, including ones added by libraries: check the merged"
                        + " manifest in Android Studio.",
                "<uses-permission android:name=\"android.permission.RECORD_AUDIO\" />",
                "(no dangerous permissions)");
        add(
                Check.NO_NETWORK_OR_NOTIFICATION_PERMISSIONS,
                "The app declares INTERNET or POST_NOTIFICATIONS.",
                "KET devices are often offline, and learners mustn't see notifications. Declaring"
                        + " INTERNET is fine if the app never needs it, for example because a"
                        + " library adds it.",
                "Make sure the app works fully offline and shows no notifications. Remove the"
                        + " permissions if nothing needs them.",
                "Content downloaded at first launch",
                "All content bundled in the APK");
        add(
                Check.LAUNCH_STARTED,
                "Android started your session activity when the test tool launched it.",
                "If Android refuses, the school app can't open your app at all.",
                "Read the message: usually the activity isn't exported, or the app was uninstalled"
                        + " or updated while the test tool was open.",
                "SecurityException: Permission Denial: starting Intent",
                "(the app opens)");
        add(
                Check.RESULT_RETURNED,
                "Your app finished with setResult(RESULT_OK, resultIntent) before finish().",
                "Without a result, the school app records the session as Error and uses the time"
                        + " from launch to result as its foreground time. That's also what"
                        + " happens when the app crashes.",
                "Always finish with RESULT_OK and a result, also when something went wrong: use"
                        + " the Error outcome for that.",
                "finish(); // no setResult",
                "setResult(Activity.RESULT_OK, result.toIntent());\nfinish();");
        add(
                Check.OUTCOME_VALID,
                "contentSessionOutcome is a String and one of TimeUp, TimeoutInactivity, Abort,"
                        + " ContentComplete or Error.",
                "Any other value is recorded as Error, so the session looks like it failed.",
                "Use ContentSessionOutcome with the library, or one of the five names exactly.",
                "intent.putExtra(\"contentSessionOutcome\", \"Finished\");",
                "RunContentSessionResult.of(ContentSessionOutcome.ContentComplete, foregroundMs)");
        add(
                Check.FOREGROUND_DURATION_VALID,
                "foregroundDurationInMs is a long of at least 0.",
                "Without it, the school app records the session as Error and uses the time from"
                        + " launch to result instead.",
                "Put a long, not an int. With the library this can't go wrong.",
                "intent.putExtra(\"foregroundDurationInMs\", 60000); // an int",
                "intent.putExtra(\"foregroundDurationInMs\", 60000L); // a long");
        add(
                Check.FOREGROUND_WITHIN_WALL_CLOCK,
                "The foreground time you report isn't longer than the time between the launch and"
                        + " the result.",
                "A learner can't spend more time in your app than it was open. The school app caps"
                        + " the value, so your reports and ours won't match.",
                "Count only the time your activity is resumed, and start counting at the launch."
                        + " Don't carry time over from earlier sessions.",
                "foregroundMs = remainingForegroundTimeInMs; // reported without measuring",
                "foregroundMs += SystemClock.elapsedRealtime() - resumedAt; // in onPause");
        add(
                Check.VALUES_ARE_STRINGS,
                "additionalData, errorDetails and progressRecord are Strings.",
                "A value of another type is dropped. A progress record that's dropped means the"
                        + " learner loses this session's progress.",
                "Put them as Strings, for example JSON text.",
                "intent.putExtra(\"additionalData\", bundle);",
                "intent.putExtra(\"additionalData\", json.toString());");
        add(
                Check.VALUES_WITHIN_LIMITS,
                "A progress record is at most 2 KB, additionalData at most 32 KB and errorDetails"
                        + " at most 32 KB, measured in UTF-8 bytes.",
                "Over the limit, the school app drops the progress record or additionalData and"
                        + " shortens errorDetails. The rest of the result is kept.",
                "Keep only what you need to continue in a progress record, and summarise"
                        + " additionalData. ContentSessionLimits.utf8SizeInBytes measures a value.",
                "{\"v\":1,\"answers\":[ …every answer ever given… ]}",
                "{\"v\":1,\"level\":4,\"readBooks\":\"0010110\"}");
        add(
                Check.VERSION_VALID,
                "The result carries the contract version as an int, 1 for now.",
                "The school app uses it to read results from newer apps correctly. It keeps the"
                        + " result anyway.",
                "With the library this is automatic. Without it, put the int 1 as \"version\".",
                "intent.putExtra(\"version\", \"1\");",
                "intent.putExtra(\"version\", 1);");
        add(
                Check.ADDITIONAL_DATA_IS_JSON_OBJECT,
                "additionalData is a JSON object, not a list, a number or plain text.",
                "Only JSON objects show up on the KET dashboards. Anything else is kept but"
                        + " unused.",
                "Wrap what you report in an object, for example {\"activities\": [ … ]}.",
                "[{\"id\":\"book-17\"}]",
                "{\"activities\":[{\"id\":\"book-17\",\"type\":\"book\","
                        + "\"foregroundDurationInMs\":412000,\"completed\":true}]}");
        add(
                Check.ERROR_HAS_DETAILS,
                "A result with the Error outcome comes with errorDetails.",
                "Without details, nobody can tell what went wrong in a school.",
                "Add withErrorDetails(…), for example the exception's stack trace.",
                "RunContentSessionResult.of(ContentSessionOutcome.Error, foregroundMs)",
                "RunContentSessionResult.of(ContentSessionOutcome.Error, foregroundMs)\n"
                        + "    .withErrorDetails(Log.getStackTraceString(e))");
        add(
                Check.TIME_UP_ON_TIME,
                "An app that ends with TimeUp does so when the remaining time it was sent has been"
                        + " used, give or take 5 seconds.",
                "The school app plans each learner's session with that time. Ending early cuts the"
                        + " learner's session short; ending late takes time from the next learner.",
                "Use remainingForegroundTimeInMs from the launch, not a fixed length, and count"
                        + " foreground time only.",
                "if (elapsed >= 30 * 60_000) finishWith(TimeUp); // fixed 30 minutes",
                "if (foregroundMs >= request.remainingForegroundTimeInMs) finishWith(TimeUp);");
        add(
                Check.NOT_OVER_TIME,
                "Whatever the outcome, the session didn't run more than 5 seconds past the"
                        + " remaining time it was sent.",
                "Once the time is used up, the session should end with TimeUp. Running over takes"
                        + " time from the next learner.",
                "Check the foreground time regularly, for example every second, and end with"
                        + " TimeUp as soon as it reaches remainingForegroundTimeInMs.",
                "Checking the time only between activities",
                "A timer that checks every second while the activity is resumed");
        add(
                Check.INACTIVITY_AFTER_TIMEOUT,
                "An app that ends with TimeoutInactivity has run for at least the inactivity"
                        + " timeout it was sent.",
                "Ending for inactivity before the timeout sends an active learner back to the"
                        + " school app.",
                "Use inactivityTimeoutInMs from the launch, and count it from the last touch.",
                "if (idleMs >= 10_000) finishWith(TimeoutInactivity); // fixed 10 seconds",
                "if (now - lastTouchAt >= request.inactivityTimeoutInMs) …");
        add(
                Check.PROGRESS_RECORD_SIZE,
                "The progress record is over 1 KB. The limit is 2 KB, and the README asks for well"
                        + " under 1 KB.",
                "Every launch sends the learner's 50 most recent records, so large records make"
                        + " launches slow and can come close to Android's limit for an intent.",
                "Store only what's needed to continue: a version, levels, a bit string of finished"
                        + " items. Put analytics in additionalData.",
                "{\"v\":1,\"history\":[ …every session… ]}",
                "{\"v\":1,\"lesson\":4,\"resets\":0}");
        add(
                Check.ADDITIONAL_DATA_SIZE,
                "additionalData is over 24 KB, three quarters of its 32 KB limit.",
                "Over 32 KB, the school app drops all of it. A longer session than this one could"
                        + " get there.",
                "Summarise older activities, or drop their detailed events first, before"
                        + " returning the result.",
                "Every tap of a 30-minute session",
                "One summary per activity, with events for the most recent ones");
    }

    private HelpEntries() {}

    @NonNull
    public static Entry get(@NonNull Check check) {
        Entry entry = ENTRIES.get(check);
        if (entry == null) throw new IllegalStateException("No help entry for " + check);
        return entry;
    }

    private static void add(
            @NonNull Check check,
            @NonNull String meaning,
            @NonNull String why,
            @NonNull String fix,
            @NonNull String wrong,
            @NonNull String right) {
        ENTRIES.put(check, new Entry(check, meaning, why, fix, wrong, right));
    }
}
