#version 150

// The gate in the sky another Earth comes through: a ring of light around a whirl, and behind it the night of another universe.
uniform vec3 Rift, Air;
uniform vec4 Gate;          // middle of it from the camera, radius
uniform vec3 Front;         // the side one looks at
uniform vec4 Look;          // how far it is open 0..1, anger 0..1, number, detail 0..3
uniform vec4 Time;          // seconds, surge, flash over the whole sky, size of a pixel
uniform vec4 Sky;           // colour of the air in front of it, how much of it

in vec3 ray;
out vec4 fragColor;

float hash(vec2 p) {
	vec3 q = fract(vec3(p.xyx) * 0.1031);
	q += dot(q, q.yzx + 33.33);
	return fract((q.x + q.y) * q.z);
}

float noise(vec2 x) {
	vec2 i = floor(x), f = fract(x);
	f = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

float fbm(vec2 p, int n) {
	float s = 0.0, a = 0.5;
	for (int i = 0; i < n; i++) {
		s += a * noise(p);
		p = mat2(1.6, 1.2, -1.2, 1.6) * p + 3.1;
		a *= 0.5;
	}
	return s;
}

mat2 turn(float a) {
	float c = cos(a), s = sin(a);
	return mat2(c, s, -s, c);
}

// The whirl. Without a seam: it is noise in the plane, wound up around the middle.
float whirl(vec2 p, float r, float wind, float speed, float size, int n) {
	vec2 q = turn(wind / (r + 0.22) - Time.x * speed) * p;
	return fbm(q * size + Look.z * 7.0, n);
}

void main() {
	vec3 d = normalize(ray);
	float k = dot(d, Front), up = smoothstep(-0.05, 0.10, d.y);
	vec3 col = (Rift * 0.6 + 0.35) * Time.z * 0.30;
	float alpha = 0.0;
	if (Gate.w > 0.0 && k < -1e-3) {
		float t = dot(Gate.xyz, Front) / k;
		if (t > 0.0) {
			vec3 u = normalize(cross(Front, vec3(0.13, 1.0, 0.07))), v = cross(Front, u);
			vec3 o = d * t - Gate.xyz;
			vec2 p = vec2(dot(o, u), dot(o, v)) / Gate.w;
			float r = length(p), a = atan(p.y, p.x), px = t * Time.w / Gate.w / max(0.2, -k);
			vec2 on = p / max(r, 1e-4);
			int n = Look.w > 1.5 ? 5 : 4;
			// the ring is never at rest
			float wob = (noise(on * 2.3 + Time.x * 0.45) - 0.5) * 0.10 + (noise(on * 7.0 - Time.x * 0.9) - 0.5) * 0.045 * (1.0 + Look.y);
			float e = r - 1.0 - wob, surge = 1.0 + 0.9 * Time.y;
			if (e < 0.06) {
				float w1 = whirl(p, r, 2.6, 0.30, 2.2, n), w2 = whirl(p, r, 3.6, 0.52, 4.6, n - 1);
				float arms = smoothstep(0.42, 0.78, w1) * 0.8 + smoothstep(0.50, 0.80, w2) * 0.5;
				float wall = smoothstep(0.30, 1.0, r);
				// three sheets that lie ever deeper, with the stars of the other side between them
				vec3 deep = Rift * 0.018 + Air * 0.010;
				for (int i = 1; i <= 3; i++) {
					float z = float(i) * 0.55, s = t * (1.0 + 0.0) ;
					vec3 b = d * (s + z * Gate.w / max(0.25, -k)) - Gate.xyz;
					vec2 q = vec2(dot(b, u), dot(b, v)) / Gate.w / (1.0 + z * 0.35);
					float rr = length(q);
					deep += (Rift * 0.85 + Air * 0.25) * smoothstep(0.50, 0.85, whirl(q, rr, 2.2 + 0.7 * z, 0.22 + 0.10 * z, 2.4 + z, n - 1)) * smoothstep(0.35, 1.05, rr) * 0.42 / (0.6 + z);
					vec2 c = floor(q * 46.0), f = fract(q * 46.0) - 0.5;
					float star = step(0.965, hash(c + float(i) * 17.0)) * smoothstep(0.22, 0.06, max(abs(f.x), abs(f.y)));
					deep += star * (0.5 + 0.5 * sin(Time.x * 2.0 + hash(c) * 40.0)) * 0.55 * smoothstep(0.02, 0.006, px);
				}
				vec3 in_ = deep + (Rift * 1.25 + Air * 0.15) * arms * wall * wall * (0.55 + 0.25 * Look.y) * surge;
				in_ += Rift * pow(r, 7.0) * 0.55 * surge;
				float cover = 1.0 - smoothstep(-0.02 - px, 0.02 + px, e);
				col = mix(col, in_, cover);
				alpha = cover * 0.97;
			}
			// the ring itself: a white-hot line, a wide glow, flames that are torn off
			float line = exp(-pow(e / (0.016 + 0.010 * noise(on * 9.0 + Time.x * 2.0) + px), 2.0)), fire = fbm(vec2(r * 3.4 - Time.x * 0.55, 0.0) + on * 3.1, n);
			float flame = smoothstep(0.40, 0.85, fire) * exp(-max(e, 0.0) * 4.2) * smoothstep(-0.10, 0.02, e);
			vec3 light = (Rift * 1.6 + 0.85) * line * 1.25 + (Rift * 1.2 + Air * 0.15) * (exp(-abs(e) * 15.0) * 0.55 + flame * 0.85) + Rift * exp(-max(e, 0.0) * 2.3) * 0.11 * smoothstep(-0.2, 0.0, e);
			col += light * surge;
			alpha = max(alpha, clamp(line * 0.8 + flame * 0.30, 0.0, 1.0));
			// blocks of light that circle it
			if (Gate.w / t > 0.05) for (int i = 0; i < 26; i++) {
				float f = float(i), h = hash(vec2(f, 2.7)), h2 = hash(vec2(f, 9.1)), way = f * 2.399 + Time.x * (0.10 + 0.22 * h) * (h2 > 0.25 ? 1.0 : -1.0), far = 1.06 + 0.42 * h2 + 0.05 * sin(Time.x * 0.8 + f);
				vec2 q = turn(-Time.x * (0.3 + h) - f) * (p - vec2(cos(way), sin(way)) * far);
				float half_ = 0.006 + 0.020 * h * h2 + 0.5 * px, b = max(abs(q.x), abs(q.y));
				float body = 1.0 - smoothstep(half_ - px, half_ + px, b);
				col += (Rift * 1.3 + 0.55) * body * 0.9 + Rift * exp(-b * 60.0) * 0.14;
				alpha = max(alpha, body * 0.85);
			}
		}
	}
	col = pow(1.0 - exp(-col * 1.5), vec3(1.0 / 2.2));
	col = mix(col, Sky.rgb, Sky.a * alpha);
	float much = alpha + dot(col, vec3(1.0));
	if (much < 0.006) discard;
	col *= mix(smoothstep(0.0, 0.16, max(col.r, max(col.g, col.b))), 1.0, alpha);           // no visible end of the glow
	fragColor = vec4(col, alpha) * Look.x * mix(up, 1.0, 0.0);
}
