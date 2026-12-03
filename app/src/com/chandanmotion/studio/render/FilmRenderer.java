package com.chandanmotion.studio.render;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Keyframe;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.model.Tpl;
import com.chandanmotion.studio.model.Tpls;
import com.chandanmotion.studio.model.Word;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2D Canvas Motion Graphics Renderer for both live preview and offline MP4 export.
 */
public class FilmRenderer {
    private final Context ctx;
    private final Project p;
    private Bitmap logoBmp;
    private final Map<String, Bitmap> bmpCache = new HashMap<>();

    public String selectedElementId = "";
    public boolean showSafeZone = false;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private PyCartoonEngine pyEngine;
    private PyCartoonEngine.PyProgram pyProg;

    public FilmRenderer(Context ctx, Project p) {
        this.ctx = ctx;
        this.p = p;
        refreshPythonProgram();
    }

    public void refreshPythonProgram() {
        if (p != null && p.pythonCode != null && !p.pythonCode.trim().isEmpty()) {
            if (pyEngine == null) pyEngine = new PyCartoonEngine(ctx);
            pyProg = PyCartoonEngine.parse(p.pythonCode);
        } else {
            pyProg = null;
        }
    }

    public void setLogo(Bitmap b) {
        this.logoBmp = b;
    }

    public void clearCache() {
        for (Bitmap b : bmpCache.values()) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        bmpCache.clear();
    }

    private Bitmap getBitmap(String idOrPath) {
        if (idOrPath == null || idOrPath.trim().isEmpty()) return null;
        String path = p.findMediaPath(idOrPath);
        if (path.isEmpty()) return null;
        Bitmap cached = bmpCache.get(path);
        if (cached != null && !cached.isRecycled()) return cached;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int maxDim = Math.max(opts.outWidth, opts.outHeight);
            int sample = 1;
            while (maxDim / sample > 1280) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeFile(path, o2);
            if (b != null) bmpCache.put(path, b);
            return b;
        } catch (Throwable e) {
            return null;
        }
    }

    public Cue cueAt(long tMs) {
        if (p.cues.isEmpty()) return null;
        for (Cue c : p.cues) {
            if (tMs >= c.start && tMs <= c.end) return c;
        }
        return tMs < p.cues.get(0).start ? p.cues.get(0) : p.cues.get(p.cues.size() - 1);
    }

    public void draw(Canvas canvas, long tMs) {
        int w = canvas.getWidth();
        int h = canvas.getHeight();
        Tpl tpl = Tpls.byId(p.templateId);

        // If Python 2D Cartoon Frame-by-Frame Script is active, render it directly!
        if (pyProg != null && pyEngine != null) {
            pyEngine.render(canvas, pyProg, tMs);
            CartoonEngine.drawOverlay(canvas, w, h, p.fxOverlay, tMs);
            Cue cue = cueAt(tMs);
            if (cue != null && p.showSubtitle) {
                drawSubtitle(canvas, w, h, tpl, cue, tMs);
            }
            drawBranding(canvas, w, h, tpl);
            return;
        }

        // 1. Background gradient
        int bgTop = tpl.bgTop;
        int bgBot = tpl.bgBot;
        paint.setShader(new LinearGradient(0, 0, w * 0.4f, h, bgTop, bgBot, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Subtle radial glow
        paint.setShader(new RadialGradient(w * 0.5f, h * 0.35f, Math.max(w, h) * 0.65f,
                (tpl.accent & 0x00FFFFFF) | 0x26000000, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Subtle animated coder/studio grid
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(1.2f);
        strokePaint.setColor(0x12FFFFFF);
        float step = Math.min(w, h) / 10f;
        float drift = (tMs * 0.015f) % step;
        for (float gx = -step + drift; gx < w; gx += step) canvas.drawLine(gx, 0, gx, h, strokePaint);
        for (float gy = -step + drift; gy < h; gy += step) canvas.drawLine(0, gy, w, gy, strokePaint);

        // Floating ambient particles
        if (p.particles) {
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 18; i++) {
                float px = ((i * 197 + tMs * (0.012f + (i % 3) * 0.005f)) % (w + 40)) - 20;
                float py = ((i * 313 + (float) Math.sin(tMs * 0.001 + i) * 35f + h) % h);
                float r = 2f + (i % 4) * 1.4f;
                paint.setColor((i % 2 == 0 ? tpl.accent : 0xFFFFFFFF) & 0x33FFFFFF);
                canvas.drawCircle(px, py, r, paint);
            }
        }

        Cue cue = cueAt(tMs);
        if (cue != null) {
            float sceneT = Math.max(0f, (tMs - cue.start) / 1000f);
            float sceneDur = Math.max(0.4f, cue.durMs() / 1000f);
            float prog = Math.min(1f, sceneT / sceneDur);

            canvas.save();
            // Scene enter transition & camera zoom
            applySceneCameraAndEnter(canvas, w, h, cue, sceneT, prog);

            if (!cue.elements.isEmpty()) {
                for (Element el : cue.elements) {
                    if (!el.visible) continue;
                    drawElement(canvas, w, h, tpl, el, sceneT);
                }
            } else {
                drawClassicCue(canvas, w, h, tpl, cue, tMs, sceneT);
            }
            canvas.restore();

            // Subtitles (Word-box / Karaoke / Pop-word etc.)
            if (p.showSubtitle) {
                drawSubtitle(canvas, w, h, tpl, cue, tMs);
            }
        }

        // FX Overlays + Logo & Watermark
        CartoonEngine.drawOverlay(canvas, w, h, p.fxOverlay, tMs);
        drawBranding(canvas, w, h, tpl);

        // Safe zone overlay (for editor only)
        if (showSafeZone) {
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(2f);
            strokePaint.setPathEffect(new DashPathEffect(new float[]{12f, 8f}, 0));
            strokePaint.setColor(0x8822D3EE);
            canvas.drawRect(w * 0.08f, h * 0.10f, w * 0.92f, h * 0.84f, strokePaint);
            strokePaint.setPathEffect(null);
        }
    }

    private void applySceneCameraAndEnter(Canvas canvas, int w, int h, Cue cue, float sceneT, float prog) {
        if (!p.motion) return;
        float camScale = 1f + (cue.camZoom - 1f) * prog;
        float enterAlpha = 1f;
        float tx = 0, ty = 0;

        String tr = cue.transition == null ? "zoom" : cue.transition.toLowerCase();
        if (sceneT < 0.35f) {
            float u = sceneT / 0.35f;
            float e = 1f - (float) Math.pow(1f - u, 3);
            if ("zoom".equals(tr) || "punch".equals(tr)) {
                camScale *= (0.90f + 0.10f * e);
            } else if ("slide".equals(tr)) {
                ty = (1f - e) * h * 0.08f;
            } else if ("shake".equals(tr)) {
                tx = (float) Math.sin(sceneT * 48f) * (1f - u) * 14f;
            } else if ("rotate".equals(tr)) {
                canvas.rotate((1f - e) * -4f, w * 0.5f, h * 0.5f);
            } else if ("iris".equals(tr)) {
                Path clip = new Path();
                float maxR = (float) Math.hypot(w, h) * 0.6f;
                clip.addCircle(w * 0.5f, h * 0.5f, Math.max(20f, maxR * e), Path.Direction.CW);
                canvas.clipPath(clip);
            }
        }
        canvas.translate(tx, ty);
        canvas.scale(camScale, camScale, w * cue.camX, h * cue.camY);
    }

    // ------------------------------------------------------------- Element Keyframes

    private static class EvalState {
        float x, y, w, h, scale, alpha, rot, panX, panY;
    }

    private EvalState evalElement(Element el, float t) {
        EvalState s = new EvalState();
        s.x = el.x;
        s.y = el.y;
        s.w = el.w;
        s.h = el.h;
        s.scale = el.scale;
        s.alpha = el.alpha;
        s.rot = el.rot;
        s.panX = el.panX;
        s.panY = el.panY;

        if (!p.motion || el.keys.isEmpty()) return s;

        s.x = evalProp(el.keys, t, el.x, 0);
        s.y = evalProp(el.keys, t, el.y, 1);
        s.scale = evalProp(el.keys, t, el.scale, 2);
        s.alpha = evalProp(el.keys, t, el.alpha, 3);
        s.rot = evalProp(el.keys, t, el.rot, 4);
        s.w = evalProp(el.keys, t, el.w, 5);
        s.h = evalProp(el.keys, t, el.h, 6);
        s.panX = evalProp(el.keys, t, el.panX, 7);
        s.panY = evalProp(el.keys, t, el.panY, 8);
        return s;
    }

    private float getKeyVal(Keyframe k, int prop) {
        switch (prop) {
            case 0: return k.x;
            case 1: return k.y;
            case 2: return k.scale;
            case 3: return k.alpha;
            case 4: return k.rot;
            case 5: return k.w;
            case 6: return k.h;
            case 7: return k.panX;
            default: return k.panY;
        }
    }

    private float evalProp(List<Keyframe> keys, float t, float base, int prop) {
        Keyframe prev = null, next = null;
        for (Keyframe k : keys) {
            float v = getKeyVal(k, prop);
            if (Float.isNaN(v)) continue;
            if (k.t <= t) prev = k;
            else { next = k; break; }
        }
        if (prev == null && next == null) return base;
        if (prev == null) return getKeyVal(next, prop);
        if (next == null) return getKeyVal(prev, prop);
        float span = Math.max(0.001f, next.t - prev.t);
        float u = Math.max(0f, Math.min(1f, (t - prev.t) / span));
        float e = ease(u, next.ease);
        float v0 = getKeyVal(prev, prop);
        float v1 = getKeyVal(next, prop);
        return v0 + (v1 - v0) * e;
    }

    private float ease(float u, String mode) {
        if ("linear".equals(mode)) return u;
        if ("in".equals(mode)) return u * u * u;
        if ("inout".equals(mode)) return u < 0.5f ? 4 * u * u * u : 1 - (float) Math.pow(-2 * u + 2, 3) / 2f;
        if ("bounce".equals(mode)) {
            float c1 = 1.70158f, c3 = c1 + 1f;
            return 1 + c3 * (float) Math.pow(u - 1, 3) + c1 * (float) Math.pow(u - 1, 2);
        }
        return 1f - (float) Math.pow(1f - u, 3); // ease out
    }

    private void drawElement(Canvas canvas, int cw, int ch, Tpl tpl, Element el, float t) {
        EvalState s = evalElement(el, t);
        if (s.alpha <= 0.01f) return;

        float cx = s.x * cw;
        float cy = s.y * ch;
        float ew = s.w * cw;
        float eh = s.h * ch;
        int a = Math.max(0, Math.min(255, Math.round(s.alpha * 255)));

        canvas.save();
        canvas.translate(cx, cy);
        if (s.rot != 0) canvas.rotate(s.rot);
        if (s.scale != 1f) canvas.scale(s.scale, s.scale);

        String tp = el.type == null ? "text" : el.type.toLowerCase();
        switch (tp) {
            case "mockup":
            case "photoframe":
                drawMockup(canvas, ew, eh, el, s.panX, s.panY, a, tpl);
                break;
            case "image":
                drawImageEl(canvas, ew, eh, el, s.panX, s.panY, a);
                break;
            case "pillgrow":
            case "badge":
                drawPill(canvas, cw, ch, el, a, tpl);
                break;
            case "circle":
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(applyAlpha(el.color != 0 ? el.color : tpl.accent, a));
                canvas.drawCircle(0, 0, Math.min(ew, eh) * 0.5f, paint);
                break;
            case "rect":
            case "box":
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(applyAlpha(el.bgColor != 0 ? el.bgColor : (el.color != 0 ? el.color : 0x33FFFFFF), a));
                float r = Math.min(ew, eh) * 0.08f;
                canvas.drawRoundRect(-ew * 0.5f, -eh * 0.5f, ew * 0.5f, eh * 0.5f, r, r, paint);
                break;
            case "line":
                strokePaint.setStyle(Paint.Style.STROKE);
                strokePaint.setStrokeWidth(Math.max(3f, ch * 0.004f));
                strokePaint.setColor(applyAlpha(el.color != 0 ? el.color : tpl.accent, a));
                canvas.drawLine(-ew * 0.5f, 0, ew * 0.5f, 0, strokePaint);
                break;
            case "mosque":
                drawMosque(canvas, ew, eh, applyAlpha(el.color != 0 ? el.color : tpl.accent, a));
                break;
            case "crescent":
                drawCrescent(canvas, Math.min(ew, eh) * 0.45f, applyAlpha(el.color != 0 ? el.color : tpl.accent, a));
                break;
            case "star":
                drawStar(canvas, Math.min(ew, eh) * 0.45f, applyAlpha(el.color != 0 ? el.color : tpl.accent, a));
                break;
            case "cursor":
                drawCursor(canvas, Math.min(cw, ch) * 0.045f, applyAlpha(el.color != 0 ? el.color : 0xFFFFFFFF, a));
                break;
            case "codeblock":
                drawCodeBlock(canvas, cw, ch, ew, eh, el, a, tpl);
                break;
            default:
                if (CartoonEngine.isCartoonOrSticker(tp)) {
                    CartoonEngine.draw(canvas, tp, ew, eh, t, tpl.accent, a);
                } else {
                    drawTextEl(canvas, cw, ch, el, a, tpl);
                }
                break;
        }

        // Edit mode selection highlight
        if (el.id != null && !el.id.isEmpty() && el.id.equals(selectedElementId)) {
            float bw = Math.max(ew, cw * 0.25f);
            float bh = Math.max(eh, ch * 0.09f);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(3f);
            strokePaint.setPathEffect(new DashPathEffect(new float[]{10f, 6f}, 0));
            strokePaint.setColor(0xFFF5B731);
            canvas.drawRect(-bw * 0.52f, -bh * 0.52f, bw * 0.52f, bh * 0.52f, strokePaint);
            strokePaint.setPathEffect(null);
        }

        canvas.restore();
    }

    private void drawMockup(Canvas canvas, float ew, float eh, Element el, float panX, float panY, int a, Tpl tpl) {
        float radius = Math.min(ew, eh) * 0.10f;
        // Drop shadow
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(applyAlpha(0x88000000, a));
        canvas.drawRoundRect(-ew * 0.48f, -eh * 0.47f + 10, ew * 0.52f, eh * 0.53f + 10, radius, radius, paint);

        // Phone outer body
        paint.setColor(applyAlpha(0xFF1A2233, a));
        canvas.drawRoundRect(-ew * 0.5f, -eh * 0.5f, ew * 0.5f, eh * 0.5f, radius, radius, paint);

        // Inner screen
        float pad = Math.min(ew, eh) * 0.035f;
        RectF screen = new RectF(-ew * 0.5f + pad, -eh * 0.5f + pad, ew * 0.5f - pad, eh * 0.5f - pad);
        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(screen, radius * 0.8f, radius * 0.8f, Path.Direction.CW);
        canvas.clipPath(clip);

        Bitmap bmp = getBitmap(el.src);
        if (bmp != null) {
            drawBitmapCover(canvas, bmp, screen, panX, panY, a);
        } else {
            paint.setColor(applyAlpha(0xFF0E1422, a));
            canvas.drawRect(screen, paint);
        }
        canvas.restore();

        // Phone bezel stroke + pill notch
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(2.5f);
        strokePaint.setColor(applyAlpha(tpl.accent, Math.min(a, 140)));
        canvas.drawRoundRect(-ew * 0.5f, -eh * 0.5f, ew * 0.5f, eh * 0.5f, radius, radius, strokePaint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(applyAlpha(0xFF0B0F18, a));
        float nw = ew * 0.22f, nh = Math.max(6f, eh * 0.022f);
        canvas.drawRoundRect(-nw * 0.5f, -eh * 0.5f + pad * 1.4f, nw * 0.5f, -eh * 0.5f + pad * 1.4f + nh, nh, nh, paint);
    }

    private void drawImageEl(Canvas canvas, float ew, float eh, Element el, float panX, float panY, int a) {
        Bitmap bmp = getBitmap(el.src);
        if (bmp == null) return;
        RectF dst = new RectF(-ew * 0.5f, -eh * 0.5f, ew * 0.5f, eh * 0.5f);
        float r = Math.min(ew, eh) * 0.06f;
        canvas.save();
        Path clip = new Path();
        clip.addRoundRect(dst, r, r, Path.Direction.CW);
        canvas.clipPath(clip);
        drawBitmapCover(canvas, bmp, dst, panX, panY, a);
        canvas.restore();
    }

    private void drawBitmapCover(Canvas canvas, Bitmap bmp, RectF dst, float panX, float panY, int a) {
        float bw = bmp.getWidth(), bh = bmp.getHeight();
        float dw = dst.width(), dh = dst.height();
        float scale = Math.max(dw / bw, dh / bh);
        float sw = dw / scale;
        float sh = dh / scale;
        float left = Math.max(0, Math.min(bw - sw, (bw - sw) * panX));
        float top = Math.max(0, Math.min(bh - sh, (bh - sh) * panY));
        Rect src = new Rect(Math.round(left), Math.round(top), Math.round(left + sw), Math.round(top + sh));
        paint.setAlpha(a);
        canvas.drawBitmap(bmp, src, dst, paint);
        paint.setAlpha(255);
    }

    private void drawTextEl(Canvas canvas, int cw, int ch, Element el, int a, Tpl tpl) {
        String txt = el.text == null ? "" : el.text;
        if (txt.isEmpty()) return;
        Typeface tf = FontManager.get(ctx, el.font.isEmpty() ? p.fontName : el.font);
        textPaint.setTypeface(tf);
        textPaint.setTextSize(Math.max(18f, el.size * ch * p.fontScale));
        textPaint.setColor(applyAlpha(el.color != 0 ? el.color : tpl.text, a));
        textPaint.setShadowLayer(8f, 0f, 4f, applyAlpha(0xAA000000, a));

        int maxW = Math.round(cw * 0.86f);
        StaticLayout sl = StaticLayout.Builder.obtain(txt, 0, txt.length(), textPaint, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(4f, 1.08f)
                .build();
        canvas.save();
        canvas.translate(-maxW * 0.5f, -sl.getHeight() * 0.5f);
        sl.draw(canvas);
        canvas.restore();
        textPaint.clearShadowLayer();
    }

    private void drawPill(Canvas canvas, int cw, int ch, Element el, int a, Tpl tpl) {
        String txt = el.text == null ? "" : el.text;
        Typeface tf = FontManager.get(ctx, p.fontName);
        textPaint.setTypeface(tf);
        textPaint.setTextSize(Math.max(16f, (el.size > 0 ? el.size : 0.032f) * ch * p.fontScale));
        float tw = textPaint.measureText(txt);
        float pw = Math.max(tw + cw * 0.09f, el.w * cw * 0.6f);
        float ph = textPaint.getTextSize() * 2.05f;

        int bg = el.bgColor != 0 ? el.bgColor : tpl.badgeBg;
        int fg = el.color != 0 ? el.color : tpl.badgeFg;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(applyAlpha(bg, a));
        canvas.drawRoundRect(-pw * 0.5f, -ph * 0.5f, pw * 0.5f, ph * 0.5f, ph * 0.5f, ph * 0.5f, paint);

        textPaint.setColor(applyAlpha(fg, a));
        textPaint.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float ty = -(fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(txt, 0, ty, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);
    }

    private void drawCodeBlock(Canvas canvas, int cw, int ch, float ew, float eh, Element el, int a, Tpl tpl) {
        float bw = Math.max(ew, cw * 0.72f);
        float bh = Math.max(eh, ch * 0.20f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(applyAlpha(0xEE0D1117, a));
        canvas.drawRoundRect(-bw * 0.5f, -bh * 0.5f, bw * 0.5f, bh * 0.5f, 18f, 18f, paint);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(2f);
        strokePaint.setColor(applyAlpha(tpl.accent, Math.min(a, 160)));
        canvas.drawRoundRect(-bw * 0.5f, -bh * 0.5f, bw * 0.5f, bh * 0.5f, 18f, 18f, strokePaint);

        textPaint.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
        textPaint.setTextSize(Math.max(14f, ch * 0.022f));
        textPaint.setColor(applyAlpha(0xFF22D3EE, a));
        String txt = el.text == null || el.text.isEmpty() ? "{ \"motion\": true }" : el.text;
        StaticLayout sl = StaticLayout.Builder.obtain(txt, 0, txt.length(), textPaint, Math.round(bw * 0.88f))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build();
        canvas.save();
        canvas.translate(-bw * 0.44f, -sl.getHeight() * 0.5f);
        sl.draw(canvas);
        canvas.restore();
    }

    private void drawMosque(Canvas canvas, float w, float h, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        Path p = new Path();
        // Simple stylized mosque silhouette
        p.moveTo(-w * 0.45f, h * 0.35f);
        p.lineTo(-w * 0.45f, 0);
        p.lineTo(-w * 0.35f, -h * 0.25f);
        p.lineTo(-w * 0.25f, 0);
        p.lineTo(-w * 0.20f, 0);
        p.quadTo(0, -h * 0.45f, w * 0.20f, 0);
        p.lineTo(w * 0.25f, 0);
        p.lineTo(w * 0.35f, -h * 0.25f);
        p.lineTo(w * 0.45f, 0);
        p.lineTo(w * 0.45f, h * 0.35f);
        p.close();
        canvas.drawPath(p, paint);
    }

    private void drawCrescent(Canvas canvas, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        Path outer = new Path();
        outer.addCircle(0, 0, r, Path.Direction.CW);
        Path inner = new Path();
        inner.addCircle(r * 0.36f, -r * 0.14f, r * 0.85f, Path.Direction.CW);
        outer.op(inner, Path.Op.DIFFERENCE);
        canvas.drawPath(outer, paint);
    }

    private void drawStar(Canvas canvas, float r, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        Path path = new Path();
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4.0;
            float rad = (i % 2 == 0) ? r : r * 0.35f;
            float x = (float) Math.cos(ang) * rad;
            float y = (float) Math.sin(ang) * rad;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawCursor(Canvas canvas, float size, int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        Path p = new Path();
        p.moveTo(0, 0);
        p.lineTo(0, size * 1.3f);
        p.lineTo(size * 0.38f, size * 0.98f);
        p.lineTo(size * 0.68f, size * 1.45f);
        p.lineTo(size * 0.88f, size * 1.35f);
        p.lineTo(size * 0.58f, size * 0.88f);
        p.lineTo(size * 1.05f, size * 0.84f);
        p.close();
        canvas.drawPath(p, paint);
    }

    // ------------------------------------------------------------- Classic Cue Fallback

    private void drawClassicCue(Canvas canvas, int cw, int ch, Tpl tpl, Cue cue, long tMs, float sceneT) {
        if (cue.imagePath != null && !cue.imagePath.isEmpty()) {
            Bitmap b = getBitmap(cue.imagePath);
            if (b != null) {
                RectF dst = new RectF(cw * 0.12f, ch * 0.16f, cw * 0.88f, ch * 0.62f);
                drawBitmapCover(canvas, b, dst, 0.5f, 0.5f, 235);
            }
        } else {
            // Auto-render rich 2D Cartoon & Kinetic Motion visual so simple JSON never looks like plain subtitles!
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((tpl.accent & 0x00FFFFFF) | 0x26000000);
            canvas.drawCircle(cw * 0.5f, ch * 0.48f, Math.min(cw, ch) * 0.28f, paint);

            String[] chars = {"cartoon_host", "cartoon_coder", "cartoon_teacher", "cartoon_islamic"};
            int idx = Math.max(0, p.cues.indexOf(cue)) % chars.length;
            float sz = Math.min(cw, ch) * 0.42f;
            canvas.save();
            canvas.translate(cw * 0.5f, ch * 0.52f);
            CartoonEngine.draw(canvas, chars[idx], sz, sz, sceneT, tpl.accent, 255);
            canvas.restore();

            String headline = (cue.text != null && !cue.text.isEmpty()) ? cue.text : cue.voiceText;
            if (headline != null && !headline.trim().isEmpty()) {
                Element e = new Element("auto_h", "text");
                e.text = headline;
                e.size = 0.048f;
                e.color = tpl.text;
                canvas.save();
                canvas.translate(cw * 0.5f, ch * 0.22f);
                drawTextEl(canvas, cw, ch, e, 255, tpl);
                canvas.restore();
            }
        }
        if (p.emojis && cue.emoji != null && !cue.emoji.isEmpty()) {
            textPaint.setTextSize(ch * 0.085f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            float pop = sceneT < 0.25f ? (0.6f + 0.4f * (sceneT / 0.25f)) : 1f;
            canvas.save();
            canvas.scale(pop, pop, cw * 0.5f, ch * 0.34f);
            canvas.drawText(cue.emoji, cw * 0.5f, ch * 0.34f, textPaint);
            canvas.restore();
            textPaint.setTextAlign(Paint.Align.LEFT);
        }
    }

    // ------------------------------------------------------------- 11 Subtitle Styles

    private void drawSubtitle(Canvas canvas, int cw, int ch, Tpl tpl, Cue cue, long tMs) {
        if (cue.words.isEmpty() && (cue.text == null || cue.text.trim().isEmpty())) return;
        Typeface tf = FontManager.get(ctx, p.fontName);
        textPaint.setTypeface(tf);
        float fSize = Math.max(20f, Math.min(cw, ch) * 0.052f * p.fontScale);
        textPaint.setTextSize(fSize);

        float baseY = "upper".equals(p.subPos) ? ch * 0.68f
                : ("center".equals(p.subPos) ? ch * 0.50f : ch * 0.82f);

        String style = p.subStyle == null ? "wordbox" : p.subStyle.toLowerCase();
        int alphaBg = Math.round(p.subOpacity * 230);

        // Find active word
        int activeIdx = -1;
        for (int i = 0; i < cue.words.size(); i++) {
            Word wd = cue.words.get(i);
            if (tMs >= wd.s && tMs <= wd.e) { activeIdx = i; break; }
            if (tMs > wd.e) activeIdx = i;
        }

        String line = cue.text == null || cue.text.isEmpty() ? cue.voiceText : cue.text;
        if (line == null || line.trim().isEmpty()) return;

        // Show sliding window of up to 4 words centered on active word for punchy mobile readability
        if (!cue.words.isEmpty()) {
            int win = 4;
            int startW = Math.max(0, activeIdx < 0 ? 0 : (activeIdx / win) * win);
            int endW = Math.min(cue.words.size(), startW + win);

            float spaceW = textPaint.measureText(" ");
            float totalW = 0;
            for (int i = startW; i < endW; i++) {
                totalW += textPaint.measureText(cue.words.get(i).t);
                if (i < endW - 1) totalW += spaceW;
            }
            float curX = (cw - totalW) * 0.5f;

            if ("blackbox".equals(style) || "yellowbar".equals(style) || "bubble".equals(style)) {
                int bg = "yellowbar".equals(style) ? 0xFFFACC15 : ("bubble".equals(style) ? tpl.accent : 0xFF000000);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(applyAlpha(bg, alphaBg));
                float padX = cw * 0.04f, padY = fSize * 0.45f;
                canvas.drawRoundRect(curX - padX, baseY - fSize - padY * 0.4f,
                        curX + totalW + padX, baseY + padY, 18f, 18f, paint);
            }

            for (int i = startW; i < endW; i++) {
                Word wd = cue.words.get(i);
                boolean isAct = (i == activeIdx);
                boolean isPast = (i < activeIdx);
                float ww = textPaint.measureText(wd.t);

                if (isAct && ("wordbox".equals(style) || "glowkaraoke".equals(style))) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(applyAlpha(tpl.accent, alphaBg));
                    canvas.drawRoundRect(curX - 10f, baseY - fSize * 0.95f,
                            curX + ww + 10f, baseY + fSize * 0.30f, 14f, 14f, paint);
                }

                int col = 0xFFFFFFFF;
                if ("yellowbar".equals(style)) col = isAct ? 0xFF0B0E17 : 0xFF1E293B;
                else if ("wordbox".equals(style)) col = isAct ? tpl.badgeFg : 0xFFFFFFFF;
                else if ("karaoke".equals(style) || "glowkaraoke".equals(style)) col = (isAct || isPast) ? tpl.accent : 0xAAFFFFFF;
                else if ("neon".equals(style)) col = isAct ? 0xFF22D3EE : 0xFFFFFFFF;
                else if (isAct) col = tpl.accent;

                float sc = (isAct && ("popword".equals(style) || "boldviral".equals(style))) ? 1.14f : 1.0f;
                canvas.save();
                canvas.scale(sc, sc, curX + ww * 0.5f, baseY - fSize * 0.35f);
                textPaint.setColor(col);
                textPaint.setShadowLayer(6f, 0f, 3f, 0xCC000000);
                canvas.drawText(wd.t, curX, baseY, textPaint);
                textPaint.clearShadowLayer();
                canvas.restore();

                curX += ww + spaceW;
            }
        }
    }

    private void drawBranding(Canvas canvas, int cw, int ch, Tpl tpl) {
        if (p.showLogo && logoBmp != null && !logoBmp.isRecycled()) {
            float sz = Math.min(cw, ch) * 0.10f;
            RectF dst = new RectF(cw - sz - cw * 0.04f, ch * 0.04f, cw - cw * 0.04f, ch * 0.04f + sz);
            canvas.drawBitmap(logoBmp, null, dst, paint);
        }
        if (p.watermark != null && !p.watermark.trim().isEmpty()) {
            textPaint.setTypeface(FontManager.get(ctx, "JetBrainsMono-Regular.ttf"));
            textPaint.setTextSize(Math.max(12f, Math.min(cw, ch) * 0.020f));
            textPaint.setColor(0x55FFFFFF);
            canvas.drawText(p.watermark.trim(), cw * 0.04f, ch * 0.965f, textPaint);
        }
    }

    /** Returns the topmost element under normalized (nx, ny) at time tMs, or null. */
    public Element hitTest(float nx, float ny, long tMs) {
        Cue cue = cueAt(tMs);
        if (cue == null) return null;
        float sceneT = Math.max(0f, (tMs - cue.start) / 1000f);
        for (int i = cue.elements.size() - 1; i >= 0; i--) {
            Element el = cue.elements.get(i);
            if (!el.visible || el.locked) continue;
            EvalState s = evalElement(el, sceneT);
            float hw = Math.max(0.14f, s.w * 0.55f);
            float hh = Math.max(0.06f, s.h * 0.55f);
            if (Math.abs(nx - s.x) <= hw && Math.abs(ny - s.y) <= hh) {
                return el;
            }
        }
        return null;
    }

    private static int applyAlpha(int color, int a) {
        int origA = (color >>> 24) & 0xFF;
        int finalA = (origA * a) / 255;
        return (color & 0x00FFFFFF) | (finalA << 24);
    }
}
