package id.arunika.sfrecipes.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * [ponder] Naskah adegan Slimefun dasar: menyusun mesin multiblock dan memakainya. Susunan bloknya diuji terhadap data
 * resep (SlimefunWikiTest), cara kerjanya mengikuti kode Slimefun yang dipakai server. Kalimatnya Inggris sederhana,
 * terjemahannya di wiki_id.json.
 */
final class SlimefunScenes {
    private static final String DISPENSER = "minecraft:dispenser[facing=up]";
    private static final String TABLE = "minecraft:crafting_table";
    private static final String WOOD_FENCE = "minecraft:oak_fence";
    private static final String NETHER_FENCE = "minecraft:nether_brick_fence";
    private static final String NETHER_BRICKS = "minecraft:nether_bricks";
    private static final String FIRE = "minecraft:fire";
    private static final String PISTON = "minecraft:piston[facing=up]";
    private static final String CAULDRON = "minecraft:cauldron";
    private static final String SLAB = "minecraft:smooth_stone_slab";
    private static final String STONE = "minecraft:stone";
    private static final String BOWL = "minecraft:bowl";
    private static final String COBBLE = "minecraft:cobblestone";
    private static final String GRAVEL = "minecraft:gravel";
    private static final String COAL = "minecraft:coal";
    private static final String GLOWSTONE = "minecraft:glowstone";
    private static final String LEATHER = "minecraft:leather";
    private static final String LOG = "minecraft:oak_log";
    private static final String PLANKS = "minecraft:oak_planks";
    private static final String SIFTED = "SIFTED_ORE";
    private static final String COPPER_DUST = "COPPER_DUST";
    private static final String COPPER = "COPPER_INGOT";
    private static final String LUMP = "ENDER_LUMP_2";

    static final List<PonderScene> ALL = Stream.concat(Stream.of(table(), mistakes(), metal(), grindStone(), oreCrusher(), smeltery(), compressor(),
            armorForge(), oreWasher(), panning(), workbench(), pressureChamber(), juicer(), tableSaw(), outputChest()), PowerScenes.ALL.stream()).toList();
    private static final Map<String, PonderScene> BY_ITEM = new HashMap<>();

    static {
        link("sf_table", "ENHANCED_CRAFTING_TABLE");
        link("sf_metal", "GOLD_PAN", SIFTED);
        link("sf_grind", "GRIND_STONE");
        link("sf_crusher", "ORE_CRUSHER");
        link("sf_smeltery", "SMELTERY", "MAKESHIFT_SMELTERY", "IGNITION_CHAMBER");
        link("sf_compressor", "COMPRESSOR");
        link("sf_armor", "ARMOR_FORGE");
        link("sf_washer", "ORE_WASHER");
        link("sf_panning", "AUTOMATED_PANNING_MACHINE");
        link("sf_workbench", "MAGIC_WORKBENCH");
        link("sf_pressure", "PRESSURE_CHAMBER");
        link("sf_juicer", "JUICER");
        link("sf_saw", "TABLE_SAW");
        link("sf_output", "OUTPUT_CHEST");
        link("en_start", "ENERGY_REGULATOR", "COAL_GENERATOR", "SOLAR_GENERATOR", "SOLAR_GENERATOR_2", "LAVA_GENERATOR", "BIO_REACTOR", "COMBUSTION_REACTOR");
        link("en_range", "ENERGY_CONNECTOR");
        link("en_chain", "SMALL_CAPACITOR", "MEDIUM_CAPACITOR", "BIG_CAPACITOR", "LARGE_CAPACITOR");
        link("cg_start", "CARGO_MANAGER", "CARGO_INPUT_NODE", "CARGO_OUTPUT_NODE");
        link("cg_range", "CARGO_CONNECTOR_NODE");
        link("cg_channel", "CARGO_OUTPUT_NODE_2");
    }

    private SlimefunScenes() {
    }

    private static void link(String scene, String... keys) {
        for (String key : keys) {
            BY_ITEM.put(key, ALL.stream().filter(s -> s.id().equals(scene)).findFirst().orElseThrow());
        }
    }

    static PonderScene forItem(String key) {
        return BY_ITEM.get(key);
    }

    private static PonderScene table() {
        return PonderScene.of("sf_table", "ENHANCED_CRAFTING_TABLE", "Your first machine", "Start here")
                .step("Many Slimefun machines are not one block. You build them from normal blocks. This is called a multiblock.")
                .step("Place a Dispenser. Look straight down while you place it, then it faces up like in the guide.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Hold Shift and place a Crafting Table on top of it. Without Shift, the dispenser just opens.")
                .place(TABLE, 0, 1, 0).tag(0, 1, 0)
                .step("Done! These 2 blocks are now an Enhanced Crafting Table. You never get it as an item, you only build it.")
                .good(0, 0, 0).good(0, 1, 0)
                .step("Let us make a Gold Pan. Right-click the dispenser at the bottom to open it.")
                .focus(0, 0, 0).pause(20).menu(0, 0, 0, "", "", "", "", "", "", "", "", "")
                .step("Put the items in the same places as in the recipe. Every slot counts, also the empty ones.")
                .hand(STONE, 0, 1, 2, 0, 0, 0).hand(BOWL, 0, 1, 2, 0, 0, 0).pause(6)
                .menu(0, 0, 0, "", "", "", STONE, BOWL, STONE, STONE, STONE, STONE)
                .step("Close the dispenser. Now right-click the Crafting Table on top. This is what makes the item.")
                .click(0, 1, 0, "Craft").pause(40).good(0, 1, 0)
                .step("The Gold Pan is in the dispenser. Open the dispenser again and take it out.")
                .menu(0, 0, 0, "GOLD_PAN", "", "", "", "", "", "", "", "").pause(40).hand("GOLD_PAN", 0, 0, 0, 0, 1, 2)
                .step("Need more than 1? Put a stack in every slot and right-click the table again and again.")
                .menu(0, 0, 0, "", "", "", STONE + "*64", BOWL + "*64", STONE + "*64", STONE + "*64", STONE + "*64", STONE + "*64")
                .end();
    }

    private static PonderScene mistakes() {
        return PonderScene.of("sf_mistakes", "minecraft:barrier", "It does not work!", "Common mistakes")
                .ready(TABLE, 0, 0, 0).ready("minecraft:dispenser[facing=down]", 0, 1, 0)
                .step("Does the normal crafting window open? Then Slimefun does not see a machine. A block is wrong or in the wrong place.")
                .bad(0, 0, 0).bad(0, 1, 0)
                .step("Here the 2 blocks are swapped. For the Enhanced Crafting Table, the dispenser must be under the table.")
                .take(0, 1, 0).take(0, 0, 0).pause(6).place(DISPENSER, 0, 0, 0).place(TABLE, 0, 1, 0).pause(6).good(0, 0, 0).good(0, 1, 0)
                .step("Does the dispenser open? Then you clicked the dispenser. To craft, click the Crafting Table.")
                .focus(0, 1, 0).pause(16).click(0, 1, 0, "Craft")
                .step("Is the recipe not recognized? Then an item is missing, extra, or in the wrong slot.")
                .menu(0, 0, 0, "", "", "", STONE, "!" + STONE, STONE, STONE, "!" + BOWL, STONE).bad(0, 0, 0)
                .step("Compare every slot with the recipe. The bowl belongs in the middle.")
                .menu(0, 0, 0, "", "", "", STONE, BOWL, STONE, STONE, STONE, STONE).good(0, 0, 0)
                .step("Is the inventory too full? The result needs a free slot. Take some items out of the dispenser.")
                .menu(0, 0, 0, "!" + GRAVEL, "!" + GRAVEL, "!" + GRAVEL, "!" + GRAVEL, "!" + GRAVEL, "!" + GRAVEL,
                        "!" + GRAVEL, "!" + GRAVEL, "!" + COBBLE + "*64").bad(0, 0, 0)
                .step("Is the item still locked? Open the guide, click the item and pay the XP levels. You pay only once.")
                .focus(0, 1, 0)
                .step("The direction of the dispenser is not the problem. Slimefun only checks which block is where.")
                .take(0, 1, 0).take(0, 0, 0).pause(4).place("minecraft:dispenser[facing=south]", 0, 0, 0).place(TABLE, 0, 1, 0)
                .pause(6).good(0, 0, 0)
                .step("But keep redstone away from it. A signal makes the dispenser throw your items out.")
                .place("minecraft:redstone_block", 1, 0, 0).pause(8).bad(1, 0, 0)
                .end();
    }

    private static PonderScene metal() {
        return PonderScene.of("sf_metal", "GOLD_PAN", "From stone to metal", "Your first ingots")
                .step("Slimefun has metals that you cannot mine, like tin, zinc and silver. You make them from cobblestone.")
                .place(DISPENSER, 0, 0, 0).place(WOOD_FENCE, 0, 1, 0)
                .place(CAULDRON, 4, 0, 0).place(WOOD_FENCE, 4, 1, 0).place(DISPENSER, 4, 2, 0)
                .place(FIRE, 7, 0, 0).place(NETHER_BRICKS, 6, 1, 0).place(DISPENSER, 7, 1, 0).place(NETHER_BRICKS, 8, 1, 0).place(NETHER_FENCE, 7, 2, 0)
                .step("Put cobblestone in a Grind Stone and right-click the fence. You get gravel.")
                .hand(COBBLE, 0, 1, 2, 0, 0, 0).pause(10).click(0, 1, 0, "Cobblestone to gravel").pause(30).hand(GRAVEL, 0, 0, 0, 0, 1, 2)
                .step("Place the gravel on the ground. Hold a Gold Pan and right-click the gravel.")
                .place(GRAVEL, 2, 0, 0).pause(10).click(2, 0, 0, "Gold Pan in your hand")
                .step("The gravel is gone and you get an item. About 1 in 3 times it is Sifted Ore, the item you want.")
                .hand(SIFTED, 2, 0, 0, 2, 1, 2).take(2, 0, 0)
                .step("Put Sifted Ore in an Ore Washer and right-click the fence. You get 1 random dust out of 9 kinds.")
                .hand(SIFTED, 4, 2, 2, 4, 2, 0).pause(10).click(4, 1, 0, "Sifted Ore to dust").pause(30).hand(COPPER_DUST, 4, 2, 0, 4, 2, 2)
                .step("Put the dust in a Smeltery and right-click the fence. Now you have your first ingot!")
                .hand(COPPER_DUST, 7, 2, 2, 7, 1, 0).pause(10).click(7, 2, 0, "Dust to ingot").pause(30).hand(COPPER, 7, 1, 0, 7, 2, 2)
                .step("Most Slimefun recipes use these ingots. Later, electric machines do all of this work for you.")
                .good(0, 0, 0).good(4, 2, 0).good(7, 1, 0)
                .end();
    }

    private static PonderScene grindStone() {
        return PonderScene.of("sf_grind", "GRIND_STONE", "Grind Stone", "Items into other items")
                .step("Start with a Dispenser. Look straight down while you place it, then it faces up.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Hold Shift and place a wooden fence on top. Every kind of wood works.")
                .place(WOOD_FENCE, 0, 1, 0).pause(4).good(0, 0, 0).good(0, 1, 0)
                .step("Open the dispenser and put your items in. In this machine, the slot does not matter.")
                .hand(COBBLE, 0, 1, 2, 0, 0, 0).pause(6).menu(0, 0, 0, COBBLE + "*64", "", "", "", "", "", "", "", "")
                .step("Right-click the fence. Every click turns 1 cobblestone into 1 gravel.")
                .click(0, 1, 0, "Grind").pause(30).menu(0, 0, 0, COBBLE + "*63", GRAVEL, "", "", "", "", "", "", "")
                .step("The gravel stays in the dispenser. Open it to take the gravel out.")
                .hand(GRAVEL, 0, 0, 0, 0, 1, 2)
                .step("It also turns wheat into Wheat Flour and nether wart into Magical Lumps. Look at its uses for the full list.")
                .menu(0, 0, 0, "minecraft:wheat", "WHEAT_FLOUR", "", "minecraft:nether_wart", "MAGIC_LUMP_1*2", "", "", "", "")
                .end();
    }

    private static PonderScene oreCrusher() {
        return PonderScene.of("sf_crusher", "ORE_CRUSHER", "Ore Crusher", "Twice the metal")
                .step("Start with a Dispenser that faces up.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Place Iron Bars on the left and on the right of it.")
                .place("minecraft:iron_bars[east=true]", -1, 0, 0).place("minecraft:iron_bars[west=true]", 1, 0, 0).tag(1, 0, 0)
                .step("Hold Shift and place a Nether Brick Fence on top. A wooden fence does not work here.")
                .place(NETHER_FENCE, 0, 1, 0).pause(4).tag(0, 1, 0)
                .step("Put ore in the dispenser and right-click the fence. 1 Iron Ore gives 2 Iron Dust.")
                .menu(0, 0, 0, "minecraft:iron_ore", "", "", "", "", "", "", "", "").pause(26).click(0, 1, 0, "Crush")
                .pause(26).menu(0, 0, 0, "IRON_DUST*2", "", "", "", "", "", "", "", "")
                .step("Smelt the dust in a Smeltery. That is 2 ingots from 1 ore. Use Silk Touch, because Raw Iron gives only 1 dust.")
                .menu(0, 0, 0, "minecraft:raw_iron", "IRON_DUST", "", "", "", "", "", "", "")
                .step("You may turn a machine in any direction, as long as every block keeps its place.")
                .take(-1, 0, 0).take(1, 0, 0).pause(4).place("minecraft:iron_bars[south=true]", 0, 0, -1).place("minecraft:iron_bars[north=true]", 0, 0, 1)
                .pause(4).good(0, 0, 0).good(0, 1, 0)
                .end();
    }

    private static PonderScene smeltery() {
        return PonderScene.of("sf_smeltery", "SMELTERY", "Smeltery", "Dust into ingots")
                .step("The Smeltery needs fire at the bottom. Start with Netherrack, because fire on it does not burn out.")
                .place("minecraft:netherrack", 0, 0, 0).tag(0, 0, 0)
                .step("Leave 1 block free for the fire. Place the Dispenser above that, with Nether Bricks on the left and right.")
                .place(NETHER_BRICKS, -1, 2, 0).place(DISPENSER, 0, 2, 0).place(NETHER_BRICKS, 1, 2, 0).tag(1, 2, 0).pause(10).focus(0, 1, 0)
                .step("Hold Shift and place a Nether Brick Fence on top of the dispenser.")
                .place(NETHER_FENCE, 0, 3, 0).tag(0, 3, 0)
                .step("Light the Netherrack with Flint and Steel. The machine only works while the fire burns.")
                .place(FIRE, 0, 1, 0).pause(4).good(0, 1, 0)
                .step("Put dust in the dispenser and right-click the fence. 1 dust gives 1 ingot.")
                .menu(0, 2, 0, COPPER_DUST, "", "", "", "", "", "", "", "").pause(26).click(0, 3, 0, "Smelt")
                .pause(26).menu(0, 2, 0, COPPER, "", "", "", "", "", "", "", "")
                .step("Put different metals in together to make an alloy. Steel needs Iron Dust, Carbon and an Iron Ingot, in any slot.")
                .menu(0, 2, 0, "IRON_DUST", "CARBON", "minecraft:iron_ingot", "", "", "", "", "", "").pause(50)
                .menu(0, 2, 0, "STEEL_INGOT", "", "", "", "", "", "", "", "")
                .step("Sometimes the fire goes out after smelting. Just light it again.")
                .take(0, 1, 0).pause(36).place(FIRE, 0, 1, 0)
                .step("Tired of that? Place an Automatic Ignition Chamber in front of or behind the dispenser, and fill it with Flint and Steel.")
                .place("IGNITION_CHAMBER[facing=south]", 0, 2, 1).tag(0, 2, 1)
                .step("No Nether Bricks yet? Build a Makeshift Smeltery with Bricks and a wooden fence. It makes no alloys, and its fire goes out every time.")
                .take(0, 2, 1).take(-1, 2, 0).take(1, 2, 0).take(0, 3, 0)
                .place("minecraft:bricks", -1, 2, 0).place("minecraft:bricks", 1, 2, 0).place(WOOD_FENCE, 0, 3, 0).tag(1, 2, 0)
                .end();
    }

    private static PonderScene compressor() {
        return PonderScene.of("sf_compressor", "COMPRESSOR", "Compressor", "Many items into one")
                .step("Start with a Dispenser that faces up.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Place a Piston on the left and on the right. Normal pistons, not sticky ones.")
                .place(PISTON, -1, 0, 0).place(PISTON, 1, 0, 0).tag(1, 0, 0)
                .step("Hold Shift and place a Nether Brick Fence on top of the dispenser.")
                .place(NETHER_FENCE, 0, 1, 0).pause(4).tag(0, 1, 0)
                .step("Put in 8 Coal and right-click the fence. After 3 seconds you get 1 Carbon.")
                .menu(0, 0, 0, COAL + "*8", "", "", "", "", "", "", "", "").pause(26).click(0, 1, 0, "Compress")
                .pause(26).menu(0, 0, 0, "CARBON", "", "", "", "", "", "", "", "")
                .step("The 8 items must be in the same slot. 4 in one slot and 4 in another do not work.")
                .menu(0, 0, 0, "!" + COAL + "*4", "!" + COAL + "*4", "", "", "", "", "", "", "").bad(0, 0, 0)
                .step("You need Carbon for steel. 4 Carbon make Compressed Carbon, and 8 Steel Ingots make a Steel Plate.")
                .menu(0, 0, 0, "CARBON*4", "COMPRESSED_CARBON", "", "STEEL_INGOT*8", "STEEL_PLATE", "", "", "", "")
                .end();
    }

    private static PonderScene armorForge() {
        return PonderScene.of("sf_armor", "ARMOR_FORGE", "Armor Forge", "Special armor")
                .step("Start with a Dispenser that faces up.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Hold Shift and place an Anvil on top. Use a new one, because a damaged anvil does not work.")
                .place("minecraft:anvil", 0, 1, 0).tag(0, 1, 0)
                .step("It works like the Enhanced Crafting Table: every item has its own slot. This is a Glowstone Helmet.")
                .menu(0, 0, 0, GLOWSTONE, GLOWSTONE, GLOWSTONE, GLOWSTONE, "", GLOWSTONE, "", "", "")
                .step("Right-click the anvil and wait 3 seconds.")
                .click(0, 1, 0, "Forge").pause(30).good(0, 1, 0)
                .step("The helmet is in the dispenser.")
                .menu(0, 0, 0, "GLOWSTONE_HELMET", "", "", "", "", "", "", "", "").pause(30).hand("GLOWSTONE_HELMET", 0, 0, 0, 0, 1, 2)
                .end();
    }

    private static PonderScene oreWasher() {
        return PonderScene.of("sf_washer", "ORE_WASHER", "Ore Washer", "Sifted Ore into dust")
                .step("Start with a Cauldron on the ground. It must be empty: with water in it, Slimefun does not see the machine.")
                .place(CAULDRON, 0, 0, 0).tag(0, 0, 0)
                .step("Place a wooden fence on top of it.")
                .place(WOOD_FENCE, 0, 1, 0).tag(0, 1, 0)
                .step("Place a Dispenser on top of the fence. In this machine, the dispenser is at the top.")
                .place(DISPENSER, 0, 2, 0).tag(0, 2, 0)
                .step("Put Sifted Ore in the dispenser and right-click the fence.")
                .menu(0, 2, 0, SIFTED + "*16", "", "", "", "", "", "", "", "").pause(26).click(0, 1, 0, "Wash")
                .step("Each click gives 1 random dust and 1 Stone Chunk. Keep a few slots free for all the kinds of dust.")
                .menu(0, 2, 0, SIFTED + "*12", "STONE_CHUNK*4", "TIN_DUST", "ZINC_DUST", COPPER_DUST, "SILVER_DUST", "", "", "")
                .step("It can also make Salt from 2 Sand.")
                .menu(0, 2, 0, "minecraft:sand*2", "SALT", "", "", "", "", "", "", "")
                .end();
    }

    private static PonderScene panning() {
        return PonderScene.of("sf_panning", "AUTOMATED_PANNING_MACHINE", "Panning Machine", "Faster panning")
                .step("This machine has no dispenser. Start with an empty Cauldron.")
                .place(CAULDRON, 0, 0, 0).tag(0, 0, 0)
                .step("Place a wooden trapdoor on top. Every kind of wood works.")
                .place("minecraft:oak_trapdoor", 0, 1, 0).tag(0, 1, 0)
                .step("Hold gravel in your hand and right-click the trapdoor. You can click many times in a row.")
                .click(0, 1, 0, "Gravel in your hand").pause(20).hand(GRAVEL, 0, 1, 2, 0, 0, 0)
                .step("A few seconds later the result pops out: Sifted Ore, flint, clay or an iron nugget.")
                .pause(10).hand(SIFTED, 0, 0, 0, 0, 1, 2)
                .step("Place an Output Chest next to the cauldron, and the results go in there.")
                .place("OUTPUT_CHEST", 1, 0, 0).tag(1, 0, 0).flow(SIFTED, 0, 0, 0, 1, 0, 0)
                .end();
    }

    private static PonderScene workbench() {
        return PonderScene.of("sf_workbench", "MAGIC_WORKBENCH", "Magic Workbench", "Magic items")
                .step("Place a Bookshelf, a Crafting Table and a Dispenser in one row on the ground.")
                .place("minecraft:bookshelf", -1, 0, 0).place(TABLE, 0, 0, 0).place(DISPENSER, 1, 0, 0).tag(-1, 0, 0).tag(1, 0, 0)
                .step("The Crafting Table must be in the middle. The bookshelf and the dispenser may swap sides.")
                .focus(0, 0, 0)
                .step("Open the dispenser and put the recipe in. Every item has its own slot. This is an Ender Backpack.")
                .menu(1, 0, 0, LUMP, LEATHER, LUMP, LEATHER, "minecraft:chest", LEATHER, LUMP, LEATHER, LUMP)
                .step("Close it and right-click the Crafting Table.")
                .click(0, 0, 0, "Craft").pause(30).good(0, 0, 0)
                .step("The backpack is in the dispenser.")
                .menu(1, 0, 0, "ENDER_BACKPACK", "", "", "", "", "", "", "", "").pause(30).hand("ENDER_BACKPACK", 1, 0, 0, 1, 1, 2)
                .end();
    }

    private static PonderScene pressureChamber() {
        return PonderScene.of("sf_pressure", "PRESSURE_CHAMBER", "Pressure Chamber", "The biggest one")
                .step("Bottom row: an empty Cauldron with a Piston on each side.")
                .place(PISTON, -1, 0, 0).place(CAULDRON, 0, 0, 0).place(PISTON, 1, 0, 0).tag(0, 0, 0)
                .step("Middle row: Glass with a Piston on each side. Use normal clear glass.")
                .place(PISTON, -1, 1, 0).place("minecraft:glass", 0, 1, 0).place(PISTON, 1, 1, 0).tag(0, 1, 0)
                .step("Top row: a Dispenser with a Smooth Stone Slab on each side. Look up while you place the dispenser, then it faces down.")
                .place(SLAB, -1, 2, 0).place("minecraft:dispenser[facing=down]", 0, 2, 0).place(SLAB, 1, 2, 0).tag(0, 2, 0).tag(1, 2, 0)
                .step("Put the item in the dispenser at the top, for example a Carbon Chunk.")
                .menu(0, 2, 0, "CARBON_CHUNK", "", "", "", "", "", "", "", "")
                .step("Now right-click the Cauldron at the bottom and wait 3 seconds.")
                .click(0, 0, 0, "Press").focus(0, 0, 0)
                .step("The Synthetic Diamond is in the dispenser.")
                .menu(0, 2, 0, "SYNTHETIC_DIAMOND", "", "", "", "", "", "", "", "").pause(30).hand("SYNTHETIC_DIAMOND", 0, 2, 0, 0, 2, 2)
                .end();
    }

    private static PonderScene juicer() {
        return PonderScene.of("sf_juicer", "JUICER", "Juicer", "Fruit into juice")
                .step("Start with a Dispenser that faces up.")
                .place(DISPENSER, 0, 0, 0).tag(0, 0, 0)
                .step("Hold Shift and place a Nether Brick Fence on top of the dispenser.")
                .place(NETHER_FENCE, 0, 1, 0).tag(0, 1, 0)
                .step("Place Glass on top of the fence.")
                .place("minecraft:glass", 0, 2, 0).tag(0, 2, 0)
                .step("Put fruit in the dispenser and right-click the fence in the middle.")
                .menu(0, 0, 0, "minecraft:apple*8", "", "", "", "", "", "", "", "").pause(26).click(0, 1, 0, "Press")
                .step("Every click makes 1 juice. The juice is in the dispenser.")
                .menu(0, 0, 0, "minecraft:apple*7", "APPLE_JUICE", "", "", "", "", "", "", "").pause(20).hand("APPLE_JUICE", 0, 0, 0, 0, 1, 2)
                .end();
    }

    private static PonderScene tableSaw() {
        return PonderScene.of("sf_saw", "TABLE_SAW", "Table Saw", "8 planks from 1 log")
                .step("This machine has no dispenser. Start with a Block of Iron.")
                .place("minecraft:iron_block", 0, 0, 0).tag(0, 0, 0)
                .step("Place a Stonecutter on top of it.")
                .place("minecraft:stonecutter[facing=south]", 0, 1, 0).tag(0, 1, 0)
                .step("Place a Smooth Stone Slab on the left and right of the Stonecutter. Hold Shift, or the Stonecutter opens.")
                .place(SLAB, -1, 1, 0).place(SLAB, 1, 1, 0).tag(1, 1, 0)
                .step("Hold logs in your hand and right-click the Stonecutter. 1 log gives 8 planks instead of 4.")
                .click(0, 1, 0, "Logs in your hand").pause(20).hand(LOG, 0, 1, 2, 0, 1, 0).pause(8).hand(PLANKS, 0, 1, 0, 1, 1, 2)
                .step("Planks work too. 1 plank gives 4 sticks.")
                .hand(PLANKS, 0, 1, 2, 0, 1, 0).pause(8).hand("minecraft:stick", 0, 1, 0, 1, 1, 2)
                .end();
    }

    private static PonderScene outputChest() {
        return PonderScene.of("sf_output", "OUTPUT_CHEST", "Output Chest", "Collect the results")
                .ready(DISPENSER, 0, 0, 0).ready(WOOD_FENCE, 0, 1, 0)
                .step("Normally the result stays in the dispenser. After a while, the dispenser is full and the machine stops.")
                .menu(0, 0, 0, COBBLE + "*64", GRAVEL + "*64", GRAVEL + "*64", GRAVEL + "*64", GRAVEL + "*64", GRAVEL + "*64",
                        GRAVEL + "*64", GRAVEL + "*64", GRAVEL + "*64").bad(0, 0, 0)
                .step("An Output Chest solves this. You craft it in the Enhanced Crafting Table.")
                .menu(0, 0, 0, COBBLE + "*64", "", "", "", "", "", "", "", "")
                .step("Place it so that it touches the dispenser: on a side or on top, but not below.")
                .place("OUTPUT_CHEST", 1, 0, 0).tag(1, 0, 0).pause(10).arrow(0, 0, 0, 1, 0, 0)
                .step("Now the results go into the chest. One chest can touch the dispensers of more than one machine.")
                .click(0, 1, 0, "Grind").pause(10).good(1, 0, 0).flow(GRAVEL, 0, 0, 0, 1, 0, 0)
                .step("A normal chest does not work for this. It must be the Output Chest from Slimefun.")
                .stop().take(1, 0, 0).pause(4).place("minecraft:chest", 1, 0, 0).tag(1, 0, 0).pause(4).bad(1, 0, 0)
                .end();
    }
}
