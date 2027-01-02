package pl.aevum.render.solid;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import pl.aevum.npc.Npc;
import pl.aevum.render.solid.bake.Animals;
import pl.aevum.sim.Animal;
import pl.aevum.sim.Species;

/**
 * How the beasts bear themselves.
 *
 * In the simulation a beast is never still: it goes round and round the tuft
 * it feeds on. Here it stands, feeds, looks about or lies down for as long as
 * it stays near that place, and walks after when it has gone on. It is never
 * shown more than a few tiles from where it is, and where that matters, with
 * a wolf or a hunter about, it is shown just there.
 *
 * It only looks at the simulation and is not saved.
 */
final class Herds {

    /** Seconds a beast takes to lie down, and to get up; and how long one howl is. */
    private static final float DOWN = 1.3f, UP = 0.9f, HOWL = 4.2f;
    /** Further off than this it is simply put where it is. */
    private static final float LOST = 11f;

    /** Where one is shown, and what it is about. */
    static final class Seat {
        float x, z;
        /** As the simulation turns it. */
        double heading;
        /** What it does standing, or null when it only walks; and how far on that is, in ticks of the animation. */
        Animals.Anim does;
        float ticks;
        private boolean goes, alarmed, lies;
        private Animal mother;
        private float rest, rising, look, howls, wary;
        private int stops;
        private long seen;
    }

    private final Map<Animal, Seat> seats = new IdentityHashMap<>();
    private final List<Animal> wolves = new ArrayList<>(), game = new ArrayList<>();
    private final SolidWorld.Land land;
    private final Yard yard;
    private List<Npc> people = List.of();
    /** {@code t} seconds have gone by, and {@code run} for those who have to keep up with the simulation. */
    private float night, rain, t, run, rate = 1f, clock;
    private long picture;
    /** How near a wolf is to the middle of the view, 0..1. */
    private float dread;

    Herds(SolidWorld.Land land, Yard yard) {
        this.yard = yard;
        this.land = land;
    }

    void clear() {
        seats.clear();
    }

    float dread() {
        return dread;
    }

    void look(List<Animal> all, List<Npc> people, SolidWorld.Sky sky) {
        this.people = people;
        night = sky.night;
        rain = sky.rain;
        t = sky.lived;
        rate = sky.rate;
        run = t * rate;
        clock += t;
        picture++;
        wolves.clear();
        game.clear();
        float near = Float.MAX_VALUE;
        for (Animal a : all) {
            if (a.dead) {
                continue;
            }
            if (a.species == Species.WOLF) {
                wolves.add(a);
                near = Math.min(near, (float) Math.hypot(a.x - sky.x, a.y - sky.z));
            } else {
                game.add(a);
            }
        }
        dread = Math.max(0f, Math.min(1f, (22f - near) / 10f));
        if (picture % 900 == 0) {
            seats.values().removeIf(s -> picture - s.seen > 300);
        }
    }

    /** Where it is seen: {x, z}. */
    float[] at(Animal a) {
        Seat s = seats.get(a);
        return s == null || picture - s.seen > 5 ? new float[]{(float) a.x, (float) a.y} : new float[]{s.x, s.z};
    }

    /** This wolf lifts its head and howls, if it is to be seen and has nothing better to do. */
    void howl(Animal a) {
        Seat s = seats.get(a);
        if (s != null && !s.alarmed) {
            s.howls = HOWL;
            s.goes = false;
            s.rising = 0f;
        }
    }

    private static boolean within(List<Animal> all, float x, float z, float d) {
        for (Animal a : all) {
            if (Math.abs(a.x - x) < d && Math.abs(a.y - z) < d) {
                return true;
            }
        }
        return false;
    }

    private boolean person(float x, float z, float d) {
        for (Npc n : people) {
            if (!n.dead && Math.abs(n.x - x) < d && Math.abs(n.y - z) < d) {
                return true;
            }
        }
        return false;
    }

    private boolean hunter(float x, float z) {
        for (Npc n : people) {
            if (!n.dead && n.task == Npc.Task.HUNT && Math.abs(n.x - x) < 6 && Math.abs(n.y - z) < 6) {
                return true;
            }
        }
        return false;
    }

    private static float own(Animal a, int k) {
        return Hash.of((int) (a.shapeSeed & 1023) + k * 7, (int) (a.shapeSeed >>> 10 & 1023), 2700);
    }

    Seat seat(Animal a) {
        Seat s = seats.get(a);
        float ax = (float) a.x, az = (float) a.y;
        boolean fresh = s == null;
        if (fresh) {
            s = new Seat();
            seats.put(a, s);
            s.stops = (int) (a.shapeSeed & 7);
            s.rest = 12f * own(a, 1);
            s.lies = lies(a, s);
        }
        float lost = LOST * (1f + 0.25f * (Math.min(rate, 9f) - 1f));
        if (fresh || picture - s.seen > 60 || Math.abs(ax - s.x) > lost || Math.abs(az - s.z) > lost) {
            s.x = ax;
            s.z = az;
            s.heading = a.heading;
            s.goes = false;
            for (int k = 0; k < 24 && yard.housed(s.x, s.z, 0.1f); k++) {
                // Not in the middle of a house.
                s.x = ax + 0.2f * k * (float) Math.cos(k * 2.4);
                s.z = az + 0.2f * k * (float) Math.sin(k * 2.4);
            }
        }
        s.seen = picture;
        boolean wolf = a.species == Species.WOLF;
        s.look -= run;
        if (s.look <= 0f) {
            s.look = 0.25f + 0.1f * own(a, 2);
            // A wolf on the scent, or one that is hunted, is where it is.
            s.alarmed = wolf ? within(game, ax, az, 9f) || person(ax, az, 7f) : within(wolves, ax, az, 9f) || hunter(ax, az) || a.species != Species.SHEEP && person(ax, az, 2.5f);
            s.mother = a.displayScale() < 0.9 && !wolf && a.species != Species.HARE ? mother(a) : null;
            s.wary = !wolf && (within(wolves, ax, az, 17f) || a.species == Species.DEER && person(ax, az, 7f)) ? 2f : 0f;
        }
        if (s.alarmed) {
            s.howls = 0f;
        }
        Seat her = s.mother == null || s.alarmed ? null : seats.get(s.mother);
        boolean plays = false, on = false;
        if (her != null && picture - her.seen < 5 && Math.hypot(her.x - ax, her.z - az) < 7) {
            // The young keep to their mother's side; now and then they run round her for the joy of it.
            float turn = (clock + 40f * own(a, 12)) % 24f;
            plays = turn < 5.5f && night < 0.4f && rain < 0.3f && s.wary <= 0f && !her.goes && !s.lies && rate < 4f;
            double at = plays ? 1.9 * turn + 6.28 * own(a, 13) : 6.2832 * own(a, 9);
            float off = plays ? 1.7f : 1.05f;
            // Not in the same spot as she.
            on = !plays && Math.hypot(her.x - s.x, her.z - s.z) < 0.75;
            ax = her.x + off * (float) Math.cos(at);
            az = her.z + off * (float) Math.sin(at);
        } else if (!s.alarmed) {
            // Each keeps a little to its own side, so that two at one tuft do not stand in each other.
            double side = 6.2832 * own(a, 9);
            ax += 0.55f * (float) Math.cos(side);
            az += 0.55f * (float) Math.sin(side);
        }
        float dx = ax - s.x, dz = az - s.z, d = (float) Math.sqrt(dx * dx + dz * dz);
        if (s.howls > 0f && d < lost - 2f) {
            s.howls -= t;
            s.does = Animals.Anim.HABIT;
            s.ticks = Math.min(23.9f, (HOWL - s.howls) / HOWL * 24f);
            return s;
        }
        float slack = s.alarmed ? 0.05f : a.species == Species.HARE ? 1.6f : (wolf ? 2.4f : a.species == Species.DEER ? 2.3f : 2.7f) + (night > 0.5f ? 1.8f : 0f);
        slack = plays ? 0.05f : on ? 0.2f : her != null ? Math.min(slack, 1.3f) : slack;
        // When time flies it would hardly ever stand.
        slack *= 1f + 0.30f * (Math.min(rate, 5f) - 1f);
        if (!s.goes && d > slack) {
            if (s.lies && s.rest > 1f + DOWN && !s.alarmed && d < slack + 2.5f) {
                // It has to get on its feet first.
                s.rising += t;
                if (s.rising < UP) {
                    s.does = Animals.Anim.DOWN;
                    s.ticks = 5.9f * (1f - s.rising / UP);
                    return s;
                }
            }
            s.goes = true;
            s.rising = 0f;
        }
        if (s.goes) {
            s.does = null;
            float pace = (float) a.species.speed * (s.alarmed ? 1.35f + d : plays ? 2.0f + d : 0.52f + 0.16f * d), step = Math.min(d, pace * run);
            if (d > 1e-4f) {
                double way = Math.atan2(dz, dx);
                if (d > 0.3f && !yard.housed(s.x, s.z, 0f)) {
                    // Round a house and not through it.
                    for (int k = 0; k < 9; k++) {
                        double q = way + (k + 1) / 2 * 0.42 * (k % 2 == 0 ? -1 : 1);
                        if (!yard.housed(s.x + Math.max(0.35f, step) * (float) Math.cos(q), s.z + Math.max(0.35f, step) * (float) Math.sin(q), 0.1f)) {
                            way = q;
                            break;
                        }
                    }
                }
                s.x += step * (float) Math.cos(way);
                s.z += step * (float) Math.sin(way);
                double to = d < 0.25f ? a.heading : way, off = to - s.heading;
                off -= Math.round(off / (2 * Math.PI)) * 2 * Math.PI;
                s.heading += off * Math.min(1f, 7f * run);
            }
            if (!s.alarmed && !plays && !on && d - step < (yard.housed(ax, az, 0.1f) ? 2.6f : 0.45f + 0.5f * own(a, 3))) {
                s.goes = false;
                s.rest = 0f;
                s.stops++;
                s.lies = lies(a, s);
            }
            return s;
        }
        s.rest += t;
        stand(a, s, wolf);
        return s;
    }

    /** The nearest grown one of its kind. */
    private Animal mother(Animal a) {
        Animal best = null;
        double d = 7;
        for (Animal o : game) {
            double far = o == a || o.species != a.species || o.displayScale() < 0.9 ? 99 : Math.hypot(o.x - a.x, o.y - a.y);
            if (far < d) {
                d = far;
                best = o;
            }
        }
        return best;
    }

    /** Whether it lies down where it has now come to. */
    private boolean lies(Animal a, Seat s) {
        return a.species != Species.HARE && own(a, 20 + s.stops % 40) < (night > 0.5f ? 0.85f : rain > 0.4f ? 0.05f : a.species == Species.WOLF ? 0.45f : 0.24f);
    }

    private void stand(Animal a, Seat s, boolean wolf) {
        float r = s.rest;
        if (night > 0.5f && !s.lies && r > 3f + 9f * own(a, 30) && own(a, 31) < 0.85f && a.species != Species.HARE) {
            // Night has come upon it where it stood.
            s.lies = true;
            s.rest = r = 1f;
        }
        if (s.wary > 0f && !(s.lies && r > 1f)) {
            // Head up: there was something.
            s.does = Animals.Anim.IDLE;
            s.ticks = r * 1.5f;
            return;
        }
        if (s.lies && r > 1f) {
            r -= 1f;
            if (r < DOWN) {
                s.does = Animals.Anim.DOWN;
                s.ticks = 5.9f * r / DOWN;
            } else {
                s.does = Animals.Anim.LIE;
                r -= DOWN;
                s.ticks = night > 0.5f && r > 3f && s.wary <= 0f ? Math.min(7.9f, 4f + (r - 3f) * 1.6f) : r * 1.6f % 4f;
            }
            return;
        }
        float turn = 9f + 4f * own(a, 4), in = (r + turn * own(a, 5)) % turn;
        int k = (int) (own(a, 60 + (s.stops * 5 + (int) ((r + turn * own(a, 5)) / turn)) % 50) * 20f);
        if (k < 2 && r > 1f && in < 4f && a.species != Species.DEER && !wolf) {
            // An itch on the flank.
            s.does = Animals.Anim.HABIT;
            s.ticks = Math.min(23.9f, in * 6f);
        } else if ((k == 3 || rain > 0.4f && k < 9) && r > 1f && in < 1.3f) {
            s.does = Animals.Anim.SHAKE;
            s.ticks = Math.min(7.9f, in * 6.1f);
        } else if (wolf || in < 2.6f) {
            s.does = Animals.Anim.IDLE;
            s.ticks = (wolf ? r : in) * 1.9f;
        } else {
            s.does = Animals.Anim.GRAZE;
            s.ticks = (in - 2.6f) * 2.4f;
        }
    }
}
