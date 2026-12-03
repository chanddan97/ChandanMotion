package com.chandanmotion.studio.data;

import android.graphics.Color;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Element;
import com.chandanmotion.studio.model.Keyframe;
import com.chandanmotion.studio.model.Project;
import com.chandanmotion.studio.model.Word;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Robust JSON extractor, parser, and serializer for ChandanMotion.
 * Supports both Two-Step Plan JSON ("bm":"plan") and Full Motion JSON (el[] + keys[] + cues).
 */
public class MotionJson {

    public static class PlanScene {
        public String id = "";
        public String name = "";
        public float dur = 3.5f;
        public String show = "";
        public String voice = "";
    }

    public static class PlanResult {
        public boolean isPlan;
        public String title = "";
        public String size = "";
        public String look = "";
        public final List<PlanScene> scenes = new ArrayList<>();
    }

    /** Strips markdown fences and extra commentary around a JSON object. */
    public static String extractJsonObject(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        // Strip ```json ... ```
        int fence = s.indexOf("```");
        if (fence >= 0) {
            int nl = s.indexOf('\n', fence);
            int endFence = s.lastIndexOf("```");
            if (nl > fence && endFence > nl) {
                s = s.substring(nl + 1, endFence).trim();
            }
        }
        int first = s.indexOf('{');
        int last = s.lastIndexOf('}');
        if (first >= 0 && last > first) {
            s = s.substring(first, last + 1);
        }
        // Remove trailing commas before } or ]
        s = s.replaceAll(",\\s*([}\\]])", "$1");
        return s;
    }

    public static boolean looksLikePlan(String raw) {
        try {
            String clean = extractJsonObject(raw);
            if (clean.isEmpty()) return false;
            JSONObject obj = new JSONObject(clean);
            if ("plan".equalsIgnoreCase(obj.optString("bm", ""))) return true;
            JSONArray sc = obj.optJSONArray("scenes");
            if (sc != null && sc.length() > 0) {
                JSONObject first = sc.getJSONObject(0);
                return first.has("show") && !first.has("el") && !first.has("words");
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static PlanResult parsePlan(String raw) {
        PlanResult res = new PlanResult();
        try {
            String clean = extractJsonObject(raw);
            JSONObject obj = new JSONObject(clean);
            res.isPlan = looksLikePlan(clean);
            res.title = obj.optString("title", "");
            res.size = obj.optString("size", "");
            res.look = obj.optString("look", "");
            JSONArray sc = obj.optJSONArray("scenes");
            if (sc != null) {
                for (int i = 0; i < sc.length(); i++) {
                    JSONObject o = sc.getJSONObject(i);
                    PlanScene ps = new PlanScene();
                    ps.id = o.optString("id", "s" + (i + 1));
                    ps.name = o.optString("name", ps.id);
                    ps.dur = (float) o.optDouble("dur", 3.5);
                    ps.show = o.optString("show", "");
                    ps.voice = o.optString("voice", o.optString("voiceText", ""));
                    res.scenes.add(ps);
                }
            }
        } catch (Exception ignored) {}
        return res;
    }

    /** Applies Full Motion JSON into Project, returning null on success or error message on failure. */
    public static String applyToProject(Project p, String raw) {
        try {
            String clean = extractJsonObject(raw);
            if (clean.isEmpty()) return "JSON খুঁজে পাওয়া যায়নি";
            JSONObject root = new JSONObject(clean);

            String title = root.optString("title", "");
            if (!title.isEmpty()) p.name = title;

            String size = root.optString("size", "");
            if ("16:9".equals(size)) { p.aspect = "16:9"; p.w = 1280; p.h = 720; }
            else if ("1:1".equals(size)) { p.aspect = "1:1"; p.w = 1080; p.h = 1080; }
            else if ("4:5".equals(size)) { p.aspect = "4:5"; p.w = 1080; p.h = 1350; }
            else if ("9:16".equals(size)) { p.aspect = "9:16"; p.w = 720; p.h = 1280; }

            String look = root.optString("look", root.optString("template", ""));
            if (!look.isEmpty()) p.templateId = look;

            if (root.has("fps")) p.fps = Math.max(24, Math.min(60, root.optInt("fps", 30)));

            JSONObject style = root.optJSONObject("style");
            if (style != null) {
                if (style.has("fontScale")) p.fontScale = (float) style.optDouble("fontScale", 1.0);
                if (style.has("accentColor")) p.accentColor = parseColor(style.optString("accentColor"), p.accentColor);
                if (style.has("motion")) p.motion = style.optBoolean("motion", true);
                if (style.has("sfx")) p.sfx = style.optBoolean("sfx", true);
                if (style.has("particles")) p.particles = style.optBoolean("particles", true);
                if (style.has("emojis")) p.emojis = style.optBoolean("emojis", true);
            }
            JSONObject colors = root.optJSONObject("colors");
            if (colors != null) {
                if (colors.has("bg")) p.bgColor = parseColor(colors.optString("bg"), p.bgColor);
                if (colors.has("accent")) p.accentColor = parseColor(colors.optString("accent"), p.accentColor);
            }

            JSONArray scenes = root.optJSONArray("scenes");
            if (scenes == null || scenes.length() == 0) {
                return "scenes[] পাওয়া যায়নি";
            }

            p.cues.clear();
            long cursorMs = 0;
            for (int i = 0; i < scenes.length(); i++) {
                JSONObject sc = scenes.getJSONObject(i);
                Cue c = new Cue();
                c.id = sc.optString("id", "s" + (i + 1));
                c.name = sc.optString("name", sc.optString("type", "Scene " + (i + 1)));

                if (sc.has("start") && sc.has("end")) {
                    c.start = Math.round(sc.optDouble("start", 0) * 1000.0);
                    c.end = Math.round(sc.optDouble("end", (c.start / 1000.0) + 3.0) * 1000.0);
                } else {
                    double durSec = sc.optDouble("dur", 3.5);
                    if (durSec < 0.5) durSec = 3.0;
                    c.start = cursorMs;
                    c.end = cursorMs + Math.round(durSec * 1000.0);
                }
                cursorMs = Math.max(cursorMs, c.end);

                c.voiceText = sc.optString("voiceText", sc.optString("say", sc.optString("voice", "")));
                c.text = sc.optString("text", c.voiceText);
                c.transition = sc.optString("enter", sc.optString("transition", "zoom"));
                if (sc.optJSONObject("enter") != null) {
                    c.transition = sc.optJSONObject("enter").optString("fx", "zoom");
                }
                c.emphasis = sc.optString("emphasis", "bounce");
                c.emoji = sc.optString("emoji", "");
                c.sfx = sc.optString("sfx", "whoosh");
                c.imagePath = sc.optString("image", "");

                JSONObject cam = sc.optJSONObject("cam");
                if (cam != null) {
                    JSONArray zm = cam.optJSONArray("zoom");
                    if (zm != null && zm.length() >= 2) {
                        c.camZoom = (float) zm.optDouble(1, 1.05);
                    } else if (cam.has("zoom")) {
                        c.camZoom = (float) cam.optDouble("zoom", 1.0);
                    }
                }

                // Parse words[]
                JSONArray ws = sc.optJSONArray("words");
                if (ws != null && ws.length() > 0) {
                    for (int j = 0; j < ws.length(); j++) {
                        JSONObject wo = ws.getJSONObject(j);
                        long s = Math.round(wo.optDouble("s", c.start / 1000.0) * 1000.0);
                        long e = Math.round(wo.optDouble("e", s / 1000.0 + 0.35) * 1000.0);
                        if (s < c.start && e <= (c.end - c.start) + 100) {
                            // relative word timings
                            s += c.start;
                            e += c.start;
                        }
                        c.words.add(new Word(wo.optString("t", ""), s, Math.max(s + 50, e)));
                    }
                } else {
                    if (c.text.isEmpty() && !c.voiceText.isEmpty()) c.text = c.voiceText;
                    SrtParser.distributeWords(c);
                }

                // Parse elements el[]
                JSONArray els = sc.optJSONArray("el");
                if (els != null) {
                    for (int j = 0; j < els.length(); j++) {
                        JSONObject eo = els.getJSONObject(j);
                        Element el = new Element();
                        el.id = eo.optString("id", "el" + (j + 1));
                        el.type = eo.optString("type", "text");
                        el.src = eo.optString("src", eo.optString("img", ""));
                        el.text = eo.optString("text", eo.optString("label", ""));
                        el.x = (float) eo.optDouble("x", 0.5);
                        el.y = (float) eo.optDouble("y", 0.5);
                        el.w = (float) eo.optDouble("w", 0.36);
                        el.h = (float) eo.optDouble("h", 0.36);
                        el.size = (float) eo.optDouble("size", 0.048);
                        el.scale = (float) eo.optDouble("scale", 1.0);
                        el.alpha = (float) eo.optDouble("alpha", 1.0);
                        el.rot = (float) eo.optDouble("rot", 0.0);
                        el.panX = (float) eo.optDouble("panX", 0.5);
                        el.panY = (float) eo.optDouble("panY", 0.5);
                        el.color = parseColor(eo.optString("color"), 0xFFFFFFFF);
                        el.bgColor = parseColor(eo.optString("bg", eo.optString("bgColor")), 0x00000000);
                        el.borderColor = parseColor(eo.optString("border"), 0x00000000);
                        el.font = eo.optString("font", "");

                        JSONArray keys = eo.optJSONArray("keys");
                        if (keys != null) {
                            for (int k = 0; k < keys.length(); k++) {
                                JSONObject ko = keys.getJSONObject(k);
                                Keyframe kf = new Keyframe();
                                kf.t = (float) ko.optDouble("t", 0.0);
                                if (ko.has("x")) kf.x = (float) ko.optDouble("x");
                                if (ko.has("y")) kf.y = (float) ko.optDouble("y");
                                if (ko.has("scale")) kf.scale = (float) ko.optDouble("scale");
                                if (ko.has("alpha")) kf.alpha = (float) ko.optDouble("alpha");
                                if (ko.has("rot")) kf.rot = (float) ko.optDouble("rot");
                                if (ko.has("w")) kf.w = (float) ko.optDouble("w");
                                if (ko.has("h")) kf.h = (float) ko.optDouble("h");
                                if (ko.has("panX")) kf.panX = (float) ko.optDouble("panX");
                                if (ko.has("panY")) kf.panY = (float) ko.optDouble("panY");
                                kf.ease = ko.optString("ease", "out");
                                el.keys.add(kf);
                            }
                        }
                        c.elements.add(el);
                    }
                }
                p.cues.add(c);
            }
            p.rawJson = clean;
            return null;
        } catch (Exception e) {
            return "JSON পার্স এরর: " + e.getMessage();
        }
    }

    /** Generates pretty-printed JSON from current Project state for Coder Studio Inspector. */
    public static String toJson(Project p) {
        try {
            JSONObject root = new JSONObject();
            root.put("bm", "free");
            root.put("spec", 4);
            root.put("title", p.name);
            root.put("size", p.aspect);
            root.put("look", p.templateId);
            root.put("fps", p.fps);
            root.put("voiceLater", p.voiceLater);

            JSONObject style = new JSONObject();
            style.put("font", p.fontName);
            style.put("fontScale", p.fontScale);
            style.put("accentColor", hexColor(p.accentColor));
            style.put("motion", p.motion);
            style.put("sfx", p.sfx);
            style.put("particles", p.particles);
            style.put("emojis", p.emojis);
            root.put("style", style);

            JSONArray scenes = new JSONArray();
            for (Cue c : p.cues) {
                JSONObject sc = new JSONObject();
                sc.put("id", c.id);
                sc.put("name", c.name);
                sc.put("start", round3(c.start / 1000.0));
                sc.put("end", round3(c.end / 1000.0));
                sc.put("dur", round3(c.durMs() / 1000.0));
                sc.put("enter", c.transition);
                sc.put("sfx", c.sfx);
                sc.put("voiceText", c.voiceText);
                sc.put("text", c.text);

                if (!c.elements.isEmpty()) {
                    JSONArray els = new JSONArray();
                    for (Element e : c.elements) {
                        JSONObject eo = new JSONObject();
                        eo.put("id", e.id);
                        eo.put("type", e.type);
                        if (!e.src.isEmpty()) eo.put("src", e.src);
                        if (!e.text.isEmpty()) eo.put("text", e.text);
                        eo.put("x", round3(e.x));
                        eo.put("y", round3(e.y));
                        eo.put("w", round3(e.w));
                        eo.put("h", round3(e.h));
                        eo.put("size", round3(e.size));
                        eo.put("scale", round3(e.scale));
                        eo.put("alpha", round3(e.alpha));
                        eo.put("panX", round3(e.panX));
                        eo.put("panY", round3(e.panY));
                        eo.put("color", hexColor(e.color));
                        if (e.bgColor != 0) eo.put("bg", hexColor(e.bgColor));
                        if (!e.keys.isEmpty()) {
                            JSONArray ks = new JSONArray();
                            for (Keyframe kf : e.keys) {
                                JSONObject ko = new JSONObject();
                                ko.put("t", round3(kf.t));
                                if (!Float.isNaN(kf.x)) ko.put("x", round3(kf.x));
                                if (!Float.isNaN(kf.y)) ko.put("y", round3(kf.y));
                                if (!Float.isNaN(kf.scale)) ko.put("scale", round3(kf.scale));
                                if (!Float.isNaN(kf.alpha)) ko.put("alpha", round3(kf.alpha));
                                ks.put(ko);
                            }
                            eo.put("keys", ks);
                        }
                        els.put(eo);
                    }
                    sc.put("el", els);
                }
                scenes.put(sc);
            }
            root.put("scenes", scenes);
            return root.toString(2);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** Returns a human-readable Bangla breakdown of what each scene and JSON element does. */
    public static String explainJson(Project p) {
        if (p == null || p.cues.isEmpty()) return "এখনো কোনো সিন তৈরি হয়নি।";
        StringBuilder sb = new StringBuilder();
        sb.append("📌 প্রজেক্ট: ").append(p.name).append(" (").append(p.aspect)
          .append(", ").append(p.cues.size()).append("টি সিন, মোট ")
          .append(String.format(Locale.US, "%.1f", p.endMs() / 1000.0)).append(" সেকেন্ড)\n");
        sb.append("🎨 থিম: ").append(p.templateId).append(" • ফন্ট: ").append(p.fontName).append("\n\n");

        for (int i = 0; i < p.cues.size(); i++) {
            Cue c = p.cues.get(i);
            sb.append(String.format(Locale.US, "🎬 সিন %d (%s • %.1fs–%.1fs):\n",
                    i + 1, (c.name == null || c.name.isEmpty() ? "Scene" : c.name),
                    c.start / 1000.0, c.end / 1000.0));
            sb.append("   • এন্ট্রি/সাউন্ড: ").append(c.transition).append(" / ").append(c.sfx).append("\n");
            if (!c.elements.isEmpty()) {
                sb.append("   • স্ক্রিন উপাদান: ");
                for (int j = 0; j < c.elements.size(); j++) {
                    Element el = c.elements.get(j);
                    if (j > 0) sb.append(", ");
                    sb.append(el.type);
                    if (!el.src.isEmpty()) sb.append("(").append(el.src).append(")");
                    else if (!el.text.isEmpty()) {
                        String shortT = el.text.length() > 20 ? el.text.substring(0, 20) + "…" : el.text;
                        sb.append("(\"").append(shortT).append("\")");
                    }
                }
                sb.append("\n");
            }
            String v = (c.voiceText != null && !c.voiceText.isEmpty()) ? c.voiceText : c.text;
            if (v != null && !v.isEmpty()) {
                sb.append("   • ভয়েস/কথা: \"").append(v).append("\"\n");
            }
            sb.append("\n");
        }
        return sb.toString().trim();
    }

    /** Sample 4-scene Bangla Motion Graphics JSON so users can test Multi-Scene Preview immediately. */
    public static final String SAMPLE_DEMO_JSON = ""
            + "{\n"
            + "  \"bm\": \"free\",\n"
            + "  \"title\": \"ChandanMotion Demo\",\n"
            + "  \"size\": \"9:16\",\n"
            + "  \"look\": \"spark-dark\",\n"
            + "  \"fps\": 30,\n"
            + "  \"scenes\": [\n"
            + "    {\"id\":\"s1\",\"name\":\"Hook\",\"dur\":3.2,\"enter\":\"iris\",\"sfx\":\"whoosh\",\"cam\":{\"zoom\":[1.0,1.08]},\n"
            + "     \"voiceText\":\"সহজেই বানান প্রো বাংলা মোশন ভিডিও\",\n"
            + "     \"el\":[\n"
            + "       {\"id\":\"c1\",\"type\":\"circle\",\"x\":0.5,\"y\":0.42,\"w\":0.55,\"h\":0.32,\"color\":\"#22F5B731\"},\n"
            + "       {\"id\":\"t1\",\"type\":\"text\",\"text\":\"প্রো বাংলা মোশন\\nএখন আপনার ফোনেই!\",\"x\":0.5,\"y\":0.40,\"size\":0.062,\"color\":\"#FFFFFF\",\"keys\":[{\"t\":0,\"alpha\":0,\"y\":0.48},{\"t\":0.45,\"alpha\":1,\"y\":0.40}]},\n"
            + "       {\"id\":\"p1\",\"type\":\"pillgrow\",\"text\":\"ChandanMotion Studio\",\"x\":0.5,\"y\":0.56,\"w\":0.62,\"size\":0.028,\"bg\":\"#F5B731\",\"color\":\"#080B12\"}\n"
            + "     ]},\n"
            + "    {\"id\":\"s2\",\"name\":\"Code Engine\",\"dur\":3.5,\"enter\":\"zoom\",\"sfx\":\"pop\",\n"
            + "     \"voiceText\":\"Claude থেকে JSON নিয়ে অটো সিন তৈরি করুন\",\n"
            + "     \"el\":[\n"
            + "       {\"id\":\"cb1\",\"type\":\"codeblock\",\"text\":\"{\\n  \\\"scene\\\": \\\"Hook\\\",\\n  \\\"motion\\\": true,\\n  \\\"fps\\\": 30\\n}\",\"x\":0.5,\"y\":0.42,\"w\":0.78,\"h\":0.24,\"keys\":[{\"t\":0,\"scale\":0.85,\"alpha\":0},{\"t\":0.4,\"scale\":1.0,\"alpha\":1}]},\n"
            + "       {\"id\":\"t2\",\"type\":\"text\",\"text\":\"JSON থেকেই লাইভ অ্যানিমেশন\",\"x\":0.5,\"y\":0.63,\"size\":0.046,\"color\":\"#22D3EE\"}\n"
            + "     ]},\n"
            + "    {\"id\":\"s3\",\"name\":\"2D Cartoon & Sync\",\"dur\":3.5,\"enter\":\"slide\",\"sfx\":\"sparkle\",\n"
            + "     \"voiceText\":\"২ডি কার্টুন ও Cartesia ভয়েস অটো সিঙ্ক হবে\",\n"
            + "     \"el\":[\n"
            + "       {\"id\":\"ch3\",\"type\":\"cartoon_coder\",\"x\":0.42,\"y\":0.52,\"w\":0.48,\"h\":0.32},\n"
            + "       {\"id\":\"rk3\",\"type\":\"sticker_rocket\",\"x\":0.78,\"y\":0.44,\"w\":0.18,\"h\":0.14},\n"
            + "       {\"id\":\"t3\",\"type\":\"text\",\"text\":\"২ডি কার্টুন + ভয়েস অটো সিঙ্ক\",\"x\":0.5,\"y\":0.24,\"size\":0.052,\"color\":\"#FFFFFF\"}\n"
            + "     ]},\n"
            + "    {\"id\":\"s4\",\"name\":\"Export\",\"dur\":3.0,\"enter\":\"blur\",\"sfx\":\"boom\",\n"
            + "     \"voiceText\":\"১০০% অফলাইন 1080p MP4 এক্সপোর্ট\",\n"
            + "     \"el\":[\n"
            + "       {\"id\":\"t4\",\"type\":\"text\",\"text\":\"Developed by\\nChandan Das\",\"x\":0.5,\"y\":0.44,\"size\":0.058,\"color\":\"#F5B731\"},\n"
            + "       {\"id\":\"p2\",\"type\":\"pillgrow\",\"text\":\"Export 1080p MP4\",\"x\":0.5,\"y\":0.58,\"w\":0.58,\"size\":0.028,\"bg\":\"#10B981\",\"color\":\"#080B12\"}\n"
            + "     ]}\n"
            + "  ]\n"
            + "}";

    private static double round3(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    public static String hexColor(int c) {
        return String.format(Locale.US, "#%08X", c);
    }

    public static int parseColor(String s, int fallback) {
        if (s == null || s.trim().isEmpty()) return fallback;
        try {
            String t = s.trim();
            if (!t.startsWith("#")) t = "#" + t;
            return Color.parseColor(t);
        } catch (Exception e) {
            return fallback;
        }
    }
}
