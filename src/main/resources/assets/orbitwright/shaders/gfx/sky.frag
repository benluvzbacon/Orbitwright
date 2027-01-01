#include common

in vec2 uv;
out vec4 out0;

void main() {
	vec4 e = Inverse * vec4(uv * 2.0 - 1.0, 1.0, 1.0);
	vec3 d = normalize(e.xyz / e.w);
	vec3 c = encode(beyond(d));
	out0 = vec4(c + (grit(gl_FragCoord.xy) - 0.5) / 200.0, 1.0);
}
