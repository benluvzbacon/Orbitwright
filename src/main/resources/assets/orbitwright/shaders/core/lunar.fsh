#version 150

uniform sampler2D Sampler0; // four tiling noises
uniform vec4 Hole;          // where the finer grid lies: middle, half its size; how much of the land is there
uniform vec2 Origin;
in vec4 tone;
in vec2 at;
in vec3 rim;
in float dist;
out vec4 fragColor;

// small craters that the grid has no room for: light and shadow of one per cell
float pits(vec2 p, float size) {
	vec2 i = mod(floor(p / size), 4096.0 / size), f = fract(p / size);
	vec3 h = fract(sin(vec3(dot(i, vec2(127.1, 311.7)), dot(i, vec2(269.5, 183.3)), dot(i, vec2(419.2, 371.9)))) * 43758.5453);
	float r = 0.06 + 0.24 * h.z * h.z * h.z;
	vec2 d = (f - 0.32 - 0.36 * h.xy) / r;
	float l = length(d);
	if (l > 1.5 || l < 0.001) return 0.0;
	float slope = l < 1.0 ? -l * l * (1.6 - 0.9 * l) : (1.5 - l) * 0.9;
	return slope * dot(d / l, vec2(-0.214, -0.977)) * (0.35 + 0.65 * h.x * h.x);
}

void main() {
	vec2 q = abs(at - Hole.xy);
	if (max(q.x, q.y) < Hole.z || max(abs(rim.x), abs(rim.y)) > rim.z) discard;
	vec2 p = at + Origin;
	float a = texture(Sampler0, p / 32.0).x - 0.5, b = texture(Sampler0, p / 256.0).y - 0.5, c = texture(Sampler0, p / 1024.0).z - 0.5;
	float near = 1.0 - smoothstep(150.0, 700.0, dist), mid = 1.0 - smoothstep(500.0, 2200.0, dist);
	float detail = a * 0.16 * near + b * 0.12 * mid + c * 0.16;
	detail += 0.26 * (pits(p, 32.0) * mid + pits(p + 7.0, 64.0) * (1.0 - smoothstep(900.0, 3500.0, dist)) + 0.7 * pits(p + 3.0, 16.0) * near);
	// no light, no shadows
	float lit = smoothstep(0.08, 0.35, tone.g);
	fragColor = vec4(tone.rgb * (1.0 + detail * lit), Hole.w);
}
