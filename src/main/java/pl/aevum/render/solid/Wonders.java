package pl.aevum.render.solid;

import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.Random;

/**
 * What a god lets loose on the land: lightning, a falling star, fire from
 * nowhere, a whirlwind; and the smoke over a village that is no more. Made of
 * the same fire, smoke and stone as everything else, so that it lights what
 * is round it and is seen in the water.
 */
final class Wonders {

    /** Lights something up: where, how far, how strongly. */
    interface Lamp {
        void light(float x, float y, float z, float reach, float strong);
    }

    private final Flames flames;
    private final Smoke smoke;
    private final Crowd crowd;
    private final Lamp lamp;
    private final Mesh[] stones = new Mesh[3];
    private Mesh star, plank;

    Wonders(Flames flames, Smoke smoke, Crowd crowd, Lamp lamp) {
        this.flames = flames;
        this.smoke = smoke;
        this.crowd = crowd;
        this.lamp = lamp;
    }

    private static float hash(int k, int salt) {
        return Hash.of(k, salt, 2003);
    }

    // --------------------------------------------------------------- lightning

    /**
     * @param left how much of it is still to come, 1 .. 0
     * @param view half the height of the view: it reaches out over the top of it
     */
    void bolt(float x, float y, float z, float left, float view) {
        // It strikes three times down the same road, each time a little otherwise.
        float beat = (1f - left) * 3f;
        int stroke = Math.min(2, (int) beat);
        float in = beat - stroke, bright = (1f - in * in) * (stroke == 0 ? 1f : stroke == 1 ? 0.75f : 0.45f);
        Random r = new Random(Float.floatToIntBits(x * 31f + z) * 31L + stroke / 2);
        float high = view * 2.6f, lean = (r.nextFloat() - 0.5f) * high * 0.45f;
        thread(r, x, y, z, 0f, 0f, lean, high, view * 0.014f, bright, 6, 0);
        flames.flash(x, y + view * 0.01f, z, view * 0.34f, 0.30f * bright);
        flames.flash(x, y + view * 0.01f, z, view * 0.14f, 0.60f * bright);
        lamp.light(x, y + 2f, z, 15.5f, 0.95f * bright);
        flames.embers(x, y + 0.2f, z, 44, 0.9f, 3.4f, 0.3f, 1f - left + 3f);
        smoke.column(x, y + 0.2f, z, 0.9f, 0.3f, 6, 0.55f, 0.5f * (1f - left), 0.25f, 0.5f);
    }

    void farBolt(float x, float y, float z, float left, float view) {
        float beat = (1f - left) * 2f, in = beat - (int) beat, bright = (1f - in * in) * (beat < 1f ? 0.75f : 0.45f);
        Random r = new Random(Float.floatToIntBits(x * 31f + z) * 31L);
        float high = view * 2.2f;
        thread(r, x, y, z, 0f, 0f, (r.nextFloat() - 0.5f) * high * 0.5f, high, view * 0.007f, bright, 6, 0);
        flames.flash(x, y, z, view * 0.22f, 0.22f * bright);
    }

    /** A crooked thread between two points of the screen's plane, halved and thrown aside again and again. */
    private void thread(Random rng, float x, float y, float z, float ax, float ay, float bx, float by, float half, float bright, int halvings, int depth) {
        int n = 1 << halvings;
        float[] px = new float[n + 1], py = new float[n + 1];
        px[0] = ax;
        py[0] = ay;
        px[n] = bx;
        py[n] = by;
        float throwBy = (float) Math.hypot(bx - ax, by - ay) * 0.13f;
        for (int step = n; step > 1; step /= 2, throwBy *= 0.56f) {
            for (int i = step / 2; i < n; i += step) {
                px[i] = (px[i - step / 2] + px[i + step / 2]) * 0.5f + (float) rng.nextGaussian() * throwBy;
                py[i] = (py[i - step / 2] + py[i + step / 2]) * 0.5f + (float) rng.nextGaussian() * throwBy * 0.35f;
            }
        }
        for (int i = 0; i < n; i++) {
            // The main thread keeps its strength; a branch dies out along its length.
            float from = depth == 0 ? 1f : 1f - i / (float) n, to = depth == 0 ? 1f : 1f - (i + 1f) / n;
            flames.lightning(x, y, z, px[i], py[i], px[i + 1], py[i + 1], half * (0.45f + 0.55f * from), half * (0.45f + 0.55f * to), bright * from, bright * to);
            if (depth < 2 && i > n / 8 && i < n - 1 && rng.nextFloat() < (depth == 0 ? 0.13f : 0.08f)) {
                // Downwards and out, as the thread itself comes down.
                float len = (float) Math.hypot(bx - ax, by - ay) * (0.12f + 0.22f * rng.nextFloat()), side = rng.nextBoolean() ? 1f : -1f, a = 0.45f + 0.5f * rng.nextFloat();
                float ex = px[i] + side * (float) Math.sin(a) * len, ey = Math.max(0.5f, py[i] - (float) Math.cos(a) * len);
                thread(rng, x, y, z, px[i], py[i], ex, ey, half * 0.5f, bright * 0.55f, halvings - 2, depth + 1);
            }
        }
    }

    // -------------------------------------------------------------------- fire

    /** Fire all over a round of ground. @param much how much of it still burns, 1 .. 0 */
    void fire(float x, float z, float reach, float much, float time, SolidWorld.Land land) {
        int n = Math.min(90, (int) (10 + reach * reach * 1.1f));
        for (int k = 0; k < n; k++) {
            if (hash(k, 1) > much * 1.15f) {
                continue;
            }
            float a = k * 2.39996f, d = reach * (float) Math.sqrt((k + 0.5f) / n), fx = x + (float) Math.cos(a) * d, fz = z + (float) Math.sin(a) * d;
            float h = hash(k, 2), size = (0.7f + 0.7f * h) * (0.45f + 0.55f * much), y = land.heightAt(fx, fz);
            // Half of them have climbed to where the crowns of trees are, and in front of them.
            float up = k % 2 == 0 ? 0f : 0.6f + 1.1f * h, out = k % 2 == 0 ? 0.3f : 2.4f;
            for (int t = 0; t < 3; t++) {
                flames.tongue(fx + (t - 1) * 0.24f * size, y + up, fz - (t - 1) * 0.24f * size, 0.62f * size, (t == 1 ? 1.7f : 1.05f) * size, (h * 7f + t * 0.37f) % 1f, 0.95f, out);
            }
            if (k % 5 == 0) {
                flames.embers(fx, y + 0.5f, fz, 6, 0.5f, 2.0f, h, time);
            }
            if (k % 7 == 0) {
                smoke.column(fx, y + 1.3f * size, fz, 1.2f, h, 7, 1.0f, 0.55f * much, 0.16f, 0.9f);
            }
        }
        for (int k = 0; k < 3; k++) {
            float a = k * 2.1f;
            lamp.light(x + (float) Math.cos(a) * reach * 0.5f, land.heightAt(x, z) + 1.5f, z + (float) Math.sin(a) * reach * 0.5f, Math.min(15f, 5f + reach * 1.4f), 0.85f * much);
        }
    }

    // --------------------------------------------------------- the falling star

    private Mesh stone(int k) {
        if (stones[k] == null) {
            Carpentry c = new Carpentry();
            c.crag(0f, 0f, 0f, 1f, 0f, 0.30f, 0.26f, 0.24f, 0.2f + 0.3f * k, Carpentry.dye(0x5E564C, 1f), false);
            stones[k] = c.mesh();
        }
        return stones[k];
    }

    /** It comes down from behind, out of the sky. @param t 0 first seen .. 0.25 down .. 1 over */
    void star(float x, float y, float z, float reach, float t, float time, SolidWorld.Land land) {
        if (star == null) {
            Carpentry c = new Carpentry();
            c.crag(0f, 0f, 0f, 1f, 0f, 1.05f, 0.95f, 0.95f, 0.37f, Carpentry.dye(0x4A3A30, 1f), true);
            star = c.mesh();
        }
        if (t < 0.25f) {
            float up = 1f - t / 0.25f, far = 18f * up;
            float sx = x + far * 0.55f, sz = z - far * 0.15f, sy = y + far * 1.15f;
            crowd.add(star, sx, sy, sz, 0.9f, (float) Math.sin(time * 5f) * 0.7f, 0.5f, 0f, 0.5f, 1f, 1f, 1f, 0f, 1f, 0f, 1f, 1f);
            for (int k = 0; k < 26; k++) {
                // Fire and smoke torn off it, back along the way it came.
                float b = k * 0.42f, w = 1f - k / 30f, h = hash(k, 3);
                flames.tongue(sx + b * 0.55f + (h - 0.5f) * 0.5f, sy + b * 1.15f - 0.9f, sz - b * 0.15f + (hash(k, 4) - 0.5f) * 0.5f, 1.5f * w, 2.3f * w, h, 1f, 1.2f);
                if (k % 4 == 1) {
                    smoke.column(sx + b * 0.55f, sy + b * 1.15f, sz - b * 0.15f, 1.2f, h, 4, 1.1f, 0.5f, 0.2f, 0.7f);
                }
            }
            flames.embers(sx, sy, sz, 24, 0.8f, 3f, 0.7f, time);
            lamp.light(sx, sy, sz, 15f, 0.9f);
            return;
        }
        float e = (t - 0.25f) / 0.75f, left = 1f - e;
        if (e < 0.18f) {
            flames.flash(x, y + 1.2f, z, reach * 1.3f, 1.2f * (1f - e / 0.18f));
        }
        lamp.light(x, y + 2f, z, 15.5f, 0.95f * left);
        // A ring of fire runs out, and dust before it.
        float ring = reach * 1.15f * (1f - (1f - e) * (1f - e) * (1f - e));
        for (int k = 0; k < 40; k++) {
            float a = k * 6.2832f / 40f, h = hash(k, 5), d = ring * (0.86f + 0.2f * h), fx = x + (float) Math.cos(a) * d, fz = z + (float) Math.sin(a) * d, fy = land.heightAt(fx, fz);
            if (left > 0.25f) {
                flames.tongue(fx, fy, fz, 1.0f * left, 1.7f * left * (0.7f + 0.6f * h), h, 1f, 0.3f);
            }
            if (k % 4 == 0) {
                smoke.column(fx, fy + 0.2f, fz, 0.7f, h, 4, 1.3f, 0.55f * left, 0.45f, 0.1f);
            }
        }
        // The hole it has made burns on.
        for (int k = 0; k < 14; k++) {
            float a = k * 2.4f, d = reach * 0.30f * (float) Math.sqrt(k / 14f), h = hash(k, 6), fx = x + (float) Math.cos(a) * d, fz = z + (float) Math.sin(a) * d;
            flames.tongue(fx, land.heightAt(fx, fz), fz, 1.1f * (0.3f + 0.7f * left), 2.6f * (0.25f + 0.75f * left) * (0.7f + 0.6f * h), h, 1f, 0.3f);
        }
        smoke.column(x, y + 1f, z, 0.9f, 0.4f, 16, 2.6f, 0.75f * Math.min(1f, left * 2f), 0.14f, 1f);
        flames.embers(x, y + 0.6f, z, 40, reach * 0.35f, 4.5f, 0.2f, time);
        // Earth and stones thrown up, and down again.
        float s = e * 2.2f;
        for (int k = 0; k < 26 && s < 1.25f; k++) {
            float a = k * 2.39996f, h = hash(k, 7), out = reach * (0.5f + 0.8f * h) * s, up = (7f + 7f * hash(k, 8)) * s * (1f - s / (0.85f + 0.4f * h));
            float fx = x + (float) Math.cos(a) * out, fz = z + (float) Math.sin(a) * out;
            if (up > 0f) {
                crowd.add(stone(k % 3), fx, land.heightAt(fx, fz) + up, fz, 0.6f + 0.9f * h, s * (9f + 5f * h), 0f, 0f, 1f);
            }
        }
    }

    // ------------------------------------------------------------ the whirlwind

    private final Quaternion way = new Quaternion(), tip = new Quaternion();

    void whirl(float x, float y, float z, float time, Aloft aloft) {
        float high = 15f;
        for (int k = 0; k < 210; k++) {
            // Each climbs in its own time, round and round, wider as it goes.
            float h = hash(k, 9), up = (time * (0.16f + 0.08f * h) + hash(k, 10)) % 1f, wide = 0.5f + 3.4f * up * up + 0.5f * up;
            float a = time * (7.5f - 4.0f * up) + k * 2.39996f, bend = (float) Math.sin(time * 0.9f + up * 2.6f) * 1.5f * up;
            float thick = Math.min(1f, up * 7f) * Math.min(1f, (1f - up) * 3.5f);
            smoke.wisp(x + bend + (float) Math.cos(a) * wide, y + up * high, z - bend * 0.5f + (float) Math.sin(a) * wide, 0.70f + 1.45f * up, h, up, 0.40f + 0.10f * h + 0.17f * (float) Math.sin(a + 2.2f), 0.86f * thick);
        }
        for (int k = 0; k < 34; k++) {
            // Dust driven round its foot.
            float a = -time * (5f - 1.4f * hash(k, 11)) - k * 2.4f, d = 1.3f + 2.9f * hash(k, 11);
            smoke.wisp(x + (float) Math.cos(a) * d, y + 0.35f, z + (float) Math.sin(a) * d, 0.95f + 0.5f * hash(k, 12), hash(k, 12), 0.3f, 0.66f, 0.40f);
        }
        if (plank == null) {
            Carpentry c = new Carpentry();
            c.beam(0f, 0f, 0f, new float[]{0.5f, 0f, 0f}, new float[]{0f, 0.035f, 0f}, new float[]{0f, 0f, 0.11f}, 0.4f, Carpentry.dye(0x94795A, 1f));
            plank = c.mesh();
        }
        for (int k = 0; k < 34; k++) {
            float h = hash(k, 13), up = (time * (0.20f + 0.12f * h) + hash(k, 14)) % 1f, wide = 1.1f + 3.9f * up, a = time * (6f - 3f * up) + k * 2.39996f;
            float fx = x + (float) Math.cos(a) * wide, fy = y + 0.3f + up * high * 0.8f, fz = z + (float) Math.sin(a) * wide;
            if (k % 3 == 0) {
                way.fromAngleNormalAxis(time * (3f + 4f * h) + k, Vector3f.UNIT_Y).multLocal(tip.fromAngleNormalAxis(time * (5f + 3f * h), Vector3f.UNIT_X));
                crowd.add(plank, fx, fy, fz, 0.7f + 0.5f * h, way.getX(), way.getY(), way.getZ(), way.getW(), 1f, 1f, 1f, 0f, 1f, 0f, 0f, 1f);
            } else {
                aloft.leaf(fx, fy, fz, time * (6f + 4f * h) + k, k % 4, 1.2f);
            }
        }
    }

    /** Smoke and flakes of ash over what is left of a village. */
    void mourning(float x, float z, float much, float time, SolidWorld.Land land) {
        for (int k = 0; k < 6; k++) {
            float fx = x - 3.5f + 7f * hash(k, 15), fz = z - 3.5f + 7f * hash(k, 16), y = land.heightAt(fx, fz);
            smoke.column(fx, y + 0.3f, fz, 0.6f, hash(k, 17), 9, 0.95f, 0.5f * much, 0.24f, 0.25f);
            flames.embers(fx, y + 0.2f, fz, 14, 1.4f, 1.1f, hash(k, 18), time);
        }
    }
}
