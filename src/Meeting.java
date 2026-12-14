package app.threelocations;

import java.util.Locale;

final class Meeting {
    final Geo[] points = new Geo[3];
    int active;

    void put(int slot, Geo point) {
        points[slot] = point;
        active = -1;
        for (int i=0; i<3; i++) {
            if (points[i] == null) {
                active = i;
                break;
            }
        }
    }

    void clear() {
        java.util.Arrays.fill(points, null);
        active = 0;
    }

    String distance(int slot) {
        Geo start = points[slot], end = points[2];
        if (start == null || end == null) return "—";
        double km = start.km(end);
        if (km < 1) return Math.round(km * 1000) + " 米";
        return String.format(Locale.ROOT, "%.2f 公里", km);
    }
}
