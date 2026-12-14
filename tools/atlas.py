"""Regenerate the offline overview from Natural Earth GeoJSON."""
import json
import struct
from urllib.request import urlopen
from pathlib import Path
import sys


def features(i, name):
    url = 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/' + name + '.geojson'
    source = Path(sys.argv[i]).read_bytes() if len(sys.argv) > i else urlopen(url).read()
    return json.loads(source)['features']


with open('assets/atlas.bin', 'wb') as output:
    for item in features(1, 'ne_110m_admin_0_countries'):
        geo = item['geometry']
        polygons = geo['coordinates']
        if geo['type'] == 'Polygon':
            polygons = [polygons]
        for rings in polygons:
            output.write(struct.pack('>i', len(rings[0])))
            for lon, lat in rings[0]:
                output.write(struct.pack('>ff', lon, lat))
    output.write(struct.pack('>i', 0))
    cities = sorted(features(2, 'ne_10m_populated_places'), key=lambda f: -f['properties']['POP_MAX'])
    output.write(struct.pack('>i', len(cities)))
    for item in cities:
        p = item['properties']
        name = (p['NAME_ZH'] or p['NAME']).encode()
        output.write(struct.pack('>ffH', p['LONGITUDE'], p['LATITUDE'], len(name)) + name)
