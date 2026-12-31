#version 150
// made by tools/build_shaders.py
#define TAPS 6
#define CUT 0.1
#define METAL
in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 place;
out vec4 tint;
out vec4 overlay;
out vec2 texCoord;
out vec2 lamps;
out vec3 side;

void main() {
	place = Position;
	tint = Color;
	side = Normal;
	texCoord = UV0;
	lamps = clamp(vec2(UV2) / 240.0, 0.0, 1.0);
#ifdef PLAIN
	overlay = vec4(1.0);
#else
	overlay = texelFetch(Sampler1, UV1, 0);
#endif
	gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
}
