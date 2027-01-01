"""The SUV in the desert: in from the right, up a small rocky hill and down again, round to the right and into its place."""
from track import *
from desert_land import ground, PATH_Y, HILL
END = 10.2
AX, TW, RW, BEND = 1.33, .775, .355, 5.2
STOP = 7.55
def way(s):                                                              # s: metres still to go. Where that is, and which way the road points
    arc = BEND*np.pi/2; a = np.clip(s/BEND, 0, np.pi/2); x = np.where(s < arc, BEND - BEND*np.cos(a), BEND + (s - arc)); y = np.where(s < arc, -BEND*np.sin(a), -BEND); h = np.where(s < arc, np.pi/2 + a, np.pi); return x, y, h
def drive():
    n = int(END*HZ*SUB); hz = HZ*SUB; t = np.arange(n)/hz
    v = smooth(keys((0, 7.4), (.7, 6.4), (1.3, 4.2), (2.2, 3.1), (2.9, 2.5), (3.4, 2.45), (4.0, 3.3), (4.8, 4.9), (5.5, 5.5), (6.1, 5.2), (6.9, 2.9), (7.35, .75), (STOP, 0), (END, 0))(t), .05, hz); v[t > STOP] = 0
    s = np.cumsum(v[::-1])[::-1]/hz; x, y, h = way(s); h = smooth(h, .16, hz); x, y = smooth(x, .05, hz), smooth(y, .05, hz); return t, hz, v, s, x, y, h
def track():
    t, hz, v, s, x, y, psi = drive(); d = {}; n = len(t); c, q = np.cos(psi), np.sin(psi); w = np.gradient(psi)*hz; acc = smooth(np.gradient(v)*hz, .04, hz); lat = v*w
    # each wheel rides over the stones: the highest ground under the round of the tyre
    at = {'FL': (AX, TW), 'FR': (AX, -TW), 'RL': (-AX, TW), 'RR': (-AX, -TW)}; r = np.linspace(-.30, .30, 13); H = {}
    slope = smooth(ground(x + c*1.2, y + q*1.2, False) - ground(x - c*1.2, y - q*1.2, False), .1, hz)/2.4; cs = 1/np.sqrt(1 + slope**2)
    for k, (wx, wy) in at.items(): gx, gy = x + c*wx*cs - q*wy, y + q*wx*cs + c*wy; H[k] = smooth(np.max([ground(gx + c*e, gy + q*e) + np.sqrt(RW**2 - e*e) - RW for e in r], 0), .012, hz)
    G4 = np.stack([H[k] for k in ('FL', 'FR', 'RL', 'RR')], 1); X = np.array([AX, AX, -AX, -AX]); Y = np.array([TW, -TW, TW, -TW])
    # the body: a weight on four springs (shares of its mass, so the numbers stay small)
    z = G4[0].mean(); pit = np.arctan2(G4[0][:2].mean() - G4[0][2:].mean(), 2*AX); rol = 0.; vz = vp = vr = 0.; K, C, Ip, Ir = 62., 8.2, 1.35, .42; out = np.zeros((n, 3)); tr = np.zeros((n, 4)); dt = 1/hz; prev = G4[0]
    for i in range(n):
        g = G4[i]; cp = np.cos(pit); corner = z + np.sin(pit)*X + np.sin(rol)*Y; e = g - corner; e = np.clip(e, -.14, .12); hard = np.clip(g - corner - .085, 0, None)*520.
        vg = np.clip((g - prev)*hz, -4, 4); prev = g; ve = vg - (vz + vp*cp*X + vr*Y); f = K*e + C*ve*np.where(e > -.139, 1, 0) + hard
        az = f.sum()/1. ; vz += az*dt; vp += (f@X)/Ip*dt*.55 + acc[i]*.20*dt*7; vr += (f@Y)/Ir*dt*.42 - lat[i]*.20*dt*9; z += vz*dt; pit += vp*dt; rol += vr*dt
        out[i] = z, pit, rol; tr[i] = e
    d['z'] = out[:,0]; d['pitch'] = out[:,1]; d['roll'] = out[:,2]; d['heave'] = np.zeros(n)
    for i, k in enumerate(('FL', 'FR', 'RL', 'RR')): d['w'+k] = smooth(tr[:, i], .008, hz)
    slipc = keys((0, 0), (1.25, 0), (1.6, 1.3), (2.1, .5), (2.45, 1.8), (2.9, .3), (3.3, 0), (4.4, .6), (5.2, .9), (5.9, 0), (END, 0))(t); lock = step(t, 6.75, 6.95)*(1 - step(t, STOP, STOP+.1))*.75
    for k, (wx, wy) in at.items(): a = np.maximum(0, v - w*wy); d['s'+k] = np.cumsum((a*(1 - lock) + slipc)/RW)/hz
    d['steer'] = smooth(np.arctan(w*2*AX/np.maximum(v, 1.0)) + .05*np.sin(t*5.1)*step(t, .6, 1.4)*(1-step(t, 4.6, 5.4)), .05, hz)*(1 - step(t, STOP-.1, STOP+.35))
    d['x'], d['y'], d['heading'], d['speed'], d['acc'], d['lat'], d['slip'], d['lock'], d['touch'] = x, y, psi, v, acc, lat, slipc, lock, G4
    d['light'] = np.full(n, 1.); d['brake'] = np.clip(step(t, .75, .85)*(1 - step(t, 1.25, 1.35)) + .8*step(t, 3.45, 3.55)*(1 - step(t, 4.25, 4.4)) + step(t, 5.85, 5.95)*(1 - step(t, 8.2, 8.3)), 0, 1)
    camera(t, d); return t, hz, d
def camera(t, d):
    k = lambda *kv: flow(*kv)(t)
    d['tx'] = k((0, 19.0), (1.5, 15.2), (3.2, 11.2), (5.0, 6.8), (6.6, 2.6), (8.5, 0), (END, 0))
    d['ty'] = k((0, -4.6), (3.2, -4.6), (5.0, -4.2), (6.6, -1.6), (8.4, 0), (END, 0))
    d['tz'] = k((0, 1.3), (1.5, 1.9), (3.2, 2.9), (5.0, 1.7), (6.6, 1.0), (8.4, .62), (END, .62))
    d['yaw'] = np.radians(k((0, -62), (1.8, -74), (3.4, -92), (5.2, -106), (6.8, -99), (8.7, -90), (END, -90)))
    d['cpitch'] = np.radians(k((0, 4), (1.8, 2.5), (3.3, 3.5), (5.0, 10), (6.4, 24), (7.7, 60), (8.8, 90), (END, 90)))
    d['dist'] = k((0, 12.5), (1.8, 11.5), (3.4, 11.5), (5.0, 12.6), (6.6, 13.6), (8.6, 14), (END, 14))
    d['home'] = step(t, 6.1, 8.7); d['world'] = 1 - step(t, 8.2, 9.5); d['fade'] = keys((0, 60), (7.7, 60), (8.1, 24), (9.0, 5.5), (9.6, 0), (END, 0))(t)
if __name__ == '__main__':
    import matplotlib; matplotlib.use('Agg'); import matplotlib.pyplot as plt
    t, hz, d = track(); f, a = plt.subplots(2, 2, figsize=(20, 10)); xx, yy = np.meshgrid(np.arange(-12, 34, .1), np.arange(-16, 14, .1)); g = ground(xx, yy)
    a[0,0].imshow(g, origin='lower', extent=(-12, 34, -16, 14), cmap='terrain'); a[0,0].plot(d['x'], d['y'], 'r'); i = np.arange(0, len(t), 300); a[0,0].plot(d['x'][i], d['y'][i], 'k.')
    a[0,1].plot(xx[0], ground(xx[0], PATH_Y + .775)); a[0,1].plot(xx[0], ground(xx[0], PATH_Y - .775)); a[0,1].plot(d['x'], d['z'], 'k', lw=.7); a[0,1].set_aspect('equal'); a[0,1].set_xlim(0, 28)
    a[1,0].plot(t, np.degrees(d['pitch']), label='pitch'); a[1,0].plot(t, np.degrees(d['roll']), label='roll'); a[1,0].plot(t, d['speed']*4, label='speed x4'); a[1,0].plot(t, d['z']*10, label='z x10'); a[1,0].legend(); a[1,0].grid()
    [a[1,1].plot(t, d['w'+k], label=k) for k in ('FL','FR','RL','RR')]; a[1,1].legend(); a[1,1].grid(); plt.tight_layout(); plt.savefig('/tmp/arr/desert.png', dpi=60); print(d['x'][0], d['y'][-1], d['x'][-1])
