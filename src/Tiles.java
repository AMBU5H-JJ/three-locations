package app.threelocations;

import android.graphics.*;
import android.net.http.HttpResponseCache;
import android.util.LruCache;
import android.view.View;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;
import org.json.*;

final class Tiles {
    static final int VECTOR=0, RASTER=1, OFFLINE=2;
    private static final String CATALOG="https://tiles.openfreemap.org/planet";
    private final View view;
    private final LruCache<String,Bitmap> images=new LruCache<>(80);
    private final LruCache<String,VectorTile> vectors=new LruCache<String,VectorTile>(32<<20) {
        @Override protected int sizeOf(String key,VectorTile tile) { return tile.weight; }
    };
    private final ExecutorService pool=Executors.newFixedThreadPool(2);
    private final Set<String> loading=new HashSet<>();
    private final Set<String> frame=new LinkedHashSet<>();
    private volatile Set<String> visible=Collections.emptySet();
    private volatile int mode=OFFLINE;
    private volatile long retry;
    private volatile String pattern;
    private volatile int maxZoom=14;
    boolean failed,loadingFrame;
    interface Source { byte[] download(String url) throws IOException; }
    Source source=Tiles::download;

    Tiles(View view) { this.view=view; }
    boolean enabled() { return mode!=OFFLINE; }
    int mode() { return mode; }
    int maxZoom() { return maxZoom; }
    void enable(boolean value) { select(value ? VECTOR : OFFLINE); }

    void select(int value) {
        mode=value;
        visible=Collections.emptySet();
        retry=0;
        failed=false;
        if (value==OFFLINE) { images.evictAll(); vectors.evictAll(); }
        view.invalidate();
    }

    void beginFrame() { frame.clear(); }

    Bitmap get(int z,int x,int y) {
        String key=z+"/"+x+"/"+y+".png";
        frame.add(key);
        return images.get(key);
    }

    VectorTile vector(int z,int x,int y) {
        String key=z+"/"+x+"/"+y+".pbf";
        frame.add(key);
        return vectors.get(key);
    }

    VectorTile cached(int z,int x,int y) {
        return vectors.get(z+"/"+Math.floorMod(x,1<<z)+"/"+y+".pbf");
    }

    void endFrame(boolean settled) {
        if (!visible.equals(frame)) visible=new LinkedHashSet<>(frame);
        if (pool.isShutdown()) return;
        boolean complete=true;
        for (String key:visible) {
            if (mode==VECTOR ? vectors.get(key)!=null : images.get(key)!=null) continue;
            complete=false;
            if (settled && System.currentTimeMillis()>=retry && loading.add(key)) pool.execute(() -> fetch(key));
        }
        loadingFrame=!complete;
        if (complete) failed=false;
    }

    private synchronized void installCache() throws IOException {
        if (HttpResponseCache.getInstalled()==null)
            HttpResponseCache.install(new File(view.getContext().getCacheDir(),"tiles"),48L<<20);
    }

    private static byte[] download(String url) throws IOException {
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setRequestProperty("User-Agent","ThreeLocations/0.3 (https://github.com/AMBU5H-JJ/three-locations)");
        c.setConnectTimeout(6000);
        c.setReadTimeout(9000);
        try {
            if (c.getResponseCode()!=200) throw new IOException("Tile service unavailable");
            try (InputStream in=c.getInputStream()) { return read(in); }
        } finally { c.disconnect(); }
    }

    // HttpURLConnection may have decompressed the response already.
    static byte[] read(InputStream input) throws IOException {
        BufferedInputStream raw=new BufferedInputStream(input);
        raw.mark(2);
        boolean gzip=raw.read()==31 && raw.read()==139;
        raw.reset();
        try (InputStream in=gzip ? new GZIPInputStream(raw) : raw) {
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            byte[] buf=new byte[8192];
            for (int n;(n=in.read(buf))!=-1;) {
                if (data.size()+n>4194304) throw new IOException("Tile size limit");
                data.write(buf,0,n);
            }
            return data.toByteArray();
        }
    }

    static String template(JSONObject json) throws JSONException,IOException {
        String url=json.getJSONArray("tiles").getString(0);
        if (!url.startsWith("https://tiles.openfreemap.org/") || !url.endsWith("/{z}/{x}/{y}.pbf"))
            throw new IOException("Unsupported TileJSON template");
        return url.substring(0,url.indexOf("{z}"));
    }

    private synchronized String catalog() throws IOException,JSONException {
        if (pattern==null) {
            if (System.currentTimeMillis()<retry) throw new IOException("Backing off");
            JSONObject json=new JSONObject(new String(source.download(CATALOG),"UTF-8"));
            maxZoom=Math.max(0,Math.min(14,json.optInt("maxzoom",14)));
            pattern=template(json);
        }
        return pattern;
    }

    VectorTile loadVector(String key) throws IOException,JSONException {
        String base=catalog();
        if (Integer.parseInt(key.split("/")[0])>maxZoom) return null;
        VectorTile tile=VectorTile.decode(source.download(base+key));
        vectors.put(key,tile);
        return tile;
    }

    private void fetch(String key) {
        try {
            if (!visible.contains(key) || System.currentTimeMillis()<retry) return;
            installCache();
            if (key.endsWith(".pbf")) {
                catalog();
                if (visible.contains(key)) loadVector(key);
            } else {
                byte[] bytes=source.download("https://tile.openstreetmap.org/"+key);
                Bitmap tile=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                if (tile==null) throw new IOException("Missing bitmap");
                images.put(key,tile);
            }
        } catch (IOException | JSONException e) {
            if (visible.contains(key)) {
                retry=System.currentTimeMillis()+60000;
                if (key.endsWith(".pbf")) pattern=null;
                view.post(() -> {
                    if (visible.contains(key)) {
                        failed=true;
                        view.postInvalidateDelayed(61000);
                    }
                });
            }
        } finally {
            view.post(() -> {
                loading.remove(key);
                view.invalidate();
            });
        }
    }

    void close() {
        select(OFFLINE);
        pool.shutdownNow();
    }
}
