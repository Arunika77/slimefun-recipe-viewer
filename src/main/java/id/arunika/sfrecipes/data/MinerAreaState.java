package id.arunika.sfrecipes.data;

import id.arunika.sfrecipes.SlimefunRecipeViewerClient;
import id.arunika.sfrecipes.config.ViewerConfig;
import id.arunika.sfrecipes.config.ViewerConfig.MinerAreaEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks mined areas and computes optimal non-overlapping center coordinates
 * for Slimefun's Industrial Miner (7x7, radius=3) and Advanced Industrial Miner (11x11, radius=5).
 */
public final class MinerAreaState {
    public static final int ADVANCED_RADIUS = 5;
    public static final int BASIC_RADIUS = 3;

    private static final Pattern FORMATTING_CODE = Pattern.compile("(?i)[§&][0-9A-FK-ORX]");
    private static final Pattern ORES_NUMBER = Pattern.compile("(\\d+)\\s*ore", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_NUMBER = Pattern.compile("(\\d+)");

    public record MinerDetection(int x, int y, int z, int radius, String label) {
        public int diameter() {
            return radius * 2 + 1;
        }
    }

    public record NextSuggestion(
            int x,
            int y,
            int z,
            int radius,
            String directionLabel,
            int touchingEdges,
            double score
    ) {
        public int diameter() {
            return radius * 2 + 1;
        }

        public String coordsText() {
            return x + ", " + y + ", " + z;
        }
    }

    private MinerAreaState() {
    }

    /**
     * Checks whether clicking {@code pos} interacted directly with the center Blast Furnace
     * of a complete Industrial Miner or Advanced Industrial Miner multiblock.
     */
    public static MinerDetection detectActivatedMinerAt(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        if (!level.getBlockState(pos).is(Blocks.BLAST_FURNACE)) {
            return null;
        }
        return matchMinerMultiblockAtCenter(level, pos);
    }

    /**
     * Checks whether {@code pos} is the Blast Furnace center OR any adjacent block belonging
     * to a complete Industrial Miner / Advanced Industrial Miner multiblock, returning the Blast Furnace center.
     */
    public static MinerDetection detectMinerNearAim(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        MinerDetection direct = matchMinerMultiblockAtCenter(level, pos);
        if (direct != null) {
            return direct;
        }
        BlockPos below = pos.below();
        direct = matchMinerMultiblockAtCenter(level, below);
        if (direct != null) {
            return direct;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            MinerDetection side = matchMinerMultiblockAtCenter(level, pos.relative(d));
            if (side != null) {
                return side;
            }
            MinerDetection diagPiston = matchMinerMultiblockAtCenter(level, below.relative(d));
            if (diagPiston != null) {
                return diagPiston;
            }
        }
        return null;
    }

    private static MinerDetection matchMinerMultiblockAtCenter(Level level, BlockPos furnacePos) {
        if (!level.getBlockState(furnacePos).is(Blocks.BLAST_FURNACE)) {
            return null;
        }
        BlockPos chestPos = furnacePos.above();
        if (!level.getBlockState(chestPos).is(Blocks.CHEST)) {
            return null;
        }
        int r = detectSidePair(level, furnacePos, chestPos, Direction.NORTH, Direction.SOUTH);
        if (r == 0) {
            r = detectSidePair(level, furnacePos, chestPos, Direction.WEST, Direction.EAST);
        }
        if (r == 0) {
            return null;
        }
        String label = r == ADVANCED_RADIUS ? "Advanced Industrial Miner" : "Industrial Miner";
        return new MinerDetection(furnacePos.getX(), furnacePos.getY(), furnacePos.getZ(), r, label);
    }

    private static int detectSidePair(Level level, BlockPos furnacePos, BlockPos chestPos, Direction a, Direction b) {
        if (!isUpwardPiston(level.getBlockState(chestPos.relative(a)))
                || !isUpwardPiston(level.getBlockState(chestPos.relative(b)))) {
            return 0;
        }
        BlockState ba = level.getBlockState(furnacePos.relative(a));
        BlockState bb = level.getBlockState(furnacePos.relative(b));
        if (ba.is(Blocks.DIAMOND_BLOCK) && bb.is(Blocks.DIAMOND_BLOCK)) {
            return ADVANCED_RADIUS;
        }
        if (ba.is(Blocks.IRON_BLOCK) && bb.is(Blocks.IRON_BLOCK)) {
            return BASIC_RADIUS;
        }
        return 0;
    }

    private static boolean isUpwardPiston(BlockState st) {
        return st.is(Blocks.PISTON)
                && st.hasProperty(PistonBaseBlock.FACING)
                && st.getValue(PistonBaseBlock.FACING) == Direction.UP;
    }

    /**
     * Hooked into {@code UseBlockCallback.EVENT}. Automatically records an area when
     * the player right-clicks an Industrial Miner's Blast Furnace to start mining.
     */
    public static void recordBlockInteract(
            Minecraft client,
            Player player,
            Level level,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (level == null || !level.isClientSide() || hit == null || hand != InteractionHand.MAIN_HAND) {
            return;
        }
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        if (cfg == null) {
            return;
        }
        if (player != null && player.isShiftKeyDown() && !player.getItemInHand(hand).isEmpty()) {
            return;
        }
        MinerDetection det = detectActivatedMinerAt(level, hit.getBlockPos());
        if (det == null) {
            return;
        }
        String srv = TrackedChestState.resolveServerId(client);
        String dim = level.dimension().identifier().toString();
        recordActivation(cfg, srv, dim, det.x(), det.y(), det.z(), det.radius(), System.currentTimeMillis(), true);
        if (client != null && client.gui != null) {
            client.gui.hud.setOverlayMessage(
                    Component.translatable("sfrecipes.miner.auto_marked",
                            det.diameter(), det.diameter(), det.x(), det.y(), det.z()),
                    false
            );
        }
    }

    /**
     * Parses Slimefun's "Your Industrial Miner has finished! It obtained a total of %ores% ore(s)!"
     * message from server chat. Returns {@code null} for unrelated messages, or the parsed ore count
     * ({@code >= 0} if numeric, {@code -1} if count omitted).
     */
    public static Integer parseFinishedOresFromChat(String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            return null;
        }
        String plain = FORMATTING_CODE.matcher(rawMessage).replaceAll("").trim();
        String low = plain.toLowerCase(Locale.ROOT);
        if (!low.contains("industrial miner") || !low.contains("finished")) {
            return null;
        }
        Matcher oreMatch = ORES_NUMBER.matcher(plain);
        if (oreMatch.find()) {
            try {
                return Integer.parseInt(oreMatch.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        Matcher any = ANY_NUMBER.matcher(plain);
        if (any.find()) {
            try {
                return Integer.parseInt(any.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    public static void onGameMessage(Minecraft client, Component message) {
        if (message == null || SlimefunRecipeViewerClient.CONFIG == null) {
            return;
        }
        Integer ores = parseFinishedOresFromChat(message.getString());
        if (ores == null) {
            return;
        }
        ViewerConfig cfg = SlimefunRecipeViewerClient.CONFIG;
        String srv = TrackedChestState.resolveServerId(client);
        String dim = (client != null && client.level != null)
                ? client.level.dimension().identifier().toString()
                : null;
        MinerAreaEntry completed = markLatestFinishedFromChat(cfg, srv, dim, ores, System.currentTimeMillis(), true);
        if (completed != null && client != null && client.gui != null && cfg.minerAreaOverlayEnabled) {
            int d = completed.radius * 2 + 1;
            client.gui.hud.setOverlayMessage(
                    Component.literal("Miner " + d + "x" + d + " finished ("
                                    + (ores >= 0 ? ores + " ores" : "done")
                                    + ") — Next center highlighted")
                            .withStyle(ChatFormatting.GREEN),
                    false
            );
        }
    }

    public static List<MinerAreaEntry> entriesForServer(ViewerConfig cfg, String serverId) {
        if (cfg == null || cfg.minerAreas == null) {
            return List.of();
        }
        List<MinerAreaEntry> out = new ArrayList<>();
        for (MinerAreaEntry e : cfg.minerAreas) {
            if (e != null && Objects.equals(e.serverId, serverId)) {
                out.add(e);
            }
        }
        return out;
    }

    public static List<MinerAreaEntry> entriesForDimension(ViewerConfig cfg, String serverId, String dim) {
        if (cfg == null || cfg.minerAreas == null || dim == null) {
            return List.of();
        }
        List<MinerAreaEntry> out = new ArrayList<>();
        for (MinerAreaEntry e : cfg.minerAreas) {
            if (e != null && Objects.equals(e.serverId, serverId) && dim.equals(e.dimension)) {
                out.add(e);
            }
        }
        return out;
    }

    public static MinerAreaEntry findAtCenter(ViewerConfig cfg, String serverId, String dim, int x, int y, int z) {
        if (cfg == null || cfg.minerAreas == null || dim == null) {
            return null;
        }
        for (MinerAreaEntry e : cfg.minerAreas) {
            if (e != null
                    && Objects.equals(e.serverId, serverId)
                    && dim.equals(e.dimension)
                    && e.x == x
                    && e.z == z
                    && Math.abs(e.y - y) <= 3) {
                return e;
            }
        }
        return null;
    }

    public static MinerAreaEntry findContaining(ViewerConfig cfg, String serverId, String dim, int blockX, int blockZ) {
        if (cfg == null || cfg.minerAreas == null || dim == null) {
            return null;
        }
        for (int i = cfg.minerAreas.size() - 1; i >= 0; i--) {
            MinerAreaEntry e = cfg.minerAreas.get(i);
            if (e == null || !Objects.equals(e.serverId, serverId) || !dim.equals(e.dimension)) {
                continue;
            }
            if (blockX >= e.x - e.radius && blockX <= e.x + e.radius
                    && blockZ >= e.z - e.radius && blockZ <= e.z + e.radius) {
                return e;
            }
        }
        return null;
    }

    public static MinerAreaEntry recordActivation(
            ViewerConfig cfg,
            String serverId,
            String dim,
            int x,
            int y,
            int z,
            int radius,
            long nowMs,
            boolean save
    ) {
        if (cfg == null || dim == null || dim.isBlank()) {
            return null;
        }
        MinerAreaEntry existing = findAtCenter(cfg, serverId, dim, x, y, z);
        if (existing != null) {
            existing.y = y;
            existing.radius = Math.max(1, Math.min(16, radius));
            existing.completed = false;
            existing.createdAtMs = nowMs;
            existing.completedAtMs = 0L;
            existing.oresMined = -1;
            if (save) {
                cfg.saveDefault();
            }
            return existing;
        }
        MinerAreaEntry entry = new MinerAreaEntry();
        entry.serverId = serverId;
        entry.dimension = dim;
        entry.x = x;
        entry.y = y;
        entry.z = z;
        entry.radius = Math.max(1, Math.min(16, radius));
        entry.completed = false;
        entry.createdAtMs = nowMs;
        if (cfg.minerAreas == null) {
            cfg.minerAreas = new ArrayList<>();
        }
        cfg.minerAreas.add(entry);
        if (save) {
            cfg.saveDefault();
        }
        return entry;
    }

    /**
     * Marks a completed area manually or removes an already-marked area if {@code (x, y, z)}
     * matches its center or falls inside its footprint. Returns the added entry, or {@code null} when removed.
     */
    public static MinerAreaEntry toggleManualMark(
            ViewerConfig cfg,
            String serverId,
            String dim,
            int x,
            int y,
            int z,
            int radius,
            long nowMs,
            boolean save
    ) {
        if (cfg == null || dim == null || dim.isBlank()) {
            return null;
        }
        MinerAreaEntry atCenter = findAtCenter(cfg, serverId, dim, x, y, z);
        if (atCenter != null) {
            removeEntry(cfg, atCenter, save);
            return null;
        }
        MinerAreaEntry containing = findContaining(cfg, serverId, dim, x, z);
        if (containing != null) {
            removeEntry(cfg, containing, save);
            return null;
        }
        MinerAreaEntry entry = new MinerAreaEntry();
        entry.serverId = serverId;
        entry.dimension = dim;
        entry.x = x;
        entry.y = y;
        entry.z = z;
        entry.radius = Math.max(1, Math.min(16, radius));
        entry.completed = true;
        entry.createdAtMs = nowMs;
        entry.completedAtMs = nowMs;
        if (cfg.minerAreas == null) {
            cfg.minerAreas = new ArrayList<>();
        }
        cfg.minerAreas.add(entry);
        if (save) {
            cfg.saveDefault();
        }
        return entry;
    }

    public static MinerAreaEntry markLatestFinishedFromChat(
            ViewerConfig cfg,
            String serverId,
            String preferredDim,
            int oresCount,
            long nowMs,
            boolean save
    ) {
        if (cfg == null || cfg.minerAreas == null) {
            return null;
        }
        MinerAreaEntry best = null;
        for (int i = cfg.minerAreas.size() - 1; i >= 0; i--) {
            MinerAreaEntry e = cfg.minerAreas.get(i);
            if (e == null || !Objects.equals(e.serverId, serverId) || e.completed) {
                continue;
            }
            if (preferredDim == null || preferredDim.equals(e.dimension)) {
                if (best == null || e.createdAtMs > best.createdAtMs) {
                    best = e;
                }
            }
        }
        if (best == null && preferredDim != null) {
            return markLatestFinishedFromChat(cfg, serverId, null, oresCount, nowMs, save);
        }
        if (best == null) {
            return null;
        }
        best.completed = true;
        best.completedAtMs = nowMs;
        best.oresMined = Math.max(-1, oresCount);
        if (save) {
            cfg.saveDefault();
        }
        return best;
    }

    public static boolean toggleCompleted(ViewerConfig cfg, MinerAreaEntry entry, boolean save) {
        if (cfg == null || entry == null) {
            return false;
        }
        entry.completed = !entry.completed;
        entry.completedAtMs = entry.completed ? System.currentTimeMillis() : 0L;
        if (save) {
            cfg.saveDefault();
        }
        return entry.completed;
    }

    public static boolean removeEntry(ViewerConfig cfg, MinerAreaEntry entry, boolean save) {
        if (cfg == null || entry == null || cfg.minerAreas == null) {
            return false;
        }
        boolean removed = cfg.minerAreas.remove(entry);
        if (removed && save) {
            cfg.saveDefault();
        }
        return removed;
    }

    public static void clearServer(ViewerConfig cfg, String serverId, boolean save) {
        if (cfg == null || cfg.minerAreas == null) {
            return;
        }
        cfg.minerAreas.removeIf(e -> e != null && Objects.equals(e.serverId, serverId));
        if (save) {
            cfg.saveDefault();
        }
    }

    /**
     * Checks whether a candidate area of {@code candidateRadius} centered at {@code (nx, nz)}
     * overlaps any existing recorded area in X/Z.
     */
    public static boolean overlapsAny(List<MinerAreaEntry> entries, int nx, int nz, int candidateRadius) {
        if (entries == null || entries.isEmpty()) {
            return false;
        }
        for (MinerAreaEntry b : entries) {
            if (b == null) {
                continue;
            }
            int limit = candidateRadius + b.radius;
            if (Math.abs(nx - b.x) <= limit && Math.abs(nz - b.z) <= limit) {
                return true;
            }
        }
        return false;
    }

    /**
     * Computes the best non-overlapping adjacent center points (exact edge-to-edge tiling)
     * around already-mined regions in the current dimension.
     * Index 0 is the top recommended center nearest the player and gaze/grid cluster.
     */
    public static List<NextSuggestion> suggestNextCenters(
            List<MinerAreaEntry> dimEntries,
            int targetRadius,
            double playerX,
            double playerY,
            double playerZ,
            double lookX,
            double lookZ,
            int limit
    ) {
        if (dimEntries == null || dimEntries.isEmpty() || limit <= 0) {
            return List.of();
        }
        int rTarget = Math.max(1, Math.min(16, targetRadius));
        double lookLen = Math.hypot(lookX, lookZ);
        double dirX = lookLen > 1e-4 ? lookX / lookLen : 0.0;
        double dirZ = lookLen > 1e-4 ? lookZ / lookLen : 0.0;

        // Deduplicate candidate (nx, nz) pairs while keeping the candidate whose Y is closest to the player.
        record RawCand(int x, int y, int z) {
        }
        Map<Long, RawCand> unique = new LinkedHashMap<>();

        for (MinerAreaEntry a : dimEntries) {
            if (a == null) {
                continue;
            }
            int stride = a.radius + 1 + rTarget;
            int[][] deltas = {{stride, 0}, {-stride, 0}, {0, stride}, {0, -stride}};
            for (int[] d : deltas) {
                int nx = a.x + d[0];
                int nz = a.z + d[1];
                if (overlapsAny(dimEntries, nx, nz, rTarget)) {
                    continue;
                }
                long key = (((long) nx) << 32) ^ (nz & 0xFFFFFFFFL);
                RawCand prev = unique.get(key);
                if (prev == null || Math.abs(a.y - playerY) < Math.abs(prev.y() - playerY)) {
                    unique.put(key, new RawCand(nx, a.y, nz));
                }
            }
        }

        if (unique.isEmpty()) {
            return List.of();
        }

        List<NextSuggestion> scored = new ArrayList<>(unique.size());
        for (RawCand cand : unique.values()) {
            int nx = cand.x();
            int ny = cand.y();
            int nz = cand.z();

            int touching = 0;
            for (MinerAreaEntry b : dimEntries) {
                if (b == null) {
                    continue;
                }
                int expected = rTarget + 1 + b.radius;
                int dx = Math.abs(nx - b.x);
                int dz = Math.abs(nz - b.z);
                boolean touchX = dx == expected && dz <= rTarget + b.radius;
                boolean touchZ = dz == expected && dx <= rTarget + b.radius;
                if (touchX || touchZ) {
                    touching++;
                }
            }

            double dxP = (nx + 0.5) - playerX;
            double dzP = (nz + 0.5) - playerZ;
            double dist = Math.hypot(dxP, dzP);
            double gazeBonus = 0.0;
            if (dist > 0.25 && lookLen > 1e-4) {
                double dot = (dxP * dirX + dzP * dirZ) / dist;
                gazeBonus = dot * 4.5;
            }
            // Prefer nearest spot, slightly favoring facing direction and filling grid corners cleanly.
            double score = dist - gazeBonus - Math.max(0, touching - 1) * 2.0;

            String dirLabel = cardinalDirection(dxP, dzP);
            scored.add(new NextSuggestion(nx, ny, nz, rTarget, dirLabel, touching, score));
        }

        scored.sort(Comparator.comparingDouble(NextSuggestion::score));
        return scored.size() > limit ? List.copyOf(scored.subList(0, limit)) : List.copyOf(scored);
    }

    public static NextSuggestion bestNextCenter(ViewerConfig cfg, Minecraft client) {
        if (cfg == null || client == null || client.player == null || client.level == null) {
            return null;
        }
        String srv = TrackedChestState.resolveServerId(client);
        String dim = client.level.dimension().identifier().toString();
        List<MinerAreaEntry> dimEntries = entriesForDimension(cfg, srv, dim);
        if (dimEntries.isEmpty()) {
            return null;
        }
        int r = cfg.minerDefaultRadius == BASIC_RADIUS ? BASIC_RADIUS : ADVANCED_RADIUS;
        Vec3 pos = client.player.position();
        Vec3 look = client.player.getLookAngle();
        List<NextSuggestion> list = suggestNextCenters(dimEntries, r, pos.x, pos.y, pos.z, look.x, look.z, 1);
        return list.isEmpty() ? null : list.get(0);
    }

    public static String cardinalDirection(double dx, double dz) {
        if (Math.hypot(dx, dz) < 1.5) {
            return "Here";
        }
        double angle = Math.toDegrees(Math.atan2(dz, dx)); // 0=E(+X), 90=S(+Z), -90=N(-Z), 180=W(-X)
        if (angle >= -22.5 && angle < 22.5) return "E (+X)";
        if (angle >= 22.5 && angle < 67.5) return "SE";
        if (angle >= 67.5 && angle < 112.5) return "S (+Z)";
        if (angle >= 112.5 && angle < 157.5) return "SW";
        if (angle >= 157.5 || angle < -157.5) return "W (-X)";
        if (angle >= -157.5 && angle < -112.5) return "NW";
        if (angle >= -112.5 && angle < -67.5) return "N (-Z)";
        return "NE";
    }
}
