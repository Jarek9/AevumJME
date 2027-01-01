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
import java.nio.IntBuffer;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

/**
 * Prints left in snow, in wet earth and in sand: shoes, paws and hooves.
 *
 * Each is a small quad on the ground, its hollow shaded by the card
 * (Shaders/Print.frag). They are kept in a ring: when it is full the oldest
 * go, faded out before their turn. Nothing is rewritten as they age; the card
 * works that out from the snow that has blown in since. For show only, and
 * not saved.
 */
final class Footprints {

    static final float SHOE = 0f, HOOF = 1f, PAW = 2f, CLOVEN = 4f;
    /** As many as MatDefs/Print.j3md says. */
    private static final int MAX = 7000;
    /** Seconds for a print to fill with blown snow or to weather, and how much sooner while it snows or rains. */
    private static final float FILL = 75f, WEAR = 45f, FALLING = 7f, WASHED = 4f;
    private static final float UPLOAD_EVERY = 0.12f, FARTHEST = 32f;
    /** Toward the eye, so that rough ground does not cut a print. */
    private static final float VX = -0.5145f * 0.08f, VY = 0.686f * 0.08f, VZ = -0.5145f * 0.08f;

    private final SolidWorld.Land land;
    private final Ground ground;
    private final Geometry geom;
    private final Material material;
    private final FloatBuffer pos = BufferUtils.createFloatBuffer(MAX * 4 * 3), tex = BufferUtils.createFloatBuffer(MAX * 4 * 4), look = BufferUtils.createFloatBuffer(MAX * 4 * 4);
    private World world;
    private int next;
    private long made;
    private float fill, worn, snow, wet, since;
    private boolean fresh, seen;

    Footprints(AssetManager assets, SolidWorld.Land land, Ground ground) {
        this.land = land;
        this.ground = ground;
        material = new Material(assets, "MatDefs/Print.j3md");
        IntBuffer index = BufferUtils.createIntBuffer(MAX * 6);
        for (int i = 0; i < MAX; i++) {
            int v = i * 4;
            index.put(v).put(v + 1).put(v + 2).put(v).put(v + 2).put(v + 3);
        }
        index.flip();
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, pos);
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 4, tex);
        mesh.setBuffer(VertexBuffer.Type.Color, 4, look);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, index);
        geom = new Geometry("footprints", mesh);
        geom.setMaterial(material);
        geom.setQueueBucket(RenderQueue.Bucket.Transparent);
        geom.setCullHint(Spatial.CullHint.Always);
    }

    Geometry geometry() {
        return geom;
    }

    /** Another land, or the same one changed. */
    void lay(World world) {
        if (world != this.world) {
            for (int i = 0; i < MAX * 12; i++) {
                pos.put(i, 0f);
            }
            made = 0;
            next = 0;
            fresh = true;
        }
        this.world = world;
    }

    void update(SolidWorld.Sky sky, float wet) {
        snow = sky.snow;
        this.wet = wet;
        seen = sky.view < FARTHEST;
        fill += sky.lived / FILL * (1f + FALLING * sky.blizzard);
        worn += sky.lived / WEAR * (1f + WASHED * sky.rain);
        since += sky.seconds;
        geom.setCullHint(seen && made > 0 ? Spatial.CullHint.Never : Spatial.CullHint.Always);
        material.setFloat("Snow", snow);
        material.setFloat("Fill", fill);
        material.setFloat("Worn", worn);
        material.setFloat("Wet", wet);
        material.setFloat("Newest", made);
        if (fresh && seen && since >= UPLOAD_EVERY) {
            since = 0f;
            fresh = false;
            Mesh m = geom.getMesh();
            m.getBuffer(VertexBuffer.Type.Position).updateData(pos);
            m.getBuffer(VertexBuffer.Type.TexCoord).updateData(tex);
            m.getBuffer(VertexBuffer.Type.Color).updateData(look);
        }
    }

    /**
     * A foot comes down.
     *
     * @param way   as the one who walks is turned
     * @param apart how far to the side of the middle; half is half the length of the print
     */
    void step(float x, float z, float way, float kind, float apart, float half, boolean left) {
        if (!seen || world == null) {
            return;
        }
        float dx = (float) Math.sin(way), dz = (float) Math.cos(way), side = left ? apart : -apart;
        x -= dz * side;
        z += dx * side;
        float soft = softness(x, z);
        if (soft < 0f) {
            return;
        }
        float wide = half * (kind == SHOE ? 0.52f : kind == CLOVEN ? 0.72f : 0.85f);
        int v = next * 4;
        next = (next + 1) % MAX;
        made++;
        fresh = true;
        for (int c = 0; c < 4; c++) {
            float u = c == 1 || c == 2 ? 1f : -1f, w = c >= 2 ? 1f : -1f, px = x + dx * half * u - dz * wide * w, pz = z + dz * half * u + dx * wide * w;
            int p = (v + c) * 3, t = (v + c) * 4;
            pos.put(p, px + VX).put(p + 1, land.heightAt(px, pz) + VY).put(p + 2, pz + VZ);
            tex.put(t, u).put(t + 1, w).put(t + 2, kind + (left ? 0.25f : 0f) + (soft > 0f ? 10f * Math.max(1, Math.round(soft * 10f)) : 0f)).put(t + 3, soft > 0f ? worn : fill);
            look.put(t, dx).put(t + 1, dz).put(t + 2, made).put(t + 3, half / wide);
        }
    }

    /** How well the ground takes a print: nought it is in snow, up to 0.9 in earth, below nought not at all. */
    private float softness(float x, float z) {
        int tx = (int) Math.floor(x), tz = (int) Math.floor(z);
        if (!world.inBounds(tx, tz) || world.isWater(tx, tz)) {
            return -1f;
        }
        float trodden = ground.worn(x, z);
        if (snow > 0.25f) {
            // Not on a way already beaten to slush.
            return trodden < 0.5f ? 0f : -1f;
        }
        Biome b = world.biomeAt(tx, tz);
        float k = b == Biome.SAND ? 0.55f + 0.2f * wet : b == Biome.MOUNTAIN ? 0f : Math.max(0.30f * wet, 0.9f * wet * Math.min(1f, trodden * 2f));
        return k < 0.15f ? -1f : Math.min(0.9f, k);
    }
}
