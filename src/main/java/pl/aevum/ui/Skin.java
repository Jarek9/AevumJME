package pl.aevum.ui;

import com.jme3.asset.AssetManager;
import com.jme3.math.ColorRGBA;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Command;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.VAlignment;
import com.simsilica.lemur.component.TbtQuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.Styles;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * How the interface looks: dark boards in a thin gilt frame, buttons with a
 * bevel, bone-coloured letters of a book face. All of it is painted in code
 * at the size it is shown at; nothing is read from a file.
 */
public final class Skin {

    public static final String NAME = "aow";

    public static final ColorRGBA TEXT = new ColorRGBA(0.90f, 0.85f, 0.72f, 1f);
    public static final ColorRGBA TEXT_HOT = new ColorRGBA(1f, 0.97f, 0.84f, 1f);
    private static final ColorRGBA FACE = new ColorRGBA(0.27f, 0.205f, 0.135f, 0.96f), FACE_HOT = new ColorRGBA(0.47f, 0.34f, 0.17f, 1f);
    private static final ColorRGBA STRIP = new ColorRGBA(0.17f, 0.135f, 0.095f, 0.95f);

    /** Size the two are painted at and the corners that are never stretched. */
    private static final int TILE = 40, CORNER = 6;
    private static final int BOARD = 128, RIM = 30;

    private static Texture2D bevel, frame, board;

    private Skin() {
    }

    /** Makes it the style of everything that is made from now on. */
    public static void install(AssetManager assets) {
        Type.install(assets);
        Styles styles = GuiGlobals.getInstance().getStyles();
        Attributes label = styles.getSelector(Label.ELEMENT_ID, NAME);
        label.set("color", TEXT);
        label.set("fontSize", 16f);
        label.set("insets", new Insets3f(3f, 8f, 3f, 8f));
        Attributes button = styles.getSelector(Button.ELEMENT_ID, NAME);
        button.set("background", face());
        button.set("color", TEXT);
        button.set("highlightColor", TEXT_HOT);
        button.set("focusColor", TEXT_HOT);
        button.set("fontSize", 16f);
        button.set("insets", new Insets3f(2f, 3f, 2f, 3f));
        button.set("textVAlignment", VAlignment.Center);
        Map<Button.ButtonAction, List<Command<Button>>> moved = new HashMap<>();
        moved.put(Button.ButtonAction.HighlightOn, List.of(b -> tint(b, FACE_HOT, 1f)));
        moved.put(Button.ButtonAction.HighlightOff, List.of(b -> tint(b, FACE, 1f)));
        moved.put(Button.ButtonAction.Down, List.of(b -> tint(b, FACE_HOT, 0.72f)));
        moved.put(Button.ButtonAction.Up, List.of(b -> tint(b, b.isHighlightOn() ? FACE_HOT : FACE, 1f)));
        button.set("buttonCommands", moved);
        letters();
        // Boxes within boxes show nothing of themselves; a panel is given its frame by hand.
        styles.getSelector(Container.ELEMENT_ID, NAME);
        styles.setDefaultStyle(NAME);
    }

    /** The usual letters, in the size that goes with the scale of the interface. */
    public static void letters() {
        int px = Math.round(16f * Scale.now());
        com.jme3.font.BitmapFont letters = Type.at(px);
        Attributes label = GuiGlobals.getInstance().getStyles().getSelector(Label.ELEMENT_ID, NAME);
        if (letters != null) {
            label.set("font", letters);
            label.set("fontSize", px / Scale.now());
        }
    }

    private static void tint(Button b, ColorRGBA hue, float k) {
        if (b.getBackground() instanceof TbtQuadBackgroundComponent && b.isEnabled()) {
            ((TbtQuadBackgroundComponent) b.getBackground()).setColor(new ColorRGBA(hue.r * k * 1.35f, hue.g * k * 1.35f, hue.b * k * 1.35f, hue.a));
        }
    }

    /** The face of a button. */
    private static TbtQuadBackgroundComponent face() {
        return bevelled(FACE, 9f, 4f);
    }

    /** The strip a heading stands on. */
    public static TbtQuadBackgroundComponent strip() {
        return bevelled(STRIP, 8f, 3f);
    }

    private static TbtQuadBackgroundComponent bevelled(ColorRGBA c, float aside, float above) {
        if (bevel == null) {
            bevel = texture(button());
        }
        TbtQuadBackgroundComponent b = sliced(bevel, CORNER, TILE);
        b.setMargin(aside, above);
        b.setColor(new ColorRGBA(c.r * 1.35f, c.g * 1.35f, c.b * 1.35f, c.a));
        return b;
    }

    /** A dark panel within a thin gilt frame. */
    public static TbtQuadBackgroundComponent panel() {
        if (frame == null) {
            frame = texture(border());
        }
        TbtQuadBackgroundComponent b = sliced(frame, CORNER, TILE);
        b.setMargin(7f, 6f);
        b.setColor(new ColorRGBA(1f, 1f, 1f, 0.94f));
        return b;
    }

    /** Dark oak in an iron-studded rim, for what stands by itself in the middle of the screen. */
    public static TbtQuadBackgroundComponent board() {
        if (board == null) {
            board = texture(paint(1f));
        }
        TbtQuadBackgroundComponent b = sliced(board, RIM, BOARD);
        b.setMargin(RIM - 6f, RIM - 8f);
        return b;
    }

    private static TbtQuadBackgroundComponent sliced(Texture2D t, int corner, int size) {
        return TbtQuadBackgroundComponent.create(t, 1f, corner, corner, size - corner, size - corner, 0.01f, false);
    }

    /** What has been painted, for the card. */
    static Texture2D texture(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        ByteBuffer b = BufferUtils.createByteBuffer(w * h * 4);
        int[] row = new int[w];
        for (int y = h - 1; y >= 0; y--) {
            img.getRGB(0, y, w, 1, row, 0, w);
            for (int c : row) {
                b.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
            }
        }
        b.flip();
        Texture2D t = new Texture2D(new Image(Image.Format.RGBA8, w, h, b, ColorSpace.sRGB));
        t.setMagFilter(Texture.MagFilter.Bilinear);
        t.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        t.setWrap(Texture.WrapMode.EdgeClamp);
        return t;
    }

    // ------------------------------------------------------------ the painting

    /** A button: a dark line round it, light along the top, a gentle fall of shade down the face. Grey, so that any colour tints it. */
    private static BufferedImage button() {
        return Relief.fine(TILE, TILE, g -> {
            float n = TILE;
            g.setColor(new Color(16, 14, 12, 235));
            g.fill(new RoundRectangle2D.Float(0, 0, n, n, 7, 7));
            g.setPaint(new GradientPaint(0, 1, new Color(248, 248, 248), 0, n - 1, new Color(168, 168, 168)));
            g.fill(new RoundRectangle2D.Float(1, 1, n - 2, n - 2, 6, 6));
            g.setPaint(new GradientPaint(0, 2, new Color(238, 238, 238), 0, n - 2, new Color(176, 176, 176)));
            g.fill(new RoundRectangle2D.Float(2, 2, n - 4, n - 4, 5, 5));
            g.setStroke(new BasicStroke(1f));
            g.setColor(new Color(255, 255, 255, 170));
            g.draw(new Line2D.Float(4, 1.5f, n - 4, 1.5f));
            g.setColor(new Color(70, 70, 70, 190));
            g.draw(new Line2D.Float(4, n - 1.5f, n - 4, n - 1.5f));
        });
    }

    private static BufferedImage border() {
        return Relief.fine(TILE, TILE, g -> {
            float n = TILE;
            g.setColor(new Color(19, 16, 13));
            g.fill(new RoundRectangle2D.Float(0, 0, n, n, 6, 6));
            g.setStroke(new BasicStroke(1f));
            g.setPaint(new GradientPaint(0, 0, new Color(196, 160, 96), 0, n, new Color(112, 84, 44)));
            g.draw(new RoundRectangle2D.Float(1.5f, 1.5f, n - 3, n - 3, 5, 5));
            g.setColor(new Color(56, 45, 31));
            g.draw(new RoundRectangle2D.Float(3.5f, 3.5f, n - 7, n - 7, 3, 3));
        });
    }

    /** @param scale how much larger than on a full HD screen */
    private static BufferedImage paint(float scale) {
        int px = Math.round(BOARD * scale);
        BufferedImage img = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(px / (double) BOARD, px / (double) BOARD);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(7);

        // Rim: a dark rounded frame.
        g.setColor(new Color(36, 22, 12, 240));
        g.fill(new RoundRectangle2D.Float(1, 1, BOARD - 2, BOARD - 2, 22, 22));
        // Planks inside it, lit from above.
        int in = 9;
        g.setPaint(new GradientPaint(0, in, new Color(92, 60, 34, 236), 0, BOARD - in, new Color(58, 36, 20, 236)));
        g.fill(new RoundRectangle2D.Float(in, in, BOARD - 2 * in, BOARD - 2 * in, 12, 12));
        // Grain: long faint strokes, darker and lighter.
        for (int k = 0; k < 60; k++) {
            float y = in + 2 + r.nextFloat() * (BOARD - 2 * in - 4);
            g.setColor(r.nextBoolean() ? new Color(40, 24, 12, 40) : new Color(140, 100, 60, 26));
            g.setStroke(new BasicStroke(0.8f + r.nextFloat()));
            g.draw(new Line2D.Float(in + 2, y, BOARD - in - 2, y + (r.nextFloat() - 0.5f) * 3f));
        }
        // The rim is planed off to the planks: light along its outer edge, a dark step inside.
        g.setStroke(new BasicStroke(1f));
        g.setPaint(new GradientPaint(0, 2, new Color(150, 108, 66, 200), 0, BOARD - 2, new Color(20, 12, 6, 200)));
        g.draw(new RoundRectangle2D.Float(2, 2, BOARD - 4, BOARD - 4, 20, 20));
        g.setPaint(new GradientPaint(0, in, new Color(10, 6, 3, 220), 0, BOARD - in, new Color(128, 90, 54, 160)));
        g.draw(new RoundRectangle2D.Float(in - 0.5f, in - 0.5f, BOARD - 2 * in + 1, BOARD - 2 * in + 1, 13, 13));
        // Gilt rule inside the rim: a rounded wire, with its shade under it.
        float at0 = in + 6, wide = BOARD - 2 * at0;
        g.setStroke(new BasicStroke(3.4f));
        g.setColor(new Color(20, 12, 6, 130));
        g.draw(new RoundRectangle2D.Float(at0 + 0.5f, at0 + 0.9f, wide, wide, 8, 8));
        g.setStroke(new BasicStroke(2f));
        g.setPaint(new GradientPaint(0, at0, new Color(240, 200, 116, 235), 0, BOARD - at0, new Color(176, 128, 56, 235)));
        g.draw(new RoundRectangle2D.Float(at0, at0, wide, wide, 8, 8));
        g.setStroke(new BasicStroke(0.6f));
        g.setColor(new Color(255, 240, 190, 170));
        g.draw(new RoundRectangle2D.Float(at0 - 0.5f, at0 - 0.5f, wide, wide, 8, 8));
        // Iron studs at the corners.
        float[] at = {in + 1.5f, BOARD - in - 8.5f};
        for (float x : at) {
            for (float y : at) {
                g.setColor(new Color(20, 14, 10));
                g.fill(new Ellipse2D.Float(x - 1, y - 1, 9, 9));
                g.setPaint(new java.awt.RadialGradientPaint(x + 2.2f, y + 2f, 6f, new float[]{0f, 0.35f, 1f},
                        new Color[]{new Color(236, 230, 216), new Color(158, 148, 134), new Color(52, 46, 42)}));
                g.fill(new Ellipse2D.Float(x, y, 7, 7));
            }
        }
        g.dispose();
        return img;
    }
}
