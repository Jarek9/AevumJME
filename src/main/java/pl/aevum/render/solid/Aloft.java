package pl.aevum.render.solid;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.HashMap;
import java.util.Map;

/**
 * The small life that is never on its feet: birds, butterflies, bees, the
 * leaves of autumn, and the fish that leap. Each is a few pieces of the same
 * stuff all else is made of, so the sun lights it, it throws its shadow on
 * the meadow under it and shows in the water it goes over.
 */
final class Aloft {

    /** Moments of one beat of the wings. */
    private static final int BEAT = 12, FLUTTER = 6;
    private static final int BIRD = 0, SITS = 40, BUTTERFLY = 50, BEE = 90, FISH = 100, LEAF = 110, SOUL = 130, CROWN = 150, PECKS = 160, SQUIRREL = 161, DUCK = 164, HERON = 168;
    private static final int[] WINGS = {0xF2EBB0, 0xE08A36, 0x6F97D8, 0xF4F1EA}, LEAVES = {0xD08A26, 0xB4491C, 0xD9B23A, 0x8A5A22, 0x86B83C, 0xA6CC58, 0xF4D4DE, 0xFFF4F2};

    private final Map<Integer, Mesh> made = new HashMap<>();
    private final Crowd crowd;
    private final Quaternion way = new Quaternion(), tip = new Quaternion();

    Aloft(Crowd crowd) {
        this.crowd = crowd;
    }

    private interface Maker {
        void make(Carpentry c);
    }

    private Mesh mesh(int key, Maker maker) {
        return made.computeIfAbsent(key, k -> {
            Carpentry c = new Carpentry();
            maker.make(c);
            return c.mesh();
        });
    }

    private void put(Mesh m, float x, float y, float z, float turned, float nose, float roll, float size) {
        way.fromAngleNormalAxis(turned, Vector3f.UNIT_Y);
        if (nose != 0f) {
            way.multLocal(tip.fromAngleNormalAxis(-nose, Vector3f.UNIT_X));
        }
        if (roll != 0f) {
            way.multLocal(tip.fromAngleNormalAxis(roll, Vector3f.UNIT_Z));
        }
        crowd.add(m, x, y, z, size, way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 0f, 1f, 1f);
    }

    /**
     * A bird on the wing. @param beats how many times it has beaten its wings; it glides between the bouts
     */
    void bird(float x, float y, float z, float turned, float beats, float size) {
        float bout = beats / 9f - (float) Math.floor(beats / 9f);
        int f = bout > 0.72f ? 3 : Math.floorMod((int) Math.floor(beats * BEAT), BEAT);
        put(mesh(BIRD + f, c -> {
            // Down faster than up, and the tip lags behind the arm.
            double a = f * 2 * Math.PI / BEAT;
            bird(c, 0.62f * (float) Math.cos(a) + 0.10f, 0.72f * (float) Math.cos(a - 0.9) + 0.05f);
        }), x, y + 0.06f * size * (float) Math.cos(beats * 6.2832f + 2.4f), z, turned, 0.05f, 0f, size);
    }

    /** One that sits. */
    void perched(float x, float y, float z, float turned, float size) {
        put(mesh(SITS, c -> {
            body(c);
            for (int e = -1; e <= 1; e += 2) {
                blade(c, 0.07f * e, 0.05f, 0.12f, 0.05f * e, 0.02f, -0.34f, 0.35f * e, 0.9f, 0f, 0.10f, 0x66605A);
                c.log(0.035f * e, -0.05f, 0.02f, 0.035f * e, -0.16f, 0.03f, 0.010f, 0.010f, Carpentry.CAP, 0.4f, Carpentry.dye(0x7A5A3A, 1f), 0f, 0f, 0f);
            }
        }), x, y + 0.16f * size, z, turned, 0.30f, 0f, size);
    }

    private static void body(Carpentry c) {
        float[] back = Carpentry.dye(0x6C655E, 1f), breast = Carpentry.dye(0xB0A89E, 1f);
        c.log(0f, 0f, -0.13f, 0f, 0.015f, 0.12f, 0.050f, 0.075f, Carpentry.CAP, 0.4f, back, 0f, 0f, 0f);
        c.log(0f, -0.022f, -0.06f, 0f, -0.012f, 0.13f, 0.045f, 0.062f, Carpentry.CAP, 0.5f, breast, 0f, 0f, 0f);
        Wayside.ball(c, 0f, 0.035f, 0.185f, 0.058f, 0x5A544F);
        c.log(0f, 0.030f, 0.225f, 0f, 0.022f, 0.290f, 0.016f, 0.003f, Carpentry.CAP, 0.4f, Carpentry.dye(0xB88A3C, 1f), 0f, 0f, 0f);
        // The tail, spread a little.
        for (int e = -1; e <= 1; e++) {
            blade(c, 0f, 0.005f, -0.09f, 0.055f * e, 0.0f, -0.34f, 0f, 1f, 0f, 0.055f, 0x5E5852);
        }
    }

    /** @param arm how far the inner half of a wing is raised, {@code hand} the outer, in radians */
    private static void bird(Carpentry c, float arm, float hand) {
        body(c);
        for (int e = -1; e <= 1; e += 2) {
            float x0 = 0.045f, y0 = 0.03f, x1 = x0 + 0.25f * (float) Math.cos(arm), y1 = y0 + 0.25f * (float) Math.sin(arm);
            float x2 = x1 + 0.34f * (float) Math.cos(hand), y2 = y1 + 0.34f * (float) Math.sin(hand);
            float[] near = Carpentry.dye(0x857E76, 1f), far = Carpentry.dye(0x55504C, 1f);
            quad(c, new float[][]{{x0 * e, y0, 0.11f}, {x1 * e, y1, 0.15f}, {x1 * e, y1, -0.06f}, {x0 * e, y0, -0.07f}}, near);
            quad(c, new float[][]{{x1 * e, y1, 0.15f}, {x2 * e, y2, 0.01f}, {x2 * e, y2, -0.05f}, {x1 * e, y1, -0.06f}}, far);
        }
    }

    private static void quad(Carpentry c, float[][] q, float[] hue) {
        float ax = q[1][0] - q[0][0], ay = q[1][1] - q[0][1], az = q[1][2] - q[0][2], bx = q[3][0] - q[0][0], by = q[3][1] - q[0][1], bz = q[3][2] - q[0][2];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) * (ny < 0f ? -1f : 1f);
        for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
            c.corner(q[i][0], q[i][1], q[i][2], nx / l, ny / l, nz / l, 0.3f, 0.2f, Carpentry.CAP + 0.5f, 0f, hue, 0f);
        }
    }

    /** One broad leaf from its stalk to its tip, lying across (nx, ny, nz); wings are cut the same way. */
    private static void blade(Carpentry c, float x0, float y0, float z0, float x1, float y1, float z1, float nx, float ny, float nz, float half, int hue) {
        float ax = x1 - x0, ay = y1 - y0, az = z1 - z0, sx = ay * nz - az * ny, sy = az * nx - ax * nz, sz = ax * ny - ay * nx, l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz) / half;
        sx /= l;
        sy /= l;
        sz /= l;
        float[] rgb = Carpentry.dye(hue, 1f);
        float[][] q = {{x0 - sx, y0 - sy, z0 - sz, 0f, -1f}, {x1 - sx, y1 - sy, z1 - sz, 1f, -1f}, {x1 + sx, y1 + sy, z1 + sz, 1f, 1f}, {x0 + sx, y0 + sy, z0 + sz, 0f, 1f}};
        for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
            c.corner(q[i][0], q[i][1], q[i][2], nx, ny, nz, q[i][3], q[i][4], Carpentry.LEAF + 0.4f, 0f, rgb, 0f);
        }
    }

    /** @param beats how many times its wings have gone up; {@code kind} which of the sorts it is */
    void butterfly(float x, float y, float z, float turned, float beats, int kind) {
        int f = Math.floorMod((int) Math.floor(beats * FLUTTER), FLUTTER), k = Math.floorMod(kind, WINGS.length);
        put(mesh(BUTTERFLY + k * FLUTTER + f, c -> {
            float up = 0.65f + 0.75f * (float) Math.cos(f * 2 * Math.PI / FLUTTER), cos = (float) Math.cos(up), sin = (float) Math.sin(up);
            c.log(0f, 0f, -0.07f, 0f, 0f, 0.07f, 0.009f, 0.012f, Carpentry.CAP, 0.4f, Carpentry.dye(0x2A2420, 1f), 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                blade(c, 0f, 0f, 0.02f, 0.15f * cos * e, 0.15f * sin, 0.10f, -sin * e, cos, 0f, 0.075f, WINGS[k]);
                blade(c, 0f, 0f, 0f, 0.11f * cos * e, 0.11f * sin, -0.09f, -sin * e, cos, 0f, 0.065f, WINGS[k]);
            }
        }), x, y, z, turned, 0.15f, 0f, 1f);
    }

    void bee(float x, float y, float z, float turned) {
        put(mesh(BEE, c -> {
            Wayside.ball(c, 0f, 0f, 0.055f, 0.034f, 0x5A4020);
            c.log(0f, 0f, 0.03f, 0f, -0.005f, -0.02f, 0.040f, 0.044f, Carpentry.CAP, 0.4f, Carpentry.dye(0xD8A028, 1f), 0f, 0f, 0f);
            c.log(0f, -0.005f, -0.02f, 0f, -0.01f, -0.045f, 0.044f, 0.040f, Carpentry.CAP, 0.4f, Carpentry.dye(0x2A2018, 1f), 0f, 0f, 0f);
            c.log(0f, -0.01f, -0.045f, 0f, -0.015f, -0.085f, 0.040f, 0.014f, Carpentry.CAP, 0.4f, Carpentry.dye(0xC89020, 1f), 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                blade(c, 0.01f * e, 0.035f, 0.02f, 0.10f * e, 0.065f, -0.03f, -0.3f * e, 0.95f, 0f, 0.028f, 0xE8EEF0);
            }
        }), x, y, z, turned, 0f, 0f, 0.75f);
    }

    /** One out of the water. @param nose how steeply it goes up, or down */
    void fish(float x, float y, float z, float turned, float nose) {
        put(mesh(FISH, c -> {
            float[] back = Carpentry.dye(0x5E7480, 1f), belly = Carpentry.dye(0xC8D0D0, 1f);
            c.log(0f, 0f, -0.16f, 0f, 0f, 0.05f, 0.030f, 0.075f, Carpentry.CAP, 0.4f, back, 0f, 0f, 0f);
            c.log(0f, 0f, 0.05f, 0f, -0.005f, 0.21f, 0.075f, 0.022f, Carpentry.CAP, 0.4f, back, 0f, 0f, 0f);
            c.log(0f, -0.022f, -0.12f, 0f, -0.024f, 0.16f, 0.040f, 0.050f, Carpentry.CAP, 0.5f, belly, 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                blade(c, 0f, 0f, -0.13f, 0f, 0.10f * e, -0.28f, 1f, 0f, 0f, 0.045f, 0x4A5C66);
            }
            blade(c, 0f, 0.05f, 0.05f, 0f, 0.14f, -0.06f, 1f, 0f, 0f, 0.04f, 0x4A5C66);
        }), x, y, z, turned, nose, 0f, 1.25f);
    }

    /** One who has died: a pale robe, two wings that beat slowly, a ring of gold over the head. */
    void soul(float x, float y, float z, float size, float lived) {
        int f = Math.floorMod((int) (lived * 9f), BEAT);
        put(mesh(SOUL + f, c -> {
            float[] robe = Carpentry.dye(0xFFFDF6, 1.25f), skin = Carpentry.dye(0xF6DCC4, 1.15f);
            c.log(0f, 0f, 0f, 0f, 0.52f, 0f, 0.19f, 0.075f, Carpentry.CAP, 0.4f, robe, 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                c.log(0.07f * e, 0.47f, 0f, 0.10f * e, 0.30f, 0.15f, 0.045f, 0.030f, Carpentry.CAP, 0.4f, robe, 0f, 0f, 0f);
                float up = 0.45f + 0.55f * (float) Math.cos(f * 2 * Math.PI / BEAT), cos = (float) Math.cos(up), sin = (float) Math.sin(up);
                for (int k = 0; k < 4; k++) {
                    // Four broad feathers to a wing, the lower ones shorter.
                    float l = 0.62f - 0.09f * k, a = up - 0.34f * k;
                    blade(c, 0.05f * e, 0.45f - 0.02f * k, -0.07f, (0.05f + l * (float) Math.cos(a)) * e, 0.45f + l * (float) Math.sin(a), -0.14f - 0.03f * k, 0f, 0.15f, 1f, 0.10f, 0xFFFFFF);
                }
            }
            Wayside.ball(c, 0f, 0.63f, 0f, 0.105f, 0xF4DCC6);
            Wayside.ball(c, 0f, 0.665f, -0.03f, 0.108f, 0xE2C27A);
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6, b = a + Math.PI / 6;
                c.log(0.12f * (float) Math.cos(a), 0.84f, 0.12f * (float) Math.sin(a), 0.12f * (float) Math.cos(b), 0.84f, 0.12f * (float) Math.sin(b), 0.014f, 0.014f, Carpentry.CAP, 0.5f, Carpentry.dye(0xFFDC6A, 1.4f), 0f, 0f, 0f);
            }
        }), x, y, z, (float) Math.PI + 0.785f, 0f, 0.06f * (float) Math.sin(lived * 2f), size);
    }

    /** Clinging to a trunk. @param turned towards the wood; {@code knock} how far its head is drawn in to it, 0..1 */
    void woodpecker(float x, float y, float z, float turned, float knock) {
        put(mesh(PECKS, c -> {
            float[] black = Carpentry.dye(0x24221F, 1f), white = Carpentry.dye(0xEEE8DA, 1f);
            c.log(0f, -0.11f, -0.055f, 0f, 0.07f, -0.060f, 0.040f, 0.060f, Carpentry.CAP, 0.4f, black, 0f, 0f, 0f);
            c.log(0f, -0.08f, -0.030f, 0f, 0.06f, -0.030f, 0.034f, 0.050f, Carpentry.CAP, 0.5f, white, 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                c.log(0.036f * e, 0.04f, -0.095f, 0.026f * e, -0.06f, -0.085f, 0.015f, 0.009f, Carpentry.CAP, 0.4f, white, 0f, 0f, 0f);
            }
            Wayside.ball(c, 0f, 0.115f, -0.050f, 0.045f, 0x24221F);
            Wayside.ball(c, 0f, 0.135f, -0.072f, 0.032f, 0xC8281E);
            c.log(0f, 0.115f, -0.02f, 0f, 0.110f, 0.055f, 0.014f, 0.004f, Carpentry.CAP, 0.4f, Carpentry.dye(0x6A6258, 1f), 0f, 0f, 0f);
            c.log(0f, -0.10f, -0.050f, 0f, -0.24f, -0.005f, 0.028f, 0.012f, Carpentry.CAP, 0.4f, black, 0f, 0f, 0f);
            Wayside.ball(c, 0f, -0.085f, -0.040f, 0.036f, 0xC8281E);
        }), x, y, z, turned, 0.28f - 0.30f * knock, 0f, 1.15f);
    }

    /** @param nose how steeply it climbs; {@code sits} up, with its tail along its back */
    void squirrel(float x, float y, float z, float turned, float nose, boolean sits) {
        put(mesh(sits ? SQUIRREL + 1 : SQUIRREL, c -> {
            float[] fur = Carpentry.dye(0x9A6440, 1f), pale = Carpentry.dye(0xEADCC4, 1f);
            float up = sits ? 0.13f : 0.02f, fore = sits ? 0.03f : 0.11f;
            c.log(0f, 0.065f, -0.07f, 0f, 0.075f + up, fore, 0.062f, 0.046f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
            c.log(0f, 0.045f, -0.04f, 0f, 0.055f + up, fore + 0.018f, 0.042f, 0.034f, Carpentry.CAP, 0.5f, pale, 0f, 0f, 0f);
            Wayside.ball(c, 0f, 0.115f + up, fore + 0.055f, 0.042f, 0x9A6440);
            c.log(0f, 0.108f + up, fore + 0.07f, 0f, 0.098f + up, fore + 0.115f, 0.026f, 0.011f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
            Wayside.ball(c, 0f, 0.066f, -0.075f, 0.062f, 0x9A6440);
            Wayside.ball(c, 0f, 0.075f + up, fore, 0.047f, 0x9A6440);
            float[][] tail = sits ? new float[][]{{0.06f, -0.12f}, {0.17f, -0.17f}, {0.29f, -0.14f}, {0.34f, -0.20f}} : new float[][]{{0.07f, -0.12f}, {0.11f, -0.22f}, {0.13f, -0.33f}, {0.11f, -0.42f}};
            for (int k = 0; k < 3; k++) {
                Wayside.ball(c, 0f, tail[k + 1][0], tail[k + 1][1], k == 2 ? 0.026f : 0.047f + 0.014f * k, 0xA87048);
                c.log(0f, tail[k][0], tail[k][1], 0f, tail[k + 1][0], tail[k + 1][1], 0.034f + 0.014f * k, k == 2 ? 0.020f : 0.048f + 0.014f * k, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
            }
            for (int e = -1; e <= 1; e += 2) {
                c.log(0.020f * e, 0.145f + up, fore + 0.045f, 0.028f * e, 0.195f + up, fore + 0.030f, 0.013f, 0.004f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
                c.log(0.035f * e, 0.045f, -0.06f, 0.045f * e, 0f, sits ? 0.02f : -0.10f, 0.030f, 0.014f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
                c.log(0.028f * e, 0.065f + up, fore, 0.022f * e, sits ? 0.12f : 0f, fore + 0.06f, 0.016f, 0.010f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
                Wayside.ball(c, 0.032f * e, 0.125f + up, fore + 0.080f, 0.008f, 0x141210);
            }
        }), x, y, z, turned, nose, 0f, 1.15f);
    }

    /** On the water. @param kind a drake, a duck, one not yet fledged; {@code dives} with its tail in the air */
    void duck(float x, float y, float z, float turned, int kind, float size, boolean dives) {
        put(mesh(DUCK + kind, c -> {
            int head = kind == 0 ? 0x1E5A40 : kind == 1 ? 0x8A6A48 : 0xE8CC60, flank = kind == 0 ? 0xC4C2BC : kind == 1 ? 0x9A7A54 : 0xDCC058;
            float[] body = Carpentry.dye(flank, 1f), back = Carpentry.dye(kind == 0 ? 0x8A8078 : kind == 1 ? 0x74583C : 0x8A7038, 1f), chest = Carpentry.dye(kind == 0 ? 0x6A3C28 : flank, 1f);
            c.log(0f, 0.035f, -0.15f, 0f, 0.045f, 0.08f, 0.060f, 0.098f, Carpentry.CAP, 0.4f, body, 0f, 0f, 0f);
            c.log(0f, 0.045f, 0.06f, 0f, 0.060f, 0.17f, 0.095f, 0.050f, Carpentry.CAP, 0.4f, chest, 0f, 0f, 0f);
            c.log(0f, 0.075f, -0.20f, 0f, 0.085f, 0.06f, 0.040f, 0.070f, Carpentry.CAP, 0.4f, back, 0f, 0f, 0f);
            c.log(0f, 0.060f, -0.15f, 0f, 0.115f, -0.26f, 0.048f, 0.010f, Carpentry.CAP, 0.4f, Carpentry.dye(kind == 0 ? 0x2A2826 : 0x84664A, 1f), 0f, 0f, 0f);
            c.log(0f, 0.09f, 0.14f, 0f, 0.20f, 0.175f, 0.040f, 0.034f, Carpentry.CAP, 0.4f, Carpentry.dye(head, 1f), 0f, 0f, 0f);
            if (kind == 0) {
                c.log(0f, 0.118f, 0.148f, 0f, 0.134f, 0.153f, 0.041f, 0.041f, Carpentry.CAP, 0.5f, Carpentry.dye(0xF4F0E6, 1f), 0f, 0f, 0f);
            }
            Wayside.ball(c, 0f, 0.225f, 0.190f, 0.050f, head);
            c.log(0f, 0.218f, 0.225f, 0f, 0.204f, 0.305f, 0.022f, 0.016f, Carpentry.CAP, 0.4f, Carpentry.dye(kind == 0 ? 0xD8B83C : 0xC08438, 1f), 0f, 0f, 0f);
            for (int e = -1; e <= 1; e += 2) {
                blade(c, 0.080f * e, 0.085f, 0.07f, 0.045f * e, 0.095f, -0.19f, 0.8f * e, 0.6f, 0f, 0.055f, kind == 0 ? 0xA8A49C : kind == 1 ? 0x7E6044 : 0xC0A048);
                Wayside.ball(c, 0.042f * e, 0.235f, 0.212f, 0.008f, 0x141210);
            }
        }), x, y, z, turned, dives ? -1.35f : 0f, 0f, size);
    }

    /** In the shallows, as still as a post; or its bill goes down like a spear. */
    void heron(float x, float y, float z, float turned, boolean stabs) {
        put(mesh(stabs ? HERON + 1 : HERON, c -> {
            float[] grey = Carpentry.dye(0x9AA4AC, 1f), white = Carpentry.dye(0xECEAE2, 1f), black = Carpentry.dye(0x2A2C30, 1f), bill = Carpentry.dye(0xD0A040, 1f), leg = Carpentry.dye(0x7A6A48, 1f);
            for (int e = -1; e <= 1; e += 2) {
                c.log(0.045f * e, 0f, 0.02f * e, 0.045f * e, 0.30f, -0.02f + 0.02f * e, 0.011f, 0.012f, Carpentry.CAP, 0.4f, leg, 0f, 0f, 0f);
                c.log(0.045f * e, 0.30f, -0.02f + 0.02f * e, 0.04f * e, 0.56f, 0.02f, 0.012f, 0.020f, Carpentry.CAP, 0.4f, leg, 0f, 0f, 0f);
                blade(c, 0.095f * e, 0.68f, 0.14f, 0.05f * e, 0.56f, -0.34f, 0.9f * e, 0.45f, 0f, 0.085f, 0x7E8890);
                blade(c, 0.07f * e, 0.60f, -0.12f, 0.03f * e, 0.52f, -0.38f, 0.9f * e, 0.45f, 0f, 0.050f, 0x34383E);
            }
            c.log(0f, 0.58f, -0.24f, 0f, 0.66f, 0.12f, 0.060f, 0.100f, Carpentry.CAP, 0.4f, grey, 0f, 0f, 0f);
            c.log(0f, 0.65f, 0.10f, 0f, 0.70f, 0.20f, 0.092f, 0.048f, Carpentry.CAP, 0.4f, white, 0f, 0f, 0f);
            float[][] neck = stabs ? new float[][]{{0.70f, 0.19f}, {0.62f, 0.33f}, {0.44f, 0.42f}, {0.25f, 0.47f}} : new float[][]{{0.70f, 0.19f}, {0.80f, 0.27f}, {0.94f, 0.20f}, {1.09f, 0.21f}};
            for (int k = 0; k < 3; k++) {
                c.log(0f, neck[k][0], neck[k][1], 0f, neck[k + 1][0], neck[k + 1][1], 0.044f - 0.005f * k, 0.039f - 0.005f * k, Carpentry.CAP, 0.4f, white, 0f, 0f, 0f);
                Wayside.ball(c, 0f, neck[k + 1][0], neck[k + 1][1], 0.038f - 0.004f * k, 0xECEAE2);
            }
            float hy = neck[3][0], hz = neck[3][1], by = stabs ? -0.24f : -0.035f, bz = stabs ? 0.08f : 0.25f;
            Wayside.ball(c, 0f, hy + 0.01f, hz + 0.02f, 0.043f, 0xECEAE2);
            c.log(0f, hy, hz + 0.02f, 0f, hy + by, hz + bz, 0.021f, 0.004f, Carpentry.CAP, 0.4f, bill, 0f, 0f, 0f);
            // The black plume from over the eye, down its nape.
            c.log(0f, hy + 0.045f, hz + 0.01f, 0f, hy + (stabs ? 0.14f : -0.01f), hz - 0.15f, 0.020f, 0.004f, Carpentry.CAP, 0.4f, black, 0f, 0f, 0f);
        }), x, y, z, turned, 0f, 0f, 0.95f);
    }

    void crown(float x, float y, float z, float turned) {
        put(mesh(CROWN, c -> {
            float[] gold = Carpentry.dye(0xF0C040, 1.25f);
            for (int k = 0; k < 10; k++) {
                double a = k * Math.PI / 5, b = a + Math.PI / 5;
                float ax = 0.15f * (float) Math.cos(a), az = 0.15f * (float) Math.sin(a), bx = 0.15f * (float) Math.cos(b), bz = 0.15f * (float) Math.sin(b);
                c.log(ax, 0f, az, bx, 0f, bz, 0.026f, 0.026f, Carpentry.CAP, 0.5f, gold, 0f, 0f, 0f);
                if (k % 2 == 0) {
                    c.log(ax, 0f, az, ax * 1.25f, 0.17f, az * 1.25f, 0.032f, 0.008f, Carpentry.CAP, 0.5f, gold, 0f, 0f, 0f);
                    Wayside.ball(c, ax * 1.27f, 0.185f, az * 1.27f, 0.026f, k == 0 ? 0xE03A3A : 0xF8E8B0);
                }
            }
        }), x, y, z, turned, 0f, 0f, 1f);
    }

    /** A leaf on its way down, turning over. */
    void leaf(float x, float y, float z, float spin, int kind, float size) {
        int k = Math.max(0, kind) % LEAVES.length;
        put(mesh(LEAF + k, c -> blade(c, 0f, 0f, -0.10f, 0f, 0f, 0.11f, 0f, 1f, 0f, 0.075f, LEAVES[k])), x, y, z, spin * 0.7f, spin * 1.3f, spin, size);
    }
}
