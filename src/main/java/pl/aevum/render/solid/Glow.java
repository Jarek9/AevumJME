package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;

/**
 * Light that comes of no fire: motes and stars, shafts out of the sky, the
 * northern lights, and vapours that creep along the ground. One mesh of
 * quads, written anew for every picture; what each is, is worked out in
 * Shaders/Glow.frag.
 */
public final class Glow {

    private static final int MOST = 3000;
    private static final int MOTE = 0, STAR = 1, SHAFT = 2, VAPOUR = 3, CURTAIN = 4, BOW = 5, RING = 6, POOL = 7, BEAM = 8;
    private static final float[] QX = {-1, 1, 1, -1, 1, -1}, QY = {-1, -1, 1, -1, 1, 1};

    private final Geometry geom;
    private final Material material;
    private final FloatBuffer pos = BufferUtils.createFloatBuffer(MOST * 18), tex = BufferUtils.createFloatBuffer(MOST * 24), col = BufferUtils.createFloatBuffer(MOST * 24);
    private int count;
    private boolean drawnEmpty;

    Glow(AssetManager assets) {
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.TexCoord, 4, tex);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        material = new Material(assets, "MatDefs/Glow.j3md");
        geom = new Geometry("glow", m);
        geom.setMaterial(material);
        geom.setQueueBucket(RenderQueue.Bucket.Transparent);
        geom.setCullHint(com.jme3.scene.Spatial.CullHint.Never);
        begin();
        end(0f);
    }

    Geometry geometry() {
        return geom;
    }

    void begin() {
        count = 0;
        pos.clear();
        tex.clear();
        col.clear();
    }

    private static float part(float own) {
        return 0.999f * (own - (float) Math.floor(own));
    }

    /** A quad that faces the eye. */
    private void facing(float x, float y, float z, float halfWide, float halfHigh, float kind, float age, float r, float g, float b, float a) {
        if (count >= MOST || a <= 0.004f) {
            return;
        }
        count++;
        for (int c = 0; c < 6; c++) {
            float across = QX[c] * halfWide, up = QY[c] * halfHigh;
            pos.put(x + Eye.RX * across + Eye.UX * up).put(y + Eye.UY * up).put(z + Eye.RZ * across + Eye.UZ * up);
            tex.put(QX[c]).put(QY[c]).put(kind).put(age);
            col.put(r).put(g).put(b).put(a);
        }
    }

    /** One that stands upright on a line of the ground. */
    private void standing(float x0, float y0, float z0, float x1, float y1, float z1, float high, float kind, float from, float to, float r, float g, float b, float a) {
        if (count >= MOST || a <= 0.004f) {
            return;
        }
        count++;
        for (int c = 0; c < 6; c++) {
            boolean far = QX[c] > 0;
            pos.put(far ? x1 : x0).put((far ? y1 : y0) + (QY[c] > 0 ? high : 0f)).put(far ? z1 : z0);
            tex.put(QX[c]).put(QY[c]).put(kind).put(far ? to : from);
            col.put(r).put(g).put(b).put(a);
        }
    }

    /** A point of light with a halo round it. */
    public void mote(float x, float y, float z, float size, float r, float g, float b, float a) {
        facing(x, y, z, size, size, MOTE, 0f, r, g, b, a);
    }

    /** One that twinkles. */
    public void star(float x, float y, float z, float size, float own, float r, float g, float b, float a) {
        facing(x, y, z, size, size, STAR + part(own), 0f, r, g, b, a);
    }

    /** Light standing on a place, {@code wide} across at its foot, going up {@code high} tiles. */
    public void shaft(float x, float y, float z, float wide, float high, float own, float r, float g, float b, float a) {
        float w = wide * 0.70710678f;
        standing(x + w, y, z - w, x - w, y, z + w, high, SHAFT + part(own), 0f, 1f, r, g, b, a);
    }

    public void vapour(float x, float y, float z, float size, float own, float r, float g, float b, float a) {
        facing(x, y, z, size, size, VAPOUR + part(own), 0f, r, g, b, a);
    }

    /** A piece of a curtain of northern light, from {@code from} to {@code to} of its length. */
    public void curtain(float x0, float y0, float z0, float x1, float y1, float z1, float high, float own, float from, float to, float r, float g, float b, float a) {
        standing(x0, y0, z0, x1, y1, z1, high, CURTAIN + part(own), from, to, r, g, b, a);
    }

    /** Light of a low sun slanting through the air, over all that stands there; from the upper left of the screen, where the sun is. */
    void beam(float x, float y, float z, float halfWide, float halfLong, float own, float r, float g, float b, float a) {
        if (count >= MOST || a <= 0.004f) {
            return;
        }
        count++;
        float px = x + Eye.TX * LIFT, py = y + Eye.TY * LIFT, pz = z + Eye.TZ * LIFT;
        for (int c = 0; c < 6; c++) {
            float w = QX[c] * halfWide, l = QY[c] * halfLong, across = w * 0.87f - l * 0.50f, up = w * 0.50f + l * 0.87f;
            pos.put(px + Eye.RX * across + Eye.UX * up).put(py + Eye.UY * up).put(pz + Eye.RZ * across + Eye.UZ * up);
            tex.put(QX[c]).put(QY[c]).put(BEAM + part(own)).put(0f);
            col.put(r).put(g).put(b).put(a);
        }
    }

    /** How far toward the eye a beam is drawn, for no roof to cut it. */
    private static final float LIFT = 14f;

    /** Snow driven along over the ground: a vapour drawn out sideways. */
    void drift(float x, float y, float z, float halfWide, float halfHigh, float own, float r, float g, float b, float a) {
        facing(x, y, z, halfWide, halfHigh, VAPOUR + part(own), 0f, r, g, b, a);
    }

    public void rainbow(float x, float y, float z, float half, float a) {
        facing(x, y, z, half, half, BOW, 0f, 1f, 1f, 1f, a);
    }

    /** A ring lying on the ground. */
    public void ring(float x, float y, float z, float half, float r, float g, float b, float a) {
        if (count >= MOST || a <= 0.004f) {
            return;
        }
        count++;
        for (int c = 0; c < 6; c++) {
            pos.put(x + QX[c] * half).put(y).put(z + QY[c] * half);
            tex.put(QX[c]).put(QY[c]).put(RING).put(0f);
            col.put(r).put(g).put(b).put(a);
        }
    }

    /** Light out of a window, lying on the ground: four corners {x, y, z}, the first two by the wall. */
    void pool(float[][] q, float own, float r, float g, float b, float a) {
        if (count >= MOST || a <= 0.004f) {
            return;
        }
        count++;
        int[] fan = {0, 1, 2, 0, 2, 3};
        for (int c : fan) {
            pos.put(q[c][0]).put(q[c][1]).put(q[c][2]);
            tex.put(c == 0 || c == 3 ? -1f : 1f).put(c < 2 ? -1f : 1f).put(POOL + part(own)).put(0f);
            col.put(r).put(g).put(b).put(a);
        }
    }

    void end(float time) {
        material.setFloat("Time", time % 1000f);
        if (count == 0 && drawnEmpty) {
            pos.rewind().limit(9);
            tex.rewind().limit(12);
            col.rewind().limit(12);
            return;
        }
        drawnEmpty = count == 0;
        if (count == 0) {
            for (int c = 0; c < 3; c++) {
                pos.put(0f).put(-1000f).put(0f);
                tex.put(0f).put(0f).put(0f).put(0f);
                col.put(0f).put(0f).put(0f).put(0f);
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
    }
}
