uniform sampler2D Scene;
uniform sampler2D SceneDepth;

// the glass is drawn when this picture has been copied already, everything else before
#ifdef BLEND
#define SEEN Both
#else
#define SEEN Last
#endif

/** What the last picture shows where a mirrored ray goes. @return its colour, and how much of it can be trusted */
vec4 mirrored(vec3 p, vec3 r, float noise) {
	int n = int(Count.z);
	float t = 0.35 + length(p) * 0.03, grow = n > 20 ? 1.22 : 1.36;
	for (int i = 0; i < n; i++) {
		vec3 q = p + r * (t * (0.8 + 0.4 * noise));
		vec4 s = SEEN * vec4(q, 1.0);
		if (s.w <= 0.05) break;
		vec2 k = s.xy / s.w * 0.5 + 0.5;
		if (k.x < 0.0 || k.y < 0.0 || k.x > 1.0 || k.y > 1.0) break;
		float z = texture(SceneDepth, k).r;
		if (z < 1.0) {
			float d = 1.0 / (Inverse[2][3] * (z * 2.0 - 1.0) + Inverse[3][3]), l = s.w;              // depth along the view
			if (l > d + 0.06 && l < d + 1.2 + t * 0.5) {
				vec2 edge = smoothstep(0.0, 0.10, k) * smoothstep(0.0, 0.10, 1.0 - k);
				return vec4(linear(textureLod(Scene, k, 0.0).rgb), edge.x * edge.y);
			}
		}
		t *= grow;
	}
	return vec4(0.0);
}
