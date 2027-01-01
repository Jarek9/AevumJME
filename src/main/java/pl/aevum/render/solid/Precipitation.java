package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.Random;

/**
 * Whatever is falling, drawn by the graphics card.
 *
 * The mesh is built once - thousands of quads, each just a few random numbers
 * - and the shader moves them (see Precip.vert). The weather sets only how
 * many fall, how fast and how bright: a drizzle is a few streaks, a storm a
 * grey veil of them, a blizzard a swirl of flakes.
 */
final class Precipitation {

    /** Quads in each mesh; a downpour draws them all. */
    private static final int RAIN_DROPS = 15000;
    private static final int SNOW_FLAKES = 12000;

    private final Node node = new Node("precipitation");
    private final Geometry rain;
    private final Geometry snow;
    private final Material rainMat;
    private final Material snowMat;

    Precipitation(AssetManager assets) {
        rainMat = new Material(assets, "MatDefs/Precip.j3md");
        rainMat.setColor("Color", new ColorRGBA(0.80f, 0.85f, 0.92f, 1f));
        rainMat.setFloat("Fall", 36f);
        rain = geometry("rain", RAIN_DROPS, 11L, rainMat);

        snowMat = new Material(assets, "MatDefs/Precip.j3md");
        snowMat.setBoolean("Snow", true);
        snowMat.setColor("Color", new ColorRGBA(0.97f, 0.98f, 1f, 1f));
        snowMat.setFloat("Fall", 4.6f);
        snow = geometry("snow", SNOW_FLAKES, 23L, snowMat);
        node.setCullHint(Spatial.CullHint.Always);
    }

    Node node() {
        return node;
    }

    private Geometry geometry(String name, int count, long seed, Material mat) {
        // Over 65536 vertices would overflow a short index.
        if (count * 4 > 65536) {
            throw new IllegalStateException("too many particles for 16-bit indices");
        }
        Random r = new Random(seed);
        FloatBuffer pos = BufferUtils.createFloatBuffer(count * 4 * 3);
        FloatBuffer tex = BufferUtils.createFloatBuffer(count * 4 * 4);
        ShortBuffer idx = BufferUtils.createShortBuffer(count * 6);
        float[][] corners = {{-1f, -1f}, {1f, -1f}, {1f, 1f}, {-1f, 1f}};
        for (int i = 0; i < count; i++) {
            float sx = r.nextFloat(), sy = r.nextFloat(), sz = r.nextFloat();
            float density = r.nextFloat(), speed = r.nextFloat();
            for (float[] c : corners) {
                pos.put(sx).put(sy).put(sz);
                tex.put(c[0]).put(c[1]).put(density).put(speed);
            }
            int v = (i * 4) & 0xFFFF;
            idx.put((short) v).put((short) (v + 1)).put((short) (v + 2))
               .put((short) v).put((short) (v + 2)).put((short) (v + 3));
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, pos);
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 4, tex);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, idx);
        // The positions are seeds, not places; the box is wherever the camera is.
        mesh.setBound(new BoundingBox(Vector3f.ZERO, 1e6f, 1e6f, 1e6f));
        Geometry g = new Geometry(name, mesh);
        g.setMaterial(mat);
        g.setQueueBucket(RenderQueue.Bucket.Transparent);
        g.setCullHint(Spatial.CullHint.Never);
        node.attachChild(g);
        return g;
    }

    /**
     * Each frame: what is falling, round which point, at what zoom.
     *
     * @param falling how hard, 0..1, and whether it is {@code snowing}
     * @param light   the light of the hour, as the screen shows it
     * @param zoom    half-height of the view in tiles; the box and the
     *                streaks grow with it so the weather fills any view and a
     *                drop stays about a pixel wide
     */
    void update(float falling, boolean snowing, ColorRGBA light, float time, float fx, float fy, float fz, float zoom, Wind air) {
        float step = Math.max(0f, Math.min(0.1f, time - lastTime));
        lastTime = time;
        boolean any = falling > 0.03f;
        node.setCullHint(any ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
        if (!any) {
            return;
        }
        float wind = air.at(fx, fz);
        rain.setCullHint(snowing ? Spatial.CullHint.Always : Spatial.CullHint.Never);
        snow.setCullHint(snowing ? Spatial.CullHint.Never : Spatial.CullHint.Always);
        float box = Math.max(40f, zoom * 1.7f);
        Material m = snowing ? snowMat : rainMat;
        // By night one sees what little light there is in them, not their own white.
        float k = snowing ? 0.97f : 0.86f;
        m.setColor("Color", new ColorRGBA(k * (0.25f + 0.75f * light.r), k * (0.25f + 0.75f * light.g), k * (0.29f + 0.75f * light.b), 1f));
        m.setFloat("Time", time);
        m.setVector3("Focus", new Vector3f(fx, fy, fz));
        m.setFloat("Box", box);
        m.setFloat("Height", Math.max(40f, zoom * 1.5f));
        // Particles per area stay the same as the box grows with the zoom,
        // so zoomed out the weather thins rather than piling up.
        float area = (40f * 40f) / (box * box);
        if (snowing) {
            m.setFloat("Density", Math.min(1f, (0.15f + 0.85f * falling) * Math.max(0.35f, area)));
            blow(m, air, 2f + 6f * wind, step);
            m.setFloat("Width", 0.058f + zoom * 0.0062f);
            m.setFloat("Alpha", 0.85f);
        } else {
            m.setFloat("Density", Math.min(1f, (0.12f + 0.88f * falling) * Math.max(0.35f, area)));
            blow(m, air, 3f + 11f * wind, step);
            m.setFloat("Width", 0.018f + zoom * 0.0022f);
            m.setFloat("Length", 0.58f + zoom * 0.024f);
            m.setFloat("Alpha", 0.17f + 0.20f * falling);
        }
    }

    private float lastTime;
    private final Vector2f moved = new Vector2f();

    /**
     * Slants what falls downwind. How far it has drifted is added up: time
     * times the wind, as it was, threw every flake aside when the wind changed.
     */
    private void blow(Material m, Wind air, float speed, float step) {
        Vector2f drift = new Vector2f(air.dirX() * speed, air.dirZ() * speed);
        moved.addLocal(drift.x * step, drift.y * step);
        m.setVector2("Drift", drift);
        m.setVector2("Moved", moved.clone());
    }
}
