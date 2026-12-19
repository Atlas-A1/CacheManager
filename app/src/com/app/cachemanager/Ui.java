package com.app.cachemanager;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFF0B1220;
    static final int CARD = 0xFF141C2B;
    static final int CARD2 = 0xFF1E293B;
    static final int BORDER = 0xFF2B3A52;
    static final int TEXT = 0xFFF1F5F9;
    static final int MUTED = 0xFF94A3B8;
    static final int GOLD = 0xFFF5B942;
    static final int GREEN = 0xFF34D399;
    static final int RED = 0xFFF87171;
    static final int BLUE = 0xFF60A5FA;
    static final int RED_BTN = 0xFFE14B4B;
    static final int RED_BTN_DARK = 0xFFB93636;
    static final int GREEN_BG = 0xFF0F2E26;
    static final int GREEN_BORDER = 0xFF1F6B4A;
    static final int RED_BG = 0xFF301C1E;
    static final int RED_BORDER = 0xFF7F3B3F;
    static final int GOLD_BG = 0xFF2E2716;

    private Ui() {
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static GradientDrawable roundStroke(int color, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable d = round(color, radiusPx);
        d.setStroke(Math.max(1, strokePx), strokeColor);
        return d;
    }

    static GradientDrawable gradientRound(int colorA, int colorB, float radiusPx) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{colorA, colorB});
        d.setShape(GradientDrawable.RECTANGLE);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLineSpacing(0f, 1.15f);
        return tv;
    }

    static TextView button(Context c, String s, float sizeSp, int textColor, int bg, int strokeColor) {
        TextView tv = text(c, s, sizeSp, textColor, true);
        tv.setGravity(Gravity.CENTER);
        int ph = dp(c, 14);
        int pv = dp(c, 10);
        tv.setPadding(ph, pv, ph, pv);
        tv.setBackground(roundStroke(bg, dp(c, 14), strokeColor, 1));
        return tv;
    }
}
