package pl.aevum.render.solid;

/** Trees, bushes and reeds as solids, in the four seasons; each stands at nought, its foot on the ground. */
final class Woods {

    static final int NEAR = 0, MID = 1, FAR = 2, TINY = 3;
    static final int OAK = 0, CHERRY = 1, BIRCH = 2, PINE = 2;
    static final int SPRING = 0, SUMMER = 1, AUTUMN = 2, WINTER = 3, WITHERED = 4, DEAD = 5;
    static final int BUSH = 2, REEDS = 3;
    private static final float BENDS = Fields.BENDS;

    private Woods() {
    }

    /** For tests too. */
    static Carpentry make(int kind, int level) {
        Carpentry c = new Carpentry();
        c.plain = level > NEAR;
        int state = kind & 7, form = kind >> 3 & 1, variant = kind >> 4 & 3;
        if (kind >> 6 == REEDS) {
            reeds(c, state, variant, form, level);
        } else if (kind >> 6 == BUSH) {
            bush(c, state, variant, form, level);
        } else if (kind >> 6 == 0) {
            broadleaf(c, state, variant, form, level);
        } else if (variant == PINE) {
            pine(c, state, form, level);
        } else {
            spruce(c, state, variant, form, level);
        }
        return c;
    }

    // -------------------------------------------------------------- the making

    /** One leaf: a strip the shader cuts to its shape, lit as the side of the clump it grows on. */
    static void leaf(Carpentry c, float x, float y, float z, float nx, float ny, float nz, float len, float turn, float[] rgb, float own) {
        leaf(c, x, y, z, nx, ny, nz, nx * 0.75f, 0.55f + 0.45f * ny, nz * 0.75f, len, turn, rgb, own);
    }

    /** @param lx {@code ly lz} the way it is lit: that of the whole crown there, so that the crown is seen as one round thing */
    static void leaf(Carpentry c, float x, float y, float z, float nx, float ny, float nz, float lx, float ly, float lz, float len, float turn, float[] rgb, float own) {
        // Out of the clump and hanging a little; across it whichever way it happens to lie.
        float dx = nx * 0.55f + 0.75f * cos(turn), dy = ny * 0.35f - 0.22f, dz = nz * 0.55f + 0.75f * sin(turn), l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= l;
        dy /= l;
        dz /= l;
        float ax = dy * nz - dz * ny + 0.05f, ay = dz * nx - dx * nz, az = dx * ny - dy * nx, m = (float) Math.sqrt(ax * ax + ay * ay + az * az), w = len * 0.34f / Math.max(0.05f, m);
        float[][] q = {{-0.5f, -1f}, {-0.5f, 1f}, {0.5f, 1f}, {0.5f, -1f}};
        for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
            float u = q[i][0] * len, v = q[i][1] * w;
            c.corner(x + dx * u + ax * v, y + dy * u + ay * v, z + dz * u + az * v, lx, ly, lz, q[i][0] + 0.5f, q[i][1], Carpentry.LEAF + own, 9f, rgb, 0f);
        }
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

    /** Wood from one point to another; thin wood from afar is a flat strip. */
    private static void bough(Carpentry c, float x0, float y0, float z0, float x1, float y1, float z1, float r0, float r1, int rgb, float shade, float own) {
        if (c.plain && Math.max(r0, r1) < 0.07f) {
            // A strip is made for grass: a bough of a tree farther off is not to bend like it.
            int since = c.corners();
            Fields.strip(c, x0, y0, z0, x1, y1, z1, -0.785f, r0, r1, Carpentry.dye(rgb, 0.85f * shade), Carpentry.dye(rgb, shade), own * 0.98f);
            c.stiff(since);
            return;
        }
        c.log(x0, y0, z0, x1, y1, z1, r0, r1, Carpentry.PILE, own * 0.98f, Carpentry.dye(rgb, shade), 0f, r0 > 0.08f ? 0.018f : 0f, -7f);
    }

    /** A rounded mass, uneven, lit from above: the thick of a clump of leaves. */
    private static void mass(Carpentry c, float x, float y, float z, float r, float flat, int rgb, float shade, int round, int up, int salt) {
        for (int j = 0; j < up; j++) {
            for (int e = 0; e < round; e++) {
                for (int[] t : QUAD) {
                    int ee = (e + t[0]) % round, jj = j + t[1];
                    double a = ee * 6.2832 / round + salt, b = -1.5708 + jj * Math.PI / up;
                    float k = r * (0.84f + 0.32f * hash(jj == 0 || jj == up ? 0 : ee, jj, 1410 + salt)), nx = cos(a) * cos(b), ny = sin(b), nz = sin(a) * cos(b);
                    c.corner(x + nx * k, y + ny * k * flat, z + nz * k, nx * 0.7f, 0.55f + 0.45f * ny, nz * 0.7f, 0.1f, 0.1f, Carpentry.CAP + 0.4f, 9f, Carpentry.dye(rgb, shade * (0.78f + 0.36f * ny + 0.16f * (hash(ee, jj, 1411 + salt) - 0.5f))), 0f);
                }
            }
        }
    }

    /** The same in a crown, lit as a part of it. */
    private static void mass(Carpentry c, float x, float y, float z, float r, float flat, int rgb, float shade, int round, int up, int salt, float cx, float cy, float cz, float wide, float deep) {
        for (int j = 0; j < up; j++) {
            for (int e = 0; e < round; e++) {
                for (int[] t : QUAD) {
                    int ee = (e + t[0]) % round, jj = j + t[1];
                    double a = ee * 6.2832 / round + salt, b = -1.5708 + jj * Math.PI / up;
                    float k = r * (0.84f + 0.32f * hash(jj == 0 || jj == up ? 0 : ee, jj, 1410 + salt)), nx = cos(a) * cos(b), ny = sin(b), nz = sin(a) * cos(b), px = x + nx * k, py = y + ny * k * flat, pz = z + nz * k;
                    float[] w = crown(px, py, pz, nx, ny, nz, cx, cy, cz, wide, deep);
                    c.corner(px, py, pz, w[0], w[1], w[2], 0.1f, 0.1f, Carpentry.CAP + 0.4f, 9f, Carpentry.dye(rgb, shade * (0.84f + 0.24f * ny)), 0f);
                }
            }
        }
    }

    private static final int[][] QUAD = {{0, 0}, {1, 0}, {1, 1}, {0, 0}, {1, 1}, {0, 1}};

    private static final int[] BARKS = {0xA0907C, 0xA88470, 0xECE8E0, 0xB8B4AC};
    /** Greens of the four kinds, and what they turn to. */
    private static final int[][] GREEN = {{0x8FA168, 0x869A60, 0x99A970}, {0x8AAE70, 0x80A668, 0x96B67C}, {0xB2C47C, 0xA8BC72, 0xBECC8A}, {0x7EA67A, 0x769E74, 0x8AAE84}},
            FALL = {{0xCCAA7C, 0xBC9468, 0xB4AC78}, {0xCC8470, 0xBC7060, 0xD49C7C}, {0xE2C880, 0xD4B870, 0xC8C084}, {0xD8A070, 0xC88C5C, 0xCCB078}};

    private static void broadleaf(Carpentry c, int state, int variant, int form, int level) {
        boolean birch = variant == BIRCH, oak = variant == OAK, bare = state == WINTER || state == DEAD, dead = state == DEAD;
        int salt = 1420 + variant * 7 + form * 3, bark = dead ? 0xB0A89C : BARKS[variant];
        float high = (birch ? 7.0f : oak ? 5.6f : variant == CHERRY ? 5.0f : 6.9f) * (0.95f + 0.10f * hash(form, 1f, salt)), fx = 0.35f * (hash(form, 2f, salt) - 0.5f), fz = 0.35f * (hash(form, 3f, salt) - 0.5f), fy = high * (birch ? 0.42f : oak ? 0.33f : 0.38f);
        float stout = birch ? 0.165f : oak ? 0.34f : 0.26f, wide = birch ? 0.80f : oak ? 1.66f : variant == CHERRY ? 1.22f : 1.14f, deep = birch ? 2.3f : oak ? 1.25f : variant == CHERRY ? 1.15f : 2.1f;
        // The trunk, wide at its foot.
        bough(c, 0f, -0.3f, 0f, fx * 0.5f, fy * 0.5f, fz * 0.5f, stout * 1.25f, stout * 0.86f, bark, 0.84f, 0.2f);
        bough(c, fx * 0.5f, fy * 0.48f, fz * 0.5f, fx, fy + 0.08f, fz, stout * 0.87f, stout * 0.74f, bark, 0.90f, 0.5f);
        for (int k = 0; k < (oak ? 6 : 4) && level == NEAR; k++) {
            float a = k * (oak ? 1.0472f : 1.5708f) + form;
            bough(c, stout * 0.5f * cos(a), 0.34f, stout * 0.5f * sin(a), stout * 2.2f * cos(a + 0.2f), -0.08f, stout * 2.2f * sin(a + 0.2f), stout * 0.52f, stout * 0.18f, bark, 0.80f, 0.15f * k);
        }
        if (birch && level == NEAR) {
            // Black marks across its white.
            int since = c.corners();
            for (int k = 0; k < 26; k++) {
                float h = hash(k, 4f, salt), y = 0.15f + (fy + 0.6f) * (k + h) / 26f, t = Math.min(1f, y / fy), a = h * 31f, rad = stout * (1.16f - 0.38f * t) + 0.006f, w = 0.035f + 0.06f * h;
                float cx = fx * t + rad * cos(a), cz = fz * t + rad * sin(a);
                Fields.strip(c, cx - w * sin(a), y, cz + w * cos(a), cx + w * sin(a), y + 0.01f, cz - w * cos(a), 1.5708f, 0f, 0.001f, Carpentry.dye(0x3A3430, 1f), Carpentry.dye(0x3A3430, 1f), 0.4f);
                c.log(cx - w * sin(a), y, cz + w * cos(a), cx + w * sin(a), y, cz - w * cos(a), 0.014f, 0.010f, Carpentry.CAP, 0.4f, Carpentry.dye(0x4A4440, 1f), 0f, 0f, 0f);
            }
            c.stiff(since);
        }
        // Clumps: at the ends of the limbs, at the top, and between.
        int limbs = oak ? 7 : 6, n = level >= FAR ? level == TINY ? 3 : 5 : limbs + 6;
        float[][] at = new float[n][];
        float mid = high * (birch ? 0.64f : oak ? 0.63f : 0.62f);
        for (int i = 0; i < n; i++) {
            float h = hash(i, 5f, salt), g = hash(i, 6f, salt), a = i * 6.2832f / limbs + 0.7f * h, y = mid + deep * (h - 0.40f), d = wide * (0.92f + 0.2f * g) * (deep > 2f ? 1.06f - 0.45f * Math.max(0f, h - 0.3f) : 1f), rad = (birch ? 0.60f : oak ? 0.88f : 0.80f) + 0.16f * g;
            if (level >= FAR) {
                // The whole of it in a few lumps.
                a = i * 2.2f + form;
                d = i == 0 ? 0f : wide * 0.62f;
                y = i == 0 ? high - wide * 0.72f : mid - 0.15f + 0.4f * h;
                rad = (birch ? 0.86f : oak ? 1.28f : 1.14f) * (level == TINY ? 1.12f : 1f);
            } else if (i == limbs) {
                d = 0.1f;
                y = high - 0.62f;
            } else if (i > limbs) {
                a = i * 2.4f;
                d = wide * 0.55f;
                y = mid + deep * (0.05f + 0.52f * h);
            }
            at[i] = new float[]{fx + d * cos(a), y, fz + d * sin(a), rad};
        }
        if (level < TINY || bare) {
            for (int i = 0; i < n; i++) {
                float[] p = at[i];
                float h = hash(i, 7f, salt), mx = fx + (p[0] - fx) * 0.55f, mz = fz + (p[2] - fz) * 0.55f, my = fy + (p[1] - fy) * 0.50f, r0 = stout * (i <= limbs ? 0.46f : 0.28f);
                if (!bare && level == FAR) {
                    break;
                }
                bough(c, fx, fy - 0.06f, fz, mx, my, mz, r0, r0 * 0.66f, bark, 0.88f, h);
                float far = dead && h < 0.35f ? 0.45f : 1f, ex = mx + (p[0] - mx) * far, ey = my + (p[1] - my) * far, ez = mz + (p[2] - mz) * far;
                bough(c, mx, my, mz, ex, ey, ez, r0 * 0.68f, dead ? r0 * 0.30f : r0 * 0.24f, bark, 0.94f, h);
                int twigs = !bare ? level == NEAR ? 3 : 0 : dead ? level == NEAR ? 5 : 3 : level == NEAR ? 11 : level == MID ? 8 : level == FAR ? 6 : 3, since = c.corners();
                for (int k = 0; k < twigs; k++) {
                    float g = hash(k, i, salt + 1), a = k * 2.4f + h * 6f, t = (0.35f + 0.65f * g) * far, bx = mx + (p[0] - mx) * t, by = my + (p[1] - my) * t, bz = mz + (p[2] - mz) * t, l = p[3] * (0.72f + 0.45f * hash(i, k, salt + 2)) * (level >= FAR ? 0.8f : 1f), up = l * (birch ? 0.15f + 0.5f * g : 0.30f + 0.65f * g);
                    float qx = bx + l * 0.7f * cos(a), qy = by + up * 0.5f, qz = bz + l * 0.7f * sin(a), rad = level == NEAR ? 0.022f : level == MID ? 0.026f : level == FAR ? 0.050f : 0.09f, tip = birch ? -0.45f : 0.6f;
                    bough(c, bx, by, bz, qx, qy, qz, rad, rad * 0.65f, birch ? 0x8A746A : bark, 0.95f, g);
                    bough(c, qx, qy, qz, qx + l * 0.34f * cos(a + 0.5f), qy + up * tip, qz + l * 0.34f * sin(a + 0.5f), rad * 0.65f, rad * 0.2f, birch ? 0x8A746A : bark, 1f, g);
                    for (int q = 0; q < 2 && level <= MID && !dead; q++) {
                        float b = a + (q == 0 ? -0.9f : 0.9f), u = 0.45f + 0.4f * q, sx = bx + (qx - bx) * u, sy = by + (qy - by) * u, sz = bz + (qz - bz) * u;
                        bough(c, sx, sy, sz, sx + l * 0.38f * cos(b), sy + l * (birch ? -0.10f : 0.26f), sz + l * 0.38f * sin(b), rad * 0.6f, rad * 0.25f, birch ? 0x8A746A : bark, 1f, g);
                    }
                }
                c.sways(since, 2f, 0.10f, BENDS);
            }
        }
        if (bare) {
            return;
        }
        int[] dye = state == AUTUMN ? FALL[variant] : state == WITHERED ? new int[]{0xB8A884, 0xA49878, 0xB0A47C} : GREEN[variant];
        float fresh = state == SPRING ? 1.16f : 1f;
        boolean blossom = state == SPRING && variant == CHERRY;
        int leaves = level == NEAR ? 150 : level == MID ? 34 : level == FAR ? 14 : 0, since = c.corners();
        float size = (level == NEAR ? 0.20f : level == MID ? 0.36f : 0.54f) * (oak ? 1.12f : birch ? 0.82f : 1f);
        for (int i = 0; i < n; i++) {
            float[] p = at[i];
            boolean thin = state == WITHERED;
            if (thin && level < FAR && hash(i, 8f, salt) < 0.30f) {
                continue;
            }
            int inside = blossom && level >= FAR ? 0xF6E4E8 : dye[i % 3];
            mass(c, p[0], p[1] - 0.05f, p[2], p[3] * (level == NEAR ? 0.62f : level == MID ? 0.82f : 0.96f) * (thin ? 0.7f : 1f), birch ? 1.05f : 0.82f, inside, fresh * (level == NEAR ? 0.66f : level == MID ? 0.74f : 0.88f) * (0.80f + 0.26f * height(p[1], mid, deep)), level == NEAR ? 8 : level == MID ? 6 : 5, level <= MID ? 4 : 3, i + salt, fx, mid - 0.3f * deep, fz, wide, deep);
            for (int k = 0; k < (thin ? leaves / 2 : leaves); k++) {
                float h = hash(k, i, salt + 3), g = hash(k, i, salt + 4), e = hash(k, i, salt + 5), y = 1f - 1.8f * (k + 0.5f) / leaves, a = k * 2.39996f + i, q = (float) Math.sqrt(Math.max(0f, 1f - y * y)), far = p[3] * (level == NEAR ? 0.78f + 0.32f * h : 0.88f + 0.16f * h);
                float nx = q * cos(a), nz = q * sin(a), x = p[0] + nx * far, yy = p[1] + y * far * (birch ? 1.05f : 0.82f), z = p[2] + nz * far, lit = (0.66f + 0.15f * y + 0.30f * height(yy, mid, deep) + 0.10f * g) * (0.93f + 0.10f * h) * fresh;
                float[] w = crown(x, yy, z, nx, y, nz, fx, mid - 0.3f * deep, fz, wide, deep);
                boolean flower = blossom && e < 0.68f;
                // A clump is of one green, with a few leaves of another.
                leaf(c, x, yy, z, nx, y, nz, w[0], w[1], w[2], size * (0.78f + 0.44f * e), h * 6.28f, Carpentry.dye(flower ? 0xFAEEF0 : dye[g < 0.68f ? i % 3 : (int) (h * 2.99f)], flower ? 0.76f + 0.3f * lit : lit * 1.10f), Math.min(0.98f, 0.06f * i + 0.05f * g));
            }
        }
        for (int i = 0; i < 24 && birch && level == NEAR; i++) {
            // Its thin shoots hang, leafy to the end.
            float h = hash(i, 9f, salt), a = i * 2.4f, d = wide * (0.95f + 0.45f * h), x = fx + d * cos(a), z = fz + d * sin(a), y = mid - 0.1f + 0.9f * hash(i, 10f, salt);
            bough(c, x, y, z, x + 0.14f * cos(a), y - 0.85f, z + 0.14f * sin(a), 0.012f, 0.005f, 0x8A746A, 1f, h);
            for (int k = 0; k < 7; k++) {
                float t = (k + 1f) / 7f, g = hash(k, i, salt + 6);
                leaf(c, x + 0.14f * t * cos(a), y - 0.85f * t, z + 0.14f * t * sin(a), cos(a), 0.2f, sin(a), size * 0.85f, g * 6.28f, Carpentry.dye(dye[(int) (g * 2.99f)], (0.84f + 0.3f * g) * fresh), h * 0.98f);
            }
        }
        c.sways(since, 2f, 0.10f, BENDS);
    }

    /** How high in the crown a place is, 0 at its foot .. 1 at its top. */
    private static float height(float y, float mid, float deep) {
        return Math.max(0f, Math.min(1f, (y - mid + 0.5f * deep + 0.5f) / (1.3f * deep + 1f)));
    }

    /** The way a place on a crown is lit: partly as its own clump, more as the whole of it. */
    private static float[] crown(float x, float y, float z, float nx, float ny, float nz, float cx, float cy, float cz, float wide, float deep) {
        float ux = (x - cx) / (wide + 0.5f), uy = (y - cy) / (0.6f * deep + 0.7f), uz = (z - cz) / (wide + 0.5f), l = Math.max(0.3f, (float) Math.sqrt(ux * ux + uy * uy + uz * uz));
        float ox = 0.48f * nx + 0.62f * ux / l, oy = 0.48f * ny + 0.62f * uy / l + 0.16f, oz = 0.48f * nz + 0.62f * uz / l, m = Math.max(0.05f, (float) Math.sqrt(ox * ox + oy * oy + oz * oz));
        return new float[]{ox / m, oy / m, oz / m};
    }

    /** One side of a bough of needles: a strip the shader cuts into leaflets, drooping and turned up at its end. */
    private static void spray(Carpentry c, float x, float y, float z, float a, float len, float droop, float wide, int parts, float tilt, int rgb, float shade, float own) {
        float dx = cos(a), dz = sin(a);
        for (int k = 0; k < parts; k++) {
            float[] t = {k / (float) parts, k / (float) parts, (k + 1f) / parts, (k + 1f) / parts}, side = {-1f, 1f, 1f, -1f};
            for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
                float u = t[i], s = side[i] * wide, h = y - droop * u + droop * 0.55f * u * u * u - Math.abs(s) * 0.35f + s * tilt;
                c.corner(x + dx * len * u - dz * s, h, z + dz * len * u + dx * s, dx * 0.45f - dz * side[i] * 0.22f, 0.80f, dz * 0.45f + dx * side[i] * 0.22f, u, side[i], Carpentry.FROND + own, 9f, Carpentry.dye(rgb, shade * (0.74f + 0.42f * u)), 0f);
            }
        }
    }

    /** A skirt of a cone, ragged at its foot. */
    private static void skirt(Carpentry c, float x, float z, float low, float high, float r, float top, int round, int rgb, float shade, int salt) {
        for (int e = 0; e < round; e++) {
            for (int[] t : QUAD) {
                int ee = (e + t[0]) % round;
                double a = ee * 6.2832 / round + salt;
                float h = hash(ee, salt, 1440), rad = t[1] == 0 ? r * (ee % 2 == 0 ? 1.06f : 0.82f) * (0.92f + 0.16f * h) : top, y = t[1] == 0 ? low + (ee % 2 == 0 ? -0.08f : 0.10f) : high;
                c.corner(x + cos(a) * rad, y, z + sin(a) * rad, cos(a) * 0.55f, 0.75f, sin(a) * 0.55f, 0.1f, 0.1f, Carpentry.CAP + 0.4f, 9f, Carpentry.dye(rgb, shade * (t[1] == 0 ? 1.08f : 0.66f) * (0.9f + 0.2f * h)), 0f);
            }
        }
    }

    private static void spruce(Carpentry c, int state, int variant, int form, int level) {
        int salt = 1450 + variant * 5 + form * 2, bark = state == DEAD ? 0xB4ACA0 : 0x9A8470;
        boolean dead = state == DEAD, dry = state == WITHERED;
        int rgb = dry ? 0xC0A47C : variant == 1 ? 0x809A86 : variant == 3 ? 0x8AA678 : 0x789670, young = dry ? 0xCCB488 : state == SPRING ? 0xA8C48C : variant == 1 ? 0x9CB6A4 : 0x98B488;
        float high = 6.7f * (0.92f + 0.14f * hash(form, 1f, salt)), lean = 0.25f * (hash(form, 2f, salt) - 0.5f), wide = 1.72f * (0.94f + 0.12f * hash(form, 3f, salt)), base = 0.72f, fresh = state == SPRING ? 1.08f : 1f;
        bough(c, 0f, -0.3f, 0f, lean * 0.5f, high * 0.5f, 0f, 0.235f, 0.13f, bark, 0.82f, 0.3f);
        if (level < TINY || dead) {
            bough(c, lean * 0.5f, high * 0.49f, 0f, lean, dead ? high * 0.90f : high - 0.25f, 0f, level > MID ? 0.14f : 0.13f, 0.028f, bark, 0.88f, 0.6f);
        }
        int rows = level == NEAR ? 17 : level == MID ? 10 : level == FAR ? 6 : 4, since = c.corners();
        for (int i = 0; i < rows; i++) {
            float t = i / (rows - 1f), y = base + (high - base - 0.45f) * t, rad = wide * (float) Math.pow(1f - t, 0.82) * (0.92f + 0.16f * hash(i, 4f, salt)) + 0.16f, cx = lean * y / high, gap = (high - base - 0.45f) / (rows - 1f);
            if (dead) {
                int m = level == NEAR ? 6 : level == MID ? 4 : 2;
                for (int k = 0; k < m; k++) {
                    // Broken sticks, hanging.
                    float h = hash(k, i, salt + 1), a = k * 6.2832f / m + i * 1.3f, l = rad * (0.25f + 0.6f * h), w = level == NEAR ? 0.024f : level == MID ? 0.032f : 0.06f;
                    bough(c, cx, y, 0f, cx + l * cos(a), y - 0.22f * l, l * sin(a), w, w * 0.4f, bark, 0.95f, h);
                }
                continue;
            }
            if (level >= FAR) {
                skirt(c, cx, 0f, y - 0.10f, y + gap * 1.25f, rad * 1.02f, rad * 0.16f, level == FAR ? 10 : 6, i % 2 == 0 ? rgb : young, fresh * 0.94f, i + salt);
                continue;
            }
            // Dark within, so that one does not see through it.
            skirt(c, cx, 0f, y - 0.16f, y + gap * 0.9f, rad * (dry ? 0.34f : 0.62f), 0.03f, level == NEAR ? 9 : 6, rgb, fresh * 0.46f, i + salt);
            int boughs = level == NEAR ? 7 + (int) (rad * 3.2f) : 5 + (int) (rad * 2.2f);
            for (int k = 0; k < boughs; k++) {
                float h = hash(k, i, salt + 2), g = hash(k, i, salt + 3), a = (k + 0.5f * (i & 1)) * 6.2832f / boughs + 0.5f * h, l = rad * (0.86f + 0.26f * g), droop = 0.30f * l + 0.05f;
                if (dry && h < 0.42f) {
                    bough(c, cx, y, 0f, cx + l * 0.8f * cos(a), y - droop * 0.8f, l * 0.8f * sin(a), 0.022f, 0.008f, bark, 0.95f, h);
                    continue;
                }
                float shade = fresh * (0.86f + 0.30f * g), w = level == NEAR ? 0.13f + 0.20f * l : 0.20f + 0.24f * l;
                spray(c, cx, y, 0f, a, l, droop, w, level == NEAR ? 3 : 1, 0f, h < 0.3f ? young : rgb, shade, g * 0.98f);
                if (level == NEAR) {
                    // A second one over it, shorter and turned a little, with the young shoots.
                    spray(c, cx, y + 0.10f, 0f, a + 0.34f, l * 0.74f, droop * 0.7f, w * 0.8f, 2, 0.2f, young, shade * 0.98f, h * 0.98f);
                }
            }
        }
        if (!dead) {
            skirt(c, lean, 0f, high - 0.62f, high + 0.12f, 0.20f, 0.01f, level == NEAR ? 8 : 5, young, fresh, salt);
        }
        for (int i = 0; i < 16 && level == NEAR && (state == AUTUMN || state == WINTER); i++) {
            // Cones hung from the upper boughs.
            float y = high * (0.60f + 0.28f * hash(i, 5f, salt)), a = i * 2.4f, out = wide * (1f - y / high) * 1.05f;
            c.log(lean * y / high + out * cos(a), y - 0.10f, out * sin(a), lean * y / high + out * cos(a), y - 0.34f, out * sin(a), 0.045f, 0.028f, Carpentry.SCALES, 0.4f, Carpentry.dye(0xB08A64, 0.95f), 0f, 0f, 0f);
        }
        c.sways(since, 2f, 0.07f, BENDS);
    }

    /** Scots pine: a tall bare trunk, red in its upper half, and flat clouds of needles on crooked boughs. */
    private static void pine(Carpentry c, int state, int form, int level) {
        int salt = 1480 + form, bark = state == DEAD ? 0xB4ACA0 : 0x9C8676, red = state == DEAD ? 0xB8B0A4 : 0xD29A74;
        boolean dead = state == DEAD, dry = state == WITHERED;
        int rgb = dry ? 0xBCA47C : state == SPRING ? 0x98AE84 : 0x869E7C, young = dry ? 0xC8B488 : 0xA2B890;
        float high = 6.6f * (0.94f + 0.12f * hash(form, 1f, salt)), tx = 0.5f * (hash(form, 2f, salt) - 0.5f), ty = high * 0.88f;
        bough(c, 0f, -0.3f, 0f, tx * 0.45f, ty * 0.46f, 0f, 0.26f, 0.185f, bark, 0.84f, 0.3f);
        bough(c, tx * 0.44f, ty * 0.45f, 0f, tx, ty, 0f, 0.182f, level > MID ? 0.08f : 0.072f, red, 0.92f, 0.6f);
        int clouds = level == NEAR ? 13 : level == MID ? 11 : level == FAR ? 6 : 4, since = c.corners();
        for (int i = 0; i < clouds; i++) {
            float t = i / (clouds - 1f), h = hash(i, 3f, salt), a = i * 2.4f + 0.6f * h, out = (1.55f - 1.15f * t) * (0.72f + 0.42f * hash(i, 4f, salt)), from = 0.62f + 0.36f * t, rad = (level >= FAR ? 0.98f : 0.70f) + 0.24f * hash(i, 5f, salt);
            float bx = tx * from, by = ty * from, x = bx + out * cos(a), y = by + 0.16f + 0.30f * h, z = out * sin(a);
            if (level < FAR || dead) {
                bough(c, bx, by, 0f, bx + (x - bx) * 0.5f, by + (y - by) * 0.3f, z * 0.5f, 0.072f, 0.048f, red, 0.90f, h);
                bough(c, bx + (x - bx) * 0.5f, by + (y - by) * 0.3f, z * 0.5f, x, y, z, 0.050f, 0.020f, red, 0.95f, h);
            }
            if (dead) {
                for (int k = 0; k < 4 && level <= MID; k++) {
                    float b = k * 1.7f + h * 6f;
                    bough(c, x, y, z, x + 0.42f * cos(b), y + 0.14f, z + 0.42f * sin(b), 0.022f, 0.007f, red, 1f, h);
                }
                continue;
            }
            if (dry && h < 0.35f) {
                continue;
            }
            mass(c, x, y + 0.05f, z, rad * (level == NEAR ? 0.72f : level == MID ? 0.86f : 1f), 0.40f, rgb, level == NEAR ? 0.52f : level == MID ? 0.70f : 0.90f, level == NEAR ? 8 : 6, level == TINY ? 2 : 3, i + salt);
            int tufts = level == NEAR ? 46 : level == MID ? 10 : 0;
            for (int k = 0; k < tufts; k++) {
                // Brushes of needles standing up out of it.
                float g = hash(k, i, salt + 1), b = k * 2.4f, q = (float) Math.sqrt((k + 0.5f) / tufts), up = 0.40f * rad * (float) Math.sqrt(Math.max(0f, 1f - q * q)), px = x + rad * q * cos(b), pz = z + rad * q * sin(b), py = y + 0.02f + up, l = level == NEAR ? 0.20f : 0.34f;
                for (int e = 0; e < (level == NEAR ? 5 : 3); e++) {
                    float d = e * (level == NEAR ? 1.2566f : 2.094f) + g * 6f;
                    Fields.strip(c, px, py - 0.03f, pz, px + l * (0.62f * cos(d) + 0.45f * q * cos(b)), py + l * (0.85f - 0.35f * q), pz + l * (0.62f * sin(d) + 0.45f * q * sin(b)), d + 1.5708f, level == NEAR ? 0.030f : 0.085f, 0f, Carpentry.dye(rgb, 0.72f + 0.2f * g), Carpentry.dye(g < 0.5f ? young : rgb, 0.96f + 0.25f * g), h * 0.98f);
                }
            }
        }
        c.sways(since, 2f, 0.08f, BENDS);
    }

    private static final int HAWTHORN = 1, BROOM = 2, ROSE = 3;
    private static final int[][] BUSHES = {{0x90A674, 0x80966A, 0xA2B684}, {0x889E70, 0x789064, 0x98AC7E}, {0x94AA78, 0x86A06C, 0xA6B888}, {0x8EA47C, 0x7E966E, 0xA0B48C}},
            TURNED = {{0xD6BC80, 0xC6A870, 0xBCB47C}, {0xC48C70, 0xB47C60, 0xC8A074}, {0xB8AC78, 0xA89C6C, 0xC4B480}, {0xCC9C74, 0xBC8864, 0xC0AC7C}};

    /** Many stems from one root. Hazel plain, hawthorn with its haws, broom all rods and yellow flowers, a rose arching over with hips. */
    private static void bush(Carpentry c, int state, int variant, int form, int level) {
        int salt = 1500 + variant * 5 + form * 2, bark = state == DEAD ? 0xB0A898 : variant == BROOM ? 0x9CA878 : 0xA0907C;
        boolean bare = state == WINTER || state == DEAD, broom = variant == BROOM, rose = variant == ROSE;
        float high = (variant == 0 ? 1.95f : variant == HAWTHORN ? 1.80f : broom ? 1.55f : 1.45f) * (0.94f + 0.12f * hash(form, 1f, salt)), wide = rose ? 1.02f : broom ? 0.72f : 0.86f;
        int stems = level == NEAR ? broom ? 20 : 11 : level == MID ? 7 : bare ? 5 : 0, since = c.corners();
        float w = level == NEAR ? 0.030f : level == MID ? 0.034f : 0.060f;
        for (int i = 0; i < stems; i++) {
            float h = hash(i, 2f, salt), g = hash(i, 3f, salt), a = i * 2.4f + h, out = wide * (0.35f + 0.60f * g), ty = high * (0.66f + 0.30f * h), mx = out * 0.42f * cos(a), mz = out * 0.42f * sin(a), my = ty * (rose ? 0.72f : 0.56f), ex = out * cos(a), ez = out * sin(a), ey = rose ? ty * 0.78f : ty;
            bough(c, 0.07f * cos(a), -0.06f, 0.07f * sin(a), mx, my, mz, w, w * 0.72f, bark, 0.84f, h);
            bough(c, mx, my, mz, ex, ey, ez, w * 0.72f, w * 0.30f, bark, 0.94f, h);
            int twigs = bare ? level == NEAR ? 7 : level == MID ? 4 : 1 : broom && level <= MID ? level == NEAR ? 7 : 3 : level == NEAR ? 2 : 0;
            for (int k = 0; k < twigs; k++) {
                float e = hash(k, i, salt + 1), b = a + (e - 0.5f) * (broom ? 1.3f : 3.4f), t = 0.30f + 0.70f * (k + e) / twigs, bx = mx + (ex - mx) * t, by = my + (ey - my) * t, bz = mz + (ez - mz) * t, l = (broom ? 0.30f : 0.36f) * (0.7f + 0.6f * e), r0 = level == NEAR ? 0.012f : level == MID ? 0.018f : 0.045f;
                bough(c, bx, by, bz, bx + l * (broom ? 0.4f : 0.8f) * cos(b), by + l * (broom ? 1.1f : 0.5f), bz + l * (broom ? 0.4f : 0.8f) * sin(b), r0, r0 * 0.35f, broom && !bare ? 0x98B07C : bark, 1f, e);
            }
        }
        c.sways(since, 0.25f, 0.34f, BENDS);
        if (!bare) {
            foliage(c, state, variant, form, level, high, wide);
        }
        if (level < FAR && state != DEAD && state != SPRING && (variant == HAWTHORN || rose) && !(state == SUMMER && level == MID)) {
            // Haws and hips; green in summer, and some left in winter for the birds.
            since = c.corners();
            int n = level == NEAR ? state == WINTER ? 22 : 44 : 14;
            for (int k = 0; k < n; k++) {
                float h = hash(k, 4f, salt), g = hash(k, 5f, salt), a = k * 2.4f, y = high * (0.30f + 0.58f * g), q = wide * (float) Math.sqrt(Math.max(0.05f, 1f - Math.pow(2f * g - 0.9f, 2))) * (0.84f + 0.10f * h);
                berry(c, q * cos(a), y, q * sin(a), (level == NEAR ? rose ? 0.036f : 0.028f : 0.060f), state == SUMMER ? 0xB4C080 : rose ? 0xD8603C : 0xC84C44, rose ? 1.5f : 1f, h, level);
            }
            c.sways(since, 0.25f, 0.34f, BENDS);
        }
        int blades = level == NEAR ? 26 : level == MID ? 7 : 0;
        for (int k = 0; k < blades; k++) {
            // Grass the scythe and the sheep do not reach.
            float h = hash(k, 6f, salt), a = k * 2.4f, d = 0.25f + 0.45f * h, tall = 0.26f + 0.24f * hash(k, 7f, salt);
            int rgb = state == WINTER ? 0xC4B890 : state >= AUTUMN ? 0xB8B484 : 0x9CB47C;
            Fields.blade(c, d * cos(a), -0.03f, d * sin(a), a + h, 0.16f, tall, tall * 0.3f, level == NEAR ? 0.016f : 0.036f, 2, Carpentry.dye(rgb, 0.55f), Carpentry.dye(rgb, 0.95f), h * 0.98f);
        }
    }

    private static void foliage(Carpentry c, int state, int variant, int form, int level, float high, float wide) {
        int salt = 1520 + variant * 5 + form * 2, n = level == NEAR ? 9 : level == MID ? 6 : level == FAR ? 2 : 1, since = c.corners();
        boolean broom = variant == BROOM, dry = state == WITHERED;
        int[] dye = state == AUTUMN ? TURNED[variant] : dry ? new int[]{0xB8AC88, 0xA89C78, 0xB0A880} : BUSHES[variant];
        int bloom = state != SPRING || variant == 0 ? 0 : variant == HAWTHORN ? 0xFAF4EE : broom ? 0xF4D868 : 0xF4C4D0;
        float fresh = state == SPRING ? 1.14f : 1f, size = level == NEAR ? broom ? 0.10f : 0.165f : level == MID ? 0.24f : 0.42f, share = bloom == 0 ? 0f : variant == ROSE ? 0.16f : 0.42f;
        int leaves = level == NEAR ? broom ? 120 : 96 : level == MID ? 15 : level == FAR ? 9 : 0;
        for (int i = 0; i < n; i++) {
            float h = hash(i, 1f, salt), g = hash(i, 2f, salt), a = i * 2.4f + form, d = n == 1 ? 0f : wide * (level == FAR ? 0.34f : 0.20f + 0.42f * g), rad = n == 1 ? wide * 1.02f : level == FAR ? wide * 0.80f : wide * (0.44f + 0.14f * h), y = n <= 2 ? high * 0.52f : high * (0.36f + 0.42f * h), x = d * cos(a), z = d * sin(a), flat = n <= 2 ? high * 0.50f / rad : broom ? 1.15f : 0.92f;
            if (dry && level < FAR && h < 0.3f) {
                continue;
            }
            mass(c, x, y - 0.03f, z, rad * (level == NEAR ? 0.56f : level == MID ? 0.84f : 0.96f), flat, bloom != 0 && level >= FAR && share > 0.3f ? mix(dye[i % 3], bloom, 0.55f) : dye[i % 3], fresh * (level == NEAR ? 0.58f : level == MID ? 0.72f : 0.88f), level == NEAR ? 7 : 5, level <= MID ? 4 : 3, i + salt);
            for (int k = 0; k < (dry ? leaves / 2 : leaves); k++) {
                float e = hash(k, i, salt + 3), q = hash(k, i, salt + 4), u = hash(k, i, salt + 5), up = 1f - 1.75f * (k + 0.5f) / leaves, b = k * 2.39996f + i, ring = (float) Math.sqrt(Math.max(0f, 1f - up * up)), far = rad * (0.70f + 0.40f * e);
                float nx = ring * cos(b), nz = ring * sin(b), px = x + nx * far, py = Math.max(0.10f, y + up * far * flat), pz = z + nz * far, lit = (0.66f + 0.20f * up + 0.26f * Math.min(1f, py / high) + 0.11f * q) * (0.93f + 0.10f * e) * fresh;
                boolean flower = u < share;
                if (flower && level == NEAR) {
                    Fields.flower(c, px + nx * 0.02f, py + 0.01f, pz + nz * 0.02f, variant == ROSE ? 0.062f : broom ? 0.036f : 0.034f, bloom, variant == ROSE ? 0xE8D080 : 0xD8CC90, level, e * 0.98f);
                    if (k % 2 == 0) {
                        continue;
                    }
                }
                flower &= level > NEAR;
                leaf(c, px, py, pz, nx, up, nz, size * (0.78f + 0.44f * u), e * 6.28f, Carpentry.dye(flower ? bloom : dye[(int) (q * 2.99f)], flower ? 0.82f + 0.26f * lit : lit * 1.10f), Math.min(0.98f, 0.07f * i + 0.05f * q));
            }
        }
        c.sways(since, 0.25f, 0.34f, BENDS);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int k = 16; k >= 0; k -= 8) {
            int x = a >> k & 255, y = b >> k & 255;
            out |= Math.round(x + (y - x) * t) << k;
        }
        return out;
    }

    private static void berry(Carpentry c, float x, float y, float z, float r, int rgb, float tall, float own, int level) {
        int round = level == NEAR ? 5 : 4;
        float[] up = {-1f, 0f, 1f}, wide = {0.1f, 1f, 0.1f};
        for (int j = 0; j < 2; j++) {
            for (int e = 0; e < round; e++) {
                for (int[] t : QUAD) {
                    int jj = j + t[1];
                    double a = (e + t[0]) * 6.2832 / round;
                    c.corner(x + cos(a) * r * wide[jj], y + r * tall * up[jj], z + sin(a) * r * wide[jj], cos(a) * 0.7f, 0.5f + 0.5f * up[jj], sin(a) * 0.7f, 0.2f * up[jj], 0.1f, Carpentry.CAP + 0.4f, 9f, Carpentry.dye(rgb, 0.92f + 0.16f * up[jj]), 0f);
                }
            }
        }
    }

    /** What the reeds are through the year: blade and stalk, and the plume. */
    private static final int[] BLADE = {0xA0BC78, 0x90AC6C, 0xD4C088, 0xDCD0A8, 0xC4B890, 0xB8B098}, PLUME = {0xC8B898, 0xA88C80, 0xB89C80, 0xDCD0B8, 0xB0A488, 0xB0A488};

    /** Reeds with plumes that hang to one side; in every fourth and third clump bulrushes stand instead. */
    private static void reeds(Carpentry c, int state, int variant, int form, int level) {
        int salt = 1540 + variant * 5 + form * 2;
        boolean rush = variant >= 2, short1 = state == WITHERED || state == DEAD;
        float high = short1 ? 0.75f : (rush ? 2.15f : 2.55f) * (state == SPRING ? 0.74f : 1f);
        int stalks = level == NEAR ? 30 : level == MID ? 13 : level == FAR ? 6 : 3, rgb = BLADE[state], old = mix(rgb, 0xD0C090, 0.4f);
        float w = level == NEAR ? 0.018f : level == MID ? 0.036f : level == FAR ? 0.085f : 0.16f;
        for (int i = 0; i < stalks; i++) {
            float h = hash(i, 1f, salt), g = hash(i, 2f, salt), e = hash(i, 3f, salt), a = i * 2.4f + h, d = 0.52f * (float) Math.sqrt((i + 0.4f) / stalks), x = d * cos(a), z = d * sin(a), tall = high * (0.74f + 0.34f * g), lean = 0.10f * tall, tx = x + lean * (cos(a) + 0.5f) * 0.8f, tz = z + lean * (sin(a) - 0.5f) * 0.8f, own = e * 0.98f, shade = 0.84f + 0.30f * h;
            float[] low = Carpentry.dye(old, 0.50f * shade), mid = Carpentry.dye(rgb, 0.90f * shade), top = Carpentry.dye(rgb, 1.06f * shade);
            boolean broken = !short1 && h < (state == WINTER ? 0.32f : 0.06f);
            if (level >= FAR) {
                Fields.strip(c, x, -0.05f, z, tx, tall, tz, -0.785f, w, w * 0.35f, mid, Carpentry.dye(state == SPRING || short1 || rush ? rgb : mix(rgb, PLUME[state], 0.6f), 1.04f * shade), own);
                continue;
            }
            float bx = x + (tx - x) * 0.55f, by = tall * 0.56f, bz = z + (tz - z) * 0.55f;
            Fields.strip(c, x, -0.06f, z, bx, by, bz, level == NEAR ? a : -0.785f, w, w * 0.85f, low, mid, own);
            if (broken) {
                Fields.strip(c, bx, by, bz, bx + 0.55f * cos(a), by * 0.55f, bz + 0.55f * sin(a), a + 1.57f, w * 0.85f, w * 0.4f, mid, mid, own);
                continue;
            }
            Fields.strip(c, bx, by, bz, tx, tall, tz, level == NEAR ? a : -0.785f, w * 0.85f, w * 0.5f, mid, top, own);
            for (int k = 0; k < (short1 ? 0 : level == NEAR ? rush ? 2 : 5 : 2); k++) {
                // Long blades off the stalk, all the way up; those of a bulrush from its root.
                float q = hash(k, i, salt + 1), t = rush ? 0.02f : 0.24f + 0.14f * k, b = a + k * 2.5f + q, l = rush ? 0.30f + 0.2f * q : 0.50f + 0.25f * q, up = rush ? tall * (0.80f + 0.25f * q) : 0.40f, hang = rush ? tall * 0.16f : 0.34f + 0.22f * q;
                Fields.blade(c, x + (tx - x) * t, tall * t, z + (tz - z) * t, b, l, up, hang, w * (rush ? 1.5f : 1.3f), level == NEAR ? 3 : 2, mid, top, own);
            }
            if (state == SPRING || short1) {
                continue;
            }
            if (rush) {
                if (g < 0.55f) {
                    float r0 = level == NEAR ? 0.056f : 0.064f;
                    int brown = state == WINTER ? 0xB09C84 : 0x94705C, since = c.corners();
                    c.log(tx, tall, tz, tx + 0.02f, tall + 0.36f, tz - 0.02f, r0, r0 * 0.9f, Carpentry.CAP, own, Carpentry.dye(brown, 0.95f), 0f, 0f, 0f);
                    c.sways(since, 0f, 1f, BENDS);
                    Fields.strip(c, tx + 0.02f, tall + 0.36f, tz - 0.02f, tx + 0.03f, tall + 0.54f, tz - 0.03f, -0.785f, 0.012f, 0.004f, top, top, own);
                }
            } else {
                // The plume: soft branches off its stalk, all blown to the same side.
                float[] soft = Carpentry.dye(PLUME[state], 0.92f * shade), pale = Carpentry.dye(PLUME[state], 1.16f * shade);
                for (int k = 0; k < (level == NEAR ? 8 : 3); k++) {
                    float q = hash(k, i, salt + 2), t = k / (level == NEAR ? 8f : 3f), b = -0.785f + 2.2f * (q - 0.5f), l = (0.26f - 0.12f * t) * (level == NEAR ? 1f : 1.2f);
                    Fields.strip(c, tx, tall - 0.06f + 0.34f * t, tz, tx + l * cos(b), tall + 0.06f + 0.36f * t - 0.10f * q, tz + l * sin(b), b + 1.57f, level == NEAR ? 0.022f : 0.055f, level == NEAR ? 0.008f : 0.02f, soft, pale, own);
                }
            }
        }
    }
}
