"""[web-pack] Resource pack tambahan ikan Magic Fishing. Izin Racingsky 25-12-2026: gratis, terpisah, dengan kredit dan tautan Modrinth."""
from alat import P, REPO, T, daftar

VERSI_PACK = "1.0.0"
BERKAS = f"{REPO}/releases/download/fish-pack-{VERSI_PACK}/Magic-Fishing-Fish-{VERSI_PACK}.zip"
MODRINTH = "https://modrinth.com/resourcepack/to-infinity"
KOLOM, BARIS = 19, 15  # susunan docs/web/ikan.png, 32 piksel per ikan
CONTOH = [('Diamond', 213), ('Steel Ingot', 240), ('Gold 24K', 279), ('Redstone', 167), ('Emerald', 214), ('Copper Ingot', 199), ('Cactus', 41), ('Totem of Undying', 259)]


def ikan(nama, i):
    return (f'<li><span class="ikan" style="background-position:{i % KOLOM / (KOLOM - 1) * 100:.3f}% {i // KOLOM / (BARIS - 1) * 100:.3f}%"></span>'
            f"{nama}</li>")


def langkah(judul, *isi):
    return f"<li><h2>{judul}</h2>{''.join(isi)}</li>"


PACK = f"""
<div class="wadah sempit pack">
<h1>{T("Resource pack ikan Magic Fishing", "Magic Fishing fish resource pack")}</h1>
<p class="besar">{T("285 ikan dari Magic Fishing, masing-masing dengan gambarnya sendiri. Anda langsung tahu ikan mana yang menghasilkan Diamond, Steel, atau Redstone.",
"285 fish from Magic Fishing, each with its own picture. You can tell at a glance which one gives Diamonds, Steel or Redstone.")}</p>
<ul class="contoh-ikan">{"".join(ikan(n, i) for n, i in CONTOH)}</ul>
<div class="unduhan"><a class="unduh" href="{BERKAS}"><span class="unduh-judul">{T("Download pack ikan", "Download the fish pack")}</span>
<span class="unduh-ket">{T("Versi", "Version")} {VERSI_PACK}, 490 KB. Minecraft 26.2, 26.3, 1.21.11</span></a>
<a class="unduh kedua" href="{MODRINTH}"><span class="unduh-judul">{T("Download To Infinity", "Download To Infinity")}</span>
<span class="unduh-ket">{T("Pack utama buatan Racingsky, di Modrinth", "The main pack by Racingsky, on Modrinth")}</span></a></div>
<p class="catatan">{T("Pack ini adalah tambahan untuk **To Infinity** buatan Racingsky dan dibagikan dengan izinnya. To Infinity tidak ada di dalam berkas ini, jadi unduh juga dari Modrinth.",
"This pack is an add-on for **To Infinity** by Racingsky and is shared with permission. To Infinity is not inside this file, so download it from Modrinth too.")}</p>

<ol class="langkah">
{langkah(T("Unduh kedua pack", "Download both packs"), P("Simpan berkas `.zip` apa adanya. Jangan diekstrak.", "Keep the `.zip` files as they are. Do not extract them."))}
{langkah(T("Masukkan ke folder resource pack", "Put them in the resource pack folder"),
  P("Di Minecraft, buka **Options → Resource Packs → Open Pack Folder**, lalu pindahkan kedua berkas ke sana.", "In Minecraft, open **Options → Resource Packs → Open Pack Folder** and move both files there."))}
{langkah(T("Aktifkan dengan urutan yang benar", "Turn them on in the right order"),
  P("Pindahkan keduanya ke kolom kanan. Pack ikan harus berada **di atas** To Infinity.", "Move both to the right column. The fish pack must be **above** To Infinity."),
  P("Kalau Minecraft bilang To Infinity dibuat untuk versi lama, pilih **Yes**.", "If Minecraft says To Infinity was made for an older version, choose **Yes**."))}
</ol>

<h2>{T("Semua ikannya", "Every fish")}</h2>
<div class="lembar-ikan"><img src="web/ikan.png" width="608" height="480" loading="lazy" alt="{'285 ikan Magic Fishing'}"></div>

<h2>{T("Yang perlu diketahui", "Good to know")}</h2>
{daftar(("Item lain tidak berubah. Pack ini hanya mengatur cod, salmon, dan tropical fish yang berasal dari Magic Fishing. Ikan Minecraft biasa tetap sama.",
         "Nothing else changes. The pack only covers cod, salmon and tropical fish that come from Magic Fishing. Normal Minecraft fish look the same."),
        ("Mod Slimefun Recipe Viewer tidak wajib. Kalau dipasang, gambar ikannya juga tampil di daftar item dan resep.",
         "You do not need the Slimefun Recipe Viewer mod. If you use it, the pictures also show in the item list and recipes."),
        ("Hanya untuk Minecraft Java.", "For Minecraft Java only."),
        ("Pack ini gratis. Jangan dijual atau diunggah ulang. Bagikan saja tautan halaman ini.", "This pack is free. Please do not sell or re-upload it. Share the link to this page instead."))}

<h2>{T("Kredit", "Credits")}</h2>
{daftar(('<a href="' + MODRINTH + '">To Infinity</a> buatan **Racingsky**. Sebagian ikan memakai ikon ingot dan item dari pack ini. Hak ciptanya tetap milik Racingsky.',
         '<a href="' + MODRINTH + '">To Infinity</a> by **Racingsky**. Some fish use its ingot and item icons. All rights to them stay with Racingsky.'),
        ("Magic Fishing buatan **MyBezo**.", "Magic Fishing by **MyBezo**."),
        ("Gambar ikan buatan **Arunika**.", "Fish textures by **Arunika**."))}
</div>
"""
