#version 150

in vec3 Position;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Place;   // grid relative to a column; middle of the face of the cube relative to it
uniform vec4 Eye;     // camera relative to that column at height 0, half the edge of the cube
out vec4 tone;
out vec2 at;
out vec3 rim;
out float dist;

void main() {
	vec2 p = Position.xz + Place.xy;
	vec3 v = vec3(p.x, Position.y, p.y) - Eye.xyz;
	gl_Position = ProjMat * ModelViewMat * vec4(v, 1.0);
	tone = Color;
	at = Position.xz;
	rim = vec3(p - Place.zw, Eye.w);
	dist = length(v);
}
