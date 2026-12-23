package com.origin.launcher.Launcher.inbuilt.overlay;

import android.app.Activity;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.origin.launcher.Launcher.inbuilt.manager.InbuiltModSizeStore;
import com.origin.launcher.dialogs.WorldEdit;

/**
 * Draggable floating action button for WorldEdit actions (e.g., Fill, Delete).
 */
public class WorldEditActionOverlay {

    private static final long TAP_TIMEOUT = 220;
    private static final float DRAG_THRESHOLD = 10f;

    private final Activity activity;
    private final WindowManager windowManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final String modId;
    private final String label;
    private final int actionId;

    private TextView overlayView;
    private WindowManager.LayoutParams wmParams;
    private boolean isShowing = false;

    private float initialX, initialY;
    private float initialTouchX, initialTouchY;
    private boolean isDragging = false;
    private long touchDownTime = 0;

    public WorldEditActionOverlay(Activity activity, String modId, String label, int actionId) {
        this.activity = activity;
        this.modId = modId;
        this.label = label;
        this.actionId = actionId;
        this.windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        InbuiltModSizeStore.getInstance().init(activity.getApplicationContext());
    }

    public void showImmediate(int startX, int startY) {
        if (isShowing) return;
        showInternal(startX, startY);
    }

    private void showInternal(int startX, int startY) {
        if (isShowing || activity.isFinishing() || activity.isDestroyed()) return;

        float density = activity.getResources().getDisplayMetrics().density;
        int padH = Math.round(14 * density);
        int padV = Math.round(8 * density);
        int radius = Math.round(12 * density);

        TextView button = new TextView(activity);
        button.setText(label);
        button.setTextColor(0xffe8e6ef);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setPadding(padH, padV, padH, padV);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xd9121117);
        bg.setCornerRadius(radius);
        bg.setStroke(Math.max(1, Math.round(1.2f * density)), 0xff474354);
        button.setBackground(bg);

        overlayView = button;

        wmParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        wmParams.token = activity.getWindow().getDecorView().getWindowToken();
        wmParams.gravity = Gravity.TOP | Gravity.START;
        wmParams.x = startX;
        wmParams.y = startY;

        button.setOnTouchListener(this::handleTouch);

        try {
            windowManager.addView(overlayView, wmParams);
            isShowing = true;
        } catch (Exception e) {
            showFallback(startX, startY);
        }
    }

    private void showFallback(int startX, int startY) {
        ViewGroup rootView = activity.findViewById(android.R.id.content);
        if (rootView == null || overlayView == null) return;

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.gravity = Gravity.TOP | Gravity.START;
        params.leftMargin = startX;
        params.topMargin = startY;

        overlayView.setOnTouchListener(this::handleTouchFallback);
        rootView.addView(overlayView, params);
        isShowing = true;
        wmParams = null;
    }

    public void hide() {
        if (!isShowing || overlayView == null) return;
        try {
            if (wmParams != null && windowManager != null) {
                windowManager.removeView(overlayView);
            } else {
                ViewGroup rootView = activity.findViewById(android.R.id.content);
                if (rootView != null) {
                    rootView.removeView(overlayView);
                }
            }
        } catch (Exception ignored) {}
        overlayView = null;
        isShowing = false;
    }

    private void animatePress(boolean pressed) {
        if (overlayView == null) return;
        overlayView.animate()
                .scaleX(pressed ? 0.92f : 1f)
                .scaleY(pressed ? 0.92f : 1f)
                .setDuration(80)
                .start();
    }

    private boolean handleTouch(View v, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                initialX = wmParams.x;
                initialY = wmParams.y;
                initialTouchX = event.getRawX();
                initialTouchY = event.getRawY();
                isDragging = false;
                touchDownTime = SystemClock.uptimeMillis();
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                animatePress(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (InbuiltModSizeStore.getInstance().isLocked(modId)) return true;
                float dx = event.getRawX() - initialTouchX;
                float dy = event.getRawY() - initialTouchY;
                if (Math.abs(dx) > DRAG_THRESHOLD || Math.abs(dy) > DRAG_THRESHOLD) {
                    isDragging = true;
                }
                if (isDragging && windowManager != null && overlayView != null) {
                    wmParams.x = (int) (initialX + dx);
                    wmParams.y = (int) (initialY + dy);
                    windowManager.updateViewLayout(overlayView, wmParams);
                }
                return true;
            case MotionEvent.ACTION_UP:
                animatePress(false);
                long elapsed = SystemClock.uptimeMillis() - touchDownTime;
                if (isDragging) {
                    InbuiltModSizeStore store = InbuiltModSizeStore.getInstance();
                    store.setPositionX(modId, wmParams.x);
                    store.setPositionY(modId, wmParams.y);
                } else if (elapsed < TAP_TIMEOUT) {
                    handler.post(() -> WorldEdit.action(actionId));
                }
                isDragging = false;
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_OUTSIDE:
                animatePress(false);
                isDragging = false;
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                return false;
        }
        return false;
    }

    private boolean handleTouchFallback(View v, MotionEvent event) {
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) overlayView.getLayoutParams();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                initialX = params.leftMargin;
                initialY = params.topMargin;
                initialTouchX = event.getRawX();
                initialTouchY = event.getRawY();
                isDragging = false;
                touchDownTime = SystemClock.uptimeMillis();
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                animatePress(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (InbuiltModSizeStore.getInstance().isLocked(modId)) return true;
                float dx = event.getRawX() - initialTouchX;
                float dy = event.getRawY() - initialTouchY;
                if (Math.abs(dx) > DRAG_THRESHOLD || Math.abs(dy) > DRAG_THRESHOLD) {
                    isDragging = true;
                }
                if (isDragging && overlayView != null) {
                    params.leftMargin = (int) (initialX + dx);
                    params.topMargin = (int) (initialY + dy);
                    overlayView.setLayoutParams(params);
                }
                return true;
            case MotionEvent.ACTION_UP:
                animatePress(false);
                long elapsed = SystemClock.uptimeMillis() - touchDownTime;
                if (isDragging) {
                    InbuiltModSizeStore store = InbuiltModSizeStore.getInstance();
                    store.setPositionX(modId, params.leftMargin);
                    store.setPositionY(modId, params.topMargin);
                } else if (elapsed < TAP_TIMEOUT) {
                    handler.post(() -> WorldEdit.action(actionId));
                }
                isDragging = false;
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            case MotionEvent.ACTION_CANCEL:
                animatePress(false);
                isDragging = false;
                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(false);
                return false;
        }
        return false;
    }
}
