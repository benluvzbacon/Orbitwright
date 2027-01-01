#include frame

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
