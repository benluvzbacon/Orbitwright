// Shadows of the clouds on whatever lies below them.
uniform sampler2D CloudShadow;

float shade_clouds(vec3 p) {
	if (CloudBox.w < 0.5 || Air.w > 0.5) return 1.0;
	float up = (CloudBox.x + 30.0 - Cam.y - p.y) / max(Light.y, 0.12);
	if (up < 0.0) return 1.0;
	vec2 at = (p.xz + Light.xz * up + Drift.zw + Drift.xy) / 8192.0;
	return 1.0 - 0.80 * texture(CloudShadow, at).r;
}

/** Light that falls on a surface: direct, from the sky, from lamps. @param soft how much light comes through, as with leaves */
vec3 lit(vec3 n, float open, float sky, float lamp, float soft) {
	float s = dot(n, Light.xyz), d = mix(max(s, 0.0), 0.35 + 0.45 * abs(s), soft);
	// the sky above is brighter than the ground below, and walls get some light back from it
	vec3 around = Ambient.rgb * (0.62 + 0.38 * n.y) + Direct.rgb * 0.045 * Light.w * (1.0 - n.y);
	float l = lamp * lamp * (0.35 + 0.65 * lamp * lamp);
	vec3 flash = Flash.w > 0.0 ? FlashHue.rgb * Flash.w / (1.0 + dot(Flash.xyz, Flash.xyz) / 90000.0) * (0.25 + max(dot(n, normalize(Flash.xyz)), 0.0)) * 1.5 : vec3(0.0);
	return Direct.rgb * d * open + (around + flash) * sky * sky * (0.25 + 0.75 * sky) + vec3(1.0, 0.70, 0.42) * 1.5 * l;
}

/** Reactors, thrusters, beams: light that moves. @param p place relative to the camera @param v direction from the camera to it @param gloss how much of them is mirrored */
vec3 lamps_near(vec3 p, vec3 n, vec3 v, float gloss, inout vec3 shine) {
	vec3 sum = vec3(0.0);
	for (int i = 0; i < int(Count.x); i++) {
		vec4 a = Lamp[i * 2];
		vec3 to = a.xyz - p;
		float d2 = dot(to, to), x = d2 / (a.w * a.w);
		if (x >= 1.0) continue;
		to *= inversesqrt(max(d2, 1e-4));
		vec3 c = Lamp[i * 2 + 1].rgb * ((1.0 - x) * (1.0 - x) / (0.35 + d2 * 0.28));
		sum += c * (0.18 + 0.82 * max(dot(n, to), 0.0));
		if (gloss > 0.0) shine += c * pow(max(dot(normalize(to - v), n), 0.0), 60.0) * gloss * 3.0;
	}
	return sum;
}
