package pl.aevum.sim;

import java.io.Serializable;

/**
 * Pasywny wpływ Pomnika na okoliczne plemiona.
 * Zamiast sztywnego przycisku, klasa oblicza "aurę prestiżu",
 * która promieniuje od zbudowanego pomnika.
 */
public class MonumentAura implements Serializable {
    private static final long serialVersionUID = 1L;

    private static final float AURA_RANGE = 80.0f; // Zasięg promieniowania w kafalach
    private static final float MORALE_BONUS = 0.005f; // Bonus do morale na sekundę
    private static final float RESEARCH_BONUS = 0.01f; // Mnożnik przyspieszenia badań

    /**
     * Aktualizuje wpływ pomników na plemiona. Należy wywołać w głównej pętli `Simulation.update()`.
     * @param tribes Lista wszystkich plemion
     * @param dt Delta czasu
     */
    /** Wolane raz na sekunde z Simulation.update (dt w sekundach swiata). */
    public void update(Simulation sim, double dt) {
        java.util.List<Tribe> tribes = sim.getTribes();
        for (Tribe source : tribes) {
            // Źródło musi mieć pomnik i ZYWYCH mieszkańców
            if (source.monument == null || source.monument.progress < 1.0f
                    || source.granary == null || sim.tribePopulation(source.id) == 0) {
                continue;
            }
            // SLAWA CUDU: prestiz rosnie, dopoki Pomnik stoi - progi 40/50 bonusow
            // handlu, wiedzy i morale staja sie osiagalne po ~13-17 min posiadania
            source.prestige = Math.min(100.0, source.prestige + 0.05 * dt);
            if (source.prestige > 20) {
                source.morale = Math.min(1.0, source.morale + 0.0008 * dt);   // duma wlasnej osady
            }
            for (Tribe target : tribes) {
                if (target == source || target.granary == null
                        || sim.tribePopulation(target.id) == 0) {
                    continue; // Nie wpływa na samego siebie ani na wymarlych
                }

                // Oblicz dystans
                double dx = source.homeX - target.homeX;
                double dy = source.homeY - target.homeY;
                double dist = Math.hypot(dx, dy);

                if (dist < AURA_RANGE) {
                    // Siła aury maleje liniowo z odległością
                    float strength = 1.0f - (float)(dist / AURA_RANGE);

                    // Relacje z MACIERZY relations (zrodlo prawdy) - wrogowie nie czuja zachwytu
                    float relationMod = sim.areAllied(source.id, target.id) ? 1.5f
                            : (sim.areHostile(source.id, target.id) ? 0.1f : 0.4f);

                    float finalStrength = strength * relationMod;

                    // Zastosuj efekty
                    if (finalStrength > 0.1f) {
                        target.morale = Math.min(1.0f, target.morale + MORALE_BONUS * finalStrength * dt);
                        target.knowledge = Math.min(1.0, target.knowledge + RESEARCH_BONUS * finalStrength * dt * 0.01);
                    }
                }
            }
        }
    }
}