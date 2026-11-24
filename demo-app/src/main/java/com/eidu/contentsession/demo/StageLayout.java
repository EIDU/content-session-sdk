package com.eidu.contentsession.demo;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

/**
 * Lays out its one child on a fixed landscape stage of {@link Ui#STAGE_WIDTH_DP} by {@link
 * Ui#STAGE_HEIGHT_DP}, then scales it to fit the screen and centres it, as games often do.
 *
 * <p>Every screen of the session is designed once, for that stage, and looks the same on a phone
 * held sideways and on a large tablet. Touches still land on the right views, because Android maps
 * them through the scale.
 *
 * <p>The stage fits inside the layout's padding, which keeps it clear of the system bars and a
 * camera cutout (see {@link Ui#padForSystemBars}).
 */
public final class StageLayout extends FrameLayout {

    public StageLayout(Context context) {
        super(context);
        Ui.padForSystemBars(this);
    }

    public StageLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        Ui.padForSystemBars(this);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(width, height);
        int stageWidth = Ui.dp(getContext(), Ui.STAGE_WIDTH_DP);
        int stageHeight = Ui.dp(getContext(), Ui.STAGE_HEIGHT_DP);
        for (int i = 0; i < getChildCount(); i++)
            getChildAt(i)
                    .measure(
                            MeasureSpec.makeMeasureSpec(stageWidth, MeasureSpec.EXACTLY),
                            MeasureSpec.makeMeasureSpec(stageHeight, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int width = right - left - getPaddingLeft() - getPaddingRight();
        int height = bottom - top - getPaddingTop() - getPaddingBottom();
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            int stageWidth = child.getMeasuredWidth();
            int stageHeight = child.getMeasuredHeight();
            float scale = Math.min((float) width / stageWidth, (float) height / stageHeight);
            child.layout(0, 0, stageWidth, stageHeight);
            child.setPivotX(0);
            child.setPivotY(0);
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.setTranslationX(getPaddingLeft() + (width - stageWidth * scale) / 2);
            child.setTranslationY(getPaddingTop() + (height - stageHeight * scale) / 2);
        }
    }
}
