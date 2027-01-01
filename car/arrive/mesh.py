"""Points and triangles of a scene, all in one list: 16 bytes a point.
place x y z and a 4th number (shorts, 1 = 128 m), direction and a 4th number (bytes), colour and a 4th number (bytes)."""
import numpy as np, struct
SCALE = 128.
class Scene:
    def __init__(s): s.parts, s.n = {}, 0
    def add(s, name, P, F, N=None, C=(.5,.5,.5), w=0., e=0., a=1.):
        P = np.asarray(P, float).reshape(-1, 3); F = np.asarray(F, int).reshape(-1, 3); n = len(P)
        if N is None: N = normals(P, F)
        full = lambda v, k: np.broadcast_to(np.asarray(v, float).reshape((-1, k) if np.ndim(v) else (1, 1)), (n, k))
        v = np.concatenate([P, full(w, 1), full(N, 3), full(e, 1), full(C, 3), full(a, 1)], 1)
        V, I, b = s.parts.get(name, ([], [], 0)); V.append(v); I.append(F + b); s.parts[name] = (V, I, b + n)
    def save(s, path):
        head, body, idx, nv, ni = [], [], [], 0, 0
        for name, (V, I, _) in s.parts.items():
            v, f = np.concatenate(V), np.concatenate(I); assert len(v) < 65536, (name, len(v))
            q = np.zeros(len(v), dtype=[('p','<i2',4),('n','i1',4),('c','u1',4)])
            assert np.abs(v[:,:3]).max() <= SCALE, name
            q['p'] = np.round(np.clip(np.concatenate([v[:,:3]/SCALE, v[:,3:4]], 1), -1, 1)*32767); q['n'] = np.round(np.clip(v[:,4:8], -1, 1)*127); q['c'] = np.round(np.clip(v[:,8:12], 0, 1)*255)
            head.append(name.encode().ljust(8, b'\0') + struct.pack('<IIII', nv, len(v), ni, f.size)); body.append(q.tobytes()); idx.append(f.astype('<u2').tobytes()); nv += len(v); ni += f.size
            print(f'  {name:8} points {len(v):6} triangles {len(f):6}')
        with open(path, 'wb') as o: o.write(struct.pack('<III', len(head), nv, ni)); [o.write(x) for x in head + body + idx]
def normals(P, F):
    n = np.zeros_like(P); g = np.cross(P[F[:,1]] - P[F[:,0]], P[F[:,2]] - P[F[:,0]])
    for i in range(3): np.add.at(n, F[:,i], g)
    return n/np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
def flat(P, F): P = P[F].reshape(-1, 3); return P, np.arange(len(P)).reshape(-1, 3)      # every triangle on its own: hard edges
def box(x0, x1, y0, y1, z0, z1, round_=0):
    c = np.array([[x, y, z] for x in (x0, x1) for y in (y0, y1) for z in (z0, z1)], float)
    q = [(0,1,3,2), (4,6,7,5), (0,4,5,1), (2,3,7,6), (0,2,6,4), (1,5,7,3)]; f = [t for a, b, c_, d in q for t in ((a, b, c_), (a, c_, d))]
    return flat(c, np.array(f))
def lathe(prof, n=16, at=(0,0,0)):                                        # (radius, height) turned round an upright axis
    a = np.linspace(0, 2*np.pi, n+1); P = np.array([[(r*np.cos(t), r*np.sin(t), z) for t in a] for r, z in prof]) + np.array(at); return grid(P, flip=True)
def grid(P, flip=False):
    a, b = P.shape[:2]; I = np.arange(a*b).reshape(a, b); q = np.stack([I[:-1,:-1], I[1:,:-1], I[1:,1:], I[:-1,:-1], I[1:,1:], I[:-1,1:]], -1).reshape(-1, 3)
    return P.reshape(-1, 3), q[:, ::-1] if flip else q
def noise(n, lo, hi, seed, shape=None):                                   # even noise between two sizes (cycles across), that repeats without a seam, 0..1
    h, w = shape or (n, n); r = np.random.default_rng(seed); f = np.fft.rfft2(r.standard_normal((h, w))); ky = np.fft.fftfreq(h)*h; kx = np.fft.rfftfreq(w)*w
    k = np.hypot(ky[:,None], kx[None,:]*1.); m = np.where((k >= lo) & (k <= hi), 1/np.maximum(k, 1), 0); v = np.fft.irfft2(f*m, (h, w)); v -= v.mean(); return np.clip(.5 + v/(6*v.std()), 0, 1)
def old_car(car, paint, cell=.105):
    """A far coarser copy of one of our own cars, to stand about in the lot. car, paint: its car.bin and paint.png."""
    from PIL import Image
    b = open(car, 'rb').read(); n, nv, ni = struct.unpack('<3I', b[:12]); parts = {}
    for k in range(n): o = 12 + 16*k; parts[b[o:o+8].rstrip(b'\0').decode()] = struct.unpack('<2I', b[o+8:o+16])
    o = 12 + 16*n; v = np.frombuffer(b, [('p','<i2',3),('s','<i2'),('n','<i2',3),('z','<i2')], nv, o); I = np.frombuffer(b, '<u2', ni, o + nv*16).astype(int); img = np.asarray(Image.open(paint).convert('RGB').resize((2048, 1740)), float)/255
    i0, c = parts['body']; f = I[i0:i0+c].reshape(-1, 3); P, N, S = v['p']/1e4, v['n']/32767., v['s']/1e4
    ay = np.abs(P[:,1]); front, rear = P[:,0] > 1.9, P[:,0] < -2.05; top = S > .7
    u = np.where(front & ~top, 10+np.arctan2(ay, np.maximum(.05, P[:,0]-1.3))*700, np.where(rear & ~top, 1034+np.arctan2(ay, np.maximum(.05, -1.3-P[:,0]))*700, (P[:,0]+2.56)*400))
    w = np.where(front & ~top, 1700-P[:,2]*600, np.where(rear & ~top, 1700-P[:,2]*600, np.where(top, 650+ay*400, 620-P[:,2]*400)))
    g = img[np.clip(w, 0, 1739).astype(int), np.clip(u, 0, 2047).astype(int)]; dark = np.maximum(g[:,0], g[:,1]) > .5; red = (g[:,2] > .5) & (P[:,0] < 0)
    key = np.round(P/cell).astype(int); _, first, inv = np.unique(key, axis=0, return_index=True, return_inverse=True); inv = inv.ravel(); m = len(first)
    cnt = np.bincount(inv, minlength=m); Q = np.stack([np.bincount(inv, P[:,i], m)/cnt for i in range(3)], 1); M = np.stack([np.bincount(inv, N[:,i], m) for i in range(3)], 1); M /= np.maximum(np.linalg.norm(M, axis=1, keepdims=True), 1e-9)
    Q[np.bincount(inv, ay < .005, m) > 0, 1] = 0; D = np.bincount(inv, dark, m)/cnt; R = np.bincount(inv, red, m)/cnt
    f = inv[f]; f = f[(f[:,0] != f[:,1]) & (f[:,1] != f[:,2]) & (f[:,0] != f[:,2])]; f = np.unique(np.sort(f, 1), axis=0, return_index=True)[1]; g = inv[I[i0:i0+c].reshape(-1, 3)]; g = g[(g[:,0] != g[:,1]) & (g[:,1] != g[:,2]) & (g[:,0] != g[:,2])][f]
    used, back = np.unique(g, return_inverse=True); g = back.reshape(-1, 3); Q, M, D, R = Q[used], M[used], D[used], R[used]
    P2 = np.concatenate([Q, Q*[1,-1,1]]); N2 = np.concatenate([M, M*[1,-1,1]]); F2 = np.concatenate([g, g[:, ::-1] + len(Q)]); return P2, F2, N2, np.tile(D, 2), np.tile(R, 2)
