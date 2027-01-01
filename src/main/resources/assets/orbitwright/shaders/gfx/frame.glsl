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
