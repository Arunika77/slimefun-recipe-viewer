"""[web-ubin] Menggambar tekstur 16x16 untuk adegan pabrik di halaman depan.

Semua ubin digambar dari nol di sini. Tidak ada tekstur Minecraft atau resource pack yang disalin.
Hasil: docs/web/ubin.png (satu kolom, tiap ubin 16x16). Urutannya = urutan NAMA.
Jalankan:  py -3.14 src/web/ubin.py [contoh.png]
"""
import random
import sys
from pathlib import Path

from PIL import Image

U = {}


def warna(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def geser(c, d):
    return tuple(max(0, min(255, int(v + d))) for v in c[:3]) + (c[3],)


class Ubin:
    """Kanvas 16x16 kecil dengan alat gambar piksel."""

    def __init__(self, nama, dasar=None, ragam=0, gumpal=True):
        self.p = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
        self.r = random.Random(nama)
        U[nama] = self
        if dasar:
            self.isi(0, 0, 16, 16, dasar, ragam, gumpal)

    def isi(self, x0, y0, x1, y1, c, ragam=0, gumpal=False):
        c = warna(c)
        for y in range(y0, y1):
            geser_baris = 0
            for x in range(x0, x1):
                if not gumpal or x == x0 or self.r.random() < .55:
                    geser_baris = self.r.choice((-1, -.5, 0, 0, .5, 1)) * ragam
                self.p[y % 16][x % 16] = geser(c, geser_baris)
        return self

    def titik(self, x, y, c):
        self.p[y % 16][x % 16] = warna(c) if isinstance(c, str) else c
        return self

    def tambah(self, x0, y0, x1, y1, d):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.p[y % 16][x % 16] = geser(self.p[y % 16][x % 16], d)
        return self

    def bingkai(self, x0, y0, x1, y1, terang, gelap):
        """Tepi timbul: atas dan kiri terang, bawah dan kanan gelap."""
        self.tambah(x0, y0, x1, y0 + 1, terang).tambah(x0, y0 + 1, x0 + 1, y1, terang)
        return self.tambah(x0 + 1, y1 - 1, x1, y1, -gelap).tambah(x1 - 1, y0 + 1, x1, y1 - 1, -gelap)

    def pola(self, x0, y0, baris, peta):
        for j, b in enumerate(baris):
            for i, k in enumerate(b):
                if k in peta:
                    c = peta[k]
                    self.p[y0 + j][x0 + i] = (0, 0, 0, 0) if c is None else warna(c)
        return self

    def salin(self, nama):
        lain = Ubin(nama)
        lain.p = [b[:] for b in self.p]
        return lain


def bata(nama, c, nat, tinggi, lebar, ragam=7, timbul=12):
    u = Ubin(nama, nat, 4)
    for n, y in enumerate(range(0, 16, tinggi)):
        for x in range(-(lebar // 2) * (n % 2), 16, lebar):
            nada = u.r.choice((-6, -2, 0, 3, 6))
            for j in range(y, y + tinggi - 1):
                for i in range(x, x + lebar - 1):
                    if 0 <= i < 16 or n % 2:
                        d = nada + u.r.choice((-1, 0, 0, 1)) * ragam
                        d += timbul if j == y else (-timbul if j == y + tinggi - 2 else 0)
                        u.titik(i, j, geser(warna(c), d))
    return u


# --- bangunan ---
Ubin("batu", "#7d8284", 9)
Ubin("batu_halus", "#a3a7a8", 4).bingkai(0, 0, 16, 16, 12, 22)
Ubin("lempeng_s", "#a3a7a8", 4).bingkai(0, 8, 16, 16, 14, 26).bingkai(0, 0, 16, 8, 14, 26)
bata("bata_sabak", "#4c5260", "#2b2f3a", 8, 8, 5, 12)
bata("ubin_sabak", "#3d4350", "#252932", 4, 8, 5, 9)
Ubin("sabak_poles", "#505766", 5).bingkai(0, 0, 16, 16, 16, 18)
bata("bata_nether", "#4e2229", "#241014", 4, 8, 5, 12)
bata("bata", "#a4543f", "#b9aa9c", 4, 8, 9, 10)

u = Ubin("papan")
for n in range(4):
    u.isi(0, n * 4, 16, n * 4 + 4, ("#b08a52", "#a98349", "#b58f58", "#a57f48")[n], 6, True)
    u.tambah(0, n * 4 + 3, 16, n * 4 + 4, -42).tambah((5, 12, 2, 9)[n], n * 4, (5, 12, 2, 9)[n] + 1, n * 4 + 3, -30)
u = Ubin("besi", "#d9dcdd", 3)
for y in range(0, 16, 4):
    u.tambah(0, y, 16, y + 1, 14).tambah(0, y + 3, 16, y + 4, -26)
u.bingkai(0, 0, 16, 16, 10, 30)
u = Ubin("tembaga", "#c26a4b", 8).bingkai(0, 0, 16, 16, 24, 34)
u.tambah(0, 7, 16, 8, -34).tambah(7, 0, 8, 16, -34).tambah(0, 8, 16, 9, 16).tambah(8, 0, 9, 16, 16)
u = Ubin("tembaga_tua", "#4f9c84", 9).bingkai(0, 0, 16, 16, 20, 30)
for _ in range(18):
    u.titik(u.r.randrange(16), u.r.randrange(16), "#9a7a5c")
u = Ubin("baja", "#5b6470", 4).bingkai(0, 0, 16, 16, 22, 26)
for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
    u.titik(x, y, "#a5afbb").titik(x, y + 1, "#30363e")
u = Ubin("kisi", "#2a3038")
for y in range(16):
    for x in range(16):
        if x % 4 == 0 or y % 4 == 0:
            u.titik(x, y, geser(warna("#717c88"), 16 if y % 4 == 0 else -6))
u = Ubin("garis")
for y in range(16):
    for x in range(16):
        u.titik(x, y, geser(warna("#f2bb1f" if (x + y) % 16 < 8 else "#23262b"), u.r.choice((-6, 0, 6))))
u = Ubin("lampu", "#ffe39a", 6).bingkai(0, 0, 16, 16, 0, 0)
u.isi(0, 0, 16, 1, "#6a4a22").isi(0, 15, 16, 16, "#6a4a22").isi(0, 0, 1, 16, "#6a4a22").isi(15, 0, 16, 16, "#6a4a22")
u.isi(5, 5, 11, 11, "#fff6d2", 3)
u = Ubin("lampu_hijau", "#62e88a", 8)
u.isi(0, 0, 16, 1, "#1c5a37").isi(0, 15, 16, 16, "#1c5a37").isi(0, 0, 1, 16, "#1c5a37").isi(15, 0, 16, 16, "#1c5a37")
u.isi(5, 5, 11, 11, "#d2ffdf", 3)
u = Ubin("langit", "#a9d4f4", 3)
for i in (0, 8):
    u.isi(i, 0, i + 1, 16, "#39424e").isi(0, i, 16, i + 1, "#39424e")

# --- bagian mesin ---
batu_mesin = Ubin("dispenser_s", "#858a8c", 8).bingkai(0, 0, 16, 16, 20, 34)
batu_mesin.tambah(1, 4, 15, 5, -26).tambah(1, 5, 15, 6, 12)
Ubin("dispenser_t", "#7a7f81", 7).bingkai(0, 0, 16, 16, 20, 34).bingkai(2, 2, 14, 14, -18, -12)
MULUT = ["..aaaaaa..", ".abbbbbba.", "abccccccba", "abcddddcba", "abcddddcba", "abccccccba", ".abbbbbba.", "..eeeeee.."]
PETA = {"a": "#5b6062", "b": "#3b3f41", "c": "#232628", "d": "#0c0d0e", "e": "#b3b8ba"}
batu_mesin.salin("dispenser_d").pola(3, 5, MULUT, PETA)
U["dispenser_t"].salin("dispenser_a").pola(3, 4, MULUT, PETA)

u = U["papan"].salin("meja_s").tambah(0, 0, 16, 16, -10)
u.isi(0, 0, 16, 2, "#6b4a28", 6).isi(0, 14, 16, 16, "#6b4a28", 6).isi(0, 2, 2, 14, "#7a5630", 6).isi(14, 2, 16, 14, "#7a5630", 6)
u.salin("meja_d").pola(3, 4, ["mm......bb", "mmm....bb.", "mmmk..kbb.", "..kk.kk...", "...kkk....", "...kkk....", "..kk.kk...", ".kk...kk.."],
                       {"m": "#c9ced1", "b": "#8d9396", "k": "#4c331b"})
u.pola(3, 4, ["bbbb..kkk.", "bbbb..k.k.", ".kk...kkk.", ".kk....k..", ".kk....k..", ".kk....k..", ".kk....k.."], {"b": "#aab0b3", "k": "#4c331b"})
u = Ubin("meja_a", "#c09a5e", 6)
u.isi(0, 0, 16, 1, "#5f4122").isi(0, 15, 16, 16, "#5f4122").isi(0, 0, 1, 16, "#5f4122").isi(15, 0, 16, 16, "#5f4122")
for i in (2, 6, 9, 13):
    u.isi(2, i, 14, i + 1, "#71502c").isi(i, 2, i + 1, 14, "#71502c")
u = U["papan"].salin("buku")
for y in (1, 9):
    u.isi(0, y, 16, y + 6, "#3a2614")
    x = 0
    while x < 16:
        b, c = u.r.choice((1, 2, 2, 3)), u.r.choice(("#9c2f2c", "#2f5fa3", "#3d7f45", "#b98a2d", "#6b3f8d", "#c9bda2"))
        t = u.r.choice((0, 0, 1))
        u.isi(x, y + t, min(16, x + b), y + 6, c, 8)
        u.tambah(x, y + t, min(16, x + 1), y + 6, 18).tambah(x, y + 3, min(16, x + b), y + 4, -30)
        x += b

u = Ubin("piston_a", "#b79159", 6)
u.isi(0, 0, 16, 1, "#7a5a30").isi(0, 15, 16, 16, "#7a5a30").isi(0, 0, 1, 16, "#7a5a30").isi(15, 0, 16, 16, "#7a5a30")
u.isi(4, 4, 12, 12, "#a07b46", 5).bingkai(4, 4, 12, 12, -30, -24)
for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
    u.titik(x, y, "#5a5f63")
u = Ubin("piston_s", "#808587", 8).bingkai(0, 4, 16, 16, 18, 32)
u.isi(0, 0, 16, 4, "#b79159", 6).tambah(0, 3, 16, 4, -46).tambah(0, 0, 16, 1, 16)
u.isi(6, 7, 10, 13, "#5d6265", 3).bingkai(6, 7, 10, 13, -26, -26)
u = Ubin("batang", "#b79159", 6).tambah(0, 0, 5, 16, -20).tambah(11, 0, 16, 16, -34)
u = Ubin("kaca")
for i in range(16):
    for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
        u.titik(x, y, "#bfe0ea")
for x, y in ((3, 5), (4, 4), (5, 3), (3, 7), (4, 6), (5, 5), (6, 4), (7, 3), (11, 12), (12, 11)):
    u.titik(x, y, "#eefaff")
u = Ubin("jeruji")
for y in range(16):
    for x in range(16):
        if x % 5 in (0, 1) or y in (0, 1, 14, 15):
            u.titik(x, y, geser(warna("#8f979c"), 22 if x % 5 == 0 or y in (0, 14) else -26))
u = Ubin("peti_s", "#d2d2d2", 9)
u.isi(0, 0, 16, 2, "#6f6f6f", 6).isi(0, 14, 16, 16, "#6f6f6f", 6).isi(0, 0, 2, 16, "#747474", 6).isi(14, 0, 16, 16, "#747474", 6)
u.isi(0, 5, 16, 7, "#5a5a5a", 4).tambah(2, 7, 14, 8, 20).tambah(2, 2, 14, 3, 20)
u = Ubin("peti_a", "#d2d2d2", 9)
u.isi(0, 0, 16, 2, "#6f6f6f", 6).isi(0, 14, 16, 16, "#6f6f6f", 6).isi(0, 0, 2, 16, "#747474", 6).isi(14, 0, 16, 16, "#747474", 6)
u = Ubin("tanur_s", "#6b7074", 6).bingkai(0, 0, 16, 16, 24, 30)
u.isi(1, 1, 15, 4, "#b9bfc3", 4).bingkai(1, 1, 15, 4, 18, 32).isi(1, 12, 15, 15, "#b9bfc3", 4).bingkai(1, 12, 15, 15, 18, 32)
u = u.salin("tanur_d").isi(3, 5, 13, 11, "#25282b", 3)
u.pola(4, 5, ["ooyyyyoo", "oywwwwyo", "ryyoyyor", "kkkkkkkk", "roryorro", "kkkkkkkk"], {"o": "#ff8a1f", "y": "#ffc53a", "w": "#fff1a8", "r": "#c9430f", "k": "#1b1d1f"})
u = Ubin("tanur_a", "#8f969a", 5).bingkai(0, 0, 16, 16, 22, 32)
for y in (4, 7, 10):
    u.isi(3, y, 13, y + 1, "#2d3134")
Ubin("kuali", "#4a4e54", 6).bingkai(0, 0, 16, 16, 22, 20).tambah(1, 3, 15, 4, -22)
Ubin("landasan", "#4b4e55", 6).bingkai(0, 0, 16, 16, 22, 22)
u = Ubin("gergaji")
for y in range(16):
    for x in range(16):
        d = (x - 7.5) ** 2 + (y - 7.5) ** 2
        if d < 38 or (d < 60 and (x + y * 3) % 4 < 2):
            u.titik(x, y, geser(warna("#c5cbcf"), 18 if d < 6 else (-24 if 10 < d < 18 else 0)))
u = Ubin("ban", "#2f343b", 4)
for y in range(16):
    if y % 8 == 7:
        u.isi(0, y, 16, y + 1, "#1a1d21")
for n in (0, 8):
    for i in range(4):
        for x in (7 - i, 8 + i):
            u.titik(x, n + 1 + i, "#f2bb1f").titik(x, n + 2 + i, "#c08f10")
Ubin("ban_s", "#59626d", 5).bingkai(0, 0, 16, 16, 20, 26)

# --- cairan, api, bijih ---
u = Ubin("lava")
import math  # noqa: E402
for y in range(16):
    for x in range(16):
        a, b = x / 16 * math.tau, y / 16 * math.tau
        v = math.sin(a + 1.3 * math.sin(b)) + math.sin(2 * b + 1.1 * math.cos(a)) + .6 * math.sin(3 * a - b)
        u.titik(x, y, "#fff0a0" if v > 1.55 else "#ffc13b" if v > .8 else "#ff8a1c" if v > -.3 else "#ee5f10" if v > -1.2 else "#bd3a0b")
u = Ubin("air")
for y in range(16):
    for x in range(16):
        a, b = x / 16 * math.tau, y / 16 * math.tau
        v = math.sin(a + math.sin(b)) + math.sin(2 * b - a)
        u.titik(x, y, "#8fd0f5" if v > 1.4 else "#4f9fe0" if v > 0 else "#3a83cb")
for n in range(4):
    u = Ubin(f"api{n}")
    for x in range(16):
        t = 7 + 4 * math.sin(x * 1.1 + n * 1.7) + 3 * math.sin(x * 2.3 - n * 2.4) + u.r.choice((-1, 0, 1))
        t *= 1 - abs(x - 7.5) / 13
        for k in range(int(max(2, t + 3))):
            s = k / max(3, t + 3)
            u.titik(x, 15 - k, "#fff3b0" if s < .25 else "#ffcf45" if s < .5 else "#ff9320" if s < .8 else "#e0480f")
for nama, c, t in (("besi", "#dcae90", "#f3d6c3"), ("emas", "#f6cf3c", "#fff3a0"), ("berlian", "#53e0dd", "#c9fffb"), ("merah", "#e02d22", "#ff8f80")):
    u = Ubin(f"bijih_{nama}", "#565c68", 9)
    for x, y in ((3, 3), (10, 2), (6, 7), (12, 8), (2, 11), (9, 12)):
        for dx, dy, w in ((0, 0, t), (1, 0, c), (0, 1, c), (1, 1, c), (2, 1, c), (1, 2, c)):
            u.titik(x + dx, y + dy, w)
        u.titik(x, y + 2, "#33373f").titik(x + 2, y + 2, "#33373f")
Ubin("batu_dalam", "#4f5561", 10)
u = Ubin("lempung", "#ffffff", 8).bingkai(0, 0, 16, 16, 0, 40)
u = Ubin("slime", "#6fd07a", 8).bingkai(0, 0, 16, 16, 26, 30)
u.isi(4, 4, 12, 12, "#4fae5e", 7).bingkai(4, 4, 12, 12, 16, 16)

NAMA = list(U)

if __name__ == "__main__":
    lembar = Image.new("RGBA", (16, 16 * len(NAMA)))
    for n, nama in enumerate(NAMA):
        for y in range(16):
            for x in range(16):
                lembar.putpixel((x, n * 16 + y), U[nama].p[y][x])
    tujuan = Path(__file__).resolve().parents[2] / "docs" / "web" / "ubin.png"
    lembar.save(tujuan, optimize=True)
    print(len(NAMA), "ubin,", tujuan.stat().st_size, "bita")
    if len(sys.argv) > 1:  # lembar contoh yang diperbesar, untuk diperiksa mata
        c = Image.new("RGBA", (10 * 136, (len(NAMA) + 9) // 10 * 136), (90, 40, 110, 255))
        for n in range(len(NAMA)):
            t = lembar.crop((0, n * 16, 16, n * 16 + 16)).resize((128, 128), Image.NEAREST)
            c.paste(t, (n % 10 * 136 + 4, n // 10 * 136 + 4), t)
        c.save(sys.argv[1])
