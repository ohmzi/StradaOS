"""Builds the desert of the SUV's arrival: scene.bin, track.bin and its pictures. Everything is made up here, nothing is a photo.
Run: python desert.py <output folder> (that must exist)"""
import sys, numpy as np
from PIL import Image, ImageFile
from scipy.ndimage import gaussian_filter, map_coordinates
from mesh import *
import desert_track, desert_far as FAR, track as T
from desert_land import ground, nz, st, PATH_Y, HILL, STONES
ImageFile.MAXBLOCK = 1 << 24; OUT = sys.argv[1]; SUN = FAR.SUN; rng = np.random.default_rng(21)
def jpg(name, a, q=90): Image.fromarray((np.clip(a, 0, 1)*255 + .5).astype('u1')).save(f'{OUT}/{name}.jpg', quality=q, subsampling=0, optimize=True)
show = lambda c: np.sqrt(1 - np.exp(-1.35*np.maximum(c, 0)))

# ── grit and rock from near by: 3 m, repeats. red = how light, green and blue = its slope
n = 512; grit = noise(n, 50, 200, 1)*.40 + noise(n, 12, 60, 2)*.35 + noise(n, 3, 14, 3)*.25; peb = np.clip((gaussian_filter(noise(n, 20, 50, 4), 1, mode='wrap') - .60)*7, 0, 1); h = gaussian_filter(grit*.8 + peb*.35, .8, mode='wrap'); gx, gy = [(np.roll(h, -1, k) - np.roll(h, 1, k))*5.5 for k in (1, 0)]
jpg('tile', np.stack([np.clip((grit - .5)*1.6 + .5 + peb*.18, 0, 1), .5 + gx*.5, .5 - gy*.5], 2), 88)
# rock: 4 m, repeats: thin lying layers, broken by cracks into blocks
def cracks(n, cells, seed, tall=1., warp=.02):                            # how far from the nearest edge between two blocks, 0 in the crack; each block's own number
    from scipy.spatial import cKDTree
    r = np.random.default_rng(seed); p = r.random((cells, 2)); q = np.concatenate([p + [i, j] for i in (-1, 0, 1) for j in (-1, 0, 1)]); own = np.tile(r.random(cells), 9); y, x = np.mgrid[0:n, 0:n]/n; y = y + warp*(noise(n, 2, 30, seed + 1) - .5); x = x + warp*(noise(n, 2, 30, seed + 2) - .5)
    d, i = cKDTree(q*[tall, 1]).query(np.stack([(y % 1)*tall, x % 1], 2).reshape(-1, 2), k=2); return (d[:, 1] - d[:, 0]).reshape(n, n)*cells**.5, own[i[:, 0]].reshape(n, n)
e1, o1 = cracks(n, 30, 31, 2.1, .035); e2, o2 = cracks(n, 210, 41, 1.7, .02); lay = gaussian_filter(noise(n, 8, 200, 5), (.5, 9), mode='wrap'); lay = (lay - lay.mean())/lay.std(); c1 = np.exp(-(e1/.07)**2); c2 = np.exp(-(e2/.10)**2)*np.clip((noise(n, 1, 8, 9) - .42)*5, 0, 1)
h = lay*.050 + (o1 - .5)*.20 + (o2 - .5)*.07 - c1*.26 - c2*.12 + (noise(n, 2, 14, 6) - .5)*.6 + (grit - .5)*.26; h = gaussian_filter(h, .9, mode='wrap'); gx, gy = [(np.roll(h, -1, k) - np.roll(h, 1, k))*6.5 for k in (1, 0)]
jpg('rock', np.stack([np.clip(.55 + lay*.055 + (o1 - .5)*.16 + (o2 - .5)*.10 + (grit - .5)*.45 - c1*.34 - c2*.20, 0, 1), .5 + gx*.5, .5 - gy*.5], 2), 88); jpg('soft', noise(256, 1, 22, 17), 90)
W2, H2 = 3072, 460; town, _ = FAR.build(W2, H2); jpg('far', show(town), 90)

# ── what the car mirrors
m = 256; v, u = np.meshgrid(np.linspace(1, -1, m), np.linspace(-1, 1, m), indexing='ij'); rr = np.maximum(np.hypot(u, v), 1e-6); z = np.clip((1 - rr**2)/(1 + rr**2), 0, 1); k = np.sqrt(1 - z*z)/rr; dx, dy = u*k, v*k; az, ev = np.degrees(np.arctan2(dx, dy)), np.degrees(np.arcsin(z)); env = FAR.sky(az, ev)
fold = np.abs((az/60 + 1) % 4 - 2) - 1; i, j = np.clip((FAR.TOP - ev)/(FAR.TOP - FAR.FOOT)*H2, 0, H2 - 1).astype(int), np.clip((-fold*.5 + .5)*(W2 - 1), 0, W2 - 1).astype(int); env = np.where((ev < 15)[..., None], town[i, j], env)
env += (np.exp(-np.maximum(0, 1 - (dx*SUN[0] + dy*SUN[1] + z*SUN[2]))/.006)*3)[..., None]*np.array([1., .86, .62]); jpg('room', np.sqrt(np.clip(env, 0, 2.2)/2.2), 95)

# ── stones, plants
def ball(k):                                                              # an even ball of triangles
    t = (1 + 5**.5)/2; P = np.array([(-1,t,0),(1,t,0),(-1,-t,0),(1,-t,0),(0,-1,t),(0,1,t),(0,-1,-t),(0,1,-t),(t,0,-1),(t,0,1),(-t,0,-1),(-t,0,1)], float); F = np.array([(0,11,5),(0,5,1),(0,1,7),(0,7,10),(0,10,11),(1,5,9),(5,11,4),(11,10,2),(10,7,6),(7,1,8),(3,9,4),(3,4,2),(3,2,6),(3,6,8),(3,8,9),(4,9,5),(2,4,11),(6,2,10),(8,6,7),(9,8,1)])
    for _ in range(k):
        e = {}; Q = list(P); G = []
        def mid(a, b): q = (min(a, b), max(a, b)); return e[q] if q in e else (Q.append((P[a] + P[b])/2), e.__setitem__(q, len(Q) - 1), len(Q) - 1)[2]
        for a, b, c in F: x, y, w = mid(a, b), mid(b, c), mid(c, a); G += [(a,x,w), (b,y,x), (c,w,y), (x,y,w)]
        P = np.array(Q); F = np.array(G)
    return P/np.linalg.norm(P, axis=1, keepdims=True), F
BALLS = {k: ball(k) for k in (1, 2, 3)}
def boulder(size, fine, q):                                               # a ball with slices cut off: that leaves faces and edges, as broken rock has
    P, F = BALLS[fine]; cuts = q.normal(size=(15, 3)); cuts /= np.linalg.norm(cuts, axis=1, keepdims=True); far_ = q.uniform(.62, .98, 15); d = np.clip(P@cuts.T, 1e-3, None); r = np.minimum((far_/d).min(1), 1.08); r = r*(1 + .05*np.sin(P@q.normal(size=3)*5 + q.uniform(0, 6)) + .03*np.sin(P@q.normal(size=3)*11)); return P*r[:, None]*size, F
land = []; shade = []                                                     # shade: what throws a shadow, as tops of rounds: x, y, z, rx, ry, rz
def clear(x, y, r):                                                       # never in the way of the car, nor between it and the camera
    if np.hypot(x - 0, y) < 4.2 + r: return False
    if abs(y - PATH_Y) < 1.45 + r and x > 2: return False
    if np.hypot(x - 5.2, y) < 5.2 + 1.6 + r and np.hypot(x - 5.2, y) > 5.2 - 1.6 - r and x < 5.5 and y < .5: return False
    return not (y < -6.5 and -3 < x < 25 and r > .30)
rocks = []
for cx, cy, s0, cnt in ((13, -.6, 1.0, 7), (11.0, -2.6, .55, 6), (15.4, -2.5, .6, 6), (13.2, 4.5, 1.7, 7), (9.4, 1.8, .8, 6), (17.4, 2.2, 1.0, 6), (12.6, -7.6, .30, 9), (8.2, -7.6, .24, 7), (17.5, -7.9, .28, 7), (-7, 9, 1.0, 5), (24, 6, 1.5, 6), (3, 13, .9, 5), (-14, 15, 1.9, 6), (31, 12, 2.2, 5), (-9, -4, .4, 4), (26, -10, .5, 5), (21, -2, .5, 5)):
    for _ in range(cnt): rocks.append((cx + rng.normal(0, 1.5 + s0*.9), cy + rng.normal(0, 1.0 + s0*.8), s0*rng.uniform(.35, 1.15)))
for _ in range(230): rocks.append((rng.uniform(-16, 32), rng.uniform(-11, 16), .05 + .22*rng.random()**2.4))
S = Scene(); REDS = np.array([(.46,.165,.085), (.54,.225,.12), (.40,.135,.07), (.60,.29,.165)])
for x, y, r in rocks:
    if not clear(x, y, r): continue
    P, F = boulder(r, 3 if r > .8 else 2 if r > .16 else 1, rng); P *= np.array([1.15, 1.0, rng.uniform(.62, .95)]); a = rng.uniform(0, 6.3); c, s_ = np.cos(a), np.sin(a); P = P@np.array([[c, s_, 0], [-s_, c, 0], [0, 0, 1]]); gz = ground(x, y); P += [x, y, gz + r*.22]; land.append((P, F, REDS[rng.integers(4)]*rng.uniform(.85, 1.12), r)); shade.append((x, y, gz + r*.22, r*1.02, r*.95, r*.74))
def tube(path, rad, ribs=0, n=14):
    path = np.array(path, float); d = np.gradient(path, axis=0); d /= np.linalg.norm(d, axis=1, keepdims=True); side = np.cross(d, [0., 1., .03]); side /= np.linalg.norm(side, axis=1, keepdims=True); up = np.cross(side, d); a = np.linspace(0, 2*np.pi, n + 1); q = 1 + (.13*np.cos(a*ribs) if ribs else 0)
    P = path[:, None] + (side[:, None]*np.cos(a)[None, :, None] + up[:, None]*np.sin(a)[None, :, None])*(np.asarray(rad)[:, None]*q)[..., None]; return grid(P)
def saguaro(x, y, hgt, arms, q):
    z = ground(x, y) - .1; k = np.linspace(0, 1, 16); r0 = hgt*.052; rad = r0*np.where(k > .9, np.sqrt(np.clip(1 - ((k - .9)/.102)**2, .0, 1)), .82 + .36*k); out = [tube(np.c_[np.full(16, x), np.full(16, y), z + k*hgt], rad, 12, 36)]
    for a, at, L in arms:
        e = hgt*.115; t = np.linspace(0, 1, 16); bend = np.clip(t/.42, 0, 1)*np.pi/2; px = np.sin(bend)*e; pz = (1 - np.cos(bend))*e*.8 + np.clip((t - .42)/.58, 0, 1)*L*hgt; out.append(tube(np.c_[x + np.cos(a)*(px + r0*.5), y + np.sin(a)*(px + r0*.5), z + at*hgt + pz], r0*.74*np.where(t > .88, np.sqrt(np.clip(1 - ((t - .88)/.1225)**2, .0, 1)), 1), 9, 28))
    shade.extend((x, y, z + hgt*(.1 + .12*i), r0, r0, hgt*.12) for i in range(8)); return out
CACTI = [(6.6, 9.5, 5.4, [(.1, .42, .30), (3.0, .36, .36)]), (-10.5, 7.0, 4.4, [(2.8, .45, .26)]), (21.5, 10.5, 6.2, [(.0, .38, .34), (3.3, .48, .24), (1.5, .55, .2)]), (28, 3.2, 3.6, [(.2, .5, .22)]), (-3.5, 19, 5.5, [(3.1, .4, .3), (.2, .52, .2)]), (13.5, 24, 6.5, [(.1, .4, .3)]), (-21, 20, 5.8, [(.1, .4, .3), (3.1, .5, .2)]), (36, 20, 6.0, [(3., .42, .3)])]
green = []
for c in CACTI: green += [(P, F, np.array([.115, .165, .075])*rng.uniform(.9, 1.15)) for P, F in saguaro(*c, rng)]
def bush(x, y, r, col, q, n_):                                            # thin leaves from one root
    z = ground(x, y); a, b = q.uniform(0, 6.3, n_), q.uniform(.15, 1.25, n_); d = np.stack([np.cos(a)*np.sin(b), np.sin(a)*np.sin(b), np.cos(b)], 1); L = r*q.uniform(.65, 1.1, n_)[:, None]; s0 = np.cross(d, q.normal(size=(n_, 3))); s0 /= np.linalg.norm(s0, axis=1, keepdims=True); w = r*.075
    root = np.array([x, y, z - .01]) + d*L*.12; P = np.stack([root - s0*w*.5, root + d*L*.6 + s0*w, root + d*L, root + d*L*.6 - s0*w], 1).reshape(-1, 3); F = np.concatenate([np.array([(0,1,2), (0,2,3)]) + 4*i for i in range(n_)]); N = np.repeat(d*.75 + [0, 0, .45], 4, 0); N /= np.linalg.norm(N, axis=1, keepdims=True); tip = np.tile([.45, .9, 1.15, .9], n_)[:, None]; return P, F, N, np.array(col)*tip
plants = []
for _ in range(250):
    x, y = rng.uniform(-18, 36), rng.uniform(-10.5, 24); big = rng.random() < .55
    if clear(x, y, .5) and not (abs(x - HILL) < 3 and y < 6): plants.append(bush(x, y, rng.uniform(.28, .62) if big else rng.uniform(.18, .34), (.23, .23, .125) if big else (.52, .38, .17), rng, 46 if big else 20)); shade.append((x, y, ground(x, y) + .1, .22, .22, .22)) if big else None

# ── the ground, fine where the car drives; and what lies in the shade
cell = .1; gx0, gx1, gy0, gy1 = -20, 42, -18, 30; xs, ys = np.arange(gx0, gx1, cell), np.arange(gy0, gy1, cell); XX, YY = np.meshgrid(xs, ys); base = ground(XX, YY); H = base.copy()
for x, y, z_, rx, ry, rz in shade:
    a0, a1, b0, b1 = [int(np.clip((q - o)/cell, 0, l)) for q, o, l in ((x - rx, gx0, len(xs)), (x + rx + cell, gx0, len(xs)), (y - ry, gy0, len(ys)), (y + ry + cell, gy0, len(ys)))]; s_ = np.s_[b0:b1, a0:a1]; q = 1 - ((XX[s_] - x)/rx)**2 - ((YY[s_] - y)/ry)**2; H[s_] = np.where(q > 0, np.maximum(H[s_], z_ + rz*np.sqrt(np.clip(q, 0, 1))), H[s_])
k = SUN[2]/np.hypot(*SUN[:2]); ux, uy = SUN[:2]/np.hypot(*SUN[:2]); lit = np.ones_like(H)
for m_ in np.r_[np.arange(1, 30), np.arange(31, 70, 2), np.arange(74, 130, 4)]: S_ = np.roll(H, (-int(round(uy*m_)), -int(round(ux*m_))), (0, 1)); lit = np.minimum(lit, np.clip(1 - (S_ - base - .05 - m_*cell*k)/(.03 + .012*m_), 0, 1))
ao = np.clip(1 - np.clip(gaussian_filter(H, 5) - base, 0, 9)*.95 - np.clip(gaussian_filter(H, 18) - base, 0, 9)*.35, .25, 1)
at = lambda a, x, y: map_coordinates(a, [(np.asarray(y) - gy0)/cell, (np.asarray(x) - gx0)/cell], order=1, mode='nearest')
def sheet(name, X, Y, cut=None):
    Zz = ground(X, Y); P = np.stack([X, Y, Zz], 2); v_, f_ = grid(P, flip=True); e = .12; gx_, gy_ = (ground(X + e, Y) - ground(X - e, Y))/(2*e), (ground(X, Y + e) - ground(X, Y - e))/(2*e); N = np.stack([-gx_, -gy_, np.ones_like(gx_)], 2); N /= np.linalg.norm(N, axis=2, keepdims=True)
    steep = np.clip((1 - N[:,:,2] - .05)/.16, 0, 1); hill = np.clip((Zz - .25)/.5, 0, 1)*np.exp(-((X - HILL)/8)**4); rocky = np.clip(np.maximum(steep, hill*.85) + .5*(nz('b', X, Y, 17) > .32), 0, 1)
    layer = .5 + .5*np.sin(Zz*9 + 2.2*nz('a', X, Y, 30)); red = np.array([.47, .165, .082])*(1 - layer[..., None]) + np.array([.63, .285, .155])*layer[..., None]; sand = np.array([.60, .305, .165])*(1 + .16*nz('b', X, Y, 26) + .10*nz('a', X, Y, 60))[..., None]; C = sand*(1 - rocky[..., None]) + red*rocky[..., None]
    L = np.where((X > gx0) & (X < gx1) & (Y > gy0) & (Y < gy1), at(lit, X, Y), 1.); A = np.where((X > gx0) & (X < gx1) & (Y > gy0) & (Y < gy1), at(ao, X, Y), 1.)
    if cut is not None: c_ = v_[f_].mean(1); f_ = f_[~((c_[:,0] > cut[0]) & (c_[:,0] < cut[1]) & (c_[:,1] > cut[2]) & (c_[:,1] < cut[3]))]; use = np.unique(f_); back = np.full(len(v_), -1); back[use] = np.arange(len(use)); f_ = back[f_]; g = lambda q, w: q.reshape(-1, w)[use]
    else: g = lambda q, w: q.reshape(-1, w)
    S.add(name, g(P, 3), f_, g(N, 3), g(C, 3), w=g(L, 1), e=g(A, 1), a=g(rocky, 1))
near = (-14., 30., -13., 12.); X, Y = np.meshgrid(np.arange(near[0], near[1] + .01, .2), np.arange(near[2], near[3] + .01, .2)); sheet('near', X, Y)
ax_ = lambda lo, hi, a, b: np.unique(np.r_[np.arange(a, b + .1, 1.), a - np.geomspace(1, a - lo, 26), b + np.geomspace(1, hi - b, 26)]); X, Y = np.meshgrid(ax_(-120, 125, near[0], near[1]), ax_(-40, 125, near[2], near[3])); sheet('wide', X, Y, near)
def put(P, F, C, rocky, N=None):
    inside = (P[:,0] > gx0) & (P[:,0] < gx1) & (P[:,1] > gy0) & (P[:,1] < gy1); N = normals(P, F) if N is None else N; g = ground(P[:,0], P[:,1]); S.add('things', P, F, N, C, w=1., e=np.clip(.35 + (P[:,2] - g)*1.6, .35, 1), a=rocky)
for P, F, C, r in land: put(P, F, C, 1.)
for P, F, C in green: put(P, F, C, .25)
for P, F, N, C in plants: S.add('plants', P, F, N, C, w=np.repeat(at(lit, P[::4,0], P[::4,1])*.0 + 1., 4), e=1., a=0.)

# ── what the car leaves: tracks, dust and stones that jump away
t, hz, d = desert_track.track(); TWO = desert_track.TW
for side in (1, -1):
    for ax in (desert_track.AX, -desert_track.AX):
        i = np.arange(0, len(t), 40); c, q = np.cos(d['heading'][i]), np.sin(d['heading'][i]); w = np.stack([d['x'][i] + c*ax - q*side*TWO, d['y'][i] + q*ax + c*side*TWO], 1); go = np.r_[True, np.hypot(*np.diff(w, axis=0).T) > .004]; i, w, c, q = i[go], w[go], c[go], q[go]
        across = np.stack([-q, c], 1)*.105; P = np.stack([np.c_[w + across*o, ground(w[:,0] + across[:,0]*o, w[:,1] + across[:,1]*o) + .018] for o in (-1, 1)], 1); v_, f_ = grid(P); run = np.cumsum(np.r_[0, np.hypot(*np.diff(w, axis=0).T)]); S.add('marks', v_, f_, (0,0,1), np.repeat(np.c_[(run % 4)/4, 0*run, 0*run], 2, 0), w=np.repeat(t[i]/16, 2), e=np.tile([-1., 1.], len(i)), a=np.repeat(.85 - .35*np.clip(ground(w[:,0], w[:,1])/.5, 0, 1), 2))
def puffs(rows):                                                          # one square each, turned to the camera by puff.vert; the far ones first
    rows = sorted(rows, key=lambda p: -p[2]); P, N, C, w, e, a = [], [], [], [], [], []
    for t0, x, y, z, vx, vy, vz, size, life, seed in rows:
        for cx, cy in ((-1,-1), (1,-1), (1,1), (-1,1)): P.append((x, y, z)); w.append(t0/16); N.append((vx/6, vy/6, vz/6)); e.append(seed); C.append((cx*.5+.5, cy*.5+.5, size/4)); a.append(life/4)
    F = np.concatenate([np.array([(0,1,2), (0,2,3)]) + 4*i for i in range(len(rows))]); return P, F, N, C, w, e, a
rows = []; chips = []; acc = ac2 = 0.
bump = np.abs(np.gradient(T.smooth(d['touch'], .02, hz), axis=0)*hz).max(1)
for i in range(0, len(t), 20):
    v = d['speed'][i]; f_ = .25*np.clip(v/6, 0, 1) + .55*d['slip'][i]/1.5 + 1.15*d['lock'][i]*np.clip(v/2, 0, 1) + .25*np.clip(bump[i]/2, 0, 1)*(v > .5); acc += f_*.50; ac2 += (.9*d['slip'][i]/1.5 + .5*np.clip(bump[i] - .7, 0, 2) + .5*d['lock'][i]*(v > .7))*.33
    while acc > 1:
        acc -= 1; side, ax = rng.choice([-1, 1]), rng.choice([-1.45, -1.45, 1.2]); c, q = np.cos(d['heading'][i]), np.sin(d['heading'][i]); x, y = d['x'][i] + c*ax - q*side*.8, d['y'][i] + q*ax + c*side*.8; a = d['heading'][i] + np.pi + rng.normal(0, .6); u = rng.uniform(.4, 1.6) + .18*v
        if t[i] > 6.3: a = d['heading'][i] + rng.normal(0, 1.1); u *= 1.2      # braking: it runs on ahead of the car
        rows.append((t[i] + rng.uniform(0, .01), x, y, ground(x, y) + .18, u*np.cos(a) + .5, u*np.sin(a) + .1, rng.uniform(.25, .8), rng.uniform(.7, 1.7), rng.uniform(1.2, 2.5), rng.uniform(-1, 1)))
    while ac2 > 1:
        ac2 -= 1; side, ax = rng.choice([-1, 1]), rng.choice([-1.33, -1.33, 1.33]); c, q = np.cos(d['heading'][i]), np.sin(d['heading'][i]); x, y = d['x'][i] + c*(ax - .25) - q*side*.78, d['y'][i] + q*(ax - .25) + c*side*.78; a = d['heading'][i] + np.pi + rng.normal(0, .55); u = rng.uniform(.8, 3.6); chips.append((t[i], x, y, ground(x, y) + .05, u*np.cos(a), u*np.sin(a), rng.uniform(1.2, 3.6), rng.uniform(.018, .060)))
S.add('smoke', *puffs(rows)); tet = np.array([(1,1,1), (1,-1,-1), (-1,1,-1), (-1,-1,1)])/1.7
for t0, x, y, z_, vx, vy, vz, r in chips: P, F = flat(tet*(1 + rng.normal(0, .25, (4, 3))), np.array([(0,1,2), (0,3,1), (0,2,3), (1,3,2)])); S.add('chips', np.tile([x, y, z_], (12, 1)), F, np.tile([vx/6, vy/6, vz/6], (12, 1)), np.clip(P*.35 + .5, 0, 1), w=t0/16, e=rng.uniform(-1, 1), a=r*10)
print('puffs', len(rows), 'chips', len(chips)); S.save(OUT + '/scene.bin')
d = {k: np.asarray(v)[::T.SUB] for k, v in d.items() if np.ndim(v) == 1}; L = at(lit, d['x'], d['y']); L = T.smooth(L, .12, T.HZ)
for i, k in enumerate('RGB'): d['amb'+k] = np.full(len(L), (.62, .66, .72)[i]); d['key'+k] = (.35 + .65*L)*(2.9, 2.35, 1.75)[i]
for i, k in enumerate('XYZ'): d['key'+k] = np.full(len(L), SUN[i])
T.save(OUT + '/track.bin', d, int(desert_track.END*T.HZ))
