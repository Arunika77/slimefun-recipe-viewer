package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunData.RecipeDef;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * [wiki-slimefun] Isi wiki pemula: apa itu Slimefun, langkah awal, dan mesin dasar. Dibaca dari kode Slimefun4-Gugu;
 * susunan blok mesinnya tidak ditulis di sini, tetapi diambil dari data resep lewat {@link #layout}.
 */
public final class SlimefunWiki {
    /** {@code click}: petak yang diklik kanan di susunan 3x3, -1 kalau bukan mesin multiblock. */
    public record Machine(String key, int click, String what, List<String> how, List<String> know) {
        public PonderScene scene() {
            return PonderScenes.forItem(key);
        }
    }

    private static final String SAME_PLACE = "Put the items in the dispenser in the same places as in the recipe.";
    private static final String ANY_SLOT = "Put the items in the dispenser. The slot does not matter.";
    private static final String IN_DISPENSER = "The result is in the dispenser. Open it to take the result out.";
    private static final String EMPTY_CAULDRON = "The Cauldron must be empty. With water in it, Slimefun does not see the machine.";
    private static final String NETHER_ONLY = "Only a Nether Brick Fence works here, not a wooden fence.";
    private static final String ANY_WOOD = "Every kind of wood works.";

    private static final List<Machine> MACHINES = List.of(
            new Machine("ENHANCED_CRAFTING_TABLE", 4,
                    "The most important machine. Most Slimefun items are made here. A normal crafting table cannot make them.",
                    List.of("Open the dispenser at the bottom.", SAME_PLACE, "Close it and right-click the Crafting Table on top.", IN_DISPENSER),
                    List.of("It costs no XP to unlock, so build it first.",
                            "Put a stack in every slot to craft many times. Every click makes the item once.",
                            "Hold Shift to place the table on the dispenser.")),
            new Machine("GRIND_STONE", 4,
                    "Grinds items into other items, for example cobblestone into gravel and wheat into flour.",
                    List.of(ANY_SLOT, "Right-click the fence.", IN_DISPENSER),
                    List.of(ANY_WOOD, "Cobblestone gives gravel, and gravel gives Sifted Ore. So you never run out of metal.")),
            new Machine("ORE_WASHER", 4,
                    "Turns Sifted Ore into dust. This is how you get your first Slimefun metals.",
                    List.of("Put Sifted Ore in the dispenser at the top.", "Right-click the fence in the middle.",
                            "Every click gives 1 random dust and 1 Stone Chunk."),
                    List.of(EMPTY_CAULDRON, ANY_WOOD, "The 9 dusts are iron, gold, copper, tin, zinc, aluminum, magnesium, lead and silver.")),
            new Machine("SMELTERY", 1,
                    "Smelts dust into ingots and mixes metals into alloys such as steel and bronze.",
                    List.of("Light a fire under the dispenser.", ANY_SLOT, "Right-click the fence on top.", IN_DISPENSER),
                    List.of("Fire on Netherrack does not burn out by itself.",
                            "Every time you smelt, there is a 34% chance that the fire goes out. An Automatic Ignition Chamber prevents this.",
                            "For an alloy, every metal must be in the dispenser. If a metal is missing, it can smelt a different recipe.",
                            NETHER_ONLY)),
            new Machine("MAKESHIFT_SMELTERY", 1,
                    "A cheap Smeltery without items from the Nether. It only smelts dust into ingots.",
                    List.of("Light a fire under the dispenser.", ANY_SLOT, "Right-click the fence on top.", IN_DISPENSER),
                    List.of("It cannot make alloys. For steel and bronze you need the Smeltery.",
                            "The fire goes out every time, and the Automatic Ignition Chamber does not help here.")),
            new Machine("ORE_CRUSHER", 4,
                    "Crushes ore into dust. 1 Iron Ore gives 2 Iron Dust, so you get twice the metal.",
                    List.of(ANY_SLOT, "Right-click the fence.", "Smelt the dust in a Smeltery."),
                    List.of("Mine the ore with Silk Touch. Raw Iron gives only 1 dust.",
                            "16 Netherrack give 1 Sulfate. You need it for batteries.", NETHER_ONLY)),
            new Machine("COMPRESSOR", 4,
                    "Presses many items into one, for example 8 Coal into 1 Carbon.",
                    List.of(ANY_SLOT, "Right-click the fence and wait 3 seconds.", IN_DISPENSER),
                    List.of("The full amount must be in one slot. 4 Coal in one slot and 4 in another do not work.",
                            "Use normal pistons, not sticky ones.", NETHER_ONLY)),
            new Machine("ARMOR_FORGE", 4,
                    "Makes the special armor from Slimefun.",
                    List.of(SAME_PLACE, "Right-click the anvil and wait 3 seconds.", IN_DISPENSER),
                    List.of("Use a new Anvil. A damaged one does not work.", "The anvil does not wear out when you use the machine.")),
            new Machine("MAGIC_WORKBENCH", 7,
                    "Makes magic items such as staffs and the Ender Backpack.",
                    List.of(SAME_PLACE, "Right-click the Crafting Table in the middle.", IN_DISPENSER),
                    List.of("All 3 blocks are in one row on the ground.", "Do not let another dispenser touch the Crafting Table. The machine may use the wrong one.")),
            new Machine("PRESSURE_CHAMBER", 7,
                    "Presses items even harder, for example a Carbon Chunk into a Synthetic Diamond.",
                    List.of("Put the item in the dispenser at the top.", "Right-click the Cauldron at the bottom and wait 3 seconds.", IN_DISPENSER),
                    List.of(EMPTY_CAULDRON, "The slabs must be Smooth Stone Slabs and the pistons normal ones.")),
            new Machine("AUTOMATED_PANNING_MACHINE", 4,
                    "Does the same as a Gold Pan, but you do not have to place the gravel.",
                    List.of("Hold gravel in your hand.", "Right-click the trapdoor.", "The result pops out after a few seconds."),
                    List.of(EMPTY_CAULDRON, "Soul Sand and Soul Soil work too, like with the Nether Gold Pan.",
                            "Place an Output Chest next to the cauldron to collect the results.")),
            new Machine("JUICER", 4,
                    "Makes juice from fruit, for example from apples and melons.",
                    List.of(ANY_SLOT, "Right-click the fence in the middle.", IN_DISPENSER),
                    List.of(NETHER_ONLY)),
            new Machine("TABLE_SAW", 4,
                    "Gives 8 planks from 1 log. A crafting table gives only 4.",
                    List.of("Hold logs in your hand.", "Right-click the Stonecutter."),
                    List.of("1 plank gives 4 sticks.", "The slabs must be Smooth Stone Slabs.")),
            new Machine("OUTPUT_CHEST", -1,
                    "Collects the results of the basic machines, so the dispenser does not fill up.",
                    List.of("Craft it in the Enhanced Crafting Table and place it like a normal chest.",
                            "It must touch the dispenser of the machine, on a side or on top."),
                    List.of("Below the dispenser it does not work.", "A normal chest does not work.")),
            new Machine("IGNITION_CHAMBER", -1,
                    "Keeps the fire of a Smeltery burning.",
                    List.of("Place it in front of or behind the dispenser of the Smeltery.", "Fill it with Flint and Steel."),
                    List.of("It uses Flint and Steel only when the fire would go out.", "It does not work with the Makeshift Smeltery.")));

    private static final Map<String, Machine> BY_KEY = MACHINES.stream().collect(Collectors.toMap(Machine::key, Function.identity()));

    /** Bloknya sama dengan networks_wiki.json: unsur pertama jenisnya. */
    private static final Map<String, List<List<String>>> PAGES = Map.of(
            "start", List.of(
                    List.of("section", "What is Slimefun?"),
                    List.of("text", "Slimefun is a plugin on this server. It adds hundreds of new items: machines, tools, armor, magic and electricity. Everybody can use it, also without this mod."),
                    List.of("text", "The new items look like Minecraft items, but they have their own names and recipes. You cannot make most of them in a normal crafting table."),
                    List.of("section", "The 5 things to know"),
                    List.of("step", "1", "minecraft:enchanted_book", "Open the guide", "Right-click the Slimefun Guide, or type /sf guide in chat. All items and recipes are in there."),
                    List.of("step", "2", "minecraft:experience_bottle", "Unlock the item", "A locked item costs XP levels. Click it in the guide to unlock it. You pay only once."),
                    List.of("step", "3", "ENHANCED_CRAFTING_TABLE", "Look at the machine", "Every recipe shows which machine makes the item. Most of the time it is the Enhanced Crafting Table."),
                    List.of("step", "4", "minecraft:dispenser", "Items go in the dispenser", "Open the dispenser of the machine and put the items in. Do not use the crafting window."),
                    List.of("step", "5", "minecraft:crafting_table", "Right-click to craft", "Close the dispenser and right-click the block above it. The result is in the dispenser."),
                    List.of("section", "What to do first"),
                    List.of("step", "1", "ENHANCED_CRAFTING_TABLE", "Build an Enhanced Crafting Table", "Place a dispenser and put a crafting table on top. That is all."),
                    List.of("step", "2", "GRIND_STONE", "Build a Grind Stone", "Turn cobblestone into gravel. You need a lot of gravel."),
                    List.of("step", "3", "GOLD_PAN", "Make a Gold Pan", "Right-click gravel on the ground with it to find Sifted Ore."),
                    List.of("step", "4", "ORE_WASHER", "Build an Ore Washer", "Turn Sifted Ore into dust of 9 different metals."),
                    List.of("step", "5", "SMELTERY", "Build a Smeltery", "Smelt the dust into ingots. No Nether Bricks yet? Start with the Makeshift Smeltery."),
                    List.of("step", "6", "COMPRESSOR", "Build a Compressor", "Press 8 Coal into Carbon. With Iron Dust and an Iron Ingot, the Smeltery makes steel from it."),
                    List.of("step", "7", "ORE_CRUSHER", "Build an Ore Crusher", "From now on, every ore gives twice the metal."),
                    List.of("step", "8", "COPPER_WIRE", "Go electric", "With Copper Wire you make an Electric Motor and a Heating Coil. Then you build a generator and machines that work by themselves."),
                    List.of("note", "Save your XP levels for these machines first. Weapons, armor and magic can wait."),
                    List.of("section", "How this mod helps"),
                    List.of("fact", "R", "Point at an item and press R to see its recipe."),
                    List.of("fact", "U", "Press U to see what you can make with it."),
                    List.of("fact", "Planner", "Shows all the materials you need, down to the basic ones.")),
            "help", List.of(
                    List.of("section", "The machine does nothing"),
                    List.of("fact", "Crafting opens", "The normal crafting window opens, so Slimefun does not see a machine. Compare the blocks with the picture in the Machines tab."),
                    List.of("fact", "Dispenser opens", "You clicked the dispenser. Click the block with the green frame in the Machines tab."),
                    List.of("fact", "No reaction", "The place may be protected by another player, or Slimefun is turned off in this world."),
                    List.of("section", "What the messages mean"),
                    List.of("fact", "Constructed", "\"You have successfully constructed this Multiblock\": good news! The machine works, but the dispenser is empty."),
                    List.of("fact", "Recipe", "\"I could not recognize this Recipe\": an item is missing, extra, or in the wrong slot."),
                    List.of("fact", "Item", "\"I could not recognize the Item\": this machine cannot use it, or you do not have enough in one slot."),
                    List.of("fact", "Too full", "\"My inventory is too full\": take items out of the dispenser, or use an Output Chest."),
                    List.of("fact", "Not enough XP", "You need more XP levels to unlock the item in the guide."),
                    List.of("section", "Building tips"),
                    List.of("text", "The picture shows the machine from the front, standing on the ground. You may turn the whole machine in any direction."),
                    List.of("text", "Hold Shift when you place a block on a dispenser, crafting table or stonecutter. Without Shift, it just opens."),
                    List.of("text", "The guide writes \"facing up\" or \"facing down\" at some dispensers. Look straight down while placing it to make it face up, and look up to make it face down."),
                    List.of("text", "Slimefun does not check this direction, only which block is where. So if your machine does not work, look for another mistake first."),
                    List.of("text", "Wooden fences and trapdoors may be of any wood. All other blocks must be exactly the block in the picture."),
                    List.of("text", "Keep redstone away from the dispenser. A signal makes it throw your items out."),
                    List.of("note", "The normal recipe book cannot fill these machines. You put the items in by hand.")));

    private SlimefunWiki() {
    }

    public static List<Machine> machines() {
        return MACHINES;
    }

    /** Mesin dengan kunci itu, null kalau tidak dibahas. */
    public static Machine machine(String key) {
        return key == null ? null : BY_KEY.get(key);
    }

    /** Halaman "start" atau "help". */
    public static List<List<String>> page(String name) {
        return PAGES.get(name);
    }

    /** Resep berisi susunan blok mesin itu, null kalau bukan multiblock. */
    public static RecipeDef layout(List<RecipeDef> recipes) {
        return recipes.stream().filter(r -> "MULTIBLOCK".equals(r.recipeType())).findFirst().orElse(null);
    }
}
