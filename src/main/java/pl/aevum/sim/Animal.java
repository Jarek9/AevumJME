package pl.aevum.sim;

import java.util.Random;
import pl.aevum.npc.Npc;

/**
 * Zwierzę: porusza się zawsze w kierunku głowy (płynny obrót), je/poluje,
 * rozmnaża się, umiera.
 */
public class Animal implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public enum State {
        WANDER, SEEK_FOOD, FLEE, HUNT
    }

    private static final double ENERGY_MAX = 16.0;
    private static final double GRAZE = 0.9;            // jednostek trawy/s
    private static final double FOOD_PER_GRASS = 1.7;   // energia za jednostkę trawy
    private static final double MEAT_GAIN = 7.5;
    private static final double REPRO_COOLDOWN = 14.0;
    private static final double KILL_RANGE = 0.7;
    private static final double MATE_RANGE = 1.6;

    public final Species species;
    public final long shapeSeed;
    public double x, y;
    public double heading;   // kierunek "głowy" w radianach (przestrzeń kafli)
    public double age;
    public boolean dead;

    private double energy;
    private final double lifeSpan;
    private final double maturity;
    private final double metabolism;
    private double tx, ty;
    private double decisionTimer;
    private double reproCooldown;
    private State state = State.WANDER;
    private static final double WOLF_BITE = 0.30; // obrazenia/s zadawane czlowiekowi

    public Animal(Species species, double x, double y, double energy, Random rng) {
        this.species = species;
        this.x = x;
        this.y = y;
        this.tx = x;
        this.ty = y;
        this.energy = energy;
        this.heading = rng.nextDouble() * Math.PI * 2;
        this.shapeSeed = rng.nextLong();
        this.lifeSpan = species.maxAge * (0.85 + rng.nextDouble() * 0.3);
        this.maturity = lifeSpan * 0.15;
        this.metabolism = 0.30 + 0.05 * species.size + 0.04 * species.speed;
        this.decisionTimer = rng.nextDouble() * 0.4;
    }

    public void update(double dt, Simulation sim) {
        if (dead) {
            return;
        }
        age += dt;
        energy -= metabolism * dt;
        reproCooldown -= dt;
        decisionTimer -= dt;

        if (energy <= 0 || age >= lifeSpan) {
            dead = true;
            return;
        }

        if (decisionTimer <= 0) {
            decide(sim);
            decisionTimer = 0.35 + sim.rng().nextDouble() * 0.3;
        }
        steerAndMove(dt, sim);

        if (species.diet == Species.Diet.HERBIVORE) {
            if (state != State.FLEE) {
                double eaten = sim.world().eatGrass((int) Math.round(x), (int) Math.round(y), GRAZE * dt);
                energy = Math.min(ENERGY_MAX, energy + eaten * FOOD_PER_GRASS);
            }
        } else {
            Animal prey = sim.nearestPrey(this, KILL_RANGE);
            if (prey != null) {
                prey.dead = true;
                energy = Math.min(ENERGY_MAX, energy + MEAT_GAIN);
            } else if (sim.isNight()) {
                Npc human = sim.nearestVulnerableNpc(this, KILL_RANGE);
                if (human != null) {
                    human.hp -= WOLF_BITE * dt;
                    if (human.hp <= 0) {
                        human.dead = true;
                        energy = Math.min(ENERGY_MAX, energy + MEAT_GAIN);
                    }
                }
            }
        }
        tryReproduce(sim);
    }

    private void decide(Simulation sim) {
        // ZATRZYMANIE: Zaćmienie słońca dezorientuje zwierzęta
        if (sim.globalEvent.isEclipse()) {
            if (species.diet == Species.Diet.HERBIVORE) {
                state = State.WANDER;
                wander(sim); // Roślinożercy zastygają w panice
                return;
            } else {
                // Drapieżniki są zdezorientowane i mniej aktywne w dziwnym świetle
                if (energy > species.reproThreshold * 0.5) {
                    wander(sim);
                }
                return;
            }
        }

        if (species.diet == Species.Diet.HERBIVORE) {
            Animal pred = sim.nearestPredator(this, species.vision);
            if (pred != null) {
                state = State.FLEE;
                double dx = x - pred.x, dy = y - pred.y;
                double len = Math.max(0.001, Math.hypot(dx, dy));
                tx = x + dx / len * 6;
                ty = y + dy / len * 6;
            } else if (energy < ENERGY_MAX * 0.7) {
                int[] g = sim.world().findGrass((int) Math.round(x), (int) Math.round(y), (int) species.vision);
                if (g != null) {
                    state = State.SEEK_FOOD;
                    tx = g[0];
                    ty = g[1];
                } else {
                    wander(sim);
                }
            } else {
                wander(sim);
            }
        } else {
            if (energy < species.reproThreshold * 0.9) {
                Npc human = sim.isNight() ? sim.nearestVulnerableNpc(this, species.vision) : null;
                Animal prey = sim.nearestPrey(this, species.vision);
                if (human != null && (prey == null || dist2(human.x, human.y) < dist2(prey.x, prey.y))) {
                    state = State.HUNT;
                    tx = human.x;
                    ty = human.y;   // noca na samotnych ludzi
                } else if (prey != null) {
                    state = State.HUNT;
                    tx = prey.x;
                    ty = prey.y;
                } else {
                    wander(sim);
                }
            } else {
                wander(sim);
            }
        }
    }

    private void wander(Simulation sim) {
        state = State.WANDER;
        Random r = sim.rng();
        for (int i = 0; i < 8; i++) {
            double nx = x + (r.nextDouble() * 2 - 1) * 7;
            double ny = y + (r.nextDouble() * 2 - 1) * 7;
            int ix = (int) Math.round(nx), iy = (int) Math.round(ny);
            if (sim.world().inBounds(ix, iy) && sim.world().isWalkable(ix, iy)) {
                tx = nx;
                ty = ny;
                return;
            }
        }
    }

    private void steerAndMove(double dt, Simulation sim) {
        double dx = tx - x, dy = ty - y;
        double desired = Math.atan2(dy, dx);
        double diff = wrap(desired - heading);
        double maxTurn = species.turnRate * dt;
        heading += Math.max(-maxTurn, Math.min(maxTurn, diff)); // płynny obrót, bez teleportacji kierunku

        double spd = species.speed * (state == State.FLEE ? 1.35 : state == State.HUNT ? 1.15 : 0.9);
        double nx = x + Math.cos(heading) * spd * dt;           // ruch zawsze "do przodu"
        double ny = y + Math.sin(heading) * spd * dt;
        int ix = (int) Math.round(nx), iy = (int) Math.round(ny);
        if (sim.world().inBounds(ix, iy) && sim.world().isWalkable(ix, iy)) {
            x = nx;
            y = ny;
        } else {
            heading += (sim.rng().nextDouble() - 0.5) * 1.6;    // odbij się od wody/skały
        }
    }

    private void tryReproduce(Simulation sim) {
        if (age < maturity || energy < species.reproThreshold || reproCooldown > 0) {
            return;
        }
        if (sim.countSpecies(species) >= sim.cap(species)) {
            return;
        }
        Animal mate = sim.nearbyMate(this, MATE_RANGE);
        if (mate == null) {
            return;
        }
        energy -= species.reproThreshold * 0.5;
        mate.energy -= species.reproThreshold * 0.5;
        reproCooldown = REPRO_COOLDOWN;
        mate.reproCooldown = REPRO_COOLDOWN;
        sim.spawnOffspring(species, x, y, species.reproThreshold * 0.45);
    }

    public boolean canMate() {
        return !dead && age >= maturity && energy > species.reproThreshold * 0.55 && reproCooldown <= 0;
    }

    /**
     * Zadaje obrażenia energetyczne zwierzęciu (np. przez tornado). Jeśli
     * energia spadnie do 0 lub poniżej, zwierzę ginie.
     */
    public void drainEnergy(double amount) {
        if (dead) {
            return;
        }
        this.energy -= amount;
        if (this.energy <= 0) {
            this.energy = 0;
            this.dead = true;
        }
    }

    public double displayScale() {
        return 0.55 + 0.45 * Math.min(1.0, age / maturity);
    }

    private static double wrap(double a) {
        while (a > Math.PI) {
            a -= 2 * Math.PI;
        }
        while (a < -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }

    private double dist2(double ax, double ay) {
        double dx = ax - x, dy = ay - y;
        return dx * dx + dy * dy;
    }

}
