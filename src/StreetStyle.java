package app.threelocations;

import android.graphics.*;
import java.util.*;
import static app.threelocations.VectorTile.*;

/** Geometry is transformed in tile space. Text and stroke widths are sized in screen dp. */
final class StreetStyle {
    private static final int[] AREA={0xffcce8be,0xffb4dbad,0xfff3e4b6,0xfff5eace,0xffebe5e7,0xffa4d8ed};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final List<RectF> occupied=new ArrayList<>();
    private final Set<String> names=new HashSet<>();
    private final List<Visible> frame=new ArrayList<>();
    private double level;
    private float unit;

    private static final class Visible {
        final VectorTile tile;
        final float left,top,scale;
        Visible(VectorTile tile,float x,float y,float scale) {
            this.tile=tile; left=x; top=y; this.scale=scale;
        }
    }

    StreetStyle(float density) { dp=density; }

    void begin(MapView view) {
        frame.clear();
        occupied.clear();
        names.clear();
        level=view.zoom-Math.log(dp)/Math.log(2);
        int w=view.getWidth(),h=view.getHeight();
        occupied.add(new RectF(w-62*dp,h/2f-50*dp,w,h/2f+50*dp));
        occupied.add(new RectF(w-74*dp,h-72*dp,w,h));
        for (Geo point:view.host.meeting.points) if (point!=null) {
            float x=view.px(point),y=view.py(point);
            occupied.add(new RectF(x-20*dp,y-20*dp,x+20*dp,y+20*dp));
        }
    }

    void tile(Canvas c,VectorTile tile,float x,float y,float side) {
        float scale=side/4096;
        frame.add(new Visible(tile,x,y,scale));
        unit=dp/scale;
        c.save();
        c.clipRect(Math.round(x),Math.round(y),Math.round(x+side),Math.round(y+side));
        c.drawColor(0xfff6f4ef);
        c.translate(x,y);
        c.scale(scale,scale);
        Path[] a=tile.paths;
        for (int i=0;i<AREA.length;i++) fill(c,a[i],AREA[i]);
        stroke(c,a[STREAM],0xff97cde6,1.6f);
        if (level>=14) {
            fill(c,a[BUILDING],0xffe3dcd4);
            stroke(c,a[BUILDING],0xffcec5ba,.55f);
        }
        stroke(c,a[BORDER],0xffb4a1b1,.85f);
        stroke(c,a[RAIL],0xffbcb5b1,1.3f);
        if (level>=14) stroke(c,a[PATH],0xffd8c3aa,1.1f);
        float width=(float)Math.min(2.7,Math.pow(2,(level-16)*.35));
        if (level>=14) road(c,a[LANE],3*width,0xffdad6cf,Color.WHITE);
        if (level>=11) road(c,a[ROAD],5*width,0xffd2cec6,Color.WHITE);
        road(c,a[MAIN],Math.max(1,7*width),0xffdfbf82,0xffffebae);
        road(c,a[HIGHWAY],Math.max(1.4f,8*width),0xffe19c6d,0xffffc58e);
        c.restore();
    }

    private void fill(Canvas c,Path path,int color) {
        if (path==null) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawPath(path,p);
    }

    private void stroke(Canvas c,Path path,int color,float width) {
        if (path==null) return;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width*unit);
        p.setColor(color);
        c.drawPath(path,p);
    }

    private void road(Canvas c,Path path,float width,int edge,int surface) {
        if (width>1.8) stroke(c,path,edge,width+1.3f);
        stroke(c,path,surface,width);
    }

    // Reuse geometry at a nearby level while the requested tiles are in flight.
    // Only draw cached data here, never request tiles beyond the viewport.
    void fallback(Canvas c,Tiles tiles,int z,int i,int j,float left,float top,float side) {
        for (int depth=1;depth<=Math.min(2,z);depth++) {
            VectorTile parent=tiles.cached(z-depth,i>>depth,j>>depth);
            if (parent==null) continue;
            int n=1<<depth;
            c.save();
            c.clipRect(Math.round(left),Math.round(top),Math.round(left+side),Math.round(top+side));
            tile(c,parent,left-Math.floorMod(i,n)*side,top-Math.floorMod(j,n)*side,n*side);
            // Parent labels outside this subregion would collide with loaded neighbors.
            frame.remove(frame.size()-1);
            c.restore();
            return;
        }
        if (z>=tiles.maxZoom()) return;
        for (int dx=0;dx<2;dx++) for (int dy=0;dy<2;dy++) {
            VectorTile child=tiles.cached(z+1,i*2+dx,j*2+dy);
            if (child!=null) tile(c,child,left+dx*side/2,top+dy*side/2,side/2);
        }
    }

    void labels(Canvas c) {
        p.setTextAlign(Paint.Align.CENTER);
        for (int priority=CITY;priority<=LAKE;priority++) {
            if (priority==STREET && level<15 || priority==POI && level<16 ||
                    priority==DISTRICT && level<10 || priority==ARTERIAL && level<12) continue;
            p.setTextSize((priority==CITY ? 16 : priority==TOWN ? 14 : priority==POI ? 11 : 12)*dp);
            p.setFakeBoldText(priority<=TOWN);
            for (Visible tile:frame) for (Label l:tile.tile.labels) {
                if (l.type!=priority) continue;
                float x=tile.left+l.x*tile.scale,y=tile.top+l.y*tile.scale;
                if (x<0 || y<0 || x>c.getWidth() || y>c.getHeight() || names.contains(l.text)) continue;
                float width=p.measureText(l.text);
                if ((priority==ARTERIAL || priority==STREET) && l.length*tile.scale<width*.6f) continue;
                double rad=Math.toRadians(l.angle);
                float cos=(float)Math.abs(Math.cos(rad)),sin=(float)Math.abs(Math.sin(rad));
                float w=(width*cos+p.getTextSize()*sin)*.5f+5*dp;
                float h=(width*sin+p.getTextSize()*cos)*.5f+5*dp;
                if (x<w || y<h || x+w>c.getWidth() || y+h>c.getHeight()-18*dp) continue;
                RectF box=new RectF(x-w,y-h,x+w,y+h);
                boolean free=true;
                for (RectF r:occupied) if (RectF.intersects(box,r)) { free=false; break; }
                if (!free) continue;
                occupied.add(box);
                names.add(l.text);
                c.save();
                c.translate(x,y);
                c.rotate(l.angle);
                float baseline=-(p.ascent()+p.descent())*.5f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3*dp);
                p.setColor(0xf8ffffff);
                c.drawText(l.text,0,baseline,p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(priority==POI ? 0xff824c2f : priority==LAKE ? 0xff246998 : 0xff384c55);
                c.drawText(l.text,0,baseline,p);
                c.restore();
            }
        }
        frame.clear();
    }
}
