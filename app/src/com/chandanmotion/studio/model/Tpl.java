package com.chandanmotion.studio.model;

/** Visual theme/template preset for scenes, backgrounds, badges, and subtitles. */
public class Tpl {
    public final String id;
    public final String name;
    public final String tag;
    public final int bgTop;
    public final int bgBot;
    public final int accent;
    public final int text;
    public final int badgeBg;
    public final int badgeFg;
    public final String defaultFont;

    public Tpl(String id, String name, String tag, int bgTop, int bgBot, int accent, int text,
               int badgeBg, int badgeFg, String defaultFont) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.bgTop = bgTop;
        this.bgBot = bgBot;
        this.accent = accent;
        this.text = text;
        this.badgeBg = badgeBg;
        this.badgeFg = badgeFg;
        this.defaultFont = defaultFont;
    }
}
