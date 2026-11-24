package com.eidu.contentsession.testtool.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class SimulatedSchoolTest {

    private static final String APP = "com.example.app";

    private final TestToolState state = TestToolState.initial();
    private final Device a = state.devices.get(0);
    private final Device b = state.devices.get(1);
    private final String learner = state.learners.get(0).id;

    @Test
    void initialStateHasOneLearnerAndTwoDevices() {
        assertEquals(1, state.learners.size());
        assertEquals("Learner 1", state.learners.get(0).name);
        assertEquals("Device A", a.name);
        assertEquals("Device B", b.name);
    }

    @Test
    void recordsAreSentOldestFirstByEndTime() {
        SimulatedSchool.addRecord(a, learner, APP, "s2", "second", 200);
        SimulatedSchool.addRecord(a, learner, APP, "s1", "first", 100);
        SimulatedSchool.addRecord(a, learner, APP, "s3", "third", 300);

        assertEquals(
                Arrays.asList("first", "second", "third"),
                SimulatedSchool.recordsToSend(a, learner, APP));
    }

    @Test
    void onlyThe50MostRecentRecordsAreSent() {
        for (int i = 1; i <= 60; i++)
            SimulatedSchool.addRecord(a, learner, APP, "s" + i, "r" + i, i);

        List<String> sent = SimulatedSchool.recordsToSend(a, learner, APP);

        assertEquals(50, sent.size());
        assertEquals("r11", sent.get(0));
        assertEquals("r60", sent.get(49));
    }

    @Test
    void recordsAreKeptPerLearnerAndApp() {
        String other = SimulatedSchool.addLearner(state, "Amina").id;
        SimulatedSchool.addRecord(a, learner, APP, "s1", "mine", 1);
        SimulatedSchool.addRecord(a, other, APP, "s2", "hers", 2);
        SimulatedSchool.addRecord(a, learner, "com.other", "s3", "other app", 3);

        assertEquals(Arrays.asList("mine"), SimulatedSchool.recordsToSend(a, learner, APP));
        assertEquals(Arrays.asList("hers"), SimulatedSchool.recordsToSend(a, other, APP));
    }

    @Test
    void aRecordReachesAnotherDeviceOnlyAfterBothSync() {
        SimulatedSchool.addRecord(a, learner, APP, "s1", "from A", 1);
        assertEquals(1, SimulatedSchool.unsyncedCount(a));

        SimulatedSchool.SyncResult bFirst = SimulatedSchool.sync(state, b);
        assertEquals(0, bFirst.pulled);
        assertTrue(SimulatedSchool.recordsToSend(b, learner, APP).isEmpty());

        SimulatedSchool.SyncResult aSync = SimulatedSchool.sync(state, a);
        assertEquals(1, aSync.pushed);
        assertEquals(0, SimulatedSchool.unsyncedCount(a));
        assertTrue(SimulatedSchool.recordsToSend(b, learner, APP).isEmpty());

        SimulatedSchool.SyncResult bSync = SimulatedSchool.sync(state, b);
        assertEquals(1, bSync.pulled);
        assertEquals(Arrays.asList("from A"), SimulatedSchool.recordsToSend(b, learner, APP));
        assertEquals(0, SimulatedSchool.unsyncedCount(b));
    }

    @Test
    void recordsFromTwoDevicesMergeInEndTimeOrder() {
        SimulatedSchool.addRecord(a, learner, APP, "s1", "A early", 100);
        SimulatedSchool.addRecord(b, learner, APP, "s2", "B middle", 200);
        SimulatedSchool.addRecord(a, learner, APP, "s3", "A late", 300);

        SimulatedSchool.sync(state, a);
        SimulatedSchool.sync(state, b);
        SimulatedSchool.sync(state, a);

        List<String> expected = Arrays.asList("A early", "B middle", "A late");
        assertEquals(expected, SimulatedSchool.recordsToSend(a, learner, APP));
        assertEquals(expected, SimulatedSchool.recordsToSend(b, learner, APP));
    }

    @Test
    void syncingTwiceDoesNotDuplicate() {
        SimulatedSchool.addRecord(a, learner, APP, "s1", "r", 1);
        SimulatedSchool.sync(state, a);
        SimulatedSchool.SyncResult again = SimulatedSchool.sync(state, a);

        assertEquals(0, again.pushed);
        assertEquals(0, again.pulled);
        assertEquals(1, SimulatedSchool.recordCount(a));
        assertEquals(1, state.server.get(SimulatedSchool.key(learner, APP)).size());
    }

    @Test
    void editAndDeleteReachTheServer() {
        SimulatedSchool.addRecord(a, learner, APP, "s1", "old", 1);
        SimulatedSchool.sync(state, a);

        SimulatedSchool.editRecord(state, a, learner, APP, "s1", "new");
        assertEquals("new", state.server.get(SimulatedSchool.key(learner, APP)).get(0).record);

        SimulatedSchool.deleteRecord(state, a, learner, APP, "s1");
        SimulatedSchool.sync(state, a);
        assertTrue(SimulatedSchool.recordsToSend(a, learner, APP).isEmpty());
    }

    @Test
    void deletingALearnerDeletesTheirRecordsEverywhere() {
        SimulatedSchool.addRecord(a, learner, APP, "s1", "r", 1);
        SimulatedSchool.sync(state, a);
        SimulatedSchool.sync(state, b);
        AppSettings settings = SimulatedSchool.settings(state, APP);
        assertEquals(learner, settings.learnerId);

        SimulatedSchool.deleteLearner(state, learner);

        assertNull(SimulatedSchool.learner(state, learner));
        assertEquals(0, SimulatedSchool.recordCount(a));
        assertEquals(0, SimulatedSchool.recordCount(b));
        assertTrue(state.server.isEmpty());
        // Settings fall back to a new learner, as the last one was deleted.
        assertNotNull(
                SimulatedSchool.learner(state, SimulatedSchool.settings(state, APP).learnerId));
    }

    @Test
    void historyKeepsTheLast100Launches() {
        for (int i = 0; i < 105; i++) {
            LaunchRecord launch = new LaunchRecord();
            launch.id = "launch-" + i;
            SimulatedSchool.addLaunch(state, launch);
        }

        assertEquals(TestToolState.MAX_LAUNCHES, state.launches.size());
        assertEquals("launch-5", state.launches.get(0).id);
        assertNotNull(SimulatedSchool.launch(state, "launch-104"));
        assertNull(SimulatedSchool.launch(state, "launch-4"));
    }

    @Test
    void newLearnersGetANumberedNameUnlessNamed() {
        assertEquals("Learner 2", SimulatedSchool.addLearner(state, " ").name);
        assertEquals("Amina", SimulatedSchool.addLearner(state, " Amina ").name);
    }
}
