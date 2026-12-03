package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** 60fps animated Coder Studio background with moving grid, waveform bars, glow orbs, and code glyphs. */
public class AnimatedBgView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String[] glyphs = {"{ }", "</>", "✦", "▶", "[ ]", "λ", "01", "⚡"};
    private final long startMs;

    public AnimatedBgView(Context ctx) {
        super(ctx);
        startMs = android.os.SystemClock.uptimeMillis();
        glyphPaint.setTextSize(Theme.dp(ctx, 14));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        long t = android.os.SystemClock.uptimeMillis() - startMs;

        // Deep studio gradient
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFF060910, 0xFF0F1629, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Moving ambient orbs
        float ox1 = w * 0.25f + (float) Math.sin(t * 0.0005) * w * 0.16f;
        float oy1 = h * 0.18f + (float) Math.cos(t * 0.0004) * h * 0.08f;
        paint.setShader(new RadialGradient(ox1, oy1, w * 0.65f, 0x26F5B731, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        float ox2 = w * 0.80f + (float) Math.cos(t * 0.00045) * w * 0.14f;
        float oy2 = h * 0.72f + (float) Math.sin(t * 0.00055) * h * 0.10f;
        paint.setShader(new RadialGradient(ox2, oy2, w * 0.58f, 0x2222D3EE, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Subtle scrolling coder grid
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0x11FFFFFF);
        float step = Theme.dp(getContext(), 32);
        float offset = (t * 0.014f) % step;
        for (float x = -step + offset; x < w; x += step) canvas.drawLine(x, 0, x, h, paint);
        for (float y = -step + offset; y < h; y += step) canvas.drawLine(0, y, w, y, paint);
        paint.setStyle(Paint.Style.FILL);

        // Subtle animated studio equalizer / waveform at bottom edge
        int bars = 24;
        float bw = w / (float) bars;
        for (int i = 0; i < bars; i++) {
            float bh = Theme.dp(getContext(), 6) + (float) (Math.abs(Math.sin(t * 0.003 + i * 0.55)) * Theme.dp(getContext(), 22));
            paint.setColor(i % 2 == 0 ? 0x16F5B731 : 0x1422D3EE);
            canvas.drawRoundRect(i * bw + 3, h - bh, (i + 1) * bw - 3, h, 4, 4, paint);
        }

        // Floating coder/motion symbols
        for (int i = 0; i < 16; i++) {
            float px = ((i * 193 + t * (0.015f + (i % 3) * 0.006f)) % (w + 60)) - 30;
            float py = (h - ((i * 251 + t * (0.020f + (i % 4) * 0.004f)) % (h + 60))) + 30;
            glyphPaint.setColor(i % 3 == 0 ? 0x28F5B731 : (i % 3 == 1 ? 0x2422D3EE : 0x1EA78BFA));
            canvas.drawText(glyphs[i % glyphs.length], px, py, glyphPaint);
        }

        postInvalidateOnAnimation();
    }
}
