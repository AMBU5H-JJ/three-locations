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
        activity.edit(slot);
        AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();
        ViewGroup form=(ViewGroup)((ViewGroup)dlg.findViewById(android.R.id.custom)).getChildAt(0);
        ((EditText)form.getChildAt(1)).setText(latitude);
        ((EditText)form.getChildAt(2)).setText(longitude);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void coordinateEntryAndConsent() {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        activity.online.performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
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

    @Test public void selectMoveAndReset() throws Exception {
        activity=Robolectric.buildActivity(MainActivity.class).setup().get();
        root=activity.findViewById(android.R.id.content);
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
