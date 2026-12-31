package dev.orbitwright.client.space;

import dev.orbitwright.moon.LunarTerrain;
import dev.orbitwright.net.MoonPayload;
import dev.orbitwright.registry.ModBlocks;
import dev.orbitwright.space.Voyage;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/** What this client knows about the Moon, and the colour the sun gives its ground. */
public final class Luna {
	static volatile LunarTerrain land;
	private static long seed;
	/** The curve from the Earth ends above this place. */
	static BlockPos goal = BlockPos.ORIGIN;
	private static List<MoonPayload.Mark> marks = List.of();

	static void init() {
		ColorProviderRegistry.BLOCK.register((state, view, pos, index) -> pos == null ? 0xFFFFFF : tint(pos), ModBlocks.MOON_DUST, ModBlocks.LUNAR_ROCK, ModBlocks.LUNAR_BASALT, ModBlocks.LUNAR_TITANIUM_ORE);
	}

	/** Shape of the Moon, once the server has told it. */
	public static LunarTerrain terrain() {
		return land;
	}

	public static void accept(MoonPayload p) {
		goal = p.goal();
		marks = p.marks();
		if (land != null && seed == p.seed()) return;
		seed = p.seed();
		land = new LunarTerrain(seed);
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world != null && mc.world.getRegistryKey() == Voyage.MOON) mc.worldRenderer.reload();
	}

	public static void forget() {
		land = null;
		marks = List.of();
		LunarLand.clear();
	}

	public static List<MoonPayload.Mark> marks() {
		return marks;
	}

	/** Runs on the threads that build chunks. Deep below the ground there is no sun to paint. */
	private static int tint(BlockPos pos) {
		LunarTerrain t = land;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (t == null || mc.world == null || mc.world.getRegistryKey() != Voyage.MOON) return 0xFFFFFF;
		int x = pos.getX(), z = pos.getZ();
		float under = MathHelper.clamp((t.height(x, z) - pos.getY() - 4) / 4, 0, 1);
		return under >= 1 ? 0xFFFFFF : tone(MathHelper.lerp(under, t.light(x, z), 1), t.mare(x, z) * (1 - under), 1);
	}

	/** Hard light and hardly any in the shadows: only the glow of the ground around. */
	public static int tone(float light, float mare, float k) {
		float sun = 1.02f * (1 - (float) Math.exp(-3 * light)), dim = .075f * (1 - light * .5f), dust = (1 - .27f * mare) * k;
		return channel((sun + dim * .82f) * dust) << 16 | channel((sun * .985f + dim * .92f) * dust) << 8 | channel((sun * .955f + dim * 1.25f) * dust);
	}

	private static int channel(float v) {
		return MathHelper.clamp((int) (v * 255 + .5f), 0, 255);
	}

	private Luna() {}
}
