#version 150

uniform sampler2D Sampler0; // octahedral: normal, brightness of the ground
uniform sampler2D Sampler1; // four tiling noises
uniform mat4 Spin;
uniform vec4 Eye;           // camera from the centre, in halves of its edge
uniform vec3 Sun;
uniform vec3 Earth;         // direction of the Earth, it lights the night side a little
uniform vec4 Fade;          // all, size of a pixel, earthlight, tint towards the dust seen from below

in vec3 ray;
out vec4 fragColor;

vec2 octa(vec3 d) {
	d /= abs(d.x) + abs(d.y) + abs(d.z);
	vec2 p = d.xz;
	if (d.y < 0.0) p = (1.0 - abs(p.yx)) * vec2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
	return p * 0.5 + 0.5;
}

void main() {
	vec3 look = normalize(ray), d = mat3(Spin) * look, e = mat3(Spin) * Eye.xyz;
	// a cube like the Earth
	vec3 i = 1.0 / (d + vec3(equal(d, vec3(0.0))) * 1e-9), m0 = e * i, k = abs(i), lo = -m0 - k, hi = -m0 + k;
	float in_ = max(lo.x, max(lo.y, lo.z)), gap = min(hi.x, min(hi.y, hi.z)) - in_, t = gap > 0.0 ? in_ : in_ + gap * 0.5, edge = 1.0;
	if (in_ <= 0.0 || in_ + gap <= 0.0) discard;
	if (gap < 0.0) edge = 1.0 - smoothstep(0.0, t * Fade.y * 1.2, length(max(abs(e + d * t) - 1.0, 0.0)));          // soft where it is just missed
	if (edge <= 0.0) discard;
	vec3 g = clamp(e + d * t, -1.0, 1.0), n = -sign(d) * vec3(lo.x >= in_, lo.y >= in_ && lo.x < in_, lo.z >= in_ && lo.x < in_ && lo.y < in_);
	float foot = t * Fade.y / max(0.12, -dot(n, d)), lod = max(0.0, log2(foot * 1024.0 / 3.6));
	vec4 m = textureLod(Sampler0, octa(g), lod);
	vec3 bump = m.xyz * 2.0 - 1.0;
	// small craters and stones that the map is too coarse for
	float near = 1.0 - smoothstep(0.6, 2.2, foot * 1024.0 / 3.6);
	if (near > 0.0) {
		vec2 p = abs(n.y) > 0.5 ? g.xz : abs(n.x) > 0.5 ? g.yz : g.xy;
		vec2 a = textureLod(Sampler1, p * 9.0, max(0.0, log2(foot * 9.0 * 256.0))).xy, c = textureLod(Sampler1, p * 31.0, max(0.0, log2(foot * 31.0 * 256.0))).zy;
		bump += (vec3(a.x, a.y, c.x) - 0.5) * 0.55 * near;
		m.a *= 1.0 + (c.y - 0.5) * 0.30 * near;
	}
	bump = normalize(bump);
	vec3 s = mat3(Spin) * Sun, home = mat3(Spin) * Earth, worn = normalize(pow(abs(g), vec3(70.0)) * sign(g));
	float mu = dot(worn, s), light = max(0.0, dot(normalize(bump + (worn - n) + 0.10 * (g - n * dot(g, n))), s)) * smoothstep(-0.03, 0.05, mu);
	// dust throws light back where it came from
	light = pow(light, 0.72);
	vec3 col = pow(vec3(m.a), vec3(1.8)) * vec3(1.0, 0.975, 0.935) * (light * 1.35 + (0.25 + max(0.0, dot(worn, home))) * Fade.z);
	col = pow(1.0 - exp(-col * 1.5), vec3(1.0 / 2.2));
	float alpha = edge * Fade.x;
	fragColor = vec4(col * alpha, alpha);
}
