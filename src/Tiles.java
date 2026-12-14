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
    private final LruCache<String, Bitmap> images = new LruCache<>(80);
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Set<String> loading = new HashSet<>();
    private final Set<String> frame = new LinkedHashSet<>();
    private volatile Set<String> visible = Collections.emptySet();
    private volatile boolean enabled;
    private volatile long retry;
    boolean failed;

    Tiles(View view) {
        this.view = view;
    }

    void enable(boolean value) {
        enabled = value;
        visible = Collections.emptySet();
        retry = 0;
        failed = false;
        view.invalidate();
    }

    boolean enabled() { return enabled; }

    void beginFrame() { frame.clear(); }

    Bitmap get(int z, int x, int y) {
        String key = z + "/" + x + "/" + y + ".png";
        frame.add(key);
        return images.get(key);
    }

    void endFrame(boolean settled) {
        if (!visible.equals(frame)) visible = new LinkedHashSet<>(frame);
        if (!settled || System.currentTimeMillis()<retry || pool.isShutdown()) return;
        boolean complete=true;
        for (String key:visible) {
            if (images.get(key)!=null) continue;
            complete=false;
            if (loading.add(key)) pool.execute(() -> fetch(key));
        }
        if (complete) failed=false;
    }

    private synchronized void installCache() throws IOException {
        if (HttpResponseCache.getInstalled() == null)
            HttpResponseCache.install(new File(view.getContext().getCacheDir(), "tiles"), 48L << 20);
    }

    private void fetch(String key) {
        try {
            if (!enabled || !visible.contains(key) || System.currentTimeMillis()<retry) return;
            installCache();
            HttpURLConnection c = (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + key).openConnection();
            c.setRequestProperty("User-Agent", "ThreeLocations/0.2 (https://github.com/AMBU5H-JJ/three-locations)");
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
                if (enabled && visible.contains(key)) {
                    failed = true;
                    retry = System.currentTimeMillis() + 60000;
                    view.postInvalidateDelayed(61000);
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
