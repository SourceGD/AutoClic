package com.romain.autoclic;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;

/**
 * Service d'accessibilité : affiche une cible déplaçable (où cliquer)
 * et un bouton ▶/■ déplaçable (démarrer / arrêter les clics).
 */
public class ClickService extends AccessibilityService {

    private WindowManager wm;
    private View target;
    private WindowManager.LayoutParams targetParams;
    private TextView button;
    private WindowManager.LayoutParams buttonParams;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running = false;
    private int intervalMs = 10;
    private float tapX, tapY;

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int size = dp(60);

        // --- Cible (rond rouge) : à placer sur le cookie ---
        target = new View(this);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x55FF0000);
        circle.setStroke(dp(3), Color.RED);
        target.setBackground(circle);
        targetParams = overlayParams(size, size);
        targetParams.x = dm.widthPixels / 2 - size / 2;
        targetParams.y = dm.heightPixels / 2 - size / 2;
        wm.addView(target, targetParams);
        makeDraggable(target, targetParams, null);

        // --- Bouton ▶ / ■ ---
        button = new TextView(this);
        button.setText("▶");
        button.setTextSize(26);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(0xCC2E7D32);
        button.setBackground(bg);
        buttonParams = overlayParams(size, size);
        buttonParams.x = dp(16);
        buttonParams.y = dp(200);
        wm.addView(button, buttonParams);
        makeDraggable(button, buttonParams, this::toggle);
    }

    private WindowManager.LayoutParams overlayParams(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    /** Déplacement au doigt ; un appui court sans glisser déclenche onTap. */
    private void makeDraggable(View v, WindowManager.LayoutParams p, Runnable onTap) {
        v.setOnTouchListener(new View.OnTouchListener() {
            int startX, startY;
            float downX, downY;
            boolean moved;

            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = p.x;
                        startY = p.y;
                        downX = e.getRawX();
                        downY = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        if (moved && !running) {
                            p.x = startX + (int) dx;
                            p.y = startY + (int) dy;
                            wm.updateViewLayout(view, p);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved && onTap != null) onTap.run();
                        return true;
                }
                return false;
            }
        });
    }

    private void toggle() {
        if (running) stop(); else start();
    }

    private void start() {
        SharedPreferences prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        intervalMs = Math.max(1, prefs.getInt("interval", 10));

        // Centre de la cible, en coordonnées écran
        int[] loc = new int[2];
        target.getLocationOnScreen(loc);
        tapX = loc[0] + target.getWidth() / 2f;
        tapY = loc[1] + target.getHeight() / 2f;

        // La cible devient "transparente au toucher" pour que les clics passent au jeu
        targetParams.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        wm.updateViewLayout(target, targetParams);
        target.setAlpha(0.3f);

        running = true;
        button.setText("■");
        ((GradientDrawable) button.getBackground()).setColor(0xCCC62828);
        fire();
    }

    private void stop() {
        running = false;
        handler.removeCallbacksAndMessages(null);
        if (target != null) {
            targetParams.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(target, targetParams);
            target.setAlpha(1f);
        }
        if (button != null) {
            button.setText("▶");
            ((GradientDrawable) button.getBackground()).setColor(0xCC2E7D32);
        }
    }

    /** Envoie une rafale de taps (jusqu'à 10 par geste), puis recommence. */
    private void fire() {
        if (!running) return;

        Path path = new Path();
        path.moveTo(tapX, tapY);

        int taps = Math.min(10, GestureDescription.getMaxStrokeCount());
        long duration = Math.max(1, Math.min(5, intervalMs / 2));

        GestureDescription.Builder builder = new GestureDescription.Builder();
        for (int i = 0; i < taps; i++) {
            builder.addStroke(new GestureDescription.StrokeDescription(
                    path, (long) i * intervalMs, duration));
        }

        boolean ok = dispatchGesture(builder.build(), new GestureResultCallback() {
            @Override
            public void onCompleted(GestureDescription g) {
                handler.post(() -> fire());
            }

            @Override
            public void onCancelled(GestureDescription g) {
                // Annulé (ex. tu touches l'écran) : on réessaie un peu plus tard
                handler.postDelayed(() -> fire(), 50);
            }
        }, null);

        if (!ok) stop();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override
    public void onInterrupt() {
        stop();
    }

    @Override
    public void onDestroy() {
        stop();
        if (wm != null) {
            if (target != null) wm.removeView(target);
            if (button != null) wm.removeView(button);
        }
        super.onDestroy();
    }
}
