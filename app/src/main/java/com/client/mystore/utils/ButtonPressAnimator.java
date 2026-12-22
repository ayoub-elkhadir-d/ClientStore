package com.client.mystore.utils;

import android.animation.ValueAnimator;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.RadioButton;

import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;

import com.client.mystore.views.editor.InvoiceEditorCanvasView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.slider.Slider;

import java.lang.ref.WeakReference;

/**
 * Centralized, non-intrusive press & hover feedback coordinator for all clickable controls.
 * Uses property animations (scale, subtle translationZ, alpha) without modifying background
 * drawables, persistent selected/checked states, or consuming click/gesture events.
 */
public final class ButtonPressAnimator {

    private static final long PRESS_DURATION_MS = 60L;
    private static final long RELEASE_DURATION_MS = 75L;
    private static final long HOVER_DURATION_MS = 90L;

    private static final DecelerateInterpolator DECEL = new DecelerateInterpolator();

    private WeakReference<View> pressedTargetRef = new WeakReference<>(null);
    private WeakReference<View> hoveredTargetRef = new WeakReference<>(null);
    private final int[] tmpLoc = new int[2];

    public void handleTouchEvent(@Nullable View root, @Nullable MotionEvent ev) {
        if (root == null || ev == null) return;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                View target = findInteractiveTarget(root, ev.getRawX(), ev.getRawY());
                View prev = pressedTargetRef.get();
                if (prev != null && prev != target) {
                    animateRelease(prev);
                }
                if (target != null) {
                    pressedTargetRef = new WeakReference<>(target);
                    animatePress(target);
                } else {
                    pressedTargetRef = new WeakReference<>(null);
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                View releaseTarget = pressedTargetRef.get();
                if (releaseTarget != null) {
                    animateRelease(releaseTarget);
                    pressedTargetRef = new WeakReference<>(null);
                }
                break;
        }
    }

    public void handleGenericMotionEvent(@Nullable View root, @Nullable MotionEvent ev) {
        if (root == null || ev == null) return;
        boolean isPointer = ev.isFromSource(InputDevice.SOURCE_MOUSE)
                || ev.isFromSource(InputDevice.SOURCE_TOUCHPAD);
        if (!isPointer) return;

        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_HOVER_EXIT) {
            clearHover();
            return;
        }
        if (action == MotionEvent.ACTION_HOVER_MOVE || action == MotionEvent.ACTION_HOVER_ENTER) {
            View target = findInteractiveTarget(root, ev.getRawX(), ev.getRawY());
            View prev = hoveredTargetRef.get();
            if (prev == target) return;
            if (prev != null) {
                animateHoverExit(prev);
            }
            if (target != null) {
                hoveredTargetRef = new WeakReference<>(target);
                animateHoverEnter(target);
            } else {
                hoveredTargetRef = new WeakReference<>(null);
            }
        }
    }

    public void clearAll() {
        View p = pressedTargetRef.get();
        if (p != null) {
            animateRelease(p);
            pressedTargetRef = new WeakReference<>(null);
        }
        clearHover();
    }

    private void clearHover() {
        View h = hoveredTargetRef.get();
        if (h != null) {
            animateHoverExit(h);
            hoveredTargetRef = new WeakReference<>(null);
        }
    }

    /**
     * Attaches lightweight press animation to clickable children inside standalone windows
     * (such as {@link android.widget.PopupWindow}) without overriding existing click listeners.
     */
    public static void attachToPopupRoot(@Nullable View root) {
        if (root == null) return;
        ButtonPressAnimator coordinator = new ButtonPressAnimator();
        attachRecursive(root, coordinator);
    }

    private static void attachRecursive(View view, ButtonPressAnimator coordinator) {
        if (isEligibleControl(view)) {
            view.setOnTouchListener((v, event) -> {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        coordinator.animatePress(v);
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        coordinator.animateRelease(v);
                        break;
                }
                return false;
            });
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                attachRecursive(vg.getChildAt(i), coordinator);
            }
        }
    }

    @Nullable
    private View findInteractiveTarget(View view, float rawX, float rawY) {
        if (view.getVisibility() != View.VISIBLE || !isPointInside(view, rawX, rawY)) {
            return null;
        }
        if (isExcludedContainerOrEditor(view)) {
            return null;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View hit = findInteractiveTarget(group.getChildAt(i), rawX, rawY);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return isEligibleControl(view) ? view : null;
    }

    private boolean isPointInside(View v, float rawX, float rawY) {
        v.getLocationOnScreen(tmpLoc);
        int x = tmpLoc[0];
        int y = tmpLoc[1];
        return rawX >= x && rawX <= x + v.getWidth()
                && rawY >= y && rawY <= y + v.getHeight();
    }

    private static boolean isExcludedContainerOrEditor(View v) {
        return v instanceof InvoiceEditorCanvasView
                || v instanceof EditText
                || v instanceof Slider;
    }

    private static boolean isEligibleControl(View v) {
        if (!v.isEnabled() || !v.isClickable()) {
            return false;
        }
        if (v instanceof EditText
                || v instanceof SwitchCompat
                || v instanceof CheckBox
                || v instanceof RadioButton
                || v instanceof Slider
                || v instanceof InvoiceEditorCanvasView) {
            return false;
        }
        if (v instanceof Button
                || v instanceof ImageButton
                || v instanceof MaterialCardView) {
            return true;
        }
        String cls = v.getClass().getSimpleName();
        if (cls.contains("NavigationBarItemView") || cls.contains("BottomNavigationItemView")) {
            return true;
        }
        return v instanceof ViewGroup && v.hasOnClickListeners();
    }

    private void animatePress(View v) {
        if (!v.isEnabled() || !ValueAnimator.areAnimatorsEnabled()) return;
        float targetScale = (v instanceof ImageButton) ? 0.95f : 0.97f;
        v.animate().cancel();
        v.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(PRESS_DURATION_MS)
                .setInterpolator(DECEL)
                .start();
    }

    private void animateRelease(View v) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.animate().cancel();
        v.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(RELEASE_DURATION_MS)
                .setInterpolator(DECEL)
                .start();
    }

    private void animateHoverEnter(View v) {
        if (!v.isEnabled() || !ValueAnimator.areAnimatorsEnabled()) return;
        v.animate().cancel();
        v.animate()
                .scaleX(1.02f)
                .scaleY(1.02f)
                .setDuration(HOVER_DURATION_MS)
                .setInterpolator(DECEL)
                .start();
    }

    private void animateHoverExit(View v) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            return;
        }
        v.animate().cancel();
        v.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(HOVER_DURATION_MS)
                .setInterpolator(DECEL)
                .start();
    }
}
