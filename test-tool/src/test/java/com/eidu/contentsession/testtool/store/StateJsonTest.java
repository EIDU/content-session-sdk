package com.eidu.contentsession.testtool.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Level;
import com.eidu.contentsession.testtool.model.AppSettings;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.RawExtra;
import com.eidu.contentsession.testtool.model.SimulatedSchool;
import com.eidu.contentsession.testtool.model.StoredRecord;
import com.eidu.contentsession.testtool.model.TestToolState;
import java.util.Arrays;
import java.util.Collections;
import org.json.JSONException;
import org.junit.jupiter.api.Test;

class StateJsonTest {

    private static final String APP = "com.example.app";

    @Test
    void roundTripKeepsEverything() throws JSONException {
        TestToolState state = TestToolState.initial();
        String learner = state.learners.get(0).id;
        SimulatedSchool.addLearner(state, "Amina \"A\" ✓");
        SimulatedSchool.addRecord(state.devices.get(0), learner, APP, "s1", "{\"v\":1}", 100);
        SimulatedSchool.sync(state, state.devices.get(0));
        SimulatedSchool.addRecord(state.devices.get(1), learner, APP, "s2", "second", 200);
        AppSettings settings = SimulatedSchool.settings(state, APP);
        settings.grade = null;
        settings.remainingMs = 45_000;
        settings.deviceName = "Device B";
        SimulatedSchool.addLaunch(state, launch("one"));
        state.pending = launch("pending");
        state.pending.returned = false;

        TestToolState read = StateJson.read(StateJson.write(state));

        assertEquals(StateJson.write(state), StateJson.write(read));
        assertEquals(3, read.nextLearnerNumber);
        assertEquals("Amina \"A\" ✓", read.learners.get(1).name);
        StoredRecord synced =
                read.devices.get(0).records.get(SimulatedSchool.key(learner, APP)).get(0);
        assertTrue(synced.synced);
        assertEquals("{\"v\":1}", synced.record);
        assertEquals(1, read.server.get(SimulatedSchool.key(learner, APP)).size());
        AppSettings readSettings = read.settings.get(APP);
        assertNull(readSettings.grade);
        assertEquals(45_000, readSettings.remainingMs);
        assertEquals("Device B", readSettings.deviceName);
        assertNotNull(read.pending);
        assertEquals("pending", read.pending.id);

        LaunchRecord launch = read.launches.get(0);
        assertEquals("one", launch.id);
        assertEquals(Arrays.asList("r1", "r2"), launch.recordsSent);
        assertNull(launch.grade);
        assertEquals("TimeUp", launch.keptOutcome);
        assertEquals(Integer.valueOf(1), launch.resultVersion);
        assertEquals(
                Collections.singletonList(
                        new Finding(Check.PROGRESS_RECORD_SIZE, Level.NearLimit, "big")),
                launch.findings);
        assertEquals(Collections.singletonList(Check.RESULT_RETURNED), launch.passed);
        assertEquals("Integer", launch.rawExtras.get("foregroundDurationInMs").type);
        assertEquals(-1, launch.rawExtras.get("foregroundDurationInMs").utf8Bytes);
    }

    @Test
    void unknownChecksFromANewerVersionAreSkipped() throws JSONException {
        TestToolState state = TestToolState.initial();
        SimulatedSchool.addLaunch(state, launch("one"));
        String json =
                StateJson.write(state)
                        .replace("\"PROGRESS_RECORD_SIZE\"", "\"SOMETHING_NEW\"")
                        .replace("\"RESULT_RETURNED\"", "\"SOMETHING_ELSE\"");

        LaunchRecord launch = StateJson.read(json).launches.get(0);

        assertTrue(launch.findings.isEmpty());
        assertTrue(launch.passed.isEmpty());
    }

    @Test
    void notAStateThrows() {
        assertThrows(JSONException.class, () -> StateJson.read("[]"));
        assertThrows(JSONException.class, () -> StateJson.read("{}"));
    }

    private static LaunchRecord launch(String id) {
        LaunchRecord launch = new LaunchRecord();
        launch.id = id;
        launch.packageName = APP;
        launch.activityName = APP + ".SessionActivity";
        launch.appLabel = "Example";
        launch.learnerId = "learner-1";
        launch.learnerName = "Learner 1";
        launch.deviceName = "Device A";
        launch.contentSessionId = "c-" + id;
        launch.remainingMs = 60_000;
        launch.inactivityMs = 30_000;
        launch.recordsSent = Arrays.asList("r1", "r2");
        launch.launchedAtElapsed = 1_000;
        launch.returnedAtElapsed = 61_000;
        launch.returned = true;
        launch.resultCode = -1;
        launch.hadResultIntent = true;
        launch.rawExtras.put("foregroundDurationInMs", new RawExtra("Integer", "60000", -1));
        launch.keptOutcome = "TimeUp";
        launch.keptForegroundMs = 60_000;
        launch.keptProgressRecord = "x";
        launch.resultVersion = 1;
        launch.findings.add(new Finding(Check.PROGRESS_RECORD_SIZE, Level.NearLimit, "big"));
        launch.passed.add(Check.RESULT_RETURNED);
        return launch;
    }
}
