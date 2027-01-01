package pl.aevum.render;

import java.util.ArrayList;
import java.util.List;
import pl.aevum.render.solid.SolidWorld;
import pl.aevum.sim.Building;
import pl.aevum.sim.Tree;
import pl.aevum.world.World;

/**
 * What is seen behind the menu: a village on a winter evening, snow coming
 * down on its roofs and its people round the fire. It stands on a fair piece
 * of whatever land there is, and is no part of the world: nothing of it is
 * known to the simulation.
 */
final class TitleScene {

    private static final float ROUND = 13.5f;

    private static final Building.Type[] HOUSES = {Building.Type.GRANARY, Building.Type.HUT, Building.Type.TAVERN, Building.Type.HUT, Building.Type.WELL, Building.Type.HUT,
        Building.Type.MILL, Building.Type.HUT, Building.Type.BAKERY, Building.Type.HUT, Building.Type.PEN, Building.Type.HUT, Building.Type.TOWNHALL, Building.Type.HUT};
    /** Where each stands from the fire, so that none hides it. */
    private static final int[][] PLACES = {{5, 1}, {1, 5}, {5, 5}, {-5, 1}, {2, -4}, {-4, 5}, {9, 2}, {-8, -3}, {1, 9}, {-3, -7}, {8, -4}, {5, 9}, {9, 7}, {3, -9}};

    private final List<Building> houses = new ArrayList<>();
    private final List<Tree> firs = new ArrayList<>(), bare = new ArrayList<>();
    private World of;
    private float x, z;
    private Building fire;

    /** Whether a place lies within the village. */
    boolean covers(float ax, float az) {
        return Math.hypot(ax - x, az - z) < ROUND + 1f;
    }

    float x() {
        return x;
    }

    float z() {
        return z;
    }

    /** Looks for level dry ground with a wood about it. */
    void settle(World world, List<Tree> trees, Hearing.Heights land) {
        if (of == world) {
            return;
        }
        of = world;
        float best = -Float.MAX_VALUE;
        int w = world.getWidth(), h = world.getHeight();
        for (int cx = 30; cx < w - 30; cx += 9) {
            for (int cz = 30; cz < h - 30; cz += 9) {
                float wet = 0f, low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
                for (int i = -2; i <= 2; i++) {
                    for (int k = -2; k <= 2; k++) {
                        int ax = cx + i * 7, az = cz + k * 7;
                        wet += world.isWater(ax, az) ? 1f : 0f;
                        float y = land.at(ax, az);
                        low = Math.min(low, y);
                        high = Math.max(high, y);
                    }
                }
                if (wet > 0f) {
                    continue;
                }
                float wood = 0f;
                for (Tree t : trees) {
                    float d = (float) Math.hypot(t.x - cx, t.y - cz);
                    wood += d > ROUND && d < 30f ? (float) Math.min(1.0, t.size) : 0f;
                }
                float good = Math.min(70f, wood) - (high - low) * 12f;
                if (good > best) {
                    best = good;
                    x = cx + 0.5f;
                    z = cz + 0.5f;
                }
            }
        }
        if (best == -Float.MAX_VALUE) {
            x = w * 0.5f;
            z = h * 0.5f;
        }
        firs.clear();
        bare.clear();
        for (int i = 0; i < 260; i++) {
            // A wood all round, thicker behind the village than before it.
            double a = i * 2.39996, d = ROUND + 3.0 + 22.0 * Math.sqrt(i / 260.0) + 1.6 * Math.sin(i * 7.3);
            int ax = (int) (x + Math.cos(a) * d), az = (int) (z + Math.sin(a) * d);
            boolean before = Math.cos(a) + Math.sin(a) < -0.2;
            if (!world.inBounds(ax, az) || world.isWater(ax, az) || before && i % 3 != 0) {
                continue;
            }
            Tree t = new Tree(ax, az, 1.1, i * 7919L + 13L, 1.0);
            t.size = 0.6 + 0.6 * ((i * 37) % 100) / 100.0;
            (i % 5 == 0 ? bare : firs).add(t);
        }
        houses.clear();
        fire = new Building(Building.Type.BONFIRE, (int) x, (int) z, 77L);
        fire.progress = 1.0;
        houses.add(fire);
        for (int i = 0; i < HOUSES.length; i++) {
            Building b = new Building(HOUSES[i], (int) x + PLACES[i][0], (int) z + PLACES[i][1], 1000L + i * 7919L);
            b.progress = 1.0;
            houses.add(b);
        }
    }

    /** Evening, deep winter, snow falling; whatever the world itself has. */
    static void dress(SolidWorld.Sky sky) {
        sky.night = 0.66f;
        sky.snow = 0.92f;
        sky.rain = 0f;
        sky.blizzard = 0.40f;
        sky.drought = 0f;
        sky.ice = 1f;
        sky.day = 0.98f;
        sky.year = 3.5f;
        sky.light.set(0.56f, 0.60f, 0.80f, 1f);
    }

    void draw(SolidWorld solid, World world, float seconds) {
        // The ways worn by those who really live there are not to be seen.
        solid.paths(houses, List.of(), seconds);
        solid.trees(firs, true);
        solid.trees(bare);
        for (Building b : houses) {
            solid.building(b, 1, false, 6);
        }
        solid.palisade(x, z, ROUND, 3, Math.PI * 1.25, houses, world);
        solid.banner(x + 2.6f, z + 2.4f, 0);
        for (int i = 0; i < 11; i++) {
            // Most about the fire, a few on their way home.
            double a = i * 0.72 + 0.3, d = i < 8 ? 2.1 + 0.35 * (i % 3) : 4.2 + i % 3;
            float ax = x + (float) (Math.cos(a) * d), az = z + (float) (Math.sin(a) * d);
            solid.idler(i, ax, az, a + Math.PI, i < 8);
        }
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.5;
            solid.torch(x + (float) Math.cos(a) * 7.4f, z + (float) Math.sin(a) * 7.4f, i * 0.23f);
        }
    }
}
