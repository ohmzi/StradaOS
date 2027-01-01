"""The sedan at night: in from the right, two donuts, and out of the last one straight into its place."""
from track import *
END = 9.8
T0, T1, T2 = 1.45, 6.05, 7.42                                           # the donuts begin, the last slide begins, it stands still
AXF, AXR, TW, RW = 1.45, -1.38, .78, .335
def drive():
    n = int(END*HZ*SUB); hz = HZ*SUB; t = np.arange(n)/hz
    speed = keys((0, 13.2), (.8, 12.6), (1.45, 8.6), (2.0, 6.5), (5.7, 6.3), (T1, 6.6), (6.5, 4.9), (7.0, 2.1), (T2-.12, .25), (T2, 0), (END, 0))
    rate = keys((0, 0), (.75, .10), (1.05, .42), (1.38, -.15), (1.95, -2.3), (2.45, -2.95), (3.6, -2.80), (5.45, -3.0), (5.95, -1.5), (6.35, -.10), (6.8, 0), (END, 0))       # how fast its course turns
    s, r = smooth(speed(t), .05, hz), smooth(rate(t), .07, hz); s[t > T2] = 0; th = np.cumsum(r)/hz
    slip = smooth(keys((0, 0), (.95, -.02), (1.25, -.12), (1.5, .08), (2.25, .58), (2.95, .86), (4.0, .84), (5.3, .92), (5.9, .98), (6.5, 1.25), (7.05, 1.50), (T2, 1.571), (END, 1.571))(t), .05, hz)     # how far its nose points into the turn
    turns = np.round(th[-1]/(2*np.pi)); th = th*(turns*2*np.pi)/th[-1] + np.pi                                             # whole circles: it leaves as it came, to the left
    psi = th - slip; v = np.stack([s*np.cos(th), s*np.sin(th)], 1); p = np.cumsum(v, 0)/hz; p -= p[-1]; psi += np.pi/2 - psi[-1]
    return t, hz, p, v, th, psi, s
def track():
    t, hz, p, v, th, psi, s = drive(); d = {}; c, q = np.cos(psi), np.sin(psi); w = np.gradient(psi)*hz
    acc = smooth(np.gradient(v, axis=0)*hz, .03, hz); af, al = acc[:,0]*c + acc[:,1]*q, -acc[:,0]*q + acc[:,1]*c          # forward and to the left, as its passengers feel it
    d['roll'] = spring(np.clip(al/G, -1.3, 1.3)*np.radians(3.6), hz, 1.55, .26); d['pitch'] = spring(np.clip(af/G, -1, 1)*np.radians(2.1), hz, 1.7, .30)
    d['heave'] = -.012*np.clip(np.hypot(af, al)/G, 0, 1.5)
    vf, vl = v[:,0]*c + v[:,1]*q, -v[:,0]*q + v[:,1]*c
    front = np.arctan2(vl + w*AXF, np.maximum(np.abs(vf), .8)); grip = step(s, .5, 2.5)
    d['steer'] = smooth(np.clip(front, -.56, .56)*grip + (1-grip)*keys((0, 0), (T2-.3, -.10), (T2+.25, 0), (END, 0))(t), .06, hz)     # the front wheels point where they travel
    spin = keys((0, 0), (1.2, 0), (1.6, 9), (2.3, 15), (5.4, 15), (6.0, 8), (6.45, 0), (END, 0))(t); lock = 1 - step(t, 6.35, 6.5)*(1-step(t, T2, T2+.1))      # metres a second the rear tyres turn too fast; then it holds them
    for k, x, y in (('FL', AXF, TW), ('FR', AXF, -TW), ('RL', AXR, TW), ('RR', AXR, -TW)):
        a = np.maximum(vf - w*y, 0) if x < 0 else vf - w*y; d['s'+k] = np.cumsum((a*lock + spin if x < 0 else a)/RW)/hz
    d['slipR'] = np.hypot(np.where(lock > .5, spin, 0) + (1-lock)*np.abs(vf), vl + w*AXR); d['slipF'] = np.abs(vl + w*AXF)*(1 - np.clip(np.abs(front)/.56, 0, 1)*0)*step(np.abs(front), .5, .7)
    d['x'], d['y'], d['heading'], d['speed'], d['af'], d['al'], d['yawrate'], d['spin'] = p[:,0], p[:,1], psi, s, af, al, w, spin
    d['light'] = np.ones_like(t); d['brake'] = np.clip(step(t, .95, 1.05)*(1-step(t, 1.5, 1.6)) + step(t, 6.25, 6.35)*(1-step(t, 8.1, 8.2)), 0, 1)
    for k, x, y in (('FL', AXF, TW), ('FR', AXF, -TW), ('RL', AXR, TW), ('RR', AXR, -TW)): d['w'+k] = -(d['heave'] + np.sin(d['pitch'])*x + np.sin(d['roll'])*y)      # the body leans, the wheels stay on the ground
    camera(t, d); return t, hz, {k: np.asarray(x) for k, x in d.items()}
def camera(t, d):
    k = lambda *kv: flow(*kv)(t)
    d['tx'] = k((0, 13.2), (1.3, 7.8), (2.6, 5.4), (5.4, 4.6), (6.8, 2.3), (8.4, 0), (END, 0))
    d['ty'] = k((0, 1.4), (2.0, 2.4), (5.2, 2.4), (6.8, .9), (8.3, 0), (END, 0))
    d['tz'] = k((0, 1.15), (2.8, 1.25), (5.4, 1.1), (8.0, .62), (END, .62))
    d['yaw'] = np.radians(k((0, -66), (1.8, -78), (4.0, -96), (5.8, -102), (7.6, -93), (8.6, -90), (END, -90)))
    d['cpitch'] = np.radians(k((0, 4.5), (1.6, 6), (3.4, 11), (5.2, 15), (6.4, 24), (7.5, 55), (8.6, 90), (END, 90)))
    d['dist'] = k((0, 13.5), (1.4, 12.2), (3.0, 12.9), (5.4, 13.4), (6.8, 14.2), (8.4, 14), (END, 14))
    d['home'] = step(t, 6.0, 8.5); d['world'] = 1 - step(t, 7.9, 9.2); d['fade'] = keys((0, 60), (7.4, 60), (7.8, 24), (8.7, 5.5), (9.3, 0), (END, 0))(t)
if __name__ == '__main__':
    import sys; t, hz, d = track(); save(sys.argv[1] + '/track.bin', {k: v[::SUB] for k, v in d.items()}, int(END*HZ)); print('frames', int(END*HZ))
