package pl.aevum.render;

import java.util.List;
import java.util.Random;
import pl.aevum.audio.Ambience;
import pl.aevum.audio.Sfx;
import pl.aevum.audio.Soundscape;
import pl.aevum.render.solid.SolidWorld;
import pl.aevum.render.solid.Wind;
import pl.aevum.sim.Animal;
import pl.aevum.sim.Building;
import pl.aevum.sim.Crop;
import pl.aevum.sim.Simulation;
import pl.aevum.sim.Species;
import pl.aevum.sim.Tree;
import pl.aevum.sim.Tribe;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

/**
 * What is to be heard from where one looks.
 *
 * A few times a second the land in view is looked over for what it is made
 * of: how much of a shore there is and on which side, how deep in a wood one
 * is, how far off the nearest village. And every blow of an axe, every step
 * and every bleat is heard at the moment it is seen, from where it is seen.
 * Nothing is asked of the simulation but what is there, and nothing in it is
 * changed.
 */
final class Hearing {

    /** Tiles of half a view at which all there is to hear is heard, and at which hardly anything is. */
    private static final float NEAR = 8f, FAR = 235f;
    /** Quieter than this is not worth a voice. */
    private static final float FAINT = 0.10f;
    /** Least time between two strokes of any kind, and between two of the same kind, in seconds. */
    private static final float GAP = 0.07f, SAME = 0.16f;
    private static final Sfx.Cue[] CUES = Sfx.Cue.values();

    /** How high the land lies, as it is drawn. */
    interface Heights {
        float at(float x, float z);
    }

    private final Soundscape sound;
    private final Heights land;
    private final Random rng = new Random();
    private final float[] rest = new float[CUES.length];
    private final float[] echo = new float[Sfx.REFLECTIONS * 3];
    private float x, z, view, wide = 1.78f, gap, survey, bleat = 3f, howl = 8f, roar = 8f, caw = 20f, creak = 2f, talk = 3f, oldNight;
    private float dawn;
    private Animal lastSheep, lastWolf;
    private boolean answered;

    Hearing(Soundscape sound, Heights land) {
        this.sound = sound;
        this.land = land;
    }

    /** How much of what goes on at a place is heard, 0..1. */
    private float near(float ax, float az) {
        float d = (float) Math.hypot(ax - x, az - z), reach = Math.max(9f, view * 1.4f);
        if (d >= reach) {
            return 0f;
        }
        float k = 1f - d / reach;
        // Further out, everything is quieter: one is up in the sky.
        return k * k * (0.45f + 0.55f * Math.min(1f, 34f / view));
    }

    /** From which side: to the right of the screen is less x and more z. */
    private float pan(float ax, float az) {
        return Math.max(-1f, Math.min(1f, ((az - z) - (ax - x)) * 0.70710678f / Math.max(6f, view * 0.9f)));
    }

    private boolean say(Sfx.Cue cue, float ax, float az, float gain) {
        float n = near(ax, az);
        if (n <= FAINT * 0.6f) {
            return false;
        }
        // Voices carry: they fall off more slowly than the tap of a tool.
        Sfx.play(cue, (float) Math.sqrt(n) * gain, pan(ax, az));
        return true;
    }

    private float honk;

    /** Geese go over; one calls, and after a while another. */
    void geese(float ax, float az) {
        if (honk <= 0f) {
            honk = 1.2f + 3.5f * rng.nextFloat();
            say(Sfx.Cue.HONK, ax, az, 0.55f + 0.3f * rng.nextFloat());
        }
    }

    /** A rocket has gone up there. */
    void rocket(float ax, float az) {
        Sfx.play(Sfx.Cue.ROCKET, Math.max(0.35f, (float) Math.sqrt(near(ax, az))), pan(ax, az));
    }

    void update(float tpf, Simulation sim, World world, SolidWorld solid, SolidWorld.Sky sky, float aspect, boolean paused) {
        // Where the middle of the screen meets the ground.
        float h = Math.max(0f, land.at(sky.x, sky.z));
        x = sky.x - h * 0.75f;
        z = sky.z - h * 0.75f;
        view = sky.view;
        wide = aspect;
        Ambience beds = sound.ambience();
        beds.setCloseness(Math.max(0f, Math.min(1f, 1f - (float) (Math.log(view / NEAR) / Math.log(FAR / NEAR)))));
        Wind wind = solid.wind();
        beds.setWind(wind.strength(), wind.gustAt(x, z));
        // Dawn is a night that is going.
        float going = tpf > 0f && !paused ? (oldNight - sky.night) / tpf : 0f;
        if (!paused) {
            oldNight = sky.night;
        }
        boolean breaks = going > 0.002f && sky.night > 0.03f || sky.night < 0.1f && sky.day < 0.18f;
        dawn += ((breaks ? 1f : 0f) - dawn) * Math.min(1f, tpf * 0.5f);
        sound.night(sky.night, dawn);
        boolean snowy = sky.blizzard > sky.rain;
        sound.weather(Simulation.Season.values()[Math.min(3, (int) sky.year)], snowy ? sky.blizzard : sky.rain, snowy);
        Sfx.setMuffle(Math.max(sky.blizzard, 0.35f * sky.snow));
        beds.setDrip(sky.rain > 0.2f ? 0f : Math.max(solid.puddles(), 1.2f * solid.thaw()));
        survey -= tpf;
        if (survey <= 0f) {
            survey = 0.4f;
            place(sim, world, solid, beds);
            walls();
            danger(sim);
        }
        strokes(tpf, solid, world, sky);
        if (!paused && !sound.isTitleMode()) {
            honk -= tpf;
            beds.setHush(solid.dread());
            beasts(tpf, sim, solid, sky);
            moorings(tpf, solid.boats(), sky);
            for (float[] v : solid.yardVoices()) {
                say(v[0] < 0.5f ? Sfx.Cue.CLUCK : Sfx.Cue.BARK, v[1], v[2], v[0] < 0.5f ? 0.55f : 0.7f);
            }
            talk -= tpf;
            List<float[]> awake = solid.awake();
            if (talk <= 0f && !awake.isEmpty()) {
                // Of an evening there are voices behind the lit windows, close by.
                float[] home = awake.get(rng.nextInt(awake.size()));
                talk = 1f;
                if (view < 22f && near(home[0], home[1]) > 0.18f) {
                    say(Sfx.Cue.TALK, home[0], home[1], 0.8f);
                    talk = 4f + 6f * rng.nextFloat();
                }
            }
        }
    }

    // ------------------------------------------------------------- the country

    private static boolean wet(World world, int tx, int tz) {
        return !world.inBounds(tx, tz) || world.isWater(tx, tz);
    }

    /** Looks over the ground in view for what it should sound like. */
    private void place(Simulation sim, World world, SolidWorld solid, Ambience beds) {
        int n = 9, total = 0;
        float shore = 0f, lakes = 0f, heights = 0f, open = 0f, woodland = 0f;
        float ps = 0f, pr = 0f, ph = 0f, po = 0f, pw = 0f;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                float a = i / (n - 1f) * 2f - 1f, b = j / (n - 1f) * 2f - 1f;
                float across = a * view * wide * 0.9f * 0.70710678f, along = b * view * 1.2f * 0.70710678f;
                int tx = (int) Math.floor(x - across + along), tz = (int) Math.floor(z + across + along);
                if (!world.inBounds(tx, tz)) {
                    continue;
                }
                total++;
                if (world.isWater(tx, tz)) {
                    boolean bank = !wet(world, tx + 3, tz) || !wet(world, tx - 3, tz) || !wet(world, tx, tz + 3) || !wet(world, tx, tz - 3);
                    // Waves break on a shore; narrow water, with land on both sides of it, only laps and runs.
                    boolean narrow = !wet(world, tx + 7, tz) && !wet(world, tx - 7, tz) || !wet(world, tx, tz + 7) && !wet(world, tx, tz - 7);
                    if (narrow) {
                        lakes += 1f;
                        pr += a;
                    } else {
                        float s = bank ? 1f : 0.12f;
                        shore += s;
                        ps += a * s;
                    }
                    continue;
                }
                Biome kind = world.biomeAt(tx, tz);
                float bare = kind == Biome.MOUNTAIN || kind == Biome.SNOW ? 1f : kind == Biome.HILL ? 0.35f : 0f;
                float wood = kind == Biome.FOREST ? 0.45f : 0f;
                woodland += wood;
                pw += a * wood;
                heights += bare;
                ph += a * bare;
                float field = Math.max(0f, 1f - bare - wood * 1.6f);
                open += field;
                po += a * field;
            }
        }
        if (total == 0) {
            beds.setPlace(0f, 0f, 0f, 0f, 0f);
            beds.setMarket(0f, 0f);
            beds.setLand(0f, 0f, 0f, 0f, 0f, 0f, 0f);
            return;
        }
        // The trees that are there, not what the map calls a wood.
        float trees = 0f, pt = 0f, firs = 0f, under = 0f, reach = Math.max(10f, view);
        for (Tree t : sim.getTrees()) {
            if (t.dead || Math.abs(t.x - x) > reach || Math.abs(t.y - z) > reach) {
                continue;
            }
            float big = (float) Math.min(1.0, t.size);
            trees += big;
            pt += big * pan(t.x, t.y);
            if (solid.conifer(t)) {
                firs += big;
            }
            if (Math.abs(t.x - x) < 7f && Math.abs(t.y - z) < 7f) {
                under += big;
            }
        }
        float thick = Math.min(1f, trees / (reach * reach * 4f) * 14f), k = 1f / total;
        float woods = Math.min(1f, 0.25f * Math.min(1f, woodland * k * 1.6f) + thick), side = trees > 0f ? pt / trees : pw / Math.max(1e-3f, woodland);
        Sfx.setForest(Math.min(1f, under / 22f));
        // The village nearest the middle, a market, ripe corn, and what burns.
        float mx = 0f, mz = 0f, village = 0f, pv = 0f, market = 0f, pm = 0f, camp = 0f, feast = 0f, pf = 0f;
        for (Building b : sim.getBuildings()) {
            if (b.progress < 1.0 || b.abandonedAt >= 0) {
                continue;
            }
            float d = (float) Math.hypot(b.x - x, b.y - z), v = 1f - d / Math.max(17f, view * 1.4f);
            if (v <= 0f) {
                continue;
            }
            if (v > village) {
                village = v;
                pv = pan(b.x, b.y);
            }
            if (b.type == Building.Type.MARKET && v > market) {
                market = v;
                mx = b.x;
                mz = b.y;
                pm = pan(b.x, b.y);
            } else if (b.type == Building.Type.BONFIRE && !b.unlit) {
                camp = Math.max(camp, near(b.x, b.y));
            } else if (b.type == Building.Type.TAVERN && oldNight > 0.4f && v > feast) {
                // Of an evening there is music at the tavern.
                feast = v * v;
                pf = pan(b.x, b.y);
            }
        }
        float corn = 0f, pc = 0f;
        for (Crop c : sim.getCrops()) {
            float v = c.dead || c.growth < 0.55 ? 0f : 1f - (float) Math.hypot(c.x - x, c.y - z) / Math.max(14f, view * 1.3f);
            if (v > 0f) {
                v *= 0.05f;
                corn += v;
                pc += v * pan(c.x, c.y);
            }
        }
        // Reeds in the wind are as dry as corn.
        for (float[] r : solid.shore(false)) {
            float v = 0.07f * near(r[1], r[3]);
            if (v > 0f) {
                corn += v;
                pc += v * pan(r[1], r[3]);
            }
        }
        // The swell breaks on what stands in its way.
        float crags = 0f;
        for (float[] r : solid.shore(true)) {
            crags += near(r[1], r[3]);
        }
        float burns = 0f, pb = 0f, loud = 0f;
        for (float[] f : sim.burning) {
            float v = near(f[0], f[1]);
            burns += v;
            pb += v * pan(f[0], f[1]);
            loud = Math.max(loud, v);
        }
        beds.setBlaze(Math.min(1f, loud * 1.3f * (1f + 0.12f * Math.min(4f, burns))), burns > 0f ? pb / burns : 0f);
        beds.setCorn(Math.min(1f, corn), corn > 0f ? pc / corn : 0f);
        beds.setCamp(camp * 0.8f);
        if (market > 0f) {
            // As loud as there are people at it.
            int buyers = 0;
            for (pl.aevum.npc.Npc who : sim.getNpcs()) {
                if (!who.dead && Math.abs(who.x - mx) < 7 && Math.abs(who.y - mz) < 7) {
                    buyers++;
                }
            }
            market *= 0.25f + 0.75f * Math.min(1f, buyers / 9f);
        }
        beds.setMarket(market * (1f - oldNight), pm);
        beds.setFeast(feast * 0.7f, pf);
        pl.aevum.audio.Soundtrack.giveWay(feast * 0.7f);
        beds.setLand(woods * (trees > 0f ? firs / trees : 0.4f), side, Math.min(1f, heights * k * 1.5f), ph / Math.max(1e-3f, heights),
                Math.min(1f, open * k * 1.3f), po / Math.max(1e-3f, open), Math.min(1f, heights * k * 2f + crags * 0.5f));
        beds.setPlacePans(ps / Math.max(1e-3f, shore), pr / Math.max(1e-3f, lakes), side, pr / Math.max(1e-3f, lakes), pv);
        // Frogs sit where there is still water with land about it.
        beds.setPlace(Math.min(1f, shore * k * 3f), Math.min(1f, lakes * k * 3f), woods, Math.min(0.7f, lakes * k * 2.5f), village);
    }

    /** Slopes that stand about the middle of the view send a sharp sound back. */
    private void walls() {
        float here = land.at(x, z), best = 0f;
        java.util.Arrays.fill(echo, 0f);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            for (float d = 8f; d <= 40f; d += 4f) {
                float ax = x + (float) Math.cos(a) * d, az = z + (float) Math.sin(a) * d, up = land.at(ax, az) - here;
                float gain = Math.min(0.5f, Math.max(0f, up - 2.5f) * 0.11f) * (1f - d / 55f);
                if (gain > best) {
                    best = gain;
                    // One wall for the whole of it: there and back, in tiles of some three paces.
                    echo[0] = 0.10f + d * 0.018f;
                    echo[1] = gain;
                    echo[2] = pan(ax, az);
                }
            }
        }
        if (best > 0.15f) {
            // And once more from somewhere behind it.
            echo[3] = echo[0] * 1.9f;
            echo[4] = best * 0.4f;
            echo[5] = -echo[2] * 0.6f;
        }
        Sfx.setEcho(echo);
        sound.ambience().setWalls(echo[1], echo[2]);
    }

    private void danger(Simulation sim) {
        float most = 0f;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null) {
                continue;
            }
            float n = near((float) t.homeX, (float) t.homeY);
            if (t.warbandOut || t.mustering) {
                most = Math.max(most, 0.25f + 0.35f * n);
            }
            if (t.threatened) {
                most = Math.max(most, 0.15f + 0.55f * n);
            }
        }
        sound.threat(most);
    }

    // --------------------------------------------------------- what is seen done

    /** The loudest few of the blows and steps that have just been seen. */
    private void strokes(float tpf, SolidWorld solid, World world, SolidWorld.Sky sky) {
        gap = Math.max(0f, gap - tpf);
        for (int i = 0; i < rest.length; i++) {
            rest[i] = Math.max(0f, rest[i] - tpf);
        }
        // Steps are for close by; the blow of an axe carries.
        float close = Math.max(0f, Math.min(1f, (32f - view) / 19f));
        float[] best = null;
        float loudest = FAINT;
        for (float[] s : solid.heard()) {
            int cue = (int) s[0];
            boolean step = cue == Sfx.Cue.STEP.ordinal();
            float n = near(s[1], s[2]) * s[3] * (step ? close : 1f);
            if (cue == Sfx.Cue.CLASH.ordinal()) {
                sound.fight(n);
            }
            if (n > loudest && rest[cue] <= 0f) {
                loudest = n;
                best = s;
            }
        }
        if (best == null || gap > 0f) {
            return;
        }
        Sfx.Cue cue = CUES[(int) best[0]];
        Sfx.play(cue != Sfx.Cue.STEP ? cue : sky.snow < 0.3f && solid.littered(best[1], best[2]) ? Sfx.Cue.STEP_LEAVES : tread(world, best[1], best[2], sky), loudest, pan(best[1], best[2]));
        gap = GAP;
        // A field full of hoes is a rhythm, not a rattle. The hammer's voice is four blows long.
        rest[cue.ordinal()] = cue == Sfx.Cue.HOE ? 0.38f : cue == Sfx.Cue.HAMMER ? 1.3f : SAME;
    }

    /** Boats lift on their ropes, now one and now another; not when they are frozen in. */
    private void moorings(float tpf, List<float[]> boats, SolidWorld.Sky sky) {
        creak -= tpf;
        if (creak > 0f) {
            return;
        }
        creak = 1.6f + 2.6f * rng.nextFloat();
        if (!boats.isEmpty() && sky.ice < 0.4f) {
            for (int i = 0; i < 6; i++) {
                float[] b = boats.get(rng.nextInt(boats.size()));
                if (near(b[1], b[3]) > FAINT) {
                    say(rng.nextFloat() < 0.6f ? Sfx.Cue.LAP : Sfx.Cue.HULL, b[1], b[3], 0.55f + 0.35f * Math.max(sky.rain, sky.blizzard));
                    return;
                }
            }
        }
    }

    private static Sfx.Cue tread(World world, float ax, float az, SolidWorld.Sky sky) {
        int tx = (int) Math.floor(ax), tz = (int) Math.floor(az);
        if (wet(world, tx, tz)) {
            return Sfx.Cue.STEP_WATER;
        }
        if (sky.snow > 0.35f) {
            return Sfx.Cue.STEP_SNOW;
        }
        Biome b = world.biomeAt(tx, tz);
        return b == Biome.MOUNTAIN || b == Biome.HILL ? Sfx.Cue.STEP_STONE : sky.rain > 0.4f ? Sfx.Cue.STEP_MUD : Sfx.Cue.STEP;
    }

    // --------------------------------------------------------------- the beasts

    private void beasts(float tpf, Simulation sim, SolidWorld solid, SolidWorld.Sky sky) {
        bleat -= tpf;
        howl -= tpf;
        roar -= tpf;
        caw -= tpf;
        if (bleat <= 0f) {
            // One calls, whichever it is, and then there is quiet for as long as it happens to be;
            // only now and then does another answer it.
            int[] heard = new int[1];
            Animal who = one(sim, Species.SHEEP, heard);
            bleat = 2f;
            if (who != null && who != lastSheep | heard[0] == 1) {
                boolean lamb = who.displayScale() < 0.9;
                float[] at = solid.shown(who);
                float n = near(at[0], at[1]), own = (who.shapeSeed >>> 7 & 255) / 255f;
                Sfx.play(lamb ? Sfx.Cue.LAMB : Sfx.Cue.BLEAT, (float) Math.sqrt(n) * (0.55f + 0.45f * rng.nextFloat()), pan(at[0], at[1]), 0.84f + 0.34f * own);
                lastSheep = who;
                float mean = Math.max(9f, 46f / heard[0]);
                bleat = heard[0] > 1 && rng.nextInt(5) == 0 ? 1.6f + 1.6f * rng.nextFloat() : 3.5f - mean * (float) Math.log(1f - 0.95f * rng.nextFloat());
            }
        }
        if (howl <= 0f) {
            Animal who = sky.night > 0.5f ? any(sim, Species.WOLF) : null;
            howl = 3f;
            if (answered && who == lastWolf) {
                // There is no other to answer.
                who = null;
                answered = false;
            }
            if (who != null) {
                // A howl goes over the whole land.
                float[] at = solid.shown(who);
                solid.howl(who);
                Sfx.play(Sfx.Cue.HOWL, Math.max(0.16f, (float) Math.sqrt(near(at[0], at[1]))), pan(at[0], at[1]), 0.88f + 0.26f * (who.shapeSeed >>> 7 & 255) / 255f);
                // Now and then another of them takes it up.
                answered = !answered && rng.nextInt(2) == 0;
                howl = answered ? 2.2f + 2f * rng.nextFloat() : 14f + 26f * rng.nextFloat();
                lastWolf = who;
            }
        }
        if (roar <= 0f) {
            // Stags roar in autumn, most of all at night and at daybreak.
            Animal who = sky.year >= 2f && sky.year < 2.9f ? one(sim, Species.DEER, new int[1]) : null;
            roar = 4f;
            if (who != null && rng.nextFloat() < 0.25f + 0.75f * Math.max(sky.night, dawn)) {
                float[] at = solid.shown(who);
                Sfx.play(Sfx.Cue.STAG, 0.9f * (float) Math.sqrt(near(at[0], at[1])), pan(at[0], at[1]), 0.90f + 0.2f * (who.shapeSeed >>> 7 & 255) / 255f);
                roar = 12f + 18f * rng.nextFloat();
            }
        }
        if (caw <= 0f) {
            caw = 16f + 24f * rng.nextFloat();
            for (float[] g : sim.graves) {
                if (near(g[0], g[1]) > 0.2f && sky.night < 0.5f) {
                    say(Sfx.Cue.CAW, g[0], g[1], 1f);
                    break;
                }
            }
        }
    }

    /** One of a kind within hearing, each as likely as the next. */
    private Animal one(Simulation sim, Species kind, int[] heard) {
        Animal who = null;
        for (Animal a : sim.getAnimals()) {
            if (!a.dead && a.species == kind && near((float) a.x, (float) a.y) > FAINT && rng.nextInt(++heard[0]) == 0) {
                who = a;
            }
        }
        return who;
    }

    private Animal any(Simulation sim, Species kind) {
        int n = 0;
        Animal who = null;
        for (Animal a : sim.getAnimals()) {
            if (!a.dead && a.species == kind && rng.nextInt(++n) == 0) {
                who = a;
            }
        }
        return who;
    }
}
