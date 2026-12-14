package app.threelocations;

import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Search is explicit, never per-keystroke. Coordinates are used for local ranking only. */
final class PlaceSearch {
    static final class Place {
        final String title, address;
        final Geo point;
        final boolean city;
        Place(String title,String address,Geo point,boolean city) {
            this.title=title;
            this.address=address;
            this.point=point;
            this.city=city;
        }
    }

    interface Result { void accept(List<Place> results,boolean error); }
    interface Service { String get(String term) throws IOException; }
    Service service=PlaceSearch::download;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private static final LruCache<String,List<Place>> cache = new LruCache<>(30);
    private static long nextAllowed;

    private static synchronized void throttle() throws InterruptedException {
        long delay=nextAllowed-SystemClock.elapsedRealtime();
        if (delay>0) Thread.sleep(delay);
        nextAllowed=SystemClock.elapsedRealtime()+1100;
    }

    private static String download(String term) throws IOException {
        String base="https://nominatim.openstreetmap.org/search?format=jsonv2&limit=15&accept-language=zh-CN,zh,en&q=";
        HttpURLConnection c=(HttpURLConnection)new URL(base+URLEncoder.encode(term,"UTF-8")).openConnection();
        c.setUseCaches(false);
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("User-Agent","ThreeLocations/0.2 (https://github.com/AMBU5H-JJ/three-locations)");
        try {
            if (c.getResponseCode()!=200) throw new IOException();
            try (Reader r=new InputStreamReader(c.getInputStream(),"UTF-8")) {
                StringBuilder data=new StringBuilder();
                char[] buf=new char[4096];
                for (int n;(n=r.read(buf))!=-1;) {
                    if (data.length()+n>524288) throw new IOException();
                    data.append(buf,0,n);
                }
                return data.toString();
            }
        } finally { c.disconnect(); }
    }

    static List<Place> parse(String json) throws JSONException {
        JSONArray items=new JSONArray(json);
        List<Place> places=new ArrayList<>();
        for (int i=0;i<items.length();i++) {
            JSONObject o=items.optJSONObject(i);
            if (o==null) continue;
            double lat=o.optDouble("lat"),lon=o.optDouble("lon");
            if (!(Math.abs(lat)<=85.05112878 && Math.abs(lon)<=180)) continue;
            String label=o.optString("display_name","").trim();
            String name=o.optString("name","").trim();
            if (name.isEmpty()) name=label.split("[,，]",2)[0];
            if (name.isEmpty()) continue;
            if (label.startsWith(name)) label=label.substring(name.length()).replaceFirst("^[,， ]+","");
            places.add(new Place(name,label,new Geo(lat,lon),false));
        }
        return places;
    }

    static List<Place> sorted(List<Place> places,Geo center) {
        List<Place> ranked=new ArrayList<>(places);
        if (center!=null) ranked.sort(Comparator.comparingDouble(p -> center.km(p.point)));
        return ranked;
    }

    Future<?> submit(String term,Geo center,Result callback) {
        return worker.submit(() -> {
            try {
                List<Place> places=cache.get(term);
                if (places==null) {
                    throttle();
                    places=parse(service.get(term));
                    cache.put(term,places);
                }
                List<Place> ranked=sorted(places,center);
                main.post(() -> callback.accept(ranked,false));
            } catch (IOException | JSONException e) {
                main.post(() -> callback.accept(Collections.emptyList(),true));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }

    void close() { worker.shutdownNow(); }
}
