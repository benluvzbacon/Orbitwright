uniform sampler2D Source;
uniform float First;
in vec2 uv;
out vec4 out0;

vec3 take(vec2 at) {
	vec3 c = min(textureLod(Source, at, 0.0).rgb, 24.0);
	return First > 0.5 ? pow(max(c, 0.0), vec3(2.2)) : c;
}

void main() {
	vec2 t = 1.0 / vec2(textureSize(Source, 0));
	vec3 mid = take(uv), a = take(uv + t * vec2(-1, -1)), b = take(uv + t * vec2(1, -1)), c = take(uv + t * vec2(-1, 1)), d = take(uv + t * vec2(1, 1));
	vec3 ring = take(uv + t * vec2(-2, 0)) + take(uv + t * vec2(2, 0)) + take(uv + t * vec2(0, -2)) + take(uv + t * vec2(0, 2));
	vec3 edge = take(uv + t * vec2(-2, -2)) + take(uv + t * vec2(2, -2)) + take(uv + t * vec2(-2, 2)) + take(uv + t * vec2(2, 2));
	vec3 s = mid * 0.125 + (a + b + c + d) * 0.125 + ring * 0.0625 + edge * 0.03125;
	if (First > 0.5) {                                          // only what is brighter than white shines
		float l = max(s.r, max(s.g, s.b));
		s *= smoothstep(0.75, 1.9, l) * 0.9 + 0.045;
		s /= 1.0 + max(0.0, l - 3.0) * 0.16;
	}
	out0 = vec4(s, 1.0);
}
