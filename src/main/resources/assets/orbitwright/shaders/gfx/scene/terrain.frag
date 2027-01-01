#include common
#include light
#include shadows

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
#include mirror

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

#include waves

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
