#version 150

uniform sampler2D Sampler0; // band of the galaxy, nebulae, distant galaxies: octahedral, square root
uniform mat4 Heaven;        // world axes -> axes of the stars
uniform vec3 Sun;
uniform vec4 Fade;          // how black the sky is, stars and nebulae, sun, its radius
uniform vec4 Tint;          // colour of the air that is left, 0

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
	float a = clamp(Fade.x * 1.7 - 0.7 * (1.0 - clamp(d.y * 1.6 + 0.1, 0.0, 1.0)), 0.0, 1.0);
	vec3 n = textureLod(Sampler0, octa(mat3(Heaven) * d), 0.0).rgb;
	vec3 col = Tint.rgb + n * n * Fade.y;
	float angle = 2.0 * asin(clamp(length(d - Sun) * 0.5, 0.0, 1.0)), r = Fade.w;
	float core = 1.0 - smoothstep(r * 0.93, r * 1.05, angle);
	vec3 side = normalize(cross(Sun, vec3(0.31, 0.17, 0.93))), top = cross(Sun, side);
	float turn = atan(dot(d, top), dot(d, side));
	float spikes = pow(abs(cos(turn * 3.0)), 60.0) * 0.5 + pow(abs(cos(turn * 3.0 + 0.7)), 140.0) * 0.22;
	float x = max(0.0, angle - r * 0.9);
	vec3 corona = vec3(1.0, 0.93, 0.80) * (exp(-x * 46.0) * 0.95 + exp(-x * 13.0) * 0.26 + exp(-x * 4.2) * 0.075 + spikes * exp(-x * 11.0) * 0.40);
	col += (corona + core * vec3(1.6, 1.55, 1.45)) * Fade.z;
	col += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
	fragColor = vec4(col * a, a);
}
