package pl.aevum.render.solid;

import java.util.prefs.Preferences;

/**
 * How much the graphics card is asked to do: how fine shadows and reflections
 * are, whether there are any, and how close a thing must be to be drawn in
 * all its detail. Kept from one game to the next.
 */
public enum Quality {
    LOW(0, 0, 0.5f), MEDIUM(2048, 640, 0.75f), HIGH(4096, 1280, 1f);

    private static final String KEY = "graphics";
    private static Quality now;

    /** Dots along a side of the map of shadows, and across the picture of what is in the water; 0 for none. */
    public final int shadows, mirror;
    /** What the size of things on the screen is taken times when it is settled how much detail they get. */
    public final float detail;

    Quality(int shadows, int mirror, float detail) {
        this.shadows = shadows;
        this.mirror = mirror;
        this.detail = detail;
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
        return now;
    }
}
