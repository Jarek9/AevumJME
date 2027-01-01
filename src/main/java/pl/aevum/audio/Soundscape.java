package pl.aevum.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Proceduralny krajobraz dźwiękowy. Nic nie wczytuje z plików - wszystko jest
 * syntezowane w czasie rzeczywistym i zapisywane do linii audio na osobnym
 * wątku.
 *
 * Warstwy: - wiatr : filtrowany dolnoprzepustowo szum z wolną modulacją
 * (porywy), - las : cichy, wyżej filtrowany szum (szelest liści), - ptaki :
 * krótkie świergoty z przemiataniem częstotliwości i tryl (TYLKO DZIEŃ), -
 * cykady : nocny chór pulsujących wysokich tonów (TYLKO NOC), - zwierzęta:
 * rzadkie, niskie zawołania z harmonicznymi i vibrato, - pszczoły : losowo
 * występujące, mocne brzęczenie z modulacją skrzydeł (dzień).
 */
public final class Soundscape {

    private static final float SR = 44100f;
    private static final int BLOCK = 2048;
    private static final int MAX_VOICES = 8;

    private static final double BEE_GAIN = 0.05;   // Podniesiono głośność, by "bzz" było wyraźniejsze
    private static final double CICADA_GAIN = 0.030; // glosnosc pojedynczej cykady

    private final Random rng = new Random();
    private final List<Voice> voices = new ArrayList<>();
    private final ConcurrentLinkedQueue<Voice> pending = new ConcurrentLinkedQueue<>(); // stingery z watku gry

    private volatile boolean running;
    private volatile double masterVol = 0.20;
    private volatile boolean muted;
    private volatile boolean night;   // ustawiane z zewnatrz (SimulationAppState)
    private volatile boolean rain;    // deszcz (szum)
    private volatile boolean wolvesAlive = true;   // sa wilki na mapie? (glosy tylko gdy tak)
    private volatile boolean sheepAlive = true;    // sa owce/stada na mapie?
    private volatile boolean storm;   // zamiec (silniejszy wicher)
    private double rainEnv, stormEnv; // plynne obwiednie pogodowe
    private volatile boolean titleMode;      // ekran tytulowy: ambient out, muzyka in
    private double titleEnv;                 // crossfade ambient <-> muzyka
    private final Random musRng = new Random();          // inna melodia co uruchomienie
    private static final double[] MEL = {440.0, 523.25, 587.33, 659.25, 783.99}; // pentatonika a-moll
    private static final double[] BASS = {110.0, 87.31, 98.0, 82.41};            // Am F G E
    private int melIdx = 2, chordIdx = 0, musBeat;
    private double musTimer = 0.5, bassPhase;
    private double rp;                // filtr szumu deszczu

    private Thread thread;
    private SourceDataLine line;

    // stan warstw ciągłych
    private double lp1, lp2;     // filtry wiatru
    private double windPhase;    // LFO porywów wiatru
    private double rustleGust = 0.3;

    // stan pszczół
    private double beePhase;     // faza brzęku pszczół
    private boolean beeActive = false;
    private double beeStateTimer = 0.0;
    private double beeEnv = 0.0;
    private double beeCurrentFreq = 220.0;

    // stan cykad (nocny chor)
    private double cicadaEnv = 0.0;                 // plynne wejscie/zejscie calego choru
    private final Cicada[] cicadas = new Cicada[3]; // trzy osobniki = naturalna faktura

    private long sampleCounter;

    public Soundscape() {
        for (int i = 0; i < cicadas.length; i++) {
            cicadas[i] = new Cicada();
        }
    }

    private volatile float warmth = 1f;   // 0 = srodek zimy, 1 = pelnia lata (steruje fauna audio)

    public void setWarmth(float w) {
        this.warmth = w;
    }

    /**
     * Informacja o porze doby - ptaki/pszczoly graja dniem, cykady noca.
     */
    public void setNight(boolean night) {
        this.night = night;
    }

    /**
     * Ekran tytulowy: wycisza ambient swiata i gra proceduralna melodie.
     */
    public void setTitleMode(boolean title) {
        this.titleMode = title;
    }

    /**
     * Obecnosc fauny na mapie: wycisza wycie/beczenie, gdy gatunek wyginal.
     */
    public void setFauna(boolean wolves, boolean sheep) {
        this.wolvesAlive = wolves;
        this.sheepAlive = sheep;
    }

    /**
     * Pogoda: deszcz = szum, zamiec = wzmocniony wicher.
     */
    public void setWeather(boolean rain, boolean blizzard) {
        this.rain = rain;
        this.storm = blizzard;
    }

    public void start() {
        if (running) {
            return;
        }
        try {
            AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
            line = AudioSystem.getSourceDataLine(fmt);
            line.open(fmt, BLOCK * 4);
            line.start();
        } catch (Exception e) {
            System.err.println("Błąd audio: " + e.getMessage());
            return;
        }
        running = true;
        thread = new Thread(this::run, "aevum-soundscape");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) {
            try {
                thread.join(300);
            } catch (InterruptedException ignored) {
            }
        }
        if (line != null) {
            line.stop();
            line.close();
        }
    }

    /**
     * Glosnosc glowna: 0.20 = domyslna; clamp chroni przed przesterowaniem.
     */
    public void setVolume(double v) {
        masterVol = Math.max(0.0, Math.min(0.6, v));
    }

    public void setMuted(boolean m) {
        this.muted = m;
    }

    public boolean isMuted() {
        return muted;
    }

    private void run() {
        byte[] buf = new byte[BLOCK * 2];
        while (running) {
            for (Voice pv; (pv = pending.poll()) != null;) {
                voices.add(pv);   // dzwieki zdarzen dograne bezpiecznie na watku audio
            }
            // --- spawn zdarzen: RAZ NA BLOK (~46 ms) zamiast co probke; prawdopodobienstwa x BLOCK
            //     (statystycznie ta sama czestosc zdarzen, 2048x mniej losowan) ---
            if (voices.size() < MAX_VOICES && !titleMode) {
                if (!night && warmth > 0.35f && rng.nextDouble() < BLOCK * (0.4 + 0.6 * warmth) / (0.8 * SR)) {
                    voices.add(makeBird());
                }
                if (!night && warmth <= 0.35f && rng.nextDouble() < BLOCK / (9.0 * SR)) {
                    voices.add(makeCrow(0));
                }
                if (!night && warmth > 0.35f && rng.nextDouble() < BLOCK / (25.0 * SR)) {
                    double base = 640 + rng.nextDouble() * 60;
                    voices.add(new Voice(Voice.Kind.CUCKOO, 0.28 * SR, base, base, 0.10, 0));
                    voices.add(new Voice(Voice.Kind.CUCKOO, 0.34 * SR, base * 0.84, base * 0.84, 0.10, (int) (0.38 * SR)));
                }
                if (!night && warmth > 0.30f && rng.nextDouble() < BLOCK / (18.0 * SR)) {
                    voices.add(new Voice(Voice.Kind.KNOCK, (0.6 + rng.nextDouble() * 0.5) * SR,
                            13 + rng.nextDouble() * 5, 0, 0.13, 0));
                }
                if (sheepAlive && rng.nextDouble() < BLOCK / (7.0 * SR)) {
                    voices.add(makeSheep());
                }
                if (wolvesAlive && rng.nextDouble() < BLOCK / ((night ? 4.0 : 11.0) * SR)) {
                    voices.add(makeWolf());
                }
                if (night && rng.nextDouble() < BLOCK / (14.0 * SR)) {
                    double f = 300 + rng.nextDouble() * 40;
                    voices.add(new Voice(Voice.Kind.OWL, 0.32 * SR, f, f, 0.09, 0));
                    voices.add(new Voice(Voice.Kind.OWL, 0.55 * SR, f * 0.94, f * 0.94, 0.11, (int) (0.42 * SR)));
                }
            }
            for (int i = 0; i < BLOCK; i++) {
                double t = sampleCounter / (double) SR;

                // --- wiatr ---
                double n = rng.nextDouble() * 2 - 1;
                lp1 += (n - lp1) * 0.015;
                lp2 += (lp1 - lp2) * 0.015;
                windPhase += 0.06 / SR;
                stormEnv += ((storm ? 1.0 : 0.0) - stormEnv) * 0.00012;
                double windAmp = 0.09 * (0.5 + 0.5 * Math.sin(2 * Math.PI * windPhase)) * (1.0 + 1.4 * stormEnv);
                double wind = (lp2 * 0.7 + lp1 * 0.3) * windAmp;

                // --- szelest lasu ---
                double rustle = (n - lp2) * 0.05 * rustleGust;

                // --- deszcz: szeroki, syczacy szum z wolna pulsacja ulewy ---
                rainEnv += ((rain ? 1.0 : 0.0) - rainEnv) * 0.00012;
                double rainS = 0;
                if (rainEnv > 0.002) {
                    rp += (n - rp) * 0.25;                       // przepuszcza srednie/wysokie
                    double downpour = 0.75 + 0.25 * Math.sin(2 * Math.PI * 0.07 * t);
                    rainS = (n - rp) * 0.16 * downpour * rainEnv;
                }

                // --- brzęczenie pszczół ---
                // 1. Zarządzanie stanem
                beeStateTimer -= 1.0 / SR;
                if (beeStateTimer <= 0) {
                    if (night || warmth <= 0.30f) {
                        // Blokada absolutna - zimą i nocą pszczoły są twardo uśpione
                        beeActive = false;
                        beeStateTimer = 2.0; // Sprawdź warunki pogodowe za 2 sekundy
                    } else {
                        // Normalny cykl letni/dzienny
                        beeActive = !beeActive;
                        if (beeActive) {
                        // Krótkie bzyknięcia pojedynczych owadów
                        beeStateTimer = 0.2 + rng.nextDouble() * 0.4;
                        // Wyższy, lżejszy ton (350-600 Hz), aby uniknąć niskiego buczenia
                        beeCurrentFreq = 350.0 + rng.nextDouble() * 250.0;
                    } else {
                        // Znacznie dłuższe przerwy, by brzęczenie nie było ciągłe i męczące
                        beeStateTimer = 3.0 + rng.nextDouble() * 8.0;
                    }
                    }
                }

                // 2. Płynna obwiednia (atak i wygaszanie - brak trzasków przy włączaniu/wyłączaniu)
                double targetEnv = beeActive ? 1.0 : 0.0;
                beeEnv += (targetEnv - beeEnv) * (beeActive ? 0.05 : 0.01);

                // 3. Modulacja i faza tonu bazowego
                double pitchMod = 1.0 + 0.02 * Math.sin(2 * Math.PI * 3.0 * t) + (rng.nextDouble() - 0.5) * 0.01;
                beePhase += 2 * Math.PI * (beeCurrentFreq * pitchMod) / SR;
                if (beePhase > 2 * Math.PI) {
                    beePhase -= 2 * Math.PI;
                }

                // 4. Tekstura "bzzz" (mocniejsze, owadzie brzmienie)
                // AM (Amplitude Modulation) imitująca szybkie uderzenia skrzydeł (~130 Hz)
                double wingMod = 0.5 + 0.5 * Math.sin(2 * Math.PI * 130.0 * t);

                // Dodajemy niższe harmoniczne, by brzmiało jak "bzz", a nie cienki pik
                double beeTone = Math.sin(beePhase)
                        + 0.6 * Math.sin(2 * beePhase)
                        + 0.3 * Math.sin(3 * beePhase);

                // Szum tła dla realizomu lotu
                double beeNoise = (rng.nextDouble() * 2 - 1) * 0.4;

                // Zmiana głośności imitująca krążenie wokół ucha
                double distanceVol = 0.7 + 0.3 * Math.sin(2 * Math.PI * 8.0 * t);

                // Składamy całość
                double bee = (beeTone * 0.6 + beeNoise * 0.4) * wingMod * distanceVol * beeEnv * BEE_GAIN;

                // --- cykady (nocny chor; plynny fade o zmierzchu i swicie) ---
                cicadaEnv += ((night ? 1.0 : 0.0) - cicadaEnv) * 0.00012;   // ~0.2 s naroście/opadaniu
                double cicada = 0;
                if (cicadaEnv > 0.001) {
                    for (Cicada c : cicadas) {
                        cicada += c.next(t);
                    }
                    cicada *= cicadaEnv;
                }

                // --- MUZYKA TYTULOWA: crossfade + bas + wysiew nut ---
                titleEnv += ((titleMode ? 1.0 : 0.0) - titleEnv) * 0.00012;
                double bass = 0;
                if (titleEnv > 0.002) {
                    bassPhase += 2 * Math.PI * BASS[chordIdx] / SR;
                    double trem = 0.9 + 0.1 * Math.sin(2 * Math.PI * 0.7 * t);
                    bass = (Math.sin(bassPhase) + 0.35 * Math.sin(2 * bassPhase)) * 0.055 * trem * titleEnv;
                    musTimer -= 1.0 / SR;
                    if (musTimer <= 0) {
                        musTimer = 0.32;                 // osemki ~94 BPM
                        titleNote();
                    }
                }

                // --- głosy ---
                double v = 0;
                for (int j = voices.size() - 1; j >= 0; j--) {
                    Voice voice = voices.get(j);
                    v += voice.next();
                    if (voice.done()) {
                        voices.remove(j);
                    }
                }

                // Dodano 'bee' i 'cicada' do końcowego miksu
                double ambient = wind + rustle + rainS + bee + cicada;
                double s = ambient * (1.0 - titleEnv) + bass + v;
                s = Math.tanh(s * 1.3) * (muted ? 0.0 : masterVol);

                short val = (short) Math.max(-32767, Math.min(32767, s * 32767));
                buf[i * 2] = (byte) (val & 0xff);
                buf[i * 2 + 1] = (byte) ((val >> 8) & 0xff);
                sampleCounter++;
            }

            // powolna zmiana siły szelestu (porywy)
            rustleGust += (rng.nextDouble() - 0.5) * 0.08;
            rustleGust = Math.max(0.05, Math.min(1.0, rustleGust));

            line.write(buf, 0, buf.length); // blokuje -> samo synchronizuje do czasu rzeczywistego
        }
    }

    /**
     * Pojedyncza cykada: wysoki ton (3.8-4.7 kHz) ciety miekkim pulsem (~16-26
     * Hz), cwierka seriami z przerwami - trzy takie osobniki daja naturalny
     * nocny chor.
     */
    private final class Cicada {

        private double freq = 3800 + rng.nextDouble() * 900;
        private double pulseRate = 16 + rng.nextDouble() * 10;
        private boolean chirping;
        private double timer = rng.nextDouble() * 2.0;   // rozne fazy startu osobnikow
        private double env;
        private double phase;
        private double pulsePhase = rng.nextDouble();

        double next(double t) {
            timer -= 1.0 / SR;
            if (timer <= 0) {
                chirping = !chirping;
                if (chirping) {
                    timer = 0.6 + rng.nextDouble() * 1.6;            // seria cwierkania
                    freq = 3800 + rng.nextDouble() * 900;            // kazda seria odrobine inna
                    pulseRate = 16 + rng.nextDouble() * 10;
                } else {
                    timer = 0.4 + rng.nextDouble() * 2.4;            // pauza
                }
            }
            env += ((chirping ? 1.0 : 0.0) - env) * 0.002;           // miekki atak/wybrzmienie serii
            if (env < 0.001) {
                return 0;
            }
            pulsePhase += pulseRate / SR;
            double pulse = Math.max(0, Math.sin(2 * Math.PI * pulsePhase));
            pulse *= pulse;                                          // zaokraglone pulsy zamiast pily
            double f = freq * (1 + 0.004 * Math.sin(2 * Math.PI * 2.3 * t));  // lekki dryf tonu
            phase += 2 * Math.PI * f / SR;
            return Math.sin(phase) * pulse * env * CICADA_GAIN;
        }
    }

    private Voice makeBird() {
        double dur = (0.06 + rng.nextDouble() * 0.18) * SR;
        double f0 = 2000 + rng.nextDouble() * 2500;
        double f1 = f0 * (rng.nextDouble() < 0.5 ? 0.5 + rng.nextDouble() * 0.3
                : 1.2 + rng.nextDouble() * 0.6);
        double gain = 0.10 + rng.nextDouble() * 0.10;
        double trill = rng.nextDouble() < 0.4 ? 18 + rng.nextDouble() * 15 : 0;
        Voice v = new Voice(Voice.Kind.BIRD, dur, f0, f1, gain);
        v.trillRate = trill;
        return v;
    }

    /**
     * Wrona/kruk: niskie, szorstkie, opadajace "kra" - zimowy glos zamiast
     * spiewu.
     */
    private Voice makeCrow(int delay) {
        double dur = (0.55 + rng.nextDouble() * 0.25) * SR;   // przeciagle zawolanie 0.55-0.8 s
        double f0 = 160 + rng.nextDouble() * 80;
        return new Voice(Voice.Kind.CROW, dur, f0, f0, 0.10 + rng.nextDouble() * 0.05, delay);
    }

    private Voice makeSheep() {
        // Czas trwania ściśle ustawiony na 0.2 sekundy
        double dur = 0.2 * SR;
        // Obniżona częstotliwość do 125 Hz (głębokie, owcze beczenie)
        double f0 = 125.0; 
        double gain = 0.04;

        return new Voice(Voice.Kind.SHEEP, dur, f0, f0, gain);
    }

    private Voice makeWolf() {
        // krótsze, „uuuu" zamiast długiego warczenia
        double dur = (0.25 + rng.nextDouble() * 0.25) * SR;

        // start niżej, koniec wyżej (efekt wycia)
        double f0 = 180 + rng.nextDouble() * 60;   // 180–240 Hz
        double f1 = 420 + rng.nextDouble() * 180;  // 420–600 Hz

        double gain = 0.18 + rng.nextDouble() * 0.05;

        return new Voice(Voice.Kind.WOLF, dur, f0, f1, gain);
    }

    /**
     * Jedna nuta melodii tytulowej: losowy spacer po pentatonice, pauzy, czasem
     * kwinta.
     */
    private void titleNote() {
        musBeat++;
        if (musBeat % 8 == 0) {
            chordIdx = (chordIdx + 1) % BASS.length;     // progresja Am -> F -> G -> E
        }
        if (musRng.nextDouble() < 0.22) {
            return;                                      // pauza - oddech frazy
        }
        int step = musRng.nextDouble() < 0.12 ? (musRng.nextBoolean() ? 2 : -2)
                : musRng.nextInt(3) - 1;                 // spacer +-1, rzadki skok +-2
        melIdx = Math.max(0, Math.min(MEL.length - 1, melIdx + step));
        double f = MEL[melIdx] * (musRng.nextDouble() < 0.25 ? 0.5 : 1.0);   // czasem oktawa nizej
        voices.add(new Voice(Voice.Kind.CHIME, 1.0 * SR, f, f, 0.085, 0));
        if (musRng.nextDouble() < 0.30) {
            voices.add(new Voice(Voice.Kind.CHIME, 0.9 * SR, f * 1.5, f * 1.5, 0.05, 0)); // kwinta
        }
    }

    /**
     * Dzwiek zdarzenia z kroniki (wolane z watku gry - trafia do kolejki).
     */
    public void stinger(String type) {
        switch (type) {
            case "war" ->
                pending.add(new Voice(Voice.Kind.HORN, 1.1 * SR, 110, 98, 0.17, 0));
            case "raid" -> {
                pending.add(new Voice(Voice.Kind.HORN, 0.35 * SR, 95, 80, 0.14, 0));
                pending.add(new Voice(Voice.Kind.HORN, 0.35 * SR, 95, 80, 0.14, (int) (0.20 * SR)));
            }
            case "migrate" ->
                pending.add(new Voice(Voice.Kind.HORN, 0.9 * SR, 150, 150, 0.14, 0));
            case "season0" ->
                pending.add(new Voice(Voice.Kind.CHIME, 2.0 * SR, 659, 659, 0.09, 0));  // wiosna - jasny
            case "season1" ->
                pending.add(new Voice(Voice.Kind.CHIME, 2.0 * SR, 784, 784, 0.09, 0));  // lato - najwyzszy
            case "season2" ->
                pending.add(new Voice(Voice.Kind.CHIME, 2.2 * SR, 523, 523, 0.10, 0));  // jesien - cieplejszy
            case "season3" ->
                pending.add(new Voice(Voice.Kind.BELL, 2.6 * SR, 392, 392, 0.11, 0));   // zima - niski dzwon
            case "repel" -> {
                pending.add(new Voice(Voice.Kind.HORN, 1.2 * SR, 180, 240, 0.13, 0));               // triumfalny rog wznoszacy
                pending.add(new Voice(Voice.Kind.BELL, 1.4 * SR, 784, 784, 0.09, (int) (0.30 * SR)));
            }
            case "banditpulse" -> {
                // BICIE SERCA: dwa gluche uderzenia "ba-DUM" (drugie mocniejsze, tuz po pierwszym)
                pending.add(new Voice(Voice.Kind.KNOCK, 0.10 * SR, 10, 0, 0.07, 0));
                pending.add(new Voice(Voice.Kind.KNOCK, 0.12 * SR, 10, 0, 0.11, (int) (0.16 * SR)));
                // TRYTON GROZY: dwa niskie tony w "diabelskim" interwale, lekko opadajace (cien sunacy blizej)
                pending.add(new Voice(Voice.Kind.HORN, 0.9 * SR, 55, 51, 0.035, (int) (0.04 * SR)));
                pending.add(new Voice(Voice.Kind.HORN, 0.9 * SR, 78, 73, 0.028, (int) (0.07 * SR)));
                // oddech basu pod spodem: oktawa nizej, ledwo slyszalna - czuc, nie slychac
                pending.add(new Voice(Voice.Kind.HORN, 1.1 * SR, 27.5, 27.5, 0.030, 0));
            }
            case "bandit" -> {
                // ROG NAPASCI w dwoch oktawach: glowny opada ciezko, dolny podklada fundament
                pending.add(new Voice(Voice.Kind.HORN, 1.5 * SR, 92, 58, 0.12, 0));
                pending.add(new Voice(Voice.Kind.HORN, 1.3 * SR, 46, 29, 0.09, (int) (0.03 * SR)));
                // drugie, blizsze zawolanie rogu - odpowiedz z drugiej strony obozu
                pending.add(new Voice(Voice.Kind.HORN, 0.9 * SR, 98, 66, 0.08, (int) (0.55 * SR)));
                // NAWALA WERBLI: 7 uderzen o malejacych odstepach (przyspieszajacy atak) i rosnacej sile
                double at = 0.10;
                for (int k = 0; k < 7; k++) {
                    pending.add(new Voice(Voice.Kind.POP, 0.16 * SR, 0, 0,
                            0.05 + k * 0.012, (int) (at * SR)));
                    at += 0.20 - k * 0.022;                    // odstepy: 0.20 -> 0.07 s
                }
                // akcent koncowy: gluchy werbel + CIEMNY DZWON (zloweszcze bicie na trwoge)
                pending.add(new Voice(Voice.Kind.KNOCK, 0.16 * SR, 10, 0, 0.13, (int) (at * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 2.2 * SR, 155, 150, 0.07, (int) ((at + 0.05) * SR)));
            }
            case "coldsnap" -> {
                pending.add(new Voice(Voice.Kind.HORN, 1.8 * SR, 70, 48, 0.11, 0));                 // niski pomruk mrozu
                pending.add(new Voice(Voice.Kind.CHIME, 1.0 * SR, 1319, 1319, 0.05, (int) (0.10 * SR)));  // lodowaty blysk
            }
            case "fortify" -> {
                pending.add(new Voice(Voice.Kind.KNOCK, 0.5 * SR, 14, 0, 0.14, 0));                 // stuk budowy walu
                pending.add(new Voice(Voice.Kind.HORN, 1.4 * SR, 130, 175, 0.11, (int) (0.15 * SR)));  // dumny rog wznoszacy
            }
            case "caravan" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 1.2 * SR, 587, 587, 0.08, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 1.2 * SR, 784, 784, 0.08, (int) (0.18 * SR)));
            }
            case "sage" -> {
                pending.add(new Voice(Voice.Kind.BELL, 2.2 * SR, 392, 392, 0.10, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 1.6 * SR, 494, 494, 0.08, (int) (0.20 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 1.8 * SR, 587, 587, 0.08, (int) (0.40 * SR)));
            }
            case "festival" -> {
                pending.add(new Voice(Voice.Kind.BELL, 1.4 * SR, 523, 523, 0.09, 0));
                pending.add(new Voice(Voice.Kind.BELL, 1.4 * SR, 523, 523, 0.09, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.9 * SR, 659, 659, 0.08, (int) (0.15 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 0.9 * SR, 784, 784, 0.08, (int) (0.30 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 1.6 * SR, 1047, 1047, 0.08, (int) (0.45 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 0.8 * SR, 880, 880, 0.07, (int) (0.60 * SR)));
            }
            case "bloom" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 1.6 * SR, 587, 587, 0.08, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 1.6 * SR, 698, 698, 0.08, (int) (0.12 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 1.7 * SR, 880, 880, 0.08, (int) (0.24 * SR)));
            }
            case "bless" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 1.4 * SR, 523, 523, 0.10, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 1.4 * SR, 659, 659, 0.10, (int) (0.10 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 1.5 * SR, 784, 784, 0.10, (int) (0.20 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 1.6 * SR, 1047, 1047, 0.09, (int) (0.30 * SR)));
            }
            case "quake" -> {
                pending.add(new Voice(Voice.Kind.HORN, 2.2 * SR, 42, 30, 0.17, 0));
                pending.add(new Voice(Voice.Kind.HORN, 2.0 * SR, 55, 38, 0.12, (int) (0.15 * SR)));
                for (int k = 0; k < 7; k++) {
                    pending.add(new Voice(Voice.Kind.POP, 0.3 * SR, 0, 0, 0.06, (int) (k * 0.22 * SR)));
                }
            }
            case "bolt" -> {
                pending.add(new Voice(Voice.Kind.POP, 0.18 * SR, 0, 0, 0.16, 0));                  // trzask
                pending.add(new Voice(Voice.Kind.HORN, 1.6 * SR, 60, 32, 0.14, (int) (0.05 * SR))); // grzmot
                pending.add(new Voice(Voice.Kind.POP, 0.4 * SR, 0, 0, 0.08, (int) (0.25 * SR)));    // echo
            }
            case "fire" -> {
                for (int k = 0; k < 5; k++) {
                    pending.add(new Voice(Voice.Kind.POP, 0.25 * SR, 0, 0, 0.09, (int) (k * 0.13 * SR)));
                }
                pending.add(new Voice(Voice.Kind.HORN, 1.3 * SR, 70, 55, 0.10, 0));
            }
            case "plague" -> {
                pending.add(new Voice(Voice.Kind.HORN, 1.2 * SR, 104, 82, 0.15, 0));
                pending.add(new Voice(Voice.Kind.HORN, 1.2 * SR, 78, 62, 0.12, (int) (0.5 * SR)));
            }
            case "extinct" ->
                pending.add(new Voice(Voice.Kind.HORN, 1.7 * SR, 90, 62, 0.15, 0));
            case "defeat" -> {
                pending.add(new Voice(Voice.Kind.HORN, 1.6 * SR, 120, 70, 0.16, 0));
                pending.add(new Voice(Voice.Kind.HORN, 1.9 * SR, 85, 52, 0.13, (int) (0.7 * SR)));
            }
            case "ally" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 0.5 * SR, 660, 660, 0.12, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.5 * SR, 880, 880, 0.12, (int) (0.16 * SR)));
            }
            case "peace" ->
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 550, 550, 0.10, 0));
            case "colony" ->
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 440, 440, 0.11, 0));
            case "trade" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 0.30 * SR, 880, 880, 0.09, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.30 * SR, 1175, 1175, 0.09, (int) (0.09 * SR)));
            }
            case "monument" ->
                pending.add(new Voice(Voice.Kind.BELL, 1.5 * SR, 520, 520, 0.15, 0));
            case "fireworks" -> {
                double[] at = {0.5, 1.1, 1.7, 2.4, 3.2, 4.1, 5.2};
                for (double d : at) {
                    pending.add(new Voice(Voice.Kind.POP, 0.30 * SR, 0, 0, 0.13, (int) (d * SR)));
                }
            }
            case "victory" -> {
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 523, 523, 0.13, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 659, 659, 0.13, (int) (0.18 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 0.9 * SR, 784, 784, 0.14, (int) (0.36 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 1.6 * SR, 520, 520, 0.12, (int) (0.55 * SR)));
            }
            case "achievement" -> {
                // wznoszaca fanfara: trzy szybkie tony + blysk oktawy
                pending.add(new Voice(Voice.Kind.CHIME, 0.5 * SR, 659, 659, 0.11, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.5 * SR, 784, 784, 0.11, (int) (0.12 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 0.8 * SR, 988, 988, 0.12, (int) (0.24 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 1.0 * SR, 1319, 1319, 0.08, (int) (0.40 * SR)));
            }
            case "scenario_unlock" -> {
                // odblokowanie scenariusza: fanfara + uroczysty dzwon (nowa zawartosc!)
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 523, 523, 0.12, 0));
                pending.add(new Voice(Voice.Kind.CHIME, 0.6 * SR, 659, 659, 0.12, (int) (0.14 * SR)));
                pending.add(new Voice(Voice.Kind.CHIME, 0.9 * SR, 880, 880, 0.13, (int) (0.28 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 2.0 * SR, 659, 659, 0.11, (int) (0.50 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 2.4 * SR, 440, 440, 0.09, (int) (0.65 * SR)));
            }
            case "quarantine" -> {
                // zatrzasniete wrota + ponury dzwon na trwoge (osada zamknieta)
                pending.add(new Voice(Voice.Kind.KNOCK, 0.30 * SR, 6, 0, 0.15, 0));
                pending.add(new Voice(Voice.Kind.BELL, 2.4 * SR, 220, 220, 0.10, (int) (0.25 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 2.6 * SR, 165, 165, 0.08, (int) (0.85 * SR)));
            }
            case "wolfraid" -> {
                pending.add(new Voice(Voice.Kind.WOLF, 0.5 * SR, 160, 520, 0.16, 0));
                pending.add(new Voice(Voice.Kind.SHEEP, 0.18 * SR, 310, 310, 0.07, (int) (0.35 * SR)));
                pending.add(new Voice(Voice.Kind.KNOCK, 0.12 * SR, 9, 0, 0.08, (int) (0.50 * SR)));
            }
            case "clash" -> {
                // SZCZEK BRONI: ostre uderzenie metalu + nieharmoniczny pobrzek
                pending.add(new Voice(Voice.Kind.POP, 0.06 * SR, 0, 0, 0.10, 0));
                pending.add(new Voice(Voice.Kind.BELL, 0.30 * SR, 2100 + rng.nextInt(700),
                        1800, 0.055, (int) (0.01 * SR)));
                pending.add(new Voice(Voice.Kind.BELL, 0.22 * SR, 3400 + rng.nextInt(500),
                        3100, 0.035, (int) (0.02 * SR)));
            }
            case "death" -> {
                // KRZYK KONAJACEGO: opadajacy, szorstki glos gasnacy w ciszy
                double f = 300 + rng.nextDouble() * 120;
                pending.add(new Voice(Voice.Kind.WOLF, 0.55 * SR, f, f * 0.45, 0.11, 0));
                pending.add(new Voice(Voice.Kind.POP, 0.20 * SR, 0, 0, 0.045, (int) (0.30 * SR)));
            }
            default -> {
            }
        }
    }

    /**
     * Pojedynczy głos: ptak (świergot), owca (beczenie) lub wilk (wycie).
     */
    private final class Voice {

        enum Kind {
            BIRD, SHEEP, WOLF, HORN, CHIME, BELL, POP, CUCKOO, KNOCK, OWL, CROW
        }

        private final Kind kind;
        private final double dur, f0, f1, gain;
        double trillRate;
        private double phase, age;
        private int delay;   // opoznienie startu w probkach (sekwencje: fanfary, akordy)

        Voice(Kind kind, double dur, double f0, double f1, double gain) {
            this(kind, dur, f0, f1, gain, 0);
        }

        Voice(Kind kind, double dur, double f0, double f1, double gain, int delaySamples) {
            this.kind = kind;
            this.dur = dur;
            this.f0 = f0;
            this.f1 = f1;
            this.gain = gain;
            this.delay = delaySamples;
        }

        double next() {
            if (delay > 0) {
                delay--;
                return 0;
            }
            double p = age / dur;
            double tSec = age / SR;
            double s;

            switch (kind) {
                case BIRD -> {
                    // Ptaki pozostawione całkowicie bez zmian
                    double env = Math.pow(Math.sin(Math.PI * p), 0.8);
                    if (trillRate > 0) {
                        env *= 0.5 + 0.5 * Math.sin(2 * Math.PI * trillRate * tSec);
                    }
                    double f = (f0 + (f1 - f0) * p) * (1 + 0.02 * Math.sin(2 * Math.PI * 7 * tSec));
                    phase += 2 * Math.PI * f / SR;
                    s = Math.sin(phase) * env * gain;
                }
                case SHEEP -> {
                    // Płynna obwiednia: szybki atak (początek "b"), podtrzymanie ("eee") i wybrzmienie
                    double env;
                    if (p < 0.08) {
                        env = p / 0.08; // Szybki atak na początku
                    } else if (p > 0.75) {
                        env = (1.0 - p) / 0.25; // Wybrzmienie pod koniec
                    } else {
                        env = 1.0; // Stała głośność w trakcie trwania "beee"
                    }

                    // Delikatny "ślizg" w dół na samym początku dla efektu ataku na "b"
                    double pitchSlide = 1.0 + 0.08 * Math.exp(-tSec * 20.0);
                    double f = f0 * pitchSlide;

                    // Lekkie, naturalne vibrato (zamiast sztywnego tremolo)
                    double vibrato = 1.0 + 0.015 * Math.sin(2 * Math.PI * 5.5 * tSec);
                    phase += 2 * Math.PI * f * vibrato / SR;

                    // Bogatsza, "nosowa" barwa z mocną drugą harmoniczną (jak pysk owcy)
                    double tone = Math.sin(phase)
                            + 0.8 * Math.sin(2 * phase)
                            + 0.4 * Math.sin(3 * phase)
                            + 0.2 * Math.sin(4 * phase);
                    tone *= 0.5; // Normalizacja, by nie przesterować

                    // Minimalny szum tła dla naturalności oddechu
                    double breath = (rng.nextDouble() * 2 - 1) * 0.05 * env;

                    s = (tone + breath) * env * gain;
                }
                case HORN -> {
                    // rog: bogaty, dety ton z krotkim atakiem i wybrzmieniem
                    double env = p < 0.12 ? p / 0.12 : (p > 0.70 ? (1.0 - p) / 0.30 : 1.0);
                    double f = (f0 + (f1 - f0) * p) * (1 + 0.006 * Math.sin(2 * Math.PI * 5.0 * tSec));
                    phase += 2 * Math.PI * f / SR;
                    double tone = Math.sin(phase) + 0.55 * Math.sin(2 * phase)
                            + 0.30 * Math.sin(3 * phase) + 0.18 * Math.sin(4 * phase);
                    s = tone * 0.5 * env * gain;
                }
                case CHIME -> {
                    // dzwoneczek: czysty ton z wykladniczym wybrzmieniem
                    double env = Math.exp(-5.0 * p);
                    phase += 2 * Math.PI * f0 / SR;
                    s = (Math.sin(phase) + 0.4 * Math.sin(2 * phase)) * 0.7 * env * gain;
                }
                case OWL -> {
                    // miekki, zaokraglony ton z lekkim opadaniem (pohukiwanie sowy)
                    double env = Math.pow(Math.sin(Math.PI * p), 0.8);
                    double gliss = f0 * (1.0 - 0.04 * p);   // lekkie opadanie wysokosci
                    phase += 2 * Math.PI * gliss / SR;
                    s = (Math.sin(phase) + 0.15 * Math.sin(3 * phase)) * 0.7 * env * gain;
                }
                case CROW -> {
                    double pitchSlide = 1.0 - (0.28 * p * p);   // powolny poczatek, wyrazne opadniecie w koncowce
                    double f = f0 * pitchSlide;                       // STALY ton per glos (f0 z makeCrow)
                    phase += 2 * Math.PI * f / SR;
                    // TERKOT "R": glebokie falowanie z mostem dzwieku miedzy ziarnami (nie klikniecia)
                    double buzzRate = 42.0 * (1.0 + 0.10 * Math.sin(2 * Math.PI * 7.0 * tSec));
                    double buzz = Math.pow(0.5 + 0.5 * Math.sin(2 * Math.PI * buzzRate * tSec), 2.0);
                    double roughness = 0.25 + 0.75 * buzz;

                    // Ostra, bogata fala (dużo wyższych harmonicznych = brzmienie "kra")
                    double tone = Math.sin(phase) 
                                + 0.9 * Math.sin(2 * phase) 
                                + 0.7 * Math.sin(3 * phase) 
                                + 0.5 * Math.sin(4 * phase)
                                + 0.3 * Math.sin(5 * phase);

                    double breath = (rng.nextDouble() * 2 - 1) * 0.4;

                    double env;
                    if (p < 0.06) {
                        env = p / 0.06;                                  // atak "k"
                    } else if (p < 0.70) {
                        env = 1.0 - 0.15 * (p - 0.06) / 0.64;            // dlugie "rrraaa" (plateau)
                    } else {
                        env = 0.85 * (1.0 - (p - 0.70) / 0.30);          // wybrzmienie
                    }

                    s = Math.tanh((tone * roughness + breath * buzz) * 1.6) * env * gain * 0.9;
                }
                case CUCKOO -> {
                    // miekki, fletowy ton z delikatnym wibrato
                    double env = Math.pow(Math.sin(Math.PI * p), 0.7);
                    double f = f0 * (1 + 0.01 * Math.sin(2 * Math.PI * 5.0 * tSec));
                    phase += 2 * Math.PI * f / SR;
                    s = (Math.sin(phase) + 0.25 * Math.sin(2 * phase)) * 0.8 * env * gain;
                }
                case KNOCK -> {
                    // seria stukniec: kazde = trzask szumu + niski rezonans drewna, szybki zanik
                    double fr = (tSec * f0) % 1.0;
                    double tick = Math.exp(-48.0 * fr);
                    double body = Math.sin(2 * Math.PI * 610 * tSec) * 0.55 + (rng.nextDouble() * 2 - 1) * 0.45;
                    double env = p < 0.85 ? 1.0 : (1.0 - p) / 0.15;
                    s = body * tick * env * gain;
                }
                case POP -> {
                    // huk fajerwerku: trzask szumu + niski tapniecie, szybki zanik
                    double env = Math.exp(-13.0 * p);
                    phase += 2 * Math.PI * 130 / SR;
                    s = ((rng.nextDouble() * 2 - 1) * 0.7 + Math.sin(phase) * 0.5) * env * gain;
                }
                case BELL -> {
                    // dzwon: nieharmoniczne skladowe (metaliczny pogłos)
                    double env = Math.exp(-3.2 * p);
                    phase += 2 * Math.PI * f0 / SR;
                    double tone = Math.sin(phase) + 0.55 * Math.sin(2.76 * phase) + 0.35 * Math.sin(5.40 * phase);
                    s = tone * 0.55 * env * gain;
                }
                default -> {
                    // WOLF - krótkie "uuuu" (howl), nie warczenie
                    // płynna obwiednia (atak + wybrzmienie)
                    double env = Math.pow(Math.sin(Math.PI * p), 1.2);

                    // płynne przejście częstotliwości (howl w górę)
                    double f = f0 + (f1 - f0) * p;

                    phase += 2 * Math.PI * f / SR;

                    // czysty ton + minimalna "naturalna chropowatość"
                    double tone = Math.sin(phase)
                            + 0.15 * Math.sin(2 * phase);

                    s = tone * env * gain;
                }
            }

            age++;
            return s;
        }

        boolean done() {
            return age >= dur;
        }

    }
}
