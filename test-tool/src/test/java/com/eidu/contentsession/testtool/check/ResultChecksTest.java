package com.eidu.contentsession.testtool.check;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eidu.integration.ContentSessionOutcome;
import com.eidu.integration.host.ContentSessionProblem.Code;
import com.eidu.integration.host.ContentSessionProblem.Severity;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResultChecksTest {

    private static final long MINUTE = 60_000;

    private static Evaluation check(
            ContentSessionOutcome outcome,
            long foregroundMs,
            String additionalData,
            String progressRecord,
            ResultChecks.ReaderProblem... problems) {
        return ResultChecks.check(
                new ResultChecks.Inputs(
                        MINUTE,
                        30_000,
                        Arrays.asList(problems),
                        outcome,
                        foregroundMs,
                        additionalData,
                        progressRecord));
    }

    private static String bytes(int size) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < size; i++) text.append('x');
        return text.toString();
    }

    @Test
    void timeUpOnTimeHasNoFindings() {
        Evaluation evaluation = check(ContentSessionOutcome.TimeUp, MINUTE + 300, "{}", "{}");

        assertTrue(evaluation.findings.isEmpty(), evaluation.findings.toString());
        assertTrue(evaluation.passed.contains(Check.TIME_UP_ON_TIME));
        assertTrue(evaluation.passed.contains(Check.RESULT_RETURNED));
        assertTrue(evaluation.passed.contains(Check.PROGRESS_RECORD_SIZE));
        assertFalse(evaluation.passed.contains(Check.NOT_OVER_TIME));
    }

    @Test
    void timeUpWithinToleranceIsFine() {
        assertTrue(
                check(ContentSessionOutcome.TimeUp, MINUTE - 4_900, null, null).findings.isEmpty());
        assertTrue(
                check(ContentSessionOutcome.TimeUp, MINUTE + 5_000, null, null).findings.isEmpty());
    }

    @Test
    void timeUpTooEarlyOrTooLateIsAWarning() {
        Evaluation early = check(ContentSessionOutcome.TimeUp, MINUTE - 10_000, null, null);
        assertTrue(early.has(Check.TIME_UP_ON_TIME));
        assertEquals(Level.Warning, early.findings.get(0).level);
        assertTrue(early.findings.get(0).message.contains("ended early"));

        Evaluation late = check(ContentSessionOutcome.TimeUp, MINUTE + 6_000, null, null);
        assertTrue(late.findings.get(0).message.contains("ran over"));
    }

    @Test
    void otherOutcomeOverTheRemainingTimeIsAWarning() {
        assertTrue(
                check(ContentSessionOutcome.Abort, MINUTE + 6_000, null, null)
                        .has(Check.NOT_OVER_TIME));
        assertTrue(
                check(ContentSessionOutcome.Abort, MINUTE + 4_000, null, null).findings.isEmpty());
    }

    @Test
    void inactivityBeforeTheTimeoutIsAWarning() {
        assertTrue(
                check(ContentSessionOutcome.TimeoutInactivity, 20_000, null, null)
                        .has(Check.INACTIVITY_AFTER_TIMEOUT));
        Evaluation onTime = check(ContentSessionOutcome.TimeoutInactivity, 30_000, null, null);
        assertTrue(onTime.findings.isEmpty());
        assertTrue(onTime.passed.contains(Check.INACTIVITY_AFTER_TIMEOUT));
    }

    @Test
    void progressRecordOver1KbIsNearTheLimit() {
        Evaluation evaluation = check(ContentSessionOutcome.Abort, 1_000, null, bytes(1_536));

        assertEquals(1, evaluation.findings.size());
        assertEquals(Check.PROGRESS_RECORD_SIZE, evaluation.findings.get(0).check);
        assertEquals(Level.NearLimit, evaluation.findings.get(0).level);
        assertTrue(evaluation.findings.get(0).message.contains("1,536 of 2,048 bytes"));
        assertTrue(
                check(ContentSessionOutcome.Abort, 1_000, null, bytes(1_024)).findings.isEmpty());
    }

    @Test
    void additionalDataOver24KbIsNearTheLimit() {
        Evaluation evaluation = check(ContentSessionOutcome.Abort, 1_000, bytes(25_000), null);

        assertTrue(evaluation.has(Check.ADDITIONAL_DATA_SIZE));
        assertEquals(Level.NearLimit, evaluation.findings.get(0).level);
        assertTrue(
                check(ContentSessionOutcome.Abort, 1_000, bytes(24_576), null).findings.isEmpty());
    }

    @Test
    void noResultOnlyRunsTheFirstCheck() {
        Evaluation evaluation =
                check(
                        ContentSessionOutcome.Error,
                        5 * MINUTE,
                        null,
                        null,
                        new ResultChecks.ReaderProblem(
                                Code.ResultNotOk, Severity.Error, "crashed"));

        assertEquals(1, evaluation.findings.size());
        assertEquals(Check.RESULT_RETURNED, evaluation.findings.get(0).check);
        assertEquals(Level.Error, evaluation.findings.get(0).level);
        assertEquals("crashed", evaluation.findings.get(0).message);
        assertTrue(evaluation.passed.isEmpty(), evaluation.passed.toString());
    }

    @Test
    void unreadableResultSkipsTheTimeAndSizeChecks() {
        Evaluation evaluation =
                check(
                        ContentSessionOutcome.Error,
                        5 * MINUTE,
                        null,
                        null,
                        new ResultChecks.ReaderProblem(Code.InvalidOutcome, Severity.Error, "no"));

        assertEquals(Collections.singletonList(Check.OUTCOME_VALID), checks(evaluation.findings));
        assertFalse(evaluation.passed.contains(Check.NOT_OVER_TIME));
        assertFalse(evaluation.passed.contains(Check.PROGRESS_RECORD_SIZE));
        assertTrue(evaluation.passed.contains(Check.VERSION_VALID));
    }

    @Test
    void readerWarningsStayWarnings() {
        Evaluation evaluation =
                check(
                        ContentSessionOutcome.Error,
                        1_000,
                        "[]",
                        null,
                        new ResultChecks.ReaderProblem(
                                Code.AdditionalDataNotAJsonObject, Severity.Warning, "list"),
                        new ResultChecks.ReaderProblem(
                                Code.ErrorDetailsMissing, Severity.Warning, "none"));

        assertEquals(2, evaluation.findings.size());
        for (Finding finding : evaluation.findings) assertEquals(Level.Warning, finding.level);
        assertTrue(evaluation.has(Check.ADDITIONAL_DATA_IS_JSON_OBJECT));
        assertTrue(evaluation.has(Check.ERROR_HAS_DETAILS));
    }

    @Test
    void findingsAreSortedErrorsFirst() {
        Evaluation evaluation =
                check(
                        ContentSessionOutcome.Abort,
                        1_000,
                        null,
                        bytes(1_500),
                        new ResultChecks.ReaderProblem(Code.InvalidVersion, Severity.Warning, "v"),
                        new ResultChecks.ReaderProblem(
                                Code.AdditionalDataTooLarge, Severity.Error, "big"));

        assertEquals(
                Arrays.asList(Level.Error, Level.Warning, Level.NearLimit),
                levels(evaluation.findings));
    }

    @Test
    void everyReaderProblemHasACheckFromTheResultGroup() {
        for (Code code : Code.values())
            assertEquals(Check.Group.Result, ResultChecks.checkFor(code).group, code.name());
    }

    @Test
    void everyCheckHasAHelpEntry() {
        for (Check check : Check.values()) assertEquals(check, HelpEntries.get(check).check);
    }

    private static List<Check> checks(List<Finding> findings) {
        Check[] checks = new Check[findings.size()];
        for (int i = 0; i < checks.length; i++) checks[i] = findings.get(i).check;
        return Arrays.asList(checks);
    }

    private static List<Level> levels(List<Finding> findings) {
        Level[] levels = new Level[findings.size()];
        for (int i = 0; i < levels.length; i++) levels[i] = findings.get(i).level;
        return Arrays.asList(levels);
    }
}
