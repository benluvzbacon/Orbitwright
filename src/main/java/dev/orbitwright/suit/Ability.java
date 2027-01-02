package dev.orbitwright.suit;

public enum Ability {
	FLIGHT, HOVER, PULSARS, COREBEAM, EMERGENCY_FLIGHT, TARGETING, HUD, RECALL, NANOTECH,
	/** suit specials, bound to the special key */
	FLAMETHROWER, AFTERBURNER, MISSILES, WRIST_LASER, SUITCASE, DISPATCH, SENTRY, GROUND_SLAM, NANO_SHIELD, ENERGY_BLADE, STRANDS,
	/** passives */
	ICING, LIGHTNING_ABSORPTION, SELF_REPAIR, LIQUID_METAL;

	public String key() {
		return "ability.orbitwright." + name().toLowerCase(java.util.Locale.ROOT);
	}
}
