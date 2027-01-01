"""Makes the sound of each arrival from the same movement the pictures use. The sedan's is worked out here; the SUV's is built on recordings (real.py).
Run: python sound.py lot|desert <file.wav> [purr|strong|rocky]"""
import sys, wave, numpy as np
LOT = .92                                                                # how loud the sedan's is made; None: as loud as the file allows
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
        rub = band(s.white(), 500, 3400)*(1 + .5*slow(s.n, 60, s.r)); s.put(band(np.tanh(out/many*1.3)*.9 + rub*.55, 380, 4800)*g**1.5*loud, room=.5)
    def soft(s, at, loud):                                                # the springs take a wheel: felt more than heard
        m = int(.42*SR); i = int(at*SR); t = np.arange(m)/SR; y = np.sin(2*np.pi*(47*t + .9*(1 - np.exp(-t/.03))))*np.clip(t/.012, 0, 1)**2*np.exp(-t/.075) + .10*band(s.r.standard_normal(m)*np.exp(-t/.05)*np.clip(t/.008, 0, 1), 120, 500, 1); p = (np.clip(s.pan[i], -1, 1) + 1)*np.pi/4; z = y[:, None]*[np.cos(p), np.sin(p)]*loud; e = min(m, s.n - i); s.L[i:i+e] += z[:e]; s.wet[i:i+e] += z[:e]*.15
    def bell(s, at, f, v, dur):                                           # the app's own bell (car/showcase/site/sound.js)
        for h, a, k in ((1, 1., 1.), (2, .22, .5), (3.01, .07, .25)):
            d = dur*k; i = int(at*SR); m = min(int(d*1.3*SR), s.n - i); t = np.arange(m)/SR; y = np.sin(2*np.pi*f*h*t)*np.clip(t/.006, 0, 1)*np.exp(-t/d*5)*v*a; s.L[i:i+m] += y[:, None]; s.wet[i:i+m] += y[:, None]*.5
    def finish(s, path, tail, wet, echo=(), peak=.89, loud=.16, gain=None, level=None):
        m = int(tail*2*SR); t = np.arange(m)/SR; ir = np.stack([band(s.r.standard_normal(m)*np.exp(-t/tail*6.9), 180, 5200, 1) for _ in range(2)], 1); ir /= np.sqrt((ir**2).sum(0)); y = s.L + wet*np.stack([fftconvolve(s.wet[:, i], ir[:, i])[:s.n] for i in range(2)], 1)
        for sec, g in echo: k = int(sec*SR); y[k:] += band(s.wet.T, 200, 2600).T[:-k][:, ::-1]*g
        if level is not None: return s.write(path, s.leveled(y, level))
        y = np.stack([band(y[:, i], 38, None) for i in range(2)], 1); rms = np.sqrt(smooth((y**2).mean(1), .05, SR)); y *= (1/np.maximum(1, rms/loud)**.45)[:, None]      # holds the loudest places back a little
        y = np.stack([resample_poly(y[:, i], OUT, SR) for i in range(2)], 1); g = peak/np.percentile(np.abs(y), 99.95); print('gain that fills the file', round(g, 3)); y *= gain or g; y = np.tanh(y*.92)/np.tanh(.92)*peak; y = np.clip(y, -.97, .97); n = len(y); f = int(.18*OUT); y[-f:] *= np.linspace(1, 0, f)[:, None]; y[:7200] *= np.linspace(0, 1, 7200)[:, None]**1.5; return s.write(path, y)
    def leveled(s, y, level, lim=.72):
        y = np.stack([resample_poly(band(y[:, i], 40, None), OUT, SR) for i in range(2)], 1); part = y[int(1.3*OUT):int(6.5*OUT)]; y *= 10**(level/20)/np.sqrt((part**2).mean()); top = .95 - lim; y = np.where(np.abs(y) > lim, np.sign(y)*(lim + top*np.tanh((np.abs(y) - lim)/top)), y)
        f = int(.18*OUT); y[-f:] *= np.linspace(1, 0, f)[:, None]; y[:3600] *= np.linspace(0, 1, 3600)[:, None]; return y
    def write(s, path, y):
        n = len(y)
        with wave.open(path, 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(OUT); w.writeframes((y*32767).astype('<i2').tobytes())
        print(path, n/OUT, 's', n*4, 'bytes', 'rms', round(20*np.log10(np.sqrt((y**2).mean())), 1), 'dB'); return y
def lot(path):
    import lot_track as K; s = Sound(K.track(), 10.4, 3); t = s.t; slip, spin, v = s.of('slipR'), s.of('spin'), s.of('speed'); front = s.of('slipF')
    s.put(band(s.white(), 60, 420, 1)*.010*(1 + .3*slow(s.n, .7, s.r)), 0.)                                               # the town, far off
    rpm = keys((0, 3650), (.75, 3900), (.95, 3300), (1.3, 2700), (1.45, 3900), (1.75, 5400), (2.4, 5000), (2.9, 5750), (3.5, 5250), (4.1, 5900), (4.7, 5350), (5.25, 6050), (5.75, 5600), (6.05, 4300), (6.5, 2500), (7.1, 1250), (7.6, 860), (11, 820))(t)
    load = keys((0, .72), (.75, .60), (.95, .10), (1.35, .15), (1.5, .95), (2.1, .85), (2.5, .68), (3.0, .95), (3.5, .70), (4.1, .95), (4.7, .72), (5.3, 1.), (5.75, .55), (6.05, .12), (11, .05))(t); s.engine(rpm, load, .62*(1 - step(t, 7.45, 8.0))*(.55 + .45*step(t, 0, .7))*(1 - .14*step(t, 1.4, 1.9)*(1 - step(t, 5.8, 6.3))))
    g = step(slip, .5, 6.5)*(.74 + .26*np.maximum(step(spin, 3, 15), step(t, 6.25, 6.5))); s.squeal(g*(1 - step(t, 7.25, 7.42)), 690 + 16*np.clip(slip, 0, 18) + 90*step(t, 6.25, 6.6) - 240*step(t, 6.9, 7.42), .19); s.squeal(np.clip(front/5, 0, 1)*.8, 980 + 10*v, .05, 2)
    roll = band(s.white(), 90, 900, 1)*.05*np.clip(v/13, 0, 1)**1.2; s.put(roll); s.put(band(s.white(), 2200, 8500, 1)*.030*np.clip(v/12 + slip/22, 0, 1.3)**1.5*(1 + .3*slow(s.n, 20, s.r)), room=.1)            # tyres on a wet road, and the water they throw
    s.put(band(s.white(), 180, 1400, 1)*.085*step(spin, 2, 14)*(1 + .35*slow(s.n, 30, s.r)))
    s.soft(7.43, .30); s.soft(7.64, .12)
    for at, f, vol in ((8.72, 392., .085), (8.88, 587.33, .085), (9.06, 783.99, .09)): s.bell(at, f, vol, 1.25)
    return s.finish(path, 1.1, .55, ((.11, .22), (.19, .12)), gain=LOT)
def desert(path, kind='purr'):
    import desert_track as K, real as R; k = R.MIX[kind]; s = Sound(K.track(), 10.8, 5); t = s.t; v = s.of('speed'); going = np.clip(v/5, 0, 1.2); work = s.of('slip')/1.8 + .9*s.of('lock')*np.clip(v/2.5, 0, 1); part = {}
    def done(name, db=None):                                              # one part is ready: set against the engine where it matters most, on the climb
        y, w = s.L.copy(), s.wet.copy(); s.L[:] = 0; s.wet[:] = 0; level = lambda q: np.sqrt((R.phone(q[int(1.5*SR):3*SR].mean(1))**2).mean())
        g = 1 if db is None else 10**(db/20)*level(part['engine'][0])/level(y); part[name] = y*g, w*g
    def put(y, at, loud, pan, room):
        i = int(at*SR); e = min(len(y), s.n - i); a = (np.clip(pan, -1, 1) + 1)*np.pi/4; z = y[:e, None]*[np.cos(a), np.sin(a)]*loud*1.3; s.L[i:i+e] += z; s.wet[i:i+e] += z*room
    # the engine: up with the climb, easy over the top, up again on the way, then down to a purr
    load = keys((0, .45), (.9, .4), (1.35, .55), (1.9, .9), (2.7, 1.), (3.15, .6), (3.7, .22), (4.3, .3), (4.9, .7), (5.4, .62), (6.1, .22), (7.3, .10), (12, .08))(t)
    turns = k['lo'] + (k['hi'] - k['lo'])*keys((0, .34), (.7, .30), (1.35, .28), (1.95, .84), (2.4, 1.), (3.1, .66), (3.8, .34), (4.3, .34), (4.95, .70), (5.35, .72), (6.1, .40), (7.0, .12), (7.6, 0), (12, 0))(t); turns = turns*(1 + .004*slow(s.n, 3, s.r))
    y = sum(g*R.Engine(*R.ENGINES[e]).play(turns, 5 + i) for i, (e, g) in enumerate(k['engines'].items())); y = R.high(R.low(y, k['bright'][0])*(1 - load) + R.low(y, k['bright'][1])*load, 32); y /= y.std(); y = np.tanh(y*.5)/.5
    s.put(y*(.42 + .58*load**.8)*(.5 + .5*step(t, 0, .9))*(1 - step(t, 8.1, 9.1))*.15, pan=s.pan*.6, room=.22); done('engine')
    z = R.looped(R.rec('gravel-road'), s.n*2); z = np.interp(np.cumsum(.66 + .30*going + .10*np.clip(work, 0, 1)), np.arange(len(z)), z); s.put(R.low(R.high(z/z.std(), 110, 1), 2600, 1)*(.75*going**.8 + .35*work)*(v > .05), room=.15); done('road', k['road'])
    steps = [np.tanh(R.rec(f'gravel-step-{i}')*2.5) for i in (1, 2, 3, 4)]; at = 0.
    while at < 7.5: i = int(at*SR); g, w = going[i], work[i]; put(R.low(R.high(R.ease(R.rate(steps[s.r.integers(4)], s.r.uniform(.55, .85)), .018), 160, 1), 3600), at, (.35*g + .65*w)*s.r.uniform(.6, 1.), s.pan[i] + s.r.normal(0, .2), .25); at += s.r.exponential(1.)/(7 + 6*g + 9*w)
    done('crunch', k['crunch']); slides = [R.rec(f'stones-{i}')[int(a*SR):] for i, a in ((1, .07), (2, .05), (3, .10))]; slides = [np.tanh(y/np.quantile(np.abs(y), .985)*.8) for y in slides]      # without the first knock: only what slides after it
    for at, i, q, loud, off in R.SLIDES: y = R.ease(R.rate(slides[i], q), .035)[:int(.85*SR)]; put(R.low(R.high(y*np.linspace(1, 0, len(y))**1.3, 130, 1), 3800), at, loud, s.pan[int(at*SR)] + off, .35)
    done('stones', k['stones']); s.L = sum(y for y, _ in part.values()); s.wet = sum(w for _, w in part.values())
    for at, f, vol in ((9.02, 392., .085), (9.18, 587.33, .085), (9.36, 783.99, .09)): s.bell(at, f, vol, 1.3)
    return s.finish(path, .5, .16, ((.34, .05), (.52, .03)), level=-17.5)
if __name__ == '__main__': (lot if sys.argv[1] == 'lot' else desert)(*sys.argv[2:])
