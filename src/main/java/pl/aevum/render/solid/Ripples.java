package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.util.Random;
import pl.aevum.world.World;

/**
 * What moves on the water leaves its mark on it: rings round a leaping fish,
 * a boat at its rope or whoever wades, and froth where the swell meets a rock
 * or a post.
 *
 * Each is a flat quad on the surface that swells and fades, its waves drawn
 * by the card (Shaders/Ripple.frag). For show only.
 */
public final class Ripples {

    private static final int MAX = 420, MOST = 60;
    private static final float[] QX = {-1, 1, 1, -1, 1, -1}, QZ = {-1, -1, 1, -1, 1, 1};
    private static final float RING = 0f, FOAM = 1f, COLLAR = 3f, LIFT = 0.04f;

    /** Each: x, z, age, life, half its width at first and at last, strength, kind, its own number. */
    private final float[][] all = new float[MAX][9];
    private int count, collars;
    private final float[][] collar = new float[MOST][5];
    private float clock;
    private final Random rng = new Random(311);
    private final Geometry geom;
    private final Material material;
    private final FloatBuffer pos = BufferUtils.createFloatBuffer((MAX + MOST) * 18), tex = BufferUtils.createFloatBuffer((MAX + MOST) * 24), col = BufferUtils.createFloatBuffer((MAX + MOST) * 24);
    private World world;
    private boolean frozen;
    private float view = 1000f;

    Ripples(AssetManager assets) {
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, pos);
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 4, tex);
        mesh.setBuffer(VertexBuffer.Type.Color, 4, col);
        material = new Material(assets, "MatDefs/Ripple.j3md");
        geom = new Geometry("ripples", mesh);
        geom.setMaterial(material);
        geom.setQueueBucket(RenderQueue.Bucket.Transparent);
        geom.setCullHint(Spatial.CullHint.Always);
    }

    Geometry geometry() {
        return geom;
    }

    void lay(World world) {
        if (world != this.world) {
            count = 0;
        }
        this.world = world;
    }

    /** Whether something happens in this picture that happens so often on the average. */
    boolean now(float chance) {
        return rng.nextFloat() < chance;
    }

    float any() {
        return rng.nextFloat();
    }

    /** Something has struck the water: rings, one inside the other, and a little froth. */
    public void splash(float x, float z, float strength) {
        ring(x, z, 0.12f, 0.70f + 0.75f * strength, 1.5f + 0.6f * strength, 0.55f + 0.4f * strength);
        foam(x, z, 0.09f, 0.32f + 0.18f * strength, 0.6f, 0.6f * strength);
    }

    /** Somebody goes here; where that is through water, it shows. */
    void wade(float x, float z, float way, float seconds) {
        int tx = (int) Math.floor(x), tz = (int) Math.floor(z);
        if (view > 30f || world == null || !world.inBounds(tx, tz) || !world.isWater(tx, tz) || !now(seconds * 4f)) {
            return;
        }
        ring(x, z, 0.10f, 0.60f, 1.0f, 0.6f);
        if (now(0.5f)) {
            foam(x - 0.2f * (float) Math.sin(way), z - 0.2f * (float) Math.cos(way), 0.08f, 0.26f, 0.7f, 0.5f);
        }
    }

    void ring(float x, float z, float from, float to, float seconds, float strength) {
        add(RING, x, z, from, to, seconds, strength);
    }

    void foam(float x, float z, float from, float to, float seconds, float strength) {
        add(FOAM, x, z, from, to, seconds, strength);
    }

    /** The froth that is always about a rock, {@code round} to where the stone goes under; asked for anew for every picture. */
    void collar(float x, float z, float round, float own, float strength) {
        if (collars < MOST) {
            float[] c = collar[collars++];
            c[0] = x;
            c[1] = z;
            c[2] = round / 0.56f;
            c[3] = own;
            c[4] = Math.min(1f, strength);
        }
    }

    private void add(float kind, float x, float z, float from, float to, float seconds, float strength) {
        if (count >= MAX || frozen) {
            return;
        }
        float[] r = all[count++];
        r[0] = x;
        r[1] = z;
        r[2] = 0f;
        r[3] = seconds;
        r[4] = from;
        r[5] = to;
        r[6] = Math.min(1f, strength);
        r[7] = kind;
        r[8] = rng.nextFloat();
    }

    void update(SolidWorld.Sky sky) {
        frozen = sky.ice > 0.35f;
        view = sky.view;
        for (int i = count - 1; i >= 0; i--) {
            float[] r = all[i];
            r[2] += sky.seconds;
            if (r[2] >= r[3] || frozen) {
                all[i] = all[--count];
                all[count] = r;
            }
        }
        clock = (clock + sky.seconds) % 1000f;
        int round = frozen ? 0 : collars;
        collars = 0;
        if (count + round == 0) {
            geom.setCullHint(Spatial.CullHint.Always);
            return;
        }
        material.setColor("Tint", sky.light);
        pos.clear();
        tex.clear();
        col.clear();
        for (int i = 0; i < round; i++) {
            float[] r = collar[i];
            for (int c = 0; c < 6; c++) {
                pos.put(r[0] + QX[c] * r[2]).put(LIFT).put(r[1] + QZ[c] * r[2]);
                tex.put(QX[c]).put(QZ[c]).put(r[3]).put(clock);
                col.put(r[4]).put(COLLAR).put(r[2] * Ground.PACE).put(0f);
            }
        }
        for (int i = 0; i < count; i++) {
            float[] r = all[i];
            // A ring slows as it spreads.
            float t = r[2] / r[3], half = r[4] + (r[5] - r[4]) * (1f - (1f - t) * (1f - t));
            for (int c = 0; c < 6; c++) {
                pos.put(r[0] + QX[c] * half).put(LIFT).put(r[1] + QZ[c] * half);
                tex.put(QX[c]).put(QZ[c]).put(r[8]).put(t);
                // The waves are as long as in the measure the card was made for.
                col.put(r[6]).put(r[7]).put(half * Ground.PACE).put(0f);
            }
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
        geom.setCullHint(Spatial.CullHint.Never);
    }
}
