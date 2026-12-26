"""[web-resep] Halaman resep di browser, untuk pemain Bedrock dan siapa pun yang tidak bisa memasang mod."""
import hashlib
from pathlib import Path

from alat import T

WEB = Path(__file__).resolve().parents[2] / "docs" / "web"


def versi(nama):
    """Alamat berkas ikut berubah saat isinya berubah, supaya data dan ikon lama di cache tidak tercampur dengan yang baru."""
    isi = (WEB / nama).read_bytes()
    if not nama.endswith(".png"):   # git di Windows bisa mengganti akhiran baris, padahal isinya sama
        isi = isi.replace(bytes([13, 10]), bytes([10]))
    return f"web/{nama}?v={hashlib.sha256(isi).hexdigest()[:10]}"


RESEP = f"""
<div class="wadah resep" id="resep" data-judul="Resep / Recipes" data-sumber="{versi('resep-data.json')}" data-ikon="{versi('ikon-item.png')}">
<div class="resep-atas"><h1>{T("Resep Slimefun", "Slimefun recipes")}</h1>
<p>{T("Langsung di browser, tanpa memasang apa pun. Bisa dipakai di HP dan oleh pemain Bedrock.", "Right in your browser, with nothing to install. Works on phones and for Bedrock players.")}</p></div>
<section class="pencari">
<div class="kotak-cari"><input id="cari" type="search" autocomplete="off" autocapitalize="off" spellcheck="false" enterkeyhint="search" disabled><select id="addon" disabled></select></div>
<p class="jumlah-hasil kecil" role="status"></p>
<ul class="hasil"></ul>
</section>
<section class="rincian" aria-live="off"></section>
<noscript><p class="catatan">{T("Halaman ini butuh JavaScript.", "This page needs JavaScript.")}</p></noscript>
<p class="kecil resep-kaki">{T("Data resep mengikuti addon di server Hama Universe. Di server lain, beberapa resep bisa berbeda. Ikon di halaman ini digambar sendiri, jadi tampilannya tidak sama dengan di game.",
"The recipe data follows the addons on the Hama Universe server. Some recipes can differ on other servers. The icons here are our own drawings, so they do not look the same as in the game.")}</p>
</div>
"""
