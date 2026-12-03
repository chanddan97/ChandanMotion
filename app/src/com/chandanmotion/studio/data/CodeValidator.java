package com.chandanmotion.studio.data;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Live real-time validator & bug inspector for Python 2D Cartoon, Motion JSON,
 * and HyperFrames HTML compositions. Reports exact line numbers & Bangla fix hints.
 */
public class CodeValidator {

    public static class Result {
        public boolean ok = true;
        public final List<String> errors = new ArrayList<>();
        public final List<String> warnings = new ArrayList<>();

        public String summary() {
            if (ok && warnings.isEmpty()) return "✓ কোনো ভুল নেই — কোড একদম ঠিক আছে!";
            StringBuilder sb = new StringBuilder();
            for (String e : errors) sb.append("❌ ").append(e).append("\n");
            for (String w : warnings) sb.append("⚠️ ").append(w).append("\n");
            return sb.toString().trim();
        }
    }

    private static final Set<String> KNOWN_PY_FUNCS = new HashSet<>(Arrays.asList(
            "draw_sky", "draw_bg", "draw_sun", "draw_moon", "draw_stars", "draw_clouds",
            "draw_hills", "draw_ground", "draw_road", "draw_tree", "draw_house", "draw_car",
            "draw_cartoon", "draw_sticker", "draw_speech_bubble", "draw_text", "draw_pill",
            "draw_circle", "draw_rect", "draw_chart", "draw_counter", "draw_classroom",
            "draw_office", "draw_city", "draw_rain", "draw_snow",
            "draw.ellipse", "draw.rectangle", "sin", "cos", "abs", "sqrt", "min", "max", "lerp", "clamp"
    ));

    public static Result validatePython(String code) {
        Result r = new Result();
        if (code == null || code.trim().isEmpty()) {
            r.ok = false;
            r.errors.add("Python কোড একদম খালি!");
            return r;
        }
        String[] lines = code.replace("\r\n", "\n").split("\n");
        boolean hasScene = false;
        for (int i = 0; i < lines.length; i++) {
            int ln = i + 1;
            String raw = lines[i];
            String t = raw.trim();
            if (t.isEmpty() || t.startsWith("#")) continue;

            if (t.startsWith("def ")) {
                hasScene = true;
                if (!t.endsWith(":")) {
                    r.ok = false;
                    r.errors.add("লাইন " + ln + ": def লাইনের শেষে ':' মিসিং!");
                }
                continue;
            }

            // Check balanced parentheses outside quotes
            int paren = 0;
            boolean inQ = false;
            char qCh = 0;
            for (int c = 0; c < t.length(); c++) {
                char ch = t.charAt(c);
                if (inQ) {
                    if (ch == qCh && (c == 0 || t.charAt(c - 1) != '\\')) inQ = false;
                } else if (ch == '"' || ch == '\'') {
                    inQ = true; qCh = ch;
                } else if (ch == '(') paren++;
                else if (ch == ')') paren--;
            }
            if (inQ) {
                r.ok = false;
                r.errors.add("লাইন " + ln + ": কোটেশন (" + qCh + ") বন্ধ করা হয়নি!");
            }
            if (paren != 0) {
                r.ok = false;
                r.errors.add("লাইন " + ln + ": ব্র্যাকেট '(' এবং ')' সমান নয়!");
            }

            // Check function name if it's a draw call
            int po = t.indexOf('(');
            int eq = t.indexOf('=');
            if (po > 0 && (eq < 0 || po < eq) && !t.startsWith("if ") && !t.startsWith("for ")) {
                String fn = t.substring(0, po).trim();
                if (fn.startsWith("draw") && !KNOWN_PY_FUNCS.contains(fn.toLowerCase())) {
                    String sug = closestFunc(fn.toLowerCase());
                    r.warnings.add("লাইন " + ln + ": অজানা ফাংশন '" + fn + "'"
                            + (sug.isEmpty() ? "" : " — আপনি কি '" + sug + "' লিখতে চেয়েছেন?"));
                }
            }
        }
        if (!hasScene) {
            r.warnings.add("কোনো 'def scene_1(t, dur):' ফাংশন পাওয়া যায়নি (সিন-ভিত্তিক ভাগ করতে def scene_1 ব্যবহার করুন)।");
        }
        return r;
    }

    private static String closestFunc(String fn) {
        for (String k : KNOWN_PY_FUNCS) {
            if (k.startsWith(fn.substring(0, Math.min(fn.length(), 6))) || fn.contains(k.replace("draw_", ""))) {
                return k;
            }
        }
        return "";
    }

    public static Result validateJson(String raw) {
        Result r = new Result();
        String clean = MotionJson.extractJsonObject(raw);
        if (clean.isEmpty()) {
            r.ok = false;
            r.errors.add("বৈধ JSON খুঁজে পাওয়া যায়নি ('{' দিয়ে শুরু '{' ও '}' দিয়ে শেষ হতে হবে)।");
            return r;
        }
        try {
            JSONObject obj = new JSONObject(clean);
            JSONArray sc = obj.optJSONArray("scenes");
            if (sc == null || sc.length() == 0) {
                r.ok = false;
                r.errors.add("JSON-এ 'scenes' অ্যারে পাওয়া যায়নি বা খালি!");
            } else {
                for (int i = 0; i < sc.length(); i++) {
                    JSONObject s = sc.optJSONObject(i);
                    if (s == null) continue;
                    if (!s.has("el") && !s.has("show") && !s.has("text")) {
                        r.warnings.add("সিন " + (i + 1) + ": কোনো 'el' বা 'text' নেই (অ্যাপ অটো কার্টুন দেখাবে)।");
                    }
                }
            }
        } catch (Exception e) {
            r.ok = false;
            r.errors.add("JSON সিনট্যাক্স ভুল: " + e.getMessage());
        }
        return r;
    }

    /** HyperFrames contract linter (mirrors `hyperframes check`). */
    public static Result validateHyperFrames(String html) {
        Result r = new Result();
        if (html == null || html.trim().isEmpty()) {
            r.ok = false;
            r.errors.add("HyperFrames HTML কোড খালি!");
            return r;
        }
        if (!html.contains("data-composition-id")) {
            r.warnings.add("মূল কন্টেইনারে `data-composition-id` যোগ করা উচিত।");
        }
        if (!html.contains("data-duration")) {
            r.ok = false;
            r.errors.add("`data-duration` পাওয়া যায়নি — ভিডিওর দৈর্ঘ্য (সেকেন্ড) দিতে `data-duration=\"10\"` দিন।");
        }
        if (html.contains("Date.now()") || html.contains("new Date()")) {
            r.ok = false;
            r.errors.add("`Date.now()` ব্যবহার করা যাবে না — HyperFrames ফ্রেম-বাই-ফ্রেম টাইমলাইন ব্যবহার করে!");
        }
        if (html.contains("repeat: -1") || html.contains("repeat:-1")) {
            r.ok = false;
            r.errors.add("`repeat: -1` (অসীম লুপ) নিষিদ্ধ — নির্দিষ্ট সংখ্যা দিন যেমন `repeat: 2`।");
        }
        if (html.contains(".play(") || html.contains(".pause(")) {
            r.warnings.add("`.play()` বা `.pause()` সরাসরি কল করবেন না — টাইমলাইন অটো Seek করে।");
        }
        if (!html.contains("window.__seekTo") && !html.contains("window.__timelines") && !html.contains("hf-seek")) {
            r.warnings.add("টাইমলাইন Seek কন্ট্রোল নেই (`window.__timelines` বা `window.__seekTo(t)` যোগ করুন)।");
        }
        return r;
    }
}
