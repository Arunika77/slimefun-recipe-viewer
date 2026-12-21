// [web-bahasa] Indonesia bawaan; pilihan disimpan, dan ?lang=en bisa dibagikan sebagai tautan.
(function () {
  var akar = document.documentElement;
  function simpan(b) { try { localStorage.setItem('sfrv-bahasa', b); } catch (e) { /* mode privat */ } }
  function baca() { try { return localStorage.getItem('sfrv-bahasa'); } catch (e) { return null; } }
  function pasang(b) {
    akar.dataset.bahasa = b;
    akar.lang = b;
    document.querySelectorAll('[data-pilih]').forEach(function (t) {
      t.setAttribute('aria-pressed', String(t.dataset.pilih === b));
    });
  }
  var diminta = new URLSearchParams(location.search).get('lang');
  if (diminta === 'id' || diminta === 'en') simpan(diminta);
  else diminta = baca();
  pasang(diminta === 'en' ? 'en' : 'id');
  document.addEventListener('DOMContentLoaded', function () {
    pasang(akar.dataset.bahasa);
    document.querySelectorAll('[data-pilih]').forEach(function (t) {
      t.addEventListener('click', function () { simpan(t.dataset.pilih); pasang(t.dataset.pilih); });
    });
    // di HP daftar isi wiki tertutup dulu supaya tidak memenuhi layar
    var isi = document.querySelector('details.isi');
    if (isi && matchMedia('(max-width: 899px)').matches) isi.open = false;
  });
})();
