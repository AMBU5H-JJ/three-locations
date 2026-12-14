package app.threelocations;

import android.os.Handler;
import android.os.Looper;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

/** No query history. Only the local ranker receives the user's position. */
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

    interface Service { List<Place> find(String term) throws IOException; }
    interface Result { void accept(List<Place> results); }
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final CityIndex cities;
    Service service;
    private volatile boolean closed;

    PlaceSearch(CityIndex cities,Service service) {
        this.cities=cities;
        this.service=service;
    }

    static List<Place> sorted(List<Place> places,Geo center) {
        List<Place> ranked=new ArrayList<>(places);
        if (center!=null) ranked.sort(Comparator.comparingDouble(p -> center.km(p.point)));
        return ranked;
    }

    List<Place> find(String term,Geo center) {
        List<Place> matches=new ArrayList<>();
        try {
            for (Place p:service.find(term)) {
                if (Math.abs(p.point.lat)<=85.05112878 && !p.title.trim().isEmpty()) matches.add(p);
            }
        } catch (IOException unavailable) {
            // An unavailable source must not trigger a request to another endpoint.
        }
        if (Thread.currentThread().isInterrupted()) return Collections.emptyList();
        for (int i:cities.find(term)) {
            matches.add(new Place(cities.names.get(i),cities.usNames.get(i),cities.cities.get(i),true));
        }
        return sorted(matches,center);
    }

    Future<?> submit(String term,Geo center,Result callback) {
        return worker.submit(() -> {
            List<Place> ranked=find(term,center);
            if (!closed && !Thread.currentThread().isInterrupted())
                main.post(() -> { if (!closed) callback.accept(ranked); });
        });
    }

    void close() {
        closed=true;
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
    }
}
