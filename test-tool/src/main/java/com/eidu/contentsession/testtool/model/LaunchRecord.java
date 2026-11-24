package com.eidu.contentsession.testtool.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One launch: what was sent, what came back, and what the checks found. */
public final class LaunchRecord {

    // What was launched, and for whom.
    @NonNull public String id = "";
    @NonNull public String packageName = "";
    @NonNull public String activityName = "";
    @NonNull public String appLabel = "";
    @NonNull public String learnerId = "";
    @NonNull public String learnerName = "";
    @NonNull public String deviceName = "";

    /** The phone's clock at launch, for showing in History. */
    public long launchedAtWallClock;

    // The request.
    @NonNull public String contentSessionId = "";
    public long remainingMs;
    public long inactivityMs;
    @Nullable public String grade;
    @NonNull public List<String> recordsSent = new ArrayList<>();

    // Times from SystemClock.elapsedRealtime(), which keeps counting if the test tool's process
    // dies while the app is open.
    public long launchedAtElapsed;
    public long returnedAtElapsed = -1;

    // What came back.
    /** Why Android couldn't start the activity, or null if it started. */
    @Nullable public String launchError;

    /** Whether a result arrived; false while the app is open and after a launch error. */
    public boolean returned;

    public int resultCode;

    /** Whether the app returned a result intent at all. */
    public boolean hadResultIntent;

    /** The result intent's extras exactly as received, in order. */
    @NonNull public Map<String, RawExtra> rawExtras = new LinkedHashMap<>();

    // What the library's reader kept.
    @Nullable public String keptOutcome;
    public long keptForegroundMs;
    @Nullable public String keptAdditionalData;
    @Nullable public String keptErrorDetails;
    @Nullable public String keptProgressRecord;
    @Nullable public Integer resultVersion;
    @Nullable public String outcomeAsReceived;

    // The checks.
    @NonNull public List<Finding> findings = new ArrayList<>();
    @NonNull public List<Check> passed = new ArrayList<>();

    /** The time from launch to result, or -1 if no result arrived. */
    public long wallClockMs() {
        return returned ? Math.max(0, returnedAtElapsed - launchedAtElapsed) : -1;
    }
}
