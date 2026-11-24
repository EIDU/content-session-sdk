package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Format;
import com.eidu.contentsession.testtool.check.Level;
import com.eidu.contentsession.testtool.model.LaunchRecord;
import com.eidu.contentsession.testtool.model.TestToolState;
import com.eidu.contentsession.testtool.store.StateStore;

/** Past launches, newest first, for one app or for all of them. */
public class HistoryActivity extends Activity {

    private static final String EXTRA_PACKAGE = "packageName";

    /** Opens the history of one app, or of every app if {@code packageName} is null. */
    public static void open(@NonNull Context context, @Nullable String packageName) {
        context.startActivity(
                new Intent(context, HistoryActivity.class).putExtra(EXTRA_PACKAGE, packageName));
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
        setTitle("History");
    }

    @Override
    protected void onResume() {
        super.onResume();
        String packageName = getIntent().getStringExtra(EXTRA_PACKAGE);
        TestToolState state = StateStore.get(this).state();
        LinearLayout page = Ui.page(this);
        Ui.muted(
                page,
                "The last " + TestToolState.MAX_LAUNCHES + " launches are kept, newest first.");
        int shown = 0;
        for (int i = state.launches.size() - 1; i >= 0; i--) {
            LaunchRecord launch = state.launches.get(i);
            if (packageName != null && !packageName.equals(launch.packageName)) continue;
            shown++;
            LinearLayout card = Ui.card(page);
            card.setOnClickListener(v -> ResultActivity.open(this, launch.id));
            Ui.heading(
                    card,
                    launch.appLabel
                            + ": "
                            + (launch.launchError != null
                                    ? "didn't start"
                                    : launch.keptOutcome == null
                                            ? "no result"
                                            : launch.keptOutcome));
            Ui.muted(
                    card,
                    DateFormat.getMediumDateFormat(this).format(launch.launchedAtWallClock)
                            + " "
                            + DateFormat.getTimeFormat(this).format(launch.launchedAtWallClock)
                            + " · "
                            + launch.learnerName
                            + " on "
                            + launch.deviceName
                            + (launch.returned
                                    ? " · " + Format.duration(launch.keptForegroundMs) + " in front"
                                    : ""));
            int errors = 0;
            int warnings = 0;
            int near = 0;
            for (Finding finding : launch.findings)
                if (finding.level == Level.Error) errors++;
                else if (finding.level == Level.Warning) warnings++;
                else near++;
            if (errors + warnings + near == 0) Ui.text(card, "✓  No problems found", 13, Ui.PASSED);
            else
                Ui.text(
                        card,
                        Ui.count(errors, "error", null)
                                + " · "
                                + Ui.count(warnings, "warning", null)
                                + " · "
                                + near
                                + " near limit",
                        13,
                        errors > 0 ? Ui.ERROR : warnings > 0 ? Ui.WARNING : Ui.NEAR_LIMIT);
        }
        if (shown == 0) Ui.body(page, "No launches yet.");
    }
}
