
package pl.aevum.sim;


/**
 * Drzewo technologii — każda technologia odblokowuje bonusy dla osady.
 * Badanie odbywa się automatycznie (wymaga populacji + zasobów).
 */
public enum Tech {
    AGRICULTURE("tech.agriculture", 8, 30, 0.15f),           // +15% plonów z pól
    MASONRY("tech.masonry", 12, 50, 0.20f),                  // +20% wytrzymałości budynków
    HERBALISM("tech.herbalism", 10, 40, 0.10f),              // +10% skuteczność leczenia i zdrowia NPC
    TRADE("tech.trade", 15, 60, 0.0f),                       // odblokowuje handel między osadami
    METALLURGY("tech.metallurgy", 20, 80, 0.25f),            // +25% obrażeń w walce (kuźnia + metal)
    ARCHITECTURE("tech.architecture", 25, 100, 0.30f),       // +30% pojemność spichlerza
    ANIMAL_HUSBANDRY("tech.animal_husbandry", 14, 55, 0.25f),// +25% produkcja jedzenia z zagrody
    WRITING("tech.writing", 18, 70, 0.20f),                  // +20% szybkość prowadzenia badań
    POTTERY("tech.pottery", 16, 60, 0.15f),                  // +15% efektywność przechowywania jedzenia
    ENGINEERING("tech.engineering", 30, 120, 0.35f);         // +35% wytrzymałość budynków + lepsze fortyfikacje

    public final String key;
    public final int popReq;
    public final int cost;
    public final float bonus;

    Tech(String key, int popReq, int cost, float bonus) {
        this.key = key;
        this.popReq = popReq;
        this.cost = cost;
        this.bonus = bonus;
    }

    /**
     * Zwraca następną technologię w drzewie (proste drzewo liniowe z 10 poziomami).
     */
    public static Tech nextAfter(Tech current) {
        if (current == null) return AGRICULTURE;
        return switch (current) {
            case AGRICULTURE      -> MASONRY;
            case MASONRY          -> HERBALISM;
            case HERBALISM        -> TRADE;
            case TRADE            -> METALLURGY;
            case METALLURGY       -> ARCHITECTURE;
            case ARCHITECTURE     -> ANIMAL_HUSBANDRY;
            case ANIMAL_HUSBANDRY -> WRITING;
            case WRITING          -> POTTERY;
            case POTTERY          -> ENGINEERING;
            case ENGINEERING      -> null;
        };
    }

    /**
     * Sprawdza czy osada ma wystarczająco dużą populację, żeby rozpocząć badania tej technologii.
     */
    public boolean canResearch(int currentPopulation) {
        return currentPopulation >= this.popReq;
    }
}
