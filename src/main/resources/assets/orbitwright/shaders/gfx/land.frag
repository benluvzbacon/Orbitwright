#include common
#include light
#include waves

uniform sampler2D Lightmap;
uniform sampler2DArray Colors;
uniform sampler2DArray Shade;      // sun, sky, slope
uniform sampler2D Mask;
uniform ivec2 Chunk;
uniform vec2 Inside;
uniform int Whole;

flat in vec4 tone;
flat in vec3 normal;
flat in float cellSize;
flat in int layer;
flat in ivec2 corner0;
in vec2 grid;
in vec3 place;
in vec3 spot;
in float below;
out vec4 out0;

/** Colour between the middles of the cells: of the land or the water, whichever there is more of here. Cells of other squares are not looked at. */
vec4 between(bool water, bool either) {
	vec2 g = grid - 0.5, f = fract(g);
	ivec2 i = ivec2(floor(g)), lo = corner0 & ~63, hi = lo + 63;
	vec4 wet = vec4(0.0), dry = vec4(0.0);
	float wets = 0.0, dries = 0.0;
	for (int k = 0; k < 4; k++) {
		ivec2 o = ivec2(k & 1, k >> 1);
		vec4 c = texelFetch(Colors, ivec3(clamp(i + o, lo, hi), layer), 0);
		float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y) + 0.0001;
		if (c.a < 0.1) {
			wet += c * w;
			wets += w;
		} else {
			dry += c * w;
			dries += w;
		}
	}
	if (either) water = wets > dries;
	return water && wets > 0.0 ? wet / wets : dries > 0.0 ? dry / dries : wet / wets;
}

void main() {
	vec2 rim = abs(place.xz - Edge.xy);                                             // here the world ends
	if (max(rim.x, rim.y) > Edge.z) discard;
#if defined(CALM) || defined(SMOOTH)
	if (Whole == 0 && layer < 4) {
		vec2 at = spot.xz - Cam.xz + Inside;                                             // reaches a hand under the real water
		if (min(texelFetch(Mask, Chunk + ivec2(floor((at + 0.2) / 16.0)) & 127, 0).r, texelFetch(Mask, Chunk + ivec2(floor((at - 0.2) / 16.0)) & 127, 0).r) > 0.5) discard;
	}
#endif
#ifdef SMOOTH
	vec4 own = between(false, true);
	bool water = own.a < 0.1, wall = false;
	float kind = own.a;
	vec3 c = own.rgb;
#elif defined(CALM)
	bool water = true, wall = false;
	float kind = 0.0;
	vec3 c = vec3(0.0);
#else
	bool water = tone.a < 0.1, wall = normal.y < 0.5;
	float kind = tone.a;
	vec3 c = tone.rgb;
#endif
	float dist = length(place), fine = 1.0 - smoothstep(220.0, 700.0, dist), mid = 1.0 - smoothstep(900.0, 4200.0, dist);
	vec3 v = place / max(dist, 0.001), done;
	vec4 light = Air.w > 0.5 ? vec4(1.0, 1.0, 0.5, 0.5) : texture(Shade, vec3(grid / 512.0, float(layer)));

	if (water) {
#ifdef SMOOTH
		vec4 w = own;
#else
		vec4 w = between(true, false);
#endif
		float deep = w.a * 255.0, thick = deep / max(-v.y, 0.12);
		vec3 floor_ = mix(vec3(0.74, 0.70, 0.58), vec3(0.44, 0.44, 0.40), smoothstep(5.0, 14.0, deep));       // sand, further down gravel
		if (Mode.x < 0.5) {
			vec3 sky = texture(Lightmap, vec2(0.5 / 16.0, 15.5 / 16.0)).rgb;
			c = mix(mix(floor_, w.rgb * 0.64, 0.55), w.rgb * 0.40, 1.0 - exp(-deep / 5.0));
			done = mix(c * sky, GameFog.rgb, 0.10 + 0.55 * pow(1.0 - max(-v.y, 0.0), 5.0));
			vec3 T = clear(place);
			out0 = vec4(done * T + GameFog.rgb * (1.0 - T), 1.0);
			return;
		}
		// the same water as in the chunks nearby (scene/terrain.frag), seen from further away
		float open = Light.w * light.r * shade_clouds(place), calm = 1.0 / (1.0 + dist * 0.018);
		vec2 at = spot.xz, slope = vec2(0.0);
		at += 0.6 * sin(at.yx * 0.23 + Cam.w * 0.3);
		if (fine > 0.0) {
			float e = 0.16, h = wave(at, Cam.w);
			slope = vec2(wave(at + vec2(e, 0.0), Cam.w) - h, wave(at + vec2(0.0, e), Cam.w) - h) / e * (0.17 + 0.20 * Weather.x) * (0.12 + 0.88 * calm) * fine;
		}
		// swell that is still seen where the ripples are not
		vec2 s = spot.xz;
		slope += vec2(sin(s.x * 0.0307 + s.y * 0.0215 + Cam.w * 0.5) + sin(s.x * 0.0092 - s.y * 0.0169 + Cam.w * 0.3), sin(s.y * 0.0261 - s.x * 0.0138 + Cam.w * 0.4) + sin(s.y * 0.0077 + s.x * 0.0123 + Cam.w * 0.2)) * 0.007 * mid;
		vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y)), hue = linear(w.rgb);
		hue /= max(0.02, max(hue.r, max(hue.g, hue.b)));
		vec3 soak = exp(-thick * (vec3(0.34, 0.105, 0.075) * (1.35 - 0.75 * hue)));
		vec3 around = Direct.rgb * max(Light.y, 0.0) * open * 0.55 + Ambient.rgb * 0.85, bed = linear(floor_) * (Direct.rgb * max(Light.y, 0.0) * open + Ambient.rgb * 0.8) * exp(-deep * 0.18);
		vec3 body = bed * soak + vec3(0.020, 0.090, 0.115) * (0.35 + hue) * around * (1.0 - soak);
		float f = 0.02 + 0.98 * pow(1.0 - max(dot(n, -v), 0.0), 5.0), rough = 1.0 - 0.45 * smoothstep(200.0, 3000.0, dist);
		vec3 r = reflect(v, n);
		r.y = abs(r.y) + 0.03 * (1.0 - fine);                                   // waves tilt the mirror, mostly towards the higher sky
		float glint = max(dot(normalize(Light.xyz - v), n), 0.0), wide = mix(160.0, 60.0, smoothstep(100.0, 2500.0, dist));
		done = mix(body, heaven(normalize(r)), f * rough) + Direct.rgb * open * (pow(glint, 900.0) * 9.0 * fine + pow(glint, wide) * 0.55 * (0.35 + 0.65 * fine));
		out0 = vec4(encode(misty(done, place)), 1.0);
		return;
	}

	// single blocks, as long as they can be told apart
	vec3 b = floor(spot - normal * 0.02);
	float speck = hash3(b) - 0.5, patchy = hash3(floor(spot / 4.0 - normal * 0.02) + 7.0) - 0.5;
	if (wall) {
		// under the turf there is earth, under the earth rock
		vec3 earth = vec3(0.44, 0.32, 0.23), rock = vec3(0.47, 0.47, 0.48);
		if (kind > 0.5 && kind < 0.8 && below < 40.0) {
			float deep = smoothstep(2.0, 7.0, below + speck * 3.0);
			c = mix(mix(c * 0.94, earth, 0.42 * smoothstep(0.4, 1.2, below)), rock, deep * 0.85);
		} else if (kind > 0.8) c *= mix(0.90, 0.55, smoothstep(0.0, 8.0, below));       // under the crowns it is dark
	}
	c *= 1.0 + speck * (kind > 0.8 ? 0.22 : 0.10) * fine + patchy * 0.07 * mid;
#ifdef SMOOTH
	// tree beside tree, although the net is too wide for them
	float wood = smoothstep(0.72, 0.95, kind) * (1.0 - smoothstep(1500.0, 5500.0, dist));
	if (wood > 0.0) {
		vec2 q = spot.xz / 7.0, i = floor(q), f = fract(q) - 0.5 - (vec2(hash(i), hash(i + 31.0)) - 0.5) * 0.4;
		float crown = 1.0 - smoothstep(0.15, 0.62, length(f)), side = dot(normalize(f + 1e-4), normalize(Light.xz + 1e-4));
		c *= mix(1.0, (0.62 + 0.46 * crown) * (0.88 + 0.24 * hash(i + 17.0)) * (1.0 + 0.22 * side * crown), wood);
	}
#endif

	if (Mode.x < 0.5) {
		// as the game shades its own blocks
		vec3 sky = texture(Lightmap, vec2(0.5 / 16.0, 15.5 / 16.0)).rgb;
		done = c * sky * (wall ? abs(normal.x) > 0.5 ? 0.6 : 0.8 : 1.0) * mix(0.55, 1.0, light.g) * mix(0.82, 1.0, light.r);
		vec3 T = clear(place);
		out0 = vec4(done * T + GameFog.rgb * (1.0 - T), 1.0);
		return;
	}
	vec3 albedo = linear(c);
	if (Air.w > 0.5) {                                                               // the Moon carries its light in its colour
		out0 = vec4(encode(albedo * 1.05), 1.0);
		return;
	}
	// steps smaller than a few pixels are no longer steps but a slope
#ifdef SMOOTH
	float far = 1.0;
#else
	float far = 0.92 * (1.0 - smoothstep(1.5, 9.0, cellSize / dist * Screen.y * 0.7));
#endif
	vec3 slope = vec3(light.b * 2.0 - 1.0, 0.0, light.a * 2.0 - 1.0);
	slope.y = sqrt(max(0.04, 1.0 - dot(slope, slope)));
	vec3 n = normalize(mix(normal, slope, far));
	float open = Light.w * light.r * shade_clouds(place), sky = sqrt(clamp(light.g, 0.0, 1.0));
	done = albedo * lit(n, open, sky, 0.0, kind > 0.8 ? 0.35 : 0.0);
	if (wall) done *= mix(mix(0.72, 1.0, far), 1.0, smoothstep(cellSize * 1.6, 0.0, below));      // darker towards the foot of a step
	out0 = vec4(encode(misty(done, place)), 1.0);
}
