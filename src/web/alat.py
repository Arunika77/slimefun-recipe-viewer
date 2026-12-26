"""[web] Pembantu kecil untuk isi halaman."""
import re

ALAMAT = "https://arunika77.github.io/slimefun-recipe-viewer/"
REPO = "https://github.com/Arunika77/slimefun-recipe-viewer"
# [web-dukung] Alamat halaman donasi, misalnya https://saweria.co/nama. Selama kosong, tombolnya tidak ditampilkan.
DUKUNG = ""


def m(teks):
    """[[V]] jadi tombol keyboard, **teks** jadi tebal, `teks` jadi kode."""
    teks = re.sub(r"\[\[(.+?)\]\]", r"<kbd>\1</kbd>", teks)
    teks = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", teks)
    return re.sub(r"`(.+?)`", r"<code>\1</code>", teks)


def T(indonesia, inggris):
    if indonesia == inggris:
        return m(indonesia)
    return f'<span lang="id">{m(indonesia)}</span><span lang="en">{m(inggris)}</span>'


def P(indonesia, inggris):
    return f"<p>{T(indonesia, inggris)}</p>"


def daftar(*butir, urut=False):
    t = "ol" if urut else "ul"
    return f"<{t}>" + "".join(f"<li>{T(*b)}</li>" for b in butir) + f"</{t}>"


def foto(nama, lebar, tinggi, indonesia, inggris, malas=True):
    """Foto yang bisa diklik untuk ukuran penuh."""
    return (f'<figure><a href="web/{nama}.webp"><img src="web/{nama}.webp" width="{lebar}" height="{tinggi}"'
            f'{" loading=lazy" if malas else ""} alt="{indonesia}"></a>'
            f"<figcaption>{T(indonesia, inggris)}</figcaption></figure>")


# [web-video] kunci: id YouTube, lama video, judul (ID, EN), isi (ID, EN); gambarnya docs/web/video-<kunci>.webp
VIDEO = {
    "fitur": ("N6diDfdWEQs", "6:14", ("Semua fitur, tombol, dan wiki", "All features, keys and wikis"),
              ("Mulai di sini kalau baru memasang mod. Isinya cara melihat resep, memakai planner, melacak peti, dan membuka semua wiki.",
               "Start here if you just installed the mod. It covers recipes, the planner, tracked chests and every wiki.")),
    "automake": ("o1kScaRpc24", "5:02", ("Cara pakai AutoMake", "How to use AutoMake"),
                 ("Dari menyiapkan dan menandai mesin sampai item jadi sendiri.",
                  "From setting up and marking the machines to items that craft themselves.")),
}


def video(kunci, tingkat="h3"):
    """[web-video] Kartu yang membuka video di YouTube. Gambarnya disimpan sendiri, jadi YouTube baru dihubungi sesudah diklik."""
    kode, lama, judul, isi = VIDEO[kunci]
    return (f'<a class="kartu video" href="https://youtu.be/{kode}"><span class="video-gambar">'
            f'<img src="web/video-{kunci}.webp" width="1280" height="720" loading=lazy alt="">'
            f'<svg viewBox="0 0 68 48" aria-hidden="true"><rect x="2" y="2" width="64" height="44" rx="10"/><path d="M27 14v20l18-10z"/></svg>'
            f'<span class="video-lama">{lama}</span></span>'
            f'<{tingkat}>{T(*judul)}</{tingkat}>{P(*isi)}</a>')


def tabel(kepala, *baris):
    return ("<div class=gulir><table><thead><tr>" + "".join(f"<th>{T(*k)}</th>" for k in kepala) + "</tr></thead><tbody>"
            + "".join("<tr>" + "".join(f"<td>{T(*k) if isinstance(k, tuple) else m(k)}</td>" for k in b) + "</tr>" for b in baris)
            + "</tbody></table></div>")


def jar(versi, mc):
    """Tautan unduh langsung; versi untuk 26.2 tidak memakai akhiran."""
    v = versi if mc == "26.2" else f"{versi}%2B{mc}"
    return f"{REPO}/releases/download/v{v}/slimefun-recipe-viewer-{v}.jar"
