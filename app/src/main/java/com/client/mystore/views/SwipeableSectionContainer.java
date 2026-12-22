package com.client.mystore.views;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Container for {@code MainActivity} section fragments that reliably detects deliberate horizontal
 * swipes across the content area without interfering with vertical scrolling or horizontally
 * scrollable child views (e.g., category chips, RecyclerViews, carousels, sliders).
 */
public class SwipeableSectionContainer extends FrameLayout {

    public interface OnHorizontalSwipeListener {
        /**
         * @param direction {@code +1} for next tab in navigation order, {@code -1} for previous tab.
         */
        void onSwipe(int direction);
    }

    private final int touchSlop;
    private final int minSwipeDistancePx;
    private OnHorizontalSwipeListener swipeListener;
    private boolean swipeEnabled = true;

    private float downX;
    private float downY;
    private boolean gestureDecided;
    private boolean horizontalNavOwned;
    private boolean swipeTriggered;

    public SwipeableSectionContainer(@NonNull Context context) {
        this(context, null);
    }

    public SwipeableSectionContainer(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SwipeableSectionContainer(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        this.minSwipeDistancePx = Math.round(48 * context.getResources().getDisplayMetrics().density);
    }

    public void setOnHorizontalSwipeListener(@Nullable OnHorizontalSwipeListener listener) {
        this.swipeListener = listener;
    }

    public void setSwipeEnabled(boolean enabled) {
        this.swipeEnabled = enabled;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (!swipeEnabled || swipeListener == null) {
            return super.dispatchTouchEvent(ev);
        }

        if (ev.getPointerCount() > 1) {
            resetGesture();
            return super.dispatchTouchEvent(ev);
        }

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                gestureDecided = false;
                horizontalNavOwned = false;
                swipeTriggered = false;
                return super.dispatchTouchEvent(ev);

            case MotionEvent.ACTION_MOVE:
                if (!gestureDecided) {
                    float dx = ev.getX() - downX;
                    float dy = ev.getY() - downY;
                    if (Math.abs(dy) > touchSlop && Math.abs(dy) >= Math.abs(dx)) {
                        // Vertical scroll owns this gesture.
                        gestureDecided = true;
                        horizontalNavOwned = false;
                    } else if (Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                        gestureDecided = true;
                        if (canChildScrollHorizontally(this, Math.round(-dx), ev.getX(), ev.getY())) {
                            // Child horizontal scroller (e.g., RecyclerView / HorizontalScrollView) owns it.
                            horizontalNavOwned = false;
                        } else {
                            horizontalNavOwned = true;
                            MotionEvent cancel = MotionEvent.obtain(ev);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);
                            cancel.recycle();
                            return true;
                        }
                    }
                }
                if (horizontalNavOwned) {
                    return true;
                }
                return super.dispatchTouchEvent(ev);

            case MotionEvent.ACTION_UP:
                if (horizontalNavOwned) {
                    if (!swipeTriggered) {
                        float dx = ev.getX() - downX;
                        if (Math.abs(dx) >= minSwipeDistancePx) {
                            swipeTriggered = true;
                            boolean isRtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
                            int direction = isRtl ? (dx > 0 ? 1 : -1) : (dx < 0 ? 1 : -1);
                            swipeListener.onSwipe(direction);
                        }
                    }
                    resetGesture();
                    return true;
                }
                resetGesture();
                return super.dispatchTouchEvent(ev);

            case MotionEvent.ACTION_CANCEL:
                boolean wasOwned = horizontalNavOwned;
                resetGesture();
                return wasOwned || super.dispatchTouchEvent(ev);

            default:
                return horizontalNavOwned || super.dispatchTouchEvent(ev);
        }
    }

    private void resetGesture() {
        gestureDecided = false;
        horizontalNavOwned = false;
        swipeTriggered = false;
    }

    private static boolean canChildScrollHorizontally(View v, int direction, float x, float y) {
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            int scrollX = v.getScrollX();
            int scrollY = v.getScrollY();
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                if (child.getVisibility() != VISIBLE) continue;
                float cx = x + scrollX - child.getLeft();
                float cy = y + scrollY - child.getTop();
                if (cx >= 0 && cx < child.getWidth() && cy >= 0 && cy < child.getHeight()) {
                    if (canChildScrollHorizontally(child, direction, cx, cy)) {
                        return true;
                    }
                }
            }
        }
        return v.canScrollHorizontally(direction);
    }
}
