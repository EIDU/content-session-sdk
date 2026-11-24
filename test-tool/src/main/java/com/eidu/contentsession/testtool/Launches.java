package com.eidu.contentsession.testtool;

import android.content.Intent;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Evaluation;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.ResultChecks;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.RawExtra;
import com.eidu.integration.ContentSessionLimits;
import com.eidu.integration.LearningScopes;
import com.eidu.integration.RunContentSessionRequest;
import com.eidu.integration.RunContentSessionResult;
import com.eidu.integration.host.ContentSessionProblem;
import com.eidu.integration.host.ContentSessionResultReader;
import com.eidu.integration.host.ContentSessionResultReport;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Builds a launch the way the school app does, and evaluates what comes back. */
public final class Launches {

    /** Raw values longer than this are shortened in the stored launch, to keep the file small. */
    static final int MAX_RAW_TEXT_CHARS = 40_000;

    private Launches() {}

    /** A new launch record with a fresh {@code contentSessionId}, not yet started. */
    @NonNull
    public static LaunchRecord prepare(
            @NonNull String packageName,
            @NonNull String activityName,
            @NonNull String appLabel,
            @NonNull String learnerId,
            @NonNull String learnerName,
            @NonNull String deviceName,
            long remainingMs,
            long inactivityMs,
            @Nullable String grade,
            @NonNull List<String> records) {
        LaunchRecord launch = new LaunchRecord();
        launch.id = UUID.randomUUID().toString();
        launch.contentSessionId = UUID.randomUUID().toString();
        launch.packageName = packageName;
        launch.activityName = activityName;
        launch.appLabel = appLabel;
        launch.learnerId = learnerId;
        launch.learnerName = learnerName;
        launch.deviceName = deviceName;
        launch.remainingMs = remainingMs;
        launch.inactivityMs = inactivityMs;
        launch.grade = grade;
        launch.recordsSent = new ArrayList<>(records);
        launch.launchedAtWallClock = System.currentTimeMillis();
        return launch;
    }

    /** The launch intent, built with the library exactly as the school app builds it. */
    @NonNull
    public static Intent intent(@NonNull LaunchRecord launch) {
        return RunContentSessionRequest.of(
                        launch.contentSessionId,
                        launch.remainingMs,
                        launch.inactivityMs,
                        LearningScopes.of(launch.grade),
                        launch.recordsSent)
                .toIntent(launch.packageName, launch.activityName);
    }

    /** Records that Android refused to start the app. */
    public static void failToStart(@NonNull LaunchRecord launch, @NonNull Exception e) {
        launch.launchError = e.toString();
        launch.findings.add(
                Finding.of(
                        Check.LAUNCH_STARTED,
                        "Android refused to start "
                                + launch.activityName
                                + ": "
                                + e.getMessage()
                                + ". The school app couldn't open the app either."));
    }

    /**
     * Reads a result with the library's {@code ContentSessionResultReader}, as the school app does,
     * runs the test tool's own checks, and fills in the launch record.
     */
    public static void complete(
            @NonNull LaunchRecord launch,
            int resultCode,
            @Nullable Intent data,
            long returnedAtElapsed) {
        launch.returned = true;
        launch.returnedAtElapsed = returnedAtElapsed;
        launch.resultCode = resultCode;
        launch.hadResultIntent = data != null;
        launch.rawExtras.clear();
        Bundle extras = data == null ? null : data.getExtras();
        if (extras != null) {
            try {
                for (String key : extras.keySet()) launch.rawExtras.put(key, raw(extras, key));
            } catch (RuntimeException e) {
                // For example a Parcelable class the test tool doesn't have.
                launch.rawExtras.put(
                        "(unreadable extras)", new RawExtra("error", e.toString(), -1));
            }
        }

        ContentSessionResultReport report =
                ContentSessionResultReader.read(resultCode, data, launch.wallClockMs());
        RunContentSessionResult kept = report.result;
        launch.keptOutcome = kept.contentSessionOutcome.name();
        launch.keptForegroundMs = kept.foregroundDurationInMs;
        launch.keptAdditionalData = kept.additionalData;
        launch.keptErrorDetails = kept.errorDetails;
        launch.keptProgressRecord = kept.progressRecord;
        launch.resultVersion = report.resultVersion;
        launch.outcomeAsReceived = report.outcomeAsReceived;

        List<ResultChecks.ReaderProblem> problems = new ArrayList<>();
        for (ContentSessionProblem problem : report.problems)
            problems.add(
                    new ResultChecks.ReaderProblem(
                            problem.code, problem.severity, problem.message));
        Evaluation evaluation =
                ResultChecks.check(
                        new ResultChecks.Inputs(
                                launch.remainingMs,
                                launch.inactivityMs,
                                problems,
                                kept.contentSessionOutcome,
                                kept.foregroundDurationInMs,
                                kept.additionalData,
                                kept.progressRecord));
        launch.findings = new ArrayList<>(evaluation.findings);
        launch.passed = new ArrayList<>(evaluation.passed);
    }

    @NonNull
    @SuppressWarnings("deprecation") // Bundle.get is the only way to read a value of unknown type.
    private static RawExtra raw(@NonNull Bundle extras, @NonNull String key) {
        Object value;
        try {
            value = extras.get(key);
        } catch (RuntimeException e) {
            return new RawExtra("unreadable", e.toString(), -1);
        }
        if (value == null) return new RawExtra("null", "null", -1);
        String type = value.getClass().getSimpleName();
        String text = String.valueOf(value);
        int size =
                value instanceof String ? ContentSessionLimits.utf8SizeInBytes((String) value) : -1;
        if (text.length() > MAX_RAW_TEXT_CHARS)
            text = text.substring(0, MAX_RAW_TEXT_CHARS) + "… (shortened by the test tool)";
        return new RawExtra(type, text, size);
    }
}
