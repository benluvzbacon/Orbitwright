uniform sampler2D SceneDepth;
uniform sampler2D FarDepth;
uniform float HasFar;

/** Distance of whatever can be seen at a point of the screen, very large for the sky; and the direction there. */
float scene_distance(vec2 at, out vec3 d) {
	vec4 e = Inverse * vec4(at * 2.0 - 1.0, 1.0, 1.0);
	d = normalize(e.xyz / e.w);
	float z = texture(SceneDepth, at).r;
	if (z < 1.0) {
		vec4 p = Inverse * vec4(vec3(at, z) * 2.0 - 1.0, 1.0);
		return length(p.xyz / p.w);
	}
	if (HasFar > 0.5) {
		z = texture(FarDepth, at).r;
		if (z < 1.0) {
			vec4 p = FarInverse * vec4(vec3(at, z) * 2.0 - 1.0, 1.0);
			return length(p.xyz / p.w);
		}
	}
	return 1e6;
}
