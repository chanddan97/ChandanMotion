package com.chandanmotion.studio.model;

/** Keyframe for animating an Element over scene-relative time t (seconds). */
public class Keyframe {
    public float t = 0f;
    public float x = Float.NaN;
    public float y = Float.NaN;
    public float scale = Float.NaN;
    public float alpha = Float.NaN;
    public float rot = Float.NaN;
    public float w = Float.NaN;
    public float h = Float.NaN;
    public float panX = Float.NaN;
    public float panY = Float.NaN;
    public String ease = "out"; // linear, in, out, inout, bounce
}
