uniform sampler2D Source;
uniform float Much;
in vec2 uv;
out vec4 out0;

void main() {
	vec2 t = 1.0 / vec2(textureSize(Source, 0));
	vec3 s = textureLod(Source, uv, 0.0).rgb * 4.0;
	for (int i = 0; i < 4; i++) {
		vec2 o = vec2(i < 2 ? -1.0 : 1.0, (i & 1) == 0 ? -1.0 : 1.0);
		s += textureLod(Source, uv + o * t, 0.0).rgb + textureLod(Source, uv + (i < 2 ? vec2(o.x, 0.0) * o.y : vec2(0.0, o.x) * o.y) * t, 0.0).rgb * 2.0;
	}
	out0 = vec4(s / 16.0 * Much, 1.0);
}
