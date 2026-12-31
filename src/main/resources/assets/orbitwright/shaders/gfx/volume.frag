#include common
#include cloud
#include shadows
#include scene_distance

in vec2 uv;
out vec4 out0;   // light added, light let through
out vec4 out1;   // how far away, on average; how far away the scene is

float henyey(float g, float c) { return (1.0 - g * g) / (12.566 * pow(max(1e-3, 1.0 + g * g - 2.0 * g * c), 1.5)); }

void main() {
	vec3 d;
	float scene = scene_distance(uv, d), noise = grain(gl_FragCoord.xy), R = 1.0 / max(Bend.x, 5e-6), eye = Cam.y - Bend.z;
	vec3 sum = vec3(0.0);
	float T = 1.0, mean = 0.0, weight = 0.0;

	if (CloudBox.w > 0.0 && Air.w < 0.5) {
		float lo = CloudBox.x - Bend.z, hi = CloudBox.y - Bend.z, b = (R + eye) * d.y, cl = (eye - lo) * (2.0 * R + eye + lo), ch = (eye - hi) * (2.0 * R + eye + hi);
		float dl = b * b - cl, dh = b * b - ch, t0 = 0.0, t1 = -1.0;
		if (eye < lo) { t0 = -b + sqrt(max(dl, 0.0)); t1 = -b + sqrt(max(dh, 0.0)); }
		else if (eye <= hi) t1 = b < 0.0 && dl > 0.0 ? -b - sqrt(dl) : -b + sqrt(max(dh, 0.0));
		else if (dh > 0.0 && b < 0.0) { t0 = -b - sqrt(dh); t1 = dl > 0.0 ? -b - sqrt(dl) : -b + sqrt(dh); }
		float far = 17000.0;
		t1 = min(t1, min(scene, far));
		if (t1 > t0) {
			t1 = min(t1, t0 + 2600.0 + t0 * 0.35);
			float step_ = (t1 - t0) / float(STEPS), c = dot(d, Light.xyz), lod = clamp(log2(max(t0, 1.0) / 1100.0), 0.0, 3.0);
			vec3 sky = mix(Zenith.rgb, Horizon.rgb, 0.45) * 0.62 + Ambient.rgb * 0.30;
			float ph1 = mix(henyey(0.70, c), henyey(-0.18, c), 0.45), ph2 = mix(henyey(0.34, c), henyey(-0.08, c), 0.45);
			vec3 sun = Direct.rgb * mix(1.0, 0.16, Weather.x);
			for (int i = 0; i < STEPS; i++) {
				float t = t0 + (float(i) + noise) * step_;
				vec3 p = d * t;
				float alt = length(vec3(p.x, p.y + R + eye, p.z)) - R + Bend.z, h = (alt - CloudBox.x) / (CloudBox.y - CloudBox.x);
				vec2 q = p.xz + Drift.zw + Drift.xy;
				float density = cloud(q, h, true, lod);
				if (density <= 0.0) continue;
				float od = 0.0, reach = 9.0;
				for (int k = 0; k < 5; k++) {
					vec3 l = Light.xyz * reach;
					od += cloud(q + l.xz, h + l.y / (CloudBox.y - CloudBox.x), k < 2, lod + 0.5) * reach * 0.62;
					reach *= 2.05;
				}
				od *= 0.052;
				float powder = 1.0 - 0.62 * exp(-density * 9.0) * (0.5 - 0.5 * c);
				vec3 light = sun * (ph1 * exp(-od) * 5.2 + ph2 * exp(-od * 0.42) * 2.9 + 0.0796 * exp(-od * 0.14) * 1.7) * powder;
				light += sky * (0.42 + 0.72 * h) * (1.0 - 0.35 * density);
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
	if (weight <= 0.0) mean = min(scene, 4000.0);

	// beams of light between trees and through windows: how much of the way to a place is lit
	if (Map.z > 0.5 && Light.w > 0.0 && Air.w < 0.5 && Air.z < 0.5) {
		float reach = min(scene, Map.x * 0.92), s = 0.0, sky = Ambient.a;
		for (int i = 0; i < RAYS; i++) {
			float t = (float(i) + noise) / float(RAYS);
			vec3 p = d * reach * t;
			vec4 c = Shadow * vec4(p, 1.0);
			vec2 at = shadow_bend(c.xy) * 0.5 + 0.5;
			s += step(c.z * 0.5 + 0.5 - 0.0002, textureLod(ShadowMap, at, 0.0).r);
		}
		s /= float(RAYS);
		float c = dot(d, Light.xyz), thick = 0.00055 * (1.0 + 2.2 * Weather.x) * (1.0 + 2.4 * (1.0 - smoothstep(0.05, 0.45, Light.y))) * (1.0 - CloudBox.z);
		float glow = henyey(0.62, c) * 5.0 + 0.10;
		vec3 ray = Direct.rgb * Light.w * s * glow * (1.0 - exp(-reach * thick)) * (0.35 + 0.65 * sky);
		sum += ray;
	}
	out0 = vec4(sum, T);
	out1 = vec4(mean, min(scene, 60000.0), 0.0, 1.0);
}
