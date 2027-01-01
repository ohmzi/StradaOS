"""Builds the stylized 2018-2022 Accord: assets/car/car.bin (mesh) and paint.png / trim.png (what is drawn on it).
x = forward, y = left, z = up, metres, ground at 0. Run: python shape.py <output folder>"""
import sys, struct, numpy as np
from PIL import Image, ImageDraw, ImageFilter
OUT = sys.argv[1]
WF, WR, WZ, WRAD = 1.45, -1.38, 0.360, 0.360

def curve(pts):
    p = np.array(sorted(pts), float); X, Y = p[:, 0], p[:, 1]
    h = np.diff(X); d = np.diff(Y) / h; m = np.zeros(len(X)); m[0], m[-1] = d[0], d[-1]
    for i in range(1, len(X) - 1):                                   # monotone cubic: no overshoot
        if d[i-1] * d[i] > 0:
            w1, w2 = 2*h[i] + h[i-1], h[i] + 2*h[i-1]; m[i] = (w1 + w2) / (w1/d[i-1] + w2/d[i])
    def f(x):
        x = np.clip(x, X[0], X[-1]); i = np.clip(np.searchsorted(X, x) - 1, 0, len(h) - 1); t = (x - X[i]) / h[i]
        return (2*t**3 - 3*t**2 + 1)*Y[i] + (t**3 - 2*t**2 + t)*h[i]*m[i] + (3*t**2 - 2*t**3)*Y[i+1] + (t**3 - t**2)*h[i]*m[i+1]
    return f

# ── The body: a solid carved by a few curves read off photos of the 2018-2021 car (side, plan and end views) ──
Hood = curve([(2.45,.775),(2.36,.812),(2.25,.853),(2.05,.898),(1.6,.952),(1.2,.992),(1.0,1.012),(.8,.99),(.5,.955),(0,.955),(-.8,.968),(-1.3,.99),(-1.7,1.035),(-1.95,1.058),(-2.15,1.060),(-2.32,1.047),(-2.46,1.020),(-2.6,.975)])
Cabin = curve([(1.30,.84),(1.0,1.00),(.82,1.097),(.5,1.262),(.22,1.383),(0,1.430),(-.35,1.450),(-.75,1.437),(-1.1,1.388),(-1.45,1.298),(-1.8,1.176),(-2.05,1.075),(-2.3,.95)])
Wide = curve([(2.5,.905),(2.0,.913),(1.47,.924),(1.0,.915),(.2,.917),(-.7,.921),(-1.40,.931),(-1.9,.915),(-2.55,.885)])
Tuck = curve([(.12,.09),(.19,.050),(.25,.016),(.30,.006),(.340,.002),(.375,.020),(.45,.038),(.54,.030),(.64,.016),(.74,.009),(.800,.000),(.815,.004),(.86,.024),(.91,.046),(.96,.074),(1.02,.115),(1.10,.19)])       # how far the side leans in, by height
TuckF = curve([(.12,.09),(.19,.050),(.26,.016),(.34,.006),(.46,.004),(.60,.000),(.70,.003),(.765,.010),(.80,.026),(.85,.060),(.91,.125),(1.0,.24)])       # front wing
TuckR = curve([(.12,.09),(.20,.050),(.30,.014),(.45,.004),(.62,.000),(.655,.012),(.74,.010),(.83,.000),(.86,.006),(.93,.034),(1.0,.078),(1.06,.135),(1.12,.21)])
Nose = curve([(.12,2.20),(.17,2.275),(.215,2.335),(.27,2.352),(.33,2.350),(.42,2.372),(.55,2.386),(.655,2.390),(.755,2.378),(.79,2.352),(.83,2.30),(.88,2.20)])
NoseY = curve([(0,0),(.25,.010),(.45,.040),(.60,.090),(.72,.165),(.80,.250),(.86,.360),(.90,.50),(.95,.80)])
Tail = curve([(.12,2.28),(.20,2.37),(.27,2.425),(.40,2.462),(.55,2.484),(.635,2.490),(.665,2.462),(.80,2.446),(.90,2.446),(.97,2.440),(1.03,2.420),(1.10,2.37)])
TailY = curve([(0,0),(.25,.008),(.45,.032),(.60,.072),(.72,.135),(.80,.215),(.86,.325),(.90,.47),(.95,.78)])
Side = curve([(1.2,.76),(.9,.800),(.3,.835),(-.4,.842),(-1.0,.826),(-1.5,.778),(-1.9,.712),(-2.3,.64)])
FLOOR = .165
def smax(a, b, k): h = np.maximum(k - np.abs(a-b), 0) / k; return np.maximum(a, b) + h*h*k*.25
def smin(a, b, k): return -smax(-a, -b, k)
def mix(a, b, t): t = np.clip(t, 0, 1); t = t*t*(3-2*t); return a + (b-a)*t
from matplotlib.path import Path as MP
def inside(poly, a, z, soft):                                        # 0..1, soft edged, for shallow pockets
    p = np.array(poly); e = np.full(a.shape, 9.); q = np.roll(p, -1, 0)
    for (x0, y0), (x1, y1) in zip(p, q):
        dx, dy = x1-x0, y1-y0; t = np.clip(((a-x0)*dx + (z-y0)*dy) / (dx*dx+dy*dy+1e-12), 0, 1); e = np.minimum(e, np.hypot(a-x0-t*dx, z-y0-t*dy))
    i = MP(p).contains_points(np.stack([a.ravel(), z.ravel()], 1)).reshape(a.shape); return np.clip(e/soft, 0, 1) * i
GR = [(-.3,.655),(.56,.650),(.565,.60),(.475,.345),(.44,.33),(-.3,.33)]                    # grille, half, front view (y,z)
FOG = [(.565,.395),(.625,.455),(.90,.475),(.93,.40),(.90,.335),(.66,.325)]
PLATE = [(-.3,.815),(.27,.815),(.235,.675),(-.3,.675)]
def solid(x, y, z):                                                  # < 0 inside
    y = np.abs(y); rf, rr = np.hypot(x-WF, z-WZ), np.hypot(x-WR, z-WZ)
    t = mix(mix(Tuck(z), TuckF(z), (x-.75)/.55), TuckR(z), (-1.05-x)/.5)
    flare = .013 * (np.exp(-((rf-.420)/.060)**2) + np.exp(-((rr-.420)/.060)**2)) * np.clip((z-.25)/.15, 0, 1)
    side = y - (Wide(x) - t + flare)
    cr = np.interp(x, [1.0, 1.7, 2.3], [.66, .575, .47]); d = y - cr      # crease on the hood
    drop = .020*(y/.7)**2 + np.where(x > .8, .5*(np.sqrt((d-.0)**2 + .012**2) + d) * np.interp(x, [.8,1.1,1.6,2.05], [0,.15,.15,0]), 0) + np.where(x < -1.6, .030*(y/.75)**4, 0)
    top = (z - (Hood(x) - drop)) * .97
    fr = x - (Nose(z) - NoseY(y))
    bk = -x - (Tail(z) - TailY(y) - .020*inside(PLATE, y, z, .02))
    kf = np.clip((x-1.5)/.5, 0, 1); low = smax(smax(smax(side, top, .04 + .05*kf), fr, .035 + .055*kf), bk, .035 + .06*np.clip((z-.86)/.12, 0, 1))
    low = smax(low, (FLOOR + .03*np.clip((np.abs(x)-1.9)/.5, 0, 1)) - z, .03)
    xs_ = x + np.where(x > 0, .15, -.10) * y*y * np.clip(np.abs(x+.3)/.6, 0, 1)
    slope = np.sqrt(1 + ((Cabin(xs_+.01) - Cabin(xs_-.01))/.02)**2)
    roof = (z - Cabin(xs_) + .055*(y/.6)**2.2) / slope
    h = np.maximum(z - .95, -.2); wall = (y - (Side(x) - .33*h - .42*h*np.abs(h))) * .93
    cab = smax(roof, wall, .10); cab = np.maximum(np.maximum(cab, .80 - z), np.maximum(x - 1.2, -x - 2.15))
    return smin(low, cab, .012 + .05*np.clip((-x-1.25)/.3, 0, 1)), roof - wall, cab - low
def normal(P, e=.0022):
    n = np.stack([solid(*(P + np.eye(3)[i]*e).T)[0] - solid(*(P - np.eye(3)[i]*e).T)[0] for i in range(3)], 1); g = np.linalg.norm(n, axis=1, keepdims=True) / (2*e)
    return n / np.maximum(1e-12, np.linalg.norm(n, axis=1, keepdims=True)), g
from skimage.measure import marching_cubes
D = .0205; X = np.arange(-2.55, 2.46, D); Y = np.arange(-.0, 1.0, D); Z = np.arange(.12, 1.50, D)
gx, gy, gz = np.meshgrid(X, Y, Z, indexing='ij'); vol = solid(gx.ravel(), gy.ravel(), gz.ravel())[0].reshape(gx.shape)
from scipy.ndimage import gaussian_filter, map_coordinates, spline_filter
fine, soft = gaussian_filter(vol, .9, mode='mirror'), gaussian_filter(vol, 3.4, mode='mirror')      # the same body with its dents pressed out
ramp = lambda v, a, b: np.clip((v-a)/(b-a), 0, 1)
gX, gY, gZ = gx, gy, gz
soften = np.maximum(ramp(gX, .95, 1.35)*ramp(gZ, .62, .74), ramp(-gX, 1.30, 1.55)*ramp(gZ, .90, .98)*ramp(-gZ, -1.16, -1.08)*ramp(gY, .5, .62))
vol = fine*(1-soften) + soft*soften; ORG = np.array([X[0], Y[0], Z[0]]); CO = spline_filter(vol, 3, mode='mirror')
F3 = lambda Q: map_coordinates(CO, ((Q - ORG)/D).T, order=3, mode='mirror', prefilter=False)
def slope(Q, e=.011): return np.stack([F3(Q + np.eye(3)[i]*e) - F3(Q - np.eye(3)[i]*e) for i in range(3)], 1) / (2*e)
P, tri, _, _ = marching_cubes(vol, 0, spacing=(D, D, D)); P = P + ORG
for _ in range(4):                                                   # pull every point exactly onto the surface
    g = slope(P); edge = P[:, 1] < 1e-6; P = P - g * np.clip(F3(P)[:, None] / np.maximum((g*g).sum(1, keepdims=True), .1), -.01, .01); P[edge, 1] = 0
N = slope(P); N[P[:, 1] < 1e-6, 1] = 0; N /= np.linalg.norm(N, axis=1, keepdims=True)
_, rw, cl = solid(*P.T)
isTop = np.where(cl < 0, np.clip(rw/.05 + .5, 0, 1), np.clip((N[:, 2] - .62)/.24 + .5, 0, 1))      # painted from above or from the side
isTop = np.where((cl >= 0) & (P[:, 0] < .97) & (P[:, 0] > -1.6) & (P[:, 1] > .705), 0, isTop)
lampTop = np.interp(np.arctan2(P[:, 1], P[:, 0]-1.3), [0, .30, .55, .80, 1.05, 1.2], [.762, .764, .776, .790, .806, .806])
isTop = np.where((P[:, 0] > 1.78) & (P[:, 1] > .48) & (P[:, 2] < lampTop), 0, isTop)                # the headlight is drawn from the front, up to its brow
half = np.concatenate([P, N, (.4 + .6*isTop)[:, None]], 1).astype('f4')
t = half[tri]; c = np.cross(t[:,1,:3]-t[:,0,:3], t[:,2,:3]-t[:,0,:3]); bad = (c * t[:,:,3:6].sum(1)).sum(1) < 0; tri = tri.copy(); tri[bad] = tri[bad][:, ::-1]
ok = np.linalg.norm(c, axis=1) > 1e-9; tri = tri[ok]
bv, bf = half, tri                                                     # only the left half: the right one is the same, mirrored when drawn
def grid_mesh(P, sec, flip=False):
    du = np.gradient(P, axis=0); dv = np.gradient(P, axis=1); n = np.cross(du, dv)
    n /= np.maximum(1e-9, np.linalg.norm(n, axis=2, keepdims=True))
    a, b = P.shape[:2]; I = np.arange(a*b).reshape(a, b)
    q = np.stack([I[:-1,:-1], I[1:,:-1], I[1:,1:], I[:-1,:-1], I[1:,1:], I[:-1,1:]], -1).reshape(-1, 3)
    return np.concatenate([P.reshape(-1,3), n.reshape(-1,3), sec.reshape(-1,1)], 1).astype('f4'), q
V, F = [], []; PARTS = []; base = 0
def add(name, v, f):
    global base
    s = sum(len(x) for x in F)*3; V.append(v); F.append(f + base); base += len(v); PARTS.append((name, s, len(f)*3))
add('body', bv, bf)
def sub(name, test):                                                 # pieces of the same skin that can move on their own: same points, their own triangles
    f = bf[test(bv[bf][:, :, :3].mean(1))]; PARTS.append((name, sum(len(x) for x in F)*3, len(f)*3)); F.append(f)
sub('front', lambda c: (c[:,0] < 1.05) & (c[:,0] > -.42) & (c[:,1] > .5) & (c[:,2] < 1.42))
sub('rear', lambda c: (c[:,0] < -.1) & (c[:,0] > -1.4) & (c[:,1] > .5) & (c[:,2] < 1.42))
sub('hood', lambda c: (c[:,0] > .9) & (c[:,2] > .74))
sub('trunk', lambda c: (c[:,0] < -1.7) & (c[:,2] > .62) & (c[:,1] < .8))

def lathe(prof, n=48, axis='y'):                                     # prof: (along axis, radius)
    a = np.linspace(0, 2*np.pi, n+1); P = np.array([[(r*np.cos(t), y, r*np.sin(t)) for t in a] for y, r in prof]); return P
def wheel():                                                         # sec tells what it is made of: 0 tyre, .3 barrel, .5 bright face, .6 dark flank, .8 disc, .9 cap
    r = WRAD; out = []
    def ring(prof, mat):
        P = lathe(prof, 56); v, f = grid_mesh(P, np.full(P.shape[:2], mat)); c = v[f][:,:,:3].mean(1)
        g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3]); bad = (g*v[f][:,:,3:6].mean(1)).sum(1) < 0; f = f.copy(); f[bad] = f[bad][:, ::-1]; out.append((v, f)); return v, f
    ring([(-.130,.20),(-.142,.27),(-.140,.318),(-.124,.349),(-.095,r),(.095,r),(.124,.349),(.140,.318),(.143,.278),(.134,.247),(.118,.238)], 0)
    v, f = out[0]; c = np.concatenate([v[:, :1]*0, v[:, 1:2], v[:, :1]*0], 1); n = v[:, 3:6]; o = (v[:, :3] - c*.0) * [1, 1.2, 1]
    if (n*o).sum(1).mean() < 0: v[:, 3:6] *= -1; out[0] = (v, f[:, ::-1])
    for prof, mat in (([(.118,.238),(.124,.234),(.121,.224),(.112,.221)], .5), ([(.112,.221),(.02,.214),(-.03,.205),(-.03,.02)], .3), ([(.030,.150),(.030,.05)], .8), ([(.098,.034),(.108,.030),(.111,.018),(.111,1e-4)], .9)):
        v, f = ring(prof, mat)
        if v[:, 4].mean() < 0 and mat != .3 or mat == .3 and v[:, 4].mean() < 0: v[:, 3:6] *= -1; out[-1] = (v, f[:, ::-1])
    T = np.linspace(0, 1, 9)                                         # five pairs of slim spokes, opening towards the rim and dished in the middle
    for k in range(5):
        for sg in (-1, 1):
            rows = []
            for t in T:
                rr = .020 + t*.207; a = 2*np.pi*k/5 + np.pi/2 + sg*(.36*(1-t)**3 + .085 + .150*t); w = .0165 + .006*(1-t)**2 + .003*t; yf = .098 - .022*np.sin(np.pi*min(1, t*1.02))**.8 + .014*t
                er, et = np.array([np.cos(a), 0, np.sin(a)]), np.array([-np.sin(a), 0, np.cos(a)]); up = np.array([0, 1., 0])
                rows.append([er*rr - et*(w+.004) + up*(yf-.055), er*rr - et*w + up*(yf-.004), er*rr - et*(w-.005) + up*yf, er*rr + et*(w-.005) + up*yf, er*rr + et*w + up*(yf-.004), er*rr + et*(w+.004) + up*(yf-.055)])
            R = np.array(rows)
            for a0, a1, mat in ((0, 2, .6), (1, 5, .5), (4, 6, .6)):
                P = R[:, a0:a1]; v, f = grid_mesh(P, np.full(P.shape[:2], mat)); mid = R[len(T)//2].mean(0) - [0, .06, 0]
                if ((v[:, :3] - mid) * v[:, 3:6]).sum(1).mean() < 0: v[:, 3:6] *= -1; f = f[:, ::-1]
                g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
                if (g*v[f][:,:,3:6].mean(1)).sum() < 0: f = f[:, ::-1]
                out.append((v, f))
    vs, fs, b = [], [], 0
    for v, f in out: vs.append(v); fs.append(f + b); b += len(v)
    return np.concatenate(vs), np.concatenate(fs)
add('wheel', *wheel())
def blob(cx, cy, cz, rx, ry, rz, p=3.2, n=20):                       # rounded box
    a = np.linspace(-np.pi/2, np.pi/2, n); b = np.linspace(-np.pi, np.pi, 2*n); s = lambda v: np.sign(v)*np.abs(v)**(2/p)
    P = np.array([[(cx + rx*s(np.cos(i))*s(np.cos(j)), cy + ry*s(np.cos(i))*s(np.sin(j)), cz + rz*s(np.sin(i))) for j in b] for i in a])
    v, f = grid_mesh(P, np.zeros(P.shape[:2])); c = v[:, :3] - [cx, cy, cz]; n0 = c / [rx**2, ry**2, rz**2]; n0 = np.sign(n0)*np.abs(c/[rx,ry,rz])**(p-1)/[rx,ry,rz]
    n0 /= np.maximum(1e-9, np.linalg.norm(n0, axis=1, keepdims=True)); v[:, 3:6] = n0
    t = v[f]; g = np.cross(t[:,1,:3]-t[:,0,:3], t[:,2,:3]-t[:,0,:3]); bad = (g * t[:,:,3:6].mean(1)).sum(1) < 0; f = f.copy(); f[bad] = f[bad][:, ::-1]
    return v, f
def tilt(m, ax, ang):                                                # lean back around y at point ax
    v, f = m; c, s = np.cos(ang), np.sin(ang); R = np.array([[c,0,s],[0,1,0],[-s,0,c]]); v = v.copy(); v[:,:3] = (v[:,:3]-ax) @ R.T + ax; v[:,3:6] = v[:,3:6] @ R.T; return v, f
def join(ms):
    vs, fs, b = [], [], 0
    for v, f in ms: vs.append(v); fs.append(f + b); b += len(v)
    return np.concatenate(vs), np.concatenate(fs)
def mirror():                                                        # a sculpted shell: rounded ahead, flat where the glass is, slimmer outwards
    U = np.concatenate([np.linspace(0, .12, 6), np.linspace(.16, .70, 14), 1 - .30*np.cos(np.linspace(.12, np.pi/2, 12))]); A = np.linspace(0, 2*np.pi, 49); rows = []
    for u in U:
        c_ = min(1, (1 - max(0, (.12-u)/.12)**2.4)**(1/2.4)) * (1 - max(0, (u-.66)/.34)**2.6)**(1/2.2) if u < 1 else 0; c_ = max(c_, 1e-3)
        h = .064*(1 - .22*u**1.6)*c_; d = .118*(1 - .30*u)*(.35 + .65*c_)*max(c_, .02)**.35; bk = .560 - .030*u; zc = 1.010 + .016*u
        co, si = np.cos(A), np.sin(A); x = bk + np.where(co > 0, d*np.abs(co)**.85, -.010*np.abs(co)**.30*c_); z = zc + h*np.sign(si)*np.abs(si)**.82*(1 - .10*np.clip(co, 0, 1)); z = np.where(si < 0, zc + (z-zc)*.86, z)
        rows.append(np.stack([x, np.full(49, .905 + .225*u), z], 1))
    P = np.array(rows); v, f = grid_mesh(P, np.full(P.shape[:2], .5)); cen = np.array([.60, 1.01, 1.01])
    if ((v[:, :3]-cen)*v[:, 3:6]).sum(1).mean() < 0: v[:, 3:6] *= -1; f = f[:, ::-1]
    g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    if (g*v[f][:,:,3:6].mean(1)).sum() < 0: f = f[:, ::-1]
    return v, f
ft = blob(.622, .885, .958, .046, .075, .015, 3.2, 10); ft2 = blob(.625, .935, .972, .030, .030, .022, 2.6, 8); add('mirror', *join([mirror(), ft, ft2]))
seats = []
for sg in (1, -1):
    seats += [blob(.02, sg*.38, .47, .27, .25, .09), tilt(blob(-.27, sg*.38, .78, .075, .24, .32), np.array([-.27, 0, .5]), -.32), tilt(blob(-.40, sg*.38, 1.13, .05, .13, .085), np.array([-.40,0,1.1]), -.25)]
seats += [blob(-.92, 0, .47, .27, .64, .09), tilt(blob(-1.2, 0, .78, .08, .64, .30), np.array([-1.2,0,.5]), -.42)]
add('seats', *join(seats))
add('cabin', *join([blob(.74, 0, .82, .20, .60, .13), blob(-.1, 0, .30, .95, .62, .05), blob(.30, 0, .52, .55, .11, .14)]))
b_ = np.array([[[x, y, .006] for y in np.linspace(0, .95, 4)] for x in np.linspace(-1.7, 2.5, 6)]); add('beam', *grid_mesh(b_, np.zeros(b_.shape[:2])))       # light on the road
h_ = np.array([[[0, y, z] for z in (-1., 1.)] for y in (-1., 1.)]); add('halo', *grid_mesh(h_, np.zeros((2, 2))))
wl = [blob(1.0, 0, .50, .06, .80, .35), blob(1.45, 0, .45, .50, .60, .33), blob(-1.36, 0, .45, .43, .60, .28)]
for v_, f_ in wl: v_[:, 6] = .5                                      # black behind the wheels
add('wells', *join(wl))
# under the hood and in the trunk. sec picks the material: .5 black, .6 metal, .7 orange, .75 red, .8 plastic, .85 carpet, .9 blue, .95 yellow, 1 lamp
def part(cx, cy, cz, rx, ry, rz, mat, p=4.5, n=9):
    v, f = blob(cx, cy, cz, rx, ry, rz, p, n); v[:, 6] = mat; return v, f
def tube(pts, r, mat, n=8):                                          # a hose or cable through points
    q = np.array([np.array(a, float) for a in spl3(pts)]); t = np.gradient(q, axis=0); t /= np.linalg.norm(t, axis=1, keepdims=True)
    a = np.cross(t, [0, 0, 1.]); a /= np.maximum(1e-6, np.linalg.norm(a, axis=1, keepdims=True)); b = np.cross(a, t); an = np.linspace(0, 2*np.pi, n+1)
    N = np.cos(an)[None, :, None]*a[:, None] + np.sin(an)[None, :, None]*b[:, None]; P = q[:, None] + N*r; v, f = grid_mesh(P, np.full(P.shape[:2], mat)); v[:, 3:6] = N.reshape(-1, 3)
    g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3]); return (v, f[:, ::-1]) if (g*v[f][:,:,3:6].mean(1)).sum() < 0 else (v, f)
def spl3(p, n=7):
    p = [np.array(a, float) for a in p]; N = len(p); r = []
    for i in range(N-1):
        a, b, c, d = p[max(i-1,0)], p[i], p[i+1], p[min(i+2,N-1)]
        for t in np.arange(n)/n: r.append(.5*((2*b) + (c-a)*t + (2*a-5*b+4*c-d)*t*t + (3*b-a-3*c+d)*t**3))
    return r + [p[-1]]
bay = [part(1.62, 0, .745, .58, .66, .03, .5), part(2.11, 0, .80, .085, .57, .022, .8), part(1.10, 0, .87, .05, .64, .05, .5),
       part(1.62, -.20, .835, .235, .235, .055, .8, 5, 11), part(1.62, -.20, .888, .19, .030, .010, .6), part(1.62, -.33, .884, .17, .010, .007, .5), part(1.62, -.07, .884, .17, .010, .007, .5), part(1.74, -.20, .897, .022, .022, .004, .75, 3),
       part(1.58, .245, .845, .185, .135, .062, .6, 6, 11)] + [part(1.58, .245+k*.05, .906, .15, .008, .010, .6) for k in (-2, -1, 0, 1, 2)]
bay += [tube([(1.76, .16, .86), (1.86, .13, .865), (1.90, .03, .85), (1.84, -.05, .81)], .016, .7), tube([(1.76, .21, .86), (1.90, .19, .865), (1.95, .04, .845), (1.88, -.08, .80)], .016, .7), tube([(1.76, .26, .86), (1.94, .25, .86), (2.00, .05, .84), (1.92, -.10, .79)], .016, .7),
        part(1.32, .50, .85, .115, .085, .075, .8, 7), part(1.26, .47, .930, .018, .018, .012, .75, 3), part(1.38, .53, .930, .018, .018, .012, .5, 3),
        part(1.90, .45, .82, .13, .115, .050, .8, 5), tube([(1.84, .40, .86), (1.72, .44, .885), (1.50, .43, .90), (1.42, .22, .90), (1.40, -.02, .885), (1.46, -.12, .87)], .036, .5, 10),
        part(1.93, -.47, .82, .10, .10, .045, .8, 5), part(1.95, -.50, .872, .032, .032, .014, .9, 3), part(1.86, -.42, .872, .020, .020, .012, .95, 3), part(1.45, -.30, .897, .026, .026, .012, .95, 3), part(1.36, -.52, .86, .085, .085, .035, .6, 3), part(1.36, -.52, .90, .030, .030, .014, .5, 3),
        tube([(2.08, -.30, .825), (1.95, -.25, .86), (1.84, -.28, .85)], .024, .5), tube([(1.20, -.60, .88), (1.20, -.20, .915), (1.20, .30, .915), (1.22, .55, .88)], .012, .6)]
boot = [part(-2.10, 0, .585, .34, .62, .022, .85, 7), part(-1.83, 0, .78, .028, .62, .22, .85, 7), part(-2.02, .60, .745, .20, .035, .17, .85, 6), part(-2.02, -.60, .745, .20, .035, .17, .85, 6),
        part(-2.385, 0, .655, .040, .52, .022, .5, 5), part(-2.392, 0, .680, .018, .50, .006, .6), part(-2.10, 0, .609, .26, .0035, .002, .5), part(-2.30, 0, .612, .020, .055, .006, .5),
        part(-1.95, .56, .69, .020, .010, .020, .6, 3), part(-1.95, -.56, .69, .020, .010, .020, .6, 3), part(-2.16, .56, .69, .020, .010, .020, .6, 3), part(-2.16, -.56, .69, .020, .010, .020, .6, 3),
        part(-2.05, .568, .84, .055, .010, .016, 1.0, 5)]
add('bay', *join(bay)); add('boot', *join(boot))
g_ = np.array([[[x, y, .004] for y in np.linspace(0, 1.45, 8)] for x in np.linspace(-3, 3, 24)]); add('ground', *grid_mesh(g_, np.zeros(g_.shape[:2])))
ring = lathe([(.0+.018*np.cos(t), .175+.018*np.sin(t)) for t in np.linspace(0, 2*np.pi, 9)], 36); rv, rf = grid_mesh(ring, np.zeros(ring.shape[:2]))
rot = np.array([[0,1,0],[1,0,0],[0,0,1.]]); rv[:,:3] = rv[:,:3] @ rot.T; rv[:,3:6] = rv[:,3:6] @ rot.T
rv, rf = tilt((rv, rf), np.zeros(3), .42); rv[:,:3] += [.44, .38, .86]; add('steer', rv, rf)

v = np.concatenate(V).astype('<f4'); f = np.concatenate(F).astype('<u2'); assert len(v) < 65536, len(v)
q = np.zeros(len(v), dtype=[('p','<i2',3),('s','<i2'),('n','<i2',3),('z','<i2')])
q['p'] = np.round(v[:,:3]*10000); q['s'] = np.round(v[:,6]*10000); q['n'] = np.round(np.clip(v[:,3:6],-1,1)*32767)
with open(OUT + '/car.bin', 'wb') as o:
    o.write(struct.pack('<III', len(PARTS), len(v), f.size))
    for n, s, c in PARTS: o.write(n.encode().ljust(8, b'\0') + struct.pack('<II', s, c))
    o.write(q.tobytes()); o.write(f.tobytes())
print('vertices', len(v), 'triangles', len(f), [p[0] for p in PARTS])

# ── what is drawn on it. One sheet, 2048 x 2048: side (x,z) 0-640, top (x,|y|) 640-1070, front (angle,z) and rear below ──
K = 4; W = 2048
def sheet(): return Image.new('RGB', (W, W), 0)
class Lay:
    def __init__(s): s.i = Image.new('L', (W*K//2, W*K//2), 0); s.d = ImageDraw.Draw(s.i); s.k = K/2
    def poly(s, pts, v=255): s.d.polygon([(a*s.k, b*s.k) for a, b in pts], fill=v)
    def line(s, pts, w, v=255):
        s.d.line([(a*s.k, b*s.k) for a, b in pts], fill=v, width=max(1, int(w*s.k)), joint='curve')
        r = w*s.k/2
        for a, b in (pts[0], pts[-1]): s.d.ellipse((a*s.k-r, b*s.k-r, a*s.k+r, b*s.k+r), fill=v)
    def dot(s, p, r, v=255): s.d.ellipse(((p[0]-r)*s.k, (p[1]-r)*s.k, (p[0]+r)*s.k, (p[1]+r)*s.k), fill=v)
    def out(s): return s.i.resize((W, W), Image.LANCZOS)
def spl(p, closed=False, n=14):                                      # smooth line through points
    p = [np.array(a, float) for a in p]; N = len(p); r = []
    for i in range(N if closed else N-1):
        a, b, c, d = (p[(i-1) % N], p[i], p[(i+1) % N], p[(i+2) % N]) if closed else (p[max(i-1,0)], p[i], p[i+1], p[min(i+2,N-1)])
        for t in np.arange(n)/n: r.append(tuple(.5*((2*b) + (c-a)*t + (2*a-5*b+4*c-d)*t*t + (3*b-a-3*c+d)*t**3)))
    if not closed: r.append(tuple(p[-1]))
    return r
def rnd(p, r):                                                       # polygon with rounded corners, r in sheet pixels (or one per corner)
    p = [np.array(a, float) for a in p]; n = len(p); out = []
    for i in range(n):
        a, b, c = p[i-1], p[i], p[(i+1) % n]; R = r[i] if isinstance(r, (list, tuple)) else r; la, lc = np.linalg.norm(a-b), np.linalg.norm(c-b)
        q0, q1 = b + (a-b)/la*min(R, la*.48), b + (c-b)/lc*min(R, lc*.48)
        out += [tuple(q0*(1-t)**2 + b*2*t*(1-t) + q1*t*t) for t in np.linspace(0, 1, 12)]
    return out
SD = lambda P: [((x+2.56)*400, 620-z*400) for x, z in P]            # side
TP = lambda P: [((x+2.56)*400, 650+y*400) for x, y in P]            # top, y = distance from the centre line
FR = lambda P: [(10+a*700, 1700-z*600) for a, z in P]               # front: a = angle round the nose
RR = lambda P: [(1034+a*700, 1700-z*600) for a, z in P]             # rear
glass, black, lamp, chrome, open1, open2 = [Lay() for _ in range(6)]
# side
top_line = [(.70,1.035),(.50,1.135),(.25,1.245),(.0,1.312),(-.35,1.345),(-.75,1.330),(-1.05,1.272),(-1.30,1.175),(-1.50,1.075)]
up = spl(top_line); dn = spl([(-1.50,1.075),(-1.42,1.058),(-1.18,1.022),(-.9,1.004),(-.3,.990),(.3,.978),(.72,.966),(.80,.972)]); dlo = up + dn[1:]
glass.poly(SD(dlo)); chrome.line(SD([(.80,.975)] + up), 6.5)
chrome.line(SD(spl([(-1.30,1.175),(-1.42,1.112),(-1.51,1.066)])), 9)
black.poly(SD([(-.215,.985),(-.305,.985),(-.36,1.35),(-.285,1.35)])); black.poly(SD([(-1.075,1.005),(-1.125,1.012),(-1.175,1.232),(-1.115,1.250)])); black.poly(SD([(.80,.966),(.60,.966),(.60,1.07)]))
black.line(SD(dn), 3.5)
fd = spl([(.90,.93),(.935,.80),(.935,.55),(.905,.38),(.885,.325)]) + spl([(.885,.325),(.3,.300),(-.22,.297)])[1:] + [(-.235,.6),(-.25,.98),(-.322,1.362)] + spl([(-.322,1.362),(.0,1.330),(.255,1.262),(.51,1.150),(.72,1.043),(.83,.975),(.90,.93)])[1:]
rd = spl([(-.22,.297),(-.70,.297),(-.905,.325),(-.985,.50),(-1.06,.64),(-1.155,.765),(-1.205,.90),(-1.195,1.02),(-1.215,1.13),(-1.245,1.208)]) + spl([(-1.245,1.208),(-1.05,1.290),(-.75,1.347),(-.322,1.362)])[1:] + [(-.25,.98),(-.235,.6)]
for d, m in ((fd, open1), (rd, open2)): m.poly(SD(d)); black.line(SD(d + d[:1]), 3)
for x, z in ((-.085,.838), (-.955,.852)):                                # handle: a small cup with a bar over it
    black.poly(SD(spl([(x-.075,z-.004),(x,z+.022),(x+.075,z-.004),(x,z-.032)], True, 8)), 130); chrome.line(SD([(x-.092,z+.004),(x+.092,z)]), 7.5, 200)
black.line(SD(spl([(1.92,.455),(1.905,.60),(1.90,.70)])), 2.4); black.line(SD(spl([(-1.86,.45),(-1.90,.56),(-1.98,.645)])), 2.4)
for x in (WF, WR): black.dot(SD([(x, WZ)])[0], .405*400)
black.poly(SD([(1.05,.10),(1.05,.215),(-.98,.215),(-.98,.10)])); fz = [(-1.62,.90),(-1.62,.79),(-1.75,.79),(-1.75,.90)]; black.line(SD(fz + fz[:1]), 2)
# top
ws = spl([(1.045,0),(1.035,.35),(.995,.56),(.935,.655)]) + spl([(.935,.655),(.90,.672),(.62,.648),(.30,.585)])[1:] + spl([(.30,.585),(.335,.30),(.345,0)])[1:]
bg = spl([(-1.10,0),(-1.085,.30),(-1.03,.520)]) + spl([(-1.03,.520),(-1.45,.535),(-1.83,.555)])[1:] + spl([(-1.83,.555),(-1.96,.36),(-1.99,0)])[1:]
glass.poly(TP(ws)); glass.poly(TP(bg)); black.line(TP(ws), 7); black.line(TP(bg), 6); black.poly(TP([(1.13,-.05)] + spl([(1.13,0),(1.118,.40),(1.085,.58),(1.02,.665)]) + spl([(.945,.672),(.985,.56),(1.03,.35),(1.045,0)]) + [(1.045,-.05)]))
sr = spl([(-.06,0),(-.06,.34),(-.075,.405),(-.13,.425),(-.50,.425),(-.555,.405),(-.57,.34),(-.57,0)], n=8); black.line(TP(sr), 5); glass.poly(TP(sr)); black.line(TP([(-.30,0),(-.30,.42)]), 0.1)
hd = [(1.13,-.05)] + spl([(1.13,0),(1.118,.40),(1.085,.62),(1.02,.715),(1.12,.742),(1.45,.738),(1.80,.715),(2.03,.665),(2.16,.55),(2.235,.36),(2.268,.18),(2.275,0)], n=12) + [(2.275,-.05)]; open1.poly(TP(hd)); black.line(TP(hd), 3.4)
tk = spl([(-2.03,0),(-2.01,.30),(-1.955,.50),(-1.945,.60),(-2.04,.645),(-2.20,.630),(-2.36,.575),(-2.52,.50)], n=12); open2.poly(TP(tk + [(-2.6,.50),(-2.6,0)])); black.line(TP(tk), 3.4)
black.poly(TP([(-.86,0),(-.90,.022),(-1.02,.030),(-1.045,0)]))
# ends: the drawing is wrapped round the corner by angle; points are given as (y,z) on the face or ('x',x,z) on the flank
def outline(z, back):
    a = np.linspace(0, 1.50, 400); lo, hi = np.zeros(400), np.full(400, 1.6); c0 = -1.3 if back else 1.3; sg = -1 if back else 1
    for _ in range(26):
        m = (lo+hi)/2; v = solid(c0 + sg*m*np.cos(a), m*np.sin(a), np.full(400, z))[0]; lo = np.where(v < 0, m, lo); hi = np.where(v < 0, hi, m)
    return a, c0 + sg*lo*np.cos(a), lo*np.sin(a)
CACHE = {}
def at(p, back):
    flank = len(p) == 3; z = p[-1]; k = (round(z, 2), back)
    if k not in CACHE: CACHE[k] = outline(*k)
    a, ox, oy = CACHE[k]
    if flank: sg = 1 if back else -1; return float(np.interp(sg*p[1], sg*ox[150:], a[150:])), z
    i = int(np.argmax(oy)); return float(np.interp(p[0], oy[:i+1], a[:i+1])), z
def wrap(P, back): return (RR if back else FR)([at(p, back) for p in P])
def smooth(q, closed=False, n=10): return spl(q, closed, n)
F_ = lambda P: wrap(P, False); B_ = lambda P: wrap(P, True)
gr_ = F_([(0,.700),(.60,.700),(.62,.604),(.566,.594),(.474,.330),(0,.326)]); black.poly(rnd(gr_, [1,10,16,16,26,1]))
black.poly(F_([(0,.262),(.30,.262),(.55,.258),(.70,.248),(.80,.232),('x',2.08,.205),('x',1.98,.17),(.70,.12),(0,.12)]))
wing = F_([(0,.748),(.20,.746),(.40,.738),(.56,.728),(.60,.716),(.56,.692),(.40,.672),(.20,.668),(0,.668)]); chrome.poly(wing)
a0, a1 = F_([(.572,.70)])[0][0], F_([('x',1.80,.775)])[0][0]; edge = lambda z0, z1, p: [(a0 + (a1-a0)*t, 1700 - 600*(z0 + (z1-z0)*t**p)) for t in np.linspace(0, 1, 40)]
lo_, hi_ = edge(.612, .762, 2.6), edge(.712, .776, 1.0); lo_[0] = (lo_[0][0] + 6, lo_[0][1])
def along(P, u):                                                     # point at u (0 inner end, 1 tip) of a smooth edge
    q = np.array(P); d = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(q, axis=0).T))]); d /= d[-1]; return np.array([np.interp(u, d, q[:, 0]), np.interp(u, d, q[:, 1])])
lens = lambda u, v: tuple(along(lo_, u)*(1-v) + along(hi_, u)*v)
path = lambda pts, n=16: [lens(a0+(b0-a0)*t, a1+(b1-a1)*t) for (a0, a1), (b0, b1) in zip(pts, pts[1:]) for t in np.linspace(0, 1, n)]
black.poly(lo_ + hi_[::-1])
chrome.line([(a, b-6) for a, b in hi_], 6)                                 # brow
lamp.line(path([(.055,.80),(.050,.30),(.085,.165),(.55,.150),(.93,.20)]), 8)           # daytime light: one line, turned up at the grille
for k in range(4):                                                   # four LED cells, each a little smaller
    u0, u1 = .135 + k*.155, .135 + k*.155 + .125; lamp.poly(path([(u0,.40),(u1,.40),(u1+.018,.80),(u0+.018,.80),(u0,.40)], 6), 120); lamp.line(path([(u0+.014,.66),(u1+.004,.66)], 6), 7, 235)
amb = path([(.775,.42),(.875,.45),(.885,.74),(.790,.76),(.775,.42)], 6); lamp.poly(amb, 190); chrome.d.polygon([(a*chrome.k, b*chrome.k) for a, b in amb], fill=255)
for z, w_ in ((.60,.53), (.53,.50), (.46,.475), (.395,.45)): chrome.line(F_([(0,z),(w_*.5,z-.002),(w_,z-.004)]), 5.5, 60)
b0, b1 = F_([(.585,.40)])[0][0], F_([('x',2.02,.42)])[0][0]; q = lambda t, z: (b0 + (b1-b0)*t, 1700 - 600*z)
black.poly(rnd([q(-.02,.392), q(.14,.458), q(.88,.468), q(1.0,.420), q(.88,.342), q(.16,.330)], [14,20,26,16,26,20]))
chrome.line(spl([q(.04,.306), q(.30,.303), q(.60,.309), q(.86,.322), q(1.0,.350)]), 4.5); lamp.line(spl([q(.27,.398), q(.47,.401), q(.68,.408)]), 7, 200)
# rear
cl_ = smooth(B_([(.450,.922),(.58,.934),(.70,.940)])) + smooth(B_([(.70,.940),('x',-2.29,.944),('x',-2.17,.940),('x',-2.095,.930)]))[1:] + smooth(B_([('x',-2.095,.930),('x',-2.16,.880),('x',-2.25,.832),(.80,.792),(.66,.778),(.462,.772)]))[1:]
lamp.poly(cl_); clear = B_([(.44,.893),(.60,.904),(.725,.906),(.762,.858),(.742,.818),(.60,.808),(.44,.803)]); clear = rnd(clear, 9); black.poly(clear, 255); chrome.poly(rnd(B_([(.462,.884),(.59,.894),(.705,.895),(.735,.858),(.72,.828),(.60,.819),(.468,.813)]), 7), 120)
lamp.d.polygon([(a*lamp.k, b*lamp.k) for a, b in clear], fill=0); black.line(cl_ + cl_[:1], 2.4)
black.line(smooth(B_([('x',-2.11,.905),('x',-2.19,.862),(.84,.818)])), 2.5, 160)
gate = B_([(0,.668),(.36,.668),(.47,.688),(.52,.735),(.535,.80),(.545,.90),(.55,.98)]); black.line(smooth(gate), 3.2); open2.poly([(1034,900)] + [(gate[-1][0]+8, 900)] + smooth(gate)[::-1])
black.line(smooth(B_([(0,1.040),(.35,1.036),(.55,1.020)])), 2.2, 150)
black.poly(rnd(B_([(0,.80),(.165,.80),(.165,.692),(0,.692)]), [1,8,8,1]), 200); black.line(smooth(B_([(0,.658),(.40,.658),(.70,.654),('x',-2.2,.648),('x',-1.99,.645)])), 2.4)
lamp.line(B_([(.52,.468),(.66,.470),(.78,.474)]), 7, 200)
black.poly(B_([(0,.300),(.50,.300),(.56,.345),(.80,.352),('x',-2.18,.33),('x',-2.10,.27),(.80,.235),(0,.225)])); chrome.poly(B_([(.575,.332),(.77,.338),(.755,.278),(.60,.272)])); black.poly(B_([(.592,.322),(.752,.327),(.740,.287),(.610,.283)]), 255)
chrome.d.polygon([(a*chrome.k, b*chrome.k) for a, b in B_([(.592,.322),(.752,.327),(.740,.287),(.610,.283)])], fill=0)
def ring(P, z, h):                                                   # a plain ring, no brand
    k = h/.1; o = lambda r: P([(r*1.12*np.sin(t)*k, z + r*np.cos(t)*k) for t in np.linspace(0, np.pi, 25)])
    black.poly(o(.054), 230); chrome.d.polygon([(a*chrome.k, b*chrome.k) for a, b in o(.054)], fill=0)
    chrome.line(o(.045), 6)
ring(F_, .672, .120); ring(B_, .888, .098)
for n, l in (('paint', (glass, black, lamp)), ('trim', (chrome, open1, open2))):
    a = np.array(Image.merge('RGB', [a.out() for a in l]).crop((0, 0, 2048, 1740)))
    for k in range(1, 13): a[650-k] = a[650+k]
    for e in (10, 1034):
        for k in range(1, 11): a[1072:, e-k] = a[1072:, e+k]              # no seam on the centre line
    im = Image.fromarray(a).resize((2048, 2048), Image.LANCZOS);      # square, as the graphics chip wants it
    im.save(f'{OUT}/{n}.png', optimize=True); print(n, im.size)
