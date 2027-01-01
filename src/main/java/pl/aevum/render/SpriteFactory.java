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

    public Shape sickMarker() {
        return cache.computeIfAbsent("sick", k -> buildSickMarker());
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

}
