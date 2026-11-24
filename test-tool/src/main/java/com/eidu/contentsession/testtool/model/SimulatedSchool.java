package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.integration.ContentSessionLimits;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The simulated school: test learners, devices that each hold progress records, and a server that
 * devices sync with. It passes records at launch the way the school app does: the learner's 50 most
 * recent records for the app on that device, oldest first.
 */
public final class SimulatedSchool {

    private static final Comparator<StoredRecord> BY_END_TIME =
            (a, b) -> Long.compare(a.endedAt, b.endedAt);

    /** What a sync moved. */
    public static final class SyncResult {
        public final int pushed;
        public final int pulled;

        SyncResult(int pushed, int pulled) {
            this.pushed = pushed;
            this.pulled = pulled;
        }
    }

    private SimulatedSchool() {}

    /** The key of a learner's records for an app, on a device or on the server. */
    @NonNull
    public static String key(@NonNull String learnerId, @NonNull String packageName) {
        return learnerId + "|" + packageName;
    }

    // Learners.

    /** Adds a learner, named "Learner n" if {@code name} is null or blank. */
    @NonNull
    public static Learner addLearner(@NonNull TestToolState state, @Nullable String name) {
        int number = state.nextLearnerNumber++;
        String trimmed = name == null ? "" : name.trim();
        Learner learner =
                new Learner("learner-" + number, trimmed.isEmpty() ? "Learner " + number : trimmed);
        state.learners.add(learner);
        return learner;
    }

    @Nullable
    public static Learner learner(@NonNull TestToolState state, @Nullable String id) {
        for (Learner learner : state.learners) if (learner.id.equals(id)) return learner;
        return null;
    }

    /** Deletes a learner and all their records on every device and the server. */
    public static void deleteLearner(@NonNull TestToolState state, @NonNull String learnerId) {
        for (Iterator<Learner> it = state.learners.iterator(); it.hasNext(); )
            if (it.next().id.equals(learnerId)) it.remove();
        String prefix = learnerId + "|";
        for (Device device : state.devices) removeKeys(device.records, prefix);
        removeKeys(state.server, prefix);
        for (AppSettings settings : state.settings.values())
            if (learnerId.equals(settings.learnerId)) settings.learnerId = null;
    }

    // Devices and records.

    @Nullable
    public static Device device(@NonNull TestToolState state, @Nullable String name) {
        for (Device device : state.devices) if (device.name.equals(name)) return device;
        return null;
    }

    /** A learner's records for an app on a device, oldest first. A live list. */
    @NonNull
    public static List<StoredRecord> records(
            @NonNull Device device, @NonNull String learnerId, @NonNull String packageName) {
        List<StoredRecord> records = device.records.get(key(learnerId, packageName));
        if (records == null) {
            records = new ArrayList<>();
            device.records.put(key(learnerId, packageName), records);
        }
        Collections.sort(records, BY_END_TIME);
        return records;
    }

    /**
     * The records a launch on this device sends: the learner's {@link
     * ContentSessionLimits#MAX_PROGRESS_RECORDS} most recent records for the app, oldest first.
     */
    @NonNull
    public static List<String> recordsToSend(
            @NonNull Device device, @NonNull String learnerId, @NonNull String packageName) {
        List<StoredRecord> records = records(device, learnerId, packageName);
        int from = Math.max(0, records.size() - ContentSessionLimits.MAX_PROGRESS_RECORDS);
        List<String> toSend = new ArrayList<>();
        for (StoredRecord record : records.subList(from, records.size())) toSend.add(record.record);
        return toSend;
    }

    /** Stores a record on a device, not yet synced, as the school app does with a result. */
    @NonNull
    public static StoredRecord addRecord(
            @NonNull Device device,
            @NonNull String learnerId,
            @NonNull String packageName,
            @NonNull String contentSessionId,
            @NonNull String record,
            long endedAt) {
        StoredRecord stored = new StoredRecord(contentSessionId, record, endedAt, false);
        records(device, learnerId, packageName).add(stored);
        return stored;
    }

    /** Changes a record's text on the device and, if it has synced, on the server. */
    public static void editRecord(
            @NonNull TestToolState state,
            @NonNull Device device,
            @NonNull String learnerId,
            @NonNull String packageName,
            @NonNull String contentSessionId,
            @NonNull String record) {
        for (StoredRecord stored : records(device, learnerId, packageName))
            if (stored.contentSessionId.equals(contentSessionId)) stored.record = record;
        List<StoredRecord> onServer = state.server.get(key(learnerId, packageName));
        if (onServer != null)
            for (StoredRecord stored : onServer)
                if (stored.contentSessionId.equals(contentSessionId)) stored.record = record;
    }

    /** Deletes a record from the device and the server, so a sync doesn't bring it back. */
    public static void deleteRecord(
            @NonNull TestToolState state,
            @NonNull Device device,
            @NonNull String learnerId,
            @NonNull String packageName,
            @NonNull String contentSessionId) {
        removeRecord(records(device, learnerId, packageName), contentSessionId);
        List<StoredRecord> onServer = state.server.get(key(learnerId, packageName));
        if (onServer != null) removeRecord(onServer, contentSessionId);
    }

    /** How many records on the device haven't reached the server yet, for every learner and app. */
    public static int unsyncedCount(@NonNull Device device) {
        int count = 0;
        for (List<StoredRecord> records : device.records.values())
            for (StoredRecord record : records) if (!record.synced) count++;
        return count;
    }

    /** How many records the device holds, for every learner and app. */
    public static int recordCount(@NonNull Device device) {
        int count = 0;
        for (List<StoredRecord> records : device.records.values()) count += records.size();
        return count;
    }

    /**
     * Syncs a device with the server: sends the device's unsynced records to the server and marks
     * them synced, then takes every server record the device doesn't have yet.
     */
    @NonNull
    public static SyncResult sync(@NonNull TestToolState state, @NonNull Device device) {
        int pushed = 0;
        for (Map.Entry<String, List<StoredRecord>> entry : device.records.entrySet()) {
            List<StoredRecord> onServer = serverRecords(state, entry.getKey());
            Set<String> serverIds = ids(onServer);
            for (StoredRecord record : entry.getValue()) {
                if (record.synced) continue;
                record.synced = true;
                if (serverIds.add(record.contentSessionId)) {
                    onServer.add(record.copy(true));
                    pushed++;
                }
            }
        }
        int pulled = 0;
        for (Map.Entry<String, List<StoredRecord>> entry : state.server.entrySet()) {
            List<StoredRecord> onDevice = device.records.get(entry.getKey());
            if (onDevice == null) {
                onDevice = new ArrayList<>();
                device.records.put(entry.getKey(), onDevice);
            }
            Set<String> deviceIds = ids(onDevice);
            for (StoredRecord record : entry.getValue())
                if (deviceIds.add(record.contentSessionId)) {
                    onDevice.add(record.copy(true));
                    pulled++;
                }
            Collections.sort(onDevice, BY_END_TIME);
        }
        return new SyncResult(pushed, pulled);
    }

    // Launches.

    /** Adds a finished launch to the history, dropping the oldest beyond the limit. */
    public static void addLaunch(@NonNull TestToolState state, @NonNull LaunchRecord launch) {
        state.launches.add(launch);
        while (state.launches.size() > TestToolState.MAX_LAUNCHES) state.launches.remove(0);
    }

    @Nullable
    public static LaunchRecord launch(@NonNull TestToolState state, @Nullable String id) {
        for (LaunchRecord launch : state.launches) if (launch.id.equals(id)) return launch;
        return null;
    }

    /** The settings for an app, created with defaults and kept valid. */
    @NonNull
    public static AppSettings settings(@NonNull TestToolState state, @NonNull String packageName) {
        AppSettings settings = state.settings.get(packageName);
        if (settings == null) {
            settings = new AppSettings();
            state.settings.put(packageName, settings);
        }
        if (state.learners.isEmpty()) addLearner(state, null);
        if (learner(state, settings.learnerId) == null)
            settings.learnerId = state.learners.get(0).id;
        if (device(state, settings.deviceName) == null)
            settings.deviceName = state.devices.get(0).name;
        return settings;
    }

    @NonNull
    private static List<StoredRecord> serverRecords(
            @NonNull TestToolState state, @NonNull String key) {
        List<StoredRecord> records = state.server.get(key);
        if (records == null) {
            records = new ArrayList<>();
            state.server.put(key, records);
        }
        return records;
    }

    @NonNull
    private static Set<String> ids(@NonNull List<StoredRecord> records) {
        Set<String> ids = new HashSet<>();
        for (StoredRecord record : records) ids.add(record.contentSessionId);
        return ids;
    }

    private static void removeRecord(
            @NonNull List<StoredRecord> records, @NonNull String contentSessionId) {
        for (Iterator<StoredRecord> it = records.iterator(); it.hasNext(); )
            if (it.next().contentSessionId.equals(contentSessionId)) it.remove();
    }

    private static void removeKeys(
            @NonNull Map<String, List<StoredRecord>> map, @NonNull String prefix) {
        for (Iterator<String> it = map.keySet().iterator(); it.hasNext(); )
            if (it.next().startsWith(prefix)) it.remove();
    }
}
