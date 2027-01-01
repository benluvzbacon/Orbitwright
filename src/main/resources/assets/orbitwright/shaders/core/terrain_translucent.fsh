#version 150
// made by tools/build_shaders.py
#define TAPS 5
#define BLEND
#define MIRROR
layout(std140) uniform Frame {
	mat4 View;        // axes of the world -> camera
	mat4 Both;        // place relative to the camera -> clip space of the game
	mat4 Inverse;
	mat4 Last;        // the same for the picture before
	mat4 Shadow;      // place relative to the camera -> clip space of the shadow map
	mat4 FarBoth;     // clip space of the distant land
	mat4 FarInverse;
	vec4 Cam;         // place modulo 4096 (y true), seconds
	vec4 Sun;         // direction, day 0..1
	vec4 Light;       // direction to what casts the shadows, their strength
	vec4 Direct;      // its colour; 1 at night
	vec4 Ambient;     // colour of the light from the sky; how used to daylight the eye is
	vec4 Zenith;      // with w of these three: ground of another Earth far away, black at home
	vec4 Horizon;
	vec4 Glow;
	vec4 Screen;      // size, 1 / size
	vec4 Weather;     // rain, thunder, clouds, wet ground
	vec4 CloudBox;    // lower and upper edge, blackness of the sky, whether there are any
	vec4 Bend;        // -, -, height of the sea, render distance
	vec4 GameFog;     // colour the game would use
	vec4 Air;         // thickness at the ground, height at which it has thinned to a third, camera under water, place 0 Earth 1 Moon 2 other
	vec4 Still;       // water in the texture atlas
	vec4 Flow;
	vec4 Mode;        // 1 with the light of the mod, brightness of the sky, random, number of the picture
	vec4 Drift;       // way of the clouds, camera modulo 8192
	vec4 Map;         // blocks covered by the shadow map, its size, is there one, its depth
	vec4 Storm;       // how hard the storm is, thin high clouds, wind, -
	vec4 Rift;        // direction to the Earth that comes near, width of the hole it makes in the clouds (0 none)
	vec4 RiftHue;     // its colour, how much the clouds turn around it
	vec4 Flash;       // place of a lightning bolt relative to the camera, its brightness
	vec4 FlashHue;    // its colour, how bright the whole sky is
	vec4 Twist[4];    // two tornadoes, for each: foot relative to the camera and width; how far down, strength, phase, height of the clouds above the foot
	vec4 Lamp[24];    // twelve lights, for each: place relative to the camera and reach; colour
	vec4 Count;       // lights, tornadoes, steps of a reflection, steps of the high clouds
	vec4 Edge;        // the world is a cube: middle of its upper face relative to the camera (x z), half its edge
};


vec3 linear(vec3 c) { return pow(max(c, 0.0), vec3(2.2)); }
vec3 encode(vec3 c) { return pow(max(c, 0.0), vec3(1.0 / 2.2)); }
float hash(vec2 p) { p = fract(p * vec2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
float hash3(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
// noise without visible pattern, different in every picture
float grain(vec2 pixel) { return fract(52.9829189 * fract(dot(pixel + 5.588238 * mod(Mode.w, 64.0), vec2(0.06711056, 0.00583715)))); }

// the same without change from picture to picture, for effects that nothing smooths over time
float grit(vec2 pixel) { return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)))); }

// colour of the clear sky, linear
vec3 heaven(vec3 d) {
	float y = max(d.y, 0.0), s = max(dot(d, Sun.xyz), 0.0);
	vec3 c = mix(Horizon.rgb, Zenith.rgb, 1.0 - pow(1.0 - y, 3.2));
	float low = pow(1.0 - y, 4.0);
	c += Glow.rgb * (pow(s, 6.0) * 0.42 * low + pow(s, 48.0) * 0.55 + pow(s, 900.0) * 1.4);
	// the light of dusk opposite to the sun
	c += vec3(0.16, 0.07, 0.10) * low * pow(max(-dot(d.xz, Sun.xz), 0.0), 2.0) * (1.0 - smoothstep(0.0, 0.25, abs(Sun.y)));
	c += FlashHue.rgb * FlashHue.a * (0.10 + 0.25 * low);
	return c * (1.0 - CloudBox.z);
}

// how much air lies between the camera and a place, by colour
vec3 clear(vec3 p) {
	float d = length(p), h = Air.y, y0 = max(Cam.y - Bend.z, 0.0), y1 = max(y0 + p.y, 0.0), a = exp(-y0 / h), b = exp(-y1 / h);
	float mean = abs(y1 - y0) < 1.0 ? a : h * abs(a - b) / abs(y1 - y0);
	return exp(-vec3(0.72, 1.0, 1.42) * Air.x * d * mean);
}

// the sky, and below it, on another Earth, land that goes on under the haze where the game has none any more
vec3 beyond(vec3 d) {
	vec3 flat_ = normalize(vec3(d.x, max(d.y, 0.0), d.z) + vec3(1e-5, 0.0, 0.0)), soil = vec3(Zenith.w, Horizon.w, Glow.w);
	vec3 h = heaven(flat_);
	if (d.y > -0.004 || soil.r + soil.g + soil.b <= 0.0) return h;
	float t = max(Cam.y - Bend.z + 6.0, 8.0) / -d.y;
	vec3 p = d * t;
	vec2 g = (Cam.xz + p.xz) * 0.00153398;                       // whole waves in 4096 blocks
	float hills = sin(g.x * 9.0 + 2.0 * sin(g.y * 5.0)) + sin(g.y * 13.0 + 2.0 * sin(g.x * 7.0)) + 0.6 * sin(g.x * 31.0 + g.y * 23.0 + 1.5 * sin(g.y * 17.0));
	vec3 c = soil * (1.0 + 0.13 * hills * exp(-t * 0.0006)) * (Direct.rgb * max(Light.y, 0.12) * 0.75 + Ambient.rgb);
	return mix(h, c, clear(p) * smoothstep(0.004, 0.05, -d.y));
}

vec3 misty(vec3 c, vec3 p) {
	vec3 T = clear(p), d = normalize(p);
	d.y = max(d.y, 0.0) * 0.5 + 0.02;
	return c * T + heaven(normalize(d)) * (1.0 - T);
}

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

// The map is drawn with more detail near the camera; both sides bend it the same way.
vec2 shadow_bend(vec2 p) {
	return p / (0.10 + 0.90 * length(p));
}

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


uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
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


in vec3 place;
in vec4 tint;
in vec2 texCoord;
in vec2 lamps;
in vec3 side;
flat in vec4 stuff;
out vec4 fragColor;

vec3 finish(vec3 c, float dist) {
	vec3 e;
	if (Air.w < 0.5 && Air.z < 0.5) {
		e = encode(misty(c, place));
		// without any distant land the world ends at the render distance, and the haze hides it
		float f = smoothstep(FogStart, FogEnd, max(length(place.xz), abs(place.y)));
		return mix(e, encode(beyond(normalize(place))), f);
	}
	e = encode(c);
	return mix(e, FogColor.rgb, smoothstep(FogStart, FogEnd, max(length(place.xz), abs(place.y))) * FogColor.a);
}

/** The game's own light as the least there is: brightness setting, night vision, darkness. */
vec3 least() {
	vec3 dim = texture(Sampler2, vec2(0.5 / 16.0)).rgb;
	return linear(dim) * 0.9;
}

// The surface of the water, the same for the blocks of the game and the land beyond them.
float bumps(vec2 p) {
	vec2 i = floor(p), f = fract(p);
	f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
	return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y) - 0.5;
}

/** Swell with ripples on it, each size running its own way so that no pattern shows. */
float wave(vec2 p, float t) {
	mat2 turn = mat2(0.80, 0.60, -0.60, 0.80);
	float a = bumps(p * 0.16 + vec2(t * 0.22, t * 0.10)) * 1.5;
	p = turn * p;
	a += bumps(p * 0.41 + vec2(-t * 0.30, t * 0.36)) * 0.62;
	p = turn * p;
	a += bumps(p * 1.05 + vec2(t * 0.62, -t * 0.48)) * 0.24;
	p = turn * p;
	return a + bumps(p * 2.7 + vec2(t * 0.9, t * 1.2)) * 0.075;
}


#ifdef BLEND
vec3 behind(vec2 uv, float z) {
	vec4 p = Inverse * vec4(vec3(uv, z) * 2.0 - 1.0, 1.0);
	return p.xyz / p.w;
}

vec4 water(float dist, float open) {
	// the game gives every side of the water the same normal
	vec3 v = place / dist, side = normalize(cross(dFdx(place), dFdy(place)));
	if (dot(side, v) > 0.0) side = -side;
	vec3 n = side;
	vec2 uv = gl_FragCoord.xy * Screen.zw;
	bool flat_ = abs(side.y) > 0.5;
	vec2 w = flat_ ? place.xz + Cam.xz : vec2(place.x + place.z + Cam.x + Cam.z, place.y + Cam.y + Cam.w * 3.0);
	w += 0.6 * sin(w.yx * 0.23 + Cam.w * 0.3);
	float calm = 1.0 / (1.0 + dist * 0.018), e = 0.16, h = wave(w, Cam.w), hx = wave(w + vec2(e, 0.0), Cam.w), hz = wave(w + vec2(0.0, e), Cam.w);
	vec2 slope = vec2(hx - h, hz - h) / e * (0.17 + 0.20 * Weather.x) * (0.12 + 0.88 * calm);
	if (Weather.x > 0.0 && lamps.y > 0.9) {                      // rings of rain drops
		vec2 cell = floor(w * 2.2), f = fract(w * 2.2) - 0.5;
		float r = hash(cell), age = fract(Cam.w * 1.3 + r * 7.0), ring = length(f - (vec2(r, fract(r * 7.7)) - 0.5) * 0.4) - age * 0.45;
		slope += normalize(f + 0.001) * exp(-ring * ring * 900.0) * (1.0 - age) * 0.35 * Weather.x * calm;
	}
	if (flat_) n = normalize(vec3(-slope.x, 1.0, -slope.y) * vec3(1.0, side.y, 1.0));
	else n = normalize(side + vec3(slope.x, slope.y, slope.x) * 0.5);
	bool under = Air.z > 0.5;
	if (dot(n, v) > 0.0) n = -n;

	// what lies below, bent by the surface
	float z0 = texture(SceneDepth, uv).r;
	vec3 bottom = behind(uv, z0);
	float thick = max(0.0, length(bottom) - dist);
	vec2 shift = n.xz * clamp(thick * 0.10, 0.0, 0.055) / (1.0 + dist * 0.05), at = clamp(uv + shift, 0.001, 0.999);
	float z1 = texture(SceneDepth, at).r;
	vec3 seen = behind(at, z1);
	if (length(seen) < dist) { at = uv; seen = bottom; z1 = z0; }
	thick = max(0.0, length(seen) - dist);
	if (z1 >= 1.0) thick = 60.0;
	vec3 ground = linear(texture(Scene, at).rgb), hue = linear(tint.rgb);
	if (z1 >= 1.0 && flat_ && v.y < 0.0) {                       // the ground below has not been drawn: as if it were deep and dark there
		thick = 20.0 / max(-v.y, 0.12);
		ground = vec3(0.004, 0.012, 0.016);
	}
	hue /= max(0.02, max(hue.r, max(hue.g, hue.b)));
	vec3 soak = exp(-thick * (vec3(0.34, 0.105, 0.075) * (1.35 - 0.75 * hue)));
	vec3 around = Direct.rgb * max(Light.y, 0.0) * open * 0.55 + Ambient.rgb * lamps.y * lamps.y * 0.85 + vec3(1.0, 0.70, 0.42) * lamps.x * lamps.x * 0.35 + least();
	vec3 deep = vec3(0.020, 0.090, 0.115) * (0.35 + 1.0 * hue) * around;
	vec3 inside = under ? ground * 0.92 : ground * soak + deep * (1.0 - soak);
	// foam where the water is a hand deep
	if (!under && flat_ && z1 < 1.0) {
		float shore = 1.0 - smoothstep(0.0, 0.32, thick * max(-v.y, 0.12)), f = sin(thick * 34.0 - Cam.w * 2.2 + h * 5.0) * 0.5 + 0.5;
		inside += around * shore * (0.10 + 0.32 * f * f);
	}

	// what is mirrored: the scene where the ray meets it, else the sky
	float c = max(dot(n, -v), 0.0), fresnel = 0.02 + 0.98 * pow(1.0 - c, 5.0);
	if (under) fresnel = c < 0.66 ? 1.0 : 0.05;
	vec3 r = reflect(v, n);
	vec3 up = r;
	up.y = abs(up.y);
	vec3 mirror = heaven(up) * mix(0.10, 1.0, lamps.y * lamps.y) * (Air.w > 0.5 ? 0.0 : 1.0);
	if (under) mirror = deep * 2.0;
#ifdef MIRROR
	if (r.y > 0.0 || under) {
		float t = 0.6 + dist * 0.04, noise = grit(gl_FragCoord.xy), hit = 0.0;
		vec2 found = uv;
		float last = 0.0;
		for (int i = 0; i < 22; i++) {
			vec3 q = place + r * (t * (0.75 + 0.5 * noise));
			vec4 s = Both * vec4(q, 1.0);
			if (s.w <= 0.05) break;
			vec2 k = s.xy / s.w * 0.5 + 0.5;
			if (k.x < 0.0 || k.y < 0.0 || k.x > 1.0 || k.y > 1.0) break;
			float z = texture(SceneDepth, k).r;
			if (z < 1.0) {
				float d = length(behind(k, z)), l = length(q);
				if (l > d + 0.05 && l < d + 1.5 + t * 0.55) {
					// go back half a step at a time to where it went in
					float a = last, b = t;
					for (int j = 0; j < 4; j++) {
						float m = (a + b) * 0.5;
						vec4 s2 = Both * vec4(place + r * m, 1.0);
						vec2 k2 = s2.xy / s2.w * 0.5 + 0.5;
						float z2 = texture(SceneDepth, k2).r;
						if (z2 < 1.0 && length(place + r * m) > length(behind(k2, z2))) { b = m; k = k2; } else a = m;
					}
					found = k;
					vec2 edge = smoothstep(0.0, 0.08, k) * smoothstep(0.0, 0.08, 1.0 - k);
					hit = edge.x * edge.y;
					break;
				}
			}
			last = t;
			t *= 1.32;
		}
		if (hit <= 0.0 && !under) {                               // far mountains are not in the depth, but they are in the picture
			vec4 q = Both * vec4(r, 0.0);
			vec2 k = q.xy / max(q.w, 0.001) * 0.5 + 0.5;
			if (q.w > 0.0 && k.x > 0.0 && k.y > 0.0 && k.x < 1.0 && k.y < 1.0 && texture(SceneDepth, k).r >= 1.0) {
				vec2 edge = smoothstep(0.0, 0.08, k) * smoothstep(0.0, 0.08, 1.0 - k);
				hit = edge.x * edge.y;
				found = k;
			}
		}
		mirror = mix(mirror, linear(texture(Scene, found).rgb), hit);
	}
#endif
	vec3 col = mix(inside, mirror, fresnel);
	if (!under) {
		float s = max(dot(normalize(Light.xyz - v), n), 0.0);
		col += Direct.rgb * open * (pow(s, 900.0) * 9.0 + pow(s, 160.0) * 0.55) * lamps.y;
	}
	return vec4(col, 1.0);
}
#endif

void main() {
	vec4 t = texture(Sampler0, texCoord);
#ifdef CUT
	if (t.a < CUT) discard;
#endif
	float kind = stuff.x, dist = length(place), noise = grit(gl_FragCoord.xy);
	bool plant = kind == 1.0 || kind == 5.0, leaves = kind == 2.0;
	vec3 n = normalize(side);
	float shaded = n.y > 0.5 ? 1.0 : n.y < -0.5 ? 0.5 : abs(n.z) > 0.5 ? 0.8 : 0.6;
	vec3 c = tint.rgb / (plant || kind == 3.0 ? 1.0 : shaded);
	float open = Light.w;
	bool faces = plant || leaves || dot(n, Light.xyz) > 0.0;
	if (open > 0.0 && (faces || kind == 3.0) && lamps.y > 0.02) {
		vec3 out_ = plant ? vec3(0.0, 1.0, 0.0) : n;
		open *= shadow_at(place, out_, noise, TAPS, dist < 40.0 ? 0.11 : 0.18) * shade_clouds(place);
		open *= smoothstep(0.0, 0.35, lamps.y);
	} else open = 0.0;
	if (plant) n = vec3(0.0, 1.0, 0.0);
#ifdef BLEND
	if (kind == 3.0) {
		vec4 w = water(dist, open);
		fragColor = vec4(finish(w.rgb, dist), 1.0);
		return;
	}
#endif
	vec3 albedo = linear(t.rgb * min(c, 1.4) * ColorModulator.rgb);
	vec3 light;
	if (Air.w > 1.5) light = linear(texture(Sampler2, clamp(lamps, 0.03, 0.97)).rgb) * linear(vec3(shaded));      // Nether and End: the game's own
	else if (Air.w > 0.5) {                                                   // the Moon: sunlight is in the colour already
		float sun = mix(1.0, open, step(0.02, dot(n, Light.xyz)));
		light = vec3(1.18) * mix(0.10, 1.0, sun) * lamps.y * lamps.y * linear(vec3(shaded)) + vec3(1.0, 0.86, 0.66) * 1.3 * pow(lamps.x, 3.0);
	} else light = lit(n, open, lamps.y, lamps.x, plant ? 0.55 : leaves ? 0.40 : 0.0);
	light = max(light, least());
	vec3 shine = vec3(0.0);
	if (Count.x > 0.5) light += lamps_near(place, n, place / dist, kind == 6.0 ? 1.0 : 0.0, shine);
	vec3 col = albedo * light + shine;
	if (stuff.y > 0.0) {
		float bright = dot(t.rgb, vec3(0.3, 0.55, 0.15));
		col = mix(col, linear(t.rgb * min(c, 1.4)) * 2.6, stuff.y * smoothstep(0.35, 0.80, bright));
	}
	// wet ground and polished blocks mirror the sky
	float wet = Weather.w * smoothstep(0.93, 1.0, lamps.y) * step(0.5, n.y) * (plant || leaves ? 0.0 : 1.0) * (Air.w < 0.5 ? 1.0 : 0.0), smooth_ = kind == 6.0 ? 0.62 : 0.0;
	if (wet + smooth_ > 0.0) {
		vec3 v = place / dist, r = reflect(v, n);
		float puddle = smoothstep(0.42, 0.62, hash(floor((place.xz + Cam.xz) * 0.5)) * 0.35 + 0.5 * (sin((place.x + Cam.x) * 0.31) * sin((place.z + Cam.z) * 0.27) * 0.5 + 0.5) + 0.2);
		float f = (mix(0.04, 0.20, smooth_) + 0.90 * pow(1.0 - max(dot(n, -v), 0.0), 5.0)) * max(wet * (0.35 + 0.65 * puddle), smooth_);
		col *= 1.0 - 0.28 * wet;
		vec3 up = vec3(r.x, abs(r.y), r.z), world = heaven(up) * lamps.y * lamps.y * (Air.w < 0.5 ? 1.0 : 0.0);
		if (Count.z > 0.5 && dist < 48.0) {
			vec4 m = mirrored(place, r, noise);
			world = mix(world, m.rgb, m.a * (1.0 - smoothstep(32.0, 48.0, dist)));
		}
		col = mix(col, world, f * 0.75);
		float s = max(dot(normalize(Light.xyz - v), n), 0.0);
		col += Direct.rgb * open * pow(s, 90.0) * 0.8 * max(wet, smooth_);
	}
	fragColor = vec4(finish(col, dist), t.a * tint.a * ColorModulator.a);
}
