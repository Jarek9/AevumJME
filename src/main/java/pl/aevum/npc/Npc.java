package pl.aevum.npc;

import pl.aevum.sim.*;

import java.util.Random;

/**
 * NPC z utility AI, należący do plemienia. Współpracuje (zbiera surowce do
 * wspólnego magazynu, je i buduje z zapasów plemienia) i konkuruje (atakuje
 * obcych w pobliżu). Ma wiek, zdrowie, umiera i rozmnaża się w obrębie
 * plemienia.
 */
public class Npc implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public enum Need {
        HUNGER, THIRST, ENERGY
    }

    public enum Task {
        NONE, EAT, GRANARY_EAT, FORAGE, DRINK, REST,
        GATHER_WOOD, BUILD_HUT, GATHER_MINERAL, DEPOSIT, FIGHT, RAID, ARM, FORTIFY,
        BUILD_BONFIRE, SOCIALIZE, HUNT, SOW, HARVEST, BUILD_PEN, TAME, TRADE,
        BUILD_HEALER, GATHER_HERB, HEAL, BUILD_WELL,
        BUILD_MILL, MILL_GRAIN, BUILD_BAKERY, BAKE,
        BUILD_FORGE, FORGE_ARM,
        WORSHIP, NURTURE, FISH, BUILD_SHRINE,
        BUILD_LIBRARY, RESEARCH, EXPLORE, BUILD_MONUMENT,
        WARM, WASH, BUILD_WORKSHOP, MAKE_CLOTHES, WANDER, BUILD_MARKET, BUILD_TOWNHALL,
        BUILD_TAVERN, RELAX, DOUSE, PLANT, MOURN, MUSTER, PILGRIM
    }

    public enum Role {
        FARMER, HUNTER, GATHERER, BUILDER, WARRIOR, SCHOLAR, FISHER
    }

    private static final double HUNGER_RATE = 0.010;
    private static final double THIRST_RATE = 0.002;
    private static final double FATIGUE_RATE = 0.012;
    private static final double NEED_THRESHOLD = 0.8;

    private static final double SPEED = 1.4;
    private static final double TURN = 3.0;
    private static final double VISION = 384;
    private static final double REACH = 0.8;
    private static final double DRINK_RANGE = 1.4;

    public static final int HUT_WOOD_COST = 5;
    private static final int WOOD_PER_TREE = 2;
    private static final double BUILD_SPEED = 0.25;
    private static final double REST_SPEED = 0.20;

    private static final double REPRO_COOLDOWN = 30;
    private static final double MATE_RANGE = 25.0;
    private static final int BIRTH_FOOD_COST = 1;  // narodziny zjadaja wspolny zapas - naturalny limit pojemnosci
    public static final int TRIBE_SOFT_CAP = 45;  // mniejsze, samowystarczalne plemiona - rozrost przejmuje kolonizacja
    private static final int TRIBE_MIN = 10;       // do tej wielkosci plemie rosnie bez kosztu (bootstrap)
    private static final int REPRO_FOOD_FLOOR = 6;     // powyzej TRIBE_MIN rozmnazaj sie TYLKO z buforem jedzenia (reszta idzie na budowe i kolonizacje)
    private static final int GRANARY_FOOD_TARGET = 50; // syty NPC odnosi nadwyzke jedzenia do spichlerza az do tego poziomu

    private static final double ATTACK_RANGE = 0.9;
    private static final double THREAT_RANGE = 3.0;
    private static final double DAMAGE = 0.5;
    private static final double HP_REGEN = 0.04;
    private static final int CARRY_CAP = 4;
    private static final double HOME_RADIUS = 300;
    private static final double DEFEND_RADIUS = 25;   // premia z murow tylko REALNIE u siebie
    private static final double WORK_RADIUS = 80;     // zwykle zadania: dalej niz to = wracaj do domu
    private static final double HUNT_RANGE = 2.5; // rzut włócznią (uzbrojony)
    private static final int FIELD_RADIUS = 12;    // jak daleko od domu zakładać pola
    private static final int PEN_WOOD = 3;          // koszt zagrody
    private static final int PEN_CAPACITY = 8;      // ile zwierząt mieści zagroda
    private static final int HEALER_WOOD = 6;       // koszt chaty zielarki
    private static final double HEAL_THRESHOLD = 0.5; // poniżej tylu hp NPC szuka leczenia
    private static final double HEAL_AMOUNT = 0.5;    // ile hp przywraca jedno zioło
    private static final int RAID_AMOUNT = 3;       // ile zabiera za jeden rajd
    private static final int TRADE_GOLD_COST = 2;   // złoto płacone za zakup jedzenia
    private static final int TRADE_AMOUNT = 4;      // ile jedzenia kupuje za jeden raz
    private static final int ARM_WOOD = 2;          // koszt uzbrojenia
    private static final int ARM_STONE = 2;
    private static final int FORT_STONE = 4;        // koszt jednego poziomu fortyfikacji
    private static final int FORT_MAX = 5;
    private static final int MARKET_WOOD = 8;
    private static final int MARKET_STONE = 4;
    private static final int TAVERN_WOOD = 8;
    private static final int TAVERN_STONE = 4;
    private static final double RELAX_THRESHOLD = 1.2;
    private static final double TAVERN_MORALE_GAIN = 0.08;
    private static final double TAVERN_REPRO_BOOST = 0.75; // Mnożnik skracający czas reprodukcji
    private static final int WELL_WOOD = 4;         // koszt studni
    private static final int WELL_STONE = 4;

    public static final int BONFIRE_WOOD = 1;       // koszt ogniska
    private static final double SOCIAL_RATE = 0.03;  // narastanie potrzeby integracji
    private static final double SOCIAL_THRESHOLD = 1.0;
    private static final double MORALE_GAIN = 0.06;  // ile morale dodaje jedno spotkanie

    private static final int MILL_WOOD = 6;     // koszt mlyna
    private static final int MILL_STONE = 4;
    private static final int BAKERY_WOOD = 6;   // koszt piekarni
    private static final int BAKERY_STONE = 3;
    private static final int GRAIN_RESERVE = 4;  // tyle ziarna plemie trzyma na surowo
    private static final int FLOUR_CAP = 6;      // nie produkuj maki ponad ten zapas
    private static final int MILL_BATCH = 3;     // ile ziarna mieli sie za jedna wizyte
    private static final int BAKE_BATCH = 3;     // ile chleba piecze sie za jedna wizyte

    private static final int SHRINE_STONE = 5;          // koszt kapliczki
    private static final double SPIRIT_RATE = 0.02;     // narastanie potrzeby kultu
    private static final double SPIRIT_THRESHOLD = 1.0;
    private static final double MORALE_GAIN_SHRINE = 0.05;
    private static final double CHILD_CARE_RANGE = 8.0;  // jak blisko adult opiekuje sie dzieckiem
    private static final int CHILD_FEED_MIN_FOOD = 2;    // zapas jedzenia, ponizej ktorego nie karmi dzieci
    private static final double FISH_RANGE = 1.4;        // zasieg lowienia z brzegu
    private static final int FISH_FOOD = 2;              // ile jedzenia daje polow
    private static final int LIBRARY_WOOD = 5;           // koszt biblioteki
    private static final int LIBRARY_STONE = 4;
    private static final double RESEARCH_GAIN = 0.02;    // wiedza z badania
    private static final double EXPLORE_GAIN = 0.04;     // wiedza z wyprawy
    public static final int MONUMENT_STONE = 22;         // koszt pomnika: ukoronowanie osady, nie kolejny budynek
    public static final int MONUMENT_GOLD = 8;

    private static final double COLD_RATE_NIGHT = 0.05;  // wychladzanie noca
    private static final double COLD_RATE_DAY = 0.04;    // ogrzewanie za dnia
    private static final double COLD_THRESHOLD = 0.5;    // powyzej - szukaj ciepla
    private static final int WORKSHOP_WOOD = 5;          // koszt warsztatu
    private static final int WORKSHOP_STONE = 2;
    private static final double DIRT_RATE = 0.015;       // tempo brudzenia sie
    private static final double DIRT_THRESHOLD = 0.6;    // powyzej - idz sie umyc
    private static final double DIRT_SICK_THRESHOLD = 0.9; // powyzej - choroba (slabsza regeneracja)

    private static final double SICK_HP_DRAIN = 0.012;     // ubytek zdrowia chorego
    private static final double SICK_RECOVERY = 0.060;     // ~12-18 s choroby (zielarka ma sens)
    private static final double SICK_FROM_DIRT = 0.001;     // szansa zachorowania z brudu/s
    private static final double SICK_CONTAGION = 0.05;     // szansa zarazenia sasiada/s
    private static final double SICK_RANGE = 0.5;          // zasieg zarazania

    public double x, y, heading;
    public final long shapeSeed;
    public int group;       // = tribe.id (kolor/identyfikacja)
    public double age;
    public double hp = 1.0;
    public boolean dead;
    public Task task = Task.NONE;

    public Tribe tribe;
    private final double lifeSpan;
    private final double maturity;
    private final double[] needs = new double[Need.values().length];
    private final int[] inv = new int[Resource.values().length];
    private final Random rng;

    private static final int FORGE_WOOD = 4;     // koszt budowy kuzni
    private static final int FORGE_STONE = 6;
    private static final int FORGE_GOLD = 2;
    private static final int FORGE_ARM_STONE = 3; // koszt wykucia lepszej broni
    private static final int FORGE_ARM_GOLD = 1;

    public final float bravery;        // odwaga: wysoka = walczy do konca; niska = ucieka
    public final float sociability;    // towarzyskosc: jak czesto laknie ogniska
    public final float piety;          // poboznosc: jak czesto pragnie kultu
    public final float curiosity;      // ciekawosc: sklonnosc do wypraw badawczych

    private Building hut;
    private Building site;
    private Flora foodTarget;
    private Animal huntTarget;
    private Animal tameTarget;
    private Crop cropTarget;
    private Flora herbTarget;
    private Tree woodTarget;
    private ResourceNode mineralTarget;
    private Npc combatTarget;
    private double tx, ty;
    private double decisionTimer;
    private double reproCooldown = 15;
    private Tribe raidTribe;
    private double raidCooldown = 10;
    private Tribe tradeTribe;
    private double social;
    public boolean armed;
    public boolean forgedWeapon;  // wykuta bron (kuznia) - mocniejsza niz zwykle uzbrojenie
    private double spirit;
    private Npc childTarget;
    private double cold;
    private double dirt;
    public boolean clothed;
    private static final int GRID_STRIDE = 5;     // skok siatki (szerokie uliczki, luzna wioska)
    private static final int BUILD_CLEARANCE = 3; // min. odstep od innych budowli
    private static final int GRID_SPAN = 7;       // zasieg siatki (7*5=35 kafli maks. od centrum)
    public boolean sick;
    private double spreadTimer;
    private static final double WOLF_FLEE_RANGE = 5.0;
    public Role role;   // moze sie zmienic: osada uczy zawodu, ktorego jej brakuje

    private static final double STARVE_DRAIN = 0.012;   // hp/s przy skrajnym glodzie
    private static final double DEHYDRATE_DRAIN = 0.008; // hp/s przy skrajnym pragnieniu
    private static final double ASSIST_RANGE = 12.0;    // zasieg ruszania na pomoc w walce
    private static final double GUARD_RING = 6.0;       // promien nocnego patrolu woja
    private static final int FISH_SEARCH = 30;          // jak daleko szukac brzegu do lowienia
    public boolean atWork;    // przy celu i wykonuje czynnosc (renderer dobiera poze)
    public boolean carrying;  // niesie ladunek (poza CARRY w drodze)
    private double clothWear;   // zuzycie odzienia; po przekroczeniu progu ubranie sie rozlatuje
    public double exp;   // wprawa w wykonywanym fachu 0..1 (rosnie praca, spada przy zmianie zawodu)
    private int[] sowTarget;   // wybrany kafel pod zagon - trzymany do konca, nie losowany co decyzje
    private int[] buildSpot;                  // wybrany kafel pod budowe - trzymany do konca
    private Building.Type buildSpotType;      // dla jakiego budynku zostal wybrany
    private static final int KEEP_FOOD = 1;   // ile jedzenia NPC nosi przy sobie (reszta do magazynu)
    public int formationSlot = -1;   // miejsce w szyku (rzad i szereg) - oddzial zamiast tlumu
    private static final double HELD_MAX = 110;   // po tylu sekundach zadanie bez skutku wolno porzucic
    private static final int STONE_PER_TRIP = 3;  // urobek z jednego uderzenia w zloze
    private static final int GOLD_PER_TRIP = 2;
    private transient Task held;                  // zadanie z poprzedniej chwili i jak dlugo trwa
    private transient double heldFor;

    public boolean defendingHome() {
        return distHome() < DEFEND_RADIUS;
    }

    public int tribeFort() {
        return tribe.fortLevel;
    }

    public Npc(double x, double y, Tribe tribe, Random rng) {
        this(x, y, tribe, rng,
                0.2f + rng.nextFloat() * 0.8f,
                0.5f + rng.nextFloat(),
                0.5f + rng.nextFloat(),
                0.5f + rng.nextFloat());
    }

    /**
     * Dziecko dziedziczy usrednione cechy rodzicow z mutacja - rody nabieraja
     * charakteru.
     */
    public Npc(double x, double y, Tribe tribe, Random rng, Npc pa, Npc pb) {
        this(x, y, tribe, rng,
                inherit(pa.bravery, pb.bravery, rng, 0.2f, 1.0f),
                inherit(pa.sociability, pb.sociability, rng, 0.5f, 1.5f),
                inherit(pa.piety, pb.piety, rng, 0.5f, 1.5f),
                inherit(pa.curiosity, pb.curiosity, rng, 0.5f, 1.5f));
    }

    private Npc(double x, double y, Tribe tribe, Random rng,
            float bravery, float sociability, float piety, float curiosity) {
        this.x = x;
        this.y = y;
        this.tx = x;
        this.ty = y;
        this.tribe = tribe;
        this.group = tribe.id;
        this.rng = rng;
        this.heading = rng.nextDouble() * Math.PI * 2;
        this.shapeSeed = rng.nextLong();
        this.lifeSpan = 6000 + rng.nextDouble() * 1200;
        this.maturity = 45 + rng.nextDouble() * 15;
        this.bravery = bravery;
        this.sociability = sociability;
        this.piety = piety;
        this.curiosity = curiosity;
        this.role = pickRole(rng);   // rola liczona z JUZ przypisanych cech -> dziedziczy sie sklonnosc
    }

    private static float inherit(float a, float b, Random rng, float lo, float hi) {
        float v = (a + b) * 0.5f + (rng.nextFloat() - 0.5f) * 0.2f;  // srednia rodzicow +/- mutacja
        return Math.max(lo, Math.min(hi, v));
    }

    public double need(Need n) {
        return needs[n.ordinal()];
    }

    public boolean adult() {
        return age >= maturity;
    }

    public void update(double dt, Simulation sim) {
        if (dead) {
            return;
        }
        age += dt;
        if (age >= lifeSpan || hp <= 0) {
            dead = true;
            if (site != null && site.progress < 1.0) {
                int[] c = siteCost(site.type);   // material z placu wraca do spichlerza
                tribe.deposit(Resource.WOOD, c[0]);
                tribe.deposit(Resource.STONE, c[1]);
                tribe.deposit(Resource.GOLD, c[2]);
                sim.removeBuilding(site);        // nie zostawiaj szkieletu
            }

            // NOWOŚĆ: Jeśli NPC miało chatę, oddaj ją plemieniu
            if (hut != null) {
                tribe.freeHuts.add(hut);
                hut = null; // Zerwij powiązanie
            }
            return;
        }

        double restMul = (task == Task.REST) ? 0.3 : 1.0;  // sen spowalnia metabolizm - noc nie drenuje spichlerza

        // Dzieci głodnieją i pragną wolniej niż dorośli (łatwiej je utrzymać przy życiu)
        double hungerMul = adult() ? 1.0 : 0.65;
        double thirstMul = adult() ? 1.0 : 0.70;

        // Ekstremalna pogoda zwiększa zapotrzebowanie na jedzenie (utrata ciepła)
        double weatherHungerMod = 1.0;
        if (sim.weather == Simulation.Weather.BLIZZARD) {
            weatherHungerMod = 1.4;
        } else if (sim.weather == Simulation.Weather.RAIN) {
            weatherHungerMod = 1.15;
        }

        needs[Need.HUNGER.ordinal()] = clamp01(needs[Need.HUNGER.ordinal()] + HUNGER_RATE * restMul * hungerMul * weatherHungerMod * dt);
        needs[Need.THIRST.ordinal()] = clamp01(needs[Need.THIRST.ordinal()] + THIRST_RATE * restMul * thirstMul * dt);
        if (task != Task.REST) {
            needs[Need.ENERGY.ordinal()] = clamp01(needs[Need.ENERGY.ordinal()] + FATIGUE_RATE * dt);
        }
        reproCooldown -= dt;
        raidCooldown -= dt;
        social += SOCIAL_RATE * sociability * dt;   // towarzyscy czesciej szukaja ogniska
        spirit += SPIRIT_RATE * piety * dt;          // pobozni czesciej oddaja czesc
        double coldRate;
        if (sim.isNight()) {
            coldRate = COLD_RATE_NIGHT * sim.coldMul();        // zimne noce, zwlaszcza zima
        } else {
            coldRate = -COLD_RATE_DAY / Math.max(0.5, sim.coldMul());        // zima: dnie grzeja slabiej
        }
        coldRate *= (clothed ? 0.5 : 1.0);
        cold = clamp01(cold + coldRate * dt);
        dirt = clamp01(dirt + DIRT_RATE * dt);
        if (atWork && adult() && getRoleAffinity(task, role) >= 2.0) {
            exp = Math.min(1.0, exp + 0.0035 * dt);   // ~5 min pracy w fachu = pelna wprawa
        }
        if (clothed) {                       // odzienie niszczy sie od pracy i pogody
            clothWear += dt * (sim.weather == Simulation.Weather.BLIZZARD ? 1.6 : 1.0);
            if (clothWear > 420) {           // ~7 min swiata: mniej wiecej rok w cyklu por roku
                clothed = false;
                clothWear = 0;
            }
        }
        if (sick) {
            hp = Math.max(0.0, hp - SICK_HP_DRAIN * dt);
            double recover = SICK_RECOVERY * (1.2 - dirt) * (1.2 - cold) * (1.2 - needs[Need.HUNGER.ordinal()]);

            // Technologia HERBALISM daje +10% do szansy na wyleczenie
            Tribe myTribe = sim.getTribeById(group);
            if (myTribe != null) {
                recover *= myTribe.healthBonus();
                // KWARANTANNA: Izolacja chorych drastycznie zwiększa szansę na wyzdrowienie
                if (myTribe.quarantineActive) {
                    recover *= 5.0;
                    spreadTimer -= dt; // Częstsze sprawdzanie pozwala szybciej wyjść z blokady
                }
            }
            if (rng.nextDouble() < recover * dt) {
                sick = false; // czystosc, cieplo, sytosc i ziololecznictwo leczą
            }
            spreadTimer -= dt;
            if (spreadTimer <= 0) {
                spreadTimer = 1.0;
                Npc near = nearestHealthyTribemate(sim, SICK_RANGE);
                if (near != null && rng.nextDouble() < SICK_CONTAGION) {
                    near.sick = true; // zarazenie
                }
            }
        } else if (dirt > 0.6 && rng.nextDouble() < SICK_FROM_DIRT * dirt * dt) {
            sick = true; // zachorowanie z braku higieny
        }
        double healthFactor = 1.0;
        if (cold > 0.85) {
            healthFactor *= 0.5;                  // wychlodzenie
        }
        if (dirt > DIRT_SICK_THRESHOLD) {
            healthFactor *= 0.5;   // choroba z braku higieny
        }
        if (task != Task.FIGHT) {
            hp = Math.min(1.0, hp + HP_REGEN * (0.5 + tribe.morale) * healthFactor * dt);
        }
        if (cold > 0.92 || dirt > 0.9) {
            hp = Math.max(0.0, hp - 0.01 * dt); // skrajne zimno/brud szkodzi
        }
        decisionTimer -= dt;
        if (needs[Need.HUNGER.ordinal()] >= 0.98) {
            hp = Math.max(0.0, hp - STARVE_DRAIN * dt);   // smierc glodowa - jedzenie ma stawke
        }
        if (needs[Need.THIRST.ordinal()] >= 0.98) {
            hp = Math.max(0.0, hp - DEHYDRATE_DRAIN * dt);
        }
        heldFor = task == held ? heldFor + dt : 0;
        held = task;
        if (task == Task.NONE || decisionTimer <= 0) {
            decide(sim);
            decisionTimer = 0.5 + rng.nextDouble() * 0.5;
        }
        act(dt, sim);
        tryReproduce(sim);
    }

    private void decide(Simulation sim) {
        // 0. KWARANTANNA: wioska zamknieta - NPC nie wychodza poza osade, ale MUSZA
        // jesc, pic, spac i leczyc sie (dotad blokada obejmowala takze potrzeby,
        // wiec zamknieta osada umierala z glodu przy pelnym spichlerzu).
        if (tribe.quarantineActive) {
            Need q = mostUrgent();
            if (q != null && needs[q.ordinal()] >= 0.55) {
                handleUrgentNeeds(sim, q);          // spichlerz, studnia, chata - wszystko w osadzie
                return;
            }
            if ((hp < HEAL_THRESHOLD || sick) && tribe.healer != null && tribe.stock(Resource.HERB) > 0) {
                task = Task.HEAL;                   // zielarka pracuje wlasnie w kwarantannie
                targetBuilding(tribe.healer);
                return;
            }
            task = Task.WANDER;                     // reszta czasu: krazenie blisko centrum
            double ang = rng.nextDouble() * Math.PI * 2;
            double radius = 4.0 + rng.nextDouble() * 6.0;
            tx = tribe.homeX + Math.cos(ang) * radius;
            ty = tribe.homeY + Math.sin(ang) * radius;
            return;
        }
        
        // NIOSE NADWYZKE -> ODLOZ JA. Warunek na surplus(), nie carry(): przy carry()
        // NPC z 2-4 jedzenia deponowal zero i wracal tu w kolko, na zawsze
        if (tribe.granary != null && surplus() >= 2 && needs[Need.HUNGER.ordinal()] < 0.75) {
            task = Task.DEPOSIT;
            targetBuilding(tribe.granary);
            return;
        }

        // 1. zagrożenie: obcy w pobliżu -> walka albo (tchorz) ucieczka do domu
        Npc enemy = sim.nearestEnemy(this, THREAT_RANGE);
        if (enemy != null) {
            if (hp < 0.4f && bravery < 0.4f) {
                task = Task.WANDER;
                tx = tribe.homeX;
                ty = tribe.homeY;
                return;
            }
            combatTarget = enemy;
            task = Task.FIGHT;
            return;
        }

        // 1b. ranny -> lecz się ziołami u zielarki
        if ((hp < HEAL_THRESHOLD || sick) && tribe.healer != null && tribe.stock(Resource.HERB) > 0) {
            task = Task.HEAL;
            targetBuilding(tribe.healer);
            return;
        }

        // 1c. zimno -> szukaj ciepła (ognisko, schronienie)
        if (cold >= COLD_THRESHOLD) {
            if (tribe.bonfireLit()) {          // wygasle ognisko nie grzeje - szukaj schronienia
                task = Task.WARM;
                targetBuilding(tribe.bonfire);
                return;
            }
            // NAPRAWIONE: Najpierw sprawdź własną chatę, a jak nie ma, to spróbuj zająć opuszczoną!
            if (hutNearHome() || claimFreeHut()) {
                task = Task.REST;
                targetBuilding(hut);
                return;
            }
            if (cold > 0.8) {            // ani ognia, ani dachu: przeczekaj mroz w centrum osady
                task = Task.REST;        // odpoczynek sam zbija wychlodzenie
                tx = tribe.homeX;
                ty = tribe.homeY;
                return;
            }
        }

        // 1d. drapieznik w poblizu -> ucieczka OD NIEGO
        Animal predator = sim.nearestThreatAnimal(x, y, WOLF_FLEE_RANGE);
        if (predator != null) {
            // Wektor ucieczki: odpychaj od wilka
            double dx = x - predator.x;
            double dy = y - predator.y;
            double distToPred = Math.hypot(dx, dy);

            if (distToPred > 0.1) {
                // Normalizuj i pomnóż by uciec kawałek dalej (np. 10 kratek)
                tx = x + (dx / distToPred) * 10.0;
                ty = y + (dy / distToPred) * 10.0;
            } else {
                tx = tribe.homeX; // Ostateczność
                ty = tribe.homeY;
            }
            task = Task.WANDER;
            return;
        }

        // 1d2. OGIEN W POBLIZU -> uciekaj od plomieni (chyba ze wlasnie go gasisz)
        float[] blaze = task == Task.DOUSE ? null : sim.nearestFire(x, y, 6.0);
        if (blaze != null) {
            double fdx = x - blaze[0], fdy = y - blaze[1];
            double fd = Math.hypot(fdx, fdy);
            if (fd > 0.1) {
                tx = x + (fdx / fd) * 9.0;
                ty = y + (fdy / fd) * 9.0;
            } else {
                tx = tribe.homeX;
                ty = tribe.homeY;
            }
            task = Task.WANDER;
            return;
        }
        // 1d3. ROZSYPKA: oddzial zalamal sie - w nogi, do domu, bez ogladania sie za siebie
        if (tribe.routUntil > sim.elapsed && armed && adult()) {
            combatTarget = null;
            raidTribe = null;
            task = Task.WANDER;
            tx = tribe.homeX;
            ty = tribe.homeY;
            return;
        }

        // 1e. wspolplemieniec walczy w poblizu -> odwazni ruszaja na pomoc
        if (adult() && bravery > 0.35) {
            Npc ally = fightingTribemate(sim, ASSIST_RANGE);
            if (ally != null && ally.combatTarget != null && !ally.combatTarget.dead) {
                combatTarget = ally.combatTarget;
                task = Task.FIGHT;
                return;
            }
        }

        // 2. najpilniejsza potrzeba (tylko przy naprawdę wysokim poziomie - żeby nie przerywać pracy)
        Need urgent = mostUrgent();
        // kto jest juz w drodze po cos, dochodzi, zanim zawroci: zmeczenie nie szkodzi, glod dopiero od 0.98
        double patience = heldFor > 4 && heldFor < HELD_MAX && stillWorthIt(sim) ? (urgent == Need.ENERGY ? 0.95 : 0.86) : 0.75;
        if (urgent != null && needs[urgent.ordinal()] >= patience) {
            handleUrgentNeeds(sim, urgent);
            return;
        }

        // 2b. RYTM DOBOWY: noca wioska spi - z wyjatkiem wojow, ktorzy patroluja osade.
        // Spiacy sa latwym lupem wilkow (nearestVulnerableNpc), wiec noc ma dramaturgie.
        if (sim.isNight()) {
            if (role == Role.WARRIOR && adult()) {
                task = Task.WANDER;                    // patrol: krazenie wokol domu
                double ang = rng.nextDouble() * Math.PI * 2;
                tx = tribe.homeX + Math.cos(ang) * GUARD_RING;
                ty = tribe.homeY + Math.sin(ang) * GUARD_RING;
                return;
            }
            if (needs[Need.HUNGER.ordinal()] > 0.55 && tribe.granary != null
                    && (tribe.stock(Resource.FOOD) > 0 || tribe.stock(Resource.BREAD) > 0)) {
                task = Task.GRANARY_EAT;               // kolacja przed snem - potem spi do rana
                targetBuilding(tribe.granary);
                return;
            }
            task = Task.REST;
            if (hutNearHome()) {
                targetBuilding(hut);
            } else if (tribe.bonfire != null) {
                targetBuilding(tribe.bonfire);
            } else {
                tx = tribe.homeX;
                ty = tribe.homeY;
            }
            return;
        }

        // 3. Odloz nadmiar do magazynu. Syty NPC znosi nadwyzke jedzenia; przy PUSTYM spichlerzu
        // (< 4) odnosi nawet ostatnia sztuke. Jesienia i zima cel rosnie o polowe (zapasy na mrozy).
        int foodTarget = GRANARY_FOOD_TARGET
                + (sim.seasonalWarmth() < 0.5 ? GRANARY_FOOD_TARGET / 2 : 0);
        boolean lowStock = tribe.granary != null && tribe.stock(Resource.FOOD) < 4
                && inv[Resource.FOOD.ordinal()] >= 2 && needs[Need.HUNGER.ordinal()] < 0.4;
        boolean stockFood = tribe.granary != null && inv[Resource.FOOD.ordinal()] > 1
                && needs[Need.HUNGER.ordinal()] < 0.5 && tribe.stock(Resource.FOOD) < foodTarget;
        boolean stockMaterials = tribe.granary != null
                && (inv[Resource.WOOD.ordinal()] >= 2 || inv[Resource.STONE.ordinal()] >= 2
                || inv[Resource.GOLD.ordinal()] > 0 || inv[Resource.SAND.ordinal()] > 0
                || inv[Resource.HERB.ordinal()] > 0);   // ziola do magazynu: bez nich zielarka nie leczy
        if (tribe.granary != null && surplus() > 0
                && (carry() >= CARRY_CAP || stockFood || stockMaterials || lowStock)) {
            task = Task.DEPOSIT;
            targetBuilding(tribe.granary);
            return;
        }

        // 3a. RAZ WYBRANA ROBOTE SIE KONCZY. Bez tego decyzja co pol sekundy zawracala kazdego z drogi:
        // na kilkanascie tysiecy wypraw po kamien udawalo sie kilkadziesiat. Glod, mroz, wrog, wilk,
        // ogien i noc maja pierwszenstwo (wyzej); brud tylko wtedy, gdy zaczyna szkodzic.
        if (heldFor < HELD_MAX && dirt < 0.88 && stillWorthIt(sim)) {
            return;
        }

        // 3b. RYBAK: zawod, nie odruch ratunkowy - gdy magazyn ponizej celu, lowi u najblizszej wody.
        // Petla: polow -> (sekcja 3) depozyt -> polow. Osada nadmorska zyskuje stale zrodlo jedzenia.
        if (role == Role.FISHER && adult() && tribe.granary != null && !sim.waterFrozen()
                && tribe.stock(Resource.FOOD) < foodTarget
                && inv[Resource.FOOD.ordinal()] < CARRY_CAP) {
            int[] w = sim.nearestWater((int) Math.round(x), (int) Math.round(y), FISH_SEARCH);
            if (w != null) {
                task = Task.FISH;
                tx = w[0];
                ty = w[1];
                return;
            }
        }

        // 4. Osobiste timery (socjalizacja, wiara, opieka nad dziećmi)
        if (social >= SOCIAL_THRESHOLD && (tribe.tavern != null || tribe.bonfire != null)) {
            // gdzie spedzic wieczor: towarzyscy ciagna do karczmy, reszta pod ogniska
            boolean pub = tribe.tavern != null
                    && (tribe.bonfire == null || rng.nextDouble() < 0.25 + 0.3 * sociability);
            if (pub) {
                task = Task.RELAX;
                targetBuilding(tribe.tavern);
            } else {
                task = Task.SOCIALIZE;
                targetBuilding(tribe.bonfire);
            }
            return;
        }
        if (adult() && needs[Need.HUNGER.ordinal()] < 0.5 && needs[Need.THIRST.ordinal()] < 0.5
                && tribe.granary != null && tribe.stock(Resource.FOOD) > CHILD_FEED_MIN_FOOD) {
            Npc child = nearestNeedyChild(sim, CHILD_CARE_RANGE);
            if (child != null) {
                childTarget = child;
                task = Task.NURTURE;
                return;
            }
        }
        if (tribe.shrine != null && spirit >= SPIRIT_THRESHOLD) {
            task = Task.WORSHIP;
            targetBuilding(tribe.shrine);
            return;
        }

        // 5. Higiena
        if (dirt >= DIRT_THRESHOLD) {
            // NOWOŚĆ: Najpierw korzystaj ze studni w osadzie!
            if (tribe.well != null) {
                task = Task.WASH;
                targetBuilding(tribe.well);
                return;
            }
            // Brak studni? Idz do naturalnego zbiornika (cap promienia - pelny skan VISION byl za drogi)
            int[] w = sim.nearestWater((int) Math.round(x), (int) Math.round(y), 60);
            if (w != null) {
                task = Task.WASH;
                tx = w[0];
                ty = w[1];
                return;
            }
        }

        // 6. Dokoncz rozpoczety plac budowy (dowolnego typu) - o ile osada sie nie wyniosla
        if (site != null) {
            if (Math.hypot(site.x + 0.5 - tribe.homeX, site.y + 0.5 - tribe.homeY) > 40) {
                int[] c = siteCost(site.type);       // migracja: porzuc plac, material wraca
                tribe.deposit(Resource.WOOD, c[0]);
                tribe.deposit(Resource.STONE, c[1]);
                tribe.deposit(Resource.GOLD, c[2]);
                sim.removeBuilding(site);
                site = null;
            } else {
                task = taskForType(site.type);
                targetBuilding(site);
                return;
            }
        }

        // 7. Zarządzanie terytorium (Zamiast niewidzialnej ściany)
        if (distHome() > WORK_RADIUS) {
            // Zadania "ekspedycyjne" mają zielone światło na wyjście poza osadę!
            boolean isExpedition = (task == Task.GATHER_MINERAL
                    || task == Task.HUNT
                    || task == Task.RAID
                    || task == Task.EXPLORE
                    || task == Task.TRADE
                    || task == Task.TAME);

            if (!isExpedition) {
                // Zwykłe zadania (zbieractwo drewna, jedzenia) wymagają powrotu
                task = Task.WANDER;
                tx = tribe.homeX;
                ty = tribe.homeY;
                return;
            }
            // Jeśli to ekspedycja -> ignoruj granicę i idź dalej! (nic nie robimy)
        }

        // =====================================================================
        // PRZEŁOMOWY ALGORYTM: LICYTACJA ZLECEŃ PLEMIONY (JOB BOARD BIDDING)
        // =====================================================================
        // Zlecenie, ktorego akurat nie da sie wykonac (nic nie dojrzalo, brak zwierzyny), nie moze
        // zatrzymac czlowieka w miejscu: bierze nastepne w kolejnosci.
        TribeJob[] refused = new TribeJob[5];
        for (int attempt = 0; attempt < refused.length; attempt++) {
            TribeJob bestJob = null;
            double bestScore = -Double.MAX_VALUE;
            // Iterujemy currentJobs WPROST - getAvailableJobs alokowalo nowa liste przy kazdej
            // decyzji kazdego NPC. Rezerwacje NIE sa czyszczone: zlecenia zyja max 1 s
            // (generateJobs robi clear()), a kasowanie tutaj psulo koordynacje osady.
            for (TribeJob job : tribe.currentJobs) {
                if (job.claimed || isIn(refused, job)) {
                    continue;
                }
                double score = job.priority;

                // Mnożnik Roli - kluczowy przełom! Wojownik nie buduje, Rolnik nie kuje mieczów.
                score *= getRoleAffinity(job.task, this.role);
                // Charakter: odwazni ciagna do miecza, ciekawscy do wypraw, towarzyscy do handlu
                score *= traitAffinity(job.task);
                // Kary za odległość
                double dist = Math.hypot(x - job.targetX, y - job.targetY);
                score -= dist * 0.05;

                // Kary za głód i zmęczenie (łagodniejsze, żeby NPC-e nie porzucały pracy przy lekkim głodzie)
                score -= (needs[Need.HUNGER.ordinal()] + needs[Need.ENERGY.ordinal()]) * 4.0;

                // Dodatkowy bonus za zadania związane z produkcją jedzenia, gdy plemię ma mało zapasów
                if (job.task == Task.HARVEST || job.task == Task.SOW || job.task == Task.FORAGE) {
                    if (tribe.stock(Resource.FOOD) < 8) {
                        score += 15.0; // silny priorytet jedzenia gdy go brakuje
                    }
                }

                // Delikatna losowość, by NPC nie myślały jak maszyny
                score += rng.nextDouble() * 5.0;

                if (score > bestScore) {
                    bestScore = score;
                    bestJob = job;
                }
            }

            if (bestJob == null) {
                break;
            }
            bestJob.claimed = true; // Rezerwacja!
            assignTargetFromJob(bestJob, sim);
            if (task != Task.NONE) {
                return;
            }
            refused[attempt] = bestJob;
            bestJob.claimed = forNobody(bestJob.task);   // czego nie ma w okolicy, tego nie znajdzie i sasiad
        }

        // =====================================================================
        // AWARYJNY SYSTEM BUDOWY (FALLBACK)
        // Jeśli NPC nie ma zleceń, niech sprawdzi, czy nie może czegoś dobudować
        // =====================================================================
        if (adult() && tribe.granary != null) {
            if (tribe.bonfire == null && tribe.stock(Resource.WOOD) >= BONFIRE_WOOD) {
                int[] spot = bonfireSpot(sim);
                if (spot != null) {
                    task = Task.BUILD_BONFIRE;
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                    return;
                }
            }
            if (tribe.well == null && tribe.stock(Resource.WOOD) >= WELL_WOOD && tribe.stock(Resource.STONE) >= WELL_STONE) {
                int[] spot = wellSpot(sim);
                if (spot != null) {
                    task = Task.BUILD_WELL;
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                    return;
                }
            }
            if (tribe.healer == null && tribe.stock(Resource.WOOD) >= HEALER_WOOD) {
                int[] spot = healerSpot(sim);
                if (spot != null) {
                    task = Task.BUILD_HEALER;
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                    return;
                }
            }
            if (tribe.pen == null && tribe.stock(Resource.WOOD) >= PEN_WOOD) {
                int[] spot = penSpot(sim);
                if (spot != null) {
                    task = Task.BUILD_PEN;
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                    return;
                }
            }
        }

        // Ostateczność: Brak zleceń. Nie błądź po lesie, kręć się w centrum wioski.
        task = Task.WANDER;
        if (tribe.granary != null) {
            // Idź powoli w okolice spichlerza/ogniska. Wygląda to naturalnie 
            // (jak ludzie czekający na przydział pracy) i trzyma NPC blisko domu.
            double ang = rng.nextDouble() * Math.PI * 2;
            double radius = 2.0 + rng.nextDouble() * 4.0; // promień 2-6 kratek od centrum
            tx = tribe.homeX + Math.cos(ang) * radius;
            ty = tribe.homeY + Math.sin(ang) * radius;
        } else {
            // Tylko na samym początku gry (zanim jest spichlerz) pozwól im się rozejrzeć
            pickWander(sim);
        }
    }

    private static boolean isIn(TribeJob[] some, TribeJob job) {
        for (TribeJob j : some) {
            if (j == job) {
                return true;
            }
        }
        return false;
    }

    /** Czy niemoznosc wykonania zlecenia dotyczy calej osady, a nie tylko tego czlowieka. */
    private static boolean forNobody(Task t) {
        return switch (t) {
            case HARVEST, SOW, TAME, GATHER_HERB, FORAGE, DOUSE, MOURN, PILGRIM -> true;
            default -> false;
        };
    }

    /** Czy rozpoczete zadanie nadal ma cel, do ktorego warto dojsc. */
    private boolean stillWorthIt(Simulation sim) {
        return switch (task) {
            case GATHER_WOOD -> woodTarget != null && !woodTarget.dead;
            case GATHER_MINERAL -> mineralTarget != null && !mineralTarget.depleted;
            case GATHER_HERB -> herbTarget != null && !herbTarget.dead;
            case FORAGE -> foodTarget != null && !foodTarget.dead;
            case HUNT -> huntTarget != null && !huntTarget.dead;
            case TAME -> tameTarget != null && !tameTarget.dead;
            case HARVEST -> cropTarget != null && !cropTarget.dead && cropTarget.mature();
            case SOW -> sowTarget != null && !sim.cropAt(sowTarget[0], sowTarget[1]);
            case TRADE -> tradeTribe != null && tradeTribe.granary != null;
            case MILL_GRAIN -> tribe.mill != null;
            case BAKE -> tribe.bakery != null;
            case MAKE_CLOTHES -> tribe.workshop != null;
            case RESEARCH -> tribe.library != null;
            case FORGE_ARM -> tribe.forge != null;
            case ARM, FORTIFY -> tribe.granary != null;
            case EXPLORE -> true;
            default -> {
                // W drodze na plac: kafel juz wybrany. Rozpoczety plac (site) prowadzi sekcja 6.
                Building.Type bt = typeForTask(task);
                yield bt != null && site == null && buildSpot != null && buildSpotType == bt
                        && (bt == Building.Type.HUT || slotOf(bt) == null);
            }
        };
    }

    // Nowa metoda: Obsługa krytycznych potrzeb bez zleceń
    private void handleUrgentNeeds(Simulation sim, Need urgent) {
        switch (urgent) {
            case HUNGER -> {
                if (inv[Resource.FOOD.ordinal()] > 0) {
                    task = Task.EAT;
                } else if (tribe.granary != null && (tribe.stock(Resource.FOOD) > 3 || tribe.stock(Resource.BREAD) > 0)) {
                    // Jedz z spichlerza tylko gdy jest sensowny zapas (unikamy ciągłego biegania)
                    task = Task.GRANARY_EAT;
                    targetBuilding(tribe.granary);
                } else {
                    foodTarget = sim.nearestForage(x, y, VISION);
                    if (foodTarget != null) {
                        task = Task.FORAGE;
                    } else {
                        int[] w = sim.waterFrozen() ? null
                                : sim.nearestWater((int) Math.round(x), (int) Math.round(y), FISH_SEARCH);
                        if (w != null) {
                            task = Task.FISH;          // ozywiamy martwy Task.FISH - ratunek znad wody
                            tx = w[0];
                            ty = w[1];
                        } else {
                            task = Task.WANDER;      // nie ma runa ani ryb - wracaj do osady
                            tx = tribe.homeX;        // (pusty else zostawial stare zadanie
                            ty = tribe.homeY;        //  i glodny NPC pracowal do smierci)
                        }
                    }
                }
            }
            case THIRST -> {
                // NOWOŚĆ: Najpierw sprawdź studnię (bezpieczna, w osadzie)
                if (tribe.well != null) {
                    task = Task.DRINK;
                    targetBuilding(tribe.well);
                } else {
                    // Brak studni? Szukaj naturalnej wody szerzej (skan jest teraz tani)
                    int[] w = sim.nearestWater((int) Math.round(x), (int) Math.round(y), 60);
                    if (w != null) {
                        task = Task.DRINK;
                        tx = w[0];
                        ty = w[1];
                    } else {
                        task = Task.WANDER;   // sucha okolica: wracaj do osady (tam powstanie studnia)
                        tx = tribe.homeX;
                        ty = tribe.homeY;
                    }
                }
            }
            case ENERGY -> {
                // NAPRAWIONE: Przejmij chatę, jeśli jesteś zmęczony, a nie masz własnej
                if (hutNearHome() || claimFreeHut()) {
                    task = Task.REST;
                    targetBuilding(hut);
                } else {
                    task = Task.REST;
                    tx = tribe.homeX;
                    ty = tribe.homeY;
                }
            }
        }
    }

    // Nowa metoda: Dopasowanie Roli do Zadania
    private double getRoleAffinity(Task task, Role role) {
        if (role == Role.WARRIOR) {
            if (task == Task.FIGHT || task == Task.RAID || task == Task.FORTIFY || task == Task.ARM || task == Task.FORGE_ARM || task == Task.BUILD_FORGE) {
                return 3.0;
            }
            return 0.8;
        }
        if (role == Role.HUNTER) {
            if (task == Task.HUNT) {
                return 3.0;
            }
            if (task == Task.FORAGE) {
                return 1.5;
            }
            return 1.0; // Zmiana: Hunter może zbierać drewno bez kary
        }
        if (role == Role.GATHERER) {
            if (task == Task.GATHER_WOOD || task == Task.GATHER_MINERAL || task == Task.GATHER_HERB) {
                return 3.0;
            }
            return 1.0;
        }
        if (role == Role.FARMER) {
            if (task == Task.HARVEST || task == Task.SOW) {
                return 3.0;
            }
            if (task == Task.MILL_GRAIN || task == Task.BAKE) {
                return 2.0;
            }
            return 1.0;
        }
        if (role == Role.BUILDER) {
            if (task.name().startsWith("BUILD_")) {
                return 3.0;
            }
            return 1.0; // Zmiana: Builder może zbierać drewno bez kary
        }
        if (role == Role.SCHOLAR) {
            if (task == Task.RESEARCH || task == Task.EXPLORE || task == Task.BUILD_LIBRARY) {
                return 3.0;
            }
            return 0.8;
        }
        if (role == Role.FISHER) {
            if (task == Task.FORAGE) {
                return 1.4;   // rybak zna jadalne runo nadbrzezne
            }
            if (task == Task.HUNT) {
                return 0.6;   // ...ale nie poluje
            }
            return 0.9;
        }
        if (task == Task.BUILD_BONFIRE || task == Task.BUILD_WELL || task == Task.BUILD_HEALER || task == Task.BUILD_PEN || task == Task.BUILD_MARKET) {
            return 3.0;
            // Dajemy 3.0, a nie 2.0! Dlaczego? Patrz wyjaśnienie poniżej.
        }
        return 1.0; // Domyślna wartość dla zadań "neutralnych"
    }

    // Nowa metoda: Zamiana Zlecenia na konkretne zmienne dla metody act()
    private void assignTargetFromJob(TribeJob job, Simulation sim) {
        this.task = job.task;
        this.tx = job.targetX;
        this.ty = job.targetY;

        Building.Type bt = typeForTask(job.task);   // ODBUDOWA: uszkodzona budowla zamiast nowej
        if (bt != null) {
            Building dmg = slotOf(bt);
            if (dmg != null && dmg.progress < 1.0) {
                site = dmg;                          // buildAct dokonczy bez ponownego kosztu
                targetBuilding(dmg);
                return;
            }
        }

        // CEL BUDOWY MUSI BYC STALY: hutSpot/wellSpot/millSpot losuja kafel przy kazdej
        // decyzji - budowniczy gonil za wciaz nowym miejscem i nigdy nie doszedl na plac
        Building.Type pinType = typeForTask(job.task);
        if (pinType == null) {
            buildSpot = null;                         // zadanie niebudowlane - zwolnij rezerwacje
            buildSpotType = null;
        }
        if (pinType != null) {
            if (buildSpot != null && buildSpotType != pinType) {
                buildSpot = null;                     // zmiana zadania - stary kafel niewazny
            }
            if (buildSpot != null) {
                tx = buildSpot[0] + 0.5;
                ty = buildSpot[1] + 0.5;
                return;                               // trzymamy kurs na raz wybrane miejsce
            }
        }

        switch (job.task) {
            case GATHER_WOOD -> {
                woodTarget = sim.nearestTree(x, y, 60);
                if (woodTarget == null) {
                    // bor moze byc daleko: lepiej dluga wyprawa niz osada bez drewna
                    woodTarget = sim.nearestTree(tribe.homeX, tribe.homeY, 160);
                }
                if (woodTarget == null) {
                    task = Task.NONE;
                }
            }
            case GATHER_MINERAL -> {
                // SZUKAJ TEGO, CZEGO BRAKUJE. Dotad warunek "zlota < 5" byl spelniony
                // niemal zawsze, wiec KAZDY gornik szedl po zloto, a kamien lezal odlogiem
                // (log: zloto roslo 0->7, kamien staly 0 przez cala partie).
                mineralTarget = null;
                boolean needStone = tribe.stock(Resource.STONE) < (tribe.saving ? MONUMENT_STONE : 12);
                boolean needGold = tribe.stock(Resource.GOLD) < (tribe.saving ? MONUMENT_GOLD : 6);
                // NAJPIERW BLISKO: przy 160 gornik zawracal z glodu, zanim dotarl
                // (drewno przy promieniu 60 dochodzi do 41 sztuk - krotkie trasy dzialaja)
                if (needStone && (!needGold || rng.nextDouble() < 0.7)) {
                    mineralTarget = sim.nearestNodeOfType(x, y, 70, ResourceNode.Type.STONE);
                }
                if (mineralTarget == null && needGold) {
                    mineralTarget = sim.nearestNodeOfType(x, y, 70, ResourceNode.Type.GOLD);
                }
                if (mineralTarget == null && needStone) {
                    mineralTarget = sim.nearestNodeOfType(x, y, 130, ResourceNode.Type.STONE);
                }
                if (mineralTarget == null) {
                    mineralTarget = sim.nearestNode(x, y, 130);
                }
                if (mineralTarget == null) {
                    // NAPRAWA: Zamiast głupieć (Task.NONE), niech zbierze drewno, 
                    // dopóki nie pojawi się węzeł kamienia w zasięgu.
                    if (woodTarget == null) {
                    // bor moze byc daleko: lepiej dluga wyprawa niz osada bez drewna
                    woodTarget = sim.nearestTree(tribe.homeX, tribe.homeY, 160);
                }
                    if (woodTarget != null) {
                        task = Task.GATHER_WOOD;
                    } else {
                        task = Task.NONE;
                    }
                }
            }
            case DOUSE -> {
                float[] fire = sim.nearestFire(tribe.homeX, tribe.homeY, 28);
                if (fire != null) {
                    tx = fire[0] + 0.5;
                    ty = fire[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case FORAGE -> {
                foodTarget = sim.nearestForage(x, y, 60);
                if (foodTarget == null) {
                    task = Task.NONE;
                }
            }
            case GATHER_HERB -> {
                herbTarget = sim.nearestHerb(x, y, 60);
                if (herbTarget == null) {
                    task = Task.NONE;
                }
            }
            case HUNT -> {
                huntTarget = sim.nearestGame(x, y, 70, armed || role == Role.HUNTER);
                if (huntTarget == null) {
                    task = Task.NONE;
                }
            }
            case HARVEST -> {
                cropTarget = sim.nearestMatureCrop(x, y, FIELD_RADIUS + 8);
                if (cropTarget == null) {
                    task = Task.NONE;
                }
            }
            case TAME -> {
                tameTarget = sim.nearestTameable(x, y, 70);
                if (tameTarget == null) {
                    task = Task.NONE;
                }
            }
            case SOW -> {
                // cel MUSI byc staly: losowanie przy kazdej decyzji sprawialo, ze rolnik
                // gonil za wciaz nowym kaflem i nigdy nie doszedl na miejsce (crops=0)
                if (sowTarget != null && sim.cropAt(sowTarget[0], sowTarget[1])) {
                    sowTarget = null;                    // ktos juz tam obsial
                }
                if (sowTarget == null) {
                    sowTarget = sim.farmTileNear(tribe.homeX, tribe.homeY, FIELD_RADIUS, rng);
                }
                if (sowTarget != null) {
                    tx = sowTarget[0] + 0.5;
                    ty = sowTarget[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_BONFIRE -> {
                int[] spot = bonfireSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_WELL -> {
                int[] spot = wellSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_HEALER -> {
                int[] spot = healerSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_PEN -> {
                int[] spot = penSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_MILL -> {
                int[] spot = millSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_BAKERY -> {
                int[] spot = bakerySpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_FORGE -> {
                int[] spot = forgeSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_SHRINE -> {
                int[] spot = shrineSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_LIBRARY -> {
                int[] spot = librarySpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_MONUMENT -> {
                int[] spot = monumentSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_WORKSHOP -> {
                int[] spot = workshopSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_MARKET -> {
                int[] spot = marketSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_TOWNHALL -> {
                int[] spot = townhallSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case RAID -> {
                if (raidCooldown > 0) {
                    task = Task.NONE;   // po rajdzie lupiezca odpoczywa (20-40 s)
                    break;
                }
                if (tribe.routUntil > sim.elapsed) {
                    task = Task.NONE;   // po rozsypce nikt nie rusza na wroga
                    break;
                }
                if (tribe.mustering || (!tribe.warbandOut && tribe.threatened)) {
                    task = Task.NONE;   // nie wychodzimy pojedynczo - czekamy na oddzial
                    break;
                }
                Tribe target = sim.raidTarget(this);
                if (target != null && target.granary != null) {
                    raidTribe = target;
                    tx = target.granary.x + 0.5;
                    ty = target.granary.y + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case TRADE -> {
                Tribe target = sim.tradeTarget(this);
                if (target != null && target.granary != null) {
                    tradeTribe = target;
                    tx = target.granary.x + 0.5;
                    ty = target.granary.y + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case EXPLORE ->
                pickExplore(sim);
            case ARM -> {
                if (tribe.granary != null) {
                    targetBuilding(tribe.granary);
                } else {
                    task = Task.NONE;
                }
            }
            case FORTIFY -> {
                if (tribe.granary != null) {
                    targetBuilding(tribe.granary);
                } else {
                    task = Task.NONE;
                }
            }
            case FORGE_ARM -> {
                if (tribe.forge != null) {
                    targetBuilding(tribe.forge);
                } else {
                    task = Task.NONE;
                }
            }
            case MILL_GRAIN -> {
                if (tribe.mill != null) {
                    targetBuilding(tribe.mill);
                } else {
                    task = Task.NONE;
                }
            }
            case BAKE -> {
                if (tribe.bakery != null) {
                    targetBuilding(tribe.bakery);
                } else {
                    task = Task.NONE;
                }
            }
            case MAKE_CLOTHES -> {
                if (tribe.workshop != null) {
                    targetBuilding(tribe.workshop);
                } else {
                    task = Task.NONE;
                }
            }
            case RESEARCH -> {
                if (tribe.library != null) {
                    targetBuilding(tribe.library);
                } else {
                    task = Task.NONE;
                }
            }
            case BUILD_HUT -> {
                // CIESLA BUDUJE DLA INNYCH: dotad NPC z wlasnym dachem porywal zlecenie
                // i natychmiast je porzucal - tablica zadan zakleszczala sie w nieskonczonosc
                if (hut == null && claimFreeHut()) {
                    task = Task.NONE;         // dostal opuszczona chate - budowa zbedna
                } else {
                    int[] spot = hutSpot(sim);
                    if (spot != null) {
                        tx = spot[0] + 0.5;   // plac powstanie przy dojsciu (buildAct pobiera koszt)
                        ty = spot[1] + 0.5;
                    } else {
                        task = Task.NONE;
                    }
                }
            }
            case BUILD_TAVERN -> {
                int[] spot = tavernSpot(sim);
                if (spot != null) {
                    tx = spot[0] + 0.5;
                    ty = spot[1] + 0.5;
                } else {
                    task = Task.NONE;
                }
            }
            case MOURN -> {
                float[] gr = sim.nearestGrave(tribe.homeX, tribe.homeY, 45);
                if (gr != null) {
                    tx = gr[0];
                    ty = gr[1];
                } else {
                    task = Task.NONE;
                }
            }
            case MUSTER -> {
                if (!armed || !adult()) {
                    task = Task.NONE;      // do szyku staja tylko uzbrojeni doroslI
                } else {
                    if (formationSlot < 0) {
                        formationSlot = sim.nextMusterSlot(tribe, this);   // przydzial miejsca w szyku
                    }
                    double[] p = formationPos(tribe.musterX, tribe.musterY,
                            tribe.musterX - tribe.homeX, tribe.musterY - tribe.homeY);
                    tx = p[0];
                    ty = p[1];
                }
            }
            case PILGRIM -> {
                SacredSite s = sim.nearestHolySite(tribe.homeX, tribe.homeY, 70);
                if (s != null) {
                    tx = s.x;
                    ty = s.y;
                } else {
                    task = Task.NONE;
                }
            }
            default -> {
                /* Obsługiwane bezpośrednio przez tx i ty z obiektu job */ }
        }
        // PO (ostatnie linie metody assignTargetFromJob)
        if (pinType != null && task != Task.NONE) {
            buildSpot = new int[]{(int) Math.round(tx - 0.5), (int) Math.round(ty - 0.5)};
            buildSpotType = pinType;
        }
    }

    private void act(double dt, Simulation sim) {
        atWork = dist(tx, ty) < REACH;          // przy celu = praca, w drodze = marsz
        carrying = carry() >= 2;                // z ladunkiem idzie inaczej
        switch (task) {
            case EAT -> {
                if (inv[Resource.FOOD.ordinal()] > 0) {
                    inv[Resource.FOOD.ordinal()]--;
                    needs[Need.HUNGER.ordinal()] = clamp01(needs[Need.HUNGER.ordinal()] - 1.0);
                }
                task = Task.NONE;
            }
            case GRANARY_EAT -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    // Jedz bezpośrednio ze spichlerza plemienia (nie z uprawy!)
                    boolean ate = false;
                    if (tribe.stock(Resource.BREAD) > 0 && tribe.take(Resource.BREAD, 1)) {
                        needs[Need.HUNGER.ordinal()] = clamp01(needs[Need.HUNGER.ordinal()] - 1.0);
                        ate = true;
                    } else if (tribe.stock(Resource.FOOD) > 0 && tribe.take(Resource.FOOD, 1)) {
                        needs[Need.HUNGER.ordinal()] = clamp01(needs[Need.HUNGER.ordinal()] - 0.9);
                        ate = true;
                    }

                    if (!ate) {
                        // Nie ma jedzenia w spichlerzu - idź szukać gdzie indziej
                        foodTarget = sim.nearestForage(x, y, VISION);
                        if (foodTarget != null) {
                            task = Task.FORAGE;
                        } else {
                            task = Task.NONE;
                        }
                    } else {
                        task = Task.NONE;
                    }
                }
            }
            case DOUSE -> {
                float[] fire = sim.nearestFire(x, y, 30);
                if (fire == null) {
                    task = Task.NONE;      // ugaszone (albo ktos byl szybszy)
                    break;
                }
                tx = fire[0] + 0.5;
                ty = fire[1] + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < 2.0) {  // chlust z dystansu - poza strefa poparzen
                    sim.douseFire(tx, ty);
                    task = Task.NONE;
                }
            }
            case FORAGE -> {
                if (foodTarget == null || foodTarget.dead) {
                    task = Task.NONE;
                    break;
                }
                tx = foodTarget.x;
                ty = foodTarget.y;
                moveToward(dt, sim);
                if (dist(foodTarget.x, foodTarget.y) < REACH) {
                    sim.consumeFlora(foodTarget);
                    inv[Resource.FOOD.ordinal()]++;
                    foodTarget = null;
                    task = Task.NONE;
                }
            }
            case DRINK -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < DRINK_RANGE) {
                    needs[Need.THIRST.ordinal()] = clamp01(needs[Need.THIRST.ordinal()] - 0.7);
                    task = Task.NONE;
                }
            }
            case GATHER_WOOD -> {
                if (woodTarget == null || woodTarget.dead) {
                    task = Task.NONE;
                    break;
                }
                tx = woodTarget.x + 0.5;
                ty = woodTarget.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    sim.chopTree(woodTarget);
                    inv[Resource.WOOD.ordinal()] += WOOD_PER_TREE + techTier() + (role == Role.GATHERER ? 1 : 0);
                    woodTarget = null;
                    task = Task.NONE;
                }
            }
            case GATHER_MINERAL -> {
                if (mineralTarget == null || mineralTarget.depleted) {
                    task = Task.NONE;
                    break;
                }
                tx = mineralTarget.x + 0.5;
                ty = mineralTarget.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    Resource r = switch (mineralTarget.type) {
                        case STONE ->
                            Resource.STONE;
                        case GOLD ->
                            Resource.GOLD;
                        case SAND ->
                            Resource.SAND;
                    };
                    sim.gatherNode(mineralTarget);
                    inv[r.ordinal()] += switch (r) {
                        case STONE -> STONE_PER_TRIP + (role == Role.GATHERER ? 1 : 0);
                        case GOLD -> GOLD_PER_TRIP;
                        default -> 1;
                    };
                    mineralTarget = null;
                    task = Task.NONE;
                }
            }
            case DEPOSIT -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    tribe.deposit(Resource.WOOD, inv[Resource.WOOD.ordinal()]);
                    inv[Resource.WOOD.ordinal()] = 0;
                    tribe.deposit(Resource.STONE, inv[Resource.STONE.ordinal()]);
                    inv[Resource.STONE.ordinal()] = 0;
                    tribe.deposit(Resource.GOLD, inv[Resource.GOLD.ordinal()]);
                    inv[Resource.GOLD.ordinal()] = 0;
                    tribe.deposit(Resource.SAND, inv[Resource.SAND.ordinal()]);
                    inv[Resource.SAND.ordinal()] = 0;
                    tribe.deposit(Resource.HERB, inv[Resource.HERB.ordinal()]);
                    inv[Resource.HERB.ordinal()] = 0;

                    // Zostaw sobie prowiant na droge - reszta idzie do wspolnego magazynu.
                    // Przy 4 sztukach na osobe 18 mieszkancow trzymalo 72 jedzenia w kieszeniach,
                    // podczas gdy spichlerz swiecil pustkami
                    int keepFood = Math.min(KEEP_FOOD, inv[Resource.FOOD.ordinal()]);
                    int spare = inv[Resource.FOOD.ordinal()] - keepFood;
                    if (spare > 0) {
                        tribe.deposit(Resource.FOOD, spare);
                        inv[Resource.FOOD.ordinal()] -= spare;
                    }
                    task = Task.NONE;
                }
            }
            case REST -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    needs[Need.ENERGY.ordinal()] = clamp01(needs[Need.ENERGY.ordinal()] - REST_SPEED * dt);
                    cold = clamp01(cold - REST_SPEED * dt); // schronienie grzeje
                    if (needs[Need.ENERGY.ordinal()] <= 0.1) {
                        task = Task.NONE;
                    }
                }
            }
            case WARM -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.bonfireLit()) {
                        cold = clamp01(cold - 0.6);
                    }
                    task = Task.NONE;   // zimne palenisko: wracaj po opal albo do chaty
                }
            }
            case WASH -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < DRINK_RANGE) {
                    dirt = 0;
                    task = Task.NONE;
                }
            }
            case MAKE_CLOTHES -> {
                if (tribe.workshop == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.workshop.x + 0.5;
                ty = tribe.workshop.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.livestock > 0) {
                        clothed = true;      // uszyte z welny ze strzyzy
                        clothWear = 0;
                    }
                    task = Task.NONE;
                }
            }
            case FIGHT -> {
                if (combatTarget == null || combatTarget.dead) {
                    combatTarget = null;
                    task = Task.NONE;
                    break;
                }
                if (hp < (0.35 - 0.25 * bravery)) { // odwaga decyduje, jak dlugo trwa w walce
                    combatTarget = null;
                    task = Task.WANDER;
                    tx = tribe.homeX;
                    ty = tribe.homeY;
                    break;
                }
                tx = combatTarget.x;
                ty = combatTarget.y;
                double d = dist(combatTarget.x, combatTarget.y);
                if (d > THREAT_RANGE * 1.6) {
                    combatTarget = null;
                    task = Task.NONE;
                    break;
                } // wróg uciekł
                moveToward(dt, sim);
                if (d < ATTACK_RANGE) {
                    // DUCH WALKI: odwaga (wzmocniona obecnoscia wodza) i morale przewazaja starcia
                    double spirit2 = (0.7 + 0.5 * effectiveBravery(sim)) * (0.75 + 0.5 * tribe.morale);
                    double dmg = DAMAGE * (armed ? (forgedWeapon ? 3.0 : 2.0) : 1.0)
                            * (role == Role.WARRIOR ? 1.6 : 1.0) * tribe.damageBonus() // METALLURGY
                            * spirit2 * expBonus();
                    if (combatTarget.defendingHome()) {
                        dmg /= (1 + 0.25 * combatTarget.tribeFort()); // przewaga obrony u siebie
                    }
                    sim.combatClash();                    // szczek broni (throttlowany w Simulation)
                    combatTarget.hp -= dmg * dt;
                    if (combatTarget.hp <= 0) {
                        combatTarget.dead = true;
                        sim.sfx("death");                 // krzyk konajacego
                    }
                }
            }
            case SOCIALIZE -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    tribe.morale = Math.min(1.0, tribe.morale + MORALE_GAIN);
                    social = 0;
                    task = Task.NONE;
                }
            }
            case HUNT -> {
                if (huntTarget == null || huntTarget.dead) {
                    huntTarget = null;
                    task = Task.NONE;
                    break;
                }
                tx = huntTarget.x;
                ty = huntTarget.y;
                double d = dist(huntTarget.x, huntTarget.y);

                // LOGIKA KITINGU (Tylko dla uzbrojonych myśliwych)
                if (armed && d < HUNT_RANGE && d > ATTACK_RANGE) {
                    // Zwierzę w zasięgu rzutu - RZUĆ i COFNIJ SIĘ
                    if (dist(tx, ty) < HUNT_RANGE) {
                        // Załóżmy że rzut ma chwile odnowienia (cooldown)
                        // Najprościej: rzuć, zabierz jedzenie i uciekaj
                        inv[Resource.FOOD.ordinal()] += sim.huntAnimal(huntTarget) + (role == Role.HUNTER ? 2 : 0);
                        huntTarget = null;
                        // Zmuś NPC do odsunięcia się (WANDER w tył)
                        task = Task.WANDER;
                        tx = x - (tx - x); // Odwrotny wektor
                        ty = y - (ty - y);
                    }
                } else {
                    moveToward(dt, sim);
                    if (d < (armed ? HUNT_RANGE : REACH)) {
                        inv[Resource.FOOD.ordinal()] += sim.huntAnimal(huntTarget) + (role == Role.HUNTER ? 2 : 0);
                        huntTarget = null;
                        task = Task.NONE;
                    }
                }
            }
            case RAID -> {
                if (raidTribe == null || raidTribe.granary == null) {
                    raidTribe = null;
                    task = Task.NONE;
                    break;
                }
                double[] rp = formationPos(raidTribe.granary.x + 0.5, raidTribe.granary.y + 0.5,
                        raidTribe.granary.x + 0.5 - x, raidTribe.granary.y + 0.5 - y);
                tx = rp[0];
                ty = rp[1];
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    // mury: kazdy poziom to 18% szans odparcia zlodziei (max 90% przy 5)
                    if (rng.nextDouble() < Math.min(0.90, raidTribe.fortLevel * 0.18)) {
                        raidTribe.morale = Math.min(1.0, raidTribe.morale + 0.03);   // straz odgonila
                        raidTribe = null;
                        raidCooldown = 20 + rng.nextDouble() * 20;
                        task = Task.NONE;
                        break;
                    }
                    int take = Math.max(1, RAID_AMOUNT - raidTribe.fortLevel / 2); // mury chronia zapasy
                    int got = 0;
                    while (got < take && raidTribe.take(Resource.FOOD, 1)) {
                        got++;
                    }
                    inv[Resource.FOOD.ordinal()] += got;
                    if (got > 0) {
                        sim.addEvent("event.raid", group, raidTribe.id);   // lupiez do kroniki (werble)
                    }
                    raidTribe = null;
                    raidCooldown = 20 + rng.nextDouble() * 20;
                    task = Task.NONE; // wróci i odłoży zdobycz do swojego magazynu
                }
            }
            case ARM -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.stock(Resource.WOOD) >= ARM_WOOD && tribe.stock(Resource.STONE) >= ARM_STONE) {
                        tribe.take(Resource.WOOD, ARM_WOOD);
                        tribe.take(Resource.STONE, ARM_STONE);
                        armed = true;
                    }
                    task = Task.NONE;
                }
            }
            case FORTIFY -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.fortLevel < FORT_MAX && tribe.take(Resource.STONE, FORT_STONE)) {
                        tribe.fortLevel++;
                    }
                    task = Task.NONE;
                }
            }
            case FORGE_ARM -> {
                if (tribe.forge == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.forge.x + 0.5;
                ty = tribe.forge.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.stock(Resource.STONE) >= FORGE_ARM_STONE && tribe.stock(Resource.GOLD) >= FORGE_ARM_GOLD) {
                        tribe.take(Resource.STONE, FORGE_ARM_STONE);
                        tribe.take(Resource.GOLD, FORGE_ARM_GOLD);
                        armed = true;
                        forgedWeapon = true;
                    }
                    task = Task.NONE;
                }
            }
            case WORSHIP -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    tribe.morale = Math.min(1.0, tribe.morale + MORALE_GAIN_SHRINE);
                    spirit = 0;

                    // NOWA ZAWARTOŚĆ: Modlitwa w świątyni daje też mały wzrost wiedzy (kultura)
                    tribe.knowledge = Math.min(1.0, tribe.knowledge + 0.005);

                    task = Task.NONE;
                }
            }
            case NURTURE -> {
                if (childTarget == null || childTarget.dead || childTarget.adult()) {
                    childTarget = null;
                    task = Task.NONE;
                    break;
                }
                tx = childTarget.x;
                ty = childTarget.y;
                moveToward(dt, sim);
                if (dist(childTarget.x, childTarget.y) < REACH) {
                    // Karmienie powtarzane, dopóki dziecko jest głodne i jest jedzenie
                    if (tribe.take(Resource.FOOD, 1)) {
                        childTarget.needs[Need.HUNGER.ordinal()] = clamp01(childTarget.needs[Need.HUNGER.ordinal()] - 0.9);
                        tribe.morale = Math.min(1.0, tribe.morale + 0.02);
                    } else {
                        // Brak jedzenia - przestań karmić
                        childTarget = null;
                        task = Task.NONE;
                    }

                    // Jeśli dziecko nadal jest głodne i mamy jedzenie, kontynuuj zadanie
                    if (childTarget != null && childTarget.needs[Need.HUNGER.ordinal()] > 0.4 && tribe.stock(Resource.FOOD) > 0) {
                        // Zostajemy przy dziecku i karmimy dalej w następnym ticku
                    } else {
                        childTarget = null;
                        task = Task.NONE;
                    }
                }
            }
            case FISH -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < FISH_RANGE) {
                    inv[Resource.FOOD.ordinal()] += FISH_FOOD + (role == Role.FISHER ? 1 : 0); // zawodowiec lowi wiecej
                    task = Task.NONE;
                }
            }
            case RESEARCH -> {
                if (tribe.library == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.library.x + 0.5;
                ty = tribe.library.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    tribe.knowledge = Math.min(1.0, tribe.knowledge + RESEARCH_GAIN * (role == Role.SCHOLAR ? 2.0 : 1.0));
                    tribe.morale = Math.min(1.0, tribe.morale + 0.01);

                    // NOWA ZAWARTOŚĆ: Badania w bibliotece dają dodatkowy bonus jeśli plemię ma wysoki prestiż
                    if (tribe.prestige > 50) {
                        tribe.knowledge = Math.min(1.0, tribe.knowledge + 0.01);
                    }

                    task = Task.NONE;
                }
            }
            case EXPLORE -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < 0.5) {
                    tribe.knowledge = Math.min(1.0, tribe.knowledge + EXPLORE_GAIN);
                    task = Task.NONE;
                }
            }
            case SOW -> {
                if (sowTarget != null) {
                    tx = sowTarget[0] + 0.5;      // trzymaj kurs na swoj zagon
                    ty = sowTarget[1] + 0.5;
                }
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    int sxi = (int) Math.round(tx), syi = (int) Math.round(ty);
                    if (!sim.cropAt(sxi, syi)) {
                        sim.addCrop(sxi, syi);
                    }
                    sowTarget = null;             // pole obsiane - czas na nastepne
                    task = Task.NONE;
                }
            }
            case HARVEST -> {
                if (cropTarget == null || cropTarget.dead || !cropTarget.mature()) {
                    cropTarget = null;
                    task = Task.NONE;
                    break;
                }
                tx = cropTarget.x + 0.5;
                ty = cropTarget.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    int yield = sim.applyCropTechBonus(tribe, sim.harvestCrop(cropTarget));   // AGRICULTURE
                    inv[Resource.FOOD.ordinal()] += (int) Math.round(
                            (yield + techTier() + (role == Role.FARMER ? 1 : 0)) * expBonus());
                    cropTarget = null;
                    task = Task.NONE;
                }
            }
            case MILL_GRAIN -> {
                if (tribe.mill == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.mill.x + 0.5;
                ty = tribe.mill.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    int n = 0;
                    while (n < MILL_BATCH && tribe.stock(Resource.FOOD) > GRAIN_RESERVE && tribe.stock(Resource.FLOUR) < FLOUR_CAP
                            && tribe.take(Resource.FOOD, 1)) {
                        tribe.deposit(Resource.FLOUR, 1);
                        n++;
                    }
                    task = Task.NONE;
                }
            }
            case BAKE -> {
                if (tribe.bakery == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.bakery.x + 0.5;
                ty = tribe.bakery.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    int n = 0;
                    while (n < BAKE_BATCH && tribe.stock(Resource.FLOUR) > 0 && tribe.take(Resource.FLOUR, 1)) {
                        tribe.deposit(Resource.BREAD, 1);
                        n++;
                    }
                    task = Task.NONE;
                }
            }
            case TAME -> {
                if (tameTarget == null || tameTarget.dead) {
                    tameTarget = null;
                    task = Task.NONE;
                    break;
                }
                tx = tameTarget.x;
                ty = tameTarget.y;
                moveToward(dt, sim);
                if (dist(tameTarget.x, tameTarget.y) < REACH) {
                    if (tribe.pen != null && tribe.livestock < PEN_CAPACITY) {
                        tameTarget.dead = true; // schwytane z dziczy do zagrody
                        tribe.livestock++;
                    }
                    tameTarget = null;
                    task = Task.NONE;
                }
            }
            case TRADE -> {
                if (tradeTribe == null || tradeTribe.granary == null) {
                    tradeTribe = null;
                    task = Task.NONE;
                    break;
                }
                // Jeśli cel ma rynek, to z nim handlujemy (prestiż!), jeśli nie, idziemy pod spichlerz
                Building targetBld = tradeTribe.market != null ? tradeTribe.market : tradeTribe.granary;
                tx = targetBld.x + 0.5;
                ty = targetBld.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    // Posiadanie RYNKU daje o wiele lepszy przelicznik i skalę handlu
                    int tradeVolume = tribe.market != null ? TRADE_AMOUNT * 2 : TRADE_AMOUNT;

                    if (tribe.hasTech(Tech.TRADE)) {
                        tradeVolume = tradeVolume * 3 / 2;   // kto zna sie na handlu, przywozi wiecej
                    }

                    // NOWA ZAWARTOŚĆ: Wysoki prestiż zwiększa wolumen handlu
                    if (tribe.prestige > 50) {
                        tradeVolume = (int) (tradeVolume * 1.3);
                    }

                    int goldCost = tribe.market != null ? TRADE_GOLD_COST + 1 : TRADE_GOLD_COST;

                    // transakcja atomowa: dopiero udane pobranie zlota uruchamia reszte
                    if (tradeTribe.stock(Resource.FOOD) >= tradeVolume && tribe.take(Resource.GOLD, goldCost)) {
                        tradeTribe.deposit(Resource.GOLD, goldCost);
                        tradeTribe.take(Resource.FOOD, tradeVolume);
                        inv[Resource.FOOD.ordinal()] += tradeVolume;
                        sim.addEvent("event.trade", group, tradeTribe.id);
                        tribe.morale = Math.min(1.0, tribe.morale + 0.05); // Udany handel bardzo cieszy ludzi
                    }
                    tradeTribe = null;
                    task = Task.NONE; // wróci i odłoży kupione jedzenie do swojego magazynu
                }
            }
            case RELAX -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    tribe.morale = Math.min(1.0, tribe.morale + TAVERN_MORALE_GAIN);
                    social = 0; // Reset potrzeby towarzyskiej
                    task = Task.NONE;
                }
            }
            case GATHER_HERB -> {
                if (herbTarget == null || herbTarget.dead) {
                    herbTarget = null;
                    task = Task.NONE;
                    break;
                }
                tx = herbTarget.x;
                ty = herbTarget.y;
                moveToward(dt, sim);
                if (dist(herbTarget.x, herbTarget.y) < REACH) {
                    sim.consumeFlora(herbTarget);
                    inv[Resource.HERB.ordinal()]++;
                    herbTarget = null;
                    task = Task.NONE;
                }
            }
            case HEAL -> {
                if (tribe.healer == null) {
                    task = Task.NONE;
                    break;
                }
                tx = tribe.healer.x + 0.5;
                ty = tribe.healer.y + 0.5;
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    if (tribe.take(Resource.HERB, 1)) {
                        hp = Math.min(1.0, hp + HEAL_AMOUNT * tribe.healthBonus());   // ziolo leczy rany
                        if (sick && rng.nextDouble() < 0.6) {
                            sick = false;                                             // i czesto chorobe
                        }
                    }
                    task = Task.NONE;
                }
            }
            case WANDER -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < 0.3) {
                    task = Task.NONE;
                }
            }
            case BUILD_HUT, BUILD_BONFIRE, BUILD_PEN, BUILD_HEALER, BUILD_WELL, BUILD_MILL, BUILD_BAKERY, BUILD_FORGE, BUILD_SHRINE, BUILD_LIBRARY, BUILD_MONUMENT, BUILD_WORKSHOP, BUILD_MARKET, BUILD_TOWNHALL, BUILD_TAVERN ->
                buildAct(dt, sim);
            case MOURN -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    // pozegnanie koi: przy kapliczce obrzed niesie wieksza ulge niz sama mogila
                    double solace = tribe.shrine != null ? 0.018 : 0.009;
                    tribe.morale = Math.min(1.0, tribe.morale + solace);
                    social = clamp01(social - 0.3);   // wspolna zaloba to takze wspolnota
                    task = Task.NONE;
                }
            }
            case MUSTER -> {
                double[] p = formationPos(tribe.musterX, tribe.musterY,
                        tribe.musterX - tribe.homeX, tribe.musterY - tribe.homeY);
                tx = p[0];
                ty = p[1];
                moveToward(dt, sim);
                if (dist(tx, ty) < 1.2) {   // ciasny szyk zamiast luznego zbiegowiska
                    atWork = true;
                    heading = Math.atan2(tribe.musterY - tribe.homeY, tribe.musterX - tribe.homeX);
                    if (tribe.warbandOut) {
                        task = Task.NONE;   // rozkaz do ataku
                    }
                }
            }
            case PILGRIM -> {
                moveToward(dt, sim);
                if (dist(tx, ty) < REACH) {
                    SacredSite s = sim.nearestHolySite(x, y, 6);
                    if (s != null) {
                        s.power = Math.min(1.0, s.power + 0.05);   // pielgrzymki podtrzymuja pamiec
                    }
                    tribe.morale = Math.min(1.0, tribe.morale + 0.02);
                    social = clamp01(social - 0.4);
                    task = Task.NONE;
                }
            }
            case NONE -> {
            }
        }
    }

    private void tryReproduce(Simulation sim) {
        if (!adult() || reproCooldown > 0) {
            return;
        }
        int pop = sim.tribePopulation(tribe.id);
        // Soft cap MUSI lezec powyzej celu zwyciestwa - inaczej warunek populacyjny
        // jest matematycznie nieosiagalny (45 < victoryPop 50 w Piaskownicy i Wyscigu)
        if (pop >= Math.max(TRIBE_SOFT_CAP, sim.victoryPop + 5)) {
            return;
        }

        boolean bootstrap = pop < TRIBE_MIN;
        double hungerLimit = bootstrap ? 0.7 : 0.5; // male plemie rozmnaza sie nawet lekko glodne (nie wymiera)
        if (needs[Need.HUNGER.ordinal()] > hungerLimit || needs[Need.THIRST.ordinal()] > hungerLimit) {
            return;
        }
        // KLUCZ: powyzej TRIBE_MIN rozmnazaj sie tylko, gdy w spichlerzu jest BUFOR jedzenia.
        // Dzieki temu zapas przekracza progi budowy (8) i kolonizacji (20), zamiast byc zjadany na biezaco.
        if (!bootstrap && tribe.stock(Resource.FOOD) < REPRO_FOOD_FLOOR) {
            return;
        }
        // DACH NAD GLOWA: przeludniona osada nie rosnie, dopoki nie dobuduje chat
        // blokada tylko przy DUZEJ osadzie - inaczej mala wioska bez chat nie ma
        // jak urosnac, zeby te chaty zbudowac (zakleszczenie: pop 10, homeless 10)
        if (!bootstrap && pop >= 16 && sim.homelessCount(tribe.id) > pop * 2 / 3) {
            return;
        }
        double mateRange = bootstrap ? HOME_RADIUS : MATE_RANGE;
        Npc mate = sim.nearbyMate(this, mateRange);
        if (mate == null || !sim.canSpawnNpc()) {
            return;   // brak miejsca w swiecie: nie placimy jedzeniem za dziecko, ktore sie nie urodzi
        }
        if (!bootstrap) {
            tribe.take(Resource.FOOD, BIRTH_FOOD_COST);
        }
        double reproMod = (tribe.tavern != null) ? TAVERN_REPRO_BOOST : 1.0;
        reproCooldown = REPRO_COOLDOWN * (1.6 - tribe.morale) * reproMod;
        mate.reproCooldown = reproCooldown;
        sim.spawnNpc(tribe, x, y, this, mate);
    }

    public boolean canMate() {
        return !dead && adult() && reproCooldown <= 0
                && needs[Need.HUNGER.ordinal()] < 0.5 && needs[Need.THIRST.ordinal()] < 0.5;
    }

    public double displayScale() {
        return 0.6 + 0.4 * Math.min(1.0, age / maturity);
    }

    public double healthFrac() {
        return hp;
    }

    private void targetBuilding(Building b) {
        tx = b.x + 0.5;
        ty = b.y + 0.5;
    }

    private int carry() {
        return inv[Resource.WOOD.ordinal()] + inv[Resource.STONE.ordinal()]
                + inv[Resource.GOLD.ordinal()] + inv[Resource.SAND.ordinal()] + inv[Resource.FOOD.ordinal()]
                + inv[Resource.HERB.ordinal()];
    }

    private double distHome() {
        return Math.hypot(x - tribe.homeX, y - tribe.homeY);
    }

    private Need mostUrgent() {
        Need best = null;
        double bv = -1;
        for (Need n : Need.values()) {
            double v = needs[n.ordinal()];
            if (v > bv) {
                bv = v;
                best = n;
            }
        }
        return best;
    }

    private void pickWander(Simulation sim) {
        for (int i = 0; i < 8; i++) {
            double nx = x + (rng.nextDouble() * 2 - 1) * 8;
            double ny = y + (rng.nextDouble() * 2 - 1) * 8;
            int ix = (int) Math.round(nx), iy = (int) Math.round(ny);
            if (sim.world().inBounds(ix, iy) && sim.world().isWalkable(ix, iy)) {
                tx = nx;
                ty = ny;
                return;
            }
        }
    }

    private void moveToward(double dt, Simulation sim) {
        double dx = tx - x, dy = ty - y;
        double desired = Math.atan2(dy, dx);
        double diff = wrap(desired - heading);
        double maxTurn = TURN * dt;
        heading += Math.max(-maxTurn, Math.min(maxTurn, diff));

        // Modyfikator prędkości zależny od pogody: deszcz = błoto, zamieć = zaspy
        float weatherSpeedMod = 1.0f;
        if (sim.weather == Simulation.Weather.RAIN) {
            weatherSpeedMod = 0.75f; // Błoto spowalnia o 25%
        } else if (sim.weather == Simulation.Weather.BLIZZARD) {
            weatherSpeedMod = 0.6f; // Zaspy śnieżne spowalniają o 40%
        }

        double speed = SPEED * weatherSpeedMod * dt;

        // 1. Sprawdzamy kierunek przed NPC (patrzymy 1.5 pola do przodu)
        double checkDist = speed * 1.5 + 1.0;
        double checkX = x + Math.cos(heading) * checkDist;
        double checkY = y + Math.sin(heading) * checkDist;
        int ix = (int) Math.round(checkX), iy = (int) Math.round(checkY);

        if (sim.world().inBounds(ix, iy) && sim.world().isWalkable(ix, iy)) {
            // Droga wolna - idziemy do przodu
            x += Math.cos(heading) * speed;
            y += Math.sin(heading) * speed;
        } else {
            // 2. PRZESZKODA (Woda/Góra)! Szukamy drogi na boki (Wall Following)
            double bestHeading = heading;
            boolean foundPath = false;

            // Skanujemy kąty w lewo i prawo (co ~30 stopni, aż do 150 stopni)
            double[] angles = {Math.PI / 6, Math.PI / 3, Math.PI / 2, 2 * Math.PI / 3, 5 * Math.PI / 6};

            for (double a : angles) {
                // Sprawdź w lewo
                double leftHead = heading - a;
                double leftCheckX = x + Math.cos(leftHead) * checkDist;
                double leftCheckY = y + Math.sin(leftHead) * checkDist;
                if (sim.world().inBounds((int) Math.round(leftCheckX), (int) Math.round(leftCheckY))
                        && sim.world().isWalkable((int) Math.round(leftCheckX), (int) Math.round(leftCheckY))) {
                    bestHeading = leftHead;
                    foundPath = true;
                    break;
                }

                // Sprawdź w prawo
                double rightHead = heading + a;
                double rightCheckX = x + Math.cos(rightHead) * checkDist;
                double rightCheckY = y + Math.sin(rightHead) * checkDist;
                if (sim.world().inBounds((int) Math.round(rightCheckX), (int) Math.round(rightCheckY))
                        && sim.world().isWalkable((int) Math.round(rightCheckX), (int) Math.round(rightCheckY))) {
                    bestHeading = rightHead;
                    foundPath = true;
                    break;
                }
            }

            if (foundPath) {
                // Znaleziono drogę omijającą - skręcamy tam i idziemy
                heading = bestHeading;
                x += Math.cos(heading) * speed;
                y += Math.sin(heading) * speed;
            } else {
                // Ślepy zaułek (np. NPC wtknął w cypl). Obracamy się w miejscu.
                heading += (rng.nextDouble() - 0.5) * 2.0;
            }
        }
    }

    /**
     * Najblizsza wolna komorka siatki osady wzgledem centrum plemienia. bias =
     * preferowany kierunek rozrostu (np. w glab ladu); minRing = jak daleko od
     * centrum. Komorki sa rozstawione co GRID_STRIDE, wiec budynki nigdy sie
     * nie stykaja.
     */
    private int[] gridSpot(Simulation sim, double biasX, double biasY, double minRing) {
        java.util.List<int[]> claimed = sim.claimedBuildSpots(this);   // raz, nie przy kazdym kaflu
        int hx = (int) Math.round(tribe.homeX), hy = (int) Math.round(tribe.homeY);
        int bestX = 0, bestY = 0;
        double bestCost = Double.MAX_VALUE;
        boolean found = false;
        for (int gi = -GRID_SPAN; gi <= GRID_SPAN; gi++) {
            for (int gj = -GRID_SPAN; gj <= GRID_SPAN; gj++) {
                if (gi == 0 && gj == 0) {
                    continue;           // centrum = plac, zostaje wolne
                }
                double ring = Math.hypot(gi, gj);
                if (ring < minRing) {
                    continue;
                }
                int x = hx + gi * GRID_STRIDE, y = hy + gj * GRID_STRIDE;
                if (!sim.world().inBounds(x, y) || !sim.world().isWalkable(x, y)) {
                    continue;
                }
                if (!tileFree(sim, x, y, BUILD_CLEARANCE, claimed)) {
                    continue;
                }
                double align = gi * biasX + gj * biasY;     // dodatnie = zgodnie z kierunkiem rozrostu
                double cost = ring - 0.25 * align;          // odleglosc decyduje; bias tylko lekko sklania strone
                if (cost < bestCost) {
                    bestCost = cost;
                    bestX = x;
                    bestY = y;
                    found = true;
                }
            }
        }
        return found ? new int[]{bestX, bestY} : null;
    }

    /**
     * Mnoznik zlecenia wynikajacy z charakteru (0.6..1.4) - dwoch NPC tej samej
     * roli wybiera inaczej.
     */
    private double traitAffinity(Task t) {
        switch (t) {
            case FIGHT, RAID, FORTIFY, ARM, FORGE_ARM -> {
                return 0.6 + 0.8 * bravery;                      // bravery 0.2..1.0
            }
            case EXPLORE, RESEARCH, BUILD_LIBRARY -> {
                return 0.2 + 0.8 * curiosity;                    // curiosity 0.5..1.5
            }
            case TRADE, SOCIALIZE -> {
                return 0.4 + 0.6 * sociability;                  // sociability 0.5..1.5
            }
            case BUILD_SHRINE, WORSHIP -> {
                return 0.4 + 0.6 * piety;
            }
            default -> {
                return 1.0;
            }
        }
    }

    /**
     * Najblizszy walczacy wspolplemieniec (do ruszenia na pomoc).
     */
    private Npc fightingTribemate(Simulation sim, double range) {
        return sim.nearestFightingAlly(this, range);
    }

    /**
     * Czy kafel wolny od innych budowli (z marginesem) i upraw.
     */
    private boolean tileFree(Simulation sim, int x, int y, int clearance,
                             java.util.List<int[]> claimed) {
        for (Building b : sim.getBuildings()) {
            if (Math.abs(b.x - x) < clearance && Math.abs(b.y - y) < clearance) {
                return false;
            }
        }
        for (int[] c : claimed) {          // miejsce, do ktorego idzie juz inny budowniczy
            if (Math.abs(c[0] - x) < clearance && Math.abs(c[1] - y) < clearance) {
                return false;
            }
        }
        return !sim.cropAt(x, y);
    }

    /**
     * Kierunek "w glab ladu" - od najblizszej wody. (0,0) gdy w poblizu nie ma
     * wody.
     */
    private double[] inlandDir(Simulation sim, int hx, int hy) {
        int[] w = sim.nearestWater(hx, hy, 40);   // kierunek "w glab ladu" ma sens tylko przy bliskiej wodzie
        if (w == null) {
            return new double[]{0, 0};
        }
        double dx = hx - w[0], dy = hy - w[1];
        double len = Math.hypot(dx, dy);
        if (len < 1e-6) {
            return new double[]{0, 0};
        }
        return new double[]{dx / len, dy / len};
    }

    /**
     * Najblizsze glodne dziecko z wlasnego plemienia (do wychowania).
     */
    private Npc nearestNeedyChild(Simulation sim, double range) {
        return sim.nearestNeedyChild(this, range);
    }

    /**
     * Punkt wyprawy badawczej - poza terytorium osady.
     */
    private void pickExplore(Simulation sim) {
        for (int i = 0; i < 12; i++) {
            double ang = rng.nextDouble() * Math.PI * 2;
            double r = 35 + rng.nextDouble() * 45;   // realna wyprawa: 35-80 kafli od domu
            double nx = tribe.homeX + Math.cos(ang) * r;
            double ny = tribe.homeY + Math.sin(ang) * r;
            int ix = (int) Math.round(nx), iy = (int) Math.round(ny);
            if (sim.world().inBounds(ix, iy) && sim.world().isWalkable(ix, iy)) {
                tx = nx;
                ty = ny;
                return;
            }
        }
        tx = tribe.homeX;
        ty = tribe.homeY;
    }

    /**
     * Najblizszy zdrowy wspolplemieniec (do zarazenia).
     */
    private Npc nearestHealthyTribemate(Simulation sim, double range) {
        return sim.nearestHealthyTribemate(this, range);
    }

    /**
     * Rola zalezna od charakteru: odwazni -> wojownicy, ciekawscy -> uczeni,
     * reszta produkcyjnie.
     */
    private Role pickRole(Random r) {
        double v = r.nextDouble();
        if (bravery > 0.75 && v < 0.4) {
            return Role.WARRIOR;
        }
        if (curiosity > 1.15 && v < 0.4) {
            return Role.SCHOLAR;
        }
        Role[] prod = {Role.FARMER, Role.HUNTER, Role.GATHERER, Role.BUILDER, Role.FISHER};
        return prod[r.nextInt(prod.length)];
    }

    /**
     * Poziom techniczny plemienia z wiedzy (0..2) - lepsze narzedzia,
     * wydajnosc.
     */
    private int techTier() {
        return tribe.knowledge >= 0.66 ? 2 : (tribe.knowledge >= 0.33 ? 1 : 0);
    }

    private int[] hutSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1);
    }

    private int[] bonfireSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 1 na 1 (bez zmian, ale dla pewności)
    }

    private int[] shrineSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 1 na 1
    }

    private int[] monumentSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 1 na 1
    }

    private int[] wellSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 2 na 1
    }

    private int[] healerSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 2 na 1
    }

    private int[] librarySpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 2 na 1
    }

    private int[] penSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 3 na 1
    }

    private int[] bakerySpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 3 na 1
    }

    private int[] workshopSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 3 na 1
    }

    private int[] marketSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1);
    }

    private int[] millSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 4 na 1
    }

    private int[] forgeSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        return gridSpot(sim, inl[0], inl[1], 1); // Z 4 na 1
    }

    private double dist(double ax, double ay) {
        return Math.hypot(ax - x, ay - y);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static double wrap(double a) {
        while (a > Math.PI) {
            a -= 2 * Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }

    /**
     * Chata liczy sie tylko blisko AKTUALNEGO centrum - po migracji stara staje
     * sie ruina.
     */
    private boolean hutNearHome() {
        return hut != null
                && Math.hypot((hut.x + 0.5) - tribe.homeX, (hut.y + 0.5) - tribe.homeY) <= 40;
    }

    // NOWOŚĆ: Przejmuje wolną chatę z puli plemienia, jeśli jest dostępna
    private boolean claimFreeHut() {
        // TYLKO chata przy aktualnym centrum osady - inaczej hutNearHome() nadal zwraca false,
        // a NPC przy kazdej decyzji zabieral kolejna chate, drenujac cala pule.
        Building best = null;
        double bd = Double.MAX_VALUE;
        for (Building h : tribe.freeHuts) {
            double d = Math.hypot((h.x + 0.5) - tribe.homeX, (h.y + 0.5) - tribe.homeY);
            if (d <= 40 && d < bd) {
                bd = d;
                best = h;
            }
        }
        if (best == null) {
            return false;
        }
        tribe.freeHuts.remove(best);
        this.hut = best;
        return true;
    }

    private int[] townhallSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        // Używamy tego samego algorytmu co dla innych dużych budynków
        return gridSpot(sim, inl[0], inl[1], 1);
    }

    public double getLifeSpan() {
        return lifeSpan;
    }

    private int[] tavernSpot(Simulation sim) {
        double[] inl = inlandDir(sim, (int) Math.round(tribe.homeX), (int) Math.round(tribe.homeY));
        // Używamy tego samego algorytmu co dla innych dużych budynków
        return gridSpot(sim, inl[0], inl[1], 1);
    }

    /**
     * Typ budynku dla zadania budowy (null = zadanie niebudowlane).
     */
    private static Building.Type typeForTask(Task t) {
        return switch (t) {
            case BUILD_HUT ->
                Building.Type.HUT;
            case BUILD_BONFIRE ->
                Building.Type.BONFIRE;
            case BUILD_PEN ->
                Building.Type.PEN;
            case BUILD_HEALER ->
                Building.Type.HEALER;
            case BUILD_WELL ->
                Building.Type.WELL;
            case BUILD_MILL ->
                Building.Type.MILL;
            case BUILD_BAKERY ->
                Building.Type.BAKERY;
            case BUILD_FORGE ->
                Building.Type.FORGE;
            case BUILD_SHRINE ->
                Building.Type.SHRINE;
            case BUILD_LIBRARY ->
                Building.Type.LIBRARY;
            case BUILD_MONUMENT ->
                Building.Type.MONUMENT;
            case BUILD_WORKSHOP ->
                Building.Type.WORKSHOP;
            case BUILD_MARKET ->
                Building.Type.MARKET;
            case BUILD_TOWNHALL ->
                Building.Type.TOWNHALL;
            case BUILD_TAVERN ->
                Building.Type.TAVERN;
            default ->
                null;
        };
    }

    /**
     * Zadanie budowy dla typu placu (kontynuacja po przerwie).
     */
    public static Task taskForType(Building.Type t) {
        return switch (t) {
            case HUT ->
                Task.BUILD_HUT;
            case BONFIRE ->
                Task.BUILD_BONFIRE;
            case PEN ->
                Task.BUILD_PEN;
            case HEALER ->
                Task.BUILD_HEALER;
            case WELL ->
                Task.BUILD_WELL;
            case MILL ->
                Task.BUILD_MILL;
            case BAKERY ->
                Task.BUILD_BAKERY;
            case FORGE ->
                Task.BUILD_FORGE;
            case SHRINE ->
                Task.BUILD_SHRINE;
            case LIBRARY ->
                Task.BUILD_LIBRARY;
            case MONUMENT ->
                Task.BUILD_MONUMENT;
            case WORKSHOP ->
                Task.BUILD_WORKSHOP;
            case MARKET ->
                Task.BUILD_MARKET;
            case TOWNHALL ->
                Task.BUILD_TOWNHALL;
            case TAVERN ->
                Task.BUILD_TAVERN;
            default ->
                Task.NONE;
        };
    }

    /**
     * Zajety slot osady dla typu (null = brak; HUT = wlasna chata NPC).
     */
    private Building slotOf(Building.Type t) {
        return switch (t) {
            case HUT ->
                hut;
            case BONFIRE ->
                tribe.bonfire;
            case PEN ->
                tribe.pen;
            case HEALER ->
                tribe.healer;
            case WELL ->
                tribe.well;
            case MILL ->
                tribe.mill;
            case BAKERY ->
                tribe.bakery;
            case FORGE ->
                tribe.forge;
            case SHRINE ->
                tribe.shrine;
            case LIBRARY ->
                tribe.library;
            case MONUMENT ->
                tribe.monument;
            case WORKSHOP ->
                tribe.workshop;
            case MARKET ->
                tribe.market;
            case TOWNHALL ->
                tribe.townhall;
            case TAVERN ->
                tribe.tavern;
            default ->
                null;
        };
    }

    /**
     * Koszt budowy {drewno, kamien, zloto} - JEDNO zrodlo prawdy o cenach.
     */
    private static int[] siteCost(Building.Type t) {
        return switch (t) {
            case HUT ->
                new int[]{HUT_WOOD_COST, 0, 0};
            case BONFIRE ->
                new int[]{BONFIRE_WOOD, 0, 0};
            case PEN ->
                new int[]{PEN_WOOD, 0, 0};
            case HEALER ->
                new int[]{HEALER_WOOD, 0, 0};
            case WELL ->
                new int[]{WELL_WOOD, WELL_STONE, 0};
            case MILL ->
                new int[]{MILL_WOOD, MILL_STONE, 0};
            case BAKERY ->
                new int[]{BAKERY_WOOD, BAKERY_STONE, 0};
            case FORGE ->
                new int[]{FORGE_WOOD, FORGE_STONE, FORGE_GOLD};
            case SHRINE ->
                new int[]{0, SHRINE_STONE, 0};
            case LIBRARY ->
                new int[]{LIBRARY_WOOD, LIBRARY_STONE, 0};
            case MONUMENT ->
                new int[]{0, MONUMENT_STONE, MONUMENT_GOLD};
            case WORKSHOP ->
                new int[]{WORKSHOP_WOOD, WORKSHOP_STONE, 0};
            case MARKET ->
                new int[]{MARKET_WOOD, MARKET_STONE, 0};
            case TOWNHALL ->
                new int[]{Tribe.TOWNHALL_WOOD, Tribe.TOWNHALL_STONE, 0};
            case TAVERN ->
                new int[]{TAVERN_WOOD, TAVERN_STONE, 0};
            default ->
                new int[]{0, 0, 0};
        };
    }

    /**
     * Mnoznik czasu budowy: pomnik rosnie ~12 s, chata ~4 s.
     */
    private static double buildEffort(Building.Type t) {
        return switch (t) {
            case MONUMENT ->
                3.0;
            case TOWNHALL ->
                2.5;
            case MILL, BAKERY, FORGE, LIBRARY, MARKET, TAVERN ->
                1.8;
            default ->
                1.0;
        };
    }

    private boolean takeCost(int[] c) {
        if (tribe.stock(Resource.WOOD) < c[0] || tribe.stock(Resource.STONE) < c[1]
                || tribe.stock(Resource.GOLD) < c[2]) {
            return false;
        }
        if (c[0] > 0) {
            tribe.take(Resource.WOOD, c[0]);
        }
        if (c[1] > 0) {
            tribe.take(Resource.STONE, c[1]);
        }
        if (c[2] > 0) {
            tribe.take(Resource.GOLD, c[2]);
        }
        return true;
    }

    /**
     * Czy w osadzie stoi juz niedokonczony plac tego typu (blokada dubli).
     */
    private boolean siteExists(Simulation sim, Building.Type t) {
        for (Building b : sim.getBuildings()) {
            if (b.type == t && b.progress < 1.0
                    && Math.hypot(b.x + 0.5 - tribe.homeX, b.y + 0.5 - tribe.homeY) < 40) {
                return true;
            }
        }
        return false;
    }

    /**
     * Ukonczony plac trafia do wlasciwego slotu; pomnik ma swoja fanfare.
     */
    private void assignSite(Simulation sim, Building b) {
        int built = 0;   // BUILDER_5: piec typow budowli w osadzie
        Building[] slots = {tribe.bonfire, tribe.pen, tribe.healer, tribe.well, tribe.mill,
            tribe.bakery, tribe.forge, tribe.shrine, tribe.library, tribe.workshop,
            tribe.market, tribe.townhall, tribe.tavern, tribe.monument};
        for (Building s : slots) {
            if (s != null) {
                built++;
            }
        }
        if (built + 1 >= 5) {          // wliczajac wlasnie ukonczony
            sim.unlock(Achievement.BUILDER_5);
        }
        if (b.type == Building.Type.MONUMENT && tribe.monument != b) {   // odbudowa != nowy cud
            tribe.prestige += 1;
            tribe.morale = Math.min(1.0, tribe.morale + 0.3);
            sim.addEvent("event.monument", group, -1);
        }
        switch (b.type) {
            case HUT -> {
                if (hut == null) {
                    hut = b;                 // wlasny dach
                } else {
                    tribe.freeHuts.add(b);   // zbudowana dla sasiada - do puli osady
                }
            }
            case BONFIRE ->
                tribe.bonfire = b;
            case PEN ->
                tribe.pen = b;
            case HEALER ->
                tribe.healer = b;
            case WELL ->
                tribe.well = b;
            case MILL ->
                tribe.mill = b;
            case BAKERY ->
                tribe.bakery = b;
            case FORGE ->
                tribe.forge = b;
            case SHRINE ->
                tribe.shrine = b;
            case LIBRARY ->
                tribe.library = b;
            case MONUMENT ->
                tribe.monument = b;
            case WORKSHOP ->
                tribe.workshop = b;
            case MARKET ->
                tribe.market = b;
            case TOWNHALL ->
                tribe.townhall = b;
            case TAVERN ->
                tribe.tavern = b;
            default -> {
            }
        }
    }

    /**
     * WSPOLNA budowa kazdego budynku: dojscie -> plac (koszt z gory) -> postep
     * -> slot.
     */
    private void buildAct(double dt, Simulation sim) {
        Building.Type type = typeForTask(task);
        if (type == null) {
            task = Task.NONE;
            return;
        }
        if (site != null && site.type != type) {
            task = taskForType(site.type);   // najpierw dokoncz wczesniejszy plac
            targetBuilding(site);
            return;
        }
        if (site != null) {
            tx = site.x + 0.5;
            ty = site.y + 0.5;
        }
        moveToward(dt, sim);
        if (dist(tx, ty) < REACH) {
            if (site == null) {
                // chaty sa prywatne - kazdy stawia swoja; blokada dubli dotyczy
                // tylko wspolnych budowli osady
                // wlasny dach NIE blokuje budowy - chaty stawia sie takze dla sasiadow
                boolean blocked = type != Building.Type.HUT && slotOf(type) != null;
                if (type == Building.Type.HUT) {
                    // najwyzej 3 place chat naraz: kazdy zamraza 5 drewna, a niedokonczone
                    // rusztowania wysysaly caly surowiec osady (18 placow = 90 drewna)
                    blocked |= sim.hutSitesNear(tribe.homeX, tribe.homeY) >= 5;
                } else {
                    blocked |= siteExists(sim, type);
                }
                if (blocked) {
                    buildSpot = null;
                    task = Task.NONE;
                    return;
                }
                if (!takeCost(siteCost(type))) {
                    buildSpot = null;
                    task = Task.NONE;        // zapasy stopnialy w drodze
                    return;
                }
                site = new Building(type, (int) Math.round(tx), (int) Math.round(ty), rng.nextLong());
                sim.addBuilding(site);       // plac budowy widoczny w swiecie
            }
            site.progress = Math.min(1.0, site.progress + BUILD_SPEED / buildEffort(type)
                    * tribe.constructionSpeedBonus() * expBonus()
                    * (1 + 0.3 * techTier() + (role == Role.BUILDER ? 0.5 : 0)) * dt);
            if (site.progress >= 1.0) {
                assignSite(sim, site);
                site = null;
                buildSpot = null;            // plac ukonczony - kolejna budowa dostanie nowy kafel
                buildSpotType = null;
                task = Task.NONE;
            }
        }
    }

    /**
     * Zapomnij o zniszczonej budowli - koniec chat-widm i placow, ktorych nie
     * ma.
     */
    public void forgetBuilding(Building b) {
        if (hut == b) {
            hut = null;
        }
        if (site == b) {
            site = null;
        }
    }

    /**
     * Czy mieszkaniec nie ma wlasnego dachu przy aktualnym centrum osady?
     */
    public boolean homeless() {
        return adult() && !hutNearHome();
    }

    /**
     * Uchodzca przygarniety przez inna osade: zapomina dawny dom, place i
     * wrogow, zaczyna od nowa pod nowym sztandarem (zmienia sie tez barwa
     * stroju).
     */
    public void joinTribe(Tribe t) {
        this.tribe = t;
        this.group = t.id;
        this.hut = null;
        this.site = null;
        this.task = Task.NONE;
        this.raidTribe = null;
        this.tradeTribe = null;
        this.combatTarget = null;
    }

    /**
     * Mnoznik wprawy: nowicjusz 1.0, mistrz 1.45. Dotyczy tylko zadan zgodnych
     * z rola.
     */
    public double expBonus() {
        return 1.0 + 0.45 * exp;
    }

    /**
     * Odwaga podniesiona obecnoscia wodza: przy nim ludzie bija sie smielej.
     */
    public double effectiveBravery(Simulation sim) {
        return sim.leaderNear(this, 14) ? Math.min(2.0, bravery * 1.35) : bravery;
    }
    
    /** Ile NPC ma FAKTYCZNIE do oddania. Jedzenie do progu zostawia sobie na droge,
     *  wiec warunek oparty na carry() zapetlal go pod spichlerzem w nieskonczonosc. */
    private int surplus() {
        return inv[Resource.WOOD.ordinal()] + inv[Resource.STONE.ordinal()]
                + inv[Resource.GOLD.ordinal()] + inv[Resource.SAND.ordinal()]
                + inv[Resource.HERB.ordinal()]
                + Math.max(0, inv[Resource.FOOD.ordinal()] - KEEP_FOOD);
    }
    
    /** Kafel zaklepany pod budowe (null = NPC niczego nie stawia). */
    public int[] buildSpotTile() {
        return buildSpot;
    }
    
    /** Pozycja w kolumnie marszowej: trzy szeregi w rzedzie, kolejne rzedy z tylu. */
    private double[] formationPos(double cx, double cy, double dirX, double dirY) {
        double len = Math.hypot(dirX, dirY);
        if (len < 1e-6) {
            dirX = 1;
            dirY = 0;
            len = 1;
        }
        double fx = dirX / len, fy = dirY / len;      // kierunek marszu
        double sx = -fy, sy = fx;                      // w bok
        int slot = Math.max(0, formationSlot);
        int rank = slot / 3, file = slot % 3 - 1;
        return new double[]{cx - fx * rank * 1.7 + sx * file * 1.5,
            cy - fy * rank * 1.7 + sy * file * 1.5};
    }
}
