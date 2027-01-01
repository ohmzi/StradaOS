// Stills of both cars for Settings (app/src/main/assets/car/pics): six colours each, plain and with the Honda emblem.
// Run again after any change to the cars:  node car/car3d/portraits.js [sedan|suv]
// Needs Playwright with Chromium. Uses the app's own mesh, drawings and shaders, so nothing else is read.
const { chromium } = require('playwright'), http = require('http'), fs = require('fs'), path = require('path');
const root = path.join(__dirname, '../..'), cars = path.join(root, 'app/src/main/assets/car'), out = path.join(cars, 'pics');
// the same numbers as CAR_RGB in Main.java: grey, white, black, silver, red, blue
const RGB = eval(fs.readFileSync(path.join(root, 'app/src/main/java/com/stradaos/launcher/Main.java'), 'utf8').match(/CAR_RGB = (\{\{.*?\}\});/)[1].replace(/\{/g, '[').replace(/\}/g, ']').replace(/f/g, ''));
const W = 690, H = 430;   // CAR_PIC in Main.java

const server = http.createServer((q, r) => {
  let u = q.url.split('?')[0], badge = u.startsWith('/honda/');
  u = u.replace(/^\/(honda|plain)/, '');
  if (u === '/page') { r.setHeader('content-type', 'text/html'); return r.end('<!doctype html><meta charset=utf-8><script src=/plain/view.js></script>'); }
  if (badge) u = u.replace(/(paint|trim)\.png$/, '$1-honda.png');
  const f = u === '/view.js' ? path.join(__dirname, 'view.js') : path.join(cars, path.normalize(u));
  fs.readFile(f, (e, b) => { r.statusCode = e ? 404 : 200; r.end(e ? '' : b); });
}).listen(0, '127.0.0.1', async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const p = await b.newPage(), at = 'http://127.0.0.1:' + server.address().port;
  p.on('console', m => console.log(m.text()));
  await p.goto(at + '/page');
  fs.mkdirSync(out, { recursive: true });
  for (const body of ['sedan', 'suv']) if (!process.argv[2] || process.argv[2] === body) for (const mark of ['plain', 'honda']) {
    const pics = await p.evaluate(async ([body, mark, RGB, W, H]) => {
      const c = document.createElement('canvas'); c.width = 2080; c.height = 1120;
      const draw = await car(c, '/' + mark + '/', body === 'suv' ? 'suv/' : ''), D = Math.PI / 180;
      return RGB.map(col => {
        draw({ yaw: 38 * D, pitch: 13 * D, zoom: 7, tz: body === 'suv' ? .78 : .66, light: 0, night: 0, col });
        const o = document.createElement('canvas'); o.width = W; o.height = H;
        const g = o.getContext('2d'); g.imageSmoothingQuality = 'high'; g.drawImage(c, 280, 200, W * 2, H * 2, 0, 0, W, H);
        return o.toDataURL('image/webp', .86);
      });
    }, [body, mark, RGB, W, H]);
    pics.forEach((d, i) => fs.writeFileSync(path.join(out, body + '-' + i + (mark === 'honda' ? '-honda' : '') + '.webp'), Buffer.from(d.split(',')[1], 'base64')));
    console.log(body, mark, pics.length);
  }
  await b.close(); server.close();
});
