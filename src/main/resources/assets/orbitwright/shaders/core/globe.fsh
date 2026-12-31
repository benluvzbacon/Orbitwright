#version 150

uniform sampler2D Sampler0; // land below: colour, alpha 0 = water, .55 = plain .. 1 = mountains
uniform sampler2D Sampler1; // the whole globe, octahedral
uniform sampler2D Sampler2; // the same two before a new chart arrived
uniform sampler2D Sampler3;
uniform sampler2D Sampler4; // clouds, octahedral
uniform sampler2D Sampler5; // four tiling noises
uniform mat4 Spin;          // world axes -> axes of the chart
uniform mat4 SpinOld;
uniform mat4 PV;
uniform vec4 Eye;           // camera in radii from the centre, squared length - 1
uniform vec3 Sun;
uniform vec4 Fade;          // all, new chart over old, space (0 ground .. 1 space), clouds
uniform vec4 Cover;         // over real terrain: amount everywhere, starts at, complete at (blocks), depth factor; x < 0: behind it
uniform vec4 Haze;
uniform vec4 Extra;         // haze from, haze to, size of a pixel (radians), weight of the chart of the land below
uniform vec4 Light;         // light on the ground, drift of the clouds, city lights, tone of the map where it meets real blocks

in vec3 ray;
out vec4 fragColor;

const float R = 9770.0, SPAN = 8192.0, H = 0.0036, TOP = 0.030;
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

// Point of the globe -> blocks from the centre of the chart, true to length and direction from there.
vec2 plane(vec3 g) {
	float s = length(g.xz);
	return s < 1e-7 ? vec2(0.0) : g.xz / s * atan(s, g.y) * R;
}

vec4 chart(sampler2D land, sampler2D globe, vec3 g, vec2 p, float foot) {
	vec2 w = (tile(p, 230.0, foot).xy - 0.5) * 34.0 + (tile(p, 61.0, foot).zy - 0.5) * 12.0;
	w += (tile(p, 1100.0, foot).yz - 0.5) * 120.0 * Fade.z;
	vec2 uv = (p + w) / SPAN + 0.5, q = abs(uv - 0.5);
	float far = max(smoothstep(0.38, 0.485, max(q.x, q.y) + (tile(p, 1500.0, foot).x - 0.5) * 0.10), 1.0 - Extra.w);
	vec4 a = vec4(0.0), b = vec4(0.0);
	if (far < 1.0) a = textureLod(land, uv, max(0.0, log2(foot / 16.0)));
	if (far > 0.0) b = textureLod(globe, octa(normalize(g + vec3(w.x, 0.0, w.y) * 3.0 / R)), max(0.0, log2(foot / 62.0)));
	return mix(a, b, far);
}

float hills(vec2 p, float foot) {
	return tile(p, 760.0, foot).y * 0.55 + tile(p, 230.0, foot).x * 0.3 + tile(p, 71.0, foot).z * 0.15;
}

float cloud(vec3 g, vec2 p, float foot) {
	float a = Light.y, c = cos(a), s = sin(a);
	vec3 m = vec3(g.x * c - g.y * s, g.x * s + g.y * c, g.z);
	vec2 q = p - vec2(a * R, 0.0);
	float base = textureLod(Sampler4, octa(m), max(0.0, log2(foot / 31.0))).r;
	vec2 bend = (tile(q, 2100.0, foot).xz - 0.5) * 420.0;
	float fine = tile(q + bend, 3700.0, foot).z * 0.36 + tile(q.yx + bend, 1290.0, foot).x * 0.28 + tile(q + bend * 0.6, 410.0, foot).z * 0.19 + tile(q, 131.0, foot).x * 0.11 + tile(q, 47.0, foot).z * 0.06 - 0.5;
	float veil = smoothstep(0.50, 0.90, base * 1.1 + (tile(q * vec2(0.45, 1.0) + bend, 2600.0, foot).y - 0.5) * 0.55) * 0.20;
	return max(veil, smoothstep(0.60, 0.92, base * 1.22 - 0.125 + fine * 0.98));
}

// Air between a point and the sun, in units of the air straight above the sea (Schueler's approximation of the Chapman function).
float chapman(float x, float h, float c) {
	float k = sqrt(x + h);
	if (c >= 0.0) return k / (k * c + 1.0) * exp(-h);
	float x0 = sqrt(max(0.0, 1.0 - c * c)) * (x + h);
	return min(500.0, 2.0 * sqrt(x0) * exp(min(6.0, x - x0)) - k / (1.0 - k * c) * exp(-h));
}

vec3 toned(vec3 c) {
	c = pow(1.0 - exp(-c * 1.18), vec3(1.0 / 2.2));
	return mix(c, c * c * (3.0 - 2.0 * c), 0.38);
}

void main() {
	vec3 d = normalize(ray);
	float b = dot(Eye.xyz, d), disc = b * b - Eye.w;
	bool hit = b < 0.0 && disc > 0.0;
	float space = Fade.z, t1 = 1e9;
	vec3 simple = vec3(0.0), col = vec3(0.0);
	gl_FragDepth = 1.0;

	if (hit) {
		float t = Eye.w / (-b + sqrt(disc));
		t1 = t;
		vec3 n = normalize(Eye.xyz + d * t), up = normalize(Eye.xyz);
		float dist = R * atan(length(cross(up, n)), dot(up, n));
		if (Cover.x >= 0.0) {
			float a = max(Cover.x, smoothstep(Cover.y, Cover.z, dist));
			if (a <= 0.0) discard;
			vec4 at = PV * vec4(d * t * R * Cover.w, 1.0);
			gl_FragDepth = clamp(at.z / at.w * 0.5 + 0.5, 0.0, 1.0);
			fragColor.a = a;
		}
		float slant = max(0.06, -dot(n, d)), foot = t * R * Extra.z * mix(1.0, 1.0 / slant, 0.35);
		vec3 g = mat3(Spin) * n, s = mat3(Spin) * Sun;
		vec2 p = plane(g);
		vec4 c = chart(Sampler0, Sampler1, g, p, foot);
		if (Fade.y < 1.0) {
			vec3 o = mat3(SpinOld) * n;
			c = mix(chart(Sampler2, Sampler3, o, plane(o), foot), c, Fade.y);
		}
		float land = smoothstep(0.16, 0.40, c.a), rough = clamp((c.a - 0.55) / 0.45, 0.0, 1.0);

		// direction of the sun along the ground
		float th = length(p) / R;
		vec2 e = th > 1e-6 ? p / (th * R) : vec2(1.0, 0.0);
		vec2 toward = e * dot(s, vec3(cos(th) * e.x, -sin(th), cos(th) * e.y)) + vec2(-e.y, e.x) * dot(s, vec3(-e.y, 0.0, e.x));
		float mu = dot(n, Sun);

		float step = max(9.0, foot * 1.5), rise = hills(p, foot) - hills(p + toward * step, foot);
		float relief = 1.0 + clamp(rise * (90.0 / step) * (0.35 + 1.5 * rough), -0.55, 0.6) * land;
		float tone = 1.0 + ((tile(p, 173.0, foot).x - 0.5) * 0.55 + (tile(p, 41.0, foot).z - 0.5) * 0.35) * mix(0.16, 0.6, land);
		vec3 ground = c.rgb * tone;

		simple = ground * mix(1.0, relief, 0.5) * Light.x * Light.w;
		float air = Haze.a * (0.08 + 0.92 * smoothstep(Extra.x, Extra.y, dist));
		simple = mix(simple, Haze.rgb, air);

		if (space > 0.0) {
			vec3 lin = pow(ground, vec3(2.2));
			float grey = dot(lin, vec3(0.3, 0.55, 0.15));
			lin = mix(mix(vec3(grey), lin, 0.78) * vec3(0.60, 0.56, 0.47), mix(lin * 0.7, vec3(0.004, 0.020, 0.062), 0.80), 1.0 - land);
			float over = Fade.w > 0.0 ? cloud(g, p, foot) * Fade.w : 0.0;
			float shade = Fade.w > 0.0 ? cloud(normalize(g + s * 0.0045), p + toward * 44.0, foot) * Fade.w : 0.0;
			float thick = Fade.w > 0.0 ? cloud(normalize(g + s * 0.0022), p + toward * 21.0, foot) * Fade.w : 0.0;
			vec3 through = exp(-(RAY + MIE) * 0.9 / (max(mu, 0.0) + 0.055));
			float day = smoothstep(-0.03, 0.06, mu);
			vec3 sun = through * max(mu, 0.0) * 3.1 * day, sky = vec3(0.07, 0.11, 0.20) * smoothstep(-0.16, 0.30, mu);
			col = lin * (sun * relief * (1.0 - 0.72 * shade) + sky);
			// the sun on the water
			vec3 half0 = normalize(Sun - d);
			float nh = max(0.0, dot(n, half0)), ripple = 0.8 + 0.7 * (tile(p, 420.0, foot).y - 0.5);
			float fresnel = 0.03 + 0.97 * pow(1.0 - max(0.0, -dot(n, d)), 5.0);
			col += through * day * (pow(nh, 90.0) * 0.55 + pow(nh, 700.0) * 1.6) * ripple * (0.35 + 3.0 * fresnel) * (1.0 - land) * (1.0 - shade);
			vec3 white = vec3(1.06, 1.08, 1.12) * (sun * (0.92 - 0.50 * clamp(thick - over * 0.72, 0.0, 1.0)) + sky * 1.25);
			col = mix(col, white, over * 0.96);
			// cities on the night side
			float town = tile(p, 1250.0, foot).a * smoothstep(0.44, 0.66, tile(p, 4100.0, foot).x) * land * (1.0 - rough);
			col += vec3(1.0, 0.60, 0.25) * town * town * (1.0 - smoothstep(-0.12, 0.02, mu)) * (1.0 - over * 0.85) * 1.1 * Light.z;
			col += lin * vec3(0.006, 0.009, 0.016) + over * vec3(0.0018, 0.0026, 0.0045);
		}
	} else if (Cover.x >= 0.0) discard;

	float alpha = hit ? 1.0 : 0.0;
	vec3 glow = vec3(0.0);
	if (space > 0.0) {
		float shell = Eye.w - (TOP * TOP + 2.0 * TOP), in2 = b * b - shell;
		if (in2 > 0.0) {
			float root = sqrt(in2), a0 = max(0.0, -b - root), a1 = min(t1, -b + root);
			if (a1 > a0) {
				const int N = 14;
				float dt = (a1 - a0) / float(N), od = 0.0, mu = dot(d, Sun);
				vec3 sum = vec3(0.0), sumM = vec3(0.0);
				for (int i = 0; i < N; i++) {
					vec3 q = Eye.xyz + d * (a0 + dt * (float(i) + 0.5));
					float len = length(q), h = max(0.0, (len - 1.0) / H), rho = exp(-h) * dt / H;
					od += rho * 0.5;
					vec3 tau = exp(-(RAY + MIE) * (od + chapman(1.0 / H, h, dot(q, Sun) / len)));
					od += rho * 0.5;
					sum += tau * rho;
				}
				vec3 T = exp(-(RAY + MIE) * od);
				float g = 0.78, m = 0.119 * (1.0 - g * g) / pow(max(1e-4, 1.0 + g * g - 2.0 * g * mu), 1.5);
				glow = sum * (RAY * 0.0597 * (1.0 + mu * mu) + MIE * m) * 8.6;
				col = col * T;
				if (!hit) alpha = 1.0 - (T.r + T.g + T.b) / 3.0;
			}
		}
	}
	vec3 lit = toned(col + glow);
	if (hit) {
		float a = (Cover.x >= 0.0 ? fragColor.a : 1.0) * Fade.x;
		fragColor = vec4(mix(simple, lit, space) * a, a);
	} else {
		float a = max(alpha, min(1.0, max(lit.r, max(lit.g, lit.b)) * 1.5)) * space * Fade.x;
		if (a <= 0.002) discard;
		fragColor = vec4(lit * space * Fade.x, a);
	}
	fragColor.rgb += (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0 * fragColor.a;
}
