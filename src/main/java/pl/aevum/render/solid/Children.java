package pl.aevum.render.solid;

import com.jme3.math.ColorRGBA;
import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import pl.aevum.audio.Sfx;
import pl.aevum.render.solid.bake.Figure;
import pl.aevum.sim.Building;
import pl.aevum.sim.Tribe;

/**
 * The children of a village at their games: tag, a ring, knucklebones, and
 * snowballs in winter. At dusk and in bad weather they run home.
 *
 * Like the hens they belong to the houses and not to the simulation: nobody
 * counts or feeds them, nothing befalls them, and they are not saved.
 */
final class Children {

    private static final int TAG = 0, RING = 1, BONES = 2, SNOW = 3, BALL = 4, WATCH = 5, HOME = 6;
    private static final float RUNS = 1.9f;

    private static final class Child {
        float doorX, doorZ, x, z, tx, tz, wait, ticks;
        double heading;
        boolean girl, in = true;
        int coat;
    }

    private static final class Band {
        int village;
        float x, z, x0, z0;
        int game = HOME, turn;
        float left, laugh = 4f, age;
        final List<Child> all = new ArrayList<>();
    }

    private final SolidWorld.Land land;
    private final Folk folk;
    private final Yard yard;
    private final Manners manners;
    private final Crowd still;
    private final Random rng = new Random(311L);
    private final List<Band> bands = new ArrayList<>();
    /** Snowballs on their way: {x, y, z, vx, vy, vz}. */
    private final List<float[]> thrown = new ArrayList<>();
    private Mesh snowball;
    private long known;

    Children(SolidWorld.Land land, Folk folk, Yard yard, Manners manners, Crowd still) {
        this.land = land;
        this.folk = folk;
        this.yard = yard;
        this.manners = manners;
        this.still = still;
    }

    void clear() {
        bands.clear();
        thrown.clear();
        known = 0;
    }

    private void settle(List<Tribe> living, List<Building> buildings) {
        long now = 7;
        for (Building b : buildings) {
            if (b.type == Building.Type.HUT) {
                now = now * 31 + b.x * 517L + b.y * 7L + (b.progress >= 1.0 && b.abandonedAt < 0 ? 1 : 0);
            }
        }
        for (Tribe t : living) {
            now = now * 31 + t.id;
        }
        if (now == known) {
            return;
        }
        known = now;
        bands.removeIf(b -> living.stream().noneMatch(t -> t.id == b.village));
        for (Tribe t : living) {
            List<Building> huts = new ArrayList<>();
            for (Building b : buildings) {
                if (b.type == Building.Type.HUT && b.progress >= 1.0 && b.abandonedAt < 0 && Math.hypot(b.x - t.homeX, b.y - t.homeY) < 16) {
                    huts.add(b);
                }
            }
            Band band = null;
            for (Band b : bands) {
                band = b.village == t.id ? b : band;
            }
            int n = huts.size() < 2 ? 0 : Math.min(5, 2 + huts.size() / 4);
            if (band == null) {
                band = new Band();
                band.village = t.id;
                bands.add(band);
            }
            while (band.all.size() > n) {
                band.all.remove(band.all.size() - 1);
            }
            for (int k = 0; k < n; k++) {
                Building home = huts.get(k * huts.size() / n);
                Child c = k < band.all.size() ? band.all.get(k) : null;
                if (c == null) {
                    c = new Child();
                    band.all.add(c);
                    float h = Hash.of(t.id, k, 2901);
                    c.girl = h < 0.5f;
                    c.coat = (int) (h * 97f);
                    c.in = true;
                }
                c.doorX = home.x + 0.5f;
                c.doorZ = home.y + 0.5f - 1.5f;
            }
            band.x = (float) t.homeX;
            band.z = (float) t.homeY;
        }
    }

    void draw(SolidWorld.Sky sky, List<Tribe> living, List<Building> buildings) {
        settle(living, buildings);
        float t = sky.lived;
        fly(t);
        if (sky.view > 40f) {
            return;
        }
        boolean out = sky.night < 0.35f && sky.rain < 0.3f && sky.blizzard < 0.25f;
        for (Band b : bands) {
            if (!b.all.isEmpty() && land.seen(b.x, b.z, 14f)) {
                band(b, t, out, sky);
            }
        }
    }

    /** Whether one of them is there. */
    boolean at(float x, float z) {
        for (Band b : bands) {
            for (Child c : b.all) {
                if (!c.in && Math.hypot(c.x - x, c.z - z) < 0.7) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- the games

    private void band(Band b, float t, boolean out, SolidWorld.Sky sky) {
        b.left -= t;
        b.age += t;
        b.laugh -= t;
        boolean feast = manners.feastBy(b.x, b.z, 4f) != null;
        float[] guest = out ? manners.guestBy(b.x, b.z, 13f) : null;
        if (!out && b.game != HOME) {
            start(b, HOME, 1f);
        } else if (out && guest != null && b.game != WATCH) {
            start(b, WATCH, 6f);
        } else if (out && b.left <= 0f) {
            boolean snow = sky.snow > 0.5f;
            int next = feast ? RING : snow ? rng.nextInt(3) == 0 ? BALL : SNOW : rng.nextInt(5);
            next = next > BONES && !snow ? TAG : next == RING && b.all.size() < 3 ? TAG : next;
            if (place(b, next == TAG || next == SNOW ? 1.2f : 0.8f)) {
                start(b, next, 18f + 14f * rng.nextFloat());
            } else {
                b.left = 3f;
            }
        }
        b.turn = b.all.isEmpty() ? 0 : b.turn % b.all.size();
        for (int k = 0; k < b.all.size(); k++) {
            Child c = b.all.get(k);
            if (c.in && b.game == HOME) {
                continue;
            }
            if (c.in) {
                c.in = false;
                c.x = c.doorX;
                c.z = c.doorZ;
            }
            play(b, c, k, t, guest);
        }
        if (b.laugh <= 0f && (b.game == TAG || b.game == RING || b.game == SNOW) && b.age > 3f) {
            b.laugh = 7f + 12f * rng.nextFloat();
            Child c = b.all.get(rng.nextInt(b.all.size()));
            folk.heard.add(new float[]{Sfx.Cue.LAUGH.ordinal(), c.x, c.z, 0.7f});
        }
    }

    private void start(Band b, int game, float seconds) {
        b.game = game;
        b.left = seconds;
        b.age = 0f;
        for (Child c : b.all) {
            c.wait = 0f;
            c.ticks = 20f * rng.nextFloat();
            c.tx = Float.NaN;
        }
    }

    /** Room to play in, not far from the middle of the village. */
    private boolean place(Band b, float room) {
        for (int k = 0; k < 14; k++) {
            double a = rng.nextFloat() * Math.PI * 2;
            float d = 2.8f + 6f * rng.nextFloat(), x = b.x + d * (float) Math.cos(a), z = b.z + d * (float) Math.sin(a);
            if (yard.free(x, z, room) && land.heightAt(x, z) > 0.12f) {
                b.x0 = x;
                b.z0 = z;
                return true;
            }
        }
        return false;
    }

    private void play(Band b, Child c, int k, float t, float[] guest) {
        int n = b.all.size();
        double round = 6.2832 * k / n;
        switch (b.game) {
            case HOME -> {
                if (!run(c, c.doorX, c.doorZ, RUNS, t)) {
                    c.in = true;
                    return;
                }
                show(c, true);
            }
            case TAG -> {
                Child it = b.all.get(b.turn);
                if (c == it) {
                    if (Float.isNaN(c.tx) || !run(c, c.tx, c.tz, RUNS, t)) {
                        aim(b, c, 3.4f);
                    }
                    show(c, true);
                    return;
                }
                float d = (float) Math.hypot(it.x - c.x, it.z - c.z);
                if (c.wait > 0f) {
                    // Out of breath.
                    c.wait -= t;
                    look(c, it.x, it.z);
                    act(c, Figure.Anim.IDLE, 3f, t);
                    return;
                }
                if (d < 0.5f) {
                    // Caught: now he is it, and the other stands and gets his breath.
                    b.turn = k;
                    it.wait = 1.4f;
                    c.tx = Float.NaN;
                } else if (d > 4.5f || rng.nextFloat() > 0.06f * t) {
                    run(c, it.x + 0.35f * (float) Math.cos(round), it.z + 0.35f * (float) Math.sin(round), RUNS * (0.86f + 0.05f * k), t);
                } else {
                    c.wait = 1.2f;
                }
                show(c, true);
            }
            case RING -> {
                float[] feast = manners.feastBy(b.x, b.z, 4f);
                // Round the one place or, when there is a feast, round the fire.
                double a = round + b.age * 0.55;
                float r = 0.34f + 0.105f * n, x = b.x0 + r * (float) Math.cos(a), z = b.z0 + r * (float) Math.sin(a);
                if (b.age < 4f && run(c, x, z, RUNS, t)) {
                    show(c, true);
                    return;
                }
                c.x = x;
                c.z = z;
                look(c, b.x0, b.z0);
                act(c, Figure.Anim.RING, feast != null ? 8f : 6.5f, t);
            }
            case BONES -> {
                float x = b.x0 + 0.55f * (float) Math.cos(round), z = b.z0 + 0.55f * (float) Math.sin(round);
                if (run(c, x, z, RUNS, t)) {
                    show(c, true);
                    return;
                }
                look(c, b.x0, b.z0);
                act(c, Figure.Anim.SQUAT, 4.5f, t);
            }
            case SNOW -> {
                float side = k % 2 == 0 ? 1f : -1f, x = b.x0 + 1.5f * side, z = b.z0 + 0.75f * (k / 2) - 0.4f;
                if (run(c, x, z, RUNS, t)) {
                    show(c, true);
                    return;
                }
                Child at = b.all.get(k % 2 == 0 ? Math.min(n - 1, k + 1) : k - 1);
                look(c, at.x, at.z);
                float was = c.ticks % 24f;
                act(c, Figure.Anim.THROW, 8f, t);
                if (was < 17f && c.ticks % 24f >= 17f && at != c) {
                    toss(c, at);
                }
            }
            case BALL -> {
                if (k > 0) {
                    // One rolls it, and the others come along.
                    Child lead = b.all.get(0);
                    boolean far = Math.hypot(lead.x - c.x, lead.z - c.z) > 0.9 + 0.3 * k;
                    if (far) {
                        run(c, lead.x, lead.z, RUNS * 0.7f, t);
                        show(c, false);
                    } else {
                        look(c, lead.x, lead.z);
                        act(c, k % 2 == 0 ? Figure.Anim.CLAP : Figure.Anim.WAVE, 7f, t);
                    }
                    return;
                }
                if (Float.isNaN(c.tx) || !run(c, c.tx, c.tz, 0.55f, t)) {
                    aim(b, c, 3f);
                }
                folk.child(c, c.girl, c.coat, Figure.Anim.PUSH, c.x, c.z, c.heading, -1f);
                float big = Math.min(0.42f, 0.12f + 0.014f * b.age), ahead = 0.30f + big;
                float bx = c.x + ahead * (float) Math.cos(c.heading), bz = c.z + ahead * (float) Math.sin(c.heading);
                still.add(snowball(), bx, land.heightAt(bx, bz) + big * 0.85f, bz, big, b.age * 1.3f, 1f, 1f, 1f);
            }
            default -> {
                // Somebody comes! They run to meet him, and stay a little way off.
                if (guest == null) {
                    b.left = 0f;
                    act(c, Figure.Anim.IDLE, 3f, t);
                    return;
                }
                float dx = b.x - guest[0], dz = b.z - guest[1], d = Math.max(0.5f, (float) Math.hypot(dx, dz));
                float x = guest[0] + dx / d * 2.1f + 0.7f * (float) Math.cos(round), z = guest[1] + dz / d * 2.1f + 0.7f * (float) Math.sin(round);
                if (Math.hypot(x - c.x, z - c.z) > (c.wait > 0f ? 1.3 : 0.2) && run(c, x, z, RUNS, t)) {
                    c.wait = 0f;
                    show(c, true);
                    return;
                }
                c.wait = 1f;
                look(c, guest[0], guest[1]);
                act(c, k % 3 == 2 ? Figure.Anim.CLAP : Figure.Anim.WAVE, 7f, t);
            }
        }
    }

    private void aim(Band b, Child c, float reach) {
        for (int k = 0; k < 8; k++) {
            double a = rng.nextFloat() * Math.PI * 2;
            float d = reach * (0.4f + 0.6f * rng.nextFloat()), x = b.x0 + d * (float) Math.cos(a), z = b.z0 + d * (float) Math.sin(a);
            if (yard.free(x, z, 0.3f)) {
                c.tx = x;
                c.tz = z;
                return;
            }
        }
        c.tx = b.x0;
        c.tz = b.z0;
    }

    /** One step nearer, round whatever stands in the way. @return whether there is still some way to go */
    private boolean run(Child c, float x, float z, float pace, float t) {
        float dx = x - c.x, dz = z - c.z, d = (float) Math.sqrt(dx * dx + dz * dz), step = pace * t;
        if (d <= Math.max(0.06f, step)) {
            c.x = x;
            c.z = z;
            return false;
        }
        double way = Math.atan2(dz, dx);
        if (d > 1.2f && yard.free(c.x, c.z, 0.05f)) {
            for (int k = 0; k < 7; k++) {
                double a = way + (k + 1) / 2 * 0.5 * (k % 2 == 0 ? -1 : 1);
                if (yard.free(c.x + 0.6f * (float) Math.cos(a), c.z + 0.6f * (float) Math.sin(a), 0.05f)) {
                    way = a;
                    break;
                }
            }
        }
        c.x += step * (float) Math.cos(way);
        c.z += step * (float) Math.sin(way);
        c.heading = way;
        return true;
    }

    private static void look(Child c, float x, float z) {
        c.heading = Math.atan2(z - c.z, x - c.x);
    }

    private void show(Child c, boolean runs) {
        folk.child(c, c.girl, c.coat, runs ? Figure.Anim.RUN : Figure.Anim.WALK, c.x, c.z, c.heading, -1f);
    }

    private void act(Child c, Figure.Anim anim, float pace, float t) {
        c.ticks += pace * t;
        folk.child(c, c.girl, c.coat, anim, c.x, c.z, c.heading, c.ticks);
    }

    // ------------------------------------------------------------------- snow

    private void toss(Child from, Child to) {
        float y = land.heightAt(from.x, from.z) + 0.75f, dx = to.x - from.x + 0.4f * (rng.nextFloat() - 0.5f), dz = to.z - from.z + 0.4f * (rng.nextFloat() - 0.5f), s = 0.55f;
        thrown.add(new float[]{from.x, y, from.z, dx / s, (land.heightAt(to.x, to.z) + 0.45f - y) / s + 0.5f * 7f * s, dz / s});
    }

    private void fly(float t) {
        for (int i = thrown.size() - 1; i >= 0; i--) {
            float[] b = thrown.get(i);
            b[0] += b[3] * t;
            b[1] += b[4] * t;
            b[2] += b[5] * t;
            b[4] -= 7f * t;
            if (b[1] < land.heightAt(b[0], b[2]) + 0.3f && b[4] < 0f) {
                thrown.remove(i);
                folk.heard.add(new float[]{Sfx.Cue.SNOWBALL.ordinal(), b[0], b[2], 0.6f});
                splash.puff(b[0], b[1], b[2]);
            } else {
                still.add(snowball(), b[0], b[1], b[2], 0.06f, 0f, 1f, 1f, 1f);
            }
        }
    }

    /** What a snowball leaves. */
    interface Splash {
        void puff(float x, float y, float z);
    }

    Splash splash = (x, y, z) -> {
    };

    private Mesh snowball() {
        if (snowball == null) {
            Carpentry c = new Carpentry();
            float[] r = new float[11], up = new float[11];
            for (int k = 0; k < 11; k++) {
                r[k] = (float) Math.max(0.02, Math.sin(Math.PI * k / 10));
                up[k] = -(float) Math.cos(Math.PI * k / 10);
            }
            c.turned(0f, 0f, 0f, r, up, 14, Carpentry.CAP + 0.4f, Carpentry.dye(0xF2F6FC, 1f), 0.04f);
            snowball = c.mesh();
        }
        return snowball;
    }
}
