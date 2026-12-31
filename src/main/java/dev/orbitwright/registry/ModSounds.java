package dev.orbitwright.registry;

import dev.orbitwright.Orbitwright;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
	public static final SoundEvent PULSAR_CHARGE = register("pulsar_charge");
	public static final SoundEvent PULSAR_FIRE = register("pulsar_fire");
	public static final SoundEvent PULSAR_IMPACT = register("pulsar_impact");
	public static final SoundEvent THRUSTER_START = register("thruster_start");
	public static final SoundEvent THRUSTER_LOOP = register("thruster_loop");
	public static final SoundEvent THRUSTER_AIR = register("thruster_air");
	public static final SoundEvent THRUSTER_STOP = register("thruster_stop");
	public static final SoundEvent SONIC_BOOM = register("sonic_boom");
	public static final SoundEvent COREBEAM_CHARGE = register("corebeam_charge");
	public static final SoundEvent COREBEAM_LOOP = register("corebeam_loop");
	public static final SoundEvent LASER_LOOP = register("laser_loop");
	public static final SoundEvent FLAME_LOOP = register("flame_loop");
	public static final SoundEvent MISSILE_LAUNCH = register("missile_launch");
	public static final SoundEvent FACEPLATE = register("faceplate");
	public static final SoundEvent EQUIP = register("equip");
	/** nanotech: over the whole body, back into the housing, a single weapon, out of the nozzles of a gantry */
	public static final SoundEvent NANO_FLOW = register("nano_flow");
	public static final SoundEvent NANO_RETRACT = register("nano_retract");
	public static final SoundEvent NANO_FORM = register("nano_form");
	public static final SoundEvent NANO_SPRAY = register("nano_spray");
	public static final SoundEvent RECALL = register("recall");
	public static final SoundEvent POWER_UP = register("power_up");
	public static final SoundEvent POWER_DOWN = register("power_down");
	public static final SoundEvent ALARM = register("alarm");
	public static final SoundEvent LOCK_ON = register("lock_on");
	public static final SoundEvent HEAVY_STEP = register("heavy_step");
	public static final SoundEvent SLAM = register("slam");
	public static final SoundEvent SHIELD = register("shield");
	public static final SoundEvent GANTRY_SERVO = register("gantry_servo");
	public static final SoundEvent GANTRY_WELD = register("gantry_weld");
	public static final SoundEvent GANTRY_STAGE = register("gantry_stage");
	public static final SoundEvent GANTRY_COMPLETE = register("gantry_complete");
	public static final SoundEvent REACTOR_HUM = register("reactor_hum");
	public static final SoundEvent UI_CLICK = register("ui_click");
	public static final SoundEvent HUD_BOOT = register("hud_boot");

	// machines that put suits on, deliveries from orbit, space
	public static final SoundEvent FORGE_LOAD = register("forge_load");
	public static final SoundEvent FORGE_BELLOWS = register("forge_bellows");
	public static final SoundEvent FORGE_STRIKE = register("forge_strike");
	public static final SoundEvent FORGE_RING = register("forge_ring");
	public static final SoundEvent FORGE_DULL = register("forge_dull");
	public static final SoundEvent FORGE_QUENCH = register("forge_quench");
	public static final SoundEvent FORGE_TRIUMPH = register("forge_triumph");
	public static final SoundEvent RIG_HYDRAULIC = register("rig_hydraulic");
	public static final SoundEvent RIG_RATCHET = register("rig_ratchet");
	public static final SoundEvent RIG_CLAMP = register("rig_clamp");
	public static final SoundEvent RIG_HAMMER = register("rig_hammer");
	public static final SoundEvent RIG_WRENCH = register("rig_wrench");
	public static final SoundEvent RIG_STEAM = register("rig_steam");
	public static final SoundEvent RIG_DRILL = register("rig_drill");
	public static final SoundEvent RIG_LATCH = register("rig_latch");
	public static final SoundEvent RIG_WHIR = register("rig_whir");
	public static final SoundEvent RIG_UNFOLD = register("rig_unfold");
	public static final SoundEvent ARM_SWING = register("arm_swing");
	public static final SoundEvent ARM_REACH = register("arm_reach");
	public static final SoundEvent RING_SPIN = register("ring_spin");
	public static final SoundEvent BOLT_GUN = register("bolt_gun");
	public static final SoundEvent PLATE_SHUT = register("plate_shut");
	public static final SoundEvent FRAME_DOCK = register("frame_dock");
	public static final SoundEvent FLOOR_OPEN = register("floor_open");
	public static final SoundEvent SUIT_BOOT_OLD = register("suit_boot_old");
	public static final SoundEvent SUIT_BOOT = register("suit_boot");
	public static final SoundEvent CASE_LATCH = register("case_latch");
	public static final SoundEvent CASE_SET = register("case_set");
	public static final SoundEvent ORBITAL_REQUEST = register("orbital_request");
	public static final SoundEvent ORBITAL_TRACK = register("orbital_track");
	public static final SoundEvent ORBITAL_ENTRY = register("orbital_entry");
	public static final SoundEvent RETRO_BURN = register("retro_burn");
	public static final SoundEvent POD_IMPACT = register("pod_impact");
	public static final SoundEvent POD_OPEN = register("pod_open");
	public static final SoundEvent POD_LAUNCH = register("pod_launch");
	public static final SoundEvent JIM_CHIME = register("jim_chime");
	public static final SoundEvent JIM_TALK = register("jim_talk");
	public static final SoundEvent TRANS_LUNAR = register("trans_lunar");
	public static final SoundEvent COSMOS_DRONE = register("cosmos_drone");
	public static final SoundEvent MOON_STEP = register("moon_step");

	public static final SoundEvent SHIP_ENGINE = register("ship_engine");
	public static final SoundEvent SHIP_IGNITE = register("ship_ignite");
	public static final SoundEvent SHIP_BOOST = register("ship_boost");
	public static final SoundEvent SHIP_WARP = register("ship_warp");
	public static final SoundEvent SHIP_HATCH = register("ship_hatch");
	public static final SoundEvent SHIP_LAND = register("ship_land");
	public static final SoundEvent SHIP_CANNON = register("ship_cannon");
	public static final SoundEvent QUEST_DONE = register("quest_done");
	public static final SoundEvent QUEST_CLAIM = register("quest_claim");

	private static SoundEvent register(String name) {
		Identifier id = Orbitwright.id(name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	public static void init() { }
}
