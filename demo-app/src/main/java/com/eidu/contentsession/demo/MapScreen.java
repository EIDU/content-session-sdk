package com.eidu.contentsession.demo;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;

/**
 * The lesson map: the six lessons in a row, with a star on each passed lesson, the current lesson
 * bouncing and later lessons locked. Below it, Play (or All done) in the middle with Twiga beside
 * it, and Start over.
 */
final class MapScreen {

    interface Listener {
        /** The learner wants to play the current lesson. */
        void onPlay();

        /** The learner, or a teacher, confirmed Start over. */
        void onStartOver();

        /** The learner has passed every lesson and is done. */
        void onAllDone();
    }

    private MapScreen() {}

    @NonNull
    static View create(
            @NonNull Context context,
            @NonNull Lessons lessons,
            @NonNull Progress progress,
            @NonNull Listener listener) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        int pad = Ui.dp(context, 16);
        root.setPadding(pad, 0, pad, pad);

        // Only a learner who has passed every lesson gets a heading; otherwise the map speaks for
        // itself.
        if (progress.isAllDone())
            root.addView(Ui.text(context, context.getString(R.string.map_all_done), 30, Ui.TEXT));

        // The six lessons in one row across the stage.
        int slot = (Ui.dp(context, Ui.STAGE_WIDTH_DP) - 2 * pad) / Lessons.COUNT;
        int bubble = Math.min(Ui.dp(context, 104), slot - Ui.dp(context, 24));
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, Ui.dp(context, 16), 0, Ui.dp(context, 16));
        // The current lesson bounces above its column; let it show outside.
        row.setClipChildren(false);
        row.setClipToPadding(false);
        for (Lessons.Lesson lesson : lessons.lessons)
            row.addView(lessonBubble(context, lesson, progress, bubble, slot, listener));
        root.addView(row);

        // Play in the middle, with Twiga standing at the left.
        FrameLayout bottom = new FrameLayout(context);
        bottom.setClipChildren(false);
        ImageView twiga = new ImageView(context);
        twiga.setImageResource(
                progress.isAllDone() ? R.drawable.twiga_cheer : R.drawable.twiga_happy);
        twiga.setContentDescription(context.getString(R.string.twiga));
        bottom.addView(
                twiga,
                new FrameLayout.LayoutParams(
                        Ui.dp(context, 120),
                        Ui.dp(context, 140),
                        Gravity.START | Gravity.CENTER_VERTICAL));

        Button main =
                bigButton(
                        context,
                        context.getString(progress.isAllDone() ? R.string.all_done : R.string.play),
                        progress.isAllDone() ? Ui.GREEN : Ui.ORANGE);
        main.setTag(progress.isAllDone() ? "all_done" : "play");
        main.setOnClickListener(
                v -> {
                    if (progress.isAllDone()) listener.onAllDone();
                    else listener.onPlay();
                });
        bottom.addView(
                main,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER));
        Ui.bounce(main);
        root.addView(
                bottom,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 140)));

        Button startOver = new Button(context);
        startOver.setText(R.string.start_over);
        startOver.setAllCaps(false);
        startOver.setTextColor(Ui.TEXT);
        startOver.setTextSize(16);
        startOver.setBackground(Ui.pressable(context, Ui.CREAM, 20));
        startOver.setPadding(pad, 0, pad, 0);
        startOver.setTag("start_over");
        startOver.setOnClickListener(v -> listener.onStartOver());
        LinearLayout.LayoutParams startOverParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(context, 44));
        startOverParams.topMargin = Ui.dp(context, 12);
        root.addView(startOver, startOverParams);
        return root;
    }

    private static View lessonBubble(
            Context context,
            Lessons.Lesson lesson,
            Progress progress,
            int size,
            int slot,
            Listener listener) {
        boolean passed = lesson.number < progress.lesson;
        boolean current = lesson.number == progress.lesson;

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        column.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout bubble = new FrameLayout(context);
        bubble.setBackground(
                Ui.circle(context, passed ? Ui.GREEN : current ? Ui.ORANGE : Ui.LOCKED));
        TextView number =
                Ui.text(
                        context,
                        String.valueOf(lesson.number),
                        34,
                        current || passed ? Color.WHITE : Color.GRAY);
        if (current || passed) Ui.outlineText(number);
        bubble.addView(number, new FrameLayout.LayoutParams(size, size));
        if (passed || !current) {
            ImageView badge = new ImageView(context);
            badge.setImageResource(passed ? R.drawable.ic_star : R.drawable.ic_lock);
            badge.setContentDescription(
                    context.getString(passed ? R.string.lesson_passed : R.string.lesson_locked));
            FrameLayout.LayoutParams badgeParams =
                    new FrameLayout.LayoutParams(size / 3, size / 3, Gravity.TOP | Gravity.END);
            bubble.addView(badge, badgeParams);
        }
        if (current) {
            bubble.setTag("lesson_current");
            bubble.setOnClickListener(v -> listener.onPlay());
            bubble.setContentDescription(context.getString(R.string.play_lesson, lesson.number));
            Ui.bounce(bubble);
        }
        column.addView(bubble, new LinearLayout.LayoutParams(size, size));

        TextView title = Ui.text(context, lesson.title, 13, Ui.TEXT);
        title.setMaxLines(2);
        column.addView(
                title,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(slot, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(context, 8);
        column.setLayoutParams(params);
        return column;
    }

    static Button bigButton(Context context, String label, int colour) {
        Button button = new Button(context);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setTextSize(26);
        Ui.outlineText(button);
        button.setBackground(Ui.pressable(context, colour, 32));
        int pad = Ui.dp(context, 28);
        button.setPadding(pad, 0, pad, 0);
        button.setMinHeight(Ui.dp(context, 72));
        button.setStateListAnimator(null);
        return button;
    }
}
