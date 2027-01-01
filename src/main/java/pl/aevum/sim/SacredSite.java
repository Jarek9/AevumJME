package pl.aevum.sim;

/** Slad boskiej ingerencji w krajobrazie: miejsce cudu albo kleski.
 *  Pamiec o nim blaknie, o ile nikt jej nie odnawia (pielgrzymki) - swiat zapomina. */
public class SacredSite implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    public final double x, y;
    public final boolean holy;   // true = cud, false = klatwa
    public final String key;     // klucz zdarzenia zrodlowego (kronika, i18n)
    public double power;         // 0..1 sila pamieci o miejscu

    public SacredSite(double x, double y, boolean holy, double power, String key) {
        this.x = x;
        this.y = y;
        this.holy = holy;
        this.power = power;
        this.key = key;
    }
}