package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Compact storage-stack brand mark: a glass tile with three layered disks. */
final class LogoView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tile = new RectF();
    private final RectF disk = new RectF();
    private final float density;

    LogoView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.4f * density);
        dot.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int size = Math.round(36f * density);
        setMeasuredDimension(resolveSize(size, widthSpec), resolveSize(size, heightSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float inset = 1.5f * density;
        tile.set(inset, inset, w - inset, h - inset);
        fill.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFF13243A, 0xFF0B1422}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tile, 10f * density, 10f * density, fill);
        stroke.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xAA22D3EE, 0xAA818CF8}, null, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tile, 10f * density, 10f * density, stroke);

        float cx = w / 2f;
        float diskW = 15f * density;
        float diskH = 4.2f * density;
        for (int i = 0; i < 3; i++) {
            float cy = h * 0.34f + i * 5.2f * density;
            disk.set(cx - diskW / 2f, cy - diskH / 2f, cx + diskW / 2f, cy + diskH / 2f);
            if (i == 2) {
                fill.setShader(null);
                fill.setColor(0x22FBBF24);
                canvas.drawOval(disk, fill);
            }
            canvas.drawOval(disk, stroke);
        }

        dot.setColor(Ui.GOLD);
        canvas.drawCircle(w * 0.76f, h * 0.26f, 1.9f * density, dot);
        stroke.setShader(null);
        fill.setShader(null);
    }
}
