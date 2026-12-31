// The surface of the water, the same for the blocks of the game and the land beyond them.
float bumps(vec2 p) {
	vec2 i = floor(p), f = fract(p);
	f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y) - 0.5;
}

/** Swell with ripples on it, each size running its own way so that no pattern shows. */
float wave(vec2 p, float t) {
	mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
	float a = bumps(p * 0.16 + vec2(t * 0.22, t * 0.10)) * 1.5;
	p = turn * p;
	a += bumps(p * 0.41 + vec2(-t * 0.30, t * 0.36)) * 0.62;
	p = turn * p;
	a += bumps(p * 1.05 + vec2(t * 0.62, -t * 0.48)) * 0.24;
	p = turn * p;
	return a + bumps(p * 2.7 + vec2(t * 0.9, t * 1.2)) * 0.075;
}
