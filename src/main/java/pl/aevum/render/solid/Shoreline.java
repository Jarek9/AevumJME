package pl.aevum.render.solid;

/**
 * What belongs by the water: boats, a jetty with its barrels and baskets of
 * fish, nets hung up to dry; and what the sea has left, weed and shells,
 * bleached trunks, the ribs of a boat that did not come home.
 *
 * Every one is made standing at nought, on level ground or afloat; Scenery
 * says where they go.
 */
final class Shoreline {

    /** Length of a boat and of a jetty, in the measure they are made in. */
    private static final float LENGTH = 2.1f, WIDTH = 0.74f, SHEER = 0.64f, KEEL = 0.20f, FLOOR = 0.20f;
    private static final int[] WOOD = {0xA48C6C, 0x9A8262, 0xAE9676, 0x927A5C};
    private static final int RIM = 0x7E684C, DARK = 0x4C4238, HEMP = 0xC4B48E, IRON = 0x6E6A64, OAR = 0xB8A07A;
    private static final int PLANK = 0xA8967A, PILE = 0x6E5E4C, STAVE = 0x86643E, WICKER = 0xA5854E, POLE = 0x8E7658, NET = 0x6A6250, FISH = 0xB4BEC4;
    private static final int BLEACHED = 0xB9B2A4, OLD = 0x8F8474, WEED = 0x7C7A4E, KELP = 0x6E6240, SHELL = 0xEADFCB, PINK = 0xDDB9A8, STAR = 0xC07850;
    private static final float WIDE = 0.82f;

    private Shoreline() {
    }

    /** A jetty: it goes out along z from a bank a little over the water, which is at nought. */
    private static final class Jetty {
        final float x, z = 0f, ox = 0f, oz = 1f, length, deck = 0.50f, water = 0f;

        /** @param own its own number, which its boards are cut by */
        Jetty(float own, float length) {
            x = own;
            this.length = length;
        }

        float[] at(float out, float aside) {
            return new float[]{-aside, out};
        }
    }

    private static float hash(float a, float b, int k) {
        return Hash.of(a, b, k);
    }

    private static float deckAt(Jetty j, float out) {
        float k = Math.max(0f, Math.min(1f, out / 1.4f));
        return 0.22f + (j.deck - 0.22f) * k;
    }

    // ------------------------------------------------------------- one of each

    /** Afloat, its bow along x, the water at nought. */
    static void boat(Carpentry c) {
        hull(c, LENGTH, WIDTH, false);
        gear(c);
    }

    /** Hauled out and turned over. */
    static void keelUp(Carpentry c) {
        hull(c, LENGTH, WIDTH, true);
        turnOver(c);
    }

    static void jetty(Carpentry c, int which) {
        draw(c, new Jetty(which * 0.37f + 0.1f, 5.6f + 1.2f * which));
    }

    static void rack(Carpentry c, int which) {
        nets(c, which * 0.41f + 0.2f);
    }

    /** They lie along x, the sea toward +z. */
    static void wrack(Carpentry c, int which) {
        weed(c, new float[]{0f, 0f, 0f, 1f, 0.15f + 0.24f * which}, which);
    }

    static void trunk(Carpentry c, int which) {
        timber(c, new float[]{0f, 0f, 0f, 1f, 0.12f + 0.27f * which}, which);
    }

    static void wreck(Carpentry c) {
        wreck(c, new float[]{0f, 0f, 0f, 1f, 0.43f}, 3);
    }

    /** Rocks the swell washes about, dark to where it reaches. */
    static void rocks(Carpentry c, int which) {
        int n = 2 + which % 3;
        for (int k = 0; k < n; k++) {
            float h = hash(k, which, 182), a = h * 40f, d = k == 0 ? 0f : 1.5f + 0.7f * h, r = k == 0 ? 0.95f + 0.45f * h : 0.35f + 0.35f * h, high = r * (0.75f + 0.55f * hash(which, k, 183));
            int since = c.corners();
            c.crag((float) Math.cos(a) * d, high * 0.18f, (float) Math.sin(a) * d, (float) Math.cos(a), (float) Math.sin(a), r * 1.15f, high * 1.1f, r, h, Carpentry.dye(h < 0.4f ? 0xAEA290 : 0xAAA69C, 0.82f + 0.3f * h), k == 0);
            c.soak(since, 0f);
        }
    }

    // -------------------------------------------------------------- the making

    /** Half the breadth at so far along, -1 the stern .. 1 the bow: pointed before, fuller aft. */
    private static float half(float u, float wide) {
        return wide * (float) Math.pow(Math.max(0, 1 - Math.pow(Math.abs(u), u > 0 ? 1.8 : 2.8)), 0.62);
    }
    private static float sheer(float u) {
        return SHEER + 0.24f * u * u * Math.abs(u);
    }
    /** A point of the shell: so far along, so far down from the rim (0..1) and so far in from the outside. */
    private static float[] shell(float u, float t, float length, float wide, int side, float in) {
        double th = Math.PI / 2 * Math.min(1f, t);
        float h = half(u, wide), c = (float) Math.cos(th), s = (float) Math.sin(th), top = sheer(u), x = Math.max(0f, h * (float) Math.pow(c, 0.85) - in * c);
        return new float[]{u * length * (1f - in * 0.3f), top - (top + KEEL * (1f - 0.5f * u * u)) * (float) Math.pow(s, 0.85) + in * s, side * x};
    }
    private static void quad(Carpentry c, float[] a, float[] b, float[] d, float[] e, float ox, float oy, float oz, float u0, float u1, float own, float[] rgb) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = e[0] - a[0], vy = e[1] - a[1], vz = e[2] - a[2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l < 1e-7f) {
            return;
        }
        l = nx * ox + ny * oy + nz * oz < 0f ? -l : l;
        float[][] p = {a, b, d, a, d, e};
        float[] u = {u0, u1, u1, u0, u1, u0}, v = {-1f, -1f, 1f, -1f, 1f, 1f};
        for (int k = 0; k < 6; k++) {
            c.corner(p[k][0], p[k][1], p[k][2], nx / l, ny / l, nz / l, u[k], v[k], Carpentry.PLANK + own, 9f, rgb, 0f);
        }
    }
    /** Strakes lapped one over the next and riveted, ribs, a floor, a rim and posts at both ends. */
    private static void hull(Carpentry c, float length, float wide, boolean over) {
        int along = 16, strakes = 6;
        float[] rim = Carpentry.dye(RIM, 1f), dark = Carpentry.dye(DARK, 1f), iron = Carpentry.dye(IRON, 1.2f);
        for (int side = -1; side <= 1; side += 2) {
            for (int j = 0; j < strakes; j++) {
                float t0 = j / (float) strakes, t1 = (j + 1) / (float) strakes, own = hash(j, side, 601);
                float[] rgb = Carpentry.dye(WOOD[(int) (own * 3.99f)], 0.92f + 0.16f * hash(j, side, 602)), inner = Carpentry.dye(WOOD[(int) (own * 3.99f)], 0.80f);
                for (int i = 0; i < along; i++) {
                    float u0 = -1f + 2f * i / along, u1 = -1f + 2f * (i + 1) / along;
                    // Each stands off a little at its lower edge, over the one below.
                    float[] a = shell(u0, t0, length, wide, side, 0.028f), b = shell(u1, t0, length, wide, side, 0.028f), d = shell(u1, t1 + 0.02f, length, wide, side, 0f), e = shell(u0, t1 + 0.02f, length, wide, side, 0f);
                    quad(c, a, b, d, e, 0f, -0.35f - t0, side, u0 * length, u1 * length, own * 0.9f, rgb);
                    if (j < strakes - 1) {
                        // Its lower edge, in shadow.
                        float[] f = shell(u1, t1 + 0.02f, length, wide, side, 0.03f), g = shell(u0, t1 + 0.02f, length, wide, side, 0.03f);
                        quad(c, e, d, f, g, 0f, -1f, 0f, u0 * length, u1 * length, 0.2f, dark);
                    }
                    if (t0 < 0.75f && !over) {
                        float[] ia = shell(u0, t0, length, wide, side, 0.055f), ib = shell(u1, t0, length, wide, side, 0.055f), id = shell(u1, t1, length, wide, side, 0.055f), ie = shell(u0, t1, length, wide, side, 0.055f);
                        quad(c, ia, ib, id, ie, 0f, 0.6f, -side, u0 * length, u1 * length, own * 0.9f, inner);
                    }
                    if (i % 2 == 1 && j < strakes - 1 && Math.abs(u0) < 0.93f) {
                        float[] n = shell(u0, t1 - 0.03f, length, wide, side, 0f);
                        c.log(n[0], n[1], n[2] - side * 0.01f, n[0], n[1] - 0.006f, n[2] + side * 0.014f, 0.017f, 0.010f, Carpentry.CAP, 0.4f, iron, 0f, 0f, 0f);
                    }
                }
            }
            for (int i = 0; i < along; i++) {
                float u0 = -1f + 2f * i / along, u1 = -1f + 2f * (i + 1) / along;
                float[] a = shell(u0, 0f, length, wide, side, 0.02f), b = shell(u1, 0f, length, wide, side, 0.02f);
                c.log(a[0], a[1] + 0.012f, a[2], b[0], b[1] + 0.012f, b[2], 0.046f, 0.046f, Carpentry.PLANK, 0.4f, rim, 0f, 0f, 0f);
            }
            if (!over) {
                for (int i = 2; i < along - 1; i += 2) {
                    // Ribs, down to the floor.
                    float u = -1f + 2f * i / along;
                    float[] a = shell(u, 0.02f, length, wide, side, 0.075f), b = shell(u, 0.30f, length, wide, side, 0.080f), d = shell(u, 0.66f, length, wide, side, 0.080f);
                    c.log(a[0], a[1], a[2], b[0], b[1], b[2], 0.030f, 0.032f, Carpentry.LOG, 0.3f, Carpentry.dye(WOOD[2], 1.02f), 0f, 0f, 0f);
                    c.log(b[0], b[1], b[2], d[0], Math.max(FLOOR - 0.02f, d[1]), d[2], 0.032f, 0.032f, Carpentry.LOG, 0.3f, Carpentry.dye(WOOD[2], 1.02f), 0f, 0f, 0f);
                }
                for (float pin : new float[]{0.30f, 0.52f}) {
                    // Tholes for the oars, a strop of hide on each.
                    float u = pin / length;
                    float[] a = shell(u, 0f, length, wide, side, 0.02f);
                    c.log(a[0], a[1] + 0.03f, a[2], a[0], a[1] + 0.17f, a[2], 0.022f, 0.018f, Carpentry.LOG, 0.4f, Carpentry.dye(OAR, 1.1f), 0f, 0f, 0f);
                }
            }
        }
        // The posts, and a knob on the stem with a ring to it.
        c.log(length * 0.90f, -KEEL * 0.4f, 0f, length * 1.005f, sheer(1f) - 0.10f, 0f, 0.060f, 0.056f, Carpentry.PLANK, 0.3f, rim, 0f, 0f, 0f);
        c.log(length * 1.005f, sheer(1f) - 0.10f, 0f, length * 1.04f, sheer(1f) + 0.20f, 0f, 0.056f, 0.044f, Carpentry.PLANK, 0.3f, rim, 0f, 0f, 0f);
        c.log(-length * 0.94f, -KEEL * 0.4f, 0f, -length * 1.015f, sheer(1f) + 0.06f, 0f, 0.058f, 0.050f, Carpentry.PLANK, 0.6f, rim, 0f, 0f, 0f);
        c.beam(0f, -KEEL - 0.015f, 0f, new float[]{0f, 0f, 0.035f}, new float[]{length * 0.88f, 0f, 0f}, new float[]{0f, 0.035f, 0f}, 0.4f, rim);
        if (over) {
            return;
        }
        for (int k = -2; k <= 2; k++) {
            float end = length * (0.80f - 0.085f * Math.abs(k));
            c.beam(-length * 0.03f, FLOOR, k * wide * 0.29f, new float[]{0f, 0f, wide * 0.138f}, new float[]{end, 0f, 0f}, new float[]{0f, 0.014f, 0f}, 0.2f * (k + 2), Carpentry.dye(WOOD[(k + 2) & 3], 0.88f + 0.05f * (k + 2)));
        }
        boolean broad = wide > 0.9f;
        for (float at : broad ? new float[]{-0.60f, -0.86f} : new float[]{0.02f, -0.62f}) {
            float h = half(at, wide) - 0.05f;
            c.beam(at * length, 0.42f, 0f, new float[]{0.135f, 0f, 0f}, new float[]{0f, 0f, h}, new float[]{0f, 0.024f, 0f}, 0.5f, Carpentry.dye(WOOD[2], 1.12f));
        }
        for (int k = 0; k < 4; k++) {
            // A coil of line in the bow.
            c.turned(length * 0.70f, FLOOR + 0.02f + 0.045f * k, 0f, new float[]{0.17f - 0.012f * k, 0.18f - 0.012f * k, 0.17f - 0.012f * k}, new float[]{0f, 0.022f, 0.044f}, 12, Carpentry.ROPE + 0.4f, Carpentry.dye(HEMP, 0.9f + 0.05f * k), 0f);
        }
    }
    /** Nobody's just now: the oars laid in, a net with its corks in the bow, a bailer aft. */
    private static void gear(Carpentry c) {
        for (int e = -1; e <= 1; e += 2) {
            float z = 0.30f * e;
            c.log(-1.45f, 0.50f, z, 1.00f, 0.56f, z * 0.8f, 0.030f, 0.026f, Carpentry.PILE, 0.4f, Carpentry.dye(OAR, 1f), 0f, 0f, -99f);
            c.beam(-1.62f, 0.495f, z * 1.02f, new float[]{0f, 0f, 0.075f}, new float[]{0.26f, 0.006f, 0f}, new float[]{0f, 0.013f, 0f}, 0.4f, Carpentry.dye(OAR, 1.08f));
        }
        for (int k = 0; k < 14; k++) {
            float h = hash(k, 3f, 603), a = k * 2.4f, r = 0.26f * (float) Math.sqrt((k + 0.5f) / 14f), x = 0.92f + r * (float) Math.cos(a), z = r * (float) Math.sin(a);
            c.cap(x, FLOOR + 0.02f, z, 0.15f + 0.06f * h, 0.14f + 0.08f * h, h, Carpentry.dye(0xB0A07C, 0.80f + 0.3f * h), 0f);
            if (k % 2 == 0) {
                c.log(x - 0.03f, FLOOR + 0.20f + 0.05f * h, z, x + 0.03f, FLOOR + 0.21f + 0.05f * h, z + 0.02f, 0.045f, 0.045f, Carpentry.CAP, 0.4f, Carpentry.dye(0xD0A470, 1f), 0f, 0f, 0f);
            }
        }
        c.turned(-0.72f, FLOOR + 0.01f, 0.12f, new float[]{0.10f, 0.125f, 0.13f, 0.11f, 0.09f}, new float[]{0f, 0.10f, 0.20f, 0.20f, 0.04f}, 10, Carpentry.CAP + 0.4f, Carpentry.dye(0xB89468, 1f), 0f);
    }
    /** Keel to the sky across two logs, tarred along the seams, its oars leaned on it. */
    private static void turnOver(Carpentry c) {
        c.flip(0.90f);
        for (int e = -1; e <= 1; e += 2) {
            c.log(1.05f * e, 0.11f, -0.98f, 1.05f * e, 0.11f, 0.98f, 0.125f, 0.115f, Carpentry.LOG, 0.3f + 0.2f * e, Carpentry.dye(0x9A8A70, 1f), 0f, 0.01f, 0f);
        }
        for (int e = -1; e <= 1; e += 2) {
            c.log(-0.55f + 0.35f * e, 0.02f, 1.18f, 0.35f + 0.30f * e, 1.12f, 0.05f, 0.032f, 0.027f, Carpentry.PILE, 0.4f, Carpentry.dye(OAR, 1f), 0f, 0f, -99f);
            c.beam(-0.62f + 0.35f * e, 0.24f, 1.03f, new float[]{0.080f, 0f, 0f}, new float[]{0.14f, 0.19f, -0.19f}, new float[]{0f, 0.010f, 0.012f}, 0.4f, Carpentry.dye(OAR, 1.08f));
        }
        c.turned(1.55f, 0f, 1.05f, new float[]{0.14f, 0.18f, 0.19f, 0.17f, 0.02f}, new float[]{0f, 0.05f, 0.26f, 0.26f, 0.22f}, 11, Carpentry.CAP + 0.4f, Carpentry.dye(DARK, 1.1f), 0f);
    }
    /** A tangle of weed thrown down along the line the last tide reached, shells in it, seldom a starfish. */
    private static void weed(Carpentry c, float[] w, int which) {
        float ax = -w[3], az = w[2];
        int n = 20 + (int) (10 * w[4]);
        for (int k = 0; k < n; k++) {
            float h = hash(which * 7.3f + w[0] + k, w[1], 151), along = (hash(which * 7.3f + w[0], w[1] + k, 152) - 0.5f) * (k % 3 == 0 ? 2.4f : 1.3f), in = (h - 0.5f) * 0.34f, x = w[0] + ax * along + w[2] * in, z = w[1] + az * along + w[3] * in;
            double a = Math.atan2(az, ax) + (hash(x, z, 153) - 0.5f) * 1.5f + (k % 2 == 0 ? 0 : Math.PI);
            c.leaf(x, 0f + 0.025f, z, (float) Math.cos(a), (float) Math.sin(a), 0.26f + 0.30f * h, 0.018f + 0.020f * h, 0.045f, 0.015f, h, Carpentry.dye(h < 0.6f ? WEED : KELP, 0.80f + 0.45f * h));
        }
        for (int k = 0; k < 4; k++) {
            float h = hash(which * 7.3f + w[0] + k, w[1], 154), along = (hash(which * 7.3f + w[0], w[1] + k, 155) - 0.5f) * 2.6f, in = (h - 0.4f) * 1.0f, x = w[0] + ax * along + w[2] * in, z = w[1] + az * along + w[3] * in;
            // Half a cockle, hollow side down.
            double a = h * 6.28;
            float s = 0.10f + 0.07f * h;
            c.leaf(x, 0f + 0.02f, z, (float) Math.cos(a), (float) Math.sin(a), s * 1.5f, s * 0.75f, s * 1.5f, 0f, h, Carpentry.dye(k % 2 == 0 ? SHELL : PINK, 0.92f + 0.15f * h));
        }
        if (w[4] > 0.86f) {
            float x = w[0] + w[2] * 0.25f + ax * 0.5f, z = w[1] + w[3] * 0.25f + az * 0.5f;
            for (int k = 0; k < 5; k++) {
                double a = k * Math.PI * 2 / 5 + w[4] * 40;
                c.leaf(x, 0f + 0.04f, z, (float) Math.cos(a), (float) Math.sin(a), 0.27f, 0.060f, 0.06f, 0.02f, 0.4f, Carpentry.dye(STAR, 1f));
            }
        }
    }
    /** A trunk without its bark, grey and smooth, with the stumps of roots and boughs. */
    private static void timber(Carpentry c, float[] l, int which) {
        double a = Math.atan2(l[2], -l[3]) + (l[4] - 0.5f) * 1.3f;
        float dx = (float) Math.cos(a), dz = (float) Math.sin(a), half = 1.1f + 0.9f * l[4], r = 0.13f + 0.09f * hash(which * 7.3f + l[0], l[1], 161);
        float x0 = l[0] - dx * half, z0 = l[1] - dz * half, x1 = l[0] + dx * half, z1 = l[1] + dz * half, y0 = 0f + r * 0.6f, y1 = 0f + r * 0.8f + 0.12f;
        float mid = 0f + r * 0.55f;
        // Not through a hump in the sand.
        float lift = Math.max(0f, mid - (y0 + y1) / 2f);
        y0 += lift;
        y1 += lift;
        float[] rgb = Carpentry.dye(BLEACHED, 0.90f + 0.2f * l[4]);
        c.log(x0, y0, z0, x1, y1, z1, r, r * 0.62f, Carpentry.LOG, l[4], rgb, 1f, 0.05f, 0f);
        for (int k = 0; k < 5; k++) {
            // The roots, torn off short.
            double b = k * Math.PI * 2 / 5 + l[4] * 7;
            float up = (float) Math.sin(b), side = (float) Math.cos(b), len = 0.30f + 0.28f * hash(which * 7.3f + l[0] + k, l[1], 162);
            c.log(x0, y0, z0, x0 - dx * len * 0.8f - dz * side * len, Math.max(0f - 0.05f, y0 + up * len), z0 - dz * len * 0.8f + dx * side * len, r * 0.62f, 0.025f, Carpentry.LOG, 0.17f * k, rgb, 1f, 0.03f, 0f);
        }
        for (int k = 0; k < 3; k++) {
            float t = 0.35f + 0.22f * k, h = hash(which * 7.3f + l[0], l[1] + k, 163), side = k % 2 == 0 ? 1f : -1f, len = 0.35f + 0.55f * h, x = x0 + (x1 - x0) * t, z = z0 + (z1 - z0) * t, y = y0 + (y1 - y0) * t;
            c.log(x, y, z, x + dx * len * 0.6f - dz * side * len * 0.7f, y + len * (0.25f + 0.6f * h), z + dz * len * 0.6f + dx * side * len * 0.7f, r * 0.38f, 0.018f, Carpentry.LOG, h, rgb, 1f, 0.04f, 0f);
        }
    }
    /** A boat that did not come home: keel and ribs, heeled over and filled with sand, a few strakes still on. */
    private static void wreck(Carpentry c, float[] w, int which) {
        // Along the shore, more or less, her bow a little inland.
        double a = Math.atan2(w[2], -w[3]) + (w[4] - 0.5f) * 0.9f;
        float dx = (float) Math.cos(a), dz = (float) Math.sin(a), sx = -dz, sz = dx, g = 0f - 0.22f, heel = 0.30f + 0.12f * w[4];
        float ch = (float) Math.cos(heel), sh = (float) Math.sin(heel);
        float[] rgb = Carpentry.dye(OLD, 1.02f), pale = Carpentry.dye(BLEACHED, 0.9f);
        int ribs = 9;
        float[][][] frame = new float[ribs * 2][][];
        for (int k = 0; k < ribs; k++) {
            float t = -1f + 2f * k / (ribs - 1f), along = t * 2.75f, wide = 1.25f * (float) Math.pow(1f - Math.abs(t * 0.96f), 0.55), keel = 0.42f * t * t;
            for (int e = -1; e <= 1; e += 2) {
                float h = hash(which * 7.3f + w[0] + k, w[1] + e, 171), whole = h < 0.18f ? 0.45f : h < 0.45f ? 0.75f : 1f;
                float[][] p = new float[5][];
                for (int q = 0; q < 5; q++) {
                    // Out along the bottom, round the bilge, and up.
                    double b = Math.PI / 2 * q / 4 * whole;
                    float side = wide * (float) Math.sin(b) * e, up = keel + 1.22f * (1f - (float) Math.cos(b));
                    p[q] = place(w, dx, dz, sx, sz, g, ch, sh, along, side, up);
                }
                for (int q = 0; q < 4; q++) {
                    c.log(p[q][0], p[q][1], p[q][2], p[q + 1][0], p[q + 1][1], p[q + 1][2], 0.070f - 0.008f * q, 0.062f - 0.008f * q, Carpentry.LOG, h, rgb, 0.6f, 0.006f, 0f);
                }
                frame[k * 2 + (e + 1) / 2] = p;
            }
        }
        float[][] keel = new float[7][];
        for (int k = 0; k < 7; k++) {
            float t = -1f + 2f * k / 6f;
            keel[k] = place(w, dx, dz, sx, sz, g, ch, sh, t * 2.85f, 0f, 0.44f * t * t - 0.05f);
        }
        for (int k = 0; k < 6; k++) {
            c.log(keel[k][0], keel[k][1], keel[k][2], keel[k + 1][0], keel[k + 1][1], keel[k + 1][2], 0.095f, 0.095f, Carpentry.LOG, 0.4f, rgb, 0.8f, 0f, 0f);
        }
        // The stem still stands; the stern post has broken off short.
        float[] s0 = place(w, dx, dz, sx, sz, g, ch, sh, 3.10f, 0f, 1.15f), s1 = place(w, dx, dz, sx, sz, g, ch, sh, 3.22f, 0f, 2.05f), t0 = place(w, dx, dz, sx, sz, g, ch, sh, -3.02f, 0f, 0.95f);
        c.log(keel[6][0], keel[6][1], keel[6][2], s0[0], s0[1], s0[2], 0.095f, 0.085f, Carpentry.LOG, 0.7f, rgb, 0.8f, 0f, 0f);
        c.log(s0[0], s0[1], s0[2], s1[0], s1[1], s1[2], 0.085f, 0.060f, Carpentry.LOG, 0.2f, rgb, 0.8f, 0f, 0f);
        c.log(keel[0][0], keel[0][1], keel[0][2], t0[0], t0[1], t0[2], 0.090f, 0.075f, Carpentry.LOG, 0.5f, rgb, 0.8f, 0f, 0f);
        for (int row = 1; row <= 3; row++) {
            for (int e = 0; e < 2; e++) {
                for (int k = 0; k + 1 < ribs; k++) {
                    // The lower a strake the more of it is left, and most of it on the side she lies on.
                    if (hash(which * 7.3f + w[0] + k + row * 11, w[1] + e, 172) > (row == 1 ? 0.85f : row == 2 ? 0.60f : 0.38f) - (e == 1 ? 0.15f : 0f)) {
                        continue;
                    }
                    float[] p = frame[k * 2 + e][row], q = frame[k * 2 + 2 + e][row], u = frame[k * 2 + e][row + 1];
                    float bx = (q[0] - p[0]) / 2f, by = (q[1] - p[1]) / 2f, bz = (q[2] - p[2]) / 2f, vx = u[0] - p[0], vy = u[1] - p[1], vz = u[2] - p[2], l = Math.max(0.05f, (float) Math.sqrt(vx * vx + vy * vy + vz * vz));
                    vx *= 0.15f / l;
                    vy *= 0.15f / l;
                    vz *= 0.15f / l;
                    float nx = vy * bz - vz * by, ny = vz * bx - vx * bz, nz = vx * by - vy * bx, m = Math.max(1e-5f, (float) Math.sqrt(nx * nx + ny * ny + nz * nz)), h = hash(p[0], p[2], 173);
                    c.beam(p[0] + bx, p[1] + by, p[2] + bz, new float[]{vx, vy, vz}, new float[]{bx * 1.02f, by * 1.02f, bz * 1.02f}, new float[]{nx / m * 0.018f, ny / m * 0.018f, nz / m * 0.018f}, h, Carpentry.dye(OLD, 0.88f + 0.3f * h));
                }
            }
        }
        for (int k = 0; k < 4; k++) {
            // Boards that have come away, about her.
            float h = hash(which * 7.3f + w[0] + k, w[1], 174), x = w[0] + dx * (h * 5f - 2.5f) + sx * (k % 2 == 0 ? 1.9f : -1.8f), z = w[1] + dz * (h * 5f - 2.5f) + sz * (k % 2 == 0 ? 1.9f : -1.8f);
            {
                double b = a + (h - 0.5f) * 1.6;
                c.beam(x, 0f + 0.03f, z, new float[]{-(float) Math.sin(b) * 0.13f, 0f, (float) Math.cos(b) * 0.13f}, new float[]{(float) Math.cos(b) * 0.65f, 0.02f, (float) Math.sin(b) * 0.65f}, new float[]{0f, 0.02f, 0f}, h, pale);
            }
        }
    }
    /** From the boat's own measure to the world: along her, to her right and up, heeled over. */
    private static float[] place(float[] w, float dx, float dz, float sx, float sz, float g, float ch, float sh, float along, float side, float up) {
        float s = side * ch + up * sh, u = up * ch - side * sh;
        return new float[]{w[0] + dx * along + sx * s, g + u, w[1] + dz * along + sz * s};
    }
    private static void draw(Carpentry c, Jetty j) {
        float own = hash(j.x, j.z, 1), ax = -j.oz, az = j.ox;
        int rows = Math.max(3, Math.round((j.length - 1.4f) / 1.55f) + 1);
        for (int k = 0; k < rows; k++) {
            float out = 1.4f + (j.length - 1.6f) * k / (rows - 1f);
            for (int side = -1; side <= 1; side += 2) {
                float h0 = hash(j.x + k, j.z, 3 + side), up = j.deck + (k == rows - 1 || h0 > 0.55f ? 0.62f + 0.36f * h0 : -0.06f), r = 0.120f + 0.030f * h0;
                float[] p = j.at(out, side * (WIDE + 0.06f));
                c.log(p[0] + ax * side * 0.05f, j.water - 0.6f, p[1] + az * side * 0.05f, p[0], up, p[1], r * 1.05f, r * 0.92f, Carpentry.PILE, h0, Carpentry.dye(PILE, 0.9f + 0.25f * h0), 0f, 0.012f, j.water);
                if (up > j.deck) {
                    if (k == rows - 1 && side > 0) {
                        // The painter's end round the last of them.
                        for (int q = 0; q < 3; q++) {
                            c.log(p[0], j.deck + 0.10f + 0.05f * q, p[1], p[0], j.deck + 0.145f + 0.05f * q, p[1], r + 0.022f, r + 0.022f, Carpentry.ROPE, 0.2f * q + 0.1f, Carpentry.dye(HEMP, 0.95f), 0f, 0f, 0f);
                        }
                    }
                }
            }
            float[] a = j.at(out, -WIDE - 0.12f), b = j.at(out, WIDE + 0.12f);
            c.log(a[0], j.deck - 0.17f, a[1], b[0], j.deck - 0.17f, b[1], 0.070f, 0.066f, Carpentry.LOG, hash(a[0], a[1], 6), Carpentry.dye(POLE, 0.9f), 0f, 0.006f, 0f);
        }
        for (int side = -1; side <= 1; side += 2) {
            float[] a = j.at(0.5f, side * 0.56f), b = j.at(j.length, side * 0.56f), m = j.at(1.4f, side * 0.56f);
            c.log(a[0], deckAt(j, 0.5f) - 0.09f, a[1], m[0], j.deck - 0.09f, m[1], 0.055f, 0.055f, Carpentry.LOG, own, Carpentry.dye(POLE, 0.9f), 0f, 0f, 0f);
            c.log(m[0], j.deck - 0.09f, m[1], b[0], j.deck - 0.09f, b[1], 0.058f, 0.050f, Carpentry.LOG, own, Carpentry.dye(POLE, 0.9f), 0f, 0.008f, 0f);
        }
        int boards = Math.round(j.length / 0.235f);
        for (int i = 0; i < boards; i++) {
            float h0 = hash(j.x + i, j.z, 11), h1 = hash(j.x, j.z + i, 12);
            if (h0 > 0.965f && i > 8) {
                // One has gone and nobody has seen to it.
                continue;
            }
            float out = (i + 0.5f) * j.length / boards, y = deckAt(j, out), rise = (deckAt(j, out + 0.1f) - deckAt(j, out - 0.1f)) * 0.55f, turn = (h0 - 0.5f) * 0.06f;
            float[] p = j.at(out, 0.05f * (h1 - 0.5f));
            float dx = ax + j.ox * turn, dz = az + j.oz * turn, l = (float) Math.hypot(dx, dz);
            c.plank(p[0], y - 0.028f, p[1], j.ox, j.oz, dx / l, dz / l, 0.105f, WIDE + 0.07f + 0.05f * h1, 0.028f, rise, h0, Carpentry.dye(PLANK, 0.76f + 0.32f * h1), 0.55f);
        }
        clutter(c, j);
    }
    /** Barrels and a basket on the deck, more of them on the bank. */
    private static void clutter(Carpentry c, Jetty j) {
        float h = hash(j.x, j.z, 21);
        float[] a = j.at(j.length - 1.15f, h < 0.5f ? 0.44f : -0.44f);
        basket(c, a[0], j.deck, a[1], 0.27f, h, true);
        float side = h < 0.5f ? 1f : -1f;
        for (int k = 0; k < 4; k++) {
            float h0 = hash(j.x + k, j.z, 23);
            float[] p = j.at(-0.35f - 0.64f * (k / 2) - 0.1f * h0, side * (1.50f + 0.68f * (k % 2)));
            float g = 0f;
            if (k < 2 || h0 < 0.4f) {
                c.barrel(p[0], g, p[1], 0.290f, 0.80f, h0, Carpentry.dye(STAVE, 0.85f + 0.3f * h0), Carpentry.dye(IRON, 1f));
            } else {
                basket(c, p[0], g, p[1], 0.30f, h0, h0 < 0.75f);
            }
        }
        // A coil of rope.
        float[] r = j.at(2.0f, -side * 0.50f);
        int since = c.corners();
        for (int k = 0; k < 3; k++) {
            float y = j.deck + 0.02f + 0.045f * k, w = 0.15f - 0.018f * k;
            for (int e = 0; e < 9; e++) {
                double t0 = e * Math.PI * 2 / 9, t1 = (e + 1) * Math.PI * 2 / 9;
                c.log(r[0] + (float) Math.cos(t0) * w, y, r[1] + (float) Math.sin(t0) * w, r[0] + (float) Math.cos(t1) * w, y, r[1] + (float) Math.sin(t1) * w, 0.024f, 0.024f, Carpentry.ROPE, 0.3f,
                        Carpentry.dye(HEMP, 1f), 0f, 0f, 0f);
            }
        }
        c.grow(since, r[0], j.deck, r[1], 1.5f);
    }
    static void basket(Carpentry c, float x, float y, float z, float r, float own, boolean full) {
        c.log(x, y, z, x, y + r * 1.25f, z, r * 0.78f, r, Carpentry.ROPE, own, Carpentry.dye(WICKER, 0.9f + 0.2f * own), 0f, 0f, 0f);
        c.log(x, y + r * 1.18f, z, x, y + r * 1.32f, z, r * 1.07f, r * 1.07f, Carpentry.ROPE, own * 0.5f, Carpentry.dye(WICKER, 0.75f), 0f, 0f, 0f);
        float[] inside = Carpentry.dye(0x3A2E20, 1f);
        c.mound(x, y + r * 1.15f, z, 1f, 0f, r * 0.98f, r * 0.98f, 0.02f, own, inside, inside, 0f);
        for (int k = 0; full && k < 7; k++) {
            float a = k * 2.4f + own * 9f, d = r * 0.55f * (k % 3) / 2f, t = a * 1.7f;
            float[] fish = Carpentry.dye(FISH, 0.80f + 0.35f * hash(x + k, z, 31));
            c.mound(x + (float) Math.cos(a) * d, y + r * 1.22f + 0.018f * (k % 3), z + (float) Math.sin(a) * d, (float) Math.cos(t), (float) Math.sin(t), 0.115f, 0.032f, 0.045f, own, fish, fish, 0f, Carpentry.SCALES);
        }
    }
    /** Two forked poles with a third across them, and a net over it with its floats along the edge. */
    private static void nets(Carpentry c, float own) {
        float ax = 1f, az = 0f, x = 0f, z = 0f, h0 = hash(own, 1f, 41);
        float[] wood = Carpentry.dye(POLE, 0.95f), net = Carpentry.dye(NET, 1f), cork = Carpentry.dye(0xB07A48, 1f);
        float top = 2.30f, half = 1.45f;
        float[] ends = new float[2];
        for (int e = 0; e < 2; e++) {
            float s = e * 2 - 1, px = x + ax * half * s, pz = z + az * half * s, g = 0f;
            ends[e] = g + top;
            c.log(px, g - 0.2f, pz, px, g + top - 0.03f, pz, 0.072f, 0.060f, Carpentry.LOG, 0.3f + 0.3f * e, wood, 0.6f, 0.01f, 0f);
            for (int q = -1; q <= 1; q += 2) {
                c.log(px, g + top - 0.06f, pz, px + 0f * 0.12f * q, g + top + 0.14f, pz + 1f * 0.12f * q, 0.044f, 0.034f, Carpentry.LOG, 0.5f, wood, 0.6f, 0f, 0f);
            }
        }
        c.log(x - ax * (half + 0.28f), ends[0] + 0.01f, z - az * (half + 0.28f), x + ax * (half + 0.28f), ends[1] + 0.01f, z + az * (half + 0.28f), 0.052f, 0.044f, Carpentry.LOG, h0, wood, 0.8f, 0.01f, 0f);
        int n = 14;
        for (int side = -1; side <= 1; side += 2) {
            float fall = side > 0 ? 1.80f : 1.20f;
            for (int k = 0; k < n; k++) {
                for (int d = 0; d < 5; d++) {
                    int[] q = {0, 0, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1};
                    for (int v = 0; v < 6; v++) {
                        float t = (k + q[v * 2]) / (float) n, u = (d + q[v * 2 + 1]) / 5f, s = -half * 0.93f + 2f * half * 0.93f * t;
                        // It hangs in folds, lower between where it is gathered up.
                        float fold = 0.055f * (float) Math.sin(t * 19f + side) * u, low = fall * (1f + 0.13f * (float) Math.sin(t * 9f + h0 * 20f)), out = side * (0.045f + 0.16f * u) + fold;
                        float px = x + ax * s + 0f * out, pz = z + az * s + 1f * out, y = ends[0] + (ends[1] - ends[0]) * t + 0.03f - low * u;
                        c.corner(px, y, pz, 0f * side * 0.8f, 0.6f, 1f * side * 0.8f, s, low * u, Carpentry.NET + 0.5f, 9f, net, 0f);
                    }
                }
                if (k % 2 == 0 && side > 0) {
                    float t = (k + 0.5f) / n, s = -half * 0.93f + 2f * half * 0.93f * t, low = fall * (1f + 0.13f * (float) Math.sin(t * 9f + h0 * 20f)), out = 0.215f + 0.055f * (float) Math.sin(t * 19f + 1f);
                    float px = x + ax * s + 0f * out, pz = z + az * s + 1f * out, y = ends[0] + (ends[1] - ends[0]) * t + 0.03f - low;
                    c.log(px - ax * 0.035f, y, pz - az * 0.035f, px + ax * 0.035f, y, pz + az * 0.035f, 0.050f, 0.050f, Carpentry.STONE, 0.4f, cork, 0f, 0f, 0f);
                }
            }
        }
    }
}
