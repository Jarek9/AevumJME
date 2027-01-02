package pl.aevum.render.solid;

import com.jme3.app.SimpleApplication;
import com.jme3.collision.Collidable;
import com.jme3.collision.CollisionResults;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pl.aevum.npc.Npc;
import pl.aevum.render.solid.bake.Figure;
import pl.aevum.sim.Animal;
import pl.aevum.sim.Building;
import pl.aevum.sim.Crop;
import pl.aevum.sim.Flora;
import pl.aevum.sim.ResourceNode;
import pl.aevum.sim.Simulation;
import pl.aevum.sim.Tree;
import pl.aevum.sim.Tribe;
import pl.aevum.world.World;

/**
 * The land and all that stands or goes about on it, as solid things in one
 * light: ground and water, trees and corn, houses, people and beasts, fire
 * and smoke, and the shadows the sun throws of them.
 *
 * It only looks at the simulation. RenderAppState tells it once a picture
 * what hour and what weather it is, and where one is looking.
 */
public final class SolidWorld {

    /** What has to be known of the land, and of what is in view. */
    public interface Land {
        float heightAt(float x, float z);

        boolean seen(float x, float z, float margin);

        /** Whether the trees have been felled there to make room for a village. */
        boolean cleared(float x, float z);

        ColorRGBA hue(int tribe);
    }

    /** The hour, the season and the weather, as they are drawn. */
    public static final class Sky {
        /** The light on everything, as the screen shows it. */
        public final ColorRGBA light = new ColorRGBA(1f, 1f, 1f, 1f);
        public float night, snow, rain, blizzard, drought, ice;
        /** 0 dawn .. 1 dusk while it is day; and the year, 0 spring .. 4. */
        public float day, year;
        /** The time of day, 0 midnight .. 1; nought where there is none. */
        public float hour;
        /** Half the height of the view in tiles, and what it is centred on. */
        public float view, x, z;
        /** Seconds since the last picture; and of those, how many the world went on. */
        public float seconds, lived;
        /** How many times faster than that the world goes. */
        public float rate = 1f;
    }

    /** Nobody points at anything in it: what is under the cursor is worked out from the heights. */
    private final Node node = new Node("solid") {
        @Override
        public int collideWith(Collidable other, CollisionResults results) {
            return 0;
        }
    };
    private final Land land;
    private final Ground ground;
    private final SimpleApplication app;
    private final Precipitation falling;
    private Sunlight sun;
    private Hollows hollows;
    private final Vector3f sunTone = new Vector3f(), skyTone = new Vector3f();
    private Reflections mirror;
    private final Crowd still, swaying, alive;
    private final Village village = new Village();
    private final Folk folk;
    private final Aloft aloft;
    private final Wonders wonders;
    private final Glow glow;
    private final Scenery scenery;
    private final Footprints prints;
    private final Ripples ripples;
    private final Haze haze;
    private final Yard yard;
    private final Aftermath aftermath;
    private final Craft craft;
    private final Works works;
    private final Herds herds;
    private final Wilds wilds;
    private final Manners manners;
    private final Children children;
    private final Smoke smoke;
    private final Flames flames;
    private final Wind wind;
    private final Map<Integer, Mesh> meshes = new HashMap<>();
    private final Vector4f[] fires = new Vector4f[8];
    private final List<float[]> lit = new ArrayList<>();
    private final Dots dots;
    private float time, wet, puddle;
    private int trod;
    private float tread;

    /** Dots of the screen to a tile. */
    private interface Dots {
        float of(float view);
    }

    public SolidWorld(SimpleApplication app, Land land) {
        this.app = app;
        this.land = land;
        ground = new Ground(app.getAssetManager());
        node.attachChild(ground.geometry());
        still = new Crowd(node, Crowd.timber(app.getAssetManager(), false));
        swaying = new Crowd(node, Crowd.timber(app.getAssetManager(), true));
        alive = new Crowd(node, Crowd.living(app.getAssetManager()));
        prints = new Footprints(app.getAssetManager(), land, ground);
        node.attachChild(prints.geometry());
        ripples = new Ripples(app.getAssetManager());
        node.attachChild(ripples.geometry());
        folk = new Folk(alive, land, prints, ripples);
        yard = new Yard(land, folk, still, alive, swaying);
        aloft = new Aloft(alive);
        smoke = new Smoke(app.getAssetManager());
        haze = new Haze(app.getAssetManager(), land);
        node.attachChild(haze.geometry());
        flames = new Flames(app.getAssetManager());
        scenery = new Scenery(land, ground, still, swaying);
        glow = new Glow(app.getAssetManager());
        node.attachChild(glow.geometry());
        wonders = new Wonders(flames, smoke, still, (x, y, z, reach, strong) -> light(x, y, z, reach, strong * (0.35f + 0.65f * sky.night)));
        craft = new Craft(land, still, flames, smoke);
        works = new Works(land, still, swaying, aloft, craft, ground);
        herds = new Herds(land, yard);
        manners = new Manners(folk);
        folk.manners = manners;
        children = new Children(land, folk, yard, manners, still);
        children.splash = (x, y, z) -> {
            for (int k = 0; k < 3; k++) {
                craft.puff(x, y, z, 0.96f, 0.9f, 0.5f);
            }
        };
        wilds = new Wilds(land, aloft, folk, ripples);
        aftermath = new Aftermath(land, ground, still, flames, smoke);
        smoke.geometry().setCullHint(com.jme3.scene.Spatial.CullHint.Never);
        node.attachChild(smoke.geometry());
        node.attachChild(flames.geometry());
        wind = new Wind(7L);
        for (int i = 0; i < fires.length; i++) {
            fires[i] = new Vector4f();
        }
        dots = view -> app.getCamera().getHeight() / (2f * view) * Quality.now().detail;
        app.getRootNode().attachChild(node);
        falling = new Precipitation(app.getAssetManager());
        node.attachChild(falling.node());
        passes();
    }

    /** What looks at the land once more before the picture is drawn, as fine as is asked for. */
    public void passes() {
        stopPasses();
        Quality q = Quality.now();
        if (q.shadows > 0) {
            sun = new Sunlight(app.getRenderManager(), node, ground.material(), q.shadows);
        }
        if (q.hollows > 0) {
            hollows = new Hollows(app.getRenderManager(), node, ground.material(), q.hollows);
        }
        if (q.mirror > 0) {
            mirror = new Reflections(app.getRenderManager(), node, ground, q.mirror);
        }
    }

    private void stopPasses() {
        if (sun != null) {
            sun.stop();
            sun = null;
        }
        if (hollows != null) {
            hollows.stop();
            hollows = null;
        }
        if (mirror != null) {
            mirror.stop();
            mirror = null;
        }
    }

    /** Starts drawing what takes longest, in the background. */
    public static void prepare() {
        GroundTiles.prepare();
    }

    /** Takes over a land, or what has changed in it. */
    public void lay(World world, float[][] height) {
        ground.lay(world, height);
        scenery.lay(world);
        prints.lay(world);
        if (world != laid) {
            laid = world;
            aftermath.clear();
            craft.clear();
            works.clear();
            herds.clear();
            wilds.clear();
            manners.clear();
            children.clear();
        }
        ripples.lay(world);
        haze.lay(world);
        trod = 0;
    }

    /** How much grass is left in some columns of the land. */
    public void graze(int x0, int x1) {
        ground.graze(x0, x1);
    }

    public void stop() {
        stopPasses();
        node.removeFromParent();
    }

    /** What was seen to make a sound in the last picture: {cue, x, z, how loud}. */
    /** Who of hens and dogs has just called out: {0 a hen or 1 a dog, x, z}. */
    public List<float[]> yardVoices() {
        return yard.voices();
    }

    /** Houses in view where somebody is still up: {x, z}. */
    public List<float[]> awake() {
        return awake;
    }

    private final List<float[]> awake = new ArrayList<>();

    /** Light out of the windows and under the door, on the ground before the house. */
    private void spill(Building b, int look, float x, float z, float size, float sin, float cos, float glow) {
        float[][] lights = sky.view < 42f && glow * sky.night > 0.08f ? Village.lights(b.type, look) : null;
        if (lights == null) {
            return;
        }
        float strong = glow * sky.night * (0.42f + 0.25f * sky.snow) * Math.min(1f, (42f - sky.view) / 10f);
        for (int k = 0; k < lights.length; k++) {
            float[] w = lights[k];
            boolean side = w[3] > 0f, door = k == lights.length - 1;
            float[][] q = new float[4][3];
            for (int c = 0; c < 4; c++) {
                // It widens as it goes out.
                float s = (c == 0 || c == 3 ? -1f : 1f) * w[2] * (c < 2 ? 1.1f : 2.6f), out = c < 2 ? 0.06f : door ? 1.5f : 2.5f;
                float lx = (side ? w[0] + out : w[0] + s) * size, lz = (side ? w[1] - s : w[1] + out) * size;
                q[c][0] = x + lx * cos + lz * sin;
                q[c][2] = z - lx * sin + lz * cos;
                q[c][1] = land.heightAt(q[c][0], q[c][2]) + 0.06f;
            }
            glow().pool(q, own(b.shapeSeed, 50 + k), 1f, 0.60f, 0.24f, strong * (door ? 0.45f : 1f));
        }
    }

    private World laid;

    /** What moves on the water. */
    public Ripples ripples() {
        return ripples;
    }

    /** Boats tied up: {.., x, .., z, ..}, see Scenery. */
    public List<float[]> boats() {
        return scenery.boats();
    }

    /** What stands in the water or by it: reeds, and rocks off the coast where {@code rocks}; each as boats(). */
    public List<float[]> shore(boolean rocks) {
        return rocks ? scenery.rocks() : scenery.reeds();
    }

    public List<float[]> heard() {
        return folk.heard;
    }

    public Wind wind() {
        return wind;
    }

    private float thaw;

    /** How much of the snow is melting just now, 0..1. */
    public float thaw() {
        return thaw;
    }

    /** Icicles along the eaves while there is snow on the roof; and when it melts they drip. */
    private void ice(Building b, int look, float x, float y, float z, float size, double turned, float sin, float cos, int level) {
        boolean winter = sky.year > 2.8f || sky.year < 0.45f;
        if (!winter || sky.snow < 0.22f || level != Village.NEAR || sky.view > 22f) {
            return;
        }
        Mesh m = village.ice(b.type, look);
        float[] e = Village.eaves(b.type, look);
        if (m == null || e == null) {
            return;
        }
        still.add(m, x, y + (e[0] - 0.10f) * size, z, size, turned, 0f, 1f, 1f);
        if (thaw < 0.15f || sky.view > 15f) {
            return;
        }
        float ground = land.heightAt(x + sin * e[1] * size, z + cos * e[1] * size);
        for (int k = 0; k < 7; k++) {
            float h = own(b.shapeSeed, 70 + k), t = (time * (0.55f + 0.5f * h) + h * 9f) % 1f, along = (h * 2f - 1f) * e[2] * size, out = e[1] * size;
            if (h > 0.35f + thaw || t < 0.45f) {
                continue;
            }
            float fall = (t - 0.45f) / 0.55f, from = y + (e[0] - 0.30f) * size, py = from - (from - ground) * fall * fall;
            still.add(made(DROP, false, c -> Wayside.ball(c, 0f, 0f, 0f, 0.05f, 0xDCECF8)), x + along * cos + out * sin, py, z - along * sin + out * cos, 0.55f, 0, 0f, 1f, 1.8f);
        }
    }

    /** How much water stands about after the rain, 0..1. */
    public float puddles() {
        return puddle;
    }

    /** For tests: shown, draws and triangles of what stands, what sways and what lives. */
    public int[][] counts() {
        return new int[][]{still.counts(), swaying.counts(), alive.counts()};
    }

    // --------------------------------------------------------------- a picture

    private final ColorRGBA tint = new ColorRGBA();

    public void begin(Sky sky) {
        time += sky.seconds;
        float want = 0.18f + 0.30f * sky.rain + 0.75f * sky.blizzard;
        wind.update(sky.seconds, want);
        // The ground soaks fast and dries slowly.
        // What melts runs as what rains does.
        boolean spring = sky.year > 3.5f || sky.year < 0.5f;
        thaw = spring ? hump(sky.snow, 0.38f, 0.38f) * (1f - sky.blizzard) * (1f - 0.7f * sky.night) : 0f;
        float soak = Math.max(sky.rain, 0.75f * thaw), stand = Math.max(sky.rain, 0.6f * thaw);
        wet += (soak - wet) * Math.min(1f, sky.seconds * (soak > wet ? 0.35f : 0.06f));
        puddle += (stand - puddle) * Math.min(1f, sky.seconds * (stand > puddle ? 0.10f : 0.05f));
        // Not quite the whole way to linear: a night is to be seen in.
        tint.set((float) Math.pow(sky.light.r, 1.85), (float) Math.pow(sky.light.g, 1.85), (float) Math.pow(sky.light.b, 1.85), 1f);
        // Under rain the cover is not of one piece either: darker banks go over.
        float clouds = 0.36f * (1f - 0.30f * sky.rain) * (1f - sky.blizzard) * (1f - 0.7f * sky.drought) * (1f - 0.8f * sky.night);
        float mist = Math.max(0f, 0.55f * sky.rain * 0.5f + 0.62f * sky.blizzard + 0.35f * hump(sky.night, 0.35f, 0.30f));
        Crowd.light(still.material(), time, tint, clouds, mist, wind, sky.snow, wet);
        Crowd.light(swaying.material(), time, tint, clouds, mist, wind, sky.snow * 0.74f, wet * 0.6f);
        Crowd.light(alive.material(), time, tint, clouds, mist, wind, 0f, wet * 0.4f);
        ground.grain();
        ground.heal(sky.lived, sky.seconds);
        Material m = ground.material();
        m.setFloat("Time", time % 1000f);
        m.setColor("Color", tint);
        m.setFloat("Clouds", clouds);
        m.setFloat("Mist", mist);
        m.setFloat("Snow", sky.snow);
        m.setFloat("Frost", Math.max(0f, hump(sky.year, 3.0f, 0.35f) * 0.8f - sky.snow));
        m.setFloat("Ice", sky.ice);
        m.setFloat("Bloom", sky.year < 2f ? Ground.smooth(0.15f, 0.6f, sky.year) * (1f - Ground.smooth(1.6f, 2f, sky.year)) * (1f - sky.snow) * (1f - sky.drought) : 0f);
        m.setFloat("Zoom", sky.view * Ground.PACE);
        m.setFloat("Wind", wind.strength());
        m.setVector2("Air", wind.air());
        m.setVector2("Gusts", wind.gusts());
        m.setFloat("Wet", wet);
        m.setFloat("Puddle", puddle);
        m.setFloat("Rain", sky.rain);
        // Where the middle of the screen meets the ground, which is not where one is said to look when that lies high.
        float cx = sky.x, cz = sky.z, h = 0f;
        for (int k = 0; k < 5; k++) {
            h = land.heightAt(cx, cz);
            cx = sky.x - h * 0.75f;
            cz = sky.z - h * 0.75f;
        }
        float screen = dots.of(sky.view);
        if (sun != null) {
            sun.update(falls(sky), cx, h, cz, sky.view * aspect, sky.view, sky.view < 190f);
        }
        if (hollows != null) {
            hollows.update(cx, h, cz, sky.view * aspect, sky.view);
        }
        tones(sky);
        Crowd.tones(sunTone, skyTone);
        m.setVector3("SunTone", sunTone);
        m.setVector3("SkyTone", skyTone);
        if (mirror != null) {
            mirror.update(app.getCamera(), cx, h, cz, sky.view * aspect, sky.view, true);
        }
        falling.update(Math.max(sky.rain, sky.blizzard), sky.blizzard > sky.rain, sky.light, time, cx, h, cz, sky.view, wind);
        still.begin();
        swaying.begin();
        alive.begin();
        village.begin();
        prints.update(sky, wet);
        ripples.update(sky);
        // It gathers before daybreak and is gone when the sun is well up; most of all in autumn, and not in rain or storm.
        float morning = Ground.smooth(0.13f, 0.22f, sky.hour) * (1f - Ground.smooth(0.30f, 0.42f, sky.hour));
        float often = sky.year < 1f ? 0.75f : sky.year < 2f ? 0.55f : sky.year < 3f ? 1f : 0.45f;
        haze.update(time, morning * often * (1f - 0.8f * sky.rain) * (1f - sky.blizzard) * (1f - sky.drought), wind, cx, cz, sky.view, tint);
        folk.frosty = sky.view < 15f && (sky.snow > 0.3f || sky.year > 2.9f && sky.year < 3.9f);
        folk.begin(screen, sky.lived, time);
        smoke.setAir(wind, sky.rain);
        smoke.tint(tint);
        smoke.begin(time);
        flames.setWind(wind);
        flames.begin();
        glow.begin();
        lit.clear();
        awake.clear();
        littered.clear();
        this.sky = sky;
        this.screen = screen;
        beams(cx, cz);
        driven(cx, cz);
    }

    private static final float BEAMS = 9f;

    /** In the first and the last hour of sun light falls in shafts between the clouds; most of all where there is mist. */
    private void beams(float cx, float cz) {
        float low = Math.abs(sky.day - 0.48f) / 0.52f, much = Ground.smooth(0.50f, 0.86f, low) * (1f - Ground.smooth(0.12f, 0.50f, sky.night)) * (1f - sky.rain) * (1f - sky.blizzard) * Math.min(1f, (46f - sky.view) / 14f);
        if (much < 0.03f) {
            return;
        }
        int reach = (int) Math.ceil(sky.view * 2.2f / BEAMS), ci = Math.round(cx / BEAMS), cj = Math.round(cz / BEAMS);
        for (int i = ci - reach; i <= ci + reach; i++) {
            for (int j = cj - reach; j <= cj + reach; j++) {
                float h = Hash.of(i, j, 2301), g = Hash.of(j, i, 2302), x = (i + h) * BEAMS, z = (j + g) * BEAMS;
                // Each comes and goes as the clouds let it.
                float shows = Ground.smooth(-0.1f, 0.9f, (float) Math.sin(time * (0.10f + 0.08f * g) + h * 40f)) * much;
                if (h > 0.42f && shows > 0.02f && land.seen(x, z, 9f)) {
                    glow.beam(x, land.heightAt(x, z) + 2f, z, 2.6f + 3.6f * g, 11f + 7f * h, g, sunTone.x, sunTone.y * 0.86f, sunTone.z * 0.72f, 0.17f * shows);
                }
            }
        }
    }

    /** In a blizzard snow is driven along over the ground in long white wisps. */
    private void driven(float cx, float cz) {
        if (sky.blizzard < 0.08f || sky.view > 60f) {
            return;
        }
        float wide = sky.view * 4.2f, dx = wind.dirX(), dz = wind.dirZ();
        for (int k = 0; k < 64; k++) {
            float h = Hash.of(k, 1f, 2303), g = Hash.of(k, 2f, 2303), e = Hash.of(k, 3f, 2303), far = time * (5.5f + 5f * e);
            float x = cx - wide / 2f + wrap(h * 997f + dx * far - cx, wide), z = cz - wide / 2f + wrap(g * 997f + dz * far - cz, wide);
            if (!land.seen(x, z, 4f)) {
                continue;
            }
            float size = (1.8f + 2.6f * e) * (0.6f + sky.view / 30f), light = 0.30f + 0.70f * sky.light.g;
            glow.drift(x, land.heightAt(x, z) + 0.6f + 1.4f * g, z, size * 1.9f, size * 0.55f, e, 0.90f * light, 0.94f * light, light, 0.34f * sky.blizzard * (0.6f + 0.4f * (float) Math.sin(time * 1.3f + k)));
        }
    }

    private static float wrap(float x, float round) {
        return x - (float) Math.floor(x / round) * round;
    }

    private Sky sky;
    private float screen, aspect = 1.78f;

    public void aspect(float wide) {
        aspect = wide;
    }

    private static float hump(float x, float at, float wide) {
        float d = (x - at) / wide;
        return Math.max(0f, 1f - d * d);
    }

    /**
     * How shadows fall: x how long, against a high sun; y how far they are
     * turned, in radians; z how dark. Long in the morning and the evening,
     * and the moon throws faint ones.
     */
    private static Vector4f falls(Sky s) {
        float cover = (1f - 0.75f * s.rain) * (1f - 0.8f * s.blizzard), low = Math.abs(s.day - 0.48f) / 0.52f;
        if (s.night < 0.5f) {
            float in = 1f - Ground.smooth(0.15f, 0.48f, s.night);
            return new Vector4f(0.85f + 1.45f * low * low, -0.34f + 0.74f * s.day, in * cover, 0f);
        }
        return new Vector4f(1.25f, -0.05f, 0.5f * Ground.smooth(0.55f, 0.95f, s.night) * cover, 0f);
    }

    /**
     * White at noon is not the white of evening: low, the sun is gold and the
     * sky that lights the shade is the bluer for it. Under cloud both are one.
     */
    private void tones(Sky s) {
        float clear = (1f - s.rain) * (1f - s.blizzard) * (1f - Ground.smooth(0.15f, 0.55f, s.night));
        float low = Ground.smooth(0.38f, 0.98f, Math.abs(s.day - 0.48f) / 0.52f);
        // The winter sun never climbs high.
        low = Math.max(low, 0.45f * hump(s.year, 3.4f, 0.75f));
        boolean evening = s.day > 0.48f;
        sunTone.set(1.10f + 0.17f * low, 1.03f - (evening ? 0.09f : 0.05f) * low, 0.89f - (evening ? 0.30f : 0.20f) * low).interpolateLocal(Vector3f.UNIT_XYZ, 1f - clear);
        skyTone.set(0.93f - 0.13f * low, 0.98f - 0.08f * low, 1.06f + 0.08f * low).interpolateLocal(Vector3f.UNIT_XYZ, 1f - clear);
    }

    public void end() {
        // The eight fires that matter most light what stands about them.
        lit.sort((a, b) -> Float.compare(a[5], b[5]));
        int n = Math.min(fires.length, lit.size());
        for (int i = 0; i < n; i++) {
            float[] f = lit.get(i);
            fires[i].set(f[0], f[1], f[2], (float) Math.floor(f[3] * 8f) + Math.min(0.95f, f[4]));
        }
        Crowd.fires(still.material(), fires, n);
        Crowd.fires(swaying.material(), fires, n);
        Crowd.fires(alive.material(), fires, n);
        Crowd.fires(ground.material(), fires, n);
        for (float[] b : folk.breaths) {
            // A little cloud every other second or so, that drifts off and is gone.
            float t = (time * 0.42f + b[4] * 7f) % 1f / 0.55f;
            if (t < 1f) {
                float d = 0.06f + 0.24f * t;
                smoke.wisp(b[0] + d * (float) Math.sin(b[5]), b[1] + 0.10f * t, b[2] + d * (float) Math.cos(b[5]), (0.10f + 0.20f * t) * b[3], b[4], 0.2f + 0.6f * t, 0.97f, 0.95f * (1f - t) * Math.min(1f, t * 6f));
            }
        }
        still.end();
        swaying.end();
        alive.end();
        smoke.end();
        flames.end(time);
        glow.end(time);
    }

    private void light(float x, float y, float z, float reach, float strong) {
        if (strong > 0.02f) {
            lit.add(new float[]{x, y, z, reach, strong, (float) Math.hypot(x - sky.x + y * 0.75f, z - sky.z + y * 0.75f)});
        }
    }

    private static float own(long seed, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + salt * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 32;
        return (h >>> 40) / (float) (1 << 24);
    }

    // --------------------------------------------------------- what the land bears

    /** Grass, ferns, reeds, what lies on the beaches, and the jetties of the villages. */
    public void scenery(List<Tribe> living, List<Building> buildings) {
        scenery.settle(living, buildings);
        scenery.grow(sky, screen);
        scenery.shores(sky, screen, time);
        scenery.stir(sky, ripples, wind.strength());
        yard.settle(living, buildings);
        yard.draw(sky, screen, time);
    }

    /** How near a plant is seen, by the dots it stands high. */
    private int near(float size) {
        float unit = screen * size;
        return unit > 21f ? Woods.NEAR : unit > 8.5f ? Woods.MID : unit > 3.0f ? Woods.FAR : Woods.TINY;
    }

    private Mesh wood(int kind, int level) {
        return meshes.computeIfAbsent(kind * 4 + level, k -> Woods.make(kind, level).mesh());
    }

    /** Firs keep together, and on the heights there is little else. */
    public boolean conifer(Tree t) {
        float x = t.x + 0.5f, z = t.y + 0.5f;
        float grove = Ground.noise(x * 0.055f + 11f, z * 0.055f) * 0.75f + Ground.noise(x * 0.16f, z * 0.16f + 7f) * 0.25f;
        return grove + (own(t.shapeSeed, 1) - 0.5f) * 0.28f + land.heightAt(x, z) * 0.035f > 0.66f;
    }

    public void trees(List<Tree> trees) {
        trees(trees, false);
    }

    private final Quaternion leans = new Quaternion();

    /** A tree that has been cut and goes over: {kind, x, y, z, size, turned, tall, age, which way it falls}. */
    private void timber(float[] f) {
        if (!land.seen(f[1], f[3], 6f)) {
            return;
        }
        // It trembles under the axe, hangs for a moment, and then goes faster and faster; and lies, and sinks away.
        float t = f[7], k = Math.max(0f, Math.min(1f, (t - Craft.STANDS) / Craft.FALLS)), over = 1.50f * k * k * k, sunk = Math.max(0f, t - Craft.STANDS - Craft.FALLS - 1.6f) * 0.7f;
        over += k <= 0f ? 0.015f * (float) Math.sin(t * 38f) : k >= 1f ? -0.06f * (float) (Math.exp(-(t - Craft.STANDS - Craft.FALLS) * 5f) * Math.abs(Math.sin((t - Craft.STANDS - Craft.FALLS) * 11f))) : 0f;
        leans.fromAngleNormalAxis(over, new Vector3f((float) Math.cos(f[8]), 0f, -(float) Math.sin(f[8])));
        leans.multLocal(lie.fromAngleNormalAxis(f[5], Vector3f.UNIT_Y));
        still.add(wood((int) f[0], near(f[4])), f[1], f[2] - 0.03f - sunk, f[3], f[4], leans.getX(), leans.getY(), leans.getZ(), leans.getW(), 1f, 1f, 1f, 0f, 1f, 0.5f, 1f, f[6]);
    }

    /** @param firs whether they are firs all of them, wherever they stand */
    public void trees(List<Tree> trees, boolean firs) {
        for (float[] f : craft.felled()) {
            timber(f);
        }
        for (Tree t : trees) {
            float x = t.x + 0.5f, z = t.y + 0.5f;
            if (t.dead || !land.seen(x, z, 3f) || land.cleared(x, z) || scenery.taken(x, z)) {
                continue;
            }
            float a = own(t.shapeSeed, 1), b = own(t.shapeSeed, 2), c = own(t.shapeSeed, 3), y = land.heightAt(x, z);
            boolean fir = firs || conifer(t);
            // One turns sooner than another.
            int season = (int) ((sky.year + 4f + (b - 0.5f) * 0.30f) % 4f);
            int form = c < 0.5f ? 0 : 1, kind;
            if (fir) {
                kind = 1 << 6 | (a < 0.28f ? Woods.PINE : a < 0.62f ? 1 : a < 0.82f ? 0 : 3) << 4;
            } else {
                kind = (a < 0.40f ? Woods.OAK : a < 0.60f ? Woods.CHERRY : a < 0.78f ? Woods.BIRCH : 3) << 4;
            }
            kind |= form << 3 | season;
            float size = (0.20f + 0.50f * (float) Math.min(1.2, t.size)) * (0.88f + 0.24f * b);
            float tall = (0.92f + 0.16f * a) * (1.12f - 0.14f * (float) Math.min(1.2, t.size));
            if (!fir) {
                litter(kind >> 4 & 3, x + (c - 0.5f) * 0.5f, z + (b - 0.5f) * 0.5f, size, b);
            }
            if (sky.view < 20f) {
                wilds.tree(x + (c - 0.5f) * 0.5f, y, z + (b - 0.5f) * 0.5f, size, a, fir);
            }
            craft.stands(t, kind, x + (c - 0.5f) * 0.5f, y, z + (b - 0.5f) * 0.5f, size, b * 6.2832f, tall);
            // No two are of quite the same green, and those that grow together are alike; the young ones are slender.
            float kin = Ground.noise(x * 0.09f + 41f, z * 0.09f + 17f) - 0.5f, warm = 0.30f * kin + 0.12f * (c - 0.5f), pale = 1.03f + 0.18f * (b - 0.5f) + 0.20f * kin;
            swaying.add(wood(kind, near(size)), x + (c - 0.5f) * 0.5f, y - 0.03f, z + (b - 0.5f) * 0.5f, size, b * 6.2832, 1f, tall, pale * (1f + warm), pale, pale * (1f - 0.9f * Math.abs(warm)));
        }
    }

    /** Where leaves lie, as far as they are in view: {x, z, how far out}. */
    private final List<float[]> littered = new ArrayList<>();
    private final Quaternion lie = new Quaternion();
    private static final int[][] FALLEN = {{0xA87C48, 0x8E6840, 0xB89450}, {0xB4543C, 0x94442F, 0xC47848}, {0xD8B048, 0xC09438, 0xB0A050}, {0xC07838, 0xA0602E, 0xC8A048}};

    /** Whether leaves lie at a place. */
    public boolean littered(float x, float z) {
        for (float[] l : littered) {
            if (Math.abs(l[0] - x) < l[2] && Math.abs(l[1] - z) < l[2]) {
                return true;
            }
        }
        return false;
    }

    /** What has come down from a tree: its leaves from autumn until the snow is over them, and a cherry's petals in spring. */
    private void litter(int variant, float x, float z, float size, float own) {
        boolean petals = variant == Woods.CHERRY && sky.year > 0.30f && sky.year < 1.15f;
        // They lie until the next spring has rotted them.
        float fallen = sky.year > 2.1f ? Ground.smooth(2.15f, 2.75f, sky.year) : sky.year < 0.25f ? 0.5f : 0f;
        if (sky.view > 26f || screen < 17f || sky.snow > 0.45f || !petals && fallen < 0.1f) {
            return;
        }
        int much = petals ? 1 : fallen < 0.45f ? 0 : fallen < 0.8f ? 1 : 2, key = LITTER + variant * 4 + (petals ? 3 : much);
        float y = land.heightAt(x, z), d = 0.8f, sx = (land.heightAt(x + d, z) - land.heightAt(x - d, z)) / (2 * d), sz = (land.heightAt(x, z + d) - land.heightAt(x, z - d)) / (2 * d), far = (float) Math.sqrt(sx * sx + sz * sz);
        if (far > 0.9f) {
            return;
        }
        // Along the slope, and each tree's turned another way.
        lie.fromAngleNormalAxis(own * 6.28f, Vector3f.UNIT_Y);
        if (far > 0.01f) {
            lie.set(new Quaternion().fromAngleNormalAxis((float) Math.atan(far), new Vector3f(-sz / far, 0f, sx / far)).multLocal(lie));
        }
        still.add(made(key, screen < 30f, c -> leaves(c, petals ? new int[]{0xF4DCE0, 0xFFF4F4, 0xECC4CC} : FALLEN[variant], petals ? 46 : 34 + 44 * much, petals, variant)), x, y + 0.035f, z, 0.55f + 0.45f * size, lie.getX(), lie.getY(), lie.getZ(), lie.getW(), 1f, 1f, 1f, 0f, 1f, 1f, 1f, 1f);
        if (!petals) {
            littered.add(new float[]{x, z, 1.5f});
        }
    }

    /** Leaves lying about, most of them under the crown, each a little curled. */
    private static void leaves(Carpentry c, int[] colours, int n, boolean petals, int variant) {
        for (int k = 0; k < (c.plain ? n * 2 / 3 : n); k++) {
            float h = Hash.of(k, variant, 2301), g = Hash.of(variant, k, 2302), e = Hash.of(k, k + variant, 2303), a = k * 2.4f + h, d = 2.1f * (float) Math.pow(g, 0.62), x = d * (float) Math.cos(a), z = d * (float) Math.sin(a);
            float len = (petals ? 0.055f : 0.12f + 0.07f * e) * (c.plain ? 1.25f : 1f), half = len * (petals ? 0.8f : 0.55f), w = h * 31f, dx = (float) Math.cos(w), dz = (float) Math.sin(w), up = petals ? 0.01f : 0.02f + 0.05f * e;
            float[] rgb = Carpentry.dye(colours[(int) (e * 2.99f)], 0.72f + 0.5f * g);
            int[] end = {0, 0, 1, 0, 1, 1}, side = {-1, 1, 1, -1, 1, -1};
            for (int q = 0; q < 6; q++) {
                float t = end[q], s = side[q];
                c.corner(x + dx * len * (t - 0.5f) * 2f - dz * half * s, t * up, z + dz * len * (t - 0.5f) * 2f + dx * half * s, 0.25f * (h - 0.5f), 0.95f, 0.25f * (g - 0.5f), t, s, petals ? Carpentry.CAP + 0.4f : Carpentry.LEAF + h * 0.98f, 9f, rgb, 0f);
            }
        }
    }

    private static final int LITTER = 1200, DROP = 1230;
    private static final int FLOWERS = 1000, TOADS = 1010, HERBS = 1020, STONES = 1040, GOLDS = 1050, DUNES = 1060, CORN = 1100, GRAVES = 1140, STAKES = 1160, FLAG = 1180;

    private interface Maker {
        void make(Carpentry c);
    }

    private Mesh made(int key, boolean plain, Maker maker) {
        return meshes.computeIfAbsent((key * 2 + (plain ? 1 : 0)) * 4, k -> {
            Carpentry c = new Carpentry();
            c.plain = plain;
            maker.make(c);
            return c.mesh();
        });
    }

    public void flora(List<Flora> all) {
        if (sky.view > 120f) {
            return;
        }
        int season = (int) (sky.year % 4f);
        boolean plain = screen < 14f;
        // Small things are all but buried in the snow.
        float buried = Math.min(1f, sky.snow * 1.6f), white = 0.3f + 0.7f * buried;
        for (Flora f : all) {
            float x = (float) f.x, z = (float) f.y;
            if (f.dead || !land.seen(x, z, 1f)) {
                continue;
            }
            float a = own(f.seed, 1), grow = 0.5f + 0.5f * (float) Math.min(1.0, f.age / 3.0), y = land.heightAt(x, z);
            int v = (int) (a * 3.99f);
            switch (f.type) {
                case FLOWER -> {
                    // In the snow only the dry heads are left.
                    boolean dry = sky.snow > 0.35f;
                    swaying.add(made(FLOWERS + v + (dry ? 4 : 0), plain, c -> flower(c, v, dry)), x, y, z, 0.62f * grow, a * 6.28, 0.3f, 1f, dry ? 0.75f : 1f);
                }
                case MUSHROOM -> still.add(made(TOADS + v, plain, c -> {
                    Nature.mushrooms(c, 0f, 0f, 0.1f + 0.24f * v, v % 2 == 0);
                }), x, y - 0.07f * buried, z, 1.05f * grow * (1f - 0.3f * buried), a * 6.28, white, 1f, 1f);
                case BERRY -> {
                    float size = 0.34f * grow;
                    swaying.add(wood(Woods.BUSH << 6 | (v % 2 == 0 ? 1 : 3) << 4 | (v > 1 ? 8 : 0) | season, near(size * 1.3f)), x, y, z, size, a * 6.28, 1f, 1f, 1f);
                }
                default -> swaying.add(made(HERBS + v, plain, c -> herb(c, v)), x, y - 0.05f * buried, z, 0.60f * grow * (1f - 0.25f * buried), a * 6.28, white, 1f, 1f);
            }
        }
    }

    private static void flower(Carpentry c, int v, boolean dry) {
        int[] bloom = {0xEEE8D8, 0xE8C850, 0x8E9EE0, 0xD8605A}, eye = {0xE0B840, 0xB07830, 0xECE0A0, 0x3A2E34};
        int n = c.plain ? 5 : 9, level = c.plain ? Fields.MID : Fields.NEAR;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, v, 1951), g = Hash.of(v, k, 1952), a = k * 2.4f, d = 0.42f * (float) Math.sqrt((k + 0.3f) / n), x = d * (float) Math.cos(a), z = d * (float) Math.sin(a), high = 0.34f + 0.26f * h;
            int low = dry ? 0x9C8660 : 0x7C9858, top = dry ? 0xB8A27A : 0x98B070;
            Fields.blade(c, x, 0f, z, h * 6.28f, 0.16f, high * 0.7f, 0.10f, c.plain ? 0.04f : 0.022f, 2, Carpentry.dye(low, 0.7f), Carpentry.dye(top, 1f), h * 0.98f);
            Fields.strip(c, x, 0f, z, x + 0.05f * (g - 0.5f), high, z + 0.05f * (h - 0.5f), g * 6.28f, 0.012f, 0.008f, Carpentry.dye(low, 0.8f), Carpentry.dye(top, 1f), h * 0.98f);
            if (dry) {
                Wayside.ball(c, x + 0.05f * (g - 0.5f), high, z + 0.05f * (h - 0.5f), 0.028f, 0x8A6C48);
                continue;
            }
            Fields.flower(c, x + 0.05f * (g - 0.5f), high, z + 0.05f * (h - 0.5f), c.plain ? 0.105f : 0.085f, bloom[v], eye[v], level, h * 0.98f);
        }
    }

    private static void herb(Carpentry c, int v) {
        int[] leaf = {0x86A888, 0x9CB474, 0x8EA468, 0xA0B098}, bloom = {0xA88CCC, 0xE8E4D4, 0xD8C060, 0x9CA4D8};
        int n = c.plain ? 7 : 16;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, v, 1961), g = Hash.of(v, k, 1962), a = k * 2.4f, d = 0.16f * g;
            Fields.blade(c, d * (float) Math.cos(a), 0f, d * (float) Math.sin(a), a, 0.30f + 0.12f * h, 0.42f + 0.20f * g, 0.22f, c.plain ? 0.06f : 0.035f, 2, Carpentry.dye(leaf[v], 0.62f), Carpentry.dye(leaf[v], 1f), h * 0.98f);
            if (k % 3 == 0) {
                // A spike of small flowers.
                float x = 0.10f * (float) Math.cos(a + 1f), z = 0.10f * (float) Math.sin(a + 1f);
                Fields.strip(c, x, 0f, z, x * 1.6f, 0.78f + 0.14f * h, z * 1.6f, a, 0.014f, 0.01f, Carpentry.dye(leaf[v], 0.8f), Carpentry.dye(leaf[v], 1f), h * 0.98f);
                Fields.strip(c, x * 1.3f, 0.52f, z * 1.3f, x * 1.6f, 0.84f + 0.14f * h, z * 1.6f, a + 0.8f, 0.045f, 0.012f, Carpentry.dye(bloom[v], 0.8f), Carpentry.dye(bloom[v], 1.1f), h * 0.98f);
            }
        }
    }

    public void nodes(List<ResourceNode> all) {
        boolean plain = screen < 9f;
        for (ResourceNode n : all) {
            float x = n.x + 0.5f, z = n.y + 0.5f;
            if (!land.seen(x, z, 2f) || n.depleted && !works.knows(n)) {
                continue;
            }
            works.rock(n, x, land.heightAt(x, z), z);
            if (n.depleted) {
                continue;
            }
            // It gets less as it is carried off.
            float whole = 0.42f * (0.50f + 0.50f * Math.min(1f, n.amount / 7f));
            float a = own(n.shapeSeed, 1), y = land.heightAt(x, z);
            int v = (int) (a * 3.99f);
            Mesh m = switch (n.type) {
                case STONE -> made(STONES + v, plain, c -> Nature.boulder(c, 3.1f * v + 0.7f, 1.3f, v, 1f));
                case GOLD -> made(GOLDS + v, plain, c -> gold(c, v));
                default -> made(DUNES + v, plain, c -> dune(c, v));
            };
            if (n.type == ResourceNode.Type.STONE) {
                // Boulders are made where their number says, and are brought here from there.
                double t = a * 6.28;
                float s = whole, ox = (3.1f * v + 0.7f) * s, oz = 1.3f * s, ca = (float) Math.cos(t), sa = (float) Math.sin(t);
                still.add(m, x - ox * ca - oz * sa, y - 0.03f, z + ox * sa - oz * ca, s, t, 1f, 1f, 1f);
            } else {
                still.add(m, x, y - 0.03f, z, whole, a * 6.28, 1f, 1f, 1f);
            }
        }
    }

    private static void gold(Carpentry c, int v) {
        float[] rock = Carpentry.dye(0x8E857A, 0.95f);
        c.crag(0f, 0.42f, 0f, 1f, 0f, 1.10f, 0.95f, 0.90f, 0.2f + 0.2f * v, rock, true);
        c.crag(0.85f, 0.22f, 0.35f, 0.6f, 0.8f, 0.62f, 0.55f, 0.55f, 0.15f + 0.2f * v, rock, false);
        for (int k = 0; k < 22; k++) {
            float h = Hash.of(k, v, 1971), g = Hash.of(v, k, 1972), a = k * 2.4f, up = 0.10f + 0.95f * h, d = 0.98f * (float) Math.sqrt(Math.max(0.05f, 1f - (up - 0.42f) * (up - 0.42f) * 1.15f));
            c.crag(d * (float) Math.cos(a) * 0.98f, up, d * (float) Math.sin(a) * 0.84f, (float) Math.cos(h * 9), (float) Math.sin(h * 9), 0.10f + 0.07f * g, 0.08f + 0.05f * h, 0.09f, h, Carpentry.dye(0xF0C048, 1.05f + 0.1f * g), false);
        }
    }

    private static void dune(Carpentry c, int v) {
        float[] sand = Carpentry.dye(0xE2CC98, 1f);
        c.mound(0f, -0.05f, 0f, 1f, 0f, 1.25f, 0.95f, 0.55f, 0.2f * v, sand, sand, 1f, Carpentry.CAP);
        c.mound(0.75f, -0.05f, 0.55f, 0.7f, 0.7f, 0.75f, 0.55f, 0.34f, 0.2f * v + 0.1f, sand, sand, 1f, Carpentry.CAP);
        c.crag(-0.9f, 0.08f, 0.5f, 1f, 0f, 0.22f, 0.16f, 0.18f, 0.4f, Carpentry.dye(0xB2ADA2, 1f), false);
    }

    public void crops(List<Crop> all) {
        int level = screen > 26f ? Fields.NEAR : screen > 10f ? Fields.MID : Fields.FAR;
        for (Crop crop : all) {
            float x = crop.x + 0.5f, z = crop.y + 0.5f;
            if (crop.dead || !land.seen(x, z, 1f)) {
                continue;
            }
            scenery.sown(crop.x, crop.y);
            works.corn(crop, x, land.heightAt(x, z), z, sky.view < 24f);
            float t = (float) Math.min(1.0, crop.growth) * 4f, a = own(crop.shapeSeed, 1);
            int stage = Math.min(4, Math.round(t)), k = Math.min(3, (int) t), form = (int) (a * 2.99f);
            float high = Fields.TALL[0][k] + (Fields.TALL[0][k + 1] - Fields.TALL[0][k]) * (t - k);
            Mesh m = meshes.computeIfAbsent((CORN + stage * 3 + form) * 8 + level, q -> {
                Carpentry c = new Carpentry();
                c.plain = level > Fields.NEAR;
                Fields.earth(c, form, level);
                Fields.corn(c, stage, form, level);
                return c.mesh();
            });
            // Laid along the slope: a level patch would sink into it on one side.
            float d = 0.5f, sx = (land.heightAt(x + d, z) - land.heightAt(x - d, z)) / (2 * d), sz = (land.heightAt(x, z + d) - land.heightAt(x, z - d)) / (2 * d), far = (float) Math.sqrt(sx * sx + sz * sz);
            lie.fromAngleNormalAxis((int) (a * 40f) % 4 * FastMath.HALF_PI, Vector3f.UNIT_Y);
            if (far > 0.01f) {
                lie.set(leans.fromAngleNormalAxis((float) Math.atan(far), new Vector3f(-sz / far, 0f, sx / far)).multLocal(lie));
            }
            swaying.add(m, x, land.heightAt(x, z) + 0.01f, z, 1.02f / Fields.SIDE * (float) Math.sqrt(1f + 0.5f * far * far), lie.getX(), lie.getY(), lie.getZ(), lie.getW(), 1f, 1f, 1f, 0f, 1f, 0.8f, 1f, 0.78f * high / Fields.TALL[0][stage]);
        }
    }

    public void graves(List<float[]> all) {
        for (float[] g : all) {
            if (!land.seen(g[0], g[1], 1f)) {
                continue;
            }
            int v = (int) (Hash.of(g[0], g[1], 1981) * 3.99f);
            still.add(made(GRAVES + v, screen < 12f, c -> grave(c, v)), g[0], land.heightAt(g[0], g[1]), g[1], 0.72f, Math.PI + 0.3 * (Hash.of(g[1], g[0], 1982) - 0.5f), 1f, 1f, 1f);
        }
    }

    private static void grave(Carpentry c, int v) {
        c.mound(0f, 0f, 0.1f, 0f, 1f, 0.52f, 0.27f, 0.17f, 0.2f * v, Carpentry.dye(0x7C8C5C, 1f), Carpentry.dye(0x6A4E36, 1f), 0.25f * v);
        float z = -0.48f;
        if (v % 2 == 0) {
            c.slab(0f, -0.05f, z, 1f, 0f, 0.20f, 0.70f, 0.055f, 0.05f * (v - 1), v == 0, false, Carpentry.STONE + 0.3f, Carpentry.dye(0xA8A398, 1f), 0f, 0f);
        } else {
            float[] wood = Carpentry.dye(v == 1 ? 0x8E785C : 0x857C70, 1f);
            c.slab(0f, -0.05f, z, 1f, 0f, 0.05f, 0.88f, 0.034f, 0.03f, false, true, Carpentry.PLANK + 0.3f, wood, 0f, 0f);
            c.slab(0f, -0.05f, z, 1f, 0f, 0.23f, 0.70f, 0.038f, 0.03f, false, false, Carpentry.PLANK + 0.6f, wood, 0f, 0.59f);
        }
    }

    // --------------------------------------------------------------- the villages

    /** Paths and squares, when something has been built or a village has died. */
    public void paths(List<Building> buildings, List<Tribe> living, float seconds) {
        tread -= seconds;
        if (tread > 0f && trod != 0) {
            return;
        }
        tread = 1.5f;
        int now = 17;
        for (Tribe t : living) {
            now = now * 31 + t.id + (int) (t.homeX * 8) * 7 + (int) (t.homeY * 8) * 13;
        }
        for (Building b : buildings) {
            now = now * 31 + b.x * 517 + b.y + b.type.ordinal() * 7;
        }
        now = now == 0 ? 1 : now;
        if (now == trod) {
            return;
        }
        trod = now;
        List<float[]> ways = new ArrayList<>(), squares = new ArrayList<>();
        for (Building b : buildings) {
            Tribe home = null;
            double least = 30;
            for (Tribe t : living) {
                double d = Math.hypot(b.x - t.homeX, b.y - t.homeY);
                if (d < least) {
                    least = d;
                    home = t;
                }
            }
            if (home == null) {
                continue;
            }
            float cx = (float) home.homeX, cz = (float) home.homeY, bx = b.x + 0.5f, bz = b.y + 0.5f;
            // Out of the front door first, then along the street. Fronts look to where z is less.
            ways.add(new float[]{cx, cz, bx, cz, 0.55f, 0.92f});
            ways.add(new float[]{bx, cz, bx, bz, 0.42f, 0.80f});
            ways.add(new float[]{bx - 0.9f, bz - 1.75f, bx + 0.9f, bz - 1.75f, 0.35f, 0.60f});
            // Nobody mows between the houses: it is trodden all about them.
            ways.add(new float[]{bx - 1.0f, bz - 0.4f, bx + 1.0f, bz - 0.4f, 1.9f, 0.40f});
            if (b.type == Building.Type.MARKET || b.type == Building.Type.MONUMENT || b.type == Building.Type.TOWNHALL || b.type == Building.Type.WELL) {
                squares.add(new float[]{bx, bz, b.type == Building.Type.WELL ? 1.5f : 2.4f});
            }
        }
        for (Tribe t : living) {
            squares.add(new float[]{(float) t.homeX, (float) t.homeY, 2.3f});
        }
        ground.tread(ways, squares);
    }

    /** Looks who has come to work in which workshop; before the buildings are drawn. */
    public void work(List<Npc> people, List<Building> buildings, List<Crop> crops) {
        craft.look(people, buildings);
        works.fields(people, crops, sky);
        works.draw(sky, people);
    }

    private int[] stores;

    /** What the village has put by whose granary is drawn next. */
    public void stores(int food, int wood, int stone) {
        stores = new int[]{food, wood, stone};
    }

    /**
     * One building. @param tribe whose it is, or -1; @param herd beasts in it, for a pen
     */
    public void building(Building b, int tribe, boolean ruined, int herd) {
        float x = b.x + 0.5f, z = b.y + 0.5f;
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for (int k = 0; k < 4; k++) {
            float h = land.heightAt(x + (k % 2 == 0 ? -1.3f : 1.3f), z + (k < 2 ? -1f : 1f));
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        // Let into the slope, not stood on its highest corner.
        float y = low + (high - low) * 0.30f, size = Village.SIZE;
        float a = own(b.shapeSeed, 1);
        // A village builds in its own way, one house in five in another.
        int way = a < 0.8f ? Math.floorMod(tribe, 4) : (int) (own(b.shapeSeed, 2) * 3.99f), look = way * 2 + (own(b.shapeSeed, 3) < 0.5f ? 0 : 1);
        int stage = ruined ? Village.RUIN : b.progress >= 1.0 ? Village.DONE : b.progress < 0.20 ? Village.PLOT : b.progress < 0.50 ? Village.WALLS : b.progress < 0.75 ? Village.RAFTERS : Village.ROOFING;
        boolean round = b.type == Building.Type.BONFIRE || b.type == Building.Type.PEN || b.type == Building.Type.WELL || b.type == Building.Type.MONUMENT;
        // Fronts to where one looks from: most to the one side of the street, some to the other.
        double turned = round ? Math.PI + (a - 0.5) * 0.5 : own(b.shapeSeed, 4) < 0.62f || b.type == Building.Type.MARKET || b.type == Building.Type.TOWNHALL ? Math.PI : -Math.PI / 2;
        turned += round ? 0 : (own(b.shapeSeed, 5) - 0.5) * 0.10;
        int level = screen * size > 11.5f ? Village.NEAR : Village.FAR;
        boolean works = stage == Village.DONE;
        float glow = b.type == Building.Type.BONFIRE ? b.unlit ? 0f : 1f : works ? lamps(b.shapeSeed) : 0f;
        if (b.type == Building.Type.BAKERY || b.type == Building.Type.FORGE) {
            glow = Math.max(glow, works ? 0.8f : 0f);
        }
        float rising = stage < Village.DONE && Village.vent(b.type, look) == null && b.type != Building.Type.WORKSHOP && b.type != Building.Type.GRANARY && b.type != Building.Type.MONUMENT ? Math.max(0.15f, (float) b.progress) : 1f;
        if (b.type == Building.Type.MONUMENT && works) {
            glow = 0.9f;
        }
        // Doors and shutters are painted in the colour of the village, and no two roofs are equally old.
        ColorRGBA hue = tribe < 0 ? null : land.hue(tribe);
        float age = 0.2f + 0.8f * own(b.shapeSeed, 7);
        float r = hue == null ? 1f : 0.13f + 0.30f * hue.r * hue.r, g = hue == null ? 1f : 0.13f + 0.30f * hue.g * hue.g, bl = hue == null ? 1f : 0.13f + 0.30f * hue.b * hue.b;
        still.add(village.of(b.type, look, stage, level), x, y, z, size, 0f, (float) Math.sin(turned * 0.5), 0f, (float) Math.cos(turned * 0.5), r, g, bl, hue == null ? 0f : age, 1f, 1f, glow, stage == Village.PLOT ? 1f : rising);
        if (!ruined && b.abandonedAt < 0) {
            this.works.site(b, stage, Village.ridge(b.type, look), x, y, z, size, turned, sky.lived, sky.view < 30f);
        }
        float sin = (float) Math.sin(turned), cos = (float) Math.cos(turned);
        if (b.type == Building.Type.MILL && stage > Village.PLOT) {
            // It turns with the wind, and stands when it blows too hard.
            double spin = works ? time * (0.55 + 1.3 * wind.strength()) + a * 6 : a * 6;
            float out = Village.HUB_OUT * size, up = Village.HUB_UP * size * rising;
            Quaternion q = new Quaternion().fromAngleNormalAxis((float) turned, Vector3f.UNIT_Y).multLocal(new Quaternion().fromAngleNormalAxis(-(float) Math.PI / 2, Vector3f.UNIT_Y)).multLocal(new Quaternion().fromAngleNormalAxis((float) spin, Vector3f.UNIT_X));
            if (stage >= Village.ROOFING) {
                still.add(village.sails(works), x + sin * out, y + up, z + cos * out, size, q.getX(), q.getY(), q.getZ(), q.getW(), 1f, 1f, 1f, 0f, 1f, 0.4f, 0f, 1f);
            }
        }
        if (!works) {
            return;
        }
        if (b.type == Building.Type.PEN) {
            for (int k = 0; k < Math.min(7, herd); k++) {
                float q = k * 2.4f + a * 6f, d = (0.35f + 1.05f * own(b.shapeSeed, 20 + k));
                folk.tame(x + (float) Math.cos(q) * d, z + (float) Math.sin(q) * d, own(b.shapeSeed, 40 + k) * 6.28f, time, k);
            }
            return;
        }
        if (b.type == Building.Type.BONFIRE) {
            if (!b.unlit) {
                fire(x, y + 0.10f, z, 1f, a);
                light(x, y + 0.9f, z, 7.5f, 0.25f + 0.65f * sky.night);
                smoke.column(x, y + 1.1f, z, 0.9f, a, 8, 0.50f, 0.45f * (1f - 0.5f * sky.rain), 0.72f, 0.5f);
            }
            return;
        }
        if (b.type == Building.Type.MONUMENT) {
            if (sky.view < 60f) {
                for (int k = 0; k < 4; k++) {
                    float px = Market.BOWL * 1.28f * size * (k < 2 ? 1f : -1f), pz = Market.BOWL * 1.28f * size * (k % 2 == 0 ? 1f : -1f);
                    fire(x + px * cos + pz * sin, y + Market.COALS_AT * 1.28f * size, z - px * sin + pz * cos, 0.34f, (a + 0.23f * k) % 1f);
                }
            }
            light(x, y + 2.4f, z, 8f, 0.15f + 0.65f * sky.night);
            return;
        }
        if (glow > 0.1f) {
            light(x + sin * 2.2f, y + 1.1f, z + cos * 2.2f, 3.6f, Math.min(0.55f, 0.5f * glow * sky.night));
        }
        spill(b, look, x, z, size, sin, cos, glow);
        ice(b, look, x, y, z, size, turned, sin, cos, level);
        craft.shop(b, x, y, z, size, sin, cos, sky.lived, sky.view < 24f);
        float at = craft.busy(b);
        if (b.type == Building.Type.GRANARY && stores != null && sky.view < 60f) {
            craft.stores(stores[0], stores[1], stores[2], x, y, z, size, turned);
        }
        stores = null;
        if (b.type == Building.Type.HUT && glow > 0.3f && sky.night > 0.25f && land.seen(x, z, 0f)) {
            awake.add(new float[]{x, z});
        }
        float[] vent = Village.vent(b.type, look);
        // Hearths are lit for cooking, and all day in winter; an oven and a forge never go out.
        float warm = Math.max(sky.snow, Math.max(hump(sky.day, 0.1f, 0.25f), hump(sky.day, 0.9f, 0.25f)));
        boolean trade = b.type == Building.Type.BAKERY || b.type == Building.Type.FORGE || b.type == Building.Type.TAVERN;
        if (vent != null && sky.view < 130f && (trade || own(b.shapeSeed, 6) < 0.25f + 0.6f * warm)) {
            float vx = vent[0] * size, vz = vent[2] * size, sx = x + vx * cos + vz * sin, sz = z - vx * sin + vz * cos;
            smoke.column(sx, y + vent[1] * size, sz, 0.8f, a * 7f % 1f, 8, (trade ? 0.60f : 0.46f) * (1f + 0.30f * at), Math.min(0.95f, (trade ? 0.75f : 0.60f) + 0.25f * at), b.type == Building.Type.FORGE ? 0.45f : 0.80f, 0f);
        }
        if (b.type == Building.Type.BAKERY) {
            Joinery j = new Joinery(1, false);
            float vx = (j.halfX + 0.95f) * size, vz = (j.halfZ - 0.70f) * size;
            smoke.column(x + vx * cos + vz * sin, y + 1.78f * size, z - vx * sin + vz * cos, 0.8f, a, 6, 0.36f, 0.6f, 0.78f, 0f);
        }
    }

    /** How bright a window is: they are lit one after another as it gets dark, and most are out by midnight. */
    private float lamps(long seed) {
        float n = sky.night, due = 0.16f + 0.42f * own(seed, 9);
        return Ground.smooth(due - 0.12f, due + 0.12f, n) * (0.75f + 0.25f * own(seed, 10));
    }

    private void fire(float x, float y, float z, float size, float seed) {
        for (int k = 0; k < 7; k++) {
            float a = k * 2.4f + seed * 6f, d = k == 0 ? 0f : 0.26f * size, h = Hash.of(k, seed, 1991);
            flames.tongue(x + (float) Math.cos(a) * d, y, z + (float) Math.sin(a) * d, 0.55f * size * (0.8f + 0.4f * h), (k == 0 ? 1.55f : 1.0f) * size * (0.8f + 0.4f * h), (seed + k * 0.37f) % 1f, 0.9f, 0.3f);
        }
        if (sky.view < 60f) {
            flames.embers(x, y + 0.5f * size, z, 7, 0.25f * size, 1.3f, seed, time);
        }
    }

    private float charring;

    /** What burns of a wood or a field. */
    public void burning(List<float[]> all) {
        charring += sky.lived;
        if (charring > 0.5f) {
            charring = 0f;
            for (float[] f : all) {
                ground.scorch(f[0] + 0.5f, f[1] + 0.5f, 1.1f, 0.85f);
            }
        }
        for (float[] f : all) {
            if (!land.seen(f[0], f[1], 3f)) {
                continue;
            }
            float x = f[0] + 0.5f, z = f[1] + 0.5f, y = land.heightAt(x, z), seed = Hash.of(f[0], f[1], 1992);
            fire(x, y, z, 1.25f, seed);
            light(x, y + 1.2f, z, 6f, 0.25f + 0.60f * sky.night);
            smoke.column(x, y + 1.6f, z, 1.2f, seed, 7, 0.75f, 0.55f, 0.22f, 0.8f);
        }
    }

    // ------------------------------------------------------------ what a god does

    /** Light that comes of no fire. */
    public Glow glow() {
        return glow;
    }

    /** Lights up what stands about a place: how far, how strongly. */
    public void lamp(float x, float y, float z, float reach, float strong) {
        light(x, y, z, reach, strong * (0.25f + 0.75f * sky.night));
    }

    /** A puff of dust or smoke. @param grey 0 black .. 1 white */
    public void wisp(float x, float y, float z, float size, float own, float age, float grey, float opacity) {
        smoke.wisp(x, y, z, size, own, age, grey, opacity);
    }

    /** The soul of one who has died, on its way up. @param lived seconds it has been under way */
    public void soul(float x, float y, float z, float size, float lived) {
        aloft.soul(x, y, z, size, lived);
        glow.mote(x, y + 0.45f * size, z, 1.5f * size, 1f, 0.95f, 0.75f, 0.50f);
        for (int k = 0; k < 7; k++) {
            float back = 0.3f + k * 0.42f, sway = (float) Math.sin(lived * 2.2f - k * 0.5f) * 0.18f;
            glow.star(x + sway, y - back, z - sway, (0.34f - 0.035f * k) * size, k * 0.37f + x * 0.1f, 1f, 0.93f, 0.70f, 0.8f - 0.10f * k);
        }
    }

    /** The gold crown over the head of a village. */
    public void crown(float x, float y, float z) {
        aloft.crown(x, y, z, time * 0.8f);
    }

    /** Lightning. @param left how much of it is still to come, 1 .. 0 */
    public void bolt(float x, float z, float left) {
        wonders.bolt(x, land.heightAt(x, z), z, left, sky.view);
        ground.scorch(x, z, 1.3f, 0.9f);
    }

    /** Lightning of a storm somewhere off: seen, and nothing more. */
    public void farBolt(float x, float z, float left) {
        wonders.farBolt(x, land.heightAt(x, z), z, left, sky.view);
    }

    /** Fire over a round of ground. @param much how much of it still burns, 1 .. 0 */
    public void blaze(float x, float z, float reach, float much) {
        wonders.fire(x, z, reach, much, time, land);
        ground.scorch(x, z, reach, 1f - 0.5f * much);
    }

    /** A falling star. @param t 0 first seen .. 0.25 down .. 1 over */
    public void star(float x, float z, float reach, float t) {
        wonders.star(x, land.heightAt(x, z), z, reach, t, time, land);
    }

    /** It has come down: the burn and the hole it leaves. */
    public void struck(float x, float z, float reach) {
        aftermath.star(x, z, reach);
    }

    public void whirlwind(float x, float z) {
        wonders.whirl(x, land.heightAt(x, z), z, time, aloft);
    }

    /** What still smokes of a village that is no more. */
    public void mourning(float x, float z, float much) {
        wonders.mourning(x, z, much, time, land);
    }

    /** A torch on a post, for the watch. */
    public void torch(float x, float z, float seed) {
        float y = land.heightAt(x, z);
        still.add(made(STAKES + 9, false, c -> {
            c.log(0f, -0.1f, 0f, 0f, 1.9f, 0f, 0.06f, 0.05f, Carpentry.PILE, 0.4f, Carpentry.dye(0x94836A, 0.9f), 0f, 0f, -99f);
            c.turned(0f, 1.86f, 0f, new float[]{0.05f, 0.15f, 0.17f, 0.14f}, new float[]{0f, 0.10f, 0.22f, 0.22f}, 9, Carpentry.CAP + 0.5f, Carpentry.dye(0x56524C, 1f), 0f);
        }), x, y, z, 0.62f, seed * 6, 1f, 1f, 1f);
        if (sky.night > 0.12f) {
            flames.tongue(x, y + 1.26f, z, 0.24f, 0.50f, seed, 0.8f, 0.1f);
            light(x, y + 1.5f, z, 4f, 0.55f * sky.night);
        }
    }

    /**
     * The wall about a village: hurdles at first, then stakes, each step of it
     * higher; with four gates in it, and none where a house or water is.
     */
    public void palisade(float cx, float cz, float radius, int strong, double gate, List<Building> buildings, World world) {
        int n = (int) Math.round(2 * Math.PI * radius / 1.02);
        double gap = 1.5 / radius;
        int kind = Math.max(1, Math.min(5, strong)), capped = sky.snow > 0.45f ? 10 : 0;
        for (int i = 0; i < n; i++) {
            double a = (i + 0.5) * 2 * Math.PI / n, off = Math.abs(Math.IEEEremainder(a - gate, Math.PI / 2));
            float x = cx + (float) Math.cos(a) * radius, z = cz + (float) Math.sin(a) * radius;
            if (off < gap || !land.seen(x, z, 2f) || !world.inBounds((int) x, (int) z) || world.isWater((int) x, (int) z) || taken(x, z, buildings)) {
                continue;
            }
            still.add(made(STAKES + kind + capped, screen < 9f, c -> {
                stakes(c, kind);
                if (capped > 0) {
                    lying(c, kind);
                }
            }), x, land.heightAt(x, z) - 0.05f, z, 0.6f, Math.PI / 2 - a, 1f, 1f, 1f);
        }
    }

    private static boolean taken(float x, float z, List<Building> buildings) {
        for (Building b : buildings) {
            if (Math.abs(b.x + 0.5f - x) < 2.1f && Math.abs(b.y + 0.5f - z) < 1.9f) {
                return true;
            }
        }
        return false;
    }

    /** Snow that lies along the top of it. */
    private static void lying(Carpentry c, int strong) {
        float[] white = Carpentry.dye(0xF2F6FF, 1.1f);
        float half = 0.86f;
        if (strong == 1) {
            for (int k = 0; k < 6; k++) {
                float h = Hash.of(k, 3f, 1997), x = -half + (k + 0.5f) * half / 3f, w = half / 6f * (0.75f + 0.45f * h);
                c.log(x - w, 0.835f, 0f, x + w, 0.835f, 0f, 0.045f, 0.030f + 0.02f * h, Carpentry.CAP, 0.4f, white, 0f, 0f, -9f);
            }
            Wayside.ball(c, -half, 1.06f, 0f, 0.075f, 0xF2F6FF);
            return;
        }
        float high = 1.25f + 0.24f * strong, r = half / 7f;
        for (int k = 0; k < 7; k++) {
            // On the points little stays; most of it on their shoulders.
            float h = Hash.of(k, strong, 1995), x = -half + (2 * k + 1) * r, top = high * (0.93f + 0.14f * h);
            c.turned(x, top + 0.03f, 0.03f * (h - 0.5f), new float[]{r * 0.98f, r * 0.80f, 0.01f}, new float[]{0f, 0.12f, 0.27f}, c.plain ? 5 : 8, Carpentry.CAP + 0.4f, white, 0f);
        }
    }

    /** One length of it, along x. */
    private static void stakes(Carpentry c, int strong) {
        float half = 0.86f;
        if (strong == 1) {
            Nature.hurdle(c, -half, 0f, half, 0f, 0.4f);
            c.log(-half, -0.2f, 0f, -half, 1.05f, 0f, 0.06f, 0.05f, Carpentry.PILE, 0.4f, Carpentry.dye(0x94836A, 1f), 0f, 0f, -9f);
            return;
        }
        int n = 7;
        float high = 1.25f + 0.24f * strong, r = half / n;
        for (int k = 0; k < n; k++) {
            float h = Hash.of(k, strong, 1995), x = -half + (2 * k + 1) * r, top = high * (0.93f + 0.14f * h);
            float[] wood = Carpentry.dye(0x94836A, 0.80f + 0.30f * h);
            c.log(x, -0.3f, 0f, x, top, 0.03f * (h - 0.5f), r * 1.04f, r * 0.98f, Carpentry.PILE, h, wood, 0f, 0f, -99f);
            c.turned(x, top - 0.01f, 0.03f * (h - 0.5f), new float[]{r * 0.98f, 0.01f}, new float[]{0f, 0.26f}, c.plain ? 5 : 8, Carpentry.PLANK + h, Carpentry.dye(0xC8B48C, 0.9f), 0f);
        }
        c.beam(0f, high * 0.68f, -0.15f, new float[]{0f, 0.07f, 0f}, new float[]{half, 0f, 0f}, new float[]{0f, 0f, 0.035f}, 0.4f, Carpentry.dye(0x94836A, 1.05f));
        if (strong > 3) {
            // Stones heaped against its foot.
            for (int k = 0; k < 6; k++) {
                float h = Hash.of(k, strong, 1996);
                c.crag(-half + 0.3f * k + 0.1f, 0.14f, 0.22f, (float) Math.cos(h * 7), (float) Math.sin(h * 7), 0.24f, 0.22f + 0.1f * h, 0.20f, h, Carpentry.dye(0xB2ADA2, 0.8f + 0.3f * h), false);
            }
        }
    }

    /** The banner of a village on its pole. */
    public void banner(float x, float z, int tribe) {
        float y = land.heightAt(x, z);
        int f = (int) (wind.flap() * 1.6f) % 12;
        ColorRGBA hue = land.hue(tribe);
        still.add(made(FLAG, false, c -> {
            c.log(0f, -0.2f, 0f, 0f, 10.4f, 0f, 0.095f, 0.05f, Carpentry.PILE, 0.4f, Carpentry.dye(0xA89478, 1f), 0f, 0f, -99f);
            Wayside.ball(c, 0f, 10.5f, 0f, 0.13f, 0xD8B04C);
        }), x, y, z, 0.62f, 0, 0.3f, 1f, 1f);
        double way = Math.atan2(-wind.dirZ(), wind.dirX());
        float r = Smoke.linear(hue.r) * 1.5f, g = Smoke.linear(hue.g) * 1.5f, b = Smoke.linear(hue.b) * 1.5f;
        still.add(made(FLAG + 1 + f, false, c -> cloth(c, f)), x, y + 8.7f * 0.62f, z, 0.62f, 0f, (float) Math.sin(way / 2), 0f, (float) Math.cos(way / 2), r, g, b, 1f, 1f, 0f, 1f, 1f);
    }

    /** One moment of a cloth flying along x; it takes the colour of whoever's it is. */
    private static void cloth(Carpentry c, int f) {
        float[] white = Carpentry.dye(0xE8E4DC, 1f);
        int n = 8;
        float long1 = 2.2f, high = 1.45f;
        for (int k = 0; k < n; k++) {
            float[][] q = new float[4][];
            float[] z = new float[2], x = new float[2];
            for (int e = 0; e < 2; e++) {
                float t = (k + e) / (float) n;
                x[e] = long1 * t;
                z[e] = 0.20f * t * (float) Math.sin(t * 7.5 - f * Math.PI / 6);
            }
            float in0 = k / (float) n * 0.30f, in1 = (k + 1) / (float) n * 0.30f;
            q[0] = new float[]{x[0], in0, z[0]};
            q[1] = new float[]{x[1], in1, z[1]};
            q[2] = new float[]{x[1], high - in1, z[1]};
            q[3] = new float[]{x[0], high - in0, z[0]};
            float dx = x[1] - x[0], dz = z[1] - z[0], l = (float) Math.hypot(dx, dz);
            for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
                // Kind 32 is worn cloth; a wear below nought takes the livery.
                c.corner(q[i][0], q[i][1], q[i][2], -dz / l, 0.25f, dx / l, q[i][0], q[i][1], 32.4f, 0f, white, -1f);
            }
        }
    }

    // ------------------------------------------------------------- who goes about

    /** A village holds a feast. */
    public void feast(float x, float z) {
        manners.feast(x, z);
    }

    /** @param elapsed the time of the simulation, by which graves are dated */
    public void people(List<Npc> all, List<Tribe> living, List<Building> buildings, List<float[]> graves, float elapsed) {
        folk.wet = sky.rain > 0.3f || sky.snow > 0.4f || sky.blizzard > 0.2f;
        folk.foul = Math.min(1f, Math.max(sky.blizzard, 0.55f * sky.rain));
        manners.look(all, buildings, graves, yard.benches(), elapsed, sky, land);
        children.draw(sky, living, buildings);
        for (Npc n : all) {
            if (!n.dead && land.seen((float) n.x, (float) n.y, 2f)) {
                folk.person(n, land.hue(n.group));
            }
        }
        craft.watch(folk.heard, wet);
        craft.work(folk.worked, ripples, wet);
        craft.draw(sky, folk.heard);
        aftermath.watch(folk.heard, sky, wet);
        aftermath.draw(sky, folk.heard);
    }

    /** Somebody of no name who sits or stands about, for the picture behind the menu. */
    public void idler(int who, float x, float z, double heading, boolean byFire) {
        folk.idler(who, x, z, heading, byFire, land.hue(who % 3));
    }

    /** Where a beast is shown: {x, z}. */
    public float[] shown(Animal a) {
        return herds.at(a);
    }

    /** Where one is shown: {x, z}. */
    public float[] shown(Npc n) {
        return manners.at(n);
    }

    /** What stands or goes there that the simulation knows nothing of, or null. */
    public String what(float x, float z) {
        if (children.at(x, z)) {
            return "child";
        }
        String s = wilds.what(x, z);
        s = s == null ? yard.what(x, z) : s;
        return s == null && works.watched(x, z) ? "scarecrow" : s;
    }

    /** It lifts its head and howls. */
    public void howl(Animal wolf) {
        herds.howl(wolf);
    }

    /** How near a wolf is to what one looks at, 0..1. */
    public float dread() {
        return herds.dread();
    }

    public void animals(List<Animal> all, List<Npc> people) {
        herds.look(all, people, sky);
        for (Animal a : all) {
            if (!a.dead && land.seen((float) a.x, (float) a.y, 2f)) {
                folk.animal(a, herds.seat(a));
            }
        }
        wilds.draw(sky, people, scenery.reeds(), herds.dread());
    }

    /** Turned to go along (dx, dz). */
    private static float toward(double dx, double dz) {
        return (float) Math.atan2(dx, dz);
    }

    /** @param y how high over the sea; {@code heading} as the simulation has it; {@code beats} of its wings so far */
    public void bird(float x, float y, float z, double heading, float beats, float size) {
        aloft.bird(x, y, z, toward(Math.cos(heading), Math.sin(heading)), beats, size);
    }

    public void perched(float x, float y, float z, double heading, float size) {
        aloft.perched(x, y, z, toward(Math.cos(heading), Math.sin(heading)), size);
    }

    /** What is smaller than a dot is left out of these. */
    private boolean tiny() {
        return screen < 9f;
    }

    public void butterfly(float x, float y, float z, double heading, float beats, int kind) {
        if (!tiny()) {
            aloft.butterfly(x, y, z, toward(Math.cos(heading), Math.sin(heading)), beats, kind);
        }
    }

    public void bee(float x, float y, float z, double heading) {
        if (!tiny()) {
            aloft.bee(x, y, z, toward(Math.cos(heading), Math.sin(heading)));
        }
    }

    public void fish(float x, float y, float z, double heading, float nose) {
        aloft.fish(x, y, z, toward(Math.cos(heading), Math.sin(heading)), nose);
    }

    public void leaf(float x, float y, float z, float spin, int kind) {
        aloft.leaf(x, y, z, spin, kind, kind > 3 ? 1.7f : 1.15f);
    }

    private static final String TRADER = "trader", SAGE = "sage", ROBBER = "robber", CARAVAN = "caravan";
    private static final ColorRGBA PURPLE = new ColorRGBA(0.55f, 0.30f, 0.62f, 1f), DARK = new ColorRGBA(0.22f, 0.18f, 0.18f, 1f), GREEN = new ColorRGBA(0.34f, 0.52f, 0.30f, 1f);

    /** Whoever is on the road after dark has a light with him. */
    private void lantern(float x, float z) {
        float much = Ground.smooth(0.25f, 0.55f, sky.night);
        if (much > 0.05f) {
            float y = land.heightAt(x, z), swing = 0.06f * (float) Math.sin(time * 2.3f);
            light(x, y + 1.1f, z, 4.2f, 0.45f * much);
            glow.mote(x - 0.30f + swing, y + 0.95f, z - 0.20f, 0.34f, 1f, 0.72f, 0.34f, 0.9f * much);
        }
    }

    public void trader(float x, float z) {
        folk.stranger(TRADER, Figure.Body.NEIGHBOUR, Figure.Item.CROOK, x, z, PURPLE);
        folk.burden(TRADER, Bodies.MULE, 1.3f, PURPLE);
        manners.guest(x, z);
        lantern(x, z);
    }

    public void sage(float x, float z) {
        folk.stranger(SAGE, Figure.Body.MAN, Figure.Item.CROOK, x, z, GREEN);
    }

    public void robber(float x, float z) {
        folk.stranger(ROBBER, Figure.Body.CLOAKED, Figure.Item.SWORD, x, z, DARK);
    }

    public void caravan(float x, float z) {
        folk.stranger(CARAVAN, Figure.Body.MAN, Figure.Item.NONE, x, z, PURPLE);
        folk.burden(CARAVAN, Bodies.MULE, 1.2f, PURPLE);
        folk.burden(CARAVAN, Bodies.MULE, 2.6f, GREEN);
        manners.guest(x, z);
        lantern(x, z);
    }
}
