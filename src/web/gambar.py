"""[web] Menyiapkan gambar website (docs/web/*.webp) dari foto README dan hasil uji di run/.

Potongannya sengaja membuang obrolan pemain lain dan jendela Alat Pemotong.
"""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

AKAR = Path(__file__).resolve().parents[2]
KE = AKAR / "docs/web"
S = "docs/screenshots/"
HUD = "run/e2e-hud/screenshots/"
DAFTAR = {
    "browser": (S + "01-overlay-browser.png", (650, 30, 1872, 1080)),
    "resep": (HUD + "hud_layar_resep.png", (380, 0, 1280, 720)),
    "kegunaan": (S + "04-uses-viewer.png", (590, 210, 1290, 890)),
    "planner": (S + "05-craft-planner.png", None),
    "hud-daftar": (HUD + "hud_mode_lama.png", (0, 40, 520, 670)),
    "hud-resep": (HUD + "hud_baja.png", (0, 40, 520, 670)),
    "peti-warna": (S + "22-colored-chest-palette-picker.jpg", (360, 105, 765, 520)),
    "peti-dunia": (S + "23-colored-chests-in-world.jpg", (170, 110, 840, 400)),
    "miner": (S + "24-industrial-miner-area-overlay.jpg", (0, 40, 825, 455)),
    "automake-susun": (S + "25-automake-setup.png", None),
    "automake-tandai": (S + "26-automake-mark-button.png", None),
    "automake-tab": (S + "27-automake-screen.png", None),
    "automake-jalan": (S + "28-automake-crafting.png", None),
    "ayam": (S + "13-gce-wiki-tree.png", (456, 186, 1416, 894)),
    "tanaman": (S + "16-cultivation-wiki-tree.png", (456, 186, 1416, 894)),
    "tinker": (S + "18-slimetinker-builder.png", (456, 186, 1416, 894)),
    "networks": (S + "30-networks-wiki.png", None),
    "mesin-label": (S + "31-machine-labels.png", None),
    "mesin-daftar": (S + "32-machine-list.png", None),
    "wiki-slimefun": (S + "33-slimefun-wiki.png", (36, 22, 818, 456)),
    "ponder": (S + "34-ponder-cargo.png", (330, 60, 1258, 640)),
    "ikan-progres": (S + "35-fish-progress.png", (234, 28, 1046, 692)),
    # [web-video] thumbnail YouTube, dari repo video di folder sebelah
    "video-fitur": ("../video-tutorial/fitur/hasil/Thumbnail - Tutorial Semua Fitur.jpg", None),
    "video-automake": ("../video-tutorial/automake/hasil/thumbnail/thumbnail-b.jpg", None),
}
KE.mkdir(exist_ok=True)


def buat(butir):
    nama, (asal, kotak) = butir
    if not (AKAR / asal).exists():
        return f"dilewati, sumber tidak ada: {asal}"
    g = Image.open(AKAR / asal).convert("RGB")
    g = g.crop(kotak) if kotak else g
    g.save(KE / f"{nama}.webp", quality=84, method=6)
    return f"{nama} {g.size} {(KE / f'{nama}.webp').stat().st_size // 1024} KB"


with ThreadPoolExecutor(4) as kolam:
    print(*kolam.map(buat, DAFTAR.items()), sep="\n")

ikon = Image.open(AKAR / "src/main/resources/assets/slimefunrecipeviewer/icon.png").convert("RGBA")
ikon.resize((128, 128), Image.NEAREST).save(KE / "ikon.png", optimize=True)
# kartu pratinjau tautan (Discord, WhatsApp): 1200x630
g = Image.open(AKAR / (S + "27-automake-screen.png")).convert("RGB")
g.crop((0, 24, 1280, 696)).resize((1200, 630), Image.LANCZOS).save(KE / "kartu.jpg", quality=86)
