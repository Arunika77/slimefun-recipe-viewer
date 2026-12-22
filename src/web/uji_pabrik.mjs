// [web-uji] Memotret dan menguji adegan pabrik di halaman depan lewat Chrome headless, tanpa pustaka.
//   node src/web/uji_pabrik.mjs <folder foto>            foto semua perhentian (desktop dan HP) + pemeriksaan
//   node src/web/uji_pabrik.mjs <folder foto> laju       ukur bingkai per detik, satu halaman saja
//   node src/web/uji_pabrik.mjs <folder foto> poster     tulis ulang docs/web/pabrik.webp (gambar diam cadangan)
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { extname, join, resolve } from 'node:path';

const DOCS = resolve(import.meta.dirname, '../../docs');
const [keluar, mode] = process.argv.slice(2);
mkdirSync(keluar, { recursive: true });
const JENIS = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.webp': 'image/webp', '.jpg': 'image/jpeg' };
const server = createServer((q, r) => {
  try { const p = join(DOCS, new URL(q.url, 'http://x').pathname); const d = readFileSync(p); r.writeHead(200, { 'content-type': JENIS[extname(p)] || 'text/plain' }).end(d); } catch { r.writeHead(404).end(); }
}).listen(0, '127.0.0.1');
await new Promise(r => server.once('listening', r));
const alamat = `http://127.0.0.1:${server.address().port}/index.html`;
const profil = mkdtempSync(join(tmpdir(), 'pabrik-'));
const chrome = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe', ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profil}`, '--no-first-run', '--hide-scrollbars', 'about:blank'], { stdio: ['ignore', 'ignore', 'pipe'] });
const ws = await new Promise((ok, gagal) => {
  let s = '';
  chrome.stderr.on('data', d => { s += d; const m = s.match(/ws:\/\/\S+/); if (m) ok(m[0]); });
  setTimeout(() => gagal(new Error('Chrome tidak menyala')), 20000).unref();
});
const soket = new WebSocket(ws);
await new Promise(r => { soket.onopen = r; });
let no = 0;
const tunggu = new Map(), galat = [];
soket.onmessage = e => {
  const m = JSON.parse(e.data);
  if (m.id) { const t = tunggu.get(m.id); tunggu.delete(m.id); m.error ? t[1](new Error(m.error.message)) : t[0](m.result); }
  if (m.method === 'Runtime.exceptionThrown') galat.push(m.params.exceptionDetails.exception?.description || m.params.exceptionDetails.text);
  if (m.method === 'Runtime.consoleAPICalled' && m.params.type === 'error') galat.push(m.params.args.map(a => a.value || a.description).join(' '));
};
const kirim = (method, params = {}, sessionId) => new Promise((ok, no2) => { tunggu.set(++no, [ok, no2]); soket.send(JSON.stringify({ id: no, method, params, sessionId })); });
const jeda = ms => new Promise(r => setTimeout(r, ms));
let gagal = 0;
const cek = (nama, benar, ket = '') => { if (!benar) gagal++; console.log(benar ? 'LULUS' : 'GAGAL', nama, ket); };

async function buka(lebar, tinggi, { tenang = false, hp = false, bahasa, tanpaGl = false } = {}) {
  const { browserContextId } = await kirim('Target.createBrowserContext');
  const { targetId } = await kirim('Target.createTarget', { url: 'about:blank', browserContextId });
  const { sessionId } = await kirim('Target.attachToTarget', { targetId, flatten: true });
  const k = (m, p) => kirim(m, p, sessionId);
  const js = async t => { const r = await k('Runtime.evaluate', { expression: t, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description); return r.result.value; };
  await k('Page.enable'); await k('Runtime.enable');
  await k('Emulation.setDeviceMetricsOverride', { width: lebar, height: tinggi, deviceScaleFactor: hp ? 2 : 1, mobile: hp });
  if (tenang) await k('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] });
  if (tanpaGl) await k('Page.addScriptToEvaluateOnNewDocument', { source: "const a=HTMLCanvasElement.prototype.getContext;HTMLCanvasElement.prototype.getContext=function(j,...x){return j==='webgl2'?null:a.call(this,j,...x)}" });
  await k('Page.navigate', { url: alamat });
  for (let i = 0; i < 80 && !(await js("document.readyState==='complete'")); i++) await jeda(100);
  if (!tanpaGl) for (let i = 0; i < 100 && !(await js("!!document.querySelector('.hidup')")); i++) await jeda(100);
  if (bahasa) await js(`document.querySelector('[data-pilih=${bahasa}]').click()`);
  const foto = async (nama, format = 'jpeg') => { const r = await k('Page.captureScreenshot', { format, quality: 88 }); writeFileSync(join(keluar, nama), Buffer.from(r.data, 'base64')); };
  return { js, foto, tutup: () => kirim('Target.closeTarget', { targetId }) };
}
const KE = i => `(async()=>{const h=document.querySelectorAll('[data-henti]')[${i}];scrollTo(0,h.getBoundingClientRect().top+scrollY);await new Promise(r=>setTimeout(r,1600));return JSON.stringify(document.getElementById('pabrik').pabrikUji.info())})()`;

try {
  if (mode === 'poster') {
    const h = await buka(1600, 900);
    await h.js("document.querySelectorAll('.atas,.jalur,.label,.jeda').forEach(e=>e.style.display='none');document.getElementById('pabrik').pabrikUji.foto(0,10)");
    await h.foto('poster.png', 'png');
  } else if (mode === 'laju') {
    const h = await buka(1440, 810);
    const ukur = "new Promise(r=>{const a=[];let l=0;const f=t=>{if(l)a.push(t-l);l=t;a.length<150?requestAnimationFrame(f):r(JSON.stringify({fps:Math.round(150000/a.reduce((x,y)=>x+y)),terlambat:a.filter(x=>x>34).length,skala:document.getElementById('pabrik').pabrikUji.info().skala}))};requestAnimationFrame(f)})";
    console.log('pembuka', await h.js(ukur));
    console.log('diam di pembuka', await h.js(ukur));
    console.log('sambil menggulir', await h.js(`(()=>{let y=0;const g=setInterval(()=>scrollTo(0,y+=40),16);return ${ukur}.then(x=>(clearInterval(g),x))})()`));
  } else {
    await Promise.all([[1440, 810, 'desktop', {}], [390, 844, 'hp', { hp: true, bahasa: 'en' }]].map(async ([l, t, nama, o]) => {
      const h = await buka(l, t, o);
      await h.foto(`${nama}-pembuka.jpg`);
      await jeda(5000);
      const n = await h.js("document.querySelectorAll('[data-henti]').length");
      for (let i = 0; i < n; i++) {
        const s = JSON.parse(await h.js(KE(i)));
        cek(`${nama} perhentian ${i}`, Math.abs(s.kini - i) < .06 && s.awal === 0 && s.galat === 0, JSON.stringify(s));
        await h.foto(`${nama}-${i}.jpg`);
      }
      cek(`${nama} tidak melebar ke samping`, await h.js('document.documentElement.scrollWidth<=innerWidth'), String(await h.js('document.documentElement.scrollWidth')));
      await h.js("scrollTo(0,0);document.querySelector('.jeda').click()");
      await jeda(300);
      const g = "document.getElementById('pabrik').pabrikUji.info().waktu";
      cek(`${nama} tombol jeda menghentikan gerak`, await h.js("document.querySelector('.jeda').getAttribute('aria-pressed')") === 'true' && await h.js(g) === (await jeda(500), await h.js(g)));
      await h.tutup();
    }));
    const [t, x] = await Promise.all([buka(1440, 810, { tenang: true }), buka(1440, 810, { tanpaGl: true })]);
    const s = JSON.parse(await t.js(KE(2)));
    cek('gerak dikurangi: langsung di perhentian', s.kini === 2 && s.awal === 0);
    await t.foto('tenang-2.jpg');
    cek('tanpa WebGL halaman tetap tampil', await x.js("!document.querySelector('.hidup')&&document.querySelectorAll('.papan').length===7"));
    await x.foto('tanpa-webgl.jpg');
    cek('tanpa galat JavaScript', galat.length === 0, galat.join(' | '));
  }
} finally {
  await kirim('Browser.close').catch(() => {});
  server.close();
  await jeda(500);
  try { rmSync(profil, { recursive: true, force: true }); } catch { /* masih dipegang Chrome, biarkan */ }
}
console.log(gagal ? `${gagal} GAGAL` : 'SEMUA LULUS');
process.exit(gagal ? 1 : 0);
