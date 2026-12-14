package app.threelocations;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.http.HttpResponseCache;
import android.util.LruCache;
import android.view.View;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

final class Tiles {
    private final View view;
    private final LruCache<String, Bitmap> images = new LruCache<>(48);
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Set<String> loading = new HashSet<>();
    private final Set<String> visible = ConcurrentHashMap.newKeySet();
    private volatile boolean enabled;
    private long retry;
    boolean failed;

    Tiles(View view) {
        this.view = view;
    }

    void enable(boolean value) {
        enabled = value;
        retry = 0;
        failed = false;
        view.invalidate();
    }

    boolean enabled() { return enabled; }

    void beginFrame() { visible.clear(); }

    Bitmap get(int z, int x, int y, boolean settled) {
        String key = z + "/" + x + "/" + y + ".png";
        visible.add(key);
        Bitmap image = images.get(key);
        if (image == null && settled && System.currentTimeMillis() >= retry && loading.add(key)) {
            pool.execute(() -> fetch(key));
        }
        return image;
    }

    private synchronized void installCache() throws IOException {
        if (HttpResponseCache.getInstalled() == null)
            HttpResponseCache.install(new File(view.getContext().getCacheDir(), "tiles"), 48L << 20);
    }

    private void fetch(String key) {
        try {
            if (!enabled || !visible.contains(key)) return;
            installCache();
            HttpURLConnection c = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + key).openConnection();
            c.setRequestProperty("User-Agent", "ThreeLocations/0.1 (https://github.com/AMBU5H-JJ/three-locations)");
            c.setConnectTimeout(5000);
            c.setReadTimeout(8000);
            try (InputStream stream = c.getInputStream()) {
                Bitmap tile = BitmapFactory.decodeStream(stream);
                if (tile == null) throw new IOException();
                images.put(key, tile);
            } finally {
                c.disconnect();
            }
        } catch (IOException e) {
            view.post(() -> {
                if (enabled) {
                    failed = true;
                    retry = System.currentTimeMillis() + 60000;
                }
            });
        } finally {
            view.post(() -> {
                loading.remove(key);
                view.invalidate();
            });
        }
    }

    void close() {
        enabled = false;
        pool.shutdownNow();
    }
}
