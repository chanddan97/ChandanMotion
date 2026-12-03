package com.chandanmotion.studio.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Single video scene/cue. Supports both classic word-timed captions and
 * rich multi-element motion scenes (mockups, texts, pills, shapes, camera).
 */
public class Cue {
    public String id = "";
    public String name = "";
    public long start;
    public long end;
    public String text = "";
    public String voiceText = "";
    public String transition = "zoom"; // zoom, punch, slide, shake, rotate, iris, blur, fade, none
    public String emphasis = "bounce"; // bounce, tilt, glitch, glow, type, pop
    public String emoji = "";
    public String sfx = "whoosh";
    public String imagePath = "";
    public float camZoom = 1.0f;
    public float camX = 0.5f;
    public float camY = 0.5f;
    public final List<Word> words = new ArrayList<>();
    public final List<Element> elements = new ArrayList<>();

    public long durMs() {
        return Math.max(400, end - start);
    }
}
