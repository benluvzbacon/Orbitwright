#version 150

in vec3 Position;
uniform mat4 Inv;
out vec3 ray;

// One rectangle over the whole screen. Inv turns a place on it straight into a direction, so the ray is exact at every pixel:
// taken from the far plane it would come out of the difference of two almost equal numbers, and the sky would tremble.
void main() {
	ray = mat3(Inv) * vec3(Position.xy, 1.0);
	gl_Position = vec4(Position.xy, 1.0, 1.0);
}
