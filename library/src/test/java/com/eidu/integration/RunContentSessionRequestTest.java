package com.eidu.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class RunContentSessionRequestTest {

    private static final LearningScopes SCOPES = LearningScopes.of("Grade2");

    private static String ofSize(int bytes) {
        StringBuilder builder = new StringBuilder(bytes);
        for (int i = 0; i < bytes; i++) builder.append('x');
        return builder.toString();
    }

    private static RunContentSessionRequest withRecords(List<String> records) {
        return RunContentSessionRequest.of("id", 1_800_000, 120_000, SCOPES, records);
    }

    @Test
    void ofKeepsEveryValue() {
        RunContentSessionRequest request =
                RunContentSessionRequest.of(
                        "id", 1_800_000, 120_000, SCOPES, Arrays.asList("a", "b"));

        assertEquals(RunContentSessionRequest.VERSION, request.version);
        assertEquals("id", request.contentSessionId);
        assertEquals(1_800_000, request.remainingForegroundTimeInMs);
        assertEquals(120_000, request.inactivityTimeoutInMs);
        assertEquals(SCOPES, request.learningScopes);
        assertEquals(Arrays.asList("a", "b"), request.progressRecords);
    }

    @Test
    void progressRecordsCantBeChangedAfterwards() {
        List<String> records = new ArrayList<>(Collections.singletonList("a"));
        RunContentSessionRequest request = withRecords(records);
        records.add("b");

        assertEquals(Collections.singletonList("a"), request.progressRecords);
        assertThrows(UnsupportedOperationException.class, () -> request.progressRecords.add("c"));
    }

    @Test
    void acceptsTheLargestAllowedRecords() {
        List<String> records = new ArrayList<>();
        for (int i = 0; i < ContentSessionLimits.MAX_PROGRESS_RECORDS; i++)
            records.add(ofSize(ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES));
        assertEquals(
                ContentSessionLimits.MAX_PROGRESS_RECORDS,
                withRecords(records).progressRecords.size());
    }

    @Test
    void rejectsTooManyRecords() {
        List<String> records = new ArrayList<>();
        for (int i = 0; i <= ContentSessionLimits.MAX_PROGRESS_RECORDS; i++) records.add("x");
        assertThrows(IllegalArgumentException.class, () -> withRecords(records));
    }

    @Test
    void rejectsARecordOverTheLimit() {
        List<String> records =
                Collections.singletonList(
                        ofSize(ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES + 1));
        assertThrows(IllegalArgumentException.class, () -> withRecords(records));
    }

    @Test
    void rejectsANullRecord() {
        assertThrows(
                IllegalArgumentException.class,
                () -> withRecords(Collections.<String>singletonList(null)));
    }

    @Test
    void rejectsAnEmptyContentSessionId() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionRequest.of(
                                "", 1, 1, SCOPES, Collections.<String>emptyList()));
    }

    @Test
    void rejectsNegativeTimes() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionRequest.of(
                                "id", -1, 1, SCOPES, Collections.<String>emptyList()));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RunContentSessionRequest.of(
                                "id", 1, -1, SCOPES, Collections.<String>emptyList()));
    }

    @Test
    void ofRejectsNullValues() {
        List<String> none = Collections.emptyList();
        assertThrows(
                NullPointerException.class,
                () -> RunContentSessionRequest.of(null, 1, 1, SCOPES, none));
        assertThrows(
                NullPointerException.class,
                () -> RunContentSessionRequest.of("id", 1, 1, null, none));
        assertThrows(
                NullPointerException.class,
                () -> RunContentSessionRequest.of("id", 1, 1, SCOPES, null));
    }
}
