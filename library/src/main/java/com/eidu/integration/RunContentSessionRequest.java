package com.eidu.integration;

import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The launch of a content session: the school app hands one learner to your app for up to {@link
 * #remainingForegroundTimeInMs} of foreground time, and your app chooses what the learner does.
 *
 * <p>Your app declares exactly one activity with an intent filter for {@link #ACTION}. In that
 * activity, read the launch with {@link #fromIntent(Intent)}. When the content session ends, return
 * a {@link RunContentSessionResult}.
 *
 * <p>To test your app without the school app, create a request with {@link #of} and launch your
 * activity with {@link #toIntent(String, String)}.
 */
public final class RunContentSessionRequest {

    /** The intent action of a content session launch. */
    public static final String ACTION = "com.eidu.integration.LAUNCH_CONTENT_SESSION";

    /** The version of the launch contract this library writes. */
    public static final int VERSION = 1;

    /** Intent extra holding {@link #version}, an {@code int}. */
    public static final String VERSION_EXTRA = "version";

    /** Intent extra holding {@link #contentSessionId}, a {@code String}. */
    public static final String CONTENT_SESSION_ID_EXTRA = "contentSessionId";

    /** Intent extra holding {@link #remainingForegroundTimeInMs}, a {@code long}. */
    public static final String REMAINING_FOREGROUND_TIME_EXTRA = "remainingForegroundTimeInMs";

    /** Intent extra holding {@link #inactivityTimeoutInMs}, a {@code long}. */
    public static final String INACTIVITY_TIMEOUT_EXTRA = "inactivityTimeoutInMs";

    /** Intent extra holding {@link #learningScopes}, a {@code Bundle} of {@code String}s. */
    public static final String LEARNING_SCOPES_EXTRA = "learningScopes";

    /** Intent extra holding {@link #progressRecords}, a {@code String[]}. */
    public static final String PROGRESS_RECORDS_EXTRA = "progressRecords";

    /**
     * The version of the launch contract the school app used. Starts at 1. A higher version only
     * adds values, which this library ignores.
     */
    public final int version;

    /**
     * A new ID (a UUID) for each launch. Use it to label anything your app reports about this
     * content session, so it can be matched with the school app's data.
     */
    @NonNull public final String contentSessionId;

    /**
     * How much foreground time the learner has left in their session. When it has been used up, end
     * the content session with {@link ContentSessionOutcome#TimeUp}. Normally 30 minutes, but the
     * school app can pass any value, so always honour it.
     */
    public final long remainingForegroundTimeInMs;

    /**
     * After this much foreground time without any touch, end the content session with {@link
     * ContentSessionOutcome#TimeoutInactivity}. Typically 2 minutes.
     */
    public final long inactivityTimeoutInMs;

    /** What to offer the learner, such as their grade. */
    @NonNull public final LearningScopes learningScopes;

    /**
     * The learner's most recent progress records for your app, oldest first. Empty for a new
     * learner, and records written on another device may arrive late, so your app must work without
     * them. At most {@link ContentSessionLimits#MAX_PROGRESS_RECORDS}. Unmodifiable.
     */
    @NonNull public final List<String> progressRecords;

    private RunContentSessionRequest(
            int version,
            @NonNull String contentSessionId,
            long remainingForegroundTimeInMs,
            long inactivityTimeoutInMs,
            @NonNull LearningScopes learningScopes,
            @NonNull List<String> progressRecords) {
        this.version = version;
        this.contentSessionId = contentSessionId;
        this.remainingForegroundTimeInMs = remainingForegroundTimeInMs;
        this.inactivityTimeoutInMs = inactivityTimeoutInMs;
        this.learningScopes = learningScopes;
        this.progressRecords = Collections.unmodifiableList(new ArrayList<>(progressRecords));
    }

    /**
     * Creates a request, as the school app does. Use it to test your app.
     *
     * @param contentSessionId <b>Required</b>, see {@link #contentSessionId}. Must not be empty.
     * @param remainingForegroundTimeInMs <b>Required</b>, see {@link #remainingForegroundTimeInMs}.
     *     Must not be negative.
     * @param inactivityTimeoutInMs <b>Required</b>, see {@link #inactivityTimeoutInMs}. Must not be
     *     negative.
     * @param learningScopes <b>Required</b>, see {@link #learningScopes}.
     * @param progressRecords <b>Required</b>, may be empty, see {@link #progressRecords}. At most
     *     {@link ContentSessionLimits#MAX_PROGRESS_RECORDS} records, each at most {@link
     *     ContentSessionLimits#MAX_PROGRESS_RECORD_BYTES}.
     * @return The new instance.
     * @throws IllegalArgumentException If a value breaks the rules above.
     */
    @NonNull
    public static RunContentSessionRequest of(
            @NonNull String contentSessionId,
            long remainingForegroundTimeInMs,
            long inactivityTimeoutInMs,
            @NonNull LearningScopes learningScopes,
            @NonNull List<String> progressRecords) {
        Objects.requireNonNull(contentSessionId, "contentSessionId must not be null.");
        Objects.requireNonNull(learningScopes, "learningScopes must not be null.");
        Objects.requireNonNull(progressRecords, "progressRecords must not be null.");
        if (contentSessionId.isEmpty())
            throw new IllegalArgumentException("contentSessionId must not be empty.");
        if (remainingForegroundTimeInMs < 0)
            throw new IllegalArgumentException(
                    "remainingForegroundTimeInMs must not be negative: "
                            + remainingForegroundTimeInMs);
        if (inactivityTimeoutInMs < 0)
            throw new IllegalArgumentException(
                    "inactivityTimeoutInMs must not be negative: " + inactivityTimeoutInMs);
        if (progressRecords.size() > ContentSessionLimits.MAX_PROGRESS_RECORDS)
            throw new IllegalArgumentException(
                    "At most "
                            + ContentSessionLimits.MAX_PROGRESS_RECORDS
                            + " progress records are allowed, got "
                            + progressRecords.size()
                            + ".");
        for (int i = 0; i < progressRecords.size(); i++) {
            String record = progressRecords.get(i);
            if (record == null)
                throw new IllegalArgumentException("Progress record " + i + " is null.");
            int size = ContentSessionLimits.utf8SizeInBytes(record);
            if (size > ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES)
                throw new IllegalArgumentException(
                        "Progress record "
                                + i
                                + " is "
                                + size
                                + " bytes, over the limit of "
                                + ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES
                                + ".");
        }
        return new RunContentSessionRequest(
                VERSION,
                contentSessionId,
                remainingForegroundTimeInMs,
                inactivityTimeoutInMs,
                learningScopes,
                progressRecords);
    }

    /**
     * Reads a content session launch from the intent that started your activity.
     *
     * <p>Values this version of the library doesn't know are ignored, so a newer school app can
     * launch an app built with an older library.
     *
     * @param intent The intent that started your activity, from {@code getIntent()}.
     * @return The request, or null if the intent's action isn't {@link #ACTION}.
     * @throws IllegalArgumentException If a required value is missing or has the wrong type.
     */
    @Nullable
    public static RunContentSessionRequest fromIntent(@NonNull Intent intent) {
        if (!ACTION.equals(intent.getAction())) return null;
        Bundle extras = intent.getExtras();

        Integer version = required(extras, VERSION_EXTRA, Integer.class, "int");
        String contentSessionId =
                required(extras, CONTENT_SESSION_ID_EXTRA, String.class, "String");
        Long remainingForegroundTimeInMs =
                required(extras, REMAINING_FOREGROUND_TIME_EXTRA, Long.class, "long");
        Long inactivityTimeoutInMs = required(extras, INACTIVITY_TIMEOUT_EXTRA, Long.class, "long");
        Bundle learningScopes = required(extras, LEARNING_SCOPES_EXTRA, Bundle.class, "Bundle");
        String[] progressRecords =
                required(extras, PROGRESS_RECORDS_EXTRA, String[].class, "String[]");

        for (int i = 0; i < progressRecords.length; i++)
            if (progressRecords[i] == null)
                throw new IllegalArgumentException(
                        "Invalid launch intent: progress record " + i + " is null.");

        return new RunContentSessionRequest(
                version,
                contentSessionId,
                remainingForegroundTimeInMs,
                inactivityTimeoutInMs,
                LearningScopes.fromBundle(learningScopes),
                Arrays.asList(progressRecords));
    }

    @NonNull
    private static <T> T required(
            @Nullable Bundle extras, @NonNull String key, @NonNull Class<T> type, String typeName) {
        Object value = BundleValues.get(extras, key);
        if (value == null)
            throw new IllegalArgumentException(
                    "Invalid launch intent: the required extra " + key + " is missing.");
        if (!type.isInstance(value))
            throw new IllegalArgumentException(
                    "Invalid launch intent: the extra "
                            + key
                            + " must be a "
                            + typeName
                            + ", but is a "
                            + value.getClass().getSimpleName()
                            + ".");
        return type.cast(value);
    }

    /**
     * Creates the intent that launches this content session in an app.
     *
     * @param packageName The app's package name.
     * @param className The fully qualified class name of the app's session activity.
     * @return An explicit intent with action {@link #ACTION} and every value as an extra.
     */
    @NonNull
    public Intent toIntent(@NonNull String packageName, @NonNull String className) {
        return new Intent(ACTION)
                .setComponent(new ComponentName(packageName, className))
                .putExtra(VERSION_EXTRA, version)
                .putExtra(CONTENT_SESSION_ID_EXTRA, contentSessionId)
                .putExtra(REMAINING_FOREGROUND_TIME_EXTRA, remainingForegroundTimeInMs)
                .putExtra(INACTIVITY_TIMEOUT_EXTRA, inactivityTimeoutInMs)
                .putExtra(LEARNING_SCOPES_EXTRA, learningScopes.toBundle())
                .putExtra(PROGRESS_RECORDS_EXTRA, progressRecords.toArray(new String[0]));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RunContentSessionRequest that = (RunContentSessionRequest) o;
        return version == that.version
                && remainingForegroundTimeInMs == that.remainingForegroundTimeInMs
                && inactivityTimeoutInMs == that.inactivityTimeoutInMs
                && contentSessionId.equals(that.contentSessionId)
                && learningScopes.equals(that.learningScopes)
                && progressRecords.equals(that.progressRecords);
    }

    @Override
    public int hashCode() {
        return Objects.hash(
                version,
                contentSessionId,
                remainingForegroundTimeInMs,
                inactivityTimeoutInMs,
                learningScopes,
                progressRecords);
    }

    @NonNull
    @Override
    public String toString() {
        return "RunContentSessionRequest{version="
                + version
                + ", contentSessionId="
                + contentSessionId
                + ", remainingForegroundTimeInMs="
                + remainingForegroundTimeInMs
                + ", inactivityTimeoutInMs="
                + inactivityTimeoutInMs
                + ", learningScopes="
                + learningScopes
                + ", progressRecords="
                + progressRecords.size()
                + "}";
    }
}
