package pl.aevum;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pl.aevum.sim.Simulation;
import pl.aevum.sim.Tribe;

/**
 * Karteczka przy zapisie gry: dzien, ludzie, osady i kronika, w malym pliku
 * tekstowym obok. Sam zapis sie nie zmienia, a gra bez karteczki (zapis ze
 * starszej wersji) wczytuje sie jak dotad.
 */
final class SaveNote {

    int day, people, villages, season, powers;
    String scenario = "sandbox";
    long size;
    /** Data zapisu, z pliku gry. */
    long when;
    /** Czy poza data cokolwiek wiadomo. */
    boolean known;
    final List<Simulation.GameEvent> annals = new ArrayList<>();

    private SaveNote() {
    }

    private static File beside(File save) {
        return new File(save.getPath() + ".info");
    }

    static void write(File save, Simulation sim, int powers, List<Simulation.GameEvent> annals) {
        int people = 0, villages = 0;
        for (Tribe t : sim.getTribes()) {
            int p = sim.tribePopulation(t.id);
            people += p;
            if (t.granary != null && p > 0) {
                villages++;
            }
        }
        try (BufferedWriter w = Files.newBufferedWriter(beside(save).toPath(), StandardCharsets.UTF_8)) {
            w.write("size=" + save.length() + "\n");
            w.write("day=" + ((int) (sim.elapsed / sim.dayLength) + 1) + "\n");
            w.write("season=" + (int) (sim.seasonPhase() * 4) % 4 + "\n");
            w.write("people=" + people + "\n");
            w.write("villages=" + villages + "\n");
            w.write("powers=" + powers + "\n");
            w.write("scenario=" + (sim.scenarioKey == null ? "sandbox" : sim.scenarioKey) + "\n");
            for (Simulation.GameEvent e : annals) {
                w.write("event=" + e.key + " " + e.a + " " + e.b + " " + e.t + "\n");
            }
        } catch (IOException e) {
            System.err.println("[Aevum] Brak karteczki zapisu: " + e);   // zapis gry i tak jest dobry
        }
    }

    /** Co wiadomo o zapisie, albo null, gdy go nie ma. */
    static SaveNote read(File save) {
        if (!save.isFile()) {
            return null;
        }
        SaveNote n = new SaveNote();
        n.when = save.lastModified();
        File f = beside(save);
        if (!f.isFile()) {
            return n;
        }
        Map<String, String> m = new HashMap<>();
        try (BufferedReader r = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
            String l;
            while ((l = r.readLine()) != null) {
                int i = l.indexOf('=');
                if (i < 0) {
                    continue;
                }
                String k = l.substring(0, i), v = l.substring(i + 1);
                if (k.equals("event")) {
                    String[] p = v.split(" ");
                    n.annals.add(new Simulation.GameEvent(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Double.parseDouble(p[3])));
                } else {
                    m.put(k, v);
                }
            }
            n.size = Long.parseLong(m.getOrDefault("size", "-1"));
            if (n.size != save.length()) {       // karteczka od innego zapisu (np. podmieniony plik)
                n.annals.clear();
                return n;
            }
            n.day = Integer.parseInt(m.get("day"));
            n.season = Integer.parseInt(m.get("season"));
            n.people = Integer.parseInt(m.get("people"));
            n.villages = Integer.parseInt(m.get("villages"));
            n.powers = Integer.parseInt(m.get("powers"));
            n.scenario = m.getOrDefault("scenario", "sandbox");
            n.known = true;
        } catch (IOException | RuntimeException e) {
            n.annals.clear();
            n.known = false;
        }
        return n;
    }

    /** Gotowy plik wchodzi na miejsce starego: przerwany zapis nie niszczy poprzedniego. */
    static boolean replace(File fresh, File save) {
        try {
            Files.move(fresh.toPath(), save.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            System.err.println("[Aevum] Blad zapisu: " + e);
            return false;
        }
    }
}
