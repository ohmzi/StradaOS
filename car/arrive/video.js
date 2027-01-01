// A film of an arrival, in shares so that several can run at once: node video.js <scene> <width> <height> <frames a second> <folder> <this share> <shares> [seconds]
// then: ffmpeg -framerate <fps> -i <folder>/%04d.jpg -i <sound.wav> -c:v libx264 -pix_fmt yuv420p -c:a aac <out.mp4>
const fs = require('fs'), {open, over} = require('./shot.js');
(async () => {
  const [scene, w, h, fps, dir, share, shares, secs] = process.argv.slice(2), {p, done} = await open(scene, +w, +h); await over(p); if (process.env.STAY) await p.evaluate(() => { window.stay = 1 }); const n = Math.round(+(secs || 11)*fps), a = Math.floor(n*share/shares), b = Math.floor(n*(+share + 1)/shares); fs.mkdirSync(dir, {recursive: true});
  await p.evaluate(([w, h]) => { window.o = document.createElement('canvas'); o.width = w; o.height = h; window.g = o.getContext('2d') }, [+w, +h]);
  for (let i = a; i < b; i++) { const u = await p.evaluate(t => { screen_(g, t, 0, 0); return o.toDataURL('image/jpeg', .92) }, i/fps); fs.writeFileSync(`${dir}/${String(i).padStart(4, '0')}.jpg`, Buffer.from(u.split(',')[1], 'base64')) }
  await done();
})();
