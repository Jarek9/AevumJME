package pl.aevum.render.solid;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import pl.aevum.audio.Sfx;

/**
 * What a fight or a falling star leaves behind it: sparks off a blade, dust
 * from under the feet, arrows in the turf, what was dropped where men fought,
 * and a hole in the ground with a rim of earth round it.
 *
 * It follows from what is seen and heard of the fighting. The simulation
 * knows nothing of it, and it is not saved.
 */
final class Aftermath {

    private static final int SPARKS = 260, PUFFS = 90, DROPPED = 90, ARROWS = 60;
    /** Seconds of the world for which dropped things lie, arrows stand and a crater can be seen; the last of them they sink away. */
    private static final float LIES = 150f, STANDS = 60f, GAPES = 320f, SINKS = 12f;
    /** Tiles an arrow flies, and how fast. */
    private static final float SHOT = 4.6f, SPEED = 15f;

    private final SolidWorld.Land land;
    private final Ground ground;
    private final Crowd crowd;
    private final Flames flames;
    private final Smoke smoke;
    private final Random rng = new Random(2027L);
    /** {x, y, z, and how fast each way, age, life}. */
    private final List<float[]> sparks = new ArrayList<>();
    /** {x, y, z, age, its own number, how stony or how white}. */
    private final List<float[]> puffs = new ArrayList<>();
    /** {what, x, z, turned, age, tilt}. */
    private final List<float[]> dropped = new ArrayList<>();
    /** {x, z, way, age; flown, as far as it has got}. */
    private final List<float[]> arrows = new ArrayList<>();
    /** {x, z, radius, age, turned}. */
    private final List<float[]> craters = new ArrayList<>();
    private final Mesh[] things = new Mesh[6];
    private final Quaternion way = new Quaternion(), tip = new Quaternion();
    private boolean falling;

    Aftermath(SolidWorld.Land land, Ground ground, Crowd crowd, Flames flames, Smoke smoke) {
        this.land = land;
        this.ground = ground;
        this.crowd = crowd;
        this.flames = flames;
        this.smoke = smoke;
    }

    void clear() {
        sparks.clear();
        puffs.clear();
        dropped.clear();
        arrows.clear();
        craters.clear();
        falling = false;
    }

    /** What has just been struck, as {@link Folk#heard} has it: {cue, x, z, loud, way}. */
    void watch(List<float[]> heard, SolidWorld.Sky sky, float wet) {
        for (float[] h : heard) {
            boolean clash = h[0] == Sfx.Cue.CLASH.ordinal(), shield = h[0] == Sfx.Cue.SHIELD.ordinal();
            if (h.length < 5) {
                continue;
            }
            float ahead = 0.55f, x = h[1] + ahead * (float) Math.sin(h[4]), z = h[2] + ahead * (float) Math.cos(h[4]), y = land.heightAt(x, z);
            if (clash || shield) {
                for (int k = 0; k < (clash ? 9 : 3) && sparks.size() < SPARKS; k++) {
                    double a = rng.nextDouble() * 6.2832;
                    float out = 0.7f + 2.0f * rng.nextFloat();
                    sparks.add(new float[]{x, y + 1.05f + 0.2f * rng.nextFloat(), z, out * (float) Math.cos(a), 0.4f + 2.4f * rng.nextFloat(), out * (float) Math.sin(a), 0f, 0.22f + 0.30f * rng.nextFloat()});
                }
                if (wet < 0.4f && puffs.size() < PUFFS && rng.nextFloat() < 0.7f) {
                    puffs.add(new float[]{h[1] + 0.4f * (rng.nextFloat() - 0.5f), land.heightAt(h[1], h[2]) + 0.12f, h[2] + 0.4f * (rng.nextFloat() - 0.5f), 0f, rng.nextFloat(), sky.snow > 0.3f ? -1f : 0.2f});
                }
                if (rng.nextFloat() < 0.045f && y > 0.1f) {
                    if (dropped.size() >= DROPPED) {
                        dropped.remove(0);
                    }
                    dropped.add(new float[]{rng.nextInt(4), h[1] + 1.6f * (rng.nextFloat() - 0.5f), h[2] + 1.6f * (rng.nextFloat() - 0.5f), 6.28f * rng.nextFloat(), 0f, 0.15f + 0.25f * rng.nextFloat()});
                }
            } else if (h[0] == Sfx.Cue.SHOT.ordinal()) {
                if (arrows.size() >= ARROWS) {
                    arrows.remove(0);
                }
                arrows.add(new float[]{h[1], h[2], h[4] + 0.16f * (rng.nextFloat() - 0.5f), 0f, 0f, SHOT * (0.8f + 0.4f * rng.nextFloat())});
            }
        }
    }

    /** A falling star is seen, as {@link Wonders#star} is told of it. */
    void star(float x, float z, float reach, float t) {
        if (t < 0.25f) {
            falling = true;
        } else if (falling) {
            falling = false;
            float r = Math.max(1.3f, Math.min(3.2f, reach * 0.36f));
            ground.scorch(x, z, reach * 0.95f, 1f);
            if (land.heightAt(x, z) > 0.12f) {
                craters.removeIf(c -> Math.hypot(c[0] - x, c[1] - z) < c[2] + r);
                craters.add(new float[]{x, z, r, 0f, rng.nextFloat() * 6.28f});
            }
        }
    }

    /** @param landed where an arrow comes down it is said here, for whoever plays the sounds */
    void draw(SolidWorld.Sky sky, List<float[]> landed) {
        float t = sky.lived;
        boolean near = sky.view < 42f;
        for (int i = sparks.size() - 1; i >= 0; i--) {
            float[] s = sparks.get(i);
            s[6] += t;
            if (s[6] >= s[7]) {
                sparks.remove(i);
                continue;
            }
            s[0] += s[3] * t;
            s[1] += s[4] * t;
            s[2] += s[5] * t;
            s[4] -= 7f * t;
            if (near) {
                float left = 1f - s[6] / s[7];
                flames.spark(s[0], s[1], s[2], s[3], s[4], s[5], 0.020f + 0.012f * left, left);
            }
        }
        for (int i = puffs.size() - 1; i >= 0; i--) {
            float[] p = puffs.get(i);
            p[3] += t / 1.5f;
            if (p[3] >= 1f) {
                puffs.remove(i);
                continue;
            }
            if (near) {
                float size = 0.22f + 0.50f * p[3], much = 0.42f * (1f - p[3]) * Math.min(1f, p[3] * 7f);
                if (p[5] < 0f) {
                    smoke.wisp(p[0], p[1] + 0.3f * p[3], p[2], size, p[4], 0.3f + 0.5f * p[3], 0.92f, much);
                } else {
                    smoke.dust(p[0], p[1] + 0.35f * p[3], p[2], size, p[4], 0.3f + 0.5f * p[3], 0.62f, p[5], much);
                }
            }
        }
        for (int i = arrows.size() - 1; i >= 0; i--) {
            float[] a = arrows.get(i);
            float dx = (float) Math.sin(a[2]), dz = (float) Math.cos(a[2]);
            boolean flies = a[4] < a[5];
            if (flies) {
                a[4] = Math.min(a[5], a[4] + SPEED * t);
                if (a[4] >= a[5]) {
                    landed.add(new float[]{Sfx.Cue.ARROW_HIT.ordinal(), a[0] + dx * a[5], a[1] + dz * a[5], 0.8f});
                }
            } else {
                a[3] += t;
            }
            float x = a[0] + dx * a[4], z = a[1] + dz * a[4];
            if (a[3] > STANDS || !flies && land.heightAt(x, z) < 0.05f) {
                arrows.remove(i);
                continue;
            }
            if (sky.view < 26f && land.seen(x, z, 1f)) {
                float u = a[4] / a[5], foot = land.heightAt(x, z), y = flies ? foot + 1.15f * (1f - u * u) + 0.3f * u * (1f - u) : foot - 0.10f * Math.max(0f, 1f - (STANDS - a[3]) / SINKS);
                // It drops as it goes, and stands in the turf as it came down.
                way.fromAngleNormalAxis(a[2], Vector3f.UNIT_Y).multLocal(tip.fromAngleNormalAxis(flies ? 0.05f + 0.55f * u : 0.75f, Vector3f.UNIT_X));
                put(4, x, y, z, 0.62f, sky);
            }
        }
        for (int i = dropped.size() - 1; i >= 0; i--) {
            float[] d = dropped.get(i);
            d[4] += t;
            if (d[4] > LIES) {
                dropped.remove(i);
            } else if (sky.view < 34f && land.seen(d[1], d[2], 1f)) {
                float down = 0.22f * Math.max(0f, 1f - (LIES - d[4]) / SINKS);
                way.fromAngleNormalAxis(d[3], Vector3f.UNIT_Y).multLocal(tip.fromAngleNormalAxis(d[0] == 3 ? d[5] : d[5] * 0.4f, Vector3f.UNIT_X));
                put((int) d[0], d[1], land.heightAt(d[1], d[2]) - down, d[2], 0.58f, sky);
            }
        }
        for (int i = craters.size() - 1; i >= 0; i--) {
            float[] c = craters.get(i);
            c[3] += t;
            if (c[3] > GAPES) {
                craters.remove(i);
                continue;
            }
            if (!land.seen(c[0], c[1], c[2] * 2f)) {
                continue;
            }
            float y = land.heightAt(c[0], c[1]), hot = Math.max(0f, 1f - c[3] / 45f), down = 0.5f * c[2] * Math.max(0f, 1f - (GAPES - c[3]) / SINKS);
            way.fromAngleNormalAxis(c[4], Vector3f.UNIT_Y);
            crowd.add(thing(5), c[0], y - down, c[1], c[2], way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 1f, hot, 1f);
            if (hot > 0f) {
                smoke.column(c[0], y + 0.3f, c[1], 0.7f, c[4] / 6.3f, 9, 0.8f * c[2] * 0.5f, 0.55f * hot, 0.45f, 0.4f * hot);
                flames.embers(c[0], y + 0.2f, c[1], (int) (14 * hot), 0.5f * c[2], 1.2f, c[4], c[3]);
            }
        }
    }

    private void put(int what, float x, float y, float z, float size, SolidWorld.Sky sky) {
        crowd.add(thing(what), x, y, z, size, way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 0.6f, 1f, 1f);
    }

    // -------------------------------------------------------------- the making

    private Mesh thing(int what) {
        if (things[what] == null) {
            Carpentry c = new Carpentry();
            float[] ash = Carpentry.dye(0xB09468, 1f), iron = Carpentry.dye(0xA4A8AC, 1f), dark = Carpentry.dye(0x5A4636, 1f);
            switch (what) {
                case 0 -> {
                    // A spear broken in two.
                    c.log(-1.1f, 0.05f, 0f, 0.15f, 0.06f, 0.05f, 0.032f, 0.030f, Carpentry.PILE, 0.4f, ash, 0f, 0f, -99f);
                    c.log(0.35f, 0.05f, 0.28f, 1.05f, 0.05f, 0.55f, 0.030f, 0.028f, Carpentry.PILE, 0.6f, ash, 0f, 0f, -99f);
                    c.log(1.05f, 0.05f, 0.55f, 1.34f, 0.05f, 0.66f, 0.055f, 0.004f, Carpentry.CAP, 0.4f, iron, 0f, 0f, 0f);
                }
                case 1 -> {
                    // A round shield on its back, a board of it split off.
                    c.turned(0f, 0.03f, 0f, new float[]{0.05f, 0.46f, 0.50f, 0.46f, 0.02f}, new float[]{0f, 0f, 0.03f, 0.07f, 0.09f}, 16, Carpentry.PLANK + 0.4f, Carpentry.dye(0x96503C, 1f), 0.02f);
                    c.turned(0f, 0.11f, 0f, new float[]{0.13f, 0.11f, 0.02f}, new float[]{0f, 0.06f, 0.09f}, 10, Carpentry.CAP + 0.4f, iron, 0f);
                    c.beam(0.72f, 0.04f, 0.10f, new float[]{0.20f, 0f, 0.06f}, new float[]{0f, 0.02f, 0f}, new float[]{-0.02f, 0f, 0.07f}, 0.3f, Carpentry.dye(0x96503C, 0.9f));
                }
                case 2 -> {
                    // A helmet that has rolled away.
                    c.turned(0f, 0f, 0f, new float[]{0.20f, 0.22f, 0.20f, 0.12f, 0.02f}, new float[]{0f, 0.04f, 0.16f, 0.27f, 0.32f}, 12, Carpentry.CAP + 0.4f, iron, 0f);
                    c.turned(0f, 0.01f, 0f, new float[]{0.225f, 0.235f, 0.225f}, new float[]{0f, 0.025f, 0.05f}, 12, Carpentry.CAP + 0.4f, dark, 0f);
                }
                case 3 -> {
                    // A sword, its point in the ground.
                    c.beam(0f, 0.42f, 0f, new float[]{0.038f, 0f, 0f}, new float[]{0f, 0.46f, 0f}, new float[]{0f, 0f, 0.010f}, 0.4f, iron);
                    c.beam(0f, 0.90f, 0f, new float[]{0.17f, 0f, 0f}, new float[]{0f, 0.022f, 0f}, new float[]{0f, 0f, 0.025f}, 0.4f, dark);
                    c.log(0f, 0.90f, 0f, 0f, 1.10f, 0f, 0.026f, 0.024f, Carpentry.CAP, 0.4f, dark, 0f, 0f, 0f);
                    Wayside.ball(c, 0f, 1.13f, 0f, 0.045f, 0xA4A8AC);
                }
                case 4 -> {
                    // An arrow along z, its head where it is put.
                    c.log(0f, 0f, -1.15f, 0f, 0f, 0f, 0.018f, 0.018f, Carpentry.CAP, 0.4f, ash, 0f, 0f, 0f);
                    c.log(0f, 0f, -0.02f, 0f, 0f, 0.13f, 0.034f, 0.003f, Carpentry.CAP, 0.4f, iron, 0f, 0f, 0f);
                    float[] grey = Carpentry.dye(0xE4DED0, 1f);
                    for (int k = 0; k < 3; k++) {
                        float a = k * 2.0944f, px = 0.075f * (float) Math.cos(a), py = 0.075f * (float) Math.sin(a);
                        c.cloth(new float[][]{{0f, 0f, -1.12f, 0f, 0f}, {px, py, -1.16f, 1f, 0f}, {px, py, -0.92f, 1f, 1f}, {0f, 0f, -0.84f, 0f, 1f}}, 0.3f, 0.9f, 0f, 0.4f, grey);
                    }
                }
                default -> crater(c);
            }
            things[what] = c.mesh();
        }
        return things[what];
    }

    /** One pace from its middle to its rim: what was thrown out lies round it, and the bottom is black. */
    private static void crater(Carpentry c) {
        float[] burnt = Carpentry.dye(0x2E2824, 1f);
        c.turned(0f, 0.015f, 0f, new float[]{1.02f, 0.80f, 0.55f, 0.30f, 0.01f}, new float[]{0.12f, 0.08f, 0.04f, 0.03f, 0.02f}, 22, Carpentry.SOIL + 0.4f, burnt, 0.06f);
        c.turned(0f, 0.03f, 0f, new float[]{0.34f, 0.20f, 0.01f}, new float[]{0.02f, 0.05f, 0.06f}, 12, Carpentry.COALS + 0.4f, burnt, 0.10f);
        int n = 34;
        for (int k = 0; k < n; k++) {
            // Thrown up in two rings, no heap like the next, and one side higher than the other.
            float h = Hash.of(k, 3f, 2401), g = Hash.of(5f, k, 2404), a = (k + 0.9f * h) * 6.2832f / n * 2f, x = (float) Math.cos(a), z = (float) Math.sin(a), d = (k % 2 == 0 ? 0.96f : 1.20f) + 0.16f * (g - 0.5f);
            float high = (k % 2 == 0 ? 0.15f : 0.07f) * (0.6f + 0.9f * h) * (1f + 0.45f * x);
            c.mound(x * d, -0.03f, z * d, -z + 0.5f * (h - 0.5f), x + 0.5f * (g - 0.5f), 0.14f + 0.16f * g, 0.10f + 0.12f * h, high, h, Carpentry.dye(0x443C36, 0.75f + 0.5f * g), Carpentry.dye(0x443C36, 0.75f + 0.5f * g), 0f);
        }
        for (int k = 0; k < 46; k++) {
            // Clods and stones, the farther out the smaller.
            float h = Hash.of(k, 5f, 2402), g = Hash.of(7f, k, 2403), a = k * 2.4f, d = 0.90f + 1.5f * g * g, r = (0.13f - 0.05f * g) * (0.6f + 0.7f * h);
            c.crag(d * (float) Math.cos(a), r * 0.35f, d * (float) Math.sin(a), (float) Math.cos(h * 9), (float) Math.sin(h * 9), r * 1.2f, r, r, h, Carpentry.dye(k % 3 == 0 ? 0x6E6A64 : 0x443C36, 0.9f + 0.3f * h), false);
        }
    }
}
