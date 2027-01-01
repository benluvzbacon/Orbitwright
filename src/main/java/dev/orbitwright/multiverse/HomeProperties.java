package dev.orbitwright.multiverse;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.SaveProperties;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.level.UnmodifiableLevelProperties;

/** A later Earth shares clock, rules and difficulty with the first one, but has weather and a place to begin at of its own. */
final class HomeProperties extends UnmodifiableLevelProperties {
	private final Homes.Home home;
	private final Homes all;

	HomeProperties(SaveProperties save, ServerWorldProperties main, Homes.Home home, Homes all) {
		super(save, main);
		this.home = home;
		this.all = all;
	}

	@Override
	public BlockPos getSpawnPos() {
		return home.spawn == null ? BlockPos.ORIGIN.up(64) : home.spawn;
	}

	@Override
	public float getSpawnAngle() {
		return 0;
	}

	@Override
	public void setSpawnPos(BlockPos pos, float angle) {
		home.spawn = pos.toImmutable();
		all.markDirty();
	}

	@Override
	public int getClearWeatherTime() {
		return home.clear;
	}

	@Override
	public void setClearWeatherTime(int t) {
		home.clear = t;
		all.markDirty();
	}

	@Override
	public boolean isRaining() {
		return home.raining;
	}

	@Override
	public void setRaining(boolean on) {
		home.raining = on;
		all.markDirty();
	}

	@Override
	public int getRainTime() {
		return home.rain;
	}

	@Override
	public void setRainTime(int t) {
		home.rain = t;
		all.markDirty();
	}

	@Override
	public boolean isThundering() {
		return home.thundering;
	}

	@Override
	public void setThundering(boolean on) {
		home.thundering = on;
		all.markDirty();
	}

	@Override
	public int getThunderTime() {
		return home.thunder;
	}

	@Override
	public void setThunderTime(int t) {
		home.thunder = t;
		all.markDirty();
	}
}
