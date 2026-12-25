"""[web] Changelog. Rilis baru yang belum ditulis di sini ditambahkan oleh rilis.js dari GitHub (bahasa Inggris)."""
from alat import T, daftar, jar

RILIS = [
    ("1.47.0", "25 Desember 2026", "25 December 2026", ["26.2", "26.3", "1.21.11"],
     ("Belajar Slimefun lewat animasi", "Learn Slimefun with animations"), [
        ("**Ponder: animasi 3D di dalam game.** Tahan [[W]] pada sebuah item, lalu lihat cara membangun dan memakainya langkah demi langkah. Ada 33 animasi.", "**Ponder: 3D animations inside the game.** Hold [[W]] on an item to see how to build and use it, step by step. There are 33 animations."),
        ("**Wiki Slimefun untuk pemula**: apa yang dikerjakan lebih dulu, cara membangun 13 mesin dasar, dan arti pesan yang muncul saat mesin tidak jalan.", "**A Slimefun wiki for beginners**: what to do first, how to build the 13 basic machines, and what the messages mean when a machine does not work."),
        ("**Energy dan Cargo dijelaskan dengan garis sambungan.** Jarak antar bagian dihitung per blok: paling banyak 6 blok di antaranya untuk listrik, dan 5 blok untuk cargo.", "**Energy and Cargo explained with visible lines.** The distance is counted block by block: at most 6 blocks in between for energy and 5 for cargo."),
        ("**Ponder untuk Networks**: penyimpanan, transfer, listrik, dan autocraft.", "**Ponder for Networks**: storage, transfers, power and automatic crafting."),
        ("**Progres ikan Magic Fishing.** Tekan [[Shift]] + [[J]] untuk melihat ikan mana yang sudah ada di Aquarium atau Refinery, dan mana yang belum.", "**Magic Fishing progress.** Press [[Shift]] + [[J]] to see which fish are already in an Aquarium or a Refinery and which are not."),
        ("**AutoMake mendukung Fast Mob Data Infuser**, dan gambar Mob Data Card dari resource pack tampil di item aslinya.", "**AutoMake supports the Fast Mob Data Infuser**, and Mob Data Card textures from your resource pack show on the real item."),
        ("Tekan [[U]] pada mesin dasar untuk melihat semua barang yang dibuat di sana.", "Press [[U]] on a basic machine to see everything made there."),
        ("Perbaikan: kalau listrik mesin tidak cukup untuk satu putaran besar, AutoMake mencoba jumlah yang lebih kecil.", "Fixed: when a machine lacks the power for a large round, AutoMake tries a smaller amount."),
     ]),
    ("1.42.0", "24 Desember 2026", "24 December 2026", ["26.2", "26.3", "1.21.11"],
     ("Wiki dalam bahasa Indonesia", "Wikis in Indonesian"), [
        ("**Keempat wiki di dalam game sekarang tersedia dalam bahasa Indonesia**: Networks, GCE, Cultivation, dan SlimeTinker.", "**All four in-game wikis are now available in Indonesian**: Networks, GCE, Cultivation and SlimeTinker."),
        ("Bahasanya mengikuti bahasa Minecraft Anda. Tombol di pojok kanan atas wiki menggantinya kapan saja. Nama item dan efek tetap Inggris supaya sama dengan di server.", "The wikis follow your Minecraft language, and a button in the top right corner switches it at any time. Item and effect names stay in English to match the server."),
        ("Mesin yang baru Anda taruh langsung diberi label **Empty**, tanpa perlu dibuka dulu.", "A machine you just placed is labeled **Empty** right away, without opening it first."),
        ("Label isi mesin ikut berubah saat Anda menempel isi dengan **Input Configurator** dari SlimeFrame.", "Machine labels now update when you paste with SlimeFrame's **Input Configurator**."),
     ]),
    ("1.40.0", "23 Desember 2026", "23 December 2026", ["26.2", "26.3", "1.21.11"],
     ("Lihat isi mesin tanpa membukanya", "See what is inside your machines"), [
        ("**Isi mesin tampil di atas bloknya** untuk Magic Fish Refinery, Magic Aquarium, Propagation, dan Garden Cloche, termasuk versi compressed. Cukup buka mesinnya sekali.", "**Machine contents show on the block** for the Magic Fish Refinery, Magic Aquarium, Propagation and Garden Cloche, compressed versions included. Open the machine once."),
        ("Merah berarti kosong. Kuning berarti ada masalah, misalnya dua ikan yang berbeda, Genetic Nectar habis, atau hasilnya penuh.", "Red means empty. Yellow means something is wrong, such as two different fish, no Genetic Nectar or a full output."),
        ("Bidik mesinnya untuk melihat isi lengkap, kemungkinan hasil silangan di Propagation, dan kapan terakhir dibuka.", "Aim at a machine to see everything inside, what a Propagation pair can make and when you last opened it."),
        ("**Cari mesin** dengan [[Shift]] + [[J]]: ketik nama ikan, tanaman, atau `empty`, lalu klik barisnya. Mesinnya menyala di dunia.", "**Find machines** with [[Shift]] + [[J]]: type a fish, a plant or `empty` and click the row. Those machines light up in the world."),
        ("**Scan new** berjalan dan membuka mesin yang belum tercatat satu per satu. Ini klik otomatis, jadi cek dulu aturan server Anda.", "**Scan new** walks to the machines that are not recorded yet and opens them one by one. These are automated clicks, so check your server's rules first."),
        ("Tombol [[J]] menyalakan atau mematikan label, dan menghentikan pemindaian.", "[[J]] turns the labels on or off and stops a scan."),
     ]),
    ("1.39.0", "23 Desember 2026", "23 December 2026", ["26.2", "26.3", "1.21.11"],
     ("Wiki Networks dan resep dari Guide", "Networks wiki and recipes from the Guide"), [
        ("**Wiki Networks di dalam game** untuk 315 item: cara mulai, arti setiap mode transfer, dan cara autocraft.", "**An in-game Networks wiki** for 315 items: how to start, what each transfer mode does and how to autocraft."),
        ("Tiga item baru dari update 23 Desember: **Machine Assembly Drive**, **Machine Card**, dan **Machine Card Workshop**, lengkap dengan resep dan cara memakainya.", "Three new items from the 23 December update: **Machine Assembly Drive**, **Machine Card** and **Machine Card Workshop**, with their recipes and how to use them."),
        ("**Item baru di server?** Buka resepnya di Slimefun Guide, dan mod menyimpannya untuk Recipe Viewer dan planner.", "**New item on the server?** Open its recipe in the Slimefun Guide and the mod saves it for the Recipe Viewer and the planner."),
        ("Kalau muncul tombol **Not saved yet**, klik sekali. Halaman Networks menyembunyikan ID item, jadi mod membuka item yang sama lewat pencarian Guide.", "If you see **Not saved yet**, click it once. Networks pages hide the item IDs, so the mod opens the same item through the Guide search."),
        ("Resep yang tersimpan ada di pengaturan, bagian **Guide Recipes**. Di sana Anda juga bisa mengekspor atau menghapusnya.", "Saved recipes are in the settings under **Guide Recipes**, where you can also export or delete them."),
     ]),
    ("1.38.0", "23 Desember 2026", "23 December 2026", ["26.2", "26.3", "1.21.11"],
     ("AutoMake membuat alatnya sendiri", "AutoMake crafts the tools for you"), [
        ("**AutoMake mendukung Fast Crafting Table** untuk alat, senjata, dan armor vanilla. Diamond Hoe dibuat langsung dari Diamond dan Stick, tidak perlu dikumpulkan satu per satu.", "**AutoMake supports the Fast Crafting Table** for vanilla tools, weapons and armor. Diamond Hoes are made from Diamonds and Sticks, so you no longer collect them one by one."),
        ("Caranya: tandai mejanya, lalu klik **+1** di sebelah alat itu pada Raw Materials.", "How to: mark the table, then click **+1** next to the tool under Raw Materials."),
        ("Alat dibuat sedikit-sedikit lalu langsung dipakai, jadi inventori tidak penuh.", "Tools are made a few at a time and used right away, so they do not fill your inventory."),
        ("Alat yang pernah dipakai atau di-enchant tidak lagi dihitung sebagai bahan.", "Worn or enchanted tools no longer count as materials."),
     ]),
    ("1.37.0", "22 Desember 2026", "22 December 2026", ["26.2", "26.3", "1.21.11"],
     ("Tiga wiki yang lebih mudah dibaca", "Three wikis that are easier to read"), [
        ("**Wiki GCE, Cultivation, dan SlimeTinker ditata ulang**, dengan judul bagian, langkah bernomor, dan gambar itemnya.", "**The GCE, Cultivation and SlimeTinker wikis have a new layout** with clear sections, numbered steps and item icons."),
        ("Pilih ayam atau tanaman, lalu lihat **How to get it** untuk tahu cara mendapatkannya.", "Pick a chicken or plant and read **How to get it**."),
        ("SlimeTinker punya tab **Guide** baru yang menjelaskan cara membuat alat dari awal.", "SlimeTinker has a new **Guide** tab that explains how to build your gear from the start."),
        ("Singkatan diganti kata lengkap, dan semua daftar punya scrollbar.", "Full words instead of abbreviations, and a scrollbar on every list."),
        ("Tombol **Plan All** sekarang bernama **Send materials to Planner**.", "**Plan All** is now called **Send materials to Planner**."),
     ]),
    ("1.36.1", "22 Desember 2026", "22 December 2026", ["26.2", "26.3", "1.21.11"],
     ("AutoMake tidak lagi menyendat", "AutoMake no longer slows down"), [
        ("Perbaikan: sisa bahan sekarang disimpan ke peti buffer, jadi inventori tidak penuh dan craft tidak turun jadi satu per satu.", "Fixed: leftover materials now go to your buffer chest, so your inventory no longer fills up and AutoMake no longer drops to one craft at a time."),
        ("Setelah selesai, bahan yang diambil AutoMake tetapi tidak terpakai dikembalikan ke peti buffer.", "When it is done, AutoMake returns the materials it took but did not use to the buffer chest."),
        ("Pastikan minimal satu peti memakai **Buffer: ON** dan masih punya ruang.", "Keep at least one chest with **Buffer: ON** and some free space."),
        ("**Minecraft 1.21.11 didukung lagi**, dengan semua fitur yang sama. AutoMake di versi ini belum diuji di server sungguhan, jadi laporkan kalau ada masalah.", "**Minecraft 1.21.11 is supported again**, with all the same features. AutoMake has not been tested on a real server for this version yet, so please report any problems."),
     ]),
    ("1.36.0", "22 Desember 2026", "22 December 2026", ["26.2", "26.3"],
     ("Satu tombol untuk semuanya", "One key for everything"), [
        ("**AutoMake sekarang ada di dalam planner.** Tekan [[V]], lalu buka tab AutoMake.", "**AutoMake now lives inside the planner.** Press [[V]] and open the AutoMake tab."),
        ("[[V]] juga menghentikan AutoMake, termasuk saat menu mesin sedang terbuka.", "[[V]] also stops AutoMake, even while a machine menu is open."),
        ("Tombol pintas berkurang dari 15 jadi 9. Tombol [[J]], [[G]], [[Y]], dan [[←]] dihapus.", "9 keybinds instead of 15. [[J]], [[G]], [[Y]] and [[←]] are gone."),
        ("Planner pindah ke kiri supaya daftar item di kanan tetap lega, dan susunannya lebih rapi.", "The planner moved to the left so the item list keeps its space, with a tidier layout."),
        ("Perbaikan: menekan [[V]] di atas item saat AutoMake jalan tidak lagi mengganti rencana Anda.", "Fixed: pressing [[V]] over an item while AutoMake runs no longer replaces your plan."),
        ("Pernah mengosongkan tombol [[V]]? Isi lagi **Open Crafting Planner / Stop AutoMake** di Controls.", "Did you unbind [[V]]? Set **Open Crafting Planner / Stop AutoMake** again in Controls."),
     ]),
    ("1.35.0", "22 Desember 2026", "22 December 2026", ["26.2", "26.3"],
     ("Resep tampil di layar", "Recipes on your screen"), [
        ("Tampilan **HUD:Recipe** menunjukkan resep langkah sekarang tanpa membuka menu.", "The **HUD:Recipe** view shows the recipe of your current step without a menu."),
        ("**Pin** menempelkan satu resep di layar, tetap ada setelah game dibuka ulang.", "**Pin** keeps one recipe on screen, even after a restart."),
        ("AutoMake mendukung Fast Storage Upgrade Table.", "AutoMake supports the Fast Storage Upgrade Table."),
        ("Perbaikan: AutoMake tidak lagi terhalang slot terkunci dari Inventory Profiles Next.", "Fixed: locked slots from Inventory Profiles Next no longer block AutoMake."),
        ("Perbaikan: AutoMake tidak lagi macet saat Anda berdiri di pinggir blok.", "Fixed: AutoMake no longer gets stuck when you stand at the edge of a block."),
     ]),
    ("1.33.0", "22 Desember 2026", "22 December 2026", ["26.2", "26.3"],
     ("Item vanilla dan meja kerja Networks", "Vanilla items and Networks workbenches"), [
        ("AutoMake mendukung Fast Quantum Workbench dan Fast Expansion Workbench.", "AutoMake supports the Fast Quantum Workbench and Fast Expansion Workbench."),
        ("Tab **Vanilla** berisi 484 item Minecraft yang bisa dibuat mesin Slimefun.", "The **Vanilla** tab lists 484 Minecraft items that Slimefun machines can make."),
        ("Jumlah target bisa diketik langsung, dan planner bisa ditutup dengan [[E]].", "You can type the target amount, and close the planner with [[E]]."),
        ("Penyimpanan yang masih berisi tidak lagi dihitung sebagai bahan.", "Storage items that still hold something no longer count as materials."),
     ]),
    ("1.30.0", "20 Desember 2026", "20 December 2026", ["26.2", "26.3"],
     ("Ambil bahan dari Network Grid", "Materials from the Network Grid"), [
        ("Tandai satu Network Grid, dan AutoMake mengambil semua bahan dari jaringan Anda.", "Mark one Network Grid and AutoMake takes every material from your network."),
        ("AutoMake memeriksa bahan dan ruang peti sebelum mulai.", "AutoMake checks materials and chest space before it starts."),
        ("**Continue** melanjutkan pekerjaan yang sempat berhenti.", "**Continue** carries on after a stop."),
        ("Mendukung Slimefun Resourcepack buatan xMikux.", "Supports the Slimefun Resourcepack by xMikux."),
     ]),
    ("1.27.4", "19 Desember 2026", "19 December 2026", ["26.2", "26.3"],
     ("AutoMake pertama kali hadir", "AutoMake arrives"), [
        ("AutoMake membuat item dengan Fast Machine, sampai 512 sekaligus.", "AutoMake crafts with Fast Machines, up to 512 at a time."),
        ("Bisa berjalan sendiri ke mesin yang jauh dan menyimpan hasil ke peti buffer.", "It can walk to distant machines and store results in buffer chests."),
        ("Target planner sekarang berarti jumlah total yang ingin dimiliki.", "Planner targets now mean the total you want to own."),
     ]),
    ("1.25.0", "18 Desember 2026", "18 December 2026", ["26.2", "26.3"],
     ("Peti berwarna dan area miner", "Colored chests and miner areas"), [
        ("Peti yang dilacak bisa lebih dari satu dan bisa diberi 16 warna.", "Track more than one chest and paint them in 16 colors."),
        ("Area Industrial Miner ditandai otomatis, lengkap dengan titik berikutnya.", "Industrial Miner areas are marked for you, with the next spot."),
        ("Resep lain bisa dipilih untuk tiap langkah.", "Choose another recipe for each step."),
        ("Tampilan baru yang mengikuti gaya Minecraft.", "A new look that matches Minecraft."),
     ]),
    ("1.24.3", "16 Desember 2026", "16 December 2026", ["26.2", "26.3", "26.4", "26.1", "1.21.11"],
     ("Rilis publik pertama", "First public release"), [
        ("Daftar item, resep, Craft Planner, pelacak peti, dan panduan tiga addon.", "Item list, recipes, Craft Planner, chest tracking and guides for three addons."),
        ("Ikon efek ramuan mengecil supaya tidak menutupi daftar item.", "Potion effect icons shrink so they do not cover the item list."),
     ]),
]


# [web-terakhir] Versi dan tanggal bawaan; rilis.js menggantinya dengan rilis terbaru di GitHub.
VERSI = RILIS[0][0]


def terakhir():
    _, tgl_id, tgl_en = RILIS[0][:3]
    return T(f"Terakhir diperbarui: <b data-terakhir>{tgl_id}</b>, versi <span data-terakhir-versi>{VERSI}</span>",
             f"Last updated: <b data-terakhir>{tgl_en}</b>, version <span data-terakhir-versi>{VERSI}</span>")


def rilis(versi, tgl_id, tgl_en, mc, judul, butir):
    unduh = " ".join(f'<a class="tombol mini" href="{jar(versi, x)}">{T("Unduh", "Download")} {x}</a>' for x in mc)
    return (f'<section class="rilis" id="v{versi}" data-rilis="{versi}"><div class="rilis-atas"><h2>{versi}</h2>'
            f'<p>{T(tgl_id, tgl_en)}</p></div><div><h3>{T(*judul)}</h3>{daftar(*butir)}<p class="deret">{unduh}</p></div></section>')


PERUBAHAN = f"""
<div class="wadah sempit" id="changelog">
<h1>Changelog</h1>
<p class="besar">{T("Apa yang berubah di setiap versi, yang terbaru di atas.", "What changed in each version, newest first.")}</p>
<div id="rilis-baru"></div>
{"".join(rilis(*r) for r in RILIS)}
</div>
"""
