package com.chandanmotion.studio.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive visual element inside a scene (text, mockup, image, pillgrow,
 * circle, rect, line, cursor, mosque, crescent, star, codeblock, arabesque).
 * Coordinates x, y, w, h are normalized 0..1 relative to canvas width/height.
 */
public class Element {
    public String id = "";
    public String type = "text"; // text, image, mockup, photoframe, circle, rect, pillgrow, line, cursor, mosque, crescent, star, codeblock
    public String src = "";       // img1, img2, etc. or local file path
    public String text = "";
    public float x = 0.5f;
    public float y = 0.5f;
    public float w = 0.36f;
    public float h = 0.36f;
    public float size = 0.045f;   // normalized font height
    public float scale = 1.0f;
    public float alpha = 1.0f;
    public float rot = 0f;
    public float panX = 0.5f;     // inner image pan 0..1
    public float panY = 0.5f;     // inner image pan 0..1
    public int color = 0xFFFFFFFF;
    public int bgColor = 0x00000000;
    public int borderColor = 0x00000000;
    public String font = "";
    public boolean locked = false;
    public boolean visible = true;
    public final List<Keyframe> keys = new ArrayList<>();

    public Element() {}

    public Element(String id, String type) {
        this.id = id;
        this.type = type;
    }
}
