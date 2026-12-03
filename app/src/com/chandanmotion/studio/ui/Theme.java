package com.chandanmotion.studio.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;

/** Unified Coder & Motion Studio theme tokens and drawable helpers. */
public class Theme {
    public static final int BG = 0xFF080B12;
    public static final int SURFACE = 0xFF101522;
    public static final int CARD = 0xFF161E31;
    public static final int CARD_ALT = 0xFF1C263D;
    public static final int BORDER = 0xFF283552;

    public static final int GOLD = 0xFFF5B731;
    public static final int GOLD_DARK = 0xFFD99414;
    public static final int CYAN = 0xFF22D3EE;
    public static final int VIOLET = 0xFFA78BFA;
    public static final int EMERALD = 0xFF10B981;
    public static final int ROSE = 0xFFF43F5E;

    public static final int TEXT = 0xFFF3F6FC;
    public static final int TEXT_DIM = 0xFF94A3B8;
    public static final int TEXT_DARK = 0xFF080B12;

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static GradientDrawable cardBg(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }

    public static GradientDrawable gradBtn(Context c, int c1, int c2, float radiusDp) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static void pad(View v, Context c, float l, float t, float r, float b) {
        v.setPadding(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
    }
}
