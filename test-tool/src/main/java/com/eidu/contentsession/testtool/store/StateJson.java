package com.eidu.contentsession.testtool.store;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Level;
import com.eidu.contentsession.testtool.model.AppSettings;
import com.eidu.contentsession.testtool.model.Device;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.Learner;
import com.eidu.contentsession.testtool.model.RawExtra;
import com.eidu.contentsession.testtool.model.StoredRecord;
import com.eidu.contentsession.testtool.model.TestToolState;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Writes the test tool's state as JSON and reads it back. */
public final class StateJson {

    private static final int FORMAT = 1;

    private StateJson() {}

    @NonNull
    public static String write(@NonNull TestToolState state) {
        try {
            JSONObject json = new JSONObject();
            json.put("format", FORMAT);
            json.put("nextLearnerNumber", state.nextLearnerNumber);
            JSONArray learners = new JSONArray();
            for (Learner learner : state.learners)
                learners.put(new JSONObject().put("id", learner.id).put("name", learner.name));
            json.put("learners", learners);
            JSONArray devices = new JSONArray();
            for (Device device : state.devices)
                devices.put(
                        new JSONObject()
                                .put("name", device.name)
                                .put("records", writeRecordMap(device.records)));
            json.put("devices", devices);
            json.put("server", writeRecordMap(state.server));
            JSONArray launches = new JSONArray();
            for (LaunchRecord launch : state.launches) launches.put(writeLaunch(launch));
            json.put("launches", launches);
            if (state.pending != null) json.put("pending", writeLaunch(state.pending));
            JSONObject settings = new JSONObject();
            for (Map.Entry<String, AppSettings> entry : state.settings.entrySet())
                settings.put(entry.getKey(), writeSettings(entry.getValue()));
            json.put("settings", settings);
            return json.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Reads a state written by {@link #write}.
     *
     * @throws JSONException If the text isn't a state.
     */
    @NonNull
    public static TestToolState read(@NonNull String text) throws JSONException {
        JSONObject json = new JSONObject(text);
        TestToolState state = new TestToolState();
        state.nextLearnerNumber = json.optInt("nextLearnerNumber", 1);
        JSONArray learners = json.getJSONArray("learners");
        for (int i = 0; i < learners.length(); i++) {
            JSONObject learner = learners.getJSONObject(i);
            state.learners.add(new Learner(learner.getString("id"), learner.getString("name")));
        }
        JSONArray devices = json.getJSONArray("devices");
        for (int i = 0; i < devices.length(); i++) {
            JSONObject device = devices.getJSONObject(i);
            Device read = new Device(device.getString("name"));
            readRecordMap(device.getJSONObject("records"), read.records);
            state.devices.add(read);
        }
        readRecordMap(json.getJSONObject("server"), state.server);
        JSONArray launches = json.getJSONArray("launches");
        for (int i = 0; i < launches.length(); i++)
            state.launches.add(readLaunch(launches.getJSONObject(i)));
        JSONObject pending = json.optJSONObject("pending");
        if (pending != null) state.pending = readLaunch(pending);
        JSONObject settings = json.getJSONObject("settings");
        for (Iterator<String> it = settings.keys(); it.hasNext(); ) {
            String packageName = it.next();
            state.settings.put(packageName, readSettings(settings.getJSONObject(packageName)));
        }
        return state;
    }

    // Records.

    @NonNull
    private static JSONObject writeRecordMap(@NonNull Map<String, List<StoredRecord>> map)
            throws JSONException {
        JSONObject json = new JSONObject();
        for (Map.Entry<String, List<StoredRecord>> entry : map.entrySet()) {
            JSONArray records = new JSONArray();
            for (StoredRecord record : entry.getValue())
                records.put(
                        new JSONObject()
                                .put("contentSessionId", record.contentSessionId)
                                .put("record", record.record)
                                .put("endedAt", record.endedAt)
                                .put("synced", record.synced));
            json.put(entry.getKey(), records);
        }
        return json;
    }

    private static void readRecordMap(
            @NonNull JSONObject json, @NonNull Map<String, List<StoredRecord>> into)
            throws JSONException {
        for (Iterator<String> it = json.keys(); it.hasNext(); ) {
            String key = it.next();
            JSONArray records = json.getJSONArray(key);
            List<StoredRecord> list = new ArrayList<>();
            for (int i = 0; i < records.length(); i++) {
                JSONObject record = records.getJSONObject(i);
                list.add(
                        new StoredRecord(
                                record.getString("contentSessionId"),
                                record.getString("record"),
                                record.getLong("endedAt"),
                                record.getBoolean("synced")));
            }
            into.put(key, list);
        }
    }

    // Settings.

    @NonNull
    private static JSONObject writeSettings(@NonNull AppSettings settings) throws JSONException {
        JSONObject json = new JSONObject();
        putNullable(json, "learnerId", settings.learnerId);
        putNullable(json, "deviceName", settings.deviceName);
        putNullable(json, "grade", settings.grade);
        json.put("remainingMs", settings.remainingMs);
        json.put("inactivityMs", settings.inactivityMs);
        return json;
    }

    @NonNull
    private static AppSettings readSettings(@NonNull JSONObject json) {
        AppSettings settings = new AppSettings();
        settings.learnerId = optString(json, "learnerId");
        settings.deviceName = optString(json, "deviceName");
        settings.grade = optString(json, "grade");
        settings.remainingMs = json.optLong("remainingMs", AppSettings.DEFAULT_REMAINING_MS);
        settings.inactivityMs = json.optLong("inactivityMs", AppSettings.DEFAULT_INACTIVITY_MS);
        return settings;
    }

    // Launches.

    /** Writes one launch, for storing and for sharing. */
    @NonNull
    public static JSONObject writeLaunch(@NonNull LaunchRecord launch) throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", launch.id);
        json.put("packageName", launch.packageName);
        json.put("activityName", launch.activityName);
        json.put("appLabel", launch.appLabel);
        json.put("learnerId", launch.learnerId);
        json.put("learnerName", launch.learnerName);
        json.put("deviceName", launch.deviceName);
        json.put("launchedAtWallClock", launch.launchedAtWallClock);

        JSONObject request = new JSONObject();
        request.put("contentSessionId", launch.contentSessionId);
        request.put("remainingForegroundTimeInMs", launch.remainingMs);
        request.put("inactivityTimeoutInMs", launch.inactivityMs);
        putNullable(request, "grade", launch.grade);
        request.put("progressRecords", new JSONArray(launch.recordsSent));
        json.put("request", request);

        json.put("launchedAtElapsed", launch.launchedAtElapsed);
        json.put("returnedAtElapsed", launch.returnedAtElapsed);
        putNullable(json, "launchError", launch.launchError);
        json.put("returned", launch.returned);
        json.put("resultCode", launch.resultCode);
        json.put("hadResultIntent", launch.hadResultIntent);

        JSONArray raw = new JSONArray();
        for (Map.Entry<String, RawExtra> entry : launch.rawExtras.entrySet())
            raw.put(
                    new JSONObject()
                            .put("key", entry.getKey())
                            .put("type", entry.getValue().type)
                            .put("text", entry.getValue().text)
                            .put("utf8Bytes", entry.getValue().utf8Bytes));
        json.put("rawExtras", raw);

        JSONObject kept = new JSONObject();
        putNullable(kept, "contentSessionOutcome", launch.keptOutcome);
        kept.put("foregroundDurationInMs", launch.keptForegroundMs);
        putNullable(kept, "additionalData", launch.keptAdditionalData);
        putNullable(kept, "errorDetails", launch.keptErrorDetails);
        putNullable(kept, "progressRecord", launch.keptProgressRecord);
        if (launch.resultVersion != null) kept.put("resultVersion", launch.resultVersion);
        putNullable(kept, "outcomeAsReceived", launch.outcomeAsReceived);
        json.put("kept", kept);

        JSONArray findings = new JSONArray();
        for (Finding finding : launch.findings)
            findings.put(
                    new JSONObject()
                            .put("check", finding.check.name())
                            .put("level", finding.level.name())
                            .put("message", finding.message));
        json.put("findings", findings);
        JSONArray passed = new JSONArray();
        for (Check check : launch.passed) passed.put(check.name());
        json.put("passed", passed);
        return json;
    }

    @NonNull
    private static LaunchRecord readLaunch(@NonNull JSONObject json) throws JSONException {
        LaunchRecord launch = new LaunchRecord();
        launch.id = json.getString("id");
        launch.packageName = json.getString("packageName");
        launch.activityName = json.getString("activityName");
        launch.appLabel = json.optString("appLabel", launch.packageName);
        launch.learnerId = json.getString("learnerId");
        launch.learnerName = json.getString("learnerName");
        launch.deviceName = json.getString("deviceName");
        launch.launchedAtWallClock = json.optLong("launchedAtWallClock");

        JSONObject request = json.getJSONObject("request");
        launch.contentSessionId = request.getString("contentSessionId");
        launch.remainingMs = request.getLong("remainingForegroundTimeInMs");
        launch.inactivityMs = request.getLong("inactivityTimeoutInMs");
        launch.grade = optString(request, "grade");
        JSONArray records = request.getJSONArray("progressRecords");
        for (int i = 0; i < records.length(); i++) launch.recordsSent.add(records.getString(i));

        launch.launchedAtElapsed = json.getLong("launchedAtElapsed");
        launch.returnedAtElapsed = json.getLong("returnedAtElapsed");
        launch.launchError = optString(json, "launchError");
        launch.returned = json.getBoolean("returned");
        launch.resultCode = json.getInt("resultCode");
        launch.hadResultIntent = json.optBoolean("hadResultIntent");

        JSONArray raw = json.getJSONArray("rawExtras");
        for (int i = 0; i < raw.length(); i++) {
            JSONObject extra = raw.getJSONObject(i);
            launch.rawExtras.put(
                    extra.getString("key"),
                    new RawExtra(
                            extra.getString("type"),
                            extra.getString("text"),
                            extra.getInt("utf8Bytes")));
        }

        JSONObject kept = json.getJSONObject("kept");
        launch.keptOutcome = optString(kept, "contentSessionOutcome");
        launch.keptForegroundMs = kept.optLong("foregroundDurationInMs");
        launch.keptAdditionalData = optString(kept, "additionalData");
        launch.keptErrorDetails = optString(kept, "errorDetails");
        launch.keptProgressRecord = optString(kept, "progressRecord");
        launch.resultVersion = kept.has("resultVersion") ? kept.getInt("resultVersion") : null;
        launch.outcomeAsReceived = optString(kept, "outcomeAsReceived");

        JSONArray findings = json.getJSONArray("findings");
        for (int i = 0; i < findings.length(); i++) {
            JSONObject finding = findings.getJSONObject(i);
            Check check = checkOrNull(finding.getString("check"));
            if (check == null) continue;
            launch.findings.add(
                    new Finding(
                            check,
                            Level.valueOf(finding.getString("level")),
                            finding.getString("message")));
        }
        JSONArray passed = json.getJSONArray("passed");
        for (int i = 0; i < passed.length(); i++) {
            Check check = checkOrNull(passed.getString(i));
            if (check != null) launch.passed.add(check);
        }
        return launch;
    }

    // Helpers.

    @Nullable
    private static Check checkOrNull(@NonNull String name) {
        try {
            return Check.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null; // A check that a later version of the test tool removed.
        }
    }

    private static void putNullable(
            @NonNull JSONObject json, @NonNull String key, @Nullable String value)
            throws JSONException {
        if (value != null) json.put(key, value);
    }

    @Nullable
    private static String optString(@NonNull JSONObject json, @NonNull String key) {
        return json.isNull(key) ? null : json.optString(key, null);
    }
}
