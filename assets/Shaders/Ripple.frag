#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Clouds.glsllib"

// Rings and foam. A ring is a short train of waves near the rim of the quad:
// the face of each that is turned to the sun shines, the other is dark, which
// is what makes a line on the water read as a wave. Foam is a patch of froth
// that breaks into holes as it ages.

// The light of the hour, as the screen shows it.
uniform vec4 m_Tint;

varying vec2 corner;
varying float seed;
varying float age;
varying vec3 look;

// Where the sun stands over the flat water, as x and z of the world.
const vec2 SUN = vec2(0.29, -0.96);

void main() {
    float r = length(corner);
    if (r >= 1.0 && look.y < 1.5) {
        discard;
    }
    float gone = (1.0 - age) * (1.0 - age * age);
    vec3 rgb;
    float a;
    if (look.y > 2.5) {
        // The collar of froth round a rock: it swells and sinks with the sea, here
        // more and there less, and a dark wet line lies under it. age is the time.
        float turn = atan(corner.y, corner.x), breath = 0.5 + 0.5 * sin(age * 1.5 + seed * 40.0 + 1.3 * sin(turn * 2.0 + seed * 9.0));
        vec2 q = corner * look.z;
        float n = cfbm(q * 2.6 + vec2(seed * 53.0, age * 0.22)) * 0.65 + cnoise(q * 9.0 - vec2(age * 0.5, seed * 31.0)) * 0.35;
        float inner = 0.56, outer = 0.74 + 0.20 * breath;
        float band = smoothstep(inner - 0.16, inner, r) * (1.0 - smoothstep(inner + 0.06, outer, r));
        float froth = smoothstep(0.45, 0.62, n + 0.22 * band - 0.10) * band;
        float wet = smoothstep(inner - 0.2, inner - 0.05, r) * (1.0 - smoothstep(inner, outer, r)) * 0.28;
        rgb = mix(vec3(0.03, 0.09, 0.12), vec3(0.90, 0.95, 0.97), clamp(froth * 1.6, 0.0, 1.0));
        a = max(froth * 0.92, wet) * look.x;
    } else if (look.y > 1.5) {
        // The wake of a boat or of a man wading, which goes along with him:
        // two feathered arms running back from the bow, low waves across
        // between them, and churned water in the middle.
        float u = (1.0 - corner.x) * 0.5, v = abs(corner.y);
        float arm = 0.05 + 0.78 * u;
        float on = exp(-pow((v - arm) * (9.0 - 4.5 * u), 2.0));
        float feather = cos((v * 0.75 - u) * (15.0 + look.z * 5.0));
        float inside = 1.0 - smoothstep(arm - 0.12, arm + 0.02, v);
        float wave = feather * on + cos(u * (12.0 + look.z * 5.0) + v * v * 2.5) * inside * 0.38;
        float fade = smoothstep(0.0, 0.05, u) * (1.0 - smoothstep(0.35, 1.0, u)) * smoothstep(1.0, 0.85, v);
        float churn = cfbm(vec2(u * look.z * 2.4 + age, corner.y * 5.0 + seed * 31.0));
        float froth = smoothstep(0.42, 0.72, churn + 0.30 * (1.0 - smoothstep(0.02, 0.10 + 0.16 * u, v)) - 0.35 * u) * inside;
        float crest = smoothstep(0.45, 0.95, feather) * on * smoothstep(0.35, 0.65, cnoise(vec2(u * 17.0 + age * 2.0, corner.y * 13.0)));
        float white = max(froth * 0.85, crest * (1.0 - u) * 0.9);
        rgb = wave > 0.0 ? vec3(0.78, 0.90, 0.96) : vec3(0.02, 0.07, 0.11);
        a = abs(wave) * (wave > 0.0 ? 0.42 : 0.30);
        rgb = mix(rgb, vec3(0.88, 0.94, 0.96), white);
        a = max(a, white * 0.80) * fade * look.x;
    } else if (look.y < 0.5) {
        // Waves of about a third of a unit, never more than four to a ring.
        float waves = clamp(look.z * 2.6, 1.5, 4.0);
        float train = smoothstep(0.25, 0.80, r) * (1.0 - smoothstep(0.86, 1.0, r));
        // The rim is not a compass circle.
        float wobble = (cnoise(corner * 2.3 + seed * 37.0) - 0.5) * 0.16;
        float slope = cos((r + wobble) * waves * 6.2832);
        float lit = slope * dot(corner / max(r, 0.001), SUN);
        a = abs(lit) * train * gone * look.x;
        rgb = lit > 0.0 ? vec3(0.86, 0.95, 1.0) : vec3(0.02, 0.07, 0.11);
        a *= lit > 0.0 ? 0.75 : 0.5;
    } else {
        float n = cfbm(corner * (1.6 + look.z) + seed * 53.0);
        float froth = smoothstep(0.26 + 0.40 * age, 0.50 + 0.38 * age, n + 0.35 * (1.0 - r));
        a = froth * smoothstep(1.0, 0.55, r) * gone * look.x;
        rgb = vec3(0.84, 0.91, 0.94);
    }
    if (a <= 0.004) {
        discard;
    }
    gl_FragColor = vec4(rgb * m_Tint.rgb, a);
}
