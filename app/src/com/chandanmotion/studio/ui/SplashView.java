package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import com.chandanmotion.studio.render.FontManager;

/**
 * Full-screen animated intro splash featuring orbital rings, CM emblem,
 * and "Developed by Chandan Das" golden shimmer animation.
 */
public class SplashView extends View {
    public interface OnDone {
        void onFinished();
    }

    private final OnDone onDone;
    private final long startMs;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean finished = false;

    public SplashView(Context ctx, OnDone onDone) {
        super(ctx);
        this.onDone = onDone;
        this.startMs = SystemClock.uptimeMillis();
        setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                finishNow();
            }
        });
    }

    private void finishNow() {
        if (finished) return;
        finished = true;
        if (onDone != null) onDone.onFinished();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        long elapsed = SystemClock.uptimeMillis() - startMs;
        float t = Math.min(1f, elapsed / 2600f);

        // Background
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFF060910, 0xFF10182C, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float cx = w * 0.5f, cy = h * 0.42f;
        float radius = Math.min(w, h) * 0.16f;

        // Rotating orbital studio rings
        float ringScale = Math.min(1f, t * 2.2f);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Theme.dp(getContext(), 2.5f));
        stroke.setColor(0x8822D3EE);
        RectF r1 = new RectF(cx - radius * 1.45f * ringScale, cy - radius * 1.45f * ringScale,
                cx + radius * 1.45f * ringScale, cy + radius * 1.45f * ringScale);
        canvas.drawArc(r1, (elapsed * 0.14f) % 360, 220, false, stroke);

        stroke.setColor(0xAAF5B731);
        RectF r2 = new RectF(cx - radius * 1.2f * ringScale, cy - radius * 1.2f * ringScale,
                cx + radius * 1.2f * ringScale, cy + radius * 1.2f * ringScale);
        canvas.drawArc(r2, (-elapsed * 0.18f) % 360, 250, false, stroke);

        // Center emblem
        float pop = Math.min(1f, elapsed / 450f);
        float easePop = 1f - (float) Math.pow(1f - pop, 3);
        canvas.save();
        canvas.scale(easePop, easePop, cx, cy);
        paint.setColor(0xFF161F34);
        canvas.drawCircle(cx, cy, radius, paint);
        stroke.setColor(Theme.GOLD);
        stroke.setStrokeWidth(Theme.dp(getContext(), 3));
        canvas.drawCircle(cx, cy, radius, stroke);

        // Play + Code brackets inside emblem
        paint.setColor(Theme.GOLD);
        Path play = new Path();
        play.moveTo(cx - radius * 0.22f, cy - radius * 0.34f);
        play.lineTo(cx + radius * 0.38f, cy);
        play.lineTo(cx - radius * 0.22f, cy + radius * 0.34f);
        play.close();
        canvas.drawPath(play, paint);
        canvas.restore();

        // Title: ChandanMotion
        float titleAlpha = Math.max(0f, Math.min(1f, (elapsed - 250) / 500f));
        float titleY = cy + radius * 1.95f + (1f - titleAlpha) * 28f;
        textP.setTypeface(FontManager.get(getContext(), "HindSiliguri-Bold.ttf"));
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setTextSize(Theme.dp(getContext(), 30));
        textP.setColor((Math.round(titleAlpha * 255) << 24) | 0x00FFFFFF);
        canvas.drawText("ChandanMotion", cx, titleY, textP);

        // Coder Studio subtitle
        float subAlpha = Math.max(0f, Math.min(1f, (elapsed - 550) / 450f));
        textP.setTypeface(FontManager.get(getContext(), "JetBrainsMono-Regular.ttf"));
        textP.setTextSize(Theme.dp(getContext(), 12));
        textP.setColor((Math.round(subAlpha * 255) << 24) | 0x0022D3EE);
        canvas.drawText("< PRO CODER & MOTION STUDIO />", cx, titleY + Theme.dp(getContext(), 26), textP);

        // "Developed by Chandan Das" with golden shimmer sweep
        float devAlpha = Math.max(0f, Math.min(1f, (elapsed - 750) / 550f));
        float devY = h * 0.84f + (1f - devAlpha) * 24f;
        textP.setTypeface(FontManager.get(getContext(), "HindSiliguri-Bold.ttf"));
        textP.setTextSize(Theme.dp(getContext(), 16));
        float shimmerX = ((elapsed % 1600) / 1600f) * w;
        textP.setShader(new LinearGradient(shimmerX - 180, devY, shimmerX + 180, devY,
                new int[]{Theme.GOLD_DARK, 0xFFFFF3C4, Theme.GOLD_DARK}, null, Shader.TileMode.CLAMP));
        textP.setAlpha(Math.round(devAlpha * 255));
        canvas.drawText("Developed by Chandan Das", cx, devY, textP);
        textP.setShader(null);
        textP.setAlpha(255);

        if (elapsed >= 2700 && !finished) {
            post(new Runnable() {
                public void run() { finishNow(); }
            });
        } else if (!finished) {
            postInvalidateOnAnimation();
        }
    }
}
