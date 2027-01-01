package pl.aevum.audio;

import java.util.Random;

/**
 * The score of All Our Winters, composed at start-up rather than recorded.
 *
 * One slow tune in three, a cradle song for a village that means to see the
 * spring: {@link #TUNE}. Every season has it in its own light. They all keep
 * to the same seven notes, those of E minor, which are those of G major too,
 * so that winter and autumn lie in the dark of them and spring and summer in
 * the bright, and any of them can pass into any other, or have the drums of
 * war laid over it, without a wrong note.
 *
 * Spring is a kantele, summer a string section with a solo cello, autumn a
 * felted piano under the cello, winter glasses and a piano left alone, and
 * the night a humming choir and a celesta; see {@link Ensemble}. What lies
 * round the tune is composed anew each time.
 *
 * All that is heard in the land is as long and as fast as the rest of it, so
 * the layers run together and the drums fall in step.
 */
public final class Music {

    public enum Track {
        TITLE(66, 36, 0.160f),
        /** The music of summer; the other seasons have their own below. */
        FIELD(72, 32, 0.110f),
        SPRING(72, 32, 0.105f),
        AUTUMN(72, 32, 0.112f),
        WINTER(72, 32, 0.085f),
        /** After dark, in place of the season's. */
        NIGHT(72, 32, 0.078f),
        /** Blows are struck: skins, and the low strings in short strokes. */
        WAR(72, 32, 0.135f),
        /** The thick of it, over the former. */
        FRAY(72, 32, 0.120f),
        /** An enemy near and no blow struck yet. */
        TENSION(72, 32, 0.085f),
        /** Something won, and something lost: four bars, played once over the rest. */
        TRIUMPH(72, 4, 0.165f),
        LAMENT(72, 4, 0.145f);

        /** A phrase played once over the land's music, not looped. */
        public boolean phrase() {
            return this == TRIUMPH || this == LAMENT;
        }

        final double bpm;
        final int bars;
        /** How loud it is on the average. */
        final float level;

        Track(double bpm, int bars, float level) {
            this.bpm = bpm;
            this.bars = bars;
            this.level = level;
        }

        /** Seconds to a bar: three beats. */
        public double bar() {
            return 3 * 60.0 / bpm;
        }

        public double seconds() {
            return bars * bar();
        }
    }

    /** E minor in semitones above its lowest note. */
    private static final int[] SCALE = {0, 2, 3, 5, 7, 8, 10};
    private static final int REST = -99;

    /**
     * The tune, sixteen bars of {step of the scale over E4, beats}: it reaches
     * up a fourth and sinks back in steps, twice, goes higher the second time
     * round, and comes home.
     */
    private static final double[][][] TUNE = {
        {{4, 2}, {7, 1}}, {{6, 1.5}, {5, 0.5}, {4, 1}}, {{2, 2}, {3, 1}}, {{4, 3}},
        {{3, 2}, {6, 1}}, {{5, 1.5}, {4, 0.5}, {3, 1}}, {{2, 1}, {1, 1}, {0, 1}}, {{1, 3}},
        {{4, 2}, {7, 1}}, {{8, 1.5}, {9, 0.5}, {7, 1}}, {{6, 2}, {4, 1}}, {{5, 1}, {4, 1}, {2, 1}},
        {{3, 2}, {5, 1}}, {{4, 1.5}, {3, 0.5}, {1, 1}}, {{0, 3}}, {{0, 2}, {REST, 1}},
    };
    /** The chords under it, by the step they stand on; and under the same tune two steps up, where it is in the major. */
    private static final int[] DARK = {0, 5, 5, 2, 6, 3, 5, 4, 0, 5, 2, 5, 3, 4, 0, 0}, LIGHT = {2, 6, 0, 2, 6, 5, 2, 6, 2, 0, 4, 5, 3, 6, 2, 2};
    /** What may come between, when the tune has been. */
    private static final int[][] DARK_WAYS = {{5, 2, 6, 0, 5, 3, 4, 4}, {3, 6, 2, 5, 3, 0, 4, 4}, {0, 6, 5, 2, 3, 0, 5, 4}}, LIGHT_WAYS = {{5, 6, 2, 0, 5, 3, 6, 6}, {0, 5, 2, 6, 3, 5, 6, 6}, {3, 6, 4, 0, 5, 2, 3, 6}};
    private static final double[][] PACES = {{2, 1}, {1.5, 0.5, 1}, {3}, {1, 1, 1}, {2, 1}, {1, 2}};
    /** Seconds that are worked out past the end of a loop, for what rings on. */
    private static final double TAIL = 6.5;
    /** The bar the tune comes in, and the first one after it. */
    private static final int TUNE_AT = 4, AFTER = 20;

    private Music() {
    }

    /** One piece being written down. */
    private static final class Sheet {
        final Ensemble e;
        final Random rng;
        final double beat;
        final boolean light;
        final int bars;
        final int[] chords;

        Sheet(Track t, Random rng, boolean light) {
            this.rng = rng;
            this.light = light;
            bars = t.bars;
            beat = 60.0 / t.bpm;
            e = new Ensemble(t.seconds() + (t.phrase() ? 3.5 : TAIL), rng);
            chords = new int[bars];
            int home = light ? 2 : 0;
            int[] tune = light ? LIGHT : DARK, way = (light ? LIGHT_WAYS : DARK_WAYS)[rng.nextInt(3)];
            for (int b = 0; b < bars; b++) {
                chords[b] = b < TUNE_AT ? (b % 2 == 0 ? home : 5) : b < AFTER ? tune[b - TUNE_AT] : b < AFTER + 8 ? way[b - AFTER] : b % 4 == 1 ? 5 : b % 4 == 2 ? light ? 6 : 3 : home;
            }
        }

        double at(int bar, double beats) {
            return (bar * 3 + beats) * beat;
        }

        /** No two hands strike quite together. */
        double near(int bar, double beats) {
            return at(bar, beats) + 0.004 + 0.014 * rng.nextDouble();
        }

        double touch() {
            return 0.86 + 0.28 * rng.nextDouble();
        }

        /** The note of chord {@code bar} that lies next to {@code about}, going by {@code k} notes of it. */
        int chord(int bar, int k, int low) {
            int step = chords[bar] + (k % 3) * 2 + 7 * (k / 3);
            int m = midi(step, 40);
            while (m < low) {
                m += 12;
            }
            while (m >= low + 12 && k < 3) {
                m -= 12;
            }
            return m;
        }

        /** The {@code k}-th note of chord {@code bar} counted upward from its root, which lies within the octave over {@code low}. */
        int up(int bar, int k, int low) {
            int root = root(bar, low), step = chords[bar];
            return root + midi(step + k % 3 * 2 + 7 * (k / 3), 40) - midi(step, 40);
        }

        int root(int bar, int low) {
            return chord(bar, 0, low);
        }
    }

    /** The key of a step of the scale over {@code base}, an E. */
    private static int midi(int step, int base) {
        return base + 12 * Math.floorDiv(step, 7) + SCALE[Math.floorMod(step, 7)];
    }

    public static float[][] render(Track track, long seed) {
        return render(track, seed, 0);
    }

    /** Left and right. @param take the same tune in other company: 0, 1, 2 .. */
    public static float[][] render(Track track, long seed, int take) {
        Random rng = new Random(seed * 31 + track.ordinal() * 101L + take * 7919L);
        boolean light = track == Track.SPRING || track == Track.FIELD || track == Track.TRIUMPH;
        Sheet s = new Sheet(track, rng, light);
        double lasts = 3.0, wet = 0.9;
        switch (track) {
            case TITLE -> title(s);
            case SPRING -> spring(s, take);
            case FIELD -> summer(s, take);
            case AUTUMN -> autumn(s, take);
            case WINTER -> {
                winter(s, take);
                lasts = 4.2;
                wet = 1.1;
            }
            case NIGHT -> {
                night(s);
                lasts = 4.0;
            }
            case WAR -> {
                war(s);
                lasts = 1.8;
                wet = 0.7;
            }
            case FRAY -> {
                fray(s);
                lasts = 1.8;
                wet = 0.7;
            }
            case TENSION -> tension(s);
            case TRIUMPH -> triumph(s);
            case LAMENT -> lament(s);
        }
        s.e.hall(lasts, wet);
        float[][] out = s.e.mixed(track.phrase() ? 0 : track.seconds(), track.level);
        if (track.phrase()) {
            Synth.fadeEnds(out[0], 0.02);
            Synth.fadeEnds(out[1], 0.02);
        }
        return out;
    }

    // ----------------------------------------------------------------- the tune

    private interface Player {
        void note(double at, double seconds, int midi, int before);
    }

    /** Plays bars {@code from .. to} of the tune from bar {@code bar} on. @param base the E it is counted from */
    private static void tune(Sheet s, int bar, int from, int to, int base, Player p) {
        int before = 0;
        for (int b = from; b < to; b++) {
            double t = 0;
            for (double[] n : TUNE[b]) {
                if (n[0] != REST) {
                    int m = midi((int) n[0] + (s.light ? 2 : 0), base);
                    p.note(s.at(bar + b - from, t), n[1] * s.beat, m, before);
                    before = m;
                }
                t += n[1];
            }
        }
    }

    /** Something new over the chords, in the rhythms of the tune: it goes by steps, and rests on notes of the chord. */
    private static void wander(Sheet s, int from, int to, int base, Player p) {
        int step = (s.light ? 6 : 4) + s.rng.nextInt(3), before = 0, pull = s.rng.nextBoolean() ? 1 : -1;
        for (int b = from; b < to; b++) {
            double[] pace = b == to - 1 ? PACES[2] : PACES[s.rng.nextInt(PACES.length)];
            double t = 0;
            for (int k = 0; k < pace.length; k++) {
                if (k == 0) {
                    // On the first beat a note of the chord, the nearest in the way it is going.
                    for (int d = 0; d < 7; d++) {
                        int over = Math.floorMod(step + pull * d - s.chords[b], 7);
                        if (over == 0 || over == 2 || over == 4) {
                            step += pull * d;
                            break;
                        }
                    }
                } else {
                    step += s.rng.nextInt(4) == 0 ? 2 * pull : pull;
                }
                if (step > 9 || step < 1) {
                    pull = step > 9 ? -1 : 1;
                    step += 2 * pull;
                } else if (s.rng.nextInt(3) == 0) {
                    pull = -pull;
                }
                int m = midi(step, base);
                p.note(s.at(b, t), pace[k] * s.beat, m, before);
                before = m;
                t += pace[k];
            }
        }
    }

    // ------------------------------------------------------------- what goes with it

    /** A piano's left hand and a little of its right, in quavers; each way of breaking a chord is another. */
    private static final int[][] BROKEN = {{0, 2, 4, 5, 4, 2}, {0, 2, 3, 4, 3, 2}, {0, -1, 2, 4, 3, -1}, {0, 2, 4, 3, 5, 4}};

    private static void broken(Sheet s, int from, int to, double level, int low, int way) {
        int[] order = BROKEN[way];
        for (int b = from; b < to; b++) {
            for (int k = 0; k < 6; k++) {
                if (order[k] >= 0) {
                    s.e.piano(s.near(b, k * 0.5), s.up(b, order[k], low), level * (k == 0 ? 1.15 : k == 3 ? 0.8 : 0.66) * s.touch(), (6 - k) * 0.5 * s.beat + 0.1);
                }
            }
        }
    }

    private static void kantele(Sheet s, int from, int to, double level, int low, int way) {
        int[][] ways = {{0, 2, 3, 4, 5, 4}, {0, 3, 2, 5, 4, 3}, {0, 2, 4, 6, 5, 3}};
        int[] order = ways[way % 3];
        for (int b = from; b < to; b++) {
            for (int k = 0; k < 6; k++) {
                if (k % 2 == 1 && s.rng.nextInt(9) == 0) {
                    continue;
                }
                s.e.kantele(s.near(b, k * 0.5), s.up(b, order[k], low), level * (k == 0 ? 1.2 : k % 2 == 0 ? 0.85 : 0.65) * s.touch(), -0.45 + 0.15 * order[k]);
            }
        }
    }

    /** Long chords in the strings, each part going to the nearest note of the next. */
    private static void pad(Sheet s, int from, int to, double level, int low, double bright) {
        for (int b = from; b < to; b++) {
            int held = 1;
            while (b + held < to && s.chords[b + held] == s.chords[b] && held < 2) {
                held++;
            }
            for (int k = 0; k < 3; k++) {
                int m = s.chord(b, k, low);
                s.e.strings(s.at(b, 0) - 0.25, held * 3 * s.beat - 0.15, m, level * (k == 0 ? 0.9 : 1), 0.5 - 0.5 * k, 0.9, bright);
            }
            s.e.strings(s.at(b, 0) - 0.2, held * 3 * s.beat - 0.15, s.root(b, 40), level * 0.9, 0.4, 0.8, bright * 0.7);
            b += held - 1;
        }
    }

    private static void basses(Sheet s, int from, int to, double level) {
        for (int b = from; b < to; b++) {
            s.e.bass(s.near(b, 0), s.root(b, 33), level);
            if (b % 2 == 1) {
                s.e.bass(s.near(b, 2), s.up(b, 2, 28), level * 0.55);
            }
        }
    }

    private static void hum(Sheet s, int from, int to, double level, int low, Ensemble.Vowel v) {
        for (int b = from; b < to; b++) {
            for (int k = 0; k < 3; k++) {
                s.e.choir(s.at(b, 0) - 0.15, 3 * s.beat, s.chord(b, k, low), level, -0.4 + 0.4 * k, v);
            }
        }
    }

    // ------------------------------------------------------------------ the pieces

    private static void title(Sheet s) {
        // The head of the tune on the piano alone; then all of it on the cello, with everything coming in behind.
        tune(s, 0, 0, 4, 64, (at, len, m, was) -> {
            s.e.piano(at, m, 0.20, len * 1.3);
            s.e.celesta(at + 0.01, m + 12, 0.035, 0.4);
        });
        for (int b = 0; b < 4; b++) {
            s.chords[b] = DARK[b];
            s.e.piano(s.at(b, 0), s.root(b, 40), 0.17, 2.6);
            s.e.piano(s.near(b, 1), s.up(b, 2, 48), 0.08, 1.6);
        }
        broken(s, 4, 32, 0.115, 45, 0);
        tune(s, TUNE_AT, 0, 16, 52, (at, len, m, was) -> s.e.cello(at, len * 0.97, m, was, 0.30, -0.1));
        pad(s, 8, 32, 0.075, 55, 0.35);
        basses(s, 12, 32, 0.15);
        hum(s, 12, 20, 0.045, 55, Ensemble.Vowel.OO);
        // And once more, high and wide, its second half.
        int[] again = new int[8];
        for (int b = 0; b < 8; b++) {
            again[b] = DARK[8 + b];
            s.chords[20 + b] = again[b];
        }
        tune(s, 20, 8, 16, 64, (at, len, m, was) -> {
            s.e.strings(at - 0.08, len, m, 0.15, -0.35, 0.20, 0.8);
            s.e.choir(at, len * 0.95, m, 0.07, 0.3, Ensemble.Vowel.AH);
        });
        for (int b = 16; b < 28; b++) {
            s.e.skin(s.at(b, 0), 70, 0.18, 0.1, 0);
            s.e.skin(s.at(b, 2), 84, 0.07, 0.4, 0.3);
        }
        s.e.iron(s.at(20, 0), 330, 0.05, 0.2);
        // It goes out as it came in.
        tune(s, 32, 12, 16, 64, (at, len, m, was) -> s.e.piano(at, m, 0.15, len * 1.4));
        for (int b = 32; b < 36; b++) {
            s.e.piano(s.at(b, 0), s.root(b, 40), 0.13, 2.6);
        }
    }

    private static void spring(Sheet s, int take) {
        kantele(s, 0, s.bars, 0.12, 55, take + s.rng.nextInt(3));
        basses(s, 2, s.bars, 0.13);
        tune(s, TUNE_AT, 0, 16, 64, (at, len, m, was) -> {
            s.e.piano(at, m, 0.27, len * 1.2);
            s.e.celesta(at + 0.012, m + 12, 0.075, 0.45);
        });
        pad(s, 12, s.bars, 0.050, 55, 0.35);
        if (take % 2 == 0) {
            wander(s, AFTER, 28, 64, (at, len, m, was) -> s.e.kantele(at, m, 0.20, 0.3));
        } else {
            wander(s, AFTER, 28, 52, (at, len, m, was) -> s.e.cello(at, len * 0.95, m, was, 0.16, -0.25));
        }
        for (int b = 8; b < 28; b++) {
            s.e.skin(s.near(b, 0), 92, 0.07, 0.5, 0.15);
            s.e.shaker(s.near(b, 1), 0.030, -0.5);
            s.e.shaker(s.near(b, 2), 0.022, -0.5);
        }
    }

    private static void summer(Sheet s, int take) {
        pad(s, 0, s.bars, 0.085, 55, 0.45);
        kantele(s, 4, s.bars, 0.075, 55, take + 1);
        basses(s, 0, s.bars, 0.14);
        tune(s, TUNE_AT, 0, 16, 52, (at, len, m, was) -> s.e.cello(at, len * 0.97, m, was, 0.24, -0.15));
        // The strings take up its second half with the cello.
        tune(s, 12, 8, 16, 64, (at, len, m, was) -> s.e.strings(at - 0.06, len, m, 0.075, 0.35, 0.22, 0.6));
        if (take % 2 == 0) {
            wander(s, AFTER, 28, 64, (at, len, m, was) -> s.e.piano(at, m, 0.14, len * 1.3));
        } else {
            wander(s, AFTER, 28, 64, (at, len, m, was) -> s.e.strings(at - 0.06, len, m, 0.10, -0.3, 0.25, 0.6));
        }
    }

    private static void autumn(Sheet s, int take) {
        broken(s, 0, s.bars, 0.135, 45, (take + s.rng.nextInt(2)) % BROKEN.length);
        tune(s, TUNE_AT, 0, 16, 52, (at, len, m, was) -> s.e.cello(at, len * 0.97, m, was, 0.27, -0.15));
        pad(s, 12, 30, 0.055, 52, 0.25);
        wander(s, AFTER, 28, 64, (at, len, m, was) -> {
            if (take % 2 == 0) {
                s.e.choir(at, len * 0.95, m, 0.075, 0.25, Ensemble.Vowel.OO);
            } else {
                s.e.cello(at, len * 0.96, m - 12, was == 0 ? 0 : was - 12, 0.18, 0.2);
            }
        });
        for (int b = 1; b < s.bars; b += 4) {
            s.e.skin(s.near(b, 0), 54, 0.11, 0, -0.1);
        }
    }

    private static void winter(Sheet s, int take) {
        // Hardly anything: one glass under another, and a piano that leaves every note alone.
        for (int b = 0; b < s.bars; b += 2) {
            int k = s.rng.nextInt(3);
            s.e.glass(s.at(b, 0), 6 * s.beat - 0.6, s.chord(b, k, 64), 0.045, -0.5 + s.rng.nextDouble());
            s.e.glass(s.at(b, 1.5), 4 * s.beat, s.chord(b, (k + 1) % 3, 71), 0.022, 0.5 - s.rng.nextDouble());
            s.e.strings(s.at(b, 0) - 0.3, 6 * s.beat, s.root(b, 40), 0.050, 0.2, 1.5, 0.1);
        }
        tune(s, TUNE_AT, 0, 16, 64, (at, len, m, was) -> s.e.piano(at, m, 0.19, len * 1.8));
        for (int b = TUNE_AT; b < 28; b++) {
            s.e.piano(s.near(b, 0), s.root(b, 45), 0.10, 2.4);
            if (b % 2 == 1) {
                s.e.piano(s.near(b, 1.5), s.up(b, 2, 52), 0.055, 1.8);
            }
        }
        for (int b = 0; b < s.bars; b++) {
            if (b < 4 || b >= AFTER || s.rng.nextInt(4) == 0) {
                // Frost falling off a branch.
                double t = s.rng.nextInt(5) * 0.5;
                s.e.celesta(s.near(b, t), s.up(b, 3 + s.rng.nextInt(3), 64), 0.05, s.rng.nextDouble() * 1.4 - 0.7);
                s.e.celesta(s.near(b, t + 0.5), s.up(b, 2 + s.rng.nextInt(3), 64), 0.03, s.rng.nextDouble() * 1.4 - 0.7);
            }
        }
        if (take % 2 == 1) {
            hum(s, AFTER, 28, 0.035, 52, Ensemble.Vowel.HUM);
        }
    }

    private static void night(Sheet s) {
        hum(s, 0, s.bars, 0.055, 50, Ensemble.Vowel.HUM);
        tune(s, TUNE_AT, 0, 16, 76, (at, len, m, was) -> s.e.celesta(at + 0.01 * s.rng.nextDouble(), m, 0.12, 0.25));
        for (int b = 0; b < s.bars; b++) {
            if (b % 2 == 0) {
                s.e.piano(s.near(b, 0), s.root(b, 40), 0.13, 4.5);
            } else {
                s.e.piano(s.near(b, 1), s.up(b, 2, 48), 0.06, 2.0);
            }
        }
        wander(s, AFTER, 28, 52, (at, len, m, was) -> s.e.cello(at, len * 0.95, m, was, 0.10, -0.3));
    }

    private static void war(Sheet s) {
        // Six to the bar, leaning now on the first and fourth and now on every other one.
        int[][] beats = {{3, 0, 1, 2, 0, 1}, {3, 0, 2, 0, 2, 1}};
        for (int b = 0; b < s.bars; b++) {
            int[] p = beats[b % 4 == 3 ? 1 : 0];
            for (int k = 0; k < 6; k++) {
                double at = s.at(b, k * 0.5) + 0.004 * s.rng.nextDouble();
                if (p[k] >= 2) {
                    s.e.skin(at, p[k] == 3 ? 71 : 92, p[k] == 3 ? 0.40 : 0.28, 0.2, p[k] == 3 ? -0.1 : 0.25);
                } else if (p[k] == 1) {
                    s.e.skin(at, 196, 0.15, 0.8, -0.4);
                }
                if (b % 8 == 7) {
                    s.e.skin(at + 0.25 * s.beat, 74 + 6 * k, 0.10 + 0.03 * k, 0.5, 0.4);
                }
                // The note above the lowest every fourth bar: it will not lie still.
                int m = b % 4 == 2 ? (k > 3 ? 43 : 41) : k == 3 ? 43 : 40;
                m = m == 41 ? 42 : m;
                s.e.strokes(at, 0.13, m, k % 3 == 0 ? 0.30 : 0.20, 0.3);
            }
        }
        // Voices, long and low, on the bones of the tune.
        int[] bones = {4, 6, 2, 4, 3, 5, 2, 1};
        for (int b = 0; b < s.bars; b += 2) {
            if (b % 16 >= 4) {
                int m = midi(bones[b / 2 % 8], 52);
                s.e.choir(s.at(b, 0), 6 * s.beat - 0.3, m, 0.15, -0.3, Ensemble.Vowel.OO);
                s.e.choir(s.at(b, 0), 6 * s.beat - 0.3, 40, 0.13, 0.3, Ensemble.Vowel.OO);
            }
        }
    }

    private static void fray(Sheet s) {
        for (int b = 0; b < s.bars; b++) {
            for (int k = 0; k < 12; k++) {
                double at = s.at(b, k * 0.25) + 0.003 * s.rng.nextDouble();
                boolean heavy = k == 0 || k == 3 || k == 6 || k == 10;
                if (heavy) {
                    s.e.skin(at, k == 0 ? 64 : 82, k == 0 ? 0.48 : 0.32, 0.12, k % 4 == 2 ? 0.3 : -0.3);
                } else if (b % 2 == 1 || k % 2 == 0) {
                    s.e.skin(at, 168 + 22 * (k % 3), 0.15, 0.7, k % 2 == 0 ? 0.5 : -0.5);
                }
                if (k % 3 == 1) {
                    s.e.stick(at, 0.06, 0.6);
                }
                int m = b % 4 == 3 ? 47 + (k > 5 ? 2 : 0) : b % 4 == 1 ? 48 : 52;
                s.e.strokes(at, 0.07, m, 0.20, -0.35);
            }
            if (b % 4 == 0) {
                s.e.iron(s.at(b, 0), 196, 0.10, -0.2);
                s.e.choir(s.at(b, 0), 2.2 * s.beat, 52, 0.20, 0, Ensemble.Vowel.AH);
                s.e.choir(s.at(b, 0), 2.2 * s.beat, 59, 0.17, 0, Ensemble.Vowel.AH);
            }
        }
    }

    private static void tension(Sheet s) {
        for (int b = 0; b < s.bars; b++) {
            double grows = 0.35 + 0.65 * (b % 8) / 7.0;
            for (int k = 0; k < 12; k++) {
                s.e.strokes(s.at(b, k * 0.25), 0.12, b % 8 > 5 ? 42 : 40, 0.15 * grows * (k % 3 == 0 ? 1.2 : 0.8), 0.2);
            }
            if (b % 2 == 0) {
                s.e.skin(s.at(b, 0), 68, 0.17, 0, 0);
                s.e.skin(s.at(b, 0.5), 64, 0.10, 0, 0);
            }
            if (b % 8 == 4) {
                // Two glasses that are at odds.
                s.e.glass(s.at(b, 0), 4 * 3 * s.beat - 1.2, 71, 0.030, -0.6);
                s.e.glass(s.at(b, 1), 4 * 3 * s.beat - 2.0, 72, 0.022, 0.6);
            }
        }
    }

    private static void triumph(Sheet s) {
        int[] way = {2, 5, 6, 2};
        System.arraycopy(way, 0, s.chords, 0, 4);
        kantele(s, 0, 3, 0.16, 55, 0);
        pad(s, 0, 4, 0.11, 55, 0.8);
        double[][][] rise = {{{6, 1.5}, {7, 0.5}, {8, 1}}, {{9, 2}, {11, 1}}, {{10, 1.5}, {9, 0.5}, {8, 1}}, {{9, 3}}};
        for (int b = 0; b < 4; b++) {
            double t = 0;
            for (double[] n : rise[b]) {
                int m = midi((int) n[0], 64);
                s.e.strings(s.at(b, t) - 0.05, n[1] * s.beat, m, 0.16, -0.3, 0.12, 0.9);
                s.e.choir(s.at(b, t), n[1] * s.beat * 0.95, m - 12, 0.10, 0.3, Ensemble.Vowel.AH);
                s.e.celesta(s.at(b, t), m + 12, 0.05, 0.4);
                t += n[1];
            }
            s.e.skin(s.at(b, 0), 56, 0.28, 0.1, 0);
            s.e.skin(s.at(b, 1.5), 84, 0.14, 0.4, 0.3);
            s.e.skin(s.at(b, 2), 84, 0.12, 0.4, -0.3);
        }
        s.e.iron(s.at(0, 0), 392, 0.05, 0.3);
        s.e.iron(s.at(3, 0), 392, 0.06, -0.3);
    }

    private static void lament(Sheet s) {
        int[] way = {0, 5, 3, 0};
        System.arraycopy(way, 0, s.chords, 0, 4);
        pad(s, 0, 4, 0.085, 52, 0.15);
        double[][][] fall = {{{7, 2}, {6, 1}}, {{4, 1.5}, {5, 0.5}, {4, 1}}, {{3, 1}, {2, 1}, {1, 1}}, {{0, 3}}};
        int before = 0;
        for (int b = 0; b < 4; b++) {
            double t = 0;
            for (double[] n : fall[b]) {
                int m = midi((int) n[0], 52);
                s.e.cello(s.at(b, t), n[1] * s.beat * 0.97, m, before, 0.30, -0.1);
                before = m;
                t += n[1];
            }
            s.e.piano(s.at(b, 0), s.root(b, 40), 0.15, 2.6);
        }
        s.e.skin(s.at(0, 0), 48, 0.22, 0, 0);
        s.e.skin(s.at(3, 0), 48, 0.18, 0, 0);
    }
}
