package pl.aevum.render.solid;

/** A camp fire, a bonfire and a table set for a feast. */
final class Hearth {

    private static final int GREY = 0xA8A298, WARM = 0xB09E88, CHAR = 0x3A342E, BARK = 0x92806A, POLE = 0xA8987C, IRON = 0x56524C, HEMP = 0xC4B48E, OAK = 0x94836A, BOARD = 0xB09C7C, LINEN = 0xECE4D0, EAR = 0xE2C272, HUSK = 0xC8A860, LEAF = 0x7E9660;
    static final float ROUND = 0.95f, STACK = 2.6f;
    private static final float TOP = 1.27f, LONG = 1.68f, BROAD = 0.56f;

    private Hearth() {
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

    private static float[] v(float x, float y, float z) {
        return new float[]{x, y, z};
    }

    /** A patch of ash, grey in the middle and black about it, in a ring of stones if there are any. */
    static void hearth(Carpentry c, float r, int stones, float size) {
        float[] black = Carpentry.dye(0x6A6058, 1f), grey = Carpentry.dye(0xC0BAB2, 1f);
        int n = 20;
        for (int q = 0; q < 4; q++) {
            for (int k = 0; k < n; k++) {
                for (int[] t : new int[][]{{0, 0}, {0, 1}, {1, 1}, {0, 0}, {1, 1}, {1, 0}}) {
                    int i = (k + t[1]) % n;
                    float u = (q + t[0]) / 4f, a = i * 6.2832f / n, d = r * u * (1f + 0.10f * (hash(i, 1f, 742) - 0.5f) * u);
                    c.corner(d * cos(a), 0.13f - 0.15f * u * u, d * sin(a), 0.25f * u * cos(a), 0.97f, 0.25f * u * sin(a), d * cos(a), d * sin(a), Carpentry.SOIL + 0.4f, 9f, u < 0.6f ? grey : black, 0f);
                }
            }
        }
        for (int k = 0; k < stones; k++) {
            float a = k * 6.2832f / stones, h = hash(k, 2f, 742), s = size * (0.9f + 0.5f * h);
            c.crag(r * cos(a), s * 0.45f, r * sin(a), cos(a), sin(a), s * 1.5f, s * 0.95f, s * 1.1f, h, Carpentry.dye(h < 0.35f ? WARM : GREY, 0.66f + 0.36f * h), false);
        }
    }

    /** Wood laid in a star, its inner ends burnt; or only those ends, alight. */
    static void billets(Carpentry c, int n, float far, boolean alight) {
        for (int k = 0; k < n; k++) {
            float a = k * 6.2832f / n + 0.3f, h = hash(k, 3f, 743), y = 0.13f + 0.10f * (k % 3) / 2f, r = 0.066f + 0.02f * h;
            float ix = 0.10f * cos(a + 0.9f), iz = 0.10f * sin(a + 0.9f), mx = 0.40f * cos(a), mz = 0.40f * sin(a);
            int since = c.corners();
            if (alight) {
                c.log(ix, y + 0.17f, iz, mx, y + 0.07f, mz, r * 1.04f, r * 1.05f, Carpentry.LOG, h, Carpentry.dye(CHAR, 1f), 0f, 0.01f, 0f);
                c.kindle(since, Carpentry.COALS + h * 0.98f, 0.9f);
            } else {
                c.log(ix, y + 0.17f, iz, mx, y + 0.07f, mz, r, r, Carpentry.LOG, h, Carpentry.dye(CHAR, 1.1f), 0f, 0.01f, 0f);
                c.log(mx, y + 0.07f, mz, far * cos(a), y, far * sin(a), r, r * 1.05f, Carpentry.LOG, h, Carpentry.dye(BARK, 0.80f + 0.3f * h), 0f, 0.01f, 0f);
            }
        }
    }

    static void embers(Carpentry c, int n, float far, float size) {
        for (int k = 0; k < n; k++) {
            float a = k * 2.39996f, d = far * (float) Math.sqrt((k + 0.5f) / n), h = hash(k, 5f, 744), s = size * (0.75f + 0.6f * h);
            int since = c.corners();
            c.crag(d * cos(a), 0.12f + 0.06f * h, d * sin(a), 1f, 0f, s * 1.2f, s * 0.8f, s, h, Carpentry.dye(CHAR, 1f), false);
            c.kindle(since, Carpentry.COALS + h * 0.98f, 1f);
        }
    }

    /** The bonfire: lengths laid crosswise and others stood up against them, black where it has caught. */
    static void stack(Carpentry c) {
        for (int row = 0; row < 5; row++) {
            for (int k = -1; k <= 1; k++) {
                float h = hash(row, k, 751), half = 0.78f - 0.07f * row, y = 0.18f + 0.23f * row, off = 0.44f * k * (1f - 0.09f * row), r = 0.105f + 0.02f * h;
                float[] rgb = Carpentry.dye(row < 3 ? CHAR : BARK, 0.9f + 0.4f * h);
                if (row % 2 == 0) {
                    c.log(-half, y, off, half, y, off, r, r * 0.95f, Carpentry.LOG, h, rgb, 0f, 0.006f, 0f);
                } else {
                    c.log(off, y, -half, off, y, half, r, r * 0.95f, Carpentry.LOG, h, rgb, 0f, 0.006f, 0f);
                }
            }
        }
        for (int k = 0; k < 15; k++) {
            float a = k * 2.39996f, h = hash(k, 2f, 751), foot = ROUND * (0.92f + 0.12f * h), high = STACK * (0.70f + 0.30f * hash(k, 3f, 751)), mid = 0.42f, r = 0.088f + 0.03f * h;
            float fx = foot * cos(a), fz = foot * sin(a), tx = -0.10f * cos(a), tz = -0.10f * sin(a), mx = fx + (tx - fx) * mid, my = high * mid, mz = fz + (tz - fz) * mid;
            c.log(fx, 0f, fz, mx, my, mz, r, r * 0.92f, Carpentry.LOG, h, Carpentry.dye(CHAR, 1f + 0.4f * h), 0f, 0.006f, 0f);
            c.log(mx, my, mz, tx, high, tz, r * 0.92f, r * 0.80f, Carpentry.LOG, h, Carpentry.dye(BARK, 0.72f + 0.34f * h), 0f, 0.006f, 0f);
        }
        for (int k = 0; k < 40; k++) {
            // Faggots of brushwood about the foot.
            float a = k * 2.39996f, h = hash(k, 6f, 751), d = ROUND * (0.85f + 0.25f * h), b = a + 1.3f + h;
            c.log(d * cos(a), 0.05f + 0.25f * h, d * sin(a), d * cos(a) + 0.34f * cos(b), 0.14f + 0.35f * h, d * sin(a) + 0.34f * sin(b), 0.018f, 0.007f, Carpentry.ROPE, h, Carpentry.dye(0x6E5E4C, 0.8f + 0.4f * h), 0f, 0f, 0f);
        }
    }

    /** A board on trestles, its length along z, benches to both sides of it, and the feast set out. */
    static void table(Carpentry c) {
        float[] leg = Carpentry.dye(OAK, 0.95f), linen = Carpentry.dye(LINEN, 1f), red = Carpentry.dye(0xC0685A, 1f);
        for (int e = -1; e <= 1; e += 2) {
            for (int k = -1; k <= 1; k += 2) {
                c.log(0.46f * k, -0.1f, 1.20f * e, 0.12f * k, TOP - 0.07f, 1.20f * e, 0.054f, 0.048f, Carpentry.PILE, 0.4f, leg, 0f, 0f, -99f);
                c.log(1.02f * e, -0.1f, 1.30f * k, 1.02f * e, 0.64f, 1.24f * k, 0.056f, 0.052f, Carpentry.PILE, 0.5f, leg, 0f, 0f, -99f);
            }
            c.log(-0.42f, TOP - 0.07f, 1.20f * e, 0.42f, TOP - 0.07f, 1.20f * e, 0.050f, 0.050f, Carpentry.LOG, 0.7f, leg, 1f, 0f, 0f);
            c.beam(1.02f * e, 0.67f, 0f, v(0.18f, 0f, 0f), v(0f, 0f, 1.60f), v(0f, 0.042f, 0f), 0.3f + 0.3f * e, Carpentry.dye(BOARD, 0.94f));
        }
        c.log(0f, 0.45f, -1.20f, 0f, 0.45f, 1.20f, 0.040f, 0.040f, Carpentry.LOG, 0.3f, leg, 1f, 0f, 0f);
        for (int k = 0; k < 4; k++) {
            float h = hash(k, 1f, 761);
            c.beam(-0.42f + 0.28f * k, TOP - 0.02f, 0.03f * (h - 0.5f), v(0.135f, 0f, 0f), v(0f, 0f, LONG), v(0f, 0.026f, 0f), h, Carpentry.dye(BOARD, 0.88f + 0.25f * h));
        }
        // A runner of linen down it and over the ends, with a red border.
        float y = TOP + 0.012f, w = 0.33f;
        c.cloth(new float[][]{{-w, y, -LONG - 0.01f, 0f, 0f}, {w, y, -LONG - 0.01f, 0.6f, 0f}, {w, y, LONG + 0.01f, 0.6f, 3f}, {-w, y, LONG + 0.01f, 0f, 3f}}, 0f, 1f, 0f, 0.3f, linen);
        for (int e = -1; e <= 1; e += 2) {
            float z = (LONG + 0.012f) * e, low = (LONG + 0.05f) * e;
            c.cloth(new float[][]{{-w, y, z, 0f, 0f}, {w, y, z, 0.6f, 0f}, {w, y - 0.36f, low, 0.6f, 0.4f}, {-w, y - 0.36f, low, 0f, 0.4f}}, 0f, 0.1f, e, 0.3f, linen);
            c.cloth(new float[][]{{-w, y - 0.36f, low, 0f, 0f}, {w, y - 0.36f, low, 0.6f, 0f}, {w, y - 0.42f, low + 0.005f * e, 0.6f, 0.1f}, {-w, y - 0.42f, low + 0.005f * e, 0f, 0.1f}}, 0f, 0.1f, e, 0.3f, red);
        }
        y += 0.004f;
        for (int k = 0; k < 4; k++) {
            // Loaves, scored.
            float z = -1.42f + 0.24f * k, x = 0.13f * ((k & 1) * 2 - 1), h = hash(k, 2f, 761);
            c.mound(x, y - 0.02f, z, 0.8f, 0.6f, 0.18f, 0.12f, 0.15f, h, Carpentry.dye(0xC89C68, 1f), Carpentry.dye(0xB88A58, 1f), 1f, Carpentry.CAP);
            for (int i = -1; i <= 1; i++) {
                c.log(x + 0.07f * i - 0.03f, y + 0.120f, z - 0.03f, x + 0.07f * i + 0.03f, y + 0.120f, z + 0.05f, 0.011f, 0.011f, Carpentry.CAP, 0.4f, Carpentry.dye(0xEAD6AC, 1f), 0f, 0f, 0f);
            }
        }
        c.turned(0.02f, y, -0.46f, new float[]{0.165f, 0.175f, 0.175f, 0.16f, 0.001f}, new float[]{0f, 0.02f, 0.11f, 0.13f, 0.132f}, 18, Carpentry.CAP + 0.4f, Carpentry.dye(0xE8C476, 1f), 0f);
        roast(c, 0f, y, 0.20f);
        for (int i = 0; i < 2; i++) {
            jug(c, 0.05f - 0.14f * i, y, 0.86f + 0.42f * i, i == 0 ? 0xB47A5C : 0x9A8A6A);
        }
        for (int i = 0; i < 10; i++) {
            float z = -1.36f + 0.68f * (i >> 1), x = (i & 1) == 0 ? 0.42f : -0.42f, h = hash(i, 3f, 761);
            c.turned(x, y - 0.012f, z, new float[]{0.055f, 0.105f, 0.112f, 0.095f, 0.02f}, new float[]{0f, 0.035f, 0.062f, 0.055f, 0.030f}, 12, Carpentry.CAP + h, Carpentry.dye(0xC0A47C, 0.9f + 0.2f * h), 0f);
            mug(c, x * 0.97f, y - 0.012f, z + 0.22f, i % 3 == 0);
        }
        // Ears of corn and poppies strewn down the middle.
        for (int i = 0; i < 14; i++) {
            float h = hash(i, 4f, 761), z = -1.5f + 3.0f * i / 13f, x = (i % 2 == 0 ? 0.24f : -0.24f) + 0.05f * h, a = h * 9f;
            c.log(x - 0.07f * cos(a), y + 0.014f, z - 0.07f * sin(a), x + 0.07f * cos(a), y + 0.020f, z + 0.07f * sin(a), 0.010f, 0.026f, Carpentry.ROPE, h, Carpentry.dye(EAR, 1f), 0f, 0f, 0f);
            if (i % 4 == 1) {
                Wayside.ball(c, x, y + 0.022f, z + 0.09f, 0.026f, i % 8 == 1 ? 0xD05A4C : 0x6A86C4);
            }
        }
        c.barrel(0.35f, 0f, LONG + 0.62f, 0.33f, 0.86f, 0.4f, Carpentry.dye(0xB49A76, 1f), Carpentry.dye(IRON, 1.1f));
        c.log(0.66f, 0.26f, LONG + 0.62f, 0.80f, 0.25f, LONG + 0.62f, 0.026f, 0.022f, Carpentry.PILE, 0.4f, Carpentry.dye(0xD0B88E, 1f), 0f, 0f, -99f);
    }

    static void roast(Carpentry c, float x, float y, float z) {
        // A roast on its platter, apples about it.
        c.turned(x, y, z, new float[]{0.20f, 0.30f, 0.31f, 0.27f, 0.02f}, new float[]{0f, 0.02f, 0.04f, 0.034f, 0.026f}, 20, Carpentry.CAP + 0.6f, Carpentry.dye(0xB8A07C, 1f), 0f);
        float[] meat = Carpentry.dye(0xB07448, 1f), dark = Carpentry.dye(0x9A6440, 1f);
        c.mound(x, y + 0.01f, z, 0f, 1f, 0.24f, 0.155f, 0.23f, 0.4f, meat, dark, 1f, Carpentry.CAP);
        for (int e = -1; e <= 1; e += 2) {
            c.log(x + 0.09f * e, y + 0.10f, z + 0.12f, x + 0.13f * e, y + 0.17f, z + 0.27f, 0.056f, 0.026f, Carpentry.CAP, 0.5f, meat, 0f, 0f, 0f);
            c.log(x + 0.13f * e, y + 0.17f, z + 0.27f, x + 0.14f * e, y + 0.20f, z + 0.33f, 0.016f, 0.020f, Carpentry.CAP, 0.4f, Carpentry.dye(0xECE2CC, 1f), 0f, 0f, 0f);
            c.log(x + 0.13f * e, y + 0.13f, z - 0.10f, x + 0.16f * e, y + 0.10f, z + 0.06f, 0.040f, 0.022f, Carpentry.CAP, 0.5f, dark, 0f, 0f, 0f);
        }
        for (int i = 0; i < 9; i++) {
            float a = i * 0.698f;
            Wayside.ball(c, x + 0.225f * cos(a), y + 0.068f, z + 0.265f * sin(a), 0.044f, i % 3 == 0 ? 0xB4C068 : 0xC8584A);
        }
    }

    static void jug(Carpentry c, float x, float y, float z, int rgb) {
        float[] clay = Carpentry.dye(rgb, 1f);
        c.turned(x, y, z, new float[]{0.075f, 0.120f, 0.128f, 0.075f, 0.060f, 0.078f, 0.060f}, new float[]{0f, 0.06f, 0.14f, 0.25f, 0.30f, 0.345f, 0.335f}, 14, Carpentry.CAP + 0.4f, clay, 0f);
        for (int i = 0; i < 5; i++) {
            float a = -1.35f + 0.54f * i, b = a + 0.54f;
            c.log(x + 0.075f + 0.085f * cos(a), y + 0.21f + 0.095f * sin(a), z, x + 0.075f + 0.085f * cos(b), y + 0.21f + 0.095f * sin(b), z, 0.016f, 0.016f, Carpentry.CAP, 0.4f, clay, 0f, 0f, 0f);
        }
    }

    static void mug(Carpentry c, float x, float y, float z, boolean foams) {
        float[] wood = Carpentry.dye(0xB49468, 1f);
        c.turned(x, y, z, new float[]{0.052f, 0.056f, 0.050f, 0.046f}, new float[]{0f, 0.125f, 0.125f, 0.095f}, 11, Carpentry.CAP + 0.4f, wood, 0f);
        c.turned(x, y + 0.03f, z, new float[]{0.057f, 0.058f}, new float[]{0f, 0.018f}, 11, Carpentry.CAP + 0.5f, Carpentry.dye(IRON, 1.2f), 0f);
        c.turned(x, y + (foams ? 0.122f : 0.10f), z, new float[]{0.049f, 0.030f, 0.001f}, new float[]{0f, foams ? 0.018f : 0.001f, foams ? 0.022f : 0.002f}, 10, Carpentry.CAP + 0.3f, Carpentry.dye(foams ? 0xF0EAD8 : 0xB88848, 1f), 0f);
        for (int i = 0; i < 4; i++) {
            float a = -1.2f + 0.6f * i, b = a + 0.6f;
            c.log(x, y + 0.065f + 0.038f * sin(a), z + 0.052f + 0.030f * cos(a), x, y + 0.065f + 0.038f * sin(b), z + 0.052f + 0.030f * cos(b), 0.009f, 0.009f, Carpentry.CAP, 0.4f, wood, 0f, 0f, 0f);
        }
    }

    static void ear(Carpentry c, float x, float y, float z, float dx, float dy, float dz, float len, float h) {
        float[] gold = Carpentry.dye(h < 0.4f ? HUSK : EAR, 0.9f + 0.2f * h);
        c.log(x, y, z, x + dx * len * 0.35f, y + dy * len * 0.35f, z + dz * len * 0.35f, 0.022f, 0.042f, Carpentry.ROPE, h, gold, 0f, 0f, 0f);
        c.log(x + dx * len * 0.35f, y + dy * len * 0.35f, z + dz * len * 0.35f, x + dx * len, y + dy * len, z + dz * len, 0.042f, 0.010f, Carpentry.ROPE, h, gold, 0f, 0f, 0f);
    }
}
