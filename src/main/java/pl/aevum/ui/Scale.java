package pl.aevum.ui;

import java.util.prefs.Preferences;

/**
 * How large the interface is drawn. All of it is laid out for a full HD
 * screen; on a finer one every measure is taken so many times, and the
 * letters are painted at the size they are then shown at.
 *
 * It goes in quarters, by the screen or as the player has it. On a screen
 * smaller than full HD it goes below one, in twentieths, for there the
 * boards would stand on top of each other.
 */
public final class Scale {

    private static final String KEY = "scale";
    /** The least room the boards need, in their own measure. */
    private static final float WIDE = 1280f, TALL = 720f;
    private static final int STEPS = 9;
    /** Letters smaller than this would be hard to read. */
    private static final float LEAST = 0.65f;
    private static float now = 1f;

    private Scale() {
    }

    public static float now() {
        return now;
    }

    private static Preferences kept() {
        return Preferences.userNodeForPackage(Scale.class);
    }

    /** What the player has asked for, in hundredths; 0 leaves it to the screen. */
    public static int asked() {
        int p = kept().getInt(KEY, 0);
        return p < 100 || p > 300 ? 0 : p;
    }

    /** One step larger or smaller, from what is shown; below the least it is the screen's business again. */
    public static void step(int by) {
        int p = asked(), next = p == 0 ? (by > 0 ? 100 : 0) : p + by * 25;
        kept().putInt(KEY, next < 100 ? 0 : Math.min(100 + 25 * (STEPS - 1), next));
    }

    private static float steps(float v, float perOne) {
        return (float) Math.floor(v * perOne + 0.01f) / perOne;
    }

    /** Settles it for a window of so many dots. @return whether it is another than before */
    public static boolean fit(int w, int h) {
        float most = Math.max(1f, Math.min(w / WIDE, h / TALL));
        float room = Math.min(h / 1080f, w / 1700f), s;
        if (asked() > 0) {
            s = Math.max(1f, Math.min(asked() / 100f, steps(most, 4f)));
        } else if (room < 1f) {
            s = Math.max(LEAST, steps(room, 20f));
        } else {
            s = Math.min(steps(room, 4f), steps(most, 4f));
        }
        boolean other = s != now;
        now = s;
        return other;
    }
}
