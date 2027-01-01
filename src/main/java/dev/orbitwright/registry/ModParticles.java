package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModParticles {
	/** hot thruster exhaust that cools into haze */
	public static final SimpleParticleType THRUSTER = register("thruster");
	/** bright pulsar plasma mote */
	public static final SimpleParticleType PLASMA = register("plasma");
	/** expanding ring, faces the direction it moves in */
	public static final SimpleParticleType SHOCKWAVE = register("shockwave");
	/** welding spark with gravity */
	public static final SimpleParticleType SPARK = register("spark");
	/** drifting nanite */
	public static final SimpleParticleType NANITE = register("nanite");
	/** short electric arc */
	public static final SimpleParticleType ARC = register("arc");

	/** soft white vapour from valves */
	public static final SimpleParticleType STEAM = register("steam");
	/** dust blown along the ground */
	public static final SimpleParticleType HAZE = register("haze");
	/** little block that has come off a suit */
	public static final SimpleParticleType FLAKE = register("flake");
	/** grain of the ground of the Moon, in a slow arc */
	public static final SimpleParticleType MOON_DUST = register("moon_dust");

	private static SimpleParticleType register(String name) {
		return Registry.register(Registries.PARTICLE_TYPE, Orbitwright.id(name), FabricParticleTypes.simple(true));
	}

	public static void init() { }
}
