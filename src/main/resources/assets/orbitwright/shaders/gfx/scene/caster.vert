#include shadow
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
