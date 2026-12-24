package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.NetworksWiki.Family;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * [ponder] Naskah semua adegan Networks; adegan Slimefun dasar ada di {@link SlimefunScenes}. Isinya mengikuti kode Networks yang dipakai server (lihat networks_wiki.json);
 * kalau cara kerja mesinnya berubah, ubah keduanya. Kalimatnya Inggris sederhana, terjemahannya di wiki_id.json.
 */
public final class PonderScenes {
    private static final String CONTROLLER = "NTW_CONTROLLER";
    private static final String BRIDGE = "NTW_BRIDGE";
    private static final String MONITOR = "NTW_MONITOR";
    private static final String GRID = "NTW_GRID";
    private static final String CELL = "NTW_CELL";
    private static final String QUANTUM = "NTW_QUANTUM_STORAGE_1";
    private static final String DRAWER = "NTW_EXPANSION_CARGO_STORAGE_UNIT_1";
    private static final String DRIVE = "NTW_EXPANSION_CELL_DRIVE";
    private static final String DISK = "NTW_EXPANSION_CELL_1";
    private static final String GREEDY = "NTW_GREEDY_BLOCK";
    private static final String CAPACITOR = "NTW_CAPACITOR_1";
    private static final String GRINDER = "ELECTRIC_ORE_GRINDER";
    private static final String GRINDER_BLOCK = GRINDER + "[facing=south]";
    private static final String FABRICATOR = "FOOD_FABRICATOR";
    private static final String ORE = "minecraft:iron_ore";
    private static final String DUST = "IRON_DUST";
    private static final String CAN = "TIN_CAN";
    private static final String TIN = "TIN_INGOT";
    private static final String WHEAT = "minecraft:wheat";
    private static final String FOOD = "WHEAT_ORGANIC_FOOD";
    private static final String STONE = "minecraft:cobblestone";
    private static final String DIAMOND = "minecraft:diamond";
    private static final String CARD = "NTW_EXPANSION_ASSEMBLY_CARD";
    private static final String MACHINE_CARD = "NTW_EXPANSION_MACHINE_CARD";

    private static final List<PonderScene> NETWORKS = List.of(first(), storage(), cells(), input(), machine(), line(), modes(),
            power(), assembly(), machineAssembly(), order());
    private static final Map<String, PonderScene> BY_FAMILY = new HashMap<>();

    static {
        link("first", "Network Controller", "Network Bridge", "Network Grid", "Network Crafting Grid", "Advanced Grids", "Network Cell");
        link("storage", "Network Monitor", "Quantum Storage", "Network Drawer");
        link("cells", "Storage Cell", "Cell Drive");
        link("input", "Network Importer", "Network Grabber");
        link("machine", "Network Pusher");
        link("line", "Line Transfer");
        link("modes", "Transmitter");
        link("power", "Network Capacitor", "Network Power Display");
        link("assembly", "Assembly Drive", "Assembly Card", "Assembly Workshop", "Assembly Monitor");
        link("machine_assembly", "Machine Assembly Drive", "Machine Card", "Machine Card Workshop");
        link("order", "Greedy Block");
    }

    private PonderScenes() {
    }

    private static void link(String scene, String... families) {
        for (String f : families) {
            BY_FAMILY.put(f, NETWORKS.stream().filter(s -> s.id().equals(scene)).findFirst().orElseThrow());
        }
    }

    public static List<PonderScene> all() {
        List<PonderScene> all = new java.util.ArrayList<>(NETWORKS);
        all.addAll(SlimefunScenes.ALL);
        return all;
    }

    public static List<PonderScene> networks() {
        return NETWORKS;
    }

    public static List<PonderScene> slimefun() {
        return SlimefunScenes.ALL;
    }

    /** Adegan dari wiki yang sama, untuk daftar dan tombol adegan berikutnya. */
    public static List<PonderScene> group(PonderScene scene) {
        return NETWORKS.contains(scene) ? NETWORKS : SlimefunScenes.ALL;
    }

    /** Judul keluarga wiki yang punya adegan. */
    public static Map<String, PonderScene> byFamily() {
        return BY_FAMILY;
    }

    /** Adegan yang menjelaskan item itu, null kalau tidak ada. */
    public static PonderScene forItem(String key) {
        Family f = NetworksWiki.get().familyOf(key);
        return f == null ? SlimefunScenes.forItem(key) : BY_FAMILY.get(f.title());
    }

    /** {@code filled} slot pertama berisi {@code item}, sisanya kosong. */
    private static String[] slots(int size, String... filled) {
        List<String> out = new ArrayList<>(Arrays.asList(filled));
        while (out.size() < size) {
            out.add("");
        }
        return out.toArray(String[]::new);
    }

    private static PonderScene first() {
        return PonderScene.of("first", CONTROLLER, "Your first network", "The basics")
                .step("Every network starts with one Network Controller.")
                .place(CONTROLLER, 0, 0, 0).tag(0, 0, 0)
                .step("Network Bridges make the network longer, like a cable.")
                .place(BRIDGE, 1, 0, 0).place(BRIDGE, 2, 0, 0).place(BRIDGE, 3, 0, 0).tag(2, 0, 0)
                .step("Use only 1 controller per network. A second one that touches the network pops off as an item.")
                .place(CONTROLLER, 2, 1, 0).pause(8).bad(2, 1, 0).pause(34).take(2, 1, 0)
                .step("Blocks connect when their sides touch. Corner to corner does not work.")
                .place(CELL, 4, 0, 1).pause(8).bad(4, 0, 1).pause(50).take(4, 0, 1)
                .pause(6).place(CELL, 4, 0, 0).pause(8).good(4, 0, 0)
                .step("The Network Cell is a chest for the network. Now there is room for items.")
                .tag(4, 0, 0)
                .step("A Network Grid shows every item in the network. Right-click it to open it.")
                .place(GRID, 2, 0, 1).pause(6).tag(2, 0, 1).pause(20).click(2, 0, 1, "Open")
                .step("Put items in the grid and the network stores them for you.")
                .flow(DIAMOND, 2, 0, 1, 2, 0, 0, 3, 0, 0, 4, 0, 0)
                .step("Items move at once in the game. Here they move slowly so you can see the way.")
                .step("If one bridge is missing, everything behind it is cut off. The grid cannot see the cell now.")
                .stop().take(3, 0, 0).pause(8).bad(4, 0, 0)
                .step("Put the bridge back and it works again. Nothing in the cell is lost.")
                .place(BRIDGE, 3, 0, 0).pause(8).good(4, 0, 0).flow(DIAMOND, 4, 0, 0, 3, 0, 0, 2, 0, 0, 2, 0, 1)
                .end();
    }

    private static PonderScene storage() {
        return PonderScene.of("storage", MONITOR, "Big storage", "Monitor and Quantum")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0).ready(GRID, 1, 0, 1)
                .step("Quantum Storage holds a huge amount of one item.")
                .place(QUANTUM, 4, 0, 0).tag(4, 0, 0)
                .step("But the network cannot see it like this, even when it touches a bridge.")
                .bad(4, 0, 0)
                .step("Put a Network Monitor between them.")
                .take(4, 0, 0).pause(6).place(MONITOR, 4, 0, 0).place(QUANTUM, 5, 0, 0).pause(4).tag(4, 0, 0)
                .step("A new monitor points nowhere. Right-click it and click the side where the storage is.")
                .click(4, 0, 0, "Choose the side").pause(40).arrow(4, 0, 0, 5, 0, 0).pause(10).good(5, 0, 0)
                .step("Tell the storage which item it is for. Open it, hold the item on your cursor and click the set button. This only works while it is empty.")
                .click(5, 0, 0, "Set the item").pause(30).slots(5, 0, 0, "Quantum Storage", 1, STONE)
                .step("Now that item goes there by itself.")
                .good(5, 0, 0).flow(STONE, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0, 5, 0, 0)
                .step("A Network Drawer holds many kinds of items, with a limit for each kind. It needs a monitor too.")
                .stop().place(MONITOR, 2, 1, 0).place(DRAWER + "[facing=south]", 2, 2, 0).pause(4).tag(2, 2, 0)
                .pause(20).arrow(2, 1, 0, 2, 2, 0)
                .step("Every storage needs its own monitor, because a monitor points at only one side.")
                .focus(4, 0, 0).focus(2, 1, 0)
                .end();
    }

    private static PonderScene cells() {
        return PonderScene.of("cells", DRIVE, "Storage Cells", "Cell Drive")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(GRID, 1, 0, 1)
                .step("A Cell Drive joins up to 9 Storage Cells to the network. It does not need a monitor.")
                .place(DRIVE + "[facing=south]", 3, 0, 0).tag(3, 0, 0)
                .step("Right-click the drive and put your cells inside.")
                .click(3, 0, 0, "Open").pause(36).slots(3, 0, 0, "Cell Drive", 9, slots(9, DISK, DISK, DISK))
                .step("A new cell holds only 1 kind of item. Right-click the cell and add empty Quantum Storage of the same size.")
                .slots(3, 0, 0, "Storage Cell", 2, DISK, "NTW_QUANTUM_STORAGE_0*4")
                .step("Each one adds room for 1 more kind, up to 64 kinds in one cell.")
                .focus(3, 0, 0)
                .step("After that, items go in and out like with any other storage.")
                .flow(DIAMOND, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0).pause(9).flow(DUST, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0)
                .step("Only you and the players you allow can open or break the drive.")
                .good(3, 0, 0)
                .end();
    }

    private static PonderScene input() {
        return PonderScene.of("input", "NTW_IMPORT", "Putting items in", "Importer, Grabber")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0).ready(CELL, 4, 0, 0)
                .step("A Network Importer sends everything you put inside into the network.")
                .place("NTW_IMPORT", 1, 0, 1).tag(1, 0, 1)
                .step("Fill it by hand, with cargo, or with a machine that puts its results there.")
                .hand(STONE, 1, 1, 2, 1, 0, 1).pause(4).flow(STONE, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0)
                .step("Most machines keep their results inside. A Network Grabber takes them out.")
                .stop().place(GRINDER_BLOCK, 3, 0, 2).place("NTW_GRABBER", 3, 0, 1).tag(3, 0, 1)
                .step("A new grabber points nowhere. Right-click it and click the side of the machine.")
                .click(3, 0, 1, "Choose the side").pause(36).arrow(3, 0, 1, 3, 0, 2)
                .step("Now the results go to your storage. It takes 1 slot at a time, about twice per second.")
                .good(3, 0, 1).flow(DUST, 3, 0, 2, 3, 0, 1, 3, 0, 0, 4, 0, 0)
                .step("Do items stay in the machine or the importer? Then the network has no room for them. Add more storage.")
                .stop().bad(4, 0, 0)
                .end();
    }

    private static PonderScene machine() {
        return PonderScene.of("machine", "NTW_PUSHER", "Feeding a machine", "Pusher, Transmitter")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0).ready(CELL, 4, 0, 0)
                .step("Here is an Electric Ore Grinder. We want the network to give it ore and take the dust back.")
                .place(GRINDER_BLOCK, 2, 0, 2).tag(2, 0, 2)
                .step("A Network Pusher puts items from the network into a machine.")
                .place("NTW_PUSHER", 2, 0, 1).tag(2, 0, 1)
                .step("Right-click it and click the side of the machine.")
                .click(2, 0, 1, "Choose the side").pause(30).arrow(2, 0, 1, 2, 0, 2)
                .step("Put the item to send in the template slot. Without it, nothing is sent.")
                .slots(2, 0, 1, "Template slots", 1, ORE)
                .step("The pusher keeps the machine filled, up to a stack.")
                .good(2, 0, 1).flow(ORE, 4, 0, 0, 3, 0, 0, 2, 0, 0, 2, 0, 1, 2, 0, 2)
                .step("Take the dust out with a Network Grabber on another side. It must also touch the network.")
                .place(BRIDGE, 3, 0, 1).place("NTW_GRABBER", 3, 0, 2).tag(3, 0, 2).pause(24).arrow(3, 0, 2, 2, 0, 2)
                .flow(DUST, 2, 0, 2, 3, 0, 2, 3, 0, 1, 3, 0, 0, 4, 0, 0)
                .step("A Transmitter without [Push] or [Grab] in its name does both jobs in one block.")
                .stop().take(3, 0, 2).take(3, 0, 1).take(2, 0, 1).pause(8).place("NTW_EXPANSION_TRANSFER", 2, 0, 1).tag(2, 0, 1)
                .pause(20).arrow(2, 0, 1, 2, 0, 2).flow(ORE, 4, 0, 0, 3, 0, 0, 2, 0, 0, 2, 0, 1, 2, 0, 2)
                .pause(9).flow(DUST, 2, 0, 2, 2, 0, 1, 2, 0, 0, 3, 0, 0, 4, 0, 0)
                .step("Grabbing needs no template. Only the items to send go in the template slots.")
                .slots(2, 0, 1, "Template slots", 3, slots(3, ORE))
                .end();
    }

    private static PonderScene line() {
        String line = "NTW_EXPANSION_LINE_TRANSFER_PUSHER";
        return PonderScene.of("line", line, "A row of machines", "Line Transfer")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(CELL, 1, 1, 0)
                .step("Many machines that do the same work? Place them in a straight row.")
                .place(GRINDER_BLOCK, 3, 0, 0).place(GRINDER_BLOCK, 4, 0, 0).place(GRINDER_BLOCK, 5, 0, 0).place(GRINDER_BLOCK, 6, 0, 0)
                .step("Then put one Line Transfer at the start of the row, next to the network.")
                .place(line + "[facing=west]", 2, 0, 0).tag(2, 0, 0)
                .step("Right-click it, click the direction of the row, and put the item to send in the template slots.")
                .click(2, 0, 0, "Choose the side").pause(40).slots(2, 0, 0, "Template slots", 3, slots(3, ORE)).arrow(2, 0, 0, 6, 0, 0)
                .step("Now one block feeds all of them.")
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 3, 0, 0).pause(4)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 4, 1, 0, 4, 0, 0).pause(4)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 4, 1, 0, 5, 1, 0, 5, 0, 0).pause(4)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 4, 1, 0, 5, 1, 0, 6, 1, 0, 6, 0, 0)
                .step("Do not leave gaps. The row ends at the first block that is not a machine, so the last one gets nothing.")
                .stop().take(5, 0, 0).pause(8).bad(6, 0, 0)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 3, 0, 0).pause(9)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 4, 1, 0, 4, 0, 0)
                .step("One line reaches 32 blocks. Plus versions reach 64 blocks.")
                .stop().place(GRINDER_BLOCK, 5, 0, 0).pause(4).arrow(2, 0, 0, 6, 0, 0)
                .step("[Push] sends items in and [Grab] takes the results out. A Line Transfer without a tag does both.")
                .take(2, 0, 0).pause(6).place("NTW_EXPANSION_LINE_TRANSFER", 2, 0, 0).tag(2, 0, 0)
                .flow(ORE, 1, 1, 0, 1, 0, 0, 2, 0, 0, 2, 1, 0, 3, 1, 0, 4, 1, 0, 4, 0, 0).pause(9)
                .flow(DUST, 5, 0, 0, 5, 1, 0, 4, 1, 0, 3, 1, 0, 2, 1, 0, 2, 0, 0, 1, 0, 0, 1, 1, 0)
                .end();
    }

    private static PonderScene modes() {
        return PonderScene.of("modes", "NTW_EXPANSION_ADVANCED_TRANSFER", "Two ingredients", "Transfer modes")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(CELL, 1, 1, 0)
                .step("A Food Fabricator needs 2 ingredients at the same time: a Tin Can and food, for example wheat.")
                .place(FABRICATOR, 3, 0, 0).tag(3, 0, 0).pause(20).slots(3, 0, 0, "Input slots", 2, CAN, WHEAT)
                .step("With the normal mode No Limit, one item can fill both slots. The other item does not fit, and the machine is stuck.")
                .place("NTW_EXPANSION_TRANSFER", 2, 0, 0).pause(4).tag(2, 0, 0)
                .pause(20).slots(3, 0, 0, "Input slots", 2, "!" + CAN + "*64", "!" + CAN + "*64").bad(3, 0, 0)
                .step("Way 1: use an Advanced Transmitter with the mode Non-Empty Only. It only fills slots that already hold the same item.")
                .take(2, 0, 0).pause(6).place("NTW_EXPANSION_ADVANCED_TRANSFER", 2, 0, 0).tag(2, 0, 0)
                .step("Empty the machine first, then put 1 of each item in by hand.")
                .slots(3, 0, 0, "Input slots", 2, "", "").hand(CAN, 3, 1, 2, 3, 0, 0).pause(14)
                .slots(3, 0, 0, "Input slots", 2, CAN, "").hand(WHEAT, 3, 1, 2, 3, 0, 0).pause(14)
                .slots(3, 0, 0, "Input slots", 2, CAN, WHEAT)
                .step("From now on each slot is filled with its own item, and the machine keeps working.")
                .slots(3, 0, 0, "Input slots", 2, CAN + "*64", WHEAT + "*64").good(3, 0, 0)
                .flow(CAN, 1, 1, 0, 1, 0, 0, 2, 0, 0, 3, 0, 0).pause(6).flow(WHEAT, 1, 1, 0, 1, 0, 0, 2, 0, 0, 3, 0, 0).pause(6)
                .flow(FOOD, 3, 0, 0, 2, 0, 0, 1, 0, 0, 1, 1, 0)
                .step("Did a slot run empty? Then it is not filled again. Put 1 in by hand to start it again.")
                .stop().slots(3, 0, 0, "Input slots", 2, CAN + "*64", "!").bad(3, 0, 0)
                .step("Way 2: an Advanced Transmitter [Push] with the mode Strong Symmetry. Template slot 1 goes to input slot 1, and slot 2 goes to slot 2.")
                .take(2, 0, 0).pause(6).place("NTW_EXPANSION_ADVANCED_TRANSFER_PUSHER", 2, 0, 0)
                .pause(4).slots(2, 0, 0, "Template slots", 3, slots(3, CAN, WHEAT)).pause(20)
                .slots(3, 0, 0, "Input slots", 2, CAN + "*64", WHEAT + "*64").good(3, 0, 0)
                .step("This mode takes nothing out, so add a separate [Grab] for the results. You never have to fill anything by hand.")
                .place(BRIDGE, 2, 1, 0).place("NTW_EXPANSION_ADVANCED_TRANSFER_GRABBER", 3, 1, 0).tag(3, 1, 0)
                .pause(16).arrow(3, 1, 0, 3, 0, 0)
                .flow(CAN, 1, 1, 0, 1, 0, 0, 2, 0, 0, 3, 0, 0).pause(9).flow(WHEAT, 1, 1, 0, 1, 0, 0, 2, 0, 0, 3, 0, 0)
                .flow(FOOD, 3, 0, 0, 3, 1, 0, 2, 1, 0, 1, 1, 0)
                .end();
    }

    private static PonderScene power() {
        return PonderScene.of("power", CAPACITOR, "Network power", "Capacitor")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0)
                .step("Storing and moving items mostly needs no power. Crafting, writing recipes and some transfers do.")
                .focus(0, 0, 0)
                .step("A Network Capacitor holds the power for the network. Attach it like any other block.")
                .place(CAPACITOR + "[facing=south]", 3, 0, 0).tag(3, 0, 0)
                .step("It is empty at first. It charges from a normal Slimefun power network, so you also need an Energy Regulator and a generator.")
                .place("ENERGY_REGULATOR", 5, 0, 0).tag(5, 0, 0).pause(20).place("SOLAR_GENERATOR", 7, 0, 0).tag(7, 0, 0)
                .step("Power blocks do not have to touch. They connect in a straight line, up to 6 blocks away.")
                .arrow(7, 0, 0, 5, 0, 0).pause(16).arrow(5, 0, 0, 3, 0, 0).pause(10).good(3, 0, 0)
                .step("Too far away? Put an Energy Connector in between. It passes the power on.")
                .place("ENERGY_CONNECTOR", 5, 0, 2).tag(5, 0, 2).pause(16).arrow(5, 0, 0, 5, 0, 2)
                .step("One network can have many capacitors. The whole network shares their power.")
                .place(CAPACITOR + "[facing=south]", 4, 0, 0).pause(4).good(3, 0, 0).good(4, 0, 0)
                .step("Open a Network Power Display to see how much power the network has.")
                .place("NTW_POWER_DISPLAY", 1, 0, 1).tag(1, 0, 1).pause(16).click(1, 0, 1, "Open")
                .end();
    }

    private static PonderScene assembly() {
        String workshop = "NTW_EXPANSION_ASSEMBLY_WORKSHOP";
        String drive = "NTW_EXPANSION_ASSEMBLY_DRIVE";
        return PonderScene.of("assembly", drive, "Automatic crafting", "Assembly Drive")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0)
                .ready(CELL, 4, 0, 0).ready(CAPACITOR + "[facing=south]", 2, 1, 0)
                .step("First write the recipe on an Assembly Card. You do that at the Assembly Workshop.")
                .place(workshop, 1, 0, 1).tag(1, 0, 1)
                .step("Put the recipe in the 3x3 area and press the button. It uses 2,000 J and one set of ingredients.")
                .click(1, 0, 1, "Open").pause(24).slots(1, 0, 1, "3x3 area", 3, TIN, TIN, TIN, TIN, "", TIN, TIN, TIN, TIN)
                .step("Now put the card in an Assembly Drive on the same network. One drive holds 9 cards.")
                .place(drive, 3, 0, 1).tag(3, 0, 1).pause(16).hand(CARD, 1, 0, 1, 3, 0, 1).pause(16)
                .slots(3, 0, 1, "Assembly Drive", 9, slots(9, CARD))
                .step("The drive takes the ingredients from the network, crafts, and puts the result back.")
                .good(3, 0, 1).flow(TIN, 4, 0, 0, 3, 0, 0, 3, 0, 1).pause(9).flow(CAN, 3, 0, 1, 3, 0, 0, 4, 0, 0)
                .step("Left-click a line to make it faster. Right-click makes it slower or stops it.")
                .focus(3, 0, 1)
                .step("Shift + left-click changes the mode. Continuous does not stop by itself, Crafting plan makes the amount you set, and Restock keeps that amount in the network.")
                .focus(3, 0, 1)
                .step("Craftable 0 means an ingredient is missing. Add it to the network and the drive goes on.")
                .stop().bad(4, 0, 0)
                .end();
    }

    private static PonderScene machineAssembly() {
        String drive = "NTW_EXPANSION_MACHINE_ASSEMBLY_DRIVE";
        String workshop = "NTW_EXPANSION_MACHINE_CARD_WORKSHOP";
        return PonderScene.of("machine_assembly", drive, "Machines in 1 block", "Machine Assembly")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0)
                .ready(CELL, 4, 0, 0).ready(CAPACITOR + "[facing=south]", 2, 1, 0)
                .step("A Machine Assembly Drive runs electric machines inside itself. You need no pushers and no rows of machines.")
                .place(drive, 3, 0, 1).tag(3, 0, 1)
                .step("Put machines in the top row, up to 64 of the same machine in each slot.")
                .click(3, 0, 1, "Open").pause(24).slots(3, 0, 1, "Machine Assembly Drive", 4, slots(8, GRINDER + "*64"))
                .step("In the slot under the machine, put the item it should use or make.")
                .slots(3, 0, 1, "Machine Assembly Drive", 4, slots(8, GRINDER + "*64", "", "", "", ORE))
                .step("The drive gets the items and the power from the network, and puts the results back.")
                .good(3, 0, 1).flow(ORE, 4, 0, 0, 3, 0, 0, 3, 0, 1).pause(9).flow(DUST, 3, 0, 1, 3, 0, 0, 4, 0, 0)
                .step("Does the recipe have more than one ingredient? Then write a Machine Card at the Machine Card Workshop.")
                .stop().place(workshop, 1, 0, 1).tag(1, 0, 1)
                .step("Put in the machine, the ingredients and a blank card, then press the write button. You keep the machine.")
                .slots(1, 0, 1, "Machine Card Workshop", 4, FABRICATOR, CAN, WHEAT, MACHINE_CARD)
                .step("Put the card in the slot under that machine.")
                .hand(MACHINE_CARD, 1, 0, 1, 3, 0, 1).pause(16)
                .slots(3, 0, 1, "Machine Assembly Drive", 4, GRINDER + "*64", FABRICATOR + "*16", "", "", ORE, MACHINE_CARD, "", "")
                .good(3, 0, 1).flow(CAN, 4, 0, 0, 3, 0, 0, 3, 0, 1).pause(6).flow(WHEAT, 4, 0, 0, 3, 0, 0, 3, 0, 1).pause(6)
                .flow(FOOD, 3, 0, 1, 3, 0, 0, 4, 0, 0)
                .step("Empty the drive before you break it. The Clear button does that for you.")
                .focus(3, 0, 1)
                .end();
    }

    private static PonderScene order() {
        return PonderScene.of("order", GREEDY, "Where items go first", "Storage order")
                .ready(CONTROLLER, 0, 0, 0).ready(BRIDGE, 1, 0, 0).ready(BRIDGE, 2, 0, 0).ready(BRIDGE, 3, 0, 0).ready(BRIDGE, 4, 0, 0)
                .ready(BRIDGE, 5, 0, 0).ready(GRID, 1, 0, 1).ready(GREEDY, 2, 1, 0).ready(MONITOR, 3, 1, 0).ready(QUANTUM, 3, 2, 0)
                .ready(MONITOR, 4, 1, 0).ready(DRAWER + "[facing=south]", 4, 2, 0).ready(DRIVE + "[facing=south]", 5, 1, 0).ready(CELL, 6, 0, 0)
                .step("One network can have every kind of storage. New items look for a place in a fixed order.")
                .focus(2, 1, 0).focus(3, 2, 0).focus(4, 2, 0).focus(5, 1, 0).focus(6, 0, 0)
                .step("First comes a Greedy Block that is set to the item. When it is full, no more of that item enters the network at all.")
                .tag(2, 1, 0, "1").flow(STONE, 1, 0, 1, 1, 0, 0, 2, 0, 0, 2, 1, 0)
                .step("Second: Quantum Storage that is set to the item.")
                .stop().tag(3, 2, 0, "2").flow(DUST, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 3, 1, 0, 3, 2, 0)
                .step("Third: Network Drawers.")
                .stop().tag(4, 2, 0, "3").flow(TIN, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0, 4, 1, 0, 4, 2, 0)
                .step("Then the Storage Cells in your Cell Drives.")
                .stop().tag(5, 1, 0, "4").flow(DIAMOND, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0, 5, 0, 0, 5, 1, 0)
                .step("Network Cells are last. They get only what fits nowhere else.")
                .stop().tag(6, 0, 0, "5").flow(WHEAT, 1, 0, 1, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0, 5, 0, 0, 6, 0, 0)
                .step("So give Quantum Storage to the items you have the most of, and let drawers and cells hold the rest.")
                .stop().good(3, 2, 0)
                .end();
    }
}
