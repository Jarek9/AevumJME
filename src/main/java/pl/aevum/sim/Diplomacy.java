package pl.aevum.sim;

import java.util.HashMap;
import java.util.Map;

/**
 * Relacje dyplomatyczne pojedynczej osady wobec innych.
 * Wartość: -100 (nienawiść) … 0 (neutralne) … +100 (sojusz).
 */
public class Diplomacy implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    /** Próg sojuszu (>= ta wartość = sojusznicy). */
    public static final int ALLIANCE_THRESHOLD = 60;
    /** Próg wojny (<= ta wartość = wrogowie). */
    public static final int WAR_THRESHOLD = -40;

    private final int ownerId;
    private final Map<Integer, Integer> relations = new HashMap<>();   // tribeId -> value

    public Diplomacy(int ownerId) {
        this.ownerId = ownerId;
    }

    /** Pobierz relację (domyślnie 0 = neutralne). */
    public int get(int tribeId) {
        return relations.getOrDefault(tribeId, 0);
    }

    /** Modyfikuj relację o delta (clamp -100…+100). */
    public void modify(int tribeId, int delta) {
        if (tribeId == ownerId) return;
        int cur = get(tribeId);
        relations.put(tribeId, Math.max(-100, Math.min(100, cur + delta)));
    }

    /** Czy z daną osadą jest sojusz? */
    public boolean isAllied(int tribeId) {
        return get(tribeId) >= ALLIANCE_THRESHOLD;
    }

    /** Czy z daną osadą jest wojna? */
    public boolean isAtWar(int tribeId) {
        return get(tribeId) <= WAR_THRESHOLD;
    }

    /** Naturalna dryf relacji co tyknięcie symulacji (zbliżanie do 0). */
    public void drift() {
        for (Map.Entry<Integer, Integer> e : relations.entrySet()) {
            int v = e.getValue();
            if (v > 0) e.setValue(Math.max(0, v - 1));
            else if (v < 0) e.setValue(Math.min(0, v + 1));
        }
    }

    public Map<Integer, Integer> getAll() {
        return relations;
    }
}