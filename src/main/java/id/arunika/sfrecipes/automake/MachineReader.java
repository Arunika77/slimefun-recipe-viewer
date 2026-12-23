package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.data.MachineMemory;
import id.arunika.sfrecipes.data.MachineMemory.Cell;
import id.arunika.sfrecipes.data.MachineMemory.Entry;
import id.arunika.sfrecipes.data.MachineMemory.Kind;
import id.arunika.sfrecipes.data.TrackedChestState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** [isi-mesin] Membaca mesin yang sedang dibuka pemain (atau {@link MachineScanner}) ke {@link MachineMemory}. */
public final class MachineReader {
    /** Slot status Magic Fishing baru benar sesudah satu tick Slimefun dengan menu terbuka. */
    private static final int STATUS_TICKS = 25;
    private static final int CLEAN_EVERY = 20;
    private static final int CLEAN_RANGE = 48;

    private static int menuId = -1;
    private static BlockPos pos;
    private static Kind kind;
    private static int openTicks;
    private static String firstStatus;
    private static Entry current;

    private static Level level;
    /** Mesin yang bloknya sudah pernah terlihat cocok di dunia ini; kalau lalu berubah berarti dibongkar. */
    private static final Set<Entry> present = new HashSet<>();
    private static int cleanIn;

    private MachineReader() {
    }

    /** Catatan dari menu yang sedang terbuka, null kalau belum terbaca atau bukan mesin yang dicatat. */
    static Entry current() {
        return current;
    }

    public static void tick(Minecraft client) {
        if (level != client.level) {
            level = client.level;
            present.clear();
        }
        AbstractContainerMenu menu = client.player.containerMenu;
        boolean open = client.gui.screen() instanceof AbstractContainerScreen<?> && menu != client.player.inventoryMenu;
        if (!open) {
            if (menuId != -1) {
                menuId = -1;
                kind = null;
                current = null;
                SlimefunRecipeViewerClient.MACHINES.save();
            }
            if (--cleanIn <= 0) {
                cleanIn = CLEAN_EVERY;
                forgetBroken(client);
            }
            return;
        }
        if (menu.containerId != menuId) {
            menuId = menu.containerId;
            openTicks = 0;
            firstStatus = null;
            current = null;
            kind = Kind.fromTitle(client.gui.screen().getTitle().getString());
            pos = kind == null ? null : AutoMakeStations.recentClick(client);
            if (pos == null || menu.slots.size() != kind.size + 36) {
                kind = null;
            }
        }
        if (kind != null) {
            openTicks++;
            read(client, menu);
        }
    }

    private static void read(Minecraft client, AbstractContainerMenu menu) {
        // halaman Guide mesin ini bisa berjudul sama, tetapi tidak punya bingkai kaca dan slotnya
        if (!blockId(menu.getSlot(kind.border).getItem()).endsWith("glass_pane")) {
            return;
        }
        Entry e = new Entry();
        e.serverId = TrackedChestState.resolveServerId(client);
        e.dimension = client.level.dimension().identifier().toString();
        e.x = pos.getX();
        e.y = pos.getY();
        e.z = pos.getZ();
        e.kind = kind;
        e.title = client.gui.screen().getTitle().getString();
        e.block = blockAt(client, pos);
        for (int slot : kind.subjects) {
            e.subjects.add(cell(menu, slot));
        }
        if (kind.supply >= 0) {
            e.supply = cell(menu, kind.supply);
        }
        if (kind.status >= 0) {
            String status = menu.getSlot(kind.status).getItem().getHoverName().getString();
            if (firstStatus == null) {
                firstStatus = status;
            }
            if (!kind.lateStatus || openTicks >= STATUS_TICKS || !status.equals(firstStatus)) {
                e.trouble = MachineMemory.troubleFrom(status);
            }
        }
        e.outputFull = true;
        for (int slot : kind.outputs) {
            ItemStack st = menu.getSlot(slot).getItem();
            e.outputFull &= !st.isEmpty() && st.getCount() >= st.getMaxStackSize();
        }
        e.seenMs = System.currentTimeMillis();
        SlimefunRecipeViewerClient.MACHINES.put(e);
        current = e;
    }

    private static Cell cell(AbstractContainerMenu menu, int slot) {
        ItemStack st = menu.getSlot(slot).getItem();
        if (st.isEmpty()) {
            return null;
        }
        String key = SlimefunRecipeViewerClient.STACK_FACTORY.identifyStack(st);
        return new Cell(key, st.getHoverName().getString(), st.getCount());
    }

    private static String blockId(ItemStack st) {
        return BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
    }

    public static String blockAt(Minecraft client, BlockPos at) {
        return BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(at).getBlock()).toString();
    }

    /** Mesin yang tercatat dan bloknya memang masih ada di dekat pemain. */
    public static List<Entry> visible(Minecraft client, double range) {
        List<Entry> out = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Entry e : here(client)) {
            if (client.player.distanceToSqr(e.x + 0.5, e.y + 0.5, e.z + 0.5) <= range * range
                    && client.level.isLoaded(at.set(e.x, e.y, e.z)) && blockAt(client, at).equals(e.block)) {
                out.add(e);
            }
        }
        return out;
    }

    public static java.util.Collection<Entry> here(Minecraft client) {
        return SlimefunRecipeViewerClient.MACHINES.in(TrackedChestState.resolveServerId(client),
                client.level.dimension().identifier().toString());
    }

    /**
     * Mesin yang dibongkar dilupakan, tetapi hanya kalau bloknya sempat terlihat cocok dulu. Server dengan beberapa dunia
     * di balik satu alamat bisa memakai nama dimensi yang sama, dan catatan dunia lain jangan ikut terhapus.
     */
    private static void forgetBroken(Minecraft client) {
        List<Entry> gone = new ArrayList<>();
        for (Entry e : here(client)) {
            BlockPos at = new BlockPos(e.x, e.y, e.z);
            if (client.player.distanceToSqr(e.x, e.y, e.z) > CLEAN_RANGE * CLEAN_RANGE || !client.level.isLoaded(at)) {
                present.remove(e); // chunk yang dimuat ulang harus terlihat cocok lagi
            } else if (blockAt(client, at).equals(e.block)) {
                present.add(e);
            } else if (present.remove(e)) {
                gone.add(e);
            }
        }
        if (!gone.isEmpty()) {
            gone.forEach(SlimefunRecipeViewerClient.MACHINES::remove);
            SlimefunRecipeViewerClient.MACHINES.save();
        }
    }
}
