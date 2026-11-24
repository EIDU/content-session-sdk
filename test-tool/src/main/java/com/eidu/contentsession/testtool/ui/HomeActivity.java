package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.LinearLayout;
import com.eidu.contentsession.testtool.R;
import com.eidu.contentsession.testtool.SessionApps;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Level;
import java.util.List;

/** Lists the installed apps that declare the session launch, with their manifest findings. */
public class HomeActivity extends Activity {

    private static final int MENU_HELP = 1;
    private static final int MENU_HISTORY = 2;

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        LinearLayout page = Ui.page(this);
        Ui.muted(
                page,
                "Launches a learning app's content session the way the Trellis school app does,"
                        + " and shows what comes back. Install your app on this device, then pick"
                        + " it below.");
        Ui.text(page, "", 6, Ui.MUTED);

        List<SessionApps.App> apps = SessionApps.find(this);
        if (apps.isEmpty()) {
            LinearLayout card = Ui.card(page);
            Ui.heading(card, "No session apps on this device");
            Ui.body(
                    card,
                    "No installed app declares the session launch. Install your app, and make"
                            + " sure exactly one activity has this in AndroidManifest.xml:");
            Ui.code(
                    card,
                    "<activity\n"
                            + "    android:name=\".SessionActivity\"\n"
                            + "    android:exported=\"true\">\n"
                            + "    <intent-filter>\n"
                            + "        <action android:name=\"com.eidu.integration.LAUNCH_CONTENT_SESSION\" />\n"
                            + "        <category android:name=\"android.intent.category.DEFAULT\" />\n"
                            + "    </intent-filter>\n"
                            + "</activity>");
            Ui.muted(
                    card,
                    "The README of EIDU/content-session-sdk explains the rest. The demo app on"
                            + " the same release is a working example.");
            return;
        }

        Ui.heading(page, apps.size() == 1 ? "1 session app" : apps.size() + " session apps");
        for (SessionApps.App app : apps) {
            LinearLayout card = Ui.card(page);
            card.setOnClickListener(v -> AppActivity.open(this, app.packageName, false));
            Ui.title(card, app.label);
            Ui.muted(card, app.packageName);
            Ui.text(card, "Open launch settings ›", 13, Ui.NEAR_LIMIT);
            int errors = 0;
            int warnings = 0;
            for (Finding finding : app.manifest.findings)
                if (finding.level == Level.Error) errors++;
                else warnings++;
            if (errors == 0 && warnings == 0) {
                Ui.text(card, "✓  Manifest entry looks right", 14, Ui.PASSED)
                        .setPadding(0, 8, 0, 0);
            } else {
                Ui.text(
                                card,
                                "Manifest: "
                                        + Ui.count(errors, "error", null)
                                        + ", "
                                        + Ui.count(warnings, "warning", null),
                                14,
                                errors > 0 ? Ui.ERROR : Ui.WARNING)
                        .setPadding(0, 8, 0, 0);
                for (Finding finding : app.manifest.findings) Ui.finding(card, finding);
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, MENU_HISTORY, 0, "History");
        menu.add(0, MENU_HELP, 1, "Help");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_HELP) {
            HelpActivity.open(this, null);
            return true;
        }
        if (item.getItemId() == MENU_HISTORY) {
            HistoryActivity.open(this, null);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.app_name);
    }
}
