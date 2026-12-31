"""Builds a speed limit pack for an area: python limits.py SOUTH,WEST,NORTH,EAST limits-us-de.bin saved.json
(use "-" as the area to rebuild from saved.json). Put the result in assets/limits/ or in the Downloads folder of the stereo.
Asks a public Overpass server for the state's roads that have a limit (OpenStreetMap data, ODbL). Read by LimitPack.java.

With an .osm.pbf file of a whole state instead of the area, it reads that (needs `pip install osmium`);
a third argument SOUTH,WEST,NORTH,EAST keeps only that part.

File (big endian): "SLP2", int days since 1970, int n, then n x (int tile x, int tile y, int offset, int bytes), then the tiles,
each one deflated: varint roads, then per road: name (varint length + utf-8), limit both ways, forward, backward (1 byte each: 1 to 159 is
km/h, 160 + n is n mph, 0 is none), varint points, and the points as zigzag varints in 1e-5 degrees, the first from the tile corner."""
import json, math, os, struct, sys, time, urllib.parse, urllib.request, zlib
T = 0.015
SERVER = 'https://overpass.kumi.systems/api/interpreter'
HW = '^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link)$'

def ask(q, tries=6):
    for i in range(tries):
        try:
            r = urllib.request.Request(SERVER, urllib.parse.urlencode({'data': q}).encode(), {'User-Agent': 'limits-pack-builder/1'})
            return json.loads(urllib.request.urlopen(r, timeout=120).read())['elements']
        except Exception as e:
            print('  waiting:', e, flush=True); time.sleep(30 * (i + 1))          # a shared, free server: be patient
    raise SystemExit('the server is busy, try later (what was read is kept)')

def fetch(box, keep):
    """box: south, west, north, east. Asks in squares of half a degree, with a rest between them, and can go on after a stop."""
    s, w, n, e = box; got = {}; done = set()
    if keep and os.path.exists(keep):
        o = json.load(open(keep)); got = {x['id']: x for x in o['elements']}; done = {tuple(c) for c in o['done']}
    ny, nx = math.ceil((n - s) / .5), math.ceil((e - w) / .5)
    for i in range(ny):
        for j in range(nx):
            if (i, j) in done: continue
            c = f'{s + i * .5:.3f},{w + j * .5:.3f},{min(n, s + i * .5 + .5):.3f},{min(e, w + j * .5 + .5):.3f}'
            for x in ask(f'[out:json][timeout:90];way[highway~"{HW}"][~"^maxspeed(:forward|:backward)?$"~"."]({c});out tags geom qt;'): got[x['id']] = x
            done.add((i, j)); print(len(done), 'of', ny * nx, '-', len(got), 'roads', flush=True)
            if keep: json.dump({'elements': list(got.values()), 'done': list(done)}, open(keep, 'w'))
            time.sleep(8)
    return {'elements': list(got.values())}

def speed(v):
    if not v: return 0
    v = v.strip(); n = ''
    for ch in v:
        if not ch.isdigit(): break
        n += ch
    if not n or int(n) == 0: return 0
    n = int(n)
    if 'mph' in v: return 160 + n if n <= 95 else 0
    return n if n < 160 else 0

def read(pbf, box=None):
    import osmium
    keep = set(HW.strip('^$()').split('|')); out = []
    for w in osmium.FileProcessor(pbf, osmium.osm.NODE | osmium.osm.WAY).with_locations().with_filter(osmium.filter.EntityFilter(osmium.osm.WAY)):
        t = w.tags
        if t.get('highway') not in keep or not any(k in t for k in ('maxspeed', 'maxspeed:forward', 'maxspeed:backward')): continue
        if box:
            n = next((n for n in w.nodes if n.location.valid()), None)
            if n is None or not (box[0] <= n.lat <= box[2] and box[1] <= n.lon <= box[3]): continue
        out.append({'type': 'way', 'id': w.id, 'tags': {k: t[k] for k in ('name', 'ref', 'maxspeed', 'maxspeed:forward', 'maxspeed:backward') if k in t},
                    'geometry': [{'lat': n.lat, 'lon': n.lon} for n in w.nodes if n.location.valid()]})
    return {'elements': out}

def var(n):
    b = bytearray()
    while n > 127: b.append(n & 127 | 128); n >>= 7
    b.append(n); return bytes(b)
zig = lambda n: var(n * 2 if n >= 0 else -n * 2 - 1)

def thin(p, tol=2.5):
    """Drops points that move the line by less than tol metres."""
    if len(p) < 3: return p
    keep = {0, len(p) - 1}; todo = [(0, len(p) - 1)]; k = math.cos(math.radians(p[0][0]))
    while todo:
        a, b = todo.pop(); (ay, ax), (by, bx) = p[a], p[b]; vx, vy = (bx - ax) * k, by - ay; L = vx * vx + vy * vy; best = 0; at = None
        for i in range(a + 1, b):
            px, py = (p[i][1] - ax) * k, p[i][0] - ay; u = max(0, min(1, (px * vx + py * vy) / L)) if L else 0
            d = math.hypot(px - vx * u, py - vy * u) * 111320
            if d > best: best, at = d, i
        if best > tol: keep.add(at); todo += [(a, at), (at, b)]
    return [p[i] for i in sorted(keep)]

def build(data):
    tiles = {}; ways = 0
    for e in data['elements']:
        t = e.get('tags', {}); lim = [speed(t.get(k)) for k in ('maxspeed', 'maxspeed:forward', 'maxspeed:backward')]
        if e['type'] != 'way' or not any(lim): continue
        p = thin([(g['lat'], g['lon']) for g in e['geometry'] if g]); ways += 1
        if len(p) < 2: continue
        name = (t.get('name') or t.get('ref') or '').strip().encode()[:120]
        cells = {}
        for a, b in zip(p, p[1:]):               # every tile that a stretch crosses gets the whole road: roads are short
            for x in range(int((min(a[1], b[1]) + 180) / T), int((max(a[1], b[1]) + 180) / T) + 1):
                for y in range(int((min(a[0], b[0]) + 90) / T), int((max(a[0], b[0]) + 90) / T) + 1): cells[x, y] = 1
        for x, y in cells:
            o = bytearray(var(len(name)) + name + bytes(lim) + var(len(p))); la, lo = round((y * T - 90) * 1e5), round((x * T - 180) * 1e5)
            for q in p:
                A, B = round(q[0] * 1e5), round(q[1] * 1e5); o += zig(A - la) + zig(B - lo); la, lo = A, B
            tiles.setdefault((x, y), []).append(bytes(o))
    body = bytearray(); idx = bytearray()
    for k in sorted(tiles):
        z = zlib.compress(var(len(tiles[k])) + b''.join(tiles[k]), 9); idx += struct.pack('>iiii', *k, len(body), len(z)); body += z
    print(ways, 'roads,', len(tiles), 'tiles')
    return b'SLP2' + struct.pack('>ii', int(time.time() // 86400), len(tiles)) + bytes(idx) + bytes(body)

if __name__ == '__main__':
    d = json.load(open(sys.argv[3])) if sys.argv[1] == '-' else read(sys.argv[1], [float(v) for v in sys.argv[3].split(',')] if len(sys.argv) > 3 else None) if sys.argv[1].endswith('.pbf') else fetch([float(v) for v in sys.argv[1].split(',')], sys.argv[3] if len(sys.argv) > 3 else None)
    b = build(d); open(sys.argv[2], 'wb').write(b); print(len(b) // 1024, 'KB')
