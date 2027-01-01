package pl.aevum.sim;

/** Pszczoła: leci do kwiatka, chwilę przy nim krąży, leci do kolejnego. */
public class Bee implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public double x, y;
    public double heading;             // kierunek lotu (do celu) - do lustrzenia sprite'a
    private double tx, ty;
    private double hover;
    private double wobble;

    public Bee(double x, double y) {
        this.x = x; this.y = y; this.tx = x; this.ty = y;
        this.wobble = Math.random() * Math.PI * 2;
    }

    public void update(double dt, Simulation sim) {
        wobble += dt * 8;
        if (hover > 0) {
            hover -= dt;
            x += Math.cos(wobble) * 0.06 * dt;
            y += Math.sin(wobble * 1.3) * 0.06 * dt;
            if (hover <= 0) pickFlower(sim);
            return;
        }
        double dx = tx - x, dy = ty - y;
        double d = Math.hypot(dx, dy);
        if (d < 0.2) { hover = 0.6 + sim.rng().nextDouble() * 1.4; return; }
        heading = Math.atan2(dy, dx);   // patrzy tam, dokad leci (cel, nie wobble - bez trzepotania)
        double sp = Math.min(2.2 * dt, d);
        x += dx / d * sp + Math.cos(wobble) * 0.02;
        y += dy / d * sp + Math.sin(wobble) * 0.02;
    }

    private void pickFlower(Simulation sim) {
        Flora f = sim.randomFlowerNear(x, y, 14, sim.rng());
        if (f != null) { tx = f.x; ty = f.y; }
        else { tx = x + (sim.rng().nextDouble() * 2 - 1) * 5; ty = y + (sim.rng().nextDouble() * 2 - 1) * 5; }
    }
    
    /** Przebudzenie po zimie: zapomnij stary cel (kwiat dawno zwiedl). */
    public void wake() {
        tx = x;
        ty = y;
        hover = 0;
    }
    
}