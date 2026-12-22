// [web-resep-inti] Data, pencarian, dan hitungan bahan. Tidak menyentuh halaman, jadi bisa diuji lewat Node.
// Aturannya mengikuti RecipeIndex.java dan CraftPlanner.java di mod; src/web/uji_resep.mjs membandingkan hasilnya.
(function (akar) {
  'use strict';
  var DEBU = 'IRON_DUST GOLD_DUST COPPER_DUST TIN_DUST ZINC_DUST ALUMINUM_DUST MAGNESIUM_DUST LEAD_DUST SILVER_DUST SIFTED_ORE'.split(' ');
  var CONTOH = ['ORGANIC_FOOD', 'FERTILIZER', 'ENDER_TALISMAN', 'DEBUG_FISH'];
  var BATAS = 2147483647;

  function Inti(d) {
    var item = d.item.map(function (a, i) { return { i: i, kunci: a[0], nama: a[1], addon: a[2], grup: a[3], ikon: a[4], ket: a[5] }; });
    var hasil = item.map(function () { return []; }), guna = item.map(function () { return []; });
    function slot(s) { return s === -1 ? null : typeof s === 'number' ? { i: s, n: 1 } : { i: s[0], n: s[1], ket: s[2] || '', nama: s[3] }; }
    function anggota(i) { return d.tag[i] || []; }
    var resep = d.resep.map(function (a) {
      var r = { bagian: d.bagian[a[0]], tipe: a[1], bentuk: d.bentuk[a[2]], hasil: slot(a[3]), isi: a[4].map(slot), ket: a[5] || '' };
      (d.tag[r.hasil.i] || [r.hasil.i]).forEach(function (k) { hasil[k].push(r); });
      var sudah = new Set();
      r.isi.forEach(function (s) { if (s) [s.i].concat(anggota(s.i)).forEach(function (k) { if (!sudah.has(k)) { sudah.add(k); guna[k].push(r); } }); });
      return r;
    });
    var nomor = new Map(item.map(function (x) { return [x.kunci, x.i]; }));

    // yang tampil di daftar: semua item Slimefun, lalu item vanilla yang bisa dibuat mesin Slimefun
    var katalog = item.filter(function (x) {
      if (x.addon >= 0) return CONTOH.indexOf(x.kunci) < 0 || hasil[x.i].length || guna[x.i].length;
      return x.kunci.indexOf('minecraft:') === 0 && hasil[x.i].length;
    }).sort(function (a, b) {
      var p = a.addon >= 0, q = b.addon >= 0;
      return p && q ? a.i - b.i : p ? -1 : q ? 1 : a.kunci < b.kunci ? -1 : 1;
    });
    katalog.forEach(function (x) {
      x.kecil = x.nama.toLowerCase();
      var t = new Set(hasil[x.i].map(function (r) { return d.tipe[r.tipe][1]; }));
      x.cari = (x.nama + ' ' + x.kunci.replace(/_/g, ' ') + ' ' + x.kunci + ' ' + (x.addon >= 0 ? d.addon[x.addon][1] : 'vanilla minecraft') + ' '
        + (d.grup[x.grup] || '') + ' ' + Array.from(t).join(' ') + ' ' + x.ket).toLowerCase();
    });

    // [web-cari] nama yang sama persis dulu, lalu awalan, lalu bagian nama, baru keterangan
    function cari(teks, addon) {
      var q = teks.trim().toLowerCase().replace(/\s+/g, ' '), kata = q ? q.split(' ') : [];
      var a = [];
      katalog.forEach(function (x, urut) {
        if (addon !== null && x.addon !== addon) return;
        if (!kata.every(function (k) { return x.cari.indexOf(k) >= 0; })) return;
        var n = !q ? 0 : x.kecil === q ? 0 : x.kecil.indexOf(q) === 0 ? 1 : (' ' + x.kecil).indexOf(' ' + q) >= 0 ? 2
          : kata.every(function (k) { return x.kecil.indexOf(k) >= 0; }) ? 3 : 4;
        a.push([n, n && n < 4 ? x.nama.length : 0, urut, x]);
      });
      a.sort(function (p, q2) { return p[0] - q2[0] || p[1] - q2[1] || p[2] - q2[2]; });
      return a.map(function (p) { return p[3]; });
    }

    // [web-hitung] satu resep per item tanpa berputar, lalu kebutuhan dijumlahkan dulu sebelum dibulatkan per craft
    function pilih(target) {
      var dipilih = new Map(), antre = [target], sudah = new Set(antre);
      function berputar(r, k) {
        var lihat = new Set(), kerja = [r];
        while (kerja.length) {
          var isi = kerja.pop().isi;
          for (var j = 0; j < isi.length; j++) {
            if (!isi[j] || lihat.has(isi[j].i)) continue;
            if (isi[j].i === k) return true;
            lihat.add(isi[j].i);
            if (dipilih.has(isi[j].i)) kerja.push(dipilih.get(isi[j].i));
          }
        }
        return false;
      }
      while (antre.length) {
        var k = antre.shift(), kunci = item[k].kunci;
        if (k !== target && (/^(minecraft|tag):/.test(kunci) || DEBU.indexOf(kunci) >= 0)) continue;
        var r = hasil[k].find(function (c) { return (c.bagian === 'item_recipe' || c.bagian === 'ender_talisman') && d.tipe[c.tipe][2] && !berputar(c, k); });
        if (!r) continue;
        dipilih.set(k, r);
        r.isi.forEach(function (s) { if (s && !sudah.has(s.i)) { sudah.add(s.i); antre.push(s.i); } });
      }
      return dipilih;
    }
    function hitung(target, jumlah) {
      var dipilih = pilih(target), dalam = new Map();
      function ukur(k) {
        if (dalam.has(k)) return dalam.get(k);
        var r = dipilih.get(k), n = 0;
        if (r) { r.isi.forEach(function (s) { if (s) n = Math.max(n, ukur(s.i)); }); n++; }
        dalam.set(k, n);
        return n;
      }
      ukur(target);
      var urut = Array.from(dalam.keys()).sort(function (a, b) { return dalam.get(b) - dalam.get(a) || (item[a].kunci < item[b].kunci ? -1 : 1); });
      var butuh = new Map([[target, jumlah]]), bahan = [], langkah = [], sebutan = new Map();
      // nama khusus petak dipakai kalau semua petak yang meminta item itu menyebutnya sama
      dipilih.forEach(function (r) { r.isi.forEach(function (s) { if (s) { if (!sebutan.has(s.i)) sebutan.set(s.i, s.nama); else if (sebutan.get(s.i) !== s.nama) sebutan.set(s.i, undefined); } }); });
      urut.forEach(function (k) {
        var n = butuh.get(k), r = dipilih.get(k);
        if (!r) { bahan.push({ i: k, n: n, nama: sebutan.get(k) || item[k].nama }); return; }
        var kali = Math.ceil(n / r.hasil.n), isi = new Map();
        r.isi.forEach(function (s) { if (s) isi.set(s.i, Math.min(BATAS, (isi.get(s.i) || 0) + s.n * kali)); });
        isi.forEach(function (v, s) { butuh.set(s, Math.min(BATAS, (butuh.get(s) || 0) + v)); });
        langkah.push({ i: k, butuh: n, kali: kali, jadi: Math.min(BATAS, kali * r.hasil.n), resep: r, isi: Array.from(isi, function (e) { return { i: e[0], n: e[1], nama: (r.isi.find(function (s) { return s && s.i === e[0]; }).nama) || item[e[0]].nama }; }) });
      });
      bahan.sort(function (a, b) { return b.n - a.n; });
      return { bahan: bahan, langkah: langkah.reverse() };
    }

    return { data: d, item: item, resep: resep, hasil: hasil, guna: guna, nomor: nomor, katalog: katalog, cari: cari, hitung: hitung, anggota: anggota };
  }
  akar.IntiResep = Inti;
})(typeof window === 'undefined' ? globalThis : window);
