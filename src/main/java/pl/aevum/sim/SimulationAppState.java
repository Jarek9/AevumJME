package pl.aevum.sim;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.List;
import pl.aevum.world.World;
import pl.aevum.audio.Soundscape;

/**
 * Kontener zarządzający logiką i symulacją świata gry. Działa w pętli
 * jMonkeyEngine, niezależnie od renderowania grafiki.
 */
public class SimulationAppState extends BaseAppState {

    private World world;
    private Simulation simulation;
    private final Soundscape soundscape = new Soundscape();
    private long currentSeed;
    public boolean paused = false;   // SPACJA
    public int timeScale = 1;        // 1 / 2 / 4 (klawisze 1/2/3)

    @Override
    protected void initialize(Application app) {
        // Losujemy ziarno dokładnie tak, jak robiłeś to w JavaFX
        long seed = System.nanoTime();
        currentSeed = seed;

        // Inicjalizacja Twojego świata i symulacji
        world = new World(384, 384, seed);
        simulation = new Simulation(world, seed);

        // Uruchomienie Twojego proceduralnego syntezatora dźwięku
        soundscape.start();
        System.out.println("Symulacja Aevum została poprawnie zainicjalizowana z seedem: " + seed);
    }

    /**
     * Generuje czysty swiat z nowym ziarnem (F8 / przycisk). Audio gra dalej.
     */
    public void newWorld(int size) {
        currentSeed = System.nanoTime();
        world = new World(size, size, currentSeed);
        simulation = new Simulation(world, currentSeed);
        System.out.println("[Aevum] Nowy swiat " + size + "x" + size + ", seed=" + currentSeed);
    }

    public void newWorld() {
        newWorld(384);   // zgodnosc wstecz (nic innego juz z tego nie korzysta)
    }

    @Override
    protected void cleanup(Application app) {
        // Bezpieczne zatrzymanie wątku audio przy wyłączaniu gry
        soundscape.stop();
        System.out.println("Symulacja Aevum została zatrzymana.");
    }

    @Override
    protected void onEnable() {
        // Tutaj można wdrożyć wznawianie symulacji po wyjściu z menu pauzy
    }

    @Override
    protected void onDisable() {
        // Tutaj można wdrożyć pauzowanie symulacji
    }

    @Override
    public void update(float tpf) {
        // STANY AUDIO PRZED PAUZA: soundscape zyje wlasnym watkiem - po pauzie
        // ma grac zgodnie z zamrozonym stanem swiata, a stinger nie moze przepasc
        soundscape.setNight(simulation.isNight());
        soundscape.setWarmth((float) simulation.seasonalWarmth());
        soundscape.setWeather(simulation.weather == Simulation.Weather.RAIN,
                simulation.weather == Simulation.Weather.BLIZZARD);
        if (simulation.pendingUnlockStinger != null) {
            soundscape.stinger(simulation.pendingUnlockStinger);
            simulation.pendingUnlockStinger = null;
        }
        if (simulation.pendingSfx != null && !simulation.pendingSfx.isEmpty()) {
            for (String k : simulation.pendingSfx) {
                soundscape.stinger(k);
            }
            simulation.pendingSfx.clear();
        }
        if (paused) {
            return;
        }
        double dt = tpf;
        if (dt > 0.1) {
            dt = 0.1;
        }
        // Tempo x2/x4 = wiele NORMALNYCH krokow, nie jeden wielki:
        // duzy dt rozbilby fizyke ruchu i AI (przeskoki, tunelowanie celow).
        for (int i = 0; i < timeScale; i++) {
            simulation.update(dt);
        }
        boolean wolves = false, sheep = false;
        for (Animal a : simulation.getAnimals()) {
            if (a.dead) {
                continue;
            }
            if (a.species == Species.WOLF) {
                wolves = true;
            } else if (a.species == Species.SHEEP) {
                sheep = true;
            }
            if (wolves && sheep) {
                break;
            }
        }
        soundscape.setFauna(wolves, sheep);
    }

    // Gettery, które pozwolą naszemu przyszłemu systemowi 3D wyciągać dane do renderowania
    public World getWorld() {
        return world;
    }

    public Simulation getSimulation() {
        return simulation;
    }

    public Soundscape getSoundscape() {
        return soundscape;
    }

    @SuppressWarnings("unchecked")
    public boolean saveGame(String file) {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))) {
            // Zapisz osiągnięcia PRZED symulacją (kolejność odczytu musi być identyczna)
            List<String> achNames = new ArrayList<>();
            if (simulation != null) {
                for (Achievement a : simulation.unlockedAchievements) {
                    achNames.add(a.name());
                }
            }
            out.writeObject(achNames);
            out.writeObject(simulation);   // World jedzie razem (Simulation trzyma referencje)
            return true;
        } catch (Exception e) {
            System.err.println("[Aevum] Blad zapisu: " + e);
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public boolean loadGame(String file) {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
            // Wczytaj osiągnięcia jako pierwsze (zgodnie z kolejnością zapisu)
            List<String> savedAchievements = (List<String>) in.readObject();

            this.simulation = (Simulation) in.readObject();
            this.world = simulation.world();   // ten sam graf co przed zapisem

            // Odtwórz osiągnięcia w wczytanej symulacji
            if (this.simulation != null && savedAchievements != null) {
                for (String achName : savedAchievements) {
                    try {
                        Achievement a = Achievement.valueOf(achName);
                        this.simulation.unlockedAchievements.add(a);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }

            return true;
        } catch (Exception e) {
            System.err.println("[Aevum] Blad wczytywania: " + e);
            return false;
        }
    }
}
