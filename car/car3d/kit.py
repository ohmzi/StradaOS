"""What the 3D cars share: curves, the skin pulled from a solid, round parts, the drawing sheet and the files the app reads.
Each car is a script of its own: shape.py (sedan) and suv.py. x = forward, y = left, z = up, metres, ground at 0."""
import json, os, struct, numpy as np
from PIL import Image, ImageDraw
from matplotlib.path import Path as MP
from skimage.measure import marching_cubes
from scipy.ndimage import gaussian_filter, map_coordinates, spline_filter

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
def smax(a, b, k): h = np.maximum(k - np.abs(a-b), 0) / k; return np.maximum(a, b) + h*h*k*.25
def smin(a, b, k): return -smax(-a, -b, k)
def mix(a, b, t): t = np.clip(t, 0, 1); t = t*t*(3-2*t); return a + (b-a)*t
def inside(poly, a, z, soft):                                        # 0..1, soft edged, for shallow pockets
    p = np.array(poly); e = np.full(a.shape, 9.); q = np.roll(p, -1, 0)
    for (x0, y0), (x1, y1) in zip(p, q):
        dx, dy = x1-x0, y1-y0; t = np.clip(((a-x0)*dx + (z-y0)*dy) / (dx*dx+dy*dy+1e-12), 0, 1); e = np.minimum(e, np.hypot(a-x0-t*dx, z-y0-t*dy))
    i = MP(p).contains_points(np.stack([a.ravel(), z.ravel()], 1)).reshape(a.shape); return np.clip(e/soft, 0, 1) * i
ramp = lambda v, a, b: np.clip((v-a)/(b-a), 0, 1)

def skin(solid, D, X, Y, Z, soft, top, calm=0):
    """The left half of the body (the right one is the same, mirrored when drawn): points with their direction and how they are painted, and triangles.
    soft(x,y,z): 0..1, where its dents are pressed out. top(P, N, rw, cl): 0..1, painted from the side or from above.
    calm: how far, in cells, the directions are evened out so that reflections run smooth."""
    gx, gy, gz = np.meshgrid(X, Y, Z, indexing='ij'); vol = solid(gx.ravel(), gy.ravel(), gz.ravel())[0].reshape(gx.shape)
    fine, smoothed = gaussian_filter(vol, .9, mode='mirror'), gaussian_filter(vol, 3.4, mode='mirror'); s = soft(gx, gy, gz)
    vol = fine*(1-s) + smoothed*s; ORG = np.array([X[0], Y[0], Z[0]]); CO = spline_filter(vol, 3, mode='mirror')
    F3 = lambda Q: map_coordinates(CO, ((Q - ORG)/D).T, order=3, mode='mirror', prefilter=False)
    def slope(Q, e=.011): return np.stack([F3(Q + np.eye(3)[i]*e) - F3(Q - np.eye(3)[i]*e) for i in range(3)], 1) / (2*e)
    P, tri, _, _ = marching_cubes(vol, 0, spacing=(D, D, D)); P = P + ORG
    for _ in range(4):                                                   # pull every point exactly onto the surface
        g = slope(P); edge = P[:, 1] < 1e-6; P = P - g * np.clip(F3(P)[:, None] / np.maximum((g*g).sum(1, keepdims=True), .1), -.01, .01); P[edge, 1] = 0
    N = slope(P); N[P[:, 1] < 1e-6, 1] = 0; N /= np.linalg.norm(N, axis=1, keepdims=True)
    if calm:
        fine = CO; CO = spline_filter(gaussian_filter(vol, calm, mode='mirror'), 3, mode='mirror'); n = slope(P, .016); CO = fine      # slope() reads CO
        n /= np.linalg.norm(n, axis=1, keepdims=True); N = N*.15 + n*.85; N[P[:, 1] < 1e-6, 1] = 0; N /= np.linalg.norm(N, axis=1, keepdims=True)
    _, rw, cl = solid(*P.T)
    half = np.concatenate([P, N, (.4 + .6*top(P, N, rw, cl))[:, None]], 1).astype('f4')
    t = half[tri]; c = np.cross(t[:,1,:3]-t[:,0,:3], t[:,2,:3]-t[:,0,:3]); bad = (c * t[:,:,3:6].sum(1)).sum(1) < 0; tri = tri.copy(); tri[bad] = tri[bad][:, ::-1]
    ok = np.linalg.norm(c, axis=1) > 1e-9; tri = tri[ok]
    return half, tri
def steps(*runs):                                                    # grid lines that stand closer where more happens: (from, to, spacing), ..., the spacing changes little by little
    x = runs[0][0]; end = runs[-1][1]; at = np.array([(a+b)/2 for a, b, _ in runs]); d = np.array([c for *_, c in runs]); out = [x]
    knots = np.concatenate([[a + min(.05, (b-a)*.3), b - min(.05, (b-a)*.3)] for a, b, _ in runs]); gap = np.repeat(d, 2)
    while x < end: x += np.interp(x, knots, gap); out.append(x)
    return np.array(out)
def skin_fine(solid, X, Y, Z, soft, top, press=.064, calm=1.8):
    """Like skin(), on grid lines that do not stand evenly (see steps): small creases get small triangles, a door gets large ones.
    press: how widely soft() presses out dents, in metres. calm: how far, in cells, the directions are evened out so that
    reflections run smooth; across an edge they are left alone."""
    ax = [np.asarray(a, float) for a in (X, Y, Z)]; n = [np.arange(len(a)) for a in ax]; gap = [np.gradient(a) for a in ax]
    vol = solid(*[g.ravel() for g in np.meshgrid(*ax, indexing='ij')])[0].reshape([len(a) for a in ax]); s = soft(*np.meshgrid(*ax, indexing='ij'))
    smoothed = gaussian_filter(vol, [press/np.median(g) for g in gap], mode='mirror'); fine = gaussian_filter(vol, .6, mode='mirror'); vol = fine*(1-s) + smoothed*s; CO = spline_filter(vol, 3, mode='mirror')
    F3 = lambda Q: map_coordinates(CO, [np.interp(Q[:, i], ax[i], n[i]) for i in range(3)], order=3, mode='mirror', prefilter=False)
    def slope(Q, k=.6):                                                  # measured over about one cell, whatever its size there
        o = []
        for i in range(3): e = np.interp(Q[:, i], ax[i], gap[i])*k; d = np.zeros_like(Q); d[:, i] = e; o.append((F3(Q + d) - F3(Q - d)) / (2*e))
        return np.stack(o, 1)
    P, tri, _, _ = marching_cubes(vol, 0); P = np.stack([np.interp(P[:, i], n[i], ax[i]) for i in range(3)], 1)
    for _ in range(4):
        g = slope(P); edge = P[:, 1] < 1e-6; P = P - g * np.clip(F3(P)[:, None] / np.maximum((g*g).sum(1, keepdims=True), .1), -.006, .006); P[edge, 1] = 0
    N = slope(P); N[P[:, 1] < 1e-6, 1] = 0; N /= np.linalg.norm(N, axis=1, keepdims=True); _, rw, cl = solid(*P.T)
    if calm:
        CO = spline_filter(gaussian_filter(vol, calm, mode='mirror'), 3, mode='mirror'); n = slope(P, .9); n[P[:, 1] < 1e-6, 1] = 0; n /= np.linalg.norm(n, axis=1, keepdims=True)      # slope() reads CO
        w = .85*ramp((N*n).sum(1), .78, .95)[:, None]; N = N*(1-w) + n*w; N /= np.linalg.norm(N, axis=1, keepdims=True)
    half = np.concatenate([P, N, (.4 + .6*top(P, N, rw, cl))[:, None]], 1).astype('f4')
    t = half[tri]; c = np.cross(t[:,1,:3]-t[:,0,:3], t[:,2,:3]-t[:,0,:3]); bad = (c * t[:,:,3:6].sum(1)).sum(1) < 0; tri = tri.copy(); tri[bad] = tri[bad][:, ::-1]
    return half, tri[np.linalg.norm(c, axis=1) > 1e-9]
def grid_mesh(P, sec, flip=False):
    du = np.gradient(P, axis=0); dv = np.gradient(P, axis=1); n = np.cross(du, dv)
    n /= np.maximum(1e-9, np.linalg.norm(n, axis=2, keepdims=True))
    a, b = P.shape[:2]; I = np.arange(a*b).reshape(a, b)
    q = np.stack([I[:-1,:-1], I[1:,:-1], I[1:,1:], I[:-1,:-1], I[1:,1:], I[:-1,1:]], -1).reshape(-1, 3)
    return np.concatenate([P.reshape(-1,3), n.reshape(-1,3), sec.reshape(-1,1)], 1).astype('f4'), q
class Mesh:
    """The pieces of one car, in one list of points."""
    def __init__(s): s.V, s.F, s.parts, s.base = [], [], [], 0
    def add(s, name, v, f):
        n = sum(len(x) for x in s.F)*3; s.V.append(v); s.F.append(f + s.base); s.base += len(v); s.parts.append((name, n, len(f)*3))
    def sub(s, name, v, f, test):                                    # a piece of the skin that can move on its own: same points, their own triangles
        f = f[test(v[f][:, :, :3].mean(1))]; s.parts.append((name, sum(len(x) for x in s.F)*3, len(f)*3)); s.F.append(f)
    def save(s, out):                                                # an 8th column is how open to the light a point is, 0..1
        v = np.concatenate([x if x.shape[1] > 7 else np.pad(x, ((0, 0), (0, 1))) for x in s.V]).astype('<f4'); f = np.concatenate(s.F).astype('<u2'); assert len(v) < 65536, len(v)
        q = np.zeros(len(v), dtype=[('p','<i2',3),('s','<i2'),('n','<i2',3),('z','<i2')])
        q['p'] = np.round(v[:,:3]*10000); q['s'] = np.round(v[:,6]*10000); q['n'] = np.round(np.clip(v[:,3:6],-1,1)*32767); q['z'] = np.round(np.clip(v[:,7],0,1)*32767)
        with open(out + '/car.bin', 'wb') as o:
            o.write(struct.pack('<III', len(s.parts), len(v), f.size))
            for n, a, c in s.parts: o.write(n.encode().ljust(8, b'\0') + struct.pack('<II', a, c))
            o.write(q.tobytes()); o.write(f.tobytes())
        print('vertices', len(v), 'triangles', len(f), [p[0] for p in s.parts])

def fit(out, shader, **places):                                     # the car's measures, for whoever draws it: CarView.java, view.js
    places['shader'] = ''.join(f'#define {k} {v}\n' for k, v in shader.items())
    with open(out + '/fit.json', 'w') as o: json.dump(places, o, indent=1); o.write('\n')

def lathe(prof, n=48, axis='y'):                                     # prof: (along axis, radius)
    a = np.linspace(0, 2*np.pi, n+1); P = np.array([[(r*np.cos(t), y, r*np.sin(t)) for t in a] for y, r in prof]); return P
def wheel(WRAD, spokes):                                             # sec tells what it is made of: 0 tyre, .3 barrel, .5 bright face, .6 dark flank, .8 disc, .9 cap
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
    T = np.linspace(0, 1, 9)
    for k in range(5):
        for sg in (-1, 1):
            rows = []
            for t in T:
                rr = .020 + t*.207; turn, w = spokes(t); a = 2*np.pi*k/5 + np.pi/2 + sg*turn; yf = .098 - .022*np.sin(np.pi*min(1, t*1.02))**.8 + .014*t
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
def mirror(egg=False):                                               # a sculpted shell: rounded ahead, flat where the glass is, slimmer outwards. egg: round all over
    U = np.concatenate([np.linspace(0, .12, 6), np.linspace(.16, .70, 14), 1 - .30*np.cos(np.linspace(.12, np.pi/2, 12))]); A = np.linspace(0, 2*np.pi, 49); rows = []
    for u in U:
        c_ = min(1, (1 - max(0, (.12-u)/.12)**2.4)**(1/2.4)) * (1 - max(0, (u-.66)/.34)**2.6)**(1/2.2) if u < 1 else 0
        if egg: c_ = (1 - max(0, (.34-u)/.34)**2.1)**(1/2.1) * (1 - max(0, (u-.34)/.66)**2.2)**(1/1.9) if u < 1 else 0
        c_ = max(c_, 1e-3)
        h = .064*(1 - .22*u**1.6)*c_; d = .118*(1 - .30*u)*(.35 + .65*c_)*max(c_, .02)**.35; bk = .560 - .030*u; zc = 1.010 + .016*u
        co, si = np.cos(A), np.sin(A); x = bk + np.where(co > 0, d*np.abs(co)**.85, -.010*np.abs(co)**.30*c_); z = zc + h*np.sign(si)*np.abs(si)**.82*(1 - .10*np.clip(co, 0, 1)); z = np.where(si < 0, zc + (z-zc)*.86, z)
        rows.append(np.stack([x, np.full(49, .905 + .225*u), z], 1))
    P = np.array(rows); v, f = grid_mesh(P, np.full(P.shape[:2], .5)); cen = np.array([.60, 1.01, 1.01])
    if ((v[:, :3]-cen)*v[:, 3:6]).sum(1).mean() < 0: v[:, 3:6] *= -1; f = f[:, ::-1]
    g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    if (g*v[f][:,:,3:6].mean(1)).sum() < 0: f = f[:, ::-1]
    return v, f
def mirrors(egg=False):
    return join([mirror(egg), blob(.622, .885, .958, .046, .075, .015, 3.2, 10), blob(.625, .935, .972, .030, .030, .022, 2.6, 8)])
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
def moved(m, at=(0, 0, 0), size=(1, 1, 1), about=(0, 0, 0)):           # the same piece in another place and size
    v, f = m; v = v.copy(); v[:, :3] = (v[:, :3] - about)*size + about + at; v[:, 3:6] /= size; v[:, 3:6] /= np.maximum(1e-9, np.linalg.norm(v[:, 3:6], axis=1, keepdims=True)); return v, f

# ── the drawing sheet, 2048 x 2048: side (x,z) 0-640, top (x,|y|) 640-1070, front (angle,z) and rear below ──
K = 4; W = 2048                                                     # K: how fine it is drawn before it is made smaller. 16: thin lines come out even
class Lay:
    def __init__(s): s.i = Image.new('L', (W*K//2, W*K//2), 0); s.d = ImageDraw.Draw(s.i); s.k = K/2
    def poly(s, pts, v=255): s.d.polygon([(a*s.k, b*s.k) for a, b in pts], fill=v)
    def line(s, pts, w, v=255):
        s.d.line([(a*s.k, b*s.k) for a, b in pts], fill=v, width=max(1, int(w*s.k)), joint='curve')
        r = w*s.k/2
        for a, b in (pts[0], pts[-1]): s.d.ellipse((a*s.k-r, b*s.k-r, a*s.k+r, b*s.k+r), fill=v)
    def dot(s, p, r, v=255): s.d.ellipse(((p[0]-r)*s.k, (p[1]-r)*s.k, (p[0]+r)*s.k, (p[1]+r)*s.k), fill=v)
    def out(s, high=0): return s.i.resize((W, W), Image.LANCZOS, (0, 0, W*K//2, high*K//2)) if high else s.i.resize((W, W), Image.LANCZOS)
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
def smooth(q, closed=False, n=10): return spl(q, closed, n)
def private_badge():
    """BADGE=<a script with a badge(P, z, h) of its own>: a car maker's emblem, kept out of this repo. Without it, a plain ring."""
    f = os.environ.get('BADGE')
    if not f: return None
    l = open(f).read().split('\n'); a = next(i for i, t in enumerate(l) if t.startswith('def badge(')); b = next(i for i in range(a+1, len(l)) if l[i][:1].strip())
    return '\n'.join(l[a:b])
class Sheet:
    """side, front, rear: sheet pixels per metre of height, from the side and round each end. low, high: heights where there is still body to measure round.
    digits: how finely the ends are measured, 2 = every centimetre. sharp: the lines go onto the finished sheet in one step, not two."""
    def __init__(s, solid, side=400, front=600, rear=600, low=0, high=9, digits=2, sharp=False):
        s.solid, s.low, s.high, s.digits, s.sharp, s.cache = solid, low, high, digits, sharp, {}
        s.side, s.ends = side, (front, rear)
        s.glass, s.black, s.lamp, s.chrome, s.open1, s.open2 = [Lay() for _ in range(6)]
        s.SD = lambda P: [((x+2.56)*400, 620-z*side) for x, z in P]  # side
        s.TP = lambda P: [((x+2.56)*400, 650+y*400) for x, y in P]   # top, y = distance from the centre line
        s.FR = lambda P: [(10+a*700, 1700-z*front) for a, z in P]    # front: a = angle round the nose
        s.RR = lambda P: [(1034+a*700, 1700-z*rear) for a, z in P]   # rear
    # ends: the drawing is wrapped round the corner by angle; points are given as (y,z) on the face or ('x',x,z) on the flank
    def outline(s, z, back):
        a = np.linspace(0, 1.50, 400); lo, hi = np.zeros(400), np.full(400, 1.6); c0 = -1.3 if back else 1.3; sg = -1 if back else 1
        for _ in range(26):
            m = (lo+hi)/2; v = s.solid(c0 + sg*m*np.cos(a), m*np.sin(a), np.full(400, z))[0]; lo = np.where(v < 0, m, lo); hi = np.where(v < 0, hi, m)
        return a, c0 + sg*lo*np.cos(a), lo*np.sin(a)
    def at(s, p, back):
        flank = len(p) == 3; z = p[-1]; k = (round(min(max(z, s.low), s.high), s.digits), back)
        if k not in s.cache: s.cache[k] = s.outline(*k)
        a, ox, oy = s.cache[k]
        if flank: sg = 1 if back else -1; return float(np.interp(sg*p[1], sg*ox[150:], a[150:])), z
        i = int(np.argmax(oy)); return float(np.interp(p[0], oy[:i+1], a[:i+1])), z
    def wrap(s, P, back): return (s.RR if back else s.FR)([s.at(p, back) for p in P])
    def front(s, P): return s.wrap(P, False)
    def rear(s, P): return s.wrap(P, True)
    def emblem(s, P, z, h):
        code = private_badge()
        if not code: return s.ring(P, z, h)
        names = dict(globals(), black=s.black, chrome=s.chrome); exec(code, names); names['badge'](P, z, h)
    def ring(s, P, z, h):                                            # no brand
        k = h/.1; o = lambda r: P([(r*1.12*np.sin(t)*k, z + r*np.cos(t)*k) for t in np.linspace(0, np.pi, 25)])
        s.black.poly(o(.054), 230); s.chrome.d.polygon([(a*s.chrome.k, b*s.chrome.k) for a, b in o(.054)], fill=0)
        s.chrome.line(o(.045), 6)
    def save(s, out, mark=''):
        for n, l in (('paint', (s.glass, s.black, s.lamp)), ('trim', (s.chrome, s.open1, s.open2))):
            a = np.array(Image.merge('RGB', [a.out(1740) for a in l]) if s.sharp else Image.merge('RGB', [a.out() for a in l]).crop((0, 0, 2048, 1740)))
            if s.sharp:
                m = lambda y: y*2048//1740
                for k in range(1, 15): a[m(650)-k] = a[m(650)+k]
                for e in (11, 1035):
                    for k in range(0, 11): a[m(1072):, e-k] = a[m(1072):, e+max(k, 1)]
                Image.fromarray(a).save(f'{out}/{n}{mark}.png', optimize=True); print(n, a.shape); continue
            a[650] = a[651]
            for k in range(1, 13): a[650-k] = a[650+k]
            for e in (10, 1034):
                for k in range(1, 11): a[1072:, e-k] = a[1072:, e+k]              # no seam on the centre line
            im = Image.fromarray(a).resize((2048, 2048), Image.LANCZOS);      # square, as the graphics chip wants it
            im.save(f'{out}/{n}{mark}.png', optimize=True); print(n, im.size)
def open_sky(solid, v):
    """How open each point of the skin is, 0..1: in a hollow or under a lip the solid is near, and less light gets in."""
    P, N = v[:, :3].astype(float), v[:, 3:6].astype(float); o = np.zeros(len(v))
    for d, w in ((.02, .22), (.045, .30), (.09, .28), (.18, .20)): o += w*np.clip(solid(*(P + N*d + [0, 0, d*.25]).T)[0]/d, 0, 1)
    return np.clip(o, 0, 1)
def relief(T, out, parts, dark, reach=1.6):
    """relief.png: the small depth that the mesh is too coarse for. parts: (sheet, metres, blur in pixels), up or down. dark: (sheet, 0..1, blur).
    Red and green: how steep it is across and down the sheet, 128 = flat, reach = the steepest kept. Blue: how dark it is in there."""
    h = np.zeros((W, W), 'f4'); d = np.ones((W, W), 'f4'); m = W/1740
    def f(l):                                                            # the other half of the car goes on past the centre line
        a = np.array(l.out(1740), 'f4')/255; lo, mid = int(1071*m) + 1, int(np.ceil(650*m)) + 1
        for e in (11, 1035): a[lo:, e-9:e] = a[lo:, e+9:e:-1]; a[lo:, e] = a[lo:, e+1]
        a[mid-9:mid] = a[mid+9:mid:-1]; return a
    for l, t, b in parts: h += t*gaussian_filter(f(l), b)
    for l, t, b in dark: d *= 1 - t*gaussian_filter(f(l), b)
    gy, gx = np.gradient(h); y = np.arange(W)/m; side, ends = y < 645, y > 1071
    gx *= np.where(ends, 740, 400)[:, None]; gy *= m; fr = np.zeros(W) + 400.; fr[side] = T.side; gy *= fr[:, None]
    gy[ends, :1024] *= T.ends[0]/400; gy[ends, 1024:] *= T.ends[1]/400
    a = np.stack([np.clip(128 + 127*gx/reach, 0, 255), np.clip(128 + 127*gy/reach, 0, 255), np.clip(255*d, 0, 255)], -1)
    Image.fromarray(np.round(a).astype('u1')).save(out + '/relief.png', optimize=True)
