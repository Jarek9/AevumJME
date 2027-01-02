package pl.aevum.render.solid;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import pl.aevum.audio.Sfx;
import pl.aevum.npc.Npc;

/**
 * The small wild life of wood and water: a woodpecker at a trunk, a squirrel
 * from one tree to the next, a fox that leaves its trail in the snow, ducks on
 * still water and a heron at its edge.
 *
 * Nobody hunts them, they eat nothing and are in nobody's way. They are there
 * only where one looks, and are not saved.
 */
final class Wilds {

    private static final int FLOCKS = 3;

    private final SolidWorld.Land land;
    private final Aloft aloft;
    private final Folk folk;
    private final Ripples water;
    private final Random rng = new Random(913L);

    /** Trunks in view: {x, y, z, size, its own number, whether it is a fir}. */
    private final List<float[]> trunks = new ArrayList<>();
    private float clock, survey, drum = 5f, quack = 8f;
    /** A bird at a trunk: when its next roll is due, and how long the one it is at has gone on. */
    private float roll = 2f, rolling = 9f;

    /** {from x, y, z, height, to x, y, z, height, how far along, pausing, own}, or null. */
    private float[] squirrel;
    private float idle = 3f;

    /** {x, z, way, want, age}, or null. */
    private float[] fox;
    private float prowl = 12f;

    /** {x, z, way, want, own, how many, whether they are young}. */
    private final List<float[]> near = new ArrayList<>();
    private final List<float[]> ducks = new ArrayList<>();
    /** {x, z, way, next stab, how long ago it flew up or -1, y}, or null. */
    private float[] heron;

    Wilds(SolidWorld.Land land, Aloft aloft, Folk folk, Ripples water) {
        this.land = land;
        this.aloft = aloft;
        this.folk = folk;
        this.water = water;
    }

    void clear() {
        trunks.clear();
        ducks.clear();
        squirrel = null;
        fox = null;
        heron = null;
    }

    void tree(float x, float y, float z, float size, float own, boolean fir) {
        if (size > 0.34f) {
            trunks.add(new float[]{x, y, z, size, own, fir ? 1f : 0f});
        }
    }

    private static boolean near(List<Npc> people, float x, float z, float d) {
        for (Npc n : people) {
            if (!n.dead && Math.abs(n.x - x) < d && Math.abs(n.y - z) < d) {
                return true;
            }
        }
        return false;
    }

    private void hear(Sfx.Cue cue, float x, float z, float loud) {
        folk.heard.add(new float[]{cue.ordinal(), x, z, loud});
    }

    void draw(SolidWorld.Sky sky, List<Npc> people, List<float[]> reeds, float dread) {
        float t = sky.lived;
        clock += t;
        boolean fair = sky.rain < 0.35f && sky.blizzard < 0.2f, day = sky.night < 0.4f;
        if (sky.view < 20f) {
            if (day && fair && dread < 0.5f) {
                woodpecker(t);
            }
            squirrel(t, day && fair && sky.snow < 0.5f, people);
        }
        if (sky.view < 30f) {
            fox(t, sky, people);
        } else {
            fox = null;
        }
        if (sky.view < 34f) {
            survey -= sky.seconds;
            if (survey <= 0f) {
                survey = 1.5f;
                settle(sky, reeds, people, fair && day);
            }
            ducks(t, sky);
            heron(t, sky, people);
        }
        trunks.clear();
    }

    /** What of it is there, by the name it goes by on the screen, or null. */
    String what(float x, float z) {
        if (fox != null && Math.hypot(fox[0] - x, fox[1] - z) < 0.8) {
            return "fox";
        }
        if (heron != null && heron[4] < 0f && Math.hypot(heron[0] - x, heron[1] - z) < 0.8) {
            return "heron";
        }
        for (float[] d : ducks) {
            if (Math.hypot(d[0] - x, d[1] - z) < 1.3) {
                return "duck";
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- the wood

    /** Whether its trunk is to be seen: no other tree stands before it. */
    private boolean open(float[] tree) {
        for (float[] k : trunks) {
            float dx = tree[0] - k[0], dz = tree[2] - k[2], before = (dx + dz) * 0.707f;
            if (before > 0.3f && before < 3.6f && Math.abs(dx - dz) * 0.707f < 1.1f) {
                return false;
            }
        }
        return true;
    }

    private void woodpecker(float t) {
        float[] at = null;
        // One tree or another, for a minute at a time.
        float when = (int) (clock / 60f) * 0.137f;
        for (float[] k : trunks) {
            float h = (k[4] * 7.31f + when) % 1f;
            if (k[5] == 0f && k[3] > 0.45f && h < 0.12f && land.seen(k[0], k[2], 0f) && open(k)) {
                at = k;
                break;
            }
        }
        if (at == null) {
            return;
        }
        roll -= t;
        rolling += t;
        if (roll <= 0f) {
            roll = 5f + 7f * rng.nextFloat();
            rolling = 0f;
            hear(Sfx.Cue.WOODPECKER, at[0], at[2], 1f);
        }
        float knock = rolling < 0.9f ? Math.abs((float) Math.sin(rolling * 50f)) : 0f, r = 0.17f * at[3];
        // It hops up the trunk between two rolls.
        float up = at[3] * (0.95f + 0.15f * (float) Math.sin(Math.floor(clock / 3.1f) * 1.7f));
        aloft.woodpecker(at[0] - 0.707f * r, at[1] + up, at[2] - 0.707f * r, 0.785f, knock);
    }

    private void squirrel(float t, boolean about, List<Npc> people) {
        if (squirrel == null) {
            idle -= t;
            if (idle > 0f || !about || trunks.size() < 2) {
                return;
            }
            idle = 1f;
            float[] a = trunks.get(rng.nextInt(trunks.size()));
            if (!land.seen(a[0], a[2], -1f) || !open(a) || near(people, a[0], a[2], 3f)) {
                return;
            }
            for (float[] b : trunks) {
                float d = (float) Math.hypot(a[0] - b[0], a[2] - b[2]);
                if (d > 1.4f && d < 5.5f) {
                    squirrel = new float[]{a[0], a[1], a[2], a[3], b[0], b[1], b[2], b[3], 0f, 0f, rng.nextFloat()};
                    return;
                }
            }
            return;
        }
        float[] s = squirrel;
        float h0 = s[3] * 1.3f, h1 = s[7] * 1.3f, dx = s[4] - s[0], dz = s[6] - s[2], d = (float) Math.hypot(dx, dz), all = h0 + d + h1;
        if (s[9] > 0f) {
            s[9] -= t;
        } else {
            s[8] += 1.9f * t;
            if (rng.nextFloat() < 0.55f * t) {
                // It stops dead, sits up, and is off again.
                s[9] = 0.5f + 1.3f * rng.nextFloat();
            }
        }
        if (s[8] >= all) {
            squirrel = null;
            idle = 7f + 14f * rng.nextFloat();
            return;
        }
        float way = (float) Math.atan2(dx, dz), ux = dx / d, uz = dz / d, at = s[8];
        boolean sits = s[9] > 0f;
        if (at < h0) {
            // Head down, on the side it will go to.
            float r = 0.16f * s[3];
            aloft.squirrel(s[0] + ux * r, s[1] + h0 - at, s[2] + uz * r, way, -1.5f, false);
        } else if (at < h0 + d) {
            float q = at - h0, x = s[0] + ux * q, z = s[2] + uz * q;
            aloft.squirrel(x, land.heightAt(x, z) + (sits ? 0f : 0.10f * Math.abs((float) Math.sin(q * 7f))), z, way, 0f, sits);
        } else {
            float r = 0.16f * s[7];
            aloft.squirrel(s[4] - ux * r, s[5] + at - h0 - d, s[6] - uz * r, way, 1.5f, false);
        }
    }

    /** At dusk, at night and in the snow a fox goes its round, wide of all men. */
    private void fox(float t, SolidWorld.Sky sky, List<Npc> people) {
        if (fox == null) {
            prowl -= t;
            if (prowl > 0f || sky.night < 0.2f && sky.snow < 0.5f || sky.blizzard > 0.5f) {
                return;
            }
            prowl = 3f;
            double a = rng.nextFloat() * Math.PI * 2;
            float x = sky.x + sky.view * 1.5f * (float) Math.cos(a), z = sky.z + sky.view * 1.5f * (float) Math.sin(a);
            if (land.heightAt(x, z) > 0.1f && !near(people, x, z, 9f) && !land.cleared(x, z)) {
                float to = (float) Math.atan2(sky.x - x, sky.z - z) + 0.9f * (rng.nextFloat() - 0.5f);
                fox = new float[]{x, z, to, to, 0f};
            }
            return;
        }
        float[] f = fox;
        f[4] += t;
        boolean shy = near(people, f[0], f[1], 5f);
        if (shy) {
            for (Npc n : people) {
                if (!n.dead && Math.abs(n.x - f[0]) < 5 && Math.abs(n.y - f[1]) < 5) {
                    f[3] = (float) Math.atan2(f[0] - n.x, f[1] - n.y);
                    break;
                }
            }
        } else if (rng.nextFloat() < 0.5f * t) {
            f[3] += 0.9f * (rng.nextFloat() - 0.5f);
        }
        float ax = f[0] + 1.2f * (float) Math.sin(f[2]), az = f[1] + 1.2f * (float) Math.cos(f[2]);
        if (land.heightAt(ax, az) < 0.08f || land.cleared(ax, az)) {
            f[3] += 2.5f * t;
        }
        f[2] += Math.max(-3f * t, Math.min(3f * t, f[3] - f[2]));
        float pace = (shy ? 3.2f : 1.5f) * t;
        f[0] += pace * (float) Math.sin(f[2]);
        f[1] += pace * (float) Math.cos(f[2]);
        if (f[4] > 50f || Math.hypot(f[0] - sky.x, f[1] - sky.z) > sky.view * 2.4f + 4f) {
            fox = null;
            prowl = 25f + 45f * rng.nextFloat();
            return;
        }
        folk.fox(f[0], f[1], f[2], shy);
    }

    // --------------------------------------------------------------- the water

    /** The land is drawn no lower than the water on it. */
    private boolean wet(float x, float z) {
        return land.heightAt(x, z) < 0.004f;
    }

    private boolean deep(float x, float z, float room) {
        return wet(x, z) && wet(x + room, z) && wet(x - room, z) && wet(x, z + room) && wet(x, z - room);
    }

    private void settle(SolidWorld.Sky sky, List<float[]> reeds, List<Npc> people, boolean fair) {
        boolean open = sky.ice < 0.15f && sky.snow < 0.6f;
        ducks.removeIf(d -> !open || !land.seen(d[0], d[1], 7f));
        if (heron != null && (heron[4] < 0f && !land.seen(heron[0], heron[1], 3f) || heron[4] > 7f)) {
            heron = null;
        }
        if (!open || reeds.isEmpty()) {
            return;
        }
        near.clear();
        for (float[] r : reeds) {
            if (land.seen(r[1], r[3], 1f)) {
                near.add(r);
            }
        }
        for (int k = 0; k < 8 && !near.isEmpty(); k++) {
            float[] r = near.get(rng.nextInt(near.size()));
            double a = rng.nextFloat() * Math.PI * 2;
            float sin = (float) Math.sin(a), cos = (float) Math.cos(a), x = r[1] + 2.2f * sin, z = r[3] + 2.2f * cos;
            if (ducks.size() < FLOCKS && deep(x, z, 0.9f) && ducks.stream().allMatch(d -> Math.hypot(d[0] - x, d[1] - z) > 7)) {
                boolean young = sky.year > 0.3f && sky.year < 1.6f && rng.nextInt(2) == 0;
                ducks.add(new float[]{x, z, (float) a, (float) a, rng.nextFloat(), young ? 5f : 2f + rng.nextInt(3), young ? 1f : 0f});
            }
            if (heron == null && fair && !near(people, r[1], r[3], 6f)) {
                for (float out = 0f; out < 2.2f; out += 0.2f) {
                    float hx = r[1] + out * sin, hz = r[3] + out * cos;
                    if (wet(hx, hz)) {
                        // A step or two from the bank.
                        float far = out + 0.35f;
                        if (wet(r[1] + far * sin, r[3] + far * cos)) {
                            heron = new float[]{r[1] + far * sin, r[3] + far * cos, (float) a, 3f + 5f * rng.nextFloat(), -1f, -0.07f};
                        }
                        break;
                    }
                }
            }
        }
    }

    private void ducks(float t, SolidWorld.Sky sky) {
        quack -= t;
        for (float[] d : ducks) {
            boolean asleep = sky.night > 0.6f;
            float ax = d[0] + 1.3f * (float) Math.sin(d[2]), az = d[1] + 1.3f * (float) Math.cos(d[2]);
            if (!deep(ax, az, 0.5f)) {
                d[3] = d[2] + 1.2f;
            } else if (rng.nextFloat() < 0.35f * t) {
                d[3] = d[2] + 1.6f * (rng.nextFloat() - 0.5f);
            }
            d[2] += Math.max(-0.9f * t, Math.min(0.9f * t, d[3] - d[2]));
            float pace = asleep || !deep(ax, az, 0.3f) ? 0f : 0.26f * t;
            d[0] += pace * (float) Math.sin(d[2]);
            d[1] += pace * (float) Math.cos(d[2]);
            int n = (int) d[5];
            for (int k = 0; k < n; k++) {
                // The young in a row behind her, others side by side as they please.
                float back = d[6] > 0f ? k == 0 ? 0f : 0.30f + 0.24f * k : 0.42f * k, side = (d[6] > 0f ? 0.06f : 0.30f) * (float) Math.sin(k * 2.1f + d[4] * 6f + clock * 0.35f);
                float sin = (float) Math.sin(d[2]), cos = (float) Math.cos(d[2]), x = d[0] - sin * back + cos * side, z = d[1] - cos * back - sin * side;
                if (!wet(x, z)) {
                    continue;
                }
                float bob = 0.012f * (float) Math.sin(clock * 2.3f + k * 1.9f + d[4] * 9f);
                boolean small = d[6] > 0f && k > 0;
                // Now and then one goes tail up after something.
                float dive = (clock * 0.11f + k * 0.37f + d[4]) % 1f;
                aloft.duck(x, 0.015f + bob, z, d[2] + 0.25f * (float) Math.sin(clock * 0.6f + k * 2f), small ? 2 : d[6] > 0f ? 1 : k & 1, small ? 0.42f : 0.85f, !small && !asleep && dive < 0.05f);
                if (pace > 0f && water.now(t * (small ? 0.8f : 1.5f))) {
                    water.ring(x, z, 0.08f, small ? 0.28f : 0.48f, 1.4f, 0.35f);
                }
            }
            if (quack <= 0f && !asleep && rng.nextInt(ducks.size()) == 0) {
                quack = 11f + 20f * rng.nextFloat();
                hear(Sfx.Cue.DUCK, d[0], d[1], 0.9f);
            }
        }
    }

    private void heron(float t, SolidWorld.Sky sky, List<Npc> people) {
        if (heron == null) {
            return;
        }
        float[] h = heron;
        if (h[4] >= 0f) {
            // Off, with slow strokes.
            h[4] += t;
            h[0] += 2.0f * t * (float) Math.sin(h[2]);
            h[1] += 2.0f * t * (float) Math.cos(h[2]);
            aloft.bird(h[0], Math.max(0.2f, h[5]) + 0.5f + 1.3f * h[4], h[1], h[2], h[4] * 1.5f, 2.1f);
            return;
        }
        if (sky.night > 0.5f || sky.rain > 0.5f || near(people, h[0], h[1], 3.5f)) {
            h[4] = 0f;
            h[2] += 2.6f;
            hear(Sfx.Cue.WING, h[0], h[1], 0.9f);
            return;
        }
        h[3] -= t;
        if (h[3] < -0.7f) {
            h[3] = 5f + 10f * rng.nextFloat();
            h[2] += 1.2f * (rng.nextFloat() - 0.5f);
        } else if (h[3] < -0.2f && h[3] + t >= -0.2f) {
            water.ring(h[0] + 0.5f * (float) Math.sin(h[2]), h[1] + 0.5f * (float) Math.cos(h[2]), 0.05f, 0.55f, 1.2f, 0.8f);
            hear(Sfx.Cue.LAP, h[0], h[1], 0.5f);
        }
        aloft.heron(h[0], h[5], h[1], h[2], h[3] < 0f);
    }
}
