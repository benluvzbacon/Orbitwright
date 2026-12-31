#version 150

in vec3 Position;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 Place;   // grid relative to the column the globe is bent around, flat up to, radius
uniform vec4 Eye;     // camera relative to that column at height 0, height that the radius belongs to
out vec4 tone;
out vec2 at;
out float dist;

void main() {
	vec2 p = Position.xz + Place.xy;
	float d = length(p), bend = max(0.0, d - Place.z) / Place.w, r = Place.w + Position.y - Eye.w;
	vec2 dir = d > 0.001 ? p / d : vec2(0.0);
	vec3 v = vec3(dir.x * (min(d, Place.z) + r * sin(bend)), Position.y - r * (1.0 - cos(bend)), dir.y * (min(d, Place.z) + r * sin(bend))) - Eye.xyz;
	gl_Position = ProjMat * ModelViewMat * vec4(v, 1.0);
	tone = Color;
	at = Position.xz;
	dist = length(v);
}
