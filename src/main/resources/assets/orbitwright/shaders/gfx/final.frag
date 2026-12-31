#include common

uniform sampler2D Scene;
uniform sampler2D Bloom;
uniform float Strength;
uniform float Exposure;
uniform float Vivid;
in vec2 uv;
out vec4 out0;

float bright(vec3 c) { return dot(min(c, 1.5), vec3(0.299, 0.587, 0.114)); }

// soft edges without blurring textures (after T. Lottes' FXAA)
vec3 smooth_edges(vec2 at) {
	vec2 t = Screen.zw;
	vec3 m = textureLod(Scene, at, 0.0).rgb;
	float lm = bright(m), nw = bright(textureLod(Scene, at + vec2(-1, -1) * t, 0.0).rgb), ne = bright(textureLod(Scene, at + vec2(1, -1) * t, 0.0).rgb), sw = bright(textureLod(Scene, at + vec2(-1, 1) * t, 0.0).rgb), se = bright(textureLod(Scene, at + vec2(1, 1) * t, 0.0).rgb);
	float lo = min(lm, min(min(nw, ne), min(sw, se))), hi = max(lm, max(max(nw, ne), max(sw, se)));
	if (hi - lo < max(0.045, hi * 0.13)) return m;
	vec2 d = vec2(-((nw + ne) - (sw + se)), (nw + sw) - (ne + se));
	float r = max((nw + ne + sw + se) * 0.03125, 0.0078);
	d = clamp(d / (min(abs(d.x), abs(d.y)) + r), -6.0, 6.0) * t;
	vec3 a = 0.5 * (textureLod(Scene, at + d * (1.0 / 3.0 - 0.5), 0.0).rgb + textureLod(Scene, at + d * (2.0 / 3.0 - 0.5), 0.0).rgb);
	vec3 b = a * 0.5 + 0.25 * (textureLod(Scene, at - d * 0.5, 0.0).rgb + textureLod(Scene, at + d * 0.5, 0.0).rgb);
	float l = bright(b);
	return l < lo || l > hi ? a : b;
}

void main() {
	vec3 c = linear(smooth_edges(uv));
	c += textureLod(Bloom, uv, 0.0).rgb * Strength;
	c *= Exposure;
	// what is darker than the knee stays as it is; brighter light runs softly into white
	float knee = 0.42, l = max(c.r, max(c.g, c.b));
	if (l > knee) {
		float n = knee + (1.0 - knee) * (1.0 - exp(-(l - knee) / (1.0 - knee) * 0.80));
		vec3 one = c * (n / l);
		vec3 each = knee + (1.0 - knee) * (1.0 - exp(-max(c - knee, 0.0) / (1.0 - knee) * 0.80));
		each = mix(c, each, step(knee, c));
		c = mix(one, each, 0.55);
	}
	vec3 e = encode(c);
	float g = dot(e, vec3(0.299, 0.587, 0.114));
	e = mix(vec3(g), e, 1.0 + 0.17 * Vivid);
	e = mix(e, e * e * (3.0 - 2.0 * e), 0.16 * Vivid);
	vec2 q = uv - 0.5;
	e *= 1.0 - dot(q, q) * 0.22;
	out0 = vec4(e + (grit(gl_FragCoord.xy) - 0.5) / 255.0, 1.0);
}
