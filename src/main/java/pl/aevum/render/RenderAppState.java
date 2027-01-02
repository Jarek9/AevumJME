package pl.aevum.render;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.simsilica.lemur.Label;
import pl.aevum.npc.Npc;
import pl.aevum.render.SpriteFactory.Shape;
import pl.aevum.render.solid.SolidWorld;
import pl.aevum.sim.Animal;
import pl.aevum.sim.Bee;
import pl.aevum.sim.Bird;
import pl.aevum.sim.Building;
import pl.aevum.sim.Simulation;
import pl.aevum.sim.SimulationAppState;
import pl.aevum.sim.Tree;
import pl.aevum.sim.Tribe;
import pl.aevum.world.World;
import pl.aevum.world.Biome;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import pl.aevum.AevumApp;
import pl.aevum.audio.Soundscape;
import pl.aevum.i18n.I18n;
import pl.aevum.sim.Prayer;
import pl.aevum.sim.Resource;
import pl.aevum.sim.SacredSite;

public class RenderAppState extends BaseAppState implements ActionListener, AnalogListener {

    private static final float MAX_RELIEF = 22f;
    private static final float WATER_LEVEL = 0.37f;
    private static final float GRASS_INTERVAL = 0.15f;   // pasmo na przebieg (4 pasma = dawne 0.6 s)

    private SimpleApplication app;
    private World world;
    private Simulation sim;
    private int gw, gh;
    private float[][] height;

    private SolidWorld solid;                            // teren i wszystko, co stoi lub chodzi, jako bryly w jednym swietle
    private final SolidWorld.Sky sky = new SolidWorld.Sky();
    private Geometry entityGeom, overlayGeom, entityShadowGeom;

    private SpriteFactory sprites;
    private Material spriteMat, shadowMat;

    // cykl dnia i nocy (wygladzany)
    private float nightAmt = 0f;
    private static final float DAY_NIGHT_EASE = 0.6f;
    // pogoda: wygladzane natezenie kazdego zjawiska (0..1)
    private float rainAmt, blizAmt, droughtAmt;
    private float prevRainAmt;                         // do wykrycia zelzenia ulewy
    private float rainbowLeft;                          // tecza po deszczu (gasnie z czasem
    private static final ColorRGBA RAIN_SKY = new ColorRGBA(0.34f, 0.38f, 0.46f, 1f);
    private static final ColorRGBA SUNSET_SKY = new ColorRGBA(0.93f, 0.52f, 0.32f, 1f);
    private static final ColorRGBA BLIZ_SKY = new ColorRGBA(0.72f, 0.75f, 0.82f, 1f);
    private static final ColorRGBA DAY_TINT = new ColorRGBA(1f, 1f, 1f, 1f);
    private static final ColorRGBA NIGHT_TINT = new ColorRGBA(0.34f, 0.43f, 0.67f, 1f);
    private static final ColorRGBA DAY_SKY = new ColorRGBA(0.53f, 0.70f, 0.92f, 1f);
    private static final ColorRGBA NIGHT_SKY = new ColorRGBA(0.06f, 0.08f, 0.16f, 1f);

    // pory roku: odcien sceny [wiosna, lato, jesien, zima] + kolor sniegu
    private static final ColorRGBA[] SEASON_TINTS = {
        new ColorRGBA(1.02f, 1.06f, 0.96f, 1f), // wiosna - swieza zielen
        new ColorRGBA(1.00f, 1.00f, 1.00f, 1f), // lato - neutralne
        new ColorRGBA(1.12f, 0.90f, 0.62f, 1f), // jesien - zloto
        new ColorRGBA(0.82f, 0.88f, 1.00f, 1f) // zima - chlodna bladosc
    };
    private static final ColorRGBA SNOW_COLOR = new ColorRGBA(0.92f, 0.94f, 0.99f, 1f);

    private final Merger movers = new Merger();
    private final Merger moverShadows = new Merger();
    private final Merger overlay = new Merger();

    private final Vector3f focus = new Vector3f(192, 0, 192);
    private Hearing hearing;
    private float viewSize = 70f;
    private static final float ZOOM_MIN = 8f;   // najblizsze zblizenie (mniejsza wartosc = blizej)
    private boolean panUp, panDown, panLeft, panRight;
    private static final float PAN_SPEED = 55f;
    private boolean midDrag;
    private Vector3f grabPoint;   // punkt swiata "chwycony" srodkowym przyciskiem
    private Npc followNpc;        // tryb obserwatora: kamera podaza za mieszkancem

    // etykiety imion osad (Lemur, w guiNode, pozycjonowane rzutem 3D->ekran)
    private final java.util.Map<Integer, Label> nameLabels = new java.util.HashMap<>();
    private boolean nameLabelsVisible = true;
    private com.simsilica.lemur.Container mmLegend;   // legenda znaczkow pod minimapa
    private static final float NAME_LABEL_MAX_VIEW = 95f;   // z orbity imiona znikaja
    private float brushPreview;   // promien podgladu pedzla (0 = brak)
    private boolean brushSquare;  // true = kwadrat kaflowy (teren), false = okrag (gumka/celownik)

    private float grassTimer = 0f;

    // ---------- skaczace ryby przy brzegu ----------
    private java.util.List<int[]> shoreTiles;                                  // kafle wody stykajace sie z ladem
    private final java.util.List<float[]> fishJumps = new java.util.ArrayList<>(); // {x, z, wiek, lustro, plusk}
    private final java.util.Random fxRng = new java.util.Random();
    private float fishSpawnTimer;
    private static final float FISH_JUMP_LIFE = 0.9f;
    private static final int FISH_JUMP_MAX = 36;
    private java.util.List<int[]> waterTiles;   // CALA tafla, nie tylko brzeg - ryby biora tez na glebi

    // ---------- fajerwerki zwyciestwa ----------
    private final java.util.List<float[]> fireworks = new java.util.ArrayList<>(); // {x, z, wiek, barwa, faza}
    private float fwSpawnTimer;
    private float fwX, fwZ;
    private float celebrateLeft;                       // ile sekund pokazu zostalo
    private float mournLeft, mournX, mournZ;           // zaloba: gasnace zgliszcza nad upadla osada
    private static final float FW_LIFE = 1.7f;         // zycie jednej rakiety (start+rozblysk)
    private static final float FW_LAUNCH = 0.35f;      // czesc zycia na wznoszenie

    // ---------- minimapa ----------
    private static final float MM_SIZE = 200f;   // bok minimapy w pikselach
    private com.jme3.scene.Node mmNode;
    private Geometry mmTerrain, mmMarkers, mmFocus;
    private Material mmMat;
    private Material mmTerrainMat;   // klon z barwa sezonu/sniegu
    private boolean mmVisible = true;
    private float mmTimer;
    private float mmX, mmY;
    private FilterPostProcessor fpp;
    private BloomFilter bloom;
    private FogFilter fog;
    private boolean fxEnabled = false;   // przelacznik oprawy (klawisz w AevumApp)
    private boolean fppAttached;        // czy procesor jest podlaczony do viewportu
    /** Meteory w locie i zaraz po uderzeniu. */
    private final List<Meteor> meteors = new ArrayList<>();
    /** Sekundy lotu i wybuchu. */
    private static final float METEOR_FALL = 1.25f, METEOR_BLAST = 1.9f;

    private static final class Meteor {
        final float x, z, r;
        float age;
        Runnable strike;     // skutek: dopiero gdy spadnie

        Meteor(float x, float z, float r, Runnable strike) {
            this.x = x;
            this.z = z;
            this.r = r;
            this.strike = strike;
        }
    }
    private boolean banditFacingLeft;
    private final List<float[]> souls = new ArrayList<>();   // {x, y, wiek}
    private static final float SOUL_LIFE = 30f;   // sekundy wznoszenia do zaniku
    private static final float[] ZERO12 = new float[12];
    private int grassBand;                    // ktore pasmo mapy odswiezamy w tym przebiegu
    private static final int GRASS_BANDS = 4;
    private boolean showDiploLines = true;
    private float caravanHeading;   // kierunek marszu - renderer lustrzy sprite wg niego
    private Geometry mmView;   // ramka pokazujaca widoczny wycinek swiata
    private Vector3f focusTarget;   // cel plynnego przelotu (null = brak)

    public boolean isDiploLinesVisible() {
        return showDiploLines;
    }

    public void toggleDiploLines() {
        showDiploLines = !showDiploLines;
    }

    @Override
    protected void initialize(Application app) {
        this.app = (SimpleApplication) app;
        SimulationAppState s = app.getStateManager().getState(SimulationAppState.class);
        this.world = s.getWorld();
        this.sim = s.getSimulation();
        this.gw = world.getWidth();
        this.gh = world.getHeight();
        computeHeights();
        computeShore();

        sprites = new SpriteFactory();
        spriteMat = new Material(this.app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        spriteMat.setBoolean("VertexColor", true);
        spriteMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        shadowMat = new Material(this.app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        shadowMat.setBoolean("VertexColor", true);
        shadowMat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        shadowMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        shadowMat.getAdditionalRenderState().setDepthWrite(false);

        solid = new SolidWorld(this.app, new SolidWorld.Land() {
            @Override
            public float heightAt(float x, float z) {
                return RenderAppState.this.heightAt(x, z);
            }

            @Override
            public boolean seen(float x, float z, float margin) {
                return inView(x, z, margin);
            }

            @Override
            public boolean cleared(float x, float z) {
                return titleScene != null ? titleScene.covers(x, z) : inSettlement(x, z);
            }

            @Override
            public ColorRGBA hue(int tribe) {
                return tribeHue(tribe);
            }
        });
        solid.lay(world, height);
        hearing = new Hearing(app.getStateManager().getState(SimulationAppState.class).getSoundscape(), this::heightAt);

        entityShadowGeom = newGeom("entityShadows", shadowMat, RenderQueue.Bucket.Transparent);
        overlayGeom = newGeom("overlay", shadowMat, RenderQueue.Bucket.Transparent);
        entityGeom = newGeom("entities", spriteMat, RenderQueue.Bucket.Opaque);
        rootNode = ((com.jme3.app.SimpleApplication) app).getRootNode();
        camera = app.getCamera();

        centerOnMap();
        this.app.getCamera().setParallelProjection(true);
        updateCamera();
        nightAmt = sim.isNight() ? 1f : 0f;
        applyDaylight();
        refreshEntities(0f);
        buildMinimap();
        setupPostFx();
        setupInput();
    }

    private Geometry newGeom(String name, Material mat, RenderQueue.Bucket bucket) {
        Geometry g = new Geometry(name, new Mesh());
        g.setMaterial(mat);
        g.setQueueBucket(bucket);
        // siatki przebudowywane co klatke maja bryle otaczajaca o klatke starsza niz dane -
        // przy maksymalnym zblizeniu jME odrzucalo cala geometrie (trakty znikaly hurtem).
        // Wlasny culling (inView) i tak wpuszcza tylko to, co w kadrze.
        g.setCullHint(com.jme3.scene.Spatial.CullHint.Never);
        app.getRootNode().attachChild(g);
        return g;
    }

    public void recenter() {
        focus.set(gw / 2f, 0, gh / 2f);
    }

    public boolean isNameLabelsVisible() {
        return nameLabelsVisible;
    }

    public void setNameLabelsVisible(boolean v) {
        nameLabelsVisible = v;
    }

    public void follow(Npc n) {
        followNpc = n;
    }

    public Npc getFollowed() {
        return (followNpc != null && followNpc.dead) ? null : followNpc;
    }

    public void stopFollow() {
        followNpc = null;
    }

    /**
     * Podglad pedzla trybu Boga pod kursorem (0 = wylaczony).
     */
    public void setBrushPreview(float radius, boolean square) {
        brushPreview = radius;
        brushSquare = square;
    }

    private float fireLeft, fireX, fireZ, fireR;
    private float quakeLeft;   // trzesienie: drzenie kamery przez chwile
    private float blessLeft, blessX, blessZ, blessR;   // slup swiatla laski
    private float bloomLeft, bloomX, bloomZ, bloomR; // rozkwit: zielony blysk zyznosci
    private float plagueLeft, plagueX, plagueZ, plagueR; // plaga: toksyczne opary
    private float highlightLeft, highlightX, highlightZ; // podswietlenie budynku z Lupy
    private float fortifyLeft, fortifyX, fortifyZ;         // efekt fortyfikacji (wal + iskry)
    /** Blyskawica w tle burzy (tylko obraz), jasnosc zorzy i to, jak bardzo tornado zaciemnia niebo. */
    private float farX, farZ, auroraGlow, gloom;
    private boolean farBolt;
    private float stormIn = 9f, flashLeft, flashHard;      // burza: kiedy nastepna blyskawica, ile zostalo blysku i jak silny
    private float boltLeft, boltX, boltZ;              // piorun: slup + rozblysk sceny

    // wedrowny kupiec: neutralny byt wedrujacy miedzy osadami, podbija ich dobrobyt
    private final java.util.List<float[]> festivals = new java.util.ArrayList<>();   // {x, z, wiek} aktywne swieta
    private final java.util.Map<Integer, Float> festivalCooldown = new java.util.HashMap<>();  // id -> pozostaly czas blokady
    private float festivalScan = 5f;   // co ile sekund sprawdzamy nastroje osad
    private boolean traderActive;
    private float traderX, traderZ, traderTimer = 40f;
    private int traderTargetId = -1;
    private final java.util.Random traderRng = new java.util.Random();

    // wedrowny medrzec: neutralny byt niosacy WIEDZE (odpowiednik kupca dla rozwoju cywilizacji)
    private boolean sageActive;
    private float sageX, sageZ, sageTimer = 70f;
    private int sageTargetId = -1;

    // wedrowny rozbojnik: neutralny byt-zagrozenie - lupi osade przy dotarciu
    private boolean banditActive;
    private float banditX, banditZ, banditTimer = 100f;
    private int banditTargetId = -1;
    private float banditPulseTimer;   // odliczanie do kolejnego werbla napiecia (przyspiesza przy zblizeniu)
    private boolean bloodMoon;        // rzadka noc krwawego ksiezyca (zlowieszcza, smielsi rozbojnicy)

    // karawana sojusznicza: kursuje miedzy dwiema sprzymierzonymi osadami (zysk z sojuszu)
    private boolean caravanActive;
    private float caravanX, caravanZ, caravanTimer = 55f;
    private int caravanTargetId = -1;

    private float wildfireTimer = 20f;   // odliczanie do proby naturalnego pozaru (tylko w susze)
    private float coldsnapTimer = 20f;   // odliczanie do fali mrozu (tylko w srogiej zamieci)
    private float plentyTimer = 120f;    // odliczanie do proby Roku obfitosci (rzadkie, dobre czasy)
    private float plentyGlowLeft;        // zlocista poswiata przechodzaca nad swiatem
    private final java.util.List<float[]> alarms = new java.util.ArrayList<>();  // {x, z, wiek} - czerwony alarm nad atakowana osada
    private float viewMinX, viewMaxX, viewMinZ, viewMaxZ;   // prostokat widocznosci w swiecie (z kamery)
    private com.jme3.scene.Node rootNode;      // uchwyt do sceny (Application nie ma getRootNode)
    private com.jme3.renderer.Camera camera;   // kamera do osi billboardu

    /**
     * Alarm ataku: pulsujacy czerwony sygnal nad osada (wojna/najazd).
     */
    public void alarmAt(float x, float z) {
        alarms.add(new float[]{Math.max(0, Math.min(gw, x)), Math.max(0, Math.min(gh, z)), 0f});
    }

    /**
     * Swieta: osady o wysokim morale okresowo swietuja (luna + iskry + dzwony +
     * kronika).
     */
    private void updateFestivals(float tpf) {
        for (java.util.Iterator<java.util.Map.Entry<Integer, Float>> it = festivalCooldown.entrySet().iterator(); it.hasNext();) {
            java.util.Map.Entry<Integer, Float> e = it.next();
            float v = e.getValue() - tpf;
            if (v <= 0) {
                it.remove();
            } else {
                e.setValue(v);
            }
        }
        for (int i = festivals.size() - 1; i >= 0; i--) {
            festivals.get(i)[2] += tpf;
            if (festivals.get(i)[2] > 6f) {
                festivals.remove(i);   // swieto trwa 6 s
            }
        }
        festivalScan -= tpf;
        if (festivalScan > 0f) {
            return;
        }
        festivalScan = 5f;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) < 6) {
                continue;
            }
            if (t.morale < 0.85 || festivalCooldown.containsKey(t.id)) {
                continue;
            }
            festivals.add(new float[]{(float) t.homeX, (float) t.homeY, 0f});
            solid.feast((float) t.homeX, (float) t.homeY);       // tance i muzykanci
            festivalCooldown.put(t.id, 90f);                     // kolejne swieto tej osady najwczesniej za 90 s
            Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
            if (ss != null) {
                ss.stinger("festival");
            }
        }
    }

//    /** Czy trwa noc krwawego ksiezyca (zlowieszcza, sprzyja rozbojnikom). */
//    public boolean isBloodMoon() { return bloodMoon; }
    /**
     * Id osady, ku ktorej zmierza rozbojnik (lub -1). Dla oznaczenia zagrozenia
     * w panelach UI.
     */
    public int getBanditTargetId() {
        return banditActive ? banditTargetId : -1;
    }

    /**
     * Toast informujacy gracza o nadciagajacym wedrowcu (imie osady-celu).
     */
    private void warnWanderer(String key, Tribe dest, boolean threat) {
        if (app instanceof AevumApp a) {
            String nm = dest.name != null ? dest.name : "#" + dest.id;
            a.notifyWanderer(key, nm, threat);
        }
    }

    /**
     * Krok wedrowca ku celowi z lokalnym omijaniem wody: probuje isc wprost, a
     * gdy przed nim woda - skreca wzdluz brzegu (kilka katow w lewo/prawo).
     * Zwraca {nowyX, nowyZ}.
     */
    /**
     * true jesli kafel (world) jest ladem i w granicach.
     */
    private boolean isLand(float wx, float wz) {
        int ix = (int) wx, iz = (int) wz;
        return world.inBounds(ix, iz) && !world.isWater(ix, iz);
    }

    /**
     * Czy droga na sucho z (cx,cz) w kierunku ang na dystans len jest wolna od
     * wody (probkowanie).
     */
    private boolean clearAhead(float cx, float cz, float ang, float len) {
        float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
        for (float t = 1f; t <= len; t += 1f) {
            if (!isLand(cx + ca * t, cz + sa * t)) {
                return false;
            }
        }
        return true;
    }

    private float lastSteerSide = 1f;   // pamiec strony obchodzenia wody (spojny objazd, bez drgania)

    /**
     * Krok ku celowi z omijaniem wody: patrzy kilka kafli w przod (lookahead) i
     * wybiera najmniejszy skret dajacy sucha droge; przy jeziorze trzyma raz
     * obrana strone, by objechac je do konca.
     */
    private float[] stepAvoidingWater(float cx, float cz, float tx, float tz, float sp) {
        float dx = tx - cx, dz = tz - cz;
        float d = (float) Math.hypot(dx, dz);
        if (d < 1e-3f) {
            return new float[]{cx, cz};
        }
        float baseAng = (float) Math.atan2(dz, dx);
        float look = Math.min(6f, Math.max(3f, d));   // jak daleko w przod sprawdzamy sucha droge
        if (clearAhead(cx, cz, baseAng, look)) {
            return new float[]{cx + (float) Math.cos(baseAng) * sp, cz + (float) Math.sin(baseAng) * sp};
        }
        // Zwiększono zakres skanowania: teraz dochodzi do ~180 stopni (3.14), by wyjść z ślepych zaułków
        float[] mags = {0.35f, 0.7f, 1.05f, 1.4f, 1.75f, 2.1f, 2.6f, 3.0f};
        for (float m : mags) {
            for (float side : new float[]{lastSteerSide, -lastSteerSide}) {
                float a = baseAng + side * m;
                if (clearAhead(cx, cz, a, look)) {
                    lastSteerSide = side;
                    return new float[]{cx + (float) Math.cos(a) * sp, cz + (float) Math.sin(a) * sp};
                }
            }
        }
        // Awaryjnie: szukamy jakiegokolwiek lądu wokół, nawet jeśli musimy wejść w kąt 180 stopni (cofnąć się)
        for (float m : mags) {
            for (float side : new float[]{lastSteerSide, -lastSteerSide}) {
                float a = baseAng + side * m;
                if (isLand(cx + (float) Math.cos(a) * sp, cz + (float) Math.sin(a) * sp)) {
                    return new float[]{cx + (float) Math.cos(a) * sp, cz + (float) Math.sin(a) * sp};
                }
            }
        }
        return new float[]{cx, cz};
    }

    /**
     * Rok obfitosci: rzadkie dobre wydarzenie w pogodne, spokojne czasy -
     * obdarowuje wszystkie osady. Warunek: brak suszy i zamieci oraz przyzwoite
     * srednie morale swiata. Przeciwwaga dla klesk.
     */
    private void updatePlenty(float tpf) {
        if (plentyGlowLeft > 0f) {
            plentyGlowLeft -= tpf;
        }
        if (droughtAmt > 0.3f || blizAmt > 0.3f) {
            plentyTimer = 120f;
            return;
        }   // tylko lagodna aura
        plentyTimer -= tpf;
        if (plentyTimer > 0f) {
            return;
        }
        plentyTimer = 150f + traderRng.nextFloat() * 120f;       // rzadkie: co 150-270 s
        java.util.List<Tribe> live = new java.util.ArrayList<>();
        double moraleSum = 0;
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                live.add(t);
                moraleSum += t.morale;
            }
        }
        if (live.size() < 2) {
            return;                             // potrzeba zyjacego swiata
        }
        if (moraleSum / live.size() < 0.55) {
            return;              // tylko gdy swiat sie ma dobrze
        }
        for (Tribe t : live) {
            sim.godBless((int) t.homeX, (int) t.homeY, 1);       // zywnosc + zloto + morale kazdej osadzie
        }
        sim.addEvent("event.plenty", -1, -1);
        plentyGlowLeft = 6f;                                     // zlocista poswiata nad krajobrazem
        Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.stinger("festival");                 // radosny motyw (jak swieto, ale swiatowy)
        }
    }

    /**
     * Fala mrozu podczas srogiej zamieci: co jakis czas losowa osada traci
     * troche jedzenia i morale. Odpowiednik pozaru dla zimy - czyni zamiec
     * realnym zagrozeniem (reaguj Blogoslawienstwem/pogoda).
     */
    private void updateColdSnap(float tpf) {
        if (blizAmt < 0.6f) {
            coldsnapTimer = 20f;
            return;
        }
        coldsnapTimer -= tpf;
        if (coldsnapTimer > 0f) {
            return;
        }
        coldsnapTimer = 30f + traderRng.nextFloat() * 40f;        // proba co 30-70 s
        java.util.List<Tribe> live = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                live.add(t);
            }
        }
        if (live.isEmpty()) {
            return;
        }
        Tribe dest = live.get(traderRng.nextInt(live.size()));
        int food = Math.min(dest.stock(Resource.FOOD), 6);
        if (food > 0) {
            dest.take(Resource.FOOD, food);            // zamarzniete/zuzyte zapasy
        }
        dest.morale = Math.max(0, dest.morale - 0.12);
        sim.addEvent("event.coldsnap", dest.id, -1);
        alarmAt((float) dest.homeX, (float) dest.homeY);         // wizualny sygnal (jak przy zagrozeniu)
        Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.stinger("coldsnap");
        }
    }

    /**
     * Naturalny pozar lasu podczas suszy: co jakis czas zaplon losowego zywego
     * drzewa i okolicy. Zamienia susze w realne zagrozenie - gracz musi
     * reagowac (Deszcz/Rozkwit).
     */
    private void updateWildfire(float tpf) {
        if (droughtAmt < 0.6f) {
            wildfireTimer = 20f;
            return;
        }   // tylko przy wyraznej suszy
        wildfireTimer -= tpf;
        if (wildfireTimer > 0f) {
            return;
        }
        wildfireTimer = 25f + traderRng.nextFloat() * 35f;        // kolejna proba za 25-60 s
        java.util.List<Tree> trees = new java.util.ArrayList<>();
        for (Tree t : sim.getTrees()) {
            if (!t.dead && !inSettlement(t.x + 0.5f, t.y + 0.5f)) {
                trees.add(t);
            }
        }
        if (trees.isEmpty()) {
            return;
        }
        Tree src = trees.get(traderRng.nextInt(trees.size()));
        int r = 2 + traderRng.nextInt(2);                         // niewielki, ale rozprzestrzeniony ogien
        sim.godFire(src.x, src.y, r);
        igniteAt(src.x + 0.5f, src.y + 0.5f, r);
        sim.addEvent("event.wildfire", -1, -1);
        Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.stinger("fire");
        }
    }

    /**
     * Karawana sojusznicza: startuje w jednej osadzie, idzie do jej sojusznika
     * i wzbogaca go. Pojawia sie tylko gdy istnieje para sprzymierzonych osad -
     * nagroda za dyplomacje.
     */
    private void updateCaravan(float tpf) {
        if (!caravanActive) {
            caravanTimer -= tpf;
            if (caravanTimer <= 0f) {
                java.util.List<Tribe> live = new java.util.ArrayList<>();
                for (Tribe t : sim.getTribes()) {
                    if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                        live.add(t);
                    }
                }
                java.util.List<int[]> pairs = new java.util.ArrayList<>();
                for (int i = 0; i < live.size(); i++) {
                    for (int j = i + 1; j < live.size(); j++) {
                        if (sim.areAllied(live.get(i).id, live.get(j).id)) {
                            pairs.add(new int[]{live.get(i).id, live.get(j).id});
                        }
                    }
                }
                if (!pairs.isEmpty()) {
                    int[] pr = pairs.get(traderRng.nextInt(pairs.size()));
                    Tribe from = null, to = null;
                    for (Tribe t : sim.getTribes()) {
                        if (t.id == pr[0]) {
                            from = t;
                        }
                        if (t.id == pr[1]) {
                            to = t;
                        }
                    }
                    if (from != null && to != null) {
                        caravanX = (float) from.homeX;
                        caravanZ = (float) from.homeY;
                        caravanTargetId = to.id;
                        caravanActive = true;
                    }
                }
                caravanTimer = 55f + traderRng.nextFloat() * 45f;   // co 55-100 s (gdy sa sojusze)
            }
            return;
        }
        Tribe dest = null;
        for (Tribe t : sim.getTribes()) {
            if (t.id == caravanTargetId) {
                dest = t;
                break;
            }
        }
        if (dest == null || dest.granary == null || sim.tribePopulation(dest.id) == 0) {
            caravanActive = false;
            return;
        }
        float dx = (float) dest.homeX - caravanX, dz = (float) dest.homeY - caravanZ;
        float d = (float) Math.hypot(dx, dz);
        if (d < 1.5f) {
            sim.godBless((int) dest.homeX, (int) dest.homeY, 1);   // zysk z wymiany (zloto + morale)
            sim.addEvent("event.caravan", dest.id, -1);
            Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
            if (ss != null) {
                ss.stinger("caravan");
            }
            caravanActive = false;
        } else {
            float px = caravanX, pz = caravanZ;
            float[] st = stepAvoidingWater(caravanX, caravanZ, (float) dest.homeX, (float) dest.homeY, 1.0f * tpf);
            caravanX = st[0];
            caravanZ = st[1];
            float ddx = caravanX - px, ddz = caravanZ - pz;
            if (ddx * ddx + ddz * ddz > 1e-8f) {
                caravanHeading = (float) Math.atan2(ddz, ddx);   // patrzy tam, dokad faktycznie idzie
            }
        }
    }

    /**
     * Punkt wejscia wedrowca: na skraju mapy, ale wybrany tak, by byl ladem
     * (nie woda). Skanuje krawedz najblizsza celowi i szuka najblizszego
     * suchego kafla; gdy brak, oddala sie od wody.
     */
    private float[] spawnEdge(Tribe dest) {
        // Minimalny dystans od osady, aby wędrowiec nie pojawił się "pod nosem"
        double minSpawnDist = 40.0;

        // 1. Szukamy na krawędziach mapy (X)
        boolean leftEdge = dest.homeX < gw / 2f;
        float ex = leftEdge ? 1f : gw - 1f;
        float best = -1f;
        float bestZ = (float) dest.homeY;
        for (int z = 1; z < gh - 1; z++) {
            if (world.isWater((int) ex, z)) {
                continue;
            }
            float dz = Math.abs(z - (float) dest.homeY);
            // Sprawdzamy, czy punkt jest wystarczająco daleko od osady
            if (Math.hypot(ex - dest.homeX, z - dest.homeY) >= minSpawnDist) {
                if (best < 0 || dz < best) {
                    best = dz;
                    bestZ = z;
                }
            }
        }
        if (best >= 0) {
            return new float[]{ex, bestZ};
        }

        // 2. Szukamy na krawędziach mapy (Z)
        float ez = dest.homeY < gh / 2f ? 1f : gh - 1f;
        best = -1f;
        float bestX = (float) dest.homeX;
        for (int x = 1; x < gw - 1; x++) {
            if (world.isWater(x, (int) ez)) {
                continue;
            }
            float dx = Math.abs(x - (float) dest.homeX);
            // Sprawdzamy, czy punkt jest wystarczająco daleko od osady
            if (Math.hypot(x - dest.homeX, ez - dest.homeY) >= minSpawnDist) {
                if (best < 0 || dx < best) {
                    best = dx;
                    bestX = x;
                }
            }
        }
        if (best >= 0) {
            return new float[]{bestX, ez};
        }

        // 3. AWARYJNIE: Zeskanuj promieniście teren wokół osady w głąb mapy.
        // Zaczynamy od 40 kafli, by wymusić dystans.
        for (int r = 40; r < Math.min(gw, gh) / 2; r += 5) {
            for (double a = 0; a < Math.PI * 2; a += 0.5) {
                int nx = (int) (dest.homeX + Math.cos(a) * r);
                int ny = (int) (dest.homeY + Math.sin(a) * r);
                if (world.inBounds(nx, ny) && !world.isWater(nx, ny)) {
                    return new float[]{nx, ny};
                }
            }
        }

        // Ostateczny fallback (gdyby w ogóle nie było lądu w promieniu 40 kafli)
        return new float[]{(float) dest.homeX, (float) dest.homeY};
    }

    /**
     * Wedrowny rozbojnik: przy dotarciu lupi osade (kradnie zloto i jedzenie,
     * tnie morale, alarm).
     */
    private void updateBandit(float tpf) {
        if (!banditActive) {
            banditTimer -= tpf * (bloodMoon ? 2.5f : 1f);   // w krwawy ksiezyc lupiezcy smielsi (czestsze napasci)
            if (banditTimer <= 0f) {
                if (nightAmt < 0.5f) {
                    banditTimer = 8f;
                    return;
                }   // rozbojnicy uderzaja noca - czekaj na zmrok
                java.util.List<Tribe> live = new java.util.ArrayList<>();
                for (Tribe t : sim.getTribes()) {
                    if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                        live.add(t);
                    }
                }
                if (!live.isEmpty()) {
                    Tribe dest = live.get(traderRng.nextInt(live.size()));
                    banditTargetId = dest.id;
                    float[] sp = spawnEdge(dest);
                    banditX = sp[0];
                    banditZ = sp[1];
                    banditActive = true;
                    warnWanderer("warn.bandit", dest, true);
                }
                banditTimer = 400f + traderRng.nextFloat() * 160f;   // rzadki (200-360 s)
            }
            return;
        }
        Tribe dest = null;
        for (Tribe t : sim.getTribes()) {
            if (t.id == banditTargetId) {
                dest = t;
                break;
            }
        }
        if (dest == null || dest.granary == null || sim.tribePopulation(dest.id) == 0) {
            banditActive = false;
            return;
        }
        float dx = (float) dest.homeX - banditX, dz = (float) dest.homeY - banditZ;
        float d = (float) Math.hypot(dx, dz);
        if (d < 1.5f) {
            Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
            // fortyfikacje daja szanse odparcia napasci (kazdy poziom ~30%, max 85%)
            float defense = Math.min(0.85f, dest.fortLevel * 0.30f);
            if (traderRng.nextFloat() < defense) {
                dest.morale = Math.min(1.0, dest.morale + 0.05);   // duma z obrony
                sim.addEvent("event.repel", dest.id, -1);
                blessAt((float) dest.homeX, (float) dest.homeY, 2f);   // zloty blysk zwyciestwa
                if (ss != null) {
                    ss.stinger("repel");
                }
            } else {
                int gold = Math.min(dest.stock(Resource.GOLD), 6);
                int food = Math.min(dest.stock(Resource.FOOD), 10);
                if (gold > 0) {
                    dest.take(Resource.GOLD, gold);
                }
                if (food > 0) {
                    dest.take(Resource.FOOD, food);
                }
                dest.morale = Math.max(0, dest.morale - 0.2);
                sim.addEvent("event.bandit", dest.id, -1);
                alarmAt((float) dest.homeX, (float) dest.homeY);   // czerwony alarm jak przy najezdzie
                if (ss != null) {
                    ss.stinger("bandit");
                }
            }
            banditActive = false;
        } else {
            float prevBX = banditX;
            float[] st = stepAvoidingWater(banditX, banditZ, (float) dest.homeX, (float) dest.homeY, 0.5f * tpf);
            banditX = st[0];
            banditZ = st[1];   // szybki napastnik, omija wode
            if (banditX < prevBX - 1e-4f) {
                banditFacingLeft = true;       // maszeruje w strone malejacego X
            } else if (banditX > prevBX + 1e-4f) {
                banditFacingLeft = false;
            }
            // werbel napiecia: im blizej celu, tym czesciej bije (od ~2.2 s do ~0.6 s)
            banditPulseTimer -= tpf;
            if (banditPulseTimer <= 0f) {
                float near = Math.max(0f, Math.min(1f, 1f - d / 40f));   // 0 daleko, 1 tuz przy osadzie
                banditPulseTimer = 2.2f - 1.6f * near;
                Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
                if (ss != null) {
                    ss.stinger("banditpulse");
                }
            }
        }
    }

    /**
     * Wedrowny medrzec: jak kupiec, ale przy dotarciu podnosi WIEDZE osady
     * (rozwoj cywilizacji).
     */
    private void updateSage(float tpf) {
        if (!sageActive) {
            sageTimer -= tpf;
            if (sageTimer <= 0f) {
                if (sim.weather == Simulation.Weather.BLIZZARD) {
                    sageTimer = 15f;   // w zamiec nikt nie rusza w droge - przeczekaj
                    return;
                }
                java.util.List<Tribe> live = new java.util.ArrayList<>();
                for (Tribe t : sim.getTribes()) {
                    if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                        live.add(t);
                    }
                }
                if (!live.isEmpty()) {
                    // medrzec ciagnie tam, gdzie wiedzy najbardziej brakuje (losowanie wazone)
                    Tribe dest = live.get(traderRng.nextInt(live.size()));
                    for (int tryN = 0; tryN < 3; tryN++) {
                        Tribe cand = live.get(traderRng.nextInt(live.size()));
                        if (cand.knowledge < dest.knowledge) {
                            dest = cand;
                        }
                    }
                    sageTargetId = dest.id;
                    float[] sp = spawnEdge(dest);   // wejscie na skraju LADU
                    sageX = sp[0];
                    sageZ = sp[1];
                    sageActive = true;
                    warnWanderer("warn.sage", dest, false);
                }
                sageTimer = 70f + traderRng.nextFloat() * 50f;   // rzadszy niz kupiec (70-120 s)
            }
            return;
        }
        Tribe dest = null;
        for (Tribe t : sim.getTribes()) {
            if (t.id == sageTargetId) {
                dest = t;
                break;
            }
        }
        if (dest == null || dest.granary == null || sim.tribePopulation(dest.id) == 0) {
            sageActive = false;
            return;
        }
        float dx = (float) dest.homeX - sageX, dz = (float) dest.homeY - sageZ;
        float d = (float) Math.hypot(dx, dz);
        if (d < 1.5f) {
            dest.knowledge = Math.min(1.0, dest.knowledge + 0.15);   // dar wiedzy
            dest.morale = Math.min(1.0, dest.morale + 0.05);
            sim.addEvent("event.sage", dest.id, -1);
            blessAt(sageX, sageZ, 2f);
            Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
            if (ss != null) {
                ss.stinger("sage");
            }
            sageActive = false;
        } else {
            float[] st = stepAvoidingWater(sageX, sageZ, (float) dest.homeX, (float) dest.homeY, 0.5f * tpf);
            sageX = st[0];
            sageZ = st[1];   // dostojny krok, omija wode
        }
    }

    /**
     * Wedrowny kupiec: pojawia sie okresowo, idzie do losowej zywej osady i ja
     * wzbogaca.
     */
    private void updateTrader(float tpf) {
        if (!traderActive) {
            traderTimer -= tpf;
            if (traderTimer <= 0f) {
                java.util.List<Tribe> live = new java.util.ArrayList<>();
                for (Tribe t : sim.getTribes()) {
                    if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                        live.add(t);
                    }
                }
                if (live.size() >= 1) {
                    Tribe dest = live.get(traderRng.nextInt(live.size()));
                    traderTargetId = dest.id;
                    float[] sp = spawnEdge(dest);   // wejscie na skraju LADU (nie na wodzie)
                    traderX = sp[0];
                    traderZ = sp[1];
                    traderActive = true;
                    warnWanderer("warn.trader", dest, false);
                }
                traderTimer = 40f + traderRng.nextFloat() * 40f;   // kolejny kupiec za 40-80 s
            }
            return;
        }
        Tribe dest = null;
        for (Tribe t : sim.getTribes()) {
            if (t.id == traderTargetId) {
                dest = t;
                break;
            }
        }
        if (dest == null || dest.granary == null || sim.tribePopulation(dest.id) == 0) {
            traderActive = false;   // cel zniknal - kupiec odchodzi
            return;
        }
        float dx = (float) dest.homeX - traderX, dz = (float) dest.homeY - traderZ;
        float d = (float) Math.hypot(dx, dz);
        if (d < 1.5f) {
            sim.godBless((int) dest.homeX, (int) dest.homeY, 1);   // dar zlota + morale (istniejace API)
            sim.addEvent("event.trader", dest.id, -1);
            blessAt(traderX, traderZ, 2f);   // blysk przy transakcji
            Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
            if (ss != null) {
                ss.stinger("trade");
            }
            traderActive = false;
        } else {
            float[] st = stepAvoidingWater(traderX, traderZ, (float) dest.homeX, (float) dest.homeY, 0.5f * tpf);
            traderX = st[0];
            traderZ = st[1];   // marsz z omijaniem wody
        }
    }

    /**
     * Piorun: oslepiajacy slup swiatla w jeden punkt + krotki rozblysk calej
     * sceny.
     */
    public void strikeAt(float x, float z) {
        boltX = x;
        boltZ = z;
        boltLeft = 0.6f;
    }

    /**
     * Efekt mocy Fortyfikacja: kamienny pierscien walu + iskry wznoszace sie
     * wokol osady.
     */
    public void fortify(Tribe t) {
        fortifyX = t.granary.x + 0.5f;
        fortifyZ = t.granary.y + 0.5f;
        fortifyR = wallRadius(t);       // tam, gdzie naprawde staje mur
        fortifyLeft = 3f;
    }

    private float fortifyR = 7.5f;

    /** Mur obejmuje cala zabudowe osady, nie tylko srodek. */
    private float wallRadius(Tribe t) {
        float cx = t.granary.x + 0.5f, cz = t.granary.y + 0.5f, ring = 7.5f;
        for (Building b : sim.getBuildings()) {
            if (ownerOf(b) == t) {
                ring = Math.max(ring, Math.min(17f, (float) Math.hypot(b.x + 0.5f - cx, b.y + 0.5f - cz) + 3.4f));
            }
        }
        return ring;
    }

    /**
     * Podswietlenie budynku wskazanego w Lupie: zloty pulsujacy pierscien +
     * slup nad dachem.
     */
    public void highlightBuilding(float x, float z) {
        highlightX = x;
        highlightZ = z;
        highlightLeft = 5f;
        followNpc = null;
        focusTarget = new Vector3f(x + 0.5f, 0, z + 0.5f);
    }

    /**
     * Rozkwit: zielony rozblysk zyznosci + opadajace listki nad odnowionym
     * terenem.
     */
    public void bloomAt(float x, float z, float r) {
        bloomX = x;
        bloomZ = z;
        bloomR = r;
        bloomLeft = 3f;
    }

    /**
     * Plaga: trujace opary unoszace sie nad terenem.
     */
    public void plagueAt(float x, float z, float r) {
        plagueX = x;
        plagueZ = z;
        plagueR = r;
        plagueLeft = 4.5f;
    }

    /**
     * Blogoslawienstwo: slup zlotego swiatla i iskry laski nad osada.
     */
    public void blessAt(float x, float z, float r) {
        blessX = x;
        blessZ = z;
        blessR = r;
        blessLeft = 4f;
    }

    /**
     * Trzesienie ziemi: wstrzasa kamera przez ~1.6 s.
     */
    public void shake() {
        quakeLeft = 1.6f;
    }

    /**
     * Blysk pozaru z pedzla Boga: plomienie + dym w promieniu przez chwile.
     */
    public void igniteAt(float x, float z, float r) {
        fireX = x;
        fireZ = z;
        fireR = r;
        fireLeft = 3.5f;
    }

    /**
     * Zgliszcza zaloby nad upadla osada (przegrana).
     */
    public void mournAt(float x, float z) {
        mournX = Math.max(0, Math.min(gw, x));
        mournZ = Math.max(0, Math.min(gh, z));
        mournLeft = 10f;
    }

    /**
     * Pokaz fajerwerkow nad punktem swiata (zwyciestwo).
     */
    public void celebrateAt(float x, float z) {
        fwX = Math.max(0, Math.min(gw, x));
        fwZ = Math.max(0, Math.min(gh, z));
        celebrateLeft = 12f;
    }

    public void focusOn(float x, float z) {
        followNpc = null;                              // teleport przerywa sledzenie
        focusTarget = new Vector3f(x + 0.5f, 0, z + 0.5f);
        viewSize = Math.min(viewSize, 70f);   // jesli patrzysz z orbity - przybliz do akcji
    }

    public void centerOnMap() {
        recenter();
        viewSize = Math.max(gw, gh) * 0.55f;
    }

    /**
     * Przebudowa sceny po edycji terenu (pedzel), nowym swiecie (F8) lub
     * wczytaniu zapisu (F9). Pobiera aktualny World/Simulation z
     * SimulationAppState, odbudowuje relief, teren i scenerie. ZACHOWUJE widok
     * kamery (nie centruje) - przy malowaniu terenu nic nie skacze.
     */
    public void reloadWorld() {
        SimulationAppState s = app.getStateManager().getState(SimulationAppState.class);
        if (s == null) {
            return;
        }
        if (world != s.getWorld()) {
            meteors.clear();     // lecial w tamten swiat
        }
        this.world = s.getWorld();
        this.sim = s.getSimulation();
        this.gw = world.getWidth();
        this.gh = world.getHeight();
        computeHeights();
        computeShore();     // przelicza takze waterTiles
        fishJumps.clear();

        solid.lay(world, height);
        refreshEntities(0f);

        focus.x = Math.max(0, Math.min(gw, focus.x));   // utrzymaj widok w granicach
        focus.z = Math.max(0, Math.min(gh, focus.z));
        updateCamera();
        buildMinimap();
        clearNameLabels();   // nowy/wczytany swiat = nowe imiona pod tymi samymi id
    }

    /**
     * Imiona osad nad ich centrami: rzut swiata na ekran, kolor flagi, tylko
     * przy zblizeniu.
     */
    /** Nazwa osady, a w czasie wojny pod nia to, co robi jej oddzial. */
    private String warWords(Tribe t) {
        if (t.routUntil > sim.elapsed) {
            return t.name + "\n" + I18n.get("war.rout");
        }
        if (t.mustering) {
            return t.name + "\n" + I18n.get("war.muster");
        }
        float[] band = t.warbandOut ? band(t) : null;
        Tribe foe = band == null ? null : foeOf(t);
        return foe == null ? t.name
                : t.name + "\n" + I18n.get("war.march", foe.name == null ? "#" + foe.id : foe.name, (int) band[2]);
    }

    /** Srodek oddzialu w polu i ilu w nim ludzi, albo null. */
    private float[] band(Tribe t) {
        float x = 0f, z = 0f;
        int n = 0;
        for (Npc p : sim.getNpcs()) {
            if (!p.dead && p.group == t.id && (p.task == Npc.Task.FIGHT || p.task == Npc.Task.RAID)
                    && Math.hypot(p.x - t.homeX, p.y - t.homeY) > 7) {       // obroncy u siebie to nie wyprawa
                x += (float) p.x;
                z += (float) p.y;
                n++;
            }
        }
        return n == 0 ? null : new float[]{x / n, z / n, n};
    }

    /** Najblizszy wrog z zywa osada: na niego idzie oddzial (ta sama zasada co w symulacji). */
    private Tribe foeOf(Tribe t) {
        Tribe foe = null;
        double best = 200;
        for (Tribe o : sim.getTribes()) {
            if (o == t || o.granary == null || sim.tribePopulation(o.id) == 0 || !sim.areHostile(t.id, o.id)) {
                continue;
            }
            double d = Math.hypot(o.homeX - t.homeX, o.homeY - t.homeY);
            if (d < best) {
                best = d;
                foe = o;
            }
        }
        return foe;
    }

    /** Dokad idzie oddzial: strzalka po ziemi od niego do celu, w barwie osady, ktora go wyslala. */
    private void buildWarPaths() {
        for (Tribe t : sim.getTribes()) {
            if (!t.warbandOut || t.granary == null || sim.tribePopulation(t.id) == 0) {
                continue;
            }
            float[] b = band(t);
            Tribe foe = b == null ? null : foeOf(t);
            if (foe == null) {
                continue;
            }
            float dx = (float) foe.homeX - b[0], dz = (float) foe.homeY - b[1], d = (float) Math.hypot(dx, dz);
            if (d < 11f) {
                continue;            // juz na miejscu
            }
            dx /= d;
            dz /= d;
            ColorRGBA c = tribeHue(t.id);
            float beat = (System.currentTimeMillis() % 1200L) / 1200f;
            for (float s = 2.5f + 2.4f * beat; s < d - 8f; s += 2.4f) {       // groty jeden za drugim
                float px = b[0] + dx * s, pz = b[1] + dz * s;
                if (!inView(px, pz, 2f)) {
                    continue;
                }
                for (int side = -1; side <= 1; side += 2) {
                    float ex = px - dx * 0.75f - dz * 0.62f * side, ez = pz - dz * 0.75f + dx * 0.62f * side;
                    overlay.addGroundQuad(ex, heightAt(ex, ez) + 0.16f, ez, px, heightAt(px, pz) + 0.16f, pz,
                            0.20f, c.r, c.g, c.b, 0.85f);
                }
            }
        }
    }

    private void updateNameLabels() {
        boolean show = nameLabelsVisible && viewSize < NAME_LABEL_MAX_VIEW;
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0 || t.name == null) {
                continue;
            }
            seen.add(t.id);
            Label l = nameLabels.get(t.id);
            if (l == null) {
                l = new Label(t.name);
                l.setColor(new ColorRGBA().interpolateLocal(tribeHue(t.id), ColorRGBA.White, 0.55f));   // czytelne na trawie i na ciemnym tle
                l.setBackground(new com.simsilica.lemur.component.QuadBackgroundComponent(new ColorRGBA(0.05f, 0.04f, 0.03f, 0.55f), 7f, 2f));
                nameLabels.put(t.id, l);
                app.getGuiNode().attachChild(l);
            }
            if (!show) {
                l.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
                continue;
            }
            float gy = heightAt((float) t.homeX, (float) t.homeY);
            Vector3f sp = app.getCamera().getScreenCoordinates(
                    new Vector3f((float) t.homeX, gy + 4.5f, (float) t.homeY));
            if (sp.z < 0f || sp.z > 1f) {
                l.setCullHint(com.jme3.scene.Spatial.CullHint.Always);
                continue;
            }
            l.setCullHint(com.jme3.scene.Spatial.CullHint.Inherit);
            String words = warWords(t);
            if (!words.equals(l.getText())) {
                l.setText(words);
                l.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
                l.setPreferredSize(null);
            }
            Vector3f ps = l.getPreferredSize();
            float k = pl.aevum.ui.Scale.now();   // rzut jest w kropkach ekranu, panele w swojej mierze
            l.setLocalTranslation(sp.x / k - ps.x * 0.5f, sp.y / k + ps.y, 4);
        }
        java.util.Iterator<java.util.Map.Entry<Integer, Label>> it = nameLabels.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<Integer, Label> e = it.next();
            if (!seen.contains(e.getKey())) {   // osada wymarla - podpis znika
                e.getValue().removeFromParent();
                it.remove();
            }
        }
    }

    /** Inny jezyk albo inna wielkosc liter: podpisy i legenda powstaja od nowa. */
    public void relabel() {
        clearNameLabels();
        if (mmLegend != null) {
            mmLegend.removeFromParent();
            buildMinimapLegend();   // dolaczy sie sama, gdy minimapa jest widoczna
        }
    }

    private void clearNameLabels() {
        for (Label l : nameLabels.values()) {
            l.removeFromParent();
        }
        nameLabels.clear();
    }

    // ---------- minimapa ----------
    public boolean isMinimapVisible() {
        return mmVisible;
    }

    public void setMinimapVisible(boolean v) {
        if (v != mmVisible) {
            toggleMinimap();
        }
    }

    public void toggleMinimap() {
        mmVisible = !mmVisible;
        if (mmNode == null) {
            return;
        }
        if (mmVisible) {
            app.getGuiNode().attachChild(mmNode);
        } else {
            mmNode.removeFromParent();
            if (mmLegend != null) {
                mmLegend.removeFromParent();
            }
        }
    }

    /**
     * Klik w obszar minimapy: przenosi kadr kamery. true = klik skonsumowany.
     */
    public boolean minimapClick(com.jme3.math.Vector2f cur) {
        if (!mmVisible || mmNode == null || mmNode.getParent() == null) {
            return false;
        }
        float lx = cur.x - mmX, ly = cur.y - mmY;
        if (lx < 0 || lx > MM_SIZE || ly < 0 || ly > MM_SIZE) {
            return false;
        }
        followNpc = null;
        focus.x = (MM_SIZE - lx) / MM_SIZE * gw;   // lustro X - klik trafia tam, gdzie wskazuje mapa
        focus.z = ly / MM_SIZE * gh;
        return true;
    }

    private void buildMinimap() {
        if (mmNode != null) {
            // AKTUALIZACJA W MIEJSCU: teren sie zmienil (pedzel/pora roku), ale wezel, legenda
            // i znaczniki zyja dalej - zero mrugniecia, legenda nie ginie
            mmTerrainMat.setTexture("ColorMap", minimapPicture());
            rebuildMinimapMarkers();
            return;
        }
        mmNode = new com.jme3.scene.Node("minimap");
        if (mmMat == null) {
            mmMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
            mmMat.setBoolean("VertexColor", true);
        }
        com.simsilica.lemur.Container rim = new com.simsilica.lemur.Container();   // zlocona rama jak w panelach
        rim.setBackground(pl.aevum.ui.Skin.panel());
        rim.setPreferredSize(new Vector3f(MM_SIZE + 14f, MM_SIZE + 14f, 1f));
        rim.setLocalTranslation(-7f, MM_SIZE + 7f, -1f);
        mmNode.attachChild(rim);
        mmNode.attachChild(mmQuadGeom("mmBg", -3, -3, MM_SIZE + 6, MM_SIZE + 6,
                new ColorRGBA(0.05f, 0.06f, 0.09f, 1f), 0));
        mmTerrain = new Geometry("mmTerrain", new com.jme3.scene.shape.Quad(MM_SIZE, MM_SIZE));
        mmTerrainMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        mmTerrainMat.setTexture("ColorMap", minimapPicture());
        mmTerrain.setMaterial(mmTerrainMat);
        mmTerrain.setLocalTranslation(0, 0, 1);
        mmNode.attachChild(mmTerrain);
        mmMarkers = new Geometry("mmMarkers", new Mesh());
        mmMarkers.setMaterial(mmMat);
        mmMarkers.setLocalTranslation(0, 0, 2);
        mmNode.attachChild(mmMarkers);
        // Używamy Quada jako bezpiecznej "zaślepki" posiadającej bufor Position.
        // Zostanie on nadpisany przy pierwszym wywołaniu updateMinimapView().
        mmView = new Geometry("mmView", new com.jme3.scene.shape.Quad(1f, 1f));
        mmView.setMaterial(mmMat);
        mmView.setLocalTranslation(0, 0, 3);   // nad terenem i znacznikami
        mmNode.attachChild(mmView);
        mmFocus = new Geometry("mmFocus", mmDiamondMesh());
        mmFocus.setMaterial(mmMat);
        mmNode.attachChild(mmFocus);
        rebuildMinimapMarkers();
        buildMinimapLegend();
        if (mmVisible) {
            app.getGuiNode().attachChild(mmNode);
        }
    }

    /**
     * Legenda minimapy: kolor tekstu = kolor znacznika, wiec opis sam wskazuje
     * barwe punktu.
     */
    private void buildMinimapLegend() {
        mmLegend = new com.simsilica.lemur.Container();
        mmLegend.setBackground(pl.aevum.ui.Skin.panel());
        String[][] rows = {
            {"mm.settlement", "0.80,0.80,0.85"},
            {"mm.monument", "1.0,0.85,0.25"},
            {"mm.wolves", "1.0,0.30,0.25"},
            {"mm.trader", "0.72,0.45,0.95"},
            {"mm.sage", "0.45,0.65,1.0"},
            {"mm.bandit", "0.85,0.15,0.15"},
            {"mm.caravan", "0.70,0.75,0.35"},};
        for (String[] r : rows) {
            Label l = new Label("\u2022 " + I18n.get(r[0]));
            String[] c = r[1].split(",");
            l.setColor(new ColorRGBA(Float.parseFloat(c[0]), Float.parseFloat(c[1]), Float.parseFloat(c[2]), 1f));
            pl.aevum.ui.Type.set(l, 18f);
            mmLegend.addChild(l);
        }
    }

    /** Barwy mapki w kolejnosci Biome; lady cieplejsze niz w terenie, zeby czytaly sie w malym formacie. */
    private static final int[] MM_COLORS = {0x1D3E58, 0x356C8C, 0xCDB885, 0x77904A, 0x4B6A36, 0x8F8661, 0x8B857C, 0xE8EEF2};

    /**
     * Teren minimapy jako obrazek: barwa biomu, cieniowanie rzezby, ciemny
     * brzeg wody. Lustro X zgodnie z kamera izo.
     */
    private com.jme3.texture.Texture2D minimapPicture() {
        int n = 300;
        java.nio.ByteBuffer px = com.jme3.util.BufferUtils.createByteBuffer(n * n * 4);
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                float wx = (n - 1 - i + 0.5f) * gw / n, wz = (j + 0.5f) * gh / n;
                float r = 0f, g = 0f, b = 0f;
                int wet = 0;
                for (int k = 0; k < 9; k++) {   // srednia z otoczenia: granice biomow sa miekkie
                    int sx = Math.max(0, Math.min(gw - 1, (int) (wx + (k % 3 - 1) * 0.9f)));
                    int sz = Math.max(0, Math.min(gh - 1, (int) (wz + (k / 3 - 1) * 0.9f)));
                    int c = MM_COLORS[world.biomeAt(sx, sz).ordinal()];
                    r += (c >> 16 & 255) / 9f;
                    g += (c >> 8 & 255) / 9f;
                    b += (c & 255) / 9f;
                    wet += world.isWater(sx, sz) ? 1 : 0;
                }
                float lit = 1f;
                if (wet == 0) {                 // swiatlo z lewej gory ekranu
                    float slope = heightAt(wx - 0.8f, wz + 0.8f) - heightAt(wx + 0.8f, wz - 0.8f);
                    lit = Math.max(0.62f, Math.min(1.35f, 1f - slope * 0.22f + (hash01(i * 31 + j, 1.3f) - 0.5f) * 0.05f));
                } else if (wet < 9) {
                    lit = 0.66f;                // obrys wybrzeza
                }
                px.put((byte) Math.min(255, (int) (r * lit))).put((byte) Math.min(255, (int) (g * lit)))
                        .put((byte) Math.min(255, (int) (b * lit))).put((byte) 255);
            }
        }
        px.flip();
        com.jme3.texture.Texture2D t = new com.jme3.texture.Texture2D(new com.jme3.texture.Image(
                com.jme3.texture.Image.Format.RGBA8, n, n, px, com.jme3.texture.image.ColorSpace.sRGB));
        t.setMagFilter(com.jme3.texture.Texture.MagFilter.Bilinear);
        t.setMinFilter(com.jme3.texture.Texture.MinFilter.BilinearNoMipMaps);
        return t;
    }

    /**
     * Znaczniki minimapy: osady (kolor flagi), Pomniki (zloto), watahy wilkow
     * (czerwone punkty).
     */
    private void rebuildMinimapMarkers() {
        java.util.List<float[]> quads = new java.util.ArrayList<>();   // {x, y, pol_boku, r, g, b}
        float kx = MM_SIZE / gw, ky = MM_SIZE / gh;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                continue;
            }
            float mx = MM_SIZE - (float) t.homeX * kx;   // lustro X
            float my = (float) t.homeY * ky;
            ColorRGBA c = tribeHue(t.id);
            quads.add(new float[]{mx, my, 3.5f, c.r, c.g, c.b});
            if (t.monument != null) {
                quads.add(new float[]{mx, my + 5.5f, 2.0f, 1f, 0.85f, 0.25f});   // Pomnik = zloty punkt nad osada
            }
        }
        for (Animal a : sim.getAnimals()) {
            if (a.dead || a.species != pl.aevum.sim.Species.WOLF) {
                continue;
            }
            quads.add(new float[]{MM_SIZE - (float) a.x * kx, (float) a.y * ky, 1.3f, 1f, 0.25f, 0.20f});
        }
        if ((System.currentTimeMillis() / 400L) % 3 != 0) {   // oddzial w polu = migajacy kwadrat w barwie osady
            for (Tribe t : sim.getTribes()) {
                float[] b = t.warbandOut ? band(t) : null;
                if (b != null) {
                    ColorRGBA c = tribeHue(t.id);
                    quads.add(new float[]{MM_SIZE - b[0] * kx, b[1] * ky, 3.4f, 1f, 1f, 1f});
                    quads.add(new float[]{MM_SIZE - b[0] * kx, b[1] * ky, 2.4f, c.r, c.g, c.b});
                }
            }
        }
        if (traderActive) {   // wedrowny kupiec = fioletowy punkt sunacy miedzy osadami
            quads.add(new float[]{MM_SIZE - traderX * kx, traderZ * ky, 2.2f, 0.7f, 0.4f, 0.9f});
        }
        if (sageActive) {     // wedrowny medrzec = blekitny punkt
            quads.add(new float[]{MM_SIZE - sageX * kx, sageZ * ky, 2.2f, 0.4f, 0.6f, 1f});
        }
        if (banditActive) {   // wedrowny rozbojnik = ciemnoczerwony punkt (zagrozenie)
            quads.add(new float[]{MM_SIZE - banditX * kx, banditZ * ky, 2.4f, 0.8f, 0.1f, 0.1f});
        }
        if (caravanActive) {  // karawana sojusznicza = zielono-zloty punkt
            quads.add(new float[]{MM_SIZE - caravanX * kx, caravanZ * ky, 2.0f, 0.7f, 0.75f, 0.35f});
        }
        float[] pos = new float[quads.size() * 4 * 3];
        float[] col = new float[quads.size() * 4 * 4];
        int[] idx = new int[quads.size() * 6];
        int vi = 0, ci = 0, ii = 0, base = 0;
        for (float[] q : quads) {
            float x0 = q[0] - q[2], y0 = q[1] - q[2], x1 = q[0] + q[2], y1 = q[1] + q[2];
            pos[vi++] = x0;
            pos[vi++] = y0;
            pos[vi++] = 0;
            pos[vi++] = x1;
            pos[vi++] = y0;
            pos[vi++] = 0;
            pos[vi++] = x1;
            pos[vi++] = y1;
            pos[vi++] = 0;
            pos[vi++] = x0;
            pos[vi++] = y1;
            pos[vi++] = 0;
            for (int k = 0; k < 4; k++) {
                col[ci++] = q[3];
                col[ci++] = q[4];
                col[ci++] = q[5];
                col[ci++] = 1f;
            }
            idx[ii++] = base;
            idx[ii++] = base + 1;
            idx[ii++] = base + 2;
            idx[ii++] = base;
            idx[ii++] = base + 2;
            idx[ii++] = base + 3;
            base += 4;
        }
        Mesh m = new Mesh();
        if (base > 0) {
            m.setBuffer(VertexBuffer.Type.Position, 3, pos);
            m.setBuffer(VertexBuffer.Type.Color, 4, col);
            m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        } else {
            m.setBuffer(VertexBuffer.Type.Position, 3, new float[]{0, 0, 0, 0, 0, 0, 0, 0, 0});
            m.setBuffer(VertexBuffer.Type.Index, 3, new int[]{0, 1, 2});
        }
        m.updateBound();
        mmMarkers.setMesh(m);
    }

    /**
     * Kolor osady zgodny z jej flaga (ta sama formula HSB co w SpriteFactory).
     */
    private static ColorRGBA tribeHue(int id) {
        java.awt.Color c = java.awt.Color.getHSBColor(((id * 67 + 20) % 360) / 360f, 0.9f, 0.95f);
        return new ColorRGBA(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1f);
    }

    /**
     * Obrys rombu (kadr kamery) o promieniu 1 - skalowany w update.
     */
    private Mesh mmDiamondMesh() {
        float[][] pts = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
        float w = 0.09f;
        float[] pos = new float[4 * 4 * 3];
        float[] col = new float[4 * 4 * 4];
        int[] idx = new int[4 * 6];
        int vi = 0, ci = 0, ii = 0, base = 0;
        ColorRGBA c = new ColorRGBA(1f, 1f, 0.85f, 1f);
        for (int e = 0; e < 4; e++) {
            float ax = pts[e][0], ay = pts[e][1];
            float bx = pts[(e + 1) % 4][0], by = pts[(e + 1) % 4][1];
            float dx = bx - ax, dy = by - ay;
            float len = (float) Math.hypot(dx, dy);
            float nx = -dy / len * w, ny = dx / len * w;
            pos[vi++] = ax + nx;
            pos[vi++] = ay + ny;
            pos[vi++] = 0;
            pos[vi++] = bx + nx;
            pos[vi++] = by + ny;
            pos[vi++] = 0;
            pos[vi++] = bx - nx;
            pos[vi++] = by - ny;
            pos[vi++] = 0;
            pos[vi++] = ax - nx;
            pos[vi++] = ay - ny;
            pos[vi++] = 0;
            for (int k = 0; k < 4; k++) {
                col[ci++] = c.r;
                col[ci++] = c.g;
                col[ci++] = c.b;
                col[ci++] = 1f;
            }
            idx[ii++] = base;
            idx[ii++] = base + 1;
            idx[ii++] = base + 2;
            idx[ii++] = base;
            idx[ii++] = base + 2;
            idx[ii++] = base + 3;
            base += 4;
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        m.updateBound();
        return m;
    }

    private Geometry mmQuadGeom(String name, float x, float y, float w, float h, ColorRGBA c, float z) {
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3,
                new float[]{x, y, z, x + w, y, z, x + w, y + h, z, x, y + h, z});
        m.setBuffer(VertexBuffer.Type.Color, 4, new float[]{
            c.r, c.g, c.b, 1f, c.r, c.g, c.b, 1f, c.r, c.g, c.b, 1f, c.r, c.g, c.b, 1f});
        m.setBuffer(VertexBuffer.Type.Index, 3, new int[]{0, 1, 2, 0, 2, 3});
        m.updateBound();
        Geometry g = new Geometry(name, m);
        g.setMaterial(mmMat);
        return g;
    }

    /**
     * Deterministyczny szum 0..1 (opad: pozycje/fazy drobin bez trzymania
     * stanu).
     */
    private static float hash01(int i, float salt) {
        double v = Math.sin(i * 12.9898 + salt) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    /**
     * Kafle wody graniczace z ladem - tam wyskakuja ryby.
     */
    private void computeShore() {
        shoreTiles = new java.util.ArrayList<>();
        waterTiles = new java.util.ArrayList<>();
        for (int x = 1; x < gw - 1; x++) {
            for (int z = 1; z < gh - 1; z++) {
                if (!world.isWater(x, z)) {
                    continue;
                }
                waterTiles.add(new int[]{x, z});
                if (world.isWalkable(x + 1, z) || world.isWalkable(x - 1, z)
                        || world.isWalkable(x, z + 1) || world.isWalkable(x, z - 1)) {
                    shoreTiles.add(new int[]{x, z});
                }
            }
        }
    }

    // ---------- relief ----------
    private void computeHeights() {
        height = new float[gw + 1][gh + 1];
        for (int i = 0; i <= gw; i++) {
            int sx = Math.min(i, gw - 1);
            for (int j = 0; j <= gh; j++) {
                height[i][j] = relief(world.elevationAt(sx, Math.min(j, gh - 1)));
            }
        }
        // Zbocza osuwaja sie do tego nachylenia. Przyroda ma najwyzej 0.85 na kafel, wiec
        // dotyczy to tylko miejsc zmienionych przez gracza: krater i pedzle robily pionowe sciany.
        for (int i = 0; i <= gw; i++) {
            for (int j = 0; j <= gh; j++) {
                slump(i, j, i - 1, j, STEEP);
                slump(i, j, i, j - 1, STEEP);
                slump(i, j, i - 1, j - 1, STEEP * 1.414f);
                slump(i, j, i - 1, j + 1, STEEP * 1.414f);
            }
        }
        for (int i = gw; i >= 0; i--) {
            for (int j = gh; j >= 0; j--) {
                slump(i, j, i + 1, j, STEEP);
                slump(i, j, i, j + 1, STEEP);
                slump(i, j, i + 1, j + 1, STEEP * 1.414f);
                slump(i, j, i + 1, j - 1, STEEP * 1.414f);
            }
        }
    }

    private static final float STEEP = 0.95f;

    private void slump(int i, int j, int ni, int nj, float most) {
        if (ni >= 0 && nj >= 0 && ni <= gw && nj <= gh) {
            height[i][j] = Math.min(height[i][j], height[ni][nj] + most);
        }
    }

    private static float relief(double e) {
        float t = (float) Math.max(0, Math.min(1, (e - WATER_LEVEL) / (1.0 - WATER_LEVEL)));
        return MAX_RELIEF * (float) Math.pow(t, 1.5);
    }

    private float heightAt(float fx, float fz) {
        int x0 = clamp((int) Math.floor(fx), 0, gw - 1);
        int z0 = clamp((int) Math.floor(fz), 0, gh - 1);
        float tx = Math.max(0, Math.min(1, fx - x0)), tz = Math.max(0, Math.min(1, fz - z0));
        float h00 = height[x0][z0], h10 = height[x0 + 1][z0], h01 = height[x0][z0 + 1], h11 = height[x0 + 1][z0 + 1];
        float a = h00 + (h10 - h00) * tx, b = h01 + (h11 - h01) * tx;
        return a + (b - a) * tz;
    }

    /**
     * Punkt na POWIERZCHNI terenu pod kursorem (picking dla trybu Boga).
     * Przeciecie z plaszczyzna y=0 nie wystarcza - relief siega MAX_RELIEF,
     * wiec przy kamerze izometrycznej klik na wzgorzu trafialby kilka kafli
     * "za" nim (ekranowo powyzej kursora). Marsz po promieniu + bisekcja.
     */
    public Vector3f pickGround(com.jme3.math.Vector2f cursor) {
        Camera cam = app.getCamera();
        Vector3f near = cam.getWorldCoordinates(cursor, 0f);
        Vector3f far = cam.getWorldCoordinates(cursor, 1f);
        Vector3f dir = far.subtract(near).normalizeLocal();
        if (Math.abs(dir.y) < 1e-5f) {
            return null;
        }

        float tTop = (MAX_RELIEF + 1f - near.y) / dir.y;   // wejscie nad najwyzszy relief
        float tZero = (0f - near.y) / dir.y;               // wyjscie na poziomie morza
        float t0 = Math.min(tTop, tZero), t1 = Math.max(tTop, tZero);
        t0 = Math.max(0f, t0);

        final int STEPS = 220;
        float dt = (t1 - t0) / STEPS;
        float prevT = t0;
        for (int i = 1; i <= STEPS; i++) {
            float t = t0 + i * dt;
            Vector3f p = near.add(dir.mult(t));
            if (p.y <= heightAt(p.x, p.z)) {
                float lo = prevT, hi = t;                  // pierwszy krok pod powierzchnia
                for (int k = 0; k < 12; k++) {             // bisekcja doslifowuje punkt styku
                    float mid = (lo + hi) * 0.5f;
                    Vector3f m = near.add(dir.mult(mid));
                    if (m.y <= heightAt(m.x, m.z)) {
                        hi = mid;
                    } else {
                        lo = mid;
                    }
                }
                return near.add(dir.mult((lo + hi) * 0.5f));
            }
            prevT = t;
        }
        return near.add(dir.mult(tZero));                  // nic nie trafione -> poziom morza
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    // ---------- teren ----------
    /**
     * Ile sniegu (0..1) wg pory roku - tylko w glebokiej zimie.
     */
    private float snowAmt() {
        float base = Math.max(0f, Math.min(1f, 1f - (float) sim.seasonalWarmth() / 0.35f));
        return Math.max(base, blizAmt * 0.7f);   // zamiec bieli laki niezaleznie od pory roku
    }

    private void updateGrass() {
        // PASMAMI: cwiartka mapy na przebieg - ten sam efekt, cztery razy mniejszy skok
        int x0 = gw * grassBand / GRASS_BANDS, x1 = gw * (grassBand + 1) / GRASS_BANDS;
        grassBand = (grassBand + 1) % GRASS_BANDS;
        solid.graze(x0, x1);
    }

    private void setupInput() {
        var im = app.getInputManager();
        im.addMapping("pan_up", new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        im.addMapping("pan_down", new KeyTrigger(KeyInput.KEY_S), new KeyTrigger(KeyInput.KEY_DOWN));
        im.addMapping("pan_left", new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        im.addMapping("pan_right", new KeyTrigger(KeyInput.KEY_D), new KeyTrigger(KeyInput.KEY_RIGHT));
        im.addMapping("zoom_in", new KeyTrigger(KeyInput.KEY_EQUALS), new KeyTrigger(KeyInput.KEY_ADD),
                new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        im.addMapping("zoom_out", new KeyTrigger(KeyInput.KEY_MINUS), new KeyTrigger(KeyInput.KEY_SUBTRACT),
                new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        im.addMapping("center", new KeyTrigger(KeyInput.KEY_C));
        im.addMapping("pan_drag", new MouseButtonTrigger(MouseInput.BUTTON_MIDDLE));
        im.addListener(this, "pan_up", "pan_down", "pan_left", "pan_right", "zoom_in", "zoom_out",
                "center", "pan_drag");
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (pressed && (name.equals("pan_up") || name.equals("pan_down") || name.equals("pan_left")
                || name.equals("pan_right") || name.equals("pan_drag") || name.equals("center"))) {
            followNpc = null;   // reczne sterowanie przerywa sledzenie
        }
        switch (name) {
            case "pan_up" ->
                panUp = pressed;
            case "pan_down" ->
                panDown = pressed;
            case "pan_left" ->
                panLeft = pressed;
            case "pan_right" ->
                panRight = pressed;
            case "center" -> {
                if (pressed) {
                    recenter();
                }
            }
            case "pan_drag" -> {
                midDrag = pressed;
                grabPoint = pressed ? pickGround(app.getInputManager().getCursorPosition()) : null;
            }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        boolean zoomIn = name.equals("zoom_in");
        if (!zoomIn && !name.equals("zoom_out")) {
            return;
        }
        float oldSize = viewSize;
        if (zoomIn) {
            viewSize = Math.max(ZOOM_MIN, viewSize * (1f - 0.6f * value));
        } else {
            viewSize = Math.min(maxView(), viewSize * (1f + 0.6f * value));
        }
        // ZOOM DO KURSORA: punkt swiata pod mysza zostaje pod mysza (nawigacja jak w edytorach map).
        // Przesuwamy focus w strone celu proporcjonalnie do zmiany skali.
        if (viewSize != oldSize) {
            Vector3f p = pickGround(app.getInputManager().getCursorPosition());
            if (p != null) {
                float k = 1f - viewSize / oldSize;
                focus.x += (p.x - focus.x) * k;
                focus.z += (p.z - focus.z) * k;
                focus.x = Math.max(0, Math.min(gw, focus.x));
                focus.z = Math.max(0, Math.min(gh, focus.z));
            }
        }
    }

    private float maxView() {
        return Math.max(gw, gh) * 0.8f;
    }

    @Override
    public void update(float tpf) {
        if (focusTarget != null) {
            focus.x += (focusTarget.x - focus.x) * Math.min(1f, tpf * 4.5f);
            focus.z += (focusTarget.z - focus.z) * Math.min(1f, tpf * 4.5f);
            if (Math.abs(focusTarget.x - focus.x) < 0.4f && Math.abs(focusTarget.z - focus.z) < 0.4f) {
                focusTarget = null;   // dolecielismy
            }
        }
        float sp = PAN_SPEED * (viewSize / 70f) * tpf;
        if (panUp) {
            focus.x += sp;
            focus.z += sp;
        }
        if (panDown) {
            focus.x -= sp;
            focus.z -= sp;
        }
        if (panLeft) {
            focus.x += sp;
            focus.z -= sp;
        }
        if (panRight) {
            focus.x -= sp;
            focus.z += sp;
        }
        for (int i = meteors.size() - 1; i >= 0; i--) {
            Meteor m = meteors.get(i);
            m.age += tpf;
            if (m.age >= METEOR_FALL && m.strike != null) {
                Runnable strike = m.strike;
                m.strike = null;
                solid.struck(m.x, m.z, m.r);
                shake();
                strike.run();
            }
            if (m.age >= METEOR_FALL + METEOR_BLAST) {
                meteors.remove(i);
            }
        }
        focus.x = Math.max(0, Math.min(gw, focus.x));
        focus.z = Math.max(0, Math.min(gh, focus.z));

        // TRYB OBSERWATORA: kamera miekko podaza za sledzonym mieszkancem
        if (followNpc != null) {
            if (followNpc.dead) {
                followNpc = null;                      // bohater zmarl - seans konczy sie sam
            } else {
                float ease = Math.min(1f, tpf * 3f);
                focus.x += ((float) followNpc.x - focus.x) * ease;
                focus.z += ((float) followNpc.y - focus.z) * ease;
            }
        }

        // CHWYT MAPY (srodkowy przycisk): punkt zlapany pod kursorem plynie razem z mysza
        if (midDrag && grabPoint != null) {
            Vector3f p = pickGround(app.getInputManager().getCursorPosition());
            if (p != null) {
                focus.x += grabPoint.x - p.x;
                focus.z += grabPoint.z - p.z;
                focus.x = Math.max(0, Math.min(gw, focus.x));
                focus.z = Math.max(0, Math.min(gh, focus.z));
            }
        }

        updateCamera();
        refreshEntities(tpf);

        // Sprawdzamy, czy symulacja jest spauzowana. Jeśli tak, zamrażamy wszystkie
        // animacje czasowe (wędrowcy, pogoda, efekty), ale pozostawiamy kamerę i renderowanie aktywne.
        SimulationAppState sas = app.getStateManager().getState(SimulationAppState.class);
        boolean paused = (sas != null && sas.paused);
        if (sim != null && sim.soulSpawns != null && !sim.soulSpawns.isEmpty()) {
            for (float[] s : sim.soulSpawns) {
                souls.add(new float[]{s[0], s[1], 0f});
            }
            sim.soulSpawns.clear();
        }
        for (int i = souls.size() - 1; i >= 0; i--) {
            float[] s = souls.get(i);
            s[2] += tpf;
            if (s[2] > SOUL_LIFE) {
                souls.remove(i);                 // bezpiecznik: dusza poza kadrem w poziomie
                continue;
            }
            // znika dopiero, gdy przekroczy GORNA krawedz ekranu - niezaleznie od zoomu
            float wy = heightAt(s[0], s[1]) + 1.0f + soulRise(s[2]);
            com.jme3.renderer.Camera cam = app.getCamera();
            float w = cam.getWidth(), h = cam.getHeight();
            com.jme3.math.Vector3f sc = cam.getScreenCoordinates(
                    new com.jme3.math.Vector3f(s[0], wy, s[1]));
            if (sc.y > cam.getHeight() + 120f) {
                souls.remove(i);
            }
        }
        if (!paused) {
            grassTimer -= tpf;
            if (grassTimer <= 0f) {
                updateGrass();
                grassTimer = GRASS_INTERVAL;
            }

            // asynchroniczne skoki ryb: losowy kafel brzegu, losowy odstep
            fishSpawnTimer -= tpf;
            if (fishSpawnTimer <= 0f && waterTiles != null && !waterTiles.isEmpty()) {
                fishSpawnTimer = 0.10f + fxRng.nextFloat() * 0.20f;      // duzo czesciej niz dotad
                int burst = 1 + fxRng.nextInt(3);                        // czasem kilka plusków naraz
                for (int b = 0; b < burst && fishJumps.size() < FISH_JUMP_MAX; b++) {
                    // PREFERUJ KADR: wiekszosc tafli jest poza ekranem, wiec losujemy kilka razy
                    // i bierzemy pierwszy kafel w polu widzenia - inaczej gracz nie widzi nic
                    int[] s = null;
                    for (int t = 0; t < 10; t++) {
                        java.util.List<int[]> pool = (fxRng.nextFloat() < 0.55f && !shoreTiles.isEmpty())
                                ? shoreTiles : waterTiles;               // brzeg czesciej, ale nie tylko
                        int[] cand = pool.get(fxRng.nextInt(pool.size()));
                        if (inView(cand[0], cand[1], 2f)) {
                            s = cand;
                            break;
                        }
                        if (t == 9) {
                            s = cand;                                    // nic w kadrze - niech plusnie gdziekolwiek
                        }
                    }
                    fishJumps.add(new float[]{
                        s[0] + 0.2f + fxRng.nextFloat() * 0.6f,
                        s[1] + 0.2f + fxRng.nextFloat() * 0.6f,
                        0f,
                        fxRng.nextBoolean() ? 1f : -1f,
                        0f});
                }
            }
            for (int i = fishJumps.size() - 1; i >= 0; i--) {
                float[] j = fishJumps.get(i);
                j[2] += tpf;
                if (j[2] >= FISH_JUMP_LIFE) {
                    fishJumps.remove(i);
                }
            }

            if (mournLeft > 0f) {
                mournLeft -= tpf;
            }
            if (fireLeft > 0f) {
                fireLeft -= tpf;
            }
            if (quakeLeft > 0f) {
                quakeLeft -= tpf;
            }
            if (blessLeft > 0f) {
                blessLeft -= tpf;
            }
            if (bloomLeft > 0f) {
                bloomLeft -= tpf;
            }
            if (plagueLeft > 0f) {
                plagueLeft -= tpf;
            }
            if (highlightLeft > 0f) {
                highlightLeft -= tpf;
            }
            if (fortifyLeft > 0f) {
                fortifyLeft -= tpf;
            }
            if (boltLeft > 0f) {
                boltLeft -= tpf;
            }
            updateTrader(tpf);
            updateSage(tpf);
            updateBandit(tpf);
            updateCaravan(tpf);
            updateWildfire(tpf);
            updateColdSnap(tpf);
            updatePlenty(tpf);
            updateFestivals(tpf);
            for (int i = alarms.size() - 1; i >= 0; i--) {
                alarms.get(i)[2] += tpf;
                if (alarms.get(i)[2] > 2.5f) {
                    alarms.remove(i);   // alarm gasnie po 2.5 s
                }
            }
            if (celebrateLeft > 0f) {
                celebrateLeft -= tpf;
                fwSpawnTimer -= tpf;
                if (fwSpawnTimer <= 0f) {
                    fwSpawnTimer = 0.30f + fxRng.nextFloat() * 0.40f;
                    fireworks.add(new float[]{
                        fwX - 4f + fxRng.nextFloat() * 8f,
                        fwZ - 4f + fxRng.nextFloat() * 8f,
                        0f,
                        fxRng.nextInt(6),
                        fxRng.nextFloat() * 6.283f});
                    if (hearing != null) {
                        hearing.rocket(fwX, fwZ);
                    }
                }
            }
            for (int i = fireworks.size() - 1; i >= 0; i--) {
                float[] f = fireworks.get(i);
                f[2] += tpf;
                if (f[2] >= FW_LIFE) {
                    fireworks.remove(i);
                }
            }

            float target = sim.isNight() ? 1f : 0f;
            nightAmt += (target - nightAmt) * Math.min(1f, tpf * DAY_NIGHT_EASE);

            // Zamiast ręcznego wykrywania zmiany nocy (prevNightAmt) i rzutowania kostkami,
            // delegujemy logikę krwawego księżyca do klasy GlobalEvent w Simulation.
            boolean eventChanged = sim.globalEvent.update(tpf, sim.isNight());
            if (eventChanged && sim.globalEvent.isBloodMoon()) {
                sim.addEvent("event.bloodmoon", -1, -1);
                Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
                if (ss != null) {
                    ss.stinger("coldsnap");   // niski, zlowieszczy ton wschodu
                }
            }
            // Aktualizujemy lokalny stan renderera, by applyDaylight() mogło z niego korzystać
            bloodMoon = sim.globalEvent.isBloodMoon();

            // plynne wejscie/zejscie pogody (bez skokow koloru)
            Simulation.Weather w = sim.weather;
            float e = Math.min(1f, tpf * 0.8f);
            rainAmt += ((w == Simulation.Weather.RAIN ? 1f : 0f) - rainAmt) * e;
            blizAmt += ((w == Simulation.Weather.BLIZZARD ? 1f : 0f) - blizAmt) * e;
            droughtAmt += ((w == Simulation.Weather.DROUGHT ? 1f : 0f) - droughtAmt) * e;
            storm(tpf);
            // ulewa wlasnie zelzala (byla gesta, teraz slabnie) i jest dzien -> tecza
            if (prevRainAmt > 0.55f && rainAmt <= 0.55f && nightAmt < 0.4f) {
                rainbowLeft = 9f;
            }
            prevRainAmt = rainAmt;
            if (rainbowLeft > 0f) {
                rainbowLeft -= tpf;
            }
        }
        applyDaylight();

        updateNameLabels();

        // Legenda widoczna TYLKO gdy minimapa wlaczona (N) i nie w trybie foto; inaczej odczep bezwarunkowo.
        if (mmLegend != null) {
            boolean showLegend = mmVisible && nameLabelsVisible;
            if (showLegend && mmLegend.getParent() == null) {
                app.getGuiNode().attachChild(mmLegend);
            } else if (!showLegend && mmLegend.getParent() != null) {
                mmLegend.removeFromParent();
            }
        }
        if (mmNode != null && mmVisible) {
            // na srodku, a w waskim oknie dalej w lewo, zeby legenda nie wchodzila pod panel statusu
            float legend = mmLegend == null ? 0f : mmLegend.getPreferredSize().x;
            float wide = app.getCamera().getWidth() / pl.aevum.ui.Scale.now();
            mmX = Math.max(8f, Math.min((wide - MM_SIZE) * 0.5f, wide - 510f - MM_SIZE - legend - 20f));
            mmY = app.getCamera().getHeight() / pl.aevum.ui.Scale.now() - MM_SIZE - 12f;
            mmNode.setLocalTranslation(mmX, mmY, 0);
            if (mmLegend != null && mmLegend.getParent() != null) {
                // po PRAWEJ stronie minimapy, wyrownana do GORNEJ krawedzi (kontener rozwija sie w dol)
                mmLegend.setLocalTranslation(mmX + MM_SIZE + 12f, mmY + MM_SIZE + 7f, 5);
            }
            float k = MM_SIZE / Math.max(gw, gh);
            mmFocus.setLocalTranslation(MM_SIZE - focus.x * (MM_SIZE / gw), focus.z * (MM_SIZE / gh), 3);   // lustro X
            float s = Math.max(6f, viewSize * k);
            mmFocus.setLocalScale(s, s, 1);
            mmTimer += tpf;
            if (mmTimer >= ((traderActive || sageActive || banditActive || caravanActive) ? 0.4f : 1.0f)) {   // czesciej gdy wedrowiec w drodze
                mmTimer = 0f;
                rebuildMinimapMarkers();   // osady moga umierac/wedrowac, kupiec sie przemieszcza
                // minimapa oddycha z pora roku i pogoda (zima/zamiec bieli, jesien zloci)
                ColorRGBA mTint = lerpColor(seasonTint(), SNOW_COLOR, snowAmt() * 0.6f);
                mmTerrainMat.setColor("Color", mTint);
            }
        }
    }

    /** Kregi swiatla rozchodzace sie po ziemi od miejsca, w ktore siegnela moc. */
    private void waves(float x, float y, float z, float r, float t, float red, float green, float blue, float much) {
        for (int k = 0; k < 3; k++) {
            float out = (t * 0.38f + k / 3f) % 1f;
            solid.glow().ring(x, y + 0.10f, z, r * (0.15f + 1.05f * out), red, green, blue, much * (1f - out) * Math.min(1f, out * 6f));
        }
    }

    /**
     * Burza w cieplej polowie roku: co kilkanascie-kilkadziesiat sekund ulewy
     * blysk, a po nim grzmot, tym pozniejszy, im dalej uderzylo. Tylko obraz i
     * dzwiek - niczego nie zapala.
     */
    private void storm(float tpf) {
        flashLeft = Math.max(0f, flashLeft - tpf);
        boolean warm = sim.seasonalWarmth() > 0.45;
        if (rainAmt < 0.75f || !warm) {
            return;
        }
        stormIn -= tpf;
        if (stormIn > 0f) {
            return;
        }
        stormIn = 14f + 26f * fxRng.nextFloat();
        float far = (float) Math.sqrt(fxRng.nextFloat());
        flashLeft = 0.45f;
        flashHard = 0.62f - 0.40f * far;
        farBolt = far < 0.75f;
        float off = viewSize * (0.62f + 0.35f * far), aside = (fxRng.nextFloat() - 0.5f) * viewSize * 1.8f;
        farX = focus.x + 0.7071f * (off - aside);
        farZ = focus.z + 0.7071f * (off + aside);
        Soundscape ss = app.getStateManager().getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.thunder(far, fxRng.nextFloat() * 1.6f - 0.8f);
        }
    }

    /**
     * Globalny mnoznik koloru sceny (pora doby x pora roku) + kolor nieba.
     */
    private void applyDaylight() {
        ColorRGBA dayNight = lerpColor(DAY_TINT, NIGHT_TINT, nightAmt);
        ColorRGBA season = seasonTint();
        ColorRGBA tint = new ColorRGBA(dayNight.r * season.r, dayNight.g * season.g, dayNight.b * season.b, 1f);
        // ZLOTA GODZINA: swit i zmierzch ocieplaja swiat; szczyt w polowie przejscia dzien-noc,
        // zero przy pelnym dniu i pelnej nocy. Chmury (deszcz/zamiec) gasza zorze.
        float golden = (float) Math.sin(Math.PI * Math.max(0f, Math.min(1f, (nightAmt - 0.12f) / 0.76f)));
        golden *= (1f - rainAmt) * (1f - blizAmt);

        // ZAĆMIENIE SŁOŃCA: Nagłe zgaszenie światła w środku dnia (mroczny, niebiesko-fioletowy filtr)
        if (sim.globalEvent.isEclipse()) {
            // Płynne zanikanie wraz z końcem zaćmienia
            float eclipseStr = Math.min(1.0f, (float) (sim.globalEvent.getDuration() / 5.0));
            ColorRGBA eclipseTint = new ColorRGBA(0.15f, 0.08f, 0.25f, 1f);
            // Efekt silny tylko w dzień, w nocy jest niewidoczny
            tint = lerpColor(tint, eclipseTint, eclipseStr * (1.0f - nightAmt) * 0.85f);
        }
        if (golden > 0.001f) {
            // Swit jest rozowy i dopiero potem zloty; zachod schodzi w gleboka miedz, a po nim przychodzi niebieska godzina.
            boolean morning = sim.timeOfDay() < 0.5;
            float late = Math.max(0f, Math.min(1f, (nightAmt - 0.35f) / 0.45f));   // 0 slonce nad horyzontem .. 1 tuz pod nim
            ColorRGBA sun = morning ? new ColorRGBA(1.14f, 0.94f, 0.80f, 1f) : new ColorRGBA(1.20f, 0.89f, 0.68f, 1f);
            ColorRGBA under = morning ? new ColorRGBA(1.16f, 0.90f, 0.94f, 1f) : new ColorRGBA(1.10f, 0.84f, 0.92f, 1f);
            ColorRGBA low = lerpColor(sun, under, late);
            tint = lerpColor(tint, new ColorRGBA(tint.r * low.r, tint.g * low.g, tint.b * low.b, 1f), golden);
        }
        if (bloodMoon && nightAmt > 0.3f) {                 // krwawy ksiezyc: noc broczy czerwienia
            float bm = (nightAmt - 0.3f) / 0.7f * 0.55f;
            ColorRGBA blood = new ColorRGBA(tint.r * 1.25f, tint.g * 0.62f, tint.b * 0.58f, 1f);
            tint = lerpColor(tint, blood, bm);
        }
        // pogoda barwi scene: deszcz gasi i chlodzi, susza zloci, zamiec wybiela
        ColorRGBA wMul = new ColorRGBA(1f, 1f, 1f, 1f);
        // burza w cieplej polowie roku jest ciemna i sina, zimny deszcz tylko szary
        float thunder = Math.max(0f, Math.min(1f, ((float) sim.seasonalWarmth() - 0.35f) / 0.2f));
        wMul = lerpColor(wMul, lerpColor(new ColorRGBA(0.76f, 0.80f, 0.87f, 1f), new ColorRGBA(0.68f, 0.75f, 0.86f, 1f), thunder), rainAmt);
        gloom += ((sim.tornadoActive ? 1f : 0f) - gloom) * 0.03f;
        wMul = lerpColor(wMul, new ColorRGBA(0.70f, 0.72f, 0.70f, 1f), gloom * (1f - rainAmt) * (1f - nightAmt));
        wMul = lerpColor(wMul, new ColorRGBA(wMul.r * 0.94f, wMul.g * 1.14f, wMul.b * 1.02f, 1f), auroraGlow);
        wMul = lerpColor(wMul, new ColorRGBA(1.10f, 1.00f, 0.82f, 1f), droughtAmt);
        wMul = lerpColor(wMul, new ColorRGBA(0.86f, 0.88f, 0.97f, 1f), blizAmt);
        tint = new ColorRGBA(tint.r * wMul.r, tint.g * wMul.g, tint.b * wMul.b, 1f);
        if (mournLeft > 0f) {                              // zaloba studzi scene w sinawa szarosc
            float m = Math.min(1f, mournLeft / 10f) * 0.5f;
            ColorRGBA grey = new ColorRGBA(0.55f, 0.58f, 0.66f, 1f);
            tint = lerpColor(tint, grey, m);
        }
        if (flashLeft > 0f) {                              // daleka blyskawica: dwa krotkie mrugniecia nieba
            float u = 1f - flashLeft / 0.45f, k = Math.max(1f - u * 4.5f, 0.75f * (1f - Math.abs(u - 0.45f) * 4.5f));
            tint = lerpColor(tint, new ColorRGBA(0.86f, 0.92f, 1.08f, 1f), Math.max(0f, k) * flashHard);
        }
        if (boltLeft > 0f) {                               // piorun oslepia scene bialym rozblyskiem
            float fl = boltLeft / 0.6f;
            tint = lerpColor(tint, new ColorRGBA(1f, 1f, 1f, 1f), fl * fl * 0.7f);
        }
        spriteMat.setColor("Color", tint);
        // bryly maja wlasne barwy lisci i sniegu: pora roku barwi je tylko lekko
        sky.light.set(tint.r * (float) Math.pow(season.r, -0.65), tint.g * (float) Math.pow(season.g, -0.65), tint.b * (float) Math.pow(season.b, -0.65), 1f);
        ColorRGBA sky = lerpColor(DAY_SKY, NIGHT_SKY, nightAmt);
        sky = lerpColor(sky, SUNSET_SKY, golden * 0.75f);   // niebo plonie o swicie i zmierzchu
        if (bloodMoon && nightAmt > 0.3f) {                 // czerwona luna na nieboskłonie
            float bm = (nightAmt - 0.3f) / 0.7f * 0.6f;
            sky = lerpColor(sky, new ColorRGBA(0.28f, 0.05f, 0.07f, 1f), bm);
        }
        sky = lerpColor(sky, RAIN_SKY, rainAmt);
        sky = lerpColor(sky, BLIZ_SKY, blizAmt * (1f - nightAmt));  // noca zamiec nie rozjasnia nieba
        app.getViewPort().setBackgroundColor(sky);
        if (fog != null) {
            fog.setFogColor(new ColorRGBA(sky.r * 1.05f, sky.g * 1.05f, sky.b * 1.08f, 1f));  // mgla w barwie nieba
            float dens = 0.6f + rainAmt * 1.4f + blizAmt * 1.8f;   // subtelna; gestsza glownie w deszcz/zamiec
            fog.setFogDensity(dens);
        }
        if (bloom != null) {
            bloom.setBloomIntensity(0.75f + nightAmt * 0.35f);   // noca swiatla nieco mocniej, ale wciaz subtelnie
        }
    }

    /**
     * Plynny odcien wg pory roku (wiosna swieza, lato neutralne, jesien zlota,
     * zima blada).
     */
    private ColorRGBA seasonTint() {
        float seg = (float) (sim.seasonPhase() * 4.0);
        int i = (int) seg % 4;
        float f = seg - (int) seg;
        return lerpColor(SEASON_TINTS[i], SEASON_TINTS[(i + 1) % 4], f);
    }

    private static ColorRGBA lerpColor(ColorRGBA a, ColorRGBA b, float t) {
        return new ColorRGBA(a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, 1f);
    }

    private void updateCamera() {
        Camera cam = app.getCamera();
        float aspect = (float) cam.getWidth() / cam.getHeight();
        cam.setFrustum(-2000, 2000, -viewSize * aspect, viewSize * aspect, viewSize, -viewSize);
        Vector3f eye = focus.add(new Vector3f(-120, 160, -120));
        if (quakeLeft > 0f) {   // amplituda maleje z czasem; szybkie, nieregularne drzenie
            float amp = quakeLeft / 1.6f * viewSize * 0.05f;
            float qt = System.nanoTime() * 1e-9f;
            eye.x += (float) Math.sin(qt * 47.0) * amp;
            eye.y += (float) Math.sin(qt * 61.0) * amp * 0.6f;
            eye.z += (float) Math.cos(qt * 53.0) * amp;
        }
        cam.setLocation(eye);
        cam.lookAt(focus, Vector3f.UNIT_Y);
    }

    private void billboardAxes(Merger m) {
        Camera cam = app.getCamera();
        m.begin(cam.getLeft().negate(), cam.getUp(), cam.getDirection().negate());
    }

    // ---------- sceneria kaflowa ----------
    private static final float SETTLEMENT_RADIUS = 14f; // promien terenu osady (bez drzew)

    /**
     * Czy punkt lezy na terenie ktorejs osady.
     */
    private boolean inSettlement(float wx, float wz) {
        for (Tribe t : sim.getTribes()) {
            if (Math.hypot(wx - t.homeX, wz - t.homeY) < SETTLEMENT_RADIUS) {
                return true;
            }
        }
        return false;
    }

    private static final float[][] FW_COLORS = {{1f, 0.78f, 0.30f}, {1f, 0.34f, 0.26f}, {0.42f, 0.74f, 1f},
        {0.48f, 1f, 0.50f}, {0.86f, 0.50f, 1f}, {1f, 0.95f, 0.85f}};

    // ---------- obraz za ekranem tytulowym ----------
    private TitleScene titleScene;
    private float titleTime, viewBefore;
    private final Vector3f focusBefore = new Vector3f();

    /** Zimowa osada zamiast swiata gry, dopoki trwa menu; kadr gry wraca po wyjsciu. */
    public void setTitleScene(boolean on) {
        if (on == (titleScene != null)) {
            return;
        }
        if (on) {
            titleScene = new TitleScene();
            viewBefore = viewSize;
            focusBefore.set(focus);
        } else {
            titleScene = null;
            viewSize = viewBefore;
            focus.set(focusBefore);
        }
    }

    private void refreshTitle(float tpf) {
        titleTime += Math.min(tpf, 0.1f);
        titleScene.settle(world, sim.getTrees(), this::heightAt);
        // osada w prawej czesci kadru, widok powoli plynie
        viewSize = 11.5f;
        float right = (float) app.getCamera().getWidth() / app.getCamera().getHeight() * viewSize * 0.40f + (float) Math.sin(titleTime * 0.05) * 1.2f;
        float up = -0.6f + (float) Math.cos(titleTime * 0.037) * 0.8f, high = heightAt(titleScene.x(), titleScene.z()) * 0.75f;
        focus.x = titleScene.x() + high + (right + up) * 0.7071f;
        focus.z = titleScene.z() + high + (-right + up) * 0.7071f;
        updateCamera();
        computeViewBounds();
        billboardAxes(movers);
        moverShadows.reset();
        overlay.reset();
        fillSky(tpf);
        TitleScene.dress(sky);
        solid.begin(sky);
        titleScene.draw(solid, world, sky.seconds);
        movers.apply(entityGeom);
        moverShadows.apply(entityShadowGeom);
        overlay.apply(overlayGeom);
        solid.end();
        if (hearing != null) {
            hearing.update(Math.min(tpf, 0.1f), sim, world, solid, sky, (float) app.getCamera().getWidth() / app.getCamera().getHeight(), true);
        }
    }

    // ---------- encje ruchome (co klatke) ----------
    private void refreshEntities(float tpf) {
        if (titleScene != null) {
            refreshTitle(tpf);
            return;
        }
        computeViewBounds();   // prostokat kadru w swiecie - fundament testow inView w tej klatce
        updateMinimapView();   // ramka widoku na minimapie
        boolean detail = viewSize < 130f;   // z orbity drobiazgi i tak sa niewidoczne
        billboardAxes(movers);
        moverShadows.reset();
        overlay.reset();
        beginSolid(tpf);

        // Klatki animacji (0,1,2): zmiana co 200 ms; wspolne dla calej sceny
        int animFrame = (int) (System.currentTimeMillis() / 200) % 3;

        // centra ZYWYCH osad (budynek poza ich zasiegiem = ruina: bez swiatel, dymu, animacji)
        java.util.List<float[]> aliveHomes = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                aliveHomes.add(new float[]{(float) t.homeX, (float) t.homeY});
            }
        }

        // SWIETA I PRZEKLETA ZIEMIA: cud jasnieje ciepla luna, klatwa dymi ciemna mgla
        for (SacredSite s : sim.sites) {
            if (!inView((float) s.x, (float) s.y, 4f)) {
                continue;
            }
            float p = (float) s.power;
            float gy = heightAt((float) s.x, (float) s.y);
            float st = (System.currentTimeMillis() % 1000000L) / 1000f;
            if (s.holy) {
                solid.glow().shaft((float) s.x, gy, (float) s.y, 2.6f, 6.5f, (float) s.x, 1f, 0.90f, 0.58f, 0.30f * p);
                for (int k = 0; k < 9; k++) {                 // iskry wznoszace sie z ziemi
                    float rise = ((st * 0.16f + hash01(k, 3.3f)) % 1f);
                    solid.glow().star((float) s.x + (hash01(k, 5.1f) - 0.5f) * 3.6f, gy + 0.2f + rise * 4f,
                            (float) s.y + (hash01(k, 7.7f) - 0.5f) * 3.6f, 0.30f, hash01(k, 2.3f), 1f, 0.92f, 0.62f,
                            0.9f * p * (float) Math.sin(Math.PI * rise));
                }
            } else {
                for (int k = 0; k < 7; k++) {                 // ciemne opary pelzaja nad przekleta ziemia
                    float a = k * 0.9f + st * 0.10f, d = 0.6f + 2.2f * hash01(k, 4.4f);
                    solid.glow().vapour((float) s.x + (float) Math.cos(a) * d, gy + 0.45f, (float) s.y + (float) Math.sin(a) * d,
                            1.5f, hash01(k, 6.6f), 0.13f, 0.08f, 0.17f, 0.55f * p);
                }
            }
        }

        // ZNACZNIK OBSERWATORA: zlote halo + iskra nad glowa sledzonego mieszkanca
        if (followNpc != null && !followNpc.dead) {
            float fx = (float) followNpc.x, fz = (float) followNpc.y;
            float fgy = heightAt(fx, fz);
            float pulse = 0.9f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 220.0);
            solid.glow().ring(fx, fgy + 0.06f, fz, 0.95f * pulse, 1f, 0.84f, 0.38f, 0.8f);
            solid.glow().star(fx, fgy + 2.0f + 0.15f * pulse, fz, 0.55f, 0.3f, 1f, 0.88f, 0.45f, 1f);
        }

        // STADA PTAKOW: klucze w formacji V suna przez niebo; gesciej o swicie i zmierzchu,
        // znikaja w zamiec. Bezstanowo - kazde stado to funkcja czasu i swojego indeksu.
        float flockDim = (1f - blizAmt) * (0.35f + 0.65f * nightAmt * (1f - nightAmt) * 4f)
                * (sim.seasonalWarmth() > 0.32 ? 1f : 0f);   // zima niebo puste
        if (flockDim > 0.1f) {
            float lt = (System.currentTimeMillis() % 10000000L) / 1000f;
            int flocks = Math.max(3, (gw * gh) / 22000);             // wiecej stad na wiekszych swiatach
            for (int fl = 0; fl < flocks; fl++) {
                float period = 60f + hash01(fl, 3.1f) * 50f;         // przelot przez CALA mape trwa dluzej
                float ph = ((lt + hash01(fl, 7.7f) * period) % period) / period;  // 0..1 przelot
                if (ph > 0.95f) {
                    continue;
                }
                float dir = hash01(fl, 5.2f) < 0.5f ? 1f : -1f;      // kierunek lotu
                // trasa w SWIECIE: od krawedzi do krawedzi mapy, staly tor Z per stado
                float cx = dir > 0 ? (-6f + (gw + 12f) * ph) : (gw + 6f - (gw + 12f) * ph);
                float cz = hash01(fl, 8.4f) * gh;
                if (!inView(cx, cz, 8f)) {
                    continue;                                        // stado poza kadrem
                }
                float alt = 16f + hash01(fl, 2.6f) * 8f;
                int birds = 5 + (int) (hash01(fl, 9.3f) * 4f);
                for (int k = 0; k < birds; k++) {
                    int rank = (k + 1) / 2;                          // formacja V
                    float side = (k % 2 == 0 ? 1f : -1f);
                    float bx = cx - dir * rank * 1.3f;               // V otwarte DO TYLU lotu
                    float bz = cz + side * rank * 1.3f;
                    float gy = heightAt(bx, bz);
                    solid.bird(bx, gy + alt, bz, dir > 0 ? 0 : Math.PI, lt * (2.1f + 0.3f * hash01(fl, k)) + k * 0.37f, 1.25f);
                }
            }
        }

        // PRZELOTY: wiosna i jesienia klucze gesi, duzo liczniejsze i wszystkie w jedna strone.
        int flying = sky.year < 1f ? 1 : sky.year >= 2f && sky.year < 3f ? -1 : 0;
        float passage = flying == 0 ? 0f : (float) Math.sin(Math.PI * (sky.year % 1f)) * (1f - blizAmt);
        if (passage > 0.15f) {
            float lt = (System.currentTimeMillis() % 10000000L) / 1000f;
            for (int fl = 0; fl < Math.max(4, (gw * gh) / 16000); fl++) {
                float period = 70f + hash01(fl, 13.1f) * 40f;
                float ph = (lt / period + hash01(fl, 17.7f)) % 1f;
                float cz = flying > 0 ? -14f + (gh + 28f) * ph : gh + 14f - (gh + 28f) * ph;
                float cx = hash01(fl, 18.4f) * gw + 14f * (ph - 0.5f);
                if (!inView(cx, cz, 16f)) {
                    continue;
                }
                float alt = 13f + hash01(fl, 12.6f) * 7f + 22f * (1f - Math.min(1f, passage * 3f));
                int birds = 9 + (int) (hash01(fl, 19.3f) * 8f);
                for (int k = 0; k < birds; k++) {
                    int rank = (k + 1) / 2;
                    float side = k % 2 == 0 ? 1f : -1f;
                    float waver = 0.25f * (float) Math.sin(lt * 0.7f + k * 1.3f);
                    float bx = cx + side * rank * 0.72f + waver * 0.6f;
                    float bz = cz - flying * rank * 1.65f;
                    solid.bird(bx, Math.max(0f, heightAt(cx, cz)) + alt + 0.3f * waver, bz, flying > 0 ? Math.PI / 2 : -Math.PI / 2,
                            lt * (1.7f + 0.2f * hash01(fl, k)) + k * 0.31f, 1.9f);
                }
                if (hearing != null) {
                    hearing.geese(cx - 0.75f * alt, cz - 0.75f * alt);
                }
            }
        }

        // PORANNA MGLA: o swicie znad wody unosi sie miekka biala mgla, rozwiewa sie z dniem.
        // dawnPhase: silna tuz po nocy (nightAmt spada), zanika w pelnym dniu; tylko przy wodzie.
        float dawnPhase = Math.max(0f, Math.min(1f, (nightAmt - 0.15f) / 0.35f))
                * (1f - rainAmt) * (1f - blizAmt);
        if (detail && dawnPhase > 0.08f && nightAmt < 0.6f) {        // mgla
            float mt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float mspan = viewSize * 1.05f;
            for (int i = 0; i < 34; i++) {
                float wx = focus.x + (hash01(i, 4.4f) * 2f - 1f) * mspan
                        + (float) Math.sin(mt * 0.12f + i) * 2.5f;   // powolne pelzanie mgly
                float wz = focus.z + (hash01(i, 7.1f) * 2f - 1f) * mspan
                        + (float) Math.cos(mt * 0.10f + i) * 2.5f;
                int tx = (int) Math.floor(wx), tz = (int) Math.floor(wz);
                if (!world.inBounds(tx, tz) || !world.isWater(tx, tz)) {
                    continue;
                }
                float swell = 0.7f + 0.3f * (float) Math.sin(mt * 0.4f + i * 1.7f);   // klab gestnieje/rzednie
                float my = heightAt(wx, wz) + 0.3f + 0.4f * (float) Math.sin(mt * 0.25f + i);
                solid.glow().vapour(wx, my + 0.3f, wz, (1.9f + hash01(i, 5.9f) * 1.6f) * swell, hash01(i, 6.4f),
                        0.86f, 0.90f, 0.94f, 0.30f * dawnPhase * swell);
            }
        }

        // ZORZA POLARNA: rzadkie zimowe noce - faliste wstegi swiatla suna nad krajobrazem.
        // Bezstanowo: kazda wstega to lancuch dyskow o wysokosci modulowanej sinusem (kurtyna).
        int auroraSeason = (int) (sim.seasonPhase() * 4) % 4;
        float auroraDim = nightAmt * (1f - rainAmt) * (1f - blizAmt) * (auroraSeason == 3 ? 1f : 0f);
        // zorza tylko w polowie zimowych nocy (deterministyczne "okno" wg fazy sezonu)
        float winterPhase = (float) ((sim.seasonPhase() * 4.0) % 1.0);   // 0..1 w obrebie zimy
        auroraGlow = 0f;
        if (auroraDim > 0.2f && winterPhase > 0.3f && winterPhase < 0.75f) {
            float window = (float) Math.sin(Math.PI * (winterPhase - 0.3f) / 0.45f);   // narasta i gasnie
            float at = (System.currentTimeMillis() % 10000000L) / 1000f;
            auroraGlow = window * auroraDim;   // zielony poblask na sniegu
            // kurtyny swiatla w glebi kadru: w osiach ekranu, wysoko nad ziemia
            for (int rb = 0; rb < 3; rb++) {
                float deep = viewSize * (0.35f + 0.42f * rb), drift = (float) Math.sin(at * 0.05 + rb) * viewSize * 0.2f;
                int n = 26;
                float[] prev = null;
                for (int i = 0; i <= n; i++) {
                    float s = (i / (float) n * 2f - 1f) * viewSize * 2.5f + drift;
                    float d = deep + (float) (Math.sin(at * 0.11 + i * 0.33 + rb * 2.0) * 0.10 + Math.sin(at * 0.07 + i * 0.13) * 0.14) * viewSize;
                    float[] p = {focus.x + (d - s) * 0.7071f, 9f + viewSize * 0.10f, focus.z + (d + s) * 0.7071f};
                    if (prev != null) {
                        solid.glow().curtain(prev[0], prev[1], prev[2], p[0], p[1], p[2], viewSize * 0.75f, 0.2f + rb * 0.31f,
                                (i - 1) / (float) n, i / (float) n, 0.22f, 0.95f, 0.52f, 0.66f * window * auroraDim);
                    }
                    prev = p;
                }
            }
        }

        // TECZA: kolorowy luk po ulewie, gasnacy z czasem; wysoko nad krajobrazem przed kamera
        if (rainbowLeft > 0f) {
            float fade = Math.min(1f, rainbowLeft / 9f) * (1f - nightAmt);
            solid.glow().rainbow(focus.x - viewSize * 0.22f, heightAt(focus.x, focus.z) + 6f, focus.z - viewSize * 0.22f, viewSize * 1.22f, 0.58f * fade);
        }

        // SPADAJACE GWIAZDY: rzadkie meteory przecinaja czyste nocne niebo swietlista smuga.
        // Bezstanowo: kazdy meteor to "okno" czasowe wg indeksu; smuga = lancuch gasnacych iskier.
        float meteorDim = nightAmt * (1f - rainAmt) * (1f - blizAmt);
        if (meteorDim > 0.35f) {
            float mt = (System.currentTimeMillis() % 100000L) / 1000f;   // 100 s cykl
            for (int m = 0; m < 4; m++) {
                float period = 22f + hash01(m, 2.4f) * 30f;              // co ile sekund ten meteor leci
                float ph = ((mt + hash01(m, 6.1f) * period) % period) / period;
                if (ph > 0.10f) {
                    continue;                               // przelot trwa 10% okresu (szybki)
                }
                float prog = ph / 0.10f;                                // 0..1 w obrebie przelotu
                float sx = focus.x - viewSize + hash01(m, 8.3f) * viewSize * 1.5f + prog * viewSize * 0.8f;
                float sz = focus.z - viewSize * 0.7f + hash01(m, 4.9f) * viewSize * 0.6f + prog * viewSize * 0.5f;
                float sy = heightAt(sx, sz) + 22f - prog * 6f;          // opada lekko lecac
                for (int ttl = 0; ttl < 6; ttl++) {                     // ogon smugi
                    float back = ttl * 0.09f;
                    float bx = sx - (prog > back ? viewSize * 0.8f * back : 0);
                    float bz = sz - (prog > back ? viewSize * 0.5f * back : 0);
                    float by = heightAt(bx, bz) + 22f - (prog - back) * 6f;
                    float a = 0.5f * meteorDim * (1f - ttl / 6f) * (float) Math.sin(Math.PI * prog);
                    solid.glow().mote(bx, by, bz, 0.55f * (1f - ttl / 8f), 1f, 0.97f, 0.85f, Math.min(1f, a * 1.7f));
                }
            }
        }

        // SPADAJACE LISCIE: jesienia kolorowe liscie wiruja opadajac nad calym krajobrazem.
        // Bezstanowo: opadanie jak snieg, ale z wirowaniem i jesiennymi barwami; znika w zamiec.
        int leafSeason = (int) (sim.seasonPhase() * 4) % 4;
        float leafDim = (leafSeason == 2 ? 1f : 0f) * (1f - blizAmt);
        if (leafDim > 0.1f) {
            float lt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float lspan = viewSize * 1.1f;
            float fallH = 12f;
            int leaves = Math.max(50, (int) (150 * Math.min(1f, viewSize / 70f)));
            for (int i = 0; i < leaves; i++) {
                float baseX = focus.x + (hash01(i, 2.9f) * 2f - 1f) * lspan;
                float wz = focus.z + (hash01(i, 7.4f) * 2f - 1f) * lspan;
                float wx = baseX + (float) Math.sin(lt * 1.1f + i * 1.3f) * 1.6f;   // wirowanie w locie
                float yy = fallH - ((lt * 1.6f + hash01(i, 5.2f) * fallH) % fallH);  // powolne opadanie
                float ground = heightAt(wx, wz);
                solid.leaf(wx, ground + 0.1f + yy, wz, lt * (1.6f + hash01(i, 3.3f)) + i, i % 4);
            }
        }

        // MOTYLE: cieple pogodne dni wiosny i lata - kolorowe skrzydelka trzepoca nad lakami.
        // Bezstanowo: pozycja = hasz + dryf; trzepot skaluje jasnosc; znikaja w deszcz/noc.
        int flSeason = (int) (sim.seasonPhase() * 4) % 4;
        float flutterDim = (1f - nightAmt) * (1f - rainAmt) * (1f - blizAmt) * (1f - droughtAmt * 0.5f)
                * ((flSeason == 0 || flSeason == 1) ? 1f : 0f);
        if (detail && flutterDim > 0.2f) {                           // motyle
            float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
            int nButter = Math.max(14, (gw * gh) / 1500);      // gestosc wg rozmiaru swiata
            for (int i = 0; i < nButter; i++) {
                float sp = 0.8f + hash01(i, 2.7f) * 1.0f;
                float wx = hash01(i, 5.3f) * gw // baza w SWIECIE
                        + (float) Math.sin(bt * 0.5f * sp + i * 1.7f) * 3.0f;   // meandrujacy lot
                float wz = hash01(i, 8.6f) * gh
                        + (float) Math.cos(bt * 0.42f * sp + i * 2.3f) * 3.0f;
                if (!inView(wx, wz, 2f)) {
                    continue;                                  // poza kadrem - nie rysuj
                }
                int tx = (int) Math.floor(wx), tz = (int) Math.floor(wz);
                if (!world.inBounds(tx, tz) || world.isWater(tx, tz)) {
                    continue;
                }
                float by = heightAt(wx, wz) + 0.7f + 0.45f * (float) Math.sin(bt * 0.8f + i * 1.5f);
                // glowa w strone lotu: pochodna meandru
                double dx = Math.cos(bt * 0.5f * sp + i * 1.7f) * 0.5, dz = -Math.sin(bt * 0.42f * sp + i * 2.3f) * 0.42;
                solid.butterfly(wx, by, wz, Math.atan2(dz, dx), bt * 4.5f * sp + i, i);
            }
        }

        // SWIETLIKI: cieple noce wiosny i lata - mrugajace ogniki dryfujace nad ziemia.
        // Bezstanowo: pozycja = hasz + powolny dryf Lissajous; blyskaja krotko, z przerwami.
        int ffSeason = (int) (sim.seasonPhase() * 4) % 4;
        float fireflyDim = nightAmt * (1f - rainAmt) * (1f - blizAmt)
                * ((ffSeason == 0 || ffSeason == 1) ? 1f : 0f);
        if (detail && fireflyDim > 0.15f) {                          // swietliki
            float ft = (System.currentTimeMillis() % 1000000L) / 1000f;
            int nFf = Math.max(30, (gw * gh) / 1400);
            for (int i = 0; i < nFf; i++) {
                float sp = 0.7f + hash01(i, 2.2f) * 0.8f;
                float wx = hash01(i, 6.1f) * gw
                        + (float) Math.sin(ft * 0.35f * sp + i * 2.1f) * 2.2f;
                float wz = hash01(i, 9.9f) * gh
                        + (float) Math.cos(ft * 0.28f * sp + i * 1.3f) * 2.2f;
                if (!inView(wx, wz, 2f)) {
                    continue;
                }
                int tx = (int) Math.floor(wx), tz = (int) Math.floor(wz);
                if (!world.inBounds(tx, tz) || world.isWater(tx, tz)) {
                    continue;
                }
                float blinkRaw = (float) Math.sin(ft * (0.9f + hash01(i, 4.8f) * 1.4f) + i * 0.7f);
                if (blinkRaw <= 0f) {
                    continue;                      // przerwy miedzy blyskami
                }
                float blink = blinkRaw * blinkRaw * blinkRaw;      // krotkie, ostre rozblyski
                float fy = heightAt(wx, wz) + 0.7f + 0.45f * (float) Math.sin(ft * 0.6f + i);
                solid.glow().mote(wx, fy, wz, 0.26f + 0.14f * blink, 0.62f, 1.0f, 0.35f, 0.9f * blink * fireflyDim);
            }
        }

        for (Building b : sim.getBuildings()) {
            if (!inView(b.x + 0.5f, b.y + 0.5f, 12f)) {
                continue;
            }
            float gy = heightAt(b.x + 0.5f, b.y + 0.5f);
            boolean ruined = b.progress >= 1.0;
            if (ruined) {
                for (float[] h : aliveHomes) {
                    if (Math.hypot(b.x + 0.5 - h[0], b.y + 0.5 - h[1]) < 40) {
                        ruined = false;
                        break;
                    }
                }
            }
            Tribe owner = ownerOf(b);
            if (owner != null && b.type == Building.Type.GRANARY) {
                solid.stores(owner.stock(pl.aevum.sim.Resource.FOOD) + owner.stock(pl.aevum.sim.Resource.FLOUR) + owner.stock(pl.aevum.sim.Resource.BREAD),
                        owner.stock(pl.aevum.sim.Resource.WOOD), owner.stock(pl.aevum.sim.Resource.STONE));
            }
            solid.building(b, owner == null ? -1 : owner.id, ruined, owner == null ? 0 : owner.livestock);
            // SLUP SWIATLA POMNIKA: cud swiata jasnieje zlota kolumna widoczna z daleka (dzien i noc).
            if (b.type == Building.Type.MONUMENT && b.progress >= 1.0 && !ruined) {
                float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
                float pulse = 0.75f + 0.25f * (float) Math.sin(bt * 1.6);
                solid.glow().shaft(b.x + 0.5f, gy + 0.4f, b.y + 0.5f, 1.5f * (0.9f + 0.1f * pulse), 11f, 0.3f,
                        1f, 0.86f, 0.42f, 0.55f * (0.5f + 0.5f * nightAmt));
                for (int k = 0; k < 9; k++) {                   // iskry wznoszace sie wzdluz slupa
                    float rise = ((bt * 0.14f + hash01(k, 3.7f)) % 1f);
                    float ang = hash01(k, 6.2f) * 6.283f + bt * 0.5f, rr = 0.9f - 0.5f * rise;
                    solid.glow().star(b.x + 0.5f + (float) Math.cos(ang) * rr, gy + 0.6f + rise * 8.5f, b.y + 0.5f + (float) Math.sin(ang) * rr,
                            0.30f, hash01(k, 1.9f), 1f, 0.90f, 0.55f, (float) Math.sin(Math.PI * rise));
                }
            }
            // NOCNE SWIATLA: cieple halo od ognisk, okien chat, piecow i kapliczek (ruiny nie swieca)
            if (nightAmt > 0.05f && b.progress >= 1.0 && !ruined) {
                float flick = animFrame == 1 ? 1.12f : (animFrame == 2 ? 0.92f : 1f);
                switch (b.type) {
                    case BONFIRE -> {
                        if (!b.unlit) {   // wygasle palenisko tonie w ciemnosci
                            moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                    3.4f * flick, 1.0f, 0.62f, 0.18f, 0.34f * nightAmt);
                        }
                    }
                    case HUT ->
                        moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                1.6f, 1.0f, 0.78f, 0.35f, 0.20f * nightAmt);
                    case BAKERY, FORGE ->
                        moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                2.1f * flick, 1.0f, 0.50f, 0.12f, 0.26f * nightAmt);
                    case MARKET ->
                        moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                2.5f, 1.0f, 0.80f, 0.50f, 0.22f * nightAmt); // Kolorowe, gwarne lampiony straganów
                    case SHRINE ->
                        moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                1.8f, 1.0f, 0.88f, 0.40f, 0.18f * nightAmt);
                    case TAVERN -> // Karczma mocno świeci w nocy na pomarańczowo (huczne imprezy)
                        moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.03f, b.y + 0.5f,
                                2.8f * flick, 1.0f, 0.70f, 0.30f, 0.28f * nightAmt);
                    default -> {
                    }
                }
            }
        }
        for (float[] g : sim.graves) {
            if (!inView(g[0], g[1], 1f)) {
                continue;
            }
            float gy = heightAt(g[0], g[1]);
            // DZIEN PAMIECI: nocna swieca u stop plyty, drzaca jak prawdziwy plomyk
            if (sim.remembranceUntil > sim.elapsed && nightAmt > 0.10f) {
                float ct = (System.currentTimeMillis() % 1000000L) / 1000f;
                float flick = 0.78f + 0.30f * (float) Math.sin(ct * 5.5 + g[0] * 3.1 + g[1]);
                moverShadows.addGlowDisc(g[0] + 0.18f, gy + 0.30f, g[1], 0.55f * flick,
                        1f, 0.82f, 0.42f, 0.34f * nightAmt);          // cieply krag swiatla
                moverShadows.addGlowDisc(g[0] + 0.18f, gy + 0.42f, g[1], 0.13f * flick,
                        1f, 0.95f, 0.68f, 0.85f * nightAmt);          // rdzen plomyka
            }
        }
        // DUSZYCZKI: bialy aniolek unosi sie znad ciala, kolyszac sie i gasnac wysoko w gorze
        for (float[] s : souls) {
            if (!inView(s[0], s[1], 3f)) {
                continue;
            }
            float rise = soulRise(s[2]);                      // przyspiesza ku niebu, bez sufitu
            float sway = (float) Math.sin(s[2] * 2.2) * 0.5f; // lagodne kolysanie w locie
            float gy = heightAt(s[0], s[1]);
            float sy2 = gy + 1.0f + rise;
            // BEZ wygaszania: dusza ma doleciec poza krawedz ekranu, nie rozplynac sie w polowie
            float shrink = 1f / (1f + s[2] * 0.06f);          // subtelne malenie = wrazenie oddalania
            solid.soul(s[0] + sway, sy2, s[1], 1.05f * shrink, s[2]);
        }
        // OGNISKA STRAZNICZE: noca ufortyfikowane osady plona ogniami warty na palisadzie.
        // Liczba i jasnosc rosna z fortLevel - twierdza czuwa, bezbronna osada trwa w ciemnosci.
        if (nightAmt > 0.15f) {
            float wt = (System.currentTimeMillis() % 1000000L) / 1000f;
            for (Tribe t : sim.getTribes()) {
                if (t.granary == null || sim.tribePopulation(t.id) == 0
                        || !inView((float) t.homeX, (float) t.homeY, 14f)) {
                    continue;
                }
                // ODBICIA NA WODZIE: nadwodna osada noca rzuca drzace zlote refleksy na okoliczna tafle
                float ox = (float) t.homeX, oz = (float) t.homeY;
                for (int r = 0; r < 10; r++) {
                    float rx = ox + (hash01(r, 4.8f) * 2f - 1f) * 8f;
                    float rz = oz + (hash01(r, 7.2f) * 2f - 1f) * 8f;
                    int wtx = (int) rx, wtz = (int) rz;
                    if (!world.inBounds(wtx, wtz) || !world.isWater(wtx, wtz)) {
                        continue;
                    }
                    float shimmer = 0.5f + 0.5f * (float) Math.sin(wt * 3.5 + r * 1.9);   // drzenie odbicia
                    moverShadows.addGlowDisc(rx, heightAt(rx, rz) + 0.05f, rz,
                            0.5f + 0.5f * hash01(r, 3.1f), 1f, 0.72f, 0.32f,
                            0.18f * shimmer * nightAmt);   // cieply zloty refleks na tafli
                }
            }
        }   // <- KONIEC bloku "if (nightAmt > 0.15f)"

        // METEOR: spadajaca kula ognista i eksplozja - widoczny O KAZDEJ PORZE DOBY
        for (Meteor m : meteors) {
            solid.star(m.x, m.z, m.r, m.age < METEOR_FALL ? 0.25f * m.age / METEOR_FALL
                    : 0.25f + 0.75f * (m.age - METEOR_FALL) / METEOR_BLAST);   // do 0.25 spada, potem wybuch
        }
        for (Npc n : sim.getNpcs()) {
            if (n.dead || !inView((float) n.x, (float) n.y, 2f)) {
                continue;
            }
            float gy = heightAt((float) n.x, (float) n.y);
            if (n.sick) {
                movers.add(sprites.sickMarker(), (float) n.x, gy + 1.9f, (float) n.y, 0.8f, false);
            }
        }
        for (float[] fe : festivals) {
            if (!inView(fe[0], fe[1], 6f)) {
                continue;
            }
            float ft = fe[2];
            float fg = heightAt(fe[0], fe[1]);
            float pulse = 0.6f + 0.4f * (float) Math.sin(ft * 4.0);
            solid.lamp(fe[0], fg + 1.5f, fe[1], 7f, 0.45f * pulse * Math.min(1f, 6f - ft));
            for (int k = 0; k < 40; k++) {                     // konfetti i iskry nad placem
                float ang = hash01(k, 3.3f) * 6.283f, rr = 0.4f + hash01(k, 6.7f) * 3.0f;
                float rise = ((ft * 0.45f + hash01(k, 8.1f)) % 1f);
                float sx = fe[0] + (float) Math.cos(ang) * rr, sz = fe[1] + (float) Math.sin(ang) * rr;
                float[] c = FW_COLORS[k % FW_COLORS.length];
                solid.glow().star(sx, fg + 0.5f + (float) Math.sin(Math.PI * rise) * 4.2f, sz, 0.30f, hash01(k, 1.2f),
                        c[0], c[1], c[2], (1f - rise) * Math.min(1f, 6f - ft));
            }
        }

        if (traderActive && inView(traderX, traderZ, 4f)) {
            solid.trader(traderX, traderZ);
        }
        if (sageActive && inView(sageX, sageZ, 2f)) {
            solid.sage(sageX, sageZ);
        }
        if (banditActive && inView(banditX, banditZ, 2f)) {
            solid.robber(banditX, banditZ);
        }
        if (caravanActive && inView(caravanX, caravanZ, 4f)) {
            solid.caravan(caravanX, caravanZ);
        }

        boolean beeSeason = sim.seasonalWarmth() > 0.30;   // zima: ule zamkniete
        for (Bee be : sim.getBees()) {
            if (!beeSeason || !inView((float) be.x, (float) be.y, 1f)) {
                continue;
            }
            float gy = heightAt((float) be.x, (float) be.y);
            solid.bee((float) be.x, gy + 0.45f, (float) be.y, be.heading);
        }

        boolean birdSeason = sim.seasonalWarmth() > 0.32;   // zima: stada odlecialy
        for (Bird bd : sim.getBirds()) {
            if (!birdSeason || !inView((float) bd.x, (float) bd.y, 4f)) {
                continue;
            }
            float gy = heightAt((float) bd.x, (float) bd.y);
            if (bd.perched) {
                solid.perched((float) bd.x, gy + 1.2f, (float) bd.y, bd.heading, 0.8f);
            } else {
                float own = (System.identityHashCode(bd) & 255) / 255f;
                solid.bird((float) bd.x, gy + 3.6f + own * 1.4f, (float) bd.y, bd.heading,
                        (System.currentTimeMillis() % 1000000L) / 1000f * (3.1f + own) + own * 20f, 0.9f);
            }
        }

        // ALARM ATAKU: czerwony pulsujacy dysk + wykrzyknik-iskra nad zaatakowana osada
        for (float[] al : alarms) {
            if (!inView(al[0], al[1], 6f)) {
                continue;
            }
            float at = al[2];
            float g2 = heightAt(al[0], al[1]);
            float pulse = (float) Math.abs(Math.sin(at * 9.0));       // szybkie miganie
            float fade = Math.max(0f, 1f - at / 2.5f);
            moverShadows.addGlowDisc(al[0], g2 + 0.05f, al[1], 1.6f * (0.7f + 0.5f * pulse),
                    1f, 0.15f, 0.12f, 0.5f * pulse * fade);
            solid.glow().star(al[0], g2 + 4.2f + pulse * 0.4f, al[1], 0.9f, 0.5f, 1f, 0.25f, 0.16f, fade);
        }

        // PIORUN: rozgaleziona blyskawica z rozblyskiem u stop
        if (boltLeft > 0f) {
            solid.bolt(boltX, boltZ, Math.min(1f, boltLeft / 0.6f));
        }
        if (flashLeft > 0f && farBolt) {
            solid.farBolt(farX, farZ, flashLeft / 0.45f);
        }

        // ROK OBFITOSCI: cieply zloty deszcz iskier-klosow nad kazda osada (swiatowe swieto)
        if (plentyGlowLeft > 0f) {
            float pt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float pf = Math.min(1f, plentyGlowLeft / 6f);
            for (Tribe t : sim.getTribes()) {
                if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                    continue;
                }
                float cx = (float) t.homeX, cz = (float) t.homeY, g0 = heightAt(cx, cz);
                for (int k = 0; k < 34; k++) {
                    float ang = hash01(k, 3.1f) * 6.283f;
                    float rr = hash01(k, 5.9f) * 6f;
                    float fall = ((pt * 0.5f + hash01(k, 7.3f)) % 1f);   // klosy opadaja z gory
                    float sx = cx + (float) Math.cos(ang) * rr;
                    float sz = cz + (float) Math.sin(ang) * rr;
                        solid.glow().star(sx, g0 + 5f - fall * 5f, sz, 0.42f, hash01(k, 2.2f), 1f, 0.82f, 0.30f, (float) Math.sin(Math.PI * fall) * pf);
                }
            }
        }

        // FORTYFIKACJA (moc Boga): szary pierscien walu obronnego + wznoszace sie iskry-kamienie
        if (fortifyLeft > 0f) {
            float ft = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, fortifyLeft / 3f);
            float cx = fortifyX, cz = fortifyZ;
            float rad = fortifyR;
            int seg = Math.round(rad * 10f);
            for (int i = 0; i < seg; i++) {
                double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
                groundLine(cx + (float) Math.cos(a0) * rad, cz + (float) Math.sin(a0) * rad,
                        cx + (float) Math.cos(a1) * rad, cz + (float) Math.sin(a1) * rad,
                        0.30f, 0.62f, 0.60f, 0.55f, false, 0.16f);
            }
            int sparks = Math.round(rad * 7f);
            for (int i = 0; i < sparks; i++) {
                double ang = i / (double) sparks * Math.PI * 2;
                float rise = ((ft * 0.8f + hash01(i, 4.6f)) % 1f);
                float sx = cx + (float) Math.cos(ang) * rad;
                float sz = cz + (float) Math.sin(ang) * rad;
                float sy = heightAt(sx, sz) + 0.3f + rise * 2.5f;
                solid.wisp(sx, sy, sz, 0.55f + 0.5f * rise, hash01(i, 2.8f), rise, 0.62f, 0.6f * (1f - rise) * intensity);
            }
        }

        // PODSWIETLENIE BUDYNKU (klik w skrot budowli w Lupie): zloty pierscien + slup swiatla
        if (highlightLeft > 0f) {
            float ht = (System.currentTimeMillis() % 1000000L) / 1000f;
            float cx = highlightX + 0.5f, cz = highlightZ + 0.5f;
            float g0 = heightAt(cx, cz);
            float pulse = 0.6f + 0.4f * (float) Math.sin(ht * 5.0);
            int seg = 28;
            for (int i = 0; i < seg; i++) {                     // pulsujacy zloty pierscien na ziemi
                double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
                float rad = 1.6f * pulse;
                groundLine(cx + (float) Math.cos(a0) * rad, cz + (float) Math.sin(a0) * rad,
                        cx + (float) Math.cos(a1) * rad, cz + (float) Math.sin(a1) * rad,
                        0.18f, 1f, 0.85f, 0.2f, false, 0.14f);
            }
            solid.glow().shaft(cx, g0 + 0.5f, cz, 1.7f, 8f, 0.7f, 1f, 0.88f, 0.40f, 0.85f * Math.min(1f, highlightLeft / 5f));
        }

        // ROZKWIT: zielone iskry zyznosci opadaja jak listki nad odnowionym terenem
        if (bloomLeft > 0f) {
            float lt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, bloomLeft / 3f);
            float bloomY = heightAt(bloomX, bloomZ);
            waves(bloomX, bloomY, bloomZ, bloomR, lt, 0.45f, 1f, 0.40f, 0.60f * intensity);
            solid.glow().shaft(bloomX, bloomY, bloomZ, bloomR * 1.1f, 9f, 0.8f, 0.55f, 1f, 0.42f, 0.45f * intensity);
            int motes = Math.min(300, (int) (bloomR * bloomR * 2.5f));   // sufit: duzy pedzel nie topi FPS
            for (int i = 0; i < motes; i++) {
                float ang = hash01(i, 3.1f) * 6.283f;
                float rr = hash01(i, 6.4f) * bloomR;
                float mx = bloomX + (float) Math.cos(ang) * rr;
                float mz = bloomZ + (float) Math.sin(ang) * rr;
                float fall = ((lt * 0.5f + hash01(i, 8.2f)) % 1f);        // opadanie 1..0
                float my = heightAt(mx, mz) + 0.3f + (1f - fall) * 4.5f;
                float sway = (float) Math.sin(lt * 2.0 + i) * 0.4f;       // listki wiruja opadajac
                if (i % 3 != 0) {
                    solid.leaf(mx + sway, my, mz, lt * (1.5f + hash01(i, 3.3f)) + i, 4 + i % 4);   // mlode liscie i platki
                } else {
                    solid.glow().star(mx + sway, my, mz, 0.66f, hash01(i, 4.9f), 0.62f, 1f, 0.42f, intensity * (float) Math.sin(Math.PI * fall));
                }
            }
        }

        // PLAGA: Toksyczne, zielonkawe opary snujace sie nad ziemia
        if (plagueLeft > 0f) {
            float pt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, plagueLeft / 4.5f);
            waves(plagueX, heightAt(plagueX, plagueZ), plagueZ, plagueR, pt, 0.42f, 0.72f, 0.10f, 0.40f * intensity);
            int clouds = Math.min(190, (int) (plagueR * plagueR * 2.4f));
            for (int i = 0; i < clouds; i++) {
                float ang = hash01(i, 2.7f) * 6.283f;
                float rr = hash01(i, 5.4f) * plagueR;
                float px = plagueX + (float) Math.cos(ang) * rr;
                float pz = plagueZ + (float) Math.sin(ang) * rr;
                float rise = ((pt * 0.35f + hash01(i, 8.1f)) % 1f);
                float py = heightAt(px, pz) + 0.1f + rise * 3.0f;
                float sway = (float) Math.sin(pt * 1.5f + i) * 0.6f;
                solid.glow().vapour(px + sway, py + 0.3f, pz, 1.5f + rise * 1.1f, hash01(i, 3.8f),
                        0.27f, 0.42f, 0.09f, 0.66f * (float) Math.sin(Math.PI * Math.min(1f, rise + 0.12f)) * intensity);
            }
        }

        // BLOGOSLAWIENSTWO: slup cieplego swiatla + wznoszace sie iskry laski nad osada
        if (blessLeft > 0f) {
            float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, blessLeft / 4f);
            float bgy = heightAt(blessX, blessZ);
            solid.glow().shaft(blessX, bgy, blessZ, blessR * 0.95f, 15f, 0.4f, 1f, 0.88f, 0.52f, 1f * intensity);
            for (int i = 0; i < 5; i++) {   // wiazka promieni, ktore powoli wedruja po osadzie
                double ang = i * 1.2566 + bt * 0.22;
                float bx = blessX + (float) Math.cos(ang) * blessR * 0.55f, bz = blessZ + (float) Math.sin(ang) * blessR * 0.55f;
                solid.glow().shaft(bx, heightAt(bx, bz), bz, blessR * 0.30f, 13f, 0.13f + 0.17f * i, 1f, 0.90f, 0.60f,
                        (0.62f + 0.30f * (float) Math.sin(bt * 1.7 + i * 2.1)) * intensity);
            }
            waves(blessX, bgy, blessZ, blessR, bt, 1f, 0.84f, 0.44f, 0.75f * intensity);
            solid.lamp(blessX, bgy + 2.5f, blessZ, Math.min(15f, blessR + 5f), 0.90f * intensity);
            int sparks = Math.min(200, (int) (blessR * blessR));
            for (int i = 0; i < sparks; i++) {   // iskry laski wznosza sie i migocza
                float ang = hash01(i, 3.7f) * 6.283f;
                float rr = hash01(i, 6.2f) * blessR;
                float sx = blessX + (float) Math.cos(ang) * rr;
                float sz = blessZ + (float) Math.sin(ang) * rr;
                float rise = ((bt * 0.6f + hash01(i, 8.3f)) % 1f);
                float sy = heightAt(sx, sz) + 0.3f + rise * 5.5f;
                solid.glow().star(sx, sy, sz, 0.48f, hash01(i, 2.9f), 1f, 0.92f, 0.60f, intensity * (float) Math.sin(Math.PI * rise));
            }
        }

        // POZAR (pedzel Boga): plomienie i dym w promieniu, gasnace przez ~3.5 s
        if (fireLeft > 0f) {
            solid.blaze(fireX, fireZ, fireR, Math.min(1f, fireLeft / 2.2f));
        }

        // ZALOBA: powolne slupy dymu i opadajacy zarzacy popiol nad upadla osada
        if (mournLeft > 0f) {
            solid.mourning(mournX, mournZ, Math.min(1f, mournLeft / 5f));
        }

        // fajerwerki: rakieta w gore, potem kula iskier opadajacych grawitacyjnie + blysk luny na ziemi
        for (float[] f : fireworks) {
            float t = f[2] / FW_LIFE;
            float groundY = heightAt(f[0], f[1]);
            float apexY = groundY + 8.5f;
            float[] c = FW_COLORS[(int) f[3] % FW_COLORS.length];
            if (t < FW_LAUNCH) {
                float k = t / FW_LAUNCH;
                for (int q = 0; q < 6; q++) {                  // rakieta z ogonem iskier
                    solid.glow().mote(f[0], groundY + 1.5f + Math.max(0f, k - q * 0.07f) * 7f, f[1], 0.34f - 0.04f * q, 1f, 0.82f, 0.50f, 1f - q * 0.15f);
                }
            } else {
                float tb = (t - FW_LAUNCH) / (1f - FW_LAUNCH), out = 1f - (1f - tb) * (1f - tb), left = 1f - tb;
                solid.glow().mote(f[0], apexY, f[1], 3.4f * (1f - tb * 0.5f), c[0], c[1], c[2], 0.75f * left * left * left);
                for (int k = 0; k < 44; k++) {                 // kula iskier, kazda ciagnie slad
                    double e = Math.asin(2.0 * (k + 0.5) / 44.0 - 1.0), a = k * 2.39996 + f[4];
                    for (int q = 0; q < 3; q++) {
                        float back = Math.max(0f, out - q * 0.055f), r = back * 3.6f;
                        solid.glow().star(f[0] + (float) (Math.cos(a) * Math.cos(e)) * r, apexY + (float) Math.sin(e) * r - 2.6f * tb * tb,
                                f[1] + (float) (Math.sin(a) * Math.cos(e)) * r, (0.85f - 0.20f * q) * (0.40f + 0.60f * left), k * 0.13f + q * 0.3f,
                                c[0], c[1], c[2], left * (1f - 0.3f * q));
                    }
                }
                solid.lamp(f[0], groundY + 3f, f[1], 13f, 0.75f * left * left);   // blask na dachach
            }
        }

        // skaczace ryby: parabola nad woda + plusk (rozszerzajacy sie jasny krag) przy wejsciu i wyjsciu
        for (float[] j : fishJumps) {
            if (sky.ice > 0.35f || !inView(j[0], j[1], 2f)) {   // pod lodem ryby nie skacza
                continue;
            }
            float t = j[2] / FISH_JUMP_LIFE;
            float baseY = heightAt(j[0], j[1]) + 0.02f;
            float arc = (float) Math.sin(Math.PI * t) * 1.3f;
            // dziob idzie za lukiem: w gore przy wyjsciu, w dol przy wpadaniu
            solid.fish(j[0] + j[3] * (t - 0.5f) * 0.7f, baseY + 0.02f + arc * 0.75f, j[1] - j[3] * (t - 0.5f) * 0.7f,
                    j[3] > 0 ? -Math.PI / 4 : 3 * Math.PI / 4, 1.15f * (float) Math.cos(Math.PI * t));
            if (t < 0.18f || t > 0.80f) {
                int when = t < 0.18f ? 1 : 2;
                if (j[4] != when) {
                    j[4] = when;
                    solid.ripples().splash(j[0], j[1], when == 1 ? 0.45f : 0.75f);
                }
            }
        }

        for (Tribe t : sim.getTribes()) {
            // PALISADA: pierscien fortyfikacji ZA ogniskami wartowniczymi (mury osadzone w progresji 1-5)
            if (t.fortLevel > 0 && t.granary != null) {
                float cx = t.granary.x + 0.5f, cz = t.granary.y + 0.5f;
                float ring = wallRadius(t);
                if (inView(cx, cz, ring + 3f)) {
                    solid.palisade(cx, cz, ring, t.fortLevel, Math.atan2(inlandSignZ(t), inlandSignX(t)), sim.getBuildings(), world);
                }
            }
            if (t.leader != null && !t.leader.dead
                    && inView((float) t.leader.x, (float) t.leader.y, 2f)) {
                float lx = (float) t.leader.x, lz = (float) t.leader.y;
                solid.crown(lx, heightAt(lx, lz) + 1.85f, lz);
                if (t.threatened) {   // RALLY: zlota luna wokol dowodcy w godzinie proby
                    float rt = (System.currentTimeMillis() % 1000000L) / 1000f;
                    float pulse = 0.75f + 0.25f * (float) Math.sin(rt * 3.2);
                    moverShadows.addGlowDisc(lx, heightAt(lx, lz) + 0.04f, lz,
                            1.9f * pulse, 1f, 0.86f, 0.35f, 0.26f * pulse);
                }
            }
            if (t.granary == null || sim.tribePopulation(t.id) == 0
                    || !inView(t.granary.x + 0.5f, t.granary.y + 0.5f, 4f)) {
                continue;   // sztandar, ognie i palisada tylko nad ZYWA osada
            }
            float gx = t.granary.x + 0.5f, gz = t.granary.y + 0.5f;
            solid.banner(gx + 2.1f, gz - 1.9f, t.id);
        }

        // TORNADO: Gęsta, wirująca kolumna zniszczenia z latającym gruzem
        if (sim.tornadoActive) {
            solid.whirlwind(sim.tornadoX, sim.tornadoZ);
        }

        // MODLITWA: blady slup swiatla wznosi sie znad osady, jasniejszy im goretsza prosba;
        // gasnie, gdy nadzieja wygasa - gracz widzi, ze czas ucieka
        for (Prayer p : sim.prayers) {
            if (!inView((float) p.x, (float) p.y, 6f)) {
                continue;
            }
            float urgency = 1f - (float) (p.left / 100.0);          // im blizej konca, tym mocniej
            float pt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float pulse = 0.6f + 0.4f * (float) Math.sin(pt * (1.5 + 2.5 * urgency));
            float g0 = heightAt((float) p.x, (float) p.y);
            solid.glow().shaft((float) p.x, g0 + 0.5f, (float) p.y, 1.8f * (0.85f + 0.15f * pulse), 11f, (float) p.x * 0.1f,
                    1f, 0.94f, 0.72f, 0.60f * (0.55f + 0.45f * pulse) * (float) p.fervour);
        }

        movers.apply(entityGeom);
        moverShadows.apply(entityShadowGeom);

        buildDiplomacyLines();
        if (showDiploLines) {
            buildWarPaths();
        }
        drawMoraleRings();
        drawBrushPreview();

        overlay.apply(overlayGeom);
        solid.end();
        if (hearing != null) {
            hearing.update(Math.min(tpf, 0.1f), sim, world, solid, sky, (float) app.getCamera().getWidth() / app.getCamera().getHeight(), sky.lived == 0f);
        }
    }

    /** Pora dnia, roku i pogoda tak, jak je widac. */
    private void fillSky(float tpf) {
        SimulationAppState s = app.getStateManager().getState(SimulationAppState.class);
        sky.night = nightAmt;
        sky.snow = snowAmt();
        sky.rain = rainAmt;
        sky.blizzard = blizAmt;
        sky.drought = droughtAmt;
        sky.ice = Math.max((float) sim.iceAmount(), blizAmt * 0.5f);
        sky.day = (float) Math.max(0.0, Math.min(1.0, (sim.timeOfDay() - 0.25) * 2.0));
        sky.hour = (float) sim.timeOfDay();
        sky.year = (float) (sim.seasonPhase() * 4.0) % 4f;
        sky.view = viewSize;
        sky.x = focus.x;
        sky.z = focus.z;
        sky.seconds = Math.min(tpf, 0.1f);
        sky.lived = s != null && s.paused ? 0f : sky.seconds;
        sky.rate = s == null ? 1f : Math.max(1, s.timeScale);
        solid.aspect((float) app.getCamera().getWidth() / app.getCamera().getHeight());
    }

    public float[] shown(Npc n) {
        return solid == null ? new float[]{(float) n.x, (float) n.y} : solid.shown(n);
    }

    /** Ozdoba pod kursorem, o ktorej symulacja nie wie (pies, lawa, strach na wroble), albo null. */
    public String decor(float x, float z) {
        return solid == null ? null : solid.what(x, z);
    }

    /** Dozynki w osadzie: kto akurat nie ma zajecia, ten tanczy. */
    public void feast(int tribeId) {
        for (Tribe t : sim.getTribes()) {
            if (t.id == tribeId && solid != null) {
                solid.feast((float) t.homeX, (float) t.homeY);
            }
        }
    }

    /** Gdzie na ekranie stoi zwierze: {x, z}. W symulacji wciaz krazy, w obrazie przystaje. */
    public float[] shown(Animal a) {
        return solid == null ? new float[]{(float) a.x, (float) a.y} : solid.shown(a);
    }

    /**
     * Wszystko, co jest bryla: pora dnia i pogoda, potem to, co rosnie, stoi i
     * chodzi. Budynki, wedrowcy i sztandary dochodza w refreshEntities.
     */
    private void beginSolid(float tpf) {
        fillSky(tpf);
        solid.begin(sky);
        solid.trees(sim.getTrees());
        solid.flora(sim.getFlora());
        solid.nodes(sim.getNodes());
        solid.crops(sim.getCrops());
        solid.graves(sim.graves);
        solid.animals(sim.getAnimals(), sim.getNpcs());
        List<Tribe> homes = new ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                homes.add(t);
            }
        }
        solid.people(sim.getNpcs(), homes, sim.getBuildings(), sim.graves, (float) sim.elapsed);
        solid.work(sim.getNpcs(), sim.getBuildings(), sim.getCrops());
        solid.burning(sim.burning);
        List<Tribe> living = new ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                continue;   // martwe osady bez uliczek i bez warty
            }
            living.add(t);
            int fort = Math.max(0, Math.min(5, t.fortLevel));
            for (int i = 0; i < (fort > 0 ? 2 + fort : 0); i++) {   // 3-7 pochodni warty wg poziomu obrony
                double a = (i / (double) (2 + fort)) * Math.PI * 2 + 0.3;
                float x = (float) (t.homeX + Math.cos(a) * 4.1), z = (float) (t.homeY + Math.sin(a) * 4.1);
                if (inView(x, z, 2f)) {
                    solid.torch(x, z, hash01(i, 2.7f));
                }
            }
        }
        solid.paths(sim.getBuildings(), living, sky.seconds);
        solid.scenery(living, sim.getBuildings());
    }

    /** Osada, do ktorej nalezy budynek: najblizszy srodek, nie dalej niz 30 kafli. */
    private Tribe ownerOf(Building b) {
        Tribe home = null;
        double least = 30;
        for (Tribe t : sim.getTribes()) {
            double d = Math.hypot(b.x - t.homeX, b.y - t.homeY);
            if (d < least) {
                least = d;
                home = t;
            }
        }
        return home;
    }

    /**
     * Pierscien kondycji osady: barwa wg morale (zielony kwitnie -> czerwony
     * kryzys). Widoczny tylko przy zblizeniu, jak etykiety nazw - rzut oka po
     * mapie zdradza zagrozone osady.
     */
    private void drawMoraleRings() {
        if (viewSize >= NAME_LABEL_MAX_VIEW) {
            return;
        }
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0
                    || !inView((float) t.homeX, (float) t.homeY, 6f)) {
                continue;
            }
            float m = (float) Math.max(0, Math.min(1, t.morale));
            float r = m < 0.5f ? 1f : (1f - m) * 2f;              // <0.5 czerwony, 0.5..1 zolty->zielony
            float g = m < 0.5f ? m * 2f : 1f;
            float cx = (float) t.homeX, cz = (float) t.homeY;
            float rad = 3.2f;
            int seg = 32;
            for (int i = 0; i < seg; i++) {
                double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
                groundLine(cx + (float) Math.cos(a0) * rad, cz + (float) Math.sin(a0) * rad,
                        cx + (float) Math.cos(a1) * rad, cz + (float) Math.sin(a1) * rad,
                        0.11f, 0.25f + r * 0.6f, 0.20f + g * 0.55f, 0.16f, false, 0.12f);   // stonowane: informuje, nie dominuje
            }
        }
    }

    /**
     * Obrys pedzla: okrag (gumka/celownik) albo kwadrat wyrownany do kafli
     * (teren).
     */
    private void drawBrushPreview() {
        if (brushPreview <= 0f) {
            return;
        }
        Vector3f p = pickGround(app.getInputManager().getCursorPosition());
        if (p == null) {
            return;
        }
        float r = 1f, g = 0.95f, b = 0.55f, w = 0.12f, yo = 0.14f;
        if (brushSquare) {
            int cx = (int) Math.floor(p.x), cz = (int) Math.floor(p.z);
            int rad = (int) brushPreview;
            float x0 = cx - rad, x1 = cx + rad + 1, z0 = cz - rad, z1 = cz + rad + 1;
            groundLine(x0, z0, x1, z0, w, r, g, b, false, yo);
            groundLine(x1, z0, x1, z1, w, r, g, b, false, yo);
            groundLine(x1, z1, x0, z1, w, r, g, b, false, yo);
            groundLine(x0, z1, x0, z0, w, r, g, b, false, yo);
        } else {
            int seg = 28;
            for (int i = 0; i < seg; i++) {
                double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
                groundLine(p.x + (float) Math.cos(a0) * brushPreview, p.z + (float) Math.sin(a0) * brushPreview,
                        p.x + (float) Math.cos(a1) * brushPreview, p.z + (float) Math.sin(a1) * brushPreview,
                        w, r, g, b, false, yo);
            }
        }
    }

    private void buildDiplomacyLines() {
        if (!showDiploLines) {
            return;
        }
        List<Tribe> ts = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                ts.add(t);   // wrogosc z duchami nie istnieje
            }
        }
        for (int i = 0; i < ts.size(); i++) {
            for (int j = i + 1; j < ts.size(); j++) {
                Tribe a = ts.get(i), b = ts.get(j);
                boolean hostile = sim.areHostile(a.id, b.id), allied = sim.areAllied(a.id, b.id);
                if (!hostile && !allied) {
                    continue;
                }
                float lo = Math.min((float) a.homeX, (float) b.homeX);
                float hi = Math.max((float) a.homeX, (float) b.homeX);
                float lz = Math.min((float) a.homeY, (float) b.homeY);
                float hz = Math.max((float) a.homeY, (float) b.homeY);
                if (hi < viewMinX || lo > viewMaxX || hz < viewMinZ || lz > viewMaxZ) {
                    continue;   // cala linia poza kadrem
                }
                // delikatniej: cienszy pas i przygaszone barwy - linie maja informowac, nie dominowac
                float r = hostile ? 0.62f : 0.28f, g = hostile ? 0.24f : 0.56f, bl = hostile ? 0.24f : 0.34f;
                groundLine((float) a.homeX, (float) a.homeY, (float) b.homeX, (float) b.homeY,
                        hostile ? 0.17f : 0.13f, r, g, bl, true, 0.14f);
            }
        }
    }

    private void groundLine(float x0, float z0, float x1, float z1, float w, float r, float g, float b, boolean dashed, float yOff) {
        float dist = (float) Math.hypot(x1 - x0, z1 - z0);
        int seg = Math.max(2, Math.min(400, (int) (dist * (dashed ? 1.3f : 0.7f))));   // dosc gesto, by lezec na zboczu
        for (int i = 0; i < seg; i++) {
            if (dashed && (i % 2 == 1)) {
                continue;
            }
            float t0 = i / (float) seg, t1 = (i + 1) / (float) seg;
            float ax = x0 + (x1 - x0) * t0, az = z0 + (z1 - z0) * t0;
            float bx = x0 + (x1 - x0) * t1, bz = z0 + (z1 - z0) * t1;
            overlay.addGroundQuad(ax, heightAt(ax, az) + yOff, az, bx, heightAt(bx, bz) + yOff, bz, w, r, g, b, dashed ? 0.62f : 1f);
        }
    }

    /**
     * Warstwa post-processingu: bloom (swiecenie ogni/slonca), mgla glebi.
     * Tanio, duzy efekt.
     */
    private void setupPostFx() {
        fpp = new FilterPostProcessor(app.getAssetManager());
        int samples = app.getContext().getSettings().getSamples();
        if (samples > 0) {
            fpp.setNumSamples(samples);
        }

        bloom = new BloomFilter(BloomFilter.GlowMode.Scene);
        bloom.setBloomIntensity(0.75f);      // subtelny blask, nie zamgla obiektow
        bloom.setExposurePower(3.5f);        // ostrzejszy prog - jasne piksele bloomuja mocno, srednie wcale
        bloom.setExposureCutOff(0.82f);      // tylko NAJJASNIEJSZE piksele swieca (ognie, slonce, Pomnik)
        bloom.setBlurScale(1.0f);            // mniej rozmycia - obiekty pozostaja czytelne
        bloom.setDownSamplingFactor(2f);
        fpp.addFilter(bloom);

        fog = new FogFilter();
        fog.setFogColor(new ColorRGBA(0.72f, 0.78f, 0.85f, 1f));   // barwiona co klatke wg pory/pogody
        fog.setFogDistance(320f);            // glebia tylko w dali; bliskie obiekty ostre
        fog.setFogDensity(0.6f);
        fpp.addFilter(fog);
    }

    /**
     * Wlacz/wylacz oprawe post-fx (porownanie przed/po, wydajnosc na slabszym
     * sprzecie).
     */
    public void toggleFx() {
        fxEnabled = !fxEnabled;
        if (fpp == null) {
            return;
        }
        if (fxEnabled && !fppAttached) {
            app.getViewPort().addProcessor(fpp);
            fppAttached = true;
        } else if (!fxEnabled && fppAttached) {
            app.getViewPort().removeProcessor(fpp);
            fppAttached = false;
        }
    }

    public boolean isFxEnabled() {
        return fxEnabled;
    }

    @Override
    protected void cleanup(Application app) {
        if (fpp != null && fppAttached) {
            app.getViewPort().removeProcessor(fpp);
            fppAttached = false;
        }
        solid.stop();
        entityGeom.removeFromParent();
        overlayGeom.removeFromParent();
        entityShadowGeom.removeFromParent();
        if (mmNode != null) {
            mmNode.removeFromParent();
        }
        clearNameLabels();
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }

    /**
     * Scala sylwetki w jedna siatke (sprite billboard, plaski cien lub plaski
     * pas na gruncie).
     */
    private static final class Merger {

        private static final int DISC_SEG = 10;
        private float[] pos = new float[4096];
        private float[] col = new float[8192];
        private int[] idx = new int[6144];
        private int vCount, iCount;
        private float rx, ry, rz, ux, uy, uz, nx, ny, nz;

        void begin(Vector3f right, Vector3f up, Vector3f normal) {
            reset();
            rx = right.x;
            ry = right.y;
            rz = right.z;
            ux = up.x;
            uy = up.y;
            uz = up.z;
            nx = normal.x;
            ny = normal.y;
            nz = normal.z;
        }

        void reset() {
            vCount = 0;
            iCount = 0;
        }

        private int putV(float x, float y, float z, float r, float g, float b, float a) {
            ensure(1, 0);
            int po = vCount * 3, co = vCount * 4;
            pos[po] = x;
            pos[po + 1] = y;
            pos[po + 2] = z;
            col[co] = r;
            col[co + 1] = g;
            col[co + 2] = b;
            col[co + 3] = a;
            return vCount++;
        }

        void add(Shape s, float wx, float wy, float wz, float scale, boolean mirror) {
            float sx = mirror ? -scale : scale, sy = scale;
            ensure(s.vcount, s.idx.length);
            int base = vCount;
            for (int i = 0; i < s.vcount; i++) {
                float lx = s.xyz[i * 3] * sx, ly = s.xyz[i * 3 + 1] * sy, lz = s.xyz[i * 3 + 2];
                int so = i * 4;
                putV(wx + rx * lx + ux * ly + nx * lz, wy + ry * lx + uy * ly + ny * lz, wz + rz * lx + uz * ly + nz * lz,
                        s.rgba[so], s.rgba[so + 1], s.rgba[so + 2], s.rgba[so + 3]);
            }
            for (int k = 0; k < s.idx.length; k++) {
                idx[iCount++] = base + s.idx[k];
            }
        }

        /**
         * Barwna poswiata na gruncie: pelny kolor w srodku, zanik do zera na
         * obwodzie.
         */
        void addGlowDisc(float wx, float wy, float wz, float r, float cr, float cg, float cb, float alpha) {
            ensure(DISC_SEG + 2, DISC_SEG * 3);
            int center = putV(wx, wy, wz, cr, cg, cb, alpha);
            int prev = -1;
            for (int i = 0; i <= DISC_SEG; i++) {
                double ang = i / (double) DISC_SEG * Math.PI * 2;
                int v = putV(wx + (float) Math.cos(ang) * r, wy, wz + (float) Math.sin(ang) * r, cr, cg, cb, 0f);
                if (prev >= 0) {
                    idx[iCount++] = center;
                    idx[iCount++] = prev;
                    idx[iCount++] = v;
                }
                prev = v;
            }
        }

        void addGroundDisc(float wx, float wy, float wz, float r, float alpha) {
            ensure(DISC_SEG + 2, DISC_SEG * 3);
            int center = putV(wx, wy, wz, 0, 0, 0, alpha);
            int prev = -1;
            for (int i = 0; i <= DISC_SEG; i++) {
                double ang = i / (double) DISC_SEG * Math.PI * 2;
                int v = putV(wx + (float) Math.cos(ang) * r, wy, wz + (float) Math.sin(ang) * r, 0, 0, 0, 0f);
                if (prev >= 0) {
                    idx[iCount++] = center;
                    idx[iCount++] = prev;
                    idx[iCount++] = v;
                }
                prev = v;
            }
        }

        void addGroundQuad(float x0, float y0, float z0, float x1, float y1, float z1, float w,
                float r, float g, float b, float a) {
            float dx = x1 - x0, dz = z1 - z0;
            float len = (float) Math.hypot(dx, dz);
            if (len < 1e-5f) {
                return;
            }
            // miekkie brzegi: pelna barwa w osi, nic na skraju
            float nx2 = -dz / len * w, nz2 = dx / len * w;
            ensure(6, 12);
            int m0 = putV(x0, y0, z0, r, g, b, a), m1 = putV(x1, y1, z1, r, g, b, a);
            for (int e = -1; e <= 1; e += 2) {
                int s0 = putV(x0 + nx2 * e, y0, z0 + nz2 * e, r, g, b, 0f), s1 = putV(x1 + nx2 * e, y1, z1 + nz2 * e, r, g, b, 0f);
                idx[iCount++] = m0;
                idx[iCount++] = m1;
                idx[iCount++] = s1;
                idx[iCount++] = m0;
                idx[iCount++] = s1;
                idx[iCount++] = s0;
            }
        }

        private void ensure(int addV, int addI) {
            if ((vCount + addV) * 3 > pos.length) {
                int nv = Math.max(pos.length * 2, (vCount + addV) * 3);
                pos = Arrays.copyOf(pos, nv);
                col = Arrays.copyOf(col, nv / 3 * 4);
            }
            if (iCount + addI > idx.length) {
                idx = Arrays.copyOf(idx, Math.max(idx.length * 2, iCount + addI));
            }
        }

        /**
         * Pisze WPROST do buforow istniejacej siatki - zero alokacji na klatce.
         * Poprzednia wersja tworzyla nowy Mesh i trzy kopie tablic przy kazdym
         * wywolaniu (5x na klatke) - to bylo glowne zrodlo zacinania od GC.
         */
        void apply(Geometry g) {
            Mesh m = g.getMesh();
            if (m == null) {
                m = new Mesh();
                g.setMesh(m);
            }
            // placeholder pustej siatki to 3 wierzcholki (9 floatow pozycji, 12 koloru)
            // - minimum MUSI je pomiescic, inaczej pusty kafel przepelnia bufor
            int vc = Math.max(4, vCount), ic = Math.max(6, iCount);
            VertexBuffer pb = m.getBuffer(VertexBuffer.Type.Position);
            VertexBuffer cb = m.getBuffer(VertexBuffer.Type.Color);
            VertexBuffer ib = m.getBuffer(VertexBuffer.Type.Index);
            FloatBuffer fp = pb == null ? null : (FloatBuffer) pb.getData();
            FloatBuffer fc = cb == null ? null : (FloatBuffer) cb.getData();
            java.nio.IntBuffer fi = ib == null ? null : (java.nio.IntBuffer) ib.getData();
            if (fp == null || fc == null || fi == null || fp.capacity() < vc * 3
                    || fc.capacity() < vc * 4 || fi.capacity() < ic) {
                fp = com.jme3.util.BufferUtils.createFloatBuffer(vc * 6);   // 2x zapas
                fc = com.jme3.util.BufferUtils.createFloatBuffer(vc * 8);
                fi = com.jme3.util.BufferUtils.createIntBuffer(ic * 2);
                m.setBuffer(VertexBuffer.Type.Position, 3, fp);
                m.setBuffer(VertexBuffer.Type.Color, 4, fc);
                m.setBuffer(VertexBuffer.Type.Index, 3, fi);
                m.setStreamed();
                pb = m.getBuffer(VertexBuffer.Type.Position);
                cb = m.getBuffer(VertexBuffer.Type.Color);
                ib = m.getBuffer(VertexBuffer.Type.Index);
            }
            fp.clear();
            fc.clear();
            fi.clear();
            if (vCount > 0) {
                fp.put(pos, 0, vCount * 3);
                fc.put(col, 0, vCount * 4);
                fi.put(idx, 0, iCount);
            } else {
                fp.put(ZERO12, 0, 9);
                fc.put(ZERO12, 0, 12);
                fi.put(0).put(1).put(2);
            }
            fp.flip();
            fc.flip();
            fi.flip();
            pb.updateData(fp);
            cb.updateData(fc);
            ib.updateData(fi);
            m.updateCounts();
            m.updateBound();
        }
    }

    /** Cienie i odbicia wedlug ustawienia Quality. */
    public void applyQuality() {
        if (solid != null) {
            solid.passes();
        }
    }

    /**
     * Meteor leci w dany punkt. Skutek (strike) wykonuje sie dopiero w chwili
     * uderzenia, nie przy kliknieciu.
     */
    public void meteorAt(float x, float z, float radius, Runnable strike) {
        meteors.add(new Meteor(Math.max(0, Math.min(gw, x)), Math.max(0, Math.min(gh, z)), radius, strike));
    }

    /**
     * Czy punkt jest w kadrze (z marginesem)? Test w OSIACH EKRANU rzutu
     * izometrycznego: pozioma osi ekranu ~ (x - z), pionowa ~ (x + z).
     * Prostokat w swiecie bylby zly - kadr izo to romb, wiec rogi ekranu
     * wypadalyby poza test i byty znikalyby na brzegach.
     */
    private boolean inView(float x, float z, float margin) {
        return x >= viewMinX - margin && x <= viewMaxX + margin
                && z >= viewMinZ - margin && z <= viewMaxZ + margin
                // kadr to romb na mapie: bez tego rysowalibysmy dwa razy tyle, ile widac
                && z - x >= viewMinS - margin * 1.5f && z - x <= viewMaxS + margin * 1.5f
                && x + z >= viewMinD - margin * 1.5f && x + z <= viewMaxD + margin * 1.5f;
    }

    /**
     * Wyznacza prostokat swiata widoczny w kadrze: promienie przez 4 rogi
     * ekranu przeciete z plaszczyznami y=0, y=MAX_RELIEF i y=25 (wysokie
     * sprite'y: ptaki, slup Pomnika). Dokladne dla dowolnego kata kamery i
     * zoomu - liczone raz na klatke.
     */
    private float viewMinS, viewMaxS, viewMinD, viewMaxD;   // te same granice w osiach ekranu

    private void computeViewBounds() {
        com.jme3.renderer.Camera cam = app.getCamera();
        float w = cam.getWidth(), h = cam.getHeight();
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
        viewMinS = viewMinD = Float.MAX_VALUE;
        viewMaxS = viewMaxD = -Float.MAX_VALUE;
        float[][] corners = {{0, 0}, {w, 0}, {0, h}, {w, h}};
        float[] planes = {0f, MAX_RELIEF, 25f};
        for (float[] c : corners) {
            Vector3f near = cam.getWorldCoordinates(new com.jme3.math.Vector2f(c[0], c[1]), 0f);
            Vector3f far = cam.getWorldCoordinates(new com.jme3.math.Vector2f(c[0], c[1]), 1f);
            Vector3f dir = far.subtract(near);
            if (Math.abs(dir.y) < 1e-6f) {
                continue;
            }
            for (float py : planes) {
                float t = (py - near.y) / dir.y;
                float px = near.x + dir.x * t;
                float pz = near.z + dir.z * t;
                minX = Math.min(minX, px);
                maxX = Math.max(maxX, px);
                minZ = Math.min(minZ, pz);
                maxZ = Math.max(maxZ, pz);
                viewMinS = Math.min(viewMinS, pz - px);     // w poprzek ekranu
                viewMaxS = Math.max(viewMaxS, pz - px);
                viewMinD = Math.min(viewMinD, px + pz);     // w glab ekranu
                viewMaxD = Math.max(viewMaxD, px + pz);
            }
        }
        viewMinX = minX;
        viewMaxX = maxX;
        viewMinZ = minZ;
        viewMaxZ = maxZ;
    }

    private float inlandSignX(Tribe t) {
        return (float) Math.cos(hash01(t.id, 7.3f) * Math.PI * 2);   // stala per osada
    }

    private float inlandSignZ(Tribe t) {
        return (float) Math.sin(hash01(t.id, 7.3f) * Math.PI * 2);
    }

    /**
     * Wysokosc duszy nad gruntem - przyspiesza ku gorze, bez sufitu.
     */
    private static float soulRise(float age) {
        return age * age * 1.6f + age * 2.2f;
    }

    /**
     * Ramka z czterech cienkich prostokatow (gora, dol, lewo, prawo).
     */
    private static Mesh mmFrameMesh(float x0, float y0, float x1, float y1, float t, ColorRGBA c) {
        float[][] rects = {
            {x0, y1 - t, x1, y1}, // gora
            {x0, y0, x1, y0 + t}, // dol
            {x0, y0 + t, x0 + t, y1 - t}, // lewo
            {x1 - t, y0 + t, x1, y1 - t} // prawo
        };
        float[] pos = new float[48];
        float[] col = new float[64];
        short[] idx = new short[24];
        for (int i = 0; i < 4; i++) {
            float ax = rects[i][0], ay = rects[i][1], bx = rects[i][2], by = rects[i][3];
            int p = i * 12, q = i * 16, n = i * 4;
            pos[p] = ax;
            pos[p + 1] = ay;
            pos[p + 2] = 0;
            pos[p + 3] = bx;
            pos[p + 4] = ay;
            pos[p + 5] = 0;
            pos[p + 6] = bx;
            pos[p + 7] = by;
            pos[p + 8] = 0;
            pos[p + 9] = ax;
            pos[p + 10] = by;
            pos[p + 11] = 0;
            for (int k = 0; k < 4; k++) {
                col[q + k * 4] = c.r;
                col[q + k * 4 + 1] = c.g;
                col[q + k * 4 + 2] = c.b;
                col[q + k * 4 + 3] = c.a;
            }
            idx[i * 6] = (short) n;
            idx[i * 6 + 1] = (short) (n + 1);
            idx[i * 6 + 2] = (short) (n + 2);
            idx[i * 6 + 3] = (short) n;
            idx[i * 6 + 4] = (short) (n + 2);
            idx[i * 6 + 5] = (short) (n + 3);
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        m.updateBound();
        return m;
    }

    /**
     * Ramka widocznego wycinka - ODWROTNOSC odwzorowania z minimapClick (tam:
     * focus.x = (MM_SIZE - lx) / MM_SIZE * gw, wiec X jest lustrzany).
     */
    private void updateMinimapView() {
        if (mmView == null || !mmVisible) {
            return;
        }
        float x0 = MM_SIZE - viewMaxX / gw * MM_SIZE;    // lustro X
        float x1 = MM_SIZE - viewMinX / gw * MM_SIZE;
        float y0 = viewMinZ / gh * MM_SIZE;
        float y1 = viewMaxZ / gh * MM_SIZE;
        x0 = Math.max(0, Math.min(MM_SIZE, x0));
        x1 = Math.max(0, Math.min(MM_SIZE, x1));
        y0 = Math.max(0, Math.min(MM_SIZE, y0));
        y1 = Math.max(0, Math.min(MM_SIZE, y1));
        if (x1 - x0 < 7f) {                              // przy pelnym zblizeniu ramka
            float cx = (x0 + x1) * 0.5f;                 // bylaby cienka jak wlos
            x0 = Math.max(0, cx - 3.5f);
            x1 = Math.min(MM_SIZE, cx + 3.5f);
        }
        if (y1 - y0 < 7f) {
            float cy = (y0 + y1) * 0.5f;
            y0 = Math.max(0, cy - 3.5f);
            y1 = Math.min(MM_SIZE, cy + 3.5f);
        }
        mmView.setMesh(mmFrameMesh(x0, y0, x1, y1, 1.6f,
                new ColorRGBA(1f, 0.94f, 0.45f, 1f)));   // ciepla zolc - widoczna na kazdym terenie
    }
}
