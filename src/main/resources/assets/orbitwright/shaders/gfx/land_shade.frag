#include frame

// Light on the distant land, worked out for one level at a time: how much of the sun reaches a cell, how much of the sky it sees,
// and which way the ground slopes there.
uniform isampler2DArray Heights;
uniform int Level;
uniform int Levels;
uniform ivec2 Cell[6];     // cell of each level the camera is in
uniform vec2 In[6];        // and where in it, in blocks
out vec4 out0;

float land(vec2 p, int l) {
	ivec2 c = Cell[l] + ivec2(floor((p + In[l]) / float(2 << l)));
	int h = texelFetch(Heights, ivec3(c & 511, l), 0).r;
	return h == -32768 ? -1e4 : float(h);
}

void main() {
	float size = float(2 << Level);
	ivec2 t = ivec2(gl_FragCoord.xy), w = ((t - Cell[Level] + 256) & 511) - 256;
	vec2 p = (vec2(w) + 0.5) * size - In[Level];
	float h = land(p, Level);
	out0 = vec4(1.0, 1.0, 0.5, 0.5);
	if (h < -9000.0) return;

	// towards the sun: is anything in the way?
	vec2 to = normalize(Light.xz + vec2(1e-5, 0.0));
	float rise = Light.y / max(0.001, length(Light.xz)), sun = 1.0, d = size * 1.2;
	for (int i = 0; i < 20 && d * rise < 330.0; i++) {
		int l = clamp(Level + int(log2(d / (size * 9.0)) + 0.5), Level, Levels - 1);
		float over = land(p + to * d, l) - h - 0.5 - d * rise;
		sun = min(sun, 1.0 - smoothstep(0.0, 0.5 * size + d * 0.05, over));
		d *= 1.34;
	}

	float closed = 0.0;
	for (int i = 0; i < 8; i++) {
		float a = (float(i) + 0.5) * 0.7853982, top = 0.0;
		vec2 v = vec2(cos(a), sin(a));
		for (int k = 0; k < 3; k++) {
			float r = size * (k == 0 ? 1.3 : k == 1 ? 3.5 : 9.0), o = land(p + v * r, Level) - h;
			top = max(top, o / r);
		}
		closed += top * top / (1.0 + top * top);
	}

	float e = land(p + vec2(size, 0.0), Level), s = land(p + vec2(0.0, size), Level), west = land(p - vec2(size, 0.0), Level), n = land(p - vec2(0.0, size), Level);
	vec2 slope = vec2(west < -9000.0 || e < -9000.0 ? 0.0 : west - e, n < -9000.0 || s < -9000.0 ? 0.0 : n - s) / (2.0 * size);
	vec3 up = normalize(vec3(slope.x, 1.0, slope.y));
	out0 = vec4(sun, 1.0 - closed / 8.0, up.xz * 0.5 + 0.5);
}
