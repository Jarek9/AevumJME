package pl.aevum.render.solid;

import com.jme3.scene.Mesh;
import java.util.HashMap;
import java.util.Map;
import pl.aevum.sim.Building;

/**
 * What the sixteen kinds of building look like, whole, going up and fallen in.
 *
 * Each is made once for a look and a distance, its front toward +z, standing
 * at nought, in the measure of Joinery: a cottage is 3.7 long. SIZE brings it
 * down to the five tiles a plot has.
 */
final class Village {

    static final int NEAR = 0, FAR = 1;
    /** How far along: a pegged plot, walls, rafters, half a roof, done; and a ruin. */
    static final int PLOT = 0, WALLS = 1, RAFTERS = 2, ROOFING = 3, DONE = 4, RUIN = 5;
    static final float SIZE = 0.82f;
    private static final int OAK = 0x94836A, BOARD = 0xA8967A, FRESH = 0xD6C096, IRON = 0x86817A, HEMP = 0xC4B48E, LAMP = 60;

    private final Map<Integer, Mesh> made = new HashMap<>();
    private int left;

    /** Fine ones that may be made for this picture: one takes some milliseconds. */
    void begin() {
        left = 2;
    }

    /** @param look which of its kind, 0..7: the way of building of its village in the upper bits, its own in the lowest */
    Mesh of(Building.Type type, int look, int stage, int level) {
        int key = ((type.ordinal() * 8 + (look & 7)) * 8 + stage) * 2;
        Mesh m = made.get(key + level);
        if (m != null) {
            return m;
        }
        if (level == NEAR && --left < 0) {
            return of(type, look, stage, FAR);
        }
        Carpentry c = new Carpentry();
        c.plain = level == FAR;
        if (stage == PLOT && type != Building.Type.BONFIRE) {
            plot(c);
        } else {
            build(c, type, look & 7, stage);
        }
        m = c.mesh();
        made.put(key + level, m);
        return m;
    }

    /** How a house is built, for those that are houses; null for the others. */
    private static Joinery house(Building.Type type, int look) {
        int way = look >> 1;
        switch (type) {
            case HUT:
                return new Joinery(way, false);
            case GRANARY:
                return new Workshops(0);
            case HEALER:
                return new Joinery(Joinery.PLANKED, false);
            case BAKERY:
                return new Joinery(1, false);
            case FORGE:
                return new Workshops(4);
            case LIBRARY:
                return new Joinery(1, true);
            case WORKSHOP:
                return new Workshops(2);
            case TOWNHALL:
                return new Joinery(0, true);
            case TAVERN:
                return new Joinery(3, true);
            default:
                return null;
        }
    }

    /** Where the smoke comes out of it: across, up, toward the front, in the measure of the model; null where there is none. */
    static float[] vent(Building.Type type, int look) {
        if (type == Building.Type.FORGE) {
            return new float[]{(float) Workshops.FLUE[0], (float) Workshops.FLUE[1], (float) Workshops.FLUE[2]};
        }
        if (type == Building.Type.WORKSHOP) {
            return null;
        }
        Joinery j = type == Building.Type.GRANARY ? null : house(type, look);
        return j == null ? null : j.vent(look & 1);
    }

    /** Where light falls out of it at night: {across, out, half as wide, whether by the end wall}; the last is the door. Null for what has none. */
    static float[][] lights(Building.Type type, int look) {
        Joinery j = house(type, look);
        if (j == null) {
            return null;
        }
        float[][] w = j.windows(j.style), out = new float[w.length + 1][];
        for (int k = 0; k < w.length; k++) {
            out[k] = new float[]{w[k][0], w[k][2], Joinery.GW * 1.3f, w[k][3]};
        }
        float[] d = j.door(j.style);
        out[w.length] = new float[]{d[0], d[4], d[3] * 0.8f, 0f};
        return out;
    }

    private final Map<Integer, Mesh> ice = new HashMap<>();

    /** Icicles along the eaves of a house, made standing where its eaves are; null for what has none. */
    Mesh ice(Building.Type type, int look) {
        Joinery j = house(type, look);
        return j == null || j.style > 3 && j.style != Joinery.PLANKED ? null : ice.computeIfAbsent(type.ordinal() * 8 + look, k -> {
            Carpentry c = new Carpentry();
            j.icicles(c, j.style);
            return c.mesh();
        });
    }

    /** How high the ridge of a house is, or nought. */
    static float ridge(Building.Type type, int look) {
        Joinery j = house(type, look);
        return j == null ? 0f : j.ridge(j.style);
    }

    /** How high the eaves of a house are and how far out in front, or null. */
    static float[] eaves(Building.Type type, int look) {
        Joinery j = house(type, look);
        return j == null ? null : new float[]{j.eaves(j.style), j.halfZ + 0.36f, j.halfX};
    }

    /** How far from the middle a mill's sails turn, and how high. */
    static final float HUB_OUT = 1.32f, HUB_UP = 3.86f;
    private Mesh[] sails = new Mesh[2];

    Mesh sails(boolean whole) {
        int k = whole ? 1 : 0;
        if (sails[k] == null) {
            sails[k] = Windmill.sails(whole ? 2 : 0);
        }
        return sails[k];
    }

    // -------------------------------------------------------------- the making

    private static float[] v(float x, float y, float z) {
        return new float[]{x, y, z};
    }

    private static float hash(float a, float b, int k) {
        return Hash.of(a, b, k);
    }

    private static void build(Carpentry c, Building.Type type, int look, int stage) {
        Joinery j = house(type, look);
        int v = look & 1;
        if (j != null) {
            if (stage == RUIN) {
                j.ruin(c, j.style, v);
                return;
            }
            j.walls(c, j.style, v, 0f);
            if (stage == DONE) {
                j.roof(c, j.style, v, -1);
                j.props(c, j.style, v);
                door(c, j);
                j.shutters(c, j.style, 0f);
                panes(c, j);
                own(c, type, j);
                steps(c, j, v);
            } else {
                if (stage >= RAFTERS) {
                    j.rafters(c, j.style, false);
                }
                if (stage == ROOFING) {
                    for (int k = 0; k < Parts.PIECES / 2; k++) {
                        j.roof(c, j.style, v, k);
                    }
                }
                j.scaffold(c);
            }
            return;
        }
        int since = c.corners();
        boolean done = stage == DONE;
        switch (type) {
            case BONFIRE:
                Hearth.hearth(c, 1.15f, 13, 0.17f);
                Hearth.billets(c, 7, 0.92f, false);
                if (done) {
                    seats(c);
                }
                break;
            case PEN:
                pen(c, stage == RUIN);
                break;
            case WELL:
                Market.well(c, 0f, 0f);
                break;
            case MILL:
                trestle(c);
                int body = c.corners();
                Windmill.house(c);
                // Its sails look along x: here to the front.
                c.turn(body, 0f, 0f, -Math.PI / 2);
                break;
            case SHRINE:
                Wayside.shrine(c, c, 0f);
                c.turn(since, 0f, 0f, -1.178);
                c.grow(since, 0f, 0f, 0f, 1.25f);
                break;
            case MONUMENT:
                Market.monument(c, 0f, 0f, stage);
                c.grow(since, 0f, 0f, 0f, 1.28f);
                break;
            case MARKET:
                for (int k = 0; k < 2; k++) {
                    int from = c.corners();
                    if (stage != RUIN) {
                        Market.booth(c, c, 0f, 0f, 1.55f, (look + k * 2 + 1) & 3);
                    } else {
                        posts(c, k);
                    }
                    if (done) {
                        Market.goods(c, 0f, 0f, 1.55f, (look + k) % 3);
                        Market.around(c, 0f, 0f, 1.55f, k);
                    }
                    // The booth looks along x: here it is turned to the front, one to each side.
                    c.turn(from, 0f, 0f, -Math.PI / 2);
                    c.shift(from, k == 0 ? -1.62f : 1.72f, 0f, k == 0 ? 0.35f : -0.35f);
                }
                break;
            default:
                break;
        }
        if (stage == WALLS) {
            plot(c);
        }
    }

    /** Pegs and a line round the plot, sawn timber and stones brought, the first trench. */
    private static void plot(Carpentry c) {
        float hx = 1.9f, hz = 1.5f;
        float[] peg = Carpentry.dye(FRESH, 1f), line = Carpentry.dye(HEMP, 1.05f);
        for (int k = 0; k < 4; k++) {
            float x = k == 0 || k == 3 ? -hx : hx, z = k < 2 ? -hz : hz, x1 = k == 1 || k == 0 ? hx : -hx, z1 = k == 0 || k == 3 ? -hz : hz;
            c.log(x, -0.1f, z, x, 0.55f, z, 0.045f, 0.035f, Carpentry.PILE, 0.2f * k, peg, 0f, 0f, -99f);
            if (!c.plain) {
                c.log(x, 0.42f, z, x1, 0.42f, z1, 0.012f, 0.012f, Carpentry.ROPE, 0.3f, line, 0f, 0f, 0f);
            }
        }
        for (int k = 0; k < 9; k++) {
            float h = hash(k, 1f, 1901);
            c.beam(-0.9f + 0.24f * (k % 5) + 0.12f * (k / 5), 0.12f + 0.20f * (k / 5), 0.1f + 0.1f * (h - 0.5f), v(0.10f, 0f, 0f), v(0f, 0f, 1.15f), v(0f, 0.09f, 0f), h, Carpentry.dye(FRESH, 0.80f + 0.3f * h));
        }
        for (int k = 0; k < 14; k++) {
            float h = hash(k, 2f, 1901), a = k * 2.4f, d = 0.48f * (float) Math.sqrt((k + 0.5f) / 14f);
            c.crag(1.15f + d * (float) Math.cos(a), 0.10f + 0.22f * (1f - d * 2f), -0.5f + d * (float) Math.sin(a), (float) Math.cos(h * 7), (float) Math.sin(h * 7), 0.19f, 0.15f, 0.16f, h, Carpentry.dye(0xB2ADA2, 0.82f + 0.32f * h), false);
        }
        c.mound(0.9f, -0.02f, 0.95f, 1f, 0f, 0.75f, 0.35f, 0.28f, 0.4f, Carpentry.dye(0x8C7450, 1f), Carpentry.dye(0x8C7450, 1f), 0f);
    }

    /** The door, shut. */
    private static void door(Carpentry c, Joinery j) {
        float[] d = j.door(j.style);
        if (c.plain) {
            Joinery.quad(c, v(d[0] - d[3], d[1], d[4] + 0.04f), v(d[0] + d[3], d[1], d[4] + 0.04f), v(d[0] + d[3], d[2], d[4] + 0.04f), v(d[0] - d[3], d[2], d[4] + 0.04f), 0f, 0f, 1f, Carpentry.CAP + 0.4f, Carpentry.dye(0x9A7C5A, 1f), j.style == 2 ? 0f : -1f);
            return;
        }
        int since = c.corners();
        j.leaf(c, j.style);
        float[] h = j.hinge();
        c.shift(since, h[0], h[1], h[2]);
    }

    /** Glass in the windows, for the lamps to shine through at night. */
    private static void panes(Carpentry c, Joinery j) {
        float[] glass = Carpentry.dye(0x46565E, 1f);
        for (float[] w : j.windows(j.style)) {
            boolean side = w[3] > 0f;
            float gw = Joinery.GW - 0.02f, gh = Joinery.GH - 0.02f, out = 0.045f, nx = side ? 1f : 0f, nz = side ? 0f : 1f, ax = side ? 0f : 1f, az = side ? -1f : 0f, own = Math.abs(w[0] * 0.37f + w[2] * 0.21f) % 0.9f;
            float[] u = {-1f, 1f, 1f, -1f, 1f, -1f}, t = {-1f, -1f, 1f, -1f, 1f, 1f};
            for (int k = 0; k < 6; k++) {
                c.corner(w[0] + ax * gw * u[k] + nx * out, w[1] + gh * t[k], w[2] + az * gw * u[k] + nz * out, nx, 0f, nz, u[k], t[k], LAMP + own, 9f, glass, 0f);
            }
        }
        // And light under the door and through its cracks.
        float[] d = j.door(j.style);
        for (int k = 0; k < 6; k++) {
            float u = k == 0 || k == 3 || k == 5 ? -1f : 1f, t = k < 2 || k == 3 ? -1f : 1f;
            c.corner(d[0] + d[3] * 0.9f * u, d[1] + 0.02f + 0.025f * t, d[4] + 0.075f, 0f, 0f, 1f, 0.5f * u, 0.5f, LAMP + 0.3f, 9f, glass, 0f);
        }
    }

    /** Flat stones from the door to the street, and a bed of flowers under the wall. */
    private static void steps(Carpentry c, Joinery j, int v) {
        float[] d = j.door(j.style);
        float from = d[4] + (j.style == 2 ? 1.75f : d[1] > 0.3f ? 0.95f : 0.55f);
        for (int k = 0; k < 7; k++) {
            float h = hash(k, v, 1905), g = hash(v, k, 1906);
            c.crag(d[0] + (k % 2 == 0 ? -0.19f : 0.19f) + 0.10f * (h - 0.5f), 0.03f, from + 0.27f * k, (float) Math.cos(h * 7), (float) Math.sin(h * 7), 0.25f + 0.06f * g, 0.085f, 0.19f + 0.05f * h, h, Carpentry.dye(0xC2BCAE, 0.84f + 0.28f * g), false);
        }
        if (j.style == 2 || j.style == Joinery.BARN) {
            return;
        }
        int[] bloom = v == 0 ? new int[]{0xE8604C, 0xF6E8D8, 0xF0B43C} : new int[]{0x8C7CE0, 0xF4D8E4, 0xE886A8};
        float side = j.halfX + 0.30f;
        int n = c.plain ? 12 : 34;
        for (int k = 0; k < n; k++) {
            // Along the end wall, where nothing else stands.
            float h = hash(k, v, 1907), g = hash(v, k, 1908), x = side + 0.26f * g, z = -j.halfZ * 0.8f + 1.15f * (k + h) / n * j.halfZ, a = h * 40f, up = 0.26f + 0.30f * h;
            c.leaf(x, 0f, z, (float) Math.cos(a), (float) Math.sin(a), up, c.plain ? 0.06f : 0.034f, 0.7f, 0.05f, h, Carpentry.dye(k % 3 == 0 ? 0xA2BC70 : 0x86A85C, 0.85f + 0.3f * g));
            if (k % 2 == 0) {
                Wayside.ball(c, x, up + 0.05f, z, c.plain ? 0.07f : 0.055f, bloom[k / 2 % 3]);
            }
        }
    }

    /** What tells a trade from any other house. */
    private static void own(Carpentry c, Building.Type type, Joinery j) {
        float front = j.halfZ, side = j.halfX;
        switch (type) {
            case BAKERY:
                oven(c, side + 0.95f, front - 0.45f);
                for (int k = 0; k < 2; k++) {
                    Market.sack(c, -side + 0.35f + 0.55f * k, front + 0.55f + 0.1f * k, 0.95f - 0.12f * k, k);
                }
                break;
            case HEALER:
                for (int k = 0; k < 3; k++) {
                    bed(c, -side - 0.95f, -0.9f + 0.85f * k, k);
                }
                j.herbs(c, -0.95f, 2.15f, front + 0.16f);
                sign(c, side - 0.15f, front, 0x6E9C62, 0xF0EBDC);
                break;
            case TOWNHALL:
                sign(c, 0.85f, front, 0x9A4038, 0xE0B850);
                sign(c, -0.85f, front, 0x9A4038, 0xE0B850);
                turret(c, j);
                break;
            case TAVERN: {
                int since = c.corners();
                Hearth.table(c);
                c.turn(since, 0f, 0f, Math.PI / 2);
                c.grow(since, 0f, 0f, 0f, 0.72f);
                c.shift(since, -0.9f, 0f, front + 1.35f);
                c.barrel(side - 0.35f, 0f, front + 0.55f, 0.32f, 0.84f, 0.3f, Carpentry.dye(0xB49A76, 1f), Carpentry.dye(IRON, 1.05f));
                c.barrel(side + 0.35f, 0f, front + 0.35f, 0.32f, 0.84f, 0.6f, Carpentry.dye(0xA88E6C, 1f), Carpentry.dye(IRON, 1.05f));
                c.barrel(side, 0.84f, front + 0.45f, 0.30f, 0.78f, 0.8f, Carpentry.dye(0xB49A76, 0.95f), Carpentry.dye(IRON, 1.05f));
                sign(c, 1.15f, front, 0xC89A48, 0x5A3A28);
                break;
            }
            case LIBRARY:
                for (int e = -1; e <= 1; e += 2) {
                    // Two stone posts before the door, a ball on each.
                    float x = j.door(j.style)[0] + 0.85f * e, z = front + 0.75f;
                    c.block(x, 0.45f, z, v(0.17f, 0f, 0f), v(0f, 0.47f, 0f), v(0f, 0f, 0.17f), 0.3f, Carpentry.dye(0xC8C2B2, 1f));
                    c.block(x, 0.96f, z, v(0.22f, 0f, 0f), v(0f, 0.05f, 0f), v(0f, 0f, 0.22f), 0.6f, Carpentry.dye(0xC8C2B2, 1.05f));
                    Wayside.ball(c, x, 1.16f, z, 0.17f, 0xC8C2B2);
                }
                sign(c, side - 0.3f, front, 0x3E5C8C, 0xE8DEC4);
                break;
            default:
                break;
        }
    }

    /** A banner hung on a pole that stands out from the wall. */
    private static void sign(Carpentry c, float x, float front, int rgb, int mark) {
        float[] cloth = Carpentry.dye(rgb, 1f), pale = Carpentry.dye(mark, 1f);
        float z = front + 0.10f, y = 2.28f;
        c.log(x - 0.34f, y, z + 0.06f, x + 0.34f, y, z + 0.06f, 0.028f, 0.028f, Carpentry.PILE, 0.4f, Carpentry.dye(OAK, 1f), 0f, 0f, -99f);
        for (int k = 0; k < 2; k++) {
            float a = x - 0.26f + 0.26f * k, b = a + 0.26f, low = y - 1.05f, tip = y - 1.28f;
            c.cloth(new float[][]{{a, y, z + 0.07f, 0f, 0f}, {b, y, z + 0.07f, 0.3f, 0f}, {b, k == 0 ? tip : low, z + 0.09f, 0.3f, 1f}, {a, k == 0 ? low : tip, z + 0.09f, 0f, 1f}}, 0f, 0.1f, 1f, 0.3f, cloth);
        }
        c.beam(x, y - 0.50f, z + 0.10f, v(0.11f, 0.11f, 0f), v(-0.11f, 0.11f, 0f), v(0f, 0f, 0.008f), 0.4f, pale);
    }

    /** A domed oven of clay on a footing of stones. */
    private static void oven(Carpentry c, float x, float z) {
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            float h = hash(k, 1f, 1911);
            c.block(x + (float) Math.cos(a) * 0.66f, 0.24f, z + (float) Math.sin(a) * 0.66f, v(-(float) Math.sin(a) * 0.13f, 0f, (float) Math.cos(a) * 0.13f), v(0f, 0.25f, 0f), v((float) Math.cos(a) * 0.12f, 0f, (float) Math.sin(a) * 0.12f), h, Carpentry.dye(0xB2ADA2, 0.8f + 0.3f * h));
        }
        c.turned(x, 0.44f, z, new float[]{0.74f, 0.74f, 0.70f, 0.56f, 0.34f, 0.02f}, new float[]{0f, 0.10f, 0.42f, 0.70f, 0.86f, 0.94f}, c.plain ? 9 : 16, Carpentry.CAP + 0.4f, Carpentry.dye(0xC8A078, 1f), 0.02f);
        // Its mouth, with the fire behind it.
        float m = z + 0.66f;
        c.beam(x, 0.74f, m - 0.02f, v(0.27f, 0f, 0f), v(0f, 0.24f, 0f), v(0f, 0f, 0.05f), 0.4f, Carpentry.dye(0x2A2420, 1f));
        int since = c.corners();
        c.beam(x, 0.64f, m + 0.02f, v(0.19f, 0f, 0f), v(0f, 0.10f, 0f), v(0f, 0f, 0.02f), 0.4f, Carpentry.dye(0x3A342E, 1f));
        c.kindle(since, Carpentry.COALS + 0.4f, 0.8f);
        c.log(x, 1.25f, z - 0.25f, x, 1.78f, z - 0.25f, 0.14f, 0.12f, Carpentry.CAP, 0.4f, Carpentry.dye(0xB88C68, 1f), 0f, 0f, 0f);
    }

    /** A bed of herbs edged with boards. */
    private static void bed(Carpentry c, float x, float z, int kind) {
        for (int e = -1; e <= 1; e += 2) {
            c.beam(x, 0.09f, z + 0.34f * e, v(0f, 0.09f, 0f), v(0.62f, 0f, 0f), v(0f, 0f, 0.025f), 0.3f, Carpentry.dye(BOARD, 0.9f));
            c.beam(x + 0.62f * e, 0.09f, z, v(0f, 0.09f, 0f), v(0f, 0f, 0.34f), v(0.025f, 0f, 0f), 0.6f, Carpentry.dye(BOARD, 0.85f));
        }
        c.beam(x, 0.10f, z, v(0.60f, 0f, 0f), v(0f, 0f, 0.32f), v(0f, 0.03f, 0f), 0.5f, Carpentry.dye(0x6A4E36, 1f));
        int[] leaf = {0x94AE78, 0x86A488, 0xA2B47C}, bloom = {0xA88CCC, 0xECE8DC, 0xE0C458};
        int n = c.plain ? 14 : 46;
        for (int k = 0; k < n; k++) {
            float h = hash(k, kind, 1912), g = hash(kind, k, 1913), px = x - 0.52f + 1.04f * h, pz = z - 0.25f + 0.5f * g, a = h * 40f;
            c.leaf(px, 0.14f, pz, (float) Math.cos(a), (float) Math.sin(a), 0.20f + 0.12f * g, c.plain ? 0.05f : 0.028f, 0.22f + 0.12f * h, 0.05f, h, Carpentry.dye(leaf[kind % 3], 0.8f + 0.4f * g));
            if (k % 4 == 0) {
                Wayside.ball(c, px, 0.38f + 0.08f * h, pz, 0.040f, bloom[kind % 3]);
            }
        }
    }

    /** A bell under a little roof of its own, astride the ridge. */
    private static void turret(Carpentry c, Joinery j) {
        float y = j.ridge(j.style) - 0.15f, r = 0.30f;
        float[] oak = Carpentry.dye(OAK, 1f);
        for (int k = 0; k < 4; k++) {
            float x = k < 2 ? -r : r, z = k % 2 == 0 ? -r : r;
            c.beam(x, y + 0.45f, z, v(0.05f, 0f, 0f), v(0f, 0.55f, 0f), v(0f, 0f, 0.05f), 0.2f * k, oak);
        }
        c.turned(0f, y + 0.44f, 0f, new float[]{0.19f, 0.15f, 0.12f, 0.10f, 0.02f}, new float[]{0f, 0.07f, 0.20f, 0.30f, 0.35f}, 12, Carpentry.CAP + 0.6f, Carpentry.dye(0xC8A050, 1f), 0f);
        float[][] e = {{-0.48f, y + 0.98f, -0.48f}, {0.48f, y + 0.98f, -0.48f}, {0.48f, y + 0.98f, 0.48f}, {-0.48f, y + 0.98f, 0.48f}};
        for (int k = 0; k < 4; k++) {
            c.face(e[k], e[(k + 1) % 4], v(0f, y + 1.85f, 0f), 0f, y + 1.1f, 0f, 0.2f * k, Carpentry.dye(0x8C96A0, 0.9f + 0.05f * k));
        }
        c.log(0f, y + 1.80f, 0f, 0f, y + 2.35f, 0f, 0.022f, 0.016f, Carpentry.CAP, 0.4f, Carpentry.dye(0xD8B04C, 1f), 0f, 0f, 0f);
        Wayside.ball(c, 0f, y + 2.02f, 0f, 0.07f, 0xD8B04C);
    }

    /** Split logs to sit on, round the fire. */
    private static void seats(Carpentry c) {
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + 0.78;
            float x = 2.05f * (float) Math.cos(a), z = 2.05f * (float) Math.sin(a), dx = -(float) Math.sin(a) * 0.72f, dz = (float) Math.cos(a) * 0.72f;
            c.log(x - dx, 0.18f, z - dz, x + dx, 0.18f, z + dz, 0.21f, 0.20f, Carpentry.LOG, 0.2f + 0.2f * k, Carpentry.dye(0x92806A, 1f), 0f, 0.01f, 0f);
        }
    }

    /** What is left of a stall. */
    private static void posts(Carpentry c, int k) {
        for (int i = 0; i < 4; i++) {
            float h = hash(i, k, 1921), x = i < 2 ? 0.9f : -0.7f, z = i % 2 == 0 ? 1.4f : -1.4f;
            c.log(x, -0.1f, z, x + 0.3f * (h - 0.5f), 0.8f + 1.6f * h, z + 0.3f * (h - 0.4f), 0.062f, 0.05f, Carpentry.LOG, h, Carpentry.dye(0x857C70, 0.9f), 0f, 0.01f, 0f);
        }
        for (int i = 0; i < 6; i++) {
            float h = hash(i, k, 1922), a = h * 6f;
            c.beam(-0.3f + 1.1f * h, 0.05f + 0.03f * i, -1f + 0.4f * i, v(0.09f * (float) Math.cos(a), 0f, 0.09f * (float) Math.sin(a)), v(-0.8f * (float) Math.sin(a), 0.04f, 0.8f * (float) Math.cos(a)), v(0f, 0.022f, 0f), h, Carpentry.dye(0x857C70, 0.8f + 0.3f * h));
        }
    }

    /** Hurdles round a trodden yard, a trough, a rack of hay and a shelter. */
    private static void pen(Carpentry c, boolean fallen) {
        int n = 12;
        float r = 2.75f;
        for (int k = 0; k < n; k++) {
            if (fallen && hash(k, 3f, 1931) < 0.55f) {
                continue;
            }
            double a = (k + 0.5) * Math.PI * 2 / n + Math.PI / 2, b = a + Math.PI * 2 / n;
            float ax = (float) Math.cos(a) * r, az = (float) Math.sin(a) * r, bx = (float) Math.cos(b) * r, bz = (float) Math.sin(b) * r;
            if (k == n - 1) {
                bx = ax + 0.55f;
                bz = az + 1.25f;
            }
            Nature.hurdle(c, ax, az, bx, bz, hash(k, 1f, 1931));
            c.log(ax, -0.15f, az, ax, 1.02f, az, 0.055f, 0.045f, Carpentry.LOG, hash(k, 2f, 1931), Carpentry.dye(0x8E7C64, 0.9f), 0.7f, 0f, 0f);
        }
        if (fallen) {
            return;
        }
        Nature.trough(c, 1.55f, -0.2f, 1f, 0f);
        // A lean-to at the back, thatched.
        float z0 = -2.35f, z1 = -1.15f;
        for (int e = -1; e <= 1; e += 2) {
            c.log(1.15f * e, -0.1f, z0, 1.15f * e, 1.25f, z0, 0.07f, 0.06f, Carpentry.LOG, 0.3f, Carpentry.dye(OAK, 0.95f), 0.5f, 0f, 0f);
            c.log(1.15f * e, -0.1f, z1, 1.15f * e, 1.72f, z1, 0.07f, 0.06f, Carpentry.LOG, 0.6f, Carpentry.dye(OAK, 0.95f), 0.5f, 0f, 0f);
        }
        float[] straw = Carpentry.dye(0xC6B08C, 1f);
        for (int k = 0; k < 5; k++) {
            float t = (k + 0.5f) / 5f, z = z1 + 0.25f + (z0 - 0.2f - z1 - 0.25f) * t, y = 1.86f - 0.62f * t;
            c.log(-1.4f, y, z, 1.4f, y, z, 0.17f, 0.17f, Carpentry.HAY, 0.17f * k, straw, 0f, 0.004f, 0f);
        }
        for (int k = 0; k < 7; k++) {
            float h = hash(k, 4f, 1931);
            c.beam(-1.1f + 0.367f * k, 0.66f, z0 - 0.06f, v(0.165f, 0f, 0f), v(0f, 0.62f, 0f), v(0f, 0f, 0.022f), h, Carpentry.dye(BOARD, 0.8f + 0.3f * h));
        }
        c.mound(-0.6f, 0f, -1.75f, 1f, 0f, 0.55f, 0.40f, 0.42f, 0.4f, Carpentry.dye(0xD0BC8C, 1f), Carpentry.dye(0xD0BC8C, 1f), 1f, Carpentry.HAY);
    }

    /** What a post mill stands on: crossed beams on four piers, and its braces. */
    private static void trestle(Carpentry c) {
        float[] oak = Carpentry.dye(0x8A7C68, 1f);
        c.log(0f, 0f, 0f, 0f, 2.3f, 0f, 0.20f, 0.18f, Carpentry.PILE, 0.4f, oak, 0f, 0f, -99f);
        for (int k = 0; k < 4; k++) {
            double a = k * Math.PI / 2 + Math.PI / 4;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), h = hash(k, 1f, 1941);
            c.block(ca * 1.30f, 0.14f, sa * 1.30f, v(0.25f, 0f, 0f), v(0f, 0.24f, 0f), v(0f, 0f, 0.25f), h, Carpentry.dye(0xB0AAA0, 0.9f + 0.2f * h));
            c.log(ca * 1.45f, 0.46f, sa * 1.45f, 0f, 0.46f, 0f, 0.10f, 0.10f, Carpentry.LOG, h, oak, 1f, 0f, 0f);
            c.log(ca * 1.22f, 0.50f, sa * 1.22f, ca * 0.14f, 1.52f, sa * 0.14f, 0.085f, 0.08f, Carpentry.LOG, h, oak, 1f, 0f, 0f);
        }
        for (int k = 0; k < 3; k++) {
            Windmill.sack(c, -1.9f + 0.35f * k, 0f, 1.55f + 0.15f * k, 0.3f * k);
        }
    }
}
