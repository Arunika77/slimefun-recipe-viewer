// [web-rilis] Tombol unduh dan changelog mengikuti rilis terbaru di GitHub.
// Kalau GitHub tidak terjangkau, tautan yang sudah tertulis di halaman tetap dipakai.
(async function () {
  const REPO = 'Arunika77/slimefun-recipe-viewer';
  const AWAL = 'https://github.com/' + REPO + '/releases/download/';
  const SIMPAN = 'sfrv-rilis-2';
  const TOTAL = 'sfrv-unduhan';

  async function ambil() {
    try {
      const s = JSON.parse(localStorage.getItem(SIMPAN));
      if (s && Date.now() - s.waktu < 600000) return s.data;
    } catch (e) { /* tidak ada simpanan */ }
    // GitHub memberi paling banyak 100 rilis per halaman
    const semua = [];
    for (let hal = 1; ; hal++) {
      const r = await fetch('https://api.github.com/repos/' + REPO + '/releases?per_page=100&page=' + hal);
      if (!r.ok) throw new Error('GitHub ' + r.status);
      const isi = await r.json();
      semua.push(...isi);
      if (isi.length < 100) break;
    }
    const data = semua.filter(x => !x.draft && !x.prerelease).map(x => {
      const [versi, mc] = x.tag_name.replace(/^v/, '').split('+');
      const jar = x.assets.find(a => a.name.endsWith('.jar') && a.browser_download_url.startsWith(AWAL));
      return { versi, mc: mc || '26.2', jar: jar && jar.browser_download_url, unduhan: jar ? jar.download_count : 0, tanggal: x.published_at, isi: x.body || '' };
    }).filter(x => x.jar && /^\d+(\.\d+)*$/.test(x.versi));
    try { localStorage.setItem(SIMPAN, JSON.stringify({ waktu: Date.now(), data })); } catch (e) { /* penuh */ }
    return data;
  }

  function banding(a, b) {
    const x = a.split('.').map(Number), y = b.split('.').map(Number);
    for (let i = 0; i < Math.max(x.length, y.length); i++) {
      if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) - (y[i] || 0);
    }
    return 0;
  }

  function el(nama, teks, kelas) {
    const e = document.createElement(nama);
    if (teks) e.textContent = teks;
    if (kelas) e.className = kelas;
    return e;
  }

  // Markdown sederhana jadi elemen lewat textContent, tanpa HTML mentah.
  function sebaris(induk, teks) {
    teks.replace(/\[([^\]]+)\]\([^)]*\)/g, '$1').split(/(\*\*[^*]+\*\*|`[^`]+`)/).forEach(p => {
      if (p.startsWith('**')) induk.append(el('strong', p.slice(2, -2).replace(/`/g, '')));
      else if (p.startsWith('`')) induk.append(el('code', p.slice(1, -1)));
      else induk.append(p);
    });
    return induk;
  }
  function tulis(induk, md) {
    let ul = null;
    md.split(/\r?\n/).forEach(b => {
      b = b.trim();
      if (!b || b.startsWith('## ') || /^\|[\s:|-]+\|$/.test(b) || b.startsWith('- Official ')) return;
      if (b.startsWith('### ')) { ul = null; induk.append(el('h3', b.slice(4))); return; }
      const sel = b.startsWith('|') ? b.split('|').map(s => s.trim()).filter(Boolean).join(': ') : null;
      if (sel || /^[-*] /.test(b)) {
        if (!ul) { ul = el('ul'); induk.append(ul); }
        ul.append(sebaris(el('li'), sel || b.slice(2)));
      } else { ul = null; induk.append(sebaris(el('p'), b)); }
    });
  }

  // [web-unduhan] Jumlah unduhan semua versi menurut GitHub. GitHub membatasi 60 permintaan per jam per jaringan, jadi kalau
  // ditolak dipakai angka terakhir yang tersimpan di browser ini, atau angka yang tertulis di halaman.
  function tampilUnduhan(total) {
    document.querySelectorAll('[data-unduhan]').forEach(e => {
      const n = Math.max(total, Number(e.textContent.replace(/\D/g, '')));
      e.textContent = n.toLocaleString(e.closest('[lang]').lang === 'en' ? 'en-GB' : 'id-ID');
    });
  }

  let data;
  try { data = await ambil(); } catch (e) {
    try { tampilUnduhan(Number(localStorage.getItem(TOTAL)) || 0); } catch (e2) { /* tidak ada simpanan */ }
    return;
  }

  document.querySelectorAll('a[data-mc]').forEach(a => {
    const cocok = data.filter(x => x.mc === a.dataset.mc).sort((p, q) => banding(q.versi, p.versi))[0];
    if (!cocok) return;
    a.href = cocok.jar;
    const v = a.querySelector('[data-versi]');
    if (v) v.textContent = cocok.versi;
  });

  // [web-terakhir] "Terakhir diperbarui" memakai tanggal rilis terbaru, ditambah "hari ini" atau "3 hari yang lalu".
  const akhir = data.reduce((p, q) => (!p || q.tanggal > p.tanggal ? q : p), null);
  if (akhir) {
    const tgl = new Date(akhir.tanggal);
    const awalHari = d => new Date(d.getFullYear(), d.getMonth(), d.getDate());
    const hari = Math.min(0, Math.round((awalHari(tgl) - awalHari(new Date())) / 86400000));
    document.querySelectorAll('[data-terakhir]').forEach(e => {
      const b = e.closest('[lang]').lang === 'en' ? 'en-GB' : 'id-ID';
      const lalu = hari > -30 ? ' (' + new Intl.RelativeTimeFormat(b, { numeric: 'auto' }).format(hari, 'day') + ')' : '';
      e.textContent = tgl.toLocaleDateString(b, { day: 'numeric', month: 'long', year: 'numeric' }) + lalu;
    });
    document.querySelectorAll('[data-terakhir-versi]').forEach(e => { e.textContent = akhir.versi; });
  }

  const total = data.reduce((n, x) => n + x.unduhan, 0);
  tampilUnduhan(total);
  try { localStorage.setItem(TOTAL, total); } catch (e) { /* penuh */ }

  const wadah = document.getElementById('rilis-baru');
  if (!wadah) return;
  const tertulis = [...document.querySelectorAll('[data-rilis]')].map(s => s.dataset.rilis);
  const terakhir = tertulis.sort(banding).pop();
  const baru = [...new Set(data.map(x => x.versi))].filter(v => banding(v, terakhir) > 0).sort((a, b) => banding(b, a));
  baru.forEach(v => {
    const semua = data.filter(x => x.versi === v);
    const s = el('section', '', 'rilis');
    const atas = el('div', '', 'rilis-atas');
    atas.append(el('h2', v), el('p', new Date(semua[0].tanggal).toLocaleDateString(document.documentElement.lang, { day: 'numeric', month: 'long', year: 'numeric' })));
    const isi = el('div');
    isi.lang = 'en-US';
    tulis(isi, (semua.find(x => x.mc === '26.2') || semua[0]).isi);
    const deret = el('p', '', 'deret');
    semua.forEach(x => { const a = el('a', 'Download ' + x.mc, 'tombol mini'); a.href = x.jar; deret.append(a, ' '); });
    isi.append(deret);
    s.append(atas, isi);
    wadah.append(s);
  });
})();
