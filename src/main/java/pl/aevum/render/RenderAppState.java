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
import pl.aevum.sim.Animal;
import pl.aevum.sim.Bee;
import pl.aevum.sim.Bird;
import pl.aevum.sim.Building;
import pl.aevum.sim.Crop;
import pl.aevum.sim.Flora;
import pl.aevum.sim.ResourceNode;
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
    private static final float SHADOW_ALPHA = 0.30f;
    private static final float GRASS_INTERVAL = 0.15f;   // pasmo na przebieg (4 pasma = dawne 0.6 s)
    private static final int CHUNKS = 8;                 // siatka kafli scenerii (CHUNKS x CHUNKS)

    private SimpleApplication app;
    private World world;
    private Simulation sim;
    private int gw, gh, chunkSize, nChunks;
    private float[][] height;

    private Geometry terrainGeom;
    private Geometry entityGeom, overlayGeom, entityShadowGeom;
    private Geometry[] chunkGeom, chunkShadowGeom;       // sceneria podzielona na kafle

    private SpriteFactory sprites;
    private Material spriteMat, shadowMat, terrainMat;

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
    private static final ColorRGBA NIGHT_TINT = new ColorRGBA(0.40f, 0.45f, 0.62f, 1f);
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
    private final Merger chunkMerger = new Merger();
    private final Merger chunkShadowMerger = new Merger();

    private final Vector3f focus = new Vector3f(192, 0, 192);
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

    private int chunkCursor = 0;
    private float grassTimer = 0f;

    // ---------- skaczace ryby przy brzegu ----------
    private java.util.List<int[]> shoreTiles;                                  // kafle wody stykajace sie z ladem
    private final java.util.List<float[]> fishJumps = new java.util.ArrayList<>(); // {x, z, wiek, lustro}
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
    private static final int MM_SAMPLES = 96;    // probki terenu (96x96 kafli mapy)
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
    private float meteorLeft, meteorX, meteorZ, meteorR;
    private boolean banditFacingLeft;
    private final ColorRGBA tintBuf = new ColorRGBA(1f, 1f, 1f, 1f);   // bufor: zero alokacji na klatke
    private final List<float[]> souls = new ArrayList<>();   // {x, y, wiek}
    private static final float SOUL_LIFE = 30f;   // sekundy wznoszenia do zaniku
    private static final float[] ZERO12 = new float[12];
    private float[] tileRGB;                  // kolory kafli w tablicy float - zero alokacji na kafel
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
        this.chunkSize = (Math.max(gw, gh) + CHUNKS - 1) / CHUNKS;
        this.nChunks = CHUNKS * CHUNKS;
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

        terrainGeom = buildTerrain();
        this.app.getRootNode().attachChild(terrainGeom);

        chunkGeom = new Geometry[nChunks];
        chunkShadowGeom = new Geometry[nChunks];
        for (int c = 0; c < nChunks; c++) {
            chunkShadowGeom[c] = newGeom("scShadow" + c, shadowMat, RenderQueue.Bucket.Transparent);
            chunkGeom[c] = newGeom("scenery" + c, spriteMat, RenderQueue.Bucket.Opaque);
        }
        entityShadowGeom = newGeom("entityShadows", shadowMat, RenderQueue.Bucket.Transparent);
        overlayGeom = newGeom("overlay", spriteMat, RenderQueue.Bucket.Opaque);
        entityGeom = newGeom("entities", spriteMat, RenderQueue.Bucket.Opaque);
        rootNode = ((com.jme3.app.SimpleApplication) app).getRootNode();
        camera = app.getCamera();

        centerOnMap();
        this.app.getCamera().setParallelProjection(true);
        updateCamera();
        for (int c = 0; c < nChunks; c++) {
            rebuildChunk(c); // pierwsze wypelnienie scenerii
        }
        refreshEntities();
        nightAmt = sim.isNight() ? 1f : 0f;
        applyDaylight();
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
    private float prevNightAmt;       // poprzednia wartosc nocy - do wykrycia zapadania zmroku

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
    public void fortifyAt(float x, float z) {
        fortifyX = x;
        fortifyZ = z;
        fortifyLeft = 3f;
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

    /**
     * Skok kamery do punktu swiata (klikalna kronika/HUD, teleport z zewnatrz).
     */
    private float cineAngle;

    /**
     * Leniwy dryf kamery pod ekranem tytulowym: orbita wokol srodka swiata.
     */
    public void cinematicDrift(float tpf) {
        cineAngle += tpf * 0.04f;
        focus.x = gw * 0.5f + (float) Math.cos(cineAngle) * gw * 0.20f;
        focus.z = gh * 0.5f + (float) Math.sin(cineAngle * 0.8f) * gh * 0.20f;
        float target = Math.min(maxView(), gw * 0.30f);
        viewSize += (target - viewSize) * Math.min(1f, tpf * 0.5f);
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
        this.world = s.getWorld();
        this.sim = s.getSimulation();
        this.gw = world.getWidth();
        this.gh = world.getHeight();
        this.chunkSize = (Math.max(gw, gh) + CHUNKS - 1) / CHUNKS;
        this.nChunks = CHUNKS * CHUNKS;

        computeHeights();
        computeShore();     // przelicza takze waterTiles
        fishJumps.clear();

        if (terrainGeom != null) {
            terrainGeom.removeFromParent();
        }
        terrainGeom = buildTerrain();
        app.getRootNode().attachChild(terrainGeom);

        for (int c = 0; c < nChunks; c++) {
            rebuildChunk(c);
        }
        refreshEntities();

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
                l.setColor(tribeHue(t.id));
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
            Vector3f ps = l.getPreferredSize();
            l.setLocalTranslation(sp.x - ps.x * 0.5f, sp.y + ps.y, 4);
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
            mmTerrain.setMesh(minimapTerrainMesh());
            rebuildMinimapMarkers();
            return;
        }
        mmNode = new com.jme3.scene.Node("minimap");
        if (mmMat == null) {
            mmMat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
            mmMat.setBoolean("VertexColor", true);
        }
        mmNode.attachChild(mmQuadGeom("mmBg", -3, -3, MM_SIZE + 6, MM_SIZE + 6,
                new ColorRGBA(0.05f, 0.06f, 0.09f, 1f), 0));
        mmTerrain = new Geometry("mmTerrain", minimapTerrainMesh());
        mmTerrainMat = mmMat.clone();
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
        String[][] rows = {
            {"mm.settlement", "0.80,0.80,0.85"},
            {"mm.monument", "1.0,0.85,0.25"},
            {"mm.wolves", "1.0,0.30,0.25"},
            {"mm.trader", "0.72,0.45,0.95"},
            {"mm.sage", "0.45,0.65,1.0"},
            {"mm.bandit", "0.85,0.15,0.15"},
            {"mm.caravan", "0.70,0.75,0.35"},};
        for (String[] r : rows) {
            Label l = new Label("* " + I18n.get(r[0]));
            String[] c = r[1].split(",");
            l.setColor(new ColorRGBA(Float.parseFloat(c[0]), Float.parseFloat(c[1]), Float.parseFloat(c[2]), 1f));
            l.setFontSize(18f);
            mmLegend.addChild(l);
        }
    }

    /**
     * Teren minimapy: siatka probek biomow (kolor biomu, raz na swiat).
     */
    private Mesh minimapTerrainMesh() {
        int n = MM_SAMPLES;
        float cell = MM_SIZE / n;
        float[] pos = new float[n * n * 4 * 3];
        float[] col = new float[n * n * 4 * 4];
        int[] idx = new int[n * n * 6];
        int vi = 0, ci = 0, ii = 0, base = 0;
        for (int i = 0; i < n; i++) {
            int sx = Math.min(gw - 1, (int) ((n - 1 - i + 0.5f) * gw / n));   // lustro X (zgodnie z kamera izo)
            for (int j = 0; j < n; j++) {
                int sz = Math.min(gh - 1, (int) ((j + 0.5f) * gh / n));
                ColorRGBA c = world.biomeAt(sx, sz).color;
                float x0 = i * cell, y0 = j * cell;
                pos[vi++] = x0;
                pos[vi++] = y0;
                pos[vi++] = 0;
                pos[vi++] = x0 + cell;
                pos[vi++] = y0;
                pos[vi++] = 0;
                pos[vi++] = x0 + cell;
                pos[vi++] = y0 + cell;
                pos[vi++] = 0;
                pos[vi++] = x0;
                pos[vi++] = y0 + cell;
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
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, pos);
        m.setBuffer(VertexBuffer.Type.Color, 4, col);
        m.setBuffer(VertexBuffer.Type.Index, 3, idx);
        m.updateBound();
        return m;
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
     * Odwrotnosc nocy (1 w dzien, ~0.35 w noc) - dym widoczny gl. za dnia, ale
     * nie znika calkiem.
     */
    private float nightAmtInv() {
        return 1f - nightAmt * 0.65f;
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
     * Cieniowanie stokow (hillshading) per naroznik siatki: normalna z roznic
     * centralnych x swiatlo NW. Zwraca mnoznik jasnosci ~0.62..1.28: stok do
     * slonca jasniejszy, od slonca ciemniejszy, plus lekkie rozjasnienie
     * szczytow i przyciemnienie dolin.
     */
    private float shadeAt(int i, int j) {
        int i0 = Math.max(0, i - 1), i1 = Math.min(gw, i + 1);
        int j0 = Math.max(0, j - 1), j1 = Math.min(gh, j + 1);
        float dhx = (height[i1][j] - height[i0][j]) / (i1 - i0);   // nachylenie wzdluz X
        float dhz = (height[i][j1] - height[i][j0]) / (j1 - j0);   // nachylenie wzdluz Z
        // swiatlo z polnocnego zachodu (klasyka map: -X, -Z), skladowa pionowa dominuje
        final float lx = -0.55f, lz = -0.55f, ly = 0.62f;
        // normalna nieznormalizowana: (-dhx, 1, -dhz); iloczyn skalarny ze swiatlem
        float dot = (-dhx * lx + ly + -dhz * lz)
                / (float) Math.sqrt(dhx * dhx + 1f + dhz * dhz);
        float slopeShade = 0.72f + 0.50f * Math.max(0f, dot);      // 0.72..1.22
        float altShade = 0.90f + 0.16f * (height[i][j] / MAX_RELIEF);   // doliny -10%, szczyty +6%
        return slopeShade * altShade;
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
    private Geometry buildTerrain() {
        int tiles = gw * gh;
        float[] pos = new float[tiles * 4 * 3];
        float[] col = new float[tiles * 4 * 4];
        int[] idx = new int[tiles * 6];
        int vi = 0, ci = 0, ii = 0, base = 0;
        // kolory kafli policzone raz (unikamy 4x tileColor na kazdy naroznik)
        ColorRGBA[][] tc = new ColorRGBA[gw][gh];
        for (int x = 0; x < gw; x++) {
            for (int z = 0; z < gh; z++) {
                tc[x][z] = tileColor(x, z);
            }
        }
        for (int x = 0; x < gw; x++) {
            for (int z = 0; z < gh; z++) {
                pos[vi++] = x;
                pos[vi++] = height[x][z];
                pos[vi++] = z;
                pos[vi++] = x + 1;
                pos[vi++] = height[x + 1][z];
                pos[vi++] = z;
                pos[vi++] = x + 1;
                pos[vi++] = height[x + 1][z + 1];
                pos[vi++] = z + 1;
                pos[vi++] = x;
                pos[vi++] = height[x][z + 1];
                pos[vi++] = z + 1;
                // naroznik = srednia kolorow stykajacych sie kafli * hillshading
                int[][] corners = {{x, z}, {x + 1, z}, {x + 1, z + 1}, {x, z + 1}};
                for (int k = 0; k < 4; k++) {
                    int ci2 = corners[k][0], cj = corners[k][1];
                    float r = 0, g = 0, bl = 0;
                    int cnt = 0;
                    for (int dx = -1; dx <= 0; dx++) {
                        for (int dz = -1; dz <= 0; dz++) {
                            int tx = ci2 + dx, tz = cj + dz;
                            if (tx >= 0 && tx < gw && tz >= 0 && tz < gh) {
                                ColorRGBA t = tc[tx][tz];
                                r += t.r;
                                g += t.g;
                                bl += t.b;
                                cnt++;
                            }
                        }
                    }
                    float sh = shadeAt(ci2, cj);
                    col[ci++] = Math.min(1f, r / cnt * sh);
                    col[ci++] = Math.min(1f, g / cnt * sh);
                    col[ci++] = Math.min(1f, bl / cnt * sh);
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
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, pos);
        mesh.setBuffer(VertexBuffer.Type.Color, 4, col);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, idx);
        mesh.updateBound();
        Material mat = new Material(app.getAssetManager(), "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setBoolean("VertexColor", true);
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        terrainMat = mat;
        Geometry g = new Geometry("terrain", mesh);
        g.setMaterial(mat);
        return g;
    }

    private ColorRGBA tileColor(int x, int z) {
        Biome b = world.biomeAt(x, z);
        ColorRGBA green = b.color;
        double soil = world.soilAt(x, z);
        if ((b != Biome.GRASS && b != Biome.FOREST) || soil <= 0) {
            return green; // tylko zielone biomy maja trawe/snieg
        }
        float frac = (float) Math.max(0, Math.min(1, world.grassAt(x, z) / soil));
        ColorRGBA bare = new ColorRGBA(green.r * 1.35f, green.g * 1.25f, green.b * 1.0f, 1f);
        ColorRGBA c = new ColorRGBA(bare.r + (green.r - bare.r) * frac, bare.g + (green.g - bare.g) * frac,
                bare.b + (green.b - bare.b) * frac, 1f);
        float snow = snowAmt();
        if (snow > 0) {
            c = lerpColor(c, SNOW_COLOR, snow); // snieg na lakach zima
        }
        return c;
    }

    /**
     * Ile sniegu (0..1) wg pory roku - tylko w glebokiej zimie.
     */
    private float snowAmt() {
        float base = Math.max(0f, Math.min(1f, 1f - (float) sim.seasonalWarmth() / 0.35f));
        return Math.max(base, blizAmt * 0.7f);   // zamiec bieli laki niezaleznie od pory roku
    }

    private void updateGrassColors() {
        float snow = snowAmt();                 // raz na przebieg, nie raz na kafel
        if (tileRGB == null || tileRGB.length != gw * gh * 3) {
            tileRGB = new float[gw * gh * 3];
            for (int x = 0; x < gw; x++) {
                for (int z = 0; z < gh; z++) {
                    tileColorInto(x, z, snow, tileRGB, (x * gh + z) * 3);
                }
            }
            grassBand = 0;
        }
        // PASMAMI: cwiartka mapy na przebieg - ten sam efekt, cztery razy mniejszy skok
        int x0 = gw * grassBand / GRASS_BANDS, x1 = gw * (grassBand + 1) / GRASS_BANDS;
        grassBand = (grassBand + 1) % GRASS_BANDS;
        for (int x = x0; x < x1; x++) {
            for (int z = 0; z < gh; z++) {
                tileColorInto(x, z, snow, tileRGB, (x * gh + z) * 3);
            }
        }
        VertexBuffer vb = terrainGeom.getMesh().getBuffer(VertexBuffer.Type.Color);
        FloatBuffer cb = (FloatBuffer) vb.getData();
        for (int x = x0; x < x1; x++) {
            for (int z = 0; z < gh; z++) {
                int o = (x * gh + z) * 16;
                int[][] corners = {{x, z}, {x + 1, z}, {x + 1, z + 1}, {x, z + 1}};
                for (int k = 0; k < 4; k++) {
                    int ci2 = corners[k][0], cj = corners[k][1];
                    float r = 0, g = 0, bl = 0;
                    int cnt = 0;
                    for (int dx = -1; dx <= 0; dx++) {
                        for (int dz = -1; dz <= 0; dz++) {
                            int tx = ci2 + dx, tz = cj + dz;
                            if (tx >= 0 && tx < gw && tz >= 0 && tz < gh) {
                                int o2 = (tx * gh + tz) * 3;
                                r += tileRGB[o2];
                                g += tileRGB[o2 + 1];
                                bl += tileRGB[o2 + 2];
                                cnt++;
                            }
                        }
                    }
                    float sh = shadeAt(ci2, cj);
                    cb.put(o + k * 4, Math.min(1f, r / cnt * sh));
                    cb.put(o + k * 4 + 1, Math.min(1f, g / cnt * sh));
                    cb.put(o + k * 4 + 2, Math.min(1f, bl / cnt * sh));
                    cb.put(o + k * 4 + 3, 1f);
                }
            }
        }
        vb.updateData(cb);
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
        if (meteorLeft > 0f) {
            meteorLeft -= tpf;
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
        refreshEntities();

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
            // jeden kafel scenerii na klatke -> maly upload, brak przyciosu; pelny obieg ~0.4 s
            rebuildChunk(chunkCursor);

            chunkCursor = (chunkCursor + 1) % nChunks;

            grassTimer -= tpf;
            if (grassTimer <= 0f) {
                updateGrassColors();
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
                        fxRng.nextBoolean() ? 1f : -1f});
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
            mmX = (app.getCamera().getWidth() - MM_SIZE) * 0.5f;
            mmY = app.getCamera().getHeight() - MM_SIZE - 12f;
            mmNode.setLocalTranslation(mmX, mmY, 0);
            if (mmLegend != null && mmLegend.getParent() != null) {
                // po PRAWEJ stronie minimapy, wyrownana do GORNEJ krawedzi (kontener rozwija sie w dol)
                mmLegend.setLocalTranslation(mmX + MM_SIZE + 8f, mmY + MM_SIZE, 5);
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
            ColorRGBA warm = new ColorRGBA(tint.r * 1.12f, tint.g * 0.90f, tint.b * 0.74f, 1f);
            tint = lerpColor(tint, warm, golden * 0.85f);
        }
        if (bloodMoon && nightAmt > 0.3f) {                 // krwawy ksiezyc: noc broczy czerwienia
            float bm = (nightAmt - 0.3f) / 0.7f * 0.55f;
            ColorRGBA blood = new ColorRGBA(tint.r * 1.25f, tint.g * 0.62f, tint.b * 0.58f, 1f);
            tint = lerpColor(tint, blood, bm);
        }
        // pogoda barwi scene: deszcz gasi i chlodzi, susza zloci, zamiec wybiela
        ColorRGBA wMul = new ColorRGBA(1f, 1f, 1f, 1f);
        wMul = lerpColor(wMul, new ColorRGBA(0.62f, 0.66f, 0.74f, 1f), rainAmt);
        wMul = lerpColor(wMul, new ColorRGBA(1.10f, 1.00f, 0.82f, 1f), droughtAmt);
        wMul = lerpColor(wMul, new ColorRGBA(0.86f, 0.88f, 0.97f, 1f), blizAmt);
        tint = new ColorRGBA(tint.r * wMul.r, tint.g * wMul.g, tint.b * wMul.b, 1f);
        if (mournLeft > 0f) {                              // zaloba studzi scene w sinawa szarosc
            float m = Math.min(1f, mournLeft / 10f) * 0.5f;
            ColorRGBA grey = new ColorRGBA(0.55f, 0.58f, 0.66f, 1f);
            tint = lerpColor(tint, grey, m);
        }
        if (boltLeft > 0f) {                               // piorun oslepia scene bialym rozblyskiem
            float fl = boltLeft / 0.6f;
            tint = lerpColor(tint, new ColorRGBA(1f, 1f, 1f, 1f), fl * fl * 0.7f);
        }
        spriteMat.setColor("Color", tint);
        if (terrainMat != null) {
            terrainMat.setColor("Color", tint);
        }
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

    private void rebuildChunk(int c) {
        int cx = c % CHUNKS, cz = c / CHUNKS;
        float x0 = cx * chunkSize, x1 = x0 + chunkSize, z0 = cz * chunkSize, z1 = z0 + chunkSize;
        billboardAxes(chunkMerger);
        chunkShadowMerger.reset();
        // wiatr: kazdy kafel scenerii ma wlasna faze kolysania (podmuch idzie przez las,
        // zamiast synchronicznego machania cala mapa); zamiec przyspiesza rytm
        long swayMs = (sim.weather == Simulation.Weather.BLIZZARD || sim.weather == Simulation.Weather.RAIN) ? 140 : 300;
        int treeFrame = (int) ((System.currentTimeMillis() / swayMs + c) % 3);
        int treeSeason = (int) (sim.seasonPhase() * 4) % 4;   // ta sama formula co seasonKey w UI
        for (Flora f : sim.getFlora()) {
            if (f.dead || f.x < x0 || f.x >= x1 || f.y < z0 || f.y >= z1) {
                continue;
            }
            float grow = 0.5f + 0.5f * (float) Math.min(1.0, f.age / 3.0);
            float gy = heightAt((float) f.x, (float) f.y);
            chunkMerger.add(sprites.flora(f.type, f.seed), (float) f.x, gy + 0.05f, (float) f.y, grow, false);
        }
        for (Tree t : sim.getTrees()) {
            float txp = t.x + 0.5f, tzp = t.y + 0.5f;
            if (t.dead || txp < x0 || txp >= x1 || tzp < z0 || tzp >= z1) {
                continue;
            }
            if (inSettlement(txp, tzp)) {
                continue; // bez drzew na terenie osady
            }
            float scl = (float) (0.6 + 0.9 * t.size);
            float gy = heightAt(txp, tzp);
            chunkMerger.add(sprites.tree(t.shapeSeed, treeFrame, treeSeason), txp, gy + 0.05f, tzp, scl, false);
            chunkShadowMerger.addGroundDisc(txp, gy + 0.02f, tzp, 0.5f * scl, SHADOW_ALPHA);
        }
        for (ResourceNode nd : sim.getNodes()) {
            float nx = nd.x + 0.5f, nz = nd.y + 0.5f;
            if (nd.depleted || nx < x0 || nx >= x1 || nz < z0 || nz >= z1) {
                continue;
            }
            float gy = heightAt(nx, nz);
            chunkMerger.add(sprites.mineral(nd.type, nd.shapeSeed), nx, gy + 0.05f, nz, 1f, false);
            chunkShadowMerger.addGroundDisc(nx, gy + 0.02f, nz, 0.45f, SHADOW_ALPHA);
        }
        chunkMerger.apply(chunkGeom[c]);
        chunkShadowMerger.apply(chunkShadowGeom[c]);
    }

    // ---------- encje ruchome (co klatke) ----------
    private void refreshEntities() {
        computeViewBounds();   // prostokat kadru w swiecie - fundament testow inView w tej klatce
        updateMinimapView();   // ramka widoku na minimapie
        boolean detail = viewSize < 130f;   // z orbity drobiazgi i tak sa niewidoczne
        billboardAxes(movers);
        moverShadows.reset();
        overlay.reset();

        // Klatki animacji (0,1,2): zmiana co 200 ms (150 ms dla ptakow); wspolne dla calej sceny
        int animFrame = (int) (System.currentTimeMillis() / 200) % 3;
        int birdFrame = (int) (System.currentTimeMillis() / 150) % 3;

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
                float pulse = 0.8f + 0.2f * (float) Math.sin(st * 1.4);
                moverShadows.addGlowDisc((float) s.x, gy + 0.05f, (float) s.y,
                        4.2f * p * pulse, 1f, 0.93f, 0.60f, 0.16f * p);
                for (int k = 0; k < 4; k++) {                 // iskry wznoszace sie z ziemi
                    float rise = ((st * 0.35f + hash01(k, 3.3f)) % 1f);
                    moverShadows.addGlowDisc((float) s.x + (hash01(k, 5.1f) - 0.5f) * 3f,
                            gy + 0.4f + rise * 3.5f, (float) s.y + (hash01(k, 7.7f) - 0.5f) * 3f,
                            0.25f * (1f - rise), 1f, 0.95f, 0.7f, 0.5f * p * (1f - rise));
                }
            } else {
                float swirl = (float) Math.sin(st * 0.6);
                moverShadows.addGlowDisc((float) s.x + swirl * 0.8f, gy + 0.35f, (float) s.y,
                        3.6f * p, 0.16f, 0.12f, 0.20f, 0.20f * p);
                moverShadows.addGlowDisc((float) s.x - swirl * 0.6f, gy + 1.1f, (float) s.y,
                        2.2f * p, 0.20f, 0.14f, 0.24f, 0.14f * p);
            }
        }

        for (Crop c : sim.getCrops()) {
            if (c.dead || !inView(c.x + 0.5f, c.y + 0.5f, 1f)) {
                continue;
            }
            int bk = (int) Math.round(Math.min(1.0, c.growth) * 5);
            float gy = heightAt(c.x + 0.5f, c.y + 0.5f);
            movers.add(sprites.crop(bk, c.mature(), animFrame), c.x + 0.5f, gy + 0.05f, c.y + 0.5f, 1f, false);
        }

        // ZNACZNIK OBSERWATORA: zlote halo + iskra nad glowa sledzonego mieszkanca
        if (followNpc != null && !followNpc.dead) {
            float fx = (float) followNpc.x, fz = (float) followNpc.y;
            float fgy = heightAt(fx, fz);
            float pulse = 0.9f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 220.0);
            moverShadows.addGlowDisc(fx, fgy + 0.03f, fz, 1.1f * pulse, 1f, 0.85f, 0.30f, 0.30f);
            movers.add(sprites.spark(1), fx, fgy + 3.1f + 0.15f * pulse, fz, 0.55f, false);
        }

        // OPAD: smugi deszczu / platki sniegu w kadrze; gestosc plynie za rainAmt/blizAmt
        float precip = Math.max(rainAmt, blizAmt);
        if (precip > 0.03f) {
            boolean snow = blizAmt >= rainAmt;
            int drops = Math.max(10, (int) (70 * precip * Math.min(1f, viewSize / 70f)));   // gestosc stala przy kazdym zoomie
            float t = (System.currentTimeMillis() % 1000000L) / 1000f;
            float span = viewSize * 1.1f;
            float fallH = 13f;
            float speed = snow ? 2.1f : 11f;
            for (int i = 0; i < drops; i++) {
                float wx = focus.x + (hash01(i, 1.7f) * 2f - 1f) * span;
                float wz = focus.z + (hash01(i, 9.2f) * 2f - 1f) * span;
                if (snow) {
                    wx += (float) Math.sin(t * 1.3 + i) * 0.9f;   // platki dryfuja na boki
                }
                float yy = fallH - ((t * speed + hash01(i, 4.4f) * fallH) % fallH);
                float ground = heightAt(wx, wz);
                movers.add(snow ? sprites.snowflake() : sprites.raindrop(),
                        wx, ground + 0.4f + yy, wz, snow ? 0.85f : 1f, false);
            }
        }

        // CIENIE CHMUR: male obloki dryfuja wiatrem po SWIECIE (nie po kadrze) - kazdy to grupka
        // kilku dyskow (klebiasty obrys), stala niska alfa, bez pulsowania. Rysujemy tylko w kadrze.
        float cloudDim = (1f - rainAmt) * (1f - blizAmt) * (1f - droughtAmt * 0.6f) * (1f - nightAmt * 0.7f);
        if (cloudDim > 0.08f) {
            float ct = (System.currentTimeMillis() % 10000000L) / 1000f;
            int nClouds = Math.max(6, (gw * gh) / 3500);          // gestosc wg rozmiaru swiata
            float windX = ct * 1.1f, windZ = ct * 0.45f;          // wolny, staly wiatr (skos)
            for (int i = 0; i < nClouds; i++) {
                // pozycja bazowa w swiecie + dryf, zawijanie na krawedziach mapy
                float cx = (((hash01(i, 4.2f) * gw + windX) % gw) + gw) % gw;
                float cz = (((hash01(i, 8.1f) * gh + windZ) % gh) + gh) % gh;
                if (!inView(cx, cz, 6f)) {
                    continue;                                     // oblok poza kadrem - nie rysuj
                }
                float size = 1.6f + hash01(i, 6.6f) * 1.8f;       // maly oblok: 1.6..3.4
                // klebiasty ksztalt: 4 dyski przesuniete wzgledem srodka (deterministycznie per oblok)
                for (int p = 0; p < 4; p++) {
                    float ox = (hash01(i * 7 + p, 2.3f) - 0.5f) * size * 1.6f;
                    float oz = (hash01(i * 7 + p, 5.9f) - 0.5f) * size * 1.0f;
                    float pr = size * (0.55f + 0.35f * hash01(i * 7 + p, 9.1f));
                    float px = cx + ox, pz = cz + oz;
                    moverShadows.addGroundDisc(px, heightAt(px, pz) + 0.015f, pz,
                            pr, 0.11f * cloudDim);                // niska, stala alfa - miekki cien
                }
            }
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
                int wing = (int) (System.currentTimeMillis() / 130 + fl) % 3;
                for (int k = 0; k < birds; k++) {
                    int rank = (k + 1) / 2;                          // formacja V
                    float side = (k % 2 == 0 ? 1f : -1f);
                    float bx = cx - dir * rank * 1.3f;               // V otwarte DO TYLU lotu
                    float bz = cz + side * rank * 1.3f;
                    float gy = heightAt(bx, bz);
                    movers.add(sprites.bird(wing), bx, gy + alt, bz, 0.8f, dir < 0);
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
                moverShadows.addGlowDisc(wx, my, wz, (1.4f + hash01(i, 5.9f) * 1.2f) * swell,
                        0.92f, 0.95f, 0.98f, 0.10f * dawnPhase * swell);
            }
        }

        // BLASKI NA WODZIE: migoczace refleksy slonca/ksiezyca na tafli (bezstanowo, jak opad).
        // Chmury (deszcz/zamiec) gasza blaski, noc sciemnia je do ksiezycowego sladu.
        float glintDim = (1f - nightAmt * 0.55f) * (1f - rainAmt * 0.75f) * (1f - blizAmt * 0.75f);
        if (detail && glintDim > 0.05f) {                            // blaski na wodzie
            float gt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float gspan = viewSize * 1.05f;
            for (int i = 0; i < 40; i++) {
                float wx = focus.x + (hash01(i, 3.3f) * 2f - 1f) * gspan;
                float wz = focus.z + (hash01(i, 8.6f) * 2f - 1f) * gspan;
                int tx = (int) Math.floor(wx), tz = (int) Math.floor(wz);
                if (!world.inBounds(tx, tz) || !world.isWater(tx, tz)) {
                    continue;
                }
                float blink = 0.5f + 0.5f * (float) Math.sin(gt * (2.0 + 3.0 * hash01(i, 7.7f)) + i);
                float alpha = 0.22f * blink * glintDim;
                if (alpha < 0.02f) {
                    continue;
                }
                moverShadows.addGlowDisc(wx, heightAt(wx, wz) + 0.05f, wz,
                        0.30f + 0.30f * hash01(i, 5.5f), 1f, 0.97f, 0.82f, alpha);
            }
        }

        // LOD NA WODZIE: w glebi zimy tafla zamarza - biale, blekitne platy szronu na wodzie.
        // Narasta ku srodkowi zimy i topnieje na jej krancach; szron znika w innych porach.
        {
            float iceAmt = (float) sim.iceAmount();                       // wspolna definicja z mechanika
            iceAmt = Math.max(iceAmt, blizAmt * 0.5f);                    // zamiec przyspiesza zamarzanie
            if (iceAmt > 0.05f) {
                float ispan = viewSize * 1.05f;
                for (int i = 0; i < 46; i++) {
                    float wx = focus.x + (hash01(i, 4.1f) * 2f - 1f) * ispan;
                    float wz = focus.z + (hash01(i, 6.3f) * 2f - 1f) * ispan;
                    int tx = (int) Math.floor(wx), tz = (int) Math.floor(wz);
                    if (!world.inBounds(tx, tz) || !world.isWater(tx, tz)) {
                        continue;
                    }
                    if (hash01(i, 9.4f) > iceAmt) {
                        continue;               // stopniowe pokrywanie tafli
                    }
                    float sz = 0.6f + 1.1f * hash01(i, 2.2f);             // nieregularne platy lodu
                    moverShadows.addGlowDisc(wx, heightAt(wx, wz) + 0.04f, wz, sz,
                            0.82f, 0.90f, 0.97f, 0.5f * iceAmt);          // bialo-blekitny szron
                }
            }
        }

        // ZORZA POLARNA: rzadkie zimowe noce - faliste wstegi swiatla suna nad krajobrazem.
        // Bezstanowo: kazda wstega to lancuch dyskow o wysokosci modulowanej sinusem (kurtyna).
        int auroraSeason = (int) (sim.seasonPhase() * 4) % 4;
        float auroraDim = nightAmt * (1f - rainAmt) * (1f - blizAmt) * (auroraSeason == 3 ? 1f : 0f);
        // zorza tylko w polowie zimowych nocy (deterministyczne "okno" wg fazy sezonu)
        float winterPhase = (float) ((sim.seasonPhase() * 4.0) % 1.0);   // 0..1 w obrebie zimy
        if (auroraDim > 0.2f && winterPhase > 0.3f && winterPhase < 0.75f) {
            float window = (float) Math.sin(Math.PI * (winterPhase - 0.3f) / 0.45f);   // narasta i gasnie
            float at = (System.currentTimeMillis() % 10000000L) / 1000f;
            int ribbons = 3;
            for (int rb = 0; rb < ribbons; rb++) {
                float baseZ = focus.z - viewSize * 0.5f + rb * viewSize * 0.4f;
                float drift = (float) Math.sin(at * 0.15 + rb) * viewSize * 0.3f;
                ColorRGBA col = rb == 1 ? new ColorRGBA(0.4f, 1f, 0.6f, 1f) // zielona wstega (klasyczna)
                        : new ColorRGBA(0.5f, 0.4f, 1f, 1f);                  // fioletowe boczne
                int discs = 24;
                for (int i = 0; i < discs; i++) {
                    float fx = focus.x - viewSize + (2f * viewSize) * i / (float) discs + drift;
                    float wave = (float) Math.sin(at * 0.6 + i * 0.5 + rb * 2.0);
                    float fz = baseZ + wave * 3f;
                    float hy = heightAt(fx, fz) + 14f + wave * 3f;           // wysoko nad ziemia
                    float a = 0.18f * window * auroraDim * (0.6f + 0.4f * (float) Math.sin(at + i));
                    moverShadows.addGlowDisc(fx, hy, fz, 2.6f, col.r, col.g, col.b, a);
                }
            }
        }

        // TECZA: kolorowy luk po ulewie, gasnacy z czasem; wysoko nad krajobrazem przed kamera
        if (rainbowLeft > 0f) {
            float fade = Math.min(1f, rainbowLeft / 9f) * (1f - nightAmt);
            float cx = focus.x, cz = focus.z + viewSize * 0.5f;   // srodek luku za scena
            float[][] bands = {{1f, 0.2f, 0.2f}, {1f, 0.6f, 0.2f}, {1f, 1f, 0.3f},
            {0.3f, 0.9f, 0.3f}, {0.3f, 0.5f, 1f}, {0.6f, 0.3f, 0.9f}};
            for (int band = 0; band < bands.length; band++) {
                float rad = viewSize * (1.05f + band * 0.035f);
                int seg = 40;
                for (int i = 0; i <= seg; i++) {
                    double a = Math.PI * i / seg;                 // luk od 0 do PI (polkole)
                    float px = cx + (float) Math.cos(a) * rad;
                    float pz = cz - (float) Math.sin(a) * rad * 0.5f;   // splaszczony w rzucie izo
                    float py = heightAt(px, pz) + 6f + (float) Math.sin(a) * viewSize * 0.55f;
                    moverShadows.addGlowDisc(px, py, pz, viewSize * 0.03f,
                            bands[band][0], bands[band][1], bands[band][2], 0.16f * fade);
                }
            }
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
                for (int ttl = 0; ttl < 6; ttl++) {                     // ogon smugi (6 gasnacych iskier)
                    float back = ttl * 0.09f;
                    float bx = sx - (prog > back ? viewSize * 0.8f * back : 0);
                    float bz = sz - (prog > back ? viewSize * 0.5f * back : 0);
                    float by = heightAt(bx, bz) + 22f - (prog - back) * 6f;
                    float a = 0.5f * meteorDim * (1f - ttl / 6f) * (float) Math.sin(Math.PI * prog);
                    moverShadows.addGlowDisc(bx, by, bz, 0.4f * (1f - ttl / 8f), 1f, 0.97f, 0.85f, a);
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
            int leaves = Math.max(8, (int) (40 * Math.min(1f, viewSize / 70f)));
            for (int i = 0; i < leaves; i++) {
                float baseX = focus.x + (hash01(i, 2.9f) * 2f - 1f) * lspan;
                float wz = focus.z + (hash01(i, 7.4f) * 2f - 1f) * lspan;
                float wx = baseX + (float) Math.sin(lt * 1.1f + i * 1.3f) * 1.6f;   // wirowanie w locie
                float yy = fallH - ((lt * 1.6f + hash01(i, 5.2f) * fallH) % fallH);  // powolne opadanie
                float ground = heightAt(wx, wz);
                movers.add(sprites.leaf(i % 3), wx, ground + 0.4f + yy, wz, 0.9f * leafDim, (i % 2 == 0));
            }
        }

        // MOTYLE: cieple pogodne dni wiosny i lata - kolorowe skrzydelka trzepoca nad lakami.
        // Bezstanowo: pozycja = hasz + dryf; trzepot skaluje jasnosc; znikaja w deszcz/noc.
        int flSeason = (int) (sim.seasonPhase() * 4) % 4;
        float flutterDim = (1f - nightAmt) * (1f - rainAmt) * (1f - blizAmt) * (1f - droughtAmt * 0.5f)
                * ((flSeason == 0 || flSeason == 1) ? 1f : 0f);
        if (detail && flutterDim > 0.2f) {                           // motyle
            float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
            // trzy palety skrzydel: bialo-zolta, pomaranczowa, blekitna
            float[][] wingCols = {{1f, 0.95f, 0.5f}, {1f, 0.6f, 0.25f}, {0.55f, 0.7f, 1f}};
            int nButter = Math.max(7, (gw * gh) / 4500);      // gestosc wg rozmiaru swiata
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
                float flap = Math.abs((float) Math.sin(bt * 9.0f * sp + i));     // szybki trzepot skrzydel
                float by = heightAt(wx, wz) + 0.9f + 0.5f * (float) Math.sin(bt * 0.8f + i * 1.5f);
                float[] col = wingCols[i % 3];

                // dwa skrzydla: rozchylaja sie i schodza wg trzepotu
                float spread = 0.12f + 0.16f * flap;
                moverShadows.addGlowDisc(wx - spread, by, wz, 0.16f, col[0], col[1], col[2], 0.55f * flutterDim);
                moverShadows.addGlowDisc(wx + spread, by, wz, 0.16f, col[0], col[1], col[2], 0.55f * flutterDim);

                // ZMIANA 2: Mała elipsa (ciało) między skrzydłami
                // Rysowana na wierzchu, z mniejszym promieniem i przyciemnionym kolorem (x0.3)
                moverShadows.addGlowDisc(wx, by, wz, 0.1f, col[0] * 0.3f, col[1] * 0.3f, col[2] * 0.3f, 0.6f * flutterDim);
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
                moverShadows.addGlowDisc(wx, fy, wz, 0.22f + 0.10f * blink,
                        0.62f, 1.0f, 0.45f, 0.35f * blink * fireflyDim);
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
            movers.add(sprites.building(b.type, b.shapeSeed, b.progress >= 1.0, ruined ? 0 : animFrame, ruined),
                    b.x + 0.5f, gy + 0.05f, b.y + 0.5f, 1f, false);
            castShadow(b.x + 0.5f, gy, b.y + 0.5f, ruined ? 0.8f : 1.2f, 1.1f);
            // SLUP SWIATLA POMNIKA: cud swiata jasnieje zlota kolumna widoczna z daleka (dzien i noc).
            if (b.type == Building.Type.MONUMENT && b.progress >= 1.0 && !ruined) {
                float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
                float pulse = 0.75f + 0.25f * (float) Math.sin(bt * 1.6);
                for (int h = 0; h < 10; h++) {                  // kolumna: dyski coraz wyzej, wezsze i slabsze
                    float hy = h / 9f;
                    moverShadows.addGlowDisc(b.x + 0.5f, gy + 0.5f + hy * 9f, b.y + 0.5f,
                            (1.1f - hy * 0.7f) * pulse, 1f, 0.9f, 0.45f,
                            0.32f * (1f - hy * 0.6f) * (0.6f + 0.4f * nightAmt));   // jasniejszy noca
                }
                for (int k = 0; k < 6; k++) {                   // iskry wznoszace sie wzdluz slupa
                    float rise = ((bt * 0.4f + hash01(k, 3.7f)) % 1f);
                    float ang = hash01(k, 6.2f) * 6.283f;
                    float rr = (1f - rise) * 0.8f;
                    moverShadows.addGlowDisc(b.x + 0.5f + (float) Math.cos(ang) * rr,
                            gy + 0.6f + rise * 8.5f, b.y + 0.5f + (float) Math.sin(ang) * rr,
                            0.2f * (1f - rise), 1f, 0.95f, 0.6f, 0.5f * (1f - rise));
                }
            }
            // DYM Z KOMINOW: piekarnie, kuznie i ogniska snuja smugi dymu - osada tetni praca.
            // Bezstanowo: kilka szarych klebkow wznosi sie i rozwiewa; slabnie w deszcz (ogien gasnie).
            if (b.progress >= 1.0 && !ruined && !b.unlit
                    && (b.type == Building.Type.BONFIRE || b.type == Building.Type.BAKERY
                    || b.type == Building.Type.FORGE || b.type == Building.Type.TAVERN)) {
                float smokeDim = (1f - rainAmt * 0.7f);
                if (smokeDim > 0.1f) {
                    float st = (System.currentTimeMillis() % 1000000L) / 1000f;
                    int puffs = 5;
                    for (int s = 0; s < puffs; s++) {
                        float rise = ((st * 0.35f + s / (float) puffs) % 1f);   // klebek wznosi sie cyklicznie
                        float sway = (float) Math.sin(st * 1.2f + s * 2f) * (0.3f + rise * 0.8f);  // dym znosi wiatr
                        float sy = gy + 0.8f + rise * 3.5f;
                        float alpha = 0.14f * (1f - rise) * smokeDim * nightAmtInv();
                        moverShadows.addGlowDisc(b.x + 0.5f + sway, sy, b.y + 0.5f,
                                (0.35f + rise * 0.9f), 0.55f, 0.55f, 0.58f, alpha);
                    }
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
            movers.add(sprites.grave((long) (g[0] * 31 + g[1])), g[0], gy + 0.05f, g[1], 1f, false);
            castShadow(g[0], gy, g[1], 0.22f, 0.9f);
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
            int sf = (int) (s[2] * 7) % 3;                    // trzepot skrzydel ~7 Hz
            float sy2 = gy + 1.0f + rise;
            // BEZ wygaszania: dusza ma doleciec poza krawedz ekranu, nie rozplynac sie w polowie
            float shrink = 1f / (1f + s[2] * 0.06f);          // subtelne malenie = wrazenie oddalania
            movers.add(sprites.soul(sf), s[0] + sway, sy2, s[1], 0.95f * shrink, false);
            moverShadows.addGlowDisc(s[0] + sway, sy2 + 0.3f, s[1],
                    0.85f * shrink, 1f, 0.98f, 0.80f, 0.34f);              // aureola
            for (int k = 1; k <= 4; k++) {                                  // swietlista smuga w dol
                float back = k * 0.55f;
                moverShadows.addGlowDisc(s[0] + sway * (1f - k * 0.2f), sy2 - back, s[1],
                        (0.55f - k * 0.09f) * shrink, 1f, 0.96f, 0.72f, 0.20f * (1f - k / 5f));
            }
        }
        // POZAR LASU: kazdy plonacy kafel to jezyk ognia i slup dymu
        if (!sim.burning.isEmpty()) {
            float bt2 = (System.currentTimeMillis() % 1000000L) / 1000f;
            for (float[] f : sim.burning) {
                if (!inView(f[0], f[1], 2f)) {
                    continue;
                }
                float g2 = heightAt(f[0] + 0.5f, f[1] + 0.5f);
                float flick = 0.7f + 0.4f * (float) Math.sin(bt2 * 7.0 + f[0] + f[1]);
                moverShadows.addGlowDisc(f[0] + 0.5f, g2 + 0.4f, f[1] + 0.5f,
                        0.9f * flick, 1f, 0.55f, 0.15f, 0.55f);
                moverShadows.addGlowDisc(f[0] + 0.5f, g2 + 0.9f, f[1] + 0.5f,
                        0.4f * flick, 1f, 0.85f, 0.40f, 0.7f);
                movers.add(sprites.smoke((int) ((bt2 * 2 + f[0]) % 4)),
                        f[0] + 0.5f, g2 + 2.2f, f[1] + 0.5f, 1.1f, false);
            }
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
                int fort = Math.max(0, Math.min(5, t.fortLevel));
                if (fort == 0) {
                    continue;
                }
                int fires = 2 + fort;                    // 3-7 ognisk warty wg poziomu obrony
                float cx = (float) t.homeX, cz = (float) t.homeY, prad = 4.1f;
                for (int i = 0; i < fires; i++) {
                    double a = (i / (double) fires) * Math.PI * 2 + 0.3;
                    float fx = cx + (float) Math.cos(a) * prad;
                    float fz = cz + (float) Math.sin(a) * prad;
                    float fy = heightAt(fx, fz);
                    float flick = 0.75f + 0.35f * (float) Math.sin(wt * 6.0 + i * 2.1);   // migot plomienia
                    moverShadows.addGlowDisc(fx, fy + 0.25f, fz, 1.1f * flick, 1.0f, 0.60f, 0.20f,
                            0.30f * nightAmt);
                    moverShadows.addGlowDisc(fx, fy + 0.5f, fz, 0.25f * flick, 1.0f, 0.80f, 0.35f,
                            0.5f * nightAmt);   // jasny rdzen ognia
                }
            }
        }   // <- KONIEC bloku "if (nightAmt > 0.15f)"

        // METEOR: spadajaca kula ognista i eksplozja - widoczny O KAZDEJ PORZE DOBY
        if (meteorLeft > 0f) {
            float t = 1f - (meteorLeft / 2.5f); // 0.0 do 1.0 (postęp uderzenia)
            float groundY = heightAt(meteorX, meteorZ);

            if (t < 0.25f) {
                // Faza lotu: spada z wysoka
                float fallProg = t / 0.25f;
                float meteorY = 24f * (1f - fallProg); // Startuje z wysokości 24
                // Ognista kula
                moverShadows.addGlowDisc(meteorX, groundY + meteorY, meteorZ, 1.8f, 1f, 0.4f, 0.1f, 0.9f);
                // Smuga dymu i ognia
                for (int i = 0; i < 6; i++) {
                    float trailY = groundY + meteorY + i * 1.5f;
                    float trailAlpha = 0.5f * (1f - i / 6f);
                    moverShadows.addGlowDisc(meteorX, trailY, meteorZ, 1.4f - i * 0.1f, 0.8f, 0.3f, 0.1f, trailAlpha);
                }
            } else {
                // Faza eksplozji
                float explProg = (t - 0.25f) / 0.75f;
                float radius = (meteorR) * explProg * 1.5f; // UŻYWAMY meteorR Zamiast brushRadius + 4f

                // Fala uderzeniowa (pomarańczowo-żółta)
                moverShadows.addGlowDisc(meteorX, groundY + 0.1f, meteorZ, radius, 1f, 0.6f * (1f - explProg), 0.2f * (1f - explProg), 0.8f * (1f - explProg));
                // Centralny krater (biało-żółty blask)
                moverShadows.addGlowDisc(meteorX, groundY + 0.1f, meteorZ, radius * 0.4f, 1f, 0.9f * (1f - explProg), 0.8f * (1f - explProg), 0.9f * (1f - explProg));

                // Iskry lecące na boki
                int sparks = 15;
                for (int i = 0; i < sparks; i++) {
                    double ang = (i / (double) sparks) * Math.PI * 2;
                    float dist = radius * 0.8f;
                    float sx = meteorX + (float) Math.cos(ang) * dist;
                    float sz = meteorZ + (float) Math.sin(ang) * dist;
                    float sy = groundY + 1f - explProg * 1.5f;
                    if (explProg < 0.8f) {
                        movers.add(sprites.spark(i % 2), sx, sy, sz, 0.6f * (1f - explProg), false);
                    }
                }

                // Dym po uderzeniu
                for (int i = 0; i < 5; i++) {
                    double ang = hash01(i, 2.1f) * 6.283f;
                    float dist = radius * 0.3f * hash01(i, 4.2f);
                    float sx = meteorX + (float) Math.cos(ang) * dist;
                    float sz = meteorZ + (float) Math.sin(ang) * dist;
                    float rise = ((explProg * 0.5f) + hash01(i, 7.7f)) % 1f;
                    movers.add(sprites.smoke((int) (rise * 3.99f)), sx, groundY + rise * 5f, sz, 0.6f + rise * 1.2f, false);
                }
            }
        }
        for (Animal a : sim.getAnimals()) {
            if (a.dead || !inView((float) a.x, (float) a.y, 2f)) {
                continue;
            }
            float sc = (float) (0.5 * a.species.size * a.displayScale());
            boolean mir = (Math.sin(a.heading) - Math.cos(a.heading)) < 0;
            float gy = heightAt((float) a.x, (float) a.y);
            movers.add(sprites.animal(a.species, a.displayScale() > 0.9, a.shapeSeed, animFrame), (float) a.x, gy + 0.05f, (float) a.y, sc, mir);
            castShadow((float) a.x, gy, (float) a.y, 0.5f + 0.5f * sc, 1f);
        }
        int wf = (int) (System.currentTimeMillis() / 150) % 4;
        for (Npc n : sim.getNpcs()) {
            if (n.dead || !inView((float) n.x, (float) n.y, 2f)) {
                continue;
            }
            boolean mir = (Math.sin(n.heading) - Math.cos(n.heading)) < 0;
            float gy = heightAt((float) n.x, (float) n.y);
            movers.add(sprites.npc(n.group, n.armed, n.role == Npc.Role.FISHER, n.shapeSeed,
                    n.task, n.atWork, n.carrying, wf), (float) n.x, gy + 0.05f, (float) n.y, 1f, mir);
            castShadow((float) n.x, gy, (float) n.y, 0.35f, 1f);
            if (n.sick) {
                movers.add(sprites.sickMarker(), (float) n.x, gy + 2.2f, (float) n.y, 1f, false);
            }
        }
        for (float[] fe : festivals) {
            if (!inView(fe[0], fe[1], 6f)) {
                continue;
            }
            float ft = fe[2];
            float fg = heightAt(fe[0], fe[1]);
            float pulse = 0.6f + 0.4f * (float) Math.sin(ft * 4.0);
            moverShadows.addGlowDisc(fe[0], fg + 0.05f, fe[1], 3f * pulse, 1f, 0.85f, 0.4f, 0.22f);
            int sparks = 10;
            for (int k = 0; k < sparks; k++) {
                float ang = hash01(k, 3.3f) * 6.283f;
                float rr = hash01(k, 6.7f) * 2.2f;
                float rise = ((ft * 0.7f + hash01(k, 8.1f)) % 1f);
                float sx = fe[0] + (float) Math.cos(ang) * rr;
                float sz = fe[1] + (float) Math.sin(ang) * rr;
                movers.add(sprites.spark(k % 2), sx, fg + 0.4f + rise * 4f, sz, 0.5f * (1f - rise), false);
            }
        }

        if (traderActive && inView(traderX, traderZ, 2f)) {
            float ty = heightAt(traderX, traderZ);
            int tf = (int) (System.currentTimeMillis() / 180) % 3;
            movers.add(sprites.trader(tf), traderX, ty + 0.05f, traderZ, 1.1f, false);
            castShadow(traderX, ty, traderZ, 0.4f, 1f);
        }
        if (sageActive && inView(sageX, sageZ, 2f)) {
            float sy = heightAt(sageX, sageZ);
            int sf = (int) (System.currentTimeMillis() / 200) % 3;
            movers.add(sprites.sage(sf), sageX, sy + 0.05f, sageZ, 1.1f, false);
            moverShadows.addGroundDisc(sageX, sy + 0.02f, sageZ, 0.4f, SHADOW_ALPHA);
        }
        if (banditActive && inView(banditX, banditZ, 2f)) {
            float by = heightAt(banditX, banditZ);
            int bf = (int) (System.currentTimeMillis() / 160) % 3;
            movers.add(sprites.bandit(bf), banditX, by + 0.05f, banditZ, 1.1f, banditFacingLeft);
            moverShadows.addGroundDisc(banditX, by + 0.02f, banditZ, 0.4f, SHADOW_ALPHA);
        }
        boolean caravanMir = (Math.sin(caravanHeading) - Math.cos(caravanHeading)) < 0;
        if (caravanActive && inView(caravanX, caravanZ, 2f)) {
            float cy = heightAt(caravanX, caravanZ);
            int cf = (int) (System.currentTimeMillis() / 190) % 3;
            movers.add(sprites.caravan(cf), caravanX, cy + 0.05f, caravanZ, 1.15f, caravanMir);
            moverShadows.addGroundDisc(caravanX, cy + 0.02f, caravanZ, 0.5f, SHADOW_ALPHA);
        }

        boolean beeSeason = sim.seasonalWarmth() > 0.30;   // zima: ule zamkniete
        for (Bee be : sim.getBees()) {
            if (!beeSeason || !inView((float) be.x, (float) be.y, 1f)) {
                continue;
            }
            int dir8 = (int) Math.round(be.heading / (Math.PI / 4.0)) & 7;   // heading -> 8 rumbow
            float gy = heightAt((float) be.x, (float) be.y);
            movers.add(sprites.bee(animFrame, dir8), (float) be.x, gy + 0.4f, (float) be.y, 1f, false);
        }

        boolean birdSeason = sim.seasonalWarmth() > 0.32;   // zima: stada odlecialy
        for (Bird bd : sim.getBirds()) {
            if (!birdSeason || !inView((float) bd.x, (float) bd.y, 4f)) {
                continue;
            }
            boolean mir = (Math.sin(bd.heading) - Math.cos(bd.heading)) < 0;   // ta sama formula co fauna
            float gy = heightAt((float) bd.x, (float) bd.y);
            movers.add(sprites.bird(birdFrame), (float) bd.x, gy + (bd.perched ? 1.2f : 4.0f), (float) bd.y, 1f, mir);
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
            movers.add(sprites.spark(0), al[0], g2 + 4.2f + pulse * 0.4f, al[1], 0.7f * fade, false);
        }

        // PIORUN: pionowy slup rozjarzonego swiatla w punkcie uderzenia (krotki, intensywny)
        if (boltLeft > 0f) {
            float fl = boltLeft / 0.6f;
            float g0 = heightAt(boltX, boltZ);
            for (int h = 0; h < 12; h++) {
                float hy = h / 11f;
                float jitter = (float) Math.sin(h * 2.3 + System.nanoTime() * 1e-8) * 0.3f;   // zygzak
                moverShadows.addGlowDisc(boltX + jitter, g0 + hy * 16f, boltZ,
                        0.5f * (1f - hy * 0.4f), 0.9f, 0.95f, 1f, 0.8f * fl);
            }
            for (int i = 0; i < 6; i++) {   // iskry rozpryskujace u podstawy
                float ang = hash01(i, 4.1f) * 6.283f;
                movers.add(sprites.spark(1), boltX + (float) Math.cos(ang) * 1.2f * (1f - fl),
                        g0 + 0.3f, boltZ + (float) Math.sin(ang) * 1.2f * (1f - fl), 0.6f * fl, false);
            }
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
                for (int k = 0; k < 12; k++) {
                    float ang = hash01(k, 3.1f) * 6.283f;
                    float rr = hash01(k, 5.9f) * 3f;
                    float fall = ((pt * 0.5f + hash01(k, 7.3f)) % 1f);   // klosy opadaja z gory
                    float sx = cx + (float) Math.cos(ang) * rr;
                    float sz = cz + (float) Math.sin(ang) * rr;
                    moverShadows.addGlowDisc(sx, g0 + 4f - fall * 4f, sz, 0.25f * (1f - fall),
                            1f, 0.85f, 0.3f, 0.5f * (1f - fall) * pf);
                }
            }
        }

        // FORTYFIKACJA (moc Boga): szary pierscien walu obronnego + wznoszace sie iskry-kamienie
        if (fortifyLeft > 0f) {
            float ft = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, fortifyLeft / 3f);
            float cx = fortifyX, cz = fortifyZ;
            int seg = 36;
            float rad = 3.6f;
            for (int i = 0; i < seg; i++) {
                double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
                groundLine(cx + (float) Math.cos(a0) * rad, cz + (float) Math.sin(a0) * rad,
                        cx + (float) Math.cos(a1) * rad, cz + (float) Math.sin(a1) * rad,
                        0.30f, 0.62f, 0.60f, 0.55f, false, 0.16f);
            }
            int sparks = 14;
            for (int i = 0; i < sparks; i++) {
                double ang = i / (double) sparks * Math.PI * 2;
                float rise = ((ft * 0.8f + hash01(i, 4.6f)) % 1f);
                float sx = cx + (float) Math.cos(ang) * rad;
                float sz = cz + (float) Math.sin(ang) * rad;
                float sy = heightAt(sx, sz) + 0.3f + rise * 2.5f;
                moverShadows.addGlowDisc(sx, sy, sz, 0.3f * (1f - rise), 0.7f, 0.7f, 0.65f,
                        0.5f * (1f - rise) * intensity);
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
            for (int h = 0; h < 5; h++) {                       // slup swiatla wskazujacy z gory
                float hy = h / 4f;
                moverShadows.addGlowDisc(cx, g0 + 1.5f + hy * 4f, cz, 0.5f * (1f - hy * 0.5f),
                        1f, 0.9f, 0.35f, 0.4f * (1f - hy) * Math.min(1f, highlightLeft / 5f));
            }
        }

        // ROZKWIT: zielone iskry zyznosci opadaja jak listki nad odnowionym terenem
        if (bloomLeft > 0f) {
            float lt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, bloomLeft / 3f);
            int motes = Math.min(300, (int) (bloomR * bloomR * 1.5f));   // sufit: duzy pedzel nie topi FPS
            for (int i = 0; i < motes; i++) {
                float ang = hash01(i, 3.1f) * 6.283f;
                float rr = hash01(i, 6.4f) * bloomR;
                float mx = bloomX + (float) Math.cos(ang) * rr;
                float mz = bloomZ + (float) Math.sin(ang) * rr;
                float fall = ((lt * 0.5f + hash01(i, 8.2f)) % 1f);        // opadanie 1..0
                float my = heightAt(mx, mz) + 0.3f + (1f - fall) * 4.5f;
                float sway = (float) Math.sin(lt * 2.0 + i) * 0.4f;       // listki wiruja opadajac
                moverShadows.addGlowDisc(mx + sway, my, mz, 0.28f,
                        0.35f, 0.9f, 0.30f, 0.4f * intensity * fall);
            }
        }

        // PLAGA: Toksyczne, zielonkawe opary snujace sie nad ziemia
        if (plagueLeft > 0f) {
            float pt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, plagueLeft / 4.5f);
            int clouds = Math.min(300, (int) (plagueR * plagueR * 2.5f));
            for (int i = 0; i < clouds; i++) {
                float ang = hash01(i, 2.7f) * 6.283f;
                float rr = hash01(i, 5.4f) * plagueR;
                float px = plagueX + (float) Math.cos(ang) * rr;
                float pz = plagueZ + (float) Math.sin(ang) * rr;
                float rise = ((pt * 0.35f + hash01(i, 8.1f)) % 1f);
                float py = heightAt(px, pz) + 0.1f + rise * 3.0f;
                float sway = (float) Math.sin(pt * 1.5f + i) * 0.6f;
                moverShadows.addGlowDisc(px + sway, py, pz, 1.4f + rise * 0.5f,
                        0.45f, 0.75f, 0.25f, 0.40f * (1f - rise) * intensity);
            }
        }

        // BLOGOSLAWIENSTWO: slup cieplego swiatla + wznoszace sie iskry laski nad osada
        if (blessLeft > 0f) {
            float bt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, blessLeft / 4f);
            float bgy = heightAt(blessX, blessZ);
            for (int h = 0; h < 6; h++) {   // pionowy slup jasnych dyskow
                float hy = h / 5f;
                moverShadows.addGlowDisc(blessX, bgy + 0.05f + hy * 7f, blessZ,
                        (blessR * 0.6f) * (1f - hy * 0.5f), 1f, 0.92f, 0.55f,
                        0.28f * (1f - hy) * intensity);
            }
            int sparks = Math.min(200, (int) (blessR * blessR));
            for (int i = 0; i < sparks; i++) {   // iskry laski wznosza sie i migocza
                float ang = hash01(i, 3.7f) * 6.283f;
                float rr = hash01(i, 6.2f) * blessR;
                float sx = blessX + (float) Math.cos(ang) * rr;
                float sz = blessZ + (float) Math.sin(ang) * rr;
                float rise = ((bt * 0.6f + hash01(i, 8.3f)) % 1f);
                float sy = heightAt(sx, sz) + 0.3f + rise * 5.5f;
                float bl = 0.5f + 0.5f * (float) Math.sin(bt * 6.0 + i);
                movers.add(sprites.spark(1), sx, sy, sz, 0.4f + 0.2f * bl, false);
            }
        }

        // POZAR (pedzel Boga): plomienie i dym w promieniu, gasnace przez ~3.5 s
        if (fireLeft > 0f) {
            float et = (System.currentTimeMillis() % 1000000L) / 1000f;
            float intensity = Math.min(1f, fireLeft / 3.5f);
            int flames = Math.min(300, (int) (fireR * fireR * 1.2f));
            for (int i = 0; i < flames; i++) {
                float ang = hash01(i, 2.2f) * 6.283f;
                float rr = hash01(i, 5.1f) * fireR;
                float fx2 = fireX + (float) Math.cos(ang) * rr;
                float fz2 = fireZ + (float) Math.sin(ang) * rr;
                float g2 = heightAt(fx2, fz2);
                float rise = ((et * 1.4f + hash01(i, 7.7f)) % 1f);
                if (rise < 0.55f) {   // jezyk ognia
                    moverShadows.addGlowDisc(fx2, g2 + 0.05f + rise * 1.5f, fz2,
                            0.5f * (1f - rise), 1f, 0.5f + 0.3f * rise, 0.12f, 0.55f * intensity);
                } else {              // dym u gory
                    movers.add(sprites.smoke((int) ((rise - 0.55f) / 0.45f * 3.99f)),
                            fx2, g2 + 1.2f + rise * 3f, fz2, 0.6f + rise, false);
                }
            }
        }

        // ZALOBA: powolne slupy dymu i opadajacy zarzacy popiol nad upadla osada
        if (mournLeft > 0f) {
            float mt = (System.currentTimeMillis() % 1000000L) / 1000f;
            float baseY = heightAt(mournX, mournZ);
            for (int i = 0; i < 5; i++) {
                float bx = mournX - 3f + hash01(i, 2.1f) * 6f;
                float bz = mournZ - 3f + hash01(i, 7.3f) * 6f;
                float col = ((mt * 0.5f + hash01(i, 3.3f)) % 1f);   // wznoszenie 0..1
                int sf = (int) (col * 3.99f);
                float sx = bx + (float) Math.sin(mt * 0.6 + i) * 0.6f;
                movers.add(sprites.smoke(Math.min(3, sf)),
                        sx, baseY + 0.5f + col * 6.5f, bz, 0.7f + col * 1.4f, false);
            }
            for (int i = 0; i < 8; i++) {
                float ac = ((mt * 0.7f + hash01(i, 5.5f)) % 1f);    // opadanie 1..0
                float ax = mournX - 3f + hash01(i, 8.8f) * 6f + (float) Math.sin(mt + i) * 0.5f;
                float az = mournZ - 3f + hash01(i, 1.4f) * 6f;
                movers.add(sprites.ash(), ax, baseY + 0.4f + (1f - ac) * 4f, az, 0.8f, false);
            }
        }

        // fajerwerki: rakieta w gore, potem kula iskier opadajacych grawitacyjnie + blysk luny na ziemi
        for (float[] f : fireworks) {
            float t = f[2] / FW_LIFE;
            float groundY = heightAt(f[0], f[1]);
            float apexY = groundY + 8.5f;
            int hue = (int) f[3];
            if (t < FW_LAUNCH) {
                float k = t / FW_LAUNCH;
                movers.add(sprites.spark(hue), f[0], groundY + 1.5f + k * 7f, f[1], 0.45f, false);
            } else {
                float tb = (t - FW_LAUNCH) / (1f - FW_LAUNCH);
                float r = tb * 3.0f;
                float scale = Math.max(0.12f, 0.95f * (1f - tb));
                for (int k = 0; k < 12; k++) {
                    float a = (float) (k * 0.5236f + f[4]);
                    float e = -0.25f + 1.15f * (((k * 5 + (int) (f[4] * 10)) % 12) / 11f);
                    float px = f[0] + (float) (Math.cos(a) * Math.cos(e)) * r;
                    float pz = f[1] + (float) (Math.sin(a) * Math.cos(e)) * r;
                    float py = apexY + (float) Math.sin(e) * r - 3.2f * tb * tb;
                    movers.add(sprites.spark(hue), px, py, pz, scale, false);
                }
                if (tb < 0.25f) {   // blysk rozswietla ziemie pod rozblyskiem
                    float k2 = 1f - tb / 0.25f;
                    moverShadows.addGlowDisc(f[0], groundY + 0.04f, f[1], 4.5f,
                            1.0f, 0.85f, 0.55f, 0.30f * k2);
                }
            }
        }

        // skaczace ryby: parabola nad woda + plusk (rozszerzajacy sie jasny krag) przy wejsciu i wyjsciu
        for (float[] j : fishJumps) {
            if (!inView(j[0], j[1], 2f)) {
                continue;
            }
            float t = j[2] / FISH_JUMP_LIFE;
            float baseY = heightAt(j[0], j[1]) + 0.02f;
            float arc = (float) Math.sin(Math.PI * t) * 1.3f;
            int fr = t < 0.33f ? 0 : (t < 0.66f ? 1 : 2);
            movers.add(sprites.fish(fr), j[0], baseY + 0.12f + arc, j[1], 0.9f, j[3] < 0);
            if (t < 0.18f || t > 0.80f) {
                float k = t < 0.18f ? (1f - t / 0.18f) : ((t - 0.80f) / 0.20f);
                moverShadows.addGlowDisc(j[0], baseY + 0.03f, j[1],
                        0.22f + 0.45f * (1f - k), 0.85f, 0.92f, 1.0f, 0.30f * k);
            }
        }

        for (Tribe t : sim.getTribes()) {
            // PALISADA: pierscien fortyfikacji ZA ogniskami wartowniczymi (mury osadzone w progresji 1-5)
            if (t.fortLevel > 0 && t.granary != null) {
                float cx = t.granary.x + 0.5f, cz = t.granary.y + 0.5f;
                if (inView(cx, cz, 10f)) {
                    int segs = 10 + t.fortLevel * 2;                     // gestosc pierscienia z poziomem
                    float prad2 = 7.5f;                                   // tuz za ogniami (6.8)
                    float gap = (float) Math.atan2(inlandSignZ(t), inlandSignX(t));   // brama od strony ladu
                    for (int i = 0; i < segs; i++) {
                        float ang = (float) (i * Math.PI * 2 / segs);
                        float dAng = Math.abs(normAng(ang - gap));
                        if (dAng < 0.35f) {
                            continue;                                     // przerwa bramna
                        }
                        float px = cx + (float) Math.cos(ang) * prad2;
                        float pz = cz + (float) Math.sin(ang) * prad2;
                        if (!inView(px, pz, 2f)) {
                            continue;
                        }
                        float py = heightAt(px, pz);
                        movers.add(sprites.palisade(t.fortLevel, t.id * 31L + i),
                                px, py + 0.05f, pz, 1.0f, Math.sin(ang) < 0);
                    }
                }
            }
            if (t.leader != null && !t.leader.dead
                    && inView((float) t.leader.x, (float) t.leader.y, 2f)) {
                float lx = (float) t.leader.x, lz = (float) t.leader.y;
                // Korona nie ma animacji, więc wywołujemy po prostu crown()
                movers.add(sprites.crown(), lx, heightAt(lx, lz) + 2.3f, lz, 1f, false);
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
            // Usunięto błędny przecinek na końcu i dodano animFrame do flagi
            movers.add(sprites.flag(t.id, animFrame), gx, heightAt(gx, gz) + 2.0f, gz, 1f, false);
        }

        // TORNADO: Gęsta, wirująca kolumna zniszczenia z latającym gruzem
        if (sim.tornadoActive) {
            float tx = sim.tornadoX, tz = sim.tornadoZ;
            float gy = heightAt(tx, tz);
            float t = (System.currentTimeMillis() % 1000000L) / 1000f;

            // Rysowanie leja (kompilowanego z ułożonych na sobie dysków)
            int segments = 18;
            for (int i = 0; i < segments; i++) {
                float h = i / (float) (segments - 1);
                float y = gy + h * 16.0f; // wysokość do 16 jednostek
                float radius = 0.8f + h * 3.0f; // rozszerza się ku górze
                float swirl = t * 6.0f + i * 0.4f; // prędkość wirowania

                // Przesunięcie dla efektu spirali
                float ox = (float) Math.cos(swirl) * radius * 0.3f;
                float oz = (float) Math.sin(swirl) * radius * 0.3f;

                float alpha = 0.85f - h * 0.4f;
                // Ciemnoszare chmury wiru
                moverShadows.addGlowDisc(tx + ox, y, tz + oz, radius, 0.35f, 0.35f, 0.4f, alpha);
                // Jasniejszy rdzeń
                moverShadows.addGlowDisc(tx + ox, y, tz + oz, radius * 0.5f, 0.5f, 0.5f, 0.55f, alpha * 0.8f);
            }

            // Latające szczątki (używamy sprite'a popiołu "ash" jako latającego gruzu)
            for (int i = 0; i < 12; i++) {
                double ang = t * 4.0 + i * 0.523; // ok. 30 stopni odstępu
                float r = 1.5f + (i % 4);
                float dx = (float) Math.cos(ang) * r;
                float dz = (float) Math.sin(ang) * r;
                float dy = ((t * 2.0f + i) % 5.0f); // Fale lecące w górę
                movers.add(sprites.ash(), tx + dx, gy + dy, tz + dz, 0.7f, false);
            }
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
            for (int h = 0; h < 7; h++) {
                float hy = h / 6f;
                moverShadows.addGlowDisc((float) p.x, g0 + 1f + hy * 9f, (float) p.y,
                        (1.3f - hy * 0.8f) * pulse, 1f, 0.95f, 0.70f,
                        0.18f * (1f - hy * 0.7f) * (float) p.fervour);
            }
        }

        movers.apply(entityGeom);
        moverShadows.apply(entityShadowGeom);

        buildPaths();
        buildDiplomacyLines();
        drawMoraleRings();
        drawBrushPreview();

        overlay.apply(overlayGeom);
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
                        0.14f, r, g, 0.18f, false, 0.12f);
            }
            // PALISADA: sluppy wala obronnego wokol osady - ich liczba rosnie z fortLevel (0-5)
            int fort = Math.max(0, Math.min(5, t.fortLevel));
            if (fort > 0) {
                int posts = 6 + fort * 4;                        // gestsza palisada = wyzsza obrona
                float prad = 4.1f;
                for (int i = 0; i < posts; i++) {
                    double a = i / (double) posts * Math.PI * 2;
                    float px = cx + (float) Math.cos(a) * prad;
                    float pz = cz + (float) Math.sin(a) * prad;
                    float py = heightAt(px, pz);
                    moverShadows.addGlowDisc(px, py + 0.25f, pz, 0.22f, 0.55f, 0.48f, 0.35f, 0.5f);
                    moverShadows.addGlowDisc(px, py + 0.6f, pz, 0.16f, 0.60f, 0.52f, 0.38f, 0.4f);
                }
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

    /**
     * Sciezki/uliczki: kazda budowla polaczona z centrum osady L-ksztaltem
     * wzdluz siatki.
     */
    private void buildPaths() {
        List<Tribe> ts = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                ts.add(t);   // martwe osady bez uliczek
            }
        }
        for (Building b : sim.getBuildings()) {
            if (!inView(b.x + 0.5f, b.y + 0.5f, 30f)) {
                continue;   // uliczki poza kadrem kosztowaly tyle samo co widoczne
            }
            Tribe home = null;
            double bd = 30;
            for (Tribe t : ts) {
                double d = Math.hypot(b.x - t.homeX, b.y - t.homeY);
                if (d < bd) {
                    bd = d;
                    home = t;
                }
            }
            if (home == null) {
                continue;
            }
            float cx = (float) home.homeX, cz = (float) home.homeY;
            float bx = b.x + 0.5f, bz = b.y + 0.5f;
            // szerszy, jasniejszy i WYZEJ nad gruntem - przy 0.10 trakt tonal w kazdym zboczu
            groundLine(cx, cz, bx, cz, 0.8f, 0.58f, 0.48f, 0.34f, false, 0.20f); // odcinek wzdluz x
            groundLine(bx, cz, bx, bz, 0.8f, 0.58f, 0.48f, 0.34f, false, 0.20f); // odcinek wzdluz z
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
                        0.30f, r, g, bl, hostile, 0.14f);
            }
        }
    }

    private void groundLine(float x0, float z0, float x1, float z1, float w, float r, float g, float b, boolean dashed, float yOff) {
        float dist = (float) Math.hypot(x1 - x0, z1 - z0);
        int seg = Math.max(2, Math.min(60, (int) (dist * 0.7f)));   // dosc gesto, by lezec na zboczu
        for (int i = 0; i < seg; i++) {
            if (dashed && (i % 2 == 1)) {
                continue;
            }
            float t0 = i / (float) seg, t1 = (i + 1) / (float) seg;
            float ax = x0 + (x1 - x0) * t0, az = z0 + (z1 - z0) * t0;
            float bx = x0 + (x1 - x0) * t1, bz = z0 + (z1 - z0) * t1;
            overlay.addGroundQuad(ax, heightAt(ax, az) + yOff, az, bx, heightAt(bx, bz) + yOff, bz, w, r, g, b, 1f);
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
        terrainGeom.removeFromParent();
        entityGeom.removeFromParent();
        overlayGeom.removeFromParent();
        entityShadowGeom.removeFromParent();
        for (int c = 0; c < nChunks; c++) {
            chunkGeom[c].removeFromParent();
            chunkShadowGeom[c].removeFromParent();
        }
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
            float nx2 = -dz / len * w * 0.5f, nz2 = dx / len * w * 0.5f;
            ensure(4, 6);
            int va  = putV(x0 + nx2, y0, z0 + nz2, r, g, b, a);
            int vb = putV(x1 + nx2, y1, z1 + nz2, r, g, b, a);
            int vc = putV(x1 - nx2, y1, z1 - nz2, r, g, b, a);
            int vd = putV(x0 - nx2, y0, z0 - nz2, r, g, b, a);
            idx[iCount++] = va;
            idx[iCount++] = vb;
            idx[iCount++] = vc;
            idx[iCount++] = va;
            idx[iCount++] = vc;
            idx[iCount++] = vd;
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

    /**
     * Wywołuje uderzenie meteorytu w danym punkcie.
     */
    public void meteorAt(float x, float z, float radius) {
        this.meteorX = Math.max(0, Math.min(gw, x));
        this.meteorZ = Math.max(0, Math.min(gh, z));
        this.meteorR = radius; // ZAPAMIĘTUJEMY PROMIEŃ
        this.meteorLeft = 2.5f; // Efekt trwa 2.5 sekundy
    }

    /**
     * Czy punkt jest w kadrze (z marginesem)? Test w OSIACH EKRANU rzutu
     * izometrycznego: pozioma osi ekranu ~ (x - z), pionowa ~ (x + z).
     * Prostokat w swiecie bylby zly - kadr izo to romb, wiec rogi ekranu
     * wypadalyby poza test i byty znikalyby na brzegach.
     */
    private boolean inView(float x, float z, float margin) {
        return x >= viewMinX - margin && x <= viewMaxX + margin
                && z >= viewMinZ - margin && z <= viewMaxZ + margin;
    }

    /**
     * Wyznacza prostokat swiata widoczny w kadrze: promienie przez 4 rogi
     * ekranu przeciete z plaszczyznami y=0, y=MAX_RELIEF i y=25 (wysokie
     * sprite'y: ptaki, slup Pomnika). Dokladne dla dowolnego kata kamery i
     * zoomu - liczone raz na klatke.
     */
    private void computeViewBounds() {
        com.jme3.renderer.Camera cam = app.getCamera();
        float w = cam.getWidth(), h = cam.getHeight();
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE;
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
            }
        }
        viewMinX = minX;
        viewMaxX = maxX;
        viewMinZ = minZ;
        viewMaxZ = maxZ;
    }

    /**
     * Normalizacja kata do [-PI, PI].
     */
    private static float normAng(float a) {
        while (a > Math.PI) {
            a -= (float) (Math.PI * 2);
        }
        while (a < -Math.PI) {
            a += (float) (Math.PI * 2);
        }
        return a;
    }

    private float inlandSignX(Tribe t) {
        return (float) Math.cos(hash01(t.id, 7.3f) * Math.PI * 2);   // stala per osada
    }

    private float inlandSignZ(Tribe t) {
        return (float) Math.sin(hash01(t.id, 7.3f) * Math.PI * 2);
    }

    /**
     * Kierunek i dlugosc cienia wg pozycji slonca: rano dlugi ku zachodowi, w
     * poludnie krotki pod obiektem, wieczorem dlugi ku wschodowi.
     */
    private float sunAngle() {
        double t = sim.timeOfDay();                 // 0..1, 0.25 = wschod, 0.75 = zachod
        return (float) ((t - 0.25) * Math.PI * 2);  // slonce wedruje po nieboskonie
    }

    private float sunLength() {
        double day = sim.daylight();                             // 0 noc .. 1 poludnie
        return (float) (0.35 + 2.2 * Math.max(0.0, 1.0 - day));  // nisko = dlugi cien
    }

    /**
     * Cien rzucany: lancuch dyskow ciagnacy sie od stop obiektu w strone
     * przeciwna do slonca. Zastepuje plaski dysk pod sprite'em - to on osadza
     * plaska sylwetke w scenie 3D.
     */
    private void castShadow(float x, float gy, float z, float rad, float alphaMul) {
        float day = (float) sim.daylight();
        float a = SHADOW_ALPHA * alphaMul * (0.25f + 0.75f * day);   // noca cienie zanikaja
        if (a < 0.02f) {
            return;
        }
        float ang = sunAngle();
        float len = sunLength() * rad;
        float dx = (float) Math.cos(ang) * len, dz = (float) Math.sin(ang) * len;
        int steps = len > rad * 1.2f ? 4 : 2;                         // dluzszy cien = wiecej ogniw
        for (int i = 0; i < steps; i++) {
            float t = i / (float) (steps - 1);
            float px = x + dx * t, pz = z + dz * t;
            float pr = rad * (1f - 0.55f * t);                         // zweza sie ku koncowi
            moverShadows.addGroundDisc(px, heightAt(px, pz) + 0.02f, pz, pr, a * (1f - 0.5f * t));
        }
    }

    /**
     * Wysokosc duszy nad gruntem - przyspiesza ku gorze, bez sufitu.
     */
    private static float soulRise(float age) {
        return age * age * 1.6f + age * 2.2f;
    }

    /**
     * Kolor kafla zapisany WPROST do tablicy - bez tworzenia ColorRGBA.
     */
    private void tileColorInto(int x, int z, float snow, float[] out, int off) {
        Biome b = world.biomeAt(x, z);
        ColorRGBA green = b.color;
        double soil = world.soilAt(x, z);
        if ((b != Biome.GRASS && b != Biome.FOREST) || soil <= 0) {
            out[off] = green.r;
            out[off + 1] = green.g;
            out[off + 2] = green.b;
            return;
        }
        float frac = (float) Math.max(0, Math.min(1, world.grassAt(x, z) / soil));
        float br = green.r * 1.35f, bg = green.g * 1.25f, bb = green.b;
        out[off] = br + (green.r - br) * frac;
        out[off + 1] = bg + (green.g - bg) * frac;
        out[off + 2] = bb + (green.b - bb) * frac;
        if (snow > 0) {
            out[off] += (SNOW_COLOR.r - out[off]) * snow;
            out[off + 1] += (SNOW_COLOR.g - out[off + 1]) * snow;
            out[off + 2] += (SNOW_COLOR.b - out[off + 2]) * snow;
        }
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
