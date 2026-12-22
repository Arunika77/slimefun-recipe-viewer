// [web-resep] Halaman resep: daftar item, isi satu item, dan hitungan bahan. Alamat #KUNCI_ITEM bisa dibagikan.
(function () {
  'use strict';
  var R = document.getElementById('resep'), kotak = document.getElementById('cari'), saring = document.getElementById('addon');
  var daftar = R.querySelector('.hasil'), info = R.querySelector('.jumlah-hasil'), isi = R.querySelector('.rincian');
  var X, terbuka = -1, tab = 'buat', tipe = -1, jumlah = 1, tampil = 0, temuan = [], asal = 0;
  var AWAL = ['ELECTRIC_MOTOR', 'REINFORCED_ALLOY_INGOT', 'SMELTERY', 'ENHANCED_CRAFTING_TABLE', 'SOLAR_GENERATOR', 'GRIND_STONE'];

  function el(nama, kelas, isinya) {
    var e = document.createElement(nama);
    if (kelas) e.className = kelas;
    [].concat(isinya === undefined ? [] : isinya).forEach(function (x) { if (x !== null) e.append(x); });
    return e;
  }
  function t(id, en) {
    var f = document.createDocumentFragment();
    [['id', id], ['en', en]].forEach(function (b) { var s = el('span', '', b[1]); s.lang = b[0]; f.append(s); });
    return f;
  }
  function angka(n) { return t(n.toLocaleString('id-ID'), n.toLocaleString('en-US')); }
  function bahasa() { return document.documentElement.dataset.bahasa; }
  function ikon(i, besar) {
    var n = X.item[i].ikon, k = X.data.kolom, e = el('i', 'ikon' + (besar ? ' besar-ikon' : ''));
    e.style.backgroundPosition = 'calc(var(--u) * -' + n % k + ') calc(var(--u) * -' + Math.floor(n / k) + ')';
    e.setAttribute('aria-hidden', 'true');
    return e;
  }
  function alamat(i) { return '#' + encodeURIComponent(X.item[i].kunci); }
  function tautan(i, kelas, isinya) { var a = el('a', kelas, isinya); a.href = alamat(i); return a; }
  function asalItem(x) {
    if (x.addon < 0) return x.addon === -1 ? 'Minecraft' : '';
    return X.data.addon[x.addon][1] + (x.grup >= 0 ? ' · ' + X.data.grup[x.grup] : '');
  }
  function tumpuk(n) {
    if (n < 64) return '';
    var s = Math.floor(n / 64), sisa = n % 64;
    return s.toLocaleString(bahasa() === 'en' ? 'en-US' : 'id-ID') + ' stack' + (sisa ? ' + ' + sisa : '');
  }
  function tombol(isinya, kelas, kerja) { var b = el('button', kelas, isinya); b.type = 'button'; b.addEventListener('click', kerja); return b; }

  /* ---------- daftar ---------- */
  function tambahHasil() {
    var lama = daftar.querySelector('.lagi');
    if (lama) lama.remove();
    var f = document.createDocumentFragment();
    temuan.slice(tampil, tampil + 60).forEach(function (x) {
      var li = el('li', '', tautan(x.i, 'baris', [ikon(x.i), el('span', '', [el('b', '', x.nama), el('small', '', asalItem(x))])]));
      if (x.i === terbuka) li.firstChild.setAttribute('aria-current', 'true');
      f.append(li);
    });
    tampil += 60;
    if (tampil < temuan.length) f.append(el('li', 'lagi', tombol(t('Tampilkan lagi', 'Show more'), 'tombol mini', tambahHasil)));
    daftar.append(f);
  }
  function cariSekarang() {
    var a = saring.value === '' ? null : Number(saring.value);
    temuan = X.cari(kotak.value, a);
    tampil = 0;
    daftar.replaceChildren();
    daftar.scrollTop = 0;
    info.replaceChildren(temuan.length ? el('span', '', [angka(temuan.length), ' item']) : t('Tidak ada item yang cocok. Coba kata yang lebih pendek, dalam bahasa Inggris seperti di game.', 'No matching item. Try a shorter word.'));
    tambahHasil();
  }

  /* ---------- satu item ---------- */
  function petak(s, kecil) {
    if (!s) return el('span', 'petak-resep kosong');
    return tautan(s.i, 'petak-resep', [ikon(s.i), s.n > 1 ? el('b', 'banyak', String(s.n)) : null, el('span', 'nama', s.nama || X.item[s.i].nama), s.ket && !kecil ? el('small', '', s.ket) : null]);
  }
  function kartuResep(r) {
    var T = X.data.tipe[r.tipe][1], grid, n = r.isi.length;
    var berpola = r.bentuk === 'shaped' || r.bentuk === 'altar_ring' || r.bentuk.indexOf('multiblock') === 0;
    var luas = r.bentuk === 'shaped_6x6' || n > 9;
    if (berpola || luas) {
      grid = el('div', 'grid-resep' + (luas ? ' enam' : ''));
      for (var j = 0; j < (luas ? 36 : 9); j++) grid.append(petak(r.isi[j] || null, true));
    } else {
      grid = el('div', 'grid-resep bebas');
      r.isi.forEach(function (s) { if (s) grid.append(petak(s)); });
      if (!grid.firstChild) grid.append(el('p', 'kecil', t('Tidak butuh bahan.', 'Needs no material.')));
    }
    var k = el('article', 'kartu-resep', [el('h3', '', T), el('div', 'alur', [grid, el('span', 'panah', '→'), petak(r.hasil)])]);
    if (luas) {   // petak 6x6 terlalu kecil untuk nama, jadi bahannya ditulis lagi di bawah
      var sama = new Map();
      r.isi.forEach(function (s) { if (s) sama.set(s.i, (sama.get(s.i) || 0) + s.n); });
      k.append(el('ul', 'ringkas', Array.from(sama, function (e) { return el('li', '', [e[1] + '× ', tautan(e[0], '', X.item[e[0]].nama)]); })));
    }
    var ket = r.bentuk === 'altar_ring' ? t('Tengah: katalis di altar. Delapan di tepi: pedestal.', 'Center: catalyst on the altar. Outer eight: pedestals.')
      : r.bentuk.indexOf('multiblock') === 0 ? t('Susun blok seperti gambar ini di dunia.', 'Build this structure in the world.') : null;
    if (ket) k.append(el('p', 'kecil', ket));
    if (r.ket) k.append(el('p', 'kecil', r.ket));
    return k;
  }
  function tabResep(semua, kosong) {
    if (!semua.length) return el('p', 'catatan', kosong);
    var per = new Map(), wadah = el('div');
    semua.forEach(function (r) { per.set(r.tipe, (per.get(r.tipe) || 0) + 1); });
    if (!per.has(tipe)) tipe = -1;
    if (per.size > 1) {
      var pilih = el('select');
      pilih.append(new Option(bahasa() === 'en' ? 'All machines (' + semua.length + ')' : 'Semua mesin (' + semua.length + ')', '-1'));
      Array.from(per).sort(function (a, b) { return b[1] - a[1]; }).forEach(function (e) { pilih.append(new Option(X.data.tipe[e[0]][1] + ' (' + e[1] + ')', String(e[0]))); });
      pilih.value = String(tipe);
      pilih.addEventListener('change', function () { tipe = Number(pilih.value); gambarTab(); });
      wadah.append(el('label', 'pilih-mesin', [t('Mesin', 'Machine'), pilih]));
    }
    var cocok = semua.filter(function (r) { return tipe < 0 || r.tipe === tipe; }), n = 0, isiKartu = el('div', 'kartu-kartu');
    var lagi = tombol(t('Tampilkan lagi', 'Show more'), 'tombol mini', tambah);
    function tambah() {
      cocok.slice(n, n + 12).forEach(function (r) { isiKartu.append(kartuResep(r)); });
      n += 12;
      lagi.hidden = n >= cocok.length;
    }
    tambah();
    wadah.append(isiKartu, lagi);
    return wadah;
  }

  /* ---------- hitungan ---------- */
  function centang(nama, isinya) {
    var kunci = 'sfrv-centang', x = X.item[terbuka].kunci, semua = {};
    try { semua = JSON.parse(localStorage.getItem(kunci)) || {}; } catch (e) { /* mode privat */ }
    var k = el('input');
    k.type = 'checkbox';
    k.checked = (semua[x] || []).indexOf(nama) >= 0;
    k.setAttribute('aria-label', X.item[X.nomor.get(nama.slice(2))].nama);
    k.addEventListener('change', function () {
      try {
        semua = JSON.parse(localStorage.getItem(kunci)) || {};
        var a = (semua[x] || []).filter(function (y) { return y !== nama; });
        if (k.checked) a.push(nama);
        if (a.length) semua[x] = a; else delete semua[x];
        localStorage.setItem(kunci, JSON.stringify(semua));
      } catch (e) { /* mode privat: centang tetap jalan, hanya tidak tersimpan */ }
    });
    return el('li', '', [k, isinya]);
  }
  function tabHitung() {
    var kolom = el('input'), keluaran = el('div');
    kolom.type = 'number'; kolom.min = 1; kolom.max = 99999; kolom.inputMode = 'numeric'; kolom.value = jumlah; kolom.id = 'jumlah';
    function hitung() {
      jumlah = Math.max(1, Math.min(99999, Math.floor(Number(kolom.value)) || 1));
      var h = X.hitung(terbuka, jumlah);
      if (!h.langkah.length) {
        keluaran.replaceChildren(el('p', 'catatan', t('Item ini tidak bisa dihitung otomatis karena didapat langsung, bukan dibuat dari bahan tetap. Lihat tab Cara membuat.',
          'This item cannot be planned because it is gathered, not crafted from fixed materials. See the How to make tab.')));
        return;
      }
      var baris = function (b) {
        var s = tumpuk(b.n);
        return el('span', 'baris-bahan', [tautan(b.i, '', [ikon(b.i), b.nama || X.item[b.i].nama]), el('b', '', [angka(b.n), s ? el('small', '', ' (' + s + ')') : null])]);
      };
      keluaran.replaceChildren(
        el('h3', '', t('Bahan dasar yang dikumpulkan', 'Raw materials to collect')),
        el('ul', 'daftar-bahan', h.bahan.map(function (b) { return centang('b:' + X.item[b.i].kunci, baris(b)); })),
        el('h3', '', t('Urutan membuatnya', 'Crafting order')),
        el('ol', 'daftar-bahan langkah-buat', h.langkah.map(function (l) {
          var lebih = l.jadi - l.butuh;
          return centang('l:' + X.item[l.i].kunci, el('div', '', [
            baris({ i: l.i, n: l.jadi }),
            el('p', 'kecil', [el('b', '', X.data.tipe[l.resep.tipe][1]), ', ', angka(l.kali), '× ', t('proses', 'crafts'), lebih ? el('span', '', [', ', t('sisa ', 'leftover '), angka(lebih)]) : null]),
            el('p', 'kecil', l.isi.map(function (s, j) { return el('span', '', [j ? ', ' : '', angka(s.n), '× ' + s.nama]); }))]));
        })));
    }
    function ubah(d) { return function () { kolom.value = Math.max(1, Math.min(99999, jumlah + d)); hitung(); }; }
    kolom.addEventListener('input', hitung);
    kolom.addEventListener('blur', function () { kolom.value = jumlah; });
    hitung();
    var label = el('label', '', t('Mau buat berapa?', 'How many do you want?'));
    label.htmlFor = 'jumlah';
    var kurang = tombol('−', 'tombol mini', ubah(-1)), tambah = tombol('+', 'tombol mini', ubah(1));
    kurang.setAttribute('aria-label', '-1'); tambah.setAttribute('aria-label', '+1');
    return el('div', '', [el('div', 'berapa', [label, kurang, kolom, tambah, tombol('+64', 'tombol mini', ubah(64))]), keluaran]);
  }

  function gambarTab() {
    var tempat = isi.querySelector('.isi-tab');
    isi.querySelectorAll('.tab-resep button').forEach(function (b) { b.setAttribute('aria-pressed', String(b.dataset.tab === tab)); });
    tempat.replaceChildren(tab === 'hitung' ? tabHitung()
      : tab === 'guna' ? tabResep(X.guna[terbuka], t('Item ini tidak dipakai di resep mana pun.', 'This item is not used in any recipe.'))
        : tabResep(X.hasil[terbuka], t('Tidak ada resep Slimefun untuk ini. Biasanya ini bahan vanilla, atau item yang didapat langsung di game.', 'There is no Slimefun recipe for this. It is usually a vanilla material or an item you find in the game.')));
  }
  function gambarItem() {
    var x = X.item[terbuka], anggota = X.anggota(terbuka);
    var kembali = el('a', 'tombol mini kembali', t('← Daftar item', '← Item list'));
    kembali.href = '#';
    var judul = el('h2', '', x.nama);
    judul.tabIndex = -1;
    var bagian = [kembali, el('div', 'judul-item', [ikon(terbuka, true), el('div', '', [judul, el('p', 'kecil', asalItem(x))])])];
    if (x.ket) bagian.push(el('p', 'ket-item', x.ket));
    if (anggota.length) bagian.push(el('p', '', [t('Boleh pakai salah satu: ', 'Any one of these works: ')].concat(anggota.map(function (i, j) { return el('span', '', [j ? ', ' : '', tautan(i, '', X.item[i].nama)]); }))));
    var pilihan = [['buat', t('Cara membuat', 'How to make'), X.hasil[terbuka].length], ['guna', t('Dipakai untuk', 'Used in'), X.guna[terbuka].length], ['hitung', t('Hitung bahan', 'Materials'), 0]];
    bagian.push(el('div', 'tab-resep', pilihan.map(function (p) {
      var b = tombol([p[1], p[2] ? el('small', '', [' ', angka(p[2])]) : null], '', function () { tab = p[0]; tipe = -1; gambarTab(); });
      b.dataset.tab = p[0];
      return b;
    })), el('div', 'isi-tab'));
    isi.replaceChildren.apply(isi, bagian);
    gambarTab();
  }
  function gambarAwal() {
    isi.replaceChildren(el('h2', '', t('Pilih item dari daftar', 'Pick an item from the list')),
      el('p', '', t('Ketuk item untuk melihat cara membuatnya, dipakai untuk apa, dan semua bahan dasarnya. Coba salah satu ini:', 'Tap an item to see how it is made, what it is used for and every raw material it needs. Try one of these:')),
      el('div', 'deret', AWAL.filter(function (k) { return X.nomor.has(k); }).map(function (k) { return tautan(X.nomor.get(k), 'tombol mini', X.item[X.nomor.get(k)].nama); })));
  }
  function arah() {
    var kunci = '';
    try { kunci = decodeURIComponent(location.hash.slice(1)); } catch (e) { /* alamat rusak: anggap kosong */ }
    var i = X.nomor.has(kunci) ? X.nomor.get(kunci) : -1, sebelum = terbuka;
    if (sebelum < 0) asal = scrollY;
    terbuka = i;
    R.classList.toggle('buka', i >= 0);
    daftar.querySelectorAll('[aria-current]').forEach(function (a) { a.removeAttribute('aria-current'); });
    if (i < 0) {
      document.title = document.title.replace(/^.* \| (?=Slimefun Recipe Viewer)/, R.dataset.judul + ' | ');
      gambarAwal();
      if (sebelum >= 0) scrollTo(0, asal);   // kembali ke tempat terakhir di daftar
      return;
    }
    var a = Array.from(daftar.querySelectorAll('a')).find(function (y) { return y.getAttribute('href') === alamat(i); });
    if (a) a.setAttribute('aria-current', 'true');
    if (sebelum !== i) { tab = 'buat'; tipe = -1; jumlah = 1; }
    gambarItem();
    document.title = X.item[i].nama + ' | Slimefun Recipe Viewer';
    var atas = isi.getBoundingClientRect().top + scrollY - 90;
    if (sebelum !== i && (scrollY > atas || matchMedia('(max-width: 899px)').matches)) scrollTo(0, Math.max(0, atas));
    if (sebelum !== i && sebelum !== -2) isi.querySelector('h2').focus({ preventScroll: true });
  }
  function gantiBahasa() {
    var en = bahasa() === 'en';
    kotak.placeholder = en ? 'Example: steel, solar, smeltery' : 'Contoh: steel, solar, smeltery';
    kotak.setAttribute('aria-label', en ? 'Search items' : 'Cari item');
    saring.setAttribute('aria-label', 'Addon');
    if (X) { saring.options[0].text = en ? 'All addons' : 'Semua addon'; if (terbuka >= 0) gambarTab(); }
  }

  function muat() {
    info.replaceChildren(t('Memuat resep...', 'Loading recipes...'));
    fetch(R.dataset.sumber).then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); }).then(function (d) {
      X = window.IntiResep(d);
      R.style.setProperty('--ikon', 'url(' + new URL(R.dataset.ikon, location.href).href + ')');
      R.style.setProperty('--kolom', d.kolom);
      saring.append(new Option('', ''));
      d.addon.forEach(function (a, i) { if (X.katalog.some(function (x) { return x.addon === i; })) saring.append(new Option(a[1], String(i))); });
      saring.append(new Option('Vanilla', '-1'));
      kotak.disabled = saring.disabled = false;
      var tunda;
      kotak.addEventListener('input', function () { clearTimeout(tunda); tunda = setTimeout(cariSekarang, 90); });
      saring.addEventListener('change', cariSekarang);
      window.addEventListener('hashchange', arah);
      terbuka = -2;
      gantiBahasa();
      cariSekarang();
      arah();
      R.classList.add('siap');
    }).catch(function (e) {
      console.warn('[web-resep]', e);
      info.replaceChildren(t('Resep gagal dimuat. Periksa internet Anda. ', 'The recipes could not be loaded. Check your connection. '), tombol(t('Coba lagi', 'Try again'), 'tombol mini', muat));
    });
  }
  new MutationObserver(gantiBahasa).observe(document.documentElement, { attributes: true, attributeFilter: ['data-bahasa'] });
  gantiBahasa();
  muat();
})();
