#include common
#include scene_distance

uniform sampler2D Volume;
uniform sampler2D VolumePlace;
uniform sampler2D Scene;
in vec2 uv;
out vec4 out0;

void main() {
	vec3 d;
	float here = min(scene_distance(uv, d), 60000.0);
	vec2 size = vec2(textureSize(Volume, 0)), at = uv * size - 0.5, f = fract(at);
	ivec2 k = ivec2(floor(at));
	vec4 sum = vec4(0.0);
	float all = 0.0;
	for (int i = 0; i < 4; i++) {
		ivec2 o = ivec2(i & 1, i >> 1), q = clamp(k + o, ivec2(0), ivec2(size) - 1);
		float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y) + 0.002;
		float there = texelFetch(VolumePlace, q, 0).g;
		w *= exp(-abs(log2(max(there, 0.05) / max(here, 0.05))) * 2.4) + 1e-4;
		sum += texelFetch(Volume, q, 0) * w;
		all += w;
	}
	sum /= all;
	vec3 c = linear(texture(Scene, uv).rgb);
	out0 = vec4(encode(c * sum.a + sum.rgb), 1.0);
}
