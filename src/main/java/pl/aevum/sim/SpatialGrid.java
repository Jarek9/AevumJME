package pl.aevum.sim;

import java.util.ArrayList;
import java.util.List;

/** Siatka przestrzenna: byty w komorkach CELL x CELL, zapytania sprawdzaja tylko komorki w zasiegu.
 *  Przebudowywana co tick (rebuild), wiec nie musi byc serializowana. */
public final class SpatialGrid<T> {

    private static final int CELL = 8;   // rozmiar komorki w kaflach (~zasieg typowych zapytan)
    private final int cols, rows;
    private final List<T>[] cells;

    @SuppressWarnings("unchecked")
    public SpatialGrid(int worldW, int worldH) {
        this.cols = Math.max(1, (worldW + CELL - 1) / CELL);
        this.rows = Math.max(1, (worldH + CELL - 1) / CELL);
        this.cells = new List[cols * rows];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = new ArrayList<>(8);
        }
    }

    public void clear() {
        for (List<T> c : cells) {
            c.clear();
        }
    }

    public void insert(T item, double x, double y) {
        cells[cellIndex(x, y)].add(item);
    }

    /** Wszystkie byty z komorek przecinajacych kolo (x,y,radius). Lista moze zawierac dalsze - filtruj po stronie wolajacego. */
    public List<T> query(double x, double y, double radius, List<T> out) {
        out.clear();
        int c0 = clampCol((int) ((x - radius) / CELL)), c1 = clampCol((int) ((x + radius) / CELL));
        int r0 = clampRow((int) ((y - radius) / CELL)), r1 = clampRow((int) ((y + radius) / CELL));
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                out.addAll(cells[r * cols + c]);
            }
        }
        return out;
    }

    private int cellIndex(double x, double y) {
        return clampRow((int) (y / CELL)) * cols + clampCol((int) (x / CELL));
    }

    private int clampCol(int c) {
        return c < 0 ? 0 : (c >= cols ? cols - 1 : c);
    }

    private int clampRow(int r) {
        return r < 0 ? 0 : (r >= rows ? rows - 1 : r);
    }
}