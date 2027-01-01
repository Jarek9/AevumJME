package pl.aevum.sim;

import com.jme3.math.ColorRGBA;

/**
 * Parametry gatunków. size = skala wizualna, speed = kafle/s, vision = zasięg,
 * maxAge = sek.
 */
public enum Species {
    //    dieta            size  speed color                vision maxAge reproThr turnRate
    HARE(Diet.HERBIVORE, 0.55, 2.0, web("#b8a07a"), 5.0, 800, 6.0, 5.0),
    DEER(Diet.HERBIVORE, 0.95, 1.6, web("#9c6b3f"), 10.0, 1700, 8.0, 3.0),
    SHEEP(Diet.HERBIVORE, 0.80, 1.1, web("#e6e0d4"), 20.0, 1700, 7.0, 2.5),
    WOLF(Diet.CARNIVORE, 0.95, 4.0, web("#5a5550"), 30.0, 4500, 9.0, 7.0);

    public enum Diet {
        HERBIVORE, CARNIVORE
    }

    public final Diet diet;
    public final double size;
    public final double speed;
    public final ColorRGBA color;
    public final double vision;
    public final double maxAge;
    public final double reproThreshold;
    public final double turnRate;

    Species(Diet diet, double size, double speed, ColorRGBA color,
            double vision, double maxAge, double reproThreshold, double turnRate) {
        this.diet = diet;
        this.size = size;
        this.speed = speed;
        this.color = color;
        this.vision = vision;
        this.maxAge = maxAge;
        this.reproThreshold = reproThreshold;
        this.turnRate = turnRate;
    }

    private static ColorRGBA web(String hex) {
        // Szybka konwersja HEX -> RGB przez wbudowaną klasę awt
        java.awt.Color c = java.awt.Color.decode(hex);
        return new ColorRGBA(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1.0f);
    }
}
