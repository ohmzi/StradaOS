"""How each car drives in, 60 times a second: where it is, how it leans, what its wheels do and where the camera stands.
x = right on the screen, y = away from the camera, z = up, metres. The car ends at (0, 0), nose to +y: where the home screen draws it."""
import numpy as np
from scipy.interpolate import PchipInterpolator, CubicSpline
from scipy.ndimage import gaussian_filter1d
HZ, SUB = 60, 20                       # frames a second, and steps inside each one
G = 9.81
COLS = ('x y z heading pitch roll heave wFL wFR wRL wRR steer sFL sFR sRL sRR light brake left right '
        'tx ty tz yaw cpitch dist home world fade ambR ambG ambB keyX keyY keyZ keyR keyG keyB').split()
def keys(*kv):                         # smooth, and never past a key
    t, v = zip(*kv); f = PchipInterpolator(t, v); return lambda x: f(np.clip(x, t[0], t[-1]))
def flow(*kv):                         # smoother: for the camera, which has no reason to stop at a key
    t, v = zip(*kv); f = CubicSpline(t, v, bc_type='clamped'); return lambda x: f(np.clip(x, t[0], t[-1]))
def step(x, a, b): u = np.clip((x - a)/(b - a), 0, 1); return u*u*(3 - 2*u)
def smooth(v, sec, hz): return gaussian_filter1d(v, sec*hz, axis=0, mode='nearest')
def spring(goal, hz, freq, damp, x0=None):      # a weight on a spring that follows goal
    w = 2*np.pi*freq; x = np.array(goal[0] if x0 is None else x0, float); v = np.zeros_like(x); out = np.empty_like(goal)
    for i, g in enumerate(goal): v = v + (w*w*(g - x) - 2*damp*w*v)/hz; x = x + v/hz; out[i] = x
    return out
def turn(a, x, y): return np.cos(a)*x - np.sin(a)*y, np.sin(a)*x + np.cos(a)*y
def save(path, d, n):
    a = np.zeros((n, len(COLS)), '<f4')
    for i, c in enumerate(COLS): a[:, i] = d.get(c, 0)
    assert np.isfinite(a).all(); a.tofile(path); return a
