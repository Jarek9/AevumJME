package pl.aevum.render.solid;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import pl.aevum.audio.Sfx;
import pl.aevum.npc.Npc;
import pl.aevum.render.solid.bake.Figure;
import pl.aevum.sim.Building;

/**
 * What people do while they have nothing to do: two who stand together talk,
 * others warm themselves, sit down on a bench before a house, dance when
 * there is a feast, wave to a caravan and stop at a new grave.
 *
 * Only those are shown so whom the simulation leaves standing, and never one
 * who is at work, fights or is on his way. It only looks at the simulation
 * and is not saved.
 */
final class Manners {

    /** Seconds one has to stand before he finds something to do, and that a feast goes on. */
    private static final float STANDS = 1.1f, FEAST = 28f;
    /** How far anyone goes for a bench, and how fast. */
    private static final float NEAR_BENCH = 3.4f, STROLL = 1.0f;

    /** What one is shown doing. */
    static final class Act {
        float x, z;
        /** As the simulation turns him. */
        double heading;
        /** What he does, or null while he walks. */
        Figure.Anim does;
        /** Ticks of the animation in a second. */
        float pace = 2.2f;
        private float sx, sz, still, until;
        private float[] bench;
        private boolean away;
        private int turn;
        private long seen;
    }

    private final Map<Npc, Act> acts = new IdentityHashMap<>();
    private final List<Npc> idle = new ArrayList<>();
    private final List<float[]> fires = new ArrayList<>();
    /** {x, z, age}. */
    private final List<float[]> feasts = new ArrayList<>();
    /** {x, z, age} of those who come from elsewhere. */
    private final List<float[]> guests = new ArrayList<>();
    private List<float[]> benches = List.of(), graves = List.of();
    private final Map<float[], Npc> taken = new IdentityHashMap<>();
    private final Folk folk;
    private final Random rng = new Random(61L);
    private SolidWorld.Sky sky;
    private float clock, rate = 1f, t, chat, song = 15f, elapsed;
    private long picture;

    Manners(Folk folk) {
        this.folk = folk;
    }

    void clear() {
        acts.clear();
        feasts.clear();
        guests.clear();
        taken.clear();
    }

    /** There is a feast there, from now on for a while. */
    void feast(float x, float z) {
        for (float[] f : feasts) {
            if (Math.abs(f[0] - x) < 3f && Math.abs(f[1] - z) < 3f) {
                f[2] = Math.min(f[2], 2f);
                return;
            }
        }
        feasts.add(new float[]{x, z, 0f});
    }

    /** A caravan or a merchant is there. */
    void guest(float x, float z) {
        for (float[] g : guests) {
            if (Math.abs(g[0] - x) < 1f && Math.abs(g[1] - z) < 1f) {
                g[0] = x;
                g[1] = z;
                g[2] = 0f;
                return;
            }
        }
        guests.add(new float[]{x, z, 0f});
    }

    /** The feast within {@code d} of a place, or null. */
    float[] feastBy(float x, float z, float d) {
        return nearest(feasts, 0, 1, x, z, d);
    }

    float[] guestBy(float x, float z, float d) {
        return nearest(guests, 0, 1, x, z, d);
    }

    private static float[] nearest(List<float[]> all, int ix, int iz, float x, float z, float d) {
        float[] best = null;
        for (float[] f : all) {
            float k = (float) Math.hypot(f[ix] - x, f[iz] - z);
            if (k < d) {
                d = k;
                best = f;
            }
        }
        return best;
    }

    private static boolean free(Npc n) {
        return switch (n.task) {
            case NONE, WANDER, SOCIALIZE, RELAX, WARM -> !n.dead && !n.sick;
            default -> false;
        };
    }

    void look(List<Npc> people, List<Building> buildings, List<float[]> graves, List<float[]> benches, float elapsed, SolidWorld.Sky sky, SolidWorld.Land land) {
        this.sky = sky;
        this.graves = graves;
        this.benches = benches;
        this.elapsed = elapsed;
        t = sky.lived;
        rate = Math.max(1f, sky.rate);
        clock += t;
        picture++;
        chat -= t;
        song -= t;
        feasts.forEach(f -> f[2] += t);
        feasts.removeIf(f -> f[2] > FEAST);
        guests.forEach(g -> g[2] += sky.seconds);
        guests.removeIf(g -> g[2] > 1f);
        fires.clear();
        for (Building b : buildings) {
            if (b.type == Building.Type.BONFIRE && b.progress >= 1.0 && !b.unlit && b.abandonedAt < 0) {
                fires.add(new float[]{b.x + 0.5f, b.y + 0.5f});
            }
        }
        idle.clear();
        if (sky.view > 40f) {
            return;
        }
        for (Npc n : people) {
            if (n.dead || !land.seen((float) n.x, (float) n.y, 3f)) {
                continue;
            }
            Act a = acts.computeIfAbsent(n, k -> new Act());
            float x = (float) n.x, z = (float) n.y;
            boolean fresh = picture - a.seen > 30;
            if (fresh || Math.abs(x - a.sx) > 0.02f || Math.abs(z - a.sz) > 0.02f) {
                a.still = fresh && t == 0f ? 9f : 0f;
                a.until = 0f;
                if (fresh) {
                    release(a);
                    a.away = false;
                    a.x = x;
                    a.z = z;
                }
            } else {
                a.still += t;
            }
            a.sx = x;
            a.sz = z;
            a.seen = picture;
            if (a.still > STANDS && free(n)) {
                idle.add(n);
            }
        }
        if (picture % 600 == 0) {
            acts.values().removeIf(a -> picture - a.seen > 600);
            taken.entrySet().removeIf(e -> e.getValue().dead || !acts.containsKey(e.getValue()));
        }
        sing();
    }

    /** Where he is seen: {x, z}. */
    float[] at(Npc n) {
        Act a = acts.get(n);
        return a == null || picture - a.seen > 5 || a.bench == null && !a.away ? new float[]{(float) n.x, (float) n.y} : new float[]{a.x, a.z};
    }

    private void release(Act a) {
        if (a.bench != null) {
            taken.remove(a.bench);
            a.bench = null;
        }
    }

    private static float own(Npc n, int k) {
        return Hash.of((int) (n.shapeSeed & 1023) + 11 * k, (int) (n.shapeSeed >>> 10 & 1023), 2800);
    }

    /** What he is to be shown doing, or null for what he does by himself. */
    Act act(Npc n, boolean fights) {
        Act a = acts.get(n);
        if (a == null || a.seen != picture) {
            return null;
        }
        boolean at = a.still > STANDS && free(n) && !fights;
        if (!at || a.bench != null && (sky.rain > 0.35f || sky.night > 0.6f)) {
            release(a);
        }
        if (a.bench == null && a.away) {
            // Back to where he ought to be, and quickly if he is wanted.
            a.away = go(a, (float) n.x, (float) n.y, at ? STROLL : 2.6f);
            if (a.away) {
                return a;
            }
        }
        if (a.bench == null) {
            a.x = (float) n.x;
            a.z = (float) n.y;
        }
        if (!at) {
            return null;
        }
        a.until -= t;
        if (a.until <= 0f) {
            a.until = 6f + 6f * rng.nextFloat();
            a.turn++;
        }
        choose(n, a);
        return a;
    }

    /** One step nearer. @return whether there is still some way to go */
    private boolean go(Act a, float x, float z, float pace) {
        float dx = x - a.x, dz = z - a.z, d = (float) Math.sqrt(dx * dx + dz * dz), step = pace * t * rate;
        if (d <= Math.max(0.04f, step) || d > 9f) {
            a.x = x;
            a.z = z;
            return false;
        }
        a.x += dx / d * step;
        a.z += dz / d * step;
        a.heading = Math.atan2(dz, dx);
        a.does = null;
        return true;
    }

    private static void face(Act a, float x, float z) {
        if (Math.abs(x - a.x) + Math.abs(z - a.z) > 0.05f) {
            a.heading = Math.atan2(z - a.z, x - a.x);
        }
    }

    private static void does(Act a, Figure.Anim anim, float pace) {
        a.does = anim;
        a.pace = pace;
    }

    private void choose(Npc n, Act a) {
        float k = own(n, a.turn % 60), what = own(n, 3);
        if (a.bench != null) {
            sit(a);
            return;
        }
        float[] feast = feastBy(a.x, a.z, 7f);
        Npc other = other(n, a, feast != null ? 2.4f : 1.9f);
        if (feast != null) {
            face(a, feast[0], feast[1]);
            if (what < 0.12f) {
                // Somebody has to play.
                does(a, what < 0.04f ? Figure.Anim.DRUMMING : what < 0.08f ? Figure.Anim.STRUM : Figure.Anim.TOOTLE, 7f);
            } else if (other != null && what < 0.66f) {
                face(a, (float) other.x, (float) other.y);
                does(a, Figure.Anim.SWING, 7f);
            } else if (k < 0.62f) {
                does(a, Figure.Anim.CLAP, 7f);
            } else {
                does(a, Figure.Anim.TOAST, 5f);
            }
            return;
        }
        float[] guest = guestBy(a.x, a.z, 8f);
        if (guest != null) {
            face(a, guest[0], guest[1]);
            does(a, k < 0.6f ? Figure.Anim.WAVE : Figure.Anim.EASE, k < 0.6f ? 7f : 2.2f);
            return;
        }
        for (float[] g : graves) {
            if (g.length > 2 && elapsed - g[2] < 40f && Math.hypot(g[0] - a.x, g[1] - a.z) < 4.5) {
                face(a, g[0], g[1]);
                does(a, what < 0.45f ? Figure.Anim.KNEEL : Figure.Anim.IDLE, 1.6f);
                return;
            }
        }
        boolean cold = sky.snow > 0.4f || sky.blizzard > 0.3f;
        float[] fire = nearest(fires, 0, 1, a.x, a.z, 3.8f);
        if (fire != null && (sky.night > 0.35f || cold || n.task == Npc.Task.WARM || n.task == Npc.Task.SOCIALIZE)) {
            face(a, fire[0], fire[1]);
            if (what < 0.44f) {
                does(a, k < 0.75f ? Figure.Anim.WARM : Figure.Anim.EAT, 2.5f);
            } else if (what < 0.62f) {
                does(a, Figure.Anim.SIT, 2.2f);
            } else if (what < 0.72f && !cold) {
                does(a, Figure.Anim.LOUNGE, 1.6f);
            } else {
                does(a, cold ? Figure.Anim.COLD : k < 0.3f ? Figure.Anim.CLAP : Figure.Anim.EASE, cold || k >= 0.3f ? 2.6f : 6f);
            }
            return;
        }
        if (sky.night < 0.4f && !cold && sky.rain < 0.25f && what > 0.35f) {
            float[] b = null;
            float d = NEAR_BENCH;
            for (float[] e : benches) {
                float far = (float) Math.hypot(e[0] - a.x, e[1] - a.z);
                if (far < d && !taken.containsKey(e)) {
                    d = far;
                    b = e;
                }
            }
            if (b != null) {
                a.bench = b;
                a.away = true;
                taken.put(b, n);
                sit(a);
                return;
            }
        }
        if (other != null) {
            face(a, (float) other.x, (float) other.y);
            // Now the one speaks and now the other.
            boolean speaks = ((int) (clock / 3.4f) + (n.shapeSeed < other.shapeSeed ? 1 : 0)) % 2 == 0;
            does(a, speaks ? k < 0.7f ? Figure.Anim.OFFER : Figure.Anim.FIDDLE : Figure.Anim.EASE, speaks && k < 0.7f ? 3.2f : 2.4f);
            if (speaks && chat <= 0f && sky.view < 16f) {
                chat = 6f + 9f * rng.nextFloat();
                folk.heard.add(new float[]{Sfx.Cue.TALK.ordinal(), a.x, a.z, 0.55f});
            }
            return;
        }
        does(a, cold && k < 0.6f ? Figure.Anim.COLD : k > 0.72f ? Figure.Anim.FIDDLE : Figure.Anim.EASE, 2.4f);
    }

    private void sit(Act a) {
        float[] b = a.bench;
        if (go(a, b[0], b[1], STROLL)) {
                return;
        }
        a.heading = b[2];
        does(a, Figure.Anim.BENCH, 1.5f);
    }

    /** The nearest of those who have nothing to do either, if he is near enough to talk to. */
    private Npc other(Npc n, Act a, float d) {
        Npc best = null;
        for (Npc o : idle) {
            if (o == n) {
                continue;
            }
            float dx = (float) (o.x - a.x), dz = (float) (o.y - a.z), far = (float) Math.sqrt(dx * dx + dz * dz);
            if (far < d && far > 0.25f) {
                Act b = acts.get(o);
                if (b != null && b.bench == null) {
                    d = far;
                    best = o;
                }
            }
        }
        return best;
    }

    /** Of an evening, where three or more sit round a fire, one of them starts a song. */
    private void sing() {
        if (song > 0f || sky.night < 0.45f || sky.rain > 0.3f || sky.blizzard > 0.2f || sky.view > 20f) {
            return;
        }
        song = 2f;
        for (float[] f : fires) {
            int round = 0;
            for (Npc n : idle) {
                round += Math.hypot(n.x - f[0], n.y - f[1]) < 4 ? 1 : 0;
            }
            if (round >= 3) {
                song = 26f + 34f * rng.nextFloat();
                folk.heard.add(new float[]{Sfx.Cue.SONG.ordinal(), f[0], f[1], 1f});
                return;
            }
        }
    }
}
