package pl.aevum.world;

/** Statyczny teren + jakość gleby + dynamiczna, odnawialna trawa. */
public class World implements java.io.Serializable {
    private static final long serialVersionUID = 1L;

    private static final double GRASS_GROWTH = 0.06; // tempo odrastania trawy/s (skalowane glebą)

    private final int width;
    private final int height;
    private final long seed;
    private final Biome[][] biomes;
    private final double[][] elevation;
    private final double[][] soil;   // jakość gleby 0..1 = pojemność trawy
    private final double[][] grass;  // aktualna ilość trawy 0..soil
    private final double seaLevel;   // przesuniecie progow wody (0 = klasyczne wybrzeza; 0.12 = archipelag)
    
    /** Czy biom utrzymuje trawe (a wiec i wypas). Piasek/skala/woda - nie. */
    private boolean isGrassland(Biome b) { return b == Biome.GRASS || b == Biome.FOREST; }

    public World(int width, int height, long seed) {
        this(width, height, seed, 0.0);
    }

    /** seaLevel podnosi progi wody w classify - wyzsza woda = mapa archipelagowa. */
    public World(int width, int height, long seed, double seaLevel) {
        this.width = width;
        this.height = height;
        this.seed = seed;
        this.seaLevel = seaLevel;
        this.biomes = new Biome[width][height];
        this.elevation = new double[width][height];
        this.soil = new double[width][height];
        this.grass = new double[width][height];
        generate();
    }

    private void generate() {
        Noise elev = new Noise(seed);
        Noise moist = new Noise(seed ^ 0x9E3779B97F4A7C15L);
        double scale = 0.012;

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                double e = elev.fbm(x * scale, y * scale, 5, 0.5, 2.0);

                double nx = x / (double) width * 2 - 1;
                double ny = y / (double) height * 2 - 1;
                double d = Math.min(1.0, Math.sqrt(nx * nx + ny * ny));
                e = e - Math.pow(d, 3.0) * 0.5;
                e = Math.max(0.0, Math.min(1.0, e));

                double m = moist.fbm((x + 1000) * scale * 1.7,
                                     (y + 1000) * scale * 1.7, 3, 0.5, 2.0);

                elevation[x][y] = e;
                Biome b = classify(e, m);
                biomes[x][y] = b;

                double s = soilFor(b);
                soil[x][y] = s;
                grass[x][y] = isGrassland(b) ? s * (0.3 + 0.7 * hash(seed, x, y, 5)) : 0;
            }
        }
    }

    private Biome classify(double e, double m) {
        if (e < 0.30 + seaLevel) return Biome.DEEP_WATER;
        if (e < 0.37 + seaLevel) return Biome.WATER;
        if (e < 0.41 + seaLevel) return Biome.SAND;
        if (e < 0.62) return m > 0.55 ? Biome.FOREST : Biome.GRASS;
        if (e < 0.75) return Biome.HILL;
        if (e < 0.85) return Biome.MOUNTAIN;
        return Biome.SNOW;
    }

    /** Jakość gruntu: gleba > piasek > skała; woda/śnieg = 0 (nic nie rośnie). */
    private double soilFor(Biome b) {
        return switch (b) {
            case GRASS, FOREST -> 1.0;
            case SAND -> 0.35;
            case HILL -> 0.25;
            default -> 0.0;
        };
    }

    /** Trawa odrasta do pojemności gleby; szybciej na żyznym gruncie. */
    public void updateGrass(double dt) {
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                double cap = soil[x][y];
                if (cap <= 0 || !isGrassland(biomes[x][y])) continue; // trawa odrasta tylko na zielonych biomach
                double g = grass[x][y];
                if (g < cap) {
                    g += GRASS_GROWTH * cap * dt;
                    grass[x][y] = Math.min(cap, g);
                }
            }
        }
    }

    /** Roślinożerca zjada trawę z kafla; zwraca ile faktycznie zjadł. */
    public double eatGrass(int x, int y, double amount) {
        if (!inBounds(x, y)) return 0;
        double eaten = Math.min(amount, grass[x][y]);
        grass[x][y] -= eaten;
        return eaten;
    }

    /** Szuka w promieniu kafla z trawą (do szukania pożywienia). */
    public int[] findGrass(int cx, int cy, int radius) {
        // OBWOD pierscienia zamiast kwadratu z filtrem: O(r^2) zamiast O(r^3)
        for (int r = 1; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                int[] h = grassSpot(cx + dx, cy - r);
                if (h != null) return h;
                h = grassSpot(cx + dx, cy + r);
                if (h != null) return h;
            }
            for (int dy = -r + 1; dy <= r - 1; dy++) {
                int[] h = grassSpot(cx - r, cy + dy);
                if (h != null) return h;
                h = grassSpot(cx + r, cy + dy);
                if (h != null) return h;
            }
        }
        return null;
    }
    
    private int[] grassSpot(int x, int y) {
        return (inBounds(x, y) && isWalkable(x, y) && grass[x][y] > 0.25) ? new int[]{x, y} : null;
    }

    public boolean isWalkable(int x, int y) {
        Biome b = biomes[x][y];
        return b == Biome.SAND || b == Biome.GRASS || b == Biome.FOREST || b == Biome.HILL;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    public boolean isWater(int x, int y) {
        Biome b = biomes[x][y];
        return b == Biome.WATER || b == Biome.DEEP_WATER;
    }

    public int getWidth()  { return width; }
    public int getHeight() { return height; }
    public long getSeed()  { return seed; }
    public Biome biomeAt(int x, int y)      { return biomes[x][y]; }
    public double elevationAt(int x, int y) { return elevation[x][y]; }
    public double soilAt(int x, int y)      { return soil[x][y]; }
    public double grassAt(int x, int y)     { return grass[x][y]; }

    public static double hash(long seed, int x, int y, int salt) {
        long h = seed + 0x9E3779B97F4A7C15L;
        h ^= (long) x * 0x9E3779B97F4A7C15L;
        h ^= (long) y * 0xC2B2AE3D27D4EB4FL;
        h ^= (long) salt * 0x165667B19E3779F9L;
        h ^= (h >>> 30); h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27); h *= 0x94D049BB133111EBL;
        h ^= (h >>> 31);
        return ((h >>> 11) & 0x1FFFFFFFFFFFFFL) / (double) (1L << 53);
    }
    
    /** Pedzel terenu: ustawia biom + REPREZENTATYWNA elewacje (inaczej woda/gory sie nie renderuja). */
    public void setBiome(int x, int y, Biome b) {
        if (!inBounds(x, y)) return;
        biomes[x][y] = b;
        elevation[x][y] = repElevation(b);
        soil[x][y] = soilFor(b);
        grass[x][y] = isGrassland(b) ? soil[x][y] * 0.5 : 0;
    }

    private double repElevation(Biome b) {   // srodek pasm z classify()
        return switch (b) {
            case DEEP_WATER -> 0.20;
            case WATER      -> 0.34;
            case SAND       -> 0.39;
            case GRASS, FOREST -> 0.50;
            case HILL       -> 0.68;
            case MOUNTAIN   -> 0.80;
            case SNOW       -> 0.90;
        };
    }
}
