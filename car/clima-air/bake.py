"""Bakes the air of the climate animation (ClimaFace.java) into loops the app only has to tint and play.
    pip install skia-python numpy scipy pillow; python bake.py ../stradaos/app/src/main/assets/clima
Each file is a sheet of 24 frames (6 x 4), only transparency: air<n>a = soft body, air<n>b = fine threads.
0 windshield, 1 face, 2 feet. Passenger side; the driver's is its mirror. Same numbers as Jet in ClimaFace.java.
"""
import skia, numpy as np, math, sys, os
from scipy.ndimage import gaussian_filter
from PIL import Image
OUT = sys.argv[1]; CX, N, COLS = 620, 24, 6
def bow(x, end, mid): return mid + (end - mid) * ((x - CX) / 400) ** 2
def lerp(a, b, q): return a + (b - a) * q
JETS = [(60, 360, -128, .80), (92, 372, 142, 1.16), (120, 330, 92, 1.10)]
def layer(j, at, n, res, soft):
    x0, x1, reach, open_ = JETS[j]; x0 += CX; x1 += CX; mid = (x0 + x1) / 2
    base = [bow(mid, 182, 158), bow(mid, 210, 193), 250][j]
    box = (CX - 20, min(base, base + reach) - 24, CX + 480, max(base, base + reach) + 24); w, h = round((box[2] - box[0]) * res), round((box[3] - box[1]) * res)
    sf = skia.Surface(w, h); c = sf.getCanvas(); c.clear(0); c.scale(res, res); c.translate(-box[0], -box[1])
    full = reach + math.copysign(44, reach)
    for i in range(n):
        q = i / (n - 1); x = lerp(x0, x1, q); y = [bow(x, 182, 158), bow(x, 210, 193), base + 3][j]
        side = min(1, .10 + 3.2 * min(q, 1 - q)); run = (at + i * .381966) % 1; own = .70 + .30 * math.sin(i * 2.3)
        cols, stops = [], []
        for k in range(24):
            d = min(1, k / 23 * full / reach); s = min(1, d * (3.2 if j == 2 else 7)); fade = s * s * (3 - 2 * s) * (1 - d) ** 1.15
            t = (d * 1.1 - run) % 1; crest = max(0, math.sin(t * math.pi)) ** (2 if soft else 4)
            a = side * own * fade * ((.24 + .52 * crest) if soft else (.10 + .90 * crest)); cols.append(int(255 * min(1, a)) << 24 | 0xFFFFFF); stops.append(k / 23)
        p = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeCap=skia.Paint.kRound_Cap, StrokeWidth=40 if soft else .9 + 1.3 * (.5 + .5 * math.sin(i * 3.1)))
        p.setShader(skia.GradientShader.MakeLinear([(0, base), (0, base + full)], cols, stops))
        wave = at * 2 * math.pi; end = mid + (x - mid) * open_ + ((CX - mid) * .16 if j == 0 else (mid - CX) * .10)
        k1 = math.sin(wave + q * 6.5) * 13; k2 = math.sin(wave + q * 5 + 1.9) * 24
        t = skia.Path(); t.moveTo(x, y); t.cubicTo(x + k1 * .4, y + reach * .32, lerp(x, end, .6) + k1, y + reach * .62, end + k2, y + reach * (.93 + .07 * math.sin(i * 1.7))); c.drawPath(t, p)
    a = sf.makeImageSnapshot().toarray()[..., 3].astype(float) / 255
    return gaussian_filter(a, 7 * res if soft else .35)
os.makedirs(OUT, exist_ok=True)
for j in range(3):
    for kind, n, res, soft in (('a', 16, .32, True), ('b', 46, .80, False)):
        fr = [layer(j, i / N, n, res, soft) for i in range(N)]; h, w = fr[0].shape; sheet = np.zeros((h * (N // COLS), w * COLS, 4), 'uint8'); sheet[..., :3] = 255
        for i, a in enumerate(fr): sheet[i // COLS * h:(i // COLS + 1) * h, i % COLS * w:(i % COLS + 1) * w, 3] = (np.clip(a, 0, 1) * 255).astype('uint8')
        f = os.path.join(OUT, 'air%d%s.webp' % (j, kind)); Image.fromarray(sheet).save(f, quality=50, alpha_quality=80, method=6); print(f.split('/')[-1], sheet.shape[1], sheet.shape[0], 'max', sheet[..., 3].max(), os.path.getsize(f) // 1024, 'KB')
