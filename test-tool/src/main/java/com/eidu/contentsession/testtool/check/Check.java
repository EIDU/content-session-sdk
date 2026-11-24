package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;

/**
 * Everything the test tool checks. A check that finds a problem becomes a {@link Finding}; a check
 * that ran without one is listed as passed. Each check has an entry in {@link HelpEntries}.
 */
public enum Check {
    // Manifest: checked by the test tool on Home and on the App screen.
    SESSION_ACTIVITY_COUNT(
            Group.Manifest,
            Level.Error,
            "Exactly one activity handles LAUNCH_CONTENT_SESSION",
            CheckedBy.TestTool),
    SESSION_ACTIVITY_EXPORTED(
            Group.Manifest, Level.Error, "The session activity is exported", CheckedBy.TestTool),
    STANDARD_LAUNCH_MODE(
            Group.Manifest,
            Level.Error,
            "Standard launch mode and no own taskAffinity",
            CheckedBy.TestTool),
    NO_RUNTIME_PERMISSIONS(
            Group.Manifest,
            Level.Warning,
            "No runtime (dangerous) permissions",
            CheckedBy.TestTool),
    NO_NETWORK_OR_NOTIFICATION_PERMISSIONS(
            Group.Manifest,
            Level.Warning,
            "No INTERNET or POST_NOTIFICATIONS permission",
            CheckedBy.TestTool),

    // Launch.
    LAUNCH_STARTED(
            Group.Launch, Level.Error, "Android started the session activity", CheckedBy.TestTool),

    // Result: checked by the library's ContentSessionResultReader, the school app's own code.
    RESULT_RETURNED(
            Group.Result,
            Level.Error,
            "Finished with RESULT_OK and a result intent",
            CheckedBy.Reader),
    OUTCOME_VALID(Group.Result, Level.Error, "The outcome is one of the five", CheckedBy.Reader),
    FOREGROUND_DURATION_VALID(
            Group.Result,
            Level.Error,
            "foregroundDurationInMs is a long of at least 0",
            CheckedBy.Reader),
    FOREGROUND_WITHIN_WALL_CLOCK(
            Group.Result,
            Level.Error,
            "Foreground time isn't longer than the time from launch to result",
            CheckedBy.Reader),
    VALUES_ARE_STRINGS(
            Group.Result,
            Level.Error,
            "additionalData, errorDetails and progressRecord are Strings",
            CheckedBy.Reader),
    VALUES_WITHIN_LIMITS(
            Group.Result,
            Level.Error,
            "additionalData, errorDetails and progressRecord are within their limits",
            CheckedBy.Reader),
    VERSION_VALID(Group.Result, Level.Warning, "The contract version is an int", CheckedBy.Reader),
    ADDITIONAL_DATA_IS_JSON_OBJECT(
            Group.Result, Level.Warning, "additionalData is a JSON object", CheckedBy.Reader),
    ERROR_HAS_DETAILS(
            Group.Result,
            Level.Warning,
            "An Error outcome comes with errorDetails",
            CheckedBy.Reader),

    // Result: checked by the test tool against the launch request.
    TIME_UP_ON_TIME(
            Group.Result,
            Level.Warning,
            "TimeUp comes within 5 seconds of the remaining time",
            CheckedBy.TestTool),
    NOT_OVER_TIME(
            Group.Result,
            Level.Warning,
            "The session didn't run more than 5 seconds over the remaining time",
            CheckedBy.TestTool),
    INACTIVITY_AFTER_TIMEOUT(
            Group.Result,
            Level.Warning,
            "TimeoutInactivity comes after the inactivity timeout",
            CheckedBy.TestTool),
    PROGRESS_RECORD_SIZE(
            Group.Result,
            Level.NearLimit,
            "The progress record is at most 1 KB",
            CheckedBy.TestTool),
    ADDITIONAL_DATA_SIZE(
            Group.Result, Level.NearLimit, "additionalData is at most 24 KB", CheckedBy.TestTool);

    /** Where in the flow a check runs. */
    public enum Group {
        Manifest,
        Launch,
        Result
    }

    /** Which code does the check. */
    public enum CheckedBy {
        /** The library's {@code ContentSessionResultReader}, the same code the school app uses. */
        Reader,
        /** The test tool itself. */
        TestTool
    }

    @NonNull public final Group group;

    /** The level of a finding from this check. */
    @NonNull public final Level level;

    /** What the check expects, phrased as passed. */
    @NonNull public final String title;

    @NonNull public final CheckedBy checkedBy;

    Check(
            @NonNull Group group,
            @NonNull Level level,
            @NonNull String title,
            @NonNull CheckedBy checkedBy) {
        this.group = group;
        this.level = level;
        this.title = title;
        this.checkedBy = checkedBy;
    }
}
