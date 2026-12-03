package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import com.chandanmotion.studio.render.FontManager;

/**
 * Full-screen animated Splash Screen with ChandanMotion { ▶ } vector logo,
 * glowing particle burst, and "Developed by Chandan Das" golden shimmer.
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
        float t = Math.min(1f, elapsed / 2900f);

        // Deep studio gradient background
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFF050810, 0xFF101930, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float cx = w * 0.5f, cy = h * 0.40f;
        float radius = Math.min(w, h) * 0.15f;

        // Ambient radial pulse behind logo
        float pulse = 1f + 0.12f * (float) Math.sin(elapsed * 0.006);
        paint.setShader(new RadialGradient(cx, cy, radius * 2.6f * pulse,
                0x44F5B731, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 2.6f * pulse, paint);
        paint.setShader(null);

        // Orbiting glowing particles
        for (int i = 0; i < 12; i++) {
            double ang = (elapsed * 0.0018) + (i * Math.PI * 2.0 / 12.0);
            float dist = radius * (1.65f + 0.25f * (float) Math.sin(elapsed * 0.003 + i));
            float px = cx + (float) Math.cos(ang) * dist;
            float py = cy + (float) Math.sin(ang) * dist;
            paint.setColor(i % 2 == 0 ? 0xAAF5B731 : 0xAA22D3EE);
            canvas.drawCircle(px, py, Theme.dp(getContext(), (i % 3) + 2), paint);
        }

        // Rotating orbital studio rings
        float ringScale = Math.min(1f, t * 2.2f);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(Theme.dp(getContext(), 3));
        stroke.setColor(0xBB22D3EE);
        RectF r1 = new RectF(cx - radius * 1.48f * ringScale, cy - radius * 1.48f * ringScale,
                cx + radius * 1.48f * ringScale, cy + radius * 1.48f * ringScale);
        canvas.drawArc(r1, (elapsed * 0.16f) % 360, 210, false, stroke);

        stroke.setColor(0xCCF5B731);
        RectF r2 = new RectF(cx - radius * 1.24f * ringScale, cy - radius * 1.24f * ringScale,
                cx + radius * 1.24f * ringScale, cy + radius * 1.24f * ringScale);
        canvas.drawArc(r2, (-elapsed * 0.20f) % 360, 250, false, stroke);

        // Center Logo Badge: { ▶ }
        float pop = Math.min(1f, elapsed / 480f);
        float easePop = 1f - (float) Math.pow(1f - pop, 3);
        canvas.save();
        canvas.scale(easePop, easePop, cx, cy);

        paint.setShader(new LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius,
                0xFF1A2540, 0xFF0C1222, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);

        stroke.setColor(Theme.GOLD);
        stroke.setStrokeWidth(Theme.dp(getContext(), 3.2f));
        canvas.drawCircle(cx, cy, radius, stroke);

        // Code brackets < > in cyan
        stroke.setColor(Theme.CYAN);
        stroke.setStrokeWidth(Theme.dp(getContext(), 3.5f));
        Path br = new Path();
        br.moveTo(cx - radius * 0.42f, cy - radius * 0.26f);
        br.lineTo(cx - radius * 0.62f, cy);
        br.lineTo(cx - radius * 0.42f, cy + radius * 0.26f);
        br.moveTo(cx + radius * 0.42f, cy - radius * 0.26f);
        br.lineTo(cx + radius * 0.62f, cy);
        br.lineTo(cx + radius * 0.42f, cy + radius * 0.26f);
        canvas.drawPath(br, stroke);

        // Play triangle in gold
        paint.setColor(Theme.GOLD);
        Path play = new Path();
        play.moveTo(cx - radius * 0.16f, cy - radius * 0.30f);
        play.lineTo(cx + radius * 0.34f, cy);
        play.lineTo(cx - radius * 0.16f, cy + radius * 0.30f);
        play.close();
        canvas.drawPath(play, paint);
        canvas.restore();

        // App Title: ChandanMotion
        float titleAlpha = Math.max(0f, Math.min(1f, (elapsed - 220) / 480f));
        float titleY = cy + radius * 2.02f + (1f - titleAlpha) * 30f;
        textP.setTypeface(FontManager.get(getContext(), "HindSiliguri-Bold.ttf"));
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setTextSize(Theme.dp(getContext(), 32));
        textP.setColor((Math.round(titleAlpha * 255) << 24) | 0x00FFFFFF);
        canvas.drawText("ChandanMotion", cx, titleY, textP);

        // Coder Studio subtitle
        float subAlpha = Math.max(0f, Math.min(1f, (elapsed - 500) / 450f));
        textP.setTypeface(FontManager.get(getContext(), "JetBrainsMono-Regular.ttf"));
        textP.setTextSize(Theme.dp(getContext(), 12));
        textP.setColor((Math.round(subAlpha * 255) << 24) | 0x0022D3EE);
        canvas.drawText("< PRO CODER & MOTION STUDIO />", cx, titleY + Theme.dp(getContext(), 26), textP);

        // "Developed by Chandan Das" with golden shimmer sweep
        float devAlpha = Math.max(0f, Math.min(1f, (elapsed - 700) / 500f));
        float devY = h * 0.84f + (1f - devAlpha) * 24f;
        textP.setTypeface(FontManager.get(getContext(), "HindSiliguri-Bold.ttf"));
        textP.setTextSize(Theme.dp(getContext(), 17));
        float shimmerX = ((elapsed % 1400) / 1400f) * w;
        textP.setShader(new LinearGradient(shimmerX - 180, devY, shimmerX + 180, devY,
                new int[]{Theme.GOLD_DARK, 0xFFFFF7D6, Theme.GOLD_DARK}, null, Shader.TileMode.CLAMP));
        textP.setAlpha(Math.round(devAlpha * 255));
        canvas.drawText("Developed by Chandan Das", cx, devY, textP);
        textP.setShader(null);
        textP.setAlpha(255);

        if (elapsed >= 3000 && !finished) {
            post(new Runnable() {
                public void run() { finishNow(); }
            });
        } else if (!finished) {
            postInvalidateOnAnimation();
        }
    }
}
