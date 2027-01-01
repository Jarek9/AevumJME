package pl.aevum.ui;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.shape.Quad;
import com.jme3.util.BufferUtils;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The title, cast in cold metal, with the snow of one more winter lying on
 * its letters. Worked out at the size it is shown at; the snow lies a little
 * otherwise each time.
 */
public final class TitleBanner {

    private static final Color TOP = new Color(226, 240, 250), LOW = new Color(70, 118, 166), RIM = new Color(8, 16, 28);

    private TitleBanner() {
    }

    /**
     * @param text      capitals, and '|' for a line break
     * @param capHeight how high they are, in pixels
     * @return centred on its own origin
     */
    public static Geometry build(AssetManager am, String text, float capHeight, long seed) {
        BufferedImage img = paint(text, capHeight, seed);
        int w = img.getWidth(), h = img.getHeight();
        Geometry g = new Geometry("title-banner", new Quad(w, h));
        g.getMesh().getBuffer(VertexBuffer.Type.Position).updateData(BufferUtils.createFloatBuffer(
                -w / 2f, -h / 2f, 0f, w / 2f, -h / 2f, 0f, w / 2f, h / 2f, 0f, -w / 2f, h / 2f, 0f));
        g.getMesh().updateBound();
        Material mat = new Material(am, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setTexture("ColorMap", Skin.texture(img));
        mat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        g.setMaterial(mat);
        return g;
    }

    static BufferedImage paint(String text, float capHeight, long seed) {
        // Forty-four units to a capital: its stems are then some six across, which the light takes best.
        double unit = capHeight / 44.0;
        Font face = Type.face().deriveFont(Font.BOLD, 60f);
        FontRenderContext ctx = new FontRenderContext(null, true, true);
        double cap = face.createGlyphVector(ctx, "E").getVisualBounds().getHeight();
        face = face.deriveFont((float) (60.0 * 44.0 / cap));
        String[] lines = text.split("\\|");
        GeneralPath[] set = new GeneralPath[lines.length];
        double widest = 0;
        for (int i = 0; i < lines.length; i++) {
            GlyphVector v = face.createGlyphVector(ctx, lines[i]);
            set[i] = new GeneralPath();
            for (int k = 0; k < v.getNumGlyphs(); k++) {
                // Set wide, as an inscription is.
                set[i].append(AffineTransform.getTranslateInstance(k * 5.5, 0).createTransformedShape(v.getGlyphOutline(k)), false);
            }
            widest = Math.max(widest, set[i].getBounds2D().getWidth());
        }
        double margin = 14, wide = widest + margin * 2, tall = lines.length * 64 - 20 + 24 + margin * 2, cx = wide / 2;
        GeneralPath all = new GeneralPath(), rule = new GeneralPath();
        for (int i = 0; i < lines.length; i++) {
            Rectangle2D b = set[i].getBounds2D();
            all.append(AffineTransform.getTranslateInstance(cx - b.getCenterX(), margin + 44 + i * 64).createTransformedShape(set[i]), false);
        }
        // Under them a line drawn out to nothing at both ends, parted by a flake.
        double sy = margin + lines.length * 64 - 20 + 14, half = widest * 0.42;
        for (int e = -1; e <= 1; e += 2) {
            rule.moveTo(cx + e * 20, sy - 1.7);
            rule.lineTo(cx + e * half, sy - 0.2);
            rule.lineTo(cx + e * half, sy + 0.2);
            rule.lineTo(cx + e * 20, sy + 1.7);
            rule.closePath();
        }
        BasicStroke twig = new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        for (int k = 0; k < 6; k++) {
            double a = Math.PI / 6 + k * Math.PI / 3, ux = Math.cos(a), uy = Math.sin(a);
            rule.append(twig.createStrokedShape(new Line2D.Double(cx, sy, cx + ux * 11, sy + uy * 11)), false);
            for (int e = -1; e <= 1; e += 2) {
                double b = a + e * 0.9;
                rule.append(twig.createStrokedShape(new Line2D.Double(cx + ux * 6, sy + uy * 6, cx + ux * 6 + Math.cos(b) * 4.2, sy + uy * 6 + Math.sin(b) * 4.2)), false);
            }
        }
        rule.setWindingRule(GeneralPath.WIND_NON_ZERO);
        int pw = (int) Math.ceil(wide * unit), ph = (int) Math.ceil(tall * unit);
        BufferedImage img = Relief.strike((g, grow) -> {
            if (grow > 0f) {
                g.setStroke(new BasicStroke(grow * 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(all);
                g.draw(rule);
                g.fill(all);
                g.fill(rule);
                return;
            }
            for (int i = 0; i < lines.length; i++) {
                Shape clip = g.getClip();
                g.clip(new Rectangle2D.Double(0, margin + i * 64 - 8, wide, 64));
                g.setPaint(new LinearGradientPaint(0f, (float) (margin + i * 64), 0f, (float) (margin + i * 64 + 44), new float[]{0f, 0.48f, 0.52f, 1f},
                        new Color[]{TOP, blend(TOP, LOW, 0.45f), blend(TOP, LOW, 0.72f), blend(TOP, LOW, 0.95f)}));
                g.fill(all);
                g.setClip(clip);
            }
            g.setColor(new Color(206, 222, 236));
            g.fill(rule);
        }, pw, ph, unit, pw > 1400 ? 2 : 3, TOP, RIM, 2.6f);
        snow(img, all, unit, seed);
        return img;
    }

    /** Snow on whatever of the letters looks up: heaped in the middle of each ledge, thin at its ends. */
    private static void snow(BufferedImage img, Shape letters, double unit, long seed) {
        int w = img.getWidth(), h = img.getHeight();
        BufferedImage in = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = in.createGraphics();
        g.scale(unit, unit);
        g.setColor(Color.WHITE);
        g.fill(letters);
        g.dispose();
        Random r = new Random(seed);
        Graphics2D on = img.createGraphics();
        on.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (int y = 1; y < h; y++) {
            int from = -1;
            for (int x = 0; x <= w; x++) {
                boolean ledge = x < w && in.getRaster().getSample(x, y, 0) > 127 && in.getRaster().getSample(x, y - 1, 0) <= 127;
                if (ledge && from < 0) {
                    from = x;
                } else if (!ledge && from >= 0) {
                    int long1 = x - from;
                    if (long1 >= Math.max(2, unit * 1.2)) {
                        heap(on, r, from - unit * 0.5, x + unit * 0.5, y, Math.min(unit * 4.2, unit * 1.4 + long1 * 0.16), unit);
                    }
                    from = -1;
                }
            }
        }
        on.dispose();
    }

    private static void heap(Graphics2D g, Random r, double x0, double x1, double y, double high, double unit) {
        int n = Math.max(4, (int) ((x1 - x0) / (unit * 1.6)));
        GeneralPath p = new GeneralPath();
        p.moveTo(x0, y + unit * 0.7);
        for (int k = 0; k <= n; k++) {
            double t = k / (double) n, up = high * Math.pow(Math.sin(Math.PI * Math.min(1, Math.max(0, t))), 0.45) * (0.72 + 0.4 * r.nextDouble());
            p.lineTo(x0 + (x1 - x0) * t, y - up);
        }
        for (int k = n; k >= 0; k--) {
            // It hangs over here and there.
            double t = k / (double) n;
            p.lineTo(x0 + (x1 - x0) * t, y + unit * (0.5 + 1.7 * r.nextDouble() * Math.sin(Math.PI * t)));
        }
        p.closePath();
        Shape soft = new BasicStroke((float) (unit * 0.9), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(p);
        g.setPaint(new GradientPaint(0f, (float) (y - high), new Color(255, 255, 255), 0f, (float) (y + unit * 1.6), new Color(178, 204, 232)));
        g.fill(soft);
        g.fill(p);
    }

    private static Color blend(Color a, Color b, float k) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * k), Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k));
    }
}
