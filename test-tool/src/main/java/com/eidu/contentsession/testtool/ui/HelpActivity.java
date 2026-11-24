package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.HelpEntries;
import com.eidu.contentsession.testtool.check.Level;

/** What every finding means, why it matters in a school and how to fix it. */
public class HelpActivity extends Activity {

    private static final String EXTRA_CHECK = "check";

    /** Opens the help, scrolled to {@code check} if it isn't null. */
    public static void open(@NonNull Context context, @Nullable Check check) {
        context.startActivity(
                new Intent(context, HelpActivity.class)
                        .putExtra(EXTRA_CHECK, check == null ? null : check.name()));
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
        setTitle("Help");
        String wanted = getIntent().getStringExtra(EXTRA_CHECK);
        LinearLayout page = Ui.page(this);

        LinearLayout levels = Ui.card(page);
        Ui.heading(levels, "Levels");
        level(
                levels,
                Level.Error,
                "The school app can't launch your app, or would change or drop part of the result. Fix it before handing over a build.");
        level(
                levels,
                Level.Warning,
                "The school app keeps the result as received, but your app breaks a rule of the spec, or the result will cause trouble.");
        level(
                levels,
                Level.NearLimit,
                "Within the limits, but close. Fine for now, and worth watching.");
        Ui.muted(
                levels,
                "Result checks marked \"school app\" are the library's ContentSessionResultReader,"
                        + " the same code the Trellis school app uses. The others are the test"
                        + " tool's own.");

        LinearLayout manual = Ui.card(page);
        Ui.heading(manual, "Check by hand");
        Ui.muted(
                manual,
                "A result can't show these. Trellis checks them on every build, on a KET device.");
        for (String rule : HelpEntries.MANUAL_CHECKS) Ui.body(manual, "•  " + rule);

        View scrollTo = null;
        Check.Group group = null;
        for (Check check : Check.values()) {
            if (check.group != group) {
                group = check.group;
                Ui.heading(page, groupTitle(group))
                        .setPadding(Ui.dp(this, 4), Ui.dp(this, 8), 0, Ui.dp(this, 6));
            }
            HelpEntries.Entry entry = HelpEntries.get(check);
            LinearLayout card = Ui.card(page);
            LinearLayout top = Ui.row(this);
            card.addView(top, Ui.matchWidth());
            top.addView(Ui.badge(this, check.level.label, Ui.color(check.level)), Ui.wrap());
            Ui.muted(
                            top,
                            check.checkedBy == Check.CheckedBy.Reader
                                    ? "checked by the school app's reader"
                                    : "checked by the test tool")
                    .setPadding(Ui.dp(this, 8), 0, 0, 0);
            Ui.title(card, check.title).setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
            Ui.body(card, entry.meaning);
            Ui.heading(card, "Why it matters");
            Ui.body(card, entry.why);
            Ui.heading(card, "How to fix it");
            Ui.body(card, entry.fix);
            Ui.text(card, "Wrong", 13, Ui.ERROR).setPadding(0, Ui.dp(this, 8), 0, 0);
            Ui.code(card, entry.wrong);
            Ui.text(card, "Right", 13, Ui.PASSED);
            Ui.code(card, entry.right);
            if (check.name().equals(wanted)) scrollTo = card;
        }

        if (scrollTo != null) {
            View target = scrollTo;
            ViewParent parent = page.getParent();
            if (parent instanceof ScrollView)
                ((ScrollView) parent)
                        .post(() -> ((ScrollView) parent).scrollTo(0, target.getTop()));
        }
    }

    private void level(@NonNull LinearLayout card, @NonNull Level level, @NonNull String text) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        card.addView(row, Ui.matchWidth());
        row.addView(Ui.badge(this, level.label, Ui.color(level)), Ui.wrap());
        Ui.body(row, text).setPadding(Ui.dp(this, 8), 0, 0, 0);
    }

    @NonNull
    private static String groupTitle(@NonNull Check.Group group) {
        switch (group) {
            case Manifest:
                return "Manifest";
            case Launch:
                return "Launch";
            default:
                return "Result";
        }
    }
}
