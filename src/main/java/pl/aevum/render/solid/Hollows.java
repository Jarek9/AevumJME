package pl.aevum.render.solid;

import com.jme3.material.Material;
import com.jme3.math.Matrix4f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.post.SceneProcessor;
import com.jme3.profile.AppProfiler;
import com.jme3.renderer.Camera;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Node;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;

/**
 * The soft dark of corners. A shadow is where the sun does not reach; this is
 * where the sky does not. The world is looked at once from straight above,
 * and every spot then asks how high things stand close round it
 * (Shaders/Hollows.glsllib). Without it houses and trees seem to hover.
 */
public final class Hollows implements SceneProcessor {

    private static final float HIGH = 24f, DEEP = 24f;

    private final int size;
    private final Camera above;
    private final Texture2D depth;
    private final Material ground;
    private final RenderManager manager;
    private ViewPort view;
    private boolean ready;
    private final Vector4f how = new Vector4f();
    private final Matrix4f from = new Matrix4f();

    public Hollows(RenderManager manager, Node world, Material ground, int size) {
        this.size = size;
        this.manager = manager;
        this.ground = ground;
        above = new Camera(size, size);
        above.setParallelProjection(true);
        depth = new Texture2D(size, size, Image.Format.Depth24);
        depth.setMagFilter(Texture.MagFilter.Nearest);
        depth.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
        depth.setWrap(Texture.WrapMode.EdgeClamp);
        FrameBuffer seen = new FrameBuffer(size, size, 1);
        seen.setDepthTarget(FrameBuffer.FrameBufferTarget.newTarget(depth));
        seen.addColorTarget(FrameBuffer.FrameBufferTarget.newTarget(new Texture2D(size, size, Image.Format.RGBA8)));
        view = manager.createPreView("hollows", above);
        view.setClearFlags(true, true, false);
        view.setOutputFrameBuffer(seen);
        view.attachScene(world);
        view.addProcessor(this);
    }

    /** @param wide half the width of the view, {@code high} half its height, about a spot of the ground */
    public void update(float x, float y, float z, float wide, float high) {
        // From far off the corners are too small to be seen.
        float much = 0.92f * (1f - Ground.smooth(40f, 75f, high));
        boolean on = much > 0.01f;
        view.setEnabled(on);
        if (!on) {
            clear();
            return;
        }
        Vector3f way = new Vector3f(0f, -1f, 0f), left = new Vector3f(-0.70710678f, 0f, 0.70710678f), up = way.cross(left);
        above.setAxes(left, up, way);
        float w = wide + 4f, d = high * 1.46f + 14f, dw = 2f * w / size, du = 2f * d / size;
        Vector3f at = new Vector3f(x, y, z);
        float al = (float) Math.floor(at.dot(left) / dw) * dw, au = (float) Math.floor(at.dot(up) / du) * du;
        above.setLocation(left.mult(al).addLocal(up.mult(au)).addLocal(0f, y, 0f));
        above.setFrustum(-HIGH, DEEP, -w, w, d, -d);
        above.update();
        from.set(above.getViewProjectionMatrix());
        how.set(HIGH + DEEP, much, 0f, 0f);
        Crowd.hollowed(depth, from, how);
        ground.setTexture("HollowMap", depth);
        ground.setMatrix4("HollowView", from);
        ground.setVector4("HollowHow", how);
    }

    private void clear() {
        Crowd.hollowed(null, null, null);
        if (ground.getParam("HollowMap") != null) {
            ground.clearParam("HollowMap");
        }
    }

    public void stop() {
        if (view != null) {
            view.clearProcessors();
            view.clearScenes();
            manager.removePreView(view);
            view = null;
            clear();
        }
    }

    @Override
    public void initialize(RenderManager rm, ViewPort vp) {
        ready = true;
    }

    @Override
    public void reshape(ViewPort vp, int w, int h) {
    }

    @Override
    public boolean isInitialized() {
        return ready;
    }

    @Override
    public void preFrame(float tpf) {
        manager.setForcedTechnique("Cast");
    }

    @Override
    public void postQueue(RenderQueue rq) {
    }

    @Override
    public void postFrame(FrameBuffer out) {
        manager.setForcedTechnique(null);
    }

    @Override
    public void cleanup() {
        ready = false;
    }

    @Override
    public void setProfiler(AppProfiler profiler) {
    }
}
