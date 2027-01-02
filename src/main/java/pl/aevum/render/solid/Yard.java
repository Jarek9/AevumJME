package pl.aevum.render.solid;

import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import pl.aevum.render.solid.bake.Animals;
import pl.aevum.sim.Building;
import pl.aevum.sim.Tribe;

/**
 * What lives about the houses and belongs to nobody in the simulation: hens
 * that scratch before the door and go in at dusk, a dog to each village, and
 * washing hung out on a dry day.
 *
 * Where there are any follows from the houses. Nobody walks round them,
 * nothing eats them, and they are not saved.
 */
final class Yard {

    /** What is heard of it; the first number of each of {@link #voices}. */
    static final int HEN = 0, DOG = 1;
    private static final float DOG_PACE = 1.5f, HEN_PACE = 0.55f;
    private static final int[] FEATHERS = {0xB07848, 0xE8E0D0, 0x5E4A40, 0xC89058};
    private static final int[] CLOTHES = {0xE8E0CC, 0xB8C4CC, 0xC88870, 0xE0D2A8, 0x8CA08C};

    private static final class Hen {
        final float homeX, homeZ;
        final int coat;
        float x, z, way, tx, tz, wait, pecks;
        boolean cock;

        Hen(float x, float z, int coat) {
            homeX = this.x = tx = x;
            homeZ = this.z = tz = z;
            this.coat = coat;
        }
    }

    private static final class Dog {
        final int village, coat;
        float homeX, homeZ, x, z, way, tx, tz, wait, ticks;
        boolean lies;

        Dog(int village, float x, float z, int coat) {
            this.village = village;
            this.x = tx = x;
            this.z = tz = z;
            this.coat = coat;
        }
    }

    private final SolidWorld.Land land;
    private final Folk folk;
    private final Crowd snowed, still, swaying;
    private final Random rng = new Random(77L);
    private final List<Hen> hens = new ArrayList<>();
    private final List<Dog> dogs = new ArrayList<>();
    /** Washing lines: {x, z, turned, which}. */
    private final List<float[]> lines = new ArrayList<>();
    /** Benches before the houses: {x, z, which way one looks who sits there, as the simulation turns}. */
    private final List<float[]> benches = new ArrayList<>();
    private final List<float[]> houses = new ArrayList<>(), voices = new ArrayList<>();
    private final Mesh[] hen = new Mesh[FEATHERS.length * 4], washing = new Mesh[8];
    private Mesh seat;
    /** Whether the hens are. */
    private boolean out;
    private long known;
    private float bark = 6f, cluck = 3f;

    /** @param snowed for what stands out in all weathers, {@code still} for what is alive and has no snow on it */
    Yard(SolidWorld.Land land, Folk folk, Crowd snowed, Crowd still, Crowd swaying) {
        this.snowed = snowed;
        this.land = land;
        this.folk = folk;
        this.still = still;
        this.swaying = swaying;
    }

    /** Who has called out since the last picture: {who, x, z}. */
    List<float[]> voices() {
        return voices;
    }

    private static float own(Building b, int k) {
        return Hash.of(b.shapeSeed & 1023, b.shapeSeed >>> 10 & 1023, 2200 + k);
    }

    // ---------------------------------------------------------- who lives where

    void settle(List<Tribe> living, List<Building> buildings) {
        long now = 17;
        for (Building b : buildings) {
            now = now * 31 + b.x * 517L + b.y * 7L + (b.progress >= 1.0 ? 1 : 0) + (b.abandonedAt >= 0 ? 2 : 0);
        }
        for (Tribe t : living) {
            now = now * 31 + t.id;
        }
        if (now == known) {
            return;
        }
        known = now;
        houses.clear();
        hens.clear();
        lines.clear();
        benches.clear();
        for (Building b : buildings) {
            boolean open = b.type == Building.Type.BONFIRE || b.type == Building.Type.PEN || b.type == Building.Type.WELL;
            houses.add(new float[]{b.x + 0.5f, b.y + 0.5f, open ? 1.3f : 1.9f});
        }
        for (Building b : buildings) {
            if (b.type != Building.Type.HUT || b.progress < 1.0 || b.abandonedAt >= 0) {
                continue;
            }
            float x = b.x + 0.5f, z = b.y + 0.5f, what = own(b, 1);
            if (what >= 0.84f || own(b, 7) < 0.45f) {
                // Along the side wall that one sees, looking out.
                float bx = x - 2.1f, bz = z - 0.35f;
                if (elbow(b, bx, bz, buildings)) {
                    benches.add(new float[]{bx, bz, (float) Math.PI});
                }
            }
            float[] at = what < 0.84f ? spot(x, z, what < 0.48f ? 0.5f : 0.9f, own(b, 2)) : null;
            if (at == null) {
                continue;
            }
            if (what < 0.48f) {
                int n = 3 + (int) (own(b, 3) * 2.99f);
                for (int k = 0; k < n; k++) {
                    Hen h = new Hen(at[0], at[1], k == 0 ? 2 : (int) (own(b, 4 + k) * 3.99f));
                    h.x += own(b, 10 + k) - 0.5f;
                    h.z += own(b, 20 + k) - 0.5f;
                    h.way = own(b, 30 + k) * 6.28f;
                    h.cock = k == 0;
                    h.wait = own(b, 40 + k) * 4f;
                    hens.add(h);
                }
            } else {
                lines.add(new float[]{at[0], at[1], own(b, 5) < 0.5f ? -0.25f : 0.2f, (int) (own(b, 6) * 3.99f)});
            }
        }
        for (Tribe t : living) {
            Dog d = null;
            for (Dog e : dogs) {
                d = e.village == t.id ? e : d;
            }
            if (d == null) {
                float[] at = spot((float) t.homeX, (float) t.homeY, 0.3f, 0.4f);
                if (at == null) {
                    continue;
                }
                d = new Dog(t.id, at[0], at[1], t.id & 3);
                dogs.add(d);
            }
            d.homeX = (float) t.homeX;
            d.homeZ = (float) t.homeY;
        }
        dogs.removeIf(d -> living.stream().noneMatch(t -> t.id == d.village));
    }

    /** What of the yard is there, by the name it goes by on the screen, or null. */
    String what(float x, float z) {
        for (Dog d : dogs) {
            if (Math.hypot(d.x - x, d.z - z) < 0.7) {
                return "dog";
            }
        }
        for (Hen h : hens) {
            if (out && Math.hypot(h.x - x, h.z - z) < 0.5) {
                return "hen";
            }
        }
        for (float[] b : benches) {
            if (Math.abs(b[0] - x) < 0.5f && Math.abs(b[1] - z) < 0.8f) {
                return "bench";
            }
        }
        return null;
    }

    List<float[]> benches() {
        return benches;
    }

    /** Whether there is room for a bench by a house, for all the others. */
    private boolean elbow(Building own, float x, float z, List<Building> buildings) {
        for (Building b : buildings) {
            if (b != own && Math.abs(b.x + 0.5f - x) < 2.1f && Math.abs(b.y + 0.5f - z) < 2.1f) {
                return false;
            }
        }
        return land.heightAt(x, z) > 0.12f;
    }

    private static void bench(Carpentry c) {
        float[] wood = Carpentry.dye(0xA88A62, 1f), dark = Carpentry.dye(0x7E6446, 1f);
        // Along x, its front to +z: half a trunk, flat side up, on four legs.
        c.plank(0f, 0.40f, 0f, 0f, 1f, 1f, 0f, 0.17f, 0.62f, 0.035f, 0f, 0.4f, wood, 0f);
        for (int e = -1; e <= 1; e += 2) {
            for (int f = -1; f <= 1; f += 2) {
                c.log(0.44f * e, 0.38f, 0.08f * f, 0.50f * e, -0.08f, 0.15f * f, 0.035f, 0.028f, Carpentry.PILE, 0.4f, dark, 0f, 0f, -99f);
            }
        }
    }

    /** A free place beside a house or before it, or null. */
    private float[] spot(float x, float z, float room, float own) {
        for (int k = 0; k < 10; k++) {
            // On the side one looks from, if there is room; else farther and farther round.
            double a = Math.PI * 1.25 + (own - 0.5) * 1.6 + (k + 1) / 2 * 0.55 * (k % 2 == 0 ? 1 : -1);
            float d = 2.5f + 0.5f * (k % 3), px = x + (float) Math.cos(a) * d, pz = z + (float) Math.sin(a) * d;
            if (free(px, pz, room) && land.heightAt(px, pz) > 0.15f) {
                return new float[]{px, pz};
            }
        }
        return null;
    }

    boolean free(float x, float z, float room) {
        return !housed(x, z, room) && land.heightAt(x, z) > 0.10f;
    }

    /** Whether a house stands there. */
    boolean housed(float x, float z, float room) {
        for (float[] h : houses) {
            if (Math.abs(h[0] - x) < h[2] + room && Math.abs(h[1] - z) < h[2] - 0.3f + room) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ what they do

    void draw(SolidWorld.Sky sky, float screen, float time) {
        voices.clear();
        if (sky.view > 48f || screen < 9f) {
            return;
        }
        boolean foul = sky.blizzard > 0.3f || sky.rain > 0.35f, cold = sky.snow > 0.4f;
        float t = sky.lived;
        cluck -= t;
        bark -= t;
        out = sky.night < 0.45f && !cold && sky.blizzard < 0.3f;
        if (out) {
            for (Hen h : hens) {
                if (land.seen(h.x, h.z, 1f)) {
                    peck(h, t);
                    int pose = h.wait > 0f && h.pecks % 1.1f < 0.45f ? 1 : 0;
                    still.add(hen(h.coat, pose, h.cock), h.x, land.heightAt(h.x, h.z), h.z, h.cock ? 0.50f : 0.42f, h.way, 0f, 1f, 1f);
                    if (cluck <= 0f && rng.nextInt(4) == 0) {
                        cluck = 5f + 9f * rng.nextFloat();
                        voices.add(new float[]{HEN, h.x, h.z});
                    }
                }
            }
        }
        for (float[] b : benches) {
            if (land.seen(b[0], b[1], 1f)) {
                if (seat == null) {
                    Carpentry c = new Carpentry();
                    bench(c);
                    seat = c.mesh();
                }
                snowed.add(seat, b[0], land.heightAt(b[0], b[1]), b[1], 0.92f, Math.PI / 2 - b[2], 1f, 1f, 1f);
            }
        }
        for (Dog d : dogs) {
            if (land.seen(d.x, d.z, 2f)) {
                roam(d, t, sky.night > 0.55f || foul);
                folk.dog(d.coat, d.wait <= 0f ? Animals.Anim.WALK : d.lies ? Animals.Anim.LIE : Animals.Anim.IDLE, d.ticks, d.x, d.z, d.way);
                if (bark <= 0f && !d.lies) {
                    // Most of all at nightfall, when there is something behind every bush.
                    bark = 11f + 22f * rng.nextFloat() * (sky.night > 0.15f && sky.night < 0.7f ? 0.5f : 1f);
                    voices.add(new float[]{DOG, d.x, d.z});
                }
            }
        }
        if (sky.night < 0.35f && !foul && !cold && sky.hour > 0.28f && sky.hour < 0.80f) {
            for (float[] l : lines) {
                if (land.seen(l[0], l[1], 2f)) {
                    swaying.add(washing((int) l[3], screen < 20f), l[0], land.heightAt(l[0], l[1]), l[1], 0.56f, l[2], 0.2f, 1f, 1f);
                }
            }
        }
    }

    private void peck(Hen h, float t) {
        if (h.wait > 0f) {
            h.wait -= t;
            h.pecks += t;
            if (h.wait <= 0f) {
                float a = rng.nextFloat() * 6.28f, d = 1.25f * rng.nextFloat();
                h.tx = h.homeX + (float) Math.cos(a) * d;
                h.tz = h.homeZ + (float) Math.sin(a) * d;
            }
            return;
        }
        float dx = h.tx - h.x, dz = h.tz - h.z, far = (float) Math.hypot(dx, dz), step = HEN_PACE * t;
        if (far < 0.06f || t > 0f && !free(h.x + dx / far * 0.15f, h.z + dz / far * 0.15f, 0.05f)) {
            h.wait = 1.5f + 4f * rng.nextFloat();
            h.pecks = 0f;
            return;
        }
        h.way = turned(h.way, (float) Math.atan2(dx, dz), 6f * t);
        h.x += dx / far * Math.min(far, step);
        h.z += dz / far * Math.min(far, step);
    }

    private void roam(Dog d, float t, boolean rest) {
        if (d.wait > 0f) {
            d.wait -= t;
            d.ticks += 2.4f * t;
            if (d.lies) {
                // The first four moments are lying awake, over and over.
                d.ticks %= 4f;
            }
            if (d.wait <= 0f) {
                d.ticks = 0f;
                for (int k = 0; k < 8; k++) {
                    double a = rng.nextFloat() * Math.PI * 2;
                    float far = rest ? 2.2f : 3f + 6f * rng.nextFloat();
                    d.tx = d.homeX + (float) Math.cos(a) * far;
                    d.tz = d.homeZ + (float) Math.sin(a) * far;
                    if (free(d.tx, d.tz, 0.2f)) {
                        break;
                    }
                }
            }
            return;
        }
        float dx = d.tx - d.x, dz = d.tz - d.z, far = (float) Math.hypot(dx, dz);
        if (far < 0.12f || far > 40f) {
            if (far > 40f) {
                d.x = d.homeX + 1.8f;
                d.z = d.homeZ;
            }
            settleDown(d, rest);
            return;
        }
        // Round the corner of a house rather than through it.
        float want = (float) Math.atan2(dx, dz);
        for (int k = 0; k < 9; k++) {
            float a = want + (k + 1) / 2 * 0.4f * (k % 2 == 0 ? 1f : -1f);
            if (free(d.x + (float) Math.sin(a) * 0.5f, d.z + (float) Math.cos(a) * 0.5f, 0.1f)) {
                want = a;
                break;
            }
            if (k == 8) {
                settleDown(d, rest);
                // Somehow in the midst of it: out again by the way it came.
                d.x += (d.homeX + 1.8f - d.x) * Math.min(1f, t);
                d.z += (d.homeZ - d.z) * Math.min(1f, t);
                return;
            }
        }
        d.way = turned(d.way, want, 5f * t);
        float step = Math.min(far, DOG_PACE * t);
        d.x += (float) Math.sin(want) * step;
        d.z += (float) Math.cos(want) * step;
        d.ticks += step * 9f;
    }

    private void settleDown(Dog d, boolean rest) {
        d.lies = rest || rng.nextFloat() < 0.4f;
        d.wait = (rest ? 20f : 3f) + 9f * rng.nextFloat();
        d.ticks = 0f;
    }

    private static float turned(float from, float to, float most) {
        float d = (float) Math.IEEEremainder(to - from, Math.PI * 2);
        return from + Math.max(-most, Math.min(most, d));
    }

    // -------------------------------------------------------------- the making

    /** A hen stands a little over half a unit high, looking toward +z; stooping, its beak is on the ground. */
    private Mesh hen(int coat, int pose, boolean cock) {
        int key = (coat * 2 + pose) * 2 + (cock ? 1 : 0);
        if (hen[key] == null) {
            Carpentry c = new Carpentry();
            int rgb = FEATHERS[coat], dark = cock ? 0x2E4A44 : 0x6A5040, red = 0xC8382C, horn = 0xD8A850;
            Wayside.ball(c, 0f, 0.36f, 0f, 0.19f, rgb);
            Wayside.ball(c, 0f, 0.35f, 0.12f, 0.15f, rgb);
            float[] coatOf = Carpentry.dye(rgb, 0.94f), tail = Carpentry.dye(dark, 1f);
            // The tail stands up behind, a cock's in a sickle.
            c.log(0f, 0.40f, -0.12f, 0f, cock ? 0.68f : 0.56f, -0.30f, 0.11f, 0.05f, Carpentry.CAP, 0.4f, tail, 0f, 0f, 0f);
            if (cock) {
                c.log(0f, 0.66f, -0.29f, 0f, 0.50f, -0.45f, 0.055f, 0.015f, Carpentry.CAP, 0.4f, tail, 0f, 0f, 0f);
            }
            for (int e = -1; e <= 1; e += 2) {
                c.log(0.15f * e, 0.40f, 0.10f, 0.13f * e, 0.35f, -0.20f, 0.075f, 0.03f, Carpentry.CAP, 0.5f, coatOf, 0f, 0f, 0f);
                c.log(0.07f * e, 0.20f, 0.02f, 0.07f * e, 0f, 0.03f, 0.022f, 0.022f, Carpentry.CAP, 0.5f, Carpentry.dye(horn, 1f), 0f, 0f, 0f);
            }
            float hy = pose == 1 ? 0.13f : 0.64f, hz = pose == 1 ? 0.37f : 0.22f;
            c.log(0f, 0.40f, 0.16f, 0f, hy, hz, 0.10f, 0.06f, Carpentry.CAP, 0.4f, Carpentry.dye(cock ? 0xC88838 : rgb, 1f), 0f, 0f, 0f);
            Wayside.ball(c, 0f, hy, hz, 0.075f, cock ? 0xC88838 : rgb);
            Wayside.ball(c, 0f, hy + 0.085f, hz + 0.01f, cock ? 0.05f : 0.03f, red);
            c.log(0f, hy - 0.01f, hz + 0.06f, 0f, hy - (pose == 1 ? 0.08f : 0.03f), hz + 0.14f, 0.026f, 0.006f, Carpentry.CAP, 0.4f, Carpentry.dye(horn, 1f), 0f, 0f, 0f);
            hen[key] = c.mesh();
        }
        return hen[key];
    }

    /** Two posts, a line that sags between them along x, and what hangs on it. */
    private Mesh washing(int which, boolean plain) {
        int key = which * 2 + (plain ? 1 : 0);
        if (washing[key] == null) {
            Carpentry c = new Carpentry();
            c.plain = plain;
            float half = 1.75f, high = 1.95f;
            for (int e = -1; e <= 1; e += 2) {
                c.log(half * e, -0.2f, 0f, half * e * 1.02f, high + 0.12f, 0f, 0.06f, 0.045f, Carpentry.PILE, 0.4f, Carpentry.dye(0x9A8668, 1f), 0f, 0.01f, -99f);
                c.log(half * e * 1.02f, high * 0.8f, 0f, half * e * 1.28f, -0.05f, 0f, 0.03f, 0.03f, Carpentry.PILE, 0.6f, Carpentry.dye(0x9A8668, 0.9f), 0f, 0f, -99f);
            }
            int parts = 8;
            for (int k = 0; k < parts; k++) {
                float a = -half + 2f * half * k / parts, b = -half + 2f * half * (k + 1) / parts;
                c.log(a, high - sag(a / half), 0f, b, high - sag(b / half), 0f, 0.045f, 0.045f, Carpentry.ROPE, 0.3f, Carpentry.dye(0xC4B48E, 1f), 0f, 0f, 0f);
            }
            int since = c.corners();
            float x = -half + 0.22f;
            for (int k = 0; x < half - 0.5f; k++) {
                float h = Hash.of(k, which, 2250), g = Hash.of(which, k, 2251), wide = 0.42f + 0.5f * h, drop = 0.55f + 0.65f * g;
                float[] rgb = Carpentry.dye(CLOTHES[(int) (Hash.of(k, which, 2252) * 4.99f)], 1f);
                wide = Math.min(wide, half - 0.18f - x);
                piece(c, x, x + wide, high - sag((x + wide / 2) / half) + 0.02f, drop, h, rgb);
                if (g > 0.6f && wide > 0.6f) {
                    // A shirt: its sleeves hang down beside it.
                    piece(c, x - 0.10f, x + 0.06f, high - 0.10f - sag(x / half), drop * 0.55f, h, rgb);
                    piece(c, x + wide - 0.06f, x + wide + 0.10f, high - 0.10f - sag((x + wide) / half), drop * 0.55f, h, rgb);
                }
                x += wide + 0.10f + 0.10f * g;
            }
            c.hangs(since, high, Fields.BENDS, 0.8f);
            washing[key] = c.mesh();
        }
        return washing[key];
    }

    private static float sag(float t) {
        return 0.16f * (1f - t * t);
    }

    private static void piece(Carpentry c, float x0, float x1, float top, float drop, float own, float[] rgb) {
        int n = 4;
        for (int k = 0; k < n; k++) {
            float a = k / (float) n, b = (k + 1) / (float) n, za = 0.03f * (float) Math.sin(a * 5f + own * 9f), zb = 0.03f * (float) Math.sin(b * 5f + own * 9f);
            c.cloth(new float[][]{{x0, top - drop * a, za, 0f, a}, {x1, top - drop * a, -za, x1 - x0, a}, {x1, top - drop * b, -zb, x1 - x0, b}, {x0, top - drop * b, zb, 0f, b}}, -0.15f, 0.35f, -0.92f, own * 0.98f, rgb);
        }
    }
}
