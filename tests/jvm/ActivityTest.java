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

    @Test public void coordinateEntryAndDefaultMap() {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        assertTrue(activity.map.tiles.enabled());
        activity.online.performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertFalse(activity.map.tiles.enabled());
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
        activity.map.tiles.enable(false);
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
        activity.map.tiles.enable(false);
        activity.located(new Geo(31.23,121.47),false);
        activity.search.service=term -> {
            assertEquals("示例饭店",term);
            return "[{\"name\":\"示例饭店西店\",\"lat\":30,\"lon\":120},"+
                "{\"name\":\"示例饭店东店\",\"display_name\":\"示例饭店东店, 东街 5 号\",\"lat\":\"31.231\",\"lon\":\"121.471\"},"+
                "{\"name\":\"无效坐标\",\"lat\":99,\"lon\":0}]";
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

    @Test public void permissionDenialAndSearchFailure() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.map.tiles.enable(false);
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
        ((EditText)bar.getChildAt(0)).setText("上海");
        bar.getChildAt(1).performClick();
        ViewGroup results=(ViewGroup)((ViewGroup)form.getChildAt(2)).getChildAt(0);
        for (int i=0;i<100 && results.getChildCount()==0;i++) {
            Thread.sleep(30);
            shadowOf(Looper.getMainLooper()).idle();
        }
        assertTrue(results.getChildCount()>0);
        results.getChildAt(0).performClick();
        assertTrue(activity.names[0].contains("上海"));
        assertEquals(1,activity.meeting.active);
    }

    @Test public void selectMoveAndReset() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
        activity.map.tiles.enable(false);
        draw("start");
        assertFalse(activity.map.tiles.enabled());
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
}
