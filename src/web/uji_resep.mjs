// [web-uji-resep] Memeriksa halaman resep.
//   node src/web/uji_resep.mjs data                    data ringkas dicocokkan slot demi slot dengan recipes.json
//   node src/web/uji_resep.mjs mod <rekaman.tsv>       hitungan bahan dicocokkan dengan CraftPlanner di mod
//   node src/web/uji_resep.mjs foto <folder>           halaman dibuka di Chrome headless (desktop dan HP) lalu dicoba
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { extname, join, resolve } from 'node:path';
import '../../docs/web/resep-inti.js';

const AKAR = resolve(import.meta.dirname, '../..'), DOCS = join(AKAR, 'docs');
const [mode, sasaran] = process.argv.slice(2);
let gagal = 0;
const cek = (nama, benar, ket = '') => { if (!benar) gagal++; console.log(benar ? 'LULUS' : 'GAGAL', nama, ket); };
const X = globalThis.IntiResep(JSON.parse(readFileSync(join(DOCS, 'web/resep-data.json'), 'utf8')));

if (mode === 'data') {
  const d = JSON.parse(readFileSync(join(AKAR, 'src/main/resources/assets/slimefunrecipeviewer/recipes.json'), 'utf8'));
  const beda = [];
  const slot = s => s ? `${s.id}*${s.count}*${s.note || ''}*${s.name}` : '-';
  const punyaku = s => s ? `${X.item[s.i].kunci}*${s.n}*${s.ket || ''}*${s.nama || X.item[s.i].nama}` : '-';
  cek('jumlah resep', d.recipes.length === X.resep.length, String(X.resep.length));
  d.recipes.forEach((r, j) => {
    const p = X.resep[j], g = Array.from({ length: r.grid.length }, (_, i) => punyaku(p.isi[i]));
    if (r.grid.map(slot).join() !== g.join() || slot(r.output) !== punyaku(p.hasil) || r.section !== p.bagian || r.shape_mode !== p.bentuk
      || r.recipe_type !== X.data.tipe[p.tipe][0] || (r.meta_note || '') !== p.ket) beda.push(j + ' ' + r.id);
    for (const s of [...r.grid, r.output]) if (s?.tag_items && s.tag_items.join() !== X.anggota(X.nomor.get(s.id)).map(i => X.item[i].kunci).join()) beda.push('tag ' + s.id);
  });
  cek('isi semua resep sama', !beda.length, beda.slice(0, 5).join(' | '));
  const salah = Object.values(d.items).filter(i => { const x = X.item[X.nomor.get(i.key)]; return x.nama !== i.name || x.ket !== i.lore.map(l => l.text).join('\n').replace(/^\n+|\n+$/g, ''); });
  cek('nama dan keterangan item sama', !salah.length, String(salah.length));
  for (const [q, harap] of [['steel ingot', 'STEEL_INGOT'], ['smeltery', 'SMELTERY'], ['electric motor', 'ELECTRIC_MOTOR'], ['REINFORCED_ALLOY_INGOT', 'REINFORCED_ALLOY_INGOT']]) cek('cari ' + q, X.cari(q, null)[0]?.kunci === harap, X.cari(q, null).slice(0, 3).map(x => x.kunci).join());
} else if (mode === 'mod') {
  let n = 0, k = 0;
  const beda = [], kunci = [];
  for (const b of readFileSync(sasaran, 'utf8').trimEnd().split('\n')) {
    const [j, key, a, c, u] = b.split('\t'), i = X.nomor.get(key);
    if (j === 'K') {
      k++; kunci.push(key);
      if (X.item[i].nama !== a || X.hasil[i].length !== +c || X.guna[i].length !== +u) beda.push(`${key}: ${X.item[i].nama}/${X.hasil[i].length}/${X.guna[i].length} lawan ${a}/${c}/${u}`);
    } else {
      n++;
      const h = X.hitung(i, +a);
      const s = h.bahan.map(x => [X.item[x.i].kunci, x.n]).sort((p, q) => p[0] < q[0] ? -1 : 1).map(([p, q]) => `${p}=${q} `).join('') + '|' + h.langkah.map(l => ` ${X.item[l.i].kunci}=${l.kali}/${l.jadi}@${X.data.tipe[l.resep.tipe][0]}`).join('');
      if (s !== c) beda.push(`${key} x${a}\n   web ${s.slice(0, 300)}\n   mod ${c.slice(0, 300)}`);
    }
  }
  cek('daftar item sama dan urut sama', kunci.join() === X.katalog.map(x => x.kunci).join(), `${k} lawan ${X.katalog.length}`);
  cek(`${n} rencana sama dengan mod`, !beda.length, `${beda.length} beda\n${beda.slice(0, 6).join('\n')}`);
} else if (mode === 'foto') {
  mkdirSync(sasaran, { recursive: true });
  const JENIS = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.png': 'image/png', '.webp': 'image/webp', '.json': 'application/json' };
  let rusak = false;
  const server = createServer((q, r) => {
    try { const p = join(DOCS, new URL(q.url, 'http://x').pathname); if (rusak && p.endsWith('.json')) throw 0; r.writeHead(200, { 'content-type': JENIS[extname(p)] || 'text/plain' }).end(readFileSync(p)); } catch { r.writeHead(404).end(); }
  }).listen(0, '127.0.0.1');
  await new Promise(r => server.once('listening', r));
  const dasar = `http://127.0.0.1:${server.address().port}/`;
  const profil = mkdtempSync(join(tmpdir(), 'resep-'));
  const chrome = spawn('C:/Program Files/Google/Chrome/Application/chrome.exe', ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${profil}`, '--no-first-run', '--hide-scrollbars', 'about:blank'], { stdio: ['ignore', 'ignore', 'pipe'] });
  const ws = await new Promise((ok, no) => { let s = ''; chrome.stderr.on('data', d => { s += d; const m = s.match(/ws:\/\/\S+/); if (m) ok(m[0]); }); setTimeout(() => no(new Error('Chrome tidak menyala')), 20000).unref(); });
  const soket = new WebSocket(ws);
  await new Promise(r => { soket.onopen = r; });
  let no = 0;
  const tunggu = new Map(), galat = [], jeda = ms => new Promise(r => setTimeout(r, ms));
  soket.onmessage = e => {
    const m = JSON.parse(e.data);
    if (m.id) { const t = tunggu.get(m.id); tunggu.delete(m.id); m.error ? t[1](new Error(m.error.message)) : t[0](m.result); }
    if (m.method === 'Runtime.exceptionThrown') galat.push(m.params.exceptionDetails.exception?.description || m.params.exceptionDetails.text);
  };
  const kirim = (method, params = {}, sessionId) => new Promise((ok, tidak) => { tunggu.set(++no, [ok, tidak]); soket.send(JSON.stringify({ id: no, method, params, sessionId })); });
  async function buka(lebar, tinggi, hp, alamat = 'resep.html') {
    const { targetId } = await kirim('Target.createTarget', { url: 'about:blank', browserContextId: (await kirim('Target.createBrowserContext')).browserContextId });
    const { sessionId } = await kirim('Target.attachToTarget', { targetId, flatten: true });
    const k = (m, p) => kirim(m, p, sessionId);
    const js = async t => { const r = await k('Runtime.evaluate', { expression: t, awaitPromise: true, returnByValue: true }); if (r.exceptionDetails) throw new Error(t + ' => ' + r.exceptionDetails.exception?.description); return r.result.value; };
    const sampai = async t => { for (let i = 0; i < 100; i++) { if (await js(t)) return true; await jeda(60); } return false; };
    await k('Page.enable'); await k('Runtime.enable');
    await k('Emulation.setDeviceMetricsOverride', { width: lebar, height: tinggi, deviceScaleFactor: hp ? 2 : 1, mobile: hp });
    await k('Page.addScriptToEvaluateOnNewDocument', { source: `window.lebarUji=${lebar}` });
    await k('Page.navigate', { url: dasar + alamat });
    const foto = async (nama, penuh) => { const r = await k('Page.captureScreenshot', { format: 'jpeg', quality: 85, captureBeyondViewport: !!penuh, ...(penuh ? { clip: { x: 0, y: 0, width: lebar, height: Math.min(2600, await js('document.documentElement.scrollHeight')), scale: 1 } } : {}) }); writeFileSync(join(sasaran, nama), Buffer.from(r.data, 'base64')); };
    return { k, js, sampai, foto };
  }
  const SIAP = "!!document.querySelector('.resep.siap')", LEBAR = 'document.documentElement.scrollWidth<=lebarUji';   // bukan innerWidth: di HP angkanya ikut melebar
  const ketik = q => `(()=>{const c=document.getElementById('cari');c.value=${JSON.stringify(q)};c.dispatchEvent(new Event('input'))})()`;
  const tekan = p => `document.querySelector(${JSON.stringify(p)}).click()`;
  try {
    await Promise.all([[1440, 860, 'desktop', false], [390, 844, 'hp', true], [320, 640, 'hp-kecil', true]].map(async ([l, t, n, hp]) => {
      const h = await buka(l, t, hp);
      cek(`${n} resep dimuat`, await h.sampai(SIAP));
      await h.foto(`${n}-1-awal.jpg`);
      await h.js(ketik('reinforced alloy'));
      cek(`${n} pencarian`, await h.sampai("document.querySelector('.hasil b')?.textContent.startsWith('Reinforced Alloy')"));
      await h.foto(`${n}-2-cari.jpg`);
      await h.js(tekan('.hasil a'));
      cek(`${n} item terbuka`, await h.sampai("document.querySelector('.kartu-resep')&&location.hash==='#REINFORCED_ALLOY_INGOT'"));
      await jeda(150);
      await h.foto(`${n}-3-item.jpg`);
      cek(`${n} item tidak melebar`, await h.js(LEBAR), String(await h.js('document.documentElement.scrollWidth')));
      await h.js(tekan('[data-tab=hitung]'));
      await h.js("(()=>{const j=document.getElementById('jumlah');j.value=16;j.dispatchEvent(new Event('input'))})()");
      cek(`${n} 16 alloy butuh 1.024 coal`, await h.js("[...document.querySelectorAll('.daftar-bahan li')].some(x=>/^Coal/.test(x.querySelector('a').textContent)&&x.textContent.includes('1.024'))"));
      await h.foto(`${n}-4-hitung.jpg`, true);
      cek(`${n} hitungan tidak melebar`, await h.js(LEBAR));
      await h.js('scrollTo(0,1e6)');
      await jeda(150);
      cek(`${n} catatan bawah tidak tertutup`, await h.js("(()=>{const k=document.querySelector('.resep-kaki').getBoundingClientRect();return [.02,.3,.6,.98].every(x=>[.1,.9].every(y=>document.elementFromPoint(k.left+k.width*x,k.top+k.height*y)?.closest('.resep-kaki')))})()"));
      await h.foto(`${n}-4-bawah.jpg`);
      await h.js("document.querySelector('.daftar-bahan input').click()");
      await h.js('location.hash="#IRON_DUST"');
      await h.sampai("document.querySelector('.judul-item h2')?.textContent==='Iron Dust'");
      await h.js(tekan('[data-tab=guna]'));
      await h.foto(`${n}-5-guna.jpg`);
      await h.js('history.back()');
      await h.sampai("document.querySelector('.judul-item h2')?.textContent==='Reinforced Alloy Ingot'");
      await h.js(tekan('[data-tab=hitung]'));
      cek(`${n} tombol kembali dan centang tersimpan`, await h.js("document.querySelector('.daftar-bahan input').checked"));
      for (const [i, k] of X.item.filter(x => X.hasil[x.i].some(r => r.isi.length > 9)).slice(0, 1).map(x => ['6x6', x.kunci]).concat([['altar', 'AIR_RUNE'], ['multiblock', 'SMELTERY'], ['vanilla', 'minecraft:iron_ingot'], ['tag', 'tag:logs']])) {
        await h.js(`location.hash=${JSON.stringify(encodeURIComponent(k))}`);
        cek(`${n} ${i} tampil dan muat`, await h.sampai(`document.querySelector('.judul-item h2')?.textContent===${JSON.stringify(X.item[X.nomor.get(k)].nama)}`) && await h.js(LEBAR));
        await h.foto(`${n}-6-${i}.jpg`);
      }
      await h.js('location.hash=""');
      cek(`${n} kembali ke daftar`, await h.sampai("!document.querySelector('.resep.buka')&&document.querySelector('.hasil').getClientRects().length>0"));
      await h.js(ketik('qqxqq'));
      cek(`${n} tidak ketemu diberi tahu`, await h.sampai("/Tidak ada item/.test(document.querySelector('.jumlah-hasil').textContent)"));
      await h.js(tekan('[data-pilih=en]'));
      await jeda(100);
      cek(`${n} bahasa Inggris`, await h.js("document.getElementById('cari').placeholder.startsWith('Example')"));
      const w = await buka(l, t, hp, 'index.html');
      await jeda(1200);
      cek(`${n} beranda tidak melebar`, await w.js(LEBAR), String(await w.js('document.documentElement.scrollWidth')));
      await w.foto(`${n}-7-beranda.jpg`);
    }));
    const l = await buka(390, 844, true, 'resep.html#%E0%A4%A');
    cek('alamat rusak tetap membuka daftar', await l.sampai(SIAP) && !await l.js("document.querySelector('.resep.buka')"));
    const b = await buka(390, 844, true, 'resep.html#SMELTERY');
    cek('tautan langsung ke item', await b.sampai(SIAP) && await b.js("document.title.startsWith('Smeltery')"));
    rusak = true;
    const r = await buka(390, 844, true);
    cek('gagal memuat memberi tombol coba lagi', await r.sampai("!!document.querySelector('.jumlah-hasil button')"));
    rusak = false;
    await r.js(tekan('.jumlah-hasil button'));
    cek('coba lagi berhasil', await r.sampai(SIAP));
    cek('tanpa galat JavaScript', !galat.length, galat.join(' | '));
  } finally {
    await kirim('Browser.close').catch(() => {});
    server.close();
    await jeda(500);
    try { rmSync(profil, { recursive: true, force: true }); } catch { /* masih dipegang Chrome, biarkan */ }
  }
} else throw new Error('mode: data | mod | foto');
console.log(gagal ? `${gagal} GAGAL` : 'SEMUA LULUS');
process.exit(gagal ? 1 : 0);
