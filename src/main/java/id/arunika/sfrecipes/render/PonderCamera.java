package id.arunika.sfrecipes.render;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * [ponder] Kamera adegan. {@link PonderRenderer} memakai putaran, pusat, dan skalanya untuk blok 3D, sedangkan
 * {@link #project} memberi letak titik yang sama di layar, jadi garis dan papan nama 2D selalu menempel di bloknya.
 */
public final class PonderCamera {
    /** Lantai lebih lebar sebanyak ini dari bloknya, di tiap sisi. */
    public static final int FLOOR = 1;
    private static final float START_YAW = -32;
    private static final float START_PITCH = 27;
    /** Enam sisi blok: arah normal, lalu empat sudutnya berurutan. */
    private static final int[][][] FACES = {
            {{0, 1, 0}, {0, 1, 0}, {1, 1, 0}, {1, 1, 1}, {0, 1, 1}},
            {{0, -1, 0}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
            {{1, 0, 0}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}},
            {{-1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {0, 1, 1}, {0, 0, 1}},
            {{0, 0, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}},
            {{0, 0, -1}, {0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0}},
    };

    private float yaw = START_YAW;
    private float pitch = START_PITCH;
    private float zoom = 1;
    private float fitted = 16;
    private float midX;
    private float midY;
    private final Vector3f center = new Vector3f();
    private Quaternionf rotation = turn();

    private Quaternionf turn() {
        return new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-pitch))
                .rotateY((float) Math.toRadians(180 + yaw));
    }

    public void reset() {
        yaw = START_YAW;
        pitch = START_PITCH;
        zoom = 1;
        rotation = turn();
    }

    public void drag(float dx, float dy) {
        yaw = (yaw + dx * 0.7f) % 360;
        pitch = Math.max(4, Math.min(88, pitch + dy * 0.7f));
        rotation = turn();
    }

    public void zoom(float steps) {
        zoom = Math.max(0.6f, Math.min(3, zoom * (float) Math.pow(1.12, steps)));
    }

    /**
     * Tempatkan {@code bounds} (lihat PonderScene.bounds) di kotak layar. Skalanya dihitung dari sudut pandang awal,
     * jadi adegannya tidak membesar dan mengecil saat diputar. {@code top} disisakan untuk papan nama.
     */
    public void frame(int[] bounds, int x, int y, int w, int h, int top) {
        center.set((bounds[0] + bounds[3]) / 2f, (bounds[1] + bounds[4]) / 2f, (bounds[2] + bounds[5]) / 2f);
        Quaternionf start = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-START_PITCH))
                .rotateY((float) Math.toRadians(180 + START_YAW));
        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        for (int i = 0; i < 8; i++) {
            // sudut bawahnya sudut lantai, yang lebih lebar satu blok di tiap sisi
            int wider = (i >> 1 & 1) == 0 ? FLOOR : 0;
            Vector3f v = start.transform(new Vector3f(bounds[(i & 1) * 3] + ((i & 1) == 0 ? -wider : wider),
                    bounds[1 + (i >> 1 & 1) * 3], bounds[2 + (i >> 2) * 3] + (i >> 2 == 0 ? -wider : wider)).sub(center));
            min.min(v);
            max.max(v);
        }
        fitted = Math.min(48, Math.min((w - 16) / (max.x - min.x), (h - top - 14) / (max.y - min.y)));
        midX = x + w / 2f - (min.x + max.x) / 2 * fitted;
        midY = y + top + (h - top) / 2f - (min.y + max.y) / 2 * fitted;
    }

    public Quaternionf rotation() {
        return rotation;
    }

    public Vector3f center() {
        return center;
    }

    /** Piksel GUI untuk satu blok. */
    public float scale() {
        return fitted * zoom;
    }

    public float midX() {
        return midX;
    }

    public float midY() {
        return midY;
    }

    /** x dan y di layar; z makin besar makin dekat ke penonton. */
    public Vector3f project(float x, float y, float z) {
        Vector3f v = rotation.transform(new Vector3f(x, y, z).sub(center));
        return new Vector3f(midX + v.x * scale(), midY + v.y * scale(), -v.z);
    }

    /** Sisi blok yang terlihat, tiap sisi empat titik di layar. */
    public Vector3f[][] visibleFaces(float x, float y, float z) {
        Vector3f[][] out = new Vector3f[3][];
        int n = 0;
        for (int[][] f : FACES) {
            Vector3f normal = rotation.transform(new Vector3f(f[0][0], f[0][1], f[0][2]));
            if (-normal.z <= 0.001f || n == 3) {
                continue;
            }
            Vector3f[] quad = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                quad[i] = project(x + f[i + 1][0], y + f[i + 1][1], z + f[i + 1][2]);
            }
            out[n++] = quad;
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /** Apakah titik layar itu mengenai blok. */
    public boolean covers(float x, float y, float z, double px, double py) {
        for (Vector3f[] q : visibleFaces(x, y, z)) {
            boolean plus = false;
            boolean minus = false;
            for (int i = 0; i < 4; i++) {
                Vector3f a = q[i];
                Vector3f b = q[(i + 1) % 4];
                double side = (b.x - a.x) * (py - a.y) - (b.y - a.y) * (px - a.x);
                plus |= side > 0;
                minus |= side < 0;
            }
            if (plus != minus) {
                return true;
            }
        }
        return false;
    }
}
