package pl.aevum.sim;

/** Drzewo: rośnie, rozsiewa się, starzeje i umiera. Czas życia indywidualny + zależny od gleby. */
public class Tree implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public final int x, y;
    public final long shapeSeed;
    public double size;
    public double age;
    public final double maxSize;
    public final double growthRate;
    public final double lifeSpan;
    public boolean dead;

    public Tree(int x, int y, double size, long shapeSeed, double soil) {
        this.x = x;
        this.y = y;
        this.shapeSeed = shapeSeed;
        this.maxSize    = (0.45 + 0.55 * soil) * (0.8 + 0.4 * rnd(shapeSeed, 1));
        this.growthRate = (0.02 + 0.05 * soil) * (0.7 + 0.6 * rnd(shapeSeed, 2));
        this.lifeSpan   = (120 + soil * 180) * (0.6 + 0.9 * rnd(shapeSeed, 3));
        this.size = Math.min(size, maxSize);
    }

    public void grow(double dt) {
        age += dt;
        if (size < maxSize) size = Math.min(maxSize, size + growthRate * dt);
    }

    private static double rnd(long s, int salt) {
        long h = s + salt * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 30); h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27); h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) (1L << 53);
    }
}