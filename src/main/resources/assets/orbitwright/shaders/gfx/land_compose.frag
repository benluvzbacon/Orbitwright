#include common

uniform sampler2D Color;
uniform sampler2D Depth;
uniform float Alpha;
uniform float Range;
in vec2 uv;
out vec4 out0;

void main() {
	float z = texture(Depth, uv).r;
	if (z >= 1.0) discard;
	vec4 p = FarInverse * vec4(vec3(uv, z) * 2.0 - 1.0, 1.0);
	float d = length(p.xyz / p.w), a = Alpha * (1.0 - smoothstep(0.80, 0.985, d / Range));
	out0 = vec4(texture(Color, uv).rgb * a, a);
}
