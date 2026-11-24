package com.eidu.contentsession.testtool;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Level;
import com.eidu.contentsession.testtool.fake.FakeSessionActivity;
import com.eidu.contentsession.testtool.fake.FakeSessionActivity.Case;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import java.util.Collections;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Launches the debug build's fake session app with each broken result, through a real activity
 * result, and checks that the test tool reports the right finding.
 */
@RunWith(AndroidJUnit4.class)
public class ResultFindingsTest {

    /** The time from launch to result the tests pass to the reader: 2 minutes. */
    private static final long WALL_CLOCK_MS = 120_000;

    private static final long REMAINING_MS = 60_000;

    @Test
    public void correctResultHasNoFindings() {
        LaunchRecord launch = run(Case.CORRECT);

        assertTrue(launch.findings.toString(), launch.findings.isEmpty());
        assertEquals("Abort", launch.keptOutcome);
        assertEquals(1_000, launch.keptForegroundMs);
        assertEquals("{\"v\":1,\"lesson\":2}", launch.keptProgressRecord);
        assertEquals(Integer.valueOf(1), launch.resultVersion);
        assertTrue(launch.passed.contains(Check.RESULT_RETURNED));
        assertTrue(launch.passed.contains(Check.NOT_OVER_TIME));
        assertTrue(launch.passed.contains(Check.PROGRESS_RECORD_SIZE));
        assertEquals("Long", launch.rawExtras.get("foregroundDurationInMs").type);
    }

    @Test
    public void notResultOk() {
        assertOnly(run(Case.NOT_RESULT_OK), Check.RESULT_RETURNED, Level.Error);
    }

    @Test
    public void noResultIntent() {
        LaunchRecord launch = run(Case.NO_RESULT_INTENT);
        assertOnly(launch, Check.RESULT_RETURNED, Level.Error);
        assertFalse(launch.hadResultIntent);
    }

    @Test
    public void missingOutcome() {
        assertOnly(run(Case.MISSING_OUTCOME), Check.OUTCOME_VALID, Level.Error);
    }

    @Test
    public void unknownOutcome() {
        LaunchRecord launch = run(Case.UNKNOWN_OUTCOME);
        assertHas(launch, Check.OUTCOME_VALID, Level.Error);
        assertEquals("Finished", launch.outcomeAsReceived);
        assertEquals("Error", launch.keptOutcome);
    }

    @Test
    public void intForegroundDuration() {
        LaunchRecord launch = run(Case.INT_FOREGROUND_DURATION);
        assertOnly(launch, Check.FOREGROUND_DURATION_VALID, Level.Error);
        assertEquals("Integer", launch.rawExtras.get("foregroundDurationInMs").type);
    }

    @Test
    public void foregroundOverWallClock() {
        LaunchRecord launch = run(Case.FOREGROUND_OVER_WALL_CLOCK);
        assertHas(launch, Check.FOREGROUND_WITHIN_WALL_CLOCK, Level.Error);
        assertEquals(WALL_CLOCK_MS, launch.keptForegroundMs);
    }

    @Test
    public void additionalDataNotAString() {
        assertOnly(run(Case.ADDITIONAL_DATA_NOT_A_STRING), Check.VALUES_ARE_STRINGS, Level.Error);
    }

    @Test
    public void additionalDataTooLarge() {
        LaunchRecord launch = run(Case.ADDITIONAL_DATA_TOO_LARGE);
        assertOnly(launch, Check.VALUES_WITHIN_LIMITS, Level.Error);
        assertEquals(null, launch.keptAdditionalData);
        assertEquals(33_000, launch.rawExtras.get("additionalData").utf8Bytes);
    }

    @Test
    public void additionalDataNotJson() {
        assertOnly(
                run(Case.ADDITIONAL_DATA_NOT_JSON),
                Check.ADDITIONAL_DATA_IS_JSON_OBJECT,
                Level.Warning);
    }

    @Test
    public void errorWithoutDetails() {
        assertOnly(run(Case.ERROR_WITHOUT_DETAILS), Check.ERROR_HAS_DETAILS, Level.Warning);
    }

    @Test
    public void progressRecordTooLarge() {
        LaunchRecord launch = run(Case.PROGRESS_RECORD_TOO_LARGE);
        assertOnly(launch, Check.VALUES_WITHIN_LIMITS, Level.Error);
        assertEquals(null, launch.keptProgressRecord);
    }

    @Test
    public void progressRecordNearLimit() {
        LaunchRecord launch = run(Case.PROGRESS_RECORD_NEAR_LIMIT);
        assertOnly(launch, Check.PROGRESS_RECORD_SIZE, Level.NearLimit);
        assertTrue(launch.findings.get(0).message.contains("1,536 of 2,048 bytes"));
    }

    @Test
    public void additionalDataNearLimit() {
        assertOnly(
                run(Case.ADDITIONAL_DATA_NEAR_LIMIT), Check.ADDITIONAL_DATA_SIZE, Level.NearLimit);
    }

    @Test
    public void timeUpFarFromTheRemainingTime() {
        assertOnly(run(Case.TIME_UP_FAR_FROM_REMAINING), Check.TIME_UP_ON_TIME, Level.Warning);
    }

    @Test
    public void refusedLaunchIsAnError() {
        LaunchRecord launch = prepare();
        Launches.failToStart(launch, new SecurityException("Permission Denial"));

        assertOnly(launch, Check.LAUNCH_STARTED, Level.Error);
        assertFalse(launch.returned);
    }

    // Helpers.

    private static LaunchRecord prepare() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        return Launches.prepare(
                context.getPackageName(),
                FakeSessionActivity.class.getName(),
                "Fake",
                "learner-1",
                "Learner 1",
                "Device A",
                REMAINING_MS,
                30_000,
                "Grade2",
                Collections.singletonList("{\"v\":1,\"lesson\":1}"));
    }

    /** Launches the fake app with a real request, as the App screen does, and reads its result. */
    private static LaunchRecord run(Case fakeCase) {
        LaunchRecord launch = prepare();
        Intent intent =
                Launches.intent(launch).putExtra(FakeSessionActivity.EXTRA_CASE, fakeCase.name());
        try (ActivityScenario<FakeSessionActivity> scenario =
                ActivityScenario.launchActivityForResult(intent)) {
            Instrumentation.ActivityResult result = scenario.getResult();
            launch.launchedAtElapsed = 0;
            Launches.complete(
                    launch, result.getResultCode(), result.getResultData(), WALL_CLOCK_MS);
        }
        return launch;
    }

    private static void assertOnly(LaunchRecord launch, Check check, Level level) {
        assertEquals(launch.findings.toString(), 1, launch.findings.size());
        assertHas(launch, check, level);
    }

    private static void assertHas(LaunchRecord launch, Check check, Level level) {
        for (Finding finding : launch.findings)
            if (finding.check == check && finding.level == level) return;
        throw new AssertionError("Expected " + level + " " + check + " in " + launch.findings);
    }
}
