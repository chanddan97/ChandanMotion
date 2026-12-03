package com.chandanmotion.studio.data;

import com.chandanmotion.studio.model.Cue;
import com.chandanmotion.studio.model.Word;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses standard SRT subtitles and distributes word-level timings cleanly. */
public class SrtParser {
    private static final Pattern TIME_LINE = Pattern.compile(
            "(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{3})\\s*-->\\s*(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{3})");

    public static List<Cue> parse(String srt) {
        List<Cue> list = new ArrayList<>();
        if (srt == null || srt.trim().isEmpty()) return list;
        String[] blocks = srt.replace("\r\n", "\n").replace("\r", "\n").split("\n\n+");
        int idx = 1;
        for (String block : blocks) {
            String[] lines = block.trim().split("\n");
            long start = -1, end = -1;
            StringBuilder text = new StringBuilder();
            for (String line : lines) {
                Matcher m = TIME_LINE.matcher(line.trim());
                if (m.find()) {
                    start = toMs(m.group(1), m.group(2), m.group(3), m.group(4));
                    end = toMs(m.group(5), m.group(6), m.group(7), m.group(8));
                } else if (start >= 0) {
                    String clean = line.replaceAll("<[^>]+>", "").trim();
                    if (!clean.isEmpty()) {
                        if (text.length() > 0) text.append(" ");
                        text.append(clean);
                    }
                }
            }
            if (start >= 0 && end > start && text.length() > 0) {
                Cue c = new Cue();
                c.id = "s" + idx++;
                c.name = "Scene " + (idx - 1);
                c.start = start;
                c.end = end;
                c.text = text.toString();
                c.voiceText = c.text;
                distributeWords(c);
                list.add(c);
            }
        }
        return list;
    }

    public static void distributeWords(Cue c) {
        c.words.clear();
        String src = (c.text != null && !c.text.trim().isEmpty()) ? c.text.trim()
                : (c.voiceText != null ? c.voiceText.trim() : "");
        if (src.isEmpty()) return;
        String[] parts = src.split("\\s+");
        int totalChars = 0;
        for (String p : parts) totalChars += Math.max(1, p.length());
        long cur = c.start;
        long span = Math.max(300, c.end - c.start);
        for (int i = 0; i < parts.length; i++) {
            String w = parts[i];
            long wDur = (i == parts.length - 1)
                    ? (c.end - cur)
                    : Math.max(80, span * Math.max(1, w.length()) / Math.max(1, totalChars));
            long wEnd = Math.min(c.end, cur + wDur);
            if (i == parts.length - 1) wEnd = c.end;
            c.words.add(new Word(w, cur, Math.max(cur + 60, wEnd)));
            cur = wEnd;
        }
    }

    private static long toMs(String h, String m, String s, String ms) {
        return Long.parseLong(h) * 3600000L
                + Long.parseLong(m) * 60000L
                + Long.parseLong(s) * 1000L
                + Long.parseLong(ms);
    }
}
