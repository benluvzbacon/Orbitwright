// One slice of a block of noise that repeats in all directions: billows, and three sizes of cells to eat into them.
uniform float Slice;
in vec2 uv;
out vec4 out0;

vec3 rnd(vec3 p, float n) {
	p = mod(p, n);
	p = fract(p * vec3(0.1031, 0.1030, 0.0973) + 0.137);
	p += dot(p, p.yxz + 33.33);
	return fract((p.xxy + p.yxx) * p.zyx);
}

float worley(vec3 p, float n) {
	p *= n;
	vec3 i = floor(p), f = fract(p);
	float d = 1.0;
	for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
		vec3 g = vec3(x, y, z), r = g + rnd(i + g, n) - f;
		d = min(d, dot(r, r));
	}
	return 1.0 - sqrt(d);
}

float gradient(vec3 p, float n) {
	p *= n;
	vec3 i = floor(p), f = fract(p), u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
	float v[8];
	for (int k = 0; k < 8; k++) {
		vec3 g = vec3(k & 1, k >> 1 & 1, k >> 2);
		v[k] = dot(rnd(i + g, n) * 2.0 - 1.0, f - g);
	}
	return mix(mix(mix(v[0], v[1], u.x), mix(v[2], v[3], u.x), u.y), mix(mix(v[4], v[5], u.x), mix(v[6], v[7], u.x), u.y), u.z);
}

void main() {
	vec3 p = vec3(uv, Slice);
	float a = 0.0, w = 0.5, n = 4.0;
	for (int i = 0; i < 5; i++) {
		a += gradient(p, n) * w;
		w *= 0.52;
		n *= 2.0;
	}
	float billow = clamp(a * 1.05 + 0.5, 0.0, 1.0), w1 = worley(p, 4.0), w2 = worley(p, 8.0), w3 = worley(p, 16.0), w4 = worley(p, 32.0);
	float cells = clamp(w1 * 0.55 + w2 * 0.30 + w3 * 0.15, 0.0, 1.0);
	// lumps where the cells are, soft in between
	out0 = vec4(clamp((billow - (1.0 - cells) * 0.62) / max(0.05, 1.0 - (1.0 - cells) * 0.62), 0.0, 1.0), clamp(w2 * 0.625 + w3 * 0.25 + w4 * 0.125, 0.0, 1.0), clamp(w3 * 0.7 + w4 * 0.3, 0.0, 1.0), billow);
}
