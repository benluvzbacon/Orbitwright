uniform sampler3D CloudNoise;
uniform sampler2D CloudWeather;

float remap(float v, float a, float b) { return clamp((v - a) / max(1e-4, b - a), 0.0, 1.0); }

/** @param q place that moves with the wind @param h 0 at the lower edge of the clouds, 1 at the upper @param fine whether to look closely @param add more or fewer clouds than the weather wants here */
float cloud(vec2 q, float h, bool fine, float lod, float add) {
	if (h <= 0.0 || h >= 1.0) return 0.0;
	vec4 w = textureLod(CloudWeather, q / 8192.0, 0.0);
	float cover = clamp(w.r * 1.15 + (Weather.z - 0.44) * 1.7 + add, 0.0, 1.0);
	float shut = clamp(smoothstep(0.60, 0.80, Weather.z) + min(add, 0.0) * 1.2, 0.0, 1.0);                  // a grey sky has no holes
	cover = mix(cover, 1.0, 0.88 * shut);
	if (cover < 0.04) return 0.0;
	float y = h * (CloudBox.y - CloudBox.x), g = w.g * w.g * (3.0 - 2.0 * w.g);
	// small ones stay flat, others grow; in a storm some tower up to the top and spread out there
	float tower = Storm.x * smoothstep(0.50, 0.80, w.g * 0.8 + w.r * 0.3), top = mix(mix(84.0, 200.0, g) * mix(0.85, 1.0, Weather.x), CloudBox.y - CloudBox.x, tower), r = y / top;
	if (r >= 1.0) return 0.0;
	cover = clamp(cover + tower * 0.30 * smoothstep(0.66, 0.92, r), 0.0, 1.0);
	float shape = smoothstep(0.0, 20.0, y) * (1.0 - smoothstep(mix(0.45, 0.90, tower), 1.0, r));
	vec3 p = vec3(q.x, y, q.y);
	float base = textureLod(CloudNoise, (p + vec3(Cam.w * 0.7, 0.0, 0.0)) / 1024.0, lod).r;
	base = mix(base, 0.44 + 0.56 * base, shut * (1.0 - 0.85 * smoothstep(0.30, 0.75, r)));
	float d = remap(base * shape, 1.0 - cover * 0.94, 1.0) * cover;
	if (d <= 0.0 || !fine) return d;
	vec4 n = textureLod(CloudNoise, (p + vec3(Cam.w * 2.0, -Cam.w * 1.4, 0.0)) / 204.8, lod);
	float eat = mix(1.0 - n.g, n.g, clamp(y / 40.0, 0.0, 1.0)) * 0.30 + n.b * 0.06;
	return remap(d, eat * (1.0 - d * 0.6), 1.0);
}
