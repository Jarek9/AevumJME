package pl.aevum.render.solid;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.List;
import java.util.stream.IntStream;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

/**
 * The land itself: one net of squares, and what is painted on it.
 *
 * The colours, where the water is and what kind of ground lies where are
 * painted here out of the biomes and the heights; the blades of grass, the
 * waves, the snow and the rain are worked out for each dot of the screen by
 * Shaders/Terrain.frag. Paths and grazed meadows are maps of their own, which
 * change while one looks.
 */
final class Ground {

    /** Dots to a tile of the painted colours; of the kinds of ground and of the paths half as many. */
    private static final int FINE = 4, COARSE = 2;
    /** How the patterns of the shader measure against a tile; Terrain.vert has the same. */
    static final float PACE = 1.7f;
    private static final float WATER_LEVEL = 0.37f;
    /** Tiles round a changed one that have to be painted anew with it. */
    private static final int ROUND = 9;

    /** As bright as they are in full light; deep water, water, sand, grass, forest, hill, mountain, snow. */
    private static final float[][] HUES = {{0.77f, 0.70f, 0.47f}, {0.77f, 0.70f, 0.47f}, {0.77f, 0.70f, 0.47f}, {0.375f, 0.475f, 0.205f}, {0.25f, 0.355f, 0.155f}, {0.44f, 0.44f, 0.29f}, {0.55f, 0.53f, 0.50f}, {0.93f, 0.95f, 0.97f}};

    private final Material material;
    private final Geometry land;
    private World world;
    private float[][] height;
    private int w, h;
    private byte[][] kindOf;
    private float[][] deep;
    private byte[] colors, kinds, wild, wear, grass;
    private Texture2D colorMap, kindMap, wildMap, wearMap, grassMap;

    Ground(AssetManager assets) {
        material = new Material(assets, "MatDefs/Terrain.j3md");
        GroundTiles.prepare();
        for (String tile : TILES) {
            // Even, until the real ones are drawn.
            Texture2D plain = map(1, 1, Image.Format.RGBA8, new byte[4], 1);
            send(plain, new byte[]{127, 127, 127, 0});
            plain.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
            material.setTexture(tile, plain);
        }
        material.setColor("Color", ColorRGBA.White);
        for (String nought : new String[]{"Time", "Snow", "Frost", "Ice", "Clouds", "Mist", "Wind", "Wet", "Puddle", "Rain"}) {
            material.setFloat(nought, 0f);
        }
        material.setFloat("Bloom", 1f);
        material.setFloat("Zoom", 100f);
        material.setVector2("Air", new Vector2f());
        material.setVector2("Gusts", new Vector2f());
        land = new Geometry("terrain", new Mesh());
        land.setMaterial(material);
    }

    private static final String[] TILES = {"GrainMap", "LitterMap", "HerbMap", "WaterMap"};
    private boolean grained;

    /** Puts the grain of the ground on it as soon as it has been drawn. */
    void grain() {
        Texture2D[] made = grained ? null : GroundTiles.textures();
        if (made != null) {
            for (int i = 0; i < TILES.length; i++) {
                material.setTexture(TILES[i], made[i]);
            }
            grained = true;
        }
    }

    Geometry geometry() {
        return land;
    }

    Material material() {
        return material;
    }

    /** Takes over a land, or what has changed in it since the last time. */
    void lay(World world, float[][] height) {
        boolean anew = this.world == null || w != world.getWidth() || h != world.getHeight();
        this.world = world;
        this.height = height;
        w = world.getWidth();
        h = world.getHeight();
        if (anew) {
            kindOf = new byte[w][h];
            deep = new float[w][h];
            colors = new byte[w * FINE * h * FINE * 4];
            kinds = new byte[w * COARSE * h * COARSE * 4];
            wild = new byte[w * COARSE * h * COARSE * 4];
            wear = new byte[w * COARSE * h * COARSE * 4];
            burnt = new byte[w * COARSE * h * COARSE];
            scars = false;
            grass = new byte[w * h];
            colorMap = map(w * FINE, h * FINE, Image.Format.RGBA8, colors, 8);
            kindMap = map(w * COARSE, h * COARSE, Image.Format.RGBA8, kinds, 1);
            wildMap = map(w * COARSE, h * COARSE, Image.Format.RGBA8, wild, 1);
            wearMap = map(w * COARSE, h * COARSE, Image.Format.RGBA8, wear, 4);
            grassMap = map(w, h, Image.Format.Luminance8, grass, 1);
            material.setTexture("ColorMap", colorMap);
            material.setTexture("KindMap", kindMap);
            material.setTexture("WildMap", wildMap);
            material.setTexture("WearMap", wearMap);
            material.setTexture("GrassMap", grassMap);
            material.setFloat("Shoal", (float) (Math.log(1.2 * FINE) / Math.log(2)));
        }
        int x0 = w, x1 = -1, z0 = h, z1 = -1;
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                byte k = (byte) world.biomeAt(x, z).ordinal();
                float e = (float) world.elevationAt(x, z);
                if (anew || k != kindOf[x][z] || e != deep[x][z]) {
                    kindOf[x][z] = k;
                    deep[x][z] = e;
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    z0 = Math.min(z0, z);
                    z1 = Math.max(z1, z);
                }
            }
        }
        if (x1 < 0) {
            return;
        }
        survey();
        net(anew);
        paint(Math.max(0, x0 - ROUND), Math.min(w, x1 + ROUND + 1), Math.max(0, z0 - ROUND), Math.min(h, z1 + ROUND + 1));
        send(colorMap, colors);
        send(kindMap, kinds);
        send(wildMap, wild);
        graze(0, w);
    }

    /** For each corner of the tiles, how many tiles of water lie before it. */
    private int[] waters;

    private void survey() {
        waters = new int[(w + 1) * (h + 1)];
        for (int z = 0; z < h; z++) {
            int row = 0;
            for (int x = 0; x < w; x++) {
                row += world.isWater(x, z) ? 1 : 0;
                waters[(z + 1) * (w + 1) + x + 1] = waters[z * (w + 1) + x + 1] + row;
            }
        }
    }

    /** Whether there is water anywhere in a rectangle of the map. */
    boolean watery(float x0, float z0, float x1, float z1) {
        if (waters == null) {
            return false;
        }
        int a = Math.max(0, Math.min(w, (int) Math.floor(x0))), b = Math.max(0, Math.min(w, (int) Math.ceil(x1)));
        int c = Math.max(0, Math.min(h, (int) Math.floor(z0))), d = Math.max(0, Math.min(h, (int) Math.ceil(z1)));
        return b > a && d > c && waters[d * (w + 1) + b] - waters[c * (w + 1) + b] - waters[d * (w + 1) + a] + waters[c * (w + 1) + a] > 0;
    }

    private static Texture2D map(int w, int h, Image.Format format, byte[] of, int sharp) {
        Texture2D t = new Texture2D(new Image(format, w, h, BufferUtils.createByteBuffer(of.length), ColorSpace.Linear));
        t.setMagFilter(Texture.MagFilter.Bilinear);
        t.setMinFilter(Texture.MinFilter.Trilinear);
        t.setWrap(Texture.WrapMode.EdgeClamp);
        t.setAnisotropicFilter(sharp);
        return t;
    }

    private static void send(Texture2D map, byte[] of) {
        ByteBuffer b = map.getImage().getData(0);
        b.clear();
        b.put(of).flip();
        map.getImage().setUpdateNeeded();
    }

    private void net(boolean anew) {
        int across = w + 1, down = h + 1;
        if (anew) {
            int rim = 2 * (w + h), sea = 8;
            FloatBuffer pos = BufferUtils.createFloatBuffer((across * down + rim + sea) * 3), tex = BufferUtils.createFloatBuffer((across * down + rim + sea) * 2);
            IntBuffer idx = BufferUtils.createIntBuffer((w * h + rim + 4) * 6);
            for (int z = 0; z < down; z++) {
                for (int x = 0; x < across; x++) {
                    pos.put(x).put(height[x][z]).put(z);
                    tex.put(x / (float) w).put(z / (float) h);
                }
            }
            for (int z = 0; z < h; z++) {
                for (int x = 0; x < w; x++) {
                    int a = z * across + x, b = a + 1, c = a + across, d = c + 1;
                    // Cut the way that bends the ground less.
                    if (Math.abs(height[x][z] - height[x + 1][z + 1]) < Math.abs(height[x + 1][z] - height[x][z + 1])) {
                        idx.put(a).put(c).put(d).put(a).put(d).put(b);
                    } else {
                        idx.put(a).put(c).put(b).put(b).put(c).put(d);
                    }
                }
            }
            // Where the map ends the land breaks off in a cliff, and there is open sea all round.
            int foot = across * down;
            for (int k = 0; k < rim; k++) {
                int x = k < w ? k : k < w + h ? w : k < 2 * w + h ? 2 * w + h - k : 0, z = k < w ? 0 : k < w + h ? k - w : k < 2 * w + h ? h : rim - k, n = (k + 1) % rim;
                int x1 = n < w ? n : n < w + h ? w : n < 2 * w + h ? 2 * w + h - n : 0, z1 = n < w ? 0 : n < w + h ? n - w : n < 2 * w + h ? h : rim - n;
                pos.put(x).put(-0.15f).put(z);
                tex.put(x / (float) w).put(z / (float) h);
                idx.put(z * across + x).put(z1 * across + x1).put(foot + k).put(foot + k).put(z1 * across + x1).put(foot + n);
            }
            foot += rim;
            float[] deepest = deepest();
            for (int k = 0; k < sea; k++) {
                float far = k < 4 ? 0f : SEA;
                pos.put((k & 3) == 0 || (k & 3) == 3 ? -far : w + far).put(-0.02f).put((k & 3) < 2 ? -far : h + far);
                tex.put(deepest[0]).put(deepest[1]);
            }
            for (int k = 0; k < 4; k++) {
                int n = (k + 1) % 4;
                idx.put(foot + k).put(foot + n).put(foot + 4 + n).put(foot + k).put(foot + 4 + n).put(foot + 4 + k);
            }
            Mesh m = new Mesh();
            m.setBuffer(VertexBuffer.Type.Position, 3, (FloatBuffer) pos.flip());
            m.setBuffer(VertexBuffer.Type.TexCoord, 2, (FloatBuffer) tex.flip());
            m.setBuffer(VertexBuffer.Type.Index, 3, (IntBuffer) idx.flip());
            m.updateCounts();
            m.updateBound();
            land.setMesh(m);
        } else {
            VertexBuffer at = land.getMesh().getBuffer(VertexBuffer.Type.Position);
            FloatBuffer pos = (FloatBuffer) at.getData();
            for (int z = 0; z < down; z++) {
                for (int x = 0; x < across; x++) {
                    pos.put((z * across + x) * 3 + 1, height[x][z]);
                }
            }
            at.updateData(pos);
            land.getMesh().updateBound();
        }
        land.updateModelBound();
    }

    /** How far the sea goes on beyond the map. */
    private static final float SEA = 700f;

    /** Where on the map the water is deepest: the sea beyond it is of that colour. */
    private float[] deepest() {
        float least = Float.MAX_VALUE;
        float[] at = {0f, 0f};
        for (int x = 2; x < w - 2; x++) {
            for (int z = 2; z < h - 2; z++) {
                if (deep[x][z] < least) {
                    least = deep[x][z];
                    at[0] = (x + 0.5f) / w;
                    at[1] = (z + 0.5f) / h;
                }
            }
        }
        return at;
    }

    // ------------------------------------------------------------ the painting

    private float high(float x, float z) {
        int i = Math.max(0, Math.min(w - 1, (int) x)), k = Math.max(0, Math.min(h - 1, (int) z));
        float s = Math.max(0f, Math.min(1f, x - i)), t = Math.max(0f, Math.min(1f, z - k));
        float a = height[i][k] + (height[i + 1][k] - height[i][k]) * s, b = height[i][k + 1] + (height[i + 1][k + 1] - height[i][k + 1]) * s;
        return a + (b - a) * t;
    }

    /** How high the ground lies by the map's own measure, under water too. */
    private float raw(float x, float z) {
        int i = Math.max(0, Math.min(w - 1, (int) x)), k = Math.max(0, Math.min(h - 1, (int) z)), i1 = Math.min(w - 1, i + 1), k1 = Math.min(h - 1, k + 1);
        float s = Math.max(0f, Math.min(1f, x - i)), t = Math.max(0f, Math.min(1f, z - k));
        float a = deep[i][k] + (deep[i1][k] - deep[i][k]) * s, b = deep[i][k1] + (deep[i1][k1] - deep[i][k1]) * s;
        return a + (b - a) * t;
    }

    private void weights(float x, float z, float[] out) {
        float fx = x - 0.5f, fz = z - 0.5f;
        int i = (int) Math.floor(fx), k = (int) Math.floor(fz);
        float s = smooth(0.15f, 0.85f, fx - i), t = smooth(0.15f, 0.85f, fz - k);
        for (int c = 0; c < 4; c++) {
            int a = Math.max(0, Math.min(w - 1, i + (c & 1))), b = Math.max(0, Math.min(h - 1, k + (c >> 1)));
            out[kindOf[a][b]] += 0.25f * ((c & 1) == 0 ? 1f - s : s) * ((c >> 1) == 0 ? 1f - t : t);
        }
    }

    private void paint(int x0, int x1, int z0, int z1) {
        IntStream.range(z0 * FINE, z1 * FINE).parallel().forEach(row -> {
            float[] share = new float[HUES.length], c = new float[4];
            for (int col = x0 * FINE; col < x1 * FINE; col++) {
                int coarse = FINE / COARSE;
                boolean both = col % coarse == 0 && row % coarse == 0;
                dot((col + 0.5f) / FINE, (row + 0.5f) / FINE, share, c, both ? ((row / coarse) * w * COARSE + col / coarse) * 4 : -1);
                int o = (row * w * FINE + col) * 4;
                for (int k = 0; k < 4; k++) {
                    colors[o + k] = to255(c[k]);
                }
            }
        });
    }

    private static final int SAND = Biome.SAND.ordinal(), GRASS = Biome.GRASS.ordinal(), FOREST = Biome.FOREST.ordinal(), HILL = Biome.HILL.ordinal(), MOUNTAIN = Biome.MOUNTAIN.ordinal(), SNOW = Biome.SNOW.ordinal();

    private void dot(float x, float z, float[] share, float[] c, int coarse) {
        // Borders wander, and do not follow the tiles.
        float px = x * PACE, pz = z * PACE;
        float jx = x + (fbm(px * 0.21f, pz * 0.21f, 2) - 0.5f) * 2.6f + (noise(px * 1.9f, pz * 1.9f + 3f) - 0.5f) * 0.35f;
        float jz = z + (fbm(px * 0.21f + 31.7f, pz * 0.21f + 7.3f, 2) - 0.5f) * 2.6f + (noise(px * 1.9f + 9f, pz * 1.9f) - 0.5f) * 0.35f;
        // Woods and meadows run into one another: taken from all about, not from the one tile.
        java.util.Arrays.fill(share, 0f);
        for (int k = 0; k < 4; k++) {
            weights(jx + (k == 0 ? 0.9f : k == 1 ? -0.9f : 0f), jz + (k == 2 ? 0.9f : k == 3 ? -0.9f : 0f), share);
        }
        float grass = share[GRASS] + share[FOREST], forest = share[FOREST], sand = share[0] + share[1] + share[SAND], rocky = share[HILL] * 0.55f + share[MOUNTAIN], snow = share[SNOW];
        c[0] = c[1] = c[2] = 0f;
        for (int k = 0; k < HUES.length; k++) {
            for (int a = 0; a < 3; a++) {
                c[a] += HUES[k][a] * share[k];
            }
        }
        // Depth in the units of the relief; the line winds a little between the tiles.
        float depth = (WATER_LEVEL - raw(x, z)) * 42f + (fbm(px * 0.33f + 3f, pz * 0.33f, 2) - 0.5f) * 0.22f;
        boolean water = depth > 0f && high(x, z) < 0.02f;
        float e = 0.6f, nx = high(x - e, z) - high(x + e, z), nz = high(x, z - e) - high(x, z + e), ny = 2f * e, l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= l;
        ny /= l;
        nz /= l;
        float slope = 1f - ny, patch = fbm(px * 0.045f, pz * 0.045f, 3), drift = fbm(px * 0.018f + 40f, pz * 0.018f - 11f, 3) - 0.5f, parched = fbm(px * 0.03f + 91f, pz * 0.03f, 2), grain = noise(px * 1.7f, pz * 1.7f);
        float here = high(x, z), over = 0f, about = 0f;
        for (int k = 0; k < 4; k++) {
            float there = high(x + (k == 0 ? 3f : k == 1 ? -3f : 0f), z + (k == 2 ? 3f : k == 3 ? -3f : 0f));
            about += there * 0.25f;
            over = Math.max(over, there - here);
        }
        if (coarse >= 0) {
            float stony = Math.max(Math.min(1f, rocky * 0.9f + snow), smooth(0.26f, 0.5f, slope)) * (1f - sand), bed = water ? 1f : sand;
            kinds[coarse] = to255((1f - bed) * (1f - stony) * (1f - forest * 0.85f));
            kinds[coarse + 1] = 0;
            kinds[coarse + 2] = to255(bed);
            kinds[coarse + 3] = to255((1f - bed) * stony);
            float open = (1f - bed) * (1f - stony);
            float strewn = Math.max(smooth(1.8f, 3.8f, over), 0.7f * rocky * smooth(0.45f, 0.62f, noise(px * 0.16f + 3f, pz * 0.16f)));
            float rank = Math.min(1f, 1.5f * forest * (1f - forest) + 0.38f * smooth(0.55f, 0.72f, parched)), herbs = grass * smooth(0.52f, 0.64f, fbm(px * 0.075f + 7f, pz * 0.075f + 19f, 2));
            wild[coarse] = 0;
            wild[coarse + 1] = to255(open * rank);
            wild[coarse + 2] = to255((1f - bed) * strewn * (1f - snow));
            wild[coarse + 3] = to255(open * herbs * (1f - rank));
        }
        if (water) {
            float d = Math.min(1f, depth / 4.5f), swirl = (fbm(px * 0.06f, pz * 0.06f, 3) - 0.5f) * 0.06f;
            c[0] = mix(0.50f, 0.055f, d) * 0.95f;
            c[1] = (mix(0.52f, 0.175f, d) + swirl) * 0.95f;
            c[2] = (mix(0.40f, 0.27f, d) + swirl) * 0.95f;
            c[3] = 1f - Math.min(1f, 0.20f + depth * 0.32f);
            return;
        }
        c[3] = 1f;
        if (grass > 0f) {
            float k = grass * (1f - forest * 0.3f), lift = (patch - 0.5f) * 0.36f + (grain - 0.5f) * 0.12f, dry = Math.max(0f, parched - 0.55f) * 1.6f;
            c[0] = mix(c[0], c[0] * (1f + drift * 0.28f) * (1f + lift) + dry * 0.06f, k);
            c[1] = mix(c[1], c[1] * (1f + lift * 0.9f) + dry * 0.04f, k);
            c[2] = mix(c[2], c[2] * (1f - drift * 0.35f) * (1f + lift * 0.6f) - dry * 0.01f, k);
        }
        if (forest > 0f) {
            float litter = Math.max(0f, noise(px * 0.9f + 13f, pz * 0.9f) - 0.45f) * 0.63f * forest;
            c[0] = mix(c[0], 0.30f, litter);
            c[1] = mix(c[1], 0.24f, litter);
            c[2] = mix(c[2], 0.12f, litter);
        }
        if (sand > 0f) {
            float k = 1f + sand * ((float) Math.sin(px * 2.3f + pz * 1.2f + fbm(px * 0.2f, pz * 0.2f, 2) * 6f) * 0.045f + (grain - 0.5f) * 0.08f);
            c[0] *= k;
            c[1] *= k;
            c[2] *= k;
        }
        float rock = Math.max(rocky * 0.55f, smooth(0.26f, 0.5f, slope)) * (1f - sand);
        if (rock > 0f) {
            float tone = 0.86f + 0.09f * (0.5f + 0.5f * (float) Math.sin(here * PACE * 2.2f + fbm(px * 0.15f, pz * 0.15f, 2) * 5f)) + (grain - 0.5f) * 0.14f;
            c[0] = mix(c[0], 0.55f * tone, rock);
            c[1] = mix(c[1], 0.52f * tone, rock);
            c[2] = mix(c[2], 0.47f * tone, rock);
        }
        if (snow > 0f) {
            c[0] = mix(c[0], 0.93f, snow * 0.9f);
            c[1] = mix(c[1], 0.95f, snow * 0.9f);
            c[2] = mix(c[2], 0.99f, snow * 0.9f);
        }
        float wet = smooth(-0.9f, 0f, depth);
        c[0] *= 1f - 0.25f * wet;
        c[1] *= 1f - 0.22f * wet;
        c[2] *= 1f - 0.18f * wet;
        // Lit from the upper left; hollows lie in shade, crests catch the light.
        float sun = Math.max(0f, nx * (float) Eye.SUN.x + ny * (float) Eye.SUN.y + nz * (float) Eye.SUN.z), cavity = about - here;
        float light = (0.46f + 0.70f * sun) * (1f - smooth(0f, 1.6f, cavity) * 0.26f + smooth(0f, 1.8f, -cavity) * 0.06f), warm = smooth(0.55f, 1f, sun), cool = 1f - smooth(0.2f, 0.7f, sun);
        c[0] *= light * (1f + 0.06f * warm - 0.08f * cool);
        c[1] *= light * (1f + 0.02f * warm - 0.03f * cool);
        c[2] *= light * (1f - 0.06f * warm + 0.10f * cool);
    }

    // ------------------------------------------------------- what changes on it

    /** How much grass is left in some columns of the land. */
    void graze(int x0, int x1) {
        for (int z = 0; z < h; z++) {
            for (int x = x0; x < x1; x++) {
                double soil = world.soilAt(x, z);
                grass[z * w + x] = to255(soil <= 0 ? 1f : (float) (world.grassAt(x, z) / soil));
            }
        }
        send(grassMap, grass);
    }

    /**
     * Paths and squares, all of them anew.
     *
     * @param ways    each {x0, z0, x1, z1, half its width, how worn 0..1}
     * @param squares each {x, z, radius}
     */
    void tread(List<float[]> ways, List<float[]> squares) {
        java.util.Arrays.fill(wear, (byte) 0);
        for (int i = 0; i < burnt.length; i++) {
            wear[i * 4 + 3] = burnt[i];
        }
        for (float[] p : ways) {
            float dx = p[2] - p[0], dz = p[3] - p[1], len = Math.max(1e-4f, dx * dx + dz * dz), out = p[4] + 0.7f;
            each(Math.min(p[0], p[2]) - out, Math.max(p[0], p[2]) + out, Math.min(p[1], p[3]) - out, Math.max(p[1], p[3]) + out, (x, z, o) -> {
                float t = Math.max(0f, Math.min(1f, ((x - p[0]) * dx + (z - p[1]) * dz) / len)), d = (float) Math.hypot(x - p[0] - dx * t, z - p[1] - dz * t);
                float k = p[5] * (1f - smooth(p[4] * 0.55f, p[4] + 0.55f, d + (noise(x * 0.9f, z * 0.9f) - 0.5f) * 0.5f));
                wear[o] = (byte) Math.max(wear[o] & 255, to255(k) & 255);
            });
        }
        for (float[] s : squares) {
            float out = s[2] + 1.5f;
            each(s[0] - out, s[0] + out, s[1] - out, s[1] + out, (x, z, o) -> {
                float d = (float) Math.hypot(x - s[0], z - s[1]) + (noise(x * 0.8f + 5f, z * 0.8f) - 0.5f) * 1.6f;
                wear[o + 1] = (byte) Math.max(wear[o + 1] & 255, to255(1f - smooth(s[2] - 0.6f, s[2] + 0.5f, d)) & 255);
            });
        }
        send(wearMap, wear);
    }

    /** How black the ground is burnt; the fourth part of what is worn. It grows over again in so many seconds of the world. */
    private byte[] burnt = new byte[0];
    private static final float HEALS = 170f, EVERY = 3f;
    private boolean scars, scorched;
    private float healed, sent;

    /** Fire has been over a round of ground. */
    void scorch(float x, float z, float r, float much) {
        if (burnt.length == 0) {
            return;
        }
        float out = r + 0.8f;
        each(x - out, x + out, z - out, z + out, (px, pz, o) -> {
            float d = (float) Math.hypot(px - x, pz - z) + (noise(px * 0.9f + 3f, pz * 0.9f) - 0.5f) * Math.min(2.2f, r * 0.7f);
            int k = to255(much * (1f - smooth(r * 0.62f, r + 0.3f, d))) & 255;
            if (k > (burnt[o / 4] & 255)) {
                burnt[o / 4] = wear[o + 3] = (byte) k;
                scars = scorched = true;
            }
        });
    }

    /** Lets it grow over. @param lived seconds of the world, {@code seconds} of the clock */
    void heal(float lived, float seconds) {
        healed += lived;
        sent += seconds;
        if (scars && healed >= EVERY) {
            int by = Math.max(1, Math.round(255f * healed / HEALS));
            healed = 0f;
            scars = false;
            for (int i = 0; i < burnt.length; i++) {
                int k = burnt[i] & 255;
                if (k > 0) {
                    k = Math.max(0, k - by);
                    burnt[i] = wear[i * 4 + 3] = (byte) k;
                    scars |= k > 0;
                }
            }
            scorched = true;
        }
        if (scorched && sent > 0.35f) {
            sent = 0f;
            scorched = false;
            send(wearMap, wear);
        }
    }

    /** How much a place has been trodden or paved, 0..1. */
    float worn(float x, float z) {
        int i = (int) (x * COARSE), k = (int) (z * COARSE);
        if (wear == null || i < 0 || k < 0 || i >= w * COARSE || k >= h * COARSE) {
            return 0f;
        }
        int o = (k * w * COARSE + i) * 4;
        return Math.max(Math.max(wear[o] & 255, wear[o + 1] & 255), (wear[o + 3] & 255) * 2 / 3) / 255f;
    }

    private interface Spot {
        void at(float x, float z, int o);
    }

    private void each(float x0, float x1, float z0, float z1, Spot s) {
        int i0 = Math.max(0, (int) (x0 * COARSE)), i1 = Math.min(w * COARSE - 1, (int) (x1 * COARSE)), k0 = Math.max(0, (int) (z0 * COARSE)), k1 = Math.min(h * COARSE - 1, (int) (z1 * COARSE));
        for (int k = k0; k <= k1; k++) {
            for (int i = i0; i <= i1; i++) {
                s.at((i + 0.5f) / COARSE, (k + 0.5f) / COARSE, (k * w * COARSE + i) * 4);
            }
        }
    }

    // ------------------------------------------------------------------- sums

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float smooth(float a, float b, float x) {
        float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private static byte to255(float v) {
        return (byte) Math.round(Math.max(0f, Math.min(1f, v)) * 255f);
    }

    private static float cell(int x, int z) {
        int n = x * 374761393 + z * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFFFF) / 16777216f;
    }

    static float noise(float x, float z) {
        int i = (int) Math.floor(x), k = (int) Math.floor(z);
        float s = x - i, t = z - k;
        s = s * s * (3f - 2f * s);
        t = t * t * (3f - 2f * t);
        float a = cell(i, k), b = cell(i + 1, k), c = cell(i, k + 1), d = cell(i + 1, k + 1);
        return a + (b - a) * s + (c - a + (a - b - c + d) * s) * t;
    }

    private static float fbm(float x, float z, int parts) {
        float sum = 0f, much = 0.5f, all = 0f;
        for (int k = 0; k < parts; k++) {
            sum += much * noise(x, z);
            all += much;
            much *= 0.5f;
            float a = (0.8f * x - 0.6f * z) * 2.03f + 5.7f;
            z = (0.6f * x + 0.8f * z) * 2.03f + 5.7f;
            x = a;
        }
        return sum / all;
    }
}
