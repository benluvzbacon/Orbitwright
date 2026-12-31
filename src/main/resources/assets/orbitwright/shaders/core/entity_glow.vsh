#version 150
// made by tools/build_shaders.py
in vec3 Position;
in vec4 Color;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 place;
out vec4 tint;
out vec2 texCoord;

void main() {
	place = Position;
	tint = Color;
	texCoord = UV0;
	gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
