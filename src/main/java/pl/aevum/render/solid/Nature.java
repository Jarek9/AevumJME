package pl.aevum.render.solid;

/** Boulders, mushrooms, and the hurdles and the trough of a fold. */
final class Nature {

    private static final int GREY = 0xBEB9AE, WARM = 0xBFB5A6, DARK = 0xA39F97, POLE = 0x9A8B74;
    private static final int RAIL = 0x8E7C64, STONE = 0x928D82, HAY = 0xB6A87C, THATCH = 0x958869, WATER = 0x3E5C68;

    private Nature() {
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

    static float[] dye(float own, float shade) {
        return Carpentry.dye(own < 0.30f ? WARM : own < 0.82f ? GREY : DARK, shade);
    }

    /** One of the great stones: whole, split by the frost, in slabs one on another, or sunk with others about it. */
    static void boulder(Carpentry c, float x, float z, int variant, float s) {
        float g = 0f, own = hash(x, z, 121), a = own * 6.28f, fx = (float) Math.cos(a), fz = (float) Math.sin(a);
        float[] rgb = dye(own, 0.86f + 0.22f * hash(x, z, 122));
        switch (variant & 3) {
            case 0:
                c.crag(x, g + 0.62f * s, z, fx, fz, 1.22f * s, 1.16f * s, 1.05f * s, own, rgb, true);
                break;
            case 1: {
                float o = 0.52f * s;
                c.crag(x + fx * o, g + 0.40f * s, z + fz * o, fx, fz, 1.30f * s, 0.98f * s, 0.74f * s, own, rgb, true);
                c.crag(x - fx * o * 1.15f, g + 0.28f * s, z - fz * o * 1.15f, fx * 0.96f - fz * 0.28f, fz * 0.96f + fx * 0.28f, 1.12f * s, 0.74f * s, 0.70f * s, own * 0.8f + 0.1f, rgb, true);
                break;
            }
            case 2: {
                float up = 0f;
                for (int k = 0; k < 3; k++) {
                    float h = hash(x + k, z, 123), high = (0.46f - 0.05f * k) * s, wide = (1.25f - 0.20f * k) * s, t = a + 0.5f * (h - 0.5f);
                    c.crag(x + 0.16f * s * (h - 0.5f), g + 0.20f * s + up, z + 0.16f * s * (0.5f - h), (float) Math.cos(t), (float) Math.sin(t), wide, high, wide * 0.84f, h, dye(own, 0.86f + 0.22f * h), true);
                    up += high * 1.36f;
                }
                break;
            }
            default:
                c.crag(x, g + 0.28f * s, z, fx, fz, 1.45f * s, 0.86f * s, 1.15f * s, own, rgb, true);
                c.crag(x + fx * 1.15f * s, 0f + 0.22f * s, z + fz * 1.15f * s, fz, fx, 0.62f * s, 0.55f * s, 0.55f * s, own * 0.7f + 0.2f, dye(own, 1f), false);
        }
        // What has broken off lies about the foot, more of it downhill.
        float dx = 0f - 0f, dz = 0f - 0f, l = Math.max(0.8f, (float) Math.hypot(dx, dz));
        int n = 3 + (int) (3.9f * hash(x, z, 124));
        for (int k = 0; k < n; k++) {
            float h = hash(x + k, z, 125), t = (float) (k * 2.39996 + own * 9), d = (1.25f + 0.65f * h) * s, r = (0.11f + 0.17f * hash(x, z + k, 126)) * s;
            float px = x + (float) Math.cos(t) * d + dx / l * 0.45f, pz = z + (float) Math.sin(t) * d + dz / l * 0.45f;
            c.crag(px, 0f + r * 0.30f, pz, (float) Math.cos(h * 7), (float) Math.sin(h * 7), r * 1.2f, r * 0.85f, r, h, dye(own, 0.80f + 0.35f * h), false);
        }
    }

    static void mushrooms(Carpentry c, float x, float z, float own, boolean red) {
        int n = 2 + (int) (own * 4f);
        for (int k = 0; k < n; k++) {
            float h = hash(x + k, z, 21), d = k == 0 ? 0f : 0.13f + 0.16f * h;
            double a = k * 2.4 + own * 9;
            float mx = x + (float) Math.cos(a) * d, mz = z + (float) Math.sin(a) * d, g = 0f, high = 0.09f + 0.10f * h, r = 0.055f + 0.055f * h;
            c.log(mx, g - 0.02f, mz, mx + 0.02f * (h - 0.5f), g + high, mz, 0.026f, 0.018f, Carpentry.ROPE, own, Carpentry.dye(0xE8DEC8, 1f), 0f, 0f, 0f);
            c.cap(mx + 0.02f * (h - 0.5f), g + high - 0.01f, mz, r, r * (0.55f + 0.3f * (1f - h)), h, Carpentry.dye(red ? 0xC2321E : 0x9A6A3C, 0.9f + 0.2f * h), red ? 1f : 0f);
        }
    }

    /** Two rods of it lie so near the ground that the soil would stain them black; so none is stained. Peeled wood: bark is half dark wherever it stands upright. */
    static void hurdle(Carpentry c, float ax, float az, float bx, float bz, float own) {
        float ga = 0f, gb = 0f, dx = bx - ax, dz = bz - az, l = Math.max(1e-3f, (float) Math.hypot(dx, dz));
        float ox = -dz / l * 0.035f, oz = dx / l * 0.035f;
        for (int q = 0; q < 5; q++) {
            float y = 0.14f + 0.165f * q, h = hash(ax + q, az, 13);
            c.log(ax + dx * 0.03f, ga + y, az + dz * 0.03f, ax + dx * 0.97f, gb + y + 0.02f * (h - 0.5f), az + dz * 0.97f, 0.024f, 0.021f, Carpentry.PILE, h, Carpentry.dye(RAIL, 0.85f + 0.3f * h), 0f, 0.008f, -9f);
        }
        for (int q = 0; q < 3; q++) {
            float t = 0.07f + 0.43f * q, g = ga + (gb - ga) * t;
            c.log(ax + dx * t + ox, g + 0.04f, az + dz * t + oz, ax + dx * t + ox, g + 0.90f, az + dz * t + oz, 0.026f, 0.022f, Carpentry.PILE, own, Carpentry.dye(RAIL, 1f), 0f, 0f, -9f);
        }
        c.log(ax + dx * 0.1f + ox * 1.6f, ga + 0.12f, az + dz * 0.1f + oz * 1.6f, ax + dx * 0.9f + ox * 1.6f, gb + 0.80f, az + dz * 0.9f + oz * 1.6f, 0.020f, 0.018f, Carpentry.PILE, own, Carpentry.dye(RAIL, 0.95f), 0f, 0f, -9f);
    }

    /** Boards nailed into a long box on two blocks, with water in it. */
    static void trough(Carpentry c, float mx, float mz, float ax, float az) {
        float g = 0f, bx = -az, bz = ax;
        float[] wood = Carpentry.dye(0x86725A, 0.95f);
        for (int e = -1; e <= 1; e += 2) {
            c.plank(mx + bx * 0.17f * e, g + 0.30f, mz + bz * 0.17f * e, bx, bz, ax, az, 0.018f, 0.85f, 0.115f, 0f, 0.4f, wood, 0f);
            c.plank(mx + ax * 0.85f * e, g + 0.30f, mz + az * 0.85f * e, ax, az, bx, bz, 0.018f, 0.19f, 0.125f, 0f, 0.6f, wood, 0f);
            c.log(mx + ax * 0.55f * e - bx * 0.24f, g + 0.09f, mz + az * 0.55f * e - bz * 0.24f, mx + ax * 0.55f * e + bx * 0.24f, g + 0.09f, mz + az * 0.55f * e + bz * 0.24f, 0.095f, 0.09f, Carpentry.LOG, 0.5f,
                    Carpentry.dye(0x7C6A52, 1f), 0f, 0f, 0f);
        }
        c.plank(mx, g + 0.355f, mz, bx, bz, ax, az, 0.155f, 0.83f, 0.004f, 0f, 0.5f, Carpentry.dye(WATER, 1f), 0f, Carpentry.POOL);
    }
}
