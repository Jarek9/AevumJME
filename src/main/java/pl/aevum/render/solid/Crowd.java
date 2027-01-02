package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.instancing.InstancedGeometry;
import com.jme3.shader.VarType;
import com.jme3.texture.Texture2D;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Many things of few kinds: all that share a mesh are drawn in one go.
 *
 * A wood is some dozens of trees told apart by where they stand, how they are
 * turned and how tall they are. So the card keeps each mesh once, and gets
 * sixteen numbers for each one that is in view; see Shaders/Timber.vert.
 * Told anew each frame: begin, add what is to be seen, end.
 */
final class Crowd {

    private static final int EACH = 16;
    /** Frames without one of its kind after which a heap is taken away. */
    private static final int IDLE = 240;
    private static final BoundingBox ANYWHERE = new BoundingBox(Vector3f.ZERO, 1e6f, 1e6f, 1e6f);

    /** All of one mesh. */
    private static final class Heap extends InstancedGeometry {

        private FloatBuffer data;
        private VertexBuffer buffer;
        private VertexBuffer[] all;
        private int count, idle;

        Heap(Mesh mesh, Material material) {
            super("crowd");
            setMesh(mesh);
            setMaterial(material);
            setCullHint(Spatial.CullHint.Always);
            room(8);
        }

        private void room(int n) {
            FloatBuffer more = BufferUtils.createFloatBuffer(n * EACH);
            if (data != null) {
                data.flip();
                more.put(data);
                BufferUtils.destroyDirectBuffer(data);
            }
            data = more;
        }

        private void send() {
            data.flip();
            if (buffer == null) {
                buffer = new VertexBuffer(VertexBuffer.Type.InstanceData);
                buffer.setInstanced(true);
                buffer.setupData(VertexBuffer.Usage.Stream, EACH, VertexBuffer.Format.Float, data);
                all = new VertexBuffer[]{buffer};
            } else {
                buffer.updateData(data);
            }
        }

        @Override
        public int getNumVisibleInstances() {
            return count;
        }

        @Override
        public VertexBuffer[] getAllInstanceData() {
            return all;
        }

        @Override
        protected void updateWorldBound() {
            // What is out of view was never added.
            refreshFlags &= ~RF_BOUND;
            worldBound = ANYWHERE;
        }
    }

    private final Node node;
    private final Material material;
    private final Map<Mesh, Heap> heaps = new IdentityHashMap<>();
    private int shown, corners;

    Crowd(Node parent, Material material) {
        this.material = material;
        node = new Node("crowd");
        parent.attachChild(node);
    }

    Material material() {
        return material;
    }

    void begin() {
        for (Heap h : heaps.values()) {
            h.count = 0;
            h.data.clear();
        }
        shown = 0;
        corners = 0;
    }

    /** One that stands upright, turned about its foot. */
    void add(Mesh mesh, float x, float y, float z, float size, double turned, float snow, float glow, float tall) {
        add(mesh, x, y, z, size, 0f, (float) Math.sin(turned * 0.5), 0f, (float) Math.cos(turned * 0.5), 1f, 1f, 1f, 0f, 1f, snow, glow, tall);
    }

    /** The same with a shade of its own, which the leaves take and the wood does not. */
    void add(Mesh mesh, float x, float y, float z, float size, double turned, float snow, float tall, float r, float g, float b) {
        add(mesh, x, y, z, size, 0f, (float) Math.sin(turned * 0.5), 0f, (float) Math.cos(turned * 0.5), r, g, b, 1f, 1f, snow, 1f, tall);
    }

    /**
     * @param qx    the way it is turned, as a quaternion
     * @param r     the colour of its cloth, {@code dyed} whether it has one
     * @param there how much of it is to be seen, 0..1
     * @param snow  how much of the snow that lies stays on it
     * @param glow  how bright its coals and windows are
     * @param tall  how high it has grown, against the whole of it
     */
    void add(Mesh mesh, float x, float y, float z, float size, float qx, float qy, float qz, float qw,
             float r, float g, float b, float dyed, float there, float snow, float glow, float tall) {
        if (mesh.getVertexCount() == 0) {
            return;
        }
        Heap h = heaps.get(mesh);
        if (h == null) {
            h = new Heap(mesh, material);
            heaps.put(mesh, h);
            node.attachChild(h);
        }
        if (h.data.remaining() < EACH) {
            h.room(h.data.capacity() / EACH * 2);
        }
        h.data.put(x).put(y).put(z).put(size).put(qx).put(qy).put(qz).put(qw).put(r).put(g).put(b).put(dyed).put(there).put(snow).put(glow).put(tall);
        h.count++;
        shown++;
        corners += mesh.getTriangleCount() * 3;
    }

    void end() {
        for (Iterator<Heap> all = heaps.values().iterator(); all.hasNext();) {
            Heap h = all.next();
            if (h.count > 0) {
                h.idle = 0;
                h.send();
                h.setCullHint(Spatial.CullHint.Never);
            } else {
                h.setCullHint(Spatial.CullHint.Always);
                if (++h.idle > IDLE) {
                    h.removeFromParent();
                    if (h.buffer != null) {
                        h.buffer.dispose();
                    }
                    BufferUtils.destroyDirectBuffer(h.data);
                    all.remove();
                }
            }
        }
    }

    /** For tests: how many were shown, how many draws that took, and triangles. */
    int[] counts() {
        int draws = 0;
        for (Heap h : heaps.values()) {
            draws += h.count > 0 ? 1 : 0;
        }
        return new int[]{shown, draws, corners / 3};
    }

    // ------------------------------------------------------------ the material

    /** Every material of this kind, for what goes to all of them. */
    private static final Set<Material> ALL = Collections.newSetFromMap(new WeakHashMap<>());

    static Material timber(AssetManager assets, boolean sways) {
        Material m = new Material(assets, "MatDefs/Timber.j3md");
        m.setVector3("Sun", new Vector3f((float) Eye.SUN.x, (float) Eye.SUN.y, (float) Eye.SUN.z));
        if (sways) {
            m.setBoolean("Sway", true);
        }
        ALL.add(m);
        return m;
    }

    /** For people and beasts: lit round the edges, for them to stand out from the grass. */
    static Material living(AssetManager assets) {
        Material m = timber(assets, false);
        m.setBoolean("Alive", true);
        return m;
    }

    /** What the sun sees, from where and how to read it; see Sunlight. Null for no shadows. */
    static void sunlit(Texture2D depth, Matrix4f from, Vector4f how) {
        for (Material m : ALL) {
            if (depth == null) {
                if (m.getParam("ShadeMap") != null) {
                    m.clearParam("ShadeMap");
                }
                continue;
            }
            m.setTexture("ShadeMap", depth);
            m.setMatrix4("ShadeView", from);
            m.setVector4("ShadeHow", how);
        }
    }

    /** What is seen from straight above; see Hollows. Null for none. */
    static void hollowed(Texture2D depth, Matrix4f from, Vector4f how) {
        for (Material m : ALL) {
            if (depth == null) {
                if (m.getParam("HollowMap") != null) {
                    m.clearParam("HollowMap");
                }
                continue;
            }
            m.setTexture("HollowMap", depth);
            m.setMatrix4("HollowView", from);
            m.setVector4("HollowHow", how);
        }
    }

    /** The colour of what comes from the sun, and of what comes from the sky. */
    static void tones(Vector3f sun, Vector3f sky) {
        for (Material m : ALL) {
            m.setVector3("SunTone", sun);
            m.setVector3("SkyTone", sky);
        }
    }

    static void light(Material m, float time, ColorRGBA tint, float clouds, float mist, Wind air, float snow, float wet) {
        m.setFloat("Time", time % 1000f);
        m.setColor("Tint", tint);
        m.setFloat("Clouds", clouds);
        m.setFloat("Mist", mist);
        m.setVector2("Air", air.air());
        m.setFloat("Snow", snow);
        m.setFloat("Wet", wet);
        m.setFloat("Wind", air.strength());
        m.setVector2("Gusts", air.gusts());
        m.setFloat("Across", air.across());
    }

    static void fires(Material m, Vector4f[] fires, int count) {
        if (count > 0) {
            m.setParam("Fires", VarType.Vector4Array, fires);
        }
        m.setInt("FireCount", count);
    }
}
