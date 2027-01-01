#version 150

// Another Earth in the sky, a cube like ours: continents, sea, ice, clouds and air, all of it grown out of one number; how it comes
// through a gate, and how it falls into the blocks it is made of. Lengths are halves of its edge, axes those of the cube.
uniform sampler2D Sampler0; // our own Earth: chart of the whole cube, octahedral
uniform mat4 Spin;          // world axes -> axes of the cube
uniform vec4 Eye;           // camera from the centre
uniform vec3 Sun;
uniform vec3 Land, High, Sea, Cloud, Air, Rift;
uniform vec4 Look;          // part under water, part under clouds, light of the sea, number
uniform vec4 Fade;          // opacity, size of a pixel, seconds, how much of the sky behind it it hides where it is dark
uniform vec4 Harm;          // broken 0..2, cracks, heat, rings
uniform vec4 Sky;           // colour of the air in front of it, how much of it
uniform vec4 Extra;         // detail 0..3, lights of cities, ice at the poles, 1: our own Earth
uniform vec4 Gate;          // middle of the gate from the centre of the cube, its radius (0: there is none)
uniform vec3 Front;         // the side of the gate one looks at

in vec3 ray;
out vec4 fragColor;

float hash(vec3 p) {
	p = fract(p * 0.3183099 + vec3(0.71, 0.113, 0.419));
	p *= 17.0;
	return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
	vec3 i = floor(x), f = fract(x);
	f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
	return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
			mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

const mat3 TURN = mat3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);

float fbm(vec3 p, int n) {
	float s = 0.0, a = 0.5;
	for (int i = 0; i < n; i++) {
		s += a * noise(p);
		p = TURN * p * 2.03;
		a *= 0.5;
	}
	return s / (1.0 - exp2(-float(n)));
}

vec2 octa(vec3 d) {
	d /= abs(d.x) + abs(d.y) + abs(d.z);
	vec2 p = d.xz;
	if (d.y < 0.0) p = (1.0 - abs(p.yx)) * vec2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
	return p * 0.5 + 0.5;
}

int rough() {
	return Extra.x > 1.5 ? 7 : Extra.x > 0.5 ? 6 : 5;
}

float ground(vec3 g, int n) {
	vec3 q = g * 1.55 + Look.w;
	q += 0.45 * (vec3(noise(q * 1.3 + 5.0), noise(q * 1.3 + 9.0), noise(q * 1.3 + 13.0)) - 0.5);
	return fbm(q, n);
}

float veil(vec3 g, float t) {
	float a = t * 0.006, c = cos(a), s = sin(a);
	g = vec3(c * g.x + s * g.z, g.y, c * g.z - s * g.x);
	vec3 q = g * 2.3 + Look.w * 1.7;
	float w = noise(q * 0.9);
	q += 1.1 * vec3(w, noise(q + 7.0) * 0.4, noise(q * 1.1 + 3.0));
	float band = 0.10 * sin(g.y * 9.0 + 3.0 * w);
	return smoothstep(0.62 - Look.y * 0.42, 0.86 - Look.y * 0.30, fbm(q, rough() - 1) + band);
}

// light that comes back from a point of the surface. g: place on the globe, n and s: normal and sun in the axes of the globe
vec3 surface(vec3 g, vec3 n, vec3 s, vec3 v, out float night) {
	float h, level = mix(0.34, 0.66, Look.x), up;
	vec4 own = vec4(0.0);
	if (Extra.w > 0.5) {
		own = texture(Sampler0, octa(g));
		h = level + (own.a < 0.3 ? -0.05 : 0.02 + 0.2 * max(0.0, own.a - 0.55));
	} else h = ground(g, rough());
	up = h - level;
	float mu = dot(n, s), day = smoothstep(-0.10, 0.22, mu);
	vec3 col, bump = n;
	float wet = 1.0 - smoothstep(-0.004, 0.006, up);
	if (wet < 1.0 && Extra.w < 0.5) {
		vec3 e = normalize(cross(n, vec3(0.3, 1.0, 0.2))), f = cross(n, e);
		const float D = 0.012;
		bump = normalize(n - 2.6 * ((ground(g + e * D, 5) - h) * e + (ground(g + f * D, 5) - h) * f) / D * 0.16);
	}
	float moist = noise(g * 4.3 + Look.w * 3.0);
	col = mix(Land * (0.75 + 0.5 * moist), High, smoothstep(0.02, 0.16, up + 0.05 * (moist - 0.5)));
	col = mix(col, vec3(0.92, 0.95, 1.0), smoothstep(0.17, 0.24, up));
	float shelf = smoothstep(-0.10, 0.0, up);
	col = mix(col, mix(Sea * 0.55, Sea * 1.25 + 0.05 * Air, shelf), wet);
	float ice = smoothstep(Extra.z - 0.05, Extra.z + 0.03, abs(normalize(g).y) + 0.10 * (moist - 0.5));
	col = mix(col, vec3(0.86, 0.92, 1.0), ice * 0.92);
	if (Extra.w > 0.5) col = pow(own.rgb, vec3(2.2)) * 0.62;
	float light = mix(max(0.0, dot(bump, s)) * smoothstep(-0.05, 0.10, mu), max(0.0, mu), wet);
	vec3 warm = mix(vec3(1.0, 0.52, 0.28), vec3(1.0, 0.98, 0.94), smoothstep(0.0, 0.35, mu));
	vec3 lit = col * warm * (light * 1.55 + 0.035);
	// the sun in the water
	float spark = pow(max(0.0, dot(reflect(-s, n), -v)), 42.0);
	lit += warm * spark * 0.9 * wet * (1.0 - ice);
	// what shines by itself
	float vein = pow(1.0 - abs(2.0 * noise(g * 9.0 + 2.0) - 1.0), 9.0);
	lit += Sea * Look.z * wet * (0.35 + 1.1 * noise(g * 6.0 + Fade.z * 0.05)) * (1.0 - 0.6 * day) + Rift * Look.z * (1.0 - wet) * vein * 0.5 * (1.0 - 0.5 * day);
	float town = smoothstep(0.60, 0.74, noise(g * 21.0)) * smoothstep(0.50, 0.62, noise(g * 74.0)) * (1.0 - wet) * (1.0 - ice);
	lit += vec3(1.0, 0.72, 0.36) * town * Extra.y * (1.0 - day);
	// clouds and the shadow they throw
	float c = veil(g, Fade.z), c2 = veil(g + (s - n * dot(s, n)) * 0.016, Fade.z);
	lit *= 1.0 - 0.55 * c2 * (1.0 - c);
	vec3 top = Cloud * warm * (pow(max(0.0, mu + 0.10), 0.8) * 1.35 + 0.03) + Air * 0.05;
	lit = mix(lit, top, c * 0.93);
	// lightning on its night side
	float cell = floor(Fade.z * 3.0);
	float spot = smoothstep(0.985, 1.0, dot(normalize(g), normalize(vec3(hash(vec3(cell)), hash(vec3(cell + 3.0)), hash(vec3(cell + 7.0))) - 0.5)));
	lit += Air * spot * c * step(0.55, hash(vec3(cell + 11.0))) * 2.2 * (1.0 - day) * fract(-Fade.z * 3.0);
	night = 1.0 - day;
	return lit;
}

vec3 molten(vec3 g, float t) {
	float a = fbm(g * 5.0 + vec3(0.0, t * 0.12, 0.0), 4);
	return mix(vec3(0.55, 0.05, 0.01), vec3(3.2, 1.35, 0.30), smoothstep(0.30, 0.75, a));
}

vec3 tone(vec3 c) {
	return pow(1.0 - exp(-c * 1.35), vec3(1.0 / 2.2));
}

// Where a line enters a cube around the origin and where it leaves it; the face it enters through.
vec2 cube(vec3 e, vec3 d, float half_, out vec3 n) {
	vec3 i = 1.0 / (d + vec3(equal(d, vec3(0.0))) * 1e-9), m = e * i, k = abs(i) * half_, lo = -m - k, hi = -m + k;
	float a = max(lo.x, max(lo.y, lo.z));
	n = -sign(d) * vec3(lo.x >= a, lo.y >= a && lo.x < a, lo.z >= a && lo.x < a && lo.y < a);
	return vec2(a, min(hi.x, min(hi.y, hi.z)));
}

// Worn edges, and faces that are a little round: otherwise light would fall on all of a face alike.
vec3 bent(vec3 g, vec3 n) {
	vec3 worn = pow(abs(g), vec3(70.0)) * sign(g);
	return normalize(normalize(worn) + 0.16 * (g - n * dot(g, n)));
}

// How far along the line the gate is crossed, and whether that is inside of its ring: what is behind it is seen through it only.
bool behind(vec3 d, float t, out float near) {
	near = 1e3;
	if (Gate.w <= 0.0) return false;
	float k = dot(d, Front);
	if (abs(k) < 1e-4) return false;
	float at = dot(Gate.xyz - Eye.xyz, Front) / k;
	near = (at - t) * abs(k);
	return t > at && at > 0.0 && length(Eye.xyz + d * at - Gate.xyz) > Gate.w;
}

// ------------------------------------------------------------------ in one piece

void whole(vec3 d) {
	mat3 m = mat3(Spin);
	vec3 e = m * Eye.xyz, v = m * d, s = m * Sun, n, col = vec3(0.0);
	vec2 in_ = cube(e, v, 1.0, n);
	bool hit = in_.y >= in_.x && in_.y > 0.0;
	float mid = (in_.x + in_.y) * 0.5, t = hit ? max(in_.x, 0.0) : mid, cut;
	float near = 1.0;
	if (!hit) {                                       // where the line comes closest to the cube: the way there falls and then rises, so halving finds it
		float lo = 0.0, hi = length(e) + 2.0;
		for (int i = 0; i < 18; i++) {
			float a = mix(lo, hi, 0.4), b = mix(lo, hi, 0.6);
			vec3 p = max(abs(e + v * a) - 1.0, 0.0), q = max(abs(e + v * b) - 1.0, 0.0);
			if (dot(p, p) < dot(q, q)) hi = b;
			else lo = a;
		}
		t = (lo + hi) * 0.5;
		near = smoothstep(0.0, 0.55, 1.0 - length(max(abs(e + v * t) - 1.0, 0.0)) / max(0.02, length(max(abs(e) - 1.0, 0.0))));       // nothing glows behind one's back
	}
	vec3 at = e + v * t, off = max(abs(at) - 1.0, 0.0) * sign(at);
	float limb = hit ? 0.0 : length(off), own = hit ? 1.0 : 1.0 - smoothstep(0.0, t * Fade.y * 1.2, limb);
	if (behind(d, t, cut)) discard;
	// air around it, brightest just above the edge and on the side of the sun
	float sunny = smoothstep(-0.5, 0.5, dot(off / max(limb, 1e-4), s));
	float halo = near * exp(-limb * 26.0) * 0.80 + near * exp(-limb * 6.0) * 0.13;
	vec3 glow = Air * halo * (sunny * 1.15 + 0.05) * (1.0 + 1.5 * Harm.z) + Rift * (0.25 * Harm.y + 0.9 * Harm.z) * (exp(-limb * 9.0) * 0.7 + exp(-limb * 2.2) * 0.20) * near;
	if (own > 0.0) {
		if (!hit) {                                   // the last part of a pixel belongs to the edge
			vec3 a = abs(at);
			n = sign(at) * vec3(a.x >= a.y && a.x >= a.z, a.y > a.x && a.y >= a.z, a.z > a.x && a.z > a.y);
		}
		vec3 g = clamp(at, -1.0, 1.0), b = bent(g, n);
		float night, face = max(0.0, -dot(n, v)), mu = dot(b, s);
		vec3 lit = surface(g, b, s, v, night);
		float thick = pow(1.0 - face, 3.0);
		lit = mix(lit, Air * (1.05 * smoothstep(-0.25, 0.5, mu) + 0.02), 0.07 + 0.50 * thick);
		vec3 rim = 1.0 - abs(g);                      // the second smallest: distance to the nearest edge of the cube
		float edge = min(max(rim.x, min(rim.y, rim.z)), max(rim.y, rim.z));
		lit += Air * exp(-edge * 42.0) * (0.35 * smoothstep(-0.2, 0.4, mu) + 0.02);
		if (Harm.y > 0.0) {                           // it begins to come apart where its blocks meet
			float w = Harm.y;
			vec3 q = (g * 0.5 + 0.5) * 4.0 + 0.10 * (vec3(noise(floor(g * 24.0) * 0.37), noise(floor(g * 24.0) * 0.37 + 5.0), noise(floor(g * 24.0) * 0.37 + 9.0)) - 0.5), c = abs(fract(q + 0.5) - 0.5) + abs(n) * 9.0;
			float seam = min(c.x, min(c.y, c.z)), grown = smoothstep(1.0 - w * 1.25, 1.12 - w * 1.25, noise(g * 2.2 + 4.0) * 0.8 + 0.2);
			float line = 1.0 - smoothstep(0.0, 0.010 + 0.075 * w * (0.4 + noise(floor(g * 40.0) * 0.6)), seam);
			lit = mix(lit, molten(g * 2.0, Fade.z) * 1.3 + Rift * 0.6, line * grown);
			lit += (vec3(1.0, 0.35, 0.08) + Rift * 0.4) * exp(-seam * 13.0) * grown * w * 0.6;
		}
		lit += (vec3(1.5, 0.45, 0.12) + Rift * 0.3) * Harm.z * (0.25 + exp(-edge * 7.0) * 1.1 + thick * 0.8) * (0.6 + 0.6 * noise(g * 7.0 + Fade.z * 0.4));
		col = lit;
	}
	// light of the gate on what comes out of it, and a bright seam where it is cut
	if (Gate.w > 0.0) {
		float seam = abs(cut);
		col += (Rift * 1.3 + 0.25) * (exp(-seam * 20.0) * 1.3 + exp(-max(cut, 0.0) * 2.6) * 0.16);
		if (cut < 0.0) col = mix(col, Rift * 0.30 + Air * 0.10, 0.22 * (1.0 - exp(cut * 0.8)));
	}
	col = tone(mix(glow, col + glow * 0.10, own));
	if (own <= 0.0) {
		if (dot(col, vec3(1.0)) < 0.004) discard;
		fragColor = vec4(col * Fade.x, 0.0);
		return;
	}
	float a = Fade.x, solid = mix(Fade.w, 1.0, clamp(max(col.r, max(col.g, col.b)) * 1.7, 0.0, 1.0)) * own;
	col = mix(col, Sky.rgb, Sky.a * own * 0.75);
	fragColor = vec4(col * a, a * solid);
}

// ------------------------------------------------------------------ in pieces

mat3 about(vec3 a, float w) {
	float c = cos(w), s = sin(w), k = 1.0 - c;
	return mat3(c + a.x * a.x * k, a.y * a.x * k + a.z * s, a.z * a.x * k - a.y * s, a.x * a.y * k - a.z * s, c + a.y * a.y * k, a.z * a.y * k + a.x * s, a.x * a.z * k + a.y * s, a.y * a.z * k - a.x * s, c + a.z * a.z * k);
}

void broken(vec3 d) {
	float x = Harm.x, size = 1.8 + x * 2.1 + x * x * 0.6;
	mat3 m = mat3(Spin);
	vec3 e = m * Eye.xyz, v = m * d, s = m * Sun, col = vec3(0.0), n = vec3(0.0), q = vec3(0.0), own = vec3(0.0), id = vec3(0.0);
	float b = dot(e, v), disc = b * b - dot(e, e) + size * size, best = 1e9, alpha = 0.0, heat = exp(-x * 1.1), half_ = 0.25, soft = 0.0;
	if (disc > 0.0 && (b < 0.0 || dot(e, e) < size * size)) {
		// sixty-four blocks, every one with a way and a turn of its own
		for (int i = 0; i < 64; i++) {
			vec3 k = vec3(float(i & 3), float(i >> 2 & 3), float(i >> 4)), c = k * 0.5 - 0.75;
			float h = hash(k * 1.7 + 1.3 + Look.w), h2 = hash(k * 2.3 + 7.1), far = length(c) / 1.3;
			vec3 way = normalize(c + 0.35 * (vec3(h, h2, hash(k + 4.7)) - 0.5));
			vec3 p = c + way * (x * (0.22 + 0.95 * h) * (0.35 + 0.65 * far) + x * x * 0.42 * h2), to = p - e;
			float along = dot(to, v), r = 0.25 * (1.0 - 0.30 * clamp(x * (h2 - 0.2), 0.0, 1.0)), miss = dot(to, to) - along * along;
			if (along < 0.0 || miss > r * r * 3.1) continue;
			mat3 a = about(normalize(vec3(h - 0.5, h2 - 0.4, 0.6 - h)), x * (h + h2 - 1.0) * 2.4);
			vec3 f, le = -to * a, lv = v * a;
			vec2 t = cube(le, lv, r, f);
			if (t.y < t.x || t.x < 0.0 || t.x > best) continue;
			best = t.x;
			q = (le + lv * t.x) / r;                   // place on the block, -1..1
			own = a * f;
			n = f;
			id = k;
			half_ = r;
		}
		// and the small ones that fly ahead
		int many = Extra.x > 1.5 ? 72 : 36;
		for (int i = 0; i < many; i++) {
			float f0 = float(i), h = hash(vec3(f0, 3.1, Look.w)), h2 = hash(vec3(f0 * 1.3, 8.4, 2.0)), y = 1.0 - (f0 + 0.5) * 2.0 / float(many), a = f0 * 2.399963;
			vec3 way = normalize(vec3(cos(a) * sqrt(1.0 - y * y), y, sin(a) * sqrt(1.0 - y * y)) + 0.5 * (vec3(h, h2, h * h2) - 0.4));
			float r = (0.018 + 0.075 * h * h2) * smoothstep(0.0, 0.08, x);
			vec3 p = way * (0.9 + x * (0.9 + 1.9 * h2) + x * x * 0.6 * h), to = p - e;
			float along = dot(to, v), miss = dot(to, to) - along * along;
			if (along < 0.0 || along > best || miss > r * r * 3.1) continue;
			mat3 w = about(normalize(vec3(h - 0.5, 0.3, h2 - 0.5)), x * 5.0 * (h - 0.3) + f0);
			vec3 f, le = -to * w, lv = v * w;
			vec2 t = cube(le, lv, r, f);
			if (t.y < t.x || t.x < 0.0 || t.x > best) continue;
			best = t.x;
			q = (le + lv * t.x) / r;
			own = w * f;
			n = f;
			id = vec3(-1.0, f0, h);
			half_ = r;
		}
		float cut;
		if (best < 1e8 && !behind(d, best, cut)) {
			vec3 lit, rock;
			float night, sun = max(0.0, dot(own, s)), g0 = id.x < 0.0 ? 5.0 : 15.0;
			vec3 cell = floor(q * g0 * 0.999) + id * 31.0;       // rock in blocks of its own
			float grain = hash(cell * 0.113 + 0.7);
			vec3 home = (id * 0.5 - 0.75) + q * 0.25;
			float deep = id.x < 0.0 ? 0.35 : 1.0 - max(abs(home.x), max(abs(home.y), abs(home.z)));
			rock = mix(vec3(0.20, 0.15, 0.13), vec3(0.36, 0.28, 0.24), grain) * mix(1.0, 0.45, deep);
			rock = mix(rock, Land * 0.45, (1.0 - smoothstep(0.02, 0.10, deep)) * 0.8);
			rock *= 0.16 + 1.25 * sun;
			rock += molten(home * 2.4 + grain * 0.15, Fade.z) * (smoothstep(0.25, 0.85, deep) * 1.15 + 0.35 * smoothstep(0.80, 1.0, grain)) * heat;
			bool skin = id.x >= 0.0 && dot(n, home) > 0.97;
			if (skin) lit = surface(home, normalize(own + 0.05 * q), s, v, night);
			else lit = rock;
			vec3 rim = 1.0 - abs(q);
			float edge = min(max(rim.x, min(rim.y, rim.z)), max(rim.y, rim.z));
			lit += (vec3(1.5, 0.5, 0.12) + Rift * 0.4) * heat * exp(-edge * (skin ? 11.0 : 7.0)) * 0.55;
			col = lit;
			alpha = 1.0;
		}
		// fire in the middle and dust all around
		float through = disc / (size * size), miss = length(e - v * b), front = alpha > 0.0 ? smoothstep(-0.9, 0.9, best + b) : 1.0;
		float dust = through * through * 0.50 * smoothstep(0.0, 0.5, x) * (0.4 + 0.9 * fbm((e - v * b) * 2.0 / size + Look.w, 4));
		col += (vec3(2.1, 0.72, 0.16) + Rift * 0.5) * heat * (exp(-miss * 3.2) * 1.5 + exp(-miss * 1.1) * 0.22) * (0.25 + 0.75 * front);
		col += (Air * 0.16 + Rift * 0.22 * heat + vec3(0.10, 0.07, 0.06)) * dust * (1.0 + 2.0 * heat);
		alpha = max(alpha, dust * 0.5);
	}
	// a ring of light that runs outwards
	float miss = length(Eye.xyz - d * min(0.0, dot(Eye.xyz, d))), w = 1.3 + x * 4.0;
	col += (Rift + 0.5) * exp(-pow((miss - w) * (5.5 / (1.0 + x)), 2.0)) * 0.60 * exp(-x * 1.7) * Harm.w;
	col += (vec3(2.4, 1.4, 0.7) + Rift) * exp(-miss * 0.9) * exp(-x * 9.0) * 2.4;
	float much = dot(col, vec3(1.0));
	if (alpha < 0.004 && much < 0.006) discard;
	col *= mix(smoothstep(0.006, 0.07, much), 1.0, clamp(alpha * 20.0, 0.0, 1.0));        // the glow ends softly, in the dark one sees every step
	col = tone(col);
	float a = Fade.x;
	fragColor = vec4(mix(col, Sky.rgb, Sky.a * alpha * 0.6) * a, a * alpha * mix(Fade.w, 1.0, clamp(max(col.r, max(col.g, col.b)) * 1.7, 0.0, 1.0)));
}

void main() {
	vec3 d = normalize(ray);
	// nothing of it can be seen behind one's back, unless one is in the middle of it; its light fades on the way there
	float far = length(Eye.xyz), reach = Harm.x > 0.0 ? 1.8 + Harm.x * 2.1 + Harm.x * Harm.x * 0.6 : 1.8, c = dot(Eye.xyz, d) / max(far, 1e-4), back = smoothstep(reach, reach * 1.35, far) * smoothstep(-0.15, 0.35, c);
	if (back >= 1.0) discard;
	if (Harm.x > 0.0) broken(d);
	else whole(d);
	fragColor *= 1.0 - back;
}
