// Makes the pictures of the demo again, from the demo itself. Needs Playwright, ffmpeg, and site/ served somewhere:
//   (cd site && python3 -m http.server 8126 --bind 127.0.0.1) &
//   node tools/pictures.js which              which features show the 3D car or the dash
//   node tools/pictures.js preview limit,fuel  previews/<id>.webp, for the README
//   node tools/pictures.js thumb limit,fuel    site/thumb/<id>.jpg and .webp, for the tiles
//   A feature with cuts (the full drive) is recorded only inside those moments.
//   node tools/pictures.js preview drive-trunk previews/drive-<step>.webp, one step of the full drive (see STEPS), for the README
//   node tools/pictures.js hero                previews/hero.webp, from the frames of the full drive (run preview drive first)
//   node tools/pictures.js og                  site/og.jpg, the link picture: only the screen inside its frame is drawn again
// Frames are kept in FRAMES (a folder)
const {chromium} = require('playwright'), fs = require('fs'), path = require('path'), {execFileSync} = require('child_process');
const [what, list] = process.argv.slice(2), home = path.join(__dirname, '..'), T = process.env.FRAMES || path.join(require('os').tmpdir(), 'demo-frames');
const ff = (...a) => execFileSync('ffmpeg', ['-hide_banner', '-loglevel', 'error', '-y', ...a]);
const name = i => String(i).padStart(3, '0') + '.jpg', fresh = d => { fs.rmSync(d, {recursive: true, force: true}); fs.mkdirSync(d, {recursive: true}); return d; };
const save = (dir, from, l) => l.forEach((d, k) => fs.writeFileSync(path.join(dir, name(from + k)), Buffer.from(d.split(',')[1], 'base64')));
const webp = (dir, rate, vf, q, out) => ff('-framerate', String(rate), '-i', dir + '/%03d.jpg', ...(vf ? ['-vf', vf] : []), '-c:v', 'libwebp', '-lossless', '0', '-q:v', String(q), '-compression_level', '4', '-loop', '0', '-an', out);
// the steps of the full drive, as [from, to] in its own time
const STEPS = {welcome: [[900, 5400]], in: [[6400, 10200]], place: [[11700, 17900]], climate: [[18400, 26400]], go: [[27800, 33800]], volume: [[36800, 46000]], stop: [[48600, 54400]],
  alert: [[55300, 60200], [64000, 67200]], trunk: [[79000, 82800]], summary: [[82800, 88800]], mpg: [[91400, 95400]]};

(async () => {
  if (what === 'hero') {
    return webp(T + '/drive', 10, 'fps=8,scale=960:360', 52, home + '/previews/hero.webp');
  }
  const b = await chromium.launch({args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
  const p = await b.newPage({viewport: {width: 1280, height: 900}}); p.on('pageerror', e => { console.error(e.message); process.exitCode = 1; });
  await p.addInitScript(() => { window.REC = 1; }); await p.goto(process.env.DEMO || 'http://127.0.0.1:8126/index.html'); await p.waitForFunction(() => window.ready, null, {timeout: 30000});
  if (what === 'which') console.log(await p.evaluate(() => {
    const out = {}; let car = 0; window.solid = () => { car++; }; big.width = 96; big.height = 36;
    for (const t of document.querySelectorAll('[data-id]')) { const id = t.dataset.id; open_(id); let dash = 0; car = 0; while (N.t < feature.len - 40) { advance(20); if (N.t % 200 < 20) draw(); if (N.clima) dash++; } out[id] = [car ? '3D car' : '', dash ? 'dash' : ''].filter(Boolean).join(' + '); }
    return out;
  }));
  if (what === 'og') {
    const old = 'data:image/jpeg;base64,' + fs.readFileSync(home + '/site/og.jpg').toString('base64');
    const d = await p.evaluate(async old => {
      const im = new Image; im.src = old; await im.decode(); big.width = 1920; big.height = 720; open_('doors'); while (N.t < feature.still) { advance(20); if (N.t % 100 < 20) draw(); } draw();
      const c = document.createElement('canvas'); c.width = 1200; c.height = 630; const g = c.getContext('2d'); g.imageSmoothingQuality = 'high'; g.drawImage(im, 0, 0);
      g.beginPath(); g.roundRect(40, 105, 1120, 420, 22); g.clip(); g.drawImage(big, 40, 105, 1120, 420); return c.toDataURL('image/png');
    }, old);
    const f = path.join(fresh(T + '/og'), 'og.png'); fs.writeFileSync(f, Buffer.from(d.split(',')[1], 'base64')); ff('-i', f, '-q:v', '2', home + '/site/og.jpg');
  }
  for (const id of ['preview', 'thumb'].includes(what) ? list.split(',') : []) {
    if (what === 'preview') {
      const dir = fresh(`${T}/${id}`), [len, still] = await p.evaluate(([id, cuts]) => { big.width = 960; big.height = 360; open_(cuts ? 'drive' : id); if (cuts) feature.cuts = cuts; return [feature.len, feature.still]; }, [id, STEPS[id.slice(6)]]), cuts = await p.evaluate(() => feature.cuts || null), n = cuts ? cuts.reduce((s, [a, b]) => s + Math.round((b - a) / 120), 0) : Math.floor(Math.min(len, 14500) / 100);
      for (let i = 0; i < n; i += 10) save(dir, i, await p.evaluate(k => { const o = []; for (let q = 0; q < k; q++) { if (feature.cuts) while (!feature.cuts.some(([a, b]) => N.t >= a && N.t < b)) { advance(20); if (N.t % 400 < 20 && feature.cuts.some(([a]) => a > N.t && a - N.t < 1500)) draw(); } for (let j = 0; j < 2; j++) { advance(20); advance(20); advance(20); draw(); } o.push(big.toDataURL('image/jpeg', .9)); } return o; }, Math.min(10, n - i)));
      const r = fresh(`${T}/r-${id}`), a = cuts ? 0 : Math.max(0, Math.min(n - 1, Math.floor(still / 100) - 6));     // starts at the key moment: that is what a still shows
      for (let i = 0; i < n; i++) fs.copyFileSync(`${dir}/${name((a + i) % n)}`, `${r}/${name(i)}`);
      webp(r, 10, 'fps=8,scale=640:240:flags=lanczos', 50, `${home}/previews/${id}.webp`);
    } else {
      const dir = fresh(`${T}/t-${id}`), n = 28, step = 140, still = await p.evaluate(id => {
        big.width = 1440; big.height = 540; open_(id); window.tc = document.createElement('canvas'); tc.width = 480; tc.height = 270;
        window.shot = () => { const [x, y, w] = feature.crop, k = big.width / 1920, g = tc.getContext('2d'); g.imageSmoothingQuality = 'high'; draw(); g.drawImage(big, x * k, y * k, w * k, w * 9 / 16 * k, 0, 0, 480, 270); return tc.toDataURL('image/jpeg', .9); };
        return feature.still; }, id);
      await p.evaluate(t => { while (N.t < t) { advance(20); if (N.t > t - 1500 && N.t % 100 < 20) draw(); } }, Math.max(0, still - n * step * .6));
      for (let i = 0; i < n; i += 7) save(dir, i, await p.evaluate(step => { const o = []; for (let q = 0; q < 7; q++) { for (let z = 0; z < step / 20; z++) advance(20); o.push(shot()); } return o; }, step));
      fs.copyFileSync(`${dir}/${name(Math.round(n * .6))}`, `${home}/site/thumb/${id}.jpg`); webp(dir, 7, '', 52, `${home}/site/thumb/${id}.webp`);
    }
    console.log(what, id);
  }
  await b.close();
})();
