package com.app.cachemanager;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Loads app icons in the background, downscaled and cached as small bitmaps. */
final class IconLoader {
    private static final int MAX_ICON_BYTES = 14 * 1024 * 1024;
    private static final int MAX_PLACEHOLDERS = 128;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static LruCache<String, Bitmap> cache;
    private static LruCache<String, Bitmap> placeholders;
    private static final Set<String> pending = Collections.synchronizedSet(new HashSet<String>());
    private static final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<Runnable>();

    private IconLoader() {
    }

    private static synchronized void ensureCaches() {
        if (cache == null) {
            cache = new LruCache<String, Bitmap>(MAX_ICON_BYTES) {
                @Override
                protected int sizeOf(String key, Bitmap value) {
                    return value.getByteCount();
                }
            };
        }
        if (placeholders == null) {
            placeholders = new LruCache<String, Bitmap>(MAX_PLACEHOLDERS);
        }
    }

    static Bitmap peek(String pkg) {
        synchronized (IconLoader.class) {
            ensureCaches();
            return cache.get(pkg);
        }
    }

    static void addListener(Runnable r) {
        if (r != null) listeners.addIfAbsent(r);
    }

    static void removeListener(Runnable r) {
        if (r != null) listeners.remove(r);
    }

    static void request(final Context ctx, final String pkg, final String label) {
        if (peek(pkg) != null) return;
        synchronized (pending) {
            if (!pending.add(pkg)) return;
        }
        final Context app = ctx.getApplicationContext();
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap bmp = null;
                int px = iconPx(app);
                try {
                    Drawable d = app.getPackageManager().getApplicationIcon(pkg);
                    bmp = render(d, px);
                } catch (Throwable ignored) {
                }
                if (bmp == null) {
                    try {
                        bmp = letter(pkg, label, px);
                    } catch (Throwable ignored) {
                    }
                }
                synchronized (IconLoader.class) {
                    ensureCaches();
                    if (bmp != null) cache.put(pkg, bmp);
                }
                synchronized (pending) {
                    pending.remove(pkg);
                }
                final boolean ok = bmp != null;
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!ok) return;
                        for (Runnable l : listeners) l.run();
                    }
                });
            }
        });
    }

    static Bitmap placeholder(Context ctx, String pkg, String label) {
        synchronized (IconLoader.class) {
            ensureCaches();
            Bitmap cached = placeholders.get(pkg);
            if (cached != null) return cached;
            Bitmap b = letter(pkg, label, iconPx(ctx));
            if (b != null) placeholders.put(pkg, b);
            return b;
        }
    }

    private static int iconPx(Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int px = Math.round(46 * d);
        if (px < 96) px = 96;
        if (px > 180) px = 180;
        return px;
    }

    private static Bitmap render(Drawable d, int px) {
        if (d == null) return null;
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Path clip = new Path();
        float r = px * 0.24f;
        clip.addRoundRect(new RectF(0, 0, px, px), r, r, Path.Direction.CW);
        c.clipPath(clip);
        d.setBounds(0, 0, px, px);
        d.draw(c);
        return bmp;
    }

    private static Bitmap letter(String pkg, String label, int px) {
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Path clip = new Path();
        float r = px * 0.24f;
        clip.addRoundRect(new RectF(0, 0, px, px), r, r, Path.Direction.CW);
        c.clipPath(clip);
        int[] palette = {0xFF16324A, 0xFF1E2A4A, 0xFF24304F, 0xFF2A2450, 0xFF123A3A, 0xFF3A2430, 0xFF1B3A4A};
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(palette[(pkg.hashCode() & 0x7FFFFFFF) % palette.length]);
        c.drawRect(0, 0, px, px, bg);
        String ch = "?";
        if (label != null) {
            String t = label.trim();
            if (!t.isEmpty()) {
                try {
                    ch = new String(Character.toChars(t.codePointAt(0))).toUpperCase();
                } catch (Throwable ignored) {
                }
            }
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Ui.GOLD);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(px * 0.46f);
        Paint.FontMetrics fm = tp.getFontMetrics();
        float y = px / 2f - (fm.ascent + fm.descent) / 2f;
        c.drawText(ch, px / 2f, y, tp);
        return bmp;
    }
}
