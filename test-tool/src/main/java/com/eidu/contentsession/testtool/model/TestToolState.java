package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the test tool stores, in one object that is saved as one JSON file. */
public final class TestToolState {

    /** How many launches History keeps. */
    public static final int MAX_LAUNCHES = 100;

    @NonNull public final List<Learner> learners = new ArrayList<>();
    @NonNull public final List<Device> devices = new ArrayList<>();

    /** The simulated school server: synced records per learner and app. */
    @NonNull public final Map<String, List<StoredRecord>> server = new LinkedHashMap<>();

    /** Past launches, oldest first, at most {@link #MAX_LAUNCHES}. */
    @NonNull public final List<LaunchRecord> launches = new ArrayList<>();

    /** The launch whose app is open right now, if any. */
    @Nullable public LaunchRecord pending;

    /** Launch settings per package name. */
    @NonNull public final Map<String, AppSettings> settings = new LinkedHashMap<>();

    /** Numbers new learners: "Learner 1", "Learner 2", … */
    public int nextLearnerNumber = 1;

    /** A new state with one learner and devices A and B. */
    @NonNull
    public static TestToolState initial() {
        TestToolState state = new TestToolState();
        SimulatedSchool.addLearner(state, null);
        state.devices.add(new Device("Device A"));
        state.devices.add(new Device("Device B"));
        return state;
    }
}
