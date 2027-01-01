#include common
#include light
#include shadows
#ifdef METAL
#include mirror
#endif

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

#ifdef METAL
#define GLOSS tint.a
#else
#define GLOSS 0.0
#endif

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
	vec3 shine = vec3(0.0);
	if (Count.x > 0.5) light += lamps_near(place, n, v, GLOSS, shine);
	vec3 col = albedo * light + shine;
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
		if (Count.z > 0.5 && dist < 24.0) {                           // what stands around it
			vec4 m = mirrored(place, r, noise);
			world = mix(world, m.rgb, m.a * 0.85);
		}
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
