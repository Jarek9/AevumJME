package pl.aevum.sim;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import pl.aevum.npc.Npc;
import pl.aevum.world.Biome;
import pl.aevum.world.World;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Koordynator żywego świata: aktualizuje trawę, drzewa, florę i zwierzęta.
 */
public class Simulation implements Serializable {

    private static final long serialVersionUID = 1L;

    public enum Season {
        SPRING, SUMMER, AUTUMN, WINTER
    }

    public enum GodResult {
        OK, LIMIT, BLOCKED
    }

    public enum Weather {
        CLEAR, RAIN, DROUGHT, BLIZZARD
    }
    public Weather weather = Weather.CLEAR;
    private double weatherTimer = 45;
    private double yearTime = 0;
    private static final double YEAR_LENGTH = 240.0; // sekundy na rok (~60s na pore)

    private static final double VEG_TICK = 3.0;   // co ile sek. liczona jest wegetacja
    private static final int MAX_TREES = 800;
    private static final int MAX_FLORA = 1200;
    private static final int FLORA_TARGET = 1600;
    private static final int NPC_COUNT = 12;
    private static final int NPC_GROUPS = 3;
    private static final int NPC_CAP = 400;
    private static final int BEE_COUNT = 60;
    private static final int BIRD_FLOCKS = 10;
    private static final int BIRDS_PER_FLOCK = 10;
    private static final double DAY_LENGTH = 150; // sek. na pełną dobę
    private static final double MORALE_DECAY = 0.01; // zanik morale na sekundę
    private static final double PEN_FOOD_RATE = 0.02; // jedzenie/s na jedno zwierzę w zagrodzie
    private static final int TRADE_SURPLUS = 36;        // od ilu zapasów jedzenia sojusznik handluje
    private static final int SPLIT_POP = 40;            // populacja, przy ktorej plemie zaklada kolonie
    private static final int SPLIT_FOOD = 45;           // wymagana nadwyzka jedzenia
    private static final int SPLIT_GROUP = 4;           // ilu osadnikow rusza zalozyc kolonie
    private static final double COLONY_MIN_DIST = 45;   // min. odleglosc od istniejacych osad
    private static final double COLONY_CHECK = 5.0;     // co ile sek. sprawdzac warunki
    private static final double COLONY_COOLDOWN = 45.0; // przerwa po zalozeniu kolonii
    private double colonyTimer = COLONY_CHECK;
    private final World world;
    private final Random rng;

    private final List<Animal> animals = new ArrayList<>();
    private final List<Animal> pending = new ArrayList<>();
    private final List<Tree> trees = new ArrayList<>();
    private final List<Flora> flora = new ArrayList<>();
    private final List<Npc> npcs = new ArrayList<>();
    private final List<Npc> npcPending = new ArrayList<>();
    private final List<ResourceNode> nodes = new ArrayList<>();
    private final List<Building> buildings = new ArrayList<>();
    private final List<Tribe> tribes = new ArrayList<>();
    private int[][] relations; // relacje plemion: -1 wróg, 0 neutralny, +1 sojusz
    private final List<Bee> bees = new ArrayList<>();
    private final List<Bird> birds = new ArrayList<>();
    private final List<Crop> crops = new ArrayList<>();
    private final boolean[][] treeAt;
    private transient SpatialGrid<Npc> npcGrid;
    private transient SpatialGrid<Animal> animalGrid;
    private transient List<Npc> npcQueryBuf;
    private transient List<Animal> animalQueryBuf;

    private final int[] counts = new int[Species.values().length];
    private int[] tribePopCache = new int[0];   // populacje plemion, odswiezane w recount()
    private int[] sickCache = new int[0];       // chorzy per plemie (kwarantanna)
    private int[] elderCache = new int[0];      // starcy per plemie (rada starszyzny)
    private final int[] caps = new int[Species.values().length];

    // środki stad ptaków (wędrują), indeksowane po Bird.flock
    private double[] flockX, flockY, flockTX, flockTY;

    private double vegAcc = 0;
    private transient double recountAcc = 999;   // 999 = wymus recount w pierwszym ticku (takze po F9)
    private double time = 0.30; // 0..1 pora doby (start: poranek)
    private static final double WILD_RADIUS = 16; // dalej od osady = dzicz (lowiska wilkow)
    private static final double LEADER_MORALE = 0.012;  // przywodca podtrzymuje morale plemienia
    private static final double LEADER_RESELECT = 4.0;  // co ile sek. wybierac przywodce
    private double leaderTimer = 0;
    private double jobTimer = 0;
    private double blockAcc = 0;   // faktyczny czas swiata od poprzedniego przebiegu bloku sekundowego

    // --- Tryb Boga: edytowalne prawa swiata ---
    public double godVegMul = 1.0;        // mnoznik wzrostu roslinnosci
    public double godAnimalCapMul = 1.0;  // mnoznik limitow populacji zwierzat
    public double dayLength = DAY_LENGTH; // dlugosc doby (edytowalna w trybie Boga)
    public double seasonSeverity = 1.0;   // amplituda por roku (0 = lagodnie, 2 = surowo)
    public int victoryPop = 50;   // prog populacyjny zwyciestwa (regulowany, jedzie w zapisie)
    public int dayLimit = 0;      // limit dni na zwyciestwo (0 = brak; przekroczenie = przegrana)
    public int surviveDays = 0;   // zwyciestwo za przetrwanie N dni (0 = klasyczny warunek); jedzie w zapisie
    public double daylightMul = 1.0;   // 1 = normalna doba; <1 przechyla dobe ku nocy (scenariusze)
    public double droughtBias = 0.0;   // 0 = pogoda normalna; 1 = swiat spieczony susza (scenariusze)
    public String scenarioKey = "sandbox";   // klucz biezacego scenariusza (osiagniecia za ukonczenie)
    public final Set<Achievement> unlockedAchievements = EnumSet.noneOf(Achievement.class);
    private static final double TECH_CHECK_INTERVAL = 5.0;   // co ile SEKUND sprawdzamy postep badan
    private double techTimer;
    // (bramka DIPLOMACY_INTERVAL usunieta - updateDiplomacy ma wlasny zegar diploTimer)

    public boolean victoryAchieved = false;
    public boolean defeatAchieved = false;
    public int peakPopulation = 0;   // szczyt zaludnienia swiata (podsumowanie konca gry)
    public int peakTribeId = -1;     // najludniejsza osada w chwili szczytu
    public int peakTribePop = 0;
    public double elapsed = 0;   // laczny czas symulacji w sekundach (dni w HUD, karencja porazki)
    private static final double DIPLO_CHECK = 20.0;  // co ile sek. dyplomacja moze drgnac
    private double diploTimer = DIPLO_CHECK;
    private Season lastSeason = Season.SPRING;       // do wykrywania zmiany pory (swieta)
    private double frostCheckTimer = 30;             // co ile sek. mozliwy przymrozek
    private boolean frostTonight;                    // czy trwajaca noc juz przyniosla przymrozek

    // --- Migracje osad (presja srodowiska) ---
    private static final double MIGRATE_CHECK = 6.0;       // co ile sek. liczyc presje
    private static final double MIGRATE_THRESHOLD = 90.0;   // wedruja dopiero ci, ktorym naprawde nic nie zostalo
    private static final double MIGRATE_COOLDOWN = 90.0;   // przerwa po przenosinach
    private static final double MIGRATE_MIN_DIST = 25;     // nowy dom: nie za blisko starego...
    private static final double MIGRATE_MAX_DIST = 120;    // ...ani nie na koncu swiata
    private double migrateTimer = MIGRATE_CHECK;
    private double lastColonyTime = -1e9;   // czas ostatniej kolonizacji (globalna zapadka rzadkosci)
    private static final double RUIN_LIFETIME = 180;   // opuszczone osady znikaja szybciej (mapa sie nie zasmieca)
    private double ruinTimer = 7.0;
    private final long seed;
    public final GlobalEvent globalEvent = new GlobalEvent();
    public final MonumentAura monumentAura = new MonumentAura();
    // --- TORNADO STATE ---
    public boolean tornadoActive = false;
    public float tornadoX, tornadoZ;
    private float tornadoDX, tornadoDZ;
    private float tornadoLife = 0;
    public transient String pendingUnlockStinger;   // stinger do odegrania (odbiera SimulationAppState)
    public transient boolean terrainDirty;   // biomy zmienione poza pedzlem gracza (meteor) - renderer ma przebudowac
    // --- Statystyki swiata (epitafium konca gry); zliczane w addEvent, jada w zapisie ---
    public int statWars, statAlliances, statRaids, statMonuments;
    public int statTechs, statColonies, statMigrations, statBanditRaids;
    public int statGodPowers;   // uzycia mocy boga (pozar/trzesienie/plaga/meteor/tornado/blogoslawienstwo)
    public int statDisasters;   // kleski zywiolowe: pozary, przymrozki, susze, traby
    private double wolfRaidTimer = 20;   // co ile sek. wilki moga sprobowac napasc na zagrode
    private double grassAcc = 0;   // akumulator czasu wegetacji (updateGrass skanuje caly swiat)
    private boolean beesAwake = true;   // stan roju (hibernacja/przebudzenie po zimie)
    private static final int SPOIL_FLOOR = 55;   // do tego zapasu nic sie nie psuje (piwnica chlodzi)
    private double droughtAcc = 0;   // akumulator dni suszy (wiedniecie upraw)
    private static final double FODDER_RATE = 0.012;   // jedzenie/s na sztuke, gdy brak paszy na pastwisku
    private double fodderAcc = 0;                       // ulamki spasionego zapasu
    private boolean birdsHome = true;   // czy stada sa na miejscu (jesienia odlatuja)
    private int[] bareCache = new int[0];       // dorosli bez odzienia per plemie
    private int[] homelessCache = new int[0];   // dorosli bez chaty per plemie
    private double diploDriftAcc = 0;   // akumulator powolnego stygniecia relacji dyplomatycznych
    private double aidTimer = 20;   // co ile sek. sojusznicy sprawdzaja, czy ktos gloduje
    public int statAid;   // transporty pomocy miedzy sojusznikami (epitafium: jak hojny byl swiat)
    private double refugeeTimer = 25;   // co ile sek. niedobitki szukaja schronienia u sasiadow
    public int statSurrenders;   // ile wojen skonczylo sie kapitulacja zamiast wyniszczeniem
    public transient List<String> pendingSfx = new ArrayList<>();
    private transient double clashTimer;
    private static final int MAX_ALLIES = 2;     // wiecej sojuszy = swiat zlepia sie w jeden blok
    private static final int CONQUEST_POP = 50;  // od tylu ludzi osada mysli o podboju, nie o przyjazniach

    /**
     * Ilu doroslych w osadzie nie ma wlasnej chaty (skala zlecen budowlanych).
     */
    public int homelessCount(int id) {
        return (id >= 0 && id < homelessCache.length) ? homelessCache[id] : 0;
    }
    private double retrainTimer = 25;
    private static final double BURN_TIME = 4.0;              // ile plonie jeden kafel
    private double fireSpreadTimer = 0;                        // throttling rozprzestrzeniania pozaru
    public java.util.List<float[]> burning = new java.util.ArrayList<>();   // {x, y, pozostaly czas}
    private double vegScale = 1.0;   // skala roslinnosci wg powierzchni swiata (baza 256x256)
    private double igniteTimer = 30;   // co ile sek. sprawdzamy samozaplon w upale
    private double winterCullTimer = 20;
    private boolean freezeReported;
    public int saveVersion = 3;   // 1 = przed scenariuszami, 2 = scenariusze, 3 = zywioly i gospodarka
    private double pestTimer = 6;   // co ile sek. zwierzyna podskubuje pola
    private double crowdTimer = 90;
    private double apprenticeTimer = 20;   // co ile sek. mlodzi podpatruja mistrzow swojego fachu
    private double neighborTimer = 40;   // co ile sek. sasiedztwo ociepla lub zaognia relacje
    /**
     * Mogily: {x, y, czas pochowku}. Znikaja z czasem jak ruiny - swiat nie
     * zbiera ich w nieskonczonosc.
     */
    public List<float[]> graves = new ArrayList<>();
    /**
     * Miejsca swiezych zgonow do oprawy wizualnej (duszyczki). Transient -
     * efekt nie jedzie w zapisie.
     */
    public transient List<float[]> soulSpawns = new ArrayList<>();
    public double remembranceUntil = -1;   // do kiedy trwa Dzien Pamieci (swiece na mogilach)
    public int statLeaders;   // ilu wodzow poprowadzilo osady (epitafium: dlugosc lancucha wladzy)
    private double warbandTimer = 5;   // co ile sek. plemiona zwoluja i wysylaja oddzialy
    public java.util.List<SacredSite> sites = new java.util.ArrayList<>();
    public java.util.List<Prayer> prayers = new java.util.ArrayList<>();
    private double prayerTimer = 12;
    private double conquestTimer = 45;

    private static final String[] NAME_A = {
        "Ka", "Do", "Mi", "Ra", "Ve", "Tor", "Bel", "Nor", "Sa", "Lu", "Or", "Gar", "Vi", "Da"
    };
    private static final String[] NAME_B = {
        "ra", "dun", "mir", "via", "gard", "holm", "nia", "tor", "brin", "mor", "sala", "lin", "dor", "ven"
    };

    public boolean areHostile(int a, int b) {
        return a != b && rel(a, b) < 0;
    }

    public boolean areAllied(int a, int b) {
        return a != b && rel(a, b) > 0;
    }

    public Simulation(World world, long seed) {
        this.world = world;
        this.seed = seed;
        this.rng = new Random(seed ^ 0xABCDEFL);
        this.treeAt = new boolean[world.getWidth()][world.getHeight()];

        // pogłowie proporcjonalne do powierzchni swiata (baza: mapa 256x256)
        double areaMul = Math.max(0.4, Math.min(3.0,
                (world.getWidth() * world.getHeight()) / 65536.0));
        caps[Species.HARE.ordinal()] = (int) (240 * areaMul);
        caps[Species.DEER.ordinal()] = (int) (120 * areaMul);
        caps[Species.SHEEP.ordinal()] = (int) (120 * areaMul);
        caps[Species.WOLF.ordinal()] = (int) (50 * areaMul);
        // pierwiastek, nie pole: kamera widzi staly wycinek swiata, wiec gestosc ma zostac
        // podobna, a nie rosnac kwadratowo z rozmiarem mapy (przy x3 FPS siadal)
        vegScale = Math.max(0.5, Math.min(1.5,
                Math.sqrt((world.getWidth() * world.getHeight()) / 65536.0)));
        seedTrees();
        seedFlora();
        seedNodes();
        seedAnimals();
        seedNpcs();
        seedBees();
        seedBirds();
    }

    // ---------- inicjalizacja ----------
    private void seedTrees() {
        for (int x = 0; x < world.getWidth(); x++) {
            for (int y = 0; y < world.getHeight(); y++) {
                double soil = world.soilAt(x, y);
                if (soil <= 0) {
                    continue;
                }
                double density = switch (world.biomeAt(x, y)) {
                    case FOREST ->
                        0.11;
                    case GRASS ->
                        0.0075;
                    case SAND ->
                        0.002;
                    default ->
                        0.0;
                };
                if (rng.nextDouble() < density && trees.size() < (int) (MAX_TREES * vegScale) && !treeAt[x][y]) {
                    double initSize = 0.25 + rng.nextDouble() * 0.75;
                    Tree tree = new Tree(x, y, initSize, rng.nextLong(), soil);
                    tree.age = rng.nextDouble() * tree.lifeSpan * 0.85; // rozłóż wiek -> brak masowego wymierania
                    trees.add(tree);
                    treeAt[x][y] = true;
                }
            }
        }
    }

    private void seedFlora() {
        int tries = 0;
        while (flora.size() < (int) (FLORA_TARGET * vegScale) && tries < (int) (FLORA_TARGET * vegScale) * 20) {
            tries++;
            Flora f = makeFlora(rng.nextInt(world.getWidth()), rng.nextInt(world.getHeight()));
            if (f != null) {
                f.age = rng.nextDouble() * f.life * 0.85;
                flora.add(f);
            }
        }
    }

    private Flora makeFlora(int x, int y) {
        if (!world.inBounds(x, y) || !world.isWalkable(x, y)) {
            return null;
        }
        double soil = world.soilAt(x, y);
        if (soil <= 0) {
            return null;
        }
        if (rng.nextDouble() > 0.3 + 0.7 * soil) {
            return null; // gęściej na lepszej glebie
        }
        Biome b = world.biomeAt(x, y);
        double r = rng.nextDouble();
        Flora.Type type;
        if (null == b) {
            type = Flora.Type.FLOWER;
        } else {
            // ZIOLA: dotad nie powstawaly NIGDY, wiec zielarka i cala galaz leczenia
            // byly martwe mimo dzialajacego zlecenia GATHER_HERB
            type = switch (b) {
                case FOREST ->
                    r < 0.42 ? Flora.Type.MUSHROOM : (r < 0.70 ? Flora.Type.BERRY
                    : (r < 0.85 ? Flora.Type.HERB : Flora.Type.FLOWER));
                case GRASS ->
                    r < 0.52 ? Flora.Type.FLOWER : (r < 0.75 ? Flora.Type.BERRY
                    : (r < 0.90 ? Flora.Type.HERB : Flora.Type.MUSHROOM));
                default ->
                    r < 0.85 ? Flora.Type.FLOWER : Flora.Type.HERB;
            };
        }
        double fx = x + rng.nextDouble() - 0.5;
        double fy = y + rng.nextDouble() - 0.5;
        return new Flora(fx, fy, type, rng.nextLong(), 30 + rng.nextDouble() * 40);
    }

    private void seedAnimals() {
        double m = Math.max(0.4, Math.min(3.0,
                (world.getWidth() * world.getHeight()) / 65536.0));
        spawnInitial(Species.HARE, (int) (100 * m));
        spawnInitial(Species.DEER, (int) (50 * m));
        spawnInitial(Species.SHEEP, (int) (100 * m));
        spawnInitial(Species.WOLF, (int) (16 * m));
    }

    private void spawnInitial(Species s, int n) {
        for (int i = 0; i < n; i++) {
            int[] p = randomSpot(s);
            if (p == null) {
                continue;
            }
            Animal a = new Animal(s, p[0] + 0.5, p[1] + 0.5, 8 + rng.nextDouble() * 6, rng);
            a.age = rng.nextDouble() * s.maxAge * 0.7; // rozłóż wiek -> brak masowego wymierania
            animals.add(a);
        }
    }

    private int[] randomSpot(Species s) {
        for (int t = 0; t < 3000; t++) {
            int x = rng.nextInt(world.getWidth());
            int y = rng.nextInt(world.getHeight());
            boolean ok = world.isWalkable(x, y)
                    && (s.diet == Species.Diet.CARNIVORE || world.soilAt(x, y) > 0);
            if (ok) {
                return new int[]{x, y};
            }
        }
        return null;
    }

    private void seedNodes() {
        for (int x = 0; x < world.getWidth(); x++) {
            for (int y = 0; y < world.getHeight(); y++) {
                Biome b = world.biomeAt(x, y);
                ResourceNode.Type type = null;
                double p = 0;
                switch (b) {
                    case HILL -> {
                        type = ResourceNode.Type.STONE;
                        p = 0.05;
                    }
                    case MOUNTAIN -> {
                        type = ResourceNode.Type.STONE;
                        p = 0.07;
                    }
                    case SAND -> {
                        type = ResourceNode.Type.SAND;
                        p = 0.04;
                    }
                    default -> {
                    }
                }
                if (type != null && rng.nextDouble() < p) {
                    nodes.add(new ResourceNode(type, x, y, rng.nextLong(), 5 + rng.nextInt(8)));
                }
                if (b == Biome.HILL && rng.nextDouble() < 0.015) { // Zwiększono szansę spawnu złota z 0.6% na 1.5%
                    nodes.add(new ResourceNode(ResourceNode.Type.GOLD, x, y, rng.nextLong(), 5 + rng.nextInt(5))); // Większe złoża (5-9)
                }
            }
        }
    }

    private void seedNpcs() {
        for (int g = 0; g < NPC_GROUPS; g++) {
            int[] center = randomLandSpot();
            if (center == null) {
                continue;
            }
            Tribe tribe = new Tribe(g, center[0] + 0.5, center[1] + 0.5);
            Building granary = new Building(Building.Type.GRANARY, center[0], center[1], rng.nextLong());
            granary.progress = 1.0; // spichlerz gotowy od startu
            tribe.granary = granary;
            buildings.add(granary);
            // startowy zapas: przelamuje patowy brak kamienia i daje rozped na rozwoj
            tribe.deposit(Resource.WOOD, 8);
            tribe.deposit(Resource.STONE, 12);
            tribe.deposit(Resource.FOOD, 10);
            tribes.add(tribe);

            int perGroup = NPC_COUNT / NPC_GROUPS;
            for (int i = 0; i < perGroup; i++) {
                for (int t = 0; t < 200; t++) {
                    int x = center[0] + rng.nextInt(21) - 10;
                    int y = center[1] + rng.nextInt(21) - 10;
                    if (world.inBounds(x, y) && world.isWalkable(x, y) && world.soilAt(x, y) > 0) {
                        Npc n = new Npc(x + 0.5, y + 0.5, tribe, rng);
                        n.age = rng.nextDouble() * 120; // rozłóż wiek startowy
                        npcs.add(n);
                        break;
                    }
                }
            }
        }
        initRelations();
    }

    private void initRelations() {
        relations = new int[tribes.size()][tribes.size()];
        for (int i = 0; i < tribes.size(); i++) {
            for (int j = i + 1; j < tribes.size(); j++) {
                double r = rng.nextDouble();
                int v = r < 0.40 ? -1 : (r < 0.75 ? 0 : 1); // 40% wrog, 35% neutralny, 25% sojusz
                relations[i][j] = v;
                relations[j][i] = v;
            }
        }
        updateThreatened();
    }

    /**
     * Powieksza macierz relacji (nowe plemiona/kolonie), zachowujac istniejace
     * wartosci.
     */
    private void ensureRelations(int n) {
        if (relations == null) {
            relations = new int[n][n];
            return;
        }
        if (relations.length >= n) {
            return;
        }
        int[][] grown = new int[n][n];
        for (int i = 0; i < relations.length; i++) {
            System.arraycopy(relations[i], 0, grown[i], 0, relations[i].length);
        }
        relations = grown;
    }

    private void setRel(int a, int b, int v) {
        if (a == b) {
            return;
        }
        ensureRelations(Math.max(a, b) + 1);
        // JEDYNY punkt kontroli limitu sojuszy - tedy przechodzi KAZDA zmiana relacji
        // (dyplomacja, sasiedztwo, kolonizacja, wdziecznosc za pomoc), wiec zadna
        // sciezka nie utworzy przymierza z pominieciem sprawdzenia.
        // Sprawdzenie MUSI byc po ensureRelations - areAllied czyta tablice.
        if (v > 0 && !areAllied(a, b) && !canAlly(a, b)) {
            v = 0;   // limit wyczerpany - najwyzej chlodny pokoj
        }
        relations[a][b] = v;
        relations[b][a] = v;
    }

    /**
     * Zagrozenie = zywy wrogi sasiad (wymarli wrogowie nie strasza).
     */
    private void updateThreatened() {
        for (Tribe t : tribes) {
            boolean th = false;
            for (Tribe o : tribes) {
                if (o != t && tribePopulation(o.id) > 0 && areHostile(t.id, o.id)) {
                    th = true;
                }
            }
            t.threatened = th;
        }
    }

    /**
     * DYPLOMACJA DYNAMICZNA: co DIPLO_CHECK losowa para zywych plemion moze
     * zmienic relacje. Wojny wygasaja, sojusze powstaja i pekaja - warunek
     * zwyciestwa (sojusz) jest osiagalny na kazdej mapie, ale nietrwaly:
     * zdobyty sojusz trzeba dowiezc do 50 ludzi i Pomnika.
     */
    private void updateDiplomacy(double dt) {
        diploTimer -= dt;
        if (diploTimer > 0) {
            return;
        }
        diploTimer = DIPLO_CHECK;
        List<Tribe> alive = new ArrayList<>();
        for (Tribe t : tribes) {
            if (t.granary != null && tribePopulation(t.id) > 0) {
                alive.add(t);
            }
        }
        diploDriftAcc += dt;
        if (diploDriftAcc >= 30.0) {        // co 30 s swiata jeden krok ku neutralnosci
            diploDriftAcc = 0;
            boolean changed = false;
            for (int i = 0; i < tribes.size(); i++) {
                for (int j = i + 1; j < tribes.size(); j++) {
                    Tribe a = tribes.get(i), b = tribes.get(j);
                    if (a.granary == null || b.granary == null
                            || tribePopulation(a.id) == 0 || tribePopulation(b.id) == 0) {
                        continue;                   // z wymarlymi nie ma czego stygnac
                    }
                    int r = rel(a.id, b.id);
                    if (r == 0) {
                        continue;
                    }
                    int next = r > 0 ? r - 1 : r + 1;
                    setRel(a.id, b.id, next);
                    changed = true;
                    if (next == 0) {                // przekroczenie progu ma trafic do kroniki -
                        addEvent(r > 0 ? "event.alliance.end" : "event.feud.end", a.id, b.id);
                    }
                }
            }
            if (changed) {
                updateThreatened();   // BEZ TEGO stan zagrozenia zostawal zamrozony po dryfie
            }
        }
        if (alive.size() < 2) {
            return;
        }
        Tribe a = alive.get(rng.nextInt(alive.size()));
        Tribe b = alive.get(rng.nextInt(alive.size()));
        if (a == b) {
            return;
        }

        int cur = rel(a.id, b.id);
        double r = rng.nextDouble();

        // STYGNIECIE: relacje powoli dryfuja ku neutralnosci, o ile nic ich nie podtrzymuje
        // (sojusz bez kontaktu wygasa, dawna wojna cichnie w chlodny pokoj)
        int next = cur;
        if (cur < 0) {                        // wrogosc: wojny z czasem wygasaja
            if (r < 0.30) {
                next = 0;
            }
        } else if (cur == 0) {                // neutralnosc: czesciej ku sojuszom niz ku wojnie
            if (r < 0.25) {
                next = 1;
            } else if (r > 0.90) {
                next = -1;
            }
        } else {                              // sojusz: rzadko sie rozpada
            if (r < 0.10) {
                next = 0;
            }
        }
        if (next > cur && next > 0 && !canAlly(a.id, b.id)) {
            next = 0;   // limit sojuszy wyczerpany - najwyzej chlodny pokoj
        }
        if (next != cur) {
            setRel(a.id, b.id, next);
            updateThreatened();
            if (next < 0 && seasonalWarmth() < 0.35) {
                addEvent("event.winter_war", a.id, b.id);   // zimowa wojna o zapasy
                unlock(Achievement.WINTER_WAR);
            } else {
                addEvent(next < 0 ? "event.war" : (next > 0 ? "event.ally" : "event.peace"), a.id, b.id);
            }
        }
    }

    /**
     * Dozynki: na poczatku jesieni osady z ogniskiem ucztuja (koszt 2 jedzenia,
     * morale w gore).
     */
    private void harvestFestival() {
        for (Tribe t : tribes) {
            if (t.granary == null || !t.bonfireLit() || tribePopulation(t.id) == 0) {
                continue;   // bez ognia nie ma dozynek (Porcja z opalem)
            }
            // Organizuj dożynki tylko w przypadku nadwyżki (powyżej 10 jedzenia)
            if (t.stock(Resource.FOOD) > 10 && t.take(Resource.FOOD, 2)) {
                t.morale = Math.min(1.0, t.morale + 0.35);
                // Każda osada dostaje własny, klikalny wpis w kronice
                addEvent("event.festival", t.id, -1);
            }
        }
    }

    private int[] randomLandSpot() {
        for (int t = 0; t < 3000; t++) {
            int x = rng.nextInt(world.getWidth());
            int y = rng.nextInt(world.getHeight());
            if (world.isWalkable(x, y) && world.soilAt(x, y) > 0) {
                return new int[]{x, y};
            }
        }
        return null;
    }

    private void seedBees() {
        int bees_n = Math.max(20, Math.min(220, (world.getWidth() * world.getHeight()) / 900));
        for (int i = 0; i < bees_n && !flora.isEmpty(); i++) {
            Flora f = flora.get(rng.nextInt(flora.size()));
            bees.add(new Bee(f.x, f.y));
        }
    }

    private void seedBirds() {
        int flocks_n = Math.max(4, Math.min(24, (world.getWidth() * world.getHeight()) / 6000));
        flockX = new double[flocks_n];
        flockY = new double[flocks_n];
        flockTX = new double[flocks_n];
        flockTY = new double[flocks_n];
        for (int f = 0; f < flocks_n; f++) {
            int[] c = randomLandSpot();
            double cx = c == null ? world.getWidth() / 2.0 : c[0];
            double cy = c == null ? world.getHeight() / 2.0 : c[1];
            flockX[f] = cx;
            flockY[f] = cy;
            flockTX[f] = cx;
            flockTY[f] = cy;
            int n = (f < 2) ? 1 : BIRDS_PER_FLOCK; // część stad to pojedyncze ptaki
            for (int i = 0; i < n; i++) {
                birds.add(new Bird(cx + rng.nextDouble() * 4 - 2, cy + rng.nextDouble() * 4 - 2, f));
            }
        }
    }

    // ---------- pętla ----------
    public void update(double dt) {
        if (npcGrid == null) {
            rebuildGrids();   // nowy swiat albo wczytany zapis: pozar i osady pytaja o sasiadow przed recount()
        }
        jobTimer -= dt;
        blockAcc += dt;
        clashTimer -= dt;
        if (jobTimer <= 0) {
            double bdt = blockAcc;   // ~1 s: podsystemy bloku MUSZA dostac czas bloku, nie klatki
            blockAcc = 0;
            for (Tribe t : tribes) {
                t.generateJobs(this);

            }
            boolean eventChanged = globalEvent.update((float) bdt, isNight());
            if (eventChanged) {
                addEvent(globalEvent.getCurrentEvent().key, -1, -1);
            }
            ensureNames();
            updateMigration(bdt);
            updateRuins(bdt);
            updateFaith(bdt);
            updatePrayers(bdt);               // lud prosi boga o to, czego mu brak
            extinctTimer -= bdt;
            if (extinctTimer <= 0) {
                extinctTimer = 5.0;

                int alive = 0;
                for (Npc n : npcs) {
                    if (!n.dead) {
                        alive++;
                    }
                }

                if (alive > peakPopulation) {
                    peakPopulation = alive;

                    // uchwyć też najludniejszą osadę w tej chwili szczytu
                    peakTribeId = -1;
                    peakTribePop = 0;
                    for (Tribe t : tribes) {
                        int tp = tribePopulation(t.id);
                        if (tp > peakTribePop) {
                            peakTribePop = tp;
                            peakTribeId = t.id;
                        }
                    }
                }

                for (Tribe t : tribes) {
                    if (t.granary != null && tribePopulation(t.id) == 0 && reportedExtinct.add(t.id)) {
                        addEvent("event.extinct", t.id, -1);
                        plunderRuins(t);         // sąsiedni wrogowie rabują resztki
                        updateThreatened();   // martwy wróg przestaje straszyć sąsiadów
                    }
                }
            }

            Season nowSeason = season();
            if (nowSeason != lastSeason) {
                boolean winterEnded = lastSeason == Season.WINTER && nowSeason == Season.SPRING;
                lastSeason = nowSeason;
                if (nowSeason == Season.AUTUMN) {
                    harvestFestival();
                }
                if (nowSeason == Season.WINTER) {
                    remembranceDay();   // u progu zimy - wspomnienie zmarlych
                }
                if (winterEnded) {
                    for (Tribe t : tribes) {                       // ktokolwiek dotrwal do wiosny
                        if (t.granary != null && tribePopulation(t.id) > 0) {
                            unlock(Achievement.SURVIVE_WINTER);
                            break;
                        }
                    }
                }
            }
            boolean frozen = waterFrozen();
            if (frozen && !freezeReported) {
                freezeReported = true;
                addEvent("event.freeze", -1, -1);
            } else if (!frozen) {
                freezeReported = false;
            }
            applyElderCouncilBuff();
            applyLeaderInfluence();           // wodz podnosi ducha i organizuje prace osady
            applySpoilage(bdt);               // letni upal trawi nadwyzki surowego jedzenia
            updateFirewood(bdt);              // mrozne pory: ognisko trawi drewno
            updateRetraining(bdt);            // osada uczy sie brakujacego zawodu
            updateCrowding(bdt);              // sygnal: brak dachow wstrzymuje przyrost
            updateAllyAid(bdt);               // sojusznicy ratuja sie zbozem w glodzie
            updateRefugees(bdt);              // niedobitki bez osady szukaja schronienia
            updateApprenticeship(bdt);        // dzieci przejmuja wprawe po mistrzach fachu
            updateNeighborTies(bdt);          // sasiedztwo zbliza albo zaognia relacje
            updateConquest(bdt);              // mocarstwo szuka slabszych sasiadow
            updateWarband(bdt);               // zbiorka i wymarsz oddzialow
            updateRout(bdt);                  // zalamanie szyku i odwrot
            updateSurrender(bdt);             // kapitulacja i danina konczaca wojne
            monumentAura.update(this, bdt);   // aura Pomnika: slawa + blask na sasiadow
            checkAchievements();   // raz na sekunde wystarczy (osiagniecia to rzadkie zdarzenia)
            jobTimer = 1.0;
        }

        elapsed += dt;
        time = (time + dt / dayLength) % 1.0;
        yearTime += dt;

        updateWeather(dt);
        updateFrost(dt);
        updateDrought(dt);
        updateIgnition(dt);
        updateWildfire(dt);
        updateCropRaids(dt);
        updateWolfRaids(dt);
        updateWinterCull(dt);
        grassAcc += dt * (0.5 + 0.5 * seasonalWarmth()) * godVegMul * weatherVegMul();
        if (grassAcc >= 0.5) {                 // co ~0.5 s swiata: ten sam przyrost, 30x mniej skanow
            world.updateGrass(grassAcc);
            grassAcc = 0;
        }

        recountAcc += dt;
        if (recountAcc >= 0.05) {   // zliczenia i siatki max 20x/s swiata (x4 nie mnozy kosztu)
            recountAcc = 0;
            recount();
        }

        int aliveSheep = 0;
        int aliveWolves = 0;

        for (Animal a : animals) {
            a.update(dt, this);
        }

        if (!pending.isEmpty()) {
            animals.addAll(pending);
            pending.clear();
        }

        animals.removeIf(a -> a.dead);

        for (Npc n : npcs) {
            n.update(dt, this);
        }

        if (!npcPending.isEmpty()) {
            npcs.addAll(npcPending);
            npcPending.clear();
        }

        for (int i = npcs.size() - 1; i >= 0; i--) {
            Npc n = npcs.get(i);
            if (!n.dead) {
                continue;
            }
            if (n.adult() && n.tribe != null && n.tribe.granary != null
                    && Math.hypot(n.x - n.tribe.homeX, n.y - n.tribe.homeY) < 45
                    && graves.size() < 60) {
                graves.add(new float[]{(float) n.x, (float) n.y, (float) elapsed});
                // zaloba: strata boli mniej tam, gdzie stoi kapliczka i jest komu odprawic obrzed
                double grief = n.tribe.shrine != null ? 0.005 : 0.012;
                n.tribe.morale = Math.max(0, n.tribe.morale - grief);
            }
            if (n.tribe != null && n.armed && n.adult()
                    && Math.hypot(n.x - n.tribe.homeX, n.y - n.tribe.homeY) > 30) {
                n.tribe.warbandLosses++;   // polegl w polu - to lamie ducha oddzialu
            }
            if (soulSpawns.size() < 40) {
                soulSpawns.add(new float[]{(float) n.x, (float) n.y});   // duszyczka nad cialem
            }
            npcs.remove(i);
        }
        graves.removeIf(g -> elapsed - g[2] > 900);   // po ~15 min swiata mogila zarasta

        for (Tribe t : tribes) {
            t.morale = Math.max(0, t.morale - MORALE_DECAY * dt);

            if (t.leader != null && !t.leader.dead) {
                t.morale = Math.min(1.0, t.morale + LEADER_MORALE * dt);
            }

            // -------- ZARZĄDZANIE ZDROWIEM: Kwarantanna --------
            updateQuarantine(t, dt);

            if (t.pen != null && t.livestock > 0) {
                float livestockMul = t.livestockBonus();
                // PASTWISKO vs PASZA: latem stado zywi sie samo, zima trzeba je karmic z zapasow
                double graze = Math.max(0.0, (seasonalWarmth() - 0.25) / 0.75);   // 0 zima .. 1 lato
                t.penYield += t.livestock * PEN_FOOD_RATE * livestockMul * graze * dt;
                while (t.penYield >= 1) {
                    t.deposit(Resource.FOOD, 1);
                    t.penYield -= 1;
                }
                if (graze < 0.6) {                       // chlodne pory: karmienie z magazynu
                    fodderAcc += t.livestock * FODDER_RATE * (1.0 - graze) * dt;
                    while (fodderAcc >= 1.0) {
                        fodderAcc -= 1.0;
                        if (!t.take(Resource.FOOD, 1)) {
                            if (t.livestock > 0 && rng.nextDouble() < 0.35) {
                                t.livestock--;           // glodne stado przepada
                                t.morale = Math.max(0, t.morale - 0.03);
                                addEvent("event.starve.livestock", t.id, -1);
                            }
                            break;
                        }
                    }
                }
            }
        }

        // -------- Badania technologii --------
        techTimer += dt;
        if (techTimer >= TECH_CHECK_INTERVAL) {
            techTimer = 0;
            for (Tribe t : tribes) {
                updateResearch(t, dt);
            }
        }

        // -------- Dyplomacja -------- (wlasny wewnetrzny zegar: diploTimer/DIPLO_CHECK co 20 s)
        updateDiplomacy(dt);

        // (osiagniecia sprawdzane raz na sekunde w bloku jobTimer)
        tryColonize(dt);

        leaderTimer -= dt;
        if (leaderTimer <= 0) {
            selectLeaders();
            leaderTimer = LEADER_RESELECT;
        }

        // PTAKI WEDROWNE: jesienia odlatuja, wiosna wracaja (zima zostaja tylko wrony w tle audio)
        boolean birdSeason = seasonalWarmth() > 0.32;
        if (birdSeason) {
            if (!birdsHome) {
                birdsHome = true;
                for (Bird b : birds) {
                    b.x = flockX[b.flock] + rng.nextDouble() * 4 - 2;
                    b.y = flockY[b.flock] + rng.nextDouble() * 4 - 2;
                }
            }
            updateFlocks(dt);
            for (Bird b : birds) {
                double px = b.x, py = b.y;
                b.update(dt, this, flockX[b.flock], flockY[b.flock]);
                double ddx = b.x - px, ddy = b.y - py;
                if (ddx * ddx + ddy * ddy > 1e-8) {
                    b.heading = Math.atan2(ddy, ddx);   // kierunek z faktycznego przesuniecia
                }
            }
        } else {
            birdsHome = false;
        }

        boolean beeSeason = seasonalWarmth() > 0.30;   // zima: pszczoly w ulach (hibernacja)
        if (beeSeason) {
            if (!beesAwake) {
                beesAwake = true;
                for (Bee b : bees) {
                    b.wake();   // wiosna: nowy cel zamiast kwiatu sprzed zimy
                }
            }
            for (Bee b : bees) {
                b.update(dt, this);
            }
        } else {
            beesAwake = false;
        }

        vegAcc += dt;
        if (vegAcc >= VEG_TICK) {
            tickTrees(vegAcc);
            tickFlora(vegAcc);
            tickCrops(vegAcc);
            vegAcc = 0;
        }
        // -------- Wymiana Kulturalna --------
        // Plemiona z Rynkiem i Biblioteką, które są w sojuszu z innymi cywilizacjami o podobnej strukturze,
        // zyskują pasywny przepływ wiedzy i stabilizację morale (symulacja "szlaku jedwabnego").
        applyCulturalExchange(dt);

        // Wewnątrz metody public void update(float dt) - na samym końcu, tuż przed zamykającą klamrą methody:
        processInterTribeRelations(dt);

        // Aktualizacja tornada
        if (tornadoActive) {
            updateTornado(dt);
        }
    }

    private void updateFlocks(double dt) {
        for (int f = 0; f < flockX.length; f++) {
            double dx = flockTX[f] - flockX[f], dy = flockTY[f] - flockY[f];
            double d = Math.hypot(dx, dy);
            if (d < 2) {
                flockTX[f] = 10 + rng.nextDouble() * (world.getWidth() - 20);
                flockTY[f] = 10 + rng.nextDouble() * (world.getHeight() - 20);
            } else {
                flockX[f] += dx / d * 1.5 * dt;
                flockY[f] += dy / d * 1.5 * dt;
            }
        }
    }

    private void recount() {
        for (int i = 0; i < counts.length; i++) {
            counts[i] = 0;
        }
        for (Animal a : animals) {
            if (!a.dead) {
                counts[a.species.ordinal()]++;
            }
        }
        if (tribePopCache.length < tribes.size()) {
            tribePopCache = new int[tribes.size()];
            sickCache = new int[tribes.size()];
            elderCache = new int[tribes.size()];
            bareCache = new int[tribes.size()];
            homelessCache = new int[tribes.size()];
        } else {
            java.util.Arrays.fill(tribePopCache, 0);
            java.util.Arrays.fill(sickCache, 0);
            java.util.Arrays.fill(elderCache, 0);
            java.util.Arrays.fill(bareCache, 0);
            java.util.Arrays.fill(homelessCache, 0);
        }
        for (Npc p : npcs) {
            if (!p.dead && p.group >= 0 && p.group < tribePopCache.length) {
                tribePopCache[p.group]++;
                if (p.sick) {
                    sickCache[p.group]++;
                }
                if (p.age > p.getLifeSpan() * 0.8) {
                    elderCache[p.group]++;
                }
                if (!p.clothed && p.adult()) {
                    bareCache[p.group]++;
                }
                if (p.homeless()) {
                    homelessCache[p.group]++;
                }
            }
        }
        rebuildGrids();
    }

    /**
     * Siatki sasiedztwa (transient, wiec po wczytaniu zapisu ich nie ma).
     */
    private void rebuildGrids() {
        if (npcGrid == null) {
            npcGrid = new SpatialGrid<>(world.getWidth(), world.getHeight());
            animalGrid = new SpatialGrid<>(world.getWidth(), world.getHeight());
            npcQueryBuf = new ArrayList<>(64);
            animalQueryBuf = new ArrayList<>(64);
        }
        npcGrid.clear();
        for (Npc p : npcs) {
            if (!p.dead) {
                npcGrid.insert(p, p.x, p.y);
            }
        }
        animalGrid.clear();
        for (Animal a : animals) {
            if (!a.dead) {
                animalGrid.insert(a, a.x, a.y);
            }
        }
    }

    private void tickTrees(double dt) {
        List<Tree> born = new ArrayList<>();
        for (Tree t : trees) {
            t.grow(dt);
            if (t.age > t.lifeSpan) {
                t.dead = true;
                continue;
            }
            double soil = world.soilAt(t.x, t.y);
            if (t.size > 0.6 && trees.size() + born.size() < (int) (MAX_TREES * vegScale)) {
                if (rng.nextDouble() < 0.45 * soil * growthMul() * dt) { // Z 0.06 na 0.15
                    int range = (int) (2 + 5 * soil);
                    int nx = t.x + rng.nextInt(range * 2 + 1) - range;
                    int ny = t.y + rng.nextInt(range * 2 + 1) - range;
                    if (world.inBounds(nx, ny) && world.soilAt(nx, ny) > 0
                            && world.isWalkable(nx, ny) && !treeAt[nx][ny]) {
                        born.add(new Tree(nx, ny, 0.1, rng.nextLong(), world.soilAt(nx, ny)));
                        treeAt[nx][ny] = true;
                    }
                }
            }
        }
        trees.removeIf(t -> {
            if (t.dead) {
                treeAt[t.x][t.y] = false;
                return true;
            }
            return false;
        });
        trees.addAll(born);
    }

    private void tickFlora(double dt) {
        List<Flora> born = new ArrayList<>();
        double grow = growthMul(); // ~0.15 zima ... ~1.1 lato
        double frost = Math.max(0.0, 0.35 - seasonalWarmth()) * 12.0;   // mroz: przyspieszone wiedniecie
        for (Flora f : flora) {
            f.age += dt * (1.0 + frost);
            if (f.age > f.life) {
                f.dead = true;
                continue;
            }
            if (f.age > 3 && flora.size() + born.size() < (int) (MAX_FLORA * vegScale)) {
                int cx = (int) Math.round(f.x), cy = (int) Math.round(f.y);
                double soil = world.inBounds(cx, cy) ? world.soilAt(cx, cy) : 0;
                if (rng.nextDouble() < 0.12 * soil * grow * dt) { // zima: niemal brak rozsiewania
                    int nx = cx + rng.nextInt(7) - 3, ny = cy + rng.nextInt(7) - 3;
                    if (world.inBounds(nx, ny) && world.isWalkable(nx, ny) && world.soilAt(nx, ny) > 0) {
                        double fx = nx + rng.nextDouble() - 0.5, fy = ny + rng.nextDouble() - 0.5;
                        born.add(new Flora(fx, fy, f.type, rng.nextLong(), 30 + rng.nextDouble() * 40));
                    }
                }
            }
        }
        flora.removeIf(f -> f.dead);
        flora.addAll(born);

        int guard = 0;
        int cap = (int) (Math.min(FLORA_TARGET, MAX_FLORA) * vegScale);   // cel nie moze przekraczac limitu
        int target = (int) (cap * Math.max(0.0, (seasonalWarmth() - 0.15) / 0.85));
        while (flora.size() < target && guard < 400) {
            guard++;
            Flora f = makeFlora(rng.nextInt(world.getWidth()), rng.nextInt(world.getHeight()));
            if (f != null) {
                flora.add(f);
            }
        }
    }

    // ---------- zapytania zwierząt ----------
    public Animal nearestPrey(Animal pred, double radius) {
        Animal best = null;
        double bd = radius * radius;
        for (Animal a : animalGrid.query(pred.x, pred.y, radius, animalQueryBuf)) {
            if (a.dead || a.species.diet != Species.Diet.HERBIVORE) {
                continue;
            }
            double dx = a.x - pred.x, dy = a.y - pred.y;
            double d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = a;
            }
        }
        return best;
    }

    public Animal nearestPredator(Animal prey, double radius) {
        Animal best = null;
        double bd = radius * radius;
        for (Animal a : animals) {
            if (a.dead || a.species.diet != Species.Diet.CARNIVORE) {
                continue;
            }
            double dx = a.x - prey.x, dy = a.y - prey.y;
            double d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = a;
            }
        }
        return best;
    }

    public Animal nearbyMate(Animal me, double radius) {
        if (seasonalWarmth() < 0.40) {
            return null;   // SEZON GODOWY: zwierzeta lecza sie od wiosny do lata, nie w mroz
        }
        double bd = radius * radius;
        Iterable<Animal> pool = radius <= 50 ? animalGrid.query(me.x, me.y, radius, animalQueryBuf) : animals;
        for (Animal a : pool) {
            if (a == me || a.dead || a.species != me.species || !a.canMate()) {
                continue;
            }
            double dx = a.x - me.x, dy = a.y - me.y;
            if (dx * dx + dy * dy < bd) {
                return a;
            }
        }
        return null;
    }

    public void spawnOffspring(Species s, double x, double y, double energy) {
        if (counts[s.ordinal()] >= caps[s.ordinal()] * godAnimalCapMul) {
            return;
        }
        double ox = x + (rng.nextDouble() - 0.5);
        double oy = y + (rng.nextDouble() - 0.5);
        int ix = (int) Math.round(ox), iy = (int) Math.round(oy);
        if (!world.inBounds(ix, iy) || !world.isWalkable(ix, iy)) {
            ox = x;
            oy = y;
        }
        pending.add(new Animal(s, ox, oy, energy, rng));
        counts[s.ordinal()]++;
    }

    public int countSpecies(Species s) {
        return counts[s.ordinal()];
    }

    public int cap(Species s) {
        return caps[s.ordinal()];
    }

    public World world() {
        return world;
    }

    public Random rng() {
        return rng;
    }

    // ---------- zapytania/akcje NPC ----------
    public Flora nearestBerry(double x, double y, double radius) {
        Flora best = null;
        double bd = radius * radius;
        for (Flora f : flora) {
            if (f.dead || f.type != Flora.Type.BERRY) {
                continue;
            }
            double dx = f.x - x, dy = f.y - y;
            double d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = f;
            }
        }
        return best;
    }

    public void consumeFlora(Flora f) {
        f.dead = true;   // fizyczne usuniecie: removeIf w tickFlora (bez liniowego szukania per kes)
    }

    /**
     * Najbliższe runo leśne (jagody/grzyby) - jedzenie dla NPC.
     */
    public Flora nearestForage(double x, double y, double radius) {
        Flora best = null;
        double bd = radius * radius;
        for (Flora f : flora) {
            if (f.dead) {
                continue;
            }
            if (f.type != Flora.Type.BERRY && f.type != Flora.Type.MUSHROOM) {
                continue;
            }
            double dx = f.x - x, dy = f.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = f;
            }
        }
        return best;
    }

    public Tree nearestTree(double x, double y, double radius) {
        Tree best = null;
        double bd = radius * radius;
        for (Tree t : trees) {
            if (t.dead) {
                continue;
            }
            double dx = (t.x + 0.5) - x, dy = (t.y + 0.5) - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    /**
     * Najbliższy kwiat na zioła lecznicze.
     */
    public Flora nearestHerb(double x, double y, double radius) {
        Flora best = null;
        double bd = radius * radius;
        for (Flora f : flora) {
            if (f.dead || f.type != Flora.Type.FLOWER) {
                continue;
            }
            double dx = f.x - x, dy = f.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = f;
            }
        }
        return best;
    }

    /**
     * Najbliższe osiągalne (na lądzie) złoże minerałów.
     */
    public ResourceNode nearestNode(double x, double y, double radius) {
        ResourceNode best = null;
        double bd = radius * radius;
        for (ResourceNode n : nodes) {
            if (n.depleted || !world.isWalkable(n.x, n.y)) {
                continue;
            }
            double dx = (n.x + 0.5) - x, dy = (n.y + 0.5) - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        return best;
    }

    /**
     * Najbliższy kafel z wodą (pierścieniami od środka).
     */
    public int[] nearestWater(int cx, int cy, int radius) {
        // OBWOD pierscienia zamiast pelnego kwadratu z filtrem: O(r^2) zamiast O(r^3)
        for (int r = 1; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {                 // gorna i dolna krawedz
                int[] h = waterSpot(cx + dx, cy - r);
                if (h != null) {
                    return h;
                }
                h = waterSpot(cx + dx, cy + r);
                if (h != null) {
                    return h;
                }
            }
            for (int dy = -r + 1; dy <= r - 1; dy++) {         // boki (bez naroznikow)
                int[] h = waterSpot(cx - r, cy + dy);
                if (h != null) {
                    return h;
                }
                h = waterSpot(cx + r, cy + dy);
                if (h != null) {
                    return h;
                }
            }
        }
        return null;
    }

    private int[] waterSpot(int x, int y) {
        return (world.inBounds(x, y) && world.isWater(x, y)) ? new int[]{x, y} : null;
    }

    public void chopTree(Tree t) {
        t.dead = true;
        trees.remove(t);
        treeAt[t.x][t.y] = false;
    }

    public void gatherNode(ResourceNode n) {
        if (n.type == ResourceNode.Type.GOLD) {
            unlock(Achievement.GOLD_MINE);   // pierwsza bryla zlota (unlock jest idempotentny)
        }
        n.amount--;
        if (n.amount <= 0) {
            n.depleted = true;
            nodes.remove(n);
        }
    }

    public void addBuilding(Building b) {
        buildings.add(b);
    }

    public void removeBuilding(Building b) {
        buildings.remove(b);
        clearBuildingRefs(b);
    }

    /**
     * Losowy kwiat w pobliżu (cel dla pszczół).
     */
    public Flora randomFlowerNear(double x, double y, double radius, Random r) {
        List<Flora> near = new ArrayList<>();
        double r2 = radius * radius;
        for (Flora f : flora) {
            if (f.dead || f.type != Flora.Type.FLOWER) {
                continue;
            }
            double dx = f.x - x, dy = f.y - y;
            if (dx * dx + dy * dy < r2) {
                near.add(f);
            }
        }
        return near.isEmpty() ? null : near.get(r.nextInt(near.size()));
    }

    /**
     * Partner do rozmnożenia: ta sama grupa, dorosły, w zasięgu, gotowy.
     */
    public Npc nearbyMate(Npc me, double radius) {
        double bd = radius * radius;
        Iterable<Npc> pool = radius <= 50 ? npcGrid.query(me.x, me.y, radius, npcQueryBuf) : npcs;
        for (Npc n : pool) {
            if (n == me || n.dead || n.group != me.group || !n.canMate()) {
                continue;
            }
            double dx = n.x - me.x, dy = n.y - me.y;
            if (dx * dx + dy * dy < bd) {
                return n;
            }
        }
        return null;
    }

    /**
     * Najbliższa zwierzyna łowna (roślinożercy). Bez broni tylko drobna
     * (zające).
     */
    public Animal nearestGame(double x, double y, double radius, boolean armed) {
        Animal best = null;
        double bd = radius * radius;
        for (Animal a : animals) {
            if (a.dead || a.species.diet != Species.Diet.HERBIVORE) {
                continue;
            }
            if (!armed && a.species != Species.HARE) {
                continue;
            }
            double dx = a.x - x, dy = a.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = a;
            }
        }
        return best;
    }

    /**
     * Upoluj zwierzę: znika z mapy, zwraca ilość mięsa (FOOD).
     */
    public int huntAnimal(Animal a) {
        a.dead = true;
        return switch (a.species) {
            case DEER ->
                3;
            case SHEEP ->
                2;
            default ->
                1; // HARE
        };
    }

    /**
     * Najbliższa dzika owca do oswojenia.
     */
    public Animal nearestTameable(double x, double y, double radius) {
        Animal best = null;
        double bd = radius * radius;
        for (Animal a : animals) {
            if (a.dead || a.species != Species.SHEEP) {
                continue;
            }
            double dx = a.x - x, dy = a.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = a;
            }
        }
        return best;
    }

    private void tickCrops(double dt) {
        int rotted = 0;
        for (Crop c : crops) {
            c.grow(dt * growthMul());
            if (!c.dead && c.growth > 9.2) {   // przejrzale zboze osypuje sie na pniu
                c.dead = true;
                rotted++;
            }
        }
        if (rotted > 0) {
            addEvent("event.rot", -1, -1);
        }
        crops.removeIf(c -> c.dead);
    }

    public void addCrop(int x, int y) {
        if (!world.inBounds(x, y)) {
            return;
        }
        crops.add(new Crop(x, y, rng.nextLong(), world.soilAt(x, y)));
    }

    public boolean cropAt(int x, int y) {
        for (Crop c : crops) {
            if (!c.dead && c.x == x && c.y == y) {
                return true;
            }
        }
        return false;
    }

    public Crop nearestMatureCrop(double x, double y, double radius) {
        Crop best = null;
        double bd = radius * radius;
        for (Crop c : crops) {
            if (c.dead || !c.mature()) {
                continue;
            }
            double dx = (c.x + 0.5) - x, dy = (c.y + 0.5) - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = c;
            }
        }
        return best;
    }

    public int cropCountNear(double cx, double cy, double radius) {
        int n = 0;
        double r2 = radius * radius;
        for (Crop c : crops) {
            if (c.dead) {
                continue;
            }
            double dx = (c.x + 0.5) - cx, dy = (c.y + 0.5) - cy;
            if (dx * dx + dy * dy < r2) {
                n++;
            }
        }
        return n;
    }

    /**
     * Dobry kafel pod pole w pobliżu domu: żyzny, suchy, niezajęty uprawą.
     */
    public int[] farmTileNear(double cx, double cy, int radius, Random r) {
        for (int t = 0; t < 200; t++) {
            int x = (int) Math.round(cx) + r.nextInt(radius * 2 + 1) - radius;
            int y = (int) Math.round(cy) + r.nextInt(radius * 2 + 1) - radius;
            if (!world.inBounds(x, y) || !world.isWalkable(x, y)) {
                continue;
            }
            if (world.soilAt(x, y) < 0.5 || cropAt(x, y)) {
                continue;
            }

            if (Math.abs(x - cx) < 5 && Math.abs(y - cy) < 5) {
                continue;
            }

            return new int[]{x, y};
        }
        return null;
    }

    public int harvestCrop(Crop c) {
        c.dead = true;
        return 3; // plon w jednostkach jedzenia
    }

    public void spawnNpc(Tribe tribe, double x, double y) {
        spawnNpc(tribe, x, y, null, null);
    }

    public void spawnNpc(Tribe tribe, double x, double y, Npc parentA, Npc parentB) {
        if (npcs.size() + npcPending.size() >= NPC_CAP) {
            return;
        }
        double ox = x + (rng.nextDouble() - 0.5), oy = y + (rng.nextDouble() - 0.5);
        int ix = (int) Math.round(ox), iy = (int) Math.round(oy);
        if (!world.inBounds(ix, iy) || !world.isWalkable(ix, iy)) {
            ox = x;
            oy = y;
        }
        Npc child = (parentA != null && parentB != null)
                ? new Npc(ox, oy, tribe, rng, parentA, parentB)
                : new Npc(ox, oy, tribe, rng);
        npcPending.add(child);
    }

    /**
     * Najbliższy NPC z WROGIEGO plemienia (cel walki).
     */
    public Npc nearestEnemy(Npc me, double radius) {
        Npc best = null;
        double bd = radius * radius;
        for (Npc n : npcGrid.query(me.x, me.y, radius, npcQueryBuf)) {
            if (n == me || n.dead || n.group == me.group || !areHostile(me.group, n.group)) {
                continue;
            }
            double dx = n.x - me.x, dy = n.y - me.y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        return best;
    }

    private int rel(int a, int b) {
        if (relations == null || a < 0 || b < 0 || a >= relations.length || b >= relations.length) {
            return 0;
        }
        return relations[a][b];
    }

    /**
     * Plemię - cel rajdu: nie własne, nie sojusznik, z zapasem jedzenia w
     * spichlerzu.
     */
    public Tribe raidTarget(Npc me) {
        Tribe best = null;
        double bd = Double.MAX_VALUE;
        for (Tribe t : tribes) {
            if (t.id == me.group || areAllied(me.group, t.id)) {
                continue;
            }
            if (t.granary == null || t.stock(Resource.FOOD) < 5) {
                continue;
            }
            double dx = t.homeX - me.x, dy = t.homeY - me.y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    /**
     * Plemię - partner handlowy: sojusznik z nadwyżką jedzenia na sprzedaż.
     */
    public Tribe tradeTarget(Npc me) {
        Tribe best = null;
        double bd = Double.MAX_VALUE;
        for (Tribe t : tribes) {
            if (t.id == me.group || !areAllied(me.group, t.id)) {
                continue;
            }
            if (t.granary == null || t.stock(Resource.FOOD) < TRADE_SURPLUS) {
                continue;
            }
            double dx = t.homeX - me.x, dy = t.homeY - me.y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    /**
     * Najblizszy bezbronny czlowiek w dziczy (z dala od osad) - lup dla wilka.
     */
    public Npc nearestVulnerableNpc(Animal pred, double radius) {
        Npc best = null;
        double bd = radius * radius;
        // zima glodne wilki podchodza pod osady: strefa bezpieczna kurczy sie z chlodem
        // (lato: pelne 16 kafli; srogi mroz: ledwie ~7 - tylko sam srodek wioski chroni)
        double safe = WILD_RADIUS * (0.45 + 0.55 * seasonalWarmth());
        if (globalEvent.isBloodMoon()) {
            safe *= 0.5;   // tej nocy wilki wchodza miedzy chaty
        }
        for (Npc n : npcs) {
            if (n.dead || n.armed) {
                continue;                 // uzbrojonych wilki unikaja
            }
            if (minHomeDist2(n.x, n.y) < safe * safe) {
                continue; // bezpieczni w osadzie
            }
            double dx = n.x - pred.x, dy = n.y - pred.y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        return best;
    }

    /**
     * Najblizszy drapieznik (do ucieczki NPC).
     */
    public Animal nearestThreatAnimal(double x, double y, double radius) {
        Animal best = null;
        double bd = radius * radius;
        for (Animal a : animals) {
            if (a.dead || a.species.diet != Species.Diet.CARNIVORE) {
                continue;
            }
            double dx = a.x - x, dy = a.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = a;
            }
        }
        return best;
    }

    /**
     * Rozrost cywilizacji: duze, syte plemie wysyla osadnikow, ktorzy zakladaja
     * nowa osade.
     */
    private void tryColonize(double dt) {
        colonyTimer -= dt;
        if (colonyTimer > 0) {
            return;
        }
        colonyTimer = COLONY_CHECK;
        if (npcs.size() + npcPending.size() + SPLIT_GROUP > NPC_CAP) {
            return; // brak miejsca na osadnikow
        }
        for (Tribe t : tribes) {
            if (t.granary == null || t.threatened) {
                continue;          // nie kolonizuj w zagrozeniu
            }
            if (tribePopulation(t.id) < SPLIT_POP) {
                continue;
            }
            if (t.stock(Resource.FOOD) < SPLIT_FOOD) {
                continue;
            }
            int[] spot = colonySpot();
            if (spot == null) {
                continue;
            }
            if (elapsed - lastColonyTime < 180) {
                return;   // kolonizacja to rzadkie swieto: najwyzej raz na ~180 s swiata
            }
            foundColony(t, spot);        // <- BRAKUJACE WYWOLANIE: bez niego kolonie nie powstawaly
            colonyTimer = COLONY_COOLDOWN;
            return;                      // jedna kolonia na raz
        }
    }

    private boolean foundColony(Tribe parent, int[] spot) {
        if (elapsed - lastColonyTime < 180) {
            return false;   // kolonizacja to rzadkie swieto: najwyzej raz na ~180 s swiata
        }
        lastColonyTime = elapsed;
        int id = tribes.size();
        Tribe colony = new Tribe(id, spot[0] + 0.5, spot[1] + 0.5);
        Building granary = new Building(Building.Type.GRANARY, spot[0], spot[1], rng.nextLong());
        granary.progress = 1.0;
        colony.granary = granary;
        buildings.add(granary);
        tribes.add(colony);
        addEvent("event.colony", parent.id, id);
        ensureRelations(tribes.size());
        for (Tribe o : tribes) {
            if (o == colony || o == parent) {
                continue;
            }
            setRel(colony.id, o.id, rel(parent.id, o.id));  // dziedziczy przyjaciol i wrogow matki
        }
        setRel(colony.id, parent.id, 1);                    // wiez krwi = sojusz
        updateThreatened();

        int taken = Math.min(parent.stock(Resource.FOOD), SPLIT_FOOD / 2); // osadnicy zabieraja prowiant
        parent.take(Resource.FOOD, taken);
        colony.deposit(Resource.FOOD, taken);
        if (parent.take(Resource.WOOD, 4)) {
            colony.deposit(Resource.WOOD, 4);   // wyprawka na start
        }
        if (parent.take(Resource.STONE, 4)) {
            colony.deposit(Resource.STONE, 4);
        }

        for (int i = 0; i < SPLIT_GROUP; i++) {
            for (int tr = 0; tr < 100; tr++) {
                int x = spot[0] + rng.nextInt(11) - 5, y = spot[1] + rng.nextInt(11) - 5;
                if (world.inBounds(x, y) && world.isWalkable(x, y) && world.soilAt(x, y) > 0) {
                    npcPending.add(new Npc(x + 0.5, y + 0.5, colony, rng));
                    break;
                }
            }
        }
        return true;
    }

    /**
     * Odlegly kafel pod kolonie - z dala od wszystkich istniejacych osad.
     */
    private int[] colonySpot() {
        for (int t = 0; t < 4000; t++) {
            int x = rng.nextInt(world.getWidth()), y = rng.nextInt(world.getHeight());
            if (!world.isWalkable(x, y) || world.soilAt(x, y) <= 0) {
                continue;
            }
            if (minHomeDist2(x, y) < 45 * 45) {
                continue;
            }
            double omen = groundOmen(x, y);
            if (omen < -0.35) {
                continue;                       // na przeklętej ziemi nikt nie osiadzie
            }
            if (omen < 0.2 && rng.nextDouble() < 0.5) {
                continue;                       // miejsce blogoslawione ma pierwszenstwo
            }
            return new int[]{x, y};
        }
        return null;
    }

    public int tribePopulation(int id) {
        if (id >= 0 && id < tribePopCache.length) {
            return tribePopCache[id];   // zliczone raz na tick w recount()
        }
        int n = 0;                       // cache jeszcze nie obejmuje tego id (start/kolonia) - policz wprost
        for (Npc p : npcs) {
            if (!p.dead && p.group == id) {
                n++;
            }
        }
        return n;
    }

    private double minHomeDist2(double x, double y) {
        double m = Double.MAX_VALUE;
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;   // wymarla osada nie rezerwuje terenu ani nie chroni przed wilkami
            }
            double dx = x - t.homeX, dy = y - t.homeY, d = dx * dx + dy * dy;
            if (d < m) {
                m = d;
            }
        }
        return m;
    }

    /**
     * Przywodca = najstarszy zyjacy dorosly danego plemienia.
     */
    private void selectLeaders() {
        Npc[] best = new Npc[tribes.size()];
        double[] score = new double[tribes.size()];
        for (Npc n : npcs) {
            if (n.dead || !n.adult() || n.group < 0 || n.group >= best.length) {
                continue;
            }
            // autorytet: lata zycia, odwaga, wprawa w fachu i miano wojownika
            double s = n.age * 0.5 + n.bravery * 8 + n.exp * 10 + (n.role == Npc.Role.WARRIOR ? 3 : 0);
            if (best[n.group] == null || s > score[n.group]) {
                best[n.group] = n;
                score[n.group] = s;
            }
        }
        for (Tribe t : tribes) {
            Npc prev = t.leader;
            Npc now = (t.id >= 0 && t.id < best.length) ? best[t.id] : null;
            t.leader = now;
            if (prev == null || now == prev || now == null
                    || t.granary == null || tribePopulation(t.id) == 0) {
                continue;                       // pierwszy wybor w swiecie przechodzi bez fanfar
            }
            if (prev.dead) {                    // wodz padl - osada oplakuje i wynosi nastepce
                t.morale = Math.max(0, t.morale - 0.06);
                addEvent("event.leader.dead", t.id, -1);
            }
            addEvent("event.leader.new", t.id, -1);
        }
    }

    /**
     * Światło dnia 0..1 (0 = północ, 1 = południe).
     */
    public double daylight() {
        return daylightMul * (Math.sin(time * 2 * Math.PI - Math.PI / 2) + 1) / 2.0;
    }

    public boolean isNight() {
        return daylight() < 0.3;
    }

    public double timeOfDay() {
        return time;
    }

    public List<Animal> getAnimals() {
        return animals;
    }

    public List<Tree> getTrees() {
        return trees;
    }

    public List<Flora> getFlora() {
        return flora;
    }

    public List<Npc> getNpcs() {
        return npcs;
    }

    public List<ResourceNode> getNodes() {
        return nodes;
    }

    public List<Building> getBuildings() {
        return buildings;
    }

    public List<Tribe> getTribes() {
        return tribes;
    }

    /**
     * Pobierz osadę po ID (zwraca null jeśli nie istnieje).
     */
    public Tribe getTribeById(int id) {
        for (Tribe t : tribes) {
            if (t.id == id) {
                return t;
            }
        }
        return null;
    }

    public List<Bee> getBees() {
        return bees;
    }

    public List<Bird> getBirds() {
        return birds;
    }

    public List<Crop> getCrops() {
        return crops;
    }

    /**
     * Ustawia faze roku (scenariusze: start w zimie itd.). 0 wiosna .. 0.75
     * zima.
     */
    public void setYearPhase(double p) {
        yearTime = Math.max(0, Math.min(0.999, p)) * YEAR_LENGTH;
        lastSeason = season();   // bez falszywego "swieta zmiany pory" w pierwszym ticku
    }

    /**
     * Faza roku 0..1 (0 = poczatek wiosny).
     */
    public double seasonPhase() {
        return (yearTime % YEAR_LENGTH) / YEAR_LENGTH;
    }

    public Season season() {
        double p = seasonPhase();
        if (p < 0.25) {
            return Season.SPRING;
        }
        if (p < 0.50) {
            return Season.SUMMER;
        }
        if (p < 0.75) {
            return Season.AUTUMN;
        }
        return Season.WINTER;
    }

    /**
     * 0 = srodek zimy, 1 = pelnia lata (gladko).
     */
    public double seasonalWarmth() {
        double w = 0.5 + 0.5 * seasonSeverity * Math.cos(2 * Math.PI * (seasonPhase() - 0.375));
        return w < 0 ? 0 : (w > 1 ? 1 : w);
    }

    /**
     * Mnoznik wzrostu upraw/trawy/flory wg pory roku (~0.15 zima ... ~1.1
     * lato).
     */
    public double growthMul() {
        return (0.15 + 0.95 * seasonalWarmth()) * godVegMul * weatherVegMul();
    }

    /**
     * Mnoznik chlodu wg pory roku (~1.6 zima ... ~0.5 lato).
     */
    public double coldMul() {
        return (1.6 - 1.1 * seasonalWarmth()) * weatherColdMul();
    }

    // ===== Tryb Boga =====
    public GodResult godSpawnAnimal(Species s, double wx, double wy) {
        int ix = (int) Math.floor(wx), iy = (int) Math.floor(wy);
        if (!world.inBounds(ix, iy) || !world.isWalkable(ix, iy)) {
            return GodResult.BLOCKED;
        }
        if (counts[s.ordinal()] >= caps[s.ordinal()] * godAnimalCapMul) {
            return GodResult.LIMIT;
        }
        animals.add(new Animal(s, ix + 0.5, iy + 0.5, 8 + rng.nextDouble() * 6, rng));
        counts[s.ordinal()]++;
        return GodResult.OK;
    }

    public GodResult godSpawnTree(int x, int y) {
        if (!world.inBounds(x, y) || !world.isWalkable(x, y) || world.soilAt(x, y) <= 0) {
            return GodResult.BLOCKED;
        }
        if (treeAt[x][y]) {
            return GodResult.BLOCKED;   // kafel zajety przez inne drzewo
        }
        trees.add(new Tree(x, y, 0.5 + rng.nextDouble() * 0.5, rng.nextLong(), world.soilAt(x, y)));
        treeAt[x][y] = true;
        return GodResult.OK;
    }

    public GodResult godSpawnFlora(Flora.Type type, double wx, double wy) {
        int ix = (int) Math.floor(wx), iy = (int) Math.floor(wy);
        if (!world.inBounds(ix, iy) || !world.isWalkable(ix, iy) || world.soilAt(ix, iy) <= 0) {
            return GodResult.BLOCKED;
        }
        flora.add(new Flora(ix + rng.nextDouble(), iy + rng.nextDouble(), type, rng.nextLong(), 30 + rng.nextDouble() * 40));
        return GodResult.OK;
    }

    public GodResult godSpawnNode(ResourceNode.Type type, int x, int y) {
        if (!world.inBounds(x, y) || !world.isWalkable(x, y)) {
            return GodResult.BLOCKED;
        }
        nodes.add(new ResourceNode(type, x, y, rng.nextLong(), 5 + rng.nextInt(8)));
        return GodResult.OK;
    }

    public void godClear(double wx, double wy, int radius) {
        double r2 = radius * radius;
        for (Animal a : animals) {
            if (near2(a.x, a.y, wx, wy, r2)) {
                a.dead = true;
            }
        }
        for (Flora f : flora) {
            if (near2(f.x, f.y, wx, wy, r2)) {
                f.dead = true;
            }
        }
        for (Crop c : crops) {
            if (near2(c.x + 0.5, c.y + 0.5, wx, wy, r2)) {
                c.dead = true;
            }
        }
        for (Tree t : trees) {
            if (near2(t.x + 0.5, t.y + 0.5, wx, wy, r2)) {
                t.dead = true;
                treeAt[t.x][t.y] = false;
            }
        }
        for (ResourceNode n : nodes) {
            if (near2(n.x + 0.5, n.y + 0.5, wx, wy, r2)) {
                n.depleted = true;
            }
        }
        flora.removeIf(f -> f.dead);
        trees.removeIf(t -> t.dead);
        crops.removeIf(c -> c.dead);
        nodes.removeIf(n -> n.depleted);
    }

    private static boolean near2(double ax, double ay, double bx, double by, double r2) {
        double dx = ax - bx, dy = ay - by;
        return dx * dx + dy * dy <= r2;
    }

    /**
     * Pedzel terenu w promieniu. Na nieprzechodnich kaflach (woda/gory) usuwa
     * to, co nie moze tam stac.
     */
    public void godPaintTerrain(int cx, int cy, int radius, Biome b) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int x = cx + dx, y = cy + dy;
                if (!world.inBounds(x, y)) {
                    continue;
                }
                world.setBiome(x, y, b);
                if (!world.isWalkable(x, y)) {
                    final int fx = x, fy = y;
                    razeBuildingsAt(x, y);   // woda/gory: budowle nie moga tam stac
                    if (treeAt[x][y]) {
                        treeAt[x][y] = false;
                    }
                    trees.removeIf(t -> t.x == fx && t.y == fy);
                    flora.removeIf(f -> (int) Math.floor(f.x) == fx && (int) Math.floor(f.y) == fy);
                    crops.removeIf(c -> c.x == fx && c.y == fy);
                }
            }
        }
    }

    /**
     * Zwyciezca: osada >=50 ludzi, z Pomnikiem i zywym sojusznikiem. Ustawia
     * latch. null = brak.
     */
    public Tribe checkVictory() {
        if (elapsed % 5 < 1.1) {
            for (Tribe t : tribes) {
                int p = tribePopulation(t.id);
                if (p < 10) {
                    continue;
                }
                boolean ally = false;
                for (Tribe o : tribes) {
                    if (o != t && tribePopulation(o.id) > 0 && areAllied(t.id, o.id)) {
                        ally = true;
                        break;
                    }
                }
//                System.out.println("WIN? " + (t.name != null ? t.name : "#" + t.id)
//                        + " pop=" + p + "/" + victoryPop
//                        + " monument=" + (t.monument != null)
//                        + " ally=" + ally
//                        + " victoryAchieved=" + victoryAchieved
//                        + " surviveDays=" + surviveDays);
            }
        }
        if (surviveDays > 0 && elapsed / dayLength >= surviveDays) {
            Tribe champ = null;                            // zwyciezca = NAJLUDNIEJSZA zywa osada
            int champPop = 0;
            for (Tribe t : tribes) {
                if (t.granary == null) {
                    continue;
                }
                int tp = tribePopulation(t.id);
                if (tp > champPop) {
                    champPop = tp;
                    champ = t;
                }
            }
            if (champ != null) {
                markVictory(champ);
                return champ;
            }
        }
        for (Tribe t : tribes) {
            if (t.granary == null || t.monument == null) {
                continue;
            }
            if (tribePopulation(t.id) < victoryPop) {
                continue;
            }
            for (Tribe o : tribes) {
                if (o == t) {
                    continue;
                }
                if (tribePopulation(o.id) > 0 && areAllied(t.id, o.id)) {
                    markVictory(t);
                    return t;
                }
            }
        }
        return null;
    }

    /**
     * Zdarzenie kroniki: klucz i18n + argumenty (UI formatuje w biezacym
     * jezyku).
     */
    public static final class GameEvent implements Serializable {

        private static final long serialVersionUID = 1L;
        public final String key;
        public final int a, b;
        public final double t;   // czas swiata (elapsed) w chwili zdarzenia

        public GameEvent(String key, int a, int b, double t) {
            this.key = key;
            this.a = a;
            this.b = b;
            this.t = t;
        }
    }

    public final List<GameEvent> events = new ArrayList<>();
    private static final int EVENTS_MAX = 30;
    private final java.util.Set<Integer> reportedExtinct = new java.util.HashSet<>();
    private double extinctTimer = 5.0;

    public void addEvent(String key, int a, int b) {
        switch (key) {
            case "event.war", "event.winter_war", "event.conquest" ->
                statWars++;
            case "event.ally" ->
                statAlliances++;
            case "event.aid" ->
                statAid++;
            case "event.leader.new" ->
                statLeaders++;
            case "event.surrender" ->
                statSurrenders++;
            case "event.raid" ->
                statRaids++;
            case "event.bandit" ->
                statBanditRaids++;
            case "event.monument" ->
                statMonuments++;
            case "event.research.done" ->
                statTechs++;
            case "event.colony" ->
                statColonies++;
            case "event.migrate", "event.refugees" ->
                statMigrations++;
            case "event.wildfire", "event.coldsnap", "event.wither", "event.tornado.hit", "event.rot", "event.pests" ->
                statDisasters++;
            case "event.fire", "event.quake", "event.bless", "event.plague", "event.meteor", "event.tornado" ->
                statGodPowers++;
            default -> {
            }
        }
        events.add(new GameEvent(key, a, b, elapsed));
        if (events.size() > EVENTS_MAX) {
            events.remove(0);
        }
    }

    /**
     * PRESJA MIGRACYJNA: brak drewna, glod, martwa gleba i wrogowie pchaja
     * osade do wedrowki. Dobrostan rozladowuje presje - osada nie wedruje z
     * powodu chwilowego dolka.
     */
    private void updateMigration(double dt) {
        migrateTimer -= dt;
        if (migrateTimer > 0) {
            return;
        }
        migrateTimer = MIGRATE_CHECK;
        for (Tribe t : tribes) {
            if (tribePopulation(t.id) == 0) {
                continue;
            }
            if (t.granary == null) {          // spichlerz zniszczony: ocaleni szukaja nowego domu
                t.migrationPressure = MIGRATE_THRESHOLD;
                t.migrateCooldown = 0;
            }
            t.migrateCooldown = Math.max(0, t.migrateCooldown - MIGRATE_CHECK);

            double add = 0;
            // WEDROWKA TO OSTATECZNOSC: sam brak drewna nie wyrzuca ludzi z domow -
            // musi doskwierac GLOD, bo tylko on realnie zagraza przetrwaniu osady
            boolean starving = t.stock(Resource.FOOD) < 6;
            if (nearestTree(t.homeX, t.homeY, 60) == null && t.stock(Resource.WOOD) < 5 && starving) {
                add += 0.2;
            }
            if (t.stock(Resource.FOOD) < 2) {
                add += 0.1;                  // chroniczny glod
            }
            if (homeSoilAvg(t) < 0.15) {
                add += 0.5;                       // pustynia/zniszczona gleba
            }
            if (t.threatened) {
                add += 0.6;                                // wrogi sasiad
            }
            if (add > 0) {
                t.migrationPressure += add;
            } else {
                t.migrationPressure = Math.max(0, t.migrationPressure - 22.0);  // jeden spokojny dzien kasuje krzywdy
            }

            // PO (wersja finalna)
            boolean desperate = t.granary == null || t.stock(Resource.FOOD) < 3;
            if (desperate && t.migrationPressure >= MIGRATE_THRESHOLD + roots(t)
                    && t.migrateCooldown <= 0) {
                migrateTribe(t);
            }
        }
    }

    /**
     * Srednia jakosc gleby wokol centrum osady (probki co 3 kafle w kwadracie
     * 13x13).
     */
    private double homeSoilAvg(Tribe t) {
        int hx = (int) Math.round(t.homeX), hy = (int) Math.round(t.homeY);
        double sum = 0;
        int n = 0;
        for (int dx = -6; dx <= 6; dx += 3) {
            for (int dy = -6; dy <= 6; dy += 3) {
                int x = hx + dx, y = hy + dy;
                if (!world.inBounds(x, y)) {
                    continue;
                }
                sum += world.soilAt(x, y);
                n++;
            }
        }
        return n == 0 ? 0 : sum / n;
    }

    /**
     * Najlepsze z ~25 losowych kandydatur: zyzna gleba + drzewa + woda w
     * poblizu.
     */
    private int[] migrationSpot(Tribe t) {
        int bestX = -1, bestY = -1;
        double bestScore = -1;
        int found = 0;
        for (int tries = 0; tries < 1500 && found < 25; tries++) {
            int x = rng.nextInt(world.getWidth()), y = rng.nextInt(world.getHeight());
            if (!world.isWalkable(x, y) || world.soilAt(x, y) <= 0.3) {
                continue;
            }
            double dOld = Math.hypot(x - t.homeX, y - t.homeY);
            if (dOld < MIGRATE_MIN_DIST || dOld > MIGRATE_MAX_DIST) {
                continue;
            }
            boolean tooClose = false;
            for (Tribe o : tribes) {
                if (o == t || o.granary == null || tribePopulation(o.id) == 0) {
                    continue;   // duchy nie blokuja miejsca pod nowa osade
                }
                if (Math.hypot(x - o.homeX, y - o.homeY) < 30) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            found++;
            double score = 0;
            for (int dx = -4; dx <= 4; dx += 2) {           // zyznosc okolicy
                for (int dy = -4; dy <= 4; dy += 2) {
                    if (world.inBounds(x + dx, y + dy)) {
                        score += world.soilAt(x + dx, y + dy);
                    }
                }
            }
            score += 2.0 * Math.min(10, treesNear(x, y, 12));    // drewno na miejscu
            if (nearestWater(x, y, 15) != null) {
                score += 6;      // woda w zasiegu
            }
            if (score > bestScore) {
                bestScore = score;
                bestX = x;
                bestY = y;
            }
        }
        return bestX < 0 ? null : new int[]{bestX, bestY};
    }

    public int treesNear(double x, double y, double r) {
        int n = 0;
        double r2 = r * r;
        for (Tree t : trees) {
            if (t.dead) {
                continue;
            }
            double dx = (t.x + 0.5) - x, dy = (t.y + 0.5) - y;
            if (dx * dx + dy * dy < r2) {
                n++;
            }
        }
        return n;
    }

    /**
     * Przenosiny: nowy spichlerz w lepszym miejscu, stare budowle zostaja jako
     * ruiny. POMNIK ZOSTAJE - wedrowka to strategiczna strata (warunek
     * zwyciestwa od nowa).
     */
    private void migrateTribe(Tribe t) {
        int[] spot = migrationSpot(t);
        if (spot == null) {
            t.migrationPressure = MIGRATE_THRESHOLD * 0.5;   // nie ma dokad - sprobuje pozniej
            return;
        }
        // stare referencje precz (budynki fizycznie zostaja na liscie = opuszczone ruiny)
        t.bonfire = null;
        t.pen = null;
        t.healer = null;
        t.well = null;
        t.mill = null;
        t.bakery = null;
        t.forge = null;
        t.shrine = null;
        t.library = null;
        t.monument = null;
        t.workshop = null;
        t.market = null;
        t.townhall = null;   // POMINIETE: plemie "mialo" ratusz w starych ruinach
        t.tavern = null;     // i nie zlecalo budowy nowego
        t.fortLevel = 0;
        t.freeHuts.clear();   // chaty w starym miejscu to ruiny - nie przydzielaj ich nowym mieszkanco
        t.livestock = t.livestock / 2;   // stado gnane w drodze - polowa sie rozprasza
        t.penYield = 0;

        Building granary = new Building(Building.Type.GRANARY, spot[0], spot[1], rng.nextLong());
        granary.progress = 1.0;
        buildings.add(granary);
        t.granary = granary;                 // stary spichlerz zostaje ruina
        t.homeX = spot[0] + 0.5;
        t.homeY = spot[1] + 0.5;
        t.migrationPressure = 0;                    // po przeprowadzce rachunek krzywd od zera
        t.migrateCooldown = MIGRATE_COOLDOWN * 3;   // nowa osada ma czas stanac na nogi
        t.warbandOut = false;
        t.mustering = false;
        addEvent("event.migrate", t.id, -1);
    }

    /**
     * Mnoznik wegetacji od pogody: deszcz karmi, susza wypala, zamiec zamraza.
     */
    public double weatherVegMul() {
        return switch (weather) {
            case RAIN ->
                1.5;
            case DROUGHT ->
                0.35;
            case BLIZZARD ->
                0.1;
            default ->
                1.0;
        };
    }

    /**
     * Mnoznik chlodu od pogody (zamiec tnie mrozem takze poza zima).
     */
    public double weatherColdMul() {
        return switch (weather) {
            case BLIZZARD ->
                1.6;
            case RAIN ->
                1.1;
            default ->
                1.0;
        };
    }

    /**
     * Naturalna zmiana pogody; susza tylko w cieple, zamiec tylko w chlodzie.
     */
    private void updateWeather(double dt) {
        weatherTimer -= dt;
        if (weatherTimer > 0) {
            return;
        }
        double r = rng.nextDouble();
        Weather next;
        if (r < 0.55) {
            next = Weather.CLEAR;
        } else if (r < 0.78) {
            next = Weather.RAIN;
        } else if (r < 0.90) {
            next = seasonalWarmth() > 0.5 ? Weather.DROUGHT : Weather.CLEAR;
        } else {
            next = seasonalWarmth() < 0.35 ? Weather.BLIZZARD : Weather.RAIN;
        }
        if (droughtBias > 0 && seasonalWarmth() > 0.45 && rng.nextDouble() < droughtBias) {
            next = Weather.DROUGHT;   // swiat spieczony: susza wraca raz za razem
        }
        applyWeather(next);
    }

    /**
     * Reka Boga: wymuszenie pogody z panelu.
     */
    public void godSetWeather(Weather w) {
        applyWeather(w);
    }

    private void applyWeather(Weather next) {
        // 1. Wczesne wyjście (early return) na samej górze
        if (next == weather) {
            return;
        }

        // 2. Obliczanie timera dopiero, gdy wiemy, że pogoda faktycznie się zmieni
        // (Oszczędzamy niepotrzebne wywołania generatora RNG)
        weatherTimer = next == Weather.CLEAR
                ? 50 + rng.nextDouble() * 40
                : 25 + rng.nextDouble() * 30;

        weather = next;

        // 3. Połączona logika w jednym switchu
        switch (next) {
            case RAIN -> {
                addEvent("event.rain", -1, -1);
                for (Tribe t : tribes) {
                    answerPrayers(t.homeX, t.homeY, Prayer.Kind.RAIN, 1); // deszcz spadł na całą mapę
                }
            }
            case DROUGHT ->
                addEvent("event.drought", -1, -1);
            case BLIZZARD ->
                addEvent("event.blizzard", -1, -1);
            case CLEAR ->
                addEvent("event.clear", -1, -1);
        }
    }

    /**
     * Przegrana: wszyscy ludzie wymarli (po 15 s karencji od startu swiata).
     * Latch.
     */
    public boolean checkDefeat() {
        if (victoryAchieved || defeatAchieved) {
            return defeatAchieved;
        }
        if (elapsed < 15) {
            return false;
        }

        // Szybka ścieżka: brak żywych plemion z granary i populacją = natychmiastowa przegrana
        boolean hasLivingTribe = false;
        for (Tribe t : tribes) {
            if (tribePopulation(t.id) > 0) {   // bezdomni ocaleni to jeszcze nie koniec swiata
                hasLivingTribe = true;
                break;
            }
        }
        if (!hasLivingTribe) {
            defeatAchieved = true;
            addEvent("event.defeat", -1, -1);
            return true;
        }

        // Limit czasu na zwycięstwo
        if (dayLimit > 0) {
            int day = (int) (elapsed / dayLength) + 1;
            if (day > dayLimit) {
                defeatAchieved = true;
                addEvent("event.defeat", -1, -1);
                return true;
            }
        }

        // Zywi ludzie ogolem: suma cache populacji plemion (zliczone w recount, bez skanu)
        int livingNpcs = 0;
        for (int i = 0; i < tribePopCache.length; i++) {
            livingNpcs += tribePopCache[i];
        }
        if (livingNpcs == 0 && npcPending.isEmpty()) {
            defeatAchieved = true;
            addEvent("event.defeat", -1, -1);
            return true;
        }

        return false;
    }

    /**
     * Rozpad ruin: budynek dluzej niz RUIN_LIFETIME poza zasiegiem zywej osady
     * znika z mapy.
     */
    private void updateRuins(double dt) {
        ruinTimer -= dt;
        if (ruinTimer > 0) {
            return;
        }
        ruinTimer = 7.0;
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            boolean nearAlive = false;
            for (Tribe t : tribes) {
                if (t.granary == null || tribePopulation(t.id) == 0) {
                    continue;
                }
                if (Math.hypot(b.x + 0.5 - t.homeX, b.y + 0.5 - t.homeY) < 40) {
                    nearAlive = true;
                    break;
                }
            }
            if (nearAlive) {
                b.abandonedAt = -1;                      // osada wrocila/zyje - zegar rozpadu stop
            } else if (b.progress < 1.0 && b.abandonedAt < 0 && elapsed < 30) {
                continue;                                // swiezy start: nie licz placow za ruiny
            } else if (b.abandonedAt < 0) {
                b.abandonedAt = elapsed;                 // start zegara rozpadu
            } else if (elapsed - b.abandonedAt > RUIN_LIFETIME) {
                buildings.remove(i);                     // rumowisko wchloniete przez ziemie
                clearBuildingRefs(b);                    // ZEROWANIE SLOTOW: bez tego t.granary
            }
        }
    }

    /**
     * Deterministyczne imie osady: to samo ziarno + id = to samo imie (takze po
     * F9).
     */
    private String genName(int id) {
        java.util.Random r = new java.util.Random(seed * 31L + id * 7919L);
        String n = NAME_A[r.nextInt(NAME_A.length)] + NAME_B[r.nextInt(NAME_B.length)];
        if (r.nextDouble() < 0.35) {
            n += NAME_B[r.nextInt(NAME_B.length)];   // czasem trojsylabowe: Kadunmor, Velinia
        }
        return n;
    }

    /**
     * Jedno miejsce nadawania imion - lapie tez kolonie i osady ze starych
     * zapisow.
     */
    private void ensureNames() {
        for (Tribe t : tribes) {
            if (t.name == null) {
                t.name = genName(t.id);
            }
        }
    }

    /**
     * Pedzel Pozar: niszczy drzewa i uprawy w promieniu, spala czesc zapasu
     * jedzenia osad. Zwraca liczbe trafionych obiektow. Kronika dostaje wpis
     * dla kazdej dotknietej osady.
     */
    public int godFire(int cx, int cy, int r) {
        unlock(Achievement.FIRE_POWER);
        int hit = 0;
        double r2 = (double) r * r;
        for (Tree t : trees) {
            if (t.dead) {
                continue;
            }
            double dx = t.x + 0.5 - cx, dy = t.y + 0.5 - cy;   // srodek kafla, jak reszta pedzli
            if (dx * dx + dy * dy <= r2) {
                t.dead = true;
                hit++;
            }
        }
        for (Crop c : crops) {
            if (c.dead) {
                continue;
            }
            double dx = c.x + 0.5 - cx, dy = c.y + 0.5 - cy;
            if (dx * dx + dy * dy <= r2) {
                c.dead = true;
                hit++;
            }
        }
        // ZABUDOWA W OGNIU: drewno plonie (przy niskim postepie budowla przestaje istniec),
        // kamien tylko okopca sie; MASONRY chroni. Uszkodzone odbuduja NPC (zlecenie naprawy).
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            double bx = b.x + 0.5, by = b.y + 0.5;
            double dbx = bx - cx, dby = by - cy;
            if (dbx * dbx + dby * dby > r2) {
                continue;
            }
            double dmg = (isWooden(b.type) ? 0.55 : 0.18) / masonryAt(bx, by);
            b.progress -= dmg;
            hit++;
            if (b.progress <= 0.15) {
                buildings.remove(i);           // zgliszcza: budowla znika razem z referencjami
                clearBuildingRefs(b);
            }
        }

        for (Tribe tr : tribes) {
            if (tr.granary == null || tribePopulation(tr.id) == 0) {
                continue;
            }
            double dx = tr.homeX - cx, dy = tr.homeY - cy;
            if (dx * dx + dy * dy <= r2) {
                int burn = Math.max(2, tr.stock(Resource.FOOD) / 2);   // polowa zapasu w plomieniach
                tr.take(Resource.FOOD, burn);
                tr.morale = Math.max(0, tr.morale - 0.15);
                addEvent("event.fire", tr.id, -1);
                hit++;
            }
        }
        // ISKRY NA OBRZEZU: drzewa tuz poza kregiem zajmuja sie ogniem i niosa pozar dalej
        int rr = r + 3;
        for (int dx = -rr; dx <= rr; dx++) {
            for (int dy = -rr; dy <= rr; dy++) {
                int x = cx + dx, y = cy + dy;
                double dd = Math.hypot(dx, dy);
                if (dd <= r || dd > rr || !world.inBounds(x, y) || !treeAt[x][y]) {
                    continue;
                }
                if (rng.nextDouble() < 0.35 && burning.size() < 140) {
                    burning.add(new float[]{x, y, (float) BURN_TIME});
                }
            }
        }
        if (world.inBounds(cx, cy) && treeAt[cx][cy] && burning.size() < 140) {
            burning.add(new float[]{cx, cy, (float) BURN_TIME});   // piorun zaprosza ogien
        }
        markDivine(cx, cy, false, Math.min(1.0, r / 8.0), "event.fire");
        answerPrayers(cx, cy, Prayer.Kind.WARMTH, r + 20);
        return hit;
    }

    /**
     * Pedzel Trzesienie: budynki w promieniu obrywaja (place budowy w ruine,
     * gotowe traca postep), osady traca morale. Zwraca liczbe wstrzasnietych
     * obiektow; kronika = wpis per osada.
     */
    public int godQuake(int cx, int cy, int r) {
        unlock(Achievement.QUAKE_USED);
        int hit = 0;
        double r2 = (double) r * r;
        for (Building b : buildings) {                   // <- dopasuj nazwe kolekcji budynkow
            double dx = b.x + 0.5 - cx, dy = b.y + 0.5 - cy;
            if (dx * dx + dy * dy > r2) {
                continue;
            }
            if (b.progress < 1.0) {
                b.progress = 0;                          // plac budowy rozsypany
            } else {
                double resist = 1.0;                     // MASONRY: kamienne mury znosza wstrzasy
                for (Tribe tr : tribes) {
                    if (tr.granary != null
                            && Math.hypot(b.x + 0.5 - tr.homeX, b.y + 0.5 - tr.homeY) < 40) {
                        resist = tr.buildingHpBonus();
                        break;
                    }
                }
                b.progress = Math.max(0.35, b.progress - 0.4 / resist);   // gotowy budynek nadwerezony
            }
            hit++;
        }
        for (Tribe tr : tribes) {
            if (tr.granary == null || tribePopulation(tr.id) == 0) {
                continue;
            }
            double dx = tr.homeX - cx, dy = tr.homeY - cy;
            if (dx * dx + dy * dy <= r2) {
                tr.morale = Math.max(0, tr.morale - 0.2);
                addEvent("event.quake", tr.id, -1);
                hit++;
            }
        }
        markDivine(cx, cy, false, Math.min(1.0, r / 8.0), "event.quake");
        return hit;
    }

    /**
     * Pedzel Blogoslawienstwo: osady w promieniu dostaja zastrzyk jedzenia i
     * skok morale. Zwraca liczbe obdarowanych osad; kronika = wpis per osada.
     */
    public int godBless(int cx, int cy, int r) {
        int hit = 0;
        double r2 = (double) r * r;
        for (Tribe tr : tribes) {
            if (tr.granary == null || tribePopulation(tr.id) == 0) {
                continue;
            }
            double dx = tr.homeX - cx, dy = tr.homeY - cy;
            if (dx * dx + dy * dy <= r2) {
                tr.deposit(Resource.FOOD, 15);                       // dar zywnosci
                tr.morale = Math.min(1.0, tr.morale + 0.3);          // otucha
                addEvent("event.bless", tr.id, -1);
                hit++;
            }
        }
        markDivine(cx, cy, true, 0.8, "event.bless");
        answerPrayers(cx, cy, Prayer.Kind.FOOD, r + 40);
        answerPrayers(cx, cy, Prayer.Kind.HEAL, r + 40);
        answerPrayers(cx, cy, Prayer.Kind.PROTECT, r + 40);
        return hit;
    }

    /**
     * Pedzel Plaga: zaraza opada na mieszkancow w promieniu, wymuszajac
     * korzystanie z ziol i chaty zielarki. Zwraca liczbe zarazonych.
     */
    public int godPlague(int cx, int cy, int r) {
        int hit = 0;
        double r2 = (double) r * r;
        for (pl.aevum.npc.Npc n : npcs) {
            if (n.dead) {
                continue;
            }
            double dx = n.x - cx, dy = n.y - cy;
            if (dx * dx + dy * dy <= r2 && !n.sick) {
                n.sick = true;
                hit++;
            }
        }
        if (hit > 0) {
            addEvent("event.plague", -1, -1);
        }
        markDivine(cx, cy, false, 0.9, "event.plague");
        return hit;
    }

    // ===== TECHNOLOGIE =====
    private void updateResearch(Tribe t, double dt) {
        if (t.currentResearch == null) {
            Tech next = Tech.nextAfter(highestTech(t));
            if (next != null && tribePopulation(t.id) >= next.popReq && next.canResearch(tribePopulation(t.id))) {
                t.currentResearch = next;
                t.researchProgress = 0;
                addEvent("event.research.start", t.id, -1);
            }
            return;
        }

        Tech target = t.currentResearch;
        int pop = tribePopulation(t.id);

        float speedMul = t.researchSpeedBonus();
        // WIEDZA NAPEDZA NAUKE: mędrcy, wyprawy, biblioteka i swiatynia realnie skracaja badania
        // (dotad liczyla sie wylacznie liczba ludzi - knowledge bylo martwym licznikiem)
        // zarliwa osada szuka odpowiedzi w niebie, nie w ksiegach - nauka zwalnia
        double know = (0.6 + 1.4 * t.knowledge) * (1.0 - 0.35 * t.zeal);
        int baseGain = Math.max(1, (int) (pop / 8.0 * know));
        int gain = (int) (baseGain * speedMul);

        if (t.stock(Resource.GOLD) >= 1 && t.stock(Resource.STONE) >= 2) {
            t.take(Resource.GOLD, 1);
            t.take(Resource.STONE, 2);
            gain += (int) (12 * speedMul);
            t.researchBoosted = true;
        } else {
            t.researchBoosted = false;
        }

        if (t.hasTech(Tech.POTTERY) && t.stock(Resource.FOOD) > 20) {
            gain += 2;
        }

        t.researchProgress += gain;
        if (t.researchProgress >= target.cost) {
            t.researchedTechs.add(target);
            addEvent("event.research.done", t.id, -1);
            t.currentResearch = null;
            t.researchProgress = 0;
            t.morale = Math.min(1.0, t.morale + 0.05);
            t.knowledge = Math.min(1.0, t.knowledge + 0.08);

            // Specjalny bonus za ukończenie ostatniej technologii w drzewie (ENGINEERING)
            if (target == Tech.ENGINEERING) {
                t.fortLevel = Math.min(5, t.fortLevel + 1);
                t.morale = Math.min(1.0, t.morale + 0.15);
                addEvent("event.engineering_complete", t.id, -1);
            }
        }
    }

    /**
     * Najwyższa zbadana technologia w osadzie (wg kolejności enuma).
     */
    private Tech highestTech(Tribe t) {
        Tech best = null;
        for (Tech tech : t.researchedTechs) {
            if (best == null || tech.ordinal() > best.ordinal()) {
                best = tech;
            }
        }
        return best;
    }

    // ===== DYPLOMACJA =====
    // (bezargumentowe updateDiplomacy() + countSharedAllies/countAlliances usuniete:
    //  martwy, nigdy nie wolany system Diplomacy per plemie; zywa dyplomacja dziala
    //  na macierzy relations w updateDiplomacy(double dt). Pola Tribe.diplomacy i
    //  allianceCount ZOSTAJA - sa serializowane, usuniecie zlamaloby stare zapisy.)
    // ===== OSIĄGNIĘCIA =====
    private void checkAchievements() {
        if (tribes.isEmpty()) {
            return;
        }

        // Pierwsza osada
        if (!unlockedAchievements.contains(Achievement.FIRST_TRIBE) && !tribes.isEmpty()) {
            unlock(Achievement.FIRST_TRIBE);
        }

        // Populacja 20
        if (!unlockedAchievements.contains(Achievement.POP_20)) {
            for (Tribe t : tribes) {
                if (tribePopulation(t.id) >= 20) {
                    unlock(Achievement.POP_20);
                    break;
                }
            }
        }

        // Populacja 50
        if (!unlockedAchievements.contains(Achievement.POP_50)) {
            for (Tribe t : tribes) {
                if (tribePopulation(t.id) >= 50) {
                    unlock(Achievement.POP_50);
                    break;
                }
            }
        }

        // Wszystkie technologie (drzewo technologii ukończone)
        if (!unlockedAchievements.contains(Achievement.ALL_TECH)) {
            for (Tribe t : tribes) {
                if (t.hasTech(Tech.ENGINEERING)) {
                    unlock(Achievement.ALL_TECH);
                    break;
                }
            }
        }

        // Trzy osady jednocześnie
        if (!unlockedAchievements.contains(Achievement.THREE_TRIBES)) {
            long alive = tribes.stream().filter(t -> tribePopulation(t.id) > 0).count();
            if (alive >= 3) {
                unlock(Achievement.THREE_TRIBES);
            }
        }

        // Sojusz zawarty
        // Sojusz zawarty (zrodlo prawdy: macierz relations, nie allianceCount z martwego systemu)
        if (!unlockedAchievements.contains(Achievement.ALLIANCE_MADE)) {
            outer:
            for (int i = 0; i < tribes.size(); i++) {
                for (int j = i + 1; j < tribes.size(); j++) {
                    Tribe a = tribes.get(i), b = tribes.get(j);
                    if (tribePopulation(a.id) > 0 && tribePopulation(b.id) > 0
                            && areAllied(a.id, b.id)) {
                        unlock(Achievement.ALLIANCE_MADE);
                        break outer;
                    }
                }
            }
        }

        // Przetrwanie zimy (sprawdzane przy zmianie pory roku — wywoływane z AevumApp)
    }

    /**
     * Oznacz osiągnięcie jako odblokowane i zwróć true jeśli było nowe.
     */
    public boolean unlock(Achievement a) {
        if (unlockedAchievements.add(a)) {
            addEvent("event.achievement", -1, a.ordinal());
            java.util.prefs.Preferences.userRoot().node("aevum")
                    .putBoolean("ach." + a.name(), true);   // meta-progresja: przezywa miedzy swiatami
            boolean opensScenario = false;
            for (Scenario sc : Scenario.ALL) {
                if (sc.unlockReq == a) {
                    opensScenario = true;
                    break;
                }
            }
            pendingUnlockStinger = opensScenario ? "scenario_unlock" : "achievement";
            return true;
        }
        return false;
    }

    public boolean isUnlocked(Achievement a) {
        return unlockedAchievements.contains(a);
    }

    // ===== Relacje międzyosadnicze (handel i wojna) =====
    private double interTribeTimer = 0;
    private static final double INTER_TRIBE_INTERVAL = 5.0; // co ile SEKUND swiata (niezalezne od FPS)

    /**
     * Zamienia relacje dyplomatyczne w twarde mechaniki: handel generuje
     * jedzenie, wojna je odbiera.
     */
    private void processInterTribeRelations(double dt) {
        interTribeTimer += dt;
        if (interTribeTimer < INTER_TRIBE_INTERVAL) {
            return;
        }
        interTribeTimer = 0;

        for (int i = 0; i < tribes.size(); i++) {
            Tribe a = tribes.get(i);
            if (a.granary == null || tribePopulation(a.id) == 0) {
                continue;
            }

            for (int j = i + 1; j < tribes.size(); j++) {
                Tribe b = tribes.get(j);
                if (a.diplomacy.isAllied(b.id) && a.canTrade() && b.canTrade()) {
                    // Handel: sojusz + technologia TRADE u obu = bonus jedzenia
                    a.deposit(Resource.FOOD, (int) (5 * a.cropBonus()));
                    b.deposit(Resource.FOOD, (int) (5 * b.cropBonus()));
                    addEvent("event.trade_route", a.id, b.id);
                } else if (a.diplomacy.isAtWar(b.id)) {
                    // Wojna: rabowanie zapasów (strona słabsza populacyjnie traci zapasy)
                    Tribe victim = tribePopulation(a.id) < tribePopulation(b.id) ? a : b;
                    if (victim.take(Resource.FOOD, 10)) {
                        addEvent("event.raid.resources", victim.id, -1);
                    }
                }
            }
            // Rynek generuje złoto z nadwyżki surowców (symulacja wymiany z wędrownymi kupcami)
            if (a.market != null) {
                if (a.stock(Resource.WOOD) > 20 || a.stock(Resource.STONE) > 15) {
                    a.deposit(Resource.GOLD, 1);
                }
            }
        }
    }

    /**
     * Modyfikator ilości zebranych plonów. Wywołaj w miejscu, gdzie Farmer
     * dodaje jedzenie do spichlerza osady.
     */
    public int applyCropTechBonus(Tribe t, int baseAmount) {
        return (int) (baseAmount * t.cropBonus());
    }

    /**
     * Modyfikator szansy na wyleczenie z choroby (HERBALISM daje +10%). Wywołaj
     * w miejscu, gdzie sprawdzasz czy chory NPC wraca do zdrowia.
     */
    public boolean applyHerbalismHealCheck(Tribe t, double baseChance) {
        return rng.nextDouble() < (baseChance * t.healthBonus());
    }

    /**
     * Rada Starszyzyny: Jeśli osada ma Ratusz i co najmniej 3 starców (wiek >
     * 80% lifespan), otrzymuje pasywny bonus do wiedzy i spowolnione spadki
     * morale. Mechanika zachęca do dbania o przetrwanie mieszkańców.
     */
    public void applyElderCouncilBuff() {
        for (Tribe t : tribes) {
            if (t.granary == null || t.townhall == null || tribePopulation(t.id) == 0) {
                continue;
            }

            int elderCount = (t.id >= 0 && t.id < elderCache.length) ? elderCache[t.id] : 0;

            if (elderCount >= 3) {
                // Maksymalny bonus przy 5+ starszych
                float councilPower = Math.min(1.0f, elderCount / 5.0f);

                // Powolny przyrost wiedzy (mądrość starców)
                t.knowledge = Math.min(1.0, t.knowledge + 0.002 * councilPower);

                // Starsi podtrzymują morale plemienia (łatwiej zniwelować spadki)
                if (t.morale < 0.8) {
                    t.morale = Math.min(0.8, t.morale + 0.005 * councilPower);
                }
            }
        }
    }

    /**
     * Łupiestwo ruin: gdy plemię upadnie, wrogowie w promieniu 50 kafli
     * automatycznie zabierają surowce ze spichlerza ofiary. Generuje事件
     * "event.raid" do kroniki.
     */
    private void plunderRuins(Tribe deadTribe) {
        for (Tribe raider : tribes) {
            if (raider == deadTribe || raider.granary == null || tribePopulation(raider.id) == 0) {
                continue;
            }
            if (!areHostile(deadTribe.id, raider.id)) {
                continue; // Tylko wrogowie łupią
            }
            double dist = Math.hypot(raider.homeX - deadTribe.homeX, raider.homeY - deadTribe.homeY);
            if (dist < 50.0) { // Zasięg rabunku
                int woodStolen = Math.min(deadTribe.stock(Resource.WOOD), 12);
                int stoneStolen = Math.min(deadTribe.stock(Resource.STONE), 12);
                int goldStolen = Math.min(deadTribe.stock(Resource.GOLD), 5);

                if (woodStolen > 0 || stoneStolen > 0 || goldStolen > 0) {
                    if (woodStolen > 0) {
                        deadTribe.take(Resource.WOOD, woodStolen);
                        raider.deposit(Resource.WOOD, woodStolen);
                    }
                    if (stoneStolen > 0) {
                        deadTribe.take(Resource.STONE, stoneStolen);
                        raider.deposit(Resource.STONE, stoneStolen);
                    }
                    if (goldStolen > 0) {
                        deadTribe.take(Resource.GOLD, goldStolen);
                        raider.deposit(Resource.GOLD, goldStolen);
                    }

                    raider.morale = Math.min(1.0, raider.morale + 0.1); // Chwała z łupiestwa
                    addEvent("event.raid", raider.id, deadTribe.id);
                }
                break; // Tylko najszybszy/mocniejszy wróg łupi ruiny
            }
        }
    }

    /**
     * Wymiana Kulturalna: Jeśli sojusznicy posiadają oba Rynek i Bibliotekę,
     * generują pasywny bonus do wiedzy i stabilizacji morale. Mechanizm
     * nagradza budowanie różnorodnych miast i dbanie o sojusze.
     */
    private void applyCulturalExchange(double dt) {
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            if (t.market == null || t.library == null) {
                continue;
            }

            for (Tribe ally : tribes) {
                if (ally == t || ally.granary == null || tribePopulation(ally.id) == 0) {
                    continue;
                }
                if (!areAllied(t.id, ally.id)) {
                    continue;
                }

                // Wymiana wymaga odpowiedniej infrastruktury po obu stronach
                if (ally.market != null && ally.library != null) {
                    // Obie strony mają infrastrukturę - wymiana handlowo-naukowa
                    t.knowledge = Math.min(1.0, t.knowledge + 0.001 * dt);
                    ally.knowledge = Math.min(1.0, ally.knowledge + 0.001 * dt);

                    // Wspólny handel podnosi zadowolenie obu plemion
                    t.morale = Math.min(1.0, t.morale + 0.002 * dt);
                    ally.morale = Math.min(1.0, ally.morale + 0.002 * dt);
                }
            }
        }
    }

    /**
     * Mechanizm Kwarantanny: Jeśli osada ma infrastrukturę medyczną (Studnia +
     * Zielarz) a odsetek chorych przekracza próg, wioska zostaje zamknięta.
     * Zatrzymuje rozprzestrzenianie się choroby o 90%, ale powoduje spadek
     * morale.
     */
    private void updateQuarantine(Tribe t, double dt) {
        int pop = tribePopulation(t.id);
        if (pop == 0) {
            t.quarantineActive = false;
            return;
        }

        int sickCount = (t.id >= 0 && t.id < sickCache.length) ? sickCache[t.id] : 0;
        float sickRatio = (float) sickCount / pop;

        // WYZWOLENIE KWARANTANNY: Infrastruktura + krytyczny próg zachorowania
        if (!t.quarantineActive && t.healer != null && t.well != null && sickRatio > 0.25f) {
            t.quarantineActive = true;
            addEvent("event.quarantine", t.id, -1); // Komunikat do kroniki
        }

        // ZAKOŃCZENIE KWARANTANNY: Odsetek chorych spadł poniżej bezpiecznego poziomu
        if (t.quarantineActive && sickRatio < 0.10f) {
            t.quarantineActive = false;
        }

        // EFEKTY KWARANTANNY
        if (t.quarantineActive) {
            // Podwójny spadek morale (strach, izolacja, brak pracy)
            t.morale = Math.max(0, t.morale - (MORALE_DECAY * 2.5 * dt));
        }
    }

    /**
     * Pędzel Meteor: Uderzenie z nieba. Niszczy życie w promieniu, spala lasy,
     * tworzy krater (zmienia biom na piasek/górę) i zostawia bogate złoża złota
     * dla najdzielniejszych osad.
     */
    public int godMeteor(int cx, int cy, int r) {
        int hit = 0;
        double r2 = (double) r * r;

        // 1. Zniszczenie istot żywych
        for (Npc n : npcs) {
            if (n.dead) {
                continue;
            }
            double dx = n.x - cx, dy = n.y - cy;
            if (dx * dx + dy * dy <= r2) {
                n.hp = 0;
                n.dead = true; // Natychmiastowa śmierć
                hit++;
            }
        }
        for (Animal a : animals) {
            if (a.dead) {
                continue;
            }
            double dx = a.x - cx, dy = a.y - cy;
            if (dx * dx + dy * dy <= r2) {
                a.dead = true;
                hit++;
            }
        }

        // 2. Spalenie flory i drzew
        for (Tree t : trees) {
            double dx = t.x - cx, dy = t.y - cy;
            if (dx * dx + dy * dy <= r2) {
                t.dead = true;
                treeAt[t.x][t.y] = false;
                hit++;
            }
        }
        flora.removeIf(f -> {
            double dx = f.x - cx, dy = f.y - cy;
            return dx * dx + dy * dy <= r2;
        });
        crops.removeIf(c -> {
            double dx = c.x - cx, dy = c.y - cy;
            return dx * dx + dy * dy <= r2;
        });

        // 3a. Budowle w kraterze przestaja istniec (dotad stały nietkniete w spalonej ziemi)
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            double bdx = b.x + 0.5 - cx, bdy = b.y + 0.5 - cy;
            if (bdx * bdx + bdy * bdy <= r2) {
                buildings.remove(i);
                clearBuildingRefs(b);
                hit++;
            }
        }

        // 3. Krater: zmiana biomu na piasek i wyrzucenie złota
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                if (dx * dx + dy * dy <= r2) {
                    int x = cx + dx, y = cy + dy;
                    if (world.inBounds(x, y)) {
                        world.setBiome(x, y, Biome.SAND); // Spalona ziemia / krater
                    }
                }
            }
        }

        terrainDirty = true;   // krater: nowa elewacja i kolory wymagaja przebudowy terenu
        // 4. Złoża złota w centrum krateru
        nodes.add(new ResourceNode(ResourceNode.Type.GOLD, cx, cy, rng.nextLong(), 8 + rng.nextInt(5)));

        addEvent("event.meteor", -1, -1);
        markDivine(cx, cy, false, 1.0, "event.meteor");
        return hit;
    }

    /**
     * Pędzel Tornado: Przyzwanie wirującej kolumny wiatru, która wędruje po
     * mapie, niszcząc uprawy, rozpraszając zwierzęta i raniąc NPC.
     */
    public void godTornado(float x, float z) {
        tornadoActive = true;
        tornadoX = x;
        tornadoZ = z;
        float angle = (float) (rng.nextDouble() * Math.PI * 2);
        tornadoDX = (float) Math.cos(angle) * 5.0f; // prędkość wędrowki
        tornadoDZ = (float) Math.sin(angle) * 5.0f;
        tornadoLife = 15.0f; // trwa 15 sekund
        addEvent("event.tornado", -1, -1);
    }

    private void updateTornado(double dt) {
        tornadoLife -= dt;
        if (tornadoLife <= 0) {
            tornadoActive = false;
            return;
        }

        tornadoX += tornadoDX * dt;
        tornadoZ += tornadoDZ * dt;

        // Odbijanie od krawędzi mapy
        if (tornadoX < 0 || tornadoX > world.getWidth()) {
            tornadoDX = -tornadoDX;
        }
        if (tornadoZ < 0 || tornadoZ > world.getHeight()) {
            tornadoDZ = -tornadoDZ;
        }
        tornadoX = Math.max(0, Math.min(world.getWidth(), tornadoX));
        tornadoZ = Math.max(0, Math.min(world.getHeight(), tornadoZ));

        // Efekty zniszczeń w promieniu
        double r2 = 20.0; // Obszar destrukcji (promień ok. 4.5 kafelów)
        for (Npc n : npcs) {
            if (n.dead) {
                continue;
            }
            double dx = n.x - tornadoX, dy = n.y - tornadoZ;
            double d2 = dx * dx + dy * dy;
            if (d2 < r2) {
                // Rozproszenie i obrażenia (odrzut tylko na przechodni grunt - bez topienia w jeziorach)
                double d = Math.sqrt(d2) + 0.1;
                double nx2 = n.x + (dx / d) * 2.0 * dt;
                double ny2 = n.y + (dy / d) * 2.0 * dt;
                if (world.inBounds((int) Math.round(nx2), (int) Math.round(ny2))
                        && world.isWalkable((int) Math.round(nx2), (int) Math.round(ny2))) {
                    n.x = nx2;
                    n.y = ny2;
                }
                n.hp -= 0.3 * dt;
                if (n.hp <= 0) {
                    n.dead = true;
                }
            }
        }
        for (Animal a : animals) {
            if (a.dead) {
                continue;
            }
            double dx = a.x - tornadoX, dy = a.y - tornadoZ;
            double d2 = dx * dx + dy * dy;
            if (d2 < r2) {
                double d = Math.sqrt(d2) + 0.1;
                double ax2 = a.x + (dx / d) * 3.0 * dt;
                double ay2 = a.y + (dy / d) * 3.0 * dt;
                if (world.inBounds((int) Math.round(ax2), (int) Math.round(ay2))
                        && world.isWalkable((int) Math.round(ax2), (int) Math.round(ay2))) {
                    a.x = ax2;
                    a.y = ay2;
                }
                a.drainEnergy(1.0 * dt);
            }
        }
        // ZABUDOWA W LEJU: wiatr zrywa dachy i rozbiera sciany; kamien opiera sie dluzej,
        // MASONRY chroni. Co przetrwa - odbuduja NPC (zlecenie naprawy).
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            double bx = b.x + 0.5, by = b.y + 0.5;
            double dbx = bx - tornadoX, dby = by - tornadoZ;
            if (dbx * dbx + dby * dby > r2) {
                continue;
            }
            b.progress -= (isWooden(b.type) ? 0.35 : 0.12) * dt / masonryAt(bx, by);
            if (b.progress <= 0.15) {
                buildings.remove(i);
                clearBuildingRefs(b);
                addEvent("event.tornado.hit", -1, -1);
            }
        }

        // Niszczenie upraw
        crops.removeIf(c -> {
            double dx = c.x + 0.5 - tornadoX, dy = c.y + 0.5 - tornadoZ;   // srodek kafla, jak reszta
            return dx * dx + dy * dy < r2;
        });
        // Wyrywanie drzew: lej zostawia przecinke przez las (rzadziej niz uprawy - drzewa stawiaja opor)
        for (Tree t : trees) {
            if (t.dead) {
                continue;
            }
            double dx = t.x + 0.5 - tornadoX, dy = t.y + 0.5 - tornadoZ;
            if (dx * dx + dy * dy < r2 && rng.nextDouble() < 2.5 * dt) {
                t.dead = true;
                treeAt[t.x][t.y] = false;
            }
        }
        trees.removeIf(t -> t.dead);

        // Losowa zmiana kierunku (chaotyczny ruch)
        if (rng.nextDouble() < 0.02) {
            float angle = (float) (rng.nextDouble() * Math.PI * 2);
            tornadoDX = (float) Math.cos(angle) * 5.0f;
            tornadoDZ = (float) Math.sin(angle) * 5.0f;
        }
    }

    /**
     * Sprawdza czy plemię ma jakichkolwiek żyjących wrogów na mapie. Używane
     * przez Tribe do generowania zleceń na rajdy.
     */
    public boolean hasEnemies(int tribeId) {
        for (Tribe t : tribes) {
            if (t.id != tribeId && tribePopulation(t.id) > 0 && areHostile(tribeId, t.id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Latch zwyciestwa + osiagniecie za ukonczenie scenariusza
     * (meta-progresja).
     */
    private void markVictory(Tribe t) {
        if (!victoryAchieved) {
            addEvent("event.victory", t.id, -1);
            switch (scenarioKey) {
                case "winter" ->
                    unlock(Achievement.SCENARIO_WINTER);
                case "race" ->
                    unlock(Achievement.SCENARIO_RACE);
                case "barren" ->
                    unlock(Achievement.SCENARIO_BARREN);
                case "night" ->
                    unlock(Achievement.SCENARIO_NIGHT);
                case "blaze" ->
                    unlock(Achievement.SCENARIO_BLAZE);
                default -> {
                }
            }
        }
        victoryAchieved = true;
    }

    /**
     * Najblizszy walczacy wspolplemieniec (ruszanie na pomoc) - po siatce.
     */
    public Npc nearestFightingAlly(Npc me, double radius) {
        Npc best = null;
        double bd = radius;
        for (Npc o : npcGrid.query(me.x, me.y, radius, npcQueryBuf)) {
            if (o == me || o.dead || o.group != me.group || o.task != Npc.Task.FIGHT) {
                continue;
            }
            double d = Math.hypot(o.x - me.x, o.y - me.y);
            if (d < bd) {
                bd = d;
                best = o;
            }
        }
        return best;
    }

    /**
     * Najblizsze glodne dziecko wlasnego plemienia - po siatce.
     */
    public Npc nearestNeedyChild(Npc me, double radius) {
        Npc best = null;
        double bd = radius;
        for (Npc o : npcGrid.query(me.x, me.y, radius, npcQueryBuf)) {
            if (o == me || o.dead || o.group != me.group || o.adult()) {
                continue;
            }
            if (o.need(Npc.Need.HUNGER) < 0.5) {
                continue;
            }
            double d = Math.hypot(o.x - me.x, o.y - me.y);
            if (d < bd) {
                bd = d;
                best = o;
            }
        }
        return best;
    }

    /**
     * Najblizszy zdrowy wspolplemieniec (cel zarazenia) - po siatce.
     */
    public Npc nearestHealthyTribemate(Npc me, double radius) {
        Npc best = null;
        double bd = radius;
        for (Npc o : npcGrid.query(me.x, me.y, radius, npcQueryBuf)) {
            if (o == me || o.dead || o.group != me.group || o.sick) {
                continue;
            }
            double d = Math.hypot(o.x - me.x, o.y - me.y);
            if (d < bd) {
                bd = d;
                best = o;
            }
        }
        return best;
    }

    /**
     * WIOSENNE PRZYMROZKI: chlodna, pogodna noc wczesnej wiosny potrafi zwarzyc
     * uprawy. Rzadkie, ale dotkliwe - rolnictwo zyskuje sezonowe ryzyko (siej z
     * glowa, nie wszystko naraz).
     */
    private void updateFrost(double dt) {
        if (!isNight()) {
            frostTonight = false;   // nowy dzien = nowa szansa nastepnej nocy
            return;
        }
        frostCheckTimer -= dt;
        if (frostCheckTimer > 0 || frostTonight) {
            return;
        }
        frostCheckTimer = 30;
        double p = seasonPhase();
        boolean earlySpring = p < 0.12 || p > 0.97;          // przedwiosnie i sam prog wiosny
        if (!earlySpring || weather != Weather.CLEAR) {
            return;                                          // chmury/deszcz chronia przed przymrozkiem
        }
        if (rng.nextDouble() > 0.35) {
            return;                                          // nie kazda pogodna noc mrozi
        }
        frostTonight = true;
        int lost = 0;
        for (Crop c : crops) {
            if (!c.dead && !c.mature() && rng.nextDouble() < 0.20) {
                c.dead = true;                               // mlode zboze warzy sie najlatwiej
                lost++;
            }
        }
        for (Flora f : flora) {                              // czesc kwiatow tez ginie
            if (!f.dead && f.type == Flora.Type.FLOWER && rng.nextDouble() < 0.30) {
                f.dead = true;
            }
        }
        flora.removeIf(f -> f.dead);
        if (lost > 0) {
            addEvent("event.coldsnap", -1, -1);
        }
    }

    /**
     * Sanacja po deserializacji: transient i pola dodane w nowszych wersjach
     * dostaja przy wczytaniu zera/nulle (Java nie wykonuje inicjalizatorow) -
     * tu przywracamy bezpieczne wartosci. JEDYNE miejsce zgodnosci zapisow.
     */
    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        recountAcc = 999;                       // wymus recount (i budowe siatek) w pierwszym ticku
        if (tribePopCache == null) {
            tribePopCache = new int[0];
        }
        if (sickCache == null) {
            sickCache = new int[0];
        }
        if (elderCache == null) {
            elderCache = new int[0];
        }
        if (bareCache == null) {
            bareCache = new int[0];
        }
        if (burning == null) {
            burning = new java.util.ArrayList<>();
        }
        if (daylightMul == 0) {
            daylightMul = 1.0;                  // stary zapis: bez tego swiat tonie w wiecznej nocy
        }
        if (scenarioKey == null) {
            scenarioKey = "sandbox";
        }
        if (seasonSeverity == 0) {
            seasonSeverity = 1.0;               // zapis sprzed pola: 0 zamrozilby pory roku
        }
        if (vegScale <= 0) {
            vegScale = 1.0;
        }
        if (droughtBias < 0) {
            droughtBias = 0;
        }
        if (saveVersion == 0) {
            saveVersion = 1;              // zapis sprzed wersjonowania
            daylightMul = 1.0;            // pola z pozniejszych wersji dostaly zera - przywroc sens
            seasonSeverity = seasonSeverity == 0 ? 1.0 : seasonSeverity;
            scenarioKey = scenarioKey == null ? "sandbox" : scenarioKey;
        }
        if (homelessCache == null) {
            homelessCache = new int[0];
        }
        if (graves == null) {
            graves = new ArrayList<>();
        }
        if (soulSpawns == null) {
            soulSpawns = new ArrayList<>();
        }
        if (remembranceUntil > elapsed + 200) {
            remembranceUntil = -1;   // zapis z innego swiata: nie zostawiaj wiecznych swiec
        }
        if (sites == null) {
            sites = new ArrayList<>();
        }
        if (prayers == null) {
            prayers = new ArrayList<>();
        }
        if (pendingSfx == null) {
            pendingSfx = new java.util.ArrayList<>();
        }
    }

    /**
     * AURA POMNIKA: stojacy cud buduje slawe (prestiz rosnie z czasem - progi
     * 40/50 bonusow handlu, wiedzy i morale staja sie osiagalne po ~15-20 min
     * posiadania), a sojusznicy w zasiegu czerpia natchnienie (kulturalna
     * grawitacja cudu).
     */
    private void applyMonumentAura() {
        for (Tribe t : tribes) {
            if (t.monument == null || t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            t.prestige = Math.min(100.0, t.prestige + 0.05);     // +0.05/s -> prog 40 po ~13 min
            if (t.prestige > 20) {
                t.morale = Math.min(1.0, t.morale + 0.0008);     // duma z rosnacej slawy
            }
            for (Tribe o : tribes) {                              // blask na sojusznikow w zasiegu
                if (o == t || o.granary == null || tribePopulation(o.id) == 0
                        || !areAllied(t.id, o.id)) {
                    continue;
                }
                if (Math.hypot(o.homeX - t.monument.x, o.homeY - t.monument.y) < 90) {
                    o.morale = Math.min(1.0, o.morale + 0.0004);
                    o.knowledge = Math.min(1.0, o.knowledge + 0.0002);
                }
            }
        }
    }

    /**
     * WILCZE NAPADY NA ZAGRODY: chlodna noca wilk krazacy przy osadzie moze
     * porwac zwierze z zagrody. Fortyfikacje chronia; zima napady najczestsze -
     * hodowla przestaje byc inwestycja bez ryzyka, a mury i woje zyskuja
     * kolejny sens.
     */
    private void updateWolfRaids(double dt) {
        wolfRaidTimer -= dt;
        if (wolfRaidTimer > 0) {
            return;
        }
        wolfRaidTimer = 15;
        if (!isNight()) {
            return;
        }
        boolean blood = globalEvent.isBloodMoon();
        double hunger = 1.0 - seasonalWarmth();   // 0 latem .. 1 w srodku zimy
        if (blood) {
            hunger = Math.max(hunger, 0.85);      // krwawy ksiezyc: wataha smiala nawet w pelni lata
        }
        if (hunger < 0.4) {
            return;                               // cieplymi porami wilki trzymaja sie dziczy
        }
        for (Tribe t : tribes) {
            if (t.pen == null || t.livestock <= 0 || tribePopulation(t.id) == 0) {
                continue;
            }
            boolean wolfNear = false;             // wilk w zasiegu wechu zagrody?
            for (Animal a : animalGrid.query(t.pen.x + 0.5, t.pen.y + 0.5, 14, animalQueryBuf)) {
                if (!a.dead && a.species == Species.WOLF) {
                    wolfNear = true;
                    break;
                }
            }
            if (!wolfNear) {
                continue;
            }
            double chance = 0.35 * hunger * (blood ? 1.8 : 1.0)
                    * (1.0 - Math.min(0.75, t.fortLevel * 0.15));
            if (blood) {
                t.morale = Math.max(0, t.morale - 0.01);   // trwoga pod czerwonym niebem
            }
            if (rng.nextDouble() < chance) {
                t.livestock--;
                t.morale = Math.max(0, t.morale - 0.05);
                addEvent("event.wolfraid", t.id, -1);
            }
        }
    }

    /**
     * Czy jest miejsce na nowego mieszkanca (limit globalny NPC_CAP)?
     */
    public boolean canSpawnNpc() {
        return npcs.size() + npcPending.size() < NPC_CAP;
    }

    /**
     * Zeruje WSZYSTKIE wskazniki na usunieta budowle: sloty plemion, pula
     * wolnych chat, chaty i place budowy NPC. Bez tego zostaja "budynki widma"
     * (mechaniki widza spichlerz/mlyn, ktorego nie ma na mapie).
     */
    private void clearBuildingRefs(Building b) {
        for (Tribe t : tribes) {
            if (t.granary == b) {
                t.granary = null;
            }
            if (t.bonfire == b) {
                t.bonfire = null;
            }
            if (t.pen == b) {
                t.pen = null;
                if (t.livestock > 0) {
                    t.livestock = 0;              // zagroda zniszczona - stado rozbieglo sie po okolicy
                    t.penYield = 0;
                    addEvent("event.pen.lost", t.id, -1);
                }
            }
            if (t.healer == b) {
                t.healer = null;
            }
            if (t.well == b) {
                t.well = null;
            }
            if (t.mill == b) {
                t.mill = null;
            }
            if (t.bakery == b) {
                t.bakery = null;
            }
            if (t.forge == b) {
                t.forge = null;
            }
            if (t.shrine == b) {
                t.shrine = null;
            }
            if (t.library == b) {
                t.library = null;
            }
            if (t.monument == b) {
                t.monument = null;
            }
            if (t.workshop == b) {
                t.workshop = null;
            }
            if (t.market == b) {
                t.market = null;
            }
            if (t.townhall == b) {
                t.townhall = null;
            }
            if (t.tavern == b) {
                t.tavern = null;
            }
            t.freeHuts.remove(b);
        }
        for (Npc n : npcs) {
            n.forgetBuilding(b);
        }
    }

    /**
     * Zrownuje z ziemia budowle na danym kaflu (zalanie pedzlem, krater).
     */
    private void razeBuildingsAt(int x, int y) {
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            if (b.x == x && b.y == y) {
                buildings.remove(i);
                clearBuildingRefs(b);
            }
        }
    }

    /**
     * Czy budowla jest drewniana (plonie latwo)? Kamienne tylko okopcaja sie.
     */
    private static boolean isWooden(Building.Type t) {
        return switch (t) {
            case WELL, FORGE, SHRINE, MONUMENT, TOWNHALL ->
                false;
            default ->
                true;
        };
    }

    /**
     * Odpornosc zabudowy w danym punkcie (MASONRY wlasciciela).
     */
    private double masonryAt(double bx, double by) {
        for (Tribe tr : tribes) {
            if (tr.granary != null && Math.hypot(bx - tr.homeX, by - tr.homeY) < 40) {
                return tr.buildingHpBonus();
            }
        }
        return 1.0;
    }

    /**
     * PSUCIE ZYWNOSCI: letni upal trawi nadwyzki surowego jedzenia; chleb
     * (przetworzony) jest odporny, POTTERY spowalnia rozklad. Zima psucie
     * ustaje - zapas na mrozy ma sens.
     */
    private void applySpoilage(double dt) {
        double heat = (seasonalWarmth() - 0.45) / 0.55;   // 0 chlodne pory .. 1 pelnia lata
        if (heat <= 0) {
            return;
        }
        for (Tribe t : tribes) {
            if (t.granary == null) {
                continue;
            }
            int food = t.stock(Resource.FOOD);
            if (food <= SPOIL_FLOOR) {
                t.spoilAcc = 0;
                continue;
            }
            t.spoilAcc += (food - SPOIL_FLOOR) * 0.0025 * heat / t.foodStorageBonus();
            while (t.spoilAcc >= 1.0 && t.take(Resource.FOOD, 1)) {
                t.spoilAcc -= 1.0;
            }
            if (t.spoilAcc >= 1.0) {
                t.spoilAcc = 0;   // zapas wyczerpany w miedzyczasie
            }
        }
    }

    /**
     * Najblizsze zloze DANEGO typu (osiagalne na ladzie) - ukierunkowane
     * wyprawy po zloto.
     */
    public ResourceNode nearestNodeOfType(double x, double y, double radius, ResourceNode.Type type) {
        ResourceNode best = null;
        double bd = radius * radius;
        for (ResourceNode n : nodes) {
            if (n.depleted || n.type != type || !world.isWalkable(n.x, n.y)) {
                continue;
            }
            double dx = (n.x + 0.5) - x, dy = (n.y + 0.5) - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        return best;
    }

    /**
     * SUSZA MA ZEBY: bez deszczu uprawy wiedna na pniu, a osada bez studni
     * traci ducha. Odpowiedz gracza: Rozkwit, wymuszony deszcz albo studnia -
     * wszystko juz w grze.
     */
    private void updateDrought(double dt) {
        if (weather != Weather.DROUGHT) {
            droughtAcc = 0;
            return;
        }
        droughtAcc += dt;
        if (droughtAcc < 8.0) {
            return;
        }
        droughtAcc = 0;
        int withered = 0;
        for (Crop c : crops) {
            if (!c.dead && rng.nextDouble() < 0.05) {
                c.dead = true;          // co ~8 s susza zabiera ok. 1/5 zagonow
                withered++;
            }
        }
        crops.removeIf(c -> c.dead);
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            if (t.well == null) {
                t.morale = Math.max(0, t.morale - 0.02);   // bez studni pragnienie doskwiera
            }
        }
        if (withered > 0) {
            addEvent("event.wither", -1, -1);
        }
    }

    /**
     * OPAL: w chlodne pory ognisko trawi drewno. Bez zapasu gasnie - osada
     * marznie i traci ducha, a drewno przestaje byc surowcem wylacznie
     * budowlanym.
     */
    private void updateFirewood(double dt) {
        boolean cold = seasonalWarmth() < 0.45;
        for (Tribe t : tribes) {
            if (t.bonfire == null || t.bonfire.progress < 1.0) {
                continue;
            }
            if (!cold) {
                t.bonfire.unlit = false;      // cieple pory: ognisko podtrzymywane bez kosztu
                t.unlitFor = 0;
                continue;
            }
            t.bonfireFuel -= dt;
            if (t.bonfireFuel <= 0) {
                if (t.take(Resource.WOOD, 1)) {
                    t.bonfireFuel = 25;       // jedna kloda pali sie ~25 s swiata
                } else {
                    t.bonfireFuel = 0;
                    t.unlitFor += dt;
                    // KARENCJA: chwilowy brak drewna nie jest wiadomoscia. Bez tego kronika
                    // oglaszala wygasniecie, a gracz widzial plonace ognisko sekunde pozniej
                    if (!t.bonfire.unlit && t.unlitFor > 20) {
                        addEvent("event.fire.out", t.id, -1);
                        t.bonfire.unlit = true;
                    }
                    t.morale = Math.max(0, t.morale - 0.01);
                    continue;
                }
            }
            t.bonfire.unlit = false;
            t.unlitFor = 0;
        }
    }

    /**
     * Ilu doroslych w osadzie chodzi bez odzienia (zlecenia krawieckie przed
     * zima).
     */
    public int unclothedCount(int id) {
        return (id >= 0 && id < bareCache.length) ? bareCache[id] : 0;
    }

    public int sickCount(int id) {
        return (id >= 0 && id < sickCache.length) ? sickCache[id] : 0;
    }

    /**
     * PRZEKWALIFIKOWANIE: osada bez budowniczego albo rolnika utyka na zawsze
     * (role sa losowane przy narodzinach). Ktos uczy sie brakujacego zawodu.
     */
    private void updateRetraining(double dt) {
        retrainTimer -= dt;
        if (retrainTimer > 0) {
            return;
        }
        retrainTimer = 25;
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) < 6) {
                continue;
            }
            int[] byRole = new int[Npc.Role.values().length];
            for (Npc n : npcs) {
                if (!n.dead && n.group == t.id && n.adult()) {
                    byRole[n.role.ordinal()]++;
                }
            }
            Npc.Role missing = null;
            if (byRole[Npc.Role.BUILDER.ordinal()] == 0) {
                missing = Npc.Role.BUILDER;
            } else if (byRole[Npc.Role.FARMER.ordinal()] == 0) {
                missing = Npc.Role.FARMER;
            } else if (byRole[Npc.Role.GATHERER.ordinal()] == 0) {
                missing = Npc.Role.GATHERER;
            }
            if (missing == null) {
                continue;
            }
            Npc.Role surplus = null;                  // zabierz z najliczniejszego fachu
            int most = 1;
            for (Npc.Role r : Npc.Role.values()) {
                if (byRole[r.ordinal()] > most) {
                    most = byRole[r.ordinal()];
                    surplus = r;
                }
            }
            if (surplus == null || (surplus == Npc.Role.WARRIOR && t.threatened)) {
                continue;                             // w zagrozeniu nie rozbrajamy osady
            }
            Npc pupil = null;                         // najmniej wprawny z nadmiarowego fachu:
            for (Npc n : npcs) {                      // mistrza zostawiamy, by uczyl kolejne pokolenie
                if (!n.dead && n.group == t.id && n.adult() && n.role == surplus
                        && (pupil == null || n.exp < pupil.exp)) {
                    pupil = n;
                }
            }
            if (pupil != null) {
                pupil.role = missing;
                pupil.exp *= 0.2;   // nauka nowego fachu od podstaw - dawna wprawa niemal przepada
                addEvent("event.retrain", t.id, -1);
            }
        }
    }

    /**
     * POZAR LASU: ogien przeskakuje miedzy drzewami, gasnie w deszczu, szaleje
     * w susze i nadwerezaja zabudowe. Zywiol, ktory po podpaleniu zyje wlasnym
     * zyciem.
     */
    private void updateWildfire(double dt) {
        if (burning.isEmpty()) {
            return;
        }
        double wet = switch (weather) {
            case RAIN ->
                3.5;
            case BLIZZARD ->
                5.0;
            default ->
                1.0;
        };
        for (int i = burning.size() - 1; i >= 0; i--) {
            float[] f = burning.get(i);
            for (Npc n : npcGrid.query(f[0] + 0.5, f[1] + 0.5, 1.4, npcQueryBuf)) {
                if (!n.dead) {
                    n.hp -= 0.25 * dt;      // stanie w ogniu kosztuje zdrowie
                    if (n.hp <= 0) {
                        n.dead = true;
                    }
                }
            }
            f[2] -= (float) (dt * wet);
            if (f[2] <= 0) {
                burning.remove(i);
                killTreeAt((int) f[0], (int) f[1]);      // drzewo splonelo doszczetnie
                scorchBuildings(f[0], f[1]);             // ogien liznal zabudowe obok
            }
        }
        boolean rain = weather == Weather.RAIN || weather == Weather.BLIZZARD;
        fireSpreadTimer -= dt;
        if (rain || fireSpreadTimer > 0 || burning.size() > 140) {
            return;                                       // deszcz gasi, limit chroni wydajnosc
        }
        fireSpreadTimer = 0.4;
        double p = weather == Weather.DROUGHT ? 0.55 : 0.22;   // susza = pozoga
        int n = burning.size();
        for (int i = 0; i < n; i++) {
            float[] f = burning.get(i);
            if (rng.nextDouble() > p) {
                continue;
            }
            int nx = (int) f[0] + rng.nextInt(5) - 2;     // iskra skacze do 2 kafli
            int ny = (int) f[1] + rng.nextInt(5) - 2;
            if (!world.inBounds(nx, ny) || !treeAt[nx][ny] || isBurning(nx, ny)) {
                continue;
            }
            burning.add(new float[]{nx, ny, (float) BURN_TIME});
        }
    }

    private boolean isBurning(int x, int y) {
        for (float[] f : burning) {
            if ((int) f[0] == x && (int) f[1] == y) {
                return true;
            }
        }
        return false;
    }

    private void killTreeAt(int x, int y) {
        if (!world.inBounds(x, y) || !treeAt[x][y]) {
            return;
        }
        for (Tree t : trees) {
            if (!t.dead && t.x == x && t.y == y) {
                t.dead = true;
                break;
            }
        }
        treeAt[x][y] = false;
        trees.removeIf(t -> t.dead);
    }

    /**
     * Ogien z plonacego kafla nadwereza sasiednie budowle (drewno plonie,
     * kamien okopca sie).
     */
    private void scorchBuildings(double fx, double fy) {
        for (int i = buildings.size() - 1; i >= 0; i--) {
            Building b = buildings.get(i);
            if (Math.hypot(b.x + 0.5 - fx, b.y + 0.5 - fy) > 1.6) {
                continue;
            }
            b.progress -= (isWooden(b.type) ? 0.30 : 0.10) / masonryAt(b.x + 0.5, b.y + 0.5);
            if (b.progress <= 0.15) {
                buildings.remove(i);
                clearBuildingRefs(b);
            }
        }
    }

    /**
     * SAMOZAPLON: w upalna, sucha pore rozpalone slonce potrafi zaprószyc ogien
     * w borze. Rzadkie, ale w susze staje sie realnym zagrozeniem dla lasow i
     * osad.
     */
    private void updateIgnition(double dt) {
        igniteTimer -= dt;
        if (igniteTimer > 0) {
            return;
        }
        igniteTimer = 30;
        if (weather != Weather.DROUGHT || seasonalWarmth() < 0.65 || isNight()) {
            return;                                   // tylko upalne, suche dni
        }
        if (!burning.isEmpty() || rng.nextDouble() > 0.25) {
            return;                                   // jeden pozar naraz, i to nie zawsze
        }
        for (int t = 0; t < 200; t++) {               // szukaj kafla z drzewem z dala od osad
            int x = rng.nextInt(world.getWidth()), y = rng.nextInt(world.getHeight());
            if (!treeAt[x][y] || minHomeDist2(x, y) < 100) {
                continue;
            }
            burning.add(new float[]{x, y, (float) BURN_TIME});
            addEvent("event.wildfire", -1, -1);
            return;
        }
    }

    /**
     * Najblizszy plonacy kafel w promieniu (ucieczka NPC przed ogniem).
     */
    public float[] nearestFire(double x, double y, double radius) {
        float[] best = null;
        double bd = radius * radius;
        for (float[] f : burning) {
            double dx = f[0] + 0.5 - x, dy = f[1] + 0.5 - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = f;
            }
        }
        return best;
    }

    /**
     * ZIMOWY GLOD ZWIERZAT: bez pastwiska slabsze sztuki nie dozywaja wiosny.
     * Roslinozercy chudna szybciej niz drapiezniki (te maja co jesc - wlasnie
     * ich).
     */
    private void updateWinterCull(double dt) {
        winterCullTimer -= dt;
        if (winterCullTimer > 0) {
            return;
        }
        winterCullTimer = 20;
        double harsh = 0.35 - seasonalWarmth();
        if (harsh <= 0) {
            return;
        }
        for (Animal a : animals) {
            if (a.dead) {
                continue;
            }
            double p = (a.species.diet == Species.Diet.HERBIVORE ? 0.06 : 0.02) * (harsh / 0.35);
            if (rng.nextDouble() < p) {
                a.dead = true;
            }
        }
    }

    /**
     * Chlust wiadrem: plonacy kafel gasnie (drzewo ocalone, jesli ogien nie
     * zdazyl go strawic).
     */
    public boolean douseFire(double x, double y) {
        for (int i = burning.size() - 1; i >= 0; i--) {
            float[] f = burning.get(i);
            if (Math.hypot(f[0] + 0.5 - x, f[1] + 0.5 - y) < 1.2) {
                burning.remove(i);
                return true;
            }
        }
        return false;
    }

    /**
     * Pokrywa lodowa 0..1: narasta w zimie i topnieje na jej krancach (ta sama
     * formula, ktorej uzywa renderer - mechanika i obraz nie moga sie
     * rozjechac).
     */
    public double iceAmount() {
        if ((int) (seasonPhase() * 4) % 4 != 3) {
            return 0;
        }
        double wph = (seasonPhase() * 4.0) % 1.0;
        double k = Math.max(0.0, Math.min(1.0, (wph - 0.2) / 0.6));
        return Math.sin(Math.PI * k);
    }

    /**
     * Czy tafla jest scieta na tyle, by nie dalo sie lowic (przerebel starcza
     * na wode, nie na siec).
     */
    public boolean waterFrozen() {
        return iceAmount() > 0.55;
    }

    /**
     * Wolane przed zapisem: skrzynki jednorazowe (dzwiek, przebudowa terenu)
     * nie moga czekac na drugiej stronie zapisu - sa transient i i tak by
     * przepadly.
     */
    public void flushPending() {
        pendingUnlockStinger = null;
        terrainDirty = false;
    }

    /**
     * SZKODNIKI: zajace i jelenie schodza z lasu na uprawy - im chudsza pora,
     * tym smielej. Odpowiedz osady: mysliwi (zlecenie HUNT) i zabudowa
     * odsuwajaca zwierzyne od pol.
     */
    private void updateCropRaids(double dt) {
        pestTimer -= dt;
        if (pestTimer > 0 || crops.isEmpty()) {
            return;
        }
        pestTimer = 6;
        if (waterFrozen() || seasonalWarmth() < 0.20) {
            return;                                  // pod sniegiem nie ma czego skubac
        }
        double hunger = 1.0 - seasonalWarmth();      // jesienia i przedwiosniem najsmielej
        int eaten = 0;
        for (int i = crops.size() - 1; i >= 0; i--) {
            Crop c = crops.get(i);
            if (c.dead) {
                continue;
            }
            boolean pest = false;
            for (Animal a : animalGrid.query(c.x + 0.5, c.y + 0.5, 2.0, animalQueryBuf)) {
                if (!a.dead && a.species.diet == Species.Diet.HERBIVORE) {
                    pest = true;
                    break;
                }
            }
            if (!pest) {
                continue;
            }
            double p = (c.mature() ? 0.06 : 0.03) * (0.5 + hunger);   // podskubuja, a nie plondruja
            if (rng.nextDouble() < p) {
                c.dead = true;
                eaten++;
            }
        }
        if (eaten > 0) {
            crops.removeIf(cc -> cc.dead);
            addEvent("event.pests", -1, -1);
        }
    }

    /**
     * Czy przy polach osady zeruje zwierzyna (zlecenia lowieckie w obronie
     * plonow)?
     */
    public boolean pestsNear(double cx, double cy, double radius) {
        double r2 = radius * radius;
        for (Crop c : crops) {
            if (c.dead) {
                continue;
            }
            double dx = c.x + 0.5 - cx, dy = c.y + 0.5 - cy;
            if (dx * dx + dy * dy > r2) {
                continue;
            }
            for (Animal a : animalGrid.query(c.x + 0.5, c.y + 0.5, 2.5, animalQueryBuf)) {
                if (!a.dead && a.species.diet == Species.Diet.HERBIVORE) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * PRZELUDNIENIE: gdy zbyt wielu doroslych nie ma dachu, plemie przestaje
     * rosnac. Kronika mowi o tym wprost - inaczej zatrzymany przyrost wyglada
     * jak usterka.
     */
    private void updateCrowding(double dt) {
        crowdTimer -= dt;
        if (crowdTimer > 0) {
            return;
        }
        crowdTimer = 90;
        for (Tribe t : tribes) {
            int pop = tribePopulation(t.id);
            if (t.granary == null || pop < 10) {
                continue;
            }
            // PROG MUSI byc ten sam co w Npc.tryReproduce - inaczej kronika donosi
            // o wstrzymaniu przyrostu, ktore wcale nie zachodzi
            boolean blocked = homelessCount(t.id) > Math.max(3, pop / 2);
            if (blocked && !t.crowdedReported) {
                t.crowdedReported = true;
                addEvent("event.crowded", t.id, -1);      // raz, przy wejsciu w zator
            } else if (!blocked && t.crowdedReported) {
                t.crowdedReported = false;                // wioska nadrobila dachy - cisza w kronice
            }
        }
    }

    /**
     * POMOC SOJUSZNICZA: osada z nadwyzka slle zboze glodujacemu sojusznikowi.
     * Wdziecznosc odnawia relacje, wiec zywy sojusz nie stygnie (Porcja z
     * dryfem), a gracz zyskuje powod, by budowac przymierza zamiast tylko
     * podbijac.
     */
    private void updateAllyAid(double dt) {
        aidTimer -= dt;
        if (aidTimer > 0) {
            return;
        }
        aidTimer = 20;
        for (Tribe giver : tribes) {
            if (giver.granary == null || tribePopulation(giver.id) == 0
                    || giver.stock(Resource.FOOD) < 45) {
                continue;                              // dzieli sie tylko ten, kto ma nadwyzke
            }
            for (Tribe taker : tribes) {
                if (taker == giver || taker.granary == null
                        || tribePopulation(taker.id) == 0
                        || !areAllied(giver.id, taker.id)) {
                    continue;
                }
                if (taker.stock(Resource.FOOD) > 10) {
                    continue;                          // pomagamy dopiero przy realnym niedostatku
                }
                if (Math.hypot(taker.homeX - giver.homeX, taker.homeY - giver.homeY) > 120) {
                    continue;                          // transport przez pol swiata nie dojdzie
                }
                if (giver.take(Resource.FOOD, 12)) {
                    taker.deposit(Resource.FOOD, 12);
                    taker.morale = Math.min(1.0, taker.morale + 0.06);
                    giver.prestige = Math.min(100.0, giver.prestige + 0.5);   // slawa hojnosci
                    int r = rel(giver.id, taker.id);
                    if (r < 2) {
                        setRel(giver.id, taker.id, r + 1);   // wdziecznosc odnawia sojusz
                    }
                    addEvent("event.aid", giver.id, taker.id);
                }
                break;                                 // jeden transport na przebieg
            }
        }
    }

    /**
     * UCHODZCY: garstka ocalalych bez spichlerza nie odbuduje osady - jesli w
     * poblizu stoi zyczliwa wioska, przygarnie ich. Katastrofa przestaje
     * oznaczac cicha smierc w polu, a mapa nie zapelnia sie plemionami-widmami
     * po jednym czlowieku.
     */
    private void updateRefugees(double dt) {
        refugeeTimer -= dt;
        if (refugeeTimer > 0) {
            return;
        }
        refugeeTimer = 25;
        for (Tribe lost : tribes) {
            int pop = tribePopulation(lost.id);
            if (lost.granary != null || pop == 0 || pop > 4) {
                continue;              // z wieksza gromada i tak warto migrowac i odbudowac osade
            }
            Tribe host = null;
            double bd = 90;            // dalej niz to niedobitki nie zajda
            for (Tribe t : tribes) {
                if (t == lost || t.granary == null || tribePopulation(t.id) == 0
                        || areHostile(t.id, lost.id)) {
                    continue;
                }
                double d = Math.hypot(t.homeX - lost.homeX, t.homeY - lost.homeY);
                if (d < bd) {
                    bd = d;
                    host = t;
                }
            }
            if (host == null || tribePopulation(host.id) >= Npc.TRIBE_SOFT_CAP) {
                continue;              // przepelniona osada nie przyjmie nikogo
            }
            int taken = 0;
            for (Npc n : npcs) {
                if (!n.dead && n.group == lost.id) {
                    n.joinTribe(host);
                    n.x = host.homeX + rng.nextDouble() * 6 - 3;
                    n.y = host.homeY + rng.nextDouble() * 6 - 3;
                    taken++;
                }
            }
            if (taken > 0) {
                host.morale = Math.max(0, host.morale - 0.04);   // gorzka wiesc o upadku sasiadow
                addEvent("event.refugees", host.id, lost.id);
            }
        }
    }

    /**
     * TERMINOWANIE: dzieci podpatruja doroslych tego samego fachu i wchodza w
     * doroslosc z czescia ich wprawy. Dzieki temu wiedza przechodzi na nastepne
     * pokolenie, ale nie w calosci - utrata mistrzow nadal cofa osade, tylko
     * juz nie do zera.
     */
    private void updateApprenticeship(double dt) {
        apprenticeTimer -= dt;
        if (apprenticeTimer > 0) {
            return;
        }
        apprenticeTimer = 20;
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            double[] best = new double[Npc.Role.values().length];   // najlepsza wprawa per fach
            for (Npc n : npcs) {
                if (!n.dead && n.group == t.id && n.adult() && n.exp > best[n.role.ordinal()]) {
                    best[n.role.ordinal()] = n.exp;
                }
            }
            for (Npc n : npcs) {
                if (n.dead || n.group != t.id || n.adult()) {
                    continue;
                }
                double master = best[n.role.ordinal()];
                if (master <= 0.05) {
                    continue;                       // nie ma od kogo sie uczyc
                }
                double cap = master * 0.6;          // uczen nie przerosnie mistrza za samo patrzenie
                if (n.exp < cap) {
                    n.exp = Math.min(cap, n.exp + 0.02);   // powolne, ale przez cale dziecinstwo
                }
            }
        }
    }

    /**
     * SASIEDZTWO: osady, ktore sie widuja, powoli sie zblizaja - o ile obie
     * maja z czego zyc. Gdy sasiad glodujeuje albo jest przeludniony, blizskosc
     * rodzi tarcia zamiast przyjazni. To przeciwwaga dla dryfu ku neutralnosci:
     * swiat sam zawiazuje i zrywa wiezi.
     */
    private void updateNeighborTies(double dt) {
        neighborTimer -= dt;
        if (neighborTimer > 0) {
            return;
        }
        neighborTimer = 40;
        boolean touched = false;
        for (int i = 0; i < tribes.size(); i++) {
            for (int j = i + 1; j < tribes.size(); j++) {
                Tribe a = tribes.get(i), b = tribes.get(j);
                if (a.granary == null || b.granary == null
                        || tribePopulation(a.id) == 0 || tribePopulation(b.id) == 0) {
                    continue;
                }
                double d = Math.hypot(a.homeX - b.homeX, a.homeY - b.homeY);
                if (d > 70) {
                    continue;                       // za daleko, zeby sie w ogole widywac
                }
                if (a.peaceUntil > elapsed || b.peaceUntil > elapsed) {
                    continue;                   // swiezy pokoj po kapitulacji - nie ruszamy relacji
                }
                int r = rel(a.id, b.id);
                boolean scarcity = a.stock(Resource.FOOD) < 12 || b.stock(Resource.FOOD) < 12;
                boolean crowded = d < 32;           // osady na sobie: spory o pola i lasy
                boolean wasAllied = areAllied(a.id, b.id);
                if (scarcity || crowded) {
                    if (r > -2) {                   // ciasnota i glod zaogniaja
                        setRel(a.id, b.id, r - 1);
                        touched = true;
                        if (r >= 0 && r - 1 == -1) {   // dopiero zejscie z pokoju w niechec jest wiadomoscia
                            addEvent("event.tension", a.id, b.id);
                        }
                    }
                } else if (r < 1 && a.morale > 0.5 && b.morale > 0.5
                        && canAlly(a.id, b.id)
                        && tribePopulation(a.id) < CONQUEST_POP
                        && tribePopulation(b.id) < CONQUEST_POP) {
                    setRel(a.id, b.id, r + 1);      // dostatek i spokoj zblizaja - o ile obie male
                    touched = true;
                    if (!wasAllied && areAllied(a.id, b.id)) {
                        addEvent("event.ally", a.id, b.id);   // prog wg areAllied, nie wg zgadywanej liczby
                    }
                }
                if (touched) {
                    updateThreatened();   // raz na przebieg zamiast raz na kazda zmiane relacji
                }
            }
        }
    }

    /**
     * Najblizsza mogila w promieniu (cel zadania zaloby).
     */
    public float[] nearestGrave(double x, double y, double radius) {
        float[] best = null;
        double bd = radius * radius;
        for (float[] g : graves) {
            double dx = g[0] - x, dy = g[1] - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = g;
            }
        }
        return best;
    }

    /**
     * DZIEN PAMIECI: u progu zimy osady zbieraja sie przy mogilach przodkow.
     * Wspomnienie zmarlych koi zaloby i przekazuje mlodym opowiesci - kapliczka
     * czyni obrzed pelniejszym. Raz na rok swiata, tuz przed najciezsza pora.
     */
    private void remembranceDay() {
        remembranceUntil = elapsed + 90;   // swiece pala sie przez ~1.5 min swiata
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            boolean rite = t.shrine != null;
            t.morale = Math.min(1.0, t.morale + (rite ? 0.14 : 0.07));
            t.knowledge = Math.min(1.0, t.knowledge + (rite ? 0.03 : 0.015));   // opowiesci przodkow
            addEvent("event.remembrance", t.id, -1);
        }
    }

    /**
     * WODZ NADAJE TON OSADZIE: smialy przywodca podnosi ducha, doswiadczony
     * lepiej organizuje prace. Pole t.leader bylo dotad czytane wylacznie przez
     * renderer (korona) - teraz znaczy.
     */
    private void applyLeaderInfluence() {
        for (Tribe t : tribes) {
            Npc l = t.leader;
            if (l == null || l.dead || t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            double authority = 0.4 + 0.6 * l.bravery;                      // 0.4 .. 1.0
            t.morale = Math.min(1.0, t.morale + 0.0006 * authority);
            t.knowledge = Math.min(1.0, t.knowledge + 0.0002 * l.exp);     // wprawny wodz uczy osade
            if (t.threatened && !l.armed && t.fortLevel > 0) {
                l.armed = true;                 // w godzinie proby wodz siega po bron
            }
        }
    }

    /**
     * Czy wodz wlasnego plemienia stoi w zasiegu wzroku (rally w bitwie)?
     */
    public boolean leaderNear(Npc n, double radius) {
        Npc l = (n.tribe != null) ? n.tribe.leader : null;
        if (l == null || l.dead || l == n) {
            return false;                       // wodz nie zagrzewa sam siebie
        }
        return Math.hypot(l.x - n.x, l.y - n.y) < radius;
    }

    /**
     * POSPOLITE RUSZENIE: zamiast saczyc sie pojedynczo, plemie zwoluje wojow
     * na punkt zbiorki i wysyla ich razem. Zbiorka konczy sie, gdy stanie dosc
     * ludzi albo minie czas na maruderow - dzieki temu bitwy sa starciem
     * oddzialow, nie potyczkami.
     */
    private void updateWarband(double dt) {
        warbandTimer -= dt;
        if (warbandTimer > 0) {
            return;
        }
        warbandTimer = 5;
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                t.mustering = false;
                t.warbandOut = false;
                continue;
            }
            Tribe foe = null;                       // najblizszy wrog z zywa osada
            double bd = 200;
            for (Tribe o : tribes) {
                if (o == t || o.granary == null || tribePopulation(o.id) == 0
                        || !areHostile(t.id, o.id)) {
                    continue;
                }
                double d = Math.hypot(o.homeX - t.homeX, o.homeY - t.homeY);
                if (d < bd) {
                    bd = d;
                    foe = o;
                }
            }
            int warriors = 0;                       // uzbrojeni doroslI przy osadzie
            int atMuster = 0;
            for (Npc n : npcs) {
                if (n.dead || n.group != t.id || !n.adult() || !n.armed) {
                    continue;
                }
                warriors++;
                if (n.task == Npc.Task.MUSTER
                        && Math.hypot(n.x - t.musterX, n.y - t.musterY) < 5) {
                    atMuster++;
                }
            }
            t.musterCooldown -= dt;
            if (t.routUntil > elapsed || t.musterCooldown > 0) {   // po wyprawie osada wraca do pracy
                t.mustering = false;
                continue;
            }
            boolean empire = tribePopulation(t.id) >= CONQUEST_POP;
            if (foe == null || warriors < (empire ? 2 : 3)) {   // duza osada wysyla oddzial czesciej
                t.mustering = false;
                t.warbandOut = false;
                continue;
            }
            if (t.warbandOut) {                     // oddzial w polu - czekamy na rozstrzygniecie
                boolean anyOut = false;
                for (Npc n : npcs) {                // TYLKO walczacy/rabujacy - mysliwi tez sa uzbrojeni!
                    if (!n.dead && n.group == t.id
                            && (n.task == Npc.Task.FIGHT || n.task == Npc.Task.RAID)) {
                        anyOut = true;
                        break;
                    }
                }
                if (!anyOut) {
                    t.warbandOut = false;
                    t.musterCooldown = tribePopulation(t.id) >= CONQUEST_POP ? 45 : 120;
                    for (Npc n : npcs) {
                        if (n.group == t.id) {
                            n.formationSlot = -1;   // nowa zbiorka = nowy przydzial miejsc
                        }
                    }
                }
                continue;
            }
            if (!t.mustering) {                     // ROZPOCZECIE ZBIORKI: punkt na skraju osady od strony wroga
                double dx = foe.homeX - t.homeX, dy = foe.homeY - t.homeY;
                double d = Math.max(1e-6, Math.hypot(dx, dy));
                t.musterX = t.homeX + dx / d * 9;
                t.musterY = t.homeY + dy / d * 9;
                t.mustering = true;
                t.musterTimer = 45;                 // maruderzy maja 45 s swiata
                addEvent("event.muster", t.id, foe.id);
                continue;
            }
            t.musterTimer -= dt;   // faktyczny czas, nie zaszyty interwal
            int need = Math.min(6, Math.max(3, warriors * 2 / 3));
            if (atMuster >= need || t.musterTimer <= 0) {
                t.mustering = false;
                t.warbandOut = true;                // WYMARSZ: wszyscy ruszaja z jednego punktu naraz
                t.warbandLosses = 0;                // nowa wyprawa, nowy rachunek strat
                t.morale = Math.min(1.0, t.morale + 0.04);
                addEvent("event.warband", t.id, foe.id);
            }
        }
    }

    /**
     * ZALAMANIE SZYKU: gdy oddzial traci zbyt wielu ludzi, reszta rzuca sie do
     * ucieczki. Bitwy konczy sie rozstrzygnieciem, a nie wybiciem do nogi -
     * plemiona przezywaja przegrane wojny i moga sie odbudowac, zamiast znikac
     * ze swiata.
     */
    private void updateRout(double dt) {
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            if (t.routUntil > elapsed) {
                continue;                        // juz w rozsypce
            }
            if (!t.warbandOut || t.warbandLosses < 2) {
                continue;
            }
            int stillFighting = 0;
            for (Npc n : npcs) {
                if (!n.dead && n.group == t.id
                        && (n.task == Npc.Task.FIGHT || n.task == Npc.Task.RAID)) {
                    stillFighting++;
                }
            }
            // prog zalamania: nizsze morale i mniej ocalalych = szybsza panika
            double breakPoint = 2 + 4 * t.morale;
            if (t.warbandLosses >= breakPoint || (stillFighting > 0 && stillFighting <= 1)) {
                t.routUntil = elapsed + 60;      // minuta ucieczki i zbierania sil
                t.morale = Math.max(0, t.morale - 0.12);
                t.warbandOut = false;
                t.warbandLosses = 0;
                t.routCount++;                   // kolejna kleska przybliza kapitulacje
                addEvent("event.rout", t.id, -1);
            }
        }
    }

    /**
     * KAPITULACJA: po dwoch zlamanych szykach i przy zlamanym duchu plemie
     * prosi o pokoj, placac danina ze spichlerza. Wojna dostaje zakonczenie
     * inne niz wyniszczenie - zwyciezca ma lup, pokonany szanse na odbudowe, a
     * swiat nie traci kolejnego gracza.
     */
    private void updateSurrender(double dt) {
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            Tribe victor = null;                    // najblizszy wrog z zywa osada
            double bd = 200;
            for (Tribe o : tribes) {
                if (o == t || o.granary == null || tribePopulation(o.id) == 0
                        || !areHostile(t.id, o.id)) {
                    continue;
                }
                double d = Math.hypot(o.homeX - t.homeX, o.homeY - t.homeY);
                if (d < bd) {
                    bd = d;
                    victor = o;
                }
            }
            if (victor == null) {
                t.routCount = 0;                    // nie ma z kim wojowac - rachunek wyzerowany
                continue;
            }
            if (t.routCount < 2 || t.morale > 0.40) {
                continue;                           // jeszcze sie nie poddajemy
            }
            int food = Math.min(15, t.stock(Resource.FOOD));
            int gold = Math.min(5, t.stock(Resource.GOLD));
            if (food > 0 && t.take(Resource.FOOD, food)) {
                victor.deposit(Resource.FOOD, food);
            }
            if (gold > 0 && t.take(Resource.GOLD, gold)) {
                victor.deposit(Resource.GOLD, gold);
            }
            setRel(t.id, victor.id, 0);             // pokoj kupiony danina
            updateThreatened();
            t.routCount = 0;
            t.peaceUntil = elapsed + 240;           // 4 min swiata bez ponownego zaognienia
            victor.peaceUntil = elapsed + 240;
            t.morale = Math.max(0, t.morale - 0.05);        // upokorzenie
            victor.morale = Math.min(1.0, victor.morale + 0.10);   // triumf
            victor.prestige = Math.min(100.0, victor.prestige + 2.0);
            addEvent("event.surrender", t.id, victor.id);
        }
    }

    /**
     * Rejestruje boska ingerencje I POZWALA SWIATU JA ZINTERPRETOWAC. Sedno:
     * ten sam czyn czyta sie inaczej zaleznie od tego, kogo dotknal - ogien na
     * naszym lesie to gniew, ogien na wrogu to laska. Kazde uzycie mocy podnosi
     * zarliwosc swiadkow: bog, ktory dziala, jest bogiem realnym.
     */
    public void markDivine(double x, double y, boolean benevolent, double power, String key) {
        sites.add(new SacredSite(x, y, benevolent, Math.min(1.0, power), key));
        if (sites.size() > 40) {
            sites.remove(0);
        }
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0) {
                continue;
            }
            double d = Math.hypot(t.homeX - x, t.homeY - y);
            if (d > 120) {
                continue;                       // nie widzieli, nie uwierza
            }
            double witness = 1.0 - d / 120.0;
            t.zeal = Math.min(1.0, t.zeal + 0.20 * witness * power);
            boolean onUs = d < 45;
            double dv;
            if (benevolent) {
                dv = (onUs ? 0.35 : 0.08) * witness * power;          // laska, zwlaszcza dla nas
            } else if (onUs) {
                dv = -0.40 * witness * power;                          // gniew spadl na nasza glowe
            } else {
                boolean foeStruck = false;
                for (Tribe o : tribes) {
                    if (o == t || o.granary == null) {
                        continue;
                    }
                    if (Math.hypot(o.homeX - x, o.homeY - y) < 45 && areHostile(t.id, o.id)) {
                        foeStruck = true;
                        break;
                    }
                }
                dv = (foeStruck ? 0.25 : -0.05) * witness * power;     // kara na wroga = znak laski
            }
            t.devotion = Math.max(-1.0, Math.min(1.0, t.devotion + dv));
            addEvent(t.devotion >= 0 && dv > 0 ? "event.omen.good" : "event.omen.ill", t.id, -1);
        }
    }

    /**
     * Wiara blaknie sama: zarliwosc gasnie, gdy bog milczy, a pamiec o
     * miejscach slabnie, o ile nikt tam nie chodzi. Zeby lud w ciebie wierzyl,
     * musisz istniec.
     */
    private void updateFaith(double dt) {
        for (Tribe t : tribes) {
            t.zeal = Math.max(0, t.zeal - 0.0035 * dt);        // ~5 min ciszy i bog to podanie
            t.devotion *= (1 - 0.0006 * dt);
            if (t.zeal > 0.35) {                                // zarliwosc dziala na duch osady
                double f = t.devotion * t.zeal;
                t.morale = Math.max(0, Math.min(1.0, t.morale + 0.0009 * f));
                if (f < -0.25 && isNight()) {
                    t.morale = Math.max(0, t.morale - 0.0006);  // nocna trwoga przed gniewem
                }
            }
        }
        for (SacredSite s : sites) {
            s.power -= 0.0012 * dt;
        }
        sites.removeIf(s -> s.power <= 0.02);
    }

    /**
     * Wydzwiek miejsca: >0 ziemia swieta, <0 przeklęta. Uzywane przy wyborze
     * miejsc pod osady i pola - ludzie garna sie do cudow i omijaja zgliszcza.
     */
    public double groundOmen(double x, double y) {
        double sum = 0;
        for (SacredSite s : sites) {
            double d = Math.hypot(s.x - x, s.y - y);
            if (d < 30) {
                sum += (s.holy ? 1 : -1) * s.power * (1.0 - d / 30.0);
            }
        }
        return sum;
    }

    /**
     * Najblizsze miejsce cudu (cel pielgrzymki).
     */
    public SacredSite nearestHolySite(double x, double y, double radius) {
        SacredSite best = null;
        double bd = radius * radius;
        for (SacredSite s : sites) {
            if (!s.holy) {
                continue;
            }
            double dx = s.x - x, dy = s.y - y, d = dx * dx + dy * dy;
            if (d < bd) {
                bd = d;
                best = s;
            }
        }
        return best;
    }

    /**
     * Lud prosi o to, czego naprawde mu brak - a nie o rzeczy przypadkowe.
     * Prosba zyje chwile i gasnie: bog, ktory milczy, gdy dzieci gloduja,
     * przestaje byc bogiem laski.
     */
    private void updatePrayers(double dt) {
        for (int i = prayers.size() - 1; i >= 0; i--) {
            Prayer p = prayers.get(i);
            p.left -= dt;
            if (p.left > 0) {
                continue;
            }
            prayers.remove(i);
            for (Tribe t : tribes) {                        // niewysluchana modlitwa boli
                if (t.id == p.tribeId) {
                    t.devotion = Math.max(-1.0, t.devotion - 0.30 * p.fervour);
                    t.zeal = Math.max(0, t.zeal - 0.10 * p.fervour);
                    addEvent("event.prayer.unheard", t.id, -1);
                }
            }
        }
        prayerTimer -= dt;
        if (prayerTimer > 0) {
            return;
        }
        prayerTimer = 12;
        for (Tribe t : tribes) {
            if (t.granary == null || tribePopulation(t.id) == 0 || t.zeal < 0.15) {
                continue;                                   // niewierzacy nie prosza
            }
            boolean has = false;
            for (Prayer p : prayers) {
                if (p.tribeId == t.id) {
                    has = true;
                    break;
                }
            }
            if (has) {
                continue;                                   // jedna prosba naraz - lud nie targuje sie z bogiem
            }
            Prayer.Kind k = null;
            if (weather == Weather.DROUGHT && cropCountNear(t.homeX, t.homeY, 20) > 0) {
                k = Prayer.Kind.RAIN;
            } else if (sickCount(t.id) >= 3) {
                k = Prayer.Kind.HEAL;
            } else if (t.stock(Resource.FOOD) < 8) {
                k = Prayer.Kind.FOOD;
            } else if (t.threatened || t.routUntil > elapsed) {
                k = Prayer.Kind.PROTECT;
            } else if (seasonalWarmth() < 0.25 && !t.bonfireLit()) {
                k = Prayer.Kind.WARMTH;
            }
            if (k == null) {
                continue;
            }
            prayers.add(new Prayer(k, t.id, t.homeX, t.homeY, 100, Math.min(1.0, 0.4 + t.zeal)));
            addEvent("event.prayer", t.id, -1);
        }
    }

    /**
     * Bog odpowiedzial. Wysluchanie prosby to najsilniejszy akt wiary w calej
     * grze: lud wie, ze zostal uslyszany, i pamieta to dlugo.
     */
    public void answerPrayers(double x, double y, Prayer.Kind kind, double radius) {
        for (int i = prayers.size() - 1; i >= 0; i--) {
            Prayer p = prayers.get(i);
            if (p.kind != kind || Math.hypot(p.x - x, p.y - y) > radius) {
                continue;
            }
            prayers.remove(i);
            for (Tribe t : tribes) {
                if (t.id != p.tribeId) {
                    continue;
                }
                t.devotion = Math.min(1.0, t.devotion + 0.55 * p.fervour);
                t.zeal = Math.min(1.0, t.zeal + 0.35 * p.fervour);
                t.morale = Math.min(1.0, t.morale + 0.18);
                addEvent("event.prayer.answered", t.id, -1);
                markDivine(p.x, p.y, true, 0.9, "event.prayer.answered");   // miejsce cudu zostaje
            }
        }
    }

    /**
     * KORZENIE: ile osada ma powodow, by zostac. Groby przodkow, Pomnik,
     * kapliczka i miejsca cudow trzymaja ludzi mocniej niz jakikolwiek bilans
     * zboza - a swiezo zalozona kolonia nie ma nic, co by ja wiazalo, wiec
     * rusza w droge bez zalu.
     */
    public double roots(Tribe t) {
        double r = 0;
        for (float[] g : graves) {
            if (Math.hypot(g[0] - t.homeX, g[1] - t.homeY) < 45) {
                r += 6;                           // kazdy przodek spoczywajacy tuz obok
            }
        }
        if (t.monument != null) {
            r += 40;                              // cudu sie nie zostawia
        }
        if (t.shrine != null) {
            r += 15;
        }
        r += Math.min(30.0, t.prestige * 0.5);    // slawa osady wiaze z miejscem
        for (SacredSite s : sites) {
            if (s.holy && Math.hypot(s.x - t.homeX, s.y - t.homeY) < 60) {
                r += 25 * s.power;                // ziemia, na ktorej bog okazal laske
            }
        }
        return r;
    }

    /**
     * Ile niedokonczonych chat stoi przy osadzie (limit rownoczesnych placow).
     */
    public int hutSitesNear(double cx, double cy) {
        int n = 0;
        for (Building b : buildings) {
            if (b.type == Building.Type.HUT && b.progress < 1.0
                    && Math.hypot(b.x + 0.5 - cx, b.y + 0.5 - cy) < 40) {
                n++;
            }
        }
        return n;
    }

    /**
     * Kafle, ku ktorym ida juz inni budowniczowie. Plac powstaje dopiero po
     * dojsciu, wiec bez tej listy gridSpot wskazuje to samo wolne miejsce kilku
     * NPC naraz - stad budynki jeden na drugim.
     */
    public java.util.List<int[]> claimedBuildSpots(Npc except) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (Npc n : npcs) {
            if (n == except || n.dead) {
                continue;
            }
            int[] s = n.buildSpotTile();
            if (s != null) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * Kolejne wolne miejsce w szyku plemienia (pierwszy przybyly staje na
     * czele).
     */
    public int nextMusterSlot(Tribe t, Npc self) {
        int n = 0;
        for (Npc o : npcs) {
            if (o != self && !o.dead && o.group == t.id && o.formationSlot >= 0
                    && o.task == Npc.Task.MUSTER) {
                n++;
            }
        }
        return n;
    }

    /**
     * Skrzynka dzwiekow zdarzen (odbiera SimulationAppState) - symulacja
     * zostaje czysta od audio.
     */
    public void sfx(String key) {
        if (pendingSfx != null && pendingSfx.size() < 8) {
            pendingSfx.add(key);
        }
    }

    /**
     * Szczek broni - throttlowany, inaczej bitwa dudni bez przerwy.
     */
    public void combatClash() {
        if (clashTimer <= 0) {
            clashTimer = 0.4 + rng.nextDouble() * 0.5;
            sfx("clash");
        }
    }

    /**
     * Ilu ZYWYCH sojusznikow ma plemie (zrodlo prawdy: macierz relations).
     */
    public int allyCount(int id) {
        int n = 0;
        for (Tribe o : tribes) {
            if (o.id != id && o.granary != null && tribePopulation(o.id) > 0
                    && areAllied(id, o.id)) {
                n++;
            }
        }
        return n;
    }

    /**
     * Czy obie strony maja jeszcze miejsce na kolejne przymierze.
     */
    public boolean canAlly(int a, int b) {
        return allyCount(a) < MAX_ALLIES && allyCount(b) < MAX_ALLIES;
    }

    /**
     * IMPERIALIZM: powyzej progu ludnosciowego osada przestaje szukac
     * przyjaciol i zaczyna szukac lupu - wypowiada wojne slabszym sasiadom.
     * Swiat dostaje naturalny lancuch: rozrost -> ekspansja -> podboj -> danina
     * (Porcja z kapitulacja).
     */
    private void updateConquest(double dt) {
        conquestTimer -= dt;
        if (conquestTimer > 0) {
            return;
        }
        conquestTimer = 45;
        for (Tribe t : tribes) {
            int pop = tribePopulation(t.id);
            if (t.granary == null || pop < CONQUEST_POP || t.routUntil > elapsed
                    || t.peaceUntil > elapsed || t.morale < 0.35) {
                continue;
            }
            Tribe prey = null;
            double best = -1;
            for (Tribe o : tribes) {
                if (o == t || o.granary == null || tribePopulation(o.id) == 0
                        || areAllied(t.id, o.id) || areHostile(t.id, o.id)
                        || o.peaceUntil > elapsed) {
                    continue;
                }
                double d = Math.hypot(o.homeX - t.homeX, o.homeY - t.homeY);
                if (d > 140) {
                    continue;                                   // za daleko na wyprawe
                }
                double weakness = pop - tribePopulation(o.id) - o.fortLevel * 3;
                if (weakness < 5) {
                    continue;                                   // rowny albo silniejszy - nie oplaca sie
                }
                double score = weakness - d * 0.15;             // slaby i blisko kusi najbardziej
                if (score > best) {
                    best = score;
                    prey = o;
                }
            }
            if (prey == null) {
                continue;
            }
            setRel(t.id, prey.id, -2);
            updateThreatened();
            t.morale = Math.min(1.0, t.morale + 0.04);          // duma z wyprawy
            addEvent("event.conquest", t.id, prey.id);
        }
    }
}
