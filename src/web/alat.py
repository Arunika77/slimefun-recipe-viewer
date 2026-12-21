"""[web] Pembantu kecil untuk isi halaman."""
import re

ALAMAT = "https://arunika77.github.io/slimefun-recipe-viewer/"
REPO = "https://github.com/Arunika77/slimefun-recipe-viewer"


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


def tabel(kepala, *baris):
    return ("<div class=gulir><table><thead><tr>" + "".join(f"<th>{T(*k)}</th>" for k in kepala) + "</tr></thead><tbody>"
            + "".join("<tr>" + "".join(f"<td>{T(*k) if isinstance(k, tuple) else m(k)}</td>" for k in b) + "</tr>" for b in baris)
            + "</tbody></table></div>")


def jar(versi, mc):
    """Tautan unduh langsung; versi untuk 26.2 tidak memakai akhiran."""
    v = versi if mc == "26.2" else f"{versi}%2B{mc}"
    return f"{REPO}/releases/download/v{v}/slimefun-recipe-viewer-{v}.jar"
