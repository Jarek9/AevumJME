package pl.aevum.sim;

/** Uprawa: zasiana na kaflu, rośnie z czasem (tempo zależne od gleby), po dojrzeniu daje plon. */
public class Crop implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public final int x, y;
    public final long shapeSeed;
    public double growth;            // 0..1
    public final double growthRate;
    public boolean dead;

    public Crop(int x, int y, long shapeSeed, double soil) {
        this.x = x;
        this.y = y;
        this.shapeSeed = shapeSeed;
        this.growthRate = 0.010 + 0.020 * soil; // lepsza gleba = szybszy wzrost
    }

    public boolean mature() { return growth >= 1.0; }

    public void grow(double dt) {
        if (growth < 1.0) growth = Math.min(1.0, growth + growthRate * dt);
    }
}