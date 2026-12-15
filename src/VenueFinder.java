package app.threelocations;

import java.io.*;
import java.util.*;
import org.json.JSONException;

/** Category whitelist for named OpenMapTiles POIs. Do not guess from a business name. */
final class VenueFinder {
    private static String category(String tag) {
        switch (tag) {
            case "cinema": case "karaoke": case "karaoke_box": case "amusement_arcade":
            case "bowling_alley": case "bowling": case "theatre": case "arts_centre":
            case "music_venue": case "escape_game": case "billiards": case "miniature_golf":
            case "museum": case "theme_park": case "water_park": case "ice_rink":
            case "amusement_park": case "aquarium": case "zoo": return tag;
            default: return null;
        }
    }

    static String category(String kind,String sub) {
        String specific=category(sub);
        return specific!=null ? specific : category(kind);
    }

    // One explicit lookup, up to four level-14 tiles surrounding the nearest grid corner.
    static List<Trips.Venue> nearby(Tiles tiles,Geo center) throws IOException {
        List<Trips.Venue> result=new ArrayList<>();
        int z=14,n=1<<z;
        int left=(int)Math.round(Geo.x(center.lon)*n)-1;
        int top=(int)Math.round(Geo.y(center.lat)*n)-1;
        boolean incomplete=false;
        for (int row=top;row<=top+1;row++) for (int col=left;col<=left+1;col++) {
            if (row<0 || row>=n) continue;
            if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
            int x=Math.floorMod(col,n);
            VectorTile tile=tiles.cached(z,x,row);
            if (tile==null && !incomplete) {
                try {
                    tiles.installCache();
                    tile=tiles.loadVector(z+"/"+x+"/"+row+".pbf");
                } catch (IOException | JSONException unavailable) {
                    incomplete=true;
                }
            }
            if (tile==null) { incomplete=true; continue; }
            for (VectorTile.Label label:tile.labels) {
                if (label.kind==null || label.text.trim().isEmpty()) continue;
                Geo point=Geo.fromWorld((x+label.x/4096.0)/n,(row+label.y/4096.0)/n);
                result.add(new Trips.Venue(label.text,label.kind,point));
            }
        }
        if (incomplete && result.isEmpty()) throw new IOException();
        return result;
    }
}
