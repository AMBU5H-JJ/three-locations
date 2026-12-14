package app.threelocations;

import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import static android.Manifest.permission.*;

/** One foreground fix. Late callbacks cannot replace a user's manual choice. */
final class Locator {
    static final int REQUEST = 42;
    final MainActivity host;
    private final LocationManager manager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LocationListener current;
    private boolean pendingPermission;
    private final Runnable timeout = this::timedOut;
    private void timedOut() {
        stop();
        host.tip("暂时无法定位，请检查定位服务或直接搜索地点");
    }

    Locator(MainActivity host) {
        this.host = host;
        manager = host.getSystemService(LocationManager.class);
    }

    private boolean granted(String permission) {
        return host.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    void start() {
        stop();
        if (!granted(ACCESS_COARSE_LOCATION) && !granted(ACCESS_FINE_LOCATION)) {
            pendingPermission = true;
            host.requestPermissions(new String[]{ACCESS_COARSE_LOCATION,ACCESS_FINE_LOCATION}, REQUEST);
        } else locate();
    }

    void permissionResult() {
        if (!pendingPermission) return;
        pendingPermission = false;
        if (granted(ACCESS_COARSE_LOCATION) || granted(ACCESS_FINE_LOCATION)) locate();
        else host.tip("未开启定位，仍可点地图或搜索地点");
    }

    private void locate() {
        current = new LocationListener() {
            @Override public void onLocationChanged(Location value) {
                if (current != this || value == null || Math.abs(value.getLatitude()) > 85.05112878) return;
                long age = SystemClock.elapsedRealtimeNanos() - value.getElapsedRealtimeNanos();
                if (age < 0 || age > 120_000_000_000L) return;
                boolean approximate = !granted(ACCESS_FINE_LOCATION) || value.getAccuracy() > 200;
                stop();
                host.located(new Geo(value.getLatitude(),value.getLongitude()),approximate);
            }
            @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {}
        };
        boolean waiting = false;
        Location cached = null;
        for (String provider : new String[]{"fused",LocationManager.NETWORK_PROVIDER,LocationManager.GPS_PROVIDER}) {
            if (manager == null || (provider.equals("gps") && !granted(ACCESS_FINE_LOCATION))) continue;
            try {
                if (!manager.isProviderEnabled(provider)) continue;
                manager.requestLocationUpdates(provider,1000,0,current,Looper.getMainLooper());
                waiting = true;
                Location fix = manager.getLastKnownLocation(provider);
                if (fix != null && (cached == null || fix.getElapsedRealtimeNanos()>cached.getElapsedRealtimeNanos()))
                    cached = fix;
            } catch (IllegalArgumentException | SecurityException ignored) {
                // Some providers are absent or inaccessible with coarse-only permission.
            }
        }
        if (!waiting) {
            stop();
            host.tip("请开启系统定位服务，或直接搜索地点");
            return;
        }
        host.locateButton.setText("定位中");
        handler.postDelayed(timeout,20000);
        if (cached != null && SystemClock.elapsedRealtimeNanos()-cached.getElapsedRealtimeNanos()<30_000_000_000L)
            current.onLocationChanged(cached);
    }

    boolean pending() { return pendingPermission || current != null; }

    void stop() {
        pendingPermission=false;
        handler.removeCallbacks(timeout);
        if (manager!=null && current!=null) {
            try { manager.removeUpdates(current); } catch (SecurityException ignored) {}
        }
        current=null;
        host.locateButton.setText("定位");
    }
}
