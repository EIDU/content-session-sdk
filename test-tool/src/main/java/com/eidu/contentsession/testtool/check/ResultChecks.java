package com.eidu.contentsession.testtool.check;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.ContentSessionLimits;
import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.host.ContentSessionProblem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Turns what the library's {@code ContentSessionResultReader} found into findings, and adds the
 * test tool's own checks: time against the launch request, and values close to a limit.
 *
 * <p>Works on plain values, so it can be tested without a device.
 */
public final class ResultChecks {

    /** How far {@code TimeUp} may be from the remaining time, and how far any outcome over it. */
    public static final long TIME_TOLERANCE_MS = 5_000;

    /** A progress record over this size gets a Near-limit note. The README asks for under 1 KB. */
    public static final int PROGRESS_RECORD_NEAR_LIMIT_BYTES = 1_024;

    /**
     * {@code additionalData} over this size (three quarters of its limit) gets a Near-limit note.
     */
    public static final int ADDITIONAL_DATA_NEAR_LIMIT_BYTES =
            ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES * 3 / 4;

    private static final Set<ContentSessionProblem.Code> NO_RESULT =
            EnumSet.of(
                    ContentSessionProblem.Code.ResultNotOk,
                    ContentSessionProblem.Code.NoResultData);

    private static final Set<ContentSessionProblem.Code> UNREADABLE_RESULT =
            EnumSet.of(
                    ContentSessionProblem.Code.InvalidOutcome,
                    ContentSessionProblem.Code.InvalidForegroundDuration);

    /** One problem the reader reported, as plain values. */
    public static final class ReaderProblem {
        @NonNull public final ContentSessionProblem.Code code;
        @NonNull public final ContentSessionProblem.Severity severity;
        @NonNull public final String message;

        public ReaderProblem(
                @NonNull ContentSessionProblem.Code code,
                @NonNull ContentSessionProblem.Severity severity,
                @NonNull String message) {
            this.code = code;
            this.severity = severity;
            this.message = message;
        }
    }

    /** What was sent at launch, and what the reader kept from the result. */
    public static final class Inputs {
        public final long remainingForegroundTimeInMs;
        public final long inactivityTimeoutInMs;
        @NonNull public final List<ReaderProblem> problems;
        @NonNull public final ContentSessionOutcome keptOutcome;
        public final long keptForegroundDurationInMs;
        @Nullable public final String keptAdditionalData;
        @Nullable public final String keptProgressRecord;

        public Inputs(
                long remainingForegroundTimeInMs,
                long inactivityTimeoutInMs,
                @NonNull List<ReaderProblem> problems,
                @NonNull ContentSessionOutcome keptOutcome,
                long keptForegroundDurationInMs,
                @Nullable String keptAdditionalData,
                @Nullable String keptProgressRecord) {
            this.remainingForegroundTimeInMs = remainingForegroundTimeInMs;
            this.inactivityTimeoutInMs = inactivityTimeoutInMs;
            this.problems = Collections.unmodifiableList(new ArrayList<>(problems));
            this.keptOutcome = keptOutcome;
            this.keptForegroundDurationInMs = keptForegroundDurationInMs;
            this.keptAdditionalData = keptAdditionalData;
            this.keptProgressRecord = keptProgressRecord;
        }
    }

    private ResultChecks() {}

    @NonNull
    public static Evaluation check(@NonNull Inputs inputs) {
        Evaluation.Builder evaluation = new Evaluation.Builder();
        Set<ContentSessionProblem.Code> codes = EnumSet.noneOf(ContentSessionProblem.Code.class);
        for (ReaderProblem problem : inputs.problems) codes.add(problem.code);

        // Mark the reader's checks that actually ran: it stops early when there is no result,
        // and again when the outcome or the foreground duration can't be read.
        evaluation.ran(Check.RESULT_RETURNED);
        boolean resultReturned = Collections.disjoint(codes, NO_RESULT);
        boolean resultReadable = resultReturned && Collections.disjoint(codes, UNREADABLE_RESULT);
        if (resultReturned)
            evaluation
                    .ran(Check.VERSION_VALID)
                    .ran(Check.OUTCOME_VALID)
                    .ran(Check.FOREGROUND_DURATION_VALID);
        if (resultReadable)
            evaluation
                    .ran(Check.FOREGROUND_WITHIN_WALL_CLOCK)
                    .ran(Check.VALUES_ARE_STRINGS)
                    .ran(Check.VALUES_WITHIN_LIMITS)
                    .ran(Check.ADDITIONAL_DATA_IS_JSON_OBJECT)
                    .ran(Check.ERROR_HAS_DETAILS);

        for (ReaderProblem problem : inputs.problems)
            evaluation.add(
                    new Finding(
                            checkFor(problem.code),
                            problem.severity == ContentSessionProblem.Severity.Error
                                    ? Level.Error
                                    : Level.Warning,
                            problem.message));

        if (resultReadable) {
            checkTime(inputs, evaluation);
            checkNearLimits(inputs, evaluation);
        }
        return evaluation.build();
    }

    /** The check a reader problem belongs to. */
    @NonNull
    public static Check checkFor(@NonNull ContentSessionProblem.Code code) {
        switch (code) {
            case ResultNotOk:
            case NoResultData:
                return Check.RESULT_RETURNED;
            case InvalidVersion:
                return Check.VERSION_VALID;
            case InvalidOutcome:
            case UnknownOutcome:
                return Check.OUTCOME_VALID;
            case InvalidForegroundDuration:
                return Check.FOREGROUND_DURATION_VALID;
            case ForegroundDurationOverWallClock:
                return Check.FOREGROUND_WITHIN_WALL_CLOCK;
            case AdditionalDataNotAString:
            case ErrorDetailsNotAString:
            case ProgressRecordNotAString:
                return Check.VALUES_ARE_STRINGS;
            case AdditionalDataTooLarge:
            case ErrorDetailsTooLarge:
            case ProgressRecordTooLarge:
                return Check.VALUES_WITHIN_LIMITS;
            case AdditionalDataNotAJsonObject:
                return Check.ADDITIONAL_DATA_IS_JSON_OBJECT;
            case ErrorDetailsMissing:
                return Check.ERROR_HAS_DETAILS;
            default:
                throw new IllegalArgumentException("Unknown problem code " + code);
        }
    }

    private static void checkTime(@NonNull Inputs inputs, @NonNull Evaluation.Builder evaluation) {
        long foreground = inputs.keptForegroundDurationInMs;
        long remaining = inputs.remainingForegroundTimeInMs;
        if (inputs.keptOutcome == ContentSessionOutcome.TimeUp) {
            evaluation.ran(Check.TIME_UP_ON_TIME);
            if (Math.abs(foreground - remaining) > TIME_TOLERANCE_MS)
                evaluation.add(
                        Finding.of(
                                Check.TIME_UP_ON_TIME,
                                "The app ended with TimeUp after "
                                        + seconds(foreground)
                                        + " of foreground time, but "
                                        + seconds(remaining)
                                        + " were left. "
                                        + (foreground < remaining
                                                ? "It ended early."
                                                : "It ran over.")
                                        + " End with TimeUp when remainingForegroundTimeInMs of"
                                        + " foreground time is used."));
        } else {
            evaluation.ran(Check.NOT_OVER_TIME);
            if (foreground > remaining + TIME_TOLERANCE_MS)
                evaluation.add(
                        Finding.of(
                                Check.NOT_OVER_TIME,
                                "The app ended with "
                                        + inputs.keptOutcome
                                        + " after "
                                        + seconds(foreground)
                                        + " of foreground time, but only "
                                        + seconds(remaining)
                                        + " were left. It should have ended with TimeUp."));
        }
        if (inputs.keptOutcome == ContentSessionOutcome.TimeoutInactivity) {
            evaluation.ran(Check.INACTIVITY_AFTER_TIMEOUT);
            if (foreground < inputs.inactivityTimeoutInMs)
                evaluation.add(
                        Finding.of(
                                Check.INACTIVITY_AFTER_TIMEOUT,
                                "The app ended with TimeoutInactivity after "
                                        + seconds(foreground)
                                        + " of foreground time, less than the inactivity timeout"
                                        + " of "
                                        + seconds(inputs.inactivityTimeoutInMs)
                                        + "."));
        }
    }

    private static void checkNearLimits(
            @NonNull Inputs inputs, @NonNull Evaluation.Builder evaluation) {
        evaluation.ran(Check.PROGRESS_RECORD_SIZE).ran(Check.ADDITIONAL_DATA_SIZE);
        if (inputs.keptProgressRecord != null) {
            int size = ContentSessionLimits.utf8SizeInBytes(inputs.keptProgressRecord);
            if (size > PROGRESS_RECORD_NEAR_LIMIT_BYTES)
                evaluation.add(
                        Finding.of(
                                Check.PROGRESS_RECORD_SIZE,
                                "The progress record is "
                                        + Format.bytes(
                                                size,
                                                ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES)
                                        + ", over the 1 KB we recommend. Every launch sends up"
                                        + " to 50 records, so keep each one small."));
        }
        if (inputs.keptAdditionalData != null) {
            int size = ContentSessionLimits.utf8SizeInBytes(inputs.keptAdditionalData);
            if (size > ADDITIONAL_DATA_NEAR_LIMIT_BYTES)
                evaluation.add(
                        Finding.of(
                                Check.ADDITIONAL_DATA_SIZE,
                                "additionalData is "
                                        + Format.bytes(
                                                size,
                                                ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES)
                                        + ". Over the limit, the school app drops all of it, so"
                                        + " a longer session could lose it."));
        }
    }

    @NonNull
    private static String seconds(long ms) {
        return Format.duration(ms);
    }
}
