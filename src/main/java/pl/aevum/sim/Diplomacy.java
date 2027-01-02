package pl.aevum.sim;

import java.util.HashMap;
import java.util.Map;

/**
 * Pusta skorupa po dawnym systemie relacji. Relacje trzyma macierz w Simulation;
 * ta klasa istnieje tylko po to, zeby dalo sie wczytac zapisy, w ktorych jest.
 */
public class Diplomacy implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    private final int ownerId;
    private final Map<Integer, Integer> relations = new HashMap<>();

    public Diplomacy(int ownerId) {
        this.ownerId = ownerId;
    }
}
