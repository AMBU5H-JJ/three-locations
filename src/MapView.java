package app.threelocations;

import android.graphics.*;
import android.view.*;
import java.util.*;

final class MapView extends View {
    static final int[] COLORS = {0xff14665b, 0xff4c59bb, 0xffbd4923};
    final MainActivity host;
    final Tiles tiles;
    final StreetStyle style;
    final float dp;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Path land = new Path();
    final Path screen = new Path();
    final Matrix matrix = new Matrix();
    final GestureDetector gestures;
    final ScaleGestureDetector pinch;
    double cx = Geo.x(116), cy = Geo.y(32), zoom = 4;
    private boolean settled = true, multi;
    private final Runnable settle = () -> { settled = true; invalidate(); };

    MapView(MainActivity activity) {
        super(activity);
        host = activity;
        tiles = new Tiles(this);
        dp = getResources().getDisplayMetrics().density;
        style=new StreetStyle(dp);
        zoom = overviewZoom();
        setContentDescription("地图选点");
        for (float[] xy : host.atlas.borders) {
            land.moveTo(xy[0], xy[1]);
            for (int i=2; i<xy.length; i+=2) land.lineTo(xy[i], xy[i+1]);
            land.close();
        }
        pinch = new ScaleGestureDetector(activity, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector s) {
                scale(Math.log(s.getScaleFactor()) / Math.log(2), s.getFocusX(), s.getFocusY());
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        gestures = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                if (!multi) move(cx + dx/world(), cy + dy/world());
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                if (multi) return true;
                if (host.meeting.active < 0) {
                    host.tip("请先点下方的位置，再在地图上重新选点");
                    return true;
                }
                double y = cy + (e.getY()-getHeight()/2.0)/world();
                if (y >= 0 && y <= 1)
                    host.place(host.meeting.active, Geo.fromWorld(cx+(e.getX()-getWidth()/2.0)/world(), y));
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) {
                scale(1, e.getX(), e.getY());
                return true;
            }
        });
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            multi = false;
            host.locator.stop();
        }
        if (e.getPointerCount() > 1) multi = true;
        pinch.onTouchEvent(e);
        gestures.onTouchEvent(e);
        return true;
    }

    // Shared physical-pixel Web Mercator projection for all three basemaps.
    double world() { return 256 * Math.pow(2,zoom); }
    double overviewZoom() { return 4 + Math.log(dp)/Math.log(2); }
    int vectorZoom() {
        // A vector tile covers about 512dp. Above the source ceiling keep
        // magnifying the geometry, while labels retain their screen size.
        int z=(int)Math.round(zoom-1-Math.log(dp)/Math.log(2));
        z=Math.max(0,Math.min(tiles.maxZoom(),z));
        while (z>0 && tileCount(world()/(1<<z))>16) z--;
        return z;
    }
    int sourceZoom() {
        int z = Math.max(0,Math.min(19,(int)Math.round(zoom)));
        // Limit the working set on tablets and very large displays.
        while (z>0 && tileCount(world()/(1<<z))>64) z--;
        return z;
    }
    private int tileCount(double side) {
        return ((int)Math.ceil(getWidth()/side)+1)*((int)Math.ceil(getHeight()/side)+1);
    }
    void move(double x, double y) {
        cx = Geo.wrap(x);
        cy = Math.max(0, Math.min(1, y));
        settled = false;
        removeCallbacks(settle);
        postDelayed(settle, 320);
        invalidate();
    }

    void scale(double step, float x, float y) {
        double before = 1/world();
        zoom = Math.max(-1, Math.min(tiles.mode()==Tiles.VECTOR ? 22 : 19, zoom+step));
        move(cx+(x-getWidth()/2.0)*(before-1/world()), cy+(y-getHeight()/2.0)*(before-1/world()));
    }

    void focus(Geo p) { move(Geo.x(p.lon), Geo.y(p.lat)); }

    // Unwrap at the largest gap so points near 180° stay together.
    void fit() {
        double[] xs = new double[3];
        int n = 0;
        double top = 1, bottom = 0;
        for (Geo p : host.meeting.points) if (p != null) {
            xs[n++] = Geo.x(p.lon);
            top = Math.min(top, Geo.y(p.lat));
            bottom = Math.max(bottom, Geo.y(p.lat));
        }
        if (n==0) { zoom = overviewZoom(); move(Geo.x(116),Geo.y(32)); return; }
        Arrays.sort(xs,0,n);
        double gap = 0, first = 0;
        for (int i=0; i<n; i++) {
            double next = i+1<n ? xs[i+1] : xs[0]+1;
            if (next-xs[i] > gap) { gap = next-xs[i]; first = next; }
        }
        double width = Math.max(.000001,1-gap), height = Math.max(.000001,bottom-top);
        double size = Math.min(Math.max(40,getWidth()/dp-156)/width, Math.max(40,getHeight()/dp-100)/height);
        if (n>1) zoom = Math.max(-1, Math.min(tiles.mode()==Tiles.VECTOR ? 20 : 18, Math.log(size*dp/256)/Math.log(2)));
        move(first+(1-gap)/2,(top+bottom)/2);
    }

    float px(Geo p) { return (float)(getWidth()/2.0+(Geo.wrap(Geo.x(p.lon)-cx+.5)-.5)*world()); }
    float py(Geo p) { return (float)(getHeight()/2.0+(Geo.y(p.lat)-cy)*world()); }

    private void offline(Canvas c, float size, float left, float top) {
        c.drawColor(0xffcce6ed);
        paint.setStyle(Paint.Style.FILL);
        for (float x=left-(float)Math.floor(left/size)*size-size; x<getWidth(); x+=size) {
            matrix.setScale(size,size);
            matrix.postTranslate(x,top);
            land.transform(matrix,screen);
            paint.setColor(0xffedf1df);
            c.drawPath(screen,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp*.8f);
            paint.setColor(0xffbacfbb);
            c.drawPath(screen,paint);
            paint.setStyle(Paint.Style.FILL);
        }
        paint.setColor(0x22506f69);
        float grid = size / (1 << Math.max(2,(int)zoom+2));
        for (float x=left%grid; x<getWidth(); x+=grid) c.drawLine(x,0,x,getHeight(),paint);
        for (float y=top%grid; y<getHeight(); y+=grid) c.drawLine(0,y,getWidth(),y,paint);
        paint.setTextSize(12*dp);
        paint.setTextAlign(Paint.Align.LEFT);
        ArrayList<RectF> labels = new ArrayList<>();
        labels.add(new RectF(getWidth()-73*dp,getHeight()-72*dp,getWidth(),getHeight()));
        labels.add(new RectF(getWidth()-62*dp,getHeight()/2f-48*dp,getWidth(),getHeight()/2f+48*dp));
        for (Geo p : host.meeting.points) if (p != null) {
            labels.add(new RectF(px(p)-18*dp,py(p)-18*dp,px(p)+18*dp,py(p)+18*dp));
        }
        int count = Math.min(host.atlas.cities.size(), (int)(150*Math.pow(2,zoom)));
        for (int i=0; i<count; i++) {
            Geo city = host.atlas.cities.get(i);
            float x=px(city), y=py(city);
            if (x<0 || y<0 || x>getWidth() || y>getHeight()) continue;
            String name = host.atlas.names.get(i);
            RectF box = new RectF(x-6*dp,y-15*dp,x+paint.measureText(name)+12*dp,y+15*dp);
            if (box.left<0 || box.top<0 || box.right>getWidth() || box.bottom>getHeight()-12*dp) continue;
            boolean free=true;
            for (RectF r:labels) if (RectF.intersects(box,r)) { free=false; break; }
            if (!free) continue;
            labels.add(box);
            paint.setColor(0xff46625a);
            c.drawCircle(x,y,2*dp,paint);
            c.drawText(name,x+5*dp,y+4*dp,paint);
        }
    }

    private void streets(Canvas c) {
        boolean vector=tiles.mode()==Tiles.VECTOR;
        int z = vector ? vectorZoom() : sourceZoom(), n = 1 << z;
        if (vector) style.begin(this);
        double side = world()/n;
        double left = cx*n-getWidth()/(2*side), top = cy*n-getHeight()/(2*side);
        tiles.beginFrame();
        for (int i=(int)Math.floor(left); i<left+getWidth()/side; i++) {
            for (int j=Math.max(0,(int)Math.floor(top)); j<Math.min(n,top+getHeight()/side); j++) {
                if (vector) {
                    VectorTile data=tiles.vector(z,Math.floorMod(i,n),j);
                    float x=(float)((i-left)*side),y=(float)((j-top)*side);
                    if (data!=null) style.tile(c,data,x,y,(float)side);
                    else style.fallback(c,tiles,z,i,j,x,y,(float)side);
                    continue;
                }
                Bitmap tile = tiles.get(z,Math.floorMod(i,n),j);
                if (tile != null) {
                    float x=(float)((i-left)*side), y=(float)((j-top)*side);
                    c.drawBitmap(tile,null,new Rect(Math.round(x),Math.round(y),
                            Math.round(x+(float)side),Math.round(y+(float)side)),paint);
                }
            }
        }
        if (vector) style.labels(c);
        tiles.endFrame(settled);
    }

    @Override protected void onDraw(Canvas c) {
        float size = (float)world();
        if (tiles.enabled() && zoom>12) c.drawColor(0xfff6f4ef);
        else offline(c,size,(float)(getWidth()/2.0-cx*size),(float)(getHeight()/2.0-cy*size));
        if (tiles.enabled()) streets(c);
        Geo[] points = host.meeting.points;
        paint.setStrokeWidth(dp*2);
        paint.setPathEffect(new DashPathEffect(new float[]{6*dp,4*dp},0));
        for (int i=0; i<2; i++) if (points[i]!=null && points[2]!=null) {
            paint.setColor(COLORS[i]);
            float a=px(points[i]), b=px(points[2]);
            if (Math.abs(a-b)>size/2) {
                float delta = a>b ? size : -size;
                c.drawLine(a-delta,py(points[i]),b,py(points[2]),paint);
                b+=delta;
            }
            c.drawLine(a,py(points[i]),b,py(points[2]),paint);
        }
        paint.setPathEffect(null);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(dp*14);
        paint.setFakeBoldText(true);
        for (int i=0; i<3; i++) if (points[i]!=null) {
            float x=px(points[i]), y=py(points[i]);
            paint.setColor(0xffffffff);
            c.drawCircle(x,y,16*dp,paint);
            paint.setColor(COLORS[i]);
            c.drawCircle(x,y,14*dp,paint);
            paint.setColor(0xffffffff);
            c.drawText("ABC".substring(i,i+1),x,y+5*dp,paint);
        }
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setTextSize(10*dp);
        String note = tiles.mode()==Tiles.VECTOR ? "OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors"
                : tiles.enabled() ? "© OpenStreetMap contributors" : "离线概览 · Natural Earth";
        if (tiles.enabled() && tiles.loadingFrame && !tiles.failed && settled) {
            paint.setColor(0xff14665b);
            c.drawRect(0,0,getWidth(),2*dp,paint);
            paint.setTextSize(11*dp);
            paint.setColor(0xfaffffff);
            c.drawRect(0,2*dp,85*dp,22*dp,paint);
            paint.setColor(0xff14665b);
            c.drawText("正在加载地图",8*dp,16*dp,paint);
        }
        if (tiles.failed) {
            paint.setTextSize(12*dp);
            paint.setColor(0xfaffffff);
            c.drawRect(0,0,getWidth(),27*dp,paint);
            paint.setColor(0xff914329);
            c.drawText("部分地图未加载，点顶部图层切换或重试",8*dp,18*dp,paint);
        }
        paint.setTextSize(10*dp);
        if (paint.measureText(note)>getWidth()-12*dp)
            paint.setTextSize(10*dp*(getWidth()-12*dp)/paint.measureText(note));
        paint.setColor(0xeaffffff);
        c.drawRect(0,getHeight()-18*dp,paint.measureText(note)+12*dp,getHeight(),paint);
        paint.setColor(0xff203f39);
        c.drawText(note,6*dp,getHeight()-5*dp,paint);
    }
}
