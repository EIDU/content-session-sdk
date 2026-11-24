package com.eidu.integration.host;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.eidu.integration.ContentSessionLimits;
import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.RunContentSessionResult;
import com.eidu.integration.host.ContentSessionProblem.Code;
import com.eidu.integration.host.ContentSessionProblem.Severity;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class ContentSessionResultReaderTest {

    private static final long WALL_CLOCK = 1_800_000;

    private static final RunContentSessionResult VALID =
            RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 1_790_000)
                    .withAdditionalData("{\"activities\":[]}")
                    .withProgressRecord("{\"v\":1}");

    private static String ofSize(int bytes) {
        StringBuilder builder = new StringBuilder(bytes);
        for (int i = 0; i < bytes; i++) builder.append('x');
        return builder.toString();
    }

    private static ContentSessionResultReport read(Intent data) {
        return ContentSessionResultReader.read(Activity.RESULT_OK, data, WALL_CLOCK);
    }

    private static List<Code> codes(ContentSessionResultReport report) {
        List<Code> codes = new ArrayList<>();
        for (ContentSessionProblem problem : report.problems) codes.add(problem.code);
        return codes;
    }

    private static void assertOnlyProblem(
            ContentSessionResultReport report, Code code, Severity severity) {
        assertEquals(report.problems.toString(), 1, report.problems.size());
        assertEquals(code, report.problems.get(0).code);
        assertEquals(severity, report.problems.get(0).severity);
        assertEquals(severity == Severity.Error, report.hasErrors());
    }

    private static void assertErrorWithWallClock(ContentSessionResultReport report) {
        assertEquals(ContentSessionOutcome.Error, report.result.contentSessionOutcome);
        assertEquals(WALL_CLOCK, report.result.foregroundDurationInMs);
        assertTrue(report.hasErrors());
    }

    @Test
    public void keepsAValidResultAsItIs() {
        ContentSessionResultReport report = read(VALID.toIntent());
        assertEquals(VALID, report.result);
        assertEquals(Integer.valueOf(1), report.resultVersion);
        assertEquals("TimeUp", report.outcomeAsReceived);
        assertTrue(report.problems.isEmpty());
        assertFalse(report.hasErrors());
    }

    @Test
    public void notOkBecomesErrorWithWallClockTime() {
        ContentSessionResultReport report =
                ContentSessionResultReader.read(
                        Activity.RESULT_CANCELED, VALID.toIntent(), WALL_CLOCK);
        assertErrorWithWallClock(report);
        assertOnlyProblem(report, Code.ResultNotOk, Severity.Error);
    }

    @Test
    public void missingDataBecomesErrorWithWallClockTime() {
        ContentSessionResultReport report =
                ContentSessionResultReader.read(Activity.RESULT_OK, null, WALL_CLOCK);
        assertErrorWithWallClock(report);
        assertOnlyProblem(report, Code.NoResultData, Severity.Error);
    }

    @Test
    public void missingOrInvalidOutcomeBecomesErrorWithWallClockTime() {
        Intent missing = VALID.toIntent();
        missing.removeExtra(RunContentSessionResult.OUTCOME_EXTRA);
        ContentSessionResultReport report = read(missing);
        assertErrorWithWallClock(report);
        assertOnlyProblem(report, Code.InvalidOutcome, Severity.Error);

        report = read(VALID.toIntent().putExtra(RunContentSessionResult.OUTCOME_EXTRA, 3));
        assertErrorWithWallClock(report);
        assertNull(report.outcomeAsReceived);
    }

    @Test
    public void invalidForegroundDurationBecomesErrorWithWallClockTime() {
        for (Intent intent :
                new Intent[] {
                    VALID.toIntent().putExtra(RunContentSessionResult.FOREGROUND_DURATION_EXTRA, 5),
                    VALID.toIntent()
                            .putExtra(RunContentSessionResult.FOREGROUND_DURATION_EXTRA, -5L)
                }) {
            ContentSessionResultReport report = read(intent);
            assertErrorWithWallClock(report);
            assertOnlyProblem(report, Code.InvalidForegroundDuration, Severity.Error);
            assertEquals("TimeUp", report.outcomeAsReceived);
        }
    }

    @Test
    public void unknownOutcomeIsKeptRawAndRecordedAsError() {
        ContentSessionResultReport report =
                read(VALID.toIntent().putExtra(RunContentSessionResult.OUTCOME_EXTRA, "Paused"));
        assertEquals(ContentSessionOutcome.Error, report.result.contentSessionOutcome);
        assertEquals(1_790_000, report.result.foregroundDurationInMs);
        assertEquals("Paused", report.outcomeAsReceived);
        assertEquals(VALID.progressRecord, report.result.progressRecord);
        assertOnlyProblem(report, Code.UnknownOutcome, Severity.Error);
    }

    @Test
    public void capsForegroundTimeAtWallClockTime() {
        ContentSessionResultReport report =
                read(
                        VALID.toIntent()
                                .putExtra(
                                        RunContentSessionResult.FOREGROUND_DURATION_EXTRA,
                                        WALL_CLOCK + 1));
        assertEquals(WALL_CLOCK, report.result.foregroundDurationInMs);
        assertOnlyProblem(report, Code.ForegroundDurationOverWallClock, Severity.Error);
    }

    @Test
    public void warnsAboutAMissingVersion() {
        Intent intent = VALID.toIntent();
        intent.removeExtra(RunContentSessionResult.VERSION_EXTRA);
        ContentSessionResultReport report = read(intent);
        assertNull(report.resultVersion);
        assertEquals(VALID, report.result);
        assertOnlyProblem(report, Code.InvalidVersion, Severity.Warning);
    }

    @Test
    public void dropsAdditionalDataOverTheLimit() {
        ContentSessionResultReport report =
                read(
                        VALID.toIntent()
                                .putExtra(
                                        RunContentSessionResult.ADDITIONAL_DATA_EXTRA,
                                        ofSize(
                                                ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES
                                                        + 1)));
        assertNull(report.result.additionalData);
        assertEquals(VALID.progressRecord, report.result.progressRecord);
        assertOnlyProblem(report, Code.AdditionalDataTooLarge, Severity.Error);
    }

    @Test
    public void keepsAdditionalDataThatIsntAJsonObjectButWarns() {
        for (String data : new String[] {"[1,2]", "not json", "{\"a\":1} trailing", "\"text\""}) {
            ContentSessionResultReport report =
                    read(
                            VALID.toIntent()
                                    .putExtra(RunContentSessionResult.ADDITIONAL_DATA_EXTRA, data));
            assertEquals(data, report.result.additionalData);
            assertOnlyProblem(report, Code.AdditionalDataNotAJsonObject, Severity.Warning);
        }
    }

    @Test
    public void acceptsAJsonObjectWithSurroundingWhitespace() {
        ContentSessionResultReport report =
                read(
                        VALID.toIntent()
                                .putExtra(
                                        RunContentSessionResult.ADDITIONAL_DATA_EXTRA,
                                        "  {\"a\": [1, {\"b\": null}]}\n"));
        assertTrue(report.problems.isEmpty());
    }

    @Test
    public void dropsOptionalValuesOfTheWrongType() {
        ContentSessionResultReport report =
                read(
                        VALID.toIntent()
                                .putExtra(RunContentSessionResult.ADDITIONAL_DATA_EXTRA, 1)
                                .putExtra(RunContentSessionResult.ERROR_DETAILS_EXTRA, 2L)
                                .putExtra(RunContentSessionResult.PROGRESS_RECORD_EXTRA, true));
        assertNull(report.result.additionalData);
        assertNull(report.result.errorDetails);
        assertNull(report.result.progressRecord);
        List<Code> codes = codes(report);
        assertTrue(codes.contains(Code.AdditionalDataNotAString));
        assertTrue(codes.contains(Code.ErrorDetailsNotAString));
        assertTrue(codes.contains(Code.ProgressRecordNotAString));
        assertEquals(3, codes.size());
    }

    @Test
    public void warnsAboutErrorWithoutErrorDetails() {
        ContentSessionResultReport report =
                read(RunContentSessionResult.of(ContentSessionOutcome.Error, 10).toIntent());
        assertEquals(ContentSessionOutcome.Error, report.result.contentSessionOutcome);
        assertOnlyProblem(report, Code.ErrorDetailsMissing, Severity.Warning);
    }

    @Test
    public void keepsErrorWithErrorDetailsWithoutProblems() {
        ContentSessionResultReport report =
                read(
                        RunContentSessionResult.of(ContentSessionOutcome.Error, 10)
                                .withErrorDetails("java.lang.IllegalStateException")
                                .toIntent());
        assertTrue(report.problems.isEmpty());
    }

    @Test
    public void shortensErrorDetailsOverTheLimit() {
        ContentSessionResultReport report =
                read(
                        RunContentSessionResult.of(ContentSessionOutcome.Error, 10)
                                .toIntent()
                                .putExtra(
                                        RunContentSessionResult.ERROR_DETAILS_EXTRA,
                                        ofSize(ContentSessionLimits.MAX_ERROR_DETAILS_BYTES + 5)));
        assertEquals(
                ContentSessionLimits.MAX_ERROR_DETAILS_BYTES, report.result.errorDetails.length());
        assertOnlyProblem(report, Code.ErrorDetailsTooLarge, Severity.Error);
    }

    @Test
    public void dropsAProgressRecordOverTheLimitAndKeepsTheRest() {
        ContentSessionResultReport report =
                read(
                        VALID.toIntent()
                                .putExtra(
                                        RunContentSessionResult.PROGRESS_RECORD_EXTRA,
                                        ofSize(
                                                ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES
                                                        + 1)));
        assertNull(report.result.progressRecord);
        assertEquals(ContentSessionOutcome.TimeUp, report.result.contentSessionOutcome);
        assertEquals(VALID.additionalData, report.result.additionalData);
        assertOnlyProblem(report, Code.ProgressRecordTooLarge, Severity.Error);
    }

    @Test
    public void rejectsANegativeWallClockDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> ContentSessionResultReader.read(Activity.RESULT_OK, VALID.toIntent(), -1));
    }
}
