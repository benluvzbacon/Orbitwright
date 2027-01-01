package dev.orbitwright.client.fx;

import dev.orbitwright.block.entity.ChargingStationBlockEntity;
import dev.orbitwright.block.entity.AnchorBlockEntity;
import dev.orbitwright.block.entity.GeneratorBlockEntity;
import dev.orbitwright.block.entity.MachineBlockEntity;
import dev.orbitwright.block.entity.OmegaForgeBlockEntity;
import dev.orbitwright.config.OwConfig;
import dev.orbitwright.registry.ModSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** Reactors and chargers hum. You notice it when you come in, then it moves into the background. */
public final class Hum {
	private static final Map<BlockPos, Playing> ACTIVE = new HashMap<>();
	private static final double REACH = 12;
	private static final int MOST = 4;

	/** Called by every running machine once per tick. */
	public static void tick(MachineBlockEntity be) {
		var p = MinecraftClient.getInstance().player;
		if (p == null || !running(be) || OwConfig.get().hud.hum <= 0 || be.getPos().getSquaredDistance(p.getPos()) > REACH * REACH) return;
		Playing old = ACTIVE.get(be.getPos());
		if (old != null && (old.age < 3 && !old.isDone() || MinecraftClient.getInstance().getSoundManager().isPlaying(old))) return;
		if (old == null && ACTIVE.size() >= MOST) return;
		Playing s = new Playing(be);
		ACTIVE.put(be.getPos(), s);
		MinecraftClient.getInstance().getSoundManager().play(s);
	}

	private static boolean running(MachineBlockEntity be) {
		return be instanceof GeneratorBlockEntity g ? g.currentOutput() > 0 : be instanceof ChargingStationBlockEntity c ? c.charging() : be instanceof dev.orbitwright.block.entity.RobotDockBlockEntity d ? d.charging() : be instanceof OmegaForgeBlockEntity f ? f.running() : be instanceof AnchorBlockEntity a && a.holding();
	}

	public static void clear() {
		ACTIVE.clear();
	}

	private static final class Playing extends MovingSoundInstance {
		private final MachineBlockEntity be;
		private int age;

		Playing(MachineBlockEntity be) {
			super(be instanceof OmegaForgeBlockEntity ? ModSounds.FORGE_RUN : be instanceof AnchorBlockEntity ? ModSounds.ANCHOR_HUM : ModSounds.REACTOR_HUM, SoundCategory.BLOCKS, SoundInstance.createRandom());
			this.be = be;
			repeat = true;
			repeatDelay = 0;
			volume = .005f;
			// no two machines side by side in tune
			pitch = (be instanceof ChargingStationBlockEntity ? 1.38f : be instanceof dev.orbitwright.block.entity.RobotDockBlockEntity ? 1.62f : 1f) * (.94f + (be.getPos().hashCode() * 31 >>> 8 & 63) / 63f * .12f);
			x = be.getPos().getX() + .5;
			y = be.getPos().getY() + .5;
			z = be.getPos().getZ() + .5;
		}

		@Override
		public void tick() {
			var p = MinecraftClient.getInstance().player;
			boolean on = !be.isRemoved() && p != null && be.getWorld() == p.getWorld() && running(be) && be.getPos().getSquaredDistance(p.getPos()) < (REACH + 4) * (REACH + 4);
			age++;
			float used = 1 - .62f * Math.min(1, Math.max(0, age - 60) / 160f);
			volume += ((on ? .30f * used * (float) OwConfig.get().hud.hum : 0) - volume) * .06f;
			if (on || volume > .01f) return;
			setDone();
			ACTIVE.remove(be.getPos(), this);
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}
	}

	private Hum() {}
}
