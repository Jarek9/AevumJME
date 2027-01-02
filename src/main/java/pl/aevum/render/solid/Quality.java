package pl.aevum.render.solid;

import java.util.prefs.Preferences;

/**
 * How much the graphics card is asked to do: how fine shadows and reflections
 * are, whether there are any, and how close a thing must be to be drawn in
 * all its detail. Kept from one game to the next.
 */
public enum Quality {
    LOW(0, 0, 0, 0.5f), MEDIUM(2048, 1024, 640, 0.75f), HIGH(4096, 2048, 1280, 1f);

    private static final String KEY = "graphics", EASED = "graphics.eased";
    private static Quality now;

    /** Dots along a side of the map of shadows, and across the picture of what is in the water; 0 for none. */
    public final int shadows, mirror;
    /** Dots along a side of the map of what hides the sky; 0 for none. */
    public final int hollows;
    /** What the size of things on the screen is taken times when it is settled how much detail they get. */
    public final float detail;

    Quality(int shadows, int hollows, int mirror, float detail) {
        this.shadows = shadows;
        this.hollows = hollows;
        this.mirror = mirror;
        this.detail = detail;
    }

    /** Whether the player has settled it; until then the game may ask less of a card that cannot keep up. */
    public static boolean chosen() {
        return !kept().get(KEY, "").isEmpty() && !kept().getBoolean(EASED, false);
    }

    /** One step down that the game takes by itself. @return whether there was one left */
    public static boolean ease() {
        if (chosen() || now() == LOW) {
            return false;
        }
        step(-1);
        kept().putBoolean(EASED, true);
        return true;
    }

    private static Preferences kept() {
        return Preferences.userNodeForPackage(Quality.class);
    }

    public static Quality now() {
        if (now == null) {
            now = HIGH;
            String was = kept().get(KEY, "");
            for (Quality q : values()) {
                if (q.name().equals(was)) {
                    now = q;
                }
            }
        }
        return now;
    }

    /** One step up or down, no further than it goes. */
    public static Quality step(int by) {
        now = values()[Math.max(0, Math.min(values().length - 1, now().ordinal() + by))];
        kept().put(KEY, now.name());
        kept().putBoolean(EASED, false);
        return now;
    }
}
