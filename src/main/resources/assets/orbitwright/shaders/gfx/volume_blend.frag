#include common

uniform sampler2D Now;
uniform sampler2D NowPlace;
uniform sampler2D Before;
uniform sampler2D BeforePlace;
uniform float Trust;
in vec2 uv;
out vec4 out0;
out vec4 out1;

void main() {
	ivec2 k = ivec2(gl_FragCoord.xy), top = textureSize(Now, 0) - 1;
	vec4 c = texelFetch(Now, k, 0), low = c, high = c, sum = vec4(0.0);
	vec2 far = texelFetch(NowPlace, k, 0).rg;
	for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
		vec4 s = texelFetch(Now, clamp(k + ivec2(x, y), ivec2(0), top), 0);
		low = min(low, s);
		high = max(high, s);
		sum += s;
	}
	sum /= 9.0;
	vec4 e = Inverse * vec4(uv * 2.0 - 1.0, 1.0, 1.0);
	vec3 p = normalize(e.xyz / e.w) * far.r;
	vec4 was = Last * vec4(p, 1.0);
	vec2 at = was.xy / was.w * 0.5 + 0.5;
	bool there = was.w > 0.0 && at.x > 0.0 && at.y > 0.0 && at.x < 1.0 && at.y < 1.0;
	float keep = there ? Trust : 0.0;
	vec4 old = texture(Before, at);
	float seen = texture(BeforePlace, at).g;
	// something else stood there before
	if (abs(log2(max(seen, 0.1) / max(far.g, 0.1))) > 1.0) keep *= 0.25;
	keep *= 1.0 - 0.8 * min(1.0, FlashHue.a * 1.5);                     // lightning is gone before the eye can follow
	vec4 wide = (high - low) * 0.35;
	old = clamp(old, low - wide, high + wide);
	out0 = mix(mix(c, sum, 0.35), old, keep);
	out1 = vec4(far, 0.0, 1.0);
}
