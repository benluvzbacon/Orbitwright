#version 150
// made by tools/build_shaders.py
uniform sampler2D Sampler0;
in vec2 texCoord;
in float alpha;
out vec4 fragColor;

void main() {
	if (texture(Sampler0, texCoord).a * alpha < 0.35) discard;
	fragColor = vec4(1.0);
}
