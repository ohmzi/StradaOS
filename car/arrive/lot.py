"""Builds the night parking lot of the sedan's arrival: scene.bin, track.bin and its pictures. Everything is drawn here, nothing is a photo.
Run: python lot.py <output folder> (that must exist)"""
import sys, numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageFile
from scipy.ndimage import gaussian_filter, gaussian_filter1d
from mesh import *
import lot_track, track as T
ImageFile.MAXBLOCK = 1 << 24; OUT = sys.argv[1]; CARS = '../../app/src/main/assets/car/'; FONT = '/usr/share/fonts/opentype/inter/Inter-%s.otf'
WALL = 34.                                                                # where the shops stand
LAMPS = [(-11, 2.7), (19, 2.7), (-26, 20.4), (4, 20.4), (34, 20.4), (4, -15), (-18, -15), (30, -15)]; WARM = np.array([1., .76, .50])
def jpg(name, a, q=90, size=None):                                         # size: a power of two, for small copies of it on the graphics chip
    i = Image.fromarray((np.clip(a, 0, 1)*255 + .5).astype('u1')); i = i.resize(size, Image.LANCZOS) if size else i; i.save(f'{OUT}/{name}.jpg', quality=q, subsampling=0, optimize=True)

# ── the ground, close: 4 m, repeats. red = how light, green and blue = its slope
n = 768; stones = noise(n, 60, 210, 1)*.55 + noise(n, 24, 70, 2)*.3 + noise(n, 3, 20, 3)*.15; h = gaussian_filter(stones, .7, mode='wrap'); gx, gy = [(np.roll(h, -1, k) - np.roll(h, 1, k))*9 for k in (1, 0)]
jpg('tile', np.stack([np.clip((stones - .5)*1.5 + .5, 0, 1), .5 + gx*.5, .5 - gy*.5], 2), 88, (1024, 1024))
# ── and wide: 32 m, repeats. red = where water stands, green = stains and wear, blue = cracks and the tar that fills them
n = 1024; water = noise(n, 1, 9, 11)*.72 + noise(n, 9, 60, 12)*.28; wear = noise(n, 2, 30, 13)*.5 + noise(n, 30, 200, 14)*.5
def crack(seed, width, count):
    r = np.random.default_rng(seed); im = Image.new('L', (n, n)); d = ImageDraw.Draw(im)
    for _ in range(count):
        x, y = r.uniform(0, n, 2); a = r.uniform(0, 2*np.pi); pts = [(x, y)]
        for _ in range(r.integers(30, 120)): a += r.normal(0, .28); x += 7*np.cos(a); y += 7*np.sin(a); pts.append((x, y))
        for ox in (-n, 0, n):
            for oy in (-n, 0, n): d.line([(px+ox, py+oy) for px, py in pts], fill=255, width=width)
    return np.asarray(im, float)/255
cracks = np.maximum(gaussian_filter(crack(5, 1, 46), .5)*1.3*noise(n, 2, 12, 15)*1.3, gaussian_filter(crack(9, 3, 7), .8)*.75)
jpg('wide', np.stack([water, wear, np.clip(cracks, 0, 1)], 2), 88)

jpg('soft', noise(256, 1, 22, 17), 90)                                     # for smoke

# ── the light that lies on the ground from everything that does not move: 128 x 72 m, kept as its square root
LX, LY, LW, LH = -60., -30., 128., 72.
def light_at(x, y):
    e = np.zeros(x.shape + (3,)) + np.array([.012, .021, .042])
    for lx, ly in LAMPS: r2 = (x-lx)**2 + (y-ly)**2; e += (510./(r2 + 52)**1.5)[..., None]*WARM*(1 - .25*np.exp(-r2/2.))[..., None]*1.25
    for a, b, col, p in SHOPS:                                            # the shop windows, each a row of small lights
        for sx in np.arange(a + 1, b, 2.): r2 = (x-sx)**2 + (y-WALL)**2 + 2.; e += (p*np.clip(WALL - y, 0, None)/r2**1.5)[..., None]*np.array(col)*2.2
    return e
# who is parked there: which place (2.75 m each), which row, what body, which way it looks
ROWS = [(17.7, 1), (23.1, -1)]; PARKED = [(-6,0,'',1), (-4,0,'suv/',1), (-1,1,'',-1), (1,0,'suv/',1), (4,1,'',1), (5,0,'',-1), (9,0,'suv/',-1), (10,1,'',1), (-9,1,'suv/',1)]
SHOPS = [(-46, -32, (.35, .45, .6), .25), (-31, -17, (.50, .84, 1.), 1.1), (-16, -3, (1., .70, .32), .55), (-2, 13, (1., .56, .30), 1.5), (14, 27, (.58, 1., .66), 1.0), (28, 42, (1., .42, .26), .9), (43, 56, (.3, .4, .6), .25)]
yy, xx = np.meshgrid(np.linspace(LY + LH, LY, 576), np.linspace(LX, LX + LW, 1024), indexing='ij'); E = light_at(xx, yy)
for k, row, _, _ in PARKED: dx, dy = np.maximum(np.abs(xx - k*2.75) - .72, 0), np.maximum(np.abs(yy - ROWS[row][0]) - 2.1, 0); E *= (1 - .86*np.exp(-(dx*dx + dy*dy)/.11))[..., None]      # and their shadow
jpg('light', np.sqrt(np.clip(E, 0, 2.)/2.), 95)

# ── the shops: 102 x 9 m
PX = 40; W, H = 102*PX, 9*PX; X0 = -46.
def X(x): return (x - X0)*PX
def Z(z): return H - z*PX
base = np.zeros((H, W, 3)); glow = np.zeros((H, W, 3)); r = np.random.default_rng(4)
def paint(fn, color, to, blur=0, add=True, scale=2):
    im = Image.new('L', (W*scale//2*1, H*scale//2*1)) if scale != 2 else Image.new('L', (W, H)); fn(ImageDraw.Draw(im)); a = np.asarray(im, float)/255
    if blur: a = gaussian_filter(a, blur)
    c = np.array(color, float); to[:] = to + a[..., None]*c if add else to*(1 - a[..., None]) + a[..., None]*c
def rect(x0, x1, z0, z1): return lambda d: d.rectangle([X(x0), Z(z1), X(x1) - 1, Z(z0) - 1], fill=255)
paint(rect(-46, 56, 0, 5.6), (.030, .030, .036), base, add=False)
brick = noise(0, 8, 400, 21, (H, W))[..., None]; base *= .7 + .6*brick
for z in np.arange(0, 3.4, .16): paint(lambda d: d.line([0, Z(z), W, Z(z)], fill=255, width=1), (.016, .015, .018), base, add=False)
paint(rect(-46, 56, 3.45, 5.3), (.026, .027, .034), base, add=False); paint(rect(-46, 56, 5.3, 5.6), (.040, .042, .052), base, add=False); paint(rect(-46, 56, 3.3, 3.45), (.012, .012, .014), base, add=False)
def shop(a, b, col, p, things):
    c = np.array(col)*p; z0, z1 = .45, 3.1; zz = np.linspace(0, 1, int((z1-z0)*PX))[:, None]
    room = np.ones((int((z1-z0)*PX), int((b-a-1.0)*PX), 3))*c*.34; h_, w_ = room.shape[:2]; yy = np.linspace(1, 0, h_)[:, None]; room *= (.35 + .9*yy**1.5)[..., None] + .22*np.exp(-((yy - .9)/.05)**2)[..., None]
    im = Image.fromarray(np.clip(room*200, 0, 255).astype('u1')); things(ImageDraw.Draw(im), w_, h_, c); room = np.asarray(im.filter(ImageFilter.GaussianBlur(1.3)), float)/200
    i, j = int(Z(z1)), int(X(a + .5)); base[i:i+h_, j:j+w_] = room
    for m in np.arange(a + .5, b - .4, (b - a - 1)/max(1, round((b-a-1)/2.2))): paint(rect(m - .05, m + .05, z0, z1), (.012,)*3, base, add=False)
    paint(rect(a + .5, b - .5, 2.52, 2.60), (.012,)*3, base, add=False); paint(rect(a + .5, b - .5, .40, .48), (.02,)*3, base, add=False)
    paint(rect(a + .3, b - .3, .0, 3.2), c*.07, glow, 30)
def shelves(d, w, h, c, rows=4, tone=1.):
    q = r
    for k in range(rows):
        y = h*(.30 + .62*k/rows); x = 0
        while x < w:
            e = q.uniform(5, 16); t = q.uniform(8, h*.13); k3 = q.uniform(.25, 1., 3)*tone; 
            if q.random() < .86: d.rectangle([x, y + h*.15 - t, x + e, y + h*.15], fill=tuple(int(v) for v in np.clip(c*k3*150, 0, 255)))
            x += e + q.uniform(0, 3)
        d.rectangle([0, y + h*.15, w, y + h*.15 + 2], fill=tuple(int(v) for v in np.clip(c*40, 0, 255)))
def washers(d, w, h, c):
    for row in (0, 1):
        for x in np.arange(8, w - 30, 33): y = h*(.42 + .29*row); d.rectangle([x, y, x + 30, y + 29], fill=tuple(int(v) for v in np.clip(c*150, 0, 255))); d.ellipse([x + 5, y + 5, x + 25, y + 25], fill=(18, 26, 34), outline=(150, 160, 170), width=2); d.rectangle([x + 3, y + 1, x + 27, y + 3], fill=(90, 110, 120))
def counter(d, w, h, c):
    for x in np.arange(10, w - 60, 62): d.rectangle([x, h*.14, x + 54, h*.36], fill=tuple(int(v) for v in np.clip(c*[150, 130, 90], 0, 255))); [d.line([x + 5, h*(.18 + .045*i), x + 5 + r.uniform(20, 44), h*(.18 + .045*i)], fill=(40, 20, 16), width=2) for i in range(4)]
    d.rectangle([0, h*.60, w, h*.93], fill=tuple(int(v) for v in np.clip(c*70, 0, 255))); d.rectangle([0, h*.58, w, h*.61], fill=tuple(int(v) for v in np.clip(c*190, 0, 255)))
    for x in np.arange(12, w - 20, 13): d.ellipse([x, h*.66, x + 9, h*.66 + 8], fill=tuple(int(v) for v in np.array([[200, 90, 120], [170, 110, 50], [90, 46, 26], [210, 190, 160]])[r.integers(4)]), outline=(60, 30, 20)); d.ellipse([x + 3, h*.66 + 3, x + 5, h*.66 + 5], fill=(50, 24, 18))
    for x in (w*.22, w*.68): d.ellipse([x, h*.36, x + 15, h*.36 + 17], fill=(34, 22, 20)); d.rectangle([x - 5, h*.36 + 15, x + 20, h*.60], fill=(46, 32, 34))      # somebody at the counter
things = [lambda *a: None, washers, lambda *a: shelves(*a, 3, .8), counter, lambda *a: shelves(*a, 4), lambda *a: shelves(*a, 2, .5), lambda *a: None]
for (a, b, col, p), th in zip(SHOPS, things): shop(a, b, col, p, th)
zz, xx = np.mgrid[0:H, 0:W]; zz = (H - zz)/PX; xx = xx/PX + X0                # small lamps wash the band over the windows
for x in np.arange(-44.5, 56, 3.4): dz = 5.22 - zz; base += (np.exp(-((xx - x)/(.16 + .34*np.clip(dz, 0, 9)))**2)*np.exp(-dz/.75)*(dz > 0)*(zz > 3.45))[..., None]*np.array([.16, .11, .065])
def text(s, x, z, size, font='ExtraBold'):
    f = ImageFont.truetype(FONT % font, int(size*PX)); return lambda d: d.text((X(x), Z(z)), s, font=f, fill=255, anchor='mm')
def tube(d, color):                                                       # a bent glass tube: white hot in the middle, its colour round it
    a = np.asarray(d, float)/255; c = np.array(color); base[:] = base + (gaussian_filter(a, .8)*1.5)[..., None]*(c*.8 + .25); glow[:] = glow + (gaussian_filter(a, 5)*1.1)[..., None]*c + (gaussian_filter(a, 22)*1.9)[..., None]*c
def neon(s, x, z, size, color, font='SemiBold', thin=False):
    f = ImageFont.truetype(FONT % font, int(size*PX)); im = Image.new('L', (W, H)); d = ImageDraw.Draw(im)
    if thin: d.text((X(x), Z(z)), s, font=f, fill=150, anchor='mm')
    else: d.text((X(x), Z(z)), s, font=f, fill=0, anchor='mm', stroke_width=3, stroke_fill=255); d.text((X(x), Z(z)), s, font=f, fill=0, anchor='mm')
    tube(im, color)
def donut(x, z, size):                                                    # iced, with sprinkles
    a = np.linspace(0, 2*np.pi, 120); w = size*(1 + .05*np.sin(a*9)); ring = lambda r_: [(X(x) + PX*q*np.cos(b), Z(z) + PX*q*np.sin(b)) for q, b in zip(np.broadcast_to(r_, a.shape), a)]
    im = Image.new('L', (W, H)); d = ImageDraw.Draw(im); d.line(ring(w), fill=255, width=4); d.line(ring(size*.34), fill=255, width=3); tube(im, (1., .20, .46)); q = np.random.default_rng(12)
    for k, c in enumerate([(1., .8, .2), (.3, .9, 1.), (1., .95, .85)]):
        im = Image.new('L', (W, H)); d = ImageDraw.Draw(im)
        for b in np.arange(4)*np.pi/2 + k*.52 + .2: u = size*(.56 + .17*(k % 2)); e = q.uniform(0, 3); X_, Z_ = X(x) + PX*u*np.cos(b), Z(z) + PX*u*np.sin(b); d.line([X_ - 2.6*np.cos(e), Z_ - 2.6*np.sin(e), X_ + 2.6*np.cos(e), Z_ + 2.6*np.sin(e)], fill=220, width=3)
        tube(im, np.array(c)*.8)
donut(.9, 4.40, .66); neon('DONUTS', 6.0, 4.38, 1.35, (1., .22, .48)); neon('OPEN 24 H', 10.2, 2.05, .42, (.2, .85, 1.), 'Bold', True); neon('DINER', 35, 4.4, 1.3, (1., .25, .10)); neon('LAUNDRY', -24, 4.4, 1.1, (.30, .72, 1.))
paint(text('MARKET', 20.5, 4.4, 1.05), (.55, .85, .58), base, .7); paint(text('MARKET', 20.5, 4.4, 1.05), (.25, .45, .28), glow, 10); paint(text('BOOKS', -9.5, 4.4, .95, 'Bold'), (.42, .34, .20), base, .7)
front = 1 - np.exp(-1.35*(base + glow)); jpg('shops', np.sqrt(front), 90, (4096, 512))

# ── the town behind: 120 degrees round and 16 up from -1
W2, H2 = 3072, 410; el = np.linspace(15, -1, H2)[:, None]; az = np.linspace(-60, 60, W2)[None]
sky = np.array([.007, .011, .024])*(1 + 1.0*np.exp(-el/9.))[..., None] + np.array([.13, .070, .045])*np.exp(-np.maximum(el, 0)/3.2)[..., None]*(.55 + .45*np.cos(np.radians(az*1.6 - 10)))[..., None] + np.array([.018, .050, .070])*np.exp(-np.maximum(el, 0)/6.)[..., None]
cloud = gaussian_filter(noise(0, 1, 30, 31, (H2, W2)), (4, 16)); cloud = (cloud - cloud.min())/np.ptp(cloud); cloud = np.clip((cloud - .45)*2.0, 0, 1)*np.clip(el/6, 0, 1); sky = np.broadcast_to(sky, (H2, W2, 3))*(1 + .5*cloud[..., None]) + cloud[..., None]*np.array([.016, .011, .013]); town = sky.copy(); r = np.random.default_rng(8)
for depth, (lo, hi, count, haze, win) in enumerate([(3.0, 10.5, 74, .74, 2.0), (2.0, 8.0, 80, .52, 3.0), (1.2, 5.2, 90, .28, 4.0)]):       # three rows of houses, the far ones in the haze
    for _ in range(count):
        c0 = r.uniform(-60, 60); w_ = r.uniform(1.0, 3.2)*(1 + .25*depth); tall = lo + (hi - lo)*r.random()**2.0*np.exp(-((c0 - 9)/34)**2)*1.0; i0 = np.searchsorted(-el[:, 0], -tall); j0, j1 = [int(np.clip((v + 60)/120*W2, 0, W2)) for v in (c0 - w_/2, c0 + w_/2)]
        if j1 - j0 < 8 or i0 >= H2 - 4: continue
        back = np.array([.014, .018, .030])*(1 - haze) + haze*np.array([.066, .050, .052]); b = np.ones((H2 - i0, j1 - j0, 3))*back; px = int(win + 2); lit = r.uniform(.10, .55); tone = np.array([(1., .78, .48), (.85, .92, 1.), (1., .66, .36)][r.integers(3)])
        for y in range(4, H2 - i0 - 2, px + 2):
            on = r.random((j1 - j0)//px + 1) < lit*(.35 if r.random() < .35 else 1.); v = np.repeat(on*r.uniform(.25, 1., len(on)), px)[:j1 - j0]; v[::px] = 0; b[y:y + max(1, px//2)] += v[None, :, None]*tone*(.34*(1 - haze) + .07)
        if r.random() < .35: m = (j1 - j0)//2; town[max(0, i0 - 14):i0, j0 + m:j0 + m + 1] = back*1.3
        town[i0:, j0:j1] = b
        if r.random() < .3: m = j0 + (j1 - j0)//2; yy, xx = np.ogrid[max(0, i0-24):i0+8, max(0, m-14):min(W2, m+14)]; town[max(0, i0-24):i0+8, max(0, m-14):min(W2, m+14)] += (np.exp(-((yy - i0 + 14)**2 + (xx - m)**2)/6.)*.9)[..., None]*np.array([1., .10, .08])
town = town + gaussian_filter(np.maximum(town - .08, 0), (5, 5, 0))*.9; town = gaussian_filter(town, (.5, .5, 0)); mist = np.exp(-np.maximum(el, 0)/1.6)[..., None]*.55; town = town*(1 - mist) + mist*np.array([.075, .055, .050])
jpg('far', np.sqrt(1 - np.exp(-1.6*town)), 90)

# ── what the paint and the glass of the car mirror: the whole sky seen from its place as a disc, straight up in the middle, level at the rim
n = 256; v, u = np.meshgrid(np.linspace(1, -1, n), np.linspace(-1, 1, n), indexing='ij'); rr = np.maximum(np.hypot(u, v), 1e-6); z = np.clip((1 - rr**2)/(1 + rr**2), 0, 1); k = np.sqrt(1 - z*z)/rr; dx, dy = u*k, v*k
env = np.ones((n, n, 3))*np.array([.012, .019, .038])*(1 + 1.2*np.exp(-z/.25))[..., None] + np.array([.16, .09, .06])*np.exp(-z/.09)[..., None]
azi = np.degrees(np.arctan2(dx, dy)); a = np.clip((np.abs((azi + 180) % 360 - 180) + 0)/120, 0, 1); fx = np.clip(((azi/60 + 1)/2), 0, 1)*(W2 - 1); mirror = np.abs(((azi/60 + 1)/2) % 2 - 1); mirror = 1 - mirror
ev = np.degrees(np.arcsin(z)); i = np.clip((15 - ev)/16*H2, 0, H2 - 1).astype(int); t2 = town[i, (np.clip(mirror, 0, 1)*(W2 - 1)).astype(int)]; env = np.where((ev < 14)[..., None], np.maximum(env, t2*1.2), env)
sh = 1 - np.exp(-1.35*(base + glow)); hit = dy > .05; zz = np.where(hit, 1.0 + z/np.maximum(dy, .05)*(WALL - 2), 99); xx = np.where(hit, 5 + dx/np.maximum(dy, .05)*(WALL - 2), 999); inn = hit & (zz < 8.9) & (xx > -45.9) & (xx < 55.9)
env[inn] = (sh[np.clip(H - zz*PX, 0, H - 1).astype(int), np.clip((xx - X0)*PX, 0, W - 1).astype(int)]*1.5)[inn]
for lx, ly in LAMPS: q = np.array([lx - 4, ly - 2, 7.6]); l = np.linalg.norm(q); q = q/l; env += (np.exp(-np.maximum(0, 1 - (dx*q[0] + dy*q[1] + z*q[2]))/.0022)*min(7., 700/l**2))[..., None]*(WARM*.8 + .2)
jpg('room', np.sqrt(np.clip(gaussian_filter(env, (.6, .6, 0)), 0, 2.2)/2.2), 95)

# ── things that stand about
s = Scene(); metal = (.16, .165, .18); stone = (.33, .32, .30); grime = np.random.default_rng(3)
s.add('floor', [(-60,-30,0), (68,-30,0), (68,WALL+1,0), (-60,WALL+1,0)], [(0,1,2), (0,2,3)], (0,0,1))
s.add('shops', [(X0,WALL,0), (X0+102,WALL,0), (X0+102,WALL,9), (X0,WALL,9)], [(0,1,2), (0,2,3)], (0,-1,0))
s.add('things', *flat(*[np.array(a) for a in ([(X0,WALL-2.6,.14), (X0+102,WALL-2.6,.14), (X0+102,WALL,.14), (X0,WALL,.14), (X0,WALL-2.6,0), (X0+102,WALL-2.6,0)], [(0,1,2), (0,2,3), (4,5,1), (4,1,0)])]), None, stone)
for i, (x, y) in enumerate(LAMPS):
    s.add('things', *lathe([(.30,0), (.30,.62), (.27,.68), (.0,.68)], 18, (x,y,0)), None, (.26,.22,.10) if i < 5 else stone); s.add('things', *lathe([(.085,.6), (.06,8.3), (0,8.3)], 10, (x,y,0)), None, metal)
    for o in (-1, 1): s.add('things', *box(x + min(0,o*1.0), x + max(0,o*1.0), y-.04, y+.04, 8.20, 8.28), None, metal); s.add('things', *box(x+o*1.0-.34, x+o*1.0+.34, y-.16, y+.16, 8.14, 8.27), None, metal); s.add('things', *box(x+o*1.0-.28, x+o*1.0+.28, y-.12, y+.12, 8.125, 8.139), None, (1,.86,.62), e=1.)
for y, way in ROWS:
    for k in range(-14, 20): s.add('things', *box(k*2.75-.85, k*2.75+.85, 20.4-way*(.52)-.08, 20.4-way*(.52)+.08, 0, .13), None, stone)
cars = {k: old_car(CARS + k + 'car.bin', CARS + k + 'paint.png') for k in ('', 'suv/')}; colors = [(.30,.31,.33), (.11,.016,.018), (.035,.06,.14), (.30,.30,.29), (.022,.024,.028), (.10,.13,.11), (.20,.18,.14)]
for i, (k, row, body, face) in enumerate(PARKED):
    P, F, N, D, R = cars[body]; y = ROWS[row][0]; a = np.pi/2*face + grime.normal(0, .015); c, q = np.cos(a), np.sin(a); ro = np.array([[c, q, 0], [-q, c, 0], [0, 0, 1]]); col = np.array(colors[i % 7])*np.ones((len(P), 3)); col[R > .4] = (.30, .012, .016)
    s.add('cars', P@ro + [k*2.75 + grime.normal(0, .07), y + grime.normal(0, .12), 0], F, N@ro, col, e=.55 + .35*D)
    for wx in (1.45, -1.38) if body == '' else (1.33, -1.33):
        for wy in (.78, -.78): t_ = np.linspace(0, 2*np.pi, 15); pr = [(0, -.105), (.20, -.105), (.33, -.10), (.335, 0), (.33, .10), (.20, .105), (0, .105)]; G_ = np.array([[(wx + rr_*np.cos(u_), wy + yy_, .335 + rr_*np.sin(u_)) for u_ in t_] for rr_, yy_ in pr]); v_, f_ = grid(G_, True); cc = np.where((np.hypot(v_[:,0]-wx, v_[:,2]-.335) < .25)[:,None], .20, .012)*np.ones((len(v_), 3)); s.add('cars', v_@ro + [k*2.75, y, 0], f_, None, cc, e=.2)

def runs(on): i = np.flatnonzero(on); return [m for m in np.split(i, np.flatnonzero(np.diff(i) > 1) + 1) if len(m) > 2]
# ── what the tyres leave: black lines and smoke, each born when the car passes
t, hz, d = lot_track.track(); rng = np.random.default_rng(6)
for name, ax, side in (('R', lot_track.AXR, 1), ('R', lot_track.AXR, -1), ('F', lot_track.AXF, 1), ('F', lot_track.AXF, -1)):
    i = np.arange(0, len(t), 30); c, q = np.cos(d['heading'][i]), np.sin(d['heading'][i]); w = np.stack([d['x'][i] + c*ax - q*side*.78, d['y'][i] + q*ax + c*side*.78], 1); u = np.gradient(w, axis=0); u /= np.maximum(np.linalg.norm(u, axis=1, keepdims=True), 1e-4)
    across = np.abs(u[:,0]*-q + u[:,1]*c)*.10 + .095; nrm = np.stack([-u[:,1], u[:,0]], 1); on = T.smooth(np.clip((d['slip'+name][i] - 1.2)/4, 0, 1)*(.9 if name == 'R' else .55)*(.75 + .25*side*np.sign(d['al'][i])), .03, hz/30)
    for k in runs(on > .02):
        P = np.stack([np.c_[w[k] + nrm[k]*across[k, None]*o, np.full(len(k), .004)] for o in (-1, 1)], 1); v_, f_ = grid(P); o = np.tile([-1., 1.], len(k)); s.add('marks', v_, f_, (0,0,1), (0,0,0), w=np.repeat(t[i][k]/16, 2), e=o, a=np.repeat(on[k], 2))
def puffs(rows):                                                          # one square each, turned to the camera by stage.vert; the far ones first
    rows = sorted(rows, key=lambda p: -p[2]); P, N, C, w, e, a = [], [], [], [], [], []
    for t0, x, y, z, vx, vy, vz, size, life, seed in rows:
        for cx, cy in ((-1,-1), (1,-1), (1,1), (-1,1)): P.append((x, y, z)); w.append(t0/16); N.append((vx/6, vy/6, vz/6)); e.append(seed); C.append((cx*.5+.5, cy*.5+.5, size/4)); a.append(life/4)
    F = np.concatenate([np.array([(0,1,2), (0,2,3)]) + 4*i for i in range(len(rows))]); return P, F, N, C, w, e, a
rows = []; acc = 0.
for i in range(0, len(t), 20):
    f_ = np.clip((d['slipR'][i] - 3)/8, 0, 1)*(1 if t[i] < 6.3 else .8); acc += f_*.62*(1 if t[i] > 1.3 else 0)
    while acc > 1:
        acc -= 1; side = rng.choice([-1, 1]); c, q = np.cos(d['heading'][i]), np.sin(d['heading'][i]); x, y = d['x'][i] + c*(-1.5) - q*side*.78, d['y'][i] + q*(-1.5) + c*side*.78; v = rng.uniform(1.0, 2.6); a = d['heading'][i] + np.pi + rng.normal(0, .5)
        rows.append((t[i] + rng.uniform(0, .01), x, y, .22, v*np.cos(a) + .4, v*np.sin(a), rng.uniform(.25, .7), rng.uniform(1.0, 1.9), rng.uniform(1.3, 2.3), rng.uniform(-1, 1)))
s.add('smoke', *puffs(rows)); print('puffs', len(rows)); s.save(OUT + '/scene.bin')
x, y = d['x'][::T.SUB], d['y'][::T.SUB]; E = light_at(x, y); E = E*.40 + E.mean(1, keepdims=True)*.60; way = np.zeros((len(x), 3)); amount = np.zeros(len(x))      # its paint keeps its own colour under the yellow lamps
for lx, ly in LAMPS: q = np.stack([lx - x, ly - y, np.full(len(x), 7.4)], 1); l = np.linalg.norm(q, axis=1); k = 74*7.4/l**3; way += q/l[:, None]*k[:, None]; amount += k
way /= np.linalg.norm(way, axis=1, keepdims=True); d = {k: v[::T.SUB] for k, v in d.items()}
for i, k in enumerate('RGB'): d['amb'+k] = .22 + .50*E[:, i]; d['key'+k] = E[:, i]*1.35
for i, k in enumerate('XYZ'): d['key'+k] = way[:, i]
T.save(OUT + '/track.bin', d, int(lot_track.END*T.HZ))
