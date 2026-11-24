package com.eidu.contentsession.demo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One round on screen: the lesson's title, a star per right answer, a bar for the round's time, the
 * pictures, and three big answers. For "Which has more?" the three groups are the answers.
 */
final class RoundScreen {

    interface Listener {
        void onAnswer(int index);
    }

    private static final Map<String, String> PLURALS = new HashMap<>();

    static {
        PLURALS.put("mango", "mangoes");
        PLURALS.put("fish", "fish");
        PLURALS.put("star", "stars");
        PLURALS.put("banana", "bananas");
        PLURALS.put("ball", "balls");
        PLURALS.put("butterfly", "butterflies");
    }

    @NonNull private final Context context;
    @NonNull private final Map<String, Bitmap> pictures;
    @NonNull private final Listener listener;
    @NonNull private final FrameLayout root;
    @NonNull private final LinearLayout stars;
    @NonNull private final ProgressBar timer;
    @NonNull private final TextView prompt;
    @NonNull private final ImageView twiga;
    @NonNull private final FrameLayout pictureArea;
    @NonNull private final LinearLayout answers;
    @NonNull private final List<View> answerViews = new ArrayList<>();

    /** The picture area's height on the stage, in dp. */
    private static final int PICTURE_AREA_HEIGHT_DP = 220;

    private final int width;
    private final int pictureAreaHeight;

    RoundScreen(
            @NonNull Context context,
            @NonNull Lessons.Lesson lesson,
            @NonNull Map<String, Bitmap> pictures,
            int correctToPass,
            @NonNull Listener listener) {
        this.context = context;
        this.pictures = pictures;
        this.listener = listener;
        // The round is laid out on the stage below the header (see StageLayout). Its picture
        // area is what's left there after the title, the timer, Twiga's question and the answers.
        width = Ui.dp(context, Ui.STAGE_WIDTH_DP);
        pictureAreaHeight = Ui.dp(context, PICTURE_AREA_HEIGHT_DP);
        int pad = Ui.dp(context, 16);

        root = new FrameLayout(context);
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, 0, pad, pad);
        root.addView(column);

        // Title, stars and the round's time.
        LinearLayout top = new LinearLayout(context);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(context, lesson.title, 22, Ui.TEXT);
        top.addView(title);
        stars = new LinearLayout(context);
        stars.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        for (int i = 0; i < correctToPass; i++) {
            ImageView star = new ImageView(context);
            star.setImageResource(R.drawable.ic_star);
            star.setAlpha(0.25f);
            stars.addView(
                    star, new LinearLayout.LayoutParams(Ui.dp(context, 36), Ui.dp(context, 36)));
        }
        top.addView(
                stars, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        column.addView(top);

        timer = new ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal);
        timer.setMax(1000);
        timer.setProgress(1000);
        timer.setProgressTintList(ColorStateList.valueOf(Ui.GREEN));
        timer.setProgressBackgroundTintList(ColorStateList.valueOf(Color.WHITE));
        timer.setContentDescription(context.getString(R.string.round_time));
        LinearLayout.LayoutParams timerParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(context, 14));
        timerParams.topMargin = Ui.dp(context, 4);
        column.addView(timer, timerParams);

        // Twiga asks the question.
        LinearLayout ask = new LinearLayout(context);
        ask.setGravity(Gravity.CENTER);
        twiga = new ImageView(context);
        twiga.setImageResource(R.drawable.twiga_happy);
        twiga.setContentDescription(context.getString(R.string.twiga));
        ask.addView(twiga, new LinearLayout.LayoutParams(Ui.dp(context, 64), Ui.dp(context, 74)));
        prompt = Ui.text(context, "", 26, Ui.TEXT);
        prompt.setBackground(Ui.rounded(context, Color.WHITE, 22));
        prompt.setPadding(pad, pad / 3, pad, pad / 3);
        LinearLayout.LayoutParams promptParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        promptParams.setMarginStart(Ui.dp(context, 8));
        ask.addView(prompt, promptParams);
        column.addView(ask);

        pictureArea = new FrameLayout(context);
        column.addView(
                pictureArea,
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        answers = new LinearLayout(context);
        // Centred across, but not up and down: centring vertically would add the buttons' top
        // margin on top of the centring and push them past the bottom of the row.
        answers.setGravity(Gravity.CENTER_HORIZONTAL);
        column.addView(answers);
    }

    @NonNull
    View view() {
        return root;
    }

    /** Shows a new question and makes the answers tappable. */
    void show(@NonNull Question question) {
        Bitmap bitmap = pictures.get(question.picture);
        String plural =
                PLURALS.containsKey(question.picture)
                        ? PLURALS.get(question.picture)
                        : question.picture;
        pictureArea.removeAllViews();
        answers.removeAllViews();
        answerViews.clear();
        twiga.setImageResource(R.drawable.twiga_happy);

        switch (question.kind) {
            case more:
                prompt.setText(context.getString(R.string.prompt_more, plural));
                showMore(question, bitmap);
                break;
            case add:
                prompt.setText(context.getString(R.string.prompt_add, plural));
                showAdd(question, bitmap);
                showNumberAnswers(question);
                break;
            case count:
            default:
                prompt.setText(context.getString(R.string.prompt_count, plural));
                LinearLayout group = group(bitmap, question.groups.get(0), 5, pictureSize(5, 2, 1));
                pictureArea.addView(group, centered());
                showNumberAnswers(question);
                break;
        }
        Ui.popIn(pictureArea);
    }

    /** Shows whether an answer was right, and the stars earned so far. */
    void showAnswer(int index, boolean right, int correct) {
        for (View view : answerViews) view.setEnabled(false);
        View chosen = answerViews.get(index);
        if (right) {
            chosen.setBackground(Ui.rounded(context, Ui.GREEN, 32));
            twiga.setImageResource(R.drawable.twiga_cheer);
            Ui.nod(twiga);
            if (correct > 0 && correct <= stars.getChildCount()) {
                View star = stars.getChildAt(correct - 1);
                star.setAlpha(1f);
                Ui.popIn(star);
            }
        } else {
            Ui.shake(chosen);
        }
    }

    /** Updates the bar for the round's time. */
    void setTimeLeft(float fraction) {
        timer.setProgress(Math.round(fraction * 1000));
        timer.setProgressTintList(
                ColorStateList.valueOf(
                        fraction > 0.5f ? Ui.GREEN : fraction > 0.2f ? Ui.YELLOW : Ui.ORANGE));
    }

    /** Covers the round with Twiga's message when the round ends. */
    void showEnd(boolean passed, @NonNull String message) {
        for (View view : answerViews) view.setEnabled(false);
        LinearLayout panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(Color.argb(200, 255, 248, 230));
        panel.setClickable(true);
        ImageView big = new ImageView(context);
        big.setImageResource(passed ? R.drawable.twiga_cheer : R.drawable.twiga_happy);
        big.setContentDescription(context.getString(R.string.twiga));
        panel.addView(big, new LinearLayout.LayoutParams(Ui.dp(context, 180), Ui.dp(context, 210)));
        TextView text = Ui.text(context, message, 34, passed ? Ui.GREEN : Ui.ORANGE);
        Ui.outlineText(text);
        panel.addView(text);
        root.addView(
                panel,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Ui.popIn(big);
    }

    private void showNumberAnswers(Question question) {
        for (int i = 0; i < question.choices.size(); i++) {
            Button button =
                    MapScreen.bigButton(
                            context,
                            String.valueOf(question.choices.get(i)),
                            Ui.ANSWER_COLOURS[i % Ui.ANSWER_COLOURS.length]);
            button.setTextSize(40);
            button.setPadding(0, 0, 0, 0);
            addAnswer(button, i);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(Ui.dp(context, 120), Ui.dp(context, 88));
            params.setMargins(Ui.dp(context, 12), Ui.dp(context, 8), Ui.dp(context, 12), 0);
            answers.addView(button, params);
        }
    }

    private void showAdd(Question question, Bitmap bitmap) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        int size = pictureSize(3, 3, 2);
        row.addView(card(group(bitmap, question.groups.get(0), 3, size), Color.WHITE));
        TextView plus = Ui.text(context, "+", 54, Ui.ORANGE);
        Ui.outlineText(plus);
        plus.setPadding(Ui.dp(context, 16), 0, Ui.dp(context, 16), 0);
        row.addView(plus);
        row.addView(card(group(bitmap, question.groups.get(1), 3, size), Color.WHITE));
        pictureArea.addView(row, centered());
    }

    private void showMore(Question question, Bitmap bitmap) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER);
        int size = pictureSize(3, 3, 3);
        for (int i = 0; i < question.groups.size(); i++) {
            View card =
                    card(
                            group(bitmap, question.groups.get(i), 3, size),
                            Ui.ANSWER_COLOURS[i % Ui.ANSWER_COLOURS.length]);
            addAnswer(card, i);
            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMargins(Ui.dp(context, 10), 0, Ui.dp(context, 10), 0);
            row.addView(card, params);
        }
        pictureArea.addView(row, centered());
    }

    private void addAnswer(View view, int index) {
        view.setTag("answer" + index);
        view.setOnClickListener(v -> listener.onAnswer(index));
        answerViews.add(view);
    }

    private View card(View content, int colour) {
        FrameLayout card = new FrameLayout(context);
        card.setBackground(Ui.pressable(context, colour, 28));
        int pad = Ui.dp(context, 12);
        card.setPadding(pad, pad, pad, pad);
        card.addView(content);
        return card;
    }

    /** A group of pictures in rows of {@code columns}. */
    private LinearLayout group(Bitmap bitmap, int count, int columns, int size) {
        LinearLayout group = new LinearLayout(context);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setGravity(Gravity.CENTER);
        LinearLayout row = null;
        for (int i = 0; i < count; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(context);
                row.setGravity(Gravity.CENTER);
                group.addView(row);
            }
            ImageView picture = new ImageView(context);
            picture.setImageBitmap(bitmap);
            picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int margin = size / 12;
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMargins(margin, margin, margin, margin);
            row.addView(picture, params);
        }
        return group;
    }

    /**
     * The size of one picture, so that {@code groups} groups of {@code columns} by {@code rows}
     * pictures fit the stage, at most 80 dp (the size the pictures are made for).
     */
    private int pictureSize(int columns, int rows, int groups) {
        int byWidth = (int) (width * 0.8f / (columns * groups + groups));
        int byHeight = (int) (pictureAreaHeight * 0.8f / rows);
        return Math.min(Ui.dp(context, 80), Math.min(byWidth, byHeight));
    }

    private static FrameLayout.LayoutParams centered() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
    }
}
