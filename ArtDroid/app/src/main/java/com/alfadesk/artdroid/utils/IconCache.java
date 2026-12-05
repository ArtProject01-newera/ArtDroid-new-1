package com.alfadesk.artdroid.utils;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.LruCache;

import java.io.InputStream;
import java.util.Map;

public class IconCache {
    private static IconCache instance;
    private final LruCache<String, Bitmap> cache;
    private final LruCache<String, Drawable.ConstantState> drawableCache;

    private IconCache(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        int memClass = (am != null) ? am.getMemoryClass() : 64;
        boolean lowRam = new ConfigManager(context).isLowRamMode(context);
        int cacheSizeKb = (1024 * memClass) / (lowRam ? 16 : 8);
        cacheSizeKb = Math.max(2048, Math.min(cacheSizeKb, 16384));

        cache = new LruCache<String, Bitmap>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return Math.max(1, value.getByteCount() / 1024);
            }
        };

        int maxDrawables = lowRam ? 96 : 256;
        drawableCache = new LruCache<>(maxDrawables);
    }

    public static synchronized IconCache getInstance(Context context) {
        if (instance == null) {
            instance = new IconCache(context.getApplicationContext());
        }
        return instance;
    }

    public Bitmap get(String key) {
        return key == null ? null : cache.get(key);
    }

    public void put(String key, Bitmap bmp) {
        if (key != null && bmp != null) {
            cache.put(key, bmp);
        }
    }

    public Drawable getDrawable(Context context, String key) {
        if (context == null || key == null) return null;
        Drawable.ConstantState state = drawableCache.get(key);
        if (state != null) {
            return state.newDrawable(context.getResources());
        }
        Bitmap bmp = cache.get(key);
        if (bmp != null) {
            return new BitmapDrawable(context.getResources(), bmp);
        }
        return null;
    }

    public void putDrawable(String key, Drawable drawable) {
        if (key == null || drawable == null) return;
        Drawable.ConstantState state = drawable.getConstantState();
        if (state != null) {
            drawableCache.put(key, state);
        } else {
            Bitmap bmp = drawableToBitmap(drawable, 256);
            if (bmp != null) {
                cache.put(key, bmp);
            }
        }
    }

    public void remove(String key) {
        if (key == null) return;
        cache.remove(key);
        drawableCache.remove(key);
    }

    public void removeByPackage(String packageName) {
        if (packageName == null || packageName.isEmpty()) return;
        String slashPrefix = packageName + "/";
        String pkgKey = "pkg:" + packageName;

        Map<String, Drawable.ConstantState> dSnap = drawableCache.snapshot();
        for (String key : dSnap.keySet()) {
            if (packageName.equals(key) || pkgKey.equals(key) || key.startsWith(slashPrefix)) {
                drawableCache.remove(key);
            }
        }
        Map<String, Bitmap> bSnap = cache.snapshot();
        for (String key : bSnap.keySet()) {
            if (packageName.equals(key) || pkgKey.equals(key) || key.startsWith(slashPrefix)) {
                cache.remove(key);
            }
        }
    }

    public void clear() {
        cache.evictAll();
        drawableCache.evictAll();
    }

    public static Bitmap drawableToBitmap(Drawable drawable, int maxPx) {
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) drawable).getBitmap();
            if (b != null) {
                int bw = b.getWidth();
                int bh = b.getHeight();
                if (bw > maxPx || bh > maxPx) {
                    float ratio = Math.min((float) maxPx / Math.max(1, bw), (float) maxPx / Math.max(1, bh));
                    int tw = Math.max(1, Math.round(bw * ratio));
                    int th = Math.max(1, Math.round(bh * ratio));
                    return Bitmap.createScaledBitmap(b, tw, th, true);
                }
                return b;
            }
        }
        int iw = drawable.getIntrinsicWidth();
        int ih = drawable.getIntrinsicHeight();
        int w;
        int h;
        if (iw > 0 && ih > 0) {
            float ratio = Math.min(1f, Math.min((float) maxPx / iw, (float) maxPx / ih));
            w = Math.max(1, Math.round(iw * ratio));
            h = Math.max(1, Math.round(ih * ratio));
        } else {
            w = maxPx;
            h = maxPx;
        }
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }

    public static Bitmap loadBitmapFromUri(Context context, String uriString, int targetSize) {
        if (uriString == null || uriString.isEmpty()) return null;
        try {
            Uri uri = Uri.parse(uriString);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            try (InputStream is = context.getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(is, null, opts);
            }
            int scale = 1;
            while (opts.outWidth / scale > targetSize * 2 || opts.outHeight / scale > targetSize * 2) {
                scale *= 2;
            }
            BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
            decodeOpts.inSampleSize = scale;
            try (InputStream is2 = context.getContentResolver().openInputStream(uri)) {
                return BitmapFactory.decodeStream(is2, null, decodeOpts);
            }
        } catch (Exception e) {
            return null;
        }
    }
}
