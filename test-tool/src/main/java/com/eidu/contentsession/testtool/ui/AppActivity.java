package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.Launches;
import com.eidu.contentsession.testtool.SessionApps;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Format;
import com.eidu.contentsession.testtool.model.AppSettings;
import com.eidu.contentsession.testtool.model.Device;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.Learner;
import com.eidu.contentsession.testtool.model.SimulatedSchool;
import com.eidu.contentsession.testtool.model.StoredRecord;
import com.eidu.contentsession.testtool.model.TestToolState;
import com.eidu.contentsession.testtool.store.StateStore;
import com.eidu.integration.ContentSessionLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One app's launch settings: learner, device, grade, times and progress records. */
public class AppActivity extends Activity {

    static final String EXTRA_PACKAGE = "packageName";
    static final String EXTRA_LAUNCH_NOW = "launchNow";

    private static final int REQUEST_LAUNCH = 1;

    private static final String[] GRADES = {
        null, "PP1", "PP2", "Grade1", "Grade2", "Grade3", "Grade4", "Grade5", "Grade6", "Grade7",
        "Grade8", "Grade9", "Grade10", "Grade11", "Grade12"
    };
    private static final long[] REMAINING_PRESETS = {30 * 60_000L, 5 * 60_000L, 60_000L};
    private static final long[] INACTIVITY_PRESETS = {2 * 60_000L, 30_000L};

    /** Called with the index of the option picked in a spinner. */
    private interface OnPick {
        void pick(int index);
    }

    /** Called with a number typed into a dialog. */
    private interface OnNumber {
        void number(long value);
    }

    /** Called with text typed into a dialog. */
    private interface OnText {
        void text(@NonNull String value);
    }

    private String packageName;
    private StateStore store;
    @Nullable private SessionApps.App app;
    private boolean launchRequested;

    /** Opens the App screen for a package; with {@code launchNow}, launches straight away. */
    public static void open(
            @NonNull Context context, @NonNull String packageName, boolean launchNow) {
        Intent intent =
                new Intent(context, AppActivity.class)
                        .putExtra(EXTRA_PACKAGE, packageName)
                        .putExtra(EXTRA_LAUNCH_NOW, launchNow)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(intent);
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
        packageName = getIntent().getStringExtra(EXTRA_PACKAGE);
        store = StateStore.get(this);
        launchRequested =
                savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_LAUNCH_NOW, false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        packageName = intent.getStringExtra(EXTRA_PACKAGE);
        launchRequested = intent.getBooleanExtra(EXTRA_LAUNCH_NOW, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        app = SessionApps.inspect(this, packageName);
        setTitle(app == null ? packageName : app.label);
        render();
        if (launchRequested) {
            launchRequested = false;
            launch();
        }
    }

    private TestToolState state() {
        return store.state();
    }

    private void changed() {
        store.save();
        render();
    }

    // Rendering.

    private void render() {
        LinearLayout page = Ui.page(this);
        SessionApps.App app = this.app;
        if (app == null) {
            LinearLayout card = Ui.card(page);
            Ui.heading(card, "Not installed");
            Ui.body(card, packageName + " isn't installed on this device any more.");
            return;
        }
        TestToolState state = state();
        AppSettings settings = SimulatedSchool.settings(state, packageName);
        Learner learner = SimulatedSchool.learner(state, settings.learnerId);
        Device device = SimulatedSchool.device(state, settings.deviceName);
        if (learner == null || device == null) return; // settings() makes sure both exist.

        renderManifest(page, app);
        renderLaunchSettings(page, state, settings, learner, device);
        renderRecords(page, state, learner, device);

        Ui.primaryButton(page, "Launch " + app.label, v -> launch());
        LinearLayout buttons = Ui.row(this);
        page.addView(buttons, Ui.matchWidth());
        Ui.button(buttons, "History", v -> HistoryActivity.open(this, packageName));
        Ui.button(buttons, "Help", v -> HelpActivity.open(this, null));
    }

    private void renderManifest(@NonNull LinearLayout page, @NonNull SessionApps.App app) {
        LinearLayout card = Ui.card(page);
        Ui.title(card, app.label);
        Ui.muted(card, app.packageName);
        String activity = app.activityName();
        Ui.muted(card, "Session activity: " + (activity == null ? "none" : activity));
        Ui.divider(card);
        if (app.manifest.findings.isEmpty()) {
            Ui.text(card, "✓  Manifest entry looks right", 14, Ui.PASSED);
        } else {
            Ui.heading(card, "Manifest");
            for (Finding finding : app.manifest.findings) Ui.finding(card, finding);
        }
        for (Check check : app.manifest.passed) Ui.passed(card, check);
    }

    private void renderLaunchSettings(
            @NonNull LinearLayout page,
            @NonNull TestToolState state,
            @NonNull AppSettings settings,
            @NonNull Learner learner,
            @NonNull Device device) {
        LinearLayout card = Ui.card(page);
        Ui.heading(card, "Launch settings");

        // Learner.
        List<String> learnerNames = new ArrayList<>();
        int learnerIndex = 0;
        for (int i = 0; i < state.learners.size(); i++) {
            learnerNames.add(state.learners.get(i).name);
            if (state.learners.get(i).id.equals(learner.id)) learnerIndex = i;
        }
        spinner(
                card,
                "Test learner",
                learnerNames,
                learnerIndex,
                index -> {
                    settings.learnerId = state.learners.get(index).id;
                    changed();
                });
        LinearLayout learnerButtons = Ui.row(this);
        card.addView(learnerButtons, Ui.matchWidth());
        Ui.button(
                learnerButtons,
                "Add",
                v ->
                        askText(
                                "New test learner",
                                "",
                                false,
                                name -> {
                                    settings.learnerId = SimulatedSchool.addLearner(state, name).id;
                                    changed();
                                }));
        Ui.button(
                learnerButtons,
                "Rename",
                v ->
                        askText(
                                "Rename " + learner.name,
                                learner.name,
                                false,
                                name -> {
                                    if (!name.trim().isEmpty()) learner.name = name.trim();
                                    changed();
                                }));
        Ui.button(
                learnerButtons,
                "Delete",
                v ->
                        new AlertDialog.Builder(this)
                                .setTitle("Delete " + learner.name + "?")
                                .setMessage(
                                        "Their progress records on every simulated device and"
                                                + " the server are deleted too.")
                                .setPositiveButton(
                                        "Delete",
                                        (dialog, which) -> {
                                            SimulatedSchool.deleteLearner(state, learner.id);
                                            changed();
                                        })
                                .setNegativeButton("Cancel", null)
                                .show());
        Ui.muted(
                card,
                "Learners exist only in the test tool, to keep progress records apart. The launch"
                        + " never tells your app who the learner is.");
        Ui.divider(card);

        // Device and sync.
        List<String> deviceNames = new ArrayList<>();
        int deviceIndex = 0;
        for (int i = 0; i < state.devices.size(); i++) {
            deviceNames.add(state.devices.get(i).name);
            if (state.devices.get(i).name.equals(device.name)) deviceIndex = i;
        }
        spinner(
                card,
                "Simulated device",
                deviceNames,
                deviceIndex,
                index -> {
                    settings.deviceName = state.devices.get(index).name;
                    changed();
                });
        for (Device each : state.devices) {
            List<StoredRecord> records = SimulatedSchool.records(each, learner.id, packageName);
            int unsynced = 0;
            for (StoredRecord record : records) if (!record.synced) unsynced++;
            LinearLayout row = Ui.row(this);
            card.addView(row, Ui.matchWidth());
            TextView status = new TextView(this);
            status.setText(
                    each.name
                            + ": "
                            + Ui.count(records.size(), "record", null)
                            + (unsynced > 0 ? ", " + unsynced + " not synced" : ", all synced"));
            status.setTextColor(each == device ? Ui.TEXT : Ui.MUTED);
            row.addView(
                    status,
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            Ui.button(
                    row,
                    "Sync",
                    v -> {
                        SimulatedSchool.SyncResult result = SimulatedSchool.sync(state, each);
                        Ui.toast(
                                this,
                                each.name
                                        + " synced: sent "
                                        + Ui.count(result.pushed, "record", null)
                                        + ", received "
                                        + result.pulled
                                        + ".");
                        changed();
                    });
        }
        List<StoredRecord> onServer =
                state.server.get(SimulatedSchool.key(learner.id, packageName));
        Ui.muted(
                card,
                "Server: "
                        + Ui.count(onServer == null ? 0 : onServer.size(), "record", null)
                        + ". A record written on one device reaches another only after the first"
                        + " syncs and then the second does, as in a school.");
        Ui.divider(card);

        // Grade.
        List<String> gradeLabels = new ArrayList<>();
        int gradeIndex = 0;
        for (int i = 0; i < GRADES.length; i++) {
            gradeLabels.add(GRADES[i] == null ? "None (no grade sent)" : GRADES[i]);
            if (GRADES[i] == null ? settings.grade == null : GRADES[i].equals(settings.grade))
                gradeIndex = i;
        }
        spinner(
                card,
                "Grade",
                gradeLabels,
                gradeIndex,
                index -> {
                    settings.grade = GRADES[index];
                    changed();
                });

        // Times.
        timeSpinner(
                card,
                "Remaining time",
                REMAINING_PRESETS,
                settings.remainingMs,
                value -> {
                    settings.remainingMs = value;
                    changed();
                });
        timeSpinner(
                card,
                "Inactivity timeout",
                INACTIVITY_PRESETS,
                settings.inactivityMs,
                value -> {
                    settings.inactivityMs = value;
                    changed();
                });
    }

    private void renderRecords(
            @NonNull LinearLayout page,
            @NonNull TestToolState state,
            @NonNull Learner learner,
            @NonNull Device device) {
        LinearLayout card = Ui.card(page);
        List<StoredRecord> records = SimulatedSchool.records(device, learner.id, packageName);
        int max = ContentSessionLimits.MAX_PROGRESS_RECORDS;
        int notSent = Math.max(0, records.size() - max);
        Ui.heading(card, "Progress records to send");
        Ui.muted(
                card,
                learner.name
                        + " on "
                        + device.name
                        + ": "
                        + Math.min(records.size(), max)
                        + " of "
                        + max
                        + " records will be sent, oldest first."
                        + (notSent > 0
                                ? " The " + notSent + " oldest aren't sent, as in the school app."
                                : ""));
        if (records.isEmpty())
            Ui.body(card, "None yet: this is a new learner on this device.").setPadding(0, 8, 0, 8);
        for (int i = 0; i < records.size(); i++) {
            StoredRecord record = records.get(i);
            Ui.divider(card);
            int size = ContentSessionLimits.utf8SizeInBytes(record.record);
            Ui.muted(
                    card,
                    "#"
                            + (i + 1)
                            + " · "
                            + Format.bytes(size, ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES)
                            + " · "
                            + (record.synced ? "synced" : "not synced")
                            + " · "
                            + (record.contentSessionId.startsWith("manual-")
                                    ? "added by hand"
                                    : "returned by a launch")
                            + (i < notSent ? " · not sent" : ""));
            String text = record.record;
            Ui.code(card, text.length() > 400 ? text.substring(0, 400) + "…" : text);
            LinearLayout buttons = Ui.row(this);
            card.addView(buttons, Ui.matchWidth());
            Ui.button(
                    buttons,
                    "Edit",
                    v ->
                            askRecord(
                                    "Edit record #" + (records.indexOf(record) + 1),
                                    record.record,
                                    value -> {
                                        SimulatedSchool.editRecord(
                                                state,
                                                device,
                                                learner.id,
                                                packageName,
                                                record.contentSessionId,
                                                value);
                                        changed();
                                    }));
            Ui.button(
                    buttons,
                    "Delete",
                    v -> {
                        SimulatedSchool.deleteRecord(
                                state, device, learner.id, packageName, record.contentSessionId);
                        changed();
                    });
        }
        Ui.divider(card);
        Ui.button(
                card,
                "Add a record",
                v ->
                        askRecord(
                                "Add a progress record",
                                "",
                                value -> {
                                    SimulatedSchool.addRecord(
                                            device,
                                            learner.id,
                                            packageName,
                                            "manual-" + UUID.randomUUID(),
                                            value,
                                            System.currentTimeMillis());
                                    changed();
                                }));
        Ui.muted(
                card,
                "Edits and deletions apply to this device and the server. Added records count as"
                        + " the newest and aren't synced yet.");
    }

    // Launching.

    private void launch() {
        SessionApps.App app = this.app;
        if (app == null) return;
        String activityName = app.activityName();
        if (activityName == null) {
            Ui.toast(this, "This app has no session activity to launch.");
            return;
        }
        TestToolState state = state();
        AppSettings settings = SimulatedSchool.settings(state, packageName);
        Learner learner = SimulatedSchool.learner(state, settings.learnerId);
        Device device = SimulatedSchool.device(state, settings.deviceName);
        if (learner == null || device == null) return;
        LaunchRecord launch =
                Launches.prepare(
                        packageName,
                        activityName,
                        app.label,
                        learner.id,
                        learner.name,
                        device.name,
                        settings.remainingMs,
                        settings.inactivityMs,
                        settings.grade,
                        SimulatedSchool.recordsToSend(device, learner.id, packageName));
        Intent intent;
        try {
            intent = Launches.intent(launch);
        } catch (IllegalArgumentException e) {
            Ui.toast(this, "Can't build the launch: " + e.getMessage());
            return;
        }
        launch.launchedAtElapsed = SystemClock.elapsedRealtime();
        state.pending = launch;
        store.save();
        try {
            startActivityForResult(intent, REQUEST_LAUNCH);
        } catch (ActivityNotFoundException | SecurityException e) {
            Launches.failToStart(launch, e);
            state.pending = null;
            SimulatedSchool.addLaunch(state, launch);
            store.save();
            ResultActivity.open(this, launch.id);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_LAUNCH) return;
        long returnedAt = SystemClock.elapsedRealtime();
        TestToolState state = state();
        LaunchRecord launch = state.pending;
        if (launch == null) {
            Ui.toast(this, "A result arrived, but no launch was waiting for it.");
            return;
        }
        state.pending = null;
        Launches.complete(launch, resultCode, data, returnedAt);
        SimulatedSchool.addLaunch(state, launch);
        Device device = SimulatedSchool.device(state, launch.deviceName);
        if (launch.keptProgressRecord != null && device != null)
            SimulatedSchool.addRecord(
                    device,
                    launch.learnerId,
                    launch.packageName,
                    launch.contentSessionId,
                    launch.keptProgressRecord,
                    System.currentTimeMillis());
        store.save();
        ResultActivity.open(this, launch.id);
    }

    // Controls and dialogs.

    private void spinner(
            @NonNull LinearLayout parent,
            @NonNull String label,
            @NonNull List<String> options,
            int selected,
            @NonNull OnPick onPick) {
        Ui.muted(parent, label).setPadding(0, Ui.dp(this, 6), 0, 0);
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected, false);
        spinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            AdapterView<?> parentView, View view, int position, long id) {
                        if (position != selected) onPick.pick(position);
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parentView) {}
                });
        parent.addView(spinner, Ui.matchWidth());
    }

    private void timeSpinner(
            @NonNull LinearLayout parent,
            @NonNull String label,
            @NonNull long[] presets,
            long current,
            @NonNull OnNumber onValue) {
        List<String> options = new ArrayList<>();
        List<Long> values = new ArrayList<>();
        int selected = -1;
        for (long preset : presets) {
            if (preset == current) selected = values.size();
            options.add(Format.duration(preset));
            values.add(preset);
        }
        if (selected < 0) {
            selected = values.size();
            options.add("Custom: " + Format.duration(current));
            values.add(current);
        }
        int custom = options.size();
        options.add("Custom…");
        spinner(
                parent,
                label,
                options,
                selected,
                index -> {
                    if (index == custom) askSeconds(label + " in seconds", current / 1000, onValue);
                    else onValue.number(values.get(index));
                });
    }

    private void askSeconds(@NonNull String title, long current, @NonNull OnNumber onValue) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(current));
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(padded(input))
                .setPositiveButton(
                        "OK",
                        (dialog, which) -> {
                            try {
                                long seconds = Long.parseLong(input.getText().toString().trim());
                                onValue.number(Math.max(0, seconds) * 1000);
                            } catch (NumberFormatException e) {
                                Ui.toast(this, "Enter a whole number of seconds.");
                                render();
                            }
                        })
                .setNegativeButton("Cancel", (dialog, which) -> render())
                .setOnCancelListener(dialog -> render())
                .show();
    }

    private void askText(
            @NonNull String title,
            @NonNull String current,
            boolean multiLine,
            @NonNull OnText onText) {
        EditText input = new EditText(this);
        input.setText(current);
        if (multiLine) {
            input.setInputType(
                    InputType.TYPE_CLASS_TEXT
                            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            input.setMinLines(4);
            input.setTypeface(android.graphics.Typeface.MONOSPACE);
        } else {
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            input.setSingleLine(true);
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(padded(input))
                .setPositiveButton(
                        "Save", (dialog, which) -> onText.text(input.getText().toString()))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void askRecord(@NonNull String title, @NonNull String current, @NonNull OnText onText) {
        askText(
                title,
                current,
                true,
                value -> {
                    int size = ContentSessionLimits.utf8SizeInBytes(value);
                    if (size > ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES) {
                        Ui.toast(
                                this,
                                "That record is "
                                        + Format.bytes(
                                                size,
                                                ContentSessionLimits.MAX_PROGRESS_RECORD_BYTES)
                                        + ". The school app never sends a record over 2 KB.");
                        return;
                    }
                    onText.text(value);
                });
    }

    @NonNull
    private View padded(@NonNull View view) {
        LinearLayout frame = Ui.column(this);
        int padding = Ui.dp(this, 20);
        frame.setPadding(padding, Ui.dp(this, 8), padding, 0);
        frame.addView(view, Ui.matchWidth());
        return frame;
    }
}
