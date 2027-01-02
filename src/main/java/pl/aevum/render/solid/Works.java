package pl.aevum.render.solid;

import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import pl.aevum.audio.Sfx;
import pl.aevum.npc.Npc;
import pl.aevum.sim.Building;
import pl.aevum.sim.Crop;
import pl.aevum.sim.ResourceNode;

/**
 * Houses going up, fields and quarries: what lies about a site until it is
 * built in, sheaves where corn was cut, a scarecrow and the crows that do not
 * mind it, and a rock that is worked on for longer than a moment.
 *
 * As with {@link Craft}, whose chips and dust it throws, it only looks at the
 * simulation and is not saved.
 */
final class Works {

    /** Seconds of the world sheaves stand, and a wreath hangs on a new roof. */
    private static final float STAND = 55f, HANGS = 40f;
    private static final int SHEAVES = 160, CROWS = 9;

    private final SolidWorld.Land land;
    private final Crowd still, swaying;
    private final Aloft aloft;
    private final Craft craft;
    private final Ground ground;
    private final Random rng = new Random(4177L);
    private final Map<Integer, Mesh> made = new HashMap<>();

    /** Of each site: how far it was, seconds of work still to be seen, when the next blow falls, and how long it has been done. */
    private final Map<Building, float[]> sites = new IdentityHashMap<>();
    /** Corn that is ripe and in view; and what has been sown while one looked. */
    private final Map<Crop, Integer> ripe = new IdentityHashMap<>();
    private final Map<Crop, Boolean> sown = new IdentityHashMap<>();
    /** {x, z, age, its own number}. */
    private final List<float[]> sheaves = new ArrayList<>();
    /** How much there was of each rock; and what is being struck: {x, y, z, age, sandy}. */
    private final Map<ResourceNode, Integer> rocks = new IdentityHashMap<>();
    private final List<float[]> struck = new ArrayList<>();
    /** Where those are who have come to reap: {x, z}. */
    private final List<float[]> reapers = new ArrayList<>();
    /** {x, z, its own number, whether the corn round it is young}. */
    private final List<float[]> scarecrows = new ArrayList<>();
    /** {x, y, z, turned, wait, beats, whether it is off, a field's x and z}. */
    private final List<float[]> crows = new ArrayList<>();
    /** Where each ploughman was: {x, z, since the last furrow}; and the furrows: {x, z, turned, age}. */
    private final Map<Npc, float[]> ploughs = new IdentityHashMap<>();
    private final List<float[]> furrows = new ArrayList<>();
    private final Set<Integer> tilled = new HashSet<>();
    private float survey;
    private int picture;

    Works(SolidWorld.Land land, Crowd still, Crowd swaying, Aloft aloft, Craft craft, Ground ground) {
        this.ground = ground;
        this.land = land;
        this.still = still;
        this.swaying = swaying;
        this.aloft = aloft;
        this.craft = craft;
    }

    void clear() {
        sites.clear();
        ripe.clear();
        sown.clear();
        sheaves.clear();
        rocks.clear();
        struck.clear();
        scarecrows.clear();
        crows.clear();
        ploughs.clear();
        furrows.clear();
        tilled.clear();
        survey = 0f;
    }

    private interface Maker {
        void make(Carpentry c);
    }

    private Mesh mesh(int key, Maker m) {
        return made.computeIfAbsent(key, k -> {
            Carpentry c = new Carpentry();
            m.make(c);
            return c.mesh();
        });
    }

    // --------------------------------------------------------------- the sites

    /**
     * A building, whole or not.
     *
     * @param stage as in Village; {@code ridge} how high its roof is over its foot, or nought
     */
    void site(Building b, int stage, float ridge, float x, float y, float z, float size, double turned, float lived, boolean near) {
        float[] s = sites.get(b);
        float now = (float) b.progress;
        if (s == null) {
            if (now >= 1f) {
                return;
            }
            s = new float[]{now, 0f, 0f, 0f};
            sites.put(b, s);
        }
        if (now > s[0] + 1e-5f) {
            s[1] = 2.5f;
            if (now >= 1f) {
                s[1] = 0f;
                s[3] = HANGS;
                for (int k = 0; near && k < 10; k++) {
                    float a = k * 0.628f;
                    craft.puff(x + 1.7f * (float) Math.cos(a), y + 0.25f, z + 1.5f * (float) Math.sin(a), 0.66f, 0.3f, 1.9f);
                }
                craft.strike(Sfx.Cue.LOGS, x, z, 1f);
            }
        }
        s[0] = now;
        if (now >= 1f) {
            s[3] -= lived;
            if (s[3] <= 0f) {
                sites.remove(b);
            } else if (ridge > 0f && near) {
                // A wreath on the ridge, for luck, until it is dry.
                swaying.add(mesh(1, Works::wreath), x, y + ridge * size, z, size, turned, 0.5f, 1f, Math.min(1f, s[3] / 4f));
            }
            return;
        }
        if (s[1] > 0f) {
            s[1] -= lived;
            s[2] -= lived;
            if (s[2] <= 0f) {
                s[2] = 0.75f + 0.65f * rng.nextFloat();
                float a = 6.28f * rng.nextFloat(), px = x + 1.5f * (float) Math.cos(a), pz = z + 1.2f * (float) Math.sin(a);
                float up = stage == Village.PLOT ? 0.1f : stage == Village.WALLS ? 0.9f : 2.1f;
                Sfx.Cue cue = stage == Village.PLOT ? Sfx.Cue.HOE : stage == Village.ROOFING ? Sfx.Cue.THATCH : rng.nextInt(3) == 0 ? Sfx.Cue.ADZE : stage == Village.WALLS && rng.nextInt(3) == 0 ? Sfx.Cue.SAW : Sfx.Cue.KNOCK;
                craft.strike(cue, px, pz, 0.9f);
                if (near) {
                    craft.puff(px, y + up, pz, 0.68f, 0.25f, 0.9f);
                    if (stage > Village.PLOT) {
                        craft.throwOff(px, y + up, pz, 2, 0, a + 3.1416f);
                    }
                }
            }
        }
        if (stage > Village.PLOT && near) {
            // What is not yet built in lies before it, less and less.
            int left = Math.max(1, Math.min(5, (int) Math.ceil((1f - now) * 6f)));
            float sin = (float) Math.sin(turned), cos = (float) Math.cos(turned);
            for (int e = 0; e < 2; e++) {
                // Each lies on the ground where it is, which need not be as high as the sill.
                int what = e;
                float lx = e == 0 ? -1.25f : 1.35f, px = x + size * (lx * cos + 2.95f * sin), pz = z + size * (2.95f * cos - lx * sin);
                still.add(mesh(10 + left + 10 * e, c -> heap(c, left, what)), px, land.heightAt(px, pz), pz, size, turned, 1f, 1f, 1f);
            }
        }
    }

    /** Boards on two bearers, or stones. */
    private static void heap(Carpentry c, int left, int what) {
        for (int k = 0; what == 0 && k < left * 4; k++) {
            float h = Hash.of(k, 1f, 2601), g = Hash.of(2f, k, 2602);
            c.beam(0.04f * (h - 0.5f), 0.17f + 0.125f * (k / 5), -0.50f + 0.25f * (k % 5) + 0.03f * (g - 0.5f), new float[]{0f, 0f, -0.11f}, new float[]{1.05f + 0.12f * h, 0f, 0.03f * (g - 0.5f)}, new float[]{0f, 0.05f, 0f}, h, Carpentry.dye(0xD6C096, 0.82f + 0.3f * g));
        }
        for (int e = -1; what == 0 && e <= 1; e += 2) {
            c.log(0.75f * e, 0.05f, -0.66f, 0.75f * e, 0.05f, 0.66f, 0.06f, 0.06f, Carpentry.LOG, 0.4f, Carpentry.dye(0x94836A, 1f), 0f, 0f, 0f);
        }
        for (int k = 0; what == 1 && k < left * 5; k++) {
            float h = Hash.of(k, 3f, 2603), a = k * 2.4f, d = 0.19f * (float) Math.sqrt(k % 12 + 0.5f) * (k < 12 ? 1f : 0.75f);
            c.crag(d * (float) Math.cos(a), 0.13f + 0.24f * (k / 12), d * (float) Math.sin(a), (float) Math.cos(h * 7), (float) Math.sin(h * 7), 0.22f, 0.17f, 0.18f, h, Carpentry.dye(0xB2ADA2, 0.82f + 0.32f * h), false);
        }
    }

    /** A hoop of green with ribbons, on a short pole. */
    private static void wreath(Carpentry c) {
        c.log(0f, -0.15f, 0f, 0f, 1.15f, 0f, 0.035f, 0.025f, Carpentry.PILE, 0.4f, Carpentry.dye(0xA89478, 1f), 0f, 0f, -99f);
        int n = 14;
        for (int k = 0; k < n; k++) {
            float a = k * 6.2832f / n, b = (k + 1) * 6.2832f / n, r = 0.30f;
            c.log(r * (float) Math.cos(a), 0.80f + r * (float) Math.sin(a), 0.04f, r * (float) Math.cos(b), 0.80f + r * (float) Math.sin(b), 0.04f, 0.085f, 0.085f, Carpentry.HAY, 0.07f * k, Carpentry.dye(k % 2 == 0 ? 0x5E8A44 : 0x6E9A4C, 1f), 0f, 0f, 0f);
        }
        int since = c.corners();
        int[] gay = {0xC8443C, 0xF0E4C8, 0x4C74A8};
        for (int k = 0; k < 3; k++) {
            float x = -0.16f + 0.16f * k;
            c.cloth(new float[][]{{x - 0.045f, 0.52f, 0.06f, 0f, 0f}, {x + 0.045f, 0.52f, 0.06f, 0.1f, 0f}, {x + 0.06f, -0.12f - 0.06f * k, 0.12f, 0.1f, 1f}, {x - 0.03f, -0.12f - 0.06f * k, 0.12f, 0f, 1f}}, 0f, 0.3f, 0.95f, 0.3f * k, Carpentry.dye(gay[k], 1f));
        }
        c.hangs(since, 0.52f, Fields.BENDS, 1.0f);
    }

    // --------------------------------------------------------------- the fields

    /** Corn is drawn. */
    void corn(Crop c, float x, float y, float z, boolean near) {
        if (c.growth >= 1.0) {
            ripe.put(c, picture);
        } else if (c.growth < 0.02 && near && sown.put(c, true) == null) {
            craft.strike(Sfx.Cue.HOE, x, z, 1f);
            for (int k = 0; k < 2; k++) {
                craft.puff(x + 0.5f * (rng.nextFloat() - 0.5f), y + 0.1f, z + 0.5f * (rng.nextFloat() - 0.5f), 0.46f, 0.05f, 0.9f);
            }
        }
    }

    /** Looks who is at the corn, and what of it has gone. */
    void fields(List<Npc> people, List<Crop> crops, SolidWorld.Sky sky) {
        picture++;
        for (Iterator<Map.Entry<Crop, Integer>> i = ripe.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Crop, Integer> e = i.next();
            Crop c = e.getKey();
            if (!c.dead) {
                if (picture - e.getValue() > 90) {
                    i.remove();
                }
                continue;
            }
            i.remove();
            float x = c.x + 0.5f, z = c.y + 0.5f;
            for (float[] r : reapers) {
                if (Math.abs(r[0] - x) < 2.5f && Math.abs(r[1] - z) < 2.5f) {
                    reap(x, z, Hash.of(x, z, 2611));
                    break;
                }
            }
        }
        reapers.clear();
        for (Npc n : people) {
            if (!n.dead && n.task == Npc.Task.HARVEST) {
                reapers.add(new float[]{(float) n.x, (float) n.y});
            }
        }
        if (sown.size() > 3000) {
            sown.clear();
        }
        survey -= sky.seconds;
        if (survey <= 0f) {
            survey = 3f;
            watchmen(crops);
        }
    }

    private void reap(float x, float z, float own) {
        craft.strike(Sfx.Cue.MOW, x, z, 1f);
        float y = land.heightAt(x, z);
        for (int k = 0; k < 4; k++) {
            craft.puff(x + 0.8f * (rng.nextFloat() - 0.5f), y + 0.45f, z + 0.8f * (rng.nextFloat() - 0.5f), 0.78f, 0f, 0.9f);
        }
        // Every other swath makes a sheaf.
        if (own < 0.6f) {
            if (sheaves.size() >= SHEAVES) {
                sheaves.remove(0);
            }
            sheaves.add(new float[]{x, z, 0f, own});
        }
    }

    /** One scarecrow to a field that is worth it. */
    private void watchmen(List<Crop> crops) {
        Map<Integer, float[]> fields = new HashMap<>();
        tilled.clear();
        for (Crop c : crops) {
            if (!c.dead) {
                tilled.add(c.y * 1000 + c.x);
                float[] f = fields.computeIfAbsent(c.y / 14 * 1000 + c.x / 14, k -> new float[4]);
                f[0] += c.x;
                f[1] += c.y;
                f[2]++;
                f[3] += (float) Math.min(1.0, c.growth);
            }
        }
        scarecrows.clear();
        for (Map.Entry<Integer, float[]> e : fields.entrySet()) {
            float[] f = e.getValue();
            if (f[2] < 9) {
                continue;
            }
            float mx = f[0] / f[2], mz = f[1] / f[2], best = Float.MAX_VALUE;
            Crop at = null;
            for (Crop c : crops) {
                float d = (float) Math.hypot(c.x - mx, c.y - mz);
                if (!c.dead && d < best) {
                    best = d;
                    at = c;
                }
            }
            boolean alone = at != null;
            for (float[] s : scarecrows) {
                // A field that lies across two squares of the count is still one field.
                alone &= Math.hypot(at.x - s[0], at.y - s[1]) > 8;
            }
            if (alone) {
                scarecrows.add(new float[]{at.x + 0.95f, at.y + 0.95f, Hash.of(e.getKey(), 1f, 2621), f[3] / f[2]});
            }
        }
    }

    /** Whether there is a field next to it: two sown tiles at least, for one may be anywhere. */
    private boolean beside(float x, float z) {
        int n = 0;
        for (int i = 0; i < 9; i++) {
            n += tilled(x + i % 3 - 1, z + i / 3 - 1) ? 1 : 0;
        }
        return n >= 2;
    }

    private boolean tilled(float x, float z) {
        return tilled.contains((int) z * 1000 + (int) x);
    }

    /** Whoever goes to sow by a field draws an ard after him, and it leaves a furrow. */
    private void plough(SolidWorld.Sky sky, List<Npc> people) {
        for (int i = furrows.size() - 1; i >= 0; i--) {
            float[] f = furrows.get(i);
            f[3] += sky.lived;
            if (f[3] > 35f) {
                furrows.remove(i);
            } else if (land.seen(f[0], f[1], 0.5f)) {
                still.add(mesh(6, Works::furrow), f[0], land.heightAt(f[0], f[1]) - 0.05f * Math.max(0f, (f[3] - 23f) / 12f), f[1], 1f, f[2], 0.9f, 1f, 1f);
            }
        }
        for (Npc n : people) {
            if (n.dead || n.task != Npc.Task.SOW) {
                continue;
            }
            float x = (float) n.x, z = (float) n.y;
            if (!land.seen(x, z, 1f) || tilled(x, z) || !beside(x, z) || ground.worn(x, z) > 0.35f) {
                continue;
            }
            float[] p = ploughs.computeIfAbsent(n, k -> new float[]{x, z, 0f, 0f});
            float dx = x - p[0], dz = z - p[1], d = (float) Math.sqrt(dx * dx + dz * dz);
            if (d > 2f) {
                p[2] = 0f;
            } else if (d > 1e-4f) {
                p[2] += d;
                p[3] = (float) Math.atan2(dx, dz);
            }
            p[0] = x;
            p[1] = z;
            float sin = (float) Math.sin(p[3]), cos = (float) Math.cos(p[3]), px = x - 0.52f * sin, pz = z - 0.52f * cos, y = land.heightAt(px, pz);
            still.add(mesh(5, Works::ard), px, y, pz, 0.56f, p[3], 1f, 1f, 1f);
            if (p[2] > 0.30f) {
                p[2] = 0f;
                if (furrows.size() < 400) {
                    furrows.add(new float[]{px, pz, p[3], 0f});
                }
                craft.puff(px, y + 0.05f, pz, 0.48f, 0.05f, 0.6f);
            }
        }
        if (ploughs.size() > 200) {
            ploughs.clear();
        }
    }

    /** A crooked beam with a share under it and two handles; it points to +z. */
    private static void ard(Carpentry c) {
        float[] wood = Carpentry.dye(0xA08660, 1f), iron = Carpentry.dye(0x70706E, 1f);
        c.log(0f, 0.10f, -0.15f, 0f, 0.42f, 0.35f, 0.050f, 0.042f, Carpentry.PILE, 0.3f, wood, 0f, 0f, -99f);
        c.log(0f, 0.42f, 0.35f, 0f, 0.86f, 0.95f, 0.042f, 0.030f, Carpentry.PILE, 0.4f, wood, 0f, 0f, -99f);
        c.log(-0.20f, 0.86f, 0.95f, 0.20f, 0.86f, 0.95f, 0.024f, 0.024f, Carpentry.PILE, 0.5f, wood, 0f, 0f, -99f);
        c.log(0f, 0.16f, -0.32f, 0f, -0.06f, 0.16f, 0.065f, 0.018f, Carpentry.CAP, 0.5f, iron, 0f, 0f, -99f);
        for (int e = -1; e <= 1; e += 2) {
            c.log(0.03f * e, 0.12f, -0.20f, 0.20f * e, 0.80f, -0.62f, 0.032f, 0.026f, Carpentry.PILE, 0.6f, wood, 0f, 0f, -99f);
        }
    }

    private static void furrow(Carpentry c) {
        float[] dark = Carpentry.dye(0x5E452F, 1f), turned = Carpentry.dye(0x846546, 1f);
        c.mound(0f, -0.045f, 0f, 0f, 1f, 0.34f, 0.060f, 0.055f, 0.3f, dark, dark, 0f);
        for (int e = -1; e <= 1; e += 2) {
            c.mound(0.085f * e, -0.03f, 0.02f * e, 0f, 1f, 0.32f, 0.060f, 0.075f, 0.3f + 0.2f * e, turned, turned, 0f);
        }
    }

    /** Whether one of the scarecrows stands there. */
    boolean watched(float x, float z) {
        for (float[] s : scarecrows) {
            if (Math.hypot(s[0] - x, s[1] - z) < 0.8) {
                return true;
            }
        }
        return false;
    }

    private static void scarecrow(Carpentry c) {
        float[] pole = Carpentry.dye(0x94836A, 1f), straw = Carpentry.dye(0xDCC484, 1f);
        c.log(0f, -0.2f, 0f, 0.03f, 2.55f, 0f, 0.055f, 0.045f, Carpentry.PILE, 0.4f, pole, 0f, 0f, -99f);
        c.log(-0.95f, 1.98f, 0.02f, 0.95f, 1.90f, 0.02f, 0.042f, 0.038f, Carpentry.PILE, 0.6f, pole, 0f, 0f, -99f);
        Wayside.ball(c, 0.03f, 2.48f, 0f, 0.21f, 0xD8C49A);
        c.turned(0.03f, 2.58f, 0f, new float[]{0.42f, 0.40f, 0.20f, 0.17f, 0.02f}, new float[]{0f, 0.03f, 0.06f, 0.24f, 0.28f}, 12, Carpentry.ROPE + 0.4f, Carpentry.dye(0xB89858, 1f), 0.05f);
        for (int e = -1; e <= 1; e += 2) {
            for (int k = 0; k < 7; k++) {
                float h = Hash.of(k, e, 2622);
                c.log(0.90f * e, 1.92f, 0.02f, (1.10f + 0.10f * h) * e, 1.80f - 0.20f * h, 0.22f * (h - 0.5f), 0.012f, 0.008f, Carpentry.ROPE, h, straw, 0f, 0f, 0f);
            }
        }
        int since = c.corners();
        float[] coat = Carpentry.dye(0x7A5C48, 1f), patch = Carpentry.dye(0x9A4A3C, 1f);
        for (int s = -1; s <= 1; s += 2) {
            float z = 0.13f * s;
            c.cloth(new float[][]{{-0.34f, 2.08f, z, 0f, 0f}, {0.38f, 2.06f, z, 0.7f, 0f}, {0.46f, 0.92f, z * 1.9f, 0.7f, 1f}, {-0.44f, 0.86f, z * 1.9f, 0f, 1f}}, 0f, 0.15f, s, 0.3f, coat);
            for (int e = -1; e <= 1; e += 2) {
                c.cloth(new float[][]{{0.30f * e, 2.08f, z, 0f, 0f}, {0.92f * e, 2.02f, z * 0.7f, 0.6f, 0f}, {0.92f * e, 1.66f, z * 0.7f, 0.6f, 0.4f}, {0.30f * e, 1.62f, z, 0f, 0.4f}}, 0f, 0.15f, s, 0.4f, coat);
            }
        }
        c.cloth(new float[][]{{0.02f, 1.50f, 0.20f, 0f, 0f}, {0.24f, 1.52f, 0.20f, 0.2f, 0f}, {0.25f, 1.28f, 0.215f, 0.2f, 0.2f}, {0.03f, 1.26f, 0.215f, 0f, 0.2f}}, 0f, 0.1f, 1f, 0.5f, patch);
        c.hangs(since, 2.0f, Fields.BENDS, 0.35f);
    }

    /** Crows come down on what has been sown, hop about, and are up and away when somebody is near. */
    private void crows(SolidWorld.Sky sky, List<Npc> people) {
        boolean day = sky.night < 0.35f && sky.snow < 0.5f && sky.rain < 0.4f && sky.blizzard < 0.2f;
        if (day && crows.size() < CROWS && rng.nextFloat() < sky.seconds * 0.5f) {
            for (float[] f : scarecrows) {
                if (f[3] < 0.45f && land.seen(f[0], f[1], 0f) && rng.nextInt(2) == 0) {
                    float a = 6.28f * rng.nextFloat(), d = 1.2f + 3f * rng.nextFloat(), x = f[0] + d * (float) Math.cos(a), z = f[1] + d * (float) Math.sin(a);
                    crows.add(new float[]{x, land.heightAt(x, z) + 6f, z, a + 3.1416f, 0f, 9f * rng.nextFloat(), 2f, f[0], f[1]});
                    break;
                }
            }
        }
        float t = sky.lived;
        for (int i = crows.size() - 1; i >= 0; i--) {
            float[] c = crows.get(i);
            float foot = land.heightAt(c[0], c[2]);
            if (c[6] == 2f) {
                // Coming down.
                c[1] = Math.max(foot, c[1] - 2.6f * t);
                c[5] += 2.4f * t;
                if (c[1] <= foot + 0.02f) {
                    c[6] = 0f;
                    c[4] = 1f + 2f * rng.nextFloat();
                }
                aloft.bird(c[0], c[1] + 0.1f, c[2], c[3], c[5], 1.0f);
                continue;
            }
            if (c[6] == 1f) {
                c[0] += 3.4f * t * (float) Math.sin(c[3]);
                c[2] += 3.4f * t * (float) Math.cos(c[3]);
                c[1] += 2.4f * t;
                c[5] += 3.4f * t;
                if (c[1] > foot + 11f) {
                    crows.remove(i);
                } else {
                    aloft.bird(c[0], c[1], c[2], c[3], c[5], 1.0f);
                }
                continue;
            }
            boolean scared = !day;
            for (Npc n : people) {
                if (Math.abs(n.x - c[0]) < 2.4 && Math.abs(n.y - c[2]) < 2.4 && !n.dead) {
                    scared = true;
                    c[3] = (float) Math.atan2(c[0] - n.x, c[2] - n.y);
                    break;
                }
            }
            c[4] -= t;
            if (scared || c[4] < -25f) {
                c[6] = 1f;
                c[1] = foot + 0.1f;
                craft.strike(Sfx.Cue.WING, c[0], c[2], 0.7f);
                if (rng.nextInt(3) == 0) {
                    craft.strike(Sfx.Cue.CAW, c[0], c[2], 0.6f);
                }
                continue;
            }
            // A hop every second or two.
            float beat = (c[4] + 60f) % 1.7f;
            if (beat < 0.18f && t > 0f) {
                c[3] += 1.6f * t * (rng.nextFloat() - 0.5f) * 20f;
                c[0] += 1.3f * t * (float) Math.sin(c[3]);
                c[2] += 1.3f * t * (float) Math.cos(c[3]);
            }
            aloft.perched(c[0], foot + (beat < 0.18f ? 0.10f : 0f), c[2], c[3], 0.95f);
        }
    }

    // --------------------------------------------------------------- the rocks

    /** A rock is there, or has just been used up. */
    void rock(ResourceNode n, float x, float y, float z) {
        int now = n.depleted ? 0 : n.amount;
        Integer was = rocks.put(n, now);
        if (was != null && now < was && struck.size() < 20) {
            struck.add(new float[]{x, y, z, 0f, n.type == ResourceNode.Type.SAND ? 1f : 0f, 6.28f * rng.nextFloat()});
        }
        if (n.depleted) {
            rocks.remove(n);
        }
    }

    /** Whether it has ever been seen: a rock that is used up is looked at once more. */
    boolean knows(ResourceNode n) {
        return rocks.containsKey(n);
    }

    private void quarry(float t) {
        for (int i = struck.size() - 1; i >= 0; i--) {
            float[] s = struck.get(i);
            float was = s[3];
            s[3] += t;
            for (int k = 0; k < 4; k++) {
                float at = 0.02f + 0.55f * k;
                if (was < at && s[3] >= at) {
                    boolean sand = s[4] > 0f;
                    craft.strike(sand ? Sfx.Cue.HOE : Sfx.Cue.ANVIL, s[0], s[2], 1f);
                    craft.puff(s[0], s[1] + 0.35f, s[2], sand ? 0.80f : 0.68f, sand ? 0f : 0.9f, 1.2f);
                    if (!sand) {
                        craft.throwOff(s[0], s[1] + 0.45f, s[2], 3, 1, s[5] + k);
                    }
                }
            }
            if (s[3] > 2f) {
                craft.strike(Sfx.Cue.SPOIL, s[0], s[2], 1f);
                struck.remove(i);
            }
        }
    }

    // --------------------------------------------------------------- showing

    void draw(SolidWorld.Sky sky, List<Npc> people) {
        float t = sky.lived;
        quarry(t);
        for (int i = sheaves.size() - 1; i >= 0; i--) {
            float[] s = sheaves.get(i);
            s[2] += t;
            if (s[2] > STAND) {
                sheaves.remove(i);
            } else if (sky.view < 40f && land.seen(s[0], s[1], 1f)) {
                boolean far = sky.view > 17f;
                still.add(mesh(far ? 3 : 2, c -> {
                    c.plain = far;
                    for (int k = 0; k < 3; k++) {
                        Workshops.sheaf(c, 0.26f * (float) Math.cos(k * 2.1f), 0.26f * (float) Math.sin(k * 2.1f), 1.05f + 0.06f * k);
                    }
                }), s[0], land.heightAt(s[0], s[1]) - 0.5f * Math.max(0f, 1f - (STAND - s[2]) / 6f), s[1], 0.56f * Math.min(1f, 0.7f + s[2]), s[3] * 20f, 0.8f, 1f, 1f);
            }
        }
        if (sky.view < 45f) {
            for (float[] s : scarecrows) {
                if (land.seen(s[0], s[1], 1f)) {
                    swaying.add(mesh(4, Works::scarecrow), s[0], land.heightAt(s[0], s[1]), s[1], 0.56f, Math.PI + 1.2f * (s[2] - 0.5f), 0.7f, 1f, 1f);
                }
            }
        }
        if (sky.view < 26f) {
            crows(sky, people);
            plough(sky, people);
        }
    }
}
