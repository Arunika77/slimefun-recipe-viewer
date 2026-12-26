"""[web] Membangun website mod (docs/*.html) dari isi di folder ini.

Jalankan dari mana saja:  py -3.14 src/web/bangun.py
Isi halaman ada di isi_*.py. Setiap kalimat ditulis dua kali lewat T(indonesia, inggris).
Gambar disiapkan terpisah oleh gambar.py karena sumbernya hasil uji di run/.
"""
import html
import re
import sys
from pathlib import Path

SINI = Path(__file__).resolve().parent
sys.path.insert(0, str(SINI))
DOCS = SINI.parents[1] / "docs"

from isi_beranda import BERANDA  # noqa: E402
from isi_pasang import PASANG  # noqa: E402
from isi_wiki import WIKI  # noqa: E402
from isi_resep import RESEP, versi  # noqa: E402
from isi_perubahan import PERUBAHAN, terakhir  # noqa: E402
from isi_pack import PACK  # noqa: E402
from alat import T, ALAMAT, DUKUNG, REPO  # noqa: E402

HALAMAN = [
    ("index.html", T("Beranda", "Home"), "Slimefun Recipe Viewer", BERANDA),
    ("resep.html", T("Resep", "Recipes"), "Resep / Recipes", RESEP),
    ("pasang.html", T("Pasang", "Install"), "Cara pasang / Install", PASANG),
    ("wiki.html", T("Wiki", "Wiki"), "Wiki", WIKI),
    ("pack.html", T("Pack", "Pack"), "Resource pack", PACK),
    ("perubahan.html", T("Changelog", "Changelog"), "Changelog", PERUBAHAN),
]
PABRIK = '\n<link rel="preload" as="image" href="web/ubin.png">\n<script src="web/pabrik.js" defer></script>'
SKRIP = {"index.html": PABRIK, "resep.html": "".join(f'\n<script src="{versi(n)}" defer></script>' for n in ("resep-inti.js", "resep.js"))}
RINGKAS = ("Mod Fabric untuk server Slimefun: lihat resep, rencanakan crafting, dan buat item otomatis. "
           "Unduh untuk Minecraft 26.2, 26.3, dan 1.21.11.")


RINGKAS_RESEP = ("Cari 7.994 resep Slimefun dan addonnya langsung di browser, lengkap dengan hitungan bahan. "
                 "Tanpa memasang mod, bisa di HP dan untuk pemain Bedrock.")


RINGKAS_PACK = ("285 gambar ikan untuk addon Magic Fishing di Slimefun. Pack tambahan gratis untuk To Infinity buatan Racingsky.")


def dukung(berkas):
    """[web-dukung] Tautan di kaki halaman. Tidak dipasang di halaman pack karena pack itu memakai karya Racingsky."""
    return f' <a href="{DUKUNG}">{T("Traktir kopi", "Buy me a coffee")}</a>' if DUKUNG and berkas != "pack.html" else ""


def halaman(berkas, judul, isi):
    menu = "".join(
        f'<a href="{b}"{" aria-current=page" if b == berkas else ""}>{nama}</a>' for b, nama, _, _ in HALAMAN)
    ringkas = {"resep.html": RINGKAS_RESEP, "pack.html": RINGKAS_PACK}.get(berkas, RINGKAS)
    tajuk = judul if berkas == "index.html" else f"{judul} | Slimefun Recipe Viewer"
    return f"""<!DOCTYPE html>
<html lang="id" data-bahasa="id">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(tajuk)}</title>
<meta name="description" content="{ringkas}">
<meta property="og:title" content="{html.escape(tajuk)}">
<meta property="og:description" content="{ringkas}">
<meta property="og:type" content="website">
<meta property="og:url" content="{ALAMAT}{'' if berkas == 'index.html' else berkas}">
<meta property="og:image" content="{ALAMAT}web/kartu.jpg">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="web/ikon.png">
<link rel="stylesheet" href="web/gaya.css">
<script src="web/bahasa.js"></script>
<script src="web/rilis.js" defer></script>
<script src="web/suara.js" defer></script>{SKRIP.get(berkas, "")}
</head>
<body>
<a class="lompat" href="#isi">{T("Langsung ke isi", "Skip to content")}</a>
<header class="atas"><div class="wadah">
<a class="merek" href="index.html"><img src="web/ikon.png" width="36" height="36" alt=""><span>Slimefun Recipe Viewer</span></a>
<nav aria-label="Menu">{menu}</nav>
<div class="bahasa" role="group" aria-label="Bahasa / Language"><button type="button" data-pilih="id">ID</button><button type="button" data-pilih="en">EN</button></div>
<button type="button" class="suara" aria-pressed="true" hidden><svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true"><path d="M3 9h4l5-4v14l-5-4H3z" fill="currentColor"/><path class="gelombang" d="M15.5 9a4 4 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path class="silang" d="M16 9.5l5 5M21 9.5l-5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg><span class="sembunyi">{T("Efek suara", "Sound effects")}</span></button>
</div></header>
<main id="isi">
{isi}
</main>
<footer><div class="wadah">
<p>{terakhir()}</p>
<p>{T("Dibuat oleh Arunika. Gratis dan terbuka dengan lisensi MIT.", "Made by Arunika. Free and open source under the MIT License.")}</p>
<p>{T("Terima kasih kepada Mybezo, yang mengerjakan versi Slimefun dan addon yang menjadi dasar data mod ini, dan kepada semua pembuat aslinya. Mod ini dibuat terpisah dan tidak berafiliasi dengan mereka.", "Thanks to Mybezo, who works on the Slimefun and addon versions this mod's data is based on, and to all of the original authors. This mod is a separate project and is not affiliated with them.")}</p>
<p><a href="{REPO}">{T("Kode sumber", "Source code")}</a> <a href="{REPO}/issues">{T("Lapor masalah", "Report a problem")}</a>{dukung(berkas)}</p>
<p class="kecil">{T("Bukan produk resmi Minecraft, Mojang, Microsoft, maupun Slimefun.", "Not an official product of Minecraft, Mojang, Microsoft or Slimefun.")}</p>
</div></footer>
</body>
</html>
"""


for berkas, _, judul, isi in HALAMAN:
    jadi = halaman(berkas, judul, isi)
    # penjaga: gambar dan tautan dalam situs harus ada, dan kedua bahasa harus berpasangan
    for rujuk in re.findall(r'(?:src|href)="((?!https?:|#)[^"#]+)', jadi):
        if not rujuk.endswith(".html"):
            assert (DOCS / rujuk.split("?")[0]).exists(), f"{berkas}: {rujuk} tidak ada"
        else:
            assert rujuk in [h[0] for h in HALAMAN], f"{berkas}: {rujuk} bukan halaman"
    ids = set(re.findall(r'\bid="([^"]+)"', jadi))
    for jangkar in re.findall(r'href="#([^"]+)"', jadi):
        assert jangkar in ids, f"{berkas}: #{jangkar} tidak ada"
    assert "\u2014" not in jadi, f"{berkas}: ada em-dash"
    assert "[[" not in jadi and "**" not in jadi, f"{berkas}: penanda belum diganti"
    (DOCS / berkas).write_text(jadi, encoding="utf8", newline="\n")
    print(berkas, len(jadi))
(DOCS / ".nojekyll").touch()
