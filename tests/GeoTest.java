package app.threelocations;

import java.io.FileInputStream;

public class GeoTest {
    static int checks;
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("Check " + (checks+1));
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Geo zero = new Geo(0,0), east = new Geo(0,1);
        check(zero.km(zero)==0);
        check(Math.abs(east.km(zero)-111.19508)<.00001);
        check(Math.abs(new Geo(0,179).km(new Geo(0,-179))-222.39016)<.00001);
        check(Math.abs(zero.km(new Geo(0,180))-20015.11444)<.0001);
        check(new Geo(90,0).km(new Geo(90,145))<1e-8);
        for (double bad : new double[]{91,Double.NaN,Double.POSITIVE_INFINITY}) {
            try { new Geo(bad,0); check(false); } catch (IllegalArgumentException expected) { check(true); }
        }
        for (int lat=-85; lat<=85; lat+=5) {
            Geo p = new Geo(lat,-179.5);
            check(p.km(Geo.fromWorld(Geo.x(p.lon),Geo.y(p.lat))) < 1e-7);
        }
        Meeting m = new Meeting();
        check(m.active==0);
        m.put(0,zero);
        check(m.active==1 && m.distance(0).equals("—"));
        m.put(1,new Geo(0,1.001));
        check(m.active==2 && m.distance(1).equals("—"));
        m.put(2,east);
        check(m.active==-1 && m.distance(0).equals("111.20 公里"));
        check(m.distance(1).equals("111 米"));
        m.put(2,zero);
        check(m.distance(0).equals("0 米") && m.distance(1).equals("111.31 公里"));
        m.clear();
        check(m.active==0 && m.points[2]==null);
        m.put(2,east);
        check(m.active==0);
        CityIndex index=new CityIndex(new FileInputStream("assets/cities.bin"));
        check(index.cities.size()>7000);
        check(!index.find("上海").isEmpty());
        String[][] cases={{"纽约","New York"},{"美国洛杉矶","Los Angeles"},{"旧金山","San Francisco"},
            {"三藩市","San Francisco"},{"西雅图","Seattle"},{"休斯顿","Houston"},{"美国 芝加哥","Chicago"}};
        for (String[] pair:cases) {
            check(index.find(pair[0]).stream().anyMatch(i -> index.usNames.get(i).equals(pair[1])));
        }
        check(index.find("美国上海").isEmpty());
        check(index.find("纽约时报广场").isEmpty());
        Geo west=new Geo(0,-.01), right=new Geo(0,.01);
        check(Math.abs(Trips.middle(new Geo(0,179),new Geo(0,-179)).lon)==180);
        check(Trips.middle(zero,new Geo(0,180))==null);
        check(Trips.middle(west,right).km(zero)<1e-8);
        check(Trips.middle(zero,zero).km(zero)==0);
        Trips.Venue middle=new Trips.Venue("A","cinema",zero);
        Trips.Venue edge=new Trips.Venue("B","theatre",new Geo(0,.002));
        java.util.List<Trips.Option> shortlist=Trips.shortlist(west,right,java.util.Arrays.asList(
                edge,middle,middle,new Trips.Venue("far","theatre",east)));
        check(shortlist.size()==2 && shortlist.get(0).venue==middle);
        check(shortlist.get(1).inRange() && Math.abs(shortlist.get(1).gap-.20)<1e-9);
        Trips.Leg shortLeg=new Trips.Leg(2,600),longLeg=new Trips.Leg(3,900);
        Trips.Option fair=new Trips.Option(edge,shortLeg,longLeg);
        Trips.Option slow=new Trips.Option(middle,shortLeg,new Trips.Leg(2,2400));
        Trips.Option missing=new Trips.Option(edge,null,longLeg);
        java.util.List<Trips.Option> order=Trips.rank(west,right,java.util.Arrays.asList(slow,missing,fair),true);
        check(order.size()==2 && order.get(0)==fair);
        check(Math.abs(fair.gap-.2)<1e-9 && fair.inRange());
        check(Math.abs(slow.gap-.3)<1e-9 && !slow.inRange());
        Trips.Option mixed=new Trips.Option(edge,new Trips.Leg(1,90),new Trips.Leg(3,110));
        mixed.measure(west,right,true);
        check(Math.abs(mixed.gap-(.2*.2+.3*.5+.5*.1))<1e-9);
        Trips.Option quick=new Trips.Option(middle,shortLeg,shortLeg);
        Trips.Option detour=new Trips.Option(middle,longLeg,longLeg);
        check(Trips.rank(west,right,java.util.Arrays.asList(detour,quick),true).get(0)==quick);
        Trips.Leg still=new Trips.Leg(0,0);
        Trips.Option same=new Trips.Option(middle,still,still);
        same.measure(zero,zero,true);
        check(same.gap==0);
        System.out.println(checks + " checks passed");
    }
}
