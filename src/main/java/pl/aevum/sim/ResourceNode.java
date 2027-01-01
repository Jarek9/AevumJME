package pl.aevum.sim;

/** Złoże surowca mineralnego (kamień/złoto/piasek). Wyczerpuje się po wydobyciu. */
public class ResourceNode implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type { STONE, GOLD, SAND }

    public final Type type;
    public final int x, y;
    public final long shapeSeed;
    public int amount;
    public boolean depleted;

    public ResourceNode(Type type, int x, int y, long shapeSeed, int amount) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.shapeSeed = shapeSeed;
        this.amount = amount;
    }
}