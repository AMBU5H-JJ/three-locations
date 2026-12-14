package app.threelocations;

import java.io.*;
import java.util.*;

final class CityIndex {
    final List<Geo> cities=new ArrayList<>();
    final List<String> names=new ArrayList<>();
    final List<String> usNames=new ArrayList<>();

    CityIndex(InputStream input) throws IOException {
        try (DataInputStream in=new DataInputStream(new BufferedInputStream(input))) {
            for (int i=in.readInt();i>0;i--) {
                double lon=in.readFloat();
                cities.add(new Geo(in.readFloat(),lon));
                names.add(readString(in));
                usNames.add(readString(in));
            }
        }
    }

    private String readString(DataInputStream in) throws IOException {
        byte[] bytes=new byte[in.readUnsignedShort()];
        in.readFully(bytes);
        return new String(bytes,"UTF-8");
    }

    List<Integer> find(String term) {
        String key=term.trim().toLowerCase(Locale.ROOT);
        boolean usa=key.startsWith("美国");
        if (usa) key=key.substring(2).trim();
        switch (key) {
            case "纽约市": key="纽约"; break;
            case "三藩市": case "旧金山市": key="旧金山"; break;
            case "休斯顿": key="休斯敦"; break;
        }
        List<Integer> matches=new ArrayList<>();
        if (key.isEmpty()) return matches;
        for (int i=0;i<names.size();i++) {
            String us=usNames.get(i);
            if (usa && us.isEmpty()) continue;
            if (names.get(i).toLowerCase(Locale.ROOT).contains(key) || us.toLowerCase(Locale.ROOT).contains(key))
                matches.add(i);
        }
        return matches;
    }
}
