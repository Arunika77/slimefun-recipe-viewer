package id.arunika.sfrecipes.e2e;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.render.GuideReader;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** [e2e-paket] Mode SFR_E2E=paket: tekstur item mod di bawah pack xMikux dan To Infinity, lihat uji_paket.py. */
final class PackE2e {
    private static final Logger LOG = LoggerFactory.getLogger("automake-e2e");
    private static final String X = "file/uji-xmikux.zip";
    private static final String T = "file/uji-toinfinity.zip";
    /** [e2e-paket26] Pack 26.x yang memilih lewat nama; diuji kalau SFR_PACK26 menunjuk berkas .check.json-nya. */
    private static final String N = "file/uji-nama.zip";
    private static final String CHECK = System.getenv("SFR_PACK26");
    /** [tangan] SFR_TANGAN=1: hanya alat, mesin, dan Tech Mob Supreme di pack To Infinity, lalu foto saat dipegang. */
    private static final boolean HAND = System.getenv("SFR_TANGAN") != null;
    /** [pack-ikan] SFR_IKAN=<zip>: To Infinity asli dulu, lalu ditambah pack ikan di atasnya; item lain tidak boleh berubah. */
    private static final boolean FISH = System.getenv("SFR_IKAN") != null;
    private static final String F = "file/uji-ikan.zip";
    private static final boolean SODIUM = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");
    private static final List<List<String>> CASES = FISH ? List.of(List.of(T), List.of(T, F))
            : CHECK != null ? List.of(List.of(), List.of(N)) : HAND ? List.of(List.of(T))
            : List.of(List.of(X), List.of(T), List.of(X, T), List.of(T, X));
    private final Map<String, String> vanilla = new LinkedHashMap<>();

    private static final java.util.Collection<SlimefunData.SlimefunItemDef> ITEMS =
            SlimefunData.loadFromClasspath().items().values();

    /** Model pack xMikux v1.9.0 yang tidak mengisi tekstur partikel; ikonnya sendiri lengkap. */
    private static final List<String> NO_PARTICLE =
            List.of("IE_INFINITY_WORKBENCH", "SMELTERY_CONTROLLER", "SEARED_TANK", "SPOUT");

    private boolean world;
    private int at = -1;
    private int ticks;
    private int pass;
    private int fail;
    private boolean done;
    private CompletableFuture<Void> loading;
    private List<List<ItemStack>> pages = List.of();
    private int page;
    /** [ukuran-slot] halaman mulai nomor ini digambar pada ukuran slot asli. */
    private int slotFrom;
    private int hold = -1;

    /** [tangan] Barang yang dipegang di dunia: tangan kiri atau kanan, sedang dipakai atau tidak, dan kameranya. */
    private record Hold(String key, boolean off, boolean use, net.minecraft.client.CameraType camera) {
    }

    private static final net.minecraft.client.CameraType EYE = net.minecraft.client.CameraType.FIRST_PERSON;
    private static final net.minecraft.client.CameraType FRONT = net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
    private static final List<Hold> HOLDS = List.of(new Hold("SUPREME_BOW_EPIC", false, true, EYE), new Hold("SUPREME_BOW_EPIC", false, true, FRONT),
            new Hold("SUPREME_SHIELD_LEGENDARY", true, false, EYE), new Hold("SUPREME_SHIELD_LEGENDARY", true, true, EYE),
            new Hold("SUPREME_SHIELD_LEGENDARY", false, false, FRONT), new Hold("SUPREME_SHIELD_LEGENDARY", false, true, FRONT),
            new Hold("SUPREME_SPEAR_SUPREME", false, false, EYE), new Hold("SUPREME_SPEAR_SUPREME", false, false, FRONT),
            new Hold("SUPREME_TRIDENT_RARE", false, false, FRONT), new Hold("SUPREME_SWORD_SUPREME", false, false, EYE),
            new Hold("SUPREME_FISHING_ROD_MAGIC", false, false, EYE), new Hold("SUPREME_MACE_EPIC", false, false, FRONT));

    private long animated;
    private int samples;

    /** [beban-animasi] Dipanggil di awal tick, saat tanda "terlihat" milik Sodium dari frame terakhir masih utuh. Panggilan kedua tidak
     *  dihitung: ia hanya menggeser fase, supaya tick yang mengganti gambar (tiap dua tick) dan yang tidak sama-sama terukur. */
    void before(Minecraft mc) {
        if (pages == null || loading == null || hold >= 0 || ticks < 10 || ticks >= 58) {
            return;
        }
        long from = System.nanoTime();
        mc.getTextureManager().tick();
        animated += System.nanoTime() - from;
        samples++;
        mc.getTextureManager().tick();
    }

    void tick(Minecraft mc) {
        if (!world) {
            if (mc.gui.overlay() == null && ++ticks == 60) { // komponen item baru terikat sesudah masuk dunia
                mc.createWorldOpenFlows().createFreshLevel("uji-paket", new LevelSettings("uji-paket", GameType.CREATIVE,
                        LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false), WorldPresets::createTestWorldDimensions, null);
            }
            world = mc.player != null;
            return;
        }
        if (done || mc.gui.overlay() != null) {
            return;
        }
        if (loading == null) {
            if (++ticks < 20) {
                return;
            }
            if (++at == CASES.size()) {
                done = true;
                LOG.info("[e2e] HASIL pass={} fail={}", pass, fail);
                mc.stop();
                return;
            }
            List<String> want = new ArrayList<>(List.of("vanilla", "fabric"));
            want.addAll(CASES.get(at));
            var repo = mc.getResourcePackRepository();
            repo.reload();
            repo.setSelected(want);
            LOG.info("[e2e] paket {}", repo.getSelectedIds());
            check(repo.getSelectedIds().containsAll(CASES.get(at)), "pack terbaca oleh game: " + CASES.get(at));
            loading = mc.reloadResourcePacks();
            ticks = 0;
            return;
        }
        if (!loading.isDone()) {
            return;
        }
        if (hold >= 0) {
            holdTick(mc);
            return;
        }
        if (++ticks == 5) {
            if (FISH) {
                measureFishPack(mc);
            } else if (CHECK != null) {
                measureNames(mc);
            } else if (HAND) {
                measureGear(mc);
                measureEnchantments(mc, true);
                measureAnimation(mc);
            } else {
                measure(mc);
            }
            boolean only = CHECK == null && CASES.get(at).equals(List.of(T));
            slotFrom = HAND ? 0 : 8;
            pages = FISH ? (at == 0 ? List.of(List.of()) : List.of(sample(fish(), 66), sample(fish(), 285))) : HAND ? List.of(gear(), supremeMachines(), supreme().subList(260, 422), supreme().subList(64, 133)) : only ? List.of(tools(), sample(compressed(), 66), sample(cultivation(), 66), supreme().subList(0, 133),
                    resources(), recorded(), supremeMachines(), supremeMobs(), trueSize(), gear(), supremeMachines(), supreme().subList(260, 422), supreme().subList(64, 133)) : List.of(List.of());
            page = 0;
            if (HAND) {
                mc.getWindow().setGuiScale(3);
            }
            mc.gui.setScreen(new Sheet(pages.getFirst(), HAND));
        } else if (ticks == 40) {
            Screenshot.grab(mc.gameDirectory, "paket_" + at + (page > 0 ? "_" + page : "") + ".png",
                    mc.gameRenderer.mainRenderTarget(), 1, m -> { });
        } else if (ticks == 60) {
            double ms = animated / 1e6 / Math.max(1, samples);
            LOG.info("[e2e] halaman {} ({} barang): animasi {} ms per tick dari {} tick", page, pages.get(page).size(),
                    String.format(java.util.Locale.ROOT, "%.3f", ms), samples);
            if (SODIUM && !pages.get(page).isEmpty()) { // sesudah pack dimuat Sodium mengunggah semua gambar sekali, itu tidak dihitung
                check(samples > 0 && ms < 1, "animasi halaman " + page + " ringan (di bawah 1 dari 50 ms per tick)");
            }
            animated = 0;
            samples = 0;
            if (++page < pages.size()) {
                // [ukuran-slot] halaman terakhir: ukuran slot asli pada GUI scale 3, tanpa diperbesar
                mc.getWindow().setGuiScale(page >= slotFrom ? 3 : 2);
                mc.gui.setScreen(new Sheet(pages.get(page), page >= slotFrom));
                ticks = 5;
                return;
            }
            ticks = 0;
            if (HAND) {
                hold = 0;
                return;
            }
            loading = null;
        }
    }

    private void holdTick(Minecraft mc) {
        Hold h = HOLDS.get(hold);
        if (++ticks == 1) {
            mc.gui.setScreen(null);
            mc.options.setCameraType(h.camera());
            ItemStack st = server(SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(h.key(), 1).getItem(), h.key(), false);
            var host = mc.getSingleplayerServer();
            host.execute(() -> {
                var p = host.getPlayerList().getPlayers().getFirst();
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, h.off() ? ItemStack.EMPTY : st.copy());
                p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, h.off() ? st.copy() : ItemStack.EMPTY);
            });
        }
        mc.options.keyUse.setDown(h.use() && ticks > 14);
        if (ticks == 50) {
            check(mc.player.isUsingItem() == h.use(), h.key() + (h.use() ? " sedang dipakai" : " dipegang") + " " + h.camera());
            Screenshot.grab(mc.gameDirectory, "tangan_" + hold + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> { });
        } else if (ticks == 56) {
            mc.options.keyUse.setDown(false);
        } else if (ticks == 64) {
            ticks = 0;
            if (++hold == HOLDS.size()) {
                hold = -1;
                loading = null;
            }
        }
    }

    private void measure(Minecraft mc) {
        SlimefunStackFactory stacks = SlimefunRecipeViewerClient.STACK_FACTORY;
        Map<String, Integer> seen = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        int numbered = 0;
        int custom = 0;
        int changed = 0;
        for (String key : ITEMS.stream().map(d -> d.key()).toList()) {
            ItemStack st = stacks.getStackForSlimefun(key, 1);
            boolean has = st.has(DataComponents.CUSTOM_MODEL_DATA);
            String sprite = sprite(mc, st);
            if (sprite.contains("missing")) {
                missing.add(key);
            }
            if (!has) {
                continue;
            }
            numbered++;
            if (!sprite.startsWith("minecraft:")) {
                custom++;
            }
            seen.merge(sprite.substring(0, Math.max(0, sprite.indexOf(':'))), 1, Integer::sum);
            ItemStack plain = st.copy();
            plain.remove(DataComponents.CUSTOM_MODEL_DATA);
            if (!sprite(mc, plain).equals(sprite)) {
                changed++;
            }
        }
        LOG.info("[e2e] bernomor={} bertekstur pack={} berubah karena nomor={} hilang={} {} asal={}", numbered, custom, changed,
                missing.size(), missing.subList(0, Math.min(12, missing.size())), seen);
        List<String> packs = CASES.get(at);
        boolean onTop = packs.getLast().equals(X);
        if (onTop) {
            check(changed > 1200, "xMikux: nomor memunculkan tekstur pack (" + changed + " dari " + numbered + ")");
        } else {
            check(packs.size() > 1 || changed == 0, "To Infinity tidak berubah oleh nomor (" + changed + ")");
        }
        measureCards(mc);
        measureEnchantments(mc, packs.contains(T));
        if (packs.getLast().equals(T)) {
            measureMaterials(mc);
            measureFish(mc);
            measureTools(mc);
            measureCultivation(mc);
            measureCompressed(mc);
            measureSupreme(mc);
            measureGear(mc);
            measureResources(mc);
            measureRecorded(mc);
            measureAnimation(mc);
        }
        missing.removeAll(NO_PARTICLE);
        check(missing.isEmpty(), "tidak ada tekstur hilang " + missing);
    }

    /** [kartu-mob] Kartu seperti kiriman server (nama umum, id sama) harus bergambar sama dengan kartu di daftar mod. */
    private void measureCards(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        int custom = 0;
        int cards = 0;
        for (var d : ITEMS) {
            if (!d.key().startsWith("IE_MOB_DATA_CARD_") || d.key().endsWith("_EMPTY")) {
                continue;
            }
            cards++;
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            ItemStack server = serverCard(listed.getItem(), d.key().substring("IE_MOB_DATA_CARD_".length()));
            String got = sprite(mc, server);
            custom += got.startsWith("minecraft:") ? 0 : 1;
            ItemStack guide = serverCard(listed.getItem(), d.key().substring("IE_MOB_DATA_CARD_".length()), d.key());
            if (!got.equals(sprite(mc, guide)) || !d.key().equals(GuideReader.slimefunId(guide))
                    || !d.key().equals(GuideReader.slimefunId(server))) {
                wrong.add("guide " + d.key() + "=" + sprite(mc, guide));
            }
            if (!got.equals(sprite(mc, listed)) || !d.key().equals(SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(server))
                    || !"Mob Data Card".equals(server.getHoverName().getString())) {
                wrong.add(d.key() + "=" + got);
            }
        }
        check(cards == 26 && wrong.isEmpty(), cards + " kartu server bergambar sama dengan daftar mod " + wrong);
        check(custom > 10, custom + " kartu server memakai gambar pack");
        ItemStack empty = serverCard(net.minecraft.world.item.Items.CHAINMAIL_CHESTPLATE, "", "IE_MOB_DATA_CARD_EMPTY");
        check(sprite(mc, empty).equals(sprite(mc, SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun("IE_MOB_DATA_CARD_EMPTY", 1))) && !sprite(mc, empty).startsWith("minecraft:"),
                "kartu kosong memakai gambar pack: " + sprite(mc, empty));
        ItemStack plain = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
        check(sprite(mc, serverCard(plain.getItem(), "tidak_ada")).equals(sprite(mc, plain)), "kartu mob asing tidak diubah");
    }

    private static List<ItemStack> fish() {
        return ITEMS.stream().filter(d -> d.group().startsWith("mf_fish")).map(d -> server(SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).toList();
    }

    /** [pack-ikan] Putaran pertama mencatat gambar semua item di To Infinity asli, putaran kedua membandingkannya. */
    private void measureFishPack(Minecraft mc) {
        Map<String, String> now = new LinkedHashMap<>();
        for (var d : ITEMS) {
            if (!d.group().startsWith("mf_fish")) {
                ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
                now.put(d.key(), sprite(mc, listed) + " " + sprite(mc, server(listed.getItem(), d.key(), false)));
            }
        }
        for (var it : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            now.put(it.toString(), sprite(mc, new ItemStack(it)));
        }
        if (at == 0) {
            vanilla.putAll(now);
            long own = now.values().stream().filter(s -> s.startsWith("slimefun:")).count();
            check(own > 500, "To Infinity asli terpasang, " + own + " item Slimefun bergambar pack");
            return;
        }
        List<String> changed = now.entrySet().stream().filter(e -> !e.getValue().equals(vanilla.get(e.getKey())))
                .map(e -> e.getKey() + ": " + vanilla.get(e.getKey()) + " jadi " + e.getValue()).toList();
        check(now.size() == vanilla.size() && changed.isEmpty(), now.size() + " item lain tidak berubah, beda " + changed.size() + " "
                + changed.stream().limit(5).toList());
        measureFish(mc);
        var pack = mc.getResourcePackRepository().getPack(F);
        check(pack.getCompatibility().isCompatible(), "pack ikan cocok dengan versi game (" + pack.getCompatibility() + ")");
    }

    /** [ikan-ajaib] Tiap ikan punya gambar sendiri, lewat ID server maupun lewat nama dari mod; ikan vanilla tetap. */
    private void measureFish(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        java.util.Set<String> sprites = new java.util.HashSet<>();
        int fish = 0;
        for (var d : ITEMS) {
            if (!d.group().startsWith("mf_fish")) {
                continue;
            }
            fish++;
            String want = "slimefun:item/magic_fishing/" + d.key().substring(3).toLowerCase(java.util.Locale.ROOT);
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            ItemStack server = new ItemStack(listed.getItem());
            var values = new net.minecraft.nbt.CompoundTag();
            values.putString("slimefun:slimefun_item", d.key());
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("PublicBukkitValues", values);
            server.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            sprites.add(sprite(mc, server));
            if (!want.equals(sprite(mc, server)) || !want.equals(sprite(mc, listed))) {
                wrong.add(d.key() + " id=" + sprite(mc, server) + " nama=" + sprite(mc, listed));
            }
        }
        for (String id : List.of("cod", "salmon", "tropical_fish")) {
            if (!sprite(mc, new ItemStack(item(id))).equals("minecraft:item/" + id)) {
                wrong.add(id + "=" + sprite(mc, new ItemStack(item(id))));
            }
        }
        check(fish == 285 && sprites.size() == fish && wrong.isEmpty(), fish + " ikan Magic Fishing bergambar sendiri "
                + wrong.size() + " " + wrong.subList(0, Math.min(4, wrong.size())));
    }

    /** Alat dan mesin seperti kiriman server, dengan data tambahan (umpan rod, tanda ghost Networks). */
    private static List<ItemStack> tools() {
        List<ItemStack> out = new ArrayList<>();
        for (var d : ITEMS) {
            if (!d.addon().equals("magic_fishing") || d.group().startsWith("mf_fish")) {
                continue;
            }
            ItemStack st = new ItemStack(SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1).getItem());
            var values = new net.minecraft.nbt.CompoundTag();
            values.putString("slimefun:slimefun_item", d.key());
            values.putInt("magicfishing:bait-count", 42);
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("PublicBukkitValues", values);
            st.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            out.add(st);
        }
        return out;
    }

    /** [alat-ajaib] Rod, Aqua Core, Pellet, Aquarium, dan Refinery bergambar sendiri lewat ID dan nama (alat_ajaib.py). */
    private void measureTools(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        List<ItemStack> server = tools();
        int i = 0;
        for (var d : ITEMS) {
            if (!d.addon().equals("magic_fishing") || d.group().startsWith("mf_fish")) {
                continue;
            }
            String want = "slimefun:item/magic_fishing/" + switch (d.key()) {
                case "MF_PELLET" -> "pellet";
                case "MF_AQUA_CORE" -> "aqua_core";
                case "MF_MAGIC_ROD" -> "magic_rod";
                case "MF_MAGIC_AQUARIUM" -> "magic_aquarium";
                default -> "refinery_" + d.key().charAt("MF_FISH_REFINERY_".length()) + (d.key().contains("_X") ? "_compressed" : "");
            };
            ItemStack byId = server.get(i++);
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            String plain = sprite(mc, new ItemStack(byId.getItem()));
            String got = sprite(mc, byId, ItemDisplayContext.GROUND);
            String named = sprite(mc, listed, ItemDisplayContext.GROUND);
            if (!want.equals(got) || !want.equals(named) || !plain.startsWith("minecraft:") || plain.contains("missing")) {
                wrong.add(d.key() + " id=" + got + " nama=" + named + " polos=" + plain);
            }
        }
        check(i == 19 && wrong.isEmpty(), i + " alat dan mesin Magic Fishing bergambar sendiri " + wrong);
    }

    /** Item seperti kiriman server: ID saja, tanpa nama. */
    private static ItemStack server(net.minecraft.world.item.Item base, String id, boolean seed) {
        var values = new net.minecraft.nbt.CompoundTag();
        values.putString("slimefun:slimefun_item", id);
        if (seed) {
            var level = new net.minecraft.nbt.CompoundTag();
            level.putInt("cultivation:drop_rate", 7);
            values.put("cultivation:seed_instance", level);
        }
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.put("PublicBukkitValues", values);
        ItemStack st = new ItemStack(base);
        st.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return st;
    }

    private static List<ItemStack> sample(List<ItemStack> all, int n) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < Math.min(n, all.size()); i++) {
            out.add(all.get((int) ((long) i * all.size() / Math.min(n, all.size()))));
        }
        return out;
    }

    private static List<ItemStack> cultivation() {
        return ITEMS.stream().filter(d -> d.key().startsWith("CLT_")).map(d -> server(SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).toList();
    }

    private static final java.util.regex.Pattern PACKED = java.util.regex.Pattern.compile(".+ \\((8|16|32|64)\\)");

    private static List<SlimefunData.SlimefunItemDef> compressedDefs() {
        return ITEMS.stream().filter(d -> !d.key().startsWith("CLT_") && !d.key().startsWith("MF_") && !d.key().startsWith("NTW_")
                && PACKED.matcher(d.name()).matches()
                && d.key().endsWith(d.name().substring(d.name().lastIndexOf('(') + 1, d.name().length() - 1))).toList();
    }

    private static List<ItemStack> compressed() {
        return compressedDefs().stream().map(d -> server(SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).toList();
    }

    /** [cultivation] Tiap item bergambar sendiri lewat ID, nama, dan (bibit) ID dengan data tambahan. */
    private void measureCultivation(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        java.util.Set<net.minecraft.world.item.Item> bases = new java.util.LinkedHashSet<>();
        int n = 0;
        int seeds = 0;
        for (var d : ITEMS) {
            if (!d.key().startsWith("CLT_")) {
                continue;
            }
            n++;
            String name = d.key().substring(4).toLowerCase(java.util.Locale.ROOT);
            boolean block = d.group().equals("clt_machines") || d.group().equals("clt_compressed_machines");
            String want = "slimefun:item/cultivation/" + (block ? name.replaceAll("_x\\d+$", "_compressed") : name);
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            bases.add(listed.getItem());
            boolean seed = d.group().equals("clt_plants") || d.group().equals("clt_bushes") || d.group().equals("clt_trees");
            seeds += seed ? 1 : 0;
            ItemStack byId = server(listed.getItem(), d.key(), false);
            ItemStack byPart = server(listed.getItem(), d.key(), seed);
            for (ItemStack st : List.of(listed, byId, byPart)) {
                java.util.Set<String> got = sprites(mc, st, ItemDisplayContext.GROUND);
                if (!got.contains(want) || got.stream().anyMatch(s -> !s.startsWith("slimefun:item/cultivation/"))) {
                    wrong.add(d.key() + (st == listed ? " nama" : st == byId ? " id" : " bibit") + "=" + got);
                }
            }
        }
        check(n == 1396 && seeds == 186 && wrong.isEmpty(), n + " item Cultivation bergambar sendiri, " + seeds + " bibit; salah "
                + wrong.size() + " " + wrong.stream().limit(6).toList());
        List<String> plain = new ArrayList<>();
        for (var i : bases) {
            String got = sprite(mc, new ItemStack(i));
            if (!got.startsWith("minecraft:") || got.contains("missing")) {
                plain.add(i + "=" + got);
            }
        }
        check(plain.isEmpty(), bases.size() + " item vanilla bahan Cultivation tetap " + plain);
        ItemStack other = server(net.minecraft.world.item.Items.PLAYER_HEAD, "CLT_PLANT_TIDAK_ADA", true);
        check(sprites(mc, other, ItemDisplayContext.GROUND).stream().noneMatch(s -> s.contains("cultivation")), "bibit asing tidak diberi gambar lain");
    }

    /** [mesin-padat] Tiap mesin compressed memuat angkanya di slot, lewat ID maupun nama. */
    private void measureCompressed(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        java.util.Set<net.minecraft.world.item.Item> bases = new java.util.LinkedHashSet<>();
        var defs = compressedDefs();
        java.util.Set<String> hives = new java.util.HashSet<>();
        for (var d : defs) {
            String count = d.name().substring(d.name().lastIndexOf('(') + 1, d.name().length() - 1);
            String badge = "slimefun:item/compressed/badge_" + count;
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            bases.add(listed.getItem());
            for (ItemStack st : List.of(listed, server(listed.getItem(), d.key(), false))) {
                var got = sprites(mc, st, ItemDisplayContext.GUI);
                if (!(got.contains(badge) || got.contains(badge + "_flat")) || got.stream().anyMatch(s -> s.contains("missing"))
                        || d.group().startsWith("supreme_compressed") && got.stream().noneMatch(s -> s.contains("item/supreme/"))) {
                    wrong.add(d.key() + "=" + got);
                } else if (d.name().endsWith("Mineralized Apiary (64)")) {
                    hives.add(got.toString());
                }
            }
        }
        check(defs.size() > 650 && wrong.isEmpty(), defs.size() + " mesin compressed berangka; salah " + wrong.size() + " "
                + wrong.stream().limit(6).toList());
        check(hives.size() == 44, hives.size() + " jenis Mineralized Apiary terlihat berbeda");
        List<String> plain = new ArrayList<>();
        for (var i : bases) {
            var got = sprites(mc, new ItemStack(i), ItemDisplayContext.GUI);
            if (got.stream().anyMatch(s -> s.contains("compressed") || s.contains("missing"))) {
                plain.add(i + "=" + got);
            }
        }
        check(plain.isEmpty(), bases.size() + " blok vanilla tidak ikut berangka " + plain);
    }

    private static List<SlimefunData.SlimefunItemDef> supremeDefs() {
        var groups = List.of("supreme_components", "supreme_cards", "supreme_machines", "supreme_electric", "supreme_resource", "supreme_techmob");
        return ITEMS.stream().filter(d -> groups.contains(d.group())) // urut per grup: 64, 69, 53, 20, 54, 162
                .sorted(java.util.Comparator.comparing(d -> groups.indexOf(d.group()))).toList();
    }

    /** Mesin dan alat listrik Supreme, lalu sebagian versi compressed-nya. */
    private static List<ItemStack> supremeMachines() {
        List<ItemStack> l = new ArrayList<>(supreme().subList(133, 206));
        l.addAll(sample(compressedDefs().stream().filter(d -> d.group().startsWith("supreme_compressed")).map(d -> server(
                SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).toList(), 60));
        return l;
    }

    /** Resource Supreme, lalu separuh TechMob. */
    private static List<ItemStack> supremeMobs() {
        List<ItemStack> all = supreme();
        List<ItemStack> l = new ArrayList<>(all.subList(206, 260));
        for (int i = 260; i < all.size(); i += 2) {
            l.add(all.get(i));
        }
        return l;
    }

    /** [ukuran-slot] 54 Resource, lalu Component dari quarry (supreme_quarry.py) dan yang susah dibuat (supreme_pusaka.py). */
    private List<ItemStack> trueSize() {
        List<ItemStack> l = new ArrayList<>(supremeMobs().subList(0, 54));
        supremeDefs().stream().filter(d -> d.key().matches("SUPREME_(THORNIUM_(BIT|DUST|INGOT)(_SYNTHETIC)?|THORNIUM_CARBONADO"
                + "|THORNIUM_ENERGIZED|SUPREME_NUGGET|SUPREME|THORNERITE|(CORE_OF|CETRUS|ATTRIBUTE|GENE)_[A-Z]+)")).forEach(d -> l.add(server(
                        SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)));
        check(l.size() == 83, "halaman ukuran slot asli berisi " + l.size() + " item Supreme");
        return l;
    }

    private static final List<String> SHAPES = List.of("SWORD", "AXE", "PICKAXE", "SHOVEL", "MACE", "TRIDENT", "SPEAR", "BOW", "FISHING_ROD", "SHIELD",
            "HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "MOB_COLLECTOR_TOOL");
    private static final List<String> TIERS = List.of("TITANIUM", "AURUM", "ADAMANTIUM", "THORNIUM", "MAGIC", "RARE", "EPIC", "LEGENDARY", "SUPREME");

    /** [senjata-supreme] Weapons, Tools, Armor Supreme (supreme_senjata.py). */
    private static List<SlimefunData.SlimefunItemDef> gearDefs() {
        return ITEMS.stream().filter(d -> d.group().matches("supreme_(weapons|tools|armor)")).toList();
    }

    /** Satu bentuk = sembilan petak berurutan menurut tingkat; yang tidak ada dibiarkan kosong. */
    private static List<ItemStack> gear() {
        List<ItemStack> l = new ArrayList<>(java.util.Collections.nCopies(SHAPES.size() * 9, ItemStack.EMPTY));
        for (var d : gearDefs()) {
            String k = d.key().replaceFirst("^SUPREME_", "");
            String tier = TIERS.stream().filter(v -> k.startsWith(v + "_") || k.endsWith("_" + v)).findFirst().orElse("");
            int shape = SHAPES.indexOf(tier.isEmpty() ? "MOB_COLLECTOR_TOOL" : k.startsWith(tier) ? k.substring(tier.length() + 1) : k.substring(0, k.length() - tier.length() - 1));
            l.set(shape * 9 + (tier.isEmpty() ? k.length() - k.lastIndexOf('_') - 2 : TIERS.indexOf(tier)), server(
                    SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1).getItem(), d.key(), false));
        }
        return l;
    }

    /** Tiap alat bergambar sendiri lewat nama, ID, dan ID dengan data tambahan (daya listrik), di inventori maupun di tangan. */
    private void measureGear(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        var defs = gearDefs();
        for (var d : defs) {
            String n = d.key().replaceFirst("^SUPREME_", "").toLowerCase(java.util.Locale.ROOT);
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            ItemStack charged = server(listed.getItem(), d.key(), false);
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, charged,
                    tag -> tag.getCompoundOrEmpty("PublicBukkitValues").putFloat("slimefun:item_charge", 120F));
            for (ItemStack st : List.of(listed, server(listed.getItem(), d.key(), false), charged)) {
                String kind = st == listed ? " nama" : st == charged ? " berdaya" : " id";
                String gui = sprites(mc, st, ItemDisplayContext.GUI).toString();
                String hand = sprites(mc, st, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).toString();
                if (!gui.equals("[slimefun:item/supreme/" + n + "]")) {
                    wrong.add(d.key() + kind + "=" + gui);
                }
                if (!hand.equals("[slimefun:item/supreme/" + n + (d.key().contains("SPEAR") ? "_tangan]" : "]"))) {
                    wrong.add(d.key() + kind + " di tangan=" + hand);
                }
            }
            for (var c : List.of(ItemDisplayContext.GUI, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)) {
                var plain = sprites(mc, new ItemStack(listed.getItem()), c);
                if (plain.stream().anyMatch(s -> s.contains("supreme") || s.contains("missing"))) {
                    wrong.add(listed.getItem() + " polos=" + plain);
                }
            }
        }
        check(defs.size() == 123 && wrong.isEmpty(), defs.size() + " Weapons, Tools, Armor Supreme bergambar sendiri; salah " + wrong.size() + " "
                + wrong.stream().limit(6).toList());
        check(gear().stream().filter(s -> !s.isEmpty()).count() == 123, "halaman alat Supreme lengkap");
    }

    /** [bahasa] Tingkat di atas X ditulis angka biasa (bahasa.py); tanpa pack, game menampilkan nama kuncinya. */
    private void measureEnchantments(Minecraft mc, boolean pack) {
        var fortune = mc.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE);
        List<String> got = java.util.stream.IntStream.of(3, 10, 11, 20, 30, 255)
                .mapToObj(i -> net.minecraft.world.item.enchantment.Enchantment.getFullname(fortune, i).getString()).toList();
        check(got.equals(pack ? List.of("Fortune III", "Fortune X", "Fortune 11", "Fortune 20", "Fortune 30", "Fortune 255")
                : List.of("Fortune III", "Fortune X", "Fortune enchantment.level.11", "Fortune enchantment.level.20",
                        "Fortune enchantment.level.30", "Fortune enchantment.level.255")), "tulisan enchantment " + got);
    }

    /** [beban-animasi] Waktu satu tick untuk memajukan semua tekstur bergerak, rata-rata dua putaran penuh (96 tick). Tanpa Sodium semua
     *  tekstur diunggah walau tidak terlihat (sekitar 6 ms), jadi di sini hanya dicatat; batasnya ada di tiap halaman. */
    private void measureAnimation(Minecraft mc) {
        long from = System.nanoTime();
        for (int i = 0; i < 96; i++) {
            mc.getTextureManager().tick();
        }
        double ms = (System.nanoTime() - from) / 96e6;
        LOG.info("[e2e] animasi semua tekstur {} ms per tick, Sodium {}", String.format(java.util.Locale.ROOT, "%.3f", ms), SODIUM);
    }

    private static List<ItemStack> supreme() {
        return supremeDefs().stream().map(d -> server(SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).toList();
    }

    /** [supreme] Tiap item Components dan Cards bergambar sendiri lewat ID maupun nama (supreme.py); bahan vanillanya tidak ikut. */
    private void measureSupreme(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        var defs = supremeDefs();
        for (var d : defs) {
            String want = "[slimefun:item/supreme/" + d.key().replaceFirst("^SUPREME_", "").toLowerCase(java.util.Locale.ROOT) + "]";
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            var tag = new net.minecraft.nbt.CompoundTag(); // MobTech dari server juga menyimpan tier dan tipenya
            var values = new net.minecraft.nbt.CompoundTag();
            values.putString("slimefun:slimefun_item", d.key());
            if (d.key().startsWith("SUPREME_SIMPLE_")) {
                values.putInt("supreme:mob_tech_tier", 0);
                values.putString("supreme:mob_tech_type", "SIMPLE");
            } else if (d.group().equals("supreme_techmob")) { // pola di rekaman server: I..IX = 1..9, LOCK = LUCK
                String[] part = d.key().split("_");
                values.putInt("supreme:mob_tech_tier", List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX").indexOf(part[3]) + 1);
                String type = part[1].replace("LOCK", "LUCK");
                values.putString("supreme:mob_tech_type", (type.matches("BERSERK|INTELLIGENCE|LUCK") ? "MUTATION_" : "ROBOTIC_") + type);
            }
            tag.put("PublicBukkitValues", values);
            ItemStack real = new ItemStack(listed.getItem());
            real.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            for (ItemStack st : List.of(listed, server(listed.getItem(), d.key(), false), real)) {
                var got = sprites(mc, st, ItemDisplayContext.GUI);
                if (!got.toString().equals(want)) {
                    wrong.add(d.key() + (st == listed ? " nama" : " id") + "=" + got);
                }
            }
            var plain = sprites(mc, new ItemStack(listed.getItem()), ItemDisplayContext.GUI);
            if (plain.stream().anyMatch(s -> s.contains("supreme") || s.contains("missing"))) {
                wrong.add(listed.getItem() + " polos=" + plain);
            }
        }
        check(defs.size() == 422 && wrong.isEmpty(), defs.size() + " item Components, Cards, Machines, Electric, Resource, TechMob Supreme bergambar sendiri; salah "
                + wrong.size() + " " + wrong.stream().limit(6).toList());
    }

    /** [singkatan] Resource Slimefun yang diberi singkatan logam (singkatan.py): semua ingot, debu, dan karbon di grup resources. */
    private static List<SlimefunData.SlimefunItemDef> labelled() {
        return ITEMS.stream().filter(d -> d.group().equals("resources") && d.key().matches("(?!BLISTERING_INGOT_3).*(INGOT.*|_DUST|CARBON.*)"
                + "|FERROSILICON|GILDED_IRON|REDSTONE_ALLOY|SULFATE|MAGNESIUM_SALT|SILICON")
                && !d.key().contains("CARBONADO")).toList();
    }

    private static List<ItemStack> resources() {
        return labelled().stream().map(d -> server(SlimefunRecipeViewerClient.STACK_FACTORY
                .getStackForSlimefun(d.key(), 1).getItem(), d.key(), false)).collect(java.util.stream.Collectors.collectingAndThen(
                java.util.stream.Collectors.toCollection(ArrayList::new), l -> {
                    List.of("iron_ingot", "gold_ingot", "copper_ingot").forEach(v -> l.add(new ItemStack(item(v))));
                    return l;
                }));
    }

    private void measureResources(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        var defs = labelled();
        for (var d : defs) {
            String want = "[slimefun:item/resource/" + d.key().toLowerCase(java.util.Locale.ROOT) + "]";
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
            for (ItemStack st : List.of(listed, server(listed.getItem(), d.key(), false))) {
                String got = sprites(mc, st, ItemDisplayContext.GUI).toString();
                if (!got.equals(want)) {
                    wrong.add(d.key() + (st == listed ? " nama" : " id") + "=" + got);
                }
            }
            var plain = sprites(mc, new ItemStack(listed.getItem()), ItemDisplayContext.GUI);
            if (plain.stream().anyMatch(s -> s.contains("item/resource/") && !s.contains("/vanilla_") || s.contains("missing"))) {
                wrong.add(listed.getItem() + " polos=" + plain);
            }
        }
        for (String v : List.of("iron_ingot", "gold_ingot", "copper_ingot")) { // tanpa nama: bersingkatan; bernama (ikon menu, item addon): tetap
            ItemStack st = new ItemStack(item(v));
            String bare = sprites(mc, st, ItemDisplayContext.GUI).toString();
            st.set(DataComponents.CUSTOM_NAME, Component.literal("Ingredients"));
            String named = sprites(mc, st, ItemDisplayContext.GUI).toString();
            if (!bare.equals("[slimefun:item/resource/vanilla_" + v + "]") || !named.equals("[minecraft:item/" + v + "]")) {
                wrong.add(v + "=" + bare + " bernama=" + named);
            }
        }
        check(defs.size() == 41 && wrong.isEmpty(), defs.size() + " resource Slimefun bersingkatan; salah " + wrong.size() + " "
                + wrong.stream().limit(6).toList());
    }

    /** Item asli dari rekaman Client Bridge (SFR_REKAM = json id, item, name, data); berkasnya tidak ikut repo. */
    private static List<ItemStack> recorded() {
        List<ItemStack> out = new ArrayList<>();
        if (System.getenv("SFR_REKAM") == null) {
            return out;
        }
        try {
            for (var el : com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(
                    java.nio.file.Path.of(System.getenv("SFR_REKAM")))).getAsJsonArray()) {
                var row = el.getAsJsonObject();
                ItemStack st = new ItemStack(item(row.get("item").getAsString()));
                st.set(DataComponents.CUSTOM_NAME, Component.literal(row.get("name").getAsString()));
                st.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(
                        net.minecraft.nbt.TagParser.parseCompoundFully(row.get("data").getAsString())));
                String id = GuideReader.slimefunId(st);
                if (!id.startsWith("CLT_") && !id.contains("APIARY")) {
                    out.addFirst(st);
                } else {
                    out.add(st);
                }
            }
        } catch (java.io.IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        return out;
    }

    private void measureRecorded(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        List<ItemStack> all = recorded();
        for (ItemStack st : all) {
            String id = GuideReader.slimefunId(st);
            var got = sprites(mc, st, ItemDisplayContext.GUI);
            var m = PACKED.matcher(st.getHoverName().getString());
            boolean ok = m.matches() ? got.stream().anyMatch(s -> s.matches("slimefun:item/compressed/badge_" + m.group(1) + "(_flat)?"))
                    : id.startsWith("CLT_") ? got.stream().allMatch(s -> s.startsWith("slimefun:item/cultivation/"))
                    : got.stream().allMatch(s -> s.startsWith("slimefun:"));
            if (!ok || got.stream().anyMatch(s -> s.contains("missing"))) {
                wrong.add(id + "=" + got);
            }
        }
        check(wrong.isEmpty(), all.size() + " item asli rekaman server memakai gambar pack; salah " + wrong.size() + " "
                + wrong.stream().limit(8).toList());
    }

    /** [bahan-baru] Item yang bahannya diganti server; dikenali lewat nama maupun lewat ID saja (bahan_baru.py). */
    private void measureMaterials(Minecraft mc) {
        List<String> wrong = new ArrayList<>();
        Map<String, String> bases = Map.of("ENERGY_CONNECTOR", "red_stained_glass", "SMALL_CAPACITOR", "orange_stained_glass",
                "MEDIUM_CAPACITOR", "yellow_stained_glass", "BIG_CAPACITOR", "lime_stained_glass",
                "LARGE_CAPACITOR", "green_stained_glass", "CARBONADO_EDGED_CAPACITOR", "cyan_stained_glass",
                "ENERGIZED_CAPACITOR", "light_blue_stained_glass", "PAXEL", "netherite_pickaxe");
        bases.forEach((id, base) -> {
            ItemStack listed = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(id, 1);
            ItemStack byName = new ItemStack(item(base));
            String plain = sprite(mc, byName);
            byName.set(DataComponents.CUSTOM_NAME, listed.get(DataComponents.CUSTOM_NAME));
            ItemStack byId = serverCard(byName.getItem(), "", id);
            String want = sprite(mc, listed);
            if (!want.startsWith("slimefun:") || !want.equals(sprite(mc, byName)) || !want.equals(sprite(mc, byId))
                    || !plain.startsWith("minecraft:") || plain.contains("missing")) {
                wrong.add(id + " " + want + " nama=" + sprite(mc, byName) + " id=" + sprite(mc, byId) + " polos=" + plain);
            }
        });
        check(wrong.isEmpty(), bases.size() + " item berbahan baru memakai gambar pack " + wrong);
    }

    private static ItemStack serverCard(net.minecraft.world.item.Item base, String mob) {
        return serverCard(base, mob, "IE_MOB_DATA_CARD");
    }

    /** @param id kartu di daftar Guide ber-id lengkap, kartu jadi ber-id umum */
    private static ItemStack serverCard(net.minecraft.world.item.Item base, String mob, String id) {
        ItemStack st = new ItemStack(base);
        st.set(DataComponents.CUSTOM_NAME, Component.literal("Mob Data Card"));
        var values = new net.minecraft.nbt.CompoundTag();
        values.putString("slimefun:slimefun_item", id);
        values.putString("infinityexpansion2:mob_data_id", mob.toLowerCase(java.util.Locale.ROOT));
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.put("PublicBukkitValues", values);
        st.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return st;
    }

    private void measureNames(Minecraft mc) {
        com.google.gson.JsonArray rows;
        try {
            rows = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(CHECK)))
                    .getAsJsonArray();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        if (CASES.get(at).isEmpty()) {
            registry.forEach(i -> vanilla.put(registry.getKey(i).getPath(), sprite(mc, new ItemStack(i))));
            return;
        }
        var pack = mc.getResourcePackRepository().getPack(N);
        check(pack.getCompatibility().isCompatible(), "pack cocok dengan versi game (" + pack.getCompatibility() + ")");
        List<String> changed = vanilla.entrySet().stream().filter(e -> !e.getValue().equals(
                sprite(mc, new ItemStack(registry.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(e.getKey()))))))
                .map(Map.Entry::getKey).toList();
        check(changed.isEmpty(), vanilla.size() + " item vanilla tidak berubah " + changed);
        var ops = mc.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
        List<String> wrong = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> wrongId = new ArrayList<>();
        List<String> plain = new ArrayList<>();
        int custom = 0;
        int byId = 0;
        int byPart = 0;
        for (var el : rows) {
            var row = el.getAsJsonObject();
            ItemStack named = new ItemStack(item(row.get("base").getAsString()));
            named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.ComponentSerialization.CODEC
                    .parse(ops, row.get("name")).getOrThrow());
            if (row.has("lore")) {
                named.set(DataComponents.LORE, net.minecraft.world.item.component.ItemLore.CODEC
                        .parse(ops, row.get("lore")).getOrThrow());
            }
            ItemStack numbered = new ItemStack(item(row.get("numberBase").getAsString()));
            numbered.set(DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(
                    List.of(row.get("number").getAsFloat()), List.of(), List.of(), List.of()));
            String got = sprite(mc, named);
            boolean fromPack = row.get("custom").getAsBoolean();
            if (fromPack) {
                // [pack-id] item yang namanya diubah: hanya ID yang tersisa, lalu ID ditambah data lain
                var data = net.minecraft.world.item.component.CustomData.CODEC.parse(ops, row.get("data")).getOrThrow();
                ItemStack renamed = new ItemStack(named.getItem());
                renamed.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("uji"));
                renamed.set(DataComponents.CUSTOM_DATA, data);
                byId++;
                if (!got.equals(sprite(mc, renamed))) {
                    wrongId.add(row.get("id").getAsString() + "=" + sprite(mc, renamed) + "/" + got);
                }
                if (row.get("chain").getAsBoolean()) {
                    var tag = data.copyTag();
                    tag.getCompoundOrEmpty("PublicBukkitValues").putInt("uji:lain", 1);
                    renamed.set(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                    byPart++;
                    if (!got.equals(sprite(mc, renamed))) {
                        wrongId.add("+" + row.get("id").getAsString() + "=" + sprite(mc, renamed) + "/" + got);
                    }
                }
                if (got.startsWith("minecraft:")) {
                    plain.add(row.get("id").getAsString());
                }
            }
            if (row.get("number").getAsInt() > 0 && !got.equals(sprite(mc, numbered))) {
                wrong.add(row.get("id").getAsString() + "=" + got);
            }
            if (got.contains("missing")) {
                missing.add(row.get("id").getAsString());
            }
            custom += got.startsWith("minecraft:") ? 0 : 1;
        }
        check(wrong.isEmpty(), rows.size() + " nama memberi tekstur yang sama dengan nomornya " + wrong.stream().limit(8).toList());
        check(custom > rows.size() * 9 / 10, custom + " memakai tekstur pack");
        check(byId > 1500 && wrongId.isEmpty(), byId + " item berganti nama dikenali lewat ID, " + byPart
                + " juga dengan data tambahan; salah " + wrongId.size() + " " + wrongId.stream().limit(8).toList());
        LOG.info("[e2e] model pack yang memakai gambar vanilla: {}", plain);
        check(missing.isEmpty(), "tidak ada tekstur hilang " + missing);
    }

    private static net.minecraft.world.item.Item item(String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                net.minecraft.resources.Identifier.withDefaultNamespace(path));
    }

    private static String sprite(Minecraft mc, ItemStack st) {
        return sprite(mc, st, ItemDisplayContext.GUI);
    }

    private static String sprite(Minecraft mc, ItemStack st, ItemDisplayContext context) {
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, st, context, null, null, 0);
        var m = state.pickParticleMaterial(RandomSource.create(1));
        return m == null ? "kosong" : m.sprite().contents().name().toString();
    }

    /** Semua sprite yang mungkin terpilih; model gabungan memilih lapisannya acak. */
    private static java.util.Set<String> sprites(Minecraft mc, ItemStack st, ItemDisplayContext context) {
        ItemStackRenderState state = new ItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(state, st, context, null, null, 0);
        java.util.Set<String> out = new java.util.TreeSet<>();
        RandomSource random = RandomSource.create(1);
        for (int i = 0; i < 60; i++) {
            var m = state.pickParticleMaterial(random);
            out.add(m == null ? "kosong" : m.sprite().contents().name().toString());
        }
        return out;
    }

    private void check(boolean ok, String what) {
        if (ok) {
            pass++;
            LOG.info("[e2e] PASS {}", what);
        } else {
            fail++;
            LOG.error("[e2e] FAIL {}", what);
        }
    }

    /** Lembar contoh: item bernomor, dicuplik merata supaya tiap addon terwakili. */
    private static final class Sheet extends Screen {
        private final List<ItemStack> all = new ArrayList<>();

        private final List<ItemStack> large;

        private final boolean slot;

        private Sheet(List<ItemStack> large) {
            this(large, false);
        }

        private Sheet(List<ItemStack> large, boolean slot) {
            super(Component.literal("paket"));
            this.slot = slot;
            this.large = large;
            for (var d : ITEMS) {
                ItemStack st = SlimefunRecipeViewerClient.STACK_FACTORY.getStackForSlimefun(d.key(), 1);
                if (st.has(DataComponents.CUSTOM_MODEL_DATA)) {
                    all.add(st);
                }
            }
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xFF8B8B8B);
            if (slot) {
                for (int i = 0; i < large.size(); i++) {
                    int row = i / 9; // alat Supreme (135 petak): tujuh baris per kolom besar; Tech Mob (162): sembilan
                    int rows = large.size() > 140 ? 9 : 7;
                    boolean wide = large.size() > 100;
                    g.item(large.get(i), (i % 9 + (wide ? row / rows * 9 : 0)) * 18 + 1, (wide ? row % rows : row) * 18 + 1);
                }
                return;
            }
            if (large.size() > 19) {
                int cols = width / 38;
                g.pose().pushMatrix();
                g.pose().scale(2, 2);
                for (int i = 0; i < Math.min(large.size(), cols * (height / 38)); i++) {
                    g.item(large.get(i), i % cols * 19 + 1, i / cols * 19 + 1);
                }
                g.pose().popMatrix();
                return;
            }
            if (!large.isEmpty()) { // [alat-ajaib] ukuran slot di atas, diperbesar di bawah
                for (int i = 0; i < large.size(); i++) {
                    g.item(large.get(i), i * 18 + 4, 4);
                    g.itemDecorations(font, large.get(i).copyWithCount(64), i * 18 + 4, 4);
                }
                g.pose().pushMatrix();
                g.pose().scale(3, 3);
                for (int i = 0; i < large.size(); i++) {
                    g.item(large.get(i), i % 7 * 19 + 2, i / 7 * 19 + 10);
                }
                g.pose().popMatrix();
                return;
            }
            int cols = width / 18;
            int n = cols * (height / 18);
            for (int i = 0; i < n; i++) {
                g.item(all.get((int) ((long) i * all.size() / n)), i % cols * 18 + 1, i / cols * 18 + 1);
            }
        }
    }
}
