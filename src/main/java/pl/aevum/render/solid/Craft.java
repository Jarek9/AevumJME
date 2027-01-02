package pl.aevum.render.solid;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import pl.aevum.audio.Sfx;
import pl.aevum.npc.Npc;
import pl.aevum.sim.Building;
import pl.aevum.sim.Tree;

/**
 * Work that can be seen: chips from under an axe, grit off a rock, a smithy
 * with its hammer going, a mill in a haze of flour; and by the granary what
 * the village has put by.
 *
 * In the simulation a craftsman is done the moment he is there. Here his
 * workshop goes on for a while after him. None of it changes anything, and
 * none of it is saved.
 */
final class Craft {

    /** Seconds of the world a workshop is at work after somebody has come to it. */
    private static final float GOES_ON = 16f;
    private static final int CHIPS = 320, PUFFS = 70;

    private final SolidWorld.Land land;
    private final Crowd crowd;
    private final Flames flames;
    private final Smoke smoke;
    private final Random rng = new Random(1031L);
    /** How long each is still at work, and how far on in it. */
    private final Map<Building, float[]> busy = new IdentityHashMap<>();
    /** {x, y, z, and how fast each way, age, turned, what}. */
    private final List<float[]> chips = new ArrayList<>();
    /** {x, y, z, age, its own number, grey, stony, how big}. */
    private final List<float[]> puffs = new ArrayList<>();
    /** What has been struck in the workshops in this picture, as {@link Folk#heard} has it. */
    private final List<float[]> struck = new ArrayList<>();
    private final Map<Integer, Mesh> made = new HashMap<>();
    private final Quaternion way = new Quaternion();

    Craft(SolidWorld.Land land, Crowd crowd, Flames flames, Smoke smoke) {
        this.land = land;
        this.crowd = crowd;
        this.flames = flames;
        this.smoke = smoke;
    }

    void clear() {
        aimed.clear();
        cutters.clear();
        felled.clear();
        busy.clear();
        chips.clear();
        puffs.clear();
        struck.clear();
    }

    private static Building.Type shop(Npc.Task t) {
        return switch (t) {
            case FORGE_ARM -> Building.Type.FORGE;
            case MILL_GRAIN -> Building.Type.MILL;
            case BAKE -> Building.Type.BAKERY;
            case MAKE_CLOTHES -> Building.Type.WORKSHOP;
            default -> null;
        };
    }

    /** Looks who has come to which workshop. */
    void look(List<Npc> people, List<Building> buildings) {
        fell(people);
        for (Npc n : people) {
            Building.Type type = n.dead || n.task == null ? null : shop(n.task);
            if (type == null) {
                continue;
            }
            for (Building b : buildings) {
                if (b.type == type && b.progress >= 1.0 && Math.abs(b.x + 0.5 - n.x) < 3 && Math.abs(b.y + 0.5 - n.y) < 3) {
                    busy.computeIfAbsent(b, k -> new float[2])[0] = GOES_ON;
                }
            }
        }
    }

    // ------------------------------------------------------------ trees that fall

    /** Seconds a cut tree still stands under the axe, and takes to come down. */
    static final float STANDS = 1.15f, FALLS = 1.25f;
    private static final float GONE = STANDS + FALLS + 3.2f;
    /** Trees somebody is just coming up to with an axe; how each was last drawn, and where he stood. */
    private final Map<Tree, float[]> aimed = new IdentityHashMap<>();
    /** See SolidWorld.timber. */
    private final List<float[]> felled = new ArrayList<>();

    List<float[]> felled() {
        return felled;
    }

    /** Where those are who have gone to cut wood: {x, z}. */
    private final List<float[]> cutters = new ArrayList<>();

    /** A tree is drawn, this way; whoever stands right before it with an axe has come for it. */
    void stands(Tree t, int kind, float x, float y, float z, float size, float turned, float tall) {
        for (float[] c : cutters) {
            if (Math.abs(x - c[0]) < 2.4f && Math.abs(z - c[1]) < 2.4f) {
                aimed.put(t, new float[]{kind, x, y, z, size, turned, tall, 0f, (float) Math.atan2(x - c[0], z - c[1]), 30f});
                return;
            }
        }
    }

    /**
     * In the simulation a tree is gone at the first touch of the axe. Here it
     * takes a few strokes more, and goes over away from whoever cut it.
     */
    private void fell(List<Npc> people) {
        for (java.util.Iterator<Map.Entry<Tree, float[]>> i = aimed.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<Tree, float[]> e = i.next();
            float[] a = e.getValue();
            if (e.getKey().dead) {
                i.remove();
                if (a[4] > 0f && felled.size() < 24) {
                    a[7] = 0f;
                    felled.add(a);
                }
            } else if (--a[9] < 0) {
                i.remove();
            }
        }
        cutters.clear();
        for (Npc n : people) {
            if (!n.dead && n.task == Npc.Task.GATHER_WOOD) {
                cutters.add(new float[]{(float) n.x, (float) n.y});
            }
        }
    }

    private void fall(float t) {
        for (int i = felled.size() - 1; i >= 0; i--) {
            float[] f = felled.get(i);
            float was = f[7];
            f[7] += t;
            if (f[7] > GONE) {
                felled.remove(i);
                continue;
            }
            float dx = (float) Math.sin(f[8]), dz = (float) Math.cos(f[8]);
            for (int k = 0; k < 3; k++) {
                float at = 0.02f + 0.42f * k;
                if (was < at && f[7] >= at) {
                    struck.add(new float[]{Sfx.Cue.CHOP.ordinal(), f[1], f[3], 1f});
                    throwOff(f[1] - dx * 0.2f, f[2] + 0.45f, f[3] - dz * 0.2f, 5, 0, f[8]);
                }
            }
            if (was < STANDS && f[7] >= STANDS) {
                struck.add(new float[]{Sfx.Cue.TREE_FALL.ordinal(), f[1], f[3], 1f});
            }
            if (was < STANDS + FALLS && f[7] >= STANDS + FALLS) {
                // Dust and twigs all along where it comes down.
                for (int k = 0; k < 9; k++) {
                    float far = f[4] * (1.0f + 0.55f * k), side = 1.1f * f[4] * (rng.nextFloat() - 0.5f), x = f[1] + dx * far + dz * side, z = f[3] + dz * far - dx * side;
                    puff(x, land.heightAt(x, z) + 0.15f, z, 0.62f, 0.2f, 1.9f);
                }
                throwOff(f[1] + dx * 3f * f[4], f[2] + 0.3f, f[3] + dz * 3f * f[4], 6, 0, f[8]);
            }
        }
    }

    /** Something has been struck somewhere, and is to be heard. */
    void strike(Sfx.Cue cue, float x, float z, float loud) {
        if (struck.size() < 40) {
            struck.add(new float[]{cue.ordinal(), x, z, loud});
        }
    }

    /** Whether it is at work, 0..1. */
    float busy(Building b) {
        float[] w = busy.get(b);
        return w == null ? 0f : Math.min(1f, w[0] / 2f);
    }

    // ------------------------------------------------------------ in the open

    /** Axes, adzes, hammers and picks, as they are seen to land. */
    void watch(List<float[]> heard, float wet) {
        for (float[] h : heard) {
            if (h.length < 5) {
                continue;
            }
            int cue = (int) h[0];
            float x = h[1] + 0.6f * (float) Math.sin(h[4]), z = h[2] + 0.6f * (float) Math.cos(h[4]), y = land.heightAt(x, z);
            if (cue == Sfx.Cue.CHOP.ordinal()) {
                throwOff(x, y + 0.55f, z, 4, 0, h[4]);
            } else if (cue == Sfx.Cue.ADZE.ordinal() || cue == Sfx.Cue.HAMMER.ordinal()) {
                throwOff(x, y + 0.5f, z, 2, 0, h[4]);
            } else if (cue == Sfx.Cue.ANVIL.ordinal()) {
                throwOff(x, y + 0.35f, z, 3, 1, h[4]);
                if (wet < 0.5f) {
                    puff(x, y + 0.3f, z, 0.66f, 0.9f, 0.8f);
                }
            } else if (cue == Sfx.Cue.HOE.ordinal() && wet < 0.3f && rng.nextInt(2) == 0) {
                puff(x, y + 0.08f, z, 0.50f, 0.1f, 0.6f);
            }
        }
    }

    /** Straw from a scythe, earth off a hoe, seed out of a hand, dust from under a saw, and a float on the water. */
    void work(List<float[]> worked, Ripples water, float wet) {
        for (float[] w : worked) {
            float sin = (float) Math.sin(w[3]), cos = (float) Math.cos(w[3]), x = w[1] + 0.75f * sin, z = w[2] + 0.75f * cos, y = land.heightAt(x, z);
            switch ((int) w[0]) {
                case Folk.STRAW -> cast(x, y + 0.25f, z, 7, 3, w[3] + 1.4f, 1.5f, 1.3f, 1.5f);
                case Folk.EARTH -> cast(x, y + 0.08f, z, 4, 4, w[3] + 3.14f, 1.7f, 0.8f, 1.3f);
                case Folk.SEED -> cast(w[1] + 0.45f * sin, y + 1.0f, w[2] + 0.45f * cos, 11, 5, w[3], 1.3f, 1.9f, 0.7f);
                case Folk.DUST -> {
                    puff(w[1] + 0.62f * sin, y + 0.45f, w[2] + 0.62f * cos, 0.86f, 0.1f, 0.5f);
                    cast(w[1] + 0.62f * sin, y + 0.55f, w[2] + 0.62f * cos, 2, 5, w[3] + 1.57f, 6.2f, 0.4f, 0.3f);
                }
                case Folk.CAST -> {
                    if (rng.nextInt(3) == 0) {
                        water.splash(w[1] + 2.1f * sin, w[2] + 2.1f * cos, 0.35f);
                    }
                }
                default -> {
                }
            }
        }
    }

    /** @param wide over what part of a round they are spread, {@code out} and {@code up} how hard they are thrown */
    private void cast(float x, float y, float z, int n, int what, float way, float wide, float out, float up) {
        for (int k = 0; k < n && chips.size() < CHIPS; k++) {
            float a = way + wide * (rng.nextFloat() - 0.5f), v = out * (0.55f + 0.9f * rng.nextFloat());
            chips.add(new float[]{x, y, z, v * (float) Math.sin(a), up * (0.5f + rng.nextFloat()), v * (float) Math.cos(a), 0f, 6.28f * rng.nextFloat(), what});
        }
    }

    private static Mesh chip(int what) {
        Carpentry c = new Carpentry();
        switch (what) {
            case 0 -> c.beam(0f, 0.012f, 0f, new float[]{0.075f, 0.01f, 0f}, new float[]{0f, 0.012f, 0f}, new float[]{0f, 0f, 0.034f}, 0.4f, Carpentry.dye(0xE2C692, 1.1f));
            case 3 -> c.beam(0f, 0.010f, 0f, new float[]{0.12f, 0.018f, 0f}, new float[]{0f, 0.009f, 0f}, new float[]{0f, 0f, 0.011f}, 0.4f, Carpentry.dye(0xF0D080, 1.15f));
            case 4 -> c.crag(0f, 0.02f, 0f, 1f, 0f, 0.05f, 0.035f, 0.045f, 0.4f, Carpentry.dye(0x7A5C40, 1f), false);
            case 5 -> c.beam(0f, 0.012f, 0f, new float[]{0.022f, 0f, 0f}, new float[]{0f, 0.014f, 0f}, new float[]{0f, 0f, 0.016f}, 0.4f, Carpentry.dye(0xF0D690, 1.2f));
            default -> c.crag(0f, 0.02f, 0f, 1f, 0f, 0.05f, 0.035f, 0.04f, 0.4f, Carpentry.dye(0xB4B0A6, 1f), false);
        }
        return c.mesh();
    }

    void throwOff(float x, float y, float z, int n, int what, float from) {
        for (int k = 0; k < n && chips.size() < CHIPS; k++) {
            // Back past whoever strikes, and to both sides of him.
            float a = from + 3.1416f + 2.6f * (rng.nextFloat() - 0.5f), out = 0.6f + 1.5f * rng.nextFloat();
            chips.add(new float[]{x, y, z, out * (float) Math.sin(a), 1.2f + 1.9f * rng.nextFloat(), out * (float) Math.cos(a), 0f, 6.28f * rng.nextFloat(), what});
        }
    }

    void puff(float x, float y, float z, float grey, float stony, float size) {
        if (puffs.size() < PUFFS) {
            puffs.add(new float[]{x, y, z, 0f, rng.nextFloat(), grey, stony, size});
        }
    }

    // ------------------------------------------------------------ in the shops

    /**
     * A workshop that is at work. (sin, cos) is how it is turned, {@code size} its measure.
     *
     * @param lived seconds of the world since the last picture
     */
    void shop(Building b, float x, float y, float z, float size, float sin, float cos, float lived, boolean near) {
        float[] w = busy.get(b);
        if (w == null) {
            return;
        }
        w[0] -= lived;
        float was = w[1];
        w[1] += lived;
        if (w[0] <= 0f) {
            busy.remove(b);
            return;
        }
        switch (b.type) {
            case FORGE -> {
                // Six blows on the iron, and then it goes back into the fire.
                float turn = w[1] % 7f;
                float[] at = place((float) Workshops.ANVIL[0], (float) Workshops.ANVIL[1], (float) Workshops.ANVIL[2], x, y, z, size, sin, cos);
                if (turn < 4.2f) {
                    if (Math.floor(w[1] / 0.7f) != Math.floor(was / 0.7f)) {
                        struck.add(new float[]{Sfx.Cue.ANVIL.ordinal(), at[0], at[2], 1f});
                        for (int k = 0; near && k < 7 && chips.size() < CHIPS; k++) {
                            float a = 6.28f * rng.nextFloat(), out = 0.8f + 1.9f * rng.nextFloat();
                            chips.add(new float[]{at[0], at[1], at[2], out * (float) Math.sin(a), 0.8f + 2.2f * rng.nextFloat(), out * (float) Math.cos(a), 0f, 0f, 2});
                        }
                    }
                } else if (Math.floor(w[1] / 1.4f) != Math.floor(was / 1.4f)) {
                    struck.add(new float[]{(turn > 6f ? Sfx.Cue.HISS : Sfx.Cue.BELLOWS).ordinal(), at[0], at[2], turn > 6f ? 0.5f : 1f});
                }
                if (near) {
                    float[] f = place((float) Workshops.FORGE[0], (float) Workshops.FORGE[1], (float) Workshops.FORGE[2], x, y, z, size, sin, cos);
                    flames.embers(f[0], f[1] + 0.1f, f[2], 9, 0.18f, 1.3f, 0.37f, w[1]);
                }
            }
            case MILL -> {
                if (Math.floor(w[1] / 1.1f) != Math.floor(was / 1.1f)) {
                    struck.add(new float[]{Sfx.Cue.MILL.ordinal(), x, z, 1f});
                }
                if (near && Math.floor(w[1] / 0.28f) != Math.floor(was / 0.28f)) {
                    // Flour out of the door and through every crack.
                    float[] at = place(2.2f * (rng.nextFloat() - 0.5f), 1.0f + 1.3f * rng.nextFloat(), 1.35f + 0.6f * rng.nextFloat(), x, y, z, size, sin, cos);
                    puff(at[0], at[1], at[2], 0.97f, 1f, 1.8f);
                }
            }
            case BAKERY -> {
                if (Math.floor(w[1] / 2.6f) != Math.floor(was / 2.6f)) {
                    struck.add(new float[]{(Math.floor(w[1] / 2.6f) % 2 == 0 ? Sfx.Cue.SACK : Sfx.Cue.EMBERS).ordinal(), x, z, 1f});
                }
                if (near && Math.floor(w[1] / 0.8f) != Math.floor(was / 0.8f)) {
                    float[] at = place(0.1f + 0.5f * (rng.nextFloat() - 0.5f), 1.9f, 1.5f, x, y, z, size, sin, cos);
                    puff(at[0], at[1], at[2], 0.97f, 1f, 1.3f);
                }
            }
            case WORKSHOP -> {
                if (Math.floor(w[1] / 1.05f) != Math.floor(was / 1.05f)) {
                    struck.add(new float[]{Sfx.Cue.LOOM.ordinal(), x, z, 1f});
                }
            }
            default -> {
            }
        }
    }

    private static float[] place(float lx, float ly, float lz, float x, float y, float z, float size, float sin, float cos) {
        return new float[]{x + (lx * cos + lz * sin) * size, y + ly * size, z + (lz * cos - lx * sin) * size};
    }

    // ---------------------------------------------------------------- what is put by

    /** From how much on there is one step more to be seen of a thing. */
    private static int steps(int n, int... from) {
        int k = 0;
        while (k < from.length && n >= from[k]) {
            k++;
        }
        return k;
    }

    /** What lies before the granary: sacks by its corner, a pile of wood in front of them, and stone at the side. */
    void stores(int food, int wood, int stone, float x, float y, float z, float size, double turned) {
        int w = steps(wood, 5, 15, 35, 60, 90), f = steps(food, 5, 20, 50, 100, 170, 250), s = steps(stone, 5, 20, 45, 75);
        if (w > 0) {
            put(100 + w, c -> {
                woodpile(c, w, 0f);
                c.turn(0, 0f, 0f, Math.PI / 2);
                c.shift(0, 1.60f, 0f, 3.12f);
            }, x, y, z, size, turned);
        }
        if (f > 0) {
            put(200 + f, c -> Workshops.sacks(c, new int[]{0, 1, 3, 4, 6, 8, 10}[f]), x, y, z, size, turned);
        }
        if (s > 0) {
            put(300 + s, c -> stones(c, s, 2.95f, 2.05f), x, y, z, size, turned);
        }
    }

    private interface Maker {
        void make(Carpentry c);
    }

    private void put(int key, Maker m, float x, float y, float z, float size, double turned) {
        crowd.add(mesh(key, m), x, y, z, size, turned, 1f, 1f, 1f);
    }

    private Mesh mesh(int key, Maker m) {
        return made.computeIfAbsent(key, k -> {
            Carpentry c = new Carpentry();
            m.make(c);
            return c.mesh();
        });
    }

    /** Split logs in rows between two stakes, their cut ends outward. */
    private static void woodpile(Carpentry c, int rows, float x) {
        int n = 9;
        float r = 0.105f, long1 = 0.42f;
        for (int e = -1; e <= 1; e += 2) {
            c.log(x, -0.1f, e * (n * r + 0.10f), x, 0.35f + rows * 0.19f, e * (n * r + 0.13f), 0.045f, 0.040f, Carpentry.PILE, 0.4f, Carpentry.dye(0x94836A, 1f), 0f, 0f, -99f);
        }
        for (int row = 0; row < rows; row++) {
            for (int k = 0; k < n - row % 2; k++) {
                float h = Hash.of(k, row, 2501), g = Hash.of(row, k, 2502), z = (k - (n - 1 - row % 2) / 2f) * 2f * r, y = 0.10f + row * 0.18f;
                c.log(x - long1 - 0.06f * h, y, z, x + long1 + 0.06f * g, y + 0.01f * (h - 0.5f), z, r * (0.84f + 0.2f * h), r * (0.80f + 0.2f * g), Carpentry.LOG, h, Carpentry.dye(h < 0.3f ? 0xA88E6C : 0x94805F, 0.85f + 0.3f * g), 0f, 0.01f, 0f);
            }
        }
    }

    private static void stones(Carpentry c, int steps, float x, float z) {
        int n = steps * 5;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, 7f, 2504), a = k * 2.4f, low = k < n * 2 / 3 ? 0f : 0.20f, d = (low > 0f ? 0.12f : 0.15f) * (float) Math.sqrt(low > 0f ? k - n * 2f / 3f + 0.5f : k + 0.5f), r = 0.15f + 0.07f * h;
            c.crag(x + d * (float) Math.cos(a), low + r * 0.45f, z + d * (float) Math.sin(a), (float) Math.cos(h * 9), (float) Math.sin(h * 9), r * 1.2f, r * 0.9f, r, h, Carpentry.dye(h < 0.5f ? 0xB4B0A6 : 0xA09C92, 0.85f + 0.3f * h), false);
        }
    }

    // ---------------------------------------------------------------- showing

    /** @param heard gets the blows that have fallen in the workshops, for whoever plays the sounds */
    void draw(SolidWorld.Sky sky, List<float[]> heard) {
        fall(sky.lived);
        heard.addAll(struck);
        struck.clear();
        float t = sky.lived;
        boolean near = sky.view < 24f;
        for (int i = chips.size() - 1; i >= 0; i--) {
            float[] p = chips.get(i);
            p[6] += t;
            boolean spark = p[8] == 2;
            float lasts = spark ? 0.45f : p[8] == 5 ? 2.6f : p[8] == 4 ? 4f : 11f;
            if (p[6] > lasts) {
                chips.remove(i);
                continue;
            }
            float foot = land.heightAt(p[0], p[2]) + 0.02f;
            if (p[1] > foot || p[4] > 0f) {
                p[0] += p[3] * t;
                p[1] = Math.max(foot, p[1] + p[4] * t);
                p[2] += p[5] * t;
                p[4] -= 7.5f * t;
                p[7] += 7f * t;
            }
            if (!near) {
                continue;
            }
            if (spark) {
                flames.spark(p[0], p[1], p[2], p[3], p[4], p[5], 0.018f, 1f - p[6] / 0.45f);
            } else {
                way.fromAngleNormalAxis(p[7], Vector3f.UNIT_Y);
                crowd.add(made.computeIfAbsent((int) p[8], Craft::chip), p[0], p[1], p[2], 0.9f * Math.min(1f, (lasts - p[6]) / Math.min(2f, 0.4f * lasts)), way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 0.5f, 1f, 1f);
            }
        }
        for (int i = puffs.size() - 1; i >= 0; i--) {
            float[] p = puffs.get(i);
            p[3] += t / 1.9f;
            if (p[3] >= 1f) {
                puffs.remove(i);
            } else if (near) {
                smoke.dust(p[0], p[1] + 0.30f * p[3], p[2], p[7] * (0.16f + 0.38f * p[3]), p[4], 0.3f + 0.5f * p[3], p[5], p[6], 0.48f * (1f - p[3]) * Math.min(1f, p[3] * 7f));
            }
        }
    }
}
