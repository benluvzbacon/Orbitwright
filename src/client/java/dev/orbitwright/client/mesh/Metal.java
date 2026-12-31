package dev.orbitwright.client.mesh;

import dev.orbitwright.client.gfx.Pipeline;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.function.Function;

/** Painted plates that mirror the sky, the ground and the sun. How glossy a plate is travels in the opacity of its colour. */
final class Metal extends RenderPhase {
	private static final Function<Identifier, RenderLayer> LAYER = Util.memoize(texture -> RenderLayer.of("ow_metal", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS, 1536, true, false,
			RenderLayer.MultiPhaseParameters.builder().program(new ShaderProgram(Pipeline::metalProgram)).texture(new Texture(texture, false, false)).transparency(NO_TRANSPARENCY).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).build(true)));

	static RenderLayer of(Identifier texture) {
		return LAYER.apply(texture);
	}

	private Metal() {
		super("", () -> { }, () -> { });
	}
}
