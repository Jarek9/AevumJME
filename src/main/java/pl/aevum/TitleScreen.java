package pl.aevum;

import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.BoxLayout;
import com.simsilica.lemur.Command;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import pl.aevum.i18n.I18n;
import pl.aevum.sim.Scenario;
import pl.aevum.ui.Scale;
import pl.aevum.ui.Skin;
import pl.aevum.ui.TitleBanner;
import pl.aevum.ui.Type;

/**
 * Ekran tytulowy: osniezony napis i tablica z menu po lewej, po prawej zimowy
 * wieczor w osadzie (render.TitleScene). Podmenu zajmuja miejsce menu glownego.
 */
public final class TitleScreen {

    /** TYTUL GRY - jedyne miejsce, w ktorym trzeba go zmienic; '|' lamie wiersz. */
    public static final String TITLE = "ALL OUR|WINTERS";

    private final AevumApp app;
    private Node node;
    private Container menu;
    private float column, top, letters;

    public TitleScreen(AevumApp app) {
        this.app = app;
    }

    public void attach(Node guiNode, Camera cam) {
        float k = Scale.now(), w = cam.getWidth() / k, h = cam.getHeight() / k;
        node = new Node("title");
        node.attachChild(veil(w, h));
        column = Math.max(w * 0.27f, 260f);
        float cap = Math.min(h * 0.105f, w * 0.062f);
        letters = Math.max(18f, Math.min(34f, h * 0.030f));
        try {
            Geometry banner = TitleBanner.build(app.getAssetManager(), TITLE, cap * k, System.nanoTime());
            banner.setLocalScale(1f / k, 1f / k, 1f);
            banner.setLocalTranslation(column, h * 0.97f - cap * 2.1f, 2f);
            node.attachChild(banner);
        } catch (RuntimeException | Error e) {   // brak krojow w systemie: zwykly napis
            Label plain = new Label(TITLE.replace('|', ' '));
            Type.set(plain, cap * 0.8f);
            plain.setLocalTranslation(column - plain.getPreferredSize().x * 0.5f, h * 0.84f, 2f);
            node.attachChild(plain);
        }
        top = h * 0.97f - cap * 4.1f;
        String version = System.getProperty("jpackage.app-version");   // nadaje je instalator, z build-release.bat
        if (version != null) {
            Label v = new Label(version);
            Type.set(v, 15f);
            v.setColor(new ColorRGBA(0.80f, 0.84f, 0.92f, 0.65f));
            v.setLocalTranslation(12f, v.getPreferredSize().y + 8f, 2f);
            node.attachChild(v);
        }
        showMain();
        guiNode.attachChild(node);
    }

    public void detach() {
        if (node != null) {
            node.removeFromParent();
            node = null;
        }
    }

    // ---------- menu ----------
    private void showMain() {
        open();
        add(tr("btn.newgame", "New game"), src -> showScenarios());
        add(tr("btn.loadgame", "Load game"), src -> showSlots());
        add(tr("btn.sound", "Sound"), src -> showSound());
        add(tr("god.sec.lang", "Language"), src -> showLanguages());
        add(tr("btn.licenses", "Licenses"), src -> app.openLicenses());
        add(tr("btn.exit", "Exit"), src -> app.stop());
        place();
    }

    /** Glosnosc wszystkiego i samej muzyki, te same co w panelu Boga. */
    private void showSound() {
        open();
        dial(app.volumeText(), () -> app.stepVolume(-1), () -> app.stepVolume(1));
        dial(app.musicText(), () -> app.stepMusic(-1), () -> app.stepMusic(1));
        add(tr("btn.back", "Back"), src -> showMain());
        place();
    }

    private void dial(String text, Runnable less, Runnable more) {
        Container row = menu.addChild(new Container(new BoxLayout(Axis.X, FillMode.None)));
        row.setBackground(null);
        Label l = row.addChild(new Label(text));
        Type.set(l, letters);
        l.setTextVAlignment(VAlignment.Center);
        l.setInsets(new Insets3f(3f, 10f, 3f, 4f));
        l.setPreferredSize(new Vector3f(Math.max(letters * 9f, l.getPreferredSize().x), l.getPreferredSize().y, 1f));
        for (boolean up : new boolean[]{false, true}) {
            Button b = row.addChild(new Button(up ? "+" : "-"));
            Type.set(b, letters);
            b.setTextHAlignment(HAlignment.Center);
            b.setTextVAlignment(VAlignment.Center);
            b.setInsets(new Insets3f(3f, 2f, 3f, 2f));
            b.setPreferredSize(new Vector3f(letters * 2.2f, b.getPreferredSize().y, 1f));
            b.addClickCommands(src -> {
                (up ? more : less).run();
                showSound();
            });
        }
    }

    /** Each under its own name; choosing one brings back the first menu, in it. */
    private void showLanguages() {
        open();
        for (java.util.Locale l : AevumApp.LOCALES) {
            add(tr("btn." + l.getLanguage(), l.getDisplayLanguage(l)), src -> app.setLanguage(l));
        }
        add(tr("btn.back", "Back"), src -> showMain());
        place();
    }

    private void showSlots() {
        open();
        java.text.DateFormat date = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,
                java.text.DateFormat.SHORT, app.language());
        for (int i = 1; i <= 4; i++) {
            final int slot = i;
            String name = tr("btn.slot", "Slot {0}").replace("{0}", slot == 4 ? "AUTO" : String.valueOf(slot));
            SaveNote n = app.noteOf(slot);
            if (n == null) {
                Button none = add(name + "  -  " + tr("slot.empty", "empty"), src -> { });
                Type.set(none, letters * 0.8f);
                none.setAlpha(0.45f);
                continue;
            }
            String text = name + "  -  " + date.format(new java.util.Date(n.when));
            if (n.known) {
                text += "\n" + I18n.get("hud.day", n.day, I18n.get(SEASONS[n.season & 3])) + ".   "
                        + I18n.get("hud.world", n.people, n.villages);
                if (!"sandbox".equals(n.scenario)) {
                    text += "\n" + tr("scenario." + n.scenario + ".name", n.scenario);
                }
            }
            Type.set(add(text, src -> app.titleLoadSlot(slot)), letters * 0.8f);
        }
        add(tr("btn.back", "Back"), src -> showMain());
        place();
    }

    private static final String[] SEASONS = {"season.spring", "season.summer", "season.autumn", "season.winter"};

    private void showScenarios() {
        open();
        for (Scenario sc : Scenario.ALL) {
            Button b = add(tr("scenario." + sc.key + ".name", sc.fallbackName), src -> showScenario(sc));
            if (!sc.unlocked()) {
                b.setAlpha(0.45f);     // zablokowany: opis mowi, jak go otworzyc
            }
        }
        add(tr("btn.back", "Back"), src -> showMain());
        place();
    }

    /** Co to za swiat, jaki cel i czy mozna juz zaczac. */
    private void showScenario(Scenario sc) {
        open();
        Label name = menu.addChild(new Label(tr("scenario." + sc.key + ".name", sc.fallbackName)));
        Type.set(name, letters * 1.15f);
        name.setColor(GOLD);
        name.setTextHAlignment(HAlignment.Center);
        name.setInsets(new Insets3f(4f, 14f, 4f, 14f));
        say(I18n.get("scenario." + sc.key + ".desc"), null);
        say(AevumApp.scenarioGoalText(sc), GOLD);
        if (sc.unlocked()) {
            add(tr("welcome.start", "Start"), src -> app.titleNewGame(sc));
        } else {
            Scenario before = null;
            for (Scenario o : Scenario.ALL) {
                if (sc.unlockReq.name().equals("SCENARIO_" + o.key.toUpperCase(java.util.Locale.ROOT))) {
                    before = o;
                }
            }
            say(before != null ? I18n.get("scenario.locked.win", tr("scenario." + before.key + ".name", before.fallbackName))
                    : I18n.get("scenario.locked.people", 20), new ColorRGBA(1f, 0.62f, 0.45f, 1f));
        }
        add(tr("btn.back", "Back"), src -> showScenarios());
        place();
    }

    private static final ColorRGBA GOLD = new ColorRGBA(1f, 0.85f, 0.45f, 1f);

    private void say(String text, ColorRGBA color) {
        Label l = menu.addChild(new Label(text));
        Type.set(l, letters * 0.8f);
        l.setMaxWidth(letters * 17f);
        l.setInsets(new Insets3f(4f, 14f, 6f, 14f));
        if (color != null) {
            l.setColor(color);
        }
    }

    private void open() {
        if (menu != null) {
            menu.removeFromParent();
        }
        menu = new Container();
        menu.setBackground(Skin.board());
    }

    private Button add(String text, Command<Button> cmd) {
        Button b = menu.addChild(new Button(text));
        Type.set(b, letters);
        b.setInsets(new Insets3f(3f, 2f, 3f, 2f));
        b.setTextHAlignment(HAlignment.Center);
        b.addClickCommands(cmd);
        return b;
    }

    private void place() {
        Vector3f size = menu.getPreferredSize().clone();
        size.x = Math.max(size.x, letters * 12f);
        menu.setPreferredSize(size);
        menu.setLocalTranslation(Math.round(column - size.x * 0.5f), Math.round(Math.max(size.y + 8f, top)), 4f);
        node.attachChild(menu);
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

    /** Cien od lewej, zeby napis i menu byly czytelne; prawa strona zostaje czysta. */
    private Geometry veil(float w, float h) {
        float[] at = {0f, 0.34f, 0.66f, 1f}, dark = {0.66f, 0.50f, 0.06f, 0f};
        float[] pos = new float[at.length * 2 * 3], col = new float[at.length * 2 * 4];
        int[] idx = new int[(at.length - 1) * 6];
        for (int i = 0; i < at.length; i++) {
            for (int k = 0; k < 2; k++) {
                int v = i * 2 + k;
                pos[v * 3] = at[i] * w;
                pos[v * 3 + 1] = k * h;
                col[v * 4] = 0.02f;
                col[v * 4 + 1] = 0.03f;
                col[v * 4 + 2] = 0.06f;
                col[v * 4 + 3] = dark[i];
            }
            if (i > 0) {
                int a = i * 2 - 2, o = (i - 1) * 6;
                int[] q = {a, a + 2, a + 3, a, a + 3, a + 1};
                System.arraycopy(q, 0, idx, o, 6);
            }
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        m.updateBound();
        Geometry g = new Geometry("titleVeil", m);
        Material mat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setBoolean("VertexColor", true);
        mat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        g.setMaterial(mat);
        g.setQueueBucket(RenderQueue.Bucket.Gui);
        return g;
    }
}
