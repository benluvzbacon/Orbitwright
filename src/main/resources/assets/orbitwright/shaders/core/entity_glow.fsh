#version 150
// made by tools/build_shaders.py
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
in vec3 place;
in vec4 tint;
in vec2 texCoord;
out vec4 fragColor;

void main() {
	vec4 c = texture(Sampler0, texCoord) * tint * ColorModulator;
	if (c.a < 0.004) discard;
	// brighter than white, so that the bloom picks it up
	float l = max(c.r, max(c.g, c.b));
	c.rgb *= 1.0 + 0.75 * l * l;
	c.rgb *= 1.0 - smoothstep(FogStart, FogEnd, length(place));
	fragColor = c;
}
