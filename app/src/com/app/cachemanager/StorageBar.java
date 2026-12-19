package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Horizontal storage usage bar: cache (gold), other used (gray), free (dark). */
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
        int h = Ui.dp(getContext(), 12);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float r = h / 2f;
        p.setColor(0xFF223047);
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
        float x = 0f;
        p.setColor(Ui.GOLD);
        canvas.drawRect(x, 0, x + wc, h, p);
        x += wc;
        p.setColor(0xFF3E5C8A);
        canvas.drawRect(x, 0, Math.min(w, x + wu), h, p);
        canvas.restore();
    }
}
