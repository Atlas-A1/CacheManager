package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Horizontal storage usage bar: cache (gold), other used (indigo), free (track). */
final class StorageBar extends View {
    private long cache, usedOther, free;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    StorageBar(Context c) {
        super(c);
    }

    void setData(long cache, long usedOther, long free) {
        this.cache = Math.max(0, cache);
        this.usedOther = Math.max(0, usedOther);
        this.free = Math.max(0, free);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = Ui.dp(getContext(), 10);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;
        p.setShader(null);
        p.setColor(0xFF16233A);
        canvas.drawRoundRect(0, 0, w, h, r, r, p);
        long total = cache + usedOther + free;
        if (total <= 0) return;
        rect.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        float wc = w * (cache / (float) total);
        float wu = w * (usedOther / (float) total);
        if (cache > 0 && wc < 4f) wc = 4f;
        if (usedOther > 0 && wu < 3f) wu = 3f;
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        if (rtl) {
            float x = w;
            p.setShader(new LinearGradient(x - Math.max(1f, wc), 0, x, 0,
                    new int[]{0xFFFFE08A, Ui.GOLD, Ui.GOLD_DARK}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(x - wc, 0, x, h, p);
            x -= wc;
            p.setShader(new LinearGradient(x - wu, 0, x, 0,
                    new int[]{Ui.ACCENT, Ui.ACCENT2}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(Math.max(0, x - wu), 0, x, h, p);
        } else {
            float x = 0f;
            p.setShader(new LinearGradient(0, 0, Math.max(1f, wc), 0,
                    new int[]{Ui.GOLD_DARK, Ui.GOLD, 0xFFFFE08A}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(x, 0, x + wc, h, p);
            x += wc;
            p.setShader(new LinearGradient(x, 0, x + wu, 0,
                    new int[]{Ui.ACCENT2, Ui.ACCENT}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(x, 0, Math.min(w, x + wu), h, p);
        }
        p.setShader(null);
        canvas.restore();
    }
}
