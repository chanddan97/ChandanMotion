package com.chandanmotion.studio.model;

import java.util.ArrayList;
import java.util.List;

/** 22 built-in studio looks & motion templates. */
public class Tpls {
    private static final List<Tpl> ALL = new ArrayList<>();

    static {
        ALL.add(new Tpl("auto", "Auto (Claude ঠিক করবে)", "AI", 0xFF0B1020, 0xFF141D35, 0xFFF5B731, 0xFFFFFFFF, 0xFFF5B731, 0xFF0B1020, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("islamic-night-gold", "Islamic Night Gold", "Islamic", 0xFF071A17, 0xFF0D2E27, 0xFFF5C451, 0xFFF7FAFC, 0xFFF5C451, 0xFF071A17, "NotoSerifBengali.ttf"));
        ALL.add(new Tpl("red-poster", "Red Poster", "Bold", 0xFF1C090D, 0xFF3E0B14, 0xFFFF3B5C, 0xFFFFFFFF, 0xFFFF3B5C, 0xFFFFFFFF, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("spark-dark", "Spark Dark", "Product", 0xFF090D16, 0xFF141A29, 0xFF22D3EE, 0xFFF8FAFC, 0xFF22D3EE, 0xFF090D16, "AnekBangla-Bold.ttf"));
        ALL.add(new Tpl("hormozi", "Hormozi Viral", "Viral", 0xFF0B0B10, 0xFF181822, 0xFFFACC15, 0xFFFFFFFF, 0xFFFACC15, 0xFF0B0B10, "BalooDa2-Bold.ttf"));
        ALL.add(new Tpl("editorial", "Editorial Clean", "Pro", 0xFF11151E, 0xFF1C2333, 0xFFE11D48, 0xFFF8FAFC, 0xFFE11D48, 0xFFFFFFFF, "NotoSansBengali.ttf"));
        ALL.add(new Tpl("neon", "Cyber Neon", "3D", 0xFF060714, 0xFF130B2E, 0xFF00F5D4, 0xFFF0FDFA, 0xFF9B5DE5, 0xFFFFFFFF, "AnekBangla-Bold.ttf"));
        ALL.add(new Tpl("gold", "Golden Hour", "Luxury", 0xFF18120B, 0xFF2C2010, 0xFFF59E0B, 0xFFFFFBEB, 0xFFF59E0B, 0xFF18120B, "BalooDa2-Bold.ttf"));
        ALL.add(new Tpl("ocean", "Deep Ocean", "Tech", 0xFF041526, 0xFF0A2E4D, 0xFF38BDF8, 0xFFF0F9FF, 0xFF38BDF8, 0xFF041526, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("bento-grid", "Bento Grid", "Product", 0xFF0C1018, 0xFF171E2C, 0xFF818CF8, 0xFFFFFFFF, 0xFF818CF8, 0xFF0C1018, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("midnight", "Midnight Violet", "Pro", 0xFF0C081B, 0xFF1C133D, 0xFFA78BFA, 0xFFF5F3FF, 0xFFA78BFA, 0xFF0C081B, "NotoSansBengali.ttf"));
        ALL.add(new Tpl("sunset", "Sunset Glow", "Warm", 0xFF240B1A, 0xFF421420, 0xFFFB7185, 0xFFFFF1F2, 0xFFF97316, 0xFFFFFFFF, "Galada-Regular.ttf"));
        ALL.add(new Tpl("forest", "Emerald Forest", "Calm", 0xFF061B14, 0xFF0D3326, 0xFF10B981, 0xFFECFDF5, 0xFF10B981, 0xFF061B14, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("fire", "Fire Punch", "Viral", 0xFF1C0906, 0xFF3A1108, 0xFFF97316, 0xFFFFF7ED, 0xFFEF4444, 0xFFFFFFFF, "BalooDa2-Bold.ttf"));
        ALL.add(new Tpl("mint", "Fresh Mint", "Clean", 0xFF071B1E, 0xFF0E3236, 0xFF2DD4BF, 0xFFF0FDFA, 0xFF2DD4BF, 0xFF071B1E, "HindSiliguri-Bold.ttf"));
        ALL.add(new Tpl("mono", "Studio Mono", "Minimal", 0xFF0A0A0C, 0xFF1C1C21, 0xFFE4E4E7, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF0A0A0C, "JetBrainsMono-Regular.ttf"));
        ALL.add(new Tpl("sakura", "Sakura Bloom", "Story", 0xFF220D19, 0xFF3A162B, 0xFFF472B6, 0xFFFDF2F8, 0xFFF472B6, 0xFF220D19, "Galada-Regular.ttf"));
        ALL.add(new Tpl("candy", "Candy Pop", "Fun", 0xFF170B2B, 0xFF2D144F, 0xFFE879F9, 0xFFFFFFFF, 0xFF38BDF8, 0xFF090D16, "BalooDa2-Bold.ttf"));
        ALL.add(new Tpl("steel", "Steel Matrix", "Coder", 0xFF0D1117, 0xFF161B22, 0xFF58A6FF, 0xFFE6EDF3, 0xFF238636, 0xFFFFFFFF, "JetBrainsMono-Regular.ttf"));
        ALL.add(new Tpl("retro", "Retro Cocktail", "Retro", 0xFF1F1612, 0xFF36251D, 0xFFFBBF24, 0xFFFEF3C7, 0xFFFB7185, 0xFFFFFFFF, "Galada-Regular.ttf"));
        ALL.add(new Tpl("cosmic", "Cosmic Space", "3D", 0xFF050816, 0xFF12183B, 0xFFC084FC, 0xFFF8FAFC, 0xFF38BDF8, 0xFF050816, "AnekBangla-Bold.ttf"));
        ALL.add(new Tpl("royal", "Royal Blue", "Brand", 0xFF09122C, 0xFF132454, 0xFFF5B731, 0xFFFFFFFF, 0xFFF5B731, 0xFF09122C, "NotoSerifBengali.ttf"));
    }

    public static List<Tpl> all() {
        return ALL;
    }

    public static Tpl byId(String id) {
        if (id != null) {
            for (Tpl t : ALL) {
                if (t.id.equalsIgnoreCase(id)) return t;
            }
        }
        return ALL.get(0);
    }
}
