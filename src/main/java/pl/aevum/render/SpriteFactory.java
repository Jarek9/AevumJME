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

    public Shape spark(int hue) {
        return cache.computeIfAbsent("spark_" + hue, k -> buildSpark(hue));
    }

    public Shape sickMarker() {
        return cache.computeIfAbsent("sick", k -> buildSickMarker());
    }

    public Shape crown() {
        return cache.computeIfAbsent("crown", k -> buildCrown());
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
