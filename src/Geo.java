package app.threelocations;

import java.util.Locale;

final class Geo {
    static final double RADIUS_KM = 6371.0088;
    final double lat, lon;

    Geo(double lat, double lon) {
        if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180))
            throw new IllegalArgumentException("坐标超出范围");
        this.lat = lat;
        this.lon = lon;
    }

    String label() {
        return String.format(Locale.ROOT, "%.5f, %.5f", lat, lon);
    }

    double km(Geo other) {
        double a = Math.sin(Math.toRadians(other.lat - lat) / 2);
        double b = Math.sin(Math.toRadians(other.lon - lon) / 2);
        double h = a*a + b*b*Math.cos(Math.toRadians(lat))*Math.cos(Math.toRadians(other.lat));
        return 2 * RADIUS_KM * Math.asin(Math.sqrt(Math.min(1, h)));
    }


    static double wrap(double x) { return x - Math.floor(x); }
    static double x(double lon) { return (lon + 180) / 360; }
    static double y(double lat) {
        return Math.max(0, Math.min(1, 0.5 - Math.log(Math.tan(Math.PI/4 + Math.toRadians(lat)/2))/(2*Math.PI)));
    }
    static Geo fromWorld(double x, double y) {
        return new Geo(Math.toDegrees(Math.atan(Math.sinh(Math.PI*(1-2*y)))), wrap(x)*360-180);
    }
}
