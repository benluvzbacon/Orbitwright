#version 150
// made by tools/build_shaders.py
#define TAPS 5
#define BLEND
#define MIRROR
layout(std140) uniform Frame {
	mat4 View;        // axes of the world -> camera
	mat4 Both;        // place relative to the camera -> clip space of the game
	mat4 Inverse;
	mat4 Last;        // the same for the picture before
	mat4 Shadow;      // place relative to the camera -> clip space of the shadow map
	mat4 FarBoth;     // clip space of the distant land
	mat4 FarInverse;
	vec4 Cam;         // place modulo 4096 (y true), seconds
	vec4 Sun;         // direction, day 0..1
	vec4 Light;       // direction to what casts the shadows, their strength
	vec4 Direct;      // its colour; 1 at night
	vec4 Ambient;     // colour of the light from the sky; how used to daylight the eye is
	vec4 Zenith;      // with w of these three: ground of another Earth far away, black at home
	vec4 Horizon;
	vec4 Glow;
	vec4 Screen;      // size, 1 / size
	vec4 Weather;     // rain, thunder, clouds, wet ground
	vec4 CloudBox;    // lower and upper edge, blackness of the sky, whether there are any
	vec4 Bend;        // -, -, height of the sea, render distance
	vec4 GameFog;     // colour the game would use
	vec4 Air;         // thickness at the ground, height at which it has thinned to a third, camera under water, place 0 Earth 1 Moon 2 other
	vec4 Still;       // water in the texture atlas
	vec4 Flow;
	vec4 Mode;        // 1 with the light of the mod, brightness of the sky, random, number of the picture
	vec4 Drift;       // way of the clouds, camera modulo 8192
	vec4 Map;         // blocks covered by the shadow map, its size, is there one, its depth
	vec4 Storm;       // how hard the storm is, thin high clouds, wind, -
	vec4 Rift;        // direction to the Earth that comes near, width of the hole it makes in the clouds (0 none)
	vec4 RiftHue;     // its colour, how much the clouds turn around it
	vec4 Flash;       // place of a lightning bolt relative to the camera, its brightness
	vec4 FlashHue;    // its colour, how bright the whole sky is
	vec4 Twist[4];    // two tornadoes, for each: foot relative to the camera and width; how far down, strength, phase, height of the clouds above the foot
	vec4 Lamp[24];    // twelve lights, for each: place relative to the camera and reach; colour
	vec4 Count;       // lights, tornadoes, steps of a reflection, steps of the high clouds
	vec4 Edge;        // the world is a cube: middle of its upper face relative to the camera (x z), half its edge
};


in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 ChunkOffset;
uniform sampler2D Materials;   // what a sprite of the atlas is made of

out vec3 place;
out vec4 tint;
out vec2 texCoord;
out vec2 lamps;
out vec3 side;
flat out vec4 stuff;           // 1 plant 2 leaves 3 water 4 shines 5 upper half of a plant 6 polished; how much it shines

void main() {
	vec3 p = Position + ChunkOffset;
	ivec2 cells = textureSize(Materials, 0);
	vec2 c = UV0 * vec2(cells);
	vec4 m = texelFetch(Materials, clamp(ivec2(c), ivec2(0), cells - 1), 0);
	float kind = floor(m.r * 255.0 + 0.5);
	stuff = vec4(kind, m.g, 0.0, 0.0);
	lamps = clamp(vec2(UV2) / 240.0, 0.0, 1.0);
	if (kind == 1.0 || kind == 2.0 || kind == 5.0) {
		vec3 w = p + vec3(Cam.x, Cam.y, Cam.z);
		float t = Cam.w, wind = (0.55 + 1.3 * Weather.x) * lamps.y;
		vec2 gust = vec2(sin(t * 1.7 + w.x * 0.35 + w.z * 0.21) + 0.5 * sin(t * 3.1 + w.z * 0.9), cos(t * 1.4 + w.z * 0.31 - w.x * 0.17) + 0.5 * sin(t * 2.7 + w.x * 1.1));
		gust += 1.2 * vec2(1.0, 0.4) * max(0.0, sin(t * 0.45 + w.x * 0.04 + w.z * 0.03));
		float top = 1.0 - clamp((floor(m.b * 255.0 + 0.5) + fract(c.y)) / max(1.0, floor(m.a * 255.0 + 0.5)), 0.0, 1.0);
		float much = kind == 2.0 ? 0.022 : (kind == 5.0 ? 1.0 + top : step(0.5, top)) * 0.055;
		p.xz += gust * much * wind;
		if (kind == 2.0) p.y += sin(t * 1.9 + w.x * 0.7 + w.z * 0.8) * 0.018 * wind;
	}
	place = p;
	side = Normal;
	tint = Color;
	texCoord = UV0;
	gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
}
