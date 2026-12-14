"""Build a city-name lookup table. No map geometry is included."""
import json
import struct
from urllib.request import urlopen
from pathlib import Path
import sys

url = 'https://raw.githubusercontent.com/nvkelso/natural-earth-vector/master/geojson/ne_10m_populated_places.geojson'
source = Path(sys.argv[1]).read_bytes() if len(sys.argv) > 1 else urlopen(url).read()
cities = sorted(json.loads(source)['features'], key=lambda f: -f['properties']['POP_MAX'])
Path("assets").mkdir(exist_ok=True)
with open('assets/cities.bin', 'wb') as output:
    output.write(struct.pack('>i', len(cities)))
    for item in cities:
        p = item['properties']
        output.write(struct.pack('>ff', p['LONGITUDE'], p['LATITUDE']))
        for text in (p['NAME_ZH'] or p['NAME'], p['NAME'] if p['ADM0_A3']=='USA' else ''):
            data = text.encode()
            output.write(struct.pack('>H', len(data)) + data)
