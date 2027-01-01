#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;
uniform mat4 g_WorldMatrix;

attribute vec3 inPosition;
attribute vec2 inTexCoord;

varying vec2 texCoord;
varying vec3 worldPos;
varying vec3 standing;

// The patterns are drawn to the measure of a man a pace and three quarters high;
// people here are smaller. Ground.PACE is the same.
const float PACE = 1.7;

void main() {
    texCoord = inTexCoord;
    standing = (g_WorldMatrix * vec4(inPosition, 1.0)).xyz;
    worldPos = standing * PACE;
    gl_Position = g_WorldViewProjectionMatrix * vec4(inPosition, 1.0);
}
