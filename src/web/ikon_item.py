"""[web-ikon] Ikon 16x16 untuk halaman resep, digambar dari nol.

Bukan tekstur Minecraft dan bukan tekstur resource pack: situs ini terbuka untuk umum, jadi gambar milik orang lain
tidak disalin. Satu item = bentuk (batangan, debu, mesin, ...) + warna yang ditebak dari namanya.
"""
import re

from PIL import Image, ImageDraw

KAYU, PUTIH, GELAP, MERAH, HIJAU, KACA = "#8a5a2e", "#f4f4ee", "#2a2f38", "#e0483c", "#4fae4a", "#cfeaf2"

# urutan penting: kata yang lebih khusus didahulukan
WARNA = [(k.split("|"), w) for k, w in (
    ("light blue", "#62b8e8"), ("light gray", "#a8adb0"), ("rose gold", "#eda58c"), ("redstone|crimson|ruby|blood|red|tomato|cherry|strawberry|apple", "#d63a34"),
    ("netherite|obsidian", "#4a4048"), ("gold|golden|glowstone|blaze|topaz|yellow|lemon|banana|corn|honey|solar", "#f2c230"),
    ("copper|bronze|brass|orange|carrot|pumpkin|magma|lava|apricot|peach|mango", "#e5823c"), ("emerald|slime|lime|green|cactus|leaf|uranium|kiwi|cucumber|lettuce", "#46b858"),
    ("diamond|prismarine|cyan|aqua|warped|ice|frozen|cryo", "#4fd0cf"), ("lapis|sapphire|blue|water|cobalt|blueberry", "#3f6fd8"),
    ("amethyst|ender|purple|magenta|chorus|void|dragon|grape|plum|eggplant", "#9a5ad0"), ("pink|pig|peony|magical", "#e88ab8"),
    ("coal|carbon|charcoal|black|wither|oil|dark", "#3c4048"), ("damascus|steel|titanium|tungsten|reinforced", "#8792a5"),
    ("iron|silver|tin|aluminum|zinc|magnesium|nickel|quartz|bone|snow|white|salt|sugar|paper|string|wool|egg", "#dfe3e4"),
    ("lead|stone|cobblestone|gravel|gray|andesite|deepslate|flint", "#858b92"),
    ("wood|oak|spruce|birch|jungle|acacia|log|plank|planks|stick|chest|barrel|brown|cocoa|dirt|leather|coffee|chestnut", "#a8733f"),
    ("sand|sandstone|wheat|bread|bamboo|potato", "#dcc584"), ("nether|brick|bricks|netherrack", "#8f3a34"), ("glass", "#bfe4ee"),
)]
CHAT = {"yellow": "#ecc93a", "white": "#d9dee2", "aqua": "#56cfd6", "red": "#e2564c", "green": "#5cc65a", "gold": "#e79a2c", "light_purple": "#dc7fd6",
        "gray": "#9aa0a6", "blue": "#5b74e0", "dark_gray": "#646a72", "dark_purple": "#8b44b8", "dark_red": "#a8322c", "dark_aqua": "#2b969c",
        "dark_green": "#3a8a3c", "dark_blue": "#3448a8", "black": "#33373d"}

# bentuk dari nama, lalu dari item dasarnya; aturan pertama yang cocok dipakai
NAMA = [(re.compile(p, re.I), b) for p, b in (
    (r"\b(fish|cod|salmon|shark|eel|tuna|squid|crab|shrimp)\b", "ikan"), (r"\bchicken\b", "ayam"), (r"singularity|\borb\b|sphere|\bcore\b|\brune\b", "bola"),
    (r"\bingots?\b", "batang"), (r"\bnuggets?\b", "butir"), (r"\bdusts?\b|powder|\bsugar\b|\bsalt\b", "debu"), (r"\bplates?\b|\bsheet\b", "pelat"),
    (r"\bgears?\b|\bcog\b", "gigi"), (r"helmet|\bcap\b|\bhat\b|goggles|\bmask\b", "helm"), (r"chestplate|tunic|elytra|jetpack|\bcape\b", "baju"),
    (r"leggings|pants", "celana"), (r"\bboots\b|shoes", "sepatu"), (r"pickaxe|\bpick\b", "beliung"), (r"\baxe\b|cleaver|hatchet", "kapak"), (r"shovel|spade", "sekop"),
    (r"\bhoe\b|scythe|sickle", "cangkul"), (r"sword|blade|dagger|katana|knife", "pedang"), (r"\bmace\b|hammer", "palu"), (r"\bbow\b|crossbow", "busur"), (r"trident|spear", "tombak"),
    (r"fishing rod|\brod\b.*fish", "pancing"), (r"capacitor|battery|\bcell\b|power bank|charger", "baterai"), (r"solar|panel", "panel"),
    (r"\bcards?\b|blueprint|\bmap\b|\bpaper\b|voucher", "kartu"), (r"\bbook\b|\bguide\b|encyclopedia|tome", "buku"), (r"backpack|\bbag\b|satchel|quiver", "tas"),
    (r"generator|reactor|apiary|\bhive\b", "generator"), (r"\bwire\b|\bcable\b|\bcoil\b|\bstring\b|\brope\b", "kawat"), (r"circuit|\bchip\b|module|processor|encoder", "sirkuit"),
    (r"talisman|amulet|\bring\b|necklace", "jimat"), (r"\bseeds?\b|\bbeans?\b|\bpeas\b|\bnuts?\b", "biji"), (r"sapling|\bbush\b|\bplant\b|\btree\b", "tunas"), (r"\bleaf\b|leaves|\bherb\b|basil|dill|chives", "daun"),
    (r"\bmushroom\b|fungus", "jamur"), (r"juice|potion|bottle|flask|\bvial\b|elixir|\btea\b|coffee|\bsoda\b|molten", "botol"), (r"bucket", "ember"),
    (r"\bsoup\b|\bstew\b|\bbowl\b|salad|curry|ramen", "mangkuk"), (r"\bbread\b|\bcake\b|\bpie\b|cookie|toast|sandwich|burger|pizza", "roti"), (r"\bmeat\b|steak|jerky|bacon|beef|porkchop", "daging"),
    (r"\bcarrot\b|\bpepper\b|radish|parsnip", "wortel"), (r"\bapples?\b|\borange\b|\blemon\b|\bpeach\b|\bberr(y|ies)\b|\bgrape\b|tomato|\bonion\b|potato|\bmango\b|\bpear\b|\bcherry\b|\bkiwi\b|\blime\b|\bplum\b|apricot", "buah"),
    (r"\begg\b", "telur"), (r"\bgems?\b|crystal|\bshard\b|diamond$|emerald$|sapphire|ruby|topaz", "permata"), (r"\blumps?\b|\bnetherite scrap\b|\bcoal\b|charcoal|carbon", "bongkah"),
    (r"\bstar\b", "bintang"), (r"\bore\b", "bijih"), (r"staff|wand|\bstick\b|\brod\b|scepter|wrench", "tongkat"), (r"\bglass\b", "kaca"),
)]
DASAR = [(re.compile(p), b) for p, b in (
    (r"cod$|salmon|tropical_fish|pufferfish", "ikan"), (r"_ingot$|brick$", "batang"), (r"_nugget$", "butir"), (r"dust|powder$|sugar$|_dye$", "debu"), (r"_helmet$", "helm"), (r"_chestplate$|elytra", "baju"),
    (r"_leggings$", "celana"), (r"_boots$", "sepatu"), (r"_pickaxe$", "beliung"), (r"_axe$", "kapak"), (r"_shovel$", "sekop"), (r"_hoe$", "cangkul"), (r"_sword$", "pedang"),
    (r"bow$", "busur"), (r"trident", "tombak"), (r"fishing_rod", "pancing"), (r"potion|bottle", "botol"), (r"bucket$", "ember"), (r"map$|paper$|banner_pattern|name_tag", "kartu"), (r"book$", "buku"),
    (r"chest$|barrel$|shulker_box$|hopper$", "peti"), (r"music_disc", "piringan"), (r"_seeds$|cocoa_beans", "biji"), (r"sapling$|bush$|fern$|grass$|kelp$|vine|bamboo$|sugar_cane|cactus", "tunas"),
    (r"leaves$", "daun"), (r"mushroom|fungus$", "jamur"), (r"poppy|dandelion|tulip|orchid|allium|bluet|daisy|cornflower|lily|rose|lilac|peony|sunflower|blossom|torchflower|petals", "bunga"),
    (r"_log$|_wood$|hyphae|_stem$", "gelondong"), (r"_ore$|debris", "bijih"), (r"glass|ice$", "kaca"), (r"_stew$|soup$|bowl$", "mangkuk"), (r"bread|cake|cookie|pie$", "roti"),
    (r"beef|porkchop|mutton|chicken$|rabbit$|rotten_flesh", "daging"), (r"apple$|berries$|melon_slice|potato$|beetroot$|fruit$", "buah"), (r"carrot$", "wortel"), (r"egg$", "telur"),
    (r"diamond$|emerald$|shard$|quartz$|lapis_lazuli|crystals?$", "permata"), (r"coal$|_scrap$|raw_|flint$|clay_ball|slime_ball|magma_cream", "bongkah"), (r"nether_star|firework_star", "bintang"),
    (r"ender_pearl|ender_eye|snowball|heart_of_the_sea|player_head", "kubus"), (r"stick$|_rod$|bone$|feather|arrow$", "tongkat"), (r"string$|lead$|chain$", "kawat"), (r"leather$|hide$|scute$|membrane", "pelat"),
    (r"furnace|smoker|dispenser|dropper|observer|crafter|table$|stonecutter|loom|anvil|grindstone|beacon|composter|cauldron|respawn_anchor|beehive|jukebox|piston|bookshelf|lectern|comparator|repeater", "mesin"),
)]
MESIN = re.compile(r"machine|electric|auto|factory|extractor|quarry|miner|furnace|grinder|crusher|press|smeltery|freezer|refinery|workbench|chamber|assembler|collector|monitor|controller|fabricator|table|altar|station|oven|transmitter|synthesizer|crafter|grower|constructor|infuser|pump|washer|pan$", re.I)

AKHIR_MESIN = re.compile(r"\b(refinery|machine|factory|extractor|quarry|miner|furnace|grinder|crusher|press|smeltery|freezer|workbench|chamber|assembler|"
                         r"collector|fabricator|table|altar|station|oven|synthesizer|crafter|grower|constructor|infuser|pump|washer|recycler|transformer|aquarium)"
                         r"(\s+(plus|mk\s*\d+|[ivx]+|\d+))*\s*$", re.I)


def pilih(nama, dasar, warna_chat, vanilla):
    """(bentuk, warna) untuk satu item."""
    polos = re.sub(r"\([^)]*\)|\[[^\]]*\]", " ", nama).strip()
    d = dasar.split(":")[-1].split("#")[0]
    bentuk = next((b for p, b in NAMA if p.search(polos)), None) if not vanilla else None
    if not vanilla and " of " not in polos and AKHIR_MESIN.search(polos):   # "Magic Fish Refinery II" itu mesin, "Refinery Fish" itu ikan
        bentuk = "mesin"
    if vanilla or bentuk is None and not MESIN.search(polos):
        bentuk = next((b for p, b in DASAR if p.search(d)), "kubus")
    elif bentuk is None or bentuk in ("bola", "generator") and MESIN.search(polos):
        bentuk = bentuk or "mesin"
    kata = [f" {re.sub(r'[^a-z]+', ' ', polos.lower())} "]
    if vanilla or warna_chat == "white":
        kata.append(f" {d.replace('_', ' ')} ")
    for k in kata:
        for daftar, w in WARNA:
            if any(f" {x} " in k for x in daftar):
                return bentuk, w
    return bentuk, "#9aa0a6" if vanilla else CHAT[warna_chat]


def _ubah(h, f):
    v = [int(h[i:i + 2], 16) for i in (1, 3, 5)]
    return "#%02x%02x%02x" % tuple(round(x * f if f <= 1 else x + (255 - x) * (f - 1)) for x in v)


def gambar(bentuk, w):
    im = Image.new("RGBA", (16, 16))
    g = ImageDraw.Draw(im)
    t, d = _ubah(w, 1.45), _ubah(w, .68)   # terang, dasar gelap
    P = lambda c, *xy: g.polygon(xy, fill=c)  # noqa: E731
    K = lambda c, *xy: g.rectangle(xy, fill=c)  # noqa: E731
    E = lambda c, *xy: g.ellipse(xy, fill=c)  # noqa: E731
    G = lambda c, l, *xy: g.line(xy, fill=c, width=l)  # noqa: E731

    def balok(a, b, c):
        P(a, 8, 1, 14, 4, 8, 7, 2, 4), P(b, 2, 4, 7, 7, 7, 14, 2, 11), P(c, 8, 7, 14, 4, 14, 11, 8, 14)

    def gagang():
        G(KAYU, 2, 3, 13, 10, 6)

    if bentuk == "batang":
        P(t, 5, 5, 12, 5, 14, 8, 3, 8), P(w, 3, 8, 14, 8, 13, 12, 2, 12), P(d, 2, 11, 13, 11, 13, 12, 2, 12)
    elif bentuk == "butir":
        E(w, 4, 5, 11, 11), K(t, 6, 6, 8, 7), K(d, 6, 10, 9, 10)
    elif bentuk == "debu":
        P(w, 8, 5, 14, 12, 2, 12), P(t, 8, 5, 8, 9, 4, 11), K(d, 3, 12, 13, 12), K(t, 11, 6, 11, 6), K(w, 4, 6, 4, 6)
    elif bentuk == "pelat":
        K(w, 3, 3, 12, 12), K(t, 3, 3, 12, 4), K(d, 3, 12, 12, 12), K(d, 5, 6, 5, 6), K(d, 10, 6, 10, 6), K(d, 5, 10, 5, 10), K(d, 10, 10, 10, 10)
    elif bentuk == "gigi":
        E(w, 3, 3, 12, 12), K(w, 7, 1, 8, 14), K(w, 1, 7, 14, 8), K(t, 5, 4, 8, 5), E((0, 0, 0, 0), 6, 6, 9, 9)
    elif bentuk == "helm":
        K(w, 3, 4, 12, 11), K(t, 4, 3, 11, 5), P((0, 0, 0, 0), 6, 8, 9, 8, 9, 12, 6, 12), K(d, 3, 11, 5, 11), K(d, 10, 11, 12, 11)
    elif bentuk == "baju":
        K(w, 4, 3, 11, 13), K(w, 2, 3, 13, 7), K(t, 3, 3, 5, 4), K(t, 10, 3, 12, 4), K((0, 0, 0, 0), 7, 2, 8, 5), K(d, 4, 12, 11, 13)
    elif bentuk == "celana":
        K(w, 4, 2, 11, 13), K(t, 4, 2, 11, 3), K((0, 0, 0, 0), 7, 6, 8, 14), K(d, 4, 12, 6, 13), K(d, 9, 12, 11, 13)
    elif bentuk == "sepatu":
        K(w, 3, 4, 6, 11), K(w, 9, 4, 12, 11), K(d, 2, 10, 6, 11), K(d, 9, 10, 13, 11), K(t, 3, 4, 6, 5), K(t, 9, 4, 12, 5)
    elif bentuk == "pedang":
        G(w, 3, 6, 9, 13, 2), G(t, 1, 6, 8, 12, 2), G(GELAP, 2, 3, 8, 8, 13), G(KAYU, 2, 2, 13, 4, 11)
    elif bentuk == "beliung":
        gagang(), P(w, 4, 2, 10, 2, 14, 6, 14, 12, 12, 12, 11, 7, 9, 5, 4, 4), G(t, 1, 5, 2, 10, 2)
    elif bentuk == "kapak":
        gagang(), P(w, 7, 1, 12, 3, 13, 8, 10, 10, 6, 6), G(t, 1, 7, 2, 11, 4)
    elif bentuk == "sekop":
        G(KAYU, 2, 3, 13, 9, 7), P(w, 10, 2, 13, 2, 13, 6, 10, 8, 7, 5), K(t, 10, 3, 11, 4)
    elif bentuk == "cangkul":
        gagang(), P(w, 5, 2, 12, 2, 13, 5, 10, 6, 9, 4, 5, 4), G(t, 1, 6, 2, 10, 2)
    elif bentuk == "palu":
        gagang(), P(w, 6, 3, 10, 1, 14, 6, 11, 10), G(t, 1, 7, 3, 10, 2)
    elif bentuk == "busur":
        g.arc((-1, 1, 13, 14), -80, 80, fill=w, width=2), G(PUTIH, 1, 7, 2, 7, 13)
    elif bentuk == "tombak":
        G(w, 2, 2, 13, 11, 4), P(t, 9, 3, 14, 1, 12, 6), K(w, 7, 3, 8, 6), K(w, 9, 7, 12, 8)
    elif bentuk == "pancing":
        G(KAYU, 2, 2, 13, 12, 3), G(PUTIH, 1, 13, 3, 13, 11), K(w, 12, 11, 14, 13)
    elif bentuk == "ikan":
        E(w, 2, 4, 11, 11), P(d, 10, 7, 14, 4, 14, 11), K(t, 5, 5, 8, 6), K(GELAP, 4, 7, 4, 7), G(d, 1, 6, 9, 9, 9)
    elif bentuk == "ayam":
        K(PUTIH, 4, 2, 11, 13), K(w, 4, 11, 11, 13), P("#f0a02c", 6, 7, 9, 7, 9, 9, 6, 9), K(MERAH, 7, 10, 8, 11), K(GELAP, 5, 5, 5, 5), K(GELAP, 10, 5, 10, 5), K(w, 6, 1, 9, 2)
    elif bentuk == "bola":
        E(w, 2, 2, 13, 13), E(d, 5, 5, 12, 12), E(w, 5, 5, 10, 10), K(t, 5, 4, 7, 5)
    elif bentuk == "kartu":
        K(PUTIH, 3, 2, 12, 13), K(w, 3, 2, 12, 5), K(d, 5, 8, 10, 8), K(d, 5, 10, 9, 10)
    elif bentuk == "buku":
        K(w, 3, 2, 12, 13), K(d, 3, 2, 4, 13), K(PUTIH, 5, 12, 12, 12), K(t, 7, 5, 10, 6)
    elif bentuk == "tas":
        K(w, 3, 5, 12, 13), K(d, 3, 8, 12, 8), g.arc((5, 1, 10, 8), 180, 360, fill=d, width=1), K(PUTIH, 7, 8, 8, 9)
    elif bentuk == "baterai":
        K(GELAP, 4, 3, 11, 13), K(GELAP, 6, 1, 9, 2), K(w, 5, 5, 10, 12), K(t, 5, 5, 6, 12), P(PUTIH, 8, 5, 6, 9, 8, 9, 7, 12, 10, 8, 8, 8)
    elif bentuk == "panel":
        balok(w, GELAP, "#454c58"), G(t, 1, 5, 3, 11, 5), G(d, 1, 11, 3, 5, 5)
    elif bentuk == "mesin":
        balok("#aab2bb", "#7d8691", "#5d6570"), P(w, 3, 7, 6, 9, 6, 11, 3, 9), K(w, 10, 9, 11, 9), K(t, 7, 3, 9, 4)
    elif bentuk == "generator":
        balok("#59616c", "#454c58", "#363c46"), P(w, 3, 6, 6, 8, 6, 12, 3, 10), P(t, 12, 6, 10, 9, 11, 9, 10, 12, 13, 8, 11, 8), E(w, 6, 2, 10, 5)
    elif bentuk == "kawat":
        g.ellipse((2, 3, 13, 12), outline=w, width=2), g.ellipse((5, 5, 11, 11), outline=d, width=1), G(t, 1, 5, 3, 9, 3)
    elif bentuk == "sirkuit":
        K(w, 3, 3, 12, 12), K(GELAP, 6, 6, 9, 9), [K("#e8c65a", x, y, x, y) for x in (4, 7, 11) for y in (1, 14)], G(t, 1, 4, 4, 11, 4), K("#e8c65a", 4, 7, 4, 7), K("#e8c65a", 11, 9, 11, 9)
    elif bentuk == "jimat":
        g.arc((4, 0, 11, 9), 180, 360, fill="#d9b04a", width=1), P(w, 8, 4, 12, 8, 8, 14, 4, 8), P(t, 8, 5, 8, 9, 5, 8)
    elif bentuk == "biji":
        [(E(w, x, y, x + 3, y + 4), K(t, x + 1, y + 1, x + 1, y + 1)) for x, y in ((3, 3), (9, 4), (5, 9), (10, 10))]
    elif bentuk == "tunas":
        G(HIJAU, 1, 8, 14, 8, 6), E(HIJAU, 2, 7, 7, 11), E(HIJAU, 9, 6, 14, 10), E(w, 5, 1, 11, 7), K(t, 6, 3, 8, 3)
    elif bentuk == "daun":
        P(w, 13, 2, 13, 8, 8, 13, 4, 12, 3, 8, 7, 3), G(d, 1, 2, 14, 11, 5), K(t, 8, 4, 10, 4)
    elif bentuk == "bunga":
        G(HIJAU, 1, 8, 14, 8, 8), E(HIJAU, 9, 10, 12, 12), [E(w, x, y, x + 4, y + 4) for x, y in ((6, 0), (6, 6), (3, 3), (9, 3))], E("#f2c230", 7, 4, 9, 6)
    elif bentuk == "jamur":
        K(PUTIH, 6, 8, 9, 13), E(w, 2, 2, 13, 11), K((0, 0, 0, 0), 2, 9, 5, 12), K((0, 0, 0, 0), 10, 9, 13, 12), K(PUTIH, 6, 9, 9, 13), K(t, 5, 4, 6, 5), K(t, 10, 5, 11, 6)
    elif bentuk == "botol":
        K(KACA, 6, 2, 9, 6), E(KACA, 3, 5, 12, 14), P(w, 4, 9, 11, 9, 11, 11, 9, 13, 6, 13, 4, 11), K(KAYU, 6, 1, 9, 2), K(PUTIH, 5, 8, 5, 9)
    elif bentuk == "ember":
        P("#b9c0c7", 3, 4, 12, 4, 11, 13, 4, 13), E(w, 3, 2, 12, 6), P("#8d959e", 9, 7, 12, 5, 11, 13, 9, 13)
    elif bentuk == "mangkuk":
        P(KAYU, 2, 7, 13, 7, 11, 12, 4, 12), E(w, 2, 4, 13, 9), K(t, 5, 5, 7, 6), K(d, 9, 7, 10, 7)
    elif bentuk == "roti":
        E("#d99a4e", 2, 4, 13, 12), K("#b87533", 3, 9, 12, 12), K(w, 4, 5, 11, 6), K(t, 5, 5, 6, 5)
    elif bentuk == "daging":
        E("#c0603c", 2, 2, 11, 11), E("#dd8a62", 4, 4, 8, 8), G(PUTIH, 2, 10, 10, 13, 13)
    elif bentuk == "wortel":
        P(w, 10, 4, 12, 7, 3, 13, 2, 12), G(t, 1, 9, 5, 5, 10), G(HIJAU, 2, 11, 5, 13, 1), G(HIJAU, 1, 11, 5, 9, 1)
    elif bentuk == "buah":
        E(w, 2, 4, 13, 14), K(t, 5, 6, 6, 8), G(KAYU, 1, 8, 4, 8, 1), P(HIJAU, 9, 3, 12, 1, 12, 3)
    elif bentuk == "telur":
        E(w, 4, 2, 11, 13), K(t, 6, 4, 7, 6), K(d, 8, 9, 9, 10)
    elif bentuk == "permata":
        P(w, 5, 3, 10, 3, 13, 7, 8, 13, 2, 7), P(t, 5, 3, 7, 7, 2, 7), P(d, 9, 7, 13, 7, 8, 13)
    elif bentuk == "bongkah":
        P(w, 5, 3, 10, 2, 13, 6, 12, 11, 7, 13, 3, 11, 2, 7), P(t, 5, 4, 9, 3, 7, 6, 4, 7), P(d, 9, 9, 12, 7, 11, 11, 7, 12)
    elif bentuk == "bintang":
        P(w, 8, 1, 10, 6, 14, 8, 10, 10, 8, 14, 6, 10, 1, 8, 6, 6), P(t, 8, 4, 9, 7, 11, 8, 8, 8, 6, 8, 7, 6)
    elif bentuk == "bijih":
        balok("#a3a8ad", "#858b92", "#6b7178"), K(w, 4, 7, 5, 8), K(w, 3, 10, 4, 10), K(w, 10, 8, 11, 9), K(w, 12, 6, 12, 7), K(w, 7, 3, 9, 4)
    elif bentuk == "tongkat":
        G(w, 2, 2, 13, 12, 3), G(t, 1, 3, 11, 11, 3), K(d, 2, 12, 3, 13)
    elif bentuk == "kaca":
        K(KACA, 2, 2, 13, 13), K(w, 2, 2, 13, 3), K(w, 2, 2, 3, 13), K(w, 12, 2, 13, 13), K(w, 2, 12, 13, 13), G(PUTIH, 1, 5, 8, 8, 5)
    elif bentuk == "peti":
        balok(t, w, d), G(GELAP, 1, 2, 6, 7, 9), G(GELAP, 1, 8, 9, 14, 6), K("#e8e8e0", 7, 8, 8, 10)
    elif bentuk == "piringan":
        E(GELAP, 1, 2, 14, 13), E(w, 5, 5, 10, 10), K(PUTIH, 7, 7, 8, 8)
    elif bentuk == "gelondong":
        balok("#d9b27c", w, d), g.ellipse((5, 3, 11, 5), outline=KAYU), G(d, 1, 4, 6, 4, 12), G(w, 1, 11, 7, 11, 12)
    else:
        balok(t, w, d)
    # garis tepi gelap di sekeliling bentuk, supaya terbaca di latar terang
    p = im.load()
    isi = {(x, y) for x in range(16) for y in range(16) if p[x, y][3]}
    tepi = tuple(int(_ubah(w, .3)[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
    for x in range(16):
        for y in range(16):
            if (x, y) not in isi and any(q in isi for q in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1))):
                p[x, y] = tepi
    return im
