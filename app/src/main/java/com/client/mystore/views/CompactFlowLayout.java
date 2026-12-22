package com.client.mystore.views;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight RTL/LTR-aware horizontal flow layout that places visible children
 * side-by-side when space permits and wraps longer or excess items onto new rows.
 */
public class CompactFlowLayout extends ViewGroup {

    private int horizontalGapPx;
    private int verticalGapPx;

    public CompactFlowLayout(Context context) {
        this(context, null);
    }

    public CompactFlowLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CompactFlowLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float density = context.getResources().getDisplayMetrics().density;
        horizontalGapPx = Math.round(6 * density);
        verticalGapPx = Math.round(4 * density);
    }

    public void setGapsDp(int horizontalDp, int verticalDp) {
        float density = getResources().getDisplayMetrics().density;
        this.horizontalGapPx = Math.round(horizontalDp * density);
        this.verticalGapPx = Math.round(verticalDp * density);
        requestLayout();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int padStart = getPaddingStart();
        int padEnd = getPaddingEnd();
        int padTop = getPaddingTop();
        int padBottom = getPaddingBottom();

        int maxLineWidth = (widthMode == MeasureSpec.UNSPECIFIED)
                ? Integer.MAX_VALUE
                : Math.max(0, widthSize - padStart - padEnd);

        int currentLineWidth = 0;
        int currentLineHeight = 0;
        int totalWidth = 0;
        int totalHeight = 0;
        boolean hasVisibleChild = false;

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            hasVisibleChild = true;

            int childWidthSpec = (maxLineWidth == Integer.MAX_VALUE)
                    ? MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                    : MeasureSpec.makeMeasureSpec(maxLineWidth, MeasureSpec.AT_MOST);
            int childHeightSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            child.measure(childWidthSpec, childHeightSpec);

            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();

            if (currentLineWidth == 0) {
                currentLineWidth = cw;
                currentLineHeight = ch;
            } else if (currentLineWidth + horizontalGapPx + cw <= maxLineWidth) {
                currentLineWidth += horizontalGapPx + cw;
                currentLineHeight = Math.max(currentLineHeight, ch);
            } else {
                totalWidth = Math.max(totalWidth, currentLineWidth);
                totalHeight += currentLineHeight + verticalGapPx;
                currentLineWidth = cw;
                currentLineHeight = ch;
            }
        }

        if (hasVisibleChild) {
            totalWidth = Math.max(totalWidth, currentLineWidth);
            totalHeight += currentLineHeight;
        }

        int measuredWidth = (widthMode == MeasureSpec.EXACTLY)
                ? widthSize
                : resolveSize(totalWidth + padStart + padEnd, widthMeasureSpec);
        int measuredHeight = resolveSize(
                hasVisibleChild ? (totalHeight + padTop + padBottom) : 0,
                heightMeasureSpec);

        setMeasuredDimension(measuredWidth, measuredHeight);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l;
        boolean isRtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int padLeft = getPaddingLeft();
        int padRight = getPaddingRight();
        int maxLineWidth = Math.max(0, width - padLeft - padRight);

        List<List<View>> lines = new ArrayList<>();
        List<Integer> lineHeights = new ArrayList<>();

        List<View> currentLine = new ArrayList<>();
        int currentLineWidth = 0;
        int currentLineHeight = 0;

        int childCount = getChildCount();
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;

            int cw = child.getMeasuredWidth();
            int ch = child.getMeasuredHeight();

            if (currentLine.isEmpty()) {
                currentLine.add(child);
                currentLineWidth = cw;
                currentLineHeight = ch;
            } else if (currentLineWidth + horizontalGapPx + cw <= maxLineWidth) {
                currentLine.add(child);
                currentLineWidth += horizontalGapPx + cw;
                currentLineHeight = Math.max(currentLineHeight, ch);
            } else {
                lines.add(currentLine);
                lineHeights.add(currentLineHeight);
                currentLine = new ArrayList<>();
                currentLine.add(child);
                currentLineWidth = cw;
                currentLineHeight = ch;
            }
        }
        if (!currentLine.isEmpty()) {
            lines.add(currentLine);
            lineHeights.add(currentLineHeight);
        }

        int y = getPaddingTop();
        for (int lineIdx = 0; lineIdx < lines.size(); lineIdx++) {
            List<View> line = lines.get(lineIdx);
            int lh = lineHeights.get(lineIdx);
            int cursorX = isRtl ? (width - padRight) : padLeft;

            for (View child : line) {
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                int childTop = y + (lh - ch) / 2;

                if (isRtl) {
                    int childRight = cursorX;
                    int childLeft = childRight - cw;
                    child.layout(childLeft, childTop, childRight, childTop + ch);
                    cursorX = childLeft - horizontalGapPx;
                } else {
                    int childLeft = cursorX;
                    int childRight = childLeft + cw;
                    child.layout(childLeft, childTop, childRight, childTop + ch);
                    cursorX = childRight + horizontalGapPx;
                }
            }
            y += lh + verticalGapPx;
        }
    }
}
