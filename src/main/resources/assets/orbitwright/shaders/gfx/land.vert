#include frame

uniform isampler2DArray Heights;
uniform sampler2DArray Colors;
uniform sampler2D Mask;
uniform vec4 Patch[128];   // corner relative to the camera; level and, behind the point, how long it has been there; place in the texture
uniform ivec2 Chunk;       // chunk the camera is in
uniform vec2 Inside;       // and where in it
uniform int Whole;

flat out vec4 tone;
flat out vec3 normal;
flat out float cellSize;
flat out int layer;
flat out ivec2 corner0;    // where in the texture the patch begins
out vec2 grid;             // place in the texture, in cells
out vec3 place;            // relative to the camera, bent
out vec3 spot;             // modulo 4096, unbent, for patterns
out float below;           // blocks under the edge of the top side

const int NONE = -32768;

/** Does the game draw its own blocks there? */
bool real(vec2 p) {
	ivec2 chunk = Chunk + ivec2(floor((p + Inside) / 16.0));
	return texelFetch(Mask, chunk & 127, 0).r > 0.5;
}

vec3 bent(vec3 p) {
	if (Bend.x <= 0.0) return p;
	float d = length(p.xz), R = 1.0 / Bend.x, a = max(0.0, d - Bend.y) * Bend.x;
	if (d < 0.01 || a <= 0.0) return p;
	float r = R + p.y + Cam.y - Bend.z;
	return vec3(p.xz / d * (min(d, Bend.y) + r * sin(a)), p.y - r * (1.0 - cos(a))).xzy;
}

void main() {
	vec4 patchData = Patch[gl_InstanceID];
	int corner = gl_VertexID & 3, quad = gl_VertexID >> 2, level = int(patchData.z), code = int(patchData.w);
	float fresh = min(1.0, fract(patchData.z) * 1.02), size = float(2 << level);
	ivec2 base = ivec2(code >> 4 & 15, code & 15) * 32;
	vec2 q = vec2(corner == 1 || corner == 2 ? 1.0 : 0.0, corner > 1 ? 1.0 : 0.0);
	gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
	tone = vec4(0.0);
	normal = vec3(0.0, 1.0, 0.0);
	place = spot = vec3(0.0);
	below = 0.0;
	cellSize = size;
	layer = level;
	corner0 = base;
	grid = vec2(0.0);
	vec3 p;
#ifdef CALM
	// open water: eight by eight squares are enough to follow the bend of the world
	vec2 at = (vec2(quad & 7, quad >> 3) + q) * 4.0;
	grid = vec2(base) + at;
	at += (at - 16.0) * 0.004;                                                       // a little over the edge, or gaps as thin as a hair stay
	p = vec3(patchData.x + at.x * size, float(texelFetch(Heights, ivec3(base, level), 0).r) - 0.11, patchData.y + at.y * size);
	if (Cam.y < p.y && Bend.x <= 0.0) return;
#elif defined(SMOOTH)
	// far away the steps of single blocks cannot be seen, so there is a net over the corners of the cells, with a hem all around
	int id = gl_VertexID, hem = id - 33 * 33;
	ivec2 v = ivec2(id % 33, id / 33);
	if (hem >= 0) {
		int s = hem / 33, i = hem % 33;
		v = s == 0 ? ivec2(i, 0) : s == 1 ? ivec2(i, 32) : s == 2 ? ivec2(0, i) : ivec2(32, i);
	}
	ivec2 tileAt = base & 63;
	float sum = 0.0, all = 0.0;
	for (int k = 0; k < 4; k++) {
		ivec2 to = v - ivec2(k & 1, k >> 1), in_ = tileAt + to, side = ivec2(in_.x < 0 ? 0 : in_.x > 63 ? 2 : 1, in_.y < 0 ? 0 : in_.y > 63 ? 2 : 1);
		// squares next to this one may not be there: then what lies in the texture is from somewhere else
		if (side != ivec2(1) && (code >> (10 + side.y * 3 + side.x) & 1) == 0) continue;
		ivec2 t = (base + to) & 511;
		int h = texelFetch(Heights, ivec3(t, level), 0).r;
		if (h == NONE) continue;
		float here = float(h);
		if (fresh < 1.0 && side == ivec2(1)) {
			int before = texelFetch(Heights, ivec3((t >> 1) + ivec2(code >> 8 & 1, code >> 9 & 1) * 256, level + 1), 0).r;
			if (before != NONE) here = mix(float(before), here, fresh);
		}
		sum += here;
		all += 1.0;
	}
	if (all < 0.5) return;
	p = vec3(patchData.x + float(v.x) * size, sum / all - 0.11 - (hem >= 0 ? size * 0.6 + 8.0 : 0.0), patchData.y + float(v.y) * size);
	grid = vec2(base) + vec2(v);
#else
	int face = quad % 3, c = quad / 3;
	ivec2 cell = ivec2(c & 31, c >> 5), t = base + cell;
	vec2 at = patchData.xy + vec2(cell) * size, mid = at + size * 0.5;
	int h = texelFetch(Heights, ivec3(t, level), 0).r;
	if (h == NONE) return;
	if (Whole == 0 && level < 4 && real(mid)) return;
	tone = texelFetch(Colors, ivec3(t, level), 0);
	bool water = tone.a < 0.1;
	float top = float(h) - (water ? 0.11 : 0.0);
	if (fresh < 1.0) {
		// a finer square grows out of the coarser one it takes the place of
		ivec3 parent = ivec3((t >> 1) + ivec2(code >> 8 & 1, code >> 9 & 1) * 256, level + 1);
		int before = texelFetch(Heights, parent, 0).r;
		if (before != NONE) {
			top = mix(float(before), top, fresh);
			vec4 old = texelFetch(Colors, parent, 0);
			if ((old.a < 0.1) == water) tone.rgb = mix(old.rgb, tone.rgb, fresh);
		}
	}
	if (face == 0) {
		if (Cam.y < top && Bend.x <= 0.0) return;
		p = vec3(at.x + q.x * size, top, at.y + q.y * size);
		grid = vec2(t) + q;
	} else {
		bool x = face == 1;
		float side = (x ? mid.x : mid.y) > 0.0 ? 0.0 : 1.0;          // only the side one can see
		ivec2 way = x ? ivec2(side > 0.5 ? 1 : -1, 0) : ivec2(0, side > 0.5 ? 1 : -1), next = cell + way;
		int other = texelFetch(Heights, ivec3((t + way) & 511, level), 0).r;
		if (other == NONE) other = h - 24;
		float foot = float(min(other, h));
		bool gap = Whole == 0 && level < 4 && real(mid + vec2(way) * size);
		// next to real chunks and to other sizes of cells the neighbour may lie deeper than it says
		if (gap || fresh < 1.0 || next.x < 0 || next.y < 0 || next.x > 31 || next.y > 31) foot -= min(size, 12.0);
		else if (other >= h) return;
		if (gap) foot = min(foot, float(h) - 72.0);                    // behind real water one sees deeper
		p = x ? vec3(at.x + side * size, mix(foot, top, q.y), at.y + q.x * size) : vec3(at.x + q.x * size, mix(foot, top, q.y), at.y + side * size);
		normal = vec3(float(way.x), 0.0, float(way.y));
		below = top - p.y;
		grid = vec2(t) + 0.5 + vec2(way) * 0.35;
	}
#endif
	spot = vec3(p.x + Cam.x, p.y, p.z + Cam.z);
	place = bent(vec3(p.x, p.y - Cam.y, p.z));
	gl_Position = FarBoth * vec4(place, 1.0);
}
