package pl.aevum;

import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Command;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import pl.aevum.i18n.I18n;
import pl.aevum.sim.Scenario;

/**
 * Ekran tytulowy: proceduralnie rysowany napis AEVUM (co uruchomienie inny:
 * paleta, grubosc kreski, pochylenie, jitter liter, ozdobnik) + przyciski
 * New game / Load game (4 sloty) / Exit nad zywym, spauzowanym swiatem.
 */
public final class TitleScreen {

    /** TYTUL GRY - jedyne miejsce, w ktorym trzeba go zmienic (litery rysuje alfabet nizej). */
    public static final String TITLE = "ALL OUR|WINTERS";

    /** Alfabet wektorowy: znak -> lamane kreski w przestrzeni 0..1 x 0..1.4. */
    private static final java.util.Map<Character, float[][]> GLYPHS = new java.util.HashMap<>();

    static {
        GLYPHS.put('A', new float[][]{{0, 0, .5f, 1.4f}, {.5f, 1.4f, 1, 0}, {.22f, .55f, .78f, .55f}});
        GLYPHS.put('B', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .72f, 1.4f}, {.72f, 1.4f, .92f, 1.06f},
            {.92f, 1.06f, .72f, .72f}, {0, .72f, .72f, .72f}, {.72f, .72f, .95f, .36f},
            {.95f, .36f, .72f, 0}, {0, 0, .72f, 0}});
        GLYPHS.put('C', new float[][]{{.95f, 1.15f, .58f, 1.4f}, {.58f, 1.4f, .18f, 1.22f},
            {.18f, 1.22f, 0, .7f}, {0, .7f, .18f, .18f}, {.18f, .18f, .58f, 0}, {.58f, 0, .95f, .25f}});
        GLYPHS.put('D', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .6f, 1.4f}, {.6f, 1.4f, .95f, .92f},
            {.95f, .92f, .95f, .48f}, {.95f, .48f, .6f, 0}, {.6f, 0, 0, 0}});
        GLYPHS.put('E', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .9f, 1.4f}, {0, .72f, .72f, .72f}, {0, 0, .9f, 0}});
        GLYPHS.put('F', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .9f, 1.4f}, {0, .72f, .7f, .72f}});
        GLYPHS.put('G', new float[][]{{.95f, 1.15f, .58f, 1.4f}, {.58f, 1.4f, .18f, 1.22f},
            {.18f, 1.22f, 0, .7f}, {0, .7f, .18f, .18f}, {.18f, .18f, .58f, 0}, {.58f, 0, .95f, .28f},
            {.95f, .28f, .95f, .62f}, {.95f, .62f, .55f, .62f}});
        GLYPHS.put('H', new float[][]{{0, 0, 0, 1.4f}, {1, 0, 1, 1.4f}, {0, .7f, 1, .7f}});
        GLYPHS.put('I', new float[][]{{.5f, 0, .5f, 1.4f}, {.18f, 1.4f, .82f, 1.4f}, {.18f, 0, .82f, 0}});
        GLYPHS.put('K', new float[][]{{0, 0, 0, 1.4f}, {0, .62f, .9f, 1.4f}, {0, .62f, .95f, 0}});
        GLYPHS.put('L', new float[][]{{0, 1.4f, 0, 0}, {0, 0, .9f, 0}});
        GLYPHS.put('M', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .5f, .5f}, {.5f, .5f, 1, 1.4f}, {1, 1.4f, 1, 0}});
        GLYPHS.put('N', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, 1, 0}, {1, 0, 1, 1.4f}});
        GLYPHS.put('O', new float[][]{{.22f, .06f, .78f, .06f}, {.78f, .06f, 1, .5f}, {1, .5f, 1, .94f},
            {1, .94f, .78f, 1.34f}, {.78f, 1.34f, .22f, 1.34f}, {.22f, 1.34f, 0, .94f},
            {0, .94f, 0, .5f}, {0, .5f, .22f, .06f}});
        GLYPHS.put('P', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .75f, 1.4f}, {.75f, 1.4f, .95f, 1.06f},
            {.95f, 1.06f, .75f, .72f}, {.75f, .72f, 0, .72f}});
        GLYPHS.put('R', new float[][]{{0, 0, 0, 1.4f}, {0, 1.4f, .75f, 1.4f}, {.75f, 1.4f, .95f, 1.06f},
            {.95f, 1.06f, .75f, .72f}, {.75f, .72f, 0, .72f}, {.38f, .72f, 1, 0}});
        GLYPHS.put('S', new float[][]{{.95f, 1.18f, .55f, 1.4f}, {.55f, 1.4f, .08f, 1.22f},
            {.08f, 1.22f, .16f, .84f}, {.16f, .84f, .84f, .58f}, {.84f, .58f, .92f, .2f},
            {.92f, .2f, .45f, 0}, {.45f, 0, .05f, .22f}});
        GLYPHS.put('T', new float[][]{{0, 1.4f, 1, 1.4f}, {.5f, 1.4f, .5f, 0}});
        GLYPHS.put('U', new float[][]{{0, 1.4f, 0, .32f}, {0, .32f, .22f, .04f}, {.22f, .04f, .78f, .04f},
            {.78f, .04f, 1, .32f}, {1, .32f, 1, 1.4f}});
        GLYPHS.put('V', new float[][]{{0, 1.4f, .5f, 0}, {.5f, 0, 1, 1.4f}});
        GLYPHS.put('W', new float[][]{{0, 1.4f, .25f, 0}, {.25f, 0, .5f, .85f}, {.5f, .85f, .75f, 0}, {.75f, 0, 1, 1.4f}});
        GLYPHS.put('Y', new float[][]{{0, 1.4f, .5f, .68f}, {1, 1.4f, .5f, .68f}, {.5f, .68f, .5f, 0}});
        GLYPHS.put('Z', new float[][]{{0, 1.4f, 1, 1.4f}, {1, 1.4f, 0, 0}, {0, 0, 1, 0}});
    }

    private final AevumApp app;
    private final Random rng = new Random();
    private Node node;
    private Container buttons;
    private Container slotRow;
    private Container scenarioRow;

    public TitleScreen(AevumApp app) {
        this.app = app;
    }

    public void attach(Node guiNode, Camera cam) {
        node = new Node("title");

        Material mat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setBoolean("VertexColor", true);
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        // segmenty liter maja mieszane nawiniecie (zaleznie od kierunku kreski) - bez tego
        // polowa/ calosc napisu jest wycinana jako tylne sciany i tytul znika
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        // przyciemniajaca zaslona nad zywym swiatem
        node.attachChild(quad(mat, 0, 0, cam.getWidth(), cam.getHeight(),
                new ColorRGBA(0.03f, 0.04f, 0.07f, 0.45f), 0));

        // --- proceduralny napis AEVUM: losowana paleta i "charakter pisma" ---
        ColorRGBA[][] palettes = {
            {new ColorRGBA(1f, 0.84f, 0.42f, 1f), new ColorRGBA(0.45f, 0.30f, 0.08f, 1f)},   // zloto
            {new ColorRGBA(0.60f, 0.90f, 1f, 1f), new ColorRGBA(0.10f, 0.28f, 0.42f, 1f)},   // lod
            {new ColorRGBA(1f, 0.55f, 0.38f, 1f), new ColorRGBA(0.42f, 0.14f, 0.08f, 1f)},   // zar
            {new ColorRGBA(0.70f, 1f, 0.60f, 1f), new ColorRGBA(0.14f, 0.36f, 0.14f, 1f)}    // rune
        };
        ColorRGBA[] pal = palettes[rng.nextInt(palettes.length)];
        float stroke = 7f + rng.nextFloat() * 4f;                 // grubosc kreski
        float slant = -0.14f + rng.nextFloat() * 0.28f;           // pochylenie pisma
        float spacing = 1.15f + rng.nextFloat() * 0.22f;          // rozstrzelenie liter
        int n = TITLE.length();
        float letterH = Math.min(190f, cam.getWidth() * 0.52f / Math.max(1, n));   // dluzszy tytul = mniejsze litery
        float letterW = letterH / 1.4f;
        float totalW = letterW * spacing * n;
        float ox = (cam.getWidth() - totalW) * 0.5f;
        float oy = cam.getHeight() * 0.62f;

        List<float[]> segs = new ArrayList<>();
        for (int li = 0; li < n; li++) {
            float[][] glyph = GLYPHS.get(Character.toUpperCase(TITLE.charAt(li)));
            if (glyph == null) {
                continue;                                               // spacja albo znak spoza alfabetu
            }
            float jitter = (rng.nextFloat() - 0.5f) * letterH * 0.10f;  // kazda litera lekko plywa
            float lx = ox + li * letterW * spacing;
            for (float[] s : glyph) {
                float x0 = lx + s[0] * letterW + s[1] * letterH * slant;
                float y0 = oy + s[1] * letterH + jitter;
                float x1 = lx + s[2] * letterW + s[3] * letterH * slant;
                float y1 = oy + s[3] * letterH + jitter;
                segs.add(new float[]{x0, y0, x1, y1});
            }
        }
        // ozdobnik: luk pod napisem (lamana z 8 segmentow, losowa glebokosc)
        float dip = 14f + rng.nextFloat() * 22f;
        float uy = oy - 26f;
        float prevX = ox - letterW * 0.2f, prevY = uy;
        for (int i = 1; i <= 8; i++) {
            float t = i / 8f;
            float x = ox - letterW * 0.2f + (totalW + letterW * 0.1f) * t;
            float y = uy - (float) Math.sin(Math.PI * t) * dip;
            segs.add(new float[]{prevX, prevY, x, y});
            prevX = x;
            prevY = y;
        }
        node.attachChild(segGeom(mat, segs, stroke + 4f, pal[1], 3f, -3f, 1));  // cien/obrys
        node.attachChild(segGeom(mat, segs, stroke, pal[0], 0f, 0f, 2));        // kreska glowna

        // --- przyciski ---
        buttons = new Container();
        buttons.addChild(button(tr("btn.newgame", "New game"), src -> toggleScenarios(cam)));
        buttons.addChild(button(tr("btn.loadgame", "Load game"), src -> toggleSlots(guiNode, cam)));
        buttons.addChild(button(tr("btn.exit", "Exit"), src -> app.stop()));
        buttons.addChild(button(tr("btn.licenses", "Licencje"), src -> app.openLicenses()));
        Vector3f bs = buttons.getPreferredSize();
        buttons.setLocalTranslation((cam.getWidth() - bs.x) * 0.5f, oy - 80f, 4);
        node.attachChild(buttons);

        guiNode.attachChild(node);
    }

    private void toggleSlots(Node guiNode, Camera cam) {
        if (scenarioRow != null) {
            scenarioRow.removeFromParent();
            scenarioRow = null;
        }
        if (slotRow != null) {
            slotRow.removeFromParent();
            slotRow = null;
            return;
        }
        slotRow = new Container();
        for (int i = 1; i <= 4; i++) {
            final int slot = i;
            String label = tr("btn.slot", "Slot {0}").replace("{0}", slot == 4 ? "AUTO" : String.valueOf(slot));
            slotRow.addChild(button(label, src -> app.titleLoadSlot(slot)));
        }
        slotRow.addChild(button(tr("btn.back", "Back"), src -> toggleSlots(guiNode, cam)));
        Vector3f ss = slotRow.getPreferredSize();
        Vector3f bp = buttons.getLocalTranslation();
        slotRow.setLocalTranslation((cam.getWidth() - ss.x) * 0.5f,
                bp.y - buttons.getPreferredSize().y - 14f, 4);
        node.attachChild(slotRow);
    }

    public void detach() {
        if (node != null) {
            node.removeFromParent();
            node = null;
        }
    }

    private Button button(String text, Command<Button> cmd) {
        Button b = new Button(text);
        b.setFontSize(30f);
        b.setInsets(new Insets3f(10f, 48f, 10f, 48f));
        b.setTextHAlignment(HAlignment.Center);
        b.addClickCommands(cmd);
        return b;
    }

    /** Tekst z i18n z twardym fallbackiem - tytul nigdy nie pokaze surowego klucza. */
    private static String tr(String key, String fallback) {
        try {
            String v = I18n.get(key);
            return (v == null || v.isEmpty() || v.equals(key) || v.startsWith("!")) ? fallback : v;
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Geometria wszystkich segmentow jako gruba kreska (quad na segment) z offsetem (cien). */
    private Geometry segGeom(Material mat, List<float[]> segs, float w,
                             ColorRGBA c, float offX, float offY, float z) {
        float[] pos = new float[segs.size() * 4 * 3];
        float[] col = new float[segs.size() * 4 * 4];
        int[] idx = new int[segs.size() * 6];
        int vi = 0, ci = 0, ii = 0, base = 0;
        for (float[] s : segs) {
            float x0 = s[0] + offX, y0 = s[1] + offY, x1 = s[2] + offX, y1 = s[3] + offY;
            float dx = x1 - x0, dy = y1 - y0;
            float len = (float) Math.max(1e-4, Math.hypot(dx, dy));
            float nx = -dy / len * w * 0.5f, ny = dx / len * w * 0.5f;
            // wydluzenie o pol grubosci: kreski stykaja sie w narozach bez szczerb
            float ex = dx / len * w * 0.5f, ey = dy / len * w * 0.5f;
            pos[vi++] = x0 - ex + nx; pos[vi++] = y0 - ey + ny; pos[vi++] = z;
            pos[vi++] = x1 + ex + nx; pos[vi++] = y1 + ey + ny; pos[vi++] = z;
            pos[vi++] = x1 + ex - nx; pos[vi++] = y1 + ey - ny; pos[vi++] = z;
            pos[vi++] = x0 - ex - nx; pos[vi++] = y0 - ey - ny; pos[vi++] = z;
            for (int k = 0; k < 4; k++) {
                col[ci++] = c.r; col[ci++] = c.g; col[ci++] = c.b; col[ci++] = c.a;
            }
            idx[ii++] = base; idx[ii++] = base + 1; idx[ii++] = base + 2;
            idx[ii++] = base; idx[ii++] = base + 2; idx[ii++] = base + 3;
            base += 4;
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        m.updateBound();
        Geometry g = new Geometry("titleSegs", m);
        g.setMaterial(mat);
        return g;
    }

    private Geometry quad(Material mat, float x, float y, float w, float h, ColorRGBA c, float z) {
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3,
                new float[]{x, y, z, x + w, y, z, x + w, y + h, z, x, y + h, z});
        m.setBuffer(VertexBuffer.Type.Color, 4, new float[]{
            c.r, c.g, c.b, c.a, c.r, c.g, c.b, c.a, c.r, c.g, c.b, c.a, c.r, c.g, c.b, c.a});
        m.setBuffer(VertexBuffer.Type.Index, 3, new int[]{0, 1, 2, 0, 2, 3});
        m.updateBound();
        Geometry g = new Geometry("titleQuad", m);
        g.setMaterial(mat);
        return g;
    }
    
    private void toggleScenarios(Camera cam) {
        if (scenarioRow != null) {
            scenarioRow.removeFromParent();
            scenarioRow = null;
            return;
        }
        if (slotRow != null) {           // nie mieszaj dwoch rzedow naraz
            slotRow.removeFromParent();
            slotRow = null;
        }
        scenarioRow = new Container();
        for (Scenario sc : Scenario.ALL) {
            if (sc.unlocked()) {
                scenarioRow.addChild(button(tr("scenario." + sc.key + ".name", sc.fallbackName),
                        src -> app.titleNewGame(sc)));
            } else {
                Button locked = button("[X] " + tr("scenario." + sc.key + ".name", sc.fallbackName),
                        src -> { });   // klodka: cel widoczny, klik martwy
                locked.setAlpha(0.45f);
                scenarioRow.addChild(locked);
            }
        }
        scenarioRow.addChild(button(tr("btn.back", "Back"), src -> toggleScenarios(cam)));
        Vector3f ss = scenarioRow.getPreferredSize();
        Vector3f bp = buttons.getLocalTranslation();
        scenarioRow.setLocalTranslation((cam.getWidth() - ss.x) * 0.5f,
                bp.y - buttons.getPreferredSize().y - 14f, 4);
        node.attachChild(scenarioRow);
    }
}