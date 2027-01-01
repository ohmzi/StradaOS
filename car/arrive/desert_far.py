"""The view behind the desert: table mountains in late sun, worked out from a made-up map of heights. 120 degrees round, from -2 to 16 up."""
import numpy as np
from scipy.ndimage import gaussian_filter, map_coordinates
from mesh import noise
SUN = np.array([-.70, -.56, .44]); SUN = SUN/np.linalg.norm(SUN)
TOP, FOOT, WIDE = 16., -2., 60.
SKYLINE = np.array([.86, .66, .50]); HAZE = np.array([.80, .60, .48])
def sky(az, el, clouds=None):                                             # degrees round from straight ahead, degrees up
    e = np.clip(el, 0, 90)[..., None]; c = np.array([.13, .27, .52]) + (np.array([.34, .47, .62]) - [.13, .27, .52])*np.exp(-e/16) + (SKYLINE*1.02 - [.34, .47, .62])*np.exp(-e/4.6)
    d = np.cos(np.radians(el))*np.cos(np.radians(az - np.degrees(np.arctan2(SUN[0], SUN[1])))); c = c + np.array([.30, .16, .04])*np.clip(d, 0, 1)[..., None]**3*np.exp(-e/12)
    if clouds is not None: c = c + (np.array([1.02, .80, .66]) - c)*clouds[..., None]
    return c
def strata(z, x, y):                                                      # the layers of the rock: its colour by height
    w = z + 5*(noise_at(1, x, y, 900) - .5)*2; b = np.interp(w % 64, np.arange(0, 65, 4), BANDS); b2 = np.interp(w % 11, np.arange(0, 12, 1), BANDS2)
    t = np.clip(.62*b + .38*b2, 0, 1)[..., None]; return np.array([.33, .085, .035])*(1 - t) + np.array([.70, .31, .155])*t
_r = np.random.default_rng(77); BANDS = np.r_[_r.random(16), 0]; BANDS[-1] = BANDS[0]; BANDS2 = np.r_[_r.random(11), 0]; BANDS2[-1] = BANDS2[0]
_F = {1: noise(1024, 1, 10, 51), 2: noise(1024, 6, 60, 52), 3: noise(1024, 50, 300, 53)}
def noise_at(k, x, y, size): f = 1024/size; return map_coordinates(_F[k], [np.asarray(y)*f, np.asarray(x)*f], order=1, mode='grid-wrap')
# azimuth, distance, how wide, how high (metres), how long against its width, which way it lies
MESAS = [(-57, 1500, 210, 190, 2.0, .2), (-41, 950, 58, 170, 1.35, .5), (-33, 2700, 260, 210, 2.4, -.1), (-21.5, 1120, 40, 205, 1.2, .3), (-16.5, 1160, 15, 150, 1.1, 0.), (-4, 2900, 300, 200, 2.0, .15), (9, 1180, 66, 190, 1.5, -.3), (21, 2300, 130, 235, 1.5, .2), (29, 1100, 30, 190, 1.2, .1), (44, 1250, 120, 185, 1.8, -.2), (57, 1700, 260, 240, 2.0, .3)]
def heights(cell=3.):
    x = np.arange(-3300, 3300, cell); y = np.arange(60, 3300, cell); X, Y = np.meshgrid(x, y); R = np.clip((np.hypot(X, Y) - 250)/900, 0, 1); H = R*(34*(noise_at(1, X, Y, 2400) - .5) + 7*(noise_at(2, X, Y, 1500) - .5))
    wob = (noise_at(2, X, Y, 700) - .5)*2; fl = (noise_at(3, X, Y, 1100) - .5)*2; calm = gaussian_filter(wob, 9)
    for az, dist, r, top, long, a in MESAS:
        cx, cy = dist*np.sin(np.radians(az)), dist*np.cos(np.radians(az)); c, s = np.cos(a), np.sin(a); u, v = ((X - cx)*c + (Y - cy)*s)/long, -(X - cx)*s + (Y - cy)*c
        d = (u**4 + v**4)**.25 - r*(1 + .34*wob) - 5*fl                                                                # metres outside its edge
        cliff = top*(.42 + .58*np.clip(-d/(3 + .04*r), 0, 1)) + 3*fl; step_ = top*.74; cliff = np.where((d < 2) & (d > -.14*r*(1 + wob)), np.minimum(cliff, step_*(1 + .10*wob)), cliff)
        d2 = (u**4 + v**4)**.25 - r*(1 + .34*calm); foot = top*.44*np.clip(1 - np.maximum(d2, 0)/(top*1.25*(1 + .4*calm)), 0, 1)**1.45; H = np.maximum(H, np.where(d < 0, cliff, foot*(1 + .07*wob) + 1.1*fl*(d < 90)))
    return x, y, H
def build(W, Hh):
    cell = 3.; x, y, H = heights(cell); dx, dy = np.gradient(H, cell, axis=1), np.gradient(H, cell, axis=0); N = np.stack([-dx, -dy, np.ones_like(H)], 2); N /= np.linalg.norm(N, axis=2, keepdims=True)
    lit = np.ones_like(H); k = SUN[2]/np.hypot(*SUN[:2]); ux, uy = SUN[:2]/np.hypot(*SUN[:2])                            # what stands between it and the sun
    for m in np.r_[np.arange(1, 12), np.arange(13, 60, 3), np.arange(64, 190, 8)]:
        ox, oy = int(round(ux*m)), int(round(uy*m)); S = np.roll(H, (-oy, -ox), (0, 1)); lit = np.minimum(lit, np.clip(1 - (S - H - m*cell*k)/5., 0, 1))
    ao = np.clip(1 - (gaussian_filter(H, 7) - H)/70, .35, 1.15)
    az = np.radians(np.linspace(-WIDE, WIDE, W)); el = np.linspace(TOP, FOOT, Hh); D = np.r_[np.arange(62, 400, 5), np.arange(400, 1500, 4), np.arange(1500, 3250, 7)]; eye = 2.4; best = np.full(W, -90.); hit = np.zeros((Hh, W)) ; done = np.full(W, Hh)        # row below which everything is filled
    for dd in D:
        px, py = dd*np.sin(az), dd*np.cos(az); h = map_coordinates(H, [(py - y[0])/cell, (px - x[0])/cell], order=1, mode='nearest'); e = np.degrees(np.arctan2(h - eye, dd)); row = np.clip(np.ceil((TOP - e)/(TOP - FOOT)*(Hh - 1)), 0, Hh).astype(int)
        for j in np.flatnonzero(row < done): hit[row[j]:done[j], j] = dd; done[j] = row[j]
    E, A = np.meshgrid(el, np.degrees(az), indexing='ij'); c1 = gaussian_filter(noise(0, 1, 26, 61, (Hh, W)), (3, 26)); c1 = (c1 - c1.min())/np.ptp(c1); wis = noise(0, 3, 160, 62, (Hh, W)); wis = gaussian_filter(wis, (.6, 5)); cl = np.clip((c1 - .47)*2.4 + (wis - .5)*.9, 0, 1)*np.clip((E - 2)/5, 0, 1)*.55
    img = sky(A, E, cl); g = hit > 0; dd = np.where(g, hit, 1); ar = np.radians(A); px, py = dd*np.sin(ar), dd*np.cos(ar); z = eye + dd*np.tan(np.radians(E)); q = [(py - y[0])/cell, (px - x[0])/cell]; f = lambda a: map_coordinates(a, q, order=1, mode='nearest')
    n = np.stack([f(N[:,:,i]) for i in range(3)], 2); rough = noise(0, 40, 700, 63, (Hh, W)) - .5; n[..., 0] += rough*1.1; n[..., 2] += (noise(0, 60, 800, 64, (Hh, W)) - .5)*.5; n /= np.linalg.norm(n, axis=2, keepdims=True)
    rock = strata(z, px, py); steep = np.clip((1 - n[..., 2] - .12)/.35, 0, 1)[..., None]; plain = np.array([.56, .265, .135])*(.85 + .3*noise_at(2, px, py, 260))[..., None]; bush = np.clip((noise_at(3, px, py, 420) - .56)*9, 0, 1)[..., None]*(1 - steep); plain = plain*(1 - .55*bush) + np.array([.13, .14, .075])*.55*bush
    base = plain*(1 - steep) + rock*steep; close = np.clip((560 - dd)/260, 0, 1); L = np.clip(n@SUN, 0, 1)*f(lit)*(1 - close) + .44*close; light = L[..., None]*np.array([1.72, 1.28, .84]) + (f(ao)*(1 - close) + close)[..., None]*np.array([.26, .33, .46])*(.55 + .45*n[..., 2:3]); c = base*light*(1 + .25*rough[..., None])
    fog = (1 - np.exp(-dd/4300))[..., None]*.90; c = c*(1 - fog) + HAZE*.78*fog; img = np.where(g[..., None], c, img); return gaussian_filter(img, (.45, .45, 0)), g
if __name__ == '__main__':
    from PIL import Image; import time; t = time.time(); im, g = build(2048, 307); print(time.time() - t); Image.fromarray((np.sqrt(1 - np.exp(-1.35*im))*255).astype('u1')).save('/tmp/arr/far.png')
