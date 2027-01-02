#import "Common/ShaderLib/GLSLCompat.glsllib"

// Everything that stands or goes about, each kind of it drawn all at once:
// where each one is, how it is turned and what is its own comes with
// inInstanceData; see render.solid.Crowd.

uniform mat4 g_ViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
// See render.solid.Carpentry: along the grain, across it, what it is, height over its foot.
attribute vec4 inTexCoord;
attribute vec4 inColor;
// Place and size; the way it is turned, as a quaternion; its livery and whether it has one;
// how much of it is there, how much snow lies on it, how bright it glows, how tall it has grown.
attribute mat4 inInstanceData;

varying vec3 worldPos;
varying vec3 normal;
varying vec4 grain;
varying vec4 look;
// Where in the world it is, turned and bent and all.
varying vec3 standing;
varying vec4 livery;
varying vec3 own1;
// How high over his feet, of what is alive.
varying float lofty;

#ifdef SWAY
// Corn and the like, as in Sprite.vert: what bends carries 20 and its height over its foot.
uniform float m_Time;
uniform float m_Wind;
uniform vec2 m_Gusts;
uniform float m_Across;
#import "Shaders/Clouds.glsllib"

vec3 bent(vec3 p, float h, float own) {
    float gust = gustAt(p.xz, m_Gusts);
    // Neighbours bend together: waves run over the field with the wind.
    float run = dot(p.xz - m_Gusts * 0.55, vec2(0.92, -0.39));
    float shake = sin(run * 0.95 + own * 1.1) * 0.75 + sin(run * 2.3 + p.z * 0.6 + own * 2.0) * 0.30
            + 0.22 * sin(m_Time * (2.2 + 1.3 * own) + own * 40.0);
    // Its foot stays, its head goes farthest.
    float amount = (0.04 + 0.19 * m_Wind) * h * clamp(h, 0.0, 1.3);
    float bend = m_Across * (0.15 + 0.95 * gust) + shake * (0.40 + 0.60 * gust);
    p += vec3(-0.7071, 0.0, 0.7071) * bend * amount;
    p.y -= abs(bend) * amount * 0.35;
    return p;
}
#endif

vec3 turned(vec4 q, vec3 v) {
    return v + 2.0 * cross(q.xyz, cross(q.xyz, v) + q.w * v);
}

void main() {
    vec4 place = inInstanceData[0], way = inInstanceData[1], more = inInstanceData[3];
    livery = inInstanceData[2];
    own1 = more.xyz;
    vec3 p = vec3(inPosition.x, inPosition.y * more.w, inPosition.z);
    // The grain and the stains go round with the wood: only the light does not.
    worldPos = p + place.xyz * 1.7;
    normal = turned(way, inNormal);
    vec3 at = turned(way, p) * place.w + place.xyz;
    grain = inTexCoord;
    float gleam = 1.0;
#ifdef SWAY
    if (inTexCoord.w > 15.0) {
        float h = (inTexCoord.w - 20.0) * place.w * more.w;
        at = bent(at, h * 1.7, fract(inTexCoord.z + 0.01 + place.x * 0.37));
        grain.w = 9.0;
        // Bent over it shows its paler side: the gusts are seen going over the wood and the corn.
        gleam = 1.0 + 0.55 * m_Wind * (gustAt(at.xz, m_Gusts) - 0.45);
    }
#endif
    look = vec4(inColor.rgb * gleam, inColor.a);
    standing = at;
    lofty = at.y - place.y;
    gl_Position = g_ViewProjectionMatrix * vec4(at, 1.0);
}
