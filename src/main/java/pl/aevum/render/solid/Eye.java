package pl.aevum.render.solid;

import pl.aevum.render.solid.bake.V;
import pl.aevum.render.solid.bake.View;

/**
 * Where the land is looked at from, and where the light comes from.
 *
 * The painters of people and horses (bake.View) know a view from the other
 * side; their work is made solid and turned, so only what is laid flat before
 * the eye and what is lit has to know this one. RenderAppState.updateCamera
 * has the same way: (-120, 160, -120) from what is looked at.
 */
final class Eye {

    /** Toward the eye, right on the screen and up it. */
    static final float TX = -0.51450f, TY = 0.68599f, TZ = -0.51450f, RX = -0.70710678f, RZ = 0.70710678f, UX = 0.48507f, UY = 0.72761f, UZ = 0.48507f;

    /** Toward the sun as the ground is painted: high, from the upper left. */
    static final V SUN = new V(-View.SUN.x, View.SUN.y, -View.SUN.z);

    private Eye() {
    }
}
