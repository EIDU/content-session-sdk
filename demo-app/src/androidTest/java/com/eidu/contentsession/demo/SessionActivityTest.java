package com.eidu.contentsession.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.LearningScopes;
import com.eidu.integration.RunContentSessionRequest;
import com.eidu.integration.RunContentSessionResult;
import com.eidu.integration.host.ContentSessionResultReader;
import com.eidu.integration.host.ContentSessionResultReport;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Launches the session activity the way the school app does and reads every result with the same
 * {@link ContentSessionResultReader} the school app and the test tool use: a correct demo app
 * produces no problems at all.
 */
@RunWith(AndroidJUnit4.class)
public class SessionActivityTest {

    private static final long MINUTE = 60_000;

    @Test
    public void backEndsTheSessionWithAbort() {
        RunContentSessionResult result =
                run(launch("PP1", 30 * MINUTE, 2 * MINUTE), scenario -> pressBack(scenario));
        assertEquals(ContentSessionOutcome.Abort, result.contentSessionOutcome);
    }

    @Test
    public void theExitControlEndsTheSessionWithAbort() {
        RunContentSessionResult result =
                run(launch("PP1", 30 * MINUTE, 2 * MINUTE), scenario -> click(scenario, "exit"));
        assertEquals(ContentSessionOutcome.Abort, result.contentSessionOutcome);
    }

    @Test
    public void aNewLearnerInGrade2StartsAtLesson3() throws Exception {
        RunContentSessionResult result =
                run(launch("Grade2", 30 * MINUTE, 2 * MINUTE), scenario -> pressBack(scenario));
        assertEquals("{\"v\":1,\"resets\":0,\"lesson\":3}", result.progressRecord);
        JSONObject data = new JSONObject(result.additionalData);
        assertEquals(3, data.getInt("lessonAtStart"));
        assertEquals("Grade2", data.getString("grade"));
    }

    @Test
    public void recordsFromSeveralDevicesAreCombined() {
        RunContentSessionResult result =
                run(
                        launch(
                                "PP2",
                                30 * MINUTE,
                                2 * MINUTE,
                                "{\"v\":1,\"resets\":0,\"lesson\":5}",
                                "{\"v\":1,\"resets\":1,\"lesson\":2}",
                                "not a record",
                                "{\"v\":1,\"resets\":0,\"lesson\":6}"),
                        scenario -> pressBack(scenario));
        assertEquals("{\"v\":1,\"resets\":1,\"lesson\":2}", result.progressRecord);
    }

    @Test
    public void passingLesson6EndsTheSessionWithContentComplete() throws Exception {
        RunContentSessionResult result =
                run(
                        launch(
                                "Grade2",
                                5 * MINUTE,
                                2 * MINUTE,
                                "{\"v\":1,\"resets\":0,\"lesson\":6}"),
                        scenario -> {
                            click(scenario, "play");
                            for (int i = 0; i < 5; i++) {
                                Question question = waitForQuestion(scenario);
                                click(scenario, "answer" + question.correctIndex);
                            }
                        });
        assertEquals(ContentSessionOutcome.ContentComplete, result.contentSessionOutcome);
        assertEquals("{\"v\":1,\"resets\":0,\"lesson\":7}", result.progressRecord);
        JSONObject round =
                new JSONObject(result.additionalData).getJSONArray("activities").getJSONObject(0);
        assertEquals("lesson-6", round.getString("id"));
        assertEquals("Passed", round.getString("outcome"));
        assertEquals(5, round.getInt("correct"));
        assertEquals(10, round.getJSONArray("events").length());
    }

    @Test
    public void theSessionEndsWithTimeUpWhenTheTimeIsUsed() {
        RunContentSessionResult result = run(launch("PP1", 2_000, 2 * MINUTE), scenario -> {});
        assertEquals(ContentSessionOutcome.TimeUp, result.contentSessionOutcome);
        assertTrue(result.foregroundDurationInMs >= 2_000);
        assertTrue(result.foregroundDurationInMs < 3_000);
    }

    @Test
    public void theSessionEndsWithTimeoutInactivityWithoutATouch() {
        RunContentSessionResult result = run(launch("PP1", 30 * MINUTE, 1_500), scenario -> {});
        assertEquals(ContentSessionOutcome.TimeoutInactivity, result.contentSessionOutcome);
    }

    @Test
    public void aRoundCutShortIsInterrupted() throws Exception {
        RunContentSessionResult result =
                run(launch("PP1", 3_000, 2 * MINUTE), scenario -> click(scenario, "play"));
        assertEquals(ContentSessionOutcome.TimeUp, result.contentSessionOutcome);
        JSONObject round =
                new JSONObject(result.additionalData).getJSONArray("activities").getJSONObject(0);
        assertEquals("Interrupted", round.getString("outcome"));
    }

    @Test
    public void lessonFilesThatCantBeLoadedEndTheSessionWithError() {
        RunContentSessionResult result =
                run(
                        launch("PP1", 30 * MINUTE, 2 * MINUTE),
                        scenario -> {
                            scenario.onActivity(SessionActivity::simulateProblemInNextLesson);
                            click(scenario, "play");
                        });
        assertEquals(ContentSessionOutcome.Error, result.contentSessionOutcome);
        assertNotNull(result.errorDetails);
        assertTrue(result.errorDetails.contains(LessonAssets.MISSING_PICTURE));
        assertEquals("{\"v\":1,\"resets\":0,\"lesson\":1}", result.progressRecord);
    }

    @Test
    public void anUnreadableLaunchEndsWithError() {
        Intent broken =
                new Intent(RunContentSessionRequest.ACTION)
                        .setClassName(packageName(), SessionActivity.class.getName())
                        .putExtra(RunContentSessionRequest.VERSION_EXTRA, 1);
        RunContentSessionResult result = run(broken, scenario -> {});
        assertEquals(ContentSessionOutcome.Error, result.contentSessionOutcome);
        assertNotNull(result.errorDetails);
        assertEquals(0, result.foregroundDurationInMs);
    }

    // --- Helpers ---------------------------------------------------------------------------------

    private interface Steps {
        void run(ActivityScenario<SessionActivity> scenario) throws Exception;
    }

    /**
     * Launches the session, runs the steps, waits for the result, and reads it as the school app
     * does. Fails on any problem the reader finds.
     */
    private static RunContentSessionResult run(Intent intent, Steps steps) {
        long launchedAt = SystemClock.elapsedRealtime();
        try (ActivityScenario<SessionActivity> scenario =
                ActivityScenario.launchActivityForResult(intent)) {
            steps.run(scenario);
            Instrumentation.ActivityResult activityResult = scenario.getResult();
            long wallClock = SystemClock.elapsedRealtime() - launchedAt;
            ContentSessionResultReport report =
                    ContentSessionResultReader.read(
                            activityResult.getResultCode(),
                            activityResult.getResultData(),
                            wallClock);
            assertEquals(Collections.emptyList(), report.problems);
            return report.result;
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private static Intent launch(
            String grade, long remainingMs, long inactivityMs, String... records) {
        return RunContentSessionRequest.of(
                        UUID.randomUUID().toString(),
                        remainingMs,
                        inactivityMs,
                        LearningScopes.of(grade),
                        Arrays.asList(records))
                .toIntent(packageName(), SessionActivity.class.getName());
    }

    private static String packageName() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext().getPackageName();
    }

    @SuppressWarnings("deprecation") // The demo app handles back through onBackPressed.
    private static void pressBack(ActivityScenario<SessionActivity> scenario) {
        scenario.onActivity(SessionActivity::onBackPressed);
    }

    private static void click(ActivityScenario<SessionActivity> scenario, String tag) {
        scenario.onActivity(
                activity -> {
                    View view = activity.getWindow().getDecorView().findViewWithTag(tag);
                    assertNotNull("No view tagged " + tag, view);
                    view.performClick();
                });
    }

    private static Question waitForQuestion(ActivityScenario<SessionActivity> scenario)
            throws InterruptedException {
        AtomicReference<Question> question = new AtomicReference<>();
        long deadline = SystemClock.elapsedRealtime() + 10_000;
        while (SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity(activity -> question.set(activity.currentQuestion()));
            if (question.get() != null) return question.get();
            Thread.sleep(50);
        }
        fail("No question within 10 seconds");
        return null;
    }
}
