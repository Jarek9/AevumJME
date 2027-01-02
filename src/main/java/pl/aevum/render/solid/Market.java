package pl.aevum.render.solid;

/** The well, the stalls of a market and the monument. */
final class Market {

    private static final int GREY = 0xB2ADA2, WARM = 0xB6AA97, PALE = 0xC8C2B2, OAK = 0x94836A, BOARD = 0xA8967A, SHINGLE = 0x9C8E78, IRON = 0x86817A, GOLD = 0xD8B04C, BRONZE = 0xA8875C, HEMP = 0xB4A27A, WATER = 0x3E5C68;
    private static final float COUNTER = 1.32f, FRONT = 3.05f, BACK = 3.75f, LEVEL = 0.42f;
    private static final int[][] DYES = {{0xC0605A, 0xE6DEC8}, {0x5E86A8, 0xE8E2D0}, {0x7E9A5E, 0xE8E0C4}, {0xD0A850, 0xECE6D6}};

    private Market() {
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

    static void well(Carpentry c, float x, float z) {
        float g = 0f;
        // Flags laid round it, worn, grass between them.
        for (int k = 0; k < 19; k++) {
            float a = k * 6.2832f / 19f, h = hash(x + k, z, 402), d = 1.32f + 0.12f * h, px = x + cos(a) * d, pz = z + sin(a) * d;
            c.crag(px, 0f + 0.005f, pz, cos(a), sin(a), 0.27f, 0.055f, 0.235f, h, Carpentry.dye(h < 0.3f ? WARM : GREY, 0.84f + 0.3f * h), true);
            float b = a + 0.165f;
            for (int i = 0; i < 2; i++) {
                float e = 1.12f + 0.34f * i, gx = x + cos(b) * e, gz = z + sin(b) * e;
                c.leaf(gx, 0f, gz, cos(b * 7f), sin(b * 7f), 0.16f + 0.08f * h, 0.02f, 0.6f, 0.02f, h, Carpentry.dye(0x86965E, 1f));
            }
        }
        // The ring: four courses of stones breaking joint, and a coping.
        int round = 12;
        float mid = 0.83f, t = 0.125f;
        for (int r = 0; r < 4; r++) {
            for (int k = 0; k < round; k++) {
                float a = (k + r % 2 * 0.5f) * 6.2832f / round, h = hash(x + k, z + r, 403), half = mid * 3.1416f / round * 0.985f;
                c.block(x + cos(a) * (mid + 0.012f * h), g + 0.09f + 0.205f * r, z + sin(a) * (mid + 0.012f * h), v(-sin(a) * half * 1.09f, 0f, cos(a) * half * 1.09f), v(0f, 0.1f, 0f), v(cos(a) * t, 0f, sin(a) * t), h, Carpentry.dye(h < 0.3f ? WARM : GREY, 0.80f + 0.32f * h));
            }
        }
        for (int k = 0; k < 11; k++) {
            float a = (k + 0.3f) * 6.2832f / 11f, h = hash(x + k, z, 404), half = mid * 3.1416f / 11f * 1.05f;
            c.block(x + cos(a) * mid, g + 0.865f + 0.012f * h, z + sin(a) * mid, v(-sin(a) * half, 0f, cos(a) * half), v(0f, 0.062f, 0f), v(cos(a) * 0.175f, 0f, sin(a) * 0.175f), h, Carpentry.dye(PALE, 0.86f + 0.2f * h));
        }
        c.turned(x, g + LEVEL, z, new float[]{0.74f, 0.001f}, new float[]{0f, 0.004f}, 16, Carpentry.POOL + 0.4f, Carpentry.dye(WATER, 1f), 0f);
        // Two posts with their knees, the plates they carry and a shingled roof.
        float[] oak = Carpentry.dye(OAK, 1f);
        float eaves = 3.02f, ridge = 3.86f, run = 1.12f, slope = (ridge - eaves) / run;
        for (int e = -1; e <= 1; e += 2) {
            float pz = z + 0.86f * e;
            c.beam(x, g + 2.28f, pz, v(0.095f, 0f, 0f), v(0f, 1.36f, 0f), v(0f, 0f, 0.085f), 0.3f, oak);
            c.beam(x, g + eaves + 0.10f, pz, v(0f, 0.07f, 0f), v(0.98f, 0f, 0f), v(0f, 0f, 0.075f), 0.5f, oak);
            for (int f = -1; f <= 1; f += 2) {
                c.log(x + 0.06f * f, g + 2.40f, pz, x + 0.62f * f, g + eaves + 0.06f, pz, 0.052f, 0.052f, Carpentry.LOG, 0.4f, oak, 0f, 0f, 0f);
                c.log(x, g + ridge, z + 1.22f * e, x + (run + 0.05f) * f, g + eaves - 0.03f, z + 1.22f * e, 0.048f, 0.048f, Carpentry.PLANK, 0.4f, oak, 0f, 0f, 0f);
            }
            // The irons its axle turns in.
            c.log(x, g + 1.56f, pz - 0.115f * e, x, g + 1.56f, pz + 0.13f * e, 0.085f, 0.085f, Carpentry.CAP, 0.5f, Carpentry.dye(IRON, 0.8f), 0f, 0f, 0f);
        }
        for (int f = -1; f <= 1; f += 2) {
            for (int r = 0; r < 5; r++) {
                for (int k = 0; k < 9; k++) {
                    float h = hash(x + k + 9 * r, z + f, 405), out = run * (r + 0.52f) / 5f, along = -1.07f + 0.267f * k + (r % 2 == 0 ? 0f : 0.06f), half = run / 5f * 0.70f;
                    c.beam(x + out * f, g + ridge - out * slope + 0.035f + 0.014f * h, z + along, v(0f, 0f, 0.126f), v(half * f, -half * slope, 0f), v(0f, 0.017f, 0f), h, Carpentry.dye(SHINGLE, 0.74f + 0.44f * h));
                }
            }
        }
        c.beam(x, g + ridge + 0.075f, z, v(0.07f, 0f, 0f), v(0f, 0f, 1.24f), v(0f, 0.028f, 0f), 0.3f, oak);
        // A trough to water beasts at, and a pail set down by it.
        float tx = x + 1.42f, tz = z - 0.55f, tg = 0f;
        c.beam(tx, tg + 0.10f, tz, v(0.24f, 0f, 0f), v(0f, 0f, 0.62f), v(0f, 0.07f, 0f), 0.5f, Carpentry.dye(BOARD, 0.85f));
        for (int e = -1; e <= 1; e += 2) {
            c.beam(tx + 0.235f * e, tg + 0.30f, tz, v(0f, 0.16f, 0f), v(0f, 0f, 0.64f), v(0.030f, 0f, 0f), 0.3f, Carpentry.dye(BOARD, 0.95f));
            c.beam(tx, tg + 0.30f, tz + 0.60f * e, v(0f, 0.15f, 0f), v(0.21f, 0f, 0f), v(0f, 0f, 0.030f), 0.6f, Carpentry.dye(BOARD, 0.9f));
        }
        c.beam(tx, tg + 0.38f, tz, v(0.205f, 0f, 0f), v(0f, 0f, 0.57f), v(0f, 0.004f, 0f), 0.4f, Carpentry.dye(WATER, 1f));
        pail(c, x + 0.75f, 0f, z + 1.32f, true);
        // The drum with its crank, the bucket wound up under it.
        float[] iron = Carpentry.dye(IRON, 1f);
        float drum = g + 1.56f;
        c.log(x, drum, z - 0.72f, x, drum, z + 0.72f, 0.105f, 0.105f, Carpentry.LOG, 0.3f, Carpentry.dye(BOARD, 0.95f), 1f, 0f, 0f);
        for (int k = 0; k < 9; k++) {
            float at = z - 0.22f + 0.055f * k;
            c.log(x, drum, at - 0.028f, x, drum, at + 0.028f, 0.142f, 0.142f, Carpentry.ROPE, 0.1f * k, Carpentry.dye(HEMP, 0.9f + 0.02f * k), 0f, 0f, 0f);
        }
        c.log(x, drum, z + 0.70f, x, drum, z + 1.20f, 0.030f, 0.030f, Carpentry.CAP, 0.3f, iron, 0f, 0f, 0f);
        c.log(x, drum, z + 1.19f, x, drum + 0.30f, z + 1.19f, 0.030f, 0.028f, Carpentry.CAP, 0.3f, iron, 0f, 0f, 0f);
        c.log(x, drum + 0.29f, z + 1.17f, x, drum + 0.29f, z + 1.42f, 0.036f, 0.036f, Carpentry.LOG, 0.8f, Carpentry.dye(BOARD, 1.1f), 1f, 0f, 0f);
        c.log(x + 0.12f, drum, z, x + 0.12f, g + 1.20f, z, 0.020f, 0.020f, Carpentry.ROPE, 0.4f, Carpentry.dye(HEMP, 1f), 0f, 0f, 0f);
        pail(c, x + 0.12f, g + 0.66f, z, false);
    }

    static void pail(Carpentry c, float x, float y, float z, boolean full) {
        float[] iron = Carpentry.dye(IRON, 0.85f);
        for (int k = 0; k < 11; k++) {
            float a = k * 6.2832f / 11f, h = hash(k, 5f, 406);
            c.beam(x + cos(a) * 0.185f, y + 0.18f, z + sin(a) * 0.185f, v(-sin(a) * 0.054f, 0f, cos(a) * 0.054f), v(cos(a) * 0.022f, 0.18f, sin(a) * 0.022f), v(cos(a) * 0.014f, 0f, sin(a) * 0.014f), h, Carpentry.dye(BOARD, 0.82f + 0.3f * h));
        }
        c.turned(x, y + 0.06f, z, new float[]{0.194f, 0.198f}, new float[]{0f, 0.035f}, 14, Carpentry.CAP + 0.5f, iron, 0f);
        c.turned(x, y + 0.26f, z, new float[]{0.214f, 0.218f}, new float[]{0f, 0.035f}, 14, Carpentry.CAP + 0.5f, iron, 0f);
        c.turned(x, y + (full ? 0.29f : 0.03f), z, new float[]{0.185f, 0.001f}, new float[]{0f, 0.004f}, 12, (full ? Carpentry.POOL : Carpentry.LOG) + 0.4f, Carpentry.dye(full ? WATER : OAK, 0.8f), 0f);
        for (int k = 0; k < 6; k++) {
            float a = k * 3.1416f / 6f, b = a + 3.1416f / 6f;
            c.log(x, y + 0.33f + 0.27f * sin(a), z + 0.20f * cos(a), x, y + 0.33f + 0.27f * sin(b), z + 0.20f * cos(b), 0.012f, 0.012f, Carpentry.CAP, 0.4f, iron, 0f, 0f, 0f);
        }
    }

    static void face(Carpentry c, float[] p, float[] q, float[] r, float[] s, float x, float y, float z, float own, float[] rgb) {
        c.face(p, q, r, x, y, z, own, rgb);
        c.face(p, r, s, x, y, z, own, rgb);
    }

    /** Four faces that lean in, from half a width to another. */
    static void taper(Carpentry c, float x, float y, float z, float b, float t, float high, float own, float[] rgb) {
        float[][] lo = {v(x - b, y, z - b), v(x + b, y, z - b), v(x + b, y, z + b), v(x - b, y, z + b)};
        float[][] hi = {v(x - t, y + high, z - t), v(x + t, y + high, z - t), v(x + t, y + high, z + t), v(x - t, y + high, z + t)};
        for (int k = 0; k < 4; k++) {
            int j = (k + 1) % 4;
            face(c, lo[k], lo[j], hi[j], hi[k], x, y + high * 0.4f, z, own, rgb);
        }
        face(c, hi[0], hi[1], hi[2], hi[3], x, y, z, own, rgb);
    }

    static void monument(Carpentry c, float x, float z, int stage) {
        float g = 0f, y = g - 0.12f;
        // Three steps, every stone of them seen.
        float[] half = {1.38f, 1.12f, 0.88f};
        for (int r = 0; r < 3; r++) {
            float high = r == 0 ? 0.20f : 0.13f;
            int n = 4;
            for (int i = 0; i < n * n; i++) {
                if (r < 2 && i % n % 3 != 0 && i / n % 3 != 0) {
                    continue;
                }
                float w = half[r] / n, h = hash(x + i, z + r, 411);
                c.block(x + (i % n * 2 + 1 - n) * w, y + high, z + (i / n * 2 + 1 - n) * w, v(w * 0.985f, 0f, 0f), v(0f, high, 0f), v(0f, 0f, w * 0.985f), h, Carpentry.dye(h < 0.3f ? WARM : GREY, 0.86f + 0.26f * h));
            }
            y += high * 2f;
        }
        float[] pale = Carpentry.dye(PALE, 1f), grey = Carpentry.dye(GREY, 1.04f), gold = Carpentry.dye(GOLD, 1.05f), bronze = Carpentry.dye(BRONZE, 0.95f);
        // The die between two mouldings, a bronze plate with its writing on each side.
        c.block(x, y + 0.07f, z, v(0.72f, 0f, 0f), v(0f, 0.07f, 0f), v(0f, 0f, 0.72f), 0.2f, pale);
        c.block(x, y + 0.56f, z, v(0.60f, 0f, 0f), v(0f, 0.42f, 0f), v(0f, 0f, 0.60f), 0.6f, grey);
        c.block(x, y + 1.02f, z, v(0.67f, 0f, 0f), v(0f, 0.045f, 0f), v(0f, 0f, 0.67f), 0.3f, pale);
        c.block(x, y + 1.10f, z, v(0.74f, 0f, 0f), v(0f, 0.045f, 0f), v(0f, 0f, 0.74f), 0.7f, pale);
        for (int k = 0; k < 4; k++) {
            float nx = k == 0 ? 1f : k == 1 ? -1f : 0f, nz = k == 2 ? 1f : k == 3 ? -1f : 0f, ax = nz, az = -nx;
            int plate = c.corners();
            c.beam(x + nx * 0.612f, y + 0.56f, z + nz * 0.612f, v(ax * 0.42f, 0f, az * 0.42f), v(0f, 0.30f, 0f), v(nx * 0.016f, 0f, nz * 0.016f), 0.5f, bronze);
            for (int i = 0; i < 5; i++) {
                float w = i == 4 ? 0.18f : 0.32f - 0.03f * (i % 2), ly = y + 0.77f - 0.10f * i;
                c.beam(x + nx * 0.632f, ly, z + nz * 0.632f, v(0f, 0.014f, 0f), v(ax * w, 0f, az * w), v(nx * 0.006f, 0f, nz * 0.006f), 0.4f, gold);
            }
            for (int i = 0; i < 4; i++) {
                float u = i % 2 == 0 ? -0.37f : 0.37f, ly = y + 0.56f + (i < 2 ? -0.25f : 0.25f);
                c.log(x + nx * 0.62f + ax * u, ly, z + nz * 0.62f + az * u, x + nx * 0.65f + ax * u, ly, z + nz * 0.65f + az * u, 0.026f, 0.016f, Carpentry.CAP, 0.4f, gold, 0f, 0f, 0f);
            }
            c.gild(plate, 0.5f);
        }
        y += 1.145f;
        // The shaft, of six stones, each a little narrower; bands; a gilded point.
        float b0 = 0.44f, t0 = 0.25f, tall = 3.7f;
        boolean done = stage == Village.DONE, ruin = stage == Village.RUIN;
        int stones = stage == Village.WALLS ? 0 : stage == Village.RAFTERS ? 3 : ruin ? 2 : 6;
        for (int k = 0; k < stones; k++) {
            float h = hash(x + k, z, 412), lo = b0 + (t0 - b0) * k / 6f, hi = b0 + (t0 - b0) * (k + 1) / 6f;
            taper(c, x, y + tall * k / 6f, z, lo, hi, tall / 6f - 0.018f, h, Carpentry.dye(k % 2 == 0 ? PALE : GREY, 0.92f + 0.14f * h));
        }
        if (!done) {
            if (ruin) {
                broken(c, x, z);
            } else {
                staging(c, x, z, y + tall * stones / 6f);
            }
            return;
        }
        for (float at : new float[]{0.03f, 0.166f, 0.835f}) {
            float w = b0 + (t0 - b0) * at + 0.028f;
            int since = c.corners();
            c.block(x, y + tall * at, z, v(w, 0f, 0f), v(0f, 0.05f, 0f), v(0f, 0f, w), 0.4f, gold);
            c.gild(since, 0.8f);
        }
        c.block(x, y + tall + 0.02f, z, v(t0 + 0.075f, 0f, 0f), v(0f, 0.045f, 0f), v(0f, 0f, t0 + 0.075f), 0.4f, pale);
        int top = c.corners();
        taper(c, x, y + tall + 0.065f, z, t0 + 0.02f, 0.004f, 0.58f, 0.4f, gold);
        // A sun of gold over it, its rays all round.
        float sy = y + tall + 1.02f;
        for (int k = 0; k < 16; k++) {
            float p = k * 0.3927f, q = p + 0.3927f, far = k % 2 == 0 ? 0.52f : 0.40f;
            // Broad side to where one looks from.
            c.log(x + 0.707f * 0.23f * cos(p), sy + 0.23f * sin(p), z - 0.707f * 0.23f * cos(p), x + 0.707f * 0.23f * cos(q), sy + 0.23f * sin(q), z - 0.707f * 0.23f * cos(q), 0.048f, 0.048f, Carpentry.CAP, 0.4f, gold, 0f, 0f, 0f);
            c.log(x + 0.707f * 0.27f * cos(p), sy + 0.27f * sin(p), z - 0.707f * 0.27f * cos(p), x + 0.707f * far * cos(p), sy + far * sin(p), z - 0.707f * far * cos(p), 0.036f, 0.006f, Carpentry.CAP, 0.4f, gold, 0f, 0f, 0f);
        }
        Wayside.ball(c, x, sy, z, 0.15f, GOLD);
        c.gild(top, 1f);
        for (int k = 0; k < 4; k++) {
            // A bowl for fire on a post at each corner; what burns in them is lit by SolidWorld.
            float bx = x + BOWL * (k < 2 ? 1f : -1f), bz = z + BOWL * (k % 2 == 0 ? 1f : -1f);
            c.block(bx, 0.10f, bz, v(0.24f, 0f, 0f), v(0f, 0.12f, 0f), v(0f, 0f, 0.24f), 0.2f * k, grey);
            taper(c, bx, 0.20f, bz, 0.15f, 0.11f, 0.72f, 0.2f * k, pale);
            int bowl = c.corners();
            c.turned(bx, 0.92f, bz, new float[]{0.07f, 0.17f, 0.25f, 0.28f, 0.22f}, new float[]{0f, 0.04f, 0.14f, 0.22f, 0.20f}, c.plain ? 8 : 14, Carpentry.CAP + 0.4f, gold, 0f);
            c.gild(bowl, 0.9f);
            bowl = c.corners();
            c.turned(bx, 1.08f, bz, new float[]{0.20f, 0.02f}, new float[]{0f, 0.05f}, 8, Carpentry.CAP + 0.4f, Carpentry.dye(0x3A342E, 1f), 0f);
            c.kindle(bowl, Carpentry.COALS + 0.4f, 1f);
        }
        for (int k = 0; k < 2; k++) {
            // A sword cut into the two faces one sees, point down, in a wreath.
            float nx = k == 0 ? 1f : 0f, nz = 1f - nx, ax = nz, az = -nx;
            float in = (b0 - t0) / tall;
            sword(c, x, y, z, nx, nz, ax, az, b0, in, Carpentry.dye(BRONZE, 0.8f));
            for (int i = 0; i < 20; i++) {
                float a = i * 0.31416f, w = 0.20f, ly = y + 2.05f + w * sin(a), off = b0 - in * 2.05f + 0.02f - in * w * sin(a);
                c.leaf(x + nx * off + ax * w * cos(a), ly, z + nz * off + az * w * cos(a), nx * 0.5f - ax * sin(a), nz * 0.5f - az * sin(a), 0.12f, 0.034f, 0.05f * cos(a), 0f, 0.05f * i, Carpentry.dye(i % 3 == 0 ? 0x9AAE70 : 0x74905A, 1f));
            }
        }
        // Flowers people have left on the steps.
        Wayside.flowers(c, x + 1.02f, g + 0.52f, z + 0.35f, true);
        Wayside.flowers(c, x + 0.98f, g + 0.53f, z - 0.45f, false);
        Wayside.flowers(c, x - 0.30f, g + 0.53f, z + 1.00f, true);
        Wayside.flowers(c, x + 0.45f, g + 0.53f, z + 1.02f, false);
    }

    /** How far from the middle the bowls of fire stand, and how high the coals lie in them. */
    static final float BOWL = 1.52f, COALS_AT = 1.12f;

    /** Poles, planks and a crane about it while it goes up. */
    private static void staging(Carpentry c, float x, float z, float high) {
        float[] pole = Carpentry.dye(BOARD, 1.02f), rope = Carpentry.dye(HEMP, 1f);
        float r = 0.98f, top = high + 0.9f;
        for (int k = 0; k < 4; k++) {
            float px = k < 2 ? r : -r, pz = k % 2 == 0 ? r : -r;
            c.log(x + px, 0f, z + pz, x + px, top, z + pz, 0.055f, 0.045f, Carpentry.LOG, 0.2f * k, pole, 0f, 0.006f, 0f);
        }
        for (float y = 1.25f; y < top; y += 1.15f) {
            for (int e = -1; e <= 1; e += 2) {
                c.log(x - r - 0.15f, y, z + r * e, x + r + 0.15f, y, z + r * e, 0.042f, 0.040f, Carpentry.LOG, 0.3f, pole, 0f, 0f, 0f);
                c.log(x + r * e, y + 0.07f, z - r - 0.15f, x + r * e, y + 0.07f, z + r + 0.15f, 0.042f, 0.040f, Carpentry.LOG, 0.6f, pole, 0f, 0f, 0f);
                for (int k = 0; k < 2; k++) {
                    c.beam(x + (r - 0.10f - 0.21f * k) * e, y + 0.14f, z, v(0.10f, 0f, 0f), v(0f, 0f, r + 0.1f), v(0f, 0.022f, 0f), 0.3f * k + 0.1f, Carpentry.dye(BOARD, 0.95f + 0.12f * k));
                }
            }
            c.log(x - r, y - 1.1f, z + r, x + r, y, z + r, 0.032f, 0.030f, Carpentry.LOG, 0.7f, pole, 0f, 0f, 0f);
        }
        // The arm of the crane, and a stone on its way up.
        c.log(x - r, top - 0.1f, z, x + r + 0.95f, top + 0.45f, z, 0.060f, 0.050f, Carpentry.LOG, 0.4f, pole, 0f, 0f, 0f);
        float hx = x + r + 0.85f, hy = Math.max(0.9f, high * 0.55f);
        c.log(hx, top + 0.42f, z, hx, hy, z, 0.014f, 0.014f, Carpentry.ROPE, 0.4f, rope, 0f, 0f, 0f);
        c.block(hx, hy - 0.22f, z, v(0.24f, 0f, 0f), v(0f, 0.20f, 0f), v(0f, 0f, 0.24f), 0.5f, Carpentry.dye(PALE, 1f));
        for (int k = 0; k < 5; k++) {
            float h = hash(k, 3f, 414);
            c.block(x - 1.45f + 0.46f * (k % 3), 0.17f + 0.34f * (k / 3), z + 1.75f - 0.1f * h, v(0.21f, 0f, 0.02f), v(0f, 0.17f, 0f), v(-0.02f, 0f, 0.19f), h, Carpentry.dye(k % 2 == 0 ? PALE : GREY, 0.9f + 0.2f * h));
        }
    }

    /** The shaft lies beside its foot in pieces. */
    private static void broken(Carpentry c, float x, float z) {
        for (int k = 0; k < 9; k++) {
            float h = hash(k, 5f, 415), d = 1.15f + 0.22f * k, a = 0.5f + 0.35f * (h - 0.5f);
            c.crag(x + d * cos(a), 0.18f, z + d * sin(a), cos(h * 7), sin(h * 7), 0.40f - 0.025f * k, 0.27f, 0.30f, h, Carpentry.dye(k % 2 == 0 ? PALE : GREY, 0.82f + 0.2f * h), true);
        }
    }


    static void sword(Carpentry c, float x, float y, float z, float nx, float nz, float ax, float az, float b, float in, float[] rgb) {
        float[] at = {1.05f, 2.55f, 2.62f, 2.95f};
        float o0 = b - in * at[0] + 0.012f, o1 = b - in * at[1] + 0.012f, o3 = b - in * at[3] + 0.012f;
        c.log(x + nx * o0, y + at[0], z + nz * o0, x + nx * o1, y + at[1], z + nz * o1, 0.012f, 0.050f, Carpentry.CAP, 0.4f, rgb, 0f, 0f, 0f);
        c.log(x + nx * o1, y + at[1], z + nz * o1, x + nx * o3, y + at[3], z + nz * o3, 0.030f, 0.030f, Carpentry.CAP, 0.5f, rgb, 0f, 0f, 0f);
        c.log(x + nx * o1 - ax * 0.19f, y + at[2], z + nz * o1 - az * 0.19f, x + nx * o1 + ax * 0.19f, y + at[2], z + nz * o1 + az * 0.19f, 0.032f, 0.032f, Carpentry.CAP, 0.6f, rgb, 0f, 0f, 0f);
    }

    /** Four posts, a counter of boards with a cloth hung before it, and an awning in strips. */
    static void booth(Carpentry c, Carpentry under, float x, float z, float wide, int dye) {
        float g = 0f;
        float[] pole = Carpentry.dye(BOARD, 1.02f), rope = Carpentry.dye(HEMP, 1f);
        float[] one = Carpentry.dye(DYES[dye][0], 1f), two = Carpentry.dye(DYES[dye][1], 1f);
        for (int e = -1; e <= 1; e += 2) {
            float pz = z + (wide - 0.08f) * e, fx = x + 0.95f, bx = x - 0.72f;
            c.log(fx, 0f - 0.1f, pz, fx, g + FRONT, pz, 0.062f, 0.055f, Carpentry.LOG, 0.3f, pole, 0f, 0.006f, 0f);
            c.log(bx, 0f - 0.1f, pz, bx, g + BACK, pz, 0.062f, 0.055f, Carpentry.LOG, 0.6f, pole, 0f, 0.006f, 0f);
            c.log(bx - 0.1f, g + BACK - 0.03f, pz, fx + 0.1f, g + FRONT - 0.07f, pz, 0.042f, 0.042f, Carpentry.LOG, 0.5f, pole, 0f, 0f, 0f);
            // Trestles under the counter.
            float tz = z + (wide - 0.42f) * e;
            for (int f = -1; f <= 1; f += 2) {
                float lx = x + 0.32f + 0.42f * f;
                c.log(lx, 0f, tz, x + 0.32f + 0.14f * f, g + COUNTER - 0.05f, tz, 0.045f, 0.045f, Carpentry.LOG, 0.4f, pole, 0f, 0f, 0f);
            }
            c.log(x + 0.02f, g + 0.50f, tz, x + 0.62f, g + 0.50f, tz, 0.034f, 0.034f, Carpentry.LOG, 0.7f, pole, 0f, 0f, 0f);
            // A guy to a peg behind.
            float gx = x - 1.25f, gz = z + (wide + 0.18f) * e;
            c.log(bx, g + BACK - 0.04f, pz, gx, 0f, gz, 0.014f, 0.014f, Carpentry.ROPE, 0.4f, rope, 0f, 0f, 0f);
        }
        c.log(x + 0.95f, g + FRONT - 0.03f, z - wide - 0.06f, x + 0.95f, g + FRONT - 0.03f, z + wide + 0.06f, 0.046f, 0.046f, Carpentry.LOG, 0.2f, pole, 0f, 0f, 0f);
        c.log(x - 0.72f, g + BACK - 0.02f, z - wide - 0.06f, x - 0.72f, g + BACK - 0.02f, z + wide + 0.06f, 0.046f, 0.046f, Carpentry.LOG, 0.8f, pole, 0f, 0f, 0f);
        for (int k = 0; k < 5; k++) {
            float h = hash(x + k, z, 421);
            under.beam(x - 0.05f + 0.185f * k, g + COUNTER - 0.02f + 0.006f * h, z, v(0.088f, 0f, 0f), v(0f, 0f, wide - 0.14f), v(0f, 0.026f, 0f), h, Carpentry.dye(BOARD, 0.84f + 0.3f * h));
        }
        int folds = 18;
        for (int k = 0; k < folds; k++) {
            float z0 = z - wide + 0.16f + (2 * wide - 0.32f) * k / folds, z1 = z - wide + 0.16f + (2 * wide - 0.32f) * (k + 1) / folds, f0 = 0.045f * sin(k * 1.9f), f1 = 0.045f * sin((k + 1) * 1.9f), nz = (f0 - f1) / (z1 - z0), l = (float) Math.hypot(1f, nz);
            under.cloth(new float[][]{{x + 0.79f, g + COUNTER, z0, 0f, 0f}, {x + 0.79f, g + COUNTER, z1, 0.2f, 0f}, {x + 0.83f + f1, g + 0.48f, z1, 0.2f, 1f}, {x + 0.83f + f0, g + 0.48f, z0, 0f, 1f}}, 1f / l, 0.05f, nz / l, 0.3f, two);
        }
        int strips = Math.round(wide * 6f) | 1, down = 6;
        float over = wide + 0.14f;
        for (int k = 0; k < strips; k++) {
            float z0 = z - over + 2 * over * k / strips, z1 = z - over + 2 * over * (k + 1) / strips;
            float[] rgb = k % 2 == 0 ? one : two;
            for (int j = 0; j < down; j++) {
                float[] a = awning(j / (float) down), b = awning((j + 1) / (float) down);
                float dx = b[0] - a[0], dy = b[1] - a[1], l = (float) Math.hypot(dx, dy);
                c.cloth(new float[][]{{x + a[0], g + a[1], z0, 0f, a[0]}, {x + a[0], g + a[1], z1, 0.3f, a[0]}, {x + b[0], g + b[1], z1, 0.3f, b[0]}, {x + b[0], g + b[1], z0, 0f, b[0]}}, -dy / l, dx / l, 0f, 0.3f, rgb);
            }
            // A round scallop to each strip, bound with cord.
            float[] a = awning(1f);
            float mid = (z0 + z1) / 2f, half = (z1 - z0) / 2f;
            for (int j = 0; j < 4; j++) {
                float a0 = 3.1416f * j / 4f, a1 = 3.1416f * (j + 1) / 4f, y0 = -0.10f - 0.17f * sin(a0), y1 = -0.10f - 0.17f * sin(a1), p0 = mid - half * cos(a0), p1 = mid - half * cos(a1);
                c.cloth(new float[][]{{x + a[0], g + a[1], p0, 0f, 0f}, {x + a[0], g + a[1], p1, 0.1f, 0f}, {x + a[0] + 0.05f, g + a[1] + y1, p1, 0.1f, 0.3f}, {x + a[0] + 0.05f, g + a[1] + y0, p0, 0f, 0.3f}}, 0.98f, 0.15f, 0f, 0.3f, rgb);
                c.log(x + a[0] + 0.052f, g + a[1] + y0, p0, x + a[0] + 0.052f, g + a[1] + y1, p1, 0.012f, 0.012f, Carpentry.ROPE, 0.4f, Carpentry.dye(0xDCC078, 1f), 0f, 0f, 0f);
            }
        }
    }

    /** The awning from behind to the front: {across, up}. It sags between its rails. */
    static float[] awning(float t) {
        return new float[]{-0.88f + 2.02f * t, BACK + 0.06f + (FRONT - BACK - 0.06f) * t - 0.13f * 4f * t * (1f - t)};
    }

    /** What stands about a stall: sacks, a cask, a basket. */
    static void around(Carpentry c, float x, float z, float wide, int k) {
        float side = wide - 0.35f;
        sack(c, x + 1.12f, z - side, 0.95f, 0);
        sack(c, x + 1.20f, z - side + 0.44f, 0.80f, 1);
        float bx = x + 0.98f, bz = z + side + 0.12f;
        c.barrel(bx, 0f, bz, 0.27f, 0.78f, 0.4f, Carpentry.dye(BOARD, 0.95f), Carpentry.dye(IRON, 0.8f));
        // Spare goods in a crate, back out of the way.
        float cx = x - 0.45f, cz = z - side + 0.18f, cg = 0f;
        for (int r = 0; r < 3; r++) {
            for (int e = -1; e <= 1; e += 2) {
                c.beam(cx + 0.27f * e, cg + 0.09f + 0.17f * r, cz, v(0f, 0.07f, 0f), v(0f, 0f, 0.36f), v(0.018f, 0f, 0f), 0.2f * r, Carpentry.dye(BOARD, 0.9f));
                c.beam(cx, cg + 0.09f + 0.17f * r, cz + 0.36f * e, v(0f, 0.07f, 0f), v(0.28f, 0f, 0f), v(0f, 0f, 0.018f), 0.3f * r, Carpentry.dye(BOARD, 0.84f));
            }
        }
        for (int i = 0; i < 12; i++) {
            float h = hash(x + i, z, 422);
            Wayside.ball(c, cx - 0.17f + 0.115f * (i % 4), cg + 0.44f + 0.04f * h, cz - 0.24f + 0.24f * (i / 4), 0.075f, k % 2 == 0 ? 0xB8C078 : 0xC87A62);
        }
    }

    static void sack(Carpentry c, float x, float z, float size, int k) {
        float g = 0f;
        c.turned(x, g, z, new float[]{0.20f * size, 0.29f * size, 0.30f * size, 0.24f * size, 0.10f * size, 0.09f * size, 0.17f * size}, new float[]{0f, 0.08f * size, 0.34f * size, 0.60f * size, 0.72f * size, 0.76f * size, 0.88f * size}, 12, Carpentry.CLOTH + 0.4f,
                Carpentry.dye(k == 0 ? 0xCDBE98 : 0xBEAC84, 1f), 0.05f);
        c.turned(x, g + 0.715f * size, z, new float[]{0.108f * size, 0.108f * size}, new float[]{0f, 0.045f * size}, 9, Carpentry.ROPE + 0.4f, Carpentry.dye(0x8E7A52, 1f), 0f);
    }

    /** @param kind 0 food, 1 cloth and pots, 2 fish */
    static void goods(Carpentry c, float x, float z, float wide, int kind) {
        float y = 0f + COUNTER + 0.012f, rail = 0f + FRONT - 0.07f, span = 2 * wide - 0.5f;
        if (kind == 0) {
            float s = z - wide + 0.36f;
            for (int k = 0; k < 6; k++) {
                // Loaves, scored across.
                float lx = x + 0.12f + 0.30f * (k / 3), lz = s + 0.21f * (k % 3);
                c.log(lx - 0.13f, y + 0.055f, lz, lx, y + 0.075f, lz, 0.045f, 0.088f, Carpentry.CAP, 0.4f, Carpentry.dye(k % 2 == 0 ? 0xC89A66 : 0xBC8A58, 1f), 0f, 0f, 0f);
                c.log(lx, y + 0.075f, lz, lx + 0.13f, y + 0.055f, lz, 0.088f, 0.045f, Carpentry.CAP, 0.4f, Carpentry.dye(k % 2 == 0 ? 0xC89A66 : 0xBC8A58, 1f), 0f, 0f, 0f);
                for (int i = -1; i <= 1; i++) {
                    c.log(lx + 0.06f * i, y + 0.150f - 0.012f * Math.abs(i), lz - 0.05f, lx + 0.06f * i + 0.02f, y + 0.150f - 0.012f * Math.abs(i), lz + 0.05f, 0.012f, 0.012f, Carpentry.CAP, 0.5f, Carpentry.dye(0xE8D4A8, 1f), 0f, 0f, 0f);
                }
            }
            for (int k = 0; k < 3; k++) {
                float cz = s + 0.80f + 0.13f * (k == 2 ? 1f : 2f * k), cx = x + 0.30f, cy = y + (k == 2 ? 0.115f : 0f);
                c.turned(cx, cy, cz, new float[]{0.125f, 0.135f, 0.135f, 0.125f, 0.001f}, new float[]{0f, 0.02f, 0.095f, 0.112f, 0.114f}, 14, Carpentry.CAP + 0.4f, Carpentry.dye(0xE0B868, 1f), 0f);
            }
            tray(c, x + 0.32f, y, s + 1.42f, new int[]{0xC85A4C, 0xCC7058, 0xDCB060}, 0.060f);
            if (wide > 1.3f) {
                tray(c, x + 0.32f, y, s + 2.02f, new int[]{0x9CB262, 0xA8BC74, 0xDCD8BC}, 0.085f);
            }
            for (int k = 0; k < 8; k++) {
                float hz = z - span / 2f + span * k / 7f;
                for (int i = 0; i < 3; i++) {
                    if (k % 3 != 2) {
                        c.log(x + 0.95f, rail - 0.10f - 0.15f * i, hz, x + 0.97f, rail - 0.22f - 0.15f * i, hz + 0.02f, 0.036f, 0.036f, Carpentry.CAP, 0.4f, Carpentry.dye(0xA85C4A, 1f), 0f, 0f, 0f);
                    } else {
                        Wayside.ball(c, x + 0.95f + 0.03f * (i - 1), rail - 0.14f - 0.10f * i, hz, 0.055f, 0xD2A66C);
                    }
                }
            }
        } else if (kind == 1) {
            float s = z - wide + 0.34f;
            int[] bolts = {0x7A9A70, 0xCDA85C, 0x9A6484, 0x6A86B0, 0xD8CCB2, 0xBE6A58, 0x7E9A9A};
            for (int k = 0; k < 7; k++) {
                float bz = s + 0.20f * (k < 4 ? k : k - 3.5f), by = y + (k < 4 ? 0.092f : 0.262f);
                c.log(x + 0.02f, by, bz, x + 0.62f, by, bz, 0.092f, 0.092f, Carpentry.CLOTH, 0.12f * k, Carpentry.dye(bolts[k], 1f), 0f, 0f, 0f);
                c.log(x + 0.60f, by, bz, x + 0.625f, by, bz, 0.045f, 0.045f, Carpentry.CLOTH, 0.12f * k, Carpentry.dye(bolts[k], 0.7f), 0f, 0f, 0f);
            }
            int pots = wide > 1.3f ? 8 : 5;
            for (int k = 0; k < pots; k++) {
                float h = hash(x + k, z, 423), pz = s + 0.98f + 0.215f * k, px = x + 0.14f + 0.34f * (k & 1);
                float[] clay = Carpentry.dye(k % 3 == 0 ? 0xB4745A : k % 3 == 1 ? 0x93A084 : 0xCCAC82, 0.94f + 0.12f * h);
                float up = 0.24f + 0.10f * h;
                c.turned(px, y, pz, new float[]{0.055f, 0.105f, 0.115f, 0.055f, 0.050f, 0.070f}, new float[]{0f, up * 0.25f, up * 0.5f, up * 0.8f, up * 0.92f, up}, 12, Carpentry.CAP + 0.3f, clay, 0f);
                for (int i = 0; i < 4; i++) {
                    float a0 = -1.3f + 0.65f * i, a1 = a0 + 0.65f;
                    c.log(px + 0.075f + 0.075f * cos(a0), y + up * 0.65f + 0.075f * sin(a0), pz, px + 0.075f + 0.075f * cos(a1), y + up * 0.65f + 0.075f * sin(a1), pz, 0.014f, 0.014f, Carpentry.CAP, 0.3f, clay, 0f, 0f, 0f);
                }
            }
            for (int k = 0; k < 5; k++) {
                // Pans hung from the rail.
                float hz = z - span / 2f + span * k / 4f, r = 0.115f + 0.02f * (k % 2);
                float[] metal = Carpentry.dye(k % 2 == 0 ? 0xC68E62 : IRON, 1f);
                c.log(x + 0.95f, rail, hz, x + 0.95f, rail - 0.24f, hz, 0.013f, 0.016f, Carpentry.CAP, 0.4f, metal, 0f, 0f, 0f);
                c.log(x + 0.935f, rail - 0.24f - r, hz, x + 0.975f, rail - 0.24f - r, hz, r, r * 0.9f, Carpentry.CAP, 0.4f, metal, 0f, 0f, 0f);
            }
        } else {
            for (int k = 0; k < (wide > 1.3f ? 13 : 9); k++) {
                // The night's catch in a row on wet reeds.
                float h = hash(x + k, z, 424), fz = z - wide + 0.36f + 0.195f * k, long1 = 0.40f + 0.16f * h;
                float[] skin = Carpentry.dye(k % 3 == 0 ? 0xC4A884 : 0xA9B6BE, 0.92f + 0.2f * h);
                c.log(x + 0.06f, y + 0.045f, fz, x + 0.06f + long1 * 0.4f, y + 0.055f, fz, 0.030f, 0.062f, Carpentry.SCALES, h, skin, 0f, 0f, 0f);
                c.log(x + 0.06f + long1 * 0.4f, y + 0.055f, fz, x + 0.06f + long1, y + 0.035f, fz, 0.062f, 0.014f, Carpentry.SCALES, h, skin, 0f, 0f, 0f);
                for (int e = -1; e <= 1; e += 2) {
                    c.leaf(x + 0.04f + long1, y + 0.04f, fz, 0.85f, 0.5f * e, 0.12f, 0.030f, 0.02f, 0f, h, skin);
                }
            }
            for (int k = 0; k < 30; k++) {
                float h = hash(x + k, z, 425), fz = z - wide + 0.30f + (2 * wide - 0.6f) * k / 30f;
                c.leaf(x - 0.02f + 0.1f * h, y + 0.005f, fz, 1f, h - 0.5f, 0.72f, 0.03f, 0.03f, 0.03f, h, Carpentry.dye(0x8AA06A, 0.8f + 0.4f * h));
            }
            for (int k = 0; k < 6; k++) {
                float hz = z - span / 2f + span * k / 5f;
                c.log(x + 0.95f, rail, hz, x + 0.95f, rail - 0.10f, hz, 0.008f, 0.008f, Carpentry.ROPE, 0.4f, Carpentry.dye(HEMP, 1f), 0f, 0f, 0f);
                c.log(x + 0.95f, rail - 0.10f, hz, x + 0.95f, rail - 0.30f, hz, 0.018f, 0.055f, Carpentry.SCALES, 0.4f, Carpentry.dye(0xC09A72, 1f), 0f, 0f, 0f);
                c.log(x + 0.95f, rail - 0.30f, hz, x + 0.95f, rail - 0.48f, hz, 0.055f, 0.022f, Carpentry.SCALES, 0.5f, Carpentry.dye(0xC09A72, 1f), 0f, 0f, 0f);
            }
        }
    }

    static void tray(Carpentry c, float x, float y, float z, int[] rgb, float r) {
        for (int e = -1; e <= 1; e += 2) {
            c.beam(x + 0.30f * e, y + 0.055f, z, v(0f, 0.055f, 0f), v(0f, 0f, 0.27f), v(0.014f, 0f, 0f), 0.4f, Carpentry.dye(BOARD, 0.85f));
            c.beam(x, y + 0.055f, z + 0.26f * e, v(0f, 0.055f, 0f), v(0.30f, 0f, 0f), v(0f, 0f, 0.014f), 0.6f, Carpentry.dye(BOARD, 0.9f));
        }
        int n = r > 0.07f ? 9 : 20, wide = r > 0.07f ? 3 : 5;
        for (int k = 0; k < n; k++) {
            float h = hash(x + k, z, 426);
            Wayside.ball(c, x - 0.22f + 0.44f * (k / wide) / Math.max(1f, n / wide - 1f), y + 0.09f + 0.035f * h, z - 0.18f + 0.36f * (k % wide) / (wide - 1f), r, rgb[(int) (h * 2.99f)]);
        }
    }
}
