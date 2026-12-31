uniform sampler3D CloudNoise;
uniform sampler2D CloudWeather;

float remap(float v, float a, float b) { return clamp((v - a) / max(1e-4, b - a), 0.0, 1.0); }

/** @param q place that moves with the wind @param h 0 at the lower edge of the clouds, 1 at the upper @param fine whether to look closely */
float cloud(vec2 q, float h, bool fine, float lod) {
	if (h <= 0.0 || h >= 1.0) return 0.0;
	vec4 w = textureLod(CloudWeather, q / 8192.0, 0.0);
	float cover = clamp(w.r * 1.15 + (Weather.z - 0.44) * 1.7, 0.0, 1.0);
	if (cover < 0.04) return 0.0;
	float tall = mix(0.42, 1.0, w.g * w.g * (3.0 - 2.0 * w.g)) * mix(0.85, 1.0, Weather.x), shape = smoothstep(0.0, 0.10, h) * (1.0 - smoothstep(tall * 0.45, tall, h));
	vec3 p = vec3(q.x, h * (CloudBox.y - CloudBox.x), q.y);
	float base = textureLod(CloudNoise, (p + vec3(Cam.w * 0.7, 0.0, 0.0)) / 1024.0, lod).r;
	float d = remap(base * shape, 1.0 - cover * 0.94, 1.0) * cover;
	if (d <= 0.0 || !fine) return d;
	vec4 n = textureLod(CloudNoise, (p + vec3(Cam.w * 2.0, -Cam.w * 1.4, 0.0)) / 204.8, lod);
	float eat = mix(1.0 - n.g, n.g, clamp(h * 5.0, 0.0, 1.0)) * 0.30 + n.b * 0.06;
	return remap(d, eat * (1.0 - d * 0.6), 1.0);
}
