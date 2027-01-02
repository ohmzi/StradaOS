"""Builds the stylized 2018-2022 sedan: car.bin (mesh), paint.png / trim.png (what is drawn on it) and fit.json (where its pieces go).
x = forward, y = left, z = up, metres, ground at 0. Run: python shape.py <output folder>"""
import sys, numpy as np
from kit import *
import kit; kit.K = 16
OUT = sys.argv[1]
WF, WR, WZ, WRAD = 1.45, -1.38, 0.335, 0.335

# ── The body: a solid carved by a few curves read off photos of the 2018-2021 car (side, plan and end views) ──
Hood = curve([(2.45,.775),(2.36,.812),(2.25,.853),(2.05,.898),(1.6,.952),(1.2,.992),(1.0,1.012),(.8,.99),(.5,.955),(0,.955),(-.8,.968),(-1.3,.99),(-1.7,1.050),(-1.95,1.083),(-2.08,1.072),(-2.20,1.058),(-2.30,1.050),(-2.36,1.049),(-2.40,1.046),(-2.6,1.03)])
Cabin = curve([(1.30,.84),(1.0,1.00),(.82,1.097),(.5,1.262),(.22,1.383),(0,1.430),(-.35,1.450),(-.75,1.437),(-1.1,1.388),(-1.45,1.298),(-1.8,1.176),(-2.05,1.075),(-2.3,.95)])
Wide = curve([(2.5,.905),(2.0,.913),(1.47,.924),(1.0,.915),(.2,.917),(-.7,.921),(-1.40,.931),(-1.9,.915),(-2.55,.885)])
Tuck = curve([(.12,.09),(.19,.050),(.25,.016),(.30,.006),(.340,.002),(.375,.020),(.45,.038),(.54,.030),(.64,.016),(.74,.009),(.800,.000),(.815,.004),(.86,.024),(.91,.046),(.96,.074),(1.02,.115),(1.10,.19)])       # how far the side leans in, by height
TuckF = curve([(.12,.09),(.19,.050),(.26,.016),(.34,.006),(.46,.004),(.60,.000),(.70,.003),(.765,.010),(.80,.026),(.85,.060),(.91,.125),(1.0,.24)])       # front wing
TuckR = curve([(.12,.09),(.20,.050),(.30,.014),(.45,.004),(.62,.000),(.655,.012),(.74,.010),(.83,.000),(.86,.006),(.93,.034),(1.0,.078),(1.06,.135),(1.12,.21)])
Nose = curve([(.12,2.20),(.17,2.275),(.215,2.335),(.27,2.352),(.33,2.350),(.42,2.372),(.55,2.386),(.655,2.390),(.755,2.378),(.79,2.352),(.83,2.30),(.88,2.20)])
NoseY = curve([(0,0),(.25,.010),(.45,.040),(.60,.090),(.72,.165),(.80,.250),(.86,.360),(.90,.50),(.95,.80)])
# the nose and the hood, measured from photos: millimetres on an even net, smooth in between (see front() and lid_())
NOSE = np.array([[900,986,1060,1074,1055,1069,1082,1084,1067,1037,1028,1052,1053,1037,1024], [898,983,1057,1071,1049,1059,1079,1082,1063,1032,1031,1046,1059,1051,1035], [900,986,1060,1074,1055,1069,1082,1084,1067,1037,1028,1052,1053,1037,1024], [912,1003,1089,1113,1084,1096,1107,1108,1092,1058,1049,1063,1059,1043,1027], [932,1023,1118,1154,1117,1120,1129,1134,1119,1079,1066,1073,1063,1045,1030], [953,1035,1111,1136,1105,1107,1133,1150,1131,1093,1083,1075,1058,1043,1030], [975,1047,1106,1120,1066,1080,1133,1159,1135,1102,1092,1069,1048,1039,1027], [994,1058,1114,1129,1053,1074,1142,1168,1142,1107,1090,1059,1038,1031,1021], [1004,1059,1108,1127,1077,1089,1145,1163,1134,1097,1074,1047,1025,1019,1010], [1002,1044,1082,1101,1083,1085,1115,1124,1103,1073,1052,1033,1012,1005,997], [989,1018,1043,1056,1050,1052,1065,1069,1061,1047,1037,1025,1007,995,984], [972,988,1006,1017,1013,1017,1023,1024,1024,1023,1022,1021,1008,987,972], [953,968,986,987,986,987,988,988,989,990,990,991,990,975,961], [942,959,966,963,963,963,962,961,961,960,959,959,964,962,951]])
HOOD = np.array([[-2,-2,-2,-2,-1,0,1,2,3,4,5], [0,-1,0,-1,0,0,0,0,1,1,0], [4,1,4,2,1,0,-1,-2,-4,-5,-8], [8,4,8,6,4,1,-3,-7,-12,-16,-20], [9,7,9,8,5,-1,-8,-16,-23,-30,-36], [6,4,6,8,3,-6,-16,-27,-37,-45,-52], [-2,-5,-3,1,-5,-16,-28,-40,-51,-59,-65], [-16,-19,-16,-17,-22,-31,-41,-51,-60,-67,-74], [-35,-33,-35,-36,-40,-47,-54,-60,-67,-73,-78], [-50,-50,-50,-52,-55,-59,-63,-68,-73,-78,-83], [-64,-64,-64,-65,-67,-70,-73,-76,-80,-84,-88], [-77,-77,-77,-77,-79,-80,-82,-85,-87,-91,-94]])
def net(T, u, v):                                                    # a smooth sheet over a net of numbers
    i, j = np.clip(np.floor(u), 0, T.shape[0]-4).astype(int), np.clip(np.floor(v), 0, T.shape[1]-4).astype(int); s, t = np.clip(u-i, -.5, 1.5), np.clip(v-j, -.5, 1.5); w = lambda q: ((1-q)**3/6, (3*q**3-6*q*q+4)/6, (-3*q**3+3*q*q+3*q+1)/6, q**3/6); a, b = w(s), w(t)
    return sum(a[m]*b[n]*T[i+m, j+n] for m in range(4) for n in range(4))*.001
Tail = curve([(.12,2.27),(.20,2.35),(.27,2.410),(.34,2.440),(.355,2.452),(.45,2.482),(.515,2.499),(.555,2.500),(.590,2.491),(.65,2.462),(.72,2.432),(.80,2.415),(.90,2.409),(.928,2.410),(.938,2.402),(.960,2.383),(.985,2.368),(1.008,2.365),(1.028,2.373),(1.040,2.384),(1.048,2.387),(1.07,2.37),(1.10,2.33)])      # lip, hollow, crease, bumper
Lid = curve([(.60,0),(.634,0),(.648,.034),(.70,.014),(.76,.004),(.82,0)])                                   # the lid sits deeper than the bumper under it
TailY = curve([(0,0),(.32,.018),(.51,.040),(.60,.070),(.68,.108),(.75,.168),(.816,.258),(.86,.390),(.90,.60),(.95,.85)])      # plan of the bumper
TailL = curve([(0,0),(.20,.002),(.36,.010),(.44,.026),(.58,.064),(.645,.104),(.70,.168),(.745,.262),(.785,.372),(.824,.430),(.87,.60),(.95,.95)])      # and of the lamps: a clear corner, drawn in towards the top
Side = curve([(1.2,.76),(.9,.800),(.3,.835),(-.4,.842),(-1.0,.826),(-1.5,.778),(-1.9,.712),(-2.3,.64)])
FLOOR = .165; HX, HY, NA, NZ = (.9, .18), .115, .115, (.14, .06)
GR = [(-.3,.628),(.360,.640),(.415,.632),(.462,.560),(.448,.530),(.404,.450),(.345,.335),(.318,.306),(.270,.298),(-.3,.292)]      # grille, half, front view (y,z)
FOG = [(.530,.360),(.552,.392),(.590,.432),(.640,.446),(.720,.456),(.805,.464),(.846,.452),(.852,.405),(.846,.335),(.700,.328),(.580,.326)]
BROW = [(0,.743),(.100,.743),(.306,.743),(.400,.743),(.463,.7435),(.524,.746),(.584,.751),(.645,.7555),(.706,.759),(.769,.762),(.834,.766),(.890,.768),(.933,.770),(.981,.775),(1.018,.782),(1.045,.788),(1.064,.788),(1.075,.777)]      # round the nose (angle, z), traced from photos: top of the chrome wing and of the brow
PLATE = [(-.4,.850),(.300,.850),(.322,.842),(.345,.810),(.392,.735),(.392,.705),(.365,.672),(.340,.662),(-.4,.661)]      # where the number plate sits, rear view
def solid(x, y, z):                                                  # < 0 inside
    y = np.abs(y); rf, rr = np.hypot(x-WF, z-WZ), np.hypot(x-WR, z-WZ)
    t = mix(mix(Tuck(z), TuckF(z), (x-.75)/.55), TuckR(z), (-1.05-x)/.5)
    flare = .013 * (np.exp(-((rf-.392)/.060)**2) + np.exp(-((rr-.392)/.060)**2)) * np.clip((z-.25)/.15, 0, 1)
    side = y - (Wide(x) - t + flare)
    cr = np.interp(x, [1.0, 1.7, 2.3], [.66, .575, .47]); d = y - cr      # crease on the hood
    drop = .020*(y/.7)**2 + np.where(x > .8, .5*(np.sqrt((d-.0)**2 + .012**2) + d) * np.interp(x, [.8,1.1,1.6,2.05], [0,.15,.15,0]), 0) + np.where(x < -1.6, .030*(y/.75)**4, 0)
    top = (z - (Hood(x) - drop)) * .97
    top = top - np.where(x > HX[0], net(HOOD, (x-HX[0])/HX[1], y/HY), 0)*.97
    fr = (np.hypot(x-1.3, y) - net(NOSE, np.arctan2(y, np.maximum(x-1.3, 1e-3))/NA, (z-NZ[0])/NZ[1]))*.97 + np.minimum(x-1.3, 0) - (- .030*inside(GR, y, z, .030) - .034*inside(FOG, y, z, .035))
    ty = mix(TailY(y), TailL(y), (z-.66)/.24); dent = np.sin(np.pi/2*inside(PLATE, y, z, .030))**2*np.interp(z, [.665,.71,.84], [0,.55,1])*.026
    bk = -x - (Tail(z) - ty - Lid(z)*mix(1., 0., (y-.40)/.16) - dent)
    kf = np.clip((x-1.5)/.5, 0, 1); low = smax(smax(smax(side, top, .04 + .05*kf), fr, .035 + .055*kf), bk, np.interp(z, [.90,1.0], [.030,.020]))
    low = smax(low, (FLOOR + .03*np.clip((np.abs(x)-1.9)/.5, 0, 1)) - z, .03)
    xs_ = x + np.where(x > 0, .15, -.10) * y*y * np.clip(np.abs(x+.3)/.6, 0, 1)
    slope = np.sqrt(1 + ((Cabin(xs_+.01) - Cabin(xs_-.01))/.02)**2)
    roof = (z - Cabin(xs_) + .055*(y/.6)**2.2) / slope
    h = np.maximum(z - .95, -.2); wall = (y - (Side(x) - .33*h - .42*h*np.abs(h))) * .93
    cab = smax(roof, wall, .10); cab = np.maximum(np.maximum(cab, .80 - z), np.maximum(x - 1.2, -x - 2.15))
    return smin(low, cab, .012 + .05*np.clip((-x-1.25)/.3, 0, 1)), roof - wall, cab - low
def soft(x, y, z): return np.maximum(ramp(x, .95, 1.35)*ramp(z, .62, .74), ramp(-x, 1.30, 1.55)*ramp(x, -2.22, -1.98)*ramp(z, .90, .98)*ramp(-z, -1.16, -1.08)*ramp(y, .5, .62))
def top(P, N, rw, cl):
    isTop = np.where(cl < 0, np.clip(rw/.05 + .5, 0, 1), np.clip((N[:, 2] - .62)/.24 + .5, 0, 1))      # painted from above or from the side
    isTop = np.where((cl >= 0) & (P[:, 0] < .97) & (P[:, 0] > -1.6) & (P[:, 1] > .705), 0, isTop)
    a = np.arctan2(P[:, 1], np.maximum(P[:, 0]-1.3, 1e-3)); brow = np.interp(a, *zip(*BROW)) + .006; nose = (P[:, 0] > 1.72) & (a < 1.09)
    isTop = np.where(nose & (P[:, 2] < brow), 0, np.where(nose & (P[:, 2] >= brow) & (a < 1.0), 1, isTop))      # wing and lamps are drawn from the front, up to the brow
    return isTop
bv, bf = skin_fine(solid, steps((-2.54,-2.27,.0125), (-2.27,-1.90,.0155), (-1.90,1.55,.0222), (1.55,2.44,.0188)), steps((0,.62,.0195), (.62,.88,.0155), (.88,.99,.0188)), steps((.12,.58,.0205), (.58,1.10,.0130), (1.10,1.50,.0215)), soft, top)
def level(v):                                                        # the lip of the lid runs straight across: so do its reflections
    P, N = v[:, :3].astype(float), v[:, 3:6].astype(float); w = .9*ramp(-P[:, 0], 2.24, 2.30)*ramp(P[:, 2], .86, .90)*ramp(-P[:, 1], -.66, -.50)
    f = lambda d: solid(P[:, 0]+d[0], P[:, 1]+d[1], P[:, 2]+d[2])[0]; g = np.stack([f((e*(i == 0), e*(i == 1), e*(i == 2))) - f((-e*(i == 0), -e*(i == 1), -e*(i == 2))) for i, e in enumerate((.014, .050, .014))], 1)/[.028, .100, .028]
    g[P[:, 1] < 1e-6, 1] = 0; g /= np.linalg.norm(g, axis=1, keepdims=True); n = N*(1-w[:, None]) + g*w[:, None]; v[:, 3:6] = n/np.linalg.norm(n, axis=1, keepdims=True)
level(bv)
def flank(x, z):                                                     # how wide the body is there
    a, b = .5, 1.1
    for _ in range(30): m = (a+b)/2; a, b = (m, b) if solid(np.array([x]), np.array([m]), np.array([z]))[0][0] < 0 else (a, m)
    return a
def handle(x, z):                                                    # a bar that stands off the door, body colour
    v, f = blob(0, 0, 0, .098, .017, .0155, 3, 9); a, b = flank(x-.07, z), flank(x+.07, z); v = v.copy(); v[:, 1] += (a+b)/2 + .016 + v[:, 0]*(b-a)/.14; v[:, 0] += x; v[:, 2] += z; v[:, 6] = .39; return v, f
def fin():                                                           # the antenna on the roof, left half
    t = np.linspace(0, 1, 11); u = np.linspace(0, 1, 6); P = np.array([[(-.84 - .21*a - .035*b*(1-a), .026*(1-b)**.7*np.sin(np.pi*min(1, .12+a*.9))**.6, Cabin(-.84-.21*a) - .012 + (.012+.062*a**.8)*b) for b in u] for a in t])
    v, f = grid_mesh(P, np.ones(P.shape[:2])); v[:, 3:6] *= np.sign((v[:, 4]).sum()); g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    return v, f if (g*v[f][:,:,3:6].mean(1)).sum() > 0 else f[:, ::-1]
HANDLES = ((-.10, .862), (-1.07, .874))
def plate_():                                                        # the number plate, left half: flat, with a turned edge, leaning as the lid does
    a, b = PLATE_Z; zz = np.linspace(a, b, 9); xx = np.array([min(back(y, z) for y in (0, .05, .10, .153)) for z in zz]); k = np.polyfit(zz, xx, 1)[0]; x0 = (xx - k*(zz-a)).min() - .003; x0, x1 = x0 + k*.02, x0 + k*(b-a-.02)
    q = lambda l: np.array([0, l*.4, l*.8, l-.006, l-.002, l]); ys = q(.1525); zs = np.concatenate([-q((b-a)/2)[:0:-1], q((b-a)/2)]); dep = lambda l: np.array([0, 0, 0, 0, .0015, .012])
    dz = np.concatenate([dep(0)[:0:-1], dep(0)]); P = np.array([[((x0+x1)/2 + (x1-x0)*(z/(b-a-.04)) + max(dep(0)[i], dz[j]), y, (a+b)/2 + z) for j, z in enumerate(zs)] for i, y in enumerate(ys)])
    v, f = grid_mesh(P, np.zeros(P.shape[:2])); v[:, 3:6] *= -np.sign(v[:, 3].sum()); g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3]); return v, f if (g*v[f][:,:,3:6].mean(1)).sum() > 0 else f[:, ::-1]
def back(y, z):                                                      # where the tail is at (y, z)
    a, b = -2.7, -2.0
    for _ in range(30): m = (a+b)/2; a, b = (a, m) if solid(np.array([m]), np.array([y]), np.array([z]))[0][0] < 0 else (m, b)
    return a
def reach(a, z):                                                     # the point of the tail at angle a and height z
    lo, hi = .6, 1.6
    for _ in range(30): m = (lo+hi)/2; lo, hi = (m, hi) if solid(np.array([-1.3-m*np.cos(a)]), np.array([m*np.sin(a)]), np.array([z]))[0][0] < 0 else (lo, m)
    return np.array([-1.3-lo*np.cos(a), lo*np.sin(a), z])
def blade():                                                         # the bright blade under each rear corner: a strip that looks up
    up_, lo_ = [spl(q, n=3) for q in ([(.418,.3415),(.445,.3475),(.520,.3480),(.588,.3485),(.624,.3600),(.650,.3450),(.676,.3030)], [(.418,.3390),(.445,.3375),(.520,.3375),(.588,.3375),(.624,.3340),(.650,.3220),(.674,.3020)])]
    P, N = [], []
    for (a, z), (b, y) in zip(up_, lo_):
        for t, out, lift in ((0, .002, .9), (.35, .009, .75), (.7, .010, .35), (1, .002, -.3)):
            c = a + (b-a)*t; n = np.array([-np.cos(c), np.sin(c), 0]); P.append(reach(c, z + (y-z)*t) + n*out); n = n*np.sqrt(1-lift**2) + [0, 0, lift]; N.append(n)
    k = len(up_); P = np.array(P).reshape(k, 4, 3); v, f = grid_mesh(P, np.zeros((k, 4))); v[:, 3:6] = np.array(N); g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    return v, f if (g*v[f][:,:,3:6].mean(1)).sum() > 0 else f[:, ::-1]
EMBLEM = lambda n: [(.0653*abs(np.cos(t))**.5, .909 + .0520*np.sign(np.sin(t))*abs(np.sin(t))**.5) for t in np.linspace(-np.pi/2, np.pi/2, n)]
def pad():                                                           # a flat plinth for the emblem, over the crease of the lid
    x = min(back(y, z) for y in (0, .05) for z in np.linspace(.87, .95, 9)) - .003; rim = EMBLEM(19); P, N = [], []
    for r, d, k in ((0, 0, 0), (.5, 0, 0), (.95, 0, 0), (.985, .0012, .7), (1, .004, 1), (1, .034, 1)):
        for y, z in rim: P.append([x + d, y*r, .909 + (z-.909)*r]); o = np.array([0, y/.0653, (z-.909)/.052]); o /= np.linalg.norm(o); N.append(np.array([-np.sqrt(1-k*k), 0, 0]) + k*o)
    P = np.array(P).reshape(6, 19, 3); v, f = grid_mesh(P, np.zeros((6, 19))); v[:, 3:6] = np.array(N); g = np.cross(v[f][:,1,:3]-v[f][:,0,:3], v[f][:,2,:3]-v[f][:,0,:3])
    f = np.where(((g*v[f][:,:,3:6].mean(1)).sum(1) < 0)[:, None], f[:, ::-1], f); return v, f[np.linalg.norm(g, axis=1) > 1e-10]
PLATE_Z = (.675, .827)
bv, bf = join([(bv, bf), fin(), plate_(), blade(), pad()] + [handle(*h) for h in HANDLES])
M = Mesh(); add = M.add; add('body', bv, bf); sub = lambda name, test: M.sub(name, bv, bf, test)
sub('front', lambda c: (c[:,0] < 1.05) & (c[:,0] > -.42) & (c[:,1] > .5) & (c[:,2] < 1.42))
sub('rear', lambda c: (c[:,0] < -.1) & (c[:,0] > -1.4) & (c[:,1] > .5) & (c[:,2] < 1.42))
sub('hood', lambda c: (c[:,0] > .9) & (c[:,2] > .72))
sub('trunk', lambda c: (c[:,0] < -1.7) & (c[:,2] > .59) & (c[:,1] < .8))
w_ = wheel(.36, lambda t: (.36*(1-t)**3 + .105 + .150*t, .0150 + .006*(1-t)**2 + .0135*t**1.4))      # five pairs of blades that widen towards the rim, like the hybrid's 17 inch wheel
q_ = np.hypot(w_[0][:, 0], w_[0][:, 2]); w_[0][:, [0, 2]] *= (np.interp(q_, [0, .238, .36], [0, .231, WRAD]) / np.maximum(q_, 1e-6))[:, None]; w_ = join([w_] + [part(.050*np.cos(a), .088, .050*np.sin(a), .0075, .014, .0075, .6, 2.4, 5) for a in np.arange(5)*2*np.pi/5 + .3]); add('wheel', *w_)      # 17 inch rim, 225/50 tyre
add('mirror', *moved(mirrors(True), size=(1, 1, 1.42), about=(.6, .9, .985)))
seats = []
for sg in (1, -1):
    seats += [blob(.02, sg*.38, .47, .27, .25, .09, 3.2, 12), tilt(blob(-.27, sg*.38, .78, .075, .24, .32, 3.2, 14), np.array([-.27, 0, .5]), -.32), tilt(blob(-.40, sg*.38, 1.13, .05, .13, .085, 3.2, 12), np.array([-.40,0,1.1]), -.25)]
seats += [blob(-.92, 0, .47, .27, .64, .09, 3.2, 12), tilt(blob(-1.2, 0, .78, .08, .64, .30, 3.2, 14), np.array([-1.2,0,.5]), -.42)]
add('seats', *join(seats))
add('cabin', *join([blob(.74, 0, .82, .20, .60, .13, 3.2, 12), blob(-.1, 0, .30, .95, .62, .05, 3.2, 10), blob(.30, 0, .52, .55, .11, .14, 3.2, 10)]))
b_ = np.array([[[x, y, .006] for y in np.linspace(0, .95, 4)] for x in np.linspace(-1.7, 2.5, 6)]); add('beam', *grid_mesh(b_, np.zeros(b_.shape[:2])))       # light on the road
h_ = np.array([[[0, y, z] for z in (-1., 1.)] for y in (-1., 1.)]); add('halo', *grid_mesh(h_, np.zeros((2, 2))))
wl = [blob(1.0, 0, .50, .05, .85, .35, 9, 10), blob(1.45, 0, .45, .50, .60, .33, 3.2, 12), blob(-1.36, 0, .45, .43, .60, .28, 3.2, 12)]
for v_, f_ in wl: v_[:, 6] = .5                                      # black behind the wheels
add('wells', *join(wl))
# under the hood and in the trunk. sec picks the material: .5 black, .6 metal, .7 orange, .75 red, .8 plastic, .85 carpet, .9 blue, .95 yellow, 1 lamp
bay = [part(1.62, 0, .745, .58, .66, .03, .5), part(2.11, 0, .80, .085, .57, .022, .8), part(1.10, 0, .87, .05, .64, .05, .5),
       part(1.62, -.20, .835, .235, .235, .055, .8, 5, 11), part(1.62, -.20, .888, .19, .030, .010, .6), part(1.62, -.33, .884, .17, .010, .007, .5), part(1.62, -.07, .884, .17, .010, .007, .5), part(1.74, -.20, .897, .022, .022, .004, .75, 3),
       part(1.58, .245, .845, .185, .135, .062, .6, 6, 11)] + [part(1.58, .245+k*.05, .906, .15, .008, .010, .6) for k in (-2, -1, 0, 1, 2)]
bay += [tube([(1.76, .16, .86), (1.86, .13, .865), (1.90, .03, .85), (1.84, -.05, .81)], .016, .7), tube([(1.76, .21, .86), (1.90, .19, .865), (1.95, .04, .845), (1.88, -.08, .80)], .016, .7), tube([(1.76, .26, .86), (1.94, .25, .86), (2.00, .05, .84), (1.92, -.10, .79)], .016, .7),
        part(1.32, .50, .85, .115, .085, .075, .8, 7), part(1.26, .47, .930, .018, .018, .012, .75, 3), part(1.38, .53, .930, .018, .018, .012, .5, 3),
        part(1.90, .45, .82, .13, .115, .050, .8, 5), tube([(1.84, .40, .86), (1.72, .44, .885), (1.50, .43, .90), (1.42, .22, .90), (1.40, -.02, .885), (1.46, -.12, .87)], .036, .5, 10),
        part(1.93, -.47, .82, .10, .10, .045, .8, 5), part(1.95, -.50, .872, .032, .032, .014, .9, 3), part(1.86, -.42, .872, .020, .020, .012, .95, 3), part(1.45, -.30, .897, .026, .026, .012, .95, 3), part(1.36, -.52, .86, .085, .085, .035, .6, 3), part(1.36, -.52, .90, .030, .030, .014, .5, 3),
        tube([(2.08, -.30, .825), (1.95, -.25, .86), (1.84, -.28, .85)], .024, .5), tube([(1.20, -.60, .88), (1.20, -.20, .915), (1.20, .30, .915), (1.22, .55, .88)], .012, .6)]
boot = [part(-2.10, 0, .585, .34, .62, .022, .85, 7), part(-1.83, 0, .78, .028, .62, .22, .85, 7), part(-2.02, .60, .745, .20, .035, .17, .85, 6), part(-2.02, -.60, .745, .20, .035, .17, .85, 6),
        part(-2.385, 0, .655, .040, .52, .022, .5, 5), part(-2.392, 0, .680, .018, .50, .006, .6), part(-2.10, 0, .609, .26, .0035, .002, .5), part(-2.30, 0, .612, .020, .055, .006, .5),
        part(-1.95, .56, .69, .020, .010, .020, .6, 3), part(-1.95, -.56, .69, .020, .010, .020, .6, 3), part(-2.16, .56, .69, .020, .010, .020, .6, 3), part(-2.16, -.56, .69, .020, .010, .020, .6, 3),
        part(-2.05, .568, .84, .055, .010, .016, 1.0, 5)]
bay = join(bay); q_ = bay[0][:, :3]; bay[0][:, 2] += np.minimum(0, net(HOOD, (np.maximum(q_[:, 0], HX[0])-HX[0])/HX[1], np.abs(q_[:, 1])/HY))*ramp(q_[:, 2], .60, .78); add('bay', *bay); add('boot', *join(boot))
g_ = np.array([[[x, y, .004] for y in np.linspace(0, 1.45, 8)] for x in np.linspace(-3, 3, 24)]); add('ground', *grid_mesh(g_, np.zeros(g_.shape[:2])))
ring = lathe([(.0+.018*np.cos(t), .175+.018*np.sin(t)) for t in np.linspace(0, 2*np.pi, 9)], 36); rv, rf = grid_mesh(ring, np.zeros(ring.shape[:2]))
rot = np.array([[0,1,0],[1,0,0],[0,0,1.]]); rv[:,:3] = rv[:,:3] @ rot.T; rv[:,3:6] = rv[:,3:6] @ rot.T
rv, rf = tilt((rv, rf), np.zeros(3), .42); rv[:,:3] += [.44, .38, .86]; add('steer', rv, rf)
M.save(OUT)

# ── what is drawn on it ──
T = Sheet(solid); SD, TP, F_, B_ = T.SD, T.TP, T.front, T.rear; glass, black, lamp, chrome, open1, open2 = T.glass, T.black, T.lamp, T.chrome, T.open1, T.open2
# side
top_line = [(.70,1.035),(.50,1.135),(.25,1.245),(.0,1.312),(-.35,1.345),(-.75,1.330),(-1.05,1.272),(-1.32,1.180),(-1.60,1.082)]
up = spl(top_line); dn = spl([(-1.60,1.082),(-1.46,1.056),(-1.28,1.016),(-1.16,1.008),(-.9,1.004),(-.3,.990),(.3,.978),(.72,.966),(.80,.972)]); dlo = up + dn[1:]
glass.poly(SD(dlo)); k_ = next(i for i, q in enumerate(up) if q[0] < -.95); chrome.line(SD([(.80,.975)] + up[:k_+1]), 6)
for i in range(k_, len(up)-1): chrome.line(SD(up[i:i+2]), 6 - 2.6*(i-k_)/(len(up)-1-k_))
black.poly(SD([(-.215,.985),(-.305,.985),(-.36,1.35),(-.285,1.35)])); black.poly(SD([(-1.150,1.005),(-1.235,1.010),(-1.085,1.268),(-1.025,1.283)])); black.poly(SD([(.80,.966),(.60,.966),(.60,1.07)]))
black.line(SD(dn), 3.5)
fd = spl([(.90,.93),(.935,.80),(.935,.55),(.905,.38),(.885,.325)]) + spl([(.885,.325),(.3,.300),(-.22,.297)])[1:] + [(-.235,.6),(-.25,.98),(-.322,1.362)] + spl([(-.322,1.362),(.0,1.330),(.255,1.262),(.51,1.150),(.72,1.043),(.83,.975),(.90,.93)])[1:]
rd = spl([(-.22,.297),(-.70,.297),(-.905,.325),(-.975,.46),(-1.06,.61),(-1.175,.765),(-1.262,.90),(-1.272,1.00),(-1.235,1.06),(-1.165,1.165),(-1.105,1.262)]) + spl([(-1.105,1.262),(-.98,1.305),(-.75,1.347),(-.322,1.362)])[1:] + [(-.25,.98),(-.235,.6)]
for d, m in ((fd, open1), (rd, open2)): m.poly(SD(d)); black.line(SD(d + d[:1]), 3)
for x, z in HANDLES:                                                 # a small cup, a chrome strip along the bar
    black.poly(SD(spl([(x-.070,z-.004),(x,z+.036),(x+.070,z-.004),(x,z-.040)], True, 8)), 110); black.line(SD([(x-.080,z), (x+.080,z)]), 11, 0); chrome.line(SD([(x-.090,z+.006),(x+.090,z+.004)]), 5.5, 230)
sill = spl([(.84,.276),(.55,.268),(-.2,.270),(-.80,.282),(-1.0,.300)]); black.line(SD([(x, z-.011) for x, z in sill]), 4); chrome.line(SD(sill), 5)      # bright strip under the doors
seam_ = [(.984,.6697),(.999,.657),(1.060,.627),(1.132,.5861),(1.17,.566)]; black.line(SD([(1.876,.6697),(1.860,.657),(1.801,.627),(1.730,.5861),(1.695,.566)]), 2.4); black.line(T.FR(seam_), 2.4); chrome.line(SD([(-1.756,.479),(-1.88,.5025)]), 4.5); black.line(SD([(-1.756,.4705),(-1.88,.494)]), 3.2); black.line(SD(spl([(-1.655,.623),(-1.76,.634),(-1.88,.649)])), 2)
for x in (WF, WR): black.dot(SD([(x, WZ)])[0], .377*400)
black.poly(SD([(1.05,.10),(1.05,.215),(-.98,.215),(-.98,.10)])); fz = rnd(SD([(-1.395,.992),(-1.385,.850),(-1.565,.850),(-1.590,.992)]), [10,16,16,10]); black.line(fz + fz[:1], 2.2)
# top
ws = spl([(1.045,0),(1.035,.35),(.995,.56),(.935,.655)]) + spl([(.935,.655),(.90,.672),(.62,.648),(.30,.585)])[1:] + spl([(.30,.585),(.335,.30),(.345,0)])[1:]
bg = spl([(-1.10,0),(-1.085,.30),(-1.03,.528)]) + spl([(-1.03,.528),(-1.45,.560),(-1.83,.588)])[1:] + spl([(-1.83,.588),(-1.90,.520),(-1.96,.36),(-1.99,0)])[1:]
glass.poly(TP(ws)); glass.poly(TP(bg)); black.line(TP(ws), 7); black.line(TP(bg), 6); black.poly(TP([(1.13,-.05)] + spl([(1.13,0),(1.118,.40),(1.085,.58),(1.02,.665)]) + spl([(.945,.672),(.985,.56),(1.03,.35),(1.045,0)]) + [(1.045,-.05)]))
sr = spl([(-.06,0),(-.06,.34),(-.075,.405),(-.13,.425),(-.50,.425),(-.555,.405),(-.57,.34),(-.57,0)], n=8); black.line(TP(sr), 5); glass.poly(TP(sr)); black.line(TP([(-.30,0),(-.30,.42)]), 0.1)
hd = [(1.13,-.05)] + spl([(1.13,0),(1.118,.40),(1.085,.62),(1.02,.715)], n=10) + spl([(1.002,.735),(1.005,.748),(1.06,.772),(1.16,.795),(1.32,.803),(1.52,.805),(1.70,.806),(1.80,.805),(1.86,.803),(1.90,.795),(1.945,.780),(1.989,.764)], n=6) + [(2.04,.720),(2.100,.672)] + spl([(2.100,.672),(2.120,.638),(2.135,.612),(2.161,.556)], n=6)[1:] + spl([(2.161,.556),(2.181,.503),(2.208,.420),(2.226,.290),(2.233,.170),(2.234,0)], n=10)[1:] + [(2.234,-.05)]
open1.poly(TP(hd)); k_ = next(i for i, q in enumerate(hd) if q == (2.04,.720)); black.line(TP(hd[:k_]), 3.0); black.line(TP(hd[k_+1:]), 3.0)
tk = spl([(-2.03,0),(-2.01,.30),(-1.955,.47),(-1.890,.535)], n=12)[:-1] + spl([(-1.855,.562),(-1.890,.614),(-1.950,.657),(-2.010,.684),(-2.095,.690),(-2.167,.690),(-2.212,.683),(-2.240,.667),(-2.267,.650),(-2.290,.641)], n=6) + [(-2.33,.627)]; open2.poly(TP(tk + [(-2.6,.60),(-2.6,0)])); black.line(TP(tk), 3.4)
# front
black.line(TP(spl([(.26,.580),(-.3,.562),(-1.00,.534)])), 2.4, 170)                                     # roof seam
for x in np.arange(-1.84, -1.16, .052): chrome.line(TP([(x+.03,0), (x,.47)]), 1.2, 34)                    # heating wires in the rear window
lamp.line(TP([(-1.925,0),(-1.925,.095)]), 5, 190)                                                       # high brake lamp
# front: (angle round the nose, height), traced from four photos through their own cameras. A deep bright wing that runs on as the brow of both lamps,
# under it a black grille that reaches out to the lamps; fog lamps in black pockets; a lip in two blades. The lamps themselves are worked out in car.frag
A_ = T.FR; BODY = [(.481,.573),(.530,.582),(.587,.597),(.644,.610),(.702,.622),(.761,.6315),(.839,.641),(.901,.650),(.945,.660),(.985,.670),(1.010,.691),(1.030,.712),(1.049,.738),(1.065,.757)]      # where the paint begins under the lamp
LIP = [(0,.711),(.100,.7115),(.309,.7135),(.403,.715),(.465,.718),(.526,.721),(.585,.728),(.645,.734),(.705,.740),(.768,.7435),(.833,.746),(.873,.7475),(.900,.7505),(.931,.756),(.961,.765),(.981,.772)]      # the bright upper band ends
UNDER = [(0,.631),(.100,.634),(.200,.639),(.310,.641),(.365,.644),(.391,.6475),(.404,.654),(.420,.671),(.435,.684),(.448,.690),(.466,.695),(.526,.7035),(.585,.7125),(.645,.7215),(.705,.7295),(.767,.735),(.832,.741),(.890,.746)]      # and the darker one under it
side_ = [(.466,.571),(.447,.564),(.432,.553),(.416,.537),(.398,.503),(.370,.450),(.342,.392),(.322,.352),(.307,.329),(.289,.314),(.262,.306),(.190,.300),(.073,.297),(0,.296)]
mouth = [(-.02,.64),(.38,.655),(.46,.700),(.56,.72),(.56,.60),(.50,.579)] + smooth(side_, n=5) + [(-.02,.296)]; black.poly(A_(mouth))
wing = BROW[:5] + [(.455,.716)] + UNDER[:10][::-1]; chrome.poly(A_(wing + [(-.02,.631),(-.02,.743)]), 128); black.poly(A_(wing + [(-.02,.631),(-.02,.743)]), 190)
band = A_([(-.02,.743)] + BROW[:5] + LIP[:5][::-1] + [(-.02,.711)]); chrome.poly(band); black.poly(band, 0); black.line(A_([(a, z+.002) for a, z in BROW]), 2.6); black.line(A_(UNDER[:10]), 1.6, 200); black.line(A_(LIP[:5]), 1.6, 110)
top_ = smooth([(.372,.643),(.352,.622),(.330,.602),(.309,.586),(.285,.5765),(.240,.5715),(.165,.5665),(.080,.5610),(0,.5590)], n=5); chrome.line(A_(top_), 2.6, 100); chrome.line(A_([(a, z-.006) for a, z in top_[:-8]]), 2.2, 34)      # edge of the upper opening
chrome.line(A_(smooth([(.376,.643),(.392,.630),(.410,.6125),(.432,.5945),(.458,.5825),(.481,.577)])), 2, 60)                # and of the lamp's glass
for (z0, z1), a1 in (((.5090,.5350), .408), ((.4290,.4560), .368), ((.3500,.3800), .330)):                                    # three thin bars, bowed a little
    bar = smooth([(0,z0),(a1*.45,z0+(z1-z0)*.42),(a1*.8,z0+(z1-z0)*.86),(a1,z1)], n=6); chrome.line(A_(bar), 4.4, 88); chrome.line(A_([(a, z-.0095) for a, z in bar]), 6.5, 30); chrome.line(A_([(a, z+.0045) for a, z in bar]), 1.6, 130)
black.d.ellipse([(A_([(.611,.551)])[0][0]-7.5)*black.k, (A_([(.611,.551)])[0][1]-7.5)*black.k, (A_([(.611,.551)])[0][0]+7.5)*black.k, (A_([(.611,.551)])[0][1]+7.5)*black.k], outline=170, width=int(1.8*black.k))      # parking sensor
pocket = [(.500,.3560),(.516,.3880),(.537,.4130),(.556,.4320),(.584,.4390),(.642,.4490),(.711,.4570),(.767,.4628),(.805,.4645),(.829,.4610),(.843,.4520),(.860,.4150),(.877,.3770),(.885,.3390),(.870,.3350),(.800,.3330),(.700,.3320),(.600,.3290),(.550,.3270),(.520,.3350)]; black.poly(rnd(A_(pocket), [7]*20))
fog_ = [(.550,.3845),(.580,.3885),(.618,.3944),(.677,.4028),(.736,.4095),(.780,.4120),(.843,.4115)]; chrome.poly(A_([(a, z+.0005) for a, z in fog_] + [(a, z-.0035-.0055*np.sin(np.pi*min(1, max(0, (.843-a)/.293))**.7)) for a, z in fog_[::-1]]))      # a bright blade across it
lamp.poly(A_([(.583,.3755),(.633,.3815),(.698,.3885),(.764,.3915),(.778,.3805),(.700,.3770),(.633,.3690),(.590,.3620)]), 255)      # the light below the blade
for t in np.linspace(.60, .76, 9): black.line(A_([(t, .366+(t-.59)*.085), (t+.004, .3765+(t-.583)*.09)]), 1.4, 150)
split = smooth([(.884,.3390),(.876,.3320),(.853,.3150),(.812,.2935),(.765,.2838),(.690,.2765),(.600,.2655),(.538,.2572),(.452,.2475)], n=5) + smooth([(.452,.2310),(.470,.2290),(.489,.2355),(.540,.2430),(.630,.2540),(.697,.2605),(.765,.2650),(.808,.2750),(.843,.2955),(.872,.3130),(.886,.3330)], n=5); black.poly(A_(split))      # between the two blades of the lip
black.poly(A_([(-.02,.2370),(.100,.2370),(.220,.2395),(.300,.2420),(.358,.2335),(.400,.2370),(.452,.2475),(.452,.2290),(.468,.2230),(.540,.2145),(.620,.2070),(.700,.1985),(.800,.1900),(.880,.1840),(1.00,.1790),(1.20,.1700),(1.20,.10),(-.02,.10)]))      # the dark under the car
# rear: (angle round the corner, height), traced from photos through their own cameras. The lamps are worked out in car.frag too
E_ = T.RR; seam = [(.497,.749),(.509,.790),(.522,.828),(.537,.872),(.5525,.905),(.573,.952)]      # the gap between lid and wing, through the lamp
black.line(E_([(0,.932),(.307,.934)]), 2, 120)
gate = smooth(E_([(0,.643),(.16,.643),(.30,.645),(.376,.648),(.411,.656),(.440,.681),(.469,.719),(.497,.749)])); over = smooth(E_([(.573,.952),(.592,.970),(.620,.9945),(.645,1.008),(.672,1.015),(.706,1.0225),(.745,1.030)]))
black.line(gate, 3.6); black.line(over, 3.4); open2.poly([(1034,900)] + [(1034+.745*700, 900)] + over[::-1] + E_(seam[1:-1][::-1]) + gate[::-1])
black.line(smooth(E_([(0,.849),(.20,.849),(.262,.846),(.300,.832)])), 3, 80); black.poly(E_([(0,.845),(.045,.845),(.045,.836),(0,.836)]))      # the edge of the recess, the button under it
pw = float(np.arctan2(.1525, -1.3 - back(0, .75) + .006)); pl = lambda e: E_([(-.02,PLATE_Z[1]-e),(pw-e,PLATE_Z[1]-e),(pw-e,PLATE_Z[0]+e),(-.02,PLATE_Z[0]+e)]); black.poly(pl(-.003)); chrome.poly(pl(-.003), 215)      # the number plate's thin frame; the plate itself is coloured in car.frag
black.line(smooth(E_([(.785,.800),(.814,.776),(.848,.722),(.872,.681),(.891,.669),(.942,.660),(1.02,.646),(1.207,.623)])), 2.4)      # wing to bumper
ref = smooth(E_([(.420,.583),(.461,.582),(.521,.580),(.580,.577),(.640,.571),(.706,.560)])) + smooth(E_([(.722,.543),(.677,.546),(.580,.556),(.498,.564),(.450,.568),(.420,.583)])); black.poly(ref, 190); lamp.poly(ref, 80)      # reflector
bar = E_([(.712,.5585),(.770,.5465),(.832,.533),(.920,.516),(1.018,.499),(1.122,.480)]); chrome.line(smooth(bar), 6.5); black.line(smooth([(a, b+6.4) for a, b in bar]), 5)      # a bright strip from it to the wheel
for a, z in ((.261,.556), (.550,.531)):                              # parking sensors
    p = E_([(a,z)])[0]; black.d.ellipse([(p[0]-7)*black.k, (p[1]-7)*black.k, (p[0]+7)*black.k, (p[1]+7)*black.k], outline=170, width=int(1.8*black.k))
p = E_([(.395,.487)])[0]; black.d.rounded_rectangle([(p[0]-15)*black.k, (p[1]-13)*black.k, (p[0]+15)*black.k, (p[1]+13)*black.k], 9*black.k, outline=90, width=int(1.3*black.k))      # tow eye cover
# lower edge: a black line that widens into the corner, a painted panel under it, a bright blade at each side. No tail pipes on the hybrid
black.poly(smooth(E_([(0,.415),(.126,.414),(.273,.411),(.435,.405),(.533,.400),(.593,.391),(.624,.377),(.656,.343),(.700,.287)])) + E_([(.764,.277),(.845,.266),(.95,.255),(1.10,.245),(1.10,.10),(0,.10)]))
black.poly(smooth(E_([(0,.404),(.20,.402),(.448,.396)])) + E_([(.391,.340),(.400,.319)]) + smooth(E_([(.400,.319),(.26,.322),(.11,.326),(0,.326)])), 0)
black.poly(E_([(.448,.396),(.533,.391),(.590,.383),(.583,.370),(.557,.363),(.433,.361),(.412,.350)]), 0); black.line(E_([(.448,.397),(.391,.340)]), 2.2)
chrome.poly(E_([(.424,.337),(.445,.329),(.600,.322),(.640,.300),(.672,.296),(.645,.338),(.612,.344),(.440,.342)]), 60); chrome.poly(E_([(.416,.3385),(.445,.3495),(.588,.3505),(.624,.363),(.652,.346),(.680,.302),(.672,.300),(.648,.320),(.624,.332),(.588,.3355),(.445,.3355)]))
T.emblem(F_, .650, .108); black.poly(B_(EMBLEM(33)), 0 if kit.private_badge() else 230); T.emblem(B_, .909, .092)
T.save(OUT)

# ── the lamps, as lines for car.frag: by angle round the corner and height. The angle counts as 1.15 m, about its length there ──
LONG = 1.15
v2 = lambda p: f'vec2({p[0]*LONG:.4f},{p[1]:.4f})'
def closed(P): return ' '.join(f'pe(p,{v2(a)},{v2(b)},d,s);' for a, b in zip(P, list(P[1:]) + [P[0]]))
def stroke(P):                                                       # distance to a line through points
    t = [f'sg(p,{v2(a)},{v2(b)})' for a, b in zip(P, P[1:])]
    while len(t) > 1: t = [f'min({t[i]},{t[i+1]})' if i+1 < len(t) else t[i] for i in range(0, len(t), 2)]
    return t[0]
box = lambda P, e=.01: (lambda a, z: f'(a > {min(a)*LONG-e:.3f} && a < {max(a)*LONG+e:.3f} && z > {min(z)-e:.3f} && z < {max(z)+e:.3f} ? 1.0 : 0.0)')(*zip(*P))
def bend(P, v):                                                     # height (or place) of a line through points, for any v
    k = [(b[1]-a[1])/(b[0]-a[0]) for a, b in zip(P, P[1:])]; return f'({P[0][1]:.4f} + {k[0]:.4f}*({v} - {P[0][0]:.4f})' + ''.join(f' + {k[i]-k[i-1]:.4f}*max(0.0, {v} - {P[i][0]:.4f})' for i in range(1, len(k))) + ')'
chain = lambda P, d: ' '.join(f'pe(p,{v2(a)},{v2(b)},{d},s);' for a, b in zip(P, P[1:]))
tail = [(.307,.934),(.400,.940),(.480,.9435),(.575,.948),(.660,.952),(.740,.954),(.822,.9535),(.857,.938),(.880,.925)] + spl([(.880,.925),(.868,.890),(.842,.853),(.812,.822),(.780,.798),(.740,.783),(.690,.7735),(.620,.766),(.556,.7605),(.496,.7515)], n=2)[1:] \
    + [(.420,.741),(.345,.732),(.330,.766),(.407,.782),(.508,.804),(.520,.836),(.444,.840),(.401,.8435),(.384,.848),(.365,.861),(.346,.886)]
lid_w = [(.351,.887),(.545,.891),(.525,.838),(.444,.842),(.401,.8455),(.386,.850),(.368,.862)]; wing_w = [(.545,.889),(.638,.886),(.6355,.866),(.625,.845),(.609,.829),(.578,.818),(.518,.807)]      # clear: reverse lamp on the lid, indicator on the wing
far = spl([(.741,.893),(.731,.860),(.712,.829),(.683,.801),(.645,.7815),(.585,.7685),(.500,.7570)], n=2); near = spl([(.512,.790),(.590,.808),(.627,.825),(.645,.847),(.650,.872),(.648,.894)], n=2)      # the ribbon: its outer and its inner edge
brow = [(.307,.9255),(.400,.9305),(.560,.9375),(.600,.9355),(.685,.930),(.712,.919),(.747,.893),(.820,.905),(.880,.927)]      # above it a slanted facet
head = [(.463,.7435)] + BROW[5:-4] + spl(BROW[-5:] + [(1.0745,.770)] + BODY[-1:-4:-1], n=3)[3:] + BODY[-4::-1] + [(.453,.591),(.427,.606),(.410,.6235),(.400,.637),(.401,.645),(.404,.654),(.420,.671),(.435,.684),(.448,.690)]
up_ = lambda P, c='(a)': bend([(a*LONG, z) for a, z in P], c)
day = [(.532,.6085),(.586,.621),(.644,.632),(.702,.641),(.762,.6495),(.833,.657),(.880,.664),(.907,.671),(.938,.6765)]; bars_ = ([(.981,.742),(.960,.7065),(.937,.670)], [(.956,.737),(.932,.702),(.907,.672)])
amber_ = [(.957,.684),(.986,.728),(1.013,.738),(1.040,.752),(1.033,.727),(1.009,.697),(.983,.677)]
lamps = {'TAIL_BOX(a,z)': box(tail, .055), 'TAIL_EDGE(p,d,s)': closed(tail), 'TAIL_LID(p,d,s)': closed(lid_w), 'TAIL_WING(p,d,s)': closed(wing_w), 'TAIL_RIBBON(p,f,n,e,s)': chain(far, 'f') + ' ' + chain([far[-1], near[0]], 'e') + ' ' + chain(near, 'n') + ' ' + chain([near[-1], far[0]], 'e'),
    'TAIL_ARM(p)': stroke([(.505,.7680),(.389,.7515)]), 'TAIL_HOOK(p)': stroke([(.389,.7565),(.358,.7525)]), 'TAIL_THIN(p)': stroke(spl([(.818,.884),(.801,.843),(.767,.806),(.726,.786),(.691,.777)], n=2)), 'TAIL_BROW(a)': bend([(a*LONG, z) for a, z in brow], '(a)'),
    'TAIL_SEAM(p)': stroke(seam), 'TAIL_SIDE(p)': '(p.x - ' + bend([(z, a*LONG) for a, z in seam], 'p.y') + ')', 'BROW_Z(a)': up_(BROW[3:]), 'HEAD_BOX(a,z)': box(head), 'HEAD_EDGE(p,d,s)': closed(head),
    'HEAD_LIP(a)': up_(LIP[4:]), 'HEAD_UNDER(a)': up_(UNDER[9:]), 'HEAD_TOP(a)': up_([(.440,.668),(.530,.684),(.590,.695),(.650,.7035),(.700,.710),(.758,.717),(.814,.7225),(.873,.730)]), 'HEAD_FOOT(a)': up_([(.440,.611),(.530,.637),(.580,.647),(.640,.658),(.700,.668),(.760,.678),(.810,.684),(.862,.689)]),
    'HEAD_TUBE(p)': stroke(day), 'HEAD_BAR(p)': f"min({stroke(bars_[0])}, {stroke(bars_[1])})", 'HEAD_AMBER(p,d,s)': closed(amber_)}
# halos: x, y, z, where it looks (x, y), size, strength, and 0 head lamp, 1 tail lamp, 2 indicator. Lids: x, z and degrees. length: nose to tail, as the flat car is drawn
fit(OUT, dict(WHEEL_F='vec2(1.45, 0.335)', WHEEL_R='vec2(-1.38, 0.335)', ARCH='vec2(0.371, 0.75)', LAYERS='1', **lamps, SPLIT='vec4(1.75, 2.30, -1.86, -2.40)', HIGH='vec3(400.0, 600.0, 600.0)', SHADOW='0.62', POOL='vec2(2.0, -1.95)', GLASS='vec2(1.35, 0.95)',
        MIRROR='vec2(0.0)', HOOD_Q='vec2((vP.x - 1.68) / 0.46, ay / 0.56)', TRUNK_Q='vec2((vP.x + 2.15) / 0.30, ay / 0.50)', TRUNK_LAMP='vec3(-2.05, 0.50, 0.80)',
        TAIL_TURN='false', REFLECT='0.0', PLATE=f'vec3({.1525-.007:.4f}, {sum(PLATE_Z)/2:.4f}, {(PLATE_Z[1]-PLATE_Z[0])/2-.007:.4f})'),
    length=4.88, wheels=[[WF, .778, WZ], [WR, .783, WZ]], front=[.93, .90, .6], rear=[-.25, .90, .6], hood=[1.12, .99, -49], trunk=[-1.93, 1.10, 66],
    halos=[[2.20, .68, .67, 1, .40, .46, .26, 0], [-2.36, .64, .86, -1, .4, .46, .50, 1], [1.95, .84, .71, .8, .7, .34, .36, 2], [-2.40, .60, .86, -1, .25, .36, .50, 2], [.66, 1.08, .99, .5, 1, .24, .7, 2]])
import split; split.split(OUT)                                     # last: it reads the drawings and the measures
