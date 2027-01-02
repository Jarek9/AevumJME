package pl.aevum.sim;

import pl.aevum.npc.Npc;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Plemię: wspólny magazyn zasobów + dom (centrum terytorium).
 */
public class Tribe implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public final int id;
    public double homeX, homeY;
    public Building granary;
    public Building bonfire;     // plac zgromadzeń / ognisko
    public Building pen;         // zagroda dla zwierząt
    public Building healer;      // chata zielarki
    public Building well;        // studnia (woda w osadzie)
    public Building mill;        // mlyn (zboze -> maka)
    public Building bakery;      // piekarnia (maka -> chleb)
    public Building forge;       // kuznia (lepsza bron z kamienia i zlota)
    public Building shrine;      // kapliczka (kult, morale)
    public Building library;     // biblioteka (wiedza)
    public Building monument;    // pomnik (prestiz)
    public Building workshop;    // warsztat (ubrania z welny)
    public Building market;      // rynek (centrum handlowe)
    public Building townhall;    // ratusz (centrum administracyjne)
    public Building tavern;      // karczma (centrum rozrywki, przyspiesza rozmnażanie)
    public double knowledge;
    public double prestige;      // duma/slawa z pomnikow
    public int livestock;        // liczba oswojonych zwierząt w zagrodzie
    public double penYield;      // akumulator produkcji jedzenia z zagrody
    public double morale = 0.4;  // 0..1, podnoszone integracją, opada z czasem
    public Diplomacy diplomacy;
    public final Set<Tech> researchedTechs = EnumSet.noneOf(Tech.class);
    public Tech currentResearch;          // null = brak badań
    public int researchProgress;          // jednostki zasobów zebrane do celu
    public boolean researchBoosted;       // czy w tej sekundzie zużyto surowce na przyspieszenie
    public int allianceCount;             // liczba aktywnych sojuszy (statystyka)
    public int fortLevel;        // poziom fortyfikacji wokół spichlerza
    public boolean threatened;
    public boolean quarantineActive = false; // Blokada osady podczas epidemii
    public Npc leader;
    public double routUntil;      // do kiedy oddzial jest w rozsypce (ucieka do domu)
    public int warbandLosses;     // polegli w biezacej wyprawie - podstawa zalamania szyku
    public double unlitFor;   // jak dlugo ognisko jest zimne (karencja przed wpisem do kroniki)

    // Stałe zleceń gospodarczych
    private static final int FIELD_TARGET = 6;
    private static final int FIELD_RADIUS = 12;
    private static final int FOOD_RESERVE_TARGET = 12;
    private static final int RAID_NEED_STOCK = 3;
    private static final int MILL_FOOD_NEED = 8;    // ile surowego ziarna trzeba, by wpadło na myśl o młynie
    private static final double MONUMENT_KNOWLEDGE = 0.5;

// --- STAŁE KOSZTÓW I LIMITÓW PRZETWÓRSTWA ---
    private static final int GRAIN_RESERVE = 4;      // tyle ziarna plemie trzyma na surowo (nie mieli poniżej tego)
    private static final int FLOUR_CAP = 6;          // nie produkuj mąki ponad ten zapas w magazynie

    private static final int MILL_WOOD = 6;          // koszt budowy młyna
    private static final int MILL_STONE = 4;

    private static final int BAKERY_WOOD = 6;        // koszt budowy piekarni
    private static final int BAKERY_STONE = 3;

    private static final int SHRINE_STONE = 5;          // koszt kapliczki
    private static final int WORKSHOP_WOOD = 5;         // koszt warsztatu
    private static final int WORKSHOP_STONE = 2;
    private static final int MARKET_WOOD = 8;
    private static final int MARKET_STONE = 4;
    private static final int FORGE_STONE = 6;
    public static final int TOWNHALL_WOOD = 12;
    public static final int TOWNHALL_STONE = 8;
    private static final int BASE_GRANARY_CAPACITY = 200;

    private final int[] stock = new int[Resource.values().length];

    public double spoilAcc;            // ulamki zepsutej zywnosci miedzy tickami
    public double bonfireFuel;         // sekundy palenia pozostale z dolozonego drewna

    /**
     * Czy ognisko realnie plonie (jest i ma opal)?
     */
    public boolean bonfireLit() {
        return bonfire != null && !bonfire.unlit;
    }
    public double migrationPressure;   // narastajaca presja srodowiska (0 = dobrostan)
    public double migrateCooldown;     // blokada ponownej wedrowki tuz po przenosinach
    public String name;   // imie osady (nadawane przez Simulation; null w starych zapisach = fallback #id)
    public double musterX, musterY;   // punkt zbiorki oddzialu
    public boolean mustering;         // trwa zwolywanie wojow
    public boolean warbandOut;        // oddzial wyruszyl w pole
    public double musterTimer;        // ile jeszcze czekamy na maruderow
    public int routCount;        // ile razy oddzial zalamal sie w biezacej wojnie
    public double peaceUntil;    // do kiedy pokoj jest chroniony przed ponownym zaognieniem
    public double devotion;   // -1 (trwoga przed bogiem) .. +1 (milosc do boga)
    public double zeal;       // 0 (bog zapomniany) .. 1 (zarliwosc)
    public double musterCooldown;
    public boolean crowdedReported;   // zatrzask: wpis o przeludnieniu tylko przy zmianie stanu

    // Nowy system zleceń
    public List<TribeJob> currentJobs = new ArrayList<>();

    // NOWOŚĆ: Pula opuszczonych chat po zmarłych NPC
    public List<Building> freeHuts = new ArrayList<>();

    public Tribe(int id, double homeX, double homeY) {
        this.id = id;
        this.homeX = homeX;
        this.homeY = homeY;
        this.diplomacy = new Diplomacy(id);
    }

    public void deposit(Resource r, int n) {
        if (n > 0) {
            if (r == Resource.FOOD) {
                // Pojemność rośnie wraz z technologią ARCHITECTURE i POTTERY;
                // BEZ spichlerza plemie utrzyma tylko podreczny zapas (zniszczony magazyn = glod)
                int maxFood = granary != null
                        ? (int) (BASE_GRANARY_CAPACITY * storageBonus() * foodStorageBonus())
                        : 12;
                int space = maxFood - stock[r.ordinal()];
                if (space > 0) {
                    stock[r.ordinal()] += Math.min(n, space);
                } // brak miejsca = nadwyżka przepada (NPC i tak jest syty)
            } else {
                stock[r.ordinal()] += n;
            }
        }
    }

    public boolean take(Resource r, int n) {
        if (stock[r.ordinal()] >= n) {
            stock[r.ordinal()] -= n;
            return true;
        }
        return false;
    }

    public int stock(Resource r) {
        return stock[r.ordinal()];
    }

    public void generateJobs(Simulation sim) {
        currentJobs.clear();
        int pop = sim.tribePopulation(id);
        int homeless = sim.homelessCount(id);
        int food = stock(Resource.FOOD);
        int wood = stock(Resource.WOOD);
        int stone = stock(Resource.STONE);
        // UWAGA: woodLocked blokowal CALA sekcje rozwoju na zawsze - w rosnacej osadzie
        // zawsze jest ktos bezdomny, a drewno rzadko przekracza 15. Teraz blokada wchodzi
        // tylko przy realnym kryzysie mieszkaniowym.
        boolean canDevelop = pop >= 8 && granary != null;
        // REZERWA KAMIENIA: wojsko dojadalo kazda dostawe przy progach 4 i 8, wiec
        // na mlyn (wiekszy koszt) nigdy nie starczalo. Rezerwa znika sama, gdy kluczowe
        // budowle stana - to nie jest blokada na stale, jak nieszczesny woodLocked.
        // rezerwa idzie PRZEZ CALY lancuch: kazda budowla czeka na poprzednika,
        // wiec bez tego pekalo pierwsze ogniwo i reszta nie powstawala nigdy
        int stoneReserve = 0;
        if (mill == null) {
            stoneReserve = MILL_STONE;
        } else if (bakery == null) {
            stoneReserve = BAKERY_STONE;
        } else if (workshop == null) {
            stoneReserve = WORKSHOP_STONE;
        } else if (market == null) {
            stoneReserve = MARKET_STONE;
        } else if (townhall == null) {
            stoneReserve = TOWNHALL_STONE;
        } else if (forge == null) {
            stoneReserve = FORGE_STONE;
        }
        // === 0. SYTUACJE NADZWYCZAJNE ===
        Building dmg = damagedBuilding();
        if (dmg != null) {
            addJob(Npc.taskForType(dmg.type), 88, homeX, homeY);   // odbudowa po kataklizmie
        }
        if (well != null && sim.nearestFire(homeX, homeY, 28) != null) {
            for (int i = 0; i < 3; i++) {
                addJob(Npc.Task.DOUSE, 92, homeX, homeY);          // pozar przy osadzie
            }
        }
        if (mustering) {
            for (int i = 0; i < 2; i++) {
                addJob(Npc.Task.MUSTER, 76, musterX, musterY);     // zbiorka oddzialu
            }
        }

        // === 1. JEDZENIE ===
        int needFields = Math.max(FIELD_TARGET, pop / 2);          // jedno pole na dwoch ludzi
        int haveFields = sim.cropCountNear(homeX, homeY, FIELD_RADIUS);
        if (haveFields < needFields) {
            int sowJobs = Math.min(4, 1 + (needFields - haveFields) / 2);
            for (int i = 0; i < sowJobs; i++) {
                addJob(Npc.Task.SOW, (food < 8 ? 95 : 88) - i, homeX, homeY);
            }
        }
        if (haveFields > 0) {
            int rush = sim.seasonalWarmth() < 0.55 ? 15 : 5;       // jesienia zniwa pilniejsze
            // ZNIWA MUSZA SKALOWAC SIE Z OSADA: jedno zlecenie = jeden zniwiarz naraz,
            // wiec przy 55 mieszkancach zapasy topnialy szybciej, niz jeden czlowiek zbieral
            int harvJobs = Math.max(1, Math.min(6, pop / 8));
            for (int i = 0; i < harvJobs; i++) {
                addJob(Npc.Task.HARVEST, (food < 8 ? 95 : 70) + rush - i, homeX, homeY);
            }
            if (sim.pestsNear(homeX, homeY, FIELD_RADIUS + 4)) {
                addJob(Npc.Task.HUNT, 78, homeX, homeY);           // zwierzyna na polach
            }
        }
        if (food < RAID_NEED_STOCK) {
            if (stock(Resource.GOLD) >= 2) {
                addJob(Npc.Task.TRADE, 100, homeX, homeY);         // desperacki zakup
            }
            addJob(Npc.Task.RAID, 95, homeX, homeY);
        }
        if (food < 6) {
            addJob(Npc.Task.FORAGE, 65, homeX, homeY);
        }
        if (food < 10) {
            addJob(Npc.Task.HUNT, 65, homeX, homeY);
        } else if (food < 20) {
            addJob(Npc.Task.HUNT, 40, homeX, homeY);
        }
        if (pen != null && livestock < 8
                && (sim.seasonalWarmth() > 0.45 || food > 40)) {
            addJob(Npc.Task.TAME, 45, homeX, homeY);
        }

        // === 2. SUROWCE: priorytet z RELATYWNEGO niedoboru, nie ze stalego warunku ===
        if (sim.seasonalWarmth() < 0.45 && wood < 8) {
            addJob(Npc.Task.GATHER_WOOD, 85, homeX, homeY);        // opal na mrozy - realny kryzys
        }
        if (wood < 10) {                                            // drewno na wyczerpaniu
            addJob(Npc.Task.GATHER_WOOD, 72, homeX, homeY);
            addJob(Npc.Task.GATHER_WOOD, 68, homeX, homeY);
        } else if (wood < 30) {                                     // uzupelnianie zapasu
            addJob(Npc.Task.GATHER_WOOD, 58, homeX, homeY);
        }
        if (stone < 10) {                                           // KAMIEN musi konkurowac z drewnem,
            addJob(Npc.Task.GATHER_MINERAL, 70, homeX, homeY);      // inaczej zbieracze zawsze wybieraja las
            addJob(Npc.Task.GATHER_MINERAL, 66, homeX, homeY);
        } else if (stone < 30) {
            addJob(Npc.Task.GATHER_MINERAL, 56, homeX, homeY);
        }
        if (stock(Resource.GOLD) < 6) {
            addJob(Npc.Task.GATHER_MINERAL, 64, homeX, homeY);      // zloto: kuznia, ksiegi, Pomnik
        }

        // === 3. PODSTAWOWA ZABUDOWA ===
        if (bonfire == null && wood >= Npc.BONFIRE_WOOD) {
            addJob(Npc.Task.BUILD_BONFIRE, 100, homeX, homeY);
        }
        if (well == null && wood >= 4 && stone >= 4) {
            addJob(Npc.Task.BUILD_WELL, 95, homeX, homeY);
        }
        if (pen == null && wood >= 6) {
            addJob(Npc.Task.BUILD_PEN, 90, homeX, homeY);
        }
        if (healer == null && wood >= 6) {
            addJob(Npc.Task.BUILD_HEALER, 80, homeX, homeY);
        }
        if (shrine == null && stone >= SHRINE_STONE) {
            addJob(Npc.Task.BUILD_SHRINE, 42, homeX, homeY);   // sam kamien, a otwiera sciezke wiedzy
        }
        if (homeless >= 1 && wood >= Npc.HUT_WOOD_COST) {
            // pilne dopiero, gdy bez dachu jest znaczna czesc osady - inaczej chaty
            // z wysokim priorytetem blokowaly cala pozostala rozbudowe
            boolean kryzys = homeless > Math.max(3, pop / 3);
            int hutJobs = kryzys ? 4 : 2;
            int hutPrio = kryzys ? 76 : 54;
            for (int i = 0; i < hutJobs; i++) {
                addJob(Npc.Task.BUILD_HUT, hutPrio, homeX, homeY);
            }
        }

        // === 4. WOJSKO ===
        if (forge == null && wood >= 4 && stone >= 6 && stock(Resource.GOLD) >= 2) {
            addJob(Npc.Task.BUILD_FORGE, 85, homeX, homeY);
        }
        if (threatened && granary != null) {
            if (forge != null && stone >= 3 && stock(Resource.GOLD) >= 1) {
                addJob(Npc.Task.FORGE_ARM, 85, homeX, homeY);
            }
            // uzbrojenie zjadalo KAZDE dwie sztuki kamienia, jakie dotarly do spichlerza,
            // wiec na budowle nigdy nic nie zostawalo (log: stone 0 -> 2 -> ARM -> 0)
            if (wood >= 2 && stone >= stoneReserve + 6) {
                addJob(Npc.Task.ARM, 68, homeX, homeY);
            }
            if (fortLevel < 5 && stone >= stoneReserve + 8) {
                addJob(Npc.Task.FORTIFY, 62, homeX, homeY);   // ponizej zbiorki kamienia (70)
            }
        }
        if (pop >= 15 && sim.hasEnemies(id)) {
            for (int i = 0; i < 3; i++) {
                addJob(Npc.Task.RAID, 70, homeX, homeY);           // oddzial, nie samotnik
            }
        }

        // === 5. PRZETWORSTWO I RZEMIOSLO ===
        if (bakery != null && stock(Resource.FLOUR) > 0) {
            addJob(Npc.Task.BAKE, 85, homeX, homeY);
        }
        if (mill != null && food > GRAIN_RESERVE && stock(Resource.FLOUR) < FLOUR_CAP) {
            addJob(Npc.Task.MILL_GRAIN, 80, homeX, homeY);
        }
        if (mill == null && granary != null && food >= 5
                && wood >= MILL_WOOD && stone >= MILL_STONE) {
            addJob(Npc.Task.BUILD_MILL, 90, homeX, homeY);
        }
        if (bakery == null && mill != null && wood >= BAKERY_WOOD && stone >= BAKERY_STONE) {
            addJob(Npc.Task.BUILD_BAKERY, 90, homeX, homeY);
        }
        // sama zagroda wystarczy - stado waha sie (wilki, zimowy glod, zniszczona zagroda),
        // wiec warunek "livestock > 0" trafial w chwile, gdy akurat bylo zero
        if (workshop == null && pen != null
                && wood >= WORKSHOP_WOOD && stone >= WORKSHOP_STONE) {
            addJob(Npc.Task.BUILD_WORKSHOP, 85, homeX, homeY);
        }
        if (workshop != null && livestock > 0 && sim.unclothedCount(id) > 0) {
            addJob(Npc.Task.MAKE_CLOTHES, sim.seasonalWarmth() < 0.60 ? 80 : 35, homeX, homeY);
        }

        // === 6. HANDEL ===
        if (market == null && wood >= MARKET_WOOD && stone >= MARKET_STONE) {
            addJob(Npc.Task.BUILD_MARKET, 75, homeX, homeY);
        }
        if (market != null && stock(Resource.GOLD) >= 2 && food < FOOD_RESERVE_TARGET * 2) {
            addJob(Npc.Task.TRADE, 50, homeX, homeY);
        }

        // === 7. OPIEKA, WIEDZA, WIARA ===
        if (food >= 4) {
            int nurse = Math.max(1, Math.min(4, pop / 12));   // jedna opiekunka na kilkanascie osob
            for (int i = 0; i < nurse; i++) {
                addJob(Npc.Task.NURTURE, 55 - i, homeX, homeY);
            }
        }
        if (healer != null && stock(Resource.HERB) < 4) {
            addJob(Npc.Task.GATHER_HERB, 70, homeX, homeY);        // bez ziol zielarka nie leczy
        }
        if (library != null && knowledge < 1.0) {
            addJob(Npc.Task.RESEARCH, 45, homeX, homeY);
        }
        if (pop >= 8 && knowledge < 0.8 && !threatened) {
            addJob(Npc.Task.EXPLORE, 35, homeX, homeY);
        }
        if (morale < 0.65 && sim.nearestGrave(homeX, homeY, 45) != null) {
            addJob(Npc.Task.MOURN, 38, homeX, homeY);
        }
        if (zeal > 0.35 && devotion > 0.2 && sim.nearestHolySite(homeX, homeY, 70) != null) {
            addJob(Npc.Task.PILGRIM, 42 + (int) (30 * zeal), homeX, homeY);
        }
        if (zeal > 0.4 && devotion < -0.3 && shrine != null && food > 20) {
            addJob(Npc.Task.WORSHIP, 55 + (int) (25 * zeal), homeX, homeY);
        }

        // === 8. ROZWOJ (dopiero gdy osada stoi na nogach) ===
        if (canDevelop) {
            if (library == null && knowledge >= 0.2 && !threatened && wood >= 5 && stone >= 4) {
                addJob(Npc.Task.BUILD_LIBRARY, 60, homeX, homeY);
            }
            if (monument == null && knowledge >= MONUMENT_KNOWLEDGE   // takze w czasie wojny: wroga ma sie prawie zawsze
                    && stone >= 14 && stock(Resource.GOLD) >= 4) {
                addJob(Npc.Task.BUILD_MONUMENT, 50, homeX, homeY);
            }
            if (townhall == null && market != null && wood >= TOWNHALL_WOOD && stone >= TOWNHALL_STONE) {
                addJob(Npc.Task.BUILD_TOWNHALL, 62, homeX, homeY);
            }
            if (tavern == null && wood >= 8 && stone >= 4) {
                addJob(Npc.Task.BUILD_TAVERN, 48, homeX, homeY);
            }
        }

        if (id == 0 && sim.elapsed % 8 < 1.1) {
            java.util.List<TribeJob> dbg = new java.util.ArrayList<>(currentJobs);
            dbg.sort((p, q) -> Double.compare(q.priority, p.priority));
//            System.out.println("JOBS pop=" + pop + " food=" + food + " wood=" + wood
//                    + " stone=" + stone + " gold=" + stock(Resource.GOLD)
//                    + " know=" + String.format("%.2f", knowledge)
//                    + " mill=" + (mill != null) + " market=" + (market != null)
//                    + " -> " + dbg);
        }

        applyPassiveEffects();
    }

    /**
     * Pasywne dobrodziejstwa budowli - to NIE sa zlecenia, wiec nie moga wisiec
     * wewnatrz warunkow tablicy prac (dotad gasly razem z blokiem rozwoju).
     */
    private void applyPassiveEffects() {
        if (library != null) {
            knowledge = Math.min(1.0, knowledge + 0.0005);
        }
        if (shrine != null) {
            morale = Math.min(1.0, morale + 0.0008);
        }
        if (prestige > 40) {
            morale = Math.min(1.0, morale + 0.001);   // kultura kwitnie
        }
    }

    private void addJob(Npc.Task task, double priority, double x, double y) {
        if (task == null || task == Npc.Task.NONE) {
            return;   // puste zlecenie wygrywalo licytacje i paralizowalo cala osade
        }
        currentJobs.add(new TribeJob(task, priority, x, y));
    }

    public List<TribeJob> getAvailableJobs() {
        List<TribeJob> available = new ArrayList<>();
        for (TribeJob job : currentJobs) {
            if (!job.claimed) {
                available.add(job);
            }
        }
        return available;
    }

    /**
     * Czy osada ma zbadaną daną technologię?
     */
    public boolean hasTech(Tech t) {
        return researchedTechs.contains(t);
    }

    /**
     * Mnożnik plonów z technologii AGRICULTURE.
     */
    public float cropBonus() {
        return hasTech(Tech.AGRICULTURE) ? 1f + Tech.AGRICULTURE.bonus : 1f;
    }

    public float buildingHpBonus() {
        return hasTech(Tech.MASONRY) ? 1f + Tech.MASONRY.bonus : 1f;
    }

    /**
     * Mnożnik szybkości budowy z MASONRY + ENGINEERING.
     */
    public float constructionSpeedBonus() {
        float bonus = hasTech(Tech.MASONRY) ? Tech.MASONRY.bonus * 0.5f : 0f;
        if (hasTech(Tech.ENGINEERING)) {
            bonus += Tech.ENGINEERING.bonus * 0.7f;
        }
        return 1f + bonus;
    }

    /**
     * Mnożnik zdrowia NPC z HERBALISM.
     */
    public float healthBonus() {
        return hasTech(Tech.HERBALISM) ? 1f + Tech.HERBALISM.bonus : 1f;
    }

    /**
     * Mnożnik obrażeń z METALLURGY.
     */
    public float damageBonus() {
        return hasTech(Tech.METALLURGY) ? 1f + Tech.METALLURGY.bonus : 1f;
    }

    public float storageBonus() {
        return hasTech(Tech.ARCHITECTURE) ? 1f + Tech.ARCHITECTURE.bonus : 1f;
    }

    /**
     * Mnożnik produkcji jedzenia z zagrody dla zwierząt (ANIMAL_HUSBANDRY).
     */
    public float livestockBonus() {
        return hasTech(Tech.ANIMAL_HUSBANDRY) ? 1f + Tech.ANIMAL_HUSBANDRY.bonus : 1f;
    }

    /**
     * Mnożnik szybkości prowadzenia badań naukowych (WRITING + biblioteka).
     */
    public float researchSpeedBonus() {
        float bonus = hasTech(Tech.WRITING) ? 1f + Tech.WRITING.bonus : 1f;
        if (this.library != null) {
            bonus += 0.15f;
        }
        return bonus;
    }

    /**
     * Mnożnik efektywności przechowywania jedzenia (POTTERY).
     */
    public float foodStorageBonus() {
        return hasTech(Tech.POTTERY) ? 1f + Tech.POTTERY.bonus : 1f;
    }

    public boolean canTrade() {
        return hasTech(Tech.TRADE);
    }

//    public boolean areAlliedTo(int otherTribeId) {
//        // Uproszczone sprawdzenie relacji dla aury (odwrócone wywołanie do Simulation)
//        // Jeśli Simulation nie jest tu dostępne, można to rozwiązać przekazując relacje z zewnątrz.
//        // W ostateczności wystarczy sprawdzić wewnętrzną mapę sojuszy z klasy Diplomacy, jeśli istnieje.
//        return this.diplomacy != null && this.diplomacy.isAllied(otherTribeId);
//    }
    private void readObject(java.io.ObjectInputStream in)
            throws java.io.IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (currentJobs == null) {
            currentJobs = new ArrayList<>();    // pola z nowszych wersji gry - stare zapisy maja null
        }
        if (freeHuts == null) {
            freeHuts = new ArrayList<>();
        }
        if (diplomacy == null) {
            diplomacy = new Diplomacy(id);
        }
    }

    /**
     * Pierwsza uszkodzona budowla osady (trzesienie ziemi) - cel odbudowy.
     */
    public Building damagedBuilding() {
        // BEZ granary: nie ma zadania jego budowy (powstaje przy migracji), wiec
        // zlecenie naprawy zamienialo sie w puste Task.NONE
        Building[] slots = {bonfire, pen, healer, well, mill, bakery, forge,
            shrine, library, monument, workshop, market, townhall, tavern};
        for (Building b : slots) {
            if (b != null && b.progress < 1.0) {
                return b;
            }
        }
        return null;
    }
}
