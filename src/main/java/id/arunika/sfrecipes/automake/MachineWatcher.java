package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.ConfiguratorLog;
import id.arunika.sfrecipes.data.ConfiguratorLog.Line;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.SlimefunData.SlimefunItemDef;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * [pantau-mesin] Memperbarui catatan mesin tanpa membuka menunya: mesin yang baru ditaruh pasti kosong, dan Input
 * Configurator (SlimeFrame) melaporkan lewat chat barang apa saja yang masuk ke mesin yang diklik.
 */
public final class MachineWatcher {
    private static final String CONFIGURATOR = "WF_INPUT_CONFIGURATOR";
    private static final String CONFIGURED_FOR = "wf_input_config_machine_id";
    /** Server yang menolak penempatan sudah mengembalikan bloknya dalam waktu ini. */
    private static final int PLACED_TICKS = 15;
    /** Semua pesan satu klik datang bersamaan; jeda ini juga memberi waktu isi inventori ikut diperbarui. */
    private static final int QUIET_TICKS = 3;
    private static final int CLICK_TIMEOUT = 60;

    private record Placed(BlockPos pos, String block, Kind kind, String title, long at, long ms) {
    }

    private record Click(BlockPos pos, String block, String machine, long at) {
    }

    private record Held(String key, int count) {
    }

    private static final List<Placed> placed = new ArrayList<>();
    private static final Deque<Click> clicks = new ArrayDeque<>();
    private static final List<Line> lines = new ArrayList<>();
    /** Isi inventori sebelum mesin diisi, untuk tahu ID barang dan berapa yang terpakai. */
    private static Map<String, Held> before = Map.of();
    private static Level level;
    private static long now;
    private static long lastLine;

    private MachineWatcher() {
    }

    public static void onUse(Player player, Level world, InteractionHand hand, BlockHitResult hit) {
        Minecraft client = Minecraft.getInstance();
        if (world == null || !world.isClientSide() || hit == null || player != client.player || world != client.level) {
            return;
        }
        ItemStack st = player.getItemInHand(hand);
        String key = SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(st);
        if (key == null || key.startsWith("minecraft:")) {
            return;
        }
        if (key.equals(CONFIGURATOR)) {
            BlockPos at = hit.getBlockPos().immutable();
            if (clicks.isEmpty()) {
                before = inventory(player);
            }
            clicks.add(new Click(at, MachineReader.blockAt(client, at), configuredFor(st), now));
        } else if (st.getItem() instanceof BlockItem item && kindOf(key) != null) {
            BlockPos at = world.getBlockState(hit.getBlockPos()).canBeReplaced() ? hit.getBlockPos().immutable()
                    : hit.getBlockPos().relative(hit.getDirection());
            String block = BuiltInRegistries.BLOCK.getKey(item.getBlock()).toString();
            if (!block.equals(MachineReader.blockAt(client, at))) {
                placed.removeIf(p -> p.pos.equals(at));
                placed.add(new Placed(at, block, kindOf(key), nameOf(key), now, System.currentTimeMillis()));
            }
        }
    }

    public static void onMessage(Component message) {
        if (clicks.isEmpty()) {
            return;
        }
        Line line = ConfiguratorLog.parse(message.getString());
        if (line == null) {
            return;
        }
        if (line.type() == ConfiguratorLog.Type.OTHER) {
            settle(Minecraft.getInstance());
            clicks.poll(); // klik ini menyalin atau ditolak, isinya tidak berubah
        } else {
            lines.add(line);
            lastLine = now;
        }
    }

    public static void tick(Minecraft client) {
        if (level != client.level) {
            level = client.level;
            placed.clear();
            clicks.clear();
            lines.clear();
        }
        now++;
        for (Iterator<Placed> it = placed.iterator(); it.hasNext(); ) {
            Placed p = it.next();
            if (now - p.at >= PLACED_TICKS) {
                it.remove();
                Entry old = entry(client, p.pos);
                // menu yang sudah sempat dibuka lebih tahu isinya
                if (p.block.equals(MachineReader.blockAt(client, p.pos)) && (old == null || old.seenMs < p.ms)) {
                    save(client, p.pos, p.kind, p.title, Arrays.asList(new Cell[p.kind.subjects.length]), null, false, "Placed");
                }
            }
        }
        if (!lines.isEmpty() && now - lastLine >= QUIET_TICKS) {
            settle(client);
        }
        while (lines.isEmpty() && !clicks.isEmpty() && now - clicks.peek().at > CLICK_TIMEOUT) {
            clicks.poll();
        }
    }

    /** Membagi pesan yang terkumpul ke mesin yang diklik, menurut urutan kliknya. */
    private static void settle(Minecraft client) {
        if (lines.isEmpty()) {
            return;
        }
        Click first = clicks.peek();
        Kind kind = first == null ? null : kindOf(first.machine);
        Map<String, Held> after = inventory(client.player);
        if (kind != null) {
            for (List<Line> part : ConfiguratorLog.split(lines, kind, clicks.size())) {
                Click c = clicks.poll();
                SlimefunItemDef def = c == null || c.machine == null ? null : SlimefunRecipeViewerClient.INDEX.getItem(c.machine);
                if (def == null || !c.machine.equals(first.machine) || !c.block.equals(def.base())
                        || !c.block.equals(MachineReader.blockAt(client, c.pos))) {
                    continue;
                }
                Entry old = entry(client, c.pos);
                ConfiguratorLog.Result r = ConfiguratorLog.fill(kind, part, name -> cell(name, after), old == null ? null : old.supply);
                save(client, c.pos, kind, def.name(), r.subjects(), r.supply(),
                        old != null && old.outputFull, "Filled");
            }
        } else {
            clicks.poll(); // mesin yang tidak dicatat
        }
        lines.clear();
        before = after;
    }

    private static Cell cell(String name, Map<String, Held> after) {
        Held had = before.get(name);
        long same = lines.stream().filter(l -> name.equals(l.item())).count();
        int used = had == null ? 0 : had.count - (after.containsKey(name) ? after.get(name).count : 0);
        // jumlahnya hanya dicatat kalau terbaca pasti dari inventori; 0 berarti tidak diketahui
        return new Cell(had == null ? null : had.key, name, used > 0 && used % same == 0 ? (int) (used / same) : 0);
    }

    private static void save(Minecraft client, BlockPos at, Kind kind, String title, List<Cell> subjects, Cell supply,
                             boolean outputFull, String how) {
        Entry e = new Entry();
        e.serverId = TrackedChestState.resolveServerId(client);
        e.dimension = client.level.dimension().identifier().toString();
        e.x = at.getX();
        e.y = at.getY();
        e.z = at.getZ();
        e.kind = kind;
        e.title = title;
        e.block = MachineReader.blockAt(client, at);
        e.subjects = new ArrayList<>(subjects);
        e.supply = supply;
        e.outputFull = outputFull;
        e.how = how;
        e.seenMs = System.currentTimeMillis();
        SlimefunRecipeViewerClient.MACHINES.put(e);
        SlimefunRecipeViewerClient.MACHINES.save();
    }

    private static Entry entry(Minecraft client, BlockPos at) {
        return SlimefunRecipeViewerClient.MACHINES.get(TrackedChestState.resolveServerId(client),
                client.level.dimension().identifier().toString(), at.getX(), at.getY(), at.getZ());
    }

    private static Map<String, Held> inventory(Player player) {
        Map<String, Held> out = new HashMap<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (!st.isEmpty()) {
                out.merge(ConfiguratorLog.plain(st.getHoverName().getString()),
                        new Held(SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(st), st.getCount()),
                        (a, b) -> new Held(a.key, a.count + b.count));
            }
        }
        return out;
    }

    /** ID mesin yang tersimpan di Input Configurator, null kalau belum menyalin apa pun. */
    private static String configuredFor(ItemStack st) {
        CustomData cd = st.get(DataComponents.CUSTOM_DATA);
        var values = cd == null ? null : cd.copyTag().getCompound("PublicBukkitValues").orElse(null);
        if (values != null) {
            for (String k : values.keySet()) {
                if (k.endsWith(":" + CONFIGURED_FOR)) {
                    return values.getStringOr(k, null);
                }
            }
        }
        return null;
    }

    private static String nameOf(String key) {
        SlimefunItemDef def = key == null ? null : SlimefunRecipeViewerClient.INDEX.getItem(key);
        return def == null ? null : def.name();
    }

    /** Judul menu mesin sama dengan nama itemnya. */
    private static Kind kindOf(String key) {
        return Kind.fromTitle(nameOf(key));
    }
}
