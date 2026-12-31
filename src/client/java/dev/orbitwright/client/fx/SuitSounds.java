package dev.orbitwright.client.fx;

import dev.orbitwright.registry.ModSounds;
import dev.orbitwright.suit.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Continuous sounds that follow a suit: thrusters, the air, corebeam, laser, flames. The engines are loud while they have work to do
 * and settle into the background on a steady course: nobody wants to listen to the same roar all the way across the ocean.
 */
public final class SuitSounds {
	private enum Loop {
		THRUST(ModSounds.THRUSTER_LOOP, p -> SuitFlag.FLYING.on(p)),
		/** air rushing past: only at speed, and only where there is air */
		AIR(ModSounds.THRUSTER_AIR, p -> SuitFlag.FLYING.on(p) && !dev.orbitwright.space.Space.airless(p)),
		COREBEAM(ModSounds.COREBEAM_LOOP, p -> SuitFlag.COREBEAM_FIRE.on(p)),
		LASER(ModSounds.LASER_LOOP, p -> SuitFlag.SPECIAL.on(p) && has(p, Ability.WRIST_LASER)),
		FLAME(ModSounds.FLAME_LOOP, p -> SuitFlag.SPECIAL.on(p) && has(p, Ability.FLAMETHROWER));

		final SoundEvent sound;
		final Predicate<PlayerEntity> on;

		Loop(SoundEvent sound, Predicate<PlayerEntity> on) {
			this.sound = sound;
			this.on = on;
		}
	}

	private static final Map<PlayerEntity, Map<Loop, Playing>> ACTIVE = new WeakHashMap<>();

	private static boolean has(PlayerEntity p, Ability a) {
		SuitType t = SuitLoadout.of(p).suit();
		return t != null && t.has(a);
	}

	public static void tick(World world) {
		for (PlayerEntity p : world.getPlayers()) {
			Map<Loop, Playing> map = ACTIVE.computeIfAbsent(p, k -> new HashMap<>());
			for (Loop l : Loop.values()) {
				Playing now = map.get(l);
				if (now != null && now.isDone()) map.remove(l);
				if (l.on.test(p) && !p.isRemoved() && !map.containsKey(l)) {
					Playing s = new Playing(p, l);
					map.put(l, s);
					MinecraftClient.getInstance().getSoundManager().play(s);
				}
			}
		}
	}

	private static final class Playing extends MovingSoundInstance {
		private final PlayerEntity player;
		private final Loop loop;
		/** 1 while the pilot accelerates or turns, sinks towards 0 on a steady course */
		private float work = 1;
		private net.minecraft.util.math.Vec3d course = net.minecraft.util.math.Vec3d.ZERO;

		Playing(PlayerEntity player, Loop loop) {
			super(loop.sound, SoundCategory.PLAYERS, SoundInstance.createRandom());
			this.player = player;
			this.loop = loop;
			repeat = true;
			repeatDelay = 0;
			volume = .01f;
			tick();
		}

		@Override
		public void tick() {
			boolean on = loop.on.test(player) && !player.isRemoved() && player.getWorld() == MinecraftClient.getInstance().world;
			float goal = on ? .8f : 0, tone = 1;
			if (loop == Loop.THRUST || loop == Loop.AIR) {
				SuitType t = SuitLoadout.of(player).type(SuitSlot.LEFT_LEG);
				float speed = (float) Math.sqrt(Math.pow(player.getX() - player.prevX, 2) + Math.pow(player.getY() - player.prevY, 2) + Math.pow(player.getZ() - player.prevZ, 2));
				float k = t == null ? 0 : MathHelper.clamp(speed / t.flight.cruise(), 0, 2);
				net.minecraft.util.math.Vec3d v = new net.minecraft.util.math.Vec3d(player.getX() - player.prevX, player.getY() - player.prevY, player.getZ() - player.prevZ);
				float change = (float) v.subtract(course).length() * 7;
				course = course.lerp(v, .25);
				work = Math.max(Math.min(1, change), work - .0085f);
				float hum = (float) dev.orbitwright.config.OwConfig.get().hud.hum;
				if (loop == Loop.THRUST) {
					goal = on ? (.26f + k * .30f + (SuitFlag.BOOST.on(player) ? .14f : 0)) * (.34f + .66f * work) * hum : 0;
					tone = (t == SuitType.MK_44 ? .68f : t == SuitType.MK_1 ? .8f : 1f) * (.80f + k * .24f + work * .06f);
				} else {
					goal = on ? MathHelper.clamp(k - .35f, 0, 1.2f) * .42f * (.5f + .5f * work) * hum : 0;
					tone = .75f + k * .3f;
				}
			}
			volume += (goal - volume) * (!on ? .45f : loop == Loop.THRUST || loop == Loop.AIR ? .12f : .3f);
			pitch += (MathHelper.clamp(tone, .5f, 1.9f) - pitch) * .2f;
			x = player.getX();
			y = player.getY() + 1;
			z = player.getZ();
			if (!on && volume < .02f) setDone();
		}

		@Override
		public boolean shouldAlwaysPlay() {
			return true;
		}
	}
}
