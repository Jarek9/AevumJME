package pl.aevum.sim;

/** Drobna roślinność: kwiaty, grzyby, jagody. Rozsiewa się, starzeje i znika. */
public class Flora implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public enum Type { FLOWER, MUSHROOM, BERRY, HERB }

    public final double x, y;
    public final Type type;
    public final long seed;   // wygląd
    public final double life;
    public double age;
    public boolean dead;

    public Flora(double x, double y, Type type, long seed, double life) {
        this.x = x;
        this.y = y;
        this.type = type;
        this.seed = seed;
        this.life = life;
    }
}
