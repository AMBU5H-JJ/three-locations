package app.threelocations;

import android.os.SystemClock;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** One foreground, consented OSRM table request for both drivers and all destinations. */
final class DrivingTable {
    interface Source { String fetch(URL url) throws IOException; }
    Source source=DrivingTable::download;
    private static long nextRequest;

    static String coordinates(Geo p) {
        return String.format(Locale.ROOT,"%.5f,%.5f",p.lon,p.lat);
    }

    List<Trips.Option> query(Geo a,Geo b,List<Trips.Venue> venues) throws IOException {
        if (venues.isEmpty() || venues.size()>Trips.MAX_CANDIDATES) throw new IOException();
        StringBuilder path=new StringBuilder("https://router.project-osrm.org/table/v1/driving/");
        path.append(coordinates(a)).append(';').append(coordinates(b));
        StringJoiner destinations=new StringJoiner(";");
        for (int i=0;i<venues.size();i++) {
            path.append(';').append(coordinates(venues.get(i).point));
            destinations.add(Integer.toString(i+2));
        }
        path.append("?sources=0;1&destinations=").append(destinations)
            .append("&annotations=distance,duration");
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        try {
            JSONObject data=new JSONObject(source.fetch(new URL(path.toString())));
            if (!"Ok".equals(data.getString("code"))) throw new IOException();
            JSONArray lengths=data.getJSONArray("distances"), times=data.getJSONArray("durations");
            if (lengths.length()!=2 || times.length()!=2) throw new IOException();
            Trips.Leg[][] legs=new Trips.Leg[2][venues.size()];
            for (int i=0;i<2;i++) {
                JSONArray meters=lengths.getJSONArray(i),seconds=times.getJSONArray(i);
                if (meters.length()!=venues.size() || seconds.length()!=venues.size()) throw new IOException();
                for (int j=0;j<venues.size();j++) {
                    if (meters.isNull(j) || seconds.isNull(j)) continue;
                    double m=meters.getDouble(j),s=seconds.getDouble(j);
                    if (!Double.isFinite(m) || !Double.isFinite(s) || m<0 || s<0) throw new IOException();
                    legs[i][j]=new Trips.Leg(m/1000,s);
                }
            }
            List<Trips.Option> result=new ArrayList<>();
            for (int i=0;i<venues.size();i++)
                result.add(new Trips.Option(venues.get(i),legs[0][i],legs[1][i]));
            return result;
        } catch (JSONException e) {
            throw new IOException("Invalid route table");
        }
    }

    private static synchronized void throttle() throws IOException {
        long delay=nextRequest-SystemClock.elapsedRealtime();
        if (delay>0) try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        nextRequest=SystemClock.elapsedRealtime()+1100;
    }

    private static String download(URL url) throws IOException {
        throttle();
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setUseCaches(false);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Cache-Control","no-store");
        c.setRequestProperty("User-Agent","ThreeLocations/0.3.1 (https://github.com/AMBU5H-JJ/three-locations)");
        c.setConnectTimeout(6000);
        c.setReadTimeout(10000);
        try {
            if (c.getResponseCode()!=200) throw new IOException();
            try (InputStream in=c.getInputStream()) {
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] bytes=new byte[4096];
                for (int n;(n=in.read(bytes))!=-1;) {
                    if (Thread.currentThread().isInterrupted() || out.size()+n>131072) throw new IOException();
                    out.write(bytes,0,n);
                }
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        } finally { c.disconnect(); }
    }
}
