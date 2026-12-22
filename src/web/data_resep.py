"""[web-data] Meringkas data resep mod untuk halaman resep di web.

Jalankan setiap kali recipes.json berubah:  py -3.14 src/web/data_resep.py
Hasil: docs/web/resep-data.json dan docs/web/ikon-item.png. Yang dibaca browser (docs/web/resep.js):
  addon  [id, nama]          grup  nama
  tipe   [kunci, nama, 1 kalau resepnya boleh dihitung planner untuk item Slimefun]
  item   [kunci, nama, addon, grup, ikon, keterangan]   addon -1 = vanilla, -2 = tag, mob, dan ramuan
  resep  [bagian, tipe, bentuk, hasil, isi, catatan]    hasil/isi = nomor item, atau [nomor, jumlah, catatan, nama khusus]; -1 = kosong
  tag    {nomor item: [nomor anggota]}
"""
import json
import re
import sys
from pathlib import Path

from PIL import Image

from ikon_item import gambar, pilih

AKAR = Path(__file__).resolve().parents[2]
WEB = AKAR / "docs" / "web"
KOLOM = 32


def nama_dari_id(k):
    return " ".join(p.capitalize() for p in k.split(":")[-1].replace("#", "_").split("_") if p)


def ringkas():
    d = json.loads((AKAR / "src/main/resources/assets/slimefunrecipeviewer/recipes.json").read_text(encoding="utf8"))
    java = (AKAR / "src/main/java/id/arunika/sfrecipes/data/CraftPlanner.java").read_text(encoding="utf8")
    # daftar mesin yang tidak dihitung diambil dari kode mod, supaya web dan mod tidak pernah berbeda
    bukan = set(re.findall(r'"(\w+)"', re.search(r"NON_CRAFT_RECIPE_TYPES = Set\.of\((.*?)\);", java, re.S)[1]))
    assert len(bukan) > 90
    addon = [a["id"] for a in d["addons"]]
    grup = [g["key"] for g in d["groups"]]
    tipe = list(d["recipe_types"])
    bagian = sorted({r["section"] for r in d["recipes"]})
    bentuk = sorted({r["shape_mode"] for r in d["recipes"]})

    ikon, item, nomor = {}, [], {}

    def tambah(kunci, nama, a, g, dasar, warna, vanilla, ket):
        nomor[kunci] = len(item)
        item.append([kunci, nama, a, g, ikon.setdefault(pilih(nama, dasar, warna, vanilla), len(ikon)), ket])

    for k, i in d["items"].items():
        assert i["key"] == k
        ket = "\n".join(b["text"] for b in i["lore"]).strip("\n")
        tambah(k, i["name"], addon.index(i["addon"]), grup.index(i["group"]) if i["group"] in grup else -1, i["base"], i["color"], False, ket)

    def slot(s):
        if not s:
            return -1
        k = s["id"]
        if k not in nomor:
            assert s["kind"] != "sf", k
            tambah(k, nama_umum[k], -1 if s["kind"] == "vanilla" else -2, -1, s.get("base") or k, "white", True, "")
        for t in s.get("tag_items", []):
            if t not in nomor:
                tambah(t, nama_dari_id(t), -1, -1, t, "white", True, "")
        if s.get("tag_items"):
            tag[nomor[k]] = [nomor[t] for t in s["tag_items"]]
        n, c, ada = nomor[k], s["count"], s.get("note")
        # satu id bisa punya nama lain di petak tertentu, mis. furnace = "Any Machine or Generator"
        if s["name"] != item[n][1]:
            return [n, c, ada or 0, s["name"]]
        return [n, c, ada] if ada else [n, c] if c != 1 else n

    tag, resep = {}, []
    # nama umum = nama yang cocok dengan id-nya kalau ada, kalau tidak nama yang pertama ditemui
    nama_umum = {}
    for r in d["recipes"]:
        for s in [*r["grid"], r["output"]]:
            if s and (s["id"] not in nama_umum or s["name"] == nama_dari_id(s["id"])):
                nama_umum[s["id"]] = s["name"]
    for r in d["recipes"]:
        isi = [slot(s) for s in r["grid"]]
        while isi and isi[-1] == -1:
            isi.pop()
        resep.append([bagian.index(r["section"]), tipe.index(r["recipe_type"]), bentuk.index(r["shape_mode"]), slot(r["output"]), isi, r.get("meta_note") or 0])

    baris = -(-len(ikon) // KOLOM)
    peta = Image.new("RGBA", (KOLOM * 16, baris * 16))
    for (b, w), n in ikon.items():
        peta.paste(gambar(b, w), (n % KOLOM * 16, n // KOLOM * 16))
    return peta, {
        "addon": [[a["id"], a["name"]] for a in d["addons"]], "grup": [g["name"] for g in d["groups"]],
        "tipe": [[k, t["name"], 0 if k in bukan else 1] for k, t in d["recipe_types"].items()],
        "bagian": bagian, "bentuk": bentuk, "kolom": KOLOM, "baris": baris, "item": item, "resep": resep, "tag": tag}


if __name__ == "__main__":
    peta, data = ringkas()
    peta.quantize(255).save(WEB / "ikon-item.png", optimize=True)
    teks = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    (WEB / "resep-data.json").write_text(teks, encoding="utf8", newline="\n")
    import gzip
    print("item", len(data["item"]), "resep", len(data["resep"]), "ikon", data["baris"] * KOLOM, "| KB", len(teks.encode()) // 1024,
          "| gzip KB", len(gzip.compress(teks.encode())) // 1024, "| png KB", (WEB / "ikon-item.png").stat().st_size // 1024)
    if len(sys.argv) > 1:
        latar = Image.new("RGBA", peta.size, "#eef2ec")
        latar.alpha_composite(peta)
        latar.resize((peta.width * 3, peta.height * 3), 0).save(sys.argv[1])
