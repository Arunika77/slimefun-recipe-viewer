package id.arunika.sfrecipes.automake;

import id.arunika.sfrecipes.automake.AutoMakePath.Node;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

/**
 * [automake-jalan] Menggerakkan pemain menyusuri jalur dari {@link AutoMakePath} dengan menekan tombol maju dan
 * lompat, persis seperti pemain sendiri.
 */
final class AutoMakeWalker {
    enum Result { WALKING, ARRIVED, STUCK }

    private static final double HALF = 0.3;
    private static final double EYE = 1.62;
    private static final double HEIGHT = 1.8;
    private static final int MAX_NODES = 20000;

    private static List<Node> path = List.of();
    private static int at;
    private static int nodeTicks;
    private static boolean pressed;

    private AutoMakeWalker() {
    }

    static List<Node> find(Minecraft client, List<BlockPos> targets) {
        return find(client, targets, Set.of());
    }

    /**
     * Jalur ke tempat terdekat yang bisa melihat dan menjangkau salah satu blok, null kalau tidak ada. Tidak pernah kosong:
     * kalau blok tempat berdiri sudah cocok, jalurnya ke tengah blok itu, karena jangkauan dinilai dari tengah [automake-pinggir].
     *
     * @param tried tempat yang sudah didatangi tetapi ternyata tidak menjangkau
     */
    static List<Node> find(Minecraft client, List<BlockPos> targets, Set<BlockPos> tried) {
        LocalPlayer p = client.player;
        BlockPos t = targets.get(0);
        if (!client.level.isLoaded(t)) {
            return null;
        }
        WorldGrid grid = new WorldGrid(client, p.position(), Vec3.atCenterOf(t));
        Node start = startNode(grid, p);
        if (start == null) {
            return null;
        }
        // sedikit lebih dekat dari batas jangkauan, karena pemain tidak berhenti tepat di tengah blok
        double range = p.blockInteractionRange() - 0.5;
        List<Node> nodes = AutoMakePath.find(grid, start, t.getX() + 0.5, t.getY() + 0.5, t.getZ() + 0.5, n -> {
            if (tried.contains(new BlockPos(n.x(), n.y(), n.z()))) {
                return false;
            }
            Vec3 eye = new Vec3(n.centerX(), n.feet() + EYE, n.centerZ());
            for (BlockPos pos : targets) {
                if (eye.distanceTo(Vec3.atCenterOf(pos)) < range + 0.9
                        && AutoMakeStations.visibleHit(client, eye, range, pos) != null) {
                    return true;
                }
            }
            return false;
        }, MAX_NODES);
        return nodes != null && nodes.isEmpty() ? List.of(start) : nodes;
    }

    private static Node startNode(WorldGrid grid, LocalPlayer p) {
        BlockPos b = p.blockPosition();
        Node best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 1; dy >= -1; dy--) {
                    double feet = grid.floor(b.getX() + dx, b.getY() + dy, b.getZ() + dz);
                    if (Double.isNaN(feet) || Math.abs(feet - p.getY()) > AutoMakePath.STEP) {
                        continue;
                    }
                    Node n = new Node(b.getX() + dx, b.getY() + dy, b.getZ() + dz, feet);
                    double d = Math.hypot(n.centerX() - p.getX(), n.centerZ() - p.getZ());
                    if (d < bestD && d < 1.2) {
                        bestD = d;
                        best = n;
                    }
                }
            }
        }
        return best;
    }

    static void follow(List<Node> nodes) {
        path = nodes;
        at = 0;
        nodeTicks = 0;
    }

    static Result tick(Minecraft client) {
        LocalPlayer p = client.player;
        if (at >= path.size()) {
            release(client);
            return Result.ARRIVED;
        }
        Node n = path.get(at);
        double dx = n.centerX() - p.getX();
        double dz = n.centerZ() - p.getZ();
        double flat = Math.hypot(dx, dz);
        double rise = n.feet() - p.getY();
        boolean last = at == path.size() - 1;
        if (flat < (last ? 0.2 : 0.3) && Math.abs(rise) < 0.3 && p.onGround()) {
            at++;
            nodeTicks = 0;
            if (at >= path.size()) {
                release(client);
                return Result.ARRIVED;
            }
            return tick(client);
        }
        if (++nodeTicks > 50 || flat > 3) {
            release(client);
            return Result.STUCK;
        }
        boolean aligned = true;
        if (flat > 0.05) {
            float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float diff = Mth.wrapDegrees(want - p.getYRot());
            p.setYRot(p.getYRot() + Mth.clamp(diff, -45f, 45f));
            p.setXRot(p.getXRot() * 0.7f);
            aligned = Math.abs(Mth.wrapDegrees(want - p.getYRot())) < 20;
        }
        // di dekat tujuan tombol maju dilepas berselang supaya tidak kebablasan
        boolean forward = aligned && flat > 0.05 && (!last || flat > 0.5 || nodeTicks % 2 == 0);
        client.options.keyUp.setDown(forward);
        client.options.keyJump.setDown(aligned && rise > AutoMakePath.STEP && flat < 1.3 && p.onGround());
        pressed = true;
        return Result.WALKING;
    }

    static void release(Minecraft client) {
        if (pressed) {
            pressed = false;
            client.options.keyUp.setDown(false);
            client.options.keyJump.setDown(false);
        }
    }

    /** Membaca dunia sebagai tempat berdiri. Pintu tertutup dianggap tembok; pintu terbuka bisa dilewati. */
    private static final class WorldGrid implements AutoMakePath.Grid {
        private final Minecraft client;
        private final AABB bounds;

        WorldGrid(Minecraft client, Vec3 from, Vec3 to) {
            this.client = client;
            this.bounds = new AABB(from, to).inflate(Math.max(16, from.distanceTo(to) * 0.6), 12,
                    Math.max(16, from.distanceTo(to) * 0.6));
        }

        @Override
        public boolean inside(int x, int y, int z) {
            return bounds.contains(x + 0.5, y + 0.5, z + 0.5) && client.level.isLoaded(new BlockPos(x, y, z));
        }

        @Override
        public double floor(int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockPos below = pos.below();
            if (dangerInside(client.level.getBlockState(pos))
                    || dangerInside(client.level.getBlockState(pos.above()))
                    || dangerBelow(client.level.getBlockState(below))) {
                return Double.NaN;
            }
            double own = top(pos);
            double feet;
            if (own > 0) {
                if (own > AutoMakePath.STEP) {
                    return Double.NaN;
                }
                feet = y + own;
            } else {
                double under = top(below);
                if (under <= AutoMakePath.STEP || under > 1.0) {
                    return Double.NaN;
                }
                feet = y - 1 + under;
            }
            return free(body(x + 0.5, feet, z + 0.5)) ? feet : Double.NaN;
        }

        @Override
        public boolean open(AutoMakePath.Node a, AutoMakePath.Node b) {
            double high = Math.max(a.feet(), b.feet());
            AABB move = body(a.centerX(), high, a.centerZ()).minmax(body(b.centerX(), high, b.centerZ()));
            // ruang turun di kolom tujuan
            AABB fall = body(b.centerX(), b.feet(), b.centerZ()).minmax(body(b.centerX(), high, b.centerZ()));
            return free(move) && free(fall);
        }

        private static AABB body(double x, double feet, double z) {
            return new AABB(x - HALF, feet + 0.001, z - HALF, x + HALF, feet + HEIGHT, z + HALF);
        }

        private boolean free(AABB box) {
            return client.level.noCollision(client.player, box);
        }

        /** Puncak bentuk padat blok yang berada di bawah badan pemain, 0 kalau tidak ada. */
        private double top(BlockPos pos) {
            double top = 0;
            for (AABB b : client.level.getBlockState(pos).getCollisionShape(client.level, pos).toAabbs()) {
                if (b.maxX > 0.5 - HALF && b.minX < 0.5 + HALF && b.maxZ > 0.5 - HALF && b.minZ < 0.5 + HALF) {
                    top = Math.max(top, b.max(Direction.Axis.Y));
                }
            }
            return top;
        }

        private static boolean dangerInside(BlockState s) {
            return !s.getFluidState().isEmpty() || s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES)
                    || s.is(Blocks.COBWEB) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.POWDER_SNOW)
                    || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.CACTUS) || s.is(Blocks.NETHER_PORTAL)
                    || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY);
        }

        private static boolean dangerBelow(BlockState s) {
            return s.is(Blocks.MAGMA_BLOCK) || s.is(BlockTags.CAMPFIRES) || s.is(Blocks.CACTUS)
                    || s.is(Blocks.POWDER_SNOW);
        }
    }
}
