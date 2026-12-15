package app.threelocations;

import android.graphics.Path;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** OpenMapTiles layers in MVT 2.x. Geometry stays in 4096-unit tile coordinates. */
final class VectorTile {
    static final int GREEN=0, WOODS=1, SAND=2, CAMPUS=3, COMMERCIAL=4, WATER=5,
            STREAM=6, BUILDING=7, BORDER=8, RAIL=9, PATH=10, LANE=11, ROAD=12,
            MAIN=13, HIGHWAY=14, COUNT=15;
    static final int CITY=0, TOWN=1, ARTERIAL=2, STREET=3, DISTRICT=4, POI=5, LAKE=6;
    final Path[] paths=new Path[COUNT];
    final List<Label> labels=new ArrayList<>();
    int vertices;
    int weight;

    static final class Label {
        final String text,kind;
        final int type;
        final float x,y,angle,length;
        Label(String text,String kind,int type,float x,float y,float angle,float length) {
            this.text=text;
            this.kind=kind;
            this.type=type;
            this.x=x;
            this.y=y;
            this.angle=angle;
            this.length=length;
        }
    }

    static VectorTile decode(byte[] bytes) throws IOException {
        VectorTile tile=new VectorTile();
        Cursor c=new Cursor(bytes,0,bytes.length);
        while (c.more()) {
            int tag=c.number();
            if (tag==26) tile.layer(c.block());
            else c.skip(tag);
        }
        tile.weight=4096+tile.vertices*24+tile.labels.size()*192;
        return tile;
    }

    private void layer(Cursor layer) throws IOException {
        String name="";
        int extent=4096;
        List<String> keys=new ArrayList<>(), values=new ArrayList<>();
        // Dictionaries may occur after features in protobuf wire order.
        int start=layer.pos;
        while (layer.more()) {
            int tag=layer.number();
            switch (tag) {
                case 10: name=layer.string(); break;
                case 26: keys.add(layer.string()); break;
                case 34:
                    Cursor v=layer.block();
                    values.add(v.more() && v.number()==10 ? v.string() : "");
                    break;
                case 40: extent=layer.number(); break;
                default: layer.skip(tag);
            }
            if (keys.size()+values.size()>100000) throw new IOException("Oversized dictionary");
        }
        if (extent<=0 || extent>1048576) throw new IOException("Invalid extent");
        layer.pos=start;
        while (layer.more()) {
            int tag=layer.number();
            if (tag==18) feature(name,layer.block(),keys,values,4096f/extent);
            else layer.skip(tag);
        }
    }

    private void feature(String layer,Cursor data,List<String> keys,List<String> values,float scale) throws IOException {
        int type=0;
        String kind="",subclass="",name="",zh="",en="";
        Cursor geom=null;
        while (data.more()) {
            int tag=data.number();
            if (tag==18) {
                Cursor tags=data.block();
                while (tags.more()) {
                    int k=tags.number(), v=tags.number();
                    if (k<0 || k>=keys.size() || v<0 || v>=values.size()) throw new IOException("Invalid tag");
                    String value=values.get(v);
                    switch (keys.get(k)) {
                        case "class": kind=value; break;
                        case "subclass": subclass=value; break;
                        case "name": name=value; break;
                        case "name:zh": case "name_zh": case "name:zh-Hans": zh=value; break;
                        case "name:en": case "name_en": en=value; break;
                    }
                }
            } else if (tag==24) type=data.number();
            else if (tag==34) geom=data.block();
            else data.skip(tag);
        }
        if (geom==null) return;
        int style=-1,label=-1;
        switch (layer) {
            case "park": style=GREEN; break;
            case "landcover": case "landuse":
                switch (kind) {
                    case "wood": case "forest": style=WOODS; break;
                    case "grass": case "park": case "meadow": case "recreation_ground":
                    case "cemetery": case "garden": case "village_green": case "pitch": style=GREEN; break;
                    case "sand": case "beach": style=SAND; break;
                    case "school": case "college": case "university": case "hospital": style=CAMPUS; break;
                    case "commercial": case "retail": case "industrial": style=COMMERCIAL; break;
                }
                break;
            case "water": style=WATER; break;
            case "waterway": style=STREAM; break;
            case "building": style=BUILDING; break;
            case "boundary": style=BORDER; break;
            case "transportation": style=road(kind); break;
            case "transportation_name":
                if (road(kind)>=LANE) label=road(kind)>=MAIN ? ARTERIAL : STREET;
                break;
            case "place":
                label=kind.equals("city") || kind.equals("country") ? CITY :
                        kind.equals("town") || kind.equals("state") ? TOWN : DISTRICT;
                break;
            case "poi": label=POI; break;
            case "water_name": label=LAKE; break;
        }
        if (style>=0 && (style<=WATER || style==BUILDING ? type!=3 : type!=2)) return;
        if (!zh.isEmpty()) name=zh;
        else if (name.isEmpty()) name=en;
        if (style<0 && (label<0 || name.isEmpty() || name.length()>80 || labels.size()>=6000)) return;
        if (style>=0 && paths[style]==null) paths[style]=new Path();
        String category=label==POI ? VenueFinder.category(kind,subclass) : null;
        geometry(geom,scale,style<0 ? null : paths[style],name,label,category);
    }

    private static int road(String kind) {
        switch (kind) {
            case "motorway": case "trunk": return HIGHWAY;
            case "primary": case "secondary": case "tertiary": return MAIN;
            case "minor": case "residential": case "unclassified": return ROAD;
            case "service": case "living_street": return LANE;
            case "path": case "track": case "pedestrian": return PATH;
            case "rail": case "transit": return RAIL;
            default: return -1;
        }
    }

    private void geometry(Cursor g,float scale,Path path,String text,int label,String category) throws IOException {
        int x=0,y=0;
        float anchorX=0,anchorY=0,longest=0,angle=0;
        boolean seen=false;
        while (g.more()) {
            int cmd=g.number(),op=cmd&7,count=cmd>>>3;
            if (op==7 && count==1 && seen) {
                if (path!=null) path.close();
                continue;
            }
            if (count==0 || count>350000-vertices || (op!=1 && op!=2) || (!seen && op!=1))
                throw new IOException("Invalid geometry");
            vertices+=count;
            for (int i=0;i<count;i++) {
                int dx=g.delta(),dy=g.delta();
                x+=dx;
                y+=dy;
                float u=x*scale,v=y*scale;
                if (Math.abs(u)>65536 || Math.abs(v)>65536) throw new IOException("Out of bounds");
                if (path!=null) {
                    if (op==1) path.moveTo(u,v);
                    else path.lineTo(u,v);
                } else if (!seen) {
                    anchorX=u;
                    anchorY=v;
                } else if (op==2) {
                    float len=(float)Math.hypot(dx,dy)*scale;
                    if (len>longest) {
                        longest=len;
                        anchorX=u-dx*scale/2;
                        anchorY=v-dy*scale/2;
                        angle=(float)Math.toDegrees(Math.atan2(dy,dx));
                        if (angle>90) angle-=180;
                        if (angle< -90) angle+=180;
                    }
                }
                seen=true;
            }
        }
        if (seen && label>=0 && anchorX>=0 && anchorX<4096 && anchorY>=0 && anchorY<4096)
            labels.add(new Label(text,category,label,anchorX,anchorY,angle,longest));
    }

    /** Bounded protobuf reader. Unknown fields are skipped, including 64-bit IDs. */
    private static final class Cursor {
        final byte[] bytes;
        int pos;
        final int end;
        Cursor(byte[] bytes,int pos,int end) { this.bytes=bytes; this.pos=pos; this.end=end; }
        boolean more() { return pos<end; }
        int number() throws IOException {
            int value=0;
            for (int shift=0;shift<35 && more();shift+=7) {
                int b=bytes[pos++]&255;
                if (shift==28 && b>15) break;
                value|=(b&127)<<shift;
                if (b<128) return value;
            }
            throw new IOException("Bad varint");
        }
        int delta() throws IOException {
            int n=number();
            return (n>>>1)^-(n&1);
        }
        void advance(int count) throws IOException {
            if (count<0 || count>end-pos) throw new IOException("Truncated field");
            pos+=count;
        }
        Cursor block() throws IOException {
            int size=number(),start=pos;
            advance(size);
            return new Cursor(bytes,start,pos);
        }
        String string() throws IOException {
            Cursor s=block();
            return new String(bytes,s.pos,s.end-s.pos,StandardCharsets.UTF_8);
        }
        void skip(int tag) throws IOException {
            switch (tag&7) {
                case 0:
                    for (int i=0;i<10 && more();i++) if (bytes[pos++]>=0) return;
                    throw new IOException("Invalid ID");
                case 1: advance(8); break;
                case 2: advance(number()); break;
                case 5: advance(4); break;
                default: throw new IOException("Unknown wire type");
            }
        }
    }
}
