package pl.aevum.render.solid;

/** A shrine, and the small things people leave at it. */
final class Wayside {

    private static final int GREY = 0xB2ADA2, WARM = 0xB6AA97, OAK = 0x94836A, BOARD = 0xA8967A, SHINGLE = 0x9C8E78, IRON = 0x86817A, GOLD = 0xD8B04C, WAX = 0xF0E6CC, BARK = 0x92806A, CHAR = 0x2A2622;
    private static final float FX = 0.92388f, FZ = 0.38268f, SX = 0.38268f, SZ = -0.92388f;

    private Wayside() {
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

    static float[] across(float k) {
        return new float[]{SX * k, 0f, SZ * k};
    }

    static float[] up(float k) {
        return new float[]{0f, k, 0f};
    }

    static float[] forward(float k) {
        return new float[]{FX * k, 0f, FZ * k};
    }

    static void shrine(Carpentry c, Carpentry under, float g) {
        float x = 0f, z = 0f, low = g;
        for (int q = 0; q < 8; q++) {
            low = Math.min(low, 0f);
        }
        // On the brink of a fall it stands on the edge, and not on a tower.
        low = Math.max(low, g - 1.2f);
        // Three steps of dressed stone, each laid of several.
        float[] half = {1.02f, 0.78f, 0.56f};
        float y = low - 0.12f;
        for (int r = 0; r < 3; r++) {
            float high = r == 0 ? (g - low) / 2f + 0.20f : 0.15f;
            for (int i = 0; i < 9; i++) {
                float a = (i % 3 - 1) * half[r] * 0.667f, b = (i / 3 - 1) * half[r] * 0.667f, h = hash(x + i, z + r, 301);
                c.block(x + SX * a + FX * b, y + high, z + SZ * a + FZ * b, across(half[r] * 0.327f), up(high), forward(half[r] * 0.327f), h, Carpentry.dye(h < 0.3f ? WARM : GREY, 0.88f + 0.24f * h));
            }
            y += high * 2f;
        }
        float[] oak = Carpentry.dye(OAK, 1f);
        // The post, a collar at its foot, knees under the box, ribbons tied round it.
        c.beam(x, y + 0.80f, z, across(0.135f), up(0.82f), forward(0.135f), 0.3f, oak);
        c.block(x, y + 0.07f, z, across(0.24f), up(0.09f), forward(0.24f), 0.5f, Carpentry.dye(GREY, 1.05f));
        int[] ribbon = {0xB84840, 0xE4DCC6, 0x54789E};
        for (int k = 0; k < 3; k++) {
            float ry = y + 0.52f + 0.13f * k;
            float[] dye = Carpentry.dye(ribbon[k], 1f);
            for (int e = -1; e <= 1; e += 2) {
                c.beam(x + SX * 0.142f * e, ry, z + SZ * 0.142f * e, up(0.030f), forward(0.15f), across(0.006f), 0.5f, dye);
                c.beam(x + FX * 0.142f * e, ry, z + FZ * 0.142f * e, up(0.030f), across(0.15f), forward(0.006f), 0.5f, dye);
            }
            c.leaf(x + FX * 0.15f + SX * 0.10f, ry, z + FZ * 0.15f + SZ * 0.10f, SX * 0.8f + FX * 0.6f, SZ * 0.8f + FZ * 0.6f, 0.26f, 0.035f, 0.02f, 0.30f, 0.4f, dye);
        }
        float b0 = y + 1.62f;
        for (int k = 0; k < 4; k++) {
            float ax = k < 2 ? SX * (k * 2 - 1) : FX * ((k - 2) * 2 - 1), az = k < 2 ? SZ * (k * 2 - 1) : FZ * ((k - 2) * 2 - 1);
            c.log(x + ax * 0.10f, b0 - 0.46f, z + az * 0.10f, x + ax * 0.42f, b0 - 0.02f, z + az * 0.42f, 0.050f, 0.050f, Carpentry.LOG, 0.2f * k, oak, 0f, 0f, 0f);
        }
        // The box: a floor, a back, two sides; open in front under an arch.
        under.beam(x, b0, z, forward(0.42f), across(0.56f), up(0.045f), 0.4f, Carpentry.dye(BOARD, 0.95f));
        for (int k = 0; k < 4; k++) {
            float a = -0.39f + 0.26f * k, h = hash(x, z + k, 302);
            under.beam(x + SX * a - FX * 0.34f, b0 + 0.55f, z + SZ * a - FZ * 0.34f, across(0.125f), up(0.52f), forward(0.025f), h, Carpentry.dye(BOARD, 0.80f + 0.3f * h));
        }
        under.beam(x - FX * 0.305f, b0 + 0.55f, z - FZ * 0.305f, across(0.47f), up(0.50f), forward(0.006f), 0.5f, Carpentry.dye(0x40547C, 1f));
        for (int e = -1; e <= 1; e += 2) {
            for (int k = 0; k < 2; k++) {
                under.beam(x + SX * 0.51f * e + FX * (-0.17f + 0.33f * k), b0 + 0.55f, z + SZ * 0.51f * e + FZ * (-0.17f + 0.33f * k), forward(0.16f), up(0.52f), across(0.025f), 0.3f + 0.3f * k, Carpentry.dye(BOARD, 0.9f + 0.1f * k));
            }
            under.beam(x + SX * 0.49f * e + FX * 0.36f, b0 + 0.55f, z + SZ * 0.49f * e + FZ * 0.36f, across(0.055f), up(0.55f), forward(0.05f), 0.6f, oak);
            for (int k = 0; k < 3; k++) {
                // The arch, in three pieces a side.
                double a0 = Math.PI / 2 * k / 3, a1 = Math.PI / 2 * (k + 1) / 3;
                float x0 = 0.45f * (float) Math.cos(a0) * e, y0 = 0.72f + 0.30f * (float) Math.sin(a0), x1 = 0.45f * (float) Math.cos(a1) * e, y1 = 0.72f + 0.30f * (float) Math.sin(a1);
                under.log(x + SX * x0 + FX * 0.37f, b0 + y0, z + SZ * x0 + FZ * 0.37f, x + SX * x1 + FX * 0.37f, b0 + y1, z + SZ * x1 + FZ * 0.37f, 0.045f, 0.045f, Carpentry.PLANK, 0.4f, Carpentry.dye(BOARD, 1.1f), 0f, 0f, 0f);
            }
        }
        // She who is carved there, in a blue cloak, gold about her head.
        under.turned(x, b0 + 0.04f, z, new float[]{0.19f, 0.20f, 0.15f, 0.13f, 0.05f}, new float[]{0f, 0.10f, 0.35f, 0.48f, 0.56f}, 12, Carpentry.CAP + 0.3f, Carpentry.dye(0x5878B0, 1f), 0f);
        under.beam(x + FX * 0.135f, b0 + 0.28f, z + FZ * 0.135f, across(0.055f), up(0.22f), forward(0.05f), 0.5f, Carpentry.dye(0xEAE2D0, 1f));
        ball(under, x + FX * 0.02f, b0 + 0.665f, z + FZ * 0.02f, 0.095f, 0xE4BE98);
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6, d = a + Math.PI / 6;
            float r = 0.165f;
            under.log(x + SX * r * (float) Math.cos(a) - FX * 0.05f, b0 + 0.68f + r * (float) Math.sin(a), z + SZ * r * (float) Math.cos(a) - FZ * 0.05f, x + SX * r * (float) Math.cos(d) - FX * 0.05f, b0 + 0.68f + r * (float) Math.sin(d),
                    z + SZ * r * (float) Math.cos(d) - FZ * 0.05f, 0.016f, 0.016f, Carpentry.CAP, 0.5f, Carpentry.dye(GOLD, 1.05f), 0f, 0f, 0f);
        }
        // The roof, of shingles, wide enough to keep the rain off her, and an iron cross.
        float eaves = b0 + 1.08f, ridge = eaves + 0.62f, run = 0.80f, slope = (ridge - eaves) / run;
        for (int e = -1; e <= 1; e += 2) {
            for (int r = 0; r < 4; r++) {
                for (int k = 0; k < 5; k++) {
                    float h = hash(x + k + 9 * r, z + e, 303), out = run * (r + 0.55f) / 4f, along = -0.52f + 0.26f * k + (r % 2 == 0 ? 0f : 0.05f), half2 = run / 4f * 0.68f;
                    c.beam(x + SX * out * e + FX * along, ridge - out * slope + 0.03f + 0.012f * h, z + SZ * out * e + FZ * along, forward(0.122f), new float[]{SX * half2 * e, -half2 * slope, SZ * half2 * e}, up(0.016f), h, Carpentry.dye(SHINGLE, 0.78f + 0.4f * h));
                }
            }
            for (int d = -1; d <= 1; d += 2) {
                c.log(x + FX * 0.66f * d, ridge + 0.02f, z + FZ * 0.66f * d, x + SX * (run + 0.03f) * e + FX * 0.66f * d, eaves - 0.01f, z + SZ * (run + 0.03f) * e + FZ * 0.66f * d, 0.040f, 0.040f, Carpentry.PLANK, 0.4f, oak, 0f, 0f, 0f);
            }
        }
        c.beam(x, ridge + 0.07f, z, across(0.055f), forward(0.70f), up(0.025f), 0.3f, oak);
        c.log(x, ridge + 0.05f, z, x, ridge + 0.62f, z, 0.024f, 0.020f, Carpentry.CAP, 0.4f, Carpentry.dye(IRON, 1.2f), 0f, 0f, 0f);
        c.log(x - SX * 0.17f, ridge + 0.42f, z - SZ * 0.17f, x + SX * 0.17f, ridge + 0.42f, z + SZ * 0.17f, 0.020f, 0.020f, Carpentry.CAP, 0.4f, Carpentry.dye(IRON, 1.2f), 0f, 0f, 0f);
        // Flowers in a jar on the upper step, and more at the foot.
        flowers(c, x + SX * 0.40f + FX * 0.38f, y, z + SZ * 0.40f + FZ * 0.38f, true);
        for (int k = 0; k < 3; k++) {
            float a = 0.75f - 0.7f * k, px = x + SX * a + FX * 1.22f, pz = z + SZ * a + FZ * 1.22f;
            flowers(c, px, 0f, pz, false);
        }
    }

    static void ball(Carpentry c, float x, float y, float z, float r, int rgb) {
        c.turned(x, y - r, z, new float[]{r * 0.05f, r * 0.62f, r, r * 0.80f, r * 0.05f}, new float[]{0f, r * 0.25f, r, r * 1.6f, r * 2f}, 9, Carpentry.CAP + 0.4f, Carpentry.dye(rgb, 1f), 0f);
    }

    static void flowers(Carpentry c, float x, float y, float z, boolean jar) {
        if (jar) {
            c.turned(x, y, z, new float[]{0.075f, 0.11f, 0.095f, 0.065f, 0.08f}, new float[]{0f, 0.09f, 0.17f, 0.21f, 0.24f}, 10, Carpentry.CAP + 0.3f, Carpentry.dye(0xB07A58, 1f), 0f);
            y += 0.22f;
        }
        int[] bloom = {0xE6CC5C, 0xCC5A50, 0xEEEAE0, 0x9A70BC};
        for (int k = 0; k < 9; k++) {
            float a = k * 2.4f, q = 0.17f * (float) Math.sqrt((k + 0.5f) / 9f), h = hash(x + k, z, 304), hx = x + (float) Math.cos(a) * q, hz = z + (float) Math.sin(a) * q, high = 0.24f + 0.14f * h;
            c.log(x + (hx - x) * 0.3f, y - 0.03f, z + (hz - z) * 0.3f, hx, y + high, hz, 0.009f, 0.007f, Carpentry.ROPE, h, Carpentry.dye(0x7C9858, 1f), 0f, 0f, 0f);
            for (int p = 0; p < 5; p++) {
                float b = p * 1.2566f + h * 6f;
                c.leaf(hx, y + high, hz, (float) Math.cos(b), (float) Math.sin(b), 0.055f, 0.022f, 0.02f, 0f, 0.5f, Carpentry.dye(bloom[(k + (int) (h * 3)) & 3], 1f));
            }
        }
    }
}
