// [web-pabrik] Pabrik multiblock Slimefun di halaman depan: WebGL2 langsung, tanpa pustaka.
// Susunan tiap mesin mengikuti kode sumber Slimefun. Teksturnya dari ubin.png (src/web/ubin.py).
// Kalau WebGL2 tidak ada, gambar diam di CSS tetap tampil dan halaman tetap lengkap.
(function () {
  'use strict';
  const pabrik = document.getElementById('pabrik');
  if (!pabrik) return;
  const kanvas = pabrik.querySelector('canvas');
  const gl = kanvas.getContext('webgl2', { antialias: true, alpha: false, powerPreference: 'high-performance' });
  if (!gl) return;
  const TENANG = matchMedia('(prefers-reduced-motion: reduce)');
  const UBIN = kanvas.dataset.ubin.split(',');
  const L = {};
  UBIN.forEach((n, i) => { L[n] = i; });

  // ---------------------------------------------------------------- [dunia] kisi blok
  const X0 = -18, Y0 = -12, Z0 = -132, NX = 36, NY = 28, NZ = 210;
  const kisi = new Uint8Array(NX * NY * NZ);      // 1 = balok penuh yang menutup cahaya
  const isi = new Map();                          // indeks -> { t: tekstur, arah, f }
  const model = [];                               // bentuk selain balok penuh
  const cahaya = [];                              // sumber cahaya { x, y, z, c, r }
  const pijar = [];                               // lingkaran cahaya lembut
  const sinar = [];                               // berkas cahaya dari jendela atap
  const gerak = [];                               // fungsi yang menggambar bagian bergerak
  const uap = [];                                 // sumber uap dan percikan
  const idx = (x, y, z) => (x - X0) + NX * ((y - Y0) + NY * (z - Z0));
  const dalam = (x, y, z) => x >= X0 && y >= Y0 && z >= Z0 && x < X0 + NX && y < Y0 + NY && z < Z0 + NZ;
  const EMIS = 1, GULIR = 2, ANIM = 4;

  // tekstur: [atas, bawah, sisi, depan]
  const T = (a, b, s, d) => [L[a], L[b || a], L[s || a], L[d || s || a]];
  const BALOK = {};
  UBIN.forEach(n => { BALOK[n] = { t: T(n) }; });
  Object.assign(BALOK, {
    dispenser: { t: T('dispenser_t', 'dispenser_t', 'dispenser_s', 'dispenser_d') },
    dispenser_atas: { t: T('dispenser_a', 'dispenser_t', 'dispenser_s') },
    dispenser_bawah: { t: T('dispenser_t', 'dispenser_a', 'dispenser_s') },
    meja: { t: T('meja_a', 'papan', 'meja_s', 'meja_d') },
    rak: { t: T('papan', 'papan', 'buku') },
    piston: { t: T('piston_a', 'batu', 'piston_s') },
    tanur: { t: T('tanur_a', 'tanur_a', 'tanur_s', 'tanur_d') },
    lava: { t: T('lava'), f: EMIS | GULIR },
    lampu: { t: T('lampu'), f: EMIS },
    lampu_hijau: { t: T('lampu_hijau'), f: EMIS },
    langit: { t: T('langit'), f: EMIS },
    tepi: { t: T('garis', 'baja', 'baja') },
  });
  const BENTUK = {
    pagar_nether: [[6, 0, 6, 10, 16, 10, 'bata_nether']],
    pagar_kayu: [[6, 0, 6, 10, 16, 10, 'papan']],
    lempeng: [[0, 0, 0, 16, 8, 16, 'batu_halus', 'lempeng_s']],
    jeruji: [[0, 0, 7, 16, 16, 9, 'jeruji']],
    kaca: [[0, 0, 0, 16, 16, 16, 'kaca']],
    kuali: [[0, 3, 0, 16, 5, 16, 'kuali'], [0, 5, 0, 2, 16, 16, 'kuali'], [14, 5, 0, 16, 16, 16, 'kuali'], [2, 5, 0, 14, 16, 2, 'kuali'],
      [2, 5, 14, 14, 16, 16, 'kuali'], [0, 0, 0, 4, 3, 4, 'kuali'], [12, 0, 0, 16, 3, 4, 'kuali'], [0, 0, 12, 4, 3, 16, 'kuali'],
      [12, 0, 12, 16, 3, 16, 'kuali'], [2, 5, 2, 14, 14, 14, 'air']],
    landasan: [[2, 0, 2, 14, 4, 14, 'landasan'], [3, 4, 4, 13, 5, 12, 'landasan'], [6, 5, 4, 10, 10, 12, 'landasan'], [3, 10, 0, 13, 16, 16, 'landasan']],
    pemotong: [[0, 0, 0, 16, 9, 16, 'batu_halus', 'dispenser_s']],
    pintu_kolong: [[0, 0, 0, 16, 3, 16, 'papan']],
    api: [[0, 0, 4, 16, 16, 4.1, 'api0'], [0, 0, 12, 16, 16, 12.1, 'api0'], [4, 0, 0, 4.1, 16, 16, 'api0'], [12, 0, 0, 12.1, 16, 16, 'api0']],
    ban: [[0, 0, 0, 16, 6, 16, 'ban', 'ban_s']],
    lentera: [[5, 1, 5, 11, 8, 11, 'lampu'], [6, 8, 6, 10, 9, 10, 'baja'], [7.4, 9, 7.4, 8.6, 16, 8.6, 'landasan']],
    rantai: [[7.4, 0, 7.4, 8.6, 16, 8.6, 'landasan']],
  };

  function pasang(x, y, z, nama, arah, warna) {
    const i = idx(x, y, z);
    if (BALOK[nama] && !BENTUK[nama]) { kisi[i] = 1; isi.set(i, { ...BALOK[nama], arah: arah || 0 }); return; }
    if (nama === 'peti') {
      model.push({ x, y, z, arah, warna, b: [[1, 0, 1, 15, 14, 15, 'peti_a', 'peti_s']] });
      model.push({ x, y, z, arah, b: [[7, 7, 15, 9, 11, 16, 'besi']] });
      return;
    }
    model.push({ x, y, z, arah: arah || 0, b: BENTUK[nama], f: nama === 'api' ? EMIS | ANIM : nama === 'ban' ? GULIR : 0, nama });
  }
  function hapus(x, y, z) { const i = idx(x, y, z); kisi[i] = 0; isi.delete(i); }
  function kotakBlok(x0, y0, z0, x1, y1, z1, nama) {
    for (let z = z0; z <= z1; z++) for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
      const n = typeof nama === 'function' ? nama(x, y, z) : nama;
      if (n) pasang(x, y, z, n); else hapus(x, y, z);
    }
  }
  const lampuDi = (x, y, z, c, r, besar) => { cahaya.push({ x, y, z, c, r }); if (besar) pijar.push({ x, y, z, c, s: besar }); };
  const HANGAT = [1.05, .6, .27], LAVA = [1.6, .5, .11], DINGIN = [.24, .42, .68], HIJAU = [.28, 1.15, .5], PUTIH = [.85, .8, .72];

  // ---------------------------------------------------------------- [multiblock] baris atas ke bawah, dari kode sumber Slimefun
  const MESIN = {
    smeltery: [[0, 'pagar_nether', 0], ['bata_nether', 'dispenser_atas', 'bata_nether'], [0, 'api', 0]],
    smeltery_darurat: [[0, 'pagar_kayu', 0], ['bata', 'dispenser_atas', 'bata'], [0, 'api', 0]],
    crafting: [[0, 'meja', 0], [0, 'dispenser', 0]],
    grind: [[0, 'pagar_kayu', 0], [0, 'dispenser_atas', 0]],
    crusher: [[0, 'pagar_nether', 0], ['jeruji', 'dispenser_atas', 'jeruji']],
    washer: [[0, 'dispenser', 0], [0, 'pagar_kayu', 0], [0, 'kuali', 0]],
    compressor: [[0, 'pagar_nether', 0], ['piston_gerak', 'dispenser_atas', 'piston_gerak']],
    tekan: [['lempeng', 'dispenser_bawah', 'lempeng'], ['piston', 'kaca', 'piston'], ['piston', 'kuali', 'piston']],
    zirah: [[0, 'landasan', 0], [0, 'dispenser_atas', 0]],
    sihir: [['rak', 'meja', 'dispenser']],
    juicer: [[0, 'kaca', 0], [0, 'pagar_nether', 0], [0, 'dispenser_atas', 0]],
    gergaji: [['lempeng', 'pemotong', 'lempeng'], [0, 'besi', 0]],
    ayak: [[0, 'pintu_kolong', 0], [0, 'kuali', 0]],
    miner: [['piston_gerak', 'peti', 'piston_gerak'], ['besi', 'tanur', 'besi']],
  };
  let urut = 0;
  // arah: 0 menghadap +z, 1 menghadap +x, 3 menghadap -x
  function mesin(nama, x, y, z, arah) {
    const baris = MESIN[nama], sisi = arah === 0 ? [1, 0] : arah === 1 ? [0, -1] : [0, 1];
    baris.forEach((b, j) => b.forEach((n, i) => {
      if (!n) return;
      const bx = x + (i - 1) * sisi[0], bz = z + (i - 1) * sisi[1], by = y + baris.length - 1 - j;
      if (n === 'piston_gerak') pistonGerak(bx, by, bz, urut++ * 1.7);
      else pasang(bx, by, bz, n, arah, n === 'peti' ? [1.0, .66, .32] : undefined);
      if (n === 'api') { lampuDi(bx + .5, by + .5, bz + .5, LAVA, 8, 2.6); uap.push({ x: bx + .5, y: by + 2.9, z: bz + .5, j: 'percik' }); }
      if (n === 'tanur') lampuDi(bx + .5 + (arah === 1 ? .7 : arah === 3 ? -.7 : 0), by + .5, bz + .5 + (arah === 0 ? .7 : 0), LAVA, 7, 1.8);
      if (n === 'pemotong') pisau(bx + .5, by + .56, bz + .5, arah);
    }));
  }
  function pistonGerak(x, y, z, fase) {
    model.push({ x, y, z, arah: 0, b: [[0, 0, 0, 16, 12, 16, 'dispenser_t', 'piston_s']] });
    gerak.push((q, w) => {
      const s = Math.sin(w * 2.1 + fase), e = .62 * Math.max(0, Math.min(1, s * 1.6 + .5));
      kotak(q, x + .375, y + .7, z + .375, x + .625, y + .76 + e, z + .625, L.batang, L.batang, { rapat: 1 });
      kotak(q, x, y + .75 + e, z, x + 1, y + 1 + e, z + 1, L.piston_a, L.piston_s, { atas: 1 });
    });
  }
  function pisau(x, y, z, arah) {
    gerak.push((q, w) => kotak(q, x - .42, y - .42, z - .01, x + .42, y + .42, z + .01, L.gergaji, L.gergaji,
      { penuh: 1, putar: [[2, -w * 7], arah ? [1, Math.PI / 2] : null], p: [x, y, z] }));
  }
  // roda gigi dari balok, berputar di dinding
  function roda(x, y, z, r, gigi, laju, sumbu, tekstur) {
    gerak.push((q, w) => {
      const p = [x, y, z], a = w * laju, t = L[tekstur], hadap = sumbu === 'x' ? [1, Math.PI / 2] : null;
      for (let i = 0; i < gigi; i++) {
        const s = a + i * Math.PI * 2 / gigi;
        kotak(q, x - r * .13, y + r * .7, z - .3, x + r * .13, y + r * 1.16, z + .3, t, t, { putar: [[2, s], hadap], p });
        kotak(q, x - r * Math.tan(Math.PI / gigi) * .92, y + r * .62, z - .22, x + r * Math.tan(Math.PI / gigi) * .92, y + r * .86, z + .22, t, t, { putar: [[2, s], hadap], p });
      }
      for (let i = 0; i < 2; i++) kotak(q, x - r * .7, y - r * .1, z - .14, x + r * .7, y + r * .1, z + .14, L.baja, L.baja, { putar: [[2, a + i * Math.PI / 2], hadap], p });
      kotak(q, x - r * .2, y - r * .2, z - .4, x + r * .2, y + r * .2, z + .4, L.besi, L.besi, { putar: [[2, a], hadap], p });
    });
  }
  // barang di atas ban berjalan; tahap(z) memilih wujudnya
  function barang(x, y, z0, z1, jarak, laju, tahap) {
    const panjang = z0 - z1, n = Math.floor(panjang / jarak);
    gerak.push((q, w) => {
      for (let i = 0; i < n; i++) {
        const z = z0 - (i * jarak + w * laju) % (n * jarak), b = tahap(z, i), s = b.s || .2, h = b.h || s;
        kotak(q, x - s, y, z - s * (b.p || 1), x + s, y + h * 2, z + s * (b.p || 1), L[b.t], L[b.t], { warna: b.w, penuh: 1, putar: [[1, i * 1.3]], p: [x, y, z] });
      }
    });
  }

  // ---------------------------------------------------------------- [susunan] aula pabrik
  const acak = (a, b, c) => { const s = Math.sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453; return s - Math.floor(s); };
  const pilih = (daftar, v) => daftar[Math.floor(v * daftar.length) % daftar.length];

  function susun() {
    const DEPAN = 12, UJUNG = -126;
    // aula
    kotakBlok(-13, -12, UJUNG, 12, 13, DEPAN, (x, y, z) => {
      if (y < 0) return x === -6 || x === 5 ? (y === -1 ? 0 : y === -2 ? 'lava' : 'batu_dalam') : y === -1
        ? (Math.abs(x + .5) < 1 ? 'kisi' : Math.abs(x + .5) < 5 ? (acak(x >> 1, 0, z >> 1) < .16 ? 'baja' : 'sabak_poles') : 'ubin_sabak') : 'batu_dalam';
      if (y >= 12) return (z & 7) === 0 ? 'baja' : 'ubin_sabak';
      if (x < -11 || x > 10) {
        const m = ((z % 8) + 8) % 8;
        if (y >= 8 && y <= 10 && m > 1 && m < 7) return 'langit';
        if (y === 7 || y === 11) return 'baja';
        return y === 0 ? 'sabak_poles' : 'bata_sabak';
      }
      return z === UJUNG || z === DEPAN ? 'bata_sabak' : 0;
    });
    for (let z = DEPAN; z > UJUNG; z--) {
      const m = ((z % 8) + 8) % 8;
      // cahaya lava dan jembatan kisi di atas parit
      if (m % 4 === 0) { lampuDi(-5.5, -.4, z + .5, LAVA, 7.5, 1.7); lampuDi(5.5, -.4, z + .5, LAVA, 7.5, 1.7); }
      if (m === 4) for (const s of [-1, 1]) {
        lampuDi(s * 9.6, 9, z + .5, DINGIN, 12);
        sinar.push({ x: s * 11, y: 9.4, z: z + .5, dx: -s * 7.5, dy: -9.2 });
      }
      if (m === 0) {
        for (const x of [-11, 10]) {
          for (let y = 0; y < 12; y++) pasang(x, y, z, y === 4 ? 'lampu' : y === 3 || y === 5 ? 'tembaga' : 'sabak_poles');
          lampuDi(x < 0 ? -9.6 : 9.6, 4.5, z + .5, HANGAT, 9, 1.9);
        }
        for (let x = -12; x < 12; x++) if ((x & 3) === 0 || Math.abs(x + .5) > 8) pasang(x, 11, z, 'baja');
        kotakBlok(-11, 11, z, 10, 11, z, 'baja');
        for (const x of [-4, 3]) {
          pasang(x, 10, z, 'rantai'); pasang(x, 9, z, 'rantai'); pasang(x, 8, z, 'lentera');
          lampuDi(x + .5, 8.2, z + .5, HANGAT, 11, 2.4);
        }
      }
      // pipa tembaga di sepanjang dinding
      for (const [x, y, t] of [[-10.7, 6.2, 'tembaga'], [10, 6.2, 'tembaga_tua'], [-10.7, 1.4, 'tembaga_tua'], [10, 1.4, 'tembaga']])
        model.push({ x, y, z, arah: 0, b: [[0, 0, 0, 11, 11, 16, t]] });
    }
    // terowongan pembuka
    kotakBlok(-7, -3, DEPAN, 6, 9, 74, (x, y, z) => {
      const m = ((z % 6) + 6) % 6;
      if (x < -4 || x > 3 || y < 0 || y > 6) {
        if (y === -1 && (x === -4 || x === 3)) return 'garis';
        if (y === -1) return Math.abs(x + .5) < 1 ? 'kisi' : 'sabak_poles';
        return m === 0 ? 'tembaga' : (y === 2 || y === 3) && (x === -5 || x === 4) && m === 3 ? 'lampu_hijau' : 'bata_nether';
      }
      return z === 74 ? 'bata_sabak' : 0;
    });
    for (let z = DEPAN + 3; z < 74; z += 6) {
      lampuDi(0, 5.4, z, z % 12 === 3 ? HANGAT : LAVA, 10, 0);
      lampuDi(-3.6, 3, z, HIJAU, 7, 1.5); lampuDi(3.6, 3, z, HIJAU, 7, 1.5);
    }
    for (let z = 18; z < 70; z += 12) { mesin('smeltery', -4, 0, z, 1); mesin('compressor', 3, 0, z + 6, 3); }

    const alas = (x0, x1, z0, z1) => kotakBlok(x0, 0, z0, x1, 0, z1, (x, y, z) => x === x0 || x === x1 || z === z0 || z === z1 ? 'tepi' : 'batu_halus');
    const sorot = (x, y, z, r) => lampuDi(x, y, z, PUTIH, r || 9);

    // 0. Smeltery di tengah aula
    alas(-3, 3, -10, -5);
    mesin('smeltery', 0, 1, -8, 0);
    sorot(1, 4.5, -4.5, 9);
    // 1. meja kerja
    alas(6, 9, -26, -14);
    mesin('zirah', 8, 1, -17, 3); mesin('crafting', 8, 1, -20, 3); mesin('sihir', 8, 1, -23, 3);
    sorot(5.6, 4.2, -20, 10);
    // 2. rantai bijih -> debu -> ingot -> pelat
    alas(-10, -8, -45, -31);
    mesin('crusher', -9, 1, -34, 1); mesin('smeltery', -9, 1, -38, 1); mesin('compressor', -9, 1, -42, 1);
    for (let z = -46; z <= -30; z++) pasang(-7, 0, z, 'ban');
    barang(-6.5, .38, -29.2, -46, 1.4, .9, (z, i) => z > -34 ? { t: i % 2 ? 'bijih_besi' : 'bijih_emas', s: .24 }
      : z > -38 ? { t: 'lempung', w: i % 2 ? [.95, .78, .66] : [1, .82, .2], s: .24, h: .07 }
        : z > -42 ? { t: 'besi', w: i % 2 ? [1, 1, 1] : [1, .8, .2], s: .15, h: .09, p: 1.9 } : { t: 'besi', w: i % 2 ? [.8, .9, 1] : [1, .8, .25], s: .3, h: .035 });
    sorot(-5.8, 4.4, -38, 11);
    // 3. ruang tekan
    alas(7, 9, -62, -50);
    mesin('juicer', 8, 1, -53, 3); mesin('tekan', 8, 1, -56, 3); mesin('grind', 8, 1, -59, 3);
    for (let z = -62; z <= -50; z++) pasang(6, 0, z, 'ban');
    barang(6.5, .38, -49.2, -62, 1.8, 1.1, (z, i) => z > -56 ? { t: 'lempung', w: [.3, .3, .34], s: .22 } : { t: 'lempung', w: [.45, .95, 1], s: .19 });
    sorot(5.4, 4.6, -56, 10);
    // 4. gudang peti 16 warna
    alas(-10, -7, -80, -68);
    const PETI = ['#f4f6f6', '#f48a24', '#c757bd', '#46b5dc', '#fbd143', '#85c926', '#f391ad', '#596066', '#a2a29a', '#1ba0a0', '#8a37ba', '#4049b0', '#855532', '#6a8a2a', '#ba3329', '#33343a']
      .map(h => [1, 3, 5].map(i => Math.pow(parseInt(h.slice(i, i + 2), 16) / 255, 2) * 1.35 + .02));
    for (let tk = 0; tk < 3; tk++) for (let k = 0; k < 8; k++) { // dua undak berwarna, undak teratas kayu biasa
      for (let y = 1; y <= tk; y++) pasang(-8 - tk, y, -78 + k, 'papan');
      pasang(-8 - tk, 1 + tk, -78 + k, 'peti', 1, tk < 2 ? PETI[tk * 8 + k] : [1, .66, .32]);
    }
    sorot(-5.6, 4.6, -74.5, 11);
    // 5. bengkel
    alas(6, 9, -96, -84);
    mesin('washer', 8, 1, -87, 3); mesin('gergaji', 8, 1, -90, 3); mesin('ayak', 8, 1, -93, 3);
    sorot(5.6, 4.4, -90, 10);
    // 6. Industrial Miner di atas lubang 7x7
    kotakBlok(-5, -11, -115, 4, -1, -106, (x, y, z) => {
      if (x > -5 && x < 3 && z > -115 && z < -107 && y > -11) return 0;
      if (y === -1) return 'garis';
      if (y === -11) return 'lava';
      const v = acak(x, y, z);
      return v < .1 ? 'bijih_besi' : v < .17 ? 'bijih_emas' : v < .22 ? 'bijih_merah' : v < .27 ? 'bijih_berlian' : 'batu_dalam';
    });
    kotakBlok(-4, -1, -111, 2, -1, -111, 'baja');
    mesin('miner', -1, 0, -111, 0);
    gerak.push((q, w) => { // bijih yang terangkat ke mesin
      for (let i = 0; i < 7; i++) {
        const k = (w * .16 + i / 7) % 1, a = i * 2.4, r = 2.7 * (1 - k * .55);
        kotak(q, -.75 + Math.cos(a) * r, -9 + k * 9, -110.6 + Math.sin(a) * r, -.35 + Math.cos(a) * r, -8.6 + k * 9, -110.2 + Math.sin(a) * r,
          L[pilih(['bijih_besi', 'bijih_emas', 'bijih_merah', 'bijih_berlian'], i / 4 % 1)], 0, { penuh: 1, sisi1: 1, putar: [[1, w + i]], p: [-.55 + Math.cos(a) * r, 0, -110.4 + Math.sin(a) * r] });
      }
    });
    for (const [x, z] of [[-3, -113], [1, -113], [-3, -109], [1, -109]]) lampuDi(x + .5, -9.4, z + .5, LAVA, 10, 3);
    lampuDi(-.5, -4, -108.6, HIJAU, 7); sorot(-2.5, 4.5, -106, 10);

    // mesin pengisi di sela perhentian, supaya aula terasa sebagai pabrik
    const HENTI = [[1, -20], [-1, -38], [1, -56], [-1, -74], [1, -90]];
    const ISI = ['smeltery', 'tekan', 'grind', 'compressor', 'smeltery_darurat', 'crusher', 'washer', 'gergaji', 'juicer', 'crafting', 'smeltery', 'zirah'];
    let n = 0;
    for (let z = 7; z > -122; z -= 5) for (const s of [-1, 1]) {
      if (HENTI.some(h => h[0] === s && Math.abs(h[1] - z) < 10)) continue;
      const x = s < 0 ? -9 : 8;
      kotakBlok(x - 1, 0, z - 2, x + 1, 0, z + 2, (a, b, c) => Math.abs(c - z) === 2 ? 'baja' : 'batu_halus');
      mesin(ISI[n++ % ISI.length], x, 1, z, s < 0 ? 1 : 3);
    }
    // roda gigi besar
    for (const [x, y, z, r, g, l, t] of [[-10.6, 8.6, -12, 2.6, 12, .35, 'tembaga'], [-10.6, 5.2, -15.4, 1.9, 9, -.47, 'baja'], [9.8, 8.4, -40, 2.6, 12, .35, 'tembaga'], [9.8, 5.2, -43.3, 1.9, 9, -.47, 'baja'],
      [-10.6, 8.4, -56, 2.8, 12, .3, 'tembaga_tua'], [9.8, 8.6, -72, 2.8, 12, -.3, 'tembaga'], [9.8, 5, -75.4, 1.9, 9, .44, 'baja'], [-10.6, 8.4, -96, 2.8, 12, .3, 'tembaga'],
      [9.8, 8.4, 4, 2.4, 10, .4, 'tembaga_tua']]) roda(x, y, z, r, g, l, 'x', t);
    roda(-4.6, 6.4, -124.4, 4.2, 14, .25, 'z', 'tembaga'); roda(3.4, 5, -124.4, 3.4, 12, -.3, 'z', 'baja');
    for (const z of [2, -28, -48, -66, -82, -100]) for (const x of [-10.2, 10.2]) uap.push({ x, y: 7, z, j: 'uap' });
  }

  // ---------------------------------------------------------------- [cahaya] merambat lewat udara, tidak menembus balok
  const terang = new Float32Array(NX * NY * NZ * 3);
  function rambat() {
    const cap = new Int32Array(kisi.length), antre = new Int32Array(kisi.length), langkah = new Uint8Array(kisi.length);
    const D = [1, -1, NX, -NX, NX * NY, -NX * NY];
    cahaya.forEach((s, n) => {
      const sx = Math.floor(s.x), sy = Math.floor(s.y), sz = Math.floor(s.z);
      if (!dalam(sx, sy, sz)) return;
      let a = 0, b = 0;
      antre[b++] = idx(sx, sy, sz); cap[antre[0]] = n + 1; langkah[antre[0]] = 0;
      while (a < b) {
        const i = antre[a++], x = i % NX, y = Math.floor(i / NX) % NY, z = Math.floor(i / (NX * NY));
        const d = Math.hypot(x + X0 + .5 - s.x, y + Y0 + .5 - s.y, z + Z0 + .5 - s.z);
        if (d >= s.r) continue;
        const k = (1 - d / s.r) ** 2;
        terang[i * 3] += s.c[0] * k; terang[i * 3 + 1] += s.c[1] * k; terang[i * 3 + 2] += s.c[2] * k;
        if (x < 1 || y < 1 || z < 1 || x > NX - 2 || y > NY - 2 || z > NZ - 2 || langkah[i] > s.r * 1.6) continue;
        for (const v of D) { const j = i + v; if (!kisi[j] && cap[j] !== n + 1) { cap[j] = n + 1; langkah[j] = langkah[i] + 1; antre[b++] = j; } }
      }
    });
  }
  const DASAR = [.05, .068, .1];
  const hasil = [0, 0, 0];
  function terangDi(x, y, z) { // rata-rata 8 sel terdekat yang bukan balok
    const fx = x - .5, fy = y - .5, fz = z - .5, ix = Math.floor(fx), iy = Math.floor(fy), iz = Math.floor(fz);
    let r = 0, g = 0, b = 0, w = 1e-4;
    for (let k = 0; k < 8; k++) {
      const cx = ix + (k & 1), cy = iy + (k >> 1 & 1), cz = iz + (k >> 2);
      if (!dalam(cx, cy, cz)) continue;
      const i = idx(cx, cy, cz);
      if (kisi[i]) continue;
      const m = (1 - Math.abs(fx - cx)) * (1 - Math.abs(fy - cy)) * (1 - Math.abs(fz - cz)) + 1e-4;
      r += terang[i * 3] * m; g += terang[i * 3 + 1] * m; b += terang[i * 3 + 2] * m; w += m;
    }
    hasil[0] = DASAR[0] + r / w; hasil[1] = DASAR[1] + g / w; hasil[2] = DASAR[2] + b / w;
    return hasil;
  }

  // ---------------------------------------------------------------- [jala] segi empat, 10 angka per titik
  class Jala {
    constructor(n) { this.d = new Float32Array(n * 40); this.n = 0; }
    ruang() { if ((this.n + 1) * 40 > this.d.length) { const b = new Float32Array(this.d.length * 2); b.set(this.d); this.d = b; } }
  }
  // sisi: normal, lalu empat sudut (0/1 per sumbu) berlawanan arah jarum jam dari luar, lalu uv tiap sudut
  const SISI = [
    { n: [0, 1, 0], s: [[0, 1, 1], [1, 1, 1], [1, 1, 0], [0, 1, 0]], uv: p => [p[0], p[2]], g: 1 },
    { n: [0, -1, 0], s: [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]], uv: p => [p[0], 1 - p[2]], g: .5 },
    { n: [0, 0, 1], s: [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]], uv: p => [p[0], 1 - p[1]], g: .84 },
    { n: [1, 0, 0], s: [[1, 0, 1], [1, 0, 0], [1, 1, 0], [1, 1, 1]], uv: p => [1 - p[2], 1 - p[1]], g: .72 },
    { n: [0, 0, -1], s: [[1, 0, 0], [0, 0, 0], [0, 1, 0], [1, 1, 0]], uv: p => [1 - p[0], 1 - p[1]], g: .84 },
    { n: [-1, 0, 0], s: [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]], uv: p => [p[2], 1 - p[1]], g: .72 },
  ];
  const titik = new Float32Array(3), arahN = new Float32Array(3);
  function putarkan(v, putar) {
    for (const r of putar) {
      if (!r) continue;
      const c = Math.cos(r[1]), s = Math.sin(r[1]), a = r[0] === 1 ? 2 : 0, b = r[0] === 1 ? 0 : 1, x = v[a], y = v[b];
      v[a] = x * c - y * s; v[b] = x * s + y * c;
    }
  }
  // Kotak bebas. o: blok (asal uv), warna, f (penanda), penuh (uv 0..1), putar + p (poros), arah, rapat
  function kotak(q, x0, y0, z0, x1, y1, z1, atas, samping, o) {
    if (!o.blok && Math.abs(z0 - mata[2]) > 70) return; // bagian bergerak yang jauh tertutup kabut
    if (o.sisi1) samping = atas;
    const W = o.warna, bx = o.blok ? o.blok[0] : x0, by = o.blok ? o.blok[1] : y0, bz = o.blok ? o.blok[2] : z0;
    const cx = x1 - x0, cy = y1 - y0, cz = z1 - z0;
    let l0 = 0, l1 = 0, l2 = 0;
    if (!o.blok) { const h = terangDi((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2); l0 = h[0]; l1 = h[1]; l2 = h[2]; }
    for (let k = 0; k < 6; k++) {
      const S = SISI[k];
      if (o.lewati && o.lewati(S.n, x0, y0, z0, x1, y1, z1)) continue;
      q.ruang();
      let i = q.n++ * 40, g = S.g;
      if (o.putar) {
        arahN[0] = S.n[0]; arahN[1] = S.n[1]; arahN[2] = S.n[2]; putarkan(arahN, o.putar);
        g = .72 + .28 * arahN[1] + .12 * Math.abs(arahN[2]);
      }
      for (let j = 0; j < 4; j++) {
        const s = S.s[j], lx = x0 + cx * s[0], ly = y0 + cy * s[1], lz = z0 + cz * s[2];
        let uv = S.uv(o.penuh ? s : [lx - bx, ly - by, lz - bz]);
        if (o.atas && k > 1) uv = [uv[0], (1 - s[1]) * .25];
        titik[0] = lx; titik[1] = ly; titik[2] = lz;
        if (o.putar) { titik[0] -= o.p[0]; titik[1] -= o.p[1]; titik[2] -= o.p[2]; putarkan(titik, o.putar); titik[0] += o.p[0]; titik[1] += o.p[1]; titik[2] += o.p[2]; }
        if (o.blok) { const h = terangDi(lx + S.n[0] * .35, ly + S.n[1] * .35, lz + S.n[2] * .35); l0 = h[0]; l1 = h[1]; l2 = h[2]; }
        q.d[i++] = titik[0]; q.d[i++] = titik[1]; q.d[i++] = titik[2]; q.d[i++] = uv[0]; q.d[i++] = uv[1];
        q.d[i++] = k < 2 ? atas : samping; q.d[i++] = (o.f || 0) & (k ? ~GULIR : ~0);
        q.d[i++] = l0 * g * (W ? W[0] : 1); q.d[i++] = l1 * g * (W ? W[1] : 1); q.d[i++] = l2 * g * (W ? W[2] : 1);
      }
    }
  }
  function putarKotak(b, arah) { // seperempat putaran untuk bentuk yang menghadap samping
    if (arah === 1) return [b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]];
    if (arah === 3) return [16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]];
    return b;
  }
  function bangunJala() {
    // hanya sisi yang bisa dilihat dari dalam aula
    const jangkau = new Uint8Array(kisi.length), antre = [idx(4, 3, 0)];
    jangkau[antre[0]] = 1;
    while (antre.length) {
      const i = antre.pop(), x = i % NX, y = Math.floor(i / NX) % NY, z = Math.floor(i / (NX * NY));
      if (x < 1 || y < 1 || z < 1 || x > NX - 2 || y > NY - 2 || z > NZ - 2) continue;
      for (const v of [1, -1, NX, -NX, NX * NY, -NX * NY]) if (!kisi[i + v] && !jangkau[i + v]) { jangkau[i + v] = 1; antre.push(i + v); }
    }
    const q = new Jala(40000);
    isi.forEach((blok, i) => {
      const x = i % NX + X0, y = Math.floor(i / NX) % NY + Y0, z = Math.floor(i / (NX * NY)) + Z0;
      SISI.forEach((S, k) => {
        const nx = x + S.n[0], ny = y + S.n[1], nz = z + S.n[2];
        if (!dalam(nx, ny, nz) || !jangkau[idx(nx, ny, nz)]) return;
        q.ruang();
        let o = q.n++ * 40;
        const lapis = k === 0 ? blok.t[0] : k === 1 ? blok.t[1] : k - 2 === blok.arah ? blok.t[3] : blok.t[2];
        const a = S.n[0] ? 1 : 0, b = S.n[2] ? 1 : 2; // dua sumbu pada bidang sisi
        const sudut = [];
        for (let j = 0; j < 4; j++) {
          const s = S.s[j], da = s[a] * 2 - 1, db = s[b] * 2 - 1;
          const c = [nx, ny, nz], c1 = c.slice(), c2 = c.slice(), c3 = c.slice();
          c1[a] += da; c2[b] += db; c3[a] += da; c3[b] += db;
          const i0 = idx(nx, ny, nz), i1 = idx(...c1), i2 = idx(...c2), i3 = idx(...c3);
          const p1 = kisi[i1], p2 = kisi[i2], p3 = kisi[i3];
          let m = 1, r = terang[i0 * 3], g = terang[i0 * 3 + 1], u = terang[i0 * 3 + 2];
          for (const [p, ii] of [[p1, i1], [p2, i2], [p3 || (p1 && p2), i3]]) if (!p) { m++; r += terang[ii * 3]; g += terang[ii * 3 + 1]; u += terang[ii * 3 + 2]; }
          const ao = [.42, .62, .82, 1][p1 && p2 ? 0 : 3 - p1 - p2 - p3] * S.g;
          sudut.push([s, (DASAR[0] + r / m) * ao, (DASAR[1] + g / m) * ao, (DASAR[2] + u / m) * ao]);
        }
        // belah segi empat pada diagonal yang lebih terang supaya bayangan sudutnya rata
        if (sudut[0][1] + sudut[2][1] < sudut[1][1] + sudut[3][1]) sudut.push(sudut.shift());
        for (const [s, r, g, u] of sudut) {
          const uv = S.uv(s);
          q.d[o++] = x + s[0]; q.d[o++] = y + s[1]; q.d[o++] = z + s[2]; q.d[o++] = uv[0]; q.d[o++] = uv[1];
          q.d[o++] = lapis; q.d[o++] = blok.f || 0; q.d[o++] = r; q.d[o++] = g; q.d[o++] = u;
        }
      });
    });
    const padat = (x, y, z) => dalam(Math.floor(x), Math.floor(y), Math.floor(z)) && kisi[idx(Math.floor(x), Math.floor(y), Math.floor(z))];
    for (const m of model) for (const b0 of m.b) {
      const b = putarKotak(b0, m.arah), atas = L[b0[6]], samping = L[b0[7] || b0[6]];
      const f = m.f || (b0[6] === 'lampu' ? EMIS : 0);
      kotak(q, m.x + b[0] / 16, m.y + b[1] / 16, m.z + b[2] / 16, m.x + b[3] / 16, m.y + b[4] / 16, m.z + b[5] / 16, atas, samping,
        { blok: [m.x, m.y, m.z], warna: m.warna, f, lewati: m.nama === 'api' ? n => n[1] !== 0 : (n, x0, y0, z0, x1, y1, z1) =>
          padat((n[0] ? (n[0] > 0 ? x1 : x0) : (x0 + x1) / 2) + n[0] * .02, (n[1] ? (n[1] > 0 ? y1 : y0) : (y0 + y1) / 2) + n[1] * .02, (n[2] ? (n[2] > 0 ? z1 : z0) : (z0 + z1) / 2) + n[2] * .02) });
    }
    return q;
  }

  // ---------------------------------------------------------------- [gl]
  const KABUT = `vec3 kabut(vec3 c, vec3 p){ float d=distance(p,uMata); float f=1.-exp(-pow(d*.0165,1.7));
    vec3 k=mix(vec3(.15,.058,.03),vec3(.022,.045,.075),smoothstep(-3.,8.,p.y)); return mix(c,k,f);} `;
  function program(v, f) {
    const p = gl.createProgram();
    for (const [j, s] of [[gl.VERTEX_SHADER, v], [gl.FRAGMENT_SHADER, f]]) {
      const o = gl.createShader(j);
      gl.shaderSource(o, '#version 300 es\nprecision highp float;precision highp sampler2DArray;\n' + s);
      gl.compileShader(o);
      if (!gl.getShaderParameter(o, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(o));
      gl.attachShader(p, o);
    }
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
    const u = {};
    ['uPV', 'uMata', 'uWaktu', 'uUbin'].forEach(n => { u[n] = gl.getUniformLocation(p, n); });
    return { p, u };
  }
  let pBlok, pPijar, vStatis, vGerak, vPijar, bGerak, bPijar, nStatis;
  const jGerak = new Jala(2500), jPijar = new Jala(900);

  function vao(buf, ukuran, indeks) {
    const v = gl.createVertexArray();
    gl.bindVertexArray(v);
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    let o = 0;
    ukuran.forEach((n, i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, 40, o); o += n * 4; });
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, indeks);
    gl.bindVertexArray(null);
    return v;
  }
  function siapkan(gambar) {
    pBlok = program(`layout(location=0) in vec3 p;layout(location=1) in vec2 t;layout(location=2) in vec2 k;layout(location=3) in vec3 l;
      uniform mat4 uPV;uniform float uWaktu;out vec3 vT;out vec3 vL;out vec3 vP;out float vE;
      void main(){ int f=int(k.y+.5); float n=k.x; vec2 u=t;
        if((f&2)!=0) u.y+=uWaktu*((f&1)!=0?.12:.9);
        if((f&4)!=0) n+=floor(mod(uWaktu*9.,4.));
        vT=vec3(u,n);vL=l;vP=p;vE=(f&1)!=0?1.:0.;gl_Position=uPV*vec4(p,1.);}`,
    `in vec3 vT;in vec3 vL;in vec3 vP;in float vE;uniform sampler2DArray uUbin;uniform vec3 uMata;out vec4 o;${KABUT}
      void main(){ vec4 c=texture(uUbin,vec3(vT.xy,floor(vT.z+.5))); if(c.a<.5) discard;
        vec3 a=c.rgb/c.a; a*=a; vec3 h=mix(a*vL*1.12,a*1.5,vE); h=kabut(h,vP);
        h=(h*(2.51*h+.03))/(h*(2.43*h+.59)+.14); o=vec4(sqrt(clamp(h,0.,1.)),1.);}`);
    pPijar = program(`layout(location=0) in vec3 p;layout(location=1) in vec2 t;layout(location=2) in vec2 k;layout(location=3) in vec3 l;
      uniform mat4 uPV;out vec2 vT;out vec3 vL;out vec3 vP;out float vJ;void main(){vT=t;vL=l;vP=p;vJ=k.x;gl_Position=uPV*vec4(p,1.);}`,
    `in vec2 vT;in vec3 vL;in vec3 vP;in float vJ;uniform vec3 uMata;out vec4 o;
      void main(){ float d=distance(vP,uMata),a; vec2 q=vT*2.-1.;
        if(vJ<.5){ a=max(0.,1.-dot(q,q)); a=a*a*a; }
        else if(vJ<1.5){ a=(1.-abs(q.x))*(1.-vT.y)*smoothstep(0.,.08,vT.y); }
        else a=1.;
        o=vec4(vL*a*exp(-d*.022)*smoothstep(.3,2.5,d),0.);}`);
    const c = document.createElement('canvas');
    c.width = 16; c.height = 16 * UBIN.length;
    const k = c.getContext('2d', { willReadFrequently: true });
    k.drawImage(gambar, 0, 0);
    gl.bindTexture(gl.TEXTURE_2D_ARRAY, gl.createTexture());
    gl.texImage3D(gl.TEXTURE_2D_ARRAY, 0, gl.RGBA, 16, 16, UBIN.length, 0, gl.RGBA, gl.UNSIGNED_BYTE, new Uint8Array(k.getImageData(0, 0, 16, 16 * UBIN.length).data.buffer));
    gl.generateMipmap(gl.TEXTURE_2D_ARRAY);
    gl.texParameteri(gl.TEXTURE_2D_ARRAY, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
    gl.texParameteri(gl.TEXTURE_2D_ARRAY, gl.TEXTURE_MIN_FILTER, gl.NEAREST_MIPMAP_LINEAR);
    gl.texParameteri(gl.TEXTURE_2D_ARRAY, gl.TEXTURE_MAX_LEVEL, 3);
    const af = gl.getExtension('EXT_texture_filter_anisotropic');
    if (af) gl.texParameterf(gl.TEXTURE_2D_ARRAY, af.TEXTURE_MAX_ANISOTROPY_EXT, Math.min(4, gl.getParameter(af.MAX_TEXTURE_MAX_ANISOTROPY_EXT)));

    susun(); rambat();
    const q = bangunJala();
    nStatis = q.n;
    const nI = Math.max(q.n, 8000), ind = new Uint32Array(nI * 6);
    for (let i = 0; i < nI; i++) ind.set([i * 4, i * 4 + 1, i * 4 + 2, i * 4, i * 4 + 2, i * 4 + 3], i * 6);
    const bI = gl.createBuffer();
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, bI);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, ind, gl.STATIC_DRAW);
    const bS = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, bS);
    gl.bufferData(gl.ARRAY_BUFFER, q.d.subarray(0, q.n * 40), gl.STATIC_DRAW);
    bGerak = gl.createBuffer(); bPijar = gl.createBuffer();
    vStatis = vao(bS, [3, 2, 2, 3], bI); vGerak = vao(bGerak, [3, 2, 2, 3], bI); vPijar = vao(bPijar, [3, 2, 2, 3], bI);
    gl.enable(gl.DEPTH_TEST);
    isi.clear(); model.length = 0; cahaya.length = 0;
  }

  // ---------------------------------------------------------------- [kamera] titik kunci: [t, posisi, tujuan pandang]
  const KUNCI = [
    [-3, [0, 3.2, 70], [0, 3, 58]], [-2, [-1.2, 2.2, 46], [0, 3, 34]], [-1, [1.4, 3.6, 17], [0, 3, 4]],
    [0, [-1.9, 2.9, -1.6], [.6, 2.45, -8]], [.5, [4.3, 3.4, -10], [4.2, 2.6, -24]],
    [1, [-2, 3.5, -19.2], [8.5, 1.8, -20.1]], [1.5, [-.6, 3.6, -28], [-1.6, 2.4, -40]],
    [2, [2.4, 4.3, -36.4], [-8.6, 1.5, -37.7]], [2.5, [.4, 3.4, -47], [1.2, 2.6, -60]],
    [3, [-1.2, 3.7, -54.6], [8.5, 2, -55.4]], [3.5, [-.4, 3.8, -65], [-1.6, 2.4, -78]],
    [4, [1.6, 4.2, -72.4], [-9, 1.8, -73.5]], [4.5, [.4, 3.4, -82], [1.4, 2.6, -94]],
    [5, [-2, 3.7, -88.4], [8.5, 1.8, -89.7]], [5.5, [-.6, 5.2, -96.5], [-1, 2, -109]],
    [6, [-4.2, 6.6, -102.6], [-.6, -.2, -110.8]], [6.5, [4.4, 7.4, -113], [-1, 1.8, -104]],
    [7, [3.4, 7.6, -121], [-1.6, 3, -92]],
  ];
  const LABEL = [
    [0, .5, 4.35, -7.5, 'Smeltery'],
    [1, 8.5, 3.45, -16.5, 'Armor Forge'], [1, 8.5, 3.45, -19.5, 'Enhanced Crafting Table'], [1, 8.5, 2.45, -22.5, 'Magic Workbench'],
    [2, -8.5, 3.45, -33.5, 'Ore Crusher'], [2, -8.5, 4.4, -37.5, 'Smeltery'], [2, -8.5, 3.45, -41.5, 'Compressor'],
    [3, 8.5, 4.45, -52.5, 'Juicer'], [3, 8.5, 4.2, -55.5, 'Pressure Chamber'], [3, 8.5, 3.45, -58.5, 'Grind Stone'],
    [5, 8.5, 4.45, -86.5, 'Ore Washer'], [5, 8.5, 3.5, -89.5, 'Table Saw'], [5, 8.5, 2.7, -92.5, 'Automated Panning Machine'],
    [6, -.5, 3.1, -110.5, 'Industrial Miner'],
  ];
  function catmull(t, k, i) {
    let a = 0;
    while (a < KUNCI.length - 2 && t > KUNCI[a + 1][0]) a++;
    const p1 = KUNCI[a], p2 = KUNCI[a + 1], p0 = KUNCI[Math.max(0, a - 1)], p3 = KUNCI[Math.min(KUNCI.length - 1, a + 2)];
    const h = p2[0] - p1[0], u = Math.max(0, Math.min(1, (t - p1[0]) / h));
    // garis singgung nol di perhentian supaya kamera berhenti mulus, bebas di titik antara
    const m = (q, l, r) => (Number.isInteger(q[0]) && q[0] >= 0 ? 0 : (r[k][i] - l[k][i]) / Math.max(.001, r[0] - l[0])) * h;
    const m1 = m(p1, p0, p2), m2 = m(p2, p1, p3), u2 = u * u, u3 = u2 * u;
    return (2 * u3 - 3 * u2 + 1) * p1[k][i] + (u3 - 2 * u2 + u) * m1 + (-2 * u3 + 3 * u2) * p2[k][i] + (u3 - u2) * m2;
  }
  const PV = new Float32Array(16), mata = [0, 0, 0];
  let kananK = [1, 0, 0], atasK = [0, 1, 0];
  function kamera(t, w, tikus, lebar, tinggi) {
    const tuju = [0, 0, 0];
    for (let i = 0; i < 3; i++) { mata[i] = catmull(t, 1, i); tuju[i] = catmull(t, 2, i); }
    const potret = lebar / tinggi, sempit = lebar < 900;
    // di layar tegak kamera mundur sedikit supaya mesinnya muat
    if (potret < 1.1 && t > -.5) { const m = Math.min(1, (t + .5) * 2) * (t > 6.5 ? 0 : 1.6 * (1.1 - potret)); for (const i of [0, 2]) mata[i] += (mata[i] - tuju[i]) * m * .32; mata[0] = Math.max(-5, Math.min(5, mata[0])); }
    let z = [mata[0] - tuju[0], mata[1] - tuju[1], mata[2] - tuju[2]], n = Math.hypot(...z);
    z = z.map(v => v / n);
    n = Math.hypot(z[2], z[0]);
    const x = [z[2] / n, 0, -z[0] / n], y = [z[1] * x[2] - z[2] * x[1], z[2] * x[0] - z[0] * x[2], z[0] * x[1] - z[1] * x[0]];
    const gx = tikus[0] * .38 + Math.sin(w * .43) * .07, gy = -tikus[1] * .24 + Math.sin(w * .57) * .05;
    for (let i = 0; i < 3; i++) mata[i] += x[i] * gx + y[i] * gy;
    kananK = x; atasK = y;
    const cepat = Math.max(0, Math.min(1, -t)) * 12;
    const f = 1 / Math.tan((Math.max(sempit && potret < 1 ? 60 : 47, 47) + cepat) * Math.PI / 360), a = f / potret, N = .1, F = 190;
    const mulai = Math.max(0, Math.min(1, t + 1)), akhir = Math.max(0, Math.min(1, (t - 6.2) / .8));
    const sx = sempit ? 0 : .4 * mulai * (1 - akhir), sy = sempit ? .42 * mulai : 0;
    const V = [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, 0, 0, 0, 1];
    for (let i = 0; i < 3; i++) V[12 + i] = -(V[i] * mata[0] + V[4 + i] * mata[1] + V[8 + i] * mata[2]);
    const P = [a, 0, 0, 0, 0, f, 0, 0, -sx, -sy, (F + N) / (N - F), -1, 0, 0, 2 * F * N / (N - F), 0];
    for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) { let s = 0; for (let k = 0; k < 4; k++) s += P[k * 4 + j] * V[i * 4 + k]; PV[i * 4 + j] = s; }
  }

  // ---------------------------------------------------------------- [pijar] cahaya lembut, berkas jendela, uap, percikan
  function papan(px, py, pz, s, r, g, b, j) {
    if (Math.abs(pz - mata[2]) > 75) return;
    jPijar.ruang();
    let o = jPijar.n++ * 40;
    const d = jPijar.d;
    for (const [u, v] of [[0, 0], [1, 0], [1, 1], [0, 1]]) {
      const a = (u * 2 - 1) * s, c = (v * 2 - 1) * s;
      for (let i = 0; i < 3; i++) d[o++] = [px, py, pz][i] + kananK[i] * a + atasK[i] * c;
      d[o++] = u; d[o++] = v; d[o++] = j || 0; d[o++] = 0; d[o++] = r; d[o++] = g; d[o++] = b;
    }
  }
  function isiPijar(w) {
    jPijar.n = 0;
    pijar.forEach((p, i) => { const k = .17 * (1 + .14 * Math.sin(w * 5 + i * 2.1) * Math.sin(w * 3.1 + i)); papan(p.x, p.y, p.z, p.s, p.c[0] * k, p.c[1] * k, p.c[2] * k); });
    for (const s of sinar) {
      if (Math.abs(s.z - mata[2]) > 60) continue;
      jPijar.ruang();
      let o = jPijar.n++ * 40;
      const d = jPijar.d;
      for (const [u, v] of [[0, 0], [1, 0], [1, 1], [0, 1]]) {
        d[o++] = s.x + s.dx * v; d[o++] = s.y + s.dy * v + .4; d[o++] = s.z + (u - .5) * (5 + 4 * v);
        d[o++] = u; d[o++] = v; d[o++] = 1; d[o++] = 0; d[o++] = .05; d[o++] = .085; d[o++] = .13;
      }
    }
    uap.forEach((s, n) => {
      if (Math.abs(s.z - mata[2]) > 45) return;
      for (let i = 0; i < 6; i++) {
        const k = (w * (s.j === 'uap' ? .22 : .8) + i / 6 + acak(n, i, 1)) % 1, a = acak(n, i, 2) * 6.28;
        if (s.j === 'uap') papan(s.x + Math.cos(a) * k, s.y + k * 3.4, s.z + Math.sin(a) * k, .4 + k * 1.1, .05 * (1 - k), .06 * (1 - k), .07 * (1 - k));
        else papan(s.x + Math.cos(a) * k * .5, s.y - .8 + k * 1.7 - k * k * .6, s.z + Math.sin(a) * k * .5, .028, 1.6 * (1 - k), .75 * (1 - k), .15 * (1 - k), 2);
      }
    });
    // debu melayang di sekitar kamera
    for (let i = 0; i < 70; i++) {
      const c = (v, n, p) => ((v % p) + p) % p + n;
      const x = c(acak(i, 1, 1) * 20 + Math.sin(w * .3 + i) * .6, -10, 20), y = c(acak(i, 2, 1) * 9 + w * .12, 0, 9), z = c(acak(i, 3, 1) * 34 - mata[2] * 1, mata[2] - 26, 34);
      papan(x, y, z, .018, .55, .42, .25, 2);
    }
  }

  // ---------------------------------------------------------------- [halaman] gulir, label, jeda, mutu
  const henti = [...pabrik.querySelectorAll('[data-henti]')];
  const wadahLabel = pabrik.querySelector('.label');
  const label = LABEL.map(l => { const e = document.createElement('span'); e.textContent = l[4]; wadahLabel.append(e); return { e, l: e.offsetWidth / 2 }; });
  let lebar = 0, tinggi = 0, skala = 1, puncak = [], tujuan = 0, kini = 0, awal = -3, waktu = 0, lalu = 0, jalan = 0, tampak = true, jeda = false, bingkai = 0, jumlah = 0, sebelum = 0, paten = false;
  const tikus = [0, 0], tikusKini = [0, 0];

  function ukur() {
    lebar = kanvas.clientWidth; tinggi = kanvas.clientHeight;
    const dpr = Math.min(devicePixelRatio || 1, lebar < 700 ? 2 : 1.5) * skala;
    const w = Math.max(1, Math.round(lebar * dpr)), h = Math.max(1, Math.round(tinggi * dpr));
    if (kanvas.width !== w || kanvas.height !== h) { kanvas.width = w; kanvas.height = h; }
    const atas = pabrik.getBoundingClientRect().top + scrollY;
    puncak = henti.map(e => e.getBoundingClientRect().top + scrollY - atas);
    gulir();
  }
  function gulir() {
    const s = scrollY - pabrik.offsetTop;
    let i = 0;
    while (i < puncak.length - 2 && s >= puncak[i + 1]) i++;
    let f = Math.max(0, Math.min(1, (s - puncak[i]) / Math.max(1, puncak[i + 1] - puncak[i])));
    f = Math.max(0, Math.min(1, i ? (f - .14) / .72 : (f - .3) / .6)); // berhenti sejenak di tiap mesin
    tujuan = i + f;
    if (diam()) { kini = Math.round(tujuan); awal = 0; minta(); }
  }
  const diam = () => jeda || TENANG.matches;
  function gambar() {
    kamera(kini + awal, waktu, tikusKini, lebar, tinggi);
    jGerak.n = 0;
    gerak.forEach(g => g(jGerak, waktu));
    isiPijar(waktu);
    gl.viewport(0, 0, kanvas.width, kanvas.height);
    gl.clearColor(.13, .15, .2, 1);
    gl.disable(gl.BLEND); gl.depthMask(true);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.useProgram(pBlok.p);
    gl.uniformMatrix4fv(pBlok.u.uPV, false, PV); gl.uniform3fv(pBlok.u.uMata, mata); gl.uniform1f(pBlok.u.uWaktu, waktu % 100);
    gl.bindVertexArray(vStatis);
    gl.drawElements(gl.TRIANGLES, nStatis * 6, gl.UNSIGNED_INT, 0);
    gl.bindBuffer(gl.ARRAY_BUFFER, bGerak);
    gl.bufferData(gl.ARRAY_BUFFER, jGerak.d.subarray(0, jGerak.n * 40), gl.DYNAMIC_DRAW);
    gl.bindVertexArray(vGerak);
    gl.drawElements(gl.TRIANGLES, jGerak.n * 6, gl.UNSIGNED_INT, 0);
    gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE); gl.depthMask(false);
    gl.useProgram(pPijar.p);
    gl.uniformMatrix4fv(pPijar.u.uPV, false, PV); gl.uniform3fv(pPijar.u.uMata, mata);
    gl.bindBuffer(gl.ARRAY_BUFFER, bPijar);
    gl.bufferData(gl.ARRAY_BUFFER, jPijar.d.subarray(0, jPijar.n * 40), gl.DYNAMIC_DRAW);
    gl.bindVertexArray(vPijar);
    gl.drawElements(gl.TRIANGLES, jPijar.n * 6, gl.UNSIGNED_INT, 0);
    LABEL.forEach((l, i) => {
      const o = Math.max(0, 1 - Math.abs(kini + awal - l[0]) * 4), { e, l: separuh } = label[i];
      if (!o) { if (e.style.opacity !== '0') e.style.opacity = 0; return; }
      const q = [0, 1, 3].map(j => PV[j] * l[1] + PV[4 + j] * l[2] + PV[8 + j] * l[3] + PV[12 + j]);
      const x = (q[0] / q[2] * .5 + .5) * lebar;
      // label yang akan terpotong tepi layar lebih baik tidak tampil; di HP label Smeltery pembuka tertutup judul
      e.style.opacity = q[2] > 0 && x > separuh + 4 && x < lebar - separuh - 4 && (lebar > 640 || l[0]) ? o : 0;
      e.style.transform = `translate(${x.toFixed(1)}px,${((.5 - q[1] / q[2] * .5) * tinggi).toFixed(1)}px) translate(-50%,-100%)`;
    });
  }
  function putaran(t) {
    jalan = 0;
    const dt = Math.min(.05, (t - lalu) / 1000 || .016), mentah = t - lalu;
    lalu = t;
    if (!diam()) {
      waktu += dt;
      kini += (tujuan - kini) * (1 - Math.exp(-dt * 5.5));
      if (awal < 0) awal = Math.min(0, awal + dt * (.12 + -awal * .95)); // pembuka: kencang di terowongan, pelan saat tiba
      for (const i of [0, 1]) tikusKini[i] += (tikus[i] - tikusKini[i]) * (1 - Math.exp(-dt * 3));
      // turunkan ketajaman kalau perangkatnya kewalahan
      if (mentah < 200 && !paten && ++bingkai > 20) {
        jumlah += mentah;
        if (bingkai === 65) {
          const rata = jumlah / 45;
          // kalau penurunan tadi tidak menolong, layarnya memang dibatasi (mis. 30 fps): kembalikan ketajamannya
          if (sebelum && rata > sebelum * .87) { skala /= .8; paten = true; ukur(); }
          else if (rata > 26 && skala > .5) { sebelum = rata; skala *= .8; ukur(); }
          else sebelum = 0;
          bingkai = jumlah = 0;
        }
      }
    }
    gambar();
    if (!diam()) minta();
  }
  function minta() { if (!jalan && tampak && !document.hidden) jalan = requestAnimationFrame(putaran); }

  const ubin = new Image();
  ubin.onload = () => {
    try { siapkan(ubin); } catch (e) { console.error('[pabrik]', e); return; }
    if (scrollY > 40 || location.hash) awal = 0;
    ukur(); kini = tujuan;
    addEventListener('scroll', gulir, { passive: true });
    new ResizeObserver(() => { ukur(); minta(); }).observe(pabrik);
    new IntersectionObserver(e => { tampak = e[0].isIntersecting; bingkai = jumlah = 0; minta(); }).observe(pabrik);
    document.addEventListener('visibilitychange', () => { bingkai = jumlah = 0; minta(); });
    if (matchMedia('(hover: hover)').matches) addEventListener('pointermove', e => { tikus[0] = e.clientX / innerWidth * 2 - 1; tikus[1] = e.clientY / innerHeight * 2 - 1; }, { passive: true });
    kanvas.addEventListener('webglcontextlost', () => { pabrik.classList.remove('hidup'); tampak = false; });
    const tombol = pabrik.querySelector('.jeda');
    tombol.hidden = TENANG.matches;
    tombol.addEventListener('click', () => { jeda = !jeda; tombol.setAttribute('aria-pressed', jeda); gulir(); minta(); });
    TENANG.addEventListener('change', () => { tombol.hidden = TENANG.matches; gulir(); minta(); });
    pabrik.classList.add('hidup');
    gulir(); minta();
    pabrik.pabrikUji = { // [web-uji] dipakai skrip foto dan pengukur
      foto(t, w) { cancelAnimationFrame(jalan); jalan = 1; kini = t; awal = 0; waktu = w; gambar(); },
      info: () => ({ sisi: nStatis, gerak: jGerak.n, pijar: jPijar.n, skala, kini, awal, waktu, w: kanvas.width, h: kanvas.height, galat: gl.getError() }),
    };
  };
  ubin.src = 'web/ubin.png';
})();
