package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A simulated school device, with the progress records it holds. */
public final class Device {
    @NonNull public final String name;

    /** Records per learner and app, keyed by {@link SimulatedSchool#key}. */
    @NonNull public final Map<String, List<StoredRecord>> records = new LinkedHashMap<>();

    public Device(@NonNull String name) {
        this.name = name;
    }
}
