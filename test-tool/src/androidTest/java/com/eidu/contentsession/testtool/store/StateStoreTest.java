package com.eidu.contentsession.testtool.store;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.eidu.contentsession.testtool.model.Device;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.SimulatedSchool;
import com.eidu.contentsession.testtool.model.TestToolState;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Saves the state with Android's own org.json and file APIs, and reads it back. */
@RunWith(AndroidJUnit4.class)
public class StateStoreTest {

    private File file;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        file = new File(context.getCacheDir(), "state-store-test.json");
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    @After
    public void tearDown() {
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    @Test
    public void missingFileStartsWithTheInitialState() {
        TestToolState state = new StateStore(file).state();

        assertEquals(1, state.learners.size());
        assertEquals(2, state.devices.size());
    }

    @Test
    public void savedStateIsReadBack() {
        StateStore store = new StateStore(file);
        TestToolState state = store.state();
        Device device = state.devices.get(0);
        String learner = state.learners.get(0).id;
        SimulatedSchool.addRecord(device, learner, "com.example.app", "s1", "{\"v\":1}", 5);
        LaunchRecord pending = new LaunchRecord();
        pending.id = "pending";
        pending.recordsSent.add("{\"v\":1}");
        state.pending = pending;
        store.save();

        TestToolState read = new StateStore(file).state();

        assertEquals(StateJson.write(state), StateJson.write(read));
        assertNotNull(read.pending);
        assertEquals(
                "{\"v\":1}",
                SimulatedSchool.recordsToSend(read.devices.get(0), learner, "com.example.app")
                        .get(0));
    }

    @Test
    public void unreadableFileStartsAfresh() throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write("not json".getBytes("UTF-8"));
        }

        TestToolState state = new StateStore(file).state();

        assertTrue(state.launches.isEmpty());
        assertEquals(1, state.learners.size());
    }
}
