package com.chandanmotion.studio.render;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Built-in Frame-by-Frame Python 2D Cartoon Script Interpreter & Canvas Renderer.
 * Executes Python-syntax scene_N(t, dur) / render_frame(t) scripts deterministically
 * at every frame timestamp t (both live preview and 30/60fps MP4 export).
 */
public class PyCartoonEngine {

    public static class PyScene {
        public String name = "Scene";
        public float startSec = 0f;
        public float durSec = 4.0f;
        public String voiceText = "";
        public final List<String> lines = new ArrayList<>();
    }

    public static class PyProgram {
        public String title = "2D Cartoon Python";
        public int w = 720;
        public int h = 1280;
        public int fps = 30;
        public int bgColor = 0xFF0B1020;
        public final List<PyScene> scenes = new ArrayList<>();
        public final List<String> globalLines = new ArrayList<>();

        public long totalMs() {
            float max = 0f;
            for (PyScene s : scenes) max = Math.max(max, s.startSec + s.durSec);
            return Math.max(3000L, Math.round(max * 1000f));
        }
    }

    public static final String SAMPLE_PYTHON_CARTOON = ""
            + "# ChandanMotion 2D Cartoon Frame-by-Frame Python Script\n"
            + "TITLE = \"গ্রাম থেকে স্বপ্নের শহর (2D Cartoon)\"\n"
            + "SIZE = (720, 1280)\n"
            + "FPS = 30\n"
            + "\n"
            + "# scene: সকালের গ্রাম | dur: 4.0 | voice: সুন্দর এক সকালে আমাদের গল্প শুরু হয়।\n"
            + "def scene_1(t, dur):\n"
            + "    draw_sky(\"#0EA5E9\", \"#BAE6FD\")\n"
            + "    draw_sun(0.80, 0.18 + 0.03*sin(t), 0.09)\n"
            + "    draw_clouds(t, 3)\n"
            + "    draw_hills(\"#15803D\")\n"
            + "    draw_ground(\"#16A34A\", 0.72)\n"
            + "    draw_tree(0.16, 0.68, 1.1)\n"
            + "    draw_house(0.76, 0.68, 1.0)\n"
            + "    draw_cartoon(\"cartoon_host\", 0.36, 0.68, 1.15)\n"
            + "    draw_speech_bubble(0.50, 0.36, \"শুভ সকাল! আজ আমরা দেখব\\n২ডি কার্টুন অ্যানিমেশন!\")\n"
            + "\n"
            + "# scene: রাস্তায় যাত্রা | dur: 4.0 | voice: গাড়ি চালিয়ে আমরা এগিয়ে চলি নতুন শহরের পথে।\n"
            + "def scene_2(t, dur):\n"
            + "    draw_sky(\"#1E1B4B\", \"#F97316\")\n"
            + "    draw_sun(0.22, 0.25, 0.08)\n"
            + "    draw_clouds(t, 2)\n"
            + "    draw_ground(\"#1E293B\", 0.68)\n"
            + "    draw_road(0.76)\n"
            + "    car_x = 0.15 + 0.72 * (t / dur)\n"
            + "    draw_car(car_x, 0.76, \"#F5B731\", t)\n"
            + "    draw_text(0.50, 0.20, \"অটো ফ্রেম-বাই-ফ্রেম গাড়ি মুভমেন্ট\", 0.050, \"#FFFFFF\")\n"
            + "    draw_pill(0.50, 0.30, \"Python Code -> 2D Video\", \"#22D3EE\", \"#080B12\")\n"
            + "\n"
            + "# scene: কোডিং ও সাফল্য | dur: 4.0 | voice: পাইথন কোড আর কার্টুন দিয়ে তৈরি হলো দারুণ ভিডিও!\n"
            + "def scene_3(t, dur):\n"
            + "    draw_sky(\"#080B12\", \"#1E1B4B\")\n"
            + "    draw_stars(t)\n"
            + "    draw_moon(0.82, 0.16, 0.07)\n"
            + "    draw_cartoon(\"cartoon_coder\", 0.44, 0.56, 1.2)\n"
            + "    draw_sticker(\"sticker_rocket\", 0.78, 0.42 - 0.05*sin(t*2), 1.1)\n"
            + "    draw_speech_bubble(0.50, 0.24, \"ChandanMotion Studio-তে\\n১০০% অফলাইনে MP4 রেডি!\")\n"
            + "    draw_pill(0.50, 0.80, \"Developed by Chandan Das\", \"#F5B731\", \"#080B12\")\n";

    // ------------------------------------------------------------- Parser

    public static PyProgram parse(String code) {
        PyProgram prog = new PyProgram();
        if (code == null || code.trim().isEmpty()) code = SAMPLE_PYTHON_CARTOON;

        String[] rawLines = code.replace("\r\n", "\n").split("\n");
        PyScene current = null;
        String pendingName = "";
        float pendingDur = 4.0f;
        String pendingVoice = "";
        float cursorSec = 0f;

        Pattern sceneMeta = Pattern.compile("#\\s*scene:\\s*([^|\\n]+)(?:\\|\\s*dur:\\s*([0-9.]+))?(?:\\|\\s*voice:\\s*(.+))?", Pattern.CASE_INSENSITIVE);
        Pattern defPat = Pattern.compile("^def\\s+([A-Za-z0-9_]+)\\s*\\(");

        for (String raw : rawLines) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) continue;

            if (trimmed.startsWith("#")) {
                Matcher mm = sceneMeta.matcher(trimmed);
                if (mm.find()) {
                    pendingName = mm.group(1).trim();
                    if (mm.group(2) != null) {
                        try { pendingDur = Math.max(1.0f, Float.parseFloat(mm.group(2).trim())); } catch (Exception ignored) {}
                    }
                    pendingVoice = mm.group(3) != null ? mm.group(3).trim() : "";
                }
                continue;
            }

            if (trimmed.startsWith("TITLE")) {
                String val = afterEq(trimmed);
                prog.title = stripQuotes(val);
                continue;
            }
            if (trimmed.startsWith("FPS")) {
                try { prog.fps = Math.max(24, Math.min(60, Integer.parseInt(afterEq(trimmed)))); } catch (Exception ignored) {}
                continue;
            }
            if (trimmed.startsWith("SIZE")) {
                String v = afterEq(trimmed).replace("(", "").replace(")", "");
                String[] parts = v.split(",");
                if (parts.length >= 2) {
                    try {
                        prog.w = Integer.parseInt(parts[0].trim());
                        prog.h = Integer.parseInt(parts[1].trim());
                    } catch (Exception ignored) {}
                }
                continue;
            }

            Matcher dm = defPat.matcher(trimmed);
            if (dm.find()) {
                current = new PyScene();
                String fn = dm.group(1);
                current.name = pendingName.isEmpty() ? fn : pendingName;
                current.durSec = pendingDur;
                current.startSec = cursorSec;
                current.voiceText = pendingVoice;
                cursorSec += current.durSec;
                prog.scenes.add(current);
                pendingName = "";
                pendingDur = 4.0f;
                pendingVoice = "";
                continue;
            }

            if (current != null && (raw.startsWith(" ") || raw.startsWith("\t"))) {
                current.lines.add(trimmed);
            } else {
                current = null;
                prog.globalLines.add(trimmed);
            }
        }

        if (prog.scenes.isEmpty() && !prog.globalLines.isEmpty()) {
            PyScene s = new PyScene();
            s.name = "Main";
            s.startSec = 0f;
            s.durSec = 6.0f;
            s.lines.addAll(prog.globalLines);
            prog.scenes.add(s);
        }
        return prog;
    }

    private static String afterEq(String line) {
        int eq = line.indexOf('=');
        return eq >= 0 ? line.substring(eq + 1).trim() : "";
    }

    private static String stripQuotes(String s) {
        s = s.trim();
        if ((s.startsWith("\"") && s.endsWith("\"")) || (s.startsWith("'") && s.endsWith("'"))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    // ------------------------------------------------------------- Frame Renderer

    private final Context ctx;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textP = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    public PyCartoonEngine(Context ctx) {
        this.ctx = ctx;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
    }

    public void render(Canvas canvas, PyProgram prog, long tMs) {
        int w = canvas.getWidth(), h = canvas.getHeight();
        if (w <= 0 || h <= 0 || prog == null) return;

        float tGlobal = tMs / 1000f;
        PyScene sc = null;
        for (PyScene s : prog.scenes) {
            if (tGlobal >= s.startSec && tGlobal <= s.startSec + s.durSec) { sc = s; break; }
        }
        if (sc == null && !prog.scenes.isEmpty()) sc = prog.scenes.get(prog.scenes.size() - 1);

        fill.setStyle(Paint.Style.FILL);
        fill.setColor(prog.bgColor);
        canvas.drawRect(0, 0, w, h, fill);

        if (sc == null) return;
        float tLocal = Math.max(0f, tGlobal - sc.startSec);

        Map<String, Double> vars = new HashMap<>();
        vars.put("t", (double) tLocal);
        vars.put("T", (double) tGlobal);
        vars.put("dur", (double) sc.durSec);
        vars.put("u", (double) Math.min(1f, tLocal / Math.max(0.1f, sc.durSec)));
        vars.put("w", (double) w);
        vars.put("h", (double) h);
        vars.put("W", (double) w);
        vars.put("H", (double) h);
        vars.put("pi", Math.PI);

        boolean skipBlock = false;
        for (String line : sc.lines) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("if ") && line.endsWith(":")) {
                String cond = line.substring(3, line.length() - 1).trim();
                skipBlock = !evalCond(cond, vars);
                continue;
            }
            if (line.equals("else:")) {
                skipBlock = !skipBlock;
                continue;
            }
            if (skipBlock) continue;

            // Assignment: var = expr
            if (!line.contains("(") || (line.indexOf('=') > 0 && line.indexOf('=') < line.indexOf('('))) {
                int eq = line.indexOf('=');
                if (eq > 0) {
                    String var = line.substring(0, eq).trim();
                    String expr = line.substring(eq + 1).trim();
                    vars.put(var, evalNum(expr, vars));
                    continue;
                }
            }

            // Function call: fname(arg1, arg2, ...)
            int pOpen = line.indexOf('(');
            int pClose = line.lastIndexOf(')');
            if (pOpen > 0 && pClose > pOpen) {
                String fn = line.substring(0, pOpen).trim();
                String argStr = line.substring(pOpen + 1, pClose);
                List<String> args = splitArgs(argStr);
                execCall(canvas, w, h, fn, args, vars, tLocal);
            }
        }
    }

    private void execCall(Canvas c, int w, int h, String fn, List<String> args, Map<String, Double> vars, float t) {
        String f = fn.toLowerCase();
        try {
            if ("draw_sky".equals(f) || "draw_bg".equals(f)) {
                int c1 = argColor(args, 0, 0xFF0EA5E9);
                int c2 = argColor(args, 1, c1);
                fill.setShader(new LinearGradient(0, 0, 0, h, c1, c2, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, fill);
                fill.setShader(null);
            } else if ("draw_sun".equals(f)) {
                float cx = argF(args, 0, vars, 0.8f) * w;
                float cy = argF(args, 1, vars, 0.2f) * h;
                float r = argF(args, 2, vars, 0.08f) * Math.min(w, h);
                fill.setColor(0x44FACC15);
                c.drawCircle(cx, cy, r * 1.45f, fill);
                fill.setColor(0xFFFDE047);
                c.drawCircle(cx, cy, r, fill);
            } else if ("draw_moon".equals(f)) {
                float cx = argF(args, 0, vars, 0.8f) * w;
                float cy = argF(args, 1, vars, 0.18f) * h;
                float r = argF(args, 2, vars, 0.07f) * Math.min(w, h);
                c.save(); c.translate(cx, cy);
                fill.setColor(0xFFFEF08A);
                Path outer = new Path(); outer.addCircle(0, 0, r, Path.Direction.CW);
                Path inner = new Path(); inner.addCircle(r * 0.35f, -r * 0.15f, r * 0.85f, Path.Direction.CW);
                outer.op(inner, Path.Op.DIFFERENCE);
                c.drawPath(outer, fill);
                c.restore();
            } else if ("draw_stars".equals(f)) {
                fill.setColor(0xCCFFFFFF);
                for (int i = 0; i < 24; i++) {
                    float sx = ((i * 197) % 100) / 100f * w;
                    float sy = ((i * 83) % 55) / 100f * h;
                    float sr = 2f + 2f * (float) Math.abs(Math.sin(t * 3f + i));
                    c.drawCircle(sx, sy, sr, fill);
                }
            } else if ("draw_clouds".equals(f)) {
                int count = Math.min(6, Math.max(1, (int) argF(args, 1, vars, 3)));
                fill.setColor(0xDDFFFFFF);
                for (int i = 0; i < count; i++) {
                    float cx = ((i * 0.38f + t * 0.04f) % 1.3f - 0.15f) * w;
                    float cy = (0.14f + (i % 2) * 0.08f) * h;
                    float cr = w * 0.07f;
                    c.drawCircle(cx, cy, cr, fill);
                    c.drawCircle(cx - cr * 0.7f, cy + cr * 0.15f, cr * 0.72f, fill);
                    c.drawCircle(cx + cr * 0.7f, cy + cr * 0.15f, cr * 0.72f, fill);
                }
            } else if ("draw_hills".equals(f)) {
                int col = argColor(args, 0, 0xFF15803D);
                fill.setColor(col);
                Path p = new Path();
                p.moveTo(0, h * 0.75f);
                p.quadTo(w * 0.25f, h * 0.56f, w * 0.55f, h * 0.72f);
                p.quadTo(w * 0.80f, h * 0.54f, w, h * 0.74f);
                p.lineTo(w, h); p.lineTo(0, h); p.close();
                c.drawPath(p, fill);
            } else if ("draw_ground".equals(f)) {
                int col = argColor(args, 0, 0xFF16A34A);
                float gy = argF(args, 1, vars, 0.72f) * h;
                fill.setColor(col);
                c.drawRect(0, gy, w, h, fill);
            } else if ("draw_road".equals(f)) {
                float ry = argF(args, 0, vars, 0.76f) * h;
                float rh = h * 0.14f;
                fill.setColor(0xFF334155);
                c.drawRect(0, ry - rh * 0.5f, w, ry + rh * 0.5f, fill);
                fill.setColor(0xFFFACC15);
                for (int i = 0; i < 8; i++) {
                    float dx = ((i * w * 0.18f) - (t * w * 0.2f)) % (w * 1.2f);
                    if (dx < -60) dx += w * 1.2f;
                    c.drawRect(dx, ry - 4, dx + w * 0.08f, ry + 4, fill);
                }
            } else if ("draw_tree".equals(f)) {
                float tx = argF(args, 0, vars, 0.2f) * w;
                float ty = argF(args, 1, vars, 0.68f) * h;
                float sc = argF(args, 2, vars, 1.0f);
                float u = Math.min(w, h) * 0.08f * sc;
                fill.setColor(0xFF78350F);
                c.drawRect(tx - u * 0.2f, ty - u * 0.4f, tx + u * 0.2f, ty + u * 0.9f, fill);
                fill.setColor(0xFF166534);
                c.drawCircle(tx, ty - u * 0.9f, u * 0.95f, fill);
                fill.setColor(0xFF22C55E);
                c.drawCircle(tx - u * 0.45f, ty - u * 0.55f, u * 0.65f, fill);
                c.drawCircle(tx + u * 0.45f, ty - u * 0.55f, u * 0.65f, fill);
            } else if ("draw_house".equals(f)) {
                float hx = argF(args, 0, vars, 0.75f) * w;
                float hy = argF(args, 1, vars, 0.68f) * h;
                float sc = argF(args, 2, vars, 1.0f);
                float u = Math.min(w, h) * 0.11f * sc;
                fill.setColor(0xFFFEF3C7);
                c.drawRect(hx - u, hy - u * 0.6f, hx + u, hy + u * 0.8f, fill);
                fill.setColor(0xFFDC2626);
                Path roof = new Path();
                roof.moveTo(hx - u * 1.2f, hy - u * 0.55f);
                roof.lineTo(hx, hy - u * 1.55f);
                roof.lineTo(hx + u * 1.2f, hy - u * 0.55f);
                roof.close();
                c.drawPath(roof, fill);
                fill.setColor(0xFF78350F);
                c.drawRect(hx - u * 0.25f, hy + u * 0.1f, hx + u * 0.25f, hy + u * 0.8f, fill);
            } else if ("draw_car".equals(f)) {
                float cx = argF(args, 0, vars, 0.5f) * w;
                float cy = argF(args, 1, vars, 0.76f) * h;
                int col = argColor(args, 2, 0xFFF5B731);
                float u = Math.min(w, h) * 0.11f;
                float bounce = (float) Math.sin(t * 18f) * 3f;
                c.save(); c.translate(cx, cy + bounce);
                fill.setColor(col);
                c.drawRoundRect(-u * 1.3f, -u * 0.5f, u * 1.3f, u * 0.25f, 16, 16, fill);
                c.drawRoundRect(-u * 0.75f, -u * 1.05f, u * 0.65f, -u * 0.4f, 16, 16, fill);
                fill.setColor(0xFFBAE6FD);
                c.drawRoundRect(-u * 0.60f, -u * 0.92f, u * 0.50f, -u * 0.48f, 8, 8, fill);
                fill.setColor(0xFF0F172A);
                c.drawCircle(-u * 0.75f, u * 0.30f, u * 0.32f, fill);
                c.drawCircle(u * 0.75f, u * 0.30f, u * 0.32f, fill);
                fill.setColor(0xFFCBD5E1);
                c.drawCircle(-u * 0.75f, u * 0.30f, u * 0.14f, fill);
                c.drawCircle(u * 0.75f, u * 0.30f, u * 0.14f, fill);
                c.restore();
            } else if ("draw_cartoon".equals(f)) {
                String role = argStr(args, 0, "cartoon_host");
                float cx = argF(args, 1, vars, 0.5f) * w;
                float cy = argF(args, 2, vars, 0.58f) * h;
                float sc = argF(args, 3, vars, 1.0f);
                float sz = Math.min(w, h) * 0.42f * sc;
                c.save(); c.translate(cx, cy);
                CartoonEngine.draw(c, role, sz, sz, t, 0xFFF5B731, 255);
                c.restore();
            } else if ("draw_sticker".equals(f)) {
                String st = argStr(args, 0, "sticker_rocket");
                float cx = argF(args, 1, vars, 0.5f) * w;
                float cy = argF(args, 2, vars, 0.45f) * h;
                float sc = argF(args, 3, vars, 1.0f);
                float sz = Math.min(w, h) * 0.22f * sc;
                c.save(); c.translate(cx, cy);
                CartoonEngine.draw(c, st, sz, sz, t, 0xFFF5B731, 255);
                c.restore();
            } else if ("draw_speech_bubble".equals(f)) {
                float bx = argF(args, 0, vars, 0.5f) * w;
                float by = argF(args, 1, vars, 0.34f) * h;
                String txt = argStr(args, 2, "");
                drawBubble(c, w, h, bx, by, txt);
            } else if ("draw_text".equals(f)) {
                float tx = argF(args, 0, vars, 0.5f) * w;
                float ty = argF(args, 1, vars, 0.3f) * h;
                String txt = argStr(args, 2, "");
                float sz = argF(args, 3, vars, 0.048f) * h;
                int col = argColor(args, 4, 0xFFFFFFFF);
                drawTextCenter(c, w, tx, ty, txt, sz, col);
            } else if ("draw_pill".equals(f)) {
                float px = argF(args, 0, vars, 0.5f) * w;
                float py = argF(args, 1, vars, 0.8f) * h;
                String txt = argStr(args, 2, "");
                int bg = argColor(args, 3, 0xFFF5B731);
                int fg = argColor(args, 4, 0xFF080B12);
                drawPill(c, w, h, px, py, txt, bg, fg);
            } else if ("draw_circle".equals(f) || "draw.ellipse".equals(f)) {
                float cx = argF(args, 0, vars, 0.5f) * w;
                float cy = argF(args, 1, vars, 0.5f) * h;
                float r = argF(args, 2, vars, 0.1f) * Math.min(w, h);
                int col = argColor(args, 3, 0xFFF5B731);
                fill.setColor(col);
                c.drawCircle(cx, cy, r, fill);
            } else if ("draw_rect".equals(f) || "draw.rectangle".equals(f)) {
                float rx = argF(args, 0, vars, 0.5f) * w;
                float ry = argF(args, 1, vars, 0.5f) * h;
                float rw = argF(args, 2, vars, 0.3f) * w;
                float rh = argF(args, 3, vars, 0.2f) * h;
                int col = argColor(args, 4, 0xFF22D3EE);
                fill.setColor(col);
                c.drawRoundRect(rx - rw * 0.5f, ry - rh * 0.5f, rx + rw * 0.5f, ry + rh * 0.5f, 16, 16, fill);
            } else if ("draw_chart".equals(f)) {
                float cx = argF(args, 0, vars, 0.5f) * w;
                float cy = argF(args, 1, vars, 0.55f) * h;
                float u = Math.min(1f, t / 1.2f);
                float ease = 1f - (float) Math.pow(1f - u, 3);
                float cw = w * 0.65f, ch = h * 0.22f;
                int[] cols = {0xFF22D3EE, 0xFFA78BFA, 0xFF10B981, 0xFFF5B731};
                float[] vals = {0.42f, 0.68f, 0.55f, 0.94f};
                float bw = cw / 5f;
                for (int i = 0; i < 4; i++) {
                    float bh = ch * vals[i] * ease;
                    float bx = cx - cw * 0.42f + i * bw * 1.2f;
                    fill.setColor(cols[i]);
                    c.drawRoundRect(bx, cy + ch * 0.5f - bh, bx + bw * 0.85f, cy + ch * 0.5f, 10, 10, fill);
                }
            } else if ("draw_counter".equals(f)) {
                float cx = argF(args, 0, vars, 0.5f) * w;
                float cy = argF(args, 1, vars, 0.45f) * h;
                int target = Math.round(argF(args, 2, vars, 100));
                String suffix = argStr(args, 3, "%");
                float u = Math.min(1f, t / 1.4f);
                int val = Math.round(target * (1f - (float) Math.pow(1f - u, 3)));
                drawTextCenter(c, w, cx, cy, val + suffix, h * 0.085f, 0xFFF5B731);
            } else if ("draw_classroom".equals(f)) {
                fill.setColor(0xFF1E293B);
                c.drawRect(0, 0, w, h * 0.72f, fill);
                fill.setColor(0xFF065F46);
                c.drawRoundRect(w * 0.12f, h * 0.16f, w * 0.88f, h * 0.46f, 16, 16, fill);
                stroke.setColor(0xFF92400E);
                stroke.setStrokeWidth(8f);
                c.drawRoundRect(w * 0.12f, h * 0.16f, w * 0.88f, h * 0.46f, 16, 16, stroke);
                fill.setColor(0xFF334155);
                c.drawRect(0, h * 0.72f, w, h, fill);
            } else if ("draw_office".equals(f)) {
                fill.setColor(0xFF0F172A);
                c.drawRect(0, 0, w, h, fill);
                fill.setColor(0xFF1E293B);
                c.drawRect(w * 0.08f, h * 0.15f, w * 0.92f, h * 0.55f, fill);
                fill.setColor(0xFF475569);
                c.drawRect(0, h * 0.72f, w, h, fill);
            } else if ("draw_city".equals(f)) {
                fill.setColor(0xFF090D16);
                c.drawRect(0, 0, w, h, fill);
                int[] bcols = {0xFF1E293B, 0xFF334155, 0xFF0F172A, 0xFF1E1B4B};
                for (int i = 0; i < 7; i++) {
                    float bx = i * (w / 6.5f);
                    float bh = h * (0.25f + (i % 3) * 0.10f);
                    fill.setColor(bcols[i % bcols.length]);
                    c.drawRect(bx, h * 0.75f - bh, bx + w / 6f, h * 0.75f, fill);
                    fill.setColor(0x88FACC15);
                    for (int wy = 0; wy < 4; wy++) {
                        c.drawRect(bx + 14, h * 0.75f - bh + 20 + wy * 36, bx + 32, h * 0.75f - bh + 38 + wy * 36, fill);
                    }
                }
                fill.setColor(0xFF1E293B);
                c.drawRect(0, h * 0.75f, w, h, fill);
            } else if ("draw_rain".equals(f)) {
                CartoonEngine.drawOverlay(c, w, h, "rain", Math.round(t * 1000f));
            } else if ("draw_snow".equals(f)) {
                CartoonEngine.drawOverlay(c, w, h, "snow", Math.round(t * 1000f));
            }
        } catch (Throwable ignored) {}
    }

    /** Auto-generates a full multi-scene 2D Cartoon Python script from SRT cues. */
    public static String srtToPythonCartoon(List<com.chandanmotion.studio.model.Cue> cues, int w, int h) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Auto-generated 2D Cartoon Script from SRT\n");
        sb.append("TITLE = \"SRT 2D Cartoon\"\n");
        sb.append(String.format(Locale.US, "SIZE = (%d, %d)\nFPS = 30\n\n", w, h));
        String[] bgs = {
                "    draw_sky(\"#0EA5E9\", \"#BAE6FD\")\n    draw_sun(0.8, 0.18, 0.08)\n    draw_clouds(t, 3)\n    draw_ground(\"#16A34A\", 0.72)",
                "    draw_classroom()",
                "    draw_city()\n    draw_stars(t)\n    draw_moon(0.82, 0.16, 0.07)",
                "    draw_office()"
        };
        String[] chars = {"cartoon_host", "cartoon_teacher", "cartoon_coder", "cartoon_businessman", "cartoon_boy", "cartoon_girl"};
        String[] stickers = {"sticker_rocket", "sticker_lightbulb", "sticker_fire", "sticker_trophy", "sticker_heart"};
        for (int i = 0; i < cues.size(); i++) {
            com.chandanmotion.studio.model.Cue c = cues.get(i);
            String txt = (c.text != null && !c.text.isEmpty() ? c.text : c.voiceText).replace("\"", "'");
            double dur = Math.max(1.2, c.durMs() / 1000.0);
            sb.append(String.format(Locale.US, "# scene: Scene %d | dur: %.2f | voice: %s\n", i + 1, dur, txt));
            sb.append("def scene_").append(i + 1).append("(t, dur):\n");
            sb.append(bgs[i % bgs.length]).append("\n");
            sb.append("    draw_cartoon(\"").append(chars[i % chars.length]).append("\", 0.44, 0.62, 1.15)\n");
            sb.append("    draw_sticker(\"").append(stickers[i % stickers.length]).append("\", 0.80, 0.44 - 0.04*sin(t*2), 1.0)\n");
            sb.append("    draw_speech_bubble(0.50, 0.28, \"").append(txt).append("\")\n\n");
        }
        return sb.toString();
    }

    private void drawBubble(Canvas c, int w, int h, float bx, float by, String txt) {
        String clean = txt.replace("\\n", "\n");
        textP.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        textP.setTextSize(Math.max(18f, Math.min(w, h) * 0.036f));
        int maxW = Math.round(w * 0.74f);
        StaticLayout sl = StaticLayout.Builder.obtain(clean, 0, clean.length(), textP, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).build();
        float bw = maxW + w * 0.08f;
        float bh = sl.getHeight() + h * 0.04f;
        RectF r = new RectF(bx - bw * 0.5f, by - bh * 0.5f, bx + bw * 0.5f, by + bh * 0.5f);

        fill.setColor(0xF5FFFFFF);
        c.drawRoundRect(r, 24, 24, fill);
        stroke.setColor(0xFF0F172A);
        stroke.setStrokeWidth(3.5f);
        c.drawRoundRect(r, 24, 24, stroke);

        // Tail pointer
        Path tail = new Path();
        tail.moveTo(bx - 16, r.bottom - 2);
        tail.lineTo(bx - 26, r.bottom + 24);
        tail.lineTo(bx + 12, r.bottom - 2);
        tail.close();
        c.drawPath(tail, fill);

        textP.setColor(0xFF0F172A);
        c.save();
        c.translate(bx - maxW * 0.5f, by - sl.getHeight() * 0.5f);
        sl.draw(c);
        c.restore();
    }

    private void drawTextCenter(Canvas c, int w, float tx, float ty, String txt, float sz, int col) {
        String clean = txt.replace("\\n", "\n");
        textP.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        textP.setTextSize(Math.max(16f, sz));
        textP.setColor(col);
        textP.setShadowLayer(8f, 0f, 3f, 0xAA000000);
        int maxW = Math.round(w * 0.86f);
        StaticLayout sl = StaticLayout.Builder.obtain(clean, 0, clean.length(), textP, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).build();
        c.save();
        c.translate(tx - maxW * 0.5f, ty - sl.getHeight() * 0.5f);
        sl.draw(c);
        c.restore();
        textP.clearShadowLayer();
    }

    private void drawPill(Canvas c, int w, int h, float px, float py, String txt, int bg, int fg) {
        textP.setTypeface(FontManager.get(ctx, "HindSiliguri-Bold.ttf"));
        textP.setTextSize(Math.max(16f, Math.min(w, h) * 0.032f));
        float tw = textP.measureText(txt);
        float pw = tw + w * 0.10f;
        float ph = textP.getTextSize() * 2.1f;
        fill.setColor(bg);
        c.drawRoundRect(px - pw * 0.5f, py - ph * 0.5f, px + pw * 0.5f, py + ph * 0.5f, ph * 0.5f, ph * 0.5f, fill);
        textP.setColor(fg);
        textP.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = textP.getFontMetrics();
        c.drawText(txt, px, py - (fm.ascent + fm.descent) * 0.5f, textP);
        textP.setTextAlign(Paint.Align.LEFT);
    }

    // ------------------------------------------------------------- Expression Evaluator

    private static List<String> splitArgs(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQ = false;
        char qCh = 0;
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (inQ) {
                cur.append(ch);
                if (ch == qCh && (i == 0 || s.charAt(i - 1) != '\\')) inQ = false;
            } else if (ch == '"' || ch == '\'') {
                inQ = true; qCh = ch; cur.append(ch);
            } else if (ch == '(') {
                depth++; cur.append(ch);
            } else if (ch == ')') {
                depth--; cur.append(ch);
            } else if (ch == ',' && depth == 0) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        if (cur.length() > 0) out.add(cur.toString().trim());
        return out;
    }

    private static float argF(List<String> args, int idx, Map<String, Double> vars, float def) {
        if (idx >= args.size()) return def;
        return (float) evalNum(args.get(idx), vars);
    }

    private static String argStr(List<String> args, int idx, String def) {
        if (idx >= args.size()) return def;
        return stripQuotes(args.get(idx));
    }

    private static int argColor(List<String> args, int idx, int def) {
        if (idx >= args.size()) return def;
        try {
            String s = stripQuotes(args.get(idx));
            if (!s.startsWith("#")) s = "#" + s;
            return Color.parseColor(s);
        } catch (Exception e) {
            return def;
        }
    }

    private static boolean evalCond(String cond, Map<String, Double> vars) {
        String[] ops = {"<=", ">=", "==", "!=", "<", ">"};
        for (String op : ops) {
            int idx = cond.indexOf(op);
            if (idx > 0) {
                double a = evalNum(cond.substring(0, idx), vars);
                double b = evalNum(cond.substring(idx + op.length()), vars);
                if ("<=".equals(op)) return a <= b;
                if (">=".equals(op)) return a >= b;
                if ("==".equals(op)) return Math.abs(a - b) < 1e-4;
                if ("!=".equals(op)) return Math.abs(a - b) >= 1e-4;
                if ("<".equals(op)) return a < b;
                if (">".equals(op)) return a > b;
            }
        }
        return false;
    }

    private static double evalNum(final String expr, final Map<String, Double> vars) {
        return new Object() {
            int pos = -1, ch;
            void nextChar() { ch = (++pos < expr.length()) ? expr.charAt(pos) : -1; }
            boolean eat(int charToEat) {
                while (ch == ' ') nextChar();
                if (ch == charToEat) { nextChar(); return true; }
                return false;
            }
            double parse() {
                nextChar();
                return parseExpr();
            }
            double parseExpr() {
                double x = parseTerm();
                for (;;) {
                    if (eat('+')) x += parseTerm();
                    else if (eat('-')) x -= parseTerm();
                    else return x;
                }
            }
            double parseTerm() {
                double x = parseFactor();
                for (;;) {
                    if (eat('*')) x *= parseFactor();
                    else if (eat('/')) { double d = parseFactor(); x = (d == 0 ? 0 : x / d); }
                    else if (eat('%')) { double d = parseFactor(); x = (d == 0 ? 0 : x % d); }
                    else return x;
                }
            }
            double parseFactor() {
                if (eat('+')) return parseFactor();
                if (eat('-')) return -parseFactor();
                double x = 0;
                int startPos = this.pos;
                if (eat('(')) {
                    x = parseExpr();
                    eat(')');
                } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                    while ((ch >= '0' && ch <= '9') || ch == '.') nextChar();
                    x = Double.parseDouble(expr.substring(startPos, this.pos));
                } else if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || ch == '_') {
                    while ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9') || ch == '_') nextChar();
                    String name = expr.substring(startPos, this.pos);
                    if (eat('(')) {
                        List<Double> fArgs = new ArrayList<>();
                        if (!eat(')')) {
                            do { fArgs.add(parseExpr()); } while (eat(','));
                            eat(')');
                        }
                        double a = fArgs.isEmpty() ? 0 : fArgs.get(0);
                        double b = fArgs.size() > 1 ? fArgs.get(1) : 0;
                        double c = fArgs.size() > 2 ? fArgs.get(2) : 0;
                        if ("sin".equals(name)) x = Math.sin(a);
                        else if ("cos".equals(name)) x = Math.cos(a);
                        else if ("abs".equals(name)) x = Math.abs(a);
                        else if ("sqrt".equals(name)) x = Math.sqrt(Math.max(0, a));
                        else if ("min".equals(name)) x = Math.min(a, b);
                        else if ("max".equals(name)) x = Math.max(a, b);
                        else if ("lerp".equals(name)) x = a + (b - a) * Math.max(0, Math.min(1, c));
                        else if ("clamp".equals(name)) x = Math.max(b, Math.min(c, a));
                    } else {
                        Double v = vars.get(name);
                        x = v != null ? v : 0.0;
                    }
                }
                return x;
            }
        }.parse();
    }
}
