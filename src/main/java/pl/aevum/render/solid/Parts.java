package pl.aevum.render.solid;

/** What a house is put together of; see Joinery.mesh. */
final class Parts {

    static final int WALLS = 0, PROPS = 1, ROOF = 2, DOOR = 3, ICE = 4, RAFTERS = 5, CHARRED = 6, SHELL = 7, RUIN = 8, SCAFFOLD = 9, SHUTTERS = 10, OTHER = 11, PART = 20, SHUT = 40, FAR = 60, FAR_RUIN = 61;
    static final int PIECES = 8, STEPS = 4;

    private Parts() {
    }

    static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }
}
