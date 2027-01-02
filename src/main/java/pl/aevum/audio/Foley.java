package pl.aevum.audio;

import java.util.Random;

/**
 * Voices of the game that are built up from what makes them in the world:
 * a throat and a mouth for whoever calls out, and for iron, wood and skin the
 * notes the thing itself rings at. {@link Sfx} plays them with the others.
 *
 * Whatever is mostly deep has something of it an octave or two higher as
 * well, or it would not be heard at all out of small loudspeakers.
 */
final class Foley {

    private static final int RATE = Synth.RATE;

    private Foley() {
    }

    /** The samples of a cue, or null for one that is made elsewhere. */
    static float[] make(Sfx.Cue cue, int take, Random r) {
        return switch (cue) {
            case BLEAT -> sheep(r, 150 + 17 * take, 0.62 + 0.17 * (take * 2 % 5), 7.2 + 0.9 * (take * 3 % 5), false);
            case LAMB -> sheep(r, 395 + 35 * take, 0.55 + 0.08 * (take % 2), 11 + take, true);
            case CHIRP -> songbird(r, take);
            case COO -> dove(r, take);
            case CHOP -> chop(r, take);
            case HAMMER -> hammer(r, take);
            case CLASH -> blades(r, take);
            case CLATTER -> clatter(r, take);
            case SNAP -> snap(r, take);
            case BELL -> bell(r, take);
            case CHEER -> cheer(r, take);
            case DEATH -> groan(r, take);
            case SPLASH -> splash(r, take);
            case ARROW_HIT -> arrow(r, take);
            case FIRE -> fire(r);
            case CLICK -> click();
            case STEP_LEAVES -> leaves(r, take);
            case LOOM -> loom(r, take);
            case KNOCK -> knock(r, take);
            case LAUGH -> laugh(r, take);
            case SONG -> song(r, take);
            case THATCH -> thatch(r, take);
            case HORN -> horn(r, take);
            case CAPTURE -> capture(r);
            case FANFARE -> fanfare(r);
            case DIRGE -> dirge(r);
            case GRACE -> grace(r);
            case GROWTH -> growth(r);
            case TRADE -> trade(r);
            default -> null;
        };
    }

    /** How many different ones of a cue there are, or nought for one that is made elsewhere. */
    static int takes(Sfx.Cue cue) {
        return switch (cue) {
            case CHIRP, CLASH, CHOP, DEATH, STEP_LEAVES, KNOCK, LAUGH -> 4;
            case SONG -> 2;
            case BLEAT -> 5;
            case THATCH, LAMB, HAMMER, SNAP, CLATTER, SPLASH, ARROW_HIT, LOOM -> 3;
            case COO, HORN, CHEER -> 2;
            default -> 0;
        };
    }

    /** Gives what is deep and dull an edge: its own overtones, as a loudspeaker or an ear that is overrun would add them. */
    static void edge(float[] s, double much) {
        float peak = 1e-6f;
        for (float v : s) {
            peak = Math.max(peak, Math.abs(v));
        }
        float[] over = s.clone();
        for (int i = 0; i < over.length; i++) {
            double v = over[i] / peak;
            over[i] = (float) (Math.tanh(4.5 * v + 0.6) - Math.tanh(0.6)) * peak;
        }
        Synth.highPass(over, 170);
        Synth.highPass(over, 150);
        Synth.lowPass(over, 1800);
        Synth.mix(s, over, 0, much);
    }

    // --------------------------------------------------------------- what rings

    /** Sets notes ringing: each is a frequency, how strong it is and how many seconds it takes to fall to a third. */
    private static void strike(float[] s, double at, double level, double f, double[][] notes, double longer) {
        for (double[] n : notes) {
            double w = 2 * Math.PI * f * n[0] / RATE, k = Math.exp(-1.0 / (n[2] * longer * RATE)), c = 2 * k * Math.cos(w), kk = k * k, y1 = 0, y2 = -Math.sin(w) / k * level * n[1];
            if (f * n[0] > RATE * 0.46) {
                continue;
            }
            int from = (int) (at * RATE), len = Math.min(s.length - from, (int) (n[2] * longer * 7 * RATE));
            for (int i = 0; i < len; i++) {
                double y = c * y1 - kk * y2;
                y2 = y1;
                y1 = y;
                s[from + i] += (float) y;
            }
        }
    }

    private static void noise(float[] s, double at, double attack, double falls, double low, double high, double level, Random r) {
        int from = (int) (at * RATE), n = Math.min(s.length - from, (int) ((attack + falls * 7) * RATE));
        double a = 1 - Math.exp(-2 * Math.PI * Math.min(high, RATE * 0.45) / RATE), b = 1 - Math.exp(-2 * Math.PI * low / RATE), p = 0, q = 0, h = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            p += a * (r.nextDouble() * 2 - 1 - p);
            q += a * (p - q);
            h += b * (q - h);
            s[from + i] += (float) ((q - h) * level * (t < attack ? t / attack : Math.exp(-(t - attack) / falls)));
        }
    }

    private static final double[][] WOOD = {{1, 1, 0.035}, {2.57, 0.7, 0.018}, {4.95, 0.45, 0.010}, {7.3, 0.25, 0.006}};
    /** A blade swings as a bar does that is held at one end. */
    private static final double[][] BLADE = {{1, 0.5, 0.20}, {1.47, 0.6, 0.26}, {2.09, 0.9, 0.34}, {2.56, 0.5, 0.22}, {3.39, 0.8, 0.28}, {4.08, 0.5, 0.18}, {4.93, 0.5, 0.16}, {5.80, 0.35, 0.12}};
    private static final double[][] PLATE = {{1, 1, 0.10}, {1.73, 0.8, 0.13}, {2.41, 0.6, 0.09}, {3.66, 0.5, 0.08}, {5.02, 0.3, 0.05}};

    private static float[] chop(Random r, int take) {
        float[] s = Synth.buffer(0.55);
        // The edge bites, the log answers, and a chip jumps off.
        noise(s, 0.004, 0.0006, 0.006, 900, 9000, 1.3, r);
        strike(s, 0.004, 0.75, 410 + 35 * take, WOOD, 1.0);
        strike(s, 0.005, 0.9, 148 + 9 * take, new double[][]{{1, 1, 0.055}, {1.9, 0.5, 0.03}}, 1);
        noise(s, 0.010, 0.002, 0.030, 350, 2600, 0.55, r);
        if (take % 2 == 1) {
            strike(s, 0.13 + 0.03 * r.nextDouble(), 0.12, 1250, WOOD, 0.7);
            strike(s, 0.21 + 0.03 * r.nextDouble(), 0.07, 1430, WOOD, 0.7);
        }
        Synth.reverb(s, 0.35, 0.5, 0.14, false);
        return s;
    }

    private static float[] hammer(Random r, int take) {
        float[] s = Synth.buffer(1.35);
        // Four blows on one nail: the farther it is in, the shorter and the higher it sounds.
        for (int k = 0; k < 4; k++) {
            double at = 0.004 + k * 0.30 + 0.012 * r.nextDouble(), hard = 0.75 + 0.12 * k;
            strike(s, at, 0.55 * hard, 520 + 30 * take + 24 * k, WOOD, 0.9);
            strike(s, at, 0.8 * hard, 205 + 10 * take, new double[][]{{1, 1, 0.045}}, 1);
            strike(s, at, 0.20, 2350 + 210 * k, new double[][]{{1, 1, 0.045}, {1.62, 0.7, 0.03}}, 1);
            noise(s, at, 0.0005, 0.005, 700, 8000, 0.7 * hard, r);
        }
        Synth.reverb(s, 0.35, 0.5, 0.12, false);
        return s;
    }

    private static float[] blades(Random r, int take) {
        float[] s = Synth.buffer(1.1);
        double f = 1040 + 130 * take + 60 * r.nextDouble();
        noise(s, 0.003, 0.0004, 0.004, 1800, 14000, 1.2, r);
        strike(s, 0.003, 0.30, f, BLADE, 0.75);
        strike(s, 0.004, 0.26, f * 1.187, BLADE, 0.55);
        // A dull part of it in the hands, and now and then the one edge sliding down the other.
        strike(s, 0.003, 0.6, 290, new double[][]{{1, 1, 0.022}, {2.2, 0.5, 0.012}}, 1);
        if (take % 3 != 0) {
            float[] slide = Synth.buffer(1.1);
            noise(slide, 0.05, 0.05, 0.05, 2600, 9000, 0.9, r);
            Synth.bandPass(slide, 4200 + 300 * take, 2.5);
            Synth.mix(s, slide, 0, 0.7);
            strike(s, 0.17, 0.10, f * 1.31, BLADE, 0.6);
        }
        Synth.reverb(s, 0.4, 0.4, 0.12, false);
        return s;
    }

    private static float[] clatter(Random r, int take) {
        float[] s = Synth.buffer(1.5);
        double at = 0.004, gap = 0.21;
        // It falls, and falls again from less and less high, and the rim runs round.
        for (int k = 0; k < 9; k++) {
            double hard = Math.pow(0.74, k);
            strike(s, at, 0.42 * hard, 470 + 40 * take + 70 * (k % 3), PLATE, 1);
            if (k < 3) {
                strike(s, at, 0.8 * hard, 172, WOOD, 1.3);
            }
            noise(s, at, 0.0006, 0.007, 900, 9000, 0.7 * hard, r);
            at += gap * (0.9 + 0.2 * r.nextDouble());
            gap *= 0.77;
        }
        Synth.reverb(s, 0.35, 0.5, 0.12, false);
        return s;
    }

    private static float[] snap(Random r, int take) {
        float[] s = Synth.buffer(0.55);
        double at = 0.003;
        for (int k = 0; k < 9; k++) {
            double hard = k < 2 ? 1 : 0.5 * Math.pow(0.82, k);
            strike(s, at, 0.6 * hard, 640 + 900 * r.nextDouble(), WOOD, 0.6);
            noise(s, at, 0.0003, 0.003 + 0.004 * r.nextDouble(), 800, 12000, 1.1 * hard, r);
            at += k < 2 ? 0.014 + 0.012 * r.nextDouble() : 0.012 + 0.05 * r.nextDouble();
        }
        strike(s, 0.004, 0.5, 190 + 12 * take, new double[][]{{1, 1, 0.05}}, 1);
        Synth.reverb(s, 0.3, 0.5, 0.10, false);
        return s;
    }

    private static float[] bell(Random r, int take) {
        float[] s = Synth.buffer(5.5);
        // What a founder tunes: the hum, the prime, the tierce a minor third over it, the quint, the nominal, and what lies above.
        double[][] bell = {{0.5, 0.55, 1.5}, {1, 0.60, 1.05}, {1.19, 0.75, 0.80}, {1.5, 0.28, 0.55}, {2, 1.0, 0.60}, {2.52, 0.35, 0.30}, {2.67, 0.30, 0.26}, {3.01, 0.55, 0.28}, {4.17, 0.40, 0.16}, {5.43, 0.25, 0.10}, {6.79, 0.16, 0.06}};
        double f = 329.63;
        strike(s, 0.004, 0.30, f, bell, 1);
        // No bell is quite round: every note of it is two, and they beat.
        strike(s, 0.004, 0.20, f * 1.0016, bell, 0.95);
        noise(s, 0.003, 0.0006, 0.006, 900, 7000, 0.35, r);
        Synth.reverb(s, 0.7, 0.4, 0.22, false);
        Synth.fadeEnds(s, 0.004);
        return s;
    }

    private static float[] arrow(Random r, int take) {
        float[] s = Synth.buffer(0.55);
        noise(s, 0.003, 0.0006, 0.009, 300, 5000, 1.0, r);
        strike(s, 0.004, 0.8, 215 + 18 * take, WOOD, 1.1);
        // The shaft goes on shaking.
        int from = (int) (0.02 * RATE);
        double p = 0;
        for (int i = from; i < s.length; i++) {
            double t = (i - from) / (double) RATE;
            p += (74 - 12 * t) / RATE;
            double saw = 2 * (p - Math.floor(p)) - 1;
            s[i] += (float) (0.20 * Math.tanh(2 * saw) * Math.exp(-t / 0.085));
        }
        Synth.lowPass(s, 5200);
        Synth.reverb(s, 0.3, 0.5, 0.08, false);
        return s;
    }

    private static float[] click() {
        float[] s = Synth.buffer(0.09);
        strike(s, 0.002, 0.6, 780, WOOD, 0.45);
        return s;
    }

    private static float[] fire(Random r) {
        double len = 1.7;
        float[] s = Synth.buffer(len), roar = Synth.buffer(len);
        for (int k = 0; k < 5; k++) {
            noise(roar, 0.02 + 0.22 * k + 0.1 * r.nextDouble(), 0.12, 0.16, 90, 700, 1.4, r);
        }
        Synth.mix(s, roar, 0, 1.0);
        for (int k = 0; k < 34; k++) {
            double at = r.nextDouble() * (len - 0.3), big = r.nextDouble();
            big *= big;
            noise(s, at, 0.0003, 0.0015 + 0.005 * big, 900, 11000, 0.25 + 0.75 * big, r);
            if (big > 0.35) {
                strike(s, at, 0.25 * big, 700 + 900 * r.nextDouble(), WOOD, 0.5);
            }
        }
        Synth.fadeEnds(s, 0.04);
        return s;
    }

    private static float[] splash(Random r, int take) {
        float[] s = Synth.buffer(0.95);
        float[] sheet = Synth.buffer(0.95);
        noise(sheet, 0.004, 0.012, 0.055, 350, 6500, 1.0, r);
        noise(sheet, 0.09, 0.05, 0.10, 900, 7000, 0.35, r);
        Synth.mix(s, sheet, 0, 1);
        strike(s, 0.004, 0.45, 150, new double[][]{{1, 1, 0.04}}, 1);
        // The hole closes, and the air that was shut in comes up.
        for (int k = 0; k < 9; k++) {
            double f = 380 + 900 * r.nextDouble();
            Synth.sweep(s, 0.05 + 0.5 * r.nextDouble() * r.nextDouble(), 0.03 + 0.03 * r.nextDouble(), f, f * 1.7, 0.16 + 0.12 * r.nextDouble(), Synth.Wave.SINE);
        }
        for (int k = 0; k < 7; k++) {
            double f = 1500 + 1700 * r.nextDouble();
            Synth.sweep(s, 0.22 + 0.55 * r.nextDouble(), 0.012, f, f * 1.3, 0.07, Synth.Wave.SINE);
        }
        Synth.reverb(s, 0.3, 0.6, 0.08, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    /** A foot through dry leaves: they are pushed aside, crushed, and fall back. */
    private static float[] leaves(Random r, int take) {
        float[] s = Synth.buffer(0.42);
        noise(s, 0.004, 0.035, 0.040, 1100, 7500, 0.45, r);
        for (int k = 0; k < 34; k++) {
            double at = 0.01 + 0.30 * r.nextDouble() * (0.4 + 0.6 * r.nextDouble()), big = r.nextDouble();
            noise(s, at, 0.0003, 0.0012 + 0.0030 * big, 1400 + 1500 * r.nextDouble(), 11000, 0.25 + 0.75 * big * big, r);
        }
        Synth.lowPass(s, 5200);
        strike(s, 0.02, 0.22, 120 + 8 * take, new double[][]{{1, 1, 0.03}}, 1);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    private static float[] loom(Random r, int take) {
        float[] s = Synth.buffer(0.95);
        // A treadle goes down, the shuttle runs across, and the batten beats the thread home, twice.
        strike(s, 0.004, 0.40, 165 + 8 * take, WOOD, 1.2);
        noise(s, 0.10, 0.05, 0.05, 900, 3800, 0.30, r);
        strike(s, 0.27, 0.22, 980 + 40 * take, WOOD, 0.7);
        for (int k = 0; k < 2; k++) {
            double at = 0.42 + 0.17 * k + 0.01 * r.nextDouble();
            strike(s, at, 0.75 - 0.25 * k, 255 + 10 * take, WOOD, 1.1);
            noise(s, at, 0.0008, 0.010, 300, 2600, 0.45, r);
        }
        Synth.reverb(s, 0.3, 0.6, 0.12, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    /** A mallet on a beam that is up: the blow, and the whole frame of the house answering. */
    private static float[] knock(Random r, int take) {
        float[] s = Synth.buffer(0.45);
        strike(s, 0.003, 0.75, 310 + 34 * take, WOOD, 1.1);
        strike(s, 0.005, 0.55, 128 + 9 * take, new double[][]{{1, 1, 0.07}, {1.72, 0.5, 0.04}}, 1);
        noise(s, 0.003, 0.0006, 0.006, 500, 5000, 0.6, r);
        Synth.reverb(s, 0.35, 0.5, 0.14, false);
        Synth.fadeEnds(s, 0.008);
        return s;
    }

    private static float[] thatch(Random r, int take) {
        float[] s = Synth.buffer(0.95);
        // Straw shaken out, and then three pats with the flat of a board.
        for (int k = 0; k < 60; k++) {
            noise(s, 0.01 + 0.34 * r.nextDouble(), 0.0004, 0.002 + 0.004 * r.nextDouble(), 1500, 8500, 0.14 + 0.24 * r.nextDouble(), r);
        }
        noise(s, 0.01, 0.10, 0.07, 1200, 6000, 0.16, r);
        for (int k = 0; k < 3; k++) {
            double at = 0.44 + 0.15 * k + 0.01 * r.nextDouble();
            strike(s, at, 0.42, 150 + 8 * take, new double[][]{{1, 1, 0.03}, {2.1, 0.5, 0.015}}, 1);
            noise(s, at, 0.001, 0.014, 700, 5200, 0.55, r);
        }
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    // --------------------------------------------------------------- what has a throat

    private interface Bend {
        /** At {@code u} of the way through, 0..1. */
        double at(double u);
    }

    /**
     * A voice: pulses from a throat, never quite even, through a mouth.
     *
     * @param f      how high, {@code loud} how strong, each as it goes along
     * @param mouth  where the mouth answers: {hertz, width, how much}
     * @param rough  how uneven the pulses are; {@code breath} how much air goes by unvoiced
     */
    private static void voice(float[] s, double at, double len, Bend f, Bend loud, double[][] mouth, double rough, double breath, double level, Random r) {
        int from = (int) (at * RATE), n = Math.min(s.length - from, (int) (len * RATE));
        float[] v = new float[Math.max(1, n)];
        double p = 0, own = 1, size = 1, air = 0;
        for (int i = 0; i < n; i++) {
            double u = i / (double) n;
            p += f.at(u) * own / RATE;
            if (p >= 1) {
                p -= 1;
                own = 1 + rough * (r.nextDouble() * 2 - 1);
                size = 1 + 3 * rough * (r.nextDouble() * 2 - 1);
            }
            // The folds open slowly and shut at once, and it is the shutting that is heard.
            double open = p < 0.62 ? Math.sin(Math.PI * Math.pow(p / 0.62, 1.7)) : 0;
            air += 0.5 * (r.nextDouble() * 2 - 1 - air);
            v[i] = (float) ((open * size + breath * air * (0.4 + open)) * loud.at(u));
        }
        // As the lips let it out: the change of it, not the thing itself.
        float last = 0;
        for (int i = 0; i < n; i++) {
            float x = v[i];
            v[i] = (x - last) * 6f;
            last = x;
        }
        for (double[] m : mouth) {
            float[] band = v.clone();
            Synth.bandPass(band, m[0], m[0] / m[1]);
            for (int i = 0; i < n; i++) {
                s[from + i] += (float) (band[i] * m[2] * level);
            }
        }
    }

    private static double swell(double u, double in, double out) {
        return Math.min(1, u / in) * Math.min(1, (1 - u) / out);
    }

    private static float[] sheep(Random r, double f, double len, double shakes, boolean lamb) {
        float[] s = Synth.buffer(len + 0.5);
        double turn = r.nextDouble() * 6;
        // The shake is in the strength more than in the height, and grows as the breath runs out.
        double[][] mouth = lamb ? new double[][]{{980, 180, 1.0}, {2150, 260, 0.9}, {3500, 400, 0.45}} : new double[][]{{610, 130, 1.0}, {1480, 190, 0.85}, {2550, 300, 0.45}, {3600, 400, 0.2}};
        voice(s, 0.01, len, u -> f * (1.06 - 0.16 * u + 0.025 * Math.sin(turn + 6.2832 * shakes * len * u)), u -> swell(u, 0.07, 0.22) * (1 - (0.25 + 0.30 * u) * (0.5 + 0.5 * Math.sin(turn + 6.2832 * shakes * len * u))), mouth, 0.018, 0.08, 1, r);
        Synth.lowPass(s, lamb ? 4600 : 3200);
        Synth.reverb(s, 0.45, 0.5, 0.13, false);
        Synth.fadeEnds(s, 0.008);
        return s;
    }

    /** A child laughs: short puffs of voice with breath between them, each a little lower than the last. */
    private static float[] laugh(Random r, int take) {
        int n = 4 + take % 3;
        float[] s = Synth.buffer(0.19 * n + 0.6);
        double f = 395 + 38 * take, at = 0.01;
        for (int k = 0; k < n; k++) {
            double high = f * (k == 0 ? 1.12 : 1.06 - 0.045 * k) * (0.98 + 0.04 * r.nextDouble()), len = 0.085 + 0.02 * r.nextDouble();
            noise(s, at, 0.02, 0.03, 1100, 4200, 0.10, r);
            voice(s, at + 0.025, len, u -> high * (1.10 - 0.20 * u), u -> swell(u, 0.18, 0.55) * 0.9, new double[][]{{880, 190, 1}, {1420, 220, 0.6}, {3300, 500, 0.12}}, 0.03, 0.28, 1 - 0.09 * k, r);
            at += 0.155 + 0.02 * r.nextDouble() + 0.006 * k;
        }
        Synth.lowPass(s, 4200);
        Synth.reverb(s, 0.35, 0.5, 0.12, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    /** A tune with no words, hummed low by three who know it: one a little late, one an octave up and softer. */
    private static float[] song(Random r, int take) {
        // E minor, as all the music is. Steps from e, and how many beats each is held.
        int[][] tune = take % 2 == 0 ? new int[][]{{0, 2}, {3, 1}, {5, 2}, {3, 1}, {7, 3}, {5, 2}, {3, 1}, {2, 1}, {-2, 2}, {0, 3}} : new int[][]{{7, 2}, {7, 1}, {10, 2}, {7, 1}, {5, 2}, {3, 1}, {5, 3}, {3, 1}, {2, 1}, {3, 1}, {0, 3}};
        double beat = 0.44, all = 0;
        for (int[] n : tune) {
            all += n[1] * beat;
        }
        float[] s = Synth.buffer(all + 1.4);
        for (int who = 0; who < 3; who++) {
            double at = 0.02 + 0.045 * who, base = (who == 2 ? 329.6 : 164.8) * (1 + 0.004 * (who - 1)), turn = r.nextDouble() * 6;
            for (int k = 0; k < tune.length; k++) {
                double f = base * Math.pow(2, tune[k][0] / 12.0), before = k == 0 ? f : base * Math.pow(2, tune[k - 1][0] / 12.0), len = tune[k][1] * beat;
                // He slides into each from the one before it.
                voice(s, at, len * 1.04, u -> (f + (before - f) * Math.exp(-u * len * 16)) * (1 + 0.006 * Math.sin(turn + 32 * u * len)), u -> swell(u, 0.10, 0.20), new double[][]{{330, 90, 1}, {760, 130, 0.35}, {2300, 300, 0.04}}, 0.012, 0.05, who == 2 ? 0.30 : 0.62, r);
                at += len;
            }
        }
        Synth.lowPass(s, 1900);
        Synth.reverb(s, 0.7, 0.55, 0.2, false);
        Synth.fadeEnds(s, 0.05);
        return s;
    }

    /** Somebody hit: the breath driven out of him. */
    private static float[] groan(Random r, int take) {
        double len = 0.62 + 0.10 * (take % 3), f = 168 - 14 * (take % 4) + 8 * r.nextDouble();
        float[] s = Synth.buffer(len + 0.45);
        double[][] mouth = take % 2 == 0 ? new double[][]{{620, 110, 1}, {1080, 140, 0.6}, {2450, 260, 0.18}} : new double[][]{{520, 100, 1}, {1420, 170, 0.5}, {2500, 260, 0.18}};
        voice(s, 0.005, len, u -> f * (1 + 0.35 * Math.exp(-u * 9) - 0.34 * u), u -> swell(u, 0.05, 0.75), mouth, 0.05, 0.14, 1, r);
        Synth.lowPass(s, 2300);
        noise(s, 0.12, 0.10, 0.10, 500, 3200, 0.10, r);
        Synth.reverb(s, 0.35, 0.5, 0.10, false);
        Synth.fadeEnds(s, 0.008);
        return s;
    }

    /**
     * A crowd that shouts: no single voice is to be made out in it. It is the
     * roar of many throats, the same as a noise through an open mouth, that
     * swells and dies; over it a handful who shout "hey", and who clap.
     */
    private static float[] cheer(Random r, int take) {
        double len = 2.4;
        float[] s = Synth.buffer(len + 0.5);
        double[][] mouths = {{430, 1.6, 1.0}, {780, 1.8, 1.0}, {1250, 2.2, 0.45}, {2500, 2.0, 0.16}};
        for (double[] m : mouths) {
            float[] band = Synth.buffer(len + 0.5);
            double a = r.nextDouble() * 6, b = r.nextDouble() * 6;
            for (int i = 0; i < band.length; i++) {
                double t = i / (double) RATE, e = t < 0.28 ? t / 0.28 : Math.exp(-(t - 0.28) / 0.75);
                // It surges, as they take breath and shout again.
                band[i] = (float) ((r.nextDouble() * 2 - 1) * e * (0.72 + 0.18 * Math.sin(a + 7.3 * t) + 0.10 * Math.sin(b + 17 * t)));
            }
            Synth.bandPass(band, m[0] * (take % 2 == 0 ? 1 : 1.08), m[1]);
            Synth.mix(s, band, 0, 3.2 * m[2]);
        }
        for (int k = 0; k < 5; k++) {
            // Short, from the chest, and bending up and over.
            double f = (k % 2 == 0 ? 165 : 265) * (0.9 + 0.25 * r.nextDouble()), at = 0.10 + 0.34 * k + 0.12 * r.nextDouble(), size = 0.22 + 0.12 * r.nextDouble();
            voice(s, at, size, u -> f * (0.92 + 0.42 * Math.sin(Math.PI * Math.min(1, 0.15 + u * 0.95))), u -> swell(u, 0.10, 0.55), new double[][]{{720, 170, 1}, {1120, 190, 0.7}, {2600, 400, 0.12}}, 0.06, 0.30, 0.34, r);
        }
        for (int k = 0; k < 44; k++) {
            noise(s, 0.45 + 1.7 * r.nextDouble(), 0.0005, 0.006, 800, 4600, 0.25 + 0.35 * r.nextDouble(), r);
        }
        Synth.reverb(s, 0.5, 0.5, 0.14, false);
        Synth.fadeEnds(s, 0.03);
        return s;
    }

    /** One whistled note that bends; not quite a pure one. */
    private static void pipe(float[] s, double at, double len, double from, double to, double arch, double level, double flutter, Random r) {
        int start = (int) (at * RATE), n = Math.min(s.length - start, (int) (len * RATE));
        double p = 0, turn = r.nextDouble() * 6, lp = 0;
        for (int i = 0; i < n; i++) {
            double u = i / (double) n, t = i / (double) RATE, f = from + (to - from) * u + arch * Math.sin(Math.PI * u) + flutter * Math.sin(turn + 6.2832 * 31 * t);
            p += f / RATE;
            lp += 0.5 * (r.nextDouble() * 2 - 1 - lp);
            double e = Math.pow(Math.sin(Math.PI * Math.min(1, u * 0.98 + 0.01)), 0.7);
            s[start + i] += (float) (level * e * (Math.sin(6.2832 * p) + 0.13 * Math.sin(12.5664 * p) + 0.05 * lp));
        }
    }

    private static float[] songbird(Random r, int take) {
        float[] s = Synth.buffer(2.1);
        double at = 0.01;
        switch (take % 4) {
            case 0 -> {
                // A great tit: two notes, a high and a lower one, over and over.
                for (int k = 0; k < 3 + r.nextInt(2); k++) {
                    pipe(s, at, 0.10, 5150, 4900, 90, 0.55, 0, r);
                    pipe(s, at + 0.14, 0.15, 3750, 3650, 60, 0.7, 0, r);
                    at += 0.36;
                }
            }
            case 1 -> {
                // A chaffinch: it runs down a stair faster and faster, and ends with a flourish.
                double gap = 0.13, f = 4900;
                for (int k = 0; k < 9; k++) {
                    pipe(s, at, gap * 0.62, f + 650, f - 500, 0, 0.5 + 0.03 * k, 0, r);
                    at += gap;
                    gap *= 0.93;
                    f -= 170;
                }
                pipe(s, at, 0.09, 2700, 4600, 300, 0.7, 0, r);
                pipe(s, at + 0.11, 0.17, 4300, 2500, 200, 0.7, 60, r);
            }
            case 2 -> {
                // A robin: thin and high, then a few low round notes, unhurried.
                pipe(s, at, 0.22, 6100, 5600, -250, 0.35, 50, r);
                pipe(s, at + 0.27, 0.12, 4200, 3300, 250, 0.6, 0, r);
                pipe(s, at + 0.42, 0.10, 3100, 3700, 0, 0.6, 0, r);
                for (int k = 0; k < 6; k++) {
                    pipe(s, at + 0.60 + 0.055 * k, 0.04, 4700, 3900, 0, 0.4, 0, r);
                }
                pipe(s, at + 1.02, 0.24, 2850, 2500, 120, 0.6, 40, r);
            }
            default -> {
                // Sparrows under a roof.
                for (int k = 0; k < 6; k++) {
                    double f = 3500 + 700 * r.nextDouble();
                    pipe(s, at, 0.055 + 0.03 * r.nextDouble(), f - 500, f - 900, 1100, 0.6, 120, r);
                    at += 0.15 + 0.20 * r.nextDouble();
                }
            }
        }
        Synth.reverb(s, 0.5, 0.4, 0.16, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    private static float[] dove(Random r, int take) {
        float[] s = Synth.buffer(3.0);
        // Five notes, the second the longest, hollow as if blown over a jar.
        double[][] song = {{0, 0.26, 0.93}, {0.33, 0.58, 1.08}, {1.0, 0.34, 1.0}, {1.48, 0.28, 0.95}, {1.86, 0.28, 0.93}};
        double f = 405 + 14 * take;
        for (double[] n : song) {
            double high = f * n[2];
            voice(s, 0.02 + n[0], n[1], u -> high * (0.95 + 0.07 * Math.sin(Math.PI * u)), u -> Math.pow(Math.sin(Math.PI * u), 0.6) * (1 - 0.18 * Math.sin(170 * u * n[1])), new double[][]{{high, 90, 1.0}, {high * 2, 130, 0.13}, {1250, 300, 0.03}}, 0.006, 0.25, 1, r);
        }
        Synth.reverb(s, 0.5, 0.6, 0.18, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    // --------------------------------------------------------------- what is played

    /** In the key and with the players of the music, so that it never quarrels with it. */
    private static float[] played(Ensemble e, double lasts) {
        e.hall(lasts, 0.9);
        float[] s = new float[e.left.length];
        for (int i = 0; i < s.length; i++) {
            s[i] = (e.left[i] + e.right[i]) * 0.5f;
        }
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    /** A long horn of birch bark, as herdsmen and watchmen blow it: it only has the notes that are in it. */
    private static void lur(float[] s, double at, double len, double f, double level, Random r) {
        double a = r.nextDouble() * 6;
        // It cracks up into its note, and opens as it gets louder.
        voice(s, at, len, u -> f * (1 - 0.10 * Math.exp(-u * len * 26) + 0.004 * Math.sin(a + 31 * u * len)), u -> swell(u, 0.10, 0.28) * (0.75 + 0.25 * Math.sin(Math.PI * u)), new double[][]{{f, f * 0.9, 0.9}, {f * 2.2, f, 0.9}, {950, 420, 0.8}, {1750, 600, 0.35}}, 0.004, 0.05, level, r);
    }

    private static float[] horn(Random r, int take) {
        float[] s = Synth.buffer(3.4);
        double e3 = 164.81, b3 = 246.94, e4 = 329.63;
        if (take % 2 == 0) {
            lur(s, 0.02, 0.55, e3, 0.8, r);
            lur(s, 0.55, 1.75, b3, 1.0, r);
        } else {
            lur(s, 0.02, 0.45, b3, 0.8, r);
            lur(s, 0.46, 0.40, b3, 0.8, r);
            lur(s, 0.86, 1.45, e4, 1.0, r);
        }
        Synth.reverb(s, 0.8, 0.4, 0.30, false);
        Synth.fadeEnds(s, 0.01);
        return s;
    }

    private static float[] capture(Random r) {
        Ensemble e = new Ensemble(3.6, r);
        int[] up = {55, 62, 67, 71, 74};
        for (int k = 0; k < up.length; k++) {
            e.kantele(0.01 + 0.085 * k, up[k], 0.22, -0.3 + 0.15 * k);
        }
        e.kantele(0.52, 79, 0.24, 0.2);
        e.celesta(0.52, 86, 0.10, 0.3);
        e.strings(0.15, 1.5, 67, 0.10, 0, 0.25, 0.7);
        e.strings(0.15, 1.5, 74, 0.10, 0, 0.25, 0.7);
        e.skin(0.01, 82, 0.30, 0.3, 0);
        e.skin(0.52, 82, 0.35, 0.2, 0);
        return played(e, 2.2);
    }

    private static float[] fanfare(Random r) {
        Ensemble e = new Ensemble(6.5, r);
        // The head of the tune, in the bright, with all hands.
        double[][] tune = {{0, 0.75, 74}, {0.75, 0.38, 79}, {1.13, 0.57, 78}, {1.70, 0.19, 76}, {1.89, 0.38, 78}, {2.27, 2.0, 79}};
        for (double[] n : tune) {
            e.strings(n[0], n[1] * 0.98, n[2], 0.20, -0.2, 0.08, 1);
            e.choir(n[0], n[1], n[2] - 12, 0.15, 0.2, Ensemble.Vowel.AH);
            e.kantele(n[0], n[2], 0.18, 0.3);
        }
        int[][] under = {{43, 55, 59, 62}, {40, 55, 59, 64}, {43, 55, 62, 67}};
        double[] at = {0, 1.13, 2.27};
        for (int k = 0; k < 3; k++) {
            for (int m : under[k]) {
                e.strings(at[k], k == 2 ? 2.1 : 1.1, m, 0.12, 0.2, 0.08, 0.8);
            }
            e.skin(at[k], 74, 0.42, 0.1, 0);
            e.skin(at[k] + 0.38, 96, 0.20, 0.4, 0.2);
            e.skin(at[k] + 0.75, 96, 0.24, 0.4, -0.2);
        }
        e.iron(2.27, 392, 0.12, 0);
        return played(e, 2.8);
    }

    private static float[] dirge(Random r) {
        Ensemble e = new Ensemble(7.5, r);
        double[][] tune = {{0, 1.0, 64}, {1.0, 0.5, 62}, {1.5, 1.3, 59}, {2.8, 0.5, 57}, {3.3, 2.2, 52}};
        double before = 0;
        for (double[] n : tune) {
            e.cello(n[0], n[1] * 0.97, n[2], before, 0.34, 0);
            before = n[2];
        }
        int[][] under = {{40, 52, 55, 59}, {36, 52, 55, 60}, {40, 47, 52, 55}};
        double[] at = {0, 1.5, 3.3};
        for (int k = 0; k < 3; k++) {
            for (int m : under[k]) {
                e.strings(at[k], k == 2 ? 2.4 : 1.6, m, 0.085, 0, 0.3, 0.15);
                e.choir(at[k], k == 2 ? 2.4 : 1.6, m + 12, 0.03, 0, Ensemble.Vowel.OO);
            }
            e.skin(at[k], 62, 0.34, 0, 0);
        }
        return played(e, 3.2);
    }

    private static float[] grace(Random r) {
        Ensemble e = new Ensemble(6.5, r);
        int[] down = {91, 86, 83, 79, 74, 71, 67, 62};
        for (int k = 0; k < down.length; k++) {
            e.celesta(0.02 + 0.10 * k, down[k], 0.16, 0);
            e.kantele(0.06 + 0.10 * k, down[k] - 12, 0.11, 0);
        }
        for (int m : new int[]{55, 62, 67, 71}) {
            e.choir(0.35, 2.6, m, 0.10, 0, Ensemble.Vowel.AH);
            e.strings(0.25, 2.8, m + 12, 0.05, 0, 0.9, 0.5);
        }
        e.glass(0.5, 2.6, 86, 0.06, 0);
        return played(e, 3.6);
    }

    private static float[] growth(Random r) {
        Ensemble e = new Ensemble(4.6, r);
        // It climbs, by fives and by threes, and every step is a little sooner than the one before.
        int[] up = {55, 62, 64, 67, 71, 74, 76, 79, 83, 86, 88, 91};
        double at = 0.02, gap = 0.17;
        for (int m : up) {
            e.kantele(at, m, 0.17, 0);
            at += gap;
            gap *= 0.90;
        }
        e.celesta(at, 91, 0.14, 0);
        e.strings(0.1, 2.0, 67, 0.09, 0, 1.2, 0.6);
        e.strings(0.1, 2.0, 74, 0.08, 0, 1.2, 0.6);
        float[] s = played(e, 2.6), rustle = Synth.buffer(4.6);
        // Leaves coming out.
        for (int k = 0; k < 70; k++) {
            double u = r.nextDouble();
            noise(rustle, 0.1 + 1.7 * Math.sqrt(u), 0.004, 0.012, 2200, 9000, 0.05 + 0.10 * u, r);
        }
        Synth.mix(s, rustle, 0, 0.5);
        return s;
    }

    private static float[] trade(Random r) {
        float[] s = Synth.buffer(0.9);
        // Coins told out on a board.
        double at = 0.004;
        for (int k = 0; k < 5; k++) {
            double f = 2900 + 900 * r.nextDouble();
            strike(s, at, 0.26 * (1 - 0.08 * k), f, new double[][]{{1, 1, 0.06}, {1.53, 0.8, 0.07}, {2.21, 0.5, 0.04}}, 1);
            strike(s, at, 0.20, 420, WOOD, 0.5);
            noise(s, at, 0.0004, 0.002, 2500, 13000, 0.35, r);
            at += 0.07 + 0.05 * r.nextDouble();
        }
        Synth.reverb(s, 0.3, 0.5, 0.10, false);
        return s;
    }

    /**
     * What is played at the tavern of an evening: a jig for a kantele, a fiddle,
     * a bass and a drum, clapped along to when it comes round again.
     */
    static float[] tavern() {
        Random r = new Random(379);
        // Sixteen bars of six quavers, in steps of a major scale on G; -9 holds the note before.
        int[][] jig = {
            {4, 2, 4, 7, 4, 2}, {3, 1, 3, 5, 3, 1}, {2, 4, 2, 0, 2, 4}, {1, -9, 2, 1, -1, -3},
            {4, 2, 4, 7, 4, 2}, {3, 1, 3, 5, 6, 5}, {4, 3, 2, 1, 2, -1}, {0, -9, -9, 0, 2, 3},
            {7, -9, 9, 8, 7, 6}, {5, -9, 7, 6, 5, 4}, {3, 4, 5, 4, 2, 0}, {1, -9, 2, 1, 3, 5},
            {7, -9, 9, 8, 7, 6}, {5, 6, 7, 9, 7, 5}, {4, 2, 3, 1, 2, -1}, {0, -9, -9, 0, -9, -9}};
        int[] chords = {0, 4, 0, 4, 0, 3, 4, 0, 0, 3, 3, 4, 0, 3, 4, 0}, major = {0, 2, 4, 5, 7, 9, 11};
        double quaver = 0.172, bar = 6 * quaver, len = 32 * bar;
        Ensemble e = new Ensemble(len + 2.5, r);
        for (int b = 0; b < 32; b++) {
            int[] line = jig[b % 16];
            boolean again = b >= 16;
            for (int k = 0; k < 6; k++) {
                if (line[k] == -9) {
                    continue;
                }
                int held = 1;
                while (k + held < 6 && line[k + held] == -9) {
                    held++;
                }
                int m = 67 + 12 * Math.floorDiv(line[k], 7) + major[Math.floorMod(line[k], 7)];
                double at = b * bar + k * quaver + 0.008 * r.nextDouble();
                e.kantele(at, m + 12, k % 3 == 0 ? 0.20 : 0.14, 0);
                if (again) {
                    e.strings(at - 0.01, held * quaver * 0.85, m, k % 3 == 0 ? 0.17 : 0.13, 0, 0.03, 1);
                }
            }
            int root = 43 + major[chords[b % 16]];
            e.bass(b * bar, root, 0.30);
            e.bass(b * bar + 3 * quaver, root + (b % 2 == 0 ? 7 : 12) - 12 * (root > 48 ? 1 : 0), 0.22);
            for (int k = 0; k < 6; k++) {
                double hit = k == 0 ? 0.24 : k == 3 ? 0.18 : k == 2 || k == 5 ? 0.09 : 0;
                if (hit > 0) {
                    e.skin(b * bar + k * quaver, k % 3 == 0 ? 92 : 150, hit, k % 3 == 0 ? 0.3 : 0.8, 0);
                }
            }
            if (again) {
                for (int h = 0; h < 5; h++) {
                    e.stick(b * bar + 3 * quaver + 0.018 * r.nextDouble(), 0.045, 0);
                }
            }
        }
        e.hall(1.1, 0.45);
        float[] out = e.mixed(len, 0.16)[0];
        Synth.normalize(out, 0.6f);
        return out;
    }
}
