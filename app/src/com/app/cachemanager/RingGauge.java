package com.app.cachemanager;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Circular storage gauge: indigo arc = used storage, gold arc = cache share. */
final class RingGauge extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ticks = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final Matrix matrix = new Matrix();
    private final float density;
    private float usedFraction;
    private float cacheFraction;
    private float progress;
    private float strokeW;
    private ValueAnimator animator;
    private SweepGradient usedShader;
    private SweepGradient cacheShader;

    RingGauge(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        strokeW = 13f * density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(strokeW);
        track.setColor(0xFF17243A);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(strokeW);
        arc.setStrokeCap(Paint.Cap.ROUND);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(strokeW * 1.6f);
        glow.setStrokeCap(Paint.Cap.ROUND);
        ticks.setStyle(Paint.Style.STROKE);
        ticks.setStrokeWidth(1.2f * density);
        ticks.setColor(0x332A3B55);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    void setData(long cache, long usedOther, long free) {
        long total = Math.max(0, cache) + Math.max(0, usedOther) + Math.max(0, free);
        if (total <= 0) {
            usedFraction = 0f;
            cacheFraction = 0f;
        } else {
            usedFraction = (Math.max(0, cache) + Math.max(0, usedOther)) / (float) total;
            cacheFraction = Math.max(0, cache) / (float) total;
        }
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(760L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                progress = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int size = Math.round(176f * density);
        int w = resolveSize(size, widthSpec);
        int h = resolveSize(size, heightSpec);
        int s = Math.min(w, h);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        strokeW = Math.max(8f * density, Math.min(13f * density, Math.min(w, h) * 0.085f));
        track.setStrokeWidth(strokeW);
        arc.setStrokeWidth(strokeW);
        glow.setStrokeWidth(strokeW * 1.6f);
        ticks.setStrokeWidth(Math.max(1f * density, strokeW * 0.09f));
        float cx = w / 2f;
        float cy = h / 2f;
        usedShader = new SweepGradient(cx, cy,
                new int[]{Ui.ACCENT, Ui.ACCENT2, 0xFF38BDF8, Ui.ACCENT},
                new float[]{0f, 0.45f, 0.75f, 1f});
        matrix.setRotate(-90f, cx, cy);
        usedShader.setLocalMatrix(matrix);
        cacheShader = new SweepGradient(cx, cy,
                new int[]{Ui.GOLD, Ui.GOLD_DARK, Ui.GOLD},
                new float[]{0f, 0.55f, 1f});
        cacheShader.setLocalMatrix(matrix);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float cx = w / 2f;
        float cy = h / 2f;
        float stroke = strokeW;
        float radius = Math.min(cx, cy) - 10f * density - stroke / 2f;
        if (radius <= 0) return;
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);

        // Outer tick ring.
        float outer = radius + stroke / 2f + 4f * density;
        for (int i = 0; i < 60; i++) {
            double a = Math.toRadians(i * 6 - 90);
            float len = (i % 5 == 0) ? 3.8f * density : 1.9f * density;
            float x1 = cx + (float) Math.cos(a) * outer;
            float y1 = cy + (float) Math.sin(a) * outer;
            float x2 = cx + (float) Math.cos(a) * (outer + len);
            float y2 = cy + (float) Math.sin(a) * (outer + len);
            canvas.drawLine(x1, y1, x2, y2, ticks);
        }

        canvas.drawArc(oval, 0f, 360f, false, track);

        float sweep = 360f * usedFraction * progress;
        if (sweep > 0.1f) {
            glow.setShader(null);
            glow.setColor(0x3322D3EE);
            canvas.drawArc(oval, -90f, sweep, false, glow);
            arc.setShader(usedShader);
            canvas.drawArc(oval, -90f, sweep, false, arc);
        }

        float cacheSweep = 360f * cacheFraction * progress;
        if (cacheSweep > 0.05f) {
            float shown = Math.max(cacheSweep, 1.2f);
            glow.setShader(null);
            glow.setColor(0x33FBBF24);
            canvas.drawArc(oval, -90f, shown, false, glow);
            arc.setShader(cacheShader);
            canvas.drawArc(oval, -90f, shown, false, arc);
        }
        arc.setShader(null);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
