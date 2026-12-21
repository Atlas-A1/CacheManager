package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Deep midnight background with two soft aurora glows, a fine dot grid and a bottom vignette. */
final class AuroraDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private Shader base;
    private Shader glowCyan;
    private Shader glowIndigo;
    private Shader vignette;

    AuroraDrawable(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onBoundsChange(Rect b) {
        super.onBoundsChange(b);
        float w = Math.max(1, b.width());
        float h = Math.max(1, b.height());
        base = new LinearGradient(0, b.top, 0, b.bottom,
                new int[]{0xFF08111F, 0xFF060A12, 0xFF04070D}, null, Shader.TileMode.CLAMP);
        glowCyan = new RadialGradient(b.left + w * 0.78f, b.top - h * 0.02f, w * 0.78f,
                new int[]{0x3322D3EE, 0x141A8CFF, 0x00000000},
                new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP);
        glowIndigo = new RadialGradient(b.left + w * 0.08f, b.top + h * 0.16f, w * 0.72f,
                new int[]{0x2A818CF8, 0x101A8CFF, 0x00000000},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
        vignette = new LinearGradient(0, b.bottom - h * 0.34f, 0, b.bottom,
                new int[]{0x00000000, 0x88000000}, null, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(base);
        canvas.drawRect(b, paint);
        paint.setShader(glowCyan);
        canvas.drawRect(b, paint);
        paint.setShader(glowIndigo);
        canvas.drawRect(b, paint);

        // Fine dot grid, deliberately very subtle.
        paint.setShader(null);
        paint.setColor(0x0AFFFFFF);
        float step = 27f * density;
        float r = Math.max(1f, 0.65f * density);
        float startX = b.left + 14f * density;
        float startY = b.top + 14f * density;
        for (float y = startY; y < b.bottom; y += step) {
            for (float x = startX; x < b.right; x += step) {
                canvas.drawCircle(x, y, r, paint);
            }
        }

        paint.setShader(vignette);
        canvas.drawRect(b, paint);
        paint.setShader(null);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
