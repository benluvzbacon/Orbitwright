#include shadow
uniform sampler2D ShadowMap;

/** Is a place lit? 1 in the open, 0 in the shadow; soft at the edges. @param n side of the surface */
float shadow_at(vec3 p, vec3 n, float noise, int taps, float spread) {
	if (Map.z < 0.5) return 1.0;
	float far = length(p);
	float fade = 1.0 - smoothstep(Map.x * 0.78, Map.x * 0.96, far);
	if (fade <= 0.0) return 1.0;
	// a step away from the surface, or it would throw a shadow on itself
	float texel = 2.0 * Map.x / Map.y, s = max(dot(n, Light.xyz), 0.0);
	vec3 q = p + n * (0.035 + texel * (0.10 + 0.9 * far / Map.x) * 1.7 * (1.4 - s));
	vec4 c = Shadow * vec4(q, 1.0);
	float squeeze = 0.10 + 0.90 * length(c.xy), z = c.z * 0.5 + 0.5 - 0.00008, sum = 0.0, wide = spread / Map.x / squeeze * 0.5;
	vec2 at = shadow_bend(c.xy) * 0.5 + 0.5;
	float a = noise * 6.2831853;
	wide = max(wide, 0.9 / Map.y);
	for (int i = 0; i < taps; i++) {
		float r = sqrt((float(i) + 0.5) / float(taps)), b = a + float(i) * 2.399963;
		vec2 t = (at + vec2(cos(b), sin(b)) * r * wide) * Map.y - 0.5, f = fract(t);
		ivec2 k = ivec2(floor(t));
		vec4 d = vec4(texelFetch(ShadowMap, k, 0).r, texelFetch(ShadowMap, k + ivec2(1, 0), 0).r, texelFetch(ShadowMap, k + ivec2(0, 1), 0).r, texelFetch(ShadowMap, k + ivec2(1, 1), 0).r);
		vec4 l = step(vec4(z), d);
		sum += mix(mix(l.x, l.y, f.x), mix(l.z, l.w, f.x), f.y);
	}
	return mix(1.0, sum / float(taps), fade);
}
