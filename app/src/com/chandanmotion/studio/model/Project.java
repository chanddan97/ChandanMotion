package com.chandanmotion.studio.model;

import java.util.ArrayList;
import java.util.List;

/** Full project document saved locally and rendered/exported by ChandanMotion. */
public class Project {
    public static class MediaItem {
        public String id = "img1";
        public String path = "";
        public int width = 1080;
        public int height = 1920;

        public MediaItem() {}

        public MediaItem(String id, String path, int width, int height) {
            this.id = id;
            this.path = path;
            this.width = width;
            this.height = height;
        }
    }

    public String id = "";
    public String name = "নতুন প্রজেক্ট";
    public long createdMs;
    public long updatedMs;

    public int w = 720;
    public int h = 1280;
    public int fps = 30;
    public String aspect = "9:16";

    public String templateId = "auto";
    public String language = "বাংলা + English";
    public String promptText = "";
    public String durationPref = "Auto";
    public boolean planFirst = true;

    public String subStyle = "wordbox"; // wordbox, popword, karaoke, glowkaraoke, boldviral, yellowbar, bubble, neon, outline, typewriter, clean
    public String subPos = "bottom";    // bottom, upper, center
    public float subOpacity = 0.85f;
    public String fontName = "HindSiliguri-Bold.ttf";
    public float fontScale = 1.0f;
    public int accentColor = 0xFFF5B731;
    public int bgColor = 0xFF0B1020;

    public boolean motion = true;
    public boolean sfx = true;
    public boolean particles = true;
    public boolean emojis = true;
    public boolean voiceLater = true;
    public String voiceMode = "ai"; // ai, self
    public boolean showSubtitle = true;
    public boolean showLogo = false;
    public String logoPath = "";
    public String watermark = "ChandanMotion";

    public String audioPath = "";
    public String bgmName = "none"; // none, nasheed_ambient.m4a, cinematic_epic.m4a, lofi_chill.m4a, tech_coder.m4a, inspirational_piano.m4a
    public float bgmVolume = 0.28f;
    public float voiceVolume = 1.0f;
    public long audioTrimStartMs = 0;
    public long audioTrimEndMs = 0;
    public String hyperHtml = "";
    public String pythonCode = "";
    public String fxOverlay = "none"; // none, rain, snow, bokeh, vignette
    public String srtText = "";
    public String planJson = "";
    public String rawJson = "";

    public final List<MediaItem> media = new ArrayList<>();
    public final List<Cue> cues = new ArrayList<>();

    public long endMs() {
        long max = 0;
        for (Cue c : cues) {
            if (c.end > max) max = c.end;
        }
        return Math.max(max, 2000);
    }

    public String findMediaPath(String idOrPath) {
        if (idOrPath == null || idOrPath.isEmpty()) return "";
        for (MediaItem m : media) {
            if (m.id.equalsIgnoreCase(idOrPath)) return m.path;
        }
        return idOrPath;
    }
}
