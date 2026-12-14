package app.threelocations;

import java.io.*;
import java.util.*;

final class Atlas {
    final List<float[]> borders = new ArrayList<>();
    final List<Geo> cities = new ArrayList<>();
    final List<String> names = new ArrayList<>();

    Atlas(InputStream input) throws IOException {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(input))) {
            for (int n; (n=in.readInt())!=0;) {
                float[] xy = new float[2*n];
                for (int i=0; i<xy.length; i+=2) {
                    xy[i] = (float) Geo.x(in.readFloat());
                    xy[i+1] = (float) Geo.y(in.readFloat());
                }
                borders.add(xy);
            }
            for (int i=in.readInt(); i>0; i--) {
                double lon = in.readFloat();
                cities.add(new Geo(in.readFloat(), lon));
                byte[] bytes = new byte[in.readUnsignedShort()];
                in.readFully(bytes);
                names.add(new String(bytes, "UTF-8"));
            }
        }
    }
}
