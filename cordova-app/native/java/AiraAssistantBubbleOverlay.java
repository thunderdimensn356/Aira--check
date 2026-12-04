package com.aira.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

public class AiraAssistantBubbleOverlay {

    private static AiraAssistantBubbleOverlay instance;

    private final Context context;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private ImageView avatar;
    private WindowManager.LayoutParams params;

    private boolean visible = false;
    private String currentState = "idle";

    private ValueAnimator pulseAnimator;

    private static final int SIZE = 76;

    private AiraAssistantBubbleOverlay(Context context) {
        this.context = context.getApplicationContext();
        this.wm = (WindowManager)
                this.context.getSystemService(Context.WINDOW_SERVICE);
    }

    public static synchronized AiraAssistantBubbleOverlay get(Context context) {
        if (instance == null) {
            instance = new AiraAssistantBubbleOverlay(context);
        }
        return instance;
    }

    private int dp(float value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        );
    }

    public boolean isVisible() {
        return visible;
    }

    public void show() {
        handler.post(() -> {
            if (visible || wm == null) return;

            try {
                root = new FrameLayout(context);
                root.setClipChildren(false);
                root.setClipToPadding(false);

                params = new WindowManager.LayoutParams(
                        dp(SIZE),
                        dp(SIZE),
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT
                );

                params.gravity = Gravity.TOP | Gravity.END;
                params.x = dp(12);
                params.y = dp(180);

                buildBubble();

                wm.addView(root, params);
                visible = true;

                root.setAlpha(0f);
                root.setScaleX(0.7f);
                root.setScaleY(0.7f);

                root.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(300)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .start();

                applyState(currentState);

            } catch (Exception e) {
                visible = false;
                root = null;
                avatar = null;
                android.util.Log.e("AiraOrb", "Show failed", e);
            }
        });
    }

    private void buildBubble() {
        root.removeAllViews();

        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(Color.rgb(12, 18, 35));
        background.setStroke(dp(3), Color.rgb(65, 170, 255));

        avatar = new ImageView(context);
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackground(background);
        avatar.setClipToOutline(true);

        try {
            Bitmap bitmap = BitmapFactory.decodeStream(
                    context.getAssets().open("www/self/neutral.png")
            );

            if (bitmap != null) {
                avatar.setImageBitmap(bitmap);
            } else {
                avatar.setImageResource(
                        android.R.drawable.sym_def_app_icon
                );
            }

        } catch (Exception e) {
            android.util.Log.e("AiraOrb", "Avatar image unavailable", e);
            avatar.setImageResource(
                    android.R.drawable.sym_def_app_icon
            );
        }

        FrameLayout.LayoutParams imageParams =
                new FrameLayout.LayoutParams(
                        -1,
                        -1,
                        Gravity.CENTER
                );

        root.addView(avatar, imageParams);

        root.setOnTouchListener(new View.OnTouchListener() {

            private float downX;
            private float downY;
            private int startX;
            private int startY;
            private boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent event) {

                switch (event.getAction()) {

                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();

                        startX = params.x;
                        startY = params.y;

                        moved = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:

                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;

                        if (Math.abs(dx) > dp(6)
                                || Math.abs(dy) > dp(6)) {
                            moved = true;
                        }

                        if (moved) {
                            params.x = startX - (int) dx;
                            params.y = startY + (int) dy;

                            try {
                                wm.updateViewLayout(root, params);
                            } catch (Exception e) {
                                android.util.Log.e(
                                        "AiraOrb",
                                        "Drag update failed",
                                        e
                                );
                            }
                        }

                        return true;

                    case MotionEvent.ACTION_UP:

                        if (!moved) {
                            openAiraChat();
                        }

                        view.performClick();
                        return true;

                    case MotionEvent.ACTION_CANCEL:
                        return true;
                }

                return true;
            }
        });

        root.setOnClickListener(v -> {
            // Touch handling is performed by the drag listener.
        });
    }

    private void openAiraChat() {
        try {
            Intent launch = context.getPackageManager()
                    .getLaunchIntentForPackage(context.getPackageName());

            if (launch == null) {
                android.util.Log.e(
                        "AiraOrb",
                        "Launch intent unavailable"
                );
                return;
            }

            launch.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            launch.putExtra("aira_open_chat", true);
            context.startActivity(launch);

        } catch (Exception e) {
            android.util.Log.e(
                    "AiraOrb",
                    "Unable to open AIRA",
                    e
            );
        }
    }

    public void setState(String state) {
        if (state == null) return;

        handler.post(() -> {
            currentState = state.toLowerCase();
            applyState(currentState);
        });
    }

    private void applyState(String state) {
        if (!visible || avatar == null) return;

        stopPulse();

        avatar.setAlpha(1f);
        avatar.setScaleX(1f);
        avatar.setScaleY(1f);

        switch (state) {

            case "listening":
                avatar.setAlpha(0.9f);
                startPulse(1.0f, 1.13f, 850);
                break;

            case "thinking":
                avatar.setAlpha(0.72f);
                startPulse(0.96f, 1.04f, 1200);
                break;

            case "speaking":
                avatar.setAlpha(1f);
                startPulse(1.0f, 1.16f, 420);
                break;

            default:
                avatar.setAlpha(1f);
                startPulse(1.0f, 1.06f, 1700);
                break;
        }
    }

    private void startPulse(
            float minimum,
            float maximum,
            long duration
    ) {
        if (avatar == null) return;

        pulseAnimator = ValueAnimator.ofFloat(
                minimum,
                maximum,
                minimum
        );

        pulseAnimator.setDuration(duration);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.setInterpolator(
                new AccelerateDecelerateInterpolator()
        );

        pulseAnimator.addUpdateListener(animation -> {
            if (avatar != null) {
                float scale = (float) animation.getAnimatedValue();

                avatar.setScaleX(scale);
                avatar.setScaleY(scale);
            }
        });

        pulseAnimator.start();
    }

    private void stopPulse() {
        if (pulseAnimator != null) {
            pulseAnimator.cancel();
            pulseAnimator = null;
        }
    }

    public void hide() {
        handler.post(() -> {

            if (!visible) return;

            stopPulse();

            try {
                if (root != null) {
                    root.animate().cancel();
                    wm.removeView(root);
                }

            } catch (Exception e) {
                android.util.Log.e(
                        "AiraOrb",
                        "Hide failed",
                        e
                );
            }

            root = null;
            avatar = null;
            params = null;

            visible = false;
        });
    }
}
