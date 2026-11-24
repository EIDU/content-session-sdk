package com.eidu.contentsession.testtool.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.eidu.contentsession.testtool.R;
import com.eidu.contentsession.testtool.check.Check;
import com.eidu.contentsession.testtool.check.Finding;
import com.eidu.contentsession.testtool.check.Level;

/** Small helpers that build the test tool's views in code, in one consistent style. */
public final class Ui {

    public static final int BACKGROUND = Color.parseColor("#F4F5F7");
    public static final int CARD = Color.WHITE;
    public static final int TEXT = Color.parseColor("#1F2933");
    public static final int MUTED = Color.parseColor("#616E7C");
    public static final int CODE_BACKGROUND = Color.parseColor("#EEF0F3");
    public static final int PRIMARY = Color.parseColor("#263238");
    public static final int ERROR = Color.parseColor("#C62828");
    public static final int WARNING = Color.parseColor("#A15C00");
    public static final int NEAR_LIMIT = Color.parseColor("#1565C0");
    public static final int PASSED = Color.parseColor("#2E7D32");

    private Ui() {}

    public static int dp(@NonNull Context context, float value) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        value,
                        context.getResources().getDisplayMetrics()));
    }

    /**
     * Sets a scrolling column as the activity's content and returns the column. Rendering again
     * keeps the scroll position, so editing something further down doesn't jump to the top.
     */
    @NonNull
    public static LinearLayout page(@NonNull Activity activity) {
        View old = activity.findViewById(R.id.page);
        int scrollY = old == null ? 0 : old.getScrollY();
        ScrollView scroll = new ScrollView(activity);
        scroll.setId(R.id.page);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);
        LinearLayout column = column(activity);
        int padding = dp(activity, 12);
        column.setPadding(padding, padding, padding, dp(activity, 32));
        scroll.addView(column);
        padForSystemBars(scroll);
        activity.setContentView(scroll);
        if (activity.getActionBar() != null && !activity.isTaskRoot())
            activity.getActionBar().setDisplayHomeAsUpEnabled(true);
        if (scrollY > 0) scroll.post(() -> scroll.scrollTo(0, scrollY));
        return column;
    }

    /**
     * Keeps a view's content clear of the status bar, the action bar, the navigation buttons and a
     * camera cutout, by adding their insets to its padding.
     *
     * <p>Android 15 draws apps that target SDK 35 edge to edge, under those bars. On earlier
     * versions the window already keeps clear of them, and the insets here are zero.
     */
    static void padForSystemBars(@NonNull View view) {
        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener(
                (v, insets) -> {
                    int[] clear = clearOfSystemBars(insets);
                    v.setPadding(
                            left + clear[0], top + clear[1], right + clear[2], bottom + clear[3]);
                    return insets;
                });
    }

    /** The left, top, right and bottom insets of the system bars and the display cutout. */
    @SuppressWarnings("deprecation") // The getSystemWindowInset… methods work on every API level.
    @NonNull
    private static int[] clearOfSystemBars(@NonNull WindowInsets insets) {
        int[] clear = {
            insets.getSystemWindowInsetLeft(),
            insets.getSystemWindowInsetTop(),
            insets.getSystemWindowInsetRight(),
            insets.getSystemWindowInsetBottom()
        };
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout cutout = insets.getDisplayCutout();
            if (cutout != null) {
                clear[0] = Math.max(clear[0], cutout.getSafeInsetLeft());
                clear[1] = Math.max(clear[1], cutout.getSafeInsetTop());
                clear[2] = Math.max(clear[2], cutout.getSafeInsetRight());
                clear[3] = Math.max(clear[3], cutout.getSafeInsetBottom());
            }
        }
        return clear;
    }

    @NonNull
    public static LinearLayout column(@NonNull Context context) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    @NonNull
    public static LinearLayout row(@NonNull Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    /** A white card with rounded corners, added to {@code parent}. */
    @NonNull
    public static LinearLayout card(@NonNull ViewGroup parent) {
        Context context = parent.getContext();
        LinearLayout card = column(context);
        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD);
        background.setCornerRadius(dp(context, 8));
        background.setStroke(dp(context, 1), Color.parseColor("#E1E4E8"));
        card.setBackground(background);
        int padding = dp(context, 14);
        card.setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(context, 12);
        parent.addView(card, params);
        return card;
    }

    @NonNull
    public static TextView text(
            @NonNull ViewGroup parent, @NonNull CharSequence text, float sizeSp, int color) {
        TextView view = new TextView(parent.getContext());
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setLineSpacing(0, 1.15f);
        parent.addView(view, matchWidth());
        return view;
    }

    @NonNull
    public static TextView title(@NonNull ViewGroup parent, @NonNull CharSequence text) {
        TextView view = text(parent, text, 18, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    @NonNull
    public static TextView heading(@NonNull ViewGroup parent, @NonNull CharSequence text) {
        TextView view = text(parent, text, 15, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, dp(parent.getContext(), 4), 0, dp(parent.getContext(), 6));
        return view;
    }

    @NonNull
    public static TextView body(@NonNull ViewGroup parent, @NonNull CharSequence text) {
        return text(parent, text, 14, TEXT);
    }

    @NonNull
    public static TextView muted(@NonNull ViewGroup parent, @NonNull CharSequence text) {
        return text(parent, text, 13, MUTED);
    }

    /** A label and its value on one line, such as "Grade: Grade2". */
    @NonNull
    public static TextView field(
            @NonNull ViewGroup parent, @NonNull String label, @NonNull CharSequence value) {
        TextView view = body(parent, label + ": " + value);
        view.setPadding(0, dp(parent.getContext(), 2), 0, dp(parent.getContext(), 2));
        return view;
    }

    /** Monospace text on a grey background, selectable for copying. */
    @NonNull
    public static TextView code(@NonNull ViewGroup parent, @NonNull CharSequence text) {
        Context context = parent.getContext();
        TextView view = new TextView(context);
        view.setText(text);
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setTextColor(TEXT);
        view.setTextIsSelectable(true);
        GradientDrawable background = new GradientDrawable();
        background.setColor(CODE_BACKGROUND);
        background.setCornerRadius(dp(context, 4));
        view.setBackground(background);
        int padding = dp(context, 8);
        view.setPadding(padding, padding, padding, padding);
        LinearLayout.LayoutParams params = matchWidth();
        params.topMargin = dp(context, 4);
        params.bottomMargin = dp(context, 4);
        parent.addView(view, params);
        collapseIfLong(parent, view);
        return view;
    }

    /** Code blocks longer than this many lines start collapsed, with a toggle below them. */
    static final int COLLAPSED_LINES = 8;

    /**
     * Once the block is laid out and its line count is known: if it's more than a couple of lines
     * over {@link #COLLAPSED_LINES}, shows only those lines and adds "Show all" below it.
     */
    private static void collapseIfLong(@NonNull ViewGroup parent, @NonNull TextView view) {
        TextView toggle = text(parent, "", 13, NEAR_LIMIT);
        toggle.setVisibility(View.GONE);
        toggle.setPadding(0, dp(parent.getContext(), 2), 0, dp(parent.getContext(), 6));
        toggle.setBackgroundResource(selectableBackground(parent.getContext()));
        view.addOnLayoutChangeListener(
                new View.OnLayoutChangeListener() {
                    @Override
                    public void onLayoutChange(
                            View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                        if (view.getLayout() == null) return;
                        view.removeOnLayoutChangeListener(this);
                        int lines = view.getLineCount();
                        if (lines <= COLLAPSED_LINES + 2) return;
                        // Not during layout: changing the line limit asks for another layout.
                        view.post(() -> showLines(view, toggle, lines, false));
                    }
                });
        toggle.setOnClickListener(
                v ->
                        showLines(
                                view,
                                toggle,
                                view.getLineCount(),
                                view.getMaxLines() <= COLLAPSED_LINES));
    }

    private static void showLines(
            @NonNull TextView view, @NonNull TextView toggle, int lines, boolean all) {
        view.setMaxLines(all ? Integer.MAX_VALUE : COLLAPSED_LINES);
        toggle.setText(all ? "Show less ▴" : "Show all " + lines + " lines ▾");
        toggle.setVisibility(View.VISIBLE);
    }

    @NonNull
    public static Button button(
            @NonNull ViewGroup parent, @NonNull String text, @NonNull View.OnClickListener click) {
        Button button = new Button(parent.getContext());
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(click);
        parent.addView(button, wrap());
        return button;
    }

    /** A full-width, dark button for the screen's main action. */
    @NonNull
    public static Button primaryButton(
            @NonNull ViewGroup parent, @NonNull String text, @NonNull View.OnClickListener click) {
        Context context = parent.getContext();
        Button button = new Button(context);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        GradientDrawable background = new GradientDrawable();
        background.setColor(PRIMARY);
        background.setCornerRadius(dp(context, 6));
        button.setBackground(background);
        button.setOnClickListener(click);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 52));
        params.topMargin = dp(context, 4);
        params.bottomMargin = dp(context, 8);
        parent.addView(button, params);
        return button;
    }

    /** A full-width, outlined button for the screen's second action. */
    @NonNull
    public static Button secondaryButton(
            @NonNull ViewGroup parent, @NonNull String text, @NonNull View.OnClickListener click) {
        Context context = parent.getContext();
        Button button = primaryButton(parent, text, click);
        button.setTextColor(PRIMARY);
        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD);
        background.setCornerRadius(dp(context, 6));
        background.setStroke(dp(context, 2), PRIMARY);
        button.setBackground(background);
        return button;
    }

    /** A coloured label for a level, such as "Error". */
    @NonNull
    public static TextView badge(@NonNull Context context, @NonNull String text, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(context, 10));
        view.setBackground(background);
        view.setPadding(dp(context, 8), dp(context, 2), dp(context, 8), dp(context, 2));
        view.setSingleLine(true);
        return view;
    }

    public static int color(@NonNull Level level) {
        switch (level) {
            case Error:
                return ERROR;
            case Warning:
                return WARNING;
            default:
                return NEAR_LIMIT;
        }
    }

    /** One finding: its level, the check and the message. Tapping opens its help entry. */
    @NonNull
    public static View finding(@NonNull ViewGroup parent, @NonNull Finding finding) {
        Context context = parent.getContext();
        LinearLayout box = column(context);
        box.setPadding(0, dp(context, 6), 0, dp(context, 8));
        LinearLayout top = row(context);
        top.addView(badge(context, finding.level.label, color(finding.level)), wrap());
        TextView check = new TextView(context);
        check.setText(finding.check.title);
        check.setTextColor(MUTED);
        check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        check.setEllipsize(TextUtils.TruncateAt.END);
        check.setSingleLine(true);
        check.setPadding(dp(context, 8), 0, 0, 0);
        top.addView(
                check, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(top, matchWidth());
        TextView message = body(box, finding.message);
        message.setPadding(0, dp(context, 4), 0, 0);
        TextView more = text(box, "What this means and how to fix it ›", 13, NEAR_LIMIT);
        more.setPadding(0, dp(context, 2), 0, 0);
        box.setClickable(true);
        box.setBackgroundResource(selectableBackground(context));
        box.setOnClickListener(v -> HelpActivity.open(context, finding.check));
        parent.addView(box, matchWidth());
        return box;
    }

    /** One check that passed. Tapping opens its help entry. */
    @NonNull
    public static View passed(@NonNull ViewGroup parent, @NonNull Check check) {
        Context context = parent.getContext();
        TextView view = text(parent, "✓  " + check.title, 13, PASSED);
        view.setPadding(0, dp(context, 3), 0, dp(context, 3));
        view.setBackgroundResource(selectableBackground(context));
        view.setOnClickListener(v -> HelpActivity.open(context, check));
        return view;
    }

    /** A thin line between sections of a card. */
    public static void divider(@NonNull ViewGroup parent) {
        Context context = parent.getContext();
        View line = new View(context);
        line.setBackgroundColor(Color.parseColor("#E1E4E8"));
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1));
        params.topMargin = dp(context, 8);
        params.bottomMargin = dp(context, 8);
        parent.addView(line, params);
    }

    public static void copy(@NonNull Context context, @NonNull String label, @NonNull String text) {
        ClipboardManager clipboard =
                (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text));
        toast(context, "Copied " + label);
    }

    public static void toast(@NonNull Context context, @NonNull String text) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show();
    }

    @NonNull
    public static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    @NonNull
    public static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /** The theme's ripple background for clickable rows. */
    public static int selectableBackground(@NonNull Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, value, true);
        return value.resourceId;
    }

    /** A plural like "1 record" or "3 records". */
    @NonNull
    public static String count(int count, @NonNull String singular, @Nullable String plural) {
        return count + " " + (count == 1 ? singular : plural != null ? plural : singular + "s");
    }
}
