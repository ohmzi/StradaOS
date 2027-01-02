"""Builds the stylized 2018 compact SUV (a Toyota RAV4, 2016-2018 shape): car.bin, paint.png, trim.png and fit.json.
Measured from side, front, rear and top views and the published size: 4.60 m long, 1.845 wide, 1.67 high without rails, 2.66 between wheels.
x = forward, y = left, z = up, metres, ground at 0. Run: python suv.py <output folder>"""
import sys, numpy as np
from scipy.interpolate import griddata
from PIL import ImageChops
from kit import *
import kit; kit.K = 16
OUT = sys.argv[1]
WF, WR, WZ, WRAD = 1.33, -1.33, .355, .355

# ── The body: a solid carved by a few curves (side, plan and end views) ──
Hood = curve([(2.30,.72),(2.20,.86),(2.10,.948),(2.0,1.005),(1.8,1.072),(1.6,1.120),(1.4,1.160),(1.2,1.192),(1.0,1.212),(.85,1.221),(.6,1.215),(0,1.17),(-1.1,1.19),(-1.6,1.25),(-1.9,1.29),(-2.4,1.30)])
Cabin = curve([(1.30,.90),(1.10,1.055),(.95,1.160),(.80,1.256),(.60,1.372),(.40,1.480),(.235,1.556),(.06,1.612),(-.23,1.650),(-.6,1.668),(-.95,1.664),(-1.46,1.636),(-1.76,1.602),(-1.83,1.545),(-1.91,1.452),(-2.10,1.235),(-2.19,1.12),(-2.4,.82)])
Wide = curve([(2.3,.885),(1.8,.905),(1.33,.918),(.9,.903),(0,.902),(-.7,.907),(-1.33,.920),(-1.8,.908),(-2.4,.875)])
Tuck = curve([(.15,.11),(.24,.060),(.31,.030),(.40,.020),(.47,.034),(.56,.034),(.66,.020),(.76,.004),(.84,.000),(.92,.008),(1.0,.030),(1.08,.060),(1.14,.094),(1.20,.145),(1.30,.26)])        # how far the side leans in, by height
TuckF = curve([(.15,.11),(.26,.045),(.36,.014),(.50,.002),(.64,.000),(.80,.004),(.88,.016),(.95,.045),(1.02,.095),(1.10,.175),(1.2,.30)])       # front wing
TuckR = curve([(.15,.10),(.28,.030),(.42,.006),(.58,.000),(.74,.000),(.84,.008),(.93,.028),(1.02,.052),(1.10,.072),(1.17,.104),(1.24,.155),(1.34,.26)])
Nose = curve([(.20,2.06),(.26,2.185),(.31,2.240),(.37,2.254),(.44,2.246),(.56,2.226),(.67,2.222),(.74,2.206),(.84,2.180),(.90,2.145),(.95,2.09),(1.02,1.98)])
NoseY = curve([(0,0),(.25,.014),(.45,.052),(.60,.110),(.72,.190),(.80,.285),(.86,.400),(.90,.55),(.95,.85)])
Tail = curve([(.20,2.18),(.28,2.285),(.34,2.325),(.44,2.346),(.545,2.346),(.585,2.325),(.625,2.270),(.72,2.254),(.85,2.236),(1.0,2.212),(1.1,2.192),(1.2,2.160),(1.3,2.10)])
TailY = curve([(0,0),(.25,.010),(.45,.036),(.60,.082),(.70,.140),(.78,.225),(.84,.335),(.89,.49),(.95,.80)])
Side = curve([(1.3,.70),(.9,.755),(.3,.775),(-.4,.778),(-1.0,.768),(-1.5,.745),(-1.9,.705),(-2.3,.65)])
FLOOR = .235
PLATE = [(-.3,1.085),(.375,1.085),(.310,.835),(-.3,.835)]
GRILLE = [(-.3,.590),(.55,.588),(.615,.558),(.720,.395),(.675,.362),(-.3,.354)]
UPPER = [(-.3,.752),(.455,.749),(.510,.720),(.570,.690),(.30,.672),(-.3,.664)]
FOG = [(.93,.700),(.690,.655),(.715,.585),(.790,.455),(.93,.440)]
BAR = [(-.3,.650),(.56,.648),(.650,.575),(.800,.400),(.760,.330),(.690,.345),(.720,.395),(.615,.575),(.55,.605),(-.3,.607)]      # the bumper bar that runs round the lower grille, proud of it
CHEEK = [(-.3,.870),(.30,.86),(.60,.800),(.95,.800),(.95,.720),(.62,.705),(.45,.768),(-.3,.770)]                                 # the swelling under the lamps
Shoulder = curve([(-2.1,1.105),(-1.5,1.095),(-.9,1.070),(.3,1.020),(.9,.985),(1.5,.965)]); Lower = curve([(-1.1,.640),(-.6,.560),(.8,.500)]); Crease = curve([(1.0,.60),(1.6,.46),(2.1,.30)])
def dent(poly, a, z, soft, rim=.007): t = np.clip((inside(poly, a, z, soft + rim)*(soft + rim) - rim)/soft, 0, 1); return t*t*(3-2*t)      # its wall starts inside the drawn edge, so the paint up to there stays calm
def swell(poly, a, z, soft): t = inside(poly, a, z, soft); return t*t*(3-2*t)
def solid(x, y, z):                                                  # < 0 inside
    y = np.abs(y); rf, rr = np.hypot(x-WF, z-WZ), np.hypot(x-WR, z-WZ)
    t = mix(mix(Tuck(z), TuckF(z), (x-.72)/.45), TuckR(z), (-.95-x)/.45)
    flare = .024 * (np.exp(-((rf-.462)/.040)**2) + np.exp(-((rr-.462)/.040)**2)) * np.clip((z-.25)/.15, 0, 1)      # the black lips of the wheel arches
    zs = Shoulder(x); fold = lambda q, r: np.sqrt(q*q + r*r) - r      # the shoulder line through the handles, and the one that rises over the sill
    zl = Lower(x); on_ = np.clip((1.75-x)/.5, 0, 1)*np.clip((x+2.15)/.4, 0, 1); mid = np.clip((.95-x)/.25, 0, 1)*np.clip((x+1.05)/.25, 0, 1)
    t = t + on_*.16*np.minimum(fold(z-zs, .008), .07) - on_*.0035 + mid*(.20*np.minimum(fold(z-zl, .010), .060) - .008)
    side = y - (Wide(x) - t + flare)
    cr = Crease(x); d = y - cr       # the raised middle of the hood
    drop = .030*(y/.7)**2 + np.where(x > .8, .42*(np.sqrt(d**2 + .009**2) + d) * np.interp(x, [.85,1.15,1.6,1.95], [0,.16,.16,0]) + .017*(1 - np.exp(-(np.sqrt(d**2 + .012**2) + d)/.07)) * np.interp(x, [.90,1.10,1.6,1.95], [0,1,1,0]), 0)
    top = (z - (Hood(x) - drop)) * .97
    fr = x - (Nose(z) - NoseY(y) - .060*dent(GRILLE, y, z, .032) - .048*dent(UPPER, y, z, .026) - .050*dent(FOG, y, z, .034) + .016*swell(BAR, y, z, .030) + .012*swell(CHEEK, y, z, .050))
    bk = -x - (Tail(z) - TailY(y) - .034*swell(PLATE, y, z, .034)*np.interp(z, [.84,.93,1.04], [0,.45,1]))
    kf = np.clip((x-1.4)/.5, 0, 1); low = smax(smax(smax(side, top, .05 + .04*kf), fr, .035 + .05*kf), bk, .035 + .05*np.clip((z-.95)/.12, 0, 1))
    low = smax(low, (FLOOR + .045*np.clip((np.abs(x)-1.8)/.45, 0, 1)) - z, .03)
    xs_ = x + np.where(x > 0, .17, -.12) * y*y * np.clip(np.abs(x+.3)/.6, 0, 1)
    slope = np.sqrt(1 + ((Cabin(xs_+.01) - Cabin(xs_-.01))/.02)**2)
    roof = (z - Cabin(xs_) + .050*(y/.6)**2.4) / slope
    h = np.maximum(z - 1.15, -.2); wall = (y - (Side(x) - .31*h - .42*h*np.abs(h))) * .94
    cab = smax(roof, wall, .10); cab = np.maximum(np.maximum(cab, 1.0 - z), np.maximum(x - 1.3, -x - 2.13))
    e = -x - (1.985 - .10*(y/.55)**2 - .12*np.clip((y-.50)/.08, 0, 1)**2)     # the spoiler over the rear glass
    lip = np.maximum(np.maximum(np.abs(z - (1.583 - .16*(-x-1.80) - .030*(y/.55)**2)) - .0245, e), np.maximum(y - .585, x + 1.60))
    return smin(smin(low, cab, .014 + .04*np.clip((-x-1.3)/.3, 0, 1) + .060*np.clip((y-.56)/.10, 0, 1)*np.clip((x-.55)/.15, 0, 1)*np.clip((1.05-x)/.1, 0, 1)), lip, .02), roof - wall, cab - low
D = .0190
def soft(x, y, z): return np.maximum(ramp(x, .74, 1.10)*ramp(z, .95, 1.04), ramp(-x, .9, 1.3)*ramp(z, 1.06, 1.14)*ramp(-z, -1.36, -1.28)*ramp(y, .5, .62))
brow = curve([(0,.930),(.20,.932),(.42,.947),(.60,.974),(.72,1.000),(.80,1.026),(.86,1.056),(.95,1.10)])      # edge of the hood, over the lamps
def top(P, N, rw, cl):
    t = np.where(cl < 0, np.clip(rw/.05 + .5, 0, 1), np.clip((N[:, 2] - .62)/.24 + .5, 0, 1))      # painted from above or from the side
    t = np.where((cl >= 0) & (P[:, 0] < .70) & (P[:, 1] > .60), 0, t)
    t = np.where(P[:, 0] > 1.60, np.minimum(np.maximum(t, P[:, 0] > 1.9), np.clip((P[:, 2] - brow(P[:, 1]))/.05 + .5, 0, 1)), t)           # the front is drawn from the front, up to the edge of the hood
    return np.where(P[:, 0] < -1.66, np.minimum(np.clip((P[:, 2] - 1.535)/.05 + .5, 0, 1), np.clip((N[:, 2] - .45)/.24 + .5, 0, 1)), t)      # the whole gate is drawn from behind, its spoiler from above
bv, bf = skin(solid, D, np.arange(-2.42, 2.34, D), np.arange(-.0, 1.0, D), np.arange(.18, 1.74, D), soft, top, 1.8)
def flank(x, z):                                                     # how wide the body is there
    a, b = .5, 1.1
    for _ in range(30): m = (a+b)/2; a, b = (m, b) if solid(np.array([x]), np.array([m]), np.array([z]))[0][0] < 0 else (a, m)
    return a
def handle(x, z):                                                    # a bar that stands off the door
    v, f = blob(0, 0, 0, .104, .018, .0165, 3, 9); a, b = flank(x-.07, z), flank(x+.07, z); v = v.copy(); v[:, 1] += (a+b)/2 + .018 + v[:, 0]*(b-a)/.14; v[:, 0] += x; v[:, 2] += z; v[:, 6] = .39; return v, f
def fin():                                                           # the antenna, left half
    t = np.linspace(0, 1, 11); u = np.linspace(0, 1, 6); P = np.array([[(-1.36 - .19*a - .035*b*(1-a), .026*(1-b)**.7*np.sin(np.pi*min(1, .12+a*.9))**.6, Cabin(-1.36-.19*a) - .012 + (.012+.064*a**.8)*b) for b in u] for a in t])
    v, f = grid_mesh(P, np.ones(P.shape[:2])); v[:, 3:6] *= np.sign((v[:, 4]).sum()); g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    return v, f if (g*v[f][:,:,3:6].mean(1)).sum() > 0 else f[:, ::-1]
HANDLES = ((-.052, 1.010), (-1.078, 1.046))
body_ = len(bv); bv, bf = join([(bv, bf), fin()] + [handle(*h) for h in HANDLES]); ao = np.ones(len(bv), 'f4'); ao[:body_] = open_sky(solid, bv[:body_]); bv = np.concatenate([bv, ao[:, None]], 1)
M = Mesh(); add = M.add; add('body', bv, bf); sub = lambda name, test: M.sub(name, bv, bf, test)
sub('front', lambda c: (c[:,0] < 1.0) & (c[:,0] > -.40) & (c[:,1] > .45) & (c[:,2] < 1.66))
sub('rear', lambda c: (c[:,0] < -.1) & (c[:,0] > -1.42) & (c[:,1] > .45) & (c[:,2] < 1.66))
sub('hood', lambda c: (c[:,0] > .76) & (c[:,2] > .84))
sub('trunk', lambda c: (c[:,0] < -1.55) & (c[:,2] > .50) & (c[:,1] < .84))
def spoke(t): r = .020 + t*.207; return float(np.arctan2(max(0, r-.098)*.56, r)), .0150 - .0052*min(1, max(0, (t-.30)/.25))
w_ = [wheel(WRAD, spoke)] + [part(.052*np.cos(a), .090, .052*np.sin(a), .0080, .014, .0080, .6, 2.4, 5) for a in np.pi/2 + np.pi/5 + np.arange(5)*2*np.pi/5]; add('wheel', *join(w_))      # five spokes that fork into a Y, and the nuts between them
MIRROR = (-.095, .195)                                               # the same mirrors, nearer the glass and higher
add('mirror', *moved(mirrors(), (.085, MIRROR[0], MIRROR[1]), (1, .82, 1.40), (0, .96, 1.0)))
seats = []
for sg in (1, -1):
    seats += [blob(.0, sg*.37, .64, .27, .25, .09, 3.2, 12), tilt(blob(-.28, sg*.37, .97, .075, .24, .33, 3.2, 14), np.array([-.28, 0, .67]), -.26), tilt(blob(-.40, sg*.37, 1.36, .05, .13, .085, 3.2, 12), np.array([-.40,0,1.33]), -.2)]
seats += [blob(-.86, 0, .64, .27, .62, .09, 3.2, 12), tilt(blob(-1.12, 0, .97, .08, .62, .31, 3.2, 14), np.array([-1.12,0,.67]), -.34)] + [tilt(blob(-1.26, y, 1.335, .045, .12, .07, 3.2, 10), np.array([-1.26,0,1.30]), -.2) for y in (-.38, 0, .38)]
add('seats', *join(seats))
add('cabin', *join([blob(.72, 0, 1.02, .20, .60, .13, 3.2, 12), blob(-.15, 0, .46, .95, .62, .05, 3.2, 10), blob(.28, 0, .70, .55, .11, .15, 3.2, 10)]))
b_ = np.array([[[x, y, .006] for y in np.linspace(0, .95, 4)] for x in np.linspace(-1.7, 2.5, 6)]); add('beam', *grid_mesh(b_, np.zeros(b_.shape[:2])))       # light on the road
h_ = np.array([[[0, y, z] for z in (-1., 1.)] for y in (-1., 1.)]); add('halo', *grid_mesh(h_, np.zeros((2, 2))))
wl = [blob(.92, 0, .62, .06, .78, .36, 9, 10), blob(WF, 0, .55, .47, .59, .36, 3.2, 11), blob(WR, 0, .50, .47, .59, .20, 3.2, 10)] + [blob(WR, y, .58, .47, .035, .27, 3.2, 9) for y in (-.62, .62)]
wl += [grid_mesh(lathe([(y, .436) for y in np.linspace(sg*.56, sg*.885, 4)], 48), np.zeros((4, 49))) for sg in (1, -1)]; n_ = len(wl)
for k in (n_-2, n_-1): v_, f_ = wl[k]; f_ = f_[(v_[f_][:, :, 2].mean(1) > -.08)]; wl[k] = (v_ + np.array([WF, 0, WZ, 0, 0, 0, 0], 'f4'), f_); wl.append((v_ + np.array([WR, 0, WZ, 0, 0, 0, 0], 'f4'), f_))      # the liner over each wheel
for v_, f_ in wl: v_[:, 6] = .5                                      # black behind the wheels
add('wells', *join(wl))
# under the hood and behind the gate. sec picks the material: .5 black, .6 metal, .7 orange, .75 red, .8 plastic, .85 carpet, .9 blue, .95 yellow, 1 lamp
bay = [part(1.52, 0, .87, .50, .64, .03, .5), part(1.97, 0, .90, .07, .50, .022, .8), part(1.05, 0, 1.03, .05, .62, .05, .5),
       part(1.50, -.08, .985, .20, .27, .055, .8, 5, 11), part(1.50, -.08, 1.038, .030, .19, .008, .6), part(1.50, -.25, 1.034, .15, .010, .007, .5), part(1.50, .09, 1.034, .15, .010, .007, .5), part(1.62, .08, 1.046, .022, .022, .006, .95, 3)]
bay += [tube([(1.66, y, .96), (1.78, y*.9, .945), (1.84, y*.7-.02, .90)], .026, .6, 8) for y in (-.26, -.13, 0, .13)]      # the intake, in front
bay += [part(1.42, .50, 1.005, .14, .11, .070, .8, 6), part(1.72, .50, .945, .11, .10, .065, .5, 7), part(1.68, .46, 1.016, .016, .016, .012, .75, 3), part(1.76, .55, 1.016, .016, .016, .012, .6, 3),
        part(1.60, -.56, .945, .12, .055, .065, .9, 5), part(1.20, .46, 1.035, .08, .08, .032, .6, 3), part(1.20, .46, 1.070, .028, .028, .012, .5, 3), part(1.24, -.54, 1.025, .075, .075, .03, .6, 3),
        tube([(1.42, .40, 1.02), (1.33, .25, 1.05), (1.33, .05, 1.045), (1.38, -.05, 1.02)], .036, .5, 10), tube([(1.92, -.28, .93), (1.80, -.36, .96), (1.66, -.38, .95)], .022, .5), tube([(1.10, -.58, 1.05), (1.10, -.20, 1.075), (1.10, .30, 1.075), (1.12, .55, 1.05)], .012, .6)]
boot = [part(-1.72, 0, .700, .46, .60, .022, .85, 7), part(-1.25, 0, .96, .030, .60, .25, .85, 7), part(-1.70, .625, .90, .44, .035, .20, .85, 6), part(-1.70, -.625, .90, .44, .035, .20, .85, 6),
        part(-2.165, 0, .700, .040, .56, .024, .5, 5), part(-2.172, 0, .726, .020, .54, .006, .6), part(-1.95, 0, .724, .020, .060, .006, .5), part(-1.60, 0, .724, .30, .0035, .002, .5)]
boot += [part(x, sg*.585, .80, .020, .010, .020, .6, 3) for x in (-1.45, -1.98) for sg in (1, -1)] + [part(-1.86, .590, 1.02, .055, .010, .016, 1.0, 5)]
add('bay', *join(bay)); add('boot', *join(boot))
g_ = np.array([[[x, y, .004] for y in np.linspace(0, 1.45, 8)] for x in np.linspace(-3, 3, 24)]); add('ground', *grid_mesh(g_, np.zeros(g_.shape[:2])))
ring = lathe([(.0+.018*np.cos(t), .175+.018*np.sin(t)) for t in np.linspace(0, 2*np.pi, 9)], 36); rv, rf = grid_mesh(ring, np.zeros(ring.shape[:2]))
rot = np.array([[0,1,0],[1,0,0],[0,0,1.]]); rv[:,:3] = rv[:,:3] @ rot.T; rv[:,3:6] = rv[:,3:6] @ rot.T
rv, rf = tilt((rv, rf), np.zeros(3), .42); rv[:,:3] += [.42, .37, 1.06]; add('steer', rv, rf)
rails = []                                                           # roof rails, silver on black feet, and the antenna
for sg in (1, -1):
    bar = [(.04, sg*.545, 1.585), (-.10, sg*.540, 1.632), (-.30, sg*.535, 1.655), (-.75, sg*.530, 1.668), (-1.20, sg*.525, 1.654), (-1.45, sg*.520, 1.632), (-1.60, sg*.515, 1.588)]
    rails += [tube(bar, .0165, .5, 10), part(-.10, sg*.540, 1.612, .12, .016, .020, .3, 3), part(-1.46, sg*.520, 1.608, .13, .016, .022, .3, 3)]
add('rails', *join(rails))
M.save(OUT)

# ── what is drawn on it ──
# glass, black, lamp, chrome: colour. gap: joints between panels. mesh: holes of the grilles. proud, sunk: what stands out or lies deeper
T = Sheet(solid, 385, 580, 385, .33, 1.53, 3, True); SD, TP, F_, B_ = T.SD, T.TP, T.front, T.rear; glass, black, lamp, chrome, open1, open2 = T.glass, T.black, T.lamp, T.chrome, T.open1, T.open2
gap, mesh, proud, sunk, ribs = [Lay() for _ in range(5)]
def joint(P, w=2.4): black.line(P, w*.78); gap.line(P, w)
arch = lambda x0, r, a, b: [(x0 + r*np.cos(t), WZ + r*np.sin(t)) for t in np.linspace(a, b, 40)]
# side
up = spl([(.845,1.110),(.585,1.300),(.276,1.452),(-.033,1.536),(-.342,1.566),(-.728,1.566),(-1.114,1.542),(-1.40,1.500),(-1.545,1.468)]); lo = spl([(-1.545,1.468),(-1.50,1.410),(-1.442,1.345),(-1.36,1.288),(-1.23,1.258),(-.805,1.226),(-.226,1.182),(.624,1.114),(.845,1.092)])
glass.poly(SD(up + lo[1:])); chrome.line(SD(lo), 5.5); black.line(SD(up), 4); sunk.poly(SD(up + lo[1:]))
black.poly(SD([(-.180,1.18),(-.330,1.195),(-.350,1.565),(-.215,1.560)])); black.poly(SD([(-1.00,1.24),(-1.245,1.258),(-1.235,1.53),(-1.06,1.55)])); black.poly(SD([(-.845,1.23),(-.872,1.23),(-.882,1.562),(-.855,1.562)])); black.poly(SD([(.85,1.100),(.59,1.126),(.59,1.30)]))
B_up = spl([(-.236,.345),(-.229,.70),(-.229,1.05),(-.238,1.30),(-.262,1.582)])
fd = spl([(.855,1.10),(.872,.95),(.875,.77),(.852,.60),(.825,.475),(.818,.345)]) + B_up + spl([(-.262,1.582),(-.02,1.556),(.285,1.470),(.60,1.315),(.855,1.13)])[1:]
rd = [(-.236,.345),(-.845,.345)] + [(x, z) for x, z in arch(WR, .512, 0, 1.45) if x > -1.255 and z > .36] + spl([(-1.262,.880),(-1.268,1.06),(-1.262,1.24),(-1.215,1.36),(-1.20,1.545)]) + spl([(-1.20,1.545),(-.75,1.584),(-.262,1.582)])[1:] + B_up[::-1][1:]
for d, m in ((fd, open1), (rd, open2)): m.poly(SD(d)); joint(SD(d + d[:1]))
for x, z in HANDLES:                                                 # a cup pressed into the door behind each bar
    cup = SD(spl([(x-.088,z-.004),(x,z+.040),(x+.088,z-.004),(x,z-.046)], True, 10)); black.poly(cup, 70); sunk.poly(cup); black.line(SD([(x-.084,z),(x+.084,z)]), 11, 0); chrome.line(SD([(x-.096,z+.007),(x+.096,z+.005)]), 5, 210)
fz = [(-1.545 + .074*np.sign(np.cos(t))*abs(np.cos(t))**.62, 1.040 + .072*np.sign(np.sin(t))*abs(np.sin(t))**.62) for t in np.linspace(0, 2*np.pi, 81)]; joint(SD(fz + fz[:1]), 1.8)
black.poly(SD([(.95,.18),(.95,.432),(-.96,.452),(-.96,.18)]))        # black plastic along the sill and round the wheels
for x0 in (WF, WR): black.poly(SD(arch(x0, .494, -.5, np.pi+.5)))
proud.poly(SD([(.95,.10),(.95,.432),(-.96,.452),(-.96,.10)]))
for x0 in (WF, WR): proud.poly(SD(arch(x0, .494, -.5, np.pi+.5)))
ribs.line(SD([(.80,.352),(-.84,.362)]), 5)                            # a step along the sill
# top
ws = spl([(.900,0),(.886,.30),(.838,.54),(.770,.660)]) + spl([(.770,.660),(.62,.642),(.40,.598),(.160,.540)])[1:] + spl([(.160,.540),(.190,.30),(.205,0)])[1:]      # the windshield: from the back of the hood up to where the roof turns level
glass.poly(TP(ws)); sunk.poly(TP(ws)); black.line(TP(ws), 7); black.poly(TP([(.972,-.05)] + spl([(.972,0),(.956,.32),(.905,.56),(.850,.680),(.825,.700)]) + spl([(.790,.688),(.778,.668),(.838,.54),(.886,.30),(.900,0)]) + [(.900,-.05)]))
black.poly(TP([(.875,.772),(.80,.728),(.68,.694),(.68,.86),(.875,.86)]))      # the foot of the mirror, where it is seen from above
def roof(d): return TP(spl([(-.05+d,-.05),(-.05+d,.34),(-.057+d,.405+d),(-.10,.44+d),(-.53,.44+d),(-.573-d,.405+d),(-.58-d,.34),(-.58-d,-.05)], n=12))
black.poly(roof(.016)); chrome.poly(roof(.008), 190); chrome.poly(roof(.001), 0); glass.poly(roof(-.010)); sunk.poly(roof(.014)); gap.line(roof(.010), 3); proud.line(roof(.003), 4)        # the sunroof: gap, bright frame, seal, glass
for y in (.14, .29): ribs.line(TP([(-.74,y),(-1.50,y-.01)]), 13)        # pressed lines of the roof
hd = [(.972,-.05)] + spl([(.972,0),(.956,.32),(.905,.56),(.850,.690),(.905,.738),(1.10,.758),(1.50,.775),(1.74,.795),(1.90,.90)], n=12) + [(2.6,.90),(2.6,-.05)]; open1.poly(TP(hd)); joint(TP(hd[:-2]))
hp = bv[(bv[:,0] > .9) & (bv[:,0] < 1.95) & (bv[:,2] > .86) & (bv[:,5] > .02)]; hz = griddata(hp[:,:2], hp[:,2], [p for p in hd if 1.00 < p[0] < 1.80 and p[1] > .70])
fl = [(x, z) for (x, y), z in zip([p for p in hd if 1.00 < p[0] < 1.80 and p[1] > .70], hz)]; black.line(SD(fl), 1.5); black.line(F_([('x', x, z + .0015) for x, z in fl if x > 1.58]), 2.0)        # the same edge where it runs down the flank, at the height the skin has there
open2.poly(TP([(-1.655,-.05),(-1.655,.50),(-1.70,.60),(-2.3,.60),(-2.3,-.05)])); joint(TP([(-1.655,0)] + spl([(-1.655,.46),(-1.662,.54),(-1.70,.60)])))
# front
black.poly(F_([(0,.98),(.20,.98),(.42,.98)]) + spl(F_([(.44,.905),(.30,.893),(.215,.880),(.165,.850),(.125,.805),(.070,.777),(0,.771)])))       # from lamp to lamp, and down round the emblem
rnd_line = lambda q: [q[0]] + [p for i in range(1, len(q)-1) for p in rnd([q[i-1], q[i], q[i+1]], 14)[12:24]] + [q[-1]]
def hole(P, R):                                                       # an opening: black, deep, with a rounded edge
    q = rnd(F_(P), R); black.poly(q); sunk.poly(q); return q
EDGE = 9; bars = chrome
def comb(q, w, hgt):                                              # a honeycomb inside an opening, in sheet pixels
    m_ = Lay(); x0, x1, y0, y1 = min(a for a, _ in q), max(a for a, _ in q), min(b for _, b in q), max(b for _, b in q)
    for j, y in enumerate(np.arange(y0, y1 + hgt, hgt*.5)):
        for x in np.arange(x0 - 2*w, x1 + 2*w, w*1.84) + (w*.92 if j % 2 else 0):
            m_.d.polygon([((x + a*w*.56)*m_.k, (y + b*hgt*.42)*m_.k) for a, b in ((-1,0),(-.62,-1),(.62,-1),(1,0),(.62,1),(-.62,1))], fill=255)
    c = Lay(); c.poly(q); c.line(q, EDGE*2, 0); bars.i.paste(Image.new('L', bars.i.size, 34), mask=ImageChops.subtract(c.i, m_.i)); mesh.i.paste(ImageChops.multiply(m_.i, c.i), mask=c.i)
comb(hole([(0,.748),(.455,.745),(.508,.717),(.566,.688),(.30,.672),(0,.664)], [1,8,8,6,8,1]), 42, 17)
comb(hole([(0,.590),(.548,.588),(.612,.556),(.720,.394),(.672,.362),(0,.354)], [1,16,16,10,10,1]), 42, 21)
hole([(.900,.682),(.706,.646),(.728,.585),(.795,.468),(.850,.456),(.885,.50)], [10,12,12,12,12,10])
for r_, l_, v_ in ((.043, chrome, 200), (.0375, black, 255), (.0345, lamp, 255)):
    q = F_([(.822 + .72*r_*np.cos(t), .572 + r_*np.sin(t)) for t in np.linspace(0, 2*np.pi, 72)]); l_.poly(q, v_); (ribs if l_ is chrome else Lay()).line(q + q[:1], 2)
    if l_ is black: chrome.poly(q, 0)
low_ = smooth(F_([(0,.348),(.50,.352),(.66,.372),(.78,.418),('x',1.90,.440),('x',1.70,.440)])) + F_([('x',1.70,.16),(.70,.16),(0,.16)]); black.poly(low_); proud.poly(low_, 200)
af = F_([('x',x,z) for x, z in arch(WF, .494, -.35, 1.35) if x > 1.56]) + F_([('x',1.56,.16)]); black.poly(af); proud.poly(af)
skid = rnd(F_([(0,.336),(.44,.336),(.53,.322),(.630,.262),(.56,.256),(.44,.266),(0,.266)]), [1,10,12,5,5,8,1]); chrome.poly(skid, 255); proud.poly(skid)
# rear
lamp.poly(B_([(0,1.566),(.135,1.565),(.135,1.549),(0,1.550)]))      # the high brake light, in the edge of the spoiler
pl = B_([(0,1.036),(.1575,1.036),(.1575,.874),(0,.874)]); black.poly(pl); proud.poly(pl, 120)
gate = spl(B_([(0,.566),(.30,.566),(.52,.568),(.610,.600),(.668,.670),(.688,.80),(.694,.95),(.698,1.10),(.694,1.18),(.680,1.245),(.612,1.38),(.566,1.50),(.546,1.56)]), n=12)
open2.poly([(1034,1040)] + [(gate[-1][0], 1040)] + gate[::-1] + [(1034, gate[0][1])]); joint(gate)
bg = B_([(0,1.545),(.535,1.535),(.560,1.50),(.605,1.38),(.655,1.245),(.660,1.222),(.40,1.205),(0,1.200)]); glass.poly(rnd(bg, [1,8,8,8,12,8,10,1])); sunk.poly(rnd(bg, [1,8,8,8,12,8,10,1]))
band = smooth(B_([(0,1.212),(.40,1.216),(.690,1.226)])) + smooth(B_([(.690,1.120),(.44,1.103),(.33,1.098),(0,1.094)])); glass.poly(band); black.poly(band, 200)        # gloss black from lamp to lamp
wip = smooth(B_([(0,1.245),(.10,1.256),(.22,1.254),(.34,1.240)])); glass.line(wip, 6, 0); black.line(wip, 6); proud.line(wip, 5)                 # wiper
chrome.line(smooth(B_([(0,1.094),(.20,1.094),(.33,1.098)])), 5, 200); proud.line(smooth(B_([(0,1.094),(.20,1.094),(.33,1.098)])), 6)
joint(smooth(B_([(0,.545),(.50,.545),(.70,.560),('x',-2.10,.600),('x',-1.84,.622)])), 2.2)
ref = rnd(B_([(.590,.578),(.655,.632),(.780,.632),(.806,.588)]), 5); black.poly(ref); sunk.poly(ref); lamp.poly(rnd(B_([(.602,.583),(.660,.627),(.716,.627),(.748,.586)]), 3)); chrome.poly(rnd(B_([(.726,.625),(.775,.625),(.796,.592),(.755,.589)]), 3), 170)
low_ = smooth(B_([(0,.486),(.55,.486),(.75,.480),('x',-2.05,.470),('x',-1.66,.462)])) + B_([('x',-1.66,.16),(.70,.16),(0,.16)]); black.poly(low_); proud.poly(low_)
ar = B_([('x',x,z) for x, z in arch(WR, .494, np.pi-1.25, np.pi+.35) if x < -1.62]) + B_([('x',-1.62,.16)]); black.poly(ar); proud.poly(ar)
skid = smooth(B_([(0,.455),(.45,.455),(.56,.440),(.640,.385)])) + B_([(.60,.372),(.45,.380),(0,.380)]); chrome.poly(skid, 170); proud.poly(skid); chrome.line(smooth(B_([(0,.455),(.45,.455),(.56,.440),(.640,.385)])), 4)
T.emblem(F_, .852, .135); T.emblem(B_, 1.155, .110)
T.save(OUT)
relief(T, OUT, [(gap, -.0062, 1.1), (sunk, -.0055, 1.3), (proud, .0058, 1.5), (mesh, -.0090, 1.5), (ribs, -.0045, 3.2)], [(gap, .72, 1.0), (mesh, .86, .9), (sunk, .16, 3)])

# ── the lamps, as lines for car.frag. Each is seen square on: metres along it (from the middle of the car outwards) and height ──
def skin_x(y, z, back):                                              # where the body ends ahead or behind
    a, b = 1.2, 2.5
    for _ in range(30): m = (a+b)/2; a, b = (m, b) if solid(np.array([-m if back else m]), np.array([y]), np.array([z]))[0][0] < 0 else (a, m)
    return -a if back else a
def frame(y0, z0, x1, z1, back):                                     # the line from its inner tip to its outer end
    p, q = np.array([skin_x(y0, z0, back), y0]), np.array([x1, flank(x1, z1)]); d = (q-p)/np.linalg.norm(q-p); return d, float(p@d), float(q@d)
dh, h0, h1 = frame(.400, .930, 1.690, 1.00, False); dt, t0, t1 = frame(.325, 1.130, -1.740, 1.150, True)
print('lamps', h1-h0, t1-t0)
# read off close photos: across and down, in the picture's own steps
HL = lambda P: [(h0 + (728-x)/708*(h1-h0), 1.050 - (y-30)*.000655) for x, y in P]
def TL(P): return [(np.interp(x, [770, 1106, 1124, 1485], [t1, t0 + .330*(t1-t0)/.72*.985, t0 + .318*(t1-t0)/.72*.985, t0]), 1.207 - (y-505)*.00059) for x, y in P]
v2 = lambda p: f'vec2({p[0]:.4f},{p[1]:.4f})'
def closed(P): return ' '.join(f'pe(p,{v2(a)},{v2(b)},d,s);' for a, b in zip(P, list(P[1:]) + [P[0]]))
def stroke(P):
    t = [f'sg(p,{v2(a)},{v2(b)})' for a, b in zip(P, P[1:])]
    while len(t) > 1: t = [f'min({t[i]},{t[i+1]})' if i+1 < len(t) else t[i] for i in range(0, len(t), 2)]
    return t[0]
box = lambda P: (lambda a, z: f'(a > {min(a)-.004:.3f} && a < {max(a)+.004:.3f} && z > {min(z)-.004:.3f} && z < {max(z)+.004:.3f} ? 1.0 : 0.0)')(*zip(*P))
c_ = lambda P, n=3: spl(P, n=n)
house = c_([(62,26),(100,30),(350,82),(640,148),(728,214)]) + c_([(728,226),(660,234),(592,252),(535,300),(482,378)])[0:] + c_([(482,378),(340,342),(205,306),(100,226)])[1:] + c_([(100,226),(40,134),(18,86),(30,44)])[1:]
hook = c_([(108,68),(330,112),(528,184)]) + c_([(528,192),(440,184),(300,160),(196,148)]) + c_([(196,152),(232,220),(292,294),(386,316)])[1:] + c_([(386,331),(226,292),(150,190)])
sweep = c_([(398,350),(452,292),(520,226),(578,203),(716,212)]) + c_([(722,226),(606,234),(560,252),(508,304),(456,362)])
bowl = [(372,192),(512,206),(470,244),(412,306),(362,304),(330,290)]
foot = c_([(660,236),(596,240),(552,262),(504,314),(462,366)]) + [(480,374)] + c_([(540,302),(594,256),(660,238)])[1:]
mark = c_([(50,58),(34,88),(52,134),(104,210)]) + c_([(112,206),(74,130),(62,90),(72,62)])
tout = c_([(1106,508),(980,508),(815,512)]) + [(770,588)] + c_([(774,612),(850,632),(900,672),(912,768)]) + c_([(925,790),(1010,793),(1106,795)])
tin = c_([(1124,508),(1250,535),(1440,566)]) + [(1484,638)] + c_([(1484,646),(1440,664),(1300,692),(1235,735),(1185,798)]) + [(1124,798)]
heart = c_([(1078,574),(1006,574),(968,612),(1006,652),(1078,652)]); clear = [(914,700),(1060,700),(1060,784),(1000,784),(926,780)]
lamps = {'HL_AT': f'dot(vec2(vP.x, ay), {v2(dh)})', 'TL_AT': f'dot(vec2(vP.x, ay), {v2(dt)})', 'HL_BOX(a,z)': box(HL(house)), 'TL_BOX(a,z)': box(TL(tout) + TL(tin)),
    'HL_EDGE(p,d,s)': closed(HL(house)), 'HL_HOOK(p,d,s)': closed(HL(hook)), 'HL_SWEEP(p,d,s)': closed(HL(sweep)), 'HL_BOWL(p,d,s)': closed(HL(bowl)), 'HL_FOOT(p,d,s)': closed(HL(foot)), 'HL_MARK(p,d,s)': closed(HL(mark)),
    'HL_EYE': v2(HL([(262,218)])[0]), 'HL_STRIP(p)': stroke(HL(c_([(112,48),(350,98),(630,164),(700,208)]))),
    'TL_OUT(p,d,s)': closed(TL(tout)), 'TL_IN(p,d,s)': closed(TL(tin)), 'TL_RING(p)': stroke(TL(c_([(1074,556),(1000,556),(950,586),(944,626),(974,660),(1010,672),(1074,672)]))), 'TL_HEART(p,d,s)': closed(TL(heart)), 'TL_CLEAR(p,d,s)': closed(TL(clear)),
    'TL_POST(p)': stroke(TL([(1082,545),(1084,775)])), 'TL_UP(p)': stroke(TL(c_([(1138,552),(1250,572),(1410,594),(1448,616)]))), 'TL_DOWN(p)': stroke(TL(c_([(1138,704),(1172,698),(1208,664),(1290,654),(1456,636)])))}
fit(OUT, dict(WHEEL_F='vec2(1.33, 0.355)', WHEEL_R='vec2(-1.33, 0.355)', ARCH='vec2(0.428, 0.82)', SPLIT='vec4(1.64, 2.25, -1.70, -2.40)', HIGH='vec3(385.0, 580.0, 385.0)', SHADOW='0.50', POOL='vec2(1.85, -1.85)', GLASS='vec2(1.58, 1.18)',
        MIRROR=f'vec2({MIRROR[0]}, {MIRROR[1]})', HOOD_Q='vec2((vP.x - 1.44) / 0.56, ay / 0.58)', TRUNK_Q='vec2((0.93 - vP.z) / 0.30, ay / 0.60)', TRUNK_LAMP='vec3(-1.86, 0.52, 1.0)',
        TAIL_TURN='false', SUV='1', FOG='vec3(.822, .572, .0345)', PLATE='vec3(.1500, .955, .0735)', REFLECT='1.0', **lamps),
    length=4.60, wheels=[[WF, .772, WZ], [WR, .776, WZ]], front=[.84, .88, .7], rear=[-.21, .88, .7], hood=[.93, 1.20, -44], trunk=[-1.66, 1.60, 84],
    halos=[[2.02, .72, .93, 1, .35, .50, .42, 0], [-2.14, .74, 1.14, -1, .45, .44, .55, 1], [1.96, .62, .90, .9, .5, .40, .95, 2], [-2.06, .80, 1.07, -.9, .6, .42, .95, 2], [.66, .99, 1.18, .5, 1, .24, .7, 2]])
import split; split.split(OUT)                                     # last: it reads the drawings and the measures
