#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Clouds.glsllib"

// Wood as a carpenter would know it: sawn planks with their grain, knots and
// nails, logs in their bark, end grain in rings, piles green and black at the
// water. All of it is worked out per pixel, so it stays sharp at any zoom.

uniform vec4 m_Tint;
uniform float m_Time;
uniform float m_Clouds;
uniform float m_Mist;
uniform vec2 m_Air;
uniform float m_Snow;
uniform float m_Wet;
uniform float m_Blaze;
uniform vec3 m_Sun;
uniform vec4 m_Fires[8];
uniform int m_FireCount;

varying vec3 worldPos;
varying vec3 normal;
varying vec4 grain;
varying vec4 look;
varying vec3 standing;
// Of each one by itself: the colour of its cloth and whether it has one; how much of it is there, snow on it, how bright it glows.
varying vec4 livery;
varying vec3 own1;
varying float lofty;

#import "Shaders/Shaded.glsllib"
#import "Shaders/Hollows.glsllib"

uniform vec3 m_SunTone;
uniform vec3 m_SkyTone;

float speck(float at, float wide) {
    return 1.0 - smoothstep(wide * 0.6, wide, at);
}

void main() {
    // A screen-door, as for the sprites.
    if (own1.x < fract(sin(dot(floor(gl_FragCoord.xy), vec2(12.9898, 78.233))) * 43758.5453)) {
        discard;
    }
    float kind = floor(grain.z + 0.001), own = fract(grain.z + 0.001);
    float u = grain.x, v = grain.y, over = grain.w;
    vec3 n = normalize(normal);
    // Cloth has two sides: the one that is seen is the one that is lit.
    n = dot(n, vec3(-0.5145, 0.6860, -0.5145)) < 0.0 ? -n : n;
    vec3 rgb = look.rgb;
    float worn = look.a;
    // Doors and shutters of a village are in its own colour, rubbed off here and there.
    float painted = worn < -0.5 && kind < 28.5 ? livery.a > 0.01 ? 1.0 : 0.5 : 0.0;
    worn = painted > 0.0 ? 0.0 : worn;
    // From far off the fine lines would only glitter.
    float fine = 1.0 - smoothstep(0.03, 0.10, length(fwidth(worldPos)));
    float seam = 1.0, mossy = 0.0, live = 0.0, shine = 0.0;
    vec2 g = vec2(u * 1.7 + own * 91.0, v * 5.0 + own * 37.0);
    float lamp = 0.0;
    if (kind > 59.5) {
        // A window: dark glass by day, the light of the hearth in it by night.
        rgb = vec3(0.045, 0.060, 0.070) * (0.8 + 0.5 * cnoise(vec2(u, v) * 6.0));
        float bar = max(speck(abs(u), 0.10), speck(abs(v), 0.10));
        lamp = own1.z * (1.0 - 0.85 * bar) * (0.85 + 0.15 * sin(m_Time * 2.3 + own * 40.0)) * (1.15 - 0.45 * length(vec2(u, v)));
        rgb = mix(rgb, vec3(0.10, 0.075, 0.05), bar);
        worn = 0.0;
    } else if (kind < 0.5) {
        // Sawn: long lines bent round a knot here and there.
        vec2 cell = vec2(floor(u * 1.1 + own * 17.0), own * 53.0);
        vec2 knot = vec2((cell.x + 0.25 + 0.5 * chash(cell) - own * 17.0) / 1.1, -0.6 + 1.2 * chash(cell + 3.7));
        float there = step(0.62, chash(cell + 9.1));
        vec2 off = vec2((u - knot.x) * 5.5, (v - knot.y) * 1.9);
        float near = there * exp(-dot(off, off) * 1.6);
        float lines = v * 6.5 + cnoise(vec2(g.x * 0.9, v * 1.6 + own * 19.0)) * 3.2 + near * 3.0;
        float band = 0.5 + 0.5 * sin(lines * 3.1416);
        rgb *= 1.0 + ((band - 0.5) * 0.34 + (cnoise(vec2(g.x * 9.0, v * 26.0 + own * 11.0)) - 0.5) * 0.22) * fine;
        rgb = mix(rgb, rgb * vec3(0.42, 0.34, 0.28), there * speck(length(off), 0.62) * (0.7 + 0.3 * band));
        // Split at the ends, dark in the gaps between.
        float split = speck(abs(v - 0.35 + own * 0.7 + 0.1 * sin(u * 7.0)), 0.07) * smoothstep(0.72, 1.15, abs(u) + 0.25 * own);
        rgb *= 1.0 - 0.60 * split * fine;
        seam = 1.0 - 0.55 * smoothstep(0.80, 1.0, abs(v));
        // Two nails over each beam, weeping rust.
        vec2 nail = vec2(abs(abs(u) - 0.95), abs(abs(v) - 0.42) * 0.14);
        float head = speck(length(nail), 0.030);
        rgb = mix(rgb, vec3(0.055, 0.045, 0.042), head * step(0.1, worn));
        rgb = mix(rgb, vec3(0.16, 0.065, 0.025), 0.35 * speck(length(nail * vec2(0.45, 1.0)), 0.055) * (1.0 - head) * step(0.1, worn));
        // Feet down the middle and wheels either side have rubbed it pale and hollow.
        float tread = worn * (0.55 * exp(-u * u * 5.0) + exp(-pow((abs(u) - 0.55) * 6.5, 2.0))) * (0.65 + 0.5 * cnoise(worldPos.xz * 3.1));
        rgb = mix(rgb, rgb * 1.15 + vec3(0.050, 0.042, 0.032), min(1.0, tread) * 0.75);
        mossy = (1.0 - min(1.0, tread * 2.0)) * smoothstep(0.75, 1.25, abs(u)) * 0.55;
    } else if (kind < 1.5) {
        // In the bark: furrowed along, with bare patches rubbed or fallen off it.
        float furrow = cnoise(vec2(u * 2.6 + own * 70.0, v * 34.0 + 2.0 * cnoise(g)));
        float plate = cnoise(vec2(u * 7.0 + own * 31.0, v * 15.0));
        float bare = smoothstep(0.50, 0.62, cnoise(vec2(u * 1.3 + own * 47.0, v * 3.0)) + worn * 0.45 * n.y * exp(-u * u * 1.1));
        vec3 bark = rgb * (0.40 + 0.75 * furrow) * (0.8 + 0.4 * plate);
        vec3 wood = rgb * vec3(1.45, 1.32, 1.12) * (0.86 + 0.28 * cnoise(vec2(u * 1.8 + own * 9.0, v * 60.0)));
        rgb = mix(mix(rgb, bark, fine), wood, bare);
        mossy = (1.0 - bare) * (0.40 + 0.60 * smoothstep(0.55, 1.15, abs(u))) * (1.0 - worn * 0.5);
    } else if (kind < 2.5) {
        // A pile: smooth, checked by the sun, and what the river does to it.
        float check = speck(abs(cnoise(vec2(u * 1.2 + own * 60.0, v * 22.0)) - 0.5), 0.06);
        rgb *= (0.84 + 0.32 * cnoise(vec2(u * 2.0 + own * 13.0, v * 40.0))) * (1.0 - 0.5 * check * fine);
        float ragged = over + (cnoise(vec2(v * 9.0, own * 77.0)) - 0.5) * 0.30;
        rgb *= mix(0.42, 1.0, smoothstep(0.10, 0.75, ragged));
        rgb = mix(rgb, vec3(0.075, 0.115, 0.042) * (0.7 + 0.7 * cnoise(vec2(u * 16.0, v * 30.0))), 0.85 * (1.0 - smoothstep(0.12, 0.42, ragged)));
        // The highest of last spring's water, as a pale line.
        rgb += vec3(0.05, 0.048, 0.04) * speck(abs(ragged - 0.86), 0.05);
        mossy = 0.35 * smoothstep(0.9, 0.4, over);
    } else if (kind < 3.5) {
        // Sawn across: rings, a dark rim of bark, cracks running to the heart.
        float r = length(vec2(u, v));
        float rings = 0.5 + 0.5 * sin((r + 0.05 * cnoise(vec2(u, v) * 3.0 + own * 20.0)) * 34.0);
        float turn = atan(v, u);
        float crack = speck(abs(sin(turn * 1.5 + own * 6.0)) * r, 0.05) * smoothstep(0.1, 0.3, r);
        rgb *= vec3(1.40, 1.28, 1.06) * (0.80 + 0.26 * rings * fine) * (1.0 - 0.6 * crack);
        rgb = mix(rgb, look.rgb * 0.38, smoothstep(0.84, 0.93, r));
    } else if (kind < 4.5) {
        // Rope: strands laid slantwise.
        rgb *= 0.55 + 0.65 * abs(sin((v * 6.2832 * 2.0 + u * 95.0)));
    } else if (kind > 28.5) {
        // What people and their horses wear, and their hair: see render.Sculptor. u goes round a piece and v along it, in their own units.
        float k = 1.0;
        if (kind > 42.5) {
            // Hammered plate.
            k = 1.0 + 0.05 * sin(u * 47.0) * sin(v * 41.0) - 0.20 * step(0.985, sin(u * 23.0 + v * 57.0));
        } else if (kind > 41.5) {
            k = 1.0 + 0.14 * sin(u * 150.0 + 1.8 * sin(v * 7.0)) + 0.05 * sin(v * 31.0);
        } else if (kind > 40.5) {
            // Leather, scuffed and creased.
            k = 1.0 + 0.11 * sin(u * 61.0 + 2.0 * sin(v * 47.0)) + 0.09 * sin(v * 83.0 + u * 29.0);
        } else if (kind > 39.5) {
            float row = floor(v / 0.040), a = u / 0.044 + 0.5 * mod(row, 2.0), x = (fract(a) - 0.5) * 2.0, rim = v / 0.040 - row - 0.55 * (1.0 - x * x);
            k = rim < 0.0 ? 1.12 - 0.12 * abs(x) : rim < 0.16 ? 0.68 : 0.94;
        } else if (kind > 38.5) {
            float tuft = v / 0.060 + 0.35 * sin(u * 60.0);
            k = 0.84 + 0.34 * fract(tuft) + 0.13 * sin(u * 120.0 + 3.0 * floor(tuft));
        } else if (kind > 37.5) {
            // A grey horse: paler rounds set like cobbles.
            float row = floor(v / 0.066), d = 2.0 * length(vec2(fract(u / 0.074 + 0.5 * mod(row, 2.0)) - 0.5, v / 0.066 - row - 0.5));
            k = 1.05 - 0.20 * smoothstep(0.5, 1.0, d) + 0.05 * sin(u * 150.0 + 2.6 * sin(v * 24.0));
        } else if (kind > 36.5) {
            // A short coat, brushed one way.
            k = 1.0 + 0.06 * sin(u * 150.0 + 2.6 * sin(v * 24.0)) + 0.05 * sin(u * 41.0 - v * 19.0 + sin(v * 37.0));
        } else if (kind > 35.5) {
            k = 1.0 + 0.17 * sin(u * 88.0 + 2.4 * sin(v * 51.0)) * sin(v * 93.0 + 2.1 * sin(u * 47.0));
        } else if (kind > 34.5) {
            // Straw and withies, over one and under the next.
            vec2 c = vec2(u / 0.050, v / 0.030), q = fract(c);
            bool above = mod(floor(c.x) + floor(c.y), 2.0) < 0.5;
            float over2 = abs((above ? q.y : q.x) - 0.5) * 2.0;
            k = (above ? 1.16 : 0.90) - 0.42 * over2 * over2;
        } else if (kind > 33.5) {
            // Hair, in locks.
            k = 1.0 + 0.24 * sin(u * 130.0 + 2.2 * sin(v * 22.0)) + 0.10 * sin(v * 60.0 + u * 25.0);
        } else if (kind > 31.5) {
            // Cloth, in soft folds; a lord's is halved down the middle.
            k = 1.0 + 0.10 * sin(u * 34.0 + 1.6 * sin(v * 9.0)) + 0.05 * sin(u * 71.0 - v * 13.0) + 0.05 * (sin(u * 420.0) + sin(v * 420.0)) * (1.0 - smoothstep(0.008, 0.02, length(fwidth(worldPos))));
            k *= kind > 32.5 ? (u > 0.0 ? 1.10 : 0.62) : 1.0;
        } else if (kind > 30.5) {
            // Padded, stitched up and down.
            float a = abs(fract(u / 0.062) - 0.5) * 2.0;
            k = a > 0.80 ? 0.66 : 1.10 - 0.20 * a;
        } else if (kind > 29.5) {
            // Rings, each row over the gaps of the one below.
            float row = floor(v / 0.034);
            vec2 q = vec2(fract(u / 0.044 + 0.5 * mod(row, 2.0)) - 0.5, v / 0.034 - row - 0.5) * 2.0;
            float d = length(q);
            k = d > 1.02 ? 0.50 : d > 0.52 ? 1.34 - 0.26 * q.y : 0.60;
        }
        rgb *= mix(1.0, k, kind > 32.5 && kind < 33.5 ? 1.0 : 1.0 - smoothstep(0.03, 0.075, length(fwidth(worldPos))));
        if (worn > 0.9) {
            live = 0.35;
        }
        if (worn < -0.15 && worn > -0.5) {
            // Of the colour of the village: only its hue is told.
            vec3 hue = clamp(abs(fract(own1.z + vec3(0.0, 0.6667, 0.3333)) * 6.0 - 3.0) - 1.0, 0.0, 1.0);
            rgb *= 0.07 + 0.42 * hue * hue;
        } else {
            rgb = worn < -0.5 ? mix(rgb, rgb * livery.rgb, livery.a) : rgb;
        }
        worn = 0.0;
        shine = over;
    } else if (kind > 15.5) {
        // Daub: laid on by hand, hair cracks in it, splashed brown along the foot; and where a fire has been, black from a height on.
        vec2 q = vec2(u, over);
        float hand = cnoise(q * 2.1 + own * 40.0) * 0.55 + cnoise(q * 6.5 + own * 13.0) * 0.45;
        rgb *= 0.84 + 0.28 * hand;
        float crack = speck(abs(cnoise(q * 3.3 + own * 21.0) - 0.5), 0.012) * smoothstep(0.45, 0.7, cnoise(q * 1.3 + 7.0));
        rgb *= 1.0 - 0.45 * crack * fine;
        rgb = mix(rgb, rgb * vec3(0.62, 0.52, 0.40), 0.75 * (1.0 - smoothstep(0.35, 0.85, over + 0.35 * (hand - 0.5))));
        // Where a piece has dropped off the rods show.
        float gone = smoothstep(0.80, 0.83, cnoise(q * 1.7 + own * 77.0) * 0.8 + cnoise(q * 7.0) * 0.2);
        rgb = mix(rgb, vec3(0.13, 0.085, 0.045) * (0.6 + 0.8 * abs(sin(over * 38.0 + 1.5 * sin(u * 14.0)))), gone);
        rgb *= mix(1.0, 0.10, worn * smoothstep(0.4, 1.7, over + 0.9 * (hand - 0.5)));
        worn = 0.0;
    } else if (kind > 14.5) {
        // A broad leaf: cut out of its strip, a pale rib down the middle and veins going off it.
        float side = abs(v), wide = pow(max(0.0, sin(3.1416 * pow(clamp(u, 0.0, 1.0), 0.72))), 0.7) * (0.93 + 0.07 * sin(u * 34.0 + own * 20.0));
        if (side > max(wide, 0.10 * step(u, 0.3))) {
            discard;
        }
        float vein = 1.0 - smoothstep(0.05, 0.16, abs(fract(u * 5.0 - side * 0.8) - 0.5));
        rgb *= (0.78 + 0.34 * u) * (0.86 + 0.28 * cnoise(vec2(u * 7.0 + own * 30.0, v * 5.0)));
        rgb = mix(rgb, rgb * 1.45 + vec3(0.02, 0.03, 0.01), (0.35 * vein * step(side, wide * 0.85) + 0.8 * (1.0 - smoothstep(0.05, 0.11, side))) * fine);
    } else if (kind > 13.5) {
        // Coals: black crusts drifting over what glows under them; as bright as the piece is told to be.
        float crust = cnoise(worldPos.xz * 9.0 + worldPos.y * 7.0 + own * 40.0) * 0.6 + cnoise(worldPos.xz * 21.0 - worldPos.y * 17.0) * 0.4;
        live = own1.z * worn * (0.25 + 0.95 * smoothstep(0.35, 0.65, crust)) * (0.85 + 0.15 * sin(m_Time * 3.1 + own * 30.0 + crust * 9.0));
        rgb *= 0.7 + 0.6 * crust;
        worn = 0.0;
    } else if (kind > 12.5) {
        // Sailcloth: strips sewn side by side, the weave when seen from close by, washed and weathered.
        float weave = 0.5 + 0.25 * sin(u * 260.0) + 0.25 * sin(v * 260.0);
        rgb *= (0.86 + 0.24 * cnoise(vec2(u * 2.3 + own * 40.0, v * 5.0))) * (1.0 - 0.16 * weave * fine);
        rgb *= 1.0 - 0.38 * speck(abs(fract(u * 2.4 + own) - 0.5), 0.045);
        // A patch here and there.
        vec2 cell = floor(vec2(u * 1.6, v * 3.0) + own * 9.0);
        rgb = mix(rgb, rgb * vec3(0.80, 0.74, 0.66), step(0.86, chash(cell)) * step(length(max(abs(fract(vec2(u * 1.6, v * 3.0) + own * 9.0) - 0.5) - 0.28, 0.0)), 0.02));
    } else if (kind > 11.5) {
        // Water standing in a trough: the sky in it, stirred now and then.
        float stir = cnoise(worldPos.xz * 5.0 + vec2(m_Time * 0.25, -m_Time * 0.18));
        rgb = mix(rgb, vec3(0.42, 0.55, 0.62), 0.25 + 0.45 * smoothstep(0.45, 0.75, stir));
    } else if (kind > 10.5) {
        // Hay and thatch: strands hanging down, combed one way, bleached outside and darker between.
        float round = v * 6.2832;
        // Each straw is thin: from farther off they run together into one smooth coat.
        float dots = fwidth(v) * 620.0;
        float strand = cnoise(vec2(v * 620.0, u * 2.6 + own * 30.0)) * 0.6 + cnoise(vec2(v * 1150.0 + 7.0, u * 5.0)) * 0.4;
        strand = mix(strand, 0.5, smoothstep(0.35, 1.1, dots));
        // Laid in bundles side by side.
        float bundle = cnoise(vec2(v * 105.0 + 0.5 * sin(u * 4.0), u * 0.9 + own * 9.0));
        bundle = mix(bundle, 0.5, smoothstep(0.5, 1.4, fwidth(v) * 105.0));
        // And a dark seam where one bundle meets the next.
        float seamy = speck(abs(fract(v * 52.0 + 0.10 * sin(u * 5.0 + floor(v * 52.0) * 2.3)) - 0.5), 0.16) * (1.0 - smoothstep(0.25, 0.7, fwidth(v) * 52.0));
        rgb *= (0.54 + 0.62 * strand + 0.32 * bundle) * (1.0 - 0.20 * seamy);
        if (worn > 0.2) {
            // On a roof: gold while it is new, brown and then grey with the years; darker where the wet runs off.
            float years = livery.a > 0.01 ? livery.a : 0.5;
            rgb *= mix(vec3(1.06, 1.02, 0.94), vec3(0.74, 0.73, 0.73), smoothstep(0.30, 1.0, years));
            rgb *= 0.86 + 0.16 * smoothstep(0.0, 2.2, u);
            float shadyside = smoothstep(0.25, -0.35, dot(n, m_Sun));
            mossy = smoothstep(0.55, 1.0, years) * (0.30 + 0.45 * shadyside);
            worn = 0.0;
        } else {
            rgb *= 0.90 + 0.12 * sin(u * 21.0 + 1.5 * sin(round * 3.0));
        }
    } else if (kind > 9.5) {
        // A cap, smooth and a little shiny, darker at the rim; a fly agaric has its flecks.
        float r = length(vec2(u, v));
        rgb *= (1.12 - 0.40 * r * r) * (0.88 + 0.24 * cnoise(vec2(u, v) * 5.0 + own * 40.0));
        vec2 q = vec2(u, v) * 3.1 + own * 17.0, cell = floor(q);
        float fleck = speck(length(fract(q) - 0.3 - 0.4 * vec2(chash(cell), chash(cell + 5.0))), 0.24) * step(0.25, chash(cell + 9.0));
        rgb = mix(rgb, vec3(0.80, 0.76, 0.68), fleck * worn);
    } else if (kind > 8.5) {
        // A frond: leaflets either side of the stalk, shorter toward the tip, cut out of the strip.
        float side = abs(v), wide = 0.98 * pow(max(0.0, 1.0 - u), 0.62) * smoothstep(-0.02, 0.14, u);
        float leaf = fract(u * 10.5 - side * 0.85);
        float stalk = step(side, 0.09);
        if (stalk < 0.5 && (side > wide * (0.72 + 0.28 * sin(leaf * 3.1416)) || leaf > 0.80)) {
            discard;
        }
        rgb *= (0.62 + 0.55 * u) * (0.80 + 0.40 * sin(leaf * 3.1416)) * (0.85 + 0.3 * cnoise(worldPos.xz * 9.0));
        rgb = mix(rgb, rgb * 0.55, stalk);
    } else if (kind > 7.5) {
        // Fish: silver below, dark along the back.
        rgb *= (0.70 + 0.45 * cnoise(vec2(u * 40.0, v * 40.0))) * mix(1.15, 0.45, smoothstep(0.55, 0.95, n.y));
    } else if (kind > 6.5) {
        // A net: only its cords are there; from far off a thin veil.
        vec2 q = vec2(u + v, u - v) * 9.0;
        vec2 cord = abs(fract(q) - 0.5);
        float wide = clamp(length(fwidth(q)) * 0.55, 0.07, 0.30);
        float there = step(0.5 - wide, max(cord.x, cord.y));
        float dither = fract(sin(dot(floor(gl_FragCoord.xy), vec2(12.9898, 78.233))) * 43758.5453);
        if (there < 0.5 || (wide > 0.28 && dither > 0.62)) {
            discard;
        }
        rgb *= 0.75 + 0.5 * cnoise(q * 3.0);
    } else if (kind > 5.5) {
        // Earth: clods while it is fresh, then blades of grass, thicker as it greens.
        float clod = cnoise(worldPos.xz * 11.0 + worldPos.y * 5.0) * 0.6 + cnoise(worldPos.xz * 27.0 + own * 9.0) * 0.4;
        float blade = cnoise(vec2(dot(worldPos.xz, vec2(0.7071, -0.7071)) * 34.0, worldPos.y * 9.0 - dot(worldPos.xz, vec2(0.7071)) * 9.0));
        rgb *= mix(0.55 + 0.85 * clod, 0.62 + 0.72 * blade, worn);
        float tuft = smoothstep(0.62 - 0.35 * worn, 0.75 - 0.35 * worn, cnoise(worldPos.xz * 6.0 + own * 20.0));
        rgb = mix(rgb, vec3(0.125, 0.178, 0.062) * (0.6 + 0.8 * blade), tuft * worn * 0.6);
    } else {
        // Field stone.
        rgb *= 0.72 + 0.56 * cfbm(worldPos.xz * 3.7 + worldPos.y * 2.9 + own * 30.0);
        rgb *= 1.0 - 0.35 * speck(abs(cnoise(worldPos.zy * 5.0 + own * 50.0) - 0.5), 0.035);
        // Broken rock, told by a trace of wear, is barer than what has lain in the field.
        mossy = worn > 0.05 && worn < 0.25 ? 0.42 : 0.75;
        if (worn > 0.25) {
            // In the stream: wet as high as it splashes, green where it always is.
            float line = over + (cnoise(worldPos.xz * 9.0 + own * 9.0) - 0.5) * 0.10;
            rgb *= mix(0.45, 1.0, smoothstep(0.02, 0.22, line));
            rgb = mix(rgb, vec3(0.060, 0.085, 0.035), 0.55 * (1.0 - smoothstep(0.0, 0.10, line)) * worn);
            mossy = 0.30 + 0.45 * smoothstep(0.15, 0.30, over);
        }
    }
    if (painted > 0.75) {
        float chipped = smoothstep(0.60, 0.72, cnoise(worldPos.xy * 7.0 + worldPos.z * 5.0));
        rgb = mix(livery.rgb * (0.55 + 0.75 * clamp(dot(rgb, vec3(1.1)), 0.0, 1.2)), rgb, 0.18 + 0.60 * chipped);
    }
    // Moss on what lies still and damp, thicker on top.
    float moss = smoothstep(0.52, 0.72, cnoise(worldPos.xz * 2.7 + own * 5.0) * 0.6 + cnoise(worldPos.xz * 9.0 + worldPos.y * 7.0) * 0.4 + 0.18 * n.y - 0.32 * (1.0 - mossy));
    rgb = mix(rgb, vec3(0.105, 0.150, 0.052) * (0.65 + 0.7 * cnoise(worldPos.xz * 23.0 + worldPos.y * 19.0)), moss * min(1.0, mossy * 1.6) * 0.80);
    rgb *= seam;
    rgb *= 1.0 - 0.34 * m_Wet;

#ifdef SWAY
    // Leaves and needles: each tree has a shade of its own.
    float leafy = (kind > 14.5 && kind < 15.5) || (kind > 8.5 && kind < 10.5) ? 1.0 : 0.0;
    rgb *= mix(vec3(1.0), livery.rgb, livery.a * leafy);
#endif
    float ember = live;
    float sun = max(0.0, dot(n, m_Sun));
#ifdef SHADED
    float shade = shaded(standing, n) * m_ShadeHow.x;
    sun *= 1.0 - shade;
#endif
    // Open sky above, the ground and the water throwing a little back.
    float open = 1.0;
#ifdef HOLLOWS
    open = 1.0 - hollow(standing, n);
#ifdef SWAY
    // Light gets down between leaves.
    open = mix(open, 1.0, 0.45 * leafy);
#endif
#endif
    vec3 light = m_SkyTone * (0.40 + 0.10 * n.y) * open + m_SunTone * 0.62 * sun * (0.55 + 0.45 * open);
    if (kind > 0.5 && kind < 1.5) {
        // Between one log and the next no light gets down.
        light *= mix(0.42, 1.06, smoothstep(-0.15, 0.80, n.y));
    }
    vec3 lit = rgb * light;
#ifdef ALIVE
    // The light of the sky catches the edge of one, and toward his feet it grows darker.
    float edge = pow(1.0 - clamp(dot(n, vec3(-0.5145, 0.6860, -0.5145)), 0.0, 1.0), 2.5);
    lit += (rgb * 0.75 + 0.05) * m_SkyTone * edge * (0.35 + 0.65 * smoothstep(-0.2, 0.6, n.y)) * 0.85;
    lit *= 0.70 + 0.34 * smoothstep(0.0, 0.55, lofty);
#endif
#ifdef SWAY
    // And through them: those turned from the sun glow yellow-green.
    float through = leafy * smoothstep(0.35, -0.55, dot(n, m_Sun));
#ifdef SHADED
    through *= 1.0 - 0.75 * shade;
#endif
    lit += rgb * vec3(1.25, 1.15, 0.35) * m_SunTone * 0.26 * through;
#endif
#ifdef SHADED
    // In the shade the light is the sky's: less of it, and bluer.
    lit *= mix(vec3(1.0), vec3(0.82, 0.86, 0.94), shade);
    shine *= 1.0 - shade;
#endif
    if (shine > 0.01) {
        // Steel and gold take the light of the sky, and throw back the sun.
        float bright = pow(max(0.0, dot(n, normalize(m_Sun + vec3(-0.5145, 0.6860, -0.5145)))), 24.0);
        lit = lit * (0.72 + 0.50 * smoothstep(-0.2, 0.9, n.y)) + mix(vec3(0.62, 0.62, 0.58), rgb / max(0.05, max(rgb.r, max(rgb.g, rgb.b))) * 0.95, smoothstep(0.15, 0.5, rgb.r - rgb.b)) * bright * shine;
    }
    if (m_Wet > 0.02) {
        // Wet wood shines toward the light.
        float gleam = pow(max(0.0, dot(n, normalize(m_Sun + vec3(-0.5145, 0.6860, -0.5145)))), 22.0);
        lit += vec3(0.16, 0.18, 0.20) * gleam * m_Wet;
    }
    if (m_Snow > 0.0) {
        float path = kind < 0.5 ? worn * exp(-u * u * 1.5) : 0.0;
        float lies = m_Snow * own1.y * 1.05 + (cnoise(worldPos.xz * 1.9) - 0.5) * 0.45 + (n.y - 1.0) * 1.3 - path * 0.55 * (0.6 + 0.8 * cnoise(worldPos.xz * 5.0));
        lies -= kind < 0.5 ? 0.30 * smoothstep(0.86, 1.0, abs(v)) : 0.0;
        lit = mix(lit, vec3(0.72, 0.79, 0.91) * (m_SkyTone * 0.62 * (0.35 + 0.65 * open) + m_SunTone * 0.38 * sun), smoothstep(0.30, 0.52, lies));
        // Snow all round throws light up under eaves and the edges of shingles, which would else be black lines on white.
        lit = mix(lit, vec3(0.50, 0.57, 0.70) * m_SkyTone, 0.55 * m_Snow * own1.y * (1.0 - smoothstep(-0.62, -0.30, n.y)));
    }
    lit *= m_Tint.rgb;
    lit *= cloudShade(worldPos, m_Air, m_Clouds);
    for (int i = 0; i < 8; i++) {
        if (i >= m_FireCount) {
            break;
        }
        vec3 d = m_Fires[i].xyz - standing;
        float len = length(d), k = max(0.0, 1.0 - len / max(floor(m_Fires[i].w) * 0.125, 0.01));
        lit += rgb * vec3(1.0, 0.42, 0.11) * k * k * fract(m_Fires[i].w) * (0.25 + 0.75 * max(0.0, dot(n, d / max(len, 0.3)))) * 3.4 * m_Blaze;
    }
    lit += vec3(2.0, 0.55, 0.08) * ember * m_Blaze;
    lit += vec3(2.5, 1.38, 0.46) * lamp;
#ifdef MIRROR
    // The water does the rest; it asks how high this is.
    gl_FragColor = vec4(lit, standing.y);
#else
    lit = mist(lit, worldPos, m_Air, m_Mist);
    gl_FragColor = vec4(encode(grade(lit)), 1.0);
#endif
}
