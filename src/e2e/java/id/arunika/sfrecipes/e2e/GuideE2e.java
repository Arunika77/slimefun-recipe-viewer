package id.arunika.sfrecipes.e2e;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.LearnedRecipes;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimefunData;
import id.arunika.sfrecipes.data.SlimefunData.Database;
import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;
import id.arunika.sfrecipes.data.SlimefunData.SlotIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * [resep-guide] Menyembunyikan sebagian item dari data mod, membuka resepnya di Slimefun Guide server sungguhan, lalu
 * membandingkan hasil bacanya dengan data asli. Dipakai oleh AutoMakeE2e mode "guide".
 */
final class GuideE2e {
    /** Bahannya (Basic Circuit Board) punya research sendiri. */
    static final String LOCKED = "ADVANCED_CIRCUIT_BOARD";
    static final String CRAFTED = "NTW_EXPANSION_LINE_TRANSFER_PLUS_PUSHER";
    private static final List<String> ALWAYS = List.of("NTW_EXPANSION_ASSEMBLY_DRIVE", CRAFTED,
            "NTW_EXPANSION_CELL_DRIVE", "NTW_GRID", "NTW_EXPANSION_WORKBENCH",
            LOCKED, "IE_MACHINE_CIRCUIT", "SUPREME_CORE_OF_LIFE", "MF_MAGIC_ROD", "FM_FAST_SMELTERY");

    final Database full = SlimefunData.loadFromClasspath();
    final RecipeIndex fullIndex = new RecipeIndex(full);
    final List<String> hidden = new ArrayList<>(ALWAYS);
    final Path file;
    private boolean clicked;
    private int seenAt;

    GuideE2e(Minecraft mc) {
        file = mc.gameDirectory.toPath().resolve("config/guide-uji.json");
        hidden.removeIf(k -> !full.items().containsKey(k));
        // SFR_GUIDE_ITEMS=semua: satu item untuk tiap mesin (sekitar 4 menit); atau daftar ID dipisah koma
        String extra = String.valueOf(System.getenv("SFR_GUIDE_ITEMS"));
        for (String k : extra.split(",")) {
            if (full.items().containsKey(k) && !hidden.contains(k)) {
                hidden.add(k);
            }
        }
        if (!"semua".equals(extra)) {
            return;
        }
        Map<String, String> perType = new LinkedHashMap<>();
        for (RecipeDef r : full.recipes()) {
            if (r.section().equals("item_recipe") && r.grid().size() == 9 && r.output().kind().equals("sf")
                    && full.items().containsKey(r.output().id())
                    && r.grid().stream().anyMatch(java.util.Objects::nonNull)) {
                perType.putIfAbsent(r.recipeType(), r.output().id());
            }
        }
        perType.values().stream().filter(k -> !hidden.contains(k)).forEach(hidden::add);
    }

    void hide() throws Exception {
        Files.deleteIfExists(file);
        Map<String, SlimefunItemDef> items = new LinkedHashMap<>(full.items());
        hidden.forEach(items::remove);
        List<RecipeDef> recipes = full.recipes().stream().filter(r -> !hidden.contains(r.output().id())).toList();
        SlimefunRecipeViewerClient.LEARNED = new LearnedRecipes(new Database(full.sourceCommit(), full.addons(),
                full.addonById(), full.groups(), full.groupByKey(), full.recipeTypes(), items, recipes), file);
        SlimefunRecipeViewerClient.reloadLearned();
    }

    void search(Minecraft mc, String key) {
        clicked = false;
        seenAt = 0;
        mc.player.closeContainer(); // halaman lama bisa memuat item yang sama di slot 16;
        mc.player.connection.sendCommand("sf search " + full.items().get(key).name());
    }

    /** Mengklik item di hasil pencarian Guide; true kalau halaman resepnya sudah terbuka dan digambar. */
    boolean opened(Minecraft mc, String key, int ticks) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) {
            return false;
        }
        if (!clicked) {
            var slots = s.getMenu().slots;
            for (int i = 9; i < Math.min(45, slots.size()); i++) {
                if (key.equals(id(slots.get(i).getItem()))) {
                    mc.gameMode.handleContainerInput(s.getMenu().containerId, i, 0, ContainerInput.PICKUP, mc.player);
                    clicked = true;
                    break;
                }
            }
            return false;
        }
        if (LearnedRecipes.isGuideTitle(s.getTitle().getString()) && s.getMenu().slots.size() > 16
                && key.equals(id(s.getMenu().slots.get(16).getItem()))) {
            if (seenAt == 0) {
                seenAt = ticks;
            }
            return ticks > seenAt + 20; // sesudah digambar, supaya mod sempat membacanya
        }
        return false;
    }

    private int walkMenu = -1;
    private int walkAt;

    void walkFrom(Minecraft mc) {
        walkMenu = mc.player.containerMenu.containerId;
        walkAt = 0;
        mc.player.connection.sendCommand("sf open_guide");
    }

    /** Menelusuri Guide dari menu utama lewat nama ikon, seperti pemain; true kalau ikon terakhir sudah diklik. */
    boolean walk(Minecraft mc, String... path) {
        if (walkAt >= path.length) {
            return true;
        }
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || s.getMenu().containerId == walkMenu) {
            return false;
        }
        var slots = s.getMenu().slots;
        int next = -1;
        int hit = -1;
        for (int i = 2; i < Math.min(54, slots.size()); i++) {
            String name = RecipeIndex.normalizeName(slots.get(i).getItem().getHoverName().getString());
            if (hit < 0 && i >= 9 && name.contains(path[walkAt].toLowerCase(java.util.Locale.ROOT))) {
                hit = i;
            }
            if (name.contains("next")) {
                next = i;
            }
        }
        org.slf4j.LoggerFactory.getLogger("automake-e2e").info("[e2e] TELUSUR '{}' cari '{}' slot {} berikut {}",
                s.getTitle().getString(), path[walkAt], hit, next);
        walkMenu = s.getMenu().containerId;
        if (hit < 0 && next < 0) { // Guide membuka halaman terakhir: Shift + klik tombol back = menu utama
            mc.gameMode.handleContainerInput(walkMenu, 0, 0, ContainerInput.QUICK_MOVE, mc.player);
            return false;
        }
        if (hit >= 0) {
            walkAt++;
        }
        mc.gameMode.handleContainerInput(walkMenu, hit >= 0 ? hit : next, 0, ContainerInput.PICKUP, mc.player);
        return walkAt >= path.length;
    }

    private static String id(ItemStack st) {
        var cd = st.get(DataComponents.CUSTOM_DATA);
        return cd == null ? "" : cd.copyTag().getCompound("PublicBukkitValues")
                .map(t -> t.getStringOr("slimefun:slimefun_item", "")).orElse("");
    }

    /** Perbedaan antara resep hasil baca dan data asli; kosong kalau sama. */
    String diff(String key) {
        RecipeIndex now = SlimefunRecipeViewerClient.INDEX;
        List<RecipeDef> learned = now.getRecipesFor(key);
        if (learned.isEmpty()) {
            var mc = Minecraft.getInstance();
            return "tidak tersimpan: " + SlimefunRecipeViewerClient.LEARNED.read(id.arunika.sfrecipes.render.GuideReader.slots(
                    mc.player.containerMenu, mc.player.getInventory())).status() + " data=" + fullIndex.getRecipesFor(key).getFirst().recipeType();
        }
        RecipeDef a = learned.getFirst();
        String best = null;
        for (RecipeDef b : fullIndex.getRecipesFor(key)) {
            List<String> d = new ArrayList<>();
            if (!a.recipeType().equals(b.recipeType())) {
                d.add("mesin " + a.recipeType() + " != " + b.recipeType());
            }
            if (a.output().count() != b.output().count()) {
                d.add("hasil " + a.output().count() + " != " + b.output().count());
            }
            for (int i = 0; i < 9; i++) {
                String x = slot(a.grid().get(i));
                String y = slot(b.grid().get(i));
                if (!x.equals(y)) {
                    d.add("kotak " + i + " " + x + " != " + y);
                }
            }
            String text = String.join("; ", d);
            if (best == null || text.length() < best.length()) {
                best = text;
            }
        }
        SlimefunItemDef x = now.getItem(key);
        SlimefunItemDef y = full.items().get(key);
        // addon ditebak dari awalan ID; item inti Slimefun tanpa awalan masuk tab "Learned"
        boolean addon = x.addon().equals(y.addon()) || "slimefun".equals(y.addon());
        if (!x.name().equals(y.name()) || !x.base().equals(y.base()) || !addon
                || !java.util.Objects.equals(x.headHash(), y.headHash())) {
            best += " | item " + x.name() + "/" + x.base() + "/" + x.addon() + "/" + x.headHash() + " != " + y.name() + "/"
                    + y.base() + "/" + y.addon() + "/" + y.headHash();
        }
        return best == null ? "tidak ada di data asli" : best;
    }

    private static String slot(SlotIngredient s) {
        return s == null ? "-" : s.id() + "x" + s.count();
    }

    /** Hasil baca halaman yang sedang terbuka. */
    static String status(Minecraft mc) {
        return SlimefunRecipeViewerClient.LEARNED.read(id.arunika.sfrecipes.render.GuideReader.slots(
                mc.player.containerMenu, mc.player.getInventory())).status().name();
    }

    /** Klik tombol layar wiki lewat labelnya. */
    static boolean click(Object screen, String label) {
        try {
            var f = Class.forName("id.arunika.sfrecipes.ui.WikiScreen").getDeclaredField("hits");
            f.setAccessible(true);
            for (Object hit : List.copyOf((List<?>) f.get(screen))) {
                var l = hit.getClass().getDeclaredMethod("label");
                l.setAccessible(true);
                if (String.valueOf(l.invoke(hit)).startsWith(label)) {
                    var c = hit.getClass().getDeclaredMethod("click");
                    c.setAccessible(true);
                    ((java.util.function.IntConsumer) c.invoke(hit)).accept(0);
                    return true;
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return false;
    }
}
