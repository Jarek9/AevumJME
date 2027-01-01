package pl.aevum.sim;

/** Prosba ludu skierowana do boga. Powstaje z realnej biedy osady, wygasa niewysluchana
 *  albo zostaje spelniona - i jedno, i drugie zmienia stosunek ludzi do boga. */
public class Prayer implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public enum Kind { RAIN, HEAL, FOOD, PROTECT, WARMTH }

    public final Kind kind;
    public final int tribeId;
    public final double x, y;      // gdzie sie modla (srodek osady)
    public double left;            // ile czasu zostalo, zanim nadzieja wygasnie
    public double fervour;         // 0..1 - ilu ludzi sie modli, jak zarliwie

    public Prayer(Kind kind, int tribeId, double x, double y, double left, double fervour) {
        this.kind = kind;
        this.tribeId = tribeId;
        this.x = x;
        this.y = y;
        this.left = left;
        this.fervour = fervour;
    }

    public String key() {
        return "prayer." + kind.name().toLowerCase();
    }
}