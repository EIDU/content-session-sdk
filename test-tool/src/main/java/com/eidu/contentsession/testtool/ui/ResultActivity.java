package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Format;
import com.eidu.contentsession.testtool.check.Level;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.RawExtra;
import com.eidu.contentsession.testtool.model.SimulatedSchool;
import com.eidu.contentsession.testtool.store.StateJson;
import com.eidu.contentsession.testtool.store.StateStore;
import com.eidu.integration.ContentSessionLimits;
import com.eidu.integration.RunContentSessionResult;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** What came back from one launch: findings first, then every value. */
public class ResultActivity extends Activity {

    private static final String EXTRA_LAUNCH_ID = "launchId";

    private static final Set<String> KNOWN_EXTRAS =
            new HashSet<>(
                    Arrays.asList(
                            RunContentSessionResult.VERSION_EXTRA,
                            RunContentSessionResult.OUTCOME_EXTRA,
                            RunContentSessionResult.FOREGROUND_DURATION_EXTRA,
                            RunContentSessionResult.ADDITIONAL_DATA_EXTRA,
                            RunContentSessionResult.ERROR_DETAILS_EXTRA,
                            RunContentSessionResult.PROGRESS_RECORD_EXTRA));

    public static void open(@NonNull Context context, @NonNull String launchId) {
        context.startActivity(
                new Intent(context, ResultActivity.class).putExtra(EXTRA_LAUNCH_ID, launchId));
    }

    /** The action bar's Up arrow goes back to the screen this one was opened from. */
    @Override
    public boolean onNavigateUp() {
        finish();
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Result");
        LaunchRecord launch =
                SimulatedSchool.launch(
                        StateStore.get(this).state(), getIntent().getStringExtra(EXTRA_LAUNCH_ID));
        LinearLayout page = Ui.page(this);
        if (launch == null) {
            Ui.body(page, "This launch is no longer in the history.");
            return;
        }
        setTitle("Result: " + launch.appLabel);
        renderSummary(page, launch);
        renderFindings(page, launch);
        if (launch.returned) renderValues(page, launch);
        renderRequest(page, launch);

        Ui.primaryButton(
                page, "Launch again", v -> AppActivity.open(this, launch.packageName, true));
        Ui.secondaryButton(
                page,
                "Change launch settings",
                v -> AppActivity.open(this, launch.packageName, false));
        LinearLayout buttons = Ui.row(this);
        page.addView(buttons, Ui.matchWidth());
        Ui.button(buttons, "Share as JSON", v -> share(launch));
        Ui.button(buttons, "History", v -> HistoryActivity.open(this, launch.packageName));
    }

    private void renderSummary(@NonNull LinearLayout page, @NonNull LaunchRecord launch) {
        LinearLayout card = Ui.card(page);
        if (launch.launchError != null) {
            Ui.title(card, "The app didn't start");
        } else if (!launch.returned) {
            Ui.title(card, "No result yet");
        } else {
            Ui.title(card, launch.keptOutcome == null ? "No outcome" : launch.keptOutcome);
        }
        int errors = 0;
        int warnings = 0;
        int near = 0;
        for (Finding finding : launch.findings)
            if (finding.level == Level.Error) errors++;
            else if (finding.level == Level.Warning) warnings++;
            else near++;
        if (errors + warnings + near == 0) {
            Ui.text(card, "✓  No problems found", 15, Ui.PASSED);
        } else {
            Ui.text(
                    card,
                    Ui.count(errors, "error", null)
                            + " · "
                            + Ui.count(warnings, "warning", null)
                            + " · "
                            + near
                            + " near limit",
                    15,
                    errors > 0 ? Ui.ERROR : warnings > 0 ? Ui.WARNING : Ui.NEAR_LIMIT);
        }
        Ui.muted(
                card,
                launch.learnerName
                        + " on "
                        + launch.deviceName
                        + " · "
                        + DateFormat.getMediumDateFormat(this).format(launch.launchedAtWallClock)
                        + " "
                        + DateFormat.getTimeFormat(this).format(launch.launchedAtWallClock));
    }

    private void renderFindings(@NonNull LinearLayout page, @NonNull LaunchRecord launch) {
        if (!launch.findings.isEmpty()) {
            LinearLayout card = Ui.card(page);
            Ui.heading(card, "Findings");
            Ui.muted(card, "Tap a finding to see what it means and how to fix it.");
            for (Finding finding : launch.findings) Ui.finding(card, finding);
        }
        if (!launch.passed.isEmpty()) {
            LinearLayout card = Ui.card(page);
            Ui.heading(card, "Passed");
            for (Check check : launch.passed) Ui.passed(card, check);
            Ui.muted(
                            card,
                            "Some rules can't be seen in a result, such as working offline or the"
                                    + " exit control. Help lists them to try by hand.")
                    .setPadding(0, Ui.dp(this, 6), 0, 0);
        }
    }

    private void renderValues(@NonNull LinearLayout page, @NonNull LaunchRecord launch) {
        LinearLayout card = Ui.card(page);
        Ui.heading(card, "What came back");
        if (!launch.hadResultIntent) {
            Ui.body(
                    card,
                    "Result code "
                            + launch.resultCode
                            + " and no result intent. The school app records this as Error.");
        }

        // Outcome.
        Ui.field(card, "Outcome", launch.keptOutcome == null ? "none" : launch.keptOutcome);
        if (launch.outcomeAsReceived != null
                && !launch.outcomeAsReceived.equals(launch.keptOutcome))
            Ui.muted(card, "Received \"" + launch.outcomeAsReceived + "\", recorded as Error.");
        else if (launch.outcomeAsReceived == null && launch.hadResultIntent)
            Ui.muted(
                    card,
                    "Received: " + describeRaw(launch, RunContentSessionResult.OUTCOME_EXTRA));

        // Times.
        Ui.divider(card);
        Ui.field(card, "Foreground time", Format.duration(launch.keptForegroundMs));
        RawExtra rawForeground =
                launch.rawExtras.get(RunContentSessionResult.FOREGROUND_DURATION_EXTRA);
        if (rawForeground == null
                || !"Long".equals(rawForeground.type)
                || !String.valueOf(launch.keptForegroundMs).equals(rawForeground.text))
            Ui.muted(
                    card,
                    "Received: "
                            + describeRaw(launch, RunContentSessionResult.FOREGROUND_DURATION_EXTRA)
                            + ". The value above is what the school app keeps.");
        Ui.field(card, "Remaining time sent", Format.duration(launch.remainingMs));
        Ui.field(card, "Inactivity timeout sent", Format.duration(launch.inactivityMs));
        Ui.field(card, "Launch to result", Format.duration(launch.wallClockMs()));
        Ui.field(
                card,
                "Contract version",
                launch.resultVersion == null
                        ? "missing ("
                                + describeRaw(launch, RunContentSessionResult.VERSION_EXTRA)
                                + ")"
                        : String.valueOf(launch.resultVersion));

        // The three strings.
        stringValue(
                card,
                launch,
                "additionalData",
                RunContentSessionResult.ADDITIONAL_DATA_EXTRA,
                launch.keptAdditionalData,
                ContentSessionLimits.MAX_ADDITIONAL_DATA_BYTES,
                true);
        stringValue(
                card,
                launch,
                "errorDetails",
                RunContentSessionResult.ERROR_DETAILS_EXTRA,
                launch.keptErrorDetails,
                ContentSessionLimits.MAX_ERROR_DETAILS_BYTES,
                false);
        stringValue(
                card,
                launch,
                "progressRecord",
                RunContentSessionResult.PROGRESS_RECORD_EXTRA,
                launch.keptProgressRecord,
                ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES,
                true);
        if (launch.keptProgressRecord != null)
            Ui.muted(
                    card,
                    "Stored on "
                            + launch.deviceName
                            + " for "
                            + launch.learnerName
                            + ", not synced yet. It's sent at the next launch on that device.");

        // Extras the spec doesn't define.
        boolean first = true;
        for (Map.Entry<String, RawExtra> extra : launch.rawExtras.entrySet()) {
            if (KNOWN_EXTRAS.contains(extra.getKey())) continue;
            if (first) {
                Ui.divider(card);
                Ui.muted(card, "Other extras, which the school app ignores:");
                first = false;
            }
            Ui.code(
                    card,
                    extra.getKey() + " (" + extra.getValue().type + "): " + extra.getValue().text);
        }
    }

    private void stringValue(
            @NonNull LinearLayout card,
            @NonNull LaunchRecord launch,
            @NonNull String name,
            @NonNull String key,
            @Nullable String kept,
            int limit,
            boolean json) {
        Ui.divider(card);
        RawExtra raw = launch.rawExtras.get(key);
        if (kept == null && raw == null) {
            Ui.field(card, name, "not returned");
            return;
        }
        if (kept == null) {
            Ui.field(card, name, "dropped by the school app");
            Ui.muted(card, "Received: " + describeRaw(launch, key));
            Ui.code(card, shorten(raw.text));
            return;
        }
        int size = ContentSessionLimits.utf8SizeInBytes(kept);
        Ui.field(card, name, Format.bytes(size, limit));
        if (raw != null && raw.utf8Bytes > size)
            Ui.muted(card, "Received " + Format.bytes(raw.utf8Bytes) + "; shortened to the limit.");
        Ui.code(card, json ? pretty(kept) : kept);
        Ui.button(card, "Copy " + name, v -> Ui.copy(this, name, kept));
    }

    private void renderRequest(@NonNull LinearLayout page, @NonNull LaunchRecord launch) {
        LinearLayout card = Ui.card(page);
        Ui.heading(card, "What was sent");
        Ui.field(card, "App", launch.packageName);
        Ui.field(card, "Activity", launch.activityName);
        Ui.field(card, "contentSessionId", launch.contentSessionId);
        Ui.field(
                card,
                "remainingForegroundTimeInMs",
                launch.remainingMs + " (" + Format.duration(launch.remainingMs) + ")");
        Ui.field(
                card,
                "inactivityTimeoutInMs",
                launch.inactivityMs + " (" + Format.duration(launch.inactivityMs) + ")");
        Ui.field(card, "learningScopes.grade", launch.grade == null ? "none" : launch.grade);
        Ui.field(
                card,
                "progressRecords",
                Ui.count(launch.recordsSent.size(), "record", null) + ", oldest first");
        for (int i = 0; i < launch.recordsSent.size(); i++)
            Ui.code(card, "#" + (i + 1) + "  " + shorten(launch.recordsSent.get(i)));
        if (launch.launchError != null) {
            Ui.divider(card);
            Ui.muted(card, "Android's error:");
            Ui.code(card, launch.launchError);
        }
    }

    private void share(@NonNull LaunchRecord launch) {
        String json;
        try {
            json = StateJson.writeLaunch(launch).toString(2);
        } catch (JSONException e) {
            Ui.toast(this, "Couldn't write the launch as JSON.");
            return;
        }
        Intent send =
                new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Content session test: " + launch.appLabel)
                        .putExtra(Intent.EXTRA_TEXT, json);
        startActivity(Intent.createChooser(send, "Share the launch and its result"));
    }

    @NonNull
    private static String describeRaw(@NonNull LaunchRecord launch, @NonNull String key) {
        RawExtra raw = launch.rawExtras.get(key);
        if (raw == null) return "nothing";
        return "a "
                + raw.type
                + (raw.utf8Bytes >= 0
                        ? " of " + Format.bytes(raw.utf8Bytes)
                        : " (" + shorten(raw.text) + ")");
    }

    @NonNull
    private static String shorten(@NonNull String text) {
        return text.length() > 2_000 ? text.substring(0, 2_000) + "… (shortened here)" : text;
    }

    /** Pretty-prints JSON objects and arrays; anything else is shown as it is. */
    @NonNull
    static String pretty(@NonNull String value) {
        try {
            Object parsed = new JSONTokener(value).nextValue();
            if (parsed instanceof JSONObject) return ((JSONObject) parsed).toString(2);
            if (parsed instanceof JSONArray) return ((JSONArray) parsed).toString(2);
        } catch (JSONException e) {
            // Not JSON: show it as it is.
        }
        return value;
    }
}
