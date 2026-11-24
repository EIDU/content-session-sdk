package com.eidu.contentsession.demo;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;
import androidx.annotation.NonNull;

/** Small helpers for the playful look: rounded shapes with an outline, and little animations. */
final class Ui {

    static final int OUTLINE = Color.rgb(74, 46, 24);
    static final int TEXT = Color.rgb(74, 46, 24);
    static final int ORANGE = Color.rgb(255, 140, 66);
    static final int GREEN = Color.rgb(91, 200, 91);
    static final int BLUE = Color.rgb(74, 168, 240);
    static final int PINK = Color.rgb(255, 122, 168);
    static final int PURPLE = Color.rgb(167, 123, 243);
    static final int YELLOW = Color.rgb(255, 210, 63);
    static final int CREAM = Color.rgb(255, 248, 230);
    static final int LOCKED = Color.rgb(214, 214, 224);

    /** The colours of the three answer buttons. */
    static final int[] ANSWER_COLOURS = {BLUE, PINK, PURPLE};

    private Ui() {}

    static int dp(@NonNull Context context, float dp) {
        return Math.round(
                TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        dp,
                        context.getResources().getDisplayMetrics()));
    }

    /**
     * The session is laid out on a 16:9 landscape stage of this many dp, then scaled to fit the
     * screen (see {@link StageLayout}).
     */
    static final int STAGE_WIDTH_DP = 960;

    static final int STAGE_HEIGHT_DP = 540;

    /** The header's height: 56 dp buttons with 12 dp around them. */
    static final int HEADER_HEIGHT_DP = 80;

    /** The stage below the header, where the map and the rounds go. */
    static final int CONTENT_HEIGHT_DP = STAGE_HEIGHT_DP - HEADER_HEIGHT_DP;

    /**
     * Keeps a view's content clear of the status bar, the navigation buttons and a camera cutout,
     * by adding their insets to its padding. The background behind it still fills the screen.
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

    /** A filled rounded rectangle with the same dark outline as the pictures. */
    static GradientDrawable rounded(@NonNull Context context, int colour, float radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(colour);
        shape.setCornerRadius(dp(context, radiusDp));
        shape.setStroke(dp(context, 3), OUTLINE);
        return shape;
    }

    /** A filled circle with the dark outline. */
    static GradientDrawable circle(@NonNull Context context, int colour) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(colour);
        shape.setStroke(dp(context, 3), OUTLINE);
        return shape;
    }

    /** A rounded background that ripples when pressed. */
    static Drawable pressable(@NonNull Context context, int colour, float radiusDp) {
        return new RippleDrawable(
                ColorStateList.valueOf(Color.argb(90, 255, 255, 255)),
                rounded(context, colour, radiusDp),
                null);
    }

    /** Big friendly text. */
    static TextView text(@NonNull Context context, CharSequence value, float sp, int colour) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(colour);
        view.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        view.setGravity(Gravity.CENTER);
        return view;
    }

    /** Gives white text a soft dark edge, so it reads on bright buttons. */
    static void outlineText(@NonNull TextView view) {
        view.setShadowLayer(6, 0, 2, OUTLINE);
    }

    /** Keeps a view gently bouncing, to show what to tap next. */
    static void bounce(@NonNull View view) {
        ObjectAnimator animator =
                ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0, -dp(view.getContext(), 10));
        animator.setDuration(450);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.start();
        // Stop when the screen is replaced, so old screens don't keep animating.
        view.addOnAttachStateChangeListener(
                new View.OnAttachStateChangeListener() {
                    @Override
                    public void onViewAttachedToWindow(@NonNull View v) {}

                    @Override
                    public void onViewDetachedFromWindow(@NonNull View v) {
                        animator.cancel();
                    }
                });
    }

    /** Pops a view in from small to its size. */
    static void popIn(@NonNull View view) {
        view.setScaleX(0.3f);
        view.setScaleY(0.3f);
        view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(350)
                .setInterpolator(new OvershootInterpolator(2.5f))
                .start();
    }

    /** A quick nod, for a right answer. */
    static void nod(@NonNull View view) {
        ObjectAnimator.ofFloat(view, View.ROTATION, 0, -10, 8, -4, 0).setDuration(500).start();
    }

    /** A quick shake, for a wrong answer. */
    static void shake(@NonNull View view) {
        float d = dp(view.getContext(), 10);
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0, -d, d, -d / 2, d / 2, 0)
                .setDuration(400)
                .start();
    }
}
