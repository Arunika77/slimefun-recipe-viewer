// [web-suara] Efek suara website. Semua suara dibuat di browser (Web Audio), tanpa berkas suara dan tanpa suara Minecraft.
// Baru berbunyi sesudah pengunjung mengklik sesuatu, dan tombol di kepala halaman mematikannya (pilihannya disimpan).
(function () {
  const Konteks = window.AudioContext || window.webkitAudioContext;
  const tombol = document.querySelector('.suara');
  if (!Konteks || !tombol) return;
  const KUNCI = 'sfrv-suara';
  let nyala = true, ctx = null, induk = null, derau = null;
  try { nyala = localStorage.getItem(KUNCI) !== 'mati'; } catch (e) { /* mode privat */ }

  function siap() {
    if (!ctx) {
      ctx = new Konteks();
      const batas = ctx.createDynamicsCompressor();
      induk = ctx.createGain();
      induk.gain.value = .5;
      induk.connect(batas).connect(ctx.destination);
      derau = ctx.createBuffer(1, ctx.sampleRate * 2, ctx.sampleRate);
      const d = derau.getChannelData(0);
      for (let i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1;
    }
    if (ctx.state === 'suspended') ctx.resume();
  }

  // satu nada: mulai t detik dari sekarang, frekuensi f ke g, lama l, keras v
  function nada(t, f, g, l, v, jenis) {
    const o = ctx.createOscillator(), a = ctx.createGain(), m = ctx.currentTime + t;
    o.type = jenis || 'sine';
    o.frequency.setValueAtTime(f, m);
    o.frequency.exponentialRampToValueAtTime(g, m + l);
    a.gain.setValueAtTime(0, m);
    a.gain.linearRampToValueAtTime(v, m + .004);
    a.gain.exponentialRampToValueAtTime(.0001, m + l);
    o.connect(a).connect(induk);
    o.start(m); o.stop(m + l + .02);
  }
  // satu desis: derau lewat penyaring dari frekuensi f ke g; q besar = sempit; naik = lama suaranya membesar
  function desis(t, f, g, l, v, q, jenis, naik) {
    const s = ctx.createBufferSource(), p = ctx.createBiquadFilter(), a = ctx.createGain(), m = ctx.currentTime + t;
    s.buffer = derau;
    p.type = jenis || 'bandpass'; p.Q.value = q || 1;
    p.frequency.setValueAtTime(f, m);
    p.frequency.exponentialRampToValueAtTime(g, m + l);
    a.gain.setValueAtTime(.0001, m);
    a.gain.linearRampToValueAtTime(v, m + (naik || .003));
    a.gain.exponentialRampToValueAtTime(.0001, m + l);
    s.connect(p).connect(a).connect(induk);
    s.start(m, Math.random()); s.stop(m + l + .02);
  }

  const palu = (t, v) => { nada(t, 1250, 1180, .3, v * .35, 'triangle'); nada(t, 2930, 2900, .18, v * .16); desis(t, 3200, 2400, .04, v * .5, 1.5); };
  const piston = t => { desis(t, 900, 260, .16, .32, .9); nada(t + .12, 120, 58, .13, .5); };
  const SUARA = {
    klik() { desis(0, 2300, 1500, .04, .8, 1.2); nada(0, 420, 230, .06, .5, 'triangle'); },
    centang() { nada(0, 520, 780, .07, .34); nada(.05, 780, 1040, .09, .28); },
    nyala() { nada(0, 440, 440, .09, .18, 'triangle'); nada(.08, 660, 660, .14, .18, 'triangle'); },
    unduh() { [523, 659, 784, 1047].forEach((f, i) => nada(i * .07, f, f, .3, .17, 'triangle')); nada(.28, 2093, 2093, .4, .05); },
    // suara mesin saat kamera di halaman depan berhenti di depannya
    api() { desis(0, 520, 300, 1.2, .9, .7, 'lowpass', .25); for (let i = 0; i < 6; i++) desis(.1 + i * .13 + Math.random() * .08, 2600, 1700, .03, .8, 2); },
    tempa() { palu(0, .8); palu(.24, .6); },
    giling() { for (let i = 0; i < 7; i++) desis(i * .085, 700 + i % 2 * 260, 320, .08, .28, 2.2); piston(.62); },
    piston() { piston(0); piston(.34); },
    peti() { desis(0, 420, 760, .26, .16, 7, 'bandpass', .12); nada(.26, 170, 95, .1, .4); },
    air() { desis(0, 900, 520, .8, .6, 1.1, 'bandpass', .2); for (let i = 0; i < 5; i++) nada(.1 + i * .12, 380 + Math.random() * 260, 900, .06, .2); },
    bor() { nada(0, 62, 88, .9, .24, 'sawtooth'); desis(0, 300, 620, .9, .2, 1.4, 'bandpass', .3); piston(.85); },
  };
  function bunyi(nama) {
    if (!nyala) return;
    siap();
    SUARA[nama]();
  }

  function tampil() { tombol.setAttribute('aria-pressed', String(nyala)); }
  tombol.addEventListener('click', () => {
    nyala = !nyala;
    try { localStorage.setItem(KUNCI, nyala ? 'nyala' : 'mati'); } catch (e) { /* mode privat */ }
    tampil();
    bunyi('nyala');
  });
  tombol.hidden = false;
  tampil();

  function jenisnya(e) {
    const s = e.target.closest && e.target.closest('a[href], button, summary, input[type=checkbox]');
    if (!s || s === tombol || s.disabled) return null;
    if (s.matches('input')) return 'centang';
    return s.matches('a[href$=".jar"], a[href$=".zip"]') ? 'unduh' : 'klik';
  }
  // Tetikus: bunyi saat ditekan, supaya sempat terdengar sebelum halaman berganti. Sentuhan dan keyboard: saat klik.
  let tekan = 0;
  addEventListener('pointerdown', e => {
    if (e.pointerType !== 'mouse' || e.button !== 0) return;
    const j = jenisnya(e);
    if (j === 'klik') { tekan = e.timeStamp; bunyi(j); }
  }, true);
  addEventListener('click', e => {
    const j = jenisnya(e);
    if (j && !(j === 'klik' && e.detail && e.timeStamp - tekan < 1500)) bunyi(j);
    tekan = 0;
  }, true);

  // [web-suara-mesin] Halaman depan: satu suara pendek per perhentian, sesudah gulirannya berhenti sebentar.
  const pabrik = document.getElementById('pabrik');
  if (pabrik && 'IntersectionObserver' in window) {
    const MESIN = ['api', 'tempa', 'giling', 'piston', 'peti', 'air', 'bor', 'api'];
    const henti = [...pabrik.querySelectorAll('[data-henti]')];
    const diam = matchMedia('(prefers-reduced-motion: reduce)');
    let kini = 0, tunda = 0;
    const mata = new IntersectionObserver(daftar => daftar.forEach(d => {
      const i = henti.indexOf(d.target);
      if (!d.isIntersecting || i === kini) return;
      kini = i;
      clearTimeout(tunda);
      tunda = setTimeout(() => {
        const jeda = pabrik.querySelector('.jeda');
        // ctx baru ada sesudah klik pertama; browser memang melarang suara sebelum itu
        if (ctx && ctx.state === 'running' && !document.hidden && !diam.matches && pabrik.classList.contains('hidup')
            && jeda.getAttribute('aria-pressed') !== 'true') bunyi(MESIN[i] || 'klik');
      }, 350);
    }), { rootMargin: '-50% 0px -50% 0px' });
    henti.forEach(h => mata.observe(h));
  }
  window.sfrvSuara = { SUARA, bunyi, info: () => ({ nyala, ctx: ctx && ctx.state }) }; // [web-uji]
})();
