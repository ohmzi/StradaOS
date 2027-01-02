// The film of an arrival that the app plays, in shares so that several can run at once: node film.js <lot|desert> <mark: '' or -honda> <folder> <this share> <shares>
// The lights go off as the car comes to rest; the home screen then shows the real ones. Each picture is 1920 x 1080. Top, 1920 x 720: the scene with a gray car. Below on the left, half size: how much the paint colour adds at each
// point, so the app can give the car any colour (CarFilm.java). Below on the right: how solid each point is, for the end, when the place melts into the home screen.
const fs = require('fs'), {open} = require('./shot.js'), FPS = 30, BASE = [.335, .345, .362], REACH = 2;      // REACH: the paint numbers are kept divided by this
const ready = async (scene, mark) => { const o = await open(scene, 1920, 720, `&mark=${mark}`); await o.p.evaluate(([BASE, REACH]) => {
  const W = 1920, H = 720, w = W/2, h = H/2, gl = c.getContext('webgl'), full = new Uint8Array(W*H*4), lo = new Uint8Array(w*h*4), hi = new Uint8Array(w*h*4), lin = new Float32Array(256).map((_, i) => Math.pow(i/255, 1/.92));
  const shoot = (W, H, color, t, to) => { if (c.width !== W) { c.width = W; c.height = H } color.forEach((v, i) => draw.color[i] = v); const P = draw.pose(t); draw(t, {light: P.light*P.world}); if (to) gl.readPixels(0, 0, W, H, gl.RGBA, gl.UNSIGNED_BYTE, to) };
  window.shoot = shoot; const o = document.createElement('canvas'); o.width = W; o.height = 1080; const g = o.getContext('2d'), im = g.createImageData(W, 1080), d = im.data; window.most = 0;
  window.frame = t => {
    shoot(W, H, BASE, t, full); shoot(w, h, [0,0,0], t, lo); shoot(w, h, [.4,.4,.4], t, hi);
    for (let y = 0; y < H; y++) for (let x = 0, i = (H-1-y)*W*4, k = y*W*4; x < W; x++, i += 4, k += 4) { d[k] = full[i]; d[k+1] = full[i+1]; d[k+2] = full[i+2]; d[k+3] = 255 }
    for (let y = 0; y < h; y++) for (let x = 0, i = (h-1-y)*w*4, k = (H+y)*W*4, a = k + w*4; x < w; x++, i += 4, k += 4, a += 4) {
      for (let j = 0; j < 3; j++) { const v = (lin[hi[i+j]] - lin[lo[i+j]])/.4; if (v > most) most = v; d[k+j] = Math.max(0, Math.min(255, Math.round(v/REACH*255))) }
      d[k+3] = d[a+3] = 255; d[a] = d[a+1] = d[a+2] = lo[i+3];
    }
    g.putImageData(im, 0, 0); return o.toDataURL('image/png');
  };
}, [BASE, REACH]); return o };
module.exports = {ready, FPS, BASE, REACH};
if (require.main === module) (async () => {
  const [scene, mark, dir, share, shares] = process.argv.slice(2), {p, done} = await ready(scene, mark), n = await p.evaluate(f => Math.floor(draw.END*f) + 1, FPS);
  for (let i = +share; i < n; i += +shares) { const f = `${dir}/${String(i).padStart(4, '0')}.png`; if (fs.existsSync(f)) continue; const u = await p.evaluate(t => frame(t), i/FPS); fs.writeFileSync(f + '.part', Buffer.from(u.split(',')[1], 'base64')); fs.renameSync(f + '.part', f) }
  console.log('most', await p.evaluate(() => most), 'of', n); await done();
})();
