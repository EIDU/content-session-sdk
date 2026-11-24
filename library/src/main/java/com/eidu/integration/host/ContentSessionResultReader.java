package com.eidu.integration.host;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.BundleValues;
import com.eidu.integration.ContentSessionLimits;
import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.RunContentSessionResult;
import com.eidu.integration.host.ContentSessionProblem.Code;
import com.eidu.integration.host.ContentSessionProblem.Severity;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * Reads whatever an app returns from a content session, keeps what's usable and lists every
 * problem.
 *
 * <p>For apps that launch content sessions, such as the school app and the provider test tool. It
 * never throws for a bad result: a host must still record a content session when the app crashed or
 * returned something broken.
 *
 * <p>A problem is an {@link ContentSessionProblem.Severity#Error} when the reader had to change the
 * result, and a {@link ContentSessionProblem.Severity#Warning} when it kept it as received.
 *
 * <table>
 *   <caption>What the reader keeps</caption>
 *   <tr><th>Problem</th><th>Severity</th><th>What the report keeps</th></tr>
 *   <tr><td>No {@code RESULT_OK}, or no result intent</td><td>Error</td>
 *       <td>{@code Error}, foreground duration = launch-to-result time</td></tr>
 *   <tr><td>Outcome or foreground duration missing, of the wrong type, or negative</td>
 *       <td>Error</td><td>{@code Error}, foreground duration = launch-to-result time</td></tr>
 *   <tr><td>Outcome this version doesn't know</td><td>Error</td>
 *       <td>{@code Error}, raw value in {@code outcomeAsReceived}</td></tr>
 *   <tr><td>Foreground duration longer than launch-to-result time</td><td>Error</td>
 *       <td>Foreground duration capped</td></tr>
 *   <tr><td>Version missing or not an int</td><td>Warning</td><td>Everything else</td></tr>
 *   <tr><td>{@code additionalData}, {@code errorDetails} or {@code progressRecord} not a String
 *       </td><td>Error</td><td>That value dropped</td></tr>
 *   <tr><td>{@code additionalData} over its limit</td><td>Error</td><td>Dropped</td></tr>
 *   <tr><td>{@code additionalData} not a JSON object</td><td>Warning</td><td>Kept</td></tr>
 *   <tr><td>{@code Error} without {@code errorDetails}</td><td>Warning</td><td>Kept</td></tr>
 *   <tr><td>{@code errorDetails} over its limit</td><td>Error</td><td>Shortened</td></tr>
 *   <tr><td>{@code progressRecord} over its limit</td><td>Error</td><td>Dropped</td></tr>
 * </table>
 */
public final class ContentSessionResultReader {

    private ContentSessionResultReader() {}

    /**
     * Reads a content session result.
     *
     * @param resultCode The result code the app finished with.
     * @param data The result intent, if any.
     * @param wallClockDurationInMs The time from launch to result, measured by the host, for
     *     example with {@code SystemClock.elapsedRealtime()}.
     * @return What to keep, and every problem found.
     * @throws IllegalArgumentException If {@code wallClockDurationInMs} is negative.
     */
    @NonNull
    public static ContentSessionResultReport read(
            int resultCode, @Nullable Intent data, long wallClockDurationInMs) {
        if (wallClockDurationInMs < 0)
            throw new IllegalArgumentException(
                    "wallClockDurationInMs must not be negative: " + wallClockDurationInMs);

        List<ContentSessionProblem> problems = new ArrayList<>();

        if (resultCode != Activity.RESULT_OK) {
            problems.add(
                    new ContentSessionProblem(
                            Code.ResultNotOk,
                            Severity.Error,
                            "The app finished with result code "
                                    + resultCode
                                    + " instead of RESULT_OK ("
                                    + Activity.RESULT_OK
                                    + "), for example because it crashed or was closed."));
            return errorReport(wallClockDurationInMs, null, null, problems);
        }
        if (data == null) {
            problems.add(
                    new ContentSessionProblem(
                            Code.NoResultData,
                            Severity.Error,
                            "The app finished with RESULT_OK but without a result intent."));
            return errorReport(wallClockDurationInMs, null, null, problems);
        }

        Bundle extras = data.getExtras();

        Object rawVersion = BundleValues.get(extras, RunContentSessionResult.VERSION_EXTRA);
        Integer version = rawVersion instanceof Integer ? (Integer) rawVersion : null;
        if (version == null)
            problems.add(
                    new ContentSessionProblem(
                            Code.InvalidVersion,
                            Severity.Warning,
                            "version must be an int, got " + describe(rawVersion) + "."));

        Object rawOutcome = BundleValues.get(extras, RunContentSessionResult.OUTCOME_EXTRA);
        String outcomeAsReceived = rawOutcome instanceof String ? (String) rawOutcome : null;
        ContentSessionOutcome outcome = ContentSessionOutcome.fromName(outcomeAsReceived);

        Object rawForegroundDuration =
                BundleValues.get(extras, RunContentSessionResult.FOREGROUND_DURATION_EXTRA);
        Long foregroundDuration =
                rawForegroundDuration instanceof Long && (Long) rawForegroundDuration >= 0
                        ? (Long) rawForegroundDuration
                        : null;

        if (outcomeAsReceived == null)
            problems.add(
                    new ContentSessionProblem(
                            Code.InvalidOutcome,
                            Severity.Error,
                            "contentSessionOutcome must be a String, got "
                                    + describe(rawOutcome)
                                    + ". Recorded as Error."));
        if (foregroundDuration == null)
            problems.add(
                    new ContentSessionProblem(
                            Code.InvalidForegroundDuration,
                            Severity.Error,
                            "foregroundDurationInMs must be a long of at least 0, got "
                                    + describe(rawForegroundDuration)
                                    + ". Recorded as Error with the launch-to-result time."));
        if (outcomeAsReceived == null || foregroundDuration == null)
            return errorReport(wallClockDurationInMs, version, outcomeAsReceived, problems);

        if (outcome == null) {
            problems.add(
                    new ContentSessionProblem(
                            Code.UnknownOutcome,
                            Severity.Error,
                            "contentSessionOutcome \""
                                    + outcomeAsReceived
                                    + "\" isn't one this version knows. Recorded as Error."));
            outcome = ContentSessionOutcome.Error;
        }

        if (foregroundDuration > wallClockDurationInMs) {
            problems.add(
                    new ContentSessionProblem(
                            Code.ForegroundDurationOverWallClock,
                            Severity.Error,
                            "foregroundDurationInMs ("
                                    + foregroundDuration
                                    + ") is longer than the time from launch to result ("
                                    + wallClockDurationInMs
                                    + "). Capped."));
            foregroundDuration = wallClockDurationInMs;
        }

        String additionalData =
                optionalString(
                        extras,
                        RunContentSessionResult.ADDITIONAL_DATA_EXTRA,
                        Code.AdditionalDataNotAString,
                        problems);
        if (additionalData != null) {
            int size = ContentSessionLimits.utf8SizeInBytes(additionalData);
            if (size > ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES) {
                problems.add(
                        new ContentSessionProblem(
                                Code.AdditionalDataTooLarge,
                                Severity.Error,
                                "additionalData is "
                                        + size
                                        + " bytes, over the limit of "
                                        + ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES
                                        + ". Dropped."));
                additionalData = null;
            } else if (!isJsonObject(additionalData)) {
                problems.add(
                        new ContentSessionProblem(
                                Code.AdditionalDataNotAJsonObject,
                                Severity.Warning,
                                "additionalData isn't a JSON object, so it won't show up on"
                                        + " dashboards. Kept as received."));
            }
        }

        String errorDetails =
                optionalString(
                        extras,
                        RunContentSessionResult.ERROR_DETAILS_EXTRA,
                        Code.ErrorDetailsNotAString,
                        problems);
        if (errorDetails != null) {
            int size = ContentSessionLimits.utf8SizeInBytes(errorDetails);
            if (size > ContentSessionLimits.MAX_ERROR_DETAILS_BYTES)
                problems.add(
                        new ContentSessionProblem(
                                Code.ErrorDetailsTooLarge,
                                Severity.Error,
                                "errorDetails is "
                                        + size
                                        + " bytes, over the limit of "
                                        + ContentSessionLimits.MAX_ERROR_DETAILS_BYTES
                                        + ". Shortened."));
        } else if (outcome == ContentSessionOutcome.Error
                && ContentSessionOutcome.Error.name().equals(outcomeAsReceived)) {
            problems.add(
                    new ContentSessionProblem(
                            Code.ErrorDetailsMissing,
                            Severity.Warning,
                            "The outcome is Error, but there are no errorDetails."));
        }

        String progressRecord =
                optionalString(
                        extras,
                        RunContentSessionResult.PROGRESS_RECORD_EXTRA,
                        Code.ProgressRecordNotAString,
                        problems);
        if (progressRecord != null) {
            int size = ContentSessionLimits.utf8SizeInBytes(progressRecord);
            if (size > ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES) {
                problems.add(
                        new ContentSessionProblem(
                                Code.ProgressRecordTooLarge,
                                Severity.Error,
                                "progressRecord is "
                                        + size
                                        + " bytes, over the limit of "
                                        + ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES
                                        + ". Dropped."));
                progressRecord = null;
            }
        }

        RunContentSessionResult result =
                RunContentSessionResult.of(outcome, foregroundDuration)
                        .withAdditionalData(additionalData)
                        .withErrorDetails(errorDetails)
                        .withProgressRecord(progressRecord);
        return new ContentSessionResultReport(result, version, outcomeAsReceived, problems);
    }

    @NonNull
    private static ContentSessionResultReport errorReport(
            long wallClockDurationInMs,
            @Nullable Integer version,
            @Nullable String outcomeAsReceived,
            @NonNull List<ContentSessionProblem> problems) {
        return new ContentSessionResultReport(
                RunContentSessionResult.of(ContentSessionOutcome.Error, wallClockDurationInMs),
                version,
                outcomeAsReceived,
                problems);
    }

    @Nullable
    private static String optionalString(
            @Nullable Bundle extras,
            @NonNull String key,
            @NonNull Code code,
            @NonNull List<ContentSessionProblem> problems) {
        Object value = BundleValues.get(extras, key);
        if (value == null || value instanceof String) return (String) value;
        problems.add(
                new ContentSessionProblem(
                        code,
                        Severity.Error,
                        key + " must be a String, got " + describe(value) + ". Dropped."));
        return null;
    }

    private static boolean isJsonObject(@NonNull String value) {
        try {
            JSONTokener tokener = new JSONTokener(value);
            return tokener.nextValue() instanceof JSONObject && tokener.nextClean() == 0;
        } catch (JSONException e) {
            return false;
        }
    }

    @NonNull
    private static String describe(@Nullable Object value) {
        if (value == null) return "nothing";
        String text = String.valueOf(value);
        if (text.length() > 100) text = text.substring(0, 100) + "…";
        return "a " + value.getClass().getSimpleName() + " (" + text + ")";
    }
}
