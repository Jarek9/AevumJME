package pl.aevum.audio;

import java.util.Random;

/**
 * The players, and the hall they sit in.
 *
 * A felted piano, a kantele, a celesta and glasses are struck or plucked:
 * each of their partials is a resonance that is set ringing and dies away by
 * itself. A string section, a solo cello and a choir are sustained: several
 * voices read the same wave, each a little out of tune with the next and with
 * a vibrato of its own. Skins and wood keep time. Everything has its place
 * from left to right, and is sent in its own measure into one large room.
 *
 * Nothing is recorded; a piece takes a second or so to work out.
 */
final class Ensemble {

    static final int RATE = Synth.RATE;
    private static final int WAVE = 2048;

    /** What a choir sings: closed lips, a dark vowel, an open one; the centres and the widths of its resonances in Hz, and how strong each is. */
    enum Vowel {
        HUM(new double[]{240, 950, 2200}, new double[]{90, 160, 300}, new double[]{1, 0.05, 0.02}),
        OO(new double[]{330, 760, 2400}, new double[]{90, 120, 260}, new double[]{1, 0.35, 0.05}),
        AH(new double[]{660, 1120, 2650}, new double[]{130, 150, 260}, new double[]{1, 0.60, 0.22});

        final double[] at, wide, strong;

        Vowel(double[] at, double[] wide, double[] strong) {
            this.at = at;
            this.wide = wide;
            this.strong = strong;
        }
    }

    final float[] left, right;
    private final float[] hallLeft, hallRight;
    private final Random rng;

    Ensemble(double seconds, Random rng) {
        int n = (int) (seconds * RATE);
        left = new float[n];
        right = new float[n];
        hallLeft = new float[n];
        hallRight = new float[n];
        this.rng = rng;
    }

    static double hertz(double midi) {
        return 440.0 * Math.pow(2, (midi - 69) / 12.0);
    }

    // ------------------------------------------------------- struck and plucked

    /**
     * One resonance, set ringing: a sine that dies away.
     *
     * @param rings seconds until it has fallen to a third
     * @param stops when a damper comes down on it, in seconds after {@code at}
     */
    private void ring(double at, double f, double level, double rings, double stops, double attack, double pan, double hall) {
        if (f > RATE * 0.45 || level < 1e-5) {
            return;
        }
        int from = (int) (at * RATE), n = (int) (Math.min(rings * 6.5, stops + 0.35) * RATE), rise = Math.max(1, (int) (attack * RATE));
        double w = 2 * Math.PI * f / RATE, r = Math.exp(-1.0 / (rings * RATE)), c = 2 * r * Math.cos(w), rr = r * r, phase = rng.nextDouble() * 0.6;
        double y1 = Math.sin(phase - w) / r, y2 = Math.sin(phase - 2 * w) / rr;
        float gl = (float) (level * Math.cos((pan + 1) * Math.PI / 4)), gr = (float) (level * Math.sin((pan + 1) * Math.PI / 4)), h = (float) hall;
        int damp = (int) (stops * RATE);
        double over = 1, falls = Math.exp(-1.0 / (0.09 * RATE));
        for (int i = 0; i < n; i++) {
            double y = c * y1 - rr * y2;
            y2 = y1;
            y1 = y;
            int p = from + i;
            if (p < 0 || p >= left.length) {
                continue;
            }
            if (i > damp) {
                over *= falls;
            }
            float v = (float) (y * over * (i < rise ? 0.5 - 0.5 * Math.cos(Math.PI * i / rise) : 1));
            left[p] += v * gl;
            right[p] += v * gr;
            hallLeft[p] += v * gl * h;
            hallRight[p] += v * gr * h;
        }
    }

    /** A puff of noise between two frequencies, for hammers, bows, fingers and rattles. */
    private void breath(double at, double attack, double falls, double low, double high, double level, double pan, double hall) {
        int from = (int) (at * RATE), n = (int) ((attack + falls * 6) * RATE), rise = Math.max(1, (int) (attack * RATE));
        double a = 1 - Math.exp(-2 * Math.PI * high / RATE), b = 1 - Math.exp(-2 * Math.PI * low / RATE), lp = 0, lp2 = 0, hp = 0;
        float gl = (float) (level * Math.cos((pan + 1) * Math.PI / 4)), gr = (float) (level * Math.sin((pan + 1) * Math.PI / 4)), h = (float) hall;
        for (int i = 0; i < n; i++) {
            lp += a * (rng.nextDouble() * 2 - 1 - lp);
            lp2 += a * (lp - lp2);
            hp += b * (lp2 - hp);
            double e = i < rise ? i / (double) rise : Math.exp(-(i - rise) / (falls * RATE));
            int p = from + i;
            if (p < 0 || p >= left.length) {
                continue;
            }
            float v = (float) ((lp2 - hp) * e);
            left[p] += v * gl;
            right[p] += v * gr;
            hallLeft[p] += v * gl * h;
            hallRight[p] += v * gr * h;
        }
    }

    /** A piano with felt between its hammers and its strings. @param holds seconds until the key is let go */
    void piano(double at, double midi, double level, double holds) {
        double f = hertz(midi), pan = Math.max(-0.5, Math.min(0.5, (midi - 62) / 50.0)), long1 = 3.0 * Math.pow(220 / f, 0.45), soft = 1.15 + 0.5 * (1 - Math.min(1, level * 4));
        for (int n = 1; n <= 9; n++) {
            double fn = f * n * Math.sqrt(1 + 0.00035 * n * n), a = level * Math.pow(n, -soft) * Math.exp(-fn / 4200) * (n == 1 ? 1.0 : 0.85 + 0.3 * rng.nextDouble());
            double rings = long1 / (1 + 0.38 * (n - 1));
            // Two strings to a key, not quite together: it sings, and then fades in waves.
            ring(at, fn * 0.99985, a * 0.55, rings, holds, 0.005, pan - 0.1, 0.5);
            ring(at, fn * 1.00022, a * 0.45, rings * 0.7, holds, 0.005, pan + 0.1, 0.5);
        }
        breath(at, 0.002, 0.018, 90, 900, level * 0.55, pan, 0.3);
    }

    /** Wire strings over a small box of wood, let ring. */
    void kantele(double at, double midi, double level, double pan) {
        double f = hertz(midi);
        for (int n = 1; n <= 11; n++) {
            double fn = f * n * Math.sqrt(1 + 0.00012 * n * n), a = level * Math.pow(n, -0.95) * Math.abs(Math.sin(Math.PI * n * 0.23)) * Math.exp(-fn / 5200);
            double rings = 1.9 * Math.pow(330 / f, 0.3) / (1 + 0.05 * n * n);
            ring(at, fn * 0.9996, a * 0.6, rings, 99, 0.0012, pan - 0.12, 0.55);
            ring(at + 0.0008, fn * 1.0006, a * 0.5, rings * 0.85, 99, 0.0012, pan + 0.12, 0.55);
        }
        breath(at, 0.001, 0.006, 900, 4500, level * 0.35, pan, 0.4);
    }

    /** Steel plates over boxes: small, round and far off. */
    void celesta(double at, double midi, double level, double pan) {
        double f = hertz(midi);
        ring(at, f, level, 1.25, 99, 0.002, pan, 0.9);
        ring(at, f * 2.004, level * 0.16, 0.8, 99, 0.002, pan, 0.9);
        ring(at, f * 3.93, level * 0.20, 0.22, 99, 0.001, pan, 0.9);
        ring(at, f * 9.1, level * 0.05, 0.06, 99, 0.001, pan, 0.9);
    }

    /** A wet finger round the rim of a glass: it comes from nowhere and goes there again. */
    void glass(double at, double seconds, double midi, double level, double pan) {
        int from = (int) (at * RATE), n = (int) ((seconds + 1.6) * RATE);
        double f = hertz(midi), p1 = 0, p2 = 0, p3 = 0, turn = rng.nextDouble() * 6, pace = 3.4 + 1.6 * rng.nextDouble(), in = Math.min(0.9, seconds * 0.4);
        float gl = (float) Math.cos((pan + 1) * Math.PI / 4), gr = (float) Math.sin((pan + 1) * Math.PI / 4);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE, e = Math.min(1, t / in);
            e = e * e * (3 - 2 * e) * (t > seconds ? Math.exp(-(t - seconds) / 0.4) : 1);
            double wave = 1 + 0.16 * Math.sin(turn + 2 * Math.PI * pace * t);
            p1 += f / RATE;
            p2 += f * 2.007 / RATE;
            p3 += f * 3.02 / RATE;
            float v = (float) (level * e * wave * (Math.sin(2 * Math.PI * p1) + 0.14 * Math.sin(2 * Math.PI * p2) + 0.05 * Math.sin(2 * Math.PI * p3)));
            add(from + i, v * gl, v * gr, 0.9f);
        }
    }

    /** A double bass, plucked with the side of a finger. */
    void bass(double at, double midi, double level) {
        double f = hertz(midi);
        for (int n = 1; n <= 7; n++) {
            ring(at, f * n * (1 + 0.0002 * n * n), level * Math.pow(n, -1.15) * (n == 1 ? 0.8 : 1), 0.95 / (1 + 0.45 * (n - 1)), 99, 0.006, 0.05 * n - 0.15, 0.25);
        }
        breath(at, 0.002, 0.02, 120, 1100, level * 0.35, 0, 0.2);
    }

    // ---------------------------------------------------------------- sustained

    private void add(int p, float l, float r, float hall) {
        if (p >= 0 && p < left.length) {
            left[p] += l;
            right[p] += r;
            hallLeft[p] += l * hall;
            hallRight[p] += r * hall;
        }
    }

    private interface Partial {
        double at(int n, double hertz);
    }

    /** One turn of a wave made of these partials, none of them too high to be played. */
    private float[] wave(double f, Partial of) {
        double[] sum = new double[WAVE];
        double all = 0;
        for (int n = 1; n * f < 9000 && n < 64; n++) {
            double a = of.at(n, n * f), phase = rng.nextDouble() * 6.2832;
            all += a * a;
            for (int i = 0; i < WAVE; i++) {
                sum[i] += a * Math.sin(2 * Math.PI * n * i / WAVE + phase);
            }
        }
        float[] out = new float[WAVE + 1];
        double k = 1 / Math.sqrt(Math.max(1e-9, all * 0.5)) * 0.35;
        for (int i = 0; i <= WAVE; i++) {
            out[i] = (float) (sum[i % WAVE] * k);
        }
        return out;
    }

    /**
     * Several at once on one note.
     *
     * @param voices how many; {@code cents} how far they are out with each other, {@code shakes} how far each vibrates
     */
    private void section(float[] wave, double at, double seconds, double f, double level, double pan, double wide, int voices, double cents, double shakes,
                         double attack, double release, double hall) {
        int from = (int) (at * RATE), n = (int) ((seconds + release) * RATE);
        for (int v = 0; v < voices; v++) {
            double off = Math.pow(2, (voices == 1 ? 0 : (v / (voices - 1.0) * 2 - 1) * cents + rng.nextGaussian() * cents * 0.3) / 1200), phase = rng.nextDouble() * WAVE;
            double pace = 4.6 + 1.2 * rng.nextDouble(), turn = rng.nextDouble() * 6.28, drift = 0.13 + 0.2 * rng.nextDouble(), late = rng.nextDouble() * 0.05;
            double side = Math.max(-1, Math.min(1, pan + (voices == 1 ? 0 : (v / (voices - 1.0) * 2 - 1) * wide))), own = level / Math.sqrt(voices);
            float gl = (float) (own * Math.cos((side + 1) * Math.PI / 4)), gr = (float) (own * Math.sin((side + 1) * Math.PI / 4)), h = (float) hall;
            double step = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) RATE - late;
                if ((i & 31) == 0) {
                    double deep = Math.min(1, Math.max(0, t) / 0.6) * shakes, c = deep * Math.sin(turn + 2 * Math.PI * pace * t) + 3 * Math.sin(turn * 2 + 2 * Math.PI * drift * t);
                    step = f * off * Math.pow(2, c / 1200) * WAVE / RATE;
                }
                phase += step;
                while (phase >= WAVE) {
                    phase -= WAVE;
                }
                double e = t <= 0 ? 0 : t < attack ? 0.5 - 0.5 * Math.cos(Math.PI * t / attack) : 1;
                if (t > seconds) {
                    double u = Math.min(1, (t - seconds) / release);
                    e *= 0.5 + 0.5 * Math.cos(Math.PI * u);
                }
                int k = (int) phase;
                float s = (float) ((wave[k] + (wave[k + 1] - wave[k]) * (phase - k)) * e);
                add(from + i, s * gl, s * gr, h);
            }
        }
    }

    /** Violins, violas and cellos together, muted. @param bright 0 under the breath .. 1 with the whole bow */
    void strings(double at, double seconds, double midi, double level, double pan, double attack, double bright) {
        double f = hertz(midi), roll = 1100 + 2600 * bright;
        float[] w = wave(f, (n, hz) -> Math.pow(n, -1.05) / Math.sqrt(1 + Math.pow(hz / roll, 4)) * (1 + 0.7 * Math.exp(-Math.pow((hz - 480) / 160, 2))));
        section(w, at, seconds, f, level, pan, 0.45, 4, 7, 9, Math.min(attack, seconds * 0.6), 0.9, 0.55);
    }

    /** Short strokes of the low strings, near the bridge. */
    void strokes(double at, double seconds, double midi, double level, double pan) {
        double f = hertz(midi);
        float[] w = wave(f, (n, hz) -> Math.pow(n, -0.85) / Math.sqrt(1 + Math.pow(hz / 1900, 4)));
        section(w, at, seconds, f, level, pan, 0.35, 3, 8, 0, 0.018, 0.10, 0.35);
        breath(at, 0.006, 0.03, 500, 2600, level * 0.30, pan, 0.3);
    }

    /** One cello by itself. It slides up or down to a note from the one before; {@code before} is that, or nought. */
    void cello(double at, double seconds, double midi, double before, double level, double pan) {
        double f = hertz(midi), from = before > 0 ? hertz(before) : f;
        // The box answers at a few places, and it is that which makes it a cello.
        float[] w = wave(f, (n, hz) -> Math.pow(n, -1.0) * (0.35 + 1.1 * bump(hz, 220, 60) + 0.9 * bump(hz, 410, 90) + 0.55 * bump(hz, 700, 140) + 0.35 * bump(hz, 1500, 420)) / Math.sqrt(1 + Math.pow(hz / 3000, 4)));
        int start = (int) (at * RATE), n = (int) ((seconds + 0.28) * RATE);
        double phase = rng.nextDouble() * WAVE, turn = rng.nextDouble() * 6.28, pace = 5.1 + 0.5 * rng.nextDouble(), attack = Math.min(0.16, seconds * 0.35), step = 0, lp = 0, hiss = 0;
        float gl = (float) Math.cos((pan + 1) * Math.PI / 4), gr = (float) Math.sin((pan + 1) * Math.PI / 4);
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE;
            if ((i & 15) == 0) {
                double slide = Math.min(1, t / 0.085), vib = Math.max(0, Math.min(1, (t - 0.22) / 0.5)) * 17;
                slide = slide * slide * (3 - 2 * slide);
                step = from * Math.pow(f / from, slide) * Math.pow(2, vib * Math.sin(turn + 2 * Math.PI * pace * t) / 1200) * WAVE / RATE;
            }
            phase += step;
            while (phase >= WAVE) {
                phase -= WAVE;
            }
            double swell = 0.80 + 0.20 * Math.sin(Math.PI * Math.min(1, t / Math.max(0.3, seconds)));
            double e = (t < attack ? 0.5 - 0.5 * Math.cos(Math.PI * t / attack) : 1) * swell * (t > seconds ? 0.5 + 0.5 * Math.cos(Math.PI * Math.min(1, (t - seconds) / 0.28)) : 1);
            int k = (int) phase;
            lp += 0.35 * (rng.nextDouble() * 2 - 1 - lp);
            hiss += 0.10 * (lp - hiss);
            float s = (float) (level * e * (wave(w, k, phase) + 0.035 * (lp - hiss)));
            add(start + i, s * gl, s * gr, 0.55f);
        }
    }

    private static double wave(float[] w, int k, double phase) {
        return w[k] + (w[k + 1] - w[k]) * (phase - k);
    }

    private static double bump(double hz, double at, double wide) {
        double d = (hz - at) / wide;
        return 1 / (1 + d * d);
    }

    void choir(double at, double seconds, double midi, double level, double pan, Vowel v) {
        double f = hertz(midi);
        float[] w = wave(f, (n, hz) -> {
            double a = 0.02;
            for (int k = 0; k < v.at.length; k++) {
                a += v.strong[k] * bump(hz, v.at[k], v.wide[k]);
            }
            return a * Math.pow(n, -0.55);
        });
        section(w, at, seconds, f, level, pan, 0.6, 6, 11, 16, Math.min(0.7, seconds * 0.4), 0.8, 0.9);
    }

    // --------------------------------------------------------------------- time

    /** A skin over a deep body. @param f its lowest note; {@code tight} 0 slack and long .. 1 tight and dry */
    void skin(double at, double f, double level, double tight, double pan) {
        // What a round skin does: its modes stand in no scale.
        double[] mode = {1, 1.594, 2.136, 2.296, 2.653, 2.918}, strong = {1, 0.70, 0.52, 0.40, 0.32, 0.24};
        double rings = 0.42 - 0.30 * tight;
        for (int k = 0; k < mode.length; k++) {
            ring(at, f * mode[k] * 1.06, level * strong[k] * 0.5, 0.035, 99, 0.0015, pan, 0.35);
            ring(at, f * mode[k], level * strong[k], rings / (1 + 0.6 * k), 99, 0.002, pan, 0.35);
        }
        breath(at, 0.001, 0.012 + 0.02 * (1 - tight), 200, 2400 + 1600 * tight, level * (0.5 + 0.5 * tight), pan, 0.4);
    }

    void stick(double at, double level, double pan) {
        ring(at, 1180 + 60 * rng.nextDouble(), level * 0.5, 0.018, 99, 0.0007, pan, 0.5);
        ring(at, 2630, level * 0.3, 0.010, 99, 0.0007, pan, 0.5);
        breath(at, 0.0007, 0.005, 800, 6000, level * 0.6, pan, 0.5);
    }

    void shaker(double at, double level, double pan) {
        breath(at, 0.018, 0.022, 3200, 9500, level, pan, 0.3);
    }

    /** A sheet of iron struck with a soft beater, or a far off bell. */
    void iron(double at, double f, double level, double pan) {
        double[] mode = {0.5, 1, 1.19, 1.51, 2.0, 2.52, 2.74, 3.76, 4.15}, strong = {0.5, 0.8, 0.6, 0.35, 0.8, 0.3, 0.25, 0.18, 0.12};
        for (int k = 0; k < mode.length; k++) {
            ring(at, f * mode[k], level * strong[k], 2.6 / (1 + 0.5 * k), 99, 0.003, pan, 0.9);
        }
    }

    // --------------------------------------------------------------------- hall

    private static final int[] LINES = {1123, 1361, 1657, 1873, 2203, 2539, 2857, 3253};

    /**
     * The room: eight paths round it, each fed back into all the others, and
     * losing its treble a little every time.
     *
     * @param lasts seconds until what is played has died away in it
     */
    void hall(double lasts, double wet) {
        int k = LINES.length, late = (int) (0.022 * RATE);
        float[][] line = new float[k][];
        int[] at = new int[k];
        double[] keep = new double[k], dull = new double[k], out = new double[k];
        for (int i = 0; i < k; i++) {
            line[i] = new float[LINES[i]];
            keep[i] = Math.pow(10, -3.0 * LINES[i] / (lasts * RATE));
        }
        float w = (float) wet;
        for (int s = 0; s < left.length; s++) {
            double sum = 0;
            for (int i = 0; i < k; i++) {
                dull[i] += 0.78 * (line[i][at[i]] - dull[i]);
                out[i] = dull[i] * keep[i];
                sum += out[i];
            }
            sum *= 2.0 / k;
            float inL = s >= late ? hallLeft[s - late] : 0f, inR = s >= late ? hallRight[s - late] : 0f;
            for (int i = 0; i < k; i++) {
                // Turned over in a mirror that keeps all the strength there was.
                line[i][at[i]] = (float) (out[i] - sum + ((i & 1) == 0 ? inL : inR) * 0.35);
                at[i] = at[i] + 1 == line[i].length ? 0 : at[i] + 1;
            }
            left[s] += w * (float) (out[0] - out[2] + out[4] - out[6] + 0.3 * (out[1] - out[5]));
            right[s] += w * (float) (out[1] - out[3] + out[5] - out[7] + 0.3 * (out[2] - out[4]));
        }
    }

    // ------------------------------------------------------------------- mixing

    /**
     * What is left when all have played: as loud as asked, with no peak too high.
     *
     * @param length of a loop in seconds: what rings past it is laid over its beginning. Nought for a piece played once.
     * @param loud   the strength it has on the average
     */
    float[][] mixed(double length, double loud) {
        float[][] out = {left, right};
        if (length > 0) {
            int n = (int) (length * RATE);
            for (int c = 0; c < 2; c++) {
                float[] loop = java.util.Arrays.copyOf(out[c], n);
                for (int i = n; i < out[c].length; i++) {
                    loop[i - n] += out[c][i];
                }
                out[c] = loop;
            }
        }
        double sum = 0;
        for (float[] c : out) {
            for (float v : c) {
                sum += v * v;
            }
        }
        double gain = loud / Math.sqrt(Math.max(1e-12, sum / (2.0 * out[0].length)));
        for (float[] c : out) {
            for (int i = 0; i < c.length; i++) {
                double v = c[i] * gain, a = Math.abs(v);
                // Left alone up to a half, and bent over above it.
                c[i] = (float) (a <= 0.5 ? v : Math.signum(v) * (0.5 + 0.45 * Math.tanh((a - 0.5) / 0.45)));
            }
        }
        return out;
    }
}
