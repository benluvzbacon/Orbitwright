#version 150

// The Earth: a cube, its upper face the real world around the pilot. Lengths are halves of its edge, axes those of the cube.
uniform sampler2D Sampler0; // upper face: colour, alpha 0 = water, .55 = plain .. 1 = mountains
uniform sampler2D Sampler1; // the whole cube, octahedral
uniform sampler2D Sampler2; // the same two before a new chart arrived
uniform sampler2D Sampler3;
uniform sampler2D Sampler4; // clouds, octahedral
uniform sampler2D Sampler5; // four tiling noises
uniform mat4 Spin;          // world axes -> axes of the cube
uniform mat4 PV;
uniform vec4 Eye;           // camera from the centre
uniform vec3 Sun;
uniform vec4 Shift;         // middle of the upper face on the chart, on the one before (blocks)
uniform vec4 Fade;          // all, new chart over old, space (0 ground .. 1 space), clouds
uniform vec4 Cover;         // over real terrain: amount everywhere, starts at, complete at (blocks), depth factor; x < 0: behind it
uniform vec4 Haze;
uniform vec4 Extra;         // haze from, haze to, size of a pixel (radians), -
uniform vec4 Light;         // light on the ground, drift of the clouds, city lights, tone of the map where it meets real blocks

in vec3 ray;
out vec4 fragColor;

const float R = 8192.0, SPAN = 16384.0, H = 0.0046, TOP = 0.036, SHEET = 0.013;
const vec3 RAY = vec3(0.050, 0.118, 0.290);
const float MIE = 0.016;

vec2 octa(vec3 d) {
	d /= abs(d.x) + abs(d.y) + abs(d.z);
	vec2 p = d.xz;
	if (d.y < 0.0) p = (1.0 - abs(p.yx)) * vec2(p.x >= 0.0 ? 1.0 : -1.0, p.y >= 0.0 ? 1.0 : -1.0);
	return p * 0.5 + 0.5;
}

vec4 tile(vec2 p, float size, float foot) {
	return textureLod(Sampler5, p / size, max(0.0, log2(foot * 256.0 / size)));
}

// Where a line enters a cube around the origin and where it leaves it; the face it enters through.
vec2 cube(vec3 e, vec3 d, float half_, out vec3 n) {
	vec3 i = 1.0 / (d + vec3(equal(d, vec3(0.0))) * 1e-9), m = e * i, k = abs(i) * half_, lo = -m - k, hi = -m + k;
	float a = max(lo.x, max(lo.y, lo.z));
	n = -sign(d) * vec3(lo.x >= a, lo.y >= a && lo.x < a, lo.z >= a && lo.x < a && lo.y < a);
	return vec2(a, min(hi.x, min(hi.y, hi.z)));
}

// How much of a pixel such a cube covers: all of it where it is hit, less where it is just missed.
float covered(vec3 e, vec3 d, float half_, vec2 t) {
	if (t.y >= t.x) return t.x > 0.0 ? 1.0 : 0.0;
	float mid = (t.x + t.y) * 0.5;
	return t.y > 0.0 ? 1.0 - smoothstep(0.0, mid * Extra.z * 1.2, length(max(abs(e + d * mid) - half_, 0.0))) : 0.0;
}

// Place on a face, and a vector laid down on it.
vec2 flat_(vec3 v, vec3 n) {
	return abs(n.y) > 0.5 ? v.xz : abs(n.x) > 0.5 ? v.zy : v.xy;
}

vec4 chart(sampler2D land, sampler2D globe, vec3 g, vec2 p, bool top, float foot) {
	vec2 w = (tile(p, 230.0, foot).xy - 0.5) * 34.0 + (tile(p, 61.0, foot).zy - 0.5) * 12.0;
	w += (tile(p, 1100.0, foot).yz - 0.5) * 120.0 * Fade.z;
	float far = 1.0;
	vec4 a = vec4(0.0), b = vec4(0.0);
	if (top) {
		vec2 uv = (p + w) / SPAN + 0.5, q = abs(uv - 0.5);
		far = smoothstep(0.480, 0.497, max(q.x, q.y));
		if (far < 1.0) a = textureLod(land, uv, max(0.0, log2(foot / 16.0)));
	}
	if (far > 0.0) b = textureLod(globe, octa(g + vec3(w.x, w.y, w.x + w.y) * 0.7 / R), max(0.0, log2(foot / 52.0)));
	return mix(a, b, far);
}

float hills(vec2 p, float foot) {
	return tile(p, 760.0, foot).y * 0.55 + tile(p, 230.0, foot).x * 0.3 + tile(p, 71.0, foot).z * 0.15;
}

// one face of the layer of clouds
float sheet(float base, vec2 q, float foot) {
	vec2 bend = (tile(q, 2100.0, foot).xz - 0.5) * 420.0;
	float fine = tile(q + bend, 3700.0, foot).z * 0.36 + tile(q.yx + bend, 1290.0, foot).x * 0.28 + tile(q + bend * 0.6, 410.0, foot).z * 0.19 + tile(q, 131.0, foot).x * 0.11 + tile(q, 47.0, foot).z * 0.06 - 0.5;
	float veil = smoothstep(0.50, 0.90, base * 1.1 + (tile(q * vec2(0.45, 1.0) + bend, 2600.0, foot).y - 0.5) * 0.55) * 0.07;
	return max(veil, smoothstep(0.64, 0.84, base * 1.22 - 0.125 + fine * 0.98));
}

// Clouds over a point of the cube. Around an edge the two faces melt into each other.
float cloud(vec3 g, float foot) {
	g /= max(abs(g.x), max(abs(g.y), abs(g.z)));
	float a = Light.y, c = cos(a * 0.6), s = sin(a * 0.6), base = textureLod(Sampler4, octa(vec3(g.x * c - g.y * s, g.x * s + g.y * c, g.z)), max(0.0, log2(foot / 26.0))).r, sum = 0.0;
	vec3 w = pow(abs(g), vec3(40.0));
	w /= w.x + w.y + w.z;
	float move = a * R;
	if (w.y > 0.02) sum += w.y * sheet(base, g.xz * R - vec2(move, 0.0) + sign(g.y) * 3100.0, foot);
	if (w.x > 0.02) sum += w.x * sheet(base, g.zy * R - vec2(0.0, move) + sign(g.x) * 5300.0, foot);
	if (w.z > 0.02) sum += w.z * sheet(base, g.xy * R - vec2(move, 0.0) + sign(g.z) * 7700.0, foot);
	return sum;
}

vec3 toned(vec3 c) {
	c = pow(1.0 - exp(-c * 1.18), vec3(1.0 / 2.2));
	return mix(c, c * c * (3.0 - 2.0 * c), 0.38);
}

void main() {
	vec3 look = normalize(ray), d = mat3(Spin) * look, e = mat3(Spin) * Eye.xyz, s = mat3(Spin) * Sun, n, n2, n3;
	vec2 in_ = cube(e, d, 1.0, n), over_ = cube(e, d, 1.0 + SHEET, n2), air_ = cube(e, d, 1.0 + TOP, n3);
	float rim = covered(e, d, 1.0, in_), rim2 = covered(e, d, 1.0 + SHEET, over_);
	bool hit = rim > 0.0;
	float space = Fade.z, t1 = 1e9, much = 0.0;
	vec3 simple = vec3(0.0), col = vec3(0.0);
	gl_FragDepth = 1.0;

	if (hit) {
		float t = min(in_.x, (in_.x + in_.y) * 0.5);
		t1 = t;
		vec3 g = clamp(e + d * t, -1.0, 1.0);
		float dist = R * length(d.xz) * t;
		if (Cover.x >= 0.0) {
			much = max(Cover.x, smoothstep(Cover.y, Cover.z, dist));
			if (much <= 0.0) discard;
			vec4 at = PV * vec4(look * t * R * Cover.w, 1.0);
			gl_FragDepth = clamp(at.z / at.w * 0.5 + 0.5, 0.0, 1.0);
		}
		// edges are a little worn, and every face is a little round: otherwise light would fall on all of it alike
		vec3 worn = pow(abs(g), vec3(90.0)) * sign(g), bent = normalize(normalize(worn) + 0.13 * (g - n * dot(g, n)));
		float slant = max(0.06, -dot(n, d)), foot = t * R * Extra.z * mix(1.0, 1.0 / slant, 0.35), mu = dot(bent, s);
		bool top = n.y > 0.5;
		vec2 place = flat_(g, n) * R, p = top ? place + Shift.xy : place + n.x * 2900.0 + n.z * 6100.0 + n.y * 900.0, toward = flat_(s, n);
		vec4 c = chart(Sampler0, Sampler1, g, p, top, foot);
		if (Fade.y < 1.0) c = mix(chart(Sampler2, Sampler3, g, top ? place + Shift.zw : p, top, foot), c, Fade.y);
		float land = smoothstep(0.16, 0.40, c.a), rough = clamp((c.a - 0.55) / 0.45, 0.0, 1.0);

		float step_ = max(9.0, foot * 1.5), rise = hills(p, foot) - hills(p + toward * step_, foot);
		float relief = 1.0 + clamp(rise * (90.0 / step_) * (0.20 + 1.1 * rough), -0.45, 0.5) * land;
		float tone = 1.0 + ((tile(p, 173.0, foot).x - 0.5) * 0.55 + (tile(p, 41.0, foot).z - 0.5) * 0.35) * mix(0.16, 0.6, land);
		vec3 ground = c.rgb * tone;

		simple = ground * mix(1.0, relief, 0.5) * Light.x * Light.w;
		float air = Haze.a * (0.08 + 0.92 * smoothstep(Extra.x, Extra.y, dist));
		simple = mix(simple, Haze.rgb, air);

		if (space > 0.0) {
			vec3 lin = pow(ground, vec3(2.2));
			float grey = dot(lin, vec3(0.3, 0.55, 0.15));
			lin = mix(max(mix(vec3(grey), lin, 1.06), 0.0) * vec3(0.46, 0.455, 0.42), mix(lin * 0.7, vec3(0.004, 0.020, 0.062), 0.80), 1.0 - land);
			float shade = Fade.w > 0.0 && mu > -0.05 ? cloud(g + n * SHEET + (s - n * dot(s, n)) * SHEET / max(0.22, dot(s, n)), foot) * Fade.w : 0.0;
			vec3 through = exp(-(RAY + MIE) * 0.9 / (max(mu, 0.0) + 0.055));
			float day = smoothstep(-0.03, 0.06, mu);
			vec3 sun = through * max(mu, 0.0) * 3.1 * day, sky = vec3(0.07, 0.11, 0.20) * (0.10 + 0.90 * smoothstep(-0.16, 0.30, mu));
			col = lin * (sun * relief * (1.0 - 0.72 * shade) + sky);
			// the sun on the water
			vec3 half0 = normalize(s - d);
			float nh = max(0.0, dot(n, half0)), ripple = 0.8 + 0.7 * (tile(p, 420.0, foot).y - 0.5);
			float fresnel = 0.03 + 0.97 * pow(1.0 - max(0.0, -dot(n, d)), 5.0);
			col += through * day * (pow(nh, 90.0) * 0.55 + pow(nh, 700.0) * 1.6) * ripple * (0.35 + 3.0 * fresnel) * (1.0 - land) * (1.0 - shade);
			// cities on the night side
			float town = smoothstep(0.35, 0.85, tile(p, 1250.0, foot).a) * smoothstep(0.42, 0.62, tile(p, 4100.0, foot).x) * land * (1.0 - rough);
			col += vec3(1.0, 0.60, 0.25) * town * (1.0 - smoothstep(-0.12, 0.02, mu)) * 1.6 * Light.z;
			col += lin * vec3(0.006, 0.009, 0.016);
		}
	} else if (Cover.x >= 0.0) discard;

	float alpha = rim;
	if (space > 0.0 && Fade.w > 0.0 && rim2 > 0.0) {
		vec3 g = e + d * over_.x, worn = pow(abs(g) / (1.0 + SHEET), vec3(90.0)) * sign(g);
		float foot = over_.x * R * Extra.z * mix(1.0, 1.0 / max(0.06, -dot(n2, d)), 0.35), over = cloud(g, foot) * smoothstep(0.02, 0.22, -dot(n2, d));
		if (over > 0.003) {
			float mu = dot(normalize(normalize(worn) + 0.13 * (g - n2 * dot(g, n2))), s), day = smoothstep(-0.03, 0.06, mu), thick = cloud(g + (s - n2 * dot(s, n2)) * 0.0026, foot);
			vec3 through = exp(-(RAY + MIE) * 0.9 / (max(mu, 0.0) + 0.055)), sun = through * max(mu, 0.0) * 3.1 * day, sky = vec3(0.07, 0.11, 0.20) * (0.10 + 0.90 * smoothstep(-0.16, 0.30, mu));
			vec3 white = vec3(1.06, 1.08, 1.12) * (sun * (0.92 - 0.50 * clamp(thick - over * 0.72, 0.0, 1.0)) + sky * 1.25) + vec3(0.0018, 0.0026, 0.0045);
			over *= 0.96 * Fade.w * rim2;
			// what is hidden behind them has no edge any more
			col = mix(hit ? col : vec3(0.0), white, over);
			if (!hit) alpha = over;
		}
	}
	vec3 glow = vec3(0.0);
	float veil = 0.0;
	if (space > 0.0 && air_.y > max(air_.x, 0.0)) {
		const int N = 16;
		float a0 = max(0.0, air_.x), a1 = min(t1, air_.y), jitter = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
		float dt = (a1 - a0) / float(N), od = 0.0, mu = dot(d, s);
		vec3 sum = vec3(0.0);
		for (int i = 0; i < N; i++) {
			vec3 q = e + d * (a0 + dt * (float(i) + 0.25 + 0.5 * jitter)), out_ = max(abs(q) - 1.0, 0.0), none;
			float h = length(out_), rho = exp(-h / H) * smoothstep(TOP, TOP * 0.7, h) * dt / H, up = dot(out_ * sign(q), s) / max(h, 1e-5);
			od += rho * 0.5;
			// the cube throws its shadow through the air
			vec2 b = cube(q, s, 1.0, none);
			float free = b.y > 0.0 ? smoothstep(0.05, -0.05, b.y - max(b.x, 0.0)) : 1.0;
			vec3 tau = exp(-(RAY + MIE) * (od + exp(-h / H) / (max(up, 0.0) + 0.07))) * free;
			od += rho * 0.5;
			sum += tau * rho;
		}
		vec3 T = exp(-(RAY + MIE) * od);
		float g = 0.78, m = 0.119 * (1.0 - g * g) / pow(max(1e-4, 1.0 + g * g - 2.0 * g * mu), 1.5);
		glow = sum * (RAY * 0.0597 * (1.0 + mu * mu) + MIE * m) * 6.4;
		col *= T;
		veil = 1.0 - (T.r + T.g + T.b) / 3.0;
	}
	vec3 lit = toned(col + glow);
	if (Cover.x >= 0.0) {
		fragColor = vec4(mix(simple, lit, space) * much * Fade.x, much * Fade.x);
	} else {
		// beside the cube only its air is left
		vec3 full = mix(simple, lit, space);
		float thin = max(veil, min(1.0, max(lit.r, max(lit.g, lit.b)) * 1.5)) * space;
		vec4 inside = vec4(full, 1.0), beside = vec4(toned(col * alpha + glow) * space, max(thin * (1.0 - alpha), alpha));
		fragColor = (hit ? mix(beside, inside, rim) : beside) * Fade.x;
		if (fragColor.a <= 0.002) discard;
	}
	fragColor.rgb += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0 * fragColor.a;
}
