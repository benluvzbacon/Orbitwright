package dev.orbitwright.client.fx;

import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.Icing;
import dev.orbitwright.suit.SuitAbilities;
import dev.orbitwright.suit.SuitSlot;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** What is seen and heard while ice on a suit grows, drips and breaks off. */
public final class IceFx {
	/** @param melt 0..1 how fast it is going away */
	public static void tick(AbstractClientPlayerEntity p, float level, float last, float melt) {
		World w = p.getWorld();
		Random r = p.getRandom();
		if (level < .02f && last < .02f || p.isInvisible()) return;
		if (melt > .05f) {
			if (r.nextFloat() < .15f + level * .9f) w.addParticle(ParticleTypes.FALLING_WATER, spot(p, r).x, spot(p, r).y, spot(p, r).z, 0, 0, 0);
			if (r.nextInt(70) == 0) {
				Vec3d at = spot(p, r);
				w.addParticle(ParticleTypes.POOF, at.x, at.y, at.z, 0, .03, 0);
			}
			if (level > .25f && r.nextInt(14) == 0) chips(p, r, 2);
			if (r.nextInt(level > .4f ? 16 : 30) == 0) w.playSound(p.getX(), p.getY() + 1, p.getZ(), ModSounds.ICE_DRIP, SoundCategory.PLAYERS, .35f, .85f + r.nextFloat() * .4f, false);
		} else if (level > last && r.nextInt(5) == 0) {
			Vec3d at = spot(p, r);
			w.addParticle(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, p.getVelocity().x * .6, p.getVelocity().y * .6, p.getVelocity().z * .6);
		}
		int was = Icing.Stage.of(last).ordinal(), now = Icing.Stage.of(level).ordinal();
		if (now < was) chips(p, r, 8 + 7 * was);                                  // a whole layer comes off
	}

	private static void chips(AbstractClientPlayerEntity p, Random r, int n) {
		for (int i = 0; i < n; i++) {
			Vec3d at = spot(p, r);
			p.getWorld().addParticle(new ItemStackParticleEffect(ParticleTypes.ITEM, new ItemStack(r.nextInt(3) > 0 ? Items.SNOW_BLOCK : Items.BLUE_ICE)), at.x, at.y, at.z, (r.nextFloat() - .5) * .22, .08, (r.nextFloat() - .5) * .22);
		}
	}

	private static Vec3d spot(AbstractClientPlayerEntity p, Random r) {
		SuitSlot s = SuitSlot.VALUES[r.nextInt(SuitSlot.VALUES.length)];
		return SuitAbilities.slotPos(p, s).add((r.nextFloat() - .5) * .4, (r.nextFloat() - .5) * .5, (r.nextFloat() - .5) * .4);
	}

	private IceFx() {}
}
