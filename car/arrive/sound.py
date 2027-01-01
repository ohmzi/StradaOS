"""Makes the sound of each arrival from the same movement the pictures use. All of it is worked out here, nothing is a recording.
Run: python sound.py lot|desert <file.wav>"""
import sys, wave, numpy as np
LOT, DESERT = .92, 1.10                                                  # how loud each is made; None: as loud as the file allows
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
    def motor(s, rpm, load, loud, room=.2):
        """The SUV's engine, rounder: each cylinder's push goes down its own pipe, all of them through one long tail pipe and a silencer. The numbers were
        found by search, until a sound recogniser (YAMNet) called it a car and nothing else."""
        k3 = SR//16000; R = 16000; n = s.n//k3; rpm, load = rpm[::k3][:n], load[::k3][:n]; r = s.r; f = lambda x, lo, hi, o: sosfilt(butter(o, [lo, hi] if lo and hi else hi or lo, 'bandpass' if lo and hi else 'lowpass' if hi else 'highpass', fs=R, output='sos'), x)
        wander = lambda hz: np.interp(np.arange(n)/R*hz, np.arange(int(n/R*hz) + 4), r.standard_normal(int(n/R*hz) + 4)); comb = lambda x, d, g: lfilter([1], np.r_[1, np.zeros(d - 1), g], x)
        ph = np.cumsum(rpm*(1 + .004*wander(5) + .002*wander(25))/120)/R; out = np.zeros(n); env = np.zeros(n)
        for i, amp in enumerate((1., .93, .97, .90)):
            c = ph + i/4; k = np.floor(c).astype(int); th = c - k; each = amp*(1 + .06*r.standard_normal(k[-1] + 2)[k])
            e = each*(np.exp(-th*(3 + 25*load))*(1 - np.exp(-th*103))*(.35 + .65*load) + .22*np.where(th < .3, np.sin(np.pi*np.clip(th/.3, 0, 1))**2, 0)); d = int((1.015 + .042*i)*R/1000) + 1; out += comb(np.r_[np.zeros(d), e[:-d]], 2*d, .5); env += e
        out = comb(out - f(out, None, 25, 1), int(.020*R), .46); breath = f(r.standard_normal(n), 240, 1900, 1)*(.35 + env)*(.25 + .75*load)*.27
        y = f(out, None, 700, 2)*(1 - .6*load) + f(out, None, 1820, 2)*(.15 + .75*load); y /= np.sqrt((y**2).mean()) + 1e-9; y = f(np.tanh(y*1.2)/1.2 + breath, 35, None, 2)*(.45 + .55*load); y /= np.sqrt((y**2).mean()); x = np.zeros(s.n); u = resample_poly(y, k3, 1); x[:min(s.n, len(u))] = u[:s.n]; s.put(x*loud, room=room)
    def squeal(s, slip, f0, loud, many=3):
        """Rubber that catches and lets go: a few voices close together, each rough and never quite steady."""
        out = np.zeros(s.n); g = np.clip(slip, 0, 1)
        for i in range(many):
            f = f0*(1 + (i - 1)*.075)*(1 + .030*slow(s.n, 14, s.r) + .016*slow(s.n, 90, s.r) + .035*slow(s.n, 3, s.r)); ph = np.cumsum(f)/SR + s.r.random(); v = np.zeros(s.n)
            for h, a in ((1, 1.), (2, .55), (3, .30), (4, .13), (5, .06)): v += a*np.sin(2*np.pi*ph*h + .5*slow(s.n, 200, s.r))
            out += v*np.clip(.62 + .40*slow(s.n, 24, s.r) + .22*slow(s.n, 150, s.r), 0, 1.5)
        rub = band(s.white(), 500, 3400)*(1 + .5*slow(s.n, 60, s.r)); s.put(band(np.tanh(out/many*1.3)*.9 + rub*.55, 380, 4800)*g**1.5*loud, room=.5)
    def grains(s, rate, lo, hi, ms, loud, pan=None, room=.2, spread=.35):
        """Many small knocks: gravel under the tyres, stones that roll away. rate: how many a second."""
        hit = np.flatnonzero(s.r.random(s.n) < np.clip(rate, 0, None)/SR); m = int(ms*6/1000*SR); L = np.zeros((s.n + m, 2)); e = np.exp(-np.arange(m)/SR*1000/ms)
        bank = [band(s.r.standard_normal(m)*e, lo*q, min(hi*q, SR*.45), 1)*e**.4 for q in np.geomspace(.6, 1.5, 24)]; p0 = s.pan if pan is None else np.full(s.n, pan)
        for h in hit: a = (np.clip(p0[h] + s.r.normal(0, spread), -1, 1) + 1)*np.pi/4; g = s.r.lognormal(-.35, .75); w = bank[s.r.integers(24)]*g; L[h:h+m, 0] += w*np.cos(a); L[h:h+m, 1] += w*np.sin(a)
        y = L[:s.n]*loud*1.3; s.L += y; s.wet += y*room
    def thump(s, at, f, loud, ms=70, pan=None, knock=.3):                 # something heavy takes a load
        m = int(ms*6/1000*SR); i = int(at*SR); t = np.arange(m)/SR; w = np.sin(2*np.pi*(f*t + f*.9*.018*(1 - np.exp(-t/.018))))*np.exp(-t*1000/ms) + knock*band(s.r.standard_normal(m)*np.exp(-t/.008), 250, 1600, 1)
        w *= np.clip(t/.002, 0, 1); e = min(m, s.n - i); p = s.pan[i] if pan is None else pan; a = (np.clip(p, -1, 1) + 1)*np.pi/4; y = w[:e, None]*[np.cos(a), np.sin(a)]*loud*1.3; s.L[i:i+e] += y; s.wet[i:i+e] += y*.2
    def soft(s, at, loud):                                                # the springs take a wheel: felt more than heard
        m = int(.42*SR); i = int(at*SR); t = np.arange(m)/SR; y = np.sin(2*np.pi*(47*t + .9*(1 - np.exp(-t/.03))))*np.clip(t/.012, 0, 1)**2*np.exp(-t/.075) + .10*band(s.r.standard_normal(m)*np.exp(-t/.05)*np.clip(t/.008, 0, 1), 120, 500, 1); p = (np.clip(s.pan[i], -1, 1) + 1)*np.pi/4; z = y[:, None]*[np.cos(p), np.sin(p)]*loud; e = min(m, s.n - i); s.L[i:i+e] += z[:e]; s.wet[i:i+e] += z[:e]*.15
    def stone(s, at, f, loud, off):                                       # one stone that knocks on another and rolls on
        for k, (dt, g) in enumerate(((0, 1.), (.11, .5), (.19, .28), (.25, .15))):
            m = int(.12*SR); i = int((at + dt)*SR); t = np.arange(m)/SR; q = f*(1 + .09*s.r.standard_normal()); y = (np.sin(2*np.pi*q*t)*np.exp(-t/.011) + .5*np.sin(2*np.pi*q*1.83*t)*np.exp(-t/.007) + .35*band(s.r.standard_normal(m)*np.exp(-t/.006), 400, 2600, 1))*np.clip(t/.0015, 0, 1)
            p = (np.clip(s.pan[i] + off, -1, 1) + 1)*np.pi/4; z = y[:, None]*[np.cos(p), np.sin(p)]*loud*g; s.L[i:i+m] += z; s.wet[i:i+m] += z*.5
    def bell(s, at, f, v, dur):                                           # the app's own bell (car/showcase/site/sound.js)
        for h, a, k in ((1, 1., 1.), (2, .22, .5), (3.01, .07, .25)):
            d = dur*k; i = int(at*SR); m = min(int(d*1.3*SR), s.n - i); t = np.arange(m)/SR; y = np.sin(2*np.pi*f*h*t)*np.clip(t/.006, 0, 1)*np.exp(-t/d*5)*v*a; s.L[i:i+m] += y[:, None]; s.wet[i:i+m] += y[:, None]*.5
    def finish(s, path, tail, wet, echo=(), peak=.89, loud=.16, gain=None):
        m = int(tail*2*SR); t = np.arange(m)/SR; ir = np.stack([band(s.r.standard_normal(m)*np.exp(-t/tail*6.9), 180, 5200, 1) for _ in range(2)], 1); ir /= np.sqrt((ir**2).sum(0)); y = s.L + wet*np.stack([fftconvolve(s.wet[:, i], ir[:, i])[:s.n] for i in range(2)], 1)
        for sec, g in echo: k = int(sec*SR); y[k:] += band(s.wet.T, 200, 2600).T[:-k][:, ::-1]*g
        y = np.stack([band(y[:, i], 38, None) for i in range(2)], 1); rms = np.sqrt(smooth((y**2).mean(1), .05, SR)); y *= (1/np.maximum(1, rms/loud)**.45)[:, None]      # holds the loudest places back a little
        y = np.stack([resample_poly(y[:, i], OUT, SR) for i in range(2)], 1); g = peak/np.percentile(np.abs(y), 99.95); print('gain that fills the file', round(g, 3)); y *= gain or g; y = np.tanh(y*.92)/np.tanh(.92)*peak; y = np.clip(y, -.97, .97); n = len(y); f = int(.18*OUT); y[-f:] *= np.linspace(1, 0, f)[:, None]; y[:7200] *= np.linspace(0, 1, 7200)[:, None]**1.5
        with wave.open(path, 'wb') as w: w.setnchannels(2); w.setsampwidth(2); w.setframerate(OUT); w.writeframes((y*32767).astype('<i2').tobytes())
        print(path, n/OUT, 's', n*4, 'bytes', 'rms', round(20*np.log10(np.sqrt((y**2).mean())), 1), 'dB'); return y
STONES_ = ((1.74, 620, .15, .25), (2.14, 480, .14, .3), (2.55, 700, .17, .25), (2.84, 540, .12, .35), (3.5, 660, .10, .3), (3.95, 590, .12, .2), (4.60, 450, .14, .15))       # when, how high, how loud, how far to the right of the car
THUMPS = ((1.22, .20), (1.46, .16), (2.0, .20), (2.17, .16), (3.39, .18), (4.24, .34), (4.56, .22), (4.79, .26), (7.56, .34))                  # where the wheels drop on the way: when, how hard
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
def desert(path, engine=.105, stones=1., wind=1.):
    import desert_track as K; s = Sound(K.track(), 10.8, 5); t = s.t; v, slip, lock = s.of('speed'), s.of('slip'), s.of('lock')
    air = 1 - step(t, 7.8, 9.2); w = np.clip(1 + .45*slow(s.n, .6, s.r), .2, 2.4); s.put(band(s.white(), 120, 520, 1)*.030*wind*w*air, -.5, .1); s.put(band(s.white(), 140, 600, 1)*.027*wind*np.roll(w, SR//2)*air, .5, .1)
    rpm = 1.632*keys((0, 2300), (.8, 2150), (1.3, 2000), (1.8, 2600), (2.6, 3000), (3.1, 2500), (3.7, 1900), (4.4, 2050), (5.2, 2650), (5.8, 2350), (6.6, 1600), (7.2, 1100), (7.7, 800), (12, 780))(t)
    load = keys((0, .5), (.8, .35), (1.3, .55), (1.8, .9), (2.6, 1.), (3.1, .55), (3.7, .15), (4.4, .25), (4.9, .6), (5.4, .5), (5.9, .15), (8, .05), (12, .05))(t); s.motor(rpm, load, engine*(1 - step(t, 7.45, 7.95)))
    slide = lock*np.clip(v/2.5, 0, 1); going = np.clip(v/6, 0, 1.3)
    s.put(band(s.white(), 90, 554, 1)*(1 + .25*slow(s.n, 18, s.r))*.187*going**1.2, room=.1)                                                # the tyres, deep
    crumble = np.clip(1 + .42*slow(s.n, 40, s.r) + .22*slow(s.n, 130, s.r), .15, 2.6); s.put(band(s.white(), 380, 2300, 1)*crumble*stones*(.044*going + .055*slip + .15*slide), room=.15)       # sand and grit under them
    for at, f, vol, p in STONES_: s.stone(at, f, vol*stones, p)
    for at, vol in THUMPS: s.soft(at, vol)
    for at, f, vol in ((9.02, 392., .085), (9.18, 587.33, .085), (9.36, 783.99, .09)): s.bell(at, f, vol, 1.3)
    return s.finish(path, .5, .25, ((.34, .07), (.52, .04)), gain=DESERT)
if __name__ == '__main__': (lot if sys.argv[1] == 'lot' else desert)(sys.argv[2])
