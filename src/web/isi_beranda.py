"""[web] Halaman depan: unduhan dan gambaran fitur."""
from pathlib import Path

from alat import DUKUNG, P, REPO, T, foto, jar, video
from isi_perubahan import VERSI, terakhir
from ubin import NAMA

UBIN = ",".join(NAMA)
UNDUHAN = int(Path(__file__).with_name("unduhan.txt").read_text())  # [web-unduhan] angka saat website dibangun
LAMA = [("26.4", "1.24.3"), ("26.1", "1.24.3")]


def tombol(mc, versi):
    return f"""<a class="unduh" data-mc="{mc}" href="{jar(versi, mc)}">
<span class="unduh-judul">{T(f"Download untuk {mc}", f"Download for {mc}")}</span>
<span class="unduh-ket">{T("Versi mod", "Mod version")} <b data-versi>{versi}</b></span></a>"""


def henti(id_judul, en_judul, id_isi, en_isi, jangkar):
    """[web-pabrik] Satu perhentian kamera: kartu fitur di depan mesin yang sedang disorot."""
    return f"""<div class="henti" data-henti><div class="wadah"><article class="papan">
<h2>{T(id_judul, en_judul)}</h2>{P(id_isi, en_isi)}
<p><a class="tombol" href="wiki.html#{jangkar}">{T("Baca di wiki", "Read the wiki")}</a></p></article></div></div>"""


# [web-dukung] hanya tampil kalau alat.DUKUNG sudah diisi
DUKUNGAN = f"""
<section class="pita" id="dukung"><div class="wadah server">
<h2>{T("Traktir kopi untuk pembuatnya", "Buy the developer a coffee")}</h2>
{P("Mod ini gratis dan semua fiturnya tetap terbuka untuk semua orang. Kalau mod ini membantu dan Anda ingin mendukung pengerjaannya, Anda bisa mentraktir kopi lewat Saweria, misalnya dengan QRIS, GoPay, OVO, atau DANA. Sukarela, berapa pun nilainya.",
   "This mod is free, and every feature stays open to everyone. If it helped you and you want to support the work, you can buy me a coffee through Saweria. It is an Indonesian site and takes Indonesian payment methods such as QRIS, GoPay, OVO and DANA. It is voluntary, in any amount.")}
<p><a class="tombol" href="{DUKUNG}">{T("Traktir kopi", "Buy me a coffee")}</a></p>
</div></section>
""" if DUKUNG else ""


BERANDA = f"""
<section class="pabrik" id="pabrik">
<div class="panggung"><canvas data-ubin="{UBIN}" aria-hidden="true"></canvas><div class="label" aria-hidden="true"></div>
<button type="button" class="jeda" aria-pressed="false" hidden>{T("Jeda animasi", "Pause animation")}</button></div>
<div class="jalur">
<div class="henti mula" data-henti><div class="wadah"><div class="sambut">
<h1>{T("Semua resep Slimefun, langsung di dalam game", "Every Slimefun recipe, right inside the game")}</h1>
<p class="besar">{T("Cari item, lihat resepnya, lalu biarkan mod ini menghitung semua bahan yang Anda butuhkan. Cukup dipasang di komputer Anda, server tidak perlu memasang apa pun.",
"Find an item, see its recipe, and let the mod work out every material you need. You only install it on your own computer. The server does not need anything.")}</p>
<div class="unduhan" id="unduh">{tombol("26.2", VERSI)}{tombol("26.3", VERSI)}{tombol("1.21.11", VERSI)}</div>
<p class="terakhir">{terakhir()}. {T(f"Sudah diunduh <b data-unduhan>{UNDUHAN}</b> kali.", f"Downloaded <b data-unduhan>{UNDUHAN}</b> times.")} <a href="perubahan.html">{T("Lihat apa yang baru", "See what is new")}</a></p>
<p class="kecil">{T("Angka di tombol adalah versi Minecraft Anda. Butuh Fabric dan Fabric API.", "The number on the button is your Minecraft version. Needs Fabric and Fabric API.")}
<a href="pasang.html">{T("Baru pertama kali? Lihat cara pasang", "First time? See how to install")}</a> {T("atau", "or")} <a href="#video">{T("tonton video tutorialnya", "watch the video tutorials")}</a></p>
<p>{T('Main di Bedrock atau HP? <a href="resep.html">Cari resep di sini, tanpa memasang mod</a>', 'On Bedrock or a phone? <a href="resep.html">Look up recipes here, with no mod</a>')}</p>
<details><summary>{T("Pakai Minecraft versi lain?", "On another Minecraft version?")}</summary>
{P("Versi ini masih memakai mod 1.24.3, jadi belum punya AutoMake, peti berwarna, dan fitur baru lainnya.",
   "These still use mod version 1.24.3, so they do not have AutoMake, colored chests and other newer features.")}
<ul class="lama">{"".join(f'<li><a data-mc="{mc}" href="{jar(v, mc)}">Minecraft {mc}{" / 26.1.1 / 26.1.2" if mc == "26.1" else ""} (mod <span data-versi>{v}</span>)</a></li>' for mc, v in LAMA)}</ul></details>
</div></div></div>
{henti("Lihat resep setiap item", "See the recipe for every item", "5.097 item dan 7.997 resep dari Slimefun dan 18 addon, tampil di samping inventory. Klik bahannya untuk melihat cara membuatnya.", "5,097 items and 7,997 recipes from Slimefun and 18 addons, shown next to your inventory. Click any material to see how it is made.", "resep")}
{henti("Dari bijih sampai barang jadi", "From raw ore to the finished item", "Pilih item yang ingin dibuat. Craft Planner menghitung semua langkah dan bahan dasarnya, urut dari yang pertama.", "Pick what you want to make. The Craft Planner works out every step and raw material, in the order you need them.", "planner")}
{henti("Biarkan mesin yang bekerja", "Let the machines do the work", "AutoMake mengambil bahan, mengisi Fast Machine Anda, dan membuat item sampai target tercapai.", "AutoMake takes materials, loads your Fast Machines and crafts until the target is reached.", "automake")}
{henti("Peti berwarna, isinya ikut dihitung", "Colored chests that count", "Isi peti masuk ke hitungan planner. Beri petinya salah satu dari 16 warna supaya mudah dicari.", "Chest contents count in the planner. Paint each chest in one of 16 colors to find it fast.", "peti")}
{henti("Langkah berikutnya selalu terlihat", "Your next step stays in view", "Resep dan daftar langkah tampil di layar saat Anda bermain, tanpa membuka menu.", "The recipe and the step list stay on your screen while you play, with no menu open.", "hud")}
{henti("Tambang tanpa tumpang tindih", "Mine with no overlap", "Area Industrial Miner ditandai di dunia, lengkap dengan titik berikutnya yang pas di sebelahnya.", "Industrial Miner areas are marked in the world, with the next spot placed right beside them.", "miner")}
<div class="henti akhir" data-henti><div class="wadah"><article class="papan">
<h2>{T("Pasang di game Anda", "Add it to your game")}</h2>
{P("Pilih versi Minecraft Anda. Gratis, dan server tidak perlu memasang apa pun.", "Pick your Minecraft version. It is free, and the server does not need anything.")}
<div class="unduhan">{tombol("26.2", VERSI)}{tombol("26.3", VERSI)}{tombol("1.21.11", VERSI)}</div></article></div></div>
</div></section>

<section class="pita" id="video"><div class="wadah">
<h2>{T("Tonton cara pakainya", "Watch how it works")}</h2>
{P("Dua video pendek yang direkam langsung di dalam game.", "Two short videos recorded in the game. The narration is in Indonesian, with English subtitles.")}
<div class="petak">{video("fitur")}{video("automake")}</div>
</div></section>

<section><div class="wadah dua">
<div><h2>{T("Tampilannya di dalam game", "What it looks like in the game")}</h2>
{P("Craft Planner dan daftar item dibuka dalam satu layar. Bahan yang sudah Anda punya otomatis dikurangkan dari hitungan.",
   "The Craft Planner and the item list share one screen. Materials you already have are subtracted for you.")}
<p><a class="tombol" href="wiki.html#planner">{T("Pelajari Craft Planner", "Learn the Craft Planner")}</a></p></div>
{foto("planner", 1280, 720, "Craft Planner di kiri, daftar item di kanan.", "The Craft Planner on the left, the item list on the right.")}
</div></section>

<section class="pita"><div class="wadah dua">
{foto("automake-tab", 1280, 720, "Tab AutoMake: bahan, mesin, dan peti diperiksa sebelum mulai.", "The AutoMake tab checks materials, machines and chests before it starts.")}
<div><h2>{T("Sekali tandai, tinggal tekan Start", "Mark once, then press Start")}</h2>
{P("Tandai mesin dan tempat penyimpanan sekali saja. Setelah itu cukup pilih target, buka tab AutoMake, lalu tekan **Start**. Tekan [[V]] kapan saja untuk berhenti.",
   "Mark your machines and storage once. After that, pick a target, open the AutoMake tab and press **Start**. Press [[V]] at any time to stop.")}
{P("AutoMake tersedia di Minecraft 26.2, 26.3, dan 1.21.11. Tidak semua server mengizinkan otomasi, jadi baca aturan server Anda dulu.",
   "AutoMake is available on Minecraft 26.2, 26.3, and 1.21.11. Not every server allows automation, so read your server rules first.")}
<p><a class="tombol" href="wiki.html#automake">{T("Pelajari AutoMake", "Learn AutoMake")}</a></p></div>
</div></section>

<section><div class="wadah dua">
<div><h2>{T("Bingung cara membangunnya?", "Not sure how to build it?")}</h2>
{P("Tahan [[W]] pada sebuah item untuk melihat animasi 3D: blok mana yang ditaruh lebih dulu, berapa jaraknya, dan bagian mana yang diklik.",
   "Hold [[W]] on an item to watch a 3D animation: which block goes first, how far apart they can be, and where to click.")}
{P("Ada untuk mesin dasar, listrik, cargo, dan Networks.", "Available for basic machines, energy, cargo and Networks.")}
<p><a class="tombol" href="wiki.html#belajar">{T("Belajar Slimefun", "Learn Slimefun")}</a></p></div>
{foto("ponder", 928, 580, "Animasi Cargo di dalam game.", "The Cargo animation in the game.")}
</div></section>

<section class="pita"><div class="wadah server">
<h2>{T("Resource pack ikan Magic Fishing", "Magic Fishing fish resource pack")}</h2>
{P("285 ikan dengan gambarnya masing-masing, sebagai tambahan gratis untuk To Infinity buatan Racingsky.", "285 fish with their own pictures, as a free add-on for To Infinity by Racingsky.")}
<p><a class="tombol" href="pack.html">{T("Lihat dan unduh", "See and download")}</a></p>
</div></section>

<section><div class="wadah server">
<h2>{T("Belum punya server Slimefun?", "Need a Slimefun server?")}</h2>
{P("Coba **Hama Universe**. Data resep di mod ini disesuaikan dengan addon yang ada di sana.",
   "Try **Hama Universe**. The recipe data in this mod follows the addons used there.")}
<p>Java: <code>hamauniverse.my.id</code><br>Bedrock: <code>hamauniverse.my.id</code>, port <code>12022</code></p>
<p class="kecil">{T('Mod ini hanya untuk Minecraft Java. Pemain Bedrock bisa memakai <a href="resep.html">halaman resep</a>.', 'This mod is for Minecraft Java only. Bedrock players can use the <a href="resep.html">recipe page</a>.')}</p>
</div></section>
{DUKUNGAN}"""
