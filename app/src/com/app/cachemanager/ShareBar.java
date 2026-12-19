package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Very thin per-row share indicator. */
final class ShareBar extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private float share;

    ShareBar(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
    }

    void setShare(float value) {
        share = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int h = Math.max(2, Math.round(2.2f * density));
        setMeasuredDimension(resolveSize(0, widthSpec), resolveSize(h, heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;
        paint.setShader(null);
        paint.setColor(0xFF16233A);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, r, r, paint);
        if (share <= 0f) return;
        float fw = Math.max(h, w * share);
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float left = rtl ? Math.max(0, w - fw) : 0;
        float right = rtl ? w : Math.min(w, fw);
        paint.setShader(new LinearGradient(left, 0, right, 0,
                rtl ? new int[]{0xFFFFE08A, Ui.GOLD, Ui.GOLD_DARK}
                        : new int[]{Ui.GOLD_DARK, Ui.GOLD, 0xFFFFE08A},
                null, Shader.TileMode.CLAMP));
        rect.set(left, 0, right, h);
        canvas.drawRoundRect(rect, r, r, paint);
        paint.setShader(null);
    }
}
