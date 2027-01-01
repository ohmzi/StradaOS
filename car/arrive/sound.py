"""Makes the sound of each arrival from the same movement the pictures use. All of it is worked out here, nothing is a recording.
Run: python sound.py lot|desert <file.wav>"""
import sys, wave, numpy as np
from scipy.signal import butter, sosfilt, fftconvolve, resample_poly, lfilter
from track import keys, step, smooth, HZ, SUB
SR, OUT = 48000, 24000
def band(x, lo, hi, n=2):
    k = 'bandpass' if lo and hi else 'lowpass' if hi else 'highpass'; return sosfilt(butter(n, [lo, hi] if lo and hi else hi or lo, k, fs=SR, output='sos'), x)
def ring(x, f, q, g=1.):                                                  # one resonance
    w = 2*np.pi*f/SR; a = np.sin(w)/2/q; return g*lfilter([a, 0, -a], [1 + a, -2*np.cos(w), 1 - a], x)
def slow(n, hz, r): m = int(n/SR*hz) + 4; return np.interp(np.arange(n)/SR*hz, np.arange(m), r.standard_normal(m))      # wanders, about hz times a second
class Sound:
    def __init__(s, track, secs, seed):
        s.t0, hz, s.d = track; s.n = int(secs*SR); s.t = np.arange(s.n)/SR; s.r = np.random.default_rng(seed); s.L = np.zeros((s.n, 2)); s.wet = np.zeros((s.n, 2)); s.hz = hz
        dx = s.of('x') - s.of('tx'); dy = s.of('y') - s.of('ty'); yaw = s.of('yaw'); x = 1.345*(-np.sin(yaw)*dx + np.cos(yaw)*dy)/s.of('dist') - .61*s.of('home'); s.pan = smooth(np.clip(x, -1.25, 1.25), .05, SR)*.62
    def of(s, k): return np.interp(s.t, s.t0, s.d[k])
    def white(s): return s.r.standard_normal(s.n)
    def put(s, x, pan=None, room=.25):                                    # where on the screen it comes from
        a = (np.clip(s.pan if pan is None else pan, -1, 1) + 1)*np.pi/4; y = np.stack([x*np.cos(a), x*np.sin(a)], 1)*1.3; s.L += y; s.wet += y*room
    def engine(s, rpm, load, loud, body=((92, 1.6, 1.3), (185, 2.2, 1.), (390, 2.5, .75), (760, 2.6, .5), (1500, 2., .22))):
        """Four cylinders: a push for every firing, none quite like the last, through the pipes' own notes."""
        rpm = rpm*(1 + .006*slow(s.n, 9, s.r) + .003*slow(s.n, 40, s.r)); ph = np.cumsum(rpm/60)/SR*2                     # firings so far
        k = np.floor(ph).astype(int); f = ph - k; each = np.array([1., .86, .95, .80])[k % 4]*(1 + .10*s.r.standard_normal(k[-1] + 2)[k])
        sharp = 5 + 13*load; push = each*(np.exp(-f*sharp) - np.exp(-f*sharp*4.5))*np.clip((1 - f)*12, 0, 1)*2.2; rasp = s.white()*each*np.exp(-f*5)*(.10 + .30*load)
        x = push - smooth(push, .012, SR) + band(rasp, 300, 5200); y = .25*x + sum(ring(x, *b) for b in body); order = .16*np.sin(np.pi*ph) + .22*np.sin(2*np.pi*ph) + .07*np.sin(np.pi*ph*3); y = y + order*(.5 + .6*load)
        y = np.tanh(y*(1.1 + 1.5*load))*(.34 + .66*load); s.put(band(y, 42, 6500)*loud, room=.30); return rpm
    def squeal(s, slip, f0, loud, many=3):
        """Rubber that catches and lets go: a few voices close together, each rough and never quite steady."""
        out = np.zeros(s.n); g = np.clip(slip, 0, 1)
        for i in range(many):
            f = f0*(1 + (i - 1)*.075)*(1 + .030*slow(s.n, 14, s.r) + .016*slow(s.n, 90, s.r) + .035*slow(s.n, 3, s.r)); ph = np.cumsum(f)/SR + s.r.random(); v = np.zeros(s.n)
            for h, a in ((1, 1.), (2, .55), (3, .30), (4, .13), (5, .06)): v += a*np.sin(2*np.pi*ph*h + .5*slow(s.n, 200, s.r))
            out += v*np.clip(.62 + .40*slow(s.n, 24, s.r) + .22*slow(s.n, 150, s.r), 0, 1.5)
        rub = band(s.white(), 500, 3400)*(1 + .5*slow(s.n, 60, s.r)); s.put(band(np.tanh(out/many*1.3)*.9 + rub*.55, 380, 7000)*g**1.5*loud, room=.5)
    def grains(s, rate, lo, hi, ms, loud, pan=None, room=.2, spread=.35):
        """Many small knocks: gravel under the tyres, stones that roll away. rate: how many a second."""
        hit = np.flatnonzero(s.r.random(s.n) < np.clip(rate, 0, None)/SR); m = int(ms*6/1000*SR); L = np.zeros((s.n + m, 2)); e = np.exp(-np.arange(m)/SR*1000/ms)
        bank = [band(s.r.standard_normal(m)*e, lo*q, min(hi*q, SR*.45), 1)*e**.4 for q in np.geomspace(.6, 1.5, 24)]; p0 = s.pan if pan is None else np.full(s.n, pan)
        for h in hit: a = (np.clip(p0[h] + s.r.normal(0, spread), -1, 1) + 1)*np.pi/4; g = s.r.lognormal(-.35, .75); w = bank[s.r.integers(24)]*g; L[h:h+m, 0] += w*np.cos(a); L[h:h+m, 1] += w*np.sin(a)
        y = L[:s.n]*loud*1.3; s.L += y; s.wet += y*room
    def thump(s, at, f, loud, ms=70, pan=None, knock=.3):                 # something heavy takes a load
        m = int(ms*6/1000*SR); i = int(at*SR); t = np.arange(m)/SR; w = np.sin(2*np.pi*(f*t + f*.9*.018*(1 - np.exp(-t/.018))))*np.exp(-t*1000/ms) + knock*band(s.r.standard_normal(m)*np.exp(-t/.008), 250, 1600, 1)
        w *= np.clip(t/.002, 0, 1); e = min(m, s.n - i); p = s.pan[i] if pan is None else pan; a = (np.clip(p, -1, 1) + 1)*np.pi/4; y = w[:e, None]*[np.cos(a), np.sin(a)]*loud*1.3; s.L[i:i+e] += y; s.wet[i:i+e] += y*.2
    def bell(s, at, f, v, dur):                                           # the app's own bell (car/showcase/site/sound.js)
        for h, a, k in ((1, 1., 1.), (2, .22, .5), (3.01, .07, .25)):
            d = dur*k; i = int(at*SR); m = min(int(d*1.3*SR), s.n - i); t = np.arange(m)/SR; y = np.sin(2*np.pi*f*h*t)*np.clip(t/.006, 0, 1)*np.exp(-t/d*5)*v*a; s.L[i:i+m] += y[:, None]; s.wet[i:i+m] += y[:, None]*.5
    def finish(s, path, tail, wet, echo=(), peak=.89, loud=.16):
        m = int(tail*2*SR); t = np.arange(m)/SR; ir = np.stack([band(s.r.standard_normal(m)*np.exp(-t/tail*6.9), 180, 5200, 1) for _ in range(2)], 1); ir /= np.sqrt((ir**2).sum(0)); y = s.L + wet*np.stack([fftconvolve(s.wet[:, i], ir[:, i])[:s.n] for i in range(2)], 1)
        for sec, g in echo: k = int(sec*SR); y[k:] += band(s.wet.T, 200, 2600).T[:-k][:, ::-1]*g
        y = np.stack([band(y[:, i], 38, None) for i in range(2)], 1); rms = np.sqrt(smooth((y**2).mean(1), .05, SR)); y *= (1/np.maximum(1, rms/loud)**.45)[:, None]      # holds the loudest places back a little
        y = np.stack([resample_poly(y[:, i], OUT, SR) for i in range(2)], 1); y *= peak/np.percentile(np.abs(y), 99.95); y = np.tanh(y*.92)/np.tanh(.92)*peak; y = np.clip(y, -.97, .97); n = len(y); f = int(.18*OUT); y[-f:] *= np.linspace(1, 0, f)[:, None]; y[:7200] *= np.linspace(0, 1, 7200)[:, None]**1.5
        with wave.open(path, 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(OUT); w.writeframes((y*32767).astype('<i2').tobytes())
        print(path, n/OUT, 's', n*4, 'bytes', 'rms', round(20*np.log10(np.sqrt((y**2).mean())), 1), 'dB'); return y
def lot(path):
    import lot_track as K; s = Sound(K.track(), 10.4, 3); t = s.t; slip, spin, v = s.of('slipR'), s.of('spin'), s.of('speed'); front = s.of('slipF')
    s.put(band(s.white(), 60, 420, 1)*.010*(1 + .3*slow(s.n, .7, s.r)), 0.)                                               # the town, far off
    rpm = keys((0, 3650), (.75, 3900), (.95, 3300), (1.3, 2700), (1.45, 3900), (1.75, 5400), (2.4, 5000), (2.9, 5750), (3.5, 5250), (4.1, 5900), (4.7, 5350), (5.25, 6050), (5.75, 5600), (6.05, 4300), (6.5, 2500), (7.1, 1250), (7.6, 860), (11, 820))(t)
    load = keys((0, .72), (.75, .60), (.95, .10), (1.35, .15), (1.5, .95), (2.1, .85), (2.5, .68), (3.0, .95), (3.5, .70), (4.1, .95), (4.7, .72), (5.3, 1.), (5.75, .55), (6.05, .12), (11, .05))(t); s.engine(rpm, load, .62*(1 - step(t, 7.9, 8.7))*(.55 + .45*step(t, 0, .7)))
    g = step(slip, .5, 6.5)*(.74 + .26*np.maximum(step(spin, 3, 15), step(t, 6.25, 6.5))); s.squeal(g*(1 - step(t, 7.25, 7.42)), 690 + 16*np.clip(slip, 0, 18) + 90*step(t, 6.25, 6.6) - 240*step(t, 6.9, 7.42), .34); s.squeal(np.clip(front/5, 0, 1)*.8, 980 + 10*v, .10, 2)
    roll = band(s.white(), 90, 900, 1)*.05*np.clip(v/13, 0, 1)**1.2; s.put(roll); s.put(band(s.white(), 2200, 8500, 1)*.030*np.clip(v/12 + slip/22, 0, 1.3)**1.5*(1 + .3*slow(s.n, 20, s.r)), room=.1)            # tyres on a wet road, and the water they throw
    s.put(band(s.white(), 180, 1400, 1)*.085*step(spin, 2, 14)*(1 + .35*slow(s.n, 30, s.r)))
    s.thump(7.43, 56, .75, 80, knock=.55); s.thump(7.63, 48, .28, 80, knock=.25)
    for at, f, vol in ((8.72, 392., .085), (8.88, 587.33, .085), (9.06, 783.99, .09)): s.bell(at, f, vol, 1.25)
    return s.finish(path, 1.1, .55, ((.11, .22), (.19, .12)))
def desert(path):
    import desert_track as K; s = Sound(K.track(), 10.8, 5); t = s.t; v, slip, lock = s.of('speed'), s.of('slip'), s.of('lock')
    air = 1 - step(t, 8.0, 9.6); w = np.clip(1 + .55*slow(s.n, .8, s.r) + .2*slow(s.n, 3, s.r), .1, 3); s.put(band(s.white(), 140, 700, 1)*.040*w*air, -.5, .1); s.put(band(s.white(), 180, 900, 1)*.036*np.roll(w, SR//2)*air, .5, .1); s.put(ring(s.white(), 620, 9)*.05*np.clip(w - .8, 0, 2)*air, .1, .3)
    rpm = keys((0, 2500), (.7, 2350), (1.05, 1800), (1.35, 2100), (1.62, 3250), (1.95, 2650), (2.2, 2750), (2.48, 3900), (2.8, 3000), (3.2, 2100), (3.7, 1750), (4.3, 1950), (4.8, 2500), (5.4, 3050), (5.85, 2500), (6.6, 1700), (7.2, 1050), (7.7, 800), (12, 780))(t)
    load = keys((0, .5), (.7, .3), (1.1, .25), (1.4, .8), (1.65, 1.), (2.0, .8), (2.45, 1.), (2.8, .75), (3.2, .25), (3.8, .08), (4.4, .15), (4.8, .6), (5.4, .6), (5.9, .12), (12, .05))(t); s.engine(rpm, load, .66*(1 - step(t, 8.1, 8.9)), ((74, 1.5, 1.5), (150, 2., 1.1), (310, 2.4, .7), (640, 2.5, .42), (1300, 2., .18)))
    sand = band(s.white(), 250, 2600, 1)*(1 + .5*slow(s.n, 35, s.r)); s.put(sand*(.050*np.clip(v/6, 0, 1.3) + .075*slip + .24*lock*np.clip(v/2.5, 0, 1)), room=.1)
    s.grains(70*np.clip(v, 0, 8) + 420*slip + 900*lock*np.clip(v/2.5, 0, 1), 1500, 6500, 2.2, .085); s.grains(16*np.clip(v, 0, 8) + 130*slip + 200*lock*np.clip(v/2.5, 0, 1), 500, 2200, 5, .11); s.grains(22*step(t, 1.55, 1.7)*(1 - step(t, 2.6, 3.9)) + 9*step(t, 3.9, 4.1)*(1 - step(t, 4.6, 5.6)), 320, 1300, 13, .17, room=.5)
    for i, k in enumerate(('FL', 'FR', 'RL', 'RR')):                       # the springs: a knock where a wheel is thrown up
        q = s.d['w' + k]; u = np.gradient(smooth(q, .012, s.hz))*s.hz; a = np.abs(np.gradient(smooth(u, .012, s.hz))*s.hz); last = -1
        for j in np.flatnonzero((a[1:-1] > a[:-2]) & (a[1:-1] >= a[2:]) & (a[1:-1] > 14)) + 1:
            if s.t0[j] - last > .13 and s.t0[j] < 7.4: last = s.t0[j]; s.thump(last, 58 + 9*(i % 3), min(1., .12 + a[j]*.011), 75, knock=.6)
    s.thump(7.56, 54, .7, 90, knock=.5); s.thump(7.84, 47, .25, 90, knock=.2); s.grains(160*step(t, 7.5, 7.56)*np.exp(-np.clip(t - 7.56, 0, None)/.35), 1800, 7000, 2.5, .07)
    for at, f, vol in ((9.02, 392., .085), (9.18, 587.33, .085), (9.36, 783.99, .09)): s.bell(at, f, vol, 1.3)
    return s.finish(path, .5, .25, ((.34, .10), (.52, .06)))
if __name__ == '__main__': (lot if sys.argv[1] == 'lot' else desert)(sys.argv[2])
