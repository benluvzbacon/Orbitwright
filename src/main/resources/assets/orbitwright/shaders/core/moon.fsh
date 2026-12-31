#version 150

uniform sampler2D Sampler0; // octahedral: normal, brightness of the ground
uniform sampler2D Sampler1; // four tiling noises
uniform mat4 Spin;
uniform vec4 Eye;           // camera in radii from the centre, squared length - 1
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
	vec3 d = normalize(ray);
	float b = dot(Eye.xyz, d);
	if (b > 0.0) discard;
	float miss = length(Eye.xyz - d * b), px = -b * Fade.y;
	float edge = 1.0 - smoothstep(1.0 - px, 1.0 + px, miss);
	if (edge <= 0.0) discard;
	float disc = max(0.0, b * b - Eye.w), t = Eye.w / (-b + sqrt(disc));
	vec3 n = normalize(Eye.xyz + d * t), g = mat3(Spin) * n;
	float foot = t * Fade.y / max(0.12, -dot(n, d)), lod = max(0.0, log2(foot * 1024.0 / 3.6));
	vec4 m = textureLod(Sampler0, octa(g), lod);
	vec3 bump = m.xyz * 2.0 - 1.0;
	// small craters and stones that the map is too coarse for
	float near = 1.0 - smoothstep(0.6, 2.2, foot * 1024.0 / 3.6);
	if (near > 0.0) {
		vec3 w = abs(g);
		vec2 p = w.y > w.x && w.y > w.z ? g.xz : w.x > w.z ? g.yz : g.xy;
		vec2 a = textureLod(Sampler1, p * 9.0, max(0.0, log2(foot * 9.0 * 256.0))).xy, c = textureLod(Sampler1, p * 31.0, max(0.0, log2(foot * 31.0 * 256.0))).zy;
		bump += (vec3(a.x, a.y, c.x) - 0.5) * 0.55 * near;
		m.a *= 1.0 + (c.y - 0.5) * 0.30 * near;
	}
	bump = normalize(bump);
	vec3 s = mat3(Spin) * Sun, e = mat3(Spin) * Earth;
	float mu = dot(g, s), light = max(0.0, dot(bump, s)) * smoothstep(-0.03, 0.05, mu);
	// dust throws light back where it came from: the full moon is flat, not shaded like a ball
	light = pow(light, 0.72);
	vec3 col = pow(vec3(m.a), vec3(1.8)) * vec3(1.0, 0.975, 0.935) * (light * 1.35 + max(0.0, dot(g, e)) * Fade.z);
	col = pow(1.0 - exp(-col * 1.5), vec3(1.0 / 2.2));
	float alpha = edge * Fade.x;
	fragColor = vec4(col * alpha, alpha);
}
