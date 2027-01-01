package dev.orbitwright.client.space;

import dev.orbitwright.Orbitwright;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.VertexFormats;

/** Every body in space is computed per pixel from its true shape; no polygons, no clipping planes. */
final class SpaceShaders {
	static ShaderProgram globe, moon, cosmos, lunar, second, breach;

	static void init() {
		CoreShaderRegistrationCallback.EVENT.register(context -> {
			context.register(Orbitwright.id("globe"), VertexFormats.POSITION, p -> globe = p);
			context.register(Orbitwright.id("moon"), VertexFormats.POSITION, p -> moon = p);
			context.register(Orbitwright.id("cosmos"), VertexFormats.POSITION, p -> cosmos = p);
			context.register(Orbitwright.id("second_earth"), VertexFormats.POSITION, p -> second = p);
			context.register(Orbitwright.id("breach"), VertexFormats.POSITION, p -> breach = p);
			context.register(Orbitwright.id("lunar"), VertexFormats.POSITION_COLOR, p -> lunar = p);
		});
	}

	static boolean ready() {
		return globe != null && moon != null && cosmos != null && lunar != null;
	}

	private SpaceShaders() {}
}
