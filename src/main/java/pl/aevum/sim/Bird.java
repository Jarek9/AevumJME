package pl.aevum.sim;

/** Maly ptak: trzyma swoje miejsce w chmarze wokol srodka stada, czasem przysiada na drzewie. */
public class Bird implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public double x, y;
    public final int flock;
    public boolean perched;

    private double vx, vy;
    private double perchTimer;
    private double retargetTimer;

    private final double offR;   // staly promien od srodka stada (rozrzut)
    private double swirl;        // kat pozycji w stadzie - powoli krazy
    public double heading;   // kierunek lotu - renderer lustrzy sprite wg niego

    public Bird(double x, double y, int flock) {
        this.x = x; this.y = y; this.flock = flock;
        double a = Math.random() * Math.PI * 2;
        this.vx = Math.cos(a); this.vy = Math.sin(a);
        this.swirl = Math.random() * Math.PI * 2;  // kazdy ptak inny kat -> rozklad po obwodzie
        this.offR = 2.5 + Math.random() * 5.0;      // rozrzut 2.5..7.5 kafli (rozne promienie -> chmara)
    }

    public void update(double dt, Simulation sim, double cx, double cy) {
        if (perched) {
            perchTimer -= dt;
            if (perchTimer <= 0) {
                perched = false;
                double a = Math.random() * Math.PI * 2;
                vx = Math.cos(a); vy = Math.sin(a);
            }
            return;
        }

        // cel = miejsce ptaka w chmarze wokol srodka stada; chmara powoli krazy
        swirl += 0.45 * dt;
        double tx = cx + Math.cos(swirl) * offR;
        double ty = cy + Math.sin(swirl) * offR;

        double toX = tx - x, toY = ty - y;
        double dc = Math.hypot(toX, toY) + 1e-6;
        vx += (toX / dc) * 1.3 * dt + (Math.random() - 0.5) * 0.4 * dt;
        vy += (toY / dc) * 1.3 * dt + (Math.random() - 0.5) * 0.4 * dt;

        double sp = Math.hypot(vx, vy) + 1e-6;
        double target = 3.2;
        vx = vx / sp * target; vy = vy / sp * target;
        x += vx * dt; y += vy * dt;

        retargetTimer -= dt;
        if (retargetTimer <= 0) {
            retargetTimer = 2 + Math.random() * 4;
            if (Math.random() < 0.3) {
                Tree t = sim.nearestTree(x, y, 8);
                if (t != null) { x = t.x + 0.5; y = t.y + 0.5; perched = true; perchTimer = 2 + Math.random() * 5; }
            }
        }
        if (x < 1) vx = Math.abs(vx);
        if (x > sim.world().getWidth() - 2) vx = -Math.abs(vx);
        if (y < 1) vy = Math.abs(vy);
        if (y > sim.world().getHeight() - 2) vy = -Math.abs(vy);
    }
}