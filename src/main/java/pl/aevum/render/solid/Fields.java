package pl.aevum.render.solid;

/** Corn on its tilled patch, from the first green to the ripe ear. */
final class Fields {

    static final int NEAR = 0, MID = 1, FAR = 2, FORMS = 3;
    static final float SIDE = 1.8f;
    static final float[][] TALL = {{0.26f, 0.72f, 1.22f, 1.56f, 1.58f}, {0.20f, 0.40f, 0.60f, 0.74f, 0.80f}, {0.22f, 0.60f, 1.02f, 1.28f, 1.30f}};
    static final float BENDS = 20f;

    private Fields() {
    }

    // -------------------------------------------------------------- the making

    private static float hash(float a, float b, int k) {
        return Hash.of(a, b, k);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int k = 16; k >= 0; k -= 8) {
            int x = a >> k & 255, y = b >> k & 255;
            out |= Math.round(x + (y - x) * t) << k;
        }
        return out;
    }

    /** A strip of a plant from one point to another, broad as told at either end, dark below and lit above. */
    static void strip(Carpentry c, float x0, float y0, float z0, float x1, float y1, float z1, float a, float w0, float w1, float[] low, float[] high, float own) {
        float px = cos(a), pz = sin(a), nx = -pz * 0.45f, nz = px * 0.45f, ny = 0.80f;
        float[][] q = {{x0 - px * w0, y0, z0 - pz * w0, -1f}, {x0 + px * w0, y0, z0 + pz * w0, 1f}, {x1 + px * w1, y1, z1 + pz * w1, 1f}, {x1 - px * w1, y1, z1 - pz * w1, -1f}};
        for (int i : w1 > 0f ? FAN : TIP) {
            float[] o = q[i];
            c.corner(o[0], o[1], o[2], nx + px * 0.25f * o[3], ny, nz + pz * 0.25f * o[3], 0.1f, 0.35f * o[3], Carpentry.CAP + own, BENDS + Math.max(0f, o[1]), i < 2 ? low : high, 0f);
        }
    }

    private static final int[] FAN = {0, 1, 2, 0, 2, 3}, TIP = {0, 1, 2};

    /** A narrow leaf: up from where it grows, out, and its tip hanging over. */
    static void blade(Carpentry c, float x, float y, float z, float a, float len, float up, float droop, float wide, int parts, float[] low, float[] high, float own) {
        float dx = cos(a), dz = sin(a), bx = x, by = y, bz = z, was = wide * 0.6f;
        for (int k = 1; k <= parts; k++) {
            float t = k / (float) parts, nx = x + dx * len * t, ny = y + up * t - droop * t * t, nz = z + dz * len * t, now = k == parts ? 0f : wide * (1f - 0.35f * t);
            strip(c, bx, by, bz, nx, ny, nz, a + 1.5708f, was, now, k == 1 ? low : high, high, own);
            bx = nx;
            by = ny;
            bz = nz;
            was = now;
        }
    }

    /** What is seen between the stalks: the thick of the crop, dark and uneven; from afar with sides down to the ground. */
    private static void thick(Carpentry c, float high, float in, int rgb, float shade, int salt, float uneven, boolean sides) {
        int n = 4;
        float half = SIDE / 2f - in;
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < n; k++) {
                for (int[] t : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 0}, {1, 1}, {0, 1}}) {
                    int p = i + t[0], q = k + t[1];
                    // The same at its edges whichever patch lies beside it.
                    boolean edge = p % n == 0 || q % n == 0;
                    float h = edge ? 0.5f : hash(p, q, salt), y = high * (1f + uneven * (h - 0.5f));
                    c.corner(-half + 2f * half * p / n, y, -half + 2f * half * q / n, 0.3f * (h - 0.5f), 0.95f, 0.3f * (hash(q, p, salt) - 0.5f), 0f, 0f, Carpentry.CAP + 0.3f, BENDS + y, Carpentry.dye(rgb, shade * (0.80f + 0.4f * hash(p % n, q % n, salt + 1))), 0f);
                }
            }
        }
        for (int w = 0; w < (sides ? 4 : 0); w++) {
            float nx = w == 0 ? 1f : w == 1 ? -1f : 0f, nz = w == 2 ? 1f : w == 3 ? -1f : 0f;
            float[][] q = {{-1f, 0f}, {1f, 0f}, {1f, high}, {-1f, high}};
            for (int i : FAN) {
                c.corner(nx * half + nz * half * q[i][0], q[i][1], nz * half + nx * half * q[i][0], nx * 0.5f, 0.75f, nz * 0.5f, 0f, 0f, Carpentry.CAP + 0.3f, BENDS + q[i][1], Carpentry.dye(rgb, shade * (q[i][1] > 0f ? 0.9f : 0.5f)), 0f);
            }
        }
    }

    /** Stalks close together along the sides of a patch, for the field to end in them and not in a wall. */
    private static void hem(Carpentry c, float high, int rgb, int level, int salt) {
        int n = level == NEAR ? 46 : level == MID ? 20 : 0;
        float wide = level == NEAR ? 0.0135f : 0.036f;
        for (int w = 0; w < 4; w++) {
            for (int k = 0; k < n; k++) {
                float h = hash(k, w, salt), g = hash(k, w + 5f, salt), u = -SIDE / 2f + SIDE * (k + g) / n, in = SIDE / 2f - 0.02f - 0.13f * h * h, tall = high * (0.66f + 0.34f * g), lean = 0.08f * (h - 0.5f);
                float x = w < 2 ? u : w == 2 ? in : -in, z = w >= 2 ? u : w == 0 ? in : -in;
                strip(c, x, 0f, z, x + lean, tall, z + lean * (g - 0.5f), level == NEAR ? h * 6.28f : -0.785f + 0.8f * (h - 0.5f), wide, wide * 0.55f, Carpentry.dye(rgb, 0.40f + 0.12f * h), Carpentry.dye(rgb, 0.78f + 0.28f * g), h * 0.98f);
            }
        }
    }

    /** Tilled earth, a little over the grass and its edges let into it. */
    static void earth(Carpentry c, int form, int level) {
        int n = level == NEAR ? 9 : level == MID ? 4 : 1, salt = 1290 + form;
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < n; k++) {
                for (int[] t : new int[][]{{0, 0}, {1, 0}, {1, 1}, {0, 0}, {1, 1}, {0, 1}}) {
                    int p = i + t[0], q = k + t[1];
                    boolean edge = p % n == 0 || q % n == 0;
                    float h = edge ? 0.5f : hash(p, q, salt);
                    c.corner(-SIDE / 2f + SIDE * p / n, 0.05f + 0.07f * (h - 0.5f), -SIDE / 2f + SIDE * q / n, 0.14f * (h - 0.5f), 0.97f, 0.14f * (hash(q, p, salt) - 0.5f), SIDE * p / n, SIDE * q / n * 0.3f, Carpentry.SOIL + 0.2f + 0.1f * form, 9f, Carpentry.dye(0xB09A7C, 0.74f + 0.24f * h), 0f);
                }
            }
        }
    }

    private static final int GREEN = 0x9EAC80, GOLD = 0xDEC896, EARGREEN = 0xB4BE8C, EARGOLD = 0xEED9A6;

    static void corn(Carpentry c, int stage, int form, int level) {
        float high = TALL[0][stage], ripe = Math.max(0f, (stage - 2) / 2f);
        int stalk = mix(GREEN, GOLD, ripe), leaf = mix(0xA6B688, 0xD0BE98, ripe), ear = mix(EARGREEN, EARGOLD, ripe);
        int salt = 1210 + form;
        if (stage > 0) {
            thick(c, high * (level == FAR ? stage >= 3 ? 0.92f : 0.85f : level == MID ? 0.74f : stage >= 3 ? 0.55f : 0.42f), 0.02f, level == FAR ? mix(stalk, ear, stage >= 3 ? 0.6f : 0f) : stalk, level == FAR ? 0.78f : level == MID ? 0.70f : 0.50f, salt + 40, level == FAR ? 0.14f : 0.25f, level == FAR);
            hem(c, high * (stage >= 3 ? 0.97f : 0.90f), stalk, level, salt + 50);
        }
        // Drilled in rows across the patch.
        int rows = level == NEAR ? 9 : level == MID ? 7 : 4, n = level == NEAR ? 14 : level == MID ? 8 : 5;
        float wide = level == NEAR ? 0.0115f : level == MID ? 0.030f : 0.11f;
        for (int r = 0; r < rows; r++) {
            for (int k = 0; k < n; k++) {
                int i = r * n + k;
                float h = hash(i, 1f, salt), g = hash(i, 2f, salt), e = hash(i, 3f, salt), own = e * 0.98f, a = h * 6.28f;
                float x = -SIDE / 2f + SIDE * (k + 0.15f + 0.7f * g) / n, z = -SIDE / 2f + SIDE * (r + 0.5f + 0.5f * (e - 0.5f)) / rows, tall = high * (0.86f + 0.22f * h), lean = 0.10f * (g - 0.5f) * high + (stage == 4 ? 0.07f : 0f), leanz = 0.08f * (e - 0.5f) * high;
                float shade = 0.84f + 0.30f * g;
                float[] low = Carpentry.dye(stalk, 0.42f * shade), mid = Carpentry.dye(stalk, 0.88f * shade), top = Carpentry.dye(stalk, 1.04f * shade), blade = Carpentry.dye(leaf, 1.02f * shade);
                if (level == FAR) {
                    float[] head = Carpentry.dye(stage >= 3 ? ear : leaf, 1.05f * shade);
                    strip(c, x, stage == 0 ? 0f : tall * 0.55f, z, x + lean, tall, z + leanz, -0.785f, wide * (stage == 0 ? 0.6f : 1f), stage >= 3 ? wide * 0.55f : 0f, mid, head, own);
                    continue;
                }
                if (stage < 2) {
                    // Blades only, in tufts.
                    int m = level == NEAR ? 4 : 2;
                    for (int q = 0; q < m; q++) {
                        float b = a + q * 2.4f;
                        blade(c, x, 0f, z, b, high * (0.22f + 0.25f * hash(i, q + 5f, salt)), high * (0.95f + 0.2f * h), high * (0.10f + 0.25f * hash(i, q + 9f, salt)), wide * 1.5f, level == NEAR ? 3 : 2, low, blade, own);
                    }
                    continue;
                }
                float kx = x + lean * 0.35f, kz = z + leanz * 0.35f, ky = tall * 0.52f, tx = x + lean, tz = z + leanz;
                if (level == NEAR) {
                    strip(c, x, 0f, z, kx, ky, kz, a, wide, wide * 0.9f, low, mid, own);
                    strip(c, kx, ky, kz, tx, tall, tz, a, wide * 0.9f, wide * 0.7f, mid, top, own);
                } else {
                    strip(c, kx, ky * 0.8f, kz, tx, tall, tz, -0.785f + 0.8f * (h - 0.5f), wide * 0.8f, wide * 0.6f, low, top, own);
                }
                for (int q = 0; q < (level == NEAR ? 2 : 1); q++) {
                    float t = 0.42f + 0.26f * q, b = a + q * 2.6f + 0.8f;
                    blade(c, x + lean * t, tall * t, z + leanz * t, b, high * 0.17f, high * 0.20f, high * (ripe > 0.5f ? 0.34f : 0.14f), wide * 1.25f, 2, mid, blade, own);
                }
                if (stage >= 3) {
                    ear(c, tx, tall, tz, hash(i, 4f, salt), stage == 4, level, ear, shade, own);
                }
            }
        }
        for (int i = 0; i < 3 && stage >= 2 && level < FAR; i++) {
            // Poppies and cornflowers in among it.
            float h = hash(i, 7f, salt), x = (hash(i, 5f, salt) - 0.5f) * SIDE * 0.9f, z = (hash(i, 6f, salt) - 0.5f) * SIDE * 0.9f, y = high * (0.92f + 0.14f * h);
            flower(c, x, y, z, 0.050f, i == 1 ? 0x8CA4EC : 0xE0705C, 0x3A2E2C, level, h * 0.98f);
            strip(c, x, y * 0.5f, z, x, y, z, h * 6f, 0.008f, 0.006f, Carpentry.dye(GREEN, 0.6f), Carpentry.dye(GREEN, 0.9f), 0.4f);
        }
    }

    /** A full ear: plump in the middle, bristling, and hanging over once it is ripe. */
    private static void ear(Carpentry c, float x, float y, float z, float h, boolean nods, int level, int rgb, float shade, float own) {
        // All of them nod about the same way: with the wind that mostly blows.
        float a = -0.785f + 1.9f * (h - 0.5f), out = nods ? 0.70f + 0.25f * h : 0.25f, rise = nods ? 0.25f - 0.75f * h : 0.95f, l = (float) Math.hypot(out, rise), len = level == NEAR ? 0.20f : 0.24f, fat = level == NEAR ? 0.026f : 0.040f;
        float dx = cos(a) * out / l, dy = rise / l, dz = sin(a) * out / l, mx = x + dx * len * 0.45f, my = y + dy * len * 0.45f, mz = z + dz * len * 0.45f, tx = x + dx * len, ty = y + dy * len, tz = z + dz * len;
        float[] dim = Carpentry.dye(rgb, 0.80f * shade), lit = Carpentry.dye(rgb, 1.12f * shade);
        if (level == MID) {
            float w = -0.785f + 0.6f * (h - 0.5f);
            strip(c, x, y, z, mx, my, mz, w, fat * 0.5f, fat, dim, lit, own);
            strip(c, mx, my, mz, tx, ty, tz, w, fat, fat * 0.3f, lit, lit, own);
            return;
        }
        // Three sides to it.
        float px = -sin(a), pz = cos(a), qx = dy * pz, qy = dz * px - dx * pz, qz = -dy * px;
        for (int e = 0; e < 3; e++) {
            float b = e * 2.094f, b1 = b + 2.094f, u0 = cos(b) * fat, w0 = sin(b) * fat, u1 = cos(b1) * fat, w1 = sin(b1) * fat, um = cos(b + 1.047f), wm = sin(b + 1.047f);
            float nx = px * um + qx * wm, ny = Math.abs(qy * wm) * 0.6f + 0.55f, nz = pz * um + qz * wm;
            float[][] q = {{x, y, z}, {mx + px * u0 + qx * w0, my + qy * w0, mz + pz * u0 + qz * w0}, {mx + px * u1 + qx * w1, my + qy * w1, mz + pz * u1 + qz * w1}, {tx, ty, tz}};
            for (int i : new int[]{0, 1, 2, 1, 3, 2}) {
                c.corner(q[i][0], q[i][1], q[i][2], nx, ny, nz, 0.1f, i == 1 ? -0.4f : 0.3f, Carpentry.CAP + own, BENDS + q[i][1], i == 0 ? dim : i == 1 ? lit : Carpentry.dye(rgb, 0.96f * shade), 0f);
            }
            float[] beard = Carpentry.dye(rgb, 1.20f * shade);
            strip(c, mx, my, mz, tx + (px * um + qx * wm) * 0.06f + dx * 0.10f, ty + qy * wm * 0.06f + dy * 0.10f, tz + (pz * um + qz * wm) * 0.06f + dz * 0.10f, a + 1.57f, 0.0055f, 0f, lit, beard, own);
        }
    }

    static void flower(Carpentry c, float x, float y, float z, float size, int rgb, int eye, int level, float own) {
        int petals = level == NEAR ? 5 : 3;
        for (int k = 0; k < petals; k++) {
            float a = k * 6.2832f / petals + own * 6f, b = a + 6.2832f / petals * 0.92f, m = (a + b) / 2f, out = level == NEAR ? size : size * 1.5f;
            float[] inner = Carpentry.dye(rgb, 0.80f), outer = Carpentry.dye(rgb, k % 2 == 0 ? 1.10f : 1f);
            float[][] q = {{x, y, z}, {x + cos(a) * out, y + size * 0.45f, z + sin(a) * out}, {x + cos(m) * out * 1.15f, y + size * 0.50f, z + sin(m) * out * 1.15f}, {x + cos(b) * out, y + size * 0.45f, z + sin(b) * out}};
            for (int i : FAN) {
                c.corner(q[i][0], q[i][1], q[i][2], cos(m) * -0.35f, 0.90f, sin(m) * -0.35f, 0.1f, 0.1f, Carpentry.CAP + 0.4f, BENDS + q[i][1], i == 0 ? inner : outer, 0f);
            }
        }
        if (level == NEAR) {
            float[] dark = Carpentry.dye(eye, 1f);
            for (int k = 0; k < 3; k++) {
                float a = k * 2.094f, b = a + 2.094f;
                for (float[] o : new float[][]{{0f, 0.35f}, {a, 0.22f}, {b, 0.22f}}) {
                    float w = o[1] == 0.35f ? 0f : size * 0.24f;
                    c.corner(x + cos(o[0]) * w, y + size * o[1] + 0.008f, z + sin(o[0]) * w, 0f, 1f, 0f, 0.1f, 0.1f, Carpentry.CAP + 0.4f, BENDS + y, dark, 0f);
                }
            }
        }
    }

    /** A broad leaf, ribbed: out from the crown and arching over. Cut out of its strip by the shader. */
    private static void broad(Carpentry c, float x, float y, float z, float a, float len, float up, float droop, float wide, int parts, int rgb, float shade, float own, boolean cupped) {
        float dx = cos(a), dz = sin(a);
        float[] low = Carpentry.dye(rgb, 0.62f * shade), high = Carpentry.dye(rgb, 1.08f * shade);
        for (int k = 0; k < parts; k++) {
            float[] t = {k / (float) parts, k / (float) parts, (k + 1f) / parts, (k + 1f) / parts}, side = {-1f, 1f, 1f, -1f};
            for (int i : FAN) {
                float u = t[i], rise = up * (float) Math.sqrt(u) * 1.15f - droop * u * u, slope = (up * 0.6f - 2f * droop * u) / Math.max(0.05f, len), l = (float) Math.sqrt(1f + slope * slope), s = side[i] * wide;
                float h = y + rise + Math.abs(s) * (cupped ? 0.45f : 0.25f);
                c.corner(x + dx * len * u - dz * s, h, z + dz * len * u + dx * s, -dx * slope / l * 0.6f + dz * side[i] * 0.30f, 0.85f, -dz * slope / l * 0.6f - dx * side[i] * 0.30f, u, side[i], Carpentry.LEAF + own, BENDS + 0.5f * (h - y), u < 0.3f ? low : high, 0f);
            }
        }
    }

}
