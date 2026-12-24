package id.arunika.sfrecipes.ui;

import id.arunika.sfrecipes.data.PlannerState;
import id.arunika.sfrecipes.data.RecipeIndex;
import id.arunika.sfrecipes.data.SlimeTinkerData;
import id.arunika.sfrecipes.data.SlimeTinkerData.BuildSlotSummary;
import id.arunika.sfrecipes.data.SlimeTinkerData.BuildSummary;
import id.arunika.sfrecipes.data.SlimeTinkerData.MaterialInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.ModifierInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.PartCostInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.PartSlot;
import id.arunika.sfrecipes.data.SlimeTinkerData.TraitInfo;
import id.arunika.sfrecipes.data.SlimeTinkerData.TraitMatch;
import id.arunika.sfrecipes.render.SlimefunStackFactory;
import id.arunika.sfrecipes.ui.OverlayLayout.Rect;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static id.arunika.sfrecipes.data.WikiText.pick;
import static id.arunika.sfrecipes.data.WikiText.t;
import static id.arunika.sfrecipes.data.WikiText.tr;

/** [wiki-tinker] Wiki SlimeTinker: panduan, perakit alat menurut efek, daftar efek, dan daftar bahan serta modifier. */
public final class SlimeTinkerWikiScreen extends WikiScreen {
    private static final int BUILDER = 1;
    private static final int EFFECTS = 2;
    private static final int MATERIALS = 3;
    private static final int ROW = 20;
    private static final int TALL_ROW = 26;
    private static final PartSlot[] TOOL = {PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD};
    private static final PartSlot[] ARMOR = {PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS};
    private static final PartSlot[] SLOT_FILTERS = {null, PartSlot.HEAD, PartSlot.BINDER, PartSlot.ROD,
            PartSlot.PLATES, PartSlot.GAMBESON, PartSlot.LINKS};
    private static final String[] MATERIAL_GROUPS = {"", "Core", "DynaTech", "Networks", "MODIFIERS"};
    private static final Pattern INGOTS = Pattern.compile("(\\d+)u .*\\((\\d+ Ingots?)\\)");

    private final SlimeTinkerData data;
    private boolean armor;
    private int part;
    private final String[] toolPick = {"REINFORCED_ALLOY", "WARPED_ROOT", "HARDENED_METAL"};
    private final String[] armorPick = {"HARDENED_METAL", "SLIME", "REINFORCED_ALLOY"};
    private int slotFilter;
    private int group;
    private TraitMatch effect;
    private MaterialInfo material;
    private boolean reveal;

    private final Scroll guide = new Scroll();
    private final Scroll picker = new Scroll();
    private final Scroll build = new Scroll();
    private final Scroll effects = new Scroll();
    private final Scroll effectInfo = new Scroll();
    private final Scroll materials = new Scroll();
    private final Scroll materialInfo = new Scroll();
    private final Scroll modifiers = new Scroll();

    public SlimeTinkerWikiScreen(Screen returnScreen, RecipeIndex index, SlimefunStackFactory stackFactory, String initialItemKey) {
        super("SlimeTinker Wiki", returnScreen, index, stackFactory);
        this.data = SlimeTinkerData.loadFromClasspath();
        fillMissing(toolPick, TOOL);
        fillMissing(armorPick, ARMOR);
        material = data.findMaterialForItemKey(initialItemKey);
        if (material != null) {
            tab = MATERIALS;
            reveal = true;
        } else {
            material = data.materialById("REINFORCED_ALLOY");
            if (material == null && !data.allMaterials().isEmpty()) {
                material = data.allMaterials().get(0);
            }
        }
        List<TraitMatch> all = data.searchTraits("", null, null);
        effect = all.isEmpty() ? null : all.get(0);
    }

    /** Bahan bawaan yang tidak ada di data diganti bahan pertama yang cocok. */
    private void fillMissing(String[] pick, PartSlot[] slots) {
        for (int i = 0; i < 3; i++) {
            MaterialInfo m = data.materialById(pick[i]);
            if (m == null || !m.hasTraitFor(slots[i])) {
                List<MaterialInfo> fitting = data.materialsForSlot(slots[i]);
                pick[i] = fitting.isEmpty() ? null : fitting.get(0).id();
            }
        }
    }

    @Override
    protected String iconKey() {
        return "TINKERS_SMELTERY_CORE";
    }

    @Override
    protected String[] tabs() {
        return new String[]{"Guide", "Builder", "Effects", "Materials"};
    }

    @Override
    protected String hint() {
        return switch (tab) {
            case BUILDER -> "Pick a part, pick its effect, then send the materials to the Planner.";
            case EFFECTS -> "Search for what you want your gear to do, then use it in the Builder.";
            case MATERIALS -> "See what each material does in every part.";
            default -> "Scroll to read. Click any item to see its recipe.";
        };
    }

    @Override
    protected void drawTab() {
        switch (tab) {
            case BUILDER -> drawBuilder();
            case EFFECTS -> drawEffects();
            case MATERIALS -> drawMaterials();
            default -> drawGuide();
        }
    }

    @Override
    protected void filterChanged() {
        picker.pos = 0;
        effects.pos = 0;
        materials.pos = 0;
    }

    @Override
    protected void panelItemClicked(String key, boolean rightClick) {
        openRecipe(key, rightClick);
    }

    private ItemStack icon(MaterialInfo mat) {
        String key = mat.itemKey();
        if (key != null && !key.isBlank() && (key.startsWith("minecraft:") || index.getItem(key) != null)) {
            return stack(key);
        }
        return mat.liquidKey() != null && index.getItem(mat.liquidKey()) != null ? stack(mat.liquidKey()) : ItemStack.EMPTY;
    }

    private String recipeKey(MaterialInfo mat) {
        if (mat.alloyKey() != null && index.getItem(mat.alloyKey()) != null) {
            return mat.alloyKey();
        }
        if (mat.liquidKey() != null && index.getItem(mat.liquidKey()) != null) {
            return mat.liquidKey();
        }
        String key = mat.itemKey();
        return key != null && (key.startsWith("minecraft:") || index.getItem(key) != null) ? key : null;
    }

    private void useInBuilder(MaterialInfo mat, PartSlot slot) {
        openTab(BUILDER);
        armor = slot.isArmorSlot();
        part = slot.ordinal() % 3;
        (armor ? armorPick : toolPick)[part] = mat.id();
        picker.pos = 0;
        build.pos = 0;
    }

    /** Cara mendapat bahan, dalam kalimat. */
    private static String source(MaterialInfo mat) {
        String s = mat.formatSourceFormula();
        if (s.startsWith("Alloy: ")) {
            return t("Melt together: {0}", s.substring(7));
        }
        if (s.startsWith("Melt: ")) {
            return t("Melt in the Smeltery: {0}", s.substring(6).replace(" in Smeltery", "").replaceAll("\\((\\d+)u\\)", "($1 units)")
                    .replace("(1 units)", "(1 unit)").replace("units)", pick("units)", "unit)")));
        }
        return "No melting. Use it at the Tinker's Crafting Station.";
    }

    // ---- panduan ----

    private void drawGuide() {
        Rect view = body();
        int y = begin(guide, view);
        int x = innerX(view);
        int w = innerW(view);

        y = section("How it works", x, y, w);
        y = wrap("Tinker's gear is built from 3 parts. You choose the material of each part, and every material adds its own effect.",
                x, y, w, p.textPrimary()) + 4;
        y = parts("Tool", new String[]{"PART_PICKAXE_HEAD_DUMMY", "PART_BINDING_DUMMY", "PART_TOOL_ROD_DUMMY"}, "Head + Binder + Rod", x, y);
        y = parts("Armor", new String[]{"PART_CHEST_PLATE_DUMMY", "PART_GAMBESON_DUMMY", "PART_MAIL_LINKS_DUMMY"},
                "Plates + Gambeson + Links", x, y) + 4;

        y = section("Step by step", x, y, w);
        y = step(1, "TINKERS_SMELTERY_CORE", "Build a Tinker's Smeltery", "It melts metal into liquid. It needs lava as fuel.", x, y, w);
        y = step(2, "CAST_PICKAXEHEAD", "Make a cast for each metal part",
                "Craft a Cast Prototype at the Tinker's Crafting Station, then cast metal around it in the Smeltery. "
                        + "This uses up the prototype.", x, y, w);
        y = step(3, "PART_PICKAXE_HEAD_DUMMY", "Cast the metal parts", "Pour your chosen metal into the cast.", x, y, w);
        y = step(4, "TINKERS_WORKBENCH", "Craft the other parts",
                "The binder and the gambeson are made at the Tinker's Crafting Station.", x, y, w);
        y = step(5, "TINKERS_TABLE", "Put the 3 parts together", "Use the Tool Station for tools and the Armor Station for armor.", x, y, w);
        y = step(6, "TINKERS_MOD_STATION", "Add modifiers",
                "Your gear levels up as you use it. Each level gives 1 modifier slot. See Materials > Modifiers.", x, y, w);
        y = note("Not sure which material to use? Search for the effect you want in the Effects tab.", x, y, w);

        y = section("Other stations", x, y, w);
        y = step(0, "TINKERS_REPAIR_BENCH", "Repair Bench", "Repairs damaged gear with a Repair Kit.", x, y, w);
        y = step(0, "TINKERS_SWAPPING_STATION", "Swapping Station", "Replaces a part of your gear with a new one.", x, y, w) + 2;

        y = section("How much each part costs", x, y, w);
        for (PartCostInfo pc : data.partCosts()) {
            Matcher m = INGOTS.matcher(pc.costLabel());
            y = fact(pc.name(), m.find() ? t("{0} and its cast ({1} units)", m.group(2).toLowerCase(java.util.Locale.ROOT)
                            .replace("ingots", pick("ingots", "ingot")), m.group(1))
                    : ("Binding".equals(pc.name()) ? "5 of the material (X shape)" : "6 of the material (ring shape)"),
                    100, x, y, w) + 1;
        }
        y = wrap("1 nugget = 1 unit, 1 ingot = 9 units, 1 block = 81 units.", x, y + 3, w, p.textMuted());
        end(guide, y + 3);
    }

    private int parts(String name, String[] keys, String text, int x, int y) {
        say(name, x, y + 5, p.accentText());
        for (int i = 0; i < keys.length; i++) {
            recipeSlot(keys[i], x + 36 + i * 20, y);
        }
        say(text, x + 102, y + 5, p.textPrimary());
        return y + 21;
    }

    // ---- perakit ----

    private void drawBuilder() {
        Rect b = body();
        PartSlot[] slots = armor ? ARMOR : TOOL;
        String[] pick = armor ? armorPick : toolPick;
        BuildSummary sum = data.buildSummary(armor, pick[0], pick[1], pick[2]);
        int lw = b.w() * 44 / 100;

        choices(new Rect(b.x(), b.y(), lw, 16), new String[]{"Tool", "Armor"}, armor ? 1 : 0, i -> {
            armor = i == 1;
            picker.pos = 0;
            build.pos = 0;
        });
        int count = sum.planItemKeys().size();
        button(new Rect(b.x() + lw + 4, b.y(), b.w() - lw - 4, 16), "Send materials to Planner", count > 0 ? p.okColor() : p.textMuted(),
                btn -> plan(sum), count > 0 ? t(count == 1 ? "Plans {0} material for this build" : "Plans {0} materials for this build", count) : "Nothing to plan",
                "This replaces your current plan. Vanilla materials are not included.");

        int y = b.y() + 20;
        if (roomy()) {
            say("1. Pick a part", b.x() + 2, y, p.infoText());
            y += 11;
        }
        for (int i = 0; i < sum.slots().size(); i++) {
            BuildSlotSummary bs = sum.slots().get(i);
            int at = i;
            Rect r = new Rect(b.x(), y, lw, roomy() ? 23 : 18);
            row(r, bs.slot().displayName(), part == i, btn -> {
                part = at;
                picker.pos = 0;
            });
            if (bs.material() != null) {
                g.fakeItem(icon(bs.material()), r.x() + 3, r.y() + (r.h() - 16) / 2);
            }
            sayFit(bs.slot().displayName() + ": " + (bs.trait() != null ? bs.trait().name() : tr("no effect")), r.x() + 23, r.y() + (roomy() ? 3 : 5),
                    lw - 26, part == i ? p.accentText() : p.textPrimary());
            if (roomy()) {
                sayFit(bs.material() != null ? bs.material().name() : "-", r.x() + 23, r.y() + 13, lw - 26, p.textMuted());
            }
            y += r.h() + 1;
        }
        y += 2;
        if (roomy()) {
            say("2. Pick its effect", b.x() + 2, y, p.infoText());
            y += 11;
        }
        filter(new Rect(b.x(), y, lw, 15), t("Search {0} effects", slots[part].displayName()));
        y += 18;
        Rect view = new Rect(b.x(), y, lw, b.y() + b.h() - y);
        int cy = begin(picker, view);
        int x = innerX(view);
        int w = innerW(view);
        for (TraitMatch m : data.searchTraits(query(), slots[part], null)) {
            cy = traitRow(m, m.material().name(), m.material().id().equals(pick[part]), x, cy, w, () -> {
                pick[part] = m.material().id();
                build.pos = 0;
            });
        }
        end(picker, cy);

        int ry = b.y() + 20;
        if (roomy()) {
            say(armor ? "3. Your armor" : "3. Your tool", b.x() + lw + 6, ry, p.infoText());
            ry += 11;
        }
        drawBuild(sum, new Rect(b.x() + lw + 4, ry, b.w() - lw - 4, b.y() + b.h() - ry));
    }

    private void drawBuild(BuildSummary sum, Rect view) {
        int y = begin(build, view);
        int x = innerX(view);
        int w = innerW(view);
        for (BuildSlotSummary bs : sum.slots()) {
            if (bs.material() == null) {
                continue;
            }
            y = section(bs.slot().displayName() + (bs.trait() != null ? ": " + bs.trait().name() : ""), x, y, w);
            if (bs.trait() != null) {
                y = wrap(bs.trait().description(), x, y, w, p.textPrimary()) + 4;
            }
            y = materialLine(bs.material(), x, y, w) + 5;
        }
        end(build, y);
    }

    /** Gambar bahan (klik = resep), namanya, dan cara mendapatnya. */
    private int materialLine(MaterialInfo mat, int x, int y, int w) {
        String key = recipeKey(mat);
        Rect r = new Rect(x, y, 18, 18);
        MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
        g.fakeItem(icon(mat), x + 1, y + 1);
        if (key != null) {
            hit(r, "material:" + mat.id(), b -> openRecipe(key, b == 1));
            if (over(r)) {
                tip(mat.name(), "Click: show recipe");
            }
        }
        sayFit(mat.name(), x + 24, y, w - 24, p.accentText());
        return Math.max(wrap(source(mat), x + 24, y + 11, w - 24, p.okColor()), y + 19);
    }

    private int traitRow(TraitMatch m, String sub, boolean sel, int x, int y, int w, Runnable click) {
        if (visible(y, TALL_ROW)) {
            if (row(new Rect(x, y, w, TALL_ROW - 2), m.trait().name() + "|" + m.material().id() + "|" + m.slot(), sel, b -> click.run())) {
                tip(m.trait().name(), m.trait().description(), t("Made of {0}.", m.material().name()));
            }
            g.fakeItem(icon(m.material()), x + 2, y + 4);
            say(fit(m.trait().name(), w - 24), x + 22, y + 3, sel ? p.accentText() : p.textPrimary());
            say(fit(sub, w - 24), x + 22, y + 13, p.textMuted());
        }
        return y + TALL_ROW;
    }

    private void plan(BuildSummary sum) {
        List<String> keys = sum.planItemKeys();
        if (keys.isEmpty()) {
            return;
        }
        PlannerState.setTarget(config, keys.get(0), 1, false);
        for (String key : keys.subList(1, keys.size())) {
            PlannerState.addTarget(config, key, 1, true);
        }
        PlannerState.markDirty();
        this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, null, 1));
    }

    // ---- daftar efek ----

    private void drawEffects() {
        Rect b = body();
        String[] labels = new String[SLOT_FILTERS.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = SLOT_FILTERS[i] == null ? "All" : fit(SLOT_FILTERS[i].displayName(), b.w() / labels.length - 6).replace("...", ".");
        }
        choices(new Rect(b.x(), b.y(), b.w(), 15), labels, slotFilter, i -> {
            slotFilter = i;
            effects.pos = 0;
        });
        filter(new Rect(b.x(), b.y() + 18, b.w(), 15), t("Search {0} effects: smelt, 3x3, haste, heal, exp...", data.totalTraitCount()));

        int lw = b.w() * 46 / 100;
        Rect view = new Rect(b.x(), b.y() + 36, lw, b.h() - 36);
        List<TraitMatch> rows = data.searchTraits(query(), SLOT_FILTERS[slotFilter], null);
        if (!rows.isEmpty() && !rows.contains(effect)) {
            effect = rows.get(0);
        }
        int y = begin(effects, view);
        int x = innerX(view);
        int w = innerW(view);
        for (TraitMatch m : rows) {
            y = traitRow(m, m.slot().displayName() + ", " + m.material().name(), m.equals(effect), x, y, w, () -> {
                effect = m;
                effectInfo.pos = 0;
            });
        }
        if (rows.isEmpty()) {
            y = wrap("No effect found.", x, y, w, p.textMuted());
        }
        end(effects, y);

        view = new Rect(b.x() + lw + 4, b.y() + 36, b.w() - lw - 4, b.h() - 36);
        y = begin(effectInfo, view);
        x = innerX(view);
        w = innerW(view);
        if (effect != null && !rows.isEmpty()) {
            TraitMatch m = effect;
            say(fit(m.trait().name(), w), x, y, p.accentText());
            y = wrap(t(m.slot().isToolSlot() ? "Put it in the {0} of a tool." : "Put it in the {0} of your armor.",
                    m.slot().displayName().toLowerCase(java.util.Locale.ROOT)), x, y + 11, w, p.textMuted()) + 5;
            y = section("What it does", x, y, w);
            y = wrap(m.trait().description(), x, y, w, p.textPrimary()) + 3;
            if (!m.trait().events().isEmpty()) {
                y = wrap(t("Works {0}.", String.join(", ", m.trait().events().stream().map(e -> tr(when(e))).toList())),
                        x, y, w, p.textMuted()) + 4;
            }
            y = section("Material", x, y, w);
            y = materialLine(m.material(), x, y, w) + 6;
            button(new Rect(x, y, Math.min(w, 110), 16), "Use in Builder", p.okColor(), btn -> useInBuilder(m.material(), m.slot()));
            y += 20;
        }
        end(effectInfo, y);
    }

    private static String when(String event) {
        return switch (event) {
            case "TICK" -> "all the time";
            case "BLOCK_BREAK" -> "when you break a block";
            case "ENTITY_DAMAGED" -> "when you hit something";
            case "PLAYER_DAMAGED" -> "when you get hit";
            case "INTERACT" -> "when you right-click";
            case "DURABILITY" -> "when it loses durability";
            default -> event.toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        };
    }

    // ---- daftar bahan ----

    private void drawMaterials() {
        Rect b = body();
        choices(new Rect(b.x(), b.y(), b.w(), 15), new String[]{"All", "Core", "DynaTech", "Networks", "Modifiers"}, group, i -> {
            group = i;
            materials.pos = 0;
            filterBox.setValue("");
        });
        if ("MODIFIERS".equals(MATERIAL_GROUPS[group])) {
            drawModifiers(new Rect(b.x(), b.y() + 18, b.w(), b.h() - 18));
            return;
        }
        filter(new Rect(b.x(), b.y() + 18, b.w(), 15), t("Search {0} materials by name or effect", data.allMaterials().size()));

        int lw = b.w() * 40 / 100;
        Rect view = new Rect(b.x(), b.y() + 36, lw, b.h() - 36);
        List<MaterialInfo> rows = data.searchMaterials(query(), MATERIAL_GROUPS[group]);
        if (reveal) {
            reveal = false;
            materials.pos = Math.max(0, rows.indexOf(material) * ROW - view.h() / 2 + ROW);
        }
        int y = begin(materials, view);
        int x = innerX(view);
        int w = innerW(view);
        for (MaterialInfo mat : rows) {
            if (visible(y, ROW)) {
                boolean sel = mat.equals(material);
                row(new Rect(x, y, w, ROW - 2), mat.name(), sel, btn -> {
                    material = mat;
                    materialInfo.pos = 0;
                });
                g.fakeItem(icon(mat), x + 2, y + 1);
                sayFit(mat.name(), x + 22, y + 5, w - 24, sel ? p.accentText() : p.textPrimary());
            }
            y += ROW;
        }
        if (rows.isEmpty()) {
            y = wrap("No material found.", x, y, w, p.textMuted());
        }
        end(materials, y);

        view = new Rect(b.x() + lw + 4, b.y() + 36, b.w() - lw - 4, b.h() - 36);
        y = begin(materialInfo, view);
        if (material != null) {
            y = drawMaterial(material, innerX(view), y, innerW(view));
        }
        end(materialInfo, y);
    }

    private int drawMaterial(MaterialInfo mat, int x, int y, int w) {
        y = materialLine(mat, x, y, w) + 1;
        String planKey = mat.preferredPlannerKey();
        boolean canPlan = planKey != null && !planKey.startsWith("minecraft:") && index.getItem(planKey) != null;
        if (canPlan) {
            button(new Rect(x + 24, y, 92, 14), "Open in Planner", p.okColor(),
                    b -> this.minecraft.gui.setScreen(new CraftPlannerScreen(this, index, stackFactory, planKey, 1)));
            y += 16;
        }
        wrap(t("From {0}", "Core".equals(mat.addon()) ? "SlimeTinker" : mat.addon()), x + 24, y + 2, w - 24, p.textMuted());
        y += 17;
        y = traits("In a tool", TOOL, mat, x, y, w);
        return traits("In armor", ARMOR, mat, x, y, w);
    }

    private int traits(String title, PartSlot[] slots, MaterialInfo mat, int x, int y, int w) {
        y = section(title, x, y, w);
        for (PartSlot slot : slots) {
            TraitInfo tr = mat.traitFor(slot);
            if (tr == null) {
                say(t("{0}: cannot be used", slot.displayName()), x, y, p.textMuted());
                y += 14;
                continue;
            }
            sayFit(slot.displayName() + ": " + tr.name(), x, y + 2, w - 40, p.accentText());
            button(new Rect(x + w - 36, y, 36, 12), "Use", p.okColor(), b -> useInBuilder(mat, slot), "Use it in the Builder");
            y = wrap(tr.description(), x, y + 14, w, p.textPrimary()) + 5;
        }
        return y + 3;
    }

    private void drawModifiers(Rect view) {
        int y = begin(modifiers, view);
        int x = innerX(view);
        int w = innerW(view);
        y = note("Add modifiers at the Tinker's Modification Station. Each one takes a modifier slot. Your gear gets 1 slot per level.", x, y, w);
        for (ModifierInfo m : data.modifiers()) {
            Rect r = new Rect(x, y, 18, 18);
            MinecraftGuiDraw.drawItemSlot(g, p, r, over(r), false, false);
            icon(m.itemKey(), x + 1, y + 1);
            hit(r, "modifier:" + m.id(), b -> openRecipe(m.id(), false));
            if (over(r)) {
                tip(m.name(), "Click: show details");
            }
            sayFit(m.name().replace("Modifier: ", ""), x + 24, y, w - 24, p.accentText());
            y = wrap(t("For {0}", tr(m.appliesTo().toLowerCase(java.util.Locale.ROOT).replace("/", ", "))), x + 24, y + 11, w - 24, p.textMuted());
            y = wrap(m.description(), x + 24, y, w - 24, p.textPrimary()) + 1;
            String cost;
            if (m.levelCosts().stream().distinct().count() == 1) {
                cost = t("Amount needed: {0} for each of the {1} levels", m.levelCosts().get(0), m.levelCosts().size());
            } else {
                StringBuilder each = new StringBuilder();
                for (int i = 0; i < m.levelCosts().size(); i++) {
                    each.append(i > 0 ? ", " : "").append(m.levelCosts().get(i)).append(" (level ").append(i + 1).append(')');
                }
                cost = t("Amount needed: {0}", each);
            }
            y = wrap(cost, x + 24, y, w - 24, p.okColor()) + 6;
        }
        end(modifiers, y);
    }
}
