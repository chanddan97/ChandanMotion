package com.chandanmotion.studio.render;

import android.content.Context;
import android.graphics.Typeface;

import java.util.HashMap;
import java.util.Map;

/** Loads and caches bundled Bangla & Coder Typefaces from assets/fonts/. */
public class FontManager {
    public static final String[] FONTS = {
            "HindSiliguri-Bold.ttf",
            "HindSiliguri-Regular.ttf",
            "BalooDa2-Bold.ttf",
            "AnekBangla-Bold.ttf",
            "Galada-Regular.ttf",
            "Atma-Bold.ttf",
            "Mina-Bold.ttf",
            "TiroBangla-Regular.ttf",
            "NotoSansBengali.ttf",
            "NotoSerifBengali.ttf",
            "JetBrainsMono-Regular.ttf"
    };

    public static final String[] LABELS = {
            "Hind Siliguri Bold",
            "Hind Siliguri Regular",
            "Baloo Da 2 Bold",
            "Anek Bangla Bold",
            "Galada Stylish",
            "Atma Cartoon Bold",
            "Mina Modern Bold",
            "Tiro Bangla Classic",
            "Noto Sans Bengali",
            "Noto Serif Bengali",
            "JetBrains Mono (Code)"
    };

    private static final Map<String, Typeface> CACHE = new HashMap<>();

    public static Typeface get(Context ctx, String name) {
        String key = (name == null || name.trim().isEmpty()) ? FONTS[0] : name.trim();
        Typeface tf = CACHE.get(key);
        if (tf != null) return tf;
        if (ctx != null) {
            try {
                tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/" + key);
                CACHE.put(key, tf);
                return tf;
            } catch (Throwable ignored) {}
            try {
                tf = Typeface.createFromAsset(ctx.getAssets(), "fonts/" + FONTS[0]);
                CACHE.put(key, tf);
                return tf;
            } catch (Throwable ignored) {}
        }
        return Typeface.DEFAULT_BOLD;
    }
}
