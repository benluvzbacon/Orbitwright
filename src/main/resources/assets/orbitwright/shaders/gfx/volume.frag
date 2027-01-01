#include common
#include cloud
#include shadows
#include scene_distance

in vec2 uv;
out vec4 out0;   // light added, light let through
out vec4 out1;   // how far away, on average; how far away the scene is

uniform int Steps;     // through the clouds
uniform int Rays;      // along a beam of light
uniform int Turns;     // through a tornado
uniform float Far;     // as far as clouds are drawn

float henyey(float g, float c) { return (1.0 - g * g) / (12.566 * pow(max(1e-3, 1.0 + g * g - 2.0 * g * c), 1.5)); }

vec2 turn(vec2 p, float a) { float c = cos(a), s = sin(a); return vec2(c * p.x - s * p.y, s * p.x + c * p.y); }

/** The clouds turn around tornadoes, and give way to another Earth. @param p place relative to the camera @param alt height above it @param add more or fewer clouds @param ring light of the other Earth on their edge */
vec2 warp(vec2 p, float alt, inout float add, inout float ring) {
	if (Rift.w > 0.0 && alt > 0.0) {
		float way = alt / max(Rift.y, 0.10), wide = Rift.w * way;
		vec2 c = Rift.xz * way, v = p - c;
		float k = length(v) / wide;
		if (k < 6.0) {
			if (k < 3.0) {                                    // the edge is torn and winds inwards
				float w = atan(v.y, v.x) + 1.9 / (0.5 + k) - Cam.w * 0.05, torn = 0.45 * sin(w * 3.0 + 1.7) + 0.33 * sin(w * 7.0 - k * 3.0) + 0.22 * sin(w * 13.0 + k * 7.0);
				ring += exp(-(k - 1.15 - 0.22 * torn) * (k - 1.15 - 0.22 * torn) * (k < 1.15 ? 9.0 : 2.6)) * (0.50 + 0.42 * sin(w * 5.0 + 2.0 * torn));
				k += 0.13 * torn * (1.0 - smoothstep(1.6, 3.0, k));
			}
			add += 0.27 * smoothstep(0.03, 0.14, Rift.w) * exp(-(k - 1.8) * (k - 1.8) * 1.5) - 1.7 * (1.0 - smoothstep(0.55, 1.10, k));
			p = c + turn(v, RiftHue.a * 2.6 * exp(-k * k * 0.16) / (0.45 + k));
		}
	}
	for (int i = 0; i < int(Count.y); i++) {
		vec4 a = Twist[i * 2], b = Twist[i * 2 + 1];
		vec2 v = p - a.xz;
		float k = length(v) / (a.w * 9.0);
		if (k < 5.0) {
			add += 0.9 * b.x * exp(-k * k);
			p = a.xz + turn(v, 3.4 * b.x * exp(-k * k * 0.30) / (0.35 + k));
		}
	}
	return p;
}

/** One tornado in front of whatever is behind it. @return light and how much is let through */
vec4 funnel(vec4 a, vec4 b, vec3 d, float scene, float noise, out float mean) {
	mean = 0.0;
	float tall = b.w, wide = a.w * 4.6 + 6.0, A = dot(d.xz, d.xz), B = -dot(d.xz, a.xz), C = dot(a.xz, a.xz) - wide * wide, D = B * B - A * C;
	if (D <= 0.0 || b.x <= 0.01) return vec4(0.0, 0.0, 0.0, 1.0);
	float q = sqrt(D), t0 = max((-B - q) / max(A, 1e-6), 0.0), t1 = min((-B + q) / max(A, 1e-6), scene);
	float lo = (a.y - 3.0) / (abs(d.y) < 1e-5 ? 1e-5 : d.y), hi = (a.y + tall) / (abs(d.y) < 1e-5 ? 1e-5 : d.y);
	t0 = max(t0, min(lo, hi));
	t1 = min(t1, max(lo, hi));
	if (t1 <= t0) return vec4(0.0, 0.0, 0.0, 1.0);
	float step_ = (t1 - t0) / float(Turns), T = 1.0, all = 0.0, cut = 1.0 - b.x * 1.18;
	vec3 sum = vec3(0.0), sky = mix(Zenith.rgb, Horizon.rgb, 0.5) * 0.75 + Ambient.rgb * 0.25, hue = vec3(0.56, 0.60, 0.66), earth = vec3(0.50, 0.42, 0.33);
	vec2 to = normalize(Light.xz + 1e-4);
	for (int i = 0; i < Turns; i++) {
		float t = t0 + (float(i) + noise) * step_;
		vec3 p = d * t - a.xyz;
		float u = clamp(p.y / tall, 0.0, 1.0), s = Cam.w * 0.9 + b.z;
		// it sways, most in the middle
		vec2 v = p.xz - a.w * 1.5 * u * (1.0 - u * 0.55) * vec2(sin(u * 4.6 + s * 0.7), cos(u * 3.7 + s * 0.55)) * 1.5;
		float r = a.w * (0.34 + 0.62 * u + 3.2 * pow(u, 6.0)) * smoothstep(cut, cut + 0.34, u), l = length(v);
		float cloud_ = 0.0;
		// the inside turns faster than the outside; before that winds everything up too far it starts anew, unseen behind a second one
		float whirl = 3.4 * a.w / (a.w * 0.6 + l), c1 = fract(Cam.w * 0.35), c2 = fract(c1 + 0.5), up = (p.y * 0.5 - Cam.w * 5.0) / (a.w * 5.0);
		vec2 w1 = turn(v, Cam.w * 1.1 + whirl * (c1 - 0.5) * 1.6) / (a.w * 5.0), w2 = turn(v, Cam.w * 1.1 + whirl * (c2 - 0.5) * 1.6) / (a.w * 5.0);
		vec4 n = mix(textureLod(CloudNoise, vec3(w1.x, up, w1.y), 0.0), textureLod(CloudNoise, vec3(w2.x + 0.37, up, w2.y), 0.0), abs(c1 * 2.0 - 1.0));
		if (r > 0.4) cloud_ = smoothstep(1.10, 0.66, (l + (n.r - 0.5) * r * 1.1) / r) * (0.45 + 0.9 * n.g);
		// dirt that is thrown up: a ragged skirt, highest next to the funnel
		float far = a.w * (2.5 + 1.6 * n.r), m = clamp(1.0 - l / far, 0.0, 1.0), crest = a.w * (0.5 + 3.4 * m) * (0.35 + 1.3 * n.r) * (0.6 + 0.5 * b.y);
		float low = b.y * smoothstep(0.0, 0.45, m) * (1.0 - smoothstep(crest * 0.35, crest, p.y)) * smoothstep(0.25, 0.70, n.r * 0.7 + n.g * 0.3 + 0.16);
		float density = cloud_ * mix(1.0, 0.55, u) + low * 0.55;
		if (density <= 0.002) continue;
		float side = dot(v / max(l, 0.1), to) * 0.5 + 0.5, k = 1.0 - exp(-density * step_ * 4.2 / (a.w * 0.8 + 1.0));
		vec3 col = mix(hue, earth, clamp(low / max(density, 0.01) + 0.25 * b.y * (1.0 - u), 0.0, 1.0));
		vec3 light = sky * (0.50 + 0.55 * u) + Direct.rgb * (0.05 + 0.20 * side * side) * mix(1.0, 0.25, Weather.x);
		light += FlashHue.rgb * Flash.w * 0.9 / (1.0 + dot(Flash.xyz - d * t, Flash.xyz - d * t) / 22000.0);
		sum += T * k * col * light * (0.72 + 0.5 * n.g);
		mean += T * k * t;
		all += T * k;
		T *= 1.0 - k;
		if (T < 0.02) break;
	}
	mean = all > 0.0 ? mean / all : 0.0;
	vec3 air = clear(d * max(mean, 1.0));
	return vec4(sum * air + heaven(normalize(vec3(d.x, max(d.y, 0.02), d.z))) * (1.0 - air) * all, T);
}

// no clouds beside the cube
bool beyond_edge(vec2 p) {
	vec2 q = abs(p - Edge.xy);
	return max(q.x, q.y) > Edge.z;
}

void main() {
	vec3 d;
	float scene = scene_distance(uv, d), noise = grain(gl_FragCoord.xy), R = 200000.0, eye = Cam.y - Bend.z;
	vec3 sum = vec3(0.0);
	float T = 1.0, mean = 0.0, weight = 0.0, far = Far;

	if (CloudBox.w > 0.0 && Air.w < 0.5) {
		float lo = CloudBox.x - Bend.z, hi = CloudBox.y - Bend.z, b = (R + eye) * d.y, cl = (eye - lo) * (2.0 * R + eye + lo), ch = (eye - hi) * (2.0 * R + eye + hi);
		float dl = b * b - cl, dh = b * b - ch, t0 = 0.0, t1 = -1.0;
		if (eye < lo) { t0 = -b + sqrt(max(dl, 0.0)); t1 = -b + sqrt(max(dh, 0.0)); }
		else if (eye <= hi) t1 = b < 0.0 && dl > 0.0 ? -b - sqrt(dl) : -b + sqrt(max(dh, 0.0));
		else if (dh > 0.0 && b < 0.0) { t0 = -b - sqrt(dh); t1 = dl > 0.0 ? -b - sqrt(dl) : -b + sqrt(dh); }
		t1 = min(t1, min(scene, far));
		if (t1 > t0) {
			t1 = min(t1, t0 + 2600.0 + t0 * 0.35);
			float step_ = (t1 - t0) / float(Steps), c = dot(d, Light.xyz), lod = clamp(log2(max(t0, 1.0) / 1100.0), 0.0, 3.0);
			vec3 sky = mix(Zenith.rgb, Horizon.rgb, 0.45) * 0.62 + Ambient.rgb * 0.30;
			float ph1 = mix(henyey(0.70, c), henyey(-0.18, c), 0.45), ph2 = mix(henyey(0.34, c), henyey(-0.08, c), 0.45);
			float dim = mix(1.0, 0.16, Weather.x) * (1.0 - 0.6 * Storm.x);
			vec3 sun = Direct.rgb, bolt = FlashHue.rgb * Flash.w;
			bool odd = Rift.w > 0.0 || Count.y > 0.5;
			for (int i = 0; i < Steps; i++) {
				float t = t0 + (float(i) + noise) * step_;
				vec3 p = d * t;
				if (beyond_edge(p.xz)) continue;
				float alt = length(vec3(p.x, p.y + R + eye, p.z)) - R + Bend.z, h = (alt - CloudBox.x) / (CloudBox.y - CloudBox.x);
				float add = 0.0, ring = 0.0;
				vec2 q = (odd ? warp(p.xz, alt - Cam.y, add, ring) : p.xz) + Drift.zw + Drift.xy;
				float density = cloud(q, h, true, lod, add);
				if (density <= 0.0) continue;
				float od = 0.0, reach = 9.0;
				for (int k = 0; k < 5; k++) {
					vec3 l = Light.xyz * reach;
					od += cloud(q + l.xz, h + l.y / (CloudBox.y - CloudBox.x), k < 2, lod + 0.5, add) * reach * 0.62;
					reach *= 2.05;
				}
				od *= 0.052;
				float powder = 1.0 - 0.62 * exp(-density * 9.0) * (0.5 - 0.5 * c);
				float open = smoothstep(60.0, 190.0, h * (CloudBox.y - CloudBox.x));             // above all of it the sun shines
				vec3 light = sun * mix(dim, 0.85, open) * (ph1 * exp(-od) * 5.2 + ph2 * exp(-od * 0.42) * 2.9 + 0.0796 * exp(-od * 0.14) * 1.7) * powder;
				light += sky * (0.42 + 0.72 * min(h * (CloudBox.y - CloudBox.x) / 200.0, 1.2)) * (1.0 - 0.35 * density) * (1.0 - 0.70 * Storm.x * (1.0 - open));
				light += RiftHue.rgb * ring * 0.9;
				if (Flash.w > 0.0) {                                   // lightning inside
					vec3 v = Flash.xyz - p;
					light += bolt * (5.5 / (1.0 + dot(v, v) / 16000.0)) * (0.35 + density);
				}
				float a = 1.0 - exp(-density * 0.060 * step_);
				sum += T * a * light;
				mean += T * a * t;
				weight += T * a;
				T *= 1.0 - a;
				if (T < 0.015) { T = 0.0; break; }
			}
			if (weight > 0.0) {
				mean /= weight;
				vec3 air = clear(d * mean), back = heaven(normalize(vec3(d.x, max(d.y, 0.02), d.z)));
				float out_ = 1.0 - smoothstep(far * 0.55, far * 0.98, mean);
				sum = (sum * air + back * (1.0 - air) * weight) * out_ * CloudBox.w;
				T = 1.0 - (1.0 - T) * out_ * CloudBox.w;
			}
		}
	}
	// thin clouds of ice, far above the others
	if (CloudBox.w > 0.0 && Air.w < 0.5 && Storm.y > 0.01 && Count.w > 0.5) {
		float high = 1150.0 - Bend.z, b = (R + eye) * d.y, ch = (eye - high) * (2.0 * R + eye + high), disc = b * b - ch, t = -1.0;
		if (disc > 0.0) t = eye < high ? -b + sqrt(disc) : b < 0.0 ? -b - sqrt(disc) : -1.0;
		if (t > 0.0 && t < scene && t < 30000.0 && !beyond_edge(d.xz * t)) {
			vec2 q = d.xz * t + Drift.zw + Drift.xy * 1.9;
			float add = 0.0, ring = 0.0;
			if (Rift.w > 0.0) q += warp(d.xz * t, high - eye, add, ring) - d.xz * t;
			q = turn(q, 0.5);
			vec2 bend = vec2(textureLod(CloudNoise, vec3(q / 8192.0, 0.37), 0.0).r, textureLod(CloudNoise, vec3(q / 8192.0, 0.71), 0.0).r) - 0.5;
			vec2 k = q + bend * 420.0;
			// combed by the wind: broad veils, drawn out into fibres
			float veil = textureLod(CloudNoise, vec3(k.x / 16384.0, k.y / 8192.0, 0.13), 0.0).r, comb = textureLod(CloudNoise, vec3(k.x / 12288.0, k.y / 1024.0, 0.57), 0.0).r * 0.6 + textureLod(CloudNoise, vec3(k.x / 4096.0, k.y / 372.0, 0.31), 1.0).r * 0.4;
			float a = smoothstep(0.52 - 0.50 * Storm.y, 0.98 - 0.30 * Storm.y, veil) * (0.25 + 0.95 * smoothstep(0.25, 0.85, comb)) * 0.60 * (1.0 - smoothstep(9000.0, 26000.0, t)) * CloudBox.w * clamp(1.0 + add, 0.0, 1.0);
			if (a > 0.002) {
				float c = dot(d, Light.xyz);
				vec3 light = Direct.rgb * (0.16 + 1.1 * henyey(0.72, c)) + mix(Zenith.rgb, Horizon.rgb, 0.6) * 0.75 + RiftHue.rgb * ring, air = clear(d * t * 0.5);
				light = light * air + heaven(normalize(vec3(d.x, max(d.y, 0.02), d.z))) * (1.0 - air);
				if (eye < high) { sum += T * a * light; T *= 1.0 - a; }
				else { sum = sum * (1.0 - a) + a * light; T *= 1.0 - a; }
				if (weight <= 0.0) { mean = t; weight = a; }
			}
		}
	}
	for (int i = 0; i < int(Count.y); i++) {
		float m;
		vec4 f = funnel(Twist[i * 2], Twist[i * 2 + 1], d, scene, noise, m);
		if (f.a > 0.995) continue;
		if (eye < CloudBox.x - Bend.z || weight <= 0.0 || m < mean) { sum = f.rgb + sum * f.a; mean = mix(m, mean, f.a * step(0.001, weight)); }
		else sum += f.rgb * T;
		T *= f.a;
		weight = max(weight, 1.0 - f.a);
	}
	if (weight <= 0.0) mean = min(scene, 4000.0);

	// beams of light between trees and through windows: how much of the way to a place is lit
	if (Rays > 0 && Map.z > 0.5 && Light.w > 0.0 && Air.w < 0.5 && Air.z < 0.5) {
		float reach = min(scene, Map.x * 0.92), s = 0.0, sky = Ambient.a;
		for (int i = 0; i < Rays; i++) {
			float t = (float(i) + noise) / float(Rays);
			vec3 p = d * reach * t;
			vec4 c = Shadow * vec4(p, 1.0);
			vec2 at = shadow_bend(c.xy) * 0.5 + 0.5;
			s += step(c.z * 0.5 + 0.5 - 0.0002, textureLod(ShadowMap, at, 0.0).r);
		}
		s /= float(Rays);
		float c = dot(d, Light.xyz), thick = 0.00055 * (1.0 + 2.2 * Weather.x) * (1.0 + 2.4 * (1.0 - smoothstep(0.05, 0.45, Light.y))) * (1.0 - CloudBox.z);
		float glow = henyey(0.62, c) * 5.0 + 0.10;
		vec3 ray = Direct.rgb * Light.w * s * glow * (1.0 - exp(-reach * thick)) * (0.35 + 0.65 * sky);
		sum += ray;
	}
	out0 = vec4(sum, T);
	out1 = vec4(mean, min(scene, 60000.0), 0.0, 1.0);
}
