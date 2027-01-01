package pl.aevum.sim;

/** Budowla stawiana przez NPC. Wygląd losowany z shapeSeed -> każda inna. */
public class Building implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

public enum Type { HUT, GRANARY, BONFIRE, PEN, HEALER, WELL, MILL, BAKERY, FORGE,
        SHRINE, LIBRARY, MONUMENT, WORKSHOP, MARKET, TOWNHALL, TAVERN }

    public final Type type;
    public final int x, y;
    public final long shapeSeed;
    public double progress; // 0..1; 1 = gotowa
    public double abandonedAt = -1;   // czas porzucenia (-1 = przy zywej osadzie); rozpad ruiny
    public boolean unlit;             // ognisko wygaslo z braku opalu (domyslnie false = plonie)

    public Building(Type type, int x, int y, long shapeSeed) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.shapeSeed = shapeSeed;
    }
}