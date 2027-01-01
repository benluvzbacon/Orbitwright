#include common
#include cloud

in vec2 uv;
out vec4 out0;

void main() {
	float sum = 0.0;
	for (int i = 0; i < 5; i++) sum += cloud(uv * 8192.0, (16.0 + float(i) * 26.0) / (CloudBox.y - CloudBox.x), false, 1.0, 0.0);
	out0 = vec4(1.0 - exp(-sum * 1.7), 0.0, 0.0, 1.0);
}
