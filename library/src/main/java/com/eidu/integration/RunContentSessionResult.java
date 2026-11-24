package com.eidu.integration;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.Objects;

/**
 * The result your app returns when a content session ends.
 *
 * <p>Create it with {@link #of}, add optional values with the {@code with…} methods, and return it
 * like this:
 *
 * <pre>{@code
 * RunContentSessionResult result =
 *         RunContentSessionResult.of(ContentSessionOutcome.TimeUp, foregroundDurationInMs)
 *                 .withAdditionalData(activitiesJson)
 *                 .withProgressRecord(progressRecordJson);
 * setResult(Activity.RESULT_OK, result.toIntent());
 * finish();
 * }</pre>
 *
 * <p>Instances are immutable: each {@code with…} method returns a new instance.
 */
public final class RunContentSessionResult {

    /** The version of the result contract this library writes. */
    public static final int VERSION = 1;

    /** Intent extra holding {@link #version}, an {@code int}. */
    public static final String VERSION_EXTRA = "version";

    /**
     * Intent extra holding {@link #contentSessionOutcome}, a {@code String}: the outcome's name.
     */
    public static final String OUTCOME_EXTRA = "contentSessionOutcome";

    /** Intent extra holding {@link #foregroundDurationInMs}, a {@code long}. */
    public static final String FOREGROUND_DURATION_EXTRA = "foregroundDurationInMs";

    /** Intent extra holding {@link #additionalData}, a {@code String}; left out when null. */
    public static final String ADDITIONAL_DATA_EXTRA = "additionalData";

    /** Intent extra holding {@link #errorDetails}, a {@code String}; left out when null. */
    public static final String ERROR_DETAILS_EXTRA = "errorDetails";

    /** Intent extra holding {@link #progressRecord}, a {@code String}; left out when null. */
    public static final String PROGRESS_RECORD_EXTRA = "progressRecord";

    /** The version of the result contract the app was built against. */
    public final int version;

    /** How the content session ended. */
    @NonNull public final ContentSessionOutcome contentSessionOutcome;

    /**
     * The time the learner spent in your app with it in the foreground. It must leave out time in
     * the background, and should leave out loading time where possible.
     */
    public final long foregroundDurationInMs;

    /**
     * <i>Optional.</i> What happened in the content session, as a JSON object of up to {@link
     * ContentSessionLimits#MAX_ADDITIONAL_DATA_BYTES}. Only JSON objects show up on Trellis
     * dashboards. Must not contain personal data, such as names or device identifiers. It is never
     * passed back to your app.
     */
    @Nullable public final String additionalData;

    /**
     * <i>Optional, but expected with {@link ContentSessionOutcome#Error}.</i> Diagnostic
     * information, such as a stack trace. Must not contain personal data.
     */
    @Nullable public final String errorDetails;

    /**
     * <i>Optional.</i> The learner's new progress record from this content session, of up to {@link
     * ContentSessionLimits#MAX_PROGRESS_RECORD_BYTES}. The school app passes it back in {@link
     * RunContentSessionRequest#progressRecords} at later launches for this learner, on any device
     * in the school. Must not contain personal data.
     */
    @Nullable public final String progressRecord;

    private RunContentSessionResult(
            int version,
            @NonNull ContentSessionOutcome contentSessionOutcome,
            long foregroundDurationInMs,
            @Nullable String additionalData,
            @Nullable String errorDetails,
            @Nullable String progressRecord) {
        this.version = version;
        this.contentSessionOutcome = contentSessionOutcome;
        this.foregroundDurationInMs = foregroundDurationInMs;
        this.additionalData = additionalData;
        this.errorDetails = errorDetails;
        this.progressRecord = progressRecord;
    }

    /**
     * Creates a result with the two required values.
     *
     * @param contentSessionOutcome <b>Required</b>, see {@link #contentSessionOutcome}.
     * @param foregroundDurationInMs <b>Required</b>, see {@link #foregroundDurationInMs}. Must not
     *     be negative.
     * @return The new instance.
     * @throws IllegalArgumentException If {@code foregroundDurationInMs} is negative.
     */
    @NonNull
    public static RunContentSessionResult of(
            @NonNull ContentSessionOutcome contentSessionOutcome, long foregroundDurationInMs) {
        Objects.requireNonNull(contentSessionOutcome, "contentSessionOutcome must not be null.");
        if (foregroundDurationInMs < 0)
            throw new IllegalArgumentException(
                    "foregroundDurationInMs must not be negative: " + foregroundDurationInMs);
        return new RunContentSessionResult(
                VERSION, contentSessionOutcome, foregroundDurationInMs, null, null, null);
    }

    /**
     * Returns a copy with {@link #additionalData} set.
     *
     * @param additionalData A JSON object, or null to leave it out.
     * @return The new instance.
     * @throws IllegalArgumentException If the value is over {@link
     *     ContentSessionLimits#MAX_ADDITIONAL_DATA_BYTES}.
     */
    @NonNull
    public RunContentSessionResult withAdditionalData(@Nullable String additionalData) {
        checkSize(
                ADDITIONAL_DATA_EXTRA,
                additionalData,
                ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES);
        return new RunContentSessionResult(
                version,
                contentSessionOutcome,
                foregroundDurationInMs,
                additionalData,
                errorDetails,
                progressRecord);
    }

    /**
     * Returns a copy with {@link #errorDetails} set. Values over {@link
     * ContentSessionLimits#MAX_ERROR_DETAILS_BYTES} are shortened, not rejected, so a long stack
     * trace never stops your app from returning its result.
     *
     * @param errorDetails Diagnostic information, or null to leave it out.
     * @return The new instance.
     */
    @NonNull
    public RunContentSessionResult withErrorDetails(@Nullable String errorDetails) {
        return new RunContentSessionResult(
                version,
                contentSessionOutcome,
                foregroundDurationInMs,
                additionalData,
                errorDetails == null
                        ? null
                        : ContentSessionLimits.truncateToUtf8Bytes(
                                errorDetails, ContentSessionLimits.MAX_ERROR_DETAILS_BYTES),
                progressRecord);
    }

    /**
     * Returns a copy with {@link #progressRecord} set.
     *
     * @param progressRecord The learner's new progress record, or null to leave it out.
     * @return The new instance.
     * @throws IllegalArgumentException If the value is over {@link
     *     ContentSessionLimits#MAX_PROGRESS_RECORD_BYTES}.
     */
    @NonNull
    public RunContentSessionResult withProgressRecord(@Nullable String progressRecord) {
        checkSize(
                PROGRESS_RECORD_EXTRA,
                progressRecord,
                ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES);
        return new RunContentSessionResult(
                version,
                contentSessionOutcome,
                foregroundDurationInMs,
                additionalData,
                errorDetails,
                progressRecord);
    }

    private static void checkSize(@NonNull String name, @Nullable String value, int maxBytes) {
        if (value == null) return;
        int size = ContentSessionLimits.utf8SizeInBytes(value);
        if (size > maxBytes)
            throw new IllegalArgumentException(
                    name + " is " + size + " bytes, over the limit of " + maxBytes + ".");
    }

    /**
     * Creates the intent to pass to {@link Activity#setResult(int, Intent)} with {@link
     * Activity#RESULT_OK}.
     *
     * @return An intent with every value as an extra. Values that are null are left out.
     */
    @NonNull
    public Intent toIntent() {
        Intent intent =
                new Intent()
                        .putExtra(VERSION_EXTRA, version)
                        .putExtra(OUTCOME_EXTRA, contentSessionOutcome.name())
                        .putExtra(FOREGROUND_DURATION_EXTRA, foregroundDurationInMs);
        if (additionalData != null) intent.putExtra(ADDITIONAL_DATA_EXTRA, additionalData);
        if (errorDetails != null) intent.putExtra(ERROR_DETAILS_EXTRA, errorDetails);
        if (progressRecord != null) intent.putExtra(PROGRESS_RECORD_EXTRA, progressRecord);
        return intent;
    }

    /**
     * Reads a result strictly, for tests and simple uses. The school app reads results with the
     * lenient {@code com.eidu.integration.host.ContentSessionResultReader} instead, which keeps
     * what it can from a result that breaks the spec.
     *
     * @param intent The result intent.
     * @return The result.
     * @throws IllegalArgumentException If a required value is missing, a value has the wrong type,
     *     the outcome isn't one this version knows, the foreground time is negative, or a value is
     *     over its limit.
     */
    @NonNull
    public static RunContentSessionResult fromIntent(@NonNull Intent intent) {
        Bundle extras = intent.getExtras();

        Object version = BundleValues.get(extras, VERSION_EXTRA);
        if (!(version instanceof Integer))
            throw new IllegalArgumentException(
                    "Invalid result intent: " + VERSION_EXTRA + " must be an int, got " + version);

        Object outcomeName = BundleValues.get(extras, OUTCOME_EXTRA);
        ContentSessionOutcome outcome =
                outcomeName instanceof String
                        ? ContentSessionOutcome.fromName((String) outcomeName)
                        : null;
        if (outcome == null)
            throw new IllegalArgumentException(
                    "Invalid result intent: "
                            + OUTCOME_EXTRA
                            + " must be one of the ContentSessionOutcome names, got "
                            + outcomeName);

        Object foregroundDuration = BundleValues.get(extras, FOREGROUND_DURATION_EXTRA);
        if (!(foregroundDuration instanceof Long) || (Long) foregroundDuration < 0)
            throw new IllegalArgumentException(
                    "Invalid result intent: "
                            + FOREGROUND_DURATION_EXTRA
                            + " must be a long of at least 0, got "
                            + foregroundDuration);

        String additionalData = optionalString(extras, ADDITIONAL_DATA_EXTRA);
        String errorDetails = optionalString(extras, ERROR_DETAILS_EXTRA);
        String progressRecord = optionalString(extras, PROGRESS_RECORD_EXTRA);
        checkSize(ERROR_DETAILS_EXTRA, errorDetails, ContentSessionLimits.MAX_ERROR_DETAILS_BYTES);

        return new RunContentSessionResult(
                        (Integer) version, outcome, (Long) foregroundDuration, null, null, null)
                .withAdditionalData(additionalData)
                .withErrorDetails(errorDetails)
                .withProgressRecord(progressRecord);
    }

    @Nullable
    private static String optionalString(@Nullable Bundle extras, @NonNull String key) {
        Object value = BundleValues.get(extras, key);
        if (value == null || value instanceof String) return (String) value;
        throw new IllegalArgumentException(
                "Invalid result intent: "
                        + key
                        + " must be a String, but is a "
                        + value.getClass().getSimpleName()
                        + ".");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RunContentSessionResult that = (RunContentSessionResult) o;
        return version == that.version
                && foregroundDurationInMs == that.foregroundDurationInMs
                && contentSessionOutcome == that.contentSessionOutcome
                && Objects.equals(additionalData, that.additionalData)
                && Objects.equals(errorDetails, that.errorDetails)
                && Objects.equals(progressRecord, that.progressRecord);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                version,
                contentSessionOutcome,
                foregroundDurationInMs,
                additionalData,
                errorDetails,
                progressRecord);
    }

    @NonNull
    @Override
    public String toString() {
        return "RunContentSessionResult{version="
                + version
                + ", contentSessionOutcome="
                + contentSessionOutcome
                + ", foregroundDurationInMs="
                + foregroundDurationInMs
                + ", additionalData="
                + sizeOrNull(additionalData)
                + ", errorDetails="
                + sizeOrNull(errorDetails)
                + ", progressRecord="
                + sizeOrNull(progressRecord)
                + "}";
    }

    @NonNull
    private static String sizeOrNull(@Nullable String value) {
        return value == null ? "null" : ContentSessionLimits.utf8SizeInBytes(value) + " bytes";
    }
}
