package pl.aevum.render.solid;

import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import pl.aevum.audio.Sfx;
import pl.aevum.npc.Npc;
import pl.aevum.render.solid.bake.Animals;
import pl.aevum.render.solid.bake.Figure;
import pl.aevum.sim.Animal;
import pl.aevum.sim.Species;

/**
 * People and beasts: who each one is, what he is at, and how far he has got
 * with it. Nothing of the simulation is changed here, and nothing is asked of
 * it but where they are and what they are doing.
 *
 * Feet go by the ground covered, not by the clock, so nobody slides; and
 * whoever turns round takes a moment for it.
 */
final class Folk {

    /** Against the painters' measure: a grown man is 1.6 tiles high. */
    private static final float MAN = 0.92f, BEAST = 1.0f;
    /** Ticks of a walk to a tile of ground, for a man and for a beast. */
    private static final float STRIDE = 6.2f, TROT = 6.8f;
    private static final Figure.Body[] BODIES = Figure.Body.values();
    private static final Figure.Item[] ITEMS = Figure.Item.values();
    private static final Figure.Anim[] ANIMS = Figure.Anim.values();

    /** What is remembered of one from picture to picture. */
    private static final class Gone {
        float x, z, way, ticks, idle, speed, step, bend;
        int at = -1;
        long seen;
    }

    private final Map<Object, Gone> all = new IdentityHashMap<>();
    private final Flipbook book = new Flipbook();
    /** What was seen to make a sound since the last picture: {cue, x, z, how loud}. */
    final List<float[]> heard = new ArrayList<>();
    /** What flew from under a tool, for {@link Craft}: {STRAW, EARTH, SEED, DUST or CAST, x, z, way}. */
    final List<float[]> worked = new ArrayList<>();
    static final int STRAW = 0, EARTH = 1, SEED = 2, DUST = 3, CAST = 4;
    private final Crowd crowd;
    private final SolidWorld.Land land;
    private int level = Bodies.MID, made;
    private long picture;
    private float seconds, clock;

    private final Footprints prints;
    private final Ripples water;

    Folk(Crowd crowd, SolidWorld.Land land, Footprints prints, Ripples water) {
        this.crowd = crowd;
        this.land = land;
        this.prints = prints;
        this.water = water;
    }

    /** @param dots how many dots of the screen a tile takes; {@code seconds} since the last picture, nought while the world stands still */
    void begin(float dots, float seconds, float clock) {
        this.clock = clock;
        float unit = dots * 0.56f;
        level = unit > 20f * (level == Bodies.NEAR ? 0.92f : 1f) ? Bodies.NEAR : unit > 7.5f * (level <= Bodies.MID ? 0.92f : 1f) ? Bodies.MID : unit > 2.6f * (level <= Bodies.FAR ? 0.92f : 1f) ? Bodies.FAR : Bodies.TINY;
        this.seconds = seconds;
        picture++;
        heard.clear();
        worked.clear();
        breaths.clear();
        made = 0;
        book.collect();
        if (picture % 600 == 0) {
            all.values().removeIf(g -> picture - g.seen > 600);
        }
    }

    private Gone follow(Object who, float x, float z, double heading) {
        Gone g = all.get(who);
        float way = (float) Math.atan2(Math.cos(heading), Math.sin(heading));
        if (g == null || picture - g.seen > 30) {
            if (g == null) {
                g = new Gone();
                all.put(who, g);
                g.idle = (System.identityHashCode(who) & 1023) / 1023f * 50f;
            }
            g.x = x;
            g.z = z;
            g.way = way;
            g.speed = 0f;
        }
        float far = (float) Math.hypot(x - g.x, z - g.z);
        far = far > 3f ? 0f : far;
        g.speed += ((seconds > 0f ? far / Math.max(seconds, 1e-3f) : 0f) - g.speed) * Math.min(1f, seconds * 9f);
        g.ticks += far;
        g.step = far;
        g.idle += seconds;
        g.x = x;
        g.z = z;
        float off = way - g.way;
        off -= (float) (Math.round(off / (2 * Math.PI)) * 2 * Math.PI);
        g.way += off * Math.min(1f, seconds * 9f);
        g.seen = picture;
        return g;
    }

    /** Leaves a print wherever a stride was done. */
    private void tread(Gone g, float x, float z, float kind, float stride, float apart, float half) {
        if (g.step > 0f) {
            water.wade(x, z, g.way, seconds);
        }
        // At a quick pace more than one is done between two pictures.
        for (int k = (int) ((g.ticks - g.step) / stride) + 1; g.step > 0f && k * stride <= g.ticks; k++) {
            float back = g.ticks - k * stride;
            prints.step(x - (float) Math.sin(g.way) * back, z - (float) Math.cos(g.way) * back, g.way, kind, apart, half, (k & 1) == 0);
        }
    }

    // ------------------------------------------------------------------ people

    void person(Npc n, ColorRGBA hue) {
        float x = (float) n.x, z = (float) n.y;
        boolean grown = n.adult();
        boolean leads = n.tribe != null && n.tribe.leader == n && grown;
        Manners.Act act = manners == null || !grown ? null : manners.act(n, leads || n.armed && n.role == Npc.Role.WARRIOR);
        if (act != null) {
            x = act.x;
            z = act.z;
        }
        Gone g = follow(n, x, z, act == null ? n.heading : act.heading);
        boolean moves = g.speed > 0.12f && (act == null || act.does == null);
        tread(g, x, z, Footprints.SHOE, grown ? 0.50f : 0.36f, 0.07f, grown ? 0.125f : 0.09f);
        long own = n.shapeSeed & 0xFFFF;
        boolean woman = (own & 1) == 0;
        boolean fights = n.armed && (n.role == Npc.Role.WARRIOR || n.task == Npc.Task.FIGHT || n.task == Npc.Task.RAID || n.task == Npc.Task.MUSTER);
        Figure.Body body = !grown ? woman ? Figure.Body.GIRL : Figure.Body.BOY
                : fights ? n.clothed ? Figure.Body.CLOAKED : Figure.Body.SOLDIER
                : woman ? (own & 2) == 0 ? Figure.Body.WOMAN : Figure.Body.MAID : (own & 2) == 0 ? Figure.Body.MAN : Figure.Body.NEIGHBOUR;
        if (leads) {
            body = Figure.Body.CAPTAIN;
            fights = true;
        }
        // Warriors wear their village's colour as it is, the others homespun dyed with a little of it.
        ColorRGBA cloth = hue;
        if (!fights) {
            int c = HOMESPUN[(int) (n.shapeSeed >>> 5 & 7)];
            float k = 0.08f;
            homespun.set((c >> 16 & 255) / 255f * (1f - k) + hue.r * k, (c >> 8 & 255) / 255f * (1f - k) + hue.g * k, (c & 255) / 255f * (1f - k) + hue.b * k, 1f);
            cloth = homespun;
        }
        Figure.Item item = fights ? (own & 4) == 0 && body != Figure.Body.CAPTAIN ? Figure.Item.SPEAR : Figure.Item.SWORD : Figure.Item.NONE;
        Figure.Anim anim = Figure.Anim.IDLE;
        float pace = 1f;
        if (act != null && act.does != null) {
            anim = act.does;
            pace = act.pace;
            item = Figure.Item.NONE;
        } else if (moves || !n.atWork) {
            anim = moves ? n.carrying ? Figure.Anim.CARRY : !grown && g.speed > 1.9f ? Figure.Anim.RUN : Figure.Anim.WALK : fights || !grown ? Figure.Anim.IDLE : Figure.Anim.EASE;
            if (!fights && grown) {
                item = tool(n.task, n.carrying);
            }
            pace = anim == Figure.Anim.EASE ? 2.2f : 3f;
        } else {
            switch (n.task) {
                case GATHER_WOOD:
                    anim = Figure.Anim.WORK;
                    item = Figure.Item.AXE;
                    pace = 6.5f;
                    break;
                case GATHER_MINERAL:
                    anim = Figure.Anim.WORK;
                    item = Figure.Item.HAMMER;
                    pace = 6f;
                    break;
                case SOW:
                    // Out of the fold of the apron, in a wide throw.
                    anim = Figure.Anim.SCATTER;
                    pace = 5f;
                    break;
                case PLANT, NURTURE:
                    anim = Figure.Anim.WORK;
                    item = Figure.Item.HOE;
                    pace = 5.2f;
                    break;
                case HARVEST:
                    anim = Figure.Anim.WORK;
                    item = Figure.Item.SCYTHE;
                    pace = 5.5f;
                    break;
                case FISH:
                    anim = Figure.Anim.ANGLE;
                    item = Figure.Item.ROD;
                    pace = 1.6f;
                    break;
                case FORAGE, GATHER_HERB, WASH, DRINK, HEAL:
                    anim = Figure.Anim.SQUAT;
                    pace = 3.5f;
                    break;
                case BAKE, MILL_GRAIN:
                    anim = Figure.Anim.PUMP;
                    pace = 4.5f;
                    break;
                case TAME, TRADE:
                    anim = Figure.Anim.OFFER;
                    pace = 3.5f;
                    break;
                case DOUSE:
                    anim = Figure.Anim.SCATTER;
                    pace = 7f;
                    break;
                case FIGHT, RAID:
                    anim = (int) (g.idle / 1.3f) % 2 == 0 ? Figure.Anim.ATTACK : Figure.Anim.ATTACK2;
                    item = n.armed ? item == Figure.Item.NONE ? Figure.Item.SWORD : item : Figure.Item.NONE;
                    pace = 6.5f;
                    break;
                case HUNT:
                    anim = Figure.Anim.ATTACK;
                    item = Figure.Item.BOW;
                    pace = 5f;
                    break;
                case MUSTER:
                    anim = Figure.Anim.IDLE;
                    pace = 2f;
                    break;
                case REST:
                    anim = Figure.Anim.SLEEP;
                    pace = 1.5f;
                    break;
                case WARM, SOCIALIZE:
                    anim = (own >> 3 & 3) == 0 ? Figure.Anim.CLAP : (own >> 3 & 3) == 1 ? Figure.Anim.SIT : Figure.Anim.WARM;
                    pace = anim == Figure.Anim.CLAP ? 7f : 2.5f;
                    break;
                case RELAX:
                    anim = (own >> 3 & 1) == 0 ? Figure.Anim.TOAST : Figure.Anim.EASE;
                    pace = 3f;
                    break;
                case EAT, GRANARY_EAT:
                    anim = Figure.Anim.EAT;
                    pace = 3f;
                    break;
                case WORSHIP, PILGRIM, MOURN:
                    anim = Figure.Anim.KNEEL;
                    pace = 1.6f;
                    break;
                case RESEARCH, EXPLORE, NONE, WANDER:
                    anim = Figure.Anim.EASE;
                    pace = 2.2f;
                    break;
                default:
                    // Whatever is being built, forged or sewn; builders take turns at the saw, the adze and the hammer.
                    int turn = n.task.name().startsWith("BUILD_") ? (int) ((own >> 3 & 7) + Math.floor(g.idle / 11f)) % 5 : 0;
                    anim = turn == 2 ? Figure.Anim.SAW : Figure.Anim.WORK;
                    item = turn == 2 ? Figure.Item.NONE : turn == 4 ? Figure.Item.AXE : Figure.Item.HAMMER;
                    pace = turn == 2 ? 7f : 6.5f;
                    break;
            }
            if (!grown && item != Figure.Item.NONE) {
                item = Figure.Item.NONE;
                anim = Figure.Anim.SQUAT;
            }
        }
        boolean old = grown && !fights && n.age > OLD * n.getLifeSpan();
        if (old && item == Figure.Item.NONE && !n.carrying && (anim == Figure.Anim.WALK || anim == Figure.Anim.EASE && (own >> 6 & 1) == 0)) {
            // On a stick.
            item = Figure.Item.CROOK;
            anim = moves ? anim : Figure.Anim.IDLE;
        }
        // Bowed by years and by what he carries, and into the wind in foul weather.
        float bend = anim != Figure.Anim.WALK && anim != Figure.Anim.CARRY && anim != Figure.Anim.RUN && anim != Figure.Anim.IDLE && anim != Figure.Anim.EASE ? 0f
                : (old ? moves ? 0.15f : 0.10f : 0f) + (moves ? (n.carrying ? 0.07f : 0f) + 0.15f * foul + (g.speed > 2f ? 0.07f : 0f) : 0.05f * foul);
        g.bend += (bend - g.bend) * Math.min(1f, seconds * 5f);
        if (wet && item == Figure.Item.NONE && !fights && body != Figure.Body.CAPTAIN && own % 5 != 0) {
            item = Figure.Item.HOOD;
        }
        // His clothes are those of his trade, whatever he has in hand just now.
        int dress = fights || !grown ? 0 : dress(n.role, body) * Bodies.DRESS + (old && !n.armed ? Bodies.OLD * Bodies.DRESS : 0)
                + (n.task == Npc.Task.FORGE_ARM ? Bodies.SMITH * Bodies.DRESS : 0);
        int f = moment(anim, moves ? g.ticks * STRIDE / (float) body.scale : g.idle * pace, g);
        if (seconds > 0f) {
            sounds(n, g, x, z, moves, anim, item, pace, own);
        }
        float y = land.heightAt(x, z);
        Mesh m = mesh(Bodies.PEOPLE + dress + body.ordinal() * 16 + item.ordinal(), anim.ordinal(), f, anim.frames, level);
        clan = hue;
        bow = g.bend;
        stand(m, x, y, z, g.way, MAN, false, cloth, 1f);
        bow = 0f;
        clan = null;
        breathe(g, x, z, 1.30f * (float) body.scale, 0.20f, 1f);
    }

    /** Ticks of one stroke of work, and those at which a tool lands, a scythe has swept, a foot comes down. */
    private static final float STROKE = 8f, LANDS = 4.96f, SWEPT = 3.1f, FOOT = 4f;

    /** A tool is heard as it lands, and a foot as it comes down. */
    private void sounds(Npc n, Gone g, float x, float z, boolean moves, Figure.Anim anim, Figure.Item item, float pace, long own) {
        if (moves) {
            float now = g.ticks * STRIDE;
            if (passed(now - g.step * STRIDE, now, 0f, FOOT)) {
                hear(Sfx.Cue.STEP, x, z, n.adult() ? 1f : 0.6f);
            }
            return;
        }
        float done = g.idle * pace, last = done - seconds * pace;
        if (n.atWork && level <= Bodies.MID) {
            int what = anim == Figure.Anim.SCATTER && n.task == Npc.Task.SOW ? SEED : anim == Figure.Anim.SAW ? DUST : anim == Figure.Anim.ANGLE ? CAST
                    : anim != Figure.Anim.WORK ? -1 : item == Figure.Item.SCYTHE ? STRAW : item == Figure.Item.HOE ? EARTH : -1;
            if (what >= 0 && passed(last, done, what == SEED ? 3.6f : what == STRAW ? SWEPT : what == EARTH ? LANDS : 2f, what == DUST ? 4f : STROKE)) {
                worked.add(new float[]{what, x, z, g.way});
                if (what == DUST && Math.floor((done - 2f) / 4f) % 2 == 0) {
                    hear(Sfx.Cue.SAW, x, z, 0.6f);
                }
            }
        }
        if (n.task == Npc.Task.SOW || !n.atWork || anim != Figure.Anim.WORK && anim != Figure.Anim.ATTACK && anim != Figure.Anim.ATTACK2 && anim != Figure.Anim.SCATTER) {
            return;
        }
        Sfx.Cue cue = switch (item) {
            case AXE -> Sfx.Cue.CHOP;
            case HOE -> Sfx.Cue.HOE;
            case SCYTHE -> Sfx.Cue.MOW;
            case BOW -> Sfx.Cue.SHOT;
            case HAMMER -> n.task == Npc.Task.GATHER_MINERAL ? Sfx.Cue.ANVIL : (own >> 4 & 1) == 0 ? Sfx.Cue.HAMMER : Sfx.Cue.ADZE;
            case SWORD, SPEAR -> anim == Figure.Anim.ATTACK ? Sfx.Cue.CLASH : Sfx.Cue.SHIELD;
            default -> anim == Figure.Anim.SCATTER ? Sfx.Cue.SPLASH : Sfx.Cue.PUNCH;
        };
        float now = g.idle * pace;
        if (passed(now - seconds * pace, now, cue == Sfx.Cue.MOW ? SWEPT : LANDS, STROKE)) {
            heard.add(new float[]{cue.ordinal(), x, z, 1f, g.way});
        }
    }

    private void hear(Sfx.Cue cue, float x, float z, float loud) {
        heard.add(new float[]{cue.ordinal(), x, z, loud});
    }

    private static boolean passed(float before, float now, float at, float every) {
        return now > before && Math.floor((before - at) / every) != Math.floor((now - at) / every);
    }

    /** From this part of a life on one is grey. */
    private static final double OLD = 0.66;
    /** The colour of the village of the one that is being drawn, or null for that of his coat. */
    private ColorRGBA clan;
    private final float[] hsb = new float[3];

    private static int dress(Npc.Role role, Figure.Body body) {
        if (role == null) {
            return 0;
        }
        return switch (role) {
            case FARMER -> Figure.Item.HOE.ordinal();
            case HUNTER -> Figure.Item.BOW.ordinal();
            case GATHERER -> body.plain() == Figure.Body.MAN ? Figure.Item.AXE.ordinal() : 0;
            case BUILDER -> Figure.Item.HAMMER.ordinal();
            case FISHER -> Figure.Item.ROD.ordinal();
            case WARRIOR -> Figure.Item.SPEAR.ordinal();
            case SCHOLAR -> Bodies.LEARNED;
        };
    }

    private static final int[] HOMESPUN = {0xA04C3C, 0xD8CDB4, 0x6C7E48, 0x8E8C88, 0xC4A044, 0x4E6C94, 0xC8BC9C, 0x78583E};
    private final ColorRGBA homespun = new ColorRGBA();

    /** What is carried to the work and home again. */
    private static Figure.Item tool(Npc.Task t, boolean loaded) {
        if (loaded) {
            return Figure.Item.NONE;
        }
        return switch (t) {
            case GATHER_WOOD -> Figure.Item.AXE;
            case SOW, PLANT, NURTURE -> Figure.Item.HOE;
            case HARVEST -> Figure.Item.SCYTHE;
            case FISH -> Figure.Item.ROD;
            case HUNT -> Figure.Item.BOW;
            case GATHER_MINERAL -> Figure.Item.HAMMER;
            case TAME -> Figure.Item.CROOK;
            case DRINK, DOUSE -> Figure.Item.PAILS;
            default -> Figure.Item.NONE;
        };
    }

    /** The picture of a movement: some are gone into once, and go round after that. */
    private static int moment(Figure.Anim anim, float ticks, Gone g) {
        if (g.at != anim.ordinal()) {
            g.at = anim.ordinal();
            if (anim == Figure.Anim.KNEEL || anim == Figure.Anim.TOAST) {
                g.idle = 0f;
                ticks = 0f;
            }
        }
        float at = ticks * anim.frames / anim.cycle;
        if (anim == Figure.Anim.KNEEL && at >= 10f) {
            return 10 + (int) ((at - 10f) % 14f);
        }
        return Math.floorMod((int) Math.floor(at), anim.frames);
    }

    /** What those do who have nothing to do; and whether it is weather for a hood. */
    Manners manners;
    boolean wet;
    /** How foul the weather is for whoever walks in it, 0..1. */
    float foul;
    /** How far the one being drawn is bent forward, radians. */
    private float bow;

    /**
     * One of the children at play, who are nobody's in the simulation.
     *
     * @param ticks how far on the animation is, or below nought for one that goes by the way covered
     */
    void child(Object who, boolean girl, int coat, Figure.Anim anim, float x, float z, double heading, float ticks) {
        if (!land.seen(x, z, 1f)) {
            return;
        }
        Gone g = follow(who, x, z, heading);
        tread(g, x, z, Footprints.SHOE, 0.36f, 0.07f, 0.09f);
        Figure.Body body = girl ? Figure.Body.GIRL : Figure.Body.BOY;
        float at = ticks >= 0f ? ticks : g.ticks * STRIDE / (float) body.scale * (anim == Figure.Anim.RUN ? 0.62f : 1f);
        int c = HOMESPUN[coat % HOMESPUN.length];
        homespun.set((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, 1f);
        if (ticks < 0f && g.step > 0f && passed(at - g.step * 6f, at, 0f, FOOT)) {
            hear(Sfx.Cue.STEP, x, z, 0.5f);
        }
        Figure.Item item = wet ? Figure.Item.HOOD : Figure.Item.NONE;
        stand(mesh(Bodies.PEOPLE + body.ordinal() * 16 + item.ordinal(), anim.ordinal(), moment(anim, at, g), anim.frames, level), x, land.heightAt(x, z), z, g.way, MAN, false, homespun, 1f);
        breathe(g, x, z, 1.30f * (float) body.scale, 0.15f, 0.8f);
    }

    private final Object[] idlers = new Object[32];

    /** One who only stands about: warms his hands, sits, claps, drinks. */
    void idler(int who, float x, float z, double heading, boolean byFire, ColorRGBA hue) {
        if (idlers[who] == null) {
            idlers[who] = new Object();
        }
        Gone g = follow(idlers[who], x, z, heading);
        // He has a life of his own though the world stands still.
        g.idle = clock * 1f + who * 3.7f;
        Figure.Body[] some = {Figure.Body.MAN, Figure.Body.WOMAN, Figure.Body.NEIGHBOUR, Figure.Body.MAID, Figure.Body.CLOAKED, Figure.Body.BOY, Figure.Body.WOMAN};
        Figure.Anim[] do1 = {Figure.Anim.WARM, Figure.Anim.SIT, Figure.Anim.WARM, Figure.Anim.CLAP, Figure.Anim.WARM};
        Figure.Body body = some[who % some.length];
        Figure.Anim anim = byFire ? do1[who % do1.length] : Figure.Anim.EASE;
        float ticks = g.idle * (anim == Figure.Anim.CLAP ? 7f : 2.4f);
        int f = Math.floorMod((int) Math.floor(ticks * anim.frames / anim.cycle), anim.frames);
        int c = HOMESPUN[who % HOMESPUN.length];
        homespun.set((c >> 16 & 255) / 255f * 0.7f + hue.r * 0.3f, (c >> 8 & 255) / 255f * 0.7f + hue.g * 0.3f, (c & 255) / 255f * 0.7f + hue.b * 0.3f, 1f);
        stand(mesh(Bodies.PEOPLE + body.ordinal() * 16 + Figure.Item.NONE.ordinal(), anim.ordinal(), f, anim.frames, level), x, land.heightAt(x, z), z, g.way, MAN, false, homespun, 1f);
    }

    /** Someone who belongs to no village: a merchant, a sage, a robber. */
    void stranger(Object who, Figure.Body body, Figure.Item item, float x, float z, ColorRGBA hue) {
        Gone g = all.get(who);
        double heading = g == null ? 0 : Math.hypot(x - g.x, z - g.z) > 1e-4 ? Math.atan2(z - g.z, x - g.x) : Math.atan2(Math.cos(g.way), Math.sin(g.way));
        g = follow(who, x, z, heading);
        tread(g, x, z, Footprints.SHOE, 0.50f, 0.07f, 0.125f);
        Figure.Anim anim = g.speed > 0.12f ? Figure.Anim.WALK : Figure.Anim.IDLE;
        int f = moment(anim, g.speed > 0.12f ? g.ticks * STRIDE : g.idle * 2f, g);
        stand(mesh(Bodies.PEOPLE + body.ordinal() * 16 + item.ordinal(), anim.ordinal(), f, anim.frames, level), x, land.heightAt(x, z), z, g.way, MAN, false, hue, 1f);
    }

    /** A beast of burden that goes behind its master, {@code back} tiles. */
    void burden(Object master, int kind, float back, ColorRGBA hue) {
        Gone g = all.get(master);
        if (g == null) {
            return;
        }
        float x = g.x - (float) Math.sin(g.way) * back, z = g.z - (float) Math.cos(g.way) * back;
        for (int k = (int) ((g.ticks - g.step) / 0.40f) + 1; g.step > 0f && k * 0.40f <= g.ticks; k++) {
            prints.step(x, z, g.way, Footprints.HOOF, 0.09f, 0.085f, (k & 1) == 0);
        }
        Animals.Anim anim = g.speed > 0.12f ? Animals.Anim.WALK : Animals.Anim.IDLE;
        beast(kind, anim, g.speed > 0.12f ? g.ticks * 5f : g.idle * 2f, x, z, g.way, BEAST * 1.02f, hue);
    }

    // ------------------------------------------------------------------ beasts

    /** @param s where it is shown, and what it does there */
    void animal(Animal a, Herds.Seat s) {
        float x = s.x, z = s.z;
        Gone g = follow(a, x, z, s.heading);
        boolean moves = s.does == null && g.speed > 0.10f;
        long own = a.shapeSeed;
        boolean paws = a.species == Species.WOLF || a.species == Species.HARE;
        tread(g, x, z, paws ? Footprints.PAW : Footprints.CLOVEN, a.species == Species.DEER ? 0.30f : 0.22f, 0.05f, (a.species == Species.HARE ? 0.045f : a.species == Species.DEER ? 0.075f : 0.06f) * (0.5f + 0.5f * (float) a.displayScale()));
        float size = BEAST * (float) a.displayScale();
        boolean young = a.displayScale() < 0.9;
        if (a.species == Species.HARE) {
            hare(g, x, z, moves, size);
            return;
        }
        int kind = a.species == Species.WOLF ? Bodies.WOLF
                : a.species == Species.DEER ? young ? Bodies.FAWN : (own & 3) == 0 ? Bodies.STAG : Bodies.HIND
                : young ? Bodies.LAMB : (own & 7) == 0 ? Bodies.RAM : (own & 7) == 1 ? Bodies.BROWN : Bodies.SHEEP;
        if (kind == Bodies.FAWN || kind == Bodies.LAMB) {
            size = BEAST * (0.75f + 0.25f * (float) a.displayScale());
        }
        boolean runs = g.speed > (a.species == Species.SHEEP ? 1.4f : 2.1f);
        Animals.Anim anim = moves ? runs ? Animals.Anim.RUN : Animals.Anim.WALK : s.does == null ? Animals.Anim.IDLE : s.does;
        if (moves && runs && seconds > 0f && a.species != Species.WOLF && passed((g.ticks - g.step) * 3.4f, g.ticks * 3.4f, 0f, STROKE)) {
            hear(Sfx.Cue.HOOVES, x, z, a.species == Species.DEER ? 1f : 0.6f);
        }
        if (anim == Animals.Anim.IDLE || moves) {
            boolean deer = a.species == Species.DEER;
            breathe(g, x, z, (deer ? 1.05f : 0.62f) * size, (deer ? 0.62f : 0.55f) * size, 0.9f);
        }
        beast(kind, anim, moves ? g.ticks * (runs ? 3.4f : TROT) : s.ticks, x, z, g.way, size, null);
    }

    private static final Object FOX = new Object();

    /** A fox on its round; it leaves a trail. */
    void fox(float x, float z, float way, boolean runs) {
        Gone g = follow(FOX, x, z, Math.PI / 2 - way);
        tread(g, x, z, Footprints.PAW, 0.24f, 0.03f, 0.042f);
        beast(Bodies.DOG + Bodies.FOX, runs ? Animals.Anim.RUN : Animals.Anim.WALK, g.ticks * (runs ? 3.4f : TROT), x, z, g.way, BEAST * 0.80f, null);
    }

    /** A dog of the village. */
    void dog(int coat, Animals.Anim anim, float ticks, float x, float z, float way) {
        beast(Bodies.DOG + coat, anim, ticks, x, z, way, BEAST * 0.92f, null);
    }

    /** Breath in the frost: {x, y, z, how big, its own number}, for whoever draws it. */
    final java.util.List<float[]> breaths = new java.util.ArrayList<>();
    boolean frosty;

    private void breathe(Gone g, float x, float z, float up, float ahead, float big) {
        if (frosty && level <= Bodies.MID) {
            breaths.add(new float[]{x + ahead * (float) Math.sin(g.way), land.heightAt(x, z) + up, z + ahead * (float) Math.cos(g.way), big, (System.identityHashCode(g) & 1023) / 1023f, g.way});
        }
    }

    /** One of the herd in a pen: it grazes where it stands. */
    void tame(float x, float z, float way, float time, int which) {
        beast(which % 5 == 3 ? Bodies.BROWN : Bodies.SHEEP, which % 3 == 0 ? Animals.Anim.IDLE : Animals.Anim.GRAZE, time * 2.2f + which * 3.7f, x, z, way, BEAST * 0.92f, null);
    }

    private void beast(int kind, Animals.Anim anim, float ticks, float x, float z, float way, float size, ColorRGBA hue) {
        int n = kind < Bodies.MULE && (anim == Animals.Anim.WALK || anim == Animals.Anim.RUN) ? 32 : anim.frames, f;
        if (anim == Animals.Anim.GRAZE) {
            float t = ticks < 4f ? Math.max(0f, ticks) : 4f + (ticks - 4f) % (anim.cycle - 4f);
            f = Math.min(n - 1, (int) (t * n / anim.cycle));
        } else {
            f = Math.floorMod((int) Math.floor(ticks * n / anim.cycle), n);
        }
        stand(mesh(kind, anim.ordinal(), f, n, level == Bodies.TINY && kind < Bodies.MULE ? Bodies.FAR : level), x, land.heightAt(x, z), z, way, size, true, hue, 1f);
    }

    private Mesh hareSits, hareRuns;

    private void hare(Gone g, float x, float z, boolean moves, float size) {
        if (hareSits == null) {
            hareSits = hare(false);
            hareRuns = hare(true);
        }
        float hop = moves ? Math.abs((float) Math.sin(g.ticks * 2.4f)) : 0f;
        stand(hop > 0.25f ? hareRuns : hareSits, x, land.heightAt(x, z) + hop * 0.20f, z, g.way, 0.62f * size, true, null, 1f);
    }

    /** Small enough to be made of a few round pieces. */
    private static Mesh hare(boolean stretched) {
        Carpentry c = new Carpentry();
        float[] fur = Carpentry.dye(0xB8A07A, 0.95f), dark = Carpentry.dye(0x8C7656, 1f), pale = Carpentry.dye(0xE8E0D0, 1f);
        float back = stretched ? 0.34f : 0.20f, high = stretched ? 0.30f : 0.26f;
        c.log(0f, high, -back, 0f, high + 0.02f, 0.08f, 0.15f, 0.14f, Carpentry.CAP, 0.3f, fur, 0f, 0f, 0f);
        c.log(0f, high, 0.06f, 0f, high + 0.05f, back + 0.02f, 0.14f, 0.09f, Carpentry.CAP, 0.4f, fur, 0f, 0f, 0f);
        Wayside.ball(c, 0f, high, -back, 0.155f, 0xAC9470);
        Wayside.ball(c, 0f, high + 0.15f, back + 0.10f, 0.095f, 0xBCA47E);
        Wayside.ball(c, 0f, high + 0.04f, -back - 0.15f, 0.055f, 0xEEE8DA);
        for (int e = -1; e <= 1; e += 2) {
            c.log(0.035f * e, high + 0.21f, back + 0.07f, 0.055f * e, high + 0.43f, back - 0.06f, 0.026f, 0.014f, Carpentry.CAP, 0.5f, dark, 0f, 0f, 0f);
            c.log(0.08f * e, high - 0.06f, back - 0.05f, 0.08f * e, 0.01f, back + (stretched ? 0.18f : 0.04f), 0.032f, 0.026f, Carpentry.CAP, 0.5f, pale, 0f, 0f, 0f);
            c.log(0.10f * e, high - 0.05f, -back, 0.10f * e, 0.02f, -back + (stretched ? -0.22f : 0.14f), 0.055f, 0.034f, Carpentry.CAP, 0.5f, fur, 0f, 0f, 0f);
        }
        return c.mesh();
    }

    // ----------------------------------------------------------------- showing

    private final Quaternion way = new Quaternion(), tip = new Quaternion();

    private void stand(Mesh m, float x, float y, float z, float turned, float size, boolean slopes, ColorRGBA hue, float there) {
        way.fromAngleNormalAxis(turned, Vector3f.UNIT_Y);
        if (slopes && level < Bodies.TINY) {
            float fx = (float) Math.sin(turned), fz = (float) Math.cos(turned), d = 0.3f * size;
            float rise = (land.heightAt(x + fx * d, z + fz * d) - land.heightAt(x - fx * d, z - fz * d)) / (2f * d);
            way.multLocal(tip.fromAngleNormalAxis(-(float) Math.atan(rise) * 0.85f, Vector3f.UNIT_X));
        }
        if (bow > 0.004f) {
            way.multLocal(tip.fromAngleNormalAxis(bow, Vector3f.UNIT_X));
        }
        float r = 1f, g = 1f, b = 1f;
        if (hue != null) {
            float grey = (hue.r + hue.g + hue.b) / 3f;
            r = dyed(hue.r, grey);
            g = dyed(hue.g, grey);
            b = dyed(hue.b, grey);
        }
        // What is of the village's colour is told by its hue alone; see Timber.frag.
        ColorRGBA of = clan == null ? hue : clan;
        float told = 1f;
        if (of != null) {
            java.awt.Color.RGBtoHSB((int) (of.r * 255f), (int) (of.g * 255f), (int) (of.b * 255f), hsb);
            told = 2f + hsb[0];
        }
        crowd.add(m, x, y, z, size, way.getX(), way.getY(), way.getZ(), way.getW(), r, g, b, hue == null ? 0f : 1f, there, 0f, told, 1f);
    }

    private static float dyed(float c, float grey) {
        return Smoke.linear(c + (grey - c) * 0.24f) * 1.65f + 0.010f;
    }

    private static long key(int kind, int anim, int f, int level) {
        return ((kind * 128L + anim) * 64 + f) * 4 + level;
    }

    /** One moment out of {@code n}, or the nearest thing there is to it while it is being made. */
    private Mesh mesh(int kind, int anim, int f, int n, int level) {
        long key = key(kind, anim, f, level);
        Mesh m = book.get(key);
        if (m != null) {
            return m;
        }
        if (level >= Bodies.FAR) {
            return book.now(key, hands -> Bodies.make(hands, kind, anim, f, n, level));
        }
        book.want(key, hands -> Bodies.make(hands, kind, anim, f, n, level));
        for (int off = 1; off <= 4; off++) {
            m = f - off >= 0 ? book.get(key(kind, anim, f - off, level)) : null;
            if (m == null && f + off < n) {
                m = book.get(key(kind, anim, f + off, level));
            }
            if (m != null) {
                return m;
            }
        }
        for (int plain = level + 1; plain <= Bodies.FAR; plain++) {
            m = book.get(key(kind, anim, f, plain));
            if (m != null) {
                return m;
            }
        }
        int plain = level == Bodies.NEAR && ++made <= 5 ? Bodies.MID : Bodies.FAR;
        return book.now(key(kind, anim, f, plain), hands -> Bodies.make(hands, kind, anim, f, n, plain));
    }
}
