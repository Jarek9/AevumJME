package pl.aevum.sim;

/**
 * Osiągnięcia gracza — sprawdzane w pętli symulacji, wyzwalają toast.
 */
public enum Achievement {
    FIRST_TRIBE("ach.first_tribe"),
    POP_20("ach.pop_20"),
    POP_50("ach.pop_50"),
    ALL_TECH("ach.all_tech"),
    FIRE_POWER("ach.fire_power"),
    BLOOM_USED("ach.bloom_used"),
    QUAKE_USED("ach.quake_used"),
    THREE_TRIBES("ach.three_tribes"),
    ALLIANCE_MADE("ach.alliance_made"),
    SURVIVE_WINTER("ach.survive_winter"),
    GOLD_MINE("ach.gold_mine"),
    BUILDER_5("ach.builder_5"),
    WINTER_WAR("ach.winter_war"),
    SCENARIO_WINTER("ach.scenario_winter"),   // ukonczona Sroga zima
    SCENARIO_RACE("ach.scenario_race"),       // ukonczony Wyscig do Pomnika
    SCENARIO_BARREN("ach.scenario_barren"),  // ukonczona Ziemia jalowa
    SCENARIO_DELUGE("ach.scenario_deluge"),   // ukonczony Potop
    SCENARIO_NIGHT("ach.scenario_night"),     // ukonczona Dluga noc
    SCENARIO_BLAZE("ach.scenario_blaze");     // ukonczona Pozoga

    public final String key;

    Achievement(String key) {
        this.key = key;
    }
}
