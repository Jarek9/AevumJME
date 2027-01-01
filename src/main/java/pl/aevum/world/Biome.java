package pl.aevum.world;

import com.jme3.math.ColorRGBA;

/** Bazowe kolory gruntu. Zieleń dokłada dynamiczna trawa, więc grunt jest stonowany. */
public enum Biome {
    DEEP_WATER(web("#16324f")),
    WATER     (web("#2a5f86")),
    SAND      (web("#d8c089")),
    GRASS     (web("#6f7b4d")),
    FOREST    (web("#5d6b3f")),
    HILL      (web("#837a64")),
    MOUNTAIN  (web("#6d6d6d")),
    SNOW      (web("#e9eef3"));

    public final ColorRGBA color;

    Biome(ColorRGBA color) {
        this.color = color;
    }
    
    private static ColorRGBA web(String hex) {
        // Szybka konwersja HEX -> RGB przez wbudowaną klasę awt
        java.awt.Color c = java.awt.Color.decode(hex);
        return new ColorRGBA(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f, 1.0f);
    }
}
