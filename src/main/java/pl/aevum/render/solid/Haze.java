package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

/**
 * Mist on the water at daybreak.
 *
 * Long low banks lie over rivers, lakes and fens, drift with what wind there
 * is, thin out where they stray over dry land, and are gone an hour after
 * sunrise. Each bank follows from the wind's travel and the map alone, so
 * nothing has to be kept or spawned.
 */
final class Haze {

    private static final int MAX = 420;
    private static final int CELL = 5;
    private static final float[] QX = {-1, 1, 1, -1, 1, -1}, QY = {-1, -1, 1, -1, 1, 1};

    private final SolidWorld.Land land;
    private final Material material;
    private int wide, deep;
    private final Geometry geom;
    private final FloatBuffer pos, tex, col;
    /** How much mist the ground at each cell's corner gives off, 0..1. */
    private float[] damp = new float[1];
    private int count;
    private float spread = 1f;

    Haze(AssetManager assets, SolidWorld.Land land) {
        this.land = land;
        pos = BufferUtils.createFloatBuffer(MAX * 6 * 3);
        tex = BufferUtils.createFloatBuffer(MAX * 6 * 4);
        col = BufferUtils.createFloatBuffer(MAX * 6 * 4);
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, pos);
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 4, tex);
        mesh.setBuffer(VertexBuffer.Type.Color, 4, col);
        material = Smoke.material(assets);
        geom = new Geometry("haze", mesh);
        geom.setMaterial(material);
        geom.setQueueBucket(RenderQueue.Bucket.Transparent);
        geom.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
    }

    Geometry geometry() {
        return geom;
    }

    int count() {
        return count;
    }

    /** Looks over a land for where mist would lie. */
    void lay(World world) {
        wide = (world.getWidth() - 1) / CELL + 1;
        deep = (world.getHeight() - 1) / CELL + 1;
        damp = new float[(wide + 1) * (deep + 1)];
        for (int j = 0; j <= deep; j++) {
            for (int i = 0; i <= wide; i++) {
                int wet = 0, grass = 0, all = 0;
                for (int dz = -6; dz <= 6; dz += 2) {
                    for (int dx = -6; dx <= 6; dx += 2) {
                        int x = i * CELL + dx, z = j * CELL + dz;
                        if (world.inBounds(x, z)) {
                            all++;
                            wet += world.isWater(x, z) ? 1 : 0;
                            grass += world.biomeAt(x, z) == Biome.GRASS ? 1 : 0;
                        }
                    }
                }
                float share = all == 0 ? 0f : wet / (float) all, meadow = all == 0 ? 0f : grass / (float) all;
                // Banks and narrow water most; the open sea has its own wind. In the meadows it keeps to the hollows.
                float k = Math.min(1f, share * 3.5f) * (1f - 0.75f * Math.max(0f, (share - 0.6f) / 0.4f));
                float hollow = Ground.smooth(0.38f, 0.60f, Ground.noise(i * CELL * 0.06f + 41f, j * CELL * 0.06f));
                damp[j * (wide + 1) + i] = Math.max(k, 0.80f * meadow * hollow);
            }
        }
    }

    private float dampAt(float x, float z) {
        float gx = x / CELL, gz = z / CELL;
        int i = (int) Math.floor(gx), j = (int) Math.floor(gz);
        if (i < 0 || j < 0 || i >= wide || j >= deep) {
            return 0f;
        }
        float u = gx - i, v = gz - j;
        int o = j * (wide + 1) + i;
        return (damp[o] * (1 - u) + damp[o + 1] * u) * (1 - v) + (damp[o + wide + 1] * (1 - u) + damp[o + wide + 2] * u) * v;
    }

    /** @param thick 0 none .. 1 a white morning */
    void update(float time, float thick, Wind air, float x, float z, float zoom, com.jme3.math.ColorRGBA tint) {
        count = 0;
        material.setFloat("Time", time % 1000f);
        material.setColor("Tint", tint);
        if (thick <= 0.01f) {
            geom.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
            return;
        }
        pos.clear();
        tex.clear();
        col.clear();
        Vector2f gone = air.air().divideLocal(Ground.PACE);
        // From high up fewer and broader banks do for the same mist.
        spread = Math.max(1f, zoom / 20f);
        int reach = (int) Math.ceil(zoom * 2.1f / CELL) + 1;
        int ci = (int) Math.floor((x - gone.x) / CELL), cj = (int) Math.floor((z - gone.y) / CELL);
        for (int ring = 0; ring <= reach && count < MAX; ring++) {
            for (int j = -ring; j <= ring; j++) {
                int step = Math.abs(j) == ring ? 1 : Math.max(1, ring * 2);
                for (int i = -ring; i <= ring && count < MAX; i += step) {
                    bank(ci + i, cj + j, gone, time, thick);
                }
            }
        }
        if (count == 0) {
            geom.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
            return;
        }
        pos.flip();
        tex.flip();
        col.flip();
        Mesh m = geom.getMesh();
        m.getBuffer(VertexBuffer.Type.Position).updateData(pos);
        m.getBuffer(VertexBuffer.Type.TexCoord).updateData(tex);
        m.getBuffer(VertexBuffer.Type.Color).updateData(col);
        m.updateCounts();
        m.updateBound();
        geom.updateModelBound();
        geom.setCullHint(com.jme3.scene.Spatial.CullHint.Never);
    }

    private void bank(int i, int j, Vector2f gone, float time, float thick) {
        float a = hash(i, j, 0), b = hash(i, j, 1), c = hash(i, j, 2);
        float x = (i + a) * CELL + gone.x, z = (j + b) * CELL + gone.y;
        // It gathers and thins by itself, slowly.
        float swell = 0.65f + 0.35f * (float) Math.sin(time * (0.05f + 0.04f * c) + c * 40f);
        float kept = Math.max(0f, Math.min(1f, (1.25f / (spread * spread) - hash(i, j, 4)) / 0.25f));
        float k = dampAt(x, z) * thick * swell * kept;
        if (k < 0.04f) {
            return;
        }
        count++;
        float broad = (4.0f + 2.8f * c) * (0.4f + 0.6f * spread), high = broad * 0.40f;
        float y = Math.max(0f, land.heightAt(x, z)) + 0.5f;
        // Drawn over what stands in it: far enough toward the eye that the
        // ground does not cut it off in a straight line.
        float lift = high * 1.1f + 0.6f;
        float px = x + Eye.TX * lift, py = y + Eye.TY * lift, pz = z + Eye.TZ * lift;
        float seed = hash(i, j, 3), age = 0.30f + 0.12f * (float) Math.sin(time * 0.06f + seed * 30f);
        float alpha = 0.52f * Math.min(1f, k * 1.25f);
        for (int q = 0; q < 6; q++) {
            float r = QX[q] * broad, u = QY[q] * high;
            pos.put(px + Eye.RX * r + Eye.UX * u).put(py + Eye.UY * u).put(pz + Eye.RZ * r + Eye.UZ * u);
            tex.put(QX[q]).put(QY[q]).put(seed).put(age);
            // Below nought: mist, not smoke.
            col.put(0.80f).put(0f).put(alpha).put(-1f);
        }
    }

    private static float hash(int i, int j, int k) {
        int h = i * 0x9E3779B1 ^ j * 0x85EBCA77 ^ k * 0xC2B2AE3D;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }
}
