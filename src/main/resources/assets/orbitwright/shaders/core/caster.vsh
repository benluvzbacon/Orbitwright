#version 150
// made by tools/build_shaders.py
// The map is drawn with more detail near the camera; both sides bend it the same way.
vec2 shadow_bend(vec2 p) {
	return p / (0.10 + 0.90 * length(p));
}

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
out vec2 texCoord;
out float alpha;

void main() {
	vec4 c = ProjMat * ModelViewMat * vec4(Position + ChunkOffset, 1.0);
	c.xy = shadow_bend(c.xy);
	gl_Position = c;
	texCoord = UV0;
	alpha = Color.a;
}
