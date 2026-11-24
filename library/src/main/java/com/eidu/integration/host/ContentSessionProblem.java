package com.eidu.integration.host;

import androidx.annotation.NonNull;
import java.util.Objects;

/**
 * One way in which a content session result breaks the spec, found by {@link
 * ContentSessionResultReader}.
 */
public final class ContentSessionProblem {

    /** How serious a problem is. */
    public enum Severity {
        /**
         * The reader changed the result: it replaced, capped, shortened or dropped a value. Usually
         * the app breaks the spec, but see {@link Code#UnknownOutcome}.
         */
        Error,
        /** The reader kept the result as received, but the app should fix it. */
        Warning
    }

    /** What the problem is. */
    public enum Code {
        /** The app finished without {@code RESULT_OK}, for example because it crashed. */
        ResultNotOk,
        /** The app returned {@code RESULT_OK} without a result intent. */
        NoResultData,
        /** The contract version is missing or isn't an int. */
        InvalidVersion,
        /** The outcome is missing or isn't a String. */
        InvalidOutcome,
        /**
         * The outcome is a String, but not an outcome this version of the library knows. Either the
         * app breaks the spec, or it uses a newer contract version that added the outcome and the
         * host is out of date.
         */
        UnknownOutcome,
        /** The foreground duration is missing, isn't a long, or is negative. */
        InvalidForegroundDuration,
        /** The foreground duration is longer than the time from launch to result. */
        ForegroundDurationOverWallClock,
        /** {@code additionalData} isn't a String. */
        AdditionalDataNotAString,
        /** {@code additionalData} is over its size limit. */
        AdditionalDataTooLarge,
        /** {@code additionalData} isn't a JSON object, so it won't show up on dashboards. */
        AdditionalDataNotAJsonObject,
        /** {@code errorDetails} isn't a String. */
        ErrorDetailsNotAString,
        /** {@code errorDetails} is over its size limit. */
        ErrorDetailsTooLarge,
        /** The outcome is {@code Error}, but there are no {@code errorDetails}. */
        ErrorDetailsMissing,
        /** {@code progressRecord} isn't a String. */
        ProgressRecordNotAString,
        /** {@code progressRecord} is over its size limit. */
        ProgressRecordTooLarge
    }

    /** What the problem is. */
    @NonNull public final Code code;

    /** How serious the problem is. */
    @NonNull public final Severity severity;

    /** A description for logs and for the provider test tool. */
    @NonNull public final String message;

    ContentSessionProblem(@NonNull Code code, @NonNull Severity severity, @NonNull String message) {
        this.code = code;
        this.severity = severity;
        this.message = message;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContentSessionProblem that = (ContentSessionProblem) o;
        return code == that.code && severity == that.severity && message.equals(that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, severity, message);
    }

    @NonNull
    @Override
    public String toString() {
        return severity + " " + code + ": " + message;
    }
}
