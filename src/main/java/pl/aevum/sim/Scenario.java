package pl.aevum.sim;

/** Preset rozgrywki: parametry startowe swiata + warunek zwyciestwa.
 *  Wybierany na ekranie tytulowym; SANDBOX = klasyczna gra bez zmian. */
public final class Scenario implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public final String key;          // klucz i18n: scenario.<key>.name / .desc
    public final String fallbackName; // twardy fallback (tytul nigdy nie pokaze surowego klucza)
    public final int victoryPop;      // prog populacyjny zwyciestwa
    public final int dayLimit;        // limit dni (0 = brak; przekroczenie = przegrana)
    public final int surviveDays;     // zwyciestwo za przetrwanie N dni (0 = wylaczone)
    public final double seasonSeverity;
    public final double vegMul;
    public final double startSeason;  // faza roku na starcie: 0 wiosna, 0.25 lato, 0.5 jesien, 0.75 zima
    public final Simulation.Weather startWeather;
    public final Achievement unlockReq;   // null = dostepny od poczatku
    public final double seaLevel;         // 0 = klasyczne wybrzeza; ~0.12 = archipelag

    public final double daylightMul;

    public Scenario(String key, String fallbackName, int victoryPop, int dayLimit, int surviveDays,
                    double seasonSeverity, double vegMul, double startSeason, double seaLevel,
                    Simulation.Weather startWeather, Achievement unlockReq) {
        this(key, fallbackName, victoryPop, dayLimit, surviveDays, seasonSeverity, vegMul,
                startSeason, seaLevel, startWeather, unlockReq, 1.0);
    }

    public final double droughtBias;

    public Scenario(String key, String fallbackName, int victoryPop, int dayLimit, int surviveDays,
                    double seasonSeverity, double vegMul, double startSeason, double seaLevel,
                    Simulation.Weather startWeather, Achievement unlockReq, double daylightMul) {
        this(key, fallbackName, victoryPop, dayLimit, surviveDays, seasonSeverity, vegMul,
                startSeason, seaLevel, startWeather, unlockReq, daylightMul, 0.0);
    }

    public Scenario(String key, String fallbackName, int victoryPop, int dayLimit, int surviveDays,
                    double seasonSeverity, double vegMul, double startSeason, double seaLevel,
                    Simulation.Weather startWeather, Achievement unlockReq, double daylightMul,
                    double droughtBias) {
        this.key = key;
        this.fallbackName = fallbackName;
        this.victoryPop = victoryPop;
        this.dayLimit = dayLimit;
        this.surviveDays = surviveDays;
        this.seasonSeverity = seasonSeverity;
        this.vegMul = vegMul;
        this.startSeason = startSeason;
        this.seaLevel = seaLevel;
        this.startWeather = startWeather;
        this.unlockReq = unlockReq;
        this.daylightMul = daylightMul;
        this.droughtBias = droughtBias;
    }

    /** Nalozenie presetu na swiezo utworzona symulacje (po konstruktorze, przed startem petli). */
    public void apply(Simulation sim) {
        sim.scenarioKey = key;
        sim.victoryPop = victoryPop;
        sim.dayLimit = dayLimit;
        sim.surviveDays = surviveDays;
        sim.seasonSeverity = seasonSeverity;
        sim.godVegMul = vegMul;
        sim.daylightMul = daylightMul;
        sim.droughtBias = droughtBias;
        sim.setYearPhase(startSeason);
        sim.godSetWeather(startWeather);
    }

    public static final Scenario SANDBOX = new Scenario(
            "sandbox", "Sandbox", 50, 0, 0, 1.0, 1.0, 0.0, 0.0, Simulation.Weather.CLEAR, null);
    public static final Scenario HARSH_WINTER = new Scenario(
            "winter", "Harsh Winter", 30, 0, 60, 2.0, 0.8, 0.72, 0.0, Simulation.Weather.BLIZZARD,
            Achievement.POP_20);
    public static final Scenario MONUMENT_RACE = new Scenario(
            "race", "Monument Race", 50, 40, 0, 1.0, 1.0, 0.0, 0.0, Simulation.Weather.CLEAR,
            Achievement.SCENARIO_WINTER);
    public static final Scenario BARREN_LAND = new Scenario(
            "barren", "Barren Land", 40, 0, 0, 1.3, 0.4, 0.1, 0.0, Simulation.Weather.DROUGHT,
            Achievement.SCENARIO_RACE);
    public static final Scenario DELUGE = new Scenario(
            "deluge", "The Deluge", 35, 0, 50, 1.0, 1.1, 0.0, 0.12, Simulation.Weather.RAIN,
            Achievement.SCENARIO_BARREN);

    public static final Scenario LONG_NIGHT = new Scenario(
            "night", "The Long Night", 30, 0, 45, 1.2, 0.9, 0.5, 0.0,
            Simulation.Weather.CLEAR, Achievement.SCENARIO_DELUGE, 0.45);
    
    public static final Scenario BLAZE = new Scenario(
            "blaze", "The Great Blaze", 35, 0, 40, 1.4, 0.8, 0.25, 0.0,
            Simulation.Weather.DROUGHT, Achievement.SCENARIO_NIGHT, 1.0, 0.75);

    public static final Scenario[] ALL = {SANDBOX, HARSH_WINTER, MONUMENT_RACE, BARREN_LAND,
        DELUGE, LONG_NIGHT, BLAZE};

    
    /** Czy scenariusz odblokowany (osiagniecie zdobyte KIEDYKOLWIEK, w dowolnym swiecie). */
    public boolean unlocked() {
        if (unlockReq == null) {
            return true;
        }
        return java.util.prefs.Preferences.userRoot().node("aevum")
                .getBoolean("ach." + unlockReq.name(), false);
    }
}