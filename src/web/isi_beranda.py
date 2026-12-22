"""[web] Halaman depan: unduhan dan gambaran fitur."""
from alat import P, REPO, T, foto, jar
from isi_perubahan import VERSI, terakhir

LAMA = [("26.4", "1.24.3"), ("26.1", "1.24.3")]


def tombol(mc, versi):
    return f"""<a class="unduh" data-mc="{mc}" href="{jar(versi, mc)}">
<span class="unduh-judul">{T(f"Download untuk {mc}", f"Download for {mc}")}</span>
<span class="unduh-ket">{T("Versi mod", "Mod version")} <b data-versi>{versi}</b></span></a>"""


def fitur(id_judul, en_judul, id_isi, en_isi, jangkar):
    return f'<a class="kartu" href="wiki.html#{jangkar}"><h3>{T(id_judul, en_judul)}</h3>{P(id_isi, en_isi)}</a>'


BERANDA = f"""
<section class="pembuka"><div class="wadah dua">
<div>
<h1>{T("Semua resep Slimefun, langsung di dalam game", "Every Slimefun recipe, right inside the game")}</h1>
<p class="besar">{T("Cari item, lihat resepnya, lalu biarkan mod ini menghitung semua bahan yang Anda butuhkan. Cukup dipasang di komputer Anda, server tidak perlu memasang apa pun.",
"Find an item, see its recipe, and let the mod work out every material you need. You only install it on your own computer. The server does not need anything.")}</p>
<div class="unduhan" id="unduh">{tombol("26.2", VERSI)}{tombol("26.3", VERSI)}{tombol("1.21.11", VERSI)}</div>
<p class="terakhir">{terakhir()}. <a href="perubahan.html">{T("Lihat apa yang baru", "See what is new")}</a></p>
<p class="kecil">{T("Angka di tombol adalah versi Minecraft Anda. Butuh Fabric dan Fabric API.", "The number on the button is your Minecraft version. Needs Fabric and Fabric API.")}
<a href="pasang.html">{T("Baru pertama kali? Lihat cara pasang", "First time? See how to install")}</a></p>
<details><summary>{T("Pakai Minecraft versi lain?", "On another Minecraft version?")}</summary>
{P("Versi ini masih memakai mod 1.24.3, jadi belum punya AutoMake, peti berwarna, dan fitur baru lainnya.",
   "These still use mod version 1.24.3, so they do not have AutoMake, colored chests and other newer features.")}
<ul class="lama">{"".join(f'<li><a data-mc="{mc}" href="{jar(v, mc)}">Minecraft {mc}{" / 26.1.1 / 26.1.2" if mc == "26.1" else ""} (mod <span data-versi>{v}</span>)</a></li>' for mc, v in LAMA)}</ul></details>
</div>
{foto("planner", 1280, 720, "Craft Planner di kiri, daftar item di kanan.", "The Craft Planner on the left, the item list on the right.", malas=False)}
</div></section>

<section><div class="wadah">
<h2>{T("Apa saja isinya", "What it does")}</h2>
<div class="petak">
{fitur("Daftar item dan resep", "Item list and recipes", "5.094 item dan 7.994 resep dari Slimefun dan 18 addon, tampil di samping inventory.", "5,094 items and 7,994 recipes from Slimefun and 18 addons, shown next to your inventory.", "resep")}
{fitur("Craft Planner", "Craft Planner", "Pilih item yang ingin dibuat. Semua langkah dan bahan dasarnya dihitung otomatis.", "Pick what you want to make and get every step and raw material, all the way down.", "planner")}
{fitur("AutoMake", "AutoMake", "Mengambil bahan, mengisi Fast Machine, dan membuat item sampai target tercapai.", "Takes materials, loads your Fast Machines and crafts until the target is reached.", "automake")}
{fitur("Peti berwarna", "Colored chests", "Isi peti ikut dihitung di planner, dan petinya bisa diberi 16 warna supaya mudah dicari.", "Chest contents count in the planner, and you can paint chests in 16 colors to find them fast.", "peti")}
{fitur("Resep di layar", "Recipes on your screen", "Langkah berikutnya tetap terlihat saat Anda bermain, tanpa membuka menu.", "Your next step stays visible while you play, with no menu open.", "hud")}
{fitur("Area miner", "Miner areas", "Menandai area Industrial Miner dan menunjukkan titik berikutnya tanpa tumpang tindih.", "Marks Industrial Miner areas and shows the next spot with no overlap.", "miner")}
</div></div></section>

<section class="pita"><div class="wadah dua">
{foto("automake-tab", 1280, 720, "Tab AutoMake: bahan, mesin, dan peti diperiksa sebelum mulai.", "The AutoMake tab checks materials, machines and chests before it starts.")}
<div><h2>{T("Biarkan mesin yang bekerja", "Let the machines do the work")}</h2>
{P("Tandai mesin dan tempat penyimpanan sekali saja. Setelah itu cukup pilih target, buka tab AutoMake, lalu tekan **Start**. Tekan [[V]] kapan saja untuk berhenti.",
   "Mark your machines and storage once. After that, pick a target, open the AutoMake tab and press **Start**. Press [[V]] at any time to stop.")}
{P("AutoMake tersedia di Minecraft 26.2, 26.3, dan 1.21.11. Tidak semua server mengizinkan otomasi, jadi baca aturan server Anda dulu.",
   "AutoMake is available on Minecraft 26.2, 26.3, and 1.21.11. Not every server allows automation, so read your server rules first.")}
<p><a class="tombol" href="wiki.html#automake">{T("Pelajari AutoMake", "Learn AutoMake")}</a></p></div>
</div></section>

<section><div class="wadah server">
<h2>{T("Belum punya server Slimefun?", "Need a Slimefun server?")}</h2>
{P("Coba **Hama Universe**. Data resep di mod ini disesuaikan dengan addon yang ada di sana.",
   "Try **Hama Universe**. The recipe data in this mod follows the addons used there.")}
<p>Java: <code>hamauniverse.my.id</code><br>Bedrock: <code>hamauniverse.my.id</code>, port <code>12022</code></p>
<p class="kecil">{T("Mod ini hanya untuk Minecraft Java.", "This mod is for Minecraft Java only.")}</p>
</div></section>
"""
