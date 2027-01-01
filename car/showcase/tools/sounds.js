// Writes the sounds of the StradaOS app from the demo's own (site/sound.js), so both play the same ones. Needs Playwright:
//   node tools/sounds.js            app/src/main/assets/sound/*.wav, mono, 24 kHz
// The noise is seeded, so the same sound.js gives the same files, give or take one bit. The app sets the side of each door, and the loudness, when it plays.
const {chromium} = require('playwright'), fs = require('fs'), path = require('path');
const site = path.join(__dirname, '../site'), to = path.join(__dirname, '../../../app/src/main/assets/sound'), RATE = 24000, LOUD = .8;
// name in the app: what to play, as in `once` of sound.js. Doors: 0 a door, 4 the trunk or the hood
const LIST = {
  door_open: 'opens(t,0)', door_close: 'shuts(t,0)', trunk_open: 'opens(t,4)', trunk_close: 'shuts(t,4)',
  unlock: 'unlock(t,1)', welcome: 'start(t)', tap: 'tap(t)',
  door_warn: 'warn(t)', door_alarm: 'alarm(t)', closed: 'closed(t)',
  summary: 'sum(t)', turn_ahead: 'ahead(t)', turn_now: 'turn(t)',
};
const wav = pcm => {
  const b = Buffer.alloc(44 + pcm.length * 2);
  b.write('RIFF', 0); b.writeUInt32LE(36 + pcm.length * 2, 4); b.write('WAVEfmt ', 8); b.writeUInt32LE(16, 16); b.writeUInt16LE(1, 20); b.writeUInt16LE(1, 22);
  b.writeUInt32LE(RATE, 24); b.writeUInt32LE(RATE * 2, 28); b.writeUInt16LE(2, 32); b.writeUInt16LE(16, 34); b.write('data', 36); b.writeUInt32LE(pcm.length * 2, 40);
  pcm.forEach((v, i) => b.writeInt16LE(Math.round(Math.max(-1, Math.min(1, v)) * 32767), 44 + i * 2));
  return b;
};
(async () => {
  const br = await chromium.launch(), pg = await br.newPage();
  await pg.addScriptTag({content: 'var N={},S={},ui={},cl=(v,a,b)=>Math.max(a,Math.min(b,v));' + fs.readFileSync(path.join(site, 'sound.js'), 'utf8') + ';window.carSound=carSound'});
  fs.mkdirSync(to, {recursive: true});
  for (const [name, call] of Object.entries(LIST)) {
    const all = await pg.evaluate(async ([call, rate]) => {
      let k = 7; Math.random = () => (k = (k * 16807) % 2147483647) / 2147483647;
      const ctx = new OfflineAudioContext(1, rate * 4, rate), car = carSound(ctx);
      car.out.gain.value = .9;                       // as in the demo; frame() never runs, so the road and the fan stay silent
      new Function('o', 't', `o.${call}`)(car.once, .05);
      return Array.from((await ctx.startRendering()).getChannelData(0));
    }, [call, RATE]);
    const peak = all.reduce((m, v) => Math.max(m, Math.abs(v)), 0), a = all.findIndex(v => Math.abs(v) > peak * .002), b = all.findLastIndex(v => Math.abs(v) > peak * .004);
    const cut = all.slice(Math.max(0, a - 24), b + 1), fade = Math.min(480, cut.length >> 2);
    for (let i = 0; i < fade; i++) cut[cut.length - 1 - i] *= i / fade;
    fs.writeFileSync(path.join(to, name + '.wav'), wav(cut.map(v => v / peak * LOUD)));
    console.log(name.padEnd(12), (cut.length / RATE).toFixed(2) + ' s', 'peak in the demo', peak.toFixed(3));
  }
  await br.close();
})();
