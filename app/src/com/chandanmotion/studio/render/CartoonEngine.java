package com.chandanmotion.studio.render;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Deterministic frame-by-frame 2D Cartoon & Vector Sticker renderer.
 * Every pose (blinking eyes, talking mouth, bobbing head, waving hand, rocket thrust,
 * flame flicker) is computed purely from scene time `tSec` so live preview and
 * 30/60 FPS MP4 export match frame-for-frame.
 */
public class CartoonEngine {

    private static final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    static {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    public static boolean isCartoonOrSticker(String type) {
        if (type == null) return false;
        String t = type.toLowerCase();
        return t.startsWith("cartoon_") || t.startsWith("sticker_");
    }

    public static void draw(Canvas canvas, String type, float ew, float eh, float tSec, int accent, int alpha) {
        if (type == null) return;
        String t = type.toLowerCase();
        float size = Math.min(ew, eh);
        if (size < 20) size = 120;

        switch (t) {
            case "cartoon_host":
                drawCharacter(canvas, size, tSec, accent, alpha, 0);
                break;
            case "cartoon_coder":
                drawCharacter(canvas, size, tSec, accent, alpha, 1);
                break;
            case "cartoon_islamic":
                drawCharacter(canvas, size, tSec, accent, alpha, 2);
                break;
            case "cartoon_teacher":
                drawCharacter(canvas, size, tSec, accent, alpha, 3);
                break;
            case "cartoon_boy":
                drawCharacter(canvas, size, tSec, accent, alpha, 4);
                break;
            case "cartoon_girl":
                drawCharacter(canvas, size, tSec, accent, alpha, 5);
                break;
            case "cartoon_businessman":
                drawCharacter(canvas, size, tSec, accent, alpha, 6);
                break;
            case "cartoon_doctor":
                drawCharacter(canvas, size, tSec, accent, alpha, 7);
                break;
            case "sticker_rocket":
                drawRocket(canvas, size, tSec, accent, alpha);
                break;
            case "sticker_fire":
                drawFire(canvas, size, tSec, alpha);
                break;
            case "sticker_lightbulb":
                drawLightbulb(canvas, size, tSec, accent, alpha);
                break;
            case "sticker_trophy":
                drawTrophy(canvas, size, tSec, accent, alpha);
                break;
            case "sticker_heart":
                drawHeart(canvas, size, tSec, alpha);
                break;
            case "sticker_subscribe":
                drawSubscribe(canvas, ew, eh, tSec, alpha);
                break;
        }
    }

    /** mode: 0=host, 1=coder, 2=islamic, 3=teacher, 4=boy, 5=girl, 6=businessman, 7=doctor */
    private static void drawCharacter(Canvas c, float s, float t, int accent, int a, int mode) {
        float bob = (float) Math.sin(t * 3.5f) * s * 0.025f;
        c.save();
        c.translate(0, bob);

        int outfitCol = mode == 1 ? 0xFF1E293B
                : (mode == 2 ? 0xFF065F46
                : (mode == 3 ? 0xFF1D4ED8
                : (mode == 4 ? 0xFFEA580C
                : (mode == 5 ? 0xFFDB2777
                : (mode == 6 ? 0xFF0F172A
                : (mode == 7 ? 0xFFF1F5F9 : 0xFF4F46E5))))));
        int skinCol = 0xFFF2C6A0;
        int lineCol = applyA(0xFF090D16, a);

        stroke.setColor(lineCol);
        stroke.setStrokeWidth(Math.max(3f, s * 0.028f));

        // Body / Torso
        RectF body = new RectF(-s * 0.30f, s * 0.06f, s * 0.30f, s * 0.48f);
        fill.setColor(applyA(outfitCol, a));
        c.drawRoundRect(body, s * 0.14f, s * 0.14f, fill);
        c.drawRoundRect(body, s * 0.14f, s * 0.14f, stroke);

        // Waving right arm
        float wave = (float) Math.sin(t * 6.0f) * 18f;
        c.save();
        c.translate(s * 0.26f, s * 0.18f);
        c.rotate(-35f + wave);
        fill.setColor(applyA(outfitCol, a));
        RectF arm = new RectF(0, -s * 0.055f, s * 0.24f, s * 0.055f);
        c.drawRoundRect(arm, s * 0.05f, s * 0.05f, fill);
        c.drawRoundRect(arm, s * 0.05f, s * 0.05f, stroke);
        fill.setColor(applyA(skinCol, a));
        c.drawCircle(s * 0.25f, 0, s * 0.065f, fill);
        c.drawCircle(s * 0.25f, 0, s * 0.065f, stroke);
        c.restore();

        // Head
        float headY = -s * 0.18f;
        float headR = s * 0.23f;
        fill.setColor(applyA(skinCol, a));
        c.drawCircle(0, headY, headR, fill);
        c.drawCircle(0, headY, headR, stroke);

        // Hair / Cap / Glasses
        if (mode == 2) {
            // White Islamic cap (Topi)
            fill.setColor(applyA(0xFFF8FAFC, a));
            RectF cap = new RectF(-headR * 0.88f, headY - headR * 1.05f, headR * 0.88f, headY - headR * 0.32f);
            c.drawRoundRect(cap, headR * 0.4f, headR * 0.4f, fill);
            c.drawRoundRect(cap, headR * 0.4f, headR * 0.4f, stroke);
        } else if (mode == 5) {
            // Girl hair + ponytail
            fill.setColor(applyA(0xFF18181B, a));
            c.drawCircle(-headR * 0.95f, headY + headR * 0.1f, headR * 0.35f, fill);
            c.drawCircle(headR * 0.95f, headY + headR * 0.1f, headR * 0.35f, fill);
            Path hair = new Path();
            hair.addArc(new RectF(-headR * 1.02f, headY - headR * 1.08f, headR * 1.02f, headY + headR * 0.25f), 180, 180);
            hair.close();
            c.drawPath(hair, fill);
            c.drawPath(hair, stroke);
        } else {
            // Stylish cartoon hair
            fill.setColor(applyA(0xFF18181B, a));
            Path hair = new Path();
            hair.addArc(new RectF(-headR * 1.02f, headY - headR * 1.08f, headR * 1.02f, headY + headR * 0.2f), 185, 170);
            hair.close();
            c.drawPath(hair, fill);
            c.drawPath(hair, stroke);
        }

        // Tie for businessman or stethoscope for doctor
        if (mode == 6) {
            fill.setColor(applyA(0xFFEF4444, a));
            Path tie = new Path();
            tie.moveTo(-s * 0.04f, s * 0.08f);
            tie.lineTo(s * 0.04f, s * 0.08f);
            tie.lineTo(s * 0.05f, s * 0.32f);
            tie.lineTo(0, s * 0.39f);
            tie.lineTo(-s * 0.05f, s * 0.32f);
            tie.close();
            c.drawPath(tie, fill);
        } else if (mode == 7) {
            stroke.setColor(applyA(0xFF0EA5E9, a));
            c.drawArc(new RectF(-s * 0.14f, s * 0.05f, s * 0.14f, s * 0.28f), 0, 180, false, stroke);
            stroke.setColor(lineCol);
        }

        // Blinking eyes every ~3.2s
        float blinkCycle = t % 3.2f;
        boolean blinking = blinkCycle > 3.05f;
        float eyeY = headY - headR * 0.05f;
        float eyeOff = headR * 0.34f;
        if (blinking) {
            c.drawLine(-eyeOff - s * 0.03f, eyeY, -eyeOff + s * 0.03f, eyeY, stroke);
            c.drawLine(eyeOff - s * 0.03f, eyeY, eyeOff + s * 0.03f, eyeY, stroke);
        } else {
            fill.setColor(applyA(0xFFFFFFFF, a));
            c.drawCircle(-eyeOff, eyeY, s * 0.045f, fill);
            c.drawCircle(eyeOff, eyeY, s * 0.045f, fill);
            fill.setColor(applyA(0xFF0F172A, a));
            c.drawCircle(-eyeOff + s * 0.01f, eyeY, s * 0.025f, fill);
            c.drawCircle(eyeOff + s * 0.01f, eyeY, s * 0.025f, fill);
        }

        // Coder / Teacher glasses
        if (mode == 1 || mode == 3) {
            stroke.setColor(applyA(accent, a));
            c.drawRoundRect(-eyeOff - s * 0.06f, eyeY - s * 0.05f, -eyeOff + s * 0.06f, eyeY + s * 0.05f, 6, 6, stroke);
            c.drawRoundRect(eyeOff - s * 0.06f, eyeY - s * 0.05f, eyeOff + s * 0.06f, eyeY + s * 0.05f, 6, 6, stroke);
            c.drawLine(-eyeOff + s * 0.06f, eyeY, eyeOff - s * 0.06f, eyeY, stroke);
            stroke.setColor(lineCol);
        }

        // Animated lip-sync talking mouth
        float talk = (float) Math.abs(Math.sin(t * 11.0f));
        float mouthW = s * 0.09f;
        float mouthH = s * (0.015f + 0.055f * talk);
        fill.setColor(applyA(0xFF9F1239, a));
        RectF mouth = new RectF(-mouthW, headY + headR * 0.35f - mouthH * 0.5f,
                mouthW, headY + headR * 0.35f + mouthH * 0.5f);
        c.drawOval(mouth, fill);
        c.drawOval(mouth, stroke);

        // Mode 1 Coder Laptop Badge in front
        if (mode == 1) {
            fill.setColor(applyA(0xFF334155, a));
            RectF lap = new RectF(-s * 0.24f, s * 0.20f, s * 0.24f, s * 0.44f);
            c.drawRoundRect(lap, s * 0.03f, s * 0.03f, fill);
            c.drawRoundRect(lap, s * 0.03f, s * 0.03f, stroke);
            fill.setColor(applyA(0xFF22D3EE, a));
            c.drawCircle(0, s * 0.32f, s * 0.035f, fill);
        }
        c.restore();
    }

    private static void drawRocket(Canvas c, float s, float t, int accent, int a) {
        float shake = (float) Math.sin(t * 25f) * s * 0.015f;
        c.save();
        c.translate(shake, (float) Math.cos(t * 4f) * s * 0.03f);
        stroke.setColor(applyA(0xFF090D16, a));
        stroke.setStrokeWidth(Math.max(3f, s * 0.025f));

        // Exhaust flame
        float fl = s * (0.20f + 0.09f * (float) Math.sin(t * 30f));
        fill.setColor(applyA(0xFFF97316, a));
        Path flame = new Path();
        flame.moveTo(-s * 0.10f, s * 0.22f);
        flame.lineTo(0, s * 0.22f + fl);
        flame.lineTo(s * 0.10f, s * 0.22f);
        flame.close();
        c.drawPath(flame, fill);

        // Rocket fins
        fill.setColor(applyA(0xFFEF4444, a));
        Path fins = new Path();
        fins.moveTo(-s * 0.15f, s * 0.05f);
        fins.lineTo(-s * 0.28f, s * 0.24f);
        fins.lineTo(-s * 0.12f, s * 0.20f);
        fins.moveTo(s * 0.15f, s * 0.05f);
        fins.lineTo(s * 0.28f, s * 0.24f);
        fins.lineTo(s * 0.12f, s * 0.20f);
        c.drawPath(fins, fill);
        c.drawPath(fins, stroke);

        // Body
        fill.setColor(applyA(0xFFF8FAFC, a));
        RectF body = new RectF(-s * 0.16f, -s * 0.34f, s * 0.16f, s * 0.24f);
        c.drawRoundRect(body, s * 0.16f, s * 0.26f, fill);
        c.drawRoundRect(body, s * 0.16f, s * 0.26f, stroke);

        // Window
        fill.setColor(applyA(0xFF22D3EE, a));
        c.drawCircle(0, -s * 0.06f, s * 0.075f, fill);
        c.drawCircle(0, -s * 0.06f, s * 0.075f, stroke);
        c.restore();
    }

    private static void drawFire(Canvas c, float s, float t, int a) {
        float sway = (float) Math.sin(t * 14f) * s * 0.04f;
        fill.setColor(applyA(0xFFF97316, a));
        Path p = new Path();
        p.moveTo(0, -s * 0.42f);
        p.quadTo(s * 0.36f + sway, -s * 0.05f, s * 0.24f, s * 0.34f);
        p.quadTo(0, s * 0.45f, -s * 0.24f, s * 0.34f);
        p.quadTo(-s * 0.36f + sway, -s * 0.05f, 0, -s * 0.42f);
        c.drawPath(p, fill);

        fill.setColor(applyA(0xFFFACC15, a));
        Path inner = new Path();
        inner.moveTo(sway * 0.4f, -s * 0.18f);
        inner.quadTo(s * 0.18f, s * 0.08f, s * 0.12f, s * 0.30f);
        inner.quadTo(0, s * 0.36f, -s * 0.12f, s * 0.30f);
        inner.quadTo(-s * 0.18f, s * 0.08f, sway * 0.4f, -s * 0.18f);
        c.drawPath(inner, fill);
    }

    private static void drawLightbulb(Canvas c, float s, float t, int accent, int a) {
        float glow = 0.6f + 0.4f * (float) Math.sin(t * 6f);
        fill.setColor(applyA(0xFFFACC15, Math.round(a * 0.35f * glow)));
        c.drawCircle(0, -s * 0.08f, s * 0.38f, fill);
        fill.setColor(applyA(0xFFFDE047, a));
        c.drawCircle(0, -s * 0.08f, s * 0.22f, fill);
        fill.setColor(applyA(0xFF475569, a));
        c.drawRoundRect(-s * 0.10f, s * 0.14f, s * 0.10f, s * 0.30f, 6, 6, fill);
    }

    private static void drawTrophy(Canvas c, float s, float t, int accent, int a) {
        float tilt = (float) Math.sin(t * 3f) * 5f;
        c.save();
        c.rotate(tilt);
        fill.setColor(applyA(0xFFF5B731, a));
        Path cup = new Path();
        cup.moveTo(-s * 0.26f, -s * 0.30f);
        cup.lineTo(s * 0.26f, -s * 0.30f);
        cup.lineTo(s * 0.16f, s * 0.08f);
        cup.lineTo(-s * 0.16f, s * 0.08f);
        cup.close();
        c.drawPath(cup, fill);
        c.drawRect(-s * 0.05f, s * 0.08f, s * 0.05f, s * 0.26f, fill);
        c.drawRoundRect(-s * 0.20f, s * 0.24f, s * 0.20f, s * 0.34f, 6, 6, fill);
        c.restore();
    }

    private static void drawHeart(Canvas c, float s, float t, int a) {
        float beat = 1f + 0.10f * (float) Math.abs(Math.sin(t * 5f));
        c.save();
        c.scale(beat, beat);
        fill.setColor(applyA(0xFFF43F5E, a));
        Path p = new Path();
        p.moveTo(0, s * 0.32f);
        p.cubicTo(-s * 0.48f, s * 0.02f, -s * 0.38f, -s * 0.36f, 0, -s * 0.12f);
        p.cubicTo(s * 0.38f, -s * 0.36f, s * 0.48f, s * 0.02f, 0, s * 0.32f);
        c.drawPath(p, fill);
        c.restore();
    }

    private static void drawSubscribe(Canvas c, float ew, float eh, float t, int a) {
        float bw = Math.max(ew, 220f), bh = Math.max(eh * 0.38f, 64f);
        float pulse = 1f + 0.05f * (float) Math.sin(t * 5f);
        c.save();
        c.scale(pulse, pulse);
        fill.setColor(applyA(0xFFEF4444, a));
        c.drawRoundRect(-bw * 0.5f, -bh * 0.5f, bw * 0.5f, bh * 0.5f, bh * 0.45f, bh * 0.45f, fill);
        fill.setColor(applyA(0xFFFFFFFF, a));
        fill.setTextAlign(Paint.Align.CENTER);
        fill.setTextSize(bh * 0.45f);
        Paint.FontMetrics fm = fill.getFontMetrics();
        c.drawText("SUBSCRIBE ▶", 0, -(fm.ascent + fm.descent) * 0.5f, fill);
        fill.setTextAlign(Paint.Align.LEFT);
        c.restore();
    }

    public static void drawOverlay(Canvas c, int w, int h, String overlay, long tMs) {
        if (overlay == null || overlay.isEmpty() || "none".equals(overlay)) return;
        float t = tMs / 1000f;
        if ("rain".equals(overlay)) {
            stroke.setColor(0x6693C5FD);
            stroke.setStrokeWidth(2.2f);
            for (int i = 0; i < 42; i++) {
                float x = ((i * 173 + t * 180f) % (w + 60)) - 30;
                float y = ((i * 257 + t * 950f) % (h + 60)) - 30;
                c.drawLine(x, y, x - 12, y + 32, stroke);
            }
        } else if ("snow".equals(overlay)) {
            fill.setColor(0xBBFFFFFF);
            for (int i = 0; i < 36; i++) {
                float x = ((i * 197 + (float) Math.sin(t + i) * 28f) % w + w) % w;
                float y = ((i * 211 + t * (90f + (i % 3) * 30f)) % h);
                c.drawCircle(x, y, 3f + (i % 4) * 1.5f, fill);
            }
        } else if ("bokeh".equals(overlay)) {
            for (int i = 0; i < 14; i++) {
                float x = ((i * 223 + (float) Math.sin(t * 0.6f + i) * 40f) % w + w) % w;
                float y = ((i * 307 + (float) Math.cos(t * 0.5f + i) * 40f) % h + h) % h;
                fill.setColor(i % 2 == 0 ? 0x1AF5B731 : 0x1A22D3EE);
                c.drawCircle(x, y, 22f + (i % 4) * 14f, fill);
            }
        } else if ("vignette".equals(overlay)) {
            fill.setShader(new android.graphics.RadialGradient(w * 0.5f, h * 0.5f, Math.max(w, h) * 0.65f,
                    new int[]{0x00000000, 0xAA000000}, new float[]{0.55f, 1.0f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, fill);
            fill.setShader(null);
        }
    }

    private static int applyA(int color, int a) {
        int origA = (color >>> 24) & 0xFF;
        int finalA = (origA * a) / 255;
        return (color & 0x00FFFFFF) | (finalA << 24);
    }
}
