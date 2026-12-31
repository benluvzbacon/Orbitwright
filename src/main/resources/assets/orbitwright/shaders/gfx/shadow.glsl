// The map is drawn with more detail near the camera; both sides bend it the same way.
vec2 shadow_bend(vec2 p) {
	return p / (0.10 + 0.90 * length(p));
}
