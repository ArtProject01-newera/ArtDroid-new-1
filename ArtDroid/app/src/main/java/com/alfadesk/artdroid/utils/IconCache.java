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

public class IconCache {
    private static IconCache instance;
    private final LruCache<String, Bitmap> cache;

    private IconCache(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        int memClass = (am != null) ? am.getMemoryClass() : 64;
        boolean lowRam = new ConfigManager(context).isLowRamMode(context);
        int cacheSizeKb = (1024 * memClass) / (lowRam ? 16 : 8);
        cacheSizeKb = Math.max(2048, Math.min(cacheSizeKb, 16384));

        cache = new LruCache<String, Bitmap>(cacheSizeKb) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount() / 1024;
            }
        };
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

    public void clear() {
        cache.evictAll();
    }

    public static Bitmap drawableToBitmap(Drawable drawable, int maxPx) {
        if (drawable == null) return null;
        if (drawable instanceof BitmapDrawable) {
            Bitmap b = ((BitmapDrawable) drawable).getBitmap();
            if (b != null) {
                if (b.getWidth() > maxPx || b.getHeight() > maxPx) {
                    return Bitmap.createScaledBitmap(b, maxPx, maxPx, true);
                }
                return b;
            }
        }
        int w = drawable.getIntrinsicWidth() > 0 ? Math.min(drawable.getIntrinsicWidth(), maxPx) : maxPx;
        int h = drawable.getIntrinsicHeight() > 0 ? Math.min(drawable.getIntrinsicHeight(), maxPx) : maxPx;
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
