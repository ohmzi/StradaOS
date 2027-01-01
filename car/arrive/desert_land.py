"""The shape of the desert round the SUV's arrival: a flat place to park, and a small rocky hill on the way."""
import numpy as np
from scipy.ndimage import map_coordinates
from mesh import noise
_N = {k: noise(512, lo, hi, s) - .5 for k, (lo, hi, s) in dict(a=(1, 6, 41), b=(4, 24, 42), c=(20, 90, 43)).items()}
def nz(k, x, y, size): f = 512/size; return map_coordinates(_N[k], [np.asarray(y)*f, np.asarray(x)*f], order=1, mode='grid-wrap')*2     # -1..1, repeats after size metres
def st(x, a, b): u = np.clip((x - a)/(b - a), 0, 1); return u*u*(3 - 2*u)
PATH_Y, HILL = -5.2, 13.0
STONES = [(17.9, -4.35, .17, .42), (17.0, -6.1, .15, .36), (16.0, -4.5, .13, .34), (15.1, -5.95, .18, .44), (11.3, -4.45, .17, .42), (10.2, -6.0, .15, .40), (9.0, -4.4, .12, .36), (20.6, -5.9, .11, .40)]      # under the wheels: x, y, how high, how wide
def ground(x, y, fine=True):
    if np.ndim(x) == 0 and np.ndim(y) == 0: return float(ground(np.array([x]), np.array([y]), fine)[0])
    x, y = np.broadcast_arrays(np.asarray(x, float), np.asarray(y, float)); wob = nz('b', x, y, 42)
    up = np.exp(-(np.abs(x - HILL - .8*wob)/4.25)**2.3)                                                    # along the way
    side = np.interp(y + .9*wob, [-30, -9.4, -7.9, -6.5, -3.6, -1.0, 2.5, 8, 14, 30], [0, .05, .42, .97, 1.0, 1.22, 1.62, 1.35, .6, .2])
    h = 2.45*up*side; way = np.exp(-((y - PATH_Y)/1.9)**4)                                                 # way: where it drives
    k = .46; t = h/k + .55*nz('b', x + 7, y, 23)*(1 - .6*way); led = k*(np.floor(t) + st(t - np.floor(t), .50, .98)); h = np.where(h > .12, h + (led - h)*np.clip((h - .12)/.3, 0, 1)*(.80 - .52*way), h)
    far = np.hypot(x - 2, (y + 2)*1.0); rough = st(far, 7, 20)*(1 - .75*way*st(-x, -40, -4))
    h = h + rough*(.55*nz('a', x, y, 90) + .20*nz('b', x, y, 40)) + st(y, 9, 40)*2.2*(.6 + .8*nz('a', x + 11, y, 70)) - st(-y, 10, 24)*.9 + .9*st(np.hypot(x - 2, y), 24, 70)*nz('a', x, y, 160)
    if fine: h = h + (.030*nz('c', x, y, 12) + .05*nz('c', x, y, 30))*(.18 + .82*np.maximum(rough, up))*(1 - .55*way)
    for sx, sy, sh, sr in STONES: r = np.hypot(x - sx, y - sy)/sr; h = h + sh*np.clip(1 - r**2.6, 0, 1)**.7
    return h
