
package com.aira.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AiraStudyBubbleOverlay {

    private static final String TAG = "AiraStudyBubble";

    private static AiraStudyBubbleOverlay instance;

    private final Context context;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private WindowManager.LayoutParams params;

    private TextView timerText;
    private TextView statusText;
    private TextView titleText;

    private volatile boolean visible = false;
    private boolean expanded = false;
    private boolean animating = false;

    private int posX = 12;
    private int posY = 100;

    private String timer = "25:00";
    private String title = "AIRA FOCUS";
    private String status = "Stay focused";

    private float touchX;
    private float touchY;
    private int startX;
    private int startY;
    private boolean dragging;

    private ValueAnimator currentAnimator;

    private static final int BG = Color.rgb(25, 25, 27);
    private static final int PANEL = Color.rgb(34, 34, 37);
    private static final int WHITE = Color.rgb(242, 242, 242);
    private static final int GREY = Color.rgb(155, 155, 160);
    private static final int BORDER = Color.rgb(65, 65, 68);
    private static final int ACCENT = Color.rgb(185, 190, 205);

    private static final int BUBBLE_SIZE = 62;
    private static final int PANEL_WIDTH = 230;
    private static final int PANEL_HEIGHT = 142;

    public static synchronized AiraStudyBubbleOverlay get(Context context) {
        if (instance == null) {
            instance = new AiraStudyBubbleOverlay(
                context.getApplicationContext()
            );
        }
        return instance;
    }

    private AiraStudyBubbleOverlay(Context context) {
        this.context = context;
        this.wm = (WindowManager)
            context.getSystemService(Context.WINDOW_SERVICE);
    }

    public boolean isVisible() {
        return visible;
    }

    public void show() {
        handler.post(this::showInternal);
    }

    private void showInternal() {

        if (visible || root != null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !Settings.canDrawOverlays(context)) {
            Log.w(TAG, "Overlay permission missing");
            return;
        }

        try {
            root = new FrameLayout(context);
            buildContent();

            params = new WindowManager.LayoutParams(
                dp(expanded ? PANEL_WIDTH : BUBBLE_SIZE),
                dp(expanded ? PANEL_HEIGHT : BUBBLE_SIZE),
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT
            );

            params.gravity = Gravity.TOP | Gravity.END;
            params.x = posX;
            params.y = posY;

            root.setAlpha(0f);
            root.setScaleX(0.88f);
            root.setScaleY(0.88f);

            wm.addView(root, params);
            visible = true;

            animateAppearance();

        } catch (Exception e) {
            Log.e(TAG, "show failed", e);
            removeRoot();
        }
    }

    public void hide() {
        handler.post(() -> hideInternal(true));
    }

    private void hideInternal(boolean animate) {

        if (root == null) {
            visible = false;
            return;
        }

        cancelAnimator();

        if (!animate || !visible) {
            removeRoot();
            return;
        }

        animating = true;

        root.animate()
            .alpha(0f)
            .scaleX(0.85f)
            .scaleY(0.85f)
            .setDuration(150)
            .setInterpolator(new DecelerateInterpolator())
            .withEndAction(() -> {
                removeRoot();
                animating = false;
            })
            .start();
    }

    private void removeRoot() {

        cancelAnimator();

        try {
            if (root != null && root.getParent() != null) {
                wm.removeView(root);
            }
        } catch (Exception e) {
            Log.e(TAG, "remove failed", e);
        }

        cleanupState();
    }

    private void cleanupState() {
        root = null;
        params = null;
        timerText = null;
        statusText = null;
        titleText = null;
        visible = false;
        animating = false;
        dragging = false;
    }

    private void animateAppearance() {

        if (root == null) return;

        root.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    public void updateTimer(
            String newTitle,
            String newTimer,
            String newStatus) {

        handler.post(() -> {

            if (newTitle != null) title = newTitle;
            if (newTimer != null) timer = newTimer;
            if (newStatus != null) status = newStatus;

            refreshText();
        });
    }

    public void setExpanded(boolean value) {
        handler.post(() -> setExpandedInternal(value));
    }

    private void setExpandedInternal(boolean value) {

        if (!visible || root == null || params == null) return;
        if (expanded == value || animating) return;

        expanded = value;

        int targetWidth = dp(
            expanded ? PANEL_WIDTH : BUBBLE_SIZE
        );

        int targetHeight = dp(
            expanded ? PANEL_HEIGHT : BUBBLE_SIZE
        );

        animateResize(targetWidth, targetHeight);
    }

    /*
     * Resize the existing attached view.
     * Never create or add a second WindowManager root here.
     */
    private void animateResize(int targetWidth, int targetHeight) {

        if (root == null || params == null) return;

        cancelAnimator();

        final int startWidth = params.width;
        final int startHeight = params.height;

        try {
            buildContent();

            animating = true;

            currentAnimator = ValueAnimator.ofFloat(0f, 1f);
            currentAnimator.setDuration(200);
            currentAnimator.setInterpolator(
                new DecelerateInterpolator()
            );

            currentAnimator.addUpdateListener(animation -> {

                if (params == null || root == null) return;

                float fraction =
                    (float) animation.getAnimatedValue();

                params.width = startWidth
                    + Math.round(
                        (targetWidth - startWidth) * fraction
                    );

                params.height = startHeight
                    + Math.round(
                        (targetHeight - startHeight) * fraction
                    );

                try {
                    wm.updateViewLayout(root, params);
                } catch (Exception e) {
                    Log.w(TAG, "resize update failed", e);
                }
            });

            currentAnimator.addListener(
                new AnimatorListenerAdapter() {

                    @Override
                    public void onAnimationEnd(Animator animation) {
                        animating = false;
                        currentAnimator = null;

                        if (params != null && root != null) {
                            params.width = targetWidth;
                            params.height = targetHeight;

                            try {
                                wm.updateViewLayout(root, params);
                            } catch (Exception e) {
                                Log.w(TAG, "final resize failed", e);
                            }
                        }
                    }

                    @Override
                    public void onAnimationCancel(Animator animation) {
                        animating = false;
                        currentAnimator = null;
                    }
                }
            );

            currentAnimator.start();

        } catch (Exception e) {
            Log.e(TAG, "resize failed", e);
            animating = false;
        }
    }

    private void cancelAnimator() {
        if (currentAnimator != null) {
            ValueAnimator old = currentAnimator;
            currentAnimator = null;
            old.cancel();
        }
    }

    private void toggleExpanded() {
        setExpandedInternal(!expanded);
    }

    /*
     * Rebuilds only the contents of the existing root.
     * The WindowManager attachment remains unchanged.
     */
    private void buildContent() {

        if (root == null) return;

        root.removeAllViews();

        timerText = null;
        statusText = null;
        titleText = null;

        if (expanded) {

            root.setBackground(panelBackground(20));

            LinearLayout column = new LinearLayout(context);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setPadding(
                dp(16), dp(12), dp(16), dp(12)
            );

            LinearLayout header = new LinearLayout(context);
            header.setGravity(Gravity.CENTER_VERTICAL);

            titleText = text(title, 11, GREY);
            titleText.setLetterSpacing(0.12f);

            TextView close = text("×", 24, GREY);
            close.setGravity(Gravity.CENTER);
            close.setClickable(true);
            close.setOnClickListener(v -> hide());

            header.addView(
                titleText,
                new LinearLayout.LayoutParams(0, dp(28), 1)
            );

            header.addView(
                close,
                new LinearLayout.LayoutParams(dp(30), dp(28))
            );

            timerText = text(timer, 34, WHITE);
            timerText.setTypeface(
                android.graphics.Typeface.create(
                    "sans-serif-medium",
                    android.graphics.Typeface.NORMAL
                )
            );

            statusText = text(status, 12, GREY);

            column.addView(header);
            column.addView(timerText);
            column.addView(statusText);

            View accent = new View(context);
            accent.setBackgroundColor(ACCENT);

            LinearLayout.LayoutParams accentParams =
                new LinearLayout.LayoutParams(dp(28), dp(2));

            accentParams.topMargin = dp(7);
            column.addView(accent, accentParams);

            root.addView(
                column,
                new FrameLayout.LayoutParams(
                    -1, -1, Gravity.CENTER
                )
            );

        } else {

            root.setBackground(panelBackground(31));

            TextView bubble = text("A", 21, WHITE);
            bubble.setGravity(Gravity.CENTER);
            bubble.setTypeface(
                android.graphics.Typeface.DEFAULT_BOLD
            );

            root.addView(
                bubble,
                new FrameLayout.LayoutParams(
                    -1, -1, Gravity.CENTER
                )
            );
        }

        root.setElevation(dp(8));
        root.setOnTouchListener(createDragListener());
    }

    private View.OnTouchListener createDragListener() {

        return (view, event) -> {

            switch (event.getActionMasked()) {

                case MotionEvent.ACTION_DOWN:

                    if (params == null || animating) return false;

                    touchX = event.getRawX();
                    touchY = event.getRawY();

                    startX = params.x;
                    startY = params.y;

                    dragging = false;
                    return true;

                case MotionEvent.ACTION_MOVE:

                    if (params == null || animating) return true;

                    float dx = event.getRawX() - touchX;
                    float dy = event.getRawY() - touchY;

                    if (Math.abs(dx) > dp(6)
                            || Math.abs(dy) > dp(6)) {
                        dragging = true;
                    }

                    if (dragging) {

                        params.x = Math.max(
                            0, startX - Math.round(dx)
                        );

                        params.y = Math.max(
                            0, startY + Math.round(dy)
                        );

                        clampPosition();

                        try {
                            wm.updateViewLayout(root, params);
                        } catch (Exception e) {
                            Log.w(TAG, "drag update failed", e);
                        }
                    }

                    return true;

                case MotionEvent.ACTION_UP:

                    if (!dragging && !animating) {
                        toggleExpanded();
                    }

                    dragging = false;
                    return true;

                case MotionEvent.ACTION_CANCEL:

                    dragging = false;
                    return true;
            }

            return false;
        };
    }

    private void clampPosition() {

        if (params == null) return;

        int screenWidth = context.getResources()
            .getDisplayMetrics().widthPixels;

        int screenHeight = context.getResources()
            .getDisplayMetrics().heightPixels;

        int width = params.width;
        int height = params.height;

        params.x = Math.max(
            0,
            Math.min(params.x, Math.max(0, screenWidth - width))
        );

        params.y = Math.max(
            0,
            Math.min(params.y, Math.max(0, screenHeight - height))
        );
    }

    private void refreshText() {

        if (titleText != null) {
            titleText.setText(title);
        }

        if (timerText != null) {
            timerText.setText(timer);
        }

        if (statusText != null) {
            statusText.setText(status);
        }
    }

    private TextView text(
            String value,
            int size,
            int color) {

        TextView tv = new TextView(context);

        tv.setText(value);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setIncludeFontPadding(false);

        return tv;
    }

    private GradientDrawable panelBackground(int radius) {

        GradientDrawable bg = new GradientDrawable();

        bg.setColor(expanded ? PANEL : BG);
        bg.setCornerRadius(dp(radius));
        bg.setStroke(dp(1), BORDER);

        return bg;
    }

    private int dp(int value) {

        return Math.round(
            value * context.getResources()
                .getDisplayMetrics().density
        );
    }
}
