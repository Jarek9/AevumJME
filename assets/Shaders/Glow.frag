#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Clouds.glsllib"

// Whatever shines without burning: motes, stars, shafts of light, the
// northern lights, a rainbow; and vapours, which cover as much as they shine.

uniform float m_Time;

varying vec2 corner;
// Whole part: 0 a mote, 1 a star, 2 a shaft, 3 vapour, 4 a curtain of northern light, 5 a rainbow, 6 a ring, 7 light on the ground, 8 a beam of the low sun; the rest is its own number.
varying float seed;
// How far it has got, 0..1, or whatever else the kind asks for.
varying float age;
varying vec4 look;

vec3 spectrum(float t) {
    vec3 c = vec3(1.5 - abs(4.0 * t - 3.0), 1.5 - abs(4.0 * t - 2.0), 1.5 - abs(4.0 * t - 1.0));
    return clamp(c + vec3(0.35 * smoothstep(0.30, 0.0, t), 0.0, 0.0), 0.0, 1.0);
}

void main() {
    float kind = floor(seed), own = fract(seed), r = length(corner), a = 0.0, cover = 0.0;
    vec3 rgb = look.rgb;
    if (kind < 0.5) {
        float v = max(0.0, 1.0 - r);
        a = v * v * 0.55 + smoothstep(0.30, 0.05, r) * 0.9;
        rgb = mix(rgb, vec3(1.0), smoothstep(0.24, 0.0, r) * 0.7);
    } else if (kind < 1.5) {
        // Four rays that turn slowly and twinkle.
        float turn = own * 6.28 + m_Time * (own - 0.5) * 1.5, c = cos(turn), s = sin(turn);
        vec2 q = abs(vec2(c * corner.x - s * corner.y, s * corner.x + c * corner.y));
        float v = max(0.0, 1.0 - r), ray = max(0.0, 1.0 - q.x * 9.0 - q.y * 1.1) + max(0.0, 1.0 - q.y * 9.0 - q.x * 1.1);
        a = (ray * v + v * v * v * 0.8) * (0.62 + 0.38 * sin(m_Time * (5.0 + 6.0 * own) + own * 50.0));
        rgb = mix(rgb, vec3(1.0), smoothstep(0.20, 0.0, r) * 0.8);
    } else if (kind < 2.5) {
        // Broad and soft at the sides, dying out upwards; threads of brighter light wander in it.
        float up = corner.y * 0.5 + 0.5, x = corner.x;
        float side = exp(-x * x * 5.0) * smoothstep(1.0, 0.7, abs(x));
        float thread = cnoise(vec2(x * 4.0 + own * 30.0 + m_Time * 0.10, up * 0.5 - m_Time * 0.15)) * 0.65 + cnoise(vec2(x * 11.0 - m_Time * 0.16, own * 20.0)) * 0.35;
        a = side * (0.35 + 1.1 * smoothstep(0.35, 0.75, thread)) * pow(1.0 - up, 1.2) * smoothstep(0.0, 0.05, up);
    } else if (kind < 3.5) {
        vec2 q = corner * 1.6 + own * 50.0;
        float n = cfbm(q + vec2(m_Time * 0.10, -m_Time * 0.16));
        a = smoothstep(0.28, 0.72, n + 0.45 * (1.0 - r)) * smoothstep(1.0, 0.45, r);
        rgb *= 0.62 + 0.75 * n;
        cover = 0.75;
    } else if (kind < 4.5) {
        // age runs along the whole curtain, so that one piece goes on in the next.
        float up = corner.y * 0.5 + 0.5, along = age * 9.0;
        float fold = cnoise(vec2(along * 2.1 + own * 20.0, m_Time * 0.10)) * 0.6 + cnoise(vec2(along * 7.0 - m_Time * 0.22, own * 9.0)) * 0.4;
        float ray = cnoise(vec2(along * 19.0 + m_Time * 0.35, 3.0 + own));
        float foot = 0.06 + 0.10 * cnoise(vec2(along * 1.3, own * 7.0 + m_Time * 0.06));
        a = smoothstep(foot - 0.05, foot + 0.03, up) * pow(max(0.0, 1.0 - up), 1.5) * smoothstep(0.28, 0.70, fold) * (0.55 + 0.75 * ray);
        rgb = mix(rgb, vec3(0.62, 0.25, 0.85), smoothstep(0.25, 0.85, up));
    } else if (kind < 5.5) {
        // Only the upper half of a ring; faint within it, and a second bow outside.
        float h = length(vec2(corner.x, max(0.0, corner.y))), t = (h - 0.80) / 0.085;
        if (t > 0.0 && t < 1.0) {
            a = sin(3.1416 * t);
            rgb = spectrum(t);
        } else {
            float t2 = (0.985 - h) / 0.06;
            a = t2 > 0.0 && t2 < 1.0 ? 0.28 * sin(3.1416 * t2) : 0.0;
            rgb = spectrum(clamp(t2, 0.0, 1.0));
        }
        a *= smoothstep(0.02, 0.35, corner.y) * (0.75 + 0.25 * cnoise(corner * 3.0));
        cover = 0.25;
    } else if (kind > 7.5) {
        // Slantwise through the air: soft at the sides and at both ends, finer threads in it.
        float x = corner.x, thread = cnoise(vec2(x * 2.2 + own * 40.0, m_Time * 0.05)) * 0.75 + cnoise(vec2(x * 6.0 - m_Time * 0.03, own * 30.0)) * 0.25;
        a = exp(-x * x * 4.5) * smoothstep(1.0, 0.55, abs(x)) * smoothstep(-1.0, -0.15, corner.y) * smoothstep(1.0, 0.35, corner.y) * (0.55 + 0.75 * smoothstep(0.15, 0.85, thread));
    } else if (kind > 6.5) {
        // Light from a window on the ground: bright by the wall, the bar of the frame across it, wavering a little with the fire.
        float out1 = corner.y * 0.5 + 0.5;
        a = smoothstep(1.0, 0.45, abs(corner.x)) * smoothstep(0.0, 0.12, out1) * pow(1.0 - out1, 1.4);
        a *= 1.0 - 0.35 * smoothstep(0.16, 0.05, abs(corner.x)) * (1.0 - out1);
        a *= 0.88 + 0.12 * sin(m_Time * 2.3 + own * 40.0) * sin(m_Time * 5.1 + own * 17.0);
    } else {
        a = smoothstep(0.16, 0.0, abs(r - 0.82)) * (0.8 + 0.2 * cnoise(corner * 6.0 + m_Time));
    }
    a *= look.a;
    if (a < 0.004) {
        discard;
    }
    gl_FragColor = vec4(rgb * a, min(1.0, a * cover));
}
