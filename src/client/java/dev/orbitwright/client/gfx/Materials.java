package dev.orbitwright.client.gfx;

import net.minecraft.block.*;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What the pictures on the blocks are made of: a small chart with one point for every 16 x 16 pixels of the game's texture atlas.
 * It says which of them sway in the wind, which shine, which are water, and which are polished.
 */
final class Materials {
	private static final int PLANT = 1, LEAVES = 2, WATER = 3, UPPER = 5, POLISHED = 6;
	private static int chart, white, black;
	private static boolean made;

	static void reload() {
		made = false;
	}

	static int texture() {
		return chart;
	}

	private static int single(int rgba) {
		int t = Target.texture(GL11.GL_RGBA8, 1, 1, GL11.GL_NEAREST, GL12.GL_CLAMP_TO_EDGE);
		GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, BufferUtils.createByteBuffer(4).putInt(0, rgba));
		Gl.doneEditing();
		return t;
	}

	static int white() {
		return white == 0 ? white = single(-1) : white;
	}

	static int black() {
		return black == 0 ? black = single(0) : black;
	}

	private static int kind(BlockState s) {
		Block b = s.getBlock();
		if (b instanceof LeavesBlock) return LEAVES;
		if (b instanceof TallPlantBlock) return s.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? UPPER : PLANT;
		if (b instanceof LilyPadBlock || b instanceof StemBlock) return 0;
		if (b instanceof PlantBlock || b instanceof SugarCaneBlock) return b instanceof SugarCaneBlock ? 0 : PLANT;
		if (b instanceof IceBlock || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE || b == Blocks.IRON_BLOCK || b == Blocks.GOLD_BLOCK || b == Blocks.DIAMOND_BLOCK || b == Blocks.NETHERITE_BLOCK || b == Blocks.EMERALD_BLOCK
				|| b == Blocks.POLISHED_ANDESITE || b == Blocks.POLISHED_DIORITE || b == Blocks.POLISHED_GRANITE || b == Blocks.POLISHED_DEEPSLATE || b == Blocks.POLISHED_BLACKSTONE || b == Blocks.QUARTZ_BLOCK || b == Blocks.SMOOTH_QUARTZ) return POLISHED;
		String path = Registries.BLOCK.getId(b).getPath();
		return path.endsWith("stained_glass") || path.equals("glass") || path.endsWith("copper") || path.endsWith("copper_block") || path.endsWith("titanium_block") ? POLISHED : 0;
	}

	/** Looks at every block once. */
	static void prepare() {
		if (made) return;
		made = true;
		MinecraftClient mc = MinecraftClient.getInstance();
		SpriteAtlasTexture atlas = mc.getBakedModelManager().getAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
		Sprite still = atlas.getSprite(Identifier.ofVanilla("block/water_still")), flow = atlas.getSprite(Identifier.ofVanilla("block/water_flow"));
		int width = Math.round(still.getContents().getWidth() / (still.getMaxU() - still.getMinU())) / 16, height = Math.round(still.getContents().getHeight() / (still.getMaxV() - still.getMinV())) / 16;
		Map<Sprite, Integer> kinds = new HashMap<>(), light = new HashMap<>();
		Set<Sprite> dark = new HashSet<>();
		Random random = Random.create(1);
		for (Block block : Registries.BLOCK) for (BlockState s : block.getStateManager().getStates()) {
			int kind = kind(s), shine = s.getLuminance();
			boolean odd = shine > 0 || kind != 0;
			if (!odd && s != block.getDefaultState() && s.isOpaque()) {
				// the same picture on a block that is switched off does not shine
				if (block.getDefaultState().getLuminance() == 0 && !s.contains(Properties.LIT)) continue;
			}
			BakedModel model = mc.getBakedModelManager().getBlockModels().getModel(s);
			for (int d = -1; d < 6; d++) for (BakedQuad q : model.getQuads(s, d < 0 ? null : Direction.byId(d), random)) {
				if (kind != 0) kinds.put(q.getSprite(), kind);
				if (shine > 0) light.merge(q.getSprite(), shine, Math::max);
				else dark.add(q.getSprite());
			}
		}
		for (Sprite s : dark) light.remove(s);
		for (String s : new String[]{"block/lava_still", "block/lava_flow", "block/fire_0", "block/fire_1", "block/soul_fire_0", "block/soul_fire_1"}) light.put(atlas.getSprite(Identifier.ofVanilla(s)), 15);
		kinds.put(still, WATER);
		kinds.put(flow, WATER);
		ByteBuffer out = BufferUtils.createByteBuffer(width * height * 4);
		Set<Sprite> all = new HashSet<>(kinds.keySet());
		all.addAll(light.keySet());
		for (Sprite s : all) {
			int x0 = Math.round(s.getMinU() * width), y0 = Math.round(s.getMinV() * height), w = Math.max(1, Math.round((s.getMaxU() - s.getMinU()) * width)), h = Math.max(1, Math.round((s.getMaxV() - s.getMinV()) * height));
			for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
				int at = ((y0 + y) * width + x0 + x) * 4;
				if (at < 0 || at + 4 > out.capacity()) continue;
				out.put(at, (byte) (int) kinds.getOrDefault(s, 0)).put(at + 1, (byte) (light.getOrDefault(s, 0) * 17)).put(at + 2, (byte) Math.min(255, y)).put(at + 3, (byte) Math.min(255, h));
			}
		}
		if (chart != 0) GL11.glDeleteTextures(chart);
		chart = Target.texture(GL11.GL_RGBA8, width, height, GL11.GL_NEAREST, GL12.GL_CLAMP_TO_EDGE);
		Gl.plainUnpacking();
		GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, out);
		Gl.doneEditing();
	}

	private Materials() {}
}
