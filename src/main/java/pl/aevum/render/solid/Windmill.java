package pl.aevum.render.solid;

import com.jme3.math.Vector4f;
import com.jme3.scene.Mesh;

/** The body of a post mill and its sails; the sails turn about (HUB_X, HUB_Y). */
final class Windmill {

    private static final int OAK = 0x8A7C68, BOARD = 0x9C8E78, SHINGLE = 0x7E7466, STONE = 0x928D82, CANVAS = 0xD9CDB0, SACKING = 0xC4AE84;
    private static final float DEEP = 1.0f, WIDE = 0.88f, FLOOR = 1.55f, EAVES = 3.72f, RIDGE = 4.60f;
    private static final float HUB_X = 1.32f, HUB_Y = 3.86f, TILT = 0.1047f, ARM = 3.25f;
    private static final float FOOT = 2.55f, STEPS = 0.42f, POLE = 3.25f, POLE_SIDE = -0.34f;
    private static final float DOOR = STEPS;

    private Windmill() {
    }

    private static float hash(float a, float b, int k) {
        return Hash.of(a, b, k);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    /** The body, about its post, its front toward +x: boards on a frame, a roof of shingles, the steps and the pole behind. */
    static void house(Carpentry c) {
        float[] oak = Carpentry.dye(OAK, 0.88f), in = Carpentry.dye(0x1C1712, 1f);
        // Dark within, so that no light comes through the seams.
        c.beam(0f, (FLOOR + EAVES) / 2f, 0f, new float[]{DEEP - 0.07f, 0f, 0f}, new float[]{0f, (EAVES - FLOOR) / 2f, 0f}, new float[]{0f, 0f, WIDE - 0.07f}, 0.5f, in);
        c.beam(0f, FLOOR - 0.03f, 0f, new float[]{0f, 0f, WIDE + 0.04f}, new float[]{DEEP + 0.04f, 0f, 0f}, new float[]{0f, 0.07f, 0f}, 0.2f, oak);
        c.beam(0f, FLOOR - 0.14f, 0f, new float[]{0f, 0f, 0.13f}, new float[]{DEEP + 0.10f, 0f, 0f}, new float[]{0f, 0.08f, 0f}, 0.7f, oak);
        for (int face = 0; face < 4; face++) {
            boolean end = face < 2;
            float s = face % 2 == 0 ? 1f : -1f, half = end ? WIDE : DEEP;
            int n = end ? 9 : 10;
            for (int k = 0; k < n; k++) {
                float at = -half + (k + 0.5f) * 2f * half / n, h = hash(face * 7 + k, 3f, 51);
                float top = end ? Math.min(RIDGE - 0.10f, EAVES + (WIDE - Math.abs(at)) * 0.97f) : EAVES;
                boolean door = face == 1 && Math.abs(at - DOOR) < 0.30f;
                float from = door ? FLOOR + 1.22f : FLOOR - 0.10f - 0.05f * h, mid = (from + top) / 2f, hy = (top - from) / 2f, w = half / n * 0.965f, out = 0.012f * (h - 0.5f);
                float[] dye = Carpentry.dye(BOARD, 0.80f + 0.34f * h);
                if (end) {
                    c.beam(s * (DEEP + out), mid, at, new float[]{0f, 0f, w}, new float[]{0f, hy, 0f}, new float[]{0.028f, 0f, 0f}, h, dye);
                } else {
                    c.beam(at, mid, s * (WIDE + out), new float[]{w, 0f, 0f}, new float[]{0f, hy, 0f}, new float[]{0f, 0f, 0.028f}, h, dye);
                }
            }
            for (int e = -1; e <= 1; e += 2) {
                if (end) {
                    c.beam(s * (DEEP + 0.02f), (FLOOR + EAVES) / 2f, e * (WIDE + 0.02f), new float[]{0f, 0f, 0.055f}, new float[]{0f, (EAVES - FLOOR) / 2f + 0.08f, 0f}, new float[]{0.055f, 0f, 0f}, 0.1f * face + 0.05f, oak);
                }
            }
            // A rail across the boards half way up.
            if (!end) {
                c.beam(0f, 2.62f, s * (WIDE + 0.045f), new float[]{0f, 0.05f, 0f}, new float[]{DEEP, 0f, 0f}, new float[]{0f, 0f, 0.02f}, 0.35f, oak);
                c.beam(-0.28f, 3.18f, s * (WIDE + 0.04f), new float[]{0.15f, 0f, 0f}, new float[]{0f, 0.15f, 0f}, new float[]{0f, 0f, 0.012f}, 0.5f, in);
                for (int e = -1; e <= 1; e += 2) {
                    c.beam(-0.28f + 0.17f * e, 3.18f, s * (WIDE + 0.05f), new float[]{0.028f, 0f, 0f}, new float[]{0f, 0.20f, 0f}, new float[]{0f, 0f, 0.022f}, 0.5f, oak);
                    c.beam(-0.28f, 3.18f + 0.18f * e, s * (WIDE + 0.05f), new float[]{0f, 0.028f, 0f}, new float[]{0.20f, 0f, 0f}, new float[]{0f, 0f, 0.022f}, 0.5f, oak);
                }
            }
        }
        // The door, open against the wall, and its frame.
        for (int e = -1; e <= 1; e += 2) {
            c.beam(-DEEP - 0.03f, FLOOR + 0.62f, DOOR + 0.31f * e, new float[]{0f, 0f, 0.035f}, new float[]{0f, 0.64f, 0f}, new float[]{0.035f, 0f, 0f}, 0.6f, oak);
        }
        c.beam(-DEEP - 0.03f, FLOOR + 1.26f, DOOR, new float[]{0f, 0.04f, 0f}, new float[]{0f, 0f, 0.40f}, new float[]{0.04f, 0f, 0f}, 0.6f, oak);
        for (int k = 0; k < 3; k++) {
            c.beam(-DEEP - 0.14f - 0.17f * k, FLOOR + 0.61f, DOOR - 0.36f - 0.045f * k, new float[]{0.080f, 0f, 0.021f}, new float[]{0f, 0.59f, 0f}, new float[]{0.005f, 0f, -0.018f}, 0.3f * k, Carpentry.dye(0x7C6040, 1f));
        }
        roof(c);
        // The steps, on two strings, and a rail to hold on to.
        for (int e = -1; e <= 1; e += 2) {
            c.log(-DEEP - 0.02f, FLOOR - 0.04f, STEPS + 0.29f * e, -FOOT, 0.06f, STEPS + 0.29f * e, 0.050f, 0.050f, Carpentry.LOG, 0.4f, oak, 1f, 0f, 0f);
        }
        for (int k = 0; k < 7; k++) {
            float t = (k + 0.5f) / 7f;
            c.beam(-DEEP - (FOOT - DEEP) * t, FLOOR - 0.02f - (FLOOR - 0.06f) * t, STEPS, new float[]{0.10f, 0f, 0f}, new float[]{0f, 0f, 0.31f}, new float[]{0f, 0.018f, 0f}, 0.13f * k, Carpentry.dye(BOARD, 0.95f));
        }
        for (int k = 0; k < 2; k++) {
            float t = 0.12f + 0.74f * k, px = -DEEP - (FOOT - DEEP) * t, py = FLOOR - FLOOR * t;
            c.log(px, py, STEPS + 0.31f, px, py + 0.66f, STEPS + 0.31f, 0.028f, 0.024f, Carpentry.LOG, 0.7f, oak, 1f, 0f, 0f);
        }
        c.log(-DEEP, FLOOR + 0.68f, STEPS + 0.31f, -FOOT, 0.72f, STEPS + 0.31f, 0.026f, 0.024f, Carpentry.LOG, 0.2f, oak, 1f, 0f, 0f);
        // The pole it is turned by, held up by a rope from the gable.
        c.log(-0.4f, FLOOR - 0.12f, POLE_SIDE, -POLE - 0.05f, 0.62f, POLE_SIDE, 0.085f, 0.055f, Carpentry.LOG, 0.9f, oak, 1f, 0.02f, 0f);
        c.log(-DEEP - 0.05f, EAVES - 0.1f, POLE_SIDE, -POLE + 0.35f, 0.76f, POLE_SIDE, 0.012f, 0.012f, Carpentry.ROPE, 0.4f, Carpentry.dye(0x9A875C, 1f), 0f, 0f, 0f);
        // The shaft coming out under the gable.
        c.log(DEEP - 0.1f, HUB_Y - 0.03f, 0f, HUB_X - 0.05f, HUB_Y, 0f, 0.15f, 0.14f, Carpentry.LOG, 0.5f, oak, 1f, 0f, 0f);
        c.beam(DEEP + 0.05f, HUB_Y - 0.24f, 0f, new float[]{0f, 0.07f, 0f}, new float[]{0f, 0f, 0.42f}, new float[]{0.07f, 0f, 0f}, 0.5f, oak);
    }

    static void roof(Carpentry c) {
        float over = 0.16f, run = WIDE + 0.17f, drop = RIDGE - EAVES, l = (float) Math.hypot(WIDE, drop), dy = drop / l, dz = WIDE / l, length = DEEP + over;
        int rows = 8, across = 13;
        float slope = run / WIDE * l;
        for (int s = -1; s <= 1; s += 2) {
            for (int r = 0; r < rows; r++) {
                for (int k = 0; k <= across; k++) {
                    float h = hash(r * 3 + k, s, 61), w = length / across;
                    float x = -length + (k + 0.5f * (r % 2)) * 2f * w, down = slope * (r + 0.62f) / rows, half = slope / rows * 0.86f;
                    if (x > length) {
                        continue;
                    }
                    // Each lies on the one below, so it tips a little out of the slope.
                    float ny = dz, nz = dy * s, up = 0.028f + 0.010f * h;
                    float[] b = {0f, -dy * half - ny * -0.012f, dz * s * half + nz * 0.012f};
                    c.beam(x, RIDGE + 0.02f - dy * down + ny * up, dz * s * down + nz * up, new float[]{w * (0.88f + 0.10f * h), 0f, 0f}, b, new float[]{0f, ny * 0.012f, nz * 0.012f}, h, Carpentry.dye(SHINGLE, 0.74f + 0.42f * h));
                }
            }
            // Barge boards along the gables.
            for (int e = -1; e <= 1; e += 2) {
                c.beam((length + 0.01f) * e, RIDGE - dy * slope * 0.5f - 0.03f, dz * s * slope * 0.5f, new float[]{0f, dz * 0.065f, dy * s * 0.065f}, new float[]{0f, -dy * slope * 0.52f, dz * s * slope * 0.52f}, new float[]{0.02f, 0f, 0f}, 0.4f,
                        Carpentry.dye(OAK, 0.95f));
            }
        }
        c.beam(0f, RIDGE + 0.06f, 0f, new float[]{0f, 0f, 0.075f}, new float[]{length + 0.03f, 0f, 0f}, new float[]{0f, 0.03f, 0f}, 0.3f, Carpentry.dye(OAK, 0.85f));
    }

    /** Four arms about the hub, seen from the front turning against the clock; with none, half or all of the cloth set. */
    static Mesh sails(int cloth) {
        Carpentry c = new Carpentry();
        float[] oak = Carpentry.dye(OAK, 0.95f), lath = Carpentry.dye(0xA49478, 1f);
        c.log(-0.12f, 0f, 0f, 0.16f, 0f, 0f, 0.17f, 0.15f, Carpentry.LOG, 0.5f, oak, 1f, 0f, 0f);
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2;
            float ry = (float) Math.cos(a), rz = (float) Math.sin(a), ty = -rz, tz = ry;
            float at = 0.05f - 0.05f * (k % 2);
            c.beam(at, ry * ARM * 0.5f, rz * ARM * 0.5f, new float[]{0f, ty * 0.048f, tz * 0.048f}, new float[]{0f, ry * ARM * 0.5f, rz * ARM * 0.5f}, new float[]{0.040f, 0f, 0f}, 0.2f + 0.2f * k, oak);
            float from = 0.62f, to = ARM - 0.03f;
            int bars = 11;
            float[][] rim = new float[bars][], mid = new float[bars][], root = new float[bars][];
            for (int q = 0; q < bars; q++) {
                float t = q / (bars - 1f), r = from + (to - from) * t;
                // The edge that follows lies back out of the wind, less toward the tip.
                double lie = Math.toRadians(20 - 14 * t);
                float back = (float) Math.sin(lie), side = -(float) Math.cos(lie);
                root[q] = new float[]{at, ry * r, rz * r};
                mid[q] = new float[]{at - back * 0.32f, ry * r + ty * side * 0.32f, rz * r + tz * side * 0.32f};
                rim[q] = new float[]{at - back * 0.62f, ry * r + ty * side * 0.62f, rz * r + tz * side * 0.62f};
                c.log(root[q][0], root[q][1], root[q][2], rim[q][0], rim[q][1], rim[q][2], 0.017f, 0.014f, Carpentry.LOG, 0.1f * q, lath, 1f, 0f, 0f);
            }
            for (int q = 0; q + 1 < bars; q++) {
                c.log(rim[q][0], rim[q][1], rim[q][2], rim[q + 1][0], rim[q + 1][1], rim[q + 1][2], 0.017f, 0.017f, Carpentry.LOG, 0.3f, lath, 1f, 0f, 0f);
                c.log(mid[q][0], mid[q][1], mid[q][2], mid[q + 1][0], mid[q + 1][1], mid[q + 1][2], 0.013f, 0.013f, Carpentry.LOG, 0.6f, lath, 1f, 0f, 0f);
            }
            float[] sheet = Carpentry.dye(CANVAS, 0.96f + 0.05f * k);
            int set = cloth == 2 ? bars - 1 : cloth == 1 ? 5 : 0;
            for (int q = 0; q < set; q++) {
                for (int e = 0; e < 2; e++) {
                    float[][] p = {e == 0 ? root[q] : mid[q], e == 0 ? root[q + 1] : mid[q + 1], e == 0 ? mid[q + 1] : rim[q + 1], e == 0 ? mid[q] : rim[q]};
                    float[][] g = new float[4][];
                    for (int v = 0; v < 4; v++) {
                        // On the windward side of the laths, pressed in a little between them.
                        g[v] = new float[]{p[v][0] + 0.030f - ((v == 1 || v == 2 ? q + 1 : q) % 2) * 0.012f, p[v][1], p[v][2], from + (to - from) * (v == 1 || v == 2 ? q + 1 : q) / (bars - 1f), 0.31f * (e + (v >= 2 ? 1 : 0))};
                    }
                    float[] u = {g[1][0] - g[0][0], g[1][1] - g[0][1], g[1][2] - g[0][2]}, w = {g[3][0] - g[0][0], g[3][1] - g[0][1], g[3][2] - g[0][2]};
                    float nx = u[1] * w[2] - u[2] * w[1], ny = u[2] * w[0] - u[0] * w[2], nz = u[0] * w[1] - u[1] * w[0], l = Math.max(1e-6f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
                    c.cloth(g, nx / l, ny / l, nz / l, 0.2f * k, sheet);
                }
            }
            if (cloth < 2) {
                // What is not set hangs rolled along the whip.
                float r0 = cloth == 1 ? 1.95f : 0.66f;
                c.log(at + 0.055f, ry * r0 + ty * -0.03f, rz * r0 + tz * -0.03f, at + 0.055f, ry * (to - 0.1f) + ty * -0.03f, rz * (to - 0.1f) + tz * -0.03f, 0.052f, 0.040f, Carpentry.CLOTH, 0.3f, sheet, 0f, 0.012f, 0f);
            }
        }
        return c.mesh();
    }

    static void sack(Carpentry c, float x, float y, float z, float own) {
        c.turned(x, y, z, new float[]{0.12f, 0.175f, 0.185f, 0.15f, 0.055f, 0.085f, 0.02f}, new float[]{0f, 0.07f, 0.24f, 0.36f, 0.43f, 0.49f, 0.50f}, 10, Carpentry.CLOTH + own, Carpentry.dye(SACKING, 0.88f + 0.2f * own), 0.012f);
    }

    /** What a unit of height throws on the ground, as BridgeMesh has it. */
    static float[] thrown(Vector4f cast) {
        double sx = -Eye.SUN.x / Eye.SUN.y, sz = -Eye.SUN.z / Eye.SUN.y;
        double right = (sz - sx) * 0.7071, up = (sx + sz) * 0.7071, ca = Math.cos(cast.y), sa = Math.sin(cast.y);
        double r2 = (right * ca - up * sa) * cast.x, u2 = (right * sa + up * ca) * cast.x;
        return new float[]{(float) ((u2 - r2) * 0.7071), (float) ((r2 + u2) * 0.7071)};
    }
}
