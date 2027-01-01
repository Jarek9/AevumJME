package pl.aevum.render.solid;

/** One number out of a place: the same every time, and nothing like its neighbour's. */
final class Hash {

    private Hash() {
    }

    static float of(float a, float b, int k) {
        double s = Math.sin(a * 12.9898 + b * 78.233 + k * 37.719) * 43758.5453;
        return (float) (s - Math.floor(s)) * 0.98f + 0.01f;
    }
}
