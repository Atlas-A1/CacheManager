package com.app.cachemanager;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.TextView;

final class Ui {
    static final int BG = 0xFF060A12;
    static final int BG2 = 0xFF07101E;
    static final int CARD = 0xFF0E1626;
    static final int CARD2 = 0xFF121D30;
    static final int CARD3 = 0xFF17243A;
    static final int BORDER = 0xFF22304A;
    static final int BORDER_SOFT = 0x332A3B55;
    static final int TEXT = 0xFFF8FAFC;
    static final int MUTED = 0xFF8FA0B8;
    static final int ACCENT = 0xFF22D3EE;
    static final int ACCENT2 = 0xFF818CF8;
    static final int GOLD = 0xFFFBBF24;
    static final int GOLD_DARK = 0xFFF59E0B;
    static final int GREEN = 0xFF34D399;
    static final int RED = 0xFFFB7185;
    static final int BLUE = 0xFF60A5FA;
    static final int RED_BTN = 0xFFE11D48;
    static final int RED_BTN_DARK = 0xFF9F1239;
    static final int GREEN_BG = 0xFF0C2A22;
    static final int GREEN_BORDER = 0x6634D399;
    static final int RED_BG = 0xFF2A1219;
    static final int RED_BORDER = 0x66FB7185;
    static final int GOLD_BG = 0xFF2A2210;
    static final int ACCENT_BG = 0xFF102A38;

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

    /** Default glass card: midnight surface with a soft blue hairline. */
    static Drawable glass(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, CARD, 0x662F4466, 0x221E2B40, 1f);
    }

    /** Slightly brighter card used for nested rows. */
    static Drawable glassSoft(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, CARD2, 0x442F4466, 0x181E2B40, 1f);
    }

    /** Cyan/indigo bordered card for selected or highlighted content. */
    static Drawable glassAccent(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, ACCENT_BG, 0xCC22D3EE, 0xAA818CF8, 1.2f);
    }

    static Drawable glassSelected(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, 0xFF102033, 0xCC22D3EE, 0xAA818CF8, 1.3f);
    }

    static Drawable glassDanger(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, RED_BG, 0x99FB7185, 0x55E11D48, 1.1f);
    }

    static Drawable glassSuccess(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, GREEN_BG, 0x9934D399, 0x5534D399, 1.1f);
    }

    static Drawable glassGold(Context c, float radiusDp) {
        return new GlassCardDrawable(c, radiusDp, GOLD_BG, 0x99FBBF24, 0x55F59E0B, 1.1f);
    }

    static Drawable pill(Context c, int fill, int stroke) {
        return new GlassCardDrawable(c, 999f, fill, stroke, stroke, 1f);
    }

    static TextView text(Context c, String s, float sizeSp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        else tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        tv.setLineSpacing(0f, 1.15f);
        tv.setIncludeFontPadding(false);
        return tv;
    }

    /** Large display number with a light, premium feel. */
    static TextView display(Context c, String s, float sizeSp, int color) {
        TextView tv = text(c, s, sizeSp, color, false);
        tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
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

    static ImageView iconButton(Context c, int resId, int tint, int sizeDp, int radiusDp) {
        ImageView iv = new ImageView(c);
        iv.setImageResource(resId);
        iv.setColorFilter(tint);
        iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        int size = dp(c, sizeDp);
        int pad = dp(c, 10);
        iv.setPadding(pad, pad, pad, pad);
        iv.setBackground(new GlassCardDrawable(c, radiusDp, CARD2, 0x55324766, 0x221E2B40, 1f));
        iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(size, size));
        return iv;
    }

    static void tintCompound(TextView tv, int resId, int color) {
        tv.setCompoundDrawablesRelativeWithIntrinsicBounds(resId, 0, 0, 0);
        tv.setCompoundDrawablePadding(dp(tv.getContext(), 8));
        tv.setCompoundDrawableTintList(ColorStateList.valueOf(color));
    }
}
