"""[web] Cara pasang untuk pemula."""
from alat import P, T, daftar, jar, tabel
from isi_perubahan import VERSI


def langkah(judul_id, judul_en, isi):
    return f"<li><h2>{T(judul_id, judul_en)}</h2>{isi}</li>"


PASANG = f"""
<div class="wadah sempit">
<h1>{T("Cara pasang", "How to install")}</h1>
<p class="besar">{T("Ada empat langkah. Tutup Minecraft dulu sebelum mulai.", "There are four steps. Close Minecraft before you start.")}</p>
<ol class="langkah">
{langkah("Pasang Fabric", "Install Fabric",
  P('Fabric adalah program kecil yang membuat Minecraft bisa memakai mod. Unduh dari <a href="https://fabricmc.net/use/installer/">situs resmi Fabric</a>, buka, pilih versi Minecraft Anda (26.2, 26.3, atau 1.21.11), lalu klik **Install**.',
    'Fabric is a small program that lets Minecraft use mods. Download it from the <a href="https://fabricmc.net/use/installer/">official Fabric site</a>, open it, choose your Minecraft version (26.2, 26.3, or 1.21.11) and click **Install**.')
  + P("Launcher lain biasanya punya pilihan Fabric sendiri di daftar versinya. Kalau ada, pakai yang itu saja.",
      "Many other launchers list Fabric among their versions. If yours does, use that instead."))}
{langkah("Unduh dua berkas", "Download two files",
  f'''<ul><li>{T("Slimefun Recipe Viewer, pilih sesuai versi Minecraft:", "Slimefun Recipe Viewer, matching your Minecraft version:")}
<div class="unduhan"><a class="tombol" data-mc="26.2" href="{jar(VERSI, "26.2")}">{T("Untuk 26.2", "For 26.2")}</a> <a class="tombol" data-mc="26.3" href="{jar(VERSI, "26.3")}">{T("Untuk 26.3", "For 26.3")}</a> <a class="tombol" data-mc="1.21.11" href="{jar(VERSI, "1.21.11")}">{T("Untuk 1.21.11", "For 1.21.11")}</a></div></li>
<li>{T('<a href="https://modrinth.com/mod/fabric-api/versions">Fabric API</a>, pilih berkas dengan versi Minecraft yang sama.', '<a href="https://modrinth.com/mod/fabric-api/versions">Fabric API</a>, for the same Minecraft version.')}</li></ul>'''
  + P('<a href="https://modrinth.com/mod/modmenu/versions">Mod Menu</a> boleh ditambahkan kalau Anda ingin membuka pengaturan mod dari menu utama.',
      '<a href="https://modrinth.com/mod/modmenu/versions">Mod Menu</a> is optional. It lets you open the mod settings from the main menu.'))}
{langkah("Masukkan ke folder mods", "Put them in the mods folder",
  P("Di Windows, tekan [[Windows]] + [[R]], ketik alamat ini, lalu tekan [[Enter]]:", "On Windows, press [[Windows]] + [[R]], type this address and press [[Enter]]:")
  + "<pre>%appdata%\\.minecraft</pre>"
  + P("Buka folder `mods`. Kalau belum ada, buat folder baru dengan nama itu. Pindahkan kedua berkas `.jar` ke dalamnya tanpa diekstrak.",
      "Open the `mods` folder. If it is not there, create it. Move both `.jar` files into it. Do not extract them.")
  + P("Kalau Anda memakai modpack atau launcher lain, folder mods-nya bisa berada di tempat berbeda. Cari tombol seperti **Open Folder** di launcher Anda.",
      "Modpacks and other launchers can use a different mods folder. Look for a button such as **Open Folder** in your launcher."))}
{langkah("Jalankan dan coba", "Start and try it",
  P("Pilih profil **Fabric** di launcher, lalu masuk ke server Slimefun. Buka inventory dengan [[E]]. Daftar item akan muncul di sebelah kanan.",
    "Choose the **Fabric** profile in the launcher and join a Slimefun server. Open your inventory with [[E]]. The item list appears on the right.")
  + P('Tekan [[V]] untuk membuka planner. Selanjutnya baca <a href="wiki.html">wiki</a>.', 'Press [[V]] to open the planner. Then continue with the <a href="wiki.html">wiki</a>.')
  + P('Bisa juga <a href="https://youtu.be/N6diDfdWEQs">menonton video semua fiturnya</a>, sekitar 6 menit.', 'You can also <a href="https://youtu.be/N6diDfdWEQs">watch a video of every feature</a>, about 6 minutes, in Indonesian with English subtitles.'))}
</ol>

<h2>{T("Memperbarui mod", "Updating the mod")}</h2>
{P("Tutup game, hapus berkas `slimefun-recipe-viewer` yang lama dari folder mods, lalu masukkan yang baru. Jangan simpan dua versi sekaligus. Pengaturan, target, dan peti Anda tidak hilang.",
   "Close the game, delete the old `slimefun-recipe-viewer` file from the mods folder and add the new one. Do not keep two versions. Your settings, targets and chests are kept.")}

<h2>{T("Kalau tidak berhasil", "If it does not work")}</h2>
{tabel((("Yang terjadi", "What happens"), ("Coba ini", "Try this")),
 (("Game menolak jalan dan menyebut Fabric API", "The game refuses to start and mentions Fabric API"), ("Fabric API belum ada di folder mods, atau versinya untuk Minecraft lain.", "Fabric API is missing from the mods folder or is made for another Minecraft version.")),
 (("Game menyebut versi Minecraft yang salah", "The game mentions the wrong Minecraft version"), ("Unduh berkas mod sesuai versi Minecraft yang Anda jalankan.", "Download the mod file that matches the Minecraft version you run.")),
 (("Game menyebut Java", "The game mentions Java"), ("Minecraft 26 butuh Java 25, dan Minecraft 1.21.11 butuh Java 21. Launcher resmi sudah menyediakannya. Di launcher lain, pilih versi Java itu di pengaturan.", "Minecraft 26 needs Java 25, and Minecraft 1.21.11 needs Java 21. The official launcher includes it. In other launchers, choose that Java version in the settings.")),
 (("Game jalan, tetapi daftar item tidak muncul", "The game runs but there is no item list"), ("Pastikan yang dijalankan adalah profil Fabric. Lalu buka inventory dan tekan [[Ctrl]] + [[O]], karena daftarnya bisa saja tersembunyi.", "Make sure you started the Fabric profile. Then open your inventory and press [[Ctrl]] + [[O]], because the list may be hidden.")),
)}
{daftar(('Mod ini tidak jalan di Minecraft Bedrock atau di HP. Sebagai gantinya, buka <a href="resep.html">halaman resep</a> di browser.', 'This mod does not run on Minecraft Bedrock or on phones. Use the <a href="resep.html">recipe page</a> in your browser instead.'),
        ("Mod ini memakai Fabric. Forge dan NeoForge tidak didukung.", "This mod uses Fabric. Forge and NeoForge are not supported."))}
</div>
"""
