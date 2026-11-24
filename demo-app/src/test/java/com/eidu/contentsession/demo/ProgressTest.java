package com.eidu.contentsession.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eidu.integration.ContentSessionLimits;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgressTest {

    private static String record(int resets, int lesson) {
        return new Progress(resets, lesson).toRecord();
    }

    @Test
    void aNewLearnerStartsAtTheGradesFirstLesson() {
        assertEquals(new Progress(0, 1), Progress.fromRecords(Collections.emptyList(), "PP1"));
        assertEquals(new Progress(0, 1), Progress.fromRecords(Collections.emptyList(), "PP2"));
        assertEquals(new Progress(0, 1), Progress.fromRecords(Collections.emptyList(), null));
        assertEquals(new Progress(0, 3), Progress.fromRecords(Collections.emptyList(), "Grade1"));
        assertEquals(new Progress(0, 3), Progress.fromRecords(Collections.emptyList(), "Grade12"));
    }

    @Test
    void theRecordFormatIsStable() {
        assertEquals("{\"v\":1,\"resets\":2,\"lesson\":4}", record(2, 4));
        assertEquals(new Progress(2, 4), Progress.parse("{\"v\":1,\"resets\":2,\"lesson\":4}"));
        assertTrue(ContentSessionLimits.utf8SizeInBytes(record(1000, 7)) < 100);
    }

    @Test
    void theHighestLessonWinsWithTheSameResets() {
        List<String> records = Arrays.asList(record(0, 2), record(0, 5), record(0, 3));
        assertEquals(new Progress(0, 5), Progress.fromRecords(records, "PP1"));
    }

    @Test
    void aResetOutranksEarlierProgress() {
        List<String> records = Arrays.asList(record(0, 6), record(1, 1), record(0, 7));
        assertEquals(new Progress(1, 1), Progress.fromRecords(records, "PP1"));
    }

    @Test
    void progressAfterAResetCounts() {
        List<String> records = Arrays.asList(record(0, 6), record(1, 1), record(1, 3));
        assertEquals(new Progress(1, 3), Progress.fromRecords(records, "PP1"));
    }

    @Test
    void theOrderOfTheRecordsDoesntMatter() {
        List<String> records =
                new ArrayList<>(
                        Arrays.asList(
                                record(0, 4),
                                record(1, 2),
                                record(0, 6),
                                record(1, 4),
                                record(2, 1)));
        Progress expected = new Progress(2, 1);
        for (int i = 0; i < 10; i++) {
            Collections.shuffle(records);
            assertEquals(expected, Progress.fromRecords(records, "Grade2"));
        }
    }

    /** The two-device example from the design: a reset wins over unsynced progress elsewhere. */
    @Test
    void aResetOnOneDeviceWinsOverLateProgressOnAnother() {
        String deviceA = record(0, 4); // Amina reaches lesson 4 on device A, which syncs.
        String deviceB = new Progress(0, 4).startedOver("PP1").toRecord(); // Start over on B.
        String deviceALater = Progress.parse(deviceA).afterPassing().toRecord(); // Lesson 5 on A.

        List<String> afterSync = Arrays.asList(deviceA, deviceALater, deviceB);
        assertEquals(new Progress(1, 1), Progress.fromRecords(afterSync, "PP1"));
    }

    @Test
    void twoDevicesWithoutResetsReachTheSameLesson() {
        List<String> deviceA = Arrays.asList(record(0, 2), record(0, 3));
        List<String> deviceB = Arrays.asList(record(0, 2), record(0, 4));
        List<String> synced = new ArrayList<>(deviceA);
        synced.addAll(deviceB);
        assertEquals(new Progress(0, 3), Progress.fromRecords(deviceA, "PP1"));
        assertEquals(new Progress(0, 4), Progress.fromRecords(deviceB, "PP1"));
        assertEquals(new Progress(0, 4), Progress.fromRecords(synced, "PP1"));
    }

    @Test
    void recordsItCantReadAreSkipped() {
        assertNull(Progress.parse("not json"));
        assertNull(Progress.parse("{\"v\":2,\"resets\":0,\"lesson\":3}"));
        assertNull(Progress.parse("{\"v\":1,\"lesson\":3}"));
        assertNull(Progress.parse("{\"v\":1,\"resets\":0,\"lesson\":\"3\"}"));
        assertNull(Progress.parse("{\"v\":1,\"resets\":0,\"lesson\":0}"));
        assertNull(Progress.parse("{\"v\":1,\"resets\":0,\"lesson\":8}"));
        assertNull(Progress.parse("{\"v\":1,\"resets\":-1,\"lesson\":2}"));
        assertNull(Progress.parse("[]"));

        List<String> records = Arrays.asList("broken", record(0, 4), "{\"v\":9}");
        assertEquals(new Progress(0, 4), Progress.fromRecords(records, "PP1"));
        assertEquals(
                new Progress(0, 3),
                Progress.fromRecords(Collections.singletonList("broken"), "Grade3"));
    }

    @Test
    void passingAndStartingOver() {
        Progress progress = new Progress(0, 5);
        assertEquals(new Progress(0, 6), progress.afterPassing());
        assertEquals(new Progress(0, 7), progress.afterPassing().afterPassing());
        assertEquals(new Progress(0, 7), new Progress(0, 7).afterPassing());
        assertTrue(new Progress(0, 7).isAllDone());
        assertFalse(new Progress(0, 6).isAllDone());
        assertEquals(new Progress(1, 3), progress.startedOver("Grade2"));
        assertEquals(new Progress(1, 1), progress.startedOver("PP2"));
    }
}
