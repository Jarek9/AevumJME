package pl.aevum.render.solid;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pl.aevum.sim.Building;
import pl.aevum.sim.Tribe;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

/**
 * What nobody has any use for, and what makes a country of a map: grass in
 * the meadows, ferns and fallen trunks in the woods, reeds in still bays,
 * driftwood and weed on the beaches, rocks off the coast; and where a village
 * lies by the water, its jetty and its boats.
 *
 * All of it follows from the lie of the land and from where the villages
 * are. The simulation knows nothing of it, and nobody walks round it.
 */
final class Scenery {

    private static final int GRASS = 0, BLOOM = 60, THICKET = 80, FERN = 100, TRUNK = 140, STUMP = 150, PEBBLES = 160, REED = 200,
            BOAT = 300, KEEL = 301, JETTY = 310, RACK = 320, WRACK = 330, DRIFT = 340, WRECK = 350, ROCKS = 360;
    /** The measure the things by the water are made in, against a tile. */
    private static final float PACE = 0.60f;
    /** Half the height of a view in tiles, up to which grass is seen; from so far on it grows thinner. */
    private static final float FAR = 36f, THIN = 13f;

    private interface Maker {
        void make(Carpentry c);
    }

    private final SolidWorld.Land land;
    private final Ground ground;
    private final Crowd still, swaying;
    private final Map<Integer, Mesh> made = new HashMap<>();
    private final Map<Integer, float[]> tiles = new HashMap<>();
    /** What lies along the shores: {kind, x, y, z, turned, size}. */
    private final List<float[]> shore = new ArrayList<>();
    /** What a village has by the water, as above; and boats that lie afloat. */
    private final List<float[]> landing = new ArrayList<>(), boats = new ArrayList<>();
    /** Of the shore, the reeds and the rocks by themselves, for whoever listens. */
    private final List<float[]> reeds = new ArrayList<>(), rocks = new ArrayList<>();
    private World world;
    private int villages;
    private final Quaternion way = new Quaternion(), tip = new Quaternion();

    Scenery(SolidWorld.Land land, Ground ground, Crowd still, Crowd swaying) {
        this.land = land;
        this.ground = ground;
        this.still = still;
        this.swaying = swaying;
    }

    private Mesh mesh(int key, boolean plain, Maker maker) {
        return made.computeIfAbsent(key * 2 + (plain ? 1 : 0), k -> {
            Carpentry c = new Carpentry();
            c.plain = plain;
            maker.make(c);
            return c.mesh();
        });
    }

    /** Takes over a land, or what has changed in it. */
    void lay(World world) {
        this.world = world;
        tiles.clear();
        villages = 0;
        landing.clear();
        boats.clear();
        coast();
    }

    // --------------------------------------------------------------- the meadows

    /** What grows on one tile: for each {kind, x, y, z, turned, size, when it is left out as one goes farther off}. */
    private float[] tile(int x, int z) {
        return tiles.computeIfAbsent(z * 4096 + x, k -> {
            Biome b = world.biomeAt(x, z);
            if (b != Biome.GRASS && b != Biome.FOREST && b != Biome.HILL && b != Biome.SAND) {
                return new float[0];
            }
            // High grass keeps together, and there are lawns where there is next to none.
            float lush = Ground.noise(x * 0.11f + 3f, z * 0.11f) * 0.65f + Ground.noise(x * 0.31f, z * 0.31f + 9f) * 0.35f;
            int most = b == Biome.GRASS ? lush > 0.60f ? 8 : lush > 0.46f ? 5 : 3 : b == Biome.FOREST ? 4 : 1, more = b == Biome.GRASS ? 7 : b == Biome.FOREST ? 3 : 0;
            float[] out = new float[(most + more + 5) * 7];
            int n = 0;
            if (b == Biome.GRASS) {
                n = blooms(x, z, out);
            }
            if (b == Biome.GRASS || b == Biome.FOREST) {
                n = thicket(x, z, b, out, n);
            }
            for (int i = 0; i < most; i++) {
                float h = Hash.of(x + i * 0.37f, z, 2101), g = Hash.of(x, z + i * 0.41f, 2102), e = Hash.of(x + i, z - i, 2103);
                float px = x + g, pz = z + Hash.of(z, x + i, 2104), size;
                int kind;
                if (b == Biome.GRASS) {
                    if (most == 3 && h > 0.62f) {
                        continue;
                    }
                    kind = h < 0.012f ? PEBBLES + (int) (e * 2.99f) : GRASS + (int) (e * 3.99f) + (lush > 0.60f && h > 0.35f ? 4 : 0);
                    size = 0.75f + 0.55f * e;
                } else if (b == Biome.FOREST) {
                    // Ferns keep to damp hollows; a thrown trunk is a rare thing.
                    float damp = Ground.noise(x * 0.17f + 31f, z * 0.17f + 5f);
                    kind = h < (damp > 0.58f ? 0.42f : 0.05f) ? FERN + (int) (e * 2.99f) : h > 0.9887f && i < 2 ? TRUNK + (int) (e * 2.99f) : h > 0.980f && h <= 0.9887f && i < 2 ? STUMP + (int) (e * 1.99f) : h > 0.55f ? GRASS + (int) (e * 3.99f) : -1;
                    size = kind >= TRUNK ? 0.52f : kind >= FERN ? 0.55f + 0.35f * e : 0.8f + 0.5f * e;
                } else if (b == Biome.HILL) {
                    kind = h < 0.20f ? PEBBLES + (int) (e * 2.99f) : h < 0.48f ? GRASS + (int) (e * 3.99f) : -1;
                    size = 0.62f + 0.4f * e;
                } else {
                    // Only the sparse grass of the dunes, and not where the waves run.
                    kind = h < 0.10f && land.heightAt(px, pz) > 0.35f ? GRASS + 4 + (int) (e * 3.99f) : h > 0.975f ? PEBBLES + (int) (e * 2.99f) : -1;
                    size = 0.8f + 0.4f * e;
                }
                if (kind < 0) {
                    continue;
                }
                float[] one = {kind, px, land.heightAt(px, pz) - 0.02f, pz, e * 6.2832f, size, g};
                System.arraycopy(one, 0, out, n * 7, 7);
                n++;
            }
            for (int i = 0; i < more; i++) {
                // Between them, for whoever comes close: see keep.
                float h = Hash.of(x + i * 0.31f, z, 2105), g = Hash.of(x, z + i * 0.29f, 2106), e = Hash.of(x - i, z + i, 2107), px = x + h, pz = z + g;
                System.arraycopy(new float[]{GRASS + (int) (e * 3.99f), px, land.heightAt(px, pz) - 0.02f, pz, g * 6.2832f, 0.50f + 0.45f * e, 1.05f + 1.15f * i / more}, 0, out, n++ * 7, 7);
            }
            return n * 7 == out.length ? out : java.util.Arrays.copyOf(out, n * 7);
        });
    }

    private static final int BUTTERCUP = 1, POPPY = 4;
    /** Daisies, buttercups, cornflowers, clover and poppies, the commoner the oftener. */
    private static final int[] KINDS = {0, 1, 0, 3, 1, 2, 3, 4};

    /** Flowers of a kind keep together: a white patch here, a yellow or a blue one over there. */
    private int blooms(int x, int z, float[] out) {
        float patch = Ground.noise(x * 0.15f + 51f, z * 0.15f + 23f) * 0.7f + Ground.noise(x * 0.43f + 5f, z * 0.43f) * 0.3f;
        int many = patch > 0.68f ? 3 : patch > 0.60f ? 2 : patch > 0.55f ? 1 : 0, kind = KINDS[(int) (7.99f * Hash.of(Math.round(x / 9f + 0.8f * Ground.noise(z * 0.2f, x * 0.1f)), Math.round(z / 9f + 0.8f * Ground.noise(x * 0.2f, z * 0.1f)), 2185))], n = 0;
        for (int i = 0; i < many; i++) {
            float h = Hash.of(x + i * 0.43f, z, 2181), g = Hash.of(x, z + i * 0.47f, 2182), e = Hash.of(x + i, z + i, 2183), px = x + h, pz = z + g;
            int of = e < 0.74f ? kind : KINDS[(int) (Hash.of(z, x + i, 2184) * 7.99f)];
            System.arraycopy(new float[]{BLOOM + of, px, land.heightAt(px, pz) - 0.02f, pz, e * 6.2832f, 0.75f + 0.5f * h, 0.9f * g}, 0, out, n++ * 7, 7);
        }
        return n;
    }

    /** Hazel and broom along the edge of a wood, where the light gets in. */
    private int thicket(int x, int z, Biome b, float[] out, int n) {
        float h = Hash.of(x, z, 2191), g = Hash.of(z, x, 2192);
        if (h > (b == Biome.GRASS ? 0.34f : 0.16f)) {
            return n;
        }
        Biome other = b == Biome.GRASS ? Biome.FOREST : Biome.GRASS;
        boolean edge = false;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            edge |= world.inBounds(x + d[0], z + d[1]) && world.biomeAt(x + d[0], z + d[1]) == other;
        }
        if (edge) {
            float px = x + 0.2f + 0.6f * g, pz = z + 0.2f + 0.6f * Hash.of(x + z, x, 2193);
            System.arraycopy(new float[]{THICKET + (g < 0.7f ? 0 : 2) + (h * 50f % 1f < 0.5f ? 1 : 0), px, land.heightAt(px, pz) - 0.02f, pz, g * 6.2832f, 0.30f + 0.20f * Hash.of(x, x + z, 2194), 0f}, 0, out, n++ * 7, 7);
        }
        return n;
    }

    /** Tiles under the plough, as they were drawn last: nothing wild grows there. */
    private final java.util.Set<Integer> sown = new java.util.HashSet<>();

    void sown(int x, int z) {
        sown.add(z * 4096 + x);
    }

    /** A tuft of one kind of flower. */
    private static void bloom(Carpentry c, int which) {
        int[] petal = {0xFBF8EE, 0xF6D848, 0x7E98F0, 0xD89AC8, 0xDC5A48}, eye = {0xF0C040, 0xD89C2C, 0x5A5CB0, 0xB878A8, 0x2E2428};
        float[] high = {0.24f, 0.30f, 0.40f, 0.20f, 0.42f};
        int n = c.plain ? 4 : 7;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, which, 2201), g = Hash.of(which, k, 2202), a = k * 2.4f + which, d = 0.42f * (float) Math.sqrt((k + 0.3f) / n), x = d * (float) Math.cos(a), z = d * (float) Math.sin(a), up = high[which] * (0.75f + 0.5f * h);
            Fields.blade(c, x, 0f, z, h * 6.28f, 0.13f, up * 0.8f, 0.08f, c.plain ? 0.036f : 0.020f, c.plain ? 1 : 2, Carpentry.dye(0x7E9E50, 0.66f), Carpentry.dye(0x9CBC66, 1f), h * 0.98f);
            Fields.strip(c, x, 0f, z, x + 0.05f * (g - 0.5f), up, z + 0.05f * (h - 0.5f), -0.785f, 0.009f, 0.007f, Carpentry.dye(0x7E9E50, 0.7f), Carpentry.dye(0x9CBC66, 1f), h * 0.98f);
            Fields.flower(c, x + 0.05f * (g - 0.5f), up, z + 0.05f * (h - 0.5f), (which == POPPY ? 0.056f : which == BUTTERCUP ? 0.042f : 0.048f) * (c.plain ? 0.95f : 1f), petal[which], eye[which], c.plain ? Fields.MID : Fields.NEAR, h * 0.98f);
        }
    }

    /** Leaves of grass, a few of them in flower; the high sort stands to a man's knee and has ears. */
    private static void grass(Carpentry c, int which, int season) {
        boolean high = (which & 4) != 0;
        int[] leaf = {0x8AB650, 0x86AC4C, 0xB49E58, 0xBCAA80}, tips = {0xA8D068, 0xA8C464, 0xD2B66C, 0xD2C4A0};
        int n = (c.plain ? 5 : 11) + (high && !c.plain ? 3 : 0);
        float tall = (high ? 0.52f : 0.30f) * (season == 0 ? 0.8f : season == 3 ? 0.72f : 1f);
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, which, 2111), g = Hash.of(which, k, 2112), a = k * 2.4f + h, d = 0.15f * (float) Math.sqrt(g);
            float shade = 0.80f + 0.34f * h, up = tall * (0.65f + 0.5f * g);
            Fields.blade(c, d * (float) Math.cos(a), 0f, d * (float) Math.sin(a), a, up * 0.55f, up * 1.25f, up * (0.25f + 0.5f * h), c.plain ? 0.050f : 0.026f, c.plain ? 1 : 2,
                    Carpentry.dye(leaf[season], 0.62f * shade), Carpentry.dye(tips[season], shade), h * 0.98f);
        }
        for (int k = 0; high && season > 0 && k < (c.plain ? 2 : 4); k++) {
            float h = Hash.of(k, which, 2113), a = k * 1.9f + which, x = 0.07f * (float) Math.cos(a), z = 0.07f * (float) Math.sin(a), up = tall * (1.15f + 0.35f * h);
            float[] straw = Carpentry.dye(tips[season], 0.95f), ear = Carpentry.dye(season == 1 ? 0xC8B47C : 0xC4A470, 1f);
            Fields.strip(c, x, 0f, z, x * 1.9f, up, z * 1.9f, a, 0.008f, 0.006f, straw, straw, h * 0.98f);
            Fields.strip(c, x * 1.85f, up * 0.96f, z * 1.85f, x * 2.3f, up * 1.28f, z * 2.3f, a + 0.8f, 0.024f, 0.006f, ear, ear, h * 0.98f);
        }
    }

    private static void fern(Carpentry c, int which, int season) {
        int rgb = season == 2 ? 0xB48C54 : season == 0 ? 0xA0B878 : 0x8CA268;
        int n = c.plain ? 6 : 10;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, which, 2121), a = k * 6.2832f / n + 0.5f * h, dx = (float) Math.cos(a), dz = (float) Math.sin(a), len = 0.40f + 0.14f * h, high = 0.26f + 0.10f * h, half = 0.072f;
            int parts = c.plain ? 2 : 4;
            for (int p = 0; p < parts; p++) {
                // Up out of the middle, over, and down to its tip.
                float[] t = {p / (float) parts, (p + 1) / (float) parts}, y = new float[2];
                for (int q = 0; q < 2; q++) {
                    y[q] = high * (float) Math.sin(Math.PI * (0.06f + 0.84f * t[q]));
                }
                int[] end = {0, 0, 1, 0, 1, 1}, side = {-1, 1, 1, -1, 1, -1};
                for (int q = 0; q < 6; q++) {
                    float u = t[end[q]], s = side[q];
                    c.corner(dx * len * u - dz * half * s, y[end[q]], dz * len * u + dx * half * s, dx * 0.3f, 0.9f, dz * 0.3f, u, s, Carpentry.FROND + h * 0.98f, Fields.BENDS + y[end[q]], Carpentry.dye(rgb, 0.78f + 0.4f * u), 0f);
                }
            }
        }
    }

    /** A trunk the wind has thrown, moss along its back. */
    private static void fallen(Carpentry c, int which) {
        float half = 1.5f + 0.4f * which, r = 0.20f + 0.03f * which;
        float[] bark = Carpentry.dye(0x94806A, 1f), moss = Carpentry.dye(0x6C8440, 1f);
        c.log(-half, r * 0.75f, 0f, half, r * 0.6f, 0.15f, r, r * 0.66f, Carpentry.PILE, 0.3f, bark, 0f, 0.03f, -9f);
        for (int k = 0; k < 5; k++) {
            double a = k * 1.2566 + which;
            float s = 0.5f + 0.25f * Hash.of(k, which, 2131);
            c.log(-half, r * 0.75f, 0f, -half - 0.20f, Math.max(0f, r + s * (float) Math.sin(a)), s * (float) Math.cos(a), r * 0.5f, 0.025f, Carpentry.PILE, 0.2f * k, bark, 0f, 0.02f, -9f);
        }
        for (int k = 0; k < 9; k++) {
            float h = Hash.of(k, which, 2132), x = half * (1.7f * h - 0.85f);
            c.mound(x, r * 1.45f - 0.09f * (x + half) / half * r, 0.05f, 1f, 0f, 0.20f + 0.12f * h, 0.09f, 0.045f, h, moss, moss, 1f);
        }
        for (int k = 0; k < 3; k++) {
            float x = -half * 0.2f + half * 0.38f * k, s = k % 2 == 0 ? 1f : -1f;
            c.log(x, r * 1.1f, 0.05f, x + 0.35f, r * 1.1f + 0.35f, 0.5f * s, 0.055f, 0.018f, Carpentry.PILE, 0.3f * k, bark, 0f, 0.02f, -9f);
        }
    }

    /** What is left of a tree. None of it is stained by the soil: so low as it is, it would be black all over. */
    private static void stump(Carpentry c, int which) {
        float[] bark = Carpentry.dye(0x9C866C, 1f), cut = Carpentry.dye(0xD0B184, 1f);
        float r = 0.26f + 0.05f * which, high = 0.34f + 0.1f * which;
        c.log(0f, -0.05f, 0f, 0f, high, 0f, r * 1.12f, r, Carpentry.PILE, 0.4f, bark, 0f, 0.03f, -9f);
        c.turned(0f, high - 0.01f, 0f, new float[]{r * 0.97f, 0.01f}, new float[]{0f, 0.015f}, 12, Carpentry.END + 0.4f, cut, 0f);
        for (int k = 0; k < 5; k++) {
            double a = k * 1.2566 + which;
            c.log(0.6f * r * (float) Math.cos(a), 0.12f, 0.6f * r * (float) Math.sin(a), 1.9f * r * (float) Math.cos(a), -0.03f, 1.9f * r * (float) Math.sin(a), 0.10f, 0.03f, Carpentry.PILE, 0.2f * k, bark, 0f, 0.02f, -9f);
        }
    }

    private static void pebbles(Carpentry c, int which) {
        for (int k = 0; k < 4 + which; k++) {
            float h = Hash.of(k, which, 2141), a = k * 2.4f + which, d = 0.24f * (float) Math.sqrt(k), r = 0.055f + 0.09f * h;
            c.crag(d * (float) Math.cos(a), r * 0.3f, d * (float) Math.sin(a), (float) Math.cos(h * 9), (float) Math.sin(h * 9), r * 1.2f, r * 0.8f, r, h, Nature.dye(h, 0.9f + 0.25f * h), false);
        }
    }

    /** Draws what grows about the middle of the view. */
    void grow(SolidWorld.Sky sky, float screen) {
        if (world == null || sky.view > FAR || screen < 10f) {
            return;
        }
        int season = (int) (sky.year % 4f);
        boolean plain = screen < 34f, snowed = sky.snow > 0.35f;
        // From farther off every other one is left out, and then the next.
        float keep = (Quality.now() == Quality.LOW ? 0.5f : 1f) * Math.min(2.3f, THIN / sky.view) * Math.min(1f, (FAR - sky.view) / 8f), reach = sky.view * 1.75f * 0.7072f * 2f + 4f;
        int x0 = Math.max(0, (int) (sky.x - reach)), x1 = Math.min(world.getWidth() - 1, (int) (sky.x + reach)), z0 = Math.max(0, (int) (sky.z - reach)), z1 = Math.min(world.getHeight() - 1, (int) (sky.z + reach));
        if (tiles.size() > 60000) {
            tiles.clear();
        }
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (!land.seen(x + 0.5f, z + 0.5f, 1f) || sown.contains(z * 4096 + x)) {
                    continue;
                }
                float[] t = tile(x, z);
                float eaten = -1f;
                for (int i = 0; i < t.length; i += 7) {
                    int kind = (int) t[i];
                    boolean blades = kind < BLOOM;
                    if (kind < TRUNK && t[i + 6] > keep) {
                        continue;
                    }
                    float size = t[i + 5];
                    if (blades) {
                        if (eaten < 0f) {
                            // Trodden ground bears none, and where the beasts have been it is short.
                            eaten = ground.worn(x + 0.5f, z + 0.5f) > 0.25f ? 0f : 0.45f + 0.55f * (float) Math.min(1.0, world.grassAt(x, z) * 1.6 + (world.biomeAt(x, z) == Biome.GRASS ? 0 : 0.6));
                        }
                        size *= eaten;
                        // Of the low grass nothing is seen in the snow, of the high the ears.
                        if (size < 0.1f || snowed && (kind & 4) == 0) {
                            continue;
                        }
                        swaying.add(mesh(GRASS + kind + season * 10, plain, c -> grass(c, kind, season)), t[i + 1], t[i + 2] - (snowed ? 0.10f : 0f), t[i + 3], size, t[i + 4], 0.35f, 1f, 1f);
                    } else if (kind < THICKET) {
                        // They open in spring and are over by the middle of autumn; beasts and feet leave none.
                        float open = Ground.smooth(0.15f, 0.7f, sky.year) * (1f - Ground.smooth(2.0f, 2.5f, sky.year));
                        if (open < 0.15f || snowed || ground.worn(t[i + 1], t[i + 3]) > 0.15f || world.grassAt(x, z) < 0.35) {
                            continue;
                        }
                        swaying.add(mesh(kind, plain, c -> bloom(c, kind - BLOOM)), t[i + 1], t[i + 2], t[i + 3], t[i + 5] * (0.5f + 0.5f * open), t[i + 4], 0.3f, 1f, 1f);
                    } else if (kind < FERN) {
                        if (ground.worn(t[i + 1], t[i + 3]) > 0.15f || land.cleared(t[i + 1], t[i + 3])) {
                            continue;
                        }
                        int which = kind - THICKET, level = screen * size > 15f ? Woods.NEAR : screen * size > 7f ? Woods.MID : Woods.FAR;
                        swaying.add(made.computeIfAbsent(200000 + (which * 4 + season) * 4 + level, q -> Woods.make(Woods.BUSH << 6 | (which & 2) << 4 | (which & 1) << 3 | season, level).mesh()), t[i + 1], t[i + 2], t[i + 3], size, t[i + 4], 1f, 1f, 1f);
                    } else if (kind < TRUNK) {
                        if (season == 3 || snowed || ground.worn(t[i + 1], t[i + 3]) > 0.2f || land.cleared(t[i + 1], t[i + 3])) {
                            continue;
                        }
                        swaying.add(mesh(kind + season * 10, plain, c -> fern(c, kind, season)), t[i + 1], t[i + 2], t[i + 3], size, t[i + 4], 0.5f, 1f, 1f);
                    } else {
                        if (ground.worn(t[i + 1], t[i + 3]) > 0.1f || land.cleared(t[i + 1], t[i + 3])) {
                            continue;
                        }
                        Maker m = kind < STUMP ? c -> fallen(c, kind - TRUNK) : kind < PEBBLES ? c -> stump(c, kind - STUMP) : c -> pebbles(c, kind - PEBBLES);
                        still.add(mesh(kind, plain, m), t[i + 1], t[i + 2], t[i + 3], size, t[i + 4], 1f, 1f, 1f);
                    }
                }
            }
        }
        sown.clear();
    }

    // --------------------------------------------------------------- the shores

    private boolean wet(float x, float z) {
        int tx = (int) Math.floor(x), tz = (int) Math.floor(z);
        return world.inBounds(tx, tz) && world.isWater(tx, tz);
    }

    private boolean dry(float x, float z) {
        int tx = (int) Math.floor(x), tz = (int) Math.floor(z);
        return world.inBounds(tx, tz) && !world.isWater(tx, tz);
    }

    /** Which way the water lies from a tile of the shore, as an angle; NaN where there is no telling. */
    private double seaward(float x, float z) {
        float sx = 0f, sz = 0f;
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            float d = k % 2 == 0 ? 1.5f : 3f, dx = (float) Math.cos(a), dz = (float) Math.sin(a);
            if (wet(x + dx * d, z + dz * d)) {
                sx += dx;
                sz += dz;
            }
        }
        return Math.hypot(sx, sz) < 1.2 ? Double.NaN : Math.atan2(sz, sx);
    }

    /** Tiles of water one can go out over from a place. */
    private float open(float x, float z, double way, float most) {
        float d = 0.5f, dx = (float) Math.cos(way), dz = (float) Math.sin(way);
        while (d < most && wet(x + dx * d, z + dz * d) && wet(x + dx * d - dz * 1.2f, z + dz * d + dx * 1.2f) && wet(x + dx * d + dz * 1.2f, z + dz * d - dx * 1.2f)) {
            d += 0.5f;
        }
        return d;
    }

    private static void put(List<float[]> to, int kind, float x, float y, float z, double turned, float size) {
        to.add(new float[]{kind, x, y, z, (float) turned, size});
    }

    /** Turned so that what is made with the sea toward +z has it where it is. */
    private static double facing(double sea) {
        return Math.PI / 2 - sea;
    }

    private void coast() {
        shore.clear();
        reeds.clear();
        rocks.clear();
        int w = world.getWidth(), h = world.getHeight(), wrecks = 0;
        for (int z = 2; z < h - 2; z++) {
            for (int x = 2; x < w - 2; x++) {
                float r = Hash.of(x, z, 2151), g = Hash.of(z, x, 2152), px = x + 0.2f + 0.6f * g, pz = z + 0.2f + 0.6f * r;
                boolean edge = world.isWater(x, z) != world.isWater(x + 1, z) || world.isWater(x, z) != world.isWater(x, z + 1) || world.isWater(x, z) != world.isWater(x - 1, z) || world.isWater(x, z) != world.isWater(x, z - 1);
                if (world.isWater(x, z)) {
                    // Still and narrow water grows over from its banks; the open sea breaks on rocks.
                    boolean bay = narrow(x, z);
                    if (edge && bay && Ground.noise(x * 0.16f + 7f, z * 0.16f) > 0.42f) {
                        for (int k = 0; k < 2; k++) {
                            float e = Hash.of(x + k, z, 2153);
                            put(shore, REED + (int) (e * 7.99f), x + Hash.of(k, x + z, 2154), -0.05f, z + Hash.of(x - z, k, 2155), e * 6.28, 0.38f + 0.12f * e);
                        }
                    } else if (!edge && !bay && r > 0.9855f && landWithin(x, z, 7)) {
                        put(shore, ROCKS + (int) (g * 3.99f), px, 0f, pz, g * 6.28, 0.62f + 0.35f * g);
                    }
                    continue;
                }
                if (!edge || world.biomeAt(x, z) != Biome.SAND) {
                    continue;
                }
                double sea = seaward(px, pz);
                if (Double.isNaN(sea)) {
                    continue;
                }
                float y = land.heightAt(px, pz);
                if (r < 0.17f) {
                    put(shore, WRACK + (int) (g * 3.99f), px, y, pz, facing(sea), PACE);
                } else if (r > 0.975f) {
                    put(shore, DRIFT + (int) (g * 2.99f), px, y, pz, facing(sea) + (g - 0.5f), PACE * 0.9f);
                } else if (r > 0.971f && wrecks < 3) {
                    wrecks++;
                    put(shore, WRECK, px, y, pz, facing(sea), PACE);
                }
            }
        }
        for (float[] s : shore) {
            if (s[0] < BOAT) {
                reeds.add(s);
            } else if (s[0] >= ROCKS) {
                rocks.add(s);
            }
        }
    }

    List<float[]> boats() {
        return boats;
    }

    /** Where the waves meet something: rings and froth round rocks, boats and posts. */
    void stir(SolidWorld.Sky sky, Ripples water, float wind) {
        if (sky.view > 42f || sky.ice > 0.3f) {
            return;
        }
        float t = sky.seconds;
        for (float[] s : rocks) {
            if (land.seen(s[1], s[3], 2f)) {
                int which = (int) s[0] - ROCKS;
                float round = s[5] * (0.95f + 0.45f * hash(0, which)) * 1.02f;
                water.collar(s[1], s[3], round, Hash.of(s[1], s[3], 2171), 0.75f + 0.5f * wind);
                if (water.now(t * 4.5f)) {
                    float a = 6.2832f * water.any(), d = round * (0.85f + 0.3f * water.any());
                    water.foam(s[1] + (float) Math.cos(a) * d, s[3] + (float) Math.sin(a) * d, 0.22f, 0.60f + 0.3f * water.any(), 1.9f, 0.55f + 0.45f * wind);
                }
                if (water.now(t * 0.5f)) {
                    water.ring(s[1], s[3], round, round + 1.1f, 2.6f, 0.45f);
                }
            }
        }
        for (float[] s : boats) {
            if (water.now(t * 0.45f) && land.seen(s[1], s[3], 2f)) {
                water.ring(s[1], s[3], 0.55f, 1.55f, 2.4f, 0.40f);
            }
        }
        for (float[] s : landing) {
            if ((int) s[0] >= JETTY && (int) s[0] < RACK && water.now(t * 3f) && land.seen(s[1], s[3], 4f)) {
                double out = Math.PI / 2 - s[4];
                float ox = (float) Math.cos(out), oz = (float) Math.sin(out), far = PACE * (5.6f + 1.2f * ((int) s[0] - JETTY)), d = far * (0.35f + 0.68f * water.any()), side = water.any() < 0.5f ? 0.48f : -0.48f;
                water.foam(s[1] + ox * d - oz * side, s[3] + oz * d + ox * side, 0.14f, 0.46f, 1.5f, 0.8f + 0.3f * wind);
            }
        }
    }

    private static float hash(int k, int which) {
        return Hash.of(k, which, 182);
    }

    List<float[]> reeds() {
        return reeds;
    }

    List<float[]> rocks() {
        return rocks;
    }

    private boolean narrow(int x, int z) {
        return (dry(x + 7, z) || dry(x + 4, z)) && (dry(x - 7, z) || dry(x - 4, z)) || (dry(x, z + 7) || dry(x, z + 4)) && (dry(x, z - 7) || dry(x, z - 4));
    }

    private boolean landWithin(int x, int z, int d) {
        return dry(x + d, z) || dry(x - d, z) || dry(x, z + d) || dry(x, z - d);
    }

    /** A village within reach of open water has a jetty there. Looked for anew when one has come or gone. */
    void settle(List<Tribe> living, List<Building> buildings) {
        int now = 7 + buildings.size();
        for (Tribe t : living) {
            now = now * 31 + (int) (t.homeX * 3) * 517 + (int) (t.homeY * 3);
        }
        if (world == null || now == villages) {
            return;
        }
        villages = now;
        landing.clear();
        boats.clear();
        for (Tribe t : living) {
            float hx = (float) t.homeX, hz = (float) t.homeY, best = Float.MAX_VALUE, bx = 0f, bz = 0f;
            double way0 = 0;
            for (int z = (int) hz - 24; z <= hz + 24; z++) {
                for (int x = (int) hx - 24; x <= hx + 24; x++) {
                    float d = (float) Math.hypot(x + 0.5f - hx, z + 0.5f - hz);
                    if (d > 24f || d < 5f || d >= best || !dry(x, z) || !(wet(x + 1, z) || wet(x - 1, z) || wet(x, z + 1) || wet(x, z - 1))) {
                        continue;
                    }
                    double sea = seaward(x + 0.5f, z + 0.5f);
                    if (Double.isNaN(sea) || land.heightAt(x + 0.5f, z + 0.5f) > 0.8f || taken(x + 0.5f, z + 0.5f, 3.4f, buildings) || open(x + 0.5f + (float) Math.cos(sea), z + 0.5f + (float) Math.sin(sea), sea, 6f) < 5.5f) {
                        continue;
                    }
                    best = d;
                    bx = x + 0.5f;
                    bz = z + 0.5f;
                    way0 = sea;
                }
            }
            if (best == Float.MAX_VALUE) {
                continue;
            }
            float ox = (float) Math.cos(way0), oz = (float) Math.sin(way0), own = Hash.of(bx, bz, 2161);
            int which = (int) (own * 1.99f);
            put(landing, JETTY + which, bx, 0f, bz, facing(way0), PACE);
            float long1 = (5.6f + 1.2f * which) * PACE;
            for (int k = 0; k < 2 + which; k++) {
                // Beside the jetty, now on the one hand and now on the other, tied by the bow.
                float side = k % 2 == 0 ? 1.05f : -1.05f, out = long1 * (k < 2 ? 0.78f : 0.35f);
                float x = bx + ox * out - oz * side, z = bz + oz * out + ox * side;
                if (wet(x, z)) {
                    put(boats, BOAT, x, 0f, z, -way0 + (k % 2 == 0 ? Math.PI : 0) + 0.12 * (own - 0.5), PACE * 0.86f);
                }
            }
            for (int k = 0; k < 10; k++) {
                // One turned over on the beach, and a net on its poles.
                float along = (k % 2 == 0 ? 1f : -1f) * (2.6f + 0.8f * (k / 2)), x = bx - oz * along - ox * 0.9f, z = bz + ox * along - oz * 0.9f;
                if (!dry(x, z) || !dry(x + ox * 0.5f, z + oz * 0.5f) || land.heightAt(x, z) > 1.2f || taken(x, z, 2.6f, buildings) || crowded(x, z)) {
                    continue;
                }
                int had = 0;
                for (float[] l : landing) {
                    had += Math.hypot(l[1] - bx, l[3] - bz) < 12 ? 1 : 0;
                }
                if (had == 1) {
                    put(landing, KEEL, x, land.heightAt(x, z), z, -way0 + 0.5 * (own - 0.5) + 1.2, PACE * 0.86f);
                } else if (had == 2) {
                    put(landing, RACK + which, x - ox * 0.6f, land.heightAt(x - ox * 0.6f, z - oz * 0.6f), z - oz * 0.6f, facing(way0), PACE);
                    break;
                }
            }
        }
    }

    private boolean crowded(float x, float z) {
        for (float[] l : landing) {
            if (Math.hypot(l[1] - x, l[3] - z) < 1.9) {
                return true;
            }
        }
        return false;
    }

    private static boolean taken(float x, float z, float room, List<Building> buildings) {
        for (Building b : buildings) {
            if (Math.hypot(b.x + 0.5f - x, b.y + 0.5f - z) < room) {
                return true;
            }
        }
        return false;
    }

    /** Whether a tree there would stand in the nets or through a boat. */
    boolean taken(float x, float z) {
        for (float[] l : landing) {
            if (Math.abs(l[1] - x) < 1.4f && Math.abs(l[3] - z) < 1.4f) {
                return true;
            }
        }
        return false;
    }

    void shores(SolidWorld.Sky sky, float screen, float time) {
        if (sky.view > 110f) {
            return;
        }
        int season = (int) (sky.year % 4f), level = screen > 44f ? Woods.NEAR : screen > 18f ? Woods.MID : Woods.FAR;
        boolean plain = screen < 24f;
        for (float[] s : shore) {
            int kind = (int) s[0];
            if (kind >= WRACK && kind < DRIFT && (sky.view > 32f || sky.snow > 0.5f) || !land.seen(s[1], s[3], 2f)) {
                continue;
            }
            if (kind < BOAT) {
                int k = kind - REED;
                swaying.add(made.computeIfAbsent((REED + 10 + k + season * 8) * 8 + 100000 + level, q -> Woods.make(Woods.REEDS << 6 | (k & 3) << 4 | (k >> 2) << 3 | season, level).mesh()), s[1], s[2], s[3], s[5], s[4], 0.6f, 1f, 1f);
                continue;
            }
            Maker m = kind < DRIFT ? c -> Shoreline.wrack(c, kind - WRACK) : kind < WRECK ? c -> Shoreline.trunk(c, kind - DRIFT) : kind < ROCKS ? Shoreline::wreck : c -> Shoreline.rocks(c, kind - ROCKS);
            still.add(mesh(kind, plain, m), s[1], s[2], s[3], s[5], s[4], 1f, 1f, 1f);
        }
        for (float[] s : landing) {
            int kind = (int) s[0];
            if (land.seen(s[1], s[3], 4f)) {
                Maker m = kind == KEEL ? Shoreline::keelUp : kind < RACK ? c -> Shoreline.jetty(c, kind - JETTY) : c -> Shoreline.rack(c, kind - RACK);
                still.add(mesh(kind, plain, m), s[1], s[2], s[3], s[5], s[4], 1f, 1f, 1f);
            }
        }
        for (float[] s : boats) {
            if (land.seen(s[1], s[3], 2f)) {
                // They ride on the swell, and lie fast in the ice.
                float own = s[1] * 1.7f + s[3], free = 1f - Math.min(1f, sky.ice * 1.5f), roll = free * 0.07f * (float) Math.sin(time * 1.3f + own), nod = free * 0.03f * (float) Math.sin(time * 0.9f + own * 2f);
                way.fromAngleNormalAxis(s[4] + free * 0.05f * (float) Math.sin(time * 0.4f + own), Vector3f.UNIT_Y).multLocal(tip.fromAngleNormalAxis(roll, Vector3f.UNIT_X)).multLocal(tip.fromAngleNormalAxis(nod, Vector3f.UNIT_Z));
                still.add(mesh(BOAT, plain, Shoreline::boat), s[1], 0.02f + free * 0.025f * (float) Math.sin(time * 1.1f + own), s[3], s[5], way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 1f, 1f, 1f);
            }
        }
    }
}
