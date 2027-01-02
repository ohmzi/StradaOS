"""Sorts a car's triangles by how much work they need, so that the lamps are worked out only on the lamps: python split.py FOLDER

The drawing stays the same. Inside each piece of the skin of car.bin the triangles are put in groups, and each group gets a part of its own,
a stretch of that piece. Whoever does not know these parts draws the whole piece, as before. Their names:
  +b0s   +, piece (body, front, rear, hood, trunk), panel they belong to (0 none, 1 front door, 3 rear door, 5 hood, 6 trunk), drawing they
         take (side, top, ahead, back). Nothing is cut out of them: the PLAIN shader
  +bE    an edge, of a panel, an arch or a drawing: the CUT shader
  +bL    a lamp may be on it: the whole shader
Triangles that never show are in no group: under the wheel arches, and what lies round a panel in its own piece.
"""
import json, re, struct, sys, numpy as np
from pathlib import Path
from PIL import Image

PANEL = {'body': 0, 'front': 1, 'rear': 3, 'hood': 5, 'trunk': 6}
SLACK = 8                                                              # dots of the drawing: seen from afar, neighbours mix

def split(folder):
    d = Path(folder); raw = (d / 'car.bin').read_bytes(); np_, nv, ni = struct.unpack('<III', raw[:12])
    parts = [(raw[o:o+8].rstrip(b'\0').decode(), *struct.unpack('<II', raw[o+8:o+16])) for o in range(12, 12 + np_*16, 16)]; o = 12 + np_*16
    parts = [p for p in parts if p[0][0] not in '+-']; ni = max(a + n for _, a, n in parts); pts = raw[o:o+nv*16]; F = np.frombuffer(raw[o+nv*16:], '<u2')[:ni].copy()
    q = np.frombuffer(pts, np.dtype([('p', '<i2', 3), ('s', '<i2'), ('n', '<i2', 4)])); P = q['p']*1e-4; S = q['s']*1e-4
    sh = dict(re.findall(r'#define (\w+(?:\([\w,]*\))?) (.*)', json.loads((d / 'fit.json').read_text())['shader'])); num = lambda k: [float(x) for x in re.findall(r'-?\d*\.\d+|-?\d+', sh[k].split('(', 1)[1])]
    SP, HI, AR, suv = num('SPLIT'), num('HIGH'), num('ARCH'), 'SUV' in sh
    def box(k): return [float(x) for x in re.findall(r'[<>] (-?[\d.]+)', next(v for n, v in sh.items() if n.startswith(k + '_BOX')))]     # a from, a to, z from, z to
    trims = [np.asarray(Image.open(f).convert('RGB')).astype(int) for f in d.glob('trim*.png')]; paints = [np.asarray(Image.open(f).convert('RGB')).astype(int) for f in d.glob('paint*.png')]
    brow = None
    if not suv:
        a = np.linspace(0, 1.25, 400); z = eval(sh['BROW_Z(a)'].replace('max', 'np.maximum'), {'np': np, 'a': a}); brow = z.min() + .0035, z.max() + .0035

    def span(img, u, c):                                               # lowest and highest value a triangle can meet
        x0, x1 = int(u[:, 0].min()) - SLACK, int(u[:, 0].max()) + SLACK + 2; y0, y1 = int(u[:, 1].min()) - SLACK, int(u[:, 1].max()) + SLACK + 2
        x0, y0 = min(max(x0, 0), img[0].shape[1] - 1), min(max(y0, 0), img[0].shape[0] - 1); w = [i[y0:max(y1, y0 + 1), x0:max(x1, x0 + 1), c] for i in img]; return min(i.min() for i in w), max(i.max() for i in w)

    def group(t, pid):
        p, s = P[t], S[t]; x, ay, z = p[:, 0], np.abs(p[:, 1]), p[:, 2]
        cut = False
        for w in ('WHEEL_F', 'WHEEL_R'):
            cx, cz = num(w); r = np.hypot(x - cx, z - cz); dx, dz = max(x.min() - cx, cx - x.max(), 0), max(z.min() - cz, cz - z.max(), 0)
            if r.max() < AR[0] - .002 and ay.min() > .552 and z.max() < AR[1] - .002: return None
            cut |= dx*dx + dz*dz < (AR[0] + .002)**2 and ay.max() > .548 and z.min() < AR[1] + .002
        tops = {bool(v >= .70) for v in s}; near = np.abs(s - .70).min() < .0005
        if brow and x.max() > 1.715:
            over = {True} if z.min() > brow[1] + .001 else {False} if z.max() < brow[0] - .001 else {True, False}; tops = over if x.min() > 1.725 and np.arctan2(ay, x - 1.3).max() < 1.06 else tops | over      # 1.25 / 1.15 = 1.087
        proj = set()
        for top in tops:
            f, b = (SP[1], SP[3]) if top else (SP[0], SP[2])
            if x.max() >= f - .001: proj.add('a')
            if x.min() <= b + .001: proj.add('b')
            if x.min() < f + .001 and x.max() > b - .001: proj.add('t' if top else 's')
        cut |= len(proj) > 1 or len(tops) > 1 or near
        uv = {'s': ((x+2.56)*400, 620 - z*HI[0]), 't': ((x+2.56)*400, 650 + ay*400), 'a': (10 + np.arctan2(ay, np.maximum(.05, x-1.3))*700, 1700 - z*HI[1]), 'b': (1034 + np.arctan2(ay, np.maximum(.05, -1.3-x))*700, 1700 - z*HI[2])}
        ids = set(); lamp = False
        for k in proj:
            u = np.stack([uv[k][0], uv[k][1]*trims[0].shape[0]/1740], 1); g0, g1 = span(trims, u, 1); b0, b1 = span(trims, u, 2)
            if k == 's':
                if g1 > 126: ids.add(1)
                if g0 < 129 and b1 > 126: ids.add(3)
                if g0 < 129 and b0 < 129: ids.add(0)
            elif k == 't':
                if g1 > 126: ids.add(5)
                if g0 < 129 and b1 > 126: ids.add(6)
                if g0 < 129 and b0 < 129: ids.add(0)
            elif k == 'b': ids |= ({6} if b1 > 126 else set()) | ({0} if b0 < 129 else set())
            else: ids.add(0)
            if suv and x.max() > 1.48 and span(paints, u, 2)[1] > 1: lamp = True                        # the fog lamp
        if suv:
            for k, h in (('HL', True), ('TL', False)):
                c = [float(v) for v in re.findall(r'-?\d\.\d+', sh[k + '_AT'])]; a = c[0]*x + c[1]*ay; b = box(k)
                if (x.max() > 0) == h and proj & {'a', 'b'} and a.max() > b[0] - .01 and a.min() < b[1] + .01 and z.max() > b[2] - .01 and z.min() < b[3] + .01: lamp = True
        else:
            for k, h in (('HEAD', True), ('TAIL', False)):
                ahead = x.mean() > 0
                if ahead != h or (x.max() < SP[0] - .01 if h else x.min() > SP[2] + .01): continue
                a = np.arctan2(ay, np.maximum(.05, (x if h else -x) - 1.3))*1.15; b = box(k)
                if a.max() > b[0] - .01 and a.min() < b[1] + .01 and z.max() > b[2] - .01 and z.min() < b[3] + .01: lamp = True
        if pid and pid not in ids: return None
        if lamp: return 'L'
        return 'E' if cut or len(ids) > 1 else f'{ids.pop()}{proj.pop()}'

    more, kept = [], []
    for name, a, n in parts:
        if name not in PANEL: continue
        T = F[a:a+n].reshape(-1, 3); g = np.array([group(t, PANEL[name]) or '~' for t in T]); order = np.argsort(g, kind='stable'); F[a:a+n] = T[order].ravel()
        keys = sorted(set(g) - {'~'}); at = a
        for k in sorted(set(g)):
            c = int((g == k).sum())*3
            if k != '~': more.append((f'+{name[0]}{k}', at, c))
            at += c
        kept.append(f'{name}: ' + ', '.join(f'{k} {int((g == k).sum())}' for k in sorted(set(g))))
    with open(d / 'car.bin', 'wb') as o:
        o.write(struct.pack('<III', len(parts) + len(more), nv, ni))
        for n, a, c in parts + more: o.write(n.encode().ljust(8, b'\0') + struct.pack('<II', a, c))
        o.write(pts); o.write(F.tobytes())
    print('\n'.join(kept))
    from lighter import lighter
    lighter(folder)

if __name__ == '__main__': split(sys.argv[1])
