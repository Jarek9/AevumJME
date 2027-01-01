package pl.aevum.render;

import com.jme3.math.ColorRGBA;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proceduralne sylwetki 2D jako lekkie dane wierzcholkow (Shape) do scalania.
 * Wykorzystuje Wektoryzacje Metaballi do uzyskania organicznych kształtów
 * (drzewa, skały) bez używania zewnętrznych bibliotek czy plików graficznych.
 */
public final class SpriteFactory {

    private static final int ELLIPSE_SEG = 32; // Zwiększono dla idealnie gładkich okręgów
    private static final double LAYER_Z = 0.02;

    public static final class Shape {

        public final float[] xyz;
        public final float[] rgba;
        public final int[] idx;
        public final int vcount;

        Shape(float[] xyz, float[] rgba, int[] idx, int vcount) {
            this.xyz = xyz;
            this.rgba = rgba;
            this.idx = idx;
            this.vcount = vcount;
        }
    }

    private final Map<String, Shape> cache = new ConcurrentHashMap<>();

    public Shape bee(int frame) {
        return bee(frame, 0);
    }

    /**
     * dir8: kierunek lotu skwantowany do 8 rumbow (0 = +X, dalej co 45 stopni
     * CCW).
     */
    public Shape bee(int frame, int dir8) {
        int d = ((dir8 % 8) + 8) % 8;
        return cache.computeIfAbsent("bee_" + frame + "_" + d, k -> buildBee(frame, d));
    }

    public Shape fish(int frame) {
        return cache.computeIfAbsent("fish_" + frame, k -> buildFish(frame));
    }

    public Shape spark(int hue) {
        return cache.computeIfAbsent("spark_" + hue, k -> buildSpark(hue));
    }

    public Shape raindrop() {
        return cache.computeIfAbsent("raindrop", k -> buildRaindrop());
    }

    public Shape snowflake() {
        return cache.computeIfAbsent("snowflake", k -> buildSnowflake());
    }

    public Shape leaf(int v) {
        return cache.computeIfAbsent("leaf_" + v, k -> buildLeaf(v));
    }

    public Shape smoke(int f) {
        return cache.computeIfAbsent("smoke_" + f, k -> buildSmoke(f));
    }

    public Shape ash() {
        return cache.computeIfAbsent("ash", k -> buildAsh());
    }

    public Shape bird(int frame) {
        return cache.computeIfAbsent("bird_" + frame, k -> buildBird(frame));
    }

    public Shape sickMarker() {
        return cache.computeIfAbsent("sick", k -> buildSickMarker());
    }

    public Shape crown() {
        return cache.computeIfAbsent("crown", k -> buildCrown());
    }

    // ---------- GENERATORY KSZTAŁTÓW ----------
    // Drzewa wykorzystują Wektoryzowane Metaballe (liściaste) lub ostre trójkąty (iglaste)
    private Shape buildRaindrop() {
        B b = new B();
        ColorRGBA core = new ColorRGBA(0.72f, 0.82f, 0.98f, 0.85f);
        ColorRGBA tail = new ColorRGBA(0.55f, 0.66f, 0.90f, 0.30f);
        ColorRGBA glint = new ColorRGBA(0.95f, 0.98f, 1.0f, 0.9f);
        // smuga: gasnie ku gorze (kropla "ciagnie" za soba slad w ruchu)
        b.line(0.14, -0.55, -0.06, 0.20, 0.05, core);
        b.line(-0.06, 0.20, -0.14, 0.55, 0.032, tail);
        // pekata glowka kropli u dolu + blik
        b.ellipseGrad(0.15, -0.56, 0.075, 0.10, new ColorRGBA(0.45f, 0.58f, 0.85f, 0.9f), core);
        b.ellipse(0.12, -0.53, 0.028, 0.035, glint);
        return b.build();
    }

    private Shape buildSmoke(int f) {
        B b = new B();
        float g = 0.30f + f * 0.06f;                        // wyzsze klaby jasniejsze i rzadsze
        float a = 0.52f - f * 0.10f;
        ColorRGBA core = new ColorRGBA(g * 0.72f, g * 0.72f, g * 0.78f, a);          // ciemny spod
        ColorRGBA lit = new ColorRGBA(g * 1.35f, g * 1.33f, g * 1.30f, a * 0.85f);   // swiatlo gora-lewo
        ColorRGBA edge = new ColorRGBA(g, g, g * 1.05f, a * 0.45f);                   // rzadki obrys
        long s = 4242L + f;
        double grow = 1.0 + f * 0.22;                        // klab pecznieje wznoszac sie

        // 7 kul roznej wielkosci = klebiasty obrys zamiast trzech plackow
        double[][] puff = {{-0.16, 0.02, 0.30}, {0.14, 0.08, 0.26}, {-0.02, 0.20, 0.24},
        {0.22, 0.24, 0.18}, {-0.24, 0.16, 0.17}, {0.04, 0.34, 0.15},
        {-0.12, 0.32, 0.13}};
        for (int i = 0; i < puff.length; i++) {
            double px = puff[i][0] * grow + (rnd(s, 10 + i) - 0.5) * 0.05;
            double py = puff[i][1] * grow;
            double pr = puff[i][2] * grow * (0.85 + 0.3 * rnd(s, 20 + i));
            b.ellipseGrad(px, py, pr, pr * 0.88, edge, core);                 // miekka kula
            b.ellipse(px - pr * 0.28, py + pr * 0.30, pr * 0.42, pr * 0.32, lit);   // rozswietlenie
        }
        return b.build();
    }

    private Shape buildAsh() {
        B b = new B();
        b.ellipse(0, 0, 0.13, 0.11, new ColorRGBA(1.0f, 0.45f, 0.12f, 0.22f));   // poswiata zaru
        // nieregularny wegielek: ciemny placek z rozzarzonymi pekniesciami
        b.ellipseRot(0, 0, 0.075, 0.05, 0.4, new ColorRGBA(0.22f, 0.16f, 0.14f, 1f));
        b.ellipseRot(0.02, 0.015, 0.045, 0.03, -0.3, new ColorRGBA(0.35f, 0.25f, 0.20f, 1f));
        b.line(-0.045, -0.01, 0.035, 0.02, 0.018, new ColorRGBA(1.0f, 0.55f, 0.15f, 1f));   // zar w szczelinie
        b.ellipse(0.03, 0.025, 0.022, 0.018, new ColorRGBA(1.0f, 0.85f, 0.45f, 1f));        // najgoretszy punkt
        return b.build();
    }

    private Shape buildLeaf(int v) {
        B b = new B();
        ColorRGBA c = switch (v) {
            case 0 ->
                new ColorRGBA(0.85f, 0.30f, 0.15f, 1f);   // czerwien
            case 1 ->
                new ColorRGBA(0.90f, 0.65f, 0.20f, 1f);   // zloto
            default ->
                new ColorRGBA(0.65f, 0.40f, 0.18f, 1f);  // braz
        };
        ColorRGBA lt = lerp(c, new ColorRGBA(1f, 1f, 0.85f, 1f), 0.35f);
        double tilt = 0.35 + v * 0.25;                            // kazdy wariant lezy inaczej
        // blaszka: dwie polowy pod katem = lisc widziany z boku w locie
        b.ellipseRot(0, 0, 0.17, 0.085, tilt, c);
        b.ellipseRot(0.02, 0.02, 0.13, 0.055, tilt + 0.25, lt);   // rozswietlona polowa
        // nerw glowny + boczne
        double ex = Math.cos(tilt) * 0.16, ey = Math.sin(tilt) * 0.16;
        b.line(-ex, -ey, ex, ey, 0.016, darker(c));
        b.line(0, 0, -ey * 0.35, ex * 0.35, 0.010, darker(c));
        b.line(ex * 0.45, ey * 0.45, ex * 0.45 - ey * 0.30, ey * 0.45 + ex * 0.30, 0.010, darker(c));
        b.line(-ex * 0.45, -ey * 0.45, -ex * 0.45 + ey * 0.30, -ey * 0.45 - ex * 0.30, 0.010, darker(c));
        b.line(-ex, -ey, -ex * 1.55, -ey * 1.55, 0.022, darker(darker(c)));   // ogonek
        return b.build();
    }

    private Shape buildSnowflake() {
        B b = new B();
        ColorRGBA w = new ColorRGBA(0.97f, 0.98f, 1.0f, 1f);
        ColorRGBA halo = new ColorRGBA(0.85f, 0.92f, 1.0f, 0.25f);
        b.ellipse(0, 0, 0.21, 0.21, halo);                       // miekka poswiata
        // szesc ramion z odnogami - kryształ, nie krzyzyk
        for (int i = 0; i < 3; i++) {
            double a = i * Math.PI / 3;
            double dx = Math.cos(a) * 0.17, dy = Math.sin(a) * 0.17;
            b.line(-dx, -dy, dx, dy, 0.032, w);
            // odnogi na koncach ramion (charakterystyczne rozgalezienia platka)
            double px = Math.cos(a + 0.6) * 0.055, py = Math.sin(a + 0.6) * 0.055;
            b.line(dx * 0.62, dy * 0.62, dx * 0.62 + px, dy * 0.62 + py, 0.022, w);
            b.line(dx * 0.62, dy * 0.62, dx * 0.62 - py, dy * 0.62 + px, 0.022, w);
            b.line(-dx * 0.62, -dy * 0.62, -dx * 0.62 + px, -dy * 0.62 - py, 0.022, w);
            b.line(-dx * 0.62, -dy * 0.62, -dx * 0.62 - py, -dy * 0.62 + px, 0.022, w);
        }
        b.ellipse(0, 0, 0.055, 0.055, new ColorRGBA(1f, 1f, 1f, 1f));   // jasny rdzen
        return b.build();
    }

    private Shape buildSpark(int hue) {
        B b = new B();
        double u = 0.22;
        ColorRGBA c = hsb((hue * 60) % 360, 0.85f, 1.0f);
        ColorRGBA halo = new ColorRGBA(c.r, c.g, c.b, 0.28f);
        ColorRGBA warm = lerp(c, new ColorRGBA(1f, 1f, 0.85f, 1f), 0.55f);
        ColorRGBA hot = new ColorRGBA(1f, 1f, 0.95f, 1f);

        b.ellipseGrad(0, 0, 1.05 * u, 1.05 * u, new ColorRGBA(c.r, c.g, c.b, 0f), halo);   // poswiata
        // cztery dlugie promienie + cztery krotsze na skos (gwiazda blasku)
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            double dx = Math.cos(a), dy = Math.sin(a);
            b.tri(dx * 1.5 * u, dy * 1.5 * u, -dy * 0.16 * u, dx * 0.16 * u,
                    dy * 0.16 * u, -dx * 0.16 * u, warm);
        }
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            double dx = Math.cos(a), dy = Math.sin(a);
            b.tri(dx * 0.75 * u, dy * 0.75 * u, -dy * 0.11 * u, dx * 0.11 * u,
                    dy * 0.11 * u, -dx * 0.11 * u, c);
        }
        b.ellipseGrad(0, 0, 0.34 * u, 0.34 * u, warm, hot);      // rozzarzony rdzen
        return b.build();
    }

    private Shape buildFish(int frame) {
        B b = new B();
        double u = 0.5;
        ColorRGBA back = new ColorRGBA(0.34f, 0.46f, 0.62f, 1f);      // ciemny grzbiet
        ColorRGBA body = new ColorRGBA(0.72f, 0.78f, 0.88f, 1f);
        ColorRGBA belly = new ColorRGBA(0.94f, 0.96f, 0.98f, 1f);     // srebrny brzuch
        ColorRGBA fin = new ColorRGBA(0.55f, 0.66f, 0.82f, 0.9f);
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.15f, 1f);
        long s = 913L;
        double flick = frame == 1 ? 0.10 : (frame == 2 ? -0.10 : 0);   // machniecie ogonem

        // OGON: dwa platy z wcieciem, machaja razem z faza
        b.tri(-0.46 * u, 0, -0.92 * u, (0.34 + flick) * u, -0.62 * u, (0.05 + flick * 0.5) * u, fin);
        b.tri(-0.46 * u, 0, -0.90 * u, (-0.28 + flick) * u, -0.62 * u, (-0.03 + flick * 0.5) * u, back);
        // PLETWY: grzbietowa, brzuszna i piersiowa
        b.tri(0.02 * u, 0.24 * u, 0.18 * u, 0.46 * u, 0.32 * u, 0.20 * u, fin);
        b.tri(-0.10 * u, -0.22 * u, -0.02 * u, -0.40 * u, 0.14 * u, -0.20 * u, fin);
        // KORPUS: trzy warstwy = grzbiet, bok, brzuch (ryba lsni srebrem w locie)
        b.ellipseGrad(0, 0, 0.56 * u, 0.29 * u, back, body);
        b.ellipse(0.02 * u, -0.08 * u, 0.44 * u, 0.14 * u, belly);
        b.ellipseRot(0.10 * u, 0.10 * u, 0.30 * u, 0.07 * u, 0.18, lerp(body, belly, 0.6f));  // polysk
        b.ellipseRot(0.16 * u, -0.02 * u, 0.16 * u, 0.13 * u, 0.3, fin);                      // pletwa piersiowa
        // LUSKI: kilka lukow wzdluz boku
        for (int i = 0; i < 5; i++) {
            double lx = (-0.24 + i * 0.13) * u;
            b.arc(lx, 0.02 * u, 0.07 * u, 0.09 * u, Math.PI * 0.55, Math.PI * 1.45,
                    new ColorRGBA(back.r, back.g, back.b, 0.22f));
        }
        // GLOWA: skrzele, oko z blikiem, pyszczek
        b.arc(0.30 * u, 0, 0.13 * u, 0.20 * u, Math.PI * 0.55, Math.PI * 1.45, darker(body));  // pokrywa skrzelowa
        b.ellipse(0.36 * u, 0.07 * u, 0.075 * u, 0.075 * u, new ColorRGBA(0.96f, 0.97f, 1.0f, 1f));
        b.ellipse(0.37 * u, 0.065 * u, 0.042 * u, 0.042 * u, dark);
        b.ellipse(0.345 * u, 0.09 * u, 0.018 * u, 0.018 * u, new ColorRGBA(1f, 1f, 1f, 1f));   // blik oka
        b.line(0.52 * u, 0.02 * u, 0.56 * u, -0.02 * u, 0.03 * u, darker(body));               // pyszczek
        // krople wody strzepujace sie przy skoku
        if (frame != 0) {
            for (int i = 0; i < 3; i++) {
                double dx = (-0.3 + rnd(s, 10 + i) * 0.8) * u;
                double dy = (0.30 + rnd(s, 20 + i) * 0.35) * u * (frame == 1 ? 1 : 0.7);
                b.ellipse(dx, dy, 0.035 * u, 0.045 * u, new ColorRGBA(0.85f, 0.92f, 1.0f, 0.75f));
            }
        }
        return b.build();
    }

    private Shape buildBee(int frame, int dir8) {
        B b = new B();
        // kamera izo odwraca jedna os ekranu wzgledem swiata -> kierunek trzeba ZNEGOWAC:
        // rotacja = (2 - dir8) * 45 stopni (weryfikacja: +X i -X bez zmian, +Y/-Y odbite poprawnie)
        b.setRotation((2 - dir8) * Math.PI / 4.0);
        double u = 0.22;
        // rozlozenie skrzydel: frame 0 = V (uniesione), 1 = polplasko, 2 = pozioma linia
        double spread = frame == 0 ? 0.55 : (frame == 1 ? 0.28 : 0.0);   // kat uniesienia konca skrzydla
        ColorRGBA wing = new ColorRGBA(0.9f, 0.92f, 1.0f, 0.55f);
        ColorRGBA wingVein = new ColorRGBA(0.75f, 0.78f, 0.90f, 0.7f);
        ColorRGBA body = new ColorRGBA(1.0f, 0.85f, 0.15f, 1f);
        ColorRGBA bodyDk = new ColorRGBA(0.80f, 0.60f, 0.08f, 1f);
        ColorRGBA stripe = new ColorRGBA(0.12f, 0.10f, 0.08f, 1f);
        ColorRGBA fuzz = new ColorRGBA(1.0f, 0.95f, 0.55f, 1f);
        ColorRGBA dark = new ColorRGBA(0.05f, 0.05f, 0.06f, 1f);

        // SKRZYDLA: nasada przy tulowiu, koniec unosi sie wg spread (V -> pozioma linia).
        // Rysowane jako "linie" o grubosci elipsy skrzydla - kat steruje pozycja konca.
        double wy = 0.35 * u;                        // nasada skrzydel (barki)
        double wl = 1.05 * u;                        // dlugosc skrzydla
        double ang = Math.asin(Math.min(1.0, spread));   // kat uniesienia: V -> 0 (pozioma linia)
        double tipXr = wl * Math.cos(ang), tipYr = wl * Math.sin(ang);
        // elipsa skrzydla: srodek w polowie osi nasada->koncowka, dluga os wzdluz skrzydla, obrocona o kat
        b.ellipseRot(-0.12 * u - tipXr / 2, wy + tipYr / 2, wl * 0.55, 0.17 * u, -ang, wing);   // L (uniesione w gore-lewo)
        b.ellipseRot(0.12 * u + tipXr / 2, wy + tipYr / 2, wl * 0.55, 0.17 * u, ang, wing);     // P
        b.line(-0.12 * u, wy, -0.12 * u - tipXr, wy + tipYr, 0.03 * u, wingVein);   // zylka wzdluz osi
        b.line(0.12 * u, wy, 0.12 * u + tipXr, wy + tipYr, 0.03 * u, wingVein);

        // ODWLOK (pion, w dol): cieniowany, POZIOME paski, zadlo na dole
        double lean = 0.10 * u;   // przechyl w strone lotu: glowa do przodu, odwlok do tylu
        // ODWLOK (pion, w dol, lekko do tylu): cieniowany, POZIOME paski, zadlo na dole
        b.ellipseGrad(-lean, -0.15 * u, 0.48 * u, 0.62 * u, bodyDk, body);
        b.ellipse(0, 0.05 * u, 0.45 * u, 0.10 * u, stripe);              // paski w poprzek (poziome)
        b.ellipse(0, -0.22 * u, 0.47 * u, 0.10 * u, stripe);
        b.ellipse(0, -0.48 * u, 0.38 * u, 0.09 * u, stripe);
        b.tri(-0.08 * u, -0.72 * u, 0.08 * u, -0.72 * u, 0, -0.92 * u, stripe);   // zadlo

        // TULOW: puszysty przesmyk miedzy glowa a odwlokiem
        b.ellipseGrad(0, 0.42 * u, 0.26 * u, 0.20 * u, bodyDk, fuzz);
        // NOZKI: trzy pary na boki od tulowia
        b.line(-0.20 * u, 0.38 * u, -0.40 * u, 0.28 * u, 0.018 * u, stripe);
        b.line(0.20 * u, 0.38 * u, 0.40 * u, 0.28 * u, 0.018 * u, stripe);
        b.line(-0.22 * u, 0.26 * u, -0.44 * u, 0.12 * u, 0.018 * u, stripe);
        b.line(0.22 * u, 0.26 * u, 0.44 * u, 0.12 * u, 0.018 * u, stripe);
        b.line(-0.20 * u, 0.14 * u, -0.38 * u, -0.02 * u, 0.018 * u, stripe);
        b.line(0.20 * u, 0.14 * u, 0.38 * u, -0.02 * u, 0.018 * u, stripe);

        // GLOWA (gora): ciemna, oczy po bokach z blikiem, czulki w gore
        b.ellipseGrad(0, 0.68 * u, 0.20 * u, 0.18 * u, stripe, new ColorRGBA(0.28f, 0.24f, 0.18f, 1f));
        b.ellipse(-0.10 * u, 0.70 * u, 0.06 * u, 0.08 * u, dark);        // oczy zlozone po bokach
        b.ellipse(0.10 * u, 0.70 * u, 0.06 * u, 0.08 * u, dark);
        b.ellipse(-0.08 * u, 0.73 * u, 0.02 * u, 0.02 * u, new ColorRGBA(0.85f, 0.85f, 0.90f, 1f));   // bliki
        b.ellipse(0.12 * u, 0.73 * u, 0.02 * u, 0.02 * u, new ColorRGBA(0.85f, 0.85f, 0.90f, 1f));
        b.line(-0.06 * u, 0.84 * u, -0.14 * u, (0.98 + spread * 0.08) * u, 0.018 * u, stripe);   // czulki
        b.line(0.06 * u, 0.84 * u, 0.14 * u, (0.98 + spread * 0.08) * u, 0.018 * u, stripe);
        return b.build();
    }

    private Shape buildBird(int frame) {
        B b = new B();
        double u = 0.3;
        ColorRGBA dark = new ColorRGBA(0.10f, 0.10f, 0.16f, 1f);
        ColorRGBA body = new ColorRGBA(0.17f, 0.17f, 0.24f, 1f);
        ColorRGBA belly = new ColorRGBA(0.38f, 0.39f, 0.47f, 1f);
        ColorRGBA beak = new ColorRGBA(0.88f, 0.66f, 0.22f, 1f);
        double flap = frame == 1 ? 1.0 : (frame == 2 ? -0.55 : 0.2);   // 1 = zamach w gore, -1 = w dol

        // SKRZYDLO DALSZE (pod tulowiem, ciemniejsze i plytsze - glebia)
        wing(b, 0.02 * u, 0.02 * u, -0.42 * u, (0.14 + 0.42 * flap) * u, 0.12 * u, dark);
        // OGON: rozwidlony, unosi sie przy zamachu
        b.tri(-0.30 * u, 0.03 * u, -0.86 * u, (0.20 - 0.05 * flap) * u, -0.58 * u, -0.02 * u, body);
        b.tri(-0.30 * u, -0.03 * u, -0.84 * u, (-0.10 - 0.05 * flap) * u, -0.56 * u, 0.03 * u, dark);
        // TULOW: wrzecionowaty, z jasniejszym brzuchem
        b.ellipseGrad(0, 0, 0.44 * u, 0.19 * u, dark, body);
        b.ellipse(0.02 * u, -0.05 * u, 0.28 * u, 0.08 * u, belly);
        // GLOWA, dziob, oko
        b.ellipseGrad(0.42 * u, 0.09 * u, 0.16 * u, 0.145 * u, dark, body);
        b.tri(0.56 * u, 0.11 * u, 0.78 * u, 0.05 * u, 0.56 * u, 0.02 * u, beak);
        b.ellipse(0.48 * u, 0.13 * u, 0.03 * u, 0.03 * u, new ColorRGBA(0.92f, 0.93f, 0.97f, 1f));
        // SKRZYDLO BLIZSZE (nad tulowiem, pelny zamach)
        wing(b, 0.04 * u, 0.05 * u, -0.50 * u, (0.20 + 0.62 * flap) * u, 0.15 * u, body);
        return b.build();
    }

    /**
     * Skrzydlo jako obrocona elipsa od barku do konca lotek - kat liczony z
     * pozycji konca.
     */
    private void wing(B b, double shX, double shY, double tipX, double tipY, double w, ColorRGBA c) {
        double a = Math.atan2(tipY - shY, tipX - shX);
        double len = Math.hypot(tipX - shX, tipY - shY);
        b.ellipseRot((shX + tipX) * 0.5, (shY + tipY) * 0.5, len * 0.55, w, a, c);
    }

    private Shape buildCrown() {
        B b = new B();
        ColorRGBA gold = new ColorRGBA(1.0f, 0.85f, 0.2f, 1f);
        double u = 0.32;
        b.rectGrad(-0.6 * u, 0, 1.2 * u, 0.3 * u, darker(gold), gold);
        b.tri(-0.6 * u, 0.3 * u, -0.4 * u, 0.3 * u, -0.5 * u, 0.75 * u, gold);
        b.tri(-0.1 * u, 0.3 * u, 0.1 * u, 0.3 * u, 0, 0.85 * u, gold);
        b.tri(0.4 * u, 0.3 * u, 0.6 * u, 0.3 * u, 0.5 * u, 0.75 * u, gold);
        b.ellipse(0, 0.5 * u, 0.1 * u, 0.15 * u, new ColorRGBA(0.9f, 0.2f, 0.3f, 1f));
        b.ellipse(-0.025 * u, 0.56 * u, 0.03 * u, 0.04 * u, new ColorRGBA(1f, 0.6f, 0.65f, 1f));    // blik rubinu
        b.ellipse(-0.5 * u, 0.42 * u, 0.05 * u, 0.07 * u, new ColorRGBA(0.25f, 0.55f, 0.95f, 1f));  // szafir
        b.ellipse(0.5 * u, 0.42 * u, 0.05 * u, 0.07 * u, new ColorRGBA(0.20f, 0.75f, 0.40f, 1f));   // szmaragd
        b.ellipse(-0.5 * u, 0.72 * u, 0.035 * u, 0.035 * u, new ColorRGBA(1f, 0.97f, 0.85f, 1f));   // perly na zebach
        b.ellipse(0.5 * u, 0.72 * u, 0.035 * u, 0.035 * u, new ColorRGBA(1f, 0.97f, 0.85f, 1f));
        return b.build();
    }

    private Shape buildSickMarker() {
        B b = new B();
        double u = 0.28;
        ColorRGBA fume = new ColorRGBA(0.55f, 0.78f, 0.32f, 0.42f);   // opary zarazy
        ColorRGBA bone = new ColorRGBA(0.92f, 0.94f, 0.86f, 0.95f);
        ColorRGBA boneDk = new ColorRGBA(0.62f, 0.66f, 0.55f, 0.95f);
        ColorRGBA hollow = new ColorRGBA(0.12f, 0.16f, 0.10f, 1f);

        // chorobliwe opary wokol znaku
        b.ellipse(-0.42 * u, 0.10 * u, 0.34 * u, 0.26 * u, fume);
        b.ellipse(0.44 * u, 0.18 * u, 0.30 * u, 0.24 * u, fume);
        b.ellipse(0.02 * u, 0.46 * u, 0.28 * u, 0.22 * u, fume);
        // czaszka: czytelny symbol choroby nawet z dystansu
        b.ellipseGrad(0, 0.16 * u, 0.40 * u, 0.36 * u, boneDk, bone);        // czaszka
        b.rect(-0.20 * u, -0.20 * u, 0.40 * u, 0.22 * u, bone);              // zuchwa
        b.line(-0.10 * u, -0.20 * u, -0.10 * u, 0.02 * u, 0.04 * u, boneDk); // zeby
        b.line(0.10 * u, -0.20 * u, 0.10 * u, 0.02 * u, 0.04 * u, boneDk);
        b.ellipse(-0.16 * u, 0.20 * u, 0.13 * u, 0.15 * u, hollow);          // oczodoly
        b.ellipse(0.16 * u, 0.20 * u, 0.13 * u, 0.15 * u, hollow);
        b.tri(-0.06 * u, 0.02 * u, 0.06 * u, 0.02 * u, 0, 0.14 * u, hollow); // otwor nosowy
        b.ellipse(-0.24 * u, 0.34 * u, 0.14 * u, 0.10 * u,
                new ColorRGBA(1f, 1f, 0.96f, 0.8f));                          // blik na czole
        return b.build();
    }

    // ---------- detale budynkow (okna, dym) ----------
    /**
     * Klebki dymu unoszace sie z punktu (x,y); frame przesuwa faze (animacja).
     * Z polprzezroczystoscia zanikajaca ku gorze.
     */
    private void smoke(B b, double x, double y, int frame) {
        double phase = frame / 3.0;
        for (int i = 0; i < 5; i++) {
            double t = (i + phase) % 5.0;
            double py = y + 0.05 + t * 0.26;
            double px = x + Math.sin((t + i) * 1.8) * 0.09 + t * 0.04;   // dym znosi wiatr
            double pr = 0.05 + t * 0.065;                                 // klab pecznieje wznoszac sie

            float fade = Math.max(0f, 1f - (float) (t / 5.0));
            // fade STEROWAL KOLOREM: dym ciemnial zamiast rzednac - teraz gasnie tylko alfa
            ColorRGBA core = new ColorRGBA(0.46f, 0.46f, 0.50f, 0.55f * fade);
            ColorRGBA edge = new ColorRGBA(0.62f, 0.62f, 0.66f, 0.22f * fade);
            ColorRGBA lit = new ColorRGBA(0.88f, 0.88f, 0.90f, 0.40f * fade);

            b.ellipseGrad(px, py, pr, pr * 0.85, edge, core);                     // miekka kula
            b.ellipse(px + pr * 0.55, py + pr * 0.20, pr * 0.55, pr * 0.48, core); // drugi plat = klebiasty obrys
            b.ellipse(px - pr * 0.30, py + pr * 0.30, pr * 0.42, pr * 0.32, lit);  // swiatlo gora-lewo
        }
    }

    // Skaly: cieniowane metaballe + krawedzie, mech, gruz; zloto jako zyla z blaskiem
    // =====================================================================
    // BUILDER B (GŁADKIE WEKTORY Z ROZDZIELCZOŚCIĄ 32 SEGMENTÓW)
    // =====================================================================
    private static final class B {

        private final List<Float> xyz = new ArrayList<>();
        private final List<Float> rgba = new ArrayList<>();
        private final List<Integer> idx = new ArrayList<>();
        private int n = 0;
        private double layer = 0;
        private double rotCos = 1, rotSin = 0;

        private void nextLayer() {
            layer += LAYER_Z;
        }

        private int vtx(double x, double y, ColorRGBA c) {
            double rx = x * rotCos - y * rotSin;
            double ry = x * rotSin + y * rotCos;
            xyz.add((float) rx);
            xyz.add((float) ry);
            xyz.add((float) layer);
            rgba.add(c.r);
            rgba.add(c.g);
            rgba.add(c.b);
            rgba.add(c.a);
            return n++;
        }

        void tri(double ax, double ay, double bx, double by, double cx, double cy, ColorRGBA c) {
            nextLayer();
            int i = vtx(ax, ay, c), j = vtx(bx, by, c), k = vtx(cx, cy, c);
            idx.add(i);
            idx.add(j);
            idx.add(k);
        }

        void rect(double x, double y, double w, double h, ColorRGBA c) {
            rectGrad(x, y, w, h, c, c);
        }

        void rectGrad(double x, double y, double w, double h, ColorRGBA cBottom, ColorRGBA cTop) {
            nextLayer();
            int a = vtx(x, y, cBottom), bb = vtx(x + w, y, cBottom);
            int cc = vtx(x + w, y + h, cTop), dd = vtx(x, y + h, cTop);
            idx.add(a);
            idx.add(bb);
            idx.add(cc);
            idx.add(a);
            idx.add(cc);
            idx.add(dd);
        }

        void ellipse(double cx, double cy, double rx, double ry, ColorRGBA c) {
            ellipseGrad(cx, cy, rx, ry, c, c);
        }

        void ellipseGrad(double cx, double cy, double rx, double ry, ColorRGBA cEdge, ColorRGBA cCenter) {
            arcGrad(cx, cy, rx, ry, 0, Math.PI * 2, cEdge, cCenter);
        }

        /**
         * Elipsa obrocona o kat angle (radiany) wokol wlasnego srodka.
         */
        void ellipseRot(double cx, double cy, double rx, double ry, double angle, ColorRGBA c) {
            nextLayer();
            double ca = Math.cos(angle), sa = Math.sin(angle);
            int center = vtx(cx, cy, c);
            int prev = -1;
            for (int i = 0; i <= ELLIPSE_SEG; i++) {
                double a = Math.PI * 2 * (i / (double) ELLIPSE_SEG);
                double ex = Math.cos(a) * rx, ey = Math.sin(a) * ry;
                int v = vtx(cx + ex * ca - ey * sa, cy + ex * sa + ey * ca, c);
                if (prev >= 0) {
                    idx.add(center);
                    idx.add(prev);
                    idx.add(v);
                }
                prev = v;
            }
        }

        void arc(double cx, double cy, double rx, double ry, double a0, double a1, ColorRGBA c) {
            arcGrad(cx, cy, rx, ry, a0, a1, c, c);
        }

        void arcGrad(double cx, double cy, double rx, double ry, double a0, double a1, ColorRGBA cEdge, ColorRGBA cCenter) {
            nextLayer();
            int center = vtx(cx, cy, cCenter);
            int prev = -1;
            for (int i = 0; i <= ELLIPSE_SEG; i++) {
                double a = a0 + (a1 - a0) * (i / (double) ELLIPSE_SEG);
                int v = vtx(cx + Math.cos(a) * rx, cy + Math.sin(a) * ry, cEdge);
                if (prev >= 0) {
                    idx.add(center);
                    idx.add(prev);
                    idx.add(v);
                }
                prev = v;
            }
        }

        void line(double x0, double y0, double x1, double y1, double width, ColorRGBA c) {
            nextLayer();
            double dx = x1 - x0, dy = y1 - y0;
            double len = Math.hypot(dx, dy);
            if (len < 1e-6) {
                return;
            }
            double nx = -dy / len * width * 0.5, ny = dx / len * width * 0.5;
            int a = vtx(x0 + nx, y0 + ny, c), bb = vtx(x1 + nx, y1 + ny, c);
            int cc = vtx(x1 - nx, y1 - ny, c), dd = vtx(x0 - nx, y0 - ny, c);
            idx.add(a);
            idx.add(bb);
            idx.add(cc);
            idx.add(a);
            idx.add(cc);
            idx.add(dd);
        }

        Shape build() {
            float[] p = new float[xyz.size()];
            for (int i = 0; i < p.length; i++) {
                p[i] = xyz.get(i);
            }
            float[] c = new float[rgba.size()];
            for (int i = 0; i < c.length; i++) {
                c[i] = rgba.get(i);
            }
            int[] ix = new int[idx.size()];
            for (int i = 0; i < ix.length; i++) {
                ix[i] = idx.get(i);
            }
            return new Shape(p, c, ix, n);
        }

        void setRotation(double angle) {
            rotCos = Math.cos(angle);
            rotSin = Math.sin(angle);
        }

    }

    // ---------- pomocnicze ----------
    private static int bucket(long seed, int n) {
        return (int) (rnd(seed, 99) * n);
    }

    private static long vseed(int variant) {
        return (variant + 1L) * 0x9E3779B97F4A7C15L;
    }

    private static ColorRGBA hsb(int hueDeg, float sat, float bri) {
        Color c = Color.getHSBColor((((hueDeg % 360) + 360) % 360) / 360f, clamp01(sat), clamp01(bri));
        return new ColorRGBA(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1f);
    }

    private static ColorRGBA darker(ColorRGBA c) {
        return new ColorRGBA(c.r * 0.7f, c.g * 0.7f, c.b * 0.7f, c.a);
    }

    private static ColorRGBA lerp(ColorRGBA a, ColorRGBA b, float t) {
        return new ColorRGBA(a.r + (b.r - a.r) * t, a.g + (b.g - a.g) * t, a.b + (b.b - a.b) * t, 1f);
    }

    private static ColorRGBA tint(ColorRGBA base, long s) {
        float f = 0.9f + 0.4f * (float) rnd(s, 50); // Zwiększony mnożnik dla bardziej wyrazistych zwierząt
        return new ColorRGBA(clamp01(base.r * f), clamp01(base.g * f), clamp01(base.b * f), 1f);
    }

    private static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static double rnd(long seed, int salt) {
        long h = seed + salt * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27);
        h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) (1L << 53);
    }

    public Shape soul(int frame) {
        return cache.computeIfAbsent("soul_" + frame, k -> buildSoul(frame));
    }

    private Shape buildSoul(int frame) {
        B b = new B();
        double u = 0.45;
        // UWAGA: material sprite'ow NIE miesza alfy (bucket Opaque) - poswiata rysowana
        // tutaj wychodzila pelnym bialym kolem zaslaniajacym postac. Poswiate robi renderer
        // (addGlowDisc, bucket Transparent); sprite ma dawac wylacznie czytelna sylwetke.
        ColorRGBA edge = new ColorRGBA(0.38f, 0.45f, 0.70f, 1f);   // chlodny obrys - bez niego biel ginie na niebie
        ColorRGBA robeSh = new ColorRGBA(0.70f, 0.77f, 0.94f, 1f);
        ColorRGBA robe = new ColorRGBA(0.94f, 0.96f, 1.00f, 1f);
        ColorRGBA lit = new ColorRGBA(1f, 1f, 1f, 1f);
        ColorRGBA wingSh = new ColorRGBA(0.62f, 0.71f, 0.90f, 1f);
        ColorRGBA wing = new ColorRGBA(0.98f, 0.99f, 1.00f, 1f);
        ColorRGBA skin = new ColorRGBA(1.00f, 0.94f, 0.84f, 1f);
        ColorRGBA gold = new ColorRGBA(1.00f, 0.82f, 0.24f, 1f);
        ColorRGBA goldLit = new ColorRGBA(1.00f, 0.98f, 0.70f, 1f);

        double flap = frame == 0 ? 0.55 : (frame == 1 ? 0.15 : -0.30);
        double bob = -flap * 0.07 * u;      // zamach w dol unosi dusze - ruch czyta sie jako lot

        // --- SKRZYDLA (za postacia): obrys, pioro glowne, lotki, blask u nasady ---
        for (int sgn = -1; sgn <= 1; sgn += 2) {
            double sx = sgn * 0.12 * u, sy = 0.70 * u + bob;
            double tx = sgn * 0.98 * u, ty = (0.70 + flap * 0.62) * u + bob;
            double mx = (sx + tx) * 0.5, my = (sy + ty) * 0.5;
            double len = Math.hypot(tx - sx, ty - sy) * 0.5;
            double ang = Math.atan2(ty - sy, tx - sx);
            b.ellipseRot(mx, my, len * 1.12, 0.27 * u, ang, edge);                 // obrys
            b.ellipseRot(mx, my, len, 0.21 * u, ang, wing);                        // pioro glowne
            b.ellipseRot(mx + Math.cos(ang) * len * 0.22, my + Math.sin(ang) * len * 0.22 - 0.09 * u,
                    len * 0.62, 0.11 * u, ang - sgn * 0.14, wingSh);               // lotki w cieniu
            b.ellipseRot(mx - Math.cos(ang) * len * 0.34, my - Math.sin(ang) * len * 0.34 + 0.04 * u,
                    len * 0.40, 0.09 * u, ang + sgn * 0.10, lit);                  // swiatlo u nasady
        }

        // --- SZATKA: kroplowy ksztalt z ciemnym obrysem i wyraznym cieniowaniem ---
        b.tri(-0.35 * u, 0.66 * u + bob, 0.35 * u, 0.66 * u + bob, 0, -0.24 * u + bob, edge);
        b.ellipse(0, 0.62 * u + bob, 0.36 * u, 0.41 * u, edge);
        b.tri(-0.27 * u, 0.62 * u + bob, 0.27 * u, 0.62 * u + bob, 0, -0.14 * u + bob, robeSh);
        b.ellipseGrad(0, 0.60 * u + bob, 0.28 * u, 0.34 * u, robeSh, robe);
        b.ellipse(-0.10 * u, 0.70 * u + bob, 0.10 * u, 0.17 * u, lit);             // swiatlo gora-lewo
        b.line(0.07 * u, 0.56 * u + bob, 0.02 * u, 0.00 * u + bob, 0.035 * u, robeSh);   // faldy szaty
        b.line(-0.11 * u, 0.48 * u + bob, -0.04 * u, 0.04 * u + bob, 0.028 * u, robeSh);

        // --- GLOWKA ---
        b.ellipse(0, 1.02 * u + bob, 0.25 * u, 0.25 * u, edge);
        b.ellipseGrad(0, 1.02 * u + bob, 0.20 * u, 0.20 * u, robeSh, skin);
        b.ellipse(-0.06 * u, 1.09 * u + bob, 0.07 * u, 0.06 * u, lit);

        // --- AUREOLA: PIERSCIEN z odcinkow (srodek zostaje pusty - pelna elipsa dawala
        //     zloty placek na twarzy, bo alfa nie dziala) ---
        double hy = 1.34 * u + bob, hrx = 0.27 * u, hry = 0.095 * u;
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            double a0 = i / (double) seg * Math.PI * 2, a1 = (i + 1) / (double) seg * Math.PI * 2;
            ColorRGBA c = Math.sin(a0) > 0 ? goldLit : gold;                       // gorny luk jasniejszy
            b.line(Math.cos(a0) * hrx, hy + Math.sin(a0) * hry,
                    Math.cos(a1) * hrx, hy + Math.sin(a1) * hry, 0.055 * u, c);
        }

        // --- ISKRY WNIEBOWSTAPIENIA: drobiny odrywajace sie od szaty (ruch ku gorze) ---
        for (int i = 0; i < 3; i++) {
            double sx = (-0.28 + i * 0.26) * u;
            double sy = (-0.22 - i * 0.14 + flap * 0.18) * u + bob;
            b.ellipse(sx, sy, 0.045 * u, 0.062 * u, i == 1 ? goldLit : lit);
        }
        return b.build();
    }

}
