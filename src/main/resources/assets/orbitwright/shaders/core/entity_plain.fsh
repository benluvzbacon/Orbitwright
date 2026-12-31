#version 150
// made by tools/build_shaders.py
#define TAPS 5
#define CUT 0.1
#define PLAIN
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
	vec4 Zenith;
	vec4 Horizon;
	vec4 Glow;
	vec4 Screen;      // size, 1 / size
	vec4 Weather;     // rain, thunder, clouds, wet ground
	vec4 CloudBox;    // lower and upper edge, blackness of the sky, whether there are any
	vec4 Bend;        // 1 / radius of the ground, flat up to, height of the sea, render distance
	vec4 GameFog;     // colour the game would use
	vec4 Air;         // thickness at the ground, height at which it has thinned to a third, camera under water, place 0 Earth 1 Moon 2 other
	vec4 Still;       // water in the texture atlas
	vec4 Flow;
	vec4 Mode;        // 1 with the light of the mod, brightness of the sky, random, number of the picture
	vec4 Drift;       // way of the clouds, camera modulo 8192
	vec4 Map;         // blocks covered by the shadow map, its size, is there one, its depth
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
	return c * (1.0 - CloudBox.z);
}

// how much air lies between the camera and a place, by colour
vec3 clear(vec3 p) {
	float d = length(p), h = Air.y, y0 = max(Cam.y - Bend.z, 0.0), y1 = max(y0 + p.y, 0.0), a = exp(-y0 / h), b = exp(-y1 / h);
	float mean = abs(y1 - y0) < 1.0 ? a : h * abs(a - b) / abs(y1 - y0);
	return exp(-vec3(0.72, 1.0, 1.42) * Air.x * d * mean);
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
	return Direct.rgb * d * open + around * sky * sky * (0.25 + 0.75 * sky) + vec3(1.0, 0.70, 0.42) * 1.5 * l;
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

in vec3 place;
in vec4 tint;
in vec4 overlay;
in vec2 texCoord;
in vec2 lamps;
in vec3 side;
out vec4 fragColor;

vec3 least_() { return linear(texture(Sampler2, vec2(0.5 / 16.0)).rgb) * 0.5; }

void main() {
	vec4 t = texture(Sampler0, texCoord);
#ifdef CUT
	if (t.a < CUT) discard;
#endif
	float dist = length(place), noise = grit(gl_FragCoord.xy);
	vec3 n = normalize(side), v = place / max(dist, 0.001);
	float open = Light.w;
	if (open > 0.0 && dot(n, Light.xyz) > 0.0 && lamps.y > 0.02) open *= shadow_at(place, n, noise, TAPS, 0.07) * shade_clouds(place) * smoothstep(0.0, 0.35, lamps.y);
	else open = 0.0;
	vec3 base = t.rgb * tint.rgb * ColorModulator.rgb;
	base = mix(overlay.rgb, base, overlay.a);
	vec3 albedo = linear(base), light;
	if (Air.w > 1.5) light = linear(texture(Sampler2, clamp(lamps, 0.03, 0.97)).rgb) * (0.55 + 0.45 * n.y * 0.5 + 0.2);
	else light = lit(n, open, lamps.y, lamps.x, 0.0);
	light = max(light, linear(texture(Sampler2, vec2(0.5 / 16.0)).rgb) * 0.9);
	light = max(light, vec3(smoothstep(0.995, 1.0, lamps.x) * smoothstep(0.995, 1.0, lamps.y)) * 0.9);         // drawn at full brightness on purpose
	vec3 col = albedo * light;
#ifdef METAL
	// gloss arrives in the alpha of the colour: the sky, the ground and the sun in a painted, curved metal plate
	float gloss = tint.a;
	if (gloss > 0.02) {
		vec3 r = reflect(v, n);
		float c = max(dot(n, -v), 0.0), f = 0.10 + 0.90 * pow(1.0 - c, 4.0);
		vec3 floor_ = (Direct.rgb * max(Light.y, 0.0) * Light.w * 0.55 + Ambient.rgb * 0.5) * vec3(0.16, 0.15, 0.12);
		vec3 world = Air.w < 0.5 ? mix(floor_, heaven(vec3(r.x, max(r.y, 0.0), r.z)), smoothstep(-0.12, 0.10, r.y)) : Air.w < 1.5 ? mix(vec3(0.25) * max(Light.w, 0.2), vec3(0.01), smoothstep(-0.05, 0.05, r.y)) : vec3(0.10, 0.08, 0.07);
		// strip lights of a workshop, when there is no sky
		float lamp = smoothstep(0.86, 0.95, sin(r.y * 9.0 + 1.2) * 0.5 + 0.5) * 0.5;
		vec3 room = vec3(1.0, 0.86, 0.70) * (0.10 + lamp) * lamps.x * lamps.x + least_();
		world = world * lamps.y * lamps.y + room * (1.0 - 0.7 * lamps.y);
		vec3 paint = mix(vec3(1.0), albedo / max(0.05, max(albedo.r, max(albedo.g, albedo.b))), 0.72);
		col = col * (1.0 - 0.35 * gloss) + world * paint * f * gloss * 1.9;
		vec3 half_ = normalize(Light.xyz - v);
		float s = max(dot(half_, n), 0.0);
		col += Direct.rgb * open * mix(paint, vec3(1.0), 0.35) * (pow(s, 48.0) * 0.55 + pow(s, 420.0) * 2.6) * gloss;
	}
	float alpha = 1.0;
#else
	float alpha = t.a * tint.a * ColorModulator.a;
#endif
	vec3 e;
	if (Air.w < 0.5 && Air.z < 0.5) e = encode(misty(col, place));
	else e = mix(encode(col), FogColor.rgb, smoothstep(FogStart, FogEnd, max(length(place.xz), abs(place.y))) * FogColor.a);
	fragColor = vec4(e, alpha);
}
