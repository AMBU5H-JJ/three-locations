package app.threelocations;

import static org.junit.Assert.*;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.FileOutputStream;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;
import android.app.AlertDialog;
import android.widget.EditText;
import android.view.ViewGroup;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=30, qualifiers="zh-rCN-w360dp-h720dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ActivityTest {
    MainActivity activity;
    View root;

    private void draw(String file) throws Exception {
        root.measure(View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY),
                     View.MeasureSpec.makeMeasureSpec(1440,View.MeasureSpec.EXACTLY));
        root.layout(0,0,720,1440);
        Bitmap b = Bitmap.createBitmap(720,1440,Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        try (FileOutputStream stream=new FileOutputStream("build/jvm-"+file+".png")) {
            assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,stream));
        }
    }

    private void tap(float x,float y) {
        long t=SystemClock.uptimeMillis();
        MapView map=activity.map;
        for (int action=0;action<=1;action++) {
            MotionEvent event=MotionEvent.obtain(t,t+action*25,action,x*map.getWidth(),y*map.getHeight(),0);
            map.dispatchTouchEvent(event);
            event.recycle();
        }
        shadowOf(Looper.getMainLooper()).idleFor(500,TimeUnit.MILLISECONDS);
    }

    private void input(int slot,String latitude,String longitude) {
        activity.coordinates(slot);
        AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup form=(ViewGroup)((ViewGroup)dlg.findViewById(android.R.id.custom)).getChildAt(0);
        ((EditText)form.getChildAt(1)).setText(latitude);
        ((EditText)form.getChildAt(2)).setText(longitude);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void selectLayer(int which) {
        activity.online.performClick();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        android.widget.ListView choices=dialog.getListView();
        assertEquals(2,choices.getCount());
        choices.performItemClick(choices.getAdapter().getView(which,null,choices),which,which);
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void vectorStreetMap() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
        MapView map=activity.map;
        map.tiles.select(Tiles.VECTOR);
        map.move(8711.0/16384,5745.0/16384);
        map.zoom=16;
        final String base="https://tiles.openfreemap.org/planet/test/";
        map.tiles.source=url -> {
            if (url.equals("https://tiles.openfreemap.org/planet"))
                return ("{\"maxzoom\":14,\"tiles\":[\""+base+"{z}/{x}/{y}.pbf\"]}").getBytes("UTF-8");
            assertTrue(url.startsWith(base));
            String path=url.substring(base.length()).replace('/','-');
            return Tiles.read(new java.io.FileInputStream("tests/data/"+path+".gz"));
        };
        int vertices=0,labels=0;
        for (int x=8710;x<=8711;x++) for(int y=5744;y<=5745;y++) {
            String key="14/"+x+"/"+y+".pbf";
            VectorTile tile=map.tiles.loadVector(key);
            assertNotNull(tile.paths[VectorTile.BUILDING]);
            assertNotNull(tile.paths[VectorTile.ROAD]);
            assertSame(tile,map.tiles.cached(14,x,y));
            vertices+=tile.vertices;
            labels+=tile.labels.size();
        }
        System.out.println("4 OpenMapTiles fixtures: "+vertices+" vertices, "+labels+" labels");
        assertTrue(vertices>10000 && labels>100);
        draw("vector-seams");
        assertFalse(map.tiles.loadingFrame);
        map.zoom=15;
        draw("vector-cached");
        assertTrue(map.tiles.loadingFrame);
        map.move(8710.55/16384,5744.8/16384);
        map.zoom=17;
        assertEquals(14,map.vectorZoom());
        draw("vector-streets");
        Geo center=Geo.fromWorld(map.cx,map.cy);
        map.scale(1,map.getWidth()/2f,map.getHeight()/2f);
        assertEquals(14,map.vectorZoom());
        assertEquals(map.getWidth()/2f,map.px(center),.01f);
        assertEquals(map.getHeight()/2f,map.py(center),.01f);
        draw("vector-zoom");
        tap(.23f,.31f);
        tap(.72f,.38f);
        tap(.48f,.73f);
        assertEquals(-1,activity.meeting.active);
        assertTrue(activity.meeting.points[0].km(activity.meeting.points[2])>0);
        draw("vector-meeting");
        String distance=activity.meeting.distance(0);
        double x=map.cx;
        selectLayer(Tiles.RASTER);
        assertEquals(Tiles.RASTER,map.tiles.mode());
        selectLayer(Tiles.VECTOR);
        assertEquals(Tiles.VECTOR,map.tiles.mode());
        assertEquals(distance,activity.meeting.distance(0));
        assertEquals(x,map.cx,0);
    }

    @Test public void vectorFormatChecks() throws Exception {
        org.json.JSONObject catalog=new org.json.JSONObject();
        catalog.put("tiles",new org.json.JSONArray().put("https://tiles.openfreemap.org/planet/version/{z}/{x}/{y}.pbf"));
        assertEquals("https://tiles.openfreemap.org/planet/version/",Tiles.template(catalog));
        catalog.put("tiles",new org.json.JSONArray().put("https://example.org/{z}/{x}/{y}.pbf"));
        assertThrows(java.io.IOException.class,() -> Tiles.template(catalog));
        assertThrows(java.io.IOException.class,() -> VectorTile.decode(new byte[]{26,8,10,1}));
        assertThrows(java.io.IOException.class,() -> VectorTile.decode(new byte[]{26,1,-1}));
        assertEquals(0,VectorTile.decode(new byte[0]).vertices);
    }

    @Test public void coordinateEntryAndDefaultMap() {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.map.tiles.select(2); // Retired layer ID from 0.3.0
        assertEquals(Tiles.VECTOR,activity.map.tiles.mode());
        selectLayer(Tiles.RASTER);
        assertEquals(Tiles.RASTER,activity.map.tiles.mode());
        input(0,"91","0");
        assertNull(activity.meeting.points[0]);
        ShadowAlertDialog.getLatestAlertDialog().dismiss();
        input(0,"0","0");
        input(1,"0","3");
        input(2,"0","1");
        assertEquals("111.20 公里",activity.distances[0].getText().toString());
        assertEquals("222.39 公里",activity.distances[1].getText().toString());
    }

    @Test public void approximateLocationAndStreetDensity() {
        android.app.Application app=org.robolectric.RuntimeEnvironment.getApplication();
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_COARSE_LOCATION);
        android.location.LocationManager lm=app.getSystemService(android.location.LocationManager.class);
        shadowOf(lm).setProviderEnabled("network",true);
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.map.tiles.source=url -> { throw new java.io.IOException("test network disabled"); };
        android.location.Location pos=new android.location.Location("network");
        pos.setLatitude(31.23);
        pos.setLongitude(121.47);
        pos.setAccuracy(650);
        pos.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        pos.setTime(System.currentTimeMillis());
        shadowOf(lm).simulateLocation(pos);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(1,activity.meeting.active);
        assertEquals(31.23,activity.meeting.points[0].lat,.00001);
        assertEquals(Geo.x(121.47),activity.map.cx,.00001);
        assertFalse(activity.locator.pending());
        assertTrue(activity.names[0].contains("大致"));
        assertEquals(14,activity.map.sourceZoom());
        assertEquals(256,activity.map.world()/(1<<activity.map.sourceZoom()),.001);
        activity.map.zoom=18.85;
        assertEquals(19,activity.map.sourceZoom());
        activity.place(0,new Geo(20,20));
        shadowOf(lm).simulateLocation(pos);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(20,activity.meeting.points[0].lat,.00001);
    }

    @Test public void searchWithoutCoordinates() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.map.tiles.source=url -> { throw new java.io.IOException("test network disabled"); };
        activity.located(new Geo(31.23,121.47),false);
        activity.search.service=term -> {
            assertEquals("示例饭店",term);
            return java.util.Arrays.asList(
                new PlaceSearch.Place("示例饭店西店","",new Geo(30,120),false),
                new PlaceSearch.Place("示例饭店东店","",new Geo(31.231,121.471),false),
                new PlaceSearch.Place("无效坐标","",new Geo(89,0),false));
        };
        activity.edit(2);
        AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup form=(ViewGroup)((ViewGroup)dlg.findViewById(android.R.id.custom)).getChildAt(0);
        ViewGroup bar=(ViewGroup)form.getChildAt(0);
        ((EditText)bar.getChildAt(0)).setText("示例饭店");
        ViewGroup results=(ViewGroup)((ViewGroup)form.getChildAt(2)).getChildAt(0);
        assertEquals(0,results.getChildCount());
        bar.getChildAt(1).performClick();
        for (int i=0;i<100 && results.getChildCount()==0;i++) {
            Thread.sleep(30);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertEquals(2,results.getChildCount());
        View panel=dlg.getWindow().getDecorView();
        panel.measure(View.MeasureSpec.makeMeasureSpec(680,View.MeasureSpec.EXACTLY),
                      View.MeasureSpec.makeMeasureSpec(1080,View.MeasureSpec.AT_MOST));
        panel.layout(0,0,680,panel.getMeasuredHeight());
        assertTrue(results.getChildAt(0).getHeight()>0);
        Bitmap preview=Bitmap.createBitmap(680,panel.getHeight(),Bitmap.Config.ARGB_8888);
        panel.draw(new Canvas(preview));
        try (FileOutputStream stream=new FileOutputStream("build/jvm-search.png")) {
            assertTrue(preview.compress(Bitmap.CompressFormat.PNG,100,stream));
        }
        results.getChildAt(0).performClick();
        assertEquals("示例饭店东店",activity.names[2]);
        assertTrue(activity.distances[0].getText().toString().endsWith("米"));
        assertEquals(31.231,activity.meeting.points[2].lat,.00001);
    }

    @Test public void attributionOpensWithoutChangingLayers() {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.online.performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        android.widget.TextView credits=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message);
        assertTrue(credits.getText().toString().contains("ODbL"));
        assertTrue(java.util.Arrays.stream(credits.getUrls()).anyMatch(link ->
                link.getURL().equals("https://www.openstreetmap.org/copyright")));
        assertEquals(Tiles.VECTOR,activity.map.tiles.mode());
    }

    @Test public void localSearchReadsOnlyVisibleCachedPoiWithoutDownloads() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        Tiles tiles=activity.map.tiles;
        java.util.concurrent.atomic.AtomicInteger downloads=new java.util.concurrent.atomic.AtomicInteger();
        tiles.source=url -> {
            downloads.incrementAndGet();
            if (url.endsWith("/planet"))
                return "{\"tiles\":[\"https://tiles.openfreemap.org/test/{z}/{x}/{y}.pbf\"]}".getBytes("UTF-8");
            return Tiles.read(new java.io.FileInputStream("tests/data/14-8710-5744.pbf.gz"));
        };
        VectorTile tile=tiles.loadVector("14/8710/5744.pbf");
        VectorTile.Label poi=tile.labels.stream().filter(l -> l.type==VectorTile.POI).findFirst().get();
        assertTrue(tiles.findPlaces(poi.text).isEmpty());
        tiles.beginFrame();
        tiles.vector(14,8710,5744);
        tiles.vector(14,8711,5744); // Missing neighbor must not cause a fetch.
        tiles.endFrame(false);
        Geo expected=Geo.fromWorld((8710+poi.x/4096.0)/16384,(5744+poi.y/4096.0)/16384);
        java.util.List<PlaceSearch.Place> found=activity.search.find(poi.text.toUpperCase(java.util.Locale.ROOT),expected);
        assertEquals(poi.text,found.get(0).title);
        assertEquals(0,found.get(0).point.km(expected),.00001);
        assertFalse(found.get(0).city);
        tiles.select(Tiles.RASTER);
        assertTrue(tiles.findPlaces(poi.text).isEmpty());
        assertTrue(activity.search.find("美国纽约",expected).get(0).city);
        assertEquals(2,downloads.get());
    }

    @Test public void closedSearchRejectsLateResults() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        PlaceSearch search=activity.search;
        java.util.concurrent.atomic.AtomicBoolean received=new java.util.concurrent.atomic.AtomicBoolean();
        search.submit("美国纽约",null,places -> received.set(true)).get(5,TimeUnit.SECONDS);
        search.close();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(received.get());
    }

    @Test public void permissionDenialAndSearchFailure() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.map.tiles.source=url -> { throw new java.io.IOException("test network disabled"); };
        assertTrue(activity.locator.pending());
        activity.onRequestPermissionsResult(Locator.REQUEST,
                new String[]{android.Manifest.permission.ACCESS_COARSE_LOCATION,android.Manifest.permission.ACCESS_FINE_LOCATION},
                new int[]{-1,-1});
        assertFalse(activity.locator.pending());
        assertNull(activity.meeting.points[0]);
        activity.search.service=term -> { throw new java.io.IOException("offline"); };
        activity.edit(0);
        AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup form=(ViewGroup)((ViewGroup)dlg.findViewById(android.R.id.custom)).getChildAt(0);
        ViewGroup bar=(ViewGroup)form.getChildAt(0);
        ((EditText)bar.getChildAt(0)).setText("美国纽约");
        bar.getChildAt(1).performClick();
        ViewGroup results=(ViewGroup)((ViewGroup)form.getChildAt(2)).getChildAt(0);
        for (int i=0;i<100 && results.getChildCount()==0;i++) {
            Thread.sleep(30);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(results.getChildCount()>0);
        results.getChildAt(0).performClick();
        assertEquals("纽约",activity.names[0]);
        assertTrue(activity.meeting.points[0].km(new Geo(40.71,-74.01))<20);
        assertEquals(1,activity.meeting.active);
    }

    @Test public void selectMoveAndReset() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
        activity.map.tiles.source=url -> { throw new java.io.IOException("test network disabled"); };
        draw("start");
        assertEquals(Tiles.VECTOR,activity.map.tiles.mode());
        tap(.25f,.25f);
        assertEquals(1,activity.meeting.active);
        tap(.72f,.31f);
        assertEquals(2,activity.meeting.active);
        tap(.49f,.72f);
        assertEquals(-1,activity.meeting.active);
        draw("result");
        String a=activity.distances[0].getText().toString();
        String b=activity.distances[1].getText().toString();
        assertTrue(a.endsWith("公里") && b.endsWith("公里"));
        activity.rows[2].performClick();
        tap(.3f,.56f);
        assertNotEquals(a,activity.distances[0].getText().toString());
        assertNotEquals(b,activity.distances[1].getText().toString());
        draw("edited");
        activity.meeting.clear();
        activity.refresh();
        assertEquals("—",activity.distances[0].getText().toString());
        assertEquals("—",activity.distances[1].getText().toString());
    }
    private void startTrips() {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
        activity.map.tiles.source=url -> { throw new java.io.IOException(); };
        activity.place(0,new Geo(0,-.01),"A");
        activity.place(1,new Geo(0,.01),"B");
        activity.trips.places=center -> java.util.Arrays.asList(
            new Trips.Venue("示例影院","cinema",new Geo(.0002,0)),
            new Trips.Venue("示例剧院","theatre",new Geo(-.0003,.0004)),
            new Trips.Venue("示例游戏厅","amusement_arcade",new Geo(.0005,-.0006)));
    }

    private void press(int id) {
        java.util.ArrayList<View> found=new java.util.ArrayList<>();
        root.findViewsWithText(found,activity.getString(id),View.FIND_VIEWS_WITH_TEXT);
        for (View v:found) if (v.isClickable() && v.getVisibility()==View.VISIBLE) {
            v.performClick();
            shadowOf(Looper.getMainLooper()).idle();
            return;
        }
        fail("Missing control "+id);
    }

    private void respond(int which) {
        ShadowAlertDialog.getLatestAlertDialog().getButton(which).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void awaitResult(java.util.function.BooleanSupplier ready) throws Exception {
        for (int i=0;i<150 && !ready.getAsBoolean();i++) {
            Thread.sleep(15);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(ready.getAsBoolean());
    }

    @Test public void directShuffleAndUndoToEmpty() throws Exception {
        startTrips();
        activity.trips.routing.source=url -> { throw new AssertionError("Unexpected request"); };
        press(R.string.recommend);
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> activity.meeting.points[2]!=null);
        String first=activity.names[2];
        press(R.string.recommend);
        String second=activity.names[2];
        assertNotEquals(first,second);
        press(R.string.recommend);
        assertNotEquals(first,activity.names[2]);
        assertNotEquals(second,activity.names[2]);
        press(R.string.undo);
        assertEquals(second,activity.names[2]);
        press(R.string.undo);
        assertEquals(first,activity.names[2]);
        press(R.string.undo);
        assertNull(activity.meeting.points[2]);
        assertEquals(2,activity.meeting.active);
    }

    @Test public void drivingConsentAndRouteInvalidation() throws Exception {
        startTrips();
        activity.place(2,new Geo(0,0),"手选");
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        activity.trips.routing.source=url -> {
            calls.incrementAndGet();
            assertEquals("router.project-osrm.org",url.getHost());
            assertTrue(url.getPath().endsWith("-0.01000,0.00000;0.01000,0.00000;0.00000,0.00000"));
            assertFalse(url.toString().contains("手选"));
            return "{\"code\":\"Ok\",\"distances\":[[1000],[null]],\"durations\":[[121],[null]]}";
        };
        press(R.string.car_mode);
        assertEquals("—",activity.distances[0].getText().toString());
        press(R.string.query_drive);
        respond(AlertDialog.BUTTON_NEGATIVE);
        assertEquals(0,calls.get());
        press(R.string.query_drive);
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> activity.distances[0].getText().toString().contains("3 分钟"));
        assertEquals("无可行路线",activity.distances[1].getText().toString());
        assertEquals(1,calls.get());
        activity.place(0,new Geo(0,-.011));
        assertEquals("—",activity.distances[0].getText().toString());
        press(R.string.direct_mode);
        assertTrue(activity.distances[0].getText().toString().contains("公里"));
    }

    @Test public void carShuffleUsesOneTableAndRestoresPreviousTrip() throws Exception {
        startTrips();
        activity.place(2,new Geo(.001,0),"原地点");
        java.util.concurrent.atomic.AtomicInteger calls=new java.util.concurrent.atomic.AtomicInteger();
        activity.trips.routing.source=url -> {
            calls.incrementAndGet();
            assertTrue(url.getQuery().contains("sources=0;1&destinations=2;3;4"));
            return "{\"code\":\"Ok\",\"distances\":[[1500,1600,1700],[1600,1700,1800]],"+
                    "\"durations\":[[420,540,660],[480,600,720]]}";
        };
        press(R.string.car_mode);
        press(R.string.recommend);
        assertEquals(0,calls.get());
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> !"原地点".equals(activity.names[2]));
        String first=activity.names[2], leg=activity.distances[0].getText().toString();
        assertTrue(leg.contains("分钟"));
        draw("driving");
        activity.trips.details.performClick();
        shadowOf(Looper.getMainLooper()).idle();
        android.widget.TextView detail=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message);
        assertTrue(detail.getText().toString().contains("50%"));
        ShadowAlertDialog.getLatestAlertDialog().dismiss();
        press(R.string.recommend);
        assertNotEquals(first,activity.names[2]);
        assertNotEquals(leg,activity.distances[0].getText().toString());
        press(R.string.undo);
        assertEquals(first,activity.names[2]);
        assertEquals(leg,activity.distances[0].getText().toString());
        press(R.string.undo);
        assertEquals("原地点",activity.names[2]);
        assertEquals("—",activity.distances[0].getText().toString());
        assertEquals(1,calls.get());
    }

    @Test public void badTablesAndVenueCategories() throws Exception {
        DrivingTable service=new DrivingTable();
        Geo p=new Geo(1,1);
        for (String json:new String[]{"{}", "{\"code\":\"Ok\",\"distances\":[],\"durations\":[]}",
                "{\"code\":\"Ok\",\"distances\":[[-1],[3]],\"durations\":[[4],[5]]}"}) {
            service.source=url -> json;
            assertThrows(java.io.IOException.class,() -> service.query(p,p,
                    java.util.Collections.singletonList(new Trips.Venue("X","cinema",p))));
        }
        assertNull(VenueFinder.category("restaurant","cafe"));
        assertEquals("karaoke",VenueFinder.category("leisure","karaoke"));
        assertEquals("cinema",VenueFinder.category("cinema",""));
    }
    @Test public void realVectorVenueLookup() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
        MapView map=activity.map;
        java.util.concurrent.atomic.AtomicInteger downloads=new java.util.concurrent.atomic.AtomicInteger();
        map.tiles.source=url -> {
            downloads.incrementAndGet();
            if (url.endsWith("/planet"))
                return "{\"tiles\":[\"https://tiles.openfreemap.org/test/{z}/{x}/{y}.pbf\"]}".getBytes("UTF-8");
            String key=url.substring(url.indexOf("/test/")+6).replace('/','-');
            return Tiles.read(new java.io.FileInputStream("tests/data/"+key+".gz"));
        };
        Geo center=Geo.fromWorld(8711.0/16384,5745.0/16384);
        java.util.List<Trips.Venue> venues=VenueFinder.nearby(map.tiles,center);
        assertEquals(5,downloads.get());
        assertTrue(venues.size()>=3);
        assertTrue(venues.stream().anyMatch(v -> v.kind.equals("cinema")));
        assertFalse(venues.stream().anyMatch(v -> v.kind.equals("restaurant")));
        Trips.Venue v=venues.stream().min(java.util.Comparator.comparingDouble(
                item -> item.point.km(center))).get();
        double x=Geo.x(v.point.lon),y=Geo.y(v.point.lat);
        activity.place(0,Geo.fromWorld(x-.000009,y),"A");
        activity.place(1,Geo.fromWorld(x+.000009,y),"B");
        activity.trips.routing.source=url -> { throw new AssertionError("Unexpected OSRM call"); };
        map.zoom=16;
        map.focus(v.point);
        press(R.string.recommend);
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> activity.meeting.points[2]!=null);
        assertTrue(venues.stream().anyMatch(item -> item.name.equals(activity.names[2])));
        assertEquals(5,downloads.get());
        map.zoom=16;
        map.focus(activity.meeting.points[2]);
        draw("venue");
        assertTrue(Math.abs(map.px(activity.meeting.points[2])-map.getWidth()/2f)<1);
        activity.trips.details.performClick();
        shadowOf(Looper.getMainLooper()).idle();
        android.widget.TextView detail=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message);
        assertTrue(detail.getText().toString().contains("20%"));
    }

    @Test public void oldRecommendationCannotOverwriteManualC() throws Exception {
        startTrips();
        java.util.concurrent.CountDownLatch started=new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch done=new java.util.concurrent.CountDownLatch(1);
        activity.trips.places=center -> {
            started.countDown();
            try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
            done.countDown();
            return java.util.Collections.singletonList(new Trips.Venue("旧","cinema",center));
        };
        press(R.string.recommend);
        respond(AlertDialog.BUTTON_POSITIVE);
        assertTrue(started.await(2,TimeUnit.SECONDS));
        activity.place(2,new Geo(.001,0),"手选");
        assertTrue(done.await(2,TimeUnit.SECONDS));
        Thread.sleep(60);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("手选",activity.names[2]);
    }

    @Test public void emptyBatchDoesNotReplaceC() throws Exception {
        startTrips();
        activity.place(2,new Geo(.001,0),"手选");
        activity.trips.places=center -> java.util.Collections.emptyList();
        press(R.string.recommend);
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> {
            android.widget.TextView message=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message);
            return message!=null && activity.getString(R.string.no_venues).equals(message.getText().toString());
        });
        assertEquals("手选",activity.names[2]);
    }
    @Test public void outsideRangeNeedsAdditionalConsentAndSingleVenueCanUndo() throws Exception {
        startTrips();
        activity.trips.places=center -> java.util.Collections.singletonList(
                new Trips.Venue("唯一影院","cinema",new Geo(0,.006)));
        press(R.string.recommend);
        respond(AlertDialog.BUTTON_POSITIVE);
        awaitResult(() -> {
            android.widget.TextView message=ShadowAlertDialog.getLatestAlertDialog().findViewById(android.R.id.message);
            return message!=null && activity.getString(R.string.outside).equals(message.getText().toString());
        });
        assertNull(activity.meeting.points[2]);
        respond(AlertDialog.BUTTON_POSITIVE);
        assertEquals("唯一影院",activity.names[2]);
        press(R.string.recommend);
        press(R.string.undo);
        assertNull(activity.meeting.points[2]);
    }
}
