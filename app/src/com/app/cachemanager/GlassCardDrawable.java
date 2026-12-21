package com.app.cachemanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Rounded "glass" surface with a soft gradient fill and a gradient hairline stroke. */
final class GlassCardDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final float strokeWidth;
    private final int fillColor;
    private final int strokeStart;
    private final int strokeEnd;
    private Shader fillShader;
    private Shader strokeShader;

    GlassCardDrawable(Context c, float radiusDp, int fillColor, int strokeStart, int strokeEnd, float strokeDp) {
        float d = c.getResources().getDisplayMetrics().density;
        this.radius = radiusDp * d;
        this.strokeWidth = Math.max(1f, strokeDp * d);
        this.fillColor = fillColor;
        this.strokeStart = strokeStart;
        this.strokeEnd = strokeEnd;
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(this.strokeWidth);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        float top = bounds.top;
        float bottom = bounds.bottom;
        int topColor = lighten(fillColor, 0.10f);
        int bottomColor = darken(fillColor, 0.10f);
        fillShader = new LinearGradient(0, top, 0, bottom,
                new int[]{topColor, fillColor, bottomColor}, null, Shader.TileMode.CLAMP);
        strokeShader = new LinearGradient(bounds.left, top, bounds.right, bottom,
                new int[]{strokeStart, strokeEnd}, null, Shader.TileMode.CLAMP);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        float inset = strokeWidth / 2f;
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
        fill.setShader(fillShader);
        canvas.drawRoundRect(rect, radius, radius, fill);
        stroke.setShader(strokeShader);
        canvas.drawRoundRect(rect, radius, radius, stroke);
    }

    @Override
    public void getOutline(Outline outline) {
        Rect b = getBounds();
        outline.setRoundRect(b.left, b.top, b.right, b.bottom, radius);
    }

    @Override
    public void setAlpha(int alpha) {
        fill.setAlpha(alpha);
        stroke.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        fill.setColorFilter(colorFilter);
        stroke.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    private static int lighten(int color, float amount) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) + 255 * amount));
        int g = Math.min(255, (int) (((color >> 8) & 0xFF) + 255 * amount));
        int b = Math.min(255, (int) ((color & 0xFF) + 255 * amount));
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int darken(int color, float amount) {
        int r = Math.max(0, (int) (((color >> 16) & 0xFF) - 255 * amount));
        int g = Math.max(0, (int) (((color >> 8) & 0xFF) - 255 * amount));
        int b = Math.max(0, (int) ((color & 0xFF) - 255 * amount));
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }
}
