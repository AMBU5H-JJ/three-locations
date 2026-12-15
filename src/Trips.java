package app.threelocations;

import java.util.*;

/** Pure JVM trip comparisons. Geometry in WGS84, durations in seconds. */
final class Trips {
    static final int MAX_CANDIDATES=12;

    static final class Venue {
        final String name,kind;
        final Geo point;

        Venue(String name,String kind,Geo point) {
            this.name=name;
            this.kind=kind;
            this.point=point;
        }
    }

    static final class Leg {
        final double km,seconds;
        Leg(double km,double seconds) {
            this.km=km;
            this.seconds=seconds;
        }
    }

    static final class Option {
        final Venue venue;
        final Leg a,b;
        Option(Venue venue,Leg a,Leg b) {
            this.venue=venue;
            this.a=a;
            this.b=b;
        }
        boolean reachable() { return a!=null && b!=null; }

        private final double[] totals=new double[3];
        double gap,score;

        private static double imbalance(double x,double y) {
            return x+y==0 ? 0 : Math.abs(x-y)/(x+y);
        }

        void measure(Geo startA,Geo startB,boolean driving) {
            double x=startA.km(venue.point), y=startB.km(venue.point);
            totals[0]=x+y;
            totals[1]=a.km+b.km;
            totals[2]=a.seconds+b.seconds;
            gap=driving ? LINE*imbalance(x,y)+ROAD*imbalance(a.km,b.km)
                    +TIME*imbalance(a.seconds,b.seconds) : imbalance(x,y);
        }

        boolean inRange() { return gap<=LIMIT+1e-9; }
    }

    static final double LINE=.20, ROAD=.30, TIME=.50, LIMIT=.20;

    // The sum of unit vectors bisects the shorter great-circle arc.
    static Geo middle(Geo a,Geo b) {
        double u=Math.toRadians(a.lat), v=Math.toRadians(b.lat);
        double delta=Math.toRadians(b.lon-a.lon);
        double x=Math.cos(u)+Math.cos(v)*Math.cos(delta), y=Math.cos(v)*Math.sin(delta);
        double z=Math.sin(u)+Math.sin(v);
        if (Math.hypot(Math.hypot(x,y),z)<1e-10) return null;
        double lat=Math.toDegrees(Math.atan2(z,Math.hypot(x,y)));
        if (Math.abs(lat)>85.05112878) return null;
        double lon=a.lon+Math.toDegrees(Math.atan2(y,x));
        return new Geo(lat,Geo.wrap((lon+180)/360)*360-180);
    }

    static List<Option> shortlist(Geo a,Geo b,List<Venue> venues) {
        Geo center=middle(a,b);
        if (center==null) return Collections.emptyList();
        double radius=Math.min(4,Math.max(1.2,a.km(b)*.4));
        List<Option> options=new ArrayList<>();
        for (Venue v:venues) {
            if (center.km(v.point)>radius) continue;
            options.add(new Option(v,new Leg(a.km(v.point),0),new Leg(b.km(v.point),0)));
        }
        List<Option> kept=new ArrayList<>();
        for (Option item:rank(a,b,options,false)) {
            boolean duplicate=false;
            for (Option old:kept) {
                if (old.venue.name.equalsIgnoreCase(item.venue.name)
                        && old.venue.point.km(item.venue.point)<.075) duplicate=true;
            }
            if (!duplicate) kept.add(item);
            if (kept.size()==MAX_CANDIDATES) break;
        }
        return kept;
    }

    // Compare like units only. Reward short combined trips without overriding fairness.
    static List<Option> rank(Geo a,Geo b,List<Option> options,boolean driving) {
        List<Option> sorted=new ArrayList<>();
        double[] best={Double.MAX_VALUE,Double.MAX_VALUE,Double.MAX_VALUE};
        for (Option item:options) if (item.reachable()) {
            item.measure(a,b,driving);
            for (int i=0;i<3;i++) best[i]=Math.min(best[i],item.totals[i]);
            sorted.add(item);
        }
        for (Option item:sorted) {
            double extra=0;
            for (int i=0;i<(driving ? 3 : 1);i++) {
                double weight=!driving ? 1 : i==0 ? LINE : i==1 ? ROAD : TIME;
                if (item.totals[i]>0) extra+=weight*(1-best[i]/item.totals[i]);
            }
            item.score=.8*item.gap+.2*extra;
        }
        sorted.sort(Comparator.comparing((Option item) -> !item.inRange())
                .thenComparingDouble(item -> item.score)
                .thenComparingDouble(item -> item.totals[0])
                .thenComparing(item -> item.venue.name));
        return sorted;
    }
}
