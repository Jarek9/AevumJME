package pl.aevum;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.ScreenshotAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.system.AppSettings;

import com.simsilica.lemur.Axis;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Command;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.FillMode;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.component.BoxLayout;
import com.simsilica.lemur.event.MouseAppState;

import pl.aevum.audio.Soundscape;
import pl.aevum.i18n.I18n;
import pl.aevum.npc.Npc;
import pl.aevum.render.RenderAppState;
import pl.aevum.render.solid.Quality;
import pl.aevum.sim.Achievement;
import pl.aevum.sim.Building;
import pl.aevum.sim.Flora;
import pl.aevum.sim.Resource;
import pl.aevum.sim.ResourceNode;
import pl.aevum.sim.Simulation;
import pl.aevum.sim.SimulationAppState;
import pl.aevum.sim.Species;
import pl.aevum.sim.Tech;
import pl.aevum.sim.Tribe;
import pl.aevum.world.Biome;

import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import pl.aevum.sim.Prayer;
import pl.aevum.sim.Scenario;
import pl.aevum.ui.Scale;
import pl.aevum.ui.Skin;
import pl.aevum.ui.Type;

public class AevumApp extends SimpleApplication implements ActionListener {

    private int saveSlot = 1;   // sloty zapisu 1-3 + AUTO, F6 przelacza
    private float autosaveTimer = AUTOSAVE_INTERVAL;
    private static final float AUTOSAVE_INTERVAL = 180f;   // autozapis co 3 min (do slotu AUTO)
    private static final ColorRGBA HEADER_COLOR = new ColorRGBA(1f, 0.84f, 0.4f, 1f);

    private boolean fullscreen = true;
    private int winW = 1280, winH = 720;
    private float displayCooldown = 0f;
    private float fpsAvg = 60f;
    private float titleTimer = 0f;

    private Container helpPanel;
    private Container welcomePanel;   // powitanie z celem gry (raz na sesje)
    private boolean welcomeShown;     // czy pokazano juz powitanie w tej sesji
    private boolean showHelp;
    private Locale uiLocale = Locale.ENGLISH;   // domyslny jezyk UI (L / panel G przelacza)
    private final java.util.prefs.Preferences prefs = java.util.prefs.Preferences.userNodeForPackage(AevumApp.class);

    // ----- tryb Boga -----
    private enum Brush {
        WOLF, DEER, SHEEP, HARE, TREE, BERRY, MUSHROOM, FLOWER, HERB, STONE, GOLD, ERASE,
        WATER, GRASS, FOREST, SAND, INSPECT, FIRE, QUAKE, BLESS, BLOOM, BOLT, FORTIFY, PLAGUE,
        METEOR, TORNADO
    }
    private Container godPanel;
    private boolean showGod;
    private float godPanelTopY;
    private float godPanelRightX;  // prawa krawedz panelu (filtr klikniec, panel w lewym rogu)
    private Brush selectedBrush;
    private float exitArmTimer;   // ESC na pustym ekranie: drugie ESC w ciagu 3 s zamyka gre
    // paski dokowane (G = dol, H = prawo) + wysuwane sekcje (flyout)
    private Container[] godSections;
    private Button[] godTabs;
    private Container godFlyout;
    private int godOpen = -1;
    private float godBarTopY, godFlyoutTopY, godFlyoutLeftX, godFlyoutRightX;
    private Container[] helpSections;
    private Button[] helpTabs;
    private Label helpTitle;
    private int helpOpen = -1;
    private float helpBarLeftX, helpBarRightX, helpBarTopY, helpBarBottomY, helpFlyoutLeftX, helpFlyoutTopY;
    private int brushRadius = 2;
    private Label brushLabel, brushDesc, radiusLabel, vegLabel, dayLabel, seasonLabel, capLabel, volLabel, musLabel, gfxLabel, scaleLabel, goalLabel, limitLabel;

    private double vegMul = 1.0, dayLen = 150, seasonSev = 1.0, animalCap = 1.0;
    private double musMul = Math.max(0.0, Math.min(1.5, prefs.getDouble("music", 1.0)));   // glosnosc samej muzyki wzgledem reszty, zapamietana
    private double volMul = Math.max(0.0, Math.min(2.5, prefs.getDouble("volume", 1.0)));   // mnoznik glosnosci (1.0 = domyslna), zapamietany
    private int worldSize = 384;   // 256 / 384 / 512 - obowiazuje od nastepnego F8
    private int victoryGoal = 50;  // prog populacyjny zwyciestwa (regulowany)
    private int dayLimit = 0;      // limit dni na zwyciestwo (0 = tryb swobodny, bez zegara)
    private int difficulty = 1;    // 0 Spokojny, 1 Klasyczny, 2 Trudny, 3 Maraton
    private boolean statsOn;       // widok statystyk silnika (F3)
    private final java.util.List<Container> animatingPanels = new java.util.ArrayList<>();
    private static final float UI_ANIM_SPEED = 10.0f;
    private int lastSeason = -1;   // ostatnia pora roku (dzwon przy zmianie)

    // przebudowa terenu po pociagnieciu pedzlem (batch, zeby nie odswiezac co klikniecie)
    private boolean terrainDirty;
    private float terrainTimer;
    private static final float TERRAIN_REBUILD_DELAY = 0.35f;

    private Container victoryBanner;
    private boolean bannerShown;
    private float victoryTimer;

    // Lupa: panel inspekcji osady (lewy dolny rog)
    private Container inspectPanel;
    private int inspectTribeId = -1;
    private float inspectTimer;
    private float inspectTopY, inspectLeftX;    // obrys panelu (filtr klikniec)

    // HUD celu gry + kronika zdarzen (prawy gorny rog, klawisz O)
    private Container hudPanel;
    private boolean showHud = true;
    private boolean hudStatusOpen = true, hudLeaderOpen = true, hudEventsOpen = true;   // stan zwiniecia sekcji HUD (trwaly miedzy przebudowami co 1 s)
    private Container overviewPanel;   // przeglad wszystkich osad (klawisz B)
    private int worldEra = -1;         // aktualny wiek swiata (indeks progu populacji)
    private float hudTimer;
    private float hudLeftX, hudBottomY;   // obrys HUD (filtr klikniec - kronika ma przyciski)

    private boolean showDiplomacy = true;
    private boolean showTech = true;

    // tryb foto (F10): schowaj caly interfejs, przywroc dokladnie ten sam uklad
    private boolean inTitle;          // ekran tytulowy: swiat w tle na pauzie, klawisze gry zablokowane
    private TitleScreen titleScreen;
    private boolean uiHidden;
    private boolean savedHelp, savedGod, savedHud, savedMap, savedLabels;
    private static final int HUD_EVENTS = 6;
    /** Kronika od poczatku sesji: symulacja pamieta tylko trzydziesci ostatnich zdarzen. */
    private final List<Simulation.GameEvent> annals = new ArrayList<>();
    private static final int ANNALS = 400, ANNALS_PAGE = 16;
    private Container annalsPanel;
    private int annalsPage;
    private boolean annalsDeeds;     // zakladka osiagniec zamiast kroniki
    /** Gracz wybral gre dalej po zwyciestwie: plansza juz nie wraca. */
    private boolean playOn;
    private Tribe endTribe;          // zwyciezca, albo null po przegranej
    private boolean endWon;
    private Simulation.GameEvent lastSeenEvent;   // znacznik: co juz zagrano (lista rotuje, licznik by pekl)

    // krotki komunikat zwrotny edytora (limit/zly kafel)
    private Container toastPanel;
    /** Komunikaty widoczne naraz, najnowszy na dole. */
    private final List<Note> notes = new ArrayList<>();
    private static final int NOTES = 3;

    private static final class Note {
        final String text;
        final ColorRGBA color;
        float left;

        Note(String text, ColorRGBA color) {
            this.text = text;
            this.color = color;
        }
    }
    private static final float TOAST_DURATION = 3.5f;

    private int cycleTribeId = -1;   // ostatnio ogladana osada (klawisze , .)
    private int rankIdx = -1;        // pozycja w rankingu kandydatow (Shift+TAB)
    private boolean shiftHeld;       // stan klawisza Shift (modyfikator TAB)
    private int powersUsed;          // licznik boskich interwencji (statystyki konca)
    private Label godTitleLabel;
    private double pendingSeaLevel = 0.0;   // poziom morza nastepnego swiata (ustawiany przez scenariusz)
    private boolean hudPrayersOpen = true;
    private Container hoverPanel;
    private boolean showTooltips = true;
    private float hoverTimer;
    private Container licensePanel;
    private java.util.List<String> licenseLines;
    private int licensePage;
    private static final int LICENSE_ROWS = 26;
    private boolean displayPending;
    private boolean inspectBuildOpen = true;
    private boolean inspectTechOpen = true;
    private Container quitPanel;

    public static void main(String[] args) {
        AevumApp app = new AevumApp();
        AppSettings settings = new AppSettings(true);
        settings.setTitle(I18n.get(TitleScreen.TITLE));
        DisplayMode dm = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDisplayMode();
        settings.setResolution(dm.getWidth(), dm.getHeight());
        settings.setFullscreen(true);
        settings.setFrameRate(60);
        settings.setGammaCorrection(false);
        settings.setSamples(Quality.now() == Quality.LOW ? 0 : 4);   // wygladzanie krawedzi bryl; niska jakosc (po restarcie) bez niego
        try {   // ikona okna gry - jME bierze ja z AppSettings, nie z jpackage
            settings.setIcons(new java.awt.image.BufferedImage[]{
                javax.imageio.ImageIO.read(AevumApp.class.getResourceAsStream("/Interface/AOW128.png")),
                javax.imageio.ImageIO.read(AevumApp.class.getResourceAsStream("/Interface/AOW32.png"))
            });
        } catch (Exception ignored) {
            // brak pliku ikony nie moze blokowac startu gry
        }
        app.setSettings(settings);
        app.setShowSettings(false);
        app.setPauseOnLostFocus(false);   // symulacja idzie dalej po alt-tabie; przy pauzie
        app.start();                      // stoi tez displayCooldown i F11 przestaje reagowac
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);
        setDisplayStatView(false);
        setDisplayFps(false);

        GuiGlobals.initialize(this);
        Scale.fit(cam.getWidth(), cam.getHeight());
        guiNode.setLocalScale(Scale.now(), Scale.now(), 1f);
        Skin.install(assetManager);   // wyglad, kroj i rozmiar liter wszystkich paneli - jedno zrodlo prawdy

        // wczytaj zapamietany jezyk UI (preferencja miedzy sesjami)
        // The first time it speaks as the computer does, if it can.
        String savedLang = prefs.get("uiLang", Locale.getDefault().getLanguage());
        for (Locale l : LOCALES) {
            if (l.getLanguage().equals(savedLang)) {
                uiLocale = l;
                I18n.setLocale(l);
                break;
            }
        }

        MouseAppState mouseState = stateManager.getState(MouseAppState.class);
        if (mouseState != null) {
            mouseState.removeCollisionRoot(getViewPort());
        }

        viewPort.setBackgroundColor(new ColorRGBA(0.05f, 0.06f, 0.08f, 1.0f));

        stateManager.attach(new SimulationAppState());
        stateManager.attach(new RenderAppState());
        // PrintScreen -> PNG w katalogu danych gracza; numer z zegara, bo liczenie od zera nadpisywalo starsze
        stateManager.attach(new ScreenshotAppState(dataDir().getAbsolutePath() + java.io.File.separator,
                System.currentTimeMillis() / 1000L));
        inputManager.addMapping("shot_note", new KeyTrigger(KeyInput.KEY_SYSRQ));
        inputManager.addListener((com.jme3.input.controls.ActionListener) (name, pressed, tpf) -> {
            if (!pressed) {                      // po zdjeciu, zeby napis sie na nie nie zalapal
                showToast(I18n.get("msg.shot", dataDir().getAbsolutePath()), TOAST_OK);
            }
        }, "shot_note");

        inputManager.deleteMapping(SimpleApplication.INPUT_MAPPING_EXIT);
        // jME domyslnie trzyma F5 (pokaz/ukryj panel statystyk silnika) - zwalniamy pod zapis gry
        if (inputManager.hasMapping(SimpleApplication.INPUT_MAPPING_HIDE_STATS)) {
            inputManager.deleteMapping(SimpleApplication.INPUT_MAPPING_HIDE_STATS);
        }
        if (inputManager.hasMapping(SimpleApplication.INPUT_MAPPING_EXIT)) {
            inputManager.deleteMapping(SimpleApplication.INPUT_MAPPING_EXIT);   // ESC nie zamyka juz gry
        }
        inputManager.addMapping("ui_back", new KeyTrigger(KeyInput.KEY_ESCAPE));   // ESC = cofnij o krok
        inputManager.addMapping("toggle_fullscreen", new KeyTrigger(KeyInput.KEY_F11));   // F11 = okno <-> pelny ekran
        inputManager.addMapping("toggle_help", new KeyTrigger(KeyInput.KEY_H));
        inputManager.addMapping("toggle_god", new KeyTrigger(KeyInput.KEY_G));
        inputManager.addMapping("new_world", new KeyTrigger(KeyInput.KEY_F8));
        inputManager.addMapping("save_game", new KeyTrigger(KeyInput.KEY_F5));
        inputManager.addMapping("load_game", new KeyTrigger(KeyInput.KEY_F9));
        inputManager.addMapping("cycle_slot", new KeyTrigger(KeyInput.KEY_F6));
        inputManager.addMapping("export_chronicle", new KeyTrigger(KeyInput.KEY_F7));
        inputManager.addMapping("toggle_stats", new KeyTrigger(KeyInput.KEY_F3));
        inputManager.addMapping("toggle_mute", new KeyTrigger(KeyInput.KEY_M));
        inputManager.addMapping("toggle_lang", new KeyTrigger(KeyInput.KEY_L));
        inputManager.addMapping("toggle_hud", new KeyTrigger(KeyInput.KEY_O));
        inputManager.addMapping("toggle_overview", new KeyTrigger(KeyInput.KEY_B));
        inputManager.addMapping("toggle_fx", new KeyTrigger(KeyInput.KEY_P));
        inputManager.addMapping("toggle_map", new KeyTrigger(KeyInput.KEY_N));
        inputManager.addMapping("pause_sim", new KeyTrigger(KeyInput.KEY_SPACE));
        inputManager.addMapping("speed_1", new KeyTrigger(KeyInput.KEY_1));
        inputManager.addMapping("speed_2", new KeyTrigger(KeyInput.KEY_2));
        inputManager.addMapping("speed_4", new KeyTrigger(KeyInput.KEY_3));
        inputManager.addMapping("toggle_ui", new KeyTrigger(KeyInput.KEY_F10));
        inputManager.addMapping("follow_npc", new KeyTrigger(KeyInput.KEY_F));
        inputManager.addMapping("radius_dec", new KeyTrigger(KeyInput.KEY_LBRACKET));
        inputManager.addMapping("radius_inc", new KeyTrigger(KeyInput.KEY_RBRACKET));
        inputManager.addMapping("jump_best", new KeyTrigger(KeyInput.KEY_TAB));
        inputManager.addMapping("mod_shift", new KeyTrigger(KeyInput.KEY_LSHIFT), new KeyTrigger(KeyInput.KEY_RSHIFT));
        inputManager.addMapping("cycle_prev", new KeyTrigger(KeyInput.KEY_COMMA));
        inputManager.addMapping("cycle_next", new KeyTrigger(KeyInput.KEY_PERIOD));
        inputManager.addMapping("god_click", new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        inputManager.addMapping("god_cancel", new MouseButtonTrigger(MouseInput.BUTTON_RIGHT));
        inputManager.addMapping("toggle_diplo", new KeyTrigger(KeyInput.KEY_K));
        inputManager.addMapping("toggle_tips", new KeyTrigger(KeyInput.KEY_T));
        inputManager.addMapping("speed_dev", new KeyTrigger(KeyInput.KEY_0));
        inputManager.addListener(this, "ui_back", "toggle_fullscreen", "toggle_help",
                "toggle_god", "new_world", "save_game", "load_game", "cycle_slot", "export_chronicle",
                "toggle_mute", "toggle_lang", "toggle_stats",
                "toggle_hud", "toggle_overview", "toggle_fx", "toggle_map", "pause_sim", "speed_1", "speed_2", "speed_4",
                "toggle_ui", "follow_npc", "radius_dec", "radius_inc", "jump_best",
                "cycle_prev", "cycle_next", "mod_shift", "god_click", "god_cancel", "toggle_diplo", "toggle_tips", "speed_dev");

        buildHelpPanel();
        buildGodPanel();
        enterTitle(); // start w ekranie tytulowym nad zywym, spauzowanym swiatem
    }

    @Override
    public void onAction(String name, boolean pressed, float tpf) {
        if (inTitle) {
            if (licensePanel != null) {
                closeLicenses();
                return;
            }
            if ("ui_back".equals(name) && pressed) {
                stop();   // ESC na tytule = wyjscie z gry
            }
            return;                                            // reszta klawiszy martwa
        }
        if (name.equals("god_click")) {
            if (pressed) {
                handleGodClick();
            }
            return;
        }
        if (name.equals("god_cancel")) {
            if (pressed) {
                cancelBrush();   // PPM = odloz aktywny pedzel
            }
            return;
        }
        if (!pressed) {
            return;
        }
        if (welcomePanel != null) {
            dismissWelcome();
            return;
        }   // pierwszy klawisz zamyka powitanie
        switch (name) {
            case "ui_back" ->
                handleEscape();   // ESC = cofnij o krok (pedzel -> sekcje -> Lupa -> paski -> wyjscie)
            case "toggle_fullscreen" -> {
                if (displayCooldown <= 0f) {
                    toggleDisplay();   // F11 = jedyny przelacznik okno <-> pelny ekran
                }
            }
            case "toggle_help" ->
                toggleHelp();
            case "toggle_god" ->
                toggleGod();
            case "new_world" ->
                newWorld();
            case "save_game" ->
                saveGame();
            case "load_game" ->
                loadGame();
            case "cycle_slot" -> {
                saveSlot = saveSlot % 4 + 1;                      // 1 -> 2 -> 3 -> AUTO -> 1
                showToast(I18n.get("msg.slot", slotName()), TOAST_OK);
            }
            case "export_chronicle" ->
                exportChronicle();
            case "toggle_stats" -> {
                statsOn = !statsOn;
                setDisplayStatView(statsOn);
                setDisplayFps(statsOn);
            }
            case "toggle_mute" -> {
                Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (ss != null) {
                    ss.setMuted(!ss.isMuted());
                }
            }
            case "toggle_lang" ->
                toggleLanguage();
            case "toggle_hud" ->
                toggleHud();
            case "toggle_overview" ->
                toggleOverview();
            case "toggle_fx" -> {
                RenderAppState rfx = stateManager.getState(RenderAppState.class);
                if (rfx != null) {
                    rfx.toggleFx();
                    prefs.putBoolean("fxEnabled", rfx.isFxEnabled());   // zapamietaj wybor miedzy sesjami
                    showToast(I18n.get(rfx.isFxEnabled() ? "msg.fx.on" : "msg.fx.off"), TOAST_OK);
                }
            }
            case "toggle_map" -> {
                RenderAppState r = stateManager.getState(RenderAppState.class);
                if (r != null) {
                    r.toggleMinimap();
                }
            }
            case "pause_sim" -> {
                SimulationAppState sas = stateManager.getState(SimulationAppState.class);
                if (sas != null) {
                    sas.paused = !sas.paused;
                    if (showHud) {
                        rebuildHud();
                    }
                }
            }
            case "speed_1" ->
                setSpeed(1);
            case "speed_2" ->
                setSpeed(2);
            case "speed_4" ->
                setSpeed(4);
            case "toggle_ui" ->
                toggleUi();
            case "follow_npc" ->
                toggleFollow();
            case "radius_dec" ->
                setBrushRadius(brushRadius - 1);
            case "radius_inc" ->
                setBrushRadius(brushRadius + 1);
            case "mod_shift" ->
                shiftHeld = pressed;
            case "jump_best" -> {
                if (pressed) {
                    if (shiftHeld) {
                        cycleCandidate();
                    } else {
                        jumpToBest();
                    }
                }
            }
            case "cycle_prev" ->
                cycleSettlement(-1);
            case "cycle_next" ->
                cycleSettlement(1);
            case "toggle_diplo" -> {
                RenderAppState rk = stateManager.getState(RenderAppState.class);
                if (rk != null) {
                    rk.toggleDiploLines();
                    showToast(I18n.get(rk.isDiploLinesVisible() ? "msg.diplo.on" : "msg.diplo.off"), TOAST_OK);
                }
            }
            case "toggle_tips" -> {
                showTooltips = !showTooltips;
                if (!showTooltips && hoverPanel != null) {
                    guiNode.detachChild(hoverPanel);
                    hoverPanel = null;
                }
                showToast(I18n.get(showTooltips ? "msg.tips.on" : "msg.tips.off"), TOAST_OK);
            }
            case "speed_dev" -> {
                SimulationAppState sasDev = stateManager.getState(SimulationAppState.class);
                if (sasDev != null) {
                    // DEV: kazde wcisniecie o krok szybciej, od x5 w gore (poza instrukcja gry)
                    int ts = sasDev.timeScale < 5 ? 5 : sasDev.timeScale + 1;
                    sasDev.timeScale = Math.min(40, ts);
                    showToast("DEV: x" + sasDev.timeScale, TOAST_OK);
                }
            }
        }

    }

    // ===== ekran (okno/pelny ekran) =====
    private void setWindowed() {
        if (!fullscreen) {
            return;
        }
        fullscreen = false;
        // NOWY obiekt, nie modyfikacja istniejacego: jME trzyma ten sam AppSettings
        // i nadpisuje w nim flage fullscreen przy tworzeniu kontekstu (log: setFullscreen(false)
        // -> przy nastepnym odczycie znowu true)
        AppSettings s = new AppSettings(true);
        s.copyFrom(settings);
        s.setFullscreen(false);
        s.setResizable(true);
        s.setResolution(winW, winH);
        s.setCenterWindow(true);
        settings = s;
        applyDisplay();
    }

    private void setFullscreenMode() {
        if (fullscreen) {
            return;
        }
        fullscreen = true;
        DisplayMode dm = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDisplayMode();
        AppSettings s = new AppSettings(true);
        s.copyFrom(settings);
        s.setFullscreen(true);
        s.setResizable(false);
        s.setResolution(dm.getWidth(), dm.getHeight());
        s.setFrequency(dm.getRefreshRate());
        settings = s;
        applyDisplay();
    }

    private void toggleDisplay() {
        if (fullscreen) {
            setWindowed();
        } else {
            setFullscreenMode();
        }
    }

    private void applyDisplay() {
        if (displayPending) {
            return;   // restart jest ODROCZONY do petli renderowania - dwa szybkie F11
        }             // zlewaly sie w jeden i wygrywalo ostatnie ustawienie
        displayPending = true;
        displayCooldown = 0.8f;
        setSettings(settings);
        restart();   // UI przeliczy sie w reshape(), gdy nowy rozmiar bedzie faktem
    }

    // ===== panel pomocy =====
    private void buildHelpPanel() {
        Container basics = flyoutBox();
        basics.addChild(createStyledLabel(I18n.get("help.move")));
        basics.addChild(createStyledLabel(I18n.get("help.zoom")));
        basics.addChild(createStyledLabel(I18n.get("help.center")));
        basics.addChild(createStyledLabel(I18n.get("help.pause")));
        basics.addChild(createStyledLabel(I18n.get("help.ui")));

        Container godS = flyoutBox();
        godS.addChild(createStyledLabel(I18n.get("help.god")));
        godS.addChild(createStyledLabel(I18n.get("help.radius")));
        godS.addChild(createStyledLabel(I18n.get("help.world")));
        godS.addChild(createStyledLabel(I18n.get("help.weather")));
        godS.addChild(createStyledLabel(I18n.get("help.bless")));

        Container civ = flyoutBox();
        civ.addChild(createStyledLabel(I18n.get("help.follow")));
        civ.addChild(createStyledLabel(I18n.get("help.best")));
        civ.addChild(createStyledLabel(I18n.get("help.cycle")));
        civ.addChild(createStyledLabel(I18n.get("help.overview")));
        civ.addChild(createStyledLabel(I18n.get("help.chronicle")));

        Container system = flyoutBox();
        system.addChild(createStyledLabel(I18n.get("help.save")));
        system.addChild(createStyledLabel(I18n.get("help.shot")));
        system.addChild(createStyledLabel(I18n.get("help.lang")));
        system.addChild(createStyledLabel(I18n.get("help.hud")));
        system.addChild(createStyledLabel(I18n.get("help.map")));
        system.addChild(createStyledLabel(I18n.get("help.diplo")));
        system.addChild(createStyledLabel(I18n.get("help.tips")));
        system.addChild(createStyledLabel(I18n.get("help.stats")));
        system.addChild(createStyledLabel(I18n.get("help.fx")));
        system.addChild(createStyledLabel(I18n.get("help.mute")));
        system.addChild(createStyledLabel(I18n.get("help.help")));
        system.addChild(createStyledLabel(I18n.get("help.exit")));

        helpSections = new Container[]{basics, godS, civ, system};
        String[] keys = {"help.sec.basics", "help.sec.god", "help.sec.civ", "help.sec.system"};

        // ----- LEWY PASEK (dok): tytul + zakladki z rozwijanymi sekcjami w miejscu -----
        helpPanel = new Container(new BoxLayout(Axis.Y, FillMode.None));
        helpPanel.setBackground(panelBg());
        helpPanel.setInsets(new Insets3f(10f, 12f, 10f, 12f));
        helpTitle = header(I18n.get("help.controls.title"));
        Type.set(helpTitle, 20f);
        helpTabs = new Button[helpSections.length];
        for (int i = 0; i < helpSections.length; i++) {
            final int idx = i;
            helpTabs[i] = barTab(keys[i], s -> toggleHelpSection(idx));
        }
        helpOpen = -1;
        rebuildHelpBar();
    }

    /** Szerokosc i wysokosc ekranu w miarze, w ktorej ulozone sa panele. */
    private float uiW() {
        return cam.getWidth() / Scale.now();
    }

    private float uiH() {
        return cam.getHeight() / Scale.now();
    }

    /** Dobiera wielkosc interfejsu do okna; gdy jest inna niz byla, panele powstaja od nowa. */
    private void rescale() {
        if (cam == null || guiNode == null || !Scale.fit(cam.getWidth(), cam.getHeight())) {
            return;
        }
        guiNode.setLocalScale(Scale.now(), Scale.now(), 1f);
        if (helpPanel == null) {
            return;   // jeszcze nic nie zbudowano
        }
        Skin.letters();
        setLanguage(uiLocale);
    }

    private static String scaleText() {
        int p = Scale.asked();
        return I18n.get("param.ui") + ": " + (p == 0 ? I18n.get("ui.auto") : p + "%");
    }

    private void stepScale(int by) {
        Scale.step(by);
        scaleLabel.setText(scaleText());
        rescale();
    }

    /**
     * Panel powitalny: jasno stawia cel gry i wskazuje kluczowe klawisze.
     * Wyświetlany raz na sesję, na starcie.
     */
    private void showWelcome() {
        // 1. Zabezpieczenie przed wielokrotnym wyświetleniem
        if (welcomePanel != null) {
            return;
        }

        Simulation sim = sim();
        int goal = (sim != null) ? sim.victoryPop : 50;

        // 2. Inicjalizacja głównego panelu
        welcomePanel = new Container();
        welcomePanel.setBackground(panelBg());

        // 3. Nagłówek i wstęp (z powiększoną czcionką)
        Label headerLabel = header(I18n.get("welcome.title"));
        Type.set(headerLabel, 32f); // Powiększona czcionka nagłówka
        welcomePanel.addChild(headerLabel);

        Label introLabel = new Label(I18n.get("welcome.intro"));
        Type.set(introLabel, 22f); // Powiększona czcionka wstępu
        welcomePanel.addChild(introLabel);

        // 4. Cel gry (wyróżniony kolorem i rozmiarem)
        Label goalLabel = new Label(I18n.get("welcome.goal", goal));
        goalLabel.setColor(new ColorRGBA(1f, 0.85f, 0.4f, 1f)); // Cel na złoto
        Type.set(goalLabel, 26f);
        welcomePanel.addChild(goalLabel);

        welcomePanel.addChild(spacer());

        // the one thing to do first
        Label first = new Label(I18n.get("welcome.first", I18n.get("brush.bless")));
        first.setColor(new ColorRGBA(0.62f, 0.92f, 0.62f, 1f));
        Type.set(first, 20f);
        welcomePanel.addChild(first);
        Label listen = new Label(I18n.get("welcome.pray"));
        Type.set(listen, 20f);
        welcomePanel.addChild(listen);

        welcomePanel.addChild(spacer());

        // 5. Instrukcje / Akcje
        Label act1 = new Label(I18n.get("welcome.act1"));
        Label act2 = new Label(I18n.get("welcome.act2"));
        Label act3 = new Label(I18n.get("welcome.act3"));

        Type.set(act1, 20f);
        Type.set(act2, 20f);
        Type.set(act3, 20f);

        welcomePanel.addChild(act1);
        welcomePanel.addChild(act2);
        welcomePanel.addChild(act3);

        welcomePanel.addChild(spacer());

        // 6. Pomoc i przycisk startu
        Label helpLabel = new Label(I18n.get("welcome.help"));
        Type.set(helpLabel, 18f);
        welcomePanel.addChild(helpLabel);

        Button startButton = Type.button(I18n.get("welcome.start"));
        Type.set(startButton, 22f); // Większy tekst na przycisku
        startButton.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        startButton.addClickCommands((Command<Button>) s -> dismissWelcome());
        welcomePanel.addChild(startButton);

        // 7. Pozycjonowanie (środek ekranu, nad resztą UI)
        Vector3f size = welcomePanel.getPreferredSize();
        float posX = (uiW() - size.x) * 0.5f;
        float posY = (uiH() + size.y) * 0.5f;

        welcomePanel.setLocalTranslation(posX, posY, 20f);

        // 8. Podpięcie do węzła GUI
        guiNode.attachChild(welcomePanel);
    }

    /**
     * Zamkniecie powitania (przycisk Zacznij lub dowolna akcja gry).
     */
    private void dismissWelcome() {
        if (welcomePanel != null) {
            guiNode.detachChild(welcomePanel);
            welcomePanel = null;
        }
    }

    private void toggleHelp() {
        showHelp = !showHelp;
        if (showHelp) {
            closeInspect();              // both stand at the left edge
            positionHelp();
            guiNode.attachChild(helpPanel);
        } else {
            closeHelpFlyout();
            guiNode.detachChild(helpPanel);
        }
    }

    /**
     * Lewy pasek pomocy: gorna krawedz stala, rosnie w dol wraz z rozwinieta
     * sekcja.
     */
    private void positionHelp() {
        Vector3f ps = helpPanel.getPreferredSize();
        float top = uiH() - 20f;                 // stala gorna krawedz
        helpPanel.setLocalTranslation(0, top, 5);          // dok do LEWEJ
        helpBarLeftX = 0f;
        helpBarRightX = ps.x;
        helpBarTopY = top;
        helpBarBottomY = top - ps.y;                       // dolna krawedz (do filtra klikniec)
    }

    /**
     * Przebudowa lewego paska: tytul + zakladki, a pod otwarta zakladka jej
     * tresc (rozwiniecie w miejscu).
     */
    private void rebuildHelpBar() {
        helpPanel.clearChildren();
        helpPanel.addChild(helpTitle);                       // tytul zawsze na gorze (nie gubi sie)
        for (int j = 0; j < helpTabs.length; j++) {
            helpPanel.addChild(helpTabs[j]);
            if (helpOpen == j) {
                helpPanel.addChild(helpSections[j]);         // tresc tuz pod otwarta zakladka
            }
        }
        positionHelp();
    }

    private void toggleHelpSection(int i) {
        helpOpen = (helpOpen == i) ? -1 : i;   // klik w te sama zakladke = zwiniecie
        rebuildHelpBar();
    }

    private void closeHelpFlyout() {
        if (helpOpen >= 0) {
            helpOpen = -1;
            rebuildHelpBar();
        }
    }

    // ===== panel Boga (pedzle + prawa swiata) =====
    private void buildGodPanel() {
        // ----- TRESCI SEKCJI (wysuwane z paska w gore) -----
        Container sAnimals = flyoutBox();
        sAnimals.addChild(brushButton("brush.wolf", Brush.WOLF));
        sAnimals.addChild(brushButton("brush.deer", Brush.DEER));
        sAnimals.addChild(brushButton("brush.sheep", Brush.SHEEP));
        sAnimals.addChild(brushButton("brush.hare", Brush.HARE));

        Container sPlants = flyoutBox();
        sPlants.addChild(brushButton("brush.tree", Brush.TREE));
        sPlants.addChild(brushButton("brush.berry", Brush.BERRY));
        sPlants.addChild(brushButton("brush.mushroom", Brush.MUSHROOM));
        sPlants.addChild(brushButton("brush.flower", Brush.FLOWER));
        sPlants.addChild(brushButton("brush.herb", Brush.HERB));
        sPlants.addChild(brushButton("brush.stone", Brush.STONE));
        sPlants.addChild(brushButton("brush.gold", Brush.GOLD));

        Container sTerrain = flyoutBox();
        sTerrain.addChild(brushButton("brush.water", Brush.WATER));
        sTerrain.addChild(brushButton("brush.grass", Brush.GRASS));
        sTerrain.addChild(brushButton("brush.forest", Brush.FOREST));
        sTerrain.addChild(brushButton("brush.sand", Brush.SAND));
        sTerrain.addChild(brushButton("brush.erase", Brush.ERASE));
        sTerrain.addChild(brushButton("brush.inspect", Brush.INSPECT));

        Container sPowers = flyoutBox();
        sPowers.addChild(brushButton("brush.fire", Brush.FIRE));
        sPowers.addChild(brushButton("brush.quake", Brush.QUAKE));
        sPowers.addChild(brushButton("brush.bless", Brush.BLESS));
        sPowers.addChild(brushButton("brush.bloom", Brush.BLOOM));
        sPowers.addChild(brushButton("brush.bolt", Brush.BOLT));
        sPowers.addChild(brushButton("brush.fortify", Brush.FORTIFY));
        sPowers.addChild(brushButton("brush.plague", Brush.PLAGUE));
        sPowers.addChild(brushButton("brush.meteor", Brush.METEOR));
        sPowers.addChild(brushButton("brush.tornado", Brush.TORNADO));

        Container sLaws = flyoutBox();
        vegLabel = new Label(fmtParam("param.veg", vegMul));
        sLaws.addChild(paramRow(vegLabel,
                src -> {
                    vegMul = clamp(vegMul - 0.2, 0.2, 3.0);
                    vegLabel.setText(fmtParam("param.veg", vegMul));
                    pushParams();
                },
                src -> {
                    vegMul = clamp(vegMul + 0.2, 0.2, 3.0);
                    vegLabel.setText(fmtParam("param.veg", vegMul));
                    pushParams();
                }));
        dayLabel = new Label(fmtParam("param.day", dayLen));
        sLaws.addChild(paramRow(dayLabel,
                src -> {
                    dayLen = clamp(dayLen - 20, 40, 400);
                    dayLabel.setText(fmtParam("param.day", dayLen));
                    pushParams();
                },
                src -> {
                    dayLen = clamp(dayLen + 20, 40, 400);
                    dayLabel.setText(fmtParam("param.day", dayLen));
                    pushParams();
                }));
        seasonLabel = new Label(fmtParam("param.season", seasonSev));
        sLaws.addChild(paramRow(seasonLabel,
                src -> {
                    seasonSev = clamp(seasonSev - 0.25, 0.0, 2.0);
                    seasonLabel.setText(fmtParam("param.season", seasonSev));
                    pushParams();
                },
                src -> {
                    seasonSev = clamp(seasonSev + 0.25, 0.0, 2.0);
                    seasonLabel.setText(fmtParam("param.season", seasonSev));
                    pushParams();
                }));
        capLabel = new Label(fmtParam("param.cap", animalCap));
        sLaws.addChild(paramRow(capLabel,
                src -> {
                    animalCap = clamp(animalCap - 0.5, 0.5, 3.0);
                    capLabel.setText(fmtParam("param.cap", animalCap));
                    pushParams();
                },
                src -> {
                    animalCap = clamp(animalCap + 0.5, 0.5, 3.0);
                    capLabel.setText(fmtParam("param.cap", animalCap));
                    pushParams();
                }));
        goalLabel = new Label(I18n.get("param.goal", victoryGoal));
        sLaws.addChild(paramRow(goalLabel,
                src -> {
                    victoryGoal = (int) clamp(victoryGoal - 5, 30, 150);
                    goalLabel.setText(I18n.get("param.goal", victoryGoal));
                    pushParams();
                },
                src -> {
                    victoryGoal = (int) clamp(victoryGoal + 5, 30, 150);
                    goalLabel.setText(I18n.get("param.goal", victoryGoal));
                    pushParams();
                }));
        limitLabel = new Label(limitText());
        sLaws.addChild(paramRow(limitLabel,
                src -> {
                    dayLimit = (int) clamp(dayLimit - 10, 0, 500);
                    limitLabel.setText(limitText());
                    pushParams();
                },
                src -> {
                    dayLimit = (int) clamp(dayLimit + 10, 0, 500);
                    limitLabel.setText(limitText());
                    pushParams();
                }));
        volLabel = new Label(fmtParam("param.volume", volMul));
        sLaws.addChild(paramRow(volLabel,
                src -> stepVolume(-1), src -> stepVolume(1)));
        musLabel = new Label(fmtParam("param.music", musMul));
        sLaws.addChild(paramRow(musLabel, src -> stepMusic(-1), src -> stepMusic(1)));
        gfxLabel = new Label(graphicsText());
        sLaws.addChild(paramRow(gfxLabel, src -> stepGraphics(-1), src -> stepGraphics(1)));
        scaleLabel = new Label(scaleText());
        sLaws.addChild(paramRow(scaleLabel, src -> stepScale(-1), src -> stepScale(1)));

        Container sWeather = flyoutBox();
        sWeather.addChild(actionButton("weather.clear", src -> setWeather(Simulation.Weather.CLEAR)));
        sWeather.addChild(actionButton("weather.rain", src -> setWeather(Simulation.Weather.RAIN)));
        sWeather.addChild(actionButton("weather.drought", src -> setWeather(Simulation.Weather.DROUGHT)));
        sWeather.addChild(actionButton("weather.blizzard", src -> setWeather(Simulation.Weather.BLIZZARD)));

        Container sGame = flyoutBox();
        Button diffBtn = Type.button(I18n.get("god.difficulty", I18n.get(difficultyKey())));
        Type.set(diffBtn, 18f);
        diffBtn.addClickCommands((Command<Button>) src -> {
            difficulty = (difficulty + 1) % 4;
            applyPreset();
            src.setText(I18n.get("god.difficulty", I18n.get(difficultyKey())));
            showToast(I18n.get("msg.preset", I18n.get(difficultyKey())), TOAST_OK);
        });
        sGame.addChild(diffBtn);
        Button sizeBtn = Type.button(I18n.get("god.size", worldSize));
        Type.set(sizeBtn, 18f);
        sizeBtn.addClickCommands((Command<Button>) src -> {
            worldSize = worldSize == 256 ? 384 : (worldSize == 384 ? 512 : 256);
            src.setText(I18n.get("god.size", worldSize));
        });
        sGame.addChild(sizeBtn);
        sGame.addChild(actionButton("btn.newworld", src -> newWorld()));
        sGame.addChild(actionButton("btn.save", src -> saveGame()));
        sGame.addChild(actionButton("btn.load", src -> loadGame()));
        sGame.addChild(actionButton("btn.exit", src -> stop()));

        Container sLang = flyoutBox();
        sLang.addChild(actionButton("btn.en", src -> setLanguage(Locale.ENGLISH)));
        sLang.addChild(actionButton("btn.pl", src -> setLanguage(new Locale("pl"))));
        sLang.addChild(actionButton("btn.de", src -> setLanguage(new Locale("de"))));
        sLang.addChild(actionButton("btn.fr", src -> setLanguage(new Locale("fr"))));
        sLang.addChild(actionButton("btn.es", src -> setLanguage(new Locale("es"))));
        sLang.addChild(actionButton("btn.cs", src -> setLanguage(new Locale("cs"))));
        sLang.addChild(actionButton("btn.sv", src -> setLanguage(new Locale("sv"))));
        sLang.addChild(actionButton("btn.pt", src -> setLanguage(new Locale("pt"))));
        sLang.addChild(actionButton("btn.it", src -> setLanguage(new Locale("it"))));

        godSections = new Container[]{sAnimals, sPlants, sTerrain, sPowers, sLaws, sWeather, sGame, sLang};
        String[] secKeys = {"god.sec.animals", "god.sec.plants", "god.sec.terrain", "god.sec.powers",
            "god.sec.laws", "god.sec.weather", "god.sec.game", "god.sec.lang"};

        // ----- DOLNY PASEK (dok, jak pasek zadan): tytul | zakladki na cala dlugosc | info o pedzlu -----
        godPanel = new Container(new com.simsilica.lemur.component.BorderLayout());
        godPanel.setBackground(panelBg());
        godPanel.setInsets(new Insets3f(14f, 10f, 14f, 10f));   // grubszy pasek + tresc wysrodkowana pionowo

        godTitleLabel = header(I18n.get("god.title"));
        Type.set(godTitleLabel, 20f);
        godTitleLabel.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        godTitleLabel.setTextVAlignment(com.simsilica.lemur.VAlignment.Center);
        godPanel.addChild(godTitleLabel, com.simsilica.lemur.component.BorderLayout.Position.West);

        Container tabRow = new Container(new BoxLayout(Axis.X, FillMode.Even));   // zakladki wypelniaja srodek na cala dlugosc
        godTabs = new Button[godSections.length];
        for (int i = 0; i < godSections.length; i++) {
            final int idx = i;
            godTabs[i] = barTab(secKeys[i], s -> openGodSection(idx));
            tabRow.addChild(godTabs[i]);
        }
        godPanel.addChild(tabRow, com.simsilica.lemur.component.BorderLayout.Position.Center);

        Container brushInfo = new Container(new BoxLayout(Axis.Y, FillMode.None));   // aktywny pedzel + promien po prawej
        brushLabel = new Label(I18n.get("god.brush") + " " + I18n.get("god.brush.none"));
        brushLabel.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        brushLabel.setTextVAlignment(com.simsilica.lemur.VAlignment.Center);
        brushInfo.addChild(brushLabel);
        radiusLabel = new Label(radiusText());
        brushInfo.addChild(paramRow(radiusLabel,
                src -> {
                    brushRadius = Math.max(1, brushRadius - 1);
                    radiusLabel.setText(radiusText());
                },
                src -> {
                    brushRadius = Math.min(6, brushRadius + 1);
                    radiusLabel.setText(radiusText());
                }));
        godPanel.addChild(brushInfo, com.simsilica.lemur.component.BorderLayout.Position.East);

        brushDesc = new Label(I18n.get("desc.none"));   // opis pedzla - pokazywany jako toast przy wyborze (nie zasmieca paska)

        godOpen = -1;
        godFlyout = null;
    }

    private Button brushButton(String labelKey, Brush brush) {
        String label = I18n.get(labelKey);
        Button b = Type.button(label);
        b.addClickCommands((Command<Button>) src -> {
            selectedBrush = brush;
            brushLabel.setText(I18n.get("god.brush") + " " + label);
            String d = I18n.get("desc." + labelKey.substring(labelKey.indexOf('.') + 1));
            brushDesc.setText(d);
            showToast(d, TOAST_OK);   // opis wybranego pedzla jako krotki komunikat
        });
        Type.set(b, 18f);
        com.simsilica.lemur.event.MouseEventControl.addListenersToSpatial(b, new com.simsilica.lemur.event.DefaultMouseListener() {
            @Override
            public void mouseEntered(com.jme3.input.event.MouseMotionEvent e, com.jme3.scene.Spatial on, com.jme3.scene.Spatial from) {
                hint = I18n.get("desc." + labelKey.substring(labelKey.indexOf('.') + 1));
            }

            @Override
            public void mouseExited(com.jme3.input.event.MouseMotionEvent e, com.jme3.scene.Spatial on, com.jme3.scene.Spatial from) {
                hint = null;
            }
        });
        return b;
    }

    /** Opis przycisku, nad ktorym stoi kursor. */
    private String hint;

    private Button actionButton(String labelKey, Command<Button> cmd) {
        Button b = Type.button(I18n.get(labelKey));
        Type.set(b, 18f);
        b.addClickCommands(cmd);
        return b;
    }

    private Container row() {
        return new Container(new BoxLayout(Axis.X, FillMode.None));
    }

    /**
     * Kontener tresci sekcji wysuwanej z paska (pionowy, wlasne tlo).
     */
    private Container flyoutBox() {
        Container c = new Container(new BoxLayout(Axis.Y, FillMode.None));
        c.setBackground(panelBg());
        c.setInsets(new Insets3f(6f, 8f, 6f, 8f));   // spojny oddech tresci sekcji (G i H tak samo)
        return c;
    }

    /**
     * Zakladka paska (G i H) - jawny rozmiar czcionki gwarantuje spojnosc obu
     * paskow.
     */
    private Button barTab(String labelKey, Command<Button> onClick) {
        Button b = Type.button(I18n.get(labelKey));
        Type.set(b, 18f);
        b.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        b.setTextVAlignment(com.simsilica.lemur.VAlignment.Center);
        b.addClickCommands(onClick);
        return b;
    }

    private Label header(String text) {
        Label l = new Label(text);
        l.setColor(HEADER_COLOR);   // ciepla zlota etykieta sekcji
        Type.set(l, 18f);         // spojny rozmiar naglowka we wszystkich oknach
        l.setBackground(Skin.strip());  // pasek pod naglowkiem
        l.setInsets(new Insets3f(2f, 3f, 2f, 3f));
        return l;
    }

    private Label spacer() {
        return new Label(" ");
    }

    private static com.simsilica.lemur.component.TbtQuadBackgroundComponent panelBg() {
        return Skin.panel();
    }

    private static String graphicsText() {
        return I18n.get("param.graphics") + ": "
                + I18n.get("graphics." + Quality.now().name().toLowerCase(Locale.ROOT));
    }

    private float slow;

    /**
     * Karta, ktora przez 20 s nie daje rady, dostaje jakosc o stopien nizsza.
     * Tylko dopoki gracz sam niczego nie wybral i tylko przy zwyklym tempie.
     */
    private void keepUp(float tpf) {
        SimulationAppState s = stateManager.getState(SimulationAppState.class);
        if (s == null || s.paused || s.timeScale > 1 || tpf > 1f || fpsAvg > 27f) {
            slow = 0f;
            return;
        }
        slow += tpf;
        if (slow < 20f) {
            return;
        }
        slow = 0f;
        if (Quality.ease()) {
            if (gfxLabel != null) {
                gfxLabel.setText(graphicsText());
            }
            RenderAppState r = stateManager.getState(RenderAppState.class);
            if (r != null) {
                r.applyQuality();
            }
            showToast(I18n.get("msg.graphics_eased", I18n.get("graphics." + Quality.now().name().toLowerCase(Locale.ROOT))));
        }
    }

    /** Jakosc cieni, odbic i szczegolu bryl; zapamietana miedzy sesjami (Quality). */
    private void stepGraphics(int by) {
        Quality was = Quality.now();
        if (Quality.step(by) == was) {
            return;
        }
        gfxLabel.setText(graphicsText());
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (r != null) {
            r.applyQuality();
        }
    }

    Container paramRow(Label valueLabel, Command<Button> dec, Command<Button> inc) {
        Container row = new Container(new BoxLayout(Axis.X, FillMode.None));
        Button m = Type.button(" - ");
        Type.set(m, 18f);
        m.addClickCommands(dec);
        row.addChild(m);
        Type.set(valueLabel, 18f);
        row.addChild(valueLabel);
        Button p = Type.button(" + ");
        Type.set(p, 18f);
        p.addClickCommands(inc);
        row.addChild(p);
        return row;
    }

    private void toggleGod() {
        showGod = !showGod;
        if (showGod) {
            positionGod();
            guiNode.attachChild(godPanel);
        } else {
            closeGodFlyout();
            guiNode.detachChild(godPanel);
        }
        if (inspectPanel != null) {
            rebuildInspect();   // Lupa przeskakuje nad listwe (albo opada, gdy znika)
        }
    }

    /**
     * Dolny pasek Boga na calej szerokosci ekranu; grubosc z pionowych insetow,
     * tresc wysrodkowana. W waskim oknie boki (tytul, info pedzla) dostaja
     * limit i zawijaja tekst - zakladki maja priorytet.
     */
    private void positionGod() {
        float w = uiW();
        if (w < 64f || uiH() < 64f) {
            return;   // okno zminimalizowane - pomijamy uklad (wroci przy przywroceniu okna)
        }
        if (w < 1700f) {                                   // tryb okna / waski ekran                                  // tryb okna / waski ekran
            if (godTitleLabel != null) {
                godTitleLabel.setMaxWidth(Math.max(110f, w * 0.11f));
            }
            if (brushLabel != null) {
                brushLabel.setMaxWidth(Math.max(130f, w * 0.13f));
            }
        } else {                                           // pelny ekran - naturalne szerokosci, bez zawijania
            if (godTitleLabel != null) {
                godTitleLabel.setMaxWidth(0f);
            }
            if (brushLabel != null) {
                brushLabel.setMaxWidth(0f);
            }
        }
        float barH = godPanel.getPreferredSize().y;;        // naturalna wysokosc (zawiera pionowe insety = grubosc)
        godPanel.setPreferredSize(new Vector3f(uiW(), barH, 0));   // pelna szerokosc, ta sama wysokosc
        godPanel.setLocalTranslation(0, barH, 5);          // dok do dolu
        godBarTopY = barH;
        godPanelTopY = barH;                 // toast nad paskiem
        godPanelRightX = uiW();
        if (godFlyout != null) {
            repositionGodFlyout();
        }
    }

    /**
     * Otwarcie sekcji Boga: wysuwa jej tresc z paska w gore (klik w te sama
     * sekcje = zamkniecie).
     */
    private void openGodSection(int i) {
        int prev = godOpen;
        closeGodFlyout();
        if (prev == i) {
            return;
        }
        godOpen = i;
        godFlyout = godSections[i];
        Vector3f fs = godFlyout.getPreferredSize();
        float tabX = godTabs[i].getWorldTranslation().x / Scale.now();                  // pozycja klikntej zakladki
        float fx = flyoutX(tabX, fs.x);   // nad zakladka, w granicach ekranu
        float fy = godBarTopY + fs.y;
        godFlyout.setUserData("targetX", fx);
        godFlyout.setUserData("targetY", fy);
        godFlyout.setLocalTranslation(fx, godBarTopY, 5);   // start przy pasku -> wysuw w gore
        godFlyoutLeftX = fx;
        godFlyoutRightX = fx + fs.x;
        godFlyoutTopY = fy;
        animatingPanels.add(godFlyout);
        guiNode.attachChild(godFlyout);
    }

    /** Above its tab, inside the screen, and beside the settlement panel rather than under it. */
    private float flyoutX(float tab, float width) {
        float from = inspectPanel != null ? inspectLeftX + 8f : 0f;
        return Math.max(0f, Math.min(Math.max(tab, from), uiW() - width));
    }

    private void repositionGodFlyout() {
        if (godOpen < 0) {
            return;
        }
        Vector3f fs = godFlyout.getPreferredSize();
        float tabX = godTabs[godOpen].getWorldTranslation().x / Scale.now();
        float fx = flyoutX(tabX, fs.x);
        float fy = godBarTopY + fs.y;
        godFlyout.setUserData("targetX", fx);
        godFlyout.setUserData("targetY", fy);
        godFlyout.setLocalTranslation(fx, fy, 5);
        godFlyoutLeftX = fx;
        godFlyoutRightX = fx + fs.x;
        godFlyoutTopY = fy;
    }

    private void closeGodFlyout() {
        hint = null;
        if (godFlyout != null) {
            animatingPanels.remove(godFlyout);
            guiNode.detachChild(godFlyout);
            godFlyout = null;
        }
        godOpen = -1;
    }

    /**
     * Zmiana jezyka: przeladuj zasoby i przebuduj panele (etykiety tworzone sa
     * raz).
     */
    void setLanguage(Locale locale) {
        uiLocale = locale;
        I18n.setLocale(locale);
        boolean helpWas = showHelp, godWas = showGod;
        closeHelpFlyout();
        closeGodFlyout();     // stare flyouty wskazuja nieaktualne sekcje
        if (showHelp) {
            guiNode.detachChild(helpPanel);
        }
        if (showGod) {
            guiNode.detachChild(godPanel);
        }
        showHelp = false;
        showGod = false;
        buildHelpPanel();
        buildGodPanel();
        if (helpWas) {
            showHelp = true;
            positionHelp();     // dokuje od razu do prawej - bez przeskoku
            guiNode.attachChild(helpPanel);
        }
        if (godWas) {
            showGod = true;
            positionGod();      // dokuje od razu do dolu - bez przeskoku
            guiNode.attachChild(godPanel);
        }
        RenderAppState labels = stateManager.getState(RenderAppState.class);
        if (labels != null) {
            labels.relabel();   // imiona osad i legenda minimapy
        }
        if (showHud) {
            rebuildHud();
        }
        if (inspectPanel != null) {
            rebuildInspect();
        }
        if (welcomePanel != null) {
            dismissWelcome();
            showWelcome();
        }
        if (victoryBanner != null) {
            layEnd();
        }
        if (annalsPanel != null) {
            openAnnals(annalsPage, annalsDeeds);
        }
        if (overviewPanel != null) {
            toggleOverview();
            toggleOverview();
        }
        if (quitPanel != null) {
            guiNode.detachChild(quitPanel);
            quitPanel = null;
            layQuit();
        }
        if (licensePanel != null) {
            buildLicensePanel();
        }
        if (inTitle && titleScreen != null) {
            titleScreen.detach();
            titleScreen.attach(guiNode, cam);
        }
        getContext().setTitle(I18n.get("app.title"));
        prefs.put("uiLang", locale.getLanguage());   // zapamietaj jezyk miedzy sesjami
    }

    /**
     * Kolejnosc jezykow dla klawisza L.
     */
    static final Locale[] LOCALES = {
        Locale.ENGLISH, new Locale("pl"), new Locale("de"), new Locale("fr"),
        new Locale("es"), new Locale("cs"), new Locale("sv"),
        new Locale("pt"), new Locale("it")
    };

    /**
     * Klawisz L: cykl EN -> PL -> DE -> FR -> ES -> CS -> SV -> EN.
     */
    private void toggleLanguage() {
        int idx = 0;
        for (int i = 0; i < LOCALES.length; i++) {
            if (LOCALES[i].getLanguage().equals(uiLocale.getLanguage())) {
                idx = i;
                break;
            }
        }
        setLanguage(LOCALES[(idx + 1) % LOCALES.length]);
    }

    private void handleGodClick() {
        Vector2f cur = inputManager.getCursorPosition().divide(Scale.now());   // w miarze paneli
        RenderAppState mm = stateManager.getState(RenderAppState.class);
        if (mm != null && mm.minimapClick(cur)) {
            return;   // klik w minimape = skok kamery (dziala zawsze)
        }
        if (!showGod || selectedBrush == null) {
            return;
        }
        if (cur.y <= godBarTopY || overPanel(cur)) {
            return; // klik w dolny pasek Boga albo w dowolny otwarty panel
        }
        if (godFlyout != null && cur.y <= godFlyoutTopY && cur.x >= godFlyoutLeftX && cur.x <= godFlyoutRightX) {
            return; // klik w wysunieta sekcje Boga (nad zakladka)
        }
        if (showHelp && cur.x <= helpBarRightX && cur.y <= helpBarTopY && cur.y >= helpBarBottomY) {
            return; // klik w lewy pasek pomocy (wraz z rozwinieta sekcja w miejscu)
        }
        if (inspectPanel != null && cur.y <= inspectTopY && cur.x <= inspectLeftX) {
            return; // klik w panel Lupy (lewy dol)
        }
        if (showHud && hudPanel != null && cur.x >= hudLeftX && cur.y >= hudBottomY) {
            return; // klik w HUD (prawy gorny rog)
        }
        Simulation sim = sim();
        if (sim == null) {
            return;
        }

        RenderAppState renderer = stateManager.getState(RenderAppState.class);
        if (renderer == null) {
            return;
        }
        Vector3f hit = renderer.pickGround(inputManager.getCursorPosition());           // punkt na POWIERZCHNI terenu
        if (hit == null) {
            return;
        }
        double wx = hit.x, wy = hit.z;                     // renderowe z = symulacyjne y
        int tx = (int) Math.floor(wx), ty = (int) Math.floor(wy);

        Simulation.GodResult r = switch (selectedBrush) {
            case WOLF ->
                scatterAnimals(sim, Species.WOLF, wx, wy, 6);
            case DEER ->
                scatterAnimals(sim, Species.DEER, wx, wy, 8);
            case SHEEP ->
                scatterAnimals(sim, Species.SHEEP, wx, wy, 8);
            case HARE ->
                scatterAnimals(sim, Species.HARE, wx, wy, 10);
            case TREE ->
                scatterTrees(sim, tx, ty, 12);
            case BERRY ->
                scatterFlora(sim, Flora.Type.BERRY, wx, wy, 40);
            case MUSHROOM ->
                scatterFlora(sim, Flora.Type.MUSHROOM, wx, wy, 40);
            case FLOWER ->
                scatterFlora(sim, Flora.Type.FLOWER, wx, wy, 50);
            case HERB ->
                scatterFlora(sim, Flora.Type.HERB, wx, wy, 40);
            case STONE ->
                scatterNodes(sim, ResourceNode.Type.STONE, tx, ty, 6);
            case GOLD -> {
                Simulation.GodResult gr = scatterNodes(sim, ResourceNode.Type.GOLD, tx, ty, 4);
                if (gr == Simulation.GodResult.OK) {
                    sim.unlock(Achievement.GOLD_MINE);
                }
                yield gr;
            }
            case ERASE -> {
                sim.godClear(wx, wy, brushRadius);
                yield Simulation.GodResult.OK;
            }
            case WATER -> {
                paintTerrain(sim, tx, ty, Biome.WATER);
                yield Simulation.GodResult.OK;
            }
            case GRASS -> {
                paintTerrain(sim, tx, ty, Biome.GRASS);
                yield Simulation.GodResult.OK;
            }
            case FOREST -> {
                paintTerrain(sim, tx, ty, Biome.FOREST);
                yield Simulation.GodResult.OK;
            }
            case SAND -> {
                paintTerrain(sim, tx, ty, Biome.SAND);
                yield Simulation.GodResult.OK;
            }
            case INSPECT -> {
                inspectAt(sim, wx, wy);
                yield Simulation.GodResult.OK;
            }
            case FIRE -> {
                sim.godFire(tx, ty, brushRadius + 2);
                RenderAppState rf = stateManager.getState(RenderAppState.class);
                if (rf != null) {
                    rf.igniteAt((float) wx, (float) wy, brushRadius + 2);
                }
                Soundscape sf = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sf != null) {
                    sf.stinger("fire");
                }
                sim.markDivine(tx, ty, false, Math.min(1.0, (brushRadius + 2) / 8.0), "event.fire");
                sim.answerPrayers(tx, ty, Prayer.Kind.WARMTH, brushRadius + 22);
                powersUsed++;
                sim.unlock(Achievement.FIRE_POWER);
                yield Simulation.GodResult.OK;
            }
            case QUAKE -> {
                sim.godQuake(tx, ty, brushRadius + 3);
                RenderAppState rq = stateManager.getState(RenderAppState.class);
                if (rq != null) {
                    rq.shake();
                }
                Soundscape sq = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sq != null) {
                    sq.stinger("quake");
                }
                sim.markDivine(tx, ty, false, Math.min(1.0, (brushRadius + 3) / 8.0), "event.quake");
                powersUsed++;
                sim.unlock(Achievement.QUAKE_USED);
                yield Simulation.GodResult.OK;
            }
            case BLESS -> {
                sim.godBless(tx, ty, brushRadius + 2);
                RenderAppState rb = stateManager.getState(RenderAppState.class);
                if (rb != null) {
                    rb.blessAt((float) wx, (float) wy, brushRadius + 2);
                }
                Soundscape sb = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sb != null) {
                    sb.stinger("bless");
                }
                sim.markDivine(tx, ty, true, 0.8, "event.bless");
                sim.answerPrayers(tx, ty, Prayer.Kind.HEAL, brushRadius + 42);
                sim.answerPrayers(tx, ty, Prayer.Kind.FOOD, brushRadius + 42);
                sim.answerPrayers(tx, ty, Prayer.Kind.PROTECT, brushRadius + 42);
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
            case FORTIFY -> {
                Tribe ft = null;
                double fbd = 25.0;
                for (Tribe t : sim.getTribes()) {
                    if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                        continue;
                    }
                    double dd = Math.hypot(wx - t.homeX, wy - t.homeY);
                    if (dd < fbd) {
                        fbd = dd;
                        ft = t;
                    }
                }
                if (ft == null) {
                    showToast(I18n.get("msg.nofort"));
                    yield Simulation.GodResult.OK;
                }
                ft.fortLevel = Math.min(5, ft.fortLevel + 1);   // wyzsza obrona (cap 5)
                ft.morale = Math.min(1.0, ft.morale + 0.05);
                sim.addEvent("event.fortify", ft.id, -1);
                RenderAppState rw = stateManager.getState(RenderAppState.class);
                if (rw != null) {
                    rw.fortify(ft);
                }
                Soundscape sw = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sw != null) {
                    sw.stinger("fortify");
                }
                sim.markDivine(ft.homeX, ft.homeY, true, 0.7, "event.fortify");
                sim.answerPrayers(ft.homeX, ft.homeY, Prayer.Kind.PROTECT, 30);
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
            case PLAGUE -> {
                sim.godPlague(tx, ty, brushRadius + 2);
                RenderAppState rp = stateManager.getState(RenderAppState.class);
                if (rp != null) {
                    rp.plagueAt((float) wx, (float) wy, brushRadius + 2);
                }
                sim.markDivine(tx, ty, false, 0.9, "event.plague");
                // Od razu, takze gdy nikogo nie trafila; kronika nie zagra tego drugi raz
                Soundscape sp = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sp != null) {
                    sp.stinger("plague");
                }
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
            case TORNADO -> {
                sim.godTornado((float) wx, (float) wy);
                Soundscape st = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (st != null) {
                    st.stinger("tornado");
                }
                sim.markDivine(tx, ty, false, 0.85, "event.tornado");
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
            case BOLT -> {
                sim.godFire(tx, ty, 1);                        // punktowe spalenie (drzewo/zwierze)
                RenderAppState rz = stateManager.getState(RenderAppState.class);
                if (rz != null) {
                    rz.strikeAt((float) wx, (float) wy);
                }
                Soundscape sz = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sz != null) {
                    sz.stinger("bolt");
                }
                sim.addEvent("event.bolt", -1, -1);
                sim.markDivine(tx, ty, false, 0.35, "event.bolt");
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
            case BLOOM -> {
                Random rng = new Random();
                int rad = brushRadius + 2;
                for (int i = 0; i < rad * rad; i++) {          // gesty wysiew flory w promieniu
                    double ang = rng.nextDouble() * Math.PI * 2, dist = rng.nextDouble() * rad;
                    int px = tx + (int) Math.round(Math.cos(ang) * dist);
                    int py = ty + (int) Math.round(Math.sin(ang) * dist);
                    double r2 = rng.nextDouble();
                    if (r2 < 0.35) {
                        sim.godSpawnFlora(Flora.Type.BERRY, px, py);
                    } else if (r2 < 0.58) {
                        sim.godSpawnFlora(Flora.Type.MUSHROOM, px, py);
                    } else if (r2 < 0.75) {
                        sim.godSpawnFlora(Flora.Type.HERB, px, py);   // Rozkwit daje takze lek
                    } else {
                        sim.godSpawnTree(px, py);
                    }
                    paintTerrain(sim, px, py, Biome.GRASS);    // jalowa ziemia zielenieje
                }
                RenderAppState rl = stateManager.getState(RenderAppState.class);
                if (rl != null) {
                    rl.bloomAt((float) wx, (float) wy, rad);
                }
                Soundscape sl = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (sl != null) {
                    sl.stinger("bloom");
                }
                // TEOLOGIA: Rozkwit to akt laski - zostawia swiete miejsce i odpowiada na glod
                sim.markDivine(tx, ty, true, 0.6, "event.bloom");
                sim.answerPrayers(tx, ty, Prayer.Kind.FOOD, rad + 40);
                powersUsed++;
                sim.unlock(Achievement.BLOOM_USED);
                yield Simulation.GodResult.OK;
            }
            case METEOR -> {
                int reach = brushRadius + 4;
                RenderAppState rm = stateManager.getState(RenderAppState.class);
                Soundscape sm = stateManager.getState(SimulationAppState.class).getSoundscape();
                Runnable strike = () -> {        // dopiero gdy spadnie
                    if (sim() != sim) {
                        return;                  // w miedzyczasie inny swiat
                    }
                    sim.godMeteor(tx, ty, reach);
                    sim.unlock(Achievement.QUAKE_USED); // Możesz dodać własne osiągnięcie METEOR_USED
                    terrainDirty = true;         // krater i piasek widac od razu
                    terrainTimer = TERRAIN_REBUILD_DELAY;
                    if (sm != null) {
                        sm.stinger("impact");
                    }
                };
                if (rm != null) {
                    rm.meteorAt((float) wx, (float) wy, reach, strike);
                    if (sm != null) {
                        sm.stinger("meteor");
                    }
                } else {
                    strike.run();
                }
                powersUsed++;
                yield Simulation.GodResult.OK;
            }
        };
        if (r == Simulation.GodResult.LIMIT) {
            showToast(I18n.get("msg.limit"));
        } else if (r == Simulation.GodResult.BLOCKED) {
            showToast(I18n.get("msg.blocked"));
        }
    }

    private static final ColorRGBA TOAST_OK = new ColorRGBA(0.55f, 0.92f, 0.55f, 1f);   // zielony sukces

    /**
     * Krotki komunikat (znika po TOAST_DURATION); domyslnie ostrzegawczy
     * pomaranczowy.
     */
    private void showToast(String text) {
        showToast(text, new ColorRGBA(1f, 0.55f, 0.35f, 1f));
    }

    /**
     * Wolane z renderera, gdy pojawia sie wedrowiec: toast ostrzegawczy
     * (zagrozenie) lub zwykly.
     */
    public void notifyWanderer(String key, String tribeName, boolean threat) {
        showToast(I18n.get(key, tribeName),
                threat ? new ColorRGBA(1f, 0.4f, 0.3f, 1f) : TOAST_OK);
    }

    private void showToast(String text, ColorRGBA color) {
        notes.removeIf(n -> n.text.equals(text));
        Note note = new Note(text, color);
        note.left = TOAST_DURATION + text.length() * 0.02f;   // dluzszy tekst czyta sie dluzej
        notes.add(note);
        while (notes.size() > NOTES) {
            notes.remove(0);
        }
        layNotes();
    }

    /** Jeden po drugim: dwie wiesci naraz nie zaslaniaja sie nawzajem. */
    private void layNotes() {
        if (toastPanel != null) {
            guiNode.detachChild(toastPanel);
            toastPanel = null;
        }
        if (notes.isEmpty()) {
            return;
        }
        toastPanel = new Container();
        toastPanel.setBackground(panelBg());
        for (Note n : notes) {
            Label l = new Label(n.text);
            l.setColor(n.color);
            l.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
            toastPanel.addChild(l);
        }
        Vector3f size = toastPanel.getPreferredSize();
        float y = showGod ? godPanelTopY + size.y + 8f : size.y + 24f;
        toastPanel.setLocalTranslation((uiW() - size.x) * 0.5f, y, 6);
        guiNode.attachChild(toastPanel);
    }

    private void ageNotes(float tpf) {
        boolean gone = false;
        for (int i = notes.size() - 1; i >= 0; i--) {
            notes.get(i).left -= tpf;
            if (notes.get(i).left <= 0f) {
                notes.remove(i);
                gone = true;
            }
        }
        if (gone) {
            layNotes();
        }
    }

    private void paintTerrain(Simulation sim, int x, int y, Biome b) {
        sim.godPaintTerrain(x, y, brushRadius, b);
        terrainDirty = true;       // przebuduj relief po krotkiej zwloce (batch)
        terrainTimer = 0f;
    }

    private void pushParams() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        sim.godVegMul = vegMul;
        sim.dayLength = dayLen;
        sim.seasonSeverity = seasonSev;
        sim.godAnimalCapMul = animalCap;
        sim.victoryPop = victoryGoal;
        sim.dayLimit = dayLimit;
    }

    private void syncParamsFromSim() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        vegMul = sim.godVegMul;
        dayLen = sim.dayLength;
        seasonSev = sim.seasonSeverity;
        animalCap = sim.godAnimalCapMul;
        victoryGoal = sim.victoryPop;
        dayLimit = sim.dayLimit;
        vegLabel.setText(fmtParam("param.veg", vegMul));
        dayLabel.setText(fmtParam("param.day", dayLen));
        seasonLabel.setText(fmtParam("param.season", seasonSev));
        capLabel.setText(fmtParam("param.cap", animalCap));
        if (goalLabel != null) {
            goalLabel.setText(I18n.get("param.goal", victoryGoal));
        }
        if (limitLabel != null) {
            limitLabel.setText(limitText());
        }
    }

    /**
     * Wejscie w ekran tytulowy: swiat stoi, UI gry schowane, tytul + przyciski.
     */
    private void enterTitle() {
        inTitle = true;
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null) {
            sas.paused = true;
            Soundscape ss = sas.getSoundscape();
            if (ss != null) {
                ss.setTitleMode(true);   // muzyka tytulowa zamiast ambientu
                ss.setVolume(0.20 * volMul);   // glosnosc z poprzedniej sesji
                ss.setMusic(musMul);
            }
        }
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (r != null) {
            r.setMinimapVisible(false);
            r.setNameLabelsVisible(false);
            r.setTitleScene(true);        // zimowa osada w tle menu
        }
        hideGamePanels();
        titleScreen = new TitleScreen(this);
        titleScreen.attach(guiNode, cam);
    }

    /** Panele gry znikaja pod ekranem tytulowym; HUD wraca po wyjsciu do gry. */
    private void hideGamePanels() {
        if (hudPanel != null) {
            guiNode.detachChild(hudPanel);
            hudPanel = null;
        }
        if (hoverPanel != null) {
            guiNode.detachChild(hoverPanel);
            hoverPanel = null;
        }
        if (overviewPanel != null) {
            guiNode.detachChild(overviewPanel);
            overviewPanel = null;
        }
        if (victoryBanner != null) {
            guiNode.detachChild(victoryBanner);
            victoryBanner = null;
        }
        closeAnnals();
        if (welcomePanel != null) {
            dismissWelcome();
        }
        if (showGod) {
            toggleGod();
        }
        if (showHelp) {
            toggleHelp();
        }
        closeInspect();
    }

    /**
     * Wspolne wyjscie z tytulu do gry (nowa lub wczytana).
     */
    private void startGameFromTitle() {
        inTitle = false;
        if (titleScreen != null) {
            titleScreen.detach();
            titleScreen = null;
        }
        RenderAppState scene = stateManager.getState(RenderAppState.class);
        if (scene != null) {
            scene.setTitleScene(false);
        }
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null) {
            sas.paused = false;
            Soundscape ss = sas.getSoundscape();
            if (ss != null) {
                ss.setTitleMode(false);  // powrot ambientu swiata
            }
        }
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (r != null) {
            r.setMinimapVisible(true);
            r.setNameLabelsVisible(true);
            if (prefs.getBoolean("fxEnabled", false) && !r.isFxEnabled()) {
                r.toggleFx();   // przywroc zapamietane efekty
            }
        }
        if (!welcomeShown) {
            showWelcome();        // pierwsza gra w sesji: powitanie z celem (kieruje do H)
            welcomeShown = true;
        } else {
            toggleHelp();         // kolejne gry: skrocona pomoc jak dotad
        }
        rebuildHud();
    }

    /**
     * Nowa gra z wybranym scenariuszem (preset nakladany PRZED startem petli).
     */
    void titleNewGame(Scenario scenario) {
        pendingSeaLevel = scenario != null ? scenario.seaLevel : 0.0;
        newWorld();
        powersUsed = 0;
        SimulationAppState s = stateManager.getState(SimulationAppState.class);
        if (s != null && scenario != null) {
            scenario.apply(s.getSimulation());
        }
        startGameFromTitle();
        if (scenario != null && !"sandbox".equals(scenario.key)) {
            showToast(scenarioGoalText(scenario), TOAST_OK);   // cel wyzwania od pierwszej sekundy
        }
    }

    /**
     * Tekst celu scenariusza (i18n z podstawieniem liczby dni).
     */
    static String scenarioGoalText(Scenario sc) {
        if (sc.surviveDays > 0) {
            return I18n.get("scenario.goal.survive").replace("{0}", String.valueOf(sc.surviveDays));
        }
        if (sc.dayLimit > 0) {
            return I18n.get("scenario.goal.race").replace("{0}", String.valueOf(sc.dayLimit));
        }
        return I18n.get("scenario.goal.classic").replace("{0}", String.valueOf(sc.victoryPop));
    }

    /**
     * Przycisk slotu w Load game: proba wczytania; porazka zostaje na tytule z
     * toastem.
     */
    void titleLoadSlot(int slot) {
        saveSlot = slot;
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null && sas.loadGame(saveFile())) {
            reloadRenderer();
            syncParamsFromSim();
            resetBanner();
            recall();
            playOn = sim() != null && sim().victoryAchieved;
            startGameFromTitle();
            showToast(I18n.get("msg.loaded", slotName()), TOAST_OK);
        } else {
            showToast(I18n.get("msg.loadfail", slotName()));
        }
    }

    // ===== nowy swiat / zapis / odczyt / zwyciestwo =====
    private void newWorld() {
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas == null) {
            return;
        }
        sas.newWorld(worldSize);
        pushParams();                 // przenies ustawienia praw swiata do nowej symulacji
        reloadRenderer();
        resetBanner();
        playOn = false;
        powersUsed = 0;
        keptAnnals = null;
        bannerShown = false;   // nowy swiat = nowa gra; bez tego flaga zostawala z poprzedniej
        victoryTimer = 0f;     // rozgrywki i checkVictory nie bylo wolane ANI RAZU
    }

    private String saveFile() {
        String n = saveSlot == 4 ? "autosave.dat" : ("save_" + saveSlot + ".dat");
        return new java.io.File(dataDir(), n).getAbsolutePath();
    }

    /** Zapis do pliku obok i dopiero potem na miejsce: przerwany nie psuje poprzedniego. */
    private boolean saveTo(SimulationAppState sas, java.io.File file) {
        java.io.File fresh = new java.io.File(file.getPath() + ".new");
        if (!sas.saveGame(fresh.getAbsolutePath()) || !SaveNote.replace(fresh, file)) {
            fresh.delete();
            return false;
        }
        SaveNote.write(file, sas.getSimulation(), powersUsed, annals);
        return true;
    }

    /** Licznik mocy i kronika z karteczki przy zapisie. */
    private void recall() {
        SaveNote n = SaveNote.read(new java.io.File(saveFile()));
        powersUsed = n != null && n.known ? n.powers : sim() != null ? sim().statGodPowers : 0;
        keptAnnals = n != null && !n.annals.isEmpty() ? n.annals : null;
        lastSeenEvent = null;
    }

    private List<Simulation.GameEvent> keptAnnals;

    Locale language() {
        return uiLocale;
    }

    SaveNote noteOf(int slot) {
        int was = saveSlot;
        saveSlot = slot;
        SaveNote n = SaveNote.read(new java.io.File(saveFile()));
        saveSlot = was;
        return n;
    }

    private String slotName() {
        return saveSlot == 4 ? "AUTO" : String.valueOf(saveSlot);
    }

    private void saveGame() {
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null && saveTo(sas, new java.io.File(saveFile()))) {
            showToast(I18n.get("msg.saved", slotName()), TOAST_OK);
        } else {
            showToast(I18n.get("msg.savefail"));
        }
    }

    private void loadGame() {
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null && sas.loadGame(saveFile())) {
            reloadRenderer();
            syncParamsFromSim();      // suwaki pokazuja prawa swiata z wczytanej gry
            resetBanner();
            recall();
            playOn = sim() != null && sim().victoryAchieved;   // zapis sprzed lat po zwyciestwie gra dalej
            showToast(I18n.get("msg.loaded", slotName()), TOAST_OK);
        } else {
            showToast(I18n.get("msg.loadfail", slotName()));
        }
    }

    private void resetEra() {
        worldEra = -1;
    }

    private void reloadRenderer() {
        resetEra();   // nowy/wczytany swiat: wiek wyliczy sie od nowa
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (r != null) {
            r.reloadWorld();
        }
    }

    private void resetBanner() {
        bannerShown = false;
        if (victoryBanner != null) {
            guiNode.detachChild(victoryBanner);
            victoryBanner = null;
        }
        closeAnnals();
        if (showHud) {
            rebuildHud();   // HUD od razu pokazuje stan nowego/wczytanego swiata
        }
        closeInspect();
    }

    private void showVictory(Tribe t) {
        endTribe = t;
        endWon = true;
        closeForEnd();
        layEnd();
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (r != null) {
            r.celebrateAt((float) t.homeX, (float) t.homeY);   // pokaz nad triumfatorem
        }
        Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.stinger("fireworks");
        }
    }

    private void showDefeat() {
        RenderAppState rd = stateManager.getState(RenderAppState.class);
        Simulation sd = sim();
        if (rd != null && sd != null) {
            Tribe last = null;
            for (Tribe t : sd.getTribes()) {
                if (t.granary != null) {
                    last = t;           // ostatnia znana osada = miejsce zaloby
                }
            }
            if (last != null) {
                rd.mournAt((float) last.homeX, (float) last.homeY);
            }
        }

        // Zawsze pokazuj ekran przegranej, nawet jeśli nie ma już żadnej osady do opłakiwania
        endTribe = null;
        endWon = false;
        closeForEnd();
        layEnd();
        // Zagraj dźwięk przegranej
        Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.stinger("defeat");
        }
    }

    /** Ekran koncowy ma byc czysty. */
    private void closeForEnd() {
        closeInspect();
        closeAnnals();
        if (showGod) {
            toggleGod();
        }
        if (showHelp) {
            toggleHelp();
        }
        if (overviewPanel != null) {
            guiNode.detachChild(overviewPanel);
            overviewPanel = null;
        }
    }

    /** Plansza konca gry: tytul, epitafium w czterech ramkach, przyciski. Takze po zmianie jezyka i skali. */
    private void layEnd() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        if (victoryBanner != null) {
            guiNode.detachChild(victoryBanner);
        }
        victoryBanner = new Container();
        victoryBanner.setBackground(panelBg());
        Label title = header(I18n.get(endWon ? "victory.title" : "defeat.title"));
        title.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        if (!endWon) {
            title.setColor(new ColorRGBA(1f, 0.35f, 0.30f, 1f));   // czerwien porazki
        }
        Type.set(title, 34f);
        victoryBanner.addChild(title);
        if (endWon && endTribe != null) {
            final int winId = endTribe.id;
            Button desc = Type.button(sim.surviveDays > 0 ? I18n.get("event.victory", tribeName(sim, winId))
                    : I18n.get("victory.desc", tribeName(sim, winId), sim.victoryPop));   // klik = kamera do triumfatora
            Type.set(desc, 20f);
            desc.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
            desc.addClickCommands((Command<Button>) src -> jumpToTribe(winId));
            victoryBanner.addChild(desc);
        } else {
            Label desc = new Label(I18n.get(endAllDead(sim) ? "defeat.desc" : "defeat.time"));
            Type.set(desc, 20f);
            desc.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
            victoryBanner.addChild(desc);
        }
        addEndStats(victoryBanner, sim);

        Container keys = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.X, Axis.Y,
                FillMode.Even, FillMode.Even));
        keys.addChild(endKey("btn.newworld", src -> newWorld()));
        if (endWon) {
            keys.addChild(endKey("btn.continue", src -> continueAfterBanner()));
        }
        keys.addChild(endKey("end.title", src -> openAnnals(0, false)));
        victoryBanner.addChild(keys);

        Vector3f size = victoryBanner.getPreferredSize();
        victoryBanner.setLocalTranslation((uiW() - size.x) * 0.5f, (uiH() + size.y) * 0.5f, 10);
        guiNode.attachChild(victoryBanner);
    }

    private static boolean endAllDead(Simulation sim) {
        for (Tribe t : sim.getTribes()) {
            if (sim.tribePopulation(t.id) > 0) {
                return false;
            }
        }
        return true;
    }

    private Button endKey(String key, Command<Button> cmd) {
        Button b = actionButton(key, cmd);
        Type.set(b, 20f);
        b.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        b.setInsets(new Insets3f(4f, 4f, 2f, 4f));
        return b;
    }

    private static final ColorRGBA PLAIN = new ColorRGBA(0.90f, 0.88f, 0.80f, 1f);

    /**
     * Epitafium swiata: liczby zbierane OD POCZATKU gry (pola stat* w
     * Simulation), a nie z obcietej kroniki. Pogrupowane, zeby dalo sie to
     * przeczytac.
     */
    private void addEndStats(Container banner, Simulation sim) {
        Container grid = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.Y, Axis.X,
                FillMode.Even, FillMode.Even));
        // --- CZAS I LUD ---
        Container a = flyoutBox();
        endLine(a, PLAIN, "end.days", (int) (sim.elapsed / sim.dayLength) + 1);
        endLine(a, PLAIN, "end.peak", sim.peakPopulation);
        endLine(a, PLAIN, "end.era", I18n.get("era." + eraIndex(sim.peakPopulation)));
        if (sim.peakTribeId >= 0) {
            endLine(a, PLAIN, "end.biggest", tribeName(sim, sim.peakTribeId), sim.peakTribePop);
        }
        int maxFort = 0;
        Tribe fortT = null;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                continue;   // martwe plemiona nie licza sie do epitafium
            }
            if (t.fortLevel > maxFort) {
                maxFort = t.fortLevel;
                fortT = t;
            }
        }
        if (fortT != null) {
            endLine(a, PLAIN, "end.max_fort", maxFort, tribeName(sim, fortT.id));
        }
        grid.addChild(a, 0, 0);

        // --- CYWILIZACJA ---
        Container b = flyoutBox();
        endLine(b, PLAIN, "end.tribes", sim.getTribes().size());
        endLine(b, PLAIN, "end.colonies", sim.statColonies);
        endLine(b, PLAIN, "end.techs", sim.statTechs);
        endLine(b, PLAIN, "end.monuments", sim.statMonuments);
        endLine(b, PLAIN, "end.leaders", sim.statLeaders);
        endLine(b, PLAIN, "end.migrations", sim.statMigrations);
        grid.addChild(b, 0, 1);

        // --- WOJNA I POKOJ ---
        Container c = flyoutBox();
        endLine(c, PLAIN, "end.wars", sim.statWars);
        endLine(c, PLAIN, "end.raids", sim.statRaids);
        endLine(c, PLAIN, "end.bandits", sim.statBanditRaids);
        endLine(c, PLAIN, "end.surrenders", sim.statSurrenders);
        endLine(c, new ColorRGBA(0.6f, 0.85f, 0.9f, 1f), "end.alliances", sim.statAlliances);
        endLine(c, new ColorRGBA(0.55f, 0.95f, 0.60f, 1f), "end.aid", sim.statAid);
        grid.addChild(c, 1, 0);

        // --- TWOJE PANOWANIE ---
        Container d = flyoutBox();
        endLine(d, HEADER_COLOR, "end.powers", powersUsed);
        endLine(d, new ColorRGBA(1f, 0.6f, 0.3f, 1f), "end.disasters", sim.statDisasters);
        Button deeds = Type.button(I18n.get("end.achievements",
                sim.unlockedAchievements.size(), Achievement.values().length));
        Type.set(deeds, 18f);
        deeds.setColor(new ColorRGBA(1f, 0.9f, 0.3f, 1f));
        deeds.addClickCommands((Command<Button>) src -> openAnnals(0, true));
        d.addChild(deeds);
        grid.addChild(d, 1, 1);
        banner.addChild(grid);
    }

    private static void endLine(Container box, ColorRGBA color, String key, Object... with) {
        Label l = new Label(I18n.get(key, with));
        Type.set(l, 18f);
        l.setColor(color);
        box.addChild(l);
    }

    // ===== pelna kronika i osiagniecia =====
    private void openAnnals(int page, boolean deeds) {
        closeAnnals();
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        annalsDeeds = deeds;
        annalsPanel = new Container();
        annalsPanel.setBackground(panelBg());
        Container tabs = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.X, Axis.Y,
                FillMode.Even, FillMode.Even));
        tabs.addChild(annalsTab(I18n.get("end.title"), !deeds, false));
        tabs.addChild(annalsTab(I18n.get("end.achievements", sim.unlockedAchievements.size(),
                Achievement.values().length), deeds, true));
        annalsPanel.addChild(tabs);

        Container box = flyoutBox();
        int pages = 1;
        if (deeds) {
            Container list = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.Y, Axis.X,
                    FillMode.Even, FillMode.Even));
            Achievement[] all = Achievement.values();
            int rows = (all.length + 1) / 2;
            for (int i = 0; i < all.length; i++) {
                boolean got = sim.unlockedAchievements.contains(all[i]);
                Label l = new Label((got ? "\u2022 " : "   ") + I18n.get(all[i].key) + "   ");
                l.setColor(got ? new ColorRGBA(1f, 0.9f, 0.3f, 1f) : new ColorRGBA(0.50f, 0.50f, 0.54f, 1f));
                list.addChild(l, i % rows, i / rows);
            }
            box.addChild(list);
        } else {
            pages = Math.max(1, (annals.size() + ANNALS_PAGE - 1) / ANNALS_PAGE);
            annalsPage = Math.max(0, Math.min(pages - 1, page));
            int newest = annals.size() - 1 - annalsPage * ANNALS_PAGE;
            for (int i = newest; i >= 0 && i > newest - ANNALS_PAGE; i--) {
                Simulation.GameEvent e = annals.get(i);
                String txt = I18n.get("chron.day", (int) (e.t / sim.dayLength) + 1) + " "
                        + told(sim, e);
                Label l;
                if (e.a >= 0) {
                    final int tid = e.a;
                    Button line = Type.button(txt);          // klik = kamera leci do tej osady
                    line.addClickCommands((Command<Button>) src -> jumpToTribe(tid));
                    l = line;
                } else {
                    l = new Label(txt);
                }
                l.setColor(chronColor(e.key));
                box.addChild(l);
            }
        }
        annalsPanel.addChild(box);

        Container keys = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.X, Axis.Y,
                FillMode.Even, FillMode.Even));
        if (!deeds && pages > 1) {
            Button back = actionButton("lic.prev", src -> openAnnals(annalsPage - 1, false));
            Button on = actionButton("lic.next", src -> openAnnals(annalsPage + 1, false));
            back.setEnabled(annalsPage > 0);
            on.setEnabled(annalsPage < pages - 1);
            back.setAlpha(annalsPage > 0 ? 1f : 0.4f);
            on.setAlpha(annalsPage < pages - 1 ? 1f : 0.4f);
            keys.addChild(back);
            keys.addChild(on);
        }
        keys.addChild(actionButton("ui.close", src -> closeAnnals()));
        for (com.jme3.scene.Spatial k : keys.getChildren()) {
            if (k instanceof Button b) {
                b.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
            }
        }
        annalsPanel.addChild(keys);
        styleFonts(annalsPanel, 18f);
        Vector3f size = annalsPanel.getPreferredSize();
        size = new Vector3f(Math.max(size.x, 620f), size.y, size.z);
        annalsPanel.setPreferredSize(size);
        annalsPanel.setLocalTranslation((uiW() - size.x) * 0.5f, (uiH() + size.y) * 0.5f, 14);
        guiNode.attachChild(annalsPanel);
    }

    private Button annalsTab(String text, boolean open, boolean deeds) {
        Button b = Type.button(text);
        b.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        b.setColor(open ? HEADER_COLOR : new ColorRGBA(0.65f, 0.62f, 0.56f, 1f));
        b.addClickCommands((Command<Button>) src -> openAnnals(0, deeds));
        return b;
    }

    private void closeAnnals() {
        if (annalsPanel != null) {
            guiNode.detachChild(annalsPanel);
            annalsPanel = null;
        }
    }

    /** Zdarzenia drobne: zostaja w pelnej kronice, nie zajmuja miejsca w HUD. */
    private static boolean minor(String key) {
        return switch (key) {
            case "event.clear", "event.clear_sky", "event.rain", "event.fire.out", "event.pests", "event.remembrance",
                 "event.research.start", "event.retrain", "event.achievement" ->
                true;
            default ->
                false;
        };
    }

    @Override
    public void simpleUpdate(float tpf) {
        if (inTitle) {
            ageNotes(tpf);                                  // toasty (np. pusty slot) zyja i tu
            return;
        }
        if (displayCooldown > 0f) {
            displayCooldown -= tpf;
        }
        if (tpf > 0) {
            fpsAvg = fpsAvg * 0.9f + (1f / tpf) * 0.1f;
        }
        keepUp(tpf);
        titleTimer += tpf;
        if (titleTimer >= 0.5f) {
            titleTimer = 0f;
            getContext().setTitle(I18n.get("app.title") + "  -  " + I18n.get("app.fps", Math.round(fpsAvg)));
        }

        if (terrainDirty) {
            terrainTimer += tpf;
            if (terrainTimer >= TERRAIN_REBUILD_DELAY) {
                terrainDirty = false;
                reloadRenderer();     // jedna przebudowa reliefu na pociagniecie pedzla
            }
        }

        if (showHud) {
            hudTimer += tpf;
            if (hudTimer >= 1.0f) {
                hudTimer = 0f;
                rebuildHud();
            }
        }
        checkEra();

        pollEventsForToasts();   // przed dzwiekami: to one odhaczaja zdarzenia jako widziane
        pollEventsForSound();

        Simulation seasonSim = sim();

        // Animacja wysuwania paneli (Slide-in)
        for (int i = animatingPanels.size() - 1; i >= 0; i--) {
            Container p = animatingPanels.get(i);
            Float tx = p.getUserData("targetX");
            Float ty = p.getUserData("targetY");
            if (tx == null || ty == null) {
                animatingPanels.remove(i);
                continue;
            }
            float cx = p.getLocalTranslation().x;
            float cy = p.getLocalTranslation().y;

            float nx = cx + (tx - cx) * Math.min(1, tpf * UI_ANIM_SPEED);
            float ny = cy + (ty - cy) * Math.min(1, tpf * UI_ANIM_SPEED);
            p.setLocalTranslation(nx, ny, p.getLocalTranslation().z);

            if (Math.abs(tx - nx) < 0.5f && Math.abs(ty - ny) < 0.5f) {
                p.setLocalTranslation(tx, ty, p.getLocalTranslation().z);
                animatingPanels.remove(i);
            }
        }
        if (seasonSim != null) {
            int seg = (int) (seasonSim.seasonPhase() * 4) % 4;
            if (lastSeason < 0) {
                lastSeason = seg;                       // start/F9: nie dzwon od razu
            } else if (seg != lastSeason) {
                int prev = lastSeason;
                lastSeason = seg;
                Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
                if (ss != null) {
                    ss.stinger("season" + seg);   // season0..3
                }
                // osiągnięcie: przetrwanie zimy (wiosna po zimie)
                if (prev == 3 && seg == 0) {
                    for (Tribe t : seasonSim.getTribes()) {
                        if (seasonSim.tribePopulation(t.id) > 0) {
                            seasonSim.unlock(Achievement.SURVIVE_WINTER);
                            break;
                        }
                    }
                }
            }
        }

        updateHover(tpf);

        RenderAppState brushR = stateManager.getState(RenderAppState.class);
        if (brushR != null) {
            float br = 0f;
            boolean sq = false;
            if (showGod && selectedBrush != null && selectedBrush != Brush.INSPECT) {
                boolean terrain = selectedBrush == Brush.WATER || selectedBrush == Brush.GRASS
                        || selectedBrush == Brush.FOREST || selectedBrush == Brush.SAND;
                if (terrain) {
                    br = brushRadius;
                    sq = true;
                } else {
                    br = switch (selectedBrush) {      // tyle, ile moc naprawde obejmie
                        case BOLT, FORTIFY ->
                            0.6f;                      // celownik
                        case FIRE, BLESS, BLOOM, PLAGUE ->
                            brushRadius + 2;
                        case QUAKE ->
                            brushRadius + 3;
                        case METEOR ->
                            brushRadius + 4;
                        case ERASE ->
                            brushRadius;
                        default ->
                            0f;
                    };
                }
            }
            // DODANE: pedzle, ktore dotad nie mialy podgladu (zwierzeta, rosliny, zloza).
            // Wchodzi TYLKO gdy zadna z istniejacych galezi nie ustawila promienia,
            // wiec teren i kleski dzialaja dokladnie jak dotad.
            if (br == 0f && showGod && selectedBrush != null && selectedBrush != Brush.INSPECT) {
                br = brushRadius;   // okragly i skalowalny jak pozostale pedzle
            }
            brushR.setBrushPreview(br, sq);
        }

        SimulationAppState sasAuto = stateManager.getState(SimulationAppState.class);
        if (sasAuto != null && !sasAuto.paused && !bannerShown) {
            autosaveTimer -= tpf;
            if (autosaveTimer <= 0f) {
                autosaveTimer = AUTOSAVE_INTERVAL;
                if (saveTo(sasAuto, new java.io.File(dataDir(), "autosave.dat"))) {
                    showToast(I18n.get("msg.autosave"), TOAST_OK);
                }
            }
        }

        if (inspectPanel != null) {
            inspectTimer += tpf;
            if (inspectTimer >= 1.0f) {
                inspectTimer = 0f;
                rebuildInspect();
            }
        }

        ageNotes(tpf);

        if (!bannerShown && !playOn) {
            victoryTimer += tpf;
            if (victoryTimer >= 1.0f) {
                victoryTimer = 0f;
                Simulation sim = sim();
                if (sim != null) {
                    Tribe w = sim.checkVictory();
                    if (w != null) {
                        bannerShown = true;
                        showVictory(w);
                    } else if (sim.checkDefeat()) {
                        bannerShown = true;
                        showDefeat();
                    }
                }
            }
        }
    }

    // ===== dzwieki zdarzen kroniki =====
    /**
     * Wykrywa zdarzenia nowsze od ostatnio widzianego i gra dla nich stingery.
     */
    private void pollEventsForSound() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        List<Simulation.GameEvent> ev = sim.events;
        if (ev.isEmpty()) {
            lastSeenEvent = null;
            return;
        }
        int idx = -1;
        for (int i = ev.size() - 1; i >= 0; i--) {
            if (ev.get(i) == lastSeenEvent) {
                idx = i;
                break;
            }
        }
        if (lastSeenEvent == null || idx < 0) {
            lastSeenEvent = ev.get(ev.size() - 1);   // start/F9/F8: nie odgrywaj historii
            return;
        }
        Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
        RenderAppState r = stateManager.getState(RenderAppState.class);
        for (int i = idx + 1; i < ev.size(); i++) {
            Simulation.GameEvent e = ev.get(i);
            if (ss != null) {
                ss.stinger(stingerFor(e.key));
            }
            if (r != null && "event.festival".equals(e.key)) {
                r.feast(e.a);
            }
            // wizualny alarm nad atakowana osada
            if (r != null && ("event.war".equals(e.key) || "event.raid".equals(e.key))) {
                int victim = e.b;
                for (Tribe t : sim.getTribes()) {
                    if (t.id == victim && t.granary != null) {
                        r.alarmAt((float) t.homeX, (float) t.homeY);
                        break;
                    }
                }
            }
        }
        lastSeenEvent = ev.get(ev.size() - 1);
    }

    /**
     * Wykrywa nowe zdarzenia i pokazuje toast dla osiągnięć i technologii.
     */
    private void pollEventsForToasts() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        List<Simulation.GameEvent> evts = sim.events;
        if (evts.isEmpty()) {
            return;
        }
        int idx = -1;
        for (int i = evts.size() - 1; i >= 0; i--) {
            if (evts.get(i) == lastSeenEvent) {
                idx = i;
                break;
            }
        }
        if (lastSeenEvent == null || idx < 0) {
            annals.clear();              // start, F8 albo F9: kronika od tego, co swiat pamieta
            annals.addAll(keptAnnals != null ? keptAnnals : evts);
            keptAnnals = null;
            return;
        }
        for (int i = idx + 1; i < evts.size(); i++) {
            Simulation.GameEvent ev = evts.get(i);
            if (ev == null) {
                continue;
            }
            annals.add(ev);
            if (annals.size() > ANNALS) {
                annals.remove(0);
            }
            announce(sim, ev);
            if ("event.achievement".equals(ev.key) && ev.b >= 0) {
                Achievement[] vals = Achievement.values();
                if (ev.b < vals.length) {
                    showToast(I18n.get("ach.prefix") + " " + I18n.get(vals[ev.b].key),
                            new ColorRGBA(1f, 0.9f, 0.3f, 1f));
                }
            }
            if ("event.research.done".equals(ev.key)) {
                Tribe rt = null;
                for (Tribe t : sim.getTribes()) {
                    if (t.id == ev.a) {
                        rt = t;
                        break;
                    }
                }
                if (rt != null) {
                    Tech lastTech = null;
                    for (Tech tech : rt.researchedTechs) {
                        if (lastTech == null || tech.ordinal() > lastTech.ordinal()) {
                            lastTech = tech;
                        }
                    }
                    if (lastTech != null) {
                        String tname = rt.name != null ? rt.name : "#" + rt.id;
                        showToast(I18n.get("msg.tech.done", tname, I18n.get(lastTech.key)),
                                new ColorRGBA(0.4f, 0.85f, 1f, 1f));
                    }
                }
            }

            // Specjalny toast po ukończeniu całego drzewa technologii (ENGINEERING)
            if ("event.engineering_complete".equals(ev.key)) {
                Tribe et = null;
                for (Tribe t : sim.getTribes()) {
                    if (t.id == ev.a) {
                        et = t;
                        break;
                    }
                }
                if (et != null) {
                    String tname = et.name != null ? et.name : "#" + et.id;
                    showToast(I18n.get("msg.tech_tree_complete", tname),
                            new ColorRGBA(1f, 0.85f, 0.3f, 1f));
                }
            }
        }
    }

    /** Zdarzenie kroniki slowami. */
    private String told(Simulation sim, Simulation.GameEvent e) {
        if (e.a < 0 && "event.plague".equals(e.key)) {
            return I18n.get("event.plague.god");     // zeslana przez gracza nie ma jednej osady
        }
        return I18n.get(e.key, tribeName(sim, e.a), tribeName(sim, e.b));
    }

    /** Wiesci, ktorych gracz nie moze przegapic: takze na srodku ekranu, nie tylko w kronice. */
    private void announce(Simulation sim, Simulation.GameEvent ev) {
        switch (ev.key) {
            case "event.prayer" -> {
                for (Prayer p : sim.prayers) {
                    if (p.tribeId == ev.a) {
                        showToast(I18n.get(p.key(), tribeName(sim, ev.a)) + "  \u00bb " + answer(p.kind),
                                new ColorRGBA(1f, 0.92f, 0.55f, 1f));
                    }
                }
            }
            case "event.prayer.answered", "event.monument", "event.colony", "event.ally", "event.extinct",
                 "event.plague", "event.conquest", "event.surrender", "event.warband", "event.rout", "event.raid" ->
                showToast(told(sim, ev), chronColor(ev.key));
            default -> {
            }
        }
    }

    private static String stingerFor(String eventKey) {
        return switch (eventKey) {
            case "event.war", "event.winter_war" ->
                "war";
            case "event.ally" ->
                "ally";
            case "event.peace" ->
                "peace";
            case "event.colony" ->
                "colony";
            case "event.trade" ->
                "trade";
            case "event.raid" ->
                "raid";
            case "event.festival" ->
                "festival";
            case "event.monument" ->
                "monument";
            case "event.migrate" ->
                "migrate";
            case "event.plague" ->
                "plague";
            case "event.plague.end" ->
                "peace";
            case "event.extinct" ->
                "extinct";
            case "event.victory" ->
                "victory";
            case "event.defeat" ->
                "defeat";
            case "event.aid" ->
                "caravan";
            case "event.refugees" ->
                "migrate";   // rog wedrowki (stinger istnieje)
            case "event.alliance.end" ->
                "peace";   // pojedynczy, chlodny dzwoneczek (istnieje)
            case "event.feud.end" ->
                "peace";
            case "event.tension" ->
                "raid";   // dwa krotkie rogi - niepokoj (stinger istnieje)
            case "event.remembrance" ->
                "sage";   // dzwon i ciche dzwoneczki (stinger istnieje)
            case "event.leader.dead" ->
                "extinct";     // zaloba (istnieje)
            case "event.leader.new" ->
                "fortify";      // dumny rog wznoszacy (istnieje)
            case "event.muster" ->
                "fortify";   // stuk i rog zbiorki (istnieje)
            case "event.warband" ->
                "war";      // pelny rog wojenny (istnieje)
            case "event.rout" ->
                "defeat";
            case "event.surrender" ->
                "repel";
            case "event.prayer" ->
                "sage";
            case "event.prayer.answered" ->
                "bless";
            case "event.prayer.unheard" ->
                "plague";
            case "event.conquest" ->
                "war";
            default ->
                "";                            // pogoda ma wlasna warstwe ambientu
        };
    }

    // ===== Lupa: inspekcja osady =====
    /**
     * Klik Lupa: osada w promieniu 25 kafli -> panel; klik w pustke ->
     * zamkniecie.
     */
    private void inspectAt(Simulation sim, double wx, double wy) {
        Tribe best = null;
        double bd = 25.0;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null || sim.tribePopulation(t.id) == 0) {
                continue;
            }
            double d = Math.hypot(wx - t.homeX, wy - t.homeY);
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        if (best == null) {
            closeInspect();
            return;
        }
        inspectTribeId = best.id;
        if (showHelp) {
            toggleHelp();                // both stand at the left edge
            inspectTribeId = best.id;
        }
        rebuildInspect();
    }

    private void closeInspect() {
        if (inspectPanel != null) {
            guiNode.detachChild(inspectPanel);
            inspectPanel = null;
        }
        inspectTribeId = -1;
    }

    /**
     * Przebudowa panelu osady (co 1 s gdy otwarty - dane zyja).
     */
    private void rebuildInspect() {
        boolean firstOpen = inspectPanel == null;   // animuj tylko przy pierwszym otwarciu
        if (inspectPanel != null) {
            animatingPanels.remove(inspectPanel);   // stary panel opuszcza kolejke animacji
            guiNode.detachChild(inspectPanel);
            inspectPanel = null;
        }
        Simulation sim = sim();
        if (sim == null || inspectTribeId < 0) {
            return;
        }
        Tribe t = null;
        for (Tribe o : sim.getTribes()) {
            if (o.id == inspectTribeId) {
                t = o;
                break;
            }
        }
        if (t == null || t.granary == null || sim.tribePopulation(t.id) == 0) {
            inspectTribeId = -1;     // osada wymarla - panel znika
            return;
        }

        int pop = 0, adults = 0, sickCount = 0;
        int[] roles = new int[Npc.Role.values().length];
        for (Npc n : sim.getNpcs()) {
            if (n.dead || n.group != t.id) {
                continue;
            }
            pop++;
            if (n.adult()) {
                adults++;
            }
            if (n.sick) {
                sickCount++;
            }
            roles[n.role.ordinal()]++;
        }
        int huts = 0;
        for (Building b : sim.getBuildings()) {
            if (b.type == Building.Type.HUT && Math.hypot(b.x - t.homeX, b.y - t.homeY) <= 30) {
                huts++;
            }
        }
        int singles = 0;
        Building[] refs = {t.monument, t.forge, t.library, t.shrine, t.mill,
            t.bakery, t.well, t.healer, t.workshop, t.market, t.townhall,
            t.pen, t.bonfire, t.tavern};
        for (Building b : refs) {
            if (b != null) {
                singles++;
            }
        }
        StringBuilder allies = new StringBuilder(), foes = new StringBuilder();
        for (Tribe o : sim.getTribes()) {
            if (o == t || sim.tribePopulation(o.id) == 0) {
                continue;
            }
            String on = o.name != null ? o.name : "#" + o.id;
            if (sim.areAllied(t.id, o.id)) {
                allies.append(allies.length() > 0 ? ", " : "").append(on);
            } else if (sim.areHostile(t.id, o.id)) {
                foes.append(foes.length() > 0 ? ", " : "").append(on);
            }
        }

        inspectPanel = new Container();
        inspectPanel.setBackground(panelBg());
        inspectPanel.addChild(header(I18n.get("insp.title", t.name != null ? t.name : "#" + t.id)));
        inspectPanel.addChild(new Label(I18n.get("insp.people", pop, adults)));
        if (sickCount > 0) {
            inspectPanel.addChild(new Label(I18n.get("insp.sick", sickCount)));
        }
        inspectPanel.addChild(new Label(I18n.get("insp.roles1",
                roles[Npc.Role.FARMER.ordinal()], roles[Npc.Role.HUNTER.ordinal()], roles[Npc.Role.GATHERER.ordinal()])));
        inspectPanel.addChild(new Label(I18n.get("insp.roles2",
                roles[Npc.Role.BUILDER.ordinal()], roles[Npc.Role.WARRIOR.ordinal()],
                roles[Npc.Role.SCHOLAR.ordinal()], roles[Npc.Role.FISHER.ordinal()])));
        inspectPanel.addChild(new Label(I18n.get("insp.stock1",
                t.stock(Resource.WOOD), t.stock(Resource.STONE), t.stock(Resource.GOLD))));
        int maxFood = (int) (200 * t.storageBonus());
        inspectPanel.addChild(new Label(I18n.get("insp.stock2",
                t.stock(Resource.FOOD), maxFood, t.stock(Resource.FLOUR), t.stock(Resource.BREAD), t.stock(Resource.HERB))));
        inspectPanel.addChild(new Label(I18n.get("insp.state",
                fmt2(t.morale), fmt2(t.knowledge), t.livestock, t.fortLevel)));
        CollapsiblePanel bSec = hudSection("insp.have", inspectBuildOpen,
                v -> inspectBuildOpen = v);
        bSec.content.addChild(new Label(I18n.get("insp.buildings", singles, huts)));
        // ktore kluczowe budowle osada juz ma: obecne jasno, brakujace przygaszone
        // (dopisane PEN i BONFIRE - dotad nie pokazywaly sie mimo wybudowania)
        Building[] key = {t.monument, t.forge, t.library, t.shrine, t.mill,
            t.bakery, t.well, t.healer, t.workshop, t.market, t.townhall,
            t.pen, t.bonfire, t.tavern};
        String[] tags = I18n.get("insp.struct").split(" ");
        // trzy kolumny: czternascie wierszy wypychalo dol panelu poza ekran
        Container srow = columns();
        for (int i = 0; i < tags.length; i++) {
            tags[i] = tags[i].replace('_', ' ');   // "Town Hall" to jedna nazwa
        }
        for (int i = 0; i < key.length && i < tags.length; i++) {
            Building kb = key[i];
            if (kb != null) {
                // zbudowane: klikalny przycisk - klik podswietla ten budynek w osadzie
                Button tb = Type.button(tags[i]);
                tb.setColor(kb.unlit ? new ColorRGBA(0.55f, 0.55f, 0.58f, 1f)
                        : new ColorRGBA(0.55f, 0.92f, 0.55f, 1f));   // zimne ognisko = szare
                tb.addClickCommands((Command<Button>) s -> {
                    RenderAppState r = stateManager.getState(RenderAppState.class);
                    if (r != null) {
                        r.highlightBuilding((float) kb.x, (float) kb.y);
                    }
                });
                srow.addChild(tb, i / COLUMNS, i % COLUMNS);
            } else {
                Label tag = new Label(tags[i] + " ");
                tag.setColor(new ColorRGBA(0.45f, 0.45f, 0.50f, 1f));   // brak - szary
                srow.addChild(tag, i / COLUMNS, i % COLUMNS);
            }
        }
        bSec.content.addChild(srow);
        inspectPanel.addChild(bSec.root);
        inspectPanel.addChild(new Label(I18n.get("insp.relations",
                allies.length() == 0 ? "-" : allies.toString(),
                foes.length() == 0 ? "-" : foes.toString())));

        CollapsiblePanel tSec = hudSection("inspect.tech.title", inspectTechOpen,
                v -> inspectTechOpen = v);
        if (t.researchedTechs.isEmpty()) {
            tSec.content.addChild(new Label(I18n.get("inspect.tech.none")));
        } else {
            Container known = columns();
            int at = 0;
            for (Tech tech : t.researchedTechs) {
                Label tl = new Label(I18n.get(tech.key) + " ");
                tl.setColor(new ColorRGBA(0.5f, 0.9f, 0.5f, 1f));
                known.addChild(tl, at / COLUMNS, at % COLUMNS);
                at++;
            }
            tSec.content.addChild(known);
        }
        if (t.currentResearch != null) {
            float pct = (float) t.researchProgress / t.currentResearch.cost;

            // Pokazujemy aktualny bonus do szybkości badań (z technologii WRITING + biblioteka)
            float speedBonus = t.researchSpeedBonus();
            String speedInfo = String.format(Locale.US, " (x%.2f)", speedBonus);

            Label rl = new Label("  " + I18n.get(t.currentResearch.key) + speedInfo + "  " + ((int) (pct * 100)) + "%");
            rl.setColor(new ColorRGBA(0.9f, 0.85f, 0.4f, 1f));
            inspectPanel.addChild(rl);

            if (!t.researchBoosted) {
                Label noRes = new Label(I18n.get("inspect.tech.nores"));
                noRes.setColor(new ColorRGBA(0.85f, 0.55f, 0.4f, 1f));
                inspectPanel.addChild(noRes);
            }
        } else {
            Tech next = Tech.nextAfter(null);
            for (Tech done : t.researchedTechs) {
                Tech n = Tech.nextAfter(done);
                if (n != null) {
                    next = n;
                }
            }
            if (next != null && pop < next.popReq) {
                Label wl = new Label(I18n.get("inspect.tech.wait", next.popReq - pop));
                wl.setColor(new ColorRGBA(0.7f, 0.7f, 0.7f, 1f));
                inspectPanel.addChild(wl);
            }
        }

        inspectPanel.addChild(tSec.root);
        inspectPanel.addChild(new Label(I18n.get("insp.pressure",
                String.format(Locale.US, "%.1f", t.migrationPressure))));
        String yes = I18n.get("hud.yes"), no = I18n.get("hud.no");
        inspectPanel.addChild(new Label(I18n.get("insp.goal", pop, sim.victoryPop,
                t.monument != null ? yes : no,
                hasLivingAlly(sim, t) ? yes : no)));
        inspectPanel.addChild(actionButton("ui.close", src -> closeInspect()));
        styleFonts(inspectPanel, 18f);   // czcionka jak w G i H; przed pomiarem, bo zmienia rozmiar
        Vector3f size = inspectPanel.getPreferredSize();
        float dock = showGod ? godBarTopY : 0f;
        float ix = 16f;                             // LEWY dolny rog
        float iy = size.y + dock + 28f;             // wyrazny odstep, panel nie dotyka listwy
        iy = Math.min(iy, uiH() - 16f);   // ...ale nie wyzej niz gorna krawedz ekranu

        inspectPanel.setUserData("targetX", ix);
        inspectPanel.setUserData("targetY", iy);

        inspectTopY = iy;
        inspectLeftX = ix + size.x;   // prawa krawedz panelu stojacego po lewej (granica filtra klikniec)
        if (firstOpen) {
            inspectPanel.setLocalTranslation(-size.x, iy, 5);   // wjazd z LEWEJ krawedzi
            animatingPanels.add(inspectPanel);
        } else {
            inspectPanel.setLocalTranslation(ix, iy, 5);
        }
        guiNode.attachChild(inspectPanel);
        if (godFlyout != null && godFlyoutLeftX < inspectLeftX + 8f) {
            repositionGodFlyout();    // the open section steps aside
        }
    }

    /** Number of columns of the lists in the settlement panel. */
    private static final int COLUMNS = 3;

    private static Container columns() {
        return new Container(new com.simsilica.lemur.component.SpringGridLayout(
                com.simsilica.lemur.Axis.Y, com.simsilica.lemur.Axis.X,
                com.simsilica.lemur.FillMode.Even, com.simsilica.lemur.FillMode.Even));
    }

    private static String fmt2(double v) {
        return String.format(Locale.US, "%.2f", v);
    }

    private void setWeather(Simulation.Weather w) {
        Simulation sim = sim();
        if (sim != null) {
            sim.godSetWeather(w);
        }
        if (showHud) {
            rebuildHud();   // HUD od razu pokazuje nowa pogode
        }
    }

    /**
     * Zmiana promienia pedzla (klawisze [ ]); suwak w panelu pozostaje
     * zsynchronizowany.
     */
    private void setBrushRadius(int r) {
        brushRadius = Math.max(1, Math.min(6, r));
        if (radiusLabel != null) {
            radiusLabel.setText(radiusText());
        }
    }

    /**
     * F: sledz mieszkanca najblizszego kursorowi (do 6 kafli); F ponownie
     * konczy.
     */
    private void toggleFollow() {
        RenderAppState r = stateManager.getState(RenderAppState.class);
        Simulation sim = sim();
        if (r == null || sim == null) {
            return;
        }
        if (r.getFollowed() != null) {
            r.stopFollow();
            showToast(I18n.get("msg.follow.off"), TOAST_OK);
            return;
        }
        Vector3f p = r.pickGround(inputManager.getCursorPosition());
        if (p == null) {
            return;
        }
        Npc best = null;
        double bd = 6.0;
        for (Npc n : sim.getNpcs()) {
            if (n.dead) {
                continue;
            }
            double d = Math.hypot(n.x - p.x, n.y - p.z);
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        if (best != null) {
            r.follow(best);
            showToast(I18n.get("msg.follow"), TOAST_OK);
        }
    }

    /**
     * F10: tryb foto - chowa caly interfejs i przywraca dokladnie zapamietany
     * uklad.
     */
    private void toggleUi() {
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (!uiHidden) {
            savedHelp = showHelp;
            savedGod = showGod;
            savedHud = showHud;
            savedMap = r != null && r.isMinimapVisible();
            savedLabels = r != null && r.isNameLabelsVisible();
            if (r != null) {
                r.setNameLabelsVisible(false);
            }
            if (showHelp) {
                toggleHelp();
            }
            if (showGod) {
                toggleGod();
            }
            if (showHud) {
                toggleHud();
            }
            closeInspect();
            notes.clear();
            layNotes();
            if (r != null) {
                r.setMinimapVisible(false);
            }
            uiHidden = true;
        } else {
            if (savedHelp) {
                toggleHelp();
            }
            if (savedGod) {
                toggleGod();
            }
            if (savedHud) {
                toggleHud();
            }
            if (r != null) {
                r.setMinimapVisible(savedMap);
            }
            if (r != null) {
                r.setNameLabelsVisible(savedLabels);
            }
            uiHidden = false;
        }
    }

    /**
     * Preset trudnosci ustawia komplet praw swiata naraz (obowiazuje od zaraz;
     * rozmiar od F8).
     */
    private void applyPreset() {
        switch (difficulty) {
            case 0 -> {
                vegMul = 1.6;
                seasonSev = 0.5;
                animalCap = 1.5;
                victoryGoal = 30;
                dayLimit = 0;
            }
            case 2 -> {
                vegMul = 0.8;
                seasonSev = 1.4;
                animalCap = 0.8;
                victoryGoal = 70;
                dayLimit = 0;
            }
            case 3 -> {
                vegMul = 1.0;
                seasonSev = 1.2;
                animalCap = 1.0;
                victoryGoal = 100;
                dayLimit = 200;
            }
            default -> {
                vegMul = 1.0;
                seasonSev = 1.0;
                animalCap = 1.0;
                victoryGoal = 50;
                dayLimit = 0;
            }
        }
        vegLabel.setText(fmtParam("param.veg", vegMul));
        seasonLabel.setText(fmtParam("param.season", seasonSev));
        capLabel.setText(fmtParam("param.cap", animalCap));
        goalLabel.setText(I18n.get("param.goal", victoryGoal));
        limitLabel.setText(limitText());
        pushParams();
    }

    private String difficultyKey() {
        return switch (difficulty) {
            case 0 ->
                "diff.calm";
            case 2 ->
                "diff.hard";
            case 3 ->
                "diff.marathon";
            default ->
                "diff.classic";
        };
    }

    /**
     * Tekst limitu dni: 0 = tryb swobodny.
     */
    private String limitText() {
        return I18n.get("param.timelimit", dayLimit == 0 ? I18n.get("param.off") : String.valueOf(dayLimit));
    }

    /**
     * Glosnosc samej muzyki, o krok w gore lub w dol; 0 = bez muzyki.
     */
    void stepMusic(int by) {
        musMul = clamp(musMul + 0.25 * by, 0.0, 1.5);
        prefs.putDouble("music", musMul);
        Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.setMusic(musMul);
        }
        if (musLabel != null) {
            musLabel.setText(musicText());
        }
    }

    /** Glosnosc wszystkiego, o krok; z ekranu tytulowego i z panelu Boga. */
    void stepVolume(int by) {
        volMul = clamp(volMul + 0.25 * by, 0.0, 2.5);
        applyVolume();
        if (volLabel != null) {
            volLabel.setText(volumeText());
        }
    }

    String musicText() {
        return fmtParam("param.music", musMul);
    }

    String volumeText() {
        return fmtParam("param.volume", volMul);
    }

    /**
     * Glosnosc: mnoznik na domyslne 0.20 syntezatora.
     */
    private void applyVolume() {
        Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
        if (ss != null) {
            ss.setVolume(0.20 * volMul);
            prefs.putDouble("volume", volMul);
        }
    }

    /**
     * Tempo symulacji 1/2/4; ustawienie tempa zdejmuje pauze.
     */
    private void setSpeed(int s) {
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas == null) {
            return;
        }
        sas.timeScale = s;
        sas.paused = false;
        if (showHud) {
            rebuildHud();
        }
    }

    /**
     * Pora roku z fazy (segmenty jak w rendererze: wiosna-lato-jesien-zima).
     */
    private static String seasonKey(double phase) {
        return switch ((int) (phase * 4) % 4) {
            case 0 ->
                "season.spring";
            case 1 ->
                "season.summer";
            case 2 ->
                "season.autumn";
            default ->
                "season.winter";
        };
    }

    private static String weatherKey(Simulation.Weather w) {
        return switch (w) {
            case RAIN ->
                "weather.rain";
            case DROUGHT ->
                "weather.drought";
            case BLIZZARD ->
                "weather.blizzard";
            default ->
                "weather.clear";
        };
    }

    /**
     * Panel przegladu: lista wszystkich zywych osad wg wyniku zwyciestwa,
     * klikalna (skok kamery).
     */
    private void toggleOverview() {
        if (overviewPanel != null) {
            guiNode.detachChild(overviewPanel);
            overviewPanel = null;
            return;
        }
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        java.util.List<Tribe> live = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                live.add(t);
            }
        }
        live.sort((a, b) -> Double.compare(candidateScore(sim, b), candidateScore(sim, a)));
        overviewPanel = new Container();
        overviewPanel.setBackground(panelBg());
        overviewPanel.addChild(header(I18n.get("overview.title")));
        if (live.isEmpty()) {
            overviewPanel.addChild(new Label(I18n.get("overview.empty")));
        } else {
            RenderAppState rov = stateManager.getState(RenderAppState.class);
            int threatId = rov != null ? rov.getBanditTargetId() : -1;
            Container table = new Container(new com.simsilica.lemur.component.SpringGridLayout(Axis.Y, Axis.X,
                    FillMode.Even, FillMode.Even));
            String[] heads = {"mm.settlement", "overview.people", "overview.morale", "overview.know",
                "overview.build", "overview.fort", "overview.allies", "overview.foes"};
            for (int c = 0; c < heads.length; c++) {
                table.addChild(cell(I18n.get(heads[c]), c, new ColorRGBA(0.72f, 0.68f, 0.58f, 1f)), 0, c);
            }
            int line = 0;
            for (Tribe t : live) {
                int bld = 0;
                Building[] refs = {t.monument, t.forge, t.library, t.shrine, t.mill,
                    t.bakery, t.well, t.healer, t.workshop, t.market, t.townhall,
                    t.pen, t.bonfire, t.tavern};
                for (Building b : refs) {
                    if (b != null) {
                        bld++;
                    }
                }
                int friends = 0, foes = 0;
                for (Tribe o : live) {
                    if (o != t && sim.areAllied(t.id, o.id)) {
                        friends++;
                    } else if (o != t && sim.areHostile(t.id, o.id)) {
                        foes++;
                    }
                }
                ColorRGBA ink = line == 0 ? new ColorRGBA(1f, 0.85f, 0.35f, 1f)       // lider - zloto
                        : t.id == threatId ? new ColorRGBA(1f, 0.45f, 0.4f, 1f)        // zagrozony - czerwien
                                : new ColorRGBA(0.90f, 0.88f, 0.80f, 1f);
                final int tid = t.id;
                Button name = Type.button(tribeName(sim, t.id));
                name.setColor(ink);
                name.addClickCommands((Command<Button>) s -> {
                    jumpToTribe(tid);
                    toggleOverview();
                });
                line++;
                table.addChild(name, line, 0);
                String[] v = {sim.tribePopulation(t.id) + " / " + sim.victoryPop, percent(t.morale), percent(t.knowledge),
                    bld + " / " + refs.length, String.valueOf(t.fortLevel), String.valueOf(friends), String.valueOf(foes)};
                for (int c = 0; c < v.length; c++) {
                    table.addChild(cell(v[c], c + 1, ink), line, c + 1);
                }
            }
            overviewPanel.addChild(table);
        }
        overviewPanel.addChild(actionButton("ui.close", src -> toggleOverview()));
        styleFonts(overviewPanel, 18f);
        Vector3f size = overviewPanel.getPreferredSize();
        overviewPanel.setLocalTranslation((uiW() - size.x) * 0.5f,
                (uiH() + size.y) * 0.5f, 10);   // srodek ekranu
        guiNode.attachChild(overviewPanel);
    }

    private static Label cell(String text, int column, ColorRGBA color) {
        Label l = new Label(text);
        l.setColor(color);
        l.setInsets(new Insets3f(2f, 10f, 2f, 10f));
        l.setTextHAlignment(column == 0 ? com.simsilica.lemur.HAlignment.Left : com.simsilica.lemur.HAlignment.Center);
        return l;
    }

    private static String percent(double v) {
        return Math.round(100 * v) + "%";
    }

    // ===== HUD celu gry i kronika =====
    private void toggleHud() {
        showHud = !showHud;
        if (showHud) {
            rebuildHud();
        } else if (hudPanel != null) {
            guiNode.detachChild(hudPanel);
            hudPanel = null;
        }
    }

    /**
     * Indeks wieku swiata wg szczytu populacji: rosnie monotonicznie (ery nie
     * cofaja sie).
     */
    private int eraIndex(int peak) {
        if (peak >= 80) {
            return 4;   // Wiek Legend
        }
        if (peak >= 50) {
            return 3;   // Zloty Wiek
        }
        if (peak >= 30) {
            return 2;   // Wiek Wzrostu
        }
        if (peak >= 15) {
            return 1;   // Wiek Osad
        }
        return 0;                    // Wiek Zarania
    }

    /**
     * Awans wieku: gdy szczyt populacji przekroczy prog, oglos nowa ere (toast
     * + kronika + fanfara).
     */
    private void checkEra() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        int e = eraIndex(sim.peakPopulation);
        if (worldEra < 0) {
            worldEra = e;
            return;
        }   // pierwsza inicjalizacja bez ogloszenia
        if (e > worldEra) {
            worldEra = e;
            String name = I18n.get("era." + e);
            showToast(I18n.get("msg.era", name), new ColorRGBA(1f, 0.85f, 0.4f, 1f));
            sim.addEvent("event.era" + e, -1, -1);
            Soundscape ss = stateManager.getState(SimulationAppState.class).getSoundscape();
            if (ss != null) {
                ss.stinger("festival");   // podniosly motyw awansu ery
            }
        }
    }

    /**
     * Zegar doby w HUD: segmentowy pasek postepu doby + ikona i nazwa pory
     * (swit/dzien/zmierzch/noc). Pomaga przewidziec noc - pore, gdy uderzaja
     * rozbojnicy.
     */
    private Label dayClockLabel(Simulation sim) {
        double frac = (sim.elapsed % sim.dayLength) / sim.dayLength;   // 0..1 pozycja w dobie
        int slot = (int) (frac * 12);                                 // 12 segmentow doby
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            bar.append(i == slot ? '\u2022' : '\u00b7');
        }
        String phaseKey;
        boolean night = sim.isNight();
        RenderAppState rr = stateManager.getState(RenderAppState.class);
        boolean blood = sim.globalEvent.isBloodMoon();
        if (blood) {
            phaseKey = "hud.bloodmoon";
        } // krwawy ksiezyc
        else if (night) {
            phaseKey = "hud.night";
        } // ksiezyc
        else if (frac < 0.30) {
            phaseKey = "hud.dawn";
        } // swit
        else if (frac < 0.70) {
            phaseKey = "hud.day2";
        } // slonce
        else {
            phaseKey = "hud.dusk";
        }                    // zmierzch
        Label l = new Label(I18n.get("hud.clock", bar.toString(), I18n.get(phaseKey)));
        l.setColor(blood ? new ColorRGBA(1f, 0.35f, 0.32f, 1f) // krwawy ksiezyc - czerwien
                : night ? new ColorRGBA(0.55f, 0.6f, 0.9f, 1f) // noc - chlodny blekit
                        : new ColorRGBA(1f, 0.85f, 0.5f, 1f));   // dzien - cieply zloty
        return l;
    }

    /**
     * Kolor wpisu kroniki wg typu zdarzenia: przemoc/zagrozenie czerwien,
     * triumf zloto, dobrobyt zielen, wiedza blekit, kleski zywiolowe pomarancz,
     * reszta neutralnie.
     */
    private ColorRGBA chronColor(String key) {
        if (key == null) {
            return new ColorRGBA(0.85f, 0.85f, 0.9f, 1f);
        }
        return switch (key) {
            case "event.war", "event.winter_war", "event.raid", "event.bandit", "event.bloodmoon" ->
                new ColorRGBA(1f, 0.4f, 0.35f, 1f);
            case "event.victory", "event.monument", "event.repel", "event.plenty", "event.era1", "event.era2", "event.era3", "event.era4" ->
                new ColorRGBA(1f, 0.85f, 0.35f, 1f); // triumf
            case "event.defeat", "event.extinct" ->
                new ColorRGBA(0.7f, 0.7f, 0.75f, 1f);                // zaloba
            case "event.festival", "event.bless", "event.trader", "event.caravan", "event.bloom" ->
                new ColorRGBA(0.55f, 0.92f, 0.55f, 1f);               // dobrobyt
            case "event.sage" ->
                new ColorRGBA(0.5f, 0.7f, 1f, 1f);                                      // wiedza
            case "event.fortify" ->
                new ColorRGBA(0.7f, 0.78f, 0.6f, 1f);                                // obrona
            case "event.fire", "event.quake", "event.bolt", "event.wildfire", "event.coldsnap" ->
                new ColorRGBA(1f, 0.6f, 0.3f, 1f);                // kataklizmy
            case "event.ally", "event.peace" ->
                new ColorRGBA(0.6f, 0.85f, 0.9f, 1f);                    // dyplomacja
            case "event.trade_route" ->
                new ColorRGBA(0.5f, 0.95f, 0.6f, 1f);                             // handel (jasna zieleń)
            case "event.raid.resources" ->
                new ColorRGBA(1f, 0.45f, 0.35f, 1f);                          // rabunek (czerwień)
            case "event.aid" ->
                new ColorRGBA(0.55f, 0.95f, 0.60f, 1f);
            case "event.crowded", "event.retrain" ->
                new ColorRGBA(0.85f, 0.85f, 0.55f, 1f);   // sprawy osadnicze - zolt
            case "event.refugees" ->
                new ColorRGBA(0.85f, 0.80f, 1f, 1f);
            case "event.alliance.end" ->
                new ColorRGBA(0.80f, 0.78f, 0.70f, 1f);   // wygasle - szarawe
            case "event.feud.end" ->
                new ColorRGBA(0.70f, 0.90f, 0.80f, 1f);       // ulga - chlodna zielen
            case "event.tension" ->
                new ColorRGBA(1f, 0.75f, 0.35f, 1f);   // ostrzegawczy bursztyn
            case "event.remembrance" ->
                new ColorRGBA(0.95f, 0.88f, 0.65f, 1f);   // cieply blask swiec
            case "event.leader.dead" ->
                new ColorRGBA(0.75f, 0.72f, 0.80f, 1f);   // zalobny fiolet
            case "event.leader.new" ->
                new ColorRGBA(1f, 0.88f, 0.45f, 1f);       // zloto korony
            case "event.muster" ->
                new ColorRGBA(1f, 0.80f, 0.40f, 1f);
            case "event.warband" ->
                new ColorRGBA(1f, 0.45f, 0.35f, 1f);
            case "event.rout" ->
                new ColorRGBA(0.95f, 0.55f, 0.45f, 1f);
            case "event.surrender" ->
                new ColorRGBA(1f, 0.85f, 0.50f, 1f);
            case "event.conquest" ->
                new ColorRGBA(1f, 0.35f, 0.30f, 1f);   // wojna zaborcza - mocna czerwien
            default ->
                new ColorRGBA(0.85f, 0.85f, 0.9f, 1f);                                            // neutralne
        };
    }

    /**
     * Przebudowa HUD od zera (raz na sekunde - tanio, jak dawny panel
     * statystyk).
     */
    private void rebuildHud() {
        if (hudPanel != null) {
            guiNode.detachChild(hudPanel);
        }
        Simulation sim = sim();
        if (sim == null || inTitle) {      // na tytule zmiana jezyka albo okna nie moze go wywolac
            hudPanel = null;
            return;
        }

        hudPanel = new Container();
        hudPanel.setBackground(panelBg());
        hudPanel.addChild(header(I18n.get("hud.title")));

        // --- SEKCJA: stan swiata ---
        CollapsiblePanel stSec = hudSection("hud.sec.status", hudStatusOpen, v -> hudStatusOpen = v);
        if (sim.surviveDays > 0) {
            int day = (int) (sim.elapsed / sim.dayLength) + 1;
            Label gl = new Label(I18n.get("hud.goal.survive", Math.min(day, sim.surviveDays), sim.surviveDays));
            if (sim.surviveDays - day < 5) {
                gl.setColor(new ColorRGBA(0.55f, 0.95f, 0.55f, 1f));   // finisz blisko - zielono
            }
            stSec.content.addChild(gl);
        } else {
            stSec.content.addChild(new Label(I18n.get("hud.goal", sim.victoryPop)));
        }
        stSec.content.addChild(new Label(I18n.get("hud.weather", I18n.get(weatherKey(sim.weather)))));
        stSec.content.addChild(new Label(I18n.get("hud.day",
                (int) (sim.elapsed / sim.dayLength) + 1, I18n.get(seasonKey(sim.seasonPhase())))));
        stSec.content.addChild(dayClockLabel(sim));
        stSec.content.addChild(new Label(I18n.get("hud.era", I18n.get("era." + eraIndex(sim.peakPopulation)))));
        int worldPop = 0;
        int aliveTribes = 0;
        for (Tribe t : sim.getTribes()) {
            int tp = sim.tribePopulation(t.id);
            worldPop += tp;
            if (t.granary != null && tp > 0) {
                aliveTribes++;
            }
        }
        stSec.content.addChild(new Label(I18n.get("hud.world", worldPop, aliveTribes)));
        if (sim.dayLimit > 0) {
            int day = (int) (sim.elapsed / sim.dayLength) + 1;
            int left = Math.max(0, sim.dayLimit - day + 1);
            Label tl = new Label(I18n.get("hud.timeleft", left));
            if (left <= 5) {
                tl.setColor(new ColorRGBA(1f, 0.4f, 0.3f, 1f));   // ostatnie dni na czerwono
            }
            stSec.content.addChild(tl);
        }
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null) {
            if (sas.paused) {
                stSec.content.addChild(header(I18n.get("hud.paused")));
            } else if (sas.timeScale > 1) {
                stSec.content.addChild(new Label(I18n.get("hud.speed", sas.timeScale)));
            }
            if (!sas.paused && !bannerShown) {
                stSec.content.addChild(new Label(I18n.get("hud.autosave", (int) Math.ceil(autosaveTimer))));
            }
        }
        hudPanel.addChild(stSec.root);

        // --- SEKCJA: prosby ludu (klik = kamera leci do modlacej sie osady) ---
        if (!sim.prayers.isEmpty()) {
            CollapsiblePanel prSec = hudSection("hud.sec.prayers", hudPrayersOpen, v -> hudPrayersOpen = v);
            for (Prayer p : sim.prayers) {
                int secs = (int) Math.ceil(p.left);
                Button line = Type.button(I18n.get(p.key(), tribeName(sim, p.tribeId))
                        + "  \u00bb " + answer(p.kind) + " (" + secs + "s)");
                line.setColor(new ColorRGBA(1f, 0.92f, 0.55f, 1f));
                final int tid = p.tribeId;
                line.addClickCommands((Command<Button>) src -> jumpToTribe(tid));
                prSec.content.addChild(line);
            }
            hudPanel.addChild(prSec.root);
        }

        // --- SEKCJA: lider wyscigu ---
        Tribe best = bestCandidate(sim);
        if (best != null) {
            CollapsiblePanel ldSec = hudSection("hud.sec.leader", hudLeaderOpen, v -> hudLeaderOpen = v);
            int pop = sim.tribePopulation(best.id);
            boolean ally = hasLivingAlly(sim, best);
            Button bestBtn = Type.button(I18n.get("hud.best", tribeName(sim, best.id)));
            bestBtn.setColor(HEADER_COLOR);
            final int bestId = best.id;
            bestBtn.addClickCommands((Command<Button>) src -> jumpToTribe(bestId));
            ldSec.content.addChild(bestBtn);
            ldSec.content.addChild(new Label(I18n.get("hud.pop", pop, sim.victoryPop)));
            ldSec.content.addChild(new Label(I18n.get("hud.monument",
                    best.monument != null ? I18n.get("hud.yes") : I18n.get("hud.no"))));
            if (best.monument == null) {
                monumentNeeds(ldSec.content, best);
            }
            ldSec.content.addChild(new Label(I18n.get("hud.ally",
                    ally ? I18n.get("hud.yes") : I18n.get("hud.no"))));
            hudPanel.addChild(ldSec.root);
        }

        // --- SEKCJA: kronika ---
        List<Simulation.GameEvent> ev = sim.events;
        if (!ev.isEmpty()) {
            CollapsiblePanel evSec = hudSection("hud.sec.events", hudEventsOpen, v -> hudEventsOpen = v);
            int shown = 0;
            for (int i = ev.size() - 1; i >= 0 && shown < HUD_EVENTS; i--) {   // najnowsze na gorze
                Simulation.GameEvent e = ev.get(i);
                if (minor(e.key)) {
                    continue;            // pogoda stoi juz w statusie; calosc jest w pelnej kronice
                }
                shown++;
                int evDay = (int) (e.t / sim.dayLength) + 1;
                String txt = I18n.get("chron.day", evDay) + " "
                        + told(sim, e);
                ColorRGBA ec = chronColor(e.key);
                if (e.a >= 0) {
                    final int tid = e.a;
                    Button line = Type.button(txt);               // klik = kamera leci do tej osady
                    line.setColor(ec);
                    line.addClickCommands((Command<Button>) src -> jumpToTribe(tid));
                    evSec.content.addChild(line);
                } else {
                    Label wl = new Label(txt);                   // pogoda/porazka - bez adresu
                    wl.setColor(ec);
                    evSec.content.addChild(wl);
                }
            }
            evSec.content.addChild(actionButton("end.title", src -> openAnnals(0, false)));
            hudPanel.addChild(evSec.root);
        }
        styleFonts(hudPanel, 18f);   // jednolita czcionka calego HUD (jak w H)
        positionHud();
        guiNode.attachChild(hudPanel);
    }

    /** Warunki, na ktore czeka budowa Pomnika (te same co w Tribe.generateJobs i Npc). */
    private static final int MONUMENT_STONE = pl.aevum.npc.Npc.MONUMENT_STONE, MONUMENT_GOLD = pl.aevum.npc.Npc.MONUMENT_GOLD,
            MONUMENT_KNOWLEDGE = 50;

    private static void monumentNeeds(Container box, Tribe t) {
        int stone = t.stock(Resource.STONE), gold = t.stock(Resource.GOLD), know = (int) Math.round(100 * t.knowledge);
        need(box, "need.stone", stone, MONUMENT_STONE);
        need(box, "need.gold", gold, MONUMENT_GOLD);
        need(box, "need.know", know, MONUMENT_KNOWLEDGE);
        standing(box, "obj.b.LIBRARY", t.library != null);
        standing(box, "obj.b.MARKET", t.market != null);
    }

    private static void standing(Container box, String key, boolean is) {
        Label l = new Label("   " + I18n.get(key) + ": " + I18n.get(is ? "hud.yes" : "hud.no"));
        l.setColor(is ? MET : LACKING);
        box.addChild(l);
    }

    private static final ColorRGBA MET = new ColorRGBA(0.55f, 0.92f, 0.55f, 1f), LACKING = new ColorRGBA(1f, 0.66f, 0.42f, 1f);

    private static void need(Container box, String key, int has, int of) {
        Label l = new Label("   " + I18n.get(key, has, of));
        l.setColor(has >= of ? MET : LACKING);
        box.addChild(l);
    }

    /** The name of the power that grants such a prayer. */
    private static String answer(Prayer.Kind kind) {
        return switch (kind) {
            case RAIN ->
                I18n.get("weather.rain");
            case WARMTH ->
                // lit beside the houses it warms; upon them it burns the stores
                I18n.get("answer.beside", I18n.get("brush.fire"));
            case HEAL, FOOD, PROTECT ->
                I18n.get("brush.bless");
        };
    }

    private void positionHud() {
        Vector3f size = hudPanel.getPreferredSize();
        hudPanel.setLocalTranslation(uiW() - size.x - 16f, uiH() - 16f, 5);
        hudLeftX = uiW() - size.x - 16f;
        hudBottomY = uiH() - 16f - size.y;
    }

    /**
     * Osada najblizsza zwyciestwu: populacja + spelnione warunki wazone.
     */
    private Tribe bestCandidate(Simulation sim) {
        Tribe best = null;
        double bs = -1;
        for (Tribe t : sim.getTribes()) {
            if (t.granary == null) {
                continue;
            }
            int pop = sim.tribePopulation(t.id);
            if (pop == 0) {
                continue;
            }
            double score = pop
                    + (t.monument != null ? 40 : 0)
                    + (hasLivingAlly(sim, t) ? 40 : 0);
            if (score > bs) {
                bs = score;
                best = t;
            }
        }
        return best;
    }

    /**
     * Klikalna kronika: skok kamery do centrum osady o danym id.
     */
    private void jumpToTribe(int tribeId) {
        Simulation sim = sim();
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (sim == null || r == null) {
            return;
        }
        for (Tribe t : sim.getTribes()) {
            if (t.id == tribeId) {
                r.focusOn((float) t.homeX, (float) t.homeY);
                return;
            }
        }
    }

    /**
     * Klawisze , . : skok do poprzedniej/nastepnej ZYWEJ osady wg id, z
     * zawijaniem.
     */
    private void cycleSettlement(int dir) {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        java.util.List<Tribe> alive = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                alive.add(t);
            }
        }
        if (alive.isEmpty()) {
            showToast(I18n.get("msg.cyclenone"));
            return;
        }
        int cur = -1;
        for (int i = 0; i < alive.size(); i++) {
            if (alive.get(i).id == cycleTribeId) {
                cur = i;
                break;
            }
        }
        int next = ((cur + dir) % alive.size() + alive.size()) % alive.size();
        Tribe t = alive.get(next);
        cycleTribeId = t.id;
        jumpToTribe(t.id);
        showToast(I18n.get("msg.jumpbest", tribeName(sim, t.id), sim.tribePopulation(t.id)), TOAST_OK);
    }

    /**
     * F7: eksport pelnej kroniki swiata do pliku tekstowego (pamiatka po
     * cywilizacji).
     */
    private void exportChronicle() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        String fname = new java.io.File(dataDir(),
                "chronicle_" + System.currentTimeMillis() + ".txt").getAbsolutePath();
        try (FileWriter w = new FileWriter(fname, java.nio.charset.StandardCharsets.UTF_8)) {
            w.write(I18n.get("app.title") + "\n" + I18n.get("end.title") + "\n\n");
            w.write(I18n.get("end.days", (int) (sim.elapsed / sim.dayLength) + 1) + "\n");
            w.write(I18n.get("end.peak", sim.peakPopulation) + "\n");
            w.write(I18n.get("end.era", I18n.get("era." + eraIndex(sim.peakPopulation))) + "\n");
            if (sim.peakTribeId >= 0) {
                w.write(I18n.get("end.biggest", tribeName(sim, sim.peakTribeId), sim.peakTribePop) + "\n");
            }
            w.write(I18n.get("end.wars", sim.statWars) + "\n");
            w.write(I18n.get("end.bandits", sim.statBanditRaids) + "\n");
            w.write(I18n.get("end.disasters", sim.statDisasters) + "\n");
            w.write(I18n.get("end.powers", powersUsed) + "\n\n");
            for (Simulation.GameEvent e : annals) {
                w.write(I18n.get("chron.day", (int) (e.t / sim.dayLength) + 1) + " "
                        + told(sim, e) + "\n");
            }
            showToast(I18n.get("msg.chronsaved", fname), TOAST_OK);
        } catch (IOException ex) {
            showToast(I18n.get("msg.chronfail"));
        }
    }

    /**
     * Shift+TAB: przeglad czolowki wyscigu - kolejni kandydaci wg wyniku
     * zwyciestwa.
     */
    private void cycleCandidate() {
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        java.util.List<Tribe> ranked = new java.util.ArrayList<>();
        for (Tribe t : sim.getTribes()) {
            if (t.granary != null && sim.tribePopulation(t.id) > 0) {
                ranked.add(t);
            }
        }
        if (ranked.isEmpty()) {
            showToast(I18n.get("msg.nobest"));
            return;
        }
        ranked.sort((a, b) -> Double.compare(candidateScore(sim, b), candidateScore(sim, a)));
        rankIdx = (rankIdx + 1) % ranked.size();
        Tribe t = ranked.get(rankIdx);
        jumpToTribe(t.id);
        showToast(I18n.get("msg.rank", rankIdx + 1, tribeName(sim, t.id),
                (int) candidateScore(sim, t)), TOAST_OK);
    }

    /**
     * Wynik kandydata (spojny z bestCandidate): populacja + wazone warunki.
     */
    private double candidateScore(Simulation sim, Tribe t) {
        return sim.tribePopulation(t.id)
                + (t.monument != null ? 40 : 0)
                + (hasLivingAlly(sim, t) ? 40 : 0);
    }

    /**
     * TAB: skok kamery do osady najblizszej zwyciestwu + toast z postepem.
     */
    private void jumpToBest() {
        rankIdx = -1;   // zwykly TAB resetuje przeglad rankingu
        Simulation sim = sim();
        if (sim == null) {
            return;
        }
        Tribe best = bestCandidate(sim);
        if (best == null) {
            showToast(I18n.get("msg.nobest"));
            return;
        }
        jumpToTribe(best.id);
        showToast(I18n.get("msg.jumpbest", tribeName(sim, best.id), sim.tribePopulation(best.id)), TOAST_OK);
    }

    /**
     * Imie osady do UI; stare zapisy bez imion pokazuja #id.
     */
    private String tribeName(Simulation sim, int id) {
        if (id < 0) {
            return "?";
        }
        for (Tribe t : sim.getTribes()) {
            if (t.id == id) {
                return t.name != null ? t.name : ("#" + id);
            }
        }
        return "#" + id;
    }

    private boolean hasLivingAlly(Simulation sim, Tribe t) {
        for (Tribe o : sim.getTribes()) {
            if (o != t && sim.tribePopulation(o.id) > 0 && sim.areAllied(t.id, o.id)) {
                return true;
            }
        }
        return false;
    }

    private Simulation sim() {
        SimulationAppState s = stateManager.getState(SimulationAppState.class);
        return s == null ? null : s.getSimulation();
    }

    private String radiusText() {
        return I18n.get("god.radius") + ": " + brushRadius;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static String fmtParam(String nameKey, double v) {
        return I18n.get(nameKey) + ": " + String.format(Locale.US, "%.2f", v);
    }

    // Klasa przechowująca rozwijaną sekcję
    private static class CollapsiblePanel {

        Container root;
        Container content;
        boolean open;
    }

    /**
     * Po zwinieciu/rozwinieciu sekcji panel zmienia wysokosc - przelicz rozmiar
     * i utrzymaj kotwice.
     */
    private void onSectionToggled() {
        if (showGod && godPanel != null) {
            Vector3f size = godPanel.getPreferredSize();
            float x = 16f, y = size.y + 16f;          // panel Boga zakotwiczony lewym DOLNYM rogiem
            godPanel.setLocalTranslation(x, y, 5);
            godPanel.setUserData("targetX", x);
            godPanel.setUserData("targetY", y);
            godPanelTopY = y;
            godPanelRightX = x + size.x;
        }
        if (showHelp && helpPanel != null) {
            float tx = 20f, ty = uiH() - 20f;   // pomoc zakotwiczona lewym GORNYM rogiem
            helpPanel.setLocalTranslation(tx, ty, 5);
            helpPanel.setUserData("targetX", tx);
            helpPanel.setUserData("targetY", ty);
        }
    }

    private Label createStyledLabel(String text) {
        Label l = new Label(text);
        Type.set(l, 18f);
//        l.setColor(new ColorRGBA(0.45f, 0.45f, 0.50f, 1f));
        l.setInsets(new Insets3f(2f, 6f, 2f, 6f));
        return l;
    }

    /**
     * Zwijana sekcja HUD: stan trzymany w polu (setter), bo HUD przebudowuje
     * sie co sekunde.
     */
    private CollapsiblePanel hudSection(String titleKey, boolean open, java.util.function.Consumer<Boolean> setter) {
        CollapsiblePanel cp = new CollapsiblePanel();
        cp.root = new Container(new BoxLayout(Axis.Y, FillMode.None));
        cp.content = flyoutBox();
        Button header = Type.button(I18n.get(titleKey));
        Type.set(header, 18f);
        header.setTextHAlignment(com.simsilica.lemur.HAlignment.Center);
        header.setTextVAlignment(com.simsilica.lemur.VAlignment.Center);
        header.setInsets(new Insets3f(2f, 3f, 2f, 3f));
        header.addClickCommands((Command<Button>) src -> {
            setter.accept(!open);
            rebuildHud();
        });   // rozwin/zwin w miejscu
        cp.root.addChild(header);
        if (open) {
            cp.root.addChild(cp.content);   // tresc tuz pod zakladka
        }
        return cp;
    }

    /**
     * Rekurencyjnie ustawia rozmiar czcionki wszystkich etykiet/przyciskow w
     * panelu - jedno wywolanie ujednolica cale okno.
     */
    private void styleFonts(com.jme3.scene.Spatial s, float size) {
        if (s instanceof Label l) {
            Type.set(l, size);
        } else if (s instanceof Button b) {
            Type.set(b, size);
        }
        if (s instanceof com.jme3.scene.Node n) {
            for (com.jme3.scene.Spatial c : n.getChildren()) {
                styleFonts(c, size);
            }
        }
    }

    /**
     * Odklada aktywny pedzel (PPM) - kursor przestaje stawiac/dzialac az do
     * ponownego wyboru.
     */
    private void cancelBrush() {
        if (selectedBrush == null) {
            return;
        }
        selectedBrush = null;
        if (brushLabel != null) {
            brushLabel.setText(I18n.get("god.brush") + " " + I18n.get("god.brush.none"));
        }
        if (brushDesc != null) {
            brushDesc.setText(I18n.get("desc.none"));
        }
        showToast(I18n.get("god.brush.none"), TOAST_OK);
    }

    @Override
    public void reshape(int w, int h) {
        super.reshape(w, h);
        displayPending = false;   // okno naprawde sie przebudowalo - F11 znow dostepne
        if (w < 64 || h < 64) {
            return;
        }
        rescale();
        // wywolywane gdy framebuffer MA JUZ nowy rozmiar - jedyny bezpieczny moment na przeliczenie UI
        if (helpPanel != null && showHelp) {
            positionHelp();
        }
        if (godPanel != null && showGod) {
            positionGod();
        }
        if (hudPanel != null && showHud) {
            positionHud();
        }
        if (inspectPanel != null) {
            rebuildInspect();          // Lupa przelicza pozycje i rozmiar od nowa
        }
    }

    // PO (finalna wersja handleEscape)
    /**
     * ESC = "cofnij o krok": zamyka po jednej rzeczy naraz, od lokalnej do
     * globalnej.
     */
    private void handleEscape() {
        if (quitPanel != null) {
            closeQuitMenu();   // ESC przy otwartym menu = rezygnacja
            return;
        }
        if (annalsPanel != null) {
            closeAnnals();
            return;
        }
        if (overviewPanel != null) {
            toggleOverview();
            return;
        }
        if (selectedBrush != null) {
            cancelBrush();                    // 1. odloz aktywny pedzel
        } else if (godFlyout != null) {
            closeGodFlyout();                 // 2. zamknij wysunieta sekcje paska G
        } else if (helpOpen >= 0) {
            closeHelpFlyout();                // 3. zwin sekcje paska H
        } else if (inspectPanel != null) {
            guiNode.detachChild(inspectPanel);   // 4. zamknij Lupe
            animatingPanels.remove(inspectPanel);
            inspectPanel = null;
        } else if (showGod || showHelp) {
            if (showGod) {                    // 5. schowaj paski (czysty ekran)
                toggleGod();
            }
            if (showHelp) {
                toggleHelp();
            }
        } else if (exitArmTimer > 0f) {
            showQuitMenu();                          // 6b. drugie ESC w oknie 3 s -> wyjscie
        } else {
            exitArmTimer = 3f;                // 6a. pierwsze ESC na pustym ekranie -> ostrzezenie
            showToast(I18n.get("msg.exit.confirm"), TOAST_OK);
        }
    }

    /**
     * Katalog danych gracza: %APPDATA%\<gra> na Windows, ~/ gdzie indziej. Po
     * instalacji katalog gry jest tylko do odczytu, wiec zapisy MUSZA isc
     * tutaj.
     */
    public static java.io.File dataDir() {
        String base = System.getenv("APPDATA");
        if (base == null || base.isEmpty()) {
            base = System.getProperty("user.home");
        }
        java.io.File d = new java.io.File(base, "AllOurWinters");
        if (!d.exists()) {
            d.mkdirs();
        }
        return d;
    }

    /**
     * Nazwa obiektu pod kursorem (null = nic ciekawego). Szuka od najmniejszych
     * do najwiekszych, zeby mieszkaniec wygral z budynkiem, na ktorym stoi.
     */
    private String hoverText(Simulation sim, float wx, float wy) {
        RenderAppState seen = stateManager.getState(RenderAppState.class);
        for (Npc n : sim.getNpcs()) {
            if (n.dead || Math.abs(n.x - wx) > 6 || Math.abs(n.y - wy) > 6) {
                continue;
            }
            float[] at = seen == null ? new float[]{(float) n.x, (float) n.y} : seen.shown(n);   // tam, gdzie go widac
            if (Math.hypot(at[0] - wx, at[1] - wy) < 1.2) {
                return I18n.get("obj.npc", I18n.get("role." + n.role.name()));
            }
        }
        for (pl.aevum.sim.Animal a : sim.getAnimals()) {
            if (a.dead || Math.abs(a.x - wx) > 13 || Math.abs(a.y - wy) > 13) {
                continue;
            }
            float[] at = seen == null ? new float[]{(float) a.x, (float) a.y} : seen.shown(a);   // tam, gdzie je widac
            if (Math.hypot(at[0] - wx, at[1] - wy) < 1.2) {
                return I18n.get("obj.a." + a.species.name());
            }
        }
        String decor = seen == null ? null : seen.decor(wx, wy);
        if (decor != null) {
            return I18n.get("obj.d." + decor);
        }
        for (Building b : sim.getBuildings()) {
            if (Math.abs(b.x + 0.5 - wx) < 1.6 && Math.abs(b.y + 0.5 - wy) < 1.6) {
                return I18n.get("obj.b." + b.type.name())
                        + (b.progress < 1.0 ? " " + I18n.get("obj.underbuild") : "");
            }
        }
        for (float[] g : sim.graves) {
            if (Math.hypot(g[0] - wx, g[1] - wy) < 1.2) {
                return I18n.get("obj.grave");
            }
        }
        for (pl.aevum.sim.SacredSite s : sim.sites) {
            if (Math.hypot(s.x - wx, s.y - wy) < 3.0) {
                return I18n.get(s.holy ? "obj.site.holy" : "obj.site.cursed");
            }
        }
        for (ResourceNode nd : sim.getNodes()) {
            if (!nd.depleted && Math.abs(nd.x + 0.5 - wx) < 1.2 && Math.abs(nd.y + 0.5 - wy) < 1.2) {
                return I18n.get("obj.n." + nd.type.name());
            }
        }
        for (pl.aevum.sim.Crop c : sim.getCrops()) {
            if (!c.dead && Math.abs(c.x + 0.5 - wx) < 1.0 && Math.abs(c.y + 0.5 - wy) < 1.0) {
                return I18n.get(c.mature() ? "obj.crop.ripe" : "obj.crop");
            }
        }
        for (pl.aevum.sim.Tree t : sim.getTrees()) {
            if (!t.dead && Math.abs(t.x + 0.5 - wx) < 1.0 && Math.abs(t.y + 0.5 - wy) < 1.0) {
                return I18n.get("obj.tree");
            }
        }
        return null;
    }

    /**
     * Dymek pod kursorem - odswiezany 10x na sekunde, nie co klatke.
     */
    /** Is the pointer over any open panel (the short messages and the tooltip itself do not count). */
    private boolean overPanel(Vector2f cur) {
        for (com.jme3.scene.Spatial c : guiNode.getChildren()) {
            if (!(c instanceof Container box) || box == hoverPanel || box == toastPanel) {
                continue;
            }
            Vector3f at = box.getLocalTranslation(), size = box.getSize();
            if (cur.x >= at.x && cur.x <= at.x + size.x && cur.y <= at.y && cur.y >= at.y - size.y) {
                return true;
            }
        }
        return false;
    }

    private void updateHover(float tpf) {
        hoverTimer -= tpf;
        if (hoverTimer > 0f) {
            return;
        }
        hoverTimer = 0.1f;
        if (hoverPanel != null) {
            guiNode.detachChild(hoverPanel);
            hoverPanel = null;
        }
        if (hint != null && showGod) {       // opis mocy takze przy wylaczonych podpowiedziach mapy
            showHint(hint, inputManager.getCursorPosition().divide(Scale.now()));
            return;
        }
        if (!showTooltips || uiHidden || inTitle) {
            return;
        }
        Simulation sim = sim();
        RenderAppState r = stateManager.getState(RenderAppState.class);
        if (sim == null || r == null) {
            return;
        }
        Vector2f dot = inputManager.getCursorPosition(), cur = dot.divide(Scale.now());   // kropki ekranu i miara paneli
        if (showGod && cur.y <= godBarTopY) {
            return;   // kursor nad listwa - nie pokazuj dymka
        }
        if (overPanel(cur)) {
            return;
        }
        Vector3f p = r.pickGround(dot);
        if (p == null) {
            return;
        }
        String txt = hoverText(sim, p.x, p.z);
        if (txt == null) {
            return;
        }
        showHint(txt, cur);
    }

    private void showHint(String txt, Vector2f cur) {
        hoverPanel = new Container();
        hoverPanel.setBackground(panelBg());
        Label l = new Label(txt);
        Type.set(l, 16f);
        if (l.getPreferredSize().x > 420f) {
            l.setMaxWidth(420f);
        }
        l.setColor(new ColorRGBA(0.95f, 0.93f, 0.82f, 1f));
        hoverPanel.addChild(l);
        Vector3f size = hoverPanel.getPreferredSize();
        float hx = Math.min(cur.x + 18f, uiW() - size.x - 4f);
        float hy = Math.min(cur.y + size.y + 18f, uiH() - 4f);
        hoverPanel.setLocalTranslation(hx, hy, 30);
        guiNode.attachChild(hoverPanel);
    }

    /**
     * Losowe punkty w kregu pedzla (wspolrzedne ulamkowe - zwierzeta i flora).
     * sqrt(losowa) daje rowny rozklad w kole zamiast zageszczenia w srodku.
     */
    private java.util.List<double[]> scatterPoints(double cx, double cy, float radius, int maxCount) {
        java.util.List<double[]> out = new java.util.ArrayList<>();
        int n = Math.max(1, Math.min(maxCount, (int) (radius * radius * 0.30f)));
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(r.nextDouble()) * radius;
            out.add(new double[]{cx + Math.cos(a) * d, cy + Math.sin(a) * d});
        }
        return out;
    }

    /**
     * To samo, ale w kaflach (drzewa i zloza licza na wspolrzednych
     * calkowitych).
     */
    private java.util.List<int[]> scatterTiles(int cx, int cy, float radius, int maxCount) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        int n = Math.max(1, Math.min(maxCount, (int) (radius * radius * 0.30f)));
        Random r = new Random();
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = Math.sqrt(r.nextDouble()) * radius;
            out.add(new int[]{cx + (int) Math.round(Math.cos(a) * d),
                cy + (int) Math.round(Math.sin(a) * d)});
        }
        return out;
    }

    /**
     * Rozsiew zwierzat: OK, jesli powstalo choc jedno; inaczej ostatni blad
     * (gracz nadal dostaje komunikat, gdy kliknie w wode albo poza mape).
     */
    private Simulation.GodResult scatterAnimals(Simulation sim, Species sp, double cx, double cy, int max) {
        Simulation.GodResult last = Simulation.GodResult.OK;
        boolean any = false;
        for (double[] p : scatterPoints(cx, cy, brushRadius, max)) {
            Simulation.GodResult g = sim.godSpawnAnimal(sp, p[0], p[1]);
            if (g == Simulation.GodResult.OK) {
                any = true;
            } else {
                last = g;
            }
        }
        return any ? Simulation.GodResult.OK : last;
    }

    private Simulation.GodResult scatterFlora(Simulation sim, Flora.Type t, double cx, double cy, int max) {
        Simulation.GodResult last = Simulation.GodResult.OK;
        boolean any = false;
        for (double[] p : scatterPoints(cx, cy, brushRadius, max)) {
            Simulation.GodResult g = sim.godSpawnFlora(t, p[0], p[1]);
            if (g == Simulation.GodResult.OK) {
                any = true;
            } else {
                last = g;
            }
        }
        return any ? Simulation.GodResult.OK : last;
    }

    private Simulation.GodResult scatterTrees(Simulation sim, int cx, int cy, int max) {
        Simulation.GodResult last = Simulation.GodResult.OK;
        boolean any = false;
        for (int[] p : scatterTiles(cx, cy, brushRadius, max)) {
            Simulation.GodResult g = sim.godSpawnTree(p[0], p[1]);
            if (g == Simulation.GodResult.OK) {
                any = true;
            } else {
                last = g;
            }
        }
        return any ? Simulation.GodResult.OK : last;
    }

    private Simulation.GodResult scatterNodes(Simulation sim, ResourceNode.Type t, int cx, int cy, int max) {
        Simulation.GodResult last = Simulation.GodResult.OK;
        boolean any = false;
        for (int[] p : scatterTiles(cx, cy, brushRadius, max)) {
            Simulation.GodResult g = sim.godSpawnNode(t, p[0], p[1]);
            if (g == Simulation.GodResult.OK) {
                any = true;
            } else {
                last = g;
            }
        }
        return any ? Simulation.GodResult.OK : last;
    }

    /**
     * Licencje bibliotek W GRZE. Zewnetrzny edytor (Desktop.open) blokowal
     * watek glowny jME i rozjezdzal stan okna w GLFW - po powrocie F11
     * przestawal dzialac.
     */
    public void openLicenses() {
        if (licensePanel != null) {
            closeLicenses();
            return;
        }
        if (licenseLines == null) {
            licenseLines = new java.util.ArrayList<>();
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            AevumApp.class.getResourceAsStream("/Interface/LICENSES.txt"),
                            java.nio.charset.StandardCharsets.UTF_8))) {
                String ln;
                while ((ln = r.readLine()) != null) {
                    licenseLines.add(ln);
                }
            } catch (Exception e) {
                licenseLines.add(I18n.get("msg.nolicenses"));
            }
        }
        licensePage = 0;
        buildLicensePanel();
    }

    public void closeLicenses() {
        if (licensePanel != null) {
            guiNode.detachChild(licensePanel);
            licensePanel = null;
        }
    }

    private void buildLicensePanel() {
        if (licensePanel != null) {
            guiNode.detachChild(licensePanel);
        }
        licensePanel = new Container();
        licensePanel.setBackground(panelBg());

        int pages = Math.max(1, (licenseLines.size() + LICENSE_ROWS - 1) / LICENSE_ROWS);
        Label head = new Label(I18n.get("lic.title", licensePage + 1, pages));
        Type.set(head, 20f);
        head.setColor(HEADER_COLOR);
        licensePanel.addChild(head);

        int from = licensePage * LICENSE_ROWS;
        for (int i = from; i < Math.min(licenseLines.size(), from + LICENSE_ROWS); i++) {
            String ln = licenseLines.get(i);
            Label l = new Label(ln.isEmpty() ? " " : ln);
            Type.set(l, 14f);
            l.setColor(new ColorRGBA(0.88f, 0.86f, 0.78f, 1f));
            licensePanel.addChild(l);
        }

        Container nav = new Container();
        if (licensePage > 0) {
            Button prev = Type.button(I18n.get("lic.prev"));
            prev.addClickCommands((Command<Button>) s -> {
                licensePage--;
                buildLicensePanel();
            });
            nav.addChild(prev, 0);
        }
        if (licensePage < pages - 1) {
            Button next = Type.button(I18n.get("lic.next"));
            next.addClickCommands((Command<Button>) s -> {
                licensePage++;
                buildLicensePanel();
            });
            nav.addChild(next, 1);
        }
        Button close = Type.button(I18n.get("lic.close"));
        close.addClickCommands((Command<Button>) s -> closeLicenses());
        nav.addChild(close, 2);
        licensePanel.addChild(nav);

        Vector3f size = licensePanel.getPreferredSize();
        licensePanel.setLocalTranslation((uiW() - size.x) * 0.5f,
                (uiH() + size.y) * 0.5f, 40);
        guiNode.attachChild(licensePanel);
    }
    
    /** Gra dalej na tej samej mapie po zwyciestwie. playOn ZOSTAJE true,
     *  wiec plansza nie wraca przy kazdym sprawdzeniu - swiat staje sie piaskownica. */
    private void continueAfterBanner() {
        resetBanner();
        playOn = true;        // bez tego plansza wracala po sekundzie
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null) {
            sas.paused = false;   // banner mogl zatrzymac symulacje
        }
        showToast(I18n.get("msg.continue"), TOAST_OK);
    }
    
    /** Menu wyjscia: ostatni krok kaskady ESC. Bez niego jedno nadmiarowe
     *  nacisniecie zamykalo gre i gracz tracil postep od ostatniego zapisu. */
    private void showQuitMenu() {
        if (quitPanel != null) {
            return;
        }
        SimulationAppState sas = stateManager.getState(SimulationAppState.class);
        if (sas != null) {
            pausedBefore = sas.paused;
            sas.paused = true;   // swiat czeka na decyzje
        }
        layQuit();
    }

    /** Czy gra stala juz przed otwarciem menu: po rezygnacji ma stac dalej. */
    private boolean pausedBefore;

    private void layQuit() {
        quitPanel = new Container();
        quitPanel.setBackground(panelBg());
        quitPanel.addChild(header(I18n.get("quit.title")));
        quitPanel.addChild(new Label(I18n.get("quit.hint")));
        quitPanel.addChild(actionButton("quit.menu", src -> {
            closeQuitMenu();
            enterTitle();
        }));
        quitPanel.addChild(actionButton("quit.exit", src -> stop()));
        quitPanel.addChild(actionButton("quit.cancel", src -> closeQuitMenu()));
        styleFonts(quitPanel, 20f);
        Vector3f size = quitPanel.getPreferredSize();
        quitPanel.setLocalTranslation((uiW() - size.x) * 0.5f,
                (uiH() + size.y) * 0.5f, 50);
        guiNode.attachChild(quitPanel);
    }

    private void closeQuitMenu() {
        if (quitPanel != null) {
            guiNode.detachChild(quitPanel);
            quitPanel = null;
            SimulationAppState sas = stateManager.getState(SimulationAppState.class);
            if (sas != null) {
                sas.paused = pausedBefore;
            }
        }
    }
}
