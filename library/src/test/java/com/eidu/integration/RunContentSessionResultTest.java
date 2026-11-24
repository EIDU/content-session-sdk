package com.eidu.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RunContentSessionResultTest {

    private static String ofSize(int bytes) {
        StringBuilder builder = new StringBuilder(bytes);
        for (int i = 0; i < bytes; i++) builder.append('x');
        return builder.toString();
    }

    @Test
    void ofSetsRequiredValuesAndLeavesOptionalOnesEmpty() {
        RunContentSessionResult result =
                RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 1000);

        assertEquals(RunContentSessionResult.VERSION, result.version);
        assertEquals(ContentSessionOutcome.TimeUp, result.contentSessionOutcome);
        assertEquals(1000, result.foregroundDurationInMs);
        assertNull(result.additionalData);
        assertNull(result.errorDetails);
        assertNull(result.progressRecord);
    }

    @Test
    void ofRejectsANullOutcome() {
        assertThrows(NullPointerException.class, () -> RunContentSessionResult.of(null, 0));
    }

    @Test
    void ofRejectsNegativeForegroundDuration() {
        assertThrows(
                IllegalArgumentException.class,
                () -> RunContentSessionResult.of(ContentSessionOutcome.Abort, -1));
    }

    @Test
    void withMethodsReturnNewInstancesAndKeepEarlierValues() {
        RunContentSessionResult base = RunContentSessionResult.of(ContentSessionOutcome.Error, 5);
        RunContentSessionResult full =
                base.withAdditionalData("{}")
                        .withErrorDetails("boom")
                        .withProgressRecord("{\"v\":1}");

        assertNotSame(base, full);
        assertNull(base.additionalData);
        assertEquals("{}", full.additionalData);
        assertEquals("boom", full.errorDetails);
        assertEquals("{\"v\":1}", full.progressRecord);
        assertEquals(5, full.foregroundDurationInMs);
    }

    @Test
    void acceptsAProgressRecordAtTheLimit() {
        String record = ofSize(ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES);
        assertEquals(
                record,
                RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0)
                        .withProgressRecord(record)
                        .progressRecord);
    }

    @Test
    void rejectsAProgressRecordOverTheLimit() {
        String record = ofSize(ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES + 1);
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0)
                                .withProgressRecord(record));
    }

    @Test
    void measuresTheProgressRecordInUtf8Bytes() {
        // 1,025 two-byte characters are 2,050 bytes.
        StringBuilder record = new StringBuilder();
        for (int i = 0; i < 1025; i++) record.append('é');
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0)
                                .withProgressRecord(record.toString()));
    }

    @Test
    void rejectsAdditionalDataOverTheLimit() {
        String data = ofSize(ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES + 1);
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0)
                                .withAdditionalData(data));
    }

    @Test
    void shortensErrorDetailsOverTheLimit() {
        String details = ofSize(ContentSessionLimits.MAX_ERROR_DETAILS_BYTES + 10);
        RunContentSessionResult result =
                RunContentSessionResult.of(ContentSessionOutcome.Error, 0)
                        .withErrorDetails(details);
        assertEquals(ContentSessionLimits.MAX_ERROR_DETAILS_BYTES, result.errorDetails.length());
    }

    @Test
    void nullClearsAnOptionalValue() {
        RunContentSessionResult result =
                RunContentSessionResult.of(ContentSessionOutcome.TimeUp, 0)
                        .withProgressRecord("x")
                        .withProgressRecord(null);
        assertNull(result.progressRecord);
    }
}
