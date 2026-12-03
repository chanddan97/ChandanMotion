package com.chandanmotion.studio.model;

/** Single timed word inside a subtitle cue. */
public class Word {
    public String t = "";
    public long s;
    public long e;

    public Word() {}

    public Word(String t, long s, long e) {
        this.t = t;
        this.s = s;
        this.e = e;
    }
}
