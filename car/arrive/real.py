"""The SUV's sound, built on real recordings: two car engines, a gravel road, steps on gravel, and stones that slide (see sounds/CREDITS.md).
An engine recording is cut by its own turns, and each speed is played from the moments when the engine really ran about that fast. It can then follow the car
without the smeared sound of a recording that is only sped up. The tyres, the crunch and the stones follow the same movement as the pictures."""
import os, wave, numpy as np
from scipy.signal import butter, sosfilt, resample_poly
SR, HERE = 48000, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'sounds')
def low(x, f, n=2): return sosfilt(butter(n, f, 'lowpass', fs=SR, output='sos'), x)
def high(x, f, n=2): return sosfilt(butter(n, f, 'highpass', fs=SR, output='sos'), x)
def rec(name):                                                            # one recording, as loud as it goes
    with wave.open(os.path.join(HERE, name + '.wav')) as w: y = np.frombuffer(w.readframes(w.getnframes()), '<i2')/32768; y = resample_poly(y, SR, w.getframerate())
    return y/np.abs(y).max()
def rate(y, q): n = int(len(y)/q); return np.interp(np.arange(n)*q, np.arange(len(y)), y)
def ease(y, a):                                                           # no hard edge where a piece starts or ends
    y = y.copy(); m = int(a*SR); y[:m] *= np.linspace(0, 1, m)**1.5; m = min(len(y)//3, int(.05*SR)); y[-m:] *= np.linspace(1, 0, m); return y
def looped(y, n, x=.3):
    x = int(x*SR); z = y.copy(); r = np.linspace(0, 1, x)
    while len(z) < n: z = np.r_[z[:-x], z[-x:]*np.sqrt(1 - r) + y[:x]*np.sqrt(r), y[x:]]
    return z
def phone(y): return sosfilt(butter(3, [380, 7000], 'bandpass', fs=SR, output='sos'), y)      # what a small speaker plays: the parts are balanced there
class Engine:
    M = 2048                                                              # samples for each turn
    def __init__(s, name, line, order):
        """line: (seconds, Hz) points close to one clear line of the recording. order: how many waves of it there are in one turn."""
        y = rec(name); T, F = zip(*line); n = int(.12*SR); w = np.hanning(n); ts = np.arange(T[0], T[-1] + 1e-6, .01); f = np.fft.rfftfreq(1 << 17, 1/SR); at = []
        for t in ts: c = int(t*SR); p = y[max(0, c - n//2):c + n//2]; S = np.abs(np.fft.rfft(np.pad(p, (0, n - len(p)))*w, 1 << 17)); g = np.interp(t, T, F); at.append(f[np.argmax(S*((f > g*.93) & (f < g*1.07)))])
        f = np.polyval(np.polyfit(ts, at, 5), ts)/order; ph = np.r_[0, np.cumsum((f[1:] + f[:-1])/2*np.diff(ts))]; s.n = int(ph[-1]*s.M); tt = np.interp(np.arange(s.n)/s.M, ph, ts)
        o = np.interp(tt*SR, np.arange(len(y)), y); s.f = np.interp(tt, ts, f); s.o = o/(np.sqrt(np.convolve(o**2, np.ones(4*s.M)/4/s.M, 'same')) + 1e-4)      # evened out, so that any two moments join
    def play(s, f, seed, turns=8, off=.10):
        """f: turns a second, for every sample."""
        r = np.random.default_rng(seed); M = s.M; ph = np.cumsum(f)/SR; L = turns*M; hop = L//2; N = int(ph[-1]*M) + 2*L; out = np.zeros(N); w = np.hanning(L + 1)[:-1]; goal = np.interp(np.arange(N)/M, ph, f); last = None; spots = np.arange(0, (s.n - L - M)//M)*M
        for a in range(0, N - L, hop):
            near = spots[np.argsort(np.abs(s.f[spots + hop] - goal[a + hop]*(1 + off*r.uniform(-1, 1))))[:5]]; p = last = int(r.choice(near[near != last]))
            if a: ref = out[a:a+hop]; d = max(range(-M, M, M//48), key=lambda d: float(ref@(s.o[p+d:p+d+hop]*w[:hop])) if p + d >= 0 and p + d + hop <= s.n else 0); p = p + d if 0 <= p + d <= s.n - L else p      # lined up with what already sounds
            out[a:a+L] += s.o[p:p+L]*w
        x = ph*M; i = np.clip(x.astype(int), 0, N - 2); g = x - i; return out[i]*(1 - g) + out[i+1]*g
ENGINES = {'inside': ('engine-inside', ((1.0, 233), (1.25, 222), (1.5, 193), (1.75, 172), (2.0, 143), (2.25, 125), (2.6, 98)), 4), 'accelerating': ('engine-accelerating', ((.15, 222), (.5, 230), (1, 245), (1.5, 258), (2, 268), (2.6, 278)), 4)}
# turns a second at rest and at most, the engines, how bright without and with load, then how loud each part is next to the engine, in dB on a small speaker
MIX = {'purr': dict(lo=26, hi=54, engines={'accelerating': 1., 'inside': .35}, bright=(1000, 2400), road=-5, crunch=-12, stones=-7),
       'strong': dict(lo=25, hi=68, engines={'accelerating': 1.}, bright=(1500, 4500), road=-8, crunch=-12, stones=-6),
       'rocky': dict(lo=27, hi=60, engines={'accelerating': 1., 'inside': .4}, bright=(1500, 3600), road=2, crunch=-4, stones=4)}
SLIDES = ((1.44, 0, .85, .55, .10), (1.62, 2, .80, .5, .20), (1.90, 1, .55, .45, .15), (2.34, 0, .74, .8, .15), (2.52, 2, .9, .6, .25), (2.78, 0, .95, .5, .30), (3.06, 1, .60, .4, .35), (3.40, 0, 1., .3, .25), (4.20, 2, .85, .4, 0.), (4.60, 0, .95, .3, .1), (6.90, 1, .62, .4, .1))      # where loose stones give way: when, which, how slow, how loud, how far to the right of the car
