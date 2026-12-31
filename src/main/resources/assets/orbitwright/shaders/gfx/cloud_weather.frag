// Where clouds like to be, over 8192 blocks that repeat: amount, how tall they grow.
in vec2 uv;
out vec4 out0;

float rnd(vec2 p, float n) {
	p = mod(p, n);
	p = fract(p * vec2(0.1031, 0.1130) + 0.071);
	p += dot(p, p.yx + 33.33);
	return fract((p.x + p.y) * p.x);
}

float value(vec2 p, float n) {
	p *= n;
	vec2 i = floor(p), f = fract(p);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(rnd(i, n), rnd(i + vec2(1, 0), n), f.x), mix(rnd(i + vec2(0, 1), n), rnd(i + vec2(1, 1), n), f.x), f.y);
}

float fbm(vec2 p, float n) {
	float a = 0.0, w = 0.5;
	for (int i = 0; i < 5; i++) {
		a += value(p + float(i) * 0.137, n) * w;
		w *= 0.5;
		n *= 2.0;
	}
	return a / 0.96875;
}

void main() {
	float big = fbm(uv, 5.0), small = fbm(uv + 0.31, 17.0);
	out0 = vec4(clamp((mix(big, small, 0.42) - 0.5) * 2.1 + 0.5, 0.0, 1.0), clamp((fbm(uv + 0.67, 7.0) - 0.5) * 2.0 + 0.5, 0.0, 1.0), 0.0, 1.0);
}
