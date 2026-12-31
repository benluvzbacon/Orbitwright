package dev.orbitwright.client.horizon;

import dev.orbitwright.client.mixin.SpriteContentsAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** What a block looks like from so far away that its texture is a single colour. Render thread only. */
final class Tones {
	/** Average colour of the top side; whether the game tints it. */
	record Tone(int rgb, boolean tinted, int index) { }

	private static final Map<BlockState, Tone> KNOWN = new IdentityHashMap<>();

	static void clear() {
		KNOWN.clear();
	}

	static Tone of(BlockState state) {
		return KNOWN.computeIfAbsent(state, Tones::look);
	}

	private static Tone look(BlockState state) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!state.getFluidState().isEmpty()) return new Tone(state.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER) ? 0x9A9A9A : 0xE0701C, state.getFluidState().isIn(net.minecraft.registry.tag.FluidTags.WATER), 0);
		BakedModel model = mc.getBakedModelManager().getBlockModels().getModel(state);
		List<BakedQuad> quads = model.getQuads(state, Direction.UP, Random.create(1));
		if (quads.isEmpty()) quads = model.getQuads(state, null, Random.create(1)).stream().filter(q -> q.getFace() == Direction.UP).toList();
		Sprite sprite = quads.isEmpty() ? model.getParticleSprite() : quads.getFirst().getSprite();
		boolean tinted = quads.isEmpty() ? state.isIn(BlockTags.LEAVES) : quads.getFirst().hasColor();
		int c = average(((SpriteContentsAccessor) sprite.getContents()).orbitwright$image(), sprite.getContents().getWidth(), sprite.getContents().getHeight());
		if (state.isIn(BlockTags.LEAVES)) c = scale(c, .80f);                    // one sees into the shade between them
		return new Tone(c, tinted, quads.isEmpty() ? 0 : Math.max(0, quads.getFirst().getColorIndex()));
	}

	/** Average of what is not transparent; the average is taken of light, not of numbers. */
	private static int average(NativeImage img, int w, int h) {
		double r = 0, g = 0, b = 0, n = 0;
		for (int y = 0; y < Math.min(h, img.getHeight()); y++) for (int x = 0; x < Math.min(w, img.getWidth()); x++) {
			int c = img.getColor(x, y);                                          // ABGR
			if (c >>> 24 < 26) continue;
			r += (c & 255) * (c & 255);
			g += (c >> 8 & 255) * (c >> 8 & 255);
			b += (c >> 16 & 255) * (c >> 16 & 255);
			n++;
		}
		return n == 0 ? 0x808080 : (int) Math.sqrt(r / n) << 16 | (int) Math.sqrt(g / n) << 8 | (int) Math.sqrt(b / n);
	}

	static int scale(int c, float k) {
		return clamp((c >> 16 & 255) * k) << 16 | clamp((c >> 8 & 255) * k) << 8 | clamp((c & 255) * k);
	}

	private static int clamp(float v) {
		return Math.max(0, Math.min(255, Math.round(v)));
	}

	static int times(int a, int b) {
		return (a >> 16 & 255) * (b >> 16 & 255) / 255 << 16 | (a >> 8 & 255) * (b >> 8 & 255) / 255 << 8 | (a & 255) * (b & 255) / 255;
	}

	static int mix(int a, int b, float t) {
		float s = 1 - t;
		return clamp((a >> 16 & 255) * s + (b >> 16 & 255) * t) << 16 | clamp((a >> 8 & 255) * s + (b >> 8 & 255) * t) << 8 | clamp((a & 255) * s + (b & 255) * t);
	}

	/** Colour of a real block at its place. */
	static int at(BlockRenderView world, BlockState state, BlockPos pos) {
		Tone t = of(state);
		if (!t.tinted) return t.rgb;
		int tint = MinecraftClient.getInstance().getBlockColors().getColor(state, world, pos, t.index);
		return tint == -1 ? t.rgb : times(t.rgb, tint & 0xFFFFFF);
	}

	/** Colour of the water at a place, without its texture. */
	static int water(BlockRenderView world, BlockPos pos) {
		return MinecraftClient.getInstance().getBlockColors().getColor(Blocks.WATER.getDefaultState(), world, pos, 0) & 0xFFFFFF;
	}

	static int plain(net.minecraft.block.Block b) {
		return of(b.getDefaultState()).rgb;
	}

	static int leaves(net.minecraft.block.Block b, int foliage) {
		Tone t = of(b.getDefaultState());
		return b == Blocks.CHERRY_LEAVES || b == Blocks.AZALEA_LEAVES ? t.rgb : times(t.rgb, foliage);
	}

	private Tones() {}
}
