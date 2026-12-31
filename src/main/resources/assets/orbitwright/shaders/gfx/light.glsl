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
	return Direct.rgb * d * open + around * sky * sky * (0.25 + 0.75 * sky) + vec3(1.0, 0.70, 0.42) * 1.5 * l;
}
