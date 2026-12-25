package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.data.SlimefunNet.Kind;

import java.util.List;

/**
 * [wiki-energi-kargo] Naskah adegan Energy dan Cargo. Garis sambungannya tidak ditulis di sini: {@link SlimefunNet}
 * menghitungnya dari letak blok. Hijau dan merahnya diuji terhadap hitungan itu (SlimefunNetTest).
 */
final class PowerScenes {
    private static final String REGULATOR = "ENERGY_REGULATOR";
    private static final String CONNECTOR = "ENERGY_CONNECTOR";
    private static final String GENERATOR = "COAL_GENERATOR";
    private static final String FURNACE = "ELECTRIC_FURNACE";
    private static final String GRINDER = "ELECTRIC_ORE_GRINDER";
    private static final String MANAGER = "CARGO_MANAGER";
    private static final String NODE = "CARGO_CONNECTOR_NODE";
    private static final String IN = "CARGO_INPUT_NODE";
    private static final String OUT = "CARGO_OUTPUT_NODE";
    private static final String CHEST = "minecraft:chest";
    private static final String STONE = "minecraft:stone";
    private static final String COAL = "minecraft:coal";
    private static final String IRON = "minecraft:iron_ingot";
    private static final String RAW = "minecraft:raw_iron";
    private static final String COBBLE = "minecraft:cobblestone";
    private static final String WHITE = "minecraft:white_wool";
    private static final String BLACK = "minecraft:black_wool";

    static final List<PonderScene> ALL = List.of(energyStart(), energyRange(), energyChain(), cargoStart(), cargoRange(), cargoChannels(), cargoMachine());

    private PowerScenes() {
    }

    private static PonderScene energyStart() {
        return PonderScene.of("en_start", REGULATOR, "Energy: first power", "Generator to machine").network(Kind.ENERGY)
                .step("An electric machine needs power. A generator makes it. Here are a Coal Generator and an Electric Furnace.")
                .place(GENERATOR, 0, 0, 0).place(FURNACE, 6, 0, 0).tag(0, 0, 0).tag(6, 0, 0)
                .step("They are not connected yet. Generators and machines never connect to each other, not even side by side.")
                .bad(0, 0, 0).bad(6, 0, 0)
                .step("Place an Energy Regulator between them, in a straight line. Every network needs one.")
                .place(REGULATOR, 3, 0, 0).tag(3, 0, 0).pause(14).good(0, 0, 0).good(6, 0, 0)
                .step("Now they are connected. In the game you do not see a cable. The yellow line is only here to show it.")
                .step("Put coal in the generator. The furnace gets power and smelts without its own fuel.")
                .hand(COAL, 0, 1, 2, 0, 0, 0).pause(10).hand(RAW, 6, 1, 2, 6, 0, 0).pause(20).hand(IRON, 6, 0, 0, 6, 1, 2)
                .step("Look at the text above the regulator. Green with a plus: enough power. Red with a minus: the machines need more.")
                .focus(3, 0, 0)
                .step("Use only 1 regulator per network. With 2 of them, the text says \"Multiple Energy Regulators connected\".")
                .place(REGULATOR, 3, 0, 2).pause(6).bad(3, 0, 2)
                .end();
    }

    private static PonderScene energyRange() {
        return PonderScene.of("en_range", CONNECTOR, "Energy: 6 blocks", "How far it reaches").network(Kind.ENERGY)
                .ready(REGULATOR, 0, 0, 0)
                .step("The Energy Connector says \"Range: 6 Blocks\". It means: at most 6 blocks between the two parts. Let us count.")
                .place(CONNECTOR, 7, 0, 0).tag(7, 0, 0).pause(16).count(0, 0, 0, 7, 0, 0)
                .step("6 blocks between them, so it is connected. Right-click the connector to check: the chat shows a green check mark.")
                .count(0, 0, 0, 7, 0, 0).good(7, 0, 0).pause(20).click(7, 0, 0, "Check the connection")
                .step("Now there are 7 blocks between them. That is too far. The chat shows a red cross.")
                .take(7, 0, 0).pause(6).place(CONNECTOR, 8, 0, 0).pause(10).count(0, 0, 0, 8, 0, 0).bad(8, 0, 0)
                .step("It only works in a straight line: left, right, front, back, up and down. Diagonal does not connect.")
                .take(8, 0, 0).pause(6).place(CONNECTOR, 4, 0, 3).pause(10).bad(4, 0, 3)
                .step("Do you need to go around a corner? Place another connector exactly at the corner.")
                .place(CONNECTOR, 4, 0, 0).tag(4, 0, 0).pause(14).good(4, 0, 0).good(4, 0, 3)
                .step("Up works too. You count in the same way.")
                .place(CONNECTOR, 4, 3, 0).pause(14).count(4, 0, 0, 4, 3, 0).good(4, 3, 0)
                .step("Walls are no problem. The connection goes through every block.")
                .place(STONE, 2, 0, 0).place(STONE, 2, 1, 0).place(STONE, 2, 0, 1).place(STONE, 2, 0, -1).pause(10).good(4, 0, 0)
                .end();
    }

    private static PonderScene energyChain() {
        return PonderScene.of("en_chain", "SMALL_CAPACITOR", "Energy: go further", "Connectors in a row").network(Kind.ENERGY)
                .ready(REGULATOR, 0, 0, 0).ready(GENERATOR, 0, 0, 3).ready(FURNACE, 7, 0, 5)
                .step("The furnace is too far away, and it is not in a straight line with the regulator. So it has no power.")
                .tag(7, 0, 5).bad(7, 0, 5)
                .step("Place an Energy Connector. From here, you may count 6 blocks again, in every direction.")
                .place(CONNECTOR, 7, 0, 0).tag(7, 0, 0).pause(14).count(7, 0, 0, 7, 0, 5).good(7, 0, 5)
                .step("A machine does not pass the power on. This Electric Ore Grinder touches the furnace, but it gets nothing.")
                .place(GRINDER, 8, 0, 5).tag(8, 0, 5).pause(8).bad(8, 0, 5)
                .step("It needs a straight line of its own. Place a second connector next to the first one.")
                .place(CONNECTOR, 8, 0, 0).pause(14).good(8, 0, 0).good(8, 0, 5)
                .step("You can also use an Energy Capacitor here. It connects like a connector, and it stores power for later.")
                .take(8, 0, 0).pause(6).place("SMALL_CAPACITOR", 8, 0, 0).tag(8, 0, 0).pause(14).good(8, 0, 5)
                .step("So remember: only the regulator, connectors and capacitors pass the power on. Everything else is an end point.")
                .good(0, 0, 0).good(7, 0, 0).good(8, 0, 0)
                .end();
    }

    private static PonderScene cargoStart() {
        return PonderScene.of("cg_start", MANAGER, "Cargo: first items", "Chest to chest").network(Kind.CARGO)
                .step("Cargo moves items by itself. It needs no power. Let us move items from the left chest to the right chest.")
                .place(CHEST, 0, 0, 0).place(CHEST, 6, 0, 0)
                .step("Place a Cargo Manager. It is the center. Every cargo network needs exactly one.")
                .place(MANAGER, 3, 0, 0).tag(3, 0, 0)
                .step("Click the side of the left chest with a Cargo Node (Input). It takes items out of this chest.")
                .place(IN + "[wall=west]", 1, 0, 0).tag(1, 0, 0)
                .step("Click the side of the right chest with a Cargo Node (Output). It puts the items in.")
                .place(OUT + "[wall=east]", 5, 0, 0).tag(5, 0, 0)
                .step("Input means into the network, and output means out of it. That is why the input node hangs on the full chest.")
                .arrow(0, 0, 0, 1, 0, 0).arrow(5, 0, 0, 6, 0, 0)
                .step("Still nothing moves! A new input node has a whitelist, and the list is empty. So no item may pass.")
                .menu(1, 0, 0, "Whitelist", "", "", "", "", "", "", "", "", "").bad(1, 0, 0)
                .step("Put the item you want to move in the list of the input node. Now only this item goes to the other chest.")
                .menu(1, 0, 0, "Whitelist", COBBLE, "", "", "", "", "", "", "", "").pause(16)
                .good(1, 0, 0).flow(COBBLE, 0, 0, 0, 6, 0, 0)
                .step("Do you want to move everything? Click the white wool in the menu. It becomes a blacklist, and an empty one blocks nothing.")
                .stop().slots(1, 0, 0, "Blacklist", 1, BLACK)
                .flow(COBBLE, 0, 0, 0, 6, 0, 0).pause(9).flow(IRON, 0, 0, 0, 6, 0, 0)
                .end();
    }

    private static PonderScene cargoRange() {
        return PonderScene.of("cg_range", NODE, "Cargo: 5 blocks", "How far it reaches").network(Kind.CARGO)
                .ready(MANAGER, 0, 0, 0).ready(CHEST, 7, 0, 3)
                .step("Cargo reaches 5 blocks, 1 less than energy. At most 5 blocks may be between two parts.")
                .place(NODE, 6, 0, 0).tag(6, 0, 0).pause(16).count(0, 0, 0, 6, 0, 0).good(6, 0, 0)
                .step("With 6 blocks between them, it is too far. Right-click the connector to check. It says \"Connected!\" or \"Not connected!\".")
                .take(6, 0, 0).pause(6).place(NODE, 7, 0, 0).pause(10).count(0, 0, 0, 7, 0, 0).bad(7, 0, 0)
                .step("Move it 1 block closer. From the connector, you may count 5 blocks again.")
                .take(7, 0, 0).pause(6).place(NODE, 6, 0, 0).pause(14).good(6, 0, 0)
                .step("Hang the node on the chest so that it is in a straight line with the connector. Count to the node, not to the chest.")
                .place(OUT + "[wall=east]", 6, 0, 3).tag(6, 0, 3).pause(14).count(6, 0, 0, 6, 0, 3).good(6, 0, 3)
                .step("Diagonal does not connect. On this side of the chest, the node is not in line with any connector.")
                .take(6, 0, 3).pause(6).place(OUT + "[wall=west]", 8, 0, 3).pause(10).bad(8, 0, 3)
                .step("The input and output nodes do not pass the connection on. Only the manager and the connectors do.")
                .take(8, 0, 3).pause(4).place(OUT + "[wall=east]", 6, 0, 3).pause(10).good(0, 0, 0).good(6, 0, 0)
                .step("In the game, blue dots appear on every connected part. No blue dot? Then it is too far or not in line.")
                .good(6, 0, 0).good(6, 0, 3).pause(20).click(0, 0, 0, "Blue dots on or off")
                .end();
    }

    private static PonderScene cargoChannels() {
        return PonderScene.of("cg_channel", "CARGO_OUTPUT_NODE_2", "Cargo: channels", "Which item goes where").network(Kind.CARGO)
                .ready(CHEST, 0, 0, 0).ready(IN + "[wall=west]", 1, 0, 0).ready(MANAGER, 3, 0, 0)
                .ready(OUT + "[wall=east]", 5, 0, 0).ready(CHEST, 6, 0, 0).ready(OUT + "[wall=south]", 3, 0, 3).ready(CHEST, 3, 0, 4)
                .step("One input node and two output nodes. Where do the items go? That depends on the channel.")
                .tag(1, 0, 0).tag(5, 0, 0).tag(3, 0, 3)
                .step("Every node has a channel from 1 to 16. Items only go to output nodes with the same channel as the input node.")
                .tag(1, 0, 0, "Channel 1").tag(5, 0, 0, "Channel 1").tag(3, 0, 3, "Channel 2").flow(IRON, 0, 0, 0, 6, 0, 0)
                .step("Change the channel with the arrows in the menu of the node. Now the items go to the other chest.")
                .stop().tag(1, 0, 0, "Channel 2").tag(5, 0, 0, "Channel 1").tag(3, 0, 3, "Channel 2").pause(10)
                .flow(IRON, 0, 0, 0, 3, 0, 0, 3, 0, 4)
                .step("When both output nodes have the same channel, one chest may get everything until it is full.")
                .stop().tag(1, 0, 0, "Channel 1").tag(5, 0, 0, "Channel 1").tag(3, 0, 3, "Channel 1").pause(6).flow(IRON, 0, 0, 0, 6, 0, 0)
                .step("Do you want to share the items? Turn on Round-Robin Mode in the input node. Then the chests take turns.")
                .stop().focus(1, 0, 0).pause(6).flow(IRON, 0, 0, 0, 6, 0, 0).pause(9).flow(IRON, 0, 0, 0, 3, 0, 0, 3, 0, 4)
                .step("An Advanced Cargo Node (Output) has a filter of its own. With it, you can sort items into different chests.")
                .stop().take(3, 0, 3).pause(6).place("CARGO_OUTPUT_NODE_2[wall=south]", 3, 0, 3).tag(3, 0, 3)
                .step("Its whitelist also starts empty, so it takes nothing. Put the item in the list, here iron ingots.")
                .menu(3, 0, 3, "Whitelist", IRON, "", "", "", "", "", "", "", "").pause(20).flow(IRON, 0, 0, 0, 3, 0, 0, 3, 0, 4)
                .end();
    }

    private static PonderScene cargoMachine() {
        return PonderScene.of("cg_machine", FURNACE, "Cargo: feed a machine", "In and out by itself").network(Kind.CARGO)
                .ready(CHEST, 0, 0, 0).ready(FURNACE, 6, 0, 0).ready(MANAGER, 3, 0, 0)
                .step("Cargo also works with machines. This Electric Furnace will get raw iron from the chest by itself.")
                .tag(6, 0, 0)
                .step("An input node on the chest and an output node on the machine, both on channel 1.")
                .place(IN + "[wall=west]", 1, 0, 0).place(OUT + "[wall=east]", 5, 0, 0).tag(1, 0, 0, "Channel 1").tag(5, 0, 0, "Channel 1")
                .pause(16).flow(RAW, 0, 0, 0, 6, 0, 0)
                .step("The ingots must come out again. Hang an input node on another side of the machine, and set it to channel 2.")
                .place(IN + "[wall=north]", 6, 0, 1).tag(6, 0, 1, "Channel 2")
                .step("This node is not in line with the manager. So place a connector where both lines meet.")
                .place(NODE, 3, 0, 1).tag(3, 0, 1).pause(14).good(6, 0, 1)
                .step("Now a chest for the ingots, with an output node on channel 2. Done!")
                .place(CHEST, 3, 0, 4).place(OUT + "[wall=south]", 3, 0, 3).tag(3, 0, 3, "Channel 2").pause(14)
                .flow(IRON, 6, 0, 0, 6, 0, 1, 3, 0, 1, 3, 0, 4)
                .step("Use another channel for the way out. On channel 1, the ingots would try to go back into the furnace.")
                .focus(6, 0, 1)
                .step("Do not forget the lists: put raw iron in the first input node and iron ingots in the second one. And the furnace needs power.")
                .good(1, 0, 0).good(6, 0, 1)
                .end();
    }
}
